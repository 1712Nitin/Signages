package com.example.data.audio

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.example.data.auth.GoogleDriveAuthManager
import com.example.data.drive.DriveClient
import com.example.data.model.AudioQueueState
import com.example.data.model.AudioRepeatMode
import com.example.data.model.MediaItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response

/**
 * Shared-folder background audio engine backed by Media3 ExoPlayer.
 * Streams audio directly from Google Drive using the in-memory OAuth Bearer token
 * and per-item resource key headers (never persisted to disk).
 */
@OptIn(UnstableApi::class)
class BackgroundAudioController(
    private val appContext: Context,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(AudioQueueState())
    val state: StateFlow<AudioQueueState> = _state.asStateFlow()

    private var player: ExoPlayer? = null
    private var tickerJob: Job? = null
    private var fadeJob: Job? = null
    private var originalOrder: List<MediaItem> = emptyList()
    private var pausedForVideo = false
    private var wasPlayingBeforeVideo = false
    private var trackResourceKeys: Map<String, String> = emptyMap()

    private fun ensurePlayer(): ExoPlayer {
        player?.let { return it }

        val authInterceptor = Interceptor { chain ->
            val original = chain.request()
            val token = GoogleDriveAuthManager.getTokenOrNull().orEmpty()
            val builder = original.newBuilder()
            if (token.isNotBlank()) {
                builder.header("Authorization", "Bearer $token")
            }
            val url = original.url.toString()
            val matchedEntry = trackResourceKeys.entries.firstOrNull { (id, _) -> url.contains("/files/$id") }
            if (matchedEntry != null && matchedEntry.value.isNotBlank()) {
                builder.header("X-Goog-Drive-Resource-Keys", "${matchedEntry.key}/${matchedEntry.value}")
            }
            val response: Response = chain.proceed(builder.build())
            response
        }

        val okClient = OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .build()

        val dataSourceFactory = OkHttpDataSource.Factory(okClient)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        return ExoPlayer.Builder(appContext)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(attrs, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .also { exo ->
                exo.volume = if (_state.value.isMuted) 0f else _state.value.volume
                exo.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _state.update { it.copy(isPlaying = isPlaying) }
                        if (isPlaying) startTicker() else stopTicker()
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        val buffering = playbackState == Player.STATE_BUFFERING
                        val dur = exo.duration.takeIf { it > 0L } ?: _state.value.durationMs
                        _state.update { it.copy(isBuffering = buffering, durationMs = dur) }
                        if (playbackState == Player.STATE_ENDED) {
                            handleTrackEnded()
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        val name = _state.value.currentTrack?.name ?: "track"
                        _state.update {
                            it.copy(
                                isBuffering = false,
                                isPlaying = false,
                                errorMessage = "Couldn't stream \"$name\". Check Drive access or tap Next.",
                            )
                        }
                    }
                })
                player = exo
            }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (true) {
                val exo = player ?: break
                val pos = exo.currentPosition.coerceAtLeast(0L)
                val dur = exo.duration.takeIf { it > 0L } ?: _state.value.durationMs
                _state.update { it.copy(positionMs = pos, durationMs = dur) }
                delay(400L)
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    private fun handleTrackEnded() {
        val current = _state.value
        if (current.tracks.isEmpty()) return
        when (current.repeatMode) {
            AudioRepeatMode.ONE -> playTrackAt(current.currentIndex)
            AudioRepeatMode.ALL -> playTrackAt((current.currentIndex + 1) % current.tracks.size)
            AudioRepeatMode.OFF -> {
                if (current.currentIndex + 1 < current.tracks.size) {
                    playTrackAt(current.currentIndex + 1)
                } else {
                    _state.update { it.copy(isPlaying = false, positionMs = 0L) }
                }
            }
        }
    }

    fun loadQueue(
        tracks: List<MediaItem>,
        folderId: String?,
        folderName: String?,
        shuffle: Boolean,
        repeatMode: AudioRepeatMode,
        volume: Float = _state.value.volume,
        autoPlay: Boolean = true,
        startTrackId: String? = null,
    ) {
        if (tracks.isEmpty()) {
            stop()
            _state.update {
                AudioQueueState(
                    activeFolderId = folderId,
                    activeFolderName = folderName,
                    shuffle = shuffle,
                    repeatMode = repeatMode,
                    volume = volume.coerceIn(0f, 1f),
                )
            }
            return
        }

        originalOrder = tracks.sortedBy { it.name.lowercase() }
        trackResourceKeys = tracks.mapNotNull { item ->
            item.resourceKey?.takeIf { it.isNotBlank() }?.let { item.id to it }
        }.toMap()

        val orderedQueue = if (shuffle) originalOrder.shuffled() else originalOrder
        val startIndex = startTrackId?.let { id ->
            orderedQueue.indexOfFirst { it.id == id }.takeIf { it >= 0 }
        } ?: 0

        _state.update {
            it.copy(
                tracks = orderedQueue,
                currentIndex = startIndex,
                activeFolderId = folderId,
                activeFolderName = folderName,
                shuffle = shuffle,
                repeatMode = repeatMode,
                volume = volume.coerceIn(0f, 1f),
                errorMessage = null,
                positionMs = 0L,
                durationMs = orderedQueue[startIndex].durationMillis ?: 0L,
            )
        }

        prepareAndPlay(orderedQueue[startIndex], autoPlay = autoPlay)
    }

    private fun prepareAndPlay(track: MediaItem, autoPlay: Boolean) {
        val exo = ensurePlayer()
        exo.volume = if (_state.value.isMuted) 0f else _state.value.volume
        val mediaItem = ExoMediaItem.Builder()
            .setMediaId(track.id)
            .setUri(DriveClient.mediaStreamUrl(track.id))
            .build()
        exo.setMediaItem(mediaItem)
        exo.playWhenReady = autoPlay
        exo.prepare()
        _state.update {
            it.copy(
                isBuffering = autoPlay,
                errorMessage = null,
                positionMs = 0L,
                durationMs = track.durationMillis ?: 0L,
            )
        }
    }

    fun playPause() {
        val current = _state.value
        val track = current.currentTrack ?: return
        val exo = ensurePlayer()
        if (exo.playbackState == Player.STATE_IDLE || exo.currentMediaItem == null) {
            prepareAndPlay(track, autoPlay = true)
            return
        }
        if (exo.isPlaying) {
            exo.pause()
        } else {
            if (exo.playbackState == Player.STATE_ENDED) {
                exo.seekTo(0L)
            }
            exo.play()
        }
    }

    fun playTrackAt(index: Int) {
        val list = _state.value.tracks
        if (index !in list.indices) return
        val track = list[index]
        _state.update {
            it.copy(
                currentIndex = index,
                positionMs = 0L,
                durationMs = track.durationMillis ?: 0L,
                errorMessage = null,
            )
        }
        prepareAndPlay(track, autoPlay = true)
    }

    fun next() {
        val current = _state.value
        if (current.tracks.isEmpty()) return
        val nextIdx = (current.currentIndex + 1) % current.tracks.size
        playTrackAt(nextIdx)
    }

    fun previous() {
        val current = _state.value
        if (current.tracks.isEmpty()) return
        val exo = player
        if (exo != null && exo.currentPosition > 4_000L) {
            exo.seekTo(0L)
            _state.update { it.copy(positionMs = 0L) }
            return
        }
        val prevIdx = if (current.currentIndex - 1 >= 0) current.currentIndex - 1 else current.tracks.lastIndex
        playTrackAt(prevIdx)
    }

    fun seekTo(ms: Long) {
        val exo = player ?: return
        val clamped = ms.coerceIn(0L, _state.value.durationMs.coerceAtLeast(ms))
        exo.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun toggleShuffle() {
        val current = _state.value
        val nextShuffle = !current.shuffle
        if (current.tracks.isEmpty()) {
            _state.update { it.copy(shuffle = nextShuffle) }
            return
        }
        val activeTrack = current.currentTrack
        val reordered = if (nextShuffle) {
            val rest = current.tracks.filter { it.id != activeTrack?.id }.shuffled()
            if (activeTrack != null) listOf(activeTrack) + rest else rest
        } else {
            val base = originalOrder.filter { o -> current.tracks.any { it.id == o.id } }
            base.ifEmpty { current.tracks }
        }
        val newIndex = activeTrack?.let { t -> reordered.indexOfFirst { it.id == t.id }.coerceAtLeast(0) } ?: 0
        _state.update {
            it.copy(
                shuffle = nextShuffle,
                tracks = reordered,
                currentIndex = newIndex,
            )
        }
    }

    fun cycleRepeatMode() {
        _state.update { it.copy(repeatMode = it.repeatMode.next()) }
    }

    fun setRepeatMode(mode: AudioRepeatMode) {
        _state.update { it.copy(repeatMode = mode) }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        player?.volume = clamped
        _state.update { it.copy(volume = clamped, isMuted = clamped == 0f) }
    }

    fun toggleMute() {
        val current = _state.value
        val nextMuted = !current.isMuted
        player?.volume = if (nextMuted) 0f else current.volume.coerceAtLeast(0.1f)
        _state.update {
            it.copy(
                isMuted = nextMuted,
                volume = if (!nextMuted && it.volume == 0f) 0.5f else it.volume,
            )
        }
    }

    fun moveTrack(fromIndex: Int, toIndex: Int) {
        val current = _state.value
        if (fromIndex !in current.tracks.indices || toIndex !in current.tracks.indices || fromIndex == toIndex) return
        val mutable = current.tracks.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        val activeId = current.currentTrack?.id
        val newCurrentIdx = activeId?.let { id -> mutable.indexOfFirst { it.id == id }.coerceAtLeast(0) } ?: 0
        _state.update { it.copy(tracks = mutable, currentIndex = newCurrentIdx) }
    }

    fun removeTrack(trackId: String) {
        val current = _state.value
        val idx = current.tracks.indexOfFirst { it.id == trackId }
        if (idx < 0) return
        val mutable = current.tracks.toMutableList()
        mutable.removeAt(idx)
        if (mutable.isEmpty()) {
            stop()
            return
        }
        val wasCurrent = idx == current.currentIndex
        val nextIdx = when {
            idx < current.currentIndex -> current.currentIndex - 1
            idx >= mutable.size -> 0
            else -> idx
        }
        _state.update { it.copy(tracks = mutable, currentIndex = nextIdx) }
        if (wasCurrent) {
            prepareAndPlay(mutable[nextIdx], autoPlay = current.isPlaying)
        }
    }

    fun addTrackToQueue(track: MediaItem) {
        val current = _state.value
        if (current.tracks.any { it.id == track.id }) return
        if (!track.resourceKey.isNullOrBlank()) {
            trackResourceKeys = trackResourceKeys + (track.id to track.resourceKey)
        }
        originalOrder = originalOrder + track
        _state.update { it.copy(tracks = it.tracks + track) }
    }

    fun pauseForVideo() {
        val exo = player ?: return
        if (pausedForVideo) return
        pausedForVideo = true
        wasPlayingBeforeVideo = exo.isPlaying || exo.playWhenReady && exo.playbackState == Player.STATE_BUFFERING
        if (!wasPlayingBeforeVideo) return

        fadeJob?.cancel()
        val startVol = exo.volume
        fadeJob = scope.launch {
            val steps = 6
            for (i in 1..steps) {
                val frac = 1f - (i.toFloat() / steps)
                exo.volume = (startVol * frac).coerceAtLeast(0f)
                delay(28L)
            }
            exo.pause()
            exo.volume = if (_state.value.isMuted) 0f else _state.value.volume
        }
    }

    fun resumeAfterVideo() {
        if (!pausedForVideo) return
        pausedForVideo = false
        val shouldResume = wasPlayingBeforeVideo
        wasPlayingBeforeVideo = false
        val exo = player ?: return
        fadeJob?.cancel()
        if (shouldResume && _state.value.tracks.isNotEmpty()) {
            val targetVol = if (_state.value.isMuted) 0f else _state.value.volume
            exo.volume = 0f
            exo.play()
            fadeJob = scope.launch {
                val steps = 8
                for (i in 1..steps) {
                    val frac = i.toFloat() / steps
                    exo.volume = (targetVol * frac).coerceIn(0f, 1f)
                    delay(36L)
                }
                exo.volume = if (_state.value.isMuted) 0f else _state.value.volume
            }
        } else {
            exo.volume = if (_state.value.isMuted) 0f else _state.value.volume
        }
    }

    fun stop() {
        stopTicker()
        fadeJob?.cancel()
        fadeJob = null
        pausedForVideo = false
        wasPlayingBeforeVideo = false
        player?.stop()
        player?.clearMediaItems()
        _state.update {
            AudioQueueState(
                shuffle = it.shuffle,
                repeatMode = it.repeatMode,
                volume = it.volume,
                isMuted = it.isMuted,
            )
        }
    }

    fun release() {
        stopTicker()
        fadeJob?.cancel()
        fadeJob = null
        pausedForVideo = false
        wasPlayingBeforeVideo = false
        player?.release()
        player = null
    }
}

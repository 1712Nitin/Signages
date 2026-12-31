package com.example.ui.viewer

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.example.data.auth.GoogleDriveAuthManager
import com.example.data.auth.findActivity
import com.example.data.drive.DriveClient
import com.example.data.logic.GalleryLogic
import com.example.data.model.MediaItem
import com.example.ui.components.InfoPanelOverlayHost
import com.example.ui.components.openSafeHttpsUrl
import com.example.ui.components.tvFocusRing
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient

/**
 * Full-featured Media3 ExoPlayer video player streaming directly from Google Drive
 * with in-memory Bearer auth via OkHttpDataSource.
 * Includes Play/Pause, Volume & Mute slider, Fullscreen toggle, Playback Speed (0.5x–2x),
 * Timeline scrubbing, -10s/+10s seek, Loop toggle, Download, Info Panel, and TV D-pad support.
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerOverlay(
    item: MediaItem,
    isWideScreen: Boolean,
    showInfoPanel: Boolean,
    onClose: () -> Unit,
    onToggleInfo: () -> Unit,
    onCloseInfo: () -> Unit,
    onDownload: () -> Unit,
    onVideoOpened: () -> Unit = {},
    onVideoClosed: () -> Unit = {},
    inSlideshow: Boolean = false,
    itemPositionLabel: String? = null,
    onSlideshowNext: () -> Unit = {},
    onSlideshowPrev: () -> Unit = {},
    onExitSlideshow: () -> Unit = {},
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(context) { context.findActivity() }
    val token = remember { GoogleDriveAuthManager.getTokenOrNull().orEmpty() }

    var isPlaying by remember(item.id) { mutableStateOf(true) }
    var isBuffering by remember(item.id) { mutableStateOf(true) }
    var errorMessage by remember(item.id) { mutableStateOf<String?>(null) }
    var positionMs by remember(item.id) { mutableLongStateOf(0L) }
    var durationMs by remember(item.id) { mutableLongStateOf(item.durationMillis ?: 0L) }
    var volume by remember { mutableFloatStateOf(1f) }
    var isMuted by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1f) }
    var isLooping by remember { mutableStateOf(false) }
    var isFullscreenLandscape by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(!inSlideshow) }
    var stageFocused by remember { mutableStateOf(false) }
    var timelineFocused by remember { mutableStateOf(false) }
    val stageFocusRequester = remember { FocusRequester() }

    val latestInSlideshow by rememberUpdatedState(inSlideshow)
    val latestIsLooping by rememberUpdatedState(isLooping)
    val latestOnSlideshowNext by rememberUpdatedState(onSlideshowNext)

    // Keep screen awake while video is playing or slideshow is active
    val keepAwake = isPlaying || inSlideshow
    DisposableEffect(keepAwake, activity, view) {
        if (keepAwake) {
            view.keepScreenOn = true
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            view.keepScreenOn = false
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val exoPlayer = remember(item.id, token) {
        val headers = mutableMapOf<String, String>()
        if (token.isNotBlank()) headers["Authorization"] = "Bearer $token"
        if (!item.resourceKey.isNullOrBlank()) {
            headers["X-Goog-Drive-Resource-Keys"] = "${item.id}/${item.resourceKey}"
        }
        val okClient = OkHttpClient.Builder().build()
        val dataSourceFactory = OkHttpDataSource.Factory(okClient)
            .setDefaultRequestProperties(headers)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

        ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
            .apply {
                setMediaItem(ExoMediaItem.fromUri(DriveClient.mediaStreamUrl(item.id)))
                playWhenReady = true
                prepare()
            }
    }

    DisposableEffect(exoPlayer) {
        onVideoOpened()
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (exoPlayer.duration > 0L) durationMs = exoPlayer.duration
                if (playbackState == Player.STATE_ENDED && latestInSlideshow && !latestIsLooping) {
                    latestOnSlideshowNext()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                errorMessage = if (latestInSlideshow) {
                    "Could not play this video inline. Skipping to next item…"
                } else {
                    "Could not play this video inline. Try opening it in Google Drive."
                }
                isBuffering = false
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
            onVideoClosed()
            if (isFullscreenLandscape) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    // Never stall slideshow if a video fails to stream
    LaunchedEffect(errorMessage, inSlideshow, item.id) {
        if (errorMessage != null && inSlideshow) {
            delay(2000L)
            if (latestInSlideshow) {
                latestOnSlideshowNext()
            }
        }
    }

    LaunchedEffect(exoPlayer) {
        while (true) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            if (exoPlayer.duration > 0L) durationMs = exoPlayer.duration
            delay(350L)
        }
    }

    BackHandler {
        when {
            showInfoPanel -> onCloseInfo()
            isFullscreenLandscape -> {
                isFullscreenLandscape = false
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
            inSlideshow -> onExitSlideshow()
            else -> onClose()
        }
    }

    LaunchedEffect(Unit) {
        stageFocusRequester.requestFocus()
    }

    LaunchedEffect(controlsVisible) {
        if (!controlsVisible) {
            stageFocusRequester.requestFocus()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    when (event.key) {
                        Key.MediaPlayPause -> {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            controlsVisible = true
                            true
                        }
                        Key.MediaPlay -> {
                            exoPlayer.play(); controlsVisible = true; true
                        }
                        Key.MediaPause -> {
                            exoPlayer.pause(); controlsVisible = true; true
                        }
                        Key.MediaRewind -> {
                            exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                            controlsVisible = true
                            true
                        }
                        Key.MediaFastForward -> {
                            val max = if (durationMs > 0) durationMs else Long.MAX_VALUE
                            exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(max))
                            controlsVisible = true
                            true
                        }
                        Key.Info, Key.Menu -> {
                            onToggleInfo(); true
                        }
                        Key.DirectionUp, Key.DirectionDown -> {
                            if (!controlsVisible) {
                                controlsVisible = true
                                true
                            } else false
                        }
                        Key.DirectionCenter, Key.Enter -> {
                            if (!controlsVisible || stageFocused) {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                controlsVisible = true
                                true
                            } else false
                        }
                        Key.DirectionLeft -> {
                            if (!controlsVisible || stageFocused) {
                                exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                controlsVisible = true
                                true
                            } else false
                        }
                        Key.DirectionRight -> {
                            if (!controlsVisible || stageFocused) {
                                val max = if (durationMs > 0) durationMs else Long.MAX_VALUE
                                exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(max))
                                controlsVisible = true
                                true
                            } else false
                        }
                        else -> false
                    }
                } else false
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(stageFocusRequester)
                .onFocusChanged { stageFocused = it.isFocused }
                .focusable()
                .clickable { controlsVisible = !controlsVisible },
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        isFocusable = false
                        isFocusableInTouchMode = false
                        player = exoPlayer
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                    }
                },
                update = { view -> view.player = exoPlayer },
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (isBuffering && errorMessage == null) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        if (errorMessage != null) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF1E1F20),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp),
                ) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White,
                    )
                    Spacer(Modifier.height(14.dp))
                    if (GalleryLogic.isSafeHttpsUrl(item.webViewLink)) {
                        Button(
                            onClick = { context.openSafeHttpsUrl(item.webViewLink) },
                            modifier = Modifier.tvFocusRing().testTag("video_open_drive_fallback"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Open in Google Drive")
                        }
                    }
                }
            }
        }

        // Top Bar
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)))
                    .padding(top = topInset + 6.dp, start = 4.dp, end = 8.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.tvFocusRing().testTag("video_close_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Close", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${GalleryLogic.formatMediaDate(item.capturedAtMs)} · ${item.memberName}" +
                            (itemPositionLabel?.let { " · $it" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.8f),
                        maxLines = 1,
                    )
                }
                if (inSlideshow) {
                    IconButton(
                        onClick = onExitSlideshow,
                        modifier = Modifier.tvFocusRing().testTag("video_exit_slideshow"),
                    ) {
                        Icon(
                            Icons.Rounded.Slideshow,
                            contentDescription = "Pause slideshow",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                IconButton(
                    onClick = onDownload,
                    modifier = Modifier.tvFocusRing().testTag("video_download_button"),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = "Download video", tint = Color.White)
                }
                IconButton(
                    onClick = onToggleInfo,
                    modifier = Modifier.tvFocusRing().testTag("video_info_button"),
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = "Video details", tint = Color.White)
                }
            }
        }

        // Prev / Next side arrows when playing inside Slideshow
        AnimatedVisibility(
            visible = controlsVisible && inSlideshow,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.CenterStart),
        ) {
            Surface(
                onClick = onSlideshowPrev,
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.48f),
                modifier = Modifier
                    .padding(start = 12.dp)
                    .size(48.dp)
                    .tvFocusRing(CircleShape)
                    .testTag("video_slideshow_prev"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = "Previous", tint = Color.White)
                }
            }
        }
        AnimatedVisibility(
            visible = controlsVisible && inSlideshow,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            Surface(
                onClick = onSlideshowNext,
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.48f),
                modifier = Modifier
                    .padding(end = 12.dp)
                    .size(48.dp)
                    .tvFocusRing(CircleShape)
                    .testTag("video_slideshow_next"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = "Next", tint = Color.White)
                }
            }
        }

        // Center Transport Controls (-10s, Play/Pause, +10s)
        AnimatedVisibility(
            visible = controlsVisible && errorMessage == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = { exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) },
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier.size(56.dp).tvFocusRing(CircleShape).testTag("video_rewind_10"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Replay10, contentDescription = "Back 10 seconds", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                }
                Surface(
                    onClick = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(68.dp).tvFocusRing(CircleShape).testTag("video_play_pause"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                }
                Surface(
                    onClick = {
                        val max = if (durationMs > 0) durationMs else Long.MAX_VALUE
                        exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(max))
                    },
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier.size(56.dp).tvFocusRing(CircleShape).testTag("video_forward_10"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10 seconds", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                }
            }
        }

        // Bottom Timeline & Advanced Controls
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                    .padding(horizontal = 16.dp)
                    .padding(top = 20.dp, bottom = bottomInset + 10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = GalleryLogic.formatVideoDuration(positionMs) ?: "0:00",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                    )
                    Slider(
                        value = if (durationMs > 0) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                        onValueChange = { frac ->
                            if (durationMs > 0) exoPlayer.seekTo((frac * durationMs).toLong())
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                            .onFocusChanged { timelineFocused = it.isFocused }
                            .tvFocusRing(RoundedCornerShape(8.dp), focusedScale = 1f)
                            .onPreviewKeyEvent { event ->
                                if (timelineFocused && event.type == KeyEventType.KeyDown) {
                                    when (event.key) {
                                        Key.DirectionLeft -> {
                                            exoPlayer.seekTo((exoPlayer.currentPosition - 5_000L).coerceAtLeast(0L))
                                            true
                                        }
                                        Key.DirectionRight -> {
                                            val max = if (durationMs > 0) durationMs else Long.MAX_VALUE
                                            exoPlayer.seekTo((exoPlayer.currentPosition + 5_000L).coerceAtMost(max))
                                            true
                                        }
                                        else -> false
                                    }
                                } else false
                            }
                            .testTag("video_timeline_slider"),
                    )
                    Text(
                        text = GalleryLogic.formatVideoDuration(durationMs) ?: "--:--",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = {
                            isMuted = !isMuted
                            exoPlayer.volume = if (isMuted) 0f else volume
                        },
                        modifier = Modifier.tvFocusRing().testTag("video_mute_toggle"),
                    ) {
                        Icon(
                            imageVector = if (isMuted || volume == 0f) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = if (isMuted) "Unmute" else "Mute",
                            tint = Color.White,
                        )
                    }
                    Slider(
                        value = if (isMuted) 0f else volume,
                        onValueChange = { v ->
                            volume = v
                            isMuted = v == 0f
                            exoPlayer.volume = v
                        },
                        modifier = Modifier.width(96.dp).testTag("video_volume_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                        ),
                    )

                    Spacer(Modifier.width(8.dp))

                    // Playback Speed
                    Box {
                        Surface(
                            onClick = { showSpeedMenu = true },
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier.tvFocusRing(RoundedCornerShape(50)).testTag("video_speed_button"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Icon(Icons.Rounded.Speed, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("${speed}x", style = MaterialTheme.typography.labelMedium, color = Color.White)
                            }
                        }
                        DropdownMenu(expanded = showSpeedMenu, onDismissRequest = { showSpeedMenu = false }) {
                            listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { s ->
                                DropdownMenuItem(
                                    text = { Text("${s}x") },
                                    onClick = {
                                        speed = s
                                        exoPlayer.setPlaybackSpeed(s)
                                        showSpeedMenu = false
                                    },
                                )
                            }
                        }
                    }

                    // Loop Toggle
                    IconButton(
                        onClick = {
                            isLooping = !isLooping
                            exoPlayer.repeatMode = if (isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                        },
                        modifier = Modifier.tvFocusRing().testTag("video_loop_toggle"),
                    ) {
                        Icon(
                            imageVector = if (isLooping) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            contentDescription = if (isLooping) "Disable loop" else "Loop video",
                            tint = if (isLooping) MaterialTheme.colorScheme.primary else Color.White,
                        )
                    }

                    // Fullscreen Landscape Toggle
                    IconButton(
                        onClick = {
                            isFullscreenLandscape = !isFullscreenLandscape
                            activity?.requestedOrientation = if (isFullscreenLandscape) {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                            }
                        },
                        modifier = Modifier.tvFocusRing().testTag("video_fullscreen_toggle"),
                    ) {
                        Icon(
                            imageVector = if (isFullscreenLandscape) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                            contentDescription = if (isFullscreenLandscape) "Exit fullscreen" else "Fullscreen",
                            tint = Color.White,
                        )
                    }
                }
            }
        }

        if (showInfoPanel) {
            InfoPanelOverlayHost(
                item = item,
                isWideScreen = isWideScreen,
                onClose = onCloseInfo,
            )
        }
    }
}

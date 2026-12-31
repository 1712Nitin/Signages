package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.logic.GalleryLogic
import com.example.data.model.AudioQueueState
import com.example.data.model.AudioRepeatMode
import com.example.data.model.FolderRole
import com.example.data.model.MusicFolderOption
import com.example.ui.theme.AnimatedEqualizerBars
import com.example.ui.theme.LocalIsSetizen
import com.example.ui.theme.setizenGlass

@Composable
fun MusicPlayerDialog(
    audioState: AudioQueueState,
    folderOptions: List<MusicFolderOption>,
    onSelectFolder: (MusicFolderOption) -> Unit,
    onAddMusicFolder: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onPlayTrackAt: (Int) -> Unit,
    onMoveTrack: (Int, Int) -> Unit,
    onRemoveTrack: (String) -> Unit,
    onStop: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isSetizen = LocalIsSetizen.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = if (isSetizen) Color.Transparent else MaterialTheme.colorScheme.surface,
            tonalElevation = if (isSetizen) 0.dp else 6.dp,
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth(0.94f)
                .padding(vertical = 18.dp)
                .setizenGlass(shape = RoundedCornerShape(24.dp), tintAlpha = 0.7f),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (audioState.isPlaying) {
                            AnimatedEqualizerBars(isPlaying = true, tint = MaterialTheme.colorScheme.primary)
                        } else {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Background Music", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            audioState.activeFolderName?.let { "Folder: $it · ${audioState.tracks.size} song(s)" }
                                ?: "Pick a shared Drive folder to play songs",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.tvFocusRing().testTag("music_player_close")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                // Shared folder source chips
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    folderOptions.forEach { option ->
                        val active = audioState.activeFolderId == option.folderId
                        FilterChip(
                            selected = active,
                            onClick = { onSelectFolder(option) },
                            leadingIcon = {
                                Icon(
                                    if (option.folderRole == FolderRole.MUSIC) Icons.Rounded.LibraryMusic else Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text("${option.label} (${option.tracks.size})") },
                            modifier = Modifier.tvFocusRing(RoundedCornerShape(8.dp)),
                        )
                    }
                    OutlinedButton(
                        onClick = onAddMusicFolder,
                        modifier = Modifier.tvFocusRing(RoundedCornerShape(50)).testTag("music_add_folder_btn"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Music Folder")
                    }
                }

                if (audioState.tracks.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Rounded.LibraryMusic,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp),
                            )
                            Text("No songs queued yet", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (folderOptions.isEmpty()) {
                                    "Add a Google Drive folder containing MP3, M4A, FLAC, WAV, or OGG files."
                                } else {
                                    "Tap any shared folder chip above to start background playback across all tabs."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    return@Column
                }

                // Now Playing Card
                val track = audioState.currentTrack
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    track?.name ?: "Select a song",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${track?.albumName.orEmpty()} · ${audioState.currentIndex + 1}/${audioState.tracks.size}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            if (audioState.isBuffering) {
                                Text("Buffering…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }

                        if (!audioState.errorMessage.isNullOrBlank()) {
                            Text(
                                audioState.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }

                        // Seek slider
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                GalleryLogic.formatVideoDuration(audioState.positionMs) ?: "0:00",
                                style = MaterialTheme.typography.labelSmall,
                            )
                            Slider(
                                value = if (audioState.durationMs > 0L) {
                                    (audioState.positionMs.toFloat() / audioState.durationMs.toFloat()).coerceIn(0f, 1f)
                                } else 0f,
                                onValueChange = { frac ->
                                    if (audioState.durationMs > 0L) onSeekTo((frac * audioState.durationMs).toLong())
                                },
                                modifier = Modifier.weight(1f).padding(horizontal = 8.dp).testTag("music_seek_slider"),
                            )
                            Text(
                                GalleryLogic.formatVideoDuration(audioState.durationMs) ?: "--:--",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }

                        // Transport controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = onToggleShuffle, modifier = Modifier.tvFocusRing().testTag("music_shuffle_btn")) {
                                Icon(
                                    Icons.Rounded.Shuffle,
                                    contentDescription = "Toggle shuffle",
                                    tint = if (audioState.shuffle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = onPrevious, modifier = Modifier.tvFocusRing().testTag("music_prev_btn")) {
                                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous song", modifier = Modifier.size(30.dp))
                            }
                            Surface(
                                onClick = onPlayPause,
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(54.dp).tvFocusRing(CircleShape).testTag("music_play_pause_btn"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (audioState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (audioState.isPlaying) "Pause" else "Play",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                            }
                            IconButton(onClick = onNext, modifier = Modifier.tvFocusRing().testTag("music_next_btn")) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "Next song", modifier = Modifier.size(30.dp))
                            }
                            IconButton(onClick = onCycleRepeat, modifier = Modifier.tvFocusRing().testTag("music_repeat_btn")) {
                                Icon(
                                    imageVector = if (audioState.repeatMode == AudioRepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                    contentDescription = "Repeat: ${audioState.repeatMode.label}",
                                    tint = if (audioState.repeatMode != AudioRepeatMode.OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        // Volume + Stop row
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onToggleMute, modifier = Modifier.tvFocusRing()) {
                                Icon(
                                    if (audioState.isMuted || audioState.volume == 0f) Icons.AutoMirrored.Rounded.VolumeOff
                                    else Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = if (audioState.isMuted) "Unmute" else "Mute",
                                )
                            }
                            Slider(
                                value = if (audioState.isMuted) 0f else audioState.volume,
                                onValueChange = onVolumeChange,
                                modifier = Modifier.weight(1f).testTag("music_volume_slider"),
                            )
                            IconButton(onClick = onStop, modifier = Modifier.tvFocusRing().testTag("music_stop_btn")) {
                                Icon(Icons.Rounded.Stop, contentDescription = "Stop music", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    "Up Next Queue (${audioState.tracks.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // Reorderable Queue List (Up/Down/Remove works seamlessly on Touch + Android TV D-pad)
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    itemsIndexed(audioState.tracks, key = { _, item -> item.id }) { idx, item ->
                        val isCurrent = idx == audioState.currentIndex
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .tvFocusRing(RoundedCornerShape(12.dp))
                                .clickable { onPlayTrackAt(idx) },
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(24.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        item.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        GalleryLogic.formatFileSize(item.sizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(
                                    onClick = { if (idx > 0) onMoveTrack(idx, idx - 1) },
                                    enabled = idx > 0,
                                    modifier = Modifier.tvFocusRing(),
                                ) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { if (idx < audioState.tracks.lastIndex) onMoveTrack(idx, idx + 1) },
                                    enabled = idx < audioState.tracks.lastIndex,
                                    modifier = Modifier.tvFocusRing(),
                                ) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { onRemoveTrack(item.id) },
                                    modifier = Modifier.tvFocusRing(),
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove from queue", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

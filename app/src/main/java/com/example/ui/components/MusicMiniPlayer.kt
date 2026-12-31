package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AudioQueueState
import com.example.ui.theme.AnimatedEqualizerBars
import com.example.ui.theme.LocalIsSetizen
import com.example.ui.theme.setizenGlass

/**
 * Compact persistent mini-player docked above navigation whenever a background music queue is active.
 */
@Composable
fun MusicMiniPlayer(
    audioState: AudioQueueState,
    onOpenFullPlayer: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = audioState.currentTrack ?: return
    val isSetizen = LocalIsSetizen.current

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSetizen) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = if (isSetizen) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = if (isSetizen) 0.dp else 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .setizenGlass(shape = RoundedCornerShape(16.dp), tintAlpha = 0.56f)
            .tvFocusRing(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenFullPlayer)
            .testTag("music_mini_player"),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedEqualizerBars(
                    isPlaying = audioState.isPlaying,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = audioState.activeFolderName ?: "Shared Folder Music",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onPlayPause,
                    modifier = Modifier.tvFocusRing().testTag("mini_player_play_pause"),
                ) {
                    Icon(
                        imageVector = if (audioState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (audioState.isPlaying) "Pause music" else "Play music",
                    )
                }
                IconButton(
                    onClick = onNext,
                    modifier = Modifier.tvFocusRing().testTag("mini_player_next"),
                ) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next song")
                }
                IconButton(
                    onClick = onStop,
                    modifier = Modifier.tvFocusRing().testTag("mini_player_close"),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Stop music")
                }
            }
            val progress = if (audioState.durationMs > 0L) {
                (audioState.positionMs.toFloat() / audioState.durationMs.toFloat()).coerceIn(0f, 1f)
            } else 0f
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
            )
        }
    }
}

package com.example.ui.viewer

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.FolderRole
import com.example.data.model.MusicFolderOption
import com.example.data.model.SlideshowConfig
import com.example.ui.components.tvFocusRing
import com.example.ui.theme.LocalIsSetizen
import com.example.ui.theme.setizenGlass
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private data class FadeColorPreset(val name: String, val hex: Long)

private val FadeColorPresets = listOf(
    FadeColorPreset("Black", 0xFF000000L),
    FadeColorPreset("Cream", 0xFFF5EFE6L),
    FadeColorPreset("White", 0xFFFFFFFFL),
    FadeColorPreset("Navy", 0xFF0C1A3AL),
    FadeColorPreset("Cyan", 0xFF003B4AL),
    FadeColorPreset("Magenta", 0xFF3E0A29L),
    FadeColorPreset("Graphite", 0xFF202226L),
)

@Composable
fun SlideshowStudioDialog(
    initialConfig: SlideshowConfig,
    musicFolderOptions: List<MusicFolderOption>,
    photoCount: Int,
    onAddMusicFolder: () -> Unit,
    onOpenQueueEditor: (SlideshowConfig) -> Unit,
    onSaveConfig: (SlideshowConfig) -> Unit,
    onStartSlideshow: (SlideshowConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    val isSetizen = LocalIsSetizen.current
    var draft by remember(initialConfig) { mutableStateOf(initialConfig) }

    // Ensure selected music folder defaults to first available when toggling ON
    val effectiveFolderId = remember(draft.musicFolderId, musicFolderOptions) {
        draft.musicFolderId?.takeIf { id -> musicFolderOptions.any { it.folderId == id } }
            ?: musicFolderOptions.firstOrNull { it.tracks.isNotEmpty() }?.folderId
            ?: musicFolderOptions.firstOrNull()?.folderId
    }

    // Live dissolve preview animation cycling between two gradients through chosen fade color
    var showSecondScene by remember { mutableStateOf(false) }
    var fadeOverlayOn by remember { mutableStateOf(false) }
    LaunchedEffect(draft.fadeDurationMs, draft.fadeColorHex) {
        while (true) {
            delay(1700L)
            if (draft.fadeDurationMs > 0) {
                fadeOverlayOn = true
                delay((draft.fadeDurationMs / 2L).coerceAtLeast(80L))
                showSecondScene = !showSecondScene
                fadeOverlayOn = false
                delay((draft.fadeDurationMs / 2L).coerceAtLeast(80L))
            } else {
                showSecondScene = !showSecondScene
            }
        }
    }

    val fadeAlpha by animateFloatAsState(
        targetValue = if (fadeOverlayOn) 1f else 0f,
        animationSpec = tween(durationMillis = (draft.fadeDurationMs / 2).coerceAtLeast(60)),
        label = "preview_fade_alpha",
    )
    val animatedFadeColor by animateColorAsState(
        targetValue = Color(draft.fadeColorHex),
        animationSpec = tween(220),
        label = "preview_fade_color",
    )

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
                .setizenGlass(shape = RoundedCornerShape(24.dp), tintAlpha = 0.68f),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Slideshow, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Slideshow Studio", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "$photoCount item(s) ready · Customize timing, fade & music",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.tvFocusRing().testTag("slideshow_studio_close")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                // Live Dissolve Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (showSecondScene) {
                                Brush.linearGradient(listOf(Color(0xFF283E51), Color(0xFF4B79A1)))
                            } else {
                                Brush.linearGradient(listOf(Color(0xFF5D4157), Color(0xFFA8CABA)))
                            }
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (showSecondScene) "Memory Frame 02" else "Memory Frame 01",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(fadeAlpha)
                            .background(animatedFadeColor)
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.45f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp),
                    ) {
                        Text(
                            text = if (draft.fadeDurationMs == 0) "Cut" else "${draft.fadeDurationMs}ms fade",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                // Slide Visibility Duration
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Visible Duration per Slide", style = MaterialTheme.typography.titleSmall)
                        Text("${draft.intervalSeconds}s", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = draft.intervalSeconds.toFloat(),
                        onValueChange = { draft = draft.copy(intervalSeconds = it.roundToInt().coerceIn(2, 30)) },
                        valueRange = 2f..30f,
                        steps = 27,
                        modifier = Modifier.testTag("slideshow_interval_slider"),
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(2, 3, 5, 8, 12, 20, 30).forEach { sec ->
                            FilterChip(
                                selected = draft.intervalSeconds == sec,
                                onClick = { draft = draft.copy(intervalSeconds = sec) },
                                label = { Text("${sec}s") },
                                modifier = Modifier.tvFocusRing(RoundedCornerShape(8.dp)),
                            )
                        }
                    }
                }

                // Fade Transition Duration
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Fade Transition Speed", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (draft.fadeDurationMs == 0) "Instant Cut" else "${draft.fadeDurationMs} ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Slider(
                        value = draft.fadeDurationMs.toFloat(),
                        onValueChange = {
                            val snapped = ((it / 50f).roundToInt() * 50).coerceIn(0, 1500)
                            draft = draft.copy(fadeDurationMs = snapped)
                        },
                        valueRange = 0f..1500f,
                        modifier = Modifier.testTag("slideshow_fade_duration_slider"),
                    )
                }

                // Fade Color Picker Swatches
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Fade Color", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FadeColorPresets.forEach { preset ->
                            val selected = draft.fadeColorHex == preset.hex
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .tvFocusRing(RoundedCornerShape(10.dp))
                                    .clickable { draft = draft.copy(fadeColorHex = preset.hex) }
                                    .padding(4.dp)
                                    .testTag("fade_color_${preset.name.lowercase()}"),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(Color(preset.hex))
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                            shape = CircleShape,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (selected) {
                                        val checkTint = if (preset.hex == 0xFFFFFFFFL || preset.hex == 0xFFF5EFE6L) Color.Black else Color.White
                                        Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = checkTint, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(preset.name, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                // Slide Order, Ken Burns Motion & Captions Chips
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = draft.shuffle,
                        onClick = { draft = draft.copy(shuffle = !draft.shuffle) },
                        leadingIcon = { Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Shuffle slides") },
                        modifier = Modifier.tvFocusRing(RoundedCornerShape(8.dp)),
                    )
                    FilterChip(
                        selected = draft.repeat,
                        onClick = { draft = draft.copy(repeat = !draft.repeat) },
                        leadingIcon = { Icon(Icons.Rounded.Repeat, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Loop slideshow") },
                        modifier = Modifier.tvFocusRing(RoundedCornerShape(8.dp)),
                    )
                    FilterChip(
                        selected = draft.kenBurnsEnabled,
                        onClick = { draft = draft.copy(kenBurnsEnabled = !draft.kenBurnsEnabled) },
                        label = { Text("Ken Burns zoom") },
                        modifier = Modifier.tvFocusRing(RoundedCornerShape(8.dp)).testTag("slideshow_ken_burns_chip"),
                    )
                    FilterChip(
                        selected = draft.showCaptions,
                        onClick = { draft = draft.copy(showCaptions = !draft.showCaptions) },
                        label = { Text("Show captions") },
                        modifier = Modifier.tvFocusRing(RoundedCornerShape(8.dp)).testTag("slideshow_captions_chip"),
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Background Music Toggle + Shared Folder Source Picker
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Background Music", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Play songs from a shared Google Drive folder",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = draft.musicEnabled,
                        onCheckedChange = { enabled ->
                            draft = draft.copy(
                                musicEnabled = enabled,
                                musicFolderId = if (enabled) effectiveFolderId else draft.musicFolderId,
                            )
                        },
                        modifier = Modifier.testTag("slideshow_music_toggle"),
                    )
                }

                if (draft.musicEnabled) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (musicFolderOptions.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        "No audio files found in your connected folders yet.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            onSaveConfig(draft)
                                            onAddMusicFolder()
                                        },
                                        modifier = Modifier.tvFocusRing(RoundedCornerShape(50)).testTag("slideshow_add_music_folder"),
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Add Music Folder")
                                    }
                                }
                            }
                        } else {
                            Text("Choose Song Folder", style = MaterialTheme.typography.labelLarge)
                            musicFolderOptions.forEach { option ->
                                val selected = effectiveFolderId == option.folderId
                                Surface(
                                    onClick = { draft = draft.copy(musicFolderId = option.folderId) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                    else MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    ),
                                    modifier = Modifier.fillMaxWidth().tvFocusRing(RoundedCornerShape(14.dp)),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            Icons.Rounded.LibraryMusic,
                                            contentDescription = null,
                                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(option.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            val roleTag = if (option.folderRole == FolderRole.MUSIC) "Music Folder" else "Shared Folder"
                                            Text(
                                                "${option.tracks.size} song(s) · $roleTag",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        if (selected) {
                                            Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FilterChip(
                                    selected = draft.musicShuffle,
                                    onClick = { draft = draft.copy(musicShuffle = !draft.musicShuffle) },
                                    leadingIcon = { Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text(if (draft.musicShuffle) "Shuffle songs" else "Folder order") },
                                    modifier = Modifier.tvFocusRing(RoundedCornerShape(8.dp)),
                                )
                                OutlinedButton(
                                    onClick = {
                                        val finalized = draft.copy(musicFolderId = effectiveFolderId)
                                        onSaveConfig(finalized)
                                        onOpenQueueEditor(finalized)
                                    },
                                    modifier = Modifier.tvFocusRing(RoundedCornerShape(50)).testTag("slideshow_open_queue_btn"),
                                ) {
                                    Icon(Icons.Rounded.QueueMusic, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Advanced Queue")
                                }
                                OutlinedButton(
                                    onClick = {
                                        onSaveConfig(draft.copy(musicFolderId = effectiveFolderId))
                                        onAddMusicFolder()
                                    },
                                    modifier = Modifier.tvFocusRing(RoundedCornerShape(50)),
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Folder")
                                }
                            }
                        }
                    }
                }

                // Final Done -> Start Slideshow
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = {
                            val finalized = draft.copy(musicFolderId = effectiveFolderId)
                            onSaveConfig(finalized)
                            onDismiss()
                        },
                        modifier = Modifier.tvFocusRing(RoundedCornerShape(50)),
                    ) {
                        Text("Save Only")
                    }
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = {
                            val finalized = draft.copy(musicFolderId = effectiveFolderId)
                            onStartSlideshow(finalized)
                        },
                        modifier = Modifier.tvFocusRing(RoundedCornerShape(50)).testTag("slideshow_done_start_btn"),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Done · Start Slideshow")
                    }
                }
            }
        }
    }
}

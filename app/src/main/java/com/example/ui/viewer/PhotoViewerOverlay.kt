package com.example.ui.viewer

import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.auth.findActivity
import com.example.data.logic.GalleryLogic
import com.example.data.model.AudioQueueState
import com.example.data.model.MediaFlags
import com.example.data.model.MediaItem
import com.example.data.model.MediaKind
import com.example.data.model.SlideshowConfig
import com.example.ui.components.DriveMediaImage
import com.example.ui.components.InfoPanelOverlayHost
import com.example.ui.components.tvFocusRing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import kotlin.random.Random

/**
 * Fullscreen Photo Viewer & Slideshow with:
 * - Rotate left/right (90° increments)
 * - Flip horizontally/vertically
 * - Pinch zoom, double-tap zoom, pan, fit-to-screen reset
 * - Previous/Next buttons + Android TV D-pad Left/Right/Center/Back
 * - Auto-play Slideshow with pause/resume, adjustable interval (2/3/5/8/12s), shuffle & repeat
 * - Favorite, Archive, Trash, Add to Album, Download, and Details Info Panel
 */
@Composable
fun PhotoViewerOverlay(
    items: List<MediaItem>,
    activeItem: MediaItem,
    flags: MediaFlags?,
    isWideScreen: Boolean,
    showInfoPanel: Boolean,
    startInSlideshow: Boolean,
    slideshowConfig: SlideshowConfig,
    audioState: AudioQueueState = AudioQueueState(),
    onUpdateSlideshowConfig: (SlideshowConfig) -> Unit,
    onOpenSlideshowStudio: () -> Unit = {},
    onToggleMusicPlayPause: () -> Unit = {},
    onNextMusicTrack: () -> Unit = {},
    onToggleMusicMute: () -> Unit = {},
    onOpenMusicQueue: () -> Unit = {},
    onSelectItem: (String) -> Unit,
    onClose: () -> Unit,
    onToggleInfo: () -> Unit,
    onCloseInfo: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleArchive: () -> Unit,
    onMoveToTrash: () -> Unit,
    onAddToAlbum: () -> Unit,
    onDownload: () -> Unit,
    onAddReaction: (String) -> Unit = {},
    onSaveNote: (String) -> Unit = {},
    onSlideshowActiveChanged: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(context) { context.findActivity() }
    val scope = rememberCoroutineScope()
    val currentIndex = remember(items, activeItem.id) {
        items.indexOfFirst { it.id == activeItem.id }.coerceAtLeast(0)
    }

    var controlsVisible by remember { mutableStateOf(!startInSlideshow) }
    var isSlideshowActive by remember { mutableStateOf(startInSlideshow) }
    var showSlideshowOptions by remember { mutableStateOf(false) }

    // Keep screen awake during active slideshow
    DisposableEffect(isSlideshowActive, activity, view) {
        if (isSlideshowActive) {
            view.keepScreenOn = true
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            view.keepScreenOn = false
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    LaunchedEffect(isSlideshowActive) {
        onSlideshowActiveChanged(isSlideshowActive)
    }
    var stageFocused by remember { mutableStateOf(false) }
    var isTransitionFading by remember { mutableStateOf(false) }
    val stageFocusRequester = remember { FocusRequester() }

    val fadeColor = remember(slideshowConfig.fadeColorHex) { Color(slideshowConfig.fadeColorHex) }
    val fadeHalfMs = remember(slideshowConfig.fadeDurationMs) { (slideshowConfig.fadeDurationMs / 2).coerceAtLeast(0) }
    val fadeOverlayAlpha by animateFloatAsState(
        targetValue = if (isTransitionFading) 1f else 0f,
        animationSpec = tween(durationMillis = fadeHalfMs.coerceAtLeast(1)),
        label = "slideshow_fade_veil",
    )

    var rotationDeg by remember(activeItem.id) { mutableFloatStateOf(0f) }
    var flipH by remember(activeItem.id) { mutableStateOf(false) }
    var flipV by remember(activeItem.id) { mutableStateOf(false) }
    var scale by remember(activeItem.id) { mutableFloatStateOf(1f) }
    var offset by remember(activeItem.id) { mutableStateOf(Offset.Zero) }
    var shuffleHistory by remember { mutableIntStateOf(0) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var kenBurnsStarted by remember(activeItem.id, isSlideshowActive, slideshowConfig.kenBurnsEnabled) { mutableStateOf(false) }
    LaunchedEffect(activeItem.id, isSlideshowActive, slideshowConfig.kenBurnsEnabled) {
        if (isSlideshowActive && slideshowConfig.kenBurnsEnabled) {
            delay(40L)
            kenBurnsStarted = true
        }
    }
    val kenBurnsScale by animateFloatAsState(
        targetValue = if (isSlideshowActive && slideshowConfig.kenBurnsEnabled && kenBurnsStarted) 1.09f else 1f,
        animationSpec = tween(durationMillis = (slideshowConfig.intervalSeconds * 1000).coerceAtLeast(1500), easing = LinearEasing),
        label = "ken_burns_scale",
    )
    val kenBurnsPanSign = remember(activeItem.id) { if (activeItem.id.hashCode() % 2 == 0) 1f else -1f }
    val kenBurnsTx by animateFloatAsState(
        targetValue = if (isSlideshowActive && slideshowConfig.kenBurnsEnabled && kenBurnsStarted) 18f * kenBurnsPanSign else 0f,
        animationSpec = tween(durationMillis = (slideshowConfig.intervalSeconds * 1000).coerceAtLeast(1500), easing = LinearEasing),
        label = "ken_burns_tx",
    )

    val transitionToItem: (String) -> Unit = { targetId ->
        if (fadeHalfMs > 0 && isSlideshowActive) {
            scope.launch {
                isTransitionFading = true
                delay(fadeHalfMs.toLong())
                onSelectItem(targetId)
                delay(32L)
                isTransitionFading = false
            }
        } else {
            onSelectItem(targetId)
        }
    }

    val navigateNext: () -> Unit = {
        if (items.size > 1) {
            val nextIdx = if (slideshowConfig.shuffle && isSlideshowActive) {
                var candidate = Random.nextInt(items.size)
                if (candidate == currentIndex) candidate = (currentIndex + 1) % items.size
                shuffleHistory++
                candidate
            } else if (currentIndex + 1 < items.size) {
                currentIndex + 1
            } else if (slideshowConfig.repeat) {
                0
            } else {
                isSlideshowActive = false
                currentIndex
            }
            if (nextIdx != currentIndex) transitionToItem(items[nextIdx].id)
        }
    }

    val navigatePrev: () -> Unit = {
        if (items.size > 1) {
            val prevIdx = if (currentIndex - 1 >= 0) currentIndex - 1 else if (slideshowConfig.repeat) items.lastIndex else 0
            if (prevIdx != currentIndex) transitionToItem(items[prevIdx].id)
        }
    }

    val resetTransform: () -> Unit = {
        rotationDeg = 0f
        flipH = false
        flipV = false
        scale = 1f
        offset = Offset.Zero
    }

    // Slideshow auto-advance loop (videos advance when ExoPlayer finishes in VideoPlayerOverlay)
    LaunchedEffect(isSlideshowActive, slideshowConfig.intervalSeconds, slideshowConfig.shuffle, slideshowConfig.repeat, activeItem.id, items.size) {
        if (isSlideshowActive && activeItem.kind == MediaKind.PHOTO && items.size > 1) {
            delay(slideshowConfig.intervalSeconds * 1000L)
            if (isSlideshowActive) {
                navigateNext()
            }
        }
    }

    BackHandler {
        when {
            showInfoPanel -> onCloseInfo()
            isSlideshowActive -> isSlideshowActive = false
            else -> onClose()
        }
    }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val nextScale = (scale * zoomChange).coerceIn(1f, 5f)
        scale = nextScale
        offset = if (nextScale > 1.01f) {
            Offset(
                x = (offset.x + panChange.x).coerceIn(-1200f, 1200f),
                y = (offset.y + panChange.y).coerceIn(-1200f, 1200f),
            )
        } else {
            Offset.Zero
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
                            isSlideshowActive = !isSlideshowActive; true
                        }
                        Key.MediaPlay -> {
                            isSlideshowActive = true; true
                        }
                        Key.MediaPause -> {
                            isSlideshowActive = false; true
                        }
                        Key.MediaNext, Key.PageDown, Key.ChannelUp -> {
                            navigateNext(); true
                        }
                        Key.MediaPrevious, Key.PageUp, Key.ChannelDown -> {
                            navigatePrev(); true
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
                        Key.DirectionLeft -> {
                            if (!controlsVisible || stageFocused) {
                                navigatePrev(); true
                            } else false
                        }
                        Key.DirectionRight -> {
                            if (!controlsVisible || stageFocused) {
                                navigateNext(); true
                            } else false
                        }
                        Key.DirectionCenter, Key.Enter -> {
                            if (!controlsVisible || stageFocused) {
                                controlsVisible = !controlsVisible
                                true
                            } else false
                        }
                        else -> false
                    }
                } else false
            },
    ) {
        // Main image stage with gesture zoom/pan, double-tap zoom, rotate & flip
        Box(
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(stageFocusRequester)
                .onFocusChanged { stageFocused = it.isFocused }
                .focusable()
                .transformable(state = transformState, canPan = { scale > 1.01f })
                .pointerInput(activeItem.id) {
                    detectTapGestures(
                        onTap = { controlsVisible = !controlsVisible },
                        onDoubleTap = {
                            if (scale > 1.2f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.5f
                            }
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            DriveMediaImage(
                item = activeItem,
                sizePx = 1800,
                contentScale = ContentScale.Fit,
                allowHighResFallback = true,
                contentDescription = activeItem.name,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val kbS = if (scale <= 1.01f) kenBurnsScale else 1f
                        val kbX = if (scale <= 1.01f) kenBurnsTx else 0f
                        scaleX = scale * kbS * (if (flipH) -1f else 1f)
                        scaleY = scale * kbS * (if (flipV) -1f else 1f)
                        rotationZ = rotationDeg
                        translationX = offset.x + kbX
                        translationY = offset.y
                    },
            )
            // Customizable dissolve color veil
            if (fadeOverlayAlpha > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(fadeOverlayAlpha)
                        .background(fadeColor),
                )
            }
        }

        // Minimal slideshow caption pill when controls hidden
        AnimatedVisibility(
            visible = isSlideshowActive && !controlsVisible && slideshowConfig.showCaptions,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 24.dp, bottom = 28.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.Black.copy(alpha = 0.5f),
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Text(
                        text = GalleryLogic.formatMediaDate(activeItem.capturedAtMs),
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                    )
                    Text(
                        text = flags?.note?.takeIf { it.isNotBlank() } ?: "${activeItem.albumName} · ${activeItem.memberName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Prev / Next side arrows on wide screens or when controls visible
        AnimatedVisibility(
            visible = controlsVisible && items.size > 1,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.CenterStart),
        ) {
            Surface(
                onClick = navigatePrev,
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.45f),
                modifier = Modifier
                    .padding(start = 12.dp)
                    .size(48.dp)
                    .tvFocusRing(CircleShape)
                    .testTag("viewer_prev_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.NavigateBefore,
                        contentDescription = "Previous",
                        tint = Color.White,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = controlsVisible && items.size > 1,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            Surface(
                onClick = navigateNext,
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.45f),
                modifier = Modifier
                    .padding(end = 12.dp)
                    .size(48.dp)
                    .tvFocusRing(CircleShape)
                    .testTag("viewer_next_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.NavigateNext,
                        contentDescription = "Next",
                        tint = Color.White,
                    )
                }
            }
        }

        // Top Bar Overlay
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
                    .padding(top = topInset + 6.dp, start = 4.dp, end = 8.dp, bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .tvFocusRing()
                        .testTag("viewer_close_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    Text(
                        text = activeItem.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${GalleryLogic.formatMediaDate(activeItem.capturedAtMs)} · ${activeItem.memberName}" +
                            if (items.size > 1) " · ${currentIndex + 1}/${items.size}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.tvFocusRing().testTag("viewer_favorite_button"),
                ) {
                    val isFav = flags?.favorite == true
                    Icon(
                        imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isFav) "Remove favorite" else "Favorite",
                        tint = if (isFav) Color(0xFFF28B82) else Color.White,
                    )
                }
                IconButton(
                    onClick = {
                        isSlideshowActive = !isSlideshowActive
                        if (isSlideshowActive) showSlideshowOptions = true
                    },
                    modifier = Modifier.tvFocusRing().testTag("viewer_slideshow_toggle"),
                ) {
                    Icon(
                        imageVector = if (isSlideshowActive) Icons.Rounded.Pause else Icons.Rounded.Slideshow,
                        contentDescription = if (isSlideshowActive) "Pause slideshow" else "Start slideshow",
                        tint = if (isSlideshowActive) MaterialTheme.colorScheme.primary else Color.White,
                    )
                }
                IconButton(
                    onClick = onToggleInfo,
                    modifier = Modifier.tvFocusRing().testTag("viewer_info_button"),
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = "Details", tint = Color.White)
                }
            }
        }

        // Bottom Controls Overlay (Rotate, Flip, Fit, Slideshow Settings, Album, Archive, Download, Trash)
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
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))))
                    .padding(top = 24.dp, bottom = bottomInset + 8.dp),
            ) {
                if (showSlideshowOptions || isSlideshowActive) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            onClick = { isSlideshowActive = !isSlideshowActive },
                            shape = RoundedCornerShape(50),
                            color = if (isSlideshowActive) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.16f),
                            modifier = Modifier.tvFocusRing(RoundedCornerShape(50)).testTag("slideshow_play_pause_chip"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (isSlideshowActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = if (isSlideshowActive) MaterialTheme.colorScheme.onPrimary else Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (isSlideshowActive) "Playing" else "Paused",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSlideshowActive) MaterialTheme.colorScheme.onPrimary else Color.White,
                                )
                            }
                        }

                        listOf(2, 3, 5, 8, 12).forEach { sec ->
                            FilterChip(
                                selected = slideshowConfig.intervalSeconds == sec,
                                onClick = { onUpdateSlideshowConfig(slideshowConfig.copy(intervalSeconds = sec)) },
                                label = { Text("${sec}s") },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color.White.copy(alpha = 0.14f),
                                    labelColor = Color.White,
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                                modifier = Modifier.tvFocusRing(RoundedCornerShape(8.dp)),
                            )
                        }

                        FilterChip(
                            selected = slideshowConfig.shuffle,
                            onClick = { onUpdateSlideshowConfig(slideshowConfig.copy(shuffle = !slideshowConfig.shuffle)) },
                            leadingIcon = { Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Shuffle") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color.White.copy(alpha = 0.14f),
                                labelColor = Color.White,
                                iconColor = Color.White,
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            modifier = Modifier.tvFocusRing(RoundedCornerShape(8.dp)),
                        )

                        FilterChip(
                            selected = slideshowConfig.repeat,
                            onClick = { onUpdateSlideshowConfig(slideshowConfig.copy(repeat = !slideshowConfig.repeat)) },
                            leadingIcon = { Icon(Icons.Rounded.Repeat, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Repeat") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color.White.copy(alpha = 0.14f),
                                labelColor = Color.White,
                                iconColor = Color.White,
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            modifier = Modifier.tvFocusRing(RoundedCornerShape(8.dp)),
                        )

                        FilterChip(
                            selected = false,
                            onClick = onOpenSlideshowStudio,
                            leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Studio") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color.White.copy(alpha = 0.16f),
                                labelColor = Color.White,
                                iconColor = Color.White,
                            ),
                            modifier = Modifier.tvFocusRing(RoundedCornerShape(8.dp)).testTag("viewer_open_slideshow_studio"),
                        )

                        if (audioState.tracks.isNotEmpty()) {
                            FilterChip(
                                selected = audioState.isPlaying,
                                onClick = onToggleMusicPlayPause,
                                leadingIcon = {
                                    Icon(
                                        if (audioState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = { Text(audioState.currentTrack?.name?.take(18) ?: "Music") },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color.White.copy(alpha = 0.16f),
                                    labelColor = Color.White,
                                    iconColor = Color.White,
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                                modifier = Modifier.tvFocusRing(RoundedCornerShape(8.dp)),
                            )
                            IconButton(
                                onClick = onNextMusicTrack,
                                modifier = Modifier.tvFocusRing(),
                            ) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "Next song", tint = Color.White)
                            }
                            IconButton(
                                onClick = onToggleMusicMute,
                                modifier = Modifier.tvFocusRing(),
                            ) {
                                Icon(
                                    if (audioState.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = if (audioState.isMuted) "Unmute music" else "Mute music",
                                    tint = Color.White,
                                )
                            }
                            IconButton(
                                onClick = onOpenMusicQueue,
                                modifier = Modifier.tvFocusRing(),
                            ) {
                                Icon(Icons.Rounded.MusicNote, contentDescription = "Open music queue", tint = Color.White)
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                ) {
                    if (activeItem.kind == MediaKind.PHOTO) {
                        ViewerActionButton(Icons.AutoMirrored.Rounded.RotateLeft, "Rotate left", "viewer_rotate_left") {
                            rotationDeg = (rotationDeg - 90f) % 360f
                        }
                        ViewerActionButton(Icons.AutoMirrored.Rounded.RotateRight, "Rotate right", "viewer_rotate_right") {
                            rotationDeg = (rotationDeg + 90f) % 360f
                        }
                        ViewerActionButton(Icons.Rounded.Flip, "Flip H", "viewer_flip_h") {
                            flipH = !flipH
                        }
                        ViewerActionButton(Icons.Rounded.Flip, "Flip V", "viewer_flip_v", rotateIcon90 = true) {
                            flipV = !flipV
                        }
                        ViewerActionButton(Icons.Rounded.FitScreen, "Fit", "viewer_fit_screen") {
                            resetTransform()
                        }
                    }
                    ViewerActionButton(Icons.Rounded.EditNote, "Note", "viewer_note", onClick = { showNoteDialog = true })
                    ViewerActionButton(Icons.Rounded.PlaylistAdd, "Album", "viewer_add_album", onClick = onAddToAlbum)
                    ViewerActionButton(Icons.Rounded.Download, "Save", "viewer_download", onClick = onDownload)
                    ViewerActionButton(
                        icon = if (flags?.archived == true) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                        label = if (flags?.archived == true) "Unarchive" else "Archive",
                        tag = "viewer_archive",
                        onClick = onToggleArchive,
                    )
                    ViewerActionButton(Icons.Rounded.DeleteOutline, "Trash", "viewer_trash", onClick = onMoveToTrash)
                }
                // Compact family reaction bar inside viewer controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf("❤️", "😂", "😍", "🎉", "🙏").forEach { emoji ->
                        val count = flags?.reactions?.get(emoji) ?: 0
                        Surface(
                            onClick = { onAddReaction(emoji) },
                            shape = RoundedCornerShape(50),
                            color = if (count > 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.14f),
                            modifier = Modifier.tvFocusRing(RoundedCornerShape(50)).testTag("react_$emoji"),
                        ) {
                            Text(
                                text = if (count > 0) "$emoji $count" else emoji,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }

        if (showNoteDialog) {
            var draftNote by remember(activeItem.id, flags?.note) { mutableStateOf(flags?.note.orEmpty()) }
            AlertDialog(
                onDismissRequest = { showNoteDialog = false },
                title = { Text("Memory Note") },
                text = {
                    OutlinedTextField(
                        value = draftNote,
                        onValueChange = { if (it.length <= 240) draftNote = it },
                        label = { Text("Short family caption (optional)") },
                        placeholder = { Text("e.g. Grandma's 70th dinner!") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("viewer_note_input"),
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onSaveNote(draftNote.trim())
                            showNoteDialog = false
                        },
                        modifier = Modifier.tvFocusRing().testTag("viewer_note_save_btn"),
                    ) {
                        Text("Save Note")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showNoteDialog = false }, modifier = Modifier.tvFocusRing()) {
                        Text("Cancel")
                    }
                },
            )
        }

        // Info Panel Overlay
        if (showInfoPanel) {
            InfoPanelOverlayHost(
                item = activeItem,
                isWideScreen = isWideScreen,
                onClose = onCloseInfo,
                flags = flags,
            )
        }
    }
}

@Composable
private fun ViewerActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tag: String,
    rotateIcon90: Boolean = false,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .tvFocusRing(RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(tag),
    ) {
        Box(
            modifier = Modifier.size(36.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer { rotationZ = if (rotateIcon90) 90f else 0f },
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.88f),
        )
    }
}

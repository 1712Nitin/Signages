package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyRowItems
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.logic.GalleryLogic
import com.example.data.model.DateSection
import com.example.data.model.IndexProgress
import com.example.data.model.MediaFlags
import com.example.data.model.MediaItem
import com.example.data.model.MediaKind
import com.example.ui.components.DriveMediaImage
import com.example.ui.components.tvFocusRing
import com.example.ui.theme.LocalIsSetizen
import com.example.ui.theme.setizenGlass
import java.util.Calendar

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhotosTimelineScreen(
    sections: List<DateSection>,
    visibleItems: List<MediaItem>,
    mediaFlags: Map<String, MediaFlags>,
    selectedIds: Set<String>,
    isSelectionMode: Boolean,
    hasConnectedFolders: Boolean,
    needsDriveAuth: Boolean,
    isIndexing: Boolean,
    indexProgress: IndexProgress?,
    syncWarnings: List<String>,
    syncError: String?,
    columnCount: Int,
    onItemClick: (MediaItem) -> Unit,
    onItemLongClick: (MediaItem) -> Unit,
    onConnectFolders: () -> Unit,
    onReconnectDrive: () -> Unit,
    onStartSlideshow: () -> Unit,
    onOpenSetupGuide: () -> Unit,
    onEnterSelectionMode: (() -> Unit)? = null,
    onStartMemoriesSlideshow: ((List<MediaItem>) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (needsDriveAuth) {
        EmptyStateCard(
            icon = Icons.Rounded.CloudQueue,
            title = "Connect read-only Google Drive",
            body = "Grant read-only Drive access to load your family's shared photos and videos. Nothing is ever modified or uploaded.",
            primaryLabel = "Connect Google Drive",
            onPrimaryClick = onReconnectDrive,
            secondaryLabel = "How Setup Works",
            onSecondaryClick = onOpenSetupGuide,
            modifier = modifier,
        )
        return
    }

    if (!hasConnectedFolders) {
        EmptyStateCard(
            icon = Icons.Rounded.AddPhotoAlternate,
            title = "Your family gallery is ready",
            body = "Connect one or more shared Google Drive folders to bring every family member's photos, videos, and documents together.",
            primaryLabel = "Connect Drive Folder",
            onPrimaryClick = onConnectFolders,
            secondaryLabel = "Setup Guide",
            onSecondaryClick = onOpenSetupGuide,
            modifier = modifier,
        )
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (isIndexing) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (indexProgress != null && indexProgress.currentFolderName.isNotBlank()) {
                        "Scanning \"${indexProgress.currentFolderName}\" · ${indexProgress.itemsFound} items found"
                    } else {
                        "Syncing family Google Drive folders…"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (!syncError.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = syncError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onReconnectDrive, modifier = Modifier.tvFocusRing()) {
                        Text("Retry")
                    }
                }
            }
        } else if (syncWarnings.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = syncWarnings.first(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onConnectFolders, modifier = Modifier.tvFocusRing()) {
                        Text("Fix")
                    }
                }
            }
        }

        if (visibleItems.isEmpty() && !isIndexing) {
            EmptyStateCard(
                icon = Icons.Rounded.Refresh,
                title = "No media found yet",
                body = "Make sure the connected Google Drive folders are shared as Viewer with your Google account and contain photos or videos.",
                primaryLabel = "Manage Folders",
                onPrimaryClick = onConnectFolders,
                secondaryLabel = "Rescan Drive",
                onSecondaryClick = onReconnectDrive,
            )
            return
        }

        val todayCal = androidx.compose.runtime.remember { Calendar.getInstance() }
        val curYear = todayCal.get(Calendar.YEAR)
        val curMonth = todayCal.get(Calendar.MONTH)
        val curDay = todayCal.get(Calendar.DAY_OF_MONTH)
        val onThisDay = androidx.compose.runtime.remember(visibleItems, curYear, curMonth, curDay) {
            val cal = Calendar.getInstance()
            visibleItems.filter { item ->
                if (item.capturedAtMs <= 0L) return@filter false
                cal.timeInMillis = item.capturedAtMs
                cal.get(Calendar.MONTH) == curMonth &&
                    cal.get(Calendar.DAY_OF_MONTH) == curDay &&
                    cal.get(Calendar.YEAR) < curYear
            }.take(16)
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(columnCount.coerceIn(2, 6)),
            contentPadding = PaddingValues(start = 2.dp, end = 2.dp, top = 4.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.fillMaxSize().testTag("photos_timeline_grid"),
        ) {
            // Slideshow & TV-friendly multi-select bar
            val hasPhotos = visibleItems.any { it.kind == MediaKind.PHOTO }
            if (visibleItems.isNotEmpty() && (hasPhotos || onEnterSelectionMode != null) && !isSelectionMode) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "slideshow_banner") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${visibleItems.size} items",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (onEnterSelectionMode != null) {
                                OutlinedButton(
                                    onClick = onEnterSelectionMode,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.tvFocusRing(RoundedCornerShape(50)).testTag("enter_selection_button"),
                                ) {
                                    Icon(Icons.Rounded.SelectAll, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Select")
                                }
                            }
                            if (hasPhotos) {
                                OutlinedButton(
                                    onClick = onStartSlideshow,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.tvFocusRing(RoundedCornerShape(50)).testTag("start_slideshow_button"),
                                ) {
                                    Icon(Icons.Rounded.Slideshow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Slideshow")
                                }
                            }
                        }
                    }
                }
            }

            // "On This Day" memories carousel (prior years captured on today's month & day)
            if (!isSelectionMode && onThisDay.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "on_this_day_carousel", contentType = "memories") {
                        val isSetizen = LocalIsSetizen.current
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (isSetizen) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .setizenGlass(shape = RoundedCornerShape(20.dp), tintAlpha = 0.48f),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(
                                            Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text("On This Day", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            if (onThisDay.size == 1) "1 memory" else "${onThisDay.size} memories",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (onStartMemoriesSlideshow != null) {
                                        TextButton(
                                            onClick = { onStartMemoriesSlideshow(onThisDay) },
                                            modifier = Modifier.tvFocusRing().testTag("on_this_day_play_btn"),
                                        ) {
                                            Text("Play")
                                        }
                                    }
                                }
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    lazyRowItems(onThisDay, key = { "otd_${it.id}" }) { mem ->
                                        val yr = Calendar.getInstance().apply { timeInMillis = mem.capturedAtMs }.get(Calendar.YEAR)
                                        Box(
                                            modifier = Modifier
                                                .size(width = 104.dp, height = 112.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .tvFocusRing(RoundedCornerShape(14.dp), focusedScale = 1.04f)
                                                .combinedClickable(
                                                    onClick = { onItemClick(mem) },
                                                    onLongClick = { onItemLongClick(mem) },
                                                )
                                                .testTag("memory_card_${mem.id}"),
                                        ) {
                                            DriveMediaImage(
                                                item = mem,
                                                sizePx = 320,
                                                contentScale = ContentScale.Crop,
                                                contentDescription = mem.name,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .align(Alignment.BottomCenter)
                                                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))))
                                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                            ) {
                                                Text(
                                                    text = "${curYear - yr} yr ago",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
            }

            if (isIndexing && visibleItems.isEmpty()) {
                items(columnCount * 4) {
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                }
            }

            sections.forEach { section ->
                item(
                    span = { GridItemSpan(maxLineSpan) },
                    key = "hdr_${section.key}",
                    contentType = "header",
                ) {
                    Text(
                        text = section.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                }
                items(
                    items = section.items,
                    key = { it.id },
                    contentType = { "media_tile" },
                ) { item ->
                    MediaGridTile(
                        item = item,
                        isFavorite = mediaFlags[item.id]?.favorite == true,
                        isSelected = item.id in selectedIds,
                        isSelectionMode = isSelectionMode,
                        onClick = { onItemClick(item) },
                        onLongClick = { onItemLongClick(item) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaGridTile(
    item: MediaItem,
    isFavorite: Boolean,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tileShape = if (isSelected) RoundedCornerShape(12.dp) else RoundedCornerShape(2.dp)
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .padding(if (isSelected) 6.dp else 0.dp)
            .clip(tileShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .tvFocusRing(tileShape, focusedScale = 1.04f)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .testTag("media_tile_${item.id}"),
    ) {
        DriveMediaImage(
            item = item,
            sizePx = 420,
            contentScale = ContentScale.Crop,
            contentDescription = item.name,
            modifier = Modifier.fillMaxSize(),
        )

        if (item.kind == MediaKind.VIDEO) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopEnd)
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent)))
                    .padding(6.dp),
            ) {
                Row(
                    modifier = Modifier.align(Alignment.TopEnd),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val dur = GalleryLogic.formatVideoDuration(item.durationMillis)
                    if (dur != null) {
                        Text(
                            text = dur,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                        Spacer(Modifier.width(2.dp))
                    }
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Video",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        if (isFavorite && !isSelectionMode) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = "Favorite",
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(16.dp),
            )
        }

        if (isSelectionMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.35f)),
            ) {
                Icon(
                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (isSelected) "Selected" else "Not selected",
                    tint = if (isSelected) MaterialTheme.colorScheme.primary else Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    secondaryLabel: String? = null,
    onSecondaryClick: (() -> Unit)? = null,
    isLoading: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.size(72.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(30.dp))
                    } else {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(22.dp))
            Button(
                onClick = onPrimaryClick,
                shape = RoundedCornerShape(50),
                modifier = Modifier.tvFocusRing(RoundedCornerShape(50)).testTag("empty_state_primary_button"),
            ) {
                Text(primaryLabel)
            }
            if (secondaryLabel != null && onSecondaryClick != null) {
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = onSecondaryClick,
                    modifier = Modifier.tvFocusRing(RoundedCornerShape(50)).testTag("empty_state_secondary_button"),
                ) {
                    Text(secondaryLabel)
                }
            }
        }
    }
}

package com.example.ui.viewer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.logic.GalleryLogic
import com.example.data.model.MediaFlags
import com.example.data.model.MediaItem
import com.example.ui.components.InfoPanelOverlayHost
import com.example.ui.components.mediaIconAndTint
import com.example.ui.components.openSafeHttpsUrl
import com.example.ui.components.tvFocusRing

/**
 * Clean preview surface for non-photo/non-video Drive items (PDF, Docs, Sheets, Slides,
 * Audio, Archives) with Download, Open in Google Drive, Album, Favorite, Archive, Trash, and Details.
 */
@Composable
fun FilePreviewOverlay(
    item: MediaItem,
    flags: MediaFlags?,
    isWideScreen: Boolean,
    showInfoPanel: Boolean,
    onClose: () -> Unit,
    onToggleInfo: () -> Unit,
    onCloseInfo: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleArchive: () -> Unit,
    onMoveToTrash: () -> Unit,
    onAddToAlbum: () -> Unit,
    onDownload: () -> Unit,
) {
    val context = LocalContext.current
    val (icon, tint) = mediaIconAndTint(item)

    BackHandler {
        if (showInfoPanel) onCloseInfo() else onClose()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = topInset + 6.dp, start = 4.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.tvFocusRing().testTag("file_preview_close"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.tvFocusRing().testTag("file_preview_favorite"),
                ) {
                    val isFav = flags?.favorite == true
                    Icon(
                        imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isFav) "Remove favorite" else "Favorite",
                        tint = if (isFav) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(
                    onClick = onToggleInfo,
                    modifier = Modifier.tvFocusRing().testTag("file_preview_info"),
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = "Details")
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = tint.copy(alpha = 0.12f),
                            modifier = Modifier.size(80.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(icon, contentDescription = item.fileTypeLabel, tint = tint, modifier = Modifier.size(40.dp))
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${item.fileTypeLabel} · ${GalleryLogic.formatFileSize(item.sizeBytes)} · ${item.memberName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = GalleryLogic.formatMediaDate(item.capturedAtMs),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(24.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = onDownload,
                                modifier = Modifier.tvFocusRing().testTag("file_preview_download"),
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Download")
                            }
                            if (GalleryLogic.isSafeHttpsUrl(item.webViewLink)) {
                                OutlinedButton(
                                    onClick = { context.openSafeHttpsUrl(item.webViewLink) },
                                    modifier = Modifier.tvFocusRing().testTag("file_preview_open_drive"),
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Open in Drive")
                                }
                            }
                        }
                    }
                }
            }

            val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = bottomInset + 12.dp, start = 16.dp, end = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                IconButton(onClick = onAddToAlbum, modifier = Modifier.tvFocusRing()) {
                    Icon(Icons.Rounded.PlaylistAdd, contentDescription = "Add to album")
                }
                IconButton(onClick = onToggleArchive, modifier = Modifier.tvFocusRing()) {
                    Icon(
                        if (flags?.archived == true) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                        contentDescription = if (flags?.archived == true) "Unarchive" else "Archive",
                    )
                }
                IconButton(onClick = onMoveToTrash, modifier = Modifier.tvFocusRing()) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Move to trash")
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

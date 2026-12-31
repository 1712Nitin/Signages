package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoSizeSelectActual
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.logic.GalleryLogic
import com.example.data.model.MediaFlags
import com.example.data.model.MediaItem
import com.example.data.model.MediaKind
import java.util.Locale

/**
 * Full Photo & Video Information Panel displaying all EXIF, Drive, contributor,
 * camera, dimension, resolution, and GPS location details.
 */
@Composable
fun InfoPanelContent(
    item: MediaItem,
    onClose: () -> Unit,
    flags: MediaFlags? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val resolutionLabel = GalleryLogic.formatResolutionLabel(item.width, item.height, item.kind)
    val durationLabel = GalleryLogic.formatVideoDuration(item.durationMillis)

    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        tonalElevation = 4.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Details",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .tvFocusRing()
                        .testTag("info_panel_close"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close details",
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(14.dp))

            if (flags != null && (flags.reactions.values.any { it > 0 } || !flags.note.isNullOrBlank())) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (!flags.note.isNullOrBlank()) {
                            Text(
                                text = "“${flags.note}”",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            if (!flags.noteAuthor.isNullOrBlank()) {
                                Text(
                                    text = "— ${flags.noteAuthor}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                                )
                            }
                        }
                        val activeReactions = flags.reactions.filterValues { it > 0 }
                        if (activeReactions.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                activeReactions.forEach { (emoji, count) ->
                                    Text(
                                        text = "$emoji $count",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            InfoRow(
                icon = Icons.Rounded.Description,
                title = item.name,
                subtitle = "${item.fileTypeLabel} · ${item.mimeType.ifBlank { "Unknown format" }} · ${GalleryLogic.formatFileSize(item.sizeBytes)}",
            )

            InfoRow(
                icon = Icons.Rounded.CalendarToday,
                title = GalleryLogic.formatDateTimeFull(item.capturedAtMs),
                subtitle = "Capture date",
            )

            if (item.createdAtMs > 0L) {
                InfoRow(
                    icon = Icons.Rounded.CloudUpload,
                    title = GalleryLogic.formatDateTimeFull(item.createdAtMs),
                    subtitle = "Uploaded to Google Drive",
                )
            }

            if (item.width != null && item.height != null) {
                val dims = buildString {
                    append("${item.width} × ${item.height} px")
                    if (resolutionLabel != null) append(" · $resolutionLabel")
                }
                InfoRow(
                    icon = Icons.Rounded.PhotoSizeSelectActual,
                    title = dims,
                    subtitle = "Dimensions & resolution",
                )
            }

            if (item.kind == MediaKind.VIDEO && durationLabel != null) {
                InfoRow(
                    icon = Icons.Rounded.Timer,
                    title = durationLabel,
                    subtitle = "Video duration",
                )
            }

            if (!item.cameraLabel.isNullOrBlank() || !item.exifSummary.isNullOrBlank()) {
                InfoRow(
                    icon = Icons.Rounded.CameraAlt,
                    title = item.cameraLabel ?: "Camera info",
                    subtitle = item.exifSummary ?: "EXIF metadata",
                )
            }

            item.location?.let { loc ->
                val coordText = String.format(Locale.US, "%.5f, %.5f", loc.latitude, loc.longitude)
                val altText = loc.altitude?.let { String.format(Locale.US, " · %.0f m alt", it) }.orEmpty()
                InfoRow(
                    icon = Icons.Rounded.LocationOn,
                    title = coordText,
                    subtitle = "Recorded location$altText",
                    actionLabel = "View on Maps",
                    onAction = {
                        val mapsUrl = String.format(
                            Locale.US,
                            "https://maps.google.com/?q=%.6f,%.6f",
                            loc.latitude,
                            loc.longitude,
                        )
                        context.openSafeHttpsUrl(mapsUrl)
                    },
                )
            }

            InfoRow(
                icon = Icons.Rounded.Person,
                title = item.memberName,
                subtitle = item.ownerEmail?.takeIf { it.isNotBlank() }?.let { "Contributor · $it" } ?: "Contributor",
            )

            InfoRow(
                icon = Icons.Rounded.Folder,
                title = item.albumName,
                subtitle = "Drive folder: ${item.rootFolderLabel}",
            )

            if (GalleryLogic.isSafeHttpsUrl(item.webViewLink)) {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { context.openSafeHttpsUrl(item.webViewLink) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusRing()
                        .testTag("open_in_drive_info_button"),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Open in Google Drive")
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onAction,
                    modifier = Modifier
                        .tvFocusRing()
                        .testTag("info_location_maps_button"),
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun InfoPanelOverlayHost(
    item: MediaItem,
    isWideScreen: Boolean,
    onClose: () -> Unit,
    flags: MediaFlags? = null,
) {
    if (isWideScreen) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(),
            horizontalArrangement = Arrangement.End,
        ) {
            Spacer(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.2f)),
            )
            InfoPanelContent(
                item = item,
                onClose = onClose,
                flags = flags,
                modifier = Modifier
                    .width(360.dp)
                    .fillMaxHeight(),
            )
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Spacer(
                modifier = Modifier
                    .weight(0.35f)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.25f)),
            )
            InfoPanelContent(
                item = item,
                onClose = onClose,
                flags = flags,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.65f),
            )
        }
    }
}

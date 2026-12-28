package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.data.drive.DriveClient
import com.example.data.logic.GalleryLogic
import com.example.data.model.MediaItem
import com.example.data.model.MediaKind

private fun isHeic(item: MediaItem): Boolean {
    val mime = item.mimeType.lowercase()
    val name = item.name.lowercase()
    return mime.contains("heic") || mime.contains("heif") || name.endsWith(".heic") || name.endsWith(".heif")
}

@Composable
fun DriveMediaImage(
    item: MediaItem,
    modifier: Modifier = Modifier,
    sizePx: Int = 640,
    contentScale: ContentScale = ContentScale.Crop,
    contentDescription: String? = item.name,
    allowHighResFallback: Boolean = false,
) {
    val context = LocalContext.current
    val candidates = remember(item.id, item.thumbnailLink, sizePx, allowHighResFallback) {
        val list = mutableListOf<String>()
        val thumb = GalleryLogic.resizeDriveThumbnailUrl(item.thumbnailLink, sizePx)
        if (!thumb.isNullOrBlank()) list.add(thumb)
        if (item.kind == MediaKind.PHOTO && !isHeic(item) && (allowHighResFallback || list.isEmpty())) {
            list.add(DriveClient.mediaStreamUrl(item.id))
        }
        list
    }

    var attemptIndex by remember(item.id, sizePx) { mutableIntStateOf(0) }
    val currentUrl = candidates.getOrNull(attemptIndex)

    if (currentUrl == null) {
        MediaTypeFallbackTile(item = item, modifier = modifier)
        return
    }

    val request = remember(currentUrl, item.resourceKey) {
        val builder = ImageRequest.Builder(context)
            .data(currentUrl)
            .crossfade(true)
        if (!item.resourceKey.isNullOrBlank()) {
            builder.addHeader("X-Goog-Drive-Resource-Keys", "${item.id}/${item.resourceKey}")
        }
        builder.build()
    }

    SubcomposeAsyncImage(
        model = request,
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier,
        loading = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
        },
        error = {
            if (attemptIndex + 1 < candidates.size) {
                attemptIndex += 1
            } else {
                MediaTypeFallbackTile(item = item, modifier = Modifier.fillMaxSize())
            }
        },
    )
}

@Composable
fun MediaTypeFallbackTile(
    item: MediaItem,
    modifier: Modifier = Modifier,
) {
    val (icon, tint) = mediaIconAndTint(item)
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainer),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = item.fileTypeLabel,
                tint = tint,
                modifier = Modifier.size(30.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = item.fileTypeLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

fun mediaIconAndTint(item: MediaItem): Pair<ImageVector, Color> {
    val label = item.fileTypeLabel.lowercase()
    return when {
        label == "pdf" -> Icons.Rounded.PictureAsPdf to Color(0xFFD93025)
        label == "sheet" || label == "csv" || label == "xlsx" -> Icons.Rounded.TableChart to Color(0xFF188038)
        label == "slides" || label == "pptx" -> Icons.Rounded.Slideshow to Color(0xFFF29900)
        item.kind == MediaKind.VIDEO -> Icons.Rounded.Videocam to Color(0xFF1A73E8)
        item.kind == MediaKind.AUDIO -> Icons.Rounded.AudioFile to Color(0xFF8430CE)
        item.kind == MediaKind.DOCUMENT -> Icons.Rounded.Description to Color(0xFF1A73E8)
        item.kind == MediaKind.PHOTO -> Icons.Rounded.Photo to Color(0xFF5F6368)
        else -> Icons.Rounded.InsertDriveFile to Color(0xFF5F6368)
    }
}

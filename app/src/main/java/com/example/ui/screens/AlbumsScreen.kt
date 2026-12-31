package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoAlbum
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.logic.GalleryLogic
import com.example.data.model.AlbumSummary
import com.example.data.model.CustomAlbum
import com.example.data.model.DateSection
import com.example.data.model.MediaFlags
import com.example.data.model.MediaItem
import com.example.data.model.MemberSummary
import com.example.ui.AlbumSelection
import com.example.ui.components.DriveMediaImage
import com.example.ui.components.sharePlainText
import com.example.ui.components.tvFocusRing

@Composable
fun AlbumsScreen(
    customAlbumSummaries: List<AlbumSummary>,
    customAlbums: List<CustomAlbum>,
    driveAlbumSummaries: List<AlbumSummary>,
    members: List<MemberSummary>,
    selectedAlbum: AlbumSelection?,
    activeCustomAlbum: CustomAlbum?,
    albumSections: List<DateSection>,
    albumItems: List<MediaItem>,
    mediaFlags: Map<String, MediaFlags>,
    selectedIds: Set<String>,
    isSelectionMode: Boolean,
    albumGridCols: Int,
    photoGridCols: Int,
    inviteCode: String?,
    isMusicPlaying: Boolean = false,
    onCreateAlbum: () -> Unit,
    onOpenMusicPlayer: () -> Unit = {},
    onOpenCustomAlbum: (String) -> Unit,
    onOpenDriveAlbum: (id: String, name: String) -> Unit,
    onCloseAlbumDetail: () -> Unit,
    onRenameAlbum: (CustomAlbum) -> Unit,
    onDeleteAlbum: (CustomAlbum) -> Unit,
    onPickCover: (CustomAlbum) -> Unit,
    onFilterMember: (String) -> Unit,
    onItemClick: (MediaItem) -> Unit,
    onItemLongClick: (MediaItem) -> Unit,
    onEnterSelectionMode: () -> Unit,
    onStartSlideshow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    if (selectedAlbum != null) {
        BackHandler { onCloseAlbumDetail() }
        val title = when (selectedAlbum) {
            is AlbumSelection.DriveAlbum -> selectedAlbum.albumName
            is AlbumSelection.Custom -> activeCustomAlbum?.name ?: "Album"
        }
        var menuOpen by remember { mutableStateOf(false) }

        Column(modifier = modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onCloseAlbumDetail, modifier = Modifier.tvFocusRing().testTag("album_detail_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to albums")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${albumItems.size} items", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onOpenMusicPlayer, modifier = Modifier.tvFocusRing().testTag("album_detail_music_btn")) {
                    Icon(
                        Icons.Rounded.MusicNote,
                        contentDescription = "Background music",
                        tint = if (isMusicPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (albumItems.isNotEmpty()) {
                    IconButton(onClick = onStartSlideshow, modifier = Modifier.tvFocusRing().testTag("album_slideshow_btn")) {
                        Icon(Icons.Rounded.Slideshow, contentDescription = "Play slideshow")
                    }
                }
                IconButton(
                    onClick = {
                        val shareText = buildString {
                            append("Check out the \"$title\" album in Kinsfolk!")
                            if (!inviteCode.isNullOrBlank()) append("\nJoin with family code: $inviteCode")
                            if (selectedAlbum is AlbumSelection.DriveAlbum) {
                                append("\nhttps://drive.google.com/drive/folders/${selectedAlbum.albumId}")
                            }
                        }
                        context.sharePlainText("Share album: $title", shareText)
                    },
                    modifier = Modifier.tvFocusRing().testTag("album_share_btn"),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share album")
                }
                if (activeCustomAlbum != null) {
                    Box {
                        IconButton(onClick = { menuOpen = true }, modifier = Modifier.tvFocusRing().testTag("album_more_btn")) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Album options")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Rename") },
                                leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null) },
                                onClick = { menuOpen = false; onRenameAlbum(activeCustomAlbum) },
                            )
                            DropdownMenuItem(
                                text = { Text("Change cover") },
                                leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null) },
                                onClick = { menuOpen = false; onPickCover(activeCustomAlbum) },
                            )
                            DropdownMenuItem(
                                text = { Text("Delete album", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                onClick = { menuOpen = false; onDeleteAlbum(activeCustomAlbum) },
                            )
                        }
                    }
                }
            }

            if (albumItems.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.PhotoAlbum,
                    title = "This album is empty",
                    body = "Select photos or videos from the Photos tab and tap Add to Album to fill it.",
                    primaryLabel = "Back to Albums",
                    onPrimaryClick = onCloseAlbumDetail,
                )
            } else {
                PhotosTimelineScreen(
                    sections = albumSections,
                    visibleItems = albumItems,
                    mediaFlags = mediaFlags,
                    selectedIds = selectedIds,
                    isSelectionMode = isSelectionMode,
                    hasConnectedFolders = true,
                    needsDriveAuth = false,
                    isIndexing = false,
                    indexProgress = null,
                    syncWarnings = emptyList(),
                    syncError = null,
                    columnCount = photoGridCols,
                    onItemClick = onItemClick,
                    onItemLongClick = onItemLongClick,
                    onConnectFolders = {},
                    onReconnectDrive = {},
                    onStartSlideshow = onStartSlideshow,
                    onOpenSetupGuide = {},
                    onEnterSelectionMode = onEnterSelectionMode,
                )
            }
        }
        return
    }

    val customById = remember(customAlbums) { customAlbums.associateBy { it.id } }

    LazyVerticalGrid(
        columns = GridCells.Fixed(albumGridCols.coerceIn(2, 5)),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = modifier.fillMaxSize().testTag("albums_grid"),
    ) {
        // Quick create + People strip
        item(span = { GridItemSpan(maxLineSpan) }, key = "albums_header") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Albums", style = MaterialTheme.typography.headlineSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = onOpenMusicPlayer,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.tvFocusRing(RoundedCornerShape(50)).testTag("albums_music_button"),
                        ) {
                            Icon(
                                Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = if (isMusicPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (isMusicPlaying) "Playing" else "Music")
                        }
                        OutlinedButton(
                            onClick = onCreateAlbum,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.tvFocusRing(RoundedCornerShape(50)).testTag("create_album_button"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("New album")
                        }
                    }
                }

                if (members.isNotEmpty()) {
                    Text("Family Members", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(members, key = { it.name }) { member ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(72.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .tvFocusRing(RoundedCornerShape(14.dp))
                                    .clickable { onFilterMember(member.name) }
                                    .padding(vertical = 4.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (member.coverItem != null) {
                                        DriveMediaImage(
                                            item = member.coverItem,
                                            sizePx = 180,
                                            contentScale = ContentScale.Crop,
                                            contentDescription = member.name,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Text(
                                            GalleryLogic.getMemberInitials(member.name),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    member.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (customAlbumSummaries.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "custom_albums_title") {
                Text("Family Albums", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
            }
            items(customAlbumSummaries, key = { "c_${it.id}" }) { summary ->
                val raw = customById[summary.id]
                AlbumCard(
                    summary = summary,
                    onClick = { onOpenCustomAlbum(summary.id) },
                    onRename = raw?.let { { onRenameAlbum(it) } },
                    onDelete = raw?.let { { onDeleteAlbum(it) } },
                )
            }
        }

        if (driveAlbumSummaries.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "drive_albums_title") {
                Text("From Google Drive", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
            }
            items(driveAlbumSummaries, key = { "d_${it.id}" }) { summary ->
                AlbumCard(
                    summary = summary,
                    onClick = { onOpenDriveAlbum(summary.id, summary.name) },
                )
            }
        }

        if (customAlbumSummaries.isEmpty() && driveAlbumSummaries.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "no_albums") {
                Text(
                    text = "Create a custom album or connect Drive folders to browse albums here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            }
        }
    }
}

@Composable
private fun AlbumCard(
    summary: AlbumSummary,
    onClick: () -> Unit,
    onRename: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .tvFocusRing(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("album_card_${summary.id}"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            if (summary.coverItem != null) {
                DriveMediaImage(
                    item = summary.coverItem,
                    sizePx = 520,
                    contentScale = ContentScale.Crop,
                    contentDescription = summary.name,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.PhotoAlbum,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(40.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${summary.count} items",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (onRename != null && onDelete != null) {
                var open by remember { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { open = true }, modifier = Modifier.tvFocusRing()) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "More options", modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                        DropdownMenuItem(text = { Text("Rename") }, onClick = { open = false; onRename() })
                        DropdownMenuItem(
                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                            onClick = { open = false; onDelete() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AlbumNameDialog(
    title: String,
    initialValue: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(80) },
                label = { Text("Album name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("album_name_input"),
            )
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onConfirm(name.trim()) },
                enabled = name.isNotBlank(),
                modifier = Modifier.tvFocusRing(RoundedCornerShape(50)).testTag("album_dialog_confirm"),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.tvFocusRing(RoundedCornerShape(50)),
            ) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun AddToAlbumDialog(
    albums: List<CustomAlbum>,
    onPickAlbum: (CustomAlbum) -> Unit,
    onCreateNew: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to Album") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onCreateNew,
                    modifier = Modifier.fillMaxWidth().tvFocusRing(RoundedCornerShape(50)),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Create new album")
                }
                albums.forEach { album ->
                    Surface(
                        onClick = { onPickAlbum(album) },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth().tvFocusRing(RoundedCornerShape(12.dp)),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.PhotoAlbum, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(album.name, style = MaterialTheme.typography.titleSmall)
                                Text("${album.itemIds.size} items", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.tvFocusRing(RoundedCornerShape(50)),
            ) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun PickAlbumCoverDialog(
    album: CustomAlbum,
    items: List<MediaItem>,
    onPickCover: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose Cover Photo") },
        text = {
            if (items.isEmpty()) {
                Text("Add items to this album first.")
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.height(260.dp),
                ) {
                    items(items.take(30), key = { it.id }) { item ->
                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .tvFocusRing(RoundedCornerShape(8.dp))
                                .clickable { onPickCover(item.id) },
                        ) {
                            DriveMediaImage(item = item, sizePx = 280, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.tvFocusRing(RoundedCornerShape(50)),
            ) {
                Text("Cancel")
            }
        },
    )
}

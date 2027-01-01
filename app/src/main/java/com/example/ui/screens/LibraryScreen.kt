package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FilterNone
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.foundation.background
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import kotlin.math.roundToInt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.logic.GalleryLogic
import com.example.data.model.DateSection
import com.example.data.model.DuplicateGroup
import com.example.data.model.LibraryScope
import com.example.data.model.MediaFlags
import com.example.data.model.MediaItem
import com.example.ui.components.DriveMediaImage
import com.example.ui.components.tvFocusRing
import com.example.ui.theme.LocalIsSetizen
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.setizenGlass
import androidx.compose.ui.graphics.Color

@Composable
fun LibraryScreen(
    scope: LibraryScope,
    workspaceName: String,
    inviteCode: String?,
    isWorkspaceOwner: Boolean,
    memberCount: Int,
    workspaceCount: Int,
    userEmail: String,
    isOrganizerUnlocked: Boolean,
    favoriteCount: Int,
    archiveCount: Int,
    trashCount: Int,
    recentlyViewedCount: Int,
    connectedFolderCount: Int,
    duplicateGroups: List<DuplicateGroup>,
    scopedSections: List<DateSection>,
    scopedItems: List<MediaItem>,
    mediaFlags: Map<String, MediaFlags>,
    selectedIds: Set<String>,
    isSelectionMode: Boolean,
    themeMode: ThemeMode,
    columnCount: Int,
    gridColumnOverride: Int = 0,
    autoColumnCount: Int = 3,
    isWideScreen: Boolean = false,
    isTelevision: Boolean = false,
    tempCacheSizeBytes: Long = 0L,
    onOpenScope: (LibraryScope) -> Unit,
    onCloseScope: () -> Unit,
    onClearTrash: () -> Unit,
    onHideDuplicateItem: (String) -> Unit,
    onItemClick: (MediaItem) -> Unit,
    onItemLongClick: (MediaItem) -> Unit,
    onEnterSelectionMode: () -> Unit,
    onOpenFolderManager: () -> Unit,
    onOpenTvCompanion: () -> Unit = {},
    onOpenInviteDialog: () -> Unit,
    onOpenSwitchArchive: () -> Unit,
    onOpenJoinArchive: () -> Unit,
    onOpenCreateArchive: () -> Unit,
    onLeaveArchive: () -> Unit,
    onDeleteArchive: () -> Unit,
    onChangePin: () -> Unit,
    onToggleOrganizerLock: () -> Unit,
    onOpenThemeDialog: () -> Unit,
    onOpenSetizenStudio: () -> Unit,
    onOpenAppUpdates: () -> Unit,
    onOpenSetupGuide: () -> Unit,
    onGridColumnOverrideChange: (Int) -> Unit = {},
    onClearTempCache: () -> Unit = {},
    onSignOut: () -> Unit,
    currentVersionName: String = "1.0.0",
    updateAvailableTag: String? = null,
    modifier: Modifier = Modifier,
) {
    if (scope != LibraryScope.TIMELINE) {
        BackHandler { onCloseScope() }
        val title = when (scope) {
            LibraryScope.FAVORITES -> "Favorites"
            LibraryScope.RECENTLY_ADDED -> "Recently Added"
            LibraryScope.RECENTLY_VIEWED -> "Recently Viewed"
            LibraryScope.ARCHIVE -> "Archive"
            LibraryScope.TRASH -> "Trash"
            LibraryScope.DUPLICATES -> "Duplicates"
            LibraryScope.TIMELINE -> ""
        }

        Column(modifier = modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onCloseScope, modifier = Modifier.tvFocusRing().testTag("library_scope_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to library")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleLarge)
                    if (scope == LibraryScope.TRASH) {
                        Text(
                            "Soft-hidden inside Signage only · Drive files are never deleted",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (scope == LibraryScope.TRASH && trashCount > 0) {
                    TextButton(onClick = onClearTrash, modifier = Modifier.tvFocusRing().testTag("restore_all_trash_btn")) {
                        Icon(Icons.Rounded.RestoreFromTrash, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Restore all")
                    }
                }
            }

            if (scope == LibraryScope.DUPLICATES) {
                DuplicatesView(
                    groups = duplicateGroups,
                    onOpenItem = onItemClick,
                    onHideItem = onHideDuplicateItem,
                    onBackToLibrary = onCloseScope,
                )
            } else if (scopedItems.isEmpty()) {
                EmptyStateCard(
                    icon = when (scope) {
                        LibraryScope.FAVORITES -> Icons.Rounded.Favorite
                        LibraryScope.ARCHIVE -> Icons.Rounded.Archive
                        LibraryScope.TRASH -> Icons.Rounded.DeleteOutline
                        else -> Icons.Rounded.History
                    },
                    title = "Nothing in $title yet",
                    body = when (scope) {
                        LibraryScope.FAVORITES -> "Tap the heart icon on any photo or video to keep it handy here."
                        LibraryScope.RECENTLY_VIEWED -> "Items you open on this device will appear here automatically."
                        LibraryScope.ARCHIVE -> "Archived items stay hidden from the main timeline while remaining in albums."
                        LibraryScope.TRASH -> "Items hidden in Signage appear here so you can restore them anytime."
                        else -> "Connect a Drive folder to see recently added items."
                    },
                    primaryLabel = "Back to Library",
                    onPrimaryClick = onCloseScope,
                )
            } else {
                PhotosTimelineScreen(
                    sections = scopedSections,
                    visibleItems = scopedItems,
                    mediaFlags = mediaFlags,
                    selectedIds = selectedIds,
                    isSelectionMode = isSelectionMode,
                    hasConnectedFolders = true,
                    needsDriveAuth = false,
                    isIndexing = false,
                    indexProgress = null,
                    syncWarnings = emptyList(),
                    syncError = null,
                    columnCount = columnCount,
                    onItemClick = onItemClick,
                    onItemLongClick = onItemLongClick,
                    onConnectFolders = {},
                    onReconnectDrive = {},
                    onStartSlideshow = {},
                    onOpenSetupGuide = {},
                    onEnterSelectionMode = onEnterSelectionMode,
                )
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("library_menu_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Utilities", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // 2x3 Utility Grid Rows
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                UtilityTile(
                    icon = Icons.Rounded.Favorite,
                    label = "Favorites",
                    badge = favoriteCount.toString(),
                    onClick = { onOpenScope(LibraryScope.FAVORITES) },
                    modifier = Modifier.weight(1f).testTag("util_favorites"),
                )
                UtilityTile(
                    icon = Icons.Rounded.Schedule,
                    label = "Recently Added",
                    badge = "",
                    onClick = { onOpenScope(LibraryScope.RECENTLY_ADDED) },
                    modifier = Modifier.weight(1f).testTag("util_recent_added"),
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                UtilityTile(
                    icon = Icons.Rounded.History,
                    label = "Recently Viewed",
                    badge = recentlyViewedCount.takeIf { it > 0 }?.toString().orEmpty(),
                    onClick = { onOpenScope(LibraryScope.RECENTLY_VIEWED) },
                    modifier = Modifier.weight(1f).testTag("util_recent_viewed"),
                )
                UtilityTile(
                    icon = Icons.Rounded.FilterNone,
                    label = "Duplicates",
                    badge = duplicateGroups.size.takeIf { it > 0 }?.toString().orEmpty(),
                    onClick = { onOpenScope(LibraryScope.DUPLICATES) },
                    modifier = Modifier.weight(1f).testTag("util_duplicates"),
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                UtilityTile(
                    icon = Icons.Rounded.Archive,
                    label = "Archive",
                    badge = archiveCount.takeIf { it > 0 }?.toString().orEmpty(),
                    onClick = { onOpenScope(LibraryScope.ARCHIVE) },
                    modifier = Modifier.weight(1f).testTag("util_archive"),
                )
                UtilityTile(
                    icon = Icons.Rounded.DeleteOutline,
                    label = "Trash",
                    badge = trashCount.takeIf { it > 0 }?.toString().orEmpty(),
                    onClick = { onOpenScope(LibraryScope.TRASH) },
                    modifier = Modifier.weight(1f).testTag("util_trash"),
                )
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Text("Family Library & Settings", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        item {
            val isSetizen = LocalIsSetizen.current
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (isSetizen) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLow,
                border = if (isSetizen) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.setizenGlass(shape = RoundedCornerShape(20.dp), tintAlpha = 0.48f),
            ) {
                Column {
                    SettingsRow(
                        icon = Icons.Rounded.Folder,
                        title = "Connected Drive Folders",
                        subtitle = "$connectedFolderCount folder(s) linked to $workspaceName",
                        onClick = onOpenFolderManager,
                        testTag = "settings_folders_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRow(
                        icon = if (isTelevision) Icons.Rounded.CastConnected else Icons.Rounded.PhonelinkSetup,
                        title = if (isTelevision) "Connect Drive via Phone" else "Link TV Drive",
                        subtitle = if (isTelevision) {
                            "Approve Google Drive from Signage on your phone (Wi-Fi)"
                        } else {
                            "Send temporary Drive access to Signage on your TV over Wi-Fi"
                        },
                        onClick = onOpenTvCompanion,
                        testTag = "settings_tv_companion_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRow(
                        icon = Icons.Rounded.Group,
                        title = "Invite Family Members",
                        subtitle = inviteCode?.let { "Invite code: $it" } ?: "Share access to this metadata library",
                        onClick = onOpenInviteDialog,
                        testTag = "settings_invite_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRow(
                        icon = if (isOrganizerUnlocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                        title = if (isOrganizerUnlocked) "Organizer Mode: Unlocked" else "Organizer Mode: Locked",
                        subtitle = if (isOrganizerUnlocked) "Tap to lock editing immediately" else "Enter 4-digit PIN to edit albums or folders",
                        onClick = onToggleOrganizerLock,
                        testTag = "settings_lock_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRow(
                        icon = Icons.Rounded.Key,
                        title = "Change 4-Digit Organizer PIN",
                        subtitle = "Updates PIN for everyone in your family workspace",
                        onClick = onChangePin,
                        testTag = "settings_change_pin_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRow(
                        icon = Icons.Rounded.Brightness6,
                        title = "Appearance",
                        subtitle = "Current: ${themeMode.displayName}",
                        onClick = onOpenThemeDialog,
                        testTag = "settings_theme_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    GridDensitySettingRow(
                        activeColumns = columnCount,
                        overrideColumns = gridColumnOverride,
                        autoColumns = autoColumnCount,
                        minCols = if (isWideScreen) 3 else 2,
                        maxCols = if (isWideScreen) 10 else 8,
                        onChange = onGridColumnOverrideChange,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "Setizen Studio",
                        subtitle = "Cyberpunk wallpapers, frosted glass blur & ambient motion",
                        onClick = onOpenSetizenStudio,
                        testTag = "settings_setizen_studio_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    TemporaryCacheRow(
                        cacheSizeBytes = tempCacheSizeBytes,
                        onClear = onClearTempCache,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRow(
                        icon = Icons.Rounded.SystemUpdate,
                        title = "App Updates",
                        subtitle = if (!updateAvailableTag.isNullOrBlank()) {
                            "Update available: $updateAvailableTag (installed v$currentVersionName)"
                        } else {
                            "Installed v$currentVersionName · Check for updates"
                        },
                        showBadgeDot = !updateAvailableTag.isNullOrBlank(),
                        onClick = onOpenAppUpdates,
                        testTag = "settings_app_updates_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRow(
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        title = "Setup Guide",
                        subtitle = "Recommended Google Drive folder structures",
                        onClick = onOpenSetupGuide,
                        testTag = "settings_guide_row",
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Text("Archive Account & Recovery", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        item {
            val isSetizen = LocalIsSetizen.current
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (isSetizen) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLow,
                border = if (isSetizen) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.setizenGlass(shape = RoundedCornerShape(20.dp), tintAlpha = 0.48f),
            ) {
                Column {
                    if (workspaceCount > 1) {
                        SettingsRow(
                            icon = Icons.Rounded.SwapHoriz,
                            title = "Switch Family Archive",
                            subtitle = "$workspaceName (${if (isWorkspaceOwner) "Creator" else "Member"} · $memberCount member(s))",
                            onClick = onOpenSwitchArchive,
                            testTag = "settings_switch_archive_row",
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    SettingsRow(
                        icon = Icons.Rounded.GroupAdd,
                        title = "Join Archive with Code",
                        subtitle = "Switch to an existing family archive using an invite code",
                        onClick = onOpenJoinArchive,
                        testTag = "settings_join_archive_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRow(
                        icon = Icons.Rounded.Add,
                        title = "Create New Family Archive",
                        subtitle = "Start a separate archive on this Google account",
                        onClick = onOpenCreateArchive,
                        testTag = "settings_create_archive_row",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    if (isWorkspaceOwner) {
                        SettingsRow(
                            icon = Icons.Rounded.DeleteForever,
                            title = "Delete Family Archive",
                            subtitle = "Permanently deletes \"$workspaceName\" metadata (Drive untouched)",
                            onClick = onDeleteArchive,
                            destructive = true,
                            testTag = "settings_delete_archive_row",
                        )
                    } else {
                        SettingsRow(
                            icon = Icons.Rounded.ExitToApp,
                            title = "Leave Family Archive",
                            subtitle = "Remove your account from \"$workspaceName\"",
                            onClick = onLeaveArchive,
                            destructive = true,
                            testTag = "settings_leave_archive_row",
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRow(
                        icon = Icons.AutoMirrored.Rounded.Logout,
                        title = "Sign Out",
                        subtitle = userEmail,
                        onClick = onSignOut,
                        destructive = true,
                        testTag = "settings_sign_out_row",
                    )
                }
            }
        }
    }
}

@Composable
private fun UtilityTile(
    icon: ImageVector,
    label: String,
    badge: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isSetizen = LocalIsSetizen.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (isSetizen) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLow,
        border = if (isSetizen) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .setizenGlass(shape = RoundedCornerShape(16.dp), tintAlpha = 0.44f)
            .tvFocusRing(RoundedCornerShape(16.dp)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (badge.isNotEmpty()) {
                Text(badge, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    destructive: Boolean = false,
    showBadgeDot: Boolean = false,
    testTag: String = "",
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusRing(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BadgedBox(badge = { if (showBadgeDot) Badge() }) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DuplicatesView(
    groups: List<DuplicateGroup>,
    onOpenItem: (MediaItem) -> Unit,
    onHideItem: (String) -> Unit,
    onBackToLibrary: () -> Unit,
) {
    if (groups.isEmpty()) {
        EmptyStateCard(
            icon = Icons.Rounded.FilterNone,
            title = "No duplicates detected",
            body = "Signage compares Google Drive MD5 checksums and matching file name + size pairs across your connected folders.",
            primaryLabel = "Back to Library",
            onPrimaryClick = onBackToLibrary,
        )
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            val totalReclaim = groups.sumOf { it.reclaimableBytes }
            Text(
                text = "${groups.size} duplicate group(s) · ~${GalleryLogic.formatFileSize(totalReclaim)} overlapping",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(groups, key = { it.key }) { group ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "${group.reason} · ${group.items.size} copies",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    group.items.forEachIndexed { idx, item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .tvFocusRing(RoundedCornerShape(10.dp))
                                .clickable { onOpenItem(item) }
                                .padding(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                            ) {
                                DriveMediaImage(item = item, sizePx = 160, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${item.albumName} · ${item.memberName} · ${GalleryLogic.formatFileSize(item.sizeBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (idx > 0) {
                                OutlinedButton(
                                    onClick = { onHideItem(item.id) },
                                    modifier = Modifier.tvFocusRing(RoundedCornerShape(50)),
                                ) {
                                    Text("Hide")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GridDensitySettingRow(
    activeColumns: Int,
    overrideColumns: Int,
    autoColumns: Int,
    minCols: Int,
    maxCols: Int,
    onChange: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.GridView,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Photo Grid Size",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (overrideColumns == 0) {
                        "Auto ($autoColumns per row) · Slide to resize thumbnails"
                    } else {
                        "$activeColumns photos per row · ${if (activeColumns >= maxCols - 1) "Compact" else if (activeColumns <= minCols) "Large" else "Balanced"}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilterChip(
                selected = overrideColumns == 0,
                onClick = { onChange(0) },
                label = { Text("Auto") },
                modifier = Modifier.tvFocusRing(RoundedCornerShape(8.dp)).testTag("settings_grid_auto_chip"),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Large",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Slider(
                value = activeColumns.coerceIn(minCols, maxCols).toFloat(),
                onValueChange = { onChange(it.roundToInt().coerceIn(minCols, maxCols)) },
                valueRange = minCols.toFloat()..maxCols.toFloat(),
                steps = (maxCols - minCols - 1).coerceAtLeast(0),
                modifier = Modifier
                    .weight(1f)
                    .tvFocusRing(RoundedCornerShape(8.dp), focusedScale = 1f)
                    .testTag("settings_grid_size_slider"),
            )
            Text(
                text = "Tiny",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Subtle live column preview bar
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 36.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val previewCount = activeColumns.coerceIn(minCols, maxCols)
            repeat(previewCount) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                )
            }
        }
    }
}

@Composable
private fun TemporaryCacheRow(
    cacheSizeBytes: Long,
    onClear: () -> Unit,
) {
    val label = if (cacheSizeBytes <= 0L) {
        "Empty · Auto-capped at 64 MB (6h index)"
    } else {
        "${GalleryLogic.formatFileSize(cacheSizeBytes)} used · Auto-capped at 64 MB"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("settings_temp_cache_row"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.CleaningServices,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Temporary Cache",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        OutlinedButton(
            onClick = onClear,
            enabled = cacheSizeBytes > 0L,
            modifier = Modifier.tvFocusRing(RoundedCornerShape(50)).testTag("settings_clear_cache_btn"),
        ) {
            Text("Clear")
        }
    }
}


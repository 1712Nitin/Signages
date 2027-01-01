package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.PhotoAlbum
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.FolderRole
import com.example.data.model.LibraryScope
import com.example.data.model.MediaKind
import com.example.ui.AlbumSelection
import com.example.ui.KinsfolkUiState
import com.example.ui.KinsfolkViewModel
import com.example.ui.NavTab
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.MusicMiniPlayer
import com.example.ui.components.MusicPlayerDialog
import com.example.ui.components.OfflineBanner
import com.example.ui.components.PinKeypadDialog
import com.example.ui.components.copyToClipboard
import com.example.ui.components.isTelevisionDevice
import com.example.ui.components.sharePlainText
import com.example.ui.components.tvFocusRing
import com.example.ui.theme.LocalIsSetizen
import com.example.ui.theme.SetizenWallpaperHost
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.setizenGlass
import com.example.ui.viewer.FilePreviewOverlay
import com.example.ui.viewer.PhotoViewerOverlay
import com.example.ui.viewer.SlideshowStudioDialog
import com.example.ui.viewer.VideoPlayerOverlay
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.OutlinedButton

private fun tabIcon(tab: NavTab): ImageVector = when (tab) {
    NavTab.PHOTOS -> Icons.Rounded.Photo
    NavTab.ALBUMS -> Icons.Rounded.PhotoAlbum
    NavTab.SEARCH -> Icons.Rounded.Search
    NavTab.LIBRARY -> Icons.Rounded.LibraryBooks
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdaptiveAppShell(
    viewModel: KinsfolkViewModel,
    state: KinsfolkUiState,
    isOnline: Boolean,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val isTv = remember(context) { context.isTelevisionDevice() }
    val isSetizen = LocalIsSetizen.current
    val audioState by viewModel.audioState.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val updateAvailableTag = remember(state.updateSettings.latestKnownTag) {
        state.updateSettings.latestKnownTag?.takeIf { tag ->
            com.example.data.update.AppUpdateManager.compareVersions(
                tag.removePrefix("v").removePrefix("V"),
                com.example.BuildConfig.VERSION_NAME,
            ) > 0
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(state.activeTab) {
        if (state.activeTab == NavTab.LIBRARY) {
            viewModel.refreshTempCacheSize()
        }
    }

    if (state.isSelectionMode) {
        BackHandler { viewModel.clearSelection() }
    }

    SetizenWallpaperHost(
        enabled = isSetizen,
        config = state.setizenConfig,
    ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp || isTv
        val autoPhotoCols = when {
            maxWidth >= 1100.dp -> 6
            maxWidth >= 840.dp -> 5
            maxWidth >= 600.dp -> 4
            else -> 3
        }
        val photoCols = if (state.gridColumnOverride > 0) {
            if (isWide) state.gridColumnOverride.coerceIn(3, 10)
            else state.gridColumnOverride.coerceIn(2, 8)
        } else autoPhotoCols
        val albumCols = when {
            maxWidth >= 1100.dp -> 5
            maxWidth >= 840.dp -> 4
            maxWidth >= 600.dp -> 3
            else -> 2
        }
        val overscanPad = if (isTv) PaddingValues(horizontal = 24.dp, vertical = 18.dp) else PaddingValues(0.dp)

        val activeViewerItem = state.activeViewerItemId?.let { state.itemById[it] }

        // Coordinate background music seamlessly across PHOTO ↔ VIDEO and back-to-back VIDEO ↔ VIDEO transitions
        LaunchedEffect(activeViewerItem?.kind) {
            if (activeViewerItem?.kind == MediaKind.VIDEO) {
                viewModel.audioController.pauseForVideo()
            } else {
                viewModel.audioController.resumeAfterVideo()
            }
        }

        val topBarContent: @Composable () -> Unit = {
            if (state.isSelectionMode) {
                TopAppBar(
                    title = { Text("${state.selectedIds.size} selected") },
                    navigationIcon = {
                        IconButton(onClick = { viewModel.clearSelection() }, modifier = Modifier.tvFocusRing()) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear selection")
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.selectAllVisible() }, modifier = Modifier.tvFocusRing()) {
                            Icon(Icons.Rounded.SelectAll, contentDescription = "Select all")
                        }
                        IconButton(onClick = { viewModel.setShowAddToAlbumSheet(true) }, modifier = Modifier.tvFocusRing()) {
                            Icon(Icons.Rounded.PlaylistAdd, contentDescription = "Add to album")
                        }
                        IconButton(onClick = { viewModel.toggleFavorite(state.selectedIds) }, modifier = Modifier.tvFocusRing()) {
                            Icon(Icons.Rounded.Favorite, contentDescription = "Toggle favorite")
                        }
                        val inTrash = state.libraryScope == LibraryScope.TRASH
                        val inArchive = state.libraryScope == LibraryScope.ARCHIVE
                        if (inTrash) {
                            IconButton(
                                onClick = { viewModel.setTrashed(state.selectedIds, trashed = false) },
                                modifier = Modifier.tvFocusRing(),
                            ) {
                                Icon(Icons.Rounded.RestoreFromTrash, contentDescription = "Restore")
                            }
                        } else {
                            IconButton(
                                onClick = { viewModel.setArchived(state.selectedIds, archived = !inArchive) },
                                modifier = Modifier.tvFocusRing(),
                            ) {
                                Icon(
                                    if (inArchive) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                                    contentDescription = if (inArchive) "Unarchive" else "Archive",
                                )
                            }
                            IconButton(
                                onClick = { viewModel.setTrashed(state.selectedIds, trashed = true) },
                                modifier = Modifier.tvFocusRing(),
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Move to trash")
                            }
                        }
                        IconButton(
                            onClick = {
                                val items = state.selectedIds.mapNotNull { state.itemById[it] }
                                viewModel.downloadItems(context, items)
                            },
                            modifier = Modifier.tvFocusRing(),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = "Download selected")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        titleContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                )
            } else {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = state.activeWorkspace?.name ?: "Signage",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    actions = {
                        if (state.isDownloading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp).padding(end = 4.dp),
                                strokeWidth = 2.dp,
                            )
                        }
                        IconButton(
                            onClick = { viewModel.requestUnlockOrLock() },
                            modifier = Modifier.tvFocusRing().testTag("top_organizer_lock_button"),
                        ) {
                            Icon(
                                imageVector = if (state.isOrganizerUnlocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                contentDescription = if (state.isOrganizerUnlocked) "Organizer unlocked" else "Organizer locked",
                                tint = if (state.isOrganizerUnlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = { viewModel.syncDriveNow(forceRefresh = true) },
                            modifier = Modifier.tvFocusRing().testTag("top_sync_button"),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Rescan Google Drive")
                        }
                        IconButton(
                            onClick = { viewModel.setShowThemeDialog(true) },
                            modifier = Modifier.tvFocusRing().testTag("top_theme_button"),
                        ) {
                            Icon(Icons.Rounded.Brightness6, contentDescription = "Change theme")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = if (isSetizen) Color.Transparent else MaterialTheme.colorScheme.background,
                    ),
                    modifier = Modifier.setizenGlass(shape = RoundedCornerShape(0.dp), tintAlpha = 0.44f, borderAlpha = 0.25f),
                )
            }
        }

        val mainContent: @Composable (Modifier) -> Unit = { contentMod ->
            Column(modifier = contentMod) {
                if (!isOnline) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        OfflineBanner()
                    }
                }

                when (state.activeTab) {
                    NavTab.PHOTOS -> PhotosTimelineScreen(
                        sections = state.dateSections,
                        visibleItems = state.visibleItems,
                        mediaFlags = state.mediaFlags,
                        selectedIds = state.selectedIds,
                        isSelectionMode = state.isSelectionMode,
                        hasConnectedFolders = state.connectedFolders.isNotEmpty(),
                        needsDriveAuth = state.needsDriveAuth,
                        isIndexing = state.isIndexing,
                        indexProgress = state.indexProgress,
                        syncWarnings = state.syncWarnings,
                        syncError = state.syncError,
                        columnCount = photoCols,
                        onItemClick = { item ->
                            if (state.isSelectionMode) viewModel.toggleSelection(item.id)
                            else viewModel.openViewer(item.id)
                        },
                        onItemLongClick = { item -> viewModel.enterSelectionMode(item.id) },
                        onConnectFolders = { viewModel.setShowFolderManager(true) },
                        onReconnectDrive = { viewModel.connectDrivePressed() },
                        onStartSlideshow = { viewModel.openSlideshowStudio() },
                        onOpenSetupGuide = { viewModel.setShowSetupGuide(true) },
                        onEnterSelectionMode = { viewModel.enterSelectionMode() },
                        onStartMemoriesSlideshow = { viewModel.startMemoriesSlideshow(it) },
                        modifier = Modifier.weight(1f),
                    )
                    NavTab.ALBUMS -> AlbumsScreen(
                        customAlbumSummaries = state.customAlbumSummaries,
                        customAlbums = state.customAlbums,
                        driveAlbumSummaries = state.driveAlbumSummaries,
                        members = state.memberSummaries,
                        selectedAlbum = state.selectedAlbum,
                        activeCustomAlbum = state.activeCustomAlbum,
                        albumSections = state.dateSections,
                        albumItems = state.visibleItems,
                        mediaFlags = state.mediaFlags,
                        selectedIds = state.selectedIds,
                        isSelectionMode = state.isSelectionMode,
                        albumGridCols = albumCols,
                        photoGridCols = photoCols,
                        inviteCode = state.activeWorkspace?.inviteCode,
                        isMusicPlaying = audioState.isPlaying,
                        onCreateAlbum = { viewModel.setShowCreateAlbumDialog(true) },
                        onOpenMusicPlayer = { viewModel.setShowMusicPlayerSheet(true) },
                        onOpenCustomAlbum = { viewModel.openCustomAlbum(it) },
                        onOpenDriveAlbum = { id, name -> viewModel.openDriveAlbum(id, name) },
                        onCloseAlbumDetail = { viewModel.closeAlbumDetail() },
                        onRenameAlbum = { viewModel.requestRenameAlbum(it) },
                        onDeleteAlbum = { viewModel.requestDeleteAlbum(it) },
                        onPickCover = { viewModel.requestPickAlbumCover(it) },
                        onFilterMember = { viewModel.filterByMember(it) },
                        onItemClick = { item ->
                            if (state.isSelectionMode) viewModel.toggleSelection(item.id)
                            else viewModel.openViewer(item.id)
                        },
                        onItemLongClick = { item -> viewModel.enterSelectionMode(item.id) },
                        onEnterSelectionMode = { viewModel.enterSelectionMode() },
                        onStartSlideshow = { viewModel.openSlideshowStudio() },
                        modifier = Modifier.weight(1f),
                    )
                    NavTab.SEARCH -> SearchScreen(
                        filters = state.filters,
                        results = state.visibleItems,
                        mediaFlags = state.mediaFlags,
                        members = state.memberSummaries,
                        availableYears = state.availableYears,
                        selectedIds = state.selectedIds,
                        isSelectionMode = state.isSelectionMode,
                        columnCount = photoCols,
                        onQueryChange = { viewModel.updateSearchQuery(it) },
                        onMediaFilterChange = { viewModel.updateMediaFilter(it) },
                        onMemberChange = { viewModel.updateMemberFilter(it) },
                        onYearChange = { viewModel.updateYearFilter(it) },
                        onSortChange = { viewModel.updateSortOrder(it) },
                        onResetFilters = { viewModel.resetFilters() },
                        onItemClick = { item ->
                            if (state.isSelectionMode) viewModel.toggleSelection(item.id)
                            else viewModel.openViewer(item.id)
                        },
                        onItemLongClick = { item -> viewModel.enterSelectionMode(item.id) },
                        modifier = Modifier.weight(1f),
                    )
                    NavTab.LIBRARY -> LibraryScreen(
                        scope = state.libraryScope,
                        workspaceName = state.activeWorkspace?.name ?: "Signage",
                        inviteCode = state.activeWorkspace?.inviteCode,
                        isWorkspaceOwner = state.activeWorkspace?.ownerUid == viewModel.currentUserId,
                        memberCount = state.activeWorkspace?.memberUids?.size ?: 1,
                        workspaceCount = state.workspaces.size,
                        userEmail = viewModel.userEmail,
                        isOrganizerUnlocked = state.isOrganizerUnlocked,
                        favoriteCount = state.favoriteCount,
                        archiveCount = state.archiveCount,
                        trashCount = state.trashCount,
                        recentlyViewedCount = state.recentlyViewedCount,
                        connectedFolderCount = state.connectedFolders.size,
                        duplicateGroups = state.duplicateGroups,
                        scopedSections = state.dateSections,
                        scopedItems = state.visibleItems,
                        mediaFlags = state.mediaFlags,
                        selectedIds = state.selectedIds,
                        isSelectionMode = state.isSelectionMode,
                        themeMode = state.themeMode,
                        columnCount = photoCols,
                        gridColumnOverride = state.gridColumnOverride,
                        autoColumnCount = autoPhotoCols,
                        isWideScreen = isWide,
                        isTelevision = isTv,
                        tempCacheSizeBytes = state.tempCacheSizeBytes,
                        onOpenScope = { viewModel.openLibraryScope(it) },
                        onCloseScope = { viewModel.closeLibraryScope() },
                        onClearTrash = { viewModel.clearTrash() },
                        onHideDuplicateItem = { id -> viewModel.setTrashed(listOf(id), trashed = true) },
                        onItemClick = { item ->
                            if (state.isSelectionMode) viewModel.toggleSelection(item.id)
                            else viewModel.openViewer(item.id)
                        },
                        onItemLongClick = { item -> viewModel.enterSelectionMode(item.id) },
                        onEnterSelectionMode = { viewModel.enterSelectionMode() },
                        onOpenFolderManager = { viewModel.setShowFolderManager(true) },
                        onOpenTvCompanion = {
                            if (isTv) viewModel.openTvPairingDialog()
                            else viewModel.setShowPhoneLinkTvDialog(true)
                        },
                        onOpenInviteDialog = { viewModel.setShowInviteDialog(true) },
                        onOpenSwitchArchive = { viewModel.setShowSwitchArchiveDialog(true) },
                        onOpenJoinArchive = { viewModel.setShowJoinArchiveDialog(true) },
                        onOpenCreateArchive = { viewModel.setShowCreateArchiveDialog(true) },
                        onLeaveArchive = { viewModel.setShowLeaveArchiveConfirm(true) },
                        onDeleteArchive = { viewModel.setShowDeleteArchiveConfirm(true) },
                        onChangePin = { viewModel.startChangePinFlow() },
                        onToggleOrganizerLock = { viewModel.requestUnlockOrLock() },
                        onOpenThemeDialog = { viewModel.setShowThemeDialog(true) },
                        onOpenSetizenStudio = { viewModel.setShowSetizenStudio(true) },
                        onOpenAppUpdates = { viewModel.setShowAppUpdateDialog(true) },
                        onOpenSetupGuide = { viewModel.setShowSetupGuide(true) },
                        onGridColumnOverrideChange = { viewModel.setGridColumnOverride(it) },
                        onClearTempCache = { viewModel.clearTempCache() },
                        onSignOut = onSignOut,
                        currentVersionName = com.example.BuildConfig.VERSION_NAME,
                        updateAvailableTag = updateAvailableTag,
                        modifier = Modifier.weight(1f),
                    )
                }

                // Compact persistent background music mini-player docked across all tabs
                if (audioState.tracks.isNotEmpty()) {
                    MusicMiniPlayer(
                        audioState = audioState,
                        onOpenFullPlayer = { viewModel.setShowMusicPlayerSheet(true) },
                        onPlayPause = { viewModel.audioController.playPause() },
                        onNext = { viewModel.audioController.next() },
                        onStop = { viewModel.audioController.stop() },
                    )
                }
            }
        }

        val shellBg = if (isSetizen) Color.Transparent else MaterialTheme.colorScheme.background
        val chromeBg = if (isSetizen) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLow

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(shellBg)
                    .padding(overscanPad),
            ) {
                NavigationRail(
                    containerColor = chromeBg,
                    modifier = Modifier
                        .fillMaxHeight()
                        .setizenGlass(shape = RoundedCornerShape(18.dp), tintAlpha = 0.44f, borderAlpha = 0.3f),
                ) {
                    Spacer(Modifier.height(12.dp))
                    NavTab.entries.forEach { tab ->
                        NavigationRailItem(
                            selected = state.activeTab == tab,
                            onClick = { viewModel.selectTab(tab) },
                            icon = {
                                BadgedBox(badge = { if (tab == NavTab.LIBRARY && updateAvailableTag != null) Badge() }) {
                                    Icon(tabIcon(tab), contentDescription = tab.label)
                                }
                            },
                            label = { Text(tab.label) },
                            modifier = Modifier.tvFocusRing(RoundedCornerShape(14.dp)).testTag("nav_${tab.name.lowercase()}"),
                        )
                    }
                }
                Scaffold(
                    topBar = topBarContent,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    containerColor = shellBg,
                    contentWindowInsets = WindowInsets(0),
                    modifier = Modifier.weight(1f),
                ) { innerPadding ->
                    mainContent(
                        Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    )
                }
            }
        } else {
            Scaffold(
                topBar = topBarContent,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = shellBg,
                bottomBar = {
                    NavigationBar(
                        containerColor = chromeBg,
                        modifier = Modifier.setizenGlass(shape = RoundedCornerShape(0.dp), tintAlpha = 0.5f, borderAlpha = 0.28f),
                    ) {
                        NavTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = state.activeTab == tab,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    BadgedBox(badge = { if (tab == NavTab.LIBRARY && updateAvailableTag != null) Badge() }) {
                                        Icon(tabIcon(tab), contentDescription = tab.label)
                                    }
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                            )
                        }
                    }
                },
            ) { innerPadding ->
                mainContent(
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
        }

        // --- Fullscreen Media Viewers Overlay ---
        if (activeViewerItem != null) {
            val viewerList = remember(state.visibleItems, activeViewerItem.id) {
                val playable = state.visibleItems.filter { it.kind == MediaKind.PHOTO || it.kind == MediaKind.VIDEO }
                val base = playable.ifEmpty { state.visibleItems }.ifEmpty { listOf(activeViewerItem) }
                if (base.any { it.id == activeViewerItem.id }) base else listOf(activeViewerItem) + base
            }
            val viewerIndex = remember(viewerList, activeViewerItem.id) {
                viewerList.indexOfFirst { it.id == activeViewerItem.id }.coerceAtLeast(0)
            }
            val flags = state.mediaFlags[activeViewerItem.id]
            when (activeViewerItem.kind) {
                MediaKind.VIDEO -> VideoPlayerOverlay(
                    item = activeViewerItem,
                    isWideScreen = isWide,
                    showInfoPanel = state.showInfoPanel,
                    onClose = { viewModel.closeViewer() },
                    onToggleInfo = { viewModel.toggleInfoPanel() },
                    onCloseInfo = { viewModel.setInfoPanelVisible(false) },
                    onDownload = { viewModel.downloadItems(context, listOf(activeViewerItem)) },
                    inSlideshow = state.isSlideshowActive,
                    itemPositionLabel = if (viewerList.size > 1) "${viewerIndex + 1}/${viewerList.size}" else null,
                    onSlideshowNext = { viewModel.advanceSlideshow(1) },
                    onSlideshowPrev = { viewModel.advanceSlideshow(-1) },
                    onExitSlideshow = { viewModel.setSlideshowActive(false) },
                )
                MediaKind.PHOTO -> PhotoViewerOverlay(
                    items = viewerList,
                    activeItem = activeViewerItem,
                    flags = flags,
                    isWideScreen = isWide,
                    showInfoPanel = state.showInfoPanel,
                    startInSlideshow = state.isSlideshowActive,
                    slideshowConfig = state.slideshowConfig,
                    audioState = audioState,
                    onUpdateSlideshowConfig = { viewModel.updateSlideshowConfig(it) },
                    onOpenSlideshowStudio = { viewModel.openSlideshowStudio() },
                    onToggleMusicPlayPause = { viewModel.audioController.playPause() },
                    onNextMusicTrack = { viewModel.audioController.next() },
                    onToggleMusicMute = { viewModel.audioController.toggleMute() },
                    onOpenMusicQueue = { viewModel.setShowMusicPlayerSheet(true) },
                    onSelectItem = { viewModel.selectViewerItem(it) },
                    onClose = { viewModel.closeViewer() },
                    onToggleInfo = { viewModel.toggleInfoPanel() },
                    onCloseInfo = { viewModel.setInfoPanelVisible(false) },
                    onToggleFavorite = { viewModel.toggleFavorite(listOf(activeViewerItem.id)) },
                    onToggleArchive = {
                        viewModel.setArchived(listOf(activeViewerItem.id), archived = flags?.archived != true)
                    },
                    onMoveToTrash = { viewModel.setTrashed(listOf(activeViewerItem.id), trashed = true) },
                    onAddToAlbum = {
                        viewModel.enterSelectionMode(activeViewerItem.id)
                        viewModel.setShowAddToAlbumSheet(true)
                    },
                    onDownload = { viewModel.downloadItems(context, listOf(activeViewerItem)) },
                    onAddReaction = { emoji -> viewModel.addReaction(activeViewerItem.id, emoji) },
                    onSaveNote = { note -> viewModel.saveMemoryNote(activeViewerItem.id, note) },
                    onSlideshowActiveChanged = { active -> viewModel.setSlideshowActive(active) },
                )
                else -> FilePreviewOverlay(
                    item = activeViewerItem,
                    flags = flags,
                    isWideScreen = isWide,
                    showInfoPanel = state.showInfoPanel,
                    onClose = { viewModel.closeViewer() },
                    onToggleInfo = { viewModel.toggleInfoPanel() },
                    onCloseInfo = { viewModel.setInfoPanelVisible(false) },
                    onToggleFavorite = { viewModel.toggleFavorite(listOf(activeViewerItem.id)) },
                    onToggleArchive = {
                        viewModel.setArchived(listOf(activeViewerItem.id), archived = flags?.archived != true)
                    },
                    onMoveToTrash = { viewModel.setTrashed(listOf(activeViewerItem.id), trashed = true) },
                    onAddToAlbum = {
                        viewModel.enterSelectionMode(activeViewerItem.id)
                        viewModel.setShowAddToAlbumSheet(true)
                    },
                    onDownload = { viewModel.downloadItems(context, listOf(activeViewerItem)) },
                )
            }
        }

        // --- Dialogs & Modals ---
        state.pinDialog?.let { pinState ->
            PinKeypadDialog(
                state = pinState,
                onSubmit = { viewModel.submitPinEntry(it) },
                onDismiss = { viewModel.dismissPinDialog() },
            )
        }

        if (state.showFolderManager) {
            FolderManagerDialog(
                connectedFolders = state.connectedFolders,
                diagnostics = state.folderDiagnostics,
                candidates = state.folderCandidates,
                sharedTab = state.candidatesSharedTab,
                isLoadingCandidates = state.isLoadingCandidates,
                candidateError = state.candidateError,
                inviteCode = state.activeWorkspace?.inviteCode,
                workspaceName = state.activeWorkspace?.name ?: "Signage",
                initialFolderRole = state.folderManagerInitialRole,
                onConnectInput = { input, role -> viewModel.connectFolderFromInput(input, role) },
                onConnectCandidate = { cand, role -> viewModel.connectFolderCandidate(cand, role) },
                onDisconnectFolder = { viewModel.disconnectFolder(it) },
                onSwitchCandidateTab = { viewModel.loadFolderCandidates(it) },
                onRefreshSync = { viewModel.syncDriveNow(forceRefresh = true) },
                onNotify = { viewModel.showMessage(it) },
                onDismiss = { viewModel.setShowFolderManager(false) },
            )
        }

        if (state.showSetupGuide) {
            SetupGuideDialog(
                onNotify = { viewModel.showMessage(it) },
                onDismiss = { viewModel.setShowSetupGuide(false) },
            )
        }

        if (state.showThemeDialog) {
            ThemeSelectorDialog(
                current = state.themeMode,
                onSelect = { viewModel.setThemeMode(it) },
                onCustomizeSetizen = {
                    viewModel.setShowThemeDialog(false)
                    viewModel.setShowSetizenStudio(true)
                },
                onDismiss = { viewModel.setShowThemeDialog(false) },
            )
        }

        if (state.showSetizenStudio) {
            SetizenStudioDialog(
                config = state.setizenConfig,
                onUpdateConfig = { viewModel.updateSetizenConfig(it) },
                onApplySetizenTheme = { viewModel.setThemeMode(ThemeMode.SETIZEN) },
                onNotify = { viewModel.showMessage(it) },
                onDismiss = { viewModel.setShowSetizenStudio(false) },
            )
        }

        if (state.showAppUpdateDialog) {
            AppUpdateDialog(
                currentVersion = viewModel.updateManager.currentVersionName,
                factoryRepoSlug = viewModel.updateManager.factoryRepoSlug,
                settings = state.updateSettings,
                updateState = updateState,
                onUpdateSettings = { viewModel.updateAppUpdateSettings(it) },
                onCheckNow = { viewModel.checkForAppUpdatesNow() },
                onStartDownload = { viewModel.startAppUpdateDownload(it) },
                onCancelDownload = { viewModel.cancelAppUpdateDownload(it) },
                onOpenInstallPermission = { viewModel.updateManager.openInstallPermissionSettings() },
                onInstallReady = { viewModel.updateManager.recheckInstallPermissionAndInstall() },
                onDismiss = { viewModel.setShowAppUpdateDialog(false) },
            )
        }

        if (state.showSlideshowStudio) {
            SlideshowStudioDialog(
                initialConfig = state.slideshowConfig,
                musicFolderOptions = state.musicFolderOptions,
                photoCount = state.visibleItems.size,
                onAddMusicFolder = {
                    viewModel.closeSlideshowStudio()
                    viewModel.setShowFolderManager(true, initialRole = FolderRole.MUSIC)
                },
                onOpenQueueEditor = { updatedCfg ->
                    val chosen = state.musicFolderOptions.firstOrNull { it.folderId == updatedCfg.musicFolderId }
                        ?: state.musicFolderOptions.firstOrNull { it.tracks.isNotEmpty() }
                    if (chosen != null && chosen.tracks.isNotEmpty()) {
                        viewModel.audioController.loadQueue(
                            tracks = chosen.tracks,
                            folderId = chosen.folderId,
                            folderName = chosen.label,
                            shuffle = updatedCfg.musicShuffle,
                            repeatMode = updatedCfg.musicRepeatMode,
                            volume = updatedCfg.musicVolume,
                            autoPlay = false,
                        )
                    }
                    viewModel.setShowMusicPlayerSheet(true)
                },
                onSaveConfig = { viewModel.updateSlideshowConfig(it) },
                onStartSlideshow = { viewModel.startSlideshowFromStudio(it) },
                onDismiss = { viewModel.closeSlideshowStudio() },
            )
        }

        if (state.showMusicPlayerSheet) {
            MusicPlayerDialog(
                audioState = audioState,
                folderOptions = state.musicFolderOptions,
                onSelectFolder = { viewModel.playMusicFromFolder(it) },
                onAddMusicFolder = {
                    viewModel.setShowMusicPlayerSheet(false)
                    viewModel.setShowFolderManager(true, initialRole = FolderRole.MUSIC)
                },
                onPlayPause = { viewModel.audioController.playPause() },
                onNext = { viewModel.audioController.next() },
                onPrevious = { viewModel.audioController.previous() },
                onSeekTo = { viewModel.audioController.seekTo(it) },
                onToggleShuffle = { viewModel.audioController.toggleShuffle() },
                onCycleRepeat = { viewModel.audioController.cycleRepeatMode() },
                onVolumeChange = { viewModel.audioController.setVolume(it) },
                onToggleMute = { viewModel.audioController.toggleMute() },
                onPlayTrackAt = { viewModel.audioController.playTrackAt(it) },
                onMoveTrack = { from, to -> viewModel.audioController.moveTrack(from, to) },
                onRemoveTrack = { viewModel.audioController.removeTrack(it) },
                onStop = { viewModel.audioController.stop() },
                onDismiss = { viewModel.setShowMusicPlayerSheet(false) },
            )
        }

        if (state.showSwitchArchiveDialog) {
            SwitchArchiveDialog(
                workspaces = state.workspaces,
                activeWorkspaceId = state.activeWorkspace?.docId,
                currentUserId = viewModel.currentUserId,
                onSwitchTo = { viewModel.switchToWorkspace(it) },
                onJoinWithCode = { viewModel.setShowJoinArchiveDialog(true) },
                onCreateNew = { viewModel.setShowCreateArchiveDialog(true) },
                onDismiss = { viewModel.setShowSwitchArchiveDialog(false) },
            )
        }

        if (state.showJoinArchiveDialog) {
            JoinArchiveDialog(
                isBusy = state.workspaceBusy,
                errorMessage = state.workspaceError,
                onJoin = { viewModel.joinWorkspace(it) },
                onDismiss = { viewModel.setShowJoinArchiveDialog(false) },
            )
        }

        if (state.showCreateArchiveDialog) {
            CreateArchiveDialog(
                isBusy = state.workspaceBusy,
                errorMessage = state.workspaceError,
                onCreate = { name, pin -> viewModel.createWorkspace(name, pin) },
                onDismiss = { viewModel.setShowCreateArchiveDialog(false) },
            )
        }

        if (state.showDeleteArchiveConfirm) {
            val wsName = state.activeWorkspace?.name ?: "this archive"
            DeleteArchiveSafetyDialog(
                workspaceName = wsName,
                isBusy = state.workspaceBusy,
                onConfirmDelete = { viewModel.deleteActiveWorkspace() },
                onDismiss = { viewModel.setShowDeleteArchiveConfirm(false) },
            )
        }

        if (state.showLeaveArchiveConfirm) {
            val wsName = state.activeWorkspace?.name ?: "this archive"
            ConfirmActionDialog(
                title = "Leave \"$wsName\"?",
                body = "You'll be removed from this family archive and taken back to another archive or onboarding where you can join with a different code.",
                confirmLabel = "Leave Archive",
                destructive = true,
                onConfirm = { viewModel.leaveActiveWorkspace() },
                onDismiss = { viewModel.setShowLeaveArchiveConfirm(false) },
            )
        }

        if (state.showCreateAlbumDialog) {
            AlbumNameDialog(
                title = "Create Album",
                initialValue = "",
                confirmLabel = "Create",
                onConfirm = { name -> viewModel.createCustomAlbum(name, state.selectedIds.toList()) },
                onDismiss = { viewModel.setShowCreateAlbumDialog(false) },
            )
        }

        state.showRenameAlbumDialog?.let { album ->
            AlbumNameDialog(
                title = "Rename Album",
                initialValue = album.name,
                confirmLabel = "Save",
                onConfirm = { name -> viewModel.renameCustomAlbum(album, name) },
                onDismiss = { viewModel.requestRenameAlbum(null) },
            )
        }

        state.showDeleteAlbumDialog?.let { album ->
            ConfirmActionDialog(
                title = "Delete \"${album.name}\"?",
                body = "This removes the album metadata from Signage only. Photos and videos stay safe in Google Drive.",
                confirmLabel = "Delete",
                destructive = true,
                onConfirm = { viewModel.deleteCustomAlbum(album) },
                onDismiss = { viewModel.requestDeleteAlbum(null) },
            )
        }

        if (state.showAddToAlbumSheet) {
            AddToAlbumDialog(
                albums = state.customAlbums,
                onPickAlbum = { album -> viewModel.addItemsToAlbum(album, state.selectedIds) },
                onCreateNew = {
                    viewModel.setShowAddToAlbumSheet(false)
                    viewModel.setShowCreateAlbumDialog(true)
                },
                onDismiss = { viewModel.setShowAddToAlbumSheet(false) },
            )
        }

        state.showPickCoverAlbum?.let { album ->
            val items = album.itemIds.mapNotNull { state.itemById[it] }
            PickAlbumCoverDialog(
                album = album,
                items = items,
                onPickCover = { itemId -> viewModel.setAlbumCover(album, itemId) },
                onDismiss = { viewModel.requestPickAlbumCover(null) },
            )
        }

        if (state.showInviteDialog) {
            val code = state.activeWorkspace?.inviteCode.orEmpty()
            val wsName = state.activeWorkspace?.name ?: "Signage"
            AlertDialog(
                onDismissRequest = { viewModel.setShowInviteDialog(false) },
                title = { Text("Invite Family Members") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Share this code so relatives can join \"$wsName\" after signing in with Google. Also share your Drive folders with their Gmail accounts as Viewer.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(code, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                IconButton(
                                    onClick = { context.copyToClipboard("Invite code", code) },
                                    modifier = Modifier.tvFocusRing(),
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy code")
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            context.sharePlainText(
                                "Join $wsName on Signage",
                                "Join our family gallery \"$wsName\" in Signage using invite code: $code"
                            )
                        },
                        modifier = Modifier.tvFocusRing(RoundedCornerShape(50)).testTag("invite_dialog_share"),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { viewModel.setShowInviteDialog(false) },
                        modifier = Modifier.tvFocusRing(RoundedCornerShape(50)),
                    ) {
                        Text("Done")
                    }
                },
            )
        }

        if (state.showTvDrivePairingDialog) {
            TvDrivePairingDialog(
                initialErrorHint = state.tvPairingErrorHint,
                onTokenReceived = { token -> viewModel.onTvPairingTokenReceived(token) },
                onTryDirectGooglePrompt = { viewModel.tryDirectTvDrivePrompt() },
                onDismiss = { viewModel.dismissTvPairingDialog() },
            )
        }

        if (state.showPhoneLinkTvDialog) {
            PhoneLinkTvDialog(
                isBusy = state.phoneLinkTvBusy,
                statusError = state.phoneLinkTvError,
                didSucceed = state.phoneLinkTvSucceeded,
                onSendToTv = { host, port, pin -> viewModel.sendDriveTokenToTv(host, port, pin) },
                onDismiss = { viewModel.setShowPhoneLinkTvDialog(false) },
            )
        }
    }
    }
}

@Composable
private fun ThemeSelectorDialog(
    current: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    onCustomizeSetizen: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose Theme") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(
                    ThemeMode.SYSTEM to "Follow system theme",
                    ThemeMode.LIGHT to "Light mode",
                    ThemeMode.DARK to "Dark mode",
                    ThemeMode.SETIZEN to "Setizen · Cyberpunk glass & wallpapers",
                ).forEach { (mode, label) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .tvFocusRing(RoundedCornerShape(10.dp))
                            .selectable(
                                selected = current == mode,
                                onClick = { onSelect(mode) },
                                role = Role.RadioButton,
                            )
                            .padding(horizontal = 8.dp, vertical = 10.dp)
                            .testTag("theme_option_${mode.name.lowercase()}"),
                    ) {
                        RadioButton(
                            selected = current == mode,
                            onClick = null,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onCustomizeSetizen,
                    modifier = Modifier.fillMaxWidth().tvFocusRing(RoundedCornerShape(50)).testTag("open_setizen_studio_from_theme"),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Customize Setizen Wallpapers")
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.tvFocusRing(RoundedCornerShape(50)),
            ) {
                Text("Close")
            }
        },
    )
}

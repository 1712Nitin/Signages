package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.audio.BackgroundAudioController
import com.example.data.auth.GoogleDriveAuthManager
import com.example.data.auth.TvCompanionAuth
import com.example.data.drive.DriveAuthError
import com.example.data.drive.DriveClient
import com.example.data.drive.DriveIndexCache
import com.example.data.firebase.WorkspaceRepository
import com.example.data.logic.GalleryLogic
import com.example.data.logic.PinCrypto
import com.example.data.model.AlbumSummary
import com.example.data.model.AudioQueueState
import com.example.data.model.ConnectedFolder
import com.example.data.model.CustomAlbum
import com.example.data.model.DateSection
import com.example.data.model.DuplicateGroup
import com.example.data.model.FamilyWorkspaceDoc
import com.example.data.model.FolderDiagnostic
import com.example.data.model.FolderRole
import com.example.data.model.GalleryFilters
import com.example.data.model.IndexProgress
import com.example.data.model.LibraryScope
import com.example.data.model.MediaFilter
import com.example.data.model.MediaFlags
import com.example.data.model.MediaItem
import com.example.data.model.MediaKind
import com.example.data.model.MemberSummary
import com.example.data.model.MusicFolderOption
import com.example.data.model.SetizenConfig
import com.example.data.model.SharedFolderCandidate
import com.example.data.model.SlideshowConfig
import com.example.data.model.SortOrder
import com.example.data.model.UserProfileDoc
import com.example.data.prefs.PreferencesStore
import com.example.data.update.AppUpdateManager
import com.example.data.update.AppUpdateState
import com.example.data.update.ReleaseInfo
import com.example.data.update.UpdateSettings
import com.example.ui.theme.ThemeMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class NavTab(val label: String) {
    PHOTOS("Photos"),
    ALBUMS("Albums"),
    SEARCH("Search"),
    LIBRARY("Library"),
}

sealed interface AlbumSelection {
    data class DriveAlbum(val albumId: String, val albumName: String) : AlbumSelection
    data class Custom(val albumId: String) : AlbumSelection
}

data class PinDialogState(
    val mode: PinDialogMode,
    val title: String,
    val subtitle: String,
    val error: String? = null,
)

enum class PinDialogMode {
    UNLOCK,
    CHANGE_CURRENT,
    CHANGE_NEW,
    CHANGE_CONFIRM,
}

data class KinsfolkUiState(
    val isLoadingWorkspace: Boolean = true,
    val userProfile: UserProfileDoc? = null,
    val workspaces: List<FamilyWorkspaceDoc> = emptyList(),
    val activeWorkspace: FamilyWorkspaceDoc? = null,
    val workspaceError: String? = null,
    val workspaceBusy: Boolean = false,

    val connectedFolders: List<ConnectedFolder> = emptyList(),
    val customAlbums: List<CustomAlbum> = emptyList(),
    val mediaFlags: Map<String, MediaFlags> = emptyMap(),

    val mediaItems: List<MediaItem> = emptyList(),
    val musicOnlyItems: List<MediaItem> = emptyList(),
    val isIndexing: Boolean = false,
    val hasSyncedOnce: Boolean = false,
    val indexProgress: IndexProgress? = null,
    val folderDiagnostics: List<FolderDiagnostic> = emptyList(),
    val syncWarnings: List<String> = emptyList(),
    val syncError: String? = null,
    val needsDriveAuth: Boolean = false,

    val activeTab: NavTab = NavTab.PHOTOS,
    val libraryScope: LibraryScope = LibraryScope.TIMELINE,
    val selectedAlbum: AlbumSelection? = null,
    val filters: GalleryFilters = GalleryFilters(),

    val selectedIds: Set<String> = emptySet(),
    val isSelectionMode: Boolean = false,

    val activeViewerItemId: String? = null,
    val startSlideshowOnOpen: Boolean = false,
    val isSlideshowActive: Boolean = false,
    val showInfoPanel: Boolean = false,

    val showFolderManager: Boolean = false,
    val folderManagerInitialRole: FolderRole = FolderRole.MEDIA,
    val showSetupGuide: Boolean = false,
    val showThemeDialog: Boolean = false,
    val showSetizenStudio: Boolean = false,
    val showAppUpdateDialog: Boolean = false,
    val showSlideshowStudio: Boolean = false,
    val showMusicPlayerSheet: Boolean = false,
    val showSwitchArchiveDialog: Boolean = false,
    val showJoinArchiveDialog: Boolean = false,
    val showCreateArchiveDialog: Boolean = false,
    val showDeleteArchiveConfirm: Boolean = false,
    val showLeaveArchiveConfirm: Boolean = false,
    val showCreateAlbumDialog: Boolean = false,
    val showAddToAlbumSheet: Boolean = false,
    val showRenameAlbumDialog: CustomAlbum? = null,
    val showDeleteAlbumDialog: CustomAlbum? = null,
    val showPickCoverAlbum: CustomAlbum? = null,
    val showInviteDialog: Boolean = false,
    val showTvDrivePairingDialog: Boolean = false,
    val tvPairingErrorHint: String? = null,
    val showPhoneLinkTvDialog: Boolean = false,
    val phoneLinkTvBusy: Boolean = false,
    val phoneLinkTvError: String? = null,
    val phoneLinkTvSucceeded: Boolean = false,

    val folderCandidates: List<SharedFolderCandidate> = emptyList(),
    val isLoadingCandidates: Boolean = false,
    val candidateError: String? = null,
    val candidatesSharedTab: Boolean = true,

    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val setizenConfig: SetizenConfig = SetizenConfig(),
    val slideshowConfig: SlideshowConfig = SlideshowConfig(),
    val updateSettings: UpdateSettings = UpdateSettings(),
    val recentlyViewedIds: List<String> = emptyList(),
    val gridColumnOverride: Int = 0,
    val tempCacheSizeBytes: Long = 0L,

    val isOrganizerUnlocked: Boolean = false,
    val pinDialog: PinDialogState? = null,

    val isDownloading: Boolean = false,
) {
    val itemById: Map<String, MediaItem>
        get() = mediaItems.associateBy { it.id }

    val musicFolderOptions: List<MusicFolderOption>
        get() {
            val allAudio = (mediaItems.filter { it.kind == MediaKind.AUDIO } + musicOnlyItems).distinctBy { it.id }
            val byRoot = allAudio.groupBy { it.rootFolderId }
            return connectedFolders.mapNotNull { folder ->
                val tracks = byRoot[folder.id].orEmpty().sortedBy { it.name.lowercase() }
                if (tracks.isEmpty() && folder.folderRole != FolderRole.MUSIC) null
                else MusicFolderOption(
                    folderId = folder.id,
                    label = folder.label,
                    folderRole = folder.folderRole,
                    tracks = tracks,
                )
            }
        }

    val availableYears: List<String>
        get() = GalleryLogic.extractAvailableYears(mediaItems)

    val driveAlbumSummaries: List<AlbumSummary>
        get() = GalleryLogic.buildAlbumSummaries(mediaItems, mediaFlags)

    val customAlbumSummaries: List<AlbumSummary>
        get() {
            val lookup = itemById
            return customAlbums.map { GalleryLogic.buildCustomAlbumSummary(it, lookup, mediaFlags) }
        }

    val memberSummaries: List<MemberSummary>
        get() = GalleryLogic.buildMemberSummaries(mediaItems, mediaFlags)

    val duplicateGroups: List<DuplicateGroup>
        get() = GalleryLogic.detectDuplicates(mediaItems, mediaFlags)

    val favoriteCount: Int
        get() = mediaItems.count { mediaFlags[it.id]?.trashed != true && mediaFlags[it.id]?.favorite == true }

    val archiveCount: Int
        get() = mediaItems.count { mediaFlags[it.id]?.trashed != true && mediaFlags[it.id]?.archived == true }

    val trashCount: Int
        get() = mediaItems.count { mediaFlags[it.id]?.trashed == true }

    val recentlyViewedCount: Int
        get() {
            val visibleIds = mediaItems.asSequence().filter { mediaFlags[it.id]?.trashed != true }.map { it.id }.toSet()
            return recentlyViewedIds.count { it in visibleIds }
        }

    val activeCustomAlbum: CustomAlbum?
        get() {
            val sel = selectedAlbum as? AlbumSelection.Custom ?: return null
            return customAlbums.firstOrNull { it.id == sel.albumId }
        }

    val visibleItems: List<MediaItem>
        get() {
            val effectiveFilters = when (val sel = selectedAlbum) {
                is AlbumSelection.DriveAlbum -> filters.copy(albumId = sel.albumId)
                else -> filters
            }
            val customIds = activeCustomAlbum?.itemIds?.toSet()
            return GalleryLogic.filterAndSortMedia(
                items = mediaItems,
                filters = effectiveFilters,
                flags = mediaFlags,
                scope = if (selectedAlbum != null) LibraryScope.TIMELINE else libraryScope,
                recentlyViewedIds = recentlyViewedIds,
                customAlbumItemIds = customIds,
            )
        }

    val dateSections: List<DateSection>
        get() = GalleryLogic.groupItemsByDateSection(visibleItems)
}

class KinsfolkViewModel(
    private val appContext: Context,
    private val workspaceRepo: WorkspaceRepository,
    private val driveClient: DriveClient,
    private val preferencesStore: PreferencesStore,
    val currentUserId: String,
    val userEmail: String,
    val userDisplayName: String,
    private val driveIndexCache: DriveIndexCache = DriveIndexCache(appContext),
    private val onReadCacheBytes: suspend () -> Long = { driveIndexCache.sizeBytes() },
    private val onClearCaches: suspend () -> Unit = { driveIndexCache.clear() },
) : ViewModel() {

    private val _uiState = MutableStateFlow(KinsfolkUiState())
    val uiState: StateFlow<KinsfolkUiState> = _uiState.asStateFlow()

    val audioController = BackgroundAudioController(appContext.applicationContext, viewModelScope)
    val audioState: StateFlow<AudioQueueState> = audioController.state

    val updateManager = AppUpdateManager(appContext.applicationContext)
    val updateState: StateFlow<AppUpdateState> = updateManager.state

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _requestDriveAuth = MutableSharedFlow<Boolean>(extraBufferCapacity = 4)
    val requestDriveAuth: SharedFlow<Boolean> = _requestDriveAuth.asSharedFlow()

    private var bucketJobs: List<Job> = emptyList()
    private var activeWorkspaceId: String? = null
    private var syncJob: Job? = null
    private var lastSyncedFolderKey: String = ""
    private var pendingOrganizerAction: (() -> Unit)? = null
    private var pendingNewPin: String = ""
    private var pendingDriveActionAfterAuth: (() -> Unit)? = null

    init {
        observePreferences()
        observeWorkspaceMembership()
        refreshTempCacheSize()
    }

    override fun onCleared() {
        audioController.release()
        super.onCleared()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            preferencesStore.themeMode.collect { mode ->
                _uiState.update { it.copy(themeMode = mode) }
            }
        }
        viewModelScope.launch {
            preferencesStore.setizenConfig.collect { cfg ->
                _uiState.update { it.copy(setizenConfig = cfg) }
            }
        }
        viewModelScope.launch {
            preferencesStore.sortOrder.collect { sort ->
                _uiState.update { it.copy(filters = it.filters.copy(sortBy = sort)) }
            }
        }
        viewModelScope.launch {
            preferencesStore.slideshowConfig.collect { cfg ->
                _uiState.update { it.copy(slideshowConfig = cfg) }
            }
        }
        viewModelScope.launch {
            preferencesStore.recentlyViewedIds.collect { ids ->
                _uiState.update { it.copy(recentlyViewedIds = ids) }
            }
        }
        viewModelScope.launch {
            preferencesStore.gridColumnOverride.collect { cols ->
                _uiState.update { it.copy(gridColumnOverride = cols) }
            }
        }
        var didAutoCheck = false
        viewModelScope.launch {
            preferencesStore.updateSettings.collect { settings ->
                _uiState.update { it.copy(updateSettings = settings) }
                if (!didAutoCheck && settings.autoCheckUpdates) {
                    didAutoCheck = true
                    val dayMs = 24L * 60L * 60L * 1000L
                    if (System.currentTimeMillis() - settings.lastCheckedAtMs > dayMs) {
                        val rel = updateManager.checkForUpdates(settings.activeRepoSlug, quiet = true)
                        val updated = settings.copy(
                            lastCheckedAtMs = System.currentTimeMillis(),
                            latestKnownTag = rel?.tagName,
                        )
                        preferencesStore.setUpdateSettings(updated)
                    }
                }
            }
        }
    }

    private fun observeWorkspaceMembership() {
        viewModelScope.launch {
            workspaceRepo.observeUserProfile(currentUserId)
                .catch { error ->
                    val fsError = findFirestoreException(error)
                    if (fsError == null && error is CancellationException) throw error
                    _uiState.update { it.copy(workspaceError = fsError?.localizedMessage ?: error.localizedMessage) }
                }
                .collect { profile ->
                    _uiState.update { it.copy(userProfile = profile) }
                    resolveActiveWorkspace()
                }
        }
        viewModelScope.launch {
            workspaceRepo.observeWorkspaces(currentUserId)
                .catch { error ->
                    val fsError = findFirestoreException(error)
                    if (fsError == null && error is CancellationException) throw error
                    _uiState.update {
                        it.copy(
                            isLoadingWorkspace = false,
                            workspaceError = fsError?.localizedMessage ?: error.localizedMessage,
                        )
                    }
                }
                .collect { list ->
                    _uiState.update { it.copy(workspaces = list, isLoadingWorkspace = false) }
                    resolveActiveWorkspace()
                }
        }
    }

    private fun resolveActiveWorkspace() {
        val state = _uiState.value
        if (state.workspaceBusy) return
        val desiredId = state.userProfile?.activeWorkspaceId
        val active = state.workspaces.firstOrNull { it.docId == desiredId }
            ?: state.workspaces.firstOrNull()

        _uiState.update { it.copy(activeWorkspace = active) }
        if (active != null && active.docId != activeWorkspaceId) {
            attachWorkspaceBuckets(active.docId)
        } else if (active == null && activeWorkspaceId != null) {
            detachWorkspaceBuckets()
        }
    }

    private fun detachWorkspaceBuckets() {
        bucketJobs.forEach { it.cancel() }
        bucketJobs = emptyList()
        activeWorkspaceId = null
        lastSyncedFolderKey = ""
        audioController.stop()
        _uiState.update {
            it.copy(
                connectedFolders = emptyList(),
                customAlbums = emptyList(),
                mediaFlags = emptyMap(),
                mediaItems = emptyList(),
                musicOnlyItems = emptyList(),
                isOrganizerUnlocked = false,
            )
        }
    }

    private fun attachWorkspaceBuckets(workspaceId: String) {
        detachWorkspaceBuckets()
        activeWorkspaceId = workspaceId
        val foldersJob = viewModelScope.launch {
            workspaceRepo.observeFolders(workspaceId)
                .catch { error ->
                    val fsError = findFirestoreException(error)
                    if (fsError == null && error is CancellationException) throw error
                    emitMessage("Could not sync folders: ${fsError?.localizedMessage ?: error.localizedMessage}")
                }
                .collect { folders ->
                    val deduped = GalleryLogic.dedupeConnectedFolders(folders)
                    _uiState.update { it.copy(connectedFolders = deduped) }
                    val key = deduped.joinToString("|") { "${it.id}:${it.resourceKey.orEmpty()}:${it.folderRole.name}" }
                    if (deduped.isNotEmpty() && key != lastSyncedFolderKey) {
                        val cached = driveIndexCache.load(workspaceId, key)
                        if (cached != null) {
                            lastSyncedFolderKey = key
                            _uiState.update {
                                it.copy(
                                    mediaItems = cached.result.items,
                                    musicOnlyItems = cached.result.musicOnlyItems,
                                    folderDiagnostics = cached.result.folderDiagnostics,
                                    syncWarnings = cached.result.warnings,
                                    isIndexing = false,
                                    hasSyncedOnce = true,
                                    indexProgress = null,
                                    needsDriveAuth = GoogleDriveAuthManager.getTokenOrNull() == null,
                                )
                            }
                            refreshTempCacheSize()
                        } else if (GoogleDriveAuthManager.getTokenOrNull() != null) {
                            syncDriveNow(forceRefresh = true)
                        } else {
                            _uiState.update { it.copy(needsDriveAuth = true) }
                        }
                    } else if (deduped.isEmpty()) {
                        lastSyncedFolderKey = ""
                        driveIndexCache.clear()
                        refreshTempCacheSize()
                        _uiState.update {
                            it.copy(mediaItems = emptyList(), musicOnlyItems = emptyList(), folderDiagnostics = emptyList(), syncWarnings = emptyList())
                        }
                    }
                }
        }
        val albumsJob = viewModelScope.launch {
            workspaceRepo.observeAlbums(workspaceId)
                .catch { error ->
                    val fsError = findFirestoreException(error)
                    if (fsError == null && error is CancellationException) throw error
                    emitMessage("Could not sync albums: ${fsError?.localizedMessage ?: error.localizedMessage}")
                }
                .collect { albums ->
                    _uiState.update { it.copy(customAlbums = albums) }
                }
        }
        val flagsJob = viewModelScope.launch {
            workspaceRepo.observeFlags(workspaceId)
                .catch { error ->
                    val fsError = findFirestoreException(error)
                    if (fsError == null && error is CancellationException) throw error
                    emitMessage("Could not sync library flags: ${fsError?.localizedMessage ?: error.localizedMessage}")
                }
                .collect { flags ->
                    _uiState.update { it.copy(mediaFlags = flags) }
                }
        }
        bucketJobs = listOf(foldersJob, albumsJob, flagsJob)
    }

    private fun findFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    fun showMessage(msg: String) {
        emitMessage(msg)
    }

    private fun emitMessage(msg: String) {
        _messages.tryEmit(msg)
    }

    // --- Workspace Onboarding ---

    fun createWorkspace(name: String, pin: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(workspaceBusy = true, workspaceError = null) }
            val result = workspaceRepo.createWorkspace(name, pin, userDisplayName)
            result.onSuccess {
                _uiState.update {
                    it.copy(
                        workspaceBusy = false,
                        isOrganizerUnlocked = true,
                        showCreateArchiveDialog = false,
                        activeTab = NavTab.PHOTOS,
                    )
                }
                resolveActiveWorkspace()
                emitMessage("Family library created. Organizer mode unlocked.")
            }.onFailure { err ->
                _uiState.update { it.copy(workspaceBusy = false, workspaceError = err.localizedMessage) }
                resolveActiveWorkspace()
            }
        }
    }

    fun joinWorkspace(inviteCode: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(workspaceBusy = true, workspaceError = null) }
            val result = workspaceRepo.joinWorkspaceByInviteCode(inviteCode, userDisplayName)
            result.onSuccess {
                _uiState.update {
                    it.copy(
                        workspaceBusy = false,
                        showJoinArchiveDialog = false,
                        activeTab = NavTab.PHOTOS,
                    )
                }
                resolveActiveWorkspace()
                emitMessage("Joined family archive.")
            }.onFailure { err ->
                _uiState.update { it.copy(workspaceBusy = false, workspaceError = err.localizedMessage) }
                resolveActiveWorkspace()
            }
        }
    }

    fun switchToWorkspace(workspaceId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(workspaceBusy = true, workspaceError = null) }
            workspaceRepo.saveActiveWorkspace(currentUserId, workspaceId, userDisplayName)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            workspaceBusy = false,
                            showSwitchArchiveDialog = false,
                            activeTab = NavTab.PHOTOS,
                            selectedAlbum = null,
                            libraryScope = LibraryScope.TIMELINE,
                        )
                    }
                    resolveActiveWorkspace()
                    emitMessage("Switched family archive.")
                }
                .onFailure { err ->
                    _uiState.update { it.copy(workspaceBusy = false) }
                    emitMessage(err.localizedMessage ?: "Could not switch archive.")
                }
        }
    }

    fun leaveActiveWorkspace() {
        val ws = _uiState.value.activeWorkspace ?: return
        val fallbackId = _uiState.value.workspaces.firstOrNull { it.docId != ws.docId }?.docId
        viewModelScope.launch {
            _uiState.update { it.copy(workspaceBusy = true, showLeaveArchiveConfirm = false) }
            workspaceRepo.leaveWorkspace(ws.docId, fallbackId, userDisplayName)
                .onSuccess {
                    detachWorkspaceBuckets()
                    clearTempCacheInternal()
                    _uiState.update {
                        it.copy(
                            workspaceBusy = false,
                            activeTab = NavTab.PHOTOS,
                            selectedAlbum = null,
                            libraryScope = LibraryScope.TIMELINE,
                        )
                    }
                    resolveActiveWorkspace()
                    emitMessage("Left \"${ws.name}\".")
                }
                .onFailure { err ->
                    _uiState.update { it.copy(workspaceBusy = false) }
                    emitMessage(err.localizedMessage ?: "Could not leave archive.")
                }
        }
    }

    fun deleteActiveWorkspace() {
        val ws = _uiState.value.activeWorkspace ?: return
        if (ws.ownerUid != currentUserId) {
            emitMessage("Only the archive creator can delete it.")
            return
        }
        val fallbackId = _uiState.value.workspaces.firstOrNull { it.docId != ws.docId }?.docId
        viewModelScope.launch {
            _uiState.update { it.copy(workspaceBusy = true, showDeleteArchiveConfirm = false) }
            workspaceRepo.deleteWorkspace(ws.docId, ws.inviteCode, fallbackId, userDisplayName)
                .onSuccess {
                    detachWorkspaceBuckets()
                    clearTempCacheInternal()
                    _uiState.update {
                        it.copy(
                            workspaceBusy = false,
                            activeTab = NavTab.PHOTOS,
                            selectedAlbum = null,
                            libraryScope = LibraryScope.TIMELINE,
                        )
                    }
                    resolveActiveWorkspace()
                    emitMessage("Deleted \"${ws.name}\" metadata (Google Drive files untouched).")
                }
                .onFailure { err ->
                    _uiState.update { it.copy(workspaceBusy = false) }
                    emitMessage(err.localizedMessage ?: "Could not delete archive.")
                }
        }
    }

    fun clearWorkspaceError() {
        _uiState.update { it.copy(workspaceError = null) }
    }

    // --- Drive Authorization & Sync ---

    fun onDriveTokenObtained() {
        _uiState.update { it.copy(needsDriveAuth = false, syncError = null) }
        val pending = pendingDriveActionAfterAuth
        pendingDriveActionAfterAuth = null
        if (pending != null) {
            pending()
        } else {
            syncDriveNow()
        }
    }

    fun onDriveAuthFailed(message: String, isTv: Boolean = false) {
        pendingDriveActionAfterAuth = null
        _uiState.update {
            it.copy(
                syncError = message,
                isIndexing = false,
                needsDriveAuth = true,
                phoneLinkTvBusy = false,
                phoneLinkTvError = if (it.showPhoneLinkTvDialog) message else it.phoneLinkTvError,
                showTvDrivePairingDialog = if (isTv) true else it.showTvDrivePairingDialog,
                tvPairingErrorHint = if (isTv) {
                    "Google TV blocked the on-TV consent screen. Pair with Signage on your phone over Wi-Fi instead."
                } else {
                    it.tvPairingErrorHint
                },
            )
        }
        emitMessage(message)
    }

    fun openTvPairingDialog(errorHint: String? = null) {
        _uiState.update {
            it.copy(
                showTvDrivePairingDialog = true,
                tvPairingErrorHint = errorHint,
                isIndexing = false,
            )
        }
    }

    fun dismissTvPairingDialog() {
        _uiState.update { it.copy(showTvDrivePairingDialog = false, tvPairingErrorHint = null) }
    }

    fun tryDirectTvDrivePrompt() {
        _uiState.update { it.copy(showTvDrivePairingDialog = false, tvPairingErrorHint = null) }
        _requestDriveAuth.tryEmit(true)
    }

    fun onTvPairingTokenReceived(token: String) {
        GoogleDriveAuthManager.setInMemoryToken(token)
        _uiState.update {
            it.copy(
                showTvDrivePairingDialog = false,
                tvPairingErrorHint = null,
                needsDriveAuth = false,
                syncError = null,
            )
        }
        emitMessage("Google Drive connected from your phone!")
        onDriveTokenObtained()
    }

    fun setShowPhoneLinkTvDialog(show: Boolean) {
        _uiState.update {
            it.copy(
                showPhoneLinkTvDialog = show,
                phoneLinkTvBusy = false,
                phoneLinkTvError = if (show) null else it.phoneLinkTvError,
                phoneLinkTvSucceeded = if (show) false else it.phoneLinkTvSucceeded,
            )
        }
    }

    fun sendDriveTokenToTv(host: String, port: Int, pin: String) {
        _uiState.update { it.copy(phoneLinkTvBusy = true, phoneLinkTvError = null, phoneLinkTvSucceeded = false) }
        val existing = GoogleDriveAuthManager.getTokenOrNull()
        if (!existing.isNullOrBlank()) {
            deliverTokenToTv(host, port, pin, existing)
        } else {
            pendingDriveActionAfterAuth = {
                val fresh = GoogleDriveAuthManager.getTokenOrNull()
                if (!fresh.isNullOrBlank()) {
                    deliverTokenToTv(host, port, pin, fresh)
                } else {
                    _uiState.update {
                        it.copy(
                            phoneLinkTvBusy = false,
                            phoneLinkTvError = "Could not authorize Google Drive on this phone.",
                        )
                    }
                }
            }
            _requestDriveAuth.tryEmit(false)
        }
    }

    private fun deliverTokenToTv(host: String, port: Int, pin: String, token: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(phoneLinkTvBusy = true, phoneLinkTvError = null) }
            TvCompanionAuth.sendTokenToTv(host = host, port = port, pin = pin, accessToken = token)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            phoneLinkTvBusy = false,
                            phoneLinkTvError = null,
                            phoneLinkTvSucceeded = true,
                        )
                    }
                    emitMessage("Sent Drive access to TV!")
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            phoneLinkTvBusy = false,
                            phoneLinkTvError = err.localizedMessage ?: "Failed to connect to TV.",
                            phoneLinkTvSucceeded = false,
                        )
                    }
                }
        }
    }

    fun connectDrivePressed() {
        pendingDriveActionAfterAuth = { syncDriveNow() }
        _requestDriveAuth.tryEmit(false)
    }

    private fun withDriveToken(action: (String) -> Unit) {
        val token = GoogleDriveAuthManager.getTokenOrNull()
        if (!token.isNullOrBlank()) {
            action(token)
        } else {
            pendingDriveActionAfterAuth = {
                GoogleDriveAuthManager.getTokenOrNull()?.let(action)
            }
            _requestDriveAuth.tryEmit(false)
        }
    }

    fun syncDriveNow(forceRefresh: Boolean = false) {
        val folders = _uiState.value.connectedFolders
        if (folders.isEmpty()) {
            _uiState.update { it.copy(isIndexing = false, hasSyncedOnce = true, mediaItems = emptyList()) }
            return
        }
        val wsId = activeWorkspaceId
        val folderKey = folders.joinToString("|") { "${it.id}:${it.resourceKey.orEmpty()}:${it.folderRole.name}" }
        if (!forceRefresh && wsId != null) {
            viewModelScope.launch {
                val cached = driveIndexCache.load(wsId, folderKey)
                if (cached != null) {
                    lastSyncedFolderKey = folderKey
                    _uiState.update {
                        it.copy(
                            mediaItems = cached.result.items,
                            musicOnlyItems = cached.result.musicOnlyItems,
                            folderDiagnostics = cached.result.folderDiagnostics,
                            syncWarnings = cached.result.warnings,
                            isIndexing = false,
                            hasSyncedOnce = true,
                            indexProgress = null,
                            needsDriveAuth = GoogleDriveAuthManager.getTokenOrNull() == null,
                        )
                    }
                    refreshTempCacheSize()
                } else {
                    performDriveSync(wsId, folderKey, folders)
                }
            }
            return
        }
        performDriveSync(wsId, folderKey, folders)
    }

    private fun performDriveSync(
        wsId: String?,
        folderKey: String,
        folders: List<ConnectedFolder>,
    ) {
        val token = GoogleDriveAuthManager.getTokenOrNull()
        if (token.isNullOrBlank()) {
            _uiState.update { it.copy(needsDriveAuth = true) }
            _requestDriveAuth.tryEmit(false)
            return
        }
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            _uiState.update { it.copy(isIndexing = true, syncError = null, syncWarnings = emptyList()) }
            try {
                val result = driveClient.indexConnectedFolders(
                    accessToken = token,
                    folders = folders,
                    onProgress = { prog ->
                        _uiState.update { it.copy(indexProgress = prog) }
                    }
                )
                lastSyncedFolderKey = folderKey
                if (wsId != null) {
                    driveIndexCache.save(wsId, folderKey, result)
                }
                _uiState.update {
                    it.copy(
                        mediaItems = result.items,
                        musicOnlyItems = result.musicOnlyItems,
                        folderDiagnostics = result.folderDiagnostics,
                        syncWarnings = result.warnings,
                        isIndexing = false,
                        hasSyncedOnce = true,
                        indexProgress = null,
                        needsDriveAuth = false,
                    )
                }
                refreshTempCacheSize()
            } catch (e: DriveAuthError) {
                GoogleDriveAuthManager.clearInMemoryToken()
                _uiState.update {
                    it.copy(
                        isIndexing = false,
                        needsDriveAuth = true,
                        syncError = "Your Google Drive session expired. Tap Reconnect Drive to refresh.",
                        indexProgress = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isIndexing = false,
                        syncError = e.localizedMessage ?: "Failed to sync Google Drive folders.",
                        indexProgress = null,
                    )
                }
            }
        }
    }

    fun loadFolderCandidates(sharedOnly: Boolean) {
        _uiState.update { it.copy(candidatesSharedTab = sharedOnly, isLoadingCandidates = true, candidateError = null) }
        withDriveToken { token ->
            viewModelScope.launch {
                try {
                    val list = driveClient.listDriveFolderCandidates(token, sharedOnly)
                    _uiState.update { it.copy(folderCandidates = list, isLoadingCandidates = false) }
                } catch (e: DriveAuthError) {
                    GoogleDriveAuthManager.clearInMemoryToken()
                    _uiState.update { it.copy(isLoadingCandidates = false, needsDriveAuth = true, candidateError = e.message) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _uiState.update { it.copy(isLoadingCandidates = false, candidateError = e.localizedMessage) }
                }
            }
        }
    }

    // --- 4-Digit Organizer PIN Control ---

    fun requireOrganizer(action: () -> Unit) {
        if (_uiState.value.isOrganizerUnlocked) {
            action()
        } else {
            pendingOrganizerAction = action
            _uiState.update {
                it.copy(
                    pinDialog = PinDialogState(
                        mode = PinDialogMode.UNLOCK,
                        title = "Organizer PIN",
                        subtitle = "Enter the 4-digit family PIN to organize folders, albums, or items.",
                    )
                )
            }
        }
    }

    fun requestUnlockOrLock() {
        if (_uiState.value.isOrganizerUnlocked) {
            _uiState.update { it.copy(isOrganizerUnlocked = false) }
            emitMessage("Organizer mode locked.")
        } else {
            requireOrganizer { emitMessage("Organizer mode unlocked.") }
        }
    }

    fun startChangePinFlow() {
        _uiState.update {
            it.copy(
                pinDialog = PinDialogState(
                    mode = PinDialogMode.CHANGE_CURRENT,
                    title = "Change Organizer PIN",
                    subtitle = "Enter your current 4-digit PIN first.",
                )
            )
        }
    }

    fun dismissPinDialog() {
        pendingOrganizerAction = null
        pendingNewPin = ""
        _uiState.update { it.copy(pinDialog = null) }
    }

    fun submitPinEntry(pin: String) {
        val state = _uiState.value
        val dialog = state.pinDialog ?: return
        val ws = state.activeWorkspace ?: return

        when (dialog.mode) {
            PinDialogMode.UNLOCK -> {
                if (PinCrypto.verifyPin(pin, ws.pinSalt, ws.pinHash)) {
                    val action = pendingOrganizerAction
                    pendingOrganizerAction = null
                    _uiState.update { it.copy(isOrganizerUnlocked = true, pinDialog = null) }
                    action?.invoke()
                } else {
                    _uiState.update {
                        it.copy(pinDialog = dialog.copy(error = "Incorrect PIN. Try again."))
                    }
                }
            }
            PinDialogMode.CHANGE_CURRENT -> {
                if (PinCrypto.verifyPin(pin, ws.pinSalt, ws.pinHash)) {
                    _uiState.update {
                        it.copy(
                            pinDialog = PinDialogState(
                                mode = PinDialogMode.CHANGE_NEW,
                                title = "New Organizer PIN",
                                subtitle = "Choose a new 4-digit PIN.",
                            )
                        )
                    }
                } else {
                    _uiState.update { it.copy(pinDialog = dialog.copy(error = "Current PIN is incorrect.")) }
                }
            }
            PinDialogMode.CHANGE_NEW -> {
                pendingNewPin = pin
                _uiState.update {
                    it.copy(
                        pinDialog = PinDialogState(
                            mode = PinDialogMode.CHANGE_CONFIRM,
                            title = "Confirm New PIN",
                            subtitle = "Re-enter the new 4-digit PIN to save it.",
                        )
                    )
                }
            }
            PinDialogMode.CHANGE_CONFIRM -> {
                if (pin != pendingNewPin) {
                    _uiState.update { it.copy(pinDialog = dialog.copy(error = "PINs did not match. Try again.")) }
                    return
                }
                val wsId = ws.docId
                viewModelScope.launch {
                    val res = workspaceRepo.updateOrganizerPin(wsId, pin)
                    pendingNewPin = ""
                    res.onSuccess {
                        _uiState.update { it.copy(pinDialog = null, isOrganizerUnlocked = true) }
                        emitMessage("Organizer PIN updated across your family library.")
                    }.onFailure { err ->
                        _uiState.update { it.copy(pinDialog = dialog.copy(error = err.localizedMessage)) }
                    }
                }
            }
        }
    }

    // --- Navigation & Filters ---

    fun selectTab(tab: NavTab) {
        _uiState.update {
            it.copy(
                activeTab = tab,
                libraryScope = if (tab == NavTab.PHOTOS) LibraryScope.TIMELINE else it.libraryScope,
                selectedAlbum = if (tab == NavTab.PHOTOS || tab == NavTab.ALBUMS) null else it.selectedAlbum,
                isSelectionMode = false,
                selectedIds = emptySet(),
            )
        }
    }

    fun openLibraryScope(scope: LibraryScope) {
        _uiState.update {
            it.copy(
                libraryScope = scope,
                selectedAlbum = null,
                activeTab = NavTab.LIBRARY,
                isSelectionMode = false,
                selectedIds = emptySet(),
            )
        }
    }

    fun closeLibraryScope() {
        _uiState.update {
            it.copy(libraryScope = LibraryScope.TIMELINE, isSelectionMode = false, selectedIds = emptySet())
        }
    }

    fun openDriveAlbum(albumId: String, albumName: String) {
        _uiState.update {
            it.copy(
                selectedAlbum = AlbumSelection.DriveAlbum(albumId, albumName),
                libraryScope = LibraryScope.TIMELINE,
                activeTab = NavTab.ALBUMS,
                isSelectionMode = false,
                selectedIds = emptySet(),
            )
        }
    }

    fun openCustomAlbum(albumId: String) {
        _uiState.update {
            it.copy(
                selectedAlbum = AlbumSelection.Custom(albumId),
                libraryScope = LibraryScope.TIMELINE,
                activeTab = NavTab.ALBUMS,
                isSelectionMode = false,
                selectedIds = emptySet(),
            )
        }
    }

    fun closeAlbumDetail() {
        _uiState.update {
            it.copy(selectedAlbum = null, isSelectionMode = false, selectedIds = emptySet())
        }
    }

    fun filterByMember(memberName: String) {
        _uiState.update {
            it.copy(
                activeTab = NavTab.SEARCH,
                libraryScope = LibraryScope.TIMELINE,
                selectedAlbum = null,
                filters = it.filters.copy(member = memberName),
            )
        }
    }

    fun filterByYear(year: String) {
        _uiState.update {
            it.copy(
                activeTab = NavTab.SEARCH,
                libraryScope = LibraryScope.TIMELINE,
                selectedAlbum = null,
                filters = it.filters.copy(year = year),
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(filters = it.filters.copy(query = query)) }
    }

    fun updateMediaFilter(filter: MediaFilter) {
        _uiState.update { it.copy(filters = it.filters.copy(mediaType = filter)) }
    }

    fun updateMemberFilter(member: String) {
        _uiState.update { it.copy(filters = it.filters.copy(member = member)) }
    }

    fun updateYearFilter(year: String) {
        _uiState.update { it.copy(filters = it.filters.copy(year = year)) }
    }

    fun updateSortOrder(order: SortOrder) {
        _uiState.update { it.copy(filters = it.filters.copy(sortBy = order)) }
        viewModelScope.launch { preferencesStore.setSortOrder(order) }
    }

    fun resetFilters() {
        _uiState.update {
            it.copy(filters = GalleryFilters(sortBy = it.filters.sortBy))
        }
    }

    // --- Selection ---

    fun toggleSelection(itemId: String) {
        _uiState.update { state ->
            val next = if (itemId in state.selectedIds) state.selectedIds - itemId else state.selectedIds + itemId
            state.copy(selectedIds = next, isSelectionMode = next.isNotEmpty())
        }
    }

    fun enterSelectionMode(initialItemId: String? = null) {
        _uiState.update { state ->
            val next = if (initialItemId != null) state.selectedIds + initialItemId else state.selectedIds
            state.copy(isSelectionMode = true, selectedIds = next)
        }
    }

    fun selectAllVisible() {
        _uiState.update { state ->
            val allIds = state.visibleItems.map { it.id }.toSet()
            state.copy(selectedIds = allIds, isSelectionMode = allIds.isNotEmpty())
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedIds = emptySet(), isSelectionMode = false) }
    }

    // --- Viewer & Slideshow ---

    fun openViewer(itemId: String, startSlideshow: Boolean = false) {
        _uiState.update {
            it.copy(
                activeViewerItemId = itemId,
                startSlideshowOnOpen = startSlideshow,
                isSlideshowActive = startSlideshow,
                showInfoPanel = false,
            )
        }
        viewModelScope.launch { preferencesStore.recordViewedItem(itemId) }
    }

    fun selectViewerItem(itemId: String) {
        _uiState.update {
            it.copy(
                activeViewerItemId = itemId,
                startSlideshowOnOpen = it.isSlideshowActive,
            )
        }
        viewModelScope.launch { preferencesStore.recordViewedItem(itemId) }
    }

    fun setSlideshowActive(active: Boolean) {
        _uiState.update {
            it.copy(isSlideshowActive = active, startSlideshowOnOpen = active)
        }
    }

    fun advanceSlideshow(step: Int) {
        val state = _uiState.value
        val activeId = state.activeViewerItemId ?: return
        val playable = state.visibleItems.filter { it.kind == MediaKind.PHOTO || it.kind == MediaKind.VIDEO }
            .ifEmpty { state.visibleItems }
        if (playable.size <= 1) return
        val currentIdx = playable.indexOfFirst { it.id == activeId }.coerceAtLeast(0)
        val cfg = state.slideshowConfig
        val nextIdx = if (step > 0 && cfg.shuffle && state.isSlideshowActive) {
            var candidate = kotlin.random.Random.nextInt(playable.size)
            if (candidate == currentIdx) candidate = (currentIdx + 1) % playable.size
            candidate
        } else {
            val raw = currentIdx + step
            when {
                raw in playable.indices -> raw
                cfg.repeat -> if (raw >= playable.size) 0 else playable.lastIndex
                else -> {
                    _uiState.update { it.copy(isSlideshowActive = false, startSlideshowOnOpen = false) }
                    return
                }
            }
        }
        selectViewerItem(playable[nextIdx].id)
    }

    fun closeViewer() {
        audioController.resumeAfterVideo()
        _uiState.update {
            it.copy(
                activeViewerItemId = null,
                startSlideshowOnOpen = false,
                isSlideshowActive = false,
                showInfoPanel = false,
            )
        }
    }

    fun toggleInfoPanel() {
        _uiState.update { it.copy(showInfoPanel = !it.showInfoPanel) }
    }

    fun setInfoPanelVisible(visible: Boolean) {
        _uiState.update { it.copy(showInfoPanel = visible) }
    }

    fun updateSlideshowConfig(config: SlideshowConfig) {
        _uiState.update { it.copy(slideshowConfig = config) }
        viewModelScope.launch { preferencesStore.setSlideshowConfig(config) }
    }

    fun openSlideshowStudio() {
        _uiState.update { it.copy(showSlideshowStudio = true) }
    }

    fun closeSlideshowStudio() {
        _uiState.update { it.copy(showSlideshowStudio = false) }
    }

    fun startSlideshowFromStudio(config: SlideshowConfig) {
        updateSlideshowConfig(config)
        _uiState.update { it.copy(showSlideshowStudio = false) }
        if (config.musicEnabled) {
            val options = _uiState.value.musicFolderOptions
            val chosen = options.firstOrNull { it.folderId == config.musicFolderId }
                ?: options.firstOrNull { it.tracks.isNotEmpty() }
            if (chosen != null && chosen.tracks.isNotEmpty()) {
                audioController.loadQueue(
                    tracks = chosen.tracks,
                    folderId = chosen.folderId,
                    folderName = chosen.label,
                    shuffle = config.musicShuffle,
                    repeatMode = config.musicRepeatMode,
                    volume = config.musicVolume,
                    autoPlay = true,
                )
            } else {
                emitMessage("No songs found in selected folder — slideshow started silently.")
            }
        }
        val first = _uiState.value.visibleItems.firstOrNull { it.kind == MediaKind.PHOTO || it.kind == MediaKind.VIDEO }
            ?: _uiState.value.visibleItems.firstOrNull()
        if (first != null) {
            openViewer(first.id, startSlideshow = true)
        }
    }

    fun setShowMusicPlayerSheet(show: Boolean) {
        _uiState.update { it.copy(showMusicPlayerSheet = show) }
    }

    fun startMemoriesSlideshow(memories: List<MediaItem>) {
        val first = memories.firstOrNull { it.kind == MediaKind.PHOTO || it.kind == MediaKind.VIDEO }
            ?: memories.firstOrNull()
            ?: return
        openViewer(first.id, startSlideshow = true)
    }

    // --- Grid Density & Temporary Cache ---

    fun setGridColumnOverride(columns: Int) {
        val normalized = if (columns <= 0) 0 else columns.coerceIn(2, 10)
        _uiState.update { it.copy(gridColumnOverride = normalized) }
        viewModelScope.launch { preferencesStore.setGridColumnOverride(normalized) }
    }

    fun refreshTempCacheSize() {
        viewModelScope.launch {
            val bytes = runCatching { onReadCacheBytes() }.getOrDefault(0L)
            _uiState.update { it.copy(tempCacheSizeBytes = bytes) }
        }
    }

    fun clearTempCache() {
        viewModelScope.launch {
            clearTempCacheInternal()
            lastSyncedFolderKey = ""
            emitMessage("Temporary cache cleared. Pull to refresh or tap Sync anytime.")
        }
    }

    private suspend fun clearTempCacheInternal() {
        runCatching { onClearCaches() }
        _uiState.update { it.copy(tempCacheSizeBytes = 0L) }
    }

    // --- App Updates (GitHub Releases) ---

    fun setShowAppUpdateDialog(show: Boolean) {
        _uiState.update { it.copy(showAppUpdateDialog = show) }
    }

    fun updateAppUpdateSettings(settings: UpdateSettings) {
        _uiState.update { it.copy(updateSettings = settings) }
        viewModelScope.launch { preferencesStore.setUpdateSettings(settings) }
    }

    fun checkForAppUpdatesNow() {
        val settings = _uiState.value.updateSettings
        viewModelScope.launch {
            val rel = updateManager.checkForUpdates(settings.activeRepoSlug, quiet = false)
            val updated = settings.copy(
                lastCheckedAtMs = System.currentTimeMillis(),
                latestKnownTag = rel?.tagName,
            )
            preferencesStore.setUpdateSettings(updated)
        }
    }

    fun startAppUpdateDownload(release: ReleaseInfo) {
        viewModelScope.launch {
            updateManager.downloadAndPrepareInstall(release)
        }
    }

    fun cancelAppUpdateDownload(release: ReleaseInfo?) {
        updateManager.cancelDownload(release, _uiState.value.updateSettings.activeRepoSlug)
    }

    fun playMusicFromFolder(option: MusicFolderOption) {
        if (option.tracks.isEmpty()) {
            emitMessage("No audio files found inside \"${option.label}\".")
            return
        }
        val cfg = _uiState.value.slideshowConfig
        val updatedCfg = cfg.copy(musicFolderId = option.folderId, musicEnabled = true)
        updateSlideshowConfig(updatedCfg)
        withDriveToken {
            audioController.loadQueue(
                tracks = option.tracks,
                folderId = option.folderId,
                folderName = option.label,
                shuffle = audioState.value.shuffle,
                repeatMode = audioState.value.repeatMode,
                volume = audioState.value.volume,
                autoPlay = true,
            )
        }
    }

    // --- Theme & Dialogs ---

    fun setThemeMode(mode: ThemeMode) {
        _uiState.update { it.copy(themeMode = mode, showThemeDialog = false) }
        viewModelScope.launch { preferencesStore.setThemeMode(mode) }
    }

    fun updateSetizenConfig(config: SetizenConfig) {
        _uiState.update { it.copy(setizenConfig = config) }
        viewModelScope.launch { preferencesStore.setSetizenConfig(config) }
    }

    fun setShowThemeDialog(show: Boolean) {
        _uiState.update { it.copy(showThemeDialog = show) }
    }

    fun setShowSetizenStudio(show: Boolean) {
        _uiState.update { it.copy(showSetizenStudio = show) }
    }

    fun setShowSwitchArchiveDialog(show: Boolean) {
        _uiState.update { it.copy(showSwitchArchiveDialog = show) }
    }

    fun setShowJoinArchiveDialog(show: Boolean) {
        _uiState.update { it.copy(showJoinArchiveDialog = show, workspaceError = if (!show) null else it.workspaceError) }
    }

    fun setShowCreateArchiveDialog(show: Boolean) {
        _uiState.update { it.copy(showCreateArchiveDialog = show, workspaceError = if (!show) null else it.workspaceError) }
    }

    fun setShowDeleteArchiveConfirm(show: Boolean) {
        _uiState.update { it.copy(showDeleteArchiveConfirm = show) }
    }

    fun setShowLeaveArchiveConfirm(show: Boolean) {
        _uiState.update { it.copy(showLeaveArchiveConfirm = show) }
    }

    fun setShowFolderManager(show: Boolean, initialRole: FolderRole = FolderRole.MEDIA) {
        _uiState.update { it.copy(showFolderManager = show, folderManagerInitialRole = initialRole) }
        if (show) loadFolderCandidates(_uiState.value.candidatesSharedTab)
    }

    fun setShowSetupGuide(show: Boolean) {
        _uiState.update { it.copy(showSetupGuide = show) }
    }

    fun setShowInviteDialog(show: Boolean) {
        _uiState.update { it.copy(showInviteDialog = show) }
    }

    fun setShowCreateAlbumDialog(show: Boolean) {
        if (show) {
            requireOrganizer { _uiState.update { it.copy(showCreateAlbumDialog = true) } }
        } else {
            _uiState.update { it.copy(showCreateAlbumDialog = false) }
        }
    }

    fun setShowAddToAlbumSheet(show: Boolean) {
        if (show) {
            requireOrganizer { _uiState.update { it.copy(showAddToAlbumSheet = true) } }
        } else {
            _uiState.update { it.copy(showAddToAlbumSheet = false) }
        }
    }

    fun requestRenameAlbum(album: CustomAlbum?) {
        if (album != null) {
            requireOrganizer { _uiState.update { it.copy(showRenameAlbumDialog = album) } }
        } else {
            _uiState.update { it.copy(showRenameAlbumDialog = null) }
        }
    }

    fun requestDeleteAlbum(album: CustomAlbum?) {
        if (album != null) {
            requireOrganizer { _uiState.update { it.copy(showDeleteAlbumDialog = album) } }
        } else {
            _uiState.update { it.copy(showDeleteAlbumDialog = null) }
        }
    }

    fun requestPickAlbumCover(album: CustomAlbum?) {
        if (album != null) {
            requireOrganizer { _uiState.update { it.copy(showPickCoverAlbum = album) } }
        } else {
            _uiState.update { it.copy(showPickCoverAlbum = null) }
        }
    }

    // --- Organizer-Gated Folder Mutations ---

    fun connectFolderFromInput(rawInput: String, role: FolderRole = FolderRole.MEDIA) {
        val ref = GalleryLogic.parseDriveFolderRef(rawInput)
        if (ref == null) {
            emitMessage("Paste a valid Google Drive folder link or ID.")
            return
        }
        requireOrganizer {
            val wsId = _uiState.value.activeWorkspace?.docId ?: return@requireOrganizer
            withDriveToken { token ->
                viewModelScope.launch {
                    try {
                        val meta = driveClient.fetchFolderMetadata(token, ref.id, ref.resourceKey)
                        if (!meta.isFolder) {
                            emitMessage("That link points to a single file rather than a folder.")
                            return@launch
                        }
                        val folder = ConnectedFolder(
                            id = meta.id,
                            label = meta.name.ifBlank { "Shared Folder" },
                            resourceKey = meta.resourceKey ?: ref.resourceKey,
                            addedBy = currentUserId,
                            folderRole = role,
                        )
                        workspaceRepo.saveConnectedFolder(wsId, folder)
                            .onSuccess {
                                emitMessage(
                                    if (role == FolderRole.MUSIC) "Added music folder \"${folder.label}\"."
                                    else "Connected \"${folder.label}\"."
                                )
                            }
                            .onFailure { emitMessage(it.localizedMessage ?: "Could not save folder.") }
                    } catch (e: DriveAuthError) {
                        GoogleDriveAuthManager.clearInMemoryToken()
                        emitMessage("Please reconnect Google Drive and try again.")
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        emitMessage(e.localizedMessage ?: "Could not read that folder from Google Drive.")
                    }
                }
            }
        }
    }

    fun connectFolderCandidate(candidate: SharedFolderCandidate, role: FolderRole = FolderRole.MEDIA) {
        requireOrganizer {
            val wsId = _uiState.value.activeWorkspace?.docId ?: return@requireOrganizer
            val folder = ConnectedFolder(
                id = candidate.id,
                label = candidate.name,
                resourceKey = candidate.resourceKey,
                addedBy = currentUserId,
                folderRole = role,
            )
            viewModelScope.launch {
                workspaceRepo.saveConnectedFolder(wsId, folder)
                    .onSuccess {
                        emitMessage(
                            if (role == FolderRole.MUSIC) "Added music folder \"${folder.label}\"."
                            else "Connected \"${folder.label}\"."
                        )
                    }
                    .onFailure { emitMessage(it.localizedMessage ?: "Could not connect folder.") }
            }
        }
    }

    fun disconnectFolder(folderId: String) {
        requireOrganizer {
            val wsId = _uiState.value.activeWorkspace?.docId ?: return@requireOrganizer
            viewModelScope.launch {
                workspaceRepo.removeConnectedFolder(wsId, folderId)
                    .onSuccess { emitMessage("Folder disconnected from Signage (Drive files untouched).") }
                    .onFailure { emitMessage(it.localizedMessage ?: "Could not remove folder.") }
            }
        }
    }

    // --- Organizer-Gated Album Mutations ---

    fun createCustomAlbum(name: String, initialItemIds: List<String> = emptyList()) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        requireOrganizer {
            val wsId = _uiState.value.activeWorkspace?.docId ?: return@requireOrganizer
            val album = CustomAlbum(
                id = "alb_" + UUID.randomUUID().toString().replace("-", "").take(16),
                name = clean,
                coverItemId = initialItemIds.firstOrNull(),
                itemIds = initialItemIds.distinct(),
                createdBy = currentUserId,
                updatedAtMs = System.currentTimeMillis(),
            )
            viewModelScope.launch {
                workspaceRepo.upsertAlbum(wsId, album)
                    .onSuccess {
                        _uiState.update { it.copy(showCreateAlbumDialog = false, selectedIds = emptySet(), isSelectionMode = false) }
                        emitMessage("Created album \"$clean\".")
                    }
                    .onFailure { emitMessage(it.localizedMessage ?: "Could not create album.") }
            }
        }
    }

    fun renameCustomAlbum(album: CustomAlbum, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        requireOrganizer {
            val wsId = _uiState.value.activeWorkspace?.docId ?: return@requireOrganizer
            viewModelScope.launch {
                workspaceRepo.upsertAlbum(wsId, album.copy(name = clean))
                    .onSuccess {
                        _uiState.update { it.copy(showRenameAlbumDialog = null) }
                        emitMessage("Renamed album to \"$clean\".")
                    }
                    .onFailure { emitMessage(it.localizedMessage ?: "Could not rename album.") }
            }
        }
    }

    fun deleteCustomAlbum(album: CustomAlbum) {
        requireOrganizer {
            val wsId = _uiState.value.activeWorkspace?.docId ?: return@requireOrganizer
            viewModelScope.launch {
                workspaceRepo.deleteAlbum(wsId, album.id)
                    .onSuccess {
                        _uiState.update {
                            val clearSel = (it.selectedAlbum as? AlbumSelection.Custom)?.albumId == album.id
                            it.copy(
                                showDeleteAlbumDialog = null,
                                selectedAlbum = if (clearSel) null else it.selectedAlbum,
                            )
                        }
                        emitMessage("Deleted album \"${album.name}\".")
                    }
                    .onFailure { emitMessage(it.localizedMessage ?: "Could not delete album.") }
            }
        }
    }

    fun addItemsToAlbum(album: CustomAlbum, itemIds: Collection<String>) {
        if (itemIds.isEmpty()) return
        requireOrganizer {
            val wsId = _uiState.value.activeWorkspace?.docId ?: return@requireOrganizer
            val merged = (album.itemIds + itemIds).distinct()
            val cover = album.coverItemId ?: merged.firstOrNull()
            viewModelScope.launch {
                workspaceRepo.upsertAlbum(wsId, album.copy(itemIds = merged, coverItemId = cover))
                    .onSuccess {
                        _uiState.update { it.copy(showAddToAlbumSheet = false, selectedIds = emptySet(), isSelectionMode = false) }
                        emitMessage("Added ${itemIds.size} item(s) to \"${album.name}\".")
                    }
                    .onFailure { emitMessage(it.localizedMessage ?: "Could not update album.") }
            }
        }
    }

    fun removeItemsFromAlbum(album: CustomAlbum, itemIds: Set<String>) {
        if (itemIds.isEmpty()) return
        requireOrganizer {
            val wsId = _uiState.value.activeWorkspace?.docId ?: return@requireOrganizer
            val remaining = album.itemIds.filterNot { it in itemIds }
            val cover = album.coverItemId?.takeIf { it in remaining } ?: remaining.firstOrNull()
            viewModelScope.launch {
                workspaceRepo.upsertAlbum(wsId, album.copy(itemIds = remaining, coverItemId = cover))
                    .onSuccess {
                        _uiState.update { it.copy(selectedIds = emptySet(), isSelectionMode = false) }
                        emitMessage("Removed ${itemIds.size} item(s) from \"${album.name}\".")
                    }
                    .onFailure { emitMessage(it.localizedMessage ?: "Could not remove items.") }
            }
        }
    }

    fun setAlbumCover(album: CustomAlbum, itemId: String) {
        requireOrganizer {
            val wsId = _uiState.value.activeWorkspace?.docId ?: return@requireOrganizer
            viewModelScope.launch {
                workspaceRepo.upsertAlbum(wsId, album.copy(coverItemId = itemId))
                    .onSuccess {
                        _uiState.update { it.copy(showPickCoverAlbum = null) }
                        emitMessage("Updated cover photo for \"${album.name}\".")
                    }
                    .onFailure { emitMessage(it.localizedMessage ?: "Could not update album cover.") }
            }
        }
    }

    // --- Organizer-Gated Flags (Favorite / Archive / Trash) ---

    fun toggleFavorite(itemIds: Collection<String>) {
        if (itemIds.isEmpty()) return
        requireOrganizer {
            val wsId = _uiState.value.activeWorkspace?.docId ?: return@requireOrganizer
            val flags = _uiState.value.mediaFlags
            val allFav = itemIds.all { flags[it]?.favorite == true }
            val updates = itemIds.associateWith { id ->
                val cur = flags[id] ?: MediaFlags()
                cur.copy(favorite = !allFav, updatedBy = currentUserId)
            }
            viewModelScope.launch {
                workspaceRepo.updateMediaFlagsBatch(wsId, updates)
                    .onSuccess {
                        emitMessage(if (!allFav) "Added to Favorites." else "Removed from Favorites.")
                        clearSelection()
                    }
                    .onFailure { emitMessage(it.localizedMessage ?: "Failed to update favorites.") }
            }
        }
    }

    // Family members can add lightweight emoji reactions or 1-line memory notes without needing Organizer PIN
    fun addReaction(itemId: String, emoji: String) {
        val wsId = _uiState.value.activeWorkspace?.docId ?: return
        val cur = _uiState.value.mediaFlags[itemId] ?: MediaFlags()
        val updatedReactions = cur.reactions.toMutableMap().apply {
            this[emoji] = (this[emoji] ?: 0) + 1
        }
        val next = cur.copy(reactions = updatedReactions, updatedBy = currentUserId)
        _uiState.update { it.copy(mediaFlags = it.mediaFlags + (itemId to next)) }
        viewModelScope.launch {
            workspaceRepo.updateMediaFlagsBatch(wsId, mapOf(itemId to next))
                .onFailure {
                    _uiState.update { s -> s.copy(mediaFlags = s.mediaFlags + (itemId to cur)) }
                    emitMessage("Could not save reaction: ${it.localizedMessage}")
                }
        }
    }

    fun saveMemoryNote(itemId: String, note: String) {
        val wsId = _uiState.value.activeWorkspace?.docId ?: return
        val cur = _uiState.value.mediaFlags[itemId] ?: MediaFlags()
        val clean = note.trim().take(240).takeIf { it.isNotEmpty() }
        val next = cur.copy(
            note = clean,
            noteAuthor = if (clean != null) userDisplayName else null,
            noteUpdatedAtMs = if (clean != null) System.currentTimeMillis() else null,
            updatedBy = currentUserId,
        )
        _uiState.update { it.copy(mediaFlags = it.mediaFlags + (itemId to next)) }
        viewModelScope.launch {
            workspaceRepo.updateMediaFlagsBatch(wsId, mapOf(itemId to next))
                .onSuccess {
                    emitMessage(if (clean != null) "Memory note saved." else "Memory note cleared.")
                }
                .onFailure {
                    _uiState.update { s -> s.copy(mediaFlags = s.mediaFlags + (itemId to cur)) }
                    emitMessage("Could not save note: ${it.localizedMessage}")
                }
        }
    }

    fun setArchived(itemIds: Collection<String>, archived: Boolean) {
        if (itemIds.isEmpty()) return
        requireOrganizer {
            val wsId = _uiState.value.activeWorkspace?.docId ?: return@requireOrganizer
            val flags = _uiState.value.mediaFlags
            val updates = itemIds.associateWith { id ->
                val cur = flags[id] ?: MediaFlags()
                cur.copy(archived = archived, trashed = false, updatedBy = currentUserId)
            }
            viewModelScope.launch {
                workspaceRepo.updateMediaFlagsBatch(wsId, updates)
                    .onSuccess {
                        emitMessage(if (archived) "Moved to Archive." else "Restored from Archive.")
                        clearSelection()
                    }
                    .onFailure { emitMessage(it.localizedMessage ?: "Failed to update archive.") }
            }
        }
    }

    fun setTrashed(itemIds: Collection<String>, trashed: Boolean) {
        if (itemIds.isEmpty()) return
        requireOrganizer {
            val wsId = _uiState.value.activeWorkspace?.docId ?: return@requireOrganizer
            val flags = _uiState.value.mediaFlags
            val now = if (trashed) System.currentTimeMillis() else null
            val updates = itemIds.associateWith { id ->
                val cur = flags[id] ?: MediaFlags()
                cur.copy(trashed = trashed, trashedAtMs = now, updatedBy = currentUserId)
            }
            viewModelScope.launch {
                workspaceRepo.updateMediaFlagsBatch(wsId, updates)
                    .onSuccess {
                        emitMessage(
                            if (trashed) "Hidden in Signage Trash (Drive files untouched)."
                            else "Restored to family library."
                        )
                        clearSelection()
                        if (trashed && _uiState.value.activeViewerItemId in itemIds) {
                            closeViewer()
                        }
                    }
                    .onFailure { emitMessage(it.localizedMessage ?: "Failed to update Trash.") }
            }
        }
    }

    fun clearTrash() {
        val trashedIds = _uiState.value.mediaFlags.filterValues { it.trashed }.keys
        if (trashedIds.isEmpty()) return
        setTrashed(trashedIds, trashed = false)
    }

    // --- Downloads (MediaStore, zero storage permission) ---

    fun downloadItems(context: Context, items: List<MediaItem>) {
        if (items.isEmpty()) return
        withDriveToken { token ->
            viewModelScope.launch {
                _uiState.update { it.copy(isDownloading = true) }
                var saved = 0
                var failed = 0
                for (item in items) {
                    val res = driveClient.downloadToMediaStore(context, token, item)
                    if (res.isSuccess) saved++ else failed++
                }
                _uiState.update { it.copy(isDownloading = false) }
                when {
                    failed == 0 && saved == 1 -> emitMessage("Saved to device gallery.")
                    failed == 0 -> emitMessage("Saved $saved items to device gallery.")
                    saved == 0 -> emitMessage("Download failed. Check Drive connection.")
                    else -> emitMessage("Saved $saved item(s); $failed failed.")
                }
                clearSelection()
            }
        }
    }
}

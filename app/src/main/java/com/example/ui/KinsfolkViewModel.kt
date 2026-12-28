package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.auth.GoogleDriveAuthManager
import com.example.data.drive.DriveAuthError
import com.example.data.drive.DriveClient
import com.example.data.firebase.WorkspaceRepository
import com.example.data.logic.GalleryLogic
import com.example.data.logic.PinCrypto
import com.example.data.model.AlbumSummary
import com.example.data.model.ConnectedFolder
import com.example.data.model.CustomAlbum
import com.example.data.model.DateSection
import com.example.data.model.DuplicateGroup
import com.example.data.model.FamilyWorkspaceDoc
import com.example.data.model.FolderDiagnostic
import com.example.data.model.GalleryFilters
import com.example.data.model.IndexProgress
import com.example.data.model.LibraryScope
import com.example.data.model.MediaFilter
import com.example.data.model.MediaFlags
import com.example.data.model.MediaItem
import com.example.data.model.MemberSummary
import com.example.data.model.SharedFolderCandidate
import com.example.data.model.SlideshowConfig
import com.example.data.model.SortOrder
import com.example.data.model.UserProfileDoc
import com.example.data.prefs.PreferencesStore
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
    val showInfoPanel: Boolean = false,

    val showFolderManager: Boolean = false,
    val showSetupGuide: Boolean = false,
    val showThemeDialog: Boolean = false,
    val showCreateAlbumDialog: Boolean = false,
    val showAddToAlbumSheet: Boolean = false,
    val showRenameAlbumDialog: CustomAlbum? = null,
    val showDeleteAlbumDialog: CustomAlbum? = null,
    val showPickCoverAlbum: CustomAlbum? = null,
    val showInviteDialog: Boolean = false,

    val folderCandidates: List<SharedFolderCandidate> = emptyList(),
    val isLoadingCandidates: Boolean = false,
    val candidateError: String? = null,
    val candidatesSharedTab: Boolean = true,

    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val slideshowConfig: SlideshowConfig = SlideshowConfig(),
    val recentlyViewedIds: List<String> = emptyList(),

    val isOrganizerUnlocked: Boolean = false,
    val pinDialog: PinDialogState? = null,

    val isDownloading: Boolean = false,
) {
    val itemById: Map<String, MediaItem>
        get() = mediaItems.associateBy { it.id }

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
    private val workspaceRepo: WorkspaceRepository,
    private val driveClient: DriveClient,
    private val preferencesStore: PreferencesStore,
    val currentUserId: String,
    val userEmail: String,
    val userDisplayName: String,
) : ViewModel() {

    private val _uiState = MutableStateFlow(KinsfolkUiState())
    val uiState: StateFlow<KinsfolkUiState> = _uiState.asStateFlow()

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
    }

    private fun observePreferences() {
        viewModelScope.launch {
            preferencesStore.themeMode.collect { mode ->
                _uiState.update { it.copy(themeMode = mode) }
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
        _uiState.update {
            it.copy(
                connectedFolders = emptyList(),
                customAlbums = emptyList(),
                mediaFlags = emptyMap(),
                mediaItems = emptyList(),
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
                    val key = deduped.joinToString("|") { "${it.id}:${it.resourceKey.orEmpty()}" }
                    if (deduped.isNotEmpty() && key != lastSyncedFolderKey) {
                        if (GoogleDriveAuthManager.getTokenOrNull() != null) {
                            syncDriveNow()
                        } else {
                            _uiState.update { it.copy(needsDriveAuth = true) }
                        }
                    } else if (deduped.isEmpty()) {
                        lastSyncedFolderKey = ""
                        _uiState.update {
                            it.copy(mediaItems = emptyList(), folderDiagnostics = emptyList(), syncWarnings = emptyList())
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
                    it.copy(workspaceBusy = false, isOrganizerUnlocked = true)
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
                _uiState.update { it.copy(workspaceBusy = false) }
                resolveActiveWorkspace()
                emitMessage("Joined family library.")
            }.onFailure { err ->
                _uiState.update { it.copy(workspaceBusy = false, workspaceError = err.localizedMessage) }
                resolveActiveWorkspace()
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

    fun onDriveAuthFailed(message: String) {
        pendingDriveActionAfterAuth = null
        _uiState.update { it.copy(syncError = message, isIndexing = false, needsDriveAuth = true) }
        emitMessage(message)
    }

    fun connectDrivePressed() {
        pendingDriveActionAfterAuth = { syncDriveNow() }
        _requestDriveAuth.tryEmit(true)
    }

    private fun withDriveToken(action: (String) -> Unit) {
        val token = GoogleDriveAuthManager.getTokenOrNull()
        if (!token.isNullOrBlank()) {
            action(token)
        } else {
            pendingDriveActionAfterAuth = {
                GoogleDriveAuthManager.getTokenOrNull()?.let(action)
            }
            _requestDriveAuth.tryEmit(true)
        }
    }

    fun syncDriveNow() {
        val folders = _uiState.value.connectedFolders
        if (folders.isEmpty()) {
            _uiState.update { it.copy(isIndexing = false, hasSyncedOnce = true, mediaItems = emptyList()) }
            return
        }
        val token = GoogleDriveAuthManager.getTokenOrNull()
        if (token.isNullOrBlank()) {
            _uiState.update { it.copy(needsDriveAuth = true) }
            _requestDriveAuth.tryEmit(true)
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
                lastSyncedFolderKey = folders.joinToString("|") { "${it.id}:${it.resourceKey.orEmpty()}" }
                _uiState.update {
                    it.copy(
                        mediaItems = result.items,
                        folderDiagnostics = result.folderDiagnostics,
                        syncWarnings = result.warnings,
                        isIndexing = false,
                        hasSyncedOnce = true,
                        indexProgress = null,
                        needsDriveAuth = false,
                    )
                }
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
                showInfoPanel = false,
            )
        }
        viewModelScope.launch { preferencesStore.recordViewedItem(itemId) }
    }

    fun selectViewerItem(itemId: String) {
        _uiState.update { it.copy(activeViewerItemId = itemId, startSlideshowOnOpen = false) }
        viewModelScope.launch { preferencesStore.recordViewedItem(itemId) }
    }

    fun closeViewer() {
        _uiState.update {
            it.copy(activeViewerItemId = null, startSlideshowOnOpen = false, showInfoPanel = false)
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

    // --- Theme & Dialogs ---

    fun setThemeMode(mode: ThemeMode) {
        _uiState.update { it.copy(themeMode = mode, showThemeDialog = false) }
        viewModelScope.launch { preferencesStore.setThemeMode(mode) }
    }

    fun setShowThemeDialog(show: Boolean) {
        _uiState.update { it.copy(showThemeDialog = show) }
    }

    fun setShowFolderManager(show: Boolean) {
        _uiState.update { it.copy(showFolderManager = show) }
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

    fun connectFolderFromInput(rawInput: String) {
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
                        )
                        workspaceRepo.saveConnectedFolder(wsId, folder)
                            .onSuccess { emitMessage("Connected \"${folder.label}\".") }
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

    fun connectFolderCandidate(candidate: SharedFolderCandidate) {
        requireOrganizer {
            val wsId = _uiState.value.activeWorkspace?.docId ?: return@requireOrganizer
            val folder = ConnectedFolder(
                id = candidate.id,
                label = candidate.name,
                resourceKey = candidate.resourceKey,
                addedBy = currentUserId,
            )
            viewModelScope.launch {
                workspaceRepo.saveConnectedFolder(wsId, folder)
                    .onSuccess { emitMessage("Connected \"${folder.label}\".") }
                    .onFailure { emitMessage(it.localizedMessage ?: "Could not connect folder.") }
            }
        }
    }

    fun disconnectFolder(folderId: String) {
        requireOrganizer {
            val wsId = _uiState.value.activeWorkspace?.docId ?: return@requireOrganizer
            viewModelScope.launch {
                workspaceRepo.removeConnectedFolder(wsId, folderId)
                    .onSuccess { emitMessage("Folder disconnected from Kinsfolk (Drive files untouched).") }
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
                            if (trashed) "Hidden in Kinsfolk Trash (Drive files untouched)."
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

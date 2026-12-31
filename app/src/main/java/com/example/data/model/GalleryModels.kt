package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class MediaKind {
    PHOTO,
    VIDEO,
    DOCUMENT,
    AUDIO,
    OTHER,
}

enum class MediaFilter(val label: String) {
    ALL("All"),
    MEDIA("Media"),
    PHOTO("Photos"),
    VIDEO("Videos"),
    DOCUMENT("Docs"),
    AUDIO("Audio"),
    OTHER("Other"),
}

enum class SortOrder(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest"),
    NAME("A–Z");

    companion object {
        fun fromStored(raw: String?): SortOrder =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NEWEST
    }
}

enum class LibraryScope {
    TIMELINE,
    FAVORITES,
    RECENTLY_ADDED,
    RECENTLY_VIEWED,
    ARCHIVE,
    TRASH,
    DUPLICATES,
}

enum class FolderRole(val label: String) {
    MEDIA("Photos & Videos"),
    MUSIC("Music Only");

    companion object {
        fun fromStored(raw: String?): FolderRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MEDIA
    }
}

enum class AudioRepeatMode(val label: String) {
    OFF("Off"),
    ALL("All"),
    ONE("One");

    fun next(): AudioRepeatMode = when (this) {
        OFF -> ALL
        ALL -> ONE
        ONE -> OFF
    }

    companion object {
        fun fromStored(raw: String?): AudioRepeatMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ALL
    }
}

data class ConnectedFolder(
    val id: String,
    val label: String,
    val addedAtMs: Long = System.currentTimeMillis(),
    val resourceKey: String? = null,
    val addedBy: String = "",
    val folderRole: FolderRole = FolderRole.MEDIA,
)

data class MediaLocation(
    val latitude: Double,
    val longitude: Double,
    val altitude: Double? = null,
)

data class MediaItem(
    val id: String,
    val name: String,
    val mimeType: String,
    val kind: MediaKind,
    val fileTypeLabel: String,
    val createdAtMs: Long,
    val capturedAtMs: Long,
    val memberName: String,
    val ownerEmail: String? = null,
    val albumId: String,
    val albumName: String,
    val rootFolderId: String,
    val rootFolderLabel: String,
    val thumbnailLink: String? = null,
    val webViewLink: String? = null,
    val webContentLink: String? = null,
    val sizeBytes: Long? = null,
    val width: Int? = null,
    val height: Int? = null,
    val durationMillis: Long? = null,
    val cameraLabel: String? = null,
    val exifSummary: String? = null,
    val location: MediaLocation? = null,
    val md5Checksum: String? = null,
    val resourceKey: String? = null,
)

data class CustomAlbum(
    val id: String,
    val name: String,
    val coverItemId: String? = null,
    val itemIds: List<String> = emptyList(),
    val createdBy: String = "",
    val updatedAtMs: Long = System.currentTimeMillis(),
)

data class MediaFlags(
    val favorite: Boolean = false,
    val archived: Boolean = false,
    val trashed: Boolean = false,
    val trashedAtMs: Long? = null,
    val updatedBy: String = "",
    val reactions: Map<String, Int> = emptyMap(),
    val note: String? = null,
    val noteAuthor: String? = null,
    val noteUpdatedAtMs: Long? = null,
) {
    val hasAnyContent: Boolean
        get() = favorite || archived || trashed || reactions.values.any { it > 0 } || !note.isNullOrBlank()
}

data class AlbumSummary(
    val id: String,
    val name: String,
    val count: Int,
    val photoCount: Int,
    val videoCount: Int,
    val otherCount: Int,
    val latestDateMs: Long,
    val earliestDateMs: Long,
    val contributors: List<String>,
    val coverItem: MediaItem?,
    val rootFolderLabel: String,
    val isCustom: Boolean = false,
)

data class MemberSummary(
    val name: String,
    val count: Int,
    val photoCount: Int,
    val videoCount: Int,
    val otherCount: Int,
    val latestDateMs: Long,
    val albums: List<String>,
    val coverItem: MediaItem?,
)

data class DuplicateGroup(
    val key: String,
    val reason: String,
    val items: List<MediaItem>,
    val reclaimableBytes: Long,
)

data class DateSection(
    val key: String,
    val title: String,
    val items: List<MediaItem>,
)

data class SharedFolderCandidate(
    val id: String,
    val name: String,
    val ownerName: String,
    val modifiedTimeMs: Long? = null,
    val shared: Boolean = true,
    val resourceKey: String? = null,
)

data class FolderDiagnostic(
    val id: String,
    val name: String,
    val fileCount: Int = 0,
    val subfolderCount: Int = 0,
    val incompleteSearch: Boolean = false,
    val canListChildren: Boolean? = null,
    val trashed: Boolean = false,
    val error: String? = null,
)

data class IndexProgress(
    val foldersScanned: Int,
    val itemsFound: Int,
    val currentFolderName: String,
)

data class GalleryFilters(
    val member: String = "all",
    val albumId: String = "all",
    val mediaType: MediaFilter = MediaFilter.ALL,
    val year: String = "all",
    val query: String = "",
    val sortBy: SortOrder = SortOrder.NEWEST,
)

data class SlideshowConfig(
    val intervalSeconds: Int = 5,
    val fadeDurationMs: Int = 600,
    val fadeColorHex: Long = 0xFF000000L,
    val shuffle: Boolean = false,
    val repeat: Boolean = true,
    val kenBurnsEnabled: Boolean = true,
    val showCaptions: Boolean = true,
    val musicEnabled: Boolean = false,
    val musicFolderId: String? = null,
    val musicShuffle: Boolean = false,
    val musicRepeatMode: AudioRepeatMode = AudioRepeatMode.ALL,
    val musicVolume: Float = 0.85f,
)

data class SetizenConfig(
    val wallpaperPresetId: String = "neon_city",
    val customWallpaperPath: String? = null,
    val dimOpacity: Float = 0.56f,
    val blurRadiusDp: Float = 18f,
    val ambientMotionEnabled: Boolean = true,
)

data class MusicFolderOption(
    val folderId: String,
    val label: String,
    val folderRole: FolderRole,
    val tracks: List<MediaItem>,
)

data class AudioQueueState(
    val tracks: List<MediaItem> = emptyList(),
    val currentIndex: Int = 0,
    val activeFolderId: String? = null,
    val activeFolderName: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeatMode: AudioRepeatMode = AudioRepeatMode.ALL,
    val volume: Float = 0.85f,
    val isMuted: Boolean = false,
    val errorMessage: String? = null,
) {
    val currentTrack: MediaItem?
        get() = tracks.getOrNull(currentIndex)
}

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val displayName: String? = null,
    val activeWorkspaceId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FamilyWorkspaceDoc(
    @DocumentId val docId: String = "",
    val name: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val inviteCode: String = "",
    val pinHash: String = "",
    val pinSalt: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

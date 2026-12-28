package com.example.data.logic

import com.example.data.model.AlbumSummary
import com.example.data.model.ConnectedFolder
import com.example.data.model.CustomAlbum
import com.example.data.model.DateSection
import com.example.data.model.DuplicateGroup
import com.example.data.model.GalleryFilters
import com.example.data.model.LibraryScope
import com.example.data.model.MediaFilter
import com.example.data.model.MediaFlags
import com.example.data.model.MediaItem
import com.example.data.model.MediaKind
import com.example.data.model.MemberSummary
import com.example.data.model.SortOrder
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

data class DriveFolderRef(
    val id: String,
    val resourceKey: String? = null,
)

object GalleryLogic {
    private val folderIdRegex = Regex("^[a-zA-Z0-9_-]{10,120}$")
    private val folderPathRegex = Regex("/folders/([a-zA-Z0-9_-]{10,120})")
    private val photoExtRegex = Regex("\\.(jpe?g|png|webp|gif|heic|heif|avif|bmp|tiff?|dng|raw)$", RegexOption.IGNORE_CASE)
    private val videoExtRegex = Regex("\\.(mp4|mov|m4v|webm|mkv|avi|3gp|wmv|flv)$", RegexOption.IGNORE_CASE)
    private val audioExtRegex = Regex("\\.(mp3|m4a|wav|flac|ogg|aac|opus|wma)$", RegexOption.IGNORE_CASE)
    private val docExtRegex = Regex("\\.(pdf|docx?|xlsx?|pptx?|txt|md|csv|rtf|epub|json|xml|odt|ods|odp)$", RegexOption.IGNORE_CASE)
    private val extRegex = Regex("\\.([a-zA-Z0-9]{1,5})$")
    private val exifTimeRegex = Regex("^(\\d{4}):(\\d{2}):(\\d{2})\\s+(\\d{2}):(\\d{2}):(\\d{2})")
    private val sSuffixRegex = Regex("=s\\d+(-[a-z]+)?$", RegexOption.IGNORE_CASE)
    private val whSuffixRegex = Regex("=w\\d+-h\\d+", RegexOption.IGNORE_CASE)

    fun parseDriveFolderRef(input: String): DriveFolderRef? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null

        if (folderIdRegex.matches(trimmed) && !trimmed.contains("http")) {
            return DriveFolderRef(id = trimmed)
        }

        return try {
            val uri = URI(trimmed)
            val host = uri.host?.lowercase(Locale.US) ?: return null
            if (!host.endsWith("google.com")) return null

            val params = parseQueryParams(uri.rawQuery)
            val resourceKey = params["resourcekey"] ?: params["resourceKey"]

            val folderMatch = folderPathRegex.find(uri.rawPath ?: "")
            if (folderMatch != null) {
                return DriveFolderRef(id = folderMatch.groupValues[1], resourceKey = resourceKey)
            }

            val queryId = params["id"]
            if (queryId != null && folderIdRegex.matches(queryId)) {
                return DriveFolderRef(id = queryId, resourceKey = resourceKey)
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun parseQueryParams(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        return rawQuery.split('&').mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx <= 0) null
            else {
                val key = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8.name())
                val value = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8.name())
                key to value
            }
        }.toMap()
    }

    fun isSafeHttpsUrl(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        return try {
            val uri = URI(raw)
            uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }

    fun dedupeConnectedFolders(folders: List<ConnectedFolder>): List<ConnectedFolder> {
        val seen = LinkedHashMap<String, ConnectedFolder>()
        for (folder in folders) {
            val id = folder.id.trim()
            if (id.isEmpty()) continue
            val existing = seen[id]
            if (existing == null) {
                seen[id] = folder.copy(id = id, label = folder.label.trim().ifEmpty { "Shared Folder" })
            } else if (existing.resourceKey.isNullOrBlank() && !folder.resourceKey.isNullOrBlank()) {
                seen[id] = existing.copy(resourceKey = folder.resourceKey)
            }
        }
        return seen.values.toList()
    }

    fun normalizeMediaKind(mimeType: String, fileName: String = ""): MediaKind? {
        val lower = mimeType.lowercase(Locale.US)
        if (lower == "application/vnd.google-apps.folder" ||
            lower == "application/vnd.google-apps.shortcut"
        ) {
            return null
        }

        if (lower.startsWith("image/")) return MediaKind.PHOTO
        if (lower.startsWith("video/")) return MediaKind.VIDEO
        if (lower.startsWith("audio/")) return MediaKind.AUDIO

        if (lower == "application/pdf" ||
            lower.startsWith("text/") ||
            lower.contains("document") ||
            lower.contains("spreadsheet") ||
            lower.contains("presentation") ||
            lower.contains("msword") ||
            lower.contains("ms-excel") ||
            lower.contains("ms-powerpoint") ||
            lower.contains("rtf") ||
            lower.contains("epub") ||
            lower == "application/json" ||
            lower == "application/vnd.google-apps.form" ||
            lower == "application/vnd.google-apps.drawing"
        ) {
            return MediaKind.DOCUMENT
        }

        if (fileName.isNotEmpty()) {
            if (photoExtRegex.containsMatchIn(fileName)) return MediaKind.PHOTO
            if (videoExtRegex.containsMatchIn(fileName)) return MediaKind.VIDEO
            if (audioExtRegex.containsMatchIn(fileName)) return MediaKind.AUDIO
            if (docExtRegex.containsMatchIn(fileName)) return MediaKind.DOCUMENT
        }

        return MediaKind.OTHER
    }

    fun getFileTypeLabel(mimeType: String, fileName: String, kind: MediaKind): String {
        val lower = mimeType.lowercase(Locale.US)
        return when {
            lower == "application/pdf" -> "PDF"
            lower == "application/vnd.google-apps.document" -> "Doc"
            lower == "application/vnd.google-apps.spreadsheet" -> "Sheet"
            lower == "application/vnd.google-apps.presentation" -> "Slides"
            lower == "application/vnd.google-apps.form" -> "Form"
            lower == "application/vnd.google-apps.drawing" -> "Drawing"
            lower.contains("zip") || lower.contains("compressed") || lower.contains("archive") -> "Archive"
            else -> {
                val ext = extRegex.find(fileName)?.groupValues?.getOrNull(1)
                if (ext != null) ext.uppercase(Locale.US)
                else when (kind) {
                    MediaKind.PHOTO -> "Photo"
                    MediaKind.VIDEO -> "Video"
                    MediaKind.AUDIO -> "Audio"
                    MediaKind.DOCUMENT -> "Doc"
                    MediaKind.OTHER -> "File"
                }
            }
        }
    }

    fun resizeDriveThumbnailUrl(thumbnailLink: String?, size: Int): String? {
        if (thumbnailLink.isNullOrBlank()) return null
        val safeSize = size.coerceIn(160, 2400)
        return when {
            sSuffixRegex.containsMatchIn(thumbnailLink) ->
                thumbnailLink.replace(sSuffixRegex, "=s$safeSize")
            whSuffixRegex.containsMatchIn(thumbnailLink) ->
                thumbnailLink.replace(whSuffixRegex, "=s$safeSize")
            else -> thumbnailLink
        }
    }

    fun resolveHierarchyContext(
        relativeFolderNames: List<String>,
        ownerName: String,
        rootLabel: String,
    ): Pair<String, String> {
        val cleanOwner = ownerName.trim().ifEmpty { "Family Member" }
        val cleanRoot = rootLabel.trim().ifEmpty { "Family Archive" }
        val cleaned = relativeFolderNames.map { it.trim() }.filter { it.isNotEmpty() }
        return when (cleaned.size) {
            0 -> cleanOwner to cleanRoot
            1 -> cleanOwner to cleaned[0]
            else -> cleaned[0] to cleaned.drop(1).joinToString(" / ")
        }
    }

    fun parseExifTimestampMs(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val match = exifTimeRegex.find(raw)
        if (match != null) {
            val (y, m, d, hh, mm, ss) = match.destructured
            return try {
                val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
                fmt.parse("$y-$m-${d}T$hh:$mm:$ss")?.time
            } catch (_: Exception) {
                null
            }
        }
        return parseIsoTimestampMs(raw)
    }

    fun parseIsoTimestampMs(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val formats = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSX",
            "yyyy-MM-dd'T'HH:mm:ssX",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
        )
        for (pattern in formats) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US)
                sdf.timeZone = TimeZone.getTimeZone("UTC")
                val parsed = sdf.parse(raw)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return null
    }

    fun formatMediaDate(ms: Long): String {
        if (ms <= 86_400_000L) return "Unknown date"
        val fmt = SimpleDateFormat("d MMM yyyy", Locale.getDefault())
        return fmt.format(Date(ms))
    }

    fun formatDateTimeFull(ms: Long): String {
        if (ms <= 86_400_000L) return "Unknown"
        val fmt = SimpleDateFormat("d MMM yyyy · HH:mm", Locale.getDefault())
        return fmt.format(Date(ms))
    }

    fun formatFileSize(bytes: Long?): String {
        if (bytes == null || bytes <= 0L) return "—"
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
            bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        }
    }

    fun formatVideoDuration(ms: Long?): String? {
        if (ms == null || ms <= 0L) return null
        val totalSec = ms / 1000L
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%d:%02d", mins, secs)
        }
    }

    fun formatResolutionLabel(width: Int?, height: Int?, kind: MediaKind): String? {
        if (width == null || height == null || width <= 0 || height <= 0) return null
        val longEdge = maxOf(width, height)
        val shortEdge = minOf(width, height)
        return if (kind == MediaKind.VIDEO) {
            when {
                longEdge >= 3800 || shortEdge >= 2100 -> "4K UHD"
                longEdge >= 2500 || shortEdge >= 1400 -> "1440p QHD"
                longEdge >= 1900 || shortEdge >= 1060 -> "1080p Full HD"
                longEdge >= 1200 || shortEdge >= 700 -> "720p HD"
                else -> "${width}×${height}"
            }
        } else {
            val mp = (width.toLong() * height.toLong()) / 1_000_000.0
            if (mp >= 0.5) String.format(Locale.US, "%.1f MP", mp) else "${width}×${height}"
        }
    }

    fun extractYear(ms: Long): String? {
        if (ms <= 86_400_000L) return null
        val cal = Calendar.getInstance()
        cal.timeInMillis = ms
        val y = cal.get(Calendar.YEAR)
        return if (y > 1970) y.toString() else null
    }

    fun extractAvailableYears(items: List<MediaItem>): List<String> =
        items.mapNotNull { extractYear(it.capturedAtMs) }.distinct().sortedByDescending { it.toIntOrNull() ?: 0 }

    fun filterAndSortMedia(
        items: List<MediaItem>,
        filters: GalleryFilters,
        flags: Map<String, MediaFlags> = emptyMap(),
        scope: LibraryScope = LibraryScope.TIMELINE,
        recentlyViewedIds: List<String> = emptyList(),
        customAlbumItemIds: Set<String>? = null,
    ): List<MediaItem> {
        val query = filters.query.trim().lowercase(Locale.US)

        val scoped = items.filter { item ->
            val f = flags[item.id]
            when (scope) {
                LibraryScope.TRASH -> f?.trashed == true
                LibraryScope.ARCHIVE -> f?.trashed != true && f?.archived == true
                LibraryScope.FAVORITES -> f?.trashed != true && f?.favorite == true
                LibraryScope.RECENTLY_ADDED -> f?.trashed != true && f?.archived != true
                LibraryScope.RECENTLY_VIEWED -> f?.trashed != true && item.id in recentlyViewedIds
                LibraryScope.DUPLICATES -> f?.trashed != true
                LibraryScope.TIMELINE -> {
                    if (f?.trashed == true) false
                    else if (customAlbumItemIds != null) item.id in customAlbumItemIds
                    else if (filters.albumId != "all") true // allow viewing archived inside folder
                    else f?.archived != true
                }
            }
        }

        val filtered = scoped.filter { item ->
            if (filters.member != "all" && item.memberName != filters.member) return@filter false
            if (customAlbumItemIds == null && filters.albumId != "all" && item.albumId != filters.albumId) return@filter false

            when (filters.mediaType) {
                MediaFilter.ALL -> Unit
                MediaFilter.MEDIA -> if (item.kind != MediaKind.PHOTO && item.kind != MediaKind.VIDEO) return@filter false
                MediaFilter.PHOTO -> if (item.kind != MediaKind.PHOTO) return@filter false
                MediaFilter.VIDEO -> if (item.kind != MediaKind.VIDEO) return@filter false
                MediaFilter.DOCUMENT -> if (item.kind != MediaKind.DOCUMENT) return@filter false
                MediaFilter.AUDIO -> if (item.kind != MediaKind.AUDIO) return@filter false
                MediaFilter.OTHER -> if (item.kind != MediaKind.OTHER) return@filter false
            }

            if (filters.year != "all" && extractYear(item.capturedAtMs) != filters.year) return@filter false

            if (query.isNotEmpty()) {
                val haystack = "${item.name} ${item.memberName} ${item.albumName} ${item.rootFolderLabel} ${item.fileTypeLabel} ${item.cameraLabel.orEmpty()}".lowercase(Locale.US)
                if (!haystack.contains(query)) return@filter false
            }
            true
        }

        return when (scope) {
            LibraryScope.RECENTLY_VIEWED -> {
                val rank = recentlyViewedIds.withIndex().associate { it.value to it.index }
                filtered.sortedBy { rank[it.id] ?: Int.MAX_VALUE }
            }
            LibraryScope.RECENTLY_ADDED -> filtered.sortedByDescending { it.createdAtMs }
            else -> when (filters.sortBy) {
                SortOrder.NAME -> filtered.sortedBy { it.name.lowercase(Locale.US) }
                SortOrder.OLDEST -> filtered.sortedBy { it.capturedAtMs }
                SortOrder.NEWEST -> filtered.sortedByDescending { it.capturedAtMs }
            }
        }
    }

    fun groupItemsByDateSection(items: List<MediaItem>): List<DateSection> {
        if (items.isEmpty()) return emptyList()
        val nowCal = Calendar.getInstance()
        val todayYear = nowCal.get(Calendar.YEAR)
        val todayDay = nowCal.get(Calendar.DAY_OF_YEAR)

        val monthYearFmt = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        val map = LinkedHashMap<String, MutableList<MediaItem>>()
        val titles = HashMap<String, String>()

        for (item in items) {
            val ms = item.capturedAtMs
            val (key, title) = if (ms <= 86_400_000L) {
                "unknown" to "Undated"
            } else {
                val cal = Calendar.getInstance().apply { timeInMillis = ms }
                val y = cal.get(Calendar.YEAR)
                val d = cal.get(Calendar.DAY_OF_YEAR)
                when {
                    y == todayYear && d == todayDay -> "today" to "Today"
                    y == todayYear && d == todayDay - 1 -> "yesterday" to "Yesterday"
                    else -> {
                        val ym = "${y}-${cal.get(Calendar.MONTH)}"
                        ym to monthYearFmt.format(Date(ms))
                    }
                }
            }
            titles[key] = title
            map.getOrPut(key) { mutableListOf() }.add(item)
        }

        return map.map { (key, list) ->
            DateSection(key = key, title = titles[key] ?: key, items = list)
        }
    }

    fun buildAlbumSummaries(items: List<MediaItem>, flags: Map<String, MediaFlags> = emptyMap()): List<AlbumSummary> {
        val visible = items.filter { flags[it.id]?.trashed != true }
        val groups = visible.groupBy { it.albumId }
        return groups.map { (id, group) ->
            val ordered = group.sortedByDescending { it.capturedAtMs }
            val cover = ordered.firstOrNull { it.kind == MediaKind.PHOTO && !it.thumbnailLink.isNullOrBlank() }
                ?: ordered.firstOrNull { !it.thumbnailLink.isNullOrBlank() }
                ?: ordered.firstOrNull()
            AlbumSummary(
                id = id,
                name = ordered.first().albumName,
                count = ordered.size,
                photoCount = ordered.count { it.kind == MediaKind.PHOTO },
                videoCount = ordered.count { it.kind == MediaKind.VIDEO },
                otherCount = ordered.count { it.kind != MediaKind.PHOTO && it.kind != MediaKind.VIDEO },
                latestDateMs = ordered.first().capturedAtMs,
                earliestDateMs = ordered.last().capturedAtMs,
                contributors = ordered.map { it.memberName }.distinct().sorted(),
                coverItem = cover,
                rootFolderLabel = ordered.first().rootFolderLabel,
                isCustom = false,
            )
        }.sortedByDescending { it.latestDateMs }
    }

    fun buildCustomAlbumSummary(
        album: CustomAlbum,
        itemById: Map<String, MediaItem>,
        flags: Map<String, MediaFlags> = emptyMap(),
    ): AlbumSummary {
        val resolved = album.itemIds
            .mapNotNull { itemById[it] }
            .filter { flags[it.id]?.trashed != true }
            .sortedByDescending { it.capturedAtMs }
        val cover = album.coverItemId?.let { itemById[it] }
            ?: resolved.firstOrNull { it.kind == MediaKind.PHOTO && !it.thumbnailLink.isNullOrBlank() }
            ?: resolved.firstOrNull()
        return AlbumSummary(
            id = album.id,
            name = album.name,
            count = resolved.size,
            photoCount = resolved.count { it.kind == MediaKind.PHOTO },
            videoCount = resolved.count { it.kind == MediaKind.VIDEO },
            otherCount = resolved.count { it.kind != MediaKind.PHOTO && it.kind != MediaKind.VIDEO },
            latestDateMs = resolved.firstOrNull()?.capturedAtMs ?: album.updatedAtMs,
            earliestDateMs = resolved.lastOrNull()?.capturedAtMs ?: album.updatedAtMs,
            contributors = resolved.map { it.memberName }.distinct().sorted(),
            coverItem = cover,
            rootFolderLabel = "Custom Album",
            isCustom = true,
        )
    }

    fun buildMemberSummaries(items: List<MediaItem>, flags: Map<String, MediaFlags> = emptyMap()): List<MemberSummary> {
        val visible = items.filter { flags[it.id]?.trashed != true }
        return visible.groupBy { it.memberName }.map { (name, group) ->
            val ordered = group.sortedByDescending { it.capturedAtMs }
            MemberSummary(
                name = name,
                count = ordered.size,
                photoCount = ordered.count { it.kind == MediaKind.PHOTO },
                videoCount = ordered.count { it.kind == MediaKind.VIDEO },
                otherCount = ordered.count { it.kind != MediaKind.PHOTO && it.kind != MediaKind.VIDEO },
                latestDateMs = ordered.first().capturedAtMs,
                albums = ordered.map { it.albumName }.distinct().sorted(),
                coverItem = ordered.firstOrNull { it.kind == MediaKind.PHOTO && !it.thumbnailLink.isNullOrBlank() }
                    ?: ordered.firstOrNull(),
            )
        }.sortedWith(compareByDescending<MemberSummary> { it.count }.thenBy { it.name })
    }

    fun detectDuplicates(items: List<MediaItem>, flags: Map<String, MediaFlags> = emptyMap()): List<DuplicateGroup> {
        val visible = items.filter { flags[it.id]?.trashed != true }
        val result = mutableListOf<DuplicateGroup>()
        val claimedIds = HashSet<String>()

        // 1. Exact content match via Google Drive md5Checksum
        visible.filter { !it.md5Checksum.isNullOrBlank() }
            .groupBy { it.md5Checksum!! }
            .filter { it.value.size > 1 }
            .forEach { (md5, group) ->
                val sorted = group.sortedBy { it.createdAtMs }
                val extraBytes = sorted.drop(1).sumOf { it.sizeBytes ?: 0L }
                claimedIds.addAll(sorted.map { it.id })
                result.add(
                    DuplicateGroup(
                        key = "md5:$md5",
                        reason = "Identical file checksum",
                        items = sorted,
                        reclaimableBytes = extraBytes,
                    )
                )
            }

        // 2. Fallback match by normalized filename + exact byte size (for items missing md5)
        visible.filter { it.id !in claimedIds && (it.sizeBytes ?: 0L) > 0L }
            .groupBy { "${it.name.trim().lowercase(Locale.US)}::${it.sizeBytes}" }
            .filter { it.value.size > 1 }
            .forEach { (sig, group) ->
                val sorted = group.sortedBy { it.createdAtMs }
                val extraBytes = sorted.drop(1).sumOf { it.sizeBytes ?: 0L }
                result.add(
                    DuplicateGroup(
                        key = "sig:$sig",
                        reason = "Same name & file size",
                        items = sorted,
                        reclaimableBytes = extraBytes,
                    )
                )
            }

        return result.sortedByDescending { it.reclaimableBytes }
    }

    fun getMemberInitials(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when {
            parts.isEmpty() -> "F"
            parts.size == 1 -> parts[0].take(2).uppercase(Locale.US)
            else -> "${parts.first()[0]}${parts.last()[0]}".uppercase(Locale.US)
        }
    }

    fun formatExifSummary(
        focalLength: Double?,
        aperture: Double?,
        exposureTime: Double?,
        isoSpeed: Int?,
    ): String? {
        val bits = mutableListOf<String>()
        if (focalLength != null && focalLength > 0) bits.add("${focalLength.roundToInt()}mm")
        if (aperture != null && aperture > 0) bits.add("f/$aperture")
        if (exposureTime != null && exposureTime > 0) {
            val shutter = if (exposureTime < 1.0) "1/${(1.0 / exposureTime).roundToInt()}s" else "${exposureTime}s"
            bits.add(shutter)
        }
        if (isoSpeed != null && isoSpeed > 0) bits.add("ISO $isoSpeed")
        return if (bits.isNotEmpty()) bits.joinToString(" · ") else null
    }
}

object PinCrypto {
    private val random = SecureRandom()
    private const val INVITE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    fun generateSaltHex(byteCount: Int = 16): String {
        val bytes = ByteArray(byteCount)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPin(pin: String, saltHex: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$saltHex:$pin".toByteArray(StandardCharsets.UTF_8)
        return digest.digest(input).joinToString("") { "%02x".format(it) }
    }

    fun verifyPin(pin: String, saltHex: String, expectedHashHex: String): Boolean {
        if (pin.length != 4 || !pin.all { it.isDigit() }) return false
        val actual = hashPin(pin, saltHex).toByteArray(StandardCharsets.UTF_8)
        val expected = expectedHashHex.toByteArray(StandardCharsets.UTF_8)
        return MessageDigest.isEqual(actual, expected)
    }

    fun generateInviteCode(length: Int = 8): String =
        buildString(length) {
            append("KF")
            repeat(length - 2) {
                append(INVITE_CHARS[random.nextInt(INVITE_CHARS.length)])
            }
        }
}

package com.example.data.drive

import android.content.Context
import com.example.data.model.FolderDiagnostic
import com.example.data.model.MediaItem
import com.example.data.model.MediaKind
import com.example.data.model.MediaLocation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Lightweight, bounded JSON snapshot cache for Google Drive folder metadata stored strictly
 * inside OS-managed app-private `cacheDir`.
 *
 * - Never stores OAuth access tokens, credentials, or secrets.
 * - Expires automatically after 6 hours and enforces a 4 MB max file size.
 * - Cleared on Sign Out, Archive leave/delete, or manual "Clear Cache".
 */
class DriveIndexCache(context: Context) {

    private val cacheFile = File(context.cacheDir, CACHE_FILE_NAME)

    companion object {
        private const val CACHE_FILE_NAME = "drive_index_cache.json"
        private const val SCHEMA_VERSION = 1
        private const val MAX_BYTES = 4L * 1024L * 1024L
        const val TTL_MS = 6L * 60L * 60L * 1000L

        fun fileFor(context: Context): File = File(context.cacheDir, CACHE_FILE_NAME)
    }

    data class CachedIndex(
        val savedAtMs: Long,
        val result: IndexResult,
    )

    suspend fun load(
        workspaceId: String,
        folderKey: String,
        nowMs: Long = System.currentTimeMillis(),
    ): CachedIndex? = withContext(Dispatchers.IO) {
        if (!cacheFile.exists() || !cacheFile.isFile) return@withContext null
        if (cacheFile.length() > MAX_BYTES || cacheFile.length() <= 0L) {
            cacheFile.delete()
            return@withContext null
        }
        try {
            val root = JSONObject(cacheFile.readText(Charsets.UTF_8))
            if (root.optInt("version", -1) != SCHEMA_VERSION) return@withContext null
            if (root.optString("workspaceId") != workspaceId) return@withContext null
            if (root.optString("folderKey") != folderKey) return@withContext null

            val savedAtMs = root.optLong("savedAtMs", 0L)
            if (savedAtMs <= 0L || nowMs - savedAtMs > TTL_MS || savedAtMs > nowMs + 60_000L) {
                return@withContext null
            }

            val items = decodeItems(root.optJSONArray("items"))
            val musicOnly = decodeItems(root.optJSONArray("musicOnlyItems"))
            val diagnostics = decodeDiagnostics(root.optJSONArray("folderDiagnostics"))
            val warningsArr = root.optJSONArray("warnings")
            val warnings = buildList {
                if (warningsArr != null) {
                    for (i in 0 until warningsArr.length()) {
                        warningsArr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
            }
            val foldersScanned = root.optInt("foldersScanned", diagnostics.size)

            CachedIndex(
                savedAtMs = savedAtMs,
                result = IndexResult(
                    items = items,
                    musicOnlyItems = musicOnly,
                    warnings = warnings,
                    foldersScanned = foldersScanned,
                    folderDiagnostics = diagnostics,
                ),
            )
        } catch (_: Exception) {
            cacheFile.delete()
            null
        }
    }

    suspend fun save(
        workspaceId: String,
        folderKey: String,
        result: IndexResult,
        savedAtMs: Long = System.currentTimeMillis(),
    ) = withContext(Dispatchers.IO) {
        if (workspaceId.isBlank() || folderKey.isBlank()) return@withContext
        val tmp = File(cacheFile.parentFile, "$CACHE_FILE_NAME.tmp")
        try {
            val root = JSONObject().apply {
                put("version", SCHEMA_VERSION)
                put("workspaceId", workspaceId)
                put("folderKey", folderKey)
                put("savedAtMs", savedAtMs)
                put("foldersScanned", result.foldersScanned)
                put("warnings", JSONArray(result.warnings))
                put("folderDiagnostics", encodeDiagnostics(result.folderDiagnostics))
                put("items", encodeItems(result.items))
                put("musicOnlyItems", encodeItems(result.musicOnlyItems))
            }
            val bytes = root.toString().toByteArray(Charsets.UTF_8)
            if (bytes.size > MAX_BYTES) {
                tmp.delete()
                return@withContext
            }
            tmp.writeBytes(bytes)
            if (cacheFile.exists()) cacheFile.delete()
            tmp.renameTo(cacheFile)
        } catch (_: Exception) {
            tmp.delete()
        }
    }

    fun clear() {
        runCatching { if (cacheFile.exists()) cacheFile.delete() }
    }

    fun sizeBytes(): Long = if (cacheFile.exists()) cacheFile.length() else 0L

    private fun encodeItems(items: List<MediaItem>): JSONArray = JSONArray().apply {
        items.forEach { item ->
            put(JSONObject().apply {
                put("id", item.id)
                put("name", item.name)
                put("mimeType", item.mimeType)
                put("kind", item.kind.name)
                put("fileTypeLabel", item.fileTypeLabel)
                put("createdAtMs", item.createdAtMs)
                put("capturedAtMs", item.capturedAtMs)
                put("memberName", item.memberName)
                item.ownerEmail?.let { put("ownerEmail", it) }
                put("albumId", item.albumId)
                put("albumName", item.albumName)
                put("rootFolderId", item.rootFolderId)
                put("rootFolderLabel", item.rootFolderLabel)
                item.thumbnailLink?.let { put("thumbnailLink", it) }
                item.webViewLink?.let { put("webViewLink", it) }
                item.webContentLink?.let { put("webContentLink", it) }
                item.sizeBytes?.let { put("sizeBytes", it) }
                item.width?.let { put("width", it) }
                item.height?.let { put("height", it) }
                item.durationMillis?.let { put("durationMillis", it) }
                item.cameraLabel?.let { put("cameraLabel", it) }
                item.exifSummary?.let { put("exifSummary", it) }
                item.location?.let { loc ->
                    put("location", JSONObject().apply {
                        put("lat", loc.latitude)
                        put("lng", loc.longitude)
                        loc.altitude?.let { put("alt", it) }
                    })
                }
                item.md5Checksum?.let { put("md5Checksum", it) }
                item.resourceKey?.let { put("resourceKey", it) }
            })
        }
    }

    private fun decodeItems(arr: JSONArray?): List<MediaItem> {
        if (arr == null) return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                val kind = runCatching { MediaKind.valueOf(obj.optString("kind")) }.getOrDefault(MediaKind.OTHER)
                val locObj = obj.optJSONObject("location")
                val location = if (locObj != null && locObj.has("lat") && locObj.has("lng")) {
                    MediaLocation(
                        latitude = locObj.optDouble("lat"),
                        longitude = locObj.optDouble("lng"),
                        altitude = if (locObj.has("alt")) locObj.optDouble("alt") else null,
                    )
                } else null

                add(
                    MediaItem(
                        id = id,
                        name = obj.optString("name"),
                        mimeType = obj.optString("mimeType"),
                        kind = kind,
                        fileTypeLabel = obj.optString("fileTypeLabel"),
                        createdAtMs = obj.optLong("createdAtMs"),
                        capturedAtMs = obj.optLong("capturedAtMs"),
                        memberName = obj.optString("memberName"),
                        ownerEmail = obj.optStringOrNull("ownerEmail"),
                        albumId = obj.optString("albumId"),
                        albumName = obj.optString("albumName"),
                        rootFolderId = obj.optString("rootFolderId"),
                        rootFolderLabel = obj.optString("rootFolderLabel"),
                        thumbnailLink = obj.optStringOrNull("thumbnailLink"),
                        webViewLink = obj.optStringOrNull("webViewLink"),
                        webContentLink = obj.optStringOrNull("webContentLink"),
                        sizeBytes = if (obj.has("sizeBytes")) obj.optLong("sizeBytes") else null,
                        width = if (obj.has("width")) obj.optInt("width") else null,
                        height = if (obj.has("height")) obj.optInt("height") else null,
                        durationMillis = if (obj.has("durationMillis")) obj.optLong("durationMillis") else null,
                        cameraLabel = obj.optStringOrNull("cameraLabel"),
                        exifSummary = obj.optStringOrNull("exifSummary"),
                        location = location,
                        md5Checksum = obj.optStringOrNull("md5Checksum"),
                        resourceKey = obj.optStringOrNull("resourceKey"),
                    )
                )
            }
        }
    }

    private fun encodeDiagnostics(list: List<FolderDiagnostic>): JSONArray = JSONArray().apply {
        list.forEach { d ->
            put(JSONObject().apply {
                put("id", d.id)
                put("name", d.name)
                put("fileCount", d.fileCount)
                put("subfolderCount", d.subfolderCount)
                put("incompleteSearch", d.incompleteSearch)
                d.canListChildren?.let { put("canListChildren", it) }
                put("trashed", d.trashed)
                d.error?.let { put("error", it) }
            })
        }
    }

    private fun decodeDiagnostics(arr: JSONArray?): List<FolderDiagnostic> {
        if (arr == null) return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(
                    FolderDiagnostic(
                        id = obj.optString("id"),
                        name = obj.optString("name"),
                        fileCount = obj.optInt("fileCount"),
                        subfolderCount = obj.optInt("subfolderCount"),
                        incompleteSearch = obj.optBoolean("incompleteSearch"),
                        canListChildren = if (obj.has("canListChildren")) obj.optBoolean("canListChildren") else null,
                        trashed = obj.optBoolean("trashed"),
                        error = obj.optStringOrNull("error"),
                    )
                )
            }
        }
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotBlank() } else null
}

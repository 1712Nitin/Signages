package com.example.data.drive

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.logic.GalleryLogic
import com.example.data.model.ConnectedFolder
import com.example.data.model.FolderDiagnostic
import com.example.data.model.FolderRole
import com.example.data.model.IndexProgress
import com.example.data.model.MediaItem
import com.example.data.model.MediaKind
import com.example.data.model.MediaLocation
import com.example.data.model.SharedFolderCandidate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.ArrayDeque
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

class DriveAuthError(
    message: String = "Your Google Drive session expired. Please reconnect.",
) : IOException(message)

class DriveRequestError(
    message: String,
    val status: Int,
) : IOException(message)

data class FolderMetadataResult(
    val id: String,
    val name: String,
    val isFolder: Boolean,
    val driveId: String? = null,
    val resourceKey: String? = null,
    val trashed: Boolean = false,
    val canListChildren: Boolean? = null,
)

data class IndexResult(
    val items: List<MediaItem>,
    val musicOnlyItems: List<MediaItem> = emptyList(),
    val warnings: List<String>,
    val foldersScanned: Int,
    val folderDiagnostics: List<FolderDiagnostic>,
)

class DriveClient(
    val httpClient: OkHttpClient = defaultHttpClient(),
) {
    companion object {
        const val DRIVE_API_BASE = "https://www.googleapis.com/drive/v3"
        const val DRIVE_READONLY_SCOPE = "https://www.googleapis.com/auth/drive.readonly"
        private const val FOLDER_MIME = "application/vnd.google-apps.folder"
        private const val SHORTCUT_MIME = "application/vnd.google-apps.shortcut"
        private const val MAX_FOLDERS_PER_SYNC = 250
        private const val MAX_ITEMS_PER_SYNC = 3000

        // Preserves slash notation for nested capabilities/canListChildren and adds md5Checksum + GPS location
        private const val FILE_FIELDS =
            "id,name,mimeType,createdTime,modifiedTime,size,md5Checksum,thumbnailLink,webViewLink,webContentLink,driveId,resourceKey," +
                "owners(displayName,emailAddress)," +
                "imageMediaMetadata(width,height,time,cameraMake,cameraModel,exposureTime,aperture,focalLength,isoSpeed,location(latitude,longitude,altitude))," +
                "videoMediaMetadata(width,height,durationMillis)," +
                "shortcutDetails(targetId,targetMimeType)"

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()

        fun mediaStreamUrl(fileId: String): String =
            "$DRIVE_API_BASE/files/${URLEncoder.encode(fileId, StandardCharsets.UTF_8.name())}?alt=media&supportsAllDrives=true"
    }

    private fun buildResourceKeyHeader(id: String, resourceKey: String?): String? =
        if (!resourceKey.isNullOrBlank()) "$id/$resourceKey" else null

    private suspend fun fetchJson(
        url: String,
        accessToken: String,
        resourceKeyHeader: String? = null,
    ): JSONObject = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
        if (!resourceKeyHeader.isNullOrBlank()) {
            builder.header("X-Goog-Drive-Resource-Keys", resourceKeyHeader)
        }
        httpClient.newCall(builder.build()).execute().use { response ->
            if (response.code == 401) throw DriveAuthError()
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = try {
                    JSONObject(body).optJSONObject("error")?.optString("message")
                        ?.takeIf { it.isNotBlank() }
                } catch (_: Exception) {
                    null
                } ?: "Google Drive returned status ${response.code}."
                throw DriveRequestError(detail, response.code)
            }
            if (body.isBlank()) JSONObject() else JSONObject(body)
        }
    }

    suspend fun fetchFolderMetadata(
        accessToken: String,
        folderId: String,
        resourceKey: String? = null,
    ): FolderMetadataResult {
        val rkHeader = buildResourceKeyHeader(folderId, resourceKey)
        val url = "$DRIVE_API_BASE/files/${URLEncoder.encode(folderId, StandardCharsets.UTF_8.name())}"
            .toHttpUrl().newBuilder()
            .addQueryParameter(
                "fields",
                "id,name,mimeType,driveId,resourceKey,trashed,shortcutDetails(targetId,targetMimeType),capabilities/canListChildren"
            )
            .addQueryParameter("supportsAllDrives", "true")
            .build()
            .toString()

        val data = fetchJson(url, accessToken, rkHeader)
        val mime = data.optString("mimeType")
        val shortcut = data.optJSONObject("shortcutDetails")

        // Follow folder shortcuts so connected shortcut folders list their real target contents.
        if (mime == SHORTCUT_MIME &&
            shortcut != null &&
            shortcut.optString("targetMimeType") == FOLDER_MIME &&
            shortcut.optString("targetId").isNotBlank()
        ) {
            val targetId = shortcut.optString("targetId")
            val targetUrl = "$DRIVE_API_BASE/files/${URLEncoder.encode(targetId, StandardCharsets.UTF_8.name())}"
                .toHttpUrl().newBuilder()
                .addQueryParameter(
                    "fields",
                    "id,name,mimeType,driveId,resourceKey,trashed,capabilities/canListChildren"
                )
                .addQueryParameter("supportsAllDrives", "true")
                .build()
                .toString()
            val target = fetchJson(targetUrl, accessToken)
            val caps = target.optJSONObject("capabilities")
            return FolderMetadataResult(
                id = target.optString("id"),
                name = data.optString("name").ifBlank { target.optString("name") },
                isFolder = target.optString("mimeType") == FOLDER_MIME,
                driveId = target.optString("driveId").takeIf { it.isNotBlank() },
                resourceKey = target.optString("resourceKey").takeIf { it.isNotBlank() },
                trashed = target.optBoolean("trashed", false),
                canListChildren = if (caps != null && caps.has("canListChildren")) caps.optBoolean("canListChildren") else null,
            )
        }

        val caps = data.optJSONObject("capabilities")
        return FolderMetadataResult(
            id = data.optString("id"),
            name = data.optString("name"),
            isFolder = mime == FOLDER_MIME,
            driveId = data.optString("driveId").takeIf { it.isNotBlank() },
            resourceKey = data.optString("resourceKey").takeIf { it.isNotBlank() } ?: resourceKey,
            trashed = data.optBoolean("trashed", false),
            canListChildren = if (caps != null && caps.has("canListChildren")) caps.optBoolean("canListChildren") else null,
        )
    }

    suspend fun listDriveFolderCandidates(
        accessToken: String,
        sharedOnly: Boolean,
    ): List<SharedFolderCandidate> {
        val query = if (sharedOnly) {
            "mimeType='$FOLDER_MIME' and trashed=false and sharedWithMe=true"
        } else {
            "mimeType='$FOLDER_MIME' and trashed=false and 'me' in owners"
        }
        val url = "$DRIVE_API_BASE/files".toHttpUrl().newBuilder()
            .addQueryParameter("q", query)
            .addQueryParameter("pageSize", "60")
            .addQueryParameter("orderBy", "modifiedTime desc")
            .addQueryParameter("fields", "files(id,name,modifiedTime,shared,resourceKey,driveId,owners(displayName,emailAddress))")
            .addQueryParameter("supportsAllDrives", "true")
            .addQueryParameter("includeItemsFromAllDrives", "true")
            .build()
            .toString()

        val json = fetchJson(url, accessToken)
        val files = json.optJSONArray("files") ?: return emptyList()
        val list = mutableListOf<SharedFolderCandidate>()
        for (i in 0 until files.length()) {
            val f = files.optJSONObject(i) ?: continue
            val owners = f.optJSONArray("owners")
            val ownerObj = owners?.optJSONObject(0)
            val ownerName = ownerObj?.optString("displayName")?.takeIf { it.isNotBlank() }
                ?: ownerObj?.optString("emailAddress")?.substringBefore('@')?.takeIf { it.isNotBlank() }
                ?: "Unknown owner"
            list.add(
                SharedFolderCandidate(
                    id = f.optString("id"),
                    name = f.optString("name"),
                    ownerName = ownerName,
                    modifiedTimeMs = GalleryLogic.parseIsoTimestampMs(f.optString("modifiedTime").takeIf { it.isNotBlank() }),
                    shared = sharedOnly,
                    resourceKey = f.optString("resourceKey").takeIf { it.isNotBlank() },
                )
            )
        }
        return list
    }

    private data class QueueEntry(
        val folderId: String,
        val folderName: String,
        val relativePath: List<String>,
        val rootFolderId: String,
        val rootFolderLabel: String,
        val depth: Int,
        val resourceKey: String? = null,
        val driveId: String? = null,
        val folderRole: FolderRole = FolderRole.MEDIA,
    )

    private data class ListChildrenResult(
        val files: List<JSONObject>,
        val incompleteSearch: Boolean,
    )

    private suspend fun listFolderChildrenAllPages(
        accessToken: String,
        folderId: String,
        corpora: String? = null,
        driveId: String? = null,
        resourceKey: String? = null,
        maxRemaining: Int,
    ): ListChildrenResult {
        val collected = mutableListOf<JSONObject>()
        var pageToken: String? = null
        var incompleteSearch = false
        val rkHeader = buildResourceKeyHeader(folderId, resourceKey)
        val safeId = folderId.replace("'", "\\'")

        do {
            coroutineContext.ensureActive()
            val urlBuilder = "$DRIVE_API_BASE/files".toHttpUrl().newBuilder()
                .addQueryParameter("q", "'$safeId' in parents and trashed=false")
                .addQueryParameter("pageSize", "100")
                .addQueryParameter("fields", "nextPageToken,incompleteSearch,files($FILE_FIELDS)")
                .addQueryParameter("supportsAllDrives", "true")
                .addQueryParameter("includeItemsFromAllDrives", "true")

            if (corpora == "drive" && !driveId.isNullOrBlank()) {
                urlBuilder.addQueryParameter("corpora", "drive")
                urlBuilder.addQueryParameter("driveId", driveId)
            } else if (corpora == "allDrives") {
                urlBuilder.addQueryParameter("corpora", "allDrives")
            }
            if (!pageToken.isNullOrBlank()) {
                urlBuilder.addQueryParameter("pageToken", pageToken)
            }

            val page = fetchJson(urlBuilder.build().toString(), accessToken, rkHeader)
            if (page.optBoolean("incompleteSearch", false)) incompleteSearch = true
            val arr = page.optJSONArray("files")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { collected.add(it) }
                }
            }
            pageToken = page.optString("nextPageToken").takeIf { it.isNotBlank() }
        } while (pageToken != null && collected.size < maxRemaining)

        return ListChildrenResult(collected, incompleteSearch)
    }

    suspend fun indexConnectedFolders(
        accessToken: String,
        folders: List<ConnectedFolder>,
        onProgress: (IndexProgress) -> Unit = {},
    ): IndexResult {
        val queue = ArrayDeque<QueueEntry>()
        val diagnostics = LinkedHashMap<String, FolderDiagnostic>()
        val warnings = mutableListOf<String>()

        for (folder in folders) {
            coroutineContext.ensureActive()
            diagnostics[folder.id] = FolderDiagnostic(id = folder.id, name = folder.label)
            try {
                val meta = fetchFolderMetadata(accessToken, folder.id, folder.resourceKey)
                val diag = diagnostics[folder.id]!!
                diagnostics[folder.id] = diag.copy(
                    name = meta.name.ifBlank { folder.label },
                    canListChildren = meta.canListChildren,
                    trashed = meta.trashed,
                )
                when {
                    !meta.isFolder -> {
                        diagnostics[folder.id] = diagnostics[folder.id]!!.copy(
                            error = "This link points to a single file rather than a folder."
                        )
                        warnings.add("\"${folder.label}\" is a single file, not a folder.")
                    }
                    meta.trashed -> {
                        diagnostics[folder.id] = diagnostics[folder.id]!!.copy(
                            error = "This folder is in Google Drive Trash."
                        )
                        warnings.add("\"${folder.label}\" is in Trash.")
                    }
                    meta.canListChildren == false -> {
                        diagnostics[folder.id] = diagnostics[folder.id]!!.copy(
                            error = "Your signed-in Google account cannot list files inside this folder."
                        )
                        warnings.add("No permission to list files inside \"${folder.label}\".")
                    }
                    else -> {
                        queue.add(
                            QueueEntry(
                                folderId = meta.id,
                                folderName = meta.name.ifBlank { folder.label },
                                relativePath = emptyList(),
                                rootFolderId = folder.id,
                                rootFolderLabel = meta.name.ifBlank { folder.label },
                                depth = 0,
                                resourceKey = meta.resourceKey,
                                driveId = meta.driveId,
                                folderRole = folder.folderRole,
                            )
                        )
                    }
                }
            } catch (err: DriveAuthError) {
                throw err
            } catch (err: DriveRequestError) {
                if (err.status == 403 || err.status == 404) {
                    diagnostics[folder.id] = diagnostics[folder.id]!!.copy(
                        error = "Not shared with this Google account yet. Share it in Google Drive first."
                    )
                    warnings.add("\"${folder.label}\" is not shared with your signed-in Google account yet.")
                } else {
                    queue.add(
                        QueueEntry(
                            folderId = folder.id,
                            folderName = folder.label,
                            relativePath = emptyList(),
                            rootFolderId = folder.id,
                            rootFolderLabel = folder.label,
                            depth = 0,
                            resourceKey = folder.resourceKey,
                            folderRole = folder.folderRole,
                        )
                    )
                }
            } catch (_: Exception) {
                queue.add(
                    QueueEntry(
                        folderId = folder.id,
                        folderName = folder.label,
                        relativePath = emptyList(),
                        rootFolderId = folder.id,
                        rootFolderLabel = folder.label,
                        depth = 0,
                        resourceKey = folder.resourceKey,
                        folderRole = folder.folderRole,
                    )
                )
            }
        }

        val visitedFolders = HashSet<String>()
        val seenFileIds = HashSet<String>()
        val items = mutableListOf<MediaItem>()
        val musicOnlyItems = mutableListOf<MediaItem>()
        var foldersScanned = 0

        while (queue.isNotEmpty() && foldersScanned < MAX_FOLDERS_PER_SYNC && (items.size + musicOnlyItems.size) < MAX_ITEMS_PER_SYNC) {
            coroutineContext.ensureActive()
            val current = queue.removeFirst()
            if (!visitedFolders.add(current.folderId)) continue

            foldersScanned += 1
            onProgress(IndexProgress(foldersScanned, items.size + musicOnlyItems.size, current.folderName))

            try {
                val maxRemaining = MAX_ITEMS_PER_SYNC - (items.size + musicOnlyItems.size)
                var listing = if (!current.driveId.isNullOrBlank()) {
                    listFolderChildrenAllPages(
                        accessToken = accessToken,
                        folderId = current.folderId,
                        corpora = "drive",
                        driveId = current.driveId,
                        resourceKey = current.resourceKey,
                        maxRemaining = maxRemaining,
                    )
                } else {
                    // Default corpus first, retry allDrives if empty or incompleteSearch
                    val first = listFolderChildrenAllPages(
                        accessToken = accessToken,
                        folderId = current.folderId,
                        resourceKey = current.resourceKey,
                        maxRemaining = maxRemaining,
                    )
                    if (first.files.isEmpty() || first.incompleteSearch) {
                        val fallback = listFolderChildrenAllPages(
                            accessToken = accessToken,
                            folderId = current.folderId,
                            corpora = "allDrives",
                            resourceKey = current.resourceKey,
                            maxRemaining = maxRemaining,
                        )
                        if (fallback.files.size > first.files.size) fallback else first
                    } else {
                        first
                    }
                }

                if (listing.incompleteSearch) {
                    diagnostics[current.rootFolderId]?.let {
                        diagnostics[current.rootFolderId] = it.copy(incompleteSearch = true)
                    }
                }

                for (file in listing.files) {
                    val mime = file.optString("mimeType")
                    val id = file.optString("id")
                    val name = file.optString("name")
                    val fileRk = file.optString("resourceKey").takeIf { it.isNotBlank() }

                    if (mime == SHORTCUT_MIME) {
                        val sc = file.optJSONObject("shortcutDetails") ?: continue
                        val targetId = sc.optString("targetId").takeIf { it.isNotBlank() } ?: continue
                        val targetMime = sc.optString("targetMimeType")
                        if (targetMime == FOLDER_MIME) {
                            if (current.depth < 8 && targetId !in visitedFolders) {
                                diagnostics[current.rootFolderId]?.let {
                                    diagnostics[current.rootFolderId] = it.copy(subfolderCount = it.subfolderCount + 1)
                                }
                                queue.add(
                                    QueueEntry(
                                        folderId = targetId,
                                        folderName = name,
                                        relativePath = current.relativePath + name,
                                        rootFolderId = current.rootFolderId,
                                        rootFolderLabel = current.rootFolderLabel,
                                        depth = current.depth + 1,
                                        resourceKey = fileRk,
                                        folderRole = current.folderRole,
                                    )
                                )
                            }
                            continue
                        }
                        if (targetId !in seenFileIds) {
                            try {
                                val targetUrl = "$DRIVE_API_BASE/files/${URLEncoder.encode(targetId, StandardCharsets.UTF_8.name())}"
                                    .toHttpUrl().newBuilder()
                                    .addQueryParameter("fields", FILE_FIELDS)
                                    .addQueryParameter("supportsAllDrives", "true")
                                    .build()
                                    .toString()
                                val targetJson = fetchJson(targetUrl, accessToken)
                                val normalized = normalizeJsonFile(targetJson, current)
                                if (normalized != null) {
                                    if (current.folderRole == FolderRole.MUSIC) {
                                        if (normalized.kind == MediaKind.AUDIO) {
                                            seenFileIds.add(normalized.id)
                                            musicOnlyItems.add(normalized)
                                            diagnostics[current.rootFolderId]?.let {
                                                diagnostics[current.rootFolderId] = it.copy(fileCount = it.fileCount + 1)
                                            }
                                        }
                                    } else {
                                        seenFileIds.add(normalized.id)
                                        items.add(normalized)
                                        diagnostics[current.rootFolderId]?.let {
                                            diagnostics[current.rootFolderId] = it.copy(fileCount = it.fileCount + 1)
                                        }
                                    }
                                }
                            } catch (e: DriveAuthError) {
                                throw e
                            } catch (_: Exception) {
                                // Skip unreachable shortcut target
                            }
                        }
                        continue
                    }

                    if (mime == FOLDER_MIME) {
                        if (current.depth < 8 && id !in visitedFolders) {
                            diagnostics[current.rootFolderId]?.let {
                                diagnostics[current.rootFolderId] = it.copy(subfolderCount = it.subfolderCount + 1)
                            }
                            queue.add(
                                QueueEntry(
                                    folderId = id,
                                    folderName = name,
                                    relativePath = current.relativePath + name,
                                    rootFolderId = current.rootFolderId,
                                    rootFolderLabel = current.rootFolderLabel,
                                    depth = current.depth + 1,
                                    resourceKey = fileRk,
                                    driveId = file.optString("driveId").takeIf { it.isNotBlank() } ?: current.driveId,
                                    folderRole = current.folderRole,
                                )
                            )
                        }
                        continue
                    }

                    if (id in seenFileIds) continue
                    val normalized = normalizeJsonFile(file, current)
                    if (normalized != null) {
                        if (current.folderRole == FolderRole.MUSIC) {
                            if (normalized.kind == MediaKind.AUDIO) {
                                seenFileIds.add(normalized.id)
                                musicOnlyItems.add(normalized)
                                diagnostics[current.rootFolderId]?.let {
                                    diagnostics[current.rootFolderId] = it.copy(fileCount = it.fileCount + 1)
                                }
                            }
                        } else {
                            seenFileIds.add(normalized.id)
                            items.add(normalized)
                            diagnostics[current.rootFolderId]?.let {
                                diagnostics[current.rootFolderId] = it.copy(fileCount = it.fileCount + 1)
                            }
                        }
                    }
                }
            } catch (e: DriveAuthError) {
                throw e
            } catch (e: Exception) {
                val msg = e.message ?: "Unknown Drive error"
                diagnostics[current.rootFolderId]?.let {
                    if (it.error == null) diagnostics[current.rootFolderId] = it.copy(error = msg)
                }
                warnings.add("Could not read \"${current.folderName}\": $msg")
            }
        }

        onProgress(IndexProgress(foldersScanned, items.size + musicOnlyItems.size, ""))
        return IndexResult(
            items = items,
            musicOnlyItems = musicOnlyItems,
            warnings = warnings,
            foldersScanned = foldersScanned,
            folderDiagnostics = diagnostics.values.toList(),
        )
    }

    private fun normalizeJsonFile(file: JSONObject, ctx: QueueEntry): MediaItem? {
        val id = file.optString("id").takeIf { it.isNotBlank() } ?: return null
        val name = file.optString("name").ifBlank { "Untitled" }
        val mime = file.optString("mimeType")
        val kind = GalleryLogic.normalizeMediaKind(mime, name) ?: return null

        val owners = file.optJSONArray("owners")
        val ownerObj = owners?.optJSONObject(0)
        val ownerEmail = ownerObj?.optString("emailAddress")?.takeIf { it.isNotBlank() }
        val ownerName = ownerObj?.optString("displayName")?.takeIf { it.isNotBlank() }
            ?: ownerEmail?.substringBefore('@')?.takeIf { it.isNotBlank() }
            ?: "Family Member"

        val (memberName, albumName) = GalleryLogic.resolveHierarchyContext(
            relativeFolderNames = ctx.relativePath,
            ownerName = ownerName,
            rootLabel = ctx.rootFolderLabel,
        )

        val createdMs = GalleryLogic.parseIsoTimestampMs(file.optString("createdTime").takeIf { it.isNotBlank() })
            ?: GalleryLogic.parseIsoTimestampMs(file.optString("modifiedTime").takeIf { it.isNotBlank() })
            ?: 0L

        val imgMeta = file.optJSONObject("imageMediaMetadata")
        val vidMeta = file.optJSONObject("videoMediaMetadata")

        val capturedMs = GalleryLogic.parseExifTimestampMs(imgMeta?.optString("time")?.takeIf { it.isNotBlank() })
            ?: createdMs

        val cameraMake = imgMeta?.optString("cameraMake")?.trim()?.takeIf { it.isNotBlank() }
        val cameraModel = imgMeta?.optString("cameraModel")?.trim()?.takeIf { it.isNotBlank() }
        val cameraLabel = listOfNotNull(cameraMake, cameraModel).joinToString(" ").takeIf { it.isNotBlank() }

        val exifSummary = if (imgMeta != null) {
            GalleryLogic.formatExifSummary(
                focalLength = if (imgMeta.has("focalLength")) imgMeta.optDouble("focalLength") else null,
                aperture = if (imgMeta.has("aperture")) imgMeta.optDouble("aperture") else null,
                exposureTime = if (imgMeta.has("exposureTime")) imgMeta.optDouble("exposureTime") else null,
                isoSpeed = if (imgMeta.has("isoSpeed")) imgMeta.optInt("isoSpeed") else null,
            )
        } else null

        val locObj = imgMeta?.optJSONObject("location")
        val location = if (locObj != null && locObj.has("latitude") && locObj.has("longitude")) {
            val lat = locObj.optDouble("latitude")
            val lon = locObj.optDouble("longitude")
            if (lat.isFinite() && lon.isFinite() && (lat != 0.0 || lon != 0.0)) {
                MediaLocation(
                    latitude = lat,
                    longitude = lon,
                    altitude = if (locObj.has("altitude")) locObj.optDouble("altitude").takeIf { it.isFinite() } else null,
                )
            } else null
        } else null

        val sizeBytes = file.optString("size").toLongOrNull()?.takeIf { it > 0L }
        val durationMs = vidMeta?.optString("durationMillis")?.toLongOrNull()?.takeIf { it > 0L }
        val width = when {
            imgMeta != null && imgMeta.has("width") -> imgMeta.optInt("width").takeIf { it > 0 }
            vidMeta != null && vidMeta.has("width") -> vidMeta.optInt("width").takeIf { it > 0 }
            else -> null
        }
        val height = when {
            imgMeta != null && imgMeta.has("height") -> imgMeta.optInt("height").takeIf { it > 0 }
            vidMeta != null && vidMeta.has("height") -> vidMeta.optInt("height").takeIf { it > 0 }
            else -> null
        }

        return MediaItem(
            id = id,
            name = name,
            mimeType = mime,
            kind = kind,
            fileTypeLabel = GalleryLogic.getFileTypeLabel(mime, name, kind),
            createdAtMs = createdMs,
            capturedAtMs = capturedMs,
            memberName = memberName,
            ownerEmail = ownerEmail,
            albumId = ctx.folderId,
            albumName = albumName,
            rootFolderId = ctx.rootFolderId,
            rootFolderLabel = ctx.rootFolderLabel,
            thumbnailLink = file.optString("thumbnailLink").takeIf { it.isNotBlank() },
            webViewLink = file.optString("webViewLink").takeIf { it.isNotBlank() },
            webContentLink = file.optString("webContentLink").takeIf { it.isNotBlank() },
            sizeBytes = sizeBytes,
            width = width,
            height = height,
            durationMillis = durationMs,
            cameraLabel = cameraLabel,
            exifSummary = exifSummary,
            location = location,
            md5Checksum = file.optString("md5Checksum").takeIf { it.isNotBlank() },
            resourceKey = file.optString("resourceKey").takeIf { it.isNotBlank() },
        )
    }

    /**
     * Zero-permission download directly into Android MediaStore (Pictures/Kinsfolk,
     * Movies/Kinsfolk, or Download/Kinsfolk) using the authenticated Drive alt=media endpoint.
     */
    suspend fun downloadToMediaStore(
        context: Context,
        accessToken: String,
        item: MediaItem,
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val requestBuilder = Request.Builder()
                .url(mediaStreamUrl(item.id))
                .header("Authorization", "Bearer $accessToken")
            if (!item.resourceKey.isNullOrBlank()) {
                requestBuilder.header("X-Goog-Drive-Resource-Keys", "${item.id}/${item.resourceKey}")
            }

            httpClient.newCall(requestBuilder.build()).execute().use { response ->
                if (response.code == 401) throw DriveAuthError()
                if (!response.isSuccessful) {
                    throw DriveRequestError("Download failed (${response.code})", response.code)
                }
                val body = response.body ?: throw IOException("Empty download response")
                val safeName = item.name.replace(Regex("[^a-zA-Z0-9._() -]"), "_")
                val mime = item.mimeType.ifBlank { "application/octet-stream" }

                val (collection, relPath) = when (item.kind) {
                    MediaKind.PHOTO -> {
                        val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                        } else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                        uri to "${Environment.DIRECTORY_PICTURES}/Kinsfolk"
                    }
                    MediaKind.VIDEO -> {
                        val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                        } else MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                        uri to "${Environment.DIRECTORY_MOVIES}/Kinsfolk"
                    }
                    else -> {
                        val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            MediaStore.Downloads.EXTERNAL_CONTENT_URI
                        } else MediaStore.Files.getContentUri("external")
                        uri to "${Environment.DIRECTORY_DOWNLOADS}/Kinsfolk"
                    }
                }

                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                }

                val resolver = context.contentResolver
                val destUri = resolver.insert(collection, values)
                    ?: throw IOException("Could not create destination file in MediaStore")

                try {
                    resolver.openOutputStream(destUri)?.use { out ->
                        body.byteStream().use { input -> input.copyTo(out) }
                    } ?: throw IOException("Could not open output stream")

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val complete = ContentValues().apply {
                            put(MediaStore.MediaColumns.IS_PENDING, 0)
                        }
                        resolver.update(destUri, complete, null, null)
                    }
                    Result.success(destUri)
                } catch (e: Exception) {
                    resolver.delete(destUri, null, null)
                    throw e
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

package com.example.data.firebase

import com.example.data.logic.PinCrypto
import com.example.data.model.ConnectedFolder
import com.example.data.model.CustomAlbum
import com.example.data.model.FamilyWorkspaceDoc
import com.example.data.model.MediaFlags
import com.example.data.model.UserProfileDoc
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Metadata-only Firestore repository.
 * NEVER uploads or stores photos/videos—only tiny workspace bookmarks, custom albums,
 * favorites/archive/trash flags, and a salted SHA-256 4-digit Organizer PIN hash.
 */
class WorkspaceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google first.")

    fun observeUserProfile(userId: String): Flow<UserProfileDoc?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { it.toObject(UserProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                unwrapAndLog(error, OperationType.GET, "users/$userId")
                throw error
            }

    fun observeWorkspaces(userId: String): Flow<List<FamilyWorkspaceDoc>> =
        db.collection("workspaces")
            .whereArrayContains("memberUids", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(FamilyWorkspaceDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "workspaces")
                throw error
            }

    fun observeFolders(workspaceId: String): Flow<List<ConnectedFolder>> =
        db.collection("workspaces").document(workspaceId).collection("data").document("folders")
            .snapshots()
            .map { snap -> parseFoldersBucket(snap) }
            .catch { error ->
                unwrapAndLog(error, OperationType.GET, "workspaces/$workspaceId/data/folders")
                throw error
            }

    fun observeAlbums(workspaceId: String): Flow<List<CustomAlbum>> =
        db.collection("workspaces").document(workspaceId).collection("data").document("albums")
            .snapshots()
            .map { snap -> parseAlbumsBucket(snap) }
            .catch { error ->
                unwrapAndLog(error, OperationType.GET, "workspaces/$workspaceId/data/albums")
                throw error
            }

    fun observeFlags(workspaceId: String): Flow<Map<String, MediaFlags>> =
        db.collection("workspaces").document(workspaceId).collection("data").document("flags")
            .snapshots()
            .map { snap -> parseFlagsBucket(snap) }
            .catch { error ->
                unwrapAndLog(error, OperationType.GET, "workspaces/$workspaceId/data/flags")
                throw error
            }

    suspend fun createWorkspace(
        name: String,
        pin: String,
        displayName: String?,
    ): Result<String> {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || cleanName.length > 80) {
            return Result.failure(IllegalArgumentException("Family name must be 1–80 characters."))
        }
        if (pin.length != 4 || !pin.all { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("Organizer PIN must be exactly 4 digits."))
        }
        var path = "workspaces"
        return try {
            val uid = requireUserId()
            val workspaceId = "ws_" + UUID.randomUUID().toString().replace("-", "").take(24)
            val inviteCode = PinCrypto.generateInviteCode(8)
            val salt = PinCrypto.generateSaltHex(16)
            val pinHash = PinCrypto.hashPin(pin, salt)
            path = "workspaces/$workspaceId"

            val batch = db.batch()
            val wsRef = db.collection("workspaces").document(workspaceId)
            batch.set(
                wsRef,
                mapOf(
                    "name" to cleanName,
                    "ownerUid" to uid,
                    "memberUids" to listOf(uid),
                    "inviteCode" to inviteCode,
                    "pinHash" to pinHash,
                    "pinSalt" to salt,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            val inviteRef = db.collection("invites").document(inviteCode)
            batch.set(
                inviteRef,
                mapOf(
                    "workspaceId" to workspaceId,
                    "workspaceName" to cleanName,
                    "ownerUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            listOf("folders", "albums", "flags").forEach { bucket ->
                val bucketRef = wsRef.collection("data").document(bucket)
                batch.set(
                    bucketRef,
                    mapOf(
                        "entries" to emptyMap<String, Any>(),
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()

            saveActiveWorkspace(uid, workspaceId, displayName).getOrThrow()
            Result.success(workspaceId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinWorkspaceByInviteCode(rawCode: String, displayName: String?): Result<String> {
        val code = rawCode.trim().uppercase().replace("-", "")
        if (!Regex("^[A-Z0-9]{6,16}$").matches(code)) {
            return Result.failure(IllegalArgumentException("Enter a valid family invite code (e.g., KF7A9C2E)."))
        }
        var path = "invites/$code"
        return try {
            val uid = requireUserId()
            val inviteSnap = db.collection("invites").document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("Invite code not found. Double-check with your family organizer."))
            }
            val workspaceId = inviteSnap.getString("workspaceId")
                ?: return Result.failure(IllegalStateException("Invite record is missing workspace ID."))

            // Wait: a joining user cannot read workspaces/{id} until added to memberUids;
            // use arrayUnion in a self-join update permitted by firestore.rules Action 2.
            path = "workspaces/$workspaceId"
            db.collection("workspaces").document(workspaceId).update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            saveActiveWorkspace(uid, workspaceId, displayName).getOrThrow()
            Result.success(workspaceId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveActiveWorkspace(
        userId: String,
        workspaceId: String,
        displayName: String?,
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val userRef = db.collection("users").document(uid)
            val existing = userRef.get().await()
            if (existing.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "activeWorkspaceId" to workspaceId,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (!displayName.isNullOrBlank()) {
                    updates["displayName"] = displayName.trim().take(100)
                }
                userRef.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "activeWorkspaceId" to workspaceId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (!displayName.isNullOrBlank()) {
                    payload["displayName"] = displayName.trim().take(100)
                }
                userRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun clearActiveWorkspace(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val userRef = db.collection("users").document(uid)
            val existing = userRef.get().await()
            if (existing.exists()) {
                userRef.update(
                    mapOf(
                        "activeWorkspaceId" to FieldValue.delete(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveWorkspace(
        workspaceId: String,
        fallbackWorkspaceId: String? = null,
        displayName: String? = null,
    ): Result<Unit> {
        val path = "workspaces/$workspaceId"
        return try {
            val uid = requireUserId()
            db.collection("workspaces").document(workspaceId).update(
                mapOf(
                    "memberUids" to FieldValue.arrayRemove(uid),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            if (!fallbackWorkspaceId.isNullOrBlank()) {
                saveActiveWorkspace(uid, fallbackWorkspaceId, displayName).getOrThrow()
            } else {
                clearActiveWorkspace(uid).getOrThrow()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWorkspace(
        workspaceId: String,
        inviteCode: String,
        fallbackWorkspaceId: String? = null,
        displayName: String? = null,
    ): Result<Unit> {
        var path = "workspaces/$workspaceId"
        return try {
            val uid = requireUserId()
            val wsRef = db.collection("workspaces").document(workspaceId)
            // Delete sub-buckets and invite before removing the workspace doc so ownerUid checks succeed.
            val subBatch = db.batch()
            listOf("folders", "albums", "flags").forEach { bucket ->
                subBatch.delete(wsRef.collection("data").document(bucket))
            }
            if (inviteCode.isNotBlank()) {
                subBatch.delete(db.collection("invites").document(inviteCode))
            }
            path = "workspaces/$workspaceId/data"
            subBatch.commit().await()

            path = "workspaces/$workspaceId"
            wsRef.delete().await()

            if (!fallbackWorkspaceId.isNullOrBlank()) {
                saveActiveWorkspace(uid, fallbackWorkspaceId, displayName).getOrThrow()
            } else {
                clearActiveWorkspace(uid).getOrThrow()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOrganizerPin(workspaceId: String, newPin: String): Result<Unit> {
        if (newPin.length != 4 || !newPin.all { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("PIN must be 4 digits."))
        }
        val path = "workspaces/$workspaceId"
        return try {
            requireUserId()
            val salt = PinCrypto.generateSaltHex(16)
            val hash = PinCrypto.hashPin(newPin, salt)
            db.collection("workspaces").document(workspaceId).update(
                mapOf(
                    "pinHash" to hash,
                    "pinSalt" to salt,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveConnectedFolder(workspaceId: String, folder: ConnectedFolder): Result<Unit> {
        val path = "workspaces/$workspaceId/data/folders"
        return try {
            val uid = requireUserId()
            val entry = mutableMapOf<String, Any>(
                "label" to folder.label.trim().ifEmpty { "Shared Folder" }.take(120),
                "addedAtMs" to folder.addedAtMs,
                "addedBy" to uid,
                "folderRole" to folder.folderRole.name,
            )
            if (!folder.resourceKey.isNullOrBlank()) {
                entry["resourceKey"] = folder.resourceKey
            }
            val safeKey = sanitizeMapKey(folder.id)
            updateBucketEntry(workspaceId, "folders", safeKey, entry, uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeConnectedFolder(workspaceId: String, folderId: String): Result<Unit> {
        val path = "workspaces/$workspaceId/data/folders"
        return try {
            val uid = requireUserId()
            val safeKey = sanitizeMapKey(folderId)
            db.collection("workspaces").document(workspaceId)
                .collection("data").document("folders")
                .update(
                    mapOf(
                        "entries.$safeKey" to FieldValue.delete(),
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertAlbum(workspaceId: String, album: CustomAlbum): Result<Unit> {
        val cleanName = album.name.trim()
        if (cleanName.isEmpty() || cleanName.length > 80) {
            return Result.failure(IllegalArgumentException("Album name must be 1–80 characters."))
        }
        val path = "workspaces/$workspaceId/data/albums"
        return try {
            val uid = requireUserId()
            val safeKey = sanitizeMapKey(album.id)
            val entry = mutableMapOf<String, Any>(
                "name" to cleanName,
                "itemIds" to album.itemIds.distinct().take(2000),
                "createdBy" to album.createdBy.ifBlank { uid },
                "updatedAtMs" to System.currentTimeMillis(),
            )
            if (!album.coverItemId.isNullOrBlank()) {
                entry["coverItemId"] = album.coverItemId
            }
            updateBucketEntry(workspaceId, "albums", safeKey, entry, uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAlbum(workspaceId: String, albumId: String): Result<Unit> {
        val path = "workspaces/$workspaceId/data/albums"
        return try {
            val uid = requireUserId()
            val safeKey = sanitizeMapKey(albumId)
            db.collection("workspaces").document(workspaceId)
                .collection("data").document("albums")
                .update(
                    mapOf(
                        "entries.$safeKey" to FieldValue.delete(),
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMediaFlagsBatch(
        workspaceId: String,
        updates: Map<String, MediaFlags>,
    ): Result<Unit> {
        if (updates.isEmpty()) return Result.success(Unit)
        val path = "workspaces/$workspaceId/data/flags"
        return try {
            val uid = requireUserId()
            val payload = mutableMapOf<String, Any>(
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            updates.forEach { (itemId, flag) ->
                val safeKey = sanitizeMapKey(itemId)
                if (!flag.hasAnyContent) {
                    payload["entries.$safeKey"] = FieldValue.delete()
                } else {
                    val map = mutableMapOf<String, Any>(
                        "favorite" to flag.favorite,
                        "archived" to flag.archived,
                        "trashed" to flag.trashed,
                        "updatedBy" to uid,
                    )
                    flag.trashedAtMs?.let { map["trashedAtMs"] = it }
                    val cleanReactions = flag.reactions.filterValues { it > 0 }
                    if (cleanReactions.isNotEmpty()) {
                        map["reactions"] = cleanReactions
                    }
                    flag.note?.trim()?.takeIf { it.isNotEmpty() }?.let {
                        map["note"] = it.take(240)
                        map["noteAuthor"] = (flag.noteAuthor ?: "").take(60)
                        map["noteUpdatedAtMs"] = flag.noteUpdatedAtMs ?: System.currentTimeMillis()
                    }
                    payload["entries.$safeKey"] = map
                }
            }
            val docRef = db.collection("workspaces").document(workspaceId)
                .collection("data").document("flags")
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun updateBucketEntry(
        workspaceId: String,
        bucket: String,
        safeKey: String,
        value: Map<String, Any>,
        uid: String,
    ) {
        val docRef = db.collection("workspaces").document(workspaceId)
            .collection("data").document(bucket)
        docRef.update(
            mapOf(
                "entries.$safeKey" to value,
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    private fun sanitizeMapKey(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")

    private fun parseFoldersBucket(snap: DocumentSnapshot): List<ConnectedFolder> {
        val entries = snap.get("entries") as? Map<*, *> ?: return emptyList()
        return entries.mapNotNull { (key, rawVal) ->
            val id = key as? String ?: return@mapNotNull null
            val map = rawVal as? Map<*, *> ?: return@mapNotNull null
            ConnectedFolder(
                id = id,
                label = (map["label"] as? String).orEmpty().ifBlank { "Shared Folder" },
                addedAtMs = (map["addedAtMs"] as? Number)?.toLong() ?: 0L,
                resourceKey = (map["resourceKey"] as? String)?.takeIf { it.isNotBlank() },
                addedBy = (map["addedBy"] as? String).orEmpty(),
                folderRole = com.example.data.model.FolderRole.fromStored(map["folderRole"] as? String),
            )
        }.sortedBy { it.addedAtMs }
    }

    private fun parseAlbumsBucket(snap: DocumentSnapshot): List<CustomAlbum> {
        val entries = snap.get("entries") as? Map<*, *> ?: return emptyList()
        return entries.mapNotNull { (key, rawVal) ->
            val id = key as? String ?: return@mapNotNull null
            val map = rawVal as? Map<*, *> ?: return@mapNotNull null
            val rawItems = map["itemIds"] as? List<*> ?: emptyList<Any>()
            CustomAlbum(
                id = id,
                name = (map["name"] as? String).orEmpty().ifBlank { "Untitled Album" },
                coverItemId = (map["coverItemId"] as? String)?.takeIf { it.isNotBlank() },
                itemIds = rawItems.mapNotNull { it as? String },
                createdBy = (map["createdBy"] as? String).orEmpty(),
                updatedAtMs = (map["updatedAtMs"] as? Number)?.toLong() ?: 0L,
            )
        }.sortedByDescending { it.updatedAtMs }
    }

    private fun parseFlagsBucket(snap: DocumentSnapshot): Map<String, MediaFlags> {
        val entries = snap.get("entries") as? Map<*, *> ?: return emptyMap()
        val result = HashMap<String, MediaFlags>(entries.size)
        entries.forEach { (key, rawVal) ->
            val id = key as? String ?: return@forEach
            val map = rawVal as? Map<*, *> ?: return@forEach
            val rawReactions = map["reactions"] as? Map<*, *>
            val parsedReactions = rawReactions?.mapNotNull { (rk, rv) ->
                val emoji = rk as? String ?: return@mapNotNull null
                val count = (rv as? Number)?.toInt() ?: return@mapNotNull null
                if (count > 0) emoji to count else null
            }?.toMap().orEmpty()
            result[id] = MediaFlags(
                favorite = (map["favorite"] as? Boolean) ?: false,
                archived = (map["archived"] as? Boolean) ?: false,
                trashed = (map["trashed"] as? Boolean) ?: false,
                trashedAtMs = (map["trashedAtMs"] as? Number)?.toLong(),
                updatedBy = (map["updatedBy"] as? String).orEmpty(),
                reactions = parsedReactions,
                note = (map["note"] as? String)?.takeIf { it.isNotBlank() },
                noteAuthor = (map["noteAuthor"] as? String)?.takeIf { it.isNotBlank() },
                noteUpdatedAtMs = (map["noteUpdatedAtMs"] as? Number)?.toLong(),
            )
        }
        return result
    }

    private fun unwrapAndLog(error: Throwable, op: OperationType, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val uid = auth.currentUser?.uid
        if (uid != null) {
            handleFirestoreError(firestoreError ?: error, op, path)
        }
    }
}

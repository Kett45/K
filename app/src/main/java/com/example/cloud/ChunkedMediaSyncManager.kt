package com.example.cloud

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.data.AdatyDatabase
import com.example.data.DayPhotoEntity
import com.example.data.MediaCloudStatus
import com.example.data.SyncEntityType
import com.example.data.SyncMetadataEntity
import com.example.data.VoiceNoteEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlin.math.ceil

/**
 * Splits audio notes and photos into exact 512 KiB raw Blob chunks stored inside
 * Cloud Firestore (`/users/{uid}/mediaFiles/{syncId}/chunks/{chunkIndex}`) and
 * reassembles them safely with SHA-256 verification into local files.
 */
class ChunkedMediaSyncManager(
    private val context: Context,
    private val db: FirebaseFirestore,
    private val room: AdatyDatabase
) {
    companion object {
        const val CHUNK_SIZE_BYTES = 524_288 // 512 KiB exact
        const val MAX_FILE_BYTES = 15L * 1024L * 1024L // 15 MiB safety cap
        const val MAX_CHUNKS = 32
        private const val TAG = "ChunkedMediaSync"
        private const val MAX_CHUNK_RETRIES = 3

        fun sha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            val sb = StringBuilder(digest.size * 2)
            for (b in digest) {
                val hex = (b.toInt() and 0xFF).toString(16)
                if (hex.length == 1) sb.append('0')
                sb.append(hex)
            }
            return sb.toString()
        }

        fun sha256Hex(file: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            val buf = ByteArray(64 * 1024)
            FileInputStream(file).use { input ->
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    md.update(buf, 0, read)
                }
            }
            val digest = md.digest()
            val sb = StringBuilder(digest.size * 2)
            for (b in digest) {
                val hex = (b.toInt() and 0xFF).toString(16)
                if (hex.length == 1) sb.append('0')
                sb.append(hex)
            }
            return sb.toString()
        }

        fun isOnUnmeteredOrWifi(context: Context): Boolean {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val net = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        }

        fun sanitizeFileName(raw: String, fallback: String): String {
            val base = raw.substringAfterLast('/').substringAfterLast('\\')
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .take(120)
            return base.ifBlank { fallback }
        }
    }

    private fun requireUid(): String =
        Firebase.auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google for media sync")

    private fun stagingDir(): File =
        File(context.cacheDir, "sync_tmp").apply { mkdirs() }

    private fun targetDir(mediaType: String): File =
        when (mediaType) {
            SyncEntityType.VOICE_NOTE -> File(context.filesDir, "voice_notes").apply { mkdirs() }
            else -> File(context.filesDir, "day_photos").apply { mkdirs() }
        }

    private fun mediaRef(uid: String, syncId: String) =
        db.collection(AdatyFirestore.COLLECTION_USERS)
            .document(uid)
            .collection(AdatyFirestore.COLLECTION_MEDIA_FILES)
            .document(syncId)

    /**
     * Uploads a local voice note or photo in 512 KiB Blob chunks.
     * Writes parent manifest as UPLOADING -> uploads all chunks with retry -> flips manifest to READY.
     */
    suspend fun uploadMedia(
        meta: SyncMetadataEntity,
        file: File,
        date: String,
        title: String,
        durationMs: Long,
        mimeType: String,
        wifiOnly: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        var docPath = "users/unknown/mediaFiles/${meta.syncId}"
        try {
            val uid = requireUid()
            docPath = mediaRef(uid, meta.syncId).path

            if (!file.exists() || !file.isFile) {
                return@withContext Result.failure(IllegalStateException("Local media file missing"))
            }
            if (wifiOnly && !isOnUnmeteredOrWifi(context)) {
                return@withContext Result.success(Unit) // Defer silently until Wi-Fi
            }

            val totalBytes = file.length()
            if (totalBytes <= 0L) {
                return@withContext Result.failure(IllegalStateException("Local media file is empty"))
            }
            if (totalBytes > MAX_FILE_BYTES) {
                room.syncMetadataDao().upsert(
                    meta.copy(
                        cloudStatus = MediaCloudStatus.TOO_LARGE.name,
                        remoteTotalBytes = totalBytes,
                        lastError = "File exceeds 15 MiB limit"
                    )
                )
                return@withContext Result.failure(IllegalStateException("File exceeds 15 MiB limit"))
            }

            val totalChunks = ceil(totalBytes.toDouble() / CHUNK_SIZE_BYTES.toDouble()).toInt()
            if (totalChunks > MAX_CHUNKS) {
                room.syncMetadataDao().upsert(
                    meta.copy(
                        cloudStatus = MediaCloudStatus.TOO_LARGE.name,
                        remoteTotalBytes = totalBytes,
                        lastError = "Chunk count exceeds limit"
                    )
                )
                return@withContext Result.failure(IllegalStateException("Too many chunks"))
            }

            val fullSha = sha256Hex(file)
            val safeFileName = sanitizeFileName(
                file.name,
                if (meta.entityType == SyncEntityType.VOICE_NOTE) "${meta.syncId}.m4a" else "${meta.syncId}.jpg"
            )
            val safeTitle = title.take(200)
            val safeMime = mimeType.take(80).ifBlank {
                if (meta.entityType == SyncEntityType.VOICE_NOTE) "audio/mp4" else "image/jpeg"
            }
            val safeDate = date.take(20).ifBlank { "1970-01-01" }

            // Mark local status UPLOADING
            room.syncMetadataDao().upsert(
                meta.copy(
                    cloudStatus = MediaCloudStatus.UPLOADING.name,
                    progressCurrent = 0,
                    progressTotal = totalChunks,
                    remoteSha256 = fullSha,
                    remoteTotalBytes = totalBytes,
                    remoteFileName = safeFileName,
                    remoteMimeType = safeMime,
                    lastError = null
                )
            )

            val doc = mediaRef(uid, meta.syncId)
            val existingSnap = doc.get().await()
            val manifestMap = mutableMapOf<String, Any>(
                "userId" to uid,
                "mediaType" to meta.entityType,
                "date" to safeDate,
                "title" to safeTitle,
                "fileName" to safeFileName,
                "mimeType" to safeMime,
                "durationMs" to durationMs.coerceAtLeast(0L),
                "totalBytes" to totalBytes,
                "chunkSizeBytes" to CHUNK_SIZE_BYTES,
                "totalChunks" to totalChunks,
                "sha256" to fullSha,
                "uploadStatus" to "UPLOADING",
                "updatedAtMs" to meta.updatedAtMs.coerceAtLeast(0L),
                "deleted" to false,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!existingSnap.exists()) {
                manifestMap["createdAt"] = FieldValue.serverTimestamp()
                doc.set(manifestMap).await()
            } else {
                // Preserve immutable fields (userId, mediaType, createdAt)
                manifestMap.remove("userId")
                manifestMap.remove("mediaType")
                doc.update(manifestMap).await()
            }

            // Stream file in exact 512 KiB chunks with per-chunk retry
            FileInputStream(file).use { input ->
                val buffer = ByteArray(CHUNK_SIZE_BYTES)
                var chunkIndex = 0
                while (true) {
                    var filled = 0
                    while (filled < CHUNK_SIZE_BYTES) {
                        val r = input.read(buffer, filled, CHUNK_SIZE_BYTES - filled)
                        if (r <= 0) break
                        filled += r
                    }
                    if (filled <= 0) break

                    val chunkBytes = if (filled == CHUNK_SIZE_BYTES) buffer.copyOf() else buffer.copyOf(filled)
                    val chunkHash = sha256Hex(chunkBytes)
                    val chunkDoc = doc.collection(AdatyFirestore.COLLECTION_CHUNKS)
                        .document(chunkIndex.toString())

                    uploadChunkWithRetry(uid, meta.syncId, chunkIndex, chunkBytes, chunkHash, chunkDoc)

                    chunkIndex++
                    room.syncMetadataDao().upsert(
                        meta.copy(
                            cloudStatus = MediaCloudStatus.UPLOADING.name,
                            progressCurrent = chunkIndex,
                            progressTotal = totalChunks,
                            remoteSha256 = fullSha,
                            remoteTotalBytes = totalBytes,
                            remoteFileName = safeFileName,
                            remoteMimeType = safeMime,
                            lastError = null
                        )
                    )
                }
            }

            // Flip parent manifest to READY atomically once all chunks succeeded
            doc.update(
                mapOf(
                    "uploadStatus" to "READY",
                    "updatedAtMs" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            room.syncMetadataDao().upsert(
                meta.copy(
                    cloudStatus = MediaCloudStatus.SYNCED.name,
                    progressCurrent = totalChunks,
                    progressTotal = totalChunks,
                    remoteSha256 = fullSha,
                    remoteTotalBytes = totalBytes,
                    remoteFileName = safeFileName,
                    remoteMimeType = safeMime,
                    lastError = null
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            runCatching {
                room.syncMetadataDao().upsert(
                    meta.copy(
                        cloudStatus = MediaCloudStatus.ERROR.name,
                        lastError = e.localizedMessage ?: "Upload failed"
                    )
                )
            }
            Result.failure(e)
        }
    }

    private suspend fun uploadChunkWithRetry(
        uid: String,
        mediaId: String,
        chunkIndex: Int,
        chunkBytes: ByteArray,
        chunkSha: String,
        chunkRef: com.google.firebase.firestore.DocumentReference
    ) {
        var lastError: Exception? = null
        repeat(MAX_CHUNK_RETRIES) { attempt ->
            try {
                val payload = mapOf(
                    "userId" to uid,
                    "mediaId" to mediaId,
                    "chunkIndex" to chunkIndex,
                    "byteLength" to chunkBytes.size.toLong(),
                    "chunkSha256" to chunkSha,
                    "payload" to Blob.fromBytes(chunkBytes),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                chunkRef.set(payload).await()
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "Chunk $chunkIndex upload attempt ${attempt + 1} failed: ${e.message}")
                if (attempt < MAX_CHUNK_RETRIES - 1) {
                    delay(400L * (attempt + 1))
                }
            }
        }
        throw lastError ?: IllegalStateException("Failed to upload chunk $chunkIndex")
    }

    /**
     * Downloads all chunks for a READY media manifest into a temporary `.part` staging file,
     * verifies per-chunk SHA-256, totalBytes, and full-file SHA-256, then atomically moves it
     * to the app's media directory and updates the Room entity path.
     */
    suspend fun downloadMedia(
        meta: SyncMetadataEntity,
        date: String,
        title: String,
        durationMs: Long,
        totalChunks: Int,
        expectedBytes: Long,
        expectedSha256: String,
        fileName: String,
        mimeType: String,
        forceCellular: Boolean = false,
        wifiOnly: Boolean = true
    ): Result<File> = withContext(Dispatchers.IO) {
        val partFile = File(stagingDir(), "${meta.syncId}.part")
        var docPath = "users/unknown/mediaFiles/${meta.syncId}"
        try {
            val uid = requireUid()
            val doc = mediaRef(uid, meta.syncId)
            docPath = doc.path

            if (!forceCellular && wifiOnly && !isOnUnmeteredOrWifi(context)) {
                return@withContext Result.failure(IllegalStateException("Waiting for Wi-Fi"))
            }
            if (totalChunks <= 0 || totalChunks > MAX_CHUNKS || expectedBytes <= 0L) {
                return@withContext Result.failure(IllegalStateException("Invalid media manifest"))
            }

            room.syncMetadataDao().upsert(
                meta.copy(
                    cloudStatus = MediaCloudStatus.DOWNLOADING.name,
                    progressCurrent = 0,
                    progressTotal = totalChunks,
                    remoteSha256 = expectedSha256,
                    remoteTotalBytes = expectedBytes,
                    remoteFileName = fileName,
                    remoteMimeType = mimeType,
                    lastError = null
                )
            )

            if (partFile.exists()) partFile.delete()

            BufferedOutputStream(FileOutputStream(partFile), 64 * 1024).use { output ->
                for (i in 0 until totalChunks) {
                    val chunkSnap = doc.collection(AdatyFirestore.COLLECTION_CHUNKS)
                        .document(i.toString())
                        .get()
                        .await()
                    if (!chunkSnap.exists()) {
                        throw IllegalStateException("Missing chunk $i for ${meta.syncId}")
                    }
                    val blob = chunkSnap.getBlob("payload")
                        ?: throw IllegalStateException("Chunk $i payload missing")
                    val bytes = blob.toBytes()
                    val expectedChunkSha = chunkSnap.getString("chunkSha256").orEmpty()
                    if (expectedChunkSha.isNotBlank() && sha256Hex(bytes) != expectedChunkSha) {
                        throw IllegalStateException("Chunk $i checksum mismatch")
                    }
                    output.write(bytes)

                    room.syncMetadataDao().upsert(
                        meta.copy(
                            cloudStatus = MediaCloudStatus.DOWNLOADING.name,
                            progressCurrent = i + 1,
                            progressTotal = totalChunks,
                            remoteSha256 = expectedSha256,
                            remoteTotalBytes = expectedBytes,
                            remoteFileName = fileName,
                            remoteMimeType = mimeType,
                            lastError = null
                        )
                    )
                }
                output.flush()
            }

            // Full-file integrity verification before committing
            if (partFile.length() != expectedBytes) {
                partFile.delete()
                throw IllegalStateException("Size mismatch: expected $expectedBytes, got ${partFile.length()}")
            }
            val actualSha = sha256Hex(partFile)
            if (expectedSha256.isNotBlank() && actualSha != expectedSha256) {
                partFile.delete()
                throw IllegalStateException("SHA-256 verification failed")
            }

            val destDir = targetDir(meta.entityType)
            val safeName = sanitizeFileName(
                fileName,
                if (meta.entityType == SyncEntityType.VOICE_NOTE) "${meta.syncId}.m4a" else "${meta.syncId}.jpg"
            )
            val finalFile = File(destDir, safeName)
            if (finalFile.exists()) finalFile.delete()
            val moved = partFile.renameTo(finalFile)
            if (!moved) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }

            // Update Room entity filePath
            val localId = meta.localKey.toLongOrNull()
            if (meta.entityType == SyncEntityType.VOICE_NOTE) {
                val existing = localId?.let { id -> room.voiceNoteDao().getAll().firstOrNull { it.id == id } }
                if (existing != null) {
                    room.voiceNoteDao().update(existing.copy(filePath = finalFile.absolutePath, title = title))
                } else {
                    val insertedId = room.voiceNoteDao().insert(
                        VoiceNoteEntity(
                            date = date,
                            title = title,
                            filePath = finalFile.absolutePath,
                            durationMs = durationMs,
                            createdAt = meta.updatedAtMs
                        )
                    )
                    room.syncMetadataDao().deleteBySyncId(meta.syncId)
                    room.syncMetadataDao().upsert(
                        meta.copy(
                            localKey = insertedId.toString(),
                            cloudStatus = MediaCloudStatus.SYNCED.name,
                            progressCurrent = totalChunks,
                            progressTotal = totalChunks,
                            lastError = null
                        )
                    )
                    return@withContext Result.success(finalFile)
                }
            } else {
                val existing = localId?.let { id -> room.dayPhotoDao().getAll().firstOrNull { it.id == id } }
                if (existing != null) {
                    room.dayPhotoDao().update(existing.copy(filePath = finalFile.absolutePath, title = title))
                } else {
                    val insertedId = room.dayPhotoDao().insert(
                        DayPhotoEntity(
                            date = date,
                            title = title,
                            filePath = finalFile.absolutePath,
                            createdAt = meta.updatedAtMs
                        )
                    )
                    room.syncMetadataDao().deleteBySyncId(meta.syncId)
                    room.syncMetadataDao().upsert(
                        meta.copy(
                            localKey = insertedId.toString(),
                            cloudStatus = MediaCloudStatus.SYNCED.name,
                            progressCurrent = totalChunks,
                            progressTotal = totalChunks,
                            lastError = null
                        )
                    )
                    return@withContext Result.success(finalFile)
                }
            }

            room.syncMetadataDao().upsert(
                meta.copy(
                    cloudStatus = MediaCloudStatus.SYNCED.name,
                    progressCurrent = totalChunks,
                    progressTotal = totalChunks,
                    lastError = null
                )
            )
            Result.success(finalFile)
        } catch (e: CancellationException) {
            partFile.delete()
            throw e
        } catch (e: Exception) {
            partFile.delete()
            handleFirestoreError(e, OperationType.GET, docPath)
            runCatching {
                room.syncMetadataDao().upsert(
                    meta.copy(
                        cloudStatus = MediaCloudStatus.ERROR.name,
                        lastError = e.localizedMessage ?: "Download failed"
                    )
                )
            }
            Result.failure(e)
        }
    }

    /**
     * Marks the parent media manifest deleted and deletes all chunk documents to save quota.
     */
    suspend fun deleteRemoteMedia(syncId: String): Result<Unit> = withContext(Dispatchers.IO) {
        var docPath = "users/unknown/mediaFiles/$syncId"
        try {
            val uid = requireUid()
            val doc = mediaRef(uid, syncId)
            docPath = doc.path
            val snap = doc.get().await()
            if (snap.exists()) {
                doc.update(
                    mapOf(
                        "deleted" to true,
                        "updatedAtMs" to System.currentTimeMillis(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                val chunksSnap = doc.collection(AdatyFirestore.COLLECTION_CHUNKS).get().await()
                if (!chunksSnap.isEmpty) {
                    val batch = db.batch()
                    chunksSnap.documents.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Updates just the title/date of an existing remote media manifest (used when renaming a voice note).
     */
    suspend fun updateRemoteMediaTitle(syncId: String, newTitle: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            var docPath = "users/unknown/mediaFiles/$syncId"
            try {
                val uid = requireUid()
                val doc = mediaRef(uid, syncId)
                docPath = doc.path
                val snap = doc.get().await()
                if (snap.exists()) {
                    doc.update(
                        mapOf(
                            "title" to newTitle.take(200),
                            "updatedAtMs" to System.currentTimeMillis(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, docPath)
                Result.failure(e)
            }
        }
}

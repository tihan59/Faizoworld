package com.example.data.media

import android.content.Context
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val STORAGE_TAG = "ChatStorageHelper"
private const val STORAGE_TIMEOUT_MS = 8_000L
private const val FILE_STORAGE_TIMEOUT_MS = 45_000L
const val MAX_STORAGE_FILE_BYTES = 25L * 1024L * 1024L

/**
 * Firebase Storage upload helper ready for Blaze-enabled projects.
 * - Images, avatars, and voice notes fall back cleanly to compressed Base64 strings
 *   if Firebase Storage bucket is unprovisioned on the current Spark plan.
 * - Large files (videos & PDFs/documents) stream directly to Firebase Storage and
 *   return a clear actionable error when Storage is not enabled.
 * - Attaches custom `ownerUid` metadata on all uploads for strict storage.rules ownership checks.
 */
object ChatStorageHelper {
    private fun currentOwnerUid(): String? =
        Firebase.auth.currentUser?.uid?.trim()?.takeIf { it.isNotBlank() }

    suspend fun uploadImageOrFallback(
        path: String,
        compressedBase64: String,
    ): String {
        return uploadBase64OrFallback(
            path = path,
            compressedBase64 = compressedBase64,
            contentType = "image/jpeg",
        )
    }

    suspend fun uploadVoiceOrFallback(
        path: String,
        base64Audio: String,
    ): String {
        return uploadBase64OrFallback(
            path = path,
            compressedBase64 = base64Audio,
            contentType = "audio/mp4",
        )
    }

    private suspend fun uploadBase64OrFallback(
        path: String,
        compressedBase64: String,
        contentType: String,
    ): String {
        return try {
            val ownerUid = currentOwnerUid() ?: return compressedBase64
            val bytes = Base64.decode(compressedBase64, Base64.DEFAULT)
            if (bytes.isEmpty()) return compressedBase64
            withTimeout(STORAGE_TIMEOUT_MS) {
                val ref = Firebase.storage.reference.child(path)
                val metadata = StorageMetadata.Builder()
                    .setContentType(contentType)
                    .setCustomMetadata("ownerUid", ownerUid)
                    .build()
                ref.putBytes(bytes, metadata).await()
                val downloadUrl = ref.downloadUrl.await().toString()
                if (downloadUrl.isNotBlank() && downloadUrl.length <= 500_000) {
                    downloadUrl
                } else {
                    compressedBase64
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(STORAGE_TAG, "Firebase Storage unavailable; using Base64 fallback: ${e.message}")
            compressedBase64
        }
    }

    suspend fun uploadAvatarOrFallback(
        ownerId: String,
        compressedAvatarBase64: String,
    ): String {
        val safeId = ownerId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(80).ifBlank { "avatar" }
        val path = "avatars/${safeId}_${System.currentTimeMillis()}.jpg"
        return uploadImageOrFallback(path = path, compressedBase64 = compressedAvatarBase64)
            .let { result ->
                if (result.length <= 120_000) result else compressedAvatarBase64
            }
    }

    suspend fun uploadUriFile(
        context: Context,
        uri: Uri,
        path: String,
        contentType: String,
        maxBytes: Long = MAX_STORAGE_FILE_BYTES,
        onProgress: (Float) -> Unit = {},
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val ownerUid = currentOwnerUid()
                ?: return@withContext Result.failure(IllegalStateException("Sign in before uploading files."))
            val resolver = context.applicationContext.contentResolver
            val metaSize = resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
            if (metaSize > maxBytes) {
                return@withContext Result.failure(
                    IllegalArgumentException("File size must be 25 MB or smaller.")
                )
            }
            onProgress(0.05f)
            val stream = resolver.openInputStream(uri)
                ?: return@withContext Result.failure(IllegalArgumentException("Unable to read selected file."))
            stream.use { input ->
                withTimeout(FILE_STORAGE_TIMEOUT_MS) {
                    val ref = Firebase.storage.reference.child(path)
                    val metadata = StorageMetadata.Builder()
                        .setContentType(contentType.ifBlank { "application/octet-stream" })
                        .setCustomMetadata("ownerUid", ownerUid)
                        .build()
                    val task = ref.putStream(input, metadata)
                    task.addOnProgressListener { snap ->
                        val total = snap.totalByteCount
                        if (total > 0L) {
                            val pct = (snap.bytesTransferred.toFloat() / total.toFloat()).coerceIn(0.05f, 0.96f)
                            onProgress(pct)
                        }
                    }
                    task.await()
                    onProgress(0.98f)
                    val downloadUrl = ref.downloadUrl.await().toString()
                    if (downloadUrl.isBlank()) {
                        throw IllegalStateException("Storage upload did not return a download link.")
                    }
                    onProgress(1f)
                    Result.success(downloadUrl)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(STORAGE_TAG, "Large media upload failed", e)
            val msg = e.message.orEmpty()
            val friendly = when {
                msg.contains("25 MB", ignoreCase = true) -> msg
                msg.contains("bucket", ignoreCase = true) ||
                    msg.contains("404", ignoreCase = true) ||
                    msg.contains("Object does not exist", ignoreCase = true) ||
                    msg.contains("not authorized", ignoreCase = true) ||
                    msg.contains("Storage", ignoreCase = true) ->
                    "Firebase Storage bucket is not active yet. Enable Storage & deploy storage.rules on Firebase Blaze to send videos/files."
                else -> e.localizedMessage ?: "Failed to upload file to Firebase Storage."
            }
            Result.failure(IllegalStateException(friendly, e))
        }
    }

    suspend fun deleteUrlIfStorage(urlOrData: String?) {
        val clean = urlOrData?.trim().orEmpty()
        if (clean.isBlank()) return
        val looksLikeFirebaseStorage = clean.startsWith("gs://") ||
            ((clean.startsWith("https://") || clean.startsWith("http://")) &&
                (clean.contains("firebasestorage.googleapis.com") ||
                    clean.contains("storage.googleapis.com") ||
                    clean.contains(".firebasestorage.app")))
        if (!looksLikeFirebaseStorage) return
        try {
            withTimeout(STORAGE_TIMEOUT_MS) {
                Firebase.storage.getReferenceFromUrl(clean).delete().await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(STORAGE_TAG, "Storage object cleanup skipped: ${e.message}")
        }
    }
}

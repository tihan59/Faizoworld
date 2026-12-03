package com.example.data.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL

enum class DeviceMediaKind(val defaultMime: String, val defaultExt: String) {
    IMAGE("image/jpeg", "jpg"),
    VIDEO("video/mp4", "mp4"),
    DOCUMENT("application/pdf", "pdf"),
    VOICE("audio/mp4", "m4a"),
}

sealed interface DeviceSaveOutcome {
    data object SavedToMediaStore : DeviceSaveOutcome
    data class ExportViaChooser(val shareUri: Uri, val mimeType: String, val fileName: String) : DeviceSaveOutcome
}

/**
 * Zero-permission device media exporter & sharer compliant with Google Play Storage policies.
 * - On Android 10+ (API 29+): writes directly into MediaStore (Pictures / Movies / Downloads / Music)
 *   with zero storage permissions.
 * - On API 24-28: writes to private app cache and shares via FileProvider URI without
 *   requesting WRITE_EXTERNAL_STORAGE.
 */
object MediaDeviceSaver {

    suspend fun saveMediaToDevice(
        context: Context,
        mediaData: String,
        kind: DeviceMediaKind,
        preferredFileName: String? = null,
    ): Result<DeviceSaveOutcome> = withContext(Dispatchers.IO) {
        try {
            val safeName = buildSafeFileName(preferredFileName, kind)
            val mimeType = inferMimeType(safeName, kind)
            val appContext = context.applicationContext

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val (collection, relativePath) = when (kind) {
                    DeviceMediaKind.IMAGE -> MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) to
                        "${Environment.DIRECTORY_PICTURES}/FaizoWorld"
                    DeviceMediaKind.VIDEO -> MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) to
                        "${Environment.DIRECTORY_MOVIES}/FaizoWorld"
                    DeviceMediaKind.VOICE -> MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) to
                        "${Environment.DIRECTORY_MUSIC}/FaizoWorld"
                    DeviceMediaKind.DOCUMENT -> MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) to
                        "${Environment.DIRECTORY_DOWNLOADS}/FaizoWorld"
                }

                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }

                val resolver = appContext.contentResolver
                val destUri = resolver.insert(collection, values)
                    ?: throw IllegalStateException("Could not create MediaStore entry.")

                try {
                    resolver.openOutputStream(destUri)?.use { out ->
                        writeMediaDataToStream(mediaData, out)
                    } ?: throw IllegalStateException("Could not open MediaStore output stream.")

                    val finalizeValues = ContentValues().apply {
                        put(MediaStore.MediaColumns.IS_PENDING, 0)
                    }
                    resolver.update(destUri, finalizeValues, null, null)
                } catch (e: Exception) {
                    runCatching { resolver.delete(destUri, null, null) }
                    throw e
                }
                Result.success(DeviceSaveOutcome.SavedToMediaStore)
            } else {
                val shareUri = writeToCacheFileProviderUri(appContext, mediaData, safeName)
                Result.success(DeviceSaveOutcome.ExportViaChooser(shareUri, mimeType, safeName))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun prepareShareUri(
        context: Context,
        mediaData: String,
        kind: DeviceMediaKind,
        preferredFileName: String? = null,
    ): Result<Triple<Uri, String, String>> = withContext(Dispatchers.IO) {
        try {
            val safeName = buildSafeFileName(preferredFileName, kind)
            val mimeType = inferMimeType(safeName, kind)
            val uri = writeToCacheFileProviderUri(context.applicationContext, mediaData, safeName)
            Result.success(Triple(uri, mimeType, safeName))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun launchShareIntent(
        context: Context,
        shareUri: Uri,
        mimeType: String,
        title: String,
    ) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    suspend fun saveRawBytesToDevice(
        context: Context,
        bytes: ByteArray,
        mimeType: String,
        fileName: String,
    ): Result<DeviceSaveOutcome> = withContext(Dispatchers.IO) {
        try {
            if (bytes.isEmpty()) throw IllegalArgumentException("Backup payload is empty.")
            val safeName = sanitizeRawFileName(fileName)
            val appContext = context.applicationContext

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/FaizoWorld")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val resolver = appContext.contentResolver
                val destUri = resolver.insert(collection, values)
                    ?: throw IllegalStateException("Could not create MediaStore Downloads entry.")
                try {
                    resolver.openOutputStream(destUri)?.use { out ->
                        out.write(bytes)
                    } ?: throw IllegalStateException("Could not open MediaStore output stream.")
                    val finalizeValues = ContentValues().apply {
                        put(MediaStore.MediaColumns.IS_PENDING, 0)
                    }
                    resolver.update(destUri, finalizeValues, null, null)
                } catch (e: Exception) {
                    runCatching { resolver.delete(destUri, null, null) }
                    throw e
                }
                Result.success(DeviceSaveOutcome.SavedToMediaStore)
            } else {
                val shareUri = writeRawBytesToCacheUri(appContext, bytes, safeName)
                Result.success(DeviceSaveOutcome.ExportViaChooser(shareUri, mimeType, safeName))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun prepareShareRawBytesUri(
        context: Context,
        bytes: ByteArray,
        mimeType: String,
        fileName: String,
    ): Result<Triple<Uri, String, String>> = withContext(Dispatchers.IO) {
        try {
            if (bytes.isEmpty()) throw IllegalArgumentException("Backup payload is empty.")
            val safeName = sanitizeRawFileName(fileName)
            val uri = writeRawBytesToCacheUri(context.applicationContext, bytes, safeName)
            Result.success(Triple(uri, mimeType, safeName))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun writeRawBytesToCacheUri(
        appContext: Context,
        bytes: ByteArray,
        safeName: String,
    ): Uri {
        val dir = File(appContext.cacheDir, "shared_media").apply { mkdirs() }
        val cutoff = System.currentTimeMillis() - 12 * 3600_000L
        dir.listFiles()?.forEach { old ->
            if (old.lastModified() < cutoff) old.delete()
        }
        val outFile = File(dir, "${System.currentTimeMillis()}_$safeName")
        outFile.writeBytes(bytes)
        return FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            outFile,
        )
    }

    private fun sanitizeRawFileName(name: String): String {
        val cleaned = name.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80)
        return cleaned.ifBlank { "faizo_backup_${System.currentTimeMillis()}.txt" }
    }

    private fun writeToCacheFileProviderUri(
        appContext: Context,
        mediaData: String,
        safeName: String,
    ): Uri {
        val dir = File(appContext.cacheDir, "shared_media").apply { mkdirs() }
        // Clean stale exports older than 12 hours to avoid cache bloat
        val cutoff = System.currentTimeMillis() - 12 * 3600_000L
        dir.listFiles()?.forEach { old ->
            if (old.lastModified() < cutoff) old.delete()
        }
        val outFile = File(dir, "${System.currentTimeMillis()}_$safeName")
        outFile.outputStream().use { out ->
            writeMediaDataToStream(mediaData, out)
        }
        return FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            outFile,
        )
    }

    private fun writeMediaDataToStream(mediaData: String, out: OutputStream) {
        if (ChatImageCodec.isRemoteUrl(mediaData)) {
            val conn = (URL(mediaData).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
            }
            try {
                if (conn.responseCode !in 200..299) {
                    throw IllegalStateException("HTTP ${conn.responseCode}")
                }
                conn.inputStream.use { input: InputStream ->
                    input.copyTo(out)
                }
            } finally {
                conn.disconnect()
            }
        } else {
            val cleanBase64 = mediaData.substringAfter("base64,", mediaData)
            val bytes = Base64.decode(cleanBase64, Base64.DEFAULT)
            if (bytes.isEmpty()) {
                throw IllegalArgumentException("Empty media payload.")
            }
            out.write(bytes)
        }
    }

    private fun buildSafeFileName(preferred: String?, kind: DeviceMediaKind): String {
        val cleaned = preferred.orEmpty()
            .trim()
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .take(80)
        if (cleaned.isBlank()) {
            return "faizo_${System.currentTimeMillis()}.${kind.defaultExt}"
        }
        return if (cleaned.contains('.')) cleaned else "$cleaned.${kind.defaultExt}"
    }

    private fun inferMimeType(fileName: String, kind: DeviceMediaKind): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "mp4" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "pdf" -> "application/pdf"
            "m4a" -> "audio/mp4"
            "mp3" -> "audio/mpeg"
            else -> kind.defaultMime
        }
    }
}

package com.example.data.media

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.data.model.MessageType
import com.example.data.model.PendingMediaUpload
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private const val STORE_TAG = "PendingUploadsStore"

class PendingUploadsStore(context: Context) {
    private val appContext = context.applicationContext
    private val rootDir = File(appContext.filesDir, "pending_uploads")
    private val blobsDir = File(rootDir, "blobs")
    private val ioLock = Any()

    private fun queueFileFor(userId: String, conversationId: String): File {
        val safeUid = userId.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(64).ifBlank { "anon" }
        val safeConv = conversationId.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80).ifBlank { "conv" }
        return File(rootDir, "queue_${safeUid}_${safeConv}.json")
    }

    fun prepareItemForPersistence(item: PendingMediaUpload): PendingMediaUpload {
        var nextUriString = item.uriString
        if (!nextUriString.isNullOrBlank()) {
            val parsed = runCatching { Uri.parse(nextUriString) }.getOrNull()
            if (parsed != null && parsed.scheme == ContentResolver.SCHEME_CONTENT) {
                val safeName = item.displayName
                    .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    .take(64)
                    .ifBlank { "media.bin" }
                synchronized(ioLock) {
                    blobsDir.mkdirs()
                    val destFile = File(blobsDir, "${item.localId}__$safeName")
                    val copied = runCatching {
                        appContext.contentResolver.openInputStream(parsed)?.use { input ->
                            destFile.outputStream().use { output ->
                                input.copyTo(output)
                            }
                            true
                        } ?: false
                    }.getOrDefault(false)
                    if (copied && destFile.exists() && destFile.length() > 0L) {
                        nextUriString = Uri.fromFile(destFile).toString()
                    }
                }
            }
        }
        return if (nextUriString == item.uriString) item else item.copy(uriString = nextUriString)
    }

    fun load(userId: String, conversationId: String): List<PendingMediaUpload> {
        if (userId.isBlank() || conversationId.isBlank()) return emptyList()
        synchronized(ioLock) {
            val queueFile = queueFileFor(userId, conversationId)
            if (!queueFile.exists()) return emptyList()
            return runCatching {
                val raw = queueFile.readText(Charsets.UTF_8)
                if (raw.isBlank()) return emptyList()
                val array = JSONArray(raw)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val parsed = decodeUpload(obj) ?: continue
                        if (!hasPlayableSource(parsed)) {
                            cleanupBlobsLocked(parsed.localId)
                            continue
                        }
                        add(parsed.copy(isFailed = true, progress = 0f))
                    }
                }
            }.onFailure { err ->
                Log.w(STORE_TAG, "Failed to read pending uploads queue", err)
            }.getOrDefault(emptyList())
        }
    }

    fun save(userId: String, conversationId: String, items: List<PendingMediaUpload>) {
        if (userId.isBlank() || conversationId.isBlank()) return
        synchronized(ioLock) {
            val queueFile = queueFileFor(userId, conversationId)
            if (items.isEmpty()) {
                if (queueFile.exists()) queueFile.delete()
                return
            }
            rootDir.mkdirs()
            blobsDir.mkdirs()
            val array = JSONArray()
            items.forEach { item ->
                array.put(encodeUploadLocked(item))
            }
            val tmpFile = File(rootDir, "${queueFile.name}.tmp")
            runCatching {
                tmpFile.writeText(array.toString(), Charsets.UTF_8)
                if (!tmpFile.renameTo(queueFile)) {
                    queueFile.writeText(array.toString(), Charsets.UTF_8)
                    tmpFile.delete()
                }
            }.onFailure { err ->
                Log.w(STORE_TAG, "Failed to persist pending uploads queue", err)
                tmpFile.delete()
            }
        }
    }

    fun cleanupBlobsForItem(localId: String) {
        if (localId.isBlank()) return
        synchronized(ioLock) {
            cleanupBlobsLocked(localId)
        }
    }

    private fun cleanupBlobsLocked(localId: String) {
        if (!blobsDir.exists()) return
        blobsDir.listFiles()?.forEach { file ->
            if (file.name.startsWith("${localId}_") || file.name == "${localId}.b64") {
                runCatching { file.delete() }
            }
        }
    }

    private fun encodeUploadLocked(item: PendingMediaUpload): JSONObject {
        var b64Path: String? = null
        if (!item.base64Fallback.isNullOrBlank()) {
            val b64File = File(blobsDir, "${item.localId}.b64")
            runCatching {
                b64File.writeText(item.base64Fallback, Charsets.UTF_8)
                b64Path = b64File.absolutePath
            }
        }
        return JSONObject().apply {
            put("localId", item.localId)
            put("messageType", item.messageType.raw)
            put("displayName", item.displayName)
            put("caption", item.caption)
            put("rawText", item.rawText)
            item.uriString?.let { put("uriString", it) }
            b64Path?.let { put("b64BlobPath", it) }
            item.durationSec?.let { put("durationSec", it) }
            item.ttlSeconds?.let { put("ttlSeconds", it) }
            item.replyToMessageId?.let { put("replyToMessageId", it) }
            item.replyToSenderName?.let { put("replyToSenderName", it) }
            item.replyToSnippet?.let { put("replyToSnippet", it) }
            item.errorMessage?.let { put("errorMessage", it) }
        }
    }

    private fun decodeUpload(obj: JSONObject): PendingMediaUpload? {
        val localId = obj.optString("localId").trim()
        if (localId.isBlank()) return null
        val type = MessageType.fromRaw(obj.optString("messageType").takeIf { it.isNotBlank() })
        val b64Path = obj.optString("b64BlobPath").takeIf { it.isNotBlank() }
        val base64 = b64Path?.let { path ->
            val f = File(path)
            if (f.exists()) runCatching { f.readText(Charsets.UTF_8) }.getOrNull() else null
        } ?: obj.optString("base64Fallback").takeIf { it.isNotBlank() }

        return PendingMediaUpload(
            localId = localId,
            messageType = type,
            displayName = obj.optString("displayName"),
            caption = obj.optString("caption"),
            rawText = obj.optString("rawText"),
            uriString = obj.optString("uriString").takeIf { it.isNotBlank() },
            base64Fallback = base64,
            durationSec = if (obj.has("durationSec")) obj.optLong("durationSec") else null,
            ttlSeconds = if (obj.has("ttlSeconds")) obj.optLong("ttlSeconds") else null,
            replyToMessageId = obj.optString("replyToMessageId").takeIf { it.isNotBlank() },
            replyToSenderName = obj.optString("replyToSenderName").takeIf { it.isNotBlank() },
            replyToSnippet = obj.optString("replyToSnippet").takeIf { it.isNotBlank() },
            progress = 0f,
            isFailed = true,
            errorMessage = obj.optString("errorMessage").takeIf { it.isNotBlank() },
        )
    }

    private fun hasPlayableSource(item: PendingMediaUpload): Boolean {
        return when (item.messageType) {
            MessageType.TEXT, MessageType.TEMP_NOTE ->
                item.rawText.isNotBlank() || item.displayName.isNotBlank()

            MessageType.VOICE -> !item.base64Fallback.isNullOrBlank()

            MessageType.IMAGE -> !item.base64Fallback.isNullOrBlank() || uriExists(item.uriString)

            MessageType.VIDEO, MessageType.FILE -> uriExists(item.uriString)

            MessageType.CALL_LOG, MessageType.POLL, MessageType.GAME, MessageType.COUNTDOWN -> false
        }
    }

    private fun uriExists(uriString: String?): Boolean {
        if (uriString.isNullOrBlank()) return false
        val parsed = runCatching { Uri.parse(uriString) }.getOrNull() ?: return false
        return if (parsed.scheme == ContentResolver.SCHEME_FILE) {
            val path = parsed.path ?: return false
            File(path).exists()
        } else {
            true
        }
    }
}

package com.example.data.qr

import android.graphics.Bitmap
import android.graphics.Color
import com.example.data.firebase.PhoneAndLookupUtils
import com.example.data.model.UserProfile
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

data class QrFriendPayload(
    val uid: String,
    val name: String,
    val lookupId: String,
    val phoneHint: String,
)

object QrConnectUtils {
    private const val SCHEME = "faizoworld"
    private const val HOST = "connect"
    private val validIdRegex = Regex("^[a-zA-Z0-9_\\-]{3,128}$")

    fun preferredLookupIdForUser(user: UserProfile): String? {
        val normalizedPhone = PhoneAndLookupUtils.normalizeBdPhone(user.phoneNumber)
        if (normalizedPhone != null) {
            return PhoneAndLookupUtils.phoneLookupDocId(normalizedPhone)
        }
        if (user.email.isNotBlank() && PhoneAndLookupUtils.isValidEmail(user.email)) {
            return PhoneAndLookupUtils.emailLookupDocId(user.email)
        }
        return null
    }

    fun buildUserQrPayload(user: UserProfile): QrFriendPayload? {
        val uid = user.uid.trim()
        val lookupId = preferredLookupIdForUser(user) ?: return null
        if (uid.isBlank()) return null
        val hint = PhoneAndLookupUtils.formatPhoneHint(user.phoneNumber)
        val cleanName = user.name.trim().take(50).ifBlank { "FaizoWorld User" }
        return QrFriendPayload(
            uid = uid,
            name = cleanName,
            lookupId = lookupId,
            phoneHint = hint,
        )
    }

    fun buildConnectUri(payload: QrFriendPayload): String {
        val uid = encode(payload.uid.trim())
        val name = encode(payload.name.trim().take(50))
        val lid = encode(payload.lookupId.trim())
        val hint = encode(payload.phoneHint.trim().take(24))
        return "$SCHEME://$HOST?uid=$uid&name=$name&lid=$lid&hint=$hint"
    }

    fun parseConnectUri(raw: String?): QrFriendPayload? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isBlank() || !trimmed.startsWith("$SCHEME://$HOST")) return null
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        if (uri.scheme != SCHEME || uri.host != HOST) return null
        val params = parseQuery(uri.rawQuery.orEmpty())
        val uid = params["uid"]?.trim().orEmpty()
        val lid = params["lid"]?.trim().orEmpty()
        if (!validIdRegex.matches(uid) || !validIdRegex.matches(lid)) return null
        val name = params["name"]?.trim()?.take(50)?.ifBlank { "FaizoWorld User" } ?: "FaizoWorld User"
        val hint = params["hint"]?.trim()?.take(24)?.ifBlank { "+880••••" } ?: "+880••••"
        return QrFriendPayload(
            uid = uid,
            name = name,
            lookupId = lid,
            phoneHint = hint,
        )
    }

    fun generateQrBitmap(content: String, sizePx: Int = 640): Bitmap {
        val writer = QRCodeWriter()
        val hints = mapOf(
            EncodeHintType.MARGIN to 1,
            EncodeHintType.CHARACTER_SET to "UTF-8",
        )
        val bitMatrix = writer.encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val width = bitMatrix.width
        val height = bitMatrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (bitMatrix.get(x, y)) Color.BLACK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun decode(value: String): String = URLDecoder.decode(value, Charsets.UTF_8.name())

    private fun parseQuery(rawQuery: String): Map<String, String> {
        if (rawQuery.isBlank()) return emptyMap()
        val map = mutableMapOf<String, String>()
        rawQuery.split("&").forEach { pair ->
            val eqIdx = pair.indexOf("=")
            if (eqIdx > 0) {
                val key = runCatching { decode(pair.substring(0, eqIdx)) }.getOrNull().orEmpty()
                val value = runCatching { decode(pair.substring(eqIdx + 1)) }.getOrNull().orEmpty()
                if (key.isNotBlank()) {
                    map[key] = value
                }
            }
        }
        return map
    }
}

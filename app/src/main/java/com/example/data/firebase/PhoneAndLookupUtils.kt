package com.example.data.firebase

import java.security.MessageDigest

object PhoneAndLookupUtils {
    private val bdPhoneRegex = Regex("^\\+8801[3-9][0-9]{8}$")
    private val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    /**
     * Normalizes common Bangladeshi mobile inputs:
     * - "01712345678" -> "+8801712345678"
     * - "8801712345678" -> "+8801712345678"
     * - "+8801712345678" -> "+8801712345678"
     * - "1712345678" -> "+8801712345678"
     */
    fun normalizeBdPhone(raw: String): String? {
        val digits = raw.filter { it.isDigit() }
        val normalized = when {
            digits.length == 11 && digits.startsWith("01") -> "+88$digits"
            digits.length == 13 && digits.startsWith("8801") -> "+$digits"
            digits.length == 10 && digits.startsWith("1") -> "+880$digits"
            else -> return null
        }
        return if (bdPhoneRegex.matches(normalized)) normalized else null
    }

    fun isValidBdPhone(phone: String): Boolean = bdPhoneRegex.matches(phone)

    fun isValidEmail(email: String): Boolean = emailRegex.matches(email.trim())

    fun formatPhoneHint(phone: String): String {
        val clean = phone.trim()
        return if (clean.length >= 4) {
            "+880••••${clean.takeLast(4)}"
        } else {
            "+880••••"
        }
    }

    fun phoneLookupDocId(normalizedPhone: String): String {
        val digits = normalizedPhone.filter { it.isDigit() }
        return "phone_$digits"
    }

    fun emailLookupDocId(email: String): String {
        val clean = email.trim().lowercase()
        val digest = MessageDigest.getInstance("SHA-256").digest(clean.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return "email_$hex"
    }

    fun directConversationId(uidA: String, uidB: String): String {
        return if (uidA <= uidB) "direct_${uidA}_${uidB}" else "direct_${uidB}_${uidA}"
    }

    fun avatarIndexForUid(uid: String): Long {
        val hash = uid.hashCode()
        val positive = if (hash == Int.MIN_VALUE) 0 else kotlin.math.abs(hash)
        return (positive % 8).toLong()
    }

    fun initialsForName(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            parts.isEmpty() -> "FW"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "${parts.first().first()}${parts.last().first()}".uppercase()
        }
    }
}

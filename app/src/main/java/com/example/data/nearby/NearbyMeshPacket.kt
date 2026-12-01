package com.example.data.nearby

import java.net.URLDecoder
import java.net.URLEncoder
import java.util.UUID

enum class MeshPacketType {
    CHAT,
    SOS,
}

data class NearbyMeshPacket(
    val packetId: String = UUID.randomUUID().toString().replace("-", "").take(16),
    val type: MeshPacketType = MeshPacketType.CHAT,
    val senderUid: String,
    val senderName: String,
    val text: String,
    val batteryPercent: Int? = null,
    val timestampMs: Long = System.currentTimeMillis(),
    val hopCount: Int = 0,
    val maxHops: Int = DEFAULT_MAX_HOPS,
) {
    fun canRelay(): Boolean = hopCount < maxHops

    fun nextHopPacket(): NearbyMeshPacket? {
        if (!canRelay()) return null
        return copy(hopCount = hopCount + 1)
    }

    fun encode(): ByteArray {
        val parts = listOf(
            WIRE_VERSION,
            type.name,
            urlEncode(packetId),
            hopCount.toString(),
            maxHops.toString(),
            timestampMs.toString(),
            (batteryPercent ?: -1).toString(),
            urlEncode(senderUid.take(64)),
            urlEncode(senderName.take(40)),
            urlEncode(text.take(800)),
        )
        return parts.joinToString(FIELD_DELIMITER).toByteArray(Charsets.UTF_8)
    }

    companion object {
        const val WIRE_VERSION = "FW1"
        const val DEFAULT_MAX_HOPS = 5
        private const val FIELD_DELIMITER = "|"

        private fun urlEncode(value: String): String =
            URLEncoder.encode(value, Charsets.UTF_8.name())

        private fun urlDecode(value: String): String =
            URLDecoder.decode(value, Charsets.UTF_8.name())

        fun decode(bytes: ByteArray): NearbyMeshPacket? {
            if (bytes.isEmpty() || bytes.size > 8192) return null
            val raw = runCatching { bytes.toString(Charsets.UTF_8) }.getOrNull() ?: return null
            val parts = raw.split(FIELD_DELIMITER)
            if (parts.size != 10 || parts[0] != WIRE_VERSION) return null
            val type = MeshPacketType.entries.firstOrNull { it.name == parts[1] } ?: return null
            val packetId = runCatching { urlDecode(parts[2]) }.getOrNull()?.takeIf { it.isNotBlank() } ?: return null
            val hopCount = parts[3].toIntOrNull()?.coerceIn(0, 20) ?: return null
            val maxHops = parts[4].toIntOrNull()?.coerceIn(1, 20) ?: return null
            val timestampMs = parts[5].toLongOrNull() ?: return null
            val rawBattery = parts[6].toIntOrNull() ?: -1
            val batteryPercent = rawBattery.takeIf { it in 0..100 }
            val senderUid = runCatching { urlDecode(parts[7]) }.getOrNull().orEmpty().trim()
            val senderName = runCatching { urlDecode(parts[8]) }.getOrNull().orEmpty().trim().ifBlank { "Nearby Peer" }
            val text = runCatching { urlDecode(parts[9]) }.getOrNull().orEmpty().trim()
            if (senderUid.isBlank() || text.isBlank()) return null

            return NearbyMeshPacket(
                packetId = packetId,
                type = type,
                senderUid = senderUid,
                senderName = senderName,
                text = text,
                batteryPercent = batteryPercent,
                timestampMs = timestampMs,
                hopCount = hopCount,
                maxHops = maxHops,
            )
        }
    }
}

class MeshPacketDeduplicator(private val maxEntries: Int = 250) {
    private val seenIds = LinkedHashSet<String>()

    @Synchronized
    fun markIfNew(packetId: String): Boolean {
        if (packetId.isBlank()) return false
        if (packetId in seenIds) return false
        if (seenIds.size >= maxEntries) {
            val iterator = seenIds.iterator()
            if (iterator.hasNext()) {
                iterator.next()
                iterator.remove()
            }
        }
        seenIds.add(packetId)
        return true
    }

    @Synchronized
    fun clear() {
        seenIds.clear()
    }
}

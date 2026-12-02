package com.example.data.nearby

import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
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
    val latitude: Double? = null,
    val longitude: Double? = null,
    val timestampMs: Long = System.currentTimeMillis(),
    val hopCount: Int = 0,
    val maxHops: Int = DEFAULT_MAX_HOPS,
) {
    fun canRelay(): Boolean = hopCount < maxHops

    fun nextHopPacket(): NearbyMeshPacket? {
        if (!canRelay()) return null
        return copy(hopCount = hopCount + 1)
    }

    fun hasLocation(): Boolean = isValidCoordinates(latitude, longitude)

    fun encode(): ByteArray {
        val validLat = if (isValidCoordinates(latitude, longitude)) latitude else null
        val validLon = if (isValidCoordinates(latitude, longitude)) longitude else null
        val parts = listOf(
            WIRE_VERSION_V2,
            type.name,
            urlEncode(packetId),
            hopCount.toString(),
            maxHops.toString(),
            timestampMs.toString(),
            (batteryPercent ?: -1).toString(),
            urlEncode(senderUid.take(64)),
            urlEncode(senderName.take(40)),
            urlEncode(text.take(800)),
            validLat?.let { String.format(Locale.US, "%.6f", it) }.orEmpty(),
            validLon?.let { String.format(Locale.US, "%.6f", it) }.orEmpty(),
        )
        return parts.joinToString(FIELD_DELIMITER).toByteArray(Charsets.UTF_8)
    }

    companion object {
        const val WIRE_VERSION = "FW1"
        const val WIRE_VERSION_V2 = "FW2"
        const val DEFAULT_MAX_HOPS = 5
        private const val FIELD_DELIMITER = "|"

        private fun urlEncode(value: String): String =
            URLEncoder.encode(value, Charsets.UTF_8.name())

        private fun urlDecode(value: String): String =
            URLDecoder.decode(value, Charsets.UTF_8.name())

        fun isValidCoordinates(lat: Double?, lon: Double?): Boolean {
            if (lat == null || lon == null) return false
            if (!lat.isFinite() || !lon.isFinite()) return false
            return lat in -90.0..90.0 && lon in -180.0..180.0
        }

        fun formatCoordinates(lat: Double, lon: Double): String =
            String.format(Locale.US, "%.5f, %.5f", lat, lon)

        fun buildGeoUri(lat: Double, lon: Double, label: String = "SOS Location"): String {
            val latStr = String.format(Locale.US, "%.6f", lat)
            val lonStr = String.format(Locale.US, "%.6f", lon)
            val encodedLabel = urlEncode(label.take(60).ifBlank { "SOS Location" })
            return "geo:$latStr,$lonStr?q=$latStr,$lonStr($encodedLabel)"
        }

        fun buildGoogleMapsUrl(lat: Double, lon: Double): String {
            val latStr = String.format(Locale.US, "%.6f", lat)
            val lonStr = String.format(Locale.US, "%.6f", lon)
            return "https://maps.google.com/?q=$latStr,$lonStr"
        }

        fun decode(bytes: ByteArray): NearbyMeshPacket? {
            if (bytes.isEmpty() || bytes.size > 8192) return null
            val raw = runCatching { bytes.toString(Charsets.UTF_8) }.getOrNull() ?: return null
            val parts = raw.split(FIELD_DELIMITER)
            val isV1 = parts.size == 10 && parts[0] == WIRE_VERSION
            val isV2 = parts.size == 12 && parts[0] == WIRE_VERSION_V2
            if (!isV1 && !isV2) return null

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

            val parsedLat = if (isV2 && parts[10].isNotBlank()) parts[10].toDoubleOrNull() else null
            val parsedLon = if (isV2 && parts[11].isNotBlank()) parts[11].toDoubleOrNull() else null
            val coordsValid = isValidCoordinates(parsedLat, parsedLon)

            return NearbyMeshPacket(
                packetId = packetId,
                type = type,
                senderUid = senderUid,
                senderName = senderName,
                text = text,
                batteryPercent = batteryPercent,
                latitude = if (coordsValid) parsedLat else null,
                longitude = if (coordsValid) parsedLon else null,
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

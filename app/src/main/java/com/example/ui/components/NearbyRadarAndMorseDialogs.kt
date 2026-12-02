package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.nearby.MorseCodeCodec
import com.example.data.nearby.MorseTransmitter
import com.example.data.nearby.NearbyMeshPacket
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.rememberAppStrings
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object OfflineCompassMath {
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    fun distanceMetersBetween(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
    ): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dPhi = Math.toRadians(lat2 - lat1)
        val dLambda = Math.toRadians(lon2 - lon1)
        val a = sin(dPhi / 2.0) * sin(dPhi / 2.0) +
            cos(phi1) * cos(phi2) * sin(dLambda / 2.0) * sin(dLambda / 2.0)
        val c = 2.0 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
        return EARTH_RADIUS_METERS * c
    }

    fun bearingDegreesBetween(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
    ): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dLambda = Math.toRadians(lon2 - lon1)
        val y = sin(dLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLambda)
        val theta = atan2(y, x)
        return normalizeDegrees(theta * 180.0 / PI)
    }

    fun normalizeDegrees(deg: Double): Double {
        val mod = deg % 360.0
        return if (mod < 0.0) mod + 360.0 else mod
    }

    fun relativeTargetAngle(targetBearingDeg: Double, deviceAzimuthDeg: Double): Double =
        normalizeDegrees(targetBearingDeg - deviceAzimuthDeg)

    fun cardinalDirectionLabel(bearingDeg: Double, isBangla: Boolean): String {
        val idx = (((normalizeDegrees(bearingDeg) + 22.5) / 45.0).toInt()) % 8
        return if (isBangla) {
            when (idx) {
                0 -> "উত্তর"
                1 -> "উত্তর-পূর্ব"
                2 -> "পূর্ব"
                3 -> "দক্ষিণ-পূর্ব"
                4 -> "দক্ষিণ"
                5 -> "দক্ষিণ-পশ্চিম"
                6 -> "পশ্চিম"
                else -> "উত্তর-পশ্চিম"
            }
        } else {
            when (idx) {
                0 -> "N"
                1 -> "NE"
                2 -> "E"
                3 -> "SE"
                4 -> "S"
                5 -> "SW"
                6 -> "W"
                else -> "NW"
            }
        }
    }

    fun formatDistance(meters: Double, isBangla: Boolean): String {
        return if (meters < 1000.0) {
            val m = meters.roundToInt()
            if (isBangla) "$m মি." else "$m m"
        } else {
            val km = String.format(java.util.Locale.US, "%.2f", meters / 1000.0)
            if (isBangla) "$km কিমি" else "$km km"
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
fun OfflineCompassRadarDialog(
    targetName: String,
    targetLat: Double,
    targetLon: Double,
    cachedMyCoords: Pair<Double, Double>?,
    hasLocationPermission: Boolean,
    onRequestLocationPermission: () -> Unit,
    onOpenInMap: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val strings = rememberAppStrings()
    var myCoords by remember(cachedMyCoords) { mutableStateOf(cachedMyCoords) }
    var deviceAzimuth by remember { mutableFloatStateOf(0f) }
    var hasCompassSensor by remember { mutableStateOf(true) }

    DisposableEffect(context) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotVector = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val mag = sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        hasCompassSensor = rotVector != null || (accel != null && mag != null)

        val rotMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        val gravity = FloatArray(3)
        val geomagnetic = FloatArray(3)
        var hasAccel = false
        var hasMag = false

        val sensorListener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val rawAzimuth: Float? = when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                        SensorManager.getOrientation(rotMatrix, orientation)
                        Math.toDegrees(orientation[0].toDouble()).toFloat()
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, gravity, 0, 3)
                        hasAccel = true
                        if (hasMag && SensorManager.getRotationMatrix(rotMatrix, null, gravity, geomagnetic)) {
                            SensorManager.getOrientation(rotMatrix, orientation)
                            Math.toDegrees(orientation[0].toDouble()).toFloat()
                        } else null
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, geomagnetic, 0, 3)
                        hasMag = true
                        if (hasAccel && SensorManager.getRotationMatrix(rotMatrix, null, gravity, geomagnetic)) {
                            SensorManager.getOrientation(rotMatrix, orientation)
                            Math.toDegrees(orientation[0].toDouble()).toFloat()
                        } else null
                    }
                    else -> null
                }
                if (rawAzimuth != null) {
                    val norm = OfflineCompassMath.normalizeDegrees(rawAzimuth.toDouble()).toFloat()
                    // Low-pass angular wrap smoothing
                    val diff = ((norm - deviceAzimuth + 540f) % 360f) - 180f
                    deviceAzimuth = OfflineCompassMath.normalizeDegrees((deviceAzimuth + diff * 0.25f).toDouble()).toFloat()
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        if (sm != null) {
            if (rotVector != null) {
                sm.registerListener(sensorListener, rotVector, SensorManager.SENSOR_DELAY_UI)
            } else if (accel != null && mag != null) {
                sm.registerListener(sensorListener, accel, SensorManager.SENSOR_DELAY_UI)
                sm.registerListener(sensorListener, mag, SensorManager.SENSOR_DELAY_UI)
            }
        }

        onDispose {
            sm?.unregisterListener(sensorListener)
        }
    }

    DisposableEffect(context, hasLocationPermission) {
        if (!hasLocationPermission) {
            return@DisposableEffect onDispose {}
        }
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@DisposableEffect onDispose {}

        val providers = buildList {
            add(LocationManager.GPS_PROVIDER)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
        }
        val latest = providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
        if (latest != null && NearbyMeshPacket.isValidCoordinates(latest.latitude, latest.longitude)) {
            myCoords = latest.latitude to latest.longitude
        }

        val locListener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                if (NearbyMeshPacket.isValidCoordinates(location.latitude, location.longitude)) {
                    myCoords = location.latitude to location.longitude
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        }

        providers.forEach { provider ->
            if (runCatching { lm.isProviderEnabled(provider) }.getOrDefault(false)) {
                runCatching {
                    lm.requestLocationUpdates(provider, 2500L, 1f, locListener, Looper.getMainLooper())
                }
            }
        }

        onDispose {
            runCatching { lm.removeUpdates(locListener) }
        }
    }

    val current = myCoords
    val distanceMeters = current?.let { (lat, lon) ->
        OfflineCompassMath.distanceMetersBetween(lat, lon, targetLat, targetLon)
    }
    val targetBearing = current?.let { (lat, lon) ->
        OfflineCompassMath.bearingDegreesBetween(lat, lon, targetLat, targetLon)
    }
    val pointerAngle = targetBearing?.let { bearing ->
        OfflineCompassMath.relativeTargetAngle(bearing, deviceAzimuth.toDouble()).toFloat()
    } ?: 0f

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Explore, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(strings.compassRadarTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${strings.compassTargetPrefix}: $targetName",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val primaryColor = MaterialTheme.colorScheme.primary
                val ringColor = MaterialTheme.colorScheme.outlineVariant
                Box(
                    modifier = Modifier
                        .size(210.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(200.dp)) {
                        val radius = size.minDimension / 2f
                        val center = Offset(size.width / 2f, size.height / 2f)
                        listOf(0.32f, 0.64f, 0.96f).forEach { factor ->
                            drawCircle(
                                color = ringColor,
                                radius = radius * factor,
                                center = center,
                                style = Stroke(width = 2f),
                            )
                        }
                        // North marker rotated by -deviceAzimuth
                        rotate(degrees = -deviceAzimuth, pivot = center) {
                            drawCircle(
                                color = ErrorRose,
                                radius = 7f,
                                center = Offset(center.x, center.y - radius * 0.90f),
                            )
                            drawLine(
                                color = ringColor,
                                start = Offset(center.x - radius * 0.85f, center.y),
                                end = Offset(center.x + radius * 0.85f, center.y),
                                strokeWidth = 1.5f,
                            )
                            drawLine(
                                color = ringColor,
                                start = Offset(center.x, center.y - radius * 0.85f),
                                end = Offset(center.x, center.y + radius * 0.85f),
                                strokeWidth = 1.5f,
                            )
                        }
                        // Target Direction Needle
                        if (targetBearing != null) {
                            rotate(degrees = pointerAngle, pivot = center) {
                                drawLine(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(SuccessEmerald, primaryColor),
                                    ),
                                    start = Offset(center.x, center.y + radius * 0.25f),
                                    end = Offset(center.x, center.y - radius * 0.72f),
                                    strokeWidth = 9f,
                                    cap = StrokeCap.Round,
                                )
                                val headPath = Path().apply {
                                    moveTo(center.x, center.y - radius * 0.82f)
                                    lineTo(center.x - 16f, center.y - radius * 0.56f)
                                    lineTo(center.x + 16f, center.y - radius * 0.56f)
                                    close()
                                }
                                drawPath(headPath, color = SuccessEmerald)
                            }
                        }
                        drawCircle(color = primaryColor, radius = 9f, center = center)
                    }
                }

                if (!hasLocationPermission) {
                    Text(
                        text = strings.sosGpsPermissionMissing,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Button(
                        onClick = onRequestLocationPermission,
                        modifier = Modifier.testTag("compass_request_gps_btn"),
                    ) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.sosGrantGpsBtn)
                    }
                } else if (distanceMeters == null || targetBearing == null) {
                    Text(
                        text = strings.compassWaitingGps,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Surface(
                        color = SuccessEmerald.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "${OfflineCompassMath.formatDistance(distanceMeters, strings.isBangla)} ${strings.compassDistanceAway}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = SuccessEmerald,
                            )
                            Text(
                                text = "${targetBearing.roundToInt()}° ${OfflineCompassMath.cardinalDirectionLabel(targetBearing, strings.isBangla)} • ${NearbyMeshPacket.formatCoordinates(targetLat, targetLon)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                if (!hasCompassSensor) {
                    Text(
                        text = strings.compassNoSensorHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            OutlinedButton(
                onClick = onOpenInMap,
                modifier = Modifier.testTag("compass_open_map_btn"),
            ) {
                Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.sosOpenInMapAction)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.okLabel)
            }
        },
    )
}

@Composable
fun MorseSignalDialog(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val strings = rememberAppStrings()
    val transmitter = remember(context) { MorseTransmitter(context.applicationContext) }

    DisposableEffect(transmitter) {
        onDispose { transmitter.dispose() }
    }

    val isTransmitting by transmitter.isTransmitting.collectAsStateWithLifecycle()
    val isLightOn by transmitter.isLightOn.collectAsStateWithLifecycle()
    var messageText by remember { mutableStateOf("SOS") }
    var wpm by remember { mutableFloatStateOf(10f) }
    var playSound by remember { mutableStateOf(true) }
    var loopSignal by remember { mutableStateOf(true) }

    val encoded = remember(messageText) { MorseCodeCodec.encodeTextToMorse(messageText) }
    val pulseBg by animateColorAsState(
        targetValue = if (isLightOn) Color(0xFFFFD54F) else MaterialTheme.colorScheme.surfaceVariant,
        label = "morse_pulse_bg",
    )

    AlertDialog(
        onDismissRequest = {
            transmitter.stop()
            onDismiss()
        },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(strings.morseDialogTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = messageText,
                    onValueChange = { messageText = it.take(40) },
                    label = { Text(strings.morseInputLabel) },
                    singleLine = true,
                    enabled = !isTransmitting,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("morse_text_input"),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("SOS", "HELP", "OK", "SAFE", "WATER").forEach { preset ->
                        FilterChip(
                            selected = messageText.trim().equals(preset, ignoreCase = true),
                            onClick = { if (!isTransmitting) messageText = preset },
                            label = { Text(preset) },
                        )
                    }
                }

                Surface(
                    color = pulseBg,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = encoded.ifBlank { "—" },
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = if (isLightOn) Color(0xFF1A1A1A) else MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!transmitter.hasCameraFlash()) {
                            Text(
                                text = strings.morseNoFlashNotice,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Column {
                    Text(
                        text = "${strings.morseSpeedLabel}: ${wpm.roundToInt()} WPM",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Slider(
                        value = wpm,
                        onValueChange = { wpm = it },
                        valueRange = 5f..20f,
                        enabled = !isTransmitting,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(strings.morsePlaySoundToggle, style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = playSound,
                        onCheckedChange = { playSound = it },
                        enabled = !isTransmitting,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(strings.morseLoopToggle, style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = loopSignal,
                        onCheckedChange = { loopSignal = it },
                        enabled = !isTransmitting,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isTransmitting) {
                        transmitter.stop()
                    } else {
                        transmitter.start(
                            text = messageText,
                            wpm = wpm.roundToInt(),
                            playSound = playSound,
                            loop = loopSignal,
                        )
                    }
                },
                enabled = encoded.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isTransmitting) ErrorRose else MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier.testTag("morse_toggle_transmit_btn"),
            ) {
                Text(if (isTransmitting) strings.morseStopBtn else strings.morseStartBtn)
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    transmitter.stop()
                    onDismiss()
                },
            ) {
                Text(strings.cancel)
            }
        },
    )
}

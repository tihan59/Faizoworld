package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.weather.LiveWeatherSnapshot
import com.example.data.weather.OpenMeteoWeatherClient
import com.example.data.weather.SolarCalculator
import com.example.ui.theme.rememberAppStrings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun HomeWeatherSolarSection(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val strings = rememberAppStrings()
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        OpenMeteoWeatherClient.loadSavedLocation(context)
    }
    val locationTriple by OpenMeteoWeatherClient.locationFlow.collectAsState()
    val selectedPresetKey = locationTriple.first
    val lat = locationTriple.second
    val lon = locationTriple.third

    val activePreset = remember(selectedPresetKey) {
        SolarCalculator.BD_PRESETS.firstOrNull { it.key == selectedPresetKey }
    }
    val locationDisplayName = when {
        activePreset != null -> if (strings.isBangla) activePreset.nameBn else activePreset.nameEn
        else -> String.format(Locale.US, "GPS (%.2f, %.2f)", lat, lon)
    }

    var weather by remember { mutableStateOf(OpenMeteoWeatherClient.loadCachedWeather(context)) }
    var isRefreshing by remember { mutableStateOf(false) }
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var showDetailDialog by remember { mutableStateOf(false) }

    val solarTimes = remember(lat, lon, nowMillis) {
        SolarCalculator.calculateSunTimes(lat, lon, nowMillis)
    }

    val triggerFetch: (String, Double, Double) -> Unit = { label, targetLat, targetLon ->
        scope.launch {
            isRefreshing = true
            val res = OpenMeteoWeatherClient.fetchLiveWeather(
                context = context,
                locationLabel = label,
                latitude = targetLat,
                longitude = targetLon,
            )
            res.onSuccess { weather = it }
            isRefreshing = false
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            readLastKnownBestLocation(context)?.let { loc ->
                OpenMeteoWeatherClient.saveSelectedLocation(context, "gps", loc.latitude, loc.longitude)
                val gpsLabel = String.format(Locale.US, "GPS (%.2f, %.2f)", loc.latitude, loc.longitude)
                triggerFetch(gpsLabel, loc.latitude, loc.longitude)
            }
        }
    }

    val useMyGpsLocation: () -> Unit = {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            readLastKnownBestLocation(context)?.let { loc ->
                OpenMeteoWeatherClient.saveSelectedLocation(context, "gps", loc.latitude, loc.longitude)
                val gpsLabel = String.format(Locale.US, "GPS (%.2f, %.2f)", loc.latitude, loc.longitude)
                triggerFetch(gpsLabel, loc.latitude, loc.longitude)
            }
        } else {
            locationPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
            )
        }
    }

    LaunchedEffect(selectedPresetKey, lat, lon) {
        val cached = weather
        val coordsChanged = cached == null ||
            kotlin.math.abs(cached.latitude - lat) > 0.02 ||
            kotlin.math.abs(cached.longitude - lon) > 0.02
        val stale = coordsChanged || (System.currentTimeMillis() - (cached?.fetchedAtMillis ?: 0L)) > 20 * 60_000L
        if (stale) {
            triggerFetch(locationDisplayName, lat, lon)
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val currentWeather = weather
    val (emoji, condLabel) = if (currentWeather != null) {
        OpenMeteoWeatherClient.describeWeatherCode(currentWeather.weatherCode, currentWeather.isDay, strings.isBangla)
    } else {
        (if (solarTimes.isDaytime) "☀️" else "🌙") to strings.weatherSolarOnlyNote
    }

    SoftElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_weather_solar_card"),
        onClick = { showDetailDialog = true },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        if (solarTimes.isDaytime) {
                            listOf(Color(0xFF0284C7).copy(alpha = 0.14f), Color(0xFFF59E0B).copy(alpha = 0.12f))
                        } else {
                            listOf(Color(0xFF1E3A8A).copy(alpha = 0.18f), Color(0xFF6366F1).copy(alpha = 0.12f))
                        }
                    )
                )
                .padding(horizontal = 18.dp, vertical = 14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(text = emoji, fontSize = 30.sp)
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = if (currentWeather != null) {
                                        "${currentWeather.temperatureC.roundToInt()}°C"
                                    } else {
                                        "--°C"
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                                    shape = RoundedCornerShape(50),
                                ) {
                                    Text(
                                        text = locationDisplayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Text(
                                text = condLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            IconButton(
                                onClick = { triggerFetch(locationDisplayName, lat, lon) },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("weather_refresh_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = strings.weatherRefreshBtn,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                // Offline Solar Bar (Always live via NOAA equations)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                Icons.Rounded.WbSunny,
                                contentDescription = null,
                                tint = Color(0xFFF59E0B),
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "${strings.weatherSunriseLabel}: ${SolarCalculator.formatMinutesAmPm(solarTimes.sunriseMinutesLocal)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                Icons.Rounded.WbTwilight,
                                contentDescription = null,
                                tint = Color(0xFFEA580C),
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "${strings.weatherSunsetLabel}: ${SolarCalculator.formatMinutesAmPm(solarTimes.sunsetMinutesLocal)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = { solarTimes.sunProgressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(50)),
                        color = Color(0xFFF59E0B),
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }
            }
        }
    }

    if (showDetailDialog) {
        WeatherSolarDetailDialog(
            locationLabel = locationDisplayName,
            selectedPresetKey = selectedPresetKey,
            weather = currentWeather,
            solarTimes = solarTimes,
            isRefreshing = isRefreshing,
            onSelectPreset = { preset ->
                OpenMeteoWeatherClient.saveSelectedLocation(context, preset.key, preset.lat, preset.lon)
                val nextLabel = if (strings.isBangla) preset.nameBn else preset.nameEn
                triggerFetch(nextLabel, preset.lat, preset.lon)
            },
            onUseGps = useMyGpsLocation,
            onRefresh = { triggerFetch(locationDisplayName, lat, lon) },
            onDismiss = { showDetailDialog = false },
        )
    }
}

@Composable
private fun WeatherSolarDetailDialog(
    locationLabel: String,
    selectedPresetKey: String,
    weather: LiveWeatherSnapshot?,
    solarTimes: com.example.data.weather.SolarTimes,
    isRefreshing: Boolean,
    onSelectPreset: (com.example.data.weather.CityLocationPreset) -> Unit,
    onUseGps: () -> Unit,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = rememberAppStrings()
    val clipboardManager = LocalClipboardManager.current
    var copiedBanner by remember { mutableStateOf(false) }

    val (emoji, condText) = if (weather != null) {
        OpenMeteoWeatherClient.describeWeatherCode(weather.weatherCode, weather.isDay, strings.isBangla)
    } else {
        (if (solarTimes.isDaytime) "☀️" else "🌙") to strings.weatherSolarOnlyNote
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(emoji, fontSize = 24.sp)
                Column {
                    Text(
                        text = "$locationLabel • ${weather?.temperatureC?.roundToInt()?.let { "$it°C" } ?: "--°C"}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = condText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Offline Sun Arc Canvas
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SunArcCanvas(
                            progress = solarTimes.sunProgressFraction,
                            isDaytime = solarTimes.isDaytime,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(68.dp),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "🌅 ${SolarCalculator.formatMinutesAmPm(solarTimes.sunriseMinutesLocal)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "${strings.weatherDaylightLabel}: ${SolarCalculator.formatDaylightDuration(solarTimes.daylightMinutes, strings.isBangla)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "🌇 ${SolarCalculator.formatMinutesAmPm(solarTimes.sunsetMinutesLocal)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                if (weather != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        WeatherMetricTile(
                            icon = Icons.Rounded.WaterDrop,
                            label = strings.weatherHumidityLabel,
                            value = "${weather.humidityPercent}%",
                            modifier = Modifier.weight(1f),
                        )
                        WeatherMetricTile(
                            icon = Icons.Rounded.Air,
                            label = strings.weatherWindLabel,
                            value = "${weather.windKmh.roundToInt()} km/h",
                            modifier = Modifier.weight(1f),
                        )
                        WeatherMetricTile(
                            icon = Icons.Rounded.Umbrella,
                            label = strings.weatherRainChanceLabel,
                            value = "${weather.rainChancePercent}%",
                            modifier = Modifier.weight(1f),
                        )
                    }

                    if (weather.dailyForecast.isNotEmpty()) {
                        Text(
                            text = strings.weatherForecastLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            weather.dailyForecast.take(4).forEach { day ->
                                val (dEmoji, _) = OpenMeteoWeatherClient.describeWeatherCode(day.weatherCode, true, strings.isBangla)
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Text(day.dateIso.takeLast(5), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(dEmoji, fontSize = 18.sp)
                                        Text(
                                            text = "${day.tempMaxC.roundToInt()}°/${day.tempMinC.roundToInt()}°",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Text(
                    text = strings.weatherCityPickerLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AssistChip(
                        onClick = onUseGps,
                        label = { Text(strings.weatherUseGpsBtn) },
                        leadingIcon = { Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    )
                    SolarCalculator.BD_PRESETS.forEach { preset ->
                        FilterChip(
                            selected = selectedPresetKey == preset.key,
                            onClick = { onSelectPreset(preset) },
                            label = { Text(if (strings.isBangla) preset.nameBn else preset.nameEn) },
                        )
                    }
                }

                if (copiedBanner) {
                    Text(
                        text = "✅ ${strings.weatherCopiedNotice}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = {
                        val summary = buildString {
                            append("$emoji $locationLabel: ")
                            if (weather != null) {
                                append("${weather.temperatureC.roundToInt()}°C ($condText), ")
                                append("${strings.weatherHumidityLabel} ${weather.humidityPercent}%, ")
                            }
                            append("${strings.weatherSunriseLabel} ${SolarCalculator.formatMinutesAmPm(solarTimes.sunriseMinutesLocal)}, ")
                            append("${strings.weatherSunsetLabel} ${SolarCalculator.formatMinutesAmPm(solarTimes.sunsetMinutesLocal)}")
                        }
                        clipboardManager.setText(AnnotatedString(summary))
                        copiedBanner = true
                    },
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.weatherCopySummaryBtn)
                }
                TextButton(onClick = onDismiss) {
                    Text(strings.okLabel)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onRefresh, enabled = !isRefreshing) {
                Text(strings.weatherRefreshBtn)
            }
        },
    )
}

@Composable
private fun WeatherMetricTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SunArcCanvas(
    progress: Float,
    isDaytime: Boolean,
    modifier: Modifier = Modifier,
) {
    val trackColor = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier = modifier) {
        val marginX = 24f
        val baseY = size.height - 12f
        val radius = ((size.width - marginX * 2f) / 2f).coerceAtMost(size.height - 20f)
        val cx = size.width / 2f

        // Horizon baseline
        drawLine(
            color = trackColor,
            start = Offset(marginX, baseY),
            end = Offset(size.width - marginX, baseY),
            strokeWidth = 2f,
        )

        // Semicircular dashed sun arc
        val arcPath = Path()
        val steps = 48
        for (i in 0..steps) {
            val angle = PI - (i.toDouble() / steps) * PI
            val px = cx + (radius * cos(angle)).toFloat()
            val py = baseY - (radius * sin(angle)).toFloat()
            if (i == 0) arcPath.moveTo(px, py) else arcPath.lineTo(px, py)
        }
        drawPath(
            path = arcPath,
            color = Color(0xFFF59E0B).copy(alpha = 0.55f),
            style = Stroke(
                width = 4f,
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
            ),
        )

        // Current sun orb
        val sunAngle = PI - progress.coerceIn(0f, 1f) * PI
        val sunX = cx + (radius * cos(sunAngle)).toFloat()
        val sunY = baseY - (radius * sin(sunAngle)).toFloat()
        val orbColor = if (isDaytime) Color(0xFFF59E0B) else Color(0xFF6366F1)
        drawCircle(color = orbColor.copy(alpha = 0.25f), radius = 16f, center = Offset(sunX, sunY))
        drawCircle(color = orbColor, radius = 9f, center = Offset(sunX, sunY))
    }
}

@SuppressLint("MissingPermission")
private fun readLastKnownBestLocation(context: Context): Location? {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
    return providers.mapNotNull { provider ->
        runCatching {
            if (lm.isProviderEnabled(provider)) lm.getLastKnownLocation(provider) else null
        }.getOrNull()
    }.maxByOrNull { it.time }
}

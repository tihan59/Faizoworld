package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.weather.OpenMeteoWeatherClient
import com.example.data.weather.PrayerTimesCalculator
import com.example.data.weather.PrayerTimesSnapshot
import com.example.data.weather.PrayerWaqt
import com.example.data.weather.SolarCalculator
import com.example.ui.theme.rememberAppStrings
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun HomePrayerTimesSection(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val strings = rememberAppStrings()

    LaunchedEffect(Unit) {
        OpenMeteoWeatherClient.loadSavedLocation(context)
        OpenMeteoWeatherClient.loadHanafiAsr(context)
    }

    val locationTriple by OpenMeteoWeatherClient.locationFlow.collectAsState()
    val hanafiAsr by OpenMeteoWeatherClient.hanafiAsrFlow.collectAsState()
    val selectedPresetKey = locationTriple.first
    val lat = locationTriple.second
    val lon = locationTriple.third

    val activePreset = remember(selectedPresetKey) {
        SolarCalculator.BD_PRESETS.firstOrNull { it.key == selectedPresetKey }
    }
    val locationLabel = if (activePreset != null) {
        if (strings.isBangla) activePreset.nameBn else activePreset.nameEn
    } else {
        String.format(Locale.US, "GPS (%.2f, %.2f)", lat, lon)
    }

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val snapshot = remember(lat, lon, hanafiAsr, nowMillis) {
        PrayerTimesCalculator.calculate(
            latitude = lat,
            longitude = lon,
            hanafiAsr = hanafiAsr,
            epochMillis = nowMillis,
        )
    }

    var showDetailDialog by remember { mutableStateOf(false) }

    val nextWaqtName = waqtLabel(snapshot.nextWaqt, strings)
    val nextRemaining = SolarCalculator.formatDaylightDuration(snapshot.minutesUntilNextWaqt, strings.isBangla)
    val fastRemaining = SolarCalculator.formatDaylightDuration(snapshot.minutesUntilIftarOrSehri, strings.isBangla)

    SoftElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_prayer_times_card"),
        onClick = { showDetailDialog = true },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF059669).copy(alpha = 0.14f),
                            Color(0xFF0284C7).copy(alpha = 0.10f),
                        )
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
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF059669).copy(alpha = 0.18f),
                            modifier = Modifier.size(38.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Mosque,
                                    contentDescription = strings.prayerCardTitle,
                                    tint = Color(0xFF047857),
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        }
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = strings.prayerCardTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(50),
                                ) {
                                    Text(
                                        text = locationLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Text(
                                text = "${strings.prayerNextWaqtPrefix} $nextWaqtName • $nextRemaining",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF047857),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                // Highlighted Sehri & Iftar strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NightsStay,
                                contentDescription = null,
                                tint = Color(0xFF4F46E5),
                                modifier = Modifier.size(16.dp),
                            )
                            Column {
                                Text(
                                    text = strings.prayerSehriEndLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = SolarCalculator.formatMinutesAmPm(snapshot.fajrMinutesLocal),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WbTwilight,
                                contentDescription = null,
                                tint = Color(0xFFD97706),
                                modifier = Modifier.size(16.dp),
                            )
                            Column {
                                Text(
                                    text = "${strings.prayerIftarLabel} • ${if (snapshot.isFastingWindowDay) fastRemaining else ""}".trimEnd(' ', '•'),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                                Text(
                                    text = SolarCalculator.formatMinutesAmPm(snapshot.maghribMinutesLocal),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                // Compact 5-Waqt pills row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val items = listOf(
                        Triple(PrayerWaqt.FAJR, strings.prayerFajrLabel, snapshot.fajrMinutesLocal),
                        Triple(PrayerWaqt.DHUHR, strings.prayerDhuhrLabel, snapshot.dhuhrMinutesLocal),
                        Triple(PrayerWaqt.ASR, strings.prayerAsrLabel, snapshot.asrMinutesLocal),
                        Triple(PrayerWaqt.MAGHRIB, strings.prayerMaghribLabel, snapshot.maghribMinutesLocal),
                        Triple(PrayerWaqt.ISHA, strings.prayerIshaLabel, snapshot.ishaMinutesLocal),
                    )
                    items.forEach { (waqt, label, mins) ->
                        val isNext = snapshot.nextWaqt == waqt
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isNext) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isNext) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                )
                                Text(
                                    text = SolarCalculator.formatMinutesAmPm(mins).substringBefore(" "),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isNext) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "${strings.prayerOfflineBadge} • ${strings.prayerTapDetailsHint}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (showDetailDialog) {
        PrayerScheduleDetailDialog(
            locationLabel = locationLabel,
            selectedPresetKey = selectedPresetKey,
            snapshot = snapshot,
            onSelectPreset = { preset ->
                OpenMeteoWeatherClient.saveSelectedLocation(context, preset.key, preset.lat, preset.lon)
            },
            onToggleHanafi = { enabled ->
                OpenMeteoWeatherClient.saveHanafiAsr(context, enabled)
            },
            onDismiss = { showDetailDialog = false },
        )
    }
}

@Composable
private fun PrayerScheduleDetailDialog(
    locationLabel: String,
    selectedPresetKey: String,
    snapshot: PrayerTimesSnapshot,
    onSelectPreset: (com.example.data.weather.CityLocationPreset) -> Unit,
    onToggleHanafi: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = rememberAppStrings()
    val clipboardManager = LocalClipboardManager.current
    var copiedBanner by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Mosque, contentDescription = null, tint = Color(0xFF047857))
                Column {
                    Text(
                        text = "${strings.prayerCardTitle} • $locationLabel",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = strings.prayerOfflineBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val rows = listOf(
                    Triple(strings.prayerSehriEndLabel + " / " + strings.prayerFajrLabel, SolarCalculator.formatMinutesAmPm(snapshot.fajrMinutesLocal), snapshot.nextWaqt == PrayerWaqt.FAJR),
                    Triple(strings.prayerSunriseLabel, SolarCalculator.formatMinutesAmPm(snapshot.sunriseMinutesLocal), false),
                    Triple(strings.prayerDhuhrLabel, SolarCalculator.formatMinutesAmPm(snapshot.dhuhrMinutesLocal), snapshot.nextWaqt == PrayerWaqt.DHUHR),
                    Triple(strings.prayerAsrLabel, SolarCalculator.formatMinutesAmPm(snapshot.asrMinutesLocal), snapshot.nextWaqt == PrayerWaqt.ASR),
                    Triple(strings.prayerMaghribLabel + " / " + strings.prayerIftarLabel, SolarCalculator.formatMinutesAmPm(snapshot.maghribMinutesLocal), snapshot.nextWaqt == PrayerWaqt.MAGHRIB),
                    Triple(strings.prayerIshaLabel, SolarCalculator.formatMinutesAmPm(snapshot.ishaMinutesLocal), snapshot.nextWaqt == PrayerWaqt.ISHA),
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        rows.forEachIndexed { idx, (label, timeStr, isNext) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (isNext) "• $label" else label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = timeStr,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            if (idx < rows.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                            }
                        }
                    }
                }

                // Hanafi Asr toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (snapshot.hanafiAsr) strings.prayerHanafiAsrLabel else strings.prayerStandardAsrLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    Switch(
                        checked = snapshot.hanafiAsr,
                        onCheckedChange = onToggleHanafi,
                        modifier = Modifier.testTag("prayer_hanafi_switch"),
                    )
                }

                // City chips synced with Weather card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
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
                        text = "✅ ${strings.prayerCopiedNotice}",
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
                            appendLine("🕌 ${strings.prayerCardTitle} ($locationLabel)")
                            appendLine("• ${strings.prayerSehriEndLabel} (${strings.prayerFajrLabel}): ${SolarCalculator.formatMinutesAmPm(snapshot.fajrMinutesLocal)}")
                            appendLine("• ${strings.prayerSunriseLabel}: ${SolarCalculator.formatMinutesAmPm(snapshot.sunriseMinutesLocal)}")
                            appendLine("• ${strings.prayerDhuhrLabel}: ${SolarCalculator.formatMinutesAmPm(snapshot.dhuhrMinutesLocal)}")
                            appendLine("• ${strings.prayerAsrLabel}: ${SolarCalculator.formatMinutesAmPm(snapshot.asrMinutesLocal)}")
                            appendLine("• ${strings.prayerMaghribLabel} (${strings.prayerIftarLabel}): ${SolarCalculator.formatMinutesAmPm(snapshot.maghribMinutesLocal)}")
                            append("• ${strings.prayerIshaLabel}: ${SolarCalculator.formatMinutesAmPm(snapshot.ishaMinutesLocal)}")
                        }
                        clipboardManager.setText(AnnotatedString(summary))
                        copiedBanner = true
                    },
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.prayerCopyScheduleBtn)
                }
                TextButton(onClick = onDismiss) {
                    Text(strings.okLabel)
                }
            }
        },
    )
}

private fun waqtLabel(waqt: PrayerWaqt, strings: com.example.ui.theme.AppStrings): String = when (waqt) {
    PrayerWaqt.FAJR -> strings.prayerFajrLabel
    PrayerWaqt.DHUHR -> strings.prayerDhuhrLabel
    PrayerWaqt.ASR -> strings.prayerAsrLabel
    PrayerWaqt.MAGHRIB -> strings.prayerMaghribLabel
    PrayerWaqt.ISHA -> strings.prayerIshaLabel
}

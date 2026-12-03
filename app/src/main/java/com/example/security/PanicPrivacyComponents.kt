package com.example.security

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.rememberAppStrings
import kotlin.math.sqrt

object ShakeDetectorMath {
    private const val EARTH_GRAVITY = 9.80665f

    fun computeGForce(x: Float, y: Float, z: Float): Float {
        val mag = sqrt((x * x + y * y + z * z).toDouble()).toFloat()
        return mag / EARTH_GRAVITY
    }
}

class ShakeDetectorState(
    private val thresholdG: Float = 2.65f,
    private val requiredSpikes: Int = 2,
    private val windowMs: Long = 750L,
    private val cooldownMs: Long = 1_500L,
    private val minSpikeSpacingMs: Long = 120L,
) {
    private var spikeCount = 0
    private var windowStartMs = 0L
    private var lastSpikeMs = 0L
    private var lastTriggeredMs = -1_000_000L

    fun onAcceleration(x: Float, y: Float, z: Float, timestampMs: Long): Boolean {
        if (timestampMs - lastTriggeredMs < cooldownMs) return false
        val gForce = ShakeDetectorMath.computeGForce(x, y, z)
        if (gForce < thresholdG) {
            if (spikeCount > 0 && timestampMs - windowStartMs > windowMs) {
                spikeCount = 0
            }
            return false
        }
        if (timestampMs - lastSpikeMs < minSpikeSpacingMs) {
            return false
        }
        lastSpikeMs = timestampMs
        if (spikeCount == 0 || timestampMs - windowStartMs > windowMs) {
            windowStartMs = timestampMs
            spikeCount = 1
        } else {
            spikeCount++
        }
        if (spikeCount >= requiredSpikes) {
            spikeCount = 0
            lastTriggeredMs = timestampMs
            return true
        }
        return false
    }

    fun reset() {
        spikeCount = 0
        windowStartMs = 0L
        lastSpikeMs = 0L
    }
}

private data class StudyFormulaNote(
    val title: String,
    val body: String,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PanicDecoyOverlay(
    onExitDecoy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = rememberAppStrings()
    var scratchpad by remember {
        mutableStateOf(
            if (strings.isBangla) "অধ্যায় ৪: গতিসূত্র ও তাপগতিবিদ্যা অনুশীলন..."
            else "Chapter 4: Kinematics & Thermodynamics quick review..."
        )
    }
    var selectedUnitMode by remember { mutableIntStateOf(0) }
    var showHoldHint by remember { mutableStateOf(false) }

    // Prevent hardware back from accidentally uncovering chats behind the decoy
    BackHandler(enabled = true) {
        showHoldHint = true
    }

    val formulaCards = remember(strings.isBangla) {
        if (strings.isBangla) {
            listOf(
                StudyFormulaNote("গতিসূত্র (Kinematics)", "v = u + at  |  s = ut + ½at²  |  v² = u² + 2as"),
                StudyFormulaNote("শক্তি ও ক্ষমতা", "Ek = ½mv²  |  Ep = mgh  |  P = W / t"),
                StudyFormulaNote("ওহমের সূত্র ও রোধ", "V = IR  |  P = VI = I²R  |  শ্রেণি: R = R₁ + R₂"),
                StudyFormulaNote("গুরুত্বপূর্ণ একক", "1 km = 1000 m  |  1 N = 1 kg·m/s²  |  0°C = 273.15 K"),
            )
        } else {
            listOf(
                StudyFormulaNote("Kinematics Equations", "v = u + at  |  s = ut + ½at²  |  v² = u² + 2as"),
                StudyFormulaNote("Work, Energy & Power", "Ek = ½mv²  |  Ep = mgh  |  P = W / t"),
                StudyFormulaNote("Ohm's Law & Circuits", "V = IR  |  P = VI = I²R  |  Series: R = R₁ + R₂"),
                StudyFormulaNote("SI Unit Conversions", "1 km = 1000 m  |  1 N = 1 kg·m/s²  |  0°C = 273.15 K"),
            )
        }
    }

    val unitCheatSheet = when (selectedUnitMode) {
        0 -> if (strings.isBangla) "০°C = ৩২°F  |  ২৫°C = ৭৭°F  |  ১০০°C = ২১২°F" else "0°C = 32°F  |  25°C = 77°F  |  100°C = 212°F"
        1 -> if (strings.isBangla) "১ কিমি = ০.৬২১ মাইল  |  ১ ইঞ্চি = ২.৫৪ সেমি" else "1 km = 0.621 mi  |  1 inch = 2.54 cm  |  1 ft = 30.48 cm"
        else -> if (strings.isBangla) "১ কেজি = ২.২০৫ পাউন্ড  |  ১ লিটার = ১০০০ মিলি" else "1 kg = 2.205 lb  |  1 L = 1000 mL  |  1 atm = 101.325 kPa"
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag("panic_decoy_overlay"),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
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
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EditNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Column {
                            Text(
                                text = strings.panicDecoyTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = strings.panicDecoySubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .combinedClickable(
                                onClick = { showHoldHint = true },
                                onLongClick = onExitDecoy,
                            )
                            .padding(10.dp)
                            .testTag("panic_decoy_exit_target"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = strings.panicDecoyHoldHint,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            if (showHoldHint) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = strings.panicDecoyHoldHint,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = scratchpad,
                    onValueChange = { scratchpad = it },
                    label = { Text(if (strings.isBangla) "রাফ নোট" else "Rough Notes") },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedUnitMode == 0,
                            onClick = { selectedUnitMode = 0 },
                            label = { Text("°C ↔ °F") },
                        )
                        FilterChip(
                            selected = selectedUnitMode == 1,
                            onClick = { selectedUnitMode = 1 },
                            label = { Text("km ↔ mi") },
                        )
                        FilterChip(
                            selected = selectedUnitMode == 2,
                            onClick = { selectedUnitMode = 2 },
                            label = { Text("kg ↔ lb") },
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = unitCheatSheet,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }

            items(formulaCards) { note ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = note.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = note.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

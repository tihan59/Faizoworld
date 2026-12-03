package com.example.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ChatMessage
import com.example.ui.theme.rememberAppStrings
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class CountdownBreakdown(
    val days: Long,
    val hours: Long,
    val minutes: Long,
    val seconds: Long,
    val isReached: Boolean,
)

fun computeCountdownBreakdown(targetMillis: Long, nowMillis: Long): CountdownBreakdown {
    val diffMs = targetMillis - nowMillis
    if (diffMs <= 0L) {
        return CountdownBreakdown(0L, 0L, 0L, 0L, isReached = true)
    }
    val totalSec = diffMs / 1000L
    val days = totalSec / 86_400L
    val hours = (totalSec % 86_400L) / 3_600L
    val minutes = (totalSec % 3_600L) / 60L
    val seconds = totalSec % 60L
    return CountdownBreakdown(days, hours, minutes, seconds, isReached = false)
}

@Composable
fun CountdownMessageContent(
    message: ChatMessage,
    isMine: Boolean,
    modifier: Modifier = Modifier,
) {
    val strings = rememberAppStrings()
    val targetMillis = message.countdownTargetMillis ?: System.currentTimeMillis()
    val emoji = message.countdownEmoji?.takeIf { it.isNotBlank() } ?: "⏳"

    // Isolated 1-second ticker scoped strictly inside this single message card
    var nowMillis by remember(message.id, targetMillis) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(message.id, targetMillis) {
        nowMillis = System.currentTimeMillis()
        while (targetMillis > System.currentTimeMillis()) {
            delay(1_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val breakdown = remember(targetMillis, nowMillis) {
        computeCountdownBreakdown(targetMillis, nowMillis)
    }
    val formattedTargetDate = remember(targetMillis) {
        SimpleDateFormat("EEE, dd MMM • hh:mm a", Locale.getDefault()).format(Date(targetMillis))
    }

    val primaryText = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
    val subText = if (isMine) Color.White.copy(alpha = 0.82f) else MaterialTheme.colorScheme.onSurfaceVariant
    val tileBg = if (isMine) Color.White.copy(alpha = 0.18f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
    val tileTextColor = if (isMine) Color.White else MaterialTheme.colorScheme.onPrimaryContainer

    Column(
        modifier = modifier.widthIn(min = 210.dp, max = 270.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = if (breakdown.isReached) {
                    Color(0xFF10B981).copy(alpha = if (isMine) 0.35f else 0.18f)
                } else {
                    if (isMine) Color.White.copy(alpha = 0.22f) else MaterialTheme.colorScheme.secondaryContainer
                },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = if (breakdown.isReached) Icons.Rounded.CheckCircle else Icons.Rounded.Event,
                        contentDescription = null,
                        tint = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = if (breakdown.isReached) strings.countdownStartedBadge else strings.countdownLiveBadge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isMine) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(text = emoji, fontSize = 24.sp)
            Text(
                text = message.text,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = primaryText,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val units = listOf(
                breakdown.days to strings.countdownDaysShort,
                breakdown.hours to strings.countdownHoursShort,
                breakdown.minutes to strings.countdownMinsShort,
                breakdown.seconds to strings.countdownSecsShort,
            )
            units.forEach { (value, unitLabel) ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = tileBg,
                    modifier = Modifier.weight(1f),
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 7.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = String.format(Locale.US, "%02d", value.coerceAtLeast(0L)),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = tileTextColor,
                        )
                        Text(
                            text = unitLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = tileTextColor.copy(alpha = 0.85f),
                        )
                    }
                }
            }
        }

        Text(
            text = "📅 $formattedTargetDate",
            style = MaterialTheme.typography.labelSmall,
            color = subText,
        )
    }
}

@Composable
fun CreateCountdownDialog(
    onDismiss: () -> Unit,
    onConfirm: (eventTitle: String, targetMillis: Long, emoji: String) -> Unit,
) {
    val context = LocalContext.current
    val strings = rememberAppStrings()
    var title by remember { mutableStateOf("") }
    var selectedEmoji by remember { mutableStateOf("⏳") }
    var targetMillis by remember {
        mutableLongStateOf(System.currentTimeMillis() + 24 * 3_600_000L)
    }

    val emojiChoices = remember { listOf("⏳", "📚", "✈️", "🏏", "🎂", "🎉", "🕌", "💍") }
    val formattedChosen = remember(targetMillis) {
        SimpleDateFormat("EEE, dd MMM yyyy • hh:mm a", Locale.getDefault()).format(Date(targetMillis))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(selectedEmoji, fontSize = 22.sp)
                Text(
                    text = strings.countdownDialogTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    emojiChoices.forEach { emoji ->
                        FilterChip(
                            selected = selectedEmoji == emoji,
                            onClick = { selectedEmoji = emoji },
                            label = { Text(emoji, fontSize = 16.sp) },
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    label = { Text(strings.countdownEventTitleLabel) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("countdown_title_input"),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = false,
                        onClick = { targetMillis = System.currentTimeMillis() + 2 * 3_600_000L },
                        label = { Text(strings.countdownPresetHours2) },
                    )
                    FilterChip(
                        selected = false,
                        onClick = { targetMillis = System.currentTimeMillis() + 24 * 3_600_000L },
                        label = { Text(strings.countdownPresetDays1) },
                    )
                    FilterChip(
                        selected = false,
                        onClick = { targetMillis = System.currentTimeMillis() + 7L * 24 * 3_600_000L },
                        label = { Text(strings.countdownPresetDays7) },
                    )
                }

                OutlinedButton(
                    onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = targetMillis }
                        DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                val picked = Calendar.getInstance().apply {
                                    set(y, m, d, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), 0)
                                }
                                TimePickerDialog(
                                    context,
                                    { _, h, min ->
                                        picked.set(Calendar.HOUR_OF_DAY, h)
                                        picked.set(Calendar.MINUTE, min)
                                        picked.set(Calendar.SECOND, 0)
                                        targetMillis = picked.timeInMillis.coerceIn(
                                            946_684_800_000L,
                                            4_102_444_800_000L,
                                        )
                                    },
                                    cal.get(Calendar.HOUR_OF_DAY),
                                    cal.get(Calendar.MINUTE),
                                    false,
                                ).show()
                            },
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH),
                            cal.get(Calendar.DAY_OF_MONTH),
                        ).show()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("countdown_pick_datetime_button"),
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.countdownPickDateTime)
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "📅 $formattedChosen",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = title.trim()
                    if (clean.isNotBlank()) {
                        onConfirm(clean, targetMillis, selectedEmoji)
                    }
                },
                enabled = title.trim().isNotBlank(),
                modifier = Modifier.testTag("send_countdown_button"),
            ) {
                Text(strings.countdownSendBtn)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        },
    )
}

enum class ChatPinMode {
    SETUP_NEW,
    VERIFY,
}

@Composable
fun ChatPinDialog(
    mode: ChatPinMode,
    canUseBiometric: Boolean = false,
    onUseBiometricClick: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onVerifyPin: (String) -> Boolean,
    onSetupPin: (String) -> Unit,
) {
    val strings = rememberAppStrings()
    var pinInput by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = if (mode == ChatPinMode.SETUP_NEW) strings.chatPinSetupTitle else strings.chatPinVerifyTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (mode == ChatPinMode.SETUP_NEW) strings.chatPinSetupBody else strings.lockedFolderSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { next ->
                        val digits = next.filter { it.isDigit() }.take(4)
                        pinInput = digits
                        errorText = null
                    },
                    label = { Text(strings.chatPinPlaceholder) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    isError = errorText != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_pin_input"),
                )
                if (errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (mode == ChatPinMode.VERIFY && canUseBiometric && onUseBiometricClick != null) {
                    OutlinedButton(
                        onClick = onUseBiometricClick,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.unlockChatBtn)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (pinInput.length != 4) {
                        errorText = strings.chatPinInvalidError
                        return@Button
                    }
                    if (mode == ChatPinMode.SETUP_NEW) {
                        onSetupPin(pinInput)
                    } else {
                        if (!onVerifyPin(pinInput)) {
                            errorText = strings.chatPinWrongError
                        }
                    }
                },
                enabled = pinInput.length == 4,
                modifier = Modifier.testTag("chat_pin_confirm_button"),
            ) {
                Text(strings.okLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        },
    )
}

@Composable
fun LockedPrivacyOverlay(
    title: String,
    subtitle: String,
    buttonLabel: String,
    onUnlockClick: () -> Unit,
    buttonTestTag: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.widthIn(max = 340.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = onUnlockClick,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(buttonTestTag),
            ) {
                Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(buttonLabel)
            }
        }
    }
}

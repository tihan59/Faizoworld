package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.rememberAppStrings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleMessageDialog(
    initialText: String,
    onConfirmSchedule: (text: String, scheduledAtMillis: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = rememberAppStrings()
    var messageText by remember(initialText) { mutableStateOf(initialText.take(1000)) }
    var selectedTimestampMs by remember {
        mutableLongStateOf(System.currentTimeMillis() + 15L * 60_000L)
    }
    var selectedPreset by remember { mutableStateOf("15m") }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var pickedYearMonthDay by remember { mutableStateOf<Triple<Int, Int, Int>?>(null) }

    val formattedTime = remember(selectedTimestampMs) {
        SimpleDateFormat("EEE, MMM d • hh:mm a", Locale.getDefault()).format(Date(selectedTimestampMs))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(strings.scheduleDialogTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = messageText,
                    onValueChange = { messageText = it.take(1000) },
                    label = { Text(strings.scheduleTextLabel) },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("schedule_message_text_input"),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = selectedPreset == "15m",
                        onClick = {
                            selectedPreset = "15m"
                            selectedTimestampMs = System.currentTimeMillis() + 15L * 60_000L
                        },
                        label = { Text(strings.schedulePreset15Min) },
                    )
                    FilterChip(
                        selected = selectedPreset == "1h",
                        onClick = {
                            selectedPreset = "1h"
                            selectedTimestampMs = System.currentTimeMillis() + 60L * 60_000L
                        },
                        label = { Text(strings.schedulePreset1Hour) },
                    )
                    FilterChip(
                        selected = selectedPreset == "evening",
                        onClick = {
                            selectedPreset = "evening"
                            selectedTimestampMs = nextOccurrenceOfHourMinute(21, 0)
                        },
                        label = { Text(strings.schedulePresetEvening) },
                    )
                    FilterChip(
                        selected = selectedPreset == "morning",
                        onClick = {
                            selectedPreset = "morning"
                            selectedTimestampMs = nextOccurrenceOfHourMinute(9, 0, forceNextDay = true)
                        },
                        label = { Text(strings.schedulePresetMorning) },
                    )
                }

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("schedule_custom_datetime_btn"),
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.schedulePickCustomTime)
                }

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = formattedTime,
                        style = MaterialTheme.typography.labelLarge,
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
                    val safeMs = selectedTimestampMs.coerceAtLeast(System.currentTimeMillis() + 10_000L)
                    onConfirmSchedule(messageText.trim(), safeMs)
                },
                enabled = messageText.trim().isNotEmpty(),
                modifier = Modifier.testTag("schedule_confirm_button"),
            ) {
                Text(strings.scheduleConfirmBtn)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        },
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedTimestampMs,
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                            timeInMillis = datePickerState.selectedDateMillis ?: System.currentTimeMillis()
                        }
                        pickedYearMonthDay = Triple(
                            utcCal.get(Calendar.YEAR),
                            utcCal.get(Calendar.MONTH),
                            utcCal.get(Calendar.DAY_OF_MONTH),
                        )
                        showDatePicker = false
                        showTimePicker = true
                    },
                ) {
                    Text(strings.okLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(strings.cancel)
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val curCal = remember(selectedTimestampMs) {
            Calendar.getInstance().apply { timeInMillis = selectedTimestampMs }
        }
        val timePickerState = rememberTimePickerState(
            initialHour = curCal.get(Calendar.HOUR_OF_DAY),
            initialMinute = curCal.get(Calendar.MINUTE),
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(strings.schedulePickCustomTime, style = MaterialTheme.typography.titleMedium) },
            text = {
                TimePicker(state = timePickerState)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cal = Calendar.getInstance().apply {
                            val ymd = pickedYearMonthDay
                            if (ymd != null) {
                                set(Calendar.YEAR, ymd.first)
                                set(Calendar.MONTH, ymd.second)
                                set(Calendar.DAY_OF_MONTH, ymd.third)
                            }
                            set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                            set(Calendar.MINUTE, timePickerState.minute)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        selectedPreset = "custom"
                        selectedTimestampMs = cal.timeInMillis.coerceAtLeast(System.currentTimeMillis() + 30_000L)
                        showTimePicker = false
                    },
                ) {
                    Text(strings.okLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(strings.cancel)
                }
            },
        )
    }
}

private fun nextOccurrenceOfHourMinute(
    hourOfDay: Int,
    minute: Int,
    forceNextDay: Boolean = false,
): Long {
    val now = System.currentTimeMillis()
    val cal = Calendar.getInstance().apply {
        timeInMillis = now
        set(Calendar.HOUR_OF_DAY, hourOfDay)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        if (forceNextDay || timeInMillis <= now + 60_000L) {
            add(Calendar.DAY_OF_MONTH, 1)
        }
    }
    return cal.timeInMillis
}

package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.HeadsetMic
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScheduleSend
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AudioRouteOption
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.MAX_GROUP_MESH_PARTICIPANTS
import com.example.data.model.PendingMediaUpload
import com.example.data.model.ReportReason
import com.example.data.model.VoiceCallSession
import com.example.ui.theme.AppStrings
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.rememberAppStrings

/**
 * Bilingual English + Bangla matcher for missed, cancelled, or declined CALL_LOG entries.
 */
fun isMissedOrDeclinedCallLog(text: String): Boolean {
    return text.contains("Missed", ignoreCase = true) ||
        text.contains("Declined", ignoreCase = true) ||
        text.contains("মিসড") ||
        text.contains("বাতিল") ||
        text.contains("প্রত্যাখ্যাত")
}

/**
 * Bilingual English + Bangla matcher for video call log icon styling.
 */
fun isVideoCallLog(text: String): Boolean {
    return text.contains("video", ignoreCase = true) ||
        text.contains("ভিডিও")
}

private val CALL_LOG_DURATION_REGEX = Regex("\\(([0-9:]+)\\)")

fun localizedCallLogDisplay(rawText: String, isBangla: Boolean): String {
    val trimmed = rawText.trim()
    if (trimmed.isBlank()) return rawText
    val durationMatch = CALL_LOG_DURATION_REGEX.find(trimmed)?.groupValues?.getOrNull(1)
    val isMissed = trimmed.contains("Missed", ignoreCase = true) || trimmed.contains("মিসড")
    val isDeclined = trimmed.contains("Declined", ignoreCase = true) ||
        trimmed.contains("প্রত্যাখ্যাত") ||
        trimmed.contains("বাতিল")
    val isVideo = isVideoCallLog(trimmed)
    val isGroup = trimmed.contains("Group", ignoreCase = true) || trimmed.contains("গ্রুপ")

    return when {
        isMissed && isVideo -> if (isBangla) "মিসড ভিডিও কল" else "Missed video call"
        isMissed -> if (isBangla) "মিসড ভয়েস কল" else "Missed voice call"
        isDeclined && isVideo -> if (isBangla) "প্রত্যাখ্যাত ভিডিও কল" else "Declined video call"
        isDeclined -> if (isBangla) "প্রত্যাখ্যাত ভয়েস কল" else "Declined voice call"
        durationMatch != null && isGroup ->
            if (isBangla) "গ্রুপ ভয়েস কল ($durationMatch)" else "Group voice call ($durationMatch)"
        durationMatch != null && isVideo ->
            if (isBangla) "ভিডিও কল ($durationMatch)" else "Video call ($durationMatch)"
        durationMatch != null ->
            if (isBangla) "ভয়েস কল ($durationMatch)" else "Voice call ($durationMatch)"
        else -> rawText
    }
}

fun audioRouteLabel(route: AudioRouteOption, strings: AppStrings): String = when (route) {
    AudioRouteOption.BLUETOOTH -> strings.routeBluetoothLabel
    AudioRouteOption.WIRED_HEADSET -> strings.routeHeadsetLabel
    AudioRouteOption.SPEAKER -> strings.routeSpeakerLabel
    AudioRouteOption.EARPIECE -> strings.routeEarpieceLabel
}

fun audioRouteIcon(route: AudioRouteOption): ImageVector = when (route) {
    AudioRouteOption.BLUETOOTH -> Icons.Rounded.BluetoothAudio
    AudioRouteOption.WIRED_HEADSET -> Icons.Rounded.HeadsetMic
    AudioRouteOption.SPEAKER -> Icons.AutoMirrored.Rounded.VolumeUp
    AudioRouteOption.EARPIECE -> Icons.Rounded.PhoneInTalk
}

@Composable
fun OfflineConnectivityBanner(
    isOnline: Boolean,
    modifier: Modifier = Modifier,
) {
    val strings = rememberAppStrings()
    AnimatedVisibility(
        visible = !isOnline,
        modifier = modifier,
    ) {
        Surface(
            color = Color(0xFFB45309),
            contentColor = Color.White,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("offline_connectivity_banner"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.WifiOff,
                    contentDescription = strings.offlineBannerTitle,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.offlineBannerTitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Text(
                        text = strings.offlineBannerSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun ScrollToBottomUnreadPill(
    visible: Boolean,
    unreadBelowCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = rememberAppStrings()
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(),
        exit = fadeOut() + scaleOut(),
        modifier = modifier,
    ) {
        Surface(
            onClick = onClick,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = RoundedCornerShape(50),
            shadowElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("scroll_to_bottom_pill"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (unreadBelowCount > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text = if (unreadBelowCount > 99) "99+" else "$unreadBelowCount ${strings.newMessagesBadgeSuffix}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.ArrowDownward,
                    contentDescription = strings.scrollToBottomDesc,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun PendingMediaUploadBubble(
    upload: PendingMediaUpload,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = rememberAppStrings()
    val pct = (upload.progress * 100).toInt().coerceIn(0, 100)

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Surface(
            color = if (upload.isFailed) ErrorRose.copy(alpha = 0.14f)
            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(
                1.dp,
                if (upload.isFailed) ErrorRose.copy(alpha = 0.5f)
                else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
            ),
            modifier = Modifier
                .widthIn(max = 300.dp)
                .testTag("pending_upload_card_${upload.localId}"),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val activeIcon = when {
                        upload.isFailed -> Icons.Rounded.ErrorOutline
                        upload.messageType == com.example.data.model.MessageType.TEMP_NOTE -> Icons.Rounded.Timer
                        upload.isTextBased() -> Icons.Rounded.ScheduleSend
                        else -> Icons.Rounded.CloudUpload
                    }
                    Icon(
                        imageVector = activeIcon,
                        contentDescription = null,
                        tint = if (upload.isFailed) ErrorRose else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (upload.isTextBased()) upload.rawText.ifBlank { upload.displayName } else upload.displayName,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = if (upload.isTextBased()) 3 else 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .size(28.dp)
                            .testTag("cancel_upload_${upload.localId}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = strings.cancelUploadAction,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                if (upload.isFailed) {
                    Text(
                        text = upload.errorMessage ?: if (upload.isTextBased()) strings.sendFailedLabel else strings.uploadFailedLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = ErrorRose,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    OutlinedButton(
                        onClick = onRetry,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("retry_upload_${upload.localId}"),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.retryUploadAction, style = MaterialTheme.typography.labelMedium)
                    }
                } else if (upload.isTextBased()) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(50)),
                    )
                    Text(
                        text = strings.sendingMessageLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                } else {
                    LinearProgressIndicator(
                        progress = { upload.progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                    )
                    Text(
                        text = "${strings.uploadingPctLabel} $pct%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StarredMessagesSheet(
    starredMessages: List<ChatMessage>,
    onJumpToMessage: (String) -> Unit,
    onUnstar: (ChatMessage) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = rememberAppStrings()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = null,
                    tint = Color(0xFFF59E0B),
                )
                Text(
                    text = strings.starredMessagesTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (starredMessages.isEmpty()) {
                Text(
                    text = strings.noStarredMessages,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 18.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .testTag("starred_messages_list"),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(starredMessages, key = { it.id }) { msg ->
                        SoftElevatedCard(
                            onClick = {
                                onDismiss()
                                onJumpToMessage(msg.id)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${msg.senderName} • ${formatRelativeTime(msg.createdAt, strings.isBangla)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = msg.text.ifBlank { msg.fileName ?: strings.sharedMediaTitle },
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = { onUnstar(msg) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("unstar_button_${msg.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.StarOutline,
                                        contentDescription = strings.unstarMessageAction,
                                        tint = Color(0xFFF59E0B),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
fun ReportAbuseDialog(
    targetTitle: String,
    snippet: String?,
    isSubmitting: Boolean = false,
    onSubmit: (ReportReason, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = rememberAppStrings()
    var selectedReason by remember { mutableStateOf(ReportReason.SPAM) }
    var details by remember { mutableStateOf("") }

    val reasons = listOf(
        ReportReason.SPAM to strings.reportReasonSpam,
        ReportReason.HARASSMENT to strings.reportReasonHarassment,
        ReportReason.INAPPROPRIATE to strings.reportReasonInappropriate,
        ReportReason.IMPERSONATION to strings.reportReasonImpersonation,
        ReportReason.OTHER to strings.reportReasonOther,
    )

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Rounded.Flag,
                contentDescription = null,
                tint = ErrorRose,
            )
        },
        title = {
            Text(
                text = strings.reportDialogTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = targetTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (!snippet.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = snippet,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
                reasons.forEach { (reason, label) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = !isSubmitting) { selectedReason = reason }
                            .padding(vertical = 2.dp),
                    ) {
                        RadioButton(
                            selected = selectedReason == reason,
                            onClick = { if (!isSubmitting) selectedReason = reason },
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it.take(300) },
                    placeholder = { Text(strings.reportDetailsPlaceholder) },
                    maxLines = 3,
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("report_details_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedReason, details) },
                enabled = !isSubmitting,
                modifier = Modifier.testTag("submit_report_button"),
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = Color.White,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(strings.submitReportAction)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text(strings.cancel)
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioRoutePickerSheet(
    routes: List<AudioRouteOption>,
    activeRoute: AudioRouteOption,
    onSelectRoute: (AudioRouteOption) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = rememberAppStrings()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = strings.audioRouteTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            routes.forEach { route ->
                val isSelected = route == activeRoute
                SoftElevatedCard(
                    onClick = {
                        onSelectRoute(route)
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("audio_route_${route.name.lowercase()}"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = audioRouteIcon(route),
                            contentDescription = null,
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = audioRouteLabel(route, strings),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.weight(1f),
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = strings.activeLabel,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GroupMeshParticipantsGrid(
    call: VoiceCallSession,
    conversation: Conversation,
    connectedPeerUids: Set<String>,
    currentUserId: String,
) {
    val strings = rememberAppStrings()
    val participants = call.activeParticipantUids().take(MAX_GROUP_MESH_PARTICIPANTS)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Surface(
            color = Color(0xFF1E293B),
            shape = RoundedCornerShape(50),
        ) {
            Text(
                text = "${strings.groupCallMeshBadge} • ${participants.size}/$MAX_GROUP_MESH_PARTICIPANTS",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF38BDF8),
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            participants.forEach { uid ->
                val isSelf = uid == currentUserId
                val isMutedPeer = uid in call.mutedUids
                val isPeerConnected = isSelf || uid in connectedPeerUids
                val rawName = if (isSelf) {
                    strings.youSuffix
                } else {
                    conversation.memberNames[uid]?.trim()?.substringBefore(" ")?.ifBlank { strings.memberFallback }
                        ?: strings.memberFallback
                }
                Surface(
                    color = Color(0xFF1E293B),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isPeerConnected) SuccessEmerald.copy(alpha = 0.65f) else Color(0xFF334155),
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (isPeerConnected) SuccessEmerald else Color(0xFFF59E0B)),
                        )
                        Text(
                            text = if (isMutedPeer) "$rawName 🔇" else rawName,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

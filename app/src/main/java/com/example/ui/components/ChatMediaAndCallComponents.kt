package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.SurfaceTexture
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.view.TextureView
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.data.media.ChatFileMetadataReader
import com.example.data.media.ChatImageCodec
import com.example.data.media.SelectedFileMeta
import com.example.data.model.AudioRouteOption
import com.example.data.model.BanglishAssistResult
import com.example.data.model.ChatMessage
import com.example.data.model.ChatMood
import com.example.data.model.Conversation
import com.example.data.model.MessageType
import com.example.data.model.SmartReplyLanguage
import com.example.data.model.SmartReplyPair
import com.example.data.model.UiState
import com.example.data.model.VoiceCallSession
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.SentBubbleAccentDark
import com.example.ui.theme.SentBubbleAccentLight
import com.example.ui.theme.SentBubbleDark
import com.example.ui.theme.SentBubbleLight
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.rememberAppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.webrtc.EglBase
import org.webrtc.EglRenderer
import org.webrtc.GlRectDrawer
import org.webrtc.PeerConnection
import org.webrtc.VideoFrame
import org.webrtc.VideoSink
import org.webrtc.VideoTrack
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@Immutable
data class ChatMoodPalette(
    val backdropTop: Color,
    val backdropBottom: Color,
    val sentStart: Color,
    val sentEnd: Color,
    val accent: Color,
    val receivedBorder: Color,
)

@Composable
fun rememberChatMoodPalette(
    mood: ChatMood,
    quietFocusEnabled: Boolean,
): ChatMoodPalette {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.5f
    val effectiveMood = if (quietFocusEnabled) ChatMood.MIDNIGHT_FOCUS else mood

    return remember(effectiveMood, isDark, colorScheme) {
        when (effectiveMood) {
            ChatMood.INDIGO_SKY -> ChatMoodPalette(
                backdropTop = colorScheme.primary.copy(alpha = 0.05f),
                backdropBottom = colorScheme.secondary.copy(alpha = 0.06f),
                sentStart = if (isDark) SentBubbleDark else SentBubbleLight,
                sentEnd = if (isDark) SentBubbleAccentDark else SentBubbleAccentLight,
                accent = colorScheme.secondary,
                receivedBorder = colorScheme.secondary.copy(alpha = 0.25f),
            )

            ChatMood.DHAKA_SUNSET -> ChatMoodPalette(
                backdropTop = Color(0xFFF59E0B).copy(alpha = if (isDark) 0.10f else 0.08f),
                backdropBottom = Color(0xFFEC4899).copy(alpha = if (isDark) 0.08f else 0.06f),
                sentStart = Color(0xFF4338CA),
                sentEnd = Color(0xFFEA580C),
                accent = Color(0xFFF59E0B),
                receivedBorder = Color(0xFFF59E0B).copy(alpha = 0.35f),
            )

            ChatMood.EMERALD_TEA -> ChatMoodPalette(
                backdropTop = Color(0xFF10B981).copy(alpha = if (isDark) 0.10f else 0.08f),
                backdropBottom = colorScheme.secondary.copy(alpha = 0.07f),
                sentStart = Color(0xFF047857),
                sentEnd = Color(0xFF0284C7),
                accent = Color(0xFF10B981),
                receivedBorder = Color(0xFF10B981).copy(alpha = 0.32f),
            )

            ChatMood.LAVENDER_CALM -> ChatMoodPalette(
                backdropTop = Color(0xFF7C3AED).copy(alpha = if (isDark) 0.10f else 0.07f),
                backdropBottom = colorScheme.primary.copy(alpha = 0.06f),
                sentStart = Color(0xFF4F46E5),
                sentEnd = Color(0xFF7C3AED),
                accent = Color(0xFF8B5CF6),
                receivedBorder = Color(0xFF8B5CF6).copy(alpha = 0.32f),
            )

            ChatMood.MIDNIGHT_FOCUS -> ChatMoodPalette(
                backdropTop = Color(0xFF1E293B).copy(alpha = if (isDark) 0.30f else 0.07f),
                backdropBottom = colorScheme.primary.copy(alpha = 0.04f),
                sentStart = Color(0xFF334155),
                sentEnd = Color(0xFF3F51B5),
                accent = colorScheme.primary,
                receivedBorder = colorScheme.outlineVariant,
            )
        }
    }
}

@Composable
fun ThreadAnchorBanner(
    authorName: String,
    anchorText: String,
    onJumpToAnchor: () -> Unit,
    onClearAnchor: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = rememberAppStrings()
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onJumpToAnchor)
            .testTag("thread_anchor_banner"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Bookmark,
                contentDescription = strings.threadAnchorLabel,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${strings.threadAnchorLabel} • $authorName",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = anchorText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onClearAnchor,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = strings.cancel,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun VoiceCallBanner(
    call: VoiceCallSession,
    currentUserId: String,
    elapsedSeconds: Long,
    iceState: PeerConnection.IceConnectionState? = null,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onOpenCallModal: () -> Unit,
    onEndCall: () -> Unit,
) {
    val strings = rememberAppStrings()
    val isJoined = currentUserId in call.activeParticipantUids()
    val isIncoming = (call.isRinging() && call.callerId != currentUserId) ||
        (call.isConnected() && !isJoined && call.memberUids.size > 2)
    val isVideo = call.isVideoCall()
    val isIceLive = iceState == PeerConnection.IceConnectionState.CONNECTED ||
        iceState == PeerConnection.IceConnectionState.COMPLETED
    val iceLabel = when (iceState) {
        PeerConnection.IceConnectionState.CONNECTED,
        PeerConnection.IceConnectionState.COMPLETED -> if (isVideo) strings.webrtcLiveVideo else strings.webrtcLiveAudio
        PeerConnection.IceConnectionState.DISCONNECTED -> strings.webrtcReconnecting
        PeerConnection.IceConnectionState.FAILED -> strings.connectionIssue
        else -> strings.webrtcConnecting
    }
    Surface(
        color = if (call.isConnected()) SuccessEmerald.copy(alpha = 0.14f)
        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
        border = BorderStroke(
            width = 1.dp,
            color = if (call.isConnected()) SuccessEmerald.copy(alpha = 0.72f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isIncoming, onClick = onOpenCallModal)
            .testTag("voice_call_banner"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        if (call.isConnected()) SuccessEmerald
                        else MaterialTheme.colorScheme.primary
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.Call,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        isIncoming -> "${call.callerName} • ${if (isVideo) strings.incomingVideoCallTitle else strings.incomingCallTitle}"
                        call.isRinging() -> strings.callingViaFaizo
                        else -> "$iceLabel • ${formatDuration(elapsedSeconds)}"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isIncoming) {
                        if (isVideo) strings.incomingVideoCallSubtitle else strings.incomingCallSubtitle
                    } else {
                        if (isIceLive) strings.tapForCallControls else "$iceLabel • ${strings.tapForCallControls}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isIncoming) {
                Button(
                    onClick = onAccept,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessEmerald, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text(strings.acceptCall, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(6.dp))
                OutlinedButton(
                    onClick = onDecline,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, ErrorRose.copy(alpha = 0.45f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Text(strings.declineCall, color = ErrorRose, style = MaterialTheme.typography.labelMedium)
                }
            } else {
                IconButton(
                    onClick = onEndCall,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(ErrorRose),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CallEnd,
                        contentDescription = strings.endLabel,
                        tint = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
fun VoiceCallModalDialog(
    call: VoiceCallSession,
    conversationTitle: String,
    currentUserId: String,
    elapsedSeconds: Long,
    micLevel: Float,
    isSpeakerOn: Boolean,
    iceState: PeerConnection.IceConnectionState? = null,
    activeAudioRoute: AudioRouteOption? = null,
    availableAudioRoutes: List<AudioRouteOption> = emptyList(),
    onOpenAudioRoutePicker: (() -> Unit)? = null,
    conversation: Conversation? = null,
    connectedMeshPeerUids: Set<String> = emptySet(),
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onDismissMinimized: () -> Unit,
    onEndCall: () -> Unit,
) {
    val strings = rememberAppStrings()
    val isMuted = currentUserId in call.mutedUids
    val animatedScale by animateFloatAsState(
        targetValue = if (call.isConnected() && !isMuted) 1f + (micLevel * 0.22f) else 1f,
        label = "call_pulse",
    )
    val isIceLive = iceState == PeerConnection.IceConnectionState.CONNECTED ||
        iceState == PeerConnection.IceConnectionState.COMPLETED
    val iceLabel = when (iceState) {
        PeerConnection.IceConnectionState.CONNECTED,
        PeerConnection.IceConnectionState.COMPLETED -> strings.webrtcLiveAudio
        PeerConnection.IceConnectionState.DISCONNECTED -> strings.webrtcReconnecting
        PeerConnection.IceConnectionState.FAILED -> strings.connectionFailedNetwork
        else -> if (call.isRinging()) strings.ringingLabel else strings.webrtcConnecting
    }

    Dialog(
        onDismissRequest = onDismissMinimized,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = Color(0xFF0B1221),
            contentColor = Color.White,
            shape = RoundedCornerShape(30.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
            modifier = Modifier
                .padding(18.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF132242),
                                Color(0xFF0B1221),
                            )
                        )
                    )
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            color = Color(0xFF38BDF8).copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.35f)),
                        ) {
                            Text(
                                text = strings.faizoVoiceHeader,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF7DD3FC),
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            )
                        }
                        IconButton(
                            onClick = onDismissMinimized,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f)),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = strings.minimizeCallDesc, tint = Color.White)
                        }
                    }

                    Spacer(Modifier.height(22.dp))

                    Box(
                        modifier = Modifier
                            .size(124.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size((118 * animatedScale).dp)
                                .clip(CircleShape)
                                .background(Color(0xFF38BDF8).copy(alpha = if (isIceLive) 0.18f else 0.10f)),
                        )
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(Color(0xFF4F46E5), Color(0xFF0EA5E9)))
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(44.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    Text(
                        text = conversationTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(8.dp))

                    Surface(
                        color = if (isIceLive) SuccessEmerald.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(50),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isIceLive) Color(0xFF34D399) else Color(0xFF38BDF8)),
                            )
                            Text(
                                text = when {
                                    call.isRinging() -> strings.callingViaFaizo
                                    isMuted -> "${strings.muteLabel} • ${formatDuration(elapsedSeconds)}"
                                    else -> "$iceLabel • ${formatDuration(elapsedSeconds)}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isIceLive) Color(0xFF6EE7B7) else Color(0xFFCBD5E1),
                            )
                        }
                    }

                    if (conversation?.isGroup() == true) {
                        Spacer(Modifier.height(14.dp))
                        GroupMeshParticipantsGrid(
                            call = call,
                            conversation = conversation,
                            connectedPeerUids = connectedMeshPeerUids,
                            currentUserId = currentUserId,
                        )
                    }

                    Spacer(Modifier.height(28.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(22.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            IconButton(
                                onClick = onToggleMute,
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(CircleShape)
                                    .background(if (isMuted) Color(0xFF38BDF8) else Color(0xFF1E293B)),
                            ) {
                                Icon(
                                    imageVector = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                    contentDescription = if (isMuted) strings.unmuteLabel else strings.muteLabel,
                                    tint = if (isMuted) Color(0xFF0F172A) else Color.White,
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(if (isMuted) strings.unmuteLabel else strings.muteLabel, style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD5E1))
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            IconButton(
                                onClick = onEndCall,
                                modifier = Modifier
                                    .size(66.dp)
                                    .clip(CircleShape)
                                    .background(ErrorRose),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CallEnd,
                                    contentDescription = strings.endLabel,
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(strings.endLabel, style = MaterialTheme.typography.labelSmall, color = Color.White)
                        }

                        val resolvedRoute = activeAudioRoute
                        val routeActive = when (resolvedRoute) {
                            AudioRouteOption.BLUETOOTH,
                            AudioRouteOption.WIRED_HEADSET,
                            AudioRouteOption.SPEAKER -> true
                            AudioRouteOption.EARPIECE -> false
                            null -> isSpeakerOn
                        }
                        val routeIcon = if (resolvedRoute != null) audioRouteIcon(resolvedRoute) else Icons.AutoMirrored.Rounded.VolumeUp
                        val routeLabel = if (resolvedRoute != null) audioRouteLabel(resolvedRoute, strings) else strings.speakerLabel
                        val usePicker = onOpenAudioRoutePicker != null && availableAudioRoutes.size > 2

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            IconButton(
                                onClick = { if (usePicker) onOpenAudioRoutePicker?.invoke() else onToggleSpeaker() },
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(CircleShape)
                                    .background(if (routeActive) Color(0xFF38BDF8) else Color(0xFF1E293B))
                                    .testTag("call_audio_route_button"),
                            ) {
                                Icon(
                                    imageVector = routeIcon,
                                    contentDescription = routeLabel,
                                    tint = if (routeActive) Color(0xFF0F172A) else Color.White,
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(routeLabel, style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD5E1))
                        }
                    }
                }
            }
        }
    }
}

private class WebRtcTextureView(
    context: Context,
    name: String,
) : TextureView(context), TextureView.SurfaceTextureListener, VideoSink {
    private val eglRenderer = EglRenderer(name)
    private val eglLock = Any()

    @Volatile
    private var isInitialized = false

    @Volatile
    private var hasEglSurface = false

    private var attachedTrack: VideoTrack? = null
    private var currentMirror = false

    init {
        surfaceTextureListener = this
        // Keep TextureView opaque so WebRTC EGL video frames are never composited invisibly inside a Dialog
        isOpaque = true
    }

    fun initRenderer(eglContext: EglBase.Context) {
        synchronized(eglLock) {
            if (isInitialized) return
            runCatching {
                eglRenderer.init(eglContext, EglBase.CONFIG_PLAIN, GlRectDrawer())
                isInitialized = true
                eglRenderer.setMirror(currentMirror)
                val currentTexture = surfaceTexture
                if (isAvailable && currentTexture != null && !hasEglSurface) {
                    eglRenderer.createEglSurface(currentTexture)
                    hasEglSurface = true
                    updateAspectRatio(width, height)
                }
            }
        }
    }

    fun setMirror(mirror: Boolean) {
        currentMirror = mirror
        if (isInitialized) {
            runCatching { eglRenderer.setMirror(mirror) }
        }
    }

    fun attachVideoTrack(track: VideoTrack?) {
        val prev = attachedTrack
        if (prev === track) {
            return
        }
        prev?.let { old -> runCatching { old.removeSink(this) } }
        attachedTrack = track
        if (track != null && isInitialized) {
            runCatching { track.addSink(this) }
        }
    }

    fun releaseRenderer() {
        attachedTrack?.let { old -> runCatching { old.removeSink(this) } }
        attachedTrack = null
        surfaceTextureListener = null
        synchronized(eglLock) {
            if (isInitialized) {
                if (hasEglSurface) {
                    hasEglSurface = false
                    val latch = CountDownLatch(1)
                    runCatching {
                        eglRenderer.releaseEglSurface { latch.countDown() }
                        latch.await(150L, TimeUnit.MILLISECONDS)
                    }
                }
                isInitialized = false
                runCatching { eglRenderer.release() }
            }
        }
    }

    private fun updateAspectRatio(viewWidth: Int, viewHeight: Int) {
        if (isInitialized && viewWidth > 0 && viewHeight > 0) {
            runCatching {
                eglRenderer.setLayoutAspectRatio(viewWidth.toFloat() / viewHeight.toFloat())
            }
        }
    }

    override fun onFrame(frame: VideoFrame) {
        if (isInitialized && hasEglSurface) {
            runCatching { eglRenderer.onFrame(frame) }
        }
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        synchronized(eglLock) {
            if (isInitialized && !hasEglSurface) {
                runCatching {
                    eglRenderer.createEglSurface(surface)
                    hasEglSurface = true
                    updateAspectRatio(width, height)
                }
            }
        }
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        updateAspectRatio(width, height)
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        synchronized(eglLock) {
            if (isInitialized && hasEglSurface) {
                hasEglSurface = false
                val latch = CountDownLatch(1)
                runCatching {
                    eglRenderer.releaseEglSurface { latch.countDown() }
                    latch.await(150L, TimeUnit.MILLISECONDS)
                }
            }
        }
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
}

@Composable
fun WebRtcVideoView(
    eglContext: EglBase.Context?,
    videoTrack: VideoTrack?,
    mirror: Boolean,
    name: String,
    modifier: Modifier = Modifier,
) {
    if (eglContext != null) {
        key(eglContext, name) {
            AndroidView(
                factory = { ctx ->
                    WebRtcTextureView(ctx, name).apply {
                        initRenderer(eglContext)
                        setMirror(mirror)
                        attachVideoTrack(videoTrack)
                    }
                },
                update = { view ->
                    view.setMirror(mirror)
                    view.attachVideoTrack(videoTrack)
                },
                onRelease = { view ->
                    view.releaseRenderer()
                },
                modifier = modifier,
            )
        }
    }
}

@Composable
fun VideoCallModalDialog(
    call: VoiceCallSession,
    conversationTitle: String,
    currentUserId: String,
    elapsedSeconds: Long,
    isSpeakerOn: Boolean,
    isCameraEnabled: Boolean,
    isFrontCamera: Boolean,
    eglContext: EglBase.Context?,
    localVideoTrack: VideoTrack?,
    remoteVideoTrack: VideoTrack?,
    iceState: PeerConnection.IceConnectionState? = null,
    activeAudioRoute: AudioRouteOption? = null,
    availableAudioRoutes: List<AudioRouteOption> = emptyList(),
    onOpenAudioRoutePicker: (() -> Unit)? = null,
    onToggleMute: () -> Unit,
    onToggleCamera: () -> Unit,
    onSwitchCamera: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onDismissMinimized: () -> Unit,
    onEndCall: () -> Unit,
) {
    val strings = rememberAppStrings()
    val isMuted = currentUserId in call.mutedUids
    val isIceLive = iceState == PeerConnection.IceConnectionState.CONNECTED ||
        iceState == PeerConnection.IceConnectionState.COMPLETED
    val iceLabel = when (iceState) {
        PeerConnection.IceConnectionState.CONNECTED,
        PeerConnection.IceConnectionState.COMPLETED -> strings.webrtcLiveVideo
        PeerConnection.IceConnectionState.DISCONNECTED -> strings.webrtcReconnecting
        PeerConnection.IceConnectionState.FAILED -> strings.connectionFailedNetwork
        else -> if (call.isRinging()) strings.ringingLabel else strings.webrtcConnecting
    }

    Dialog(
        onDismissRequest = onDismissMinimized,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF060B18),
                            Color(0xFF0F172A),
                            Color(0xFF172554),
                        )
                    )
                )
                .testTag("video_call_modal"),
        ) {
            if (eglContext != null && remoteVideoTrack != null) {
                WebRtcVideoView(
                    eglContext = eglContext,
                    videoTrack = remoteVideoTrack,
                    mirror = false,
                    name = "FaizoRemoteVideo",
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(114.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF38BDF8).copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        UserAvatar(
                            name = conversationTitle,
                            colorIndex = 2L,
                            size = 94.dp,
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = conversationTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        color = Color.White.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(50),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isIceLive) Color(0xFF34D399) else Color(0xFF38BDF8)),
                            )
                            Text(
                                text = if (call.isRinging()) strings.callingViaFaizo else iceLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFE2E8F0),
                            )
                        }
                    }
                }
            }

            // Top frosted header bar
            Surface(
                color = Color(0xFF060B18).copy(alpha = 0.52f),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isIceLive) Color(0xFF34D399) else Color(0xFF38BDF8)),
                            )
                            Text(
                                text = if (isIceLive) "${strings.faizoVideoHeader} • $iceLabel" else strings.faizoVideoHeader,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF7DD3FC),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "$conversationTitle • ${if (call.isRinging()) strings.ringingLabel else formatDuration(elapsedSeconds)}",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = onDismissMinimized,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f)),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = strings.minimizeCallDesc,
                            tint = Color.White,
                        )
                    }
                }
            }

            // Picture-in-picture self camera preview rendered via TextureView inside Compose
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF0F172A),
                border = BorderStroke(
                    1.5.dp,
                    if (isCameraEnabled) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.22f),
                ),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 74.dp, end = 16.dp)
                    .size(width = 108.dp, height = 152.dp)
                    .testTag("local_video_pip"),
            ) {
                if (isCameraEnabled && eglContext != null && localVideoTrack != null) {
                    WebRtcVideoView(
                        eglContext = eglContext,
                        videoTrack = localVideoTrack,
                        mirror = isFrontCamera,
                        name = "FaizoLocalVideo",
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF1E293B)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VideocamOff,
                                contentDescription = strings.cameraOffLabel,
                                tint = Color(0xFF94A3B8),
                                modifier = Modifier.size(26.dp),
                            )
                            Text(
                                text = strings.cameraOffLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFCBD5E1),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Bottom video call controls dock
            Surface(
                color = Color(0xFF0B1221).copy(alpha = 0.90f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 18.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VideoCallControlButton(
                        icon = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        label = if (isMuted) strings.unmuteLabel else strings.muteLabel,
                        active = isMuted,
                        onClick = onToggleMute,
                    )
                    VideoCallControlButton(
                        icon = if (isCameraEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                        label = if (isCameraEnabled) strings.cameraOnLabel else strings.cameraOffLabel,
                        active = !isCameraEnabled,
                        onClick = onToggleCamera,
                    )
                    VideoCallControlButton(
                        icon = Icons.Rounded.Cameraswitch,
                        label = strings.flipCameraLabel,
                        active = false,
                        onClick = onSwitchCamera,
                    )
                    val resolvedVideoRoute = activeAudioRoute
                    val videoRouteActive = when (resolvedVideoRoute) {
                        AudioRouteOption.BLUETOOTH,
                        AudioRouteOption.WIRED_HEADSET,
                        AudioRouteOption.SPEAKER -> true
                        AudioRouteOption.EARPIECE -> false
                        null -> isSpeakerOn
                    }
                    val videoRouteIcon = if (resolvedVideoRoute != null) audioRouteIcon(resolvedVideoRoute) else Icons.AutoMirrored.Rounded.VolumeUp
                    val videoRouteLabel = if (resolvedVideoRoute != null) audioRouteLabel(resolvedVideoRoute, strings) else strings.speakerLabel
                    val useVideoPicker = onOpenAudioRoutePicker != null && availableAudioRoutes.size > 2

                    VideoCallControlButton(
                        icon = videoRouteIcon,
                        label = videoRouteLabel,
                        active = videoRouteActive,
                        onClick = { if (useVideoPicker) onOpenAudioRoutePicker?.invoke() else onToggleSpeaker() },
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(
                            onClick = onEndCall,
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(ErrorRose),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CallEnd,
                                contentDescription = strings.endLabel,
                                tint = Color.White,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(strings.endLabel, style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoCallControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(if (active) Color(0xFF38BDF8) else Color(0xFF1E293B)),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) Color(0xFF0F172A) else Color.White,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFE2E8F0),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun GlobalIncomingCallOverlay(
    callerName: String,
    conversationTitle: String,
    isVideo: Boolean = false,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = rememberAppStrings()
    Surface(
        color = Color(0xFF0F172A),
        contentColor = Color.White,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 10.dp,
        border = BorderStroke(1.5.dp, Color(0xFF38BDF8)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("global_incoming_call_card"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            UserAvatar(
                name = callerName.ifBlank { conversationTitle },
                colorIndex = 1L,
                size = 44.dp,
                isOnline = true,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = callerName.ifBlank { conversationTitle },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${if (isVideo) strings.incomingVideoCallTitle else strings.incomingCallTitle} • $conversationTitle",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF7DD3FC),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = onDecline,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(ErrorRose)
                    .testTag("global_decline_call_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CallEnd,
                    contentDescription = strings.declineCall,
                    tint = Color.White,
                )
            }
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = onAccept,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(SuccessEmerald)
                    .testTag("global_accept_call_button"),
            ) {
                Icon(
                    imageVector = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.Call,
                    contentDescription = strings.acceptCall,
                    tint = Color.White,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhotoMessageContent(
    base64Image: String,
    caption: String,
    isMine: Boolean,
    onOpenLightbox: () -> Unit,
    onLongPress: () -> Unit = {},
) {
    val strings = rememberAppStrings()
    val isRemote = remember(base64Image) { ChatImageCodec.isRemoteUrl(base64Image) }
    val bitmap = rememberDecodedBase64Image(if (!isRemote) base64Image else null)
    val photoModifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 140.dp, max = 230.dp)
        .clip(RoundedCornerShape(14.dp))
        .combinedClickable(
            onClick = onOpenLightbox,
            onLongClick = onLongPress,
        )

    Column {
        when {
            isRemote -> {
                AsyncImage(
                    model = base64Image,
                    contentDescription = caption.ifBlank { strings.galleryPhotoDesc },
                    contentScale = ContentScale.Crop,
                    modifier = photoModifier,
                )
            }

            bitmap != null -> {
                Image(
                    bitmap = bitmap,
                    contentDescription = caption.ifBlank { strings.galleryPhotoDesc },
                    contentScale = ContentScale.Crop,
                    modifier = photoModifier,
                )
            }

            else -> {
                Text(
                    text = caption.ifBlank { strings.galleryPhotoDesc },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        if ((isRemote || bitmap != null) && caption.isNotBlank() && caption != "Shared a photo") {
            Spacer(Modifier.height(8.dp))
            Text(
                text = caption,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
fun FullscreenPhotoDialog(
    base64Image: String,
    caption: String,
    onSaveToDevice: (() -> Unit)? = null,
    onShareMedia: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val strings = rememberAppStrings()
    val isRemote = remember(base64Image) { ChatImageCodec.isRemoteUrl(base64Image) }
    val bitmap = rememberDecodedBase64Image(if (!isRemote) base64Image else null)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.92f))
                .clickable(onClick = onDismiss)
                .padding(16.dp),
        ) {
            when {
                isRemote -> {
                    AsyncImage(
                        model = base64Image,
                        contentDescription = caption,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .align(Alignment.Center),
                    )
                }

                bitmap != null -> {
                    Image(
                        bitmap = bitmap,
                        contentDescription = caption,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .align(Alignment.Center),
                    )
                }
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onSaveToDevice != null) {
                    IconButton(
                        onClick = onSaveToDevice,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.18f))
                            .testTag("photo_save_button"),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = strings.saveToDeviceAction, tint = Color.White)
                    }
                }
                if (onShareMedia != null) {
                    IconButton(
                        onClick = onShareMedia,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.18f))
                            .testTag("photo_share_button"),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = strings.shareMediaAction, tint = Color.White)
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f)),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = strings.cancel, tint = Color.White)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForwardConversationPickerSheet(
    conversations: List<Conversation>,
    currentConversationId: String,
    currentUserId: String,
    onSelectConversation: (Conversation) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = rememberAppStrings()
    val targets = remember(conversations, currentConversationId, currentUserId) {
        conversations
            .filter { it.id != currentConversationId && !it.isArchivedBy(currentUserId) }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = strings.forwardSheetTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            if (targets.isEmpty()) {
                Text(
                    text = strings.noForwardTargets,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(targets, key = { it.id }) { target ->
                        SoftElevatedCard(
                            onClick = { onSelectConversation(target) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                UserAvatar(
                                    name = target.displayTitle(currentUserId, strings.isBangla),
                                    colorIndex = target.displayColorIndex(currentUserId),
                                    isGroup = target.isGroup(),
                                    size = 42.dp,
                                    avatarData = target.displayAvatarData(currentUserId),
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = target.displayTitle(currentUserId, strings.isBangla),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VoiceNoteMessageContent(
    isMine: Boolean,
    isPlaying: Boolean,
    progress: Float,
    durationSec: Long,
    onTogglePlay: () -> Unit,
    isActive: Boolean = isPlaying,
    onSeek: (Float) -> Unit = {},
    onClick: () -> Unit = {},
    onLongPress: () -> Unit = {},
) {
    val strings = rememberAppStrings()
    val contentColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
    val accentColor = if (isMine) Color.White else MaterialTheme.colorScheme.secondary
    val accentBg = if (isMine) Color.White.copy(alpha = 0.22f) else MaterialTheme.colorScheme.secondaryContainer
    val safeDurationSec = durationSec.coerceAtLeast(1L)
    val clampedProgress = if (isActive) progress.coerceIn(0f, 1f) else 0f
    val elapsedSec = (clampedProgress * safeDurationSec.toFloat()).toLong().coerceIn(0L, safeDurationSec)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .widthIn(min = 200.dp, max = 264.dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongPress,
            ),
    ) {
        IconButton(
            onClick = onTogglePlay,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(accentBg),
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = strings.voiceNoteLabel,
                tint = accentColor,
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Slider(
                value = clampedProgress,
                onValueChange = { next ->
                    if (isActive) {
                        onSeek(next.coerceIn(0f, 1f))
                    } else {
                        onTogglePlay()
                    }
                },
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = accentColor,
                    activeTrackColor = accentColor,
                    inactiveTrackColor = contentColor.copy(alpha = 0.28f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp),
            )
            Text(
                text = if (isActive) {
                    "${formatDuration(elapsedSec)} / ${formatDuration(safeDurationSec)}"
                } else {
                    "${strings.voiceNoteLabel} • ${formatDuration(safeDurationSec)}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
fun VoiceRecordingComposerBar(
    elapsedSeconds: Long,
    amplitude: Float,
    onCancel: () -> Unit,
    onSend: () -> Unit,
    onOpenEffectsStudio: () -> Unit = {},
) {
    val strings = rememberAppStrings()
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("voice_recording_bar"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onCancel,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = strings.discardVoiceDesc, tint = ErrorRose)
            }

            Icon(
                imageVector = Icons.Rounded.Mic,
                contentDescription = null,
                tint = ErrorRose,
                modifier = Modifier.size((18 + (amplitude * 8)).dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${strings.recordingLabel} ${formatDuration(elapsedSeconds)}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )

            FilledTonalIconButton(
                onClick = onOpenEffectsStudio,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("voice_effects_studio_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoFixHigh,
                    contentDescription = strings.voiceStudioBtnDesc,
                )
            }
            Spacer(Modifier.width(6.dp))

            Button(
                onClick = onSend,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.sendVoice)
            }
        }
    }
}

@Composable
fun BanglishAssistPanel(
    result: BanglishAssistResult?,
    isLoading: Boolean,
    onSelectSuggestion: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = rememberAppStrings()
    AnimatedVisibility(visible = isLoading || result != null) {
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .testTag("banglish_assist_panel"),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = strings.banglishPanelTitle,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.cancel, modifier = Modifier.size(16.dp))
                    }
                }

                if (isLoading) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.craftingBanglish, style = MaterialTheme.typography.bodySmall)
                    }
                } else if (result != null) {
                    Spacer(Modifier.height(8.dp))
                    val choices = listOf(
                        "বাংলা" to result.banglaScript,
                        "English" to result.naturalEnglish,
                        "Banglish" to result.polishedBanglish,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        choices.forEach { (label, text) ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectSuggestion(text) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "$label:",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.width(58.dp),
                                    )
                                    Text(
                                        text = text,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QuietFocusAndTempNoteBar(
    quietFocusEnabled: Boolean,
    isTempNoteSelected: Boolean,
    tempTtlSeconds: Long,
    onToggleTempNote: (Boolean) -> Unit,
    onSelectTtl: (Long) -> Unit,
) {
    val strings = rememberAppStrings()
    AnimatedVisibility(visible = quietFocusEnabled || isTempNoteSelected) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (quietFocusEnabled) {
                item {
                    AssistChip(
                        onClick = { onToggleTempNote(!isTempNoteSelected) },
                        leadingIcon = {
                            Icon(Icons.Rounded.NotificationsOff, contentDescription = null, modifier = Modifier.size(15.dp))
                        },
                        label = { Text(strings.quietFocusLabel) },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                    )
                }
            }
            item {
                FilterChip(
                    selected = isTempNoteSelected,
                    onClick = { onToggleTempNote(!isTempNoteSelected) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(15.dp))
                    },
                    label = { Text(if (isTempNoteSelected) strings.autoFadingNoteLabel else strings.tempNoteLabel) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    ),
                )
            }
            if (isTempNoteSelected) {
                val ttls = listOf(30L to "30s", 300L to "5m", 3600L to "1h")
                items(ttls) { (sec, label) ->
                    FilterChip(
                        selected = tempTtlSeconds == sec,
                        onClick = { onSelectTtl(sec) },
                        label = { Text(label) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoodSelectorSheet(
    currentMood: ChatMood,
    isDetectingMood: Boolean,
    onSelectMood: (ChatMood) -> Unit,
    onAutoDetectMood: () -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = rememberAppStrings()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = strings.moodStyleTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = strings.moodStyleSub,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Button(
                onClick = {
                    onAutoDetectMood()
                    onDismiss()
                },
                enabled = !isDetectingMood,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Mood, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.adaptMoodWithAi)
            }

            ChatMood.entries.forEach { mood ->
                val selected = mood == currentMood
                SoftElevatedCard(
                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    onClick = {
                        onSelectMood(mood)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = mood.localizedLabel(strings.isBangla),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = mood.localizedSubtitle(strings.isBangla),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (selected) {
                            Text(
                                text = strings.activeLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BilingualSmartReplyBar(
    smartReplyState: UiState<List<SmartReplyPair>>?,
    selectedLanguageFilter: SmartReplyLanguage?,
    accentColor: Color,
    visible: Boolean,
    onSelectFilter: (SmartReplyLanguage?) -> Unit,
    onSelectReply: (String) -> Unit,
    onInsertDraft: (String) -> Unit = {},
    onRefresh: () -> Unit,
    onDismiss: () -> Unit = {},
) {
    val strings = rememberAppStrings()
    AnimatedVisibility(visible = visible && smartReplyState != null) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 2.dp)
                .testTag("bilingual_smart_replies_bar"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = strings.smartRepliesTitle,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (smartReplyState is UiState.Success && smartReplyState.data.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = accentColor.copy(alpha = 0.12f),
                        ) {
                            Text(
                                text = "${smartReplyState.data.size} EN•বাংলা",
                                style = MaterialTheme.typography.labelSmall,
                                color = accentColor,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val filters: List<Pair<SmartReplyLanguage?, String>> = listOf(
                        null to strings.smartReplyBoth,
                        SmartReplyLanguage.ENGLISH to SmartReplyLanguage.ENGLISH.badge,
                        SmartReplyLanguage.BANGLA to SmartReplyLanguage.BANGLA.badge,
                    )
                    filters.forEach { (lang, label) ->
                        val selected = selectedLanguageFilter == lang
                        val tag = when (lang) {
                            null -> "smart_reply_filter_all"
                            SmartReplyLanguage.BANGLA -> "smart_reply_filter_bn"
                            SmartReplyLanguage.ENGLISH -> "smart_reply_filter_en"
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) accentColor.copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            border = BorderStroke(
                                1.dp,
                                if (selected) accentColor.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { onSelectFilter(lang) }
                                .testTag(tag),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            )
                        }
                    }

                    IconButton(
                        onClick = onRefresh,
                        enabled = smartReplyState !is UiState.Loading,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("ai_smart_replies_refresh"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = strings.refreshSmartRepliesDesc,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp),
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(28.dp)
                            .testTag("ai_smart_replies_dismiss"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = strings.cancel,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            when (smartReplyState) {
                is UiState.Loading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = accentColor,
                        )
                        Text(
                            text = strings.craftingSmartReplies,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                is UiState.Error -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = smartReplyState.message,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        AssistChip(
                            onClick = onRefresh,
                            label = { Text(strings.retry) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                )
                            },
                            modifier = Modifier.testTag("smart_replies_retry_button"),
                        )
                    }
                }

                is UiState.Success -> {
                    val pairs = smartReplyState.data
                    if (selectedLanguageFilter == null) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            itemsIndexed(pairs, key = { idx, item -> "${item.id}_$idx" }) { idx, pair ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
                                    modifier = Modifier
                                        .widthIn(min = 190.dp, max = 256.dp)
                                        .testTag("smart_reply_pair_card"),
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        if (pair.tone.isNotBlank()) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Text(
                                                    text = pair.tone,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = accentColor,
                                                )
                                                Text(
                                                    text = strings.tapSendHoldEdit,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                                )
                                            }
                                        }

                                        SmartReplyLanguageLine(
                                            badge = SmartReplyLanguage.ENGLISH.badge,
                                            text = pair.englishText,
                                            badgeBg = accentColor.copy(alpha = 0.16f),
                                            badgeColor = accentColor,
                                            testTag = "smart_reply_chip_en_$idx",
                                            onClick = { onSelectReply(pair.englishText) },
                                            onLongClick = { onInsertDraft(pair.englishText) },
                                        )

                                        HorizontalDivider(
                                            color = accentColor.copy(alpha = 0.14f),
                                            modifier = Modifier.padding(horizontal = 10.dp),
                                        )

                                        SmartReplyLanguageLine(
                                            badge = SmartReplyLanguage.BANGLA.badge,
                                            text = pair.banglaText,
                                            badgeBg = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                            badgeColor = MaterialTheme.colorScheme.primary,
                                            testTag = "smart_reply_chip_bn_$idx",
                                            onClick = { onSelectReply(pair.banglaText) },
                                            onLongClick = { onInsertDraft(pair.banglaText) },
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        val isBangla = selectedLanguageFilter == SmartReplyLanguage.BANGLA
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            itemsIndexed(pairs, key = { idx, item -> "${selectedLanguageFilter.code}_${item.id}_$idx" }) { _, pair ->
                                val replyText = if (isBangla) pair.banglaText else pair.englishText
                                val badgeBg = if (isBangla) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                } else {
                                    accentColor.copy(alpha = 0.16f)
                                }
                                val badgeColor = if (isBangla) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    accentColor
                                }
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(18.dp))
                                        .combinedClickable(
                                            onClick = { onSelectReply(replyText) },
                                            onLongClick = { onInsertDraft(replyText) },
                                        )
                                        .testTag("smart_reply_chip"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = badgeBg,
                                        ) {
                                            Text(
                                                text = selectedLanguageFilter.badge,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = badgeColor,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                        Text(
                                            text = replyText,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                null -> Unit
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SmartReplyLanguageLine(
    badge: String,
    text: String,
    badgeBg: Color,
    badgeColor: Color,
    testTag: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(7.dp),
            color = badgeBg,
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = badgeColor,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

fun formatDuration(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val mins = safe / 60L
    val secs = safe % 60L
    return String.format("%d:%02d", mins, secs)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoMessageContent(
    videoUrl: String,
    fileName: String?,
    fileSizeBytes: Long?,
    durationSec: Long?,
    caption: String,
    isMine: Boolean,
    onOpenVideo: () -> Unit,
    onLongPress: () -> Unit = {},
) {
    val strings = rememberAppStrings()
    val containerBg = if (isMine) Color.Black.copy(alpha = 0.28f)
    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
    val labelColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
    val metaColor = if (isMine) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            color = containerBg,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(
                1.dp,
                if (isMine) Color.White.copy(alpha = 0.25f) else MaterialTheme.colorScheme.outlineVariant,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .combinedClickable(
                    onClick = onOpenVideo,
                    onLongClick = onLongPress,
                )
                .testTag("video_message_card"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (isMine) Color.White.copy(alpha = 0.22f)
                            else MaterialTheme.colorScheme.primary
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = strings.playVideoAction,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = fileName?.takeIf { it.isNotBlank() } ?: strings.videoAttachmentTag,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = labelColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val metaParts = buildList {
                        add(strings.videoAttachmentTag)
                        durationSec?.takeIf { it > 0L }?.let { add(formatDuration(it)) }
                        fileSizeBytes?.takeIf { it > 0L }?.let { add(ChatFileMetadataReader.formatFileSize(it)) }
                    }
                    Text(
                        text = metaParts.joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = metaColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        val cleanCaption = caption.trim()
        if (cleanCaption.isNotBlank() && cleanCaption != fileName && cleanCaption != "Video") {
            Text(
                text = cleanCaption,
                style = MaterialTheme.typography.bodyMedium,
                color = labelColor,
            )
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun FullscreenVideoPlayerDialog(
    videoUrl: String,
    title: String,
    onSaveToDevice: (() -> Unit)? = null,
    onShareMedia: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val strings = rememberAppStrings()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isBuffering by remember(videoUrl) { mutableStateOf(true) }
    var playbackError by remember(videoUrl) { mutableStateOf(false) }

    val exoPlayer = remember(videoUrl) {
        ExoPlayer.Builder(context.applicationContext).build().apply {
            setMediaItem(MediaItem.fromUri(videoUrl))
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(exoPlayer, lifecycleOwner) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playbackError = true
            }
        }
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                exoPlayer.pause()
            }
        }
        exoPlayer.addListener(listener)
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .testTag("fullscreen_video_dialog"),
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = true
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    }
                },
                update = { view ->
                    if (view.player !== exoPlayer) {
                        view.player = exoPlayer
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .align(Alignment.Center),
            )

            if (isBuffering && !playbackError) {
                CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            if (playbackError) {
                Surface(
                    color = Color(0xFF1E293B),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                ) {
                    Text(
                        text = strings.connectionIssue,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title.ifBlank { strings.videoAttachmentTag },
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (onSaveToDevice != null) {
                    IconButton(
                        onClick = onSaveToDevice,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .testTag("video_save_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = strings.saveToDeviceAction,
                            tint = Color.White,
                        )
                    }
                }
                if (onShareMedia != null) {
                    IconButton(
                        onClick = onShareMedia,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .testTag("video_share_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = strings.shareMediaAction,
                            tint = Color.White,
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f)),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = strings.cancel,
                        tint = Color.White,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileDocumentMessageContent(
    fileUrl: String,
    fileName: String?,
    fileSizeBytes: Long?,
    fallbackText: String,
    isMine: Boolean,
    onOpenDocument: (String) -> Unit,
    onLongPress: () -> Unit = {},
) {
    val strings = rememberAppStrings()
    val displayTitle = fileName?.takeIf { it.isNotBlank() }
        ?: fallbackText.takeIf { it.isNotBlank() }
        ?: strings.documentAttachmentTag
    val metaColor = if (isMine) Color.White.copy(alpha = 0.80f) else MaterialTheme.colorScheme.onSurfaceVariant
    val titleColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface

    Surface(
        color = if (isMine) Color.White.copy(alpha = 0.14f)
        else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (isMine) Color.White.copy(alpha = 0.24f) else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = { onOpenDocument(fileUrl) },
                onLongClick = onLongPress,
            )
            .testTag("file_message_card"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (isMine) Color.White.copy(alpha = 0.22f)
                        else MaterialTheme.colorScheme.primaryContainer
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Description,
                    contentDescription = strings.documentAttachmentTag,
                    tint = if (isMine) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val subParts = buildList {
                    fileSizeBytes?.takeIf { it > 0L }?.let { add(ChatFileMetadataReader.formatFileSize(it)) }
                    add(strings.openDocumentAction)
                }
                Text(
                    text = subParts.joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = metaColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = strings.openDocumentAction,
                tint = metaColor,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedMediaGallerySheet(
    messages: List<ChatMessage>,
    onOpenPhoto: (base64OrUrl: String, caption: String) -> Unit,
    onOpenVideo: (videoUrl: String, title: String) -> Unit,
    onOpenDocument: (fileUrl: String) -> Unit,
    onJumpToMessage: (messageId: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = rememberAppStrings()
    var selectedTab by remember { mutableIntStateOf(0) }

    val photos = remember(messages) {
        messages.filter { it.resolvedType() == MessageType.IMAGE && !it.mediaData.isNullOrBlank() }.reversed()
    }
    val videos = remember(messages) {
        messages.filter { it.resolvedType() == MessageType.VIDEO && !it.mediaData.isNullOrBlank() }.reversed()
    }
    val voices = remember(messages) {
        messages.filter { it.resolvedType() == MessageType.VOICE && !it.mediaData.isNullOrBlank() }.reversed()
    }
    val files = remember(messages) {
        messages.filter { it.resolvedType() == MessageType.FILE && !it.mediaData.isNullOrBlank() }.reversed()
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp)
                .testTag("shared_media_gallery_sheet"),
        ) {
            Text(
                text = strings.sharedMediaTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(10.dp))

            val tabs = listOf(
                "${strings.mediaTabPhotos} (${photos.size})",
                "${strings.mediaTabVideos} (${videos.size})",
                "${strings.mediaTabVoice} (${voices.size})",
                "${strings.mediaTabFiles} (${files.size})",
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(tabs) { idx, label ->
                    FilterChip(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        label = { Text(label) },
                        modifier = Modifier.testTag("media_gallery_tab_$idx"),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))

            when (selectedTab) {
                0 -> {
                    if (photos.isEmpty()) {
                        EmptySharedMediaLabel(strings.noSharedPhotos)
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp),
                        ) {
                            items(photos, key = { it.id }) { msg ->
                                val data = msg.mediaData.orEmpty()
                                val isRemote = remember(data) { ChatImageCodec.isRemoteUrl(data) }
                                val bmp = rememberDecodedBase64Image(if (!isRemote) data else null)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .height(108.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            onDismiss()
                                            onOpenPhoto(data, msg.text)
                                        },
                                ) {
                                    when {
                                        isRemote -> AsyncImage(
                                            model = data,
                                            contentDescription = msg.text,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        bmp != null -> Image(
                                            bitmap = bmp,
                                            contentDescription = msg.text,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        else -> Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.Image, contentDescription = null)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    if (videos.isEmpty()) {
                        EmptySharedMediaLabel(strings.noSharedVideos)
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp),
                        ) {
                            items(videos, key = { it.id }) { msg ->
                                SoftElevatedCard(
                                    onClick = {
                                        onDismiss()
                                        onOpenVideo(
                                            msg.mediaData.orEmpty(),
                                            msg.fileName ?: msg.text,
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Movie,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = msg.fileName ?: msg.text,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            val meta = buildList {
                                                msg.mediaDurationSec?.takeIf { it > 0L }?.let { add(formatDuration(it)) }
                                                msg.fileSizeBytes?.takeIf { it > 0L }?.let { add(ChatFileMetadataReader.formatFileSize(it)) }
                                                add(msg.senderName)
                                            }.joinToString(" • ")
                                            Text(
                                                text = meta,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = strings.playVideoAction)
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    if (voices.isEmpty()) {
                        EmptySharedMediaLabel(strings.noSharedVoice)
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp),
                        ) {
                            items(voices, key = { it.id }) { msg ->
                                SoftElevatedCard(
                                    onClick = {
                                        onDismiss()
                                        onJumpToMessage(msg.id)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Mic,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${msg.senderName} • ${strings.voiceNoteLabel}",
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${formatDuration(msg.mediaDurationSec ?: 1L)} • ${formatRelativeTime(msg.createdAt, strings.isBangla)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    if (files.isEmpty()) {
                        EmptySharedMediaLabel(strings.noSharedFiles)
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp),
                        ) {
                            items(files, key = { it.id }) { msg ->
                                SoftElevatedCard(
                                    onClick = {
                                        onDismiss()
                                        onOpenDocument(msg.mediaData.orEmpty())
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Description,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = msg.fileName ?: msg.text,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            val meta = buildList {
                                                msg.fileSizeBytes?.takeIf { it > 0L }?.let { add(ChatFileMetadataReader.formatFileSize(it)) }
                                                add(msg.senderName)
                                            }.joinToString(" • ")
                                            Text(
                                                text = meta,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = strings.openDocumentAction)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun EmptySharedMediaLabel(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val URL_REGEX = Regex("""(?:https?://|www\.)[^\s<>()]+""", RegexOption.IGNORE_CASE)

internal fun extractLinkRanges(text: String): List<Pair<IntRange, String>> {
    if (text.isBlank()) return emptyList()
    return URL_REGEX.findAll(text).mapNotNull { match ->
        var raw = match.value
        var end = match.range.last
        while (raw.isNotEmpty() && raw.last() in listOf('.', ',', '!', '?', ';', ':', ')', '"', '\'')) {
            raw = raw.dropLast(1)
            end -= 1
        }
        if (raw.isBlank() || end < match.range.first) {
            null
        } else {
            val resolvedUrl = if (raw.startsWith("http://", ignoreCase = true) ||
                raw.startsWith("https://", ignoreCase = true)
            ) {
                raw
            } else {
                "https://$raw"
            }
            (match.range.first..end) to resolvedUrl
        }
    }.toList()
}

internal fun isPdfDocument(urlOrData: String, fileName: String? = null): Boolean {
    if (fileName?.trim()?.endsWith(".pdf", ignoreCase = true) == true) return true
    val cleanUrl = urlOrData.substringBefore('?').substringBefore('#').trim()
    return cleanUrl.endsWith(".pdf", ignoreCase = true)
}

@Composable
fun LinkifiedMessageText(
    text: String,
    style: TextStyle,
    color: Color,
    linkColor: Color,
    modifier: Modifier = Modifier,
) {
    val links = remember(text) { extractLinkRanges(text) }
    if (links.isEmpty()) {
        Text(
            text = text,
            style = style,
            color = color,
            modifier = modifier,
        )
        return
    }

    val linkStyles = remember(linkColor) {
        TextLinkStyles(
            style = SpanStyle(
                color = linkColor,
                textDecoration = TextDecoration.Underline,
                fontWeight = FontWeight.Medium,
            )
        )
    }
    val annotated = remember(text, links, linkStyles) {
        buildAnnotatedString {
            var cursor = 0
            links.forEach { (range, resolvedUrl) ->
                if (range.first > cursor) {
                    append(text.substring(cursor, range.first))
                }
                withLink(LinkAnnotation.Url(url = resolvedUrl, styles = linkStyles)) {
                    append(text.substring(range.first, range.last + 1))
                }
                cursor = range.last + 1
            }
            if (cursor < text.length) {
                append(text.substring(cursor))
            }
        }
    }
    Text(
        text = annotated,
        style = style.copy(color = color),
        modifier = modifier,
    )
}

@Composable
fun MediaCaptionPreviewDialog(
    uri: Uri,
    isVideo: Boolean,
    initialCaption: String,
    onEditPhoto: (() -> Unit)? = null,
    onConfirm: (caption: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = rememberAppStrings()
    val context = LocalContext.current
    var captionInput by remember(uri, initialCaption) { mutableStateOf(initialCaption.take(300)) }
    var videoMeta by remember(uri, isVideo) { mutableStateOf<SelectedFileMeta?>(null) }

    LaunchedEffect(uri, isVideo) {
        if (isVideo) {
            videoMeta = withContext(Dispatchers.IO) {
                ChatFileMetadataReader.readMeta(context, uri, isVideo = true)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isVideo) strings.mediaCaptionDialogVideoTitle else strings.mediaCaptionDialogPhotoTitle,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("media_caption_preview_dialog"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (isVideo) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Movie,
                                    contentDescription = strings.videoAttachmentTag,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = videoMeta?.displayName ?: strings.videoAttachmentTag,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val sub = buildList {
                                    videoMeta?.durationSec?.takeIf { it > 0L }?.let { add(formatDuration(it)) }
                                    videoMeta?.sizeBytes?.takeIf { it > 0L }?.let { add(ChatFileMetadataReader.formatFileSize(it)) }
                                }.joinToString(" • ")
                                if (sub.isNotBlank()) {
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 140.dp, max = 240.dp),
                    ) {
                        AsyncImage(
                            model = uri,
                            contentDescription = strings.mediaCaptionDialogPhotoTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    if (onEditPhoto != null) {
                        OutlinedButton(
                            onClick = onEditPhoto,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("edit_draw_photo_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(strings.editDrawPhotoBtn)
                        }
                    }
                }

                OutlinedTextField(
                    value = captionInput,
                    onValueChange = { captionInput = it.take(300) },
                    placeholder = { Text(strings.captionPlaceholder) },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("media_caption_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(captionInput.trim()) },
                modifier = Modifier.testTag("media_caption_send_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(strings.sendAction)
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
fun InAppPdfViewerDialog(
    pdfUrl: String,
    title: String,
    onSaveToDevice: (() -> Unit)? = null,
    onShareMedia: (() -> Unit)? = null,
    onOpenExternally: () -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = rememberAppStrings()
    val context = LocalContext.current
    var isLoading by remember(pdfUrl) { mutableStateOf(true) }
    var loadError by remember(pdfUrl) { mutableStateOf(false) }
    var pageCount by remember(pdfUrl) { mutableIntStateOf(0) }
    var rendererHolder by remember(pdfUrl) { mutableStateOf<Pair<ParcelFileDescriptor, PdfRenderer>?>(null) }
    var cachedFile by remember(pdfUrl) { mutableStateOf<File?>(null) }
    val renderMutex = remember(pdfUrl) { Mutex() }

    LaunchedEffect(pdfUrl) {
        isLoading = true
        loadError = false
        try {
            val loaded = withContext(Dispatchers.IO) {
                val outFile = File(context.cacheDir, "pdf_preview_${pdfUrl.hashCode()}.pdf")
                val conn = (URL(pdfUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 12_000
                    readTimeout = 20_000
                    instanceFollowRedirects = true
                }
                try {
                    if (conn.responseCode !in 200..299) {
                        throw IllegalStateException("HTTP ${conn.responseCode}")
                    }
                    conn.inputStream.use { input ->
                        outFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                } finally {
                    conn.disconnect()
                }
                val pfd = ParcelFileDescriptor.open(outFile, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(pfd)
                Triple(outFile, pfd, renderer)
            }
            cachedFile = loaded.first
            rendererHolder = loaded.second to loaded.third
            pageCount = loaded.third.pageCount
            if (pageCount <= 0) {
                loadError = true
            }
        } catch (_: Exception) {
            loadError = true
        } finally {
            isLoading = false
        }
    }

    DisposableEffect(pdfUrl) {
        onDispose {
            runCatching { rendererHolder?.second?.close() }
            runCatching { rendererHolder?.first?.close() }
            runCatching { cachedFile?.delete() }
            rendererHolder = null
            cachedFile = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxSize()
                .testTag("in_app_pdf_viewer_dialog"),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title.ifBlank { strings.pdfViewerTitle },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (pageCount > 0) {
                            Text(
                                text = "${strings.pdfPageCounterLabel}: $pageCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (onSaveToDevice != null) {
                        IconButton(
                            onClick = onSaveToDevice,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("pdf_save_button"),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = strings.saveToDeviceAction)
                        }
                    }
                    if (onShareMedia != null) {
                        IconButton(
                            onClick = onShareMedia,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("pdf_share_button"),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = strings.shareMediaAction)
                        }
                    }
                    IconButton(
                        onClick = {
                            onDismiss()
                            onOpenExternally()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("pdf_open_externally_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = strings.openExternallyAction,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.cancel)
                    }
                }

                HorizontalDivider()

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        isLoading -> {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator()
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = strings.pdfLoadingLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        loadError || rendererHolder == null || pageCount <= 0 -> {
                            SoftElevatedCard(
                                modifier = Modifier
                                    .widthIn(max = 360.dp)
                                    .padding(24.dp),
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        text = strings.pdfLoadError,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    Button(
                                        onClick = {
                                            onDismiss()
                                            onOpenExternally()
                                        },
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(strings.openExternallyAction)
                                    }
                                }
                            }
                        }

                        else -> {
                            val activeRenderer = rendererHolder!!.second
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .navigationBarsPadding(),
                                contentPadding = PaddingValues(14.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                items(pageCount, key = { it }) { pageIndex ->
                                    PdfRenderedPageCard(
                                        renderer = activeRenderer,
                                        renderMutex = renderMutex,
                                        pageIndex = pageIndex,
                                        pageCount = pageCount,
                                        pageLabel = strings.pdfPageCounterLabel,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfRenderedPageCard(
    renderer: PdfRenderer,
    renderMutex: Mutex,
    pageIndex: Int,
    pageCount: Int,
    pageLabel: String,
) {
    var pageBitmap by remember(renderer, pageIndex) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(renderer, pageIndex) {
        val rendered = withContext(Dispatchers.IO) {
            renderMutex.withLock {
                runCatching {
                    renderer.openPage(pageIndex).use { page ->
                        val targetWidth = 1080
                        val scale = targetWidth.toFloat() / page.width.coerceAtLeast(1)
                        val targetHeight = (page.height * scale).toInt().coerceIn(200, 3200)
                        val bmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                        Canvas(bmp).drawColor(android.graphics.Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }.getOrNull()
            }
        }
        pageBitmap = rendered
    }

    SoftElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            val bmp = pageBitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "$pageLabel ${pageIndex + 1} / $pageCount",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.dp)
                }
            }
            Text(
                text = "$pageLabel ${pageIndex + 1} / $pageCount",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

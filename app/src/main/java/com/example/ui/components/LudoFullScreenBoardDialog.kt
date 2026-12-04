package com.example.ui.components

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ChatMessage
import com.example.ui.theme.rememberAppStrings
import kotlinx.coroutines.delay

@Composable
fun FullScreenLudoBoardDialog(
    gameMessage: ChatMessage,
    chatMessages: List<ChatMessage>,
    currentUserId: String,
    memberNames: Map<String, String>,
    onRollDice: () -> Unit,
    onMoveToken: (Int) -> Unit,
    onRematch: () -> Unit,
    onSendChatMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = rememberAppStrings()
    val haptic = LocalHapticFeedback.current
    val state = remember(gameMessage.gameBoard) {
        LudoGameState.fromJson(gameMessage.gameBoard)
    } ?: return

    var soundEnabled by remember { mutableStateOf(true) }
    var isChatOpen by remember { mutableStateOf(false) }
    var chatDraft by remember { mutableStateOf("") }
    var showPodiumOverlay by remember(state.phase) { mutableStateOf(state.phase == LudoPhase.FINISHED) }

    // Track unread messages & floating toast when chat drawer is closed
    val nonGameChatMessages = remember(chatMessages) {
        chatMessages.filter { !it.isLudoGame() }.takeLast(35)
    }
    var lastSeenMsgId by remember { mutableStateOf(nonGameChatMessages.lastOrNull()?.id) }
    var unreadChatCount by remember { mutableIntStateOf(0) }
    var floatingToast by remember { mutableStateOf<ChatMessage?>(null) }

    LaunchedEffect(nonGameChatMessages.lastOrNull()?.id, isChatOpen) {
        val newest = nonGameChatMessages.lastOrNull() ?: return@LaunchedEffect
        if (newest.id != lastSeenMsgId) {
            if (isChatOpen) {
                lastSeenMsgId = newest.id
                unreadChatCount = 0
            } else {
                val previousIndex = lastSeenMsgId?.let { prevId ->
                    nonGameChatMessages.indexOfFirst { it.id == prevId }
                } ?: -1
                val added = (nonGameChatMessages.lastIndex - previousIndex).coerceAtLeast(1)
                unreadChatCount += added
                lastSeenMsgId = newest.id
                if (newest.senderId != currentUserId) {
                    floatingToast = newest
                    delay(3000L)
                    if (floatingToast?.id == newest.id) {
                        floatingToast = null
                    }
                }
            }
        }
    }

    // Subtle tone feedback on 6 / Capture / Finish
    val toneGen = remember {
        runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 35) }.getOrNull()
    }
    DisposableEffect(Unit) {
        onDispose { runCatching { toneGen?.release() } }
    }
    var lastMoveSeqForSfx by remember { mutableStateOf(state.moveSeq) }
    LaunchedEffect(state.moveSeq) {
        if (state.moveSeq > lastMoveSeqForSfx) {
            lastMoveSeqForSfx = state.moveSeq
            if (soundEnabled) {
                when {
                    state.phase == LudoPhase.FINISHED -> runCatching { toneGen?.startTone(ToneGenerator.TONE_PROP_ACK, 180) }
                    state.lastEvent.contains("captured") -> runCatching { toneGen?.startTone(ToneGenerator.TONE_PROP_BEEP2, 120) }
                    state.diceValue == 6 -> runCatching { toneGen?.startTone(ToneGenerator.TONE_PROP_BEEP, 85) }
                }
            }
        }
    }

    val activeSlot = state.activeSlot()
    val isMyTurn = state.phase == LudoPhase.PLAYING && activeSlot.uid == currentUserId
    val canRoll = isMyTurn && state.turnPhase == LudoTurnPhase.NEED_ROLL
    val activeAccent = LudoPalette.colorFor(state.turnColor)

    val diceSpinRotation by animateFloatAsState(
        targetValue = (state.moveSeq % 4L) * 360f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "ludoDiceSpin",
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("ludo_fullscreen_dialog"),
            color = Color(0xFF090E1C),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF0B1120), Color(0xFF111827), Color(0xFF0F172A)),
                        ),
                    )
                    .safeDrawingPadding(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp)
                        .align(Alignment.Center)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Top bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .testTag("ludo_close_board_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = strings.cancel,
                                tint = Color.White,
                            )
                        }

                        // Active turn banner pill
                        val turnTitle = when {
                            state.phase == LudoPhase.FINISHED -> strings.ludoFinishedBadge
                            isMyTurn -> "${activeSlot.color.emoji} ${strings.ludoYourTurn}"
                            else -> {
                                val who = memberNames[activeSlot.uid] ?: activeSlot.name
                                "${activeSlot.color.emoji} $who"
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = activeAccent.copy(alpha = if (isMyTurn) 0.28f else 0.16f),
                            border = BorderStroke(1.2.dp, activeAccent.copy(alpha = 0.7f)),
                        ) {
                            Text(
                                text = turnTitle,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            IconButton(
                                onClick = { soundEnabled = !soundEnabled },
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.08f)),
                            ) {
                                Icon(
                                    imageVector = if (soundEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                                    contentDescription = "Sound",
                                    tint = Color.White,
                                )
                            }

                            IconButton(
                                onClick = {
                                    isChatOpen = !isChatOpen
                                    if (isChatOpen) {
                                        unreadChatCount = 0
                                        floatingToast = null
                                        lastSeenMsgId = nonGameChatMessages.lastOrNull()?.id
                                    }
                                },
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isChatOpen) Color(0xFF6366F1) else Color.White.copy(alpha = 0.08f),
                                    )
                                    .testTag("ludo_toggle_chat_button"),
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (unreadChatCount > 0 && !isChatOpen) {
                                            Badge(containerColor = Color(0xFFEF4444)) {
                                                Text(
                                                    text = unreadChatCount.coerceAtMost(9).toString(),
                                                    color = Color.White,
                                                    fontSize = 9.sp,
                                                )
                                            }
                                        }
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ChatBubble,
                                        contentDescription = strings.ludoChatTitle,
                                        tint = Color.White,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                        }
                    }

                    // Player Stats Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        state.joinedSlotsInOrder().forEach { slot ->
                            val isActive = state.phase == LudoPhase.PLAYING && state.turnColor == slot.color
                            val accent = LudoPalette.colorFor(slot.color)
                            val labelName = if (slot.uid == currentUserId) strings.youSuffix else (memberNames[slot.uid] ?: slot.name)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isActive) accent.copy(alpha = 0.24f) else Color(0xFF172033),
                                border = BorderStroke(
                                    width = if (isActive) 1.6.dp else 0.8.dp,
                                    color = if (isActive) accent else Color.White.copy(alpha = 0.1f),
                                ),
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = "${slot.color.emoji} $labelName",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "🏠 ${slot.finishedCount}/4 • 💥${slot.captures}",
                                        color = Color(0xFF94A3B8),
                                        fontSize = 9.sp,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    // 15x15 Board Area + Floating reaction toast overlay
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        LudoBoardCanvas(
                            state = state,
                            currentUserId = currentUserId,
                            onTokenTap = { tokenIndex ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onMoveToken(tokenIndex)
                            },
                            modifier = Modifier.widthIn(max = 520.dp),
                        )

                        // Floating toast notification for incoming chat messages while drawer closed
                        val toastMsg = floatingToast
                        androidx.compose.animation.AnimatedVisibility(
                            visible = toastMsg != null && !isChatOpen,
                            enter = fadeIn() + slideInVertically { -it },
                            exit = fadeOut() + slideOutVertically { -it },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 6.dp),
                        ) {
                            if (toastMsg != null) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color(0xEE1E293B),
                                    border = BorderStroke(1.dp, Color(0xFF6366F1).copy(alpha = 0.7f)),
                                    shadowElevation = 6.dp,
                                ) {
                                    Text(
                                        text = "💬 ${toastMsg.senderName}: ${toastMsg.text}",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .widthIn(max = 260.dp)
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Control Deck
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF172033),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = state.lastEvent,
                                color = Color(0xFFCBD5E1),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                LudoDieFace(
                                    value = state.diceValue,
                                    size = 50.dp,
                                    modifier = Modifier.graphicsLayer {
                                        rotationZ = diceSpinRotation
                                    },
                                )

                                when {
                                    state.phase == LudoPhase.FINISHED -> {
                                        Button(
                                            onClick = onRematch,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Color(0xFFF59E0B),
                                                contentColor = Color(0xFF111827),
                                            ),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("ludo_board_rematch_button"),
                                        ) {
                                            Icon(Icons.Rounded.Replay, contentDescription = null)
                                            Spacer(Modifier.width(6.dp))
                                            Text(strings.ludoRematch, fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    isMyTurn && state.turnPhase == LudoTurnPhase.NEED_MOVE -> {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = activeAccent.copy(alpha = 0.2f),
                                            border = BorderStroke(1.2.dp, activeAccent),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = strings.ludoPickTokenHint,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                )
                                            }
                                        }
                                    }

                                    else -> {
                                        Button(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onRollDice()
                                            },
                                            enabled = canRoll,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = activeAccent,
                                                contentColor = if (state.turnColor == LudoColor.YELLOW) Color(0xFF111827) else Color.White,
                                                disabledContainerColor = Color(0xFF334155),
                                                disabledContentColor = Color(0xFF94A3B8),
                                            ),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("ludo_roll_dice_button"),
                                        ) {
                                            Icon(Icons.Rounded.Casino, contentDescription = null)
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = if (canRoll) strings.ludoRollDice else strings.ludoWaitingOpponent,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Slide-up In-Game Chat Drawer
                AnimatedVisibility(
                    visible = isChatOpen,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                ) {
                    LudoInGameChatDrawer(
                        messages = nonGameChatMessages,
                        currentUserId = currentUserId,
                        draft = chatDraft,
                        onDraftChange = { chatDraft = it },
                        onSendQuickReaction = { reaction ->
                            onSendChatMessage(reaction)
                        },
                        onSendCustomText = {
                            val text = chatDraft.trim()
                            if (text.isNotEmpty()) {
                                onSendChatMessage(text)
                                chatDraft = ""
                            }
                        },
                        onClose = { isChatOpen = false },
                    )
                }

                // Podium Celebration Overlay when match finishes
                if (state.phase == LudoPhase.FINISHED && showPodiumOverlay) {
                    LudoPodiumOverlay(
                        state = state,
                        memberNames = memberNames,
                        onRematch = {
                            showPodiumOverlay = false
                            onRematch()
                        },
                        onInspectBoard = { showPodiumOverlay = false },
                        onDismiss = onDismiss,
                    )
                }
            }
        }
    }
}

@Composable
private fun LudoInGameChatDrawer(
    messages: List<ChatMessage>,
    currentUserId: String,
    draft: String,
    onDraftChange: (String) -> Unit,
    onSendQuickReaction: (String) -> Unit,
    onSendCustomText: () -> Unit,
    onClose: () -> Unit,
) {
    val strings = rememberAppStrings()
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val quickChips = remember(strings.isBangla) {
        if (strings.isBangla) {
            listOf("দারুণ! 👏", "শুভকামনা! 🍀", "হাহা! 😂", "ছক্কা দাও! 🎲", "উফ! 😅", "🔥")
        } else {
            listOf("Nice! 👏", "Good luck! 🍀", "Haha! 😂", "6 please! 🎲", "Oops! 😅", "🔥")
        }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xF5111827),
        border = BorderStroke(1.2.dp, Color(0xFF6366F1).copy(alpha = 0.55f)),
        shadowElevation = 14.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ludo_chat_drawer"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "💬 ${strings.ludoChatTitle}",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall,
                )
                IconButton(onClick = onClose, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = strings.cancel,
                        tint = Color(0xFF94A3B8),
                    )
                }
            }

            // Quick 1-tap reaction bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                quickChips.forEach { chipText ->
                    Surface(
                        onClick = { onSendQuickReaction(chipText) },
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF1E293B),
                        border = BorderStroke(1.dp, Color(0xFF334155)),
                    ) {
                        Text(
                            text = chipText,
                            color = Color.White,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            // Live conversation feed
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 90.dp, max = 160.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                items(messages, key = { it.id }) { msg ->
                    val isMe = msg.senderId == currentUserId
                    val previewText = msg.text.ifBlank { "📎 Media" }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isMe) Color(0xFF4F46E5) else Color(0xFF1E293B),
                        ) {
                            Text(
                                text = if (isMe) previewText else "${msg.senderName}: $previewText",
                                color = Color.White,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }

            // Inline message input
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    placeholder = {
                        Text(
                            text = strings.ludoChatPlaceholder,
                            color = Color(0xFF64748B),
                            fontSize = 12.sp,
                        )
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF6366F1),
                        unfocusedBorderColor = Color(0xFF334155),
                    ),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ludo_chat_input"),
                )
                IconButton(
                    onClick = onSendCustomText,
                    enabled = draft.isNotBlank(),
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (draft.isNotBlank()) Color(0xFF6366F1) else Color(0xFF334155))
                        .testTag("ludo_chat_send_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = strings.sendMessageDesc,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LudoPodiumOverlay(
    state: LudoGameState,
    memberNames: Map<String, String>,
    onRematch: () -> Unit,
    onInspectBoard: () -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = rememberAppStrings()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF111827),
            border = BorderStroke(1.5.dp, Color(0xFFFBBF24).copy(alpha = 0.7f)),
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .testTag("ludo_podium_overlay"),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = Color(0xFFFBBF24),
                    modifier = Modifier.size(44.dp),
                )
                Text(
                    text = strings.ludoPodiumTitle,
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )

                state.finishOrder.forEachIndexed { idx, color ->
                    val slot = state.slot(color)
                    val medal = when (idx) {
                        0 -> "🥇 1st"
                        1 -> "🥈 2nd"
                        2 -> "🥉 3rd"
                        else -> "#${idx + 1}"
                    }
                    val playerName = memberNames[slot.uid] ?: slot.name
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = LudoPalette.colorFor(color).copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, LudoPalette.colorFor(color).copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "$medal • ${color.emoji} $playerName",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${strings.ludoCapturesLabel}: ${slot.captures} • ${strings.ludoSixesLabel}: ${slot.sixes}",
                                color = Color(0xFFCBD5E1),
                                fontSize = 11.sp,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onInspectBoard,
                        border = BorderStroke(1.dp, Color(0xFF475569)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(strings.ludoOpenBoard, fontSize = 12.sp)
                    }
                    Button(
                        onClick = onRematch,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFF59E0B),
                            contentColor = Color(0xFF111827),
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(strings.ludoRematch, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                OutlinedButton(
                    onClick = onDismiss,
                    border = BorderStroke(1.dp, Color(0xFF334155)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF94A3B8)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(strings.cancel, fontSize = 12.sp)
                }
            }
        }
    }
}

package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ChatMessage
import com.example.ui.theme.rememberAppStrings

internal object LudoPalette {
    val Red = Color(0xFFEF4444)
    val RedDark = Color(0xFFB91C1C)
    val Green = Color(0xFF10B981)
    val GreenDark = Color(0xFF047857)
    val Yellow = Color(0xFFF59E0B)
    val YellowDark = Color(0xFFB45309)
    val Blue = Color(0xFF3B82F6)
    val BlueDark = Color(0xFF1D4ED8)

    val CardBgStart = Color(0xFF0F172A)
    val CardBgEnd = Color(0xFF1E293B)
    val SlotBg = Color(0xFF182238)

    fun colorFor(color: LudoColor): Color = when (color) {
        LudoColor.RED -> Red
        LudoColor.GREEN -> Green
        LudoColor.YELLOW -> Yellow
        LudoColor.BLUE -> Blue
    }

    fun darkColorFor(color: LudoColor): Color = when (color) {
        LudoColor.RED -> RedDark
        LudoColor.GREEN -> GreenDark
        LudoColor.YELLOW -> YellowDark
        LudoColor.BLUE -> BlueDark
    }
}

@Composable
fun LudoMiniChatCard(
    message: ChatMessage,
    currentUserId: String,
    memberNames: Map<String, String>,
    onJoinSlot: (LudoColor) -> Unit,
    onStartMatch: () -> Unit,
    onOpenBoard: () -> Unit,
    onRematch: () -> Unit,
) {
    val strings = rememberAppStrings()
    val state = remember(message.gameBoard) {
        LudoGameState.fromJson(message.gameBoard)
    } ?: return
    val activeSlot = state.activeSlot()
    val isMyTurn = state.phase == LudoPhase.PLAYING && activeSlot.uid == currentUserId
    val activeAccent = LudoPalette.colorFor(state.turnColor)

    val cardBorderColor by animateColorAsState(
        targetValue = when {
            isMyTurn -> activeAccent
            state.phase == LudoPhase.FINISHED -> Color(0xFFFBBF24).copy(alpha = 0.7f)
            else -> Color.White.copy(alpha = 0.16f)
        },
        label = "ludoCardBorder",
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        border = BorderStroke(if (isMyTurn) 1.8.dp else 1.dp, cardBorderColor),
        modifier = Modifier
            .width(268.dp)
            .testTag("ludo_mini_card_${message.id}"),
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        listOf(LudoPalette.CardBgStart, LudoPalette.CardBgEnd),
                    ),
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Top bar: Title + status pill badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF6366F1).copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Casino,
                            contentDescription = null,
                            tint = Color(0xFFA5B4FC),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Column {
                        Text(
                            text = strings.ludoTitle,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (state.mode == LudoMode.ONE_VS_ONE) strings.ludo1v1Tag else strings.ludoGroupTag,
                            color = Color(0xFF94A3B8),
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                        )
                    }
                }

                val (badgeText, badgeBg, badgeFg) = when (state.phase) {
                    LudoPhase.WAITING -> Triple(
                        strings.ludoWaitingBadge,
                        Color(0xFFF59E0B).copy(alpha = 0.2f),
                        Color(0xFFFCD34D),
                    )
                    LudoPhase.PLAYING -> Triple(
                        strings.ludoLiveBadge,
                        Color(0xFF10B981).copy(alpha = 0.22f),
                        Color(0xFF34D399),
                    )
                    LudoPhase.FINISHED -> Triple(
                        strings.ludoFinishedBadge,
                        Color(0xFFFBBF24).copy(alpha = 0.24f),
                        Color(0xFFFDE047),
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = badgeBg,
                    border = BorderStroke(0.8.dp, badgeFg.copy(alpha = 0.4f)),
                ) {
                    Text(
                        text = badgeText,
                        color = badgeFg,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            // 2x2 Player slots (Red, Green / Blue, Yellow)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MiniSlotTile(
                        slot = state.slot(LudoColor.RED),
                        state = state,
                        currentUserId = currentUserId,
                        memberNames = memberNames,
                        onJoinSlot = { onJoinSlot(LudoColor.RED) },
                        modifier = Modifier.weight(1f),
                    )
                    MiniSlotTile(
                        slot = state.slot(LudoColor.GREEN),
                        state = state,
                        currentUserId = currentUserId,
                        memberNames = memberNames,
                        onJoinSlot = { onJoinSlot(LudoColor.GREEN) },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MiniSlotTile(
                        slot = state.slot(LudoColor.BLUE),
                        state = state,
                        currentUserId = currentUserId,
                        memberNames = memberNames,
                        onJoinSlot = { onJoinSlot(LudoColor.BLUE) },
                        modifier = Modifier.weight(1f),
                    )
                    MiniSlotTile(
                        slot = state.slot(LudoColor.YELLOW),
                        state = state,
                        currentUserId = currentUserId,
                        memberNames = memberNames,
                        onJoinSlot = { onJoinSlot(LudoColor.YELLOW) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Compact live status strip (Dice face + single-line event)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.Black.copy(alpha = 0.28f),
                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.08f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LudoDieFace(
                        value = state.diceValue,
                        size = 24.dp,
                        dotColor = Color(0xFF0F172A),
                    )
                    Text(
                        text = state.lastEvent.ifBlank { strings.ludoWaitingOpponent },
                        color = Color(0xFFE2E8F0),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Bottom Action Bar
            when (state.phase) {
                LudoPhase.WAITING -> {
                    val mySlot = state.slotForUid(currentUserId)
                    val openSlot = LudoColor.entries.firstOrNull { !state.slot(it).isJoined }
                    val joinedCount = state.joinedSlotsInOrder().size
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (mySlot == null && openSlot != null) {
                            OutlinedButton(
                                onClick = { onJoinSlot(openSlot) },
                                border = BorderStroke(1.dp, LudoPalette.colorFor(openSlot)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = LudoPalette.colorFor(openSlot),
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .testTag("ludo_join_next_button_${message.id}"),
                            ) {
                                Text(
                                    text = "${strings.ludoJoinPrefix} ${openSlot.label(strings.isBangla)}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Button(
                            onClick = onStartMatch,
                            enabled = joinedCount >= 2 && (mySlot != null || currentUserId == state.hostUid),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF10B981),
                                contentColor = Color.White,
                                disabledContainerColor = Color(0xFF334155),
                                disabledContentColor = Color(0xFF94A3B8),
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .testTag("ludo_start_button_${message.id}"),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (joinedCount >= 2) strings.ludoStartGame else strings.ludoNeedTwoPlayers,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                LudoPhase.PLAYING -> {
                    Button(
                        onClick = onOpenBoard,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isMyTurn) activeAccent else Color(0xFF334155),
                            contentColor = if (isMyTurn && state.turnColor == LudoColor.YELLOW) Color(0xFF111827) else Color.White,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .testTag("ludo_open_board_button_${message.id}"),
                    ) {
                        Icon(
                            imageVector = if (isMyTurn) Icons.Rounded.Casino else Icons.Rounded.OpenInFull,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isMyTurn) strings.ludoPlayTurn else strings.ludoOpenBoard,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                LudoPhase.FINISHED -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (state.finishOrder.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                state.finishOrder.take(3).forEachIndexed { idx, color ->
                                    val medal = when (idx) {
                                        0 -> "🥇"
                                        1 -> "🥈"
                                        else -> "🥉"
                                    }
                                    val playerName = state.slot(color).name.ifBlank { color.label(strings.isBangla) }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = LudoPalette.colorFor(color).copy(alpha = 0.18f),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text(
                                            text = "$medal $playerName",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            OutlinedButton(
                                onClick = onRematch,
                                border = BorderStroke(1.dp, Color(0xFFFBBF24).copy(alpha = 0.7f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFDE047)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .testTag("ludo_rematch_button_${message.id}"),
                            ) {
                                Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.ludoRematch, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            IconButton(
                                onClick = onOpenBoard,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF334155)),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = strings.ludoOpenBoard,
                                    tint = Color(0xFFFBBF24),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniSlotTile(
    slot: LudoPlayerSlot,
    state: LudoGameState,
    currentUserId: String,
    memberNames: Map<String, String>,
    onJoinSlot: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = rememberAppStrings()
    val slotColor = LudoPalette.colorFor(slot.color)
    val isActiveTurn = state.phase == LudoPhase.PLAYING && state.turnColor == slot.color
    val canJoinThisEmptySlot = state.phase == LudoPhase.WAITING &&
        state.mode == LudoMode.GROUP &&
        !slot.isJoined

    val displayName = when {
        slot.uid == currentUserId -> strings.youSuffix
        slot.isJoined -> memberNames[slot.uid] ?: slot.name
        canJoinThisEmptySlot -> "+ ${slot.color.label(strings.isBangla)}"
        else -> "—"
    }

    val rankIndex = state.finishOrder.indexOf(slot.color)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = when {
            isActiveTurn -> slotColor.copy(alpha = 0.22f)
            slot.isJoined -> LudoPalette.SlotBg
            else -> LudoPalette.SlotBg.copy(alpha = 0.55f)
        },
        border = BorderStroke(
            width = if (isActiveTurn) 1.6.dp else 0.9.dp,
            color = when {
                isActiveTurn -> slotColor
                slot.isJoined -> slotColor.copy(alpha = 0.45f)
                else -> Color.White.copy(alpha = 0.12f)
            },
        ),
        modifier = modifier
            .then(
                if (canJoinThisEmptySlot) {
                    Modifier.clickable(onClick = onJoinSlot)
                } else {
                    Modifier
                }
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (slot.isJoined) slotColor else slotColor.copy(alpha = 0.18f))
                    .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (slot.isJoined) {
                    Text(
                        text = displayName.take(1).uppercase(),
                        color = if (slot.color == LudoColor.YELLOW) Color(0xFF111827) else Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                } else if (canJoinThisEmptySlot) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = slotColor,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = displayName,
                        color = if (slot.isJoined || canJoinThisEmptySlot) Color.White else Color(0xFF64748B),
                        fontSize = 11.sp,
                        fontWeight = if (isActiveTurn) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (rankIndex in 0..2) {
                        Text(
                            text = when (rankIndex) {
                                0 -> "🥇"
                                1 -> "🥈"
                                else -> "🥉"
                            },
                            fontSize = 10.sp,
                        )
                    }
                }

                // 4 small home-progress token dots
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    val finished = slot.finishedCount
                    for (i in 0 until 4) {
                        val isHome = i < finished
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isHome -> slotColor
                                        slot.isJoined -> Color.White.copy(alpha = 0.18f)
                                        else -> Color.White.copy(alpha = 0.07f)
                                    },
                                ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun LudoDieFace(
    value: Int,
    size: Dp,
    dotColor: Color = Color(0xFF0F172A),
    faceColor: Color = Color(0xFFF8FAFC),
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(size * 0.24f),
        color = faceColor,
        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
        shadowElevation = 2.dp,
        modifier = modifier.size(size),
    ) {
        if (value !in 1..6) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "?",
                    color = Color(0xFF64748B),
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.48f).sp,
                )
            }
        } else {
            Canvas(modifier = Modifier.size(size)) {
                val r = this.size.minDimension * 0.095f
                val w = this.size.width
                val h = this.size.height
                val p1 = 0.26f
                val p2 = 0.50f
                val p3 = 0.74f
                val dots: List<Pair<Float, Float>> = when (value) {
                    1 -> listOf(p2 to p2)
                    2 -> listOf(p1 to p1, p3 to p3)
                    3 -> listOf(p1 to p1, p2 to p2, p3 to p3)
                    4 -> listOf(p1 to p1, p3 to p1, p1 to p3, p3 to p3)
                    5 -> listOf(p1 to p1, p3 to p1, p2 to p2, p1 to p3, p3 to p3)
                    else -> listOf(p1 to p1, p3 to p1, p1 to p2, p3 to p2, p1 to p3, p3 to p3)
                }
                val activeDotColor = if (value == 6) Color(0xFFDC2626) else dotColor
                dots.forEach { (fx, fy) ->
                    drawCircle(
                        color = activeDotColor,
                        radius = r,
                        center = Offset(w * fx, h * fy),
                    )
                }
            }
        }
    }
}

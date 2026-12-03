package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.ViewColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ChatMessage
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.rememberAppStrings

@Composable
fun MiniGamesPickerDialog(
    onDismiss: () -> Unit,
    onStartLudo: () -> Unit,
    onStartTicTacToe: () -> Unit,
    onStartConnectFour: () -> Unit,
    onStartRps: () -> Unit,
    onStartTriviaQuiz: () -> Unit,
) {
    val strings = rememberAppStrings()
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.SportsEsports,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = strings.gamesPickerTitle,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GamePickerOptionRow(
                    icon = Icons.Rounded.Casino,
                    accent = Color(0xFFF59E0B),
                    title = strings.ludoTitle,
                    subtitle = strings.ludoSubtitle,
                    testTag = "pick_game_ludo",
                    onClick = {
                        onDismiss()
                        onStartLudo()
                    },
                )
                GamePickerOptionRow(
                    icon = Icons.Rounded.GridOn,
                    accent = Color(0xFF2563EB),
                    title = strings.ticTacToeTitle,
                    subtitle = if (strings.isBangla) "৩×৩ দ্রুত কাটাকুটি চ্যালেঞ্জ" else "Classic 3×3 quick match",
                    testTag = "pick_game_tictactoe",
                    onClick = {
                        onDismiss()
                        onStartTicTacToe()
                    },
                )
                GamePickerOptionRow(
                    icon = Icons.Rounded.ViewColumn,
                    accent = Color(0xFFDC2626),
                    title = strings.connect4Title,
                    subtitle = strings.connect4Subtitle,
                    testTag = "pick_game_connect4",
                    onClick = {
                        onDismiss()
                        onStartConnectFour()
                    },
                )
                GamePickerOptionRow(
                    icon = Icons.Rounded.Casino,
                    accent = Color(0xFF9333EA),
                    title = strings.rpsTitle,
                    subtitle = strings.rpsSubtitle,
                    testTag = "pick_game_rps",
                    onClick = {
                        onDismiss()
                        onStartRps()
                    },
                )
                GamePickerOptionRow(
                    icon = Icons.Rounded.Psychology,
                    accent = Color(0xFF059669),
                    title = strings.quizTitle,
                    subtitle = strings.quizSubtitle,
                    testTag = "pick_game_quiz",
                    onClick = {
                        onDismiss()
                        onStartTriviaQuiz()
                    },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        },
    )
}

@Composable
private fun GamePickerOptionRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun ConnectFourMessageContent(
    message: ChatMessage,
    currentUserId: String,
    memberNames: Map<String, String>,
    isMine: Boolean,
    onDropColumn: (Int) -> Unit,
    onPlayAgain: () -> Unit,
) {
    val strings = rememberAppStrings()
    val board = message.gameBoard?.takeIf { it.length == ConnectFourLogic.ROWS * ConnectFourLogic.COLS }
        ?: ConnectFourLogic.EMPTY_BOARD
    val xUid = message.gameXUid.orEmpty()
    val oUid = message.gameOUid.orEmpty()
    val turn = message.gameTurn.orEmpty()
    val (detectedWinner, winningCells) = ConnectFourLogic.detectWinner(board)
    val winner = message.gameWinner?.takeIf { it.isNotEmpty() } ?: detectedWinner

    val xName = if (xUid == currentUserId) strings.youSuffix else memberNames[xUid] ?: message.senderName
    val oName = when {
        oUid == currentUserId -> strings.youSuffix
        oUid.isNotBlank() -> memberNames[oUid] ?: strings.connect4YellowLabel
        else -> "?"
    }

    val textColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
    val statusText = when (winner) {
        "X" -> when (currentUserId) {
            xUid -> strings.ticTacToeYouWon
            oUid -> strings.ticTacToeYouLost
            else -> "${strings.ticTacToeWinnerPrefix} $xName (${strings.connect4RedLabel})"
        }
        "O" -> when (currentUserId) {
            oUid -> strings.ticTacToeYouWon
            xUid -> strings.ticTacToeYouLost
            else -> "${strings.ticTacToeWinnerPrefix} $oName (${strings.connect4YellowLabel})"
        }
        "DRAW" -> strings.ticTacToeDraw
        else -> when {
            turn == "X" && currentUserId == xUid -> "${strings.ticTacToeYourTurn} • ${strings.connect4TapCol}"
            turn == "O" && oUid.isBlank() && currentUserId != xUid -> strings.connect4TapCol
            turn == "O" && currentUserId == oUid -> "${strings.ticTacToeYourTurn} • ${strings.connect4TapCol}"
            else -> "${strings.ticTacToeWaitingTurn} (${if (turn == "X") strings.connect4RedLabel else strings.connect4YellowLabel})"
        }
    }

    Column(
        modifier = Modifier
            .width(252.dp)
            .testTag("connect4_card_${message.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ViewColumn,
                contentDescription = null,
                tint = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = strings.connect4Title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "🔴 $xName",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (turn == "X" && winner.isEmpty()) FontWeight.Bold else FontWeight.Medium,
                color = if (isMine) Color(0xFFFCA5A5) else ErrorRose,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "🟡 $oName",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (turn == "O" && winner.isEmpty()) FontWeight.Bold else FontWeight.Medium,
                color = if (isMine) Color(0xFFFDE047) else Color(0xFFB45309),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Classic Connect 4 Blue Board Container
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (isMine) Color(0xFF1D4ED8) else Color(0xFF2563EB))
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            for (row in 0 until ConnectFourLogic.ROWS) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    for (col in 0 until ConnectFourLogic.COLS) {
                        val idx = row * ConnectFourLogic.COLS + col
                        val mark = board[idx]
                        val isWinCell = winningCells?.contains(idx) == true
                        val canDropCol = winner.isEmpty() && ConnectFourLogic.canUserDropInCol(
                            board = board,
                            col = col,
                            gameTurn = turn,
                            gameXUid = xUid,
                            gameOUid = oUid,
                            currentUid = currentUserId,
                        )
                        val discColor by animateColorAsState(
                            targetValue = when (mark) {
                                'X' -> Color(0xFFEF4444)
                                'O' -> Color(0xFFFACC15)
                                else -> Color(0xFF0F172A).copy(alpha = 0.42f)
                            },
                            label = "c4_disc_$idx",
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(CircleShape)
                                .background(discColor)
                                .then(
                                    if (isWinCell) Modifier.border(2.5.dp, Color.White, CircleShape)
                                    else Modifier
                                )
                                .clickable(enabled = canDropCol) { onDropColumn(col) }
                                .testTag("connect4_cell_${message.id}_${row}_$col"),
                        )
                    }
                }
            }
        }

        Surface(
            color = if (isMine) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (isMine) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }

        if (winner.isNotEmpty()) {
            OutlinedButton(
                onClick = onPlayAgain,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                border = BorderStroke(1.dp, if (isMine) Color.White.copy(alpha = 0.6f) else MaterialTheme.colorScheme.primary),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .testTag("connect4_play_again_${message.id}"),
            ) {
                Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.ticTacToePlayAgain, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun RpsMessageContent(
    message: ChatMessage,
    currentUserId: String,
    memberNames: Map<String, String>,
    isMine: Boolean,
    onPickMove: (String) -> Unit,
    onPlayAgain: () -> Unit,
) {
    val strings = rememberAppStrings()
    val picks = message.gamePicks
    val myPick = picks[currentUserId]
    val revealed = picks.size >= 2
    val textColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
    val subColor = if (isMine) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant

    val moveOptions = listOf(
        Triple(RpsGameLogic.ROCK, "🪨", strings.rpsRock),
        Triple(RpsGameLogic.PAPER, "📄", strings.rpsPaper),
        Triple(RpsGameLogic.SCISSORS, "✂️", strings.rpsScissors),
    )

    Column(
        modifier = Modifier
            .width(244.dp)
            .testTag("rps_card_${message.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Casino,
                contentDescription = null,
                tint = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = strings.rpsTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = textColor,
            )
        }

        if (revealed) {
            val entries = picks.entries.toList()
            val (p1Uid, p1Pick) = entries[0]
            val (p2Uid, p2Pick) = entries[1]
            val p1Name = if (p1Uid == currentUserId) strings.youSuffix else memberNames[p1Uid] ?: "Player 1"
            val p2Name = if (p2Uid == currentUserId) strings.youSuffix else memberNames[p2Uid] ?: "Player 2"
            val winUid = RpsGameLogic.resolveOutcome(p1Uid, p1Pick, p2Uid, p2Pick)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isMine) Color.White.copy(alpha = 0.14f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                    )
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(RpsGameLogic.emojiFor(p1Pick), fontSize = 28.sp)
                    Text(
                        text = p1Name,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (winUid == p1Uid) FontWeight.Bold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text("VS", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = subColor)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(RpsGameLogic.emojiFor(p2Pick), fontSize = 28.sp)
                    Text(
                        text = p2Name,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (winUid == p2Uid) FontWeight.Bold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            val resultLabel = when (winUid) {
                "DRAW" -> strings.rpsTie
                currentUserId -> strings.ticTacToeYouWon
                p1Uid -> if (currentUserId == p2Uid) strings.ticTacToeYouLost else "${strings.ticTacToeWinnerPrefix} $p1Name"
                p2Uid -> if (currentUserId == p1Uid) strings.ticTacToeYouLost else "${strings.ticTacToeWinnerPrefix} $p2Name"
                else -> strings.rpsTie
            }
            Surface(
                color = if (isMine) Color.White.copy(alpha = 0.18f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = resultLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isMine) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }

            OutlinedButton(
                onClick = onPlayAgain,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                border = BorderStroke(1.dp, if (isMine) Color.White.copy(alpha = 0.6f) else MaterialTheme.colorScheme.primary),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .testTag("rps_play_again_${message.id}"),
            ) {
                Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.ticTacToePlayAgain, style = MaterialTheme.typography.labelLarge)
            }
        } else {
            Text(
                text = if (myPick != null) "${strings.rpsLockedWait} (${RpsGameLogic.emojiFor(myPick)})" else strings.rpsTapToPlay,
                style = MaterialTheme.typography.bodySmall,
                color = subColor,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                moveOptions.forEach { (code, emoji, label) ->
                    val isSelected = myPick == code
                    Surface(
                        onClick = { if (myPick == null) onPickMove(code) },
                        enabled = myPick == null,
                        shape = RoundedCornerShape(12.dp),
                        color = when {
                            isSelected -> if (isMine) Color.White.copy(alpha = 0.3f) else MaterialTheme.colorScheme.primaryContainer
                            isMine -> Color.White.copy(alpha = 0.14f)
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                        },
                        border = if (isSelected) BorderStroke(1.5.dp, if (isMine) Color.White else MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("rps_btn_${message.id}_$code"),
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(emoji, fontSize = 22.sp)
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TriviaQuizMessageContent(
    message: ChatMessage,
    currentUserId: String,
    isMine: Boolean,
    onSelectOption: (Int) -> Unit,
    onNextQuestion: () -> Unit,
) {
    val strings = rememberAppStrings()
    val correctIndex = message.gameQuizAnswer?.toInt() ?: 0
    val myChoice = message.gamePicks[currentUserId]?.toIntOrNull()
    val hasAnswered = myChoice != null
    val textColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
    val subColor = if (isMine) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .width(250.dp)
            .testTag("quiz_card_${message.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Psychology,
                contentDescription = null,
                tint = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = strings.quizTitle,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (isMine) Color(0xFFBAE6FD) else MaterialTheme.colorScheme.primary,
            )
        }

        Text(
            text = message.text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            message.pollOptions.forEachIndexed { idx, optionLabel ->
                val isCorrectOpt = idx == correctIndex
                val isMyPick = myChoice == idx
                val responders = message.gamePicks.values.count { it == idx.toString() }

                val bg = when {
                    hasAnswered && isCorrectOpt -> SuccessEmerald.copy(alpha = if (isMine) 0.36f else 0.22f)
                    hasAnswered && isMyPick && !isCorrectOpt -> ErrorRose.copy(alpha = if (isMine) 0.36f else 0.22f)
                    isMine -> Color.White.copy(alpha = 0.14f)
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                }

                Surface(
                    onClick = { if (!hasAnswered) onSelectOption(idx) },
                    enabled = !hasAnswered,
                    shape = RoundedCornerShape(10.dp),
                    color = bg,
                    border = if (isMyPick || (hasAnswered && isCorrectOpt)) {
                        BorderStroke(
                            1.dp,
                            when {
                                isCorrectOpt -> if (isMine) Color(0xFF86EFAC) else SuccessEmerald
                                else -> if (isMine) Color(0xFFFCA5A5) else ErrorRose
                            }
                        )
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quiz_opt_${message.id}_$idx"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "${('A' + idx)}.",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = subColor,
                        )
                        Text(
                            text = optionLabel,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (isMyPick) FontWeight.Bold else FontWeight.Medium,
                            color = textColor,
                            modifier = Modifier.weight(1f),
                        )
                        if (hasAnswered && isCorrectOpt) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = if (isMine) Color(0xFF86EFAC) else SuccessEmerald,
                                modifier = Modifier.size(16.dp),
                            )
                        } else if (hasAnswered && isMyPick && !isCorrectOpt) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = if (isMine) Color(0xFFFCA5A5) else ErrorRose,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        if (hasAnswered && responders > 0) {
                            Text(
                                text = "$responders",
                                style = MaterialTheme.typography.labelSmall,
                                color = subColor,
                            )
                        }
                    }
                }
            }
        }

        if (hasAnswered) {
            val isWin = myChoice == correctIndex
            Text(
                text = "${if (isWin) "✅ ${strings.quizCorrect}" else "❌ ${strings.quizWrong}"} • ${message.gamePicks.size} ${strings.quizAnsweredCountSuffix}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (isWin) {
                    if (isMine) Color(0xFFBBF7D0) else SuccessEmerald
                } else {
                    if (isMine) Color(0xFFFCA5A5) else ErrorRose
                },
            )
            OutlinedButton(
                onClick = onNextQuestion,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                border = BorderStroke(1.dp, if (isMine) Color.White.copy(alpha = 0.6f) else MaterialTheme.colorScheme.primary),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .testTag("quiz_next_${message.id}"),
            ) {
                Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.quizNextLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

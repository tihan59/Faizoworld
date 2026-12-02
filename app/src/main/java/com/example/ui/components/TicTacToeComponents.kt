package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ChatMessage
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.rememberAppStrings

object TicTacToeLogic {
    const val EMPTY_BOARD = "_________"

    val WIN_LINES = listOf(
        listOf(0, 1, 2),
        listOf(3, 4, 5),
        listOf(6, 7, 8),
        listOf(0, 3, 6),
        listOf(1, 4, 7),
        listOf(2, 5, 8),
        listOf(0, 4, 8),
        listOf(2, 4, 6),
    )

    data class MoveOutcome(
        val board: String,
        val gameOUid: String,
        val nextTurn: String,
        val winner: String,
    )

    fun detectWinner(board: String): Pair<String, List<Int>?> {
        if (board.length != 9) return "" to null
        for (line in WIN_LINES) {
            val a = board[line[0]]
            val b = board[line[1]]
            val c = board[line[2]]
            if ((a == 'X' || a == 'O') && a == b && b == c) {
                return a.toString() to line
            }
        }
        return if (!board.contains('_')) {
            "DRAW" to null
        } else {
            "" to null
        }
    }

    fun canUserTapCell(
        board: String,
        cellIndex: Int,
        gameTurn: String,
        gameXUid: String,
        gameOUid: String,
        currentUid: String,
    ): Boolean {
        if (board.length != 9 || cellIndex !in 0..8) return false
        if (board[cellIndex] != '_') return false
        return when (gameTurn) {
            "X" -> currentUid == gameXUid && currentUid.isNotBlank()
            "O" -> {
                if (currentUid.isBlank()) false
                else if (gameOUid.isBlank()) currentUid != gameXUid
                else currentUid == gameOUid
            }
            else -> false
        }
    }

    fun applyMove(
        board: String,
        cellIndex: Int,
        currentTurn: String,
        currentUid: String,
        gameXUid: String,
        gameOUid: String,
    ): MoveOutcome? {
        if (!canUserTapCell(board, cellIndex, currentTurn, gameXUid, gameOUid, currentUid)) {
            return null
        }
        val chars = board.toCharArray()
        chars[cellIndex] = if (currentTurn == "O") 'O' else 'X'
        val nextBoard = String(chars)
        val resolvedOUid = if (currentTurn == "O" && gameOUid.isBlank()) currentUid else gameOUid
        val (winner, _) = detectWinner(nextBoard)
        val nextTurn = when {
            winner.isNotEmpty() -> "DONE"
            currentTurn == "X" -> "O"
            else -> "X"
        }
        return MoveOutcome(
            board = nextBoard,
            gameOUid = resolvedOUid,
            nextTurn = nextTurn,
            winner = winner,
        )
    }
}

@Composable
fun TicTacToeMessageContent(
    message: ChatMessage,
    currentUserId: String,
    memberNames: Map<String, String>,
    isMine: Boolean,
    onMakeMove: (Int) -> Unit,
    onPlayAgain: () -> Unit,
) {
    val strings = rememberAppStrings()
    val board = message.gameBoard?.takeIf { it.length == 9 } ?: TicTacToeLogic.EMPTY_BOARD
    val xUid = message.gameXUid.orEmpty()
    val oUid = message.gameOUid.orEmpty()
    val turn = message.gameTurn.orEmpty()
    val (detectedWinner, winningCells) = TicTacToeLogic.detectWinner(board)
    val winner = message.gameWinner?.takeIf { it.isNotEmpty() } ?: detectedWinner

    val xName = if (xUid == currentUserId) strings.youSuffix else memberNames[xUid] ?: message.senderName
    val oName = when {
        oUid == currentUserId -> strings.youSuffix
        oUid.isNotBlank() -> memberNames[oUid] ?: "O"
        else -> "?"
    }

    val textColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
    val subColor = if (isMine) Color.White.copy(alpha = 0.82f) else MaterialTheme.colorScheme.onSurfaceVariant

    val statusText = when (winner) {
        "X" -> when (currentUserId) {
            xUid -> strings.ticTacToeYouWon
            oUid -> strings.ticTacToeYouLost
            else -> "${strings.ticTacToeWinnerPrefix} $xName (X)"
        }
        "O" -> when (currentUserId) {
            oUid -> strings.ticTacToeYouWon
            xUid -> strings.ticTacToeYouLost
            else -> "${strings.ticTacToeWinnerPrefix} $oName (O)"
        }
        "DRAW" -> strings.ticTacToeDraw
        else -> when {
            turn == "X" && currentUserId == xUid -> "${strings.ticTacToeYourTurn} (X)"
            turn == "O" && oUid.isBlank() && currentUserId != xUid -> strings.ticTacToeTapToJoin
            turn == "O" && currentUserId == oUid -> "${strings.ticTacToeYourTurn} (O)"
            else -> "${strings.ticTacToeWaitingTurn} ($turn)"
        }
    }

    Column(
        modifier = Modifier
            .width(236.dp)
            .testTag("tictactoe_card_${message.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.GridOn,
                contentDescription = null,
                tint = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = strings.ticTacToeTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = textColor,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "✕ $xName",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (turn == "X" && winner.isEmpty()) FontWeight.Bold else FontWeight.Medium,
                color = if (isMine) Color(0xFFFDA4AF) else ErrorRose,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "◯ $oName",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (turn == "O" && winner.isEmpty()) FontWeight.Bold else FontWeight.Medium,
                color = if (isMine) Color(0xFF86EFAC) else SuccessEmerald,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (row in 0 until 3) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (col in 0 until 3) {
                        val idx = row * 3 + col
                        val mark = board[idx]
                        val isWinningCell = winningCells?.contains(idx) == true
                        val canTap = winner.isEmpty() && TicTacToeLogic.canUserTapCell(
                            board = board,
                            cellIndex = idx,
                            gameTurn = turn,
                            gameXUid = xUid,
                            gameOUid = oUid,
                            currentUid = currentUserId,
                        )

                        val cellBg by animateColorAsState(
                            targetValue = when {
                                isWinningCell -> Color(0xFFFDE047).copy(alpha = 0.35f)
                                isMine -> Color.White.copy(alpha = 0.16f)
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                            },
                            label = "ttt_cell_bg_$idx",
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(64.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(cellBg)
                                .clickable(enabled = canTap) { onMakeMove(idx) }
                                .testTag("tictactoe_cell_${message.id}_$idx"),
                            contentAlignment = Alignment.Center,
                        ) {
                            when (mark) {
                                'X' -> Text(
                                    text = "✕",
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isMine) Color(0xFFFFD6DF) else ErrorRose,
                                )
                                'O' -> Text(
                                    text = "◯",
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isMine) Color(0xFFBBF7D0) else SuccessEmerald,
                                )
                            }
                        }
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
                    .testTag("tictactoe_play_again_${message.id}"),
            ) {
                Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.ticTacToePlayAgain, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

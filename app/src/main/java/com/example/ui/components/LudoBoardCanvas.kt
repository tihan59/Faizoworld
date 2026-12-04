package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private data class PositionedLudoToken(
    val color: LudoColor,
    val tokenIndex: Int,
    val step: Int,
    val rowFloat: Float,
    val colFloat: Float,
    val isMovable: Boolean,
)

@Composable
fun LudoBoardCanvas(
    state: LudoGameState,
    currentUserId: String,
    onTokenTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeSlot = state.activeSlot()
    val isMyMovePhase = state.phase == LudoPhase.PLAYING &&
        state.turnPhase == LudoTurnPhase.NEED_MOVE &&
        activeSlot.uid == currentUserId

    val (allTokens, clusterKeys) = remember(state, currentUserId, isMyMovePhase) {
        val movableSet = if (isMyMovePhase) {
            LudoGameEngine.legalTokenIndices(state, state.turnColor, state.diceValue).toSet()
        } else {
            emptySet()
        }
        val tokens = buildList {
            LudoColor.entries.forEach { color ->
                val slot = state.slot(color)
                if (slot.isJoined) {
                    slot.tokens.forEachIndexed { idx, step ->
                        val (r, c) = LudoGameEngine.tokenGridPosition(color, idx, step)
                        add(
                            PositionedLudoToken(
                                color = color,
                                tokenIndex = idx,
                                step = step,
                                rowFloat = r,
                                colFloat = c,
                                isMovable = isMyMovePhase && color == state.turnColor && movableSet.contains(idx),
                            ),
                        )
                    }
                }
            }
        }
        val clusters = tokens.groupBy { tok ->
            val rk = (tok.rowFloat * 2f).roundToInt()
            val ck = (tok.colFloat * 2f).roundToInt()
            rk to ck
        }
        tokens to clusters
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF1E293B),
        border = BorderStroke(2.dp, Color(0xFF334155)),
        shadowElevation = 10.dp,
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFFF8FAFC)),
        ) {
            val boardWidthPx = constraints.maxWidth.toFloat()
            val cellPx = boardWidthPx / LudoGameEngine.GRID_SIZE
            val density = LocalDensity.current

            // 1. Static crisp 15x15 Classic Ludo board cached per board size
            LudoStaticBoardBackground(modifier = Modifier.fillMaxSize())

            allTokens.forEach { token ->
                val rk = (token.rowFloat * 2f).roundToInt()
                val ck = (token.colFloat * 2f).roundToInt()
                val peers = clusterKeys[rk to ck].orEmpty()
                val indexInCluster = peers.indexOf(token).coerceAtLeast(0)
                val clusterSize = peers.size

                val (offsetR, offsetC, sizeFactor) = when {
                    clusterSize <= 1 -> Triple(0f, 0f, 0.78f)
                    clusterSize == 2 -> {
                        val dx = if (indexInCluster == 0) -0.18f else 0.18f
                        Triple(0f, dx, 0.62f)
                    }
                    else -> {
                        val rowSign = if (indexInCluster < 2) -0.17f else 0.17f
                        val colSign = if (indexInCluster % 2 == 0) -0.17f else 0.17f
                        Triple(rowSign, colSign, 0.56f)
                    }
                }

                val targetX = (token.colFloat + offsetC) * cellPx
                val targetY = (token.rowFloat + offsetR) * cellPx

                val animX by animateFloatAsState(
                    targetValue = targetX,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "tokX_${token.color.key}_${token.tokenIndex}",
                )
                val animY by animateFloatAsState(
                    targetValue = targetY,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "tokY_${token.color.key}_${token.tokenIndex}",
                )

                val tokenDp = with(density) { (cellPx * sizeFactor).toDp() }
                val touchSizeDp = with(density) { (cellPx * 1.1f).toDp() }
                val halfTouchPx = (cellPx * 1.1f) / 2f

                val fillColor = LudoPalette.colorFor(token.color)
                val rimColor = LudoPalette.darkColorFor(token.color)

                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (animX - halfTouchPx).roundToInt(),
                                y = (animY - halfTouchPx).roundToInt(),
                            )
                        }
                        .size(touchSizeDp)
                        .then(
                            if (token.isMovable) {
                                Modifier.clickable { onTokenTap(token.tokenIndex) }
                            } else {
                                Modifier
                            },
                        )
                        .semantics {
                            contentDescription = "${token.color.labelEn} token ${token.tokenIndex + 1}"
                        }
                        .testTag("ludo_token_${token.color.key}_${token.tokenIndex}"),
                    contentAlignment = Alignment.Center,
                ) {
                    if (token.isMovable) {
                        LudoMovableTokenPulseRing(
                            tokenDp = tokenDp,
                            fillColor = fillColor,
                        )
                    }

                    // Crisp layered game pawn
                    Box(
                        modifier = Modifier
                            .size(tokenDp)
                            .shadow(if (token.isMovable) 6.dp else 2.dp, CircleShape)
                            .clip(CircleShape)
                            .background(rimColor)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(fillColor)
                            .border(1.5.dp, Color.White.copy(alpha = 0.92f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(tokenDp * 0.36f)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.88f)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LudoMovableTokenPulseRing(
    tokenDp: Dp,
    fillColor: Color,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "ludoTokenPulse")
    val pulseFraction by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 680, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseScale",
    )
    Box(
        modifier = Modifier
            .size(tokenDp * pulseFraction)
            .clip(CircleShape)
            .background(fillColor.copy(alpha = 0.28f))
            .border(2.dp, Color.White, CircleShape),
    )
}

@Composable
private fun LudoStaticBoardBackground(modifier: Modifier = Modifier) {
    Spacer(
        modifier = modifier.drawWithCache {
            val cell = size.width / LudoGameEngine.GRID_SIZE
            onDrawBehind {
                drawLudoGridAndPaths(cell)
                drawLudoHomeBase(cell, 0, 0, LudoPalette.Red, LudoPalette.RedDark)
                drawLudoHomeBase(cell, 0, 9, LudoPalette.Green, LudoPalette.GreenDark)
                drawLudoHomeBase(cell, 9, 9, LudoPalette.Yellow, LudoPalette.YellowDark)
                drawLudoHomeBase(cell, 9, 0, LudoPalette.Blue, LudoPalette.BlueDark)
                drawLudoCenterHome(cell)
            }
        },
    )
}

private fun DrawScope.drawLudoGridAndPaths(cell: Float) {
    val gridLineColor = Color(0xFFCBD5E1)

    // White base cells across entire board
    drawRect(color = Color(0xFFFDFEFE), size = size)

    // Colored home stretches
    LudoGameEngine.HOME_COLUMN_COORDS.forEach { (color, cells) ->
        val fill = LudoPalette.colorFor(color).copy(alpha = 0.85f)
        cells.forEach { (r, c) ->
            drawRect(
                color = fill,
                topLeft = Offset(c * cell, r * cell),
                size = Size(cell, cell),
            )
        }
    }

    // Colored start squares
    LudoGameEngine.START_SQUARE_COORDS.forEach { (color, coord) ->
        val (r, c) = coord
        drawRect(
            color = LudoPalette.colorFor(color),
            topLeft = Offset(c * cell, r * cell),
            size = Size(cell, cell),
        )
        drawStarIcon(
            center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell),
            outerRadius = cell * 0.32f,
            color = Color.White.copy(alpha = 0.92f),
        )
    }

    // Classic neutral safe star squares
    LudoGameEngine.STAR_ONLY_COORDS.forEach { (r, c) ->
        drawRect(
            color = Color(0xFFE2E8F0),
            topLeft = Offset(c * cell, r * cell),
            size = Size(cell, cell),
        )
        drawStarIcon(
            center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell),
            outerRadius = cell * 0.32f,
            color = Color(0xFF475569),
        )
    }

    // Crisp grid borders on outer track & arms (skip interior of 6x6 bases and 3x3 center)
    for (r in 0 until LudoGameEngine.GRID_SIZE) {
        for (c in 0 until LudoGameEngine.GRID_SIZE) {
            val inTopLeft = r < 6 && c < 6
            val inTopRight = r < 6 && c >= 9
            val inBottomLeft = r >= 9 && c < 6
            val inBottomRight = r >= 9 && c >= 9
            val inCenter = r in 6..8 && c in 6..8
            if (!inTopLeft && !inTopRight && !inBottomLeft && !inBottomRight && !inCenter) {
                drawRect(
                    color = gridLineColor,
                    topLeft = Offset(c * cell, r * cell),
                    size = Size(cell, cell),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
        }
    }
}

private fun DrawScope.drawLudoHomeBase(
    cell: Float,
    startRow: Int,
    startCol: Int,
    primary: Color,
    border: Color,
) {
    val left = startCol * cell
    val top = startRow * cell
    val boxSize = cell * 6f

    drawRect(
        color = primary,
        topLeft = Offset(left, top),
        size = Size(boxSize, boxSize),
    )
    drawRect(
        color = border,
        topLeft = Offset(left, top),
        size = Size(boxSize, boxSize),
        style = Stroke(width = 1.5.dp.toPx()),
    )

    // Rounded white inner yard spanning rows/cols +1..+5
    val innerPad = cell * 0.92f
    drawRoundRect(
        color = Color.White,
        topLeft = Offset(left + innerPad, top + innerPad),
        size = Size(boxSize - innerPad * 2f, boxSize - innerPad * 2f),
        cornerRadius = CornerRadius(cell * 0.55f, cell * 0.55f),
    )

    // 4 circular token wells
    val wellOffsets = listOf(2f to 2f, 2f to 4f, 4f to 2f, 4f to 4f)
    wellOffsets.forEach { (dr, dc) ->
        val center = Offset((startCol + dc) * cell, (startRow + dr) * cell)
        drawCircle(
            color = primary.copy(alpha = 0.22f),
            radius = cell * 0.58f,
            center = center,
        )
        drawCircle(
            color = primary,
            radius = cell * 0.58f,
            center = center,
            style = Stroke(width = 1.4.dp.toPx()),
        )
    }
}

private fun DrawScope.drawLudoCenterHome(cell: Float) {
    val left = 6f * cell
    val top = 6f * cell
    val right = 9f * cell
    val bottom = 9f * cell
    val center = Offset(7.5f * cell, 7.5f * cell)

    val triangles = listOf(
        LudoPalette.Red to listOf(Offset(left, top), center, Offset(left, bottom)),
        LudoPalette.Green to listOf(Offset(left, top), Offset(right, top), center),
        LudoPalette.Yellow to listOf(Offset(right, top), Offset(right, bottom), center),
        LudoPalette.Blue to listOf(Offset(left, bottom), Offset(right, bottom), center),
    )

    triangles.forEach { (color, pts) ->
        val path = Path().apply {
            moveTo(pts[0].x, pts[0].y)
            lineTo(pts[1].x, pts[1].y)
            lineTo(pts[2].x, pts[2].y)
            close()
        }
        drawPath(path = path, color = color)
        drawPath(path = path, color = Color.White.copy(alpha = 0.8f), style = Stroke(width = 1.4.dp.toPx()))
    }

    // Center gold medallion
    drawCircle(
        color = Color.White,
        radius = cell * 0.42f,
        center = center,
    )
    drawStarIcon(
        center = center,
        outerRadius = cell * 0.28f,
        color = Color(0xFFF59E0B),
    )
}

private fun DrawScope.drawStarIcon(
    center: Offset,
    outerRadius: Float,
    color: Color,
) {
    val innerRadius = outerRadius * 0.44f
    val path = Path()
    for (i in 0 until 10) {
        val angleRad = (-90.0 + i * 36.0) * (PI / 180.0)
        val r = if (i % 2 == 0) outerRadius else innerRadius
        val x = center.x + (cos(angleRad) * r).toFloat()
        val y = center.y + (sin(angleRad) * r).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path = path, color = color)
}

package com.xiaoxiaole.game.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.xiaoxiaole.game.model.BlastCue
import com.xiaoxiaole.game.model.Board
import com.xiaoxiaole.game.model.FallMove
import com.xiaoxiaole.game.model.Pos
import com.xiaoxiaole.game.model.SpecialType
import com.xiaoxiaole.game.model.Tile
import com.xiaoxiaole.game.model.TileType
import com.xiaoxiaole.game.ui.theme.GamePalette
import com.xiaoxiaole.game.ui.theme.colorSpec
import com.xiaoxiaole.game.viewmodel.SwapAnim
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun BoardView(
    board: Board,
    selectedPos: Pos?,
    hintPair: Pair<Pos, Pos>?,
    activeSwap: SwapAnim?,
    popPositions: Set<Pos>,
    blastCues: List<BlastCue>,
    fallMoves: List<FallMove>,
    fallGeneration: Int,
    isHammerMode: Boolean,
    isInputLocked: Boolean,
    onTileTap: (Pos) -> Unit,
    onSwipeSwap: (Pos, Pos) -> Unit,
    modifier: Modifier = Modifier
) {
    val swapProgress = remember { Animatable(0f) }
    LaunchedEffect(activeSwap) {
        if (activeSwap == null) {
            swapProgress.snapTo(0f)
        } else if (!activeSwap.reverting) {
            swapProgress.snapTo(0f)
            swapProgress.animateTo(1f, tween(durationMillis = 140, easing = FastOutSlowInEasing))
        } else {
            swapProgress.snapTo(1f)
            swapProgress.animateTo(0f, tween(durationMillis = 145, easing = FastOutSlowInEasing))
        }
    }

    val popProgress = remember { Animatable(0f) }
    LaunchedEffect(popPositions) {
        if (popPositions.isEmpty()) {
            popProgress.snapTo(0f)
        } else {
            popProgress.snapTo(0f)
            popProgress.animateTo(1f, tween(durationMillis = 220, easing = FastOutSlowInEasing))
        }
    }

    val fallProgress = remember { Animatable(1f) }
    val fallOffsetByTileId = remember(fallGeneration) {
        fallMoves.associate { it.tileId to (it.fromRow - it.toRow).toFloat() }
    }
    LaunchedEffect(fallGeneration) {
        if (fallGeneration > 0 && fallMoves.isNotEmpty()) {
            fallProgress.snapTo(0f)
            fallProgress.animateTo(1f, tween(durationMillis = 200, easing = FastOutSlowInEasing))
        } else {
            fallProgress.snapTo(1f)
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "board_pulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val rainbowPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rainbow"
    )

    val currentOnTap by rememberUpdatedState(onTileTap)
    val currentOnSwipe by rememberUpdatedState(onSwipeSwap)
    val currentLocked by rememberUpdatedState(isInputLocked)

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val density = LocalDensity.current
        val maxSidePx = with(density) { min(maxWidth.toPx(), maxHeight.toPx()) }
        val framePaddingPx = with(density) { 10.dp.toPx() }
        val innerAvailablePx = (maxSidePx - framePaddingPx * 2f).coerceAtLeast(100f)
        val cellSizePx = innerAvailablePx / maxOf(board.rows, board.cols)
        val boardWidthPx = cellSizePx * board.cols
        val boardHeightPx = cellSizePx * board.rows
        val boardWidthDp = with(density) { boardWidthPx.toDp() }
        val boardHeightDp = with(density) { boardHeightPx.toDp() }
        val outerShape = RoundedCornerShape(22.dp)

        Box(
            modifier = Modifier
                .shadow(14.dp, outerShape)
                .clip(outerShape)
                .background(
                    Brush.verticalGradient(
                        listOf(GamePalette.BoardFrameOuter, Color(0xFF3A2618))
                    )
                )
                .border(
                    width = 2.dp,
                    color = if (isHammerMode) GamePalette.Coral else GamePalette.BoardFrameRim.copy(alpha = 0.75f),
                    shape = outerShape
                )
                .padding(8.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .size(width = boardWidthDp, height = boardHeightDp)
                    .clip(RoundedCornerShape(14.dp))
                    .pointerInput(board.rows, board.cols, cellSizePx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (currentLocked) return@awaitEachGesture

                            val startCol = (down.position.x / cellSizePx).toInt()
                            val startRow = (down.position.y / cellSizePx).toInt()
                            if (startRow !in 0 until board.rows || startCol !in 0 until board.cols) {
                                return@awaitEachGesture
                            }
                            val startPos = Pos(startRow, startCol)
                            var swapped = false
                            val threshold = cellSizePx * 0.28f

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                    ?: break

                                if (!change.pressed) {
                                    if (!swapped) {
                                        currentOnTap(startPos)
                                    }
                                    break
                                }

                                if (!swapped) {
                                    val dx = change.position.x - down.position.x
                                    val dy = change.position.y - down.position.y
                                    if (abs(dx) >= threshold || abs(dy) >= threshold) {
                                        val targetPos = if (abs(dx) > abs(dy)) {
                                            Pos(startRow, startCol + if (dx > 0) 1 else -1)
                                        } else {
                                            Pos(startRow + if (dy > 0) 1 else -1, startCol)
                                        }
                                        swapped = true
                                        change.consume()
                                        if (targetPos.row in 0 until board.rows &&
                                            targetPos.col in 0 until board.cols
                                        ) {
                                            currentOnSwipe(startPos, targetPos)
                                        }
                                    }
                                }
                            }
                        }
                    }
            ) {
                // Background board plate
                drawRect(color = GamePalette.BoardInnerBg)

                // Layer 1: Cells
                val cellInset = cellSizePx * 0.045f
                val cellCorner = CornerRadius(cellSizePx * 0.18f, cellSizePx * 0.18f)
                for (r in 0 until board.rows) {
                    for (c in 0 until board.cols) {
                        val cell = board.cells[r][c]
                        if (!cell.playable) continue
                        val topLeft = Offset(c * cellSizePx + cellInset, r * cellSizePx + cellInset)
                        val cellSide = Size(cellSizePx - cellInset * 2f, cellSizePx - cellInset * 2f)
                        val bg = if ((r + c) % 2 == 0) GamePalette.CellLight else GamePalette.CellDark
                        drawRoundRect(
                            color = bg,
                            topLeft = topLeft,
                            size = cellSide,
                            cornerRadius = cellCorner
                        )

                        // Hint glow behind tiles
                        val isHint = hintPair != null && (cell.pos == hintPair.first || cell.pos == hintPair.second)
                        if (isHint) {
                            drawRoundRect(
                                color = GamePalette.Gold.copy(alpha = 0.25f + 0.35f * pulse),
                                topLeft = topLeft,
                                size = cellSide,
                                cornerRadius = cellCorner,
                                style = Stroke(width = cellSizePx * 0.06f)
                            )
                        }
                        if (selectedPos == cell.pos) {
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.85f),
                                topLeft = topLeft,
                                size = cellSide,
                                cornerRadius = cellCorner,
                                style = Stroke(width = cellSizePx * 0.065f)
                            )
                        }
                    }
                }

                // Layer 2: Tiles (with swap, fall, pop, and pulse transforms)
                val fallFactor = 1f - fallProgress.value
                val swapT = swapProgress.value
                val popT = popProgress.value

                for (r in 0 until board.rows) {
                    for (c in 0 until board.cols) {
                        val cell = board.cells[r][c]
                        if (!cell.playable) continue
                        val tile = cell.tile ?: continue

                        var offsetX = 0f
                        var offsetY = (fallOffsetByTileId[tile.id] ?: 0f) * fallFactor * cellSizePx

                        if (activeSwap != null) {
                            if (cell.pos == activeSwap.from) {
                                offsetX += (activeSwap.to.col - activeSwap.from.col) * swapT * cellSizePx
                                offsetY += (activeSwap.to.row - activeSwap.from.row) * swapT * cellSizePx
                            } else if (cell.pos == activeSwap.to) {
                                offsetX += (activeSwap.from.col - activeSwap.to.col) * swapT * cellSizePx
                                offsetY += (activeSwap.from.row - activeSwap.to.row) * swapT * cellSizePx
                            }
                        }

                        val isSelected = selectedPos == cell.pos
                        val isHinted = hintPair != null && (cell.pos == hintPair.first || cell.pos == hintPair.second)
                        val isPopping = cell.pos in popPositions

                        val scale = when {
                            isPopping -> (1f + 0.16f * sin(popT * PI.toFloat())) * (1f - popT * 0.85f)
                            isSelected -> 1.08f + 0.04f * pulse
                            isHinted -> 1.0f + 0.08f * pulse
                            isHammerMode -> 0.96f + 0.04f * pulse
                            else -> 1f
                        }

                        val center = Offset(
                            x = (c + 0.5f) * cellSizePx + offsetX,
                            y = (r + 0.5f) * cellSizePx + offsetY
                        )

                        withTransform({
                            scale(scaleX = scale, scaleY = scale, pivot = center)
                        }) {
                            drawCandyTile(
                                tile = tile,
                                center = center,
                                radius = cellSizePx * 0.37f,
                                rainbowPhase = rainbowPhase,
                                alpha = if (isPopping) (1f - popT).coerceIn(0f, 1f) else 1f
                            )
                        }
                    }
                }

                // Layer 3: Ice overlay (drawn over cells/tiles for authentic frosted feel)
                for (r in 0 until board.rows) {
                    for (c in 0 until board.cols) {
                        val cell = board.cells[r][c]
                        if (cell.playable && cell.iceLevel > 0) {
                            drawIceOverlay(
                                topLeft = Offset(c * cellSizePx + cellInset, r * cellSizePx + cellInset),
                                cellSide = cellSizePx - cellInset * 2f,
                                level = cell.iceLevel
                            )
                        }
                    }
                }

                // Layer 4: Pop sparkles & Special blast cues
                if (popPositions.isNotEmpty()) {
                    drawPopParticles(
                        positions = popPositions,
                        cellSizePx = cellSizePx,
                        progress = popT
                    )
                }
                if (blastCues.isNotEmpty()) {
                    drawBlastCues(
                        cues = blastCues,
                        rows = board.rows,
                        cols = board.cols,
                        cellSizePx = cellSizePx,
                        progress = popT
                    )
                }
            }
        }
    }
}

@Composable
fun MiniTileBadge(
    type: TileType,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        drawCandyTile(
            tile = Tile(id = 0L, type = type, special = SpecialType.NONE),
            center = Offset(size.width / 2f, size.height / 2f),
            radius = min(size.width, size.height) * 0.42f,
            rainbowPhase = 0f,
            alpha = 1f
        )
    }
}

@Composable
fun MiniIceBadge(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val side = min(size.width, size.height) * 0.85f
        val left = (size.width - side) / 2f
        val top = (size.height - side) / 2f
        drawIceOverlay(Offset(left, top), side, level = 2)
    }
}

fun DrawScope.drawCandyTile(
    tile: Tile,
    center: Offset,
    radius: Float,
    rainbowPhase: Float,
    alpha: Float
) {
    if (tile.special == SpecialType.RAINBOW) {
        drawRainbowOrb(center, radius, rainbowPhase, alpha)
        return
    }

    val spec = tile.type.colorSpec()

    // Soft drop shadow
    drawCircle(
        color = Color.Black.copy(alpha = 0.25f * alpha),
        radius = radius * 0.98f,
        center = Offset(center.x, center.y + radius * 0.12f)
    )

    // Wrapped candy aura behind tile
    if (tile.special == SpecialType.WRAPPED) {
        drawCircle(
            color = Color.White.copy(alpha = 0.35f * alpha),
            radius = radius * 1.16f,
            center = center
        )
        drawCircle(
            color = GamePalette.Gold.copy(alpha = 0.85f * alpha),
            radius = radius * 1.08f,
            center = center,
            style = Stroke(width = radius * 0.15f)
        )
    }

    when (tile.type) {
        TileType.RED_HEART -> drawHeartCandy(center, radius, spec.primary, spec.highlight, spec.shadow, alpha)
        TileType.GOLD_STAR -> drawStarCandy(center, radius, spec.primary, spec.highlight, spec.shadow, alpha)
        TileType.GREEN_LEAF -> drawAppleCloverCandy(center, radius, spec.primary, spec.highlight, spec.shadow, alpha)
        TileType.BLUE_DIAMOND -> drawDiamondCandy(center, radius, spec.primary, spec.highlight, spec.shadow, alpha)
        TileType.PURPLE_HEX -> drawHexagonCandy(center, radius, spec.primary, spec.highlight, spec.shadow, alpha)
        TileType.COCOA_BEAR -> drawBearCandy(center, radius, spec.primary, spec.highlight, spec.shadow, alpha)
    }

    // Striped overlay
    when (tile.special) {
        SpecialType.STRIPED_H -> {
            for (dy in listOf(-radius * 0.34f, 0f, radius * 0.34f)) {
                drawLine(
                    color = Color.White.copy(alpha = 0.92f * alpha),
                    start = Offset(center.x - radius * 0.72f, center.y + dy),
                    end = Offset(center.x + radius * 0.72f, center.y + dy),
                    strokeWidth = radius * 0.16f,
                    cap = StrokeCap.Round
                )
            }
        }
        SpecialType.STRIPED_V -> {
            for (dx in listOf(-radius * 0.34f, 0f, radius * 0.34f)) {
                drawLine(
                    color = Color.White.copy(alpha = 0.92f * alpha),
                    start = Offset(center.x + dx, center.y - radius * 0.72f),
                    end = Offset(center.x + dx, center.y + radius * 0.72f),
                    strokeWidth = radius * 0.16f,
                    cap = StrokeCap.Round
                )
            }
        }
        SpecialType.WRAPPED -> {
            drawCircle(
                color = Color.White.copy(alpha = 0.65f * alpha),
                radius = radius * 0.34f,
                center = center,
                style = Stroke(width = radius * 0.12f)
            )
        }
        else -> Unit
    }
}

private fun DrawScope.drawHeartCandy(
    center: Offset,
    r: Float,
    primary: Color,
    highlight: Color,
    shadow: Color,
    alpha: Float
) {
    val path = Path().apply {
        moveTo(center.x, center.y + r * 0.88f)
        cubicTo(
            center.x - r * 1.15f, center.y + r * 0.25f,
            center.x - r * 1.05f, center.y - r * 0.85f,
            center.x, center.y - r * 0.35f
        )
        cubicTo(
            center.x + r * 1.05f, center.y - r * 0.85f,
            center.x + r * 1.15f, center.y + r * 0.25f,
            center.x, center.y + r * 0.88f
        )
        close()
    }
    drawPath(
        path = path,
        brush = Brush.verticalGradient(
            colors = listOf(highlight.copy(alpha = alpha), primary.copy(alpha = alpha), shadow.copy(alpha = alpha)),
            startY = center.y - r,
            endY = center.y + r
        )
    )
    drawPath(
        path = path,
        color = Color.White.copy(alpha = 0.35f * alpha),
        style = Stroke(width = r * 0.08f, join = StrokeJoin.Round)
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.6f * alpha),
        radius = r * 0.17f,
        center = Offset(center.x - r * 0.36f, center.y - r * 0.32f)
    )
}

private fun DrawScope.drawStarCandy(
    center: Offset,
    r: Float,
    primary: Color,
    highlight: Color,
    shadow: Color,
    alpha: Float
) {
    val path = Path()
    val outer = r * 1.04f
    val inner = r * 0.48f
    for (i in 0 until 10) {
        val angle = -PI / 2.0 + i * PI / 5.0
        val rad = if (i % 2 == 0) outer else inner
        val px = center.x + (rad * cos(angle)).toFloat()
        val py = center.y + (rad * sin(angle)).toFloat()
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    drawPath(
        path = path,
        brush = Brush.radialGradient(
            colors = listOf(highlight.copy(alpha = alpha), primary.copy(alpha = alpha), shadow.copy(alpha = alpha)),
            center = Offset(center.x - r * 0.2f, center.y - r * 0.25f),
            radius = r * 1.3f
        )
    )
    drawPath(
        path = path,
        color = Color.White.copy(alpha = 0.4f * alpha),
        style = Stroke(width = r * 0.08f, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawAppleCloverCandy(
    center: Offset,
    r: Float,
    primary: Color,
    highlight: Color,
    shadow: Color,
    alpha: Float
) {
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(highlight.copy(alpha = alpha), primary.copy(alpha = alpha), shadow.copy(alpha = alpha)),
            startY = center.y - r,
            endY = center.y + r
        ),
        topLeft = Offset(center.x - r * 0.9f, center.y - r * 0.8f),
        size = Size(r * 1.8f, r * 1.65f),
        cornerRadius = CornerRadius(r * 0.62f, r * 0.62f)
    )
    // Little top leaf
    val leafPath = Path().apply {
        moveTo(center.x, center.y - r * 0.72f)
        quadraticTo(center.x + r * 0.35f, center.y - r * 1.15f, center.x + r * 0.55f, center.y - r * 0.82f)
        quadraticTo(center.x + r * 0.25f, center.y - r * 0.62f, center.x, center.y - r * 0.72f)
        close()
    }
    drawPath(leafPath, color = Color(0xFFD9F99D).copy(alpha = alpha))
    drawCircle(
        color = Color.White.copy(alpha = 0.55f * alpha),
        radius = r * 0.16f,
        center = Offset(center.x - r * 0.35f, center.y - r * 0.35f)
    )
}

private fun DrawScope.drawDiamondCandy(
    center: Offset,
    r: Float,
    primary: Color,
    highlight: Color,
    shadow: Color,
    alpha: Float
) {
    val path = Path().apply {
        moveTo(center.x, center.y - r * 0.98f)
        lineTo(center.x + r * 0.94f, center.y)
        lineTo(center.x, center.y + r * 0.98f)
        lineTo(center.x - r * 0.94f, center.y)
        close()
    }
    drawPath(
        path = path,
        brush = Brush.linearGradient(
            colors = listOf(highlight.copy(alpha = alpha), primary.copy(alpha = alpha), shadow.copy(alpha = alpha)),
            start = Offset(center.x - r, center.y - r),
            end = Offset(center.x + r, center.y + r)
        )
    )
    // Inner facet diamond
    val innerPath = Path().apply {
        moveTo(center.x, center.y - r * 0.52f)
        lineTo(center.x + r * 0.50f, center.y)
        lineTo(center.x, center.y + r * 0.52f)
        lineTo(center.x - r * 0.50f, center.y)
        close()
    }
    drawPath(
        path = innerPath,
        color = Color.White.copy(alpha = 0.35f * alpha)
    )
    drawPath(
        path = path,
        color = Color.White.copy(alpha = 0.45f * alpha),
        style = Stroke(width = r * 0.08f, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawHexagonCandy(
    center: Offset,
    r: Float,
    primary: Color,
    highlight: Color,
    shadow: Color,
    alpha: Float
) {
    val path = Path()
    for (i in 0 until 6) {
        val angle = PI / 6.0 + i * PI / 3.0
        val px = center.x + (r * 0.98f * cos(angle)).toFloat()
        val py = center.y + (r * 0.98f * sin(angle)).toFloat()
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    drawPath(
        path = path,
        brush = Brush.radialGradient(
            colors = listOf(highlight.copy(alpha = alpha), primary.copy(alpha = alpha), shadow.copy(alpha = alpha)),
            center = Offset(center.x - r * 0.25f, center.y - r * 0.25f),
            radius = r * 1.25f
        )
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.3f * alpha),
        radius = r * 0.44f,
        center = center,
        style = Stroke(width = r * 0.09f)
    )
    drawPath(
        path = path,
        color = Color.White.copy(alpha = 0.4f * alpha),
        style = Stroke(width = r * 0.08f, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawBearCandy(
    center: Offset,
    r: Float,
    primary: Color,
    highlight: Color,
    shadow: Color,
    alpha: Float
) {
    // Ears
    drawCircle(
        color = shadow.copy(alpha = alpha),
        radius = r * 0.33f,
        center = Offset(center.x - r * 0.62f, center.y - r * 0.56f)
    )
    drawCircle(
        color = shadow.copy(alpha = alpha),
        radius = r * 0.33f,
        center = Offset(center.x + r * 0.62f, center.y - r * 0.56f)
    )
    drawCircle(
        color = highlight.copy(alpha = alpha),
        radius = r * 0.16f,
        center = Offset(center.x - r * 0.62f, center.y - r * 0.56f)
    )
    drawCircle(
        color = highlight.copy(alpha = alpha),
        radius = r * 0.16f,
        center = Offset(center.x + r * 0.62f, center.y - r * 0.56f)
    )

    // Face
    drawCircle(
        brush = Brush.verticalGradient(
            colors = listOf(highlight.copy(alpha = alpha), primary.copy(alpha = alpha), shadow.copy(alpha = alpha)),
            startY = center.y - r,
            endY = center.y + r
        ),
        radius = r * 0.88f,
        center = Offset(center.x, center.y + r * 0.06f)
    )
    // Cream muzzle
    drawCircle(
        color = Color(0xFFFEF3C7).copy(alpha = alpha),
        radius = r * 0.34f,
        center = Offset(center.x, center.y + r * 0.28f)
    )
    // Nose & eyes
    drawCircle(
        color = Color(0xFF451A03).copy(alpha = alpha),
        radius = r * 0.11f,
        center = Offset(center.x, center.y + r * 0.20f)
    )
    drawCircle(
        color = Color(0xFF451A03).copy(alpha = alpha),
        radius = r * 0.09f,
        center = Offset(center.x - r * 0.30f, center.y - r * 0.10f)
    )
    drawCircle(
        color = Color(0xFF451A03).copy(alpha = alpha),
        radius = r * 0.09f,
        center = Offset(center.x + r * 0.30f, center.y - r * 0.10f)
    )
}

private fun DrawScope.drawRainbowOrb(
    center: Offset,
    r: Float,
    phase: Float,
    alpha: Float
) {
    drawCircle(
        color = Color(0xFF0F172A).copy(alpha = alpha),
        radius = r * 0.98f,
        center = center
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.65f * alpha),
        radius = r * 0.98f,
        center = center,
        style = Stroke(width = r * 0.1f)
    )
    val colors = TileType.entries.map { it.colorSpec().primary }
    colors.forEachIndexed { idx, col ->
        val angle = phase + idx * (2f * PI.toFloat() / colors.size)
        val orbPos = Offset(
            center.x + r * 0.56f * cos(angle),
            center.y + r * 0.56f * sin(angle)
        )
        drawCircle(
            color = col.copy(alpha = alpha),
            radius = r * 0.22f,
            center = orbPos
        )
    }
    drawCircle(
        color = Color.White.copy(alpha = 0.95f * alpha),
        radius = r * 0.25f,
        center = center
    )
}

private fun DrawScope.drawIceOverlay(
    topLeft: Offset,
    cellSide: Float,
    level: Int
) {
    val corner = CornerRadius(cellSide * 0.18f, cellSide * 0.18f)
    val fillAlpha = if (level >= 2) 0.44f else 0.24f
    val borderAlpha = if (level >= 2) 0.92f else 0.65f

    drawRoundRect(
        brush = Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = fillAlpha + 0.12f),
                GamePalette.SkyIce.copy(alpha = fillAlpha),
                Color(0xFFBAE6FD).copy(alpha = fillAlpha)
            ),
            start = topLeft,
            end = Offset(topLeft.x + cellSide, topLeft.y + cellSide)
        ),
        topLeft = topLeft,
        size = Size(cellSide, cellSide),
        cornerRadius = corner
    )

    drawRoundRect(
        color = Color.White.copy(alpha = borderAlpha),
        topLeft = topLeft,
        size = Size(cellSide, cellSide),
        cornerRadius = corner,
        style = Stroke(width = cellSide * (if (level >= 2) 0.08f else 0.05f))
    )

    // Frost diagonal sheen
    drawLine(
        color = Color.White.copy(alpha = 0.55f),
        start = Offset(topLeft.x + cellSide * 0.16f, topLeft.y + cellSide * 0.34f),
        end = Offset(topLeft.x + cellSide * 0.36f, topLeft.y + cellSide * 0.14f),
        strokeWidth = cellSide * 0.06f,
        cap = StrokeCap.Round
    )
    if (level >= 2) {
        // Thick double-ice crystal X indicator in top-right corner
        val cx = topLeft.x + cellSide * 0.78f
        val cy = topLeft.y + cellSide * 0.22f
        val d = cellSide * 0.11f
        drawLine(
            color = Color.White.copy(alpha = 0.9f),
            start = Offset(cx - d, cy),
            end = Offset(cx + d, cy),
            strokeWidth = cellSide * 0.05f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White.copy(alpha = 0.9f),
            start = Offset(cx, cy - d),
            end = Offset(cx, cy + d),
            strokeWidth = cellSide * 0.05f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawPopParticles(
    positions: Set<Pos>,
    cellSizePx: Float,
    progress: Float
) {
    val alpha = (1f - progress).coerceIn(0f, 1f)
    val spread = cellSizePx * (0.15f + 0.45f * progress)
    val dotR = cellSizePx * 0.07f * (1f - 0.5f * progress)

    for (pos in positions) {
        val cx = (pos.col + 0.5f) * cellSizePx
        val cy = (pos.row + 0.5f) * cellSizePx
        for (i in 0 until 6) {
            val angle = i * (PI / 3.0) + pos.row * 0.4
            val px = cx + (spread * cos(angle)).toFloat()
            val py = cy + (spread * sin(angle)).toFloat()
            drawCircle(
                color = Color.White.copy(alpha = alpha * 0.9f),
                radius = dotR,
                center = Offset(px, py)
            )
        }
    }
}

private fun DrawScope.drawBlastCues(
    cues: List<BlastCue>,
    rows: Int,
    cols: Int,
    cellSizePx: Float,
    progress: Float
) {
    val alpha = (1f - progress * 0.75f).coerceIn(0f, 1f)
    for (cue in cues) {
        when (cue) {
            is BlastCue.RowBeam -> {
                val y = (cue.row + 0.5f) * cellSizePx
                drawLine(
                    color = GamePalette.Gold.copy(alpha = 0.7f * alpha),
                    start = Offset(0f, y),
                    end = Offset(cols * cellSizePx, y),
                    strokeWidth = cellSizePx * 0.42f * (1f - progress * 0.4f),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color.White.copy(alpha = alpha),
                    start = Offset(0f, y),
                    end = Offset(cols * cellSizePx, y),
                    strokeWidth = cellSizePx * 0.16f,
                    cap = StrokeCap.Round
                )
            }
            is BlastCue.ColBeam -> {
                val x = (cue.col + 0.5f) * cellSizePx
                drawLine(
                    color = GamePalette.Gold.copy(alpha = 0.7f * alpha),
                    start = Offset(x, 0f),
                    end = Offset(x, rows * cellSizePx),
                    strokeWidth = cellSizePx * 0.42f * (1f - progress * 0.4f),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color.White.copy(alpha = alpha),
                    start = Offset(x, 0f),
                    end = Offset(x, rows * cellSizePx),
                    strokeWidth = cellSizePx * 0.16f,
                    cap = StrokeCap.Round
                )
            }
            is BlastCue.Explosion -> {
                val cx = (cue.center.col + 0.5f) * cellSizePx
                val cy = (cue.center.row + 0.5f) * cellSizePx
                val maxRad = cellSizePx * (cue.radius + 1.1f) * (0.4f + 0.6f * progress)
                drawCircle(
                    color = GamePalette.Gold.copy(alpha = 0.45f * alpha),
                    radius = maxRad,
                    center = Offset(cx, cy),
                    style = Stroke(width = cellSizePx * 0.22f)
                )
            }
            is BlastCue.RainbowZap -> {
                val start = Offset((cue.from.col + 0.5f) * cellSizePx, (cue.from.row + 0.5f) * cellSizePx)
                val rayColor = cue.color.colorSpec().highlight
                for (target in cue.targets) {
                    val end = Offset((target.col + 0.5f) * cellSizePx, (target.row + 0.5f) * cellSizePx)
                    drawLine(
                        color = rayColor.copy(alpha = 0.85f * alpha),
                        start = start,
                        end = end,
                        strokeWidth = cellSizePx * 0.1f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

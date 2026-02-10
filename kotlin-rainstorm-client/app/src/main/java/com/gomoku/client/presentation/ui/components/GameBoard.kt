package com.gomoku.client.presentation.ui.components

import android.util.Log
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gomoku.client.R
import com.gomoku.client.domain.model.Board
import com.gomoku.client.domain.model.Point
import com.gomoku.client.domain.model.Stone
import com.gomoku.client.presentation.ui.theme.*
import java.util.Locale

@Composable
fun GameBoard(
    board: Board,
    lastMoves: List<Point>,
    moveNumbers: Map<Point, Int> = emptyMap(),
    myColor: Stone,
    isMyTurn: Boolean,
    onCellClick: (Point) -> Unit,
    modifier: Modifier = Modifier,
    requireConfirmation: Boolean = true,
    winningLine: List<Point>? = null,
    theme: com.gomoku.client.presentation.ui.theme.AppTheme = com.gomoku.client.presentation.ui.theme.AppTheme.CLASSIC
) {
    var previewPoint by remember { mutableStateOf<Point?>(null) }
    val textMeasurer = rememberTextMeasurer()

    val boardBg = getBoardBackground(theme)
    val boardBgBrush = getBoardBackgroundBrush(theme)
    val (blackStone, whiteStone) = getStoneColors(theme)
    val boardLineColor = getBoardLineColor(theme)
    val stoneBorderColor = getStoneBorderColor(theme)
    val starPointColor = getStarPointColor(theme)

    Box(
        modifier = modifier
            .aspectRatio(1f)
    ) {
        if (theme == com.gomoku.client.presentation.ui.theme.AppTheme.SPACE) {
            SpaceBackground(modifier = Modifier.fillMaxSize())
        } else {
            // 使用渐变背景或纯色背景
            if (boardBgBrush != null) {
                Box(modifier = Modifier.fillMaxSize().background(boardBgBrush))
            } else {
                Box(modifier = Modifier.fillMaxSize().background(boardBg))
            }
        }

        BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
        ) {
            val maxWidth = maxWidth
            val maxHeight = maxHeight
            val maxSize = if (maxWidth < maxHeight) maxWidth else maxHeight
            val cellSize = maxSize / board.size

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(myColor, isMyTurn, board, previewPoint, requireConfirmation) {
                        detectTapGestures { offset ->
                            val x = (offset.x / cellSize.toPx()).toInt()
                            val y = (offset.y / cellSize.toPx()).toInt()
                            val point = Point(x, y)

                            val inBoundsX = x in 0 until board.size
                            val inBoundsY = y in 0 until board.size
                            val stoneAtPoint = board.getStone(point)
                            val isValid = stoneAtPoint == null || stoneAtPoint == Stone.EMPTY

                            Log.d("GAME", "GameBoard tap: x=$x, y=$y, stoneAtPoint=$stoneAtPoint, isMyTurn=$isMyTurn")

                            if (inBoundsX && inBoundsY && isValid && isMyTurn) {
                                if (!requireConfirmation) {
                                    onCellClick(point)
                                } else if (previewPoint == point) {
                                    previewPoint = null
                                    onCellClick(point)
                                } else {
                                    previewPoint = point
                                }
                            } else {
                                previewPoint = null
                            }
                        }
                    }
            ) {
                val floatCellSize = cellSize.toPx()
                if (theme != com.gomoku.client.presentation.ui.theme.AppTheme.SPACE) {
                    drawRect(Color.Transparent)
                }
                drawBoardLines(board.size, floatCellSize, boardLineColor)
                drawStarPoints(board.size, floatCellSize, theme)
                drawStones(board, lastMoves, moveNumbers, floatCellSize, textMeasurer, blackStone, whiteStone, stoneBorderColor, theme)

                winningLine?.let { line ->
                    Log.d("GameBoard", "WinningLine received: size=${line.size}, points=$line")
                    if (line.size >= 2) {
                        drawWinningLine(line, floatCellSize, board)
                    }
                }

                previewPoint?.let { point ->
                    drawPreviewRing(point, floatCellSize, theme, isBlack = myColor == Stone.BLACK)
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawWinningLine(
    line: List<Point>,
    cellSize: Float,
    board: Board
) {
    Log.d("GameBoard", "drawWinningLine called with ${line.size} points")
    if (line.size < 2) return

    val lineColor = if (board.cells.getOrNull(line.first().y)?.getOrNull(line.first().x) == Stone.BLACK) {
        Color.White
    } else {
        Color.Black
    }

    val startX = cellSize / 2 + line.first().x * cellSize
    val startY = cellSize / 2 + line.first().y * cellSize
    val endX = cellSize / 2 + line.last().x * cellSize
    val endY = cellSize / 2 + line.last().y * cellSize

    drawLine(
        color = lineColor,
        start = Offset(startX, startY),
        end = Offset(endX, endY),
        strokeWidth = 6f
    )

    line.forEach { point ->
        val centerX = cellSize / 2 + point.x * cellSize
        val centerY = cellSize / 2 + point.y * cellSize
        drawCircle(
            color = lineColor,
            radius = cellSize / 2 - 1f,
            center = Offset(centerX, centerY),
            style = Stroke(width = 4f)
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStones(
    board: Board,
    lastMoves: List<Point>,
    moveNumbers: Map<Point, Int>,
    cellSize: Float,
    textMeasurer: TextMeasurer,
    blackStoneColor: Color,
    whiteStoneColor: Color,
    stoneBorderColor: Color,
    theme: com.gomoku.client.presentation.ui.theme.AppTheme
) {
    board.cells.forEachIndexed { rowIndex, row ->
        row.forEachIndexed { colIndex, stone ->
            val point = Point(colIndex, rowIndex)
            
            // Only log non-empty cells to reduce log spam
            if (stone != null && stone != Stone.EMPTY) {
                Log.d("GameBoard", "Drawing stone at point=($colIndex, $rowIndex), stone=$stone")
                val centerX = cellSize / 2 + colIndex * cellSize
                val centerY = cellSize / 2 + rowIndex * cellSize

                val stoneColor = when (stone) {
                    Stone.BLACK -> blackStoneColor
                    Stone.WHITE -> whiteStoneColor
                    else -> {
                        Log.w("GameBoard", "Unknown stone type: $stone")
                        return@forEachIndexed
                    }
                }

                if (stone == Stone.WHITE) {
                    // 白子：先绘制深色描边，再绘制白色填充
                    val radius = cellSize / 2 - 1f
                    val borderWidth = 2f

                    // 绘制深灰色描边
                    drawCircle(
                        color = stoneBorderColor,
                        radius = radius,
                        center = Offset(centerX, centerY)
                    )

                    // 绘制白色填充（内圆）
                    drawCircle(
                        color = stoneColor,
                        radius = radius - borderWidth,
                        center = Offset(centerX, centerY)
                    )
                } else {
                    // 绘制黑子：填充 + 描边
                    val radius = cellSize / 2 - 1f
                    drawCircle(
                        color = stoneColor,
                        radius = radius,
                        center = Offset(centerX, centerY)
                    )
                    // 添加描边增强清晰度
                    drawCircle(
                        color = stoneBorderColor,
                        radius = radius,
                        center = Offset(centerX, centerY),
                        style = Stroke(width = 1.5f)
                    )
                }

                val moveNumber = moveNumbers[point]
                if (moveNumber != null && moveNumber > 0) {
                    val numberText = moveNumber.toString()
                    val fontSize = (cellSize / 8f).coerceAtMost(12f).sp
                    val textResult = textMeasurer.measure(
                        text = numberText,
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = fontSize,
                            color = if (stone == Stone.BLACK) Color.White else Color.Black
                        )
                    )
                    drawText(
                        textMeasurer = textMeasurer,
                        text = numberText,
                        topLeft = Offset(
                            centerX - textResult.size.width / 2,
                            centerY - textResult.size.height / 2
                        ),
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = fontSize,
                            color = if (stone == Stone.BLACK) Color.White else Color.Black
                        )
                    )
                }
            }
        }
    }

    lastMoves.takeLast(2).forEach { point ->
        if (point.x in 0 until board.size && point.y in 0 until board.size &&
            board.cells[point.y][point.x] != Stone.EMPTY) {
            val centerX = cellSize / 2 + point.x * cellSize
            val centerY = cellSize / 2 + point.y * cellSize
            Log.d("GameBoard", "Drawing glow at point=(${point.x}, ${point.y})")
            drawCircle(
                color = PurpleGlow,
                radius = cellSize / 2 - 1f,
                center = Offset(centerX, centerY),
                style = Stroke(width = (cellSize / 2 - 1f) / 6)
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPolygon(color: Color, points: List<Offset>) {
    if (points.isEmpty()) return
    val path = androidx.compose.ui.graphics.Path().apply {
        moveTo(points[0].x, points[0].y)
        points.drop(1).forEach { lineTo(it.x, it.y) }
        close()
    }
    drawPath(path = path, color = color)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBoardLines(size: Int, cellSize: Float, color: Color) {
    val top = cellSize / 2
    val bottom = top + (size - 1) * cellSize
    val left = cellSize / 2
    val right = left + (size - 1) * cellSize

    for (i in 0 until size) {
        val x = cellSize / 2 + i * cellSize
        val y = cellSize / 2 + i * cellSize
        drawLine(color = color, start = Offset(x, top), end = Offset(x, bottom), strokeWidth = 3f)
        drawLine(color = color, start = Offset(left, y), end = Offset(right, y), strokeWidth = 3f)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStarPoints(size: Int, cellSize: Float, theme: com.gomoku.client.presentation.ui.theme.AppTheme) {
    if (size == 15) {
        val starColor = getStarPointColor(theme)
        val starPoints = listOf(
            Triple(3, 3, 1), Triple(7, 7, 1), Triple(11, 3, 1),
            Triple(3, 11, 1), Triple(11, 11, 1)
        )
        starPoints.forEach { (x, y, _) ->
            val centerX = cellSize / 2 + x * cellSize
            val centerY = cellSize / 2 + y * cellSize
            drawCircle(color = starColor, radius = cellSize / 8, center = Offset(centerX, centerY))
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPreviewRing(
    point: Point,
    cellSize: Float,
    theme: com.gomoku.client.presentation.ui.theme.AppTheme,
    isBlack: Boolean
) {
    val centerX = cellSize / 2 + point.x * cellSize
    val centerY = cellSize / 2 + point.y * cellSize
    val radius = cellSize / 2 - 1f

    val glowColor = when (theme) {
        com.gomoku.client.presentation.ui.theme.AppTheme.NEON -> NeonGlow
        com.gomoku.client.presentation.ui.theme.AppTheme.SPACE -> SpacePrimary
        com.gomoku.client.presentation.ui.theme.AppTheme.CANDY -> CandyPrimary
        com.gomoku.client.presentation.ui.theme.AppTheme.TROPICAL -> TropicalPrimary
        com.gomoku.client.presentation.ui.theme.AppTheme.FOREST -> ForestPrimary
        else -> PurpleGlow
    }

    if (isBlack) {
        drawCircle(color = glowColor, radius = radius, center = Offset(centerX, centerY))
        drawCircle(color = Color.Black, radius = radius * 0.3f, center = Offset(centerX, centerY))
    } else {
        drawCircle(color = glowColor, radius = radius, center = Offset(centerX, centerY), style = Stroke(width = 4f))
    }
}

@Composable
fun StoneMarker(
    color: Stone,
    modifier: Modifier = Modifier,
    theme: com.gomoku.client.presentation.ui.theme.AppTheme = com.gomoku.client.presentation.ui.theme.AppTheme.CLASSIC
) {
    val (blackStone, whiteStone) = getStoneColors(theme)

    Box(modifier = modifier.size(24.dp)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2 - 2f
            val isBlack = color == Stone.BLACK

            val stoneColor = when (color) {
                Stone.BLACK -> blackStone
                Stone.WHITE -> whiteStone
                else -> return@Canvas
            }
            if (color == Stone.WHITE) {
                val goldBorderColor = GoldColor
                val borderWidth = 3f
                val outerRadius = radius
                val innerRadius = radius - borderWidth
                drawCircle(
                    color = goldBorderColor,
                    radius = outerRadius,
                    center = Offset(size.width / 2, size.height / 2)
                )
                drawCircle(
                    color = stoneColor,
                    radius = innerRadius,
                    center = Offset(size.width / 2, size.height / 2)
                )
            } else {
                drawCircle(color = stoneColor, radius = radius, center = Offset(size.width / 2, size.height / 2))
            }
        }
    }
}

@Composable
fun TurnIndicator(
    isMyTurn: Boolean,
    modifier: Modifier = Modifier,
    theme: com.gomoku.client.presentation.ui.theme.AppTheme = com.gomoku.client.presentation.ui.theme.AppTheme.CLASSIC,
    timeRemaining: Long? = null,
    timeLimit: Int? = null
) {
    val (_, _) = getStoneColors(theme)
    val textColor = when (theme) {
        com.gomoku.client.presentation.ui.theme.AppTheme.NEON -> NeonPrimary
        else -> OnBackground
    }

    // Convert milliseconds to seconds for display
    val timeRemainingSeconds = timeRemaining?.let { it / 1000f }

    // Timer color: green > 30s, yellow > 10s, red ≤ 10s
    val timerColor by animateColorAsState(
        targetValue = when {
            timeRemainingSeconds == null -> textColor
            timeRemainingSeconds > 30f -> Success
            timeRemainingSeconds > 10f -> Warning
            else -> Error
        },
        animationSpec = tween(durationMillis = 300),
        label = "timerColor"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            androidx.compose.material3.Text(
                text = if (isMyTurn) stringResource(R.string.turn_indicator) else stringResource(R.string.opponent_turn),
                color = if (isMyTurn) Success else textColor
            )
            StoneMarker(color = if (isMyTurn) Stone.BLACK else Stone.WHITE, theme = theme)

            // Show countdown timer if available
            if (timeRemaining != null) {
                val totalSeconds = timeRemaining / 1000
                val minutes = (totalSeconds / 60).toInt()
                val seconds = (totalSeconds % 60).toInt()
                val timeText = if (minutes > 0) {
                    String.format(Locale.getDefault(), "%d:%02d", minutes, seconds)
                } else {
                    String.format(Locale.getDefault(), "0:%02d", seconds)
                }

                Spacer(modifier = Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .background(
                            color = timerColor.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    androidx.compose.material3.Text(
                        text = timeText,
                        color = timerColor,
                        style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        modifier = Modifier.width(56.dp),  // Fixed width to prevent jitter
                        textAlign = TextAlign.Center  // Center text for consistent appearance
                    )
                }
            }
        }

        // Progress bar under the turn indicator
        if (timeRemaining != null && timeLimit != null && timeLimit > 0) {
            Spacer(modifier = Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { (timeRemaining / timeLimit.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth(0.6f)
                    .height(4.dp),
                color = timerColor,
                trackColor = timerColor.copy(alpha = 0.15f)
            )
        }
    }
}

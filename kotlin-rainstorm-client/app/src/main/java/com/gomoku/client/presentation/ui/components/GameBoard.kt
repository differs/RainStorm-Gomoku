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
import androidx.compose.ui.graphics.Color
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
    val (blackStone, whiteStone) = getStoneColors(theme)
    val boardLineColor = getBoardLineColor(theme)

    Box(
        modifier = modifier
            .aspectRatio(1f)
    ) {
        if (theme == com.gomoku.client.presentation.ui.theme.AppTheme.SPACE) {
            SpaceBackground(modifier = Modifier.fillMaxSize())
        } else {
            Box(modifier = Modifier.fillMaxSize().background(boardBg))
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
                drawStones(board, lastMoves, moveNumbers, floatCellSize, textMeasurer, blackStone, whiteStone, theme)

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

            // Emoji overlay for CAT and DOG themes
            if (theme == com.gomoku.client.presentation.ui.theme.AppTheme.CAT || theme == com.gomoku.client.presentation.ui.theme.AppTheme.DOG) {
                EmojiStonesOverlay(
                    board = board,
                    theme = theme,
                    cellSize = cellSize
                )
            }
        }
    }
}

@Composable
private fun EmojiStonesOverlay(
    board: Board,
    theme: com.gomoku.client.presentation.ui.theme.AppTheme,
    cellSize: androidx.compose.ui.unit.Dp
) {
    Box(modifier = Modifier.fillMaxSize()) {
        board.cells.forEachIndexed { rowIndex, row ->
            row.forEachIndexed { colIndex, stone ->
                if (stone != null && stone != Stone.EMPTY) {
                    val (emoji, borderColor) = when (theme) {
                        com.gomoku.client.presentation.ui.theme.AppTheme.CAT -> {
                            // 猫和老鼠主题：黑色一方用黑猫🐈‍⬛，白色一方用老鼠🐭
                            if (stone == Stone.BLACK) "🐈‍⬛" to Color.Black else "🐭" to Color.White
                        }
                        com.gomoku.client.presentation.ui.theme.AppTheme.DOG -> {
                            // 狗和鸡主题：黑色一方用狗🐕，白色一方用鸡🐔
                            if (stone == Stone.BLACK) "🐕" to Color.Black else "🐔" to Color.White
                        }
                        else -> "" to Color.Transparent
                    }

                    if (emoji.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .offset(
                                    x = cellSize * colIndex,
                                    y = cellSize * rowIndex
                                )
                                .size(cellSize)
                                .background(Color.Transparent)
                                .border(
                                    width = 2.dp,
                                    color = borderColor,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = emoji,
                                fontSize = (cellSize.value * 0.7).sp
                            )
                        }
                    }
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
    theme: com.gomoku.client.presentation.ui.theme.AppTheme
) {
    board.cells.forEachIndexed { rowIndex, row ->
        row.forEachIndexed { colIndex, stone ->
            val point = Point(colIndex, rowIndex)
            Log.d("GameBoard", "Checking point=($colIndex, $rowIndex), stone=$stone")

            if (stone != null && stone != Stone.EMPTY) {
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

                when (theme) {
                    com.gomoku.client.presentation.ui.theme.AppTheme.CAT,
                    com.gomoku.client.presentation.ui.theme.AppTheme.DOG -> {
                        // Skip - rendered as emoji overlay
                    }
                    else -> {
                        if (stone == Stone.WHITE) {
                            // 白子：先绘制深色描边，再绘制白色填充
                            val radius = cellSize / 2 - 1f
                            val borderWidth = 2f
                            
                            // 绘制深灰色描边
                            drawCircle(
                                color = Color(0xFF333333),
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
                                color = Color(0xFF333333),  // 深灰色描边
                                radius = radius,
                                center = Offset(centerX, centerY),
                                style = Stroke(width = 1.5f)
                            )
                        }
                    }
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

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCatHead(
    centerX: Float,
    centerY: Float,
    radius: Float,
    isBlack: Boolean
) {
    val faceColor = if (isBlack) Color(0xFF5D4037) else Color(0xFFFFAB91)
    val earColor = if (isBlack) Color(0xFF3E2723) else Color(0xFFFF8A65)
    val innerEarColor = if (isBlack) Color(0xFF8D6E63) else Color(0xFFFFCCBC)
    val noseColor = if (isBlack) Color(0xFF3E2723) else Color(0xFFFF8A65)

    val faceRadius = radius * 0.85f

    drawCircle(color = faceColor, radius = faceRadius, center = Offset(centerX, centerY))

    val earSize = radius * 0.5f
    val earOffset = radius * 0.65f

    val leftEar = listOf(
        Offset(centerX - earOffset, centerY - faceRadius * 0.3f),
        Offset(centerX - earOffset - earSize * 0.4f, centerY - faceRadius - earSize * 0.3f),
        Offset(centerX - earOffset + earSize * 0.3f, centerY - faceRadius * 0.6f)
    )
    drawPolygon(color = earColor, points = leftEar)
    drawPolygon(color = innerEarColor, points = leftEar.map { Offset(it.x + earSize * 0.1f, it.y + earSize * 0.15f) })

    val rightEar = listOf(
        Offset(centerX + earOffset, centerY - faceRadius * 0.3f),
        Offset(centerX + earOffset + earSize * 0.4f, centerY - faceRadius - earSize * 0.3f),
        Offset(centerX + earOffset - earSize * 0.3f, centerY - faceRadius * 0.6f)
    )
    drawPolygon(color = earColor, points = rightEar)
    drawPolygon(color = innerEarColor, points = rightEar.map { Offset(it.x - earSize * 0.1f, it.y + earSize * 0.15f) })

    val eyeRadius = radius * 0.18f
    val eyeOffset = radius * 0.3f
    val eyeY = centerY - radius * 0.1f
    val eyeColor = if (isBlack) Color(0xFF90CAF9) else Color(0xFF1565C0)
    val pupilColor = Color.Black

    drawCircle(color = Color.White, radius = eyeRadius * 1.2f, center = Offset(centerX - eyeOffset, eyeY))
    drawCircle(color = Color.White, radius = eyeRadius * 1.2f, center = Offset(centerX + eyeOffset, eyeY))
    drawCircle(color = eyeColor, radius = eyeRadius, center = Offset(centerX - eyeOffset, eyeY))
    drawCircle(color = eyeColor, radius = eyeRadius, center = Offset(centerX + eyeOffset, eyeY))
    drawCircle(color = pupilColor, radius = eyeRadius * 0.5f, center = Offset(centerX - eyeOffset, eyeY))
    drawCircle(color = pupilColor, radius = eyeRadius * 0.5f, center = Offset(centerX + eyeOffset, eyeY))

    val noseRadius = radius * 0.12f
    drawCircle(color = noseColor, radius = noseRadius, center = Offset(centerX, centerY + radius * 0.15f))

    val mouthColor = if (isBlack) Color(0xFF3E2723) else Color(0xFFE65100)
    drawLine(color = mouthColor, start = Offset(centerX, centerY + radius * 0.25f), end = Offset(centerX - radius * 0.2f, centerY + radius * 0.35f), strokeWidth = 2f)
    drawLine(color = mouthColor, start = Offset(centerX, centerY + radius * 0.25f), end = Offset(centerX + radius * 0.2f, centerY + radius * 0.35f), strokeWidth = 2f)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDogHead(
    centerX: Float,
    centerY: Float,
    radius: Float,
    isBlack: Boolean
) {
    val faceColor = if (isBlack) Color(0xFF1565C0) else Color(0xFF64B5F6)
    val earColor = if (isBlack) Color(0xFF0D47A1) else Color(0xFF1976D2)
    val innerEarColor = if (isBlack) Color(0xFF42A5F5) else Color(0xFFBBDEFB)
    val noseColor = if (isBlack) Color(0xFF0D47A1) else Color(0xFF1565C0)

    val faceRadius = radius * 0.9f

    drawCircle(color = faceColor, radius = faceRadius, center = Offset(centerX, centerY))

    val earWidth = radius * 0.45f
    val earHeight = radius * 0.7f
    val earOffset = radius * 0.55f

    val leftEar = listOf(
        Offset(centerX - earOffset, centerY - faceRadius * 0.2f),
        Offset(centerX - earOffset - earWidth * 0.8f, centerY + earHeight * 0.3f),
        Offset(centerX - earOffset + earWidth * 0.3f, centerY + earHeight * 0.5f)
    )
    drawPolygon(color = earColor, points = leftEar)
    drawPolygon(color = innerEarColor, points = leftEar.map { Offset(it.x + earWidth * 0.15f, it.y - earHeight * 0.1f) })

    val rightEar = listOf(
        Offset(centerX + earOffset, centerY - faceRadius * 0.2f),
        Offset(centerX + earOffset + earWidth * 0.8f, centerY + earHeight * 0.3f),
        Offset(centerX + earOffset - earWidth * 0.3f, centerY + earHeight * 0.5f)
    )
    drawPolygon(color = earColor, points = rightEar)
    drawPolygon(color = innerEarColor, points = rightEar.map { Offset(it.x - earWidth * 0.15f, it.y - earHeight * 0.1f) })

    val eyeRadius = radius * 0.15f
    val eyeOffset = radius * 0.25f
    val eyeY = centerY - radius * 0.15f
    val eyeColor = if (isBlack) Color(0xFF1A237E) else Color(0xFF0D47A1)
    val pupilColor = Color.White

    drawCircle(color = eyeColor, radius = eyeRadius, center = Offset(centerX - eyeOffset, eyeY))
    drawCircle(color = eyeColor, radius = eyeRadius, center = Offset(centerX + eyeOffset, eyeY))
    drawCircle(color = pupilColor, radius = eyeRadius * 0.4f, center = Offset(centerX - eyeOffset, eyeY))
    drawCircle(color = pupilColor, radius = eyeRadius * 0.4f, center = Offset(centerX + eyeOffset, eyeY))

    val noseWidth = radius * 0.25f
    val noseHeight = radius * 0.18f
    drawOval(color = noseColor, topLeft = Offset(centerX - noseWidth / 2, centerY + radius * 0.05f), size = androidx.compose.ui.geometry.Size(noseWidth, noseHeight))

    val tongueColor = if (isBlack) Color(0xFFEF5350) else Color(0xFFFF8A80)
    val tongueRadius = radius * 0.2f
    drawCircle(color = tongueColor, radius = tongueRadius, center = Offset(centerX, centerY + radius * 0.55f))
    drawLine(color = Color(0xFFE53935), start = Offset(centerX - tongueRadius * 0.3f, centerY + radius * 0.55f), end = Offset(centerX + tongueRadius * 0.3f, centerY + radius * 0.55f), strokeWidth = 1f)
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
        val starColor = when (theme) {
            com.gomoku.client.presentation.ui.theme.AppTheme.NEON -> NeonPrimary
            com.gomoku.client.presentation.ui.theme.AppTheme.SPACE -> SpacePrimaryLight
            com.gomoku.client.presentation.ui.theme.AppTheme.CANDY -> CandyPrimary
            com.gomoku.client.presentation.ui.theme.AppTheme.TROPICAL -> TropicalPrimary
            com.gomoku.client.presentation.ui.theme.AppTheme.FOREST -> ForestPrimary
            else -> Color.Black
        }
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

            when (theme) {
                com.gomoku.client.presentation.ui.theme.AppTheme.CAT -> {
                    drawCatHead(size.width / 2, size.height / 2, radius, isBlack)
                }
                com.gomoku.client.presentation.ui.theme.AppTheme.DOG -> {
                    drawDogHead(size.width / 2, size.height / 2, radius, isBlack)
                }
                else -> {
                    val stoneColor = when (color) {
                        Stone.BLACK -> blackStone
                        Stone.WHITE -> whiteStone
                        else -> return@Canvas
                    }
                    if (color == Stone.WHITE) {
                        val goldBorderColor = Color(0xFFFFD700)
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
    }
}

@Composable
fun TurnIndicator(
    isMyTurn: Boolean,
    modifier: Modifier = Modifier,
    theme: com.gomoku.client.presentation.ui.theme.AppTheme = com.gomoku.client.presentation.ui.theme.AppTheme.CLASSIC,
    timeRemaining: Float? = null,
    timeLimit: Int? = null
) {
    val (_, _) = getStoneColors(theme)
    val textColor = when (theme) {
        com.gomoku.client.presentation.ui.theme.AppTheme.NEON -> NeonPrimary
        else -> OnBackground
    }

    // Timer color: green > 30s, yellow > 10s, red ≤ 10s
    val timerColor by animateColorAsState(
        targetValue = when {
            timeRemaining == null -> textColor
            timeRemaining > 30f -> Color(0xFF4CAF50) // Green
            timeRemaining > 10f -> Color(0xFFFFC107) // Yellow/Amber
            else -> Color(0xFFF44336) // Red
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
                val minutes = (timeRemaining / 60).toInt()
                val seconds = (timeRemaining % 60).toInt()
                val timeText = if (minutes > 0) {
                    String.format("%d:%02d", minutes, seconds)
                } else {
                    String.format("0:%02d", seconds)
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
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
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

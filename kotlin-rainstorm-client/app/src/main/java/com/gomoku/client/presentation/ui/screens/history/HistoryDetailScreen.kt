package com.gomoku.client.presentation.ui.screens.history

import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gomoku.client.R
import com.gomoku.client.domain.model.GameHistoryItem
import com.gomoku.client.domain.model.Stone
import com.gomoku.client.presentation.ui.theme.Error
import com.gomoku.client.presentation.ui.theme.Success
import com.gomoku.client.presentation.ui.theme.Warning

@Composable
fun HistoryDetailScreen(
    historyItem: GameHistoryItem,
    onBack: () -> Unit
) {
    Log.d("HistoryDetail", "HistoryDetailScreen opened:")
    Log.d("HistoryDetail", "  id=${historyItem.id}")
    Log.d("HistoryDetail", "  gameMode=${historyItem.gameMode}")
    Log.d("HistoryDetail", "  boardSize=${historyItem.boardSize}")
    Log.d("HistoryDetail", "  boardState.size=${historyItem.boardState.size}")
    Log.d("HistoryDetail", "  boardState=${historyItem.boardState.take(20).toList()}...")

    val board = remember(historyItem) {
        val b = historyItem.getBoard()
        Log.d("HistoryDetail", "  Restored board: size=${b.size}")
        Log.d("HistoryDetail", "  Non-empty cells count=${b.cells.flatten().count { it != Stone.EMPTY }}")
        b
    }

    val boardSize = historyItem.boardSize
    val boardBg = Color(0xFFDEB887)
    val lineColor = Color(0xFF8B4513)
    val blackStoneColor = Color(0xFF1E1E1E)
    val whiteStoneColor = Color(0xFFF5F5F5)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.game_review)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = historyItem.formattedTime,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = historyItem.gameMode,
                        style = MaterialTheme.typography.titleMedium
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    val outcomeColor = when {
                        historyItem.isWin -> Success
                        historyItem.isLose -> Error
                        else -> Warning
                    }
                    val outcomeText = when {
                        historyItem.isWin -> stringResource(R.string.win)
                        historyItem.isLose -> stringResource(R.string.lose)
                        else -> stringResource(R.string.draw)
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${stringResource(R.string.result)}: ",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Surface(
                            color = outcomeColor,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = outcomeText,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }

                    Text(
                        text = "${stringResource(R.string.variant)}: ${historyItem.variant}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "${stringResource(R.string.color)}: ${historyItem.myColor}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "${stringResource(R.string.moves)}: ${historyItem.moveCount}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    historyItem.eloChange?.let { change ->
                        Text(
                            text = "${stringResource(R.string.elo_change)}: ${if (change >= 0) "+" else ""}$change",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (change >= 0) Success else Error
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .background(boardBg)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cellSizePx = size.width / boardSize

                        val top = cellSizePx / 2f
                        val bottom = top + (boardSize - 1) * cellSizePx
                        val left = cellSizePx / 2f
                        val right = left + (boardSize - 1) * cellSizePx

                        for (i in 0 until boardSize) {
                            val x = cellSizePx / 2f + i * cellSizePx
                            val y = cellSizePx / 2f + i * cellSizePx
                            drawLine(
                                color = lineColor,
                                start = Offset(x, top),
                                end = Offset(x, bottom),
                                strokeWidth = 3f
                            )
                            drawLine(
                                color = lineColor,
                                start = Offset(left, y),
                                end = Offset(right, y),
                                strokeWidth = 3f
                            )
                        }

                        if (boardSize == 15) {
                            val starPoints = listOf(
                                Triple(3, 3, 1), Triple(7, 7, 1), Triple(11, 3, 1),
                                Triple(3, 11, 1), Triple(11, 11, 1)
                            )
                            starPoints.forEach { (x, y, _) ->
                                val centerX = cellSizePx / 2f + x * cellSizePx
                                val centerY = cellSizePx / 2f + y * cellSizePx
                                drawCircle(
                                    color = Color.Black,
                                    radius = cellSizePx / 8f,
                                    center = Offset(centerX, centerY)
                                )
                            }
                        }

                        val cells = board.cells
                        for (rowIndex in cells.indices) {
                            val row = cells[rowIndex]
                            for (colIndex in row.indices) {
                                val stone = row[colIndex]
                                if (stone == Stone.EMPTY) {
                                    continue
                                }

                                val centerX = cellSizePx / 2f + colIndex * cellSizePx
                                val centerY = cellSizePx / 2f + rowIndex * cellSizePx
                                val radius = cellSizePx / 2f - 1f

                                if (stone == Stone.WHITE) {
                                    val goldBorderColor = Color(0xFFFFD700)
                                    val borderWidth = 3f
                                    val outerRadius = radius
                                    val innerRadius = radius - borderWidth
                                    drawCircle(
                                        color = goldBorderColor,
                                        radius = outerRadius,
                                        center = Offset(centerX, centerY)
                                    )
                                    drawCircle(
                                        color = whiteStoneColor,
                                        radius = innerRadius,
                                        center = Offset(centerX, centerY)
                                    )
                                } else {
                                    drawCircle(
                                        color = blackStoneColor,
                                        radius = radius,
                                        center = Offset(centerX, centerY)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Text(
                text = stringResource(R.string.board_preview_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

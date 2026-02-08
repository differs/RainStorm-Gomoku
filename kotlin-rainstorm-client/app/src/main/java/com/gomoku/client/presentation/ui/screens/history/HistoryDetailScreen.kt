package com.gomoku.client.presentation.ui.screens.history

import android.util.Log
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gomoku.client.R
import com.gomoku.client.domain.model.GameHistoryItem
import com.gomoku.client.domain.model.Point
import com.gomoku.client.domain.model.Stone
import com.gomoku.client.presentation.ui.components.GameBoard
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(16.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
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

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "${stringResource(R.string.opponent)}: ${historyItem.opponentName}",
                            style = MaterialTheme.typography.bodyMedium
                        )

                        if (historyItem.opponentElo != null) {
                            Text(
                                text = "ELO: ${historyItem.myElo} vs ${historyItem.opponentElo}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        historyItem.eloChange?.let { change ->
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${stringResource(R.string.elo_change)}: ${if (change >= 0) "+" else ""}$change",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (change >= 0) Success else Error
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                ) {
                    GameBoard(
                        board = board,
                        lastMoves = emptyList(),
                        moveNumbers = emptyMap(),
                        myColor = Stone.BLACK,
                        isMyTurn = false,
                        onCellClick = {},
                        winningLine = historyItem.winningLine.map { (x, y) -> Point(x, y) }.takeIf { it.isNotEmpty() },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            item {
                Text(
                    text = stringResource(R.string.board_preview_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

package com.gomoku.client.presentation.ui.screens.history

import android.util.Log
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.gomoku.client.R
import com.gomoku.client.domain.model.GameHistoryItem
import com.gomoku.client.domain.model.Point
import com.gomoku.client.domain.model.Stone
import com.gomoku.client.presentation.ui.components.GameBoard
import com.gomoku.client.presentation.ui.theme.Error
import com.gomoku.client.presentation.ui.theme.Success
import com.gomoku.client.presentation.ui.theme.Warning
import com.gomoku.client.presentation.viewmodel.HistoryViewModel

@Composable
fun HistoryDetailScreen(
    historyId: String,
    onBack: () -> Unit
) {
    val viewModel: HistoryViewModel = hiltViewModel()
    val historyItem by viewModel.selectedHistoryItem.collectAsState()

    LaunchedEffect(historyId) {
        Log.d("HistoryDetail", "Loading history item: id=$historyId")
        viewModel.loadHistoryItem(historyId)
    }

    Log.d("HistoryDetail", "HistoryDetailScreen opened:")
    Log.d("HistoryDetail", "  historyId=$historyId")
    Log.d("HistoryDetail", "  historyItem=${historyItem?.id}")

    if (historyItem == null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return@HistoryDetailScreen
    }

    val item = historyItem!!

    Log.d("HistoryDetail", "  gameMode=${item.gameMode}")
    Log.d("HistoryDetail", "  boardSize=${item.boardSize}")
    Log.d("HistoryDetail", "  boardState.size=${item.boardState.size}")

    val board = remember(item) {
        val b = item.getBoard()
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
                            text = item.formattedTime,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = item.gameMode,
                            style = MaterialTheme.typography.titleMedium
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        val outcomeColor = when {
                            item.isWin -> Success
                            item.isLose -> Error
                            else -> Warning
                        }
                        val outcomeText = when {
                            item.isWin -> stringResource(R.string.win)
                            item.isLose -> stringResource(R.string.lose)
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
                            text = "${stringResource(R.string.variant)}: ${item.variant}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "${stringResource(R.string.color)}: ${item.myColor}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "${stringResource(R.string.moves)}: ${item.moveCount}",
                            style = MaterialTheme.typography.bodyMedium
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "${stringResource(R.string.opponent)}: ${item.opponentName}",
                            style = MaterialTheme.typography.bodyMedium
                        )

                        if (item.opponentElo != null) {
                            Text(
                                text = "ELO: ${item.myElo} vs ${item.opponentElo}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        item.eloChange?.let { change ->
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
                        winningLine = item.winningLine.map { (x, y) -> Point(x, y) }.takeIf { it.isNotEmpty() },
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

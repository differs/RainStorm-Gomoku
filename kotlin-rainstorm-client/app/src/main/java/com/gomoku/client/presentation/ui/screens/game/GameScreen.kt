package com.gomoku.client.presentation.ui.screens.game

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.gomoku.client.R
import com.gomoku.client.ads.BannerAdView
import com.gomoku.client.domain.model.*
import com.gomoku.client.presentation.ui.components.GameBoard
import com.gomoku.client.presentation.ui.components.TurnIndicator
import com.gomoku.client.presentation.ui.theme.AppTheme
import com.gomoku.client.presentation.viewmodel.OnlineGameViewModel
import com.gomoku.client.presentation.viewmodel.events.OnlineGameEvent
import com.gomoku.client.presentation.viewmodel.events.OpponentInfo
import com.gomoku.client.presentation.viewmodel.events.UiEvent
import com.gomoku.client.util.CountryFlags
import kotlinx.coroutines.delay

@Composable
fun GameScreen(
    onlineGameViewModel: OnlineGameViewModel = hiltViewModel(),
    onGameOver: () -> Unit,
    onBackToMenu: () -> Unit
) {
    val game = onlineGameViewModel.currentGame.collectAsState().value
    val gameStatus = onlineGameViewModel.gameStatus.collectAsState().value
    val opponentInfo by onlineGameViewModel.opponentInfo.collectAsState()
    val onlineGameEvents = onlineGameViewModel.onlineGameEvents
    val uiEvents = onlineGameViewModel.uiEvents
    val currentTheme by onlineGameViewModel.appTheme.collectAsState()
    val timeRemaining by onlineGameViewModel.turnTimeRemaining.collectAsState()
    val timeLimit by onlineGameViewModel.turnTimeLimit.collectAsState()

    var showResignDialog by remember { mutableStateOf(false) }
    var gameResult by remember { mutableStateOf<GameOutcome?>(null) }

    LaunchedEffect(gameStatus) {
        android.util.Log.d("GameScreen", "gameStatus changed to: $gameStatus")
        if (gameStatus == GameStatus.GAME_OVER) {
            android.util.Log.d("GameScreen", "Game over! Waiting for render...")
            // 延迟跳转，让最后一个棋子有时间渲染
            delay(500)
            android.util.Log.d("GameScreen", "Navigating to OnlineGameOverScreen...")
            onGameOver()
        }
    }

    LaunchedEffect(Unit) {
        onlineGameEvents.collect { event ->
            when (event) {
                is OnlineGameEvent.GameResigned -> { showResignDialog = false }
                is OnlineGameEvent.GameWon -> {
                    gameResult = GameOutcome.WIN
                }
                is OnlineGameEvent.GameLost -> {
                    gameResult = GameOutcome.LOSE
                }
                is OnlineGameEvent.GameDraw -> {
                    gameResult = com.gomoku.client.domain.model.GameOutcome.DRAW
                }
                else -> {}
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.game)) },
                navigationIcon = {
                    IconButton(onClick = onBackToMenu) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    if (gameStatus == GameStatus.IN_PROGRESS) {
                        IconButton(onClick = { showResignDialog = true }) {
                            Icon(Icons.Default.Flag, contentDescription = stringResource(R.string.resign))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        bottomBar = {
            BannerAdView(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            )
        }
    ) { paddingValues ->
        if (game == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Opponent info
                OpponentCard(opponentInfo)

                Spacer(modifier = Modifier.height(8.dp))

                // Game info
                GameInfoCard(game)

                Spacer(modifier = Modifier.height(16.dp))

                // Turn indicator with countdown timer
                TurnIndicator(
                    isMyTurn = game.isMyTurn,
                    myColor = game.myColor ?: com.gomoku.client.domain.model.Stone.BLACK,
                    modifier = Modifier.padding(vertical = 8.dp),
                    timeRemaining = timeRemaining,
                    timeLimit = timeLimit
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Game board - 使用 moveNumber 作为 key 强制重新渲染
                androidx.compose.runtime.key("board_${game.id}_${game.moveNumber}") {
                    GameBoard(
                        board = game.board,
                        lastMoves = game.lastMovesHistory.takeLast(2),
                        moveNumbers = game.moveNumbers,
                        myColor = game.myColor,
                        isMyTurn = game.isMyTurn,
                        onCellClick = { point ->
                            onlineGameViewModel.makeMove(point)
                        },
                        requireConfirmation = true,
                        winningLine = game.winningLine.also {
                            android.util.Log.d("GameScreen", "Passing winningLine to GameBoard: ${game.winningLine}")
                        },
                        theme = currentTheme,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .padding(4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Move counter
                Text(
                    text = stringResource(R.string.move_counter, game.moveNumber),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }

    if (showResignDialog) {
        AlertDialog(
            onDismissRequest = { showResignDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.end_game)) },
            text = { Text(stringResource(R.string.confirm_resign)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onlineGameViewModel.resign()
                        showResignDialog = false
                    }
                ) {
                    Text(stringResource(R.string.resign))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResignDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun OpponentCard(opponentInfo: com.gomoku.client.presentation.viewmodel.events.OpponentInfo?) {
    opponentInfo?.let { info ->
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = com.gomoku.client.util.CountryFlags.getFlag(info.countryCode),
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = info.nickname ?: "${info.id.take(8)}...",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Row {
                            Text(
                                text = stringResource(R.string.elo_format, info.elo),
                                style = MaterialTheme.typography.labelMedium
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = info.rankName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = stringResource(R.string.opponent_id, "${info.id.take(8)}..."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun GameInfoCard(game: GameRoom) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.variant_info, game.rules.variant.name, game.rules.boardSize),
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = stringResource(R.string.your_color, game.myColor.name),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

package com.gomoku.client.presentation.ui.screens.game

import android.app.Activity
import kotlinx.coroutines.delay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.gomoku.client.R
import com.gomoku.client.ads.AdManager
import com.gomoku.client.ads.BannerAdView
import com.gomoku.client.domain.model.*
import com.gomoku.client.presentation.ui.components.GameBoard
import com.gomoku.client.presentation.ui.theme.AppTheme
import com.gomoku.client.presentation.ui.theme.GoldColor
import com.gomoku.client.presentation.viewmodel.LocalGameViewModel
import com.gomoku.client.presentation.viewmodel.events.LocalGameEvent

enum class RewardedAdAction {
    UNDO
}

@Composable
fun LocalGameScreen(
    viewModel: LocalGameViewModel = hiltViewModel(),
    onGameOver: () -> Unit,
    onBackToMenu: () -> Unit
) {
    val gameState = viewModel.gameState.collectAsState().value
    val uiState = viewModel.uiState.collectAsState().value
    val isAiTurn = uiState.isAiTurn
    val aiDifficulty = uiState.aiDifficulty
    val uiEvents = viewModel.uiEvents
    val currentTheme by viewModel.appTheme.collectAsState()
    val context = LocalContext.current
    val activity = context as Activity

    var showResignDialog by remember { mutableStateOf(false) }
    var showPauseDialog by remember { mutableStateOf(false) }
    var showColorSelectionDialog by remember { mutableStateOf(false) }
    var showRewardedAdDialog by remember { mutableStateOf(false) }
    var rewardedAdAction by remember { mutableStateOf<RewardedAdAction?>(null) }

    LaunchedEffect(gameState.isGameOver) {
        if (gameState.isGameOver) {
            android.util.Log.d("LocalGameScreen", "Game over! Waiting 3 seconds before showing result...")
            delay(3000)
            android.util.Log.d("LocalGameScreen", "3 seconds elapsed, triggering onGameOver()")
            onGameOver()
        }
    }

    LaunchedEffect(Unit) {
        uiEvents.collect { event ->
            when (event) {
                is LocalGameUiEvent.GameResigned -> { showResignDialog = false }
                is LocalGameUiEvent.InvalidMove -> { /* Handle invalid move */ }
                is LocalGameUiEvent.GameOver -> { showResignDialog = false }
            }
        }
    }

    val gameTitle = when (uiState.selectedColor.opposite()) {
        Stone.BLACK -> stringResource(R.string.local_mode_pvp)
        Stone.WHITE -> stringResource(R.string.vs_ai_format, aiDifficulty.name.lowercase().replaceFirstChar { it.uppercase() })
        else -> stringResource(R.string.local_mode_pvp)
    }

    val opponentName = when {
        uiState.selectedColor == Stone.BLACK && !uiState.isAiTurn -> stringResource(R.string.player_2)
        uiState.selectedColor == Stone.WHITE && uiState.isAiTurn -> stringResource(R.string.ai)
        uiState.selectedColor == Stone.BLACK -> stringResource(R.string.ai)
        else -> stringResource(R.string.player_2)
    }

    val opponentElo = when {
        uiState.isAiTurn -> when (aiDifficulty) {
            AIDifficulty.EASY -> 800
            AIDifficulty.MEDIUM -> 1200
            AIDifficulty.HARD -> 1800
        }
        else -> null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(gameTitle) },
                navigationIcon = {
                    IconButton(onClick = onBackToMenu) {
                        Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    if (!gameState.isGameOver) {
                        IconButton(onClick = { showPauseDialog = true }) {
                            Icon(Icons.Default.Pause, contentDescription = stringResource(R.string.pause))
                        }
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
            Column {
                BannerAdView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LocalOpponentCard(
                opponentName = opponentName,
                opponentElo = opponentElo
            )

            Spacer(modifier = Modifier.height(8.dp))

            LocalGameInfoCard(aiDifficulty = aiDifficulty)

            Spacer(modifier = Modifier.height(16.dp))

            LocalTurnIndicator(
                currentPlayer = gameState.currentPlayer,
                isAiTurn = isAiTurn,
                selectedColor = uiState.selectedColor
            )

            Spacer(modifier = Modifier.height(8.dp))

            Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f).padding(4.dp)) {
                GameBoard(
                    board = gameState.board,
                    lastMoves = gameState.lastMovesHistory.takeLast(2),
                    moveNumbers = gameState.moveNumbers,
                    myColor = uiState.selectedColor ?: Stone.BLACK,
                    isMyTurn = uiState.selectedColor?.let {
                        gameState.currentPlayer == it
                    } ?: false,
                    onCellClick = { point ->
                        viewModel.placeStone(point)
                    },
                    requireConfirmation = true,
                    winningLine = gameState.winningLine,
                    theme = currentTheme,
                    modifier = Modifier.fillMaxSize()
                )

                if (uiState.selectedColor == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable {
                                showColorSelectionDialog = true
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.95f)
                            )
                        ) {
                            Text(
                                text = stringResource(R.string.click_to_select_color),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            LocalMoveCounter(moveCount = uiState.moveCount)

            // Undo button for both LOCAL_PVP and LOCAL_AI (requires watching ad)
            if (gameMode == GameMode.LOCAL_PVP || gameMode == GameMode.LOCAL_AI) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Undo button (requires watching ad)
                    TextButton(
                        onClick = {
                            if (uiState.moveHistory.isNotEmpty()) {
                                rewardedAdAction = RewardedAdAction.UNDO
                                showRewardedAdDialog = true
                            }
                        },
                        enabled = uiState.moveHistory.isNotEmpty()
                    ) {
                        Icon(
                            Icons.Default.Undo,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            stringResource(R.string.undo_with_ad),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }

    if (showResignDialog) {
        AlertDialog(
            onDismissRequest = { showResignDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.end_game)) },
            text = {
                Text(stringResource(R.string.confirm_forfeit))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearGame()
                        showResignDialog = false
                        onBackToMenu()
                    }
                ) {
                    Text(stringResource(R.string.end_game))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResignDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showPauseDialog) {
        AlertDialog(
            onDismissRequest = { showPauseDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.game_paused)) },
            text = { Text(stringResource(R.string.pause_question)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearGame()
                        showPauseDialog = false
                        onBackToMenu()
                    }
                ) {
                    Text(stringResource(R.string.return_to_menu))
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { showPauseDialog = false }) {
                        Text(stringResource(R.string.resume))
                    }
                }
            }
        )
    }

    if (showColorSelectionDialog) {
        AlertDialog(
            onDismissRequest = { showColorSelectionDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.select_color)) },
            text = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable {
                            viewModel.setPlayerColor(Stone.BLACK)
                            showColorSelectionDialog = false
                        }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Color.Black),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "①",
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.black_first),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable {
                            viewModel.setPlayerColor(Stone.WHITE)
                            showColorSelectionDialog = false
                            viewModel.startNewGame()
                        }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .border(1.dp, Color.Gray, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "②",
                                color = Color.Black,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.white_second),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showColorSelectionDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showRewardedAdDialog) {
        AlertDialog(
            onDismissRequest = { showRewardedAdDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    when (rewardedAdAction) {
                        RewardedAdAction.UNDO -> stringResource(R.string.undo)
                        RewardedAdAction.ONLINE_GAME_BONUS -> stringResource(R.string.ad_bonus_title)
                        null -> stringResource(R.string.watch_ad)
                    }
                )
            },
            text = {
                Text(
                    when (rewardedAdAction) {
                        RewardedAdAction.UNDO -> stringResource(R.string.undo_ad_message)
                        RewardedAdAction.ONLINE_GAME_BONUS -> stringResource(R.string.ad_bonus_won)
                        null -> ""
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRewardedAdDialog = false
                        AdManager.showRewardedAd(
                            activity = activity,
                            onAdDismissed = { earned ->
                                if (earned) {
                                    when (rewardedAdAction) {
                                        RewardedAdAction.UNDO -> viewModel.undo()
                                        RewardedAdAction.ONLINE_GAME_BONUS -> { /* Handle online game bonus */ }
                                        null -> {}
                                    }
                                }
                            }
                        )
                    }
                ) {
                    Text(stringResource(R.string.watch_ad))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRewardedAdDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun LocalOpponentCard(
    opponentName: String,
    opponentElo: Int?
) {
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
            Column {
                Text(
                    text = stringResource(R.string.opponent),
                    style = MaterialTheme.typography.labelMedium
                )
                Text(
                    text = opponentName,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            opponentElo?.let { elo ->
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = stringResource(R.string.elo_format, elo),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun LocalGameInfoCard(
    aiDifficulty: AIDifficulty
) {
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
                text = stringResource(R.string.local_game_info),
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = stringResource(R.string.difficulty_format, aiDifficulty.name.lowercase().replaceFirstChar { it.uppercase() }),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun LocalTurnIndicator(
    currentPlayer: Stone,
    isAiTurn: Boolean,
    selectedColor: Stone?
) {
    val playerText = when {
        selectedColor == null -> stringResource(R.string.click_to_select_color)
        isAiTurn -> stringResource(R.string.ai_thinking)
        currentPlayer == selectedColor -> stringResource(R.string.your_turn_local)
        currentPlayer == Stone.BLACK -> stringResource(R.string.black_turn)
        currentPlayer == Stone.WHITE -> stringResource(R.string.white_turn)
        else -> stringResource(R.string.game_ended)
    }

    val playerColor = when (currentPlayer) {
        Stone.BLACK -> MaterialTheme.colorScheme.onSurface
        Stone.WHITE -> MaterialTheme.colorScheme.surface
        else -> MaterialTheme.colorScheme.onSurface
    }

    val backgroundColor = when (currentPlayer) {
        Stone.BLACK -> MaterialTheme.colorScheme.surfaceVariant
        Stone.WHITE -> MaterialTheme.colorScheme.surface
        else -> MaterialTheme.colorScheme.surfaceVariant
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = backgroundColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (currentPlayer != Stone.EMPTY && selectedColor != null) {
                val isWhite = currentPlayer == Stone.WHITE
                Canvas(modifier = Modifier.size(16.dp)) {
                    val radius = size.minDimension / 2 - 1f
                    if (isWhite) {
                        val borderColor = GoldColor
                        drawCircle(color = borderColor, radius = radius)
                        drawCircle(color = playerColor, radius = radius - 2f)
                    } else {
                        drawCircle(color = playerColor, radius = radius)
                    }
                }
            }
            Text(
                text = playerText,
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

@Composable
private fun LocalMoveCounter(moveCount: Int) {
    Text(
        text = stringResource(R.string.moves_count_format, moveCount),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

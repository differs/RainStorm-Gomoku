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
import com.gomoku.client.presentation.viewmodel.GameViewModel

enum class RewardedAdAction {
    UNDO,
    ONLINE_GAME_BONUS
}

@Composable
fun LocalGameScreen(
    viewModel: GameViewModel,
    onGameOver: () -> Unit,
    onBackToMenu: () -> Unit
) {
    val gameMode = viewModel.currentGameMode.collectAsState().value
    val localGameState = viewModel.localGameState.collectAsState().value
    val isAITurn = viewModel.isAITurn.collectAsState().value
    val aiDifficulty = viewModel.aiDifficulty.collectAsState().value
    android.util.Log.d("LocalGameScreen", "aiDifficulty=$aiDifficulty")
    val uiEvents = viewModel.uiEvents
    val currentTheme by viewModel.appTheme.collectAsState()
    val context = LocalContext.current
    val activity = context as Activity

    var showResignDialog by remember { mutableStateOf(false) }
    var showPauseDialog by remember { mutableStateOf(false) }
    var showColorSelectionDialog by remember { mutableStateOf(false) }
    var showRewardedAdDialog by remember { mutableStateOf(false) }
    var rewardedAdAction by remember { mutableStateOf<RewardedAdAction?>(null) }

    LaunchedEffect(localGameState.isGameOver) {
        if (localGameState.isGameOver) {
            android.util.Log.d("LocalGameScreen", "Game over! Waiting 3 seconds before showing result...")
            delay(3000)
            android.util.Log.d("LocalGameScreen", "3 seconds elapsed, triggering onGameOver()")
            onGameOver()
        }
    }

    LaunchedEffect(Unit) {
        uiEvents.collect { event ->
            when (event) {
                is GameViewModel.UiEvent.GameResigned -> { showResignDialog = false }
                else -> {}
            }
        }
    }

    val gameTitle = when (gameMode) {
        GameMode.LOCAL_PVP -> stringResource(R.string.local_mode_pvp)
        GameMode.LOCAL_AI -> stringResource(R.string.vs_ai_format, aiDifficulty.name.lowercase().replaceFirstChar { it.uppercase() })
        GameMode.ONLINE -> stringResource(R.string.online)
        GameMode.SPECTATOR -> stringResource(R.string.spectator_mode)
    }

    val opponentName = when (gameMode) {
        GameMode.LOCAL_PVP -> stringResource(R.string.player_2)
        GameMode.LOCAL_AI -> stringResource(R.string.ai)
        GameMode.ONLINE -> "..."
        GameMode.SPECTATOR -> ""
    }

    val opponentElo = when (gameMode) {
        GameMode.LOCAL_PVP -> null
        GameMode.LOCAL_AI -> when (aiDifficulty) {
            AIDifficulty.EASY -> 800
            AIDifficulty.MEDIUM -> 1200
            AIDifficulty.HARD -> 1800
        }
        GameMode.ONLINE -> null
        GameMode.SPECTATOR -> null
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
                    if (!localGameState.isGameOver) {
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

            LocalGameInfoCard(gameMode = gameMode, aiDifficulty = aiDifficulty)

            Spacer(modifier = Modifier.height(16.dp))

            LocalTurnIndicator(
                currentPlayer = localGameState.currentPlayer,
                isAITurn = isAITurn,
                gameMode = gameMode,
                selectedColor = localGameState.selectedColor
            )

            Spacer(modifier = Modifier.height(8.dp))

            Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f).padding(4.dp)) {
                GameBoard(
                    board = localGameState.board,
                    lastMoves = localGameState.lastMovesHistory.takeLast(2),
                    moveNumbers = localGameState.moveNumbers,
                    myColor = localGameState.selectedColor ?: Stone.BLACK,
                    isMyTurn = when (gameMode) {
                        GameMode.LOCAL_PVP -> true
                        GameMode.LOCAL_AI -> localGameState.selectedColor?.let {
                            localGameState.currentPlayer == it
                        } ?: false
                        else -> false
                    },
                    onCellClick = { point ->
                        viewModel.makeLocalMove(point)
                    },
                    requireConfirmation = true,
                    winningLine = localGameState.winningLine,
                    theme = currentTheme,
                    modifier = Modifier.fillMaxSize()
                )

                if (localGameState.selectedColor == null) {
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

            LocalMoveCounter(moveCount = localGameState.moveHistory.size)

            // Undo button for both LOCAL_PVP and LOCAL_AI (requires watching ad)
            if (gameMode == GameMode.LOCAL_PVP || gameMode == GameMode.LOCAL_AI) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Undo button (requires watching ad)
                    TextButton(
                        onClick = {
                            if (localGameState.moveHistory.isNotEmpty()) {
                                rewardedAdAction = RewardedAdAction.UNDO
                                showRewardedAdDialog = true
                            }
                        },
                        enabled = localGameState.moveHistory.isNotEmpty()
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

                    // Pass button (LOCAL_PVP only)
                    if (gameMode == GameMode.LOCAL_PVP) {
                        TextButton(onClick = { viewModel.passTurnLocal() }) {
                            Icon(
                                Icons.Default.SkipNext,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                stringResource(R.string.pass_turn),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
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
                Text(
                    when (gameMode) {
                        GameMode.LOCAL_PVP -> stringResource(R.string.end_game_confirm)
                        GameMode.LOCAL_AI -> stringResource(R.string.confirm_forfeit)
                        GameMode.ONLINE -> stringResource(R.string.confirm_resign)
                        GameMode.SPECTATOR -> "Exit spectator mode?"
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearLocalGame()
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
                        viewModel.clearLocalGame()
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
                            viewModel.selectLocalPlayerColor(Stone.BLACK)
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
                            viewModel.selectLocalPlayerColor(Stone.WHITE)
                            showColorSelectionDialog = false
                            if (gameMode == GameMode.LOCAL_AI) {
                                viewModel.setAIFirstMove()
                            }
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
                                        RewardedAdAction.UNDO -> viewModel.undoLocalMove()
                                        RewardedAdAction.ONLINE_GAME_BONUS -> viewModel.enableBonusMode()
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
    gameMode: GameMode,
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
            if (gameMode == GameMode.LOCAL_AI) {
                Text(
                    text = stringResource(R.string.difficulty_format, aiDifficulty.name.lowercase().replaceFirstChar { it.uppercase() }),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun LocalTurnIndicator(
    currentPlayer: Stone,
    isAITurn: Boolean,
    gameMode: GameMode,
    selectedColor: Stone?
) {
    val playerText = when {
        selectedColor == null -> stringResource(R.string.click_to_select_color)
        isAITurn && gameMode == GameMode.LOCAL_AI -> stringResource(R.string.ai_thinking)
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

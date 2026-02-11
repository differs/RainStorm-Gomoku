package com.gomoku.client.presentation.ui.screens.matchmaking

import android.util.Log
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.gomoku.client.R
import com.gomoku.client.ads.BannerAdView
import com.gomoku.client.data.dto.PendingGameInfo
import com.gomoku.client.domain.model.*
import com.gomoku.client.presentation.ui.components.StoneMarker
import com.gomoku.client.presentation.viewmodel.OnlineGameViewModel
import com.gomoku.client.presentation.viewmodel.SettingsViewModel
import com.gomoku.client.presentation.viewmodel.events.UiEvent
import com.gomoku.client.data.repository.GameStateRepository
import com.gomoku.client.util.CountryFlags
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import timber.log.Timber

private const val TAG = "MatchmakingScreen"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchmakingScreen(
    onlineGameViewModel: OnlineGameViewModel = hiltViewModel(),
    settingsViewModel: SettingsViewModel = hiltViewModel(),
    onGameStart: () -> Unit,
    onCancel: () -> Unit
) {
    val matchmakingState = onlineGameViewModel.matchmakingState.collectAsState().value
    val connectionState by onlineGameViewModel.connectionState.collectAsState()
    val connectionStatus = connectionState.status
    val player by onlineGameViewModel.player.collectAsState()
    val gameStatus by onlineGameViewModel.gameStatus.collectAsState()
    val currentGame by onlineGameViewModel.currentGame.collectAsState()

    // Access stateRepository through onlineGameViewModel
    val stateRepository = onlineGameViewModel.stateRepository

    var selectedVariant by remember { mutableStateOf(GameVariant.FREESTYLE) }
    var showPendingGamesDialog by remember { mutableStateOf(false) }
    var pendingGamesList by remember { mutableStateOf<List<PendingGameInfo>>(emptyList()) }
    var showRestoreGameDialog by remember { mutableStateOf(false) }
    var pendingReconnectGameId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        onlineGameViewModel.ensureConnected()
    }

    LaunchedEffect(Unit) {
        onlineGameViewModel.refreshPlayerStats()
    }

    // Check for restore state on startup
    LaunchedEffect(Unit) {
        delay(500) // Small delay to ensure connection is established
        if (stateRepository.hasRestoreState()) {
            Timber.tag(TAG).d("🎮 Restore state detected on startup, showing dialog")
            showRestoreGameDialog = true
        }
    }

    LaunchedEffect(Unit) {
        onlineGameViewModel.uiEvents.collect { event ->
            when (event) {
                is UiEvent.ShowPendingGames -> {
                    Log.d(TAG, "ShowPendingGames event received: ${event.games.size} games")
                    pendingGamesList = event.games
                    showPendingGamesDialog = true
                }
                else -> {}
            }
        }
    }

    LaunchedEffect(currentGame, matchmakingState.status, gameStatus, pendingReconnectGameId) {
        Timber.tag(TAG).d("🔄 LaunchedEffect triggered: currentGame=${currentGame?.id}, gameStatus=$gameStatus, pendingReconnectGameId=$pendingReconnectGameId")

        // 恢复游戏或匹配成功，导航到游戏页面
        if (currentGame == null) {
            Timber.tag(TAG).d("🔄 currentGame is null, skipping navigation")
            return@LaunchedEffect
        }

        // 添加小延迟确保状态已完全更新
        delay(100)

        when {
            // 重新连接恢复的游戏
            gameStatus == GameStatus.IN_PROGRESS && pendingReconnectGameId != null -> {
                Timber.tag(TAG). d("🎮 Game restored (reconnect), navigating to game screen...")
                pendingReconnectGameId = null
                onGameStart()
            }
            // 启动时恢复游戏
            gameStatus == GameStatus.IN_PROGRESS && currentGame?.outcome == null -> {
                Timber.tag(TAG).d("🎮 Game in progress (startup), navigating to game screen...")
                onGameStart()
            }
            // 新匹配成功
            matchmakingState.status == MatchmakingStatus.FOUND -> {
                Timber.tag(TAG).d("🎮 Match found! Navigating to game screen...")
                onGameStart()
            }
            else -> {
                Timber.tag(TAG).d("🔄 Navigation skipped: gameStatus=$gameStatus, pendingReconnectGameId=$pendingReconnectGameId, matchmakingStatus=${matchmakingState.status}")
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.find_match)) },
                navigationIcon = {
                    IconButton(onClick = {
                        if (matchmakingState.status == MatchmakingStatus.SEARCHING) {
                            onlineGameViewModel.cancelMatch()
                        }
                        onCancel()
                    }) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.cancel))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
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
        when (matchmakingState.status) {
            MatchmakingStatus.IDLE,
            MatchmakingStatus.CANCELLED -> {
                MatchmakingIdleContent(
                    selectedVariant = selectedVariant,
                    onVariantSelected = { selectedVariant = it },
                    connectionState = connectionState,
                    player = player,
                    onFindOpponent = {
                        Log.d(TAG, "onFindOpponent clicked! connectionStatus=$connectionStatus")
                        onlineGameViewModel.quickMatch(selectedVariant)
                    },
                    onRefreshStats = { onlineGameViewModel.refreshPlayerStats() },
                    onListPendingGames = {
                        Timber.tag(TAG).d("🔘 onListPendingGames clicked!")
                        onlineGameViewModel.listPendingGames()
                    },
                    modifier = Modifier.padding(paddingValues)
                )
            }

            MatchmakingStatus.SEARCHING -> {
                MatchmakingSearchingContent(
                    selectedVariant = selectedVariant,
                    waitTimeSeconds = matchmakingState.waitTimeSeconds,
                    estimatedWait = matchmakingState.estimatedWait,
                    onCancel = {
                        onlineGameViewModel.cancelMatch()
                        onCancel()
                    },
                    modifier = Modifier.padding(paddingValues)
                )
            }

            MatchmakingStatus.FOUND -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        }
    }

    if (showPendingGamesDialog) {
        PendingGamesDialog(
            games = pendingGamesList,
            onDismiss = { showPendingGamesDialog = false },
            onResumeGame = { gameId ->
                showPendingGamesDialog = false
                pendingReconnectGameId = gameId
                Timber.tag(TAG).d("🎮 Starting reconnect for game: $gameId")
                onlineGameViewModel.reconnect(gameId)
            },
            onStartNewGame = {
                showPendingGamesDialog = false
                onlineGameViewModel.quickMatch(selectedVariant)
            }
        )
    }

    // Restore game confirmation dialog (shown on startup)
    if (showRestoreGameDialog) {
        AlertDialog(
            onDismissRequest = {
                showRestoreGameDialog = false
                stateRepository.clearRestoreState()
            },
            title = { Text(stringResource(R.string.restore_game)) },
            text = { Text(stringResource(R.string.restore_game_confirm)) },
            confirmButton = {
                Button(
                    onClick = {
                        showRestoreGameDialog = false
                        stateRepository.getRestoreRoomId()?.let { gameId ->
                            Timber.tag(TAG).d("🎮 User confirmed restore, reconnecting to game: $gameId")
                            pendingReconnectGameId = gameId
                            onlineGameViewModel.reconnect(gameId)
                        }
                    }
                ) {
                    Text(stringResource(R.string.restore))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showRestoreGameDialog = false
                        stateRepository.clearRestoreState()
                        Timber.tag(TAG).d("🎮 User declined restore, clearing state")
                    }
                ) {
                    Text(stringResource(R.string.skip))
                }
            }
        )
    }
}

@Composable
private fun MatchmakingIdleContent(
    selectedVariant: GameVariant,
    onVariantSelected: (GameVariant) -> Unit,
    connectionState: ConnectionState,
    player: Player?,
    onFindOpponent: () -> Unit,
    onRefreshStats: () -> Unit,
    onListPendingGames: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(16.dp)
    ) {
        item {
            ConnectionStatusCard(connectionState = connectionState)
        }

        if (player != null) {
            item {
                PlayerInfoCard(
                    playerId = player.id.take(16) + "...",
                    elo = player.elo,
                    wins = player.wins,
                    losses = player.losses,
                    draws = player.draws,
                    streak = player.streak,
                    maxStreak = player.maxStreak,
                    rankName = player.rankName,
                    country = player.country,
                    onRefresh = onRefreshStats
                )
            }
        }

        item {
            VariantSelector(
                selectedVariant = selectedVariant,
                onVariantSelected = onVariantSelected
            )
        }

        item {
            Card(
                onClick = onListPendingGames,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.SportsEsports,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.unfinished_games))
                }
            }
        }

        item {
            Button(
                onClick = onFindOpponent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                enabled = connectionState.status == ConnectionStatus.READY
            ) {
                if (connectionState.status != ConnectionStatus.READY) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(stringResource(R.string.connecting_server))
                } else {
                    Icon(Icons.Default.Search, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.find_opponent))
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun MatchmakingSearchingContent(
    selectedVariant: GameVariant,
    waitTimeSeconds: Int?,
    estimatedWait: Int,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "searching")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            modifier = Modifier
                .size(80.dp)
                .rotate(rotation),
            tint = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = stringResource(R.string.searching_opponent),
            style = MaterialTheme.typography.headlineSmall
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "${stringResource(R.string.variant)}: ${selectedVariant.name}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(24.dp))

        waitTimeSeconds?.let { seconds ->
            if (seconds > 0) {
                Text(
                    text = stringResource(R.string.estimated_wait, seconds),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            } else if (estimatedWait > 0) {
                Text(
                    text = stringResource(R.string.estimated_wait, estimatedWait),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        OutlinedButton(
            onClick = onCancel
        ) {
            Text(stringResource(R.string.cancel))
        }
    }
}

@Composable
private fun ConnectionStatusCard(
    connectionState: ConnectionState
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = when (connectionState.status) {
                ConnectionStatus.READY -> MaterialTheme.colorScheme.primaryContainer
                ConnectionStatus.CONNECTING -> MaterialTheme.colorScheme.tertiaryContainer
                ConnectionStatus.DISCONNECTED -> MaterialTheme.colorScheme.errorContainer
                ConnectionStatus.ERROR -> MaterialTheme.colorScheme.errorContainer
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = when (connectionState.status) {
                    ConnectionStatus.READY -> Icons.Default.CloudDone
                    ConnectionStatus.CONNECTING -> Icons.Default.Cloud
                    ConnectionStatus.DISCONNECTED -> Icons.Default.CloudOff
                    ConnectionStatus.ERROR -> Icons.Default.CloudOff
                },
                contentDescription = null,
                tint = when (connectionState.status) {
                    ConnectionStatus.READY -> MaterialTheme.colorScheme.primary
                    ConnectionStatus.CONNECTING -> MaterialTheme.colorScheme.tertiary
                    ConnectionStatus.DISCONNECTED, ConnectionStatus.ERROR -> MaterialTheme.colorScheme.error
                }
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column {
                Text(
                    text = when (connectionState.status) {
                        ConnectionStatus.READY -> stringResource(R.string.connected_server)
                        ConnectionStatus.CONNECTING -> stringResource(R.string.connecting)
                        ConnectionStatus.DISCONNECTED -> stringResource(R.string.disconnected)
                        ConnectionStatus.ERROR -> stringResource(R.string.error_connection)
                    },
                    style = MaterialTheme.typography.titleMedium
                )

                connectionState.lastError?.let { error ->
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerInfoCard(
    playerId: String,
    elo: Int,
    wins: Int,
    losses: Int,
    draws: Int,
    streak: Int,
    maxStreak: Int,
    rankName: String,
    country: String?,
    onRefresh: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = CountryFlags.getFlag(country),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = stringResource(R.string.player_stats),
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                IconButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = stringResource(R.string.refresh)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$elo",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = rankName,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$wins - $losses - $draws",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "W: $wins L: $losses D: $draws",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$streak",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${stringResource(R.string.max_win_streak)}: $maxStreak",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
private fun VariantSelector(
    selectedVariant: GameVariant,
    onVariantSelected: (GameVariant) -> Unit
) {
    Column {
        Text(
            text = stringResource(R.string.variant),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GameVariant.entries.forEach { variant ->
                FilterChip(
                    selected = selectedVariant == variant,
                    onClick = { onVariantSelected(variant) },
                    label = { Text(variant.name) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PendingGamesDialog(
    games: List<PendingGameInfo>,
    onDismiss: () -> Unit,
    onResumeGame: (String) -> Unit,
    onStartNewGame: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.unfinished_games)) },
        text = {
            if (games.isEmpty()) {
                Text(stringResource(R.string.no_unfinished_games))
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(games) { game ->
                        Card(
                            onClick = { onResumeGame(game.gameId) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StoneMarker(
                                    color = if (game.yourColor == "black") Stone.BLACK else Stone.WHITE
                                )

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = game.opponentRankName.ifEmpty { game.opponentId },
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = "${stringResource(R.string.move_format)} ${game.moveNumber}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onStartNewGame) {
                Text(stringResource(R.string.new_game))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.close))
            }
        }
    )
}

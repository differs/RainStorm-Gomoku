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
import com.gomoku.client.domain.model.Stone
import com.gomoku.client.domain.model.ConnectionStatus
import com.gomoku.client.domain.model.GameVariant
import com.gomoku.client.presentation.ui.components.StoneMarker
import com.gomoku.client.presentation.viewmodel.GameViewModel
import kotlinx.coroutines.launch

private const val TAG = "MatchmakingScreen"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchmakingScreen(
    viewModel: GameViewModel,
    onGameStart: () -> Unit,
    onCancel: () -> Unit
) {
    val matchmakingState = viewModel.matchmakingState.collectAsState().value
    val connectionStatus by viewModel.connectionStatus.collectAsState()
    val player by viewModel.player.collectAsState()
    val gameStatus by viewModel.gameStatus.collectAsState()
    val currentGame by viewModel.currentGame.collectAsState()
    var selectedVariant by remember { mutableStateOf(GameVariant.FREESTYLE) }
    var showPendingGamesDialog by remember { mutableStateOf(false) }
    var pendingGamesList by remember { mutableStateOf<List<PendingGameInfo>>(emptyList()) }

    LaunchedEffect(Unit) {
        viewModel.refreshPlayerStats()
    }

    LaunchedEffect(Unit) {
        viewModel.uiEvents.collect { event ->
            when (event) {
                is GameViewModel.UiEvent.ShowPendingGames -> {
                    Log.d(TAG, "ShowPendingGames event received: ${event.games.size} games")
                    pendingGamesList = event.games
                    showPendingGamesDialog = true
                }
                else -> {}
            }
        }
    }

    LaunchedEffect(matchmakingState.status, gameStatus, currentGame) {
        Log.d(TAG, "Status check: matchmakingState.status=${matchmakingState.status}, gameStatus=$gameStatus, gameNull=${currentGame == null}")
        if (matchmakingState.status == com.gomoku.client.domain.model.MatchmakingStatus.FOUND &&
            gameStatus == com.gomoku.client.domain.model.GameStatus.IN_PROGRESS &&
            currentGame != null) {
            Log.d(TAG, "Match found! Navigating to game screen...")
            onGameStart()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.find_match)) },
                navigationIcon = {
                    IconButton(onClick = {
                        if (matchmakingState.status == com.gomoku.client.domain.model.MatchmakingStatus.SEARCHING) {
                            viewModel.cancelMatch()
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
            com.gomoku.client.domain.model.MatchmakingStatus.IDLE,
            com.gomoku.client.domain.model.MatchmakingStatus.CANCELLED -> {
                MatchmakingIdleContent(
                    selectedVariant = selectedVariant,
                    onVariantSelected = { selectedVariant = it },
                    connectionStatus = connectionStatus,
                    player = player,
                    onFindOpponent = { viewModel.requestMatch(selectedVariant) },
                    onRefreshStats = { viewModel.refreshPlayerStats() },
                    onListPendingGames = { viewModel.listPendingGames() },
                    modifier = Modifier.padding(paddingValues)
                )
            }

            com.gomoku.client.domain.model.MatchmakingStatus.SEARCHING -> {
                MatchmakingSearchingContent(
                    selectedVariant = selectedVariant,
                    connectionStatus = connectionStatus,
                    onCancel = {
                        viewModel.cancelMatch()
                        onCancel()
                    },
                    modifier = Modifier.padding(paddingValues)
                )
            }

            com.gomoku.client.domain.model.MatchmakingStatus.FOUND -> {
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
                viewModel.reconnectToGame(gameId)
            },
            onStartNewGame = {
                showPendingGamesDialog = false
                viewModel.requestMatch(selectedVariant)
            }
        )
    }
}

@Composable
private fun MatchmakingIdleContent(
    selectedVariant: GameVariant,
    onVariantSelected: (GameVariant) -> Unit,
    connectionStatus: ConnectionStatus,
    player: com.gomoku.client.domain.model.Player?,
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
            ConnectionStatusCard(connectionStatus = connectionStatus)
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
                enabled = connectionStatus != ConnectionStatus.CONNECTING
            ) {
                if (connectionStatus == ConnectionStatus.CONNECTING) {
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
    connectionStatus: ConnectionStatus,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Spacer(modifier = Modifier.height(32.dp))
        }

        item {
            SearchingAnimation()
        }

        item {
            Text(
                text = stringResource(R.string.searching_opponent),
                style = MaterialTheme.typography.titleLarge
            )
        }

        item {
            Text(
                text = stringResource(R.string.game_mode_format, selectedVariant.name),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            ConnectionStatusCard(connectionStatus = connectionStatus)
        }

        item {
            Button(
                onClick = onCancel,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                )
            ) {
                Icon(Icons.Default.Close, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.cancel_search))
            }
        }
    }
}

@Composable
private fun ConnectionStatusCard(
    connectionStatus: ConnectionStatus
) {
    val isConnected = connectionStatus == ConnectionStatus.CONNECTED
    val isConnecting = connectionStatus == ConnectionStatus.CONNECTING ||
            connectionStatus == ConnectionStatus.RECONNECTING

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = when {
                isConnected -> MaterialTheme.colorScheme.primaryContainer
                isConnecting -> MaterialTheme.colorScheme.secondaryContainer
                connectionStatus == ConnectionStatus.ERROR -> MaterialTheme.colorScheme.errorContainer
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = when {
                    isConnected -> Icons.Default.CloudDone
                    isConnecting -> Icons.Default.CloudSync
                    connectionStatus == ConnectionStatus.ERROR -> Icons.Default.CloudOff
                    else -> Icons.Default.Cloud
                },
                contentDescription = null,
                tint = when {
                    isConnected -> MaterialTheme.colorScheme.primary
                    isConnecting -> MaterialTheme.colorScheme.secondary
                    connectionStatus == ConnectionStatus.ERROR -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.connection_status),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = when {
                        connectionStatus == ConnectionStatus.CONNECTED -> stringResource(R.string.connected_server)
                        connectionStatus == ConnectionStatus.CONNECTING -> stringResource(R.string.connecting_server)
                        connectionStatus == ConnectionStatus.RECONNECTING -> stringResource(R.string.reconnecting)
                        connectionStatus == ConnectionStatus.ERROR -> stringResource(R.string.connection_failed)
                        connectionStatus == ConnectionStatus.DISCONNECTED -> stringResource(R.string.disconnected)
                        else -> "Unknown"
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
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
    streak: Int = 0,
    maxStreak: Int = 0,
    rankName: String = "Beginner",
    country: String? = null,
    onRefresh: () -> Unit = {}
) {
    val countryFlag = com.gomoku.client.util.CountryFlags.getFlag(country)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StoneMarker(color = com.gomoku.client.domain.model.Stone.BLACK)
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.your_profile),
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (countryFlag.isNotEmpty()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = countryFlag,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.opponent_id, playerId),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    AssistChip(
                        onClick = { },
                        label = { Text(rankName) },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.refresh),
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatItem(label = stringResource(R.string.elo_rating), value = elo.toString())
                StatItem(label = stringResource(R.string.wins), value = wins.toString())
                StatItem(label = stringResource(R.string.losses), value = losses.toString())
                StatItem(label = stringResource(R.string.draws), value = draws.toString())
            }

            if (streak > 0 || maxStreak > 0) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (streak > 0) "+$streak" else "0",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.win_streak),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = maxStreak.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.max_win_streak),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun VariantSelector(
    selectedVariant: GameVariant,
    onVariantSelected: (GameVariant) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.variant_select),
                style = MaterialTheme.typography.titleMedium
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GameVariant.entries.forEach { variant ->
                    FilterChip(
                        selected = selectedVariant == variant,
                        onClick = { onVariantSelected(variant) },
                        label = {
                            Text(
                                when (variant) {
                                    GameVariant.FREESTYLE -> stringResource(R.string.freestyle_mode)
                                    GameVariant.RENJU -> stringResource(R.string.renju_mode)
                                }
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val description = when (selectedVariant) {
                GameVariant.FREESTYLE -> stringResource(R.string.freestyle_desc)
                GameVariant.RENJU -> stringResource(R.string.renju_desc)
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun PendingGamesDialog(
    games: List<PendingGameInfo>,
    onDismiss: () -> Unit,
    onResumeGame: (String) -> Unit,
    onStartNewGame: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.SportsEsports,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(stringResource(R.string.unfinished_games))
            }
        },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.unfinished_games_message, games.size),
                    style = MaterialTheme.typography.bodyMedium
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (games.isEmpty()) {
                    Text(
                        text = stringResource(R.string.no_unfinished_games),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    games.forEachIndexed { index, game ->
                        if (index > 0) {
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        PendingGameItem(
                            game = game,
                            onResume = { onResumeGame(game.gameId) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (games.isNotEmpty()) {
                TextButton(onClick = { onResumeGame(games.first().gameId) }) {
                    Text(stringResource(R.string.resume_this_game))
                }
            }
            TextButton(onClick = onStartNewGame) {
                Text(stringResource(R.string.new_game))
            }
        },
        dismissButton = {
            if (games.isNotEmpty()) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    )
}

@Composable
private fun PendingGameItem(
    game: PendingGameInfo,
    onResume: () -> Unit
) {
    Card(
        onClick = onResume,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.game_hash_format, game.gameId.take(8)),
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = stringResource(R.string.move_format, game.moveNumber),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.opponent_ellipsis, game.opponentId.take(16)),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = stringResource(R.string.elo_format_label, game.opponentElo),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = stringResource(R.string.you_are_color, if (game.yourColor.lowercase() == "black") stringResource(R.string.black) else stringResource(R.string.white)),
                        style = MaterialTheme.typography.bodySmall
                    )
                    game.remainingSeconds?.let { seconds ->
                        Text(
                            text = stringResource(R.string.time_seconds, seconds),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (seconds < 60) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (game.opponentDisconnected) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.opponent_disconnected),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun SearchingAnimation() {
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

    Box(
        modifier = Modifier.size(100.dp),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(
            modifier = Modifier
                .size(100.dp)
                .rotate(rotation),
            strokeWidth = 6.dp,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            modifier = Modifier.size(40.dp),
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

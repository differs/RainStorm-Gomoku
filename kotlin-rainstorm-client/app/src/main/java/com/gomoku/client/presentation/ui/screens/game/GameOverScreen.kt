package com.gomoku.client.presentation.ui.screens.game

import android.app.Activity
import android.util.Log
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.gomoku.client.ads.AdManager
import com.gomoku.client.ads.BannerAdView
import com.gomoku.client.domain.model.AIDifficulty
import com.gomoku.client.domain.model.GameMode
import com.gomoku.client.domain.model.GameOutcome
import com.gomoku.client.domain.model.GameRoom
import com.gomoku.client.domain.model.GameRules
import com.gomoku.client.domain.model.GameVariant
import com.gomoku.client.domain.model.LocalGameResult
import com.gomoku.client.domain.model.Stone
import com.gomoku.client.presentation.ui.theme.Error
import com.gomoku.client.presentation.ui.theme.Success
import com.gomoku.client.presentation.ui.theme.Warning
import com.gomoku.client.presentation.viewmodel.GameViewModel
import com.gomoku.client.presentation.ui.components.GameBoard

private const val TAG = "GameOverScreen"

@Composable
fun GameOverScreen(
    viewModel: GameViewModel,
    onPlayAgain: () -> Unit,
    onBackToMenu: () -> Unit
) {
    val game = viewModel.currentGame.collectAsState().value
    val localGameState = viewModel.localGameState.collectAsState().value
    val gameMode = viewModel.currentGameMode.collectAsState().value
    val player = viewModel.player.collectAsState().value
    val context = LocalContext.current
    val activity = context as Activity
    val aiDifficulty = viewModel.aiDifficulty.collectAsState().value

    var showAdDialog by remember { mutableStateOf(false) }
    var adAction by remember { mutableStateOf(AdAction.NONE) }
    var hasSavedHistory by remember { mutableStateOf(false) }

    Log.d(TAG, "GameOverScreen: gameMode=$gameMode, localGameState.isGameOver=${localGameState.isGameOver}, hasSavedHistory=$hasSavedHistory")

    if (localGameState.isGameOver && !hasSavedHistory && (gameMode == GameMode.LOCAL_PVP || gameMode == GameMode.LOCAL_AI)) {
        Log.d(TAG, "Saving local game history: mode=$gameMode, result=${localGameState.gameResult}, moves=${localGameState.moveHistory.size}")
        hasSavedHistory = true

        val outcome = when (localGameState.gameResult) {
            LocalGameResult.BLACK_WIN -> {
                if (localGameState.selectedColor == Stone.BLACK) GameOutcome.WIN else GameOutcome.LOSE
            }
            LocalGameResult.WHITE_WIN -> {
                if (localGameState.selectedColor == Stone.WHITE) GameOutcome.WIN else GameOutcome.LOSE
            }
            LocalGameResult.DRAW -> GameOutcome.DRAW
            null -> GameOutcome.LOSE
        }
        val myColor = localGameState.selectedColor ?: Stone.BLACK

        val historyGameRoom = GameRoom(
            id = "local_${System.currentTimeMillis()}",
            playerBlack = if (myColor == Stone.BLACK) "me" else "opponent",
            playerWhite = if (myColor == Stone.WHITE) "me" else "opponent",
            board = localGameState.board,
            nextPlayer = Stone.EMPTY,
            moveNumber = localGameState.moveHistory.size,
            lastMove = localGameState.moveHistory.lastOrNull()?.point,
            rules = GameRules(boardSize = 15, variant = GameVariant.FREESTYLE),
            myColor = myColor,
            opponentId = if (gameMode == GameMode.LOCAL_AI) "AI" else "player2",
            opponentElo = when (aiDifficulty) {
                AIDifficulty.EASY -> 800
                AIDifficulty.MEDIUM -> 1200
                AIDifficulty.HARD -> 1800
                null -> 1000
            },
            opponentRankName = if (gameMode == GameMode.LOCAL_AI) "AI (${aiDifficulty?.name ?: "MEDIUM"})" else "Player 2",
            opponentCountry = null,
            moveNumbers = localGameState.moveNumbers,
            lastMovesHistory = localGameState.lastMovesHistory
        )
        viewModel.saveGameToHistory(historyGameRoom, outcome, null)
        Log.d(TAG, "Local game history saved")
    }

    val gameResult = when (gameMode) {
        GameMode.ONLINE -> {
            val outcome = game?.outcome
            val title = when (outcome) {
                GameOutcome.WIN -> "You Win!" to Success
                GameOutcome.LOSE -> "You Lose" to Error
                GameOutcome.DRAW -> "Draw" to Warning
                GameOutcome.RESIGN -> "You Resigned" to Error
                GameOutcome.TIMEOUT -> "Time's Up!" to Error
                GameOutcome.FORFEIT -> "Game Forfeited" to Warning
                null -> "Game Over" to MaterialTheme.colorScheme.onSurface
            }

            val infoMap = game?.let { g ->
                val rows = mutableListOf(
                    "Moves" to g.moveNumber.toString(),
                    "Variant" to g.rules.variant.name,
                    "Your Color" to g.myColor.name
                )
                // Display ELO change info
                val (oldElo, newElo) = g.finalEloChanges ?: (0 to 0)
                val totalChange = newElo - oldElo
                val totalSign = if (totalChange >= 0) "+" else ""
                rows.add("Total" to "$totalSign$totalChange")

                // Display base change and bonus
                g.adBonus?.let { bonus ->
                    val baseSign = if (g.eloChange!! - bonus >= 0) "+" else ""
                    rows.add("Base" to "$baseSign${g.eloChange!! - bonus}")
                    rows.add("Bonus" to "+$bonus")
                }
                // Display ELO change: original → final
                rows.add("ELO" to "$oldElo → $newElo")
                rows
            } ?: emptyList()

            // Calculate whether to show ad button
            val canShowAd = game?.let { g ->
                val (oldElo, newElo) = g.finalEloChanges ?: (0 to 0)
                val totalChange = newElo - oldElo
                totalChange != 0 && g.outcome != GameOutcome.DRAW && !g.adBonusUsed
            } ?: false

            OnlineGameResult(title.first, title.second, infoMap, canShowAd, game?.adBonusMultiplier ?: 1.0)
        }
        GameMode.LOCAL_PVP, GameMode.LOCAL_AI -> {
            val localResult = localGameState.gameResult
            val title = when (localResult) {
                LocalGameResult.BLACK_WIN -> "Black Wins!" to Success
                LocalGameResult.WHITE_WIN -> "White Wins!" to Success
                LocalGameResult.DRAW -> "Draw!" to Warning
                null -> "Game Over" to MaterialTheme.colorScheme.onSurface
            }
            val infoMap = listOf(
                "Moves" to localGameState.moveHistory.size.toString(),
                "Variant" to "Freestyle",
                "Board Size" to "15x15"
            )
            LocalGameResult(title.first, title.second, infoMap)
        }
        GameMode.SPECTATOR -> {
            val infoMap = listOf(
                "Moves" to (game?.moveNumber ?: 0).toString(),
                "Variant" to (game?.rules?.variant?.name ?: "Freestyle"),
                "Board Size" to "15x15"
            )
            LocalGameResult("Game Over", MaterialTheme.colorScheme.onSurface, infoMap)
        }
    }

    if (showAdDialog) {
        AlertDialog(
            onDismissRequest = { showAdDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Watch Ad") },
            text = {
                Text(
                    when (adAction) {
                        AdAction.DOUBLE_POINTS -> "Watch an ad to double your ELO points for this game!"
                        AdAction.HALF_PENALTY -> "Watch an ad to reduce your ELO penalty by half!"
                        else -> "Watch an ad for bonus!"
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAdDialog = false
                        Log.d(TAG, "User clicked Watch Ad, action=$adAction")
                        AdManager.showRewardedAd(
                            activity = activity,
                            onAdDismissed = { earned ->
                                Log.d(TAG, "Ad dismissed, earned=$earned")
                                if (earned) {
                                    Log.d(TAG, "Calling applyAdBonus()")
                                    viewModel.applyAdBonus()
                                } else {
                                    Log.w(TAG, "Ad not earned or dismissed early")
                                }
                            },
                            onAdFailed = {
                                Log.e(TAG, "Ad failed to show")
                            }
                        )
                    }
                ) {
                    Text("Watch")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAdDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Game Over") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = gameResult.title,
                style = MaterialTheme.typography.displaySmall,
                color = gameResult.color,
                textAlign = TextAlign.Center
            )

            if (gameResult is OnlineGameResult && gameResult.canShowAd) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        val gameData = game
                        if (gameData?.outcome == GameOutcome.WIN) {
                            adAction = AdAction.DOUBLE_POINTS
                        } else if (gameData?.outcome == GameOutcome.LOSE) {
                            adAction = AdAction.HALF_PENALTY
                        }
                        showAdDialog = true
                    }
                ) {
                    Icon(
                        Icons.Default.VideoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val multiplierText = when {
                        gameResult.currentMultiplier > 1.0 -> " (${gameResult.currentMultiplier.toInt()}x)"
                        else -> ""
                    }
                    Text("🎬 Watch Ad$multiplierText")
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 显示最终棋盘和胜利连线
            when (gameMode) {
                GameMode.ONLINE -> {
                    game?.let { gameData ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            GameBoard(
                                board = gameData.board,
                                lastMoves = gameData.lastMovesHistory,
                                moveNumbers = gameData.moveNumbers,
                                myColor = gameData.myColor,
                                isMyTurn = false,
                                onCellClick = {},
                                winningLine = gameData.winningLine,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
                GameMode.LOCAL_PVP, GameMode.LOCAL_AI -> {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        GameBoard(
                            board = localGameState.board,
                            lastMoves = localGameState.lastMovesHistory,
                            moveNumbers = localGameState.moveNumbers,
                            myColor = localGameState.selectedColor ?: Stone.BLACK,
                            isMyTurn = false,
                            onCellClick = {},
                            winningLine = localGameState.winningLine,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                GameMode.SPECTATOR -> {
                    game?.let { gameData ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            GameBoard(
                                board = gameData.board,
                                lastMoves = gameData.lastMovesHistory,
                                moveNumbers = gameData.moveNumbers,
                                myColor = gameData.myColor,
                                isMyTurn = false,
                                onCellClick = {},
                                winningLine = gameData.winningLine,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Game Statistics",
                        style = MaterialTheme.typography.titleMedium
                    )

                    Divider()

                    gameResult.info.forEach { (label, value) ->
                        StatRow(label, value)
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                IconButton(
                    onClick = {
                        Log.d(TAG, "onBackToMenu clicked!")
                        onBackToMenu()
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        modifier = Modifier.size(24.dp)
                    )
                }

                Button(
                    onClick = {
                        Log.d(TAG, "onPlayAgain clicked!")
                        onPlayAgain()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Play Again")
                }
            }
        }
    }
}

private enum class AdAction {
    NONE, DOUBLE_POINTS, HALF_PENALTY
}

private sealed class GameResult(
    val title: String,
    val color: androidx.compose.ui.graphics.Color,
    val info: List<Pair<String, String>>
)

private class OnlineGameResult(
    title: String,
    color: androidx.compose.ui.graphics.Color,
    info: List<Pair<String, String>>,
    val canShowAd: Boolean,
    val currentMultiplier: Double
) : GameResult(title, color, info)

private class LocalGameResult(
    title: String,
    color: androidx.compose.ui.graphics.Color,
    info: List<Pair<String, String>>
) : GameResult(title, color, info)

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

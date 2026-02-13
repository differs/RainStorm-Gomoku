package com.gomoku.client.presentation.ui.screens.game

import android.app.Activity
import timber.log.Timber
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.gomoku.client.R
import com.gomoku.client.ads.AdManager
import com.gomoku.client.ads.BannerAdView
import com.gomoku.client.domain.model.GameOutcome
import com.gomoku.client.presentation.ui.components.GameBoard
import com.gomoku.client.presentation.ui.theme.Error
import com.gomoku.client.presentation.ui.theme.Success
import com.gomoku.client.presentation.ui.theme.Warning
import com.gomoku.client.presentation.viewmodel.OnlineGameViewModel

private const val TAG = "OnlineGameOverScreen"

internal enum class AdAction {
    NONE, DOUBLE_POINTS, HALF_PENALTY
}

@Composable
fun OnlineGameOverScreen(
    onPlayAgain: () -> Unit,
    onBackToMenu: () -> Unit
) {
    val onlineGameViewModel: OnlineGameViewModel = hiltViewModel()
    val game by onlineGameViewModel.currentGame.collectAsState()
    val context = LocalContext.current
    val activity = context as Activity

    var showAdDialog by remember { mutableStateOf(false) }
    var adAction by remember { mutableStateOf(AdAction.NONE) }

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

    if (showAdDialog) {
        AlertDialog(
            onDismissRequest = { showAdDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.game_watch_ad_title)) },
            text = {
                Text(
                    when (adAction) {
                        AdAction.DOUBLE_POINTS -> stringResource(R.string.game_ad_double_points)
                        AdAction.HALF_PENALTY -> stringResource(R.string.game_ad_half_penalty)
                        else -> stringResource(R.string.game_ad_bonus)
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAdDialog = false
                        Timber.tag(TAG).d("User clicked Watch Ad, action=$adAction")
                        AdManager.showRewardedAd(
                            activity = activity,
                            onAdDismissed = { earned ->
                                Timber.tag(TAG).d("Ad dismissed, earned=$earned")
                                if (earned) {
                                    Timber.tag(TAG).d("Applying ad bonus via network request")
                                    onlineGameViewModel.requestAdBonus()
                                } else {
                                    Timber.tag(TAG).w("Ad not earned or dismissed early")
                                }
                            },
                            onAdFailed = {
                                Timber.tag(TAG).e("Ad failed to show")
                            }
                        )
                    }
                ) {
                    Text(stringResource(R.string.game_watch_btn))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAdDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.game_over_title)) },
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
                text = title.first,
                style = MaterialTheme.typography.displaySmall,
                color = title.second,
                textAlign = TextAlign.Center
            )

            if (canShowAd) {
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
                        (game?.adBonusMultiplier ?: 1.0) > 1.0 -> " (${game?.adBonusMultiplier?.toInt()}x)"
                        else -> ""
                    }
                    Text("🎬 Watch Ad$multiplierText")
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 显示最终棋盘和胜利连线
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

                    HorizontalDivider()

                    infoMap.forEach { (label, value) ->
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
                        Timber.tag(TAG).d("onBackToMenu clicked!")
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
                        Timber.tag(TAG).d("onPlayAgain clicked!")
                        onPlayAgain()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.play_again))
                }
            }
        }
    }
}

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

package com.gomoku.client.presentation.ui.screens.game

import android.util.Log
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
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
import com.gomoku.client.domain.model.AIDifficulty
import com.gomoku.client.domain.model.LocalGameResult
import com.gomoku.client.domain.model.Stone
import com.gomoku.client.presentation.ui.components.GameBoard
import com.gomoku.client.presentation.ui.theme.Success
import com.gomoku.client.presentation.ui.theme.Warning
import com.gomoku.client.presentation.viewmodel.LocalGameViewModel

private const val TAG = "LocalGameOverScreen"

@Composable
fun LocalGameOverScreen(
    viewModel: LocalGameViewModel,
    gameMode: com.gomoku.client.domain.model.GameMode,
    aiDifficulty: AIDifficulty?,
    onPlayAgain: () -> Unit,
    onBackToMenu: () -> Unit
) {
    val gameState by viewModel.gameState.collectAsState()
    val uiState by viewModel.uiState.collectAsState()

    val localResult = gameState.gameResult
    val title = when (localResult) {
        LocalGameResult.BLACK_WIN -> "Black Wins!" to Success
        LocalGameResult.WHITE_WIN -> "White Wins!" to Success
        LocalGameResult.DRAW -> "Draw!" to Warning
        null -> "Game Over" to MaterialTheme.colorScheme.onSurface
    }

    val opponentName = when (gameMode) {
        com.gomoku.client.domain.model.GameMode.LOCAL_AI -> "AI"
        else -> "Player 2"
    }

    val opponentElo = when (gameMode) {
        com.gomoku.client.domain.model.GameMode.LOCAL_AI -> when (aiDifficulty) {
            AIDifficulty.EASY -> 800
            AIDifficulty.MEDIUM -> 1200
            AIDifficulty.HARD -> 1800
            null -> 1000
        }
        else -> null
    }

    val infoMap: List<Pair<String, String>> = buildList {
        add(Pair("Moves", gameState.moveHistory.size.toString()))
        add(Pair("Variant", "Freestyle"))
        add(Pair("Board Size", "15x15"))
        add(Pair("Opponent", opponentName))
        if (opponentElo != null) {
            add(Pair("AI Level", aiDifficulty?.name?.lowercase()?.replaceFirstChar { it.uppercase() } ?: "Medium"))
        }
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

            Spacer(modifier = Modifier.height(24.dp))

            // 显示最终棋盘和胜利连线
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                GameBoard(
                    board = gameState.board,
                    lastMoves = gameState.lastMovesHistory,
                    moveNumbers = gameState.moveNumbers,
                    myColor = uiState.selectedColor ?: Stone.BLACK,
                    isMyTurn = false,
                    onCellClick = {},
                    winningLine = gameState.winningLine,
                    modifier = Modifier.fillMaxSize()
                )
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

                    infoMap.forEach { entry ->
                        StatRow(entry.first, entry.second)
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

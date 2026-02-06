package com.gomoku.client.presentation.ui.screens.spectator

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.gomoku.client.R
import com.gomoku.client.domain.model.SpectatorGameRoom
import com.gomoku.client.domain.model.Stone
import com.gomoku.client.presentation.ui.components.GameBoard
import com.gomoku.client.presentation.ui.components.TurnIndicator
import com.gomoku.client.presentation.viewmodel.GameViewModel

@Composable
fun SpectatorScreen(
    viewModel: GameViewModel,
    onExitSpectator: () -> Unit
) {
    val spectatorGame = viewModel.spectatorGame.collectAsState().value

    LaunchedEffect(spectatorGame) {
        if (spectatorGame == null) {
            onExitSpectator()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.spectator_mode)) },
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.exitSpectatorMode()
                        onExitSpectator()
                    }) {
                        Icon(
                            Icons.Default.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { paddingValues ->
        if (spectatorGame == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            SpectatorGameContent(
                gameRoom = spectatorGame,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            )
        }
    }
}

@Composable
private fun SpectatorGameContent(
    gameRoom: SpectatorGameRoom,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SpectatorGameInfo(gameRoom = gameRoom)

        Spacer(modifier = Modifier.height(8.dp))

        TurnIndicator(
            playerName = gameRoom.playerBlack,
            playerElo = gameRoom.eloBlack,
            playerColor = Stone.BLACK,
            isMyTurn = gameRoom.nextPlayer == Stone.BLACK
        )

        Spacer(modifier = Modifier.height(4.dp))

        GameBoard(
            board = gameRoom.board,
            lastMove = null,
            onCellClick = { },
            modifier = Modifier.weight(1f),
            showMoveNumbers = false
        )

        Spacer(modifier = Modifier.height(4.dp))

        TurnIndicator(
            playerName = gameRoom.playerWhite,
            playerElo = gameRoom.eloWhite,
            playerColor = Stone.WHITE,
            isMyTurn = gameRoom.nextPlayer == Stone.WHITE
        )

        Spacer(modifier = Modifier.height(8.dp))

        MoveCounter(moveNumber = gameRoom.moveNumber)

        if (gameRoom.isGameOver) {
            Spacer(modifier = Modifier.height(8.dp))
            GameOverMessage(gameRoom = gameRoom)
        }
    }
}

@Composable
private fun SpectatorGameInfo(gameRoom: SpectatorGameRoom) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "回合: ${gameRoom.moveNumber}",
            style = MaterialTheme.typography.bodyMedium
        )

        gameRoom.winnerName?.let { winner ->
            Text(
                text = "胜者: $winner",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun MoveCounter(moveNumber: Int) {
    Text(
        text = "当前回合: $moveNumber",
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun GameOverMessage(gameRoom: SpectatorGameRoom) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "游戏结束",
                style = MaterialTheme.typography.headlineSmall
            )

            gameRoom.winnerName?.let { winner ->
                Text(
                    text = "胜者: $winner",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

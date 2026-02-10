package com.gomoku.client.presentation.ui.screens.spectator

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import com.gomoku.client.presentation.viewmodel.SpectatorViewModel

@Composable
fun SpectatorScreen(
    spectatorViewModel: SpectatorViewModel = hiltViewModel(),
    onExitSpectator: () -> Unit
) {
    val spectatorGame = spectatorViewModel.spectatorGame.collectAsState().value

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
                        spectatorViewModel.exitSpectatorMode()
                        onExitSpectator()
                    }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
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
            isMyTurn = gameRoom.nextPlayer == Stone.BLACK
        )

        Spacer(modifier = Modifier.height(4.dp))

        GameBoard(
            board = gameRoom.board,
            lastMoves = emptyList(),
            moveNumbers = emptyMap(),
            myColor = Stone.EMPTY,
            isMyTurn = false,
            onCellClick = { },
            modifier = Modifier.weight(1f)
        )

        Spacer(modifier = Modifier.height(4.dp))

        TurnIndicator(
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
            text = stringResource(R.string.move_counter, gameRoom.moveNumber),
            style = MaterialTheme.typography.bodyMedium
        )

        gameRoom.winnerName?.let { winner ->
            Text(
                text = stringResource(R.string.spectator_winner, winner),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun MoveCounter(moveNumber: Int) {
    Text(
        text = stringResource(R.string.spectator_current_turn, moveNumber),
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
                text = stringResource(R.string.spectator_game_over),
                style = MaterialTheme.typography.headlineSmall
            )

            gameRoom.winnerName?.let { winner ->
                Text(
                    text = stringResource(R.string.spectator_winner, winner),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

package com.gomoku.client.domain.usecase

import com.gomoku.client.data.repository.GameNetworkRepository
import com.gomoku.client.data.repository.GameStateRepository
import com.gomoku.client.domain.model.*
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

class ConnectToServerUseCase @Inject constructor(
    private val networkRepository: GameNetworkRepository
) {
    suspend operator fun invoke(): Result<Unit> {
        return networkRepository.connect()
    }
}

class SendHandshakeUseCase @Inject constructor(
    private val networkRepository: GameNetworkRepository
) {
    operator fun invoke(publicKey: String, timestamp: Long) {
        networkRepository.sendHandshake(publicKey, timestamp)
    }
}

class QuickMatchUseCase @Inject constructor(
    private val networkRepository: GameNetworkRepository
) {
    operator fun invoke(variant: GameVariant) {
        networkRepository.quickMatch(variant)
    }
}

class CreateRoomUseCase @Inject constructor(
    private val networkRepository: GameNetworkRepository
) {
    operator fun invoke(variant: GameVariant) {
        networkRepository.createRoom(variant)
    }
}

class JoinRoomUseCase @Inject constructor(
    private val networkRepository: GameNetworkRepository
) {
    operator fun invoke(roomId: String) {
        networkRepository.joinRoom(roomId)
    }
}

class CancelMatchUseCase @Inject constructor(
    private val networkRepository: GameNetworkRepository
) {
    operator fun invoke() {
        networkRepository.cancelMatch()
    }
}

class MakeMoveUseCase @Inject constructor(
    private val networkRepository: GameNetworkRepository,
    private val stateRepository: GameStateRepository
) {
    suspend operator fun invoke(point: Point): Boolean {
        val game = stateRepository.currentGame.value ?: return false
        if (game.isGameOver) return false
        if (!game.isMyTurn) return false
        if (!game.board.isValidMove(point)) return false

        // Optimistic update
        stateRepository.optimisticMove(point)

        // Send to server
        networkRepository.sendMove(game.id, point.x, point.y)
        return true
    }
}

class ResignUseCase @Inject constructor(
    private val networkRepository: GameNetworkRepository,
    private val stateRepository: GameStateRepository
) {
    suspend operator fun invoke() {
        val game = stateRepository.currentGame.value ?: return
        networkRepository.resign(game.id)
    }
}

class GetCurrentGameUseCase @Inject constructor(
    private val stateRepository: GameStateRepository
) {
    operator fun invoke(): StateFlow<GameRoom?> = stateRepository.currentGame
}

class GetGameStatusUseCase @Inject constructor(
    private val stateRepository: GameStateRepository
) {
    operator fun invoke(): StateFlow<GameStatus> = stateRepository.gameStatus
}

class GetMatchmakingStateUseCase @Inject constructor(
    private val stateRepository: GameStateRepository
) {
    operator fun invoke(): StateFlow<MatchmakingState> = stateRepository.matchmakingState
}

class GetPlayerUseCase @Inject constructor(
    private val stateRepository: GameStateRepository
) {
    operator fun invoke(): StateFlow<Player?> = stateRepository.player
}

class GetConnectionStateUseCase @Inject constructor(
    private val stateRepository: GameStateRepository
) {
    operator fun invoke(): StateFlow<ConnectionState> = stateRepository.connectionState
}

class DisconnectUseCase @Inject constructor(
    private val networkRepository: GameNetworkRepository
) {
    operator fun invoke() {
        networkRepository.disconnect()
    }
}

class ClearGameUseCase @Inject constructor(
    private val stateRepository: GameStateRepository
) {
    operator fun invoke() {
        stateRepository.clearGame()
    }
}

class GetLeaderboardUseCase @Inject constructor(
    private val networkRepository: GameNetworkRepository
) {
    operator fun invoke(limit: Int? = null) {
        networkRepository.getLeaderboard(limit)
    }
}

class GetGameHistoryUseCase @Inject constructor(
    private val networkRepository: GameNetworkRepository
) {
    operator fun invoke(playerId: String? = null, limit: Int? = null) {
        networkRepository.getGameHistory(playerId, limit)
    }
}

class WatchRoomUseCase @Inject constructor(
    private val networkRepository: GameNetworkRepository
) {
    operator fun invoke(roomId: String) {
        networkRepository.watchRoom(roomId)
    }
}

class ListPendingGamesUseCase @Inject constructor(
    private val networkRepository: GameNetworkRepository
) {
    operator fun invoke() {
        networkRepository.requestPlayerStats()
    }
}

class ReconnectUseCase @Inject constructor(
    private val networkRepository: GameNetworkRepository,
    private val stateRepository: GameStateRepository
) {
    operator fun invoke() {
        stateRepository.currentGame.value?.id?.let { gameId ->
            networkRepository.requestReconnect(gameId)
        }
    }
}

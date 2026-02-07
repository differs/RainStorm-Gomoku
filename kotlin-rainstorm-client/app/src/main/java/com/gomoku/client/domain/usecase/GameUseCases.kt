package com.gomoku.client.domain.usecase

import com.gomoku.client.data.repository.GameRepository
import com.gomoku.client.domain.model.*
import kotlinx.coroutines.flow.*
import javax.inject.Inject

class ConnectToServerUseCase @Inject constructor(
    private val repository: GameRepository
) {
    suspend operator fun invoke(url: String): Result<Unit> {
        return repository.connect(url)
    }
}

class SendHandshakeUseCase @Inject constructor(
    private val repository: GameRepository
) {
    operator fun invoke(publicKey: String, timestamp: Long) {
        repository.sendHandshake(publicKey, timestamp)
    }
}

class QuickMatchUseCase @Inject constructor(
    private val repository: GameRepository
) {
    operator fun invoke(variant: GameVariant) {
        repository.quickMatch(variant)
    }
}

class CreateRoomUseCase @Inject constructor(
    private val repository: GameRepository
) {
    operator fun invoke(variant: String) {
        repository.createRoom(variant)
    }
}

class JoinRoomUseCase @Inject constructor(
    private val repository: GameRepository
) {
    operator fun invoke(roomId: String) {
        repository.joinRoom(roomId)
    }
}

class CancelMatchUseCase @Inject constructor(
    private val repository: GameRepository
) {
    operator fun invoke() {
        repository.cancelMatch()
    }
}

class MakeMoveUseCase @Inject constructor(
    private val repository: GameRepository
) {
    operator fun invoke(point: Point): Boolean {
        val game = repository.currentGame.value ?: return false
        if (game.isGameOver) return false
        if (!game.isMyTurn) return false
        if (!game.board.isValidMove(point)) return false

        repository.makeMove(game.id, point.x, point.y)
        return true
    }
}

class ResignUseCase @Inject constructor(
    private val repository: GameRepository
) {
    operator fun invoke() {
        val game = repository.currentGame.value ?: return
        repository.resign(game.id)
    }
}

class GetCurrentGameUseCase @Inject constructor(
    private val repository: GameRepository
) {
    operator fun invoke(): StateFlow<GameRoom?> = repository.currentGame
}

class GetGameStatusUseCase @Inject constructor(
    private val repository: GameRepository
) {
    operator fun invoke(): StateFlow<GameStatus> = repository.gameStatus
}

class GetMatchmakingStateUseCase @Inject constructor(
    private val repository: GameRepository
) {
    operator fun invoke(): StateFlow<MatchmakingState> = repository.matchmakingState
}

class GetPlayerUseCase @Inject constructor(
    private val repository: GameRepository
) {
    operator fun invoke(): StateFlow<Player?> = repository.player
}

class GetConnectionStateUseCase @Inject constructor(
    private val repository: GameRepository
) {
    operator fun invoke(): StateFlow<ConnectionState> = repository.connectionState
}

class DisconnectUseCase @Inject constructor(
    private val repository: GameRepository
) {
    operator fun invoke() {
        repository.disconnect()
    }
}

class ClearGameUseCase @Inject constructor(
    private val repository: GameRepository
) {
    operator fun invoke() {
        repository.clearGame()
    }
}

class GetLeaderboardUseCase @Inject constructor(
    private val repository: GameRepository
) {
    operator fun invoke(limit: Int? = null) {
        repository.getLeaderboard(limit)
    }
}

class GetGameHistoryUseCase @Inject constructor(
    private val repository: GameRepository
) {
    operator fun invoke(playerId: String? = null, limit: Int? = null) {
        repository.getGameHistory(playerId, limit)
    }
}

class WatchRoomUseCase @Inject constructor(
    private val repository: GameRepository
) {
    operator fun invoke(roomId: String) {
        repository.watchRoom(roomId)
    }
}

class ListPendingGamesUseCase @Inject constructor(
    private val repository: GameRepository
) {
    operator fun invoke() {
        repository.listPendingGames()
    }
}

class ReconnectUseCase @Inject constructor(
    private val repository: GameRepository
) {
    operator fun invoke(gameId: String) {
        repository.reconnect(gameId)
    }
}

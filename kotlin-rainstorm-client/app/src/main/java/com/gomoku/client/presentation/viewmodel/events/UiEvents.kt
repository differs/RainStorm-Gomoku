package com.gomoku.client.presentation.viewmodel.events

import com.gomoku.client.data.dto.PendingGameInfo
import com.gomoku.client.domain.model.GameOutcome
import com.gomoku.client.domain.model.GameRoom
import com.gomoku.client.domain.model.SpectatorGameRoom

/**
 * Common marker interface for all game-related UI events
 */
sealed interface GameEvent

/**
 * 通用 UI 事件
 */
sealed class UiEvent : GameEvent {
    data class ShowError(val message: String) : UiEvent()
    data class ShowMessage(val message: String, val isError: Boolean = false) : UiEvent()
    data class ShowPendingGames(val games: List<PendingGameInfo>) : UiEvent()
    data object KeyGenerated : UiEvent()
    data object Connected : UiEvent()
}

/**
 * 在线游戏 UI 事件
 */
sealed class OnlineGameEvent : GameEvent {
    data class EnterSpectatorMode(val gameRoom: SpectatorGameRoom) : OnlineGameEvent()
    data class HandshakeComplete(val playerId: String) : OnlineGameEvent()
    data object YourTurn : OnlineGameEvent()
    data object MoveMade : OnlineGameEvent()
    data object GameResigned : OnlineGameEvent()
    data object GameWon : OnlineGameEvent()
    data object GameLost : OnlineGameEvent()
    data object GameDraw : OnlineGameEvent()
    data object Reconnected : OnlineGameEvent()
    data class GameOverWithHistory(
        val gameRoom: GameRoom,
        val outcome: GameOutcome,
        val eloChange: Int
    ) : OnlineGameEvent()
    data class AdBonusApplied(val bonusAmount: Int) : OnlineGameEvent()
}

/**
 * 对手信息
 */
data class OpponentInfo(
    val id: String,
    val elo: Int,
    val nickname: String? = null,
    val rankName: String,
    val country: String?,
    val countryCode: String?
)

/**
 * 本地游戏 UI 事件
 */
sealed class LocalGameUiEvent {
    data object InvalidMove : LocalGameUiEvent()
    data class GameOver(val winner: com.gomoku.client.domain.model.Stone) : LocalGameUiEvent()
}

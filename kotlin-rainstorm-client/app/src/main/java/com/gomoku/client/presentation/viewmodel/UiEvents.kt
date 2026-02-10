package com.gomoku.client.presentation.viewmodel

import com.gomoku.client.data.dto.PendingGameInfo
import com.gomoku.client.domain.model.GameOutcome
import com.gomoku.client.domain.model.SpectatorGameRoom
import com.gomoku.client.domain.model.GameRoom

/**
 * UI 事件
 *
 * 这些事件类用于 ViewModel 与 UI 层之间的通信。
 */
sealed class UiEvent {
    data class ShowError(val message: String) : UiEvent()
    data class ShowMessage(val message: String, val isError: Boolean = false) : UiEvent()
    data class ShowPendingGames(val games: List<PendingGameInfo>) : UiEvent()
    data class EnterSpectatorMode(val gameRoom: SpectatorGameRoom) : UiEvent()
    data class HandshakeComplete(val playerId: String) : UiEvent()
    data object YourTurn : UiEvent()
    data object MoveMade : UiEvent()
    data object GameResigned : UiEvent()
    data object GameWon : UiEvent()
    data object GameLost : UiEvent()
    data object GameDraw : UiEvent()
    data object KeyGenerated : UiEvent()
    data object Connected : UiEvent()
    data object Reconnected : UiEvent()
    data class GameOverWithHistory(
        val gameRoom: GameRoom,
        val outcome: GameOutcome,
        val eloChange: Int?
    ) : UiEvent()
}

/**
 * 对手信息
 */
data class OpponentInfo(
    val id: String,
    val elo: Int,
    val rankName: String,
    val country: String?,
    val countryCode: String?
)

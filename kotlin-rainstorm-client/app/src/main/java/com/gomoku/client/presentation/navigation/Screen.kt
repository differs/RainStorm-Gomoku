package com.gomoku.client.presentation.navigation

import com.gomoku.client.domain.model.GameMode

sealed class Screen(val route: String) {
    data object Splash : Screen("splash")
    data object ModeSelection : Screen("mode_selection")
    data object AccountSettings : Screen("account_settings")
    data object Privacy : Screen("privacy")
    data object About : Screen("about")
    data object Game : Screen("game")
    data object LocalGame : Screen("local_game/{gameMode}") {
        fun createRoute(gameMode: GameMode) = "local_game/${gameMode.name}"
    }
    data object Profile : Screen("profile")
    data object History : Screen("history")
    data object HistoryDetail : Screen("history_detail/{historyItemId}") {
        fun createRoute(historyItemId: String) = "history_detail/$historyItemId"
    }
    data object Matchmaking : Screen("matchmaking")
    data object OnlineGameOver : Screen("online_game_over")
    data object LocalGameOver : Screen("local_game_over")
    data object Spectator : Screen("spectator")
    data object NicknameSettings : Screen("nickname_settings")
}

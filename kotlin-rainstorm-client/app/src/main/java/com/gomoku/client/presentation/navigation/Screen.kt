package com.gomoku.client.presentation.navigation

sealed class Screen(val route: String) {
    data object Splash : Screen("splash")
    data object ModeSelection : Screen("mode_selection")
    data object AccountSettings : Screen("account_settings")
    data object Privacy : Screen("privacy")
    data object About : Screen("about")
    data object Game : Screen("game")
    data object LocalGame : Screen("local_game")
    data object Profile : Screen("profile")
    data object Matchmaking : Screen("matchmaking")
    data object GameOver : Screen("game_over")
    data object Spectator : Screen("spectator")
}

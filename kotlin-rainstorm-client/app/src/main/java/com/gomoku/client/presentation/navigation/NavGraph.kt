package com.gomoku.client.presentation.navigation

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import com.gomoku.client.presentation.ui.screens.game.GameScreen
import com.gomoku.client.presentation.ui.screens.game.LocalGameOverScreen
import com.gomoku.client.presentation.ui.screens.game.LocalGameScreen
import com.gomoku.client.presentation.ui.screens.game.OnlineGameOverScreen
import com.gomoku.client.presentation.ui.screens.history.HistoryDetailScreen
import com.gomoku.client.presentation.ui.screens.history.HistoryScreen
import com.gomoku.client.presentation.ui.screens.home.AccountSettingsScreen
import com.gomoku.client.presentation.ui.screens.home.NicknameSettingsScreen
import com.gomoku.client.presentation.ui.screens.home.PrivacyScreen
import com.gomoku.client.presentation.ui.screens.matchmaking.MatchmakingScreen
import com.gomoku.client.presentation.ui.screens.mode.ModeSelectionScreen
import com.gomoku.client.presentation.ui.screens.profile.ProfileScreen
import com.gomoku.client.presentation.ui.screens.spectator.SpectatorScreen
import com.gomoku.client.domain.model.GameMode
import com.gomoku.client.presentation.viewmodel.LocalGameViewModel

@Composable
fun NavGraph(
    navController: NavHostController
) {
    NavHost(
        navController = navController,
        startDestination = Screen.ModeSelection.route
    ) {
        composable(Screen.ModeSelection.route) {
            ModeSelectionScreen(
                onPlayVsAI = {
                    navController.navigate(Screen.LocalGame.createRoute(GameMode.LOCAL_AI))
                },
                onPlayLocal = { gameMode ->
                    navController.navigate(Screen.LocalGame.createRoute(gameMode))
                },
                onPlayOnline = {
                    navController.navigate(Screen.Matchmaking.route)
                },
                onAccountSettings = {
                    navController.navigate(Screen.AccountSettings.route)
                },
                onViewHistory = {
                    navController.navigate(Screen.History.route)
                },
                onProfile = {
                    navController.navigate(Screen.Profile.route)
                }
            )
        }

        composable(Screen.History.route) {
            HistoryScreen(
                onBack = {
                    Log.d("NavGraph", "HistoryScreen onBack clicked")
                    navController.popBackStack()
                },
                onGameDetail = { historyItem ->
                    Log.d("NavGraph", "onGameDetail clicked: id=${historyItem.id}")
                    Log.d("NavGraph", "Navigating to: ${Screen.HistoryDetail.createRoute(historyItem.id)}")
                    navController.navigate(Screen.HistoryDetail.createRoute(historyItem.id))
                }
            )
        }

        composable(Screen.HistoryDetail.route) { backStackEntry ->
            val historyId = backStackEntry.arguments?.getString("historyItemId") ?: ""
            Log.d("NavGraph", "HistoryDetailScreen opened with id=$historyId")
            HistoryDetailScreen(
                historyId = historyId,
                onBack = {
                    Log.d("NavGraph", "HistoryDetailScreen onBack clicked")
                    navController.popBackStack()
                }
            )
        }

        composable(Screen.AccountSettings.route) {
            AccountSettingsScreen(
                onBack = {
                    navController.popBackStack()
                },
                onOnlinePlay = {
                    navController.navigate(Screen.Matchmaking.route)
                },
                onPrivacy = {
                    navController.navigate(Screen.Privacy.route)
                },
                onProfile = {
                    navController.navigate(Screen.Profile.route)
                }
            )
        }

        composable(Screen.Profile.route) {
            ProfileScreen(
                onBack = {
                    navController.popBackStack()
                },
                onNavigateToNicknameSettings = {
                    navController.navigate(Screen.NicknameSettings.route)
                }
            )
        }

        composable(Screen.Privacy.route) {
            PrivacyScreen(
                onBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(Screen.NicknameSettings.route) {
            NicknameSettingsScreen(
                onBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(Screen.Matchmaking.route) {
            MatchmakingScreen(
                onGameStart = {
                    navController.navigate(Screen.Game.route) {
                        popUpTo(Screen.Matchmaking.route) { inclusive = true }
                    }
                },
                onCancel = {
                    navController.popBackStack()
                }
            )
        }

        composable(Screen.Game.route) {
            GameScreen(
                onGameOver = {
                    navController.navigate(Screen.OnlineGameOver.route)
                },
                onBackToMenu = {
                    navController.navigate(Screen.ModeSelection.route) {
                        popUpTo(Screen.ModeSelection.route) { inclusive = true }
                    }
                }
            )
        }

        composable(
            route = Screen.LocalGame.route,
            arguments = listOf(navArgument("gameMode") { type = NavType.StringType })
        ) { backStackEntry ->
            val gameModeArg = backStackEntry.arguments?.getString("gameMode") ?: GameMode.LOCAL_AI.name
            val gameMode = GameMode.valueOf(gameModeArg)
            val viewModel: LocalGameViewModel = hiltViewModel()
            viewModel.setGameMode(gameMode)
            LocalGameScreen(
                viewModel = viewModel,
                onGameOver = {
                    navController.navigate(Screen.LocalGameOver.route)
                },
                onBackToMenu = {
                    navController.navigate(Screen.ModeSelection.route) {
                        popUpTo(Screen.ModeSelection.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.OnlineGameOver.route) {
            OnlineGameOverScreen(
                onPlayAgain = {
                    navController.navigate(Screen.Matchmaking.route) {
                        popUpTo(Screen.ModeSelection.route)
                    }
                },
                onBackToMenu = {
                    navController.navigate(Screen.ModeSelection.route) {
                        popUpTo(Screen.ModeSelection.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.LocalGameOver.route) {
            val navBackStackEntry = navController.currentBackStackEntryAsState().value
            val parentEntry = navController.getBackStackEntry(Screen.LocalGame.route)
            val viewModel: LocalGameViewModel = hiltViewModel(viewModelStoreOwner = parentEntry)
            LocalGameOverScreen(
                viewModel = viewModel,
                gameMode = com.gomoku.client.domain.model.GameMode.LOCAL_PVP,
                aiDifficulty = null,
                onPlayAgain = {
                    navController.navigate(Screen.LocalGame.route) {
                        popUpTo(Screen.ModeSelection.route)
                    }
                },
                onBackToMenu = {
                    navController.navigate(Screen.ModeSelection.route) {
                        popUpTo(Screen.ModeSelection.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Spectator.route) {
            SpectatorScreen(
                onExitSpectator = {
                    navController.popBackStack()
                }
            )
        }
    }
}

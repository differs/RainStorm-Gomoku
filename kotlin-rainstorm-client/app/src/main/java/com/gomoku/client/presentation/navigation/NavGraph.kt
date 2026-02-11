package com.gomoku.client.presentation.navigation

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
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
import com.gomoku.client.presentation.viewmodel.OnlineGameViewModel

private const val TAG = "NavGraph"

@Composable
fun NavGraph(
    navController: NavHostController
) {
    val onlineGameViewModel: OnlineGameViewModel = hiltViewModel()
    val localGameViewModel: LocalGameViewModel = hiltViewModel()

    NavHost(
        navController = navController,
        startDestination = Screen.ModeSelection.route
    ) {
        composable(Screen.ModeSelection.route) {
            ModeSelectionScreen(
                onPlayVsAI = {
                    Log.d(TAG, "NAV: ModeSelection -> LocalGame (AI)")
                    localGameViewModel.clearGame()
                    navController.navigate(Screen.LocalGame.createRoute(GameMode.LOCAL_AI))
                },
                onPlayLocal = { gameMode ->
                    Log.d(TAG, "NAV: ModeSelection -> LocalGame (mode=$gameMode)")
                    localGameViewModel.clearGame()
                    navController.navigate(Screen.LocalGame.createRoute(gameMode))
                },
                onPlayOnline = {
                    Log.d(TAG, "NAV: ModeSelection -> Matchmaking")
                    navController.navigate(Screen.Matchmaking.route)
                },
                onAccountSettings = {
                    Log.d(TAG, "NAV: ModeSelection -> AccountSettings")
                    navController.navigate(Screen.AccountSettings.route)
                },
                onViewHistory = {
                    Log.d(TAG, "NAV: ModeSelection -> History")
                    navController.navigate(Screen.History.route)
                },
                onProfile = {
                    Log.d(TAG, "NAV: ModeSelection -> Profile")
                    navController.navigate(Screen.Profile.route)
                }
            )
        }

        composable(Screen.History.route) {
            HistoryScreen(
                onBack = {
                    Log.d(TAG, "NAV: History -> back")
                    navController.popBackStack()
                },
                onGameDetail = { historyItem ->
                    Log.d(TAG, "NAV: History -> HistoryDetail (id=${historyItem.id})")
                    navController.navigate(Screen.HistoryDetail.createRoute(historyItem.id))
                }
            )
        }

        composable(Screen.HistoryDetail.route) { backStackEntry ->
            val historyId = backStackEntry.arguments?.getString("historyItemId") ?: ""
            Log.d(TAG, "NAV: HistoryDetailScreen opened with id=$historyId")
            HistoryDetailScreen(
                historyId = historyId,
                onBack = {
                    Log.d(TAG, "NAV: HistoryDetail -> back")
                    navController.popBackStack()
                }
            )
        }

        composable(Screen.AccountSettings.route) {
            AccountSettingsScreen(
                onBack = {
                    Log.d(TAG, "NAV: AccountSettings -> back")
                    navController.popBackStack()
                },
                onOnlinePlay = {
                    Log.d(TAG, "NAV: AccountSettings -> Matchmaking")
                    navController.navigate(Screen.Matchmaking.route)
                },
                onPrivacy = {
                    Log.d(TAG, "NAV: AccountSettings -> Privacy")
                    navController.navigate(Screen.Privacy.route)
                },
                onProfile = {
                    Log.d(TAG, "NAV: AccountSettings -> Profile")
                    navController.navigate(Screen.Profile.route)
                }
            )
        }

        composable(Screen.Profile.route) {
            ProfileScreen(
                onBack = {
                    Log.d(TAG, "NAV: Profile -> back")
                    navController.popBackStack()
                },
                onNavigateToNicknameSettings = {
                    Log.d(TAG, "NAV: Profile -> NicknameSettings")
                    navController.navigate(Screen.NicknameSettings.route)
                }
            )
        }

        composable(Screen.Privacy.route) {
            PrivacyScreen(
                onBack = {
                    Log.d(TAG, "NAV: Privacy -> back")
                    navController.popBackStack()
                }
            )
        }

        composable(Screen.NicknameSettings.route) {
            NicknameSettingsScreen(
                onBack = {
                    Log.d(TAG, "NAV: NicknameSettings -> back")
                    navController.popBackStack()
                }
            )
        }

        composable(Screen.Matchmaking.route) {
            Log.d(TAG, "NAV: Entering MatchmakingScreen")
            MatchmakingScreen(
                onlineGameViewModel = onlineGameViewModel,
                onGameStart = {
                    Log.d(TAG, "NAV: Matchmaking -> Game (onGameStart)")
                    navController.navigate(Screen.Game.route) {
                        popUpTo(Screen.Matchmaking.route) { inclusive = true }
                    }
                },
                onCancel = {
                    Log.d(TAG, "NAV: Matchmaking -> back (onCancel)")
                    navController.popBackStack()
                }
            )
        }

        composable(Screen.Game.route) {
            Log.d(TAG, "NAV: Entering GameScreen")
            GameScreen(
                onlineGameViewModel = onlineGameViewModel,
                onGameOver = {
                    Log.d(TAG, "NAV: Game -> OnlineGameOver (onGameOver)")
                    navController.navigate(Screen.OnlineGameOver.route)
                },
                onBackToMenu = {
                    Log.d(TAG, "NAV: Game -> ModeSelection (onBackToMenu)")
                    navController.popBackStack(Screen.ModeSelection.route, inclusive = false)
                }
            )
        }

        composable(
            route = Screen.LocalGame.route,
            arguments = listOf(navArgument("gameMode") { type = NavType.StringType })
        ) { backStackEntry ->
            val gameModeArg = backStackEntry.arguments?.getString("gameMode") ?: GameMode.LOCAL_AI.name
            val gameMode = GameMode.valueOf(gameModeArg)
            Log.d(TAG, "NAV: Entering LocalGame (mode=$gameMode)")

            // 如果是第一次进入这个模式，或者模式改变了，才开始新游戏
            // 如果是从 LocalGameOver 回来（再玩一局），状态已经被清除，不需要重复开始
            val wasPlayingBefore = localGameViewModel.uiState.value.gameMode == gameMode &&
                                   localGameViewModel.gameState.value.moveHistory.isNotEmpty()

            if (!wasPlayingBefore) {
                localGameViewModel.setGameMode(gameMode)
                localGameViewModel.startNewGame()
                Log.d(TAG, "Starting new game")
            } else {
                localGameViewModel.setGameMode(gameMode)
                Log.d(TAG, "Resuming existing game")
            }

            LocalGameScreen(
                viewModel = localGameViewModel,
                onGameOver = {
                    Log.d(TAG, "NAV: LocalGame -> LocalGameOver (onGameOver)")
                    navController.navigate(Screen.LocalGameOver.route)
                },
                onBackToMenu = {
                    Log.d(TAG, "NAV: LocalGame -> ModeSelection (onBackToMenu)")
                    localGameViewModel.clearGame()
                    navController.popBackStack(Screen.ModeSelection.route, inclusive = false)
                }
            )
        }

        composable(Screen.OnlineGameOver.route) {
            Log.d(TAG, "NAV: Entering OnlineGameOverScreen")
            OnlineGameOverScreen(
                onPlayAgain = {
                    Log.d(TAG, "NAV: OnlineGameOver -> Matchmaking (onPlayAgain)")
                    navController.navigate(Screen.Matchmaking.route) {
                        popUpTo(Screen.ModeSelection.route)
                    }
                },
                onBackToMenu = {
                    Log.d(TAG, "NAV: OnlineGameOver -> ModeSelection (onBackToMenu)")
                    navController.popBackStack(Screen.ModeSelection.route, inclusive = false)
                }
            )
        }

        composable(Screen.LocalGameOver.route) {
            Log.d(TAG, "NAV: Entering LocalGameOverScreen")
            val gameMode = localGameViewModel.uiState.value.gameMode
            val aiDifficulty = localGameViewModel.uiState.value.aiDifficulty
            LocalGameOverScreen(
                viewModel = localGameViewModel,
                gameMode = gameMode,
                aiDifficulty = aiDifficulty,
                onPlayAgain = {
                    Log.d(TAG, "NAV: LocalGameOver -> LocalGame (onPlayAgain)")
                    // 先清除状态，这样进入 LocalGame 时会开始新游戏
                    localGameViewModel.clearGame()
                    navController.navigate(Screen.LocalGame.createRoute(gameMode)) {
                        popUpTo(Screen.ModeSelection.route)
                    }
                },
                onBackToMenu = {
                    Log.d(TAG, "NAV: LocalGameOver -> ModeSelection (onBackToMenu)")
                    localGameViewModel.clearGame()
                    navController.popBackStack(Screen.ModeSelection.route, inclusive = false)
                }
            )
        }

        composable(Screen.Spectator.route) {
            Log.d(TAG, "NAV: Entering SpectatorScreen")
            SpectatorScreen(
                onExitSpectator = {
                    Log.d(TAG, "NAV: Spectator -> back (onExitSpectator)")
                    navController.popBackStack()
                }
            )
        }
    }
}

package com.gomoku.client.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.gomoku.client.crypto.KeyUnlockManager
import com.gomoku.client.domain.model.AIDifficulty
import com.gomoku.client.domain.model.GameMode
import com.gomoku.client.domain.model.PlayerColor
import com.gomoku.client.domain.model.Stone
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
import com.gomoku.client.presentation.ui.screens.profile.AboutScreen
import com.gomoku.client.presentation.ui.screens.profile.ProfileScreen
import com.gomoku.client.presentation.ui.screens.spectator.SpectatorScreen
import com.gomoku.client.presentation.viewmodel.LocalGameViewModel
import com.gomoku.client.presentation.viewmodel.OnlineGameViewModel
import dagger.hilt.android.EntryPointAccessors
import timber.log.Timber

private const val TAG = "NavGraph"

@Composable
fun NavGraph(
    navController: NavHostController
) {
    val context = LocalContext.current

    // Safely get KeyUnlockManager from EntryPoint with multiple fallback strategies
    val keyUnlockManager: KeyUnlockManager? = try {
        val entryPoint = EntryPointAccessors.fromActivity(
            context as androidx.activity.ComponentActivity,
            com.gomoku.client.di.ViewModelEntryPoint::class.java
        )
        entryPoint.keyUnlockManager()
    } catch (e: Exception) {
        Timber.tag(TAG).e(e, "Failed to get KeyUnlockManager from EntryPoint, trying fallback")
        // Fallback: try to get from activity's injected fields via reflection
        try {
            val activity = context as? androidx.activity.ComponentActivity
            activity?.let {
                val field = it::class.java.getDeclaredField("keyUnlockManager")
                field.isAccessible = true
                field.get(it) as? KeyUnlockManager
            }
        } catch (e2: Exception) {
            Timber.tag(TAG).e(e2, "Also failed to get KeyUnlockManager via reflection")
            null
        }
    }

    // If we still couldn't get KeyUnlockManager, log error and continue with null
    // The screens will handle the null case gracefully
    if (keyUnlockManager == null) {
        Timber.tag(TAG).e("KeyUnlockManager is null - this may cause issues with online mode")
    }

    val onlineGameViewModel: OnlineGameViewModel = hiltViewModel()
    val localGameViewModel: LocalGameViewModel = hiltViewModel()
    val settingsViewModel: com.gomoku.client.presentation.viewmodel.SettingsViewModel = hiltViewModel()

    NavHost(
        navController = navController,
        startDestination = Screen.ModeSelection.route
    ) {
        composable(Screen.ModeSelection.route) {
            ModeSelectionScreen(
                onPlayVsAI = { difficulty: AIDifficulty, color: PlayerColor ->
                    Timber.tag(TAG).d( "NAV: ModeSelection -> LocalGame (AI, difficulty=$difficulty, color=$color)")
                    localGameViewModel.clearGame()
                    localGameViewModel.setAiDifficulty(difficulty)
                    localGameViewModel.setPlayerColor(
                        when (color) {
                            PlayerColor.BLACK -> Stone.BLACK
                            PlayerColor.WHITE -> Stone.WHITE
                        }
                    )
                    navController.navigate(Screen.LocalGame.createRoute(GameMode.LOCAL_AI))
                },
                onPlayLocal = { gameMode ->
                    Timber.tag(TAG).d( "NAV: ModeSelection -> LocalGame (mode=$gameMode)")
                    localGameViewModel.clearGame()
                    navController.navigate(Screen.LocalGame.createRoute(gameMode))
                },
                onPlayOnline = {
                    Timber.tag(TAG).d( "NAV: ModeSelection -> Matchmaking")
                    navController.navigate(Screen.Matchmaking.route)
                },
                onAccountSettings = {
                    Timber.tag(TAG).d( "NAV: ModeSelection -> AccountSettings")
                    navController.navigate(Screen.AccountSettings.route)
                },
                onViewHistory = {
                    Timber.tag(TAG).d( "NAV: ModeSelection -> History")
                    navController.navigate(Screen.History.route)
                },
                onProfile = {
                    Timber.tag(TAG).d( "NAV: ModeSelection -> Profile")
                    navController.navigate(Screen.Profile.route)
                }
            )
        }

        composable(Screen.History.route) {
            HistoryScreen(
                onBack = {
                    Timber.tag(TAG).d( "NAV: History -> back")
                    navController.popBackStack()
                },
                onGameDetail = { historyItem ->
                    Timber.tag(TAG).d( "NAV: History -> HistoryDetail (id=${historyItem.id})")
                    navController.navigate(Screen.HistoryDetail.createRoute(historyItem.id))
                }
            )
        }

        composable(Screen.HistoryDetail.route) { backStackEntry ->
            val historyId = backStackEntry.arguments?.getString("historyItemId") ?: ""
            Timber.tag(TAG).d( "NAV: HistoryDetailScreen opened with id=$historyId")
            HistoryDetailScreen(
                historyId = historyId,
                onBack = {
                    Timber.tag(TAG).d( "NAV: HistoryDetail -> back")
                    navController.popBackStack()
                }
            )
        }

        composable(Screen.AccountSettings.route) {
            AccountSettingsScreen(
                onBack = {
                    Timber.tag(TAG).d("NAV: AccountSettings -> back")
                    navController.popBackStack()
                },
                onOnlinePlay = {
                    Timber.tag(TAG).d("NAV: AccountSettings -> Matchmaking")
                    navController.navigate(Screen.Matchmaking.route)
                },
                onPrivacy = {
                    Timber.tag(TAG).d("NAV: AccountSettings -> Privacy")
                    navController.navigate(Screen.Privacy.route)
                },
                onProfile = {
                    Timber.tag(TAG).d("NAV: AccountSettings -> Profile")
                    navController.navigate(Screen.Profile.route)
                },
                settingsViewModel = settingsViewModel,
                onlineGameViewModel = onlineGameViewModel,
                keyUnlockManager = keyUnlockManager
            )
        }

        composable(Screen.Profile.route) {
            ProfileScreen(
                onBack = {
                    Timber.tag(TAG).d( "NAV: Profile -> back")
                    navController.popBackStack()
                },
                onNavigateToNicknameSettings = {
                    Timber.tag(TAG).d( "NAV: Profile -> NicknameSettings")
                    navController.navigate(Screen.NicknameSettings.route)
                }
            )
        }

        composable(Screen.Privacy.route) {
            PrivacyScreen(
                onBack = {
                    Timber.tag(TAG).d( "NAV: Privacy -> back")
                    navController.popBackStack()
                }
            )
        }

        composable(Screen.NicknameSettings.route) {
            NicknameSettingsScreen(
                onBack = {
                    Timber.tag(TAG).d( "NAV: NicknameSettings -> back")
                    navController.popBackStack()
                }
            )
        }

        composable(Screen.Matchmaking.route) {
            Timber.tag(TAG).d( "NAV: Entering MatchmakingScreen")
            MatchmakingScreen(
                onlineGameViewModel = onlineGameViewModel,
                onGameStart = {
                    Timber.tag(TAG).d( "NAV: Matchmaking -> Game (onGameStart)")
                    navController.navigate(Screen.Game.route) {
                        popUpTo(Screen.Matchmaking.route) { inclusive = true }
                    }
                },
                onCancel = {
                    Timber.tag(TAG).d( "NAV: Matchmaking -> back (onCancel)")
                    navController.popBackStack()
                }
            )
        }

        composable(Screen.Game.route) {
            Timber.tag(TAG).d( "NAV: Entering GameScreen")
            GameScreen(
                onlineGameViewModel = onlineGameViewModel,
                onGameOver = {
                    Timber.tag(TAG).d( "NAV: Game -> OnlineGameOver (onGameOver)")
                    navController.navigate(Screen.OnlineGameOver.route)
                },
                onBackToMenu = {
                    Timber.tag(TAG).d( "NAV: Game -> ModeSelection (onBackToMenu)")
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
            Timber.tag(TAG).d( "NAV: Entering LocalGame (mode=$gameMode)")

            // 如果是第一次进入这个模式，或者模式改变了，才开始新游戏
            // 如果是从 LocalGameOver 回来（再玩一局），状态已经被清除，不需要重复开始
            val wasPlayingBefore = localGameViewModel.uiState.value.gameMode == gameMode &&
                                   localGameViewModel.gameState.value.moveHistory.isNotEmpty()

            if (!wasPlayingBefore) {
                localGameViewModel.setGameMode(gameMode)
                localGameViewModel.startNewGame()
                Timber.tag(TAG).d( "Starting new game")
            } else {
                localGameViewModel.setGameMode(gameMode)
                Timber.tag(TAG).d( "Resuming existing game")
            }

            LocalGameScreen(
                viewModel = localGameViewModel,
                onGameOver = {
                    Timber.tag(TAG).d( "NAV: LocalGame -> LocalGameOver (onGameOver)")
                    navController.navigate(Screen.LocalGameOver.route)
                },
                onBackToMenu = {
                    Timber.tag(TAG).d( "NAV: LocalGame -> ModeSelection (onBackToMenu)")
                    localGameViewModel.clearGame()
                    navController.popBackStack(Screen.ModeSelection.route, inclusive = false)
                }
            )
        }

        composable(Screen.OnlineGameOver.route) {
            Timber.tag(TAG).d( "NAV: Entering OnlineGameOverScreen")
            OnlineGameOverScreen(
                onPlayAgain = {
                    Timber.tag(TAG).d( "NAV: OnlineGameOver -> Matchmaking (onPlayAgain)")
                    // Clear game state to prevent redirecting back to game screen
                    onlineGameViewModel.clearGame()
                    navController.navigate(Screen.Matchmaking.route) {
                        popUpTo(Screen.ModeSelection.route)
                    }
                },
                onBackToMenu = {
                    Timber.tag(TAG).d( "NAV: OnlineGameOver -> ModeSelection (onBackToMenu)")
                    navController.popBackStack(Screen.ModeSelection.route, inclusive = false)
                }
            )
        }

        composable(Screen.LocalGameOver.route) {
            Timber.tag(TAG).d( "NAV: Entering LocalGameOverScreen")
            val gameMode = localGameViewModel.uiState.value.gameMode
            val aiDifficulty = localGameViewModel.uiState.value.aiDifficulty
            LocalGameOverScreen(
                viewModel = localGameViewModel,
                gameMode = gameMode,
                aiDifficulty = aiDifficulty,
                onPlayAgain = {
                    Timber.tag(TAG).d( "NAV: LocalGameOver -> LocalGame (onPlayAgain)")
                    // 先清除状态，这样进入 LocalGame 时会开始新游戏
                    localGameViewModel.clearGame()
                    navController.navigate(Screen.LocalGame.createRoute(gameMode)) {
                        popUpTo(Screen.ModeSelection.route)
                    }
                },
                onBackToMenu = {
                    Timber.tag(TAG).d( "NAV: LocalGameOver -> ModeSelection (onBackToMenu)")
                    localGameViewModel.clearGame()
                    navController.popBackStack(Screen.ModeSelection.route, inclusive = false)
                }
            )
        }

        composable(Screen.Spectator.route) {
            Timber.tag(TAG).d( "NAV: Entering SpectatorScreen")
            SpectatorScreen(
                onExitSpectator = {
                    Timber.tag(TAG).d( "NAV: Spectator -> back (onExitSpectator)")
                    navController.popBackStack()
                }
            )
        }
    }
}

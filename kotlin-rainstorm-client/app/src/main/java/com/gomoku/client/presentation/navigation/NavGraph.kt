package com.gomoku.client.presentation.navigation

import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.gomoku.client.R
import com.gomoku.client.domain.model.AIDifficulty
import com.gomoku.client.presentation.ui.screens.game.GameScreen
import com.gomoku.client.presentation.ui.screens.game.GameOverScreen
import com.gomoku.client.presentation.ui.screens.game.LocalGameScreen
import com.gomoku.client.presentation.ui.screens.history.HistoryDetailScreen
import com.gomoku.client.presentation.ui.screens.history.HistoryScreen
import com.gomoku.client.presentation.ui.screens.home.AccountSettingsScreen
import com.gomoku.client.presentation.ui.screens.home.PrivacyScreen
import com.gomoku.client.presentation.ui.screens.matchmaking.MatchmakingScreen
import com.gomoku.client.presentation.ui.screens.mode.ModeSelectionScreen
import com.gomoku.client.presentation.ui.screens.profile.AboutScreen
import com.gomoku.client.presentation.ui.screens.spectator.SpectatorScreen
import com.gomoku.client.presentation.viewmodel.GameViewModel
import kotlinx.coroutines.delay
import kotlin.random.Random

@Composable
fun NavGraph(
    navController: NavHostController,
    viewModel: GameViewModel
) {
    NavHost(
        navController = navController,
        startDestination = Screen.Splash.route
    ) {
        composable(Screen.Splash.route) {
            SplashScreen(
                onSplashComplete = {
                    navController.navigate(Screen.ModeSelection.route) {
                        popUpTo(Screen.Splash.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.ModeSelection.route) {
            ModeSelectionScreen(
                onPlayVsAI = { selectedDifficulty ->
                    android.util.Log.d("NavGraph", "onPlayVsAI: selected difficulty=$selectedDifficulty")
                    viewModel.setGameMode(com.gomoku.client.domain.model.GameMode.LOCAL_AI)
                    viewModel.startLocalGame(
                        mode = com.gomoku.client.domain.model.GameMode.LOCAL_AI,
                        difficulty = selectedDifficulty
                    )
                    navController.navigate(Screen.LocalGame.route)
                },
                onPlayLocal = {
                    viewModel.setGameMode(com.gomoku.client.domain.model.GameMode.LOCAL_PVP)
                    viewModel.startLocalGame(mode = com.gomoku.client.domain.model.GameMode.LOCAL_PVP)
                    navController.navigate(Screen.LocalGame.route)
                },
                onPlayOnline = {
                    viewModel.setGameMode(com.gomoku.client.domain.model.GameMode.ONLINE)
                    navController.navigate(Screen.Matchmaking.route)
                },
                onAccountSettings = {
                    navController.navigate(Screen.AccountSettings.route)
                },
                onViewHistory = {
                    navController.navigate(Screen.History.route)
                }
            )
        }

        composable(Screen.History.route) {
            Log.d("NavGraph", "HistoryScreen opened")
            HistoryScreen(
                viewModel = viewModel,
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
            Log.d("NavGraph", "Current history list size: ${viewModel.gameHistory.value.size}")
            val historyItem = viewModel.gameHistory.value.find { it.id == historyId }
            if (historyItem != null) {
                Log.d("NavGraph", "Found historyItem: id=${historyItem.id}, boardState.size=${historyItem.boardState.size}")
                HistoryDetailScreen(
                    historyItem = historyItem,
                    onBack = {
                        Log.d("NavGraph", "HistoryDetailScreen onBack clicked")
                        navController.popBackStack()
                    }
                )
            } else {
                Log.e("NavGraph", "HistoryItem not found for id=$historyId")
            }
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
                onAbout = {
                    navController.navigate(Screen.About.route)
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

        composable(Screen.About.route) {
            AboutScreen(
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(Screen.Matchmaking.route) {
            MatchmakingScreen(
                viewModel = viewModel,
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
                viewModel = viewModel,
                onGameOver = {
                    navController.navigate(Screen.GameOver.route)
                },
                onBackToMenu = {
                    viewModel.clearGame()
                    navController.navigate(Screen.ModeSelection.route) {
                        popUpTo(Screen.ModeSelection.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.LocalGame.route) {
            LocalGameScreen(
                viewModel = viewModel,
                onGameOver = {
                    navController.navigate(Screen.GameOver.route)
                },
                onBackToMenu = {
                    viewModel.clearLocalGame()
                    navController.navigate(Screen.ModeSelection.route) {
                        popUpTo(Screen.ModeSelection.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.GameOver.route) {
            GameOverScreen(
                viewModel = viewModel,
                onPlayAgain = {
                    viewModel.clearGame()
                    viewModel.clearLocalGame()
                    navController.navigate(Screen.ModeSelection.route) {
                        popUpTo(Screen.ModeSelection.route)
                    }
                },
                onBackToMenu = {
                    viewModel.clearGame()
                    viewModel.clearLocalGame()
                    navController.navigate(Screen.ModeSelection.route) {
                        popUpTo(Screen.ModeSelection.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Spectator.route) {
            SpectatorScreen(
                viewModel = viewModel,
                onExitSpectator = {
                    viewModel.exitSpectatorMode()
                    navController.popBackStack()
                }
            )
        }
    }
}

@Composable
private fun SplashScreen(
    onSplashComplete: () -> Unit
) {
    val splashImages = listOf(
        R.drawable.splash_warm_cream_pos0,
        R.drawable.splash_warm_cream_pos_30,
        R.drawable.splash_warm_cream_pos_60,
        R.drawable.splash_warm_cream_pos_80,
        R.drawable.splash_warm_cream_pos_100,
        R.drawable.splash_soft_gray_pos0,
        R.drawable.splash_soft_gray_pos_30,
        R.drawable.splash_soft_gray_pos_60,
        R.drawable.splash_soft_gray_pos_80,
        R.drawable.splash_soft_gray_pos_100
    )

    val randomImage = splashImages[Random.nextInt(splashImages.size)]

    LaunchedEffect(Unit) {
        delay(800)
        onSplashComplete()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = randomImage),
            contentDescription = "Splash",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
    }
}

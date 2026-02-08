package com.gomoku.client.presentation.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import com.gomoku.client.ads.AdManager
import com.gomoku.client.presentation.ui.theme.GomokuClientTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlin.random.Random

private const val TAG = "SplashActivity"
private const val MIN_SPLASH_DELAY_MS = 2000L  // Increased to 2 seconds to allow ads to load

@SuppressLint("CustomSplashScreen")
@AndroidEntryPoint
class SplashActivity : ComponentActivity() {

    private val splashImages = listOf(
        com.gomoku.client.R.drawable.splash_warm_cream_pos0,
        com.gomoku.client.R.drawable.splash_warm_cream_pos_30,
        com.gomoku.client.R.drawable.splash_warm_cream_pos_60,
        com.gomoku.client.R.drawable.splash_warm_cream_pos_80,
        com.gomoku.client.R.drawable.splash_warm_cream_pos_100,
        com.gomoku.client.R.drawable.splash_soft_gray_pos0,
        com.gomoku.client.R.drawable.splash_soft_gray_pos_30,
        com.gomoku.client.R.drawable.splash_soft_gray_pos_60,
        com.gomoku.client.R.drawable.splash_soft_gray_pos_80,
        com.gomoku.client.R.drawable.splash_soft_gray_pos_100
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(TAG, "SplashActivity onCreate")

        setContent {
            GomokuClientTheme {
                val randomImage = splashImages[Random.nextInt(splashImages.size)]
                SimpleSplashScreen(
                    splashImage = randomImage,
                    onSplashFinished = {
                        Log.d(TAG, "onSplashFinished called")
                        // Try to show splash interstitial ad, otherwise proceed to main
                        if (AdManager.isSplashAdReady()) {
                            Log.d(TAG, "Showing splash interstitial ad")
                            AdManager.showSplashAd(
                                activity = this@SplashActivity,
                                onAdDismissed = {
                                    Log.d(TAG, "Splash ad dismissed, navigating to main")
                                    navigateToMain()
                                },
                                onAdFailed = {
                                    Log.d(TAG, "Splash ad failed to show, navigating to main")
                                    navigateToMain()
                                }
                            )
                        } else {
                            Log.d(TAG, "Splash ad not ready, navigating to main")
                            navigateToMain()
                        }
                    }
                )
            }
        }
    }

    private fun navigateToMain() {
        Log.d(TAG, "Navigating to main")
        try {
            val intent = Intent(this, MainActivity::class.java)
            Log.d(TAG, "Starting MainActivity")
            startActivity(intent)
            Log.d(TAG, "MainActivity started")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start MainActivity: ${e.message}")
        }
        finish()
    }
}

@Composable
private fun SimpleSplashScreen(
    splashImage: Int,
    onSplashFinished: () -> Unit
) {
    LaunchedEffect(Unit) {
        delay(MIN_SPLASH_DELAY_MS)
        onSplashFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = splashImage),
            contentDescription = "Splash",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
    }
}

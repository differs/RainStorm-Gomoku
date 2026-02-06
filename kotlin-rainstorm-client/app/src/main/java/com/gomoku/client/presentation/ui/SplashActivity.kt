package com.gomoku.client.presentation.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.gomoku.client.ads.AdManager
import com.gomoku.client.presentation.ui.theme.GomokuClientTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlin.random.Random

private const val TAG = "SplashActivity"
private const val MIN_SPLASH_DELAY_MS = 1000L

@SuppressLint("CustomSplashScreen")
@AndroidEntryPoint
class SplashActivity : ComponentActivity() {

    private val handler = Handler(Looper.getMainLooper())

    private val splashImages = listOf(
        com.gomoku.client.R.drawable.splash_neon_night_pos0,
        com.gomoku.client.R.drawable.splash_neon_night_pos_30,
        com.gomoku.client.R.drawable.splash_neon_night_pos_60,
        com.gomoku.client.R.drawable.splash_neon_night_pos_80,
        com.gomoku.client.R.drawable.splash_neon_night_pos_100,
        com.gomoku.client.R.drawable.splash_cosmic_purple_pos0,
        com.gomoku.client.R.drawable.splash_cosmic_purple_pos_30,
        com.gomoku.client.R.drawable.splash_cosmic_purple_pos_60,
        com.gomoku.client.R.drawable.splash_cosmic_purple_pos_80,
        com.gomoku.client.R.drawable.splash_cosmic_purple_pos_100,
        com.gomoku.client.R.drawable.splash_ocean_blue_pos0,
        com.gomoku.client.R.drawable.splash_ocean_blue_pos_30,
        com.gomoku.client.R.drawable.splash_ocean_blue_pos_60,
        com.gomoku.client.R.drawable.splash_ocean_blue_pos_80,
        com.gomoku.client.R.drawable.splash_ocean_blue_pos_100,
        com.gomoku.client.R.drawable.splash_forest_green_pos0,
        com.gomoku.client.R.drawable.splash_forest_green_pos_30,
        com.gomoku.client.R.drawable.splash_forest_green_pos_60,
        com.gomoku.client.R.drawable.splash_forest_green_pos_80,
        com.gomoku.client.R.drawable.splash_forest_green_pos_100,
        com.gomoku.client.R.drawable.splash_sunset_warm_pos0,
        com.gomoku.client.R.drawable.splash_sunset_warm_pos_30,
        com.gomoku.client.R.drawable.splash_sunset_warm_pos_60,
        com.gomoku.client.R.drawable.splash_sunset_warm_pos_80,
        com.gomoku.client.R.drawable.splash_sunset_warm_pos_100,
        com.gomoku.client.R.drawable.splash_warm_cream_pos0,
        com.gomoku.client.R.drawable.splash_warm_cream_pos_30,
        com.gomoku.client.R.drawable.splash_warm_cream_pos_60,
        com.gomoku.client.R.drawable.splash_warm_cream_pos_80,
        com.gomoku.client.R.drawable.splash_warm_cream_pos_100,
        com.gomoku.client.R.drawable.splash_soft_gray_pos0,
        com.gomoku.client.R.drawable.splash_soft_gray_pos_30,
        com.gomoku.client.R.drawable.splash_soft_gray_pos_60,
        com.gomoku.client.R.drawable.splash_soft_gray_pos_80,
        com.gomoku.client.R.drawable.splash_soft_gray_pos_100,
        com.gomoku.client.R.drawable.splash_aurora_borealis_pos0,
        com.gomoku.client.R.drawable.splash_aurora_borealis_pos_30,
        com.gomoku.client.R.drawable.splash_aurora_borealis_pos_60,
        com.gomoku.client.R.drawable.splash_aurora_borealis_pos_80,
        com.gomoku.client.R.drawable.splash_aurora_borealis_pos_100
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(TAG, "SplashActivity onCreate")

        // Ensure app open ad is loading (it should already be loading from Application)
        AdManager.loadAppOpenAd(this)

        setContent {
            GomokuClientTheme {
                val randomImage = splashImages[Random.nextInt(splashImages.size)]
                SplashScreen(
                    splashImage = randomImage,
                    onSplashFinished = {
                        Log.d(TAG, "onSplashFinished called")
                        navigateToMain()
                    }
                )
            }
        }
    }

    private fun navigateToMain() {
        Log.d(TAG, "Navigating to main")
        proceedToMain()
    }
    
    private fun proceedToMain() {
        Log.d(TAG, "proceedToMain called")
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

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
    }
}

@Composable
private fun SplashScreen(
    splashImage: Int,
    onSplashFinished: () -> Unit
) {
    LaunchedEffect(Unit) {
        delay(MIN_SPLASH_DELAY_MS)
        onSplashFinished()
    }

    Box(
        modifier = Modifier.fillMaxSize(),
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

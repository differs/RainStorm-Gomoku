package com.gomoku.client.presentation.ui.screens.splash

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.gomoku.client.R
import com.gomoku.client.presentation.ui.components.StarryBoardCanvas
import kotlinx.coroutines.delay
import kotlin.random.Random

@Composable
fun SplashScreen(
    onSplashComplete: () -> Unit
) {
    val useDynamicAnimation = remember { Random.nextFloat() < 0.1f }

    LaunchedEffect(Unit) {
        delay(1500)
        onSplashComplete()
    }

    if (useDynamicAnimation) {
        DynamicSplashContent()
    } else {
        StaticSplashContent()
    }
}

@Composable
private fun DynamicSplashContent() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1a1a2e))
    ) {
        StarryBoardCanvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 30.dp)
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 80.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "五子棋：暴风雨",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Medium
                ),
                color = Color.White.copy(alpha = 0.9f),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.gomoku_rainstorm),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
private fun StaticSplashContent() {
    val backgroundImages = listOf(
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

    val randomImage = remember { backgroundImages.random() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = randomImage),
            contentDescription = "Splash Background",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "五子棋：暴风雨",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = Color(0xFFEA580C),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Gomoku: RainStorm",
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFFD97706),
                textAlign = TextAlign.Center
            )
        }
    }
}

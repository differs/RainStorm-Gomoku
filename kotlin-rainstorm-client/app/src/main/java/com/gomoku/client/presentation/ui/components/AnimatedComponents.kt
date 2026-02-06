package com.gomoku.client.presentation.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun StarryBoardCanvas(
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "board")

    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(20000, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    val stoneColors = List(6) {
        var color by remember { mutableStateOf(generateRandomColor()) }
        LaunchedEffect(Unit) {
            while (true) {
                delay(800)
                color = generateRandomColor()
            }
        }
        color
    }

    val glowRadius by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowRadius"
    )

    Canvas(modifier = modifier) {
        val centerX = this.size.width / 2
        val centerY = this.size.height / 2
        val canvasSize = minOf(this.size.width, this.size.height)
        val circleRadius = canvasSize * 0.4f
        val stoneRadius = canvasSize * 0.06f
        val glowMultiplier = 1f + glowRadius * 0.3f

        for (i in 0 until 6) {
            val angleDeg = rotationAngle + i * 60f
            val angleRad = Math.toRadians(angleDeg.toDouble())
            val x = centerX + circleRadius * cos(angleRad).toFloat()
            val y = centerY + circleRadius * sin(angleRad).toFloat()
            val color = stoneColors[i]

            drawCircle(
                color = color.copy(alpha = 0.3f),
                radius = stoneRadius * glowMultiplier,
                center = Offset(x, y)
            )

            drawCircle(
                color = color.copy(alpha = 0.9f),
                radius = stoneRadius,
                center = Offset(x, y)
            )

            drawCircle(
                color = Color.White.copy(alpha = 0.4f),
                radius = stoneRadius * 0.3f,
                center = Offset(x - stoneRadius * 0.2f, y - stoneRadius * 0.2f)
            )
        }
    }
}

private fun generateRandomColor(): Color {
    return Color.hsl(
        hue = Random.nextFloat() * 360f,
        saturation = 0.6f + Random.nextFloat() * 0.3f,
        lightness = 0.5f + Random.nextFloat() * 0.2f
    )
}

@Composable
fun StarryBackground(
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "stars")

    val starOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 100f,
        animationSpec = infiniteRepeatable(
            animation = tween(5000),
            repeatMode = RepeatMode.Restart
        ),
        label = "starOffset"
    )

    val twinkleAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "twinkleAlpha"
    )

    val starPositions = remember { List(80) { Pair(Random.nextFloat(), Random.nextFloat()) } }
    val starSpeeds = remember { List(80) { 0.5f + Random.nextFloat() * 1.5f } }
    val starPhases = remember { List(80) { Random.nextFloat() * 360f } }

    Canvas(modifier = modifier) {
        val canvasHeight = size.height
        val canvasWidth = size.width
        val offset = starOffset
        val twinkle = twinkleAlpha

        for (i in 0 until 80) {
            val pos = starPositions[i]
            val speed = starSpeeds[i]
            val phase = starPhases[i]
            val baseX = pos.first * canvasWidth
            val baseY = pos.second * canvasHeight
            val radius = ((i % 4) + 1).toFloat()

            var y = baseY - offset * speed
            while (y < 0) y = y + canvasHeight
            while (y > canvasHeight) y = y - canvasHeight

            val twinkleEffect = (kotlin.math.sin(Math.toRadians((twinkle * 360 + phase).toDouble())).toFloat() + 1f) / 2f
            val alpha = twinkleEffect * twinkle * (0.5f + (i % 5) * 0.1f)
            drawCircle(
                color = Color.White.copy(alpha = alpha),
                radius = radius,
                center = Offset(baseX, y)
            )
        }
    }
}

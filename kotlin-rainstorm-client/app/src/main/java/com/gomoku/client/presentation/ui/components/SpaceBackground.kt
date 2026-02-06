package com.gomoku.client.presentation.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.random.Random
import com.gomoku.client.presentation.ui.theme.*
import kotlin.math.cos
import kotlin.math.sin

data class Star(
    val x: Float,
    val y: Float,
    val size: Float,
    val twinkleSpeed: Float,
    val twinkleOffset: Float
)

data class Meteor(
    val id: Int,
    val startX: Float,
    val startY: Float,
    val speed: Float,
    val angle: Float,
    val length: Float,
    val color: Color,
    var currentX: Float,
    var currentY: Float,
    var alpha: Float
)

@Composable
fun SpaceBackground(
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "space")
    val elapsedTime by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(10000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "elapsed"
    )

    // Generate stars
    var stars by remember { mutableStateOf(generateStars(150)) }

    // Meteors
    var meteors by remember { mutableStateOf(listOf<Meteor>()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(2000 + Random.nextLong(1000, 3000))
            if (meteors.size < 3) {
                meteors = meteors + createMeteor()
            }
        }
    }

    Box(
        modifier = modifier
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0D0D1A),
                        Color(0xFF1A1A2E),
                        Color(0xFF0D0D1A)
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Draw stars
            stars.forEach { star ->
                val twinkle = sin((elapsedTime * star.twinkleSpeed + star.twinkleOffset) * 2f).toFloat()
                val alpha = ((twinkle + 1f) / 2f * 0.3f + 0.7f).coerceIn(0.3f, 1f)
                drawCircle(
                    color = Color.White.copy(alpha = alpha),
                    radius = star.size,
                    center = Offset(star.x * size.width, star.y * size.height)
                )
            }

            // Draw and update meteors
            meteors.forEachIndexed { index, meteor ->
                drawMeteor(this, meteor)

                // Update meteor position
                val newX = meteor.currentX + cos(meteor.angle.toDouble()).toFloat() * meteor.speed * 2f
                val newY = meteor.currentY + sin(meteor.angle.toDouble()).toFloat() * meteor.speed * 2f

                meteors = meteors.toMutableList().apply {
                    this[index] = meteor.copy(
                        currentX = newX,
                        currentY = newY,
                        alpha = meteor.alpha * 0.98f
                    )
                }.filter { it.alpha > 0.1f }.toMutableList()
            }
        }
    }
}

private fun generateStars(count: Int): List<Star> {
    return List(count) {
        Star(
            x = Random.nextFloat(),
            y = Random.nextFloat(),
            size = Random.nextFloat() * 2f + 0.5f,
            twinkleSpeed = Random.nextFloat() * 2f + 0.5f,
            twinkleOffset = Random.nextFloat() * 10f
        )
    }
}

private fun createMeteor(): Meteor {
    val angle = Math.toRadians(-45.0 + Random.nextDouble(-15.0, 15.0))
    return Meteor(
        id = Random.nextInt(),
        startX = Random.nextFloat() * 1.5f + 0.5f,
        startY = Random.nextFloat() * 0.3f,
        speed = Random.nextFloat() * 0.01f + 0.008f,
        angle = angle.toFloat(),
        length = Random.nextFloat() * 0.15f + 0.1f,
        color = listOf(
            Color(0xFF7C4DFF),
            Color(0xFFB388FF),
            Color(0xFFFF4081),
            Color(0xFF00E5FF)
        ).random(),
        currentX = Random.nextFloat() * 1.5f + 0.5f,
        currentY = Random.nextFloat() * 0.3f,
        alpha = 1f
    )
}

private fun DrawScope.drawMeteor(drawScope: DrawScope, meteor: Meteor) {
    val tailLength = meteor.length * drawScope.size.width
    val endX = meteor.currentX - cos(meteor.angle.toDouble()).toFloat() * tailLength
    val endY = meteor.currentY - sin(meteor.angle.toDouble()).toFloat() * tailLength

    drawScope.drawLine(
        color = meteor.color.copy(alpha = meteor.alpha),
        start = Offset(meteor.currentX * drawScope.size.width, meteor.currentY * drawScope.size.height),
        end = Offset(endX * drawScope.size.width, endY * drawScope.size.height),
        strokeWidth = 2f
    )

    // Meteor head glow
    drawScope.drawCircle(
        color = meteor.color.copy(alpha = meteor.alpha * 0.8f),
        radius = 4f,
        center = Offset(meteor.currentX * drawScope.size.width, meteor.currentY * drawScope.size.height)
    )
}

@Composable
fun StarryBoardBackground(
    theme: com.gomoku.client.presentation.ui.theme.AppTheme,
    modifier: Modifier = Modifier
) {
    if (theme == com.gomoku.client.presentation.ui.theme.AppTheme.SPACE) {
        SpaceBackground(modifier = modifier)
    } else {
        Box(
            modifier = modifier.background(getBoardBackground(theme))
        )
    }
}

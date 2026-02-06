package com.gomoku.client.presentation.ui.screens.profile

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.gomoku.client.R
import com.gomoku.client.presentation.ui.components.StarryBackground
import com.gomoku.client.presentation.ui.components.StarryBoardCanvas

@Composable
fun AboutScreen(
    onNavigateBack: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "bg")

    val bgHue by infiniteTransition.animateFloat(
        initialValue = 230f,
        targetValue = 260f,
        animationSpec = infiniteRepeatable(
            animation = tween(10000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bgHue"
    )

    // 整体向上移动动画（2/5屏幕高度）
    val verticalOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 0.375f,
        animationSpec = infiniteRepeatable(
            animation = tween(8000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "verticalOffset"
    )

    val currentHue = bgHue
    val currentOffset = verticalOffset

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.hsl(currentHue, 0.3f, 0.1f))
    ) {
        // 动态星空背景
        StarryBackground(modifier = Modifier.fillMaxSize())

        // 渐变叠加
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.hsl(currentHue, 0.3f, 0.15f).copy(alpha = 0.3f),
                            Color.hsl(currentHue + 20f, 0.4f, 0.1f).copy(alpha = 0.3f),
                            Color.hsl(currentHue - 10f, 0.5f, 0.05f).copy(alpha = 0.3f)
                        )
                    )
                )
        )

        // 整体向上移动的容器
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = (if (currentOffset > 0) currentOffset * 300 else 0f).dp)
        ) {
            // 6颗旋转棋子
            StarryBoardCanvas(
                modifier = Modifier
                    .size(320.dp)
                    .align(Alignment.TopCenter)
                    .padding(top = 30.dp)
            )

            // 金字塔文字（带金色光芒）
            GlowingPyramidLogo(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 200.dp)
            )
        }

        // 底部信息
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 80.dp, start = 24.dp, end = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Medium
                ),
                color = Color.White.copy(alpha = 0.8f),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.version_format, "1.0.0"),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.6f)
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = stringResource(R.string.about_description),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.5f),
                textAlign = TextAlign.Center,
                lineHeight = 20.sp
            )

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = stringResource(R.string.copyright, 2026),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.4f),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun GlowingPyramidLogo(modifier: Modifier = Modifier) {
    val goldGlow = Color(0xFFFFD700)
    val goldGlow2 = Color(0xFFFFE066)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = ".",
            color = Color(0xFF8B5CF6),
            style = MaterialTheme.typography.headlineLarge.copy(
                fontWeight = FontWeight.Bold,
                shadow = Shadow(
                    color = goldGlow,
                    offset = androidx.compose.ui.geometry.Offset(0f, 0f),
                    blurRadius = 20f
                )
            )
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "we",
            color = Color(0xFFEA580C),
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold,
                shadow = Shadow(
                    color = goldGlow,
                    offset = androidx.compose.ui.geometry.Offset(0f, 0f),
                    blurRadius = 20f
                )
            )
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "org",
            color = Color(0xFF7C3AED),
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold,
                shadow = Shadow(
                    color = goldGlow,
                    offset = androidx.compose.ui.geometry.Offset(0f, 0f),
                    blurRadius = 20f
                )
            )
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "devs",
            color = Color(0xFF6366F1),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Bold,
                shadow = Shadow(
                    color = goldGlow,
                    offset = androidx.compose.ui.geometry.Offset(0f, 0f),
                    blurRadius = 20f
                )
            )
        )
    }
}

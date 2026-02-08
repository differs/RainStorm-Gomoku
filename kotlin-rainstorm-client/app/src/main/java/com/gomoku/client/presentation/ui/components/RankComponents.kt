package com.gomoku.client.presentation.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Rank color system — each rank tier has a distinct color palette.
 */
object RankColors {
    // Rank 1: Beginner — Gray
    val beginnerPrimary = Color(0xFF9E9E9E)
    val beginnerGradientStart = Color(0xFF757575)
    val beginnerGradientEnd = Color(0xFFBDBDBD)

    // Rank 2: Novice — Bronze
    val novicePrimary = Color(0xFFCD7F32)
    val noviceGradientStart = Color(0xFFB87333)
    val noviceGradientEnd = Color(0xFFDDA15E)

    // Rank 3: Apprentice — Silver
    val apprenticePrimary = Color(0xFFC0C0C0)
    val apprenticeGradientStart = Color(0xFF808080)
    val apprenticeGradientEnd = Color(0xFFE0E0E0)

    // Rank 4: Journeyman — Blue
    val journeymanPrimary = Color(0xFF42A5F5)
    val journeymanGradientStart = Color(0xFF1976D2)
    val journeymanGradientEnd = Color(0xFF90CAF9)

    // Rank 5: Expert — Purple
    val expertPrimary = Color(0xFFAB47BC)
    val expertGradientStart = Color(0xFF7B1FA2)
    val expertGradientEnd = Color(0xFFCE93D8)

    // Rank 6: Master — Red
    val masterPrimary = Color(0xFFEF5350)
    val masterGradientStart = Color(0xFFD32F2F)
    val masterGradientEnd = Color(0xFFEF9A9A)

    // Rank 7: Grandmaster — Gold
    val grandmasterPrimary = Color(0xFFFFD700)
    val grandmasterGradientStart = Color(0xFFFF8F00)
    val grandmasterGradientEnd = Color(0xFFFFE082)

    // Rank 8: Champion — Emerald
    val championPrimary = Color(0xFF00E676)
    val championGradientStart = Color(0xFF00C853)
    val championGradientEnd = Color(0xFF69F0AE)

    // Rank 9: Legend — Diamond / Iridescent
    val legendPrimary = Color(0xFF00E5FF)
    val legendGradientStart = Color(0xFF7C4DFF)
    val legendGradientEnd = Color(0xFF00E5FF)

    fun getPrimaryColor(rankName: String): Color = when (rankName.lowercase()) {
        "beginner" -> beginnerPrimary
        "novice" -> novicePrimary
        "apprentice" -> apprenticePrimary
        "journeyman" -> journeymanPrimary
        "expert" -> expertPrimary
        "master" -> masterPrimary
        "grandmaster" -> grandmasterPrimary
        "champion" -> championPrimary
        "legend" -> legendPrimary
        else -> beginnerPrimary
    }

    fun getGradient(rankName: String): Brush {
        val (start, end) = when (rankName.lowercase()) {
            "beginner" -> beginnerGradientStart to beginnerGradientEnd
            "novice" -> noviceGradientStart to noviceGradientEnd
            "apprentice" -> apprenticeGradientStart to apprenticeGradientEnd
            "journeyman" -> journeymanGradientStart to journeymanGradientEnd
            "expert" -> expertGradientStart to expertGradientEnd
            "master" -> masterGradientStart to masterGradientEnd
            "grandmaster" -> grandmasterGradientStart to grandmasterGradientEnd
            "champion" -> championGradientStart to championGradientEnd
            "legend" -> legendGradientStart to legendGradientEnd
            else -> beginnerGradientStart to beginnerGradientEnd
        }
        return Brush.linearGradient(listOf(start, end))
    }

    fun getRankIcon(rankName: String): String = when (rankName.lowercase()) {
        "beginner" -> "⬡"
        "novice" -> "◆"
        "apprentice" -> "✦"
        "journeyman" -> "★"
        "expert" -> "⚔"
        "master" -> "♛"
        "grandmaster" -> "⚜"
        "champion" -> "♚"
        "legend" -> "✧"
        else -> "⬡"
    }

    fun getRankTier(rankName: String): Int = when (rankName.lowercase()) {
        "beginner" -> 1
        "novice" -> 2
        "apprentice" -> 3
        "journeyman" -> 4
        "expert" -> 5
        "master" -> 6
        "grandmaster" -> 7
        "champion" -> 8
        "legend" -> 9
        else -> 1
    }
}

/**
 * Rank thresholds for progress bar calculation
 */
private val RANK_THRESHOLDS = listOf(0, 1000, 1200, 1400, 1600, 1800, 2000, 2200, 2400)

fun calculateRankProgressFromElo(elo: Int, rankName: String): Float {
    val tier = RankColors.getRankTier(rankName)
    if (tier >= RANK_THRESHOLDS.size) return 1f
    val currentMin = RANK_THRESHOLDS.getOrElse(tier - 1) { 0 }
    val nextMin = RANK_THRESHOLDS.getOrElse(tier) { currentMin + 200 }
    if (nextMin <= currentMin) return 1f
    return ((elo - currentMin).toFloat() / (nextMin - currentMin)).coerceIn(0f, 1f)
}

fun getNextRankElo(rankName: String): Int {
    val tier = RankColors.getRankTier(rankName)
    return RANK_THRESHOLDS.getOrElse(tier) { 2600 }
}

/**
 * Animated circular rank badge with icon
 */
@Composable
fun RankBadge(
    rankName: String,
    size: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    val color = RankColors.getPrimaryColor(rankName)
    val icon = RankColors.getRankIcon(rankName)
    val tier = RankColors.getRankTier(rankName)

    // Subtle pulsing glow for high ranks
    val infiniteTransition = rememberInfiniteTransition(label = "rankGlow")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = if (tier >= 7) 0.3f else 0f,
        targetValue = if (tier >= 7) 0.7f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = EaseInOutCubic),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowAlpha"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        // Outer glow ring for high ranks
        if (tier >= 7) {
            Canvas(modifier = Modifier.size(size)) {
                drawCircle(
                    color = color.copy(alpha = glowAlpha),
                    radius = this.size.minDimension / 2,
                    style = Stroke(width = 3.dp.toPx())
                )
            }
        }

        // Main badge circle
        Box(
            modifier = Modifier
                .size(size - 8.dp)
                .clip(CircleShape)
                .background(
                    brush = RankColors.getGradient(rankName)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = icon,
                fontSize = (size.value * 0.4f).sp,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Rank progress bar with gradient fill
 */
@Composable
fun RankProgressBar(
    elo: Int,
    rankName: String,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
    showLabel: Boolean = true
) {
    val progress = calculateRankProgressFromElo(elo, rankName)
    val rankColor = RankColors.getPrimaryColor(rankName)
    val nextElo = getNextRankElo(rankName)

    Column(modifier = modifier) {
        if (showLabel) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "$elo",
                    style = MaterialTheme.typography.labelSmall,
                    color = rankColor,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$nextElo",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .clip(RoundedCornerShape(height / 2))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction = progress)
                    .clip(RoundedCornerShape(height / 2))
                    .background(brush = RankColors.getGradient(rankName))
            )
        }
    }
}

/**
 * Compact stat pill for inline display (e.g., "🏆 42W")
 */
@Composable
fun StatPill(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.15f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                fontSize = 12.sp
            )
            Text(
                text = value,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = color
            )
        }
    }
}

package com.gomoku.client.presentation.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// ============ 经典主题 - 纯白玻璃风 ============
private val ClassicColorScheme = lightColorScheme(
    primary = Color(0xFFFFF8E1),      // 乳白色 - 用于图标背景
    onPrimary = Color.Black,
    primaryContainer = Color(0xFFE8E0D0), // 稍深的乳白 - 用于选中状态
    onPrimaryContainer = Color.Black,
    secondary = Color(0xFFFFF8E1),      // 乳白色 - 用于次要图标
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFFE8E0D0),
    onSecondaryContainer = Color.Black,
    background = Color(0xFFFFFFFF),     // 纯白背景
    onBackground = Color.Black,          // 黑色文字
    surface = Color(0xFFFFFFFF),        // 纯白表面
    onSurface = Color.Black,             // 黑色文字
    surfaceVariant = Color(0xFFFAFAFA), // 极浅灰 - 用于卡片/弹窗，与背景形成微妙对比
    onSurfaceVariant = Color.Black.copy(alpha = 0.7f), // 黑色次要文字
    error = Color(0xFFE53E3E),
    onError = Color.White
)

// ============ 霓虹主题 (高对比度) ============
private val NeonColorScheme = darkColorScheme(
    primary = NeonPrimary,
    onPrimary = Color.Black,
    primaryContainer = NeonPrimaryDark,
    onPrimaryContainer = NeonPrimary,
    secondary = NeonSecondary,
    onSecondary = Color.Black,
    secondaryContainer = NeonSecondary,
    onSecondaryContainer = Color.White,
    background = NeonBackground,
    onBackground = Color.White,
    surface = NeonSurface,
    onSurface = Color.White,
    surfaceVariant = Color(0xFF2A2A4A),
    onSurfaceVariant = NeonPrimary,
    error = Color(0xFFFF5252),
    onError = Color.White
)

// ============ 热带主题 ============
private val TropicalLightColorScheme = lightColorScheme(
    primary = TropicalPrimary,
    onPrimary = OnPrimary,
    primaryContainer = TropicalPrimaryLight,
    onPrimaryContainer = Color.Black,
    secondary = TropicalSecondary,
    onSecondary = OnSecondary,
    secondaryContainer = Color(0xFFB9F6CA),
    onSecondaryContainer = Color(0xFF1B5E20),
    background = TropicalBackground,
    onBackground = Color(0xFF3E2723),
    surface = TropicalSurface,
    onSurface = Color(0xFF3E2723),
    surfaceVariant = Color(0xFFFFF9C4),
    onSurfaceVariant = Color(0xFF5D4037),
    error = Error,
    onError = OnError
)

private val TropicalDarkColorScheme = darkColorScheme(
    primary = TropicalPrimaryLight,
    onPrimary = Color.Black,
    primaryContainer = TropicalPrimaryDark,
    onPrimaryContainer = Color.White,
    secondary = TropicalSecondary,
    onSecondary = Color.Black,
    secondaryContainer = TropicalSecondary,
    onSecondaryContainer = Color.White,
    background = Color(0xFF1A1A1A),
    onBackground = Color.White,
    surface = Color(0xFF2D2D2D),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF3E2723),
    onSurfaceVariant = TropicalPrimaryLight,
    error = Error,
    onError = OnError
)

// ============ 星空主题 ============
private val SpaceColorScheme = darkColorScheme(
    primary = SpacePrimary,
    onPrimary = Color.White,
    primaryContainer = SpacePrimaryDark,
    onPrimaryContainer = SpacePrimaryLight,
    secondary = SpaceSecondary,
    onSecondary = Color.White,
    secondaryContainer = SpaceSecondary,
    onSecondaryContainer = Color.White,
    background = SpaceBackground,  // 浅黑
    onBackground = Color.White,
    surface = SpaceSurface,        // 浅黑
    onSurface = Color.White,
    surfaceVariant = Color(0xFF2A2A4A),
    onSurfaceVariant = SpacePrimaryLight,
    error = Color(0xFFFF5252),
    onError = Color.White
)

// ============ 糖果主题 ============
private val CandyLightColorScheme = lightColorScheme(
    primary = CandyPrimary,
    onPrimary = OnPrimary,
    primaryContainer = CandyPrimaryLight,
    onPrimaryContainer = Color.White,
    secondary = CandySecondary,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFFB2EBF2),
    onSecondaryContainer = Color(0xFF006064),
    background = CandyBackground,
    onBackground = Color(0xFF3E2723),
    surface = CandySurface,
    onSurface = Color(0xFF3E2723),
    surfaceVariant = Color(0xFFFFCDD2),
    onSurfaceVariant = Color(0xFF880E4F),
    error = Error,
    onError = OnError
)

private val CandyDarkColorScheme = darkColorScheme(
    primary = CandyPrimaryLight,
    onPrimary = Color.Black,
    primaryContainer = CandyPrimaryDark,
    onPrimaryContainer = Color.White,
    secondary = CandySecondary,
    onSecondary = Color.Black,
    secondaryContainer = CandySecondary,
    onSecondaryContainer = Color.White,
    background = Color(0xFF1A1A1A),
    onBackground = Color.White,
    surface = Color(0xFF2D2D2D),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF880E4F),
    onSurfaceVariant = CandyPrimary,
    error = Error,
    onError = OnError
)

// ============ 森林主题 ============
private val ForestLightColorScheme = lightColorScheme(
    primary = ForestPrimary,
    onPrimary = OnPrimary,
    primaryContainer = ForestPrimaryLight,
    onPrimaryContainer = Color.White,
    secondary = ForestSecondary,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFFFFE0B2),
    onSecondaryContainer = Color(0xFFE65100),
    background = ForestBackground,
    onBackground = Color(0xFF1B5E20),
    surface = ForestSurface,
    onSurface = Color(0xFF1B5E20),
    surfaceVariant = Color(0xFFC8E6C9),
    onSurfaceVariant = Color(0xFF2E7D32),
    error = Error,
    onError = OnError
)

private val ForestDarkColorScheme = darkColorScheme(
    primary = ForestPrimaryLight,
    onPrimary = Color.Black,
    primaryContainer = ForestPrimaryDark,
    onPrimaryContainer = Color.White,
    secondary = ForestSecondary,
    onSecondary = Color.Black,
    secondaryContainer = ForestSecondary,
    onSecondaryContainer = Color.White,
    background = Color(0xFF1A1A1A),
    onBackground = Color.White,
    surface = Color(0xFF2D2D2D),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1B5E20),
    onSurfaceVariant = ForestPrimaryLight,
    error = Error,
    onError = OnError
)

// ============ 商务蓝主题 (高对比度) ============
// 平均对比度得分: 5.06/10.00 - 所有关键组合都达到 AA 标准
private val ProfessionalColorScheme = lightColorScheme(
    primary = ProfessionalPrimary,
    onPrimary = ProfessionalOnPrimary,
    primaryContainer = ProfessionalPrimaryContainer,
    onPrimaryContainer = ProfessionalOnPrimaryContainer,
    secondary = ProfessionalSecondary,
    onSecondary = ProfessionalOnSecondary,
    secondaryContainer = ProfessionalSecondaryContainer,
    onSecondaryContainer = ProfessionalOnSecondaryContainer,
    tertiary = ProfessionalTertiary,
    onTertiary = ProfessionalOnTertiary,
    tertiaryContainer = ProfessionalTertiaryContainer,
    onTertiaryContainer = ProfessionalOnTertiaryContainer,
    background = ProfessionalBackground,
    onBackground = ProfessionalOnBackground,
    surface = ProfessionalSurface,
    onSurface = ProfessionalOnSurface,
    surfaceVariant = ProfessionalSurfaceVariant,
    onSurfaceVariant = ProfessionalOnSurfaceVariant,
    error = ProfessionalError,
    onError = ProfessionalOnError,
    errorContainer = ProfessionalErrorContainer,
    onErrorContainer = ProfessionalOnErrorContainer
)

// ============ 默认暗色主题 ============
private val DefaultDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = Color.Black,
    primaryContainer = DarkPrimaryDark,
    onPrimaryContainer = Color.White,
    secondary = ClassicSecondary,
    onSecondary = OnSecondary,
    secondaryContainer = ClassicSecondary,
    onSecondaryContainer = Color.White,
    background = DarkBackground,
    onBackground = Color.White,
    surface = DarkSurface,
    onSurface = Color.White,
    surfaceVariant = Color(0xFF2D2D2D),
    onSurfaceVariant = Color.White,
    error = Error,
    onError = OnError
)

// ============ 落日主题 ============
private val SunsetColorScheme = lightColorScheme(
    primary = Color(0xFFFF6B6B),
    onPrimary = OnPrimary,
    primaryContainer = Color(0xFFFF8A80),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFF4ECDC4),
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFFB2EBF2),
    onSecondaryContainer = Color(0xFF006064),
    background = SunsetBoardBg,
    onBackground = Color(0xFF5D4037),
    surface = Color.White,
    onSurface = Color(0xFF5D4037),
    surfaceVariant = Color(0xFFFFE0B2),
    onSurfaceVariant = Color(0xFF8D6E63),
    error = Error,
    onError = OnError
)

// ============ 海洋主题 ============
private val OceanColorScheme = lightColorScheme(
    primary = OceanPrimary,
    onPrimary = OnPrimary,
    primaryContainer = OceanPrimaryLight,
    onPrimaryContainer = Color.White,
    secondary = OceanSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFB2EBF2),
    onSecondaryContainer = Color(0xFF006064),
    background = OceanBackgroundGradientEnd,
    onBackground = Color.White,
    surface = OceanSurface,
    onSurface = Color(0xFF006064),
    surfaceVariant = Color(0xFFE0F7FA),
    onSurfaceVariant = Color(0xFF00838F),
    error = Error,
    onError = OnError
)

// ============ 樱花主题 ============
private val SakuraColorScheme = lightColorScheme(
    primary = Color(0xFFFF69B4),
    onPrimary = OnPrimary,
    primaryContainer = Color(0xFFFFB7C5),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFFFB7C5),
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFFFFE4E1),
    onSecondaryContainer = Color(0xFF880E4F),
    background = SakuraBoardBg,
    onBackground = Color(0xFF880E4F),
    surface = Color.White,
    onSurface = Color(0xFF880E4F),
    surfaceVariant = Color(0xFFFFF0F5),
    onSurfaceVariant = Color(0xFFC2185B),
    error = Error,
    onError = OnError
)

// ============ 黑白主题 ============
private val MonoColorScheme = darkColorScheme(
    primary = Color(0xFF808080),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF4D4D4D),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFBDBDBD),
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF616161),
    onSecondaryContainer = Color.White,
    background = Color(0xFF1A1A1A),
    onBackground = Color.White,
    surface = Color(0xFF2D2D2D),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF3D3D3D),
    onSurfaceVariant = Color(0xFFBDBDBD),
    error = Color(0xFFEF5350),
    onError = Color.White
)

@Composable
fun GomokuClientTheme(
    theme: AppTheme = AppTheme.CLASSIC,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = when (theme) {
        AppTheme.CLASSIC -> ClassicColorScheme
        AppTheme.NEON -> NeonColorScheme
        AppTheme.TROPICAL -> if (darkTheme) TropicalDarkColorScheme else TropicalLightColorScheme
        AppTheme.SPACE -> SpaceColorScheme
        AppTheme.CANDY -> if (darkTheme) CandyDarkColorScheme else CandyLightColorScheme
        AppTheme.FOREST -> if (darkTheme) ForestDarkColorScheme else ForestLightColorScheme
        AppTheme.SUNSET -> SunsetColorScheme
        AppTheme.OCEAN -> OceanColorScheme
        AppTheme.SAKURA -> SakuraColorScheme
        AppTheme.MONOCHROME -> MonoColorScheme
        AppTheme.PROFESSIONAL -> ProfessionalColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

// 获取棋盘背景色
fun getBoardBackground(theme: AppTheme): Color {
    return when (theme) {
        AppTheme.CLASSIC -> ClassicBoardBg
        AppTheme.NEON -> NeonBoardBg
        AppTheme.TROPICAL -> TropicalBoardBg
        AppTheme.SPACE -> SpaceBoardBg
        AppTheme.CANDY -> CandyBoardBg
        AppTheme.FOREST -> ForestBoardBg
        AppTheme.SUNSET -> SunsetBoardBg
        AppTheme.OCEAN -> OceanBoardBgGradientEnd  // 渐变使用 end color 作为 fallback
        AppTheme.SAKURA -> SakuraBoardBg
        AppTheme.MONOCHROME -> MonoBoardBg
        AppTheme.PROFESSIONAL -> Color(0xFFF5F5F5)  // 商务蓝使用浅灰背景
    }
}

// 获取棋盘背景渐变刷子 (用于支持渐变的主题)
fun getBoardBackgroundBrush(theme: AppTheme): Brush? {
    return when (theme) {
        AppTheme.OCEAN -> Brush.verticalGradient(
            colors = listOf(OceanBoardBgGradientStart, OceanBoardBgGradientEnd)
        )
        else -> null
    }
}

// 获取棋盘线条颜色
fun getBoardLineColor(theme: AppTheme): Color {
    return when (theme) {
        AppTheme.CLASSIC -> ClassicBoardLine
        AppTheme.NEON -> NeonBoardLine
        AppTheme.TROPICAL -> TropicalBoardLine
        AppTheme.SPACE -> SpaceBoardLine
        AppTheme.CANDY -> CandyBoardLine
        AppTheme.FOREST -> ForestBoardLine
        AppTheme.SUNSET -> SunsetBoardLine
        AppTheme.OCEAN -> OceanBoardLine
        AppTheme.SAKURA -> SakuraBoardLine
        AppTheme.MONOCHROME -> MonoBoardLine
        AppTheme.PROFESSIONAL -> Color(0xFF1565C0)  // 商务蓝线条
    }
}

// 获取棋子颜色
fun getStoneColors(theme: AppTheme): Pair<Color, Color> {
    return when (theme) {
        AppTheme.CLASSIC -> Pair(ClassicStoneBlackNew, ClassicStoneWhiteNew)
        AppTheme.NEON -> Pair(NeonStoneBlackNew, NeonStoneWhiteNew)
        AppTheme.TROPICAL -> Pair(TropicalStoneBlackNew, TropicalStoneWhiteNew)
        AppTheme.SPACE -> Pair(SpaceStoneBlackNew, SpaceStoneWhiteNew)
        AppTheme.CANDY -> Pair(CandyStoneBlackNew, CandyStoneWhiteNew)
        AppTheme.FOREST -> Pair(ForestStoneBlackNew, ForestStoneWhiteNew)
        AppTheme.SUNSET -> Pair(SunsetStoneBlackNew, SunsetStoneWhiteNew)
        AppTheme.OCEAN -> Pair(OceanStoneBlackNew, OceanStoneWhiteNew)
        AppTheme.SAKURA -> Pair(SakuraStoneBlackNew, SakuraStoneWhiteNew)
        AppTheme.MONOCHROME -> Pair(MonoStoneBlackNew, MonoStoneWhiteNew)
        AppTheme.PROFESSIONAL -> Pair(ClassicStoneBlackNew, ClassicStoneWhiteNew)  // 商务蓝使用经典棋子
    }
}

// 获取棋子边框颜色
fun getStoneBorderColor(theme: AppTheme): Color {
    return when (theme) {
        AppTheme.CLASSIC -> Color(0xFF333333)
        AppTheme.NEON -> Color(0xFF333333)
        AppTheme.TROPICAL -> Color(0xFF333333)
        AppTheme.SPACE -> Color(0xFF444444)
        AppTheme.CANDY -> Color(0xFF333333)
        AppTheme.FOREST -> Color(0xFF333333)
        AppTheme.SUNSET -> Color(0xFF333333)
        AppTheme.OCEAN -> Color(0xFF333333)
        AppTheme.SAKURA -> Color(0xFF333333)
        AppTheme.MONOCHROME -> Color(0xFF444444)
        AppTheme.PROFESSIONAL -> Color(0xFF333333)
    }
}

// 获取星位点颜色
fun getStarPointColor(theme: AppTheme): Color {
    return when (theme) {
        AppTheme.CLASSIC -> ClassicOnSurface
        AppTheme.NEON -> NeonPrimary
        AppTheme.TROPICAL -> TropicalPrimary
        AppTheme.SPACE -> SpacePrimaryLight
        AppTheme.CANDY -> CandyPrimary
        AppTheme.FOREST -> ForestPrimary
        AppTheme.SUNSET -> SunsetBoardLine
        AppTheme.OCEAN -> OceanPrimary
        AppTheme.SAKURA -> SakuraBoardLine
        AppTheme.MONOCHROME -> MonoBoardLine
        AppTheme.PROFESSIONAL -> ProfessionalPrimary
    }
}

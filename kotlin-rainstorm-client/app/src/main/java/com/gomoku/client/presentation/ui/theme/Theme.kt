package com.gomoku.client.presentation.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// ============ 经典主题 - 纯白玻璃风 ============
private val ClassicColorScheme = lightColorScheme(
    primary = ClassicPrimary,
    onPrimary = Color.White,
    primaryContainer = ClassicPrimaryLight,
    onPrimaryContainer = Color.White,
    secondary = ClassicSecondary,
    onSecondary = Color.White,
    secondaryContainer = ClassicSecondary.copy(alpha = 0.15f),
    onSecondaryContainer = ClassicSecondary,
    background = ClassicBackground,
    onBackground = ClassicOnBackground,
    surface = ClassicSurface,
    onSurface = ClassicOnSurface,
    surfaceVariant = Color(0xFFE8EEF5),
    onSurfaceVariant = Color(0xFF5A6778),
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
    background = SpaceBackground,
    onBackground = Color.White,
    surface = SpaceSurface,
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
    primary = Color(0xFF006064),
    onPrimary = OnPrimary,
    primaryContainer = Color(0xFF00BCD4),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFF00BCD4),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFB2EBF2),
    onSecondaryContainer = Color(0xFF006064),
    background = OceanBoardBg,
    onBackground = Color(0xFF006064),
    surface = Color.White,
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

// ============ 猫猫主题 ============
private val CatColorScheme = lightColorScheme(
    primary = CatPrimary,
    onPrimary = Color.Black,
    primaryContainer = CatPrimaryLight,
    onPrimaryContainer = Color.Black,
    secondary = CatSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD7CCC8),
    onSecondaryContainer = Color(0xFF3E2723),
    background = CatBoardBg,
    onBackground = Color(0xFF3E2723),
    surface = CatSurface,
    onSurface = Color(0xFF3E2723),
    surfaceVariant = Color(0xFFFFE0B2),
    onSurfaceVariant = Color(0xFF5D4037),
    error = Error,
    onError = OnError
)

// ============ 狗狗主题 ============
private val DogColorScheme = lightColorScheme(
    primary = DogPrimary,
    onPrimary = Color.White,
    primaryContainer = DogPrimaryLight,
    onPrimaryContainer = Color.Black,
    secondary = DogSecondary,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFFFFE0B2),
    onSecondaryContainer = Color(0xFFE65100),
    background = DogBoardBg,
    onBackground = Color(0xFF1565C0),
    surface = DogSurface,
    onSurface = Color(0xFF1565C0),
    surfaceVariant = Color(0xFFE3F2FD),
    onSurfaceVariant = Color(0xFF1976D2),
    error = Error,
    onError = OnError
)

// ============ 双鱼主题 (太极/八卦) ============
private val PiscesColorScheme = lightColorScheme(
    primary = PiscesPrimary,
    onPrimary = Color.White,
    primaryContainer = PiscesPrimaryLight,
    onPrimaryContainer = Color.White,
    secondary = PiscesSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFCCBC),
    onSecondaryContainer = Color(0xFFBF360C),
    background = PiscesBoardBg,
    onBackground = Color(0xFF1A237E),
    surface = PiscesSurface,
    onSurface = Color(0xFF1A237E),
    surfaceVariant = Color(0xFFE8EAF6),
    onSurfaceVariant = Color(0xFF303F9F),
    error = Error,
    onError = OnError
)

// ============ 玻璃主题 (通透冰蓝) ============
private val GlassColorScheme = lightColorScheme(
    primary = GlassPrimary,
    onPrimary = Color.White,
    primaryContainer = GlassPrimaryLight,
    onPrimaryContainer = Color(0xFF006064),
    secondary = GlassSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFB388FF),
    onSecondaryContainer = Color(0xFF311B92),
    background = GlassBackground,
    onBackground = Color(0xFF006064),
    surface = GlassSurface,
    onSurface = Color(0xFF006064),
    surfaceVariant = GlassSurfaceVariant,
    onSurfaceVariant = Color(0xFF00838F),
    error = Error,
    onError = OnError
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
        AppTheme.CAT -> CatColorScheme
        AppTheme.DOG -> DogColorScheme
        AppTheme.PISCES -> PiscesColorScheme
        AppTheme.GLASS -> GlassColorScheme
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
        AppTheme.OCEAN -> OceanBoardBg
        AppTheme.SAKURA -> SakuraBoardBg
        AppTheme.MONOCHROME -> MonoBoardBg
        AppTheme.CAT -> CatBoardBg
        AppTheme.DOG -> DogBoardBg
        AppTheme.PISCES -> PiscesBoardBg
        AppTheme.GLASS -> GlassBoardBg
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
        AppTheme.CAT -> CatBoardLine
        AppTheme.DOG -> DogBoardLine
        AppTheme.PISCES -> PiscesBoardLine
        AppTheme.GLASS -> GlassBoardLine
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
        AppTheme.CAT -> Pair(CatStoneBlackNew, CatStoneWhiteNew)
        AppTheme.DOG -> Pair(DogStoneBlackNew, DogStoneWhiteNew)
        AppTheme.PISCES -> Pair(PiscesStoneBlackNew, PiscesStoneWhiteNew)
        AppTheme.GLASS -> Pair(GlassStoneBlackNew, GlassStoneWhiteNew)
    }
}

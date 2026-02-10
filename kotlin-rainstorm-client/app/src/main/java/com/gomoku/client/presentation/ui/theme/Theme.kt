package com.gomoku.client.presentation.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// ============ 自定义扩展 ColorScheme ============
// 用于添加 success/warning 等扩展颜色
data class ExtendedColorScheme(
    val colorScheme: ColorScheme,
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color
)

// 全局扩展颜色提供者
val LocalExtendedColors = staticCompositionLocalOf {
    ExtendedColorScheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF5E7CE2),
            onPrimary = Color.White,
            background = Color.White,
            onBackground = Color.Black,
            surface = Color.White,
            onSurface = Color.Black,
            error = Color(0xFFE53E3E),
            onError = Color.White
        ),
        success = ClassicSuccessContainer,
        onSuccess = ClassicOnSuccessContainer,
        successContainer = ClassicSuccessContainer,
        onSuccessContainer = ClassicOnSuccessContainer,
        warning = ClassicWarningContainer,
        onWarning = ClassicOnWarningContainer,
        warningContainer = ClassicWarningContainer,
        onWarningContainer = ClassicOnWarningContainer
    )
}

object GomokuThemeExtension {
    val success: Color
        @Composable
        get() = LocalExtendedColors.current.success

    val onSuccess: Color
        @Composable
        get() = LocalExtendedColors.current.onSuccess

    val successContainer: Color
        @Composable
        get() = LocalExtendedColors.current.successContainer

    val onSuccessContainer: Color
        @Composable
        get() = LocalExtendedColors.current.onSuccessContainer

    val warning: Color
        @Composable
        get() = LocalExtendedColors.current.warning

    val onWarning: Color
        @Composable
        get() = LocalExtendedColors.current.onWarning

    val warningContainer: Color
        @Composable
        get() = LocalExtendedColors.current.warningContainer

    val onWarningContainer: Color
        @Composable
        get() = LocalExtendedColors.current.onWarningContainer
}

// ============ 经典主题 - 纯白玻璃风 ============
private val ClassicColorScheme = lightColorScheme(
    primary = ClassicPrimary,
    onPrimary = Color.White,
    primaryContainer = ClassicPrimaryLight,
    onPrimaryContainer = Color.Black,
    secondary = ClassicSecondary,
    onSecondary = Color.White,
    secondaryContainer = ClassicSecondary.copy(alpha = 0.2f),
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

private val ClassicExtendedColors = ExtendedColorScheme(
    colorScheme = ClassicColorScheme,
    success = ClassicSuccessContainer,
    onSuccess = ClassicOnSuccessContainer,
    successContainer = ClassicSuccessContainer,
    onSuccessContainer = ClassicOnSuccessContainer,
    warning = ClassicWarningContainer,
    onWarning = ClassicOnWarningContainer,
    warningContainer = ClassicWarningContainer,
    onWarningContainer = ClassicOnWarningContainer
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
    onError = Color(0xFF191919)
)

private val NeonExtendedColors = ExtendedColorScheme(
    colorScheme = NeonColorScheme,
    success = NeonSuccessContainer,
    onSuccess = NeonOnSuccessContainer,
    successContainer = NeonSuccessContainer,
    onSuccessContainer = NeonOnSuccessContainer,
    warning = NeonWarningContainer,
    onWarning = NeonOnWarningContainer,
    warningContainer = NeonWarningContainer,
    onWarningContainer = NeonOnWarningContainer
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

private val TropicalLightExtendedColors = ExtendedColorScheme(
    colorScheme = TropicalLightColorScheme,
    success = TropicalSuccessContainer,
    onSuccess = TropicalOnSuccessContainer,
    successContainer = TropicalSuccessContainer,
    onSuccessContainer = TropicalOnSuccessContainer,
    warning = TropicalWarningContainer,
    onWarning = TropicalOnWarningContainer,
    warningContainer = TropicalWarningContainer,
    onWarningContainer = TropicalOnWarningContainer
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

private val TropicalDarkExtendedColors = ExtendedColorScheme(
    colorScheme = TropicalDarkColorScheme,
    success = TropicalSuccessContainer,
    onSuccess = TropicalOnSuccessContainer,
    successContainer = TropicalSuccessContainer,
    onSuccessContainer = TropicalOnSuccessContainer,
    warning = TropicalWarningContainer,
    onWarning = TropicalOnWarningContainer,
    warningContainer = TropicalWarningContainer,
    onWarningContainer = TropicalOnWarningContainer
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
    onError = Color(0xFF191919)
)

private val SpaceExtendedColors = ExtendedColorScheme(
    colorScheme = SpaceColorScheme,
    success = SpaceSuccessContainer,
    onSuccess = SpaceOnSuccessContainer,
    successContainer = SpaceSuccessContainer,
    onSuccessContainer = SpaceOnSuccessContainer,
    warning = SpaceWarningContainer,
    onWarning = SpaceOnWarningContainer,
    warningContainer = SpaceWarningContainer,
    onWarningContainer = SpaceOnWarningContainer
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

private val CandyLightExtendedColors = ExtendedColorScheme(
    colorScheme = CandyLightColorScheme,
    success = CandySuccessContainer,
    onSuccess = CandyOnSuccessContainer,
    successContainer = CandySuccessContainer,
    onSuccessContainer = CandyOnSuccessContainer,
    warning = CandyWarningContainer,
    onWarning = CandyOnWarningContainer,
    warningContainer = CandyWarningContainer,
    onWarningContainer = CandyOnWarningContainer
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

private val CandyDarkExtendedColors = ExtendedColorScheme(
    colorScheme = CandyDarkColorScheme,
    success = CandySuccessContainer,
    onSuccess = CandyOnSuccessContainer,
    successContainer = CandySuccessContainer,
    onSuccessContainer = CandyOnSuccessContainer,
    warning = CandyWarningContainer,
    onWarning = CandyOnWarningContainer,
    warningContainer = CandyWarningContainer,
    onWarningContainer = CandyOnWarningContainer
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

private val ForestLightExtendedColors = ExtendedColorScheme(
    colorScheme = ForestLightColorScheme,
    success = ForestSuccessContainer,
    onSuccess = ForestOnSuccessContainer,
    successContainer = ForestSuccessContainer,
    onSuccessContainer = ForestOnSuccessContainer,
    warning = ForestWarningContainer,
    onWarning = ForestOnWarningContainer,
    warningContainer = ForestWarningContainer,
    onWarningContainer = ForestOnWarningContainer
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

private val ForestDarkExtendedColors = ExtendedColorScheme(
    colorScheme = ForestDarkColorScheme,
    success = ForestSuccessContainer,
    onSuccess = ForestOnSuccessContainer,
    successContainer = ForestSuccessContainer,
    onSuccessContainer = ForestOnSuccessContainer,
    warning = ForestWarningContainer,
    onWarning = ForestOnWarningContainer,
    warningContainer = ForestWarningContainer,
    onWarningContainer = ForestOnWarningContainer
)

// ============ 商务蓝主题 (高对比度) ============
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

private val ProfessionalExtendedColors = ExtendedColorScheme(
    colorScheme = ProfessionalColorScheme,
    success = ProfessionalSuccessContainer,
    onSuccess = ProfessionalOnSuccessContainer,
    successContainer = ProfessionalSuccessContainer,
    onSuccessContainer = ProfessionalOnSuccessContainer,
    warning = ProfessionalWarningContainer,
    onWarning = ProfessionalOnWarningContainer,
    warningContainer = ProfessionalWarningContainer,
    onWarningContainer = ProfessionalOnWarningContainer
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

private val SunsetExtendedColors = ExtendedColorScheme(
    colorScheme = SunsetColorScheme,
    success = SunsetSuccessContainer,
    onSuccess = SunsetOnSuccessContainer,
    successContainer = SunsetSuccessContainer,
    onSuccessContainer = SunsetOnSuccessContainer,
    warning = SunsetWarningContainer,
    onWarning = SunsetOnWarningContainer,
    warningContainer = SunsetWarningContainer,
    onWarningContainer = SunsetOnWarningContainer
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

private val OceanExtendedColors = ExtendedColorScheme(
    colorScheme = OceanColorScheme,
    success = OceanSuccessContainer,
    onSuccess = OceanOnSuccessContainer,
    successContainer = OceanSuccessContainer,
    onSuccessContainer = OceanOnSuccessContainer,
    warning = OceanWarningContainer,
    onWarning = OceanOnWarningContainer,
    warningContainer = OceanWarningContainer,
    onWarningContainer = OceanOnWarningContainer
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

private val SakuraExtendedColors = ExtendedColorScheme(
    colorScheme = SakuraColorScheme,
    success = SakuraSuccessContainer,
    onSuccess = SakuraOnSuccessContainer,
    successContainer = SakuraSuccessContainer,
    onSuccessContainer = SakuraOnSuccessContainer,
    warning = SakuraWarningContainer,
    onWarning = SakuraOnWarningContainer,
    warningContainer = SakuraWarningContainer,
    onWarningContainer = SakuraOnWarningContainer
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
    onError = Color(0xFF191919)
)

private val MonoExtendedColors = ExtendedColorScheme(
    colorScheme = MonoColorScheme,
    success = MonochromeSuccessContainer,
    onSuccess = MonochromeOnSuccessContainer,
    successContainer = MonochromeSuccessContainer,
    onSuccessContainer = MonochromeOnSuccessContainer,
    warning = MonochromeWarningContainer,
    onWarning = MonochromeOnWarningContainer,
    warningContainer = MonochromeWarningContainer,
    onWarningContainer = MonochromeOnWarningContainer
)

@Composable
fun GomokuClientTheme(
    theme: AppTheme = AppTheme.CLASSIC,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val (colorScheme, extendedColors) = when (theme) {
        AppTheme.CLASSIC -> ClassicColorScheme to ClassicExtendedColors
        AppTheme.NEON -> NeonColorScheme to NeonExtendedColors
        AppTheme.TROPICAL -> if (darkTheme) TropicalDarkColorScheme to TropicalDarkExtendedColors else TropicalLightColorScheme to TropicalLightExtendedColors
        AppTheme.SPACE -> SpaceColorScheme to SpaceExtendedColors
        AppTheme.CANDY -> if (darkTheme) CandyDarkColorScheme to CandyDarkExtendedColors else CandyLightColorScheme to CandyLightExtendedColors
        AppTheme.FOREST -> if (darkTheme) ForestDarkColorScheme to ForestDarkExtendedColors else ForestLightColorScheme to ForestLightExtendedColors
        AppTheme.SUNSET -> SunsetColorScheme to SunsetExtendedColors
        AppTheme.OCEAN -> OceanColorScheme to OceanExtendedColors
        AppTheme.SAKURA -> SakuraColorScheme to SakuraExtendedColors
        AppTheme.MONOCHROME -> MonoColorScheme to MonoExtendedColors
        AppTheme.PROFESSIONAL -> ProfessionalColorScheme to ProfessionalExtendedColors
    }

    CompositionLocalProvider(LocalExtendedColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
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
        AppTheme.OCEAN -> OceanBoardBgGradientEnd
        AppTheme.SAKURA -> SakuraBoardBg
        AppTheme.MONOCHROME -> MonoBoardBg
        AppTheme.PROFESSIONAL -> Color(0xFFF5F5F5)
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
        AppTheme.PROFESSIONAL -> Color(0xFF1565C0)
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
        AppTheme.PROFESSIONAL -> Pair(ClassicStoneBlackNew, ClassicStoneWhiteNew)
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

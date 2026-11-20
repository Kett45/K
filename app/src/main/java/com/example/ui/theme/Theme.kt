package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.ThemeMode

data class AdatyExtendedColors(
    val fridayBg: Color,
    val fridayBorder: Color,
    val fridayText: Color,
    val goodDayBg: Color,
    val goodDayFg: Color,
    val mixedDayBg: Color,
    val mixedDayFg: Color,
    val badDayBg: Color,
    val badDayFg: Color,
    val checkedCellBg: Color,
    val checkedCellFg: Color,
    val subtleCard: Color
)

private val LightExtendedColors = AdatyExtendedColors(
    fridayBg = FridayGoldLight,
    fridayBorder = FridayGoldBorderLight,
    fridayText = FridayGoldTextLight,
    goodDayBg = MintSuccessSoft,
    goodDayFg = MintSuccess,
    mixedDayBg = AmberMixedSoft,
    mixedDayFg = Color(0xFFB45309),
    badDayBg = CoralBadSoft,
    badDayFg = CoralBad,
    checkedCellBg = CheckedBlackBgLight,
    checkedCellFg = CheckedBlackFgLight,
    subtleCard = WarmSurfaceSubtle
)

private val DarkExtendedColors = AdatyExtendedColors(
    fridayBg = FridayGoldDark,
    fridayBorder = FridayGoldBorderDark,
    fridayText = FridayGoldTextDark,
    goodDayBg = MintSuccessDark,
    goodDayFg = Color(0xFF4ADE80),
    mixedDayBg = AmberMixedDark,
    mixedDayFg = Color(0xFFFBBF24),
    badDayBg = CoralBadDark,
    badDayFg = Color(0xFFFB7185),
    checkedCellBg = CheckedBlackBgDark,
    checkedCellFg = CheckedBlackFgDark,
    subtleCard = NightSurfaceElevated
)

val LocalAdatyColors = staticCompositionLocalOf { LightExtendedColors }

private val AdatyLightColorScheme = lightColorScheme(
    primary = SunriseCoral,
    onPrimary = Color.White,
    primaryContainer = SunriseCoralSoft,
    onPrimaryContainer = SunriseCoralDeep,
    secondary = SkyTeal,
    onSecondary = Color.White,
    secondaryContainer = SkyTealSoft,
    onSecondaryContainer = Color(0xFF0369A1),
    tertiary = MintSuccess,
    onTertiary = Color.White,
    background = WarmCreamBg,
    onBackground = InkDark,
    surface = WarmSurfaceCard,
    onSurface = InkDark,
    surfaceVariant = WarmSurfaceSubtle,
    onSurfaceVariant = InkMuted,
    outline = WarmOutline,
    outlineVariant = Color(0xFFEDE5DA),
    error = CoralBad,
    onError = Color.White
)

private val AdatyDarkColorScheme = darkColorScheme(
    primary = Color(0xFFFF8254),
    onPrimary = Color(0xFF2B0D00),
    primaryContainer = Color(0xFF5A220D),
    onPrimaryContainer = Color(0xFFFFDBCE),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF002438),
    secondaryContainer = Color(0xFF0C4A6E),
    onSecondaryContainer = Color(0xFFE0F2FE),
    tertiary = Color(0xFF4ADE80),
    onTertiary = Color(0xFF052E16),
    background = NightBg,
    onBackground = SnowLight,
    surface = NightSurface,
    onSurface = SnowLight,
    surfaceVariant = NightSurfaceElevated,
    onSurfaceVariant = SnowMuted,
    outline = NightOutline,
    outlineVariant = Color(0xFF2A2E3B),
    error = Color(0xFFFB7185),
    onError = Color(0xFF4C0519)
)

private val AdatyShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AdatyTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (isDark) AdatyDarkColorScheme else AdatyLightColorScheme
    val extendedColors = if (isDark) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalAdatyColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AdatyTypography,
            shapes = AdatyShapes,
            content = content
        )
    }
}

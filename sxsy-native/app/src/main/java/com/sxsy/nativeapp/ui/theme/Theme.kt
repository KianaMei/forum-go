package com.sxsy.nativeapp.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sxsy.nativeapp.core.AppThemeMode

private fun buildTintedLightScheme(
    primary: Color,
    primaryContainer: Color,
    onPrimaryContainer: Color,
    tertiary: Color,
    tertiaryContainer: Color
): ColorScheme = lightColorScheme(
    primary = primary,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    secondary = Color(0xFF536173),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE9EFF6),
    onSecondaryContainer = Color(0xFF1F2B38),
    tertiary = tertiary,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = tertiaryContainer,
    onTertiaryContainer = Color(0xFF3A2400),
    background = Color(0xFFF3F5F9),
    onBackground = Color(0xFF171C24),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF171C24),
    surfaceVariant = Color(0xFFE6ECF4),
    onSurfaceVariant = Color(0xFF5E6A7B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFEEF2F7),
    surfaceContainerHigh = Color(0xFFE5ECF4),
    outline = Color(0xFFD2DCE8),
    outlineVariant = Color(0xFFE2E8F1),
    error = Color(0xFFBA1A1A)
)

private val OceanLightColors = buildTintedLightScheme(
    primary = Color(0xFF2B7ACD),
    primaryContainer = Color(0xFFE6F0FC),
    onPrimaryContainer = Color(0xFF0E3259),
    tertiary = Color(0xFFC27219),
    tertiaryContainer = Color(0xFFFFF2DF)
)

private val EmeraldLightColors = buildTintedLightScheme(
    primary = Color(0xFF18856F),
    primaryContainer = Color(0xFFE1F4EF),
    onPrimaryContainer = Color(0xFF09392F),
    tertiary = Color(0xFFB5721C),
    tertiaryContainer = Color(0xFFFFF3E0)
)

private val LavenderLightColors = buildTintedLightScheme(
    primary = Color(0xFF7558C7),
    primaryContainer = Color(0xFFEEE9FA),
    onPrimaryContainer = Color(0xFF2E1D5E),
    tertiary = Color(0xFFC06B2E),
    tertiaryContainer = Color(0xFFFFF1E4)
)

private val RoseLightColors = buildTintedLightScheme(
    primary = Color(0xFFD84C70),
    primaryContainer = Color(0xFFFDEAEF),
    onPrimaryContainer = Color(0xFF5C1226),
    tertiary = Color(0xFFB86C1E),
    tertiaryContainer = Color(0xFFFFF2E2)
)

private val SunsetLightColors = buildTintedLightScheme(
    primary = Color(0xFFBD6D17),
    primaryContainer = Color(0xFFFCF0E1),
    onPrimaryContainer = Color(0xFF4D2903),
    tertiary = Color(0xFF2B7ACD),
    tertiaryContainer = Color(0xFFE6F0FC)
)

private val SepiaColors = lightColorScheme(
    primary = Color(0xFF9C5B1A),
    onPrimary = Color(0xFFFFF9F2),
    primaryContainer = Color(0xFFF2E2C9),
    onPrimaryContainer = Color(0xFF412306),
    secondary = Color(0xFF6B5845),
    onSecondary = Color(0xFFFFF9F2),
    secondaryContainer = Color(0xFFE9DEC9),
    onSecondaryContainer = Color(0xFF2F2317),
    tertiary = Color(0xFF2B6CA8),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE2ECF6),
    onTertiaryContainer = Color(0xFF123354),
    background = Color(0xFFEFE6D4),
    onBackground = Color(0xFF2B2118),
    surface = Color(0xFFFBF6EC),
    onSurface = Color(0xFF2B2118),
    surfaceVariant = Color(0xFFE6DAC3),
    onSurfaceVariant = Color(0xFF6D5D4B),
    surfaceContainerLowest = Color(0xFFFFFBF3),
    surfaceContainerLow = Color(0xFFF6EFE0),
    surfaceContainer = Color(0xFFECE2CC),
    surfaceContainerHigh = Color(0xFFE2D6BC),
    outline = Color(0xFFD4C7AC),
    outlineVariant = Color(0xFFE1D5BC),
    error = Color(0xFFB3261E)
)

private val NightColors = darkColorScheme(
    primary = Color(0xFF68A8F2),
    onPrimary = Color(0xFF072342),
    primaryContainer = Color(0xFF1A3352),
    onPrimaryContainer = Color(0xFFD6E8FF),
    secondary = Color(0xFFB4C3D6),
    onSecondary = Color(0xFF1E2B3A),
    secondaryContainer = Color(0xFF1E293B),
    onSecondaryContainer = Color(0xFFE2EAF5),
    tertiary = Color(0xFFEAB667),
    onTertiary = Color(0xFF3E2600),
    tertiaryContainer = Color(0xFF382914),
    onTertiaryContainer = Color(0xFFFFE1B5),
    background = Color(0xFF0C121D),
    onBackground = Color(0xFFECEFF4),
    surface = Color(0xFF141D2B),
    onSurface = Color(0xFFECEFF4),
    surfaceVariant = Color(0xFF1E2A3D),
    onSurfaceVariant = Color(0xFF98A7BC),
    surfaceContainerLowest = Color(0xFF080D15),
    surfaceContainerLow = Color(0xFF111926),
    surfaceContainer = Color(0xFF1A2435),
    surfaceContainerHigh = Color(0xFF233045),
    outline = Color(0xFF34455E),
    outlineVariant = Color(0xFF243248),
    error = Color(0xFFFFB4AB)
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 23.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontSize = 20.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontSize = 19.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.15).sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 23.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.1).sp
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 16.5.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.15.sp
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontSize = 12.5.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.5.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun isThemeDark(themeMode: AppThemeMode): Boolean {
    val systemDark = isSystemInDarkTheme()
    return when (themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.NIGHT -> true
        else -> false
    }
}

fun themeSwatchPair(mode: AppThemeMode): Pair<Color, Color> = when (mode) {
    AppThemeMode.SYSTEM -> Color(0xFFE6ECF4) to Color(0xFF2B7ACD)
    AppThemeMode.OCEAN -> Color(0xFFE6F0FC) to Color(0xFF2B7ACD)
    AppThemeMode.EMERALD -> Color(0xFFE1F4EF) to Color(0xFF18856F)
    AppThemeMode.LAVENDER -> Color(0xFFEEE9FA) to Color(0xFF7558C7)
    AppThemeMode.ROSE -> Color(0xFFFDEAEF) to Color(0xFFD84C70)
    AppThemeMode.SUNSET -> Color(0xFFFCF0E1) to Color(0xFFBD6D17)
    AppThemeMode.SEPIA -> Color(0xFFEFE6D4) to Color(0xFF9C5B1A)
    AppThemeMode.NIGHT -> Color(0xFF141D2B) to Color(0xFF68A8F2)
}

@Composable
fun SxsyTheme(
    themeMode: AppThemeMode,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val colors = when (themeMode) {
        AppThemeMode.SYSTEM -> if (systemDark) NightColors else OceanLightColors
        AppThemeMode.OCEAN -> OceanLightColors
        AppThemeMode.EMERALD -> EmeraldLightColors
        AppThemeMode.LAVENDER -> LavenderLightColors
        AppThemeMode.ROSE -> RoseLightColors
        AppThemeMode.SUNSET -> SunsetLightColors
        AppThemeMode.SEPIA -> SepiaColors
        AppThemeMode.NIGHT -> NightColors
    }

    MaterialTheme(
        colorScheme = colors,
        typography = AppTypography,
        content = content
    )
}

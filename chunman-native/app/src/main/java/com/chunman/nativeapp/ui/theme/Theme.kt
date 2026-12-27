package com.chunman.nativeapp.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.chunman.nativeapp.core.AppThemeMode

/**
 * Cohesive "Vermilion & Editorial Paper" palette harmonized with the #A83A36 app crest.
 * Uses tonal surface separation on warm paper / deep OLED obsidian rather than noisy outlines.
 */
private val LightColors = lightColorScheme(
    primary = Color(0xFFB0312C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFCEBEA),
    onPrimaryContainer = Color(0xFF4C0E0C),
    secondary = Color(0xFF6B5B56),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF2ECE8),
    onSecondaryContainer = Color(0xFF2D2320),
    tertiary = Color(0xFFB36E1E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFF3E0),
    onTertiaryContainer = Color(0xFF482800),
    background = Color(0xFFF4F1EC),
    onBackground = Color(0xFF191615),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF191615),
    surfaceVariant = Color(0xFFECE6DF),
    onSurfaceVariant = Color(0xFF69605B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAF7F4),
    surfaceContainer = Color(0xFFF1ECE6),
    surfaceContainerHigh = Color(0xFFE9E2DA),
    outline = Color(0xFFDCD4CC),
    outlineVariant = Color(0xFFE8E1D9),
    error = Color(0xFFBA1A1A)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFE86B63),
    onPrimary = Color(0xFF470806),
    primaryContainer = Color(0xFF3E1918),
    onPrimaryContainer = Color(0xFFFFDAD6),
    secondary = Color(0xFFCBBDB9),
    onSecondary = Color(0xFF342926),
    secondaryContainer = Color(0xFF252329),
    onSecondaryContainer = Color(0xFFECE2DF),
    tertiary = Color(0xFFE8B464),
    onTertiary = Color(0xFF3D2500),
    tertiaryContainer = Color(0xFF382812),
    onTertiaryContainer = Color(0xFFFFE0B2),
    background = Color(0xFF0B0B0E),
    onBackground = Color(0xFFF2EEEC),
    surface = Color(0xFF15151A),
    onSurface = Color(0xFFF2EEEC),
    surfaceVariant = Color(0xFF22222A),
    onSurfaceVariant = Color(0xFFA29A97),
    surfaceContainerLowest = Color(0xFF08080A),
    surfaceContainerLow = Color(0xFF121216),
    surfaceContainer = Color(0xFF1C1C23),
    surfaceContainerHigh = Color(0xFF25252E),
    outline = Color(0xFF383844),
    outlineVariant = Color(0xFF262630),
    error = Color(0xFFFFB4AB)
)

private val SepiaColors = lightColorScheme(
    primary = Color(0xFF9F2D28),
    onPrimary = Color(0xFFFFF8F2),
    primaryContainer = Color(0xFFF1DAD2),
    onPrimaryContainer = Color(0xFF420E0B),
    secondary = Color(0xFF6B5845),
    onSecondary = Color(0xFFFFF8F2),
    secondaryContainer = Color(0xFFE9DEC9),
    onSecondaryContainer = Color(0xFF2F2317),
    tertiary = Color(0xFFA36214),
    onTertiary = Color(0xFFFFF8F2),
    tertiaryContainer = Color(0xFFF5E5C6),
    onTertiaryContainer = Color(0xFF3C2200),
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

private val AppTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        lineHeight = 33.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.35).sp
    ),
    headlineSmall = TextStyle(
        fontSize = 21.sp,
        lineHeight = 29.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.25).sp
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
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT, AppThemeMode.SEPIA -> false
    }
}

@Composable
fun ChunmanTheme(
    themeMode: AppThemeMode,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val colors = when (themeMode) {
        AppThemeMode.SYSTEM -> if (systemDark) DarkColors else LightColors
        AppThemeMode.LIGHT -> LightColors
        AppThemeMode.DARK -> DarkColors
        AppThemeMode.SEPIA -> SepiaColors
    }

    MaterialTheme(
        colorScheme = colors,
        typography = AppTypography,
        content = content
    )
}

package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.data.model.MXThemeMode

private fun darkScheme(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    background: Color,
    surface: Color,
    surfaceVariant: Color,
    border: Color
) = darkColorScheme(
    primary = primary,
    onPrimary = Color(0xFF070A12),
    primaryContainer = primary.copy(alpha = 0.18f),
    onPrimaryContainer = primary,
    secondary = secondary,
    onSecondary = Color(0xFF04121A),
    secondaryContainer = secondary.copy(alpha = 0.16f),
    onSecondaryContainer = secondary,
    tertiary = tertiary,
    onTertiary = Color(0xFF1A1200),
    background = background,
    onBackground = MXTextPrimary,
    surface = surface,
    onSurface = MXTextPrimary,
    surfaceVariant = surfaceVariant,
    onSurfaceVariant = MXTextSecondary,
    surfaceContainerLowest = background,
    surfaceContainerLow = surface,
    surfaceContainer = surfaceVariant,
    surfaceContainerHigh = surfaceVariant,
    surfaceContainerHighest = surfaceVariant,
    outline = border,
    outlineVariant = border.copy(alpha = 0.6f),
    error = Color(0xFFFF6B81),
    onError = Color(0xFF2A0008)
)

private val MXSophisticatedDarkColorScheme = darkScheme(
    primary = MXIndigoPrimary,
    secondary = MXCyanAccent,
    tertiary = MXAmberAccent,
    background = MXSophisticatedBackground,
    surface = MXSophisticatedSurface,
    surfaceVariant = MXSophisticatedSurfaceVariant,
    border = MXSophisticatedBorder
)

private val MXClassicDarkColorScheme = darkScheme(
    primary = Color(0xFF60A5FA),
    secondary = Color(0xFF38BDF8),
    tertiary = Color(0xFFFACC15),
    background = Color(0xFF070B14),
    surface = Color(0xFF0D1422),
    surfaceVariant = Color(0xFF152033),
    border = Color(0x26FFFFFF)
)

private val MXCyberBlueColorScheme = darkScheme(
    primary = MXCyberPrimary,
    secondary = MXCyberSecondary,
    tertiary = Color(0xFFA78BFA),
    background = MXCyberBackground,
    surface = MXCyberSurface,
    surfaceVariant = MXCyberSurfaceVariant,
    border = Color(0x3338BDF8)
)

private val MXAmoledColorScheme = darkColorScheme(
    primary = MXIndigoPrimary,
    onPrimary = Color(0xFF070A12),
    primaryContainer = Color(0xFF1B1F33),
    onPrimaryContainer = MXIndigoAccent,
    secondary = MXCyanAccent,
    onSecondary = Color(0xFF04121A),
    tertiary = MXAmberAccent,
    background = MXAmoledBackground,
    onBackground = MXTextPrimary,
    surface = MXAmoledBackground,
    onSurface = MXTextPrimary,
    surfaceVariant = MXAmoledSurfaceVariant,
    onSurfaceVariant = MXTextSecondary,
    surfaceContainerLowest = MXAmoledBackground,
    surfaceContainerLow = MXAmoledSurface,
    surfaceContainer = MXAmoledSurface,
    surfaceContainerHigh = MXAmoledSurfaceVariant,
    surfaceContainerHighest = MXAmoledSurfaceVariant,
    outline = Color(0x26FFFFFF),
    outlineVariant = Color(0x1AFFFFFF)
)

private val MXSunsetGoldColorScheme = darkScheme(
    primary = MXSunsetPrimary,
    secondary = Color(0xFFFDBA74),
    tertiary = MXRoseAccent,
    background = MXSunsetBackground,
    surface = MXSunsetSurface,
    surfaceVariant = MXSunsetSurfaceVariant,
    border = Color(0x33F59E0B)
)

private val MXLightColorScheme = lightColorScheme(
    primary = Color(0xFF4F46E5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF1E1B4B),
    secondary = Color(0xFF0F766E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF042F2E),
    tertiary = Color(0xFFB45309),
    background = MXLightBackground,
    onBackground = MXLightTextPrimary,
    surface = MXLightSurface,
    onSurface = MXLightTextPrimary,
    surfaceVariant = MXLightSurfaceVariant,
    onSurfaceVariant = MXLightTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFF),
    surfaceContainer = Color(0xFFF1F4FB),
    surfaceContainerHigh = Color(0xFFE8ECF5),
    surfaceContainerHighest = Color(0xFFDFE4F0),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFDC2626)
)

@Composable
fun MXPlayerTheme(
    themeMode: MXThemeMode = MXThemeMode.SOPHISTICATED_DARK,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        MXThemeMode.SOPHISTICATED_DARK -> MXSophisticatedDarkColorScheme
        MXThemeMode.CLASSIC_DARK -> MXClassicDarkColorScheme
        MXThemeMode.CYBER_BLUE -> MXCyberBlueColorScheme
        MXThemeMode.AMOLED_BLACK -> MXAmoledColorScheme
        MXThemeMode.SUNSET_GOLD -> MXSunsetGoldColorScheme
        MXThemeMode.LIGHT_BLUE -> MXLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

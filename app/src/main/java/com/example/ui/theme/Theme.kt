package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.data.model.MXThemeMode

private fun darkScheme(
    primary: Color = MXIndigoPrimary,
    secondary: Color = MXEmeraldAccent,
    tertiary: Color = MXAmberAccent,
    background: Color,
    surface: Color,
    surfaceVariant: Color,
    outline: Color,
    error: Color = Color(0xFFE28A8A)
) = darkColorScheme(
    primary = primary,
    onPrimary = Color(0xFF0A1A2F),
    primaryContainer = Color(0xFF1F2D42),
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = secondary,
    onSecondary = Color(0xFF0A1F1B),
    secondaryContainer = Color(0xFF1B2C29),
    onSecondaryContainer = Color(0xFFCBEAE2),
    tertiary = tertiary,
    onTertiary = Color(0xFF2A1E0B),
    tertiaryContainer = Color(0xFF33291A),
    onTertiaryContainer = Color(0xFFF2DDB9),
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
    outline = outline,
    outlineVariant = outline.copy(alpha = 0.65f),
    error = error,
    onError = Color(0xFF2B0D0D),
    errorContainer = Color(0xFF3A1A1A),
    onErrorContainer = Color(0xFFFFD6D6)
)

private val MXDuskColorScheme = darkScheme(
    background = MXSophisticatedBackground,
    surface = MXSophisticatedSurface,
    surfaceVariant = MXSophisticatedSurfaceVariant,
    outline = MXSophisticatedBorder
)

private val MXAmoledColorScheme = darkScheme(
    background = MXAmoledBackground,
    surface = MXAmoledBackground,
    surfaceVariant = MXAmoledSurfaceVariant,
    outline = Color(0xFF23262B)
)

private val MXLightColorScheme = lightColorScheme(
    primary = Color(0xFF2F5E9E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9E6FA),
    onPrimaryContainer = Color(0xFF102743),
    secondary = Color(0xFF3F7A6E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD4EBE5),
    onSecondaryContainer = Color(0xFF102E29),
    tertiary = Color(0xFF8A5F27),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF5E4CC),
    onTertiaryContainer = Color(0xFF2E1D07),
    background = MXLightBackground,
    onBackground = MXLightTextPrimary,
    surface = MXLightSurface,
    onSurface = MXLightTextPrimary,
    surfaceVariant = MXLightSurfaceVariant,
    onSurfaceVariant = MXLightTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF9FAFC),
    surfaceContainer = Color(0xFFF1F3F7),
    surfaceContainerHigh = Color(0xFFE9ECF1),
    surfaceContainerHighest = Color(0xFFE1E5EB),
    outline = Color(0xFFC9D0DA),
    outlineVariant = Color(0xFFE1E5EB),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B)
)

@Composable
fun MXPlayerTheme(
    themeMode: MXThemeMode = MXThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        MXThemeMode.DARK -> MXDuskColorScheme
        MXThemeMode.AMOLED -> MXAmoledColorScheme
        MXThemeMode.LIGHT -> MXLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

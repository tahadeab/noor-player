package com.tahadeab.noorplayer.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.tahadeab.noorplayer.data.model.MXThemeMode

/** Small SharedPreferences store for appearance options that do not need a DB migration. */
object NoorAppearance {
    private const val PREFS = "noor_appearance"
    private const val KEY_ACCENT = "accent_name"

    fun getAccent(context: Context): NoorAccent {
        val name = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_ACCENT, NoorAccent.VIOLET.name)
        return runCatching { NoorAccent.valueOf(name ?: NoorAccent.VIOLET.name) }
            .getOrDefault(NoorAccent.VIOLET)
    }

    fun setAccent(context: Context, accent: NoorAccent) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_ACCENT, accent.name).apply()
    }
}

private fun withAccent(scheme: androidx.compose.material3.ColorScheme, accent: NoorAccent): androidx.compose.material3.ColorScheme {
    if (accent == NoorAccent.VIOLET) return scheme
    val primary = accent.color
    val isDark = scheme.background.luminance() < 0.5f
    return scheme.copy(
        primary = primary,
        onPrimary = Color.White,
        primaryContainer = if (isDark) primary.copy(alpha = 0.26f).compositeOver(scheme.surface)
        else primary.copy(alpha = 0.16f).compositeOver(scheme.surface),
        onPrimaryContainer = if (isDark) Color(0xFFEDEBFF) else primary.copy(alpha = 0.95f).compositeOver(Color.Black),
        secondary = NoorSecondary,
        onSecondary = Color(0xFF06262B)
    )
}

private fun Color.luminance(): Float {
    fun channel(c: Float): Float =
        if (c <= 0.03928f) c / 12.92f else Math.pow(((c + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
    return 0.2126f * channel(red) + 0.7152f * channel(green) + 0.0722f * channel(blue)
}

private fun Color.compositeOver(background: Color): Color {
    val a = alpha
    return Color(
        red = red * a + background.red * (1 - a),
        green = green * a + background.green * (1 - a),
        blue = blue * a + background.blue * (1 - a),
        alpha = 1f
    )
}

private fun noorDarkScheme(
    background: Color = NoorDarkBackground,
    surface: Color = NoorDarkSurface,
    surfaceVariant: Color = NoorDarkSurfaceVariant,
    surfaceHigh: Color = NoorDarkSurfaceHigh,
    outline: Color = NoorDarkOutline
) = darkColorScheme(
    primary = NoorPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2C2758),
    onPrimaryContainer = Color(0xFFE6E2FF),
    secondary = NoorSecondary,
    onSecondary = Color(0xFF06262B),
    secondaryContainer = Color(0xFF123942),
    onSecondaryContainer = Color(0xFFC7F4FC),
    tertiary = NoorTertiary,
    onTertiary = Color(0xFF33240A),
    tertiaryContainer = Color(0xFF3A2D16),
    onTertiaryContainer = Color(0xFFFBE3BC),
    background = background,
    onBackground = NoorDarkOnSurface,
    surface = surface,
    onSurface = NoorDarkOnSurface,
    surfaceVariant = surfaceVariant,
    onSurfaceVariant = NoorDarkOnSurfaceVariant,
    surfaceContainerLowest = background,
    surfaceContainerLow = surface,
    surfaceContainer = surfaceVariant,
    surfaceContainerHigh = surfaceHigh,
    surfaceContainerHighest = surfaceHigh,
    outline = outline,
    outlineVariant = outline.copy(alpha = 0.55f),
    error = NoorErrorDark,
    onError = Color(0xFF3B0A0A),
    errorContainer = Color(0xFF4A1A1A),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val NoorDarkScheme = noorDarkScheme()

private val NoorAmoledScheme = noorDarkScheme(
    background = NoorAmoledBackground,
    surface = NoorAmoledSurface,
    surfaceVariant = NoorAmoledSurfaceVariant,
    surfaceHigh = NoorAmoledSurfaceHigh,
    outline = NoorAmoledOutline
)

private val NoorLightScheme = lightColorScheme(
    primary = NoorPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7E3FF),
    onPrimaryContainer = Color(0xFF231A6B),
    secondary = Color(0xFF0E8FA3),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCDF4FA),
    onSecondaryContainer = Color(0xFF06343C),
    tertiary = Color(0xFF9A6400),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE3B3),
    onTertiaryContainer = Color(0xFF321E00),
    background = NoorLightBackground,
    onBackground = NoorLightOnSurface,
    surface = NoorLightSurface,
    onSurface = NoorLightOnSurface,
    surfaceVariant = NoorLightSurfaceVariant,
    onSurfaceVariant = NoorLightOnSurfaceVariant,
    surfaceContainerLowest = NoorLightSurface,
    surfaceContainerLow = NoorLightBackground,
    surfaceContainer = NoorLightSurfaceVariant,
    surfaceContainerHigh = NoorLightSurfaceHigh,
    surfaceContainerHighest = NoorLightSurfaceHigh,
    outline = NoorLightOutline,
    outlineVariant = NoorLightOutline.copy(alpha = 0.7f),
    error = NoorErrorLight,
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B)
)

@Composable
fun NoorTheme(
    themeMode: MXThemeMode = MXThemeMode.DARK,
    accent: NoorAccent = NoorAccent.VIOLET,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val baseScheme = when (themeMode) {
        MXThemeMode.SYSTEM -> if (systemDark) NoorDarkScheme else NoorLightScheme
        MXThemeMode.DARK -> NoorDarkScheme
        MXThemeMode.AMOLED -> NoorAmoledScheme
        MXThemeMode.LIGHT -> NoorLightScheme
        MXThemeMode.DYNAMIC -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (systemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            if (systemDark) NoorDarkScheme else NoorLightScheme
        }
    }
    // Dynamic color already chooses its own accent; explicit accent presets only apply to
    // non-dynamic themes so Material You keeps working as expected.
    val scheme = if (themeMode == MXThemeMode.DYNAMIC) baseScheme else withAccent(baseScheme, accent)

    MaterialTheme(
        colorScheme = scheme,
        typography = Typography,
        content = content
    )
}

/** Legacy entry point retained for existing previews/tests; maps onto [NoorTheme]. */
@Composable
fun MXPlayerTheme(
    themeMode: MXThemeMode = MXThemeMode.DARK,
    content: @Composable () -> Unit
) {
    NoorTheme(themeMode = themeMode, content = content)
}

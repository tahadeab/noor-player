package com.tahadeab.noorplayer.ui.theme

import androidx.compose.ui.graphics.Color

// Noor Design System — "Warm light on ink" (v2.1 visual identity).
// A cinematic ink base with a single warm amber accent and soft neutral typography.
val NoorPrimary = Color(0xFFE8A94B)
val NoorPrimaryDark = Color(0xFFC9872B)
val NoorSecondary = Color(0xFF7FD4C1)
val NoorTertiary = Color(0xFF8AB4F8)

val NoorDarkBackground = Color(0xFF08090C)
val NoorDarkSurface = Color(0xFF111319)
val NoorDarkSurfaceVariant = Color(0xFF171A22)
val NoorDarkSurfaceHigh = Color(0xFF1F232E)
val NoorDarkOutline = Color(0xFF2C313D)
val NoorDarkOnSurface = Color(0xFFF3EFE7)
val NoorDarkOnSurfaceVariant = Color(0xFF9DA3B0)

val NoorAmoledBackground = Color(0xFF000000)
val NoorAmoledSurface = Color(0xFF0A0B0E)
val NoorAmoledSurfaceVariant = Color(0xFF121419)
val NoorAmoledSurfaceHigh = Color(0xFF1A1D25)
val NoorAmoledOutline = Color(0xFF262A34)

val NoorLightBackground = Color(0xFFF7F4EE)
val NoorLightSurface = Color(0xFFFFFFFF)
val NoorLightSurfaceVariant = Color(0xFFEFEAE0)
val NoorLightSurfaceHigh = Color(0xFFE6E0D4)
val NoorLightOutline = Color(0xFFD3CCBE)
val NoorLightOnSurface = Color(0xFF1A1712)
val NoorLightOnSurfaceVariant = Color(0xFF6B6458)

val NoorErrorDark = Color(0xFFFF8A80)
val NoorErrorLight = Color(0xFFB3261E)

// Selected accent presets offered in Settings → Appearance.
enum class NoorAccent(val labelKey: String, val color: Color) {
    AMBER("accent_amber", NoorPrimary),
    VIOLET("accent_violet", Color(0xFF8B7CF6)),
    CYAN("accent_cyan", Color(0xFF38BDF8)),
    EMERALD("accent_emerald", Color(0xFF34D399)),
    ROSE("accent_rose", Color(0xFFFB7185)),
    SKY("accent_sky", Color(0xFF60A5FA))
}

// Legacy MX color aliases kept so existing components and tests keep compiling against the
// new Noor tokens. Do not add new usages of these names.
val MXIndigoPrimary = NoorPrimary
val MXIndigoPrimaryVariant = NoorPrimaryDark
val MXIndigoAccent = NoorPrimary
val MXAmberAccent = NoorTertiary
val MXEmeraldAccent = NoorSecondary
val MXRoseAccent = Color(0xFFFB7185)

val MXSophisticatedBackground = NoorDarkBackground
val MXSophisticatedSurface = NoorDarkSurface
val MXSophisticatedSurfaceVariant = NoorDarkSurfaceVariant
val MXSophisticatedCardBg = NoorDarkSurface
val MXSophisticatedBorder = NoorDarkOutline

val MXDarkBackground = NoorDarkBackground
val MXDarkSurface = NoorDarkSurface
val MXDarkSurfaceVariant = NoorDarkSurfaceVariant
val MXBluePrimary = NoorPrimary
val MXBluePrimaryVariant = NoorPrimaryDark
val MXCyanAccent = NoorSecondary
val MXGoldAccent = NoorPrimary
val MXGreenAccent = NoorSecondary

val MXTextPrimary = NoorDarkOnSurface
val MXTextSecondary = NoorDarkOnSurfaceVariant
val MXTextMuted = Color(0xFF808897)

val MXCyberBackground = NoorDarkBackground
val MXCyberSurface = NoorDarkSurface
val MXCyberSurfaceVariant = NoorDarkSurfaceVariant
val MXCyberPrimary = NoorPrimary
val MXCyberSecondary = NoorSecondary

val MXSunsetBackground = NoorDarkBackground
val MXSunsetSurface = NoorDarkSurface
val MXSunsetSurfaceVariant = NoorDarkSurfaceVariant
val MXSunsetPrimary = NoorPrimary

val MXAmoledBackground = NoorAmoledBackground
val MXAmoledSurface = NoorAmoledSurface
val MXAmoledSurfaceVariant = NoorAmoledSurfaceVariant

val MXLightBackground = NoorLightBackground
val MXLightSurface = NoorLightSurface
val MXLightSurfaceVariant = NoorLightSurfaceVariant
val MXLightTextPrimary = NoorLightOnSurface
val MXLightTextSecondary = NoorLightOnSurfaceVariant

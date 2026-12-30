package com.tahadeab.noorplayer.ui.theme

import androidx.compose.ui.graphics.Color

// Noor Design System color tokens (v2.0 design language, introduced in M2).
// Calm, premium palette: violet primary, cyan secondary, deep neutral surfaces.
val NoorPrimary = Color(0xFF6C5CE7)
val NoorPrimaryDark = Color(0xFF5B4BD6)
val NoorSecondary = Color(0xFF22D3EE)
val NoorTertiary = Color(0xFFF5B759)

val NoorDarkBackground = Color(0xFF0B0C10)
val NoorDarkSurface = Color(0xFF16181F)
val NoorDarkSurfaceVariant = Color(0xFF1E212B)
val NoorDarkSurfaceHigh = Color(0xFF252936)
val NoorDarkOutline = Color(0xFF343A4A)
val NoorDarkOnSurface = Color(0xFFECEEF4)
val NoorDarkOnSurfaceVariant = Color(0xFFA3AAB9)

val NoorAmoledBackground = Color(0xFF000000)
val NoorAmoledSurface = Color(0xFF0B0C10)
val NoorAmoledSurfaceVariant = Color(0xFF14161D)
val NoorAmoledSurfaceHigh = Color(0xFF1C1F29)
val NoorAmoledOutline = Color(0xFF2A2F3D)

val NoorLightBackground = Color(0xFFF7F8FC)
val NoorLightSurface = Color(0xFFFFFFFF)
val NoorLightSurfaceVariant = Color(0xFFEEF0F7)
val NoorLightSurfaceHigh = Color(0xFFE5E8F2)
val NoorLightOutline = Color(0xFFC9CEDC)
val NoorLightOnSurface = Color(0xFF15171E)
val NoorLightOnSurfaceVariant = Color(0xFF5A6172)

val NoorErrorDark = Color(0xFFFF8A8A)
val NoorErrorLight = Color(0xFFB3261E)

// Selected accent presets offered in Settings → Appearance.
enum class NoorAccent(val labelKey: String, val color: Color) {
    VIOLET("accent_violet", NoorPrimary),
    CYAN("accent_cyan", NoorSecondary),
    EMERALD("accent_emerald", Color(0xFF10B981)),
    AMBER("accent_amber", Color(0xFFF59E0B)),
    ROSE("accent_rose", Color(0xFFF43F5E)),
    SKY("accent_sky", Color(0xFF3B82F6))
}

// Legacy MX color aliases kept so existing components and tests keep compiling against the
// new Noor tokens. Do not add new usages of these names.
val MXIndigoPrimary = NoorPrimary
val MXIndigoPrimaryVariant = NoorPrimaryDark
val MXIndigoAccent = NoorPrimary
val MXAmberAccent = NoorTertiary
val MXEmeraldAccent = NoorSecondary
val MXRoseAccent = Color(0xFFF43F5E)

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
val MXGoldAccent = NoorTertiary
val MXGreenAccent = NoorSecondary

val MXTextPrimary = NoorDarkOnSurface
val MXTextSecondary = NoorDarkOnSurfaceVariant
val MXTextMuted = Color(0xFF7A8294)

val MXCyberBackground = NoorDarkBackground
val MXCyberSurface = NoorDarkSurface
val MXCyberSurfaceVariant = NoorDarkSurfaceVariant
val MXCyberPrimary = NoorPrimary
val MXCyberSecondary = NoorSecondary

val MXSunsetBackground = NoorDarkBackground
val MXSunsetSurface = NoorDarkSurface
val MXSunsetSurfaceVariant = NoorDarkSurfaceVariant
val MXSunsetPrimary = NoorTertiary

val MXAmoledBackground = NoorAmoledBackground
val MXAmoledSurface = NoorAmoledSurface
val MXAmoledSurfaceVariant = NoorAmoledSurfaceVariant

val MXLightBackground = NoorLightBackground
val MXLightSurface = NoorLightSurface
val MXLightSurfaceVariant = NoorLightSurfaceVariant
val MXLightTextPrimary = NoorLightOnSurface
val MXLightTextSecondary = NoorLightOnSurfaceVariant

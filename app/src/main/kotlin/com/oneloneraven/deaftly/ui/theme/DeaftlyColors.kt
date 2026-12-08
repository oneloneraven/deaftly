package com.oneloneraven.deaftly.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class DeaftlyColors(
    val ground: Color,
    val surface: Color,
    val surfaceSunken: Color,
    val ink: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val line: Color,
    val lineStrong: Color,
    val outline: Color,
    val accent: Color,
    val accentStrong: Color,
    val accentSoft: Color,
    val accentTint: Color,
    val onAccent: Color,
    val onAccentMuted: Color,
    val onAccentSoft: Color,
    val personB: Color,
    val onPersonB: Color,
    val onPersonBMuted: Color,
    val personBStrong: Color,
    val onPersonBStrong: Color,
    val personBOutline: Color,
    val highlight: Color,
    val onHighlight: Color,
    val error: Color,
    val onError: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val cardOutline: Color = Color.Transparent,
)

val LightDeaftlyColors =
    DeaftlyColors(
        ground = Color(0xFFF7F6F2),
        surface = Color(0xFFFFFFFF),
        surfaceSunken = Color(0xFFECEAE4),
        ink = Color(0xFF15151A),
        inkSecondary = Color(0xFF45454F),
        inkMuted = Color(0xFF5C5C66),
        line = Color(0xFFE4E2DC),
        lineStrong = Color(0xFFD6D3CB),
        outline = Color(0xFF85837C),
        accent = Color(0xFF6A4596),
        accentStrong = Color(0xFF4E2F75),
        accentSoft = Color(0xFFEFE7F7),
        accentTint = Color(0xFFDACDE7),
        onAccent = Color(0xFFFFFFFF),
        onAccentMuted = Color(0xFFEADCF7),
        onAccentSoft = Color(0xFF6A4596),
        personB = Color(0xFFFFD9B0),
        onPersonB = Color(0xFF2A1A06),
        onPersonBMuted = Color(0xFF5E3A10),
        personBStrong = Color(0xFFE08A2E),
        onPersonBStrong = Color(0xFF2A1A06),
        personBOutline = Color(0xFFB8742C),
        highlight = Color(0xFFFFE15C),
        onHighlight = Color(0xFF15151A),
        error = Color(0xFFB3261E),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFF9DEDC),
        onErrorContainer = Color(0xFF410E0B),
    )

val DarkDeaftlyColors =
    DeaftlyColors(
        ground = Color(0xFF14141A),
        surface = Color(0xFF1E1E26),
        surfaceSunken = Color(0xFF2A2A34),
        ink = Color(0xFFF1F0EC),
        inkSecondary = Color(0xFFCFCFD6),
        inkMuted = Color(0xFFA9A9B3),
        line = Color(0xFF2E2E38),
        lineStrong = Color(0xFF40404C),
        outline = Color(0xFF7E7E8C),
        accent = Color(0xFFC7A8E6),
        accentStrong = Color(0xFFE0CCF4),
        accentSoft = Color(0xFF33264A),
        accentTint = Color(0xFF514069),
        onAccent = Color(0xFF1E1030),
        onAccentMuted = Color(0xFF2A1A40),
        onAccentSoft = Color(0xFFC7A8E6),
        personB = Color(0xFF5C3A17),
        onPersonB = Color(0xFFFFE6CC),
        onPersonBMuted = Color(0xFFFFD9B0),
        personBStrong = Color(0xFFE08A2E),
        onPersonBStrong = Color(0xFF2A1A06),
        personBOutline = Color(0xFFB8742C),
        highlight = Color(0xFFFFE15C),
        onHighlight = Color(0xFF15151A),
        error = Color(0xFFF2B8B5),
        onError = Color(0xFF601410),
        errorContainer = Color(0xFF8C1D18),
        onErrorContainer = Color(0xFFF9DEDC),
    )

val HighContrastLightDeaftlyColors =
    DeaftlyColors(
        ground = Color(0xFFFFFFFF),
        surface = Color(0xFFF2F1EE),
        surfaceSunken = Color(0xFFE6E4DF),
        ink = Color(0xFF000000),
        inkSecondary = Color(0xFF26262B),
        inkMuted = Color(0xFF33333A),
        line = Color(0xFF8A8884),
        lineStrong = Color(0xFF6B6964),
        outline = Color(0xFF4A4844),
        accent = Color(0xFF4A2A70),
        accentStrong = Color(0xFF341A55),
        accentSoft = Color(0xFFEFE7F7),
        accentTint = Color(0xFFD5C9E1),
        onAccent = Color(0xFFFFFFFF),
        onAccentMuted = Color(0xFFF3ECFA),
        onAccentSoft = Color(0xFF341A55),
        personB = Color(0xFFFFD9B0),
        onPersonB = Color(0xFF1F1204),
        onPersonBMuted = Color(0xFF3D2507),
        personBStrong = Color(0xFFF0A050),
        onPersonBStrong = Color(0xFF1F1204),
        personBOutline = Color(0xFF8A5418),
        highlight = Color(0xFFFFE15C),
        onHighlight = Color(0xFF000000),
        error = Color(0xFF8C1D18),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFF9DEDC),
        onErrorContainer = Color(0xFF410E0B),
        cardOutline = Color(0xFF8A8884),
    )

val HighContrastDarkDeaftlyColors =
    DeaftlyColors(
        ground = Color(0xFF000000),
        surface = Color(0xFF141418),
        surfaceSunken = Color(0xFF24242B),
        ink = Color(0xFFFFFFFF),
        inkSecondary = Color(0xFFE8E8EC),
        inkMuted = Color(0xFFD2D2D9),
        line = Color(0xFF6E6E78),
        lineStrong = Color(0xFF8A8A94),
        outline = Color(0xFFA8A8B3),
        accent = Color(0xFFD6BEF0),
        accentStrong = Color(0xFFEDE2FA),
        accentSoft = Color(0xFF2A1D40),
        accentTint = Color(0xFF4C3D63),
        onAccent = Color(0xFF000000),
        onAccentMuted = Color(0xFF1E1030),
        onAccentSoft = Color(0xFFE2D0F5),
        personB = Color(0xFF4A2D10),
        onPersonB = Color(0xFFFFF0E0),
        onPersonBMuted = Color(0xFFFFD9B0),
        personBStrong = Color(0xFFF0A050),
        onPersonBStrong = Color(0xFF000000),
        personBOutline = Color(0xFFD08A3A),
        highlight = Color(0xFFFFE15C),
        onHighlight = Color(0xFF000000),
        error = Color(0xFFFFC9C6),
        onError = Color(0xFF3D0A07),
        errorContainer = Color(0xFF5C120E),
        onErrorContainer = Color(0xFFFFE5E3),
        cardOutline = Color(0xFF8A8A94),
    )

fun deaftlyColors(
    dark: Boolean,
    highContrast: Boolean,
): DeaftlyColors =
    when {
        highContrast && dark -> HighContrastDarkDeaftlyColors
        highContrast -> HighContrastLightDeaftlyColors
        dark -> DarkDeaftlyColors
        else -> LightDeaftlyColors
    }

val LocalDeaftlyColors = staticCompositionLocalOf { LightDeaftlyColors }

fun DeaftlyColors.toMaterialColorScheme(
    dark: Boolean,
    highContrast: Boolean = false,
): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = accentSoft,
        onPrimaryContainer = onAccentSoft,
        inversePrimary = deaftlyColors(!dark, highContrast).accent,
        secondary = personBStrong,
        onSecondary = onPersonBStrong,
        secondaryContainer = personB,
        onSecondaryContainer = onPersonB,
        tertiary = highlight,
        onTertiary = onHighlight,
        tertiaryContainer = highlight,
        onTertiaryContainer = onHighlight,
        background = ground,
        onBackground = ink,
        surface = ground,
        onSurface = ink,
        surfaceVariant = surfaceSunken,
        onSurfaceVariant = inkMuted,
        surfaceTint = accent,
        inverseSurface = ink,
        inverseOnSurface = ground,
        error = error,
        onError = onError,
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer,
        outline = outline,
        outlineVariant = line,
        scrim = Color.Black,
        surfaceBright = surface,
        surfaceDim = ground,
        surfaceContainerLowest = surface,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = surfaceSunken,
        surfaceContainerHighest = surfaceSunken,
    )
}

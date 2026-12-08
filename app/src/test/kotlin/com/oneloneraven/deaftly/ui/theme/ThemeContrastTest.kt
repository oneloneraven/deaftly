package com.oneloneraven.deaftly.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.oneloneraven.deaftly.core.contrast.WcagContrast
import org.junit.Test
import kotlin.test.assertTrue

class ThemeContrastTest {
    private data class ColourPair(
        val name: String,
        val foreground: Color,
        val background: Color,
    )

    private fun tokenPairs(c: DeaftlyColors) =
        listOf(
            ColourPair("ink on ground", c.ink, c.ground),
            ColourPair("ink on surface", c.ink, c.surface),
            ColourPair("ink on surfaceSunken", c.ink, c.surfaceSunken),
            ColourPair("inkSecondary on ground", c.inkSecondary, c.ground),
            ColourPair("inkSecondary on surface", c.inkSecondary, c.surface),
            ColourPair("inkMuted on ground", c.inkMuted, c.ground),
            ColourPair("inkMuted on surface", c.inkMuted, c.surface),
            ColourPair("inkMuted on surfaceSunken", c.inkMuted, c.surfaceSunken),
            ColourPair("ground on ink", c.ground, c.ink),
            ColourPair("accent on ground", c.accent, c.ground),
            ColourPair("accent on surface", c.accent, c.surface),
            ColourPair("accentStrong on ground", c.accentStrong, c.ground),
            ColourPair("accentStrong on surface", c.accentStrong, c.surface),
            ColourPair("onAccent on accent", c.onAccent, c.accent),
            ColourPair("onAccentMuted on accent", c.onAccentMuted, c.accent),
            ColourPair("onAccentSoft on accentSoft", c.onAccentSoft, c.accentSoft),
            ColourPair("accentStrong on accentSoft", c.accentStrong, c.accentSoft),
            ColourPair("ink on accentSoft", c.ink, c.accentSoft),
            ColourPair("onPersonB on personB", c.onPersonB, c.personB),
            ColourPair("onPersonBMuted on personB", c.onPersonBMuted, c.personB),
            ColourPair("onPersonBMuted on surface", c.onPersonBMuted, c.surface),
            ColourPair("onPersonBStrong on personBStrong", c.onPersonBStrong, c.personBStrong),
            ColourPair("onHighlight on highlight", c.onHighlight, c.highlight),
            ColourPair("onError on error", c.onError, c.error),
            ColourPair("onErrorContainer on errorContainer", c.onErrorContainer, c.errorContainer),
        )

    private fun controlBoundaryPairs(c: DeaftlyColors) =
        listOf(
            ColourPair("outline on ground", c.outline, c.ground),
            ColourPair("outline on surface", c.outline, c.surface),
            ColourPair("accent on ground", c.accent, c.ground),
            ColourPair("accent on surface", c.accent, c.surface),
            ColourPair("personBOutline on ground", c.personBOutline, c.ground),
            ColourPair("personBOutline on surface", c.personBOutline, c.surface),
            ColourPair("ink on surface", c.ink, c.surface),
        )

    private fun dividerPairs(c: DeaftlyColors) =
        listOf(
            ColourPair("line on ground", c.line, c.ground),
            ColourPair("line on surface", c.line, c.surface),
            ColourPair("lineStrong on ground", c.lineStrong, c.ground),
            ColourPair("lineStrong on surface", c.lineStrong, c.surface),
            ColourPair("cardOutline on ground", c.cardOutline, c.ground),
        )

    private fun highContrastTextPairs(c: DeaftlyColors) =
        tokenPairs(c) +
            listOf(
                ColourPair("inkSecondary on accentSoft", c.inkSecondary, c.accentSoft),
                ColourPair("accent on accentSoft", c.accent, c.accentSoft),
            )

    private fun materialPairs(
        c: DeaftlyColors,
        dark: Boolean,
        highContrast: Boolean = false,
    ) = c.toMaterialColorScheme(dark, highContrast).let { s ->
        listOf(
            ColourPair("onPrimary on primary", s.onPrimary, s.primary),
            ColourPair("onPrimaryContainer on primaryContainer", s.onPrimaryContainer, s.primaryContainer),
            ColourPair("onSecondary on secondary", s.onSecondary, s.secondary),
            ColourPair("onSecondaryContainer on secondaryContainer", s.onSecondaryContainer, s.secondaryContainer),
            ColourPair("onTertiary on tertiary", s.onTertiary, s.tertiary),
            ColourPair("onTertiaryContainer on tertiaryContainer", s.onTertiaryContainer, s.tertiaryContainer),
            ColourPair("onBackground on background", s.onBackground, s.background),
            ColourPair("onSurface on surface", s.onSurface, s.surface),
            ColourPair("onSurface on surfaceContainer", s.onSurface, s.surfaceContainer),
            ColourPair("onSurface on surfaceContainerHighest", s.onSurface, s.surfaceContainerHighest),
            ColourPair("onSurfaceVariant on surface", s.onSurfaceVariant, s.surface),
            ColourPair("onSurfaceVariant on surfaceVariant", s.onSurfaceVariant, s.surfaceVariant),
            ColourPair("inverseOnSurface on inverseSurface", s.inverseOnSurface, s.inverseSurface),
            ColourPair("inversePrimary on inverseSurface", s.inversePrimary, s.inverseSurface),
            ColourPair("onError on error", s.onError, s.error),
            ColourPair("onErrorContainer on errorContainer", s.onErrorContainer, s.errorContainer),
        )
    }

    private fun assertAllMeetAaa(
        theme: String,
        pairs: List<ColourPair>,
    ) {
        val failures = pairs.filter { ratio(it) < AAA_TEXT }
        assertTrue(failures.isEmpty(), failures.joinToString(prefix = "$theme below 7:1: ") { "${it.name} (%.2f)".format(ratio(it)) })
    }

    private fun ratio(pair: ColourPair) = WcagContrast.contrastRatio(pair.foreground.toArgb(), pair.background.toArgb())

    private fun assertAllMeetAa(
        theme: String,
        pairs: List<ColourPair>,
    ) {
        val failures =
            pairs.filterNot { WcagContrast.meetsAa(it.foreground.toArgb(), it.background.toArgb()) }
        assertTrue(
            failures.isEmpty(),
            failures.joinToString(prefix = "$theme below 4.5:1: ") {
                "${it.name} (%.2f)".format(WcagContrast.contrastRatio(it.foreground.toArgb(), it.background.toArgb()))
            },
        )
    }

    private fun assertAllMeetNonText(
        theme: String,
        pairs: List<ColourPair>,
    ) {
        val failures =
            pairs.filter {
                WcagContrast.contrastRatio(it.foreground.toArgb(), it.background.toArgb()) < WcagContrast.AA_LARGE_TEXT
            }
        assertTrue(
            failures.isEmpty(),
            failures.joinToString(prefix = "$theme below 3:1: ") {
                "${it.name} (%.2f)".format(WcagContrast.contrastRatio(it.foreground.toArgb(), it.background.toArgb()))
            },
        )
    }

    @Test
    fun lightControlBoundariesMeetThreeToOne() = assertAllMeetNonText("light", controlBoundaryPairs(LightDeaftlyColors))

    @Test
    fun darkControlBoundariesMeetThreeToOne() = assertAllMeetNonText("dark", controlBoundaryPairs(DarkDeaftlyColors))

    @Test
    fun materialOutlineIsTheControlBoundaryToken() {
        listOf(false, true).forEach { dark ->
            val colours = if (dark) DarkDeaftlyColors else LightDeaftlyColors
            assertTrue(colours.toMaterialColorScheme(dark).outline == colours.outline)
        }
    }

    @Test
    fun lightTokenPairsMeetAa() = assertAllMeetAa("light", tokenPairs(LightDeaftlyColors))

    @Test
    fun darkTokenPairsMeetAa() = assertAllMeetAa("dark", tokenPairs(DarkDeaftlyColors))

    @Test
    fun lightSchemeMeetsAa() = assertAllMeetAa("light", materialPairs(LightDeaftlyColors, dark = false))

    @Test
    fun darkSchemeMeetsAa() = assertAllMeetAa("dark", materialPairs(DarkDeaftlyColors, dark = true))

    @Test
    fun highContrastLightTextMeetsAaa() = assertAllMeetAaa("light high contrast", highContrastTextPairs(HighContrastLightDeaftlyColors))

    @Test
    fun highContrastDarkTextMeetsAaa() = assertAllMeetAaa("dark high contrast", highContrastTextPairs(HighContrastDarkDeaftlyColors))

    @Test
    fun highContrastLightSchemeMeetsAaa() =
        assertAllMeetAaa("light high contrast", materialPairs(HighContrastLightDeaftlyColors, dark = false, highContrast = true))

    @Test
    fun highContrastDarkSchemeMeetsAaa() =
        assertAllMeetAaa("dark high contrast", materialPairs(HighContrastDarkDeaftlyColors, dark = true, highContrast = true))

    @Test
    fun highContrastLightControlsAndDividersMeetThreeToOne() =
        assertAllMeetNonText(
            "light high contrast",
            controlBoundaryPairs(HighContrastLightDeaftlyColors) + dividerPairs(HighContrastLightDeaftlyColors),
        )

    @Test
    fun highContrastDarkControlsAndDividersMeetThreeToOne() =
        assertAllMeetNonText(
            "dark high contrast",
            controlBoundaryPairs(HighContrastDarkDeaftlyColors) + dividerPairs(HighContrastDarkDeaftlyColors),
        )
}

private const val AAA_TEXT = 7.0

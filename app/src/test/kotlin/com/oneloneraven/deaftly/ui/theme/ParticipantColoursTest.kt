package com.oneloneraven.deaftly.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.contrast.WcagContrast
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ParticipantColoursTest {
    private fun contrast(
        foreground: Color,
        background: Color,
    ) = WcagContrast.contrastRatio(foreground.toArgb(), background.toArgb())

    private val themes = listOf(false to LightDeaftlyColors, true to DarkDeaftlyColors)

    @Test
    fun thePaletteOffersSixColours() {
        assertEquals(6, ColourRole.entries.size)
    }

    @Test
    fun everyColourIsDistinctInBothThemes() {
        themes.forEach { (dark, _) ->
            assertEquals(
                ColourRole.entries.size,
                ColourRole.entries
                    .map { it.colours(dark).fill }
                    .toSet()
                    .size,
                "dark=$dark",
            )
        }
    }

    @Test
    fun textOnEveryFillMeetsFourPointFiveToOneInBothThemes() {
        val failures =
            themes
                .flatMap { (dark, _) ->
                    ColourRole.entries.map { role ->
                        val colours = role.colours(dark)
                        "$role dark=$dark" to contrast(colours.onFill, colours.fill)
                    }
                }.filter { (_, ratio) -> ratio < WcagContrast.AA_NORMAL_TEXT }
        assertTrue(failures.isEmpty(), "Below 4.5:1: $failures")
    }

    @Test
    fun everyFillMeetsThreeToOneOnEachBackgroundInBothThemes() {
        val failures =
            themes
                .flatMap { (dark, c) ->
                    ColourRole.entries.flatMap { role ->
                        listOf("ground" to c.ground, "surface" to c.surface, "sunken" to c.surfaceSunken).map { (name, background) ->
                            "$role on $name dark=$dark" to contrast(role.colours(dark).fill, background)
                        }
                    }
                }.filter { (_, ratio) -> ratio < NON_TEXT }
        assertTrue(failures.isEmpty(), "Below 3:1: $failures")
    }

    private companion object {
        const val NON_TEXT = 3.0
    }
}

package com.oneloneraven.deaftly.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.oneloneraven.deaftly.core.chat.ColourRole

@Immutable
data class ParticipantColours(
    val fill: Color,
    val onFill: Color,
)

private val Ink = Color(0xFF15151A)
private val White = Color(0xFFFFFFFF)

private fun ColourRole.light(): ParticipantColours =
    when (this) {
        ColourRole.Red -> ParticipantColours(Color(0xFFCD001A), White)
        ColourRole.Orange -> ParticipantColours(Color(0xFFDC6204), Ink)
        ColourRole.Gold -> ParticipantColours(Color(0xFFB07D02), Ink)
        ColourRole.Green -> ParticipantColours(Color(0xFF5C9601), Ink)
        ColourRole.Blue -> ParticipantColours(Color(0xFF1961AE), White)
        ColourRole.Indigo -> ParticipantColours(Color(0xFF61007D), White)
    }

private fun ColourRole.dark(): ParticipantColours =
    when (this) {
        ColourRole.Red -> ParticipantColours(Color(0xFFDF262B), White)
        ColourRole.Orange -> ParticipantColours(Color(0xFFEF6A00), Ink)
        ColourRole.Gold -> ParticipantColours(Color(0xFFF2CD00), Ink)
        ColourRole.Green -> ParticipantColours(Color(0xFF79C300), Ink)
        ColourRole.Blue -> ParticipantColours(Color(0xFF3075C3), White)
        ColourRole.Indigo -> ParticipantColours(Color(0xFFA251C1), White)
    }

private val Light = ColourRole.entries.associateWith { it.light() }
private val Dark = ColourRole.entries.associateWith { it.dark() }

fun ColourRole.colours(dark: Boolean): ParticipantColours = checkNotNull((if (dark) Dark else Light)[this])

@Composable
fun ColourRole.colours(): ParticipantColours = colours(LocalDarkTheme.current)

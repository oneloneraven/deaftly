package com.oneloneraven.deaftly.ui.conversation

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.chat.ParticipantId

@Composable
fun Participant.labelled(): Participant =
    namedOr(stringResource(if (id == ParticipantId.A) R.string.chat_name_me else R.string.chat_name_them))

@Composable
fun ColourRole.label(): String =
    stringResource(
        when (this) {
            ColourRole.Red -> R.string.colour_red
            ColourRole.Orange -> R.string.colour_orange
            ColourRole.Gold -> R.string.colour_gold
            ColourRole.Green -> R.string.colour_green
            ColourRole.Blue -> R.string.colour_blue
            ColourRole.Indigo -> R.string.colour_indigo
        },
    )

package com.oneloneraven.deaftly.ui.conversation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.settings.PersonalNames
import com.oneloneraven.deaftly.core.settings.withChatName
import com.oneloneraven.deaftly.ui.components.CheckRow
import com.oneloneraven.deaftly.ui.components.Section
import com.oneloneraven.deaftly.ui.theme.Deaftly

@Composable
internal fun ChatSettings(
    profile: ChatProfile,
    names: PersonalNames,
    sidesSwapped: Boolean,
    onProfile: ((ChatProfile) -> ChatProfile) -> Unit,
    onNames: ((PersonalNames) -> PersonalNames) -> Unit,
    halo: Color? = null,
    preview: @Composable (@Composable () -> Unit) -> Unit = { it() },
) {
    var name by rememberSaveable { mutableStateOf(profile.name.orEmpty()) }
    Section(stringResource(R.string.settings_preview_heading)) {
        preview { ChatPreview(profile.withChatName(names), sidesSwapped) }
    }
    Section(stringResource(R.string.participants_you)) {
        Column(verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space4)) {
            ChatNameLabel()
            if (!names.useFirstNameInChats) {
                ChatNameField(
                    value = name,
                    placeholder = stringResource(R.string.chat_name_me),
                    hint = stringResource(R.string.participants_you_name_hint),
                    onValueChange = {
                        name = limitChatName(it)
                        onProfile { current -> current.copy(name = name) }
                    },
                )
            }
            CheckRow(
                checked = names.useFirstNameInChats,
                label = stringResource(R.string.settings_use_first_name),
                onChange = { value -> onNames { it.copy(useFirstNameInChats = value) } },
            )
        }
        ColourChoices(selected = profile.colour, onChoose = { colour -> onProfile { it.copy(colour = colour) } }, halo = halo)
    }
    Section(stringResource(R.string.participants_other)) {
        Text(
            text = stringResource(R.string.settings_other_colour_hint),
            style = MaterialTheme.typography.bodySmall,
            color = Deaftly.colors.inkSecondary,
        )
        ColourChoices(selected = profile.otherColour, onChoose = { colour -> onProfile { it.copy(otherColour = colour) } }, halo = halo)
    }
}

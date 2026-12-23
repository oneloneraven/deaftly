package com.oneloneraven.deaftly.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.ui.components.ActionLink
import com.oneloneraven.deaftly.ui.components.DeaftlyBottomSheet
import com.oneloneraven.deaftly.ui.components.PrimaryButton
import com.oneloneraven.deaftly.ui.components.SecondaryButton
import com.oneloneraven.deaftly.ui.conversation.ChatNameField
import com.oneloneraven.deaftly.ui.conversation.ChatNameLabel
import com.oneloneraven.deaftly.ui.conversation.ColourChoices
import com.oneloneraven.deaftly.ui.conversation.labelled
import com.oneloneraven.deaftly.ui.conversation.limitChatName
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly

@Composable
fun ParticipantsSheet(
    conversation: Conversation,
    firstNameInChats: String?,
    onUseDifferentName: () -> Unit,
    onChange: (Participant) -> Unit,
    onDone: () -> Unit,
    onOpenTranscribeSettings: (() -> Unit)? = null,
) {
    DeaftlyBottomSheet(title = stringResource(R.string.participants_title), onDismiss = onDone) {
        ParticipantsSheetContent(conversation, onChange, onDone, firstNameInChats, onUseDifferentName, onOpenTranscribeSettings)
    }
}

@Composable
fun ColumnScope.ParticipantsSheetContent(
    conversation: Conversation,
    onChange: (Participant) -> Unit,
    onDone: () -> Unit,
    firstNameInChats: String? = null,
    onUseDifferentName: () -> Unit = {},
    onOpenTranscribeSettings: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space24),
    ) {
        ParticipantSection(
            participant = conversation.participantA,
            heading = stringResource(R.string.participants_you),
            onChange = onChange,
            nameHint = stringResource(R.string.participants_you_name_hint),
            firstNameInChats = firstNameInChats,
            onUseDifferentName = onUseDifferentName,
        )
        ParticipantSection(
            participant = conversation.participantB,
            heading = stringResource(R.string.participants_other),
            onChange = onChange,
            nameHint = stringResource(R.string.participants_other_name_hint),
            colourHint = stringResource(R.string.participants_other_colour_hint),
        )
        if (onOpenTranscribeSettings != null) {
            SecondaryButton(
                text = stringResource(R.string.transcribe_settings),
                onClick = onOpenTranscribeSettings,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    PrimaryButton(text = stringResource(R.string.participants_done), onClick = onDone, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun ParticipantSection(
    participant: Participant,
    heading: String,
    onChange: (Participant) -> Unit,
    nameHint: String,
    firstNameInChats: String? = null,
    onUseDifferentName: () -> Unit = {},
    colourHint: String? = null,
) {
    var text by rememberSaveable(participant.id, firstNameInChats) { mutableStateOf(participant.name.orEmpty()) }
    val fallback =
        participant
            .copy(name = null)
            .labelled()
            .displayName
            .orEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space12)) {
        Text(
            text = heading,
            style = MaterialTheme.typography.titleLarge,
            color = Deaftly.colors.ink,
            modifier = Modifier.semantics { heading() },
        )
        Column(verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space4)) {
            ChatNameLabel()
            if (firstNameInChats != null) {
                FirstNameInUse(firstNameInChats, onUseDifferentName)
            } else {
                ChatNameField(
                    value = text,
                    placeholder = fallback,
                    hint = nameHint,
                    onValueChange = {
                        text = limitChatName(it)
                        onChange(participant.copy(name = text.ifBlank { null }))
                    },
                )
            }
        }
        ColourChoices(
            selected = participant.colour,
            onChoose = { onChange(participant.copy(colour = it)) },
        )
        colourHint?.let { Text(text = it, style = MaterialTheme.typography.bodySmall, color = Deaftly.colors.inkSecondary) }
    }
}

@Composable
private fun FirstNameInUse(
    firstName: String,
    onUseDifferentName: () -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = firstName,
                style = MaterialTheme.typography.bodyLarge,
                color = Deaftly.colors.ink,
                modifier = Modifier.weight(1f),
            )
            ActionLink(
                text = stringResource(R.string.participants_use_different_name),
                icon = DeaftlyIcons.Edit,
                onClick = onUseDifferentName,
            )
        }
        Text(
            text = stringResource(R.string.participants_first_name_in_use),
            style = MaterialTheme.typography.bodySmall,
            color = Deaftly.colors.inkSecondary,
        )
    }
}

package com.oneloneraven.deaftly.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.ui.components.ActionLink
import com.oneloneraven.deaftly.ui.components.DeaftlyBottomSheet
import com.oneloneraven.deaftly.ui.components.PrimaryButton
import com.oneloneraven.deaftly.ui.components.SecondaryButton
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly
import com.oneloneraven.deaftly.ui.theme.colours
import java.text.BreakIterator

const val PARTICIPANT_NAME_MAX_LENGTH = 12

fun limitChatName(name: String): String {
    val characters = BreakIterator.getCharacterInstance().apply { setText(name) }
    var end = 0
    repeat(PARTICIPANT_NAME_MAX_LENGTH) {
        val next = characters.next()
        if (next == BreakIterator.DONE) return name
        end = next
    }
    return name.substring(0, end)
}

private val SwatchSize = 52.dp
private val SwatchRing = 3.dp
private val SwatchOutline = 1.5.dp
private val CheckSize = 24.dp
private val HaloWidth = 2.dp
private val HaloGap = 2.dp

@Composable
fun ParticipantsSheet(
    conversation: Conversation,
    firstNameInChats: String?,
    onUseDifferentName: () -> Unit,
    onChange: (Participant) -> Unit,
    onDone: () -> Unit,
    onOpenVoiceTyping: (() -> Unit)? = null,
) {
    DeaftlyBottomSheet(title = stringResource(R.string.participants_title), onDismiss = onDone) {
        ParticipantsSheetContent(conversation, onChange, onDone, firstNameInChats, onUseDifferentName, onOpenVoiceTyping)
    }
}

@Composable
fun ColumnScope.ParticipantsSheetContent(
    conversation: Conversation,
    onChange: (Participant) -> Unit,
    onDone: () -> Unit,
    firstNameInChats: String? = null,
    onUseDifferentName: () -> Unit = {},
    onOpenVoiceTyping: (() -> Unit)? = null,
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
        if (onOpenVoiceTyping != null) {
            SecondaryButton(
                text = stringResource(R.string.voice_typing_settings),
                onClick = onOpenVoiceTyping,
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
                NameField(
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

@Composable
internal fun ChatNameLabel() {
    Text(
        text = stringResource(R.string.participants_name_label),
        style = MaterialTheme.typography.titleSmall,
        color = Deaftly.colors.ink,
    )
}

@Composable
internal fun NameField(
    value: String,
    placeholder: String,
    hint: String,
    onValueChange: (String) -> Unit,
) {
    val label = stringResource(R.string.participants_name_label)
    LabelledTextField(
        value = value,
        label = null,
        supporting = hint,
        placeholder = placeholder,
        onValueChange = onValueChange,
        modifier = Modifier.semantics { contentDescription = label },
    )
}

@Composable
internal fun LabelledTextField(
    value: String,
    label: String?,
    supporting: String?,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
) {
    val c = Deaftly.colors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = label?.let { { Text(it) } },
        placeholder = placeholder?.let { { Text(it) } },
        supportingText = supporting?.let { { Text(it) } },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium,
        shape = Deaftly.shapes.control,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        colors =
            OutlinedTextFieldDefaults.colors(
                focusedTextColor = c.ink,
                unfocusedTextColor = c.ink,
                focusedContainerColor = c.ground,
                unfocusedContainerColor = c.ground,
                focusedBorderColor = c.accent,
                unfocusedBorderColor = c.outline,
                focusedLabelColor = c.accentStrong,
                unfocusedLabelColor = c.inkMuted,
                focusedPlaceholderColor = c.inkMuted,
                unfocusedPlaceholderColor = c.inkMuted,
                focusedSupportingTextColor = c.inkSecondary,
                unfocusedSupportingTextColor = c.inkSecondary,
                cursorColor = c.accent,
            ),
    )
}

@Composable
internal fun ColourChoices(
    selected: ColourRole,
    onChoose: (ColourRole) -> Unit,
    halo: Color? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space8)) {
        Row(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            ColourRole.entries.forEach { role ->
                Swatch(
                    role = role,
                    selected = role == selected,
                    onClick = { onChoose(role) },
                    halo = halo,
                )
            }
        }
        Text(
            text = stringResource(R.string.participants_colour_selected, selected.label()),
            style = MaterialTheme.typography.bodySmall,
            color = Deaftly.colors.inkSecondary,
        )
    }
}

@Composable
private fun Swatch(
    role: ColourRole,
    selected: Boolean,
    onClick: () -> Unit,
    halo: Color?,
) {
    val colours = role.colours()
    val c = Deaftly.colors
    val name = role.label()
    Box(
        modifier =
            Modifier
                .size(SwatchSize)
                .clip(CircleShape)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .semantics { contentDescription = name }
                .then(halo?.let { Modifier.border(HaloWidth, it, CircleShape).padding(HaloWidth + HaloGap) } ?: Modifier)
                .background(colours.fill, CircleShape)
                .border(if (selected) SwatchRing else SwatchOutline, if (selected) c.ink else c.outline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(DeaftlyIcons.Check, contentDescription = null, modifier = Modifier.size(CheckSize), tint = colours.onFill)
        }
    }
}

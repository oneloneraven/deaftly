package com.oneloneraven.deaftly.ui.conversation

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.chat.Composition
import com.oneloneraven.deaftly.core.chat.Draft
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.chat.SpanStyle
import com.oneloneraven.deaftly.core.settings.ChatTextSize
import com.oneloneraven.deaftly.ui.components.hintedFieldDecorator
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.DISABLED_ALPHA
import com.oneloneraven.deaftly.ui.theme.Deaftly
import com.oneloneraven.deaftly.ui.theme.ParticipantColours
import com.oneloneraven.deaftly.ui.theme.TouchTarget
import com.oneloneraven.deaftly.ui.theme.colours

private val InputMinHeight = 44.dp
internal val ToolbarIcon = 20.dp
private val OnMarkHeight = 4.dp
private val OnMarkInset = 6.dp
private const val MAX_LINES = 4
private const val GLYPH_SP = 18

data class ComposerActions(
    val onInsertTemplate: () -> Unit,
    val onChange: (ParticipantId, Composition) -> Unit,
    val onSend: () -> Unit,
    val onRemoveQuote: () -> Unit = {},
    val onToggleVoice: () -> Unit = {},
    val onCancelEdit: () -> Unit = {},
)

data class VoicePermissionPrompt(
    val blocked: Boolean,
    val onAllow: () -> Unit,
    val onOpenSettings: () -> Unit,
)

@Composable
fun Composer(
    participant: Participant,
    hasSent: Boolean,
    draft: Draft,
    actions: ComposerActions,
    layout: EntryLayout,
    modifier: Modifier = Modifier,
    voice: VoiceTypingState? = null,
    voicePermission: VoicePermissionPrompt? = null,
) {
    val colours = participant.colour.colours()
    val voiceOn = voice?.on == true
    val state = rememberComposerState(participant.id, draft.composition, actions.onChange)
    val canSend = !state.composition.isBlank
    val send = {
        if (canSend) {
            actions.onSend()
        }
    }
    val name = participant.labelled().displayName.orEmpty()
    val textStyle = chatTextStyle(layout.textSize.sp).copy(textAlign = if (layout.onRight) TextAlign.End else TextAlign.Start)
    val hint =
        stringResource(
            if (participant.id == ParticipantId.B &&
                !hasSent
            ) {
                R.string.chat_turn_prompt_other
            } else {
                R.string.chat_composer_hint
            },
        )
    Column(modifier = modifier.fillMaxWidth()) {
        EntryLine(name, colours, layout, Modifier.weight(1f, fill = false)) {
            DraftContext(draft, layout.textSize, layout.onRight, actions)
            if (voiceOn) {
                val live = voice.live.ifBlank { if (voice.listening && !voice.hearing) stringResource(R.string.listen_starting) else "" }
                LiveText(stringResource(R.string.chat_message_from, name, live), live, textStyle)
            } else {
                ComposerField(state, name, colours.fill, textStyle, send, hint = hint)
            }
            voicePermission?.let { VoicePermissionCard(it) }
        }
        val mic: (@Composable () -> Unit)? = voice?.let { { ComposerMic(it, draft, actions, colours) } }
        if (voiceOn) {
            VoiceBar(colours, mic)
        } else {
            EntryToolbar(colours) {
                FormattingButtons(state, actions, colours)
                Spacer(Modifier.weight(1f))
                mic?.invoke()
                SendButton(enabled = canSend, onClick = send, container = colours.fill, content = colours.onFill)
            }
        }
    }
}

data class EntryLayout(
    val textSize: ChatTextSize,
    val onRight: Boolean,
    val gap: Dp,
    val named: Boolean = true,
)

@Composable
internal fun EntryLine(
    name: String,
    colours: ParticipantColours,
    layout: EntryLayout,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val align = if (layout.onRight) Alignment.End else Alignment.Start
    Column(
        modifier = modifier.padding(top = layout.gap, bottom = Deaftly.spacing.space8).fillMaxWidth(),
        horizontalAlignment = align,
        verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space4),
    ) {
        if (layout.named) NameTag(name, colours, layout.onRight)
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Deaftly.spacing.space16),
            horizontalAlignment = align,
            verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space4),
            content = content,
        )
    }
}

@Composable
internal fun LiveText(
    said: String,
    text: String,
    style: TextStyle,
) {
    Text(
        text = text,
        color = Deaftly.colors.inkSecondary,
        style = style.copy(fontStyle = FontStyle.Italic),
        modifier = Modifier.fillMaxWidth().heightIn(min = InputMinHeight).semantics { contentDescription = said },
    )
}

@Composable
private fun ComposerMic(
    voice: VoiceTypingState,
    draft: Draft,
    actions: ComposerActions,
    colours: ParticipantColours,
) {
    MicButton(
        on = voice.on,
        onClick = actions.onToggleVoice,
        container = colours.fill,
        content = colours.onFill,
        enabled = draft.editing == null,
        unavailable = voice.unavailable,
    )
}

@Composable
internal fun PromptLine(
    icon: ImageVector,
    @StringRes text: Int,
    modifier: Modifier = Modifier,
    onRight: Boolean = false,
) {
    val c = Deaftly.colors
    Row(
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Deaftly.spacing.space8, if (onRight) Alignment.End else Alignment.Start),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = c.ink)
        Text(text = stringResource(text), style = MaterialTheme.typography.titleSmall, color = c.ink)
    }
}

@Composable
private fun FormattingButtons(
    state: ComposerState,
    actions: ComposerActions,
    colours: ParticipantColours,
) {
    FormatButton(state, SpanStyle.Bold, R.string.chat_format_bold, colours) {
        Text(
            text = stringResource(R.string.chat_format_glyph_bold),
            fontSize = GLYPH_SP.sp,
            fontWeight = FontWeight.ExtraBold,
            color = it,
        )
    }
    FormatButton(state, SpanStyle.Italic, R.string.chat_format_italic, colours) {
        Text(
            text = stringResource(R.string.chat_format_glyph_italic),
            fontSize = GLYPH_SP.sp,
            fontStyle = FontStyle.Italic,
            fontFamily = FontFamily.Serif,
            color = it,
        )
    }
    FormatButton(state, SpanStyle.Highlight, R.string.chat_format_highlight, colours) {
        Icon(DeaftlyIcons.Highlight, contentDescription = null, modifier = Modifier.size(ToolbarIcon), tint = it)
    }
    ToolbarButton(
        label = stringResource(R.string.chat_insert_template),
        selected = false,
        colours = colours,
        onClick = actions.onInsertTemplate,
    ) {
        Icon(DeaftlyIcons.Template, contentDescription = null, modifier = Modifier.size(ToolbarIcon), tint = it)
    }
}

@Composable
private fun FormatButton(
    state: ComposerState,
    style: SpanStyle,
    label: Int,
    colours: ParticipantColours,
    glyph: @Composable (Color) -> Unit,
) {
    ToolbarButton(
        label = stringResource(label),
        selected = state.composition.isActive(style),
        colours = colours,
        onClick = { state.toggle(style) },
        glyph = glyph,
    )
}

@Composable
private fun ToolbarButton(
    label: String,
    selected: Boolean,
    colours: ParticipantColours,
    onClick: () -> Unit,
    enabled: Boolean = true,
    glyph: @Composable (Color) -> Unit,
) {
    val c = Deaftly.colors
    val stateText = stringResource(if (selected) R.string.chat_format_on else R.string.chat_format_off)
    Box(
        modifier =
            Modifier
                .size(TouchTarget)
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .drawWithContent {
                    drawContent()
                    if (selected) {
                        val inset = OnMarkInset.toPx()
                        val height = OnMarkHeight.toPx()
                        drawRect(colours.fill, Offset(inset, size.height - height), Size(size.width - inset * 2, height))
                    }
                }.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .semantics(mergeDescendants = true) {
                    contentDescription = label
                    this.selected = selected
                    stateDescription = stateText
                },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.clearAndSetSemantics {}) { glyph(c.ink) }
    }
}

@Composable
internal fun SendButton(
    enabled: Boolean,
    onClick: () -> Unit,
    container: Color,
    content: Color,
) {
    val label = stringResource(R.string.chat_send)
    Box(
        modifier =
            Modifier
                .size(TouchTarget)
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .background(container)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(DeaftlyIcons.Send, contentDescription = null, tint = content, modifier = Modifier.size(22.dp))
    }
}

@Composable
internal fun ComposerField(
    state: ComposerState,
    owner: String,
    cursor: Color,
    textStyle: TextStyle,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
    hint: String = stringResource(R.string.chat_composer_hint),
) {
    val c = Deaftly.colors
    val label = stringResource(R.string.chat_composer_label, owner)
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    if (!LocalInspectionMode.current) {
        LifecycleResumeEffect(focus) {
            focus.requestFocus()
            keyboard?.show()
            onPauseOrDispose {}
        }
    }
    BasicTextField(
        state = state.field,
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = InputMinHeight)
                .focusRequester(focus)
                .semantics { contentDescription = label },
        inputTransformation = state.input,
        outputTransformation = state.output,
        textStyle = textStyle.copy(color = c.ink),
        cursorBrush = SolidColor(cursor),
        lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = MAX_LINES),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
        onKeyboardAction = KeyboardActionHandler { onSend() },
        decorator = hintedFieldDecorator(state.field.text.isEmpty(), hint, textStyle, c.inkMuted, InputMinHeight),
    )
}

package com.oneloneraven.deaftly.ui.editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.template.PlaceholderType
import com.oneloneraven.deaftly.core.template.TemplateParser
import com.oneloneraven.deaftly.ui.conversation.MessageField
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly
import com.oneloneraven.deaftly.ui.theme.DeaftlyColors

private const val NO_BREAK_SPACE = ' '
private val MessageTextSize = 20.sp
private val MessageLineHeight = 32.sp
private val MessageMinHeight = 112.dp
private val AddMinHeight = 48.dp
private val AddIconSize = 18.dp

private class TokenTransformation(
    private val colors: DeaftlyColors,
    private val types: Map<String, PlaceholderType>,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val tokens = TemplateParser.tokens(text.text)
        val padded = StringBuilder(text.text)
        tokens.forEach {
            padded[it.start] = NO_BREAK_SPACE
            padded[it.end - 1] = NO_BREAK_SPACE
        }
        val styled =
            buildAnnotatedString {
                append(padded.toString())
                tokens.forEach { addStyle(styleFor(it.key), it.start, it.end) }
            }
        return TransformedText(styled, OffsetMapping.Identity)
    }

    private fun styleFor(key: String): SpanStyle {
        val camera = types[key] == PlaceholderType.Camera
        val (background, content) =
            if (camera) colors.personB to colors.onPersonB else colors.accentSoft to colors.accentStrong
        return SpanStyle(background = background, color = content, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun MessageField(
    draft: EditorDraft,
    onChange: (TextFieldValue) -> Unit,
    onAddPlaceholder: () -> Unit,
    onOpenPlaceholder: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
) {
    val c = Deaftly.colors
    var focused by remember { mutableStateOf(false) }
    val types = draft.placeholders.associate { it.key to it.type }
    val transformation = remember(c, types) { TokenTransformation(c, types) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    BasicTextField(
        value = draft.bodyValue,
        onValueChange = onChange,
        modifier =
            modifier
                .fillMaxWidth()
                .onFocusChanged { focused = it.isFocused }
                .semantics { if (error != null) error(error) },
        textStyle =
            MaterialTheme.typography.bodyLarge.copy(
                fontSize = MessageTextSize,
                lineHeight = MessageLineHeight,
                color = c.ink,
            ),
        cursorBrush = SolidColor(c.accent),
        visualTransformation = transformation,
        onTextLayout = { layout = it },
        decorationBox = { inner ->
            Column(verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space8)) {
                FieldLabel(stringResource(R.string.editor_message))
                FieldFrame(
                    focused = focused,
                    invalid = error != null,
                    minHeight = MessageMinHeight,
                    shape = Deaftly.shapes.cardSmall,
                    alignment = Alignment.TopStart,
                    footer = { AddPlaceholder(onAddPlaceholder) },
                ) {
                    if (draft.body.isEmpty()) {
                        Text(
                            text = stringResource(R.string.editor_message_hint),
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = MessageTextSize, lineHeight = MessageLineHeight),
                            color = c.inkMuted,
                        )
                    }
                    Box(Modifier.placeholderTaps(draft.body, { layout }, onOpenPlaceholder)) { inner() }
                }
                error?.let { FieldError(it) }
            }
        },
    )
}

@Composable
private fun AddPlaceholder(onClick: () -> Unit) {
    val c = Deaftly.colors
    HorizontalDivider(color = c.line)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = AddMinHeight)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = Deaftly.spacing.space16, vertical = Deaftly.spacing.space8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Deaftly.spacing.space8),
    ) {
        Icon(DeaftlyIcons.Plus, contentDescription = null, modifier = Modifier.size(AddIconSize), tint = c.accentStrong)
        Text(
            text = stringResource(R.string.editor_add_placeholder),
            style = MaterialTheme.typography.labelLarge,
            color = c.accentStrong,
        )
    }
}

@Composable
private fun Modifier.placeholderTaps(
    body: String,
    layout: () -> TextLayoutResult?,
    onOpen: (String) -> Unit,
): Modifier {
    val open by rememberUpdatedState(onOpen)
    return pointerInput(body) {
        val tokens = TemplateParser.tokens(body)
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation() }
            val offset = up?.let { layout()?.getOffsetForPosition(it.position) }
            val tapped = tokens.firstOrNull { offset != null && offset > it.start && offset < it.end }
            if (up != null && tapped != null) {
                up.consume()
                open(tapped.key)
            }
        }
    }
}

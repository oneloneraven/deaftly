package com.oneloneraven.deaftly.ui.conversation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.chat.Draft
import com.oneloneraven.deaftly.core.settings.ChatTextSize
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly
import com.oneloneraven.deaftly.ui.theme.TouchTarget

@Composable
internal fun DraftContext(
    draft: Draft,
    textSize: ChatTextSize,
    onRight: Boolean,
    actions: ComposerActions,
) {
    draft.editing?.let { EditingBar(onRight, actions.onCancelEdit) }
    draft.quote?.let { QuotePreview(it.text, textSize, onRight, actions.onRemoveQuote) }
}

@Composable
private fun QuotePreview(
    text: String,
    textSize: ChatTextSize,
    onRight: Boolean,
    onRemove: () -> Unit,
) {
    val description = stringResource(R.string.chat_quote_pending, text)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier =
                Modifier
                    .weight(1f)
                    .semantics(mergeDescendants = true) { contentDescription = description },
        ) {
            QuoteLine(text, textSize, if (onRight) TextAlign.End else TextAlign.Start, onRight)
        }
        CloseButton(stringResource(R.string.chat_quote_remove), onRemove)
    }
}

@Composable
private fun EditingBar(
    onRight: Boolean,
    onCancel: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        PromptLine(DeaftlyIcons.Edit, R.string.chat_editing_message, modifier = Modifier.weight(1f), onRight = onRight)
        CloseButton(stringResource(R.string.chat_cancel_editing), onCancel)
    }
}

@Composable
private fun CloseButton(
    label: String,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(TouchTarget)
                .clip(Deaftly.shapes.controlSmall)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(DeaftlyIcons.Close, contentDescription = null, modifier = Modifier.size(18.dp), tint = Deaftly.colors.ink)
    }
}

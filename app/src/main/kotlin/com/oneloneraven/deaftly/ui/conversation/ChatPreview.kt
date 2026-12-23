package com.oneloneraven.deaftly.ui.conversation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.settings.ChatTextSize
import com.oneloneraven.deaftly.ui.theme.Deaftly

private val FrameBorder = 1.dp

@Composable
fun ChatPreview(
    profile: ChatProfile,
    sidesSwapped: Boolean,
    modifier: Modifier = Modifier,
) {
    val conversation = profile.startConversation()
    val you = conversation.participantA.labelled()
    val them = conversation.participantB.labelled()
    val summary = stringResource(R.string.chat_preview_summary, you.colour.label(), them.colour.label())
    val shape = Deaftly.shapes.control
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(Deaftly.colors.surface, shape)
                .border(FrameBorder, Deaftly.colors.line, shape)
                .padding(vertical = Deaftly.spacing.space16)
                .clearAndSetSemantics { contentDescription = summary },
        verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space16),
    ) {
        PreviewLine(you, stringResource(R.string.chat_preview_yours), you.id.isOnRight(sidesSwapped))
        PreviewLine(them, stringResource(R.string.chat_preview_theirs), them.id.isOnRight(sidesSwapped))
    }
}

@Composable
private fun PreviewLine(
    author: Participant,
    text: String,
    onRight: Boolean,
) {
    ScriptLayout(tag = author, onRight = onRight) {
        ScriptText(AnnotatedString(text), ChatTextSize.Default, if (onRight) TextAlign.End else TextAlign.Start)
    }
}

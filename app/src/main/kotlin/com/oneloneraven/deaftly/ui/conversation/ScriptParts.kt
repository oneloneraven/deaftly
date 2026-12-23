package com.oneloneraven.deaftly.ui.conversation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.settings.ChatTextSize
import com.oneloneraven.deaftly.ui.theme.Deaftly
import com.oneloneraven.deaftly.ui.theme.colours

@Composable
internal fun ScriptLayout(
    tag: Participant?,
    onRight: Boolean,
    modifier: Modifier = Modifier,
    body: @Composable ColumnScope.() -> Unit,
) {
    val alignment = if (onRight) Alignment.End else Alignment.Start
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = alignment,
        verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space4),
    ) {
        tag?.let { NameTag(it.displayName.orEmpty(), it.colour.colours(), onRight) }
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Deaftly.spacing.space16),
            horizontalAlignment = alignment,
            verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space4),
            content = body,
        )
    }
}

@Composable
internal fun ScriptText(
    text: AnnotatedString,
    textSize: ChatTextSize,
    align: TextAlign,
    color: Color = Deaftly.colors.ink,
) {
    Text(text = text, color = color, style = chatTextStyle(textSize.sp), textAlign = align, modifier = Modifier.fillMaxWidth())
}

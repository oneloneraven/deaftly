package com.oneloneraven.deaftly.ui.conversation

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.chat.WordMark

@Composable
internal fun rememberMarkCommands(
    text: String,
    marks: List<WordMark>,
    open: (Int) -> Unit,
): List<MessageCommand> {
    val label = stringResource(R.string.chat_mark_check_action)
    return marks.map { mark -> MessageCommand(label.format(text.substring(mark.start, mark.end))) { open(mark.start) } }
}

@Composable
internal fun markedDescription(
    said: String,
    text: String,
    marks: List<WordMark>,
): String =
    marks
        .filterNot { it.corrected }
        .joinToString(", ") { text.substring(it.start, it.end) }
        .takeIf { it.isNotEmpty() }
        ?.let { stringResource(R.string.chat_message_marked_description, said, it) } ?: said

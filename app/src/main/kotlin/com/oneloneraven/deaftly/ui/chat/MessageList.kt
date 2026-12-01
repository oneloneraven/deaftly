package com.oneloneraven.deaftly.ui.chat

import android.content.ClipData
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.Message
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.chat.RichText
import com.oneloneraven.deaftly.core.settings.ChatTextSize
import com.oneloneraven.deaftly.ui.theme.Deaftly
import com.oneloneraven.deaftly.ui.theme.ParticipantColours
import com.oneloneraven.deaftly.ui.theme.colours
import kotlinx.coroutines.launch

private const val QUOTE_SIZE_RATIO = 0.8f
private const val QUOTE_MAX_LINES = 3
private const val LABEL_TRACKING = 0.04f
private const val LIVE_KEY = "live"
private val QuoteIndent = 12.dp
private val TagCorner = 8.dp
private val TagRim = 1.dp

@Composable
fun MessageList(
    conversation: Conversation,
    textSize: ChatTextSize,
    sidesSwapped: Boolean,
    actions: MessageActions,
    modifier: Modifier = Modifier,
    liveText: String = "",
    editable: (Message) -> Boolean = { false },
) {
    val listState = rememberLazyListState()
    val count = conversation.messages.size
    val live = liveText.isNotBlank()
    val lastItem = if (live) count else count - 1
    if (count == 0 && !live) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.chat_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = Deaftly.colors.inkMuted,
            )
        }
        return
    }
    LaunchedEffect(count, textSize, live) {
        if (lastItem >= 0) listState.animateScrollToItem(lastItem)
    }
    LaunchedEffect(liveText) {
        if (live) listState.scrollToItem(lastItem)
    }
    StayAtEndWhenShrunk(listState, lastItem)
    LazyColumn(
        modifier = modifier.semantics { isTraversalGroup = true },
        state = listState,
        contentPadding = PaddingValues(vertical = Deaftly.spacing.space8),
        verticalArrangement = Arrangement.Bottom,
    ) {
        itemsIndexed(conversation.messages, key = { _, message -> message.id }) { index, message ->
            val run =
                conversation.messages
                    .getOrNull(index - 1)
                    ?.author
                    .runFrom(message.author)
            ScriptMessage(
                message,
                conversation,
                ScriptSide(textSize, message.author.isOnRight(sidesSwapped), run),
                actions,
                editable(message),
            )
        }
        if (live) {
            item(key = LIVE_KEY) {
                val run =
                    conversation.messages
                        .lastOrNull()
                        ?.author
                        .runFrom(ParticipantId.B)
                LiveLine(liveText, count, conversation, ScriptSide(textSize, ParticipantId.B.isOnRight(sidesSwapped), run))
            }
        }
    }
}

private enum class Run { First, Start, Continues }

private fun ParticipantId?.runFrom(author: ParticipantId): Run =
    when (this) {
        null -> Run.First
        author -> Run.Continues
        else -> Run.Start
    }

private data class ScriptSide(
    val textSize: ChatTextSize,
    val onRight: Boolean,
    val run: Run,
)

@Composable
private fun ScriptMessage(
    message: Message,
    conversation: Conversation,
    side: ScriptSide,
    actions: MessageActions,
    editable: Boolean,
) {
    val onRight = side.onRight
    var menuOpen by remember { mutableStateOf(false) }
    val commands = rememberMessageCommands(message, actions, editable)
    val menuLabel = stringResource(R.string.chat_message_actions)
    val author = conversation.participant(message.author).labelled()
    val spoken = stringResource(R.string.chat_message_from, author.displayName.orEmpty(), message.plainText)
    val said = if (message.edited) stringResource(R.string.chat_message_edited_description, spoken) else spoken
    val description = message.quote?.let { stringResource(R.string.chat_message_quoting, it.text, said) } ?: said
    Box {
        ScriptLine(
            message = message,
            author = author,
            side = side,
            modifier =
                Modifier
                    .pointerInput(editable) {
                        detectTapGestures(
                            onTap = { if (editable) actions.onEdit(message.id) else actions.onNotYours() },
                            onLongPress = { menuOpen = true },
                        )
                    }.semantics(mergeDescendants = true) {
                        contentDescription = description
                        traversalIndex = message.id.toFloat()
                        onLongClick(menuLabel) {
                            menuOpen = true
                            true
                        }
                        customActions =
                            commands.map { command ->
                                CustomAccessibilityAction(command.label) {
                                    command.run()
                                    true
                                }
                            }
                    },
        )
        Box(Modifier.align(if (onRight) Alignment.TopEnd else Alignment.TopStart).padding(horizontal = Deaftly.spacing.space16)) {
            MessageMenu(expanded = menuOpen, commands = commands, onDismiss = { menuOpen = false })
        }
    }
}

@Composable
private fun LiveLine(
    text: String,
    index: Int,
    conversation: Conversation,
    side: ScriptSide,
) {
    val author = conversation.participant(ParticipantId.B).labelled()
    val said = stringResource(R.string.chat_message_from, author.displayName.orEmpty(), text)
    ScriptLine(
        message = Message(index, ParticipantId.B, RichText.spans(text.trim()), voiceTyped = true),
        author = author,
        side = side,
        modifier =
            Modifier.semantics(mergeDescendants = true) {
                contentDescription = said
                traversalIndex = index.toFloat()
            },
        pending = true,
    )
}

@Composable
private fun ScriptLine(
    message: Message,
    author: Participant,
    side: ScriptSide,
    modifier: Modifier,
    pending: Boolean = false,
) {
    val (textSize, onRight, run) = side
    val colours = author.colour.colours()
    val align = if (onRight) TextAlign.End else TextAlign.Start
    val gap =
        when (run) {
            Run.First -> 0.dp
            Run.Start -> Deaftly.spacing.space20
            Run.Continues -> Deaftly.spacing.space8
        }
    Column(
        modifier = Modifier.padding(top = gap).then(modifier).fillMaxWidth(),
        horizontalAlignment = if (onRight) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space4),
    ) {
        if (run != Run.Continues) NameTag(author.displayName.orEmpty(), colours, onRight)
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Deaftly.spacing.space16),
            horizontalAlignment = if (onRight) Alignment.End else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space4),
        ) {
            message.quote?.let { QuoteLine(it.text, textSize, align, onRight) }
            MessageText(message, textSize, align, pending)
            if (message.edited) EditedLabel(align)
        }
    }
}

@Composable
private fun NameTag(
    name: String,
    colours: ParticipantColours,
    onRight: Boolean,
) {
    val shape =
        if (onRight) {
            RoundedCornerShape(topStart = TagCorner, bottomStart = TagCorner)
        } else {
            RoundedCornerShape(topEnd = TagCorner, bottomEnd = TagCorner)
        }
    Text(
        text = name.uppercase(),
        color = colours.onStrong,
        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = LABEL_TRACKING.em),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier =
            Modifier
                .background(colours.strong, shape)
                .border(TagRim, colours.label, shape)
                .padding(
                    start = if (onRight) Deaftly.spacing.space10 else Deaftly.spacing.space16,
                    end = if (onRight) Deaftly.spacing.space16 else Deaftly.spacing.space10,
                    top = Deaftly.spacing.space4,
                    bottom = Deaftly.spacing.space4,
                ),
    )
}

@Composable
private fun EditedLabel(align: TextAlign) {
    Text(
        text = stringResource(R.string.chat_message_edited).uppercase(),
        color = Deaftly.colors.inkSecondary,
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = LABEL_TRACKING.em),
        textAlign = align,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun QuoteLine(
    text: String,
    textSize: ChatTextSize,
    align: TextAlign,
    onRight: Boolean,
) {
    Text(
        text = text,
        color = Deaftly.colors.inkMuted,
        style = chatTextStyle((textSize.sp * QUOTE_SIZE_RATIO).toInt()),
        textAlign = align,
        maxLines = QUOTE_MAX_LINES,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth().padding(if (onRight) PaddingValues(end = QuoteIndent) else PaddingValues(start = QuoteIndent)),
    )
}

@Composable
private fun MessageText(
    message: Message,
    textSize: ChatTextSize,
    align: TextAlign,
    pending: Boolean,
) {
    val formatting = rememberChatFormatting()
    Text(
        text = formatting.annotate(message.spans),
        color = if (pending) Deaftly.colors.inkSecondary else Deaftly.colors.ink,
        style = chatTextStyle(textSize.sp).let { if (pending) it.copy(fontStyle = FontStyle.Italic) else it },
        textAlign = align,
        modifier = Modifier.fillMaxWidth(),
    )
}

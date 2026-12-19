package com.oneloneraven.deaftly.ui.chat

import android.content.ClipData
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.Message
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.settings.ChatTextSize
import com.oneloneraven.deaftly.ui.theme.Deaftly
import com.oneloneraven.deaftly.ui.theme.ParticipantColours
import com.oneloneraven.deaftly.ui.theme.colours
import kotlinx.coroutines.launch

private const val QUOTE_SIZE_RATIO = 0.8f
private const val QUOTE_MAX_LINES = 3
private const val LABEL_TRACKING = 0.04f
private val QuoteIndent = 12.dp
private val TagCorner = 8.dp

@Composable
fun MessageList(
    conversation: Conversation,
    textSize: ChatTextSize,
    sidesSwapped: Boolean,
    actions: MessageActions,
    modifier: Modifier = Modifier,
    editable: (Message) -> Boolean = { false },
    editingId: Int? = null,
) {
    val listState = rememberLazyListState()
    val count = conversation.messages.size
    val lastItem = count - 1
    if (count == 0) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.chat_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = Deaftly.colors.inkMuted,
            )
        }
        return
    }
    LaunchedEffect(count, textSize) {
        if (lastItem >= 0) listState.animateScrollToItem(lastItem)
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
                Editability(allowed = editable(message), active = message.id == editingId),
            )
        }
    }
}

fun Conversation.entryGap(): Dp =
    when (messages.lastOrNull()?.author.runFrom(turn)) {
        Run.First -> 0.dp
        Run.Start -> RunStartGap
        Run.Continues -> RunContinueGap
    }

private val RunStartGap = 20.dp
private val RunContinueGap = 8.dp

private enum class Run { First, Start, Continues }

private fun ParticipantId?.runFrom(author: ParticipantId): Run =
    when (this) {
        null -> Run.First
        author -> Run.Continues
        else -> Run.Start
    }

private data class Editability(
    val allowed: Boolean,
    val active: Boolean,
)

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
    editing: Editability,
) {
    val onRight = side.onRight
    val editable = editing.allowed
    val beingEdited = editing.active
    var menuOpen by remember { mutableStateOf(false) }
    var openMark by remember { mutableStateOf<Int?>(null) }
    val commands =
        rememberMessageCommands(message, actions, editable) + rememberMarkCommands(message.plainText, message.marks) { openMark = it }
    val menuLabel = stringResource(R.string.chat_message_actions)
    val author = conversation.participant(message.author).labelled()
    val description = messageDescription(message, author.displayName.orEmpty(), beingEdited)
    Box {
        ScriptLine(
            message = message,
            author = author,
            side = side,
            state =
                LineState(
                    beingEdited = beingEdited,
                    marking =
                        Marking(
                            marks = message.marks,
                            open = openMark,
                            onOpen = { openMark = it },
                            choice =
                                MarkChoice(
                                    replace = { start, word -> actions.onCorrectWord(message.id, start, word) },
                                    keep = { start -> actions.onKeepWord(message.id, start) },
                                ),
                        ),
                ),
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
private fun messageDescription(
    message: Message,
    authorName: String,
    beingEdited: Boolean,
): String {
    val spoken = stringResource(R.string.chat_message_from, authorName, message.plainText)
    val said =
        when {
            beingEdited -> stringResource(R.string.chat_message_being_edited_description, spoken)
            message.edited -> stringResource(R.string.chat_message_edited_description, spoken)
            else -> spoken
        }
    val marked = markedDescription(said, message.plainText, message.marks)
    return message.quote?.let { stringResource(R.string.chat_message_quoting, it.text, marked) } ?: marked
}

private class LineState(
    val beingEdited: Boolean,
    val marking: Marking,
)

@Composable
private fun ScriptLine(
    message: Message,
    author: Participant,
    side: ScriptSide,
    state: LineState,
    modifier: Modifier,
) {
    val (textSize, onRight, run) = side
    val beingEdited = state.beingEdited
    val align = if (onRight) TextAlign.End else TextAlign.Start
    val gap =
        when (run) {
            Run.First -> 0.dp
            Run.Start -> RunStartGap
            Run.Continues -> RunContinueGap
        }
    ScriptLayout(
        tag = author.takeIf { run != Run.Continues },
        onRight = onRight,
        modifier = Modifier.padding(top = gap).then(modifier),
    ) {
        message.quote?.let { QuoteLine(it.text, textSize, align, onRight) }
        MessageText(message, textSize, align, beingEdited, state.marking)
        when {
            beingEdited -> MessageLabel(R.string.chat_message_editing, align)
            message.edited -> MessageLabel(R.string.chat_message_edited, align)
        }
    }
}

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
internal fun NameTag(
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
        color = colours.onFill,
        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = LABEL_TRACKING.em),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier =
            Modifier
                .background(colours.fill, shape)
                .padding(
                    start = if (onRight) Deaftly.spacing.space10 else Deaftly.spacing.space16,
                    end = if (onRight) Deaftly.spacing.space16 else Deaftly.spacing.space10,
                    top = Deaftly.spacing.space4,
                    bottom = Deaftly.spacing.space4,
                ),
    )
}

@Composable
private fun MessageLabel(
    @StringRes text: Int,
    align: TextAlign,
) {
    Text(
        text = stringResource(text).uppercase(),
        color = Deaftly.colors.inkSecondary,
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = LABEL_TRACKING.em),
        textAlign = align,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun QuoteLine(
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
    muted: Boolean,
    marking: Marking,
) {
    val formatting = rememberChatFormatting()
    val text = formatting.annotate(message.spans)
    val color = if (muted) Deaftly.colors.inkMuted else Deaftly.colors.ink
    if (message.marks.isEmpty() || muted) {
        ScriptText(text, textSize, align, color)
    } else {
        MarkedText(text, chatTextStyle(textSize.sp), color, align, marking)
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

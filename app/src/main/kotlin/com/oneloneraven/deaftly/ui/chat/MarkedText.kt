package com.oneloneraven.deaftly.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.chat.Message
import com.oneloneraven.deaftly.core.chat.WordMark
import com.oneloneraven.deaftly.ui.theme.Deaftly

private val WaveLength = 6.dp
private val WaveHeight = 1.5.dp
private val WaveStroke = 1.5.dp
private val DashStroke = 2.dp
private val DashOn = 4.dp
private val DashOff = 3.dp
private val UnderlineGap = 3.dp
private val MenuBorder = 1.dp

internal data class MarkChoice(
    val replace: (start: Int, word: String) -> Unit,
    val keep: (start: Int) -> Unit,
)

internal class Marking(
    val marks: List<WordMark>,
    val open: Int?,
    val onOpen: (Int?) -> Unit,
    val choice: MarkChoice,
)

@Composable
internal fun MarkedText(
    text: AnnotatedString,
    style: TextStyle,
    color: Color,
    align: TextAlign,
    marking: Marking,
) {
    val marks = marking.marks
    val onOpenMark = marking.onOpen
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val unsure = Deaftly.colors.accent
    val corrected = Deaftly.colors.inkMuted
    val density = LocalDensity.current
    Box {
        Text(
            text = text,
            color = color,
            style = style,
            textAlign = align,
            onTextLayout = { layout = it },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .pointerInput(marks) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            val mark = layout?.let { markAt(it, marks, down.position) } ?: return@awaitEachGesture
                            down.consume()
                            waitForUpOrCancellation()?.let { up ->
                                up.consume()
                                onOpenMark(mark.start)
                            }
                        }
                    }.drawBehind {
                        layout?.let { result -> marks.forEach { drawMark(result, it, if (it.corrected) corrected else unsure) } }
                    },
        )
        val open = marks.firstOrNull { it.start == marking.open }
        val anchor =
            open?.let { mark ->
                layout?.let { result ->
                    val box = result.getBoundingBox(mark.start)
                    with(density) { DpOffset(box.left.toDp(), (box.bottom - result.size.height).toDp() + Deaftly.spacing.space4) }
                }
            } ?: DpOffset.Zero
        DropdownMenu(
            expanded = open != null,
            onDismissRequest = { onOpenMark(null) },
            offset = anchor,
            shape = Deaftly.shapes.controlSmall,
            containerColor = Deaftly.colors.surface,
            border = BorderStroke(MenuBorder, Deaftly.colors.line),
        ) {
            if (open != null) MarkMenuItems(open, text.text.substring(open.start, open.end), onOpenMark, marking.choice)
        }
    }
}

@Composable
private fun MarkMenuItems(
    mark: WordMark,
    word: String,
    onOpenMark: (Int?) -> Unit,
    choice: MarkChoice,
) {
    if (mark.alternatives.isNotEmpty()) {
        Text(
            text = stringResource(R.string.chat_mark_might_be),
            color = Deaftly.colors.inkMuted,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = Deaftly.spacing.space16, vertical = Deaftly.spacing.space8),
        )
        mark.alternatives.forEach { alternative ->
            DropdownMenuItem(
                text = { Text(alternative) },
                onClick = {
                    onOpenMark(null)
                    choice.replace(mark.start, alternative)
                },
            )
        }
        HorizontalDivider(color = Deaftly.colors.line)
    }
    DropdownMenuItem(
        text = { Text(stringResource(R.string.chat_mark_keep, word), color = Deaftly.colors.accent) },
        onClick = {
            onOpenMark(null)
            choice.keep(mark.start)
        },
    )
}

private fun markAt(
    layout: TextLayoutResult,
    marks: List<WordMark>,
    position: Offset,
): WordMark? {
    val offset = layout.getOffsetForPosition(position)
    val mark = marks.firstOrNull { offset in it.start until it.end } ?: return null
    val line = layout.getLineForOffset(offset)
    val inside =
        position.y in layout.getLineTop(line)..layout.getLineBottom(line) &&
            position.x in layout.getLineLeft(line)..layout.getLineRight(line)
    return mark.takeIf { inside }
}

private fun DrawScope.drawMark(
    layout: TextLayoutResult,
    mark: WordMark,
    colour: Color,
) {
    val end = mark.end.coerceAtMost(layout.layoutInput.text.length)
    if (mark.start >= end) return
    val firstLine = layout.getLineForOffset(mark.start)
    val lastLine = layout.getLineForOffset(end - 1)
    for (line in firstLine..lastLine) {
        val from = if (line == firstLine) layout.getHorizontalPosition(mark.start, true) else layout.getLineLeft(line)
        val to = if (line == lastLine) layout.getHorizontalPosition(end, true) else layout.getLineRight(line)
        val y = layout.getLineBaseline(line) + UnderlineGap.toPx()
        if (mark.corrected) dashed(minOf(from, to), maxOf(from, to), y, colour) else wavy(minOf(from, to), maxOf(from, to), y, colour)
    }
}

private fun DrawScope.wavy(
    from: Float,
    to: Float,
    y: Float,
    colour: Color,
) {
    val half = WaveLength.toPx() / 2
    val height = WaveHeight.toPx()
    val path = Path().apply { moveTo(from, y) }
    var x = from
    var up = true
    while (x < to) {
        val next = minOf(x + half, to)
        path.quadraticTo((x + next) / 2, if (up) y - height * 2 else y + height * 2, next, y)
        x = next
        up = !up
    }
    drawPath(path, colour, style = Stroke(WaveStroke.toPx()))
}

private fun DrawScope.dashed(
    from: Float,
    to: Float,
    y: Float,
    colour: Color,
) {
    drawLine(
        colour,
        Offset(from, y),
        Offset(to, y),
        strokeWidth = DashStroke.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(DashOn.toPx(), DashOff.toPx())),
    )
}

@Composable
internal fun rememberMarkCommands(
    message: Message,
    open: (Int) -> Unit,
): List<MessageCommand> {
    val label = stringResource(R.string.chat_mark_check_action)
    return message.marks.map { mark ->
        MessageCommand(label.format(message.plainText.substring(mark.start, mark.end))) { open(mark.start) }
    }
}

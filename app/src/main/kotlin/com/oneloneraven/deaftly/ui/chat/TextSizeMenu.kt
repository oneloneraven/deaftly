package com.oneloneraven.deaftly.ui.chat

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.settings.ChatTextSize
import com.oneloneraven.deaftly.ui.components.MenuIcon
import com.oneloneraven.deaftly.ui.conversation.chatTextStyle
import com.oneloneraven.deaftly.ui.conversation.label
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly
import com.oneloneraven.deaftly.ui.theme.TouchTarget

private val MenuBorder = 1.dp
private val GlyphSize = 20.sp
private val LetterColumn = 54.sp

@Composable
fun TextSizeMenu(
    textSize: ChatTextSize,
    onSelect: (ChatTextSize) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val description = stringResource(R.string.chat_text_size)
    val current = stringResource(textSize.label)
    val c = Deaftly.colors
    Box {
        Box(
            modifier =
                Modifier
                    .defaultMinSize(TouchTarget, TouchTarget)
                    .clip(Deaftly.shapes.controlSmall)
                    .clickable(role = Role.DropdownList) { expanded = true }
                    .semantics {
                        contentDescription = description
                        stateDescription = current
                    },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.chat_text_size_glyph),
                style = MaterialTheme.typography.titleMedium.copy(fontSize = GlyphSize),
                color = c.ink,
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = Deaftly.shapes.controlSmall,
            containerColor = c.surface,
            border = BorderStroke(MenuBorder, c.line),
        ) {
            ChatTextSize.entries.forEach { size ->
                DropdownMenuItem(
                    text = { TextSizeLabel(size) },
                    onClick = {
                        expanded = false
                        onSelect(size)
                    },
                    modifier = Modifier.semantics { selected = size == textSize },
                    trailingIcon = if (size == textSize) ({ MenuIcon(DeaftlyIcons.Check) }) else null,
                )
            }
        }
    }
}

@Composable
private fun TextSizeLabel(size: ChatTextSize) {
    val style = chatTextStyle(size.sp).copy(color = Deaftly.colors.ink)
    Row {
        Text(
            text = stringResource(size.letter),
            style = style.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.width(with(LocalDensity.current) { LetterColumn.toDp() }).clearAndSetSemantics {},
        )
        Text(text = stringResource(size.label), style = style)
    }
}

@get:StringRes
private val ChatTextSize.letter: Int
    get() =
        when (this) {
            ChatTextSize.Small -> R.string.chat_text_size_small_letter
            ChatTextSize.Medium -> R.string.chat_text_size_medium_letter
            ChatTextSize.Large -> R.string.chat_text_size_large_letter
            ChatTextSize.ExtraLarge -> R.string.chat_text_size_extra_large_letter
        }

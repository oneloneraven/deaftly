package com.oneloneraven.deaftly.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.ui.theme.Deaftly

private val RowMinHeight = 56.dp
private val ListBorder = 1.dp
private val ContentInset = 48.dp

class RadioChoice(
    val label: String,
    val detail: String,
    val selected: Boolean,
    val onSelect: () -> Unit,
    val content: (@Composable () -> Unit)? = null,
)

@Composable
fun RadioList(
    choices: List<RadioChoice>,
    modifier: Modifier = Modifier,
) {
    val c = Deaftly.colors
    val shape = Deaftly.shapes.control
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(shape)
                .background(c.surface, shape)
                .border(ListBorder, c.outline, shape)
                .selectableGroup(),
    ) {
        choices.forEachIndexed { index, choice ->
            if (index > 0) HorizontalDivider(color = c.line)
            Column(modifier = Modifier.background(if (choice.selected) c.accentSoft else c.surface)) {
                RadioListRow(choice)
                if (choice.selected && choice.content != null) {
                    Box(
                        modifier =
                            Modifier.padding(
                                start = ContentInset,
                                end = Deaftly.spacing.space12,
                                bottom = Deaftly.spacing.space12,
                            ),
                    ) { choice.content() }
                }
            }
        }
    }
}

@Composable
private fun RadioListRow(choice: RadioChoice) {
    val c = Deaftly.colors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = RowMinHeight)
                .selectable(selected = choice.selected, role = Role.RadioButton, onClick = choice.onSelect)
                .padding(horizontal = Deaftly.spacing.space12, vertical = Deaftly.spacing.space10),
        horizontalArrangement = Arrangement.spacedBy(Deaftly.spacing.space12),
    ) {
        RadioButton(
            selected = choice.selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = c.accentStrong, unselectedColor = c.outline),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = choice.label, style = MaterialTheme.typography.titleSmall, color = c.ink)
            Text(text = choice.detail, style = MaterialTheme.typography.bodySmall, color = c.inkSecondary)
        }
    }
}

package com.oneloneraven.deaftly.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly

private val MenuIconSize = 22.dp
private val MenuBorder = 1.dp
private const val HALF_TURN = 180f

class DropDownItem(
    val text: String,
    val selected: Boolean = false,
    val icon: ImageVector? = null,
    val onClick: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DropDown(
    description: String,
    value: String,
    items: List<DropDownItem>,
    modifier: Modifier = Modifier,
) {
    val c = Deaftly.colors
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    .semantics { contentDescription = description },
            textStyle = MaterialTheme.typography.bodyMedium,
            shape = Deaftly.shapes.control,
            trailingIcon = { MenuIcon(DeaftlyIcons.ChevronDown, Modifier.rotate(if (expanded) HALF_TURN else 0f)) },
            colors = dropDownFieldColors(container = c.surface),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = Deaftly.shapes.controlSmall,
            containerColor = c.surface,
            border = BorderStroke(MenuBorder, c.line),
        ) {
            items.forEach { item ->
                val icon = if (item.selected) DeaftlyIcons.Check else item.icon
                DropdownMenuItem(
                    text = { Text(item.text, style = MaterialTheme.typography.bodyMedium, color = c.ink) },
                    onClick = {
                        expanded = false
                        item.onClick()
                    },
                    modifier = Modifier.semantics { selected = item.selected },
                    trailingIcon = icon?.let { { MenuIcon(it) } },
                )
            }
        }
    }
}

@Composable
internal fun MenuIcon(
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    Icon(icon, contentDescription = null, modifier = modifier.size(MenuIconSize), tint = Deaftly.colors.accentStrong)
}

@Composable
internal fun dropDownFieldColors(container: Color): TextFieldColors {
    val c = Deaftly.colors
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = c.ink,
        unfocusedTextColor = c.ink,
        focusedContainerColor = container,
        unfocusedContainerColor = container,
        focusedBorderColor = c.accent,
        unfocusedBorderColor = c.outline,
        focusedLabelColor = c.accentStrong,
        unfocusedLabelColor = c.inkMuted,
        cursorColor = c.accent,
    )
}

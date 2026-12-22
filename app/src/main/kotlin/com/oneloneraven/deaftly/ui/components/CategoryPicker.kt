package com.oneloneraven.deaftly.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly

private val MenuIconSize = 22.dp
private val MenuBorder = 1.dp
private const val HALF_TURN = 180f

@Composable
fun CategoryPicker(
    selected: String,
    categories: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var creating by rememberSaveable { mutableStateOf(false) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space12)) {
        CategoryMenu(
            value = if (creating) stringResource(R.string.template_new_category) else selected,
            selected = selected.takeUnless { creating },
            categories = categories,
            onSelect = {
                creating = false
                onSelect(it)
            },
            onCreate = { creating = true },
        )
        if (creating) NewCategoryField(onSave = onSelect)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryMenu(
    value: String,
    selected: String?,
    categories: List<String>,
    onSelect: (String) -> Unit,
    onCreate: () -> Unit,
) {
    val c = Deaftly.colors
    var expanded by remember { mutableStateOf(false) }
    val description = stringResource(R.string.template_category_heading)
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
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
            colors = categoryFieldColors(),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = Deaftly.shapes.controlSmall,
            containerColor = c.surface,
            border = BorderStroke(MenuBorder, c.line),
        ) {
            categories.forEach { category ->
                val current = category == selected
                DropdownMenuItem(
                    text = { Text(category, style = MaterialTheme.typography.bodyMedium, color = c.ink) },
                    onClick = {
                        expanded = false
                        onSelect(category)
                    },
                    modifier = Modifier.semantics { this.selected = current },
                    trailingIcon = if (current) ({ MenuIcon(DeaftlyIcons.Check) }) else null,
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.template_new_category), style = MaterialTheme.typography.bodyMedium, color = c.ink) },
                onClick = {
                    expanded = false
                    onCreate()
                },
                trailingIcon = { MenuIcon(DeaftlyIcons.Plus) },
            )
        }
    }
}

@Composable
private fun MenuIcon(
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    Icon(icon, contentDescription = null, modifier = modifier.size(MenuIconSize), tint = Deaftly.colors.accentStrong)
}

@Composable
private fun NewCategoryField(onSave: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
        label = { Text(stringResource(R.string.template_category_name)) },
        singleLine = true,
        shape = Deaftly.shapes.control,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { if (name.isNotBlank()) onSave(name) }),
        colors = categoryFieldColors(),
    )
    PrimaryButton(
        text = stringResource(R.string.template_category_save),
        onClick = { onSave(name) },
        modifier = Modifier.fillMaxWidth(),
        enabled = name.isNotBlank(),
    )
}

@Composable
private fun categoryFieldColors(): TextFieldColors {
    val c = Deaftly.colors
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = c.ink,
        unfocusedTextColor = c.ink,
        focusedBorderColor = c.accent,
        unfocusedBorderColor = c.outline,
        focusedLabelColor = c.accentStrong,
        unfocusedLabelColor = c.inkMuted,
        cursorColor = c.accent,
    )
}

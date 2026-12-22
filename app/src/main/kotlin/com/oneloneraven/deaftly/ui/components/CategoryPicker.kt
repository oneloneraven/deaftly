package com.oneloneraven.deaftly.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly

@Composable
fun CategoryPicker(
    selected: String,
    categories: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var creating by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space12)) {
        CategoryMenu(
            selected = selected.takeUnless { creating },
            categories = categories,
            onSelect = {
                creating = false
                onSelect(it)
            },
            onCreate = { creating = true },
        )
        if (creating) {
            val save = { if (name.isNotBlank()) onSelect(name) }
            NewCategoryField(name, onChange = { name = it }, onDone = save)
            PrimaryButton(
                text = stringResource(R.string.template_category_save),
                onClick = save,
                modifier = Modifier.fillMaxWidth(),
                enabled = name.isNotBlank(),
            )
        }
    }
}

@Composable
fun CategoryField(
    value: String,
    categories: List<String>,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var creating by rememberSaveable { mutableStateOf(false) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space12)) {
        CategoryMenu(
            selected = value.takeUnless { creating },
            categories = categories,
            onSelect = {
                creating = false
                onChange(it)
            },
            onCreate = {
                creating = true
                onChange("")
            },
        )
        if (creating) NewCategoryField(value, onChange = onChange)
    }
}

@Composable
private fun CategoryMenu(
    selected: String?,
    categories: List<String>,
    onSelect: (String) -> Unit,
    onCreate: () -> Unit,
) {
    val create = stringResource(R.string.template_new_category)
    DropDown(
        description = stringResource(R.string.template_category_heading),
        value = selected ?: create,
        items =
            categories.map { DropDownItem(it, selected = it == selected) { onSelect(it) } } +
                DropDownItem(create, icon = DeaftlyIcons.Plus, onClick = onCreate),
    )
}

@Composable
private fun NewCategoryField(
    name: String,
    onChange: (String) -> Unit,
    onDone: (() -> Unit)? = null,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    OutlinedTextField(
        value = name,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
        label = { Text(stringResource(R.string.template_category_name)) },
        singleLine = true,
        shape = Deaftly.shapes.control,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = onDone?.let { done -> KeyboardActions(onDone = { done() }) } ?: KeyboardActions.Default,
        colors = dropDownFieldColors(container = Color.Transparent),
    )
}

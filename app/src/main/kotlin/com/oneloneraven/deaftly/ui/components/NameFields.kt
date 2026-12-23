package com.oneloneraven.deaftly.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.settings.PersonalNames
import com.oneloneraven.deaftly.ui.theme.Deaftly

@Composable
internal fun NameFields(
    names: PersonalNames,
    onChange: ((PersonalNames) -> PersonalNames) -> Unit,
) {
    Section(stringResource(R.string.settings_your_name_heading)) {
        Text(
            text = stringResource(R.string.settings_names_hint),
            style = MaterialTheme.typography.bodySmall,
            color = Deaftly.colors.inkSecondary,
        )
        NameInput(names.firstName, stringResource(R.string.settings_first_name_label)) { value ->
            onChange { it.copy(firstName = value) }
        }
        NameInput(names.lastName, stringResource(R.string.settings_last_name_label)) { value ->
            onChange { it.copy(lastName = value) }
        }
        CheckRow(
            checked = names.legalNameDiffers,
            label = stringResource(R.string.settings_legal_name_differs),
            onChange = { value -> onChange { it.copy(legalNameDiffers = value) } },
        )
        if (names.legalNameDiffers) {
            NameInput(names.legalName, stringResource(R.string.settings_legal_name_label)) { value ->
                onChange { it.copy(legalName = value) }
            }
        }
    }
}

@Composable
private fun NameInput(
    initial: String,
    label: String,
    onChange: (String) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    LabelledTextField(
        value = text,
        label = label,
        supporting = null,
        onValueChange = {
            text = it
            onChange(it)
        },
    )
}

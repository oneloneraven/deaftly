package com.oneloneraven.deaftly.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.settings.PersonalNames
import com.oneloneraven.deaftly.core.template.Join
import com.oneloneraven.deaftly.core.template.PersonalField
import com.oneloneraven.deaftly.ui.components.DeaftlyBottomSheet
import com.oneloneraven.deaftly.ui.components.DeaftlyIconButton
import com.oneloneraven.deaftly.ui.components.DropDown
import com.oneloneraven.deaftly.ui.components.DropDownItem
import com.oneloneraven.deaftly.ui.components.LabelledTextField
import com.oneloneraven.deaftly.ui.components.PrimaryButton
import com.oneloneraven.deaftly.ui.components.RadioChoice
import com.oneloneraven.deaftly.ui.components.RadioList
import com.oneloneraven.deaftly.ui.components.labelRes
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly

@Composable
fun PlaceholderSheet(
    draft: EditorDraft,
    names: PersonalNames,
    onEdit: ((EditorDraft) -> EditorDraft) -> Unit,
) {
    DeaftlyBottomSheet(
        title = stringResource(R.string.editor_placeholder_title),
        onDismiss = { onEdit(EditorDraft::closePlaceholder) },
        action = deletePlaceholder(draft, onEdit),
    ) {
        PlaceholderSheetContent(draft, names, onEdit)
    }
}

internal fun deletePlaceholder(
    draft: EditorDraft,
    onEdit: ((EditorDraft) -> EditorDraft) -> Unit,
): (@Composable () -> Unit)? =
    if (draft.adding != null) {
        null
    } else {
        {
            DeaftlyIconButton(
                DeaftlyIcons.Trash,
                stringResource(R.string.editor_delete_placeholder),
                onClick = { onEdit(EditorDraft::deleteSelected) },
            )
        }
    }

@Composable
internal fun ColumnScope.PlaceholderSheetContent(
    draft: EditorDraft,
    names: PersonalNames,
    onEdit: ((EditorDraft) -> EditorDraft) -> Unit,
) {
    val placeholder = draft.selected ?: return
    val update = { transform: (DraftPlaceholder) -> DraftPlaceholder -> onEdit { it.updateSelected(transform) } }
    Column(
        modifier = Modifier.weight(1f, fill = false).imePadding().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space12),
    ) {
        NameField(draft, onEdit)
        LabelledTextField(
            label = stringResource(R.string.editor_placeholder_question),
            value = placeholder.label,
            onValueChange = { value -> update { it.copy(label = value) } },
            hint = stringResource(R.string.editor_placeholder_question_hint),
            imeAction = ImeAction.Done,
        )
        Labelled(stringResource(R.string.editor_filling)) { FillMethods(placeholder, update) }
        ValueCount(placeholder, update)
        Labelled(stringResource(R.string.editor_preview)) { PreviewCard(placeholderPreview(draft, names, previewExamples())) }
    }
    PrimaryButton(
        text = stringResource(R.string.editor_placeholder_done),
        onClick = { onEdit(EditorDraft::closePlaceholder) },
        modifier = Modifier.fillMaxWidth(),
        enabled = draft.keyError == null,
    )
}

@Composable
private fun NameField(
    draft: EditorDraft,
    onEdit: ((EditorDraft) -> EditorDraft) -> Unit,
) {
    val focus = remember { FocusRequester() }
    val adding = draft.adding != null
    if (adding) LaunchedEffect(Unit) { focus.requestFocus() }
    LabelledTextField(
        label = stringResource(R.string.editor_placeholder_name),
        value = draft.keyInput,
        onValueChange = { value -> onEdit { it.renameSelected(value) } },
        modifier = Modifier.focusRequester(focus),
        error = draft.keyError?.takeUnless { adding && it == KeyError.Blank }?.let { stringResource(it.messageRes()) },
    )
}

private fun KeyError.messageRes() =
    when (this) {
        KeyError.Blank -> R.string.editor_error_key_blank
        KeyError.Braces -> R.string.editor_error_key_braces
        KeyError.Taken -> R.string.editor_error_key_taken
    }

@Composable
private fun Labelled(
    label: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space4)) {
        FieldLabel(label)
        content()
    }
}

@Composable
private fun FillMethods(
    placeholder: DraftPlaceholder,
    update: ((DraftPlaceholder) -> DraftPlaceholder) -> Unit,
) {
    RadioList(
        FillMethod.entries.map { method ->
            RadioChoice(
                label = stringResource(method.labelRes),
                detail = stringResource(method.detailRes),
                selected = method == placeholder.fillMethod,
                onSelect = { update { it.filledBy(method) } },
                content =
                    when (method) {
                        FillMethod.PickFromList -> {
                            { OptionsEditor(placeholder.options) { options -> update { it.copy(options = options) } } }
                        }

                        FillMethod.MyName -> {
                            { WhichName(placeholder.fillsWith) { field -> update { it.copy(fillsWith = field) } } }
                        }

                        FillMethod.Type, FillMethod.Scan -> {
                            null
                        }
                    },
            )
        },
    )
}

@Composable
private fun WhichName(
    selected: PersonalField?,
    onSelect: (PersonalField) -> Unit,
) {
    DropDown(
        description = stringResource(R.string.editor_fill_name_which),
        value = selected?.let { stringResource(it.labelRes()) }.orEmpty(),
        items = PersonalField.entries.map { DropDownItem(stringResource(it.labelRes()), selected = it == selected) { onSelect(it) } },
    )
}

@Composable
private fun ValueCount(
    placeholder: DraftPlaceholder,
    update: ((DraftPlaceholder) -> DraftPlaceholder) -> Unit,
) {
    val one = stringResource(R.string.editor_values_one)
    val many = stringResource(R.string.editor_values_many)
    val values = stringResource(R.string.editor_values)
    Labelled(values) {
        DropDown(
            description = values,
            value = if (placeholder.repeatable) many else one,
            items =
                listOf(
                    DropDownItem(one, selected = !placeholder.repeatable) { update { it.copy(repeatable = false) } },
                    DropDownItem(many, selected = placeholder.repeatable) { update { it.copy(repeatable = true) } },
                ),
        )
    }
    if (placeholder.repeatable) {
        val join = stringResource(R.string.editor_join)
        Labelled(join) {
            DropDown(
                description = join,
                value = stringResource(placeholder.join.labelRes()),
                items =
                    Join.entries.map { entry ->
                        DropDownItem(
                            stringResource(entry.labelRes()),
                            selected = entry == placeholder.join,
                        ) { update { it.copy(join = entry) } }
                    },
            )
        }
    }
}

private fun Join.labelRes() =
    when (this) {
        Join.And -> R.string.editor_join_and
        Join.Or -> R.string.editor_join_or
    }

package com.oneloneraven.deaftly.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.navigation.Route
import com.oneloneraven.deaftly.ui.components.ConfirmDialog
import com.oneloneraven.deaftly.ui.components.ConfirmSpec
import com.oneloneraven.deaftly.ui.components.DeaftlyIconButton
import com.oneloneraven.deaftly.ui.components.DeaftlyTopBar
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly

@Composable
fun TemplatesScreen(
    viewModel: HomeViewModel,
    onNavigate: (Route) -> Unit,
    onClose: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val actions =
        remember(viewModel, onNavigate) {
            HomeActions(
                onNavigate,
                viewModel::onQueryChange,
                viewModel::onClearSearch,
                viewModel::onCategorySelected,
                viewModel::setPinned,
                viewModel::movePinned,
                viewModel::setCategory,
                viewModel::delete,
            )
        }
    TemplatesContent(state, actions, onClose)
}

@Composable
fun TemplatesContent(
    state: HomeUiState,
    actions: HomeActions,
    onClose: () -> Unit,
) {
    var optionsFor by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    val all = state.pinned + state.templates
    val optionsTemplate = all.firstOrNull { it.id == optionsFor }
    val deletingTemplate = all.firstOrNull { it.id == deleting }
    val listActions = actions.copy(onDelete = { deleting = it })
    val newTemplate = { actions.onNavigate(Route.Editor()) }
    val screenName = stringResource(R.string.hub_use_template)
    Surface(modifier = Modifier.fillMaxSize().semantics { paneTitle = screenName }) {
        Column(modifier = Modifier.safeDrawingPadding()) {
            DeaftlyTopBar(
                title = null,
                onNavigate = onClose,
                navigationIcon = DeaftlyIcons.Close,
                navigationLabel = stringResource(R.string.close),
                trailing = {
                    DeaftlyIconButton(
                        DeaftlyIcons.NewDocument,
                        stringResource(R.string.home_new_template),
                        onClick = newTemplate,
                    )
                },
            )
            SearchField(state.query, actions.onQueryChange)
            TemplateList(
                state,
                listActions,
                onOpenOptions = { optionsFor = it },
                modifier = Modifier.weight(1f),
            )
        }
    }
    if (optionsTemplate != null) {
        TemplateOptionsSheet(
            template = optionsTemplate,
            categories = state.categories,
            actions =
                optionActions(optionsTemplate.id, state.pinned, actions) {
                    deleting = optionsTemplate.id
                    optionsFor = null
                },
            onDismiss = { optionsFor = null },
        )
    }
    deletingTemplate?.let { template ->
        DeleteTemplateDialog(
            template = template,
            onConfirm = {
                actions.onDelete(template.id)
                deleting = null
            },
            onDismiss = { deleting = null },
        )
    }
}

private fun optionActions(
    id: String,
    pinned: List<HomeTemplate>,
    actions: HomeActions,
    onDelete: () -> Unit,
): TemplateOptionActions {
    val index = pinned.indexOfFirst { it.id == id }
    val position = PinPosition(index, pinned.size).takeIf { index >= 0 }
    return TemplateOptionActions(
        onSetPinned = { actions.onSetPinned(id, it) },
        onSetCategory = { actions.onSetCategory(id, it) },
        onEdit = { actions.onNavigate(Route.Editor(id)) },
        onDelete = onDelete,
        onMoveUp = position?.takeIf { it.canMoveUp }?.let { { actions.onMovePinned(id, it.index - 1) } },
        onMoveDown = position?.takeIf { it.canMoveDown }?.let { { actions.onMovePinned(id, it.index + 1) } },
    )
}

@Composable
private fun DeleteTemplateDialog(
    template: HomeTemplate,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ConfirmDialog(
        spec =
            ConfirmSpec(
                title = stringResource(R.string.editor_delete_title),
                text =
                    stringResource(
                        if (template.builtIn) R.string.editor_delete_builtin_text else R.string.editor_delete_text,
                        template.title,
                    ),
                confirm = stringResource(R.string.editor_delete_confirm),
                dismiss = stringResource(R.string.editor_dialog_cancel),
                destructive = true,
            ),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

@Composable
internal fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    val c = Deaftly.colors
    val focusManager: FocusManager = LocalFocusManager.current
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Deaftly.spacing.space20, vertical = Deaftly.spacing.space4),
        label = { Text(stringResource(R.string.home_search_label)) },
        leadingIcon = { Icon(DeaftlyIcons.Search, contentDescription = null) },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium,
        shape = Deaftly.shapes.control,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        colors =
            OutlinedTextFieldDefaults.colors(
                focusedTextColor = c.ink,
                unfocusedTextColor = c.ink,
                focusedContainerColor = c.surface,
                unfocusedContainerColor = c.surface,
                focusedBorderColor = c.accent,
                unfocusedBorderColor = c.outline,
                focusedLabelColor = c.accentStrong,
                unfocusedLabelColor = c.inkMuted,
                focusedLeadingIconColor = c.accentStrong,
                unfocusedLeadingIconColor = c.inkMuted,
                cursorColor = c.accent,
            ),
    )
}

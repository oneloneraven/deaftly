package com.oneloneraven.deaftly.ui.home

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.ui.components.ActionTiles
import com.oneloneraven.deaftly.ui.components.CardSummary
import com.oneloneraven.deaftly.ui.components.CategoryPicker
import com.oneloneraven.deaftly.ui.components.DeaftlyBottomSheet
import com.oneloneraven.deaftly.ui.components.TileAction
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly

@Composable
fun TemplateOptionsSheet(
    template: HomeTemplate,
    categories: List<String>,
    actions: TemplateOptionActions,
    onDismiss: () -> Unit,
) {
    DeaftlyBottomSheet(title = stringResource(R.string.template_options_title), onDismiss = onDismiss) {
        TemplateOptionsContent(
            template = template,
            categories = categories,
            actions =
                TemplateOptionActions(
                    onSetPinned = {
                        actions.onSetPinned(it)
                        onDismiss()
                    },
                    onSetCategory = {
                        actions.onSetCategory(it)
                        onDismiss()
                    },
                    onEdit = {
                        actions.onEdit()
                        onDismiss()
                    },
                    onDelete = actions.onDelete,
                    onMoveUp = actions.onMoveUp?.let { move -> { move().also { onDismiss() } } },
                    onMoveDown = actions.onMoveDown?.let { move -> { move().also { onDismiss() } } },
                ),
        )
    }
}

data class TemplateOptionActions(
    val onSetPinned: (Boolean) -> Unit,
    val onSetCategory: (String) -> Unit,
    val onEdit: () -> Unit,
    val onDelete: () -> Unit,
    val onMoveUp: (() -> Unit)? = null,
    val onMoveDown: (() -> Unit)? = null,
)

@Composable
fun ColumnScope.TemplateOptionsContent(
    template: HomeTemplate,
    categories: List<String>,
    actions: TemplateOptionActions,
) {
    Column(modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
        CardSummary(
            title = template.title,
            preview = template.preview.map(::toPreviewPart),
            pinned = stringResource(R.string.home_pinned).takeIf { template.pinned },
        )
        Spacer(Modifier.height(Deaftly.spacing.space12))
        ActionTiles(templateActions(template, actions))
        Spacer(Modifier.height(Deaftly.spacing.space24))
        Text(
            text = stringResource(R.string.template_category_heading),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(Deaftly.spacing.space12))
        CategoryPicker(selected = template.category, categories = categories, onSelect = actions.onSetCategory)
    }
}

@Composable
private fun templateActions(
    template: HomeTemplate,
    actions: TemplateOptionActions,
): List<TileAction> {
    val pin = stringResource(if (template.pinned) R.string.template_unpin else R.string.template_pin)
    val canMove = actions.onMoveUp != null || actions.onMoveDown != null
    return listOfNotNull(
        TileAction(DeaftlyIcons.Pin, pin, pin, onClick = { actions.onSetPinned(!template.pinned) }),
        moveAction(DeaftlyIcons.ArrowUp, R.string.template_up, R.string.template_move_up, actions.onMoveUp).takeIf { canMove },
        moveAction(DeaftlyIcons.ArrowDown, R.string.template_down, R.string.template_move_down, actions.onMoveDown).takeIf { canMove },
        TileAction(
            DeaftlyIcons.Edit,
            stringResource(R.string.template_edit_short),
            stringResource(R.string.template_edit),
            onClick = actions.onEdit,
        ),
        TileAction(
            DeaftlyIcons.Trash,
            stringResource(R.string.editor_delete_confirm),
            stringResource(R.string.editor_delete),
            onClick = actions.onDelete,
            destructive = true,
        ),
    )
}

@Composable
private fun moveAction(
    icon: ImageVector,
    @StringRes label: Int,
    @StringRes description: Int,
    onMove: (() -> Unit)?,
) = TileAction(icon, stringResource(label), stringResource(description), onClick = { onMove?.invoke() }, enabled = onMove != null)

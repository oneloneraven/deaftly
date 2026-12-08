package com.oneloneraven.deaftly.ui.home

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.template.RenderedPart
import com.oneloneraven.deaftly.navigation.Route
import com.oneloneraven.deaftly.ui.components.AddCard
import com.oneloneraven.deaftly.ui.components.CategoryChip
import com.oneloneraven.deaftly.ui.components.ListCard
import com.oneloneraven.deaftly.ui.components.PreviewPart
import com.oneloneraven.deaftly.ui.components.SecondaryButton
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly

@Composable
internal fun TemplateList(
    state: HomeUiState,
    actions: HomeActions,
    onOpenOptions: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
    onAddTemplate: (() -> Unit)? = null,
) {
    val listState = rememberLazyListState()
    val drag = rememberPinnedDrag(state.pinned, listState)
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        state = listState,
        contentPadding =
            PaddingValues(
                start = Deaftly.spacing.space20,
                top = Deaftly.spacing.space12,
                end = Deaftly.spacing.space20,
                bottom = Deaftly.spacing.space12,
            ),
        verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space10),
    ) {
        if (state.categories.isNotEmpty()) {
            item(key = "categories") {
                CategoryRow(state, actions.onCategorySelected, Modifier.padding(bottom = Deaftly.spacing.space4))
            }
        }
        if (state.pinned.isNotEmpty()) {
            item(key = "pinned-heading") { SectionHeading(R.string.home_pinned) }
            itemsIndexed(drag.order, key = { _, template -> template.id }) { index, template ->
                PinnedCard(template, PinPosition(index, drag.order.size), drag, actions, onOpenOptions)
            }
        }
        if (state.pinned.isNotEmpty() && state.templates.isNotEmpty()) {
            item(key = "templates-heading") {
                SectionHeading(R.string.home_templates, Modifier.padding(top = Deaftly.spacing.space12))
            }
        }
        if (!state.isLoading && state.pinned.isEmpty() && state.templates.isEmpty()) {
            item(key = "empty") { EmptyState(state.query, actions.onClearSearch) }
        }
        items(state.templates, key = { it.id }) { TemplateCard(it, actions, onOpenOptions) }
        if (onAddTemplate != null && !state.isLoading) {
            item(key = "add") {
                AddCard(stringResource(R.string.templates_add_new), DeaftlyIcons.Plus, onAddTemplate)
            }
        }
    }
}

@Composable
private fun SectionHeading(
    text: Int,
    modifier: Modifier = Modifier,
) {
    Text(
        text = stringResource(text).uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = Deaftly.colors.inkMuted,
        modifier = modifier.semantics { heading() },
    )
}

@Composable
internal fun TemplateCard(
    template: HomeTemplate,
    actions: HomeActions,
    onOpenOptions: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
    position: PinPosition? = null,
    handle: (@Composable () -> Unit)? = null,
) {
    val reorderable = onOpenOptions != null && position != null
    ListCard(
        title = template.title,
        modifier = modifier,
        trailing = handle,
        preview = template.preview.map(::toPreviewPart),
        onClick = { actions.onNavigate(Route.Fill(template.id)) },
        onLongClick = onOpenOptions?.let { open -> { open(template.id) } },
        onLongClickLabel = stringResource(R.string.template_options_label),
        customActions =
            onOpenOptions
                ?.let { open ->
                    optionsActions(template, actions) { open(template.id) } +
                        if (reorderable) moveActions(template.id, position, actions) else emptyList()
                }.orEmpty(),
        pinned =
            position?.let {
                if (reorderable) {
                    stringResource(
                        R.string.template_pinned_position,
                        it.index + 1,
                        it.count,
                    )
                } else {
                    stringResource(R.string.home_pinned)
                }
            },
    )
}

internal data class PinPosition(
    val index: Int,
    val count: Int,
) {
    val canMoveUp: Boolean get() = index > 0
    val canMoveDown: Boolean get() = index < count - 1
}

@Composable
private fun moveActions(
    id: String,
    position: PinPosition,
    actions: HomeActions,
): List<CustomAccessibilityAction> {
    val up = stringResource(R.string.template_move_up)
    val down = stringResource(R.string.template_move_down)
    return listOfNotNull(
        CustomAccessibilityAction(up) {
            actions.onMovePinned(id, position.index - 1)
            true
        }.takeIf { position.canMoveUp },
        CustomAccessibilityAction(down) {
            actions.onMovePinned(id, position.index + 1)
            true
        }.takeIf { position.canMoveDown },
    )
}

@Composable
private fun CategoryRow(
    state: HomeUiState,
    onCategorySelected: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.home_categories)
    Row(
        modifier =
            modifier
                .horizontalScroll(rememberScrollState())
                .selectableGroup()
                .semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(Deaftly.spacing.space8),
    ) {
        CategoryChip(
            label = stringResource(R.string.home_category_all),
            selected = state.selectedCategory == null,
            onClick = { onCategorySelected(null) },
        )
        state.categories.forEach { category ->
            CategoryChip(
                label = category,
                selected = state.selectedCategory == category,
                onClick = { onCategorySelected(category) },
            )
        }
    }
}

@Composable
private fun EmptyState(
    query: String,
    onClearSearch: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = Deaftly.spacing.space16),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space16),
    ) {
        if (query.isBlank()) {
            Text(
                text = stringResource(R.string.home_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = Deaftly.colors.inkSecondary,
                textAlign = TextAlign.Center,
            )
        } else {
            Text(
                text = stringResource(R.string.home_no_results, query.trim()),
                style = MaterialTheme.typography.bodyLarge,
                color = Deaftly.colors.inkSecondary,
                textAlign = TextAlign.Center,
            )
            SecondaryButton(stringResource(R.string.home_clear_search), onClick = onClearSearch)
        }
    }
}

@Composable
private fun optionsActions(
    template: HomeTemplate,
    actions: HomeActions,
    onSetCategory: () -> Unit,
): List<CustomAccessibilityAction> {
    val pinLabel = stringResource(if (template.pinned) R.string.template_unpin else R.string.template_pin)
    val categoryLabel = stringResource(R.string.template_set_category)
    val editLabel = stringResource(R.string.template_edit)
    val deleteLabel = stringResource(R.string.editor_delete)
    return listOf(
        CustomAccessibilityAction(pinLabel) {
            actions.onSetPinned(template.id, !template.pinned)
            true
        },
        CustomAccessibilityAction(categoryLabel) {
            onSetCategory()
            true
        },
        CustomAccessibilityAction(editLabel) {
            actions.onNavigate(Route.Editor(template.id))
            true
        },
        CustomAccessibilityAction(deleteLabel) {
            actions.onDelete(template.id)
            true
        },
    )
}

private fun toPreviewPart(part: RenderedPart): PreviewPart =
    when (part) {
        is RenderedPart.Text -> PreviewPart.Plain(part.text)
        is RenderedPart.Value -> PreviewPart.Plain(part.text)
        is RenderedPart.Unfilled -> PreviewPart.Placeholder(part.label)
    }

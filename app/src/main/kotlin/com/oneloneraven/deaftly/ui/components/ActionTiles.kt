package com.oneloneraven.deaftly.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.ui.theme.DISABLED_ALPHA
import com.oneloneraven.deaftly.ui.theme.Deaftly

private val TileMinHeight = 64.dp
private val TilePadding = 2.dp
private val TileIconSize = 24.dp
private const val WRAPPED_COLUMNS = 3

data class TileAction(
    val icon: ImageVector,
    val label: String,
    val description: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val destructive: Boolean = false,
)

@Composable
fun ActionTiles(
    actions: List<TileAction>,
    modifier: Modifier = Modifier,
) {
    val gap = Deaftly.spacing.space8
    val style = MaterialTheme.typography.labelSmall
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val widest = with(LocalDensity.current) { actions.maxOf { measurer.measure(it.label, style).size.width }.toDp() }
        val fits = { columns: Int -> widest + TilePadding * 2 <= (maxWidth - gap * (columns - 1)) / columns }
        val columns = listOf(actions.size, WRAPPED_COLUMNS, 2).filter { it <= actions.size }.firstOrNull(fits) ?: 1
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            actions.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { ActionTile(it, Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun ActionTile(
    action: TileAction,
    modifier: Modifier,
) {
    val c = Deaftly.colors
    val content = if (action.destructive) c.onErrorContainer else c.ink
    val shape = Deaftly.shapes.controlSmall
    Column(
        modifier =
            modifier
                .heightIn(min = TileMinHeight)
                .alpha(if (action.enabled) 1f else DISABLED_ALPHA)
                .clip(shape)
                .background(if (action.destructive) c.errorContainer else c.accentSoft)
                .clickable(enabled = action.enabled, role = Role.Button, onClick = action.onClick)
                .semantics { contentDescription = action.description }
                .padding(horizontal = TilePadding, vertical = Deaftly.spacing.space8),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space4, Alignment.CenterVertically),
    ) {
        Icon(action.icon, contentDescription = null, modifier = Modifier.size(TileIconSize), tint = content)
        Text(text = action.label, style = MaterialTheme.typography.labelSmall, color = content, textAlign = TextAlign.Center)
    }
}

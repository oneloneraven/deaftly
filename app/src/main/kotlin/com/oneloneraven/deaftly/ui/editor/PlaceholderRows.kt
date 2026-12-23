package com.oneloneraven.deaftly.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.template.PlaceholderType
import com.oneloneraven.deaftly.ui.components.labelRes
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly

private val ChevronSize = 20.dp

@Composable
fun PlaceholderRows(
    placeholders: List<DraftPlaceholder>,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space12)) {
        Text(
            text = stringResource(R.string.editor_placeholders),
            style = MaterialTheme.typography.titleLarge,
            color = Deaftly.colors.ink,
            modifier = Modifier.semantics { heading() },
        )
        placeholders.forEach { PlaceholderRow(it, onClick = { onOpen(it.key) }) }
    }
}

@Composable
private fun PlaceholderRow(
    placeholder: DraftPlaceholder,
    onClick: () -> Unit,
) {
    val c = Deaftly.colors
    val shape = Deaftly.shapes.cardSmall
    val camera = placeholder.type == PlaceholderType.Camera
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(c.surface, shape)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = Deaftly.spacing.space16, vertical = Deaftly.spacing.space14),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Deaftly.spacing.space12),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space4)) {
            Text(
                text = placeholder.key,
                style = MaterialTheme.typography.titleMedium,
                color = if (camera) c.onPersonB else c.accentStrong,
                modifier =
                    Modifier
                        .background(if (camera) c.personB else c.accentSoft)
                        .padding(horizontal = Deaftly.spacing.space4),
            )
            Text(text = placeholder.summary(), style = MaterialTheme.typography.bodySmall, color = c.inkSecondary)
        }
        Icon(DeaftlyIcons.Chevron, contentDescription = null, modifier = Modifier.size(ChevronSize), tint = c.ink)
    }
}

@Composable
private fun DraftPlaceholder.summary(): String {
    val method = stringResource(fillMethod.labelRes)
    val filled =
        fillsWith?.let { stringResource(R.string.editor_fill_name_summary, method, stringResource(it.labelRes()).lowercase()) } ?: method
    return if (repeatable) stringResource(R.string.editor_fill_many_summary, filled) else filled
}

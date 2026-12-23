package com.oneloneraven.deaftly.ui.conversation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly
import com.oneloneraven.deaftly.ui.theme.colours

private val SwatchSize = 52.dp
private val SwatchRing = 3.dp
private val SwatchOutline = 1.5.dp
private val CheckSize = 24.dp
private val HaloWidth = 2.dp
private val HaloGap = 2.dp

@Composable
internal fun ColourChoices(
    selected: ColourRole,
    onChoose: (ColourRole) -> Unit,
    halo: Color? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space8)) {
        Row(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            ColourRole.entries.forEach { role ->
                Swatch(
                    role = role,
                    selected = role == selected,
                    onClick = { onChoose(role) },
                    halo = halo,
                )
            }
        }
        Text(
            text = stringResource(R.string.participants_colour_selected, selected.label()),
            style = MaterialTheme.typography.bodySmall,
            color = Deaftly.colors.inkSecondary,
        )
    }
}

@Composable
private fun Swatch(
    role: ColourRole,
    selected: Boolean,
    onClick: () -> Unit,
    halo: Color?,
) {
    val colours = role.colours()
    val c = Deaftly.colors
    val name = role.label()
    Box(
        modifier =
            Modifier
                .size(SwatchSize)
                .clip(CircleShape)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .semantics { contentDescription = name }
                .then(halo?.let { Modifier.border(HaloWidth, it, CircleShape).padding(HaloWidth + HaloGap) } ?: Modifier)
                .background(colours.fill, CircleShape)
                .border(if (selected) SwatchRing else SwatchOutline, if (selected) c.ink else c.outline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(DeaftlyIcons.Check, contentDescription = null, modifier = Modifier.size(CheckSize), tint = colours.onFill)
        }
    }
}

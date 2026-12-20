package com.oneloneraven.deaftly.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly

private val BarTarget = 48.dp
private const val DOCK_GRADIENT_SOLID_FROM = 0.3f

@Composable
fun DeaftlyTopBar(
    title: String?,
    onNavigate: () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: ImageVector = DeaftlyIcons.Back,
    navigationLabel: String = stringResource(R.string.back),
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = Deaftly.spacing.space12, vertical = Deaftly.spacing.space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DeaftlyIconButton(navigationIcon, navigationLabel, onNavigate)
        if (title != null) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = Deaftly.colors.ink,
                textAlign = TextAlign.Center,
                modifier =
                    Modifier
                        .weight(1f)
                        .padding(horizontal = Deaftly.spacing.space8)
                        .semantics { heading() },
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
        if (trailing != null) {
            Row(
                modifier = Modifier.heightIn(min = BarTarget),
                verticalAlignment = Alignment.CenterVertically,
                content = trailing,
            )
        } else {
            Box(Modifier.size(BarTarget))
        }
    }
}

@Composable
fun BottomDock(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val ground = Deaftly.colors.ground
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0f to ground.copy(alpha = 0f),
                        DOCK_GRADIENT_SOLID_FROM to ground,
                        1f to ground,
                    ),
                ).padding(
                    start = Deaftly.spacing.space20,
                    top = Deaftly.spacing.space14,
                    end = Deaftly.spacing.space20,
                    bottom = Deaftly.spacing.space24,
                ),
        verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space12),
        content = content,
    )
}

@Composable
fun PageTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineMedium,
        color = Deaftly.colors.accent,
        modifier = Modifier.semantics { heading() },
    )
}

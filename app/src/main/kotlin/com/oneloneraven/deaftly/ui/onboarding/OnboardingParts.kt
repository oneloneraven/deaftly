package com.oneloneraven.deaftly.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.ui.theme.BrandInk
import com.oneloneraven.deaftly.ui.theme.BrandLavender
import com.oneloneraven.deaftly.ui.theme.BrandPurple
import com.oneloneraven.deaftly.ui.theme.BrandWhite
import com.oneloneraven.deaftly.ui.theme.BrandYellow
import com.oneloneraven.deaftly.ui.theme.Deaftly
import com.oneloneraven.deaftly.ui.theme.DeaftlyColors
import com.oneloneraven.deaftly.ui.theme.LocalDeaftlyColors
import com.oneloneraven.deaftly.ui.theme.OnPurpleColors

private val PillMinHeight = 56.dp
private val DotSize = 8.dp

@Composable
internal fun OnPurple(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    CompositionLocalProvider(LocalDeaftlyColors provides OnPurpleColors) {
        Box(modifier = modifier.fillMaxSize().background(BrandPurple), content = content)
    }
}

@Composable
internal fun ThemeColours(
    colours: DeaftlyColors,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalDeaftlyColors provides colours, content = content)
}

@Composable
internal fun YellowPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = PillMinHeight),
        shape = Deaftly.shapes.pill,
        colors = ButtonDefaults.buttonColors(containerColor = BrandYellow, contentColor = BrandInk),
    ) {
        Text(text = text, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
internal fun QuietTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    colour: Color = BrandWhite,
) {
    TextButton(onClick = onClick, modifier = modifier, colors = ButtonDefaults.textButtonColors(contentColor = colour)) {
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
internal fun ProgressDots(
    count: Int,
    current: Int,
    modifier: Modifier = Modifier,
    description: String? = null,
) {
    Row(
        modifier = modifier.clearAndSetSemantics { description?.let { contentDescription = it } },
        horizontalArrangement = Arrangement.spacedBy(Deaftly.spacing.space8, Alignment.CenterHorizontally),
    ) {
        repeat(count) { index ->
            Box(
                Modifier
                    .size(DotSize)
                    .background(if (index == current) BrandYellow else BrandLavender, CircleShape),
            )
        }
    }
}

@Composable
internal fun ShrinkToFit(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val placeable = measurables.single().measure(constraints.copy(minWidth = 0, minHeight = 0, maxHeight = Constraints.Infinity))
        val scale =
            minOf(
                1f,
                constraints.maxWidth / placeable.width.coerceAtLeast(1).toFloat(),
                constraints.maxHeight / placeable.height.coerceAtLeast(1).toFloat(),
            )
        layout(constraints.maxWidth, constraints.maxHeight) {
            placeable.placeWithLayer(
                x = (constraints.maxWidth - placeable.width) / 2,
                y = (constraints.maxHeight - placeable.height) / 2,
            ) {
                scaleX = scale
                scaleY = scale
            }
        }
    }
}

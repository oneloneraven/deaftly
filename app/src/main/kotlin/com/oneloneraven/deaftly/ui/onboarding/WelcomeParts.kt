package com.oneloneraven.deaftly.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.ui.components.spoken
import com.oneloneraven.deaftly.ui.icons.RavenLogo
import com.oneloneraven.deaftly.ui.theme.BrandInk
import com.oneloneraven.deaftly.ui.theme.BrandLavender
import com.oneloneraven.deaftly.ui.theme.BrandMist
import com.oneloneraven.deaftly.ui.theme.BrandWhite
import com.oneloneraven.deaftly.ui.theme.BrandYellow
import com.oneloneraven.deaftly.ui.theme.BricolageGrotesque
import com.oneloneraven.deaftly.ui.theme.Deaftly

private val BubbleOverlap = 10.dp
private val BubbleRadius = 24.dp
private val TailRadius = 6.dp
private val WordmarkSize = 64.dp
private val LogoSize = 28.dp
private val BubbleWidth = 228.dp
private val WideBubbleWidth = 260.dp
private val TaglineWidth = 300.dp
private const val DOT_DIAMETER_EM = 0.136f
private const val DOT_GAP_EM = 0.02f
private const val DOT_LIFT_EM = 0.02f

@Composable
internal fun Bubbles(
    motion: WelcomeMotion,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Bubble(
            text = stringResource(R.string.welcome_bubble_deaf),
            colour = BrandWhite,
            width = WideBubbleWidth,
            shape = RoundedCornerShape(BubbleRadius, BubbleRadius, BubbleRadius, TailRadius),
            modifier = Modifier.fromStart(motion, FirstBubbleBeat).align(Alignment.Start),
        )
        Bubble(
            text = stringResource(R.string.welcome_bubble_reply),
            colour = BrandYellow,
            shape = RoundedCornerShape(BubbleRadius, BubbleRadius, TailRadius, BubbleRadius),
            modifier = Modifier.fromEnd(motion, ReplyBubbleBeat).align(Alignment.End).overlapAbove(BubbleOverlap),
        )
    }
}

@Composable
private fun Bubble(
    text: String,
    colour: Color,
    shape: RoundedCornerShape,
    modifier: Modifier,
    width: Dp = BubbleWidth,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = BrandInk,
        modifier =
            modifier
                .width(width)
                .background(colour, shape)
                .padding(horizontal = Deaftly.spacing.space16, vertical = Deaftly.spacing.space12),
    )
}

private fun Modifier.overlapAbove(overlap: Dp): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val shift = overlap.roundToPx()
        layout(placeable.width, (placeable.height - shift).coerceAtLeast(0)) { placeable.place(0, -shift) }
    }

@Composable
internal fun Brand(
    motion: WelcomeMotion,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        WordmarkText(Modifier.rise(motion, WordmarkBeat))
        Text(
            text = stringResource(R.string.welcome_tagline),
            style = MaterialTheme.typography.titleMedium,
            color = BrandMist,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Deaftly.spacing.space8).widthIn(max = TaglineWidth).rise(motion, TaglineBeat),
        )
    }
}

@Composable
private fun WordmarkText(modifier: Modifier) {
    val size = with(LocalDensity.current) { WordmarkSize.toSp() }
    var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    val em = with(LocalDensity.current) { size.toPx() }
    Text(
        text = stringResource(R.string.wordmark),
        style = TextStyle(fontFamily = BricolageGrotesque, fontWeight = FontWeight.ExtraBold, fontSize = size),
        color = BrandWhite,
        onTextLayout = { layoutResult = it },
        modifier =
            modifier
                .semantics { heading() }
                .spoken(stringResource(R.string.wordmark))
                .drawWithContent {
                    drawContent()
                    layoutResult?.let { result ->
                        val radius = em * DOT_DIAMETER_EM / 2
                        val x = result.size.width + em * DOT_GAP_EM + radius
                        val y = result.firstBaseline - em * DOT_LIFT_EM - radius
                        drawCircle(BrandLavender, radius, Offset(x, y))
                    }
                }.padding(end = with(LocalDensity.current) { (em * (DOT_GAP_EM + DOT_DIAMETER_EM)).toDp() }),
    )
}

@Composable
internal fun Byline(modifier: Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Deaftly.spacing.space8, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(RavenLogo, contentDescription = null, tint = BrandLavender, modifier = Modifier.size(LogoSize))
        Text(text = stringResource(R.string.welcome_byline), style = MaterialTheme.typography.labelLarge, color = BrandLavender)
    }
}

package com.oneloneraven.deaftly.ui.onboarding

import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.ui.chat.reducedMotion
import com.oneloneraven.deaftly.ui.components.spoken
import com.oneloneraven.deaftly.ui.icons.RavenLogo
import com.oneloneraven.deaftly.ui.theme.BrandInk
import com.oneloneraven.deaftly.ui.theme.BrandLavender
import com.oneloneraven.deaftly.ui.theme.BrandMist
import com.oneloneraven.deaftly.ui.theme.BrandWhite
import com.oneloneraven.deaftly.ui.theme.BrandYellow
import com.oneloneraven.deaftly.ui.theme.BricolageGrotesque
import com.oneloneraven.deaftly.ui.theme.Deaftly
import kotlin.math.min

private val ContentMaxWidth = 480.dp
private val SplashWidth = 390.dp
private val SplashHeight = 440.dp
private val BubbleOverlap = 10.dp
private val BubbleRadius = 24.dp
private val TailRadius = 6.dp
private val WordmarkGap = 40.dp
private val WordmarkSize = 64.dp
private val BylineGap = 33.dp
private val LogoSize = 28.dp
private val Rise = 24.dp
private val ButtonTravel = 120.dp
private val BubbleWidth = 228.dp
private val WideBubbleWidth = 260.dp
private val TaglineWidth = 300.dp
private const val DOT_DIAMETER_EM = 0.136f
private const val DOT_GAP_EM = 0.02f
private const val DOT_LIFT_EM = 0.02f
private const val TIMELINE_MILLIS = 2600
private val Ease = CubicBezierEasing(a = 0.2f, b = 0.8f, c = 0.2f, d = 1f)

private class Beat(
    val startMillis: Int,
    val durationMillis: Int,
) {
    val endMillis: Int get() = startMillis + durationMillis
}

private val FirstBubble = Beat(startMillis = 200, durationMillis = 700)
private val ReplyBubble = Beat(startMillis = 550, durationMillis = 700)
private val Wordmark = Beat(startMillis = 1100, durationMillis = 600)
private val Tagline = Beat(startMillis = 1350, durationMillis = 600)
private val BylineBeat = Beat(startMillis = 1550, durationMillis = 600)
private val Button = Beat(startMillis = 1700, durationMillis = 600)
private val Skip = Beat(startMillis = 2200, durationMillis = 400)

@Composable
fun WelcomeScreen(
    onGetStarted: () -> Unit,
    onSkip: () -> Unit,
) {
    var played by rememberSaveable { mutableStateOf(false) }
    val still = reducedMotion() || touchExploration()
    val clock = remember { Animatable(if (played || still) TIMELINE_MILLIS.toFloat() else 0f) }
    LaunchedEffect(Unit) {
        clock.animateTo(TIMELINE_MILLIS.toFloat(), tween(TIMELINE_MILLIS - clock.value.toInt(), easing = LinearEasing))
        played = true
    }
    val skipReady by remember { derivedStateOf { clock.value >= Skip.endMillis } }
    val buttonReady by remember { derivedStateOf { clock.value >= Button.endMillis } }
    val progress: (Beat) -> Float = { beat ->
        Ease.transform(((clock.value - beat.startMillis) / beat.durationMillis).coerceIn(0f, 1f))
    }
    // The welcome acts like an image, so it never mirrors.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        OnPurple {
            Column(
                modifier = Modifier.fillMaxSize().safeDrawingPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(modifier = Modifier.weight(1f).widthIn(max = ContentMaxWidth).fillMaxWidth()) {
                    Box(modifier = Modifier.fillMaxWidth().padding(end = Deaftly.spacing.space8), contentAlignment = Alignment.CenterEnd) {
                        QuietTextButton(
                            text = stringResource(R.string.welcome_skip),
                            onClick = onSkip,
                            colour = BrandMist,
                            modifier = Modifier.graphicsLayer { alpha = progress(Skip) }.ignoreTouchesUntil(skipReady),
                        )
                    }
                    SplashScale(Modifier.weight(1f)) { Middle(progress, Modifier.fillMaxSize()) }
                    YellowPillButton(
                        text = stringResource(R.string.welcome_get_started),
                        onClick = onGetStarted,
                        modifier =
                            Modifier
                                .padding(Deaftly.spacing.space20)
                                .graphicsLayer { translationY = (1 - progress(Button)) * ButtonTravel.toPx() }
                                .ignoreTouchesUntil(buttonReady),
                    )
                }
            }
        }
    }
}

@Composable
private fun Middle(
    progress: (Beat) -> Float,
    modifier: Modifier,
) {
    BoxWithConstraints(modifier = modifier) {
        val travel = with(LocalDensity.current) { maxWidth.toPx() }
        val fromStart: (Beat) -> Modifier = { beat ->
            Modifier.graphicsLayer { translationX = -(1 - progress(beat)) * travel }
        }
        val fromEnd: (Beat) -> Modifier = { beat ->
            Modifier.graphicsLayer { translationX = (1 - progress(beat)) * travel }
        }
        val rise: (Beat) -> Modifier = { beat ->
            Modifier.graphicsLayer {
                alpha = progress(beat)
                translationY = (1 - progress(beat)) * Rise.toPx()
            }
        }
        Column(
            modifier =
                Modifier
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = Deaftly.spacing.space20),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(Modifier)
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Bubble(
                    text = stringResource(R.string.welcome_bubble_deaf),
                    colour = BrandWhite,
                    width = WideBubbleWidth,
                    shape = RoundedCornerShape(BubbleRadius, BubbleRadius, BubbleRadius, TailRadius),
                    modifier = fromStart(FirstBubble).align(Alignment.Start),
                )
                Bubble(
                    text = stringResource(R.string.welcome_bubble_reply),
                    colour = BrandYellow,
                    shape = RoundedCornerShape(BubbleRadius, BubbleRadius, TailRadius, BubbleRadius),
                    modifier = fromEnd(ReplyBubble).align(Alignment.End).overlapAbove(BubbleOverlap),
                )
                WordmarkText(Modifier.padding(top = WordmarkGap).then(rise(Wordmark)))
                Text(
                    text = stringResource(R.string.welcome_tagline),
                    style = MaterialTheme.typography.titleMedium,
                    color = BrandMist,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = Deaftly.spacing.space8).widthIn(max = TaglineWidth).then(rise(Tagline)),
                )
            }
            Byline(rise(BylineBeat))
        }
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

// A splash scales as a whole so its line breaks match on every screen; only Skip and Get started follow text size.
@Composable
private fun SplashScale(
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val scaled = Density(density.density * min(maxWidth / SplashWidth, maxHeight / SplashHeight), fontScale = 1f)
        CompositionLocalProvider(LocalDensity provides scaled) {
            Box(modifier = Modifier.width(SplashWidth).fillMaxHeight()) { content() }
        }
    }
}

@Composable
private fun Byline(modifier: Modifier) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = Deaftly.spacing.space20, bottom = BylineGap).then(modifier),
        horizontalArrangement = Arrangement.spacedBy(Deaftly.spacing.space8, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(RavenLogo, contentDescription = null, tint = BrandLavender, modifier = Modifier.size(LogoSize))
        Text(text = stringResource(R.string.welcome_byline), style = MaterialTheme.typography.labelLarge, color = BrandLavender)
    }
}

@Composable
private fun touchExploration(): Boolean {
    val context = LocalContext.current
    return remember { context.getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true }
}

private fun Modifier.ignoreTouchesUntil(ready: Boolean): Modifier =
    if (ready) {
        this
    } else {
        pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
            }
        }
    }

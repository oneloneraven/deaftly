package com.oneloneraven.deaftly.ui.onboarding

import android.view.accessibility.AccessibilityManager
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.ui.components.reducedMotion
import com.oneloneraven.deaftly.ui.theme.BrandMist
import com.oneloneraven.deaftly.ui.theme.Deaftly
import kotlin.math.min

private const val EXIT_MILLIS = TIMELINE_MILLIS / 2
private val PortraitMaxWidth = 480.dp
private val LandscapeMaxWidth = 960.dp
private val SplashWidth = 390.dp
private val PortraitSplashHeight = 440.dp
private val BubblesHeight = 200.dp
private val BrandHeight = 260.dp
private val WordmarkGap = 40.dp
private val BylineGap = 33.dp
private val LandscapeBylineGap = 24.dp

internal class SplashCopy(
    @param:StringRes val deaf: Int,
    @param:StringRes val reply: Int,
    @param:StringRes val tagline: Int,
    @param:StringRes val button: Int,
)

private val WelcomeCopy =
    SplashCopy(R.string.welcome_bubble_deaf, R.string.welcome_bubble_reply, R.string.welcome_tagline, R.string.welcome_get_started)

private val AllSetCopy =
    SplashCopy(R.string.all_set_bubble_deaf, R.string.all_set_bubble_reply, R.string.all_set_tagline, R.string.all_set_start)

private class SplashActions(
    val onButton: () -> Unit,
    val onSkip: (() -> Unit)?,
    val skipReady: Boolean,
    val buttonReady: Boolean,
)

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
    val skipReady by remember { derivedStateOf { clock.value >= SkipBeat.endMillis } }
    val buttonReady by remember { derivedStateOf { clock.value >= ButtonBeat.endMillis } }
    Splash({ clock.value }, WelcomeCopy, SplashActions(onGetStarted, onSkip, skipReady, buttonReady))
}

@Composable
fun AllSetScreen(onStart: () -> Unit) {
    val still = reducedMotion() || touchExploration()
    val clock = remember { Animatable(TIMELINE_MILLIS.toFloat()) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(leaving) {
        if (leaving) {
            if (!still) clock.animateTo(0f, tween(EXIT_MILLIS, easing = LinearEasing))
            onStart()
        }
    }
    Splash({ clock.value }, AllSetCopy, SplashActions({ leaving = true }, onSkip = null, skipReady = false, buttonReady = !leaving))
}

@Composable
private fun Splash(
    clock: () -> Float,
    copy: SplashCopy,
    actions: SplashActions,
) {
    // The splash acts like an image, so it never mirrors.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        OnPurple {
            BoxWithConstraints(modifier = Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
                val motion = WelcomeMotion(clock = clock, travel = constraints.maxWidth.toFloat())
                if (maxWidth > maxHeight) LandscapeSplash(motion, copy, actions) else PortraitSplash(motion, copy, actions)
            }
        }
    }
}

@Composable
private fun PortraitSplash(
    motion: WelcomeMotion,
    copy: SplashCopy,
    actions: SplashActions,
) {
    Column(modifier = Modifier.fillMaxHeight().widthIn(max = PortraitMaxWidth).fillMaxWidth()) {
        SkipButton(motion, actions)
        SplashScale(Modifier.weight(1f), SplashWidth, PortraitSplashHeight) {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = Deaftly.spacing.space20),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(Modifier)
                Column(modifier = Modifier.fillMaxWidth()) {
                    Bubbles(motion, copy)
                    Brand(motion, copy, Modifier.padding(top = WordmarkGap))
                }
                Byline(Modifier.padding(top = Deaftly.spacing.space20, bottom = BylineGap).rise(motion, BylineBeat))
            }
        }
        MainButton(motion, copy, actions)
    }
}

@Composable
private fun LandscapeSplash(
    motion: WelcomeMotion,
    copy: SplashCopy,
    actions: SplashActions,
) {
    Row(modifier = Modifier.fillMaxHeight().widthIn(max = LandscapeMaxWidth).fillMaxWidth()) {
        SplashScale(Modifier.weight(1f).fillMaxHeight(), SplashWidth, BubblesHeight) {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = Deaftly.spacing.space20),
                verticalArrangement = Arrangement.Center,
            ) { Bubbles(motion, copy) }
        }
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            SkipButton(motion, actions)
            SplashScale(Modifier.weight(1f), SplashWidth, BrandHeight) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = Deaftly.spacing.space20),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Brand(motion, copy)
                    Byline(Modifier.padding(top = LandscapeBylineGap).rise(motion, BylineBeat))
                }
            }
            MainButton(motion, copy, actions)
        }
    }
}

@Composable
private fun SkipButton(
    motion: WelcomeMotion,
    actions: SplashActions,
) {
    Box(modifier = Modifier.fillMaxWidth().padding(end = Deaftly.spacing.space8), contentAlignment = Alignment.CenterEnd) {
        val onSkip = actions.onSkip
        if (onSkip != null) {
            QuietTextButton(
                text = stringResource(R.string.welcome_skip),
                onClick = onSkip,
                colour = BrandMist,
                modifier = Modifier.fadeIn(motion, SkipBeat).ignoreTouchesUntil(actions.skipReady),
            )
        } else {
            QuietTextButton(text = stringResource(R.string.welcome_skip), onClick = {
            }, colour = BrandMist, modifier = Modifier.alpha(0f).clearAndSetSemantics {})
        }
    }
}

@Composable
private fun MainButton(
    motion: WelcomeMotion,
    copy: SplashCopy,
    actions: SplashActions,
) {
    YellowPillButton(
        text = stringResource(copy.button),
        onClick = actions.onButton,
        modifier =
            Modifier
                .padding(Deaftly.spacing.space20)
                .fromBottom(motion, ButtonBeat)
                .ignoreTouchesUntil(actions.buttonReady),
    )
}

// A splash scales as a whole so its line breaks match on every screen; only Skip and Get started follow text size.
@Composable
private fun SplashScale(
    modifier: Modifier,
    designWidth: Dp,
    designHeight: Dp,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val scaled = Density(density.density * min(maxWidth / designWidth, maxHeight / designHeight), fontScale = 1f)
        CompositionLocalProvider(LocalDensity provides scaled) {
            Box(modifier = Modifier.width(designWidth).fillMaxHeight()) { content() }
        }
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

package com.oneloneraven.deaftly.ui.onboarding

import android.view.accessibility.AccessibilityManager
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.ui.chat.reducedMotion
import com.oneloneraven.deaftly.ui.theme.BrandMist
import com.oneloneraven.deaftly.ui.theme.Deaftly
import kotlin.math.min

private val PortraitMaxWidth = 480.dp
private val LandscapeMaxWidth = 960.dp
private val SplashWidth = 390.dp
private val PortraitSplashHeight = 440.dp
private val BubblesHeight = 200.dp
private val BrandHeight = 260.dp
private val WordmarkGap = 40.dp
private val BylineGap = 33.dp
private val LandscapeBylineGap = 24.dp

private class WelcomeActions(
    val onGetStarted: () -> Unit,
    val onSkip: () -> Unit,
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
    val actions = WelcomeActions(onGetStarted, onSkip, skipReady, buttonReady)
    // The welcome acts like an image, so it never mirrors.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        OnPurple {
            BoxWithConstraints(modifier = Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
                val motion = WelcomeMotion(clock = { clock.value }, travel = constraints.maxWidth.toFloat())
                if (maxWidth > maxHeight) LandscapeWelcome(motion, actions) else PortraitWelcome(motion, actions)
            }
        }
    }
}

@Composable
private fun PortraitWelcome(
    motion: WelcomeMotion,
    actions: WelcomeActions,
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
                    Bubbles(motion)
                    Brand(motion, Modifier.padding(top = WordmarkGap))
                }
                Byline(Modifier.padding(top = Deaftly.spacing.space20, bottom = BylineGap).rise(motion, BylineBeat))
            }
        }
        GetStartedButton(motion, actions)
    }
}

@Composable
private fun LandscapeWelcome(
    motion: WelcomeMotion,
    actions: WelcomeActions,
) {
    Row(modifier = Modifier.fillMaxHeight().widthIn(max = LandscapeMaxWidth).fillMaxWidth()) {
        SplashScale(Modifier.weight(1f).fillMaxHeight(), SplashWidth, BubblesHeight) {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = Deaftly.spacing.space20),
                verticalArrangement = Arrangement.Center,
            ) { Bubbles(motion) }
        }
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            SkipButton(motion, actions)
            SplashScale(Modifier.weight(1f), SplashWidth, BrandHeight) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = Deaftly.spacing.space20),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Brand(motion)
                    Byline(Modifier.padding(top = LandscapeBylineGap).rise(motion, BylineBeat))
                }
            }
            GetStartedButton(motion, actions)
        }
    }
}

@Composable
private fun SkipButton(
    motion: WelcomeMotion,
    actions: WelcomeActions,
) {
    Box(modifier = Modifier.fillMaxWidth().padding(end = Deaftly.spacing.space8), contentAlignment = Alignment.CenterEnd) {
        QuietTextButton(
            text = stringResource(R.string.welcome_skip),
            onClick = actions.onSkip,
            colour = BrandMist,
            modifier = Modifier.fadeIn(motion, SkipBeat).ignoreTouchesUntil(actions.skipReady),
        )
    }
}

@Composable
private fun GetStartedButton(
    motion: WelcomeMotion,
    actions: WelcomeActions,
) {
    YellowPillButton(
        text = stringResource(R.string.welcome_get_started),
        onClick = actions.onGetStarted,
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

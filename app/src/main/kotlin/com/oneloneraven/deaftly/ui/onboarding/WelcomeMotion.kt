package com.oneloneraven.deaftly.ui.onboarding

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

private val Rise = 24.dp
private val ButtonTravel = 120.dp
private val Ease = CubicBezierEasing(a = 0.2f, b = 0.8f, c = 0.2f, d = 1f)

internal class Beat(
    val startMillis: Int,
    val durationMillis: Int,
) {
    val endMillis: Int get() = startMillis + durationMillis
}

internal val FirstBubbleBeat = Beat(startMillis = 200, durationMillis = 700)
internal val ReplyBubbleBeat = Beat(startMillis = 550, durationMillis = 700)
internal val WordmarkBeat = Beat(startMillis = 1100, durationMillis = 600)
internal val TaglineBeat = Beat(startMillis = 1350, durationMillis = 600)
internal val BylineBeat = Beat(startMillis = 1550, durationMillis = 600)
internal val ButtonBeat = Beat(startMillis = 1700, durationMillis = 600)
internal val SkipBeat = Beat(startMillis = 2200, durationMillis = 400)
internal const val TIMELINE_MILLIS = 2600

internal class WelcomeMotion(
    private val clock: () -> Float,
    val travel: Float,
) {
    fun progress(beat: Beat): Float = Ease.transform(((clock() - beat.startMillis) / beat.durationMillis).coerceIn(0f, 1f))
}

internal fun Modifier.fromStart(
    motion: WelcomeMotion,
    beat: Beat,
): Modifier = graphicsLayer { translationX = -(1 - motion.progress(beat)) * motion.travel }

internal fun Modifier.fromEnd(
    motion: WelcomeMotion,
    beat: Beat,
): Modifier = graphicsLayer { translationX = (1 - motion.progress(beat)) * motion.travel }

internal fun Modifier.rise(
    motion: WelcomeMotion,
    beat: Beat,
): Modifier =
    graphicsLayer {
        alpha = motion.progress(beat)
        translationY = (1 - motion.progress(beat)) * Rise.toPx()
    }

internal fun Modifier.fadeIn(
    motion: WelcomeMotion,
    beat: Beat,
): Modifier = graphicsLayer { alpha = motion.progress(beat) }

internal fun Modifier.fromBottom(
    motion: WelcomeMotion,
    beat: Beat,
): Modifier = graphicsLayer { translationY = (1 - motion.progress(beat)) * ButtonTravel.toPx() }

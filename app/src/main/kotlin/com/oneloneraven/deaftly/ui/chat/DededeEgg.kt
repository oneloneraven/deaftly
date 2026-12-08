package com.oneloneraven.deaftly.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.pow

private const val CHEAT_CODE = "^^dedede^^"
private const val TICK_MILLIS = 60L
private const val WARM_UP_DIVISOR = 16
private const val MAX_STEP_DIVISOR = 8
private const val SLACK = 0.05f
private const val CALM_PULSE_TICKS = 3
private const val KLAXON_START_GAP_MILLIS = 120f
private const val KLAXON_SPEED_UP = 0.85f
private const val KLAXON_MIN_GAP_MILLIS = 25L
private const val KLAXON_STEPS_PER_LEVEL = 2
private const val KLAXON_CUT_MILLIS = 300L
private const val MAX_LENGTH = 6000
private const val CRITICAL_MASS = 0.5f
private const val CRITICAL_MASS_FADES = 0.9f
private const val BREACH_MILLIS = 4000L
private const val GROWTH_STARTS_MILLIS = 1000L
private const val CRITICAL_MASS_MILLIS = 5000L
private const val FULL_MILLIS = 9500L
private const val EXCEEDED_MILLIS = 2200L
private const val BUZZ_MILLIS = 800L
private const val BUZZ_GAP_MILLIS = 25L

/**
 * An easter egg. An early build of voice typing once transcribed an endless "Dedededede…"
 * that filled the screen and pushed the controls out of reach, and it became a team in-joke.
 * Sending `^^dedede^^` in Side by side replays it as a show: nothing is recorded or saved,
 * the text stops growing once it fills the screen, and a tap or Back clears it.
 */
class DededeCheat {
    private val running = MutableStateFlow(false)
    val active: StateFlow<Boolean> = running

    fun claims(text: String): Boolean = text.trim() == CHEAT_CODE

    fun start() {
        running.value = true
    }

    fun end() {
        running.value = false
    }
}

private val KlaxonLevels =
    listOf(
        HapticFeedbackType.SegmentFrequentTick,
        HapticFeedbackType.SegmentTick,
        HapticFeedbackType.KeyboardTap,
        HapticFeedbackType.ContextClick,
        HapticFeedbackType.Confirm,
        HapticFeedbackType.LongPress,
    )

internal enum class DededeBanner { Breach, CriticalMass, Exceeded }

@Stable
internal class DededeShow {
    var length by mutableIntStateOf(1)
        private set
    var banner by mutableStateOf<DededeBanner?>(DededeBanner.Breach)
        private set
    var broken by mutableStateOf(false)
        private set
    private var fullness by mutableFloatStateOf(0f)
    private var startHeight = 0

    val text: String
        get() =
            buildString(length) {
                repeat(this@DededeShow.length) {
                    append(
                        if (it == 0) {
                            'D'
                        } else if (it % 2 == 1) {
                            'e'
                        } else {
                            'd'
                        },
                    )
                }
            }

    fun measure(listHeight: Int) {
        startHeight = maxOf(startHeight, listHeight)
        if (startHeight > 0) fullness = 1f - listHeight.toFloat() / startHeight
    }

    suspend fun run(haptics: HapticFeedback) {
        coroutineScope {
            grow(haptics) { launch { klaxon(haptics) } }
            banner = DededeBanner.Exceeded
            delay(EXCEEDED_MILLIS)
            coroutineContext.cancelChildren()
        }
        repeat((BUZZ_MILLIS / BUZZ_GAP_MILLIS).toInt()) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            delay(BUZZ_GAP_MILLIS)
        }
        banner = null
        broken = true
    }

    private suspend fun grow(
        haptics: HapticFeedback,
        onCritical: () -> Unit,
    ) {
        var tick = 0
        var critical = false
        while (fullness < 1f && length < MAX_LENGTH) {
            delay(TICK_MILLIS)
            tick++
            length += step(target(tick * TICK_MILLIS))
            if (banner == DededeBanner.Breach && tick * TICK_MILLIS >= BREACH_MILLIS) banner = null
            if (!critical && fullness >= CRITICAL_MASS) {
                critical = true
                banner = DededeBanner.CriticalMass
                onCritical()
            }
            if (banner == DededeBanner.CriticalMass && fullness >= CRITICAL_MASS_FADES) banner = null
            if (!critical && tick % CALM_PULSE_TICKS == 0) haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        }
    }

    private suspend fun klaxon(haptics: HapticFeedback) {
        while (true) {
            KlaxonLevels.flatMap { level -> List(KLAXON_STEPS_PER_LEVEL) { level } }.forEachIndexed { i, level ->
                haptics.performHapticFeedback(level)
                delay(maxOf(KLAXON_MIN_GAP_MILLIS, (KLAXON_START_GAP_MILLIS * KLAXON_SPEED_UP.pow(i)).toLong()))
            }
            delay(KLAXON_CUT_MILLIS)
        }
    }

    private fun step(target: Float): Int =
        when {
            fullness <= 0f -> 1 + length / WARM_UP_DIVISOR
            fullness < target -> (length * (target / fullness - 1f)).toInt().coerceIn(1, 1 + length / MAX_STEP_DIVISOR)
            fullness < target + SLACK -> 1
            else -> 0
        }

    private fun target(elapsed: Long): Float =
        when {
            elapsed <= GROWTH_STARTS_MILLIS -> {
                0f
            }

            elapsed <= CRITICAL_MASS_MILLIS -> {
                CRITICAL_MASS * (elapsed - GROWTH_STARTS_MILLIS) / (CRITICAL_MASS_MILLIS - GROWTH_STARTS_MILLIS)
            }

            else -> {
                CRITICAL_MASS + (1f - CRITICAL_MASS) * (elapsed - CRITICAL_MASS_MILLIS) / (FULL_MILLIS - CRITICAL_MASS_MILLIS)
            }
        }
}

@Composable
internal fun DededeRunner(
    show: DededeShow,
    haptics: HapticFeedback,
) {
    LaunchedEffect(show) { show.run(haptics) }
}

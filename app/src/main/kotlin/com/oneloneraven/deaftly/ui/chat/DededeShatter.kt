package com.oneloneraven.deaftly.ui.chat

import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.ui.theme.DededeColours
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private const val SEED = 424
private const val SPOKES = 13
private const val RINGS = 5
private const val RING_CURVE = 1.6f
private const val SPOKE_JITTER = 0.35f
private const val RING_JITTER = 0.18f
private const val SPLIT_CHANCE = 0.5f
private const val IMPACT_ACROSS = 0.5f
private const val IMPACT_DOWN = 0.42f
private const val SPREAD = 0.08f
private const val MIN_SPREAD = 0.6f
private const val SPREAD_RANGE = 0.8f
private const val TILT = 30f
private const val BOB_TILT = TILT / 4
private const val MIN_BOB_SPEED = 0.4f
private const val BOB_SPEED_RANGE = 0.6f
private const val HALF = 0.5f
private const val BREAK_SECONDS = 1.6f
private const val NANOS_PER_SECOND = 1_000_000_000f
private val Wobble = 6.dp
private val Glint = 1.5.dp

private class Shard(
    val outline: Path,
    val centre: Offset,
    val drift: Offset,
    val tilt: Float,
    val phase: Float,
    val speed: Float,
)

private fun Random.centred(): Float = nextFloat() - HALF

private fun crackPoints(
    random: Random,
    impact: Offset,
    reach: Float,
): List<List<Offset>> {
    val spacing = 2 * PI.toFloat() / SPOKES
    return List(SPOKES) { spoke ->
        val angle = spoke * spacing + random.centred() * spacing * SPOKE_JITTER
        val direction = Offset(cos(angle), sin(angle))
        List(RINGS + 1) { ring ->
            val radius = reach * (ring.toFloat() / RINGS).pow(RING_CURVE)
            val jitter = if (ring in 1 until RINGS) 1 + random.centred() * RING_JITTER else 1f
            impact + direction * radius * jitter
        }
    }
}

private fun shardsOf(
    width: Int,
    height: Int,
): List<Shard> {
    val random = Random(SEED)
    val impact = Offset(width * IMPACT_ACROSS, height * IMPACT_DOWN)
    val points = crackPoints(random, impact, hypot(width.toFloat(), height.toFloat()))
    val pieces =
        points.indices.flatMap { spoke ->
            val left = points[spoke]
            val right = points[(spoke + 1) % SPOKES]
            (0 until RINGS).flatMap { ring ->
                val a = left[ring]
                val b = right[ring]
                val c = right[ring + 1]
                val d = left[ring + 1]
                when {
                    ring == 0 -> listOf(listOf(a, c, d))
                    random.nextFloat() < SPLIT_CHANCE -> listOf(listOf(a, b, c), listOf(a, c, d))
                    else -> listOf(listOf(a, b, c, d))
                }
            }
        }
    return pieces.map { corners -> shardOf(corners, impact, random) }
}

private fun shardOf(
    corners: List<Offset>,
    impact: Offset,
    random: Random,
): Shard {
    val centre = corners.reduce { sum, point -> sum + point } / corners.size.toFloat()
    val outline =
        Path().apply {
            corners.forEachIndexed { i, point ->
                if (i ==
                    0
                ) {
                    moveTo(point.x - centre.x, point.y - centre.y)
                } else {
                    lineTo(point.x - centre.x, point.y - centre.y)
                }
            }
            close()
        }
    return Shard(
        outline = outline,
        centre = centre,
        drift = (centre - impact) * SPREAD * (MIN_SPREAD + random.nextFloat() * SPREAD_RANGE),
        tilt = random.centred() * TILT,
        phase = random.nextFloat() * 2 * PI.toFloat(),
        speed = MIN_BOB_SPEED + random.nextFloat() * BOB_SPEED_RANGE,
    )
}

@Composable
internal fun Shatter(
    image: ImageBitmap,
    still: Boolean,
) {
    val shards = remember(image) { shardsOf(image.width, image.height) }
    var seconds by remember { mutableFloatStateOf(if (still) BREAK_SECONDS else 0f) }
    if (!still) {
        LaunchedEffect(image) {
            val start = withFrameNanos { it }
            while (true) withFrameNanos { seconds = (it - start) / NANOS_PER_SECOND }
        }
    }
    Canvas(modifier = Modifier.fillMaxSize().background(DededeColours.void)) {
        val spread = FastOutSlowInEasing.transform((seconds / BREAK_SECONDS).coerceAtMost(1f))
        val glint = Stroke(Glint.toPx())
        shards.forEach { shard ->
            val bob = if (still) 0f else sin(seconds * shard.speed + shard.phase)
            val at = shard.centre + shard.drift * spread + Offset(Wobble.toPx() * bob, Wobble.toPx() * bob)
            translate(at.x, at.y) {
                rotate(shard.tilt * spread + bob * BOB_TILT, Offset.Zero) {
                    clipPath(shard.outline) { drawImage(image, topLeft = -shard.centre) }
                    drawPath(shard.outline, DededeColours.glint, style = glint)
                }
            }
        }
    }
}

@Composable
internal fun reducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

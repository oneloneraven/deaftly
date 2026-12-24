package com.oneloneraven.deaftly.ocr

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.oneloneraven.deaftly.core.ocr.PixelFormat
import com.oneloneraven.deaftly.core.ocr.RecognitionFrame
import com.oneloneraven.deaftly.ocr.paddle.NativePaddleOcr
import com.oneloneraven.deaftly.ocr.paddle.PaddleOcrNcnnRecogniser
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.ByteBuffer
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class NativeInputValidationTest {
    private val native = NativePaddleOcr()
    private val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
    private var handle = 0L

    @Before
    fun load() {
        handle =
            native.create(
                assets,
                "ocr",
                SIDE,
                1,
                true,
            )
        assertTrue(handle != 0L)
    }

    @After
    fun release() = native.release(handle)

    @Test
    fun rejectsInconsistentGeometryWithoutReadingTheBuffer() {
        val buffer = ByteBuffer.allocateDirect(SMALL * SMALL * 4)
        val invalid =
            listOf(
                Geometry(0, SMALL, SMALL * 4, 0),
                Geometry(SMALL, 0, SMALL * 4, 0),
                Geometry(-1, SMALL, SMALL * 4, 0),
                Geometry(SMALL, SMALL, SMALL * 4 - 1, 0),
                Geometry(SMALL, SMALL, SMALL * 4, 45),
                Geometry(SMALL, SMALL + 1, SMALL * 4, 0),
                Geometry(SMALL, SMALL, Int.MAX_VALUE, 0),
                Geometry(Int.MAX_VALUE, Int.MAX_VALUE, Int.MAX_VALUE, 0),
                Geometry(MAX_SIDE + 1, 1, (MAX_SIDE + 1) * 4, 0),
                Geometry(MAX_SIDE, MAX_SIDE, MAX_SIDE * 4, 0),
            )
        for (g in invalid) {
            assertEquals(-1, native.recognise(handle, buffer, intArrayOf(g.width, g.height, g.stride, g.rotation)), "$g")
        }
    }

    @Test
    fun rejectsABufferThatIsNotDirect() {
        val heap = ByteBuffer.allocate(SMALL * SMALL * 4)
        assertEquals(-1, native.recognise(handle, heap, intArrayOf(SMALL, SMALL, SMALL * 4, 0)))
    }

    @Test
    fun survivesRandomNoiseAndDegenerateFrames() {
        val random = Random(SEED)
        PaddleOcrNcnnRecogniser(InstrumentationRegistry.getInstrumentation().targetContext).use { recogniser ->
            val shapes = listOf(NOISE to NOISE, 1 to 1, 1 to NOISE, NOISE to 1, 31 to 33)
            for ((width, height) in shapes) {
                for (rotation in listOf(0, 90, 180, 270)) {
                    val bytes = ByteArray(width * height * 4).also(random::nextBytes)
                    val pixels = ByteBuffer.allocateDirect(bytes.size).also { it.put(bytes) }.also { it.rewind() }
                    val frame = RecognitionFrame(width, height, rotation, PixelFormat.RGBA_8888, pixels)
                    runBlocking { recogniser.recognise(frame) }
                }
            }
            val flat = ByteBuffer.allocateDirect(NOISE * NOISE * 4)
            runBlocking { recogniser.recognise(RecognitionFrame(NOISE, NOISE, 0, PixelFormat.RGBA_8888, flat)) }
        }
    }

    @Test
    fun releasedZeroAndMadeUpHandlesAreRefused() {
        val released = native.create(assets, "ocr", SIDE, 1, true)
        native.release(released)
        native.release(released)
        for (bad in listOf(released, 0L, 1L)) {
            assertEquals(-1, native.recognise(bad, whiteSquare(), SQUARE))
            assertEquals(0, native.geometry(bad).size)
            assertEquals(0, native.texts(bad).size)
            assertEquals(listOf(0.0, 0.0, 0.0, 0.0), native.timings(bad).toList())
            native.release(bad)
        }
    }

    @Test
    fun aRunThatFailsIsReportedAndLeavesNoLines() {
        // These models load, but have no output to read: one fails finding lines, the other fails reading them.
        val testAssets = InstrumentationRegistry.getInstrumentation().context.assets
        for (models in listOf("ocr-detection-fails", "ocr-recognition-fails")) {
            val failing = native.create(testAssets, models, SIDE, 1, false)
            assertTrue(failing != 0L, models)
            try {
                assertEquals(-1, native.recognise(failing, whiteSquare(), SQUARE), models)
                assertEquals(0, native.texts(failing).size, models)
            } finally {
                native.release(failing)
            }
        }
    }

    @Test
    fun missingModelsAreRefused() = assertEquals(0L, native.create(assets, "no-such-models", SIDE, 1, true))

    private fun whiteSquare(): ByteBuffer {
        val pixels = ByteBuffer.allocateDirect(NOISE * NOISE * 4)
        for (y in NOISE / 4 until NOISE / 2) {
            for (x in NOISE / 4 until NOISE * 3 / 4) pixels.putInt((y * NOISE + x) * 4, -1)
        }
        return pixels
    }

    private data class Geometry(
        val width: Int,
        val height: Int,
        val stride: Int,
        val rotation: Int,
    )

    private companion object {
        const val SIDE = 960
        const val SMALL = 8
        const val NOISE = 320
        const val MAX_SIDE = 16384
        const val SEED = 26
        val SQUARE = intArrayOf(NOISE, NOISE, NOISE * 4, 0)
    }
}

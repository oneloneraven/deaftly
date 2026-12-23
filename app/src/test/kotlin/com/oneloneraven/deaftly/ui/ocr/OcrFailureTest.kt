package com.oneloneraven.deaftly.ui.ocr

import androidx.lifecycle.ViewModelStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.core.ocr.PixelFormat
import com.oneloneraven.deaftly.core.ocr.RecognitionFrame
import com.oneloneraven.deaftly.core.ocr.RecognitionResult
import com.oneloneraven.deaftly.core.ocr.TextRecogniser
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLog
import java.nio.ByteBuffer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

private const val WAIT_MILLIS = 5_000L

private class BlockingRecogniser : TextRecogniser {
    val reading = CountDownLatch(1)
    val finish = CountDownLatch(1)
    val closedOn = CompletableDeferred<Thread>()

    override suspend fun recognise(frame: RecognitionFrame): RecognitionResult {
        reading.countDown()
        finish.await()
        return RecognitionResult(emptyList())
    }

    override fun close() {
        closedOn.complete(Thread.currentThread())
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class OcrFailureTest {
    private val store = ViewModelStore()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() {
        store.clear()
        Dispatchers.resetMain()
    }

    private fun viewModel(create: () -> TextRecogniser) = OcrViewModel(create).also { store.put("ocr", it) }

    private fun OcrViewModel.await(condition: (OcrUiState) -> Boolean) = runBlocking { withTimeout(WAIT_MILLIS) { state.first(condition) } }

    private fun frame() = RecognitionFrame(10, 10, 0, PixelFormat.RGBA_8888, ByteBuffer.allocate(400))

    @Test
    fun leavingDoesNotWaitForTheFrameBeingRead() {
        val recogniser = BlockingRecogniser()
        val viewModel = viewModel { recogniser }
        viewModel.await { it.ready }
        val camera = thread { viewModel.analyse(frame(), null) }
        assertTrue(recogniser.reading.await(WAIT_MILLIS, TimeUnit.MILLISECONDS))

        val leaving = thread { store.clear() }
        leaving.join(WAIT_MILLIS)

        assertFalse(leaving.isAlive)
        assertFalse(recogniser.closedOn.isCompleted)
        recogniser.finish.countDown()
        camera.join(WAIT_MILLIS)
        assertNotEquals(leaving, runBlocking { withTimeout(WAIT_MILLIS) { recogniser.closedOn.await() } })
    }

    @Test
    fun aRecogniserThatDoesNotLoadIsUnavailable() {
        val viewModel = viewModel { error("Private words") }

        val state = viewModel.await { it.unavailable }

        assertFalse(state.ready)
        val logged = ShadowLog.getLogsForTag("Recognition").map { it.msg }
        assertEquals(listOf("Loading the text recogniser failed: IllegalStateException"), logged)
    }

    @Test
    fun aCameraThatDoesNotStartIsUnavailable() =
        runTest {
            var unavailable = 0

            orUnavailable({ unavailable++ }) { throw UnsupportedOperationException() }
            orUnavailable({ unavailable++ }) { error("No camera service") }
            assertEquals(2, unavailable)

            assertFailsWith<CancellationException> { orUnavailable({ unavailable++ }) { throw CancellationException() } }
            assertEquals(2, unavailable)
        }
}

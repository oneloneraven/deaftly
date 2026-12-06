package com.oneloneraven.deaftly.speech

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.oneloneraven.deaftly.core.speech.SPEECH_CHUNK_SAMPLES
import com.oneloneraven.deaftly.core.speech.SPEECH_SAMPLE_RATE
import com.oneloneraven.deaftly.core.speech.SpeechEvent
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.test.assertTrue

// Runs only when asked for: see docs/speech-benchmark.md.
@RunWith(AndroidJUnit4::class)
class SpeechLongStreamTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun oneRecogniserKeepsUpWithEveryClipBackToBack() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("speechLongStream") == "true")
        val assets = instrumentation.context.assets
        val clips =
            assets
                .list(ROOT)
                .orEmpty()
                .filter { assets.list("$ROOT/$it").orEmpty().isNotEmpty() }
                .sorted()
                .flatMap { condition ->
                    assets
                        .list("$ROOT/$condition")
                        .orEmpty()
                        .sorted()
                        .map { "$ROOT/$condition/$it" }
                }
        assumeTrue("The benchmark clips aren't in the test APK; build with -PspeechBenchmark", clips.isNotEmpty())
        val scratch = File(instrumentation.targetContext.cacheDir, "speech-long-stream.flac")
        val messages = mutableListOf<String>()
        SherpaSpeechRecogniser(instrumentation.targetContext).use { recogniser ->
            for (clip in clips) {
                assets.open(clip).use { input -> scratch.outputStream().use(input::copyTo) }
                messages += recogniser.messages(FlacDecoder.decode(scratch) + FloatArray(GAP_SECONDS * SPEECH_SAMPLE_RATE))
            }
        }
        scratch.delete()
        // The recogniser hides a runaway, so one that has wedged shows up as messages that stop coming.
        assertTrue(messages.size >= clips.size * MIN_SENT_PERCENT / 100, "Only ${messages.size} messages for ${clips.size} clips")
    }

    private fun SherpaSpeechRecogniser.messages(audio: FloatArray): List<String> =
        (audio.indices step SPEECH_CHUNK_SAMPLES).mapNotNull { start ->
            (accept(audio.copyOfRange(start, minOf(start + SPEECH_CHUNK_SAMPLES, audio.size))) as? SpeechEvent.Utterance)?.text
        }

    private companion object {
        const val ROOT = "speech-benchmark"
        const val GAP_SECONDS = 3
        const val MIN_SENT_PERCENT = 99
    }
}

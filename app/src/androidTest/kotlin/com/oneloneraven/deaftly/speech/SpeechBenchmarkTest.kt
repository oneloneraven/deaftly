package com.oneloneraven.deaftly.speech

import android.os.Debug
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.oneloneraven.deaftly.core.speech.SPEECH_CHUNK_SAMPLES
import com.oneloneraven.deaftly.core.speech.SPEECH_SAMPLE_RATE
import com.oneloneraven.deaftly.core.speech.SpeechEvent
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

// Runs only when asked for: see docs/speech-benchmark.md.
@RunWith(AndroidJUnit4::class)
class SpeechBenchmarkTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val arguments = InstrumentationRegistry.getArguments()

    @Test
    fun benchmark() {
        assumeTrue(arguments.getString("speechBenchmark") == "true")
        val assets = instrumentation.context.assets
        val conditions =
            assets
                .list(ROOT)
                .orEmpty()
                .filter { assets.list("$ROOT/$it").orEmpty().isNotEmpty() }
                .sorted()
        assumeTrue("The benchmark clips aren't in the test APK; build with -PspeechBenchmark", conditions.isNotEmpty())
        val paths = arguments.getString("paths", "1,4").split(",").map { it.trim().toInt() }
        val scratch = File(instrumentation.targetContext.cacheDir, "speech-benchmark.flac")
        val results = File(instrumentation.targetContext.filesDir, RESULTS)
        if (!results.exists()) results.writeText(HEADER)
        // The system can stop the app mid-run (a scheduled backup, say), so a rerun carries on where it stopped.
        val done =
            results
                .readLines()
                .drop(1)
                .map { it.split('\t') }
                .filter { it.size == COLUMNS }
                .map { it.take(3).joinToString("\t") }
                .toSet()
        val clips =
            conditions.flatMap { condition ->
                assets
                    .list("$ROOT/$condition")
                    .orEmpty()
                    .sorted()
                    .map { "$condition/$it" }
            }
        for (count in paths) {
            for (clip in clips.filter { "$count\t${it.key()}" !in done }) {
                assets.open("$ROOT/$clip").use { input -> scratch.outputStream().use(input::copyTo) }
                val row = measure(FlacDecoder.decode(scratch), count)
                results.appendText("$count\t${clip.key()}\t$row\n")
            }
        }
        scratch.delete()
    }

    private fun String.key() = replace('/', '\t').removeSuffix(".flac")

    private fun measure(
        samples: FloatArray,
        paths: Int,
    ): String =
        SherpaSpeechRecogniser(instrumentation.targetContext, SherpaConfig(activePaths = paths)).use { recogniser ->
            val audio = samples + FloatArray(SILENCE_SECONDS * SPEECH_SAMPLE_RATE)
            var total = 0L
            var slowest = 0L
            val endpoints = mutableListOf<Long>()
            val messages = mutableListOf<String>()
            var hypotheses = 0
            var start = 0
            while (start < audio.size) {
                val chunk = audio.copyOfRange(start, minOf(start + SPEECH_CHUNK_SAMPLES, audio.size))
                val began = System.nanoTime()
                val event = recogniser.accept(chunk)
                val spent = System.nanoTime() - began
                total += spent
                slowest = maxOf(slowest, spent)
                if (event is SpeechEvent.Utterance) {
                    endpoints += spent
                    messages += event.text
                    hypotheses = maxOf(hypotheses, event.hypotheses.size)
                }
                start += SPEECH_CHUNK_SAMPLES
            }
            val seconds = audio.size.toDouble() / SPEECH_SAMPLE_RATE
            listOf(
                total / NANOS / seconds,
                slowest / MICROS,
                endpoints.joinToString(" ") { (it / MICROS).toString() },
                hypotheses,
                Debug.getPss(),
                messages.joinToString(" | ").replace('\t', ' '),
            ).joinToString("\t")
        }

    private companion object {
        const val ROOT = "speech-benchmark"
        const val RESULTS = "speech-benchmark.tsv"
        const val HEADER = "paths\tcondition\tclip\treal_time_factor\tslowest_chunk_us\tendpoint_us\thypotheses\tpss_kb\ttext\n"
        const val COLUMNS = 9
        const val SILENCE_SECONDS = 3
        const val NANOS = 1e9
        const val MICROS = 1_000L
    }
}

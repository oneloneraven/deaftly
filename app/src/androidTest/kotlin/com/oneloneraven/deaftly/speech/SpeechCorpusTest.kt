package com.oneloneraven.deaftly.speech

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Debug
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.oneloneraven.deaftly.core.chat.WordMark
import com.oneloneraven.deaftly.core.marking.MarkingLevel
import com.oneloneraven.deaftly.core.speech.SPEECH_CHUNK_SAMPLES
import com.oneloneraven.deaftly.core.speech.SPEECH_SAMPLE_RATE
import com.oneloneraven.deaftly.core.speech.SpeechEvent
import com.oneloneraven.deaftly.core.spelling.SpellingSpeechRecogniser
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

// Spike #448: runs the app's own speech pipeline over clips pushed to the phone and logs everything marking and correction need.
@RunWith(AndroidJUnit4::class)
class SpeechCorpusTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val arguments = InstrumentationRegistry.getArguments()
    private val context = instrumentation.targetContext

    private val levels = listOf(MarkingLevel.UnknownWords, MarkingLevel.Tight, MarkingLevel.Medium)

    @Test
    fun transcribeCorpus() {
        assumeTrue(arguments.getString("speechCorpus") == "true")
        val root = checkNotNull(context.getExternalFilesDir(null))
        val corpus = File(root, arguments.getString("corpus", "corpus"))
        val manifest = File(corpus, arguments.getString("manifest", "manifest.txt"))
        val leadSamples = (arguments.getString("leadSilence", "0").toDouble() * SPEECH_SAMPLE_RATE).toInt()
        assumeTrue("No manifest at $manifest", manifest.exists())
        val results = File(root, arguments.getString("out", "corpus-results.jsonl"))
        val done = completedClips(results)
        val spelling = loadSpelling(context)
        val markers = Markers(context).also { it.prepare() }
        val remaining = manifest.readLines().map(String::trim).filter { it.isNotEmpty() && it !in done }
        remaining.asSequence().takeWhile { onPower() }.forEach { clip ->
            val samples = readPcm(File(corpus, "$clip.pcm"))
            val loadStart = System.nanoTime()
            val recogniser = SpellingSpeechRecogniser(SherpaSpeechRecogniser(context), spelling)
            val loadMillis = (System.nanoTime() - loadStart) / NANOS_PER_MILLI
            val row = recogniser.use { transcribe(it, markers, FloatArray(leadSamples) + samples) }
            row.put("clip", clip).put("load_ms", loadMillis).put("lead_samples", leadSamples)
            results.appendText(separator(results) + row.toString() + "\n")
        }
    }

    // Unplugging leaves the test running on battery; stop at the next clip and let the runner resume once the phone is back.
    private fun onPower(): Boolean =
        context
            .registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0

    // A run stopped mid-write can leave a partial line; start the next result on its own line.
    private fun separator(results: File): String =
        if (results.exists() && results.length() > 0 && lastByte(results) != '\n'.code) "\n" else ""

    private fun lastByte(file: File): Int =
        RandomAccessFile(file, "r").use {
            it.seek(file.length() - 1)
            it.read()
        }

    private fun completedClips(results: File): Set<String> =
        if (results.exists()) {
            results.readLines().mapNotNull { runCatching { JSONObject(it).getString("clip") }.getOrNull() }.toSet()
        } else {
            emptySet()
        }

    private fun transcribe(
        recogniser: SpellingSpeechRecogniser,
        markers: Markers,
        samples: FloatArray,
    ): JSONObject {
        val audio = samples + FloatArray(SILENCE_SECONDS * SPEECH_SAMPLE_RATE)
        var total = 0L
        var slowest = 0L
        val messages = JSONArray()
        var start = 0
        while (start < audio.size) {
            val chunk = audio.copyOfRange(start, minOf(start + SPEECH_CHUNK_SAMPLES, audio.size))
            val began = System.nanoTime()
            val event = recogniser.accept(chunk)
            val spent = System.nanoTime() - began
            total += spent
            slowest = maxOf(slowest, spent)
            if (event is SpeechEvent.Utterance) {
                messages.put(message(event, markers, start + chunk.size, spent))
            }
            start += SPEECH_CHUNK_SAMPLES
        }
        return JSONObject()
            .put("audio_s", samples.size.toDouble() / SPEECH_SAMPLE_RATE)
            .put("rtf", total / NANOS_PER_SECOND / (audio.size.toDouble() / SPEECH_SAMPLE_RATE))
            .put("slowest_chunk_us", slowest / NANOS_PER_MICRO)
            .put("pss_kb", Debug.getPss())
            .put("paths", ACTIVE_PATHS)
            .put("messages", messages)
    }

    private fun message(
        event: SpeechEvent.Utterance,
        markers: Markers,
        endSample: Int,
        spent: Long,
    ): JSONObject {
        val markStart = System.nanoTime()
        val marks = JSONObject()
        levels.forEach { level -> marks.put(level.name, marksJson(event, markers.mark(event, level))) }
        val markMicros = (System.nanoTime() - markStart) / NANOS_PER_MICRO
        val hypotheses = event.hypotheses.map { JSONObject().put("text", it.text).put("score", it.logProbability.toDouble()) }
        return JSONObject()
            .put("text", event.text)
            .put("end_sample", endSample)
            .put("endpoint_us", spent / NANOS_PER_MICRO)
            .put("mark_us", markMicros)
            .put("hypotheses", JSONArray(hypotheses))
            .put("marks", marks)
    }

    private fun marksJson(
        event: SpeechEvent.Utterance,
        marks: List<WordMark>,
    ): JSONArray =
        JSONArray(
            marks.map { mark ->
                JSONObject()
                    .put("start", mark.start)
                    .put("end", mark.end)
                    .put("word", event.text.substring(mark.start, mark.end))
                    .put("alternatives", JSONArray(mark.alternatives))
            },
        )

    private fun readPcm(file: File): FloatArray {
        val buffer = ByteBuffer.wrap(file.readBytes()).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        return FloatArray(buffer.remaining()) { buffer.get(it) / PCM_SCALE }
    }

    private companion object {
        const val SILENCE_SECONDS = 3
        const val PCM_SCALE = 32768f
        const val NANOS_PER_SECOND = 1e9
        const val NANOS_PER_MILLI = 1_000_000L
        const val NANOS_PER_MICRO = 1_000L
    }
}

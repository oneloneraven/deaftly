package com.oneloneraven.deaftly.speech

import android.os.Build
import com.oneloneraven.deaftly.core.chat.WordMark
import com.oneloneraven.deaftly.core.marking.MarkingLevel
import com.oneloneraven.deaftly.core.speech.AudioSource
import com.oneloneraven.deaftly.core.speech.SpeechEvent
import com.oneloneraven.deaftly.core.speech.SpeechRecogniser
import com.oneloneraven.deaftly.developer.DeveloperSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private const val NANOS_PER_MICRO = 1_000L

internal fun speechTrace(): SpeechTrace = RecordingSpeechTrace

internal object RecordingSpeechTrace : SpeechTrace {
    override fun audio(
        source: AudioSource,
        screen: String,
        recordings: () -> File,
    ): AudioSource = RecordingAudioSource(source) { SessionRecorder.open(recordings(), screen, details()) }

    override fun raw(recogniser: SpeechRecogniser): SpeechRecogniser = TracingRecogniser(recogniser, "raw")

    override fun cleaned(recogniser: SpeechRecogniser): SpeechRecogniser = TracingRecogniser(recogniser, "cleaned")

    override fun note(
        screen: String,
        event: String,
        recordings: () -> File,
        details: Map<String, Any>,
    ) {
        val json = JSONObject().put("type", "listening").put("screen", screen).put("event", event)
        details.forEach { (key, value) -> json.put(key, if (value is List<*>) JSONArray(value) else value) }
        SessionRecorder.note(recordings(), json)
    }

    override fun marked(
        utterance: SpeechEvent.Utterance,
        shown: MarkingLevel,
        markAt: (MarkingLevel) -> List<WordMark>,
    ) {
        val recorder = SessionRecorder.current ?: return
        recorder.marked(utterance, shown, MarkingLevel.entries.filter { it != MarkingLevel.Off }.associateWith(markAt))
    }

    private fun details() =
        JSONObject()
            .put("device", "${Build.MANUFACTURER} ${Build.MODEL}")
            .put("android", Build.VERSION.SDK_INT)
            .apply {
                DeveloperSettings.inUse?.let { put("pause_s", it.pauseSeconds.toDouble()).put("priming_s", it.primingSeconds.toDouble()) }
            }
}

internal class RecordingAudioSource(
    private val source: AudioSource,
    private val open: () -> SessionRecorder,
) : AudioSource {
    override fun chunks(): Flow<FloatArray> =
        flow {
            val recorder = open()
            emitAll(
                source
                    .chunks()
                    .onEach(recorder::audio)
                    .onCompletion { cause -> SessionRecorder.finish(recorder, cause) },
            )
        }
}

internal class TracingRecogniser(
    private val recogniser: SpeechRecogniser,
    private val stage: String,
    private val recorder: () -> SessionRecorder? = { SessionRecorder.current },
) : SpeechRecogniser {
    private var lastPartial = ""
    private var chunks = 0
    private var totalNanos = 0L
    private var slowestNanos = 0L

    override fun accept(samples: FloatArray): SpeechEvent? {
        val began = System.nanoTime()
        val event = recogniser.accept(samples)
        val spent = System.nanoTime() - began
        chunks++
        totalNanos += spent
        slowestNanos = maxOf(slowestNanos, spent)
        val target = recorder() ?: return event
        if (event is SpeechEvent.Partial && event.text != lastPartial) {
            lastPartial = event.text
            target.recognised(stage, event, null)
        } else if (event is SpeechEvent.Utterance) {
            target.recognised(stage, event, timing())
            lastPartial = ""
            chunks = 0
            totalNanos = 0
            slowestNanos = 0
        }
        return event
    }

    private fun timing() =
        JSONObject()
            .put("chunks", chunks)
            .put("totalMicros", totalNanos / NANOS_PER_MICRO)
            .put("slowestMicros", slowestNanos / NANOS_PER_MICRO)

    override fun close() = recogniser.close()
}

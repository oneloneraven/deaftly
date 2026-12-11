package com.oneloneraven.deaftly.speech

import com.oneloneraven.deaftly.core.chat.WordMark
import com.oneloneraven.deaftly.core.marking.MarkingLevel
import com.oneloneraven.deaftly.core.speech.SPEECH_SAMPLE_RATE
import com.oneloneraven.deaftly.core.speech.SpeechEvent
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.Writer
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private const val PCM_MAX = 32_767f
private const val FLUSH_EVERY_SAMPLES = SPEECH_SAMPLE_RATE

internal class SessionRecorder(
    val folder: File,
    private val clock: () -> Long = System::currentTimeMillis,
) : AutoCloseable {
    private val audio = BufferedOutputStream(FileOutputStream(File(folder, "audio.pcm")))
    private val events: Writer = File(folder, "events.jsonl").bufferedWriter()
    private var samples = 0L
    private var unflushed = 0
    private var closed = false

    @Synchronized
    fun audio(chunk: FloatArray) {
        if (closed) return
        val bytes = ByteBuffer.allocate(chunk.size * Short.SIZE_BYTES).order(ByteOrder.LITTLE_ENDIAN)
        chunk.forEach { bytes.putShort((it.coerceIn(-1f, 1f) * PCM_MAX).toInt().toShort()) }
        audio.write(bytes.array())
        samples += chunk.size
        unflushed += chunk.size
        if (unflushed >= FLUSH_EVERY_SAMPLES) {
            audio.flush()
            unflushed = 0
        }
    }

    @Synchronized
    fun event(json: JSONObject) {
        if (closed) return
        events.write(json.put("sample", samples).put("time", clock()).toString())
        events.write("\n")
        events.flush()
    }

    fun recognised(
        stage: String,
        event: SpeechEvent,
        timing: JSONObject?,
    ) {
        val json =
            when (event) {
                is SpeechEvent.Partial -> {
                    JSONObject().put("type", "partial").put("text", event.text)
                }

                is SpeechEvent.Utterance -> {
                    JSONObject()
                        .put("type", "utterance")
                        .put("text", event.text)
                        .put("hypotheses", hypotheses(event))
                }
            }
        event(json.put("stage", stage).apply { timing?.let { put("timing", it) } })
    }

    fun marked(
        utterance: SpeechEvent.Utterance,
        shown: MarkingLevel,
        byLevel: Map<MarkingLevel, List<WordMark>>,
    ) {
        val levels = JSONObject()
        byLevel.forEach { (level, marks) -> levels.put(level.name, JSONArray(marks.map(::markJson))) }
        event(
            JSONObject()
                .put("type", "marks")
                .put("text", utterance.text)
                .put("shown", shown.name)
                .put("levels", levels),
        )
    }

    @Synchronized
    override fun close() = close(null)

    @Synchronized
    fun close(cause: Throwable?) {
        if (closed) return
        event(JSONObject().put("type", "stop").put("cause", cause?.let { "${it::class.simpleName}: ${it.message}" } ?: "ended"))
        closed = true
        audio.close()
        events.close()
    }

    companion object {
        private val names = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS").withZone(ZoneOffset.UTC)

        @Volatile
        var current: SessionRecorder? = null
            private set

        fun open(
            root: File,
            screen: String,
            details: JSONObject,
            clock: () -> Long = System::currentTimeMillis,
        ): SessionRecorder {
            val folder = File(root, "${names.format(Instant.ofEpochMilli(clock()))}-$screen").apply { mkdirs() }
            return SessionRecorder(folder, clock).also {
                it.event(details.put("type", "start").put("screen", screen).put("sampleRate", SPEECH_SAMPLE_RATE))
                current = it
            }
        }

        fun finish(
            recorder: SessionRecorder,
            cause: Throwable? = null,
        ) {
            if (current === recorder) current = null
            recorder.close(cause)
        }

        @Synchronized
        fun note(
            root: File,
            json: JSONObject,
            clock: () -> Long = System::currentTimeMillis,
        ) {
            current?.event(JSONObject(json.toString()))
            root.mkdirs()
            File(root, "listening.jsonl").appendText(json.put("time", clock()).toString() + "\n")
        }

        private fun hypotheses(event: SpeechEvent.Utterance) =
            JSONArray(event.hypotheses.map { JSONObject().put("text", it.text).put("score", it.logProbability) })

        private fun markJson(mark: WordMark) =
            JSONObject().put("start", mark.start).put("end", mark.end).put("alternatives", JSONArray(mark.alternatives))
    }
}

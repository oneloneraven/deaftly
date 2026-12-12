package com.oneloneraven.deaftly.speech

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.core.chat.WordMark
import com.oneloneraven.deaftly.core.marking.MarkingLevel
import com.oneloneraven.deaftly.core.speech.SpeechEvent
import com.oneloneraven.deaftly.core.speech.SpeechHypothesis
import com.oneloneraven.deaftly.core.speech.SpeechRecogniser
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(AndroidJUnit4::class)
class SessionRecorderTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val chunk = floatArrayOf(0f, 0.5f, -0.5f, 1f)

    private fun events(recorder: SessionRecorder) =
        recorder.folder
            .resolve("events.jsonl")
            .readLines()
            .map(::JSONObject)

    @Test
    fun aSessionKeepsTheAudioAsLittleEndian16BitPcm() {
        val recorder = SessionRecorder.open(temp.root, "chat", JSONObject(), clock = { 0L })
        recorder.audio(chunk)
        SessionRecorder.finish(recorder)
        val pcm = ByteBuffer.wrap(recorder.folder.resolve("audio.pcm").readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(listOf<Short>(0, 16_383, -16_383, 32_767), List(chunk.size) { pcm.short })
        assertNull(SessionRecorder.current)
    }

    @Test
    fun eventsCarryTheSampleOffsetOfTheAudioHeardSoFar() {
        val recorder = SessionRecorder.open(temp.root, "transcribe", JSONObject(), clock = { 0L })
        val engine =
            object : SpeechRecogniser {
                override fun accept(samples: FloatArray) = SpeechEvent.Utterance("hello", listOf(SpeechHypothesis("hollow", -1.5f)))

                override fun close() = Unit
            }
        val traced = TracingRecogniser(engine, "raw") { recorder }
        recorder.audio(chunk)
        traced.accept(chunk)
        SessionRecorder.finish(recorder)
        val utterance = events(recorder).single { it.getString("type") == "utterance" }
        assertEquals(chunk.size.toLong(), utterance.getLong("sample"))
        assertEquals("raw", utterance.getString("stage"))
        assertEquals("hollow", utterance.getJSONArray("hypotheses").getJSONObject(0).getString("text"))
        assertEquals(listOf("start", "utterance", "stop"), events(recorder).map { it.getString("type") })
    }

    @Test
    fun marksAreKeptForEveryLevelExceptOff() {
        val recorder = SessionRecorder.open(temp.root, "chat", JSONObject(), clock = { 0L })
        RecordingSpeechTrace.marked(SpeechEvent.Utterance("hello"), MarkingLevel.Tight) { listOf(WordMark(0, 5, listOf("hollow"))) }
        SessionRecorder.finish(recorder)
        val levels = events(recorder).single { it.getString("type") == "marks" }.getJSONObject("levels")
        assertEquals(setOf("UnknownWords", "Tight", "Medium"), levels.keys().asSequence().toSet())
    }

    @Test
    fun recordingTheMicrophoneOpensAndClosesASession() =
        runBlocking {
            val source =
                RecordingAudioSource({ flowOf(chunk, chunk) }) {
                    SessionRecorder.open(temp.root, "chat", JSONObject(), clock = { 0L })
                }
            assertEquals(2, source.chunks().toList().size)
            val folder =
                temp.root
                    .listFiles()
                    .orEmpty()
                    .single()
            assertEquals(chunk.size * 2 * Short.SIZE_BYTES.toLong(), folder.resolve("audio.pcm").length())
            assertNull(SessionRecorder.current)
        }

    @Test
    fun listeningChangesAreLoggedWithOrWithoutASession() {
        RecordingSpeechTrace.note("chat", "turned on", { temp.root })
        val recorder = SessionRecorder.open(temp.root, "chat", JSONObject(), clock = { 0L })
        RecordingSpeechTrace.note("chat", "listening started", { temp.root })
        SessionRecorder.finish(recorder, IllegalStateException("gone"))
        val log =
            temp.root
                .resolve("listening.jsonl")
                .readLines()
                .map { JSONObject(it).getString("event") }
        assertEquals(listOf("turned on", "listening started"), log)
        val session = events(recorder)
        assertEquals("listening started", session.single { it.getString("type") == "listening" }.getString("event"))
        assertEquals("IllegalStateException: gone", session.last().getString("cause"))
    }

    @Test
    fun correctionDetailsAreWrittenWithTheirLists() {
        RecordingSpeechTrace.note("chat", "corrected", { temp.root }, mapOf("marked" to "bouque", "alternatives" to listOf("book", "bike")))

        val note =
            JSONObject(
                temp.root
                    .resolve("listening.jsonl")
                    .readLines()
                    .single(),
            )
        assertEquals("bouque", note.getString("marked"))
        assertEquals("bike", note.getJSONArray("alternatives").getString(1))
    }
}

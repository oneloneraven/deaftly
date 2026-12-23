package com.oneloneraven.deaftly.ui.chat

import androidx.lifecycle.SavedStateHandle
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.chat.WordMark
import com.oneloneraven.deaftly.core.speech.FakeSpeechRecogniser
import com.oneloneraven.deaftly.ui.conversation.Transcriber
import com.oneloneraven.deaftly.ui.conversation.WordChecks
import com.oneloneraven.deaftly.ui.conversation.toggle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class CorrectionTraceTest {
    private val notes = mutableListOf<Pair<String, Map<String, Any>>>()
    private var chat =
        Conversation(Participant.defaultA(), Participant.defaultB())
            .appendTranscribed("I can bouque a table", listOf(WordMark(6, 12, listOf("book", "bike"))))
    private val words = WordChecks({ chat = it(chat) }, { chat }) { event, details -> notes += event to details }

    @Test
    fun aChosenAlternativeIsNotedWithWhatWasOffered() {
        words.correct(0, 6, "bike")

        val expected =
            mapOf(
                "text" to "I can bouque a table",
                "marked" to "bouque",
                "alternatives" to listOf("book", "bike"),
                "replacement" to "bike",
            )
        assertEquals(listOf("corrected" to expected), notes)
    }

    @Test
    fun keepingAWordIsNotedWithoutAReplacement() {
        words.keep(0, 6)

        assertEquals(listOf("kept"), notes.map { it.first })
        assertEquals(null, notes.single().second["replacement"])
    }

    @Test
    fun nothingIsNotedForAMarkThatIsGone() {
        words.correct(0, 7, "book")

        assertEquals(emptyList(), notes)
    }

    @Test
    fun tapsAreNotedApartFromAutomaticStarts() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val events = mutableListOf<String>()
            val voice =
                Transcriber(
                    SavedStateHandle(),
                    CoroutineScope(dispatcher),
                    dispatcher,
                    { FakeSpeechRecogniser(emptyList()) },
                    HangingAudio(0),
                    trace = events::add,
                ) {}

            voice.turnOn()
            voice.toggle()
            voice.toggle()

            assertEquals(listOf("turned on", "tapped stop", "turned off", "tapped start", "turned on"), events)
        }
}

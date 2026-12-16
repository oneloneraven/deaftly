package com.oneloneraven.deaftly.core.speech

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CorrectingSpeechRecogniserTest {
    private class Scripted(
        private val events: ArrayDeque<SpeechEvent?>,
    ) : SpeechRecogniser {
        var closed = false

        override fun accept(samples: FloatArray): SpeechEvent? = events.removeFirst()

        override fun close() {
            closed = true
        }
    }

    @Test
    fun correctsFinishedMessagesAndKeepsTheGuesses() {
        val guesses = listOf(SpeechHypothesis("i think so", -1f))
        val inner = Scripted(ArrayDeque(listOf(SpeechEvent.Partial("think"), null, SpeechEvent.Utterance("Think so", guesses))))
        val recogniser = CorrectingSpeechRecogniser(inner) { "I " + it.text.lowercase() }

        assertEquals(SpeechEvent.Partial("think"), recogniser.accept(FloatArray(0)))
        assertEquals(null, recogniser.accept(FloatArray(0)))
        assertEquals(SpeechEvent.Utterance("I think so", guesses), recogniser.accept(FloatArray(0)))

        recogniser.close()
        assertTrue(inner.closed)
    }
}

package com.oneloneraven.deaftly.core.speech

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FillerSpeechRecogniserTest {
    @Test
    fun `drops each filler sound`() {
        assertEquals("So I think we go", withoutFillers("Um so uhm I think uh er erm we hm hmm mm go"))
    }

    @Test
    fun `keeps words that only look like fillers`() {
        assertEquals("Like you know a summer error", withoutFillers("Like you know a summer error"))
    }

    @Test
    fun `keeps sounds that can be an answer`() {
        assertEquals("Mhm ah eh", withoutFillers("Mhm ah eh"))
    }

    @Test
    fun `capitalises the new first word when a leading filler goes`() {
        assertEquals("So it starts", withoutFillers("Um so it starts"))
        assertEquals("i said", withoutFillers("um i said"))
    }

    @Test
    fun `transcribes without fillers when enabled`() {
        val recogniser =
            FillerSpeechRecogniser(
                FakeSpeechRecogniser(
                    listOf(
                        SpeechEvent.Partial("Um so"),
                        SpeechEvent.Utterance("Um so it is", listOf(SpeechHypothesis("um so it is", -1f))),
                    ),
                ),
            ) { true }

        assertEquals(SpeechEvent.Partial("So"), recogniser.accept(FloatArray(1)))
        assertEquals(
            SpeechEvent.Utterance("So it is", listOf(SpeechHypothesis("so it is", -1f))),
            recogniser.accept(FloatArray(1)),
        )
    }

    @Test
    fun `sends nothing for a message that was only fillers`() {
        val recogniser = FillerSpeechRecogniser(FakeSpeechRecogniser(listOf(SpeechEvent.Utterance("Um er")))) { true }

        assertNull(recogniser.accept(FloatArray(1)))
    }

    @Test
    fun `keeps fillers when disabled`() {
        val utterance = SpeechEvent.Utterance("Um so")
        val recogniser = FillerSpeechRecogniser(FakeSpeechRecogniser(listOf(utterance))) { false }

        assertEquals(utterance, recogniser.accept(FloatArray(1)))
    }

    @Test
    fun `closes the recogniser it wraps`() {
        val inner = FakeSpeechRecogniser(emptyList())

        FillerSpeechRecogniser(inner) { true }.close()

        assertTrue(inner.isClosed)
    }
}

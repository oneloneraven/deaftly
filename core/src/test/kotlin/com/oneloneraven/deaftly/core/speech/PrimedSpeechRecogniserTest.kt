package com.oneloneraven.deaftly.core.speech

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PrimedSpeechRecogniserTest {
    private class Recording(
        private val failure: Exception? = null,
    ) : SpeechRecogniser {
        val chunks = mutableListOf<FloatArray>()
        var closed = false

        override fun accept(samples: FloatArray): SpeechEvent? {
            failure?.let { throw it }
            chunks += samples
            return SpeechEvent.Partial("heard ${chunks.size}")
        }

        override fun close() {
            closed = true
        }
    }

    @Test
    fun `hears half a second of silence before any audio`() {
        val inner = Recording()
        PrimedSpeechRecogniser(inner)

        assertEquals(1, inner.chunks.size)
        assertEquals(SPEECH_SAMPLE_RATE / 2, inner.chunks.single().size)
        assertTrue(inner.chunks.single().all { it == 0f })
    }

    @Test
    fun `passes audio and events through unchanged after priming`() {
        val inner = Recording()
        val primed = PrimedSpeechRecogniser(inner)
        val audio = floatArrayOf(0.1f, -0.2f)

        val event = primed.accept(audio)

        assertEquals(SpeechEvent.Partial("heard 2"), event)
        assertEquals(audio.toList(), inner.chunks.last().toList())
    }

    @Test
    fun `closes the recogniser it wraps`() {
        val inner = Recording()

        PrimedSpeechRecogniser(inner).close()

        assertTrue(inner.closed)
    }

    @Test
    fun `closes the recogniser it wraps when priming fails`() {
        val inner = Recording(failure = IllegalStateException("The speech encoder failed"))

        assertFailsWith<IllegalStateException> { PrimedSpeechRecogniser(inner) }

        assertTrue(inner.closed)
    }

    @Test
    fun `primes for the length it is given`() {
        val inner = Recording()
        PrimedSpeechRecogniser(inner, seconds = 1.25f)

        assertEquals(20_000, inner.chunks.single().size)
    }

    @Test
    fun `sends nothing first when priming is off`() {
        val inner = Recording()
        PrimedSpeechRecogniser(inner, seconds = 0f)

        assertTrue(inner.chunks.isEmpty())
    }
}

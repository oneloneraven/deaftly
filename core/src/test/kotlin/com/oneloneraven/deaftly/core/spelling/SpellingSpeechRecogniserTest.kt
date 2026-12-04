package com.oneloneraven.deaftly.core.spelling

import com.oneloneraven.deaftly.core.speech.FakeSpeechRecogniser
import com.oneloneraven.deaftly.core.speech.SPEECH_CHUNK_SAMPLES
import com.oneloneraven.deaftly.core.speech.SpeechEvent
import com.oneloneraven.deaftly.core.speech.SpeechHypothesis
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SpellingSpeechRecogniserTest {
    private val chunk = FloatArray(SPEECH_CHUNK_SAMPLES)
    private val british = SpellingConverter(mapOf("color" to "colour"))

    @Test
    fun convertsPartialsUtterancesAndHypotheses() {
        val fake =
            FakeSpeechRecogniser(
                listOf(
                    SpeechEvent.Partial("Nice color"),
                    null,
                    SpeechEvent.Utterance("Nice color", listOf(SpeechHypothesis("nice color", -1f), SpeechHypothesis("ice color", -2f))),
                ),
            )
        val recogniser = SpellingSpeechRecogniser(fake, british)
        assertEquals(SpeechEvent.Partial("Nice colour"), recogniser.accept(chunk))
        assertNull(recogniser.accept(chunk))
        assertEquals(
            SpeechEvent.Utterance("Nice colour", listOf(SpeechHypothesis("nice colour", -1f), SpeechHypothesis("ice colour", -2f))),
            recogniser.accept(chunk),
        )
    }

    @Test
    fun closesTheWrappedRecogniser() {
        val fake = FakeSpeechRecogniser(emptyList())
        SpellingSpeechRecogniser(fake, british).close()
        assertTrue(fake.isClosed)
    }
}

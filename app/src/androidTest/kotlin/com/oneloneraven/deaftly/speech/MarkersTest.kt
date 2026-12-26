package com.oneloneraven.deaftly.speech

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.oneloneraven.deaftly.core.speech.SpeechEvent
import com.oneloneraven.deaftly.core.speech.SpeechHypothesis
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class MarkersTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private val utterance =
        SpeechEvent.Utterance(
            "I can bouque a table for Saturday",
            listOf(SpeechHypothesis("i can bouque a table for saturday", -2f), SpeechHypothesis("i can book a table for saturday", -2.5f)),
        )

    @Test
    fun marksWithTheShippedWordListFastEnoughToKeepUp() {
        val markers = Markers(context, loadCasing(context))
        val prepareStart = System.nanoTime()
        markers.prepare()
        val prepareMillis = (System.nanoTime() - prepareStart) / NANOS_PER_MILLI
        val marks = markers.mark(utterance)
        val warmStart = System.nanoTime()
        markers.mark(utterance)
        val warmMillis = (System.nanoTime() - warmStart) / NANOS_PER_MILLI
        println("marking.prepareMillis=$prepareMillis marking.warmMillis=$warmMillis")

        assertEquals(listOf("bouque"), marks.map { utterance.text.substring(it.start, it.end) })
        assertEquals("book", marks.single().alternatives.first())
        assertTrue(warmMillis < MAX_WARM_MILLIS, "warm marking took $warmMillis ms")
    }

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000L
        const val MAX_WARM_MILLIS = 250L
    }
}

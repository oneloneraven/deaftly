package com.oneloneraven.deaftly.core.marking

import com.oneloneraven.deaftly.core.chat.WordMark
import com.oneloneraven.deaftly.core.speech.SpeechHypothesis
import com.oneloneraven.deaftly.core.spelling.WordList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TranscriptMarkerTest {
    private val words =
        WordList(
            mapOf(
                "i" to 10,
                "can" to 10,
                "book" to 10,
                "a" to 10,
                "table" to 10,
                "back" to 10,
                "bug" to 20,
                "there" to 10,
                "council" to 20,
                "counsel" to 35,
                "tax" to 20,
                "pay" to 10,
                "my" to 10,
                "the" to 10,
                "obscure" to 70,
                "anita" to 50,
                "booker" to 50,
                "at" to 10,
            ),
        )
    private val marker = TranscriptMarker(words)

    private fun marked(
        text: String,
        level: MarkingLevel,
        vararg hypotheses: Pair<String, Float>,
    ): List<String> =
        marker
            .mark(
                text,
                hypotheses.map {
                    SpeechHypothesis(it.first, it.second)
                },
                level,
            ).map { text.substring(it.start, it.end) }

    @Test
    fun marksWordsThatArentRealWords() {
        assertEquals(listOf("bouque"), marked("I can bouque a table", MarkingLevel.UnknownWords))
    }

    @Test
    fun rareWordsAboveTheFlagLevelAreMarked() {
        assertEquals(listOf("obscure"), marked("the obscure book", MarkingLevel.UnknownWords))
    }

    @Test
    fun contractionsAndPossessivesOfRealWordsArentMarked() {
        assertTrue(marked("there'd the book's", MarkingLevel.UnknownWords).isEmpty())
    }

    @Test
    fun initialismsArentMarked() {
        assertTrue(marked("GCHQ the TVs the TV's", MarkingLevel.UnknownWords).isEmpty())
        assertEquals(listOf("Gchq"), marked("Gchq the book", MarkingLevel.UnknownWords))
    }

    @Test
    fun offMarksNothing() {
        assertTrue(marked("I can bouque a table", MarkingLevel.Off, "i can book a table" to -1f).isEmpty())
    }

    @Test
    fun disagreementWithinTheMarginMarksRealWords() {
        val hypotheses = arrayOf("pay my counsel tax" to -3f, "pay my council tax" to -3.5f, "pay a counsel tax" to -6f)
        assertEquals(listOf("counsel"), marked("Pay my counsel tax", MarkingLevel.Tight, *hypotheses))
        assertEquals(listOf("counsel"), marked("Pay my counsel tax", MarkingLevel.Medium, *hypotheses))
        assertTrue(marked("Pay my counsel tax", MarkingLevel.UnknownWords, *hypotheses).isEmpty())
    }

    @Test
    fun aWiderMarginMarksMore() {
        val hypotheses = arrayOf("pay my counsel tax" to -3f, "pay a counsel tax" to -4.5f)
        assertTrue(marked("Pay my counsel tax", MarkingLevel.Tight, *hypotheses).isEmpty())
        assertEquals(listOf("my"), marked("Pay my counsel tax", MarkingLevel.Medium, *hypotheses))
    }

    @Test
    fun extraTrailingWordsInAHypothesisAreIgnored() {
        assertTrue(
            marked("Pay my council tax", MarkingLevel.Medium, "pay my council tax" to -1f, "pay my council tax back" to -1.2f).isEmpty(),
        )
    }

    @Test
    fun aRunOfDisagreeingWordsIsOneMarkWithThePhraseAsItsAlternative() {
        val marks =
            marker.mark(
                "Anita book a table",
                listOf(
                    SpeechHypothesis("anita book a table", -2f),
                    SpeechHypothesis("anita booker table", -2.5f),
                    SpeechHypothesis("anita book at table", -2.7f),
                ),
                MarkingLevel.Tight,
            )
        assertEquals(listOf(WordMark(6, 12, listOf("booker", "book at"))), marks)
    }

    @Test
    fun anUnknownWordInsideADisagreementJoinsItsMark() {
        assertEquals(
            listOf("bouque a"),
            marked("I can bouque a table", MarkingLevel.Tight, "i can bouque a table" to -2f, "i can back table" to -2.5f),
        )
    }

    @Test
    fun theEnginesAlternativeComesFirst() {
        val marks =
            marker.mark(
                "Pay my counsel tax",
                listOf(SpeechHypothesis("pay my counsel tax", -3f), SpeechHypothesis("pay my council tax", -3.5f)),
                MarkingLevel.Tight,
            )
        assertEquals(listOf(WordMark(7, 14, marks.single().alternatives)), marks)
        assertEquals("council", marks.single().alternatives.first())
    }
}

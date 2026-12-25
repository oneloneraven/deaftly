package com.oneloneraven.deaftly.core.chat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WordMarkTest {
    private val empty = Conversation(Participant.defaultA("Me"), Participant.defaultB("Them"))

    private val heard =
        empty.appendTranscribed(
            "  I can bouque a nite table",
            listOf(WordMark(8, 14, listOf("book", "back")), WordMark(17, 21, listOf("night"))),
        )

    @Test
    fun transcribedMarksFollowTheTrimmedText() {
        val message = heard.messages.single()
        assertEquals("I can bouque a nite table", message.plainText)
        assertEquals(listOf("bouque", "nite"), message.marks.map { message.plainText.substring(it.start, it.end) })
    }

    @Test
    fun correctingReplacesTheWordAndShiftsLaterMarks() {
        val message = heard.correctWord(0, 6, "book").messages.single()
        assertEquals("I can book a nite table", message.plainText)
        assertEquals(WordMark(6, 10, listOf("bouque", "back"), corrected = true), message.marks[0])
        assertEquals("nite", message.plainText.substring(message.marks[1].start, message.marks[1].end))
    }

    @Test
    fun correctingKeepsACapitalAndCanBeUndone() {
        val capital = empty.appendTranscribed("Bouque it", listOf(WordMark(0, 6, listOf("book"))))
        val corrected = capital.correctWord(0, 0, "book")
        assertEquals("Book it", corrected.messages.single().plainText)
        assertEquals(
            "Bouque it",
            corrected
                .correctWord(0, 0, "bouque")
                .messages
                .single()
                .plainText,
        )
    }

    @Test
    fun casingFollowsThePositionNotTheHeardWord() {
        val pronoun = empty.appendTranscribed("So I can", listOf(WordMark(3, 4, listOf("at"))))
        assertEquals(
            "So at can",
            pronoun
                .correctWord(0, 3, "at")
                .messages
                .single()
                .plainText,
        )
        val article = empty.appendTranscribed("So a can. A table", listOf(WordMark(3, 4, listOf("i")), WordMark(10, 11, listOf("the"))))
        assertEquals(
            "So I can. A table",
            article
                .correctWord(0, 3, "i")
                .messages
                .single()
                .plainText,
        )
        assertEquals(
            "So a can. The table",
            article
                .correctWord(0, 10, "the")
                .messages
                .single()
                .plainText,
        )
    }

    @Test
    fun keepingAWordClearsOnlyItsMark() {
        val message = heard.keepWord(0, 6).messages.single()
        assertEquals("I can bouque a nite table", message.plainText)
        assertEquals(listOf(15), message.marks.map { it.start })
    }

    @Test
    fun editingAMessageDropsItsMarks() {
        assertTrue(
            heard
                .replaceMessage(0, RichText.spans("I can book a table"), null)
                .messages
                .single()
                .marks
                .isEmpty(),
        )
    }

    @Test
    fun aNameOrInitialismKeepsItsOwnCapitals() {
        val chat = empty.appendTranscribed("GCHQ in Britain", listOf(WordMark(0, 4, listOf("iPhone")), WordMark(8, 15, listOf("written"))))
        val corrected = chat.correctWord(0, 8, "written").correctWord(0, 0, "iPhone")
        assertEquals("iPhone in written", corrected.messages.single().plainText)
        val undone = corrected.correctWord(0, 0, "GCHQ").correctWord(0, 8, "Britain")
        assertEquals("GCHQ in Britain", undone.messages.single().plainText)
        assertEquals(
            listOf("GCHQ", "Britain"),
            corrected.messages
                .single()
                .marks
                .map { it.alternatives.first() },
        )
    }
}

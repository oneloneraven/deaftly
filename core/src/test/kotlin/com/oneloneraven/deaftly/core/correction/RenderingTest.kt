package com.oneloneraven.deaftly.core.correction

import com.oneloneraven.deaftly.core.speech.SpeechHypothesis
import kotlin.test.Test
import kotlin.test.assertEquals

class RenderingTest {
    private fun render(
        text: String,
        vararg edits: Edit,
    ) = rendered(text, scoringTokens(text) { it }, edits.toList())

    @Test
    fun insertsAWordAtTheStartAndKeepsTheCapital() {
        assertEquals("I easy enough", render("Easy enough", Edit(0, 0, listOf("i"))))
        assertEquals("Yeah don't go", render("Don't go", Edit(0, 0, listOf("yeah"))))
        assertEquals("Yeah I know", render("I know", Edit(0, 0, listOf("yeah"))))
    }

    @Test
    fun insertsAtTheEndAndInTheMiddle() {
        assertEquals("Yeah I", render("Yeah", Edit(1, 1, listOf("i"))))
        assertEquals("Not going to say names", render("Going to say names", Edit(0, 0, listOf("not"))))
        assertEquals("I do not think", render("I do think", Edit(2, 2, listOf("not"))))
    }

    @Test
    fun substitutesAndDeletesWholeWords() {
        assertEquals("Going to say names", render("Going to say name", Edit(3, 4, listOf("names"))))
        assertEquals("I do", render("I I do", Edit(0, 1, emptyList())))
    }

    @Test
    fun rewritesAContractionAnEditSplits() {
        assertEquals("It was fine", render("It's fine", Edit(1, 2, listOf("was"))))
        assertEquals("It's not fine", render("It's fine", Edit(2, 2, listOf("not"))))
    }

    @Test
    fun appliesSeveralEditsFromTheRight() {
        assertEquals("I think it is good", render("Think it good", Edit(0, 0, listOf("i")), Edit(2, 2, listOf("is"))))
    }

    @Test
    fun writesNewWordsAsTheGuessWroteThemInTheUsersSpelling() {
        val text = "I like the"
        val message = message(text, listOf(SpeechHypothesis("i like the color", -1f)), emptyMap()) { if (it == "color") "colour" else it }
        val edit = message.candidates.keys.single()
        assertEquals(listOf("colour"), edit.words)
        assertEquals("I like the color", rendered(text, message.tokens, listOf(edit)) { message.candidates[it]?.written })
    }

    @Test
    fun keepsAContractionTheGuessWrote() {
        val text = "Fine"
        val message = message(text, listOf(SpeechHypothesis("it's fine", -1f)), emptyMap()) { it }
        val edit = message.candidates.keys.single()
        assertEquals(listOf("it", "is"), edit.words)
        assertEquals("It's fine", rendered(text, message.tokens, listOf(edit)) { message.candidates[it]?.written })
    }

    @Test
    fun leavesTextWithoutGuessesAlone() {
        val corrector = assetCorrector()
        assertEquals("Easy enough", corrector.correct("Easy enough", emptyList()) { emptyList() })
        assertEquals("Easy enough", corrector.correct("Easy enough", listOf(SpeechHypothesis("easy enough", -7f))) { emptyList() })
    }
}

package com.oneloneraven.deaftly.core.marking

import kotlin.test.Test
import kotlin.test.assertEquals

class WordAlignmentTest {
    private fun words(text: String) = text.split(' ')

    @Test
    fun pairsSubstitutedWordsAndKeepsMatches() {
        assertEquals(
            listOf(AlignedWord(0, 0), AlignedWord(1, 1), AlignedWord(2, 2)),
            alignWords(words("i like tea"), words("i'd like tea")),
        )
    }

    @Test
    fun reportsDeletionsAndInsertions() {
        assertEquals(
            listOf(AlignedWord(0, 0), AlignedWord(1, null), AlignedWord(2, 1)),
            alignWords(words("a big dog"), words("a dog")),
        )
        assertEquals(
            listOf(AlignedWord(0, 0), AlignedWord(1, 1), AlignedWord(null, 2)),
            alignWords(words("a dog"), words("a dog barked")),
        )
    }

    @Test
    fun measuresEditDistance() {
        assertEquals(0, editDistance("book", "book"))
        assertEquals(4, editDistance("bouque", "book"))
    }
}

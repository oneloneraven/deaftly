package com.oneloneraven.deaftly.core.spelling

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WordListTest {
    private val words = WordList.parse(sequenceOf("book\t10", "peckham\t70", ""))

    @Test
    fun looksUpWordsWhateverTheirCase() {
        assertTrue("Book" in words)
        assertEquals(70, words.level("PECKHAM"))
    }

    @Test
    fun missingWordsHaveNoLevel() {
        assertFalse("bouque" in words)
        assertNull(words.level("bouque"))
    }
}

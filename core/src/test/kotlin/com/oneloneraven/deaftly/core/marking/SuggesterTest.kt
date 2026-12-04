package com.oneloneraven.deaftly.core.marking

import com.oneloneraven.deaftly.core.spelling.WordList
import kotlin.test.Test
import kotlin.test.assertEquals

class SuggesterTest {
    private val words = WordList(mapOf("book" to 10, "back" to 10, "bug" to 20, "bouquet" to 50, "brook" to 40, "bike" to 20, "boo" to 60))
    private val suggester = Suggester(words)

    @Test
    fun soundAlikesComeFirstThenCommonness() {
        assertEquals(listOf("book", "back", "bike"), suggester.suggest("bouque"))
    }

    @Test
    fun theEnginesRealAlternativesLeadAndInventedOnesAreDropped() {
        assertEquals(listOf("brook", "book", "back"), suggester.suggest("bouque", listOf("brook", "brouk", "bouque")))
    }
}

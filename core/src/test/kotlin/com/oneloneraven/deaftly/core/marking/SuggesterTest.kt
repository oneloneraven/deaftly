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

    @Test
    fun aMadeUpWordInAPhraseIsReplacedAndTheRestKept() {
        assertEquals(listOf("book bug", "back bug", "bike bug"), suggester.suggest("bouque bug"))
    }

    @Test
    fun everyMadeUpWordInAPhraseIsReplaced() {
        assertEquals(listOf("book book", "back back", "bike bike"), suggester.suggest("bouque bouque"))
    }

    @Test
    fun aPhraseKeepsToTheEnginesAlternativesWhenItHasAny() {
        assertEquals(listOf("brook bug"), suggester.suggest("bouque bug", listOf("brook bug")))
    }

    @Test
    fun aPhraseWithNothingToReplaceOffersNothing() {
        assertEquals(emptyList(), suggester.suggest("book bug"))
        assertEquals(emptyList(), suggester.suggest("zzyzx 42"))
    }

    @Test
    fun anInitialismIsNeverReplacedBySoundAlikes() {
        assertEquals(emptyList(), suggester.suggest("GCHQ"))
        assertEquals(listOf("GCHQ book", "GCHQ back", "GCHQ bike"), suggester.suggest("GCHQ bouque"))
    }
}

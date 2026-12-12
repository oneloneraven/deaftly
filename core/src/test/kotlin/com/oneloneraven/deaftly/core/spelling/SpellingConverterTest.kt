package com.oneloneraven.deaftly.core.spelling

import kotlin.test.Test
import kotlin.test.assertEquals

class SpellingConverterTest {
    private val british = SpellingConverter.parse(sequenceOf("color\tcolour", "recognize\trecognise", "colors\tcolours", ""))

    @Test
    fun convertsEachListedWord() {
        assertEquals("I recognise the colour", british.convert("I recognize the color"))
    }

    @Test
    fun keepsTheWordsCapitalisation() {
        assertEquals("Colour and COLOURS", british.convert("Color and COLORS"))
    }

    @Test
    fun leavesOtherWordsAndPunctuationAlone() {
        assertEquals("check, the colourful color's", british.convert("check, the colourful color's"))
    }

    @Test
    fun okayBecomesOkInTheSameCase() {
        assertEquals("Ok OK ok", SpellingConverter(mapOf("okay" to "ok")).convert("Okay OKAY okay"))
    }
}

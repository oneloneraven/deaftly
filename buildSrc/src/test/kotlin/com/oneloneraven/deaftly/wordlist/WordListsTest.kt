package com.oneloneraven.deaftly.wordlist

import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class WordListsTest {
    private val work = createTempDirectory("word-lists").toFile()

    private val varcon =
        listOf(
            "# check <verified> (level 10)",
            "A CV: check / B C: cheque | bank",
            "A B: check | verify",
            "A Cv: color / B C: colour",
            "A Z: recognize / B: recognise",
            "A C D 1: program / B Dv 2: programme | <N>",
            "A B 1: program / AV BV 2: programme | <V>",
            "A C: draft / B: draught | current of air",
            "A B: draft | <N> writing",
            "A B. Z: among / AV B Zv: amongst",
            "A Z: abnormalize / B: abnormalise",
        )

    private val everyWord =
        setOf(
            "check",
            "cheque",
            "colour",
            "color",
            "recognise",
            "recognize",
            "program",
            "programme",
            "draft",
            "draught",
            "among",
            "amongst",
        )

    private fun conversions(
        column: Char,
        foreign: Set<String>,
    ) = spellingConversions(varcon, column, everyWord - foreign)

    @Test
    fun britishConvertsOnlyWhenEveryLineAgrees() {
        val british = conversions('B', setOf("color", "recognize"))
        assertEquals("colour", british["color"])
        assertEquals("recognise", british["recognize"])
        assertFalse("check" in british)
        assertFalse("program" in british)
        assertFalse("draft" in british)
    }

    @Test
    fun americanConvertsBackFromBritish() {
        val american = conversions('A', setOf("colour", "recognise", "cheque", "programme"))
        assertEquals("color", american["colour"])
        assertEquals("check", american["cheque"])
        assertEquals("program", american["programme"])
        assertEquals("recognize", american["recognise"])
    }

    @Test
    fun canadianFallsBackToZThenB() {
        val canadian = conversions('C', setOf("recognise", "color"))
        assertEquals("recognize", canadian["recognise"])
        assertEquals("colour", canadian["color"])
    }

    @Test
    fun australianFallsBackToB() {
        val australian = conversions('D', setOf("recognize", "programme"))
        assertEquals("recognise", australian["recognize"])
        assertEquals("program", australian["programme"])
    }

    @Test
    fun wordsAlreadyAcceptedAreNeverConverted() {
        assertFalse("among" in conversions('B', setOf("color")))
    }

    @Test
    fun conversionsOnlyTargetAcceptedWords() {
        assertFalse("abnormalize" in conversions('B', setOf("abnormalize")))
    }

    @Test
    fun wordLevelsKeepTheLowestLevelAndSkipOtherCategories() {
        val final = work.resolve("final").apply { mkdirs() }
        final.resolve("english-words.10").writeText("the\nColour\n")
        final.resolve("british-words.50").writeText("colour\nlorry\n")
        final.resolve("british-abbreviations.10").writeText("bbc\n")
        final.resolve("american-words.10").writeText("color\n")
        final.resolve("english-words.80").writeText("obscure\n")
        assertEquals(
            mapOf("colour" to 10, "lorry" to 50, "the" to 10),
            wordLevels(final, listOf("english", "british")),
        )
    }

    @Test
    fun okayIsNeverAWordAndAlwaysBecomesOk() {
        assertEquals(mapOf("hello" to 10, "ok" to 35), withoutHouseReplaced(mapOf("hello" to 10, "ok" to 35, "okay" to 35)))
        assertEquals(mapOf("color" to "colour", "okay" to "ok"), withHouseSpellings(mapOf("color" to "colour")))
    }

    @Test
    fun casedWordsAreThoseHeldInOnlyOneCapitalisedForm() {
        val final = work.resolve("final").apply { mkdirs() }
        final.resolve("english-words.10").writeText("mark\nin\n")
        final.resolve("american-words.10").writeText("gray\n")
        final.resolve("english-upper.35").writeText("OK\nBritain\nMark\nCd\niPhone\n")
        final.resolve("english-proper-names.50").writeText("Gray\nHollywood\n")
        final.resolve("english-abbreviations.35").writeText("TV\nTVs\nIN\nCD\nMr\ncpd\n")
        final.resolve("english-upper.80").writeText("Obscura\n")
        assertEquals(setOf("Britain", "CPD", "Hollywood", "TV", "TVs", "iPhone"), casedWords(final))
        assertEquals(setOf("CD", "CPD", "IN", "OK", "TV"), initialisms(final))
    }
}

package com.oneloneraven.deaftly.wordlist

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class ExtraWordTest {
    private val extra = parseExtraWords(listOf("app\t35", "maths\t35\tbritish,australian", "TikTok\t60", "Mr\t35", "bros\t35", ""))

    @Test
    fun extraWordsJoinTheVarietiesTheyAreListedFor() {
        val british = withExtraWords(mapOf("book" to 10), extra, "british")
        assertEquals(mapOf("app" to 35, "book" to 10, "bros" to 35, "maths" to 35, "mr" to 35, "tiktok" to 60), british)
        assertFalse("maths" in withExtraWords(emptyMap(), extra, "american"))
    }

    @Test
    fun aWordKeepsItsLowestLevel() {
        assertEquals(20, withExtraWords(mapOf("app" to 20), extra, "british")["app"])
        assertEquals(35, withExtraWords(mapOf("app" to 70), extra, "british")["app"])
    }

    @Test
    fun theFormListedDecidesTheCapitals() {
        assertEquals(setOf("Britain", "Mr", "TikTok"), withExtraForms(setOf("Britain", "Bros", "MR"), extra))
    }

    @Test
    fun mistakesInTheListStopTheBuild() {
        listOf(listOf("app"), listOf("app\t35\tscottish"), listOf("app\t35", "App\t60"), listOf("app\tlow")).forEach {
            assertFailsWith<IllegalArgumentException> { parseExtraWords(it) }
        }
    }
}

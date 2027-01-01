package com.oneloneraven.deaftly.speech

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.core.spelling.EnglishVariety
import com.oneloneraven.deaftly.core.spelling.WordList
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val EVERYDAY_LEVEL = 60

@RunWith(AndroidJUnit4::class)
class ShippedWordListsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun words(variety: EnglishVariety) =
        context.assets
            .open("$WORD_LIST_DIR/${variety.assetName}-words.tsv")
            .bufferedReader()
            .useLines(WordList::parse)

    @Test
    fun britishConvertsUsSpellingButLeavesSenseDependentWordsAsHeard() {
        val british = loadSpelling(context, EnglishVariety.BRITISH)
        assertEquals(
            "I recognise the colour of the check, the program and the meter",
            british.convert("I recognize the color of the check, the program and the meter"),
        )
    }

    @Test
    fun americanConvertsBritishSpelling() {
        val american = loadSpelling(context, EnglishVariety.AMERICAN)
        assertEquals("I recognize the color of the check", american.convert("I recognise the colour of the cheque"))
    }

    @Test
    fun everyVarietyConvertsOnlyToItsOwnWords() {
        EnglishVariety.entries.forEach { variety ->
            val words = words(variety)
            val spelling = loadSpelling(context, variety)
            listOf("color", "colour", "recognize", "recognise").forEach { word ->
                assertTrue(spelling.convert(word) in words, "${variety.assetName}: $word")
            }
        }
    }

    @Test
    fun bothSpellingsOfSenseDependentWordsAreRealBritishWords() {
        val british = words(EnglishVariety.BRITISH)
        listOf("check", "cheque", "program", "programme", "meter", "metre", "tire", "tyre", "practice", "practise").forEach {
            assertTrue(it in british, it)
        }
    }

    @Test
    fun namesAndInitialismsAreCasedAndOrdinaryWordsAreNot() {
        assertEquals(
            "In Britain and Hollywood the TV and CPD people from GCHQ mark the gray, ok",
            loadCasing(
                context,
            ).convert("In britain and hollywood the tv and cpd people from g c h q mark the gray, ok"),
        )
    }

    @Test
    fun modernAndEverydayWordsAreKnown() {
        val everywhere =
            listOf("app", "tech", "admin", "Mr", "Dr", "cafe", "lockdown", "influencer", "neurodiversity", "WhatsApp", "TikTok")
        EnglishVariety.entries.forEach { variety ->
            val words = words(variety)
            everywhere.forEach { assertTrue(words.isWord(it, EVERYDAY_LEVEL), "${variety.assetName}: $it") }
        }
        assertTrue(words(EnglishVariety.BRITISH).isWord("maths", EVERYDAY_LEVEL))
        assertEquals(
            "Mr and Mrs who sent the app to the Dr on WhatsApp and TikTok",
            loadCasing(context).convert("mr and mrs who sent the app to the dr on whatsapp and tiktok"),
        )
    }

    @Test
    fun theNoticesShip() {
        listOf("SCOWL-NOTICE.txt", "VARCON-NOTICE.txt").forEach { name ->
            assertTrue(context.assets.open("$WORD_LIST_DIR/$name").use { it.available() } > 0, name)
        }
    }
}

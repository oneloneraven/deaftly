package com.oneloneraven.deaftly.core.marking

import com.oneloneraven.deaftly.core.spelling.WordList
import org.junit.Assume.assumeTrue
import java.io.File
import kotlin.test.Test

// Spike #448: writes the app's own suggestions for marked words with a longer list, so a language model's reranking
// can be measured. Runs only when SUGGESTION_POOL_IN, SUGGESTION_POOL_OUT and SUGGESTION_POOL_WORDS are set.
class SuggestionPoolProbe {
    @Test
    fun writeSuggestionPools() {
        val input = System.getenv("SUGGESTION_POOL_IN")
        val output = System.getenv("SUGGESTION_POOL_OUT")
        val wordList = System.getenv("SUGGESTION_POOL_WORDS")
        assumeTrue(input != null && output != null && wordList != null)
        val words = File(wordList).useLines { WordList.parse(it) }
        val suggester = Suggester(words)
        File(output).printWriter().use { out ->
            File(input).forEachLine { word ->
                out.println(word + "\t" + suggester.suggest(word, emptyList(), POOL).joinToString("|"))
            }
        }
    }

    private companion object {
        const val POOL = 20
    }
}

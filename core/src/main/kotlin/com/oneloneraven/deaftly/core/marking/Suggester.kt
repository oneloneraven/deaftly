package com.oneloneraven.deaftly.core.marking

import com.oneloneraven.deaftly.core.spelling.WordList
import org.apache.commons.codec.language.DoubleMetaphone
import kotlin.math.abs

internal const val REAL_WORD_LEVEL = 60
private const val POOL_LEVEL = 70
private const val MAX_EDITS = 2
private const val MIN_EDITABLE_LENGTH = 3

public class Suggester(
    private val words: WordList,
) {
    private val metaphone = DoubleMetaphone()
    private val pool by lazy { words.wordsUpTo(POOL_LEVEL).filter { word -> word.all(Char::isLetter) } }
    private val bySound by lazy {
        val index = HashMap<String, MutableList<String>>()
        pool.forEach { word -> codes(word).forEach { index.getOrPut(it) { ArrayList() } += word } }
        index
    }

    public fun prepare() {
        val _ = bySound
    }

    public fun suggest(
        word: String,
        alternatives: List<String> = emptyList(),
        count: Int = DEFAULT_COUNT,
    ): List<String> {
        val heard = word.lowercase()
        val fromEngine =
            alternatives
                .map(String::lowercase)
                .filter { it.isNotBlank() && it != heard && it.split(' ').all { part -> words.isWord(part, REAL_WORD_LEVEL) } }
        if (' ' in heard) return fromEngine.distinct().take(count)
        val sound = codes(heard).flatMap { bySound[it].orEmpty() }.toSet()
        val near =
            if (heard.length < MIN_EDITABLE_LENGTH) {
                sound
            } else {
                sound + pool.filter { abs(it.length - heard.length) <= MAX_EDITS && editDistance(it, heard) <= MAX_EDITS }
            }
        val ranked =
            (near - heard).sortedWith(
                compareBy<String>({ it !in sound }, { words.level(it) ?: Int.MAX_VALUE }, { editDistance(it, heard) }, { it }),
            )
        return (fromEngine + ranked).distinct().take(count)
    }

    private fun codes(word: String): Set<String> =
        setOfNotNull(metaphone.doubleMetaphone(word), metaphone.doubleMetaphone(word, true)).filter { it.isNotEmpty() }.toSet()

    public companion object {
        public const val DEFAULT_COUNT: Int = 3
    }
}

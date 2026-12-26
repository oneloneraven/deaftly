package com.oneloneraven.deaftly.core.marking

import com.oneloneraven.deaftly.core.spelling.WordList
import com.oneloneraven.deaftly.core.spelling.isInitialism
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
        val heard = lowercased(word)
        val fromEngine =
            alternatives
                .map(::lowercased)
                .filter { it.isNotBlank() && it != heard && it.split(' ').all(::isReal) }
        val fallback =
            when {
                isInitialism(heard) -> emptyList()
                ' ' !in heard -> soundAlikes(heard)
                fromEngine.isEmpty() -> phrasesLike(heard, count)
                else -> emptyList()
            }
        return (fromEngine + fallback).distinct().take(count)
    }

    private fun phrasesLike(
        heard: String,
        count: Int,
    ): List<String> {
        val options = heard.split(' ').map { word -> if (isReal(word)) listOf(word) else soundAlikes(word).ifEmpty { listOf(word) } }
        return List(count) { choice -> options.joinToString(" ") { it.getOrElse(choice) { _ -> it.first() } } }.filter { it != heard }
    }

    private fun lowercased(phrase: String): String = phrase.split(' ').joinToString(" ") { if (isInitialism(it)) it else it.lowercase() }

    private fun isReal(word: String): Boolean = word.any(Char::isDigit) || isInitialism(word) || words.isWord(word, REAL_WORD_LEVEL)

    private fun soundAlikes(heard: String): List<String> {
        val sound = codes(heard).flatMap { bySound[it].orEmpty() }.toSet()
        val near =
            if (heard.length < MIN_EDITABLE_LENGTH) {
                sound
            } else {
                sound + pool.filter { abs(it.length - heard.length) <= MAX_EDITS && editDistance(it, heard) <= MAX_EDITS }
            }
        return (near - heard).sortedWith(
            compareBy<String>({ it !in sound }, { words.level(it) ?: Int.MAX_VALUE }, { editDistance(it, heard) }, { it }),
        )
    }

    private fun codes(word: String): Set<String> =
        setOfNotNull(metaphone.doubleMetaphone(word), metaphone.doubleMetaphone(word, true)).filter { it.isNotEmpty() }.toSet()

    public companion object {
        public const val DEFAULT_COUNT: Int = 3
    }
}

package com.oneloneraven.deaftly.core.spelling

private val CLITICS = listOf("'d", "'ll", "'m", "'re", "'s", "'ve")

internal fun cliticOf(lower: String): String? = CLITICS.firstOrNull { lower.endsWith(it) && lower.length > it.length }

public class WordList(
    private val levels: Map<String, Int>,
) {
    public fun level(word: String): Int? = levels[word.lowercase()]

    public operator fun contains(word: String): Boolean = word.lowercase() in levels

    // SCOWL lists only common contractions, so "there'd" or "Peckham's" count when the word before the apostrophe does.
    public fun isWord(
        word: String,
        maxLevel: Int,
    ): Boolean {
        val lower = word.lowercase()
        val clitic = cliticOf(lower)
        return isListed(lower, maxLevel) || (clitic != null && isListed(lower.dropLast(clitic.length), maxLevel))
    }

    private fun isListed(
        word: String,
        maxLevel: Int,
    ): Boolean = (levels[word] ?: Int.MAX_VALUE) <= maxLevel

    public fun wordsUpTo(maxLevel: Int): List<String> = levels.filterValues { it <= maxLevel }.keys.toList()

    public companion object {
        public fun parse(lines: Sequence<String>): WordList =
            WordList(
                lines.filter { it.isNotBlank() }.associate { line ->
                    val (word, level) = line.split('\t', limit = 2)
                    word to level.trim().toInt()
                },
            )
    }
}

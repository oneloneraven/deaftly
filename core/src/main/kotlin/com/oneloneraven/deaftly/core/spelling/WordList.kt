package com.oneloneraven.deaftly.core.spelling

public class WordList(
    private val levels: Map<String, Int>,
) {
    public fun level(word: String): Int? = levels[word.lowercase()]

    public operator fun contains(word: String): Boolean = word.lowercase() in levels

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

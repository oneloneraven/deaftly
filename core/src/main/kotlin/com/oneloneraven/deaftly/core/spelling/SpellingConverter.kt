package com.oneloneraven.deaftly.core.spelling

private val WORD = Regex("[\\p{L}']+")

public class SpellingConverter(
    private val conversions: Map<String, String>,
) {
    public fun convert(text: String): String =
        WORD.replace(text) { match ->
            val word = match.value
            val converted = conversions[word.lowercase()] ?: return@replace word
            when {
                word.length > 1 && word.all { !it.isLetter() || it.isUpperCase() } -> converted.uppercase()
                word.first().isUpperCase() -> converted.replaceFirstChar { it.uppercaseChar() }
                else -> converted
            }
        }

    public companion object {
        public fun parse(lines: Sequence<String>): SpellingConverter =
            SpellingConverter(
                lines.filter { it.isNotBlank() }.associate { line ->
                    val (from, to) = line.split('\t', limit = 2)
                    from to to.trim()
                },
            )
    }
}

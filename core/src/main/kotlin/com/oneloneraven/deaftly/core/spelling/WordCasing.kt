package com.oneloneraven.deaftly.core.spelling

private val LETTER = Regex("[a-zA-Z]")
private val LAST_LETTER = Regex("[a-zA-Z]('s)?")
private val INITIALISM = Regex("\\p{Lu}{2,}('?s)?")
private val WORDS_ON_THEIR_OWN = setOf("a", "i")

internal fun isInitialism(word: String): Boolean = INITIALISM.matches(word)

public class WordCasing(
    private val forms: Map<String, String>,
    private val initialisms: Set<String>,
) {
    public fun convert(text: String): String {
        val words = text.split(' ').filter(String::isNotEmpty)
        val shown = ArrayList<String>()
        var at = 0
        while (at < words.size) {
            val letters = lettersFrom(words, at)
            val rest = words.getOrNull(at + letters.size)?.takeIf { isRestOf(letters, it) }
            shown +=
                when {
                    rest != null -> listOf(initialism(letters) + cased(rest))
                    letters.size > 1 -> joined(letters)
                    else -> listOf(cased(words[at]))
                }
            at += (letters.size + if (rest != null) 1 else 0).coerceAtLeast(1)
        }
        return shown.joinToString(" ")
    }

    private fun lettersFrom(
        words: List<String>,
        start: Int,
    ): List<String> {
        val letters = words.drop(start).takeWhile(LETTER::matches)
        val next = words.getOrNull(start + letters.size)
        return if (next != null && LAST_LETTER.matches(next)) letters + next else letters
    }

    // The engine writes GCHQ as "g c hq", but "u k tv" is two initialisms.
    private fun isRestOf(
        letters: List<String>,
        next: String,
    ): Boolean =
        letters.size > 1 && isInitialism(cased(next)) && joined(letters) == listOf(initialism(letters)) && !isKnown(initialism(letters))

    // "It is a I don't know" is a restart, not AI, so a run of only "a" and "I" is left as heard.
    private fun joined(letters: List<String>): List<String> {
        val first = if (isOwnWord(letters.first())) 1 else 0
        val last = if (isOwnWord(letters.last())) letters.size - 1 else letters.size
        val known =
            listOf(0 to letters.size, first to letters.size, 0 to last, first to last)
                .firstOrNull { (from, to) -> to - from > 1 && isKnown(initialism(letters.subList(from, to))) }
        return when {
            letters.all(::isOwnWord) -> letters
            known != null -> letters.take(known.first) + initialism(letters.subList(known.first, known.second)) + letters.drop(known.second)
            last - first == 1 -> letters
            else -> listOf(initialism(letters))
        }
    }

    private fun isOwnWord(letter: String): Boolean = letter.lowercase() in WORDS_ON_THEIR_OWN

    private fun isKnown(initialism: String): Boolean = initialism.removeSuffix("'s") in initialisms

    private fun initialism(letters: List<String>): String = letters.joinToString("") { it.replaceFirstChar(Char::uppercaseChar) }

    private fun cased(word: String): String {
        val lower = word.lowercase()
        val clitic = cliticOf(lower).orEmpty()
        return forms[lower] ?: forms[lower.removeSuffix(clitic)]?.plus(clitic) ?: word
    }

    public companion object {
        public fun parse(
            forms: Sequence<String>,
            initialisms: Sequence<String>,
        ): WordCasing =
            WordCasing(
                forms.filter { it.isNotBlank() }.associateBy(String::lowercase),
                initialisms.filter { it.isNotBlank() }.toSet(),
            )
    }
}

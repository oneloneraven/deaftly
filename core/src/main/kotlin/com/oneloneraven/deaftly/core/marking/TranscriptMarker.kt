package com.oneloneraven.deaftly.core.marking

import com.oneloneraven.deaftly.core.chat.WordMark
import com.oneloneraven.deaftly.core.speech.SpeechHypothesis
import com.oneloneraven.deaftly.core.spelling.WordList

private val WORD = Regex("[\\p{L}\\p{N}']+")

public class TranscriptMarker(
    private val words: WordList,
    private val suggester: Suggester = Suggester(words),
) {
    public fun prepare() {
        suggester.prepare()
    }

    public fun mark(
        text: String,
        hypotheses: List<SpeechHypothesis>,
        level: MarkingLevel,
    ): List<WordMark> {
        if (level == MarkingLevel.Off) return emptyList()
        val tokens = WORD.findAll(text).toList()
        val heard = tokens.map { it.value.lowercase() }
        val unsure = BooleanArray(tokens.size) { i -> level.marksUnknownWords && !isWord(heard[i]) }
        val alternatives = List(tokens.size) { mutableListOf<String>() }
        val top = hypotheses.maxOfOrNull { it.logProbability }
        val best = heard.joinToString(" ")
        hypotheses.filter { it.text.isNotBlank() && it.text != best }.forEach { hypothesis ->
            val other = hypothesis.text.split(' ').filter(String::isNotEmpty)
            val disagrees = level.disagreementMargin?.let { top != null && hypothesis.logProbability >= top - it } ?: false
            alignWords(heard, other).forEach { step ->
                val i = step.ref ?: return@forEach
                val said = step.hyp?.let(other::get)
                if (said == heard[i]) return@forEach
                if (said != null) alternatives[i] += said
                if (disagrees) unsure[i] = true
            }
        }
        return tokens.indices.filter { unsure[it] }.map { i ->
            val token = tokens[i].range
            WordMark(token.first, token.last + 1, suggester.suggest(heard[i], alternatives[i]))
        }
    }

    private fun isWord(word: String): Boolean = word.any(Char::isDigit) || words.isWord(word, REAL_WORD_LEVEL)
}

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
        val top = hypotheses.maxOfOrNull { it.logProbability }
        val best = heard.joinToString(" ")
        val unsure =
            heard.indices
                .filter { level.marksUnknownWords && !isWord(heard[it]) }
                .map { it..it }
                .toMutableList()
        val found = ArrayList<Difference>()
        hypotheses.filter { it.text.isNotBlank() && it.text != best }.forEach { hypothesis ->
            val differing = differences(heard, hypothesis.text.split(' ').filter(String::isNotEmpty))
            val disagrees = level.disagreementMargin?.let { top != null && hypothesis.logProbability >= top - it } ?: false
            if (disagrees) unsure += differing.map { it.heard }
            found += differing
        }
        return merged(unsure).map { span ->
            val alternatives = found.filter { it.heard.first >= span.first && it.heard.last <= span.last }.map { phrase(heard, span, it) }
            WordMark(tokens[span.first].range.first, tokens[span.last].range.last + 1, suggester.suggest(phrase(heard, span), alternatives))
        }
    }

    private fun isWord(word: String): Boolean = word.any(Char::isDigit) || words.isWord(word, REAL_WORD_LEVEL)
}

private fun phrase(
    heard: List<String>,
    span: IntRange,
    difference: Difference? = null,
): String {
    val replaced = difference ?: return heard.slice(span).joinToString(" ")
    val before = heard.subList(span.first, replaced.heard.first)
    val after = heard.subList(replaced.heard.last + 1, span.last + 1)
    return (before + replaced.said + after).joinToString(" ")
}

private fun merged(spans: List<IntRange>): List<IntRange> {
    val result = ArrayList<IntRange>()
    spans.sortedBy { it.first }.forEach { span ->
        val last = result.lastOrNull()
        if (last != null && span.first <= last.last) result[result.lastIndex] = last.first..maxOf(last.last, span.last) else result += span
    }
    return result
}

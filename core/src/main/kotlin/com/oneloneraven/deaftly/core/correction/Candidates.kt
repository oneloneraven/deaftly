package com.oneloneraven.deaftly.core.correction

import com.oneloneraven.deaftly.core.marking.MarkingLevel
import com.oneloneraven.deaftly.core.speech.SpeechHypothesis
import com.oneloneraven.deaftly.core.text.withoutAccents

private const val MAX_SPAN = 3
private const val NOT_FROM_GUESSES = -50.0
private const val NO_RANK = 9
private const val WORDS_BEFORE = 2
private const val WORDS_AFTER = 3

// The marking levels, loosest first, as the spike's features numbered them.
internal val FEATURE_LEVELS = listOf(MarkingLevel.Medium, MarkingLevel.Tight, MarkingLevel.UnknownWords)

internal data class Edit(
    val start: Int,
    val end: Int,
    val words: List<String>,
)

internal class Evidence(
    // The words as the first guess holding them writes them, in the user's spelling, or null if they split a word.
    val written: List<String>?,
) {
    var guesses = 0
    var best = Double.NEGATIVE_INFINITY
    var rank = NO_RANK
}

// How the shown text's own score stands among the guesses.
internal class Scores(
    val guesses: Int,
    val shown: Double,
    val topGap: Double,
    val spread: Double,
    val shownIsTop: Boolean,
)

internal class Message(
    val tokens: List<ScoringToken>,
    val scores: Scores,
    val candidates: Map<Edit, Evidence>,
    val level: IntArray,
    val touched: IntArray,
) {
    val words: List<String> = tokens.map { it.word }
}

internal class Span(
    val start: Int,
    val end: Int,
)

// Every word-level difference, up to three words, between the shown text and each of the engine's guesses (#481).
internal fun message(
    text: String,
    hypotheses: List<SpeechHypothesis>,
    marks: Map<MarkingLevel, List<Span>>,
    spelling: (String) -> String,
): Message {
    val tokens = scoringTokens(text, spelling)
    val words = tokens.map { it.word }
    val scores = hypotheses.map { it.logProbability.toDouble() }
    val guessTokens = hypotheses.map { scoringTokens(it.text, spelling) }
    val guessWords = guessTokens.map { tokens -> tokens.map { it.word } }
    val shownScore = hypotheses.indices.filter { guessWords[it] == words }.maxOfOrNull { scores[it] } ?: scores.maxOrNull() ?: 0.0
    val candidates = LinkedHashMap<Edit, Evidence>()
    val touched = IntArray(words.size + 1)
    hypotheses.indices.sortedByDescending { scores[it] }.forEachIndexed { rank, h ->
        val guess = guessWords[h]
        for (op in SequenceMatcher(words, guess).opcodes().filterNot { it.equal }) {
            for (k in op.i1 until maxOf(op.i2, op.i1 + 1)) touched[k]++
            if (op.i2 - op.i1 <= MAX_SPAN && op.j2 - op.j1 <= MAX_SPAN) {
                val e =
                    candidates.getOrPut(Edit(op.i1, op.i2, guess.subList(op.j1, op.j2))) {
                        Evidence(written(hypotheses[h].text, guessTokens[h], op.j1, op.j2))
                    }
                e.guesses++
                e.best = maxOf(e.best, scores[h])
                e.rank = minOf(e.rank, rank)
            }
        }
    }
    val level = IntArray(tokens.size)
    FEATURE_LEVELS.forEachIndexed { index, markingLevel ->
        for (mark in marks[markingLevel].orEmpty()) {
            tokens.forEachIndexed { k, t -> if (t.start < mark.end && mark.start < t.end) level[k] = maxOf(level[k], index + 1) }
        }
    }
    val all = scores.ifEmpty { listOf(0.0) }
    val stats = Scores(hypotheses.size, shownScore, all.max() - shownScore, all.max() - all.min(), shownScore >= all.max())
    return Message(tokens, stats, candidates, level, touched)
}

private fun written(
    text: String,
    tokens: List<ScoringToken>,
    from: Int,
    to: Int,
): List<String>? {
    val startsWord = from == to || from == 0 || tokens[from - 1].start != tokens[from].start
    val endsWord = from == to || to == tokens.size || tokens[to].start != tokens[to - 1].start
    return when {
        from == to -> emptyList()
        !startsWord || !endsWord || withoutAccents(text).length != text.length -> null
        else -> text.substring(tokens[from].start, tokens[to - 1].end).split(' ').filter(String::isNotEmpty)
    }
}

internal class Featurer(
    private val trigram: Trigram,
) {
    fun features(
        message: Message,
        edit: Edit,
        evidence: Evidence,
    ): Map<String, Double> {
        val words = message.words
        val (i1, i2, rep) = edit
        val old = words.subList(i1, i2)
        val new = words.subList(0, i1) + rep + words.subList(i2, words.size)
        val nh = maxOf(message.scores.guesses, 1)
        val f = HashMap<String, Double>()
        f["hyps"] = evidence.guesses.toDouble()
        f["hyp_share"] = evidence.guesses.toDouble() / nh
        f["rank"] = evidence.rank.toDouble()
        f["score_gap"] = if (evidence.guesses > 0) evidence.best - message.scores.shown else NOT_FROM_GUESSES
        f["from_hyps"] = flag(evidence.guesses > 0)
        f["n_old"] = old.size.toDouble()
        f["n_new"] = rep.size.toDouble()
        f["sub"] = flag(old.isNotEmpty() && rep.isNotEmpty())
        f["ins"] = flag(old.isEmpty())
        f["dele"] = flag(rep.isEmpty())
        f["mark_max"] = (i1 until i2).maxOfOrNull { message.level[it] }?.toDouble() ?: 0.0
        f["mark_near"] = (maxOf(i1 - 1, 0) until minOf(i2 + 1, words.size)).maxOfOrNull { message.level[it] }?.toDouble() ?: 0.0
        f["filler_old"] = old.count { it in MODEL_FILLERS }.toDouble()
        f["filler_new"] = rep.count { it in MODEL_FILLERS }.toDouble()
        f["repeat_old"] = flag(old.isNotEmpty() && (before(words, i1) == old.first() || after(words, i2) == old.last()))
        f["repeat_new"] = flag(rep.isNotEmpty() && (before(words, i1) == rep.first() || after(words, i2) == rep.last()))
        f["ami_old"] = logp(words, maxOf(i1 - WORDS_BEFORE, 0), i2 + WORDS_AFTER)
        f["ami_new"] = logp(new, maxOf(i1 - WORDS_BEFORE, 0), i1 + rep.size + WORDS_AFTER)
        f["freq_old"] = old.minOfOrNull { ln1p(it) } ?: -1.0
        f["freq_new"] = rep.minOfOrNull { ln1p(it) } ?: -1.0
        f["pos"] = i1.toDouble() / maxOf(words.size, 1)
        f["at_start"] = flag(i1 == 0)
        f["at_end"] = flag(i2 >= words.size)
        f["length"] = words.size.toDouble()
        f["ami_gain"] = f.getValue("ami_new") - f.getValue("ami_old")
        f["disputed"] = (i1 until maxOf(i2, i1 + 1)).maxOf { message.touched[it] }.toDouble() / nh
        f["top_gap"] = message.scores.topGap
        f["spread"] = message.scores.spread
        f["shown_is_top"] = flag(message.scores.shownIsTop)
        f["edge_ins"] = flag(i1 == i2 && (i1 == 0 || i1 >= words.size))
        f["n_hyps"] = message.scores.guesses.toDouble()
        return f
    }

    private fun ln1p(word: String) = kotlin.math.ln1p(trigram.continuationCount(word).toDouble())

    // Sum of log10 p over positions lo until hi of the sequence, with sentence boundaries, as corr.Featurer.lm.
    private fun logp(
        seq: List<String>,
        lo: Int,
        hi: Int,
    ): Double {
        val padded = listOf("<s>", "<s>") + seq + "</s>"
        var sum = 0.0
        for (i in lo until minOf(hi, seq.size + 1)) sum += trigram.logp(padded[i + 2], padded.subList(i, i + 2))
        return sum
    }
}

private fun flag(value: Boolean) = if (value) 1.0 else 0.0

private fun before(
    words: List<String>,
    i: Int,
) = words.getOrNull(i - 1)

private fun after(
    words: List<String>,
    i: Int,
) = words.getOrNull(i)

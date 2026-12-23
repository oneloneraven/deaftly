package com.oneloneraven.deaftly.core.correction

import com.oneloneraven.deaftly.core.marking.MarkingLevel
import com.oneloneraven.deaftly.core.speech.SpeechHypothesis
import com.oneloneraven.deaftly.core.text.withoutAccents
import java.io.InputStream

internal class Scored(
    val edit: Edit,
    val probability: Double,
)

public class Corrector internal constructor(
    private val model: TreeModel,
    trigram: Trigram,
    private val spelling: (String) -> String,
) {
    private val featurer = Featurer(trigram)

    // The model reads the marks at all three levels as features.
    public fun correct(
        text: String,
        hypotheses: List<SpeechHypothesis>,
        marks: (MarkingLevel) -> List<IntRange>,
    ): String {
        if (hypotheses.isEmpty() || withoutAccents(text).length != text.length) return text
        val spans = FEATURE_LEVELS.associateWith { level -> marks(level).map { MarkedSpan(it.first, it.last + 1) } }
        val message = message(text, hypotheses, spans, spelling)
        val chosen = chosen(scored(message))
        return if (chosen.isEmpty()) text else rendered(text, message.tokens, chosen) { message.candidates[it]?.written }
    }

    internal fun scored(message: ScoredMessage): List<Scored> =
        message.candidates
            .filterKeys { edit -> !(message.words.subList(edit.start, edit.end) + edit.words).all { it in MODEL_FILLERS } }
            .map { (edit, evidence) ->
                val f = featurer.features(message, edit, evidence)
                Scored(edit, model.probability(DoubleArray(model.features.size) { f.getValue(model.features[it]) }))
            }

    internal fun chosen(scored: List<Scored>): List<Edit> {
        val taken = ArrayList<Edit>()
        for (s in scored.sortedByDescending { it.probability }) {
            if (s.probability < model.threshold) break
            if (taken.none { overlaps(it, s.edit) }) taken += s.edit
        }
        return taken
    }

    internal fun features(
        message: ScoredMessage,
        edit: Edit,
    ): DoubleArray {
        val f = featurer.features(message, edit, message.candidates.getValue(edit))
        return DoubleArray(model.features.size) { f.getValue(model.features[it]) }
    }

    internal fun probability(features: DoubleArray): Double = model.probability(features)

    public companion object {
        // The model's training data was in British spelling.
        public fun read(
            trees: InputStream,
            trigram: InputStream,
            spelling: (String) -> String,
        ): Corrector = Corrector(TreeModel.read(trees), Trigram.read(trigram), spelling)
    }
}

private fun overlaps(
    a: Edit,
    b: Edit,
): Boolean =
    when {
        a.start == a.end && b.start == b.end -> a.start == b.start
        a.start == a.end -> a.start in b.start..b.end
        b.start == b.end -> b.start in a.start..a.end
        else -> a.start < b.end && b.start < a.end
    }

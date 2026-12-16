package com.oneloneraven.deaftly.speech

import android.content.Context
import com.oneloneraven.deaftly.core.correction.Corrector
import com.oneloneraven.deaftly.core.speech.SpeechEvent
import com.oneloneraven.deaftly.core.spelling.EnglishVariety

private const val CORRECTION_DIR = "correction"

// The model reads words in British spelling, as it was trained, whatever the user's variety.
internal fun loadCorrector(context: Context): Corrector {
    val british = loadSpelling(context, EnglishVariety.BRITISH)
    return context.assets.open("$CORRECTION_DIR/trees.tsv").use { trees ->
        context.assets.open("$CORRECTION_DIR/trigram.tsv").use { trigram ->
            Corrector.read(trees, trigram, british::convert)
        }
    }
}

// Corrects a finished message, reading the marks the model was trained with at each of its levels.
internal class Correction(
    private val context: Context,
    private val markers: Markers,
) {
    private val corrector by lazy { loadCorrector(context) }

    fun prepare() {
        corrector
    }

    fun correct(utterance: SpeechEvent.Utterance): String =
        corrector.correct(utterance.text, utterance.hypotheses) { level -> markers.spans(utterance, level) }
}

package com.oneloneraven.deaftly.core.spelling

import com.oneloneraven.deaftly.core.marking.differences
import com.oneloneraven.deaftly.core.speech.SpeechEvent
import com.oneloneraven.deaftly.core.speech.SpeechRecogniser

private const val SPELLED_OUT_MARGIN = 1f

public class CasingSpeechRecogniser(
    private val recogniser: SpeechRecogniser,
    private val casing: WordCasing,
) : SpeechRecogniser {
    override fun accept(samples: FloatArray): SpeechEvent? =
        when (val event = recogniser.accept(samples)) {
            is SpeechEvent.Partial -> {
                SpeechEvent.Partial(casing.convert(event.text))
            }

            is SpeechEvent.Utterance -> {
                SpeechEvent.Utterance(
                    casing.convert(spelledOut(event)),
                    event.hypotheses.map { it.copy(text = casing.convert(it.text).lowercase()) },
                )
            }

            null -> {
                null
            }
        }

    override fun close() {
        recogniser.close()
    }
}

// The engine's text can hold "it" where its best alternatives spell out "i t", which people only do for initialisms.
private fun spelledOut(utterance: SpeechEvent.Utterance): String {
    val words = utterance.text.split(' ').filter(String::isNotEmpty)
    val heard = words.map(String::lowercase)
    val top = utterance.hypotheses.maxOfOrNull { it.logProbability } ?: return utterance.text
    val spelled =
        utterance.hypotheses
            .filter { it.logProbability >= top - SPELLED_OUT_MARGIN }
            .flatMap { differences(heard, it.text.split(' ').filter(String::isNotEmpty)) }
            .filter { it.said.size > 1 && it.said.all { letter -> letter.length == 1 } }
            .filter { it.heard.first == it.heard.last && it.said.joinToString("") == heard[it.heard.first] }
            .associate { it.heard.first to it.said.joinToString("").uppercase() }
    return words.mapIndexed { index, word -> spelled[index] ?: word }.joinToString(" ")
}

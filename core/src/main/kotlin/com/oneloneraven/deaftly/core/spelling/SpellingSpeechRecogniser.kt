package com.oneloneraven.deaftly.core.spelling

import com.oneloneraven.deaftly.core.speech.SpeechEvent
import com.oneloneraven.deaftly.core.speech.SpeechRecogniser

public class SpellingSpeechRecogniser(
    private val recogniser: SpeechRecogniser,
    private val spelling: SpellingConverter,
) : SpeechRecogniser {
    override fun accept(samples: FloatArray): SpeechEvent? =
        when (val event = recogniser.accept(samples)) {
            is SpeechEvent.Partial -> {
                SpeechEvent.Partial(spelling.convert(event.text))
            }

            is SpeechEvent.Utterance -> {
                SpeechEvent.Utterance(
                    spelling.convert(event.text),
                    event.hypotheses.map { it.copy(text = spelling.convert(it.text)) },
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

package com.oneloneraven.deaftly.core.spelling

import com.oneloneraven.deaftly.core.speech.SpeechEvent
import com.oneloneraven.deaftly.core.speech.SpeechRecogniser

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
                    casing.convert(event.text),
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

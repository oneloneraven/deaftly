package com.oneloneraven.deaftly.core.speech

public class CorrectingSpeechRecogniser(
    private val recogniser: SpeechRecogniser,
    private val correct: (SpeechEvent.Utterance) -> String,
) : SpeechRecogniser {
    override fun accept(samples: FloatArray): SpeechEvent? =
        when (val event = recogniser.accept(samples)) {
            is SpeechEvent.Utterance -> event.copy(text = correct(event))
            else -> event
        }

    override fun close() {
        recogniser.close()
    }
}

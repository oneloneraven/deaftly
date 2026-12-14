package com.oneloneraven.deaftly.core.speech

private const val PRIMING_SAMPLES: Int = SPEECH_SAMPLE_RATE / 2

// The model drops words that start in its first frames, so it hears silence before the microphone.
public class PrimedSpeechRecogniser(
    private val recogniser: SpeechRecogniser,
) : SpeechRecogniser {
    init {
        recogniser.accept(FloatArray(PRIMING_SAMPLES))
    }

    override fun accept(samples: FloatArray): SpeechEvent? = recogniser.accept(samples)

    override fun close() {
        recogniser.close()
    }
}

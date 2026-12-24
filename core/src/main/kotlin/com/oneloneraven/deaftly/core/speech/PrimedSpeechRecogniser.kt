package com.oneloneraven.deaftly.core.speech

public const val PRIMING_SECONDS: Float = 0.5f

// The model drops words that start in its first frames, so it hears silence before the microphone.
public class PrimedSpeechRecogniser(
    private val recogniser: SpeechRecogniser,
    seconds: Float = PRIMING_SECONDS,
) : SpeechRecogniser {
    init {
        val samples = (seconds * SPEECH_SAMPLE_RATE).toInt()
        if (samples > 0) {
            // Nobody else can close it yet, because a constructor that fails returns nothing.
            runCatching { recogniser.accept(FloatArray(samples)) }.onFailure {
                recogniser.close()
                throw it
            }
        }
    }

    override fun accept(samples: FloatArray): SpeechEvent? = recogniser.accept(samples)

    override fun close() {
        recogniser.close()
    }
}

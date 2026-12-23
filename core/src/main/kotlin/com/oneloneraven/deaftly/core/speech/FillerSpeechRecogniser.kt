package com.oneloneraven.deaftly.core.speech

// "Mhm" can mean yes, and "ah" and "eh" can carry meaning, so they stay.
private val HIDDEN_FILLERS = setOf("um", "uhm", "uh", "er", "erm", "hm", "hmm", "mm")

public fun withoutFillers(text: String): String {
    val words = text.split(' ').filter(String::isNotEmpty)
    val kept = words.filterNot { it.lowercase() in HIDDEN_FILLERS }.joinToString(" ")
    val capitalised = words.firstOrNull()?.first()?.isUpperCase() == true
    return if (capitalised) kept.replaceFirstChar(Char::uppercaseChar) else kept
}

public class FillerSpeechRecogniser(
    private val recogniser: SpeechRecogniser,
    private val enabled: () -> Boolean,
) : SpeechRecogniser {
    override fun accept(samples: FloatArray): SpeechEvent? {
        val event = recogniser.accept(samples)
        return if (event == null || !enabled()) event else filtered(event)
    }

    private fun filtered(event: SpeechEvent): SpeechEvent? =
        when (event) {
            is SpeechEvent.Partial -> {
                SpeechEvent.Partial(withoutFillers(event.text))
            }

            is SpeechEvent.Utterance -> {
                withoutFillers(event.text).takeIf(String::isNotEmpty)?.let { text ->
                    SpeechEvent.Utterance(text, event.hypotheses.map { it.copy(text = withoutFillers(it.text)) })
                }
            }
        }

    override fun close() {
        recogniser.close()
    }
}

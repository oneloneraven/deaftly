package com.oneloneraven.deaftly.speech

import com.oneloneraven.deaftly.core.chat.WordMark
import com.oneloneraven.deaftly.core.marking.MarkingLevel
import com.oneloneraven.deaftly.core.speech.AudioSource
import com.oneloneraven.deaftly.core.speech.SpeechEvent
import com.oneloneraven.deaftly.core.speech.SpeechRecogniser
import java.io.File

internal interface SpeechTrace {
    fun audio(
        source: AudioSource,
        screen: String,
        recordings: () -> File,
    ): AudioSource = source

    fun raw(recogniser: SpeechRecogniser): SpeechRecogniser = recogniser

    fun cleaned(recogniser: SpeechRecogniser): SpeechRecogniser = recogniser

    fun note(
        screen: String,
        event: String,
        recordings: () -> File,
        details: Map<String, Any> = emptyMap(),
    ) = Unit

    fun marked(
        utterance: SpeechEvent.Utterance,
        shown: MarkingLevel,
        markAt: (MarkingLevel) -> List<WordMark>,
    ) = Unit
}

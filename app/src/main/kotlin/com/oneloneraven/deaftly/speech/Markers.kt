package com.oneloneraven.deaftly.speech

import android.content.Context
import com.oneloneraven.deaftly.core.chat.WordMark
import com.oneloneraven.deaftly.core.marking.MarkingLevel
import com.oneloneraven.deaftly.core.marking.TranscriptMarker
import com.oneloneraven.deaftly.core.speech.SpeechEvent
import com.oneloneraven.deaftly.core.spelling.EnglishVariety
import com.oneloneraven.deaftly.core.spelling.WordCasing

internal class Markers(
    private val context: Context,
    private val casing: WordCasing,
) {
    private var cached: Pair<EnglishVariety, TranscriptMarker>? = null

    @Synchronized
    fun prepare() {
        marker()
    }

    @Synchronized
    fun mark(
        utterance: SpeechEvent.Utterance,
        level: MarkingLevel = MarkingLevel.Default,
    ): List<WordMark> =
        marker()
            .mark(utterance.text, utterance.hypotheses, level)
            .map { mark -> mark.copy(alternatives = mark.alternatives.map(casing::convert)) }

    @Synchronized
    fun spans(
        utterance: SpeechEvent.Utterance,
        level: MarkingLevel,
    ): List<IntRange> = marker().spans(utterance.text, utterance.hypotheses, level)

    private fun marker(): TranscriptMarker {
        val variety = englishVariety(context)
        cached?.takeIf { it.first == variety }?.let { return it.second }
        return TranscriptMarker(loadWordList(context, variety)).also {
            it.prepare()
            cached = variety to it
        }
    }
}

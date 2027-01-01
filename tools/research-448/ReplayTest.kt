// Issue #715: replays a phone run through the app's current text steps and marking, for article_part2.py.
// To run it, copy it to core/src/test/kotlin/com/oneloneraven/deaftly/core/ReplayTest.kt, build the word lists with
// ./gradlew :app:buildWordLists, then run ./gradlew :core:test --tests '*ReplayTest*' with REPLAY_IN (a TSV from
// article_part2.py export), REPLAY_OUT, REPLAY_WORDS (the built word lists) and REPLAY_MODEL (the correction assets) set.
package com.oneloneraven.deaftly.core

import com.oneloneraven.deaftly.core.correction.Corrector
import com.oneloneraven.deaftly.core.marking.MarkingLevel
import com.oneloneraven.deaftly.core.marking.TranscriptMarker
import com.oneloneraven.deaftly.core.speech.CorrectingSpeechRecogniser
import com.oneloneraven.deaftly.core.speech.FillerSpeechRecogniser
import com.oneloneraven.deaftly.core.speech.SpeechEvent
import com.oneloneraven.deaftly.core.speech.SpeechHypothesis
import com.oneloneraven.deaftly.core.speech.SpeechRecogniser
import com.oneloneraven.deaftly.core.spelling.CasingSpeechRecogniser
import com.oneloneraven.deaftly.core.spelling.SpellingConverter
import com.oneloneraven.deaftly.core.spelling.WordCasing
import com.oneloneraven.deaftly.core.spelling.WordList
import java.io.File
import kotlin.test.Test

class ReplayTest {
    private class One(
        var next: SpeechEvent.Utterance? = null,
    ) : SpeechRecogniser {
        override fun accept(samples: FloatArray): SpeechEvent? = next

        override fun close() = Unit
    }

    @Test
    fun replay() {
        val lists = File(System.getenv("REPLAY_WORDS"))
        val assets = File(System.getenv("REPLAY_MODEL"))
        val spelling = lists.resolve("british-spelling.tsv").useLines { SpellingConverter.parse(it) }
        val marker = TranscriptMarker(lists.resolve("british-words.tsv").useLines { WordList.parse(it) })
        val casing =
            lists.resolve("cased-words.txt").useLines { forms ->
                lists.resolve("initialisms.txt").useLines { WordCasing.parse(forms, it) }
            }
        val corrector =
            assets.resolve("trees.tsv").inputStream().use { trees ->
                assets.resolve("trigram.tsv").inputStream().use { Corrector.read(trees, it, spelling::convert) }
            }
        val source = One()
        val corrected =
            CorrectingSpeechRecogniser(source) { heard ->
                corrector.correct(heard.text, heard.hypotheses) { marker.spans(heard.text, heard.hypotheses, it) }
            }
        val app = CasingSpeechRecogniser(FillerSpeechRecogniser(corrected) { true }, casing)
        File(System.getenv("REPLAY_OUT")).bufferedWriter().use { out ->
            File(System.getenv("REPLAY_IN")).forEachLine { line ->
                val fields = line.split('\t')
                val guesses = fields.drop(3).chunked(2).map { (score, text) -> SpeechHypothesis(text, score.toFloat()) }
                source.next = SpeechEvent.Utterance(fields[2], guesses)
                val shown = app.accept(FloatArray(0)) as SpeechEvent.Utterance?
                val marks =
                    listOf(MarkingLevel.UnknownWords, MarkingLevel.Tight, MarkingLevel.Medium).map { level ->
                        shown?.let { marker.mark(it.text, it.hypotheses, level) }.orEmpty().joinToString(";") {
                            "${it.start},${it.end},${it.alternatives.joinToString("|")}"
                        }
                    }
                out.appendLine((listOf(fields[0], fields[1], shown?.text.orEmpty()) + marks).joinToString("\t"))
            }
        }
    }
}

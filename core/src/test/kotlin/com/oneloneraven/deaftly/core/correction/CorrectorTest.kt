package com.oneloneraven.deaftly.core.correction

import com.oneloneraven.deaftly.core.speech.SpeechHypothesis
import kotlin.test.Test
import kotlin.test.assertEquals

class CorrectorTest {
    private val corrector = assetCorrector()

    @Test
    fun restoresTheOpeningWordsTheGuessesHeard() {
        // An EdAcc development message the spike's model corrects.
        val guesses =
            listOf(
                SpeechHypothesis("is there any other subject to so much about", -7.454391f),
                SpeechHypothesis("is there ah subject to so much about", -7.582890f),
                SpeechHypothesis("is there any other subject to so much about the", -11.243650f),
                SpeechHypothesis("is there ah subject to so much about the", -11.372150f),
            )
        assertEquals("Is there ah subject to so much about", corrector.correct("Subject to so much about", guesses) { emptyList() })
    }

    @Test
    fun leavesAMessageAloneWhenTheGuessesAgree() {
        val guesses = listOf(SpeechHypothesis("easy enough", -7.19f), SpeechHypothesis("easy enough to", -8.62f))
        assertEquals("Easy enough", corrector.correct("Easy enough", guesses) { emptyList() })
    }
}

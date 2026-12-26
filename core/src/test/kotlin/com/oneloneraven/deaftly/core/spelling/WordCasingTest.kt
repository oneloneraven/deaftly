package com.oneloneraven.deaftly.core.spelling

import com.oneloneraven.deaftly.core.speech.SpeechEvent
import com.oneloneraven.deaftly.core.speech.SpeechHypothesis
import com.oneloneraven.deaftly.core.speech.SpeechRecogniser
import kotlin.test.Test
import kotlin.test.assertEquals

class WordCasingTest {
    private val casing =
        WordCasing.parse(
            sequenceOf("TV", "CPD", "HQ", "Britain", "Hollywood", "iPhone", ""),
            sequenceOf("AI", "CA", "CPD", "IT", "TV", "UK", ""),
        )

    @Test
    fun aRunOfLettersBecomesOneInitialism() {
        assertEquals("GCHQ called", casing.convert("G c h q called"))
        assertEquals("She works in IT now", casing.convert("She works in I t now"))
        assertEquals("The TV's on", casing.convert("The t v's on"))
    }

    @Test
    fun aLoneAOrIIsLeftAlone() {
        assertEquals("I had a book and I", casing.convert("I had a book and I"))
        assertEquals("X and y", casing.convert("X and y"))
    }

    @Test
    fun repeatedAAndIAreARestartNotAnInitialism() {
        assertEquals("I I left a a book", casing.convert("I I left a a book"))
        assertEquals("It is a I don't know", casing.convert("It is a I don't know"))
    }

    @Test
    fun aAndIBesideAnInitialismStayWords() {
        assertEquals("In the UK I think", casing.convert("In the u k I think"))
        assertEquals("It's a UK thing", casing.convert("It's a u k thing"))
        assertEquals("With a t shirt", casing.convert("With a t shirt"))
    }

    @Test
    fun wordsAreShownInTheirOnlyListedForm() {
        assertEquals("TV and CPD in Britain", casing.convert("Tv and cpd in britain"))
        assertEquals("iPhone or Hollywood's mark", casing.convert("Iphone or hollywood's mark"))
    }

    @Test
    fun theRecogniserCasesTheTextAndKeepsHypothesesLowercase() {
        val events =
            ArrayDeque(
                listOf(
                    SpeechEvent.Partial("The t v"),
                    SpeechEvent.Utterance("The t v in britain", listOf(SpeechHypothesis("the t v in britain", -1f))),
                    null,
                ),
            )
        var closed = false
        val source =
            object : SpeechRecogniser {
                override fun accept(samples: FloatArray): SpeechEvent? = events.removeFirst()

                override fun close() {
                    closed = true
                }
            }
        val recogniser = CasingSpeechRecogniser(source, casing)
        assertEquals(SpeechEvent.Partial("The TV"), recogniser.accept(FloatArray(0)))
        assertEquals(
            SpeechEvent.Utterance("The TV in Britain", listOf(SpeechHypothesis("the tv in britain", -1f))),
            recogniser.accept(FloatArray(0)),
        )
        assertEquals(null, recogniser.accept(FloatArray(0)))
        recogniser.close()
        assertEquals(true, closed)
    }

    @Test
    fun anInitialismTheEngineSplitInTwoIsJoined() {
        assertEquals("At GCHQ", casing.convert("At g c hq"))
        assertEquals("A UK TV show", casing.convert("A u k tv show"))
        assertEquals("I a TV", casing.convert("I a tv"))
    }

    @Test
    fun aWordTheEnginesBestAlternativeSpellsOutIsAnInitialism() {
        fun shown(
            text: String,
            vararg hypotheses: Pair<String, Float>,
        ): String {
            val heard = SpeechEvent.Utterance(text, hypotheses.map { SpeechHypothesis(it.first, it.second) })
            val source =
                object : SpeechRecogniser {
                    override fun accept(samples: FloatArray): SpeechEvent = heard

                    override fun close() = Unit
                }
            return (CasingSpeechRecogniser(source, casing).accept(FloatArray(0)) as SpeechEvent.Utterance).text
        }
        assertEquals("I work in IT at GCHQ", shown("I work in it at g c hq", "i work in i t at g c hq" to -2f))
        assertEquals("I read it", shown("I read it", "i read it" to -1f, "i read i t" to -3f))
        assertEquals("I read it", shown("I read it"))
        assertEquals("I use AI", shown("I use ai", "i use a i" to -1f))
        assertEquals("Sing along", shown("Sing along", "sing a long" to -1f))
    }
}

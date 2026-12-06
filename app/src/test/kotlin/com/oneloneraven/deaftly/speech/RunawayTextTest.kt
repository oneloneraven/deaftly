package com.oneloneraven.deaftly.speech

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RunawayTextTest {
    @Test
    fun aSyllableRepeatedInsideOneWordIsARunaway() {
        assertTrue(isRunaway("Dededededededededededede"))
        assertTrue(isRunaway("I said dededededededededede"))
    }

    @Test
    fun repeatedWordsAreSpeech() {
        assertFalse(isRunaway("No no no no no no no no no no"))
    }

    @Test
    fun ordinaryWordsAreSpeech() {
        assertFalse(isRunaway("Mississippi hahaha bye bye"))
        assertFalse(isRunaway(""))
    }
}

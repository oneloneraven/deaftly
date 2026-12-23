package com.oneloneraven.deaftly.ui.conversation

import org.junit.Assert.assertEquals
import org.junit.Test

class ChatNameLimitTest {
    @Test
    fun aShortNameIsKept() = assertEquals("Amira", limitChatName("Amira"))

    @Test
    fun aLongNameIsCutToTwelveCharacters() = assertEquals("Abdirahman I", limitChatName("Abdirahman Ibrahim"))

    @Test
    fun anEmojiCountsAsOneCharacter() {
        val family = "👩🏾‍👧🏾"
        assertEquals(family + "Jo", limitChatName(family + "Jo"))
    }

    @Test
    fun anEmojiIsNeverSplit() {
        val wave = "👋🏿"
        val name = "Oluwaseun A" + wave + wave
        assertEquals("Oluwaseun A$wave", limitChatName(name))
    }
}

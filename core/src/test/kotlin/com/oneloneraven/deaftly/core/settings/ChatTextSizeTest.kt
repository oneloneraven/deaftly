package com.oneloneraven.deaftly.core.settings

import kotlin.test.Test
import kotlin.test.assertEquals

class ChatTextSizeTest {
    @Test
    fun theFourSizesAre16And20And26And32Sp() {
        assertEquals(listOf(16, 20, 26, 32), ChatTextSize.entries.map { it.sp })
    }

    @Test
    fun mediumIsTheDefault() {
        assertEquals(ChatTextSize.Medium, ChatTextSize.Default)
    }
}

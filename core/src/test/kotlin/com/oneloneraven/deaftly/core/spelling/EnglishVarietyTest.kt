package com.oneloneraven.deaftly.core.spelling

import kotlin.test.Test
import kotlin.test.assertEquals

class EnglishVarietyTest {
    @Test
    fun followsTheUiStringVariants() {
        assertEquals(EnglishVariety.AMERICAN, EnglishVariety.forLocale("en", "US"))
        assertEquals(EnglishVariety.CANADIAN, EnglishVariety.forLocale("en", "CA"))
        assertEquals(EnglishVariety.AUSTRALIAN, EnglishVariety.forLocale("en", "AU"))
        listOf("GB", "IE", "NZ", "ZA", "IN", "").forEach { assertEquals(EnglishVariety.BRITISH, EnglishVariety.forLocale("en", it)) }
    }

    @Test
    fun otherLanguagesGetTheBritishFallback() {
        assertEquals(EnglishVariety.BRITISH, EnglishVariety.forLocale("fr", "CA"))
    }
}

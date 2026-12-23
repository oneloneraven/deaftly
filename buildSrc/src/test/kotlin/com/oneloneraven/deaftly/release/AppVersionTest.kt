package com.oneloneraven.deaftly.release

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AppVersionTest {
    @Test
    fun theCodeKeepsVersionsInOrder() {
        assertEquals(1_033_002, AppVersion("1.33.2").code)
        assertEquals(12_000_999, AppVersion("12.0.999").code)
    }

    @Test
    fun anUnreleasedBuildStillHasACodeAndroidAccepts() {
        assertEquals(1, AppVersion("0.0.0").code)
    }

    @Test
    fun anythingButThreeNumbersIsRefused() {
        listOf("1.2", "1.2.3.4", "1.2.1000", "v1.2.3", "").forEach { name ->
            assertFailsWith<IllegalArgumentException>(name) { AppVersion(name) }
        }
    }
}

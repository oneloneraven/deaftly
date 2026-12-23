package com.oneloneraven.deaftly.ui

import org.junit.Test
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val plainRules = Regex("""\bcreate(Android|Empty)?ComposeRule\b""")

class ComposeRulesTest {
    @Test
    fun everyScreenTestUsesTheRuleWithAccessibilityChecks() {
        val tests = File("src/test/kotlin").walk().filter { it.extension == "kt" }.toList()
        assertTrue(tests.size > 100, "Found only ${tests.size} test files")

        val plain = tests.filter { plainRules.containsMatchIn(it.readText()) }.map { it.name }.sorted()

        // MainActivityShortcutTest launches the activity itself, which the shared rule can't do.
        assertEquals(listOf("AccessibleComposeRule.kt", "MainActivityShortcutTest.kt"), plain)
    }
}

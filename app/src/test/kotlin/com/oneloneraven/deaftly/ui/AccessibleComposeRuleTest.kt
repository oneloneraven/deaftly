package com.oneloneraven.deaftly.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertFails

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AccessibleComposeRuleTest {
    private fun showAButtonWithNoLabel(rule: AccessibleComposeRule<*>) {
        val test =
            object : Statement() {
                override fun evaluate() = rule.setContent { Box(Modifier.size(12.dp).clickable {}) }
            }
        rule.apply(test, Description.createTestDescription(javaClass, "screen")).evaluate()
    }

    @Test
    fun aScreenWithAFaultFailsEvenIfItsTestNeverAsksForTheChecks() {
        assertFails { showAButtonWithNoLabel(accessibleComposeRule()) }
    }

    @Test
    fun aTestCanLeaveTheChecksOutIfItSaysWhy() {
        showAButtonWithNoLabel(uncheckedComposeRule("Shows a fault on purpose"))
        assertFails { uncheckedComposeRule(" ") }
    }
}

package com.oneloneraven.deaftly.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.oneloneraven.deaftly.ui.accessibility.ScreenChecks
import org.junit.runner.Description
import org.junit.runners.model.Statement

class AccessibleComposeRule<A : ComponentActivity>(
    private val rule: AndroidComposeTestRule<ActivityScenarioRule<A>, A>,
    private val checked: Boolean,
) : ComposeContentTestRule by rule {
    val activity: A get() = rule.activity

    val activityRule: ActivityScenarioRule<A> get() = rule.activityRule

    override fun apply(
        base: Statement,
        description: Description,
    ): Statement = rule.apply(if (checked) CheckedStatement(base) else base, description)

    private inner class CheckedStatement(
        private val base: Statement,
    ) : Statement() {
        override fun evaluate() {
            rule.setComposeAccessibilityValidator(ScreenChecks)
            base.evaluate()
            val roots = rule.onAllNodes(isRoot())
            roots.fetchSemanticsNodes(atLeastOneRootRequired = false).indices.forEach { roots[it].tryPerformAccessibilityChecks() }
        }
    }
}

inline fun <reified A : ComponentActivity> accessibleComposeRuleFor() = AccessibleComposeRule(createAndroidComposeRule<A>(), checked = true)

fun accessibleComposeRule() = accessibleComposeRuleFor<ComponentActivity>()

fun uncheckedComposeRule(reason: String): AccessibleComposeRule<ComponentActivity> {
    require(reason.isNotBlank()) { "Say why this test leaves out the accessibility checks" }
    return AccessibleComposeRule(createAndroidComposeRule<ComponentActivity>(), checked = false)
}

package com.oneloneraven.deaftly.ui.hub

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.ui.accessibleComposeRule
import com.oneloneraven.deaftly.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertTrue

private const val WELCOME = "Welcome to Deaftly"

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h1600dp")
class HubWelcomeTest {
    @get:Rule
    val composeRule = accessibleComposeRule()

    private fun show(showWelcome: Boolean) {
        composeRule.setContent { AppTheme { HubScreen(onNavigate = {}, showWelcome = showWelcome) } }
        composeRule.waitForIdle()
    }

    @Test
    fun theWelcomeTextShowsByDefault() {
        show(showWelcome = true)

        composeRule.onNodeWithText(WELCOME, substring = true).assertIsDisplayed()
    }

    @Test
    fun withTheWelcomeTextHiddenTheHubStartsWithTheFirstGroup() {
        show(showWelcome = false)

        composeRule.onNodeWithText(WELCOME, substring = true).assertDoesNotExist()
        val headerBottom = composeRule.onNodeWithContentDescription("Settings").getBoundsInRoot().bottom
        val firstGroupTop = composeRule.onNodeWithText("Show").getBoundsInRoot().top
        assertTrue(firstGroupTop - headerBottom < 48.dp)
    }
}

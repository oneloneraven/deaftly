package com.oneloneraven.deaftly.ui.hub

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.ui.theme.AppTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HubColumnsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun setUp() {
        composeRule.setContent { AppTheme { HubScreen(onNavigate = {}) } }
        composeRule.waitForIdle()
    }

    private fun sameRow(): Boolean {
        val help = composeRule.onNodeWithText("Help").fetchSemanticsNode().boundsInRoot
        val share = composeRule.onNodeWithText("Share").fetchSemanticsNode().boundsInRoot
        return share.top < help.bottom
    }

    @Test
    @Config(qualifiers = "en-rGB-w411dp-h2000dp", fontScale = 1.5f)
    fun twoColumnsOnAPixel6aAtOneAndAHalfTimes() = assertEquals(true, sameRow())

    @Test
    @Config(qualifiers = "en-rGB-w360dp-h2000dp", fontScale = 1.3f)
    fun twoColumnsOnANarrowScreenAtOnePointThree() = assertEquals(true, sameRow())
}

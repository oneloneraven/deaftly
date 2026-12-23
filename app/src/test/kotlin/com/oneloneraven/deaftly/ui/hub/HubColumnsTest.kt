package com.oneloneraven.deaftly.ui.hub

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.ui.accessibleComposeRule
import com.oneloneraven.deaftly.ui.theme.AppTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HubColumnsTest {
    @get:Rule
    val composeRule = accessibleComposeRule()

    private var width by mutableStateOf(Dp.Unspecified)

    @Before
    fun setUp() {
        composeRule.setContent { AppTheme { Box(Modifier.width(width)) { HubScreen(onNavigate = {}, hasSavedChats = true) } } }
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

    @Test
    @Config(qualifiers = "en-rGB-w390dp-h2000dp")
    fun aWindowWithNoWidthYetIsLaidOutOnceItHasOne() {
        width = 0.dp
        composeRule.waitForIdle()
        width = 390.dp
        composeRule.waitForIdle()

        assertEquals(true, sameRow())
    }

    private fun bounds(label: String): Pair<Rect, Rect> {
        val card = composeRule.onNode(hasContentDescription(label) and hasClickAction()).fetchSemanticsNode().boundsInRoot
        val text =
            composeRule
                .onAllNodesWithText(label, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .map { it.boundsInRoot }
                .single { card.contains(it.center) }
        return card to text
    }

    @Test
    @Config(qualifiers = "en-rGB-w360dp-h2000dp", fontScale = 1.5f)
    fun oneLineAndTwoLineLabelsSitAtTheBottomOfTheirCards() {
        val (wrappedCard, wrapped) = bounds("Face to face")
        val (singleCard, single) = bounds("Help")
        assertTrue(wrapped.height > single.height * 1.5f)
        assertEquals(wrappedCard.bottom - wrapped.bottom, singleCard.bottom - single.bottom, 0.5f)
    }
}

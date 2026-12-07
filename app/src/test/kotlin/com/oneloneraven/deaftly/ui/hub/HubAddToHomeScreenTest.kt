package com.oneloneraven.deaftly.ui.hub

import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.navigation.Route
import com.oneloneraven.deaftly.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val ADD = "Add to home screen"

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "en-rGB-w390dp-h2000dp")
class HubAddToHomeScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val added = mutableListOf<Route>()
    private val navigated = mutableListOf<Route>()

    private fun show(canPin: Boolean = true) {
        composeRule.setContent {
            AppTheme {
                HubScreen(onNavigate = { navigated += it }, addToHomeScreen = if (canPin) ({ added += it }) else null)
            }
        }
    }

    private fun openInfo(option: String) = composeRule.onNodeWithContentDescription("About $option").performScrollTo().performClick()

    @Test
    fun eachFeatureWithAShortcutCanBeAddedToTheHomeScreen() {
        show()
        listOf("Start typing", "Face to face", "Side by side", "Listen for me").forEach { option ->
            openInfo(option)
            composeRule.onNodeWithText(ADD).performClick()
            composeRule.onNode(isDialog()).assertDoesNotExist()
        }

        assertEquals(listOf(Route.TypeShow, Route.FaceToFace, Route.Chat(), Route.Listen), added)
        assertEquals(emptyList(), navigated)
    }

    @Test
    fun optionsWithoutAShortcutDoNotOfferIt() {
        show()
        listOf("Use a template", "Help", "Share").forEach { option ->
            openInfo(option)
            composeRule.onNodeWithText(ADD).assertDoesNotExist()
            composeRule.onNodeWithText("Close").performClick()
        }
    }

    @Test
    fun addToHomeScreenIsALinkBelowCloseAndStart() {
        show()
        openInfo("Face to face")

        val add = composeRule.onNodeWithText(ADD).assertHasClickAction()
        val start = composeRule.onNodeWithText("Start").fetchSemanticsNode().boundsInRoot
        val close = composeRule.onNodeWithText("Close").fetchSemanticsNode().boundsInRoot
        assertTrue(add.fetchSemanticsNode().boundsInRoot.top >= maxOf(start.bottom, close.bottom))
        add.assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
    }

    @Test
    fun launchersThatCannotPinDoNotOfferIt() {
        show(canPin = false)
        openInfo("Face to face")

        composeRule.onNodeWithText(ADD).assertDoesNotExist()
    }
}

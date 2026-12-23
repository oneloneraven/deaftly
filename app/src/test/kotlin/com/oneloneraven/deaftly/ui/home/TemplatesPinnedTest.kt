package com.oneloneraven.deaftly.ui.home

import androidx.lifecycle.SavedStateHandle
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.ui.theme.AppTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h1600dp")
class TemplatesPinnedTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val repository = FakeTemplateRepository(homeTemplates)

    @Before
    fun setUp() {
        composeRule.enableAccessibilityChecks()
        val viewModel = HomeViewModel(repository, SavedStateHandle())
        composeRule.setContent { AppTheme { TemplatesScreen(viewModel, onNavigate = {}, onClose = {}) } }
        composeRule.waitForIdle()
    }

    private fun card(title: String) = composeRule.onAllNodesWithText(title)[0].fetchSemanticsNode().config

    private fun state(title: String) = card(title).getOrNull(SemanticsProperties.StateDescription)

    private fun moves(title: String) =
        card(title)
            .getOrNull(SemanticsActions.CustomActions)
            .orEmpty()
            .map { it.label }
            .filter { it.startsWith("Move") }

    private fun pinnedTitles() =
        runBlocking { repository.pinnedOrder.first() }.map { id -> repository.snapshot.first { it.id == id }.title }

    @Test
    fun pinnedCardsSayTheyArePinnedAndWhere() {
        assertEquals("Pinned, 1 of 2", state("Check in"))
        assertEquals("Pinned, 2 of 2", state("Order food"))
        assertNull(state("Explain I'm deaf"))
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun onlyTheMovesThatMakeSenseAreOffered() {
        assertEquals(listOf("Move down"), moves("Check in"))
        assertEquals(listOf("Move up"), moves("Order food"))
        assertEquals(emptyList(), moves("Explain I'm deaf"))
    }

    @Test
    fun anAccessibilityActionMovesAPinnedTemplate() {
        val action = card("Check in")[SemanticsActions.CustomActions].first { it.label == "Move down" }
        composeRule.runOnUiThread { action.action() }
        composeRule.waitForIdle()

        assertEquals(listOf("Order food", "Check in"), pinnedTitles())
        assertEquals("Pinned, 2 of 2", state("Check in"))
    }

    @Test
    fun theOptionsSheetMovesAPinnedTemplate() {
        composeRule.onAllNodesWithText("Order food")[0].performTouchInput { longClick() }
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Move down").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Move up").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("Order food", "Check in"), pinnedTitles())
        composeRule.onNodeWithContentDescription("Move up").assertDoesNotExist()
    }

    @Test
    fun anUnpinnedTemplatesOptionsHaveNoMoves() {
        composeRule.onAllNodesWithText("Explain I'm deaf")[0].performTouchInput { longClick() }
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Move up").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Move down").assertDoesNotExist()
    }

    @Test
    fun draggingTheHandleMovesAPinnedTemplate() {
        composeRule.onAllNodesWithText("Check in")[0].performTouchInput {
            val handle = Offset(right - HANDLE_FROM_EDGE.dp.toPx(), centerY)
            down(handle)
            repeat(DRAG_STEPS) { moveBy(Offset(0f, height * 2f / DRAG_STEPS)) }
            up()
        }
        composeRule.waitForIdle()

        assertEquals(listOf("Order food", "Check in"), pinnedTitles())
    }

    private companion object {
        const val HANDLE_FROM_EDGE = 24
        const val DRAG_STEPS = 10
    }
}

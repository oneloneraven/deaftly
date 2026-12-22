package com.oneloneraven.deaftly.navigation

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.DeaftlyApplication
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.template.Template
import com.oneloneraven.deaftly.ui.chat.isMessageField
import com.oneloneraven.deaftly.ui.theme.AppTheme
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val LOAD_TIMEOUT_MILLIS = 10_000L

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h800dp")
class FaceToFaceTemplateTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun text(id: Int) = composeRule.activity.getString(id)

    private fun openChatWithAMessage() {
        composeRule.onNodeWithText(text(R.string.hub_side_by_side)).performClick()
        composeRule.waitUntil(LOAD_TIMEOUT_MILLIS) {
            composeRule.onAllNodesWithText(text(R.string.chat_composer_hint)).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(isMessageField).performTextInput("Hello there")
        composeRule.onNodeWithContentDescription(text(R.string.chat_send)).performClick()
    }

    @Test
    fun aTemplateInsertedFromFaceToFaceLandsThereAndNotInTheChatUnderneath() {
        val container = (composeRule.activity.application as DeaftlyApplication).container
        runBlocking { container.templateRepository.add(Template("thanks", "Say thanks", "Everyday", "Thank you very much.")) }
        var shortcut by mutableStateOf<Route?>(null)
        runBlocking { container.settingsRepository.setFirstRunDone() }
        composeRule.setContent { AppTheme { AppNavigation(container, shortcut) } }
        composeRule.waitUntil(LOAD_TIMEOUT_MILLIS) {
            composeRule.onAllNodesWithText(text(R.string.hub_side_by_side)).fetchSemanticsNodes().isNotEmpty()
        }
        openChatWithAMessage()
        shortcut = Route.FaceToFace
        composeRule.waitUntil(LOAD_TIMEOUT_MILLIS) {
            composeRule.onAllNodesWithContentDescription(text(R.string.f2f_close)).fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithContentDescription(text(R.string.chat_insert_template)).performClick()
        composeRule
            .onAllNodes(
                hasScrollAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange),
            ).onLast()
            .performScrollToNode(hasText("Say thanks"))
        composeRule.onAllNodesWithText("Say thanks")[0].performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription(text(R.string.f2f_close)).assertExists()
        composeRule.onNode(isMessageField).assert(hasText("Thank you very much."))
        composeRule.onNodeWithContentDescription(text(R.string.f2f_close)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Me: Hello there").assertExists()
        composeRule.onNode(isMessageField).assert(!hasText("Thank you very much."))
    }
}

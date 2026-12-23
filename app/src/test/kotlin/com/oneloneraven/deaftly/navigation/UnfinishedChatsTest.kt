package com.oneloneraven.deaftly.navigation

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.DeaftlyApplication
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.chat.RichText
import com.oneloneraven.deaftly.storage.ChatScreenKind
import com.oneloneraven.deaftly.storage.OpenChats
import com.oneloneraven.deaftly.ui.chat.FakeOpenChatFiles
import com.oneloneraven.deaftly.ui.chat.storedChat
import com.oneloneraven.deaftly.ui.theme.AppTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val LOAD_TIMEOUT_MILLIS = 10_000L

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h1600dp")
class UnfinishedChatsTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val chat = Conversation(Participant.defaultA(), Participant.defaultB()).append(RichText.spans("Hello"))

    private fun chats(screen: ChatScreenKind? = ChatScreenKind.Transcribe) =
        OpenChats(FakeOpenChatFiles(screen?.let { storedChat(chat, screen = it) }), CoroutineScope(Dispatchers.Unconfined))

    private fun stack(vararg routes: Route) = NavBackStack<NavKey>(*routes)

    private fun text(id: Int) = composeRule.activity.getString(id)

    private fun tap(id: Int) = composeRule.onNodeWithText(text(id)).performClick()

    private fun waitFor(id: Int) =
        composeRule.waitUntil(LOAD_TIMEOUT_MILLIS) { composeRule.onAllNodesWithText(text(id)).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun carryingOnFromHomeOpensTheScreenItCameFrom() {
        for ((screen, route) in listOf(
            ChatScreenKind.SideBySide to Route.Chat(),
            ChatScreenKind.FaceToFace to Route.FaceToFace,
            ChatScreenKind.Transcribe to Route.Transcribe,
        )) {
            val stack = stack(Route.Home)
            val unfinished = UnfinishedChats(chats(screen), stack)
            assertTrue(unfinished.mustAnswer)

            unfinished.carryOn()

            assertEquals(listOf(Route.Home, route), stack.toList())
            assertFalse(unfinished.mustAnswer)
        }
    }

    @Test
    fun openingAnotherChatWaitsForAnAnswerAndCarryingOnReturnsToTheOneAlreadyOpen() {
        val stack = stack(Route.Home, Route.Transcribe, Route.TypeShow)
        val unfinished = UnfinishedChats(chats(), stack)

        unfinished.open(Route.Chat())
        assertTrue(unfinished.mustAnswer)
        assertEquals(3, stack.size)
        unfinished.carryOn()

        assertEquals(listOf(Route.Home, Route.Transcribe), stack.toList())
    }

    @Test
    fun deletingOpensTheChatThatWasWaiting() {
        val stack = stack(Route.Home, Route.Transcribe)
        val chats = chats()
        val unfinished = UnfinishedChats(chats, stack)
        val waiting = Route.Chat(listOf(StyledText("Hi")))

        unfinished.open(waiting)
        unfinished.delete()

        assertNull(chats.unfinished.value)
        assertEquals(waiting.messages, assertIs<Route.Chat>(stack.last()).messages)
        assertEquals(2, stack.size)
        assertFalse(unfinished.mustAnswer)
    }

    @Test
    fun whatCannotReplaceTheChatOpensWithoutAsking() {
        val stack = stack(Route.Home, Route.Transcribe)
        val unfinished = UnfinishedChats(chats(), stack)

        unfinished.open(Route.TypeShow)

        assertEquals(Route.TypeShow, stack.last())
        assertFalse(unfinished.mustAnswer)
    }

    @Test
    fun openingTheChatAlreadyOnScreenChangesNothing() {
        val stack = stack(Route.Home, Route.Chat(listening = true))
        val unfinished = UnfinishedChats(chats(ChatScreenKind.SideBySide), stack)

        unfinished.open(Route.Chat())

        assertEquals(2, stack.size)
        assertFalse(unfinished.mustAnswer)
    }

    @Test
    fun openingAChatThatIsCoveredByAnotherScreenReturnsToIt() {
        val stack = stack(Route.Home, Route.FaceToFace, Route.TemplatePicker)
        val unfinished = UnfinishedChats(chats(ChatScreenKind.FaceToFace), stack)

        unfinished.open(Route.FaceToFace)

        assertEquals(listOf(Route.Home, Route.FaceToFace), stack.toList())
        assertFalse(unfinished.mustAnswer)
    }

    @Test
    fun aChatThatReplacesADeletedOneNeverSharesItsRoute() {
        val same = Route.Chat(listOf(StyledText("Hi")))
        val stack = stack(Route.Home, same, Route.TypeShow)
        val unfinished = UnfinishedChats(chats(ChatScreenKind.SideBySide), stack)

        unfinished.open(same)
        assertTrue(unfinished.mustAnswer)
        unfinished.delete()

        assertNotEquals(same, stack.last())
    }

    @Test
    fun withNothingUnfinishedChatsOpenStraightAway() {
        val stack = stack(Route.Home)

        UnfinishedChats(chats(null), stack).open(Route.FaceToFace)

        assertEquals(Route.FaceToFace, stack.last())
    }

    @Test
    fun aShortcutToAnotherChatAsksFirstInTheApp() {
        val container = (composeRule.activity.application as DeaftlyApplication).container
        runBlocking { container.settingsRepository.setFirstRunDone() }
        var shortcut by mutableStateOf<Route?>(null)
        composeRule.setContent { AppTheme { AppNavigation(container, shortcut) { shortcut = null } } }
        waitFor(R.string.hub_side_by_side)
        tap(R.string.hub_side_by_side)
        waitFor(R.string.chat_composer_hint)
        composeRule.onNode(hasSetTextAction()).performTextInput("See you at 6")
        composeRule.onNodeWithContentDescription(text(R.string.chat_send)).performClick()

        shortcut = Route.FaceToFace
        waitFor(R.string.unfinished_title)
        tap(R.string.unfinished_carry_on)
        composeRule.onNodeWithText(text(R.string.unfinished_title)).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Me: See you at 6").assertExists()

        shortcut = Route.FaceToFace
        waitFor(R.string.unfinished_title)
        tap(R.string.unfinished_delete)
        tap(R.string.unfinished_delete)

        composeRule.waitUntil(LOAD_TIMEOUT_MILLIS) {
            composeRule.onAllNodesWithContentDescription(text(R.string.f2f_close)).fetchSemanticsNodes().isNotEmpty()
        }
        assertNull(container.openChats.unfinished.value)
    }

    @Test
    fun continuingOverAnEmptyChatStillShowsTheMessage() {
        val container = (composeRule.activity.application as DeaftlyApplication).container
        runBlocking { container.settingsRepository.setFirstRunDone() }
        var shortcut by mutableStateOf<Route?>(null)
        composeRule.setContent { AppTheme { AppNavigation(container, shortcut) { shortcut = null } } }
        waitFor(R.string.hub_side_by_side)
        tap(R.string.hub_side_by_side)
        waitFor(R.string.chat_empty)
        shortcut = Route.FaceToFace
        continueATypedMessage()
    }

    @Test
    fun continuingFaceToFaceSideBySideKeepsTheMessageInTheApp() {
        val container = (composeRule.activity.application as DeaftlyApplication).container
        runBlocking { container.settingsRepository.setFirstRunDone() }
        composeRule.setContent { AppTheme { AppNavigation(container) } }
        waitFor(R.string.hub_face_to_face)
        tap(R.string.hub_face_to_face)
        continueATypedMessage()
        assertEquals(ChatScreenKind.SideBySide, assertNotNull(container.openChats.unfinished.value).screen)
    }

    private fun continueATypedMessage() {
        composeRule.waitUntil(LOAD_TIMEOUT_MILLIS) {
            composeRule.onAllNodesWithContentDescription(text(R.string.f2f_close)).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(hasSetTextAction()).performTextInput("Table for two")
        composeRule.onNodeWithContentDescription(text(R.string.chat_send)).performClick()
        tap(R.string.continue_side_by_side)

        composeRule.waitUntil(LOAD_TIMEOUT_MILLIS) {
            composeRule.onAllNodesWithContentDescription("Me: Table for two").fetchSemanticsNodes().isNotEmpty()
        }
    }
}

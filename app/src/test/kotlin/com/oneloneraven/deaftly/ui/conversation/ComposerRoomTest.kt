package com.oneloneraven.deaftly.ui.conversation

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.core.chat.Composition
import com.oneloneraven.deaftly.core.chat.Draft
import com.oneloneraven.deaftly.core.chat.FormattedText
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.settings.ChatTextSize
import com.oneloneraven.deaftly.storage.ChatStores
import com.oneloneraven.deaftly.ui.accessibleComposeRule
import com.oneloneraven.deaftly.ui.chat.ChatScreen
import com.oneloneraven.deaftly.ui.chat.ChatViewModel
import com.oneloneraven.deaftly.ui.chat.FakeSavedChatStore
import com.oneloneraven.deaftly.ui.chat.FakeSettingsRepository
import com.oneloneraven.deaftly.ui.chat.openChats
import com.oneloneraven.deaftly.ui.chat.scriptConversation
import com.oneloneraven.deaftly.ui.chat.silentAudio
import com.oneloneraven.deaftly.ui.chat.silentRecogniser
import com.oneloneraven.deaftly.ui.chat.testWriteScope
import com.oneloneraven.deaftly.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ComposerRoomTest {
    @get:Rule
    val composeRule = accessibleComposeRule()

    @Test
    @Config(qualifiers = "en-rGB-w360dp-h356dp")
    fun aLongMessageInExtraLargeTextLeavesRoomForTheControlsOnASmallPhoneWithTheKeyboardUp() {
        val text = "Could we have some water for the table too, please? ".repeat(6)
        val draft = Draft(Composition(FormattedText(text, emptyList()), selectionStart = text.length))
        val open = openChats(scriptConversation(turn = ParticipantId.A), mapOf(ParticipantId.A to draft))
        val viewModel =
            ChatViewModel(
                FakeSettingsRepository(textSize = ChatTextSize.ExtraLarge),
                SavedStateHandle(),
                stores = ChatStores(FakeSavedChatStore(), open, testWriteScope),
                createSpeechRecogniser = ::silentRecogniser,
                audio = silentAudio(),
            )

        composeRule.setContent { AppTheme { ChatScreen(viewModel, onEnd = {}, onInsertTemplate = {}) } }

        composeRule.onNodeWithContentDescription("Send").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithContentDescription("Whose turn").assertHeightIsAtLeast(48.dp)
    }
}

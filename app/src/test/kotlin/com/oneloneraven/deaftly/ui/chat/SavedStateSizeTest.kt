package com.oneloneraven.deaftly.ui.chat

import android.os.Parcel
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.core.chat.Composition
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.chat.WordMark
import com.oneloneraven.deaftly.storage.ChatScreenKind
import com.oneloneraven.deaftly.storage.ChatStores
import com.oneloneraven.deaftly.storage.OpenChats
import com.oneloneraven.deaftly.ui.conversation.Heard
import com.oneloneraven.deaftly.ui.conversation.startedWith
import com.oneloneraven.deaftly.ui.transcribe.TranscribeViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val HOURS_OF_MESSAGES = 3_000
private const val MOST_SAVED_BYTES = 50_000

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class SavedStateSizeTest {
    private val savedState = SavedStateHandle()

    private val hours =
        Conversation(Participant.defaultA(), Participant.defaultB()).startedWith(
            heard =
                List(HOURS_OF_MESSAGES) {
                    Heard("Message $it, about as long as the things people usually say", listOf(WordMark(0, 7, listOf("Messages"))))
                },
        )

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun openHoursIn(screen: ChatScreenKind) =
        OpenChats(FakeOpenChatFiles(storedChat(hours, screen = screen)), CoroutineScope(Dispatchers.Unconfined))

    private fun savedBytes(): Int {
        val parcel = Parcel.obtain()
        return try {
            parcel.writeBundle(savedState.savedStateProvider().saveState())
            parcel.dataSize()
        } finally {
            parcel.recycle()
        }
    }

    private fun OpenChats.messageCount() =
        unfinished.value
            ?.content
            ?.conversation
            ?.messages
            ?.size

    @Test
    fun hoursOfSideBySideLeaveLittleInSavedState() {
        val open = openHoursIn(ChatScreenKind.SideBySide)
        val viewModel =
            ChatViewModel(
                FakeSettingsRepository(),
                savedState,
                stores = ChatStores(FakeSavedChatStore(), open, testWriteScope),
                createSpeechRecogniser = ::silentRecogniser,
                audio = silentAudio(),
            )

        viewModel.setDraft(Composition().withText("One more", 8, 8))
        viewModel.send()

        assertEquals(HOURS_OF_MESSAGES + 1, open.messageCount())
        assertTrue(savedBytes() < MOST_SAVED_BYTES)
    }

    @Test
    fun hoursOfTranscribeLeaveLittleInSavedState() {
        val open = openHoursIn(ChatScreenKind.Transcribe)
        val viewModel =
            TranscribeViewModel(
                FakeSettingsRepository(),
                savedState,
                ::silentRecogniser,
                silentAudio(),
                ChatStores(FakeSavedChatStore(), open, testWriteScope),
            )

        viewModel.correctWord(0, 0, "Messages")

        assertEquals(HOURS_OF_MESSAGES, open.messageCount())
        assertTrue(savedBytes() < MOST_SAVED_BYTES)
    }
}

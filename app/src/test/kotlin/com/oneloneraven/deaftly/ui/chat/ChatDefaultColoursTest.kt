package com.oneloneraven.deaftly.ui.chat

import androidx.lifecycle.SavedStateHandle
import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.storage.ChatStores
import com.oneloneraven.deaftly.ui.conversation.ChatInsertions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

@OptIn(ExperimentalCoroutinesApi::class)
class ChatDefaultColoursTest {
    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(settings: FakeSettingsRepository) =
        ChatViewModel(
            settings,
            SavedStateHandle(),
            ChatOpening(),
            ChatInsertions(),
            ChatStores(FakeSavedChatStore(), openChats(), CoroutineScope(UnconfinedTestDispatcher())),
            ::silentRecogniser,
            silentAudio(),
        )

    private fun ChatViewModel.conversation(): Conversation = assertIs<ChatUiState.Ready>(state.value).conversation

    private fun TestScope.collect(viewModel: ChatViewModel) =
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }

    @Test
    fun aNewChatGivesTheOtherPersonTheirDefaultColour() =
        runTest {
            val viewModel = viewModel(FakeSettingsRepository(ChatProfile(colour = ColourRole.Green, otherColour = ColourRole.Blue)))
            collect(viewModel)

            assertEquals(ColourRole.Blue, viewModel.conversation().participantB.colour)
        }

    @Test
    fun changingTheOtherPersonsColourInAChatLeavesTheDefaultAlone() =
        runTest {
            val settings = FakeSettingsRepository(ChatProfile(otherColour = ColourRole.Blue))
            val viewModel = viewModel(settings)
            collect(viewModel)

            viewModel.people.update(viewModel.conversation().participantB.copy(colour = ColourRole.Gold))
            viewModel.people.rememberOwnDefaults()

            assertEquals(ColourRole.Gold, viewModel.conversation().participantB.colour)
            assertEquals(ColourRole.Blue, settings.saved.otherColour)
        }
}

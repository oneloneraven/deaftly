package com.oneloneraven.deaftly.ui.chat

import androidx.lifecycle.SavedStateHandle
import com.oneloneraven.deaftly.core.chat.FormattedText
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.chat.SpanStyle
import com.oneloneraven.deaftly.core.chat.StyleRange
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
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
class ChatOpeningTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun anOpeningKeepsTheFormattingOfItsMessagesAndDraft() =
        runTest {
            val bold = FormattedText("No nuts", listOf(StyleRange(3, 7, SpanStyle.Bold)))
            val italic = FormattedText("And a tea", listOf(StyleRange(6, 9, SpanStyle.Italic)))
            val viewModel =
                ChatViewModel(
                    FakeSettingsRepository(),
                    SavedStateHandle(),
                    ChatOpening(listOf(bold), italic),
                    ChatInsertions(),
                    FakeSavedChatStore(),
                    CoroutineScope(UnconfinedTestDispatcher()),
                    ::silentRecogniser,
                    silentAudio(),
                )
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }

            fun ready() = assertIs<ChatUiState.Ready>(viewModel.state.value)

            assertEquals(
                bold.spans,
                ready()
                    .conversation
                    .messages
                    .single()
                    .spans,
            )
            viewModel.selectTurn(ParticipantId.A)
            assertEquals(italic, ready().draft.composition.content)
        }
}

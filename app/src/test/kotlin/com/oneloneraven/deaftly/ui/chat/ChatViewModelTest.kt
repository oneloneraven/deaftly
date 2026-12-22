package com.oneloneraven.deaftly.ui.chat

import androidx.lifecycle.SavedStateHandle
import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.chat.Composition
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.FormattedText
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.chat.Quote
import com.oneloneraven.deaftly.core.chat.RichText
import com.oneloneraven.deaftly.core.chat.Span
import com.oneloneraven.deaftly.core.chat.SpanStyle
import com.oneloneraven.deaftly.core.chat.StyleRange
import com.oneloneraven.deaftly.core.settings.ChatTextSize
import com.oneloneraven.deaftly.core.settings.PersonalNames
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
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {
    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(
        settings: FakeSettingsRepository = FakeSettingsRepository(),
        savedState: SavedStateHandle = SavedStateHandle(),
        firstMessage: String? = null,
        draft: String = "",
        insertions: ChatInsertions = ChatInsertions(),
    ) = ChatViewModel(
        settings,
        savedState,
        ChatOpening(listOfNotNull(firstMessage).map { FormattedText(it) }, FormattedText(draft)),
        insertions,
        store,
        CoroutineScope(UnconfinedTestDispatcher()),
        ::silentRecogniser,
        silentAudio(),
    )

    private val store = FakeSavedChatStore()

    private fun ChatViewModel.type(text: String) = setDraft(Composition().withText(text, text.length, text.length))

    private fun ChatViewModel.draft(): Draft = assertIs<ChatUiState.Ready>(state.value).draft

    private fun ChatViewModel.conversation(): Conversation = assertIs<ChatUiState.Ready>(state.value).conversation

    private fun TestScope.collect(viewModel: ChatViewModel) =
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }

    @Test
    fun startsWithTheDefaultColoursAndNoNames() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            val conversation = viewModel.conversation()
            assertEquals(Participant.defaultA(), conversation.participantA)
            assertEquals(Participant.defaultB(), conversation.participantB)
        }

    @Test
    fun usesTheRememberedNameAndColourForTheDeafUser() =
        runTest {
            val viewModel = viewModel(FakeSettingsRepository(ChatProfile("Alex", ColourRole.Green)))
            collect(viewModel)

            assertEquals(Participant(ParticipantId.A, ColourRole.Green, "Alex"), viewModel.conversation().participantA)
            assertNull(viewModel.conversation().participantB.name)
        }

    @Test
    fun usesTheFirstNameFromSettingsWhenChosen() =
        runTest {
            val names = PersonalNames(firstName = "Amira", lastName = "Hassan", useFirstNameInChats = true)
            val viewModel = viewModel(FakeSettingsRepository(ChatProfile("Alex", ColourRole.Green), names = names))
            collect(viewModel)

            assertEquals(Participant(ParticipantId.A, ColourRole.Green, "Amira"), viewModel.conversation().participantA)
        }

    @Test
    fun saysWhenTheDeafUserIsUsingTheirFirstName() =
        runTest {
            val names = PersonalNames(firstName = "Amira", useFirstNameInChats = true)
            val using = viewModel(FakeSettingsRepository(ChatProfile("Alex"), names = names))
            collect(using)
            val notUsing = viewModel(FakeSettingsRepository(ChatProfile("Alex"), names = names.copy(useFirstNameInChats = false)))
            collect(notUsing)

            assertEquals("Amira", assertIs<ChatUiState.Ready>(using.state.value).firstNameInChats)
            assertNull(assertIs<ChatUiState.Ready>(notUsing.state.value).firstNameInChats)
        }

    @Test
    fun usingADifferentNameTurnsTheFirstNameOffAndUsesTheChatName() =
        runTest {
            val names = PersonalNames(firstName = "Amira", useFirstNameInChats = true)
            val settings = FakeSettingsRepository(ChatProfile("Mira", ColourRole.Green), names = names)
            val viewModel = viewModel(settings)
            collect(viewModel)

            viewModel.useDifferentName()

            assertFalse(settings.savedNames.useFirstNameInChats)
            assertEquals("Mira", viewModel.conversation().participantA.name)
            assertNull(assertIs<ChatUiState.Ready>(viewModel.state.value).firstNameInChats)
        }

    @Test
    fun rememberingKeepsTheChatNameWhileTheFirstNameIsInUse() =
        runTest {
            val names = PersonalNames(firstName = "Amira", useFirstNameInChats = true)
            val settings = FakeSettingsRepository(ChatProfile("Mira"), names = names)
            val viewModel = viewModel(settings)
            collect(viewModel)
            viewModel.updateParticipant(viewModel.conversation().participantA.copy(colour = ColourRole.Red))

            viewModel.rememberOwnDefaults()

            assertEquals(ChatProfile("Mira", ColourRole.Red), settings.saved)
        }

    @Test
    fun rememberingSavesATypedNameWhenThisChatIsNotUsingTheFirstName() =
        runTest {
            val settings = FakeSettingsRepository(ChatProfile("Mira"), names = PersonalNames(firstName = "Amira"))
            val viewModel = viewModel(settings)
            collect(viewModel)
            settings.updatePersonalNames { it.copy(useFirstNameInChats = true) }
            viewModel.updateParticipant(viewModel.conversation().participantA.copy(name = "Kwame"))

            viewModel.rememberOwnDefaults()

            assertEquals("Kwame", settings.saved.name)
        }

    @Test
    fun keepsTheChatNameWhenTheFirstNameIsNotChosenOrIsBlank() =
        runTest {
            val notChosen = viewModel(FakeSettingsRepository(ChatProfile("Alex"), names = PersonalNames(firstName = "Amira")))
            collect(notChosen)
            val blank = viewModel(FakeSettingsRepository(ChatProfile("Alex"), names = PersonalNames(useFirstNameInChats = true)))
            collect(blank)

            assertEquals("Alex", notChosen.conversation().participantA.name)
            assertEquals("Alex", blank.conversation().participantA.name)
        }

    @Test
    fun updatingAParticipantChangesOnlyThatPerson() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.updateParticipant(Participant(ParticipantId.B, ColourRole.Blue, "Sam"))

            val conversation = viewModel.conversation()
            assertEquals(Participant(ParticipantId.B, ColourRole.Blue, "Sam"), conversation.participantB)
            assertEquals(Participant.defaultA(), conversation.participantA)
        }

    @Test
    fun bothPeopleCanHaveTheSameColour() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.updateParticipant(Participant(ParticipantId.A, ColourRole.Orange))

            assertEquals(ColourRole.Orange, viewModel.conversation().participantA.colour)
            assertEquals(ColourRole.Orange, viewModel.conversation().participantB.colour)
        }

    @Test
    fun editingDoesNotChangeTheRememberedDefaultsUntilAskedTo() =
        runTest {
            val settings = FakeSettingsRepository()
            val viewModel = viewModel(settings)
            collect(viewModel)

            viewModel.updateParticipant(Participant(ParticipantId.A, ColourRole.Red, "Alex"))

            assertEquals(ChatProfile(), settings.saved)
        }

    @Test
    fun rememberingSavesOnlyTheDeafUsersNameAndColour() =
        runTest {
            val settings = FakeSettingsRepository()
            val viewModel = viewModel(settings)
            collect(viewModel)
            viewModel.updateParticipant(Participant(ParticipantId.A, ColourRole.Red, "Alex"))
            viewModel.updateParticipant(Participant(ParticipantId.B, ColourRole.Blue, "Sam"))

            viewModel.rememberOwnDefaults()

            assertEquals(ChatProfile("Alex", ColourRole.Red), settings.saved)
        }

    @Test
    fun theOtherPersonStartsFreshEachChat() =
        runTest {
            val settings = FakeSettingsRepository()
            val first = viewModel(settings)
            collect(first)
            first.updateParticipant(Participant(ParticipantId.B, ColourRole.Blue, "Sam"))
            first.rememberOwnDefaults()

            val second = viewModel(settings)
            collect(second)

            assertEquals(Participant.defaultB(), second.conversation().participantB)
        }

    @Test
    fun theParticipantsSurviveRecreationFromSavedState() =
        runTest {
            val savedState = SavedStateHandle()
            val first = viewModel(savedState = savedState)
            collect(first)
            first.updateParticipant(Participant(ParticipantId.A, ColourRole.Red, "Alex"))
            first.updateParticipant(Participant(ParticipantId.B, ColourRole.Blue, "Sam"))

            val restored = viewModel(FakeSettingsRepository(ChatProfile("Other", ColourRole.Green)), savedState)
            collect(restored)

            assertEquals(first.conversation(), restored.conversation())
        }

    @Test
    fun unreadableSavedStateFallsBackToTheDefaults() =
        runTest {
            val savedState = SavedStateHandle(mapOf("conversation" to "not json"))
            val viewModel = viewModel(savedState = savedState)
            collect(viewModel)

            assertEquals(Participant.defaultA(), viewModel.conversation().participantA)
        }

    @Test
    fun sendingAppendsTheDraftAsTheActivePersonWithoutSwitchingTurn() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.type("  Hello there  ")
            viewModel.send()

            val conversation = viewModel.conversation()
            assertEquals(listOf("Hello there"), conversation.messages.map { it.plainText })
            assertEquals(ParticipantId.A, conversation.messages.single().author)
            assertEquals(ParticipantId.A, conversation.turn)
            assertEquals("", assertIs<ChatUiState.Ready>(viewModel.state.value).draft.text)
        }

    @Test
    fun theDededeCheatCodeStartsTheShowWithoutSendingAMessage() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.type(" ^^dedede^^ ")
            viewModel.send()

            assertTrue(viewModel.dedede.active.value)
            assertEquals(0, viewModel.conversation().messages.size)
            assertEquals("", viewModel.draft().text)
        }

    @Test
    fun textAroundTheCheatCodeIsSentAsAMessage() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.type("say ^^dedede^^")
            viewModel.send()

            assertFalse(viewModel.dedede.active.value)
            assertEquals(listOf("say ^^dedede^^"), viewModel.conversation().messages.map { it.plainText })
        }

    @Test
    fun aBlankDraftIsNotSent() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.type("   ")
            viewModel.send()

            assertEquals(0, viewModel.conversation().messages.size)
        }

    @Test
    fun selectingTheTurnChangesTheAuthorOfTheNextMessage() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.selectTurn(ParticipantId.B)
            viewModel.type("Hi")
            viewModel.send()

            assertEquals(
                ParticipantId.B,
                viewModel
                    .conversation()
                    .messages
                    .single()
                    .author,
            )
        }

    @Test
    fun eachPersonKeepsTheirOwnDraftWhenTheTurnSwitches() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)
            viewModel.type("from me")

            viewModel.selectTurn(ParticipantId.B)
            assertEquals("", assertIs<ChatUiState.Ready>(viewModel.state.value).draft.text)
            viewModel.type("from them")
            viewModel.selectTurn(ParticipantId.A)

            assertEquals("from me", assertIs<ChatUiState.Ready>(viewModel.state.value).draft.text)
        }

    @Test
    fun anEditThatArrivesAfterTheTurnPassesStaysWithThePersonWhoTypedIt() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)
            viewModel.type("Hel")

            viewModel.selectTurn(ParticipantId.B)
            viewModel.drafts.setComposition(ParticipantId.A, Composition().withText("Hello", 5, 5))

            assertEquals("", viewModel.draft().text)
            viewModel.selectTurn(ParticipantId.A)
            assertEquals("Hello", viewModel.draft().text)
        }

    @Test
    fun theTextSizeStartsMediumAndCyclesThroughFourSizesAndBack() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            fun size() = assertIs<ChatUiState.Ready>(viewModel.state.value).textSize

            assertEquals(ChatTextSize.Medium, size())
            viewModel.display.cycleTextSize()
            assertEquals(ChatTextSize.Large, size())
            viewModel.display.cycleTextSize()
            assertEquals(ChatTextSize.ExtraLarge, size())
            viewModel.display.cycleTextSize()
            assertEquals(ChatTextSize.Small, size())
            viewModel.display.cycleTextSize()
            assertEquals(ChatTextSize.Medium, size())
        }

    @Test
    fun theTextSizeAndSidesAreSavedInSettingsAndRememberedByTheNextChat() =
        runTest {
            val settings = FakeSettingsRepository()
            val first = viewModel(settings)
            collect(first)
            first.display.cycleTextSize()
            first.display.switchSides()

            val next = viewModel(settings)
            collect(next)

            val state = assertIs<ChatUiState.Ready>(next.state.value)
            assertEquals(ChatTextSize.Large, state.textSize)
            assertEquals(true, state.sidesSwapped)
        }

    @Test
    fun sidesStartAsTheyWereAndSwitchBackAndForth() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            fun swapped() = assertIs<ChatUiState.Ready>(viewModel.state.value).sidesSwapped

            assertEquals(false, swapped())
            viewModel.display.switchSides()
            assertEquals(true, swapped())
            viewModel.display.switchSides()
            assertEquals(false, swapped())
        }

    @Test
    fun switchingSidesChangesNeitherTheTurnNorTheMessages() =
        runTest {
            val viewModel = viewModel(firstMessage = "Hello")
            collect(viewModel)
            val before = viewModel.conversation()

            viewModel.display.switchSides()

            assertEquals(before, viewModel.conversation())
        }

    @Test
    fun messagesTurnAndDraftsSurviveRecreationFromSavedState() =
        runTest {
            val settings = FakeSettingsRepository()
            val savedState = SavedStateHandle()
            val first = viewModel(settings, savedState)
            collect(first)
            first.type("one")
            first.send()
            first.selectTurn(ParticipantId.B)
            first.type("typing")
            first.display.cycleTextSize()

            val restored = viewModel(settings, savedState)
            collect(restored)

            assertEquals(first.state.value, restored.state.value)
            assertEquals("typing", assertIs<ChatUiState.Ready>(restored.state.value).draft.text)
        }

    @Test
    fun aNewViewModelStartsAnEmptyConversation() =
        runTest {
            val settings = FakeSettingsRepository()
            val first = viewModel(settings)
            collect(first)
            first.type("gone soon")
            first.send()

            val second = viewModel(settings)
            collect(second)

            assertEquals(0, second.conversation().messages.size)
        }

    @Test
    fun aFirstMessageStartsTheChatAsTheDeafUsersTurnAndPassesTheTurnToTheOtherPerson() =
        runTest {
            val viewModel = viewModel(firstMessage = "Table for two, please")
            collect(viewModel)

            val conversation = viewModel.conversation()
            val message = conversation.messages.single()
            assertEquals("Table for two, please", message.plainText)
            assertEquals(ParticipantId.A, message.author)
            assertEquals(ParticipantId.B, conversation.turn)
        }

    @Test
    fun theFirstMessageUsesTheRememberedName() =
        runTest {
            val viewModel = viewModel(FakeSettingsRepository(ChatProfile("Alex", ColourRole.Green)), firstMessage = "Hello")
            collect(viewModel)

            assertEquals("Alex", viewModel.conversation().participantA.name)
        }

    @Test
    fun aBlankFirstMessageStartsAnEmptyChat() =
        runTest {
            val viewModel = viewModel(firstMessage = "   ")
            collect(viewModel)

            assertEquals(0, viewModel.conversation().messages.size)
            assertEquals(ParticipantId.A, viewModel.conversation().turn)
        }

    @Test
    fun recreatingTheChatDoesNotAddTheFirstMessageAgain() =
        runTest {
            val savedState = SavedStateHandle()
            collect(viewModel(savedState = savedState, firstMessage = "Hello"))

            val restored = viewModel(savedState = savedState, firstMessage = "Hello")
            collect(restored)

            assertEquals(1, restored.conversation().messages.size)
        }

    @Test
    fun aSentMessageKeepsTheDraftsFormatting() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)
            viewModel.setDraft(
                Composition(FormattedText("  Mild, no nuts  ", listOf(StyleRange(8, 15, SpanStyle.Bold)))),
            )

            viewModel.send()

            val message = viewModel.conversation().messages.single()
            assertEquals(listOf(Span("Mild, "), Span("no nuts", setOf(SpanStyle.Bold))), message.spans)
        }

    @Test
    fun theFormattingOfADraftSurvivesRecreationFromSavedState() =
        runTest {
            val savedState = SavedStateHandle()
            val first = viewModel(savedState = savedState)
            collect(first)
            first.setDraft(
                Composition(FormattedText("Hello", listOf(StyleRange(0, 5, SpanStyle.Italic))), 1, 3, setOf(SpanStyle.Bold)),
            )

            val restored = viewModel(savedState = savedState)
            collect(restored)

            assertEquals(first.draft(), restored.draft())
        }

    @Test
    fun aGarbledSavedDraftBecomesAnEmptyOne() =
        runTest {
            val savedState = SavedStateHandle(mapOf("draft_a" to "{\"text\":\"ab\",\"selectionStart\":9}"))
            val viewModel = viewModel(savedState = savedState)
            collect(viewModel)

            assertEquals(Draft(), viewModel.draft())
        }

    @Test
    fun quotingAMessageWaitsForTheNextMessageAndIsThenCleared() =
        runTest {
            val viewModel = viewModel(firstMessage = "Table for two, please")
            collect(viewModel)

            viewModel.quote(0, "for two")
            assertEquals(Quote(0, "for two"), viewModel.draft().quote)
            viewModel.type("Certainly")
            viewModel.send()

            assertEquals(
                Quote(0, "for two"),
                viewModel
                    .conversation()
                    .messages
                    .last()
                    .quote,
            )
            assertNull(viewModel.draft().quote)
        }

    @Test
    fun quotingWithoutAnExcerptQuotesTheWholeMessage() =
        runTest {
            val viewModel = viewModel(firstMessage = "Table for two, please")
            collect(viewModel)

            viewModel.quote(0)

            assertEquals(Quote(0, "Table for two, please"), viewModel.draft().quote)
        }

    @Test
    fun aQuoteOfAnUnknownMessageIsIgnored() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.quote(4)

            assertNull(viewModel.draft().quote)
        }

    @Test
    fun theQuoteBelongsToThePersonWhoChoseIt() =
        runTest {
            val viewModel = viewModel(firstMessage = "Table for two, please")
            collect(viewModel)
            viewModel.quote(0)

            viewModel.selectTurn(ParticipantId.A)

            assertNull(viewModel.draft().quote)
        }

    @Test
    fun removingTheQuoteDropsIt() =
        runTest {
            val viewModel = viewModel(firstMessage = "Hello")
            collect(viewModel)
            viewModel.quote(0)

            viewModel.drafts.setQuote(null)

            assertNull(viewModel.draft().quote)
        }

    private fun TestScope.twoMessages(): ChatViewModel {
        val viewModel = viewModel(firstMessage = "first")
        collect(viewModel)
        viewModel.type("second")
        viewModel.send()
        return viewModel
    }

    @Test
    fun deletingAMessageRemovesItStraightAwayAndRenumbersTheRest() =
        runTest {
            val viewModel = twoMessages()

            viewModel.deleteMessage(0)

            assertEquals(listOf("second"), viewModel.conversation().messages.map { it.plainText })
            assertEquals(listOf(0), viewModel.conversation().messages.map { it.id })
        }

    @Test
    fun deletingAnUnknownMessageDoesNothing() =
        runTest {
            val viewModel = twoMessages()

            viewModel.deleteMessage(9)

            assertEquals(2, viewModel.conversation().messages.size)
        }

    @Test
    fun deletingTheQuotedMessageClearsThePendingQuote() =
        runTest {
            val viewModel = twoMessages()
            viewModel.quote(0)

            viewModel.deleteMessage(0)

            assertNull(viewModel.draft().quote)
        }

    @Test
    fun deletingAnEarlierMessageKeepsThePendingQuotePointingAtItsMessage() =
        runTest {
            val viewModel = twoMessages()
            viewModel.quote(1)

            viewModel.deleteMessage(0)

            assertEquals(Quote(0, "second"), viewModel.draft().quote)
            viewModel.type("reply")
            viewModel.send()
            assertEquals(
                Quote(0, "second"),
                viewModel
                    .conversation()
                    .messages
                    .last()
                    .quote,
            )
        }

    @Test
    fun aQuoteAloneIsNotEnoughToSend() =
        runTest {
            val viewModel = viewModel(firstMessage = "Hello")
            collect(viewModel)
            viewModel.quote(0)

            viewModel.send()

            assertEquals(1, viewModel.conversation().messages.size)
        }

    @Test
    fun insertedTextReplacesTheSelectionInTheActiveDraft() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)
            viewModel.setDraft(Composition(FormattedText("Hello world")).select(6, 11))

            viewModel.drafts.insertText("there")

            assertEquals("Hello there", viewModel.draft().text)
        }

    @Test
    fun anOfferedInsertionLandsAtTheCursorOfTheActiveDraftAndIsConsumed() =
        runTest {
            val insertions = ChatInsertions()
            val viewModel = viewModel(insertions = insertions)
            collect(viewModel)
            viewModel.setDraft(Composition(FormattedText("Hello world")).select(5, 5))

            insertions.offer(", dear")

            assertEquals("Hello, dear world", viewModel.draft().text)
            assertEquals(11, viewModel.draft().composition.selectionStart)
            assertNull(insertions.text.value)
        }

    @Test
    fun anInsertionIsNotSentOnItsOwn() =
        runTest {
            val insertions = ChatInsertions()
            val viewModel = viewModel(insertions = insertions)
            collect(viewModel)

            insertions.offer("Table for two")

            assertEquals(0, viewModel.conversation().messages.size)
            assertEquals("Table for two", viewModel.draft().text)
        }

    @Test
    fun anOpeningWithSeveralMessagesMakesEachOneFromTheDeafUserInOrderAndPassesTheTurn() =
        runTest {
            val viewModel =
                ChatViewModel(
                    FakeSettingsRepository(),
                    SavedStateHandle(),
                    ChatOpening(listOf("Hello, I am deaf", "  ", "Could I have a coffee").map { FormattedText(it) }),
                    ChatInsertions(),
                    store,
                    CoroutineScope(UnconfinedTestDispatcher()),
                    ::silentRecogniser,
                    silentAudio(),
                )
            collect(viewModel)

            val conversation = viewModel.conversation()
            assertEquals(listOf("Hello, I am deaf", "Could I have a coffee"), conversation.messages.map { it.plainText })
            assertEquals(listOf(ParticipantId.A, ParticipantId.A), conversation.messages.map { it.author })
            assertEquals(ParticipantId.B, conversation.turn)
        }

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
                    store,
                    CoroutineScope(UnconfinedTestDispatcher()),
                    ::silentRecogniser,
                    silentAudio(),
                )
            collect(viewModel)

            assertEquals(
                bold.spans,
                viewModel
                    .conversation()
                    .messages
                    .single()
                    .spans,
            )
            viewModel.selectTurn(ParticipantId.A)
            assertEquals(italic, viewModel.draft().composition.content)
        }

    @Test
    fun anOpeningDraftGoesIntoTheDeafUsersComposer() =
        runTest {
            val viewModel = viewModel(firstMessage = "Hello", draft = "And a tea")
            collect(viewModel)

            val drafts = assertIs<ChatUiState.Ready>(viewModel.state.value).drafts
            assertEquals("And a tea", drafts.getValue(ParticipantId.A).composition.text)
            assertEquals("", drafts.getValue(ParticipantId.B).composition.text)
        }

    @Test
    fun anOpeningDraftWithNoMessagesLeavesTheTurnWithTheDeafUser() =
        runTest {
            val viewModel = viewModel(draft = "Half a thought")
            collect(viewModel)

            assertEquals(ParticipantId.A, viewModel.conversation().turn)
            assertEquals("Half a thought", viewModel.draft().text)
        }
}

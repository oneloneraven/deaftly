package com.oneloneraven.deaftly.ui.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.FormattedText
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.chat.RichText
import com.oneloneraven.deaftly.core.settings.ChatTextSize
import com.oneloneraven.deaftly.core.speech.FakeSpeechRecogniser
import com.oneloneraven.deaftly.core.speech.SpeechEvent
import com.oneloneraven.deaftly.ui.components.SheetBody
import com.oneloneraven.deaftly.ui.components.SheetHandle
import com.oneloneraven.deaftly.ui.permissions.PermissionAccess
import com.oneloneraven.deaftly.ui.permissions.RuntimePermission
import com.oneloneraven.deaftly.ui.theme.AppTheme
import com.oneloneraven.deaftly.ui.theme.Deaftly
import kotlinx.coroutines.Dispatchers
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestName
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val SCREENSHOT_DIR = "src/test/screenshots"
private const val PACKAGE = "com.oneloneraven.deaftly.ui.chat"

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h844dp")
class ChatScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val testName = TestName()

    private val defaults = Conversation(Participant.defaultA(), Participant.defaultB())
    private val withFirstName = Conversation(Participant(ParticipantId.A, ColourRole.Green, "Amira"), Participant.defaultB())
    private val named =
        Conversation(
            Participant(ParticipantId.A, ColourRole.Green, "Alex"),
            Participant(ParticipantId.B, ColourRole.Blue, "Sam"),
        )

    private fun shot(content: @Composable () -> Unit) {
        composeRule.setContent { content() }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_DIR/$PACKAGE.${this::class.simpleName}.${testName.methodName}.png")
    }

    private fun sheet(
        conversation: Conversation,
        dark: Boolean,
        firstName: String? = null,
    ) = shot {
        AppTheme(darkTheme = dark) {
            Surface(color = Deaftly.colors.surface, shape = Deaftly.shapes.sheet) {
                Column {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { SheetHandle() }
                    SheetBody("Who is chatting?") {
                        ParticipantsSheetContent(conversation, onChange = {}, onDone = {}, firstNameInChats = firstName)
                    }
                }
            }
        }
    }

    private fun header(dark: Boolean) =
        shot {
            AppTheme(darkTheme = dark) {
                Surface { ChatHeader(ChatTextSize.Medium, ChatHeaderActions({}, {}, {}, {})) }
            }
        }

    private fun screen(
        turn: ParticipantId,
        dark: Boolean,
        draft: String = "",
    ) {
        val saved =
            SavedStateHandle(
                mapOf("conversation" to ChatCodec.encode(orderingConversation(turn)), "draft_a" to draft, "draft_b" to draft),
            )
        val viewModel =
            ChatViewModel(
                FakeSettingsRepository(),
                saved,
                store = FakeSavedChatStore(),
                writeScope = testWriteScope,
                createSpeechRecogniser = ::silentRecogniser,
                audio = silentAudio(),
            )
        shot { AppTheme(darkTheme = dark) { ChatScreen(viewModel, onEnd = {}, onInsertTemplate = {}) } }
    }

    private fun formatted(dark: Boolean) {
        val saved =
            SavedStateHandle(
                mapOf(
                    "conversation" to ChatCodec.encode(formattingConversation()),
                    "draft_b" to ChatCodec.encodeDraft(formattingDraft()),
                ),
            )
        val viewModel =
            ChatViewModel(
                FakeSettingsRepository(),
                saved,
                store = FakeSavedChatStore(),
                writeScope = testWriteScope,
                createSpeechRecogniser = ::silentRecogniser,
                audio = silentAudio(),
            )
        shot { AppTheme(darkTheme = dark) { ChatScreen(viewModel, onEnd = {}, onInsertTemplate = {}) } }
    }

    private fun script(
        dark: Boolean,
        size: ChatTextSize = ChatTextSize.Medium,
        swapped: Boolean = false,
        turn: ParticipantId = ParticipantId.A,
        them: ColourRole = ColourRole.Gold,
        me: ColourRole = ColourRole.Blue,
        run: Boolean = false,
    ) {
        val conversation = scriptConversation(them, me, turn).let { if (run) it.append(RichText.spans("Thank you!")) else it }
        val saved = SavedStateHandle(mapOf("conversation" to ChatCodec.encode(conversation)))
        val viewModel =
            ChatViewModel(
                FakeSettingsRepository(textSize = size, sidesSwapped = swapped),
                saved,
                store = FakeSavedChatStore(),
                writeScope = testWriteScope,
                createSpeechRecogniser = ::silentRecogniser,
                audio = silentAudio(),
            )
        shot { AppTheme(darkTheme = dark) { ChatScreen(viewModel, onEnd = {}, onInsertTemplate = {}) } }
    }

    private fun voice(
        dark: Boolean,
        on: Boolean = false,
        failing: Boolean = false,
        access: PermissionAccess = PermissionAccess.Granted,
        tapMic: Boolean = false,
    ) {
        val saved =
            SavedStateHandle(
                mapOf("conversation" to ChatCodec.encode(orderingConversation(ParticipantId.B)), "voice_typing" to on),
            )
        val viewModel =
            ChatViewModel(
                FakeSettingsRepository(),
                saved,
                store = FakeSavedChatStore(),
                writeScope = testWriteScope,
                createSpeechRecogniser = {
                    check(!failing) { "The model would not load" }
                    FakeSpeechRecogniser(listOf(SpeechEvent.Partial("Thursday at six would suit me best")))
                },
                audio = HangingAudio(1),
                speechWork = Dispatchers.Unconfined,
            )
        composeRule.setContent {
            AppTheme(darkTheme = dark) {
                ChatScreen(viewModel, onEnd = {}, onInsertTemplate = {}, microphone = RuntimePermission(access, {}, {}))
            }
        }
        composeRule.waitForIdle()
        if (tapMic) {
            composeRule.onNodeWithContentDescription("Start voice typing").performClick()
            composeRule.waitForIdle()
        }
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_DIR/$PACKAGE.${this::class.simpleName}.${testName.methodName}.png")
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun messageMenu(
        dark: Boolean,
        speaker: String,
        swapped: Boolean = false,
    ) {
        val saved = SavedStateHandle(mapOf("conversation" to ChatCodec.encode(scriptConversation(turn = ParticipantId.A))))
        val viewModel =
            ChatViewModel(
                FakeSettingsRepository(sidesSwapped = swapped),
                saved,
                store = FakeSavedChatStore(),
                writeScope = testWriteScope,
                createSpeechRecogniser = ::silentRecogniser,
                audio = silentAudio(),
            )
        composeRule.setContent { AppTheme(darkTheme = dark) { ChatScreen(viewModel, onEnd = {}, onInsertTemplate = {}) } }
        composeRule.waitForIdle()
        composeRule
            .onAllNodes(
                SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions) and hasContentDescription("$speaker:", substring = true),
            ).onFirst()
            .performTouchInput { longClick() }
        composeRule.waitForIdle()
        captureScreenRoboImage("$SCREENSHOT_DIR/$PACKAGE.${this::class.simpleName}.${testName.methodName}.png")
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun textSizeMenu(dark: Boolean) {
        val saved = SavedStateHandle(mapOf("conversation" to ChatCodec.encode(scriptConversation(turn = ParticipantId.A))))
        val viewModel =
            ChatViewModel(
                FakeSettingsRepository(),
                saved,
                store = FakeSavedChatStore(),
                writeScope = testWriteScope,
                createSpeechRecogniser = ::silentRecogniser,
                audio = silentAudio(),
            )
        composeRule.setContent { AppTheme(darkTheme = dark) { ChatScreen(viewModel, onEnd = {}, onInsertTemplate = {}) } }
        composeRule.onNodeWithContentDescription("Change text size").performClick()
        composeRule.waitForIdle()
        captureScreenRoboImage("$SCREENSHOT_DIR/$PACKAGE.${this::class.simpleName}.${testName.methodName}.png")
    }

    private fun switchOnly(
        turn: ParticipantId,
        dark: Boolean,
        swapped: Boolean = false,
    ) = shot {
        AppTheme(darkTheme = dark) {
            Surface {
                TurnControl(
                    conversation = scriptConversation(turn = turn),
                    sidesSwapped = swapped,
                    onSelect = {},
                    modifier = Modifier.padding(Deaftly.spacing.space12),
                )
            }
        }
    }

    private fun continuedFromShow(dark: Boolean) {
        val viewModel =
            ChatViewModel(
                FakeSettingsRepository(),
                SavedStateHandle(),
                ChatOpening(listOf(FormattedText("Hi! I'm deaf. Could I have a table for two, please?"))),
                store = FakeSavedChatStore(),
                writeScope = testWriteScope,
                createSpeechRecogniser = ::silentRecogniser,
                audio = silentAudio(),
            )
        shot { AppTheme(darkTheme = dark) { ChatScreen(viewModel, onEnd = {}, onInsertTemplate = {}) } }
    }

    @Test
    fun voiceOffLightTheme() = voice(dark = false)

    @Test
    fun voiceOffDarkTheme() = voice(dark = true)

    @Test
    @Config(fontScale = 2f)
    fun voiceOffLargeFontScale() = voice(dark = false)

    @Test
    @Config(qualifiers = "en-rGB-w340dp-h760dp")
    fun voiceOffNarrowScreenDarkTheme() = voice(dark = true)

    @Test
    @Config(qualifiers = "en-rGB-w340dp-h760dp")
    fun voiceListeningNarrowScreenDarkTheme() = voice(dark = true, on = true)

    @Test
    fun voiceListeningWithLiveTextLightTheme() = voice(dark = false, on = true)

    @Test
    fun voiceListeningWithLiveTextDarkTheme() = voice(dark = true, on = true)

    @Test
    @Config(fontScale = 2f)
    fun voiceListeningWithLiveTextLargeFontScale() = voice(dark = false, on = true)

    @Test
    fun voiceUnavailableLightTheme() = voice(dark = false, on = true, failing = true)

    @Test
    fun voiceUnavailableDarkTheme() = voice(dark = true, on = true, failing = true)

    @Test
    @Config(fontScale = 2f)
    fun voiceUnavailableLargeFontScale() = voice(dark = false, on = true, failing = true)

    @Test
    fun voicePermissionLightTheme() = voice(dark = false, access = PermissionAccess.NotAsked, tapMic = true)

    @Test
    fun voicePermissionDarkTheme() = voice(dark = true, access = PermissionAccess.NotAsked, tapMic = true)

    @Test
    @Config(fontScale = 2f)
    fun voicePermissionLargeFontScale() = voice(dark = false, access = PermissionAccess.NotAsked, tapMic = true)

    @Test
    fun voicePermissionBlockedLightTheme() = voice(dark = false, access = PermissionAccess.DeniedForGood, tapMic = true)

    @Test
    fun voicePermissionBlockedDarkTheme() = voice(dark = true, access = PermissionAccess.DeniedForGood, tapMic = true)

    @Test
    fun messageMenuLeftSpeakerLightTheme() = messageMenu(dark = false, speaker = "Waiter")

    @Test
    fun messageMenuLeftSpeakerDarkTheme() = messageMenu(dark = true, speaker = "Waiter")

    @Test
    @Config(fontScale = 2f)
    fun messageMenuLeftSpeakerLargeFontScale() = messageMenu(dark = false, speaker = "Waiter")

    @Test
    fun messageMenuRightSpeakerLightTheme() = messageMenu(dark = false, speaker = "Sam")

    @Test
    fun messageMenuRightSpeakerDarkTheme() = messageMenu(dark = true, speaker = "Sam")

    @Test
    @Config(fontScale = 2f)
    fun messageMenuRightSpeakerLargeFontScale() = messageMenu(dark = false, speaker = "Sam")

    @Test
    fun messageMenuSwappedSidesLightTheme() = messageMenu(dark = false, speaker = "Waiter", swapped = true)

    @Test
    fun textSizeMenuLightTheme() = textSizeMenu(dark = false)

    @Test
    fun textSizeMenuDarkTheme() = textSizeMenu(dark = true)

    @Test
    @Config(fontScale = 2f)
    fun textSizeMenuLargeFontScale() = textSizeMenu(dark = false)

    @Test
    fun scriptLightTheme() = script(dark = false)

    @Test
    fun scriptDarkTheme() = script(dark = true)

    @Test
    @Config(fontScale = 2f)
    fun scriptLargeFontScale() = script(dark = false)

    @Test
    fun scriptSwappedTurnOnRightLightTheme() = script(dark = false, swapped = true, turn = ParticipantId.B)

    @Test
    fun scriptSwappedTurnOnRightDarkTheme() = script(dark = true, swapped = true, turn = ParticipantId.B)

    @Test
    @Config(fontScale = 2f)
    fun scriptSwappedTurnOnRightLargeFontScale() = script(dark = false, swapped = true, turn = ParticipantId.B)

    @Test
    fun scriptSwappedLightTheme() = script(dark = false, swapped = true, them = ColourRole.Green, me = ColourRole.Indigo)

    @Test
    fun scriptSwappedDarkTheme() = script(dark = true, swapped = true, them = ColourRole.Green, me = ColourRole.Indigo)

    @Test
    @Config(fontScale = 2f)
    fun scriptSwappedLargeFontScale() = script(dark = false, swapped = true, them = ColourRole.Green, me = ColourRole.Indigo)

    @Test
    fun scriptRunLightTheme() = script(dark = false, run = true)

    @Test
    fun scriptRunDarkTheme() = script(dark = true, run = true)

    @Test
    fun scriptSmallTextLightTheme() = script(dark = false, size = ChatTextSize.Small)

    @Test
    fun scriptSmallTextDarkTheme() = script(dark = true, size = ChatTextSize.Small)

    @Test
    @Config(fontScale = 2f)
    fun scriptSmallTextLargeFontScale() = script(dark = false, size = ChatTextSize.Small)

    @Test
    fun scriptLargeTextLightTheme() = script(dark = false, size = ChatTextSize.Large)

    @Test
    fun scriptLargeTextDarkTheme() = script(dark = true, size = ChatTextSize.Large)

    @Test
    @Config(fontScale = 2f)
    fun scriptLargeTextLargeFontScale() = script(dark = false, size = ChatTextSize.Large)

    @Test
    fun scriptExtraLargeTextLightTheme() = script(dark = false, size = ChatTextSize.ExtraLarge)

    @Test
    fun scriptExtraLargeTextDarkTheme() = script(dark = true, size = ChatTextSize.ExtraLarge)

    @Test
    @Config(fontScale = 2f)
    fun scriptExtraLargeTextLargeFontScale() = script(dark = false, size = ChatTextSize.ExtraLarge)

    @Test
    fun switchTurnOnRightLightTheme() = switchOnly(ParticipantId.A, dark = false)

    @Test
    fun switchTurnOnRightDarkTheme() = switchOnly(ParticipantId.A, dark = true)

    @Test
    @Config(fontScale = 2f)
    fun switchTurnOnRightLargeFontScale() = switchOnly(ParticipantId.A, dark = false)

    @Test
    fun switchTurnOnLeftLightTheme() = switchOnly(ParticipantId.B, dark = false)

    @Test
    fun scriptTurnOnLeftLightTheme() = script(dark = false, turn = ParticipantId.B)

    @Test
    fun switchTurnOnLeftDarkTheme() = switchOnly(ParticipantId.B, dark = true)

    @Test
    fun scriptTurnOnLeftDarkTheme() = script(dark = true, turn = ParticipantId.B)

    @Test
    @Config(fontScale = 2f)
    fun switchTurnOnLeftLargeFontScale() = switchOnly(ParticipantId.B, dark = false)

    @Test
    @Config(fontScale = 2f)
    fun scriptTurnOnLeftLargeFontScale() = script(dark = false, turn = ParticipantId.B)

    @Test
    fun formattingAndQuotesLightTheme() = formatted(dark = false)

    @Test
    fun formattingAndQuotesDarkTheme() = formatted(dark = true)

    @Test
    @Config(fontScale = 2f)
    fun formattingAndQuotesLargeFontScale() = formatted(dark = false)

    @Test
    fun continuedFromShowLightTheme() = continuedFromShow(dark = false)

    @Test
    fun continuedFromShowDarkTheme() = continuedFromShow(dark = true)

    @Test
    @Config(fontScale = 2f)
    fun continuedFromShowLargeFontScale() = continuedFromShow(dark = false)

    @Test
    fun conversationHearingPersonsTurnLightTheme() = screen(ParticipantId.B, dark = false)

    @Test
    fun conversationHearingPersonsTurnDarkTheme() = screen(ParticipantId.B, dark = true)

    @Test
    @Config(fontScale = 2f)
    fun conversationHearingPersonsTurnLargeFontScale() = screen(ParticipantId.B, dark = false)

    @Test
    fun conversationDeafUsersTurnLightTheme() = screen(ParticipantId.A, dark = false, draft = "Thank you")

    @Test
    fun conversationDeafUsersTurnDarkTheme() = screen(ParticipantId.A, dark = true)

    @Test
    @Config(fontScale = 2f)
    fun conversationDeafUsersTurnLargeFontScale() = screen(ParticipantId.A, dark = false)

    @Test
    fun sheetWithDefaultsLightTheme() = sheet(defaults, dark = false)

    @Test
    fun sheetWithDefaultsDarkTheme() = sheet(defaults, dark = true)

    @Test
    @Config(fontScale = 2f)
    fun sheetWithDefaultsLargeFontScale() = sheet(defaults, dark = false)

    @Test
    fun sheetWithNamesLightTheme() = sheet(named, dark = false)

    @Test
    fun sheetWithNamesDarkTheme() = sheet(named, dark = true)

    @Test
    fun sheetWithFirstNameLightTheme() = sheet(withFirstName, dark = false, firstName = "Amira")

    @Test
    fun sheetWithFirstNameDarkTheme() = sheet(withFirstName, dark = true, firstName = "Amira")

    @Test
    @Config(fontScale = 2f)
    fun sheetWithFirstNameLargeFontScale() = sheet(withFirstName, dark = false, firstName = "Amira")

    private fun endDialog(
        dark: Boolean,
        saveFailed: Boolean = false,
    ) {
        composeRule.setContent {
            AppTheme(darkTheme = dark) { EndChatDialog(saveFailed = saveFailed, onKeep = {}, onDelete = {}, onKeepChatting = {}) }
        }
        composeRule.waitForIdle()
        composeRule.onNode(isDialog()).captureRoboImage("$SCREENSHOT_DIR/$PACKAGE.${this::class.simpleName}.${testName.methodName}.png")
    }

    @Test
    fun endChatDialogLightTheme() = endDialog(dark = false)

    @Test
    fun endChatDialogDarkTheme() = endDialog(dark = true)

    @Test
    fun endChatDialogSaveFailedLightTheme() = endDialog(dark = false, saveFailed = true)

    @Test
    @Config(fontScale = 2f)
    fun endChatDialogLargeFontScale() = endDialog(dark = false)

    @Test
    fun headerLightTheme() = header(dark = false)

    @Test
    fun headerDarkTheme() = header(dark = true)

    @Test
    @Config(fontScale = 2f)
    fun headerLargeFontScale() = header(dark = false)
}

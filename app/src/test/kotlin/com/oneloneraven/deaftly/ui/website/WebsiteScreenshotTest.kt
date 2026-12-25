package com.oneloneraven.deaftly.ui.website

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.chat.Composition
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.FormattedText
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.chat.RichText
import com.oneloneraven.deaftly.core.ocr.BoundingBox
import com.oneloneraven.deaftly.core.ocr.OcrSelection
import com.oneloneraven.deaftly.core.ocr.Phrase
import com.oneloneraven.deaftly.core.ocr.PhraseWord
import com.oneloneraven.deaftly.core.ocr.Point
import com.oneloneraven.deaftly.core.ocr.Quad
import com.oneloneraven.deaftly.core.ocr.ViewportMapping
import com.oneloneraven.deaftly.core.settings.PersonalNames
import com.oneloneraven.deaftly.core.settings.ShowTextSize
import com.oneloneraven.deaftly.core.speech.AudioSource
import com.oneloneraven.deaftly.core.speech.FakeSpeechRecogniser
import com.oneloneraven.deaftly.core.speech.SpeechEvent
import com.oneloneraven.deaftly.core.template.TemplateFill
import com.oneloneraven.deaftly.core.template.TemplateRenderer
import com.oneloneraven.deaftly.navigation.HighlightRange
import com.oneloneraven.deaftly.storage.ChatStores
import com.oneloneraven.deaftly.templates.BuiltInIds
import com.oneloneraven.deaftly.templates.builtInTemplates
import com.oneloneraven.deaftly.ui.accessibleComposeRule
import com.oneloneraven.deaftly.ui.chat.ChatScreen
import com.oneloneraven.deaftly.ui.chat.ChatViewModel
import com.oneloneraven.deaftly.ui.chat.FakeSavedChatStore
import com.oneloneraven.deaftly.ui.chat.FakeSettingsRepository
import com.oneloneraven.deaftly.ui.chat.openChats
import com.oneloneraven.deaftly.ui.chat.silentAudio
import com.oneloneraven.deaftly.ui.chat.testWriteScope
import com.oneloneraven.deaftly.ui.conversation.ChatSave
import com.oneloneraven.deaftly.ui.conversation.Heard
import com.oneloneraven.deaftly.ui.conversation.TranscriberState
import com.oneloneraven.deaftly.ui.facetoface.FaceToFaceActions
import com.oneloneraven.deaftly.ui.facetoface.FaceToFaceContent
import com.oneloneraven.deaftly.ui.fill.FillScreen
import com.oneloneraven.deaftly.ui.fill.FillViewModel
import com.oneloneraven.deaftly.ui.home.FakeTemplateRepository
import com.oneloneraven.deaftly.ui.hub.HubScreen
import com.oneloneraven.deaftly.ui.ocr.OcrActions
import com.oneloneraven.deaftly.ui.ocr.OcrCameraContent
import com.oneloneraven.deaftly.ui.ocr.OcrContent
import com.oneloneraven.deaftly.ui.permissions.PermissionAccess
import com.oneloneraven.deaftly.ui.permissions.RuntimePermission
import com.oneloneraven.deaftly.ui.settings.SettingsScreen
import com.oneloneraven.deaftly.ui.show.ShowActions
import com.oneloneraven.deaftly.ui.show.ShowContent
import com.oneloneraven.deaftly.ui.theme.AppTheme
import com.oneloneraven.deaftly.ui.theme.defaultShowScheme
import com.oneloneraven.deaftly.ui.transcribe.TranscribeActions
import com.oneloneraven.deaftly.ui.transcribe.TranscribeContent
import com.oneloneraven.deaftly.ui.transcribe.TranscribeUiState
import com.oneloneraven.deaftly.ui.typeshow.TypeShowContent
import kotlinx.coroutines.Dispatchers
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestName
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

private const val SCREENSHOT_DIR = "src/test/screenshots"
private const val CAPTURE_DIR_PROPERTY = "deaftly.captureDir"
private const val PACKAGE = "com.oneloneraven.deaftly.ui.website"
private const val FIXTURES = "src/androidTest/assets/ocr-fixtures"
private const val MESSAGE = "Could I have a table for two by the window, please?"
private const val VIEWPORT_WIDTH = 390f
private const val VIEWPORT_HEIGHT = 600f
internal val EXAMPLE_NAMES =
    PersonalNames(
        firstName = "Keisha",
        lastName = "Grant",
        legalNameDiffers = true,
        legalName = "Lakeisha Marie Grant",
        useFirstNameInChats = true,
    )
private val CAMEL_BOUNDARY = Regex("(?<=[a-z0-9])(?=[A-Z])")
private val PRICE = Regex("^£\\d+(\\.\\d{2})?$")

private class Fixture(
    val image: File,
    val lines: List<JSONObject>,
)

private fun fixture(id: String): Fixture {
    val json = JSONObject(File("$FIXTURES/$id.json").readText())
    val lines = json.getJSONArray("lines")
    return Fixture(File("$FIXTURES/$id.jpg"), (0 until lines.length()).map { lines.getJSONObject(it) })
}

private fun JSONArray.points() =
    (0 until length()).map { index ->
        getJSONArray(index).let { point -> Point(point.getDouble(0).toFloat(), point.getDouble(1).toFloat()) }
    }

private fun JSONObject.isPrice() = PRICE.matches(getString("text"))

private fun JSONObject.toPhrase(
    id: Long,
    mapping: ViewportMapping,
): Phrase {
    val words =
        getJSONArray("words").let { array ->
            (0 until array.length()).map { array.getJSONObject(it) }
        }
    val quads = words.map { mapping.toViewport(Quad(it.getJSONArray("polygon").points())) }
    val first = quads.first().points
    val last = quads.last().points
    return Phrase(
        id,
        getString("text"),
        Quad(listOf(first[0], last[1], last[2], first[3])),
        words.mapIndexed { index, word -> PhraseWord(word.getString("text"), quads[index]) },
    )
}

private fun Fixture.itemPhrases(
    mapping: ViewportMapping,
    isItem: (index: Int) -> Boolean,
): List<Phrase> = lines.indices.filter(isItem).mapIndexed { order, index -> lines[index].toPhrase(order + 1L, mapping) }

private fun viewportOf(
    left: Float,
    top: Float,
    width: Float,
): BoundingBox = BoundingBox(left, top, left + width, top + width * VIEWPORT_HEIGHT / VIEWPORT_WIDTH)

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h600dp")
open class WebsiteScreenshotTest {
    @get:Rule
    val composeRule = accessibleComposeRule()

    @get:Rule
    val testName = TestName()

    protected val builtIns by lazy { builtInTemplates(RuntimeEnvironment.getApplication().resources) }

    private val order by lazy {
        val orderFood = builtIns.first { it.id == BuiltInIds.ORDER_FOOD }
        TemplateRenderer.render(orderFood, TemplateFill().add("menu item", "Pasta arrabbiata")).text
    }

    protected fun shot(content: @Composable () -> Unit) {
        composeRule.setContent { AppTheme(darkTheme = darkTheme) { content() } }
        composeRule.waitForIdle()
        capture()
    }

    protected open val darkTheme = false

    protected open fun captureName(method: String): String? = "website-${screenName(method)}"

    protected fun screenName(method: String) = method.replace(CAMEL_BOUNDARY, "-").lowercase()

    @OptIn(ExperimentalRoborazziApi::class)
    protected fun capture(wholeScreen: Boolean = false) {
        val method = testName.methodName
        val dir = System.getProperty(CAPTURE_DIR_PROPERTY)
        val path =
            if (dir == null) {
                "$SCREENSHOT_DIR/$PACKAGE.${this::class.simpleName}.$method.png"
            } else {
                "$dir/${captureName(method) ?: return}.png"
            }
        if (wholeScreen) captureScreenRoboImage(path) else composeRule.onRoot().captureRoboImage(path)
    }

    private fun camera(
        id: String,
        visible: BoundingBox,
        isItem: (Fixture, Int) -> Boolean,
        selected: String,
    ) {
        val source = fixture(id)
        val mapping = ViewportMapping(visible)
        val phrases = source.itemPhrases(mapping) { isItem(source, it) }
        val chosen = phrases.first { it.text == selected }
        val selection = OcrSelection().toggled(chosen)
        val frame = BitmapFactory.decodeFile(source.image.path).asImageBitmap()
        shot {
            OcrCameraContent(
                content = OcrContent(status = "Live", phrases = phrases, selection = selection, fieldText = selection.tappedText),
                actions = OcrActions({}, {}, {}, {}, {}, {}, {}, {}),
                viewfinder = { modifier ->
                    Canvas(modifier) {
                        drawImage(
                            frame,
                            srcOffset = IntOffset(visible.left.toInt(), visible.top.toInt()),
                            srcSize = IntSize(visible.width.toInt(), visible.height.toInt()),
                            dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                        )
                    }
                },
            )
        }
    }

    private fun followedByPrice(
        source: Fixture,
        index: Int,
    ) = !source.lines[index].isPrice() && source.lines.getOrNull(index + 1)?.isPrice() == true

    @Test
    open fun hub() = shot { HubScreen(onNavigate = {}, showWelcome = false) }

    @Test
    fun typeAndShow() = shot { TypeShowContent(TextFieldState(MESSAGE), onShow = {}, onClose = {}) }

    @Test
    fun show() = shot { ShowMessage(MESSAGE) }

    @Composable
    protected fun ShowMessage(
        message: String,
        highlights: List<HighlightRange> = emptyList(),
        textSize: ShowTextSize = ShowTextSize.Large,
    ) = ShowContent(
        message,
        defaultShowScheme(false),
        onCycleScheme = {},
        actions = ShowActions(onClose = {}, onEdit = {}, onContinueAsChat = {}),
        highlights = highlights,
        textSize = textSize,
    )

    @Test
    fun faceToFace() {
        val typing = "Hi! I'm deaf, so I'll type. My name is Ellie Thompson. Do you need me to sign"
        val own = Participant(ParticipantId.A, ColourRole.Indigo, "Ellie")
        shot { FaceToFaceContent(emptyList(), Composition(FormattedText(typing)), own, FaceToFaceActions({}, {}, {}, {}, {})) }
    }

    @Test
    fun fill() {
        val viewModel = orderFood()
        composeRule.setContent {
            AppTheme(darkTheme = darkTheme) { OrderFood(viewModel) }
        }
        composeRule.waitForIdle()
        fillInOrder()
        capture()
    }

    protected fun orderFood() =
        FillViewModel(BuiltInIds.ORDER_FOOD, FakeTemplateRepository(builtIns), FakeSettingsRepository(), SavedStateHandle())

    @Composable
    protected fun OrderFood(viewModel: FillViewModel) = FillScreen(BuiltInIds.ORDER_FOOD, viewModel, onNavigate = {}, onBack = {})

    protected fun fillInOrder() {
        composeRule.onNodeWithText("menu item").performClick()
        composeRule.onNodeWithText("Type it").performClick()
        composeRule.onNode(hasSetTextAction()).performTextInput("Pasta arrabbiata")
        composeRule.onNode(hasSetTextAction()).performImeAction()
        composeRule.waitForIdle()
    }

    @Test
    fun cameraMenu() = camera("menu-trattoria", viewportOf(45f, 340f, 450f), ::followedByPrice, "Pasta arrabbiata")

    @Test
    fun sideBySide() {
        val viewModel = waiterChat()
        shot { SideBySide(viewModel) }
    }

    protected fun waiterChat(
        turn: ParticipantId = ParticipantId.B,
        speech: List<SpeechEvent?> = emptyList(),
        audio: AudioSource = silentAudio(),
    ): ChatViewModel {
        val conversation =
            Conversation(
                Participant(ParticipantId.A, ColourRole.Blue, "Me"),
                Participant(ParticipantId.B, ColourRole.Gold, "Waiter"),
            ).withTurn(ParticipantId.A)
                .append(RichText.spans(order))
                .withTurn(ParticipantId.B)
                .append(RichText.spans("Sure! Do you have any allergies?"))
                .withTurn(ParticipantId.A)
                .append(RichText.spans("Yes, I'm allergic to peanuts."))
                .withTurn(ParticipantId.B)
                .append(RichText.spans("Got it, thanks. I'll make sure the kitchen is aware."))
                .withTurn(turn)
        return ChatViewModel(
            FakeSettingsRepository(),
            SavedStateHandle(),
            stores = ChatStores(FakeSavedChatStore(), openChats(conversation), testWriteScope),
            createSpeechRecogniser = { FakeSpeechRecogniser(speech) },
            audio = audio,
            speechWork = Dispatchers.Unconfined,
        )
    }

    @Composable
    protected fun SideBySide(viewModel: ChatViewModel) =
        ChatScreen(
            viewModel,
            onEnd = {},
            onInsertTemplate = {},
            microphone = RuntimePermission(PermissionAccess.Granted, {}, {}),
        )

    @Test
    fun transcribe() = shot { Listening() }

    @Composable
    protected fun Listening(bannerFacesThem: Boolean = true) =
        TranscribeContent(
            TranscribeUiState(
                heard =
                    listOf(
                        Heard("Hi, welcome in. A table for two by the window?"),
                        Heard("Of course. Follow me, it's just over here."),
                    ),
                voice = TranscriberState(on = true, listening = true, hearing = true, live = "Can I get you any drinks while"),
                bannerFacesThem = bannerFacesThem,
            ),
            permissionPrompt = null,
            actions = TranscribeActions({}, {}, {}, {}, { false }),
            save = ChatSave(testWriteScope) { false },
        )

    @Test
    fun settings() = shot { SettingsScreen(version = null, onClose = {}, onOpen = {}) }

    @Test
    fun cameraPharmacy() =
        camera(
            "label-antibiotic",
            viewportOf(185f, 125f, 530f),
            { source, index -> source.lines[index].getString("text") == "Flucloxacillin 500mg Capsules" },
            "Flucloxacillin 500mg Capsules",
        )
}

package com.oneloneraven.deaftly.ui.unfinished

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.storage.ChatScreenKind
import com.oneloneraven.deaftly.storage.StoredChat
import com.oneloneraven.deaftly.ui.chat.storedChat
import com.oneloneraven.deaftly.ui.theme.AppTheme
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestName
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.util.TimeZone
import kotlin.test.assertEquals

private const val SCREENSHOT_DIR = "src/test/screenshots"
private const val PACKAGE = "com.oneloneraven.deaftly.ui.unfinished"
private const val AT_1432_ON_17_NOV_2026 = 1_794_925_920_000L
private val Today = LocalDate.of(2026, 11, 17)

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h844dp")
class UnfinishedChatScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val testName = TestName()

    private val zone = TimeZone.getDefault()
    private var deleted = 0

    @Before
    fun pinTheTimeZone() = TimeZone.setDefault(TimeZone.getTimeZone("Europe/London"))

    @After
    fun restoreTheTimeZone() = TimeZone.setDefault(zone)

    private fun chat(recovered: Boolean = true): StoredChat =
        storedChat(
            Conversation(Participant.defaultA(), Participant.defaultB()),
            screen = if (recovered) ChatScreenKind.SideBySide else ChatScreenKind.Transcribe,
            startedAt = AT_1432_ON_17_NOV_2026,
            changedAt = AT_1432_ON_17_NOV_2026,
        ).copy(recovered = recovered)

    private fun show(
        dark: Boolean = false,
        chat: StoredChat = chat(),
        today: LocalDate = Today,
    ) = composeRule.setContent {
        AppTheme(darkTheme = dark) { UnfinishedChatDialog(chat, onCarryOn = {}, onDelete = { deleted++ }, today = today) }
    }

    private fun shoot() {
        composeRule.waitForIdle()
        composeRule.onNode(isDialog()).captureRoboImage("$SCREENSHOT_DIR/$PACKAGE.${this::class.simpleName}.${testName.methodName}.png")
    }

    @Test
    fun lightTheme() {
        composeRule.enableAccessibilityChecks()
        show()
        composeRule.onNodeWithText("Deaftly closed before you finished in Side by side, today at 14:32.").assertIsDisplayed()
        composeRule.onNode(isDialog()).tryPerformAccessibilityChecks()
        shoot()
    }

    @Test
    fun darkTheme() {
        show(dark = true)
        shoot()
    }

    @Test
    @Config(fontScale = 2f)
    fun largeFontScale() {
        show()
        shoot()
    }

    @Test
    @Config(qualifiers = "en-rGB-w640dp-h320dp-land", fontScale = 2f)
    fun everyButtonIsReachableOnAShortScreenWithLargeText() {
        show()
        composeRule.onNodeWithText("Delete").performScrollTo().performClick()
        composeRule.onNodeWithText("Cancel").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun stillOpenLightTheme() {
        show(chat = chat(recovered = false))
        composeRule.onNodeWithText("You haven\u2019t finished in Transcribe, started today at 14:32.").assertIsDisplayed()
        shoot()
    }

    @Test
    fun anOlderChatSaysWhichDay() {
        show(today = Today.plusDays(9))
        composeRule.onNodeWithText("Deaftly closed before you finished in Side by side, on 17 Nov 2026 at 14:32.").assertIsDisplayed()
    }

    @Test
    fun yesterdaysChatSaysYesterday() {
        show(today = Today.plusDays(1))
        composeRule.onNodeWithText("Deaftly closed before you finished in Side by side, yesterday at 14:32.").assertIsDisplayed()
    }

    @Test
    fun deletingLightTheme() = deleting(dark = false)

    @Test
    fun deletingDarkTheme() = deleting(dark = true)

    private fun deleting(dark: Boolean) {
        show(dark)
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.onNodeWithText("Delete this conversation?").assertIsDisplayed()
        assertEquals(0, deleted)
        shoot()

        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("Carry on where you left off?").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.onNodeWithText("Delete").performClick()
        assertEquals(1, deleted)
    }

    @Test
    fun lostLightTheme() {
        composeRule.setContent { AppTheme { LostChatDialog {} } }
        shoot()
    }
}

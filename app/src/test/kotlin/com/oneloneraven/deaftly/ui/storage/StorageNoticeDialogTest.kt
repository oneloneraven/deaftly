package com.oneloneraven.deaftly.ui.storage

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
import com.oneloneraven.deaftly.storage.StorageNotice
import com.oneloneraven.deaftly.storage.StorageNotices
import com.oneloneraven.deaftly.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestName
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertTrue

private const val SCREENSHOT_DIR = "src/test/screenshots"
private const val PACKAGE = "com.oneloneraven.deaftly.ui.storage"

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h844dp")
class StorageNoticeDialogTest {
    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val testName = TestName()

    private fun show(
        notice: StorageNotice,
        dark: Boolean = false,
    ) = composeRule.setContent { AppTheme(darkTheme = dark) { StorageNoticeDialog(notice, onDismiss = {}) } }

    private fun shoot() {
        composeRule.waitForIdle()
        composeRule.onNode(isDialog()).captureRoboImage("$SCREENSHOT_DIR/$PACKAGE.${this::class.simpleName}.${testName.methodName}.png")
    }

    @Test
    fun templateNotSavedLightTheme() {
        composeRule.enableAccessibilityChecks()
        show(StorageNotice.TemplateNotSaved)
        composeRule.onNode(isDialog()).tryPerformAccessibilityChecks()
        shoot()
    }

    @Test
    fun storeDamagedDarkTheme() {
        show(StorageNotice.StoreDamaged, dark = true)
        shoot()
    }

    @Test
    @Config(fontScale = 2f)
    fun storeDamagedLargeFontScale() {
        show(StorageNotice.StoreDamaged)
        shoot()
    }

    @Test
    @Config(qualifiers = "en-rGB-w640dp-h320dp-land", fontScale = 2f)
    fun theButtonIsReachableOnAShortScreenWithLargeText() {
        show(StorageNotice.StoreDamaged)
        composeRule.onNodeWithText("OK").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun noticesShowOneAtATimeUntilEachIsDismissed() {
        val notices = StorageNotices()
        notices.report(StorageNotice.StoreDamaged)
        notices.report(StorageNotice.ChangeNotSaved)
        composeRule.setContent { AppTheme { StorageNoticePrompt(notices) } }

        composeRule.onNodeWithText("Your templates and settings", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("OK").performClick()
        composeRule.onNodeWithText("That change couldn\u2019t be saved.", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("OK").performClick()

        composeRule.onNode(isDialog()).assertDoesNotExist()
        assertTrue(notices.waiting.value.isEmpty())
    }
}

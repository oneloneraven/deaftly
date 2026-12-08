package com.oneloneraven.deaftly.ui.settings

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.compose.ui.text.AnnotatedString
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.settings.PersonalNames
import com.oneloneraven.deaftly.core.settings.ShowScheme
import com.oneloneraven.deaftly.core.settings.ThemeMode
import com.oneloneraven.deaftly.core.template.Template
import com.oneloneraven.deaftly.ui.chat.FakeSettingsRepository
import com.oneloneraven.deaftly.ui.home.FakeTemplateRepository
import com.oneloneraven.deaftly.ui.theme.AppTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h1600dp")
class SettingsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val settings = FakeSettingsRepository(ChatProfile("Alex", ColourRole.Green), ShowScheme.WhiteOnBlack)
    private val builtIn = Template("a", "A", "Everyday", "Hello", builtIn = true)
    private val other = Template("b", "B", "Everyday", "Bye", builtIn = true)
    private val edited = other.copy(body = "See you")
    private val templates = FakeTemplateRepository(listOf(edited), listOf(builtIn, other))
    private var closes = 0
    private var markingOpened = 0

    @Before
    fun setUp() {
        composeRule.enableAccessibilityChecks()
        val viewModel = SettingsViewModel(settings, templates)
        composeRule.setContent { AppTheme { SettingsScreen(viewModel, onClose = { closes++ }, onOpenVoiceTyping = { markingOpened++ }) } }
        composeRule.waitForIdle()
    }

    @Test
    fun showsTheStoredChoices() {
        composeRule.onNodeWithText("Split screen").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("White on black").assertIsSelected()
        composeRule
            .onNode(hasSetTextAction() and hasText("Name (optional)", substring = true))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("Alex")))
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun editingTheNameKeepsTheColour() {
        composeRule.onNode(hasSetTextAction() and hasText("Name (optional)", substring = true)).performTextReplacement("Sam")
        composeRule.waitForIdle()

        assertEquals(ChatProfile("Sam", ColourRole.Green), settings.saved)
    }

    @Test
    fun pickingAColourKeepsTheName() {
        composeRule.onAllNodesWithContentDescription("Red")[0].performClick()
        composeRule.waitForIdle()

        assertEquals(ChatProfile("Alex", ColourRole.Red), settings.saved)
    }

    @Test
    fun choosingAShowSchemeSavesIt() {
        composeRule.onNodeWithContentDescription("Yellow on black").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Yellow on black").assertIsSelected()
        composeRule.onNodeWithContentDescription("White on black").assertIsNotSelected()
        composeRule.onNodeWithText("Settings").assertIsDisplayed()
    }

    @Test
    fun restoreAsksAboutEditsAndKeepingThemBringsBackOnlyHiddenOnes() {
        composeRule
            .onNodeWithText("Restore built-in templates")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        composeRule.onNodeWithText("Restore edited templates too?").assertIsDisplayed()
        composeRule.onRoot().tryPerformAccessibilityChecks()

        composeRule.onNodeWithText("Keep my changes").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(edited, builtIn), templates.snapshot)
        composeRule.onNodeWithText("Restore edited templates too?").assertDoesNotExist()
        composeRule.onNodeWithText("Restore built-in templates").assertIsEnabled()
    }

    @Test
    fun restoringAllUndoesEditsAndThenHidesTheSection() {
        composeRule
            .onNodeWithText("Restore built-in templates")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithText("Restore all").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(other, builtIn), templates.snapshot)
        composeRule.onNodeWithText("Restore built-in templates").assertDoesNotExist()
        composeRule.onNodeWithText("BUILT-IN TEMPLATES").assertDoesNotExist()
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun appearanceOffersSystemLightAndDarkWithSystemSelectedByDefault() {
        listOf("System", "Light", "Dark").forEach { composeRule.onNodeWithText(it).performScrollTo().assertIsDisplayed() }

        composeRule.onNodeWithText("System").assertIsSelected()
        composeRule.onNodeWithText("Dark").assertIsNotSelected()
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun choosingDarkSavesItAndSelectsIt() {
        composeRule.onNodeWithText("Dark").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(ThemeMode.Dark, runBlocking { settings.appearance.first().themeMode })
        composeRule.onNodeWithText("Dark").assertIsSelected()
        composeRule.onNodeWithText("System").assertIsNotSelected()
    }

    @Test
    fun closeLeavesTheScreen() {
        composeRule.onNodeWithContentDescription("Close").performClick()

        assertEquals(1, closes)
    }

    @Test
    fun theFirstNameAndLastNameSave() {
        composeRule.onNode(hasSetTextAction() and hasText("First name")).performTextReplacement("Amira")
        composeRule.onNode(hasSetTextAction() and hasText("Last name")).performTextReplacement("Hassan")
        composeRule.waitForIdle()

        assertEquals(PersonalNames("Amira", "Hassan"), settings.savedNames)
    }

    @Test
    fun theLegalNameFieldAppearsOnlyWhileTheBoxIsTicked() {
        composeRule.onNodeWithText("Full legal name").assertDoesNotExist()

        composeRule.onNodeWithText("My legal name is different").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule
            .onNode(
                hasSetTextAction() and hasText("Full legal name"),
            ).performScrollTo()
            .performTextReplacement("Amira Fatima Hassan")
        composeRule.waitForIdle()

        assertEquals(PersonalNames(legalNameDiffers = true, legalName = "Amira Fatima Hassan"), settings.savedNames)

        composeRule.onNodeWithText("My legal name is different").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Full legal name").assertDoesNotExist()
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun usingTheFirstNameInChatsAlwaysHidesTheChatNameField() {
        composeRule.onNodeWithText("Use my first name in chats").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(PersonalNames(useFirstNameInChats = true), settings.savedNames)
        composeRule.onNode(hasSetTextAction() and hasText("Name (optional)", substring = true)).assertDoesNotExist()
        composeRule.onRoot().tryPerformAccessibilityChecks()

        composeRule.onNodeWithText("Use my first name in chats").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNode(hasSetTextAction() and hasText("Name (optional)", substring = true)).assertExists()
    }

    @Test
    fun theSectionsAreInOrder() {
        val tops =
            listOf("TEMPLATES", "CHAT", "SHOW", "VOICE TYPING", "APPEARANCE", "BUILT-IN TEMPLATES").map {
                composeRule
                    .onNodeWithText(it)
                    .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
                    .getBoundsInRoot()
                    .top
            }

        assertEquals(tops.sorted(), tops)
    }

    @Test
    fun hidingTheWelcomeTextSavesIt() {
        composeRule.onNodeWithText("Hide the welcome text at the top of the home hub").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertTrue(runBlocking { settings.appearance.first().hubWelcomeHidden })
        composeRule.onNodeWithText("Hide the welcome text at the top of the home hub").assertIsOn()
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun opensVoiceTypingSettings() {
        composeRule.onNodeWithText("More settings").performScrollTo().performClick()

        assertEquals(1, markingOpened)
    }

    @Test
    fun turningOnHighContrastSavesIt() {
        composeRule.onNodeWithText("High contrast").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertTrue(runBlocking { settings.appearance.first().highContrast })
        composeRule.onNodeWithText("High contrast").assertIsOn()
    }
}

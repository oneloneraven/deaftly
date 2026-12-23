package com.oneloneraven.deaftly.ui.settings

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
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
    private var backs = 0
    private val opened = mutableListOf<SettingsSection>()

    @Before
    fun setUp() {
        composeRule.enableAccessibilityChecks()
    }

    private val isSelectableGroup = SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup)

    private fun hub() {
        composeRule.setContent { AppTheme { SettingsScreen(version = "1.23.12", onClose = { closes++ }, onOpen = { opened += it }) } }
        composeRule.waitForIdle()
    }

    private fun page(section: SettingsSection) {
        val viewModel = SettingsViewModel(settings, templates)
        composeRule.setContent { AppTheme { SettingsPageScreen(section, viewModel, onBack = { backs++ }) } }
        composeRule.waitForIdle()
    }

    @Test
    fun theHubHasNoDeveloperSettingsUnlessABuildSuppliesThem() {
        hub()

        composeRule.onAllNodesWithText("Developer settings").assertCountEquals(0)
    }

    @Test
    fun theHubShowsTheInstalledVersion() {
        hub()

        composeRule.onNodeWithText("Version 1.23.12").assertIsDisplayed()
    }

    @Test
    fun showsTheStoredChoices() {
        page(SettingsSection.Chat)
        composeRule.onNodeWithText("Split screen").assertDoesNotExist()
        composeRule
            .onNode(hasSetTextAction() and hasContentDescription("Chat name"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("Alex")))
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun onlySingleChoicesAreAnnouncedAsGroups() {
        page(SettingsSection.Chat)

        composeRule.onAllNodes(isSelectableGroup).assertCountEquals(2)
        composeRule.onAllNodes(isSelectableGroup and hasAnyDescendant(hasSetTextAction())).assertCountEquals(0)
        composeRule.onAllNodes(isSelectableGroup and hasAnyDescendant(isToggleable())).assertCountEquals(0)
    }

    @Test
    fun editingTheNameKeepsTheColour() {
        page(SettingsSection.Chat)
        composeRule.onNode(hasSetTextAction() and hasContentDescription("Chat name")).performTextReplacement("Sam")
        composeRule.waitForIdle()

        assertEquals(ChatProfile("Sam", ColourRole.Green), settings.saved)
    }

    @Test
    fun pickingAColourKeepsTheName() {
        page(SettingsSection.Chat)
        composeRule.onAllNodesWithContentDescription("Red")[0].performClick()
        composeRule.waitForIdle()

        assertEquals(ChatProfile("Alex", ColourRole.Red), settings.saved)
    }

    @Test
    fun theChatPreviewIsOneSummaryThatFollowsTheColours() {
        page(SettingsSection.Chat)

        composeRule.onNodeWithText("Preview").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        composeRule.onNodeWithContentDescription("Preview: your messages in Green, theirs in Orange").assertIsDisplayed()
        composeRule.onAllNodesWithText("Hi! I'm deaf, so I'll type.").assertCountEquals(0)

        composeRule.onAllNodesWithContentDescription("Orange")[0].performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Preview: your messages in Orange, theirs in Red").assertExists()
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun theChatPageSetsTheOtherPersonsStartingColour() {
        page(SettingsSection.Chat)

        composeRule.onNodeWithText("The other person").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        composeRule
            .onNodeWithText(
                "New chats start with this colour for the other person. You can still change it in each chat.",
            ).assertExists()
        composeRule.onAllNodesWithContentDescription("Orange")[1].assertIsSelected()
        composeRule.onAllNodesWithContentDescription("Blue")[1].performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(ChatProfile("Alex", ColourRole.Green, ColourRole.Blue), settings.saved)
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun theShowPageExplainsColoursAndVolumeKeys() {
        page(SettingsSection.Show)

        composeRule.onNodeWithText("with the Change colours button", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("volume up makes the text bigger", substring = true).assertIsDisplayed()
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun choosingAShowSchemeSavesIt() {
        page(SettingsSection.Show)
        composeRule.onNodeWithContentDescription("Yellow on black").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Yellow on black").assertIsSelected()
        composeRule.onNodeWithContentDescription("White on black").assertIsNotSelected()
    }

    @Test
    fun restoreAsksAboutEditsAndKeepingThemBringsBackOnlyHiddenOnes() {
        page(SettingsSection.Templates)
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
        page(SettingsSection.Templates)
        composeRule
            .onNodeWithText("Restore built-in templates")
            .performScrollTo()
            .performClick()
        composeRule.onNodeWithText("Restore all").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(other, builtIn), templates.snapshot)
        composeRule.onNodeWithText("Restore built-in templates").assertDoesNotExist()
        composeRule.onNodeWithText("Built-in templates").assertDoesNotExist()
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun appearanceOffersSystemLightAndDarkWithSystemSelectedByDefault() {
        page(SettingsSection.Appearance)
        listOf("System", "Light", "Dark").forEach { composeRule.onNodeWithText(it).performScrollTo().assertIsDisplayed() }

        composeRule.onNodeWithText("System").assertIsSelected()
        composeRule.onNodeWithText("Dark").assertIsNotSelected()
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun choosingDarkSavesItAndSelectsIt() {
        page(SettingsSection.Appearance)
        composeRule.onNodeWithText("Dark").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(ThemeMode.Dark, runBlocking { settings.appearance.first().themeMode })
        composeRule.onNodeWithText("Dark").assertIsSelected()
        composeRule.onNodeWithText("System").assertIsNotSelected()
    }

    @Test
    fun closeLeavesTheScreen() {
        hub()
        composeRule.onNodeWithContentDescription("Close").performClick()

        assertEquals(1, closes)
    }

    @Test
    fun theFirstNameAndLastNameSave() {
        page(SettingsSection.Templates)
        composeRule.onNode(hasSetTextAction() and hasText("First name")).performTextReplacement("Amira")
        composeRule.onNode(hasSetTextAction() and hasText("Last name")).performTextReplacement("Hassan")
        composeRule.waitForIdle()

        assertEquals(PersonalNames("Amira", "Hassan"), settings.savedNames)
    }

    @Test
    fun theLegalNameFieldAppearsOnlyWhileTheBoxIsTicked() {
        page(SettingsSection.Templates)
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
        page(SettingsSection.Chat)
        composeRule.onNodeWithText("Use my first name in chats").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(PersonalNames(useFirstNameInChats = true), settings.savedNames)
        composeRule.onNode(hasSetTextAction() and hasContentDescription("Chat name")).assertDoesNotExist()
        composeRule.onRoot().tryPerformAccessibilityChecks()

        composeRule.onNodeWithText("Use my first name in chats").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNode(hasSetTextAction() and hasContentDescription("Chat name")).assertExists()
    }

    @Test
    fun theHubListsEachSectionInOrderAsAButton() {
        hub()

        val tops =
            listOf("Templates", "Chat", "Show", "Voice typing", "Appearance").map {
                composeRule
                    .onNodeWithText(it)
                    .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
                    .getBoundsInRoot()
                    .top
            }

        assertEquals(tops.sorted(), tops)
        composeRule.onNodeWithText("Built-in templates").assertDoesNotExist()
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun aHubCardOpensItsSection() {
        hub()

        composeRule.onNodeWithText("Appearance").performClick()
        composeRule.onNodeWithText("Voice typing").performClick()

        assertEquals(listOf(SettingsSection.Appearance, SettingsSection.VoiceTyping), opened)
    }

    @Test
    fun aPageShowsItsTitleAndBackReturns() {
        page(SettingsSection.Chat)

        composeRule.onNodeWithText("Chat").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()

        assertEquals(1, backs)
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun theShowPageShowsTheStoredScheme() {
        page(SettingsSection.Show)

        composeRule.onNodeWithContentDescription("White on black").assertIsSelected()
    }

    @Test
    fun builtInTemplatesSitOnTheTemplatesPage() {
        page(SettingsSection.Templates)

        composeRule
            .onNodeWithText("Built-in templates")
            .performScrollTo()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }

    @Test
    fun hidingTheWelcomeTextSavesIt() {
        page(SettingsSection.Appearance)
        composeRule.onNodeWithText("Hide the welcome text at the top of the home hub").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertTrue(runBlocking { settings.appearance.first().hubWelcomeHidden })
        composeRule.onNodeWithText("Hide the welcome text at the top of the home hub").assertIsOn()
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun rotateWithMyPhoneIsOffUntilTurnedOn() {
        page(SettingsSection.Appearance)
        composeRule
            .onNodeWithText("Rotate with my phone", substring = true)
            .performScrollTo()
            .assertIsOff()
            .performClick()
        composeRule.waitForIdle()

        assertTrue(runBlocking { settings.appearance.first().rotateWithPhone })
        composeRule.onNodeWithText("Rotate with my phone", substring = true).assertIsOn()
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun turningOnHighContrastSavesIt() {
        page(SettingsSection.Appearance)
        composeRule.onNodeWithText("High contrast").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertTrue(runBlocking { settings.appearance.first().highContrast })
        composeRule.onNodeWithText("High contrast").assertIsOn()
    }
}

package com.oneloneraven.deaftly.ui.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.core.template.Join
import com.oneloneraven.deaftly.core.template.PersonalField
import com.oneloneraven.deaftly.core.template.PlaceholderType
import com.oneloneraven.deaftly.ui.theme.AppTheme
import kotlinx.coroutines.flow.flowOf
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h1600dp")
class EditorScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val repository = EditorTestRepository(editorTemplates, originals = listOf(builtInOrderFood))
    private val exits = mutableListOf<EditorExit>()
    private lateinit var viewModel: EditorViewModel

    @Before
    fun enableChecks() {
        composeRule.enableAccessibilityChecks()
    }

    private fun show(id: String?) {
        viewModel =
            EditorViewModel(
                id,
                repository,
                SavedStateHandle(),
                flowOf(editorNames),
                editorStrings,
                newId = { "new-id" },
            )
        composeRule.setContent { AppTheme { EditorScreen(viewModel) { exits += it } } }
        composeRule.waitForIdle()
    }

    private fun field(label: String) = composeRule.onNode(hasSetTextAction() and hasText(label))

    private fun option(label: String) = composeRule.onNode(hasText(label) and isSelectable())

    private fun SemanticsNodeInteraction.replaceText(text: String) {
        performTextClearance()
        performTextInput(text)
    }

    private fun open(key: String) {
        composeRule.onNode(hasText(key) and hasClickAction() and !hasSetTextAction()).performScrollTo().performClick()
        composeRule.waitForIdle()
    }

    private fun dropDown(name: String) = composeRule.onNodeWithContentDescription(name)

    private fun choose(
        dropDown: String,
        item: String,
    ) {
        dropDown(dropDown).performScrollTo().performClick()
        composeRule.onNode(hasText(item) and hasAnyAncestor(isPopup())).performClick()
        composeRule.waitForIdle()
    }

    private fun tap(text: String) = composeRule.onNodeWithText(text).performScrollTo().performClick()

    @Test
    fun showsTheFieldsOfAnExistingTemplate() {
        show("my-note")

        composeRule.onNodeWithText("Edit template").assertExists()
        field("Template name").assertExists()
        composeRule.onNodeWithText("My note").assertExists()
        dropDown("Category").assert(hasText("Everyday"))
        composeRule.onNodeWithText("Message").assertExists()
        composeRule.onNodeWithText("Placeholder").assertExists()
        composeRule.onNodeWithText("Save template").assertExists()
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun aNewTemplateHasNoSettingsCardOrTemplateActions() {
        show(null)

        composeRule.onNodeWithText("New template").assertExists()
        composeRule.onNodeWithText("Write what you want to say").assertExists()
        composeRule.onNodeWithText("Make a copy").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Delete template").assertDoesNotExist()
        composeRule.onNodeWithText("Restore the original template").assertDoesNotExist()
        composeRule.onNodeWithText("Placeholders").assertDoesNotExist()
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun savingIsOnlyPossibleWhileThereAreChanges() {
        show("my-note")
        val save = composeRule.onNodeWithText("Save template")

        save.assertIsNotEnabled()
        field("Template name").replaceText("My other note")
        save.assertIsEnabled()
        field("Template name").replaceText("My note")
        save.assertIsNotEnabled()
    }

    @Test
    fun pickingAnExistingCategorySetsIt() {
        show("my-note")

        choose("Category", "Food & drink")

        assertEquals("Food & drink", viewModel.state.value.draft.category)
        dropDown("Category").assert(hasText("Food & drink"))
    }

    @Test
    fun aNewCategoryIsTypedInThePageAndSavedWithTheTemplate() {
        show("my-note")

        choose("Category", "Create new…")
        field("Category name").performTextInput("Social")
        composeRule.onRoot().tryPerformAccessibilityChecks()
        composeRule.onNodeWithText("Save template").performClick()
        composeRule.waitForIdle()

        assertEquals("Social", repository.snapshot.first { it.id == "my-note" }.category)
    }

    @Test
    fun savingWithoutNamingTheNewCategoryShowsAnError() {
        show("my-note")

        choose("Category", "Create new…")
        composeRule.onNodeWithText("Save template").performClick()

        composeRule.onNodeWithText("Choose or type a category").assertExists()
        assertTrue(exits.isEmpty())
    }

    @Test
    fun aNewTemplateCanBeWrittenWithAPlaceholderAndSaved() {
        show(null)
        field("Template name").performTextInput("Greeting")
        composeRule.onNode(hasSetTextAction() and hasText("Message")).performTextInput("Hello ")
        tap("Placeholder")
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Done").assertIsNotEnabled()
        composeRule.onNodeWithText("Give the placeholder a name").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Delete placeholder").assertDoesNotExist()
        field("Name in the message").performTextInput("who")
        composeRule.onNodeWithText("Done").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Type it").assertExists()
        composeRule.onNodeWithText("Save template").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf<EditorExit>(EditorExit.Saved), exits)
        val saved = repository.snapshot.first { it.id == "new-id" }
        assertEquals("Greeting", saved.title)
        assertEquals("Hello {who}", saved.body)
        assertEquals(PlaceholderType.Typing, saved.placeholder("who").type)
    }

    @Test
    fun tappingAPlaceholderInTheMessageOpensItsSettings() {
        show("my-note")

        composeRule.onNode(hasSetTextAction() and hasText("Message")).performTouchInput { click(Offset(90.dp.toPx(), 56.dp.toPx())) }
        composeRule.waitForIdle()

        assertEquals("name", viewModel.state.value.draft.selectedKey)
        field("Name in the message").assertExists()
    }

    @Test
    fun eachPlaceholderSaysHowItIsFilledIn() {
        show("my-note")
        viewModel.edit { it.select("name").updateSelected { p -> p.filledBy(FillMethod.MyName) }.closePlaceholder() }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Use my name: full name").assertExists()
        composeRule.onNodeWithText("Pick from a list, one or more").assertExists()
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun savingWithoutANameOrMessageShowsErrorsAndStays() {
        show(null)
        choose("Category", "Food & drink")

        composeRule.onNodeWithText("Save template").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Give the template a name").assertExists()
        composeRule.onNodeWithText("Write a message").assertExists()
        assertTrue(exits.isEmpty())
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun renamingAPlaceholderUpdatesTheMessage() {
        show("my-note")
        open("thing")

        field("Name in the message").replaceText("item")

        assertEquals("Hello {name}, I need {item}.", viewModel.state.value.draft.body)
        composeRule.onNodeWithText("Done").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasText("item") and hasClickAction()).assertExists()
    }

    @Test
    fun aClashingPlaceholderNameShowsAnError() {
        show("my-note")
        open("thing")

        field("Name in the message").replaceText("name")

        composeRule.onNodeWithText("Another placeholder already has that name").assertExists()
        composeRule.onNodeWithText("Done").assertIsNotEnabled()
        assertEquals("Hello {name}, I need {thing}.", viewModel.state.value.draft.body)
        composeRule.onNodeWithText("Done").tryPerformAccessibilityChecks()
    }

    @Test
    fun theSheetShowsTheChoicesValuesAndPreviewOfAList() {
        show("my-note")
        open("thing")

        option("Pick from a list").assertIsSelected()
        composeRule.onNodeWithText("Choice 1").assertExists()
        composeRule.onNodeWithText("Choice 2").assertExists()
        composeRule.onNodeWithText("water").assertExists()
        dropDown("How many values").assert(hasText("One or more"))
        composeRule.onNodeWithText("Hello name, I need water and a chair.").assertExists()
        composeRule.onNodeWithText("Done").tryPerformAccessibilityChecks()
    }

    @Test
    fun choicesCanBeAddedEditedAndRemoved() {
        show("my-note")
        open("thing")

        tap("Add a choice")
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction() and hasText("Choice 3")).performTextInput("a menu")
        composeRule.onNodeWithContentDescription("Remove choice 1").performScrollTo().performClick()

        assertEquals(
            listOf("a chair", "a menu"),
            viewModel.state.value.draft.selected
                ?.options,
        )
    }

    @Test
    fun switchingTheTypeHidesTheChoices() {
        show("my-note")
        open("thing")

        option("Scan it").performScrollTo().performClick()

        composeRule.onNodeWithText("Choice 1").assertDoesNotExist()
        option("Scan it").assertIsSelected()
        assertEquals(
            PlaceholderType.Camera,
            viewModel.state.value.draft.selected
                ?.type,
        )
    }

    @Test
    fun choosingOneOrMoreShowsHowToJoinValuesAndUpdatesThePreview() {
        show("my-note")
        open("name")
        dropDown("Join values with").assertDoesNotExist()
        composeRule.onNodeWithText("I’d like to book in for Tuesday, please.").assertExists()

        choose("How many values", "One or more")
        composeRule.onNodeWithText("I’d like to book in for Tuesday and Thursday, please.").assertExists()
        choose("Join values with", "or")

        assertEquals(
            true,
            viewModel.state.value.draft.selected
                ?.repeatable,
        )
        assertEquals(
            Join.Or,
            viewModel.state.value.draft.selected
                ?.join,
        )
        composeRule.onNodeWithText("I’d like to book in for Tuesday or Thursday, please.").assertExists()
        composeRule.onNodeWithText("Done").tryPerformAccessibilityChecks()

        choose("How many values", "Just one")
        assertEquals(
            false,
            viewModel.state.value.draft.selected
                ?.repeatable,
        )
        dropDown("Join values with").assertDoesNotExist()
    }

    @Test
    fun useMyNameOffersWhichNameAndPreviewsIt() {
        show("my-note")
        open("name")
        dropDown("Which name").assertDoesNotExist()

        option("Use my name").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Hello Amara Okafor, I need thing.").assertExists()
        choose("Which name", "Last name")

        assertEquals(
            PersonalField.LastName,
            viewModel.state.value.draft.selected
                ?.fillsWith,
        )
        composeRule.onNodeWithText("Hello Okafor, I need thing.").assertExists()
        composeRule.onNodeWithText("Done").tryPerformAccessibilityChecks()

        option("Type it").performScrollTo().performClick()
        assertNull(
            viewModel.state.value.draft.selected
                ?.fillsWith,
        )
    }

    @Test
    fun deletingAPlaceholderRemovesItFromTheMessage() {
        show("my-note")
        open("thing")

        composeRule.onNodeWithContentDescription("Delete placeholder").performClick()

        assertEquals("Hello {name}, I need .", viewModel.state.value.draft.body)
        composeRule.onNodeWithContentDescription("Delete placeholder").assertDoesNotExist()
    }

    @Test
    fun cancelWithoutChangesLeavesStraightAway() {
        show("my-note")

        composeRule.onNodeWithContentDescription("Cancel").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf<EditorExit>(EditorExit.Cancelled), exits)
    }

    @Test
    fun cancelWithChangesAsksBeforeDiscarding() {
        show("my-note")
        field("Template name").performTextInput(" two")

        composeRule.onNodeWithContentDescription("Cancel").performClick()
        composeRule.onNodeWithText("Discard your changes?").assertExists()
        assertTrue(exits.isEmpty())
        composeRule.onRoot().tryPerformAccessibilityChecks()

        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.onNodeWithText("Discard your changes?").assertDoesNotExist()
        assertTrue(exits.isEmpty())

        composeRule.onNodeWithContentDescription("Cancel").performClick()
        composeRule.onNodeWithText("Discard").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf<EditorExit>(EditorExit.Cancelled), exits)
        assertEquals("My note", repository.snapshot.first { it.id == "my-note" }.title)
    }

    @Test
    fun aBuiltInOffersRestoreCopyAndDelete() {
        show("order-food")

        composeRule.onNodeWithText("Restore the original template").assertExists()
        composeRule.onNodeWithText("Make a copy").assertExists()
        composeRule.onNodeWithContentDescription("Delete template").assertExists()
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun theDeleteBinIsInTheHeaderWithAFortyEightDpTargetAndThereIsNoDeleteLink() {
        show("my-note")

        composeRule
            .onNodeWithContentDescription("Delete template")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Delete template").assertDoesNotExist()
    }

    @Test
    fun deletingABuiltInAsksThenHidesIt() {
        show("order-food")

        composeRule.onNodeWithContentDescription("Delete template").performClick()
        composeRule
            .onNodeWithText(
                "“Order food” will be hidden. You can bring it back with Restore built-in templates in Settings.",
            ).assertExists()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf<EditorExit>(EditorExit.Deleted), exits)
        assertTrue(repository.snapshot.none { it.id == "order-food" })
    }

    @Test
    fun restoringAsksFirstThenPutsTheOriginalBack() {
        show("order-food")
        field("Template name").replaceText("Changed")
        assertEquals("Changed", viewModel.state.value.draft.name)

        tap("Restore the original template")
        composeRule.onNodeWithText("Restore the original template?").assertExists()
        composeRule
            .onNodeWithText("This replaces your changes with the version that came with Deaftly.")
            .assert(hasContentDescription("This replaces your changes with the version that came with Deftly."))
        composeRule.onRoot().tryPerformAccessibilityChecks()
        assertEquals("Changed", viewModel.state.value.draft.name)

        composeRule.onNodeWithText("Restore").performClick()
        composeRule.waitForIdle()

        assertEquals("Order food", viewModel.state.value.draft.name)
        composeRule.onNodeWithText("Restore the original template?").assertDoesNotExist()
    }

    @Test
    fun deletingAsksFirstAndThenRemovesTheTemplate() {
        show("my-note")

        composeRule.onNodeWithContentDescription("Delete template").performClick()
        composeRule.onNodeWithText("Delete this template?").assertExists()
        composeRule.onRoot().tryPerformAccessibilityChecks()
        assertEquals(3, repository.snapshot.size)

        composeRule.onNodeWithText("Delete").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf<EditorExit>(EditorExit.Deleted), exits)
        assertEquals(2, repository.snapshot.size)
    }

    @Test
    fun cancellingTheDeleteDialogKeepsTheTemplate() {
        show("my-note")

        composeRule.onNodeWithContentDescription("Delete template").performClick()
        composeRule.onNodeWithText("Cancel").performClick()

        composeRule.onNodeWithText("Delete this template?").assertDoesNotExist()
        assertEquals(3, repository.snapshot.size)
        assertTrue(exits.isEmpty())
    }

    @Test
    fun makeACopyAddsItAndExitsWithItsId() {
        show("my-note")

        tap("Make a copy")
        composeRule.waitForIdle()

        assertEquals(listOf<EditorExit>(EditorExit.Copied("new-id")), exits)
        assertEquals("Copy of My note", repository.snapshot.first { it.id == "new-id" }.title)
    }

    @Test
    fun aMissingTemplateLeavesImmediately() {
        show("nope")

        assertEquals(listOf<EditorExit>(EditorExit.Cancelled), exits)
    }
}

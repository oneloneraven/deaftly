package com.oneloneraven.deaftly.ui.editor

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.SavedStateHandle
import com.oneloneraven.deaftly.core.settings.PersonalNames
import com.oneloneraven.deaftly.core.template.Join
import com.oneloneraven.deaftly.core.template.PersonalField
import com.oneloneraven.deaftly.core.template.Placeholder
import com.oneloneraven.deaftly.core.template.PlaceholderType
import com.oneloneraven.deaftly.core.template.Template
import com.oneloneraven.deaftly.core.template.TemplateRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class EditorViewModelTest {
    private val repository = EditorTestRepository(editorTemplates, originals = listOf(builtInOrderFood))

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(
        id: String? = "my-note",
        savedState: SavedStateHandle = SavedStateHandle(),
    ) = EditorViewModel(id, repository, savedState, flowOf(PersonalNames()), editorStrings, newId = { "new-id" })

    private fun EditorViewModel.type(
        text: String,
        cursor: Int = text.length,
    ) = edit { it.withBody(TextFieldValue(text, TextRange(cursor))) }

    private fun EditorViewModel.addPlaceholder(name: String) {
        edit(EditorDraft::startPlaceholder)
        edit { it.renameSelected(name) }
        edit(EditorDraft::closePlaceholder)
    }

    private fun stored(id: String) = repository.snapshot.first { it.id == id }

    @Test
    fun anExistingTemplateLoadsIntoACleanDraft() =
        runTest {
            val viewModel = viewModel()

            assertEquals(EditorPhase.Ready, viewModel.state.value.phase)
            assertEquals("My note", viewModel.state.value.draft.name)
            assertEquals("Hello {name}, I need {thing}.", viewModel.state.value.draft.body)
            assertEquals(listOf("Everyday", "Food & drink"), viewModel.state.value.categories)
            assertFalse(viewModel.state.value.isNew)
            assertFalse(viewModel.state.value.builtIn)
            assertFalse(viewModel.state.value.dirty)
            assertNull(viewModel.state.value.draft.selectedKey)
        }

    @Test
    fun anUnknownTemplateIsMissing() =
        runTest {
            assertEquals(EditorPhase.Missing, viewModel("nope").state.value.phase)
        }

    @Test
    fun aNewTemplateStartsEmptyInTheFirstCategoryAndIsClean() =
        runTest {
            val viewModel = viewModel(null)

            assertTrue(viewModel.state.value.isNew)
            assertEquals("", viewModel.state.value.draft.name)
            assertEquals("Everyday", viewModel.state.value.draft.category)
            assertFalse(viewModel.state.value.dirty)
        }

    @Test
    fun savingANewTemplateNeedsANameAndAMessage() =
        runTest {
            val viewModel = viewModel(null)

            viewModel.save()

            assertTrue(viewModel.state.value.showErrors)
            assertEquals(setOf(EditorError.NameBlank, EditorError.MessageBlank), viewModel.state.value.draft.errors)
            assertNull(viewModel.state.value.exit)
            assertEquals(editorTemplates, repository.snapshot)
        }

    @Test
    fun aBlankCategoryIsRejected() =
        runTest {
            val viewModel = viewModel()
            viewModel.edit { it.copy(category = "  ") }

            viewModel.save()

            assertEquals(setOf(EditorError.CategoryBlank), viewModel.state.value.draft.errors)
            assertNull(viewModel.state.value.exit)
        }

    @Test
    fun savingANewTemplateAddsItAndExits() =
        runTest {
            val viewModel = viewModel(null)
            viewModel.edit { it.copy(name = "  Greeting ", category = "Social") }
            viewModel.type("Hi")

            viewModel.save()

            assertEquals(EditorExit.Saved, viewModel.state.value.exit)
            val added = stored("new-id")
            assertEquals("Greeting", added.title)
            assertEquals("Social", added.category)
            assertEquals("Hi", added.body)
            assertFalse(added.pinned)
            assertFalse(added.builtIn)
        }

    @Test
    fun finishingANewPlaceholderPutsItAtTheCursor() =
        runTest {
            val viewModel = viewModel(null)
            viewModel.type("Could I have  please?", cursor = 13)

            viewModel.edit(EditorDraft::startPlaceholder)
            viewModel.edit { it.renameSelected("drink") }
            viewModel.edit { it.updateSelected { p -> p.copy(repeatable = true) } }
            assertEquals("Could I have  please?", viewModel.state.value.draft.body)

            viewModel.edit(EditorDraft::closePlaceholder)

            assertEquals("Could I have {drink} please?", viewModel.state.value.draft.body)
            assertEquals(listOf(DraftPlaceholder("drink", repeatable = true)), viewModel.state.value.draft.placeholders)
            assertEquals(20, viewModel.state.value.draft.selectionStart)
            assertNull(viewModel.state.value.draft.selected)
        }

    @Test
    fun closingANewPlaceholderWithoutAUsableNameAddsNothing() =
        runTest {
            listOf("", "  ", "name", "a{b").forEach { name ->
                val viewModel = viewModel()

                viewModel.addPlaceholder(name)

                assertEquals("Hello {name}, I need {thing}.", viewModel.state.value.draft.body, name)
                assertNull(viewModel.state.value.draft.selected, name)
                assertFalse(viewModel.state.value.dirty, name)
            }
        }

    @Test
    fun aNewPlaceholderNeverSplitsAnother() =
        runTest {
            val viewModel = viewModel()
            viewModel.type(viewModel.state.value.draft.body, cursor = 8)

            viewModel.addPlaceholder("who")

            assertEquals("Hello {name}{who}, I need {thing}.", viewModel.state.value.draft.body)
        }

    @Test
    fun aNewPlaceholderReplacesTheSelectedText() =
        runTest {
            val viewModel = viewModel()
            viewModel.edit { it.withBody(TextFieldValue(it.body, TextRange(6, 12))) }

            viewModel.addPlaceholder("who")

            assertEquals("Hello {who}, I need {thing}.", viewModel.state.value.draft.body)
            assertEquals(
                setOf("who", "thing"),
                viewModel.state.value.draft.placeholders
                    .map { it.key }
                    .toSet(),
            )
        }

    @Test
    fun movingTheCursorIntoATokenDoesNotOpenIt() =
        runTest {
            val viewModel = viewModel()

            viewModel.type(viewModel.state.value.draft.body, cursor = 8)

            assertNull(viewModel.state.value.draft.selected)
        }

    @Test
    fun typingATokenByHandAddsATypedPlaceholderWithoutOpeningIt() =
        runTest {
            val viewModel = viewModel(null)

            viewModel.type("Hi {who}")

            assertEquals(listOf(DraftPlaceholder("who")), viewModel.state.value.draft.placeholders)
            assertNull(viewModel.state.value.draft.selected)
        }

    @Test
    fun aCategoryThatOnlyDiffersInCaseOrSpacesUsesTheExistingOne() =
        runTest {
            val viewModel = viewModel()
            viewModel.edit { it.copy(category = " food & DRINK ") }

            viewModel.save()

            assertEquals("Food & drink", stored("my-note").category)
        }

    @Test
    fun choosingAnotherWayToFillClearsTheSavedName() {
        val placeholder = DraftPlaceholder("who").filledBy(FillMethod.MyName)
        assertEquals(PersonalField.FullName, placeholder.fillsWith)
        assertEquals(FillMethod.MyName, placeholder.fillMethod)

        FillMethod.entries.minus(FillMethod.MyName).forEach { method ->
            val changed = placeholder.filledBy(method)
            assertNull(changed.fillsWith)
            assertEquals(method, changed.fillMethod)
        }
    }

    @Test
    fun choosingMyNameAgainKeepsWhichName() {
        val placeholder = DraftPlaceholder("who", fillsWith = PersonalField.LastName)

        assertEquals(PersonalField.LastName, placeholder.filledBy(FillMethod.MyName).fillsWith)
    }

    @Test
    fun renamingUpdatesTheTokenAndTheDefinition() =
        runTest {
            val viewModel = viewModel()
            viewModel.edit { it.select("thing") }

            viewModel.edit { it.renameSelected("item") }

            assertEquals("Hello {name}, I need {item}.", viewModel.state.value.draft.body)
            assertEquals("item", viewModel.state.value.draft.selectedKey)
            assertEquals(
                listOf("name", "item"),
                viewModel.state.value.draft.placeholders
                    .map { it.key },
            )
            assertEquals(
                listOf("water", "a chair"),
                viewModel.state.value.draft.selected
                    ?.options,
            )
            assertNull(viewModel.state.value.draft.keyError)
        }

    @Test
    fun renamingChangesEveryTokenWithThatKeyAndKeepsTheCursorPlace() =
        runTest {
            val viewModel = viewModel(null)
            viewModel.type("{a} and {a} now")
            viewModel.type("{a} and {a} now", cursor = 14)
            viewModel.edit { it.select("a").renameSelected("long") }

            assertEquals("{long} and {long} now", viewModel.state.value.draft.body)
            assertEquals(viewModel.state.value.draft.body.length - 1, viewModel.state.value.draft.selectionStart)
        }

    @Test
    fun renamingToATakenNameIsRefusedWithAnError() =
        runTest {
            val viewModel = viewModel()
            viewModel.edit { it.select("thing").renameSelected("name") }

            assertEquals(KeyError.Taken, viewModel.state.value.draft.keyError)
            assertEquals("Hello {name}, I need {thing}.", viewModel.state.value.draft.body)
            assertEquals("thing", viewModel.state.value.draft.selectedKey)
            assertEquals("name", viewModel.state.value.draft.keyInput)
        }

    @Test
    fun renamingToABlankOrBracedNameIsRefused() =
        runTest {
            val viewModel = viewModel()
            viewModel.edit { it.select("thing").renameSelected("  ") }
            assertEquals(KeyError.Blank, viewModel.state.value.draft.keyError)

            viewModel.edit { it.renameSelected("a{b") }
            assertEquals(KeyError.Braces, viewModel.state.value.draft.keyError)
            assertEquals("Hello {name}, I need {thing}.", viewModel.state.value.draft.body)

            viewModel.edit { it.renameSelected("fixed") }
            assertNull(viewModel.state.value.draft.keyError)
            assertEquals("Hello {name}, I need {fixed}.", viewModel.state.value.draft.body)
        }

    @Test
    fun surroundingSpacesInANewNameAreTrimmed() =
        runTest {
            val viewModel = viewModel()

            viewModel.edit { it.select("thing").renameSelected(" item ") }

            assertEquals("Hello {name}, I need {item}.", viewModel.state.value.draft.body)
        }

    @Test
    fun deletingAPlaceholderRemovesItsTokensAndDefinition() =
        runTest {
            val viewModel = viewModel()
            viewModel.edit { it.select("thing") }

            viewModel.edit { it.deleteSelected() }

            assertEquals("Hello {name}, I need .", viewModel.state.value.draft.body)
            assertEquals(
                listOf("name"),
                viewModel.state.value.draft.placeholders
                    .map { it.key },
            )
            assertNull(viewModel.state.value.draft.selectedKey)
        }

    @Test
    fun backspacingIntoATokenRemovesTheWholeToken() =
        runTest {
            val viewModel = viewModel()

            viewModel.type("Hello {name}, I need {thing.", cursor = 27)

            assertEquals("Hello {name}, I need .", viewModel.state.value.draft.body)
            assertEquals(21, viewModel.state.value.draft.selectionStart)
            assertNull(viewModel.state.value.draft.selectedKey)
        }

    @Test
    fun backspacingATokenAlsoRemovesItsPlaceholder() =
        runTest {
            val viewModel = viewModel()

            viewModel.type("Hello {name}, I need {thing.", cursor = 27)

            assertEquals(
                listOf("name"),
                viewModel.state.value.draft.placeholders
                    .map { it.key },
            )
        }

    @Test
    fun deletingOneOfTwoTokensWithTheSameKeyKeepsThePlaceholder() =
        runTest {
            val viewModel = viewModel()
            viewModel.type("Hello {name}, {name}", cursor = 20)

            viewModel.type("Hello {name}, {name", cursor = 19)

            assertEquals(
                listOf("name"),
                viewModel.state.value.draft.placeholders
                    .map { it.key },
            )
        }

    @Test
    fun typingInsideATokenLandsAfterIt() =
        runTest {
            val viewModel = viewModel()

            viewModel.type("Hello {naxme}, I need {thing}.", cursor = 10)

            assertEquals("Hello {name}x, I need {thing}.", viewModel.state.value.draft.body)
        }

    @Test
    fun changingTypeOptionsAndRepeatableIsSavedWithTheTemplate() =
        runTest {
            val viewModel = viewModel()
            viewModel.edit { it.select("name") }
            viewModel.edit {
                it.updateSelected { p ->
                    p.copy(
                        type = PlaceholderType.Choices,
                        label = "  Who?  ",
                        options = listOf(" Sam ", "", "Alex", "Sam"),
                        repeatable = true,
                    )
                }
            }

            viewModel.save()

            assertEquals(
                Placeholder("name", "Who?", PlaceholderType.Choices, listOf("Sam", "Alex"), repeatable = true),
                stored("my-note").placeholder("name"),
            )
        }

    @Test
    fun aPlaceholderThatFillsWithAPersonalFieldKeepsItWhenSaved() =
        runTest {
            val original = stored("my-note")
            repository.update(
                original.copy(
                    placeholders =
                        original.placeholders + ("name" to original.placeholder("name").copy(fillsWith = PersonalField.LastName)),
                ),
            )
            val viewModel = viewModel()
            viewModel.type("Hello {name}, I need {thing} now.")

            viewModel.save()

            assertEquals(PersonalField.LastName, stored("my-note").placeholder("name").fillsWith)
            assertNull(stored("my-note").placeholder("thing").fillsWith)
        }

    @Test
    fun theJoinChoiceIsSavedAndRestoredWhenEditingAgain() =
        runTest {
            val viewModel = viewModel()
            viewModel.edit { it.select("name").updateSelected { p -> p.copy(repeatable = true, join = Join.Or) } }

            viewModel.save()

            assertEquals(Join.Or, stored("my-note").placeholder("name").join)
            assertEquals(
                Join.Or,
                EditorDraft
                    .from(stored("my-note"))
                    .placeholders
                    .first { it.key == "name" }
                    .join,
            )
        }

    @Test
    fun optionsAreDroppedWhenThePlaceholderIsNotChoices() =
        runTest {
            val viewModel = viewModel()
            viewModel.edit { it.select("thing").updateSelected { p -> p.copy(type = PlaceholderType.Camera) } }

            viewModel.save()

            assertEquals(PlaceholderType.Camera, stored("my-note").placeholder("thing").type)
            assertEquals(emptyList(), stored("my-note").placeholder("thing").options)
        }

    @Test
    fun aBlankQuestionFallsBackToTheName() =
        runTest {
            val viewModel = viewModel(null)
            viewModel.edit { it.copy(name = "N", category = "C") }
            viewModel.addPlaceholder("who")

            viewModel.save()

            assertEquals("who", stored("new-id").placeholder("who").label)
        }

    @Test
    fun unknownTokensGetTypingDefinitionsAndUnusedDefinitionsAreDropped() =
        runTest {
            val viewModel = viewModel()
            viewModel.edit { it.copy(body = "Hi {name} and {stranger}") }

            viewModel.save()

            val saved = stored("my-note")
            assertEquals(setOf("name", "stranger"), saved.placeholders.keys)
            assertEquals(Placeholder("stranger", "stranger", PlaceholderType.Typing), saved.placeholders.getValue("stranger"))
        }

    @Test
    fun savingAnExistingTemplateUpdatesItAndKeepsItPinned() =
        runTest {
            val viewModel = viewModel()
            viewModel.edit { it.copy(name = "Renamed") }

            viewModel.save()

            assertEquals(EditorExit.Saved, viewModel.state.value.exit)
            assertEquals("Renamed", stored("my-note").title)
            assertTrue(stored("my-note").pinned)
            assertEquals(3, repository.snapshot.size)
        }

    @Test
    fun savingKeepsAPinChangedElsewhereWhileEditing() =
        runTest {
            val viewModel = viewModel()
            repository.setPinned("my-note", false)
            viewModel.edit { it.copy(name = "Renamed") }

            viewModel.save()

            assertFalse(stored("my-note").pinned)
        }

    @Test
    fun savingABuiltInKeepsItBuiltIn() =
        runTest {
            val viewModel = viewModel("order-food")
            viewModel.edit { it.copy(name = "Order a meal") }

            viewModel.save()

            assertTrue(stored("order-food").builtIn)
            assertEquals("Order a meal", stored("order-food").title)
        }

    @Test
    fun editsMakeTheDraftDirtyAndRevertingMakesItCleanAgain() =
        runTest {
            val viewModel = viewModel()

            viewModel.edit { it.copy(name = "Other") }
            assertTrue(viewModel.state.value.dirty)

            viewModel.edit { it.copy(name = "My note") }
            assertFalse(viewModel.state.value.dirty)
        }

    @Test
    fun discardingExitsWithoutTouchingTheRepository() =
        runTest {
            val viewModel = viewModel()
            viewModel.edit { it.copy(name = "Other") }

            viewModel.discard()

            assertEquals(EditorExit.Cancelled, viewModel.state.value.exit)
            assertEquals(editorTemplates, repository.snapshot)
        }

    @Test
    fun makingACopyAddsAnUnpinnedUserTemplateWithTheDraftContents() =
        runTest {
            val viewModel = viewModel("order-food")
            viewModel.edit { it.copy(name = "Order a meal") }

            viewModel.makeCopy()

            assertEquals(EditorExit.Copied("new-id"), viewModel.state.value.exit)
            val copy = stored("new-id")
            assertEquals("Copy of Order a meal", copy.title)
            assertFalse(copy.builtIn)
            assertFalse(copy.pinned)
            assertEquals(builtInOrderFood.body, copy.body)
            assertEquals(builtInOrderFood.placeholders, copy.placeholders)
            assertEquals("Order food", stored("order-food").title)
        }

    @Test
    fun makingACopyOfAnInvalidDraftShowsErrors() =
        runTest {
            val viewModel = viewModel()
            viewModel.edit { it.copy(name = "") }

            viewModel.makeCopy()

            assertTrue(viewModel.state.value.showErrors)
            assertNull(viewModel.state.value.exit)
            assertEquals(3, repository.snapshot.size)
        }

    @Test
    fun deletingAUserTemplateRemovesItAndExits() =
        runTest {
            val viewModel = viewModel()

            viewModel.delete()

            assertEquals(EditorExit.Deleted, viewModel.state.value.exit)
            assertEquals(listOf("check-in", "order-food"), repository.snapshot.map { it.id })
        }

    @Test
    fun aBuiltInCanBeDeletedWhichHidesIt() =
        runTest {
            val viewModel = viewModel("order-food")

            viewModel.delete()

            assertEquals(EditorExit.Deleted, viewModel.state.value.exit)
            assertEquals(listOf("check-in", "my-note"), repository.snapshot.map { it.id })
        }

    @Test
    fun restoringABuiltInPutsTheOriginalBackAndCleansTheDraft() =
        runTest {
            val viewModel = viewModel("order-food")
            viewModel.edit { it.copy(name = "Changed", body = "Something {else}") }
            viewModel.save()

            val again = viewModel("order-food")
            again.restoreOriginal()

            assertEquals(builtInOrderFood, stored("order-food"))
            assertEquals("Order food", again.state.value.draft.name)
            assertFalse(again.state.value.dirty)
            assertNull(again.state.value.exit)
        }

    @Test
    fun restoreDoesNothingForATemplateTheUserMade() =
        runTest {
            val viewModel = viewModel()
            viewModel.edit { it.copy(name = "Other") }

            viewModel.restoreOriginal()

            assertEquals("Other", viewModel.state.value.draft.name)
        }

    @Test
    fun theDraftSurvivesRecreationThroughTheSavedStateHandle() =
        runTest {
            val handle = SavedStateHandle()
            val first = viewModel(savedState = handle)
            first.edit { it.copy(name = "In progress") }
            first.type("Hello {name}, I need {thing} too.", cursor = 8)

            val second = viewModel(savedState = handle)

            assertEquals(first.state.value.draft, second.state.value.draft)
            assertEquals("In progress", second.state.value.draft.name)
            assertTrue(second.state.value.dirty)
        }

    @Test
    fun aCorruptSavedDraftIsIgnored() =
        runTest {
            val handle = SavedStateHandle(mapOf("draft" to "not json"))

            val viewModel = viewModel(savedState = handle)

            assertEquals("My note", viewModel.state.value.draft.name)
        }

    @Test
    fun aFailedSaveKeepsTheEditOpenToTryAgain() =
        runTest {
            val failing = FailingTemplateRepository(repository)
            val viewModel = EditorViewModel("my-note", failing, SavedStateHandle(), flowOf(PersonalNames()), editorStrings, { "new-id" })
            viewModel.edit { it.copy(name = "Changed") }

            viewModel.save()
            viewModel.makeCopy()
            viewModel.delete()

            assertNull(viewModel.state.value.exit)
            assertEquals("Changed", viewModel.state.value.draft.name)
            assertTrue(viewModel.state.value.dirty)

            failing.full = false
            viewModel.save()

            assertEquals(EditorExit.Saved, viewModel.state.value.exit)
            assertEquals("Changed", stored("my-note").title)
        }

    @Test
    fun aFailedRestoreKeepsTheEdit() =
        runTest {
            val failing = FailingTemplateRepository(repository)
            val viewModel =
                EditorViewModel(builtInOrderFood.id, failing, SavedStateHandle(), flowOf(PersonalNames()), editorStrings, { "new-id" })
            viewModel.edit { it.copy(name = "Changed") }

            viewModel.restoreOriginal()

            assertEquals("Changed", viewModel.state.value.draft.name)
        }
}

private class FailingTemplateRepository(
    private val inner: TemplateRepository,
    var full: Boolean = true,
) : TemplateRepository by inner {
    override suspend fun add(template: Template): Boolean = !full && inner.add(template)

    override suspend fun update(template: Template): Boolean = !full && inner.update(template)

    override suspend fun delete(id: String): Boolean = !full && inner.delete(id)

    override suspend fun restoreBuiltIn(id: String): Boolean = !full && inner.restoreBuiltIn(id)
}

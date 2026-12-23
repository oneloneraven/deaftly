package com.oneloneraven.deaftly.storage

import com.oneloneraven.deaftly.core.template.Template
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DataStoreTemplateRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private var counter = 0
    private val mine = Template(id = "mine", title = "Mine", category = "Everyday", body = "Hello {name}")

    private fun repository(scope: CoroutineScope) =
        DataStoreTemplateRepository(
            createTemplateStore(File(folder.root, "templates.json"), builtIns, scope),
            { builtIns },
        ) { "copy-${++counter}" }

    private suspend fun DataStoreTemplateRepository.all() = templates.first()

    private suspend fun DataStoreTemplateRepository.pinnedIds() = pinnedOrder.first()

    @Test
    fun startsWithTheBuiltInTemplates() =
        runTest {
            assertEquals(builtIns, repository(backgroundScope).all())
        }

    @Test
    fun changesPersistInTheFileAndSurviveAFreshStore() =
        runTest {
            val firstRun = Job()
            repository(CoroutineScope(firstRun)).add(mine)
            firstRun.cancelAndJoin()

            val reopened = repository(backgroundScope)

            assertEquals(builtIns + mine, reopened.all())
        }

    @Test
    fun aSettingsChangeDoesNotSendTheTemplatesAgain() =
        runTest {
            val store = createTemplateStore(File(folder.root, "templates.json"), builtIns, backgroundScope)
            val repository = DataStoreTemplateRepository(store, { builtIns })
            val sent = mutableListOf<List<Template>>()
            backgroundScope.launch { repository.templates.collect { sent += it } }
            advanceUntilIdle()

            store.updateData { it.copy(settings = it.settings.copy(firstName = "Amara")) }
            advanceUntilIdle()
            assertEquals(listOf(builtIns), sent)

            repository.add(mine)
            advanceUntilIdle()
            assertEquals(listOf(builtIns, builtIns + mine), sent)
        }

    @Test
    fun addRejectsADuplicateId() =
        runTest {
            val repository = repository(backgroundScope)

            assertFailsWith<IllegalArgumentException> { repository.add(greeting) }
            assertEquals(builtIns, repository.all())
        }

    @Test
    fun addStoresAUserTemplateEvenIfMarkedBuiltIn() =
        runTest {
            val repository = repository(backgroundScope)

            repository.add(mine.copy(builtIn = true))

            assertFalse(repository.all().last().builtIn)
        }

    @Test
    fun updateReplacesContentButKeepsTheBuiltInFlag() =
        runTest {
            val repository = repository(backgroundScope)

            repository.update(greeting.copy(title = "Edited", builtIn = false))

            val edited = repository.all().first { it.id == greeting.id }
            assertEquals("Edited", edited.title)
            assertTrue(edited.builtIn)
        }

    @Test
    fun updateOfAnUnknownIdChangesNothing() =
        runTest {
            val repository = repository(backgroundScope)

            repository.update(mine)

            assertEquals(builtIns, repository.all())
        }

    @Test
    fun deleteRemovesOnlyThatTemplate() =
        runTest {
            val repository = repository(backgroundScope)

            repository.delete(menu.id)
            repository.delete("missing")

            assertEquals(listOf(greeting), repository.all())
        }

    @Test
    fun duplicateCopiesAsAnUnpinnedUserTemplateWithTheGivenTitle() =
        runTest {
            val repository = repository(backgroundScope)

            val copy = repository.duplicate(greeting.id, "Say hello (copy)")

            assertEquals(greeting.copy(id = "copy-1", title = "Say hello (copy)", pinned = false, builtIn = false), copy)
            assertEquals(builtIns + copy!!, repository.all())
        }

    @Test
    fun duplicateOfAnUnknownIdReturnsNull() =
        runTest {
            val repository = repository(backgroundScope)

            assertNull(repository.duplicate("missing", "x"))
            assertEquals(builtIns, repository.all())
        }

    @Test
    fun pinAndUnpin() =
        runTest {
            val repository = repository(backgroundScope)

            repository.setPinned(menu.id, true)
            assertTrue(repository.all().first { it.id == menu.id }.pinned)

            repository.setPinned(menu.id, false)
            assertFalse(repository.all().first { it.id == menu.id }.pinned)
        }

    @Test
    fun aNewlyPinnedTemplateGoesToTheBottomOfPinned() =
        runTest {
            val repository = repository(backgroundScope)
            repository.add(mine)

            repository.setPinned(mine.id, true)
            repository.setPinned(menu.id, true)

            assertEquals(listOf(greeting.id, mine.id, menu.id), repository.pinnedIds())
        }

    @Test
    fun thePinnedOrderSurvivesAFreshStoreAndTheBuiltInReconciler() =
        runTest {
            val firstRun = Job()
            val first = repository(CoroutineScope(firstRun))
            first.setPinned(menu.id, true)
            first.setPinnedOrder(listOf(menu.id, greeting.id))
            firstRun.cancelAndJoin()

            assertEquals(listOf(menu.id, greeting.id), repository(backgroundScope).pinnedIds())
        }

    @Test
    fun unpinningAndPinningAgainPutsATemplateAtTheBottom() =
        runTest {
            val repository = repository(backgroundScope)
            repository.setPinned(menu.id, true)
            repository.setPinnedOrder(listOf(menu.id, greeting.id))

            repository.setPinned(menu.id, false)
            repository.setPinned(menu.id, true)

            assertEquals(listOf(greeting.id, menu.id), repository.pinnedIds())
        }

    @Test
    fun deletingAPinnedTemplateDropsItFromTheOrder() =
        runTest {
            val repository = repository(backgroundScope)
            repository.add(mine)
            repository.setPinned(mine.id, true)

            repository.delete(mine.id)
            repository.add(mine)
            repository.setPinned(mine.id, true)

            assertEquals(listOf(greeting.id, mine.id), repository.pinnedIds())
        }

    @Test
    fun setCategory() =
        runTest {
            val repository = repository(backgroundScope)

            repository.setCategory(menu.id, "Travel")

            assertEquals("Travel", repository.all().first { it.id == menu.id }.category)
        }

    @Test
    fun restoreBuiltInResetsAnEditedTemplate() =
        runTest {
            val repository = repository(backgroundScope)
            repository.update(greeting.copy(title = "Edited", body = "Changed", pinned = false))

            repository.restoreBuiltIn(greeting.id)

            assertEquals(builtIns, repository.all())
        }

    @Test
    fun restoreBuiltInBringsBackADeletedTemplate() =
        runTest {
            val repository = repository(backgroundScope)
            repository.delete(greeting.id)

            repository.restoreBuiltIn(greeting.id)

            assertEquals(listOf(menu, greeting), repository.all())
        }

    @Test
    fun restoreBuiltInIgnoresUserTemplates() =
        runTest {
            val repository = repository(backgroundScope)
            repository.add(mine)

            repository.restoreBuiltIn(mine.id)

            assertEquals(builtIns + mine, repository.all())
        }

    @Test
    fun deletingABuiltInHidesItAndCountsItAsHidden() =
        runTest {
            val repository = repository(backgroundScope)
            assertEquals(0, repository.hiddenBuiltInCount.first())

            repository.delete(greeting.id)

            assertEquals(listOf(menu), repository.all())
            assertEquals(1, repository.hiddenBuiltInCount.first())
        }

    @Test
    fun restoringHiddenBuiltInsBringsBackOnlyTheMissingOnesAndKeepsEdits() =
        runTest {
            val repository = repository(backgroundScope)
            val edited = menu.copy(title = "My menu", pinned = true)
            repository.update(edited)
            repository.delete(greeting.id)

            repository.restoreBuiltIns(includeEdited = false)

            assertEquals(listOf(edited, greeting), repository.all())
            assertEquals(0, repository.hiddenBuiltInCount.first())
        }

    @Test
    fun restoringWhenNothingIsHiddenChangesNothing() =
        runTest {
            val repository = repository(backgroundScope)

            repository.restoreBuiltIns(includeEdited = false)

            assertEquals(builtIns, repository.all())
        }

    @Test
    fun hiddenBuiltInsStayHiddenAcrossAFreshStore() =
        runTest {
            val firstRun = Job()
            repository(CoroutineScope(firstRun)).delete(greeting.id)
            firstRun.cancelAndJoin()

            assertEquals(1, repository(backgroundScope).hiddenBuiltInCount.first())
        }

    @Test
    fun editedBuiltInsAreCountedButPinningAndUserTemplatesAreNot() =
        runTest {
            val repository = repository(backgroundScope)
            assertEquals(0, repository.editedBuiltInCount.first())

            repository.setPinned(menu.id, !menu.pinned)
            repository.add(mine)
            assertEquals(0, repository.editedBuiltInCount.first())

            repository.update(greeting.copy(body = "Changed"))
            assertEquals(1, repository.editedBuiltInCount.first())
        }

    @Test
    fun restoringAllBuiltInsUndoesEditsAndBringsBackHiddenOnesButKeepsUserTemplates() =
        runTest {
            val repository = repository(backgroundScope)
            repository.update(menu.copy(title = "My menu"))
            repository.delete(greeting.id)
            repository.add(mine)

            repository.restoreBuiltIns(includeEdited = true)

            assertEquals(listOf(menu, mine, greeting), repository.all())
            assertEquals(0, repository.hiddenBuiltInCount.first())
            assertEquals(0, repository.editedBuiltInCount.first())
        }
}

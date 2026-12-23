package com.oneloneraven.deaftly.storage

import androidx.datastore.core.DataStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.core.settings.PersonalNames
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class FailingStore(
    var unreadable: Boolean = false,
    var full: Boolean = false,
) : DataStore<StoreDocument> {
    private val document = MutableStateFlow(StoreDocument.seeded(builtIns))

    override val data: Flow<StoreDocument> =
        flow {
            if (unreadable) throw IOException("read")
            emitAll(document)
        }

    override suspend fun updateData(transform: suspend (t: StoreDocument) -> StoreDocument): StoreDocument {
        if (full) throw IOException("No space left on device")
        return transform(document.value).also { document.value = it }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class StorageFailureTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val store = FailingStore()
    private val notices = StorageNotices()
    private val templates = DataStoreTemplateRepository(store, { builtIns }, notices)
    private val settings = DataStoreSettingsRepository(store, notices)

    @Test
    fun aTemplateThatCannotBeSavedIsReportedAndChangesNothing() =
        runTest {
            store.full = true

            assertFalse(templates.add(menu.copy(id = "mine")))
            assertFalse(templates.update(menu.copy(title = "Changed")))

            assertEquals(builtIns, templates.templates.first())
            assertEquals(listOf(StorageNotice.TemplateNotSaved), notices.waiting.value)
        }

    @Test
    fun anyOtherChangeThatCannotBeSavedIsReported() =
        runTest {
            store.full = true

            assertFalse(settings.updatePersonalNames { PersonalNames("Amara", "Okafor") })
            assertFalse(templates.setPinned(menu.id, true))

            assertEquals(listOf(StorageNotice.ChangeNotSaved), notices.waiting.value)
        }

    @Test
    fun changesTheUserDidNotMakeFailQuietly() =
        runTest {
            store.full = true

            assertFalse(settings.setFirstRunDone())
            assertFalse(store.refreshBuiltIns(builtIns))

            assertTrue(notices.waiting.value.isEmpty())
        }

    @Test
    fun aStoreThatCannotBeReadShowsTheOriginalsUntilItCan() =
        runTest {
            store.updateData { it.copy(templates = it.templates.take(1)) }
            store.unreadable = true
            val seen = mutableListOf<Int>()
            backgroundScope.launch { templates.templates.collect { seen += it.size } }
            assertTrue(settings.firstRunDone.first())
            advanceTimeBy(20_000)
            assertEquals(listOf(builtIns.size), seen)

            store.unreadable = false
            advanceTimeBy(20_000)

            assertEquals(listOf(builtIns.size, 1), seen)
        }

    @Test
    fun aDamagedStoreIsKeptBeforeItIsReplaced() =
        runTest {
            val damaged = byteArrayOf(0, -1, 127, 55, -80, 9)
            val file = folder.newFile("templates.json").apply { writeBytes(damaged) }
            val repository = DataStoreTemplateRepository(createTemplateStore(file, builtIns, backgroundScope), { builtIns })

            assertEquals(builtIns, repository.templates.first())

            assertContentEquals(damaged, File(folder.root, DAMAGED_STORE_FILE).readBytes())
        }

    @Test
    fun aDamagedStoreThatCannotBeKeptIsNotWrittenOver() =
        runTest {
            val file = folder.newFile("templates.json").apply { writeText("not a store") }
            File(folder.root, "$DAMAGED_STORE_FILE/in-the-way").mkdirs()
            val repository = DataStoreTemplateRepository(createTemplateStore(file, builtIns, backgroundScope), { builtIns })

            assertEquals(builtIns, repository.templates.first())
            assertFalse(repository.setPinned(menu.id, true))

            assertEquals("not a store", file.readText())
        }

    @Test
    fun eachNoticeWaitsUntilItIsDismissed() {
        notices.report(StorageNotice.StoreDamaged)
        notices.report(StorageNotice.ChangeNotSaved)
        notices.report(StorageNotice.ChangeNotSaved)

        notices.dismiss(StorageNotice.StoreDamaged)

        assertEquals(listOf(StorageNotice.ChangeNotSaved), notices.waiting.value)
    }
}

package com.oneloneraven.deaftly.storage

import com.oneloneraven.deaftly.core.template.Template
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class BuiltInUpgradeTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "templates.json") }
    private val extra = Template(id = "builtin-extra", title = "Extra", category = "Everyday", body = "Extra {name}", builtIn = true)

    private fun received(vararg shipped: Template) = shipped.associate { it.id to it.toDto().contentFingerprint() }

    private suspend fun writeStore(document: StoreDocument) {
        val out = ByteArrayOutputStream()
        TemplateStoreSerializer(document).writeTo(document, out)
        file.writeBytes(out.toByteArray())
    }

    private fun store(
        shipped: List<Template>,
        scope: CoroutineScope,
    ) = createTemplateStore(file, shipped, scope)

    private fun repository(
        shipped: List<Template>,
        scope: CoroutineScope,
    ) = DataStoreTemplateRepository(store(shipped, scope), { shipped })

    private fun document(
        templates: List<Template>,
        received: Map<String, String>,
    ) = StoreDocument(STORE_VERSION, templates.map(Template::toDto), SettingsDto(), received)

    @Test
    fun aNewBuiltInIsAddedToAnExistingStore() =
        runTest {
            writeStore(document(builtIns, received(*builtIns.toTypedArray())))

            val repository = repository(builtIns + extra, backgroundScope)

            assertEquals(builtIns + extra, repository.templates.first())
            assertEquals(0, repository.hiddenBuiltInCount.first())
        }

    @Test
    fun anUneditedBuiltInIsUpdatedAndKeepsItsPinnedState() =
        runTest {
            val unpinned = greeting.copy(pinned = false)
            writeStore(document(listOf(unpinned, menu), received(greeting, menu)))
            val reworded = greeting.copy(body = "Hello! I'm {name}. Please {how to reply}.")

            val repository = repository(listOf(reworded, menu), backgroundScope)

            assertEquals(listOf(reworded.copy(pinned = false), menu), repository.templates.first())
        }

    @Test
    fun anEditedBuiltInIsLeftAlone() =
        runTest {
            val edited = greeting.copy(title = "My hello")
            writeStore(document(listOf(edited, menu), received(greeting, menu)))
            val reworded = greeting.copy(body = "Hello! I'm {name}. Please {how to reply}.")

            val repository = repository(listOf(reworded, menu), backgroundScope)

            assertEquals(listOf(edited, menu), repository.templates.first())
        }

    @Test
    fun aDeletedBuiltInStaysDeletedEvenWhenItsShippedContentChanges() =
        runTest {
            writeStore(document(listOf(greeting), received(greeting, menu)))
            val reworded = menu.copy(body = "May I have {item}?")

            val repository = repository(listOf(greeting, reworded), backgroundScope)

            assertEquals(listOf(greeting), repository.templates.first())
            assertEquals(1, repository.hiddenBuiltInCount.first())
        }

    @Test
    fun aBuiltInThatWasNeverReceivedIsNotCountedAsHiddenAndRestoreLeavesItOut() =
        runTest {
            writeStore(document(builtIns, received(*builtIns.toTypedArray())))
            val shipped = builtIns + extra
            val firstRun = repository(shipped, backgroundScope)
            firstRun.delete(extra.id)

            assertEquals(1, firstRun.hiddenBuiltInCount.first())

            firstRun.restoreBuiltIns(includeEdited = false)

            assertEquals(shipped, firstRun.templates.first())
            assertEquals(0, firstRun.hiddenBuiltInCount.first())
        }

    @Test
    fun aStoreRestoredFromAnOlderReleaseGetsTheNewBuiltIns() =
        runTest {
            writeStore(document(builtIns, received(greeting)))

            val repository = repository(builtIns + extra, backgroundScope)

            assertEquals(builtIns + extra, repository.templates.first())
        }

    @Test
    fun reconcilingTwiceChangesNothingMore() {
        val shipped = builtIns + extra
        val once = document(builtIns, received(*builtIns.toTypedArray())).reconcileBuiltIns(shipped)

        assertEquals(once, once.reconcileBuiltIns(shipped))
        assertEquals(received(*shipped.toTypedArray()), once.builtInsReceived)
    }

    @Test
    fun aBuiltInRestoredAfterEditingIsUpdatedByALaterRelease() =
        runTest {
            val firstRun = Job()
            val first = repository(builtIns, CoroutineScope(firstRun))
            first.update(greeting.copy(title = "Edited"))
            first.restoreBuiltIn(greeting.id)
            firstRun.cancelAndJoin()
            val reworded = greeting.copy(body = "Hello! I'm {name}. Please {how to reply}.")

            val upgraded = repository(listOf(reworded, menu), backgroundScope)

            assertEquals(listOf(reworded, menu), upgraded.templates.first())
        }

    @Test
    fun aDeletedBuiltInRestoredIsUpdatedByALaterRelease() =
        runTest {
            val firstRun = Job()
            val first = repository(builtIns, CoroutineScope(firstRun))
            first.delete(greeting.id)
            first.restoreBuiltIns(includeEdited = false)
            firstRun.cancelAndJoin()
            val reworded = greeting.copy(body = "Hello! I'm {name}. Please {how to reply}.")

            val upgraded = repository(listOf(reworded, menu), backgroundScope)

            assertEquals(listOf(menu, reworded), upgraded.templates.first())
        }

    @Test
    fun aFreshStoreRecordsEveryShippedBuiltInAsReceived() {
        assertEquals(received(*builtIns.toTypedArray()), StoreDocument.seeded(builtIns).builtInsReceived)
    }
}

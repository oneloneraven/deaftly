package com.oneloneraven.deaftly.ui.conversation

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.chat.RichText
import com.oneloneraven.deaftly.ui.chat.FakeSavedChatStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class ChatKeeperTest {
    private val store = FakeSavedChatStore()

    private fun TestScope.keeper(savedState: SavedStateHandle = SavedStateHandle()) =
        ChatKeeper(store, savedState, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))

    private fun chat(vararg lines: String): Conversation =
        lines.fold(Conversation(Participant.defaultA(), Participant.defaultB())) { chat, line -> chat.append(RichText.spans(line)) }

    @Test
    fun persistDoesNothingUntilKept() =
        runTest {
            val keeper = keeper()

            keeper.persist(chat("Hello"))
            assertEquals(0, store.saves)
            assertNull(keeper.keptId.value)

            keeper.keep(chat("Hello"))
            assertEquals(1, store.saves)
            assertNotNull(keeper.keptId.value)
        }

    @Test
    fun theIdSurvivesRecreationFromSavedState() =
        runTest {
            val savedState = SavedStateHandle()
            val first = keeper(savedState)
            first.keep(chat("Hello"))
            val id = first.keptId.value

            val restored = keeper(savedState)
            restored.persist(chat("Hello", "Again"))

            assertEquals(id, restored.keptId.value)
            assertEquals(chat("Hello", "Again"), store.load(id!!)?.conversation)
        }

    @Test
    fun quickSuccessiveSavesEndWithTheLatest() =
        runTest {
            val keeper = keeper()
            keeper.keep(chat("One"))

            keeper.persist(chat("One", "Two"))
            keeper.persist(chat("One", "Two", "Three"))

            assertEquals(chat("One", "Two", "Three"), store.load(keeper.keptId.value!!)?.conversation)
        }

    @Test
    fun writesLandInTheOrderTheyWereMadeEvenWhenTheDispatcherReorders() =
        runTest {
            val dispatcher = ReversingDispatcher()
            val keeper = ChatKeeper(store, SavedStateHandle(), CoroutineScope(dispatcher))

            keeper.keep(chat("One"))
            keeper.persist(chat("One", "Two"))
            keeper.persist(chat("One", "Two", "Three"))
            dispatcher.flush()

            assertEquals(chat("One", "Two", "Three"), store.load(keeper.keptId.value!!)?.conversation)
        }

    @Test
    fun keepingTwiceBeforeTheFirstWriteFinishesMakesOneChat() =
        runTest {
            val keeper = ChatKeeper(store, SavedStateHandle(), CoroutineScope(StandardTestDispatcher(testScheduler)))

            val first = launch { keeper.keep(chat("Hello")) }
            val second = launch { keeper.keep(chat("Hello")) }
            joinAll(first, second)

            assertEquals(1, store.summaries.value.size)
        }

    @Test
    fun aFailedSaveDoesNotCrash() =
        runTest {
            val failures = mutableListOf<Throwable>()
            val scope =
                CoroutineScope(
                    UnconfinedTestDispatcher(testScheduler) + SupervisorJob() + CoroutineExceptionHandler { _, e -> failures += e },
                )
            val keeper = ChatKeeper(FakeSavedChatStore(failSaves = true), SavedStateHandle(), scope)

            keeper.persist(chat("Hello"))
            val kept = keeper.keep(chat("Hello"))

            assertFalse(kept)
            assertNull(keeper.keptId.value)
            assertEquals(emptyList(), failures)
            assertTrue(scope.isActive)
        }

    @Test
    fun openingAKeptChatMakesItKept() =
        runTest {
            val id = store.newId()
            store.save(id, chat("Hello"))
            val keeper = keeper()

            val opened = keeper.open(id)

            assertEquals(chat("Hello"), opened)
            assertEquals(id, keeper.keptId.value)
        }

    @Test
    fun openingAMissingChatLeavesItUnkept() =
        runTest {
            val keeper = keeper()

            assertNull(keeper.open(store.newId()))
            assertNull(keeper.keptId.value)
        }
}

private class ReversingDispatcher : CoroutineDispatcher() {
    private val queued = ArrayDeque<Runnable>()

    override fun dispatch(
        context: CoroutineContext,
        block: Runnable,
    ) {
        queued.addFirst(block)
    }

    fun flush() {
        while (queued.isNotEmpty()) queued.removeFirst().run()
    }
}

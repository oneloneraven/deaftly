package com.oneloneraven.deaftly.ui.conversation

import androidx.lifecycle.SavedStateHandle
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.storage.SavedChatStore
import com.oneloneraven.deaftly.storage.logKeptChatSaveFailure
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.cancellation.CancellationException

private const val KEPT_ID_KEY = "keptChatId"
private const val RESERVED_ID_KEY = "reservedChatId"

class ChatKeeper(
    private val store: SavedChatStore,
    private val savedState: SavedStateHandle,
    private val writeScope: CoroutineScope,
) {
    private val writes = Mutex()

    val keptId: StateFlow<String?> = savedState.getStateFlow(KEPT_ID_KEY, null)

    suspend fun keep(conversation: Conversation): Boolean {
        val id = keptId.value ?: reservedId()
        val saved = write(id, conversation).await()
        if (saved) savedState[KEPT_ID_KEY] = id
        return saved
    }

    fun persist(conversation: Conversation) {
        keptId.value?.let { write(it, conversation) }
    }

    suspend fun open(id: String): Conversation? = store.load(id)?.conversation?.also { savedState[KEPT_ID_KEY] = id }

    private fun reservedId(): String = savedState[RESERVED_ID_KEY] ?: store.newId().also { savedState[RESERVED_ID_KEY] = it }

    private fun write(
        id: String,
        conversation: Conversation,
    ): Deferred<Boolean> =
        writeScope.async(start = CoroutineStart.UNDISPATCHED) {
            writes.withLock {
                runCatching { store.save(id, conversation) }
                    .onFailure { if (it is CancellationException) throw it else logKeptChatSaveFailure(it) }
                    .isSuccess
            }
        }
}

package com.oneloneraven.deaftly.storage

import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.Draft
import com.oneloneraven.deaftly.core.chat.ParticipantId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

private const val WRITE_GAP_MILLIS = 500L
private const val RETRY_GAP_MILLIS = 5_000L

enum class ChatScreenKind { SideBySide, FaceToFace, Transcribe }

data class OpenChat(
    val conversation: Conversation,
    val drafts: Map<ParticipantId, Draft> = emptyMap(),
) {
    val isBlank: Boolean
        get() =
            conversation.messages.isEmpty() &&
                conversation.participantB.name == null &&
                drafts.values.all { it.composition.content.isBlank }
}

data class StoredChat(
    val id: String,
    val screen: ChatScreenKind,
    val startedAt: Long,
    val changedAt: Long,
    val content: OpenChat,
    val recovered: Boolean = false,
)

/** The one conversation that hasn't been ended yet, kept in an encrypted file so it survives the app closing. */
class OpenChats(
    private val files: OpenChatFiles,
    scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val current = MutableStateFlow<StoredChat?>(null)
    private val ready = MutableStateFlow(false)
    private val lostOne = MutableStateFlow(false)
    private var owner: OpenChatSession? = null

    val unfinished: StateFlow<StoredChat?> = current.asStateFlow()
    val loaded: StateFlow<Boolean> = ready.asStateFlow()
    val lost: StateFlow<Boolean> = lostOne.asStateFlow()

    init {
        scope.launch {
            val found = runCatching { files.load() }.onFailure(::logOpenChatFailure).getOrDefault(LoadedChat())
            current.value = found.chat
            lostOne.value = found.lostOne
            ready.value = true
            keepWritten(found.chat?.id)
        }
    }

    fun session(screen: ChatScreenKind) = OpenChatSession(this, screen)

    fun discard() {
        owner?.ended = true
        owner = null
        current.value = null
    }

    fun acknowledgeLost() {
        lostOne.value = false
    }

    internal fun resume(session: OpenChatSession): OpenChat? {
        val chat = current.value?.takeIf { it.screen == session.screen } ?: return null
        owner = session
        current.value = chat.copy(recovered = false)
        return chat.content
    }

    internal fun update(
        session: OpenChatSession,
        content: OpenChat,
    ) {
        if (session.ended || (current.value != null && owner !== session)) return
        owner = session
        put(session.screen, content)
    }

    internal fun handOver(
        session: OpenChatSession,
        content: OpenChat,
    ) {
        update(session, content)
        if (owner !== session) return
        session.ended = true
        owner = null
        put(ChatScreenKind.SideBySide, content)
    }

    internal fun end(session: OpenChatSession) {
        session.ended = true
        if (owner === session) discard()
    }

    private fun put(
        screen: ChatScreenKind,
        content: OpenChat,
    ) {
        val now = clock()
        val chat = current.value ?: StoredChat(UUID.randomUUID().toString(), screen, startedAt = now, changedAt = now, content)
        current.value = if (content.isBlank) null else chat.copy(screen = screen, changedAt = now, content = content)
    }

    private fun saved(chat: StoredChat) = runCatching { files.save(chat) }.onFailure(::logOpenChatFailure).isSuccess

    private suspend fun keepWritten(loadedId: String?) {
        var onDisk = loadedId
        current.collect { chat ->
            onDisk?.takeIf { it != chat?.id }?.let { id ->
                runCatching { files.delete(id) }.onFailure(::logOpenChatFailure)
                onDisk = null
            }
            if (chat == null) return@collect
            onDisk = chat.id
            while (current.value === chat && !saved(chat)) {
                withTimeoutOrNull(RETRY_GAP_MILLIS) { current.first { it !== chat } }
            }
            withTimeoutOrNull(WRITE_GAP_MILLIS) { current.first { it?.id != chat.id } }
        }
    }
}

/** One screen's hold on the open conversation. Once it ends, anything that screen still sends is ignored. */
class OpenChatSession internal constructor(
    private val chats: OpenChats,
    internal val screen: ChatScreenKind,
) {
    internal var ended = false

    fun resume(): OpenChat? = chats.resume(this)

    fun update(content: OpenChat) = chats.update(this, content)

    fun continueSideBySide(content: OpenChat) = chats.handOver(this, content)

    fun end() = chats.end(this)
}

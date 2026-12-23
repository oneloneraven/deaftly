package com.oneloneraven.deaftly.ui.chat

import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.Draft
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.storage.ChatScreenKind
import com.oneloneraven.deaftly.storage.LoadedChat
import com.oneloneraven.deaftly.storage.OpenChat
import com.oneloneraven.deaftly.storage.OpenChatFiles
import com.oneloneraven.deaftly.storage.OpenChats
import com.oneloneraven.deaftly.storage.StoredChat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.io.IOException
import java.util.UUID

class FakeOpenChatFiles(
    var stored: StoredChat? = null,
    private val lostOne: Boolean = false,
    var failSaves: Boolean = false,
) : OpenChatFiles {
    val deleted = mutableListOf<String>()

    override fun load() = LoadedChat(stored?.copy(recovered = true), lostOne)

    override fun save(chat: StoredChat) {
        if (failSaves) throw IOException("No space left")
        stored = chat
    }

    override fun delete(id: String) {
        deleted += id
        if (stored?.id == id) stored = null
    }
}

fun storedChat(
    conversation: Conversation,
    drafts: Map<ParticipantId, Draft> = emptyMap(),
    screen: ChatScreenKind = ChatScreenKind.SideBySide,
    startedAt: Long = 0,
    changedAt: Long = 0,
) = StoredChat(UUID.randomUUID().toString(), screen, startedAt, changedAt, OpenChat(conversation, drafts))

fun openChats(
    conversation: Conversation? = null,
    drafts: Map<ParticipantId, Draft> = emptyMap(),
) = OpenChats(FakeOpenChatFiles(conversation?.let { storedChat(it, drafts) }), CoroutineScope(Dispatchers.Unconfined))

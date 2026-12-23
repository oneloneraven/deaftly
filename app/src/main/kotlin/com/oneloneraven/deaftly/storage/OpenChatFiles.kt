package com.oneloneraven.deaftly.storage

import android.util.AtomicFile
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

private const val SUFFIX = ".chat"
private val json = Json { ignoreUnknownKeys = true }

@Serializable
private data class StoredChatDto(
    val version: Int,
    val screen: ChatScreenDto,
    val startedAt: Long,
    val changedAt: Long,
    val conversation: ConversationDto,
    val drafts: Map<ChatSideDto, ChatDraftDto>,
)

internal fun encode(chat: StoredChat): ByteArray =
    json
        .encodeToString(
            StoredChatDto.serializer(),
            StoredChatDto(
                CHAT_FORMAT_VERSION,
                chat.screen.toDto(),
                chat.startedAt,
                chat.changedAt,
                chat.content.conversation.toDto(),
                chat.content.drafts.entries
                    .associate { (owner, draft) -> owner.toSideDto() to draft.toDto() },
            ),
        ).toByteArray()

internal fun decodeStoredChat(
    id: String,
    bytes: ByteArray,
): StoredChat? =
    runCatching {
        val dto = json.decodeFromString(StoredChatDto.serializer(), bytes.decodeToString())
        requireKnownChatVersion(dto.version)
        val drafts = dto.drafts.mapNotNull { (owner, draft) -> runCatching { owner.domain to draft.toDomain() }.getOrNull() }.toMap()
        StoredChat(id, dto.screen.domain, dto.startedAt, dto.changedAt, OpenChat(dto.conversation.toDomain(), drafts), recovered = true)
    }.getOrNull()

data class LoadedChat(
    val chat: StoredChat? = null,
    val lostOne: Boolean = false,
)

interface OpenChatFiles {
    fun load(): LoadedChat

    fun save(chat: StoredChat)

    fun delete(id: String)
}

class EncryptedOpenChatFiles(
    private val dir: File,
    private val cipher: ChatCipher,
) : OpenChatFiles {
    override fun load(): LoadedChat {
        // AtomicFile leaves its own suffixes behind when a write is cut short, so go by the name before them.
        val ids =
            filesInDir()
                .sortedByDescending { it.lastModified() }
                .map { it.name.substringBefore('.') }
                .filter(::isSavedChatId)
                .distinct()
        runCatching { cipher.forgetAllExcept(ids.toSet()) }.onFailure(::logOpenChatFailure)
        var lostOne = false
        for (id in ids) {
            when (val found = read(id)) {
                is Found.Readable -> {
                    return LoadedChat(found.chat, lostOne)
                }

                Found.Lost -> {
                    lostOne = true
                    delete(id)
                }

                Found.NeverWritten -> {
                    delete(id)
                }

                is Found.NotNow -> {
                    logOpenChatFailure(found.failure)
                }
            }
        }
        return LoadedChat(lostOne = lostOne)
    }

    override fun save(chat: StoredChat) {
        val sealed = cipher.seal(chat.id, encode(chat))
        dir.mkdirs()
        val file = file(chat.id)
        val stream = file.startWrite()
        try {
            stream.write(sealed)
            file.finishWrite(stream)
        } catch (e: IOException) {
            file.failWrite(stream)
            throw e
        }
    }

    override fun delete(id: String) {
        file(id).delete()
        runCatching { cipher.forget(id) }.onFailure(::logOpenChatFailure)
    }

    private fun filesInDir(): Array<File> =
        if (dir.exists()) dir.listFiles() ?: throw IOException("Open chat folder can't be listed") else emptyArray()

    private fun file(id: String) = AtomicFile(File(dir, id + SUFFIX))

    private fun read(id: String): Found =
        runCatching { cipher.open(id, file(id).readFully())?.let { decodeStoredChat(id, it) } }
            .fold(
                onSuccess = { if (it == null) Found.Lost else Found.Readable(it) },
                onFailure = { if (it is FileNotFoundException) Found.NeverWritten else Found.NotNow(it) },
            )

    private sealed interface Found {
        data class Readable(
            val chat: StoredChat,
        ) : Found

        data object Lost : Found

        data object NeverWritten : Found

        data class NotNow(
            val failure: Throwable,
        ) : Found
    }
}

package com.oneloneraven.deaftly.storage

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.core.chat.Composition
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.Draft
import com.oneloneraven.deaftly.core.chat.FormattedText
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.chat.RichText
import com.oneloneraven.deaftly.core.chat.SpanStyle
import com.oneloneraven.deaftly.core.chat.StyleRange
import com.oneloneraven.deaftly.ui.chat.storedChat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException
import java.security.KeyStoreException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class InMemoryKeysCipher : ChatCipher {
    val keys = mutableMapOf<String, SecretKey>()
    var unavailable = false

    override fun seal(
        id: String,
        plain: ByteArray,
    ) = sealWith(keys.getOrPut(id) { KeyGenerator.getInstance("AES").apply { init(256) }.generateKey() }, id, plain)

    override fun open(
        id: String,
        sealed: ByteArray,
    ): ByteArray? {
        if (unavailable) throw KeyStoreException("Keystore busy")
        return keys[id]?.let { openWith(it, id, sealed) }
    }

    override fun forget(id: String) {
        keys.remove(id)
    }

    override fun forgetAllExcept(ids: Set<String>) {
        keys.keys.retainAll(ids)
    }
}

@RunWith(AndroidJUnit4::class)
class EncryptedOpenChatFilesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val dir get() = File(folder.root, "open-chat")
    private val cipher = InMemoryKeysCipher()
    private val files get() = EncryptedOpenChatFiles(dir, cipher)

    private val secret = "The results are back"
    private val chat =
        storedChat(
            Conversation(Participant.defaultA(), Participant.defaultB("Kwame")).append(RichText.spans(secret)),
            mapOf(
                ParticipantId.A to Draft(Composition(FormattedText("When can", listOf(StyleRange(0, 4, SpanStyle.Bold))))),
                ParticipantId.B to Draft(),
            ),
            ChatScreenKind.Transcribe,
            startedAt = 1_000L,
            changedAt = 2_000L,
        )

    private fun onlyFile() = dir.listFiles().orEmpty().single()

    @Test
    fun anUnfinishedChatComesBackWhole() {
        files.save(chat)

        assertEquals(LoadedChat(chat.copy(recovered = true)), files.load())
    }

    @Test
    fun nothingReadableReachesTheFile() {
        files.save(chat)

        val written = onlyFile().readBytes().toString(Charsets.ISO_8859_1)

        listOf("results", "Kwame", "When", "conversation").forEach { assertFalse(it in written, it) }
    }

    @Test
    fun theSameChatNeverLooksTheSameTwice() {
        files.save(chat)
        val first = onlyFile().readBytes()
        files.save(chat)

        assertFalse(first.contentEquals(onlyFile().readBytes()))
    }

    @Test
    fun deletingRemovesTheFileAndItsKey() {
        files.save(chat)

        files.delete(chat.id)

        assertTrue(dir.listFiles().orEmpty().isEmpty())
        assertTrue(cipher.keys.isEmpty())
        assertEquals(LoadedChat(), files.load())
    }

    @Test
    fun aChatWhoseKeyIsGoneIsReportedLostOnceAndRemoved() {
        files.save(chat)
        cipher.keys.clear()

        assertEquals(LoadedChat(lostOne = true), files.load())
        assertEquals(LoadedChat(), files.load())
    }

    @Test
    fun aDamagedFileIsReportedLost() {
        files.save(chat)
        onlyFile().run { writeBytes(readBytes().also { it[it.lastIndex] = (it.last() + 1).toByte() }) }

        assertEquals(LoadedChat(lostOne = true), files.load())
    }

    @Test
    fun aFileCutShortIsReportedLost() {
        files.save(chat)
        onlyFile().writeBytes(byteArrayOf(12, 1, 2))

        assertEquals(LoadedChat(lostOne = true), files.load())
    }

    @Test
    fun aChatMovedUnderAnotherIdCannotBeRead() {
        val sealed = cipher.seal(chat.id, "text".toByteArray())
        cipher.keys["other"] = cipher.keys.getValue(chat.id)

        assertContentEquals("text".toByteArray(), cipher.open(chat.id, sealed))
        assertNull(cipher.open("other", sealed))
    }

    @Test
    fun aChatThatCannotBeReadJustNowIsLeftForNextTime() {
        files.save(chat)
        cipher.unavailable = true
        assertEquals(LoadedChat(), files.load())

        cipher.unavailable = false

        assertEquals(chat.copy(recovered = true), files.load().chat)
    }

    @Test
    fun keysWithoutAFileAreForgotten() {
        cipher.seal("0f8fad5b-d9cb-469f-a165-70867728950e", byteArrayOf(1))

        files.load()

        assertTrue(cipher.keys.isEmpty())
    }

    @Test
    fun aFolderThatCannotBeListedCostsNoChatItsKey() {
        files.save(chat)
        val unlistable =
            object : File(dir.path) {
                override fun listFiles(): Array<File>? = null
            }

        assertFailsWith<IOException> { EncryptedOpenChatFiles(unlistable, cipher).load() }

        assertEquals(chat.copy(recovered = true), files.load().chat)
    }
}

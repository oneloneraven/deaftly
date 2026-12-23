package com.oneloneraven.deaftly

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.storage.KeystoreChatCipher
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID
import kotlin.random.Random

private const val LONG_CHAT_BYTES = 1_500_000

@RunWith(AndroidJUnit4::class)
class KeystoreChatCipherTest {
    private val id = UUID.randomUUID().toString()
    private val cipher = KeystoreChatCipher()

    @After
    fun tearDown() = cipher.forget(id)

    @Test
    fun aChatLongerThanSavedStateAllowsOpensAgainWithANewCipher() {
        val plain = Random(1).nextBytes(LONG_CHAT_BYTES)

        val sealed = cipher.seal(id, plain)

        assertArrayEquals(plain, KeystoreChatCipher().open(id, sealed))
    }

    @Test
    fun aForgottenChatCanNeverBeOpened() {
        val sealed = cipher.seal(id, "Hello".toByteArray())

        cipher.forget(id)

        assertNull(cipher.open(id, sealed))
    }

    @Test
    fun aChangedChatDoesNotOpen() {
        val sealed = cipher.seal(id, "Hello".toByteArray())
        sealed[sealed.lastIndex] = (sealed.last() + 1).toByte()

        assertNull(cipher.open(id, sealed))
    }

    @Test
    fun onlyKeysStillInUseSurviveATidy() {
        val other = UUID.randomUUID().toString()
        val sealed = cipher.seal(id, "Hello".toByteArray())
        val otherSealed = cipher.seal(other, "Hello".toByteArray())

        cipher.forgetAllExcept(setOf(id))

        assertArrayEquals("Hello".toByteArray(), cipher.open(id, sealed))
        assertNull(cipher.open(other, otherSealed))
    }
}

package com.oneloneraven.deaftly.storage

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val PROVIDER = "AndroidKeyStore"
private const val ALIAS_PREFIX = "open-chat-"
private const val TRANSFORMATION = "AES/GCM/NoPadding"
private const val KEY_BITS = 256
private const val TAG_BITS = 128

/** Encrypts each chat with a key of its own. [open] returns null only when the chat can never be read again. */
interface ChatCipher {
    fun seal(
        id: String,
        plain: ByteArray,
    ): ByteArray

    fun open(
        id: String,
        sealed: ByteArray,
    ): ByteArray?

    fun forget(id: String)

    fun forgetAllExcept(ids: Set<String>)
}

class KeystoreChatCipher : ChatCipher {
    private val keys by lazy { KeyStore.getInstance(PROVIDER).apply { load(null) } }

    override fun seal(
        id: String,
        plain: ByteArray,
    ): ByteArray = sealWith(key(id) ?: newKey(id), id, plain)

    override fun open(
        id: String,
        sealed: ByteArray,
    ): ByteArray? {
        val key = key(id) ?: return null
        return try {
            openWith(key, id, sealed)
        } catch (_: KeyPermanentlyInvalidatedException) {
            null
        }
    }

    override fun forget(id: String) = keys.deleteEntry(ALIAS_PREFIX + id)

    override fun forgetAllExcept(ids: Set<String>) {
        val kept = ids.map { ALIAS_PREFIX + it }
        keys
            .aliases()
            .toList()
            .filter { it.startsWith(ALIAS_PREFIX) && it !in kept }
            .forEach(keys::deleteEntry)
    }

    private fun key(id: String): SecretKey? = keys.getKey(ALIAS_PREFIX + id, null) as SecretKey?

    private fun newKey(id: String): SecretKey {
        val spec =
            KeyGenParameterSpec
                .Builder(ALIAS_PREFIX + id, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_BITS)
                .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).apply { init(spec) }.generateKey()
    }
}

internal fun sealWith(
    key: SecretKey,
    id: String,
    plain: ByteArray,
): ByteArray {
    val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key) }
    cipher.updateAAD(id.toByteArray())
    val sealed = cipher.doFinal(plain)
    return byteArrayOf(cipher.iv.size.toByte()) + cipher.iv + sealed
}

internal fun openWith(
    key: SecretKey,
    id: String,
    sealed: ByteArray,
): ByteArray? {
    val nonceSize = sealed.firstOrNull()?.toInt() ?: 0
    val start = 1 + nonceSize
    if (nonceSize <= 0 || sealed.size < start + TAG_BITS / Byte.SIZE_BITS) return null
    val cipher = Cipher.getInstance(TRANSFORMATION)
    return try {
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, sealed, 1, nonceSize))
        cipher.updateAAD(id.toByteArray())
        cipher.doFinal(sealed, start, sealed.size - start)
    } catch (_: AEADBadTagException) {
        null
    }
}

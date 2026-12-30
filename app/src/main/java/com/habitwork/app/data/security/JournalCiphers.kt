package com.habitwork.app.data.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.habitwork.app.domain.journal.JournalCipher
import com.habitwork.app.domain.journal.JournalCipherException
import com.habitwork.app.domain.journal.JournalCipherFormat
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * AES-256-GCM field cipher. Production supplies a key from the Android
 * Keystore; tests supply an in-memory key.
 */
class AesGcmJournalCipher(
    private val keyProvider: () -> SecretKey,
) : JournalCipher {

    override fun encrypt(plaintext: String): String {
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, keyProvider())
            val iv = cipher.iv
            val body = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            JournalCipherFormat.encode(iv, body)
        } catch (e: Exception) {
            throw JournalCipherException("Cannot encrypt journal text", e)
        }
    }

    override fun decrypt(stored: String): String {
        if (!JournalCipherFormat.isEncrypted(stored)) return stored
        return try {
            val (iv, body) = JournalCipherFormat.decode(stored)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, keyProvider(), GCMParameterSpec(TAG_BITS, iv))
            String(cipher.doFinal(body), Charsets.UTF_8)
        } catch (e: JournalCipherException) {
            throw e
        } catch (e: Exception) {
            throw JournalCipherException("Cannot decrypt journal text", e)
        }
    }

    override fun isEncrypted(stored: String): Boolean = JournalCipherFormat.isEncrypted(stored)

    private companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_BITS = 128
    }
}

/**
 * Journal field cipher backed by an AES-256-GCM key in the Android Keystore.
 * The key is device-bound and never leaves the phone. If the key is lost or
 * the phone changes, encrypted rows cannot be decrypted.
 */
class KeystoreJournalCipher(
    private val alias: String = DEFAULT_ALIAS,
) : JournalCipher {

    private val delegate = AesGcmJournalCipher { getOrCreateKey() }

    override fun encrypt(plaintext: String): String = delegate.encrypt(plaintext)

    override fun decrypt(stored: String): String = delegate.decrypt(stored)

    override fun isEncrypted(stored: String): Boolean = delegate.isEncrypted(stored)

    private fun getOrCreateKey(): SecretKey = synchronized(LOCK) {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(alias, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return@synchronized existing.secretKey
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        generator.generateKey()
    }

    companion object {
        const val DEFAULT_ALIAS = "habitwork_journal_aes_v1"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private val LOCK = Any()
    }
}

package com.habitwork.app.domain.journal

import java.util.Base64

/**
 * Encrypts and decrypts journal text fields at rest.
 * Values without the [JournalCipherFormat.PREFIX] prefix are treated as old
 * plain text rows and returned unchanged on decrypt.
 */
interface JournalCipher {
    fun encrypt(plaintext: String): String
    fun decrypt(stored: String): String
    fun isEncrypted(stored: String): Boolean
}

class JournalCipherException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Encrypted value layout: `enc:v1:<base64 iv>:<base64 ciphertext>`. */
object JournalCipherFormat {
    const val PREFIX = "enc:v1:"

    fun isEncrypted(stored: String): Boolean = stored.startsWith(PREFIX)

    fun encode(iv: ByteArray, ciphertext: ByteArray): String {
        require(iv.isNotEmpty()) { "IV must not be empty" }
        require(ciphertext.isNotEmpty()) { "Ciphertext must not be empty" }
        val encoder = Base64.getEncoder()
        return PREFIX + encoder.encodeToString(iv) + ":" + encoder.encodeToString(ciphertext)
    }

    /** Returns the IV and ciphertext bytes of an encrypted value. */
    fun decode(stored: String): Pair<ByteArray, ByteArray> {
        if (!isEncrypted(stored)) {
            throw JournalCipherException("Value has no encryption prefix")
        }
        val payload = stored.removePrefix(PREFIX)
        val split = payload.indexOf(':')
        if (split <= 0 || split == payload.length - 1) {
            throw JournalCipherException("Encrypted value is malformed")
        }
        val decoder = Base64.getDecoder()
        val iv = try {
            decoder.decode(payload.substring(0, split))
        } catch (e: IllegalArgumentException) {
            throw JournalCipherException("Encrypted value has an invalid IV", e)
        }
        val ciphertext = try {
            decoder.decode(payload.substring(split + 1))
        } catch (e: IllegalArgumentException) {
            throw JournalCipherException("Encrypted value has an invalid ciphertext", e)
        }
        if (iv.isEmpty() || ciphertext.isEmpty()) {
            throw JournalCipherException("Encrypted value is malformed")
        }
        return iv to ciphertext
    }
}

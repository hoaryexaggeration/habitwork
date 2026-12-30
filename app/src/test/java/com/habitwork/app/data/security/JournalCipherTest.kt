package com.habitwork.app.data.security

import com.habitwork.app.domain.journal.JournalCipherException
import com.habitwork.app.domain.journal.JournalCipherFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.spec.SecretKeySpec

class JournalCipherTest {

    private fun cipher(keyByte: Int = 1): AesGcmJournalCipher {
        val key = SecretKeySpec(ByteArray(32) { (keyByte + it).toByte() }, "AES")
        return AesGcmJournalCipher { key }
    }

    @Test
    fun roundTripKeepsTextAndPrefix() {
        val cipher = cipher()
        val title = "Morning notes — 日本語"
        val body = "Line one\nLine two\nEmoji 😀 and symbols 100% _x_ \\"

        val encryptedTitle = cipher.encrypt(title)
        val encryptedBody = cipher.encrypt(body)

        assertTrue(JournalCipherFormat.isEncrypted(encryptedTitle))
        assertTrue(JournalCipherFormat.isEncrypted(encryptedBody))
        assertFalse(encryptedTitle.contains("Morning"))
        assertFalse(encryptedBody.contains("Line one"))
        assertEquals(title, cipher.decrypt(encryptedTitle))
        assertEquals(body, cipher.decrypt(encryptedBody))
    }

    @Test
    fun encryptsEmptyTitleToo() {
        val cipher = cipher()
        val encrypted = cipher.encrypt("")
        assertTrue(JournalCipherFormat.isEncrypted(encrypted))
        assertEquals("", cipher.decrypt(encrypted))
    }

    @Test
    fun eachEncryptUsesFreshIv() {
        val cipher = cipher()
        val first = cipher.encrypt("same text")
        val second = cipher.encrypt("same text")
        assertNotEquals(first, second)
        assertEquals("same text", cipher.decrypt(first))
        assertEquals("same text", cipher.decrypt(second))
    }

    @Test
    fun oldPlainTextPassesThroughDecrypt() {
        val cipher = cipher()
        assertFalse(cipher.isEncrypted("plain journal text"))
        assertEquals("plain journal text", cipher.decrypt("plain journal text"))
    }

    @Test
    fun wrongKeyCannotDecrypt() {
        val encrypted = cipher(1).encrypt("private")
        assertThrows(JournalCipherException::class.java) {
            cipher(2).decrypt(encrypted)
        }
    }

    @Test
    fun tamperedCiphertextFails() {
        val cipher = cipher()
        val encrypted = cipher.encrypt("private")
        val payload = encrypted.removePrefix(JournalCipherFormat.PREFIX)
        val split = payload.indexOf(':')
        val body = payload.substring(split + 1)
        val flipped = body.toCharArray().also { chars ->
            val index = chars.size / 2
            chars[index] = if (chars[index] == 'A') 'B' else 'A'
        }.concatToString()
        val tampered = JournalCipherFormat.PREFIX + payload.substring(0, split) + ":" + flipped
        assertThrows(JournalCipherException::class.java) {
            cipher.decrypt(tampered)
        }
    }

    @Test
    fun malformedValuesAreRejected() {
        val cipher = cipher()
        assertThrows(JournalCipherException::class.java) {
            cipher.decrypt(JournalCipherFormat.PREFIX)
        }
        assertThrows(JournalCipherException::class.java) {
            cipher.decrypt(JournalCipherFormat.PREFIX + "only-one-part")
        }
        assertThrows(JournalCipherException::class.java) {
            cipher.decrypt(JournalCipherFormat.PREFIX + "!!!!:!!!!")
        }
        assertThrows(JournalCipherException::class.java) {
            JournalCipherFormat.decode("not encrypted")
        }
    }
}

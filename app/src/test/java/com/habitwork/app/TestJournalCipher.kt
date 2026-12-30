package com.habitwork.app

import com.habitwork.app.data.security.AesGcmJournalCipher
import com.habitwork.app.domain.journal.JournalCipher
import javax.crypto.spec.SecretKeySpec

/** Test cipher with a fixed AES-256 key; same AES-GCM format as production. */
object TestJournalCipher {
    fun create(): JournalCipher {
        val key = SecretKeySpec(ByteArray(32) { it.toByte() }, "AES")
        return AesGcmJournalCipher { key }
    }
}

package com.habitwork.app.domain.journal

import com.habitwork.app.data.db.JournalEntryEntity
import com.habitwork.app.data.db.ReviewTemplateEntity

/**
 * Decrypts title and body on read. Old plain text rows pass through unchanged.
 * A row that cannot be decrypted shows an empty title and a clear note.
 */
fun JournalEntryEntity.toDomain(cipher: JournalCipher): JournalEntry {
    val plainTitle = try {
        cipher.decrypt(title)
    } catch (_: JournalCipherException) {
        ""
    }
    val plainBody = try {
        cipher.decrypt(body)
    } catch (_: JournalCipherException) {
        JournalPrivacy.UNDECRYPTABLE_NOTE
    }
    return JournalEntry(
        id = id,
        dayKey = dayKey,
        title = plainTitle,
        body = plainBody,
        createdAtEpochMillis = createdAtEpochMillis,
        updatedAtEpochMillis = updatedAtEpochMillis,
        timezoneId = timezoneId,
    )
}

/** Encrypts title and body before a row is written to the database. */
fun JournalEntry.toEntity(cipher: JournalCipher): JournalEntryEntity = JournalEntryEntity(
    id = id,
    dayKey = dayKey,
    title = cipher.encrypt(title),
    body = cipher.encrypt(body),
    createdAtEpochMillis = createdAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis,
    timezoneId = timezoneId,
)

fun ReviewTemplateEntity.toDomain(): ReviewTemplate = ReviewTemplate(
    id = id,
    name = name,
    prompts = ReviewTemplateCodec.decode(prompts),
    createdAtEpochMillis = createdAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis,
)

fun ReviewTemplate.toEntity(): ReviewTemplateEntity = ReviewTemplateEntity(
    id = id,
    name = name,
    prompts = ReviewTemplateCodec.encode(prompts),
    createdAtEpochMillis = createdAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis,
)

object ReviewTemplateCodec {
    fun encode(prompts: List<String>): String = prompts.joinToString("\n")

    fun decode(raw: String): List<String> = raw
        .split('\n')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
}

/** Builds a safe SQLite LIKE pattern with escaped wildcard characters. */
object SearchPattern {
    fun like(query: String): String {
        val escaped = query
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")
        return "%$escaped%"
    }
}

package com.habitwork.app.domain.journal

import com.habitwork.app.data.db.JournalEntryEntity
import com.habitwork.app.data.db.ReviewTemplateEntity

fun JournalEntryEntity.toDomain(): JournalEntry = JournalEntry(
    id = id,
    dayKey = dayKey,
    title = title,
    body = body,
    createdAtEpochMillis = createdAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis,
    timezoneId = timezoneId,
)

fun JournalEntry.toEntity(): JournalEntryEntity = JournalEntryEntity(
    id = id,
    dayKey = dayKey,
    title = title,
    body = body,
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

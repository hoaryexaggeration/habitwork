package com.habitwork.app.domain.journal

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Thrown when an export file cannot be read as a HabitWork journal export. */
class JournalExportFormatException(message: String) : IllegalArgumentException(message)

/** One day review row in an export file. */
data class JournalExportReview(
    val dayKey: String,
    val mood: Int?,
    val completedAt: LocalDateTime?,
)

/** Decoded journal export content. */
data class JournalExport(
    val schemaVersion: Int,
    val exportedAtEpochMillis: Long,
    val appVersion: String?,
    val entries: List<JournalEntry>,
    val reviews: List<JournalExportReview>,
)

@Serializable
private data class JournalExportFileDto(
    val schemaVersion: Int,
    val exportedAtEpochMillis: Long,
    val appVersion: String? = null,
    val entries: List<JournalExportEntryDto> = emptyList(),
    val reviews: List<JournalExportReviewDto> = emptyList(),
)

@Serializable
private data class JournalExportEntryDto(
    val id: Long,
    val dayKey: String,
    val title: String = "",
    val body: String,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
    val timezoneId: String,
)

@Serializable
private data class JournalExportReviewDto(
    val dayKey: String,
    val mood: Int? = null,
    val completedAt: String? = null,
)

/**
 * Plain JSON export of journal entries and day reviews.
 * The file is NOT encrypted. The UI must warn the user before export.
 */
object JournalExportSerializer {
    const val SCHEMA_VERSION = 1
    const val MAX_BYTES = 5 * 1024 * 1024

    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        explicitNulls = false
        ignoreUnknownKeys = false
    }

    /** Suggested file name for an export on [dayKey]. */
    fun fileName(dayKey: String): String = "habitwork-journal-$dayKey.json"

    fun encode(
        entries: List<JournalEntry>,
        reviews: List<JournalExportReview>,
        exportedAtEpochMillis: Long,
        appVersion: String? = null,
    ): ByteArray {
        val dto = JournalExportFileDto(
            schemaVersion = SCHEMA_VERSION,
            exportedAtEpochMillis = exportedAtEpochMillis,
            appVersion = appVersion,
            entries = entries
                .sortedWith(compareBy({ it.dayKey }, { it.createdAtEpochMillis }, { it.id }))
                .map { entry ->
                    JournalExportEntryDto(
                        id = entry.id,
                        dayKey = entry.dayKey,
                        title = entry.title,
                        body = entry.body,
                        createdAtEpochMillis = entry.createdAtEpochMillis,
                        updatedAtEpochMillis = entry.updatedAtEpochMillis,
                        timezoneId = entry.timezoneId,
                    )
                },
            reviews = reviews
                .sortedBy { it.dayKey }
                .map { review ->
                    JournalExportReviewDto(
                        dayKey = review.dayKey,
                        mood = review.mood,
                        completedAt = review.completedAt?.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                    )
                },
        )
        return json.encodeToString(dto).toByteArray(Charsets.UTF_8)
    }

    fun decode(raw: ByteArray): JournalExport {
        if (raw.size > MAX_BYTES) throw damaged("This export file is too large.")
        val dto = try {
            json.decodeFromString<JournalExportFileDto>(raw.toString(Charsets.UTF_8))
        } catch (_: Throwable) {
            throw damaged()
        }
        if (dto.schemaVersion > SCHEMA_VERSION) {
            throw JournalExportFormatException("This export file needs a newer version of HabitWork.")
        }
        if (dto.schemaVersion != SCHEMA_VERSION) throw damaged()
        val entries = dto.entries.map { entry ->
            if (entry.dayKey.isBlank() || entry.body.isBlank() || entry.timezoneId.isBlank()) throw damaged()
            try {
                JournalEntry(
                    id = entry.id,
                    dayKey = entry.dayKey,
                    title = entry.title,
                    body = entry.body,
                    createdAtEpochMillis = entry.createdAtEpochMillis,
                    updatedAtEpochMillis = entry.updatedAtEpochMillis,
                    timezoneId = entry.timezoneId,
                )
            } catch (_: IllegalArgumentException) {
                throw damaged()
            }
        }
        val reviews = dto.reviews.map { review ->
            if (review.dayKey.isBlank()) throw damaged()
            val completedAt = review.completedAt?.let { value ->
                try {
                    LocalDateTime.parse(value, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                } catch (_: Throwable) {
                    throw damaged()
                }
            }
            JournalExportReview(dayKey = review.dayKey, mood = review.mood, completedAt = completedAt)
        }
        return JournalExport(
            schemaVersion = dto.schemaVersion,
            exportedAtEpochMillis = dto.exportedAtEpochMillis,
            appVersion = dto.appVersion,
            entries = entries,
            reviews = reviews,
        )
    }

    private fun damaged(message: String = "This export file is damaged."): JournalExportFormatException =
        JournalExportFormatException(message)
}

package com.habitwork.app.domain.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class JournalExportTest {

    private fun entry(
        id: Long,
        dayKey: String,
        title: String,
        body: String,
        created: Long = 1000L,
    ) = JournalEntry(
        id = id,
        dayKey = dayKey,
        title = title,
        body = body,
        createdAtEpochMillis = created,
        updatedAtEpochMillis = created + 5,
        timezoneId = "UTC",
    )

    @Test
    fun encodeDecodeRoundTripKeepsEntriesReviewsAndSchema() {
        val entries = listOf(
            entry(2, "2026-12-25", "Morning", "Body two", created = 2000L),
            entry(1, "2026-12-24", "Evening", "Body one", created = 1000L),
        )
        val reviews = listOf(
            JournalExportReview("2026-12-25", 8, null),
            JournalExportReview("2026-12-24", 6, LocalDateTime.of(2026, 12, 24, 21, 30)),
        )
        val raw = JournalExportSerializer.encode(
            entries = entries,
            reviews = reviews,
            exportedAtEpochMillis = 5_000L,
            appVersion = "v11.07",
        )

        val decoded = JournalExportSerializer.decode(raw)

        assertEquals(1, decoded.schemaVersion)
        assertEquals(5_000L, decoded.exportedAtEpochMillis)
        assertEquals("v11.07", decoded.appVersion)
        assertEquals(listOf(1L, 2L), decoded.entries.map { it.id })
        assertEquals("Body one", decoded.entries.first().body)
        assertEquals(
            listOf(
                JournalExportReview("2026-12-24", 6, LocalDateTime.of(2026, 12, 24, 21, 30)),
                JournalExportReview("2026-12-25", 8, null),
            ),
            decoded.reviews,
        )
        assertTrue(raw.toString(Charsets.UTF_8).contains("\"schemaVersion\": 1"))
    }

    @Test
    fun malformedAndUnsupportedFilesAreRejected() {
        assertThrows(JournalExportFormatException::class.java) {
            JournalExportSerializer.decode("not json".toByteArray())
        }
        assertThrows(JournalExportFormatException::class.java) {
            JournalExportSerializer.decode(
                """{"schemaVersion":2,"exportedAtEpochMillis":1,"entries":[],"reviews":[]}""".toByteArray()
            )
        }
        assertThrows(JournalExportFormatException::class.java) {
            JournalExportSerializer.decode(
                """{"schemaVersion":1,"exportedAtEpochMillis":1,"entries":[{"id":1,"dayKey":"2026-12-24","body":"","createdAtEpochMillis":0,"updatedAtEpochMillis":0,"timezoneId":"UTC"}],"reviews":[]}""".toByteArray()
            )
        }
        assertThrows(JournalExportFormatException::class.java) {
            JournalExportSerializer.decode(
                """{"schemaVersion":1,"exportedAtEpochMillis":1,"entries":[],"reviews":[{"dayKey":"2026-12-24","completedAt":"not-a-date"}]}""".toByteArray()
            )
        }
    }

    @Test
    fun fileNameUsesDayKey() {
        assertEquals(
            "habitwork-journal-2026-12-24.json",
            JournalExportSerializer.fileName("2026-12-24"),
        )
    }
}

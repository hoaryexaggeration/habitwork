package com.habitwork.app.data.repository

import androidx.room.withTransaction
import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.ReviewTemplateEntity
import com.habitwork.app.domain.journal.DefaultReviewTemplates
import com.habitwork.app.domain.journal.JournalCipher
import com.habitwork.app.domain.journal.JournalEntry
import com.habitwork.app.domain.journal.ReviewTemplate
import com.habitwork.app.domain.journal.ReviewTemplateCodec
import com.habitwork.app.domain.journal.toDomain
import com.habitwork.app.domain.journal.toEntity
import com.habitwork.app.domain.repository.JournalRepository
import com.habitwork.app.domain.repository.JournalSettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomJournalRepository(
    private val db: AppDatabase,
    private val settings: JournalSettingsRepository,
    private val timeProvider: TimeProvider,
    private val cipher: JournalCipher,
) : JournalRepository {

    private val dao = db.journalDao()

    override fun observeEntriesForDay(dayKey: String): Flow<List<JournalEntry>> =
        dao.observeForDay(dayKey).map { rows -> rows.map { it.toDomain(cipher) } }

    override fun observeAllEntries(): Flow<List<JournalEntry>> =
        dao.observeAll().map { rows -> rows.map { it.toDomain(cipher) } }

    override suspend fun getEntriesForDay(dayKey: String): List<JournalEntry> =
        dao.entriesForDay(dayKey).map { it.toDomain(cipher) }

    override suspend fun getAllEntriesSnapshot(): List<JournalEntry> =
        dao.allSnapshot().map { it.toDomain(cipher) }

    override suspend fun getEntry(id: Long): JournalEntry? =
        dao.byId(id)?.toDomain(cipher)

    override suspend fun insertEntry(entry: JournalEntry): Long =
        dao.insert(entry.toEntity(cipher))

    override suspend fun updateEntry(entry: JournalEntry) {
        dao.update(entry.toEntity(cipher))
    }

    override suspend fun deleteEntry(id: Long) {
        dao.delete(id)
    }

    /**
     * Encrypted field values cannot use SQL LIKE, so search decrypts the
     * journal rows and filters in memory. The journal is small.
     */
    override suspend fun searchEntries(query: String, limit: Int): List<JournalEntry> {
        val clean = query.trim()
        if (clean.isEmpty()) return emptyList()
        val safeLimit = limit.coerceIn(1, MAX_SEARCH_LIMIT)
        return dao.allSnapshot()
            .map { it.toDomain(cipher) }
            .filter { entry ->
                entry.title.contains(clean, ignoreCase = true) ||
                    entry.body.contains(clean, ignoreCase = true)
            }
            .take(safeLimit)
    }

    override fun observeTemplates(): Flow<List<ReviewTemplate>> =
        dao.observeTemplates().map { rows ->
            rows.mapNotNull { row ->
                val template = row.toDomain()
                if (template.prompts.isEmpty()) null else template
            }
        }

    override suspend fun getTemplatesSnapshot(): List<ReviewTemplate> =
        dao.templatesSnapshot().mapNotNull { row ->
            val template = row.toDomain()
            if (template.prompts.isEmpty()) null else template
        }

    override suspend fun getTemplate(id: Long): ReviewTemplate? =
        dao.templateById(id)?.let { row ->
            val template = row.toDomain()
            if (template.prompts.isEmpty()) null else template
        }

    override suspend fun insertTemplate(template: ReviewTemplate): Long =
        dao.insertTemplate(template.toEntity())

    override suspend fun updateTemplate(template: ReviewTemplate) {
        dao.updateTemplate(template.toEntity())
    }

    override suspend fun deleteTemplate(id: Long) {
        dao.deleteTemplate(id)
    }

    override suspend fun ensureDefaultTemplates() {
        if (settings.wereDefaultTemplatesSeeded()) return
        db.withTransaction {
            if (dao.templatesSnapshot().isEmpty()) {
                val now = timeProvider.nowMillis()
                DefaultReviewTemplates.all.forEach { seed ->
                    dao.insertTemplate(
                        ReviewTemplateEntity(
                            name = seed.name,
                            prompts = ReviewTemplateCodec.encode(seed.prompts),
                            createdAtEpochMillis = now,
                            updatedAtEpochMillis = now,
                        )
                    )
                }
            }
        }
        settings.markDefaultTemplatesSeeded()
    }

    private companion object {
        const val MAX_SEARCH_LIMIT = 200
    }
}

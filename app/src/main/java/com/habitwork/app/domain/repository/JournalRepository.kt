package com.habitwork.app.domain.repository

import com.habitwork.app.domain.journal.JournalEntry
import com.habitwork.app.domain.journal.ReviewTemplate
import kotlinx.coroutines.flow.Flow

interface JournalRepository {
    fun observeEntriesForDay(dayKey: String): Flow<List<JournalEntry>>
    fun observeAllEntries(): Flow<List<JournalEntry>>
    suspend fun getEntriesForDay(dayKey: String): List<JournalEntry>
    suspend fun getAllEntriesSnapshot(): List<JournalEntry>
    suspend fun getEntry(id: Long): JournalEntry?
    suspend fun insertEntry(entry: JournalEntry): Long
    suspend fun updateEntry(entry: JournalEntry)
    suspend fun deleteEntry(id: Long)
    suspend fun searchEntries(query: String, limit: Int = 50): List<JournalEntry>

    fun observeTemplates(): Flow<List<ReviewTemplate>>
    suspend fun getTemplatesSnapshot(): List<ReviewTemplate>
    suspend fun getTemplate(id: Long): ReviewTemplate?
    suspend fun insertTemplate(template: ReviewTemplate): Long
    suspend fun updateTemplate(template: ReviewTemplate)
    suspend fun deleteTemplate(id: Long)

    /** Seeds the built-in templates once. A deleted template is not recreated. */
    suspend fun ensureDefaultTemplates()
}

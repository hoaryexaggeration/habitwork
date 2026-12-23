package com.habitwork.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface JournalDao {
    @Query("SELECT * FROM journal_entries WHERE dayKey = :dayKey ORDER BY createdAtEpochMillis ASC, id ASC")
    fun observeForDay(dayKey: String): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_entries ORDER BY dayKey DESC, createdAtEpochMillis DESC, id DESC")
    fun observeAll(): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_entries WHERE dayKey = :dayKey ORDER BY createdAtEpochMillis ASC, id ASC")
    suspend fun entriesForDay(dayKey: String): List<JournalEntryEntity>

    @Query("SELECT * FROM journal_entries ORDER BY dayKey DESC, createdAtEpochMillis DESC, id DESC")
    suspend fun allSnapshot(): List<JournalEntryEntity>

    @Query("SELECT * FROM journal_entries WHERE id = :id")
    suspend fun byId(id: Long): JournalEntryEntity?

    @Query(
        "SELECT * FROM journal_entries WHERE title LIKE :pattern ESCAPE '\\' " +
            "OR body LIKE :pattern ESCAPE '\\' " +
            "ORDER BY dayKey DESC, createdAtEpochMillis DESC, id DESC LIMIT :limit"
    )
    suspend fun search(pattern: String, limit: Int): List<JournalEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: JournalEntryEntity): Long

    @Update
    suspend fun update(entry: JournalEntryEntity)

    @Query("DELETE FROM journal_entries WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM review_templates ORDER BY id ASC")
    fun observeTemplates(): Flow<List<ReviewTemplateEntity>>

    @Query("SELECT * FROM review_templates ORDER BY id ASC")
    suspend fun templatesSnapshot(): List<ReviewTemplateEntity>

    @Query("SELECT * FROM review_templates WHERE id = :id")
    suspend fun templateById(id: Long): ReviewTemplateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplate(template: ReviewTemplateEntity): Long

    @Update
    suspend fun updateTemplate(template: ReviewTemplateEntity)

    @Query("DELETE FROM review_templates WHERE id = :id")
    suspend fun deleteTemplate(id: Long)
}

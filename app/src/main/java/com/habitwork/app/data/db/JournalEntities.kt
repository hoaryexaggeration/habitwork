package com.habitwork.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "journal_entries",
    indices = [Index("dayKey"), Index("createdAtEpochMillis")],
)
data class JournalEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dayKey: String,
    val title: String = "",
    val body: String,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
    val timezoneId: String,
)

@Entity(tableName = "review_templates")
data class ReviewTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val prompts: String,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
)

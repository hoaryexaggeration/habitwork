package com.habitwork.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CalendarDao {
    @Query("SELECT * FROM calendar_events ORDER BY startDayKey, CASE WHEN startHour IS NULL THEN 0 ELSE 1 END, startHour, startMinute, id")
    fun observeAll(): Flow<List<CalendarEventEntity>>

    @Query("SELECT * FROM calendar_events ORDER BY startDayKey, CASE WHEN startHour IS NULL THEN 0 ELSE 1 END, startHour, startMinute, id")
    suspend fun allSnapshot(): List<CalendarEventEntity>

    @Query("SELECT * FROM calendar_events WHERE id = :id")
    suspend fun byId(id: Long): CalendarEventEntity?

    @Query("SELECT * FROM calendar_events WHERE reminderMinutesBefore IS NOT NULL AND allDay = 0")
    suspend fun withReminderSnapshot(): List<CalendarEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: CalendarEventEntity): Long

    @Update
    suspend fun update(event: CalendarEventEntity)

    @Query("DELETE FROM calendar_events WHERE id = :id")
    suspend fun delete(id: Long)
}

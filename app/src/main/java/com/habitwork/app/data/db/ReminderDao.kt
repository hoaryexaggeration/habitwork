package com.habitwork.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {
    @Query("SELECT * FROM habit_reminders ORDER BY habitId, hour, minute, id")
    fun observeAll(): Flow<List<HabitReminderEntity>>

    @Query("SELECT * FROM habit_reminders WHERE habitId = :habitId ORDER BY hour, minute, id")
    fun observeForHabit(habitId: Long): Flow<List<HabitReminderEntity>>

    @Query("SELECT * FROM habit_reminders ORDER BY habitId, hour, minute, id")
    suspend fun allSnapshot(): List<HabitReminderEntity>

    @Query("SELECT * FROM habit_reminders WHERE habitId = :habitId ORDER BY hour, minute, id")
    suspend fun remindersForHabit(habitId: Long): List<HabitReminderEntity>

    @Query("SELECT * FROM habit_reminders WHERE id = :id")
    suspend fun byId(id: Long): HabitReminderEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(reminder: HabitReminderEntity): Long

    @Update
    suspend fun update(reminder: HabitReminderEntity)

    @Query("DELETE FROM habit_reminders WHERE id = :id")
    suspend fun delete(id: Long): Int

    @Query("SELECT * FROM reminder_state WHERE reminderId = :reminderId")
    suspend fun stateFor(reminderId: Long): ReminderStateEntity?

    @Query("SELECT * FROM reminder_state ORDER BY reminderId")
    suspend fun allStates(): List<ReminderStateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertState(state: ReminderStateEntity)

    @Query("DELETE FROM reminder_state WHERE reminderId = :reminderId")
    suspend fun deleteState(reminderId: Long): Int

    @Query(
        "DELETE FROM reminder_state WHERE reminderId NOT IN " +
            "(SELECT id FROM habit_reminders)"
    )
    suspend fun deleteOrphanStates(): Int
}

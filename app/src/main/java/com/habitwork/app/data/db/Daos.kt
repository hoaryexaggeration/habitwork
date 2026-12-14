package com.habitwork.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits ORDER BY id DESC")
    fun observeAll(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits WHERE id = :id")
    suspend fun byId(id: Long): HabitEntity?

    @Query("SELECT * FROM habits")
    suspend fun allSnapshot(): List<HabitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(habit: HabitEntity): Long

    @Update
    suspend fun update(habit: HabitEntity)

    @Query("DELETE FROM habits WHERE id = :id")
    suspend fun delete(id: Long)

    @Insert
    suspend fun insertRecurrence(recurrence: HabitRecurrenceEntity)

    @Query("DELETE FROM habit_recurrences WHERE habitId = :habitId")
    suspend fun deleteRecurrences(habitId: Long)

    @Query("SELECT * FROM habit_recurrences WHERE habitId = :habitId")
    suspend fun recurrencesFor(habitId: Long): List<HabitRecurrenceEntity>

    @Query("SELECT * FROM habit_recurrences")
    fun observeRecurrences(): Flow<List<HabitRecurrenceEntity>>

    @Query("SELECT * FROM habit_recurrences")
    suspend fun recurrencesSnapshot(): List<HabitRecurrenceEntity>
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE dayKey = :dayKey ORDER BY hour IS NULL, hour, minute, id DESC")
    fun observeForDay(dayKey: String): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE dayKey = :dayKey ORDER BY hour IS NULL, hour, minute, id DESC")
    suspend fun tasksSnapshot(dayKey: String): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: TaskEntity): Long

    @Update
    suspend fun update(task: TaskEntity)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface ReviewDao {
    @Query("SELECT * FROM day_reviews WHERE dayKey = :dayKey")
    fun observeForDay(dayKey: String): Flow<DayReviewEntity?>

    @Upsert
    suspend fun upsert(review: DayReviewEntity)

    @Query("SELECT * FROM review_items WHERE dayKey = :dayKey ORDER BY position, id")
    fun observeItemsForDay(dayKey: String): Flow<List<ReviewItemEntity>>

    @Insert
    suspend fun insertItem(item: ReviewItemEntity): Long

    @Update
    suspend fun updateItem(item: ReviewItemEntity)

    @Query("DELETE FROM review_items WHERE id = :id")
    suspend fun deleteItem(id: Long)

    @Query("SELECT * FROM day_reviews WHERE dayKey = :dayKey")
    suspend fun reviewForDay(dayKey: String): DayReviewEntity?

    @Query("SELECT * FROM review_items WHERE dayKey = :dayKey ORDER BY position, id")
    suspend fun itemsForDay(dayKey: String): List<ReviewItemEntity>
}

@Dao
interface ContactDao {
    @Query("SELECT * FROM accountability_contacts ORDER BY id DESC")
    fun observeAll(): Flow<List<AccountabilityContactEntity>>

    @Insert
    suspend fun insert(contact: AccountabilityContactEntity): Long

    @Update
    suspend fun update(contact: AccountabilityContactEntity)

    @Query("DELETE FROM accountability_contacts WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM accountability_contacts")
    suspend fun all(): List<AccountabilityContactEntity>

    @Query("SELECT * FROM accountability_contacts WHERE id = :id")
    suspend fun byId(id: Long): AccountabilityContactEntity?
}
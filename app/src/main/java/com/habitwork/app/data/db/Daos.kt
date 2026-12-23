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
    @Query("SELECT * FROM tasks WHERE dayKey = :dayKey AND archived = 0 ORDER BY hour IS NULL, hour, minute, id DESC")
    fun observeForDay(dayKey: String): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE dayKey = :dayKey ORDER BY hour IS NULL, hour, minute, id DESC")
    suspend fun tasksSnapshot(dayKey: String): List<TaskEntity>

    @Query("SELECT * FROM tasks ORDER BY dayKey, hour IS NULL, hour, minute, id DESC")
    fun observeAllTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks ORDER BY dayKey, hour IS NULL, hour, minute, id DESC")
    suspend fun allTasksSnapshot(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun byId(id: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE recurrenceSeriesId = :seriesId AND dayKey = :dayKey LIMIT 1")
    suspend fun findInSeries(seriesId: String, dayKey: String): TaskEntity?

    @Query("SELECT * FROM tasks WHERE status = 'PENDING' AND archived = 0 AND reminderHour IS NOT NULL AND reminderMinute IS NOT NULL")
    suspend fun pendingWithReminderSnapshot(): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: TaskEntity): Long

    @Update
    suspend fun update(task: TaskEntity)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM task_lists ORDER BY name COLLATE NOCASE, id")
    fun observeLists(): Flow<List<TaskListEntity>>

    @Query("SELECT * FROM task_lists ORDER BY name COLLATE NOCASE, id")
    suspend fun listsSnapshot(): List<TaskListEntity>

    @Query("SELECT * FROM task_lists WHERE id = :id")
    suspend fun listById(id: Long): TaskListEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertList(list: TaskListEntity): Long

    @Update
    suspend fun updateList(list: TaskListEntity)

    @Query("DELETE FROM task_lists WHERE id = :id")
    suspend fun deleteList(id: Long)

    @Query("UPDATE tasks SET listId = NULL WHERE listId = :listId")
    suspend fun moveTasksToInbox(listId: Long)

    @Query("SELECT * FROM task_subtasks ORDER BY taskId, position, id")
    fun observeAllSubtasks(): Flow<List<TaskSubtaskEntity>>

    @Query("SELECT * FROM task_subtasks WHERE taskId = :taskId ORDER BY position, id")
    suspend fun subtasksFor(taskId: Long): List<TaskSubtaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubtask(subtask: TaskSubtaskEntity): Long

    @Update
    suspend fun updateSubtask(subtask: TaskSubtaskEntity)

    @Query("DELETE FROM task_subtasks WHERE id = :id")
    suspend fun deleteSubtask(id: Long)

    @Insert
    suspend fun insertEvent(event: TaskEventEntity): Long

    @Query("SELECT * FROM task_events WHERE taskId = :taskId ORDER BY occurredAtEpochMillis DESC, id DESC")
    suspend fun eventsFor(taskId: Long): List<TaskEventEntity>

    @Query("SELECT * FROM task_events WHERE taskId = :taskId ORDER BY occurredAtEpochMillis DESC, id DESC")
    fun observeEventsFor(taskId: Long): Flow<List<TaskEventEntity>>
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

    @Query("SELECT * FROM day_reviews ORDER BY dayKey DESC")
    fun observeAllReviews(): Flow<List<DayReviewEntity>>

    @Query("SELECT * FROM day_reviews WHERE dayKey BETWEEN :fromDayKey AND :toDayKey ORDER BY dayKey ASC")
    suspend fun reviewsBetween(fromDayKey: String, toDayKey: String): List<DayReviewEntity>

    @Query(
        "SELECT * FROM review_items WHERE title LIKE :pattern ESCAPE '\\' " +
            "ORDER BY dayKey DESC, position ASC, id ASC LIMIT :limit"
    )
    suspend fun searchItems(pattern: String, limit: Int): List<ReviewItemEntity>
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
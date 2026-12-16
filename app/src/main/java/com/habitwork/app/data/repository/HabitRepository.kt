package com.habitwork.app.data.repository

import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitRecurrenceEntity
import kotlinx.coroutines.flow.Flow

class HabitRepository(private val db: AppDatabase) : com.habitwork.app.domain.repository.HabitRepository {

    override val allHabits: Flow<List<HabitEntity>> = db.habitDao().observeAll()

    override val allRecurrences: Flow<List<HabitRecurrenceEntity>> = db.habitDao().observeRecurrences()

    override suspend fun getHabit(id: Long): HabitEntity? = db.habitDao().byId(id)

    override suspend fun insertHabit(habit: HabitEntity): Long = db.habitDao().insert(habit)

    override suspend fun updateHabit(habit: HabitEntity) = db.habitDao().update(habit)

    override suspend fun deleteHabit(id: Long) {
        db.habitDao().deleteRecurrences(id)
        db.habitDao().delete(id)
    }

    override suspend fun insertRecurrence(recurrence: HabitRecurrenceEntity) = db.habitDao().insertRecurrence(recurrence)

    override suspend fun getRecurrencesForHabit(habitId: Long): List<HabitRecurrenceEntity> =
        db.habitDao().recurrencesFor(habitId)

    override suspend fun getAllHabitsSnapshot(): List<HabitEntity> = db.habitDao().allSnapshot()

    override suspend fun getAllRecurrencesSnapshot(): List<HabitRecurrenceEntity> = db.habitDao().recurrencesSnapshot()
}

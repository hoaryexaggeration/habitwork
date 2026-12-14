package com.habitwork.app.data.repository

import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitRecurrenceEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class HabitRepository(private val db: AppDatabase) {

    val allHabits: Flow<List<HabitEntity>> = db.habitDao().observeAll()

    val allRecurrences: Flow<List<HabitRecurrenceEntity>> = db.habitDao().observeRecurrences()

    suspend fun getHabit(id: Long): HabitEntity? = db.habitDao().byId(id)

    suspend fun insertHabit(habit: HabitEntity): Long = db.habitDao().insert(habit)

    suspend fun updateHabit(habit: HabitEntity) = db.habitDao().update(habit)

    suspend fun deleteHabit(id: Long) {
        db.habitDao().deleteRecurrences(id)
        db.habitDao().delete(id)
    }

    suspend fun insertRecurrence(recurrence: HabitRecurrenceEntity) = db.habitDao().insertRecurrence(recurrence)

    suspend fun getRecurrencesForHabit(habitId: Long): List<HabitRecurrenceEntity> =
        db.habitDao().recurrencesFor(habitId)

    suspend fun getAllHabitsSnapshot(): List<HabitEntity> = db.habitDao().allSnapshot()

    suspend fun getAllRecurrencesSnapshot(): List<HabitRecurrenceEntity> = db.habitDao().recurrencesSnapshot()
}
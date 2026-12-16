package com.habitwork.app.domain.repository

import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitRecurrenceEntity
import kotlinx.coroutines.flow.Flow

interface HabitRepository {
    val allHabits: Flow<List<HabitEntity>>
    val allRecurrences: Flow<List<HabitRecurrenceEntity>>

    suspend fun getHabit(id: Long): HabitEntity?
    suspend fun insertHabit(habit: HabitEntity): Long
    suspend fun updateHabit(habit: HabitEntity)
    suspend fun deleteHabit(id: Long)
    suspend fun insertRecurrence(recurrence: HabitRecurrenceEntity)
    suspend fun getRecurrencesForHabit(habitId: Long): List<HabitRecurrenceEntity>
    suspend fun getAllHabitsSnapshot(): List<HabitEntity>
    suspend fun getAllRecurrencesSnapshot(): List<HabitRecurrenceEntity>
}

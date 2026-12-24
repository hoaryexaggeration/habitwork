package com.habitwork.app.domain.repository

import com.habitwork.app.data.db.HabitEntity
import kotlinx.coroutines.flow.Flow

interface HabitRepository {
    val allHabits: Flow<List<HabitEntity>>

    suspend fun getHabit(id: Long): HabitEntity?
    suspend fun insertHabit(habit: HabitEntity): Long
    suspend fun updateHabit(habit: HabitEntity)
    suspend fun deleteHabit(id: Long)
    suspend fun getAllHabitsSnapshot(): List<HabitEntity>
}

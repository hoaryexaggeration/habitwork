package com.habitwork.app.domain.repository

import com.habitwork.app.data.db.HabitEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface HabitRepository {
    /** Active (not archived) habits. */
    val allHabits: Flow<List<HabitEntity>>

    /** Archived habits. Fakes that do not archive can keep the default. */
    val archivedHabits: Flow<List<HabitEntity>> get() = flowOf(emptyList())

    suspend fun getHabit(id: Long): HabitEntity?
    suspend fun insertHabit(habit: HabitEntity): Long
    suspend fun updateHabit(habit: HabitEntity)
    suspend fun deleteHabit(id: Long)
    suspend fun getAllHabitsSnapshot(): List<HabitEntity>
}

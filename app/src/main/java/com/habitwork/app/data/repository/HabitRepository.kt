package com.habitwork.app.data.repository

import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.HabitEntity
import kotlinx.coroutines.flow.Flow

class HabitRepository(private val db: AppDatabase) : com.habitwork.app.domain.repository.HabitRepository {

    override val allHabits: Flow<List<HabitEntity>> = db.habitDao().observeActive()

    override val archivedHabits: Flow<List<HabitEntity>> = db.habitDao().observeArchived()

    override suspend fun getHabit(id: Long): HabitEntity? = db.habitDao().byId(id)

    override suspend fun insertHabit(habit: HabitEntity): Long = db.habitDao().insert(habit)

    override suspend fun updateHabit(habit: HabitEntity) = db.habitDao().update(habit)

    override suspend fun deleteHabit(id: Long) = db.habitDao().delete(id)

    override suspend fun getAllHabitsSnapshot(): List<HabitEntity> = db.habitDao().allSnapshot()
}

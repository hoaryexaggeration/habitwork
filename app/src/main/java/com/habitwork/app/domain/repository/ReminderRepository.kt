package com.habitwork.app.domain.repository

import com.habitwork.app.data.db.HabitReminderEntity
import com.habitwork.app.data.db.ReminderStateEntity
import kotlinx.coroutines.flow.Flow

interface ReminderRepository {
    val allReminders: Flow<List<HabitReminderEntity>>

    fun observeRemindersForHabit(habitId: Long): Flow<List<HabitReminderEntity>>
    suspend fun getAllRemindersSnapshot(): List<HabitReminderEntity>
    suspend fun getRemindersForHabit(habitId: Long): List<HabitReminderEntity>
    suspend fun getReminder(id: Long): HabitReminderEntity?
    suspend fun insertReminder(reminder: HabitReminderEntity): Long
    suspend fun updateReminder(reminder: HabitReminderEntity)
    suspend fun deleteReminder(id: Long): Int

    suspend fun getState(reminderId: Long): ReminderStateEntity?
    suspend fun getAllStates(): List<ReminderStateEntity>
    suspend fun upsertState(state: ReminderStateEntity)
    suspend fun deleteState(reminderId: Long): Int
    suspend fun deleteOrphanStates(): Int
}

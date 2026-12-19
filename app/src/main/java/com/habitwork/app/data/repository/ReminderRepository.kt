package com.habitwork.app.data.repository

import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.HabitReminderEntity
import com.habitwork.app.data.db.ReminderStateEntity
import kotlinx.coroutines.flow.Flow

class ReminderRepository(
    private val db: AppDatabase,
) : com.habitwork.app.domain.repository.ReminderRepository {

    private val dao = db.reminderDao()

    override val allReminders: Flow<List<HabitReminderEntity>> = dao.observeAll()

    override fun observeRemindersForHabit(habitId: Long): Flow<List<HabitReminderEntity>> =
        dao.observeForHabit(habitId)

    override suspend fun getAllRemindersSnapshot(): List<HabitReminderEntity> = dao.allSnapshot()

    override suspend fun getRemindersForHabit(habitId: Long): List<HabitReminderEntity> =
        dao.remindersForHabit(habitId)

    override suspend fun getReminder(id: Long): HabitReminderEntity? = dao.byId(id)

    override suspend fun insertReminder(reminder: HabitReminderEntity): Long = dao.insert(reminder)

    override suspend fun updateReminder(reminder: HabitReminderEntity) = dao.update(reminder)

    override suspend fun deleteReminder(id: Long): Int {
        dao.deleteState(id)
        return dao.delete(id)
    }

    override suspend fun getState(reminderId: Long): ReminderStateEntity? = dao.stateFor(reminderId)

    override suspend fun getAllStates(): List<ReminderStateEntity> = dao.allStates()

    override suspend fun upsertState(state: ReminderStateEntity) = dao.upsertState(state)

    override suspend fun deleteState(reminderId: Long): Int = dao.deleteState(reminderId)

    override suspend fun deleteOrphanStates(): Int = dao.deleteOrphanStates()
}

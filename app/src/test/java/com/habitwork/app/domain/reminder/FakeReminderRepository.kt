package com.habitwork.app.domain.reminder

import com.habitwork.app.data.db.HabitReminderEntity
import com.habitwork.app.data.db.ReminderStateEntity
import com.habitwork.app.domain.repository.ReminderRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeReminderRepository : ReminderRepository {
    private val reminders = linkedMapOf<Long, HabitReminderEntity>()
    private val states = linkedMapOf<Long, ReminderStateEntity>()
    private var nextId = 1L
    private val remindersFlow = MutableStateFlow<List<HabitReminderEntity>>(emptyList())

    private fun publish() {
        remindersFlow.value = reminders.values.sortedWith(
            compareBy({ it.habitId }, { it.hour }, { it.minute }, { it.id })
        )
    }

    override val allReminders: Flow<List<HabitReminderEntity>> = remindersFlow

    override fun observeRemindersForHabit(habitId: Long): Flow<List<HabitReminderEntity>> =
        remindersFlow.map { list -> list.filter { it.habitId == habitId } }

    override suspend fun getAllRemindersSnapshot(): List<HabitReminderEntity> =
        reminders.values.sortedWith(compareBy({ it.habitId }, { it.hour }, { it.minute }, { it.id }))

    override suspend fun getRemindersForHabit(habitId: Long): List<HabitReminderEntity> =
        reminders.values.filter { it.habitId == habitId }.sortedWith(compareBy({ it.hour }, { it.minute }, { it.id }))

    override suspend fun getReminder(id: Long): HabitReminderEntity? = reminders[id]

    override suspend fun insertReminder(reminder: HabitReminderEntity): Long {
        val id = if (reminder.id == 0L) nextId++ else reminder.id
        reminders[id] = reminder.copy(id = id)
        publish()
        return id
    }

    override suspend fun updateReminder(reminder: HabitReminderEntity) {
        reminders[reminder.id] = reminder
        publish()
    }

    override suspend fun deleteReminder(id: Long): Int {
        states.remove(id)
        val removed = reminders.remove(id) != null
        publish()
        return if (removed) 1 else 0
    }

    override suspend fun getState(reminderId: Long): ReminderStateEntity? = states[reminderId]

    override suspend fun getAllStates(): List<ReminderStateEntity> = states.values.toList()

    override suspend fun upsertState(state: ReminderStateEntity) {
        states[state.reminderId] = state
    }

    override suspend fun deleteState(reminderId: Long): Int =
        if (states.remove(reminderId) != null) 1 else 0

    override suspend fun deleteOrphanStates(): Int {
        val valid = reminders.keys
        val orphanIds = states.keys.filter { it !in valid }
        orphanIds.forEach { states.remove(it) }
        return orphanIds.size
    }
}

package com.habitwork.app.domain.repository

import com.habitwork.app.data.db.TaskEntity
import kotlinx.coroutines.flow.Flow

interface TaskRepository {
    fun observeTasksForDay(dayKey: String): Flow<List<TaskEntity>>
    suspend fun getTasksSnapshot(dayKey: String): List<TaskEntity>
    suspend fun insertTask(task: TaskEntity): Long
    suspend fun updateTask(task: TaskEntity)
    suspend fun deleteTask(id: Long)
}

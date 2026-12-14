package com.habitwork.app.data.repository

import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.TaskEntity
import kotlinx.coroutines.flow.Flow

class TaskRepository(private val db: AppDatabase) {

    fun observeTasksForDay(dayKey: String): Flow<List<TaskEntity>> = db.taskDao().observeForDay(dayKey)

    suspend fun getTasksSnapshot(dayKey: String): List<TaskEntity> = db.taskDao().tasksSnapshot(dayKey)

    suspend fun insertTask(task: TaskEntity): Long = db.taskDao().insert(task)

    suspend fun updateTask(task: TaskEntity) = db.taskDao().update(task)

    suspend fun deleteTask(id: Long) = db.taskDao().delete(id)
}
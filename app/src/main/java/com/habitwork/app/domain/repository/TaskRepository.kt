package com.habitwork.app.domain.repository

import com.habitwork.app.data.db.TaskEntity
import com.habitwork.app.data.db.TaskEventEntity
import com.habitwork.app.data.db.TaskListEntity
import com.habitwork.app.data.db.TaskSubtaskEntity
import kotlinx.coroutines.flow.Flow

interface TaskRepository {
    fun observeTasksForDay(dayKey: String): Flow<List<TaskEntity>>
    fun observeAllTasks(): Flow<List<TaskEntity>>
    suspend fun getTasksSnapshot(dayKey: String): List<TaskEntity>
    suspend fun getAllTasksSnapshot(): List<TaskEntity>
    suspend fun getTask(id: Long): TaskEntity?
    suspend fun findInSeries(seriesId: String, dayKey: String): TaskEntity?
    suspend fun getPendingWithReminderSnapshot(): List<TaskEntity>
    suspend fun insertTask(task: TaskEntity): Long
    suspend fun updateTask(task: TaskEntity)
    suspend fun deleteTask(id: Long)

    fun observeLists(): Flow<List<TaskListEntity>>
    suspend fun getListsSnapshot(): List<TaskListEntity>
    suspend fun getList(id: Long): TaskListEntity?
    suspend fun insertList(list: TaskListEntity): Long
    suspend fun updateList(list: TaskListEntity)
    suspend fun deleteListAndMoveTasksToInbox(listId: Long)

    fun observeAllSubtasks(): Flow<List<TaskSubtaskEntity>>
    suspend fun getSubtasksForTask(taskId: Long): List<TaskSubtaskEntity>
    suspend fun insertSubtask(subtask: TaskSubtaskEntity): Long
    suspend fun updateSubtask(subtask: TaskSubtaskEntity)
    suspend fun deleteSubtask(id: Long)

    suspend fun insertEvent(event: TaskEventEntity): Long
    suspend fun getEventsForTask(taskId: Long): List<TaskEventEntity>
    fun observeEventsForTask(taskId: Long): Flow<List<TaskEventEntity>>
}

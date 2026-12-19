package com.habitwork.app.data.repository

import androidx.room.withTransaction
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.TaskEntity
import com.habitwork.app.data.db.TaskEventEntity
import com.habitwork.app.data.db.TaskListEntity
import com.habitwork.app.data.db.TaskSubtaskEntity
import kotlinx.coroutines.flow.Flow

class TaskRepository(private val db: AppDatabase) : com.habitwork.app.domain.repository.TaskRepository {

    override fun observeTasksForDay(dayKey: String): Flow<List<TaskEntity>> =
        db.taskDao().observeForDay(dayKey)

    override fun observeAllTasks(): Flow<List<TaskEntity>> = db.taskDao().observeAllTasks()

    override suspend fun getTasksSnapshot(dayKey: String): List<TaskEntity> =
        db.taskDao().tasksSnapshot(dayKey)

    override suspend fun getAllTasksSnapshot(): List<TaskEntity> = db.taskDao().allTasksSnapshot()

    override suspend fun getTask(id: Long): TaskEntity? = db.taskDao().byId(id)

    override suspend fun findInSeries(seriesId: String, dayKey: String): TaskEntity? =
        db.taskDao().findInSeries(seriesId, dayKey)

    override suspend fun getPendingWithReminderSnapshot(): List<TaskEntity> =
        db.taskDao().pendingWithReminderSnapshot()

    override suspend fun insertTask(task: TaskEntity): Long = db.taskDao().insert(task)

    override suspend fun updateTask(task: TaskEntity) = db.taskDao().update(task)

    override suspend fun deleteTask(id: Long) = db.taskDao().delete(id)

    override fun observeLists(): Flow<List<TaskListEntity>> = db.taskDao().observeLists()

    override suspend fun getListsSnapshot(): List<TaskListEntity> = db.taskDao().listsSnapshot()

    override suspend fun getList(id: Long): TaskListEntity? = db.taskDao().listById(id)

    override suspend fun insertList(list: TaskListEntity): Long = db.taskDao().insertList(list)

    override suspend fun updateList(list: TaskListEntity) = db.taskDao().updateList(list)

    override suspend fun deleteListAndMoveTasksToInbox(listId: Long) {
        db.withTransaction {
            db.taskDao().moveTasksToInbox(listId)
            db.taskDao().deleteList(listId)
        }
    }

    override fun observeAllSubtasks(): Flow<List<TaskSubtaskEntity>> =
        db.taskDao().observeAllSubtasks()

    override suspend fun getSubtasksForTask(taskId: Long): List<TaskSubtaskEntity> =
        db.taskDao().subtasksFor(taskId)

    override suspend fun insertSubtask(subtask: TaskSubtaskEntity): Long =
        db.taskDao().insertSubtask(subtask)

    override suspend fun updateSubtask(subtask: TaskSubtaskEntity) =
        db.taskDao().updateSubtask(subtask)

    override suspend fun deleteSubtask(id: Long) = db.taskDao().deleteSubtask(id)

    override suspend fun insertEvent(event: TaskEventEntity): Long = db.taskDao().insertEvent(event)

    override suspend fun getEventsForTask(taskId: Long): List<TaskEventEntity> =
        db.taskDao().eventsFor(taskId)

    override fun observeEventsForTask(taskId: Long): Flow<List<TaskEventEntity>> =
        db.taskDao().observeEventsFor(taskId)
}

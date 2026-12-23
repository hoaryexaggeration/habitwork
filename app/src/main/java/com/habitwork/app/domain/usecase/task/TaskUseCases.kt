package com.habitwork.app.domain.usecase.task

import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.TaskEntity
import com.habitwork.app.data.db.TaskEventEntity
import com.habitwork.app.data.db.TaskListEntity
import com.habitwork.app.data.db.TaskStatus
import com.habitwork.app.data.db.TaskSubtaskEntity
import com.habitwork.app.domain.repository.TaskRepository
import com.habitwork.app.domain.task.TaskEventType
import com.habitwork.app.domain.task.TaskRecurrenceCalculator
import com.habitwork.app.domain.task.TaskRecurrenceKind
import com.habitwork.app.domain.habit.WeekdayCodec
import com.habitwork.app.domain.task.TaskReminderScheduler
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.UUID

private fun requireValidDayKey(dayKey: String, field: String) {
    try {
        LocalDate.parse(dayKey, TimeProvider.DAY_FORMATTER)
    } catch (e: DateTimeParseException) {
        throw IllegalArgumentException("$field must be yyyy-MM-dd")
    }
}

private fun requireValidTime(hour: Int?, minute: Int?, field: String) {
    require((hour == null) == (minute == null)) { "$field needs both hour and minute" }
    if (hour != null && minute != null) {
        require(hour in 0..23) { "$field hour must be 0 to 23" }
        require(minute in 0..59) { "$field minute must be 0 to 59" }
    }
}

private fun normalizeTags(tags: String): String =
    tags.split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
        .joinToString(",")

private fun normalizeTask(task: TaskEntity): TaskEntity {
    require(task.title.isNotBlank()) { "Task title must not be blank" }
    requireValidDayKey(task.dayKey, "dayKey")
    requireValidTime(task.hour, task.minute, "due time")
    requireValidTime(task.startHour, task.startMinute, "start time")
    requireValidTime(task.reminderHour, task.reminderMinute, "reminder time")
    task.startDayKey?.let { requireValidDayKey(it, "startDayKey") }
    require(task.recurrenceIntervalDays in 1..365) { "Recurrence interval must be 1 to 365 days" }
    val seriesId = if (task.recurrenceKind == TaskRecurrenceKind.NONE) {
        null
    } else {
        task.recurrenceSeriesId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
    }
    if (task.recurrenceKind == TaskRecurrenceKind.WEEKLY) {
        val decoded = WeekdayCodec.decode(task.recurrenceWeekdays)
        require(decoded.isNotEmpty()) { "Weekdays must not be empty" }
    }
    val normalizedWeekdays = task.recurrenceWeekdays.trim()
    return task.copy(
        title = task.title.trim(),
        notes = task.notes.trim(),
        tags = normalizeTags(task.tags),
        recurrenceWeekdays = normalizedWeekdays,
        recurrenceSeriesId = seriesId,
    )
}

private suspend fun recordEvent(
    repository: TaskRepository,
    timeProvider: TimeProvider,
    taskId: Long,
    type: TaskEventType,
    fromDayKey: String? = null,
    toDayKey: String? = null,
) {
    repository.insertEvent(
        TaskEventEntity(
            taskId = taskId,
            type = type,
            fromDayKey = fromDayKey,
            toDayKey = toDayKey,
            occurredAtEpochMillis = timeProvider.nowMillis(),
            timezoneId = timeProvider.zoneId().id,
        )
    )
}

private suspend fun syncTaskReminder(
    reminderScheduler: TaskReminderScheduler,
    task: TaskEntity,
) {
    val shouldSchedule = task.id > 0 && task.status == TaskStatus.PENDING && !task.archived &&
        task.reminderHour != null && task.reminderMinute != null
    if (shouldSchedule) reminderScheduler.schedule(task) else reminderScheduler.cancel(task.id)
}

private suspend fun createNextOccurrenceIfNeeded(
    repository: TaskRepository,
    reminderScheduler: TaskReminderScheduler,
    timeProvider: TimeProvider,
    source: TaskEntity,
): Long? {
    val nextDayKey = TaskRecurrenceCalculator.nextDayKey(
        currentDayKey = source.dayKey,
        kind = source.recurrenceKind,
        intervalDays = source.recurrenceIntervalDays,
        weekdays = WeekdayCodec.decode(source.recurrenceWeekdays),
    ) ?: return null
    val seriesId = source.recurrenceSeriesId
        ?: UUID.randomUUID().toString()
    val existing = repository.findInSeries(seriesId, nextDayKey)
    if (existing != null) return existing.id
    val next = source.copy(
        id = 0,
        dayKey = nextDayKey,
        status = TaskStatus.PENDING,
        createdAt = timeProvider.nowLocalDateTime(),
        archived = false,
        completedAtEpochMillis = null,
        skippedAtEpochMillis = null,
        recurrenceSeriesId = seriesId,
    )
    val id = repository.insertTask(next)
    syncTaskReminder(reminderScheduler, next.copy(id = id))
    return id
}

class CreateTaskUseCase(
    private val repository: TaskRepository,
    private val reminderScheduler: TaskReminderScheduler,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(
        task: TaskEntity,
        subtasks: List<String> = emptyList(),
    ): Long {
        val normalized = normalizeTask(
            task.copy(
                id = 0,
                status = TaskStatus.PENDING,
                archived = false,
                completedAtEpochMillis = null,
                skippedAtEpochMillis = null,
                createdAt = timeProvider.nowLocalDateTime(),
            )
        )
        normalized.listId?.let { listId ->
            require(repository.getList(listId) != null) { "Task list not found" }
        }
        val id = repository.insertTask(normalized)
        subtasks.map { it.trim() }.filter { it.isNotEmpty() }.forEachIndexed { index, title ->
            repository.insertSubtask(
                TaskSubtaskEntity(
                    taskId = id,
                    title = title,
                    position = index,
                    createdAtEpochMillis = timeProvider.nowMillis(),
                )
            )
        }
        syncTaskReminder(reminderScheduler, normalized.copy(id = id))
        return id
    }
}

class UpdateTaskUseCase(
    private val repository: TaskRepository,
    private val reminderScheduler: TaskReminderScheduler,
) {
    suspend operator fun invoke(task: TaskEntity): TaskEntity {
        require(task.id > 0) { "Task id must be positive" }
        require(repository.getTask(task.id) != null) { "Task not found" }
        task.listId?.let { listId ->
            require(repository.getList(listId) != null) { "Task list not found" }
        }
        val normalized = normalizeTask(task)
        repository.updateTask(normalized)
        syncTaskReminder(reminderScheduler, normalized)
        return normalized
    }
}

class DeleteTaskUseCase(
    private val repository: TaskRepository,
    private val reminderScheduler: TaskReminderScheduler,
) {
    suspend operator fun invoke(taskId: Long) {
        reminderScheduler.cancel(taskId)
        repository.deleteTask(taskId)
    }
}

class CompleteTaskUseCase(
    private val repository: TaskRepository,
    private val reminderScheduler: TaskReminderScheduler,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(task: TaskEntity): Long? {
        require(task.id > 0) { "Task id must be positive" }
        val current = repository.getTask(task.id) ?: return null
        if (current.status == TaskStatus.DONE) return null
        val seriesId = if (current.recurrenceKind != TaskRecurrenceKind.NONE) {
            current.recurrenceSeriesId ?: UUID.randomUUID().toString()
        } else null
        val done = current.copy(
            status = TaskStatus.DONE,
            completedAtEpochMillis = timeProvider.nowMillis(),
            skippedAtEpochMillis = null,
            recurrenceSeriesId = seriesId,
        )
        repository.updateTask(done)
        reminderScheduler.cancel(done.id)
        recordEvent(repository, timeProvider, done.id, TaskEventType.COMPLETED, fromDayKey = done.dayKey)
        return createNextOccurrenceIfNeeded(
            repository = repository,
            reminderScheduler = reminderScheduler,
            timeProvider = timeProvider,
            source = done,
        )
    }
}

class SkipTaskUseCase(
    private val repository: TaskRepository,
    private val reminderScheduler: TaskReminderScheduler,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(task: TaskEntity): Long? {
        require(task.id > 0) { "Task id must be positive" }
        val current = repository.getTask(task.id) ?: return null
        if (current.status == TaskStatus.SKIPPED) return null
        val seriesId = if (current.recurrenceKind != TaskRecurrenceKind.NONE) {
            current.recurrenceSeriesId ?: UUID.randomUUID().toString()
        } else null
        val skipped = current.copy(
            status = TaskStatus.SKIPPED,
            skippedAtEpochMillis = timeProvider.nowMillis(),
            completedAtEpochMillis = null,
            recurrenceSeriesId = seriesId,
        )
        repository.updateTask(skipped)
        reminderScheduler.cancel(skipped.id)
        recordEvent(repository, timeProvider, skipped.id, TaskEventType.SKIPPED, fromDayKey = skipped.dayKey)
        return createNextOccurrenceIfNeeded(
            repository = repository,
            reminderScheduler = reminderScheduler,
            timeProvider = timeProvider,
            source = skipped,
        )
    }
}

class ReopenTaskUseCase(
    private val repository: TaskRepository,
    private val reminderScheduler: TaskReminderScheduler,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(task: TaskEntity) {
        require(task.id > 0) { "Task id must be positive" }
        val current = repository.getTask(task.id) ?: return
        if (current.status == TaskStatus.PENDING) return
        val reopened = current.copy(
            status = TaskStatus.PENDING,
            completedAtEpochMillis = null,
            skippedAtEpochMillis = null,
        )
        repository.updateTask(reopened)
        syncTaskReminder(reminderScheduler, reopened)
        recordEvent(repository, timeProvider, reopened.id, TaskEventType.REOPENED, fromDayKey = reopened.dayKey)
    }
}

class DeferTaskUseCase(
    private val repository: TaskRepository,
    private val reminderScheduler: TaskReminderScheduler,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(task: TaskEntity, targetDayKey: String): TaskEntity {
        require(task.id > 0) { "Task id must be positive" }
        requireValidDayKey(targetDayKey, "targetDayKey")
        val current = repository.getTask(task.id) ?: throw IllegalArgumentException("Task not found")
        require(current.status == TaskStatus.PENDING) { "Only pending tasks can be deferred" }
        val oldDayKey = current.dayKey
        val deferred = current.copy(dayKey = targetDayKey)
        repository.updateTask(deferred)
        syncTaskReminder(reminderScheduler, deferred)
        recordEvent(
            repository = repository,
            timeProvider = timeProvider,
            taskId = deferred.id,
            type = TaskEventType.DEFERRED,
            fromDayKey = oldDayKey,
            toDayKey = targetDayKey,
        )
        return deferred
    }
}

class ArchiveTaskUseCase(
    private val repository: TaskRepository,
    private val reminderScheduler: TaskReminderScheduler,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(task: TaskEntity, archived: Boolean) {
        require(task.id > 0) { "Task id must be positive" }
        val current = repository.getTask(task.id) ?: return
        if (current.archived == archived) return
        val updated = current.copy(archived = archived)
        repository.updateTask(updated)
        syncTaskReminder(reminderScheduler, updated)
        recordEvent(
            repository = repository,
            timeProvider = timeProvider,
            taskId = updated.id,
            type = if (archived) TaskEventType.ARCHIVED else TaskEventType.UNARCHIVED,
            fromDayKey = updated.dayKey,
        )
    }
}

class AddSubtaskUseCase(
    private val repository: TaskRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(taskId: Long, title: String): Long {
        require(taskId > 0) { "Task id must be positive" }
        require(repository.getTask(taskId) != null) { "Task not found" }
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "Subtask title must not be blank" }
        val position = repository.getSubtasksForTask(taskId).size
        return repository.insertSubtask(
            TaskSubtaskEntity(
                taskId = taskId,
                title = cleanTitle,
                position = position,
                createdAtEpochMillis = timeProvider.nowMillis(),
            )
        )
    }
}

class ToggleSubtaskUseCase(private val repository: TaskRepository) {
    suspend operator fun invoke(subtask: TaskSubtaskEntity) {
        repository.updateSubtask(subtask.copy(done = !subtask.done))
    }
}

class DeleteSubtaskUseCase(private val repository: TaskRepository) {
    suspend operator fun invoke(subtaskId: Long) {
        repository.deleteSubtask(subtaskId)
    }
}

class CreateTaskListUseCase(
    private val repository: TaskRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(name: String, colorHex: String = "#8B6CFF"): Long {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "List name must not be blank" }
        return repository.insertList(
            TaskListEntity(
                name = cleanName,
                colorHex = colorHex.trim().ifBlank { "#8B6CFF" },
                createdAtEpochMillis = timeProvider.nowMillis(),
            )
        )
    }
}

class UpdateTaskListUseCase(private val repository: TaskRepository) {
    suspend operator fun invoke(list: TaskListEntity): TaskListEntity {
        require(list.id > 0) { "List id must be positive" }
        val cleanName = list.name.trim()
        require(cleanName.isNotEmpty()) { "List name must not be blank" }
        val updated = list.copy(name = cleanName)
        repository.updateList(updated)
        return updated
    }
}

class DeleteTaskListUseCase(private val repository: TaskRepository) {
    suspend operator fun invoke(listId: Long) {
        require(listId > 0) { "List id must be positive" }
        repository.deleteListAndMoveTasksToInbox(listId)
    }
}

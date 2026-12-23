package com.habitwork.app.domain.usecase.calendar

import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.domain.calendar.CalendarEvent
import com.habitwork.app.domain.calendar.CalendarReminderScheduler
import com.habitwork.app.domain.repository.CalendarRepository
import com.habitwork.app.domain.repository.TaskRepository
import java.util.UUID

class CreateCalendarEventUseCase(
    private val calendarRepository: CalendarRepository,
    private val taskRepository: TaskRepository,
    private val scheduler: CalendarReminderScheduler,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(event: CalendarEvent): Long {
        validate(event)
        val now = timeProvider.nowMillis()
        val toSave = event.copy(
            title = event.title.trim(),
            notes = event.notes.trim(),
            location = event.location.trim(),
            createdAtEpochMillis = if (event.createdAtEpochMillis == 0L) now else event.createdAtEpochMillis,
            updatedAtEpochMillis = now,
            recurrenceSeriesId = event.recurrenceSeriesId ?: if (event.isRecurring) UUID.randomUUID().toString() else null,
        )
        val id = calendarRepository.insertEvent(toSave)
        val saved = calendarRepository.getEvent(id) ?: toSave.copy(id = id)
        scheduler.schedule(saved)
        return id
    }

    /**
     * Validates the event. Title, duration, recurrence, timezone, reminder range and
     * all-day/timed rules are enforced by the CalendarEvent constructor. This method
     * checks the remaining rule: a linked task must exist.
     */
    private suspend fun validate(event: CalendarEvent) {
        require(event.title.isNotBlank()) { "Event title must not be blank" }
        if (event.taskId != null) {
            require(taskRepository.getTask(event.taskId) != null) {
                "Linked task does not exist"
            }
        }
        if (event.reminderMinutesBefore != null) {
            require(!event.allDay) { "All-day events have no reminder in Phase 05" }
            require(event.reminderMinutesBefore in 0..60) {
                "Reminder must be 0 to 60 minutes before start"
            }
        }
    }
}

class UpdateCalendarEventUseCase(
    private val calendarRepository: CalendarRepository,
    private val taskRepository: TaskRepository,
    private val scheduler: CalendarReminderScheduler,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(event: CalendarEvent) {
        require(event.id > 0) { "Event id must be positive" }
        val existing = calendarRepository.getEvent(event.id)
            ?: throw IllegalArgumentException("Event does not exist")
        validate(event)
        val now = timeProvider.nowMillis()
        val toSave = event.copy(
            title = event.title.trim(),
            notes = event.notes.trim(),
            location = event.location.trim(),
            createdAtEpochMillis = existing.createdAtEpochMillis,
            updatedAtEpochMillis = now,
            recurrenceSeriesId = existing.recurrenceSeriesId ?: event.recurrenceSeriesId
                ?: if (event.isRecurring) UUID.randomUUID().toString() else null,
        )
        calendarRepository.updateEvent(toSave)
        scheduler.cancel(existing.id)
        scheduler.schedule(toSave)
    }

    /**
     * Validates the event. Title, duration, recurrence, timezone, reminder range and
     * all-day/timed rules are enforced by the CalendarEvent constructor. This method
     * checks the remaining rules: a linked task must exist.
     */
    private suspend fun validate(event: CalendarEvent) {
        require(event.title.isNotBlank()) { "Event title must not be blank" }
        if (event.taskId != null) {
            require(taskRepository.getTask(event.taskId) != null) {
                "Linked task does not exist"
            }
        }
        if (event.reminderMinutesBefore != null) {
            require(!event.allDay) { "All-day events have no reminder in Phase 05" }
            require(event.reminderMinutesBefore in 0..60) {
                "Reminder must be 0 to 60 minutes before start"
            }
        }
    }
}

class DeleteCalendarEventUseCase(
    private val calendarRepository: CalendarRepository,
    private val scheduler: CalendarReminderScheduler,
) {
    suspend operator fun invoke(id: Long) {
        require(id > 0) { "Event id must be positive" }
        calendarRepository.deleteEvent(id)
        scheduler.cancel(id)
    }
}
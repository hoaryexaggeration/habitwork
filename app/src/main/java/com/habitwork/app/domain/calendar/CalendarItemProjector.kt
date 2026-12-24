package com.habitwork.app.domain.calendar

import com.habitwork.app.core.time.TimeProvider
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Builds the visible calendar items for a day range:
 * event occurrences, linked task titles, Planner tasks and habit reminders.
 */
object CalendarItemProjector {

    fun itemsFromOccurrences(
        occurrences: List<CalendarOccurrence>,
        linkedTaskTitles: Map<Long, String> = emptyMap(),
    ): List<CalendarItem> {
        return occurrences.map { occurrence ->
            CalendarItem(
                key = "event-${occurrence.eventId}-${occurrence.startDayKey}-${occurrence.startHour ?: "all"}:${occurrence.startMinute ?: "all"}",
                itemType = occurrence.itemType,
                title = occurrence.title,
                startDayKey = occurrence.startDayKey,
                startHour = occurrence.startHour,
                startMinute = occurrence.startMinute,
                endDayKey = occurrence.endDayKey,
                endHour = occurrence.endHour,
                endMinute = occurrence.endMinute,
                allDay = occurrence.allDay,
                notes = occurrence.notes,
                location = occurrence.location,
                eventId = occurrence.eventId,
                taskId = occurrence.taskId,
                timezoneId = occurrence.timezoneId,
                convertedTimezone = occurrence.convertedTimezone,
                recurrenceKind = occurrence.recurrenceKind,
                linkedTaskTitle = occurrence.taskId?.let { linkedTaskTitles[it] },
            )
        }
    }

    fun itemsFromTasks(
        tasks: List<CalendarTaskInput>,
        rangeStartDayKey: String,
        rangeEndDayKey: String,
    ): List<CalendarItem> {
        return tasks.mapNotNull { task ->
            if (task.archived) return@mapNotNull null
            if (task.dayKey < rangeStartDayKey || task.dayKey > rangeEndDayKey) return@mapNotNull null
            val allDay = task.hour == null || task.minute == null
            val hour = if (allDay) null else task.hour
            val minute = if (allDay) null else task.minute
            CalendarItem(
                key = "task-${task.id}",
                itemType = CalendarItemType.TASK,
                title = task.title,
                startDayKey = task.dayKey,
                startHour = hour,
                startMinute = minute,
                endDayKey = task.dayKey,
                endHour = hour,
                endMinute = minute,
                allDay = allDay,
                taskId = task.id,
                listName = task.listName,
                done = task.done,
            )
        }
    }

    fun itemsFromHabitReminders(
        habits: List<CalendarHabitInput>,
        rangeStartDayKey: String,
        rangeEndDayKey: String,
    ): List<CalendarItem> {
        val rangeStart = parseDay(rangeStartDayKey)
        val rangeEnd = parseDay(rangeEndDayKey)
        if (rangeEnd.isBefore(rangeStart)) return emptyList()
        val result = mutableListOf<CalendarItem>()
        for (habit in habits) {
            if (!habit.enabled) continue
            var date = rangeStart
            while (!date.isAfter(rangeEnd)) {
                val matches = habit.weekdays.isEmpty() || date.dayOfWeek in habit.weekdays
                if (matches) {
                    val start = LocalDateTime.of(date, java.time.LocalTime.of(habit.hour, habit.minute))
                    val end = start.plusMinutes(30)
                    val dayKey = formatDay(date)
                    result.add(
                        CalendarItem(
                            key = "habit-${habit.reminderId}-$dayKey",
                            itemType = CalendarItemType.HABIT,
                            title = habit.title,
                            startDayKey = dayKey,
                            startHour = start.hour,
                            startMinute = start.minute,
                            endDayKey = formatDay(end.toLocalDate()),
                            endHour = end.hour,
                            endMinute = end.minute,
                            allDay = false,
                            habitId = habit.habitId,
                        )
                    )
                }
                date = date.plusDays(1)
            }
        }
        return result
    }

    fun itemsFromFocusSessions(
        sessions: List<CalendarFocusInput>,
        rangeStartDayKey: String,
        rangeEndDayKey: String,
    ): List<CalendarItem> {
        val rangeStart = parseDay(rangeStartDayKey)
        val rangeEnd = parseDay(rangeEndDayKey)
        if (rangeEnd.isBefore(rangeStart)) return emptyList()
        val result = mutableListOf<CalendarItem>()
        for (session in sessions) {
            val sessionStart = parseDay(session.startDayKey)
            val sessionEnd = parseDay(session.endDayKey)
            if (sessionEnd.isBefore(rangeStart) || sessionStart.isAfter(rangeEnd)) continue
            result.add(
                CalendarItem(
                    key = "focus-${session.sessionId}",
                    itemType = CalendarItemType.FOCUS,
                    title = session.title,
                    startDayKey = session.startDayKey,
                    startHour = session.startHour,
                    startMinute = session.startMinute,
                    endDayKey = session.endDayKey,
                    endHour = session.endHour,
                    endMinute = session.endMinute,
                    allDay = false,
                )
            )
        }
        return result
    }

    fun project(
        occurrences: List<CalendarOccurrence>,
        tasks: List<CalendarTaskInput> = emptyList(),
        habitReminders: List<CalendarHabitInput> = emptyList(),
        focusSessions: List<CalendarFocusInput> = emptyList(),
        linkedTaskTitles: Map<Long, String> = emptyMap(),
        rangeStartDayKey: String,
        rangeEndDayKey: String,
    ): List<CalendarItem> {
        val items = buildList {
            addAll(itemsFromOccurrences(occurrences, linkedTaskTitles))
            addAll(itemsFromTasks(tasks, rangeStartDayKey, rangeEndDayKey))
            addAll(itemsFromHabitReminders(habitReminders, rangeStartDayKey, rangeEndDayKey))
            addAll(itemsFromFocusSessions(focusSessions, rangeStartDayKey, rangeEndDayKey))
        }
        return items.sortedWith(
            compareBy<CalendarItem>(
                { it.startDayKey },
                { !it.allDay },
                { it.startHour == null },
                { it.startHour ?: 0 },
                { it.startMinute ?: 0 },
                { it.itemType.ordinal },
                { it.key },
            )
        )
    }

    private fun parseDay(dayKey: String): LocalDate =
        LocalDate.parse(dayKey, TimeProvider.DAY_FORMATTER)

    private fun formatDay(date: LocalDate): String =
        date.format(TimeProvider.DAY_FORMATTER)
}

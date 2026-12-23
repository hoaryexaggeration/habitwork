package com.habitwork.app.domain.calendar

import com.habitwork.app.data.db.CalendarEventEntity
import com.habitwork.app.domain.habit.WeekdayCodec

fun CalendarEventEntity.toCalendarEvent(): CalendarEvent = CalendarEvent(
    id = id,
    title = title,
    notes = notes,
    location = location,
    eventType = eventType,
    startDayKey = startDayKey,
    startHour = startHour,
    startMinute = startMinute,
    endDayKey = endDayKey,
    endHour = endHour,
    endMinute = endMinute,
    allDay = allDay,
    timezoneId = timezoneId,
    taskId = taskId,
    recurrenceKind = recurrenceKind,
    recurrenceIntervalDays = recurrenceIntervalDays,
    recurrenceWeekdays = WeekdayCodec.decode(recurrenceWeekdays),
    recurrenceUntilDayKey = recurrenceUntilDayKey,
    recurrenceSeriesId = recurrenceSeriesId,
    reminderMinutesBefore = reminderMinutesBefore,
    createdAtEpochMillis = createdAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis,
)

fun CalendarEvent.toCalendarEventEntity(): CalendarEventEntity = CalendarEventEntity(
    id = id,
    title = title.trim(),
    notes = notes.trim(),
    location = location.trim(),
    eventType = eventType,
    startDayKey = startDayKey,
    startHour = startHour,
    startMinute = startMinute,
    endDayKey = endDayKey,
    endHour = endHour,
    endMinute = endMinute,
    allDay = allDay,
    timezoneId = timezoneId,
    taskId = taskId,
    recurrenceKind = recurrenceKind,
    recurrenceIntervalDays = recurrenceIntervalDays,
    recurrenceWeekdays = WeekdayCodec.encode(recurrenceWeekdays),
    recurrenceUntilDayKey = recurrenceUntilDayKey,
    recurrenceSeriesId = recurrenceSeriesId,
    reminderMinutesBefore = reminderMinutesBefore,
    createdAtEpochMillis = createdAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis,
)

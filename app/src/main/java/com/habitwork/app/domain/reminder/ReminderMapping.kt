package com.habitwork.app.domain.reminder

import com.habitwork.app.data.db.HabitReminderEntity
import com.habitwork.app.data.db.ReminderStateEntity
import com.habitwork.app.domain.habit.WeekdayCodec

fun HabitReminderEntity.toHabitReminder(): HabitReminder = HabitReminder(
    id = id,
    habitId = habitId,
    hour = hour,
    minute = minute,
    weekdays = WeekdayCodec.decode(weekdays),
    type = type,
    enabled = enabled,
    snoozeMinutes = snoozeMinutes,
    soundUri = soundUri,
    vibration = vibration,
    createdAtEpochMillis = createdAtEpochMillis,
)

fun HabitReminder.toEntity(): HabitReminderEntity = HabitReminderEntity(
    id = id,
    habitId = habitId,
    hour = hour,
    minute = minute,
    weekdays = WeekdayCodec.encode(weekdays),
    type = type,
    enabled = enabled,
    snoozeMinutes = snoozeMinutes,
    soundUri = soundUri,
    vibration = vibration,
    createdAtEpochMillis = createdAtEpochMillis,
)

fun ReminderStateEntity.toReminderState(): ReminderState = ReminderState(
    reminderId = reminderId,
    snoozeUntilEpochMillis = snoozeUntilEpochMillis,
    lastTriggeredAtEpochMillis = lastTriggeredAtEpochMillis,
)

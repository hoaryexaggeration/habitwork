package com.habitwork.app.domain.reminder

import java.time.DayOfWeek

enum class ReminderType { URGENT, INFORMATIONAL }

enum class VibrationPreset { OFF, SHORT, LONG, STRONG }

/** A reminder for a habit. Empty [weekdays] means every day. */
data class HabitReminder(
    val id: Long = 0,
    val habitId: Long,
    val hour: Int,
    val minute: Int,
    val weekdays: Set<DayOfWeek> = emptySet(),
    val type: ReminderType = ReminderType.URGENT,
    val enabled: Boolean = true,
    val snoozeMinutes: Int = 10,
    val soundUri: String? = null,
    val vibration: VibrationPreset = VibrationPreset.SHORT,
    val createdAtEpochMillis: Long = 0,
) {
    init {
        require(habitId > 0) { "habitId must be positive" }
        require(hour in 0..23) { "hour must be 0 to 23" }
        require(minute in 0..59) { "minute must be 0 to 59" }
        require(snoozeMinutes in 1..240) { "snoozeMinutes must be 1 to 240" }
        require(soundUri == null || soundUri.isNotBlank()) { "soundUri must not be blank" }
        require(createdAtEpochMillis >= 0) { "createdAtEpochMillis must not be negative" }
    }

    val isDaily: Boolean get() = weekdays.isEmpty()
}

data class ReminderState(
    val reminderId: Long,
    val snoozeUntilEpochMillis: Long? = null,
    val lastTriggeredAtEpochMillis: Long? = null,
) {
    init {
        require(reminderId > 0) { "reminderId must be positive" }
    }
}

/** Global quiet-hours settings. Times are minutes after local midnight. */
data class QuietHoursSettings(
    val enabled: Boolean = false,
    val startMinuteOfDay: Int = 22 * 60,
    val endMinuteOfDay: Int = 7 * 60,
    val silenceUrgent: Boolean = false,
) {
    init {
        require(startMinuteOfDay in 0..1439) { "startMinuteOfDay must be 0 to 1439" }
        require(endMinuteOfDay in 0..1439) { "endMinuteOfDay must be 0 to 1439" }
    }
}

/** Short label for summaries: "Quiet hours off" or "Quiet hours 22:00–07:00". */
fun QuietHoursSettings.summaryLabel(): String {
    if (!enabled) return "Quiet hours off"
    return "Quiet hours ${minuteLabel(startMinuteOfDay)}–${minuteLabel(endMinuteOfDay)}"
}

private fun minuteLabel(minutesOfDay: Int): String =
    String.format("%02d:%02d", minutesOfDay / 60, minutesOfDay % 60)

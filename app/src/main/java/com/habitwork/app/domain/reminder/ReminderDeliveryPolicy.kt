package com.habitwork.app.domain.reminder

import java.time.LocalTime

enum class ReminderDeliveryMode {
    URGENT_RING,
    URGENT_SILENT,
    INFORMATIONAL_NORMAL,
    INFORMATIONAL_SILENT,
}

object QuietHoursPolicy {
    /** True when the local time is inside the quiet window. */
    fun isQuiet(time: LocalTime, settings: QuietHoursSettings): Boolean {
        if (!settings.enabled) return false
        val start = settings.startMinuteOfDay
        val end = settings.endMinuteOfDay
        if (start == end) return false
        val minute = time.hour * 60 + time.minute
        return if (start < end) {
            minute in start until end
        } else {
            minute >= start || minute < end
        }
    }
}

object ReminderDeliveryPolicy {
    fun mode(
        reminder: HabitReminder,
        quietHours: QuietHoursSettings,
        localTime: LocalTime,
    ): ReminderDeliveryMode {
        val quiet = QuietHoursPolicy.isQuiet(localTime, quietHours)
        return when (reminder.type) {
            ReminderType.URGENT ->
                if (quiet && quietHours.silenceUrgent) ReminderDeliveryMode.URGENT_SILENT
                else ReminderDeliveryMode.URGENT_RING
            ReminderType.INFORMATIONAL ->
                if (quiet) ReminderDeliveryMode.INFORMATIONAL_SILENT
                else ReminderDeliveryMode.INFORMATIONAL_NORMAL
        }
    }
}

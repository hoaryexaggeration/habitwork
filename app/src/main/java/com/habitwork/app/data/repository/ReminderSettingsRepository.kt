package com.habitwork.app.data.repository

import android.content.Context
import com.habitwork.app.domain.reminder.QuietHoursSettings
import com.habitwork.app.domain.reminder.ReminderSettingsRepository

class SharedPreferencesReminderSettingsRepository(
    context: Context,
) : ReminderSettingsRepository {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun get(): QuietHoursSettings {
        val defaults = QuietHoursSettings()
        return QuietHoursSettings(
            enabled = prefs.getBoolean(KEY_ENABLED, defaults.enabled),
            startMinuteOfDay = prefs.getInt(KEY_START, defaults.startMinuteOfDay),
            endMinuteOfDay = prefs.getInt(KEY_END, defaults.endMinuteOfDay),
            silenceUrgent = prefs.getBoolean(KEY_SILENCE_URGENT, defaults.silenceUrgent),
        )
    }

    override fun set(settings: QuietHoursSettings) {
        prefs.edit()
            .putBoolean(KEY_ENABLED, settings.enabled)
            .putInt(KEY_START, settings.startMinuteOfDay)
            .putInt(KEY_END, settings.endMinuteOfDay)
            .putBoolean(KEY_SILENCE_URGENT, settings.silenceUrgent)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "habitwork_reminder_settings"
        const val KEY_ENABLED = "quiet_enabled"
        const val KEY_START = "quiet_start_minute"
        const val KEY_END = "quiet_end_minute"
        const val KEY_SILENCE_URGENT = "quiet_silence_urgent"
    }
}

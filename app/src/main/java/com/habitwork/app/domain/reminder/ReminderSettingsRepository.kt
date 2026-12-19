package com.habitwork.app.domain.reminder

interface ReminderSettingsRepository {
    fun get(): QuietHoursSettings
    fun set(settings: QuietHoursSettings)
}

package com.habitwork.app.domain.repository

import com.habitwork.app.domain.settings.AppSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface AppSettingsRepository {
    fun get(): AppSettings
    fun set(settings: AppSettings)

    /** Emits the current settings and then each change. */
    fun observe(): Flow<AppSettings> = flowOf(get())
}

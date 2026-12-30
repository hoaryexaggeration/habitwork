package com.habitwork.app.data.repository

import android.content.Context
import com.habitwork.app.domain.repository.AppSettingsRepository
import com.habitwork.app.domain.settings.AppSettings
import com.habitwork.app.domain.settings.ReduceMotionMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class SharedPreferencesAppSettingsRepository(
    context: Context,
) : AppSettingsRepository {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(get())

    override fun observe(): Flow<AppSettings> = state

    override fun get(): AppSettings {
        val defaults = AppSettings()
        val modeName = prefs.getString(KEY_REDUCE_MOTION, defaults.reduceMotion.name)
        val mode = modeName
            ?.let { name -> ReduceMotionMode.values().firstOrNull { it.name == name } }
            ?: defaults.reduceMotion
        return AppSettings(
            hapticsEnabled = prefs.getBoolean(KEY_HAPTICS_ENABLED, defaults.hapticsEnabled),
            reduceMotion = mode,
        )
    }

    override fun set(settings: AppSettings) {
        prefs.edit()
            .putBoolean(KEY_HAPTICS_ENABLED, settings.hapticsEnabled)
            .putString(KEY_REDUCE_MOTION, settings.reduceMotion.name)
            .apply()
        state.value = settings
    }

    private companion object {
        const val PREFS_NAME = "habitwork_app_settings"
        const val KEY_HAPTICS_ENABLED = "haptics_enabled"
        const val KEY_REDUCE_MOTION = "reduce_motion"
    }
}

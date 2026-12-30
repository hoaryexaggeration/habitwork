package com.habitwork.app.settings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.habitwork.app.HabitWorkApp
import com.habitwork.app.domain.reminder.QuietHoursSettings
import com.habitwork.app.domain.reminder.ReminderSettingsRepository
import com.habitwork.app.domain.repository.AppSettingsRepository
import com.habitwork.app.domain.repository.JournalSettingsRepository
import com.habitwork.app.domain.settings.ReduceMotionMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

data class SettingsState(
    val hapticsEnabled: Boolean = true,
    val reduceMotion: ReduceMotionMode = ReduceMotionMode.FOLLOW_SYSTEM,
    val journalPreviewsHidden: Boolean = true,
    val quietHours: QuietHoursSettings = QuietHoursSettings(),
)

class SettingsViewModel(
    private val appSettingsRepository: AppSettingsRepository,
    private val journalSettingsRepository: JournalSettingsRepository,
    private val reminderSettingsRepository: ReminderSettingsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsState())
    val state = _state

    init {
        val app = appSettingsRepository.get()
        _state.value = SettingsState(
            hapticsEnabled = app.hapticsEnabled,
            reduceMotion = app.reduceMotion,
            journalPreviewsHidden = journalSettingsRepository.arePreviewsHidden(),
            quietHours = reminderSettingsRepository.get(),
        )
    }

    fun setHapticsEnabled(enabled: Boolean) {
        appSettingsRepository.set(appSettingsRepository.get().copy(hapticsEnabled = enabled))
        _state.update { it.copy(hapticsEnabled = enabled) }
    }

    fun setReduceMotion(mode: ReduceMotionMode) {
        appSettingsRepository.set(appSettingsRepository.get().copy(reduceMotion = mode))
        _state.update { it.copy(reduceMotion = mode) }
    }

    fun setJournalPreviewsHidden(hidden: Boolean) {
        journalSettingsRepository.setPreviewsHidden(hidden)
        _state.update { it.copy(journalPreviewsHidden = hidden) }
    }

    fun saveQuietHours(settings: QuietHoursSettings) {
        reminderSettingsRepository.set(settings)
        _state.update { it.copy(quietHours = settings) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as HabitWorkApp
                val container = app.container
                SettingsViewModel(
                    appSettingsRepository = container.appSettingsRepository,
                    journalSettingsRepository = container.journalSettingsRepository,
                    reminderSettingsRepository = container.reminderSettingsRepository,
                )
            }
        }
    }
}

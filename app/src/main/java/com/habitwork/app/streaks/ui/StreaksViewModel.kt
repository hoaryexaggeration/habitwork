package com.habitwork.app.streaks.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.habitwork.app.HabitWorkApp
import com.habitwork.app.alarm.AlarmManagerHelper
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.HabitState
import com.habitwork.app.data.repository.HabitRepository
import com.habitwork.app.util.HabitUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime

data class StreaksState(
    val habits: List<HabitWithStreak> = emptyList(),
    val isLoading: Boolean = false
)

data class HabitWithStreak(
    val habit: HabitEntity,
    val currentStreakDays: Long,
    val longestStreakDays: Long,
    val formattedStreak: String,
    val formattedLongestStreak: String
)

class StreaksViewModel(
    private val repository: HabitRepository,
    private val appContext: Context
) : ViewModel() {

    private val _state = MutableStateFlow(StreaksState(isLoading = true))
    val state = _state

    init {
        loadHabits()
    }

    private fun loadHabits() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            repository.allHabits
                .map { habits ->
                    habits.map { habit ->
                        HabitWithStreak(
                            habit = habit,
                            currentStreakDays = HabitUtils.calculateCurrentStreak(habit),
                            longestStreakDays = habit.longestStreakMillis / (1000 * 60 * 60 * 24),
                            formattedStreak = HabitUtils.formatStreak(habit),
                            formattedLongestStreak = HabitUtils.formatLongestStreak(habit)
                        )
                    }
                }
                .collect { habitList ->
                    _state.update { it.copy(habits = habitList, isLoading = false) }
                }
        }
    }

    fun addHabit(name: String, kind: HabitKind, alarmHour: Int?, alarmMinute: Int?) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val habit = HabitEntity(
                name = name,
                kind = kind,
                state = HabitState.ACTIVE,
                streakStartEpochMillis = now,
                currentStreakMillis = now,
                alarmHour = alarmHour,
                alarmMinute = alarmMinute,
                createdAt = LocalDateTime.now()
            )
            val habitId = repository.insertHabit(habit)
            if (habitId > 0) {
                rescheduleAlarm(habit.copy(id = habitId))
            }
        }
    }

    fun deleteHabit(habitId: Long) {
        viewModelScope.launch {
            repository.deleteHabit(habitId)
            AlarmManagerHelper.cancelHabitAlarm(appContext, habitId)
            AlarmManagerHelper.cancelSnooze(appContext, habitId)
        }
    }

    fun relapseHabit(habit: HabitEntity) {
        viewModelScope.launch {
            val updated = HabitUtils.relapse(habit)
            repository.updateHabit(updated)
            rescheduleAlarm(updated)
        }
    }

    fun restartStreak(habit: HabitEntity) {
        viewModelScope.launch {
            val updated = HabitUtils.startNewStreak(habit)
            repository.updateHabit(updated)
            rescheduleAlarm(updated)
        }
    }

    fun updateHabit(habit: HabitEntity) {
        viewModelScope.launch {
            repository.updateHabit(habit)
            rescheduleAlarm(habit)
        }
    }

    private fun rescheduleAlarm(habit: HabitEntity) {
        if (HabitUtils.shouldTriggerAlarm(habit)) {
            AlarmManagerHelper.scheduleHabitAlarms(appContext, listOf(habit))
        } else {
            AlarmManagerHelper.cancelHabitAlarm(appContext, habit.id)
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as HabitWorkApp
                StreaksViewModel(HabitRepository(app.getDatabase()), app.applicationContext)
            }
        }
    }
}

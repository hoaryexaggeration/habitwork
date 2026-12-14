package com.habitwork.app.streaks.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.habitwork.app.HabitWorkApp
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.HabitRecurrenceEntity
import com.habitwork.app.data.db.HabitState
import com.habitwork.app.data.repository.HabitRepository
import com.habitwork.app.util.HabitUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime

data class StreaksState(
    val habits: List<HabitWithStreak> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)

data class HabitWithStreak(
    val habit: HabitEntity,
    val currentStreakDays: Long,
    val longestStreakDays: Long,
    val formattedStreak: String,
    val formattedLongestStreak: String
)

class StreaksViewModel(private val repository: HabitRepository) : ViewModel() {

    private val _state = MutableStateFlow(StreaksState(isLoading = true))
    val state = _state

    init {
        loadHabits()
    }

    private fun loadHabits() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            repository.allHabits
                .combine(repository.allRecurrences) { habits, _ ->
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
            val id = repository.insertHabit(habit)

            if (alarmHour != null && alarmMinute != null) {
                val recurrence = HabitRecurrenceEntity(
                    habitId = id,
                    hourOfDay = alarmHour,
                    minute = alarmMinute
                )
                repository.insertRecurrence(recurrence)
            }
        }
    }

    fun deleteHabit(habitId: Long) {
        viewModelScope.launch {
            repository.deleteHabit(habitId)
        }
    }

    fun relapseHabit(habit: HabitEntity) {
        viewModelScope.launch {
            val updated = HabitUtils.relapse(habit)
            repository.updateHabit(updated)
        }
    }

    fun restartStreak(habit: HabitEntity) {
        viewModelScope.launch {
            val updated = HabitUtils.startNewStreak(habit)
            repository.updateHabit(updated)
        }
    }

    fun updateHabit(habit: HabitEntity) {
        viewModelScope.launch {
            repository.updateHabit(habit)
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as HabitWorkApp
                StreaksViewModel(HabitRepository(app.getDatabase()))
            }
        }
    }
}

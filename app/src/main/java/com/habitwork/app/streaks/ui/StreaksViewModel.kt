package com.habitwork.app.streaks.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.habitwork.app.HabitWorkApp
import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.domain.repository.HabitRepository
import com.habitwork.app.domain.usecase.habit.AddHabitUseCase
import com.habitwork.app.domain.usecase.habit.DeleteHabitUseCase
import com.habitwork.app.domain.usecase.habit.RelapseHabitUseCase
import com.habitwork.app.domain.usecase.habit.RestartHabitUseCase
import com.habitwork.app.domain.usecase.habit.UpdateHabitUseCase
import com.habitwork.app.util.HabitUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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
    private val addHabitUseCase: AddHabitUseCase,
    private val deleteHabitUseCase: DeleteHabitUseCase,
    private val relapseHabitUseCase: RelapseHabitUseCase,
    private val restartHabitUseCase: RestartHabitUseCase,
    private val updateHabitUseCase: UpdateHabitUseCase,
    private val timeProvider: TimeProvider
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
                            currentStreakDays = HabitUtils.calculateCurrentStreak(habit, timeProvider),
                            longestStreakDays = habit.longestStreakMillis / (1000 * 60 * 60 * 24),
                            formattedStreak = HabitUtils.formatStreak(habit, timeProvider),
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
            addHabitUseCase(name, kind, alarmHour, alarmMinute)
        }
    }

    fun deleteHabit(habitId: Long) {
        viewModelScope.launch {
            deleteHabitUseCase(habitId)
        }
    }

    fun relapseHabit(habit: HabitEntity) {
        viewModelScope.launch {
            relapseHabitUseCase(habit)
        }
    }

    fun restartStreak(habit: HabitEntity) {
        viewModelScope.launch {
            restartHabitUseCase(habit)
        }
    }

    fun updateHabit(habit: HabitEntity) {
        viewModelScope.launch {
            updateHabitUseCase(habit)
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as HabitWorkApp
                val container = app.container
                StreaksViewModel(
                    container.habitRepository,
                    container.addHabitUseCase,
                    container.deleteHabitUseCase,
                    container.relapseHabitUseCase,
                    container.restartHabitUseCase,
                    container.updateHabitUseCase,
                    container.timeProvider
                )
            }
        }
    }
}

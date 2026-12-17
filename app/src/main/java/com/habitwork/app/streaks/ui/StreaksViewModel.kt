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
import com.habitwork.app.domain.habit.CompletionDayStatus
import com.habitwork.app.domain.habit.FreezeReason
import com.habitwork.app.domain.habit.HabitCompletionProjector
import com.habitwork.app.domain.habit.HabitDayRecord
import com.habitwork.app.domain.habit.HabitSchedule
import com.habitwork.app.domain.habit.HabitStatistics
import com.habitwork.app.domain.habit.HabitStatisticsEngine
import com.habitwork.app.domain.habit.ScheduleKind
import com.habitwork.app.domain.habit.StreakEngine
import com.habitwork.app.domain.habit.toHabitSchedule
import com.habitwork.app.domain.repository.HabitHistoryRepository
import com.habitwork.app.domain.repository.HabitRepository
import com.habitwork.app.domain.usecase.habit.AddHabitUseCase
import com.habitwork.app.domain.usecase.habit.CompleteHabitDayUseCase
import com.habitwork.app.domain.usecase.habit.DeleteHabitUseCase
import com.habitwork.app.domain.usecase.habit.FreezeHabitDayUseCase
import com.habitwork.app.domain.usecase.habit.RefreshHabitStreakUseCase
import com.habitwork.app.domain.usecase.habit.RelapseHabitUseCase
import com.habitwork.app.domain.usecase.habit.RestartHabitUseCase
import com.habitwork.app.domain.usecase.habit.UndoHabitCompletionUseCase
import com.habitwork.app.domain.usecase.habit.UndoHabitFreezeUseCase
import com.habitwork.app.domain.usecase.habit.UpdateHabitScheduleUseCase
import com.habitwork.app.domain.usecase.habit.UpdateHabitUseCase
import com.habitwork.app.util.HabitUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate

data class StreaksState(
    val habits: List<HabitWithStreak> = emptyList(),
    val isLoading: Boolean = false
)

data class HabitWithStreak(
    val habit: HabitEntity,
    val currentStreakDays: Long,
    val longestStreakDays: Long,
    val formattedStreak: String,
    val formattedLongestStreak: String,
    val today: LocalDate,
    val todayStatus: CompletionDayStatus? = null,
    val completedToday: Boolean = false,
    val todayScheduled: Boolean = false,
    val recentDays: List<HabitDayRecord> = emptyList(),
    val currentSchedule: HabitSchedule? = null,
    val statistics: HabitStatistics? = null,
)

class StreaksViewModel(
    private val repository: HabitRepository,
    private val historyRepository: HabitHistoryRepository,
    private val addHabitUseCase: AddHabitUseCase,
    private val deleteHabitUseCase: DeleteHabitUseCase,
    private val relapseHabitUseCase: RelapseHabitUseCase,
    private val restartHabitUseCase: RestartHabitUseCase,
    private val updateHabitUseCase: UpdateHabitUseCase,
    private val completeHabitDayUseCase: CompleteHabitDayUseCase,
    private val undoHabitCompletionUseCase: UndoHabitCompletionUseCase,
    private val freezeHabitDayUseCase: FreezeHabitDayUseCase,
    private val undoHabitFreezeUseCase: UndoHabitFreezeUseCase,
    private val updateHabitScheduleUseCase: UpdateHabitScheduleUseCase,
    private val refreshHabitStreakUseCase: RefreshHabitStreakUseCase,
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
            combine(
                repository.allHabits,
                historyRepository.allSchedules,
                historyRepository.allCompletions,
                historyRepository.allFreezes,
            ) { habits, schedules, completions, freezes ->
                val now = timeProvider.nowInstant()
                val fallbackZone = timeProvider.zoneId().id
                habits.map { habit ->
                    val habitSchedules = schedules
                        .filter { it.habitId == habit.id }
                        .map { it.toHabitSchedule() }
                    val completedDates = completions
                        .filter { it.habitId == habit.id }
                        .map { it.scheduledLocalDate }
                        .toSet()
                    val frozenDates = freezes
                        .filter { it.habitId == habit.id }
                        .map { it.localDate }
                        .toSet()
                    val projection = HabitCompletionProjector.project(
                        isRoutine = habit.kind == HabitKind.ROUTINE,
                        schedules = habitSchedules,
                        completedDates = completedDates,
                        frozenDates = frozenDates,
                        nowInstant = now,
                        fallbackZoneId = fallbackZone,
                        days = HISTORY_DAYS,
                    )
                    val currentSchedule = StreakEngine.currentSchedule(habitSchedules)
                    val withStreak = if (habit.kind == HabitKind.ROUTINE) {
                        val streak = StreakEngine.calculateRoutine(
                            schedules = habitSchedules,
                            completedDates = completedDates,
                            frozenDates = frozenDates,
                            today = projection.today,
                        )
                        val statistics = HabitStatisticsEngine.calculateRoutine(
                            schedules = habitSchedules,
                            completedDates = completedDates,
                            frozenDates = frozenDates,
                            today = projection.today,
                        )
                        HabitWithStreak(
                            habit = habit,
                            currentStreakDays = streak.currentStreakDays.toLong(),
                            longestStreakDays = streak.longestStreakDays.toLong(),
                            formattedStreak = "${streak.currentStreakDays}d streak",
                            formattedLongestStreak = "${streak.longestStreakDays}d longest streak",
                            today = projection.today,
                            todayStatus = projection.todayStatus,
                            completedToday = projection.completedToday,
                            todayScheduled = projection.todayScheduled,
                            recentDays = projection.recentDays,
                            currentSchedule = currentSchedule,
                            statistics = statistics,
                        )
                    } else {
                        val currentDays = HabitUtils.calculateCurrentStreak(habit, timeProvider)
                        val longestDays = habit.longestStreakMillis / DAY_MILLIS
                        HabitWithStreak(
                            habit = habit,
                            currentStreakDays = currentDays,
                            longestStreakDays = longestDays,
                            formattedStreak = HabitUtils.formatStreak(habit, timeProvider),
                            formattedLongestStreak = HabitUtils.formatLongestStreak(habit),
                            today = projection.today,
                            todayStatus = projection.todayStatus,
                            completedToday = projection.completedToday,
                            todayScheduled = projection.todayScheduled,
                            recentDays = projection.recentDays,
                            currentSchedule = currentSchedule,
                            statistics = HabitStatisticsEngine.calculateAbstinence(
                                currentCleanDays = currentDays.coerceAtLeast(0L).toInt(),
                                longestCleanDays = longestDays.coerceAtLeast(0L).toInt(),
                            ),
                        )
                    }
                    withStreak
                }
            }.collect { habitList ->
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
            refreshHabitStreakUseCase(habit.id)
        }
    }

    fun restartStreak(habit: HabitEntity) {
        viewModelScope.launch {
            restartHabitUseCase(habit)
            refreshHabitStreakUseCase(habit.id)
        }
    }

    fun updateHabit(habit: HabitEntity) {
        viewModelScope.launch {
            updateHabitUseCase(habit)
        }
    }

    fun completeHabitDay(habitId: Long, date: LocalDate) {
        viewModelScope.launch {
            completeHabitDayUseCase(habitId, date)
            refreshHabitStreakUseCase(habitId)
        }
    }

    fun completeHabitDay(habitId: Long) {
        viewModelScope.launch {
            completeHabitDayUseCase(habitId)
            refreshHabitStreakUseCase(habitId)
        }
    }

    fun undoHabitCompletion(habitId: Long, date: LocalDate) {
        viewModelScope.launch {
            undoHabitCompletionUseCase(habitId, date)
            refreshHabitStreakUseCase(habitId)
        }
    }

    fun freezeHabitDay(habitId: Long, date: LocalDate? = null) {
        viewModelScope.launch {
            freezeHabitDayUseCase(habitId, date, FreezeReason.MANUAL)
            refreshHabitStreakUseCase(habitId)
        }
    }

    fun undoHabitFreeze(habitId: Long, date: LocalDate) {
        viewModelScope.launch {
            undoHabitFreezeUseCase(habitId, date)
            refreshHabitStreakUseCase(habitId)
        }
    }

    fun updateHabitSchedule(
        habitId: Long,
        kind: ScheduleKind,
        intervalDays: Int,
        weekdays: Set<DayOfWeek>,
    ) {
        viewModelScope.launch {
            updateHabitScheduleUseCase(habitId, kind, intervalDays, weekdays)
            refreshHabitStreakUseCase(habitId)
        }
    }

    companion object {
        private const val HISTORY_DAYS = 14
        private const val DAY_MILLIS = 1000L * 60 * 60 * 24

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as HabitWorkApp
                val container = app.container
                StreaksViewModel(
                    container.habitRepository,
                    container.habitHistoryRepository,
                    container.addHabitUseCase,
                    container.deleteHabitUseCase,
                    container.relapseHabitUseCase,
                    container.restartHabitUseCase,
                    container.updateHabitUseCase,
                    container.completeHabitDayUseCase,
                    container.undoHabitCompletionUseCase,
                    container.freezeHabitDayUseCase,
                    container.undoHabitFreezeUseCase,
                    container.updateHabitScheduleUseCase,
                    container.refreshHabitStreakUseCase,
                    container.timeProvider
                )
            }
        }
    }
}

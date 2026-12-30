package com.habitwork.app.streaks.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.habitwork.app.HabitWorkApp
import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.HabitCompletionEntity
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.HabitReminderEntity
import com.habitwork.app.data.db.HabitScheduleEntity
import com.habitwork.app.data.db.StreakFreezeEntity
import com.habitwork.app.domain.habit.CompletionDayStatus
import com.habitwork.app.domain.habit.FreezeReason
import com.habitwork.app.domain.habit.HabitCompletionProjector
import com.habitwork.app.domain.habit.HabitDayRecord
import com.habitwork.app.domain.habit.HabitSchedule
import com.habitwork.app.domain.habit.HabitStatistics
import com.habitwork.app.domain.habit.HabitStatisticsEngine
import com.habitwork.app.domain.habit.MilestoneCelebrationDetector
import com.habitwork.app.domain.habit.ScheduleKind
import com.habitwork.app.domain.habit.StreakEngine
import com.habitwork.app.domain.habit.toHabitSchedule
import com.habitwork.app.domain.reminder.HabitReminder
import com.habitwork.app.domain.reminder.QuietHoursSettings
import com.habitwork.app.domain.reminder.ReminderSettingsRepository
import com.habitwork.app.domain.reminder.toHabitReminder
import com.habitwork.app.domain.repository.HabitHistoryRepository
import com.habitwork.app.domain.repository.HabitRepository
import com.habitwork.app.domain.repository.ReminderRepository
import com.habitwork.app.domain.usecase.habit.AddHabitUseCase
import com.habitwork.app.domain.usecase.habit.ArchiveHabitUseCase
import com.habitwork.app.domain.usecase.habit.CompleteHabitDayUseCase
import com.habitwork.app.domain.usecase.habit.DeleteHabitUseCase
import com.habitwork.app.domain.usecase.habit.FreezeHabitDayUseCase
import com.habitwork.app.domain.usecase.habit.RefreshHabitStreakUseCase
import com.habitwork.app.domain.usecase.habit.RelapseHabitUseCase
import com.habitwork.app.domain.usecase.habit.RestartHabitUseCase
import com.habitwork.app.domain.usecase.habit.RestoreHabitUseCase
import com.habitwork.app.domain.usecase.habit.UndoHabitCompletionUseCase
import com.habitwork.app.domain.usecase.habit.UndoHabitFreezeUseCase
import com.habitwork.app.domain.usecase.habit.UpdateHabitScheduleUseCase
import com.habitwork.app.domain.usecase.habit.UpdateHabitUseCase
import com.habitwork.app.domain.usecase.reminder.AddReminderUseCase
import com.habitwork.app.domain.usecase.reminder.DeleteReminderUseCase
import com.habitwork.app.domain.usecase.reminder.ToggleReminderUseCase
import com.habitwork.app.domain.usecase.reminder.UpdateReminderUseCase
import com.habitwork.app.util.HabitUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate

data class MilestoneCelebration(
    val habitId: Long,
    val habitName: String,
    val days: Int,
)

data class StreaksState(
    val habits: List<HabitWithStreak> = emptyList(),
    val archivedHabits: List<HabitWithStreak> = emptyList(),
    val isLoading: Boolean = false,
    val quietHours: QuietHoursSettings = QuietHoursSettings(),
    val milestoneCelebration: MilestoneCelebration? = null,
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
    val reminders: List<HabitReminder> = emptyList(),
)

class StreaksViewModel(
    private val repository: HabitRepository,
    private val historyRepository: HabitHistoryRepository,
    private val reminderRepository: ReminderRepository,
    private val reminderSettingsRepository: ReminderSettingsRepository,
    private val addHabitUseCase: AddHabitUseCase,
    private val deleteHabitUseCase: DeleteHabitUseCase,
    private val archiveHabitUseCase: ArchiveHabitUseCase,
    private val restoreHabitUseCase: RestoreHabitUseCase,
    private val relapseHabitUseCase: RelapseHabitUseCase,
    private val restartHabitUseCase: RestartHabitUseCase,
    private val updateHabitUseCase: UpdateHabitUseCase,
    private val completeHabitDayUseCase: CompleteHabitDayUseCase,
    private val undoHabitCompletionUseCase: UndoHabitCompletionUseCase,
    private val freezeHabitDayUseCase: FreezeHabitDayUseCase,
    private val undoHabitFreezeUseCase: UndoHabitFreezeUseCase,
    private val updateHabitScheduleUseCase: UpdateHabitScheduleUseCase,
    private val refreshHabitStreakUseCase: RefreshHabitStreakUseCase,
    private val addReminderUseCase: AddReminderUseCase,
    private val updateReminderUseCase: UpdateReminderUseCase,
    private val deleteReminderUseCase: DeleteReminderUseCase,
    private val toggleReminderUseCase: ToggleReminderUseCase,
    private val timeProvider: TimeProvider
) : ViewModel() {

    private val _state = MutableStateFlow(StreaksState(isLoading = true))
    val state = _state
    private val previousBestByHabit = mutableMapOf<Long, Int>()
    private val celebratedMilestonesByHabit = mutableMapOf<Long, Int>()

    init {
        _state.update { it.copy(quietHours = reminderSettingsRepository.get()) }
        loadHabits()
    }

    private data class HabitHistoryData(
        val schedules: List<HabitScheduleEntity>,
        val completions: List<HabitCompletionEntity>,
        val freezes: List<StreakFreezeEntity>,
        val reminders: List<HabitReminderEntity>,
    )

    private fun loadHabits() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            val historyFlow = combine(
                historyRepository.allSchedules,
                historyRepository.allCompletions,
                historyRepository.allFreezes,
                reminderRepository.allReminders,
            ) { schedules, completions, freezes, reminders ->
                HabitHistoryData(schedules, completions, freezes, reminders)
            }
            combine(
                repository.allHabits,
                repository.archivedHabits,
                historyFlow,
            ) { habits, archivedHabits, history ->
                val now = timeProvider.nowInstant()
                val fallbackZone = timeProvider.zoneId().id
                habits.map { buildHabitWithStreak(it, history, now, fallbackZone) } to
                    archivedHabits.map { buildHabitWithStreak(it, history, now, fallbackZone) }
            }.collect { (habitList, archivedList) ->
                val celebration = detectMilestoneCelebration(habitList)
                _state.update {
                    it.copy(
                        habits = habitList,
                        archivedHabits = archivedList,
                        isLoading = false,
                        milestoneCelebration = celebration ?: it.milestoneCelebration,
                    )
                }
            }
        }
    }

    private fun detectMilestoneCelebration(habitList: List<HabitWithStreak>): MilestoneCelebration? {
        var celebration: MilestoneCelebration? = null
        habitList.forEach { item ->
            val id = item.habit.id
            val best = maxOf(item.currentStreakDays, item.longestStreakDays)
                .coerceAtLeast(0L)
                .coerceAtMost(Int.MAX_VALUE.toLong())
                .toInt()
            val previous = previousBestByHabit[id]
            if (previous == null) {
                previousBestByHabit[id] = best
            } else {
                if (best > previous) {
                    val reached = MilestoneCelebrationDetector.newlyReached(previous, best)
                    val lastCelebrated = celebratedMilestonesByHabit[id] ?: 0
                    if (reached != null && reached > lastCelebrated) {
                        celebratedMilestonesByHabit[id] = reached
                        celebration = MilestoneCelebration(
                            habitId = id,
                            habitName = item.habit.name,
                            days = reached,
                        )
                    }
                }
                previousBestByHabit[id] = best
            }
        }
        return celebration
    }

    fun dismissMilestoneCelebration() {
        _state.update { it.copy(milestoneCelebration = null) }
    }

    private fun buildHabitWithStreak(
        habit: HabitEntity,
        history: HabitHistoryData,
        now: java.time.Instant,
        fallbackZone: String,
    ): HabitWithStreak {
        val habitSchedules = history.schedules
            .filter { it.habitId == habit.id }
            .map { it.toHabitSchedule() }
        val completedDates = history.completions
            .filter { it.habitId == habit.id }
            .map { it.scheduledLocalDate }
            .toSet()
        val frozenDates = history.freezes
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
        val habitReminders = history.reminders
            .filter { it.habitId == habit.id }
            .map { it.toHabitReminder() }
        return if (habit.kind == HabitKind.ROUTINE) {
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
                reminders = habitReminders,
            )
        } else {
            val currentDays = HabitUtils.calculateCurrentStreak(habit, timeProvider)
            val storedLongestDays = habit.longestStreakMillis / DAY_MILLIS
            // An active streak also counts toward the longest streak, even before a relapse.
            val longestDays = maxOf(currentDays, storedLongestDays)
            HabitWithStreak(
                habit = habit,
                currentStreakDays = currentDays,
                longestStreakDays = longestDays,
                formattedStreak = HabitUtils.formatStreak(habit, timeProvider),
                formattedLongestStreak = "${longestDays}d longest clean",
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
                reminders = habitReminders,
            )
        }
    }

    fun addHabit(name: String, kind: HabitKind, alarmHour: Int?, alarmMinute: Int?, iconName: String = "") {
        viewModelScope.launch {
            addHabitUseCase(name, kind, alarmHour, alarmMinute, iconName)
        }
    }

    fun archiveHabit(habitId: Long) {
        viewModelScope.launch {
            archiveHabitUseCase(habitId)
        }
    }

    fun restoreHabit(habitId: Long) {
        viewModelScope.launch {
            restoreHabitUseCase(habitId)
        }
    }

    /** Permanent delete. Only offered for archived habits in the UI. */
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

    fun saveReminder(reminder: HabitReminder) {
        viewModelScope.launch {
            runCatching {
                if (reminder.id == 0L) {
                    addReminderUseCase(
                        habitId = reminder.habitId,
                        hour = reminder.hour,
                        minute = reminder.minute,
                        weekdays = reminder.weekdays,
                        type = reminder.type,
                        enabled = reminder.enabled,
                        snoozeMinutes = reminder.snoozeMinutes,
                        soundUri = reminder.soundUri,
                        vibration = reminder.vibration,
                    )
                } else {
                    updateReminderUseCase(reminder)
                }
            }
        }
    }

    fun deleteReminder(reminderId: Long) {
        viewModelScope.launch {
            runCatching { deleteReminderUseCase(reminderId) }
        }
    }

    fun toggleReminder(reminderId: Long, enabled: Boolean) {
        viewModelScope.launch {
            runCatching { toggleReminderUseCase(reminderId, enabled) }
        }
    }

    /** Re-reads quiet hours, for example after a change in Settings. */
    fun refreshQuietHours() {
        _state.update { it.copy(quietHours = reminderSettingsRepository.get()) }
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
                    container.reminderRepository,
                    container.reminderSettingsRepository,
                    container.addHabitUseCase,
                    container.deleteHabitUseCase,
                    container.archiveHabitUseCase,
                    container.restoreHabitUseCase,
                    container.relapseHabitUseCase,
                    container.restartHabitUseCase,
                    container.updateHabitUseCase,
                    container.completeHabitDayUseCase,
                    container.undoHabitCompletionUseCase,
                    container.freezeHabitDayUseCase,
                    container.undoHabitFreezeUseCase,
                    container.updateHabitScheduleUseCase,
                    container.refreshHabitStreakUseCase,
                    container.addReminderUseCase,
                    container.updateReminderUseCase,
                    container.deleteReminderUseCase,
                    container.toggleReminderUseCase,
                    container.timeProvider
                )
            }
        }
    }
}

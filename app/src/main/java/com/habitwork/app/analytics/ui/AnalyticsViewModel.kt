package com.habitwork.app.analytics.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.habitwork.app.HabitWorkApp
import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.DayReviewEntity
import com.habitwork.app.data.db.HabitCompletionEntity
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.HabitScheduleEntity
import com.habitwork.app.data.db.StreakFreezeEntity
import com.habitwork.app.data.db.TaskEntity
import com.habitwork.app.data.db.TaskStatus
import com.habitwork.app.domain.analytics.Achievement
import com.habitwork.app.domain.analytics.AchievementCalculator
import com.habitwork.app.domain.analytics.AchievementFacts
import com.habitwork.app.domain.analytics.AnalyticsRange
import com.habitwork.app.domain.analytics.FocusAnalyticsCalculator
import com.habitwork.app.domain.analytics.FocusTotals
import com.habitwork.app.domain.analytics.HabitAnalytics
import com.habitwork.app.domain.analytics.HabitAnalyticsCalculator
import com.habitwork.app.domain.analytics.HabitAnalyticsFacts
import com.habitwork.app.domain.analytics.MoodRecord
import com.habitwork.app.domain.analytics.MoodTrend
import com.habitwork.app.domain.analytics.MoodTrendCalculator
import com.habitwork.app.domain.analytics.TaskThroughput
import com.habitwork.app.domain.analytics.TaskThroughputCalculator
import com.habitwork.app.domain.analytics.TaskThroughputInput
import com.habitwork.app.domain.focus.FocusSession
import com.habitwork.app.domain.focus.FocusSessionStatus
import com.habitwork.app.domain.habit.toHabitSchedule
import com.habitwork.app.domain.journal.JournalEntry
import com.habitwork.app.domain.repository.FocusRepository
import com.habitwork.app.domain.repository.HabitHistoryRepository
import com.habitwork.app.domain.repository.HabitRepository
import com.habitwork.app.domain.repository.JournalRepository
import com.habitwork.app.domain.repository.ReviewRepository
import com.habitwork.app.domain.repository.TaskRepository
import com.habitwork.app.util.DateUtils
import com.habitwork.app.util.HabitUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate

data class AnalyticsState(
    val isLoading: Boolean = true,
    val today: LocalDate = LocalDate.of(1970, 1, 1),
    val rangeDays: Int = AnalyticsViewModel.DEFAULT_RANGE_DAYS,
    val moodTrend: MoodTrend = MoodTrend(),
    val habitAnalytics: HabitAnalytics = HabitAnalytics(),
    val taskThroughput: TaskThroughput = TaskThroughput(),
    val focusTotals: FocusTotals = FocusTotals(),
    val achievements: List<Achievement> = emptyList(),
    val unlockedAchievements: Int = 0,
)

private data class HabitSnapshot(
    val habits: List<HabitEntity>,
    val schedules: List<HabitScheduleEntity>,
    val completions: List<HabitCompletionEntity>,
    val freezes: List<StreakFreezeEntity>,
)

private data class ActivitySnapshot(
    val tasks: List<TaskEntity>,
    val sessions: List<FocusSession>,
    val reviews: List<DayReviewEntity>,
    val entries: List<JournalEntry>,
)

class AnalyticsViewModel(
    private val habitRepository: HabitRepository,
    private val historyRepository: HabitHistoryRepository,
    private val taskRepository: TaskRepository,
    private val focusRepository: FocusRepository,
    private val reviewRepository: ReviewRepository,
    private val journalRepository: JournalRepository,
    private val timeProvider: TimeProvider,
) : ViewModel() {

    private val _state = MutableStateFlow(AnalyticsState())
    val state = _state

    private val rangeDays = MutableStateFlow(DEFAULT_RANGE_DAYS)

    init {
        viewModelScope.launch {
            val habitFlow = combine(
                habitRepository.allHabits,
                historyRepository.allSchedules,
                historyRepository.allCompletions,
                historyRepository.allFreezes,
            ) { habits, schedules, completions, freezes ->
                HabitSnapshot(habits, schedules, completions, freezes)
            }
            val activityFlow = combine(
                taskRepository.observeAllTasks(),
                focusRepository.observeAllSessions(),
                reviewRepository.observeAllReviews(),
                journalRepository.observeAllEntries(),
            ) { tasks, sessions, reviews, entries ->
                ActivitySnapshot(tasks, sessions, reviews, entries)
            }
            combine(habitFlow, activityFlow, rangeDays) { habits, activity, days ->
                buildState(habits, activity, days)
            }.collect { newState ->
                _state.update { newState }
            }
        }
    }

    fun setRangeDays(days: Int) {
        if (days in RANGE_OPTIONS) rangeDays.value = days
    }

    private fun buildState(
        snapshot: HabitSnapshot,
        activity: ActivitySnapshot,
        days: Int,
    ): AnalyticsState {
        val today = timeProvider.today()
        val range = AnalyticsRange.lastDays(today, days)
        val zone = timeProvider.zoneId()

        val schedulesByHabit = snapshot.schedules.groupBy { it.habitId }
        val completionsByHabit = snapshot.completions.groupBy { it.habitId }
        val freezesByHabit = snapshot.freezes.groupBy { it.habitId }

        val habitFacts = snapshot.habits.map { habit ->
            val currentAbstinence = HabitUtils.calculateCurrentStreak(habit, timeProvider)
                .coerceAtLeast(0L)
                .coerceAtMost(Int.MAX_VALUE.toLong())
                .toInt()
            val storedLongest = (habit.longestStreakMillis / MILLIS_PER_DAY)
                .coerceAtLeast(0L)
                .coerceAtMost(Int.MAX_VALUE.toLong())
                .toInt()
            HabitAnalyticsFacts(
                habitId = habit.id,
                name = habit.name,
                isRoutine = habit.kind == HabitKind.ROUTINE,
                schedules = schedulesByHabit[habit.id]
                    .orEmpty()
                    .sortedWith(compareBy({ it.effectiveFrom }, { it.id }))
                    .map { it.toHabitSchedule() },
                completedDates = completionsByHabit[habit.id]
                    .orEmpty()
                    .map { it.scheduledLocalDate }
                    .toSet(),
                frozenDates = freezesByHabit[habit.id]
                    .orEmpty()
                    .map { it.localDate }
                    .toSet(),
                currentAbstinenceDays = currentAbstinence,
                longestAbstinenceDays = maxOf(storedLongest, currentAbstinence),
            )
        }
        val habitAnalytics = HabitAnalyticsCalculator.calculate(habitFacts, range, today)

        val moodTrend = MoodTrendCalculator.calculate(
            records = activity.reviews.map { review ->
                MoodRecord(
                    date = DateUtils.parseDayKey(review.dayKey),
                    mood = review.mood,
                )
            },
            range = range,
        )

        val taskInputs = activity.tasks.map { task ->
            TaskThroughputInput(
                createdOn = task.createdAt.toLocalDate(),
                completedOn = task.completedAtEpochMillis?.let {
                    Instant.ofEpochMilli(it).atZone(zone).toLocalDate()
                },
                skippedOn = task.skippedAtEpochMillis?.let {
                    Instant.ofEpochMilli(it).atZone(zone).toLocalDate()
                },
                isDone = task.status == TaskStatus.DONE,
            )
        }
        val taskThroughput = TaskThroughputCalculator.calculate(taskInputs, range)

        val focusTotals = FocusAnalyticsCalculator.calculate(activity.sessions, range)

        val completedFocus = activity.sessions.filter { it.status == FocusSessionStatus.COMPLETED }
        val achievementFacts = AchievementFacts(
            habitCheckIns = snapshot.completions.size,
            bestStreakDays = maxOf(
                habitAnalytics.bestCurrentStreakDays,
                habitAnalytics.bestLongestStreakDays,
            ),
            completedTasks = activity.tasks.count { it.status == TaskStatus.DONE },
            completedFocusSessions = completedFocus.size,
            focusMinutes = completedFocus.sumOf { it.focusElapsedMillis } / 60_000L,
            completedReviews = activity.reviews.count { it.completedAt != null },
            journalEntries = activity.entries.size,
        )
        val achievements = AchievementCalculator.evaluate(achievementFacts)

        return AnalyticsState(
            isLoading = false,
            today = today,
            rangeDays = days,
            moodTrend = moodTrend,
            habitAnalytics = habitAnalytics,
            taskThroughput = taskThroughput,
            focusTotals = focusTotals,
            achievements = achievements,
            unlockedAchievements = achievements.count { it.achieved },
        )
    }

    companion object {
        const val DEFAULT_RANGE_DAYS = 30
        val RANGE_OPTIONS = listOf(7, 30, 90)
        private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as HabitWorkApp
                val container = app.container
                AnalyticsViewModel(
                    habitRepository = container.habitRepository,
                    historyRepository = container.habitHistoryRepository,
                    taskRepository = container.taskRepository,
                    focusRepository = container.focusRepository,
                    reviewRepository = container.reviewRepository,
                    journalRepository = container.journalRepository,
                    timeProvider = container.timeProvider,
                )
            }
        }
    }
}

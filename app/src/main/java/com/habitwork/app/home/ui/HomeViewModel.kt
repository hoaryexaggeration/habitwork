package com.habitwork.app.home.ui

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
import com.habitwork.app.data.db.TaskEntity
import com.habitwork.app.data.db.TaskStatus
import com.habitwork.app.domain.habit.HabitCompletionProjector
import com.habitwork.app.domain.habit.StreakEngine
import com.habitwork.app.domain.habit.toHabitSchedule
import com.habitwork.app.domain.repository.HabitHistoryRepository
import com.habitwork.app.domain.repository.HabitRepository
import com.habitwork.app.domain.repository.TaskRepository
import com.habitwork.app.domain.task.TaskPriority
import com.habitwork.app.domain.task.TaskRecurrenceCalculator
import com.habitwork.app.util.HabitUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class RoutineSummaryUi(
    val habitId: Long,
    val name: String,
    val completedToday: Boolean,
    val scheduledToday: Boolean,
    val currentStreakDays: Long,
)

data class HomeTaskUi(
    val id: Long,
    val title: String,
    val dayKey: String,
    val hour: Int?,
    val minute: Int?,
    val priority: TaskPriority,
    val status: TaskStatus,
    val overdue: Boolean,
)

data class HomeState(
    val isLoading: Boolean = true,
    val today: LocalDate = LocalDate.now(),
    val routineDoneToday: Int = 0,
    val routineTotalToday: Int = 0,
    val routines: List<RoutineSummaryUi> = emptyList(),
    val todayTaskDone: Int = 0,
    val todayTaskTotal: Int = 0,
    val pendingTaskCount: Int = 0,
    val overdueTaskCount: Int = 0,
    val todayTasks: List<HomeTaskUi> = emptyList(),
    val highPriorityTasks: List<HomeTaskUi> = emptyList(),
    val bestStreakDays: Long = 0,
)

class HomeViewModel(
    private val habitRepository: HabitRepository,
    private val historyRepository: HabitHistoryRepository,
    private val taskRepository: TaskRepository,
    private val timeProvider: TimeProvider,
) : ViewModel() {

    private val _state = MutableStateFlow(HomeState(isLoading = true, today = timeProvider.today()))
    val state = _state

    init {
        loadHome()
    }

    private fun loadHome() {
        viewModelScope.launch {
            combine(
                habitRepository.allHabits,
                historyRepository.allSchedules,
                historyRepository.allCompletions,
                historyRepository.allFreezes,
                taskRepository.observeAllTasks(),
            ) { habits, schedules, completions, freezes, tasks ->
                buildHomeState(
                    habits = habits,
                    schedules = schedules,
                    completions = completions,
                    freezes = freezes,
                    tasks = tasks,
                )
            }.collect { homeState ->
                _state.update { homeState }
            }
        }
    }

    private fun buildHomeState(
        habits: List<HabitEntity>,
        schedules: List<com.habitwork.app.data.db.HabitScheduleEntity>,
        completions: List<com.habitwork.app.data.db.HabitCompletionEntity>,
        freezes: List<com.habitwork.app.data.db.StreakFreezeEntity>,
        tasks: List<TaskEntity>,
    ): HomeState {
        val now = timeProvider.nowInstant()
        val fallbackZone = timeProvider.zoneId().id
        val today = timeProvider.today()
        val todayKey = today.format(TimeProvider.DAY_FORMATTER)

        var bestStreak = 0L
        val routines = habits.mapNotNull { habit ->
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
                days = 1,
            )
            if (habit.kind == HabitKind.ROUTINE) {
                val streak = StreakEngine.calculateRoutine(
                    schedules = habitSchedules,
                    completedDates = completedDates,
                    frozenDates = frozenDates,
                    today = projection.today,
                ).currentStreakDays.toLong()
                if (streak > bestStreak) bestStreak = streak
                RoutineSummaryUi(
                    habitId = habit.id,
                    name = habit.name,
                    completedToday = projection.completedToday,
                    scheduledToday = projection.todayScheduled,
                    currentStreakDays = streak,
                )
            } else {
                val streak = HabitUtils.calculateCurrentStreak(habit, timeProvider)
                if (streak > bestStreak) bestStreak = streak
                null
            }
        }.sortedWith(
            compareBy<RoutineSummaryUi>(
                { routineOrder(it) },
                { -it.currentStreakDays },
                { it.name.lowercase() },
            )
        )

        val activeTasks = tasks.filter { !it.archived }
        val routineTotal = maxOf(
            routines.count { it.scheduledToday },
            routines.count { it.completedToday },
        )
        val todayTasks = activeTasks
            .filter { it.dayKey == todayKey }
            .sortedWith(
                compareBy<TaskEntity>(
                    { taskStatusOrder(it) },
                    { priorityOrder(it.priority) },
                    { it.hour == null },
                    { it.hour ?: 0 },
                    { it.minute ?: 0 },
                    { it.id },
                )
            )
            .map { it.toUi(today) }
        val pendingTasks = activeTasks.filter { it.status == TaskStatus.PENDING }
        val highPriorityTasks = pendingTasks
            .filter { it.priority == TaskPriority.HIGH }
            .sortedWith(
                compareBy<TaskEntity>(
                    { it.dayKey },
                    { it.hour == null },
                    { it.hour ?: 0 },
                    { it.minute ?: 0 },
                    { it.id },
                )
            )
            .map { it.toUi(today) }

        return HomeState(
            isLoading = false,
            today = today,
            routineDoneToday = routines.count { it.completedToday },
            routineTotalToday = routineTotal,
            routines = routines,
            todayTaskDone = todayTasks.count { it.status == TaskStatus.DONE },
            todayTaskTotal = todayTasks.size,
            pendingTaskCount = pendingTasks.size,
            overdueTaskCount = pendingTasks.count {
                TaskRecurrenceCalculator.isOverdue(
                    dayKey = it.dayKey,
                    status = it.status,
                    archived = it.archived,
                    today = today,
                )
            },
            todayTasks = todayTasks,
            highPriorityTasks = highPriorityTasks,
            bestStreakDays = bestStreak,
        )
    }

    private fun TaskEntity.toUi(today: LocalDate): HomeTaskUi = HomeTaskUi(
        id = id,
        title = title,
        dayKey = dayKey,
        hour = hour,
        minute = minute,
        priority = priority,
        status = status,
        overdue = TaskRecurrenceCalculator.isOverdue(
            dayKey = dayKey,
            status = status,
            archived = archived,
            today = today,
        ),
    )

    private fun routineOrder(routine: RoutineSummaryUi): Int = when {
        routine.scheduledToday && !routine.completedToday -> 0
        routine.completedToday -> 1
        else -> 2
    }

    private fun taskStatusOrder(task: TaskEntity): Int = when (task.status) {
        TaskStatus.PENDING -> 0
        TaskStatus.DONE -> 1
        TaskStatus.SKIPPED -> 2
    }

    private fun priorityOrder(priority: TaskPriority): Int = when (priority) {
        TaskPriority.HIGH -> 0
        TaskPriority.MEDIUM -> 1
        TaskPriority.LOW -> 2
        TaskPriority.NONE -> 3
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as HabitWorkApp
                val container = app.container
                HomeViewModel(
                    container.habitRepository,
                    container.habitHistoryRepository,
                    container.taskRepository,
                    container.timeProvider,
                )
            }
        }
    }
}

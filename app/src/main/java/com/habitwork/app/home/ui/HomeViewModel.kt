package com.habitwork.app.home.ui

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
import com.habitwork.app.data.db.HabitReminderEntity
import com.habitwork.app.data.db.HabitScheduleEntity
import com.habitwork.app.data.db.ReviewItemEntity
import com.habitwork.app.data.db.StreakFreezeEntity
import com.habitwork.app.data.db.TaskEntity
import com.habitwork.app.data.db.TaskStatus
import com.habitwork.app.domain.calendar.CalendarEvent
import com.habitwork.app.domain.calendar.CalendarFocusInput
import com.habitwork.app.domain.calendar.CalendarHabitInput
import com.habitwork.app.domain.calendar.CalendarItemProjector
import com.habitwork.app.domain.calendar.CalendarItemType
import com.habitwork.app.domain.calendar.CalendarOccurrenceExpander
import com.habitwork.app.domain.calendar.CalendarTaskInput
import com.habitwork.app.domain.focus.FocusSession
import com.habitwork.app.domain.focus.FocusSessionStatus
import com.habitwork.app.domain.habit.HabitCompletionProjector
import com.habitwork.app.domain.habit.StreakEngine
import com.habitwork.app.domain.habit.WeekdayCodec
import com.habitwork.app.domain.habit.toHabitSchedule
import com.habitwork.app.domain.journal.JournalEntry
import com.habitwork.app.domain.repository.CalendarRepository
import com.habitwork.app.domain.repository.FocusRepository
import com.habitwork.app.domain.repository.HabitHistoryRepository
import com.habitwork.app.domain.repository.HabitRepository
import com.habitwork.app.domain.repository.JournalRepository
import com.habitwork.app.domain.repository.ReminderRepository
import com.habitwork.app.domain.repository.ReviewRepository
import com.habitwork.app.domain.repository.TaskRepository
import com.habitwork.app.domain.task.TaskPriority
import com.habitwork.app.domain.task.TaskRecurrenceCalculator
import com.habitwork.app.domain.usecase.habit.CompleteDayOutcome
import com.habitwork.app.domain.usecase.habit.CompleteHabitDayUseCase
import com.habitwork.app.domain.usecase.habit.UndoHabitCompletionUseCase
import com.habitwork.app.domain.usecase.task.CompleteTaskUseCase
import com.habitwork.app.domain.usecase.task.ReopenTaskUseCase
import com.habitwork.app.util.HabitUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate

enum class ReviewStatus { NONE, PENDING, DONE }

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

data class NextCalendarItemUi(
    val key: String,
    val itemType: CalendarItemType,
    val title: String,
    val startDayKey: String,
    val startHour: Int?,
    val startMinute: Int?,
    val allDay: Boolean,
)

data class CheckInUndoUi(
    val habitId: Long,
    val date: LocalDate,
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
    val nextItems: List<NextCalendarItemUi> = emptyList(),
    val reviewStatus: ReviewStatus = ReviewStatus.NONE,
    val message: String? = null,
    val checkInUndo: CheckInUndoUi? = null,
)

private data class HabitBundle(
    val habits: List<HabitEntity>,
    val schedules: List<HabitScheduleEntity>,
    val completions: List<HabitCompletionEntity>,
    val freezes: List<StreakFreezeEntity>,
)

private data class PlanBundle(
    val tasks: List<TaskEntity>,
    val events: List<CalendarEvent>,
    val reminders: List<HabitReminderEntity>,
)

private data class DayBundle(
    val sessions: List<FocusSession>,
    val review: DayReviewEntity?,
    val reviewItems: List<ReviewItemEntity>,
)

class HomeViewModel(
    private val habitRepository: HabitRepository,
    private val historyRepository: HabitHistoryRepository,
    private val taskRepository: TaskRepository,
    private val calendarRepository: CalendarRepository,
    private val reminderRepository: ReminderRepository,
    private val focusRepository: FocusRepository,
    private val reviewRepository: ReviewRepository,
    private val journalRepository: JournalRepository,
    private val completeHabitDayUseCase: CompleteHabitDayUseCase,
    private val undoHabitCompletionUseCase: UndoHabitCompletionUseCase,
    private val completeTaskUseCase: CompleteTaskUseCase,
    private val reopenTaskUseCase: ReopenTaskUseCase,
    private val timeProvider: TimeProvider,
) : ViewModel() {

    private val today: LocalDate = timeProvider.today()
    private val todayKey: String = today.format(TimeProvider.DAY_FORMATTER)

    private val _state = MutableStateFlow(HomeState(isLoading = true, today = today))
    val state = _state

    init {
        loadHome()
    }

    private fun loadHome() {
        viewModelScope.launch {
            combine(
                combine(
                    habitRepository.allHabits,
                    historyRepository.allSchedules,
                    historyRepository.allCompletions,
                    historyRepository.allFreezes,
                ) { habits, schedules, completions, freezes ->
                    HabitBundle(habits, schedules, completions, freezes)
                },
                combine(
                    taskRepository.observeAllTasks(),
                    calendarRepository.observeAllEvents(),
                    reminderRepository.allReminders,
                ) { tasks, events, reminders ->
                    PlanBundle(tasks, events, reminders)
                },
                combine(
                    focusRepository.observeAllSessions(),
                    reviewRepository.observeReviewForDay(todayKey),
                    reviewRepository.observeItemsForDay(todayKey),
                ) { sessions, review, items ->
                    DayBundle(sessions, review, items)
                },
                journalRepository.observeEntriesForDay(todayKey),
            ) { habitBundle, planBundle, dayBundle, entries ->
                buildHomeState(
                    habitBundle = habitBundle,
                    planBundle = planBundle,
                    dayBundle = dayBundle,
                    journalEntries = entries,
                )
            }.collect { homeState ->
                _state.update { current ->
                    homeState.copy(
                        message = current.message,
                        checkInUndo = current.checkInUndo,
                    )
                }
            }
        }
    }

    /** Quick check-in for a routine row. Offers Undo through [HomeState.checkInUndo]. */
    fun quickCheckIn(habitId: Long) {
        viewModelScope.launch {
            runCatching { completeHabitDayUseCase(habitId) }
                .onSuccess { outcome ->
                    when (outcome) {
                        is CompleteDayOutcome.Recorded -> {
                            if (outcome.created) {
                                _state.update {
                                    it.copy(
                                        checkInUndo = CheckInUndoUi(
                                            habitId = habitId,
                                            date = outcome.completion.scheduledLocalDate,
                                        ),
                                        message = null,
                                    )
                                }
                            } else {
                                _state.update { it.copy(message = "Already checked in today") }
                            }
                        }
                        is CompleteDayOutcome.Rejected ->
                            _state.update { it.copy(message = "Could not check in") }
                    }
                }
                .onFailure { _state.update { it.copy(message = "Could not check in") } }
        }
    }

    fun undoQuickCheckIn() {
        val undo = _state.value.checkInUndo ?: return
        viewModelScope.launch {
            runCatching { undoHabitCompletionUseCase(undo.habitId, undo.date) }
                .onSuccess {
                    _state.update {
                        it.copy(checkInUndo = null, message = "Check-in undone")
                    }
                }
                .onFailure {
                    _state.update { it.copy(checkInUndo = null, message = "Could not undo") }
                }
        }
    }

    fun dismissCheckInUndo() {
        _state.update { it.copy(checkInUndo = null) }
    }

    /** Marks a pending task done, or reopens a done task. */
    fun toggleTaskDone(taskId: Long) {
        viewModelScope.launch {
            val task = taskRepository.getTask(taskId) ?: return@launch
            runCatching {
                if (task.status == TaskStatus.DONE) {
                    reopenTaskUseCase(task)
                } else {
                    completeTaskUseCase(task)
                }
            }.onSuccess {
                _state.update {
                    it.copy(
                        message = if (task.status == TaskStatus.DONE) {
                            "Task reopened"
                        } else {
                            "Task done"
                        }
                    )
                }
            }.onFailure { _state.update { it.copy(message = "Could not update task") } }
        }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null) }
    }

    private fun buildHomeState(
        habitBundle: HabitBundle,
        planBundle: PlanBundle,
        dayBundle: DayBundle,
        journalEntries: List<JournalEntry>,
    ): HomeState {
        val habits = habitBundle.habits
        val schedules = habitBundle.schedules
        val completions = habitBundle.completions
        val freezes = habitBundle.freezes
        val tasks = planBundle.tasks

        val now = timeProvider.nowInstant()
        val fallbackZone = timeProvider.zoneId().id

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
            nextItems = buildNextItems(
                events = planBundle.events,
                tasks = tasks,
                habits = habits,
                reminders = planBundle.reminders,
                sessions = dayBundle.sessions,
            ),
            reviewStatus = reviewStatusFor(
                review = dayBundle.review,
                items = dayBundle.reviewItems,
                entries = journalEntries,
            ),
        )
    }

    private fun buildNextItems(
        events: List<CalendarEvent>,
        tasks: List<TaskEntity>,
        habits: List<HabitEntity>,
        reminders: List<HabitReminderEntity>,
        sessions: List<FocusSession>,
    ): List<NextCalendarItemUi> {
        val rangeStartKey = todayKey
        val rangeEndKey = today.plusDays(NEXT_ITEMS_DAYS.toLong()).format(TimeProvider.DAY_FORMATTER)
        val displayZone = timeProvider.zoneId()
        val occurrences = CalendarOccurrenceExpander.expandAll(
            events = events,
            rangeStartDayKey = rangeStartKey,
            rangeEndDayKey = rangeEndKey,
            displayZone = displayZone,
        )
        val taskInputs = tasks
            .filter { !it.archived }
            .map { task ->
                CalendarTaskInput(
                    id = task.id,
                    title = task.title,
                    dayKey = task.dayKey,
                    hour = task.hour,
                    minute = task.minute,
                    done = task.status == TaskStatus.DONE,
                    archived = task.archived,
                )
            }
        val habitInputs = reminders.mapNotNull { reminder ->
            val habit = habits.firstOrNull { it.id == reminder.habitId } ?: return@mapNotNull null
            CalendarHabitInput(
                reminderId = reminder.id,
                habitId = reminder.habitId,
                title = habit.name,
                hour = reminder.hour,
                minute = reminder.minute,
                weekdays = WeekdayCodec.decode(reminder.weekdays),
                enabled = reminder.enabled,
            )
        }
        val focusInputs = sessions.mapNotNull { session ->
            if (session.status == FocusSessionStatus.CANCELLED) return@mapNotNull null
            val startMillis = session.startedAtEpochMillis
            if (startMillis <= 0L) return@mapNotNull null
            val endMillis = session.endedAtEpochMillis ?: run {
                val planned = session.totalPlannedMillis
                val elapsed = session.elapsedMillis
                val duration = if (planned > 0L) planned else if (elapsed > 0L) elapsed else 5L * 60 * 1000
                startMillis + duration
            }
            val start = Instant.ofEpochMilli(startMillis).atZone(displayZone)
            val end = Instant.ofEpochMilli(endMillis).atZone(displayZone)
            CalendarFocusInput(
                sessionId = session.id,
                title = session.kind.title,
                startDayKey = start.toLocalDate().format(TimeProvider.DAY_FORMATTER),
                startHour = start.hour,
                startMinute = start.minute,
                endDayKey = end.toLocalDate().format(TimeProvider.DAY_FORMATTER),
                endHour = end.hour,
                endMinute = end.minute,
            )
        }
        val linkedTitles = tasks.associate { it.id to it.title }
        val items = CalendarItemProjector.project(
            occurrences = occurrences,
            tasks = taskInputs,
            habitReminders = habitInputs,
            focusSessions = focusInputs,
            linkedTaskTitles = linkedTitles,
            rangeStartDayKey = rangeStartKey,
            rangeEndDayKey = rangeEndKey,
        )
        val now = timeProvider.nowInstant().atZone(displayZone)
        val nowMinutes = now.hour * 60 + now.minute
        return items.asSequence()
            .filterNot { it.itemType == CalendarItemType.TASK && it.done }
            .filter { item ->
                if (item.startDayKey != rangeStartKey || item.allDay) {
                    true
                } else {
                    ((item.startHour ?: 0) * 60 + (item.startMinute ?: 0)) >= nowMinutes
                }
            }
            .take(NEXT_ITEMS_LIMIT)
            .map { item ->
                NextCalendarItemUi(
                    key = item.key,
                    itemType = item.itemType,
                    title = item.title,
                    startDayKey = item.startDayKey,
                    startHour = item.startHour,
                    startMinute = item.startMinute,
                    allDay = item.allDay,
                )
            }
            .toList()
    }

    private fun reviewStatusFor(
        review: DayReviewEntity?,
        items: List<ReviewItemEntity>,
        entries: List<JournalEntry>,
    ): ReviewStatus = when {
        review?.completedAt != null -> ReviewStatus.DONE
        review != null || items.isNotEmpty() || entries.isNotEmpty() -> ReviewStatus.PENDING
        else -> ReviewStatus.NONE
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
        /** Number of days after today shown in "Next up". */
        const val NEXT_ITEMS_DAYS = 3

        /** Maximum number of items shown in "Next up". */
        const val NEXT_ITEMS_LIMIT = 5

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as HabitWorkApp
                val container = app.container
                HomeViewModel(
                    habitRepository = container.habitRepository,
                    historyRepository = container.habitHistoryRepository,
                    taskRepository = container.taskRepository,
                    calendarRepository = container.calendarRepository,
                    reminderRepository = container.reminderRepository,
                    focusRepository = container.focusRepository,
                    reviewRepository = container.reviewRepository,
                    journalRepository = container.journalRepository,
                    completeHabitDayUseCase = container.completeHabitDayUseCase,
                    undoHabitCompletionUseCase = container.undoHabitCompletionUseCase,
                    completeTaskUseCase = container.completeTaskUseCase,
                    reopenTaskUseCase = container.reopenTaskUseCase,
                    timeProvider = container.timeProvider,
                )
            }
        }
    }
}

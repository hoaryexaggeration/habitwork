package com.habitwork.app.home.ui

import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.data.db.DayReviewEntity
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.HabitReminderEntity
import com.habitwork.app.data.db.HabitScheduleEntity
import com.habitwork.app.data.db.HabitState
import com.habitwork.app.data.db.ReviewItemEntity
import com.habitwork.app.data.db.TaskEntity
import com.habitwork.app.data.db.TaskListEntity
import com.habitwork.app.data.db.TaskStatus
import com.habitwork.app.domain.calendar.CalendarEvent
import com.habitwork.app.domain.calendar.CalendarItemType
import com.habitwork.app.domain.focus.FocusSession
import com.habitwork.app.domain.habit.FakeHabitHistoryRepository
import com.habitwork.app.domain.habit.ScheduleKind
import com.habitwork.app.domain.journal.JournalEntry
import com.habitwork.app.domain.repository.CalendarRepository
import com.habitwork.app.domain.repository.FocusRepository
import com.habitwork.app.domain.repository.HabitRepository
import com.habitwork.app.domain.repository.JournalRepository
import com.habitwork.app.domain.repository.ReminderRepository
import com.habitwork.app.domain.repository.ReviewRepository
import com.habitwork.app.domain.repository.TaskRepository
import com.habitwork.app.domain.task.TaskReminderScheduler
import com.habitwork.app.domain.usecase.habit.CompleteHabitDayUseCase
import com.habitwork.app.domain.usecase.habit.UndoHabitCompletionUseCase
import com.habitwork.app.domain.usecase.task.CompleteTaskUseCase
import com.habitwork.app.domain.usecase.task.ReopenTaskUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.lang.reflect.Proxy
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val utc = ZoneId.of("UTC")
    private val nowInstant = Instant.parse("2026-12-24T12:00:00Z")
    private val time = FixedTimeProvider(nowInstant, utc)
    private val today = LocalDate.of(2026, 12, 24)
    private val todayKey = "2026-12-24"

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun defaultValue(type: Class<*>): Any? = when {
        type == java.lang.Boolean.TYPE -> false
        type == Integer.TYPE -> 0
        type == java.lang.Long.TYPE -> 0L
        type == Void.TYPE -> null
        Flow::class.java.isAssignableFrom(type) -> MutableStateFlow<List<Any>>(emptyList())
        List::class.java.isAssignableFrom(type) -> emptyList<Any>()
        else -> null
    }

    @Suppress("UNCHECKED_CAST")
    private inline fun <reified T> proxy(crossinline handler: (String, Array<out Any?>) -> Any?): T =
        Proxy.newProxyInstance(
            T::class.java.classLoader,
            arrayOf(T::class.java),
        ) { _, method, args ->
            handler(method.name, args ?: emptyArray()) ?: defaultValue(method.returnType)
        } as T

    private class FakeTaskReminderScheduler : TaskReminderScheduler {
        override suspend fun schedule(task: TaskEntity) {}
        override suspend fun cancel(taskId: Long) {}
        override suspend fun rescheduleAll() {}
    }

    private fun viewModel(
        habits: List<HabitEntity> = emptyList(),
        history: FakeHabitHistoryRepository = FakeHabitHistoryRepository(),
        tasksFlow: MutableStateFlow<List<TaskEntity>> = MutableStateFlow(emptyList()),
        eventsFlow: MutableStateFlow<List<CalendarEvent>> = MutableStateFlow(emptyList()),
        remindersFlow: MutableStateFlow<List<HabitReminderEntity>> = MutableStateFlow(emptyList()),
        sessionsFlow: MutableStateFlow<List<FocusSession>> = MutableStateFlow(emptyList()),
        reviewFlow: MutableStateFlow<DayReviewEntity?> = MutableStateFlow(null),
        reviewItemsFlow: MutableStateFlow<List<ReviewItemEntity>> = MutableStateFlow(emptyList()),
        entriesFlow: MutableStateFlow<List<JournalEntry>> = MutableStateFlow(emptyList()),
    ): HomeViewModel {
        val habitFlow = MutableStateFlow(habits)
        val habitRepository = proxy<HabitRepository> { name, args ->
            when (name) {
                "getAllHabits" -> habitFlow
                "getHabit" -> habits.firstOrNull { it.id == args[0] as Long }
                "getAllHabitsSnapshot" -> habits
                else -> null
            }
        }
        val taskRepository = proxy<TaskRepository> { name, args ->
            when (name) {
                "observeAllTasks" -> tasksFlow
                "getTask" -> tasksFlow.value.firstOrNull { it.id == args[0] as Long }
                "updateTask" -> {
                    val task = args[0] as TaskEntity
                    tasksFlow.value = tasksFlow.value.map { if (it.id == task.id) task else it }
                    null
                }
                "insertEvent" -> 1L
                "observeLists" -> MutableStateFlow(emptyList<TaskListEntity>())
                else -> null
            }
        }
        val scheduler = FakeTaskReminderScheduler()
        return HomeViewModel(
            habitRepository = habitRepository,
            historyRepository = history,
            taskRepository = taskRepository,
            calendarRepository = proxy<CalendarRepository> { name, _ ->
                if (name == "observeAllEvents") eventsFlow else null
            },
            reminderRepository = proxy<ReminderRepository> { name, _ ->
                if (name == "getAllReminders") remindersFlow else null
            },
            focusRepository = proxy<FocusRepository> { name, _ ->
                if (name == "observeAllSessions") sessionsFlow else null
            },
            reviewRepository = proxy<ReviewRepository> { name, _ ->
                when (name) {
                    "observeReviewForDay" -> reviewFlow
                    "observeItemsForDay" -> reviewItemsFlow
                    else -> null
                }
            },
            journalRepository = proxy<JournalRepository> { name, _ ->
                if (name == "observeEntriesForDay") entriesFlow else null
            },
            completeHabitDayUseCase = CompleteHabitDayUseCase(habitRepository, history, time),
            undoHabitCompletionUseCase = UndoHabitCompletionUseCase(history),
            completeTaskUseCase = CompleteTaskUseCase(taskRepository, scheduler, time),
            reopenTaskUseCase = ReopenTaskUseCase(taskRepository, scheduler, time),
            timeProvider = time,
        )
    }

    private fun event(
        id: Long,
        title: String,
        dayKey: String,
        hour: Int? = null,
        minute: Int = 0,
        allDay: Boolean = false,
    ): CalendarEvent = if (allDay) {
        CalendarEvent(
            id = id,
            title = title,
            startDayKey = dayKey,
            endDayKey = dayKey,
            allDay = true,
            timezoneId = "UTC",
        )
    } else {
        val startHour = hour ?: 0
        CalendarEvent(
            id = id,
            title = title,
            startDayKey = dayKey,
            startHour = startHour,
            startMinute = minute,
            endDayKey = dayKey,
            endHour = (startHour + 1).coerceAtMost(23),
            endMinute = minute,
            allDay = false,
            timezoneId = "UTC",
        )
    }

    private fun task(
        id: Long,
        title: String,
        dayKey: String,
        status: TaskStatus = TaskStatus.PENDING,
        hour: Int? = null,
        minute: Int? = null,
    ): TaskEntity = TaskEntity(
        id = id,
        title = title,
        dayKey = dayKey,
        hour = hour,
        minute = minute,
        status = status,
    )

    @Test
    fun nextItemsShowUpcomingOnlyInOrderAndLimitFive() {
        val eventsFlow = MutableStateFlow(
            listOf(
                event(1, "Morning standup", todayKey, hour = 9),
                event(2, "Dentist", todayKey, hour = 14),
                event(3, "Holiday", todayKey, allDay = true),
                event(4, "Team sync", "2026-12-25", hour = 10),
                event(5, "Gym plan", "2026-12-26", hour = 8),
                event(6, "Trip", "2026-12-27", hour = 9),
                event(7, "Too far", "2026-12-28", hour = 9),
            )
        )
        val tasksFlow = MutableStateFlow(
            listOf(
                task(1, "Pay rent", todayKey, hour = 15, minute = 0),
                task(2, "Done task", todayKey, status = TaskStatus.DONE, hour = 16, minute = 0),
            )
        )
        val vm = viewModel(eventsFlow = eventsFlow, tasksFlow = tasksFlow)

        val items = vm.state.value.nextItems

        assertEquals(HomeViewModel.NEXT_ITEMS_LIMIT, items.size)
        assertEquals(
            listOf("Holiday", "Dentist", "Pay rent", "Team sync", "Gym plan"),
            items.map { it.title },
        )
        assertTrue(items[0].allDay)
        assertEquals(CalendarItemType.EVENT, items[0].itemType)
        assertEquals(14, items[1].startHour)
        assertEquals(todayKey, items[1].startDayKey)
        assertEquals(CalendarItemType.TASK, items[2].itemType)
        assertEquals("2026-12-25", items[3].startDayKey)
        assertEquals("2026-12-26", items[4].startDayKey)
        assertEquals(nowInstant, time.nowInstant())
    }

    @Test
    fun reviewStatusIsDonePendingOrNone() {
        val reviewFlow = MutableStateFlow<DayReviewEntity?>(null)
        val itemsFlow = MutableStateFlow<List<ReviewItemEntity>>(emptyList())
        val entriesFlow = MutableStateFlow<List<JournalEntry>>(emptyList())
        val vm = viewModel(
            reviewFlow = reviewFlow,
            reviewItemsFlow = itemsFlow,
            entriesFlow = entriesFlow,
        )

        assertEquals(ReviewStatus.NONE, vm.state.value.reviewStatus)

        itemsFlow.value = listOf(ReviewItemEntity(dayKey = todayKey, title = "Did I stick to my habits?"))
        assertEquals(ReviewStatus.PENDING, vm.state.value.reviewStatus)

        itemsFlow.value = emptyList()
        entriesFlow.value = listOf(
            JournalEntry(
                id = 1,
                dayKey = todayKey,
                body = "A good day",
                createdAtEpochMillis = 0,
                updatedAtEpochMillis = 0,
                timezoneId = "UTC",
            )
        )
        assertEquals(ReviewStatus.PENDING, vm.state.value.reviewStatus)

        entriesFlow.value = emptyList()
        reviewFlow.value = DayReviewEntity(dayKey = todayKey, mood = 7)
        assertEquals(ReviewStatus.PENDING, vm.state.value.reviewStatus)

        reviewFlow.value = DayReviewEntity(
            dayKey = todayKey,
            mood = 7,
            completedAt = LocalDateTime.of(2026, 12, 24, 20, 0),
        )
        assertEquals(ReviewStatus.DONE, vm.state.value.reviewStatus)
    }

    @Test
    fun quickCheckInCompletesRoutineAndUndoRestores() = runTest {
        val habit = HabitEntity(
            id = 1L,
            name = "Read daily",
            kind = HabitKind.ROUTINE,
            state = HabitState.ACTIVE,
            streakStartEpochMillis = nowInstant.toEpochMilli(),
        )
        val history = FakeHabitHistoryRepository()
        history.insertSchedule(
            HabitScheduleEntity(
                habitId = 1L,
                kind = ScheduleKind.DAILY,
                intervalDays = 1,
                weekdays = "",
                timezoneId = "UTC",
                effectiveFrom = LocalDate.of(2026, 12, 1),
                createdAtEpochMillis = nowInstant.toEpochMilli(),
            )
        )
        val vm = viewModel(habits = listOf(habit), history = history)

        assertEquals(0, vm.state.value.routineDoneToday)
        assertTrue(vm.state.value.routines.single().scheduledToday)

        vm.quickCheckIn(1L)

        assertNotNull(history.getCompletion(1L, today))
        assertEquals(1, vm.state.value.routineDoneToday)
        assertTrue(vm.state.value.routines.single().completedToday)
        assertEquals(CheckInUndoUi(1L, today), vm.state.value.checkInUndo)

        vm.quickCheckIn(1L)
        assertNotNull(history.getCompletion(1L, today))
        assertEquals("Already checked in today", vm.state.value.message)

        vm.undoQuickCheckIn()

        assertNull(history.getCompletion(1L, today))
        assertEquals(0, vm.state.value.routineDoneToday)
        assertNull(vm.state.value.checkInUndo)
        assertEquals("Check-in undone", vm.state.value.message)
    }

    @Test
    fun toggleTaskDoneMarksTaskDoneAndReopens() {
        val tasksFlow = MutableStateFlow(
            listOf(task(1, "Pay rent", todayKey, hour = 15, minute = 0))
        )
        val vm = viewModel(tasksFlow = tasksFlow)

        assertEquals(1, vm.state.value.todayTaskTotal)
        assertEquals(0, vm.state.value.todayTaskDone)

        vm.toggleTaskDone(1L)

        assertEquals(TaskStatus.DONE, tasksFlow.value.single().status)
        assertEquals(1, vm.state.value.todayTaskDone)
        assertEquals("Task done", vm.state.value.message)

        vm.toggleTaskDone(1L)

        assertEquals(TaskStatus.PENDING, tasksFlow.value.single().status)
        assertEquals(0, vm.state.value.todayTaskDone)
        assertEquals("Task reopened", vm.state.value.message)
    }
}

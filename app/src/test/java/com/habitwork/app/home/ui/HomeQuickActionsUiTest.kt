package com.habitwork.app.home.ui

import com.habitwork.app.TestApplication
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
import com.habitwork.app.ui.theme.HabitWorkTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.lang.reflect.Proxy
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeQuickActionsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val nowInstant = Instant.parse("2026-12-24T12:00:00Z")
    private val utc = ZoneId.of("UTC")
    private val time = FixedTimeProvider(nowInstant, utc)
    private val today = LocalDate.of(2026, 12, 24)
    private val todayKey = "2026-12-24"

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
        habit: HabitEntity,
        history: FakeHabitHistoryRepository,
        tasksFlow: MutableStateFlow<List<TaskEntity>>,
    ): HomeViewModel {
        val habitFlow = MutableStateFlow(listOf(habit))
        val habitRepository = proxy<HabitRepository> { name, args ->
            when (name) {
                "getAllHabits" -> habitFlow
                "getHabit" -> habit.takeIf { it.id == args[0] as Long }
                "getAllHabitsSnapshot" -> listOf(habit)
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
                if (name == "observeAllEvents") MutableStateFlow(emptyList<CalendarEvent>()) else null
            },
            reminderRepository = proxy<ReminderRepository> { name, _ ->
                if (name == "getAllReminders") MutableStateFlow(emptyList<HabitReminderEntity>()) else null
            },
            focusRepository = proxy<FocusRepository> { name, _ ->
                if (name == "observeAllSessions") MutableStateFlow(emptyList<FocusSession>()) else null
            },
            reviewRepository = proxy<ReviewRepository> { name, _ ->
                when (name) {
                    "observeReviewForDay" -> MutableStateFlow<DayReviewEntity?>(null)
                    "observeItemsForDay" -> MutableStateFlow(emptyList<ReviewItemEntity>())
                    else -> null
                }
            },
            journalRepository = proxy<JournalRepository> { name, _ ->
                if (name == "observeEntriesForDay") MutableStateFlow(emptyList<JournalEntry>()) else null
            },
            completeHabitDayUseCase = CompleteHabitDayUseCase(habitRepository, history, time),
            undoHabitCompletionUseCase = UndoHabitCompletionUseCase(history),
            completeTaskUseCase = CompleteTaskUseCase(taskRepository, scheduler, time),
            reopenTaskUseCase = ReopenTaskUseCase(taskRepository, scheduler, time),
            timeProvider = time,
        )
    }

    @Test
    fun quickCheckInAndQuickTaskDoneUpdateTheHomeScreen() {
        val habit = HabitEntity(
            id = 1L,
            name = "Read daily",
            kind = HabitKind.ROUTINE,
            state = HabitState.ACTIVE,
            streakStartEpochMillis = nowInstant.toEpochMilli(),
        )
        val history = FakeHabitHistoryRepository()
        runBlocking {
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
        }
        val tasksFlow = MutableStateFlow(
            listOf(
                TaskEntity(
                    id = 7L,
                    title = "Pay rent",
                    dayKey = todayKey,
                    hour = 15,
                    minute = 0,
                    status = TaskStatus.PENDING,
                )
            )
        )
        val vm = viewModel(habit, history, tasksFlow)

        composeRule.setContent {
            HabitWorkTheme {
                HomeScreen(
                    onOpenProfile = {},
                    onOpenStreaks = {},
                    onOpenPlanner = {},
                    viewModel = vm,
                )
            }
        }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Your day at a glance").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Read daily"))

        composeRule.onNodeWithContentDescription("Check in Read daily").performClick()
        composeRule.waitForIdle()
        runBlocking {
            assertNotNull(history.getCompletion(1L, today))
        }
        composeRule.onNodeWithText("Done today").assertIsDisplayed()

        composeRule.onNode(hasScrollAction())
            .performScrollToNode(hasContentDescription("Mark task done Pay rent"))
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Mark task done Pay rent").performClick()
        composeRule.waitForIdle()
        assertEquals(TaskStatus.DONE, tasksFlow.value.single().status)
        composeRule.onNodeWithContentDescription("Reopen task Pay rent").assertIsDisplayed()
    }
}

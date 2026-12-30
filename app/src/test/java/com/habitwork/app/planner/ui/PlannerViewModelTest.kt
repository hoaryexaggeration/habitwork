package com.habitwork.app.planner.ui

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.AppContainer
import com.habitwork.app.TestApplication
import com.habitwork.app.core.time.ElapsedRealtimeProvider
import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.TaskEntity
import com.habitwork.app.util.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
class PlannerViewModelTest {

    private class FakeElapsed : ElapsedRealtimeProvider {
        override fun elapsedRealtimeMillis(): Long = 10_000L
        override fun bootCount(): Int? = 7
    }

    private val dispatcher = UnconfinedTestDispatcher()
    private val time = FixedTimeProvider(Instant.parse("2026-05-10T09:00:00Z"), ZoneId.of("UTC"))
    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var container: AppContainer
    private lateinit var viewModel: PlannerViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        container = AppContainer(context, db, time, FakeElapsed())
        viewModel = PlannerViewModel(container)
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun savesLinkedHabitAndShowsLinkAndHabitName() = runBlocking {
        val habitId = container.habitRepository.insertHabit(
            HabitEntity(name = "Read daily", kind = HabitKind.ROUTINE)
        )
        val dayKey = DateUtils.todayKey()
        val initial = withTimeout(10_000) { viewModel.state.first { !it.isLoading } }
        assertEquals(listOf(HabitOptionUi(habitId, "Read daily")), initial.habits)

        viewModel.saveTask(
            TaskEntity(title = "Read chapter 1", dayKey = dayKey, linkedHabitId = habitId)
        )

        val saved = withTimeout(10_000) {
            viewModel.state.first { state -> state.tasks.any { it.title == "Read chapter 1" } }
        }
        val task = saved.tasks.first { it.title == "Read chapter 1" }
        assertEquals(habitId, task.linkedHabitId)
        assertEquals(listOf(HabitOptionUi(habitId, "Read daily")), saved.habits)
        assertEquals("Read daily", saved.habitNames[habitId])
        assertNull(saved.saveError)
    }

    @Test
    fun rejectsTaskLinkedToMissingHabit() = runBlocking {
        withTimeout(10_000) { viewModel.state.first { !it.isLoading } }

        viewModel.saveTask(
            TaskEntity(title = "Orphan task", dayKey = DateUtils.todayKey(), linkedHabitId = 999L)
        )

        val state = withTimeout(10_000) { viewModel.state.first { it.saveError != null } }
        assertEquals("Linked habit not found", state.saveError)
        assertTrue(container.taskRepository.getAllTasksSnapshot().isEmpty())

        viewModel.clearSaveError()
        assertNull(viewModel.state.value.saveError)
    }

    @Test
    fun archivedHabitStaysOutOfPickerButKeepsItsName() = runBlocking {
        val habitId = container.habitRepository.insertHabit(
            HabitEntity(
                name = "Old routine",
                kind = HabitKind.ROUTINE,
                archived = true,
                archivedAtEpochMillis = 1_000L,
            )
        )
        val dayKey = DateUtils.todayKey()
        val state = withTimeout(10_000) { viewModel.state.first { !it.isLoading } }
        assertTrue(state.habits.isEmpty())
        assertEquals("Old routine", state.habitNames[habitId])

        viewModel.saveTask(
            TaskEntity(title = "Follow up", dayKey = dayKey, linkedHabitId = habitId)
        )

        val updated = withTimeout(10_000) {
            viewModel.state.first { current -> current.tasks.any { it.title == "Follow up" } }
        }
        assertEquals(habitId, updated.tasks.first { it.title == "Follow up" }.linkedHabitId)
        assertNull(updated.saveError)
    }
}

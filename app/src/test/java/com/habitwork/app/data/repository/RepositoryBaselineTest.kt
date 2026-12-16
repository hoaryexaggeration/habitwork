package com.habitwork.app.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.TestApplication
import com.habitwork.app.core.time.AppClock
import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.AccountabilityContactEntity
import com.habitwork.app.data.db.DayReviewEntity
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.HabitRecurrenceEntity
import com.habitwork.app.data.db.HabitState
import com.habitwork.app.data.db.ReviewItemEntity
import com.habitwork.app.data.db.ReviewItemStatus
import com.habitwork.app.data.db.TaskEntity
import com.habitwork.app.data.db.TaskStatus
import com.habitwork.app.data.db.TriggerType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
class RepositoryBaselineTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private var originalProvider: TimeProvider? = null

    @Before
    fun setUp() {
        originalProvider = AppClock.provider
        AppClock.provider = FixedTimeProvider(Instant.parse("2026-05-10T09:00:00Z"), ZoneId.of("UTC"))
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
        originalProvider?.let { AppClock.provider = it }
    }

    @Test
    fun habitRepositoryCrudAndRecurrences() = runBlocking {
        val repository = HabitRepository(db)
        val id = repository.insertHabit(
            HabitEntity(
                name = "No sugar",
                kind = HabitKind.ABSTINENCE,
                state = HabitState.ACTIVE,
                streakStartEpochMillis = 1780000000000L,
                currentStreakMillis = 1780000000000L,
                alarmHour = 8,
                alarmMinute = 30
            )
        )
        assertTrue(id > 0)
        assertEquals("No sugar", repository.getHabit(id)?.name)
        assertEquals(1, repository.allHabits.first().size)

        repository.updateHabit(repository.getHabit(id)!!.copy(name = "No sweets"))
        assertEquals("No sweets", repository.getHabit(id)?.name)

        repository.insertRecurrence(
            HabitRecurrenceEntity(habitId = id, triggerType = TriggerType.HABIT, hourOfDay = 8, minute = 30)
        )
        assertEquals(1, repository.getRecurrencesForHabit(id).size)
        assertEquals(1, repository.getAllRecurrencesSnapshot().size)

        repository.deleteHabit(id)
        assertNull(repository.getHabit(id))
        assertEquals(0, repository.getRecurrencesForHabit(id).size)
        assertEquals(0, repository.allHabits.first().size)
    }

    @Test
    fun taskRepositoryOrdersAndUpdatesTasksByDay() = runBlocking {
        val repository = TaskRepository(db)
        val day = "2026-05-10"
        val untimedId = repository.insertTask(
            TaskEntity(title = "Untimed", notes = "", dayKey = day, status = TaskStatus.PENDING)
        )
        val lateId = repository.insertTask(
            TaskEntity(title = "Late", notes = "n", dayKey = day, hour = 9, minute = 0)
        )
        val earlyId = repository.insertTask(
            TaskEntity(title = "Early", notes = "", dayKey = day, hour = 8, minute = 30)
        )
        repository.insertTask(
            TaskEntity(title = "Other day", notes = "", dayKey = "2026-05-11")
        )

        val ordered = repository.observeTasksForDay(day).first()
        assertEquals(listOf(earlyId, lateId, untimedId), ordered.map { it.id })

        repository.updateTask(ordered.first { it.id == earlyId }.copy(status = TaskStatus.DONE))
        assertEquals(TaskStatus.DONE, repository.getTasksSnapshot(day).first { it.id == earlyId }.status)

        repository.deleteTask(untimedId)
        assertEquals(2, repository.getTasksSnapshot(day).size)
    }

    @Test
    fun reviewRepositorySeedsDefaultsOnceAndStoresReview() = runBlocking {
        val repository = ReviewRepository(db)
        val day = "2026-05-10"

        repository.initializeDefaultItems(day)
        val first = repository.getItemsForDay(day)
        assertEquals(4, first.size)
        assertEquals(listOf(0, 1, 2, 3), first.map { it.position })
        assertTrue(first.all { !it.isCustom })

        repository.initializeDefaultItems(day)
        assertEquals(4, repository.getItemsForDay(day).size)

        repository.upsertReview(DayReviewEntity(dayKey = day, mood = 4))
        assertEquals(4, repository.getReviewForDay(day)?.mood)
        assertNull(repository.getReviewForDay(day)?.completedAt)

        val completed = repository.getReviewForDay(day)!!.copy(
            completedAt = java.time.LocalDateTime.of(2026, 5, 10, 21, 0)
        )
        repository.upsertReview(completed)
        assertNotNull(repository.getReviewForDay(day)?.completedAt)

        val item = first.first()
        repository.updateItem(item.copy(status = ReviewItemStatus.DONE))
        assertEquals(
            ReviewItemStatus.DONE,
            repository.getItemsForDay(day).first { it.id == item.id }.status
        )

        val customId = repository.insertItem(ReviewItemEntity(dayKey = day, title = "Custom", isCustom = true, position = 4))
        assertTrue(customId > 0)
        repository.deleteItem(customId)
        assertEquals(4, repository.getItemsForDay(day).size)
    }

    @Test
    fun contactRepositoryCrud() = runBlocking {
        val repository = ContactRepository(db)
        val id = repository.insertContact(
            AccountabilityContactEntity(
                name = "Sam",
                phone = "+10000000000",
                message = "Keep going",
                sendDaily = true,
                dailyHour = 20,
                dailyMinute = 0
            )
        )
        assertTrue(id > 0)
        assertEquals("Sam", repository.getContact(id)?.name)
        assertEquals(1, repository.allContacts.first().size)

        repository.updateContact(repository.getContact(id)!!.copy(sendDaily = false))
        assertEquals(false, repository.getContact(id)?.sendDaily)

        repository.deleteContact(id)
        assertNull(repository.getContact(id))
        assertEquals(0, repository.getAllContacts().size)
    }
}

package com.habitwork.app.domain.usecase.calendar

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.TestApplication
import com.habitwork.app.core.time.AppClock
import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.TaskEntity
import com.habitwork.app.data.db.TaskStatus
import com.habitwork.app.data.repository.TaskRepository
import com.habitwork.app.domain.calendar.CalendarEvent
import com.habitwork.app.domain.calendar.CalendarRecurrenceKind
import com.habitwork.app.domain.calendar.CalendarReminderScheduler
import com.habitwork.app.domain.repository.CalendarRepository
import com.habitwork.app.domain.repository.TaskRepository as TaskRepo
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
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
class CalendarEventUseCasesTest {

    private class FakeScheduler : CalendarReminderScheduler {
        val scheduled = mutableListOf<Long>()
        val cancelled = mutableListOf<Long>()
        override suspend fun schedule(event: CalendarEvent) { scheduled += event.id }
        override suspend fun cancel(eventId: Long) { cancelled += eventId }
        override suspend fun rescheduleAll() = Unit
    }

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var calendarRepository: CalendarRepository
    private lateinit var taskRepository: TaskRepo
    private lateinit var scheduler: FakeScheduler
    private lateinit var create: CreateCalendarEventUseCase
    private lateinit var update: UpdateCalendarEventUseCase
    private lateinit var delete: DeleteCalendarEventUseCase
    private val time = FixedTimeProvider(Instant.parse("2026-05-10T09:00:00Z"), ZoneId.of("UTC"))

    @Before
    fun setUp() {
        AppClock.provider = time
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        calendarRepository = com.habitwork.app.data.repository.RoomCalendarRepository(db)
        taskRepository = TaskRepository(db)
        scheduler = FakeScheduler()
        create = CreateCalendarEventUseCase(calendarRepository, taskRepository, scheduler, time)
        update = UpdateCalendarEventUseCase(calendarRepository, taskRepository, scheduler, time)
        delete = DeleteCalendarEventUseCase(calendarRepository, scheduler)
    }

    @After
    fun tearDown() {
        db.close()
        AppClock.reset()
    }

    private fun event(
        title: String = "Meeting",
        taskId: Long? = null,
        reminder: Int? = null,
    ) = CalendarEvent(
        title = title,
        startDayKey = "2026-05-11",
        startHour = 9,
        startMinute = 0,
        endDayKey = "2026-05-11",
        endHour = 10,
        endMinute = 0,
        timezoneId = "UTC",
        taskId = taskId,
        reminderMinutesBefore = reminder,
    )

    @Test
    fun createPersistsAndSchedulesReminder() = runBlocking {
        val id = create(event(reminder = 15))
        val saved = calendarRepository.getEvent(id)!!
        assertEquals("Meeting", saved.title)
        assertEquals(15, saved.reminderMinutesBefore)
        assertTrue(id in scheduler.scheduled)
        assertTrue(saved.createdAtEpochMillis > 0)
    }

    @Test
    fun createRejectsLinkedTaskThatDoesNotExist() {
        runBlocking {
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { create(event(taskId = 999L)) }
            }
        }
    }

    @Test
    fun createRejectsBlankTitle() {
        runBlocking {
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { create(event(title = "  ")) }
            }
        }
    }

    @Test
    fun updateRequiresExistingEvent() {
        runBlocking {
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { update(event().copy(id = 999L)) }
            }
        }
    }

    @Test
    fun updateCancelsOldAndSchedulesNew() = runBlocking {
        val id = create(event())
        scheduler.scheduled.clear()
        scheduler.cancelled.clear()
        val saved = calendarRepository.getEvent(id)!!
        update(saved.copy(title = "Updated", reminderMinutesBefore = 30))
        val updated = calendarRepository.getEvent(id)!!
        assertEquals("Updated", updated.title)
        assertEquals(30, updated.reminderMinutesBefore)
        assertTrue(id in scheduler.cancelled)
        assertTrue(id in scheduler.scheduled)
    }

    @Test
    fun updateRejectsLinkedTaskThatDoesNotExist() {
        runBlocking {
            val id = create(event())
            val saved = calendarRepository.getEvent(id)!!
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { update(saved.copy(taskId = 999L)) }
            }
        }
    }

    @Test
    fun deleteRemovesEventAndCancelsReminder() = runBlocking {
        val id = create(event(reminder = 10))
        scheduler.cancelled.clear()
        delete(id)
        assertNull(calendarRepository.getEvent(id))
        assertTrue(id in scheduler.cancelled)
    }

    @Test
    fun deleteRejectsNonPositiveId() {
        runBlocking {
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { delete(0L) }
            }
        }
    }

    @Test
    fun linkedTaskIsPreservedOnTaskDelete() = runBlocking {
        val taskId = taskRepository.insertTask(TaskEntity(title = "Task", dayKey = "2026-05-10"))
        val id = create(event(taskId = taskId))
        taskRepository.deleteTask(taskId)
        val saved = calendarRepository.getEvent(id)!!
        assertNull(saved.taskId)
    }
}

package com.habitwork.app.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.TestApplication
import com.habitwork.app.core.time.AppClock
import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.domain.calendar.CalendarEventType
import com.habitwork.app.domain.calendar.CalendarRecurrenceKind
import com.habitwork.app.domain.task.TaskPriority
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
class Migration4To5Test {

    private lateinit var context: Context
    private lateinit var originalProvider: TimeProvider
    private val dbName = "habitwork-migration-4-to-5-test.db"
    private val utc = ZoneId.of("UTC")

    @Before
    fun setUp() {
        originalProvider = AppClock.provider
        AppClock.provider = FixedTimeProvider(Instant.parse("2026-05-10T09:00:00Z"), utc)
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(dbName)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(dbName)
        AppClock.provider = originalProvider
    }

    private fun openCurrentDatabase(): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(*Migrations.ALL)
            .allowMainThreadQueries()
            .build()

    private fun version(room: AppDatabase): Int =
        room.openHelper.readableDatabase.query("PRAGMA user_version").use {
            it.moveToFirst()
            it.getInt(0)
        }

    private fun sampleEvent(taskId: Long? = null): CalendarEventEntity = CalendarEventEntity(
        title = "Planning",
        notes = "Quarterly",
        location = "Room 2",
        eventType = CalendarEventType.TIME_BLOCK,
        startDayKey = "2026-05-11",
        startHour = 9,
        startMinute = 0,
        endDayKey = "2026-05-11",
        endHour = 10,
        endMinute = 30,
        allDay = false,
        timezoneId = "Europe/Berlin",
        taskId = taskId,
        recurrenceKind = CalendarRecurrenceKind.WEEKDAYS,
        recurrenceIntervalDays = 1,
        recurrenceWeekdays = "1,3,5",
        recurrenceUntilDayKey = "2026-06-30",
        reminderMinutesBefore = 15,
        createdAtEpochMillis = 1000L,
        updatedAtEpochMillis = 2000L,
    )

    @Test
    fun migrationKeepsV4RowsAndAddsCalendarTable() = runBlocking {
        V4DatabaseFixture.createPopulated(context, dbName)
        val room = openCurrentDatabase()
        try {
            assertEquals(12, version(room))

            assertEquals(3, room.habitDao().allSnapshot().size)
            assertEquals(2, room.reminderDao().allSnapshot().size)
            assertEquals(2, room.reviewDao().itemsForDay("2026-05-10").size)

            val tasks = room.taskDao().allTasksSnapshot().associateBy { it.id }
            assertEquals(3, tasks.size)
            val walk = tasks.getValue(1L)
            assertEquals("Walk", walk.title)
            assertEquals(1L, walk.listId)
            assertEquals(TaskPriority.HIGH, walk.priority)
            assertEquals("legacy", walk.tags)

            val lists = room.taskDao().listsSnapshot()
            assertEquals(1, lists.size)
            assertEquals("Work", lists[0].name)
            assertEquals("#123456", lists[0].colorHex)
            val subtasks = room.taskDao().subtasksFor(1L)
            assertEquals(1, subtasks.size)
            assertEquals("Draft", subtasks[0].title)
            assertTrue(subtasks[0].done)
            val events = room.taskDao().eventsFor(1L)
            assertEquals(1, events.size)
            assertEquals("COMPLETED", events[0].type.name)

            assertTrue(room.calendarDao().allSnapshot().isEmpty())
            val id = room.calendarDao().insert(sampleEvent(taskId = 1L))
            val stored = room.calendarDao().byId(id)
            assertNotNull(stored)
            assertEquals("Planning", stored!!.title)
            assertEquals(CalendarEventType.TIME_BLOCK, stored.eventType)
            assertEquals(CalendarRecurrenceKind.WEEKDAYS, stored.recurrenceKind)
            assertEquals("1,3,5", stored.recurrenceWeekdays)
            assertEquals(15, stored.reminderMinutesBefore)
            assertEquals(1L, stored.taskId)
        } finally {
            room.close()
        }
    }

    @Test
    fun deletingTaskSetsEventLinkToNullAndKeepsEvent() = runBlocking {
        V4DatabaseFixture.createPopulated(context, dbName)
        val room = openCurrentDatabase()
        try {
            val eventId = room.calendarDao().insert(sampleEvent(taskId = 1L))
            room.taskDao().delete(1L)
            assertNull(room.taskDao().byId(1L))
            val stored = room.calendarDao().byId(eventId)
            assertNotNull(stored)
            assertNull(stored!!.taskId)
            assertEquals("Planning", stored.title)
        } finally {
            room.close()
        }
    }

    @Test
    fun migrationDoesNotDuplicateRowsOnReopen() = runBlocking {
        V4DatabaseFixture.createPopulated(context, dbName)
        val first = openCurrentDatabase()
        try {
            assertEquals(3, first.taskDao().allTasksSnapshot().size)
            first.calendarDao().insert(sampleEvent())
        } finally {
            first.close()
        }
        val reopened = openCurrentDatabase()
        try {
            assertEquals(12, version(reopened))
            assertEquals(3, reopened.taskDao().allTasksSnapshot().size)
            assertEquals(1, reopened.calendarDao().allSnapshot().size)
        } finally {
            reopened.close()
        }
    }
}

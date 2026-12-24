package com.habitwork.app.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.TestApplication
import com.habitwork.app.core.time.AppClock
import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.domain.task.TaskEventType
import com.habitwork.app.domain.task.TaskPriority
import com.habitwork.app.domain.task.TaskRecurrenceKind
import com.habitwork.app.domain.reminder.ReminderType
import com.habitwork.app.domain.reminder.VibrationPreset
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
class Migration3To4Test {

    private lateinit var context: Context
    private lateinit var originalProvider: TimeProvider
    private val dbName = "habitwork-migration-3-to-4-test.db"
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

    @Test
    fun migrationKeepsLegacyTasksAndAddsDefaultTaskFields() = runBlocking {
        V3DatabaseFixture.createPopulated(context, dbName)
        val room = openCurrentDatabase()
        try {
            assertEquals(12, room.openHelper.readableDatabase.query("PRAGMA user_version").use {
                it.moveToFirst()
                it.getInt(0)
            })

            val tasks = room.taskDao().tasksSnapshot("2026-05-10").associateBy { it.id }
            assertEquals(2, tasks.size)
            val walk = tasks.getValue(1L)
            assertEquals("Walk", walk.title)
            assertEquals("20 minutes", walk.notes)
            assertEquals(9, walk.hour)
            assertEquals(TaskStatus.PENDING, walk.status)
            assertEquals(LocalDateTime.ofInstant(Instant.ofEpochSecond(1780001000L), utc), walk.createdAt)
            assertNull(walk.listId)
            assertEquals(TaskPriority.NONE, walk.priority)
            assertEquals("", walk.tags)
            assertFalse(walk.archived)
            assertEquals(TaskRecurrenceKind.NONE, walk.recurrenceKind)
            assertEquals(1, walk.recurrenceIntervalDays)
            assertNull(walk.recurrenceSeriesId)
            assertNull(walk.completedAtEpochMillis)
            assertNull(walk.skippedAtEpochMillis)
            assertNull(walk.reminderHour)
            assertNull(walk.reminderMinute)

            val skipped = room.taskDao().tasksSnapshot("2026-05-09").single()
            assertEquals(TaskStatus.SKIPPED, skipped.status)
            assertEquals("note", skipped.notes)

            val reminders = room.reminderDao().allSnapshot()
            assertEquals(2, reminders.size)
            assertEquals(ReminderType.INFORMATIONAL, reminders.single { it.id == 2L }.type)
            assertEquals(VibrationPreset.LONG, reminders.single { it.id == 2L }.vibration)
            assertEquals(1_780_000_800_000L, room.reminderDao().stateFor(1L)!!.snoozeUntilEpochMillis)
            assertTrue(room.taskDao().listsSnapshot().isEmpty())
        } finally {
            room.close()
        }
    }

    @Test
    fun newTaskTablesWorkAndCascadeDeleteRemovesChildren() = runBlocking {
        V3DatabaseFixture.createPopulated(context, dbName)
        val room = openCurrentDatabase()
        try {
            val listId = room.taskDao().insertList(
                TaskListEntity(name = "Work", colorHex = "#123456", createdAtEpochMillis = 1L)
            )
            val taskId = room.taskDao().insert(
                TaskEntity(
                    title = "Prepare report",
                    dayKey = "2026-05-11",
                    listId = listId,
                    priority = TaskPriority.HIGH,
                    tags = "work,report",
                    recurrenceKind = TaskRecurrenceKind.WEEKDAYS,
                )
            )
            val subtaskId = room.taskDao().insertSubtask(
                TaskSubtaskEntity(taskId = taskId, title = "Draft", position = 0)
            )
            room.taskDao().insertEvent(
                TaskEventEntity(
                    taskId = taskId,
                    type = TaskEventType.COMPLETED,
                    fromDayKey = "2026-05-11",
                    occurredAtEpochMillis = 1000L,
                    timezoneId = "UTC",
                )
            )
            room.taskDao().moveTasksToInbox(listId)
            room.taskDao().deleteList(listId)

            assertNull(room.taskDao().byId(taskId)!!.listId)
            assertEquals(1, room.taskDao().subtasksFor(taskId).size)
            assertEquals(1, room.taskDao().eventsFor(taskId).size)

            room.taskDao().delete(taskId)
            assertNull(room.taskDao().byId(taskId))
            assertTrue(room.taskDao().subtasksFor(taskId).isEmpty())
            assertTrue(room.taskDao().eventsFor(taskId).isEmpty())
            assertNull(room.taskDao().subtasksFor(taskId).firstOrNull())
            assertTrue(subtaskId > 0)
        } finally {
            room.close()
        }
    }

    @Test
    fun migrationDoesNotDuplicateRowsOnReopen() = runBlocking {
        V3DatabaseFixture.createPopulated(context, dbName)
        val first = openCurrentDatabase()
        try {
            assertEquals(3, first.taskDao().allTasksSnapshot().size)
        } finally {
            first.close()
        }
        val reopened = openCurrentDatabase()
        try {
            assertEquals(3, reopened.taskDao().allTasksSnapshot().size)
            assertEquals(12, reopened.openHelper.readableDatabase.query("PRAGMA user_version").use {
                it.moveToFirst()
                it.getInt(0)
            })
        } finally {
            reopened.close()
        }
    }
}

package com.habitwork.app.alarm

import android.app.AlarmManager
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
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
class AndroidTaskReminderSchedulerTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repository: TaskRepository
    private lateinit var scheduler: AndroidTaskReminderScheduler
    private lateinit var alarmManager: AlarmManager
    private val nowInstant = Instant.parse("2026-05-10T09:00:00Z")
    private val time = FixedTimeProvider(nowInstant, ZoneId.of("UTC"))

    @Before
    fun setUp() {
        AppClock.provider = time
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = TaskRepository(db)
        scheduler = AndroidTaskReminderScheduler(context, repository, time)
        alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    }

    @After
    fun tearDown() {
        db.close()
        AppClock.reset()
    }

    private suspend fun insertTask(
        dayKey: String = "2026-05-10",
        reminderHour: Int? = 10,
        reminderMinute: Int? = 30,
        status: TaskStatus = TaskStatus.PENDING,
        archived: Boolean = false,
    ): TaskEntity {
        val id = repository.insertTask(
            TaskEntity(
                title = "Task",
                dayKey = dayKey,
                reminderHour = reminderHour,
                reminderMinute = reminderMinute,
                status = status,
                archived = archived,
            )
        )
        return repository.getTask(id)!!
    }

    @Test
    fun scheduleSetsOneTaskAlarmAtReminderTime() = runBlocking {
        val task = insertTask()

        scheduler.schedule(task)

        val alarms = shadowOf(alarmManager).scheduledAlarms
        assertEquals(1, alarms.size)
        assertEquals(Instant.parse("2026-05-10T10:30:00Z").toEpochMilli(), alarms.single().triggerAtTime)
        val saved = shadowOf(alarms.single().operation).savedIntent
        assertEquals(TaskReminderReceiver.ACTION_TASK_REMINDER, saved.action)
        assertEquals(task.id, saved.getLongExtra(TaskReminderReceiver.EXTRA_TASK_ID, -1L))
        assertEquals("habitwork://task/${task.id}/reminder", saved.dataString)

        scheduler.schedule(task)
        assertEquals(1, shadowOf(alarmManager).scheduledAlarms.size)
    }

    @Test
    fun pastOrInactiveTaskDoesNotScheduleAlarm() = runBlocking {
        val past = insertTask(dayKey = "2026-05-09")
        scheduler.schedule(past)
        assertTrue(shadowOf(alarmManager).scheduledAlarms.isEmpty())

        val done = insertTask(status = TaskStatus.DONE)
        scheduler.schedule(done)
        assertTrue(shadowOf(alarmManager).scheduledAlarms.isEmpty())

        val archived = insertTask(archived = true)
        scheduler.schedule(archived)
        assertTrue(shadowOf(alarmManager).scheduledAlarms.isEmpty())

        val noReminder = insertTask(reminderHour = null, reminderMinute = null)
        scheduler.schedule(noReminder)
        assertTrue(shadowOf(alarmManager).scheduledAlarms.isEmpty())
    }

    @Test
    fun rescheduleAllRebuildsPendingAlarmsAndCancelsStaleOnes() = runBlocking {
        val pending = insertTask()
        val done = insertTask(status = TaskStatus.DONE)
        scheduler.schedule(pending)
        scheduler.schedule(done)

        scheduler.rescheduleAll()
        scheduler.rescheduleAll()

        val alarms = shadowOf(alarmManager).scheduledAlarms
        assertEquals(1, alarms.size)
        assertEquals(pending.id, shadowOf(alarms.single().operation).savedIntent.getLongExtra(TaskReminderReceiver.EXTRA_TASK_ID, -1L))
    }

    @Test
    fun cancelRemovesTaskAlarm() = runBlocking {
        val task = insertTask()
        scheduler.schedule(task)
        scheduler.cancel(task.id)
        assertTrue(shadowOf(alarmManager).scheduledAlarms.isEmpty())
    }
}

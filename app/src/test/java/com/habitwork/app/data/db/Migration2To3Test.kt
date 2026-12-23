package com.habitwork.app.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.TestApplication
import com.habitwork.app.core.time.AppClock
import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.domain.habit.ScheduleKind
import com.habitwork.app.domain.reminder.ReminderType
import com.habitwork.app.domain.reminder.VibrationPreset
import kotlinx.coroutines.runBlocking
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
class Migration2To3Test {

    private lateinit var context: Context
    private lateinit var originalProvider: TimeProvider
    private val dbName = "habitwork-migration-2-to-3-test.db"
    private val utc = ZoneId.of("UTC")
    private val nowInstant = Instant.parse("2026-05-10T09:00:00Z")

    @Before
    fun setUp() {
        originalProvider = AppClock.provider
        AppClock.provider = FixedTimeProvider(nowInstant, utc)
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
    fun migrationCopiesLegacyAlarmTimesIntoDailyUrgentReminders() = runBlocking {
        V2DatabaseFixture.createPopulated(context, dbName)
        val room = openCurrentDatabase()
        try {
            val reminders = room.reminderDao().allSnapshot()
            assertEquals(2, reminders.size)

            val first = reminders.single { it.habitId == 1L }
            assertEquals(8, first.hour)
            assertEquals(30, first.minute)
            assertEquals("", first.weekdays)
            assertEquals(ReminderType.URGENT, first.type)
            assertTrue(first.enabled)
            assertEquals(10, first.snoozeMinutes)
            assertNull(first.soundUri)
            assertEquals(VibrationPreset.SHORT, first.vibration)
            assertEquals(nowInstant.toEpochMilli(), first.createdAtEpochMillis)

            val third = reminders.single { it.habitId == 3L }
            assertEquals(6, third.hour)
            assertEquals(45, third.minute)

            assertTrue(reminders.none { it.habitId == 2L })
            assertEquals(3, room.habitDao().allSnapshot().size)
        } finally {
            room.close()
        }
    }

    @Test
    fun migrationKeepsAllOldV1AndV2Rows() = runBlocking {
        V2DatabaseFixture.createPopulated(context, dbName)
        val room = openCurrentDatabase()
        try {
            assertEquals(
                 8,
                room.openHelper.readableDatabase.query("PRAGMA user_version").use {
                    it.moveToFirst()
                    it.getInt(0)
                }
            )
            val habits = room.habitDao().allSnapshot().associateBy { it.id }
            assertEquals(3, habits.size)
            assertEquals("No sugar", habits.getValue(1L).name)
            assertEquals(8, habits.getValue(1L).alarmHour)
            assertEquals(HabitState.RELAPSED, habits.getValue(2L).state)
            assertNull(habits.getValue(2L).alarmHour)

            val schedules = room.habitHistoryDao().schedulesFor(2L).single()
            assertEquals(ScheduleKind.WEEKDAYS, schedules.kind)
            assertEquals("1,3", schedules.weekdays)
            assertEquals("Europe/Berlin", schedules.timezoneId)
            assertEquals(listOf("2026-05-10"), room.habitHistoryDao().completionsFor(1L).map { it.scheduledLocalDate.toString() })
            assertEquals("evening", room.habitHistoryDao().relapsesFor(2L).single().note)
            assertEquals("TRAVEL", room.habitHistoryDao().freezesFor(1L).single().reason.name)
            assertEquals(9, room.habitHistoryDao().snapshotFor(1L)!!.longestStreakDays)

            assertEquals(2, room.taskDao().tasksSnapshot("2026-05-10").size)
            assertEquals(4, room.reviewDao().reviewForDay("2026-05-10")!!.mood)
            assertEquals("Sam", room.contactDao().all().single().name)
        } finally {
            room.close()
        }
    }

    @Test
    fun migrationDoesNotDuplicateRemindersOnReopen() = runBlocking {
        V2DatabaseFixture.createPopulated(context, dbName)
        val first = openCurrentDatabase()
        try {
            assertEquals(2, first.reminderDao().allSnapshot().size)
        } finally {
            first.close()
        }
        val reopened = openCurrentDatabase()
        try {
            assertEquals(2, reopened.reminderDao().allSnapshot().size)
            assertEquals(8, reopened.openHelper.readableDatabase.query("PRAGMA user_version").use {
                it.moveToFirst()
                it.getInt(0)
            })
        } finally {
            reopened.close()
        }
    }
}

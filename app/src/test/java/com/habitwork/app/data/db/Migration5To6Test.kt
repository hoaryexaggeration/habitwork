package com.habitwork.app.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.TestApplication
import com.habitwork.app.core.time.AppClock
import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.domain.focus.FocusPhase
import com.habitwork.app.domain.focus.FocusSessionKind
import com.habitwork.app.domain.focus.FocusSessionStatus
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
class Migration5To6Test {

    private lateinit var context: Context
    private lateinit var originalProvider: TimeProvider
    private val dbName = "habitwork-migration-5-to-6-test.db"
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

    private fun sampleSession(
        linkedTaskId: Long? = null,
        linkedHabitId: Long? = null,
    ) = FocusSessionEntity(
        kind = FocusSessionKind.POMODORO,
        status = FocusSessionStatus.RUNNING,
        focusSeconds = 1500,
        breakSeconds = 300,
        rounds = 4,
        currentRound = 1,
        currentPhase = FocusPhase.FOCUS,
        elapsedMillis = 1000,
        focusElapsedMillis = 1000,
        phaseElapsedMillis = 500,
        interruptionCount = 1,
        pausedAfterReboot = false,
        linkedTaskId = linkedTaskId,
        linkedHabitId = linkedHabitId,
        timezoneId = "Europe/Berlin",
        startedAtEpochMillis = 1000,
        lastResumedAtEpochMillis = 2000,
        lastResumedElapsedRealtime = 3000,
        lastBootCount = 7,
        endedAtEpochMillis = null,
    )

    @Test
    fun migrationKeepsV5RowsAndAddsFocusTable() = runBlocking {
        V5DatabaseFixture.createPopulated(context, dbName)
        val room = openCurrentDatabase()
        try {
            assertEquals(12, version(room))
            assertEquals(3, room.habitDao().allSnapshot().size)
            assertEquals(3, room.taskDao().allTasksSnapshot().size)
            assertEquals(2, room.reminderDao().allSnapshot().size)
            val calendars = room.calendarDao().allSnapshot()
            assertEquals(1, calendars.size)
            assertEquals("Planning", calendars[0].title)
            assertEquals(1L, calendars[0].taskId)
            assertTrue(room.focusDao().allSnapshot().isEmpty())

            val id = room.focusDao().insert(sampleSession(linkedTaskId = 1L, linkedHabitId = 1L))
            val stored = room.focusDao().byId(id)
            assertNotNull(stored)
            assertEquals(FocusSessionKind.POMODORO, stored!!.kind)
            assertEquals(FocusSessionStatus.RUNNING, stored.status)
            assertEquals(FocusPhase.FOCUS, stored.currentPhase)
            assertEquals(1500, stored.focusSeconds)
            assertEquals(1, stored.interruptionCount)
            assertEquals("Europe/Berlin", stored.timezoneId)
            assertEquals(1L, stored.linkedTaskId)
            assertEquals(1L, stored.linkedHabitId)
            assertNull(stored.endedAtEpochMillis)
        } finally {
            room.close()
        }
    }

    @Test
    fun deletingLinkedTaskOrHabitSetsFocusLinkToNull() = runBlocking {
        V5DatabaseFixture.createPopulated(context, dbName)
        val room = openCurrentDatabase()
        try {
            val id = room.focusDao().insert(sampleSession(linkedTaskId = 1L, linkedHabitId = 1L))
            room.taskDao().delete(1L)
            val afterTaskDelete = room.focusDao().byId(id)!!
            assertNull(afterTaskDelete.linkedTaskId)
            assertEquals(1L, afterTaskDelete.linkedHabitId)

            room.habitDao().delete(1L)
            val afterHabitDelete = room.focusDao().byId(id)!!
            assertNull(afterHabitDelete.linkedTaskId)
            assertNull(afterHabitDelete.linkedHabitId)
            assertEquals(1500, afterHabitDelete.focusSeconds)
        } finally {
            room.close()
        }
    }

    @Test
    fun migrationDoesNotDuplicateRowsOnReopen() = runBlocking {
        V5DatabaseFixture.createPopulated(context, dbName)
        val first = openCurrentDatabase()
        try {
            assertEquals(1, first.calendarDao().allSnapshot().size)
            first.focusDao().insert(sampleSession())
        } finally {
            first.close()
        }
        val reopened = openCurrentDatabase()
        try {
            assertEquals(12, version(reopened))
            assertEquals(1, reopened.calendarDao().allSnapshot().size)
            assertEquals(1, reopened.focusDao().allSnapshot().size)
        } finally {
            reopened.close()
        }
    }
}

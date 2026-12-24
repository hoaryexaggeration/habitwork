package com.habitwork.app.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.TestApplication
import com.habitwork.app.core.time.AppClock
import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.domain.habit.ScheduleKind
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
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
class Migration1To2Test {

    private lateinit var context: Context
    private lateinit var originalProvider: TimeProvider
    private val dbName = "habitwork-migration-1-to-2-test.db"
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

    private fun openV2Database(): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(*Migrations.ALL)
            .allowMainThreadQueries()
            .build()

    @Test
    fun migrationCreatesOneDefaultDailySchedulePerHabit() = runBlocking {
        V1DatabaseFixture.createPopulated(context, dbName)
        val room = openV2Database()
        try {
            val schedules = listOf(1L, 2L).flatMap { room.habitHistoryDao().schedulesFor(it) }
            assertEquals(2, schedules.size)

            val first = schedules.single { it.habitId == 1L }
            val firstCreatedDate = Instant.ofEpochSecond(1780000200L).atZone(utc).toLocalDate()
            assertEquals(ScheduleKind.DAILY, first.kind)
            assertEquals(1, first.intervalDays)
            assertEquals("", first.weekdays)
            assertEquals("UTC", first.timezoneId)
            assertEquals(firstCreatedDate, first.effectiveFrom)
            assertNull(first.effectiveUntil)
            assertEquals(1780000200L * 1000L, first.createdAtEpochMillis)

            val second = schedules.single { it.habitId == 2L }
            val secondCreatedDate = Instant.ofEpochSecond(1770000300L).atZone(utc).toLocalDate()
            assertEquals(ScheduleKind.DAILY, second.kind)
            assertEquals("", second.weekdays)
            assertEquals("UTC", second.timezoneId)
            assertEquals(secondCreatedDate, second.effectiveFrom)
            assertNull(second.effectiveUntil)
            assertEquals(1770000300L * 1000L, second.createdAtEpochMillis)
        } finally {
            room.close()
        }
    }

    @Test
    fun migrationUsesDeviceTimezoneForDefaultScheduleDate() = runBlocking {
        val auckland = ZoneId.of("Pacific/Auckland")
        AppClock.provider = FixedTimeProvider(Instant.parse("2026-05-10T09:00:00Z"), auckland)
        // 2026-05-10T20:00:00Z is 2026-05-11T08:00:00 in Pacific/Auckland (NZST, UTC+12).
        val createdAtSeconds = Instant.parse("2026-05-10T20:00:00Z").epochSecond
        V1DatabaseFixture.createMinimalV1(context, dbName, habitId = 9L, createdAtSeconds = createdAtSeconds)

        val room = openV2Database()
        try {
            val schedule = room.habitHistoryDao().schedulesFor(9L).single()
            assertEquals("Pacific/Auckland", schedule.timezoneId)
            assertEquals(LocalDate.of(2026, 5, 11), schedule.effectiveFrom)
            assertEquals(createdAtSeconds * 1000L, schedule.createdAtEpochMillis)
        } finally {
            room.close()
        }
    }

    @Test
    fun migrationDoesNotInventCompletionRelapseOrFreezeHistory() = runBlocking {
        V1DatabaseFixture.createPopulated(context, dbName)
        val room = openV2Database()
        try {
            val dao = room.habitHistoryDao()
            listOf(1L, 2L).forEach { habitId ->
                assertTrue(dao.completionsFor(habitId).isEmpty())
                assertTrue(dao.relapsesFor(habitId).isEmpty())
                assertTrue(dao.freezesFor(habitId).isEmpty())
                assertNull(dao.snapshotFor(habitId))
            }
        } finally {
            room.close()
        }
    }

    @Test
    fun migrationKeepsOneScheduleWhenDatabaseIsReopened() = runBlocking {
        V1DatabaseFixture.createPopulated(context, dbName)
        val firstOpen = openV2Database()
        try {
            assertEquals(1, firstOpen.habitHistoryDao().schedulesFor(1L).size)
        } finally {
            firstOpen.close()
        }

        val reopened = openV2Database()
        try {
            assertEquals(2, roomScheduleCount(reopened))
            assertEquals(
                 12,
                reopened.openHelper.readableDatabase.query("PRAGMA user_version").use {
                    it.moveToFirst()
                    it.getInt(0)
                }
            )
        } finally {
            reopened.close()
        }
    }

    private suspend fun roomScheduleCount(room: AppDatabase): Int =
        room.habitHistoryDao().schedulesFor(1L).size + room.habitHistoryDao().schedulesFor(2L).size
}

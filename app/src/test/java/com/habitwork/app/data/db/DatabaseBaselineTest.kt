package com.habitwork.app.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.TestApplication
import com.habitwork.app.core.time.AppClock
import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.core.time.TimeProvider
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
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Migration baseline harness.
 *
 * Builds a real populated database file using the exact v1 DDL from
 * app/schemas/.../1.json, then opens it through the current Room AppDatabase
 * with Migrations.MIGRATION_1_2 and checks that no existing row or field changed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
class DatabaseBaselineTest {

    private lateinit var context: Context
    private lateinit var originalProvider: TimeProvider
    private val dbName = "habitwork-v1-baseline-test.db"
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

    @Test
    fun populatedV1DatabaseMigratesToV2WithoutDataLoss() = runBlocking {
        V1DatabaseFixture.createPopulated(context, dbName)

        val room = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(*Migrations.ALL)
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals(2, room.openHelper.readableDatabase.query("PRAGMA user_version").use {
                it.moveToFirst()
                it.getInt(0)
            })

            val habits = room.habitDao().allSnapshot().associateBy { it.id }
            assertEquals(2, habits.size)
            val abstinence = habits.getValue(1L)
            assertEquals("No sugar", abstinence.name)
            assertEquals(HabitKind.ABSTINENCE, abstinence.kind)
            assertEquals(HabitState.ACTIVE, abstinence.state)
            assertEquals(1780000000000L, abstinence.streakStartEpochMillis)
            assertEquals(1780000100000L, abstinence.currentStreakMillis)
            assertEquals(1790000000000L, abstinence.longestStreakMillis)
            assertEquals(2, abstinence.relapseCount)
            assertEquals(8, abstinence.alarmHour)
            assertEquals(30, abstinence.alarmMinute)
            assertEquals(
                LocalDateTime.ofInstant(Instant.ofEpochSecond(1780000200L), utc),
                abstinence.createdAt
            )

            val routine = habits.getValue(2L)
            assertEquals("Read daily", routine.name)
            assertEquals(HabitKind.ROUTINE, routine.kind)
            assertEquals(HabitState.RELAPSED, routine.state)
            assertNull(routine.alarmHour)
            assertNull(routine.alarmMinute)
            assertEquals(1, routine.relapseCount)

            val recurrences = room.habitDao().recurrencesSnapshot().associateBy { it.id }
            assertEquals(2, recurrences.size)
            assertNull(recurrences.getValue(1L).dayOfWeek)
            assertEquals(8, recurrences.getValue(1L).hourOfDay)
            assertEquals(3, recurrences.getValue(2L).dayOfWeek)
            assertEquals(TriggerType.HABIT, recurrences.getValue(2L).triggerType)

            val tasks = room.taskDao().tasksSnapshot("2026-05-10").associateBy { it.id }
            assertEquals(2, tasks.size)
            assertEquals(TaskStatus.PENDING, tasks.getValue(1L).status)
            assertEquals("20 minutes", tasks.getValue(1L).notes)
            assertEquals(9, tasks.getValue(1L).hour)
            assertEquals(TaskStatus.DONE, tasks.getValue(2L).status)
            assertNull(tasks.getValue(2L).hour)
            val skipped = room.taskDao().tasksSnapshot("2026-05-09").single()
            assertEquals(TaskStatus.SKIPPED, skipped.status)

            val review = room.reviewDao().reviewForDay("2026-05-10")
            assertNotNull(review)
            assertEquals(4, review!!.mood)
            assertEquals(
                LocalDateTime.ofInstant(Instant.ofEpochSecond(1780002000L), utc),
                review.completedAt
            )

            val items = room.reviewDao().itemsForDay("2026-05-10").associateBy { it.id }
            assertEquals(2, items.size)
            assertEquals(ReviewItemStatus.DONE, items.getValue(1L).status)
            assertTrue(items.getValue(2L).isCustom)
            assertEquals(ReviewItemStatus.PENDING, items.getValue(2L).status)

            val contact = room.contactDao().all().single()
            assertEquals("Sam", contact.name)
            assertEquals("+10000000000", contact.phone)
            assertEquals("Keep going", contact.message)
            assertTrue(contact.sendDaily)
            assertEquals(20, contact.dailyHour)
            assertEquals(0, contact.dailyMinute)
        } finally {
            room.close()
        }
    }
}

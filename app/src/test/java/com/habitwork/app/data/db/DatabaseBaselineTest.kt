package com.habitwork.app.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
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
 * app/schemas/com.habitwork.app.data.db.AppDatabase/1.json, then opens it
 * through the current Room AppDatabase and checks that no row or field changed.
 *
 * Phase 02 must extend this harness with Migration(1, 2) and a 1 -> 2 upgrade test.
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

    private fun createPopulatedV1Database() {
        val file = context.getDatabasePath(dbName)
        file.parentFile?.mkdirs()
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            V1_DDL.forEach { db.execSQL(it) }

            db.execSQL(
                "INSERT INTO habits (id, name, kind, state, streakStartEpochMillis, " +
                    "currentStreakMillis, longestStreakMillis, relapseCount, alarmHour, " +
                    "alarmMinute, createdAt) VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                arrayOf(
                    1L, "No sugar", "ABSTINENCE", "ACTIVE",
                    1780000000000L, 1780000100000L, 1790000000000L, 2,
                    8, 30, 1780000200L
                )
            )
            db.execSQL(
                "INSERT INTO habits (id, name, kind, state, streakStartEpochMillis, " +
                    "currentStreakMillis, longestStreakMillis, relapseCount, alarmHour, " +
                    "alarmMinute, createdAt) VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                arrayOf(
                    2L, "Read daily", "ROUTINE", "RELAPSED",
                    1770000000000L, 0L, 0L, 1,
                    null, null, 1770000300L
                )
            )

            db.execSQL(
                "INSERT INTO habit_recurrences (id, habitId, triggerType, hourOfDay, minute, " +
                    "dayOfWeek) VALUES (?,?,?,?,?,?)",
                arrayOf(1L, 1L, "HABIT", 8, 30, null)
            )
            db.execSQL(
                "INSERT INTO habit_recurrences (id, habitId, triggerType, hourOfDay, minute, " +
                    "dayOfWeek) VALUES (?,?,?,?,?,?)",
                arrayOf(2L, 2L, "HABIT", 20, 0, 3)
            )

            db.execSQL(
                "INSERT INTO tasks (id, title, notes, dayKey, hour, minute, status, createdAt) " +
                    "VALUES (?,?,?,?,?,?,?,?)",
                arrayOf(1L, "Walk", "20 minutes", "2026-05-10", 9, 0, "PENDING", 1780001000L)
            )
            db.execSQL(
                "INSERT INTO tasks (id, title, notes, dayKey, hour, minute, status, createdAt) " +
                    "VALUES (?,?,?,?,?,?,?,?)",
                arrayOf(2L, "Read", "", "2026-05-10", null, null, "DONE", 1780001100L)
            )
            db.execSQL(
                "INSERT INTO tasks (id, title, notes, dayKey, hour, minute, status, createdAt) " +
                    "VALUES (?,?,?,?,?,?,?,?)",
                arrayOf(3L, "Skipped task", "note", "2026-05-09", 18, 15, "SKIPPED", 1780001200L)
            )

            db.execSQL(
                "INSERT INTO day_reviews (dayKey, mood, completedAt) VALUES (?,?,?)",
                arrayOf("2026-05-10", 4, 1780002000L)
            )

            db.execSQL(
                "INSERT INTO review_items (id, dayKey, title, isCustom, status, position) " +
                    "VALUES (?,?,?,?,?,?)",
                arrayOf(1L, "2026-05-10", "Did I stick to my habits?", 0, "DONE", 0)
            )
            db.execSQL(
                "INSERT INTO review_items (id, dayKey, title, isCustom, status, position) " +
                    "VALUES (?,?,?,?,?,?)",
                arrayOf(2L, "2026-05-10", "Custom question", 1, "PENDING", 1)
            )

            db.execSQL(
                "INSERT INTO accountability_contacts (id, name, phone, message, sendDaily, " +
                    "dailyHour, dailyMinute) VALUES (?,?,?,?,?,?,?)",
                arrayOf(1L, "Sam", "+10000000000", "Keep going", 1, 20, 0)
            )

            // Same master table rows that Room writes for a fresh v1 database.
            db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '5ea45ab1edf643826bfff4eb56ae3d5b')")
            db.version = 1
        } finally {
            db.close()
        }
    }

    @Test
    fun populatedV1DatabaseOpensWithCurrentSchemaWithoutDataLoss() = runBlocking {
        createPopulatedV1Database()

        val room = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals(1, room.openHelper.readableDatabase.query("PRAGMA user_version").use {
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

    private companion object {
        // Exact v1 DDL from app/schemas/com.habitwork.app.data.db.AppDatabase/1.json.
        val V1_DDL = listOf(
            "CREATE TABLE IF NOT EXISTS `habits` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `kind` TEXT NOT NULL, `state` TEXT NOT NULL, `streakStartEpochMillis` INTEGER NOT NULL, `currentStreakMillis` INTEGER NOT NULL, `longestStreakMillis` INTEGER NOT NULL, `relapseCount` INTEGER NOT NULL, `alarmHour` INTEGER, `alarmMinute` INTEGER, `createdAt` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `habit_recurrences` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `habitId` INTEGER NOT NULL, `triggerType` TEXT NOT NULL, `hourOfDay` INTEGER NOT NULL, `minute` INTEGER NOT NULL, `dayOfWeek` INTEGER)",
            "CREATE TABLE IF NOT EXISTS `tasks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `notes` TEXT NOT NULL, `dayKey` TEXT NOT NULL, `hour` INTEGER, `minute` INTEGER, `status` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `day_reviews` (`dayKey` TEXT NOT NULL, `mood` INTEGER, `completedAt` INTEGER, PRIMARY KEY(`dayKey`))",
            "CREATE TABLE IF NOT EXISTS `review_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `dayKey` TEXT NOT NULL, `title` TEXT NOT NULL, `isCustom` INTEGER NOT NULL, `status` TEXT NOT NULL, `position` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `accountability_contacts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `phone` TEXT NOT NULL, `message` TEXT NOT NULL, `sendDaily` INTEGER NOT NULL, `dailyHour` INTEGER NOT NULL, `dailyMinute` INTEGER NOT NULL)"
        )
    }
}

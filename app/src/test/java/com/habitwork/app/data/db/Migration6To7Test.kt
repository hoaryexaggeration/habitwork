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
class Migration6To7Test {

    private lateinit var context: Context
    private lateinit var originalProvider: TimeProvider
    private val dbName = "habitwork-migration-6-to-7-test.db"
    private val utc = ZoneId.of("UTC")

    @Before
    fun setUp() {
        originalProvider = AppClock.provider
        AppClock.provider = FixedTimeProvider(Instant.parse("2026-06-10T09:00:00Z"), utc)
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

    @Test
    fun migrationKeepsV6RowsAndAddsDefaultIconName() = runBlocking {
        V6DatabaseFixture.createPopulated(context, dbName)
        val room = openCurrentDatabase()
        try {
            assertEquals(12, version(room))
            val habits = room.habitDao().allSnapshot().associateBy { it.id }
            assertEquals(3, habits.size)
            assertEquals("No sugar", habits.getValue(1L).name)
            assertEquals("", habits.getValue(1L).iconName)
            assertEquals("", habits.getValue(2L).iconName)
            assertEquals(3, room.taskDao().allTasksSnapshot().size)
            assertEquals(2, room.reminderDao().allSnapshot().size)
            assertEquals(1, room.calendarDao().allSnapshot().size)
            val sessions = room.focusDao().allSnapshot()
            assertEquals(1, sessions.size)
            assertEquals("COUNTDOWN", sessions.single().kind.name)
            assertNotNull(room.reviewDao().reviewForDay("2026-05-10"))
            assertTrue(room.journalDao().allSnapshot().isEmpty())
            assertTrue(room.journalDao().templatesSnapshot().isEmpty())
        } finally {
            room.close()
        }
    }

    @Test
    fun reopenKeepsRowsAndDoesNotDuplicate() = runBlocking {
        V6DatabaseFixture.createPopulated(context, dbName)
        val first = openCurrentDatabase()
        try {
            assertEquals(3, first.habitDao().allSnapshot().size)
        } finally {
            first.close()
        }
        val reopened = openCurrentDatabase()
        try {
            assertEquals(12, version(reopened))
            assertEquals(3, reopened.habitDao().allSnapshot().size)
            assertEquals(1, reopened.focusDao().allSnapshot().size)
            assertEquals(0, reopened.journalDao().allSnapshot().size)
        } finally {
            reopened.close()
        }
    }
}

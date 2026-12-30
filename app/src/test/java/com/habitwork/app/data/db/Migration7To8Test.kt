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
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
class Migration7To8Test {

    private lateinit var context: Context
    private lateinit var originalProvider: TimeProvider
    private val dbName = "habitwork-migration-7-to-8-test.db"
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
    fun migrationKeepsV7RowsAndAddsJournalAndTemplateTables() = runBlocking {
        V7DatabaseFixture.createPopulated(context, dbName)
        val room = openCurrentDatabase()
        try {
            assertEquals(14, version(room))

            val habits = room.habitDao().allSnapshot().associateBy { it.id }
            assertEquals(3, habits.size)
            assertEquals("star", habits.getValue(1L).iconName)
            assertEquals("No sugar", habits.getValue(1L).name)
            assertEquals("", habits.getValue(2L).iconName)

            assertEquals(3, room.taskDao().allTasksSnapshot().size)
            assertEquals("Planning", room.calendarDao().allSnapshot().single().title)
            assertEquals(2, room.reminderDao().allSnapshot().size)
            assertEquals(1, room.focusDao().allSnapshot().size)
            assertEquals("Sam", room.contactDao().all().single().name)
            assertNotNull(room.reviewDao().reviewForDay("2026-05-10"))
            assertEquals(1, room.taskDao().listsSnapshot().size)
            assertEquals(1, room.taskDao().subtasksFor(1L).size)

            assertTrue(room.journalDao().allSnapshot().isEmpty())
            assertTrue(room.journalDao().templatesSnapshot().isEmpty())
        } finally {
            room.close()
        }
    }

    @Test
    fun journalAndTemplateRowsPersistAcrossReopen() = runBlocking {
        V7DatabaseFixture.createPopulated(context, dbName)
        val first = openCurrentDatabase()
        try {
            val journalId = first.journalDao().insert(
                JournalEntryEntity(
                    dayKey = "2026-06-10",
                    title = "Morning",
                    body = "Private entry",
                    createdAtEpochMillis = 1000L,
                    updatedAtEpochMillis = 2000L,
                    timezoneId = "UTC",
                )
            )
            assertTrue(journalId > 0)
            val templateId = first.journalDao().insertTemplate(
                ReviewTemplateEntity(
                    name = "My template",
                    prompts = "First prompt\nSecond prompt",
                    createdAtEpochMillis = 1000L,
                    updatedAtEpochMillis = 1000L,
                )
            )
            assertTrue(templateId > 0)
        } finally {
            first.close()
        }

        val reopened = openCurrentDatabase()
        try {
            assertEquals(14, version(reopened))
            assertEquals(1, reopened.journalDao().allSnapshot().size)
            assertEquals("Private entry", reopened.journalDao().allSnapshot().single().body)
            assertEquals(1, reopened.journalDao().templatesSnapshot().size)
            assertEquals("First prompt\nSecond prompt", reopened.journalDao().templatesSnapshot().single().prompts)
            assertEquals(3, reopened.habitDao().allSnapshot().size)
            assertNull(reopened.journalDao().byId(999L))
        } finally {
            reopened.close()
        }
    }
}

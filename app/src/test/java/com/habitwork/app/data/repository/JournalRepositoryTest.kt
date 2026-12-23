package com.habitwork.app.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.TestApplication
import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.domain.journal.DefaultReviewTemplates
import com.habitwork.app.domain.journal.FakeJournalSettingsRepository
import com.habitwork.app.domain.journal.JournalEntry
import com.habitwork.app.domain.journal.ReviewTemplate
import com.habitwork.app.domain.repository.JournalRepository
import kotlinx.coroutines.flow.first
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
class JournalRepositoryTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var settings: FakeJournalSettingsRepository
    private lateinit var repository: JournalRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        settings = FakeJournalSettingsRepository()
        repository = RoomJournalRepository(
            db = db,
            settings = settings,
            timeProvider = FixedTimeProvider(Instant.parse("2026-06-10T09:00:00Z"), ZoneId.of("UTC")),
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun entry(
        dayKey: String = "2026-06-10",
        title: String = "Morning",
        body: String = "Hello journal",
        createdAt: Long = 1000L,
        updatedAt: Long = 1000L,
    ) = JournalEntry(
        dayKey = dayKey,
        title = title,
        body = body,
        createdAtEpochMillis = createdAt,
        updatedAtEpochMillis = updatedAt,
        timezoneId = "UTC",
    )

    @Test
    fun insertReadUpdateAndDelete() = runBlocking {
        val id = repository.insertEntry(entry())
        assertTrue(id > 0)
        val stored = repository.getEntry(id)
        assertNotNull(stored)
        assertEquals("Hello journal", stored!!.body)
        assertEquals("Morning", stored.title)

        val updated = stored.copy(title = "Evening", body = "Changed", updatedAtEpochMillis = 2000L)
        repository.updateEntry(updated)
        assertEquals("Changed", repository.getEntry(id)!!.body)
        assertEquals(2000L, repository.getEntry(id)!!.updatedAtEpochMillis)

        assertEquals(1, repository.observeEntriesForDay("2026-06-10").first().size)
        assertEquals(1, repository.observeAllEntries().first().size)

        repository.deleteEntry(id)
        assertNull(repository.getEntry(id))
        assertTrue(repository.getAllEntriesSnapshot().isEmpty())
    }

    @Test
    fun entriesAreOrderedByDayAndCreationTime() = runBlocking {
        val olderDay = repository.insertEntry(entry(dayKey = "2026-06-09", createdAt = 2000L, updatedAt = 2000L))
        val firstToday = repository.insertEntry(entry(dayKey = "2026-06-10", createdAt = 1000L, updatedAt = 1000L))
        val laterToday = repository.insertEntry(entry(dayKey = "2026-06-10", createdAt = 3000L, updatedAt = 3000L))

        val today = repository.getEntriesForDay("2026-06-10")
        assertEquals(listOf(firstToday, laterToday), today.map { it.id })

        val all = repository.getAllEntriesSnapshot()
        assertEquals(listOf(laterToday, firstToday, olderDay), all.map { it.id })
    }

    @Test
    fun searchMatchesTitleAndBodyAndEscapesWildcards() = runBlocking {
        repository.insertEntry(entry(title = "100% done", body = "score"))
        repository.insertEntry(entry(title = "100x done", body = "other"))
        repository.insertEntry(entry(title = "a_b", body = "under"))
        repository.insertEntry(entry(title = "axb", body = "none"))

        assertEquals(listOf("100% done"), repository.searchEntries("100%").map { it.title })
        assertEquals(listOf("a_b"), repository.searchEntries("a_b").map { it.title })
        assertEquals(listOf("100% done"), repository.searchEntries("SCORE").map { it.title })
        assertEquals(1, repository.searchEntries("done", limit = 1).size)
        assertTrue(repository.searchEntries("   ").isEmpty())
        assertTrue(repository.searchEntries("missing").isEmpty())
    }

    @Test
    fun defaultTemplatesSeedOnceAndDeletedTemplatesStayDeleted() = runBlocking {
        repository.ensureDefaultTemplates()
        val seeded = repository.getTemplatesSnapshot()
        assertEquals(DefaultReviewTemplates.all.size, seeded.size)
        assertEquals(DefaultReviewTemplates.all.map { it.name }, seeded.map { it.name })
        assertTrue(settings.seededValue)

        seeded.forEach { repository.deleteTemplate(it.id) }
        assertTrue(repository.getTemplatesSnapshot().isEmpty())

        repository.ensureDefaultTemplates()
        assertTrue(repository.getTemplatesSnapshot().isEmpty())
    }

    @Test
    fun seedingDoesNotDuplicateExistingTemplates() = runBlocking {
        repository.insertTemplate(
            ReviewTemplate(
                name = "Existing",
                prompts = listOf("Keep me"),
                createdAtEpochMillis = 100L,
                updatedAtEpochMillis = 100L,
            )
        )
        repository.ensureDefaultTemplates()
        assertEquals(listOf("Existing"), repository.getTemplatesSnapshot().map { it.name })
        assertTrue(settings.seededValue)
    }

    @Test
    fun templateCrudWorks() = runBlocking {
        val id = repository.insertTemplate(
            ReviewTemplate(
                name = "My template",
                prompts = listOf("One", "Two"),
                createdAtEpochMillis = 100L,
                updatedAtEpochMillis = 100L,
            )
        )
        assertEquals(listOf("One", "Two"), repository.getTemplate(id)!!.prompts)
        assertEquals(1, repository.observeTemplates().first().size)

        repository.updateTemplate(
            repository.getTemplate(id)!!.copy(
                name = "Renamed",
                prompts = listOf("Three"),
                updatedAtEpochMillis = 200L,
            )
        )
        val updated = repository.getTemplate(id)!!
        assertEquals("Renamed", updated.name)
        assertEquals(listOf("Three"), updated.prompts)
        assertEquals(100L, updated.createdAtEpochMillis)

        repository.deleteTemplate(id)
        assertNull(repository.getTemplate(id))
        assertTrue(repository.getTemplatesSnapshot().isEmpty())
    }
}

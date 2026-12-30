package com.habitwork.app.domain.usecase.journal

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.TestApplication
import com.habitwork.app.TestJournalCipher
import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.ReviewItemEntity
import com.habitwork.app.data.db.ReviewItemStatus
import com.habitwork.app.data.repository.ReviewRepository as RoomReviewRepository
import com.habitwork.app.data.repository.RoomJournalRepository
import com.habitwork.app.domain.journal.DefaultReviewTemplates
import com.habitwork.app.domain.journal.FakeJournalSettingsRepository
import com.habitwork.app.domain.journal.JournalPrivacy
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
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
class JournalUseCasesTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var settings: FakeJournalSettingsRepository
    private lateinit var time: FixedTimeProvider
    private lateinit var journalRepository: RoomJournalRepository
    private lateinit var reviewRepository: RoomReviewRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        settings = FakeJournalSettingsRepository()
        time = FixedTimeProvider(Instant.parse("2026-06-10T09:00:00Z"), ZoneId.of("UTC"))
        journalRepository = RoomJournalRepository(db, settings, time, TestJournalCipher.create())
        reviewRepository = RoomReviewRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun addEntryTrimsTextAndStoresRealTimeAndZone() = runBlocking {
        val id = AddJournalEntryUseCase(journalRepository, time)(
            dayKey = "2026-06-10",
            title = "  Morning notes  ",
            body = "  Today was calm.  ",
        )
        val stored = journalRepository.getEntry(id)!!
        assertEquals("2026-06-10", stored.dayKey)
        assertEquals("Morning notes", stored.title)
        assertEquals("Today was calm.", stored.body)
        assertEquals(time.nowMillis(), stored.createdAtEpochMillis)
        assertEquals(time.nowMillis(), stored.updatedAtEpochMillis)
        assertEquals("UTC", stored.timezoneId)
    }

    @Test
    fun addEntryRejectsBadInput() {
        val add = AddJournalEntryUseCase(journalRepository, time)
        runBlocking {
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { add("2026-06-10", "Title", "   ") }
            }
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { add("10-06-2026", "Title", "Body") }
            }
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { add("2026-06-10", "a".repeat(JournalPrivacy.MAX_TITLE_LENGTH + 1), "Body") }
            }
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { add("2026-06-10", "Title", "a".repeat(JournalPrivacy.MAX_BODY_LENGTH + 1)) }
            }
        }
    }

    @Test
    fun updateEntryTrimsAndKeepsCreatedTime() = runBlocking {
        val add = AddJournalEntryUseCase(journalRepository, time)
        val id = add("2026-06-10", "First", "First body")
        time.setInstant(Instant.parse("2026-06-10T10:00:00Z"))
        val updated = UpdateJournalEntryUseCase(journalRepository, time)(id, "  Second  ", "  New body  ")
        assertEquals("Second", updated.title)
        assertEquals("New body", updated.body)
        assertEquals(Instant.parse("2026-06-10T09:00:00Z").toEpochMilli(), updated.createdAtEpochMillis)
        assertEquals(Instant.parse("2026-06-10T10:00:00Z").toEpochMilli(), updated.updatedAtEpochMillis)
        assertEquals("New body", journalRepository.getEntry(id)!!.body)
    }

    @Test
    fun updateRejectsMissingEntryAndBlankBody(): Unit = runBlocking {
        val update = UpdateJournalEntryUseCase(journalRepository, time)
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { update(99L, "Title", "Body") }
        }
        val id = AddJournalEntryUseCase(journalRepository, time)("2026-06-10", "First", "Body")
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { update(id, "Title", "  ") }
        }
    }

    @Test
    fun deleteEntryRemovesIt(): Unit = runBlocking {
        val id = AddJournalEntryUseCase(journalRepository, time)("2026-06-10", "First", "Body")
        DeleteJournalEntryUseCase(journalRepository)(id)
        assertEquals(null, journalRepository.getEntry(id))
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { DeleteJournalEntryUseCase(journalRepository)(0L) }
        }
    }

    @Test
    fun restoreEntryPutsBackSameIdAndTimestamps(): Unit = runBlocking {
        val id = AddJournalEntryUseCase(journalRepository, time)("2026-06-10", "First", "Body")
        val original = journalRepository.getEntry(id)!!
        DeleteJournalEntryUseCase(journalRepository)(id)
        val restoredId = RestoreJournalEntryUseCase(journalRepository)(original)
        assertEquals(id, restoredId)
        assertEquals(original, journalRepository.getEntry(id))
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { RestoreJournalEntryUseCase(journalRepository)(original.copy(id = 0)) }
        }
    }

    @Test
    fun saveTemplateTrimsDeduplicatesAndUpdates() = runBlocking {
        val save = SaveReviewTemplateUseCase(journalRepository, time)
        val id = save(
            id = null,
            name = "  Focus review  ",
            prompts = listOf("  What went well?  ", "What blocked me?", "", "What went well?"),
        )
        val created = journalRepository.getTemplate(id)!!
        assertEquals("Focus review", created.name)
        assertEquals(listOf("What went well?", "What blocked me?"), created.prompts)
        assertEquals(time.nowMillis(), created.createdAtEpochMillis)

        time.setInstant(Instant.parse("2026-06-11T09:00:00Z"))
        val sameId = save(
            id = id,
            name = "Evening",
            prompts = listOf("One prompt"),
        )
        assertEquals(id, sameId)
        val updated = journalRepository.getTemplate(id)!!
        assertEquals("Evening", updated.name)
        assertEquals(listOf("One prompt"), updated.prompts)
        assertEquals(Instant.parse("2026-06-10T09:00:00Z").toEpochMilli(), updated.createdAtEpochMillis)
        assertEquals(Instant.parse("2026-06-11T09:00:00Z").toEpochMilli(), updated.updatedAtEpochMillis)
        assertEquals(1, journalRepository.getTemplatesSnapshot().size)
    }

    @Test
    fun saveTemplateRejectsInvalidInput() {
        val save = SaveReviewTemplateUseCase(journalRepository, time)
        runBlocking {
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { save(null, "   ", listOf("Prompt")) }
            }
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { save(null, "Name", listOf("  ", "")) }
            }
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { save(null, "Name", (1..(JournalPrivacy.MAX_TEMPLATE_PROMPTS + 1)).map { "P$it" }) }
            }
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { save(null, "Name", listOf("a".repeat(JournalPrivacy.MAX_PROMPT_LENGTH + 1))) }
            }
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { save(null, "Name", listOf("Line one\nLine two")) }
            }
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { save(99L, "Name", listOf("Prompt")) }
            }
        }
    }

    @Test
    fun deleteTemplateRequiresPositiveId() {
        runBlocking {
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { DeleteReviewTemplateUseCase(journalRepository)(0L) }
            }
        }
    }

    @Test
    fun ensureDefaultTemplatesSeedsDefaultsOnce() = runBlocking {
        val ensure = EnsureDefaultTemplatesUseCase(journalRepository)
        ensure()
        val templates = journalRepository.getTemplatesSnapshot()
        assertEquals(DefaultReviewTemplates.all.size, templates.size)
        assertEquals(DefaultReviewTemplates.all.first().prompts, templates.first().prompts)
        assertTrue(settings.seededValue)

        templates.forEach { journalRepository.deleteTemplate(it.id) }
        ensure()
        assertTrue(journalRepository.getTemplatesSnapshot().isEmpty())
    }

    @Test
    fun applyTemplateReplacesStandardItemsAndKeepsCustomAndMatchedStatus() = runBlocking {
        val day = "2026-06-10"
        reviewRepository.insertItem(
            ReviewItemEntity(dayKey = day, title = "Did I stick to my habits?", status = ReviewItemStatus.DONE, position = 0)
        )
        reviewRepository.insertItem(
            ReviewItemEntity(dayKey = day, title = "Old prompt", position = 1)
        )
        reviewRepository.insertItem(
            ReviewItemEntity(dayKey = day, title = "My own question", isCustom = true, position = 2)
        )
        val templateId = SaveReviewTemplateUseCase(journalRepository, time)(
            id = null,
            name = "Focus",
            prompts = listOf("Did I stick to my habits?", "New prompt 1", "New prompt 2"),
        )
        ApplyReviewTemplateUseCase(reviewRepository, journalRepository)(day, templateId)

        val items = reviewRepository.getItemsForDay(day)
        assertEquals(
            listOf(
                "Did I stick to my habits?",
                "New prompt 1",
                "New prompt 2",
                "My own question",
            ),
            items.map { it.title },
        )
        assertEquals(ReviewItemStatus.DONE, items[0].status)
        assertEquals(ReviewItemStatus.PENDING, items[1].status)
        assertEquals(ReviewItemStatus.PENDING, items[2].status)
        assertTrue(items[3].isCustom)
        assertEquals(listOf(0, 1, 2, 3), items.map { it.position })
    }

    @Test
    fun applyTemplateRejectsMissingTemplate() {
        runBlocking {
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking {
                    ApplyReviewTemplateUseCase(reviewRepository, journalRepository)("2026-06-10", 1234L)
                }
            }
        }
    }

    @Test
    fun defaultItemsUseFirstTemplateWhenPresent() = runBlocking {
        val day = "2026-06-10"
        reviewRepository.initializeDefaultItems(day)
        assertEquals(
            DefaultReviewTemplates.all.first().prompts,
            reviewRepository.getItemsForDay(day).map { it.title },
        )

        SaveReviewTemplateUseCase(journalRepository, time)(
            id = null,
            name = "Custom",
            prompts = listOf("Question one", "Question two"),
        )
        val nextDay = "2026-06-11"
        reviewRepository.initializeDefaultItems(nextDay)
        assertEquals(
            listOf("Question one", "Question two"),
            reviewRepository.getItemsForDay(nextDay).map { it.title },
        )
    }

    @Test
    fun searchHistoryFindsJournalEntriesAndReviewItems(): Unit = runBlocking {
        AddJournalEntryUseCase(journalRepository, time)("2026-06-10", "Morning", "Went for a run")
        reviewRepository.insertItem(
            ReviewItemEntity(dayKey = "2026-06-09", title = "Did I run today?", position = 0)
        )
        val search = SearchJournalHistoryUseCase(journalRepository, reviewRepository)
        val results = search("run")
        assertEquals(1, results.entries.size)
        assertEquals(1, results.reviewItems.size)
        assertEquals(2, results.totalCount)
        assertTrue(search("   ").isEmpty)
        assertTrue(search("nothing-here").isEmpty)
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { search("run", limit = 0) }
        }
    }
}

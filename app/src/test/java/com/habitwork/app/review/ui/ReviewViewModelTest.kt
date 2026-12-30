package com.habitwork.app.review.ui

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.AppContainer
import com.habitwork.app.TestApplication
import com.habitwork.app.TestJournalCipher
import com.habitwork.app.core.time.ElapsedRealtimeProvider
import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.DayReviewEntity
import com.habitwork.app.domain.journal.JournalExportSerializer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
class ReviewViewModelTest {

    private class FakeElapsed : ElapsedRealtimeProvider {
        override fun elapsedRealtimeMillis(): Long = 10_000L
        override fun bootCount(): Int? = 7
    }

    private val dispatcher = UnconfinedTestDispatcher()
    private val time = FixedTimeProvider(Instant.parse("2026-12-24T21:00:00Z"), ZoneId.of("UTC"))
    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var container: AppContainer
    private lateinit var viewModel: ReviewViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        container = AppContainer(context, db, time, FakeElapsed(), TestJournalCipher.create())
        viewModel = createViewModel()
    }

    private fun createViewModel(): ReviewViewModel = ReviewViewModel(
        reviewRepository = container.reviewRepository,
        journalRepository = container.journalRepository,
        journalSettingsRepository = container.journalSettingsRepository,
        addJournalEntryUseCase = container.addJournalEntryUseCase,
        updateJournalEntryUseCase = container.updateJournalEntryUseCase,
        deleteJournalEntryUseCase = container.deleteJournalEntryUseCase,
        restoreJournalEntryUseCase = container.restoreJournalEntryUseCase,
        saveReviewTemplateUseCase = container.saveReviewTemplateUseCase,
        deleteReviewTemplateUseCase = container.deleteReviewTemplateUseCase,
        applyReviewTemplateUseCase = container.applyReviewTemplateUseCase,
        ensureDefaultTemplatesUseCase = container.ensureDefaultTemplatesUseCase,
        searchJournalHistoryUseCase = container.searchJournalHistoryUseCase,
        timeProvider = container.timeProvider,
    )

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun prepareJournalExportBuildsPlainJsonForAllEntriesAndReviews() = runBlocking {
        container.addJournalEntryUseCase("2026-12-24", "Morning page", "I wrote about today.")
        container.reviewRepository.upsertReview(
            DayReviewEntity(
                dayKey = "2026-12-24",
                mood = 8,
                completedAt = LocalDateTime.of(2026, 12, 24, 20, 30),
            )
        )

        viewModel.prepareJournalExport()

        val payload = withTimeout(10_000) {
            viewModel.state.first { it.exportPayload != null }.exportPayload
        }
        assertNotNull(payload)
        assertEquals("habitwork-journal-2026-12-24.json", payload!!.fileName)

        val decoded = JournalExportSerializer.decode(payload.bytes)
        assertEquals(1, decoded.schemaVersion)
        assertEquals(1, decoded.entries.size)
        assertEquals("Morning page", decoded.entries.single().title)
        assertEquals("I wrote about today.", decoded.entries.single().body)
        assertEquals(1, decoded.reviews.size)
        assertEquals(8, decoded.reviews.single().mood)
        assertEquals(LocalDateTime.of(2026, 12, 24, 20, 30), decoded.reviews.single().completedAt)

        viewModel.onExportResult(true)
        assertNull(viewModel.state.value.exportPayload)
        assertEquals("Journal exported", viewModel.state.value.message)

        viewModel.onExportResult(false)
        assertEquals("Could not save the export file", viewModel.state.value.message)
    }
}

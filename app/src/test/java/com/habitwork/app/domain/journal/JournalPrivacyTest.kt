package com.habitwork.app.domain.journal

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.TestApplication
import com.habitwork.app.TestJournalCipher
import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.data.db.AccountabilityContactEntity
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.CalendarEventEntity
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.ReviewItemEntity
import com.habitwork.app.data.db.TaskEntity
import com.habitwork.app.data.repository.RoomJournalRepository
import com.habitwork.app.data.repository.SharedPreferencesJournalSettingsRepository
import com.habitwork.app.domain.usecase.journal.AddJournalEntryUseCase
import com.habitwork.app.domain.usecase.journal.DeleteJournalEntryUseCase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class JournalPrivacyTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private val time = FixedTimeProvider(Instant.parse("2026-06-10T09:00:00Z"), ZoneId.of("UTC"))

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("habitwork_journal_settings", Context.MODE_PRIVATE)
            .edit().clear().commit()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun previewsAreHiddenByDefaultAndSettingPersists() {
        val settings = SharedPreferencesJournalSettingsRepository(context)
        assertTrue(settings.arePreviewsHidden())
        assertFalse(settings.wereDefaultTemplatesSeeded())

        settings.setPreviewsHidden(false)
        settings.markDefaultTemplatesSeeded()

        val reopened = SharedPreferencesJournalSettingsRepository(context)
        assertFalse(reopened.arePreviewsHidden())
        assertTrue(reopened.wereDefaultTemplatesSeeded())
    }

    @Test
    fun privacyNoteStatesLocalOnlyRules() {
        val note = JournalPrivacy.PRIVATE_NOTE.lowercase()
        assertTrue(note.contains("phone"))
        assertTrue(note.contains("tasks"))
        assertTrue(note.contains("calendar"))
        assertTrue(note.contains("ally"))
        assertTrue(JournalPrivacy.DEFAULT_HIDE_PREVIEWS)
    }

    @Test
    fun searchPatternEscapesWildcardsAndBackslash() {
        assertEquals("%100\\%\\_x\\\\y%", SearchPattern.like("100%_x\\y"))
    }

    @Test
    fun journalTextStaysOutOfEveryOtherTable() = runBlocking {
        val habitId = db.habitDao().insert(HabitEntity(name = "Read", kind = HabitKind.ROUTINE))
        val taskId = db.taskDao().insert(
            TaskEntity(title = "Write report", notes = "Draft", dayKey = "2026-06-10")
        )
        val calendarId = db.calendarDao().insert(
            CalendarEventEntity(
                title = "Meeting",
                notes = "With team",
                location = "Room 1",
                startDayKey = "2026-06-10",
                endDayKey = "2026-06-10",
                timezoneId = "UTC",
            )
        )
        val contactId = db.contactDao().insert(
            AccountabilityContactEntity(name = "Sam", phone = "123", message = "Keep going")
        )
        db.reviewDao().insertItem(
            ReviewItemEntity(dayKey = "2026-06-10", title = "Did I read?", position = 0)
        )

        val taskBefore = db.taskDao().byId(taskId)!!
        val calendarBefore = db.calendarDao().allSnapshot().single()
        val contactBefore = db.contactDao().byId(contactId)!!
        val habitBefore = db.habitDao().byId(habitId)!!

        val settings = SharedPreferencesJournalSettingsRepository(context)
        val journalRepository = RoomJournalRepository(db, settings, time, TestJournalCipher.create())
        val secretTitle = "SECRET-TITLE-42"
        val secretBody = "SECRET-BODY-42 private thoughts"
        val journalId = AddJournalEntryUseCase(journalRepository, time)(
            "2026-06-10",
            secretTitle,
            secretBody,
        )

        // The journal entry exists only in the journal table.
        assertEquals(secretBody, journalRepository.getEntry(journalId)!!.body)
        val rawJournal = db.journalDao().allSnapshot().single()
        assertEquals(1, db.journalDao().allSnapshot().size)
        assertFalse(rawJournal.title.contains("SECRET"))
        assertFalse(rawJournal.body.contains("SECRET"))
        assertTrue(JournalCipherFormat.isEncrypted(rawJournal.title))
        assertTrue(JournalCipherFormat.isEncrypted(rawJournal.body))

        // Other feature rows are unchanged and contain no journal text.
        assertEquals(taskBefore, db.taskDao().byId(taskId))
        assertEquals(calendarBefore, db.calendarDao().allSnapshot().single())
        assertEquals(contactBefore, db.contactDao().byId(contactId))
        assertEquals(habitBefore, db.habitDao().byId(habitId))
        assertTrue(db.taskDao().eventsFor(taskId).isEmpty())
        assertTrue(db.taskDao().subtasksFor(taskId).isEmpty())
        assertTrue(db.focusDao().allSnapshot().isEmpty())
        assertEquals(1L, calendarId)

        val otherText = listOf(
            db.taskDao().byId(taskId)!!.title,
            db.taskDao().byId(taskId)!!.notes,
            db.calendarDao().allSnapshot().single().title,
            db.calendarDao().allSnapshot().single().notes,
            db.contactDao().byId(contactId)!!.message,
            db.reviewDao().itemsForDay("2026-06-10").single().title,
            db.habitDao().byId(habitId)!!.name,
        )
        assertTrue(otherText.none { it.contains("SECRET") })

        DeleteJournalEntryUseCase(journalRepository)(journalId)
        assertTrue(db.journalDao().allSnapshot().isEmpty())
        assertEquals(taskBefore, db.taskDao().byId(taskId))
        assertEquals(calendarBefore, db.calendarDao().allSnapshot().single())
        assertEquals(contactBefore, db.contactDao().byId(contactId))
    }
}

package com.habitwork.app.domain.calendar

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.TestApplication
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.repository.RoomCalendarRepository
import java.time.DayOfWeek
import kotlinx.coroutines.flow.first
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
class CalendarRepositoryTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repository: RoomCalendarRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = RoomCalendarRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun event(
        title: String = "Meeting",
        reminderMinutesBefore: Int? = null,
        allDay: Boolean = false,
    ): CalendarEvent = if (allDay) {
        CalendarEvent(
            title = title,
            startDayKey = "2026-12-20",
            endDayKey = "2026-12-20",
            allDay = true,
            timezoneId = "UTC",
        )
    } else {
        CalendarEvent(
            title = title,
            startDayKey = "2026-12-20",
            startHour = 9,
            startMinute = 0,
            endDayKey = "2026-12-20",
            endHour = 10,
            endMinute = 0,
            timezoneId = "Europe/Berlin",
            recurrenceKind = CalendarRecurrenceKind.WEEKDAYS,
            recurrenceIntervalDays = 2,
            recurrenceWeekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY),
            recurrenceUntilDayKey = "2027-01-31",
            reminderMinutesBefore = reminderMinutesBefore,
            createdAtEpochMillis = 100L,
            updatedAtEpochMillis = 200L,
        )
    }

    @Test
    fun insertReadUpdateDeleteRoundTrip() = runBlocking {
        val id = repository.insertEvent(event())
        val stored = repository.getEvent(id)!!
        assertEquals("Meeting", stored.title)
        assertEquals(CalendarEventType.EVENT, stored.eventType)
        assertEquals("Europe/Berlin", stored.timezoneId)
        assertEquals(CalendarRecurrenceKind.WEEKDAYS, stored.recurrenceKind)
        assertEquals(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), stored.recurrenceWeekdays)
        assertEquals("2027-01-31", stored.recurrenceUntilDayKey)
        assertNull(stored.reminderMinutesBefore)

        repository.updateEvent(stored.copy(title = "Updated", reminderMinutesBefore = 30))
        val updated = repository.getEvent(id)!!
        assertEquals("Updated", updated.title)
        assertEquals(30, updated.reminderMinutesBefore)

        assertEquals(1, repository.observeAllEvents().first().size)
        repository.deleteEvent(id)
        assertNull(repository.getEvent(id))
        assertTrue(repository.observeAllEvents().first().isEmpty())
    }

    @Test
    fun reminderSnapshotOnlyReturnsTimedEventsWithReminder() = runBlocking {
        repository.insertEvent(event(title = "With reminder", reminderMinutesBefore = 10))
        repository.insertEvent(event(title = "No reminder"))
        repository.insertEvent(event(title = "All day", allDay = true))
        val pending = repository.getEventsWithReminderSnapshot()
        assertEquals(listOf("With reminder"), pending.map { it.title })
    }

    @Test
    fun getAllEventsSnapshotIsSortedByDayAndTime() = runBlocking {
        repository.insertEvent(event(title = "B"))
        repository.insertEvent(
            CalendarEvent(
                title = "A",
                startDayKey = "2026-12-19",
                startHour = 8,
                startMinute = 0,
                endDayKey = "2026-12-19",
                endHour = 9,
                endMinute = 0,
                timezoneId = "UTC",
            )
        )
        assertEquals(listOf("A", "B"), repository.getAllEventsSnapshot().map { it.title })
    }
}

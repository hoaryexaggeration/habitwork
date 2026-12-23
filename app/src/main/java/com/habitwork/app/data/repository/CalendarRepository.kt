package com.habitwork.app.data.repository

import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.domain.calendar.CalendarEvent
import com.habitwork.app.domain.calendar.toCalendarEvent
import com.habitwork.app.domain.calendar.toCalendarEventEntity
import com.habitwork.app.domain.repository.CalendarRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomCalendarRepository(private val db: AppDatabase) : CalendarRepository {
    private val dao = db.calendarDao()

    override fun observeAllEvents(): Flow<List<CalendarEvent>> =
        dao.observeAll().map { rows -> rows.map { it.toCalendarEvent() } }

    override suspend fun getAllEventsSnapshot(): List<CalendarEvent> =
        dao.allSnapshot().map { it.toCalendarEvent() }

    override suspend fun getEvent(id: Long): CalendarEvent? = dao.byId(id)?.toCalendarEvent()

    override suspend fun getEventsWithReminderSnapshot(): List<CalendarEvent> =
        dao.withReminderSnapshot().map { it.toCalendarEvent() }

    override suspend fun insertEvent(event: CalendarEvent): Long =
        dao.insert(event.toCalendarEventEntity())

    override suspend fun updateEvent(event: CalendarEvent) =
        dao.update(event.toCalendarEventEntity())

    override suspend fun deleteEvent(id: Long) = dao.delete(id)
}

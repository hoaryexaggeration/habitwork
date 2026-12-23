package com.habitwork.app.domain.repository

import com.habitwork.app.domain.calendar.CalendarEvent
import kotlinx.coroutines.flow.Flow

interface CalendarRepository {
    fun observeAllEvents(): Flow<List<CalendarEvent>>
    suspend fun getAllEventsSnapshot(): List<CalendarEvent>
    suspend fun getEvent(id: Long): CalendarEvent?
    suspend fun getEventsWithReminderSnapshot(): List<CalendarEvent>
    suspend fun insertEvent(event: CalendarEvent): Long
    suspend fun updateEvent(event: CalendarEvent)
    suspend fun deleteEvent(id: Long)
}

package com.habitwork.app.domain.calendar

interface CalendarReminderScheduler {
    suspend fun schedule(event: CalendarEvent)
    suspend fun cancel(eventId: Long)
    suspend fun rescheduleAll()
}
package com.habitwork.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.domain.calendar.CalendarEvent
import com.habitwork.app.domain.calendar.CalendarRecurrenceCalculator
import com.habitwork.app.domain.calendar.CalendarReminderScheduler
import com.habitwork.app.domain.repository.CalendarRepository

class AndroidCalendarReminderScheduler(
    context: Context,
    private val calendarRepository: CalendarRepository,
    private val timeProvider: TimeProvider,
) : CalendarReminderScheduler {

    private val appContext = context.applicationContext

    private fun alarmManager(): AlarmManager =
        appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    override suspend fun schedule(event: CalendarEvent) {
        if (event.id <= 0 || event.reminderMinutesBefore == null || event.allDay) {
            cancel(event.id)
            return
        }
        val triggerAtMillis = CalendarRecurrenceCalculator.nextReminderTriggerMillis(
            event = event,
            afterEpochMillis = timeProvider.nowMillis(),
        )
        cancel(event.id)
        if (triggerAtMillis == null || triggerAtMillis <= timeProvider.nowMillis()) return
        val pendingIntent = pendingIntent(
            eventId = event.id,
            flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        ) ?: return
        val manager = alarmManager()
        val canUseExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            manager.canScheduleExactAlarms()
        if (canUseExact) {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    override suspend fun cancel(eventId: Long) {
        if (eventId <= 0) return
        val pendingIntent = pendingIntent(
            eventId = eventId,
            flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
        )
        if (pendingIntent != null) {
            alarmManager().cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    override suspend fun rescheduleAll() {
        val withReminder = calendarRepository.getEventsWithReminderSnapshot()
        val expected = withReminder.map { it.id }.toSet()
        for (event in calendarRepository.getAllEventsSnapshot()) {
            if (event.id !in expected) cancel(event.id)
        }
        for (event in withReminder) {
            schedule(event)
        }
    }

    private fun intent(eventId: Long): Intent =
        Intent(appContext, CalendarReminderReceiver::class.java).apply {
            action = CalendarReminderReceiver.ACTION_CALENDAR_REMINDER
            data = Uri.parse("habitwork://calendar/$eventId/reminder")
            putExtra(CalendarReminderReceiver.EXTRA_EVENT_ID, eventId)
        }

    private fun pendingIntent(eventId: Long, flags: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            appContext,
            requestCode(eventId),
            intent(eventId),
            flags,
        )

    private fun requestCode(eventId: Long): Int =
        ((eventId and 0x1FFFFFFFL).toInt()) or 0x40000000
}
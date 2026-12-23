package com.habitwork.app.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.habitwork.app.domain.calendar.CalendarEventType
import com.habitwork.app.domain.calendar.CalendarRecurrenceKind

@Entity(
    tableName = "calendar_events",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("taskId")],
)
data class CalendarEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String = "",
    val location: String = "",
    val eventType: CalendarEventType = CalendarEventType.EVENT,
    val startDayKey: String,
    val startHour: Int? = null,
    val startMinute: Int? = null,
    val endDayKey: String,
    val endHour: Int? = null,
    val endMinute: Int? = null,
    val allDay: Boolean = false,
    val timezoneId: String,
    val taskId: Long? = null,
    val recurrenceKind: CalendarRecurrenceKind = CalendarRecurrenceKind.NONE,
    val recurrenceIntervalDays: Int = 1,
    val recurrenceWeekdays: String = "",
    val recurrenceUntilDayKey: String? = null,
    val recurrenceSeriesId: String? = null,
    val reminderMinutesBefore: Int? = null,
    val createdAtEpochMillis: Long = 0L,
    val updatedAtEpochMillis: Long = 0L,
)

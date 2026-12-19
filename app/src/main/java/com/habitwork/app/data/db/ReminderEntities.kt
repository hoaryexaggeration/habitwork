package com.habitwork.app.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.habitwork.app.domain.reminder.ReminderType
import com.habitwork.app.domain.reminder.VibrationPreset

@Entity(
    tableName = "habit_reminders",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("habitId")],
)
data class HabitReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val hour: Int,
    val minute: Int,
    val weekdays: String = "",
    val type: ReminderType = ReminderType.URGENT,
    val enabled: Boolean = true,
    val snoozeMinutes: Int = 10,
    val soundUri: String? = null,
    val vibration: VibrationPreset = VibrationPreset.SHORT,
    val createdAtEpochMillis: Long,
)

@Entity(
    tableName = "reminder_state",
    foreignKeys = [
        ForeignKey(
            entity = HabitReminderEntity::class,
            parentColumns = ["id"],
            childColumns = ["reminderId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class ReminderStateEntity(
    @PrimaryKey val reminderId: Long,
    val snoozeUntilEpochMillis: Long? = null,
    val lastTriggeredAtEpochMillis: Long? = null,
)

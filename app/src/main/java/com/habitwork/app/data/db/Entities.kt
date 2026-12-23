package com.habitwork.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.habitwork.app.core.time.AppClock
import com.habitwork.app.domain.task.TaskEventType
import com.habitwork.app.domain.task.TaskPriority
import com.habitwork.app.domain.task.TaskRecurrenceKind
import java.time.LocalDateTime

enum class HabitKind { ABSTINENCE, ROUTINE }

enum class HabitState { ACTIVE, RELAPSED }

enum class TriggerType { HABIT }

enum class TaskStatus { PENDING, DONE, SKIPPED }

enum class ReviewItemStatus { PENDING, DONE, MISSED }

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: HabitKind = HabitKind.ABSTINENCE,
    val state: HabitState = HabitState.ACTIVE,
    val streakStartEpochMillis: Long = 0,
    val currentStreakMillis: Long = 0,
    val longestStreakMillis: Long = 0,
    val relapseCount: Int = 0,
    val alarmHour: Int? = null,
    val alarmMinute: Int? = null,
    @ColumnInfo(defaultValue = "''")
    val iconName: String = "",
    val createdAt: LocalDateTime = AppClock.provider.nowLocalDateTime(),
)

@Entity(tableName = "habit_recurrences")
data class HabitRecurrenceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val triggerType: TriggerType = TriggerType.HABIT,
    val hourOfDay: Int,
    val minute: Int = 0,
    val dayOfWeek: Int? = null,
)

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String = "",
    val dayKey: String,
    val hour: Int? = null,
    val minute: Int? = null,
    val status: TaskStatus = TaskStatus.PENDING,
    val createdAt: LocalDateTime = AppClock.provider.nowLocalDateTime(),
    val listId: Long? = null,
    @ColumnInfo(defaultValue = "'NONE'")
    val priority: TaskPriority = TaskPriority.NONE,
    val startDayKey: String? = null,
    val startHour: Int? = null,
    val startMinute: Int? = null,
    @ColumnInfo(defaultValue = "''")
    val tags: String = "",
    @ColumnInfo(defaultValue = "0")
    val archived: Boolean = false,
    val completedAtEpochMillis: Long? = null,
    val skippedAtEpochMillis: Long? = null,
    val reminderHour: Int? = null,
    val reminderMinute: Int? = null,
    @ColumnInfo(defaultValue = "'NONE'")
    val recurrenceKind: TaskRecurrenceKind = TaskRecurrenceKind.NONE,
    @ColumnInfo(defaultValue = "1")
    val recurrenceIntervalDays: Int = 1,
    @ColumnInfo(defaultValue = "''")
    val recurrenceWeekdays: String = "",
    val recurrenceSeriesId: String? = null,
)

@Entity(tableName = "task_lists")
data class TaskListEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: String = "#8B6CFF",
    val archived: Boolean = false,
    val createdAtEpochMillis: Long = 0L,
)

@Entity(
    tableName = "task_subtasks",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("taskId")],
)
data class TaskSubtaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val title: String,
    val done: Boolean = false,
    val position: Int = 0,
    val createdAtEpochMillis: Long = 0L,
)

@Entity(
    tableName = "task_events",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("taskId")],
)
data class TaskEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val type: TaskEventType,
    val fromDayKey: String? = null,
    val toDayKey: String? = null,
    val occurredAtEpochMillis: Long,
    val timezoneId: String,
)

@Entity(tableName = "day_reviews")
data class DayReviewEntity(
    @PrimaryKey val dayKey: String,
    val mood: Int? = null,
    val completedAt: LocalDateTime? = null,
)

@Entity(tableName = "review_items")
data class ReviewItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dayKey: String,
    val title: String,
    val isCustom: Boolean = false,
    val status: ReviewItemStatus = ReviewItemStatus.PENDING,
    val position: Int = 0,
)

@Entity(tableName = "accountability_contacts")
data class AccountabilityContactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String,
    val message: String,
    val sendDaily: Boolean = false,
    val dailyHour: Int = 20,
    val dailyMinute: Int = 0,
)
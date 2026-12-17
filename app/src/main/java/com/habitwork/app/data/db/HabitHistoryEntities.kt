package com.habitwork.app.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.habitwork.app.domain.habit.CompletionSource
import com.habitwork.app.domain.habit.FreezeReason
import com.habitwork.app.domain.habit.ScheduleKind
import java.time.LocalDate

@Entity(
    tableName = "habit_schedules",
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
data class HabitScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val kind: ScheduleKind,
    val intervalDays: Int = 1,
    val weekdays: String = "",
    val timezoneId: String,
    val effectiveFrom: LocalDate,
    val effectiveUntil: LocalDate? = null,
    val createdAtEpochMillis: Long,
)

@Entity(
    tableName = "habit_completions",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["habitId", "scheduledLocalDate"], unique = true)],
)
data class HabitCompletionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val scheduledLocalDate: LocalDate,
    val completedAtEpochMillis: Long,
    val timezoneId: String,
    val source: CompletionSource = CompletionSource.MANUAL,
    val note: String? = null,
)

@Entity(
    tableName = "habit_relapses",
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
data class HabitRelapseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val occurredAtEpochMillis: Long,
    val localDate: LocalDate,
    val timezoneId: String,
    val note: String? = null,
    val recoveredAtEpochMillis: Long? = null,
)

@Entity(
    tableName = "streak_freezes",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["habitId", "localDate"], unique = true)],
)
data class StreakFreezeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val localDate: LocalDate,
    val reason: FreezeReason = FreezeReason.MANUAL,
    val note: String? = null,
    val createdAtEpochMillis: Long,
)

@Entity(
    tableName = "habit_streak_snapshots",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class HabitStreakSnapshotEntity(
    @PrimaryKey val habitId: Long,
    val currentStreakDays: Int,
    val longestStreakDays: Int,
    val lastComputedForDay: LocalDate,
    val computedAtEpochMillis: Long,
)

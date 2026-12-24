package com.habitwork.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.habitwork.app.domain.focus.FocusPhase
import com.habitwork.app.domain.focus.FocusSessionKind
import com.habitwork.app.domain.focus.FocusSessionStatus

@Entity(
    tableName = "focus_sessions",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["linkedTaskId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["linkedHabitId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("linkedTaskId"), Index("linkedHabitId")],
)
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: FocusSessionKind,
    val status: FocusSessionStatus,
    val focusSeconds: Int,
    val breakSeconds: Int,
    val rounds: Int,
    val currentRound: Int,
    val currentPhase: FocusPhase,
    val elapsedMillis: Long,
    val focusElapsedMillis: Long,
    val phaseElapsedMillis: Long,
    val interruptionCount: Int,
    @ColumnInfo(defaultValue = "0")
    val pausedAfterReboot: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    val promptResolved: Boolean = false,
    val linkedTaskId: Long? = null,
    val linkedHabitId: Long? = null,
    val timezoneId: String,
    val startedAtEpochMillis: Long,
    val lastResumedAtEpochMillis: Long? = null,
    val lastResumedElapsedRealtime: Long? = null,
    val lastBootCount: Int? = null,
    val endedAtEpochMillis: Long? = null,
)

@Entity(tableName = "focus_presets")
data class FocusPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val kind: FocusSessionKind,
    val focusSeconds: Int,
    val breakSeconds: Int,
    val rounds: Int,
    val createdAtEpochMillis: Long = 0L,
)

package com.habitwork.app.domain.habit

import java.time.LocalDate

/** Source of a completion row. Phase 02 writes only [MANUAL]. */
enum class CompletionSource { MANUAL, IMPORTED, SYSTEM }

/** Reason for a streak freeze. */
enum class FreezeReason { MANUAL, ILLNESS, TRAVEL, REST, OTHER }

/** Schedule for a habit with the timezone that gives its dates local meaning. */
data class HabitSchedule(
    val id: Long = 0,
    val habitId: Long,
    val rule: ScheduleRule,
    val timezoneId: String,
) {
    init {
        require(habitId > 0) { "habitId must be positive" }
        require(timezoneId.isNotBlank()) { "timezoneId must not be blank" }
    }
}

/** Routine habit completion for one scheduled local date. */
data class HabitCompletion(
    val id: Long = 0,
    val habitId: Long,
    val scheduledLocalDate: LocalDate,
    val completedAtEpochMillis: Long,
    val timezoneId: String,
    val source: CompletionSource = CompletionSource.MANUAL,
    val note: String? = null,
) {
    init {
        require(habitId > 0) { "habitId must be positive" }
        require(timezoneId.isNotBlank()) { "timezoneId must not be blank" }
    }
}

/** Relapse record for an abstinence habit. */
data class HabitRelapse(
    val id: Long = 0,
    val habitId: Long,
    val occurredAtEpochMillis: Long,
    val localDate: LocalDate,
    val timezoneId: String,
    val note: String? = null,
    val recoveredAtEpochMillis: Long? = null,
) {
    init {
        require(habitId > 0) { "habitId must be positive" }
        require(timezoneId.isNotBlank()) { "timezoneId must not be blank" }
    }
}

/** One frozen scheduled day that protects a streak but is not a completion. */
data class StreakFreeze(
    val id: Long = 0,
    val habitId: Long,
    val localDate: LocalDate,
    val reason: FreezeReason = FreezeReason.MANUAL,
    val note: String? = null,
    val createdAtEpochMillis: Long,
) {
    init {
        require(habitId > 0) { "habitId must be positive" }
    }
}

/** Cached streak projection. Completion history remains the source of truth. */
data class HabitStreakSnapshot(
    val habitId: Long,
    val currentStreakDays: Int,
    val longestStreakDays: Int,
    val lastComputedForDay: LocalDate,
    val computedAtEpochMillis: Long,
) {
    init {
        require(habitId > 0) { "habitId must be positive" }
        require(currentStreakDays >= 0) { "current streak must not be negative" }
        require(longestStreakDays >= 0) { "longest streak must not be negative" }
    }
}

package com.habitwork.app.domain.analytics

import java.time.LocalDate

data class TaskThroughputInput(
    val createdOn: LocalDate,
    val completedOn: LocalDate?,
    val skippedOn: LocalDate?,
    val isDone: Boolean,
)

data class TaskThroughput(
    val completedInRange: Int = 0,
    val completedPerWeek: Double = 0.0,
    val undatedCompletedCount: Int = 0,
    val createdInRange: Int = 0,
    val skippedInRange: Int = 0,
    val dailyCompleted: List<DailyCount> = emptyList(),
    val rangeDays: Int = 0,
) {
    val hasThroughputData: Boolean
        get() = completedInRange > 0 || createdInRange > 0 ||
            skippedInRange > 0 || undatedCompletedCount > 0
}

/**
 * Task throughput formula.
 *
 * Completed throughput counts tasks with a completion date inside the range.
 * Completed tasks without a completion date (legacy rows) are counted in
 * [TaskThroughput.undatedCompletedCount] and never placed on a guessed day.
 * Per-week value is completed in range times 7 divided by range days.
 */
object TaskThroughputCalculator {

    fun calculate(tasks: List<TaskThroughputInput>, range: AnalyticsRange): TaskThroughput {
        val counts = range.dates().associateWith { 0 }.toMutableMap()
        var completed = 0
        var created = 0
        var skipped = 0
        var undated = 0

        for (task in tasks) {
            if (range.contains(task.createdOn)) created++
            val completedOn = task.completedOn
            if (completedOn != null) {
                if (range.contains(completedOn)) {
                    completed++
                    counts[completedOn] = (counts[completedOn] ?: 0) + 1
                }
            } else if (task.isDone) {
                undated++
            }
            val skippedOn = task.skippedOn
            if (skippedOn != null && range.contains(skippedOn)) skipped++
        }

        return TaskThroughput(
            completedInRange = completed,
            completedPerWeek = completed * 7.0 / range.dayCount,
            undatedCompletedCount = undated,
            createdInRange = created,
            skippedInRange = skipped,
            dailyCompleted = counts.entries
                .sortedBy { it.key }
                .map { DailyCount(date = it.key, count = it.value) },
            rangeDays = range.dayCount,
        )
    }
}

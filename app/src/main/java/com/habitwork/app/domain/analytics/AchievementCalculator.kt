package com.habitwork.app.domain.analytics

enum class AchievementCategory { HABITS, TASKS, FOCUS, REFLECTION, JOURNAL }

/** Real counts from local history. No dates or guessed values. */
data class AchievementFacts(
    val habitCheckIns: Int = 0,
    val bestStreakDays: Int = 0,
    val completedTasks: Int = 0,
    val completedFocusSessions: Int = 0,
    val focusMinutes: Long = 0L,
    val completedReviews: Int = 0,
    val journalEntries: Int = 0,
)

data class Achievement(
    val id: String,
    val title: String,
    val description: String,
    val category: AchievementCategory,
    val current: Int,
    val target: Int,
    val unit: String,
    val evidence: String,
) {
    val achieved: Boolean
        get() = current >= target

    val progress: Float
        get() = if (target <= 0) 0f else (current.toFloat() / target).coerceIn(0f, 1f)

    val progressLabel: String
        get() = "${current.coerceAtMost(target)}/$target $unit"
}

/**
 * Rule-based achievements computed from real history on every read.
 *
 * No unlock table and no unlock dates exist. An achievement is achieved only
 * when the current real count reaches its target.
 */
object AchievementCalculator {
    const val TOTAL_COUNT = 14

    fun evaluate(facts: AchievementFacts): List<Achievement> {
        val focusMinutes = facts.focusMinutes.coerceAtLeast(0L)
            .coerceAtMost(Int.MAX_VALUE.toLong())
            .toInt()
        return listOf(
            make(
                id = "habit_first_checkin",
                title = "First check-in",
                description = "Check in one routine habit day.",
                category = AchievementCategory.HABITS,
                current = facts.habitCheckIns,
                target = 1,
                unit = "check-ins",
                evidence = "Habit check-ins on record: ${facts.habitCheckIns.coerceAtLeast(0)}",
            ),
            make(
                id = "streak_7",
                title = "One week strong",
                description = "Reach a 7 day best streak on any habit.",
                category = AchievementCategory.HABITS,
                current = facts.bestStreakDays,
                target = 7,
                unit = "days",
                evidence = "Best streak on record: ${facts.bestStreakDays.coerceAtLeast(0)} days",
            ),
            make(
                id = "streak_30",
                title = "Month of momentum",
                description = "Reach a 30 day best streak on any habit.",
                category = AchievementCategory.HABITS,
                current = facts.bestStreakDays,
                target = 30,
                unit = "days",
                evidence = "Best streak on record: ${facts.bestStreakDays.coerceAtLeast(0)} days",
            ),
            make(
                id = "streak_100",
                title = "Century club",
                description = "Reach a 100 day best streak on any habit.",
                category = AchievementCategory.HABITS,
                current = facts.bestStreakDays,
                target = 100,
                unit = "days",
                evidence = "Best streak on record: ${facts.bestStreakDays.coerceAtLeast(0)} days",
            ),
            make(
                id = "task_first",
                title = "First task done",
                description = "Complete one task.",
                category = AchievementCategory.TASKS,
                current = facts.completedTasks,
                target = 1,
                unit = "tasks",
                evidence = "Completed tasks on record: ${facts.completedTasks.coerceAtLeast(0)}",
            ),
            make(
                id = "task_25",
                title = "Task finisher",
                description = "Complete 25 tasks.",
                category = AchievementCategory.TASKS,
                current = facts.completedTasks,
                target = 25,
                unit = "tasks",
                evidence = "Completed tasks on record: ${facts.completedTasks.coerceAtLeast(0)}",
            ),
            make(
                id = "task_100",
                title = "Task master",
                description = "Complete 100 tasks.",
                category = AchievementCategory.TASKS,
                current = facts.completedTasks,
                target = 100,
                unit = "tasks",
                evidence = "Completed tasks on record: ${facts.completedTasks.coerceAtLeast(0)}",
            ),
            make(
                id = "focus_first",
                title = "First focus session",
                description = "Complete one focus session.",
                category = AchievementCategory.FOCUS,
                current = facts.completedFocusSessions,
                target = 1,
                unit = "sessions",
                evidence = "Completed focus sessions on record: ${facts.completedFocusSessions.coerceAtLeast(0)}",
            ),
            make(
                id = "focus_5_hours",
                title = "Five hours focused",
                description = "Complete 300 focus minutes in total.",
                category = AchievementCategory.FOCUS,
                current = focusMinutes,
                target = 300,
                unit = "minutes",
                evidence = "Completed focus minutes on record: $focusMinutes",
            ),
            make(
                id = "focus_10_hours",
                title = "Ten hours focused",
                description = "Complete 600 focus minutes in total.",
                category = AchievementCategory.FOCUS,
                current = focusMinutes,
                target = 600,
                unit = "minutes",
                evidence = "Completed focus minutes on record: $focusMinutes",
            ),
            make(
                id = "review_first",
                title = "First reflection",
                description = "Complete one day review.",
                category = AchievementCategory.REFLECTION,
                current = facts.completedReviews,
                target = 1,
                unit = "reviews",
                evidence = "Completed day reviews on record: ${facts.completedReviews.coerceAtLeast(0)}",
            ),
            make(
                id = "review_7",
                title = "Week of reflection",
                description = "Complete 7 day reviews.",
                category = AchievementCategory.REFLECTION,
                current = facts.completedReviews,
                target = 7,
                unit = "reviews",
                evidence = "Completed day reviews on record: ${facts.completedReviews.coerceAtLeast(0)}",
            ),
            make(
                id = "journal_first",
                title = "First journal entry",
                description = "Write one journal entry.",
                category = AchievementCategory.JOURNAL,
                current = facts.journalEntries,
                target = 1,
                unit = "entries",
                evidence = "Journal entries on record: ${facts.journalEntries.coerceAtLeast(0)}",
            ),
            make(
                id = "journal_10",
                title = "Regular journal",
                description = "Write 10 journal entries.",
                category = AchievementCategory.JOURNAL,
                current = facts.journalEntries,
                target = 10,
                unit = "entries",
                evidence = "Journal entries on record: ${facts.journalEntries.coerceAtLeast(0)}",
            ),
        )
    }

    private fun make(
        id: String,
        title: String,
        description: String,
        category: AchievementCategory,
        current: Int,
        target: Int,
        unit: String,
        evidence: String,
    ): Achievement = Achievement(
        id = id,
        title = title,
        description = description,
        category = category,
        current = current.coerceAtLeast(0),
        target = target,
        unit = unit,
        evidence = evidence,
    )
}

package com.habitwork.app.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase

/** Creates a populated version 2 database for the 2 to 3 migration tests. */
object V2DatabaseFixture {
    fun createPopulated(context: Context, dbName: String) {
        V1DatabaseFixture.createPopulated(context, dbName)
        val file = context.getDatabasePath(dbName)
        val db = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE)
        try {
            V2_TABLES.forEach { db.execSQL(it) }
            db.execSQL(
                "INSERT INTO habits (id, name, kind, state, streakStartEpochMillis, " +
                    "currentStreakMillis, longestStreakMillis, relapseCount, alarmHour, " +
                    "alarmMinute, createdAt) VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                arrayOf(
                    3L, "Stretch", "ROUTINE", "ACTIVE",
                    1780000000000L, 1780000000000L, 0L, 0,
                    6, 45, 1780000500L
                )
            )
            db.execSQL(
                "INSERT INTO habit_schedules (id, habitId, kind, intervalDays, weekdays, " +
                    "timezoneId, effectiveFrom, effectiveUntil, createdAtEpochMillis) " +
                    "VALUES (?,?,?,?,?,?,?,?,?)",
                arrayOf(1L, 1L, "DAILY", 1, "", "UTC", "2026-05-10", null, 1_780_000_000_000L)
            )
            db.execSQL(
                "INSERT INTO habit_schedules (id, habitId, kind, intervalDays, weekdays, " +
                    "timezoneId, effectiveFrom, effectiveUntil, createdAtEpochMillis) " +
                    "VALUES (?,?,?,?,?,?,?,?,?)",
                arrayOf(2L, 2L, "WEEKDAYS", 1, "1,3", "Europe/Berlin", "2026-05-11", "2026-12-31", 1_780_000_100_000L)
            )
            db.execSQL(
                "INSERT INTO habit_completions (id, habitId, scheduledLocalDate, " +
                    "completedAtEpochMillis, timezoneId, source, note) VALUES (?,?,?,?,?,?,?)",
                arrayOf(1L, 1L, "2026-05-10", 1_780_000_200_000L, "UTC", "MANUAL", "done")
            )
            db.execSQL(
                "INSERT INTO habit_relapses (id, habitId, occurredAtEpochMillis, localDate, " +
                    "timezoneId, note, recoveredAtEpochMillis) VALUES (?,?,?,?,?,?,?)",
                arrayOf(1L, 2L, 1_780_000_300_000L, "2026-05-10", "Europe/Berlin", "evening", null)
            )
            db.execSQL(
                "INSERT INTO streak_freezes (id, habitId, localDate, reason, note, " +
                    "createdAtEpochMillis) VALUES (?,?,?,?,?,?)",
                arrayOf(1L, 1L, "2026-05-09", "TRAVEL", "trip", 1_780_000_400_000L)
            )
            db.execSQL(
                "INSERT INTO habit_streak_snapshots (habitId, currentStreakDays, " +
                    "longestStreakDays, lastComputedForDay, computedAtEpochMillis) " +
                    "VALUES (?,?,?,?,?)",
                arrayOf(1L, 4, 9, "2026-05-10", 1_780_000_500_000L)
            )
            db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.version = 2
        } finally {
            db.close()
        }
    }

    private val V2_TABLES = listOf(
        "CREATE TABLE IF NOT EXISTS `habit_schedules` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `habitId` INTEGER NOT NULL, `kind` TEXT NOT NULL, `intervalDays` INTEGER NOT NULL, `weekdays` TEXT NOT NULL, `timezoneId` TEXT NOT NULL, `effectiveFrom` TEXT NOT NULL, `effectiveUntil` TEXT, `createdAtEpochMillis` INTEGER NOT NULL, FOREIGN KEY(`habitId`) REFERENCES `habits`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_habit_schedules_habitId` ON `habit_schedules` (`habitId`)",
        "CREATE TABLE IF NOT EXISTS `habit_completions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `habitId` INTEGER NOT NULL, `scheduledLocalDate` TEXT NOT NULL, `completedAtEpochMillis` INTEGER NOT NULL, `timezoneId` TEXT NOT NULL, `source` TEXT NOT NULL, `note` TEXT, FOREIGN KEY(`habitId`) REFERENCES `habits`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_habit_completions_habitId_scheduledLocalDate` ON `habit_completions` (`habitId`, `scheduledLocalDate`)",
        "CREATE TABLE IF NOT EXISTS `habit_relapses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `habitId` INTEGER NOT NULL, `occurredAtEpochMillis` INTEGER NOT NULL, `localDate` TEXT NOT NULL, `timezoneId` TEXT NOT NULL, `note` TEXT, `recoveredAtEpochMillis` INTEGER, FOREIGN KEY(`habitId`) REFERENCES `habits`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_habit_relapses_habitId` ON `habit_relapses` (`habitId`)",
        "CREATE TABLE IF NOT EXISTS `streak_freezes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `habitId` INTEGER NOT NULL, `localDate` TEXT NOT NULL, `reason` TEXT NOT NULL, `note` TEXT, `createdAtEpochMillis` INTEGER NOT NULL, FOREIGN KEY(`habitId`) REFERENCES `habits`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_streak_freezes_habitId_localDate` ON `streak_freezes` (`habitId`, `localDate`)",
        "CREATE TABLE IF NOT EXISTS `habit_streak_snapshots` (`habitId` INTEGER NOT NULL, `currentStreakDays` INTEGER NOT NULL, `longestStreakDays` INTEGER NOT NULL, `lastComputedForDay` TEXT NOT NULL, `computedAtEpochMillis` INTEGER NOT NULL, PRIMARY KEY(`habitId`), FOREIGN KEY(`habitId`) REFERENCES `habits`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
    )
}

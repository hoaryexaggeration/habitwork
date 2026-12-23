package com.habitwork.app.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase

/** Creates a populated version 6 database for the 6 to 7 migration test. */
object V6DatabaseFixture {
    fun createPopulated(context: Context, dbName: String) {
        V5DatabaseFixture.createPopulated(context, dbName)
        val file = context.getDatabasePath(dbName)
        val db = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE)
        try {
            db.execSQL(FOCUS_TABLE)
            db.execSQL(FOCUS_TASK_INDEX)
            db.execSQL(FOCUS_HABIT_INDEX)
            db.execSQL(
                "INSERT INTO focus_sessions " +
                    "(kind, status, focusSeconds, breakSeconds, rounds, currentRound, currentPhase, " +
                    "elapsedMillis, focusElapsedMillis, phaseElapsedMillis, interruptionCount, " +
                    "pausedAfterReboot, promptResolved, linkedTaskId, linkedHabitId, timezoneId, " +
                    "startedAtEpochMillis, lastResumedAtEpochMillis, lastResumedElapsedRealtime, " +
                    "lastBootCount, endedAtEpochMillis) " +
                    "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                arrayOf(
                    "COUNTDOWN", "COMPLETED", 300, 0, 1, 1, "FOCUS",
                    300000, 300000, 300000, 0,
                    0, 1, 1L, null, "UTC",
                    4000L, null, null, null, 304000L,
                )
            )
            db.version = 6
        } finally {
            db.close()
        }
    }

    private const val FOCUS_TABLE =
        "CREATE TABLE IF NOT EXISTS `focus_sessions` (" +
            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`kind` TEXT NOT NULL, " +
            "`status` TEXT NOT NULL, " +
            "`focusSeconds` INTEGER NOT NULL, " +
            "`breakSeconds` INTEGER NOT NULL, " +
            "`rounds` INTEGER NOT NULL, " +
            "`currentRound` INTEGER NOT NULL, " +
            "`currentPhase` TEXT NOT NULL, " +
            "`elapsedMillis` INTEGER NOT NULL, " +
            "`focusElapsedMillis` INTEGER NOT NULL, " +
            "`phaseElapsedMillis` INTEGER NOT NULL, " +
            "`interruptionCount` INTEGER NOT NULL, " +
            "`pausedAfterReboot` INTEGER NOT NULL DEFAULT 0, " +
            "`promptResolved` INTEGER NOT NULL DEFAULT 0, " +
            "`linkedTaskId` INTEGER, " +
            "`linkedHabitId` INTEGER, " +
            "`timezoneId` TEXT NOT NULL, " +
            "`startedAtEpochMillis` INTEGER NOT NULL, " +
            "`lastResumedAtEpochMillis` INTEGER, " +
            "`lastResumedElapsedRealtime` INTEGER, " +
            "`lastBootCount` INTEGER, " +
            "`endedAtEpochMillis` INTEGER, " +
            "FOREIGN KEY(`linkedTaskId`) REFERENCES `tasks`(`id`) " +
            "ON UPDATE NO ACTION ON DELETE SET NULL , " +
            "FOREIGN KEY(`linkedHabitId`) REFERENCES `habits`(`id`) " +
            "ON UPDATE NO ACTION ON DELETE SET NULL )"

    private const val FOCUS_TASK_INDEX =
        "CREATE INDEX IF NOT EXISTS `index_focus_sessions_linkedTaskId` " +
            "ON `focus_sessions` (`linkedTaskId`)"

    private const val FOCUS_HABIT_INDEX =
        "CREATE INDEX IF NOT EXISTS `index_focus_sessions_linkedHabitId` " +
            "ON `focus_sessions` (`linkedHabitId`)"
}

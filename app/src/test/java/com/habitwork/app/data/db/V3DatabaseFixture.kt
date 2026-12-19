package com.habitwork.app.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase

/** Creates a populated version 3 database for the 3 to 4 migration tests. */
object V3DatabaseFixture {
    fun createPopulated(context: Context, dbName: String) {
        V2DatabaseFixture.createPopulated(context, dbName)
        val file = context.getDatabasePath(dbName)
        val db = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE)
        try {
            V3_TABLES.forEach { db.execSQL(it) }
            db.execSQL(
                "INSERT INTO habit_reminders (id, habitId, hour, minute, weekdays, type, " +
                    "enabled, snoozeMinutes, soundUri, vibration, createdAtEpochMillis) " +
                    "VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                arrayOf(1L, 1L, 8, 30, "", "URGENT", 1, 10, null, "SHORT", 1_780_000_600_000L)
            )
            db.execSQL(
                "INSERT INTO habit_reminders (id, habitId, hour, minute, weekdays, type, " +
                    "enabled, snoozeMinutes, soundUri, vibration, createdAtEpochMillis) " +
                    "VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                arrayOf(2L, 3L, 6, 45, "1,3", "INFORMATIONAL", 1, 5, null, "LONG", 1_780_000_700_000L)
            )
            db.execSQL(
                "INSERT INTO reminder_state (reminderId, snoozeUntilEpochMillis, lastTriggeredAtEpochMillis) " +
                    "VALUES (?,?,?)",
                arrayOf(1L, 1_780_000_800_000L, 1_780_000_500_000L)
            )
            db.version = 3
        } finally {
            db.close()
        }
    }

    private val V3_TABLES = listOf(
        "CREATE TABLE IF NOT EXISTS `habit_reminders` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `habitId` INTEGER NOT NULL, `hour` INTEGER NOT NULL, `minute` INTEGER NOT NULL, `weekdays` TEXT NOT NULL, `type` TEXT NOT NULL, `enabled` INTEGER NOT NULL, `snoozeMinutes` INTEGER NOT NULL, `soundUri` TEXT, `vibration` TEXT NOT NULL, `createdAtEpochMillis` INTEGER NOT NULL, FOREIGN KEY(`habitId`) REFERENCES `habits`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_habit_reminders_habitId` ON `habit_reminders` (`habitId`)",
        "CREATE TABLE IF NOT EXISTS `reminder_state` (`reminderId` INTEGER NOT NULL, `snoozeUntilEpochMillis` INTEGER, `lastTriggeredAtEpochMillis` INTEGER, PRIMARY KEY(`reminderId`), FOREIGN KEY(`reminderId`) REFERENCES `habit_reminders`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
    )
}

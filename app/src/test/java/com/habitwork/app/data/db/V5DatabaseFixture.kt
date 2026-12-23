package com.habitwork.app.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase

/** Creates a populated version 5 database for the 5 to 6 migration tests. */
object V5DatabaseFixture {
    fun createPopulated(context: Context, dbName: String) {
        V4DatabaseFixture.createPopulated(context, dbName)
        val file = context.getDatabasePath(dbName)
        val db = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE)
        try {
            db.execSQL(CALENDAR_TABLE)
            db.execSQL(CALENDAR_INDEX)
            db.execSQL(
                "INSERT INTO calendar_events " +
                    "(title, notes, location, eventType, startDayKey, startHour, startMinute, " +
                    "endDayKey, endHour, endMinute, allDay, timezoneId, taskId, recurrenceKind, " +
                    "recurrenceIntervalDays, recurrenceWeekdays, recurrenceUntilDayKey, " +
                    "recurrenceSeriesId, reminderMinutesBefore, createdAtEpochMillis, updatedAtEpochMillis) " +
                    "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                arrayOf(
                    "Planning", "", "", "EVENT", "2026-05-11", 9, 0,
                    "2026-05-11", 10, 0, 0, "UTC", 1L, "NONE",
                    1, "", null, null, null, 1000L, 2000L,
                )
            )
            db.version = 5
        } finally {
            db.close()
        }
    }

    private const val CALENDAR_TABLE =
        "CREATE TABLE IF NOT EXISTS `calendar_events` (" +
            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`title` TEXT NOT NULL, " +
            "`notes` TEXT NOT NULL, " +
            "`location` TEXT NOT NULL, " +
            "`eventType` TEXT NOT NULL, " +
            "`startDayKey` TEXT NOT NULL, " +
            "`startHour` INTEGER, " +
            "`startMinute` INTEGER, " +
            "`endDayKey` TEXT NOT NULL, " +
            "`endHour` INTEGER, " +
            "`endMinute` INTEGER, " +
            "`allDay` INTEGER NOT NULL, " +
            "`timezoneId` TEXT NOT NULL, " +
            "`taskId` INTEGER, " +
            "`recurrenceKind` TEXT NOT NULL, " +
            "`recurrenceIntervalDays` INTEGER NOT NULL, " +
            "`recurrenceWeekdays` TEXT NOT NULL, " +
            "`recurrenceUntilDayKey` TEXT, " +
            "`recurrenceSeriesId` TEXT, " +
            "`reminderMinutesBefore` INTEGER, " +
            "`createdAtEpochMillis` INTEGER NOT NULL, " +
            "`updatedAtEpochMillis` INTEGER NOT NULL, " +
            "FOREIGN KEY(`taskId`) REFERENCES `tasks`(`id`) " +
            "ON UPDATE NO ACTION ON DELETE SET NULL )"

    private const val CALENDAR_INDEX =
        "CREATE INDEX IF NOT EXISTS `index_calendar_events_taskId` " +
            "ON `calendar_events` (`taskId`)"
}

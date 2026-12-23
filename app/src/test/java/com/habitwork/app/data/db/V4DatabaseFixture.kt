package com.habitwork.app.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase

/** Creates a populated version 4 database for the 4 to 5 migration tests. */
object V4DatabaseFixture {
    fun createPopulated(context: Context, dbName: String) {
        V3DatabaseFixture.createPopulated(context, dbName)
        val file = context.getDatabasePath(dbName)
        val db = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE)
        try {
            V4_TABLES.forEach { db.execSQL(it) }
            TASK_COLUMNS.forEach { db.execSQL(it) }
            db.execSQL(
                "INSERT INTO task_lists (id, name, colorHex, archived, createdAtEpochMillis) " +
                    "VALUES (?,?,?,?,?)",
                arrayOf(1L, "Work", "#123456", 0, 111L)
            )
            db.execSQL(
                "UPDATE tasks SET listId = ?, priority = ?, tags = ? WHERE id = ?",
                arrayOf(1L, "HIGH", "legacy", 1L)
            )
            db.execSQL(
                "INSERT INTO task_subtasks (id, taskId, title, done, position, createdAtEpochMillis) " +
                    "VALUES (?,?,?,?,?,?)",
                arrayOf(1L, 1L, "Draft", 1, 0, 222L)
            )
            db.execSQL(
                "INSERT INTO task_events (id, taskId, type, fromDayKey, toDayKey, " +
                    "occurredAtEpochMillis, timezoneId) VALUES (?,?,?,?,?,?,?)",
                arrayOf(1L, 1L, "COMPLETED", "2026-05-10", null, 333L, "UTC")
            )
            db.version = 4
        } finally {
            db.close()
        }
    }

    private val V4_TABLES = listOf(
        "CREATE TABLE IF NOT EXISTS `task_lists` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `colorHex` TEXT NOT NULL, `archived` INTEGER NOT NULL, `createdAtEpochMillis` INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS `task_subtasks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `taskId` INTEGER NOT NULL, `title` TEXT NOT NULL, `done` INTEGER NOT NULL, `position` INTEGER NOT NULL, `createdAtEpochMillis` INTEGER NOT NULL, FOREIGN KEY(`taskId`) REFERENCES `tasks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_task_subtasks_taskId` ON `task_subtasks` (`taskId`)",
        "CREATE TABLE IF NOT EXISTS `task_events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `taskId` INTEGER NOT NULL, `type` TEXT NOT NULL, `fromDayKey` TEXT, `toDayKey` TEXT, `occurredAtEpochMillis` INTEGER NOT NULL, `timezoneId` TEXT NOT NULL, FOREIGN KEY(`taskId`) REFERENCES `tasks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_task_events_taskId` ON `task_events` (`taskId`)"
    )

    private val TASK_COLUMNS = listOf(
        "ALTER TABLE `tasks` ADD COLUMN `listId` INTEGER",
        "ALTER TABLE `tasks` ADD COLUMN `priority` TEXT NOT NULL DEFAULT 'NONE'",
        "ALTER TABLE `tasks` ADD COLUMN `startDayKey` TEXT",
        "ALTER TABLE `tasks` ADD COLUMN `startHour` INTEGER",
        "ALTER TABLE `tasks` ADD COLUMN `startMinute` INTEGER",
        "ALTER TABLE `tasks` ADD COLUMN `tags` TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE `tasks` ADD COLUMN `archived` INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE `tasks` ADD COLUMN `completedAtEpochMillis` INTEGER",
        "ALTER TABLE `tasks` ADD COLUMN `skippedAtEpochMillis` INTEGER",
        "ALTER TABLE `tasks` ADD COLUMN `reminderHour` INTEGER",
        "ALTER TABLE `tasks` ADD COLUMN `reminderMinute` INTEGER",
        "ALTER TABLE `tasks` ADD COLUMN `recurrenceKind` TEXT NOT NULL DEFAULT 'NONE'",
        "ALTER TABLE `tasks` ADD COLUMN `recurrenceIntervalDays` INTEGER NOT NULL DEFAULT 1",
        "ALTER TABLE `tasks` ADD COLUMN `recurrenceWeekdays` TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE `tasks` ADD COLUMN `recurrenceSeriesId` TEXT"
    )
}

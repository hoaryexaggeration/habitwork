package com.habitwork.app.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase

/**
 * Creates a real populated version 1 database file using the exact v1 DDL
 * from app/schemas/.../1.json. Shared by baseline and migration tests.
 */
object V1DatabaseFixture {
    fun createPopulated(context: Context, dbName: String) {
        val file = context.getDatabasePath(dbName)
        file.parentFile?.mkdirs()
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            V1_DDL.forEach { db.execSQL(it) }

            db.execSQL(
                "INSERT INTO habits (id, name, kind, state, streakStartEpochMillis, " +
                    "currentStreakMillis, longestStreakMillis, relapseCount, alarmHour, " +
                    "alarmMinute, createdAt) VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                arrayOf(
                    1L, "No sugar", "ABSTINENCE", "ACTIVE",
                    1780000000000L, 1780000100000L, 1790000000000L, 2,
                    8, 30, 1780000200L
                )
            )
            db.execSQL(
                "INSERT INTO habits (id, name, kind, state, streakStartEpochMillis, " +
                    "currentStreakMillis, longestStreakMillis, relapseCount, alarmHour, " +
                    "alarmMinute, createdAt) VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                arrayOf(
                    2L, "Read daily", "ROUTINE", "RELAPSED",
                    1770000000000L, 0L, 0L, 1,
                    null, null, 1770000300L
                )
            )

            db.execSQL(
                "INSERT INTO habit_recurrences (id, habitId, triggerType, hourOfDay, minute, " +
                    "dayOfWeek) VALUES (?,?,?,?,?,?)",
                arrayOf(1L, 1L, "HABIT", 8, 30, null)
            )
            db.execSQL(
                "INSERT INTO habit_recurrences (id, habitId, triggerType, hourOfDay, minute, " +
                    "dayOfWeek) VALUES (?,?,?,?,?,?)",
                arrayOf(2L, 2L, "HABIT", 20, 0, 3)
            )

            db.execSQL(
                "INSERT INTO tasks (id, title, notes, dayKey, hour, minute, status, createdAt) " +
                    "VALUES (?,?,?,?,?,?,?,?)",
                arrayOf(1L, "Walk", "20 minutes", "2026-05-10", 9, 0, "PENDING", 1780001000L)
            )
            db.execSQL(
                "INSERT INTO tasks (id, title, notes, dayKey, hour, minute, status, createdAt) " +
                    "VALUES (?,?,?,?,?,?,?,?)",
                arrayOf(2L, "Read", "", "2026-05-10", null, null, "DONE", 1780001100L)
            )
            db.execSQL(
                "INSERT INTO tasks (id, title, notes, dayKey, hour, minute, status, createdAt) " +
                    "VALUES (?,?,?,?,?,?,?,?)",
                arrayOf(3L, "Skipped task", "note", "2026-05-09", 18, 15, "SKIPPED", 1780001200L)
            )

            db.execSQL(
                "INSERT INTO day_reviews (dayKey, mood, completedAt) VALUES (?,?,?)",
                arrayOf("2026-05-10", 4, 1780002000L)
            )

            db.execSQL(
                "INSERT INTO review_items (id, dayKey, title, isCustom, status, position) " +
                    "VALUES (?,?,?,?,?,?)",
                arrayOf(1L, "2026-05-10", "Did I stick to my habits?", 0, "DONE", 0)
            )
            db.execSQL(
                "INSERT INTO review_items (id, dayKey, title, isCustom, status, position) " +
                    "VALUES (?,?,?,?,?,?)",
                arrayOf(2L, "2026-05-10", "Custom question", 1, "PENDING", 1)
            )

            db.execSQL(
                "INSERT INTO accountability_contacts (id, name, phone, message, sendDaily, " +
                    "dailyHour, dailyMinute) VALUES (?,?,?,?,?,?,?)",
                arrayOf(1L, "Sam", "+10000000000", "Keep going", 1, 20, 0)
            )

            // Same master table rows that Room writes for a fresh v1 database.
            db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '5ea45ab1edf643826bfff4eb56ae3d5b')")
            db.version = 1
        } finally {
            db.close()
        }
    }

    fun createMinimalV1(context: Context, dbName: String, habitId: Long, createdAtSeconds: Long) {
        val file = context.getDatabasePath(dbName)
        file.parentFile?.mkdirs()
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            V1_DDL.forEach { db.execSQL(it) }
            db.execSQL(
                "INSERT INTO habits (id, name, kind, state, streakStartEpochMillis, " +
                    "currentStreakMillis, longestStreakMillis, relapseCount, alarmHour, " +
                    "alarmMinute, createdAt) VALUES (?,?,?,?,?,?,?,?,?,?,?)",
                arrayOf(
                    habitId, "Timezone habit", "ROUTINE", "ACTIVE",
                    0L, 0L, 0L, 0, null, null, createdAtSeconds
                )
            )
            db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '5ea45ab1edf643826bfff4eb56ae3d5b')")
            db.version = 1
        } finally {
            db.close()
        }
    }

    // Exact v1 DDL from app/schemas/com.habitwork.app.data.db.AppDatabase/1.json.
    val V1_DDL = listOf(
        "CREATE TABLE IF NOT EXISTS `habits` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `kind` TEXT NOT NULL, `state` TEXT NOT NULL, `streakStartEpochMillis` INTEGER NOT NULL, `currentStreakMillis` INTEGER NOT NULL, `longestStreakMillis` INTEGER NOT NULL, `relapseCount` INTEGER NOT NULL, `alarmHour` INTEGER, `alarmMinute` INTEGER, `createdAt` INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS `habit_recurrences` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `habitId` INTEGER NOT NULL, `triggerType` TEXT NOT NULL, `hourOfDay` INTEGER NOT NULL, `minute` INTEGER NOT NULL, `dayOfWeek` INTEGER)",
        "CREATE TABLE IF NOT EXISTS `tasks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `notes` TEXT NOT NULL, `dayKey` TEXT NOT NULL, `hour` INTEGER, `minute` INTEGER, `status` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS `day_reviews` (`dayKey` TEXT NOT NULL, `mood` INTEGER, `completedAt` INTEGER, PRIMARY KEY(`dayKey`))",
        "CREATE TABLE IF NOT EXISTS `review_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `dayKey` TEXT NOT NULL, `title` TEXT NOT NULL, `isCustom` INTEGER NOT NULL, `status` TEXT NOT NULL, `position` INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS `accountability_contacts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `phone` TEXT NOT NULL, `message` TEXT NOT NULL, `sendDaily` INTEGER NOT NULL, `dailyHour` INTEGER NOT NULL, `dailyMinute` INTEGER NOT NULL)"
    )
}

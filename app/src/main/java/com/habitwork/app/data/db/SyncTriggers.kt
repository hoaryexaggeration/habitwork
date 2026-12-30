package com.habitwork.app.data.db

import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * SQLite triggers that fill the durable outbox and tombstones in the same
 * transaction as local writes. Only tables backed up by cloud sync are
 * watched. Accountability contacts, reminder state and sync bookkeeping are
 * not watched.
 */
object SyncTriggers {
    /** Synced table name to its primary key column. */
    val SYNCED_TABLES: List<Pair<String, String>> = listOf(
        "habits" to "id",
        "habit_schedules" to "id",
        "habit_completions" to "id",
        "habit_relapses" to "id",
        "streak_freezes" to "id",
        "habit_streak_snapshots" to "habitId",
        "habit_reminders" to "id",
        "tasks" to "id",
        "task_lists" to "id",
        "task_subtasks" to "id",
        "task_events" to "id",
        "day_reviews" to "dayKey",
        "review_items" to "id",
        "review_templates" to "id",
        "calendar_events" to "id",
        "focus_sessions" to "id",
        "focus_presets" to "id",
        "journal_entries" to "id",
    )

    private const val CAPTURE_ON =
        "COALESCE((SELECT `captureEnabled` FROM `sync_control` WHERE `id` = 1), 0) = 1"

    fun install(db: SupportSQLiteDatabase) {
        db.execSQL(
            "INSERT OR IGNORE INTO `sync_control` (`id`, `captureEnabled`) VALUES (1, 0)"
        )
        for ((table, pk) in SYNCED_TABLES) {
            db.execSQL(insertTrigger(table, pk))
            db.execSQL(updateTrigger(table, pk))
            db.execSQL(deleteTrigger(table, pk))
        }
    }

    private fun insertTrigger(table: String, pk: String): String = """
        CREATE TRIGGER IF NOT EXISTS `sync_outbox_${table}_ai` AFTER INSERT ON `$table`
        BEGIN
            DELETE FROM `sync_tombstones`
            WHERE `tableName` = '$table' AND `rowKey` = CAST(NEW.`$pk` AS TEXT)
              AND $CAPTURE_ON;
            INSERT INTO `sync_outbox` (`eventId`, `tableName`, `rowKey`, `operation`, `occurredAtEpochMillis`)
            SELECT lower(hex(randomblob(16))), '$table', CAST(NEW.`$pk` AS TEXT), 'INSERT',
                   CAST(strftime('%s', 'now') AS INTEGER) * 1000
            WHERE $CAPTURE_ON;
        END
    """.trimIndent()

    private fun updateTrigger(table: String, pk: String): String = """
        CREATE TRIGGER IF NOT EXISTS `sync_outbox_${table}_au` AFTER UPDATE ON `$table`
        BEGIN
            INSERT INTO `sync_outbox` (`eventId`, `tableName`, `rowKey`, `operation`, `occurredAtEpochMillis`)
            SELECT lower(hex(randomblob(16))), '$table', CAST(NEW.`$pk` AS TEXT), 'UPDATE',
                   CAST(strftime('%s', 'now') AS INTEGER) * 1000
            WHERE $CAPTURE_ON;
        END
    """.trimIndent()

    private fun deleteTrigger(table: String, pk: String): String = """
        CREATE TRIGGER IF NOT EXISTS `sync_outbox_${table}_ad` AFTER DELETE ON `$table`
        BEGIN
            INSERT INTO `sync_outbox` (`eventId`, `tableName`, `rowKey`, `operation`, `occurredAtEpochMillis`)
            SELECT lower(hex(randomblob(16))), '$table', CAST(OLD.`$pk` AS TEXT), 'DELETE',
                   CAST(strftime('%s', 'now') AS INTEGER) * 1000
            WHERE $CAPTURE_ON;
            INSERT OR REPLACE INTO `sync_tombstones` (`tableName`, `rowKey`, `deletedAtEpochMillis`)
            SELECT '$table', CAST(OLD.`$pk` AS TEXT), CAST(strftime('%s', 'now') AS INTEGER) * 1000
            WHERE $CAPTURE_ON;
        END
    """.trimIndent()
}

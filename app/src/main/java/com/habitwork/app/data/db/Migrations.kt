package com.habitwork.app.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.habitwork.app.core.time.AppClock
import com.habitwork.app.core.time.TimeProvider
import java.time.Instant

object Migrations {
    /**
     * Version 1 to version 2: add schedule, completion, relapse, freeze and
     * snapshot tables. Existing rows stay unchanged. Each existing habit gets
     * one default DAILY schedule that starts on its local creation date.
     * No historical completion, relapse or freeze rows are created.
     */
    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `habit_schedules` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`habitId` INTEGER NOT NULL, " +
                    "`kind` TEXT NOT NULL, " +
                    "`intervalDays` INTEGER NOT NULL, " +
                    "`weekdays` TEXT NOT NULL, " +
                    "`timezoneId` TEXT NOT NULL, " +
                    "`effectiveFrom` TEXT NOT NULL, " +
                    "`effectiveUntil` TEXT, " +
                    "`createdAtEpochMillis` INTEGER NOT NULL, " +
                    "FOREIGN KEY(`habitId`) REFERENCES `habits`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE CASCADE )"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_habit_schedules_habitId` " +
                    "ON `habit_schedules` (`habitId`)"
            )

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `habit_completions` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`habitId` INTEGER NOT NULL, " +
                    "`scheduledLocalDate` TEXT NOT NULL, " +
                    "`completedAtEpochMillis` INTEGER NOT NULL, " +
                    "`timezoneId` TEXT NOT NULL, " +
                    "`source` TEXT NOT NULL, " +
                    "`note` TEXT, " +
                    "FOREIGN KEY(`habitId`) REFERENCES `habits`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE CASCADE )"
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS " +
                    "`index_habit_completions_habitId_scheduledLocalDate` " +
                    "ON `habit_completions` (`habitId`, `scheduledLocalDate`)"
            )

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `habit_relapses` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`habitId` INTEGER NOT NULL, " +
                    "`occurredAtEpochMillis` INTEGER NOT NULL, " +
                    "`localDate` TEXT NOT NULL, " +
                    "`timezoneId` TEXT NOT NULL, " +
                    "`note` TEXT, " +
                    "`recoveredAtEpochMillis` INTEGER, " +
                    "FOREIGN KEY(`habitId`) REFERENCES `habits`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE CASCADE )"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_habit_relapses_habitId` " +
                    "ON `habit_relapses` (`habitId`)"
            )

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `streak_freezes` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`habitId` INTEGER NOT NULL, " +
                    "`localDate` TEXT NOT NULL, " +
                    "`reason` TEXT NOT NULL, " +
                    "`note` TEXT, " +
                    "`createdAtEpochMillis` INTEGER NOT NULL, " +
                    "FOREIGN KEY(`habitId`) REFERENCES `habits`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE CASCADE )"
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS " +
                    "`index_streak_freezes_habitId_localDate` " +
                    "ON `streak_freezes` (`habitId`, `localDate`)"
            )

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `habit_streak_snapshots` (" +
                    "`habitId` INTEGER NOT NULL, " +
                    "`currentStreakDays` INTEGER NOT NULL, " +
                    "`longestStreakDays` INTEGER NOT NULL, " +
                    "`lastComputedForDay` TEXT NOT NULL, " +
                    "`computedAtEpochMillis` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`habitId`), " +
                    "FOREIGN KEY(`habitId`) REFERENCES `habits`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE CASCADE )"
            )

            val zone = AppClock.provider.zoneId()
            db.query("SELECT `id`, `createdAt` FROM `habits`").use { cursor ->
                while (cursor.moveToNext()) {
                    val habitId = cursor.getLong(0)
                    val createdAtSeconds = cursor.getLong(1)
                    val effectiveFrom = Instant.ofEpochSecond(createdAtSeconds)
                        .atZone(zone)
                        .toLocalDate()
                        .format(TimeProvider.DAY_FORMATTER)
                    val createdAtMillis = createdAtSeconds * 1000L
                    db.execSQL(
                        "INSERT INTO `habit_schedules` " +
                            "(`habitId`, `kind`, `intervalDays`, `weekdays`, `timezoneId`, " +
                            "`effectiveFrom`, `effectiveUntil`, `createdAtEpochMillis`) " +
                            "VALUES (?, 'DAILY', 1, '', ?, ?, NULL, ?)",
                        arrayOf<Any>(habitId, zone.id, effectiveFrom, createdAtMillis)
                    )
                }
            }
        }
    }

    /**
     * Version 2 to version 3: add reminder tables. Each habit with a complete
     * legacy alarm time gets one daily urgent reminder. Old tables stay as is.
     */
    val MIGRATION_2_3: Migration = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `habit_reminders` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`habitId` INTEGER NOT NULL, " +
                    "`hour` INTEGER NOT NULL, " +
                    "`minute` INTEGER NOT NULL, " +
                    "`weekdays` TEXT NOT NULL, " +
                    "`type` TEXT NOT NULL, " +
                    "`enabled` INTEGER NOT NULL, " +
                    "`snoozeMinutes` INTEGER NOT NULL, " +
                    "`soundUri` TEXT, " +
                    "`vibration` TEXT NOT NULL, " +
                    "`createdAtEpochMillis` INTEGER NOT NULL, " +
                    "FOREIGN KEY(`habitId`) REFERENCES `habits`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE CASCADE )"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_habit_reminders_habitId` " +
                    "ON `habit_reminders` (`habitId`)"
            )

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `reminder_state` (" +
                    "`reminderId` INTEGER NOT NULL, " +
                    "`snoozeUntilEpochMillis` INTEGER, " +
                    "`lastTriggeredAtEpochMillis` INTEGER, " +
                    "PRIMARY KEY(`reminderId`), " +
                    "FOREIGN KEY(`reminderId`) REFERENCES `habit_reminders`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE CASCADE )"
            )

            val now = AppClock.provider.nowMillis()
            db.query(
                "SELECT `id`, `alarmHour`, `alarmMinute` FROM `habits` " +
                    "WHERE `alarmHour` IS NOT NULL AND `alarmMinute` IS NOT NULL"
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val habitId = cursor.getLong(0)
                    val hour = cursor.getInt(1)
                    val minute = cursor.getInt(2)
                    if (hour in 0..23 && minute in 0..59) {
                        db.execSQL(
                            "INSERT INTO `habit_reminders` " +
                                "(`habitId`, `hour`, `minute`, `weekdays`, `type`, " +
                                "`enabled`, `snoozeMinutes`, `soundUri`, `vibration`, " +
                                "`createdAtEpochMillis`) " +
                                "VALUES (?, ?, ?, '', 'URGENT', 1, 10, NULL, 'SHORT', ?)",
                            arrayOf<Any>(habitId, hour, minute, now)
                        )
                    }
                }
            }
        }
    }

    /**
     * Version 3 to version 4: add task lists, subtasks, task events and
     * advanced task columns. Existing task rows keep their IDs, statuses and
     * values. New columns use explicit defaults so legacy rows stay readable.
     */
    val MIGRATION_3_4: Migration = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `task_lists` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, " +
                    "`colorHex` TEXT NOT NULL, " +
                    "`archived` INTEGER NOT NULL, " +
                    "`createdAtEpochMillis` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `task_subtasks` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`taskId` INTEGER NOT NULL, " +
                    "`title` TEXT NOT NULL, " +
                    "`done` INTEGER NOT NULL, " +
                    "`position` INTEGER NOT NULL, " +
                    "`createdAtEpochMillis` INTEGER NOT NULL, " +
                    "FOREIGN KEY(`taskId`) REFERENCES `tasks`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE CASCADE )"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_task_subtasks_taskId` " +
                    "ON `task_subtasks` (`taskId`)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `task_events` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`taskId` INTEGER NOT NULL, " +
                    "`type` TEXT NOT NULL, " +
                    "`fromDayKey` TEXT, " +
                    "`toDayKey` TEXT, " +
                    "`occurredAtEpochMillis` INTEGER NOT NULL, " +
                    "`timezoneId` TEXT NOT NULL, " +
                    "FOREIGN KEY(`taskId`) REFERENCES `tasks`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE CASCADE )"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_task_events_taskId` " +
                    "ON `task_events` (`taskId`)"
            )

            db.execSQL("ALTER TABLE `tasks` ADD COLUMN `listId` INTEGER")
            db.execSQL("ALTER TABLE `tasks` ADD COLUMN `priority` TEXT NOT NULL DEFAULT 'NONE'")
            db.execSQL("ALTER TABLE `tasks` ADD COLUMN `startDayKey` TEXT")
            db.execSQL("ALTER TABLE `tasks` ADD COLUMN `startHour` INTEGER")
            db.execSQL("ALTER TABLE `tasks` ADD COLUMN `startMinute` INTEGER")
            db.execSQL("ALTER TABLE `tasks` ADD COLUMN `tags` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `tasks` ADD COLUMN `archived` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `tasks` ADD COLUMN `completedAtEpochMillis` INTEGER")
            db.execSQL("ALTER TABLE `tasks` ADD COLUMN `skippedAtEpochMillis` INTEGER")
            db.execSQL("ALTER TABLE `tasks` ADD COLUMN `reminderHour` INTEGER")
            db.execSQL("ALTER TABLE `tasks` ADD COLUMN `reminderMinute` INTEGER")
            db.execSQL("ALTER TABLE `tasks` ADD COLUMN `recurrenceKind` TEXT NOT NULL DEFAULT 'NONE'")
            db.execSQL("ALTER TABLE `tasks` ADD COLUMN `recurrenceIntervalDays` INTEGER NOT NULL DEFAULT 1")
            db.execSQL("ALTER TABLE `tasks` ADD COLUMN `recurrenceWeekdays` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `tasks` ADD COLUMN `recurrenceSeriesId` TEXT")
        }
    }

    /**
     * Version 4 to version 5: add the calendar_events table and task link
     * index. Old tables and rows stay unchanged. No rows are added.
     */
    val MIGRATION_4_5: Migration = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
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
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_calendar_events_taskId` " +
                    "ON `calendar_events` (`taskId`)"
            )
        }
    }

    /**
     * Version 5 to version 6: add the focus_sessions table and its link
     * indices. Old tables and rows stay unchanged. No rows are added.
     */
    val MIGRATION_5_6: Migration = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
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
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_focus_sessions_linkedTaskId` " +
                    "ON `focus_sessions` (`linkedTaskId`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_focus_sessions_linkedHabitId` " +
                    "ON `focus_sessions` (`linkedHabitId`)"
            )
        }
    }

    /**
     * Version 6 to version 7: add the iconName column to habits. Existing rows
     * keep their id and values; new column defaults to empty string.
     */
    val MIGRATION_6_7: Migration = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `habits` ADD COLUMN `iconName` TEXT NOT NULL DEFAULT ''")
        }
    }

    /**
     * Version 7 to version 8: add private journal entries and editable review
     * templates. Old tables and rows stay unchanged. No rows are added here;
     * default templates are seeded once by the repository.
     */
    val MIGRATION_7_8: Migration = object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `journal_entries` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`dayKey` TEXT NOT NULL, " +
                    "`title` TEXT NOT NULL, " +
                    "`body` TEXT NOT NULL, " +
                    "`createdAtEpochMillis` INTEGER NOT NULL, " +
                    "`updatedAtEpochMillis` INTEGER NOT NULL, " +
                    "`timezoneId` TEXT NOT NULL)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_journal_entries_dayKey` " +
                    "ON `journal_entries` (`dayKey`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_journal_entries_createdAtEpochMillis` " +
                    "ON `journal_entries` (`createdAtEpochMillis`)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `review_templates` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, " +
                    "`prompts` TEXT NOT NULL, " +
                    "`createdAtEpochMillis` INTEGER NOT NULL, " +
                    "`updatedAtEpochMillis` INTEGER NOT NULL)"
            )
        }
    }

    /**
     * Version 8 to version 9: add task link to a habit. Existing task rows
     * keep their values; new column defaults to null.
     */
    val MIGRATION_8_9: Migration = object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `tasks` ADD COLUMN `linkedHabitId` INTEGER")
        }
    }

    /**
     * Version 9 to version 10: remove the unused habit_recurrences table and
     * the legacy alarmHour/alarmMinute columns from habits. The reminder table
     * is the only alarm authority now. Existing rows keep all other values;
     * alarm times already copied into habit_reminders by migration 2 to 3.
     */
    val MIGRATION_9_10: Migration = object : Migration(9, 10) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("DROP TABLE IF EXISTS `habit_recurrences`")

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `habits_new` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, " +
                    "`kind` TEXT NOT NULL, " +
                    "`state` TEXT NOT NULL, " +
                    "`streakStartEpochMillis` INTEGER NOT NULL, " +
                    "`currentStreakMillis` INTEGER NOT NULL, " +
                    "`longestStreakMillis` INTEGER NOT NULL, " +
                    "`relapseCount` INTEGER NOT NULL, " +
                    "`iconName` TEXT NOT NULL DEFAULT '', " +
                    "`createdAt` INTEGER NOT NULL)"
            )
            db.execSQL(
                "INSERT INTO `habits_new` " +
                    "(`id`, `name`, `kind`, `state`, `streakStartEpochMillis`, " +
                    "`currentStreakMillis`, `longestStreakMillis`, `relapseCount`, " +
                    "`iconName`, `createdAt`) " +
                    "SELECT `id`, `name`, `kind`, `state`, `streakStartEpochMillis`, " +
                    "`currentStreakMillis`, `longestStreakMillis`, `relapseCount`, " +
                    "`iconName`, `createdAt` FROM `habits`"
            )
            db.execSQL("DROP TABLE `habits`")
            db.execSQL("ALTER TABLE `habits_new` RENAME TO `habits`")
        }
    }

    /**
     * Version 10 to version 11: add the focus_presets table for custom saved
     * focus presets. Old tables and rows stay unchanged. No rows are added.
     */
    val MIGRATION_10_11: Migration = object : Migration(10, 11) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `focus_presets` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`title` TEXT NOT NULL, " +
                    "`kind` TEXT NOT NULL, " +
                    "`focusSeconds` INTEGER NOT NULL, " +
                    "`breakSeconds` INTEGER NOT NULL, " +
                    "`rounds` INTEGER NOT NULL, " +
                    "`createdAtEpochMillis` INTEGER NOT NULL)"
            )
        }
    }

    /**
     * Version 11 to version 12: add task link to a focus session. Existing task
     * rows keep their values; new column defaults to null.
     */
    val MIGRATION_11_12: Migration = object : Migration(11, 12) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `tasks` ADD COLUMN `linkedFocusSessionId` INTEGER")
        }
    }

    /**
     * Version 12 to version 13: add sync outbox, queue, tombstones and control
     * tables. Existing rows and tables stay unchanged. Triggers fill the outbox
     * only while capture is enabled (sync is ON).
     */
    val MIGRATION_12_13: Migration = object : Migration(12, 13) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `sync_outbox` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`eventId` TEXT NOT NULL, " +
                    "`tableName` TEXT NOT NULL, " +
                    "`rowKey` TEXT NOT NULL, " +
                    "`operation` TEXT NOT NULL, " +
                    "`occurredAtEpochMillis` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_sync_outbox_eventId` " +
                    "ON `sync_outbox` (`eventId`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_sync_outbox_occurredAtEpochMillis` " +
                    "ON `sync_outbox` (`occurredAtEpochMillis`)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `sync_queue` (" +
                    "`id` INTEGER NOT NULL, " +
                    "`userId` TEXT NOT NULL, " +
                    "`idempotencyKey` TEXT NOT NULL, " +
                    "`baseRevision` INTEGER NOT NULL, " +
                    "`payloadSha256` TEXT, " +
                    "`attempts` INTEGER NOT NULL, " +
                    "`nextAttemptAtEpochMillis` INTEGER NOT NULL, " +
                    "`lastError` TEXT, " +
                    "`status` TEXT NOT NULL, " +
                    "`createdAtEpochMillis` INTEGER NOT NULL, " +
                    "`updatedAtEpochMillis` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`id`))"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `sync_tombstones` (" +
                    "`tableName` TEXT NOT NULL, " +
                    "`rowKey` TEXT NOT NULL, " +
                    "`deletedAtEpochMillis` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`tableName`, `rowKey`))"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `sync_control` (" +
                    "`id` INTEGER NOT NULL, " +
                    "`captureEnabled` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`id`))"
            )
            db.execSQL(
                "INSERT OR IGNORE INTO `sync_control` (`id`, `captureEnabled`) VALUES (1, 0)"
            )
            SyncTriggers.install(db)
        }
    }

    /**
     * Version 13 to version 14: add habit archive fields. Existing habits stay
     * active and keep all values; new columns default to not archived.
     */
    val MIGRATION_13_14: Migration = object : Migration(13, 14) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `habits` ADD COLUMN `archived` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `habits` ADD COLUMN `archivedAtEpochMillis` INTEGER")
        }
    }

    val ALL: Array<Migration> = arrayOf(
        MIGRATION_1_2,
        MIGRATION_2_3,
        MIGRATION_3_4,
        MIGRATION_4_5,
        MIGRATION_5_6,
        MIGRATION_6_7,
        MIGRATION_7_8,
        MIGRATION_8_9,
        MIGRATION_9_10,
        MIGRATION_10_11,
        MIGRATION_11_12,
        MIGRATION_12_13,
        MIGRATION_13_14,
    )
}

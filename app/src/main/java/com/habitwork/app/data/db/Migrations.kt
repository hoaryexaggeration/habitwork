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

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
}

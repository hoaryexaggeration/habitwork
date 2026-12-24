package com.habitwork.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        HabitEntity::class,
        TaskEntity::class,
        DayReviewEntity::class,
        ReviewItemEntity::class,
        AccountabilityContactEntity::class,
        HabitScheduleEntity::class,
        HabitCompletionEntity::class,
        HabitRelapseEntity::class,
        StreakFreezeEntity::class,
        HabitStreakSnapshotEntity::class,
        HabitReminderEntity::class,
        ReminderStateEntity::class,
        TaskListEntity::class,
        TaskSubtaskEntity::class,
        TaskEventEntity::class,
        CalendarEventEntity::class,
        FocusSessionEntity::class,
        JournalEntryEntity::class,
        ReviewTemplateEntity::class,
        FocusPresetEntity::class,
    ],
    version = 12,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun habitDao(): HabitDao
    abstract fun taskDao(): TaskDao
    abstract fun reviewDao(): ReviewDao
    abstract fun contactDao(): ContactDao
    abstract fun habitHistoryDao(): HabitHistoryDao
    abstract fun reminderDao(): ReminderDao
    abstract fun calendarDao(): CalendarDao
    abstract fun focusDao(): FocusDao
    abstract fun focusPresetDao(): FocusPresetDao
    abstract fun journalDao(): JournalDao

    companion object {
        const val NAME = "habitwork.db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    NAME
                )
                    .addMigrations(*Migrations.ALL)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

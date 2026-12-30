package com.habitwork.app.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.TestApplication
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
class SyncOutboxTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(AppDatabase.SYNC_CALLBACK)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun captureDisabledWritesNothing() = runBlocking {
        db.habitDao().insert(HabitEntity(name = "Quiet", kind = HabitKind.ROUTINE))
        db.taskDao().insert(TaskEntity(title = "Silent", dayKey = "2026-12-24"))
        assertEquals(0, db.syncDao().outboxCount())
        assertTrue(db.syncDao().tombstones().isEmpty())
    }

    @Test
    fun captureRecordsInsertUpdateDeleteAndMakesTombstone() = runBlocking {
        db.syncDao().upsertControl(SyncControlEntity(captureEnabled = true))
        val habitId = db.habitDao().insert(HabitEntity(name = "Walk", kind = HabitKind.ROUTINE))
        val afterInsert = db.syncDao().outboxBatch(10)
        assertEquals(1, afterInsert.size)
        assertEquals("habits", afterInsert[0].tableName)
        assertEquals(habitId.toString(), afterInsert[0].rowKey)
        assertEquals("INSERT", afterInsert[0].operation)
        assertTrue(db.syncDao().tombstones().isEmpty())

        db.habitDao().update(db.habitDao().byId(habitId)!!.copy(name = "Run"))
        val afterUpdate = db.syncDao().outboxBatch(10)
        assertEquals(2, afterUpdate.size)
        assertEquals("UPDATE", afterUpdate[1].operation)

        db.habitDao().delete(habitId)
        val afterDelete = db.syncDao().outboxBatch(10)
        assertEquals(3, afterDelete.size)
        assertEquals("DELETE", afterDelete[2].operation)
        val tombstones = db.syncDao().tombstones()
        assertEquals(1, tombstones.size)
        assertEquals("habits", tombstones[0].tableName)
        assertEquals(habitId.toString(), tombstones[0].rowKey)
        assertTrue(tombstones[0].deletedAtEpochMillis > 0)
    }

    @Test
    fun reinsertClearsTombstoneAndLocalOnlyTablesAreNotWatched() = runBlocking {
        db.syncDao().upsertControl(SyncControlEntity(captureEnabled = true))
        db.contactDao().insert(AccountabilityContactEntity(name = "Ally", phone = "123", message = "Hi"))
        val anchorHabitId = db.habitDao().insert(HabitEntity(name = "Anchor", kind = HabitKind.ROUTINE))
        val reminderId = db.reminderDao().insert(
            HabitReminderEntity(habitId = anchorHabitId, hour = 8, minute = 0, createdAtEpochMillis = 1L)
        )
        db.reminderDao().upsertState(ReminderStateEntity(reminderId = reminderId))
        // Only the habit and habit reminder are synced; the local Ally and reminder state are not.
        val events = db.syncDao().outboxBatch(10)
        assertEquals(2, events.size)
        assertTrue(events.any { it.tableName == "habit_reminders" })
        assertTrue(events.none { it.tableName == "accountability_contacts" })
        assertTrue(events.none { it.tableName == "reminder_state" })

        db.syncDao().clearOutbox()
        val habitId = db.habitDao().insert(HabitEntity(name = "Walk", kind = HabitKind.ROUTINE))
        db.habitDao().delete(habitId)
        assertEquals(1, db.syncDao().tombstones().size)
        db.habitDao().insert(HabitEntity(id = habitId, name = "Walk again", kind = HabitKind.ROUTINE))
        assertTrue(db.syncDao().tombstones().isEmpty())
    }

    @Test
    fun outboxAndQueueStayDurableAcrossReopen() = runBlocking {
        val dbName = "habitwork-sync-reopen-test.db"
        context.deleteDatabase(dbName)
        val first = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addCallback(AppDatabase.SYNC_CALLBACK)
            .allowMainThreadQueries()
            .build()
        try {
            first.syncDao().upsertControl(SyncControlEntity(captureEnabled = true))
            val id = first.habitDao().insert(HabitEntity(name = "Write", kind = HabitKind.ROUTINE))
            assertEquals(1, first.syncDao().outboxCount())
            first.syncDao().upsertQueue(
                SyncQueueEntity(
                    userId = "user-1",
                    idempotencyKey = "key-1",
                    baseRevision = 2,
                    createdAtEpochMillis = 10L,
                    updatedAtEpochMillis = 10L,
                )
            )
            assertEquals(id.toString(), first.syncDao().outboxBatch(10).single().rowKey)
        } finally {
            first.close()
        }
        val reopened = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addCallback(AppDatabase.SYNC_CALLBACK)
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals(1, reopened.syncDao().outboxCount())
            val queue = reopened.syncDao().queue()
            assertEquals("key-1", queue?.idempotencyKey)
            assertEquals(2, queue?.baseRevision)
            assertTrue(reopened.syncDao().control()!!.captureEnabled)
        } finally {
            reopened.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun drainDeletesOnlyCapturedRange() = runBlocking {
        db.syncDao().upsertControl(SyncControlEntity(captureEnabled = true))
        db.habitDao().insert(HabitEntity(name = "A", kind = HabitKind.ROUTINE))
        db.habitDao().insert(HabitEntity(name = "B", kind = HabitKind.ROUTINE))
        val maxId = db.syncDao().maxOutboxId()!!
        db.habitDao().insert(HabitEntity(name = "C", kind = HabitKind.ROUTINE))
        db.syncDao().deleteOutboxUpTo(maxId)
        val remaining = db.syncDao().outboxBatch(10)
        assertEquals(1, remaining.size)
        assertTrue(remaining.single().id > maxId)
        db.syncDao().clearQueue()
        assertNull(db.syncDao().queue())
        assertFalse(db.syncDao().outboxCount() == 0)
    }
}

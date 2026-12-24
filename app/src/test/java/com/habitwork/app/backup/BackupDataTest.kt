package com.habitwork.app.backup

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.TestApplication
import com.habitwork.app.data.backup.BackupLocalDataSource
import com.habitwork.app.data.backup.BackupPayloadCodec
import com.habitwork.app.data.backup.BackupPreferences
import com.habitwork.app.data.backup.BackupRemoteDataSource
import com.habitwork.app.data.backup.RoomBackupDataSource
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.JournalEntryEntity
import com.habitwork.app.data.db.TaskEntity
import com.habitwork.app.data.db.AccountabilityContactEntity
import com.habitwork.app.data.db.ReminderStateEntity
import com.habitwork.app.data.db.HabitReminderEntity
import com.habitwork.app.data.remote.InMemoryTokenStore
import com.habitwork.app.data.repository.RemoteBackupRepository
import com.habitwork.app.work.BackupWorkScheduler
import com.habitwork.app.work.WorkManagerBackupScheduler
import com.habitwork.app.domain.backup.BackupDownload
import com.habitwork.app.domain.backup.BackupErrorKind
import com.habitwork.app.domain.backup.BackupException
import com.habitwork.app.domain.backup.BackupMetadata
import com.habitwork.app.domain.backup.BackupRunOutcome
import com.habitwork.app.domain.social.SocialSession
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonElement
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
class BackupDataTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var dataSource: RoomBackupDataSource

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dataSource = RoomBackupDataSource(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun codecRoundTripsAllEighteenTablesAndEmptySnapshot() = runBlocking {
        val empty = BackupPayloadCodec.encode(emptyMap(), "2026-12-23T12:00:00Z", "1.0.1")
        val decodedEmpty = BackupPayloadCodec.decodeAndValidate(empty, BackupPayloadCodec.sha256Hex(empty))
        assertEquals(18, decodedEmpty.tables.size)
        assertTrue(decodedEmpty.tables.values.all { it.isEmpty() })

        val tables = LinkedHashMap<String, List<Map<String, JsonElement>>>()
        for (table in BackupPayloadCodec.TABLES) tables[table] = emptyList()
        tables["habits"] = listOf(
            mapOf(
                "id" to kotlinx.serialization.json.JsonPrimitive(1L),
                "name" to kotlinx.serialization.json.JsonPrimitive("Walk"),
                "kind" to kotlinx.serialization.json.JsonPrimitive("ROUTINE"),
                "state" to kotlinx.serialization.json.JsonPrimitive("ACTIVE"),
                "alarmHour" to kotlinx.serialization.json.JsonNull,
            )
        )
        tables["journal_entries"] = listOf(
            mapOf(
                "id" to kotlinx.serialization.json.JsonPrimitive(2L),
                "dayKey" to kotlinx.serialization.json.JsonPrimitive("2026-12-23"),
                "title" to kotlinx.serialization.json.JsonPrimitive("A day"),
                "body" to kotlinx.serialization.json.JsonPrimitive("Journal text"),
            )
        )
        val raw = BackupPayloadCodec.encode(tables, "2026-12-23T12:00:00Z", "1.0.1")
        val decoded = BackupPayloadCodec.decodeAndValidate(raw, BackupPayloadCodec.sha256Hex(raw))
        assertEquals(18, decoded.tables.size)
        assertEquals(1, decoded.tables["habits"]!!.size)
        assertEquals(1, decoded.tables["journal_entries"]!!.size)

        // Bad hash is rejected before any write.
        try {
            BackupPayloadCodec.decodeAndValidate(raw, "deadbeef")
            fail("Expected bad hash")
        } catch (e: BackupException) {
            assertEquals(BackupErrorKind.INVALID, e.kind)
        }
    }

    @Test
    fun codecRejectsNewerSchemaBadTablesAndBadRows() {
        val newer = """
            {"schemaVersion":2,"tables":{${BackupPayloadCodec.TABLES.joinToString(",") { "\"$it\":[]" }}}}
        """.trimIndent().toByteArray()
        try {
            BackupPayloadCodec.decodeAndValidate(newer)
            fail("Expected newer schema rejection")
        } catch (e: BackupException) {
            assertEquals(BackupErrorKind.INVALID, e.kind)
            assertTrue(e.message!!.contains("newer"))
        }

        val missingTable = """
            {"schemaVersion":1,"tables":{"habits":[]}}
        """.trimIndent().toByteArray()
        try {
            BackupPayloadCodec.decodeAndValidate(missingTable)
            fail("Expected missing table rejection")
        } catch (e: BackupException) {
            assertEquals(BackupErrorKind.INVALID, e.kind)
        }

        val nestedRow = """
            {"schemaVersion":1,"tables":{${BackupPayloadCodec.TABLES.joinToString(",") {
                if (it == "habits") "\"$it\":[{\"id\":{\"x\":1}}]" else "\"$it\":[]"
            }}}}
        """.trimIndent().toByteArray()
        try {
            BackupPayloadCodec.decodeAndValidate(nestedRow)
            fail("Expected bad row rejection")
        } catch (e: BackupException) {
            assertEquals(BackupErrorKind.INVALID, e.kind)
        }
    }

    @Test
    fun exportAndRestoreRoundTripEveryTableAndKeepExcludedTables() = runBlocking {
        val habitId = db.habitDao().insert(HabitEntity(name = "Walk", kind = HabitKind.ROUTINE))
        val taskId = db.taskDao().insert(TaskEntity(title = "Task", dayKey = "2026-12-23"))
        db.journalDao().insert(JournalEntryEntity(dayKey = "2026-12-23", title = "T", body = "Journal body", createdAtEpochMillis = 1L, updatedAtEpochMillis = 1L, timezoneId = "UTC"))
        db.contactDao().insert(AccountabilityContactEntity(name = "Ally", phone = "123", message = "Hi"))
        val reminderId = db.reminderDao().insert(
            HabitReminderEntity(habitId = habitId, hour = 8, minute = 0, createdAtEpochMillis = 1L)
        )
        db.reminderDao().upsertState(ReminderStateEntity(reminderId = reminderId, lastTriggeredAtEpochMillis = 5L))
        // A running focus session is excluded; a completed one is included.
        db.focusDao().insert(
            com.habitwork.app.data.db.FocusSessionEntity(
                kind = com.habitwork.app.domain.focus.FocusSessionKind.POMODORO,
                status = com.habitwork.app.domain.focus.FocusSessionStatus.RUNNING,
                focusSeconds = 60, breakSeconds = 0, rounds = 1, currentRound = 1,
                currentPhase = com.habitwork.app.domain.focus.FocusPhase.FOCUS,
                elapsedMillis = 1, focusElapsedMillis = 1, phaseElapsedMillis = 1,
                interruptionCount = 0, timezoneId = "UTC", startedAtEpochMillis = 1,
            )
        )
        db.focusDao().insert(
            com.habitwork.app.data.db.FocusSessionEntity(
                kind = com.habitwork.app.domain.focus.FocusSessionKind.POMODORO,
                status = com.habitwork.app.domain.focus.FocusSessionStatus.COMPLETED,
                focusSeconds = 60, breakSeconds = 0, rounds = 1, currentRound = 1,
                currentPhase = com.habitwork.app.domain.focus.FocusPhase.FOCUS,
                elapsedMillis = 60, focusElapsedMillis = 60, phaseElapsedMillis = 60,
                interruptionCount = 0, timezoneId = "UTC", startedAtEpochMillis = 2,
            )
        )
        val exported = dataSource.exportTables()
        assertEquals(18, exported.size)
        assertEquals(1, exported["habits"]!!.size)
        assertEquals(1, exported["journal_entries"]!!.size)
        assertEquals(1, exported["focus_sessions"]!!.size)

        // Add different local data plus an Ally that must stay.
        db.journalDao().insert(JournalEntryEntity(dayKey = "2026-12-24", title = "Local", body = "Local only", createdAtEpochMillis = 1L, updatedAtEpochMillis = 1L, timezoneId = "UTC"))
        val raw = BackupPayloadCodec.encode(exported, "2026-12-23T12:00:00Z", "1.0.1")
        val payload = BackupPayloadCodec.decodeAndValidate(raw, BackupPayloadCodec.sha256Hex(raw))
        val counts = dataSource.replaceTables(payload.tables)
        assertEquals(1, counts["habits"])
        assertEquals(1, counts["journal_entries"])

        val habits = db.habitDao().allSnapshot()
        assertEquals(1, habits.size)
        assertEquals("Walk", habits[0].name)
        assertEquals(habitId, habits[0].id)
        val journal = db.journalDao().allSnapshot()
        assertEquals(1, journal.size)
        assertEquals("Journal body", journal[0].body)
        // Excluded tables are untouched.
        assertEquals(1, db.contactDao().all().size)
        assertEquals("Ally", db.contactDao().all()[0].name)
        val state = db.reminderDao().allSnapshot().size // reminders restored
        assertEquals(1, state)
        assertTrue(db.reminderDao().stateFor(reminderId) != null)
        // Auto-increment counter reset to max id.
        val nextId = db.journalDao().insert(JournalEntryEntity(dayKey = "2026-12-25", title = "Next", body = "Next", createdAtEpochMillis = 1L, updatedAtEpochMillis = 1L, timezoneId = "UTC"))
        assertTrue(nextId > journal[0].id)
    }

    @Test
    fun failedRestoreTransactionRollsBackAndLeavesPriorData() = runBlocking {
        db.habitDao().insert(HabitEntity(name = "Keep me", kind = HabitKind.ROUTINE))
        db.journalDao().insert(JournalEntryEntity(dayKey = "2026-12-23", title = "Keep", body = "Keep", createdAtEpochMillis = 1L, updatedAtEpochMillis = 1L, timezoneId = "UTC"))
        val tables = LinkedHashMap<String, List<Map<String, JsonElement>>>()
        for (table in BackupPayloadCodec.TABLES) tables[table] = emptyList()
        // Two habits with the same primary key cause a failure partway through restore.
        tables["habits"] = listOf(
            mapOf(
                "id" to kotlinx.serialization.json.JsonPrimitive(1L),
                "name" to kotlinx.serialization.json.JsonPrimitive("A"),
                "kind" to kotlinx.serialization.json.JsonPrimitive("ROUTINE"),
                "state" to kotlinx.serialization.json.JsonPrimitive("ACTIVE"),
            ),
            mapOf(
                "id" to kotlinx.serialization.json.JsonPrimitive(1L),
                "name" to kotlinx.serialization.json.JsonPrimitive("B"),
                "kind" to kotlinx.serialization.json.JsonPrimitive("ROUTINE"),
                "state" to kotlinx.serialization.json.JsonPrimitive("ACTIVE"),
            ),
        )
        try {
            dataSource.replaceTables(tables)
            fail("Expected restore failure")
        } catch (e: BackupException) {
            assertTrue(e.message!!.contains("Nothing changed"))
        }
        // Prior data must still be there.
        assertEquals("Keep me", db.habitDao().allSnapshot().single().name)
        assertEquals("Keep", db.journalDao().allSnapshot().single().body)
    }

    @Test
    fun restoreRejectsUnknownColumnBeforeWriting() = runBlocking {
        db.habitDao().insert(HabitEntity(name = "Keep me", kind = HabitKind.ROUTINE))
        val tables = LinkedHashMap<String, List<Map<String, JsonElement>>>()
        for (table in BackupPayloadCodec.TABLES) tables[table] = emptyList()
        tables["habits"] = listOf(
            mapOf(
                "id" to kotlinx.serialization.json.JsonPrimitive(1L),
                "name" to kotlinx.serialization.json.JsonPrimitive("A"),
                "kind" to kotlinx.serialization.json.JsonPrimitive("ROUTINE"),
                "state" to kotlinx.serialization.json.JsonPrimitive("ACTIVE"),
                "evilColumn" to kotlinx.serialization.json.JsonPrimitive("x"),
            )
        )
        try {
            dataSource.replaceTables(tables)
            fail("Expected bad column rejection")
        } catch (e: BackupException) {
            assertEquals(BackupErrorKind.INVALID, e.kind)
        }
        assertEquals("Keep me", db.habitDao().allSnapshot().single().name)
    }

    private fun session(userId: String = "user-1") = SocialSession(
        userId = userId,
        email = "u@example.com",
        username = "user_1",
        displayName = "User One",
        accessToken = "access",
        refreshToken = "refresh",
    )

    private class FakeLocal : BackupLocalDataSource {
        var tables: MutableMap<String, List<Map<String, JsonElement>>> = LinkedHashMap()
        var failReplace: Boolean = false
        var replaceCount = 0
        override suspend fun exportTables(): Map<String, List<Map<String, JsonElement>>> = tables
        override suspend fun replaceTables(tables: Map<String, List<Map<String, JsonElement>>>): Map<String, Int> {
            if (failReplace) throw BackupException(BackupErrorKind.UNKNOWN, "Could not restore the backup. Nothing changed on this phone.")
            replaceCount += 1
            this.tables = LinkedHashMap(tables)
            return tables.mapValues { it.value.size }
        }
        override suspend fun hasAnyLocalData(): Boolean = tables.values.any { it.isNotEmpty() }
        override suspend fun tableCounts(): Map<String, Int> = tables.mapValues { it.value.size }
    }

    private class FakeRemote : BackupRemoteDataSource {
        var metadata: BackupMetadata? = null
        var uploadResult: ((ByteArray, Int) -> BackupMetadata)? = null
        var uploadError: BackupException? = null
        var downloadResult: BackupDownload? = null
        var deleteCalls = 0
        var lastBaseRevision: Int? = null
        override suspend fun metadata(): BackupMetadata? = metadata
        override suspend fun upload(payload: ByteArray, baseRevision: Int, deviceLabel: String?): BackupMetadata {
            lastBaseRevision = baseRevision
            uploadError?.let { throw it }
            return uploadResult?.invoke(payload, baseRevision) ?: BackupMetadata(
                revision = baseRevision + 1, schemaVersion = 1, appVersion = "1.0.1",
                sizeBytes = payload.size, updatedAt = "2026-12-23T12:00:00Z", deviceLabel = "Test",
            )
        }
        override suspend fun download(): BackupDownload = downloadResult
            ?: throw BackupException(BackupErrorKind.NOT_FOUND, "No cloud backup found for this account.")
        override suspend fun delete() { deleteCalls += 1 }
    }

    private class FakeScheduler : BackupWorkScheduler {
        var pendingCalls = 0
        var dailyCalls = 0
        var cancelCalls = 0
        override fun schedulePending(userId: String, delayMillis: Long) { pendingCalls += 1 }
        override fun scheduleDaily(userId: String) { dailyCalls += 1 }
        override fun cancelPending(userId: String) {}
        override fun cancelAll() { cancelCalls += 1 }
    }

    @Test
    fun preferencesDefaultOffAndAreKeyedPerUser() {
        val prefs = BackupPreferences(context)
        val a = "user-a-${UUID.randomUUID()}"
        val b = "user-b-${UUID.randomUUID()}"
        assertFalse(prefs.isEnabled(a))
        assertEquals(0, prefs.lastRevision(a))
        assertFalse(prefs.isDirty(a))
        prefs.setEnabled(a, true)
        prefs.setLastRevision(a, 4)
        prefs.setDirty(a, true)
        assertTrue(prefs.isEnabled(a))
        assertEquals(4, prefs.lastRevision(a))
        assertTrue(prefs.isDirty(a))
        assertFalse(prefs.isEnabled(b))
        assertEquals(0, prefs.lastRevision(b))
        prefs.setLastRevision(a, 0)
        prefs.setDirty(a, false)
        prefs.setEnabled(a, false)
    }

    @Test
    fun repositoryUploadsWithStoredRevisionAndHandlesConflictAndMatchingSha() = runBlocking {
        val prefs = BackupPreferences(context)
        val userId = "repo-${UUID.randomUUID()}"
        val store = InMemoryTokenStore(session(userId))
        val local = FakeLocal()
        local.tables = LinkedHashMap<String, List<Map<String, JsonElement>>>().also { map ->
            for (t in BackupPayloadCodec.TABLES) map[t] = emptyList()
        }
        val remote = FakeRemote()
        val scheduler = FakeScheduler()
        val repo = RemoteBackupRepository(
            dataSource = local, preferences = prefs, api = remote, tokenStore = store,
            scheduler = scheduler, appVersion = "1.0.1", deviceLabel = "Test", clock = { 1000L },
        )
        prefs.setEnabled(userId, true)
        remote.uploadResult = { payload, base ->
            BackupMetadata(base + 1, 1, "1.0.1", payload.size, "2026-12-23T12:00:00Z", "Test")
        }
        val first = repo.uploadNow()
        assertEquals(1, first.revision)
        assertEquals(0, remote.lastBaseRevision)
        assertEquals(1, prefs.lastRevision(userId))
        assertFalse(prefs.isDirty(userId))
        assertNotNull(prefs.lastBackupAt(userId))

        // Conflict with a different cloud hash sets the conflict state and cancels auto upload.
        remote.uploadError = BackupException(BackupErrorKind.CONFLICT, "The cloud copy is newer.", cloudSha256 = "other")
        try {
            repo.uploadNow()
            fail("Expected conflict")
        } catch (e: BackupException) {
            assertEquals(BackupErrorKind.CONFLICT, e.kind)
        }
        assertTrue(prefs.isConflict(userId))
        assertTrue(scheduler.cancelCalls > 0)

        // Clear conflict, then simulate a lost response: 409 carrying our own snapshot hash is success.
        prefs.setConflict(userId, false)
        local.tables["journal_entries"] = listOf(
            mapOf(
                "id" to kotlinx.serialization.json.JsonPrimitive(1L),
                "dayKey" to kotlinx.serialization.json.JsonPrimitive("2026-12-23"),
                "title" to kotlinx.serialization.json.JsonPrimitive("T"),
                "body" to kotlinx.serialization.json.JsonPrimitive("B"),
            )
        )
        val raw = BackupPayloadCodec.encode(local.tables, java.time.Instant.ofEpochMilli(1000L).toString(), "1.0.1")
        val sameSha = BackupPayloadCodec.sha256Hex(raw)
        remote.uploadError = BackupException(BackupErrorKind.CONFLICT, "The cloud copy is newer.", cloudSha256 = sameSha)
        remote.metadata = BackupMetadata(1, 1, "1.0.1", raw.size, "2026-12-23T12:00:00Z", "Test")
        val recovered = repo.uploadNow()
        assertEquals(1, recovered.revision)
        assertFalse(prefs.isConflict(userId))
        assertFalse(prefs.isDirty(userId))

        // Overwrite path reads the current cloud revision first.
        remote.uploadError = null
        remote.metadata = BackupMetadata(5, 1, "1.0.1", raw.size, "2026-12-23T12:00:00Z", "Other phone")
        remote.uploadResult = { payload, base ->
            BackupMetadata(base + 1, 1, "1.0.1", payload.size, "2026-12-23T12:00:00Z", "Test")
        }
        val overwritten = repo.uploadNow(forceOverwrite = true)
        assertEquals(5, remote.lastBaseRevision)
        assertEquals(6, overwritten.revision)
    }

    @Test
    fun repositoryScheduledRunSkipsOffSignedOutConflictAndRetriesOnNetwork() = runBlocking {
        val prefs = BackupPreferences(context)
        val userId = "run-${UUID.randomUUID()}"
        val store = InMemoryTokenStore(null)
        val local = FakeLocal().also { fake ->
            fake.tables = LinkedHashMap<String, List<Map<String, JsonElement>>>().also { map ->
                for (t in BackupPayloadCodec.TABLES) map[t] = emptyList()
            }
        }
        val remote = FakeRemote()
        val scheduler = FakeScheduler()
        val repo = RemoteBackupRepository(local, prefs, remote, store, scheduler, "1.0.1", "Test")

        assertEquals(BackupRunOutcome.SKIPPED_SIGNED_OUT, repo.runScheduledUpload())

        store.save(session(userId))
        prefs.setEnabled(userId, false)
        assertEquals(BackupRunOutcome.SKIPPED_OFF, repo.runScheduledUpload())

        prefs.setEnabled(userId, true)
        prefs.setConflict(userId, true)
        assertEquals(BackupRunOutcome.CONFLICT, repo.runScheduledUpload())

        prefs.setConflict(userId, false)
        remote.uploadError = BackupException(BackupErrorKind.OFFLINE, "No internet. Connect and try again.")
        assertEquals(BackupRunOutcome.RETRY, repo.runScheduledUpload())

        remote.uploadError = BackupException(BackupErrorKind.SESSION_EXPIRED, "Your session ended. Sign in again to keep backing up.")
        assertEquals(BackupRunOutcome.SESSION_EXPIRED, repo.runScheduledUpload())

        remote.uploadError = null
        remote.uploadResult = { payload, base ->
            BackupMetadata(base + 1, 1, "1.0.1", payload.size, "2026-12-23T12:00:00Z", "Test")
        }
        assertEquals(BackupRunOutcome.SUCCESS, repo.runScheduledUpload())
        assertEquals(1, prefs.lastRevision(userId))
        assertFalse(prefs.isDirty(userId))
    }

    @Test
    fun repositoryRestoreReplacesDataSchedulesAfterRestoreAndKeepsBackupOff() = runBlocking {
        val prefs = BackupPreferences(context)
        val userId = "restore-${UUID.randomUUID()}"
        val store = InMemoryTokenStore(session(userId))
        val local = FakeLocal()
        val tables = LinkedHashMap<String, List<Map<String, JsonElement>>>()
        for (t in BackupPayloadCodec.TABLES) tables[t] = emptyList()
        tables["journal_entries"] = listOf(
            mapOf(
                "id" to kotlinx.serialization.json.JsonPrimitive(1L),
                "dayKey" to kotlinx.serialization.json.JsonPrimitive("2026-12-23"),
                "title" to kotlinx.serialization.json.JsonPrimitive("T"),
                "body" to kotlinx.serialization.json.JsonPrimitive("Restored"),
            )
        )
        val raw = BackupPayloadCodec.encode(tables, "2026-12-23T12:00:00Z", "1.0.1")
        val remote = FakeRemote().also {
            it.downloadResult = BackupDownload(
                payload = raw,
                revision = 4,
                sha256 = BackupPayloadCodec.sha256Hex(raw),
                updatedAt = "2026-12-23T12:00:00Z",
                deviceLabel = "Old phone",
            )
        }
        val scheduler = FakeScheduler()
        var afterRestoreCalled = 0
        val repo = RemoteBackupRepository(
            local, prefs, remote, store, scheduler, "1.0.1", "Test",
            onAfterRestore = { afterRestoreCalled += 1 },
        )
        prefs.setEnabled(userId, false)

        val result = repo.restoreFromCloud()
        assertEquals(4, result.revision)
        assertEquals(1, local.replaceCount)
        assertEquals(1, afterRestoreCalled)
        assertEquals(4, prefs.lastRevision(userId))
        assertFalse(prefs.isEnabled(userId))
        assertFalse(prefs.isRestoring(userId))
        assertTrue(scheduler.cancelCalls > 0)

        // Damaged download does not replace local data.
        val bad = FakeRemote().also {
            it.downloadResult = BackupDownload(raw, 4, "badhash", "2026-12-23T12:00:00Z", null)
        }
        val repoBad = RemoteBackupRepository(local, prefs, bad, store, scheduler, "1.0.1", "Test")
        val before = local.replaceCount
        try {
            repoBad.restoreFromCloud()
            fail("Expected invalid backup")
        } catch (e: BackupException) {
            assertEquals(BackupErrorKind.INVALID, e.kind)
        }
        assertEquals(before, local.replaceCount)
        assertFalse(prefs.isRestoring(userId))
    }

    @Test
    fun repositoryDeleteCloudCopyResetsRevisionAndConflict() = runBlocking {
        val prefs = BackupPreferences(context)
        val userId = "del-${UUID.randomUUID()}"
        val store = InMemoryTokenStore(session(userId))
        val local = FakeLocal().also { fake ->
            fake.tables = LinkedHashMap()
            for (t in BackupPayloadCodec.TABLES) fake.tables[t] = emptyList()
        }
        val remote = FakeRemote()
        val repo = RemoteBackupRepository(local, prefs, remote, store, FakeScheduler(), "1.0.1", "Test")
        prefs.setEnabled(userId, true)
        prefs.setLastRevision(userId, 3)
        prefs.setConflict(userId, true)
        repo.deleteCloudCopy()
        assertEquals(1, remote.deleteCalls)
        assertEquals(0, prefs.lastRevision(userId))
        assertFalse(prefs.isConflict(userId))
        assertTrue(prefs.isEnabled(userId))
    }
}

package com.habitwork.app.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.TestApplication
import com.habitwork.app.TestJournalCipher
import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.JournalEntryEntity
import com.habitwork.app.domain.journal.FakeJournalSettingsRepository
import com.habitwork.app.domain.journal.JournalCipher
import com.habitwork.app.domain.journal.JournalCipherException
import com.habitwork.app.domain.journal.JournalCipherFormat
import com.habitwork.app.domain.journal.JournalEntry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
class JournalEncryptionMigratorTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var settings: FakeJournalSettingsRepository
    private val cipher: JournalCipher = TestJournalCipher.create()
    private lateinit var migrator: JournalEncryptionMigrator
    private lateinit var repository: RoomJournalRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        settings = FakeJournalSettingsRepository()
        migrator = JournalEncryptionMigrator(db, cipher, settings)
        repository = RoomJournalRepository(
            db = db,
            settings = settings,
            timeProvider = FixedTimeProvider(Instant.parse("2026-06-10T09:00:00Z"), ZoneId.of("UTC")),
            cipher = cipher,
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun insertRaw(title: String, body: String): Long =
        db.journalDao().insert(
            JournalEntryEntity(
                dayKey = "2026-06-10",
                title = title,
                body = body,
                createdAtEpochMillis = 111L,
                updatedAtEpochMillis = 222L,
                timezoneId = "Europe/Berlin",
            )
        )

    @Test
    fun encryptsLegacyRowsOnceAndKeepsIdsTimestamps() = runBlocking {
        val firstId = insertRaw("Old title", "Old body")
        val secondId = insertRaw("", "Second body")
        val before = db.journalDao().allSnapshot().associateBy { it.id }

        assertEquals(2, migrator.migrateIfNeeded())
        assertTrue(settings.encryptionMigratedValue)

        val after = db.journalDao().allSnapshot().associateBy { it.id }
        assertEquals(setOf(firstId, secondId), after.keys)
        for ((id, oldRow) in before) {
            val newRow = after.getValue(id)
            assertEquals(oldRow.dayKey, newRow.dayKey)
            assertEquals(oldRow.createdAtEpochMillis, newRow.createdAtEpochMillis)
            assertEquals(oldRow.updatedAtEpochMillis, newRow.updatedAtEpochMillis)
            assertEquals(oldRow.timezoneId, newRow.timezoneId)
            assertTrue(JournalCipherFormat.isEncrypted(newRow.title))
            assertTrue(JournalCipherFormat.isEncrypted(newRow.body))
        }
        assertFalse(after.getValue(firstId).body.contains("Old body"))
        assertFalse(after.getValue(secondId).body.contains("Second body"))

        val stored = repository.getAllEntriesSnapshot().single { it.id == firstId }
        assertEquals("Old title", stored.title)
        assertEquals("Old body", stored.body)
        assertEquals(listOf(firstId), repository.searchEntries("Old body").map { it.id })
        assertEquals(listOf(secondId), repository.searchEntries("second").map { it.id })

        // A second run does nothing and does not re-encrypt.
        val ciphertextBefore = after.mapValues { it.value.title to it.value.body }
        assertEquals(0, migrator.migrateIfNeeded())
        val ciphertextAfter = db.journalDao().allSnapshot().associate {
            it.id to (it.title to it.body)
        }
        assertEquals(ciphertextBefore, ciphertextAfter)
    }

    @Test
    fun mixedRowsOnlyEncryptPlainTextFields() = runBlocking {
        val encryptedId = repository.insertEntry(
            JournalEntry(
                dayKey = "2026-06-10",
                title = "New",
                body = "New body",
                createdAtEpochMillis = 500L,
                updatedAtEpochMillis = 500L,
                timezoneId = "UTC",
            )
        )
        val legacyId = insertRaw("Legacy", "Legacy body")
        val encryptedBefore = db.journalDao().byId(encryptedId)!!

        assertEquals(1, migrator.migrateIfNeeded())

        val encryptedAfter = db.journalDao().byId(encryptedId)!!
        assertEquals(encryptedBefore.title, encryptedAfter.title)
        assertEquals(encryptedBefore.body, encryptedAfter.body)
        val legacyAfter = db.journalDao().byId(legacyId)!!
        assertTrue(JournalCipherFormat.isEncrypted(legacyAfter.title))
        assertTrue(JournalCipherFormat.isEncrypted(legacyAfter.body))
        assertEquals("Legacy body", repository.getEntry(legacyId)!!.body)
    }

    @Test
    fun failedMigrationRollsBackAndKeepsFlag() = runBlocking {
        val failing = object : JournalCipher {
            override fun encrypt(plaintext: String): String =
                throw JournalCipherException("keystore unavailable")
            override fun decrypt(stored: String): String = stored
            override fun isEncrypted(stored: String): Boolean = false
        }
        val broken = JournalEncryptionMigrator(db, failing, settings)
        val id = insertRaw("Legacy", "Legacy body")

        try {
            broken.migrate()
            fail("Expected cipher failure")
        } catch (_: JournalCipherException) {
        }
        assertFalse(settings.encryptionMigratedValue)
        val row = db.journalDao().byId(id)!!
        assertEquals("Legacy", row.title)
        assertEquals("Legacy body", row.body)
    }
}

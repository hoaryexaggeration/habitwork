package com.habitwork.app.data.repository

import androidx.room.withTransaction
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.domain.journal.JournalCipher
import com.habitwork.app.domain.repository.JournalSettingsRepository

/**
 * Encrypts old plain text journal rows once at app start. Runs in one
 * transaction, keeps row ids and timestamps and sets a progress flag after
 * success. A failed run leaves the rows and flag unchanged so it retries.
 */
class JournalEncryptionMigrator(
    private val db: AppDatabase,
    private val cipher: JournalCipher,
    private val settings: JournalSettingsRepository,
) {
    /** Returns the number of rows changed, or 0 when the migration already ran. */
    suspend fun migrateIfNeeded(): Int {
        if (settings.isJournalEncryptionMigrated()) return 0
        return migrate()
    }

    /** Returns the number of rows that had plain text and are now encrypted. */
    suspend fun migrate(): Int {
        val changed = db.withTransaction {
            val dao = db.journalDao()
            var count = 0
            for (row in dao.allSnapshot()) {
                val titleEncrypted = cipher.isEncrypted(row.title)
                val bodyEncrypted = cipher.isEncrypted(row.body)
                if (!titleEncrypted || !bodyEncrypted) {
                    dao.update(
                        row.copy(
                            title = if (titleEncrypted) row.title else cipher.encrypt(row.title),
                            body = if (bodyEncrypted) row.body else cipher.encrypt(row.body),
                        )
                    )
                    count++
                }
            }
            count
        }
        settings.markJournalEncryptionMigrated()
        return changed
    }
}

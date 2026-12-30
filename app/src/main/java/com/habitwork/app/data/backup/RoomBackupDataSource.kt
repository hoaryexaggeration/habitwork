package com.habitwork.app.data.backup

import android.database.Cursor
import androidx.room.withTransaction
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.SyncControlEntity
import com.habitwork.app.data.db.SyncQueueEntity
import com.habitwork.app.data.db.SyncTombstoneEntity
import com.habitwork.app.domain.backup.BackupErrorKind
import com.habitwork.app.domain.backup.BackupException
import com.habitwork.app.domain.backup.BackupTombstone
import com.habitwork.app.domain.backup.SyncQueueState
import com.habitwork.app.domain.backup.SyncQueueStatus
import com.habitwork.app.domain.journal.JournalCipher
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

interface BackupLocalDataSource {
    suspend fun exportTables(): Map<String, List<Map<String, JsonElement>>>
    suspend fun replaceTables(tables: Map<String, List<Map<String, JsonElement>>>): Map<String, Int>
    suspend fun hasAnyLocalData(): Boolean
    suspend fun tableCounts(): Map<String, Int>

    /** Restores tables and tombstones atomically when supported. */
    suspend fun replaceSnapshot(
        tables: Map<String, List<Map<String, JsonElement>>>,
        tombstones: List<BackupTombstone>,
    ): Map<String, Int> = replaceTables(tables)

    suspend fun pendingOutboxCount(): Int = 0
    suspend fun maxOutboxId(): Long? = null
    suspend fun drainOutboxUpTo(maxId: Long) {}
    suspend fun exportTombstones(): List<BackupTombstone> = emptyList()
    /** Removes tombstones older than the cutoff after a successful sync. */
    suspend fun pruneTombstones(cutoffMillis: Long) {}
    suspend fun setCaptureEnabled(enabled: Boolean) {}
    suspend fun clearSyncState() {}
    suspend fun queueState(): SyncQueueState? = null
    suspend fun upsertQueueState(state: SyncQueueState) {}
    suspend fun clearQueueState() {}
}

class RoomBackupDataSource(
    private val db: AppDatabase,
    private val journalCipher: JournalCipher? = null,
) : BackupLocalDataSource {

    private fun queryRows(table: String): List<Map<String, JsonElement>> {
        val sql = if (table == "focus_sessions") {
            "SELECT * FROM `focus_sessions` WHERE status IN ('COMPLETED', 'CANCELLED')"
        } else {
            "SELECT * FROM `$table`"
        }
        val rows = ArrayList<Map<String, JsonElement>>()
        db.openHelper.readableDatabase.query(sql).use { cursor ->
            val names = cursor.columnNames
            while (cursor.moveToNext()) {
                val row = LinkedHashMap<String, JsonElement>()
                for (index in names.indices) {
                    row[names[index]] = when (cursor.getType(index)) {
                        Cursor.FIELD_TYPE_NULL -> JsonNull
                        Cursor.FIELD_TYPE_INTEGER -> JsonPrimitive(cursor.getLong(index))
                        Cursor.FIELD_TYPE_FLOAT -> JsonPrimitive(cursor.getDouble(index))
                        Cursor.FIELD_TYPE_STRING -> JsonPrimitive(cursor.getString(index))
                        else -> throw IllegalStateException("Unsupported column type in $table")
                    }
                }
                rows.add(row)
            }
        }
        return rows
    }

    override suspend fun exportTables(): Map<String, List<Map<String, JsonElement>>> =
        db.withTransaction {
            val result = LinkedHashMap<String, List<Map<String, JsonElement>>>()
            for (table in BackupPayloadCodec.INSERT_ORDER) {
                result[table] = queryRows(table)
            }
            result
        }

    private data class ColumnInfo(val name: String, val notNull: Boolean, val hasDefault: Boolean)

    private fun tableColumns(table: String): Map<String, ColumnInfo> {
        val columns = LinkedHashMap<String, ColumnInfo>()
        db.openHelper.readableDatabase.query("PRAGMA table_info(`$table`)").use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            val notNullIndex = cursor.getColumnIndex("notnull")
            val defaultIndex = cursor.getColumnIndex("dflt_value")
            while (cursor.moveToNext()) {
                val name = cursor.getString(nameIndex)
                columns[name] = ColumnInfo(
                    name = name,
                    notNull = cursor.getInt(notNullIndex) != 0,
                    hasDefault = !cursor.isNull(defaultIndex),
                )
            }
        }
        return columns
    }

    private fun damaged(): BackupException = BackupException(
        BackupErrorKind.INVALID,
        "This backup is damaged and cannot be restored. Nothing changed on this phone.",
    )

    private fun validateRows(
        tables: Map<String, List<Map<String, JsonElement>>>,
    ): Map<String, List<Map<String, JsonElement>>> {
        for (name in BackupPayloadCodec.REQUIRED_TABLES) {
            if (name !in tables) throw damaged()
        }
        val validated = LinkedHashMap<String, List<Map<String, JsonElement>>>()
        for (table in BackupPayloadCodec.INSERT_ORDER) {
            val rows = tables[table]
                ?: if (table in BackupPayloadCodec.OPTIONAL_TABLES) emptyList() else throw damaged()
            val columns = tableColumns(table)
            for (row in rows) {
                if (row.isEmpty()) throw damaged()
                for ((column, value) in row) {
                    val info = columns[column] ?: throw damaged()
                    if (value is JsonNull) {
                        if (info.notNull && !info.hasDefault) throw damaged()
                    } else {
                        if (value !is JsonPrimitive) throw damaged()
                        if (value.isString && info.name !in setOf("tags", "weekdays", "recurrenceWeekdays")) {
                            // Strings are valid for TEXT columns; scalarOrNull handles conversion.
                        }
                    }
                }
                for ((name, info) in columns) {
                    if (info.notNull && !info.hasDefault && name !in row) throw damaged()
                }
            }
            validated[table] = rows
        }
        return validated
    }

    /**
     * Journal fields stay encrypted in export and in cloud snapshots. An old
     * plain text snapshot is encrypted again while it is restored. Shows the
     * device-bound limit: ciphertext from another phone cannot be decrypted.
     */
    private fun encryptJournalRows(
        tables: Map<String, List<Map<String, JsonElement>>>,
    ): Map<String, List<Map<String, JsonElement>>> {
        val cipher = journalCipher ?: return tables
        val rows = tables["journal_entries"] ?: return tables
        val encryptedRows = rows.map { row ->
            val copy = LinkedHashMap(row)
            copy["title"] = encryptField(cipher, row["title"])
            copy["body"] = encryptField(cipher, row["body"])
            copy
        }
        val result = LinkedHashMap(tables)
        result["journal_entries"] = encryptedRows
        return result
    }

    private fun encryptField(cipher: JournalCipher, value: JsonElement?): JsonElement? {
        if (value !is JsonPrimitive || !value.isString) return value
        if (cipher.isEncrypted(value.content)) return value
        return JsonPrimitive(cipher.encrypt(value.content))
    }

    private fun snapshotReminderState(writable: androidx.sqlite.db.SupportSQLiteDatabase): List<Pair<String, List<Any?>>> {
        val rows = ArrayList<Pair<String, List<Any?>>>()
        writable.query("SELECT * FROM `reminder_state`").use { cursor ->
            val names = cursor.columnNames
            while (cursor.moveToNext()) {
                val values = ArrayList<Any?>(names.size)
                for (index in names.indices) {
                    values.add(
                        when (cursor.getType(index)) {
                            Cursor.FIELD_TYPE_NULL -> null
                            Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(index)
                            Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(index)
                            Cursor.FIELD_TYPE_STRING -> cursor.getString(index)
                            else -> null
                        }
                    )
                }
                rows.add(names.joinToString(",") { "`$it`" } to values)
            }
        }
        return rows
    }

    override suspend fun replaceTables(
        tables: Map<String, List<Map<String, JsonElement>>>,
    ): Map<String, Int> = replaceSnapshot(tables, emptyList())

    override suspend fun replaceSnapshot(
        tables: Map<String, List<Map<String, JsonElement>>>,
        tombstones: List<BackupTombstone>,
    ): Map<String, Int> {
        val validated = encryptJournalRows(validateRows(tables))
        try {
            return db.withTransaction {
                val writable = db.openHelper.writableDatabase
                // reminder_state is not backed up. Deleting habit_reminders
                // would cascade-delete it, so keep it and put it back after.
                val savedReminderState = snapshotReminderState(writable)
                for (table in BackupPayloadCodec.INSERT_ORDER.reversed()) {
                    writable.execSQL("DELETE FROM `$table`")
                }
                val counts = LinkedHashMap<String, Int>()
                for (table in BackupPayloadCodec.INSERT_ORDER) {
                    val rows = validated[table] ?: emptyList()
                    for (row in rows) {
                        val columns = row.keys.toList()
                        val placeholders = columns.joinToString(",") { "?" }
                        val columnList = columns.joinToString(",") { "`$it`" }
                        val args = columns.map { column ->
                            BackupPayloadCodec.scalarOrNull(row.getValue(column))
                        }.toTypedArray()
                        writable.execSQL(
                            "INSERT INTO `$table` ($columnList) VALUES ($placeholders)",
                            args,
                        )
                    }
                    counts[table] = rows.size
                }
                for ((columnList, values) in savedReminderState) {
                    val placeholders = values.joinToString(",") { "?" }
                    val args = values.toTypedArray()
                    try {
                        writable.execSQL(
                            "INSERT OR REPLACE INTO `reminder_state` ($columnList) VALUES ($placeholders)",
                            args,
                        )
                    } catch (_: Throwable) {
                        // Drop state whose reminder is no longer in this snapshot.
                    }
                }
                // Reset auto-increment counters to the largest id in each table
                // that has an auto-generated id column.
                val autoIdTables = BackupPayloadCodec.INSERT_ORDER - setOf(
                    "day_reviews",
                    "habit_streak_snapshots",
                )
                for (table in autoIdTables) {
                    var maxId: Long? = null
                    writable.query("SELECT MAX(`id`) FROM `$table`").use { cursor ->
                        if (cursor.moveToFirst() && !cursor.isNull(0)) {
                            maxId = cursor.getLong(0)
                        }
                    }
                    writable.execSQL("DELETE FROM sqlite_sequence WHERE name = ?", arrayOf(table))
                    if (maxId != null) {
                        writable.execSQL(
                            "INSERT INTO sqlite_sequence (name, seq) VALUES (?, ?)",
                            arrayOf(table, maxId),
                        )
                    }
                }
                // Restore replaces sync state. Triggers fired during the table
                // writes above, so clear outbox/queue and install snapshot tombstones.
                val syncDao = db.syncDao()
                syncDao.clearOutbox()
                syncDao.clearQueue()
                syncDao.clearTombstones()
                if (tombstones.isNotEmpty()) {
                    syncDao.insertTombstones(
                        tombstones.map {
                            SyncTombstoneEntity(
                                tableName = it.tableName,
                                rowKey = it.rowKey,
                                deletedAtEpochMillis = it.deletedAtEpochMillis,
                            )
                        }
                    )
                }
                syncDao.upsertControl(SyncControlEntity(captureEnabled = false))
                counts
            }
        } catch (e: BackupException) {
            throw e
        } catch (_: Throwable) {
            throw BackupException(
                BackupErrorKind.UNKNOWN,
                "Could not restore the backup. Nothing changed on this phone.",
            )
        }
    }

    override suspend fun hasAnyLocalData(): Boolean {
        for (table in BackupPayloadCodec.INSERT_ORDER) {
            db.openHelper.readableDatabase.query("SELECT 1 FROM `$table` LIMIT 1").use { cursor ->
                if (cursor.moveToFirst()) return true
            }
        }
        return false
    }

    override suspend fun tableCounts(): Map<String, Int> {
        val counts = LinkedHashMap<String, Int>()
        for (table in BackupPayloadCodec.INSERT_ORDER) {
            db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM `$table`").use { cursor ->
                cursor.moveToFirst()
                counts[table] = cursor.getInt(0)
            }
        }
        return counts
    }

    override suspend fun pendingOutboxCount(): Int = db.syncDao().outboxCount()

    override suspend fun maxOutboxId(): Long? = db.syncDao().maxOutboxId()

    override suspend fun drainOutboxUpTo(maxId: Long) {
        db.syncDao().deleteOutboxUpTo(maxId)
    }

    override suspend fun exportTombstones(): List<BackupTombstone> =
        db.syncDao().tombstones().map {
            BackupTombstone(it.tableName, it.rowKey, it.deletedAtEpochMillis)
        }

    override suspend fun pruneTombstones(cutoffMillis: Long) {
        db.syncDao().pruneTombstones(cutoffMillis)
    }

    override suspend fun setCaptureEnabled(enabled: Boolean) {
        db.syncDao().upsertControl(SyncControlEntity(captureEnabled = enabled))
    }

    override suspend fun clearSyncState() {
        db.syncDao().clearOutbox()
        db.syncDao().clearQueue()
    }

    override suspend fun queueState(): SyncQueueState? =
        db.syncDao().queue()?.let {
            SyncQueueState(
                userId = it.userId,
                idempotencyKey = it.idempotencyKey,
                baseRevision = it.baseRevision,
                attempts = it.attempts,
                nextAttemptAtMillis = it.nextAttemptAtEpochMillis,
                lastError = it.lastError,
                status = runCatching { SyncQueueStatus.valueOf(it.status) }
                    .getOrDefault(SyncQueueStatus.PENDING),
                createdAtMillis = it.createdAtEpochMillis,
                updatedAtMillis = it.updatedAtEpochMillis,
            )
        }

    override suspend fun upsertQueueState(state: SyncQueueState) {
        db.syncDao().upsertQueue(
            SyncQueueEntity(
                id = 1,
                userId = state.userId,
                idempotencyKey = state.idempotencyKey,
                baseRevision = state.baseRevision,
                attempts = state.attempts,
                nextAttemptAtEpochMillis = state.nextAttemptAtMillis,
                lastError = state.lastError,
                status = state.status.name,
                createdAtEpochMillis = state.createdAtMillis,
                updatedAtEpochMillis = state.updatedAtMillis,
            )
        )
    }

    override suspend fun clearQueueState() {
        db.syncDao().clearQueue()
    }
}

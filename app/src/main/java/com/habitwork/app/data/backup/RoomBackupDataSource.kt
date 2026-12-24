package com.habitwork.app.data.backup

import android.database.Cursor
import androidx.room.withTransaction
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.domain.backup.BackupErrorKind
import com.habitwork.app.domain.backup.BackupException
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

interface BackupLocalDataSource {
    suspend fun exportTables(): Map<String, List<Map<String, JsonElement>>>
    suspend fun replaceTables(tables: Map<String, List<Map<String, JsonElement>>>): Map<String, Int>
    suspend fun hasAnyLocalData(): Boolean
    suspend fun tableCounts(): Map<String, Int>
}

class RoomBackupDataSource(
    private val db: AppDatabase,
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
        for (name in BackupPayloadCodec.TABLES) {
            if (name !in tables) throw damaged()
        }
        val validated = LinkedHashMap<String, List<Map<String, JsonElement>>>()
        for (table in BackupPayloadCodec.INSERT_ORDER) {
            val rows = tables[table] ?: throw damaged()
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
    ): Map<String, Int> {
        val validated = validateRows(tables)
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
}

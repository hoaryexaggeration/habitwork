package com.habitwork.app.data.backup

import com.habitwork.app.domain.backup.BackupErrorKind
import com.habitwork.app.domain.backup.BackupException
import com.habitwork.app.domain.backup.BackupTombstone
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import java.security.MessageDigest

data class BackupPayload(
    val schemaVersion: Int,
    val createdAt: String?,
    val appVersion: String?,
    val tables: Map<String, List<Map<String, JsonElement>>>,
    val tombstones: List<BackupTombstone> = emptyList(),
)

object BackupPayloadCodec {
    const val SCHEMA_VERSION = 1
    const val MAX_BYTES = 10 * 1024 * 1024

    /** Tables added after Phase 09. Older snapshots may omit them. */
    val OPTIONAL_TABLES: List<String> = listOf(
        "focus_presets",
    )

    val TABLES: List<String> = listOf(
        "habits",
        "habit_schedules",
        "habit_completions",
        "habit_relapses",
        "streak_freezes",
        "habit_streak_snapshots",
        "habit_reminders",
        "tasks",
        "task_lists",
        "task_subtasks",
        "task_events",
        "day_reviews",
        "review_items",
        "review_templates",
        "calendar_events",
        "focus_sessions",
        "focus_presets",
        "journal_entries",
    )

    val REQUIRED_TABLES: List<String> = TABLES - OPTIONAL_TABLES

    // Insert order respects Room foreign keys: parents before children.
    val INSERT_ORDER: List<String> = listOf(
        "habits",
        "habit_schedules",
        "habit_completions",
        "habit_relapses",
        "streak_freezes",
        "habit_streak_snapshots",
        "habit_reminders",
        "task_lists",
        "tasks",
        "task_subtasks",
        "task_events",
        "day_reviews",
        "review_items",
        "review_templates",
        "calendar_events",
        "focus_sessions",
        "focus_presets",
        "journal_entries",
    )

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    private fun damaged(): BackupException = BackupException(
        BackupErrorKind.INVALID,
        "This backup is damaged and cannot be restored. Nothing changed on this phone.",
    )

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }

    fun encode(
        tables: Map<String, List<Map<String, JsonElement>>>,
        createdAt: String,
        appVersion: String,
        tombstones: List<BackupTombstone> = emptyList(),
    ): ByteArray {
        val tableObject = LinkedHashMap<String, JsonElement>()
        for (name in TABLES) {
            val rows = tables[name] ?: emptyList()
            tableObject[name] = JsonArray(rows.map { row -> JsonObject(row) })
        }
        val rootMap = linkedMapOf<String, JsonElement>(
            "schemaVersion" to JsonPrimitive(SCHEMA_VERSION),
            "createdAt" to JsonPrimitive(createdAt),
            "appVersion" to JsonPrimitive(appVersion),
            "tables" to JsonObject(tableObject),
        )
        if (tombstones.isNotEmpty()) {
            rootMap["tombstones"] = JsonArray(
                tombstones.map { tombstone ->
                    JsonObject(
                        mapOf(
                            "tableName" to JsonPrimitive(tombstone.tableName),
                            "rowKey" to JsonPrimitive(tombstone.rowKey),
                            "deletedAtEpochMillis" to JsonPrimitive(tombstone.deletedAtEpochMillis),
                        )
                    )
                }
            )
        }
        val root = JsonObject(rootMap)
        return json.encodeToString(JsonObject.serializer(), root).toByteArray(Charsets.UTF_8)
    }

    fun decodeAndValidate(raw: ByteArray, expectedSha256: String? = null): BackupPayload {
        if (raw.size > MAX_BYTES) {
            throw BackupException(
                BackupErrorKind.TOO_LARGE,
                "Your data is larger than the 10 MB limit. The cloud copy did not change.",
            )
        }
        if (expectedSha256 != null && !expectedSha256.equals(sha256Hex(raw), ignoreCase = true)) {
            throw damaged()
        }
        val root = try {
            json.parseToJsonElement(raw.toString(Charsets.UTF_8))
        } catch (_: Throwable) {
            throw damaged()
        }
        if (root !is JsonObject) throw damaged()
        val versionElement = root["schemaVersion"] as? JsonPrimitive
        val version = versionElement?.takeIf { !it.isString }?.intOrNull
            ?: throw damaged()
        if (version > SCHEMA_VERSION) {
            throw BackupException(
                BackupErrorKind.INVALID,
                "This backup needs a newer version of HabitWork. Nothing changed on this phone.",
            )
        }
        if (version != SCHEMA_VERSION) throw damaged()
        val tablesElement = root["tables"] as? JsonObject ?: throw damaged()
        for (name in REQUIRED_TABLES) {
            if (name !in tablesElement) throw damaged()
        }
        val tables = LinkedHashMap<String, List<Map<String, JsonElement>>>()
        for (name in TABLES) {
            val element = tablesElement[name]
            if (element == null) {
                if (name in OPTIONAL_TABLES) {
                    tables[name] = emptyList()
                    continue
                }
                throw damaged()
            }
            val array = element as? JsonArray ?: throw damaged()
            val rows = ArrayList<Map<String, JsonElement>>(array.size)
            for (rowElement in array) {
                val rowObject = rowElement as? JsonObject ?: throw damaged()
                if (rowObject.isEmpty()) throw damaged()
                val row = LinkedHashMap<String, JsonElement>()
                for ((column, value) in rowObject) {
                    if (column.isBlank()) throw damaged()
                    if (value is JsonObject || value is JsonArray) throw damaged()
                    row[column] = value
                }
                rows.add(row)
            }
            tables[name] = rows
        }
        val tombstones = parseTombstones(root["tombstones"])
        val createdAt = (root["createdAt"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        val appVersion = (root["appVersion"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        return BackupPayload(
            schemaVersion = version,
            createdAt = createdAt,
            appVersion = appVersion,
            tables = tables,
            tombstones = tombstones,
        )
    }

    private fun parseTombstones(element: JsonElement?): List<BackupTombstone> {
        if (element == null || element is JsonNull) return emptyList()
        val array = element as? JsonArray ?: throw damaged()
        val allowed = TABLES.toSet()
        val result = ArrayList<BackupTombstone>(array.size)
        for (item in array) {
            val obj = item as? JsonObject ?: throw damaged()
            val tableName = (obj["tableName"] as? JsonPrimitive)
                ?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
                ?: throw damaged()
            if (tableName !in allowed) throw damaged()
            val rowKey = (obj["rowKey"] as? JsonPrimitive)
                ?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
                ?: throw damaged()
            val deletedAt = (obj["deletedAtEpochMillis"] as? JsonPrimitive)
                ?.takeIf { !it.isString }?.longOrNull
                ?.takeIf { it >= 0 }
                ?: throw damaged()
            result.add(BackupTombstone(tableName, rowKey, deletedAt))
        }
        return result
    }

    internal fun scalarOrNull(value: JsonElement): Any? {
        if (value is JsonNull) return null
        val primitive = value as? JsonPrimitive ?: throw damaged()
        return when {
            primitive.isString -> primitive.content
            primitive.content == "true" -> 1L
            primitive.content == "false" -> 0L
            else -> {
                val longValue = primitive.content.toLongOrNull()
                if (longValue != null) longValue else primitive.content.toDoubleOrNull()
                    ?: throw damaged()
            }
        }
    }
}

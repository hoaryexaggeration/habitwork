package com.habitwork.app.data.backup

import com.habitwork.app.domain.backup.BackupErrorKind
import com.habitwork.app.domain.backup.BackupException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import java.security.MessageDigest

data class BackupPayload(
    val schemaVersion: Int,
    val createdAt: String?,
    val appVersion: String?,
    val tables: Map<String, List<Map<String, JsonElement>>>,
)

object BackupPayloadCodec {
    const val SCHEMA_VERSION = 1
    const val MAX_BYTES = 10 * 1024 * 1024

    val TABLES: List<String> = listOf(
        "habits",
        "habit_recurrences",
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
        "journal_entries",
    )

    // Insert order respects Room foreign keys: parents before children.
    val INSERT_ORDER: List<String> = listOf(
        "habits",
        "habit_recurrences",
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
    ): ByteArray {
        val tableObject = LinkedHashMap<String, JsonElement>()
        for (name in TABLES) {
            val rows = tables[name] ?: emptyList()
            tableObject[name] = JsonArray(rows.map { row -> JsonObject(row) })
        }
        val root = JsonObject(
            linkedMapOf(
                "schemaVersion" to JsonPrimitive(SCHEMA_VERSION),
                "createdAt" to JsonPrimitive(createdAt),
                "appVersion" to JsonPrimitive(appVersion),
                "tables" to JsonObject(tableObject),
            )
        )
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
        if (tablesElement.keys != TABLES.toSet()) throw damaged()
        val tables = LinkedHashMap<String, List<Map<String, JsonElement>>>()
        for (name in TABLES) {
            val array = tablesElement[name] as? JsonArray ?: throw damaged()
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
        val createdAt = (root["createdAt"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        val appVersion = (root["appVersion"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        return BackupPayload(
            schemaVersion = version,
            createdAt = createdAt,
            appVersion = appVersion,
            tables = tables,
        )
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

package com.habitwork.app.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.TestApplication
import com.habitwork.app.core.time.AppClock
import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.core.time.TimeProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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
import java.io.File
import java.time.Instant
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
class Migration13To14Test {

    private lateinit var context: Context
    private lateinit var originalProvider: TimeProvider
    private val dbName = "habitwork-migration-13-to-14-test.db"
    private val nowInstant = Instant.parse("2026-05-10T09:00:00Z")

    @Before
    fun setUp() {
        originalProvider = AppClock.provider
        AppClock.provider = FixedTimeProvider(nowInstant, ZoneId.of("UTC"))
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(dbName)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(dbName)
        AppClock.provider = originalProvider
    }

    private fun openCurrentDatabase(): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(*Migrations.ALL)
            .allowMainThreadQueries()
            .build()

    private fun schema13File(): File {
        val candidates = listOf(
            File("schemas/com.habitwork.app.data.db.AppDatabase/13.json"),
            File("app/schemas/com.habitwork.app.data.db.AppDatabase/13.json"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: error("Schema 13.json not found in ${candidates.map { it.absolutePath }}")
    }

    /** Builds a version 13 database from the exported Room schema 13.json. */
    private fun createV13Database() {
        val file = context.getDatabasePath(dbName)
        file.parentFile?.mkdirs()
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            val root = Json.parseToJsonElement(schema13File().readText()).jsonObject
            val database = root.getValue("database").jsonObject
            database.getValue("entities").jsonArray.forEach { element ->
                val entity = element.jsonObject
                val table = entity.getValue("tableName").jsonPrimitive.content
                val createSql = entity.getValue("createSql").jsonPrimitive.content
                    .replace("\${TABLE_NAME}", table)
                db.execSQL(createSql)
                entity["indices"]?.jsonArray?.forEach { index ->
                    val indexSql = index.jsonObject.getValue("createSql").jsonPrimitive.content
                        .replace("\${TABLE_NAME}", table)
                    db.execSQL(indexSql)
                }
            }
            database.getValue("setupQueries").jsonArray.forEach { query ->
                db.execSQL(query.jsonPrimitive.content)
            }
            db.execSQL(
                "INSERT INTO habits (id, name, kind, state, streakStartEpochMillis, " +
                    "currentStreakMillis, longestStreakMillis, relapseCount, iconName, createdAt) " +
                    "VALUES (?,?,?,?,?,?,?,?,?,?)",
                arrayOf(
                    1L, "Legacy habit", "ROUTINE", "ACTIVE",
                    1780000000000L, 1780000100000L, 1790000000000L, 2,
                    "book", 1780000200L,
                ),
            )
            db.version = 13
        } finally {
            db.close()
        }
    }

    @Test
    fun migration13To14KeepsHabitsActiveAndAddsArchiveColumns() = runBlocking {
        createV13Database()
        val room = openCurrentDatabase()
        try {
            val version = room.openHelper.readableDatabase.query("PRAGMA user_version").use {
                it.moveToFirst()
                it.getInt(0)
            }
            assertEquals(14, version)

            val habit = room.habitDao().allSnapshot().single()
            assertEquals("Legacy habit", habit.name)
            assertEquals(HabitKind.ROUTINE, habit.kind)
            assertFalse(habit.archived)
            assertNull(habit.archivedAtEpochMillis)

            // Active flow contains the migrated habit, archived flow is empty.
            assertEquals(listOf(1L), room.habitDao().observeActive().firstValue().map { it.id })
            assertTrue(room.habitDao().observeArchived().firstValue().isEmpty())

            // New archive fields round-trip through Room.
            room.habitDao().update(habit.copy(archived = true, archivedAtEpochMillis = 1234L))
            val archived = room.habitDao().observeArchived().firstValue().single()
            assertTrue(archived.archived)
            assertEquals(1234L, archived.archivedAtEpochMillis)
            assertTrue(room.habitDao().observeActive().firstValue().isEmpty())
        } finally {
            room.close()
        }
    }

    @Test
    fun migration13To14ReopensWithoutDataLoss() = runBlocking {
        createV13Database()
        val first = openCurrentDatabase()
        try {
            first.habitDao().update(
                first.habitDao().allSnapshot().single()
                    .copy(archived = true, archivedAtEpochMillis = 42L)
            )
        } finally {
            first.close()
        }
        val reopened = openCurrentDatabase()
        try {
            val habit = reopened.habitDao().allSnapshot().single()
            assertTrue(habit.archived)
            assertEquals(42L, habit.archivedAtEpochMillis)
        } finally {
            reopened.close()
        }
    }

    private suspend fun <T> kotlinx.coroutines.flow.Flow<T>.firstValue(): T = first()

}

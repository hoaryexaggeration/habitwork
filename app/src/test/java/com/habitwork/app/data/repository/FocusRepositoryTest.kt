package com.habitwork.app.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.TestApplication
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.TaskEntity
import com.habitwork.app.domain.focus.FocusPhase
import com.habitwork.app.domain.focus.FocusSession
import com.habitwork.app.domain.focus.FocusSessionKind
import com.habitwork.app.domain.focus.FocusSessionStatus
import com.habitwork.app.domain.repository.FocusRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
class FocusRepositoryTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repository: FocusRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = RoomFocusRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun session(
        status: FocusSessionStatus = FocusSessionStatus.RUNNING,
        linkedTaskId: Long? = null,
        linkedHabitId: Long? = null,
    ) = FocusSession(
        kind = FocusSessionKind.COUNTDOWN,
        status = status,
        focusSeconds = 60,
        breakSeconds = 0,
        rounds = 1,
        currentRound = 1,
        currentPhase = FocusPhase.FOCUS,
        focusElapsedMillis = 0,
        elapsedMillis = 0,
        phaseElapsedMillis = 0,
        timezoneId = "UTC",
        startedAtEpochMillis = 1000,
        lastResumedAtEpochMillis = 1000,
        lastResumedElapsedRealtime = 500,
        lastBootCount = 3,
        linkedTaskId = linkedTaskId,
        linkedHabitId = linkedHabitId,
    )

    @Test
    fun insertReadUpdateAndObserveActive() = runBlocking {
        val id = repository.insertSession(session())
        val stored = repository.getSession(id)
        assertNotNull(stored)
        assertEquals(FocusSessionStatus.RUNNING, stored!!.status)
        assertNotNull(repository.getActiveSessionSnapshot())
        assertEquals(id, repository.observeActiveSession().first()!!.id)
        assertEquals(1, repository.observeAllSessions().first().size)

        repository.updateSession(stored.copy(status = FocusSessionStatus.COMPLETED, endedAtEpochMillis = 5000))
        assertNull(repository.getActiveSessionSnapshot())
        assertEquals(FocusSessionStatus.COMPLETED, repository.getSession(id)!!.status)
        assertEquals(1, repository.observeAllSessions().first().size)
    }

    @Test
    fun deleteRemovesSession() = runBlocking {
        val id = repository.insertSession(session())
        repository.deleteSession(id)
        assertNull(repository.getSession(id))
        assertTrue(repository.getAllSessionsSnapshot().isEmpty())
    }

    @Test
    fun taskDeleteClearsTaskLinkAndKeepsSession() = runBlocking {
        val taskId = db.taskDao().insert(TaskEntity(title = "Write", dayKey = "2026-12-20"))
        val id = repository.insertSession(session(linkedTaskId = taskId))
        db.taskDao().delete(taskId)
        val stored = repository.getSession(id)!!
        assertNull(stored.linkedTaskId)
        assertEquals(60, stored.focusSeconds)
    }

    @Test
    fun habitDeleteClearsHabitLinkAndKeepsSession() = runBlocking {
        val habitId = db.habitDao().insert(HabitEntity(name = "Read", kind = HabitKind.ROUTINE))
        val id = repository.insertSession(session(linkedHabitId = habitId))
        db.habitDao().delete(habitId)
        val stored = repository.getSession(id)!!
        assertNull(stored.linkedHabitId)
        assertEquals(60, stored.focusSeconds)
    }
}

package com.habitwork.app.domain.usecase.focus

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.TestApplication
import com.habitwork.app.core.time.ElapsedRealtimeProvider
import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.HabitEntity
import com.habitwork.app.data.db.HabitKind
import com.habitwork.app.data.db.TaskEntity
import com.habitwork.app.data.db.TaskStatus
import com.habitwork.app.data.repository.HabitRepository as RoomHabitRepository
import com.habitwork.app.data.repository.RoomFocusRepository
import com.habitwork.app.data.repository.TaskRepository as RoomTaskRepository
import com.habitwork.app.domain.focus.FocusPhase
import com.habitwork.app.domain.focus.FocusSession
import com.habitwork.app.domain.focus.FocusSessionConfig
import com.habitwork.app.domain.focus.FocusSessionKind
import com.habitwork.app.domain.focus.FocusSessionStatus
import com.habitwork.app.domain.focus.FocusTimerScheduler
import com.habitwork.app.domain.repository.FocusRepository
import com.habitwork.app.domain.repository.HabitRepository
import com.habitwork.app.domain.repository.TaskRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
class FocusUseCasesTest {

    private class FakeElapsed(var elapsed: Long = 10_000L, var boot: Int? = 7) : ElapsedRealtimeProvider {
        override fun elapsedRealtimeMillis(): Long = elapsed
        override fun bootCount(): Int? = boot
        fun advance(ms: Long) { elapsed += ms }
    }

    private class FakeScheduler : FocusTimerScheduler {
        val synced = mutableListOf<FocusSession?>()
        val phaseAlerts = mutableListOf<FocusSession>()
        override suspend fun sync(session: FocusSession?) {
            synced += session
        }
        override suspend fun notifyPhaseEnded(session: FocusSession) {
            phaseAlerts += session
        }
    }

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repository: FocusRepository
    private lateinit var taskRepository: TaskRepository
    private lateinit var habitRepository: HabitRepository
    private lateinit var elapsed: FakeElapsed
    private lateinit var scheduler: FakeScheduler
    private val time = FixedTimeProvider(Instant.parse("2026-12-20T12:00:00Z"), ZoneId.of("UTC"))

    private lateinit var start: StartFocusSessionUseCase
    private lateinit var pause: PauseFocusSessionUseCase
    private lateinit var resume: ResumeFocusSessionUseCase
    private lateinit var skip: SkipFocusSessionUseCase
    private lateinit var complete: CompleteFocusSessionUseCase
    private lateinit var cancel: CancelFocusSessionUseCase
    private lateinit var recover: RecoverFocusSessionUseCase
    private lateinit var checkpoint: CheckpointFocusSessionUseCase
    private lateinit var updateLink: UpdateFocusSessionLinkUseCase
    private lateinit var resolvePrompt: ResolveFocusPromptUseCase
    private lateinit var statistics: GetFocusStatisticsUseCase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = RoomFocusRepository(db)
        taskRepository = RoomTaskRepository(db)
        habitRepository = RoomHabitRepository(db)
        elapsed = FakeElapsed()
        scheduler = FakeScheduler()
        start = StartFocusSessionUseCase(repository, taskRepository, habitRepository, time, elapsed, scheduler)
        pause = PauseFocusSessionUseCase(repository, time, elapsed, scheduler)
        resume = ResumeFocusSessionUseCase(repository, time, elapsed, scheduler)
        skip = SkipFocusSessionUseCase(repository, time, elapsed, scheduler)
        complete = CompleteFocusSessionUseCase(repository, time, elapsed, scheduler)
        cancel = CancelFocusSessionUseCase(repository, time, elapsed, scheduler)
        recover = RecoverFocusSessionUseCase(repository, time, elapsed, scheduler)
        checkpoint = CheckpointFocusSessionUseCase(repository, time, elapsed)
        updateLink = UpdateFocusSessionLinkUseCase(repository, taskRepository, habitRepository, scheduler)
        resolvePrompt = ResolveFocusPromptUseCase(repository)
        statistics = GetFocusStatisticsUseCase(repository, time)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun config(
        kind: FocusSessionKind = FocusSessionKind.COUNTDOWN,
        focusSeconds: Int = 60,
        breakSeconds: Int = 0,
        rounds: Int = 1,
    ) = FocusSessionConfig(kind, focusSeconds, breakSeconds, rounds)

    private suspend fun task(archived: Boolean = false): Long {
        val id = taskRepository.insertTask(TaskEntity(title = "Write report", dayKey = "2026-12-20"))
        if (archived) {
            taskRepository.updateTask(taskRepository.getTask(id)!!.copy(archived = true))
        }
        return id
    }

    private suspend fun habit(kind: HabitKind = HabitKind.ROUTINE): Long =
        habitRepository.insertHabit(HabitEntity(name = "Read", kind = kind))

    private fun advance(ms: Long) {
        elapsed.advance(ms)
        time.setInstant(time.nowInstant().plusMillis(ms))
    }

    @Test
    fun startPersistsRunningSessionAndSyncs() = runBlocking {
        val session = start(config())
        assertTrue(session.id > 0)
        assertEquals(FocusSessionStatus.RUNNING, session.status)
        assertEquals(FocusSessionStatus.RUNNING, repository.getActiveSessionSnapshot()!!.status)
        assertNotNull(scheduler.synced.last())
        assertEquals("UTC", session.timezoneId)
    }

    @Test
    fun startRejectsSecondActiveSession() = runBlocking {
        start(config())
        assertThrows(IllegalStateException::class.java) {
            runBlocking { start(config()) }
        }
        Unit
    }

    @Test
    fun startValidatesTaskAndHabitLinks() = runBlocking {
        val archivedTask = task(archived = true)
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { start(config(), linkedTaskId = archivedTask) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { start(config(), linkedTaskId = 999L) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { start(config(), linkedHabitId = 999L) }
        }
        val abstinence = habit(HabitKind.ABSTINENCE)
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { start(config(FocusSessionKind.HABIT, 60), linkedHabitId = abstinence) }
        }
        val routine = habit()
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { start(config(FocusSessionKind.COUNTDOWN, 60), linkedHabitId = routine) }
        }
        val taskId = task()
        val session = start(config(FocusSessionKind.HABIT, 60), linkedTaskId = taskId, linkedHabitId = routine)
        assertEquals(taskId, session.linkedTaskId)
        assertEquals(routine, session.linkedHabitId)
    }

    @Test
    fun pauseAndResumeTrackInterruptionsAndScheduler() = runBlocking {
        start(config())
        advance(10_000L)
        val paused = pause()
        assertEquals(FocusSessionStatus.PAUSED, paused.status)
        assertEquals(1, paused.interruptionCount)
        assertEquals(10_000L, paused.phaseElapsedMillis)
        assertEquals(FocusSessionStatus.PAUSED, scheduler.synced.last()!!.status)

        advance(600_000L)
        val resumed = resume()
        assertEquals(FocusSessionStatus.RUNNING, resumed.status)
        assertEquals(10_000L, resumed.phaseElapsedMillis)
        assertEquals(FocusSessionStatus.RUNNING, scheduler.synced.last()!!.status)
    }

    @Test
    fun skipMovesThroughPomodoroPhasesAndCompletes() = runBlocking {
        start(config(FocusSessionKind.POMODORO, focusSeconds = 10, breakSeconds = 5, rounds = 2))
        advance(4_000L)
        val breakPhase = skip()
        assertEquals(FocusPhase.BREAK, breakPhase.currentPhase)
        assertEquals(1, breakPhase.currentRound)
        assertEquals(4_000L, breakPhase.focusElapsedMillis)

        advance(2_000L)
        val secondFocus = skip()
        assertEquals(FocusPhase.FOCUS, secondFocus.currentPhase)
        assertEquals(2, secondFocus.currentRound)

        advance(6_000L)
        val done = skip()
        assertEquals(FocusSessionStatus.COMPLETED, done.status)
        assertEquals(10_000L, done.focusElapsedMillis)
        assertNull(repository.getActiveSessionSnapshot())
    }

    @Test
    fun completeAndCancelReleaseActiveSession() = runBlocking {
        start(config())
        advance(15_000L)
        val completed = complete()
        assertEquals(FocusSessionStatus.COMPLETED, completed.status)
        assertEquals(15_000L, completed.focusElapsedMillis)
        assertNull(repository.getActiveSessionSnapshot())

        start(config())
        advance(5_000L)
        val cancelled = cancel()
        assertEquals(FocusSessionStatus.CANCELLED, cancelled.status)
        assertEquals(5_000L, cancelled.focusElapsedMillis)
        assertNull(repository.getActiveSessionSnapshot())
        assertEquals(FocusSessionStatus.CANCELLED, scheduler.synced.last()!!.status)
    }

    @Test
    fun completingLinkedSessionDoesNotAutoCompleteTaskOrHabit() = runBlocking {
        val taskId = task()
        val habitId = habit()
        start(config(FocusSessionKind.HABIT, 60), linkedTaskId = taskId, linkedHabitId = habitId)
        advance(60_000L)
        val completed = complete()
        assertEquals(FocusSessionStatus.COMPLETED, completed.status)
        assertEquals(TaskStatus.PENDING, taskRepository.getTask(taskId)!!.status)
        assertTrue(db.habitHistoryDao().completionsFor(habitId).isEmpty())
    }

    @Test
    fun checkpointSavesMonotonicElapsedWithoutResyncingPlatform() = runBlocking {
        start(config())
        advance(15_000L)
        val syncCount = scheduler.synced.size
        val saved = checkpoint()!!
        assertEquals(15_000L, saved.phaseElapsedMillis)
        assertEquals(15_000L, repository.getActiveSessionSnapshot()!!.phaseElapsedMillis)
        assertEquals(syncCount, scheduler.synced.size)
    }

    @Test
    fun processDeathSameBootRecoveryKeepsTime() = runBlocking {
        val started = start(config())
        advance(30_000L)
        val recovered = recover()!!
        assertEquals(started.id, recovered.id)
        assertEquals(FocusSessionStatus.RUNNING, recovered.status)
        assertEquals(30_000L, recovered.phaseElapsedMillis)
        assertFalse(recovered.pausedAfterReboot)
        assertEquals(FocusSessionStatus.RUNNING, scheduler.synced.last()!!.status)
    }

    @Test
    fun rebootRecoveryPausesSessionWithFlag() = runBlocking {
        start(config())
        advance(45_000L)
        elapsed.boot = 8
        val recovered = recover()!!
        assertEquals(FocusSessionStatus.PAUSED, recovered.status)
        assertTrue(recovered.pausedAfterReboot)
        assertEquals(0L, recovered.phaseElapsedMillis)
        assertEquals(FocusSessionStatus.PAUSED, repository.getActiveSessionSnapshot()!!.status)
        assertEquals(FocusSessionStatus.PAUSED, scheduler.synced.last()!!.status)
    }

    @Test
    fun recoverReturnsNullWhenNoActiveSession() = runBlocking {
        assertNull(recover())
    }

    @Test
    fun updateLinkValidatesAndPersists() = runBlocking {
        val taskId = task()
        val habitId = habit()
        start(config(FocusSessionKind.HABIT, 60))
        val updated = updateLink(taskId, habitId)
        assertEquals(taskId, updated.linkedTaskId)
        assertEquals(habitId, updated.linkedHabitId)
        assertEquals(taskId, repository.getActiveSessionSnapshot()!!.linkedTaskId)
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { updateLink(999L, null) }
        }
        Unit
    }

    @Test
    fun completionPromptStaysUntilResolved() = runBlocking {
        val taskId = task()
        start(config(FocusSessionKind.HABIT, 60), linkedTaskId = taskId)
        advance(60_000L)
        val completed = complete()
        assertFalse(completed.promptResolved)
        assertEquals(taskId, completed.linkedTaskId)
        assertFalse(repository.getSession(completed.id)!!.promptResolved)

        resolvePrompt(completed.id)
        assertTrue(repository.getSession(completed.id)!!.promptResolved)

        resolvePrompt(completed.id)
        assertTrue(repository.getSession(completed.id)!!.promptResolved)
    }

    @Test
    fun statisticsCountCompletedSessionsOnly() = runBlocking {
        start(config())
        advance(30_000L)
        complete()
        start(config())
        advance(20_000L)
        cancel()
        val stats = statistics()
        assertEquals(1, stats.completedSessions)
        assertEquals(30_000L, stats.totalFocusMillis)
        assertEquals(30_000L, stats.todayFocusMillis)
        assertEquals(0, stats.totalInterruptions)
    }
}

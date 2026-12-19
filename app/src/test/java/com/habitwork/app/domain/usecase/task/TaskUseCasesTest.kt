package com.habitwork.app.domain.usecase.task

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.TestApplication
import com.habitwork.app.core.time.AppClock
import com.habitwork.app.core.time.FixedTimeProvider
import com.habitwork.app.data.db.AppDatabase
import com.habitwork.app.data.db.TaskEntity
import com.habitwork.app.data.db.TaskEventEntity
import com.habitwork.app.data.db.TaskStatus
import com.habitwork.app.data.db.TaskSubtaskEntity
import com.habitwork.app.data.repository.TaskRepository
import com.habitwork.app.domain.task.TaskEventType
import com.habitwork.app.domain.task.TaskPriority
import com.habitwork.app.domain.task.TaskRecurrenceKind
import com.habitwork.app.domain.task.TaskReminderScheduler
import kotlinx.coroutines.flow.first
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
class TaskUseCasesTest {

    private class FakeTaskReminderScheduler : TaskReminderScheduler {
        val scheduled = mutableListOf<Long>()
        val cancelled = mutableListOf<Long>()

        override suspend fun schedule(task: TaskEntity) {
            scheduled += task.id
        }

        override suspend fun cancel(taskId: Long) {
            cancelled += taskId
        }

        override suspend fun rescheduleAll() = Unit
    }

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repository: TaskRepository
    private lateinit var scheduler: FakeTaskReminderScheduler
    private lateinit var create: CreateTaskUseCase
    private lateinit var update: UpdateTaskUseCase
    private lateinit var complete: CompleteTaskUseCase
    private lateinit var skip: SkipTaskUseCase
    private lateinit var reopen: ReopenTaskUseCase
    private lateinit var defer: DeferTaskUseCase
    private lateinit var archive: ArchiveTaskUseCase
    private lateinit var delete: DeleteTaskUseCase
    private lateinit var addSubtask: AddSubtaskUseCase
    private lateinit var toggleSubtask: ToggleSubtaskUseCase
    private lateinit var deleteSubtask: DeleteSubtaskUseCase
    private lateinit var createList: CreateTaskListUseCase
    private lateinit var updateList: UpdateTaskListUseCase
    private lateinit var deleteList: DeleteTaskListUseCase
    private val time = FixedTimeProvider(Instant.parse("2026-05-10T09:00:00Z"), ZoneId.of("UTC"))

    @Before
    fun setUp() {
        AppClock.provider = time
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = TaskRepository(db)
        scheduler = FakeTaskReminderScheduler()
        create = CreateTaskUseCase(repository, scheduler, time)
        update = UpdateTaskUseCase(repository, scheduler)
        complete = CompleteTaskUseCase(repository, scheduler, time)
        skip = SkipTaskUseCase(repository, scheduler, time)
        reopen = ReopenTaskUseCase(repository, scheduler, time)
        defer = DeferTaskUseCase(repository, scheduler, time)
        archive = ArchiveTaskUseCase(repository, scheduler, time)
        delete = DeleteTaskUseCase(repository, scheduler)
        addSubtask = AddSubtaskUseCase(repository, time)
        toggleSubtask = ToggleSubtaskUseCase(repository)
        deleteSubtask = DeleteSubtaskUseCase(repository)
        createList = CreateTaskListUseCase(repository, time)
        updateList = UpdateTaskListUseCase(repository)
        deleteList = DeleteTaskListUseCase(repository)
    }

    @After
    fun tearDown() {
        db.close()
        AppClock.reset()
    }

    private fun task(
        title: String = "Task",
        dayKey: String = "2026-05-10",
        recurrenceKind: TaskRecurrenceKind = TaskRecurrenceKind.NONE,
        intervalDays: Int = 1,
        reminderHour: Int? = null,
        reminderMinute: Int? = null,
    ) = TaskEntity(
        title = title,
        dayKey = dayKey,
        priority = TaskPriority.MEDIUM,
        tags = " work, Home, work ",
        recurrenceKind = recurrenceKind,
        recurrenceIntervalDays = intervalDays,
        reminderHour = reminderHour,
        reminderMinute = reminderMinute,
    )

    @Test
    fun createNormalizesTaskAndSchedulesReminder() = runBlocking {
        val id = create(task(reminderHour = 10, reminderMinute = 30), subtasks = listOf("A", " ", "B"))
        val saved = repository.getTask(id)!!

        assertEquals("Task", saved.title)
        assertEquals("work,Home", saved.tags)
        assertEquals(TaskPriority.MEDIUM, saved.priority)
        assertEquals(TaskStatus.PENDING, saved.status)
        assertFalse(saved.archived)
        assertEquals(listOf("A", "B"), repository.getSubtasksForTask(id).map { it.title })
        assertEquals(listOf(id), scheduler.scheduled)
    }

    @Test
    fun createRejectsBlankTitleAndInvalidTime() {
        runBlocking {
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { create(task(title = "  ")) }
            }
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { create(task(reminderHour = 25, reminderMinute = 0)) }
            }
        }
    }

    @Test
    fun completeRecurringTaskCreatesOneNextOccurrence() = runBlocking {
        val id = create(
            task(
                dayKey = "2026-05-10",
                recurrenceKind = TaskRecurrenceKind.DAILY,
                reminderHour = 10,
                reminderMinute = 0,
            )
        )
        val original = repository.getTask(id)!!
        val nextId = complete(original)

        assertNotNull(nextId)
        val done = repository.getTask(id)!!
        assertEquals(TaskStatus.DONE, done.status)
        assertNotNull(done.completedAtEpochMillis)
        assertNotNull(done.recurrenceSeriesId)
        assertEquals(listOf(TaskEventType.COMPLETED), repository.getEventsForTask(id).map { it.type })
        assertTrue(id in scheduler.cancelled)

        val next = repository.getTask(nextId!!)!!
        assertEquals("2026-05-11", next.dayKey)
        assertEquals(TaskStatus.PENDING, next.status)
        assertEquals(done.recurrenceSeriesId, next.recurrenceSeriesId)
        assertNull(next.completedAtEpochMillis)
        assertTrue(nextId in scheduler.scheduled)

        assertEquals(2, repository.getAllTasksSnapshot().size)
        assertNull(complete(done))
        assertEquals(2, repository.getAllTasksSnapshot().size)
    }

    @Test
    fun recurrenceGenerationDoesNotDuplicateExistingNextOccurrence() = runBlocking {
        val id = create(task(dayKey = "2026-05-10", recurrenceKind = TaskRecurrenceKind.DAILY))
        val original = repository.getTask(id)!!
        val seriesId = "series-1"
        repository.updateTask(original.copy(recurrenceSeriesId = seriesId))
        val existingNextId = repository.insertTask(
            original.copy(id = 0, dayKey = "2026-05-11", recurrenceSeriesId = seriesId)
        )

        val resultId = complete(repository.getTask(id)!!)

        assertEquals(existingNextId, resultId)
        assertEquals(2, repository.getAllTasksSnapshot().size)
    }

    @Test
    fun skipRecordsEventCancelsReminderAndAdvancesSeries() = runBlocking {
        val id = create(
            task(
                recurrenceKind = TaskRecurrenceKind.WEEKDAYS,
                reminderHour = 10,
                reminderMinute = 0,
            )
        )
        val nextId = skip(repository.getTask(id)!!)

        assertEquals(TaskStatus.SKIPPED, repository.getTask(id)!!.status)
        assertNotNull(repository.getTask(id)!!.skippedAtEpochMillis)
        assertEquals(listOf(TaskEventType.SKIPPED), repository.getEventsForTask(id).map { it.type })
        assertTrue(id in scheduler.cancelled)
        assertEquals("2026-05-11", repository.getTask(nextId!!)!!.dayKey)
    }

    @Test
    fun reopenClearsCompletionAndRecordsEvent() = runBlocking {
        val id = create(task(reminderHour = 10, reminderMinute = 0))
        scheduler.scheduled.clear()
        scheduler.cancelled.clear()
        complete(repository.getTask(id)!!)
        reopen(repository.getTask(id)!!)

        val reopened = repository.getTask(id)!!
        assertEquals(TaskStatus.PENDING, reopened.status)
        assertNull(reopened.completedAtEpochMillis)
        assertEquals(
            listOf(TaskEventType.REOPENED, TaskEventType.COMPLETED),
            repository.getEventsForTask(id).map { it.type },
        )
        assertTrue(id in scheduler.cancelled)
        assertTrue(id in scheduler.scheduled)
    }

    @Test
    fun deferMovesTaskAndRecordsHistory() = runBlocking {
        val id = create(task(reminderHour = 10, reminderMinute = 0))
        val deferred = defer(repository.getTask(id)!!, "2026-05-12")

        assertEquals("2026-05-12", deferred.dayKey)
        assertEquals(TaskStatus.PENDING, deferred.status)
        val event = repository.getEventsForTask(id).single()
        assertEquals(TaskEventType.DEFERRED, event.type)
        assertEquals("2026-05-10", event.fromDayKey)
        assertEquals("2026-05-12", event.toDayKey)
        assertTrue(id in scheduler.scheduled)
    }

    @Test
    fun deferRejectsCompletedTask() {
        runBlocking {
            val id = create(task())
            complete(repository.getTask(id)!!)
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { defer(repository.getTask(id)!!, "2026-05-12") }
            }
        }
    }

    @Test
    fun archiveHidesTaskAndRestoreBringsItBack() = runBlocking {
        val id = create(task(reminderHour = 10, reminderMinute = 0))
        scheduler.scheduled.clear()
        scheduler.cancelled.clear()
        archive(repository.getTask(id)!!, archived = true)

        assertTrue(repository.observeTasksForDay("2026-05-10").first().isEmpty())
        assertTrue(repository.getTask(id)!!.archived)
        assertTrue(id in scheduler.cancelled)
        assertTrue(scheduler.scheduled.isEmpty())

        archive(repository.getTask(id)!!, archived = false)
        assertEquals(1, repository.observeTasksForDay("2026-05-10").first().size)
        assertFalse(repository.getTask(id)!!.archived)
        assertEquals(
            listOf(TaskEventType.UNARCHIVED, TaskEventType.ARCHIVED),
            repository.getEventsForTask(id).map { it.type },
        )
        assertTrue(id in scheduler.scheduled)
    }

    @Test
    fun subtasksToggleAndDeleteAndCascadeWithTask() = runBlocking {
        val id = create(task())
        val subtaskId = addSubtask(id, "Step one")
        val subtask = repository.getSubtasksForTask(id).single()
        assertEquals("Step one", subtask.title)

        toggleSubtask(subtask)
        assertTrue(repository.getSubtasksForTask(id).single().done)

        val secondId = addSubtask(id, "Step two")
        deleteSubtask(secondId)
        assertEquals(1, repository.getSubtasksForTask(id).size)

        delete(id)
        assertNull(repository.getTask(id))
        assertTrue(repository.getSubtasksForTask(id).isEmpty())
        assertTrue(id in scheduler.cancelled)
        assertTrue(subtaskId > 0)
    }

    @Test
    fun deletingListMovesTasksToInbox() = runBlocking {
        val listId = createList("Work")
        assertEquals("Work", repository.getList(listId)!!.name)
        updateList(repository.getList(listId)!!.copy(name = "Office"))
        assertEquals("Office", repository.getList(listId)!!.name)

        val taskId = create(task().copy(listId = listId))
        assertEquals(listId, repository.getTask(taskId)!!.listId)

        deleteList(listId)
        assertNull(repository.getList(listId))
        assertNull(repository.getTask(taskId)!!.listId)
        assertEquals(1, repository.getAllTasksSnapshot().size)
    }

    @Test
    fun updateTaskSchedulesOrCancelsReminder() = runBlocking {
        val id = create(task())
        assertTrue(scheduler.scheduled.isEmpty())

        val saved = repository.getTask(id)!!
        val updated = update(saved.copy(reminderHour = 8, reminderMinute = 15))
        assertEquals(8, updated.reminderHour)
        assertEquals(listOf(id), scheduler.scheduled)

        update(updated.copy(reminderHour = null, reminderMinute = null))
        assertTrue(id in scheduler.cancelled)
    }
}

package com.habitwork.app.calendar.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.habitwork.app.AppContainer
import com.habitwork.app.HabitWorkApp
import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.TaskEntity
import com.habitwork.app.data.db.TaskListEntity
import com.habitwork.app.domain.calendar.CalendarEvent
import com.habitwork.app.domain.calendar.CalendarItem
import com.habitwork.app.domain.calendar.CalendarItemProjector
import com.habitwork.app.domain.calendar.CalendarOccurrenceExpander
import com.habitwork.app.domain.calendar.CalendarTaskInput
import com.habitwork.app.domain.calendar.CalendarFocusInput
import com.habitwork.app.domain.calendar.CalendarHabitInput
import com.habitwork.app.domain.habit.WeekdayCodec
import com.habitwork.app.domain.usecase.calendar.CreateCalendarEventUseCase
import com.habitwork.app.domain.usecase.calendar.DeleteCalendarEventUseCase
import com.habitwork.app.domain.usecase.calendar.UpdateCalendarEventUseCase
import com.habitwork.app.util.DateUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

enum class CalendarViewType { MONTH, WEEK, DAY, AGENDA }

data class CalendarUiState(
    val viewType: CalendarViewType = CalendarViewType.MONTH,
    val anchorDayKey: String = DateUtils.todayKey(),
    val selectedDayKey: String = DateUtils.todayKey(),
    val items: List<CalendarItem> = emptyList(),
    val tasks: List<TaskEntity> = emptyList(),
    val events: List<CalendarEvent> = emptyList(),
    val isLoading: Boolean = true,
    val showEditor: Boolean = false,
    val editingEventId: Long? = null,
    val showDetails: Boolean = false,
    val detailsEventId: Long? = null,
    val showDeleteConfirm: Boolean = false,
    val error: String? = null,
)

class CalendarViewModel(private val container: AppContainer) : ViewModel() {
    private val repository = container.calendarRepository
    private val taskRepository = container.taskRepository
    private val habitRepository = container.habitRepository
    private val reminderRepository = container.reminderRepository
    private val focusRepository = container.focusRepository

    private val viewType = MutableStateFlow(CalendarViewType.MONTH)
    private val anchorDayKey = MutableStateFlow(DateUtils.todayKey())
    private val selectedDayKey = MutableStateFlow(DateUtils.todayKey())

    private val eventFlow = repository.observeAllEvents()
    private val taskFlow = taskRepository.observeAllTasks()
    private val listFlow = taskRepository.observeLists()
    private val habitFlow = habitRepository.allHabits
    private val reminderFlow = reminderRepository.allReminders
    private val focusFlow = focusRepository.observeAllSessions()

    val state: StateFlow<CalendarUiState> = combine(
        combine(eventFlow, taskFlow, listFlow) { events, tasks, lists -> Triple(events, tasks, lists) },
        focusFlow,
        combine(habitFlow, reminderFlow) { habits, reminders -> Pair(habits, reminders) },
        combine(viewType, anchorDayKey, selectedDayKey) { view, anchor, selected -> Triple(view, anchor, selected) },
    ) { data, sessions, habitsAndReminders, ui ->
        val (events, tasks, lists) = data
        val (habits, reminders) = habitsAndReminders
        val (view, anchor, selected) = ui
        val (rangeStart, rangeEnd) = rangeFor(view, anchor)
        val displayZone = ZoneId.systemDefault()
        val occurrences = CalendarOccurrenceExpander.expandAll(events, rangeStart, rangeEnd, displayZone)
        val listNameById = lists.associate { it.id to it.name }
        val taskInputs = tasks
            .filter { !it.archived }
            .map { task ->
                CalendarTaskInput(
                    id = task.id,
                    title = task.title,
                    dayKey = task.dayKey,
                    hour = task.hour,
                    minute = task.minute,
                    done = task.status.name == "DONE",
                    archived = task.archived,
                    listName = task.listId?.let { listNameById[it] },
                )
            }
        val habitInputs = reminders.mapNotNull { reminder ->
            val habit = habits.firstOrNull { it.id == reminder.habitId } ?: return@mapNotNull null
            CalendarHabitInput(
                reminderId = reminder.id,
                habitId = reminder.habitId,
                title = habit.name,
                hour = reminder.hour,
                minute = reminder.minute,
                weekdays = WeekdayCodec.decode(reminder.weekdays),
                enabled = reminder.enabled,
            )
        }
        val linkedTitles = tasks.associate { it.id to it.title }
        val focusInputs = sessions.mapNotNull { session ->
            if (session.status == com.habitwork.app.domain.focus.FocusSessionStatus.CANCELLED) return@mapNotNull null
            val startMillis = session.startedAtEpochMillis
            if (startMillis <= 0L) return@mapNotNull null
            val endMillis = session.endedAtEpochMillis ?: run {
                val planned = session.totalPlannedMillis
                val elapsed = session.elapsedMillis
                val dur = if (planned > 0L) planned else if (elapsed > 0L) elapsed else 5L * 60 * 1000
                startMillis + dur
            }
            val startZdt = java.time.Instant.ofEpochMilli(startMillis).atZone(displayZone)
            val endZdt = java.time.Instant.ofEpochMilli(endMillis).atZone(displayZone)
            CalendarFocusInput(
                sessionId = session.id,
                title = session.kind.title,
                startDayKey = startZdt.toLocalDate().format(TimeProvider.DAY_FORMATTER),
                startHour = startZdt.hour,
                startMinute = startZdt.minute,
                endDayKey = endZdt.toLocalDate().format(TimeProvider.DAY_FORMATTER),
                endHour = endZdt.hour,
                endMinute = endZdt.minute,
            )
        }
        val items = CalendarItemProjector.project(
            occurrences = occurrences,
            tasks = taskInputs,
            habitReminders = habitInputs,
            focusSessions = focusInputs,
            linkedTaskTitles = linkedTitles,
            rangeStartDayKey = rangeStart,
            rangeEndDayKey = rangeEnd,
        )
        CalendarUiState(
            viewType = view,
            anchorDayKey = anchor,
            selectedDayKey = selected,
            items = items,
            tasks = tasks,
            events = events,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CalendarUiState(),
    )

    fun setView(view: CalendarViewType) {
        viewType.value = view
    }

    fun setAnchor(dayKey: String) {
        anchorDayKey.value = dayKey
        selectedDayKey.value = dayKey
    }

    fun selectDay(dayKey: String) {
        selectedDayKey.value = dayKey
    }

    fun previous() {
        val date = DateUtils.parseDayKey(anchorDayKey.value)
        val next = when (viewType.value) {
            CalendarViewType.MONTH -> date.minusMonths(1)
            CalendarViewType.WEEK -> date.minusWeeks(1)
            CalendarViewType.DAY -> date.minusDays(1)
            CalendarViewType.AGENDA -> date.minusDays(7)
        }
        anchorDayKey.value = next.format(TimeProvider.DAY_FORMATTER)
        selectedDayKey.value = anchorDayKey.value
    }

    fun next() {
        val date = DateUtils.parseDayKey(anchorDayKey.value)
        val next = when (viewType.value) {
            CalendarViewType.MONTH -> date.plusMonths(1)
            CalendarViewType.WEEK -> date.plusWeeks(1)
            CalendarViewType.DAY -> date.plusDays(1)
            CalendarViewType.AGENDA -> date.plusDays(7)
        }
        anchorDayKey.value = next.format(TimeProvider.DAY_FORMATTER)
        selectedDayKey.value = anchorDayKey.value
    }

    fun today() {
        val today = DateUtils.todayKey()
        anchorDayKey.value = today
        selectedDayKey.value = today
    }

    private val editorState = MutableStateFlow(Pair(false, null as Long?))

    fun openEditorDialog(eventId: Long? = null) {
        editorState.value = Pair(true, eventId)
    }

    fun closeEditorDialog() {
        editorState.value = Pair(false, null)
    }

    val editorVisible: StateFlow<Boolean> = editorState.map { it.first }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    val editorEventId: StateFlow<Long?> = editorState.map { it.second }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val detailsState = MutableStateFlow(Pair(false, null as Long?))
    fun openDetails(eventId: Long) {
        detailsState.value = Pair(true, eventId)
    }
    fun closeDetails() {
        detailsState.value = Pair(false, null)
    }
    val detailsVisible: StateFlow<Boolean> = detailsState.map { it.first }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    val detailsEventId: StateFlow<Long?> = detailsState.map { it.second }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val deleteState = MutableStateFlow(false)
    fun requestDelete() { deleteState.value = true }
    fun cancelDelete() { deleteState.value = false }
    val deleteVisible: StateFlow<Boolean> = deleteState

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    fun clearError() { _error.value = null }

    fun saveEvent(event: CalendarEvent) {
        viewModelScope.launch {
            try {
                if (event.id == 0L) {
                    container.createCalendarEventUseCase(event)
                } else {
                    container.updateCalendarEventUseCase(event)
                }
                _error.value = null
                closeEditorDialog()
            } catch (e: Exception) {
                _error.value = e.message ?: "Could not save event"
            }
        }
    }

    fun deleteEvent(id: Long) {
        viewModelScope.launch {
            container.deleteCalendarEventUseCase(id)
            closeDetails()
            cancelDelete()
        }
    }

    fun eventById(id: Long): CalendarEvent? = state.value.events.firstOrNull { it.id == id }

    fun buildSystemCalendarIntent(event: CalendarEvent): android.content.Intent {
        val intent = android.content.Intent(android.content.Intent.ACTION_INSERT)
        intent.data = android.provider.CalendarContract.Events.CONTENT_URI
        intent.putExtra(android.provider.CalendarContract.Events.TITLE, event.title)
        intent.putExtra(android.provider.CalendarContract.Events.DESCRIPTION, event.notes)
        intent.putExtra(android.provider.CalendarContract.Events.EVENT_LOCATION, event.location)
        val zone = java.time.ZoneId.of(event.timezoneId)
        if (event.allDay) {
            val start = java.time.LocalDate.parse(event.startDayKey, TimeProvider.DAY_FORMATTER)
                .atStartOfDay(zone).toInstant().toEpochMilli()
            val end = java.time.LocalDate.parse(event.endDayKey, TimeProvider.DAY_FORMATTER)
                .plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            intent.putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
            intent.putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME, end)
            intent.putExtra(android.provider.CalendarContract.Events.ALL_DAY, true)
        } else {
            val startLocal = java.time.LocalDateTime.of(
                java.time.LocalDate.parse(event.startDayKey, TimeProvider.DAY_FORMATTER),
                java.time.LocalTime.of(event.startHour ?: 0, event.startMinute ?: 0),
            )
            val endLocal = java.time.LocalDateTime.of(
                java.time.LocalDate.parse(event.endDayKey, TimeProvider.DAY_FORMATTER),
                java.time.LocalTime.of(event.endHour ?: 0, event.endMinute ?: 0),
            )
            intent.putExtra(
                android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME,
                startLocal.atZone(zone).toInstant().toEpochMilli(),
            )
            intent.putExtra(
                android.provider.CalendarContract.EXTRA_EVENT_END_TIME,
                endLocal.atZone(zone).toInstant().toEpochMilli(),
            )
        }
        return intent
    }

    private fun rangeFor(view: CalendarViewType, anchor: String): Pair<String, String> {
        val date = DateUtils.parseDayKey(anchor)
        return when (view) {
            CalendarViewType.MONTH -> {
                val start = date.withDayOfMonth(1)
                val end = start.plusMonths(1).minusDays(1)
                start.format(TimeProvider.DAY_FORMATTER) to end.format(TimeProvider.DAY_FORMATTER)
            }
            CalendarViewType.WEEK -> {
                val start = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val end = start.plusDays(6)
                start.format(TimeProvider.DAY_FORMATTER) to end.format(TimeProvider.DAY_FORMATTER)
            }
            CalendarViewType.DAY -> anchor to anchor
            CalendarViewType.AGENDA -> {
                val end = date.plusDays(30)
                anchor to end.format(TimeProvider.DAY_FORMATTER)
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as HabitWorkApp
                CalendarViewModel(app.container)
            }
        }
    }
}
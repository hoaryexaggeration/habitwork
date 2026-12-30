package com.habitwork.app.calendar.ui

import androidx.compose.ui.res.stringResource
import com.habitwork.app.R
import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.data.db.TaskEntity
import com.habitwork.app.domain.calendar.CalendarEvent
import com.habitwork.app.domain.calendar.CalendarEventType
import com.habitwork.app.domain.calendar.CalendarItem
import com.habitwork.app.domain.calendar.CalendarOverlapLayout
import com.habitwork.app.domain.calendar.CalendarRecurrenceKind
import com.habitwork.app.ui.components.DuolingoButton
import com.habitwork.app.util.DateUtils
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import com.habitwork.app.ui.theme.HabitTints

@Composable
fun CalendarScreen(
    onBack: (() -> Unit)? = null,
    viewModel: CalendarViewModel = viewModel(factory = CalendarViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val editorVisible by viewModel.editorVisible.collectAsStateWithLifecycle()
    val editorEventId by viewModel.editorEventId.collectAsStateWithLifecycle()
    val detailsVisible by viewModel.detailsVisible.collectAsStateWithLifecycle()
    val detailsEventId by viewModel.detailsEventId.collectAsStateWithLifecycle()
    val deleteVisible by viewModel.deleteVisible.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        HabitTints.Forest,
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background,
                    )
                )
            )
            .statusBarsPadding()
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.streaks_back),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_calendar),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = stringResource(R.string.calendar_plan_your_time_with_ease),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            DuolingoButton(
                text = stringResource(R.string.calendar_new),
                onClick = { viewModel.openEditorDialog() },
                leadingIcon = Icons.Default.Add,
                horizontalPadding = 14.dp,
                verticalPadding = 8.dp,
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CalendarViewType.values().forEach { view ->
                FilterChip(
                    selected = state.viewType == view,
                    onClick = { viewModel.setView(view) },
                    label = { Text(view.name.lowercase().replaceFirstChar { it.uppercase() }) },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(onClick = { viewModel.previous() }) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = stringResource(R.string.calendar_previous))
                }
                Text(
                    text = headerText(state.viewType, state.anchorDayKey),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { viewModel.next() }) {
                    Icon(Icons.Default.ChevronRight, contentDescription = stringResource(R.string.calendar_next))
                }
                TextButton(onClick = { viewModel.today() }) {
                    Text(stringResource(R.string.streaks_today), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (error != null) {
            Text(
                text = error!!,
                color = MaterialTheme.colorScheme.error,
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        if (state.items.isEmpty() && !state.isLoading) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Text(
                    text = stringResource(R.string.calendar_no_items_in_this_view_tap_new_to_add_an_even),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        when (state.viewType) {
            CalendarViewType.MONTH -> MonthView(
                anchorDayKey = state.anchorDayKey,
                items = state.items,
                onDayClick = { dayKey ->
                    viewModel.setAnchor(dayKey)
                    viewModel.setView(CalendarViewType.DAY)
                },
            )
            CalendarViewType.WEEK -> WeekView(
                anchorDayKey = state.anchorDayKey,
                items = state.items,
                onDayClick = { dayKey ->
                    viewModel.setAnchor(dayKey)
                    viewModel.setView(CalendarViewType.DAY)
                },
            )
            CalendarViewType.DAY -> DayView(
                dayKey = state.anchorDayKey,
                items = state.items,
                onOpen = { id -> viewModel.openDetails(id) },
            )
            CalendarViewType.AGENDA -> AgendaView(
                items = state.items,
                onOpen = { id -> viewModel.openDetails(id) },
            )
        }
    }

    if (editorVisible) {
        EventEditorDialog(
            event = viewModel.eventById(editorEventId ?: 0L),
            tasks = state.tasks,
            onDismiss = { viewModel.closeEditorDialog() },
            onSave = { event -> viewModel.saveEvent(event) },
        )
    }

    if (detailsVisible) {
        val event = viewModel.eventById(detailsEventId ?: 0L)
        if (event != null) {
            val linkedTaskTitle = state.tasks.firstOrNull { it.id == event.taskId }?.title
            EventDetailsDialog(
                event = event,
                linkedTaskTitle = linkedTaskTitle,
                onDismiss = { viewModel.closeDetails() },
                onEdit = { viewModel.openEditorDialog(event.id) },
                onAddToSystem = {
                    val intent = viewModel.buildSystemCalendarIntent(event)
                    try {
                        context.startActivity(intent)
                    } catch (e: ActivityNotFoundException) {
                        Toast.makeText(
                            context,
                            context.getString(R.string.calendar_no_calendar_app_found),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
                onDelete = { viewModel.requestDelete() },
            )
        }
    }

    if (deleteVisible && detailsEventId != null) {
        AlertDialog(
            onDismissRequest = { viewModel.cancelDelete() },
            title = { Text(stringResource(R.string.calendar_delete_event)) },
            text = { Text(stringResource(R.string.calendar_this_removes_the_event_and_its_reminders)) },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteEvent(detailsEventId!!) }) {
                    Text(stringResource(R.string.streaks_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.cancelDelete() }) { Text(stringResource(R.string.streaks_cancel)) }
            },
        )
    }
}

@Composable
private fun headerText(view: CalendarViewType, anchorDayKey: String): String {
    val date = DateUtils.parseDayKey(anchorDayKey)
    return when (view) {
        CalendarViewType.MONTH -> date.format(DateTimeFormatter.ofPattern("MMMM yyyy"))
        CalendarViewType.WEEK -> {
            val start = date.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
            val end = start.plusDays(6)
            stringResource(
                R.string.calendar_week_range,
                start.format(DateTimeFormatter.ofPattern("d MMM")),
                end.format(DateTimeFormatter.ofPattern("d MMM yyyy")),
            )
        }
        CalendarViewType.DAY -> date.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy"))
        CalendarViewType.AGENDA -> stringResource(
            R.string.calendar_agenda_range,
            date.format(DateTimeFormatter.ofPattern("d MMM")),
            date.plusDays(30).format(DateTimeFormatter.ofPattern("d MMM yyyy")),
        )
    }
}

@Composable
private fun MonthView(
    anchorDayKey: String,
    items: List<CalendarItem>,
    onDayClick: (String) -> Unit,
) {
    val date = DateUtils.parseDayKey(anchorDayKey)
    val first = date.withDayOfMonth(1)
    val offset = first.dayOfWeek.value % 7
    val daysInMonth = date.lengthOfMonth()
    val itemDays = items.flatMap { it.coveredDayKeys() }.toSet()
    val todayKey = DateUtils.todayKey()

    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            listOf(7, 1, 2, 3, 4, 5, 6).forEach { dowValue ->
                val label = java.time.DayOfWeek.of(dowValue)
                    .getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault())
                Text(label, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
        }
        LazyVerticalGrid(columns = GridCells.Fixed(7), modifier = Modifier.height(320.dp)) {
            items(offset) { Spacer(Modifier.size(40.dp)) }
            gridItems((1..daysInMonth).toList()) { day ->
                val dayDate = first.plusDays((day - 1).toLong())
                val key = dayDate.format(TimeProvider.DAY_FORMATTER)
                val hasItems = key in itemDays
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (key == todayKey) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                            else Color.Transparent
                        )
                        .clickable { onDayClick(key) }
                        .padding(4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(day.toString(), fontSize = 13.sp)
                        if (hasItems) {
                            Box(modifier = Modifier.size(5.dp).padding(top = 2.dp))
                            Text(stringResource(R.string.calendar_text), fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekView(
    anchorDayKey: String,
    items: List<CalendarItem>,
    onDayClick: (String) -> Unit,
) {
    val date = DateUtils.parseDayKey(anchorDayKey)
    val start = date.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items((0..6).toList()) { i ->
            val day = start.plusDays(i.toLong())
            val key = day.format(TimeProvider.DAY_FORMATTER)
            val dayItems = items.filter { it.coversDay(key) }
            Card(modifier = Modifier.fillMaxWidth().clickable { onDayClick(key) }) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        day.format(DateTimeFormatter.ofPattern("EEE, d MMM")),
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (dayItems.isEmpty()) {
                        Text(stringResource(R.string.calendar_no_items), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        dayItems.forEach { item ->
                            ItemRow(item)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayView(
    dayKey: String,
    items: List<CalendarItem>,
    onOpen: (Long) -> Unit,
) {
    val dayItems = items.filter { it.coversDay(dayKey) }
    val allDay = dayItems.filter { it.allDay }
    val timed = dayItems.filter { !it.allDay }
    val positioned = CalendarOverlapLayout.layout(timed, dayKey)
    // group into clusters by overlap
    val clusters = buildClusters(positioned)

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (allDay.isNotEmpty()) {
            item {
                Text(stringResource(R.string.home_all_day), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
            items(allDay) { item -> ItemCard(item, onOpen) }
        }
        if (timed.isNotEmpty()) {
            item {
                Text(stringResource(R.string.calendar_timed), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
            items(clusters) { cluster ->
                if (cluster.size <= 1) {
                    cluster.forEach { item -> ItemCard(itPositionedItemToItem(item), onOpen) }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        cluster.sortedBy { it.column }.forEach { positionedItem ->
                            Box(modifier = Modifier.weight(1f)) {
                                ItemCard(positionedItem.item, onOpen)
                            }
                        }
                    }
                }
            }
        }
        if (dayItems.isEmpty()) {
            item { Text(stringResource(R.string.calendar_no_items), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

private fun itPositionedItemToItem(p: CalendarOverlapLayout.PositionedItem): CalendarItem = p.item

private fun buildClusters(positioned: List<CalendarOverlapLayout.PositionedItem>): List<List<CalendarOverlapLayout.PositionedItem>> {
    if (positioned.isEmpty()) return emptyList()
    val sorted = positioned.sortedBy { it.item.startHour ?: 0 }
    val clusters = mutableListOf<MutableList<CalendarOverlapLayout.PositionedItem>>()
    var current = mutableListOf(sorted.first())
    var clusterEnd = endMinute(sorted.first().item)
    for (p in sorted.drop(1)) {
        val start = startMinute(p.item)
        if (start < clusterEnd) {
            current.add(p)
            clusterEnd = maxOf(clusterEnd, endMinute(p.item))
        } else {
            clusters.add(current)
            current = mutableListOf(p)
            clusterEnd = endMinute(p.item)
        }
    }
    clusters.add(current)
    return clusters
}

private fun startMinute(item: CalendarItem): Int =
    (item.startHour ?: 0) * 60 + (item.startMinute ?: 0)

private fun endMinute(item: CalendarItem): Int =
    (item.endHour ?: 0) * 60 + (item.endMinute ?: 0)

@Composable
private fun AgendaView(
    items: List<CalendarItem>,
    onOpen: (Long) -> Unit,
) {
    val grouped = items
        .flatMap { item -> item.coveredDayKeys().map { dayKey -> dayKey to item } }
        .groupBy({ it.first }, { it.second })
        .toSortedMap()
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        grouped.forEach { (day, dayItems) ->
            item {
                Text(
                    day,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            items(dayItems) { item -> ItemCard(item, onOpen) }
        }
        if (items.isEmpty()) {
            item { Text(stringResource(R.string.calendar_no_upcoming_items), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
private fun ItemCard(item: CalendarItem, onOpen: (Long) -> Unit) {
    val clickable = item.eventId != null
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .then(if (clickable) Modifier.clickable { onOpen(item.eventId!!) } else Modifier),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.title, fontWeight = FontWeight.Medium)
                val timeText = if (item.allDay) {
                    stringResource(R.string.home_all_day)
                } else {
                    stringResource(
                        R.string.calendar_time_range,
                        "${item.startHour?.toString()?.padStart(2, '0')}:${item.startMinute?.toString()?.padStart(2, '0')}",
                        "${item.endHour?.toString()?.padStart(2, '0')}:${item.endMinute?.toString()?.padStart(2, '0')}",
                    )
                }
                val typeLabel = when (item.itemType) {
                    com.habitwork.app.domain.calendar.CalendarItemType.EVENT ->
                        stringResource(R.string.home_calendar_event)
                    com.habitwork.app.domain.calendar.CalendarItemType.TIME_BLOCK ->
                        stringResource(R.string.home_calendar_time_block)
                    com.habitwork.app.domain.calendar.CalendarItemType.TASK ->
                        stringResource(R.string.home_calendar_task)
                    com.habitwork.app.domain.calendar.CalendarItemType.HABIT ->
                        stringResource(R.string.home_calendar_habit)
                    com.habitwork.app.domain.calendar.CalendarItemType.FOCUS ->
                        stringResource(R.string.home_calendar_focus)
                }
                Text(
                    stringResource(R.string.calendar_type_time, typeLabel, timeText),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (item.location.isNotBlank()) {
                    Text(item.location, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun ItemRow(item: CalendarItem) {
    val startHour = item.startHour?.toString()?.padStart(2, '0') ?: "--"
    val startMinute = item.startMinute?.toString()?.padStart(2, '0') ?: "--"
    Text(
        text = stringResource(R.string.calendar_item_row, "$startHour:$startMinute", item.title),
        fontSize = 12.sp,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EventEditorDialog(
    event: CalendarEvent?,
    tasks: List<TaskEntity>,
    onDismiss: () -> Unit,
    onSave: (CalendarEvent) -> Unit,
) {
    val invalidEvent = stringResource(R.string.calendar_invalid_event)
    var title by remember { mutableStateOf(event?.title ?: "") }
    var notes by remember { mutableStateOf(event?.notes ?: "") }
    var location by remember { mutableStateOf(event?.location ?: "") }
    var type by remember { mutableStateOf(event?.eventType ?: CalendarEventType.EVENT) }
    var allDay by remember { mutableStateOf(event?.allDay ?: false) }
    var startDay by remember { mutableStateOf(event?.startDayKey ?: DateUtils.todayKey()) }
    var endDay by remember { mutableStateOf(event?.endDayKey ?: DateUtils.todayKey()) }
    var startHour by remember { mutableStateOf((event?.startHour ?: 9).toString()) }
    var startMinute by remember { mutableStateOf((event?.startMinute ?: 0).toString().padStart(2, '0')) }
    var endHour by remember { mutableStateOf((event?.endHour ?: 10).toString()) }
    var endMinute by remember { mutableStateOf((event?.endMinute ?: 0).toString().padStart(2, '0')) }
    var recurrence by remember { mutableStateOf(event?.recurrenceKind ?: CalendarRecurrenceKind.NONE) }
    var interval by remember { mutableStateOf((event?.recurrenceIntervalDays ?: 1).toString()) }
    var untilDay by remember { mutableStateOf(event?.recurrenceUntilDayKey ?: "") }
    var reminder by remember { mutableStateOf(event?.reminderMinutesBefore) }
    var selectedTaskId by remember { mutableStateOf(event?.taskId) }
    var timezoneId by remember { mutableStateOf(event?.timezoneId ?: java.time.ZoneId.systemDefault().id) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(event?.id) {
        // Reset form state when the event being edited changes.
        title = event?.title ?: ""
        notes = event?.notes ?: ""
        location = event?.location ?: ""
        type = event?.eventType ?: CalendarEventType.EVENT
        allDay = event?.allDay ?: false
        startDay = event?.startDayKey ?: DateUtils.todayKey()
        endDay = event?.endDayKey ?: DateUtils.todayKey()
        startHour = (event?.startHour ?: 9).toString()
        startMinute = (event?.startMinute ?: 0).toString().padStart(2, '0')
        endHour = (event?.endHour ?: 10).toString()
        endMinute = (event?.endMinute ?: 0).toString().padStart(2, '0')
        recurrence = event?.recurrenceKind ?: CalendarRecurrenceKind.NONE
        interval = (event?.recurrenceIntervalDays ?: 1).toString()
        untilDay = event?.recurrenceUntilDayKey ?: ""
        reminder = event?.reminderMinutesBefore
        selectedTaskId = event?.taskId
        timezoneId = event?.timezoneId ?: java.time.ZoneId.systemDefault().id
        error = null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (event == null) {
                    stringResource(R.string.calendar_new_event)
                } else {
                    stringResource(R.string.calendar_edit_event)
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(stringResource(R.string.calendar_title)) })
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(stringResource(R.string.calendar_notes)) })
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text(stringResource(R.string.calendar_location)) })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = type == CalendarEventType.EVENT, onClick = { type = CalendarEventType.EVENT }, label = { Text(stringResource(R.string.home_calendar_event)) })
                    FilterChip(selected = type == CalendarEventType.TIME_BLOCK, onClick = { type = CalendarEventType.TIME_BLOCK }, label = { Text(stringResource(R.string.home_calendar_time_block)) })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.home_all_day))
                    Spacer(Modifier.width(8.dp))
                    Switch(checked = allDay, onCheckedChange = { allDay = it })
                }
                OutlinedTextField(value = startDay, onValueChange = { startDay = it }, label = { Text(stringResource(R.string.calendar_start_day_yyyy_mm_dd)) })
                if (!allDay) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = startHour, onValueChange = { startHour = it }, label = { Text(stringResource(R.string.calendar_start_hour)) }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = startMinute, onValueChange = { startMinute = it }, label = { Text(stringResource(R.string.calendar_start_minute)) }, modifier = Modifier.weight(1f))
                    }
                }
                OutlinedTextField(value = endDay, onValueChange = { endDay = it }, label = { Text(stringResource(R.string.calendar_end_day_yyyy_mm_dd)) })
                if (!allDay) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = endHour, onValueChange = { endHour = it }, label = { Text(stringResource(R.string.calendar_end_hour)) }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = endMinute, onValueChange = { endMinute = it }, label = { Text(stringResource(R.string.calendar_end_minute)) }, modifier = Modifier.weight(1f))
                    }
                }
                // recurrence dropdown
                var recExpanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(expanded = recExpanded, onExpandedChange = { recExpanded = !recExpanded }) {
                    OutlinedTextField(
                        value = recurrence.name,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.calendar_recurrence)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = recExpanded) },
                        modifier = Modifier.menuAnchor(),
                    )
                    ExposedDropdownMenu(expanded = recExpanded, onDismissRequest = { recExpanded = false }) {
                        CalendarRecurrenceKind.values().forEach { k ->
                            DropdownMenuItem(text = { Text(k.name) }, onClick = { recurrence = k; recExpanded = false })
                        }
                    }
                }
                if (recurrence == CalendarRecurrenceKind.EVERY_N_DAYS) {
                    OutlinedTextField(value = interval, onValueChange = { interval = it }, label = { Text(stringResource(R.string.streaks_every_n_days)) })
                }
                OutlinedTextField(value = untilDay, onValueChange = { untilDay = it }, label = { Text(stringResource(R.string.calendar_recurrence_until_yyyy_mm_dd_optional)) })
                if (!allDay) {
                    var remExpanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(expanded = remExpanded, onExpandedChange = { remExpanded = !remExpanded }) {
                        OutlinedTextField(
                            value = reminder?.toString() ?: stringResource(R.string.planner_none),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.calendar_reminder_minutes_before)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = remExpanded) },
                            modifier = Modifier.menuAnchor(),
                        )
                        ExposedDropdownMenu(expanded = remExpanded, onDismissRequest = { remExpanded = false }) {
                            DropdownMenuItem(text = { Text(stringResource(R.string.planner_none)) }, onClick = { reminder = null; remExpanded = false })
                            listOf(0, 5, 15, 30, 60).forEach { m ->
                                DropdownMenuItem(text = { Text("$m") }, onClick = { reminder = m; remExpanded = false })
                            }
                        }
                    }
                }
                // linked task dropdown
                var taskExpanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(expanded = taskExpanded, onExpandedChange = { taskExpanded = !taskExpanded }) {
                    OutlinedTextField(
                        value = tasks.firstOrNull { it.id == selectedTaskId }?.title
                            ?: stringResource(R.string.planner_none),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.calendar_linked_task)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = taskExpanded) },
                        modifier = Modifier.menuAnchor(),
                    )
                    ExposedDropdownMenu(expanded = taskExpanded, onDismissRequest = { taskExpanded = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.planner_none)) }, onClick = { selectedTaskId = null; taskExpanded = false })
                        tasks.forEach { task ->
                            DropdownMenuItem(text = { Text(task.title) }, onClick = { selectedTaskId = task.id; taskExpanded = false })
                        }
                    }
                }
                OutlinedTextField(value = timezoneId, onValueChange = { timezoneId = it }, label = { Text(stringResource(R.string.calendar_timezone_iana)) })
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                try {
                    val startH = if (allDay) null else startHour.toIntOrNull()
                    val startM = if (allDay) null else startMinute.toIntOrNull()
                    val endH = if (allDay) null else endHour.toIntOrNull()
                    val endM = if (allDay) null else endMinute.toIntOrNull()
                    val newEvent = CalendarEvent(
                        id = event?.id ?: 0L,
                        title = title,
                        notes = notes,
                        location = location,
                        eventType = type,
                        startDayKey = startDay,
                        startHour = startH,
                        startMinute = startM,
                        endDayKey = endDay,
                        endHour = endH,
                        endMinute = endM,
                        allDay = allDay,
                        timezoneId = timezoneId,
                        taskId = selectedTaskId,
                        recurrenceKind = recurrence,
                        recurrenceIntervalDays = interval.toIntOrNull()?.coerceIn(1, 365) ?: 1,
                        recurrenceWeekdays = emptySet(),
                        recurrenceUntilDayKey = untilDay.ifBlank { null },
                        reminderMinutesBefore = if (allDay) null else reminder,
                        createdAtEpochMillis = event?.createdAtEpochMillis ?: 0L,
                        updatedAtEpochMillis = 0L,
                    )
                    onSave(newEvent)
                } catch (e: Exception) {
                    error = e.message ?: invalidEvent
                }
            }) {
                Text(stringResource(R.string.streaks_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.streaks_cancel)) }
        },
    )
}

@Composable
private fun EventDetailsDialog(
    event: CalendarEvent,
    linkedTaskTitle: String? = null,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onAddToSystem: () -> Unit,
    onDelete: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(event.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.calendar_detail_type, event.eventType.name))
                Text(
                    stringResource(
                        R.string.calendar_detail_all_day,
                        if (event.allDay) stringResource(R.string.calendar_yes)
                        else stringResource(R.string.calendar_no),
                    )
                )
                if (!event.allDay) {
                    Text(
                        stringResource(
                            R.string.calendar_detail_start,
                            event.startDayKey,
                            "${event.startHour}:${event.startMinute?.toString()?.padStart(2, '0')}",
                        )
                    )
                    Text(
                        stringResource(
                            R.string.calendar_detail_end,
                            event.endDayKey,
                            "${event.endHour}:${event.endMinute?.toString()?.padStart(2, '0')}",
                        )
                    )
                } else {
                    Text(stringResource(R.string.calendar_detail_dates, event.startDayKey, event.endDayKey))
                }
                val deviceZone = java.time.ZoneId.systemDefault().id
                if (event.timezoneId != deviceZone) {
                    Text(
                        stringResource(R.string.calendar_detail_timezone_device, event.timezoneId, deviceZone),
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Text(stringResource(R.string.calendar_detail_timezone, event.timezoneId))
                }
                if (event.location.isNotBlank()) {
                    Text(stringResource(R.string.calendar_detail_location, event.location))
                }
                if (event.notes.isNotBlank()) {
                    Text(stringResource(R.string.calendar_detail_notes, event.notes))
                }
                Text(stringResource(R.string.calendar_detail_recurrence, event.recurrenceKind.name))
                if (event.reminderMinutesBefore != null) {
                    Text(
                        stringResource(
                            R.string.calendar_detail_reminder,
                            event.reminderMinutesBefore,
                        )
                    )
                }
                if (event.taskId != null) {
                    Text(
                        stringResource(
                            R.string.calendar_detail_linked_task,
                            linkedTaskTitle ?: "#${event.taskId}",
                        )
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onAddToSystem) { Text(stringResource(R.string.calendar_add_to_system_calendar)) }
                TextButton(onClick = onEdit) { Text(stringResource(R.string.streaks_edit)) }
                TextButton(onClick = onDelete) { Text(stringResource(R.string.streaks_delete)) }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.streaks_close)) }
        },
    )
}
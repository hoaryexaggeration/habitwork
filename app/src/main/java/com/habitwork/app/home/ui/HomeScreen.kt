package com.habitwork.app.home.ui

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.habitwork.app.R
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.habitwork.app.data.db.TaskStatus
import com.habitwork.app.domain.calendar.CalendarItemType
import com.habitwork.app.domain.task.TaskPriority
import com.habitwork.app.ui.components.pressBounce
import com.habitwork.app.ui.motion.rememberReduceMotion
import com.habitwork.app.util.DateUtils
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.habitwork.app.ui.theme.HabitAccents
import com.habitwork.app.ui.theme.HabitTints
import com.habitwork.app.ui.theme.HabitGradients


@Composable
fun HomeScreen(
    onOpenProfile: () -> Unit,
    onOpenStreaks: () -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenCalendar: () -> Unit = {},
    onOpenAnalytics: () -> Unit = {},
    onOpenReview: () -> Unit = {},
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearMessage()
    }

    val checkedInMessage = stringResource(R.string.home_routine_checked_in)
    val undoLabel = stringResource(R.string.home_undo)
    val checkInUndo = state.checkInUndo
    LaunchedEffect(checkInUndo) {
        if (checkInUndo == null) return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = checkedInMessage,
            actionLabel = undoLabel,
            duration = SnackbarDuration.Short,
        )
        if (result == SnackbarResult.ActionPerformed) {
            viewModel.undoQuickCheckIn()
        } else {
            viewModel.dismissCheckInUndo()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        HabitTints.Violet,
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background,
                    )
                )
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            HomeTopBar(
                streakCount = state.bestStreakDays,
                onOpenProfile = onOpenProfile,
                onOpenStreaks = onOpenStreaks,
                onOpenCalendar = onOpenCalendar,
                onOpenReview = onOpenReview,
            )

            if (state.isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = state.today.format(
                                    DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault())
                                ),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HabitAccents.Amber,
                            )
                            Text(
                                text = stringResource(R.string.home_your_day_at_a_glance),
                                fontSize = 28.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SummaryTile(
                                title = stringResource(R.string.home_routines),
                                value = "${state.routineDoneToday}/${state.routineTotalToday}",
                                icon = Icons.Default.CheckCircle,
                                colors = listOf(HabitAccents.Green, HabitAccents.Lime),
                                modifier = Modifier.weight(1f),
                            )
                            SummaryTile(
                                title = stringResource(R.string.home_tasks_today),
                                value = "${state.todayTaskDone}/${state.todayTaskTotal}",
                                icon = Icons.Default.CheckCircle,
                                colors = listOf(HabitAccents.Blue, HabitAccents.Cyan),
                                modifier = Modifier.weight(1f),
                            )
                            SummaryTile(
                                title = stringResource(R.string.home_high_priority),
                                value = state.highPriorityTasks.size.toString(),
                                icon = Icons.Default.Flag,
                                colors = listOf(HabitAccents.Pink, HabitAccents.Orange),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    item {
                        ReviewStatusCard(
                            status = state.reviewStatus,
                            onClick = onOpenReview,
                        )
                    }

                    item {
                        SectionHeader(
                            title = stringResource(R.string.home_next_up),
                            subtitle = if (state.nextItems.isEmpty()) {
                                stringResource(R.string.home_nothing_scheduled)
                            } else {
                                pluralStringResource(
                                    R.plurals.home_upcoming_items,
                                    state.nextItems.size,
                                    state.nextItems.size,
                                )
                            },
                            actionLabel = stringResource(R.string.home_calendar),
                            onAction = onOpenCalendar,
                        )
                    }

                    item {
                        NextUpCard(
                            items = state.nextItems,
                            today = state.today,
                            onClick = onOpenCalendar,
                        )
                    }

                    item {
                        AnalyticsEntryCard(onClick = onOpenAnalytics)
                    }

                    item {
                        SectionHeader(
                            title = stringResource(R.string.home_routines),
                            subtitle = when {
                                state.routineTotalToday == 0 && state.routines.isEmpty() ->
                                    stringResource(R.string.home_no_routines_yet)
                                state.routineTotalToday == 0 -> stringResource(R.string.home_rest_day)
                                else -> stringResource(
                                    R.string.home_routines_done_summary,
                                    state.routineDoneToday,
                                    state.routineTotalToday,
                                )
                            },
                            actionLabel = stringResource(R.string.home_see_streaks),
                            onAction = onOpenStreaks,
                        )
                    }

                    if (state.routines.isEmpty()) {
                        item {
                            EmptyHomeCard(
                                icon = Icons.Default.LocalFireDepartment,
                                title = stringResource(R.string.home_build_a_routine),
                                text = stringResource(R.string.home_add_a_routine_habit_and_see_it_here_each_day),
                                actionLabel = stringResource(R.string.home_add_routine),
                                onAction = onOpenStreaks,
                            )
                        }
                    } else {
                        items(state.routines.take(4), key = { "routine-${it.habitId}" }) { routine ->
                            RoutineRow(
                                routine = routine,
                                onClick = onOpenStreaks,
                                onCheckIn = { viewModel.quickCheckIn(routine.habitId) },
                            )
                        }
                    }

                    item {
                        SectionHeader(
                            title = stringResource(R.string.home_tasks_today),
                            subtitle = when {
                                state.todayTaskTotal == 0 -> stringResource(R.string.home_nothing_due_today)
                                else -> stringResource(
                                    R.string.home_tasks_summary,
                                    state.pendingTaskCount,
                                    state.overdueTaskCount,
                                )
                            },
                            actionLabel = stringResource(R.string.home_open_planner),
                            onAction = onOpenPlanner,
                        )
                    }

                    if (state.todayTasks.isEmpty()) {
                        item {
                            EmptyHomeCard(
                                icon = Icons.Default.CheckCircle,
                                title = stringResource(R.string.home_clear_day),
                                text = stringResource(R.string.home_add_a_task_for_today_or_check_your_planner),
                                actionLabel = stringResource(R.string.home_open_planner),
                                onAction = onOpenPlanner,
                            )
                        }
                    } else {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                state.todayTasks.take(4).forEach { task ->
                                    TaskRow(
                                        task = task,
                                        today = state.today,
                                        onClick = onOpenPlanner,
                                        onToggleDone = { viewModel.toggleTaskDone(task.id) },
                                    )
                                }
                            }
                        }
                    }

                    item {
                        SectionHeader(
                            title = stringResource(R.string.home_high_priority),
                            subtitle = if (state.highPriorityTasks.isEmpty()) {
                                stringResource(R.string.home_all_clear)
                            } else {
                                stringResource(
                                    R.string.home_waiting_tasks,
                                    state.highPriorityTasks.size,
                                )
                            },
                            actionLabel = stringResource(R.string.home_open_planner),
                            onAction = onOpenPlanner,
                        )
                    }

                    if (state.highPriorityTasks.isEmpty()) {
                        item {
                            EmptyHomeCard(
                                icon = Icons.Default.Flag,
                                title = stringResource(R.string.home_no_high_priority_tasks),
                                text = stringResource(R.string.home_important_tasks_will_show_here_until_you_fin),
                                actionLabel = stringResource(R.string.home_add_task),
                                onAction = onOpenPlanner,
                            )
                        }
                    } else {
                        items(state.highPriorityTasks.take(5), key = { "high-${it.id}" }) { task ->
                            TaskRow(
                                task = task,
                                today = state.today,
                                onClick = onOpenPlanner,
                                highlight = true,
                                onToggleDone = { viewModel.toggleTaskDone(task.id) },
                            )
                        }
                    }
                }
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun HomeTopBar(
    streakCount: Long,
    onOpenProfile: () -> Unit,
    onOpenStreaks: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenReview: () -> Unit = {},
) {
    val reduceMotion = rememberReduceMotion()
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> resumed = true
                Lifecycle.Event.ON_PAUSE -> resumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val fireScale: Float = if (!reduceMotion && resumed) {
        val transition = rememberInfiniteTransition(label = "home_fire")
        val animatedScale by transition.animateFloat(
            initialValue = 1f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 700),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "fireScale",
        )
        animatedScale
    } else {
        1f
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = onOpenProfile,
            shape = CircleShape,
            color = Color.Transparent,
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.linearGradient(listOf(HabitAccents.Purple, HabitAccents.Pink))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = stringResource(R.string.home_profile),
                    tint = HabitAccents.OnAccent,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
        Spacer(Modifier.weight(1f))
        HomeTopBarAction(
            label = stringResource(R.string.home_review),
            icon = Icons.Default.Checklist,
            colors = listOf(HabitAccents.Purple, HabitAccents.Pink),
            onClick = onOpenReview,
        )
        Spacer(Modifier.width(6.dp))
        HomeTopBarAction(
            label = stringResource(R.string.home_calendar),
            icon = Icons.Default.DateRange,
            colors = listOf(HabitAccents.Green, HabitAccents.Cyan),
            onClick = onOpenCalendar,
        )
        Spacer(Modifier.width(6.dp))
        Surface(
            onClick = onOpenStreaks,
            shape = RoundedCornerShape(50),
            color = Color.Transparent,
            modifier = Modifier.clip(RoundedCornerShape(50)),
        ) {
            Row(
                modifier = Modifier
                    .background(Brush.linearGradient(listOf(HabitAccents.Amber, HabitAccents.Orange)))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.LocalFireDepartment,
                    contentDescription = null,
                    tint = HabitAccents.OnAccent,
                    modifier = Modifier
                        .size(15.dp)
                        .graphicsLayer {
                            scaleX = fireScale
                            scaleY = fireScale
                        },
                )
                Text(
                    text = if (streakCount > 0) {
                        stringResource(R.string.home_habits_with_count, streakCount.coerceAtMost(99))
                    } else {
                        stringResource(R.string.home_habits)
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = HabitAccents.OnAccent,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun HomeTopBarAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    colors: List<Color>,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = Color.Transparent,
        modifier = Modifier.clip(RoundedCornerShape(50)),
    ) {
        Row(
            modifier = Modifier
                .background(Brush.linearGradient(colors))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = HabitAccents.OnAccent,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = HabitAccents.OnAccent,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun AnalyticsEntryCard(onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = Modifier
            .fillMaxWidth()
            .pressBounce(interactionSource),
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(HabitGradients.HomeHighlight)
                )
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(Brush.linearGradient(listOf(HabitAccents.Purple, HabitAccents.Pink)), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.BarChart,
                    contentDescription = null,
                    tint = HabitAccents.OnAccent,
                    modifier = Modifier.size(21.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_insights_achievements),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = HabitAccents.OnAccent,
                )
                Text(
                    text = stringResource(R.string.home_mood_habits_focus_and_real_streaks),
                    fontSize = 11.sp,
                    color = HabitAccents.OnAccent.copy(alpha = 0.85f),
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = HabitAccents.OnAccent.copy(alpha = 0.9f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SummaryTile(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    colors: List<Color>,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(colors))
            .padding(horizontal = 10.dp, vertical = 12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = HabitAccents.OnAccent.copy(alpha = 0.92f),
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = value,
                fontSize = 21.sp,
                fontWeight = FontWeight.ExtraBold,
                color = HabitAccents.OnAccent,
                maxLines = 1,
            )
            Text(
                text = title,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = HabitAccents.OnAccent.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(
            onClick = onAction,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
        ) {
            Text(text = actionLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun RoutineRow(
    routine: RoutineSummaryUi,
    onClick: () -> Unit,
    onCheckIn: () -> Unit,
) {
    val done = routine.completedToday
    val due = routine.scheduledToday && !routine.completedToday
    val accent = when {
        done -> HabitAccents.Green
        due -> HabitAccents.Amber
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val status = when {
        done -> stringResource(R.string.home_done_today)
        due -> stringResource(R.string.home_due_today)
        else -> stringResource(R.string.home_rest_day)
    }
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = Modifier
            .fillMaxWidth()
            .pressBounce(interactionSource),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(accent.copy(alpha = 0.18f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (done) Icons.Default.CheckCircle else Icons.Default.LocalFireDepartment,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(21.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = routine.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = status,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = accent,
                )
            }
            if (routine.currentStreakDays > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.LocalFireDepartment,
                        contentDescription = null,
                        tint = HabitAccents.Orange,
                        modifier = Modifier.size(17.dp),
                    )
                    Text(
                        text = stringResource(R.string.home_streak_days_short, routine.currentStreakDays),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = HabitAccents.Amber,
                    )
                }
            }
            if (routine.scheduledToday && !routine.completedToday) {
                IconButton(onClick = onCheckIn) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = stringResource(R.string.home_check_in_habit, routine.name),
                        tint = HabitAccents.Green,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskRow(
    task: HomeTaskUi,
    today: LocalDate,
    onClick: () -> Unit,
    highlight: Boolean = false,
    onToggleDone: () -> Unit,
) {
    val done = task.status == TaskStatus.DONE
    val skipped = task.status == TaskStatus.SKIPPED
    val statusIcon = when {
        done -> Icons.Default.CheckCircle
        skipped -> Icons.Default.RemoveCircleOutline
        else -> Icons.Default.RadioButtonUnchecked
    }
    val statusColor = when {
        done -> HabitAccents.Green
        skipped -> MaterialTheme.colorScheme.onSurfaceVariant
        task.overdue -> HabitAccents.Pink
        task.priority == TaskPriority.HIGH -> HabitAccents.Orange
        else -> HabitAccents.Blue
    }
    val statusText = when {
        done -> stringResource(R.string.home_task_done)
        skipped -> stringResource(R.string.home_task_skipped)
        else -> taskDueLabel(task, today)
    }
    val container = if (highlight) {
        Brush.horizontalGradient(
            listOf(
                HabitAccents.Pink.copy(alpha = 0.16f),
                MaterialTheme.colorScheme.surfaceContainerHigh,
            )
        )
    } else {
        Brush.horizontalGradient(
            listOf(
                MaterialTheme.colorScheme.surfaceContainerHigh,
                MaterialTheme.colorScheme.surfaceContainerHigh,
            )
        )
    }

    val taskInteractionSource = remember { MutableInteractionSource() }

    Surface(
        onClick = onClick,
        interactionSource = taskInteractionSource,
        modifier = Modifier
            .fillMaxWidth()
            .pressBounce(taskInteractionSource),
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        border = BorderStroke(
            width = 1.dp,
            color = if (highlight) HabitAccents.Pink.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(container)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = statusIcon,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(23.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (task.priority == TaskPriority.HIGH && !done && !skipped) {
                        Icon(
                            imageVector = Icons.Default.Flag,
                            contentDescription = stringResource(R.string.home_high_priority),
                            tint = HabitAccents.Pink,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    Text(
                        text = statusText,
                        fontSize = 12.sp,
                        fontWeight = if (task.overdue && !done) FontWeight.Bold else FontWeight.Medium,
                        color = if (task.overdue && !done) HabitAccents.Pink else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (task.status == TaskStatus.SKIPPED) {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(20.dp),
                )
            } else {
                IconButton(onClick = onToggleDone) {
                    Icon(
                        imageVector = if (done) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = if (done) {
                            stringResource(R.string.home_reopen_task, task.title)
                        } else {
                            stringResource(R.string.home_mark_task_done, task.title)
                        },
                        tint = if (done) HabitAccents.Green else HabitAccents.Blue,
                        modifier = Modifier.size(23.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ReviewStatusCard(
    status: ReviewStatus,
    onClick: () -> Unit,
) {
    val done = status == ReviewStatus.DONE
    val accent = if (done) HabitAccents.Green else HabitAccents.Purple
    val title = when (status) {
        ReviewStatus.DONE -> stringResource(R.string.home_review_complete_title)
        ReviewStatus.PENDING -> stringResource(R.string.home_review_pending_title)
        ReviewStatus.NONE -> stringResource(R.string.home_start_review_title)
    }
    val subtitle = when (status) {
        ReviewStatus.DONE -> stringResource(R.string.home_review_complete_subtitle)
        ReviewStatus.PENDING -> stringResource(R.string.home_review_pending_subtitle)
        ReviewStatus.NONE -> stringResource(R.string.home_start_review_subtitle)
    }
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = Modifier
            .fillMaxWidth()
            .pressBounce(interactionSource),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(accent.copy(alpha = 0.18f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (done) Icons.Default.CheckCircle else Icons.Default.Checklist,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(21.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun NextUpCard(
    items: List<NextCalendarItemUi>,
    today: LocalDate,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = Modifier
            .fillMaxWidth()
            .pressBounce(interactionSource),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
    ) {
        if (items.isEmpty()) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Default.DateRange,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = stringResource(R.string.home_no_upcoming_events_or_tasks_in_the_next_few),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                items.forEach { item ->
                    NextUpRow(item = item, today = today)
                }
            }
        }
    }
}

@Composable
private fun NextUpRow(
    item: NextCalendarItemUi,
    today: LocalDate,
) {
    val accent = when (item.itemType) {
        CalendarItemType.EVENT -> HabitAccents.Purple
        CalendarItemType.TIME_BLOCK -> HabitAccents.Blue
        CalendarItemType.TASK -> HabitAccents.Amber
        CalendarItemType.HABIT -> HabitAccents.Green
        CalendarItemType.FOCUS -> HabitAccents.Pink
    }
    val day = DateUtils.parseDayKey(item.startDayKey)
    val dayLabel = when (day) {
        today -> stringResource(R.string.home_today)
        today.plusDays(1) -> stringResource(R.string.home_tomorrow)
        else -> DateUtils.formatDayKey(item.startDayKey)
    }
    val timeLabel = if (item.allDay) {
        stringResource(R.string.home_all_day)
    } else {
        DateUtils.formatTime(item.startHour ?: 0, item.startMinute ?: 0)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(accent, CircleShape),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(
                    R.string.home_next_item_meta,
                    dayLabel,
                    timeLabel,
                    calendarTypeLabel(item.itemType),
                ),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun calendarTypeLabel(type: CalendarItemType): String = when (type) {
    CalendarItemType.EVENT -> stringResource(R.string.home_calendar_event)
    CalendarItemType.TIME_BLOCK -> stringResource(R.string.home_calendar_time_block)
    CalendarItemType.TASK -> stringResource(R.string.home_calendar_task)
    CalendarItemType.HABIT -> stringResource(R.string.home_calendar_habit)
    CalendarItemType.FOCUS -> stringResource(R.string.home_calendar_focus)
}

@Composable
private fun EmptyHomeCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    text: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp),
            )
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = text,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.padding(top = 2.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(text = actionLabel, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun taskDueLabel(task: HomeTaskUi, today: LocalDate): String {
    val day = DateUtils.parseDayKey(task.dayKey)
    val time = if (task.hour != null && task.minute != null) {
        stringResource(R.string.home_task_time_suffix, DateUtils.formatTime(task.hour, task.minute))
    } else {
        ""
    }
    return when {
        task.overdue -> stringResource(
            R.string.home_task_overdue,
            DateUtils.formatDayKey(task.dayKey),
            time,
        )
        day == today -> stringResource(R.string.home_task_due_today, time)
        day == today.plusDays(1) -> stringResource(R.string.home_task_due_tomorrow, time)
        else -> stringResource(
            R.string.home_task_due_on,
            DateUtils.formatDayKey(task.dayKey),
            time,
        )
    }
}

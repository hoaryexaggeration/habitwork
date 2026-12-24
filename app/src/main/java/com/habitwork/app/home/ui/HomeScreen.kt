package com.habitwork.app.home.ui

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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.habitwork.app.data.db.TaskStatus
import com.habitwork.app.domain.task.TaskPriority
import com.habitwork.app.ui.components.pressBounce
import com.habitwork.app.util.DateUtils
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val HomeWarm = Color(0xFFFFB703)
private val HomeOrange = Color(0xFFFF7A1A)
private val HomePink = Color(0xFFFF5C8A)
private val HomeBlue = Color(0xFF4D8BFF)
private val HomeCyan = Color(0xFF22D3EE)
private val HomeGreen = Color(0xFF22C55E)
private val HomeLime = Color(0xFFA3E635)
private val HomePurple = Color(0xFFA77BFF)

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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1B1530),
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
                                color = HomeWarm,
                            )
                            Text(
                                text = "Your day at a glance",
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
                                title = "Routines",
                                value = "${state.routineDoneToday}/${state.routineTotalToday}",
                                icon = Icons.Default.CheckCircle,
                                colors = listOf(HomeGreen, HomeLime),
                                modifier = Modifier.weight(1f),
                            )
                            SummaryTile(
                                title = "Tasks today",
                                value = "${state.todayTaskDone}/${state.todayTaskTotal}",
                                icon = Icons.Default.CheckCircle,
                                colors = listOf(HomeBlue, HomeCyan),
                                modifier = Modifier.weight(1f),
                            )
                            SummaryTile(
                                title = "High priority",
                                value = state.highPriorityTasks.size.toString(),
                                icon = Icons.Default.Flag,
                                colors = listOf(HomePink, HomeOrange),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    item {
                        AnalyticsEntryCard(onClick = onOpenAnalytics)
                    }

                    item {
                        SectionHeader(
                            title = "Routines",
                            subtitle = when {
                                state.routineTotalToday == 0 && state.routines.isEmpty() -> "No routines yet"
                                state.routineTotalToday == 0 -> "Rest day"
                                else -> "${state.routineDoneToday} of ${state.routineTotalToday} done today"
                            },
                            actionLabel = "See streaks",
                            onAction = onOpenStreaks,
                        )
                    }

                    if (state.routines.isEmpty()) {
                        item {
                            EmptyHomeCard(
                                icon = Icons.Default.LocalFireDepartment,
                                title = "Build a routine",
                                text = "Add a routine habit and see it here each day.",
                                actionLabel = "Add routine",
                                onAction = onOpenStreaks,
                            )
                        }
                    } else {
                        items(state.routines.take(4), key = { "routine-${it.habitId}" }) { routine ->
                            RoutineRow(routine = routine, onClick = onOpenStreaks)
                        }
                    }

                    item {
                        SectionHeader(
                            title = "Tasks today",
                            subtitle = when {
                                state.todayTaskTotal == 0 -> "Nothing due today"
                                else -> "${state.pendingTaskCount} open · ${state.overdueTaskCount} overdue"
                            },
                            actionLabel = "Open planner",
                            onAction = onOpenPlanner,
                        )
                    }

                    if (state.todayTasks.isEmpty()) {
                        item {
                            EmptyHomeCard(
                                icon = Icons.Default.CheckCircle,
                                title = "Clear day",
                                text = "Add a task for today or check your planner.",
                                actionLabel = "Open planner",
                                onAction = onOpenPlanner,
                            )
                        }
                    } else {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                state.todayTasks.take(4).forEach { task ->
                                    TaskRow(task = task, today = state.today, onClick = onOpenPlanner)
                                }
                            }
                        }
                    }

                    item {
                        SectionHeader(
                            title = "High priority",
                            subtitle = if (state.highPriorityTasks.isEmpty()) {
                                "All clear"
                            } else {
                                "${state.highPriorityTasks.size} waiting for you"
                            },
                            actionLabel = "Open planner",
                            onAction = onOpenPlanner,
                        )
                    }

                    if (state.highPriorityTasks.isEmpty()) {
                        item {
                            EmptyHomeCard(
                                icon = Icons.Default.Flag,
                                title = "No high priority tasks",
                                text = "Important tasks will show here until you finish them.",
                                actionLabel = "Add task",
                                onAction = onOpenPlanner,
                            )
                        }
                    } else {
                        items(state.highPriorityTasks.take(5), key = { "high-${it.id}" }) { task ->
                            TaskRow(task = task, today = state.today, onClick = onOpenPlanner, highlight = true)
                        }
                    }
                }
            }
        }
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
    val transition = rememberInfiniteTransition(label = "home_fire")
    val fireScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "fireScale",
    )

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
                    .background(Brush.linearGradient(listOf(HomePurple, HomePink))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = "Profile",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Surface(
            onClick = onOpenReview,
            shape = CircleShape,
            color = Color.Transparent,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.linearGradient(listOf(HomePurple, HomePink))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Checklist,
                    contentDescription = "Day Review",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            onClick = onOpenCalendar,
            shape = CircleShape,
            color = Color.Transparent,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.linearGradient(listOf(HomeGreen, HomeCyan))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.DateRange,
                    contentDescription = "Calendar",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Box {
            Surface(
                onClick = onOpenStreaks,
                shape = CircleShape,
                color = Color.Transparent,
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(listOf(HomeWarm, HomeOrange))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.LocalFireDepartment,
                        contentDescription = "Streaks",
                        tint = Color.White,
                        modifier = Modifier
                            .size(27.dp)
                            .graphicsLayer {
                                scaleX = fireScale
                                scaleY = fireScale
                            },
                    )
                }
            }
            if (streakCount > 0) {
                Surface(
                    shape = CircleShape,
                    color = HomePink,
                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.background),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 4.dp, y = (-4).dp),
                ) {
                    Text(
                        text = streakCount.coerceAtMost(99).toString(),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
            }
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
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFF3B2A6B),
                            Color(0xFF2A1F4D),
                        )
                    )
                )
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(Brush.linearGradient(listOf(HomePurple, HomePink)), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.BarChart,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(21.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Insights & achievements",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                )
                Text(
                    text = "Mood, habits, focus and real streaks",
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.85f),
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.9f),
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
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = value,
                fontSize = 21.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 1,
            )
            Text(
                text = title,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.9f),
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
) {
    val done = routine.completedToday
    val due = routine.scheduledToday && !routine.completedToday
    val accent = when {
        done -> HomeGreen
        due -> HomeWarm
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val status = when {
        done -> "Done today"
        due -> "Due today"
        else -> "Rest day"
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
                        tint = HomeOrange,
                        modifier = Modifier.size(17.dp),
                    )
                    Text(
                        text = "${routine.currentStreakDays}d",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = HomeWarm,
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
) {
    val done = task.status == TaskStatus.DONE
    val skipped = task.status == TaskStatus.SKIPPED
    val statusIcon = when {
        done -> Icons.Default.CheckCircle
        skipped -> Icons.Default.RemoveCircleOutline
        else -> Icons.Default.RadioButtonUnchecked
    }
    val statusColor = when {
        done -> HomeGreen
        skipped -> MaterialTheme.colorScheme.onSurfaceVariant
        task.overdue -> HomePink
        task.priority == TaskPriority.HIGH -> HomeOrange
        else -> HomeBlue
    }
    val statusText = when {
        done -> "Done"
        skipped -> "Skipped"
        else -> taskDueLabel(task, today)
    }
    val container = if (highlight) {
        Brush.horizontalGradient(
            listOf(
                HomePink.copy(alpha = 0.16f),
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
            color = if (highlight) HomePink.copy(alpha = 0.35f)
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
                            contentDescription = "High priority",
                            tint = HomePink,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    Text(
                        text = statusText,
                        fontSize = 12.sp,
                        fontWeight = if (task.overdue && !done) FontWeight.Bold else FontWeight.Medium,
                        color = if (task.overdue && !done) HomePink else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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

private fun taskDueLabel(task: HomeTaskUi, today: LocalDate): String {
    val day = DateUtils.parseDayKey(task.dayKey)
    val time = if (task.hour != null && task.minute != null) {
        " · ${DateUtils.formatTime(task.hour, task.minute)}"
    } else {
        ""
    }
    return when {
        task.overdue -> "Overdue · ${DateUtils.formatDayKey(task.dayKey)}$time"
        day == today -> "Today$time"
        day == today.plusDays(1) -> "Tomorrow$time"
        else -> "${DateUtils.formatDayKey(task.dayKey)}$time"
    }
}

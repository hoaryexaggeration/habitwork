package com.habitwork.app.analytics.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.habitwork.app.domain.analytics.Achievement
import com.habitwork.app.domain.analytics.AnalyticsLabels
import com.habitwork.app.domain.analytics.AnalyticsRange
import java.util.Locale

private val InsightsBlue = Color(0xFF4D8BFF)
private val InsightsGreen = Color(0xFF22C55E)
private val InsightsAmber = Color(0xFFFFB703)
private val InsightsOrange = Color(0xFFFF7A1A)
private val InsightsPink = Color(0xFFFF5C8A)
private val InsightsPurple = Color(0xFFA77BFF)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(
    onBack: () -> Unit,
    viewModel: AnalyticsViewModel = viewModel(factory = AnalyticsViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1E2A45),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background,
                    )
                )
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Column {
                    Text(
                        text = "Insights",
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Your real progress, explained",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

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
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item {
                        RangeSelector(
                            selectedDays = state.rangeDays,
                            onSelect = viewModel::setRangeDays,
                        )
                    }
                    item { MoodCard(state) }
                    item { HabitCard(state) }
                    item { StreakCard(state) }
                    item { TaskCard(state) }
                    item { FocusCard(state) }
                    item { AchievementsCard(state.achievements, state.unlockedAchievements) }
                    item {
                        Text(
                            text = "All numbers come from local data on this phone. Missing days are skipped, not guessed.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RangeSelector(
    selectedDays: Int,
    onSelect: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnalyticsViewModel.RANGE_OPTIONS.forEach { days ->
            FilterChip(
                selected = selectedDays == days,
                onClick = { onSelect(days) },
                label = {
                    Text(
                        text = "$days days",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                },
            )
        }
    }
}

@Composable
private fun InsightCard(
    title: String,
    icon: ImageVector,
    accent: Color,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(accent.copy(alpha = 0.18f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    text = title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            content()
        }
    }
}

@Composable
private fun BigStat(
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = value,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EmptyInsight(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Composable
private fun FormulaLabel(text: String) {
    Text(
        text = text,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.9f),
    )
}

@Composable
private fun SimpleProgress(progress: Float) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        val filled = progress.coerceIn(0f, 1f)
        if (filled > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(filled)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(InsightsAmber, InsightsOrange))),
            )
        }
    }
}

@Composable
private fun MoodCard(state: AnalyticsState) {
    val trend = state.moodTrend
    InsightCard(
        title = "Mood trend",
        icon = Icons.Default.Mood,
        accent = InsightsPink,
    ) {
        if (!trend.hasData) {
            EmptyInsight(AnalyticsLabels.EMPTY_HISTORY)
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                BigStat(
                    value = formatAverage(trend.averageMood),
                    label = "average mood out of 10",
                    accent = InsightsPink,
                )
                Column {
                    Text(
                        text = "${trend.ratedDays} rated days",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Best ${trend.bestMood} · Lowest ${trend.lowestMood}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            val byDay = trend.points.associateBy { it.date }
            val values = AnalyticsRange.lastDays(state.today, state.rangeDays).dates().map { day ->
                byDay[day]?.mood?.toFloat()
            }
            AnalyticsLineChart(
                values = values,
                minValue = 1f,
                maxValue = 10f,
                lineColor = InsightsPink,
                contentDescription = "Mood chart for the last ${state.rangeDays} days with " +
                    "${trend.ratedDays} rated days. Average ${formatAverage(trend.averageMood)} out of 10.",
            )
        }
        FormulaLabel(AnalyticsLabels.MOOD_AVERAGE)
    }
}

@Composable
private fun HabitCard(state: AnalyticsState) {
    val analytics = state.habitAnalytics
    InsightCard(
        title = "Habit completion",
        icon = Icons.Default.CheckCircle,
        accent = InsightsGreen,
    ) {
        if (!analytics.hasCompletionData) {
            EmptyInsight("No scheduled routine days in this range yet. Add a routine or pick a wider range.")
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                BigStat(
                    value = "${analytics.completionRatePercent}%",
                    label = "completion rate",
                    accent = InsightsGreen,
                )
                Column {
                    Text(
                        text = "${analytics.completedDays} of ${analytics.scheduledDays} scheduled days",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "${analytics.frozenDays} frozen days",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            AnalyticsBarChart(
                values = analytics.dailyCompletions.map { it.count.toFloat() },
                barColor = InsightsGreen,
                contentDescription = "Habit check-ins per day for the last ${state.rangeDays} days. " +
                    "${analytics.completedDays} completed scheduled days.",
            )
        }
        FormulaLabel(AnalyticsLabels.HABIT_COMPLETION_RATE)
    }
}

@Composable
private fun StreakCard(state: AnalyticsState) {
    val trends = state.habitAnalytics.streakTrends
    InsightCard(
        title = "Streak trend",
        icon = Icons.Default.LocalFireDepartment,
        accent = InsightsAmber,
    ) {
        if (trends.isEmpty()) {
            EmptyInsight("Add a habit and record real days to see streak trends.")
        } else {
            trends.take(5).forEach { trend ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = trend.name,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = streakDeltaLabel(
                                    trend.currentStreakDays,
                                    trend.sevenDaysAgoStreakDays,
                                ),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${trend.currentStreakDays}d",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = InsightsAmber,
                            )
                            Text(
                                text = "best ${trend.longestStreakDays}d",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (trends.size > 5) {
                Text(
                    text = "+${trends.size - 5} more habits",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        FormulaLabel(AnalyticsLabels.STREAK_TREND)
    }
}

@Composable
private fun TaskCard(state: AnalyticsState) {
    val throughput = state.taskThroughput
    InsightCard(
        title = "Task throughput",
        icon = Icons.Default.Checklist,
        accent = InsightsBlue,
    ) {
        if (!throughput.hasThroughputData) {
            EmptyInsight("No task activity in this range yet. Completed tasks with a completion date show here.")
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                BigStat(
                    value = "${throughput.completedInRange}",
                    label = "tasks completed",
                    accent = InsightsBlue,
                )
                Column {
                    Text(
                        text = "${formatPerWeek(throughput.completedPerWeek)} per week",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Created ${throughput.createdInRange} · Skipped ${throughput.skippedInRange}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (throughput.undatedCompletedCount > 0) {
                Text(
                    text = "${throughput.undatedCompletedCount} older completed tasks have no completion date " +
                        "and are not in the chart.",
                    fontSize = 11.sp,
                    color = InsightsAmber,
                )
            }
            AnalyticsBarChart(
                values = throughput.dailyCompleted.map { it.count.toFloat() },
                barColor = InsightsBlue,
                contentDescription = "Task completions per day for the last ${state.rangeDays} days. " +
                    "${throughput.completedInRange} completed tasks.",
            )
        }
        FormulaLabel(AnalyticsLabels.TASK_THROUGHPUT)
    }
}

@Composable
private fun FocusCard(state: AnalyticsState) {
    val focus = state.focusTotals
    InsightCard(
        title = "Focus totals",
        icon = Icons.Default.PlayArrow,
        accent = InsightsPurple,
    ) {
        if (!focus.hasFocusData) {
            EmptyInsight("No completed focus sessions in this range yet.")
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                BigStat(
                    value = formatDuration(focus.totalFocusMillis),
                    label = "total focus time",
                    accent = InsightsPurple,
                )
                Column {
                    Text(
                        text = "${focus.completedSessions} completed sessions",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Avg ${formatDuration(focus.averageFocusMillis)} · " +
                            "${focus.totalInterruptions} interruptions",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            AnalyticsBarChart(
                values = focus.dailyFocusMillis.map { it.millis / 60_000f },
                barColor = InsightsPurple,
                contentDescription = "Focus minutes per day for the last ${state.rangeDays} days. " +
                    "Total ${formatDuration(focus.totalFocusMillis)}.",
            )
        }
        FormulaLabel(AnalyticsLabels.FOCUS_TOTAL)
    }
}

@Composable
private fun AchievementsCard(
    achievements: List<Achievement>,
    unlocked: Int,
) {
    InsightCard(
        title = "Achievements",
        icon = Icons.Default.Star,
        accent = InsightsOrange,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BigStat(
                value = "$unlocked/${achievements.size}",
                label = "unlocked from real history",
                accent = InsightsOrange,
            )
        }
        SimpleProgress(unlocked.toFloat() / achievements.size.coerceAtLeast(1))

        achievements.forEach { achievement ->
            val achieved = achievement.achieved
            val tint = if (achieved) InsightsGreen else MaterialTheme.colorScheme.onSurfaceVariant
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = if (achieved) InsightsGreen.copy(alpha = 0.10f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (achieved) InsightsGreen.copy(alpha = 0.4f)
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                ),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (achieved) Icons.Default.CheckCircle else Icons.Default.Lock,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = achievement.title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (achieved) "Earned" else achievement.progressLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = tint,
                        )
                    }
                    Text(
                        text = achievement.description,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = achievement.evidence,
                        fontSize = 11.sp,
                        fontWeight = if (achieved) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (achieved) InsightsGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!achieved) {
                        SimpleProgress(achievement.progress)
                    }
                }
            }
        }
        FormulaLabel(AnalyticsLabels.ACHIEVEMENTS)
    }
}

private fun formatAverage(value: Double?): String =
    if (value == null) "—" else String.format(Locale.getDefault(), "%.1f", value)

private fun formatPerWeek(value: Double): String =
    String.format(Locale.getDefault(), "%.1f", value)

private fun formatDuration(millis: Long): String {
    val totalMinutes = millis.coerceAtLeast(0L) / 60_000L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
        hours > 0 -> "${hours}h"
        else -> "${minutes}m"
    }
}

private fun streakDeltaLabel(current: Int, sevenDaysAgo: Int?): String {
    if (sevenDaysAgo == null) return "Streak today: $current days"
    val delta = current - sevenDaysAgo
    return when {
        delta > 0 -> "+$delta days vs 7 days ago"
        delta < 0 -> "$delta days vs 7 days ago"
        else -> "Same as 7 days ago"
    }
}

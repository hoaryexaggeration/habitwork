package com.habitwork.app.analytics.ui

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.habitwork.app.R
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
import com.habitwork.app.ui.theme.HabitAccents
import com.habitwork.app.ui.theme.HabitTints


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
                        HabitTints.Midnight,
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
                        contentDescription = stringResource(R.string.streaks_back),
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Column {
                    Text(
                        text = stringResource(R.string.analytics_insights),
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.analytics_your_real_progress_explained),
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
                            text = stringResource(R.string.analytics_all_numbers_come_from_local_data_on_this_pho),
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
                        text = pluralStringResource(R.plurals.analytics_days, days, days),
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
                    .background(Brush.horizontalGradient(listOf(HabitAccents.Amber, HabitAccents.Orange))),
            )
        }
    }
}

@Composable
private fun MoodCard(state: AnalyticsState) {
    val trend = state.moodTrend
    InsightCard(
        title = stringResource(R.string.analytics_mood_trend),
        icon = Icons.Default.Mood,
        accent = HabitAccents.Pink,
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
                    label = stringResource(R.string.analytics_average_mood_out_of_10),
                    accent = HabitAccents.Pink,
                )
                Column {
                    Text(
                        text = pluralStringResource(
                            R.plurals.analytics_rated_days,
                            trend.ratedDays,
                            trend.ratedDays,
                        ),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(
                            R.string.analytics_best_lowest,
                            trend.bestMood ?: 0,
                            trend.lowestMood ?: 0,
                        ),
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
                lineColor = HabitAccents.Pink,
                contentDescription = stringResource(
                    R.string.analytics_mood_chart_desc,
                    state.rangeDays,
                    trend.ratedDays,
                    formatAverage(trend.averageMood),
                ),
            )
        }
        FormulaLabel(AnalyticsLabels.MOOD_AVERAGE)
    }
}

@Composable
private fun HabitCard(state: AnalyticsState) {
    val analytics = state.habitAnalytics
    InsightCard(
        title = stringResource(R.string.analytics_habit_completion),
        icon = Icons.Default.CheckCircle,
        accent = HabitAccents.Green,
    ) {
        if (!analytics.hasCompletionData) {
            EmptyInsight(stringResource(R.string.analytics_empty_habit_completion))
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                BigStat(
                    value = stringResource(R.string.analytics_percent_value, analytics.completionRatePercent),
                    label = stringResource(R.string.analytics_completion_rate),
                    accent = HabitAccents.Green,
                )
                Column {
                    Text(
                        text = stringResource(
                            R.string.analytics_completed_of_scheduled,
                            analytics.completedDays,
                            analytics.scheduledDays,
                        ),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = pluralStringResource(
                            R.plurals.analytics_frozen_days,
                            analytics.frozenDays,
                            analytics.frozenDays,
                        ),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            AnalyticsBarChart(
                values = analytics.dailyCompletions.map { it.count.toFloat() },
                barColor = HabitAccents.Green,
                contentDescription = stringResource(
                    R.string.analytics_habit_chart_desc,
                    state.rangeDays,
                    analytics.completedDays,
                ),
            )
        }
        FormulaLabel(AnalyticsLabels.HABIT_COMPLETION_RATE)
    }
}

@Composable
private fun StreakCard(state: AnalyticsState) {
    val trends = state.habitAnalytics.streakTrends
    InsightCard(
        title = stringResource(R.string.analytics_streak_trend),
        icon = Icons.Default.LocalFireDepartment,
        accent = HabitAccents.Amber,
    ) {
        if (trends.isEmpty()) {
            EmptyInsight(stringResource(R.string.analytics_empty_streak_trends))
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
                                text = stringResource(R.string.analytics_days_short, trend.currentStreakDays),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = HabitAccents.Amber,
                            )
                            Text(
                                text = stringResource(R.string.analytics_best_days, trend.longestStreakDays),
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (trends.size > 5) {
                Text(
                    text = pluralStringResource(
                        R.plurals.analytics_more_habits,
                        trends.size - 5,
                        trends.size - 5,
                    ),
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
        title = stringResource(R.string.analytics_task_throughput),
        icon = Icons.Default.Checklist,
        accent = HabitAccents.Blue,
    ) {
        if (!throughput.hasThroughputData) {
            EmptyInsight(stringResource(R.string.analytics_empty_task_activity))
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                BigStat(
                    value = "${throughput.completedInRange}",
                    label = stringResource(R.string.analytics_tasks_completed),
                    accent = HabitAccents.Blue,
                )
                Column {
                    Text(
                        text = stringResource(
                            R.string.analytics_per_week,
                            formatPerWeek(throughput.completedPerWeek),
                        ),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(
                            R.string.analytics_created_skipped,
                            throughput.createdInRange,
                            throughput.skippedInRange,
                        ),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (throughput.undatedCompletedCount > 0) {
                Text(
                    text = stringResource(
                        R.string.analytics_undated_tasks_note,
                        throughput.undatedCompletedCount,
                    ),
                    fontSize = 11.sp,
                    color = HabitAccents.Amber,
                )
            }
            AnalyticsBarChart(
                values = throughput.dailyCompleted.map { it.count.toFloat() },
                barColor = HabitAccents.Blue,
                contentDescription = stringResource(
                    R.string.analytics_task_chart_desc,
                    state.rangeDays,
                    throughput.completedInRange,
                ),
            )
        }
        FormulaLabel(AnalyticsLabels.TASK_THROUGHPUT)
    }
}

@Composable
private fun FocusCard(state: AnalyticsState) {
    val focus = state.focusTotals
    InsightCard(
        title = stringResource(R.string.analytics_focus_totals),
        icon = Icons.Default.PlayArrow,
        accent = HabitAccents.Purple,
    ) {
        if (!focus.hasFocusData) {
            EmptyInsight(stringResource(R.string.analytics_empty_focus))
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                BigStat(
                    value = formatDuration(focus.totalFocusMillis),
                    label = stringResource(R.string.analytics_total_focus_time),
                    accent = HabitAccents.Purple,
                )
                Column {
                    Text(
                        text = pluralStringResource(
                        R.plurals.analytics_completed_sessions,
                        focus.completedSessions,
                        focus.completedSessions,
                    ),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(
                            R.string.analytics_focus_avg_interruptions,
                            formatDuration(focus.averageFocusMillis),
                            focus.totalInterruptions,
                        ),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            AnalyticsBarChart(
                values = focus.dailyFocusMillis.map { it.millis / 60_000f },
                barColor = HabitAccents.Purple,
                contentDescription = stringResource(
                    R.string.analytics_focus_chart_desc,
                    state.rangeDays,
                    formatDuration(focus.totalFocusMillis),
                ),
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
        title = stringResource(R.string.analytics_achievements),
        icon = Icons.Default.Star,
        accent = HabitAccents.Orange,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BigStat(
                value = stringResource(R.string.analytics_unlocked_fraction, unlocked, achievements.size),
                label = stringResource(R.string.analytics_unlocked_from_real_history),
                accent = HabitAccents.Orange,
            )
        }
        SimpleProgress(unlocked.toFloat() / achievements.size.coerceAtLeast(1))

        achievements.forEach { achievement ->
            val achieved = achievement.achieved
            val tint = if (achieved) HabitAccents.Green else MaterialTheme.colorScheme.onSurfaceVariant
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = if (achieved) HabitAccents.Green.copy(alpha = 0.10f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (achieved) HabitAccents.Green.copy(alpha = 0.4f)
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
                            text = if (achieved) {
                                stringResource(R.string.analytics_earned)
                            } else {
                                achievement.progressLabel
                            },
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
                        color = if (achieved) HabitAccents.Green else MaterialTheme.colorScheme.onSurfaceVariant,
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

@Composable
private fun formatDuration(millis: Long): String {
    val totalMinutes = millis.coerceAtLeast(0L) / 60_000L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0 && minutes > 0 -> stringResource(R.string.focus_duration_hours_minutes, hours, minutes)
        hours > 0 -> stringResource(R.string.focus_duration_hours, hours)
        else -> stringResource(R.string.focus_duration_minutes_value, minutes)
    }
}

@Composable
private fun streakDeltaLabel(current: Int, sevenDaysAgo: Int?): String {
    if (sevenDaysAgo == null) return stringResource(R.string.analytics_streak_today, current)
    val delta = current - sevenDaysAgo
    return when {
        delta > 0 -> stringResource(R.string.analytics_streak_up, delta)
        delta < 0 -> stringResource(R.string.analytics_streak_down, delta)
        else -> stringResource(R.string.analytics_streak_same)
    }
}

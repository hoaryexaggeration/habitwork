package com.habitwork.app.util

import com.habitwork.app.core.time.AppClock
import com.habitwork.app.core.time.TimeProvider
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object DateUtils {
    val DAY_FORMATTER: DateTimeFormatter = TimeProvider.DAY_FORMATTER
    private val TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm")
    private val DISPLAY_DATE_FORMATTER = DateTimeFormatter.ofPattern("EEE, MMM d")

    fun todayKey(time: TimeProvider = AppClock.provider): String = time.todayKey()

    fun tomorrowKey(time: TimeProvider = AppClock.provider): String =
        time.today().plusDays(1).format(DAY_FORMATTER)

    fun parseDayKey(dayKey: String): LocalDate = LocalDate.parse(dayKey, DAY_FORMATTER)

    fun formatDayKey(dayKey: String): String = parseDayKey(dayKey).format(DISPLAY_DATE_FORMATTER)

    fun formatTime(hour: Int, minute: Int): String {
        return String.format("%02d:%02d", hour, minute)
    }

    fun parseTime(timeString: String): Pair<Int, Int>? {
        return try {
            val parts = timeString.split(":")
            if (parts.size == 2) {
                Pair(parts[0].toInt(), parts[1].toInt())
            } else null
        } catch (e: Exception) {
            null
        }
    }

    fun epochMillisToDate(epochMillis: Long, zone: ZoneId = AppClock.provider.zoneId()): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()

    fun daysBetween(start: LocalDate, end: LocalDate): Long = ChronoUnit.DAYS.between(start, end)

    fun daysSince(epochMillis: Long, time: TimeProvider = AppClock.provider): Long {
        return ChronoUnit.DAYS.between(epochMillisToDate(epochMillis, time.zoneId()), time.today())
    }

    fun streakDays(
        startEpochMillis: Long,
        currentMillis: Long,
        time: TimeProvider = AppClock.provider
    ): Long {
        return ChronoUnit.DAYS.between(
            epochMillisToDate(startEpochMillis, time.zoneId()),
            epochMillisToDate(currentMillis, time.zoneId())
        ) + 1
    }

    fun isToday(dayKey: String, time: TimeProvider = AppClock.provider): Boolean =
        dayKey == time.todayKey()

    fun isPast(dayKey: String, time: TimeProvider = AppClock.provider): Boolean =
        parseDayKey(dayKey).isBefore(time.today())

    fun isFuture(dayKey: String, time: TimeProvider = AppClock.provider): Boolean =
        parseDayKey(dayKey).isAfter(time.today())
}

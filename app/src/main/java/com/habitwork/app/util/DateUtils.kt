package com.habitwork.app.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object DateUtils {
    val DAY_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm")
    private val DISPLAY_DATE_FORMATTER = DateTimeFormatter.ofPattern("EEE, MMM d")

    fun todayKey(): String = LocalDate.now().format(DAY_FORMATTER)

    fun tomorrowKey(): String = LocalDate.now().plusDays(1).format(DAY_FORMATTER)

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

    fun epochMillisToDate(epochMillis: Long): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate()

    fun daysBetween(start: LocalDate, end: LocalDate): Long = ChronoUnit.DAYS.between(start, end)

    fun daysSince(epochMillis: Long): Long {
        return ChronoUnit.DAYS.between(epochMillisToDate(epochMillis), LocalDate.now())
    }

    fun streakDays(startEpochMillis: Long, currentMillis: Long): Long {
        return ChronoUnit.DAYS.between(
            epochMillisToDate(startEpochMillis),
            epochMillisToDate(currentMillis)
        ) + 1
    }

    fun isToday(dayKey: String): Boolean = dayKey == todayKey()

    fun isPast(dayKey: String): Boolean = parseDayKey(dayKey).isBefore(LocalDate.now())

    fun isFuture(dayKey: String): Boolean = parseDayKey(dayKey).isAfter(LocalDate.now())
}

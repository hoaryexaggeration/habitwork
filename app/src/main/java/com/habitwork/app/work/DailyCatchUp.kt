package com.habitwork.app.work

import com.habitwork.app.util.DateUtils
import java.time.LocalDate

object DailyCatchUp {
    const val MAX_BACKFILL_DAYS = 30

    fun daysToProcess(lastProcessedKey: String?, todayKey: String): List<String> {
        val today = DateUtils.parseDayKey(todayKey)
        val yesterday = today.minusDays(1)
        val start: LocalDate = if (lastProcessedKey == null) {
            yesterday
        } else {
            DateUtils.parseDayKey(lastProcessedKey).plusDays(1)
        }
        val minStart = yesterday.minusDays((MAX_BACKFILL_DAYS - 1).toLong())
        val actualStart = if (start.isBefore(minStart)) minStart else start
        val result = mutableListOf<String>()
        var cursor = actualStart
        while (!cursor.isAfter(yesterday)) {
            result.add(cursor.format(DateUtils.DAY_FORMATTER))
            cursor = cursor.plusDays(1)
        }
        return result
    }
}
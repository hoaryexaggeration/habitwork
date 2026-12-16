package com.habitwork.app.core.time

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Single source for the current instant and device timezone.
 * Domain and data code should accept a TimeProvider instead of calling system time APIs.
 */
interface TimeProvider {
    fun nowInstant(): Instant

    fun zoneId(): ZoneId

    fun nowMillis(): Long = nowInstant().toEpochMilli()

    fun today(): LocalDate = LocalDate.ofInstant(nowInstant(), zoneId())

    fun nowLocalDateTime(): LocalDateTime = LocalDateTime.ofInstant(nowInstant(), zoneId())

    fun todayKey(): String = today().format(DAY_FORMATTER)

    companion object {
        val DAY_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    }
}

class SystemTimeProvider : TimeProvider {
    override fun nowInstant(): Instant = Instant.now()

    override fun zoneId(): ZoneId = ZoneId.systemDefault()
}

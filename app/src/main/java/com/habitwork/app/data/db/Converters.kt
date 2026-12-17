package com.habitwork.app.data.db

import androidx.room.TypeConverter
import com.habitwork.app.core.time.AppClock
import com.habitwork.app.core.time.TimeProvider
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class Converters {
    @TypeConverter
    fun fromLocalDateTime(value: LocalDateTime?): Long? =
        value?.atZone(AppClock.provider.zoneId())?.toEpochSecond()

    @TypeConverter
    fun toLocalDateTime(value: Long?): LocalDateTime? =
        value?.let {
            LocalDateTime.ofInstant(Instant.ofEpochSecond(it), AppClock.provider.zoneId())
        }

    @TypeConverter
    fun fromLocalDate(value: LocalDate?): String? =
        value?.format(TimeProvider.DAY_FORMATTER)

    @TypeConverter
    fun toLocalDate(value: String?): LocalDate? =
        value?.let { LocalDate.parse(it, TimeProvider.DAY_FORMATTER) }
}

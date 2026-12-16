package com.habitwork.app.data.db

import androidx.room.TypeConverter
import com.habitwork.app.core.time.AppClock
import java.time.Instant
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
}

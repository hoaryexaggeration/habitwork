package com.habitwork.app.core.time

import java.time.Instant
import java.time.ZoneId

class FixedTimeProvider(
    private var instant: Instant,
    private val zone: ZoneId
) : TimeProvider {
    override fun nowInstant(): Instant = instant

    override fun zoneId(): ZoneId = zone

    fun setInstant(newInstant: Instant) {
        instant = newInstant
    }
}

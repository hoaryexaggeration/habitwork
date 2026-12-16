package com.habitwork.app.core.time

/**
 * Default TimeProvider for existing static call sites and Room type converters.
 * Production always uses the system clock and system timezone.
 * Tests may swap the provider and must call reset() after each test.
 */
object AppClock {
    @Volatile
    var provider: TimeProvider = SystemTimeProvider()

    fun reset() {
        provider = SystemTimeProvider()
    }
}

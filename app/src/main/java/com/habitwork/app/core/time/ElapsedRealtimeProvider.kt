package com.habitwork.app.core.time

import android.content.Context
import android.os.SystemClock
import android.provider.Settings

/**
 * Monotonic elapsed time and boot identity.
 * Active focus time must use this source, not wall-clock time.
 */
interface ElapsedRealtimeProvider {
    fun elapsedRealtimeMillis(): Long
    fun bootCount(): Int?
}

class SystemElapsedRealtimeProvider(
    context: Context,
) : ElapsedRealtimeProvider {
    private val appContext = context.applicationContext

    override fun elapsedRealtimeMillis(): Long = SystemClock.elapsedRealtime()

    override fun bootCount(): Int? = runCatching {
        Settings.Global.getInt(appContext.contentResolver, Settings.Global.BOOT_COUNT)
    }.getOrNull()
}

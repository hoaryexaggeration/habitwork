package com.habitwork.app.data.repository

import android.content.Context

/** Remembers nudge ids that already produced a notification, to avoid repeat alerts. */
class NudgeNotificationStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun notifiedIds(): Set<String> =
        prefs.getStringSet(KEY_NOTIFIED, emptySet()).orEmpty().toSet()

    fun markNotified(ids: Collection<String>) {
        if (ids.isEmpty()) return
        val merged = LinkedHashSet(notifiedIds())
        merged.addAll(ids)
        val trimmed = merged.toList().takeLast(MAX_IDS).toCollection(LinkedHashSet())
        prefs.edit().putStringSet(KEY_NOTIFIED, trimmed).apply()
    }

    fun clear() {
        prefs.edit().remove(KEY_NOTIFIED).apply()
    }

    private companion object {
        const val PREFS_NAME = "habitwork_nudge_notifications"
        const val KEY_NOTIFIED = "notified_nudge_ids"
        const val MAX_IDS = 100
    }
}

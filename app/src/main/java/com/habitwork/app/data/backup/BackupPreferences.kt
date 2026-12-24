package com.habitwork.app.data.backup

import android.content.Context
import com.habitwork.app.domain.backup.BackupLocalState

/** Local backup flags keyed by signed-in user ID. Backup is OFF by default. */
class BackupPreferences(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("habitwork_backup", Context.MODE_PRIVATE)

    fun localState(userId: String): BackupLocalState = BackupLocalState(
        userId = userId,
        enabled = prefs.getBoolean("backup_enabled_$userId", false),
        lastRevision = prefs.getInt("last_revision_$userId", 0),
        lastBackupAtMillis = prefs.getLong("last_backup_at_$userId", 0L).takeIf { it > 0L },
        dirty = prefs.getBoolean("dirty_$userId", false),
        conflict = prefs.getBoolean("conflict_$userId", false),
        restoring = prefs.getBoolean("restoring_$userId", false),
    )

    fun isEnabled(userId: String): Boolean = prefs.getBoolean("backup_enabled_$userId", false)
    fun setEnabled(userId: String, enabled: Boolean) {
        prefs.edit().putBoolean("backup_enabled_$userId", enabled).apply()
    }

    fun lastRevision(userId: String): Int = prefs.getInt("last_revision_$userId", 0)
    fun setLastRevision(userId: String, revision: Int) {
        prefs.edit().putInt("last_revision_$userId", revision).apply()
    }

    fun lastBackupAt(userId: String): Long? =
        prefs.getLong("last_backup_at_$userId", 0L).takeIf { it > 0L }

    fun setLastBackupAt(userId: String, millis: Long) {
        prefs.edit().putLong("last_backup_at_$userId", millis).apply()
    }

    fun isDirty(userId: String): Boolean = prefs.getBoolean("dirty_$userId", false)
    fun setDirty(userId: String, dirty: Boolean) {
        prefs.edit().putBoolean("dirty_$userId", dirty).apply()
    }

    fun isConflict(userId: String): Boolean = prefs.getBoolean("conflict_$userId", false)
    fun setConflict(userId: String, conflict: Boolean) {
        prefs.edit().putBoolean("conflict_$userId", conflict).apply()
    }

    fun isRestoring(userId: String): Boolean = prefs.getBoolean("restoring_$userId", false)
    fun setRestoring(userId: String, restoring: Boolean) {
        prefs.edit().putBoolean("restoring_$userId", restoring).apply()
    }
}

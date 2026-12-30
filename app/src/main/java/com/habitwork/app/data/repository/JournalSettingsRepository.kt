package com.habitwork.app.data.repository

import android.content.Context
import com.habitwork.app.domain.journal.JournalPrivacy
import com.habitwork.app.domain.repository.JournalSettingsRepository

class SharedPreferencesJournalSettingsRepository(
    context: Context,
) : JournalSettingsRepository {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun arePreviewsHidden(): Boolean =
        prefs.getBoolean(KEY_PREVIEWS_HIDDEN, JournalPrivacy.DEFAULT_HIDE_PREVIEWS)

    override fun setPreviewsHidden(hidden: Boolean) {
        prefs.edit().putBoolean(KEY_PREVIEWS_HIDDEN, hidden).apply()
    }

    override fun wereDefaultTemplatesSeeded(): Boolean =
        prefs.getBoolean(KEY_TEMPLATES_SEEDED, JournalPrivacy.DEFAULT_TEMPLATES_SEEDED)

    override fun markDefaultTemplatesSeeded() {
        prefs.edit().putBoolean(KEY_TEMPLATES_SEEDED, true).apply()
    }

    override fun isJournalEncryptionMigrated(): Boolean =
        prefs.getBoolean(KEY_ENCRYPTION_MIGRATED, false)

    override fun markJournalEncryptionMigrated() {
        prefs.edit().putBoolean(KEY_ENCRYPTION_MIGRATED, true).apply()
    }

    private companion object {
        const val PREFS_NAME = "habitwork_journal_settings"
        const val KEY_PREVIEWS_HIDDEN = "previews_hidden"
        const val KEY_TEMPLATES_SEEDED = "templates_seeded_v1"
        const val KEY_ENCRYPTION_MIGRATED = "encryption_migrated_v1"
    }
}

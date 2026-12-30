package com.habitwork.app.domain.repository

/** Local-only journal privacy and one-time seed flags. */
interface JournalSettingsRepository {
    fun arePreviewsHidden(): Boolean
    fun setPreviewsHidden(hidden: Boolean)
    fun wereDefaultTemplatesSeeded(): Boolean
    fun markDefaultTemplatesSeeded()
    fun isJournalEncryptionMigrated(): Boolean
    fun markJournalEncryptionMigrated()
}

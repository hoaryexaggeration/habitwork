package com.habitwork.app.domain.journal

import com.habitwork.app.domain.repository.JournalSettingsRepository

class FakeJournalSettingsRepository(
    var previewsHiddenValue: Boolean = JournalPrivacy.DEFAULT_HIDE_PREVIEWS,
    var seededValue: Boolean = JournalPrivacy.DEFAULT_TEMPLATES_SEEDED,
    var encryptionMigratedValue: Boolean = false,
) : JournalSettingsRepository {
    override fun arePreviewsHidden(): Boolean = previewsHiddenValue

    override fun setPreviewsHidden(hidden: Boolean) {
        previewsHiddenValue = hidden
    }

    override fun wereDefaultTemplatesSeeded(): Boolean = seededValue

    override fun markDefaultTemplatesSeeded() {
        seededValue = true
    }

    override fun isJournalEncryptionMigrated(): Boolean = encryptionMigratedValue

    override fun markJournalEncryptionMigrated() {
        encryptionMigratedValue = true
    }
}

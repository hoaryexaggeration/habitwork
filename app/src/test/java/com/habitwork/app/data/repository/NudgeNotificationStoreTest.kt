package com.habitwork.app.data.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.TestApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
class NudgeNotificationStoreTest {

    private lateinit var store: NudgeNotificationStore

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        store = NudgeNotificationStore(context)
        store.clear()
    }

    @Test
    fun marksAndReadsNotifiedIds() {
        store.markNotified(listOf("n1", "n2"))
        store.markNotified(listOf("n2", "n3"))

        assertEquals(setOf("n1", "n2", "n3"), store.notifiedIds())
    }

    @Test
    fun ignoresEmptyLists() {
        store.markNotified(emptyList())

        assertTrue(store.notifiedIds().isEmpty())
    }

    @Test
    fun clearRemovesAllIds() {
        store.markNotified(listOf("n1"))
        store.clear()

        assertTrue(store.notifiedIds().isEmpty())
    }

    @Test
    fun keepsAtMostHundredIds() {
        val ids = (1..105).map { "n$it" }
        store.markNotified(ids)

        val saved = store.notifiedIds()
        assertEquals(100, saved.size)
        assertTrue(saved.contains("n105"))
    }
}

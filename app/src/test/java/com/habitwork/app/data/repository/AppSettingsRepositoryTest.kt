package com.habitwork.app.data.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.TestApplication
import com.habitwork.app.domain.settings.AppSettings
import com.habitwork.app.domain.settings.ReduceMotionMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
class AppSettingsRepositoryTest {

    private lateinit var context: Context
    private lateinit var repository: SharedPreferencesAppSettingsRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("habitwork_app_settings", Context.MODE_PRIVATE)
            .edit().clear().commit()
        repository = SharedPreferencesAppSettingsRepository(context)
    }

    @After
    fun tearDown() {
        context.getSharedPreferences("habitwork_app_settings", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun defaultsAreHapticsOnAndFollowSystemMotion() {
        val defaults = repository.get()
        assertTrue(defaults.hapticsEnabled)
        assertEquals(ReduceMotionMode.FOLLOW_SYSTEM, defaults.reduceMotion)
    }

    @Test
    fun settingsRoundTrip() {
        val settings = AppSettings(
            hapticsEnabled = false,
            reduceMotion = ReduceMotionMode.ALWAYS_REDUCE,
        )
        repository.set(settings)
        assertEquals(settings, repository.get())
        assertEquals(settings, SharedPreferencesAppSettingsRepository(context).get())
    }

    @Test
    fun unknownMotionValueFallsBackToFollowSystem() {
        context.getSharedPreferences("habitwork_app_settings", Context.MODE_PRIVATE)
            .edit()
            .putString("reduce_motion", "SOMETHING_ELSE")
            .commit()

        val settings = repository.get()
        assertTrue(settings.hapticsEnabled)
        assertEquals(ReduceMotionMode.FOLLOW_SYSTEM, settings.reduceMotion)
    }

    @Test
    fun observeStartsWithCurrentSettings() = runTest {
        val settings = AppSettings(
            hapticsEnabled = false,
            reduceMotion = ReduceMotionMode.ALWAYS_REDUCE,
        )
        repository.set(settings)
        assertEquals(settings, repository.observe().first())
    }
}

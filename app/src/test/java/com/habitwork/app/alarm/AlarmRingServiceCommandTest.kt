package com.habitwork.app.alarm

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.habitwork.app.TestApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApplication::class)
class AlarmRingServiceCommandTest {

    @Test
    fun stopReminderTargetsOnlyTheGivenReminder() {
        val app = ApplicationProvider.getApplicationContext<Application>()

        AlarmRingService.stopReminder(app, 42L)

        val intent = shadowOf(app).nextStartedService
        assertNotNull(intent)
        assertEquals(AlarmRingService::class.java.name, intent.component?.className)
        assertEquals(AlarmRingService.ACTION_STOP_REMINDER, intent.action)
        assertEquals(42L, intent.getLongExtra(AlarmReceiver.EXTRA_REMINDER_ID, -1L))
    }

    @Test
    fun stopReminderIgnoresInvalidReminderId() {
        val app = ApplicationProvider.getApplicationContext<Application>()

        AlarmRingService.stopReminder(app, -1L)

        assertNull(shadowOf(app).nextStartedService)
    }
}

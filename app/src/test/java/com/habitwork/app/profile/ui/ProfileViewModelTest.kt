package com.habitwork.app.profile.ui

import com.habitwork.app.core.time.TimeProvider
import com.habitwork.app.domain.backup.BackupMetadata
import com.habitwork.app.domain.repository.BackupRepository
import com.habitwork.app.domain.repository.ContactRepository
import com.habitwork.app.domain.repository.FocusRepository
import com.habitwork.app.domain.repository.HabitHistoryRepository
import com.habitwork.app.domain.repository.HabitRepository
import com.habitwork.app.domain.repository.SocialRepository
import com.habitwork.app.domain.repository.TaskRepository
import com.habitwork.app.domain.social.SocialSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.lang.reflect.Proxy
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun defaultValue(type: Class<*>): Any? = when {
        type == java.lang.Boolean.TYPE -> false
        type == Integer.TYPE -> 0
        type == java.lang.Long.TYPE -> 0L
        type == Void.TYPE -> null
        Flow::class.java.isAssignableFrom(type) -> MutableStateFlow<List<Any>>(emptyList())
        List::class.java.isAssignableFrom(type) -> emptyList<Any>()
        else -> null
    }

    @Suppress("UNCHECKED_CAST")
    private inline fun <reified T> proxy(crossinline handler: (String) -> Any?): T =
        Proxy.newProxyInstance(
            T::class.java.classLoader,
            arrayOf(T::class.java),
        ) { _, method, _ ->
            handler(method.name) ?: defaultValue(method.returnType)
        } as T

    private val timeProvider = object : TimeProvider {
        override fun nowInstant(): Instant = Instant.parse("2026-12-24T12:00:00Z")
        override fun zoneId() = ZoneOffset.UTC
    }

    private fun signedIn(id: String = "u1") = SocialSession(
        userId = id,
        email = "u@example.com",
        username = "user_1",
        displayName = "User One",
        accessToken = "a",
        refreshToken = "r",
    )

    @Test
    fun restorePromptShowsOnlyWhenSignedInEmptyPhoneAndCloudCopyExists() {
        val sessionFlow = MutableStateFlow<SocialSession?>(null)
        var hasLocal = false
        var metadata: BackupMetadata? = BackupMetadata(
            revision = 3,
            schemaVersion = 1,
            appVersion = "1.0.1",
            sizeBytes = 4096,
            updatedAt = "2026-12-24T08:00:00Z",
            deviceLabel = "Old phone",
        )
        val social = proxy<SocialRepository> { name ->
            if (name == "getSession") sessionFlow else null
        }
        val backup = proxy<BackupRepository> { name ->
            when (name) {
                "getSession" -> sessionFlow
                "hasLocalData" -> hasLocal
                "getCloudMetadata" -> metadata
                else -> null
            }
        }
        val vm = ProfileViewModel(
            habitRepository = proxy<HabitRepository> { null },
            historyRepository = proxy<HabitHistoryRepository> { null },
            taskRepository = proxy<TaskRepository> { null },
            contactRepository = proxy<ContactRepository> { null },
            focusRepository = proxy<FocusRepository> { null },
            timeProvider = timeProvider,
            socialRepository = social,
            backupRepository = backup,
        )

        // Signed out: no prompt.
        vm.refreshCloudRestore()
        assertFalse(vm.state.value.cloudRestoreAvailable)

        // Signed in, empty phone, cloud copy exists: show prompt with device and date.
        sessionFlow.value = signedIn()
        vm.refreshCloudRestore()
        assertTrue(vm.state.value.cloudRestoreAvailable)
        assertEquals("Old phone · 2026-12-24", vm.state.value.cloudRestoreLabel)

        // Phone already has local data: hide prompt.
        hasLocal = true
        vm.refreshCloudRestore()
        assertFalse(vm.state.value.cloudRestoreAvailable)

        // Empty phone but no cloud copy: hide prompt.
        hasLocal = false
        metadata = null
        vm.refreshCloudRestore()
        assertFalse(vm.state.value.cloudRestoreAvailable)
    }
}

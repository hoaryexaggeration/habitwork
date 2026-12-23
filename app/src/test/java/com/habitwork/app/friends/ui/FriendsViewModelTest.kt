package com.habitwork.app.friends.ui

import com.habitwork.app.data.remote.InMemoryTokenStore
import com.habitwork.app.data.remote.RemoteSocialRepository
import com.habitwork.app.data.remote.SocialApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FriendsViewModelTest {

    private lateinit var server: MockWebServer
    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        server.shutdown()
    }

    @Test
    fun signedOutFriendsStateMakesNoNetworkCall() {
        val baseUrl = server.url("/").toString().trimEnd('/')
        val store = InMemoryTokenStore()
        val repository = RemoteSocialRepository(
            SocialApiClient(baseUrl, OkHttpClient(), store),
            store,
            baseUrl,
        )
        val viewModel = FriendsViewModel(repository)
        val state = viewModel.state.value
        assertFalse(state.signedIn)
        assertFalse(state.isLoading)
        assertTrue(state.loadedOnce)
        assertEquals(0, server.requestCount)
        assertTrue(state.friends.isEmpty())
    }
}

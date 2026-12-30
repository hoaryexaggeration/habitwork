package com.habitwork.app.data.remote

import com.habitwork.app.domain.social.SocialApiException
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class PasswordResetApiTest {

    private lateinit var server: MockWebServer
    private lateinit var repository: RemoteSocialRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val baseUrl = server.url("/").toString().trimEnd('/')
        val store = InMemoryTokenStore()
        val client = SocialApiClient(baseUrl, OkHttpClient(), store)
        repository = RemoteSocialRepository(client, store, baseUrl)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun forgotPostsEmailWithoutAuthHeader() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(202).setBody(
                """{"message":"If an account exists for that email, a reset code has been sent."}"""
            )
        )

        repository.requestPasswordReset(" User@Example.com ")

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/auth/password/forgot", request.path)
        assertNull(request.getHeader("Authorization"))
        assertEquals("""{"email":"user@example.com"}""", request.body.readUtf8())
    }

    @Test
    fun resetPostsEmailCodeAndPasswordWithoutAuthHeader() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"message":"Password updated. Sign in with your new password."}"""
            )
        )

        repository.resetPassword(" User@Example.com ", " 123456 ", "new-password-123")

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/auth/password/reset", request.path)
        assertNull(request.getHeader("Authorization"))
        assertEquals(
            """{"email":"user@example.com","code":"123456","newPassword":"new-password-123"}""",
            request.body.readUtf8(),
        )
    }

    @Test
    fun invalidCodeMapsServerErrorShape() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(400).setBody(
                """{"error":{"code":"INVALID_RESET_CODE","message":"That reset code is not valid. Request a new code.","field":"code"}}"""
            )
        )
        try {
            repository.resetPassword("user@example.com", "123456", "new-password-123")
            fail("Expected SocialApiException")
        } catch (e: SocialApiException) {
            assertEquals("INVALID_RESET_CODE", e.code)
            assertEquals("That reset code is not valid. Request a new code.", e.message)
            assertEquals("code", e.field)
            assertEquals(400, e.httpStatus)
        }
    }

    @Test
    fun rateLimitedMapsServerErrorShape() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(429).setBody(
                """{"error":{"code":"RATE_LIMITED","message":"Too many requests. Try again later."}}"""
            )
        )
        try {
            repository.requestPasswordReset("user@example.com")
            fail("Expected SocialApiException")
        } catch (e: SocialApiException) {
            assertEquals("RATE_LIMITED", e.code)
            assertEquals("Too many requests. Try again later.", e.message)
            assertNull(e.field)
            assertEquals(429, e.httpStatus)
            assertTrue(e.httpStatus >= 400)
        }
    }
}

package com.habitwork.app.data.remote

import com.habitwork.app.domain.social.ReportReason
import com.habitwork.app.domain.social.SocialApiException
import com.habitwork.app.domain.social.SocialSession
import com.habitwork.app.domain.social.UserRelation
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class SocialApiClientTest {

    private lateinit var server: MockWebServer
    private lateinit var store: InMemoryTokenStore
    private lateinit var repository: RemoteSocialRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        store = InMemoryTokenStore()
        repository = buildRepository(store)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun buildRepository(tokenStore: TokenStore): RemoteSocialRepository {
        val baseUrl = server.url("/").toString().trimEnd('/')
        val client = SocialApiClient(baseUrl, OkHttpClient(), tokenStore)
        return RemoteSocialRepository(client, tokenStore, baseUrl)
    }

    private fun authJson(
        accessToken: String = "access-1",
        refreshToken: String = "refresh-1",
        username: String = "alice_1",
    ): String = """
        {
          "user": {
            "id": "11111111-1111-1111-1111-111111111111",
            "email": "alice@example.com",
            "username": "$username",
            "displayName": "Alice A",
            "bio": null,
            "avatarInitials": "AA",
            "createdAt": "2026-12-22T10:00:00.000Z"
          },
          "accessToken": "$accessToken",
          "refreshToken": "$refreshToken"
        }
    """.trimIndent()

    private fun signedInStore(): InMemoryTokenStore = InMemoryTokenStore(
        SocialSession(
            userId = "11111111-1111-1111-1111-111111111111",
            email = "alice@example.com",
            username = "alice_1",
            displayName = "Alice A",
            accessToken = "old-access",
            refreshToken = "old-refresh",
        )
    )

    @Test
    fun registerPostsExpectedJsonAndSavesSession() = runTest {
        server.enqueue(MockResponse().setResponseCode(201).setBody(authJson()))
        val profile = repository.register(
            email = "alice@example.com",
            password = "password123",
            username = "alice_1",
            displayName = "Alice A",
        )
        assertEquals("alice_1", profile.username)
        assertEquals("alice@example.com", profile.email)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/auth/register", request.path)
        assertTrue(request.getHeader("Content-Type")!!.startsWith("application/json"))
        val body = request.body.readUtf8()
        assertTrue(body.contains("\"email\":\"alice@example.com\""))
        assertTrue(body.contains("\"username\":\"alice_1\""))
        assertTrue(body.contains("\"displayName\":\"Alice A\""))
        assertTrue(body.contains("\"password\":\"password123\""))

        val session = store.session.value
        assertNotNull(session)
        assertEquals("access-1", session!!.accessToken)
        assertEquals("refresh-1", session.refreshToken)
        assertEquals("alice_1", session.username)
    }

    @Test
    fun loginErrorMapsServerErrorShape() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(409).setBody(
                """{"error":{"code":"USERNAME_TAKEN","message":"That username is already taken.","field":"username"}}"""
            )
        )
        try {
            repository.register("a@b.com", "password123", "alice_1", "Alice")
            fail("Expected SocialApiException")
        } catch (e: SocialApiException) {
            assertEquals("USERNAME_TAKEN", e.code)
            assertEquals("That username is already taken.", e.message)
            assertEquals("username", e.field)
            assertEquals(409, e.httpStatus)
        }
        assertNull(store.session.value)
    }

    @Test
    fun refreshOn401RetriesOnceAndSavesRotatedTokens() = runTest {
        store = signedInStore()
        repository = buildRepository(store)
        server.enqueue(
            MockResponse().setResponseCode(401).setBody(
                """{"error":{"code":"TOKEN_EXPIRED","message":"Your session expired. Sign in again."}}"""
            )
        )
        server.enqueue(MockResponse().setResponseCode(200).setBody(authJson("new-access", "new-refresh")))
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"user":{"id":"11111111-1111-1111-1111-111111111111","email":"alice@example.com","username":"alice_1","displayName":"Alice A","bio":null,"avatarInitials":"AA"},"privacy":{"discoverable":true,"showBio":false,"allowRequests":true}}"""
            )
        )
        val snapshot = repository.getMe()
        assertEquals("alice_1", snapshot.user.username)
        assertEquals(3, server.requestCount)

        val first = server.takeRequest()
        assertEquals("/api/v1/me", first.path)
        assertEquals("Bearer old-access", first.getHeader("Authorization"))

        val refresh = server.takeRequest()
        assertEquals("/api/v1/auth/refresh", refresh.path)
        assertEquals(null, refresh.getHeader("Authorization"))
        assertEquals("""{"refreshToken":"old-refresh"}""", refresh.body.readUtf8())

        val retry = server.takeRequest()
        assertEquals("/api/v1/me", retry.path)
        assertEquals("Bearer new-access", retry.getHeader("Authorization"))

        val session = store.session.value
        assertNotNull(session)
        assertEquals("new-access", session!!.accessToken)
        assertEquals("new-refresh", session.refreshToken)
    }

    @Test
    fun failedRefreshSignsOutWithoutLooping() = runTest {
        store = signedInStore()
        repository = buildRepository(store)
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":{"code":"TOKEN_EXPIRED","message":"Expired."}}"""))
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":{"code":"UNAUTHENTICATED","message":"Signed out."}}"""))
        try {
            repository.getMe()
            fail("Expected SocialApiException")
        } catch (e: SocialApiException) {
            assertEquals("SESSION_EXPIRED", e.code)
            assertEquals(401, e.httpStatus)
        }
        assertEquals(2, server.requestCount)
        assertNull(store.session.value)
    }

    @Test
    fun offlineFailureMapsToOffline() = runTest {
        store = signedInStore()
        repository = buildRepository(store)
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        try {
            repository.listFriends()
            fail("Expected SocialApiException")
        } catch (e: SocialApiException) {
            assertEquals("OFFLINE", e.code)
            assertTrue(e.message.contains("offline", ignoreCase = true))
        }
    }

    @Test
    fun signedOutCallMakesNoNetworkRequest() = runTest {
        try {
            repository.searchUsers("alice")
            fail("Expected SocialApiException")
        } catch (e: SocialApiException) {
            assertEquals("NOT_SIGNED_IN", e.code)
        }
        assertEquals(0, server.requestCount)
    }

    @Test
    fun searchMapsBioRelationAndEncodesQuery() = runTest {
        store = signedInStore()
        repository = buildRepository(store)
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"items":[{"id":"u2","username":"bob_1","displayName":"Bob B","avatarInitials":"BB","bio":"Hi","relation":"NONE"}]}"""
            )
        )
        val results = repository.searchUsers("bob 1")
        assertEquals(1, results.size)
        assertEquals("bob_1", results[0].username)
        assertEquals("Hi", results[0].bio)
        assertEquals(UserRelation.NONE, results[0].relation)
        val request = server.takeRequest()
        assertEquals("/api/v1/users/search?q=bob+1", request.path)
        assertEquals("Bearer old-access", request.getHeader("Authorization"))
    }

    @Test
    fun getUserParsesRelationAndNullBio() = runTest {
        store = signedInStore()
        repository = buildRepository(store)
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"id":"u2","username":"bob_1","displayName":"Bob B","avatarInitials":"BB","bio":null,"relation":"REQUEST_RECEIVED"}"""
            )
        )
        val user = repository.getUser("BOB_1")
        assertEquals("bob_1", user.username)
        assertNull(user.bio)
        assertEquals(UserRelation.REQUEST_RECEIVED, user.relation)
        assertEquals("/api/v1/users/bob_1", server.takeRequest().path)
    }

    @Test
    fun friendRequestAndReportBodiesMatchContract() = runTest {
        store = signedInStore()
        repository = buildRepository(store)
        server.enqueue(
            MockResponse().setResponseCode(201).setBody(
                """{"id":"r1","status":"PENDING","user":{"id":"u2","username":"bob_1","displayName":"Bob B","avatarInitials":"BB"},"createdAt":"2026-12-22T10:00:00.000Z"}"""
            )
        )
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"id":"rep1","status":"OPEN"}"""))
        val sent = repository.sendRequest("Bob_1")
        assertEquals("r1", sent.id)
        assertEquals("bob_1", sent.user.username)
        val req = server.takeRequest()
        assertEquals("/api/v1/friends/requests", req.path)
        assertEquals("""{"username":"bob_1"}""", req.body.readUtf8())

        repository.reportUser("u2", ReportReason.SPAM, "  lots of ads  ")
        val report = server.takeRequest()
        assertEquals("/api/v1/reports", report.path)
        assertEquals(
            """{"userId":"u2","reason":"SPAM","note":"lots of ads"}""",
            report.body.readUtf8(),
        )
    }

    @Test
    fun profileAndPrivacyUpdatesUsePatch() = runTest {
        store = signedInStore()
        repository = buildRepository(store)
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"user":{"id":"11111111-1111-1111-1111-111111111111","email":"alice@example.com","username":"alice_new","displayName":"Alice New","bio":"Hello","avatarInitials":"AN"}}"""
            )
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"privacy":{"discoverable":false,"showBio":true,"allowRequests":false}}"""
            )
        )
        val profile = repository.updateProfile(displayName = "Alice New", username = "alice_new")
        assertEquals("alice_new", profile.username)
        assertEquals("alice_new", store.session.value!!.username)
        val patchProfile = server.takeRequest()
        assertEquals("PATCH", patchProfile.method)
        assertEquals("/api/v1/me", patchProfile.path)
        assertEquals("""{"displayName":"Alice New","username":"alice_new"}""", patchProfile.body.readUtf8())

        val privacy = repository.updatePrivacy(discoverable = false, showBio = true, allowRequests = false)
        assertTrue(!privacy.discoverable && privacy.showBio && !privacy.allowRequests)
        val patchPrivacy = server.takeRequest()
        assertEquals("PATCH", patchPrivacy.method)
        assertEquals("/api/v1/me/privacy", patchPrivacy.path)
        assertEquals("""{"discoverable":false,"showBio":true,"allowRequests":false}""", patchPrivacy.body.readUtf8())
    }

    @Test
    fun logoutClearsSessionEvenOffline() = runTest {
        store = signedInStore()
        repository = buildRepository(store)
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        repository.logout()
        assertNull(store.session.value)
    }

    @Test
    fun deleteAccountSendsConfirmBodyAndClearsSession() = runTest {
        store = signedInStore()
        repository = buildRepository(store)
        server.enqueue(MockResponse().setResponseCode(204))
        repository.deleteAccount("password123", "DELETE")
        val request = server.takeRequest()
        assertEquals("DELETE", request.method)
        assertEquals("/api/v1/me", request.path)
        assertEquals("""{"password":"password123","confirm":"DELETE"}""", request.body.readUtf8())
        assertNull(store.session.value)
    }
}

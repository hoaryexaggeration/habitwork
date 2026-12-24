package com.habitwork.app.data.remote

import com.habitwork.app.domain.social.ChallengeMembership
import com.habitwork.app.domain.social.ChallengeVisibility
import com.habitwork.app.domain.social.FeedEventType
import com.habitwork.app.domain.social.ReactionType
import com.habitwork.app.domain.social.SocialApiException
import com.habitwork.app.domain.social.SocialSession
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class ChallengeApiTest {

    private lateinit var server: MockWebServer
    private lateinit var store: InMemoryTokenStore
    private lateinit var repository: RemoteSocialRepository

    private val userId = "11111111-1111-1111-1111-111111111111"

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        store = InMemoryTokenStore(
            SocialSession(
                userId = userId,
                email = "alice@example.com",
                username = "alice_1",
                displayName = "Alice A",
                accessToken = "access-1",
                refreshToken = "refresh-1",
            )
        )
        val baseUrl = server.url("/").toString().trimEnd('/')
        repository = RemoteSocialRepository(
            SocialApiClient(baseUrl, OkHttpClient(), store),
            store,
            baseUrl,
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun detailJson(
        id: String = "c1",
        membership: String = "ACTIVE",
        includeInvite: Boolean = false,
    ): String = """
        {
          "id": "$id",
          "title": "7-day walk",
          "description": "Walk each day.",
          "visibility": "PUBLIC",
          "durationDays": 7,
          "startDay": "2026-12-23",
          "endDay": "2026-12-29",
          "memberCount": 1,
          "groupStreak": 2,
          "myPersonalStreak": 2,
          "myCheckedDays": ["2026-12-22", "2026-12-23"],
          "isCreator": true,
          "isActive": true,
          "members": [
            {
              "userId": "$userId",
              "username": "alice_1",
              "displayName": "Alice A",
              "avatarInitials": "AA",
              "isCreator": true,
              "joinedDay": "2026-12-23",
              "personalStreak": 2,
              "bestPersonalStreak": 2,
              "checkedToday": true,
              "checkedYesterday": true
            }
          ],
          "bestGroupStreak": 2,
          "myMembership": "$membership",
          "myInvite": ${if (includeInvite) "{\"id\":\"inv1\",\"status\":\"PENDING\",\"createdAt\":\"2026-12-23T10:00:00.000Z\"}" else "null"},
          "todayUtc": "2026-12-23",
          "yesterdayUtc": "2026-12-22",
          "canCheckInToday": false,
          "canCheckInYesterday": false
        }
    """.trimIndent()

    @Test
    fun createChallengePostsBodyAndParsesDetail() = runTest {
        server.enqueue(MockResponse().setResponseCode(201).setBody(detailJson()))
        val detail = repository.createChallenge(
            title = "  7-day walk ",
            description = " Walk each day. ",
            durationDays = 7,
            visibility = ChallengeVisibility.PRIVATE,
        )
        assertEquals("c1", detail.summary.id)
        assertEquals("7-day walk", detail.summary.title)
        assertEquals(ChallengeVisibility.PUBLIC, detail.summary.visibility)
        assertEquals(ChallengeMembership.ACTIVE, detail.myMembership)
        assertEquals(2, detail.summary.myCheckedDays.size)
        assertEquals(1, detail.members.size)
        assertTrue(detail.members[0].isCreator)
        assertTrue(detail.members[0].checkedToday)
        assertFalse(detail.canCheckInToday)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/challenges", request.path)
        assertEquals("Bearer access-1", request.getHeader("Authorization"))
        assertEquals(
            """{"title":"7-day walk","description":"Walk each day.","durationDays":7,"visibility":"PRIVATE"}""",
            request.body.readUtf8(),
        )
    }

    @Test
    fun checkInPostsDayKeyAndParsesDuplicateFlag() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"created":false,"checkIn":{"dayKey":"2026-12-23","createdAt":"2026-12-23T10:00:00.000Z"},"challenge":${detailJson()}}"""
            )
        )
        val result = repository.checkIn("c1", "2026-12-23")
        assertFalse(result.created)
        assertEquals("2026-12-23", result.dayKey)
        assertEquals("c1", result.challenge.summary.id)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/challenges/c1/check-ins", request.path)
        assertEquals("""{"dayKey":"2026-12-23"}""", request.body.readUtf8())
    }

    @Test
    fun listMineDiscoverInvitesAndInviteAcceptMatchContract() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"items":[{"id":"c1","title":"7-day walk","visibility":"PRIVATE","durationDays":7,"startDay":"2026-12-23","endDay":"2026-12-29","memberCount":2,"groupStreak":1,"myPersonalStreak":1,"isCreator":false,"isActive":true}]}"""
            )
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"items":[{"id":"c2","title":"Read daily","visibility":"PUBLIC","durationDays":14,"startDay":"2026-12-23","endDay":"2027-01-05","memberCount":3,"groupStreak":0,"myPersonalStreak":0,"isCreator":false,"isActive":true}]}"""
            )
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"items":[{"id":"inv1","status":"PENDING","createdAt":"2026-12-23T09:00:00.000Z","from":{"id":"u2","username":"bob_1","displayName":"Bob B","avatarInitials":"BB"},"challenge":{"id":"c1","title":"7-day walk","visibility":"PRIVATE","durationDays":7,"startDay":"2026-12-23","endDay":"2026-12-29","memberCount":1,"groupStreak":0,"myPersonalStreak":0,"isCreator":true,"isActive":true}}]}"""
            )
        )
        server.enqueue(
            MockResponse().setResponseCode(201).setBody(
                """{"id":"inv2","status":"PENDING","createdAt":"2026-12-23T09:05:00.000Z","from":{"id":"$userId","username":"alice_1","displayName":"Alice A","avatarInitials":"AA"},"challenge":{"id":"c1","title":"7-day walk","visibility":"PRIVATE","durationDays":7,"startDay":"2026-12-23","endDay":"2026-12-29","memberCount":1,"groupStreak":0,"myPersonalStreak":0,"isCreator":true,"isActive":true}}"""
            )
        )
        server.enqueue(MockResponse().setResponseCode(200).setBody(detailJson(id = "c1")))

        val mine = repository.listMyChallenges()
        assertEquals(1, mine.size)
        assertFalse(mine[0].isCreator)
        assertEquals(ChallengeVisibility.PRIVATE, mine[0].visibility)
        assertEquals("/api/v1/challenges/mine", server.takeRequest().path)

        val discover = repository.discoverChallenges("read daily")
        assertEquals(1, discover.size)
        assertEquals("Read daily", discover[0].title)
        assertEquals("/api/v1/challenges/discover?q=read+daily", server.takeRequest().path)

        val invites = repository.listChallengeInvites()
        assertEquals(1, invites.size)
        assertEquals("bob_1", invites[0].from.username)
        assertEquals("7-day walk", invites[0].challenge.title)
        assertEquals("/api/v1/challenges/invites", server.takeRequest().path)

        val sent = repository.inviteToChallenge("c1", " Bob_1 ")
        assertEquals("inv2", sent.id)
        val inviteReq = server.takeRequest()
        assertEquals("/api/v1/challenges/c1/invites", inviteReq.path)
        assertEquals("""{"username":"bob_1"}""", inviteReq.body.readUtf8())

        val accepted = repository.acceptChallengeInvite("inv2")
        val acceptReq = server.takeRequest()
        assertEquals("POST", acceptReq.method)
        assertEquals("/api/v1/challenges/invites/inv2/accept", acceptReq.path)
        assertEquals("ACTIVE", accepted.myMembership.name)
    }

    @Test
    fun detailInviteJoinLeaveDeletePathsAndInviteMembership() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(detailJson(membership = "INVITED", includeInvite = true)))
        server.enqueue(MockResponse().setResponseCode(200).setBody(detailJson()))
        server.enqueue(MockResponse().setResponseCode(204))
        server.enqueue(MockResponse().setResponseCode(204))

        val invited = repository.getChallenge("c1")
        assertEquals(ChallengeMembership.INVITED, invited.myMembership)
        assertEquals("inv1", invited.myInviteId)
        assertEquals("/api/v1/challenges/c1", server.takeRequest().path)

        val joined = repository.joinChallenge("c1")
        assertEquals(ChallengeMembership.ACTIVE, joined.myMembership)
        val joinReq = server.takeRequest()
        assertEquals("POST", joinReq.method)
        assertEquals("/api/v1/challenges/c1/join", joinReq.path)

        repository.leaveChallenge("c1")
        val leaveReq = server.takeRequest()
        assertEquals("DELETE", leaveReq.method)
        assertEquals("/api/v1/challenges/c1/membership", leaveReq.path)

        repository.deleteChallenge("c1")
        val deleteReq = server.takeRequest()
        assertEquals("DELETE", deleteReq.method)
        assertEquals("/api/v1/challenges/c1", deleteReq.path)
    }

    @Test
    fun feedReactionNudgeAndInboxMatchContract() = runTest {
        val eventJson = """
            {
              "id":"e1",
              "type":"CHECK_IN",
              "createdAt":"2026-12-23T10:00:00.000Z",
              "actor":{"id":"u2","username":"bob_1","displayName":"Bob B","avatarInitials":"BB"},
              "challenge":{"id":"c1","title":"7-day walk","visibility":"PUBLIC"},
              "dayKey":"2026-12-23",
              "streakDays":3,
              "targetUser":null,
              "reactions":[{"reaction":"HEART","count":2,"mine":false}],
              "myReaction":null
            }
        """.trimIndent()
        val reactedJson = """
            {
              "id":"e1",
              "type":"CHECK_IN",
              "createdAt":"2026-12-23T10:00:00.000Z",
              "actor":{"id":"u2","username":"bob_1","displayName":"Bob B","avatarInitials":"BB"},
              "challenge":{"id":"c1","title":"7-day walk","visibility":"PUBLIC"},
              "dayKey":"2026-12-23",
              "streakDays":3,
              "targetUser":null,
              "reactions":[{"reaction":"HEART","count":3,"mine":true}],
              "myReaction":"HEART"
            }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"items":[$eventJson]}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody(reactedJson))
        server.enqueue(MockResponse().setResponseCode(204))
        server.enqueue(
            MockResponse().setResponseCode(201).setBody(
                """{"id":"n1","challenge":{"id":"c1","title":"7-day walk"},"from":{"id":"$userId","username":"alice_1","displayName":"Alice A","avatarInitials":"AA"},"createdAt":"2026-12-23T11:00:00.000Z","readAt":null}"""
            )
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"items":[{"id":"n2","challenge":{"id":"c1","title":"7-day walk"},"from":{"id":"u2","username":"bob_1","displayName":"Bob B","avatarInitials":"BB"},"createdAt":"2026-12-23T11:05:00.000Z","readAt":null}],"unreadCount":1}"""
            )
        )
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"id":"n2","readAt":"2026-12-23T11:10:00.000Z"}"""))
        server.enqueue(MockResponse().setResponseCode(204))

        val feed = repository.getFeed(limit = 20, before = "2026-12-23T11:00:00.000Z")
        assertEquals(1, feed.size)
        assertEquals(FeedEventType.CHECK_IN, feed[0].type)
        assertEquals("bob_1", feed[0].actor.username)
        assertEquals(ReactionType.HEART, feed[0].reactions[0].reaction)
        assertEquals(2, feed[0].reactions[0].count)
        val feedReq = server.takeRequest()
        assertEquals("/api/v1/feed?limit=20&before=2026-12-23T11%3A00%3A00.000Z", feedReq.path)

        val reacted = repository.setReaction("e1", ReactionType.HEART)
        assertEquals(ReactionType.HEART, reacted.myReaction)
        assertTrue(reacted.reactions[0].mine)
        val reactReq = server.takeRequest()
        assertEquals("PUT", reactReq.method)
        assertEquals("/api/v1/feed/e1/reaction", reactReq.path)
        assertEquals("""{"reaction":"HEART"}""", reactReq.body.readUtf8())

        repository.removeReaction("e1")
        val removeReq = server.takeRequest()
        assertEquals("DELETE", removeReq.method)
        assertEquals("/api/v1/feed/e1/reaction", removeReq.path)

        val sent = repository.nudgeMember("c1", "u2")
        assertEquals("n1", sent.id)
        assertEquals("c1", sent.challengeId)
        val nudgeReq = server.takeRequest()
        assertEquals("POST", nudgeReq.method)
        assertEquals("/api/v1/challenges/c1/nudges", nudgeReq.path)
        assertEquals("""{"toUserId":"u2"}""", nudgeReq.body.readUtf8())

        val inbox = repository.listNudges()
        assertEquals(1, inbox.unreadCount)
        assertEquals("bob_1", inbox.items[0].from.username)
        assertEquals("/api/v1/nudges", server.takeRequest().path)

        repository.markNudgeRead("n2")
        val readReq = server.takeRequest()
        assertEquals("POST", readReq.method)
        assertEquals("/api/v1/nudges/n2/read", readReq.path)

        repository.markAllNudgesRead()
        val readAllReq = server.takeRequest()
        assertEquals("POST", readAllReq.method)
        assertEquals("/api/v1/nudges/read-all", readAllReq.path)
    }

    @Test
    fun challengeErrorMapsServerCodeAndMessage() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(409).setBody(
                """{"error":{"code":"INVITE_EXISTS","message":"An invite is already pending."}}"""
            )
        )
        try {
            repository.inviteToChallenge("c1", "bob_1")
            fail("Expected SocialApiException")
        } catch (e: SocialApiException) {
            assertEquals("INVITE_EXISTS", e.code)
            assertEquals("An invite is already pending.", e.message)
            assertEquals(409, e.httpStatus)
        }
    }

    @Test
    fun signedOutChallengeCallMakesNoNetworkRequest() = runTest {
        store.clear()
        try {
            repository.discoverChallenges()
            fail("Expected SocialApiException")
        } catch (e: SocialApiException) {
            assertEquals("NOT_SIGNED_IN", e.code)
        }
        assertEquals(0, server.requestCount)
    }
}

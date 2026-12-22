package io.github.murtazanasir.speakr

import io.github.murtazanasir.speakr.data.api.ApiException
import io.github.murtazanasir.speakr.data.api.SpeakrApi
import io.github.murtazanasir.speakr.data.api.TokenInfoDto
import io.github.murtazanasir.speakr.data.api.TokenLimits
import io.github.murtazanasir.speakr.data.api.tokenLimits
import io.github.murtazanasir.speakr.ui.settings.DEFAULT_WEBHOOK_EVENTS
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.File
import java.time.Instant

class SpeakrApiTest {
    private lateinit var server: MockWebServer
    private lateinit var api: SpeakrApi

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val base = server.url("").toString().trimEnd('/')
        api = SpeakrApi(baseUrlProvider = { base }, tokenProvider = { "spk_test_token" })
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun normalizeServerUrl_addsHttpsAndTrimsSlash() {
        assertEquals("https://speakr.example.com", SpeakrApi.normalizeServerUrl("speakr.example.com/"))
        assertEquals("http://localhost:8890", SpeakrApi.normalizeServerUrl("http://localhost:8890///"))
    }

    @Test
    fun getSsoStatus_unauthenticatedAndParsesFlags() = runTest {
        server.enqueue(
            MockResponse().setBody("""{"sso_token_exchange":true,"exchange_client_allowed":null}"""),
        )
        val status = api.getSsoStatus()
        assertTrue(status.ssoTokenExchange)
        val req = server.takeRequest()
        assertEquals("/api/v1/sso/status", req.path)
        assertEquals(null, req.getHeader("Authorization"))
    }

    @Test
    fun listRecordings_sendsBearerTokenAndParsesResponse() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "recordings": [
                    {
                      "id": 42,
                      "title": "Q4 Architecture Review",
                      "status": "completed",
                      "audio_duration": 1825.5,
                      "has_transcription": true,
                      "has_summary": true,
                      "is_highlighted": true,
                      "tags": [{"id": 1, "name": "Engineering", "color": "#2563EB"}]
                    }
                  ],
                  "total": 1,
                  "page": 1,
                  "per_page": 50,
                  "pages": 1
                }
                """.trimIndent(),
            ),
        )
        val resp = api.listRecordings()
        assertEquals(1, resp.recordings.size)
        assertEquals("Q4 Architecture Review", resp.recordings[0].title)
        assertTrue(resp.recordings[0].isHighlighted)
        val req = server.takeRequest()
        assertEquals("Bearer spk_test_token", req.getHeader("Authorization"))
    }

    @Test
    fun uploadRecording_sendsIdempotencyKeyAndMultipart() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(201).setBody(
                """{"recording": {"id": 99, "title": "Standup", "status": "queued"}}""",
            ),
        )
        val tmp = File.createTempFile("speakr_test_", ".m4a").apply { writeBytes(ByteArray(32) { 1 }) }
        try {
            val rec = api.uploadRecording(
                file = tmp,
                title = "Standup",
                notes = "My live notes",
                idempotencyKey = "idem-12345",
            )
            assertEquals(99L, rec.id)
            val req = server.takeRequest()
            val body = req.body.readUtf8()
            assertTrue(Regex("name=\"idempotency_key\"[^-]*idem-12345").containsMatchIn(body))
            assertTrue(req.getHeader("Content-Type")?.startsWith("multipart/form-data") == true)
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun getTranscript_parsesSegmentsAndTimestamps() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "format": "json",
                  "kind": "segments",
                  "duration": 120.0,
                  "segments": [
                    {"speaker": "Alice", "text": "Welcome everyone.", "start": 1.2, "end": 4.5},
                    {"speaker": "Bob", "text": "Let's review the release.", "start": 4.8, "end": 9.1}
                  ]
                }
                """.trimIndent(),
            ),
        )
        val tr = api.getTranscript(42)
        assertEquals(2, tr.segments.size)
        assertEquals("Alice", tr.segments[0].speaker)
        assertEquals(1.2, tr.segments[0].startSec, 0.01)
    }

    @Test
    fun errorResponse_surfacesCodeScopesAndRetryAfter() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(403)
                .setBody("""{"error":"Missing scope","code":"insufficient_scope","required_scopes":["write"]}"""),
        )
        try {
            api.updateNotes(1, "hello")
            fail("Expected ApiException")
        } catch (e: ApiException) {
            assertEquals(403, e.statusCode)
            assertEquals("insufficient_scope", e.code)
            assertEquals(listOf("write"), e.requiredScopes)
        }
    }

    @Test
    fun internalShares_usesCanonicalSpeakrPayloadAndOwnerRow() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(201).setBody(
                """{"success":true,"share":{"id":7,"recording_id":42,"user_id":9,"username":"alex","can_edit":true,"can_reshare":false}}""",
            ),
        )
        val created = api.createInternalShare(42, "alex", "edit")
        assertEquals(7L, created.id)
        assertEquals("edit", created.permission)
        val req = server.takeRequest()
        val body = req.body.readUtf8()
        assertTrue(body.contains("\"identifier\":\"alex\""))
        assertTrue(body.contains("\"can_edit\":true"))
        assertTrue(body.contains("\"can_reshare\":false"))

        server.enqueue(
            MockResponse().setBody(
                """{"shares":[{"id":null,"recording_id":42,"user_id":1,"username":"owner","is_owner":true,"can_edit":true,"can_reshare":true},{"id":7,"recording_id":42,"user_id":9,"username":"alex","can_edit":true,"can_reshare":false}]}""",
            ),
        )
        val shares = api.listInternalShares(42)
        assertEquals(2, shares.size)
        assertTrue(shares[0].isOwner)
        assertEquals("owner", shares[0].permission)
        assertEquals("edit", shares[1].permission)
    }

    @Test
    fun jobsAndTemplates_parseCanonicalSpeakrFields() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"jobs":[{"id":5,"recording_id":42,"recording_title":"Sync","job_type":"transcription","job_status":"processing","progress_done":3,"progress_total":10,"stage":"transcribing"}]}""",
            ),
        )
        val jobs = api.listJobs()
        assertEquals(1, jobs.size)
        assertEquals("processing", jobs[0].resolvedStatus)
        assertEquals(3, jobs[0].progressDone)
        assertEquals("transcribing", jobs[0].stage)

        server.enqueue(
            MockResponse().setBody(
                """{"kind":"summary","templates":[{"id":2,"name":"Exec Brief","template":"Summarize decisions","is_default":true}]}""",
            ),
        )
        val templates = api.listTemplates("summary")
        assertEquals(1, templates.size)
        assertEquals("Summarize decisions", templates[0].resolvedContent)
    }

    private val rejected = mutableListOf<String>()

    private fun apiWith(token: String?): SpeakrApi {
        val base = server.url("").toString().trimEnd('/')
        return SpeakrApi(baseUrlProvider = { base }, tokenProvider = { token }, onTokenRejected = { rejected += it })
    }

    private val unauthorized = """{"error":"Authentication required","code":"authentication_required"}"""

    @Test
    fun aTokenThatTheServerRefusesIsReported() = runTest {
        val file = File.createTempFile("clip", ".mp3").apply { writeText("x") }
        val requests: List<suspend (SpeakrApi) -> Unit> = listOf(
            { it.getCurrentUser() },
            { it.uploadRecording(file = file, mimeType = "audio/mpeg") },
            { it.uploadAttachment(1, file, "audio/mpeg") },
        )
        for (request in requests) {
            rejected.clear()
            server.enqueue(MockResponse().setResponseCode(401).setBody(unauthorized))
            assertTrue(runCatching { request(apiWith("spk_old")) }.exceptionOrNull() is ApiException)
            assertEquals(listOf("spk_old"), rejected)
        }
    }

    @Test
    fun otherRefusalsDoNotEndTheSignIn() = runTest {
        val answers = listOf(
            401 to "<html>proxy login</html>",
            401 to """{"error":"Wrong password","code":"invalid_credentials"}""",
            403 to """{"error":"Missing scope","code":"insufficient_scope"}""",
            500 to unauthorized,
        )
        for ((status, body) in answers) {
            server.enqueue(MockResponse().setResponseCode(status).setBody(body))
            assertTrue(runCatching { apiWith("spk_old").getCurrentUser() }.isFailure)
        }
        server.enqueue(MockResponse().setResponseCode(401).setBody(unauthorized))
        assertTrue(runCatching { apiWith(null).getCurrentUser() }.isFailure)
        assertEquals(emptyList<String>(), rejected)
    }

    @Test
    fun mergeSpeakers_sendsTheFieldNamesOfTheServer() = runTest {
        server.enqueue(MockResponse().setBody("""{"success":true}"""))
        api.mergeSpeakers(sourceId = 7, targetId = 5)
        val req = server.takeRequest()
        assertEquals("/api/v1/speakers/merge", req.path)
        assertEquals("""{"target_id":5,"source_ids":[7]}""", req.body.readUtf8())
    }

    @Test
    fun createWebhook_sendsKnownEventsAndTheHttpOption() = runTest {
        server.enqueue(MockResponse().setBody("""{"id":1,"name":"n"}"""))
        api.createWebhook("n", "http://hooks.example.com/x", DEFAULT_WEBHOOK_EVENTS, allowHttp = true)
        val body = server.takeRequest().body.readUtf8()
        assertTrue(body, body.contains(""""events":["recording.transcription.completed","recording.summary.completed"]"""))
        assertTrue(body, body.contains(""""allow_http":true"""))
    }

    @Test
    fun createTokenLikeCurrent_asksForTheScopesOfTheSignIn() = runTest {
        server.enqueue(MockResponse().setBody("""{"id":1,"scopes":["read","voice","account"],"expires_at":null}"""))
        server.enqueue(MockResponse().setBody("""{"token":"spk_new","id":2}"""))
        api.createTokenLikeCurrent("Script")
        assertEquals("/api/v1/tokens/current", server.takeRequest().path)
        assertEquals("""{"name":"Script","expires_in_days":0,"scopes":["read","account"]}""", server.takeRequest().body.readUtf8())
    }

    @Test
    fun tokenLimits_followTheCurrentToken() {
        val now = Instant.parse("2026-12-21T12:00:00Z")
        assertEquals(TokenLimits(null, 0), tokenLimits(TokenInfoDto(scopes = listOf("full")), now))
        assertEquals(
            TokenLimits(listOf("read"), 9),
            tokenLimits(TokenInfoDto(scopes = listOf("read"), expiresAt = "2026-12-31T12:00:00.123456"), now),
        )
        assertTrue(runCatching { tokenLimits(TokenInfoDto(expiresAt = "2026-12-22T11:00:00"), now) }.isFailure)
        assertTrue(runCatching { tokenLimits(TokenInfoDto(scopes = listOf("voice")), now) }.isFailure)
    }
}

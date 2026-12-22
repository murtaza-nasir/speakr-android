package io.github.murtazanasir.speakr

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.murtazanasir.speakr.data.api.SpeakrApi
import io.github.murtazanasir.speakr.data.auth.AuthManager
import io.github.murtazanasir.speakr.data.auth.SessionStore
import io.github.murtazanasir.speakr.data.auth.StoredSession
import io.github.murtazanasir.speakr.data.db.PendingOpEntity
import io.github.murtazanasir.speakr.data.db.SpeakrDatabase
import io.github.murtazanasir.speakr.data.repo.SpeakrRepository
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** The server refuses the token of the app: nothing that waits on the device is lost. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class RejectedTokenTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private val server = MockWebServer()
    private lateinit var url: String
    private lateinit var store: SessionStore
    private lateinit var db: SpeakrDatabase
    private lateinit var repo: SpeakrRepository
    private lateinit var auth: AuthManager
    private var username = "ann"
    private var accountChanges = 0

    @Before
    fun setUp() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when {
                request.getHeader("Authorization") != "Bearer good" ->
                    MockResponse().setResponseCode(401).setBody("""{"error":"x","code":"authentication_required"}""")
                request.path!!.endsWith("/users/me") ->
                    MockResponse().setBody("""{"id":1,"username":"$username","email":"$username@example.com"}""")
                request.method == "POST" -> MockResponse().setBody("""{"id":9,"title":"Clip"}""")
                else -> MockResponse().setBody("{}")
            }
        }
        server.start()
        url = server.url("").toString().trimEnd('/')
        store = SessionStore(context)
        store.save(StoredSession(serverUrl = url, token = "old", username = "ann", email = "ann@example.com", changesCursor = "c1"))
        db = Room.inMemoryDatabaseBuilder(context, SpeakrDatabase::class.java).allowMainThreadQueries().build()
        val api = SpeakrApi(
            baseUrlProvider = { store.session.value.serverUrl },
            tokenProvider = { store.session.value.token },
            onTokenRejected = store::removeRejectedToken,
        )
        repo = SpeakrRepository(api = api, db = db, sessionStore = store)
        auth = AuthManager(store) { base, token -> SpeakrApi({ base }, { token }) }
        auth.onAccountChanged = { accountChanges++ }
    }

    @After
    fun tearDown() {
        store.clear()
        db.close()
        server.shutdown()
    }

    private suspend fun queueTwoClipsAndAnEdit() {
        repeat(2) {
            repo.queueLocalUpload(
                file = File.createTempFile("clip", ".mp3").apply { writeText("x") }, mimeType = "audio/mpeg",
                title = "Clip", notes = "", folderId = null, tagIds = emptyList(), durationSec = 1.0,
            )
        }
        db.pendingOpDao().insert(
            PendingOpEntity(idempotencyKey = "k", opType = "DELETE_RECORDING", recordingId = 3, payloadJson = "{}", createdAtMs = 1),
        )
    }

    @Test
    fun recordingsAndEditsAreKeptAndSentAfterTheNextSignIn() = runBlocking {
        queueTwoClipsAndAnEdit()

        assertEquals(0, repo.drainOutbox())
        assertTrue(store.session.value.needsNewSignIn)
        assertEquals(1, db.pendingOpDao().getAll().size)
        assertTrue(repo.uploadPendingLocalRecordings().isEmpty())
        assertEquals(listOf("QUEUED", "QUEUED"), db.localUploadDao().getPending().map { it.status })
        assertTrue(SessionStore(context).session.value.needsNewSignIn)   // also after a restart

        auth.signInWithToken(url, "good")
        assertEquals(0, accountChanges)
        assertEquals(1, repo.drainOutbox())
        assertEquals(2, repo.uploadPendingLocalRecordings().size)
        assertFalse(repo.hasQueuedUploads())
    }

    @Test
    fun anUploadThatFindsTheTokenRefusedStaysQueued() = runBlocking {
        queueTwoClipsAndAnEdit()
        assertTrue(repo.uploadPendingLocalRecordings().isEmpty())
        assertTrue(store.session.value.needsNewSignIn)
        assertEquals(1, server.requestCount)
        assertEquals(listOf("QUEUED", "QUEUED"), db.localUploadDao().getPending().map { it.status })
    }

    @Test
    fun anotherAccountIsReportedBeforeItsSignIn() = runBlocking {
        store.removeRejectedToken("old")
        username = "bob"
        auth.signInWithToken(url, "good")
        assertEquals(1, accountChanges)
        assertEquals("bob", store.session.value.username)
    }

    @Test
    fun aLateAnswerDoesNotEndANewSignIn() = runBlocking {
        auth.signInWithToken(url, "good")
        store.removeRejectedToken("old")
        assertTrue(store.session.value.isSignedIn)
    }

    @Test
    fun signingOutLeavesNoAccountBehind() = runBlocking {
        auth.signOut(revokeOnServer = false)
        assertFalse(store.session.value.needsNewSignIn)
    }
}

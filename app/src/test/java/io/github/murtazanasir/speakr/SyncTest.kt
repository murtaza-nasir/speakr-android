package io.github.murtazanasir.speakr

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.murtazanasir.speakr.data.api.ApiException
import io.github.murtazanasir.speakr.data.api.SpeakrApi
import io.github.murtazanasir.speakr.data.auth.SessionStore
import io.github.murtazanasir.speakr.data.auth.StoredSession
import io.github.murtazanasir.speakr.data.db.SpeakrDatabase
import io.github.murtazanasir.speakr.data.repo.SpeakrRepository
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class SyncTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private val server = MockWebServer()
    private val requests = CopyOnWriteArrayList<String>()
    private lateinit var store: SessionStore
    private lateinit var db: SpeakrDatabase
    private lateinit var repo: SpeakrRepository
    private var changesFeed = true
    private var answer: (RecordedRequest) -> MockResponse? = { null }

    private fun rec(id: Int, extra: String = "") = """{"id":$id,"title":"R$id","status":"COMPLETED"$extra}"""
    private fun ok(body: String) = MockResponse().setBody(body)

    @Before
    fun setUp() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path!!
                requests += "${request.method} $path"
                answer(request)?.let { return it }
                return when {
                    path.endsWith("/capabilities") -> ok("""{"features":{"changes_feed":$changesFeed}}""")
                    path.contains("/recordings?") -> ok("""{"recordings":[],"pagination":{"total_pages":1}}""")
                    else -> ok("{}")
                }
            }
        }
        server.start()
        store = SessionStore(context)
        store.save(StoredSession(serverUrl = server.url("").toString().trimEnd('/'), token = "t", username = "ann", email = "a@example.com"))
        db = Room.inMemoryDatabaseBuilder(context, SpeakrDatabase::class.java).allowMainThreadQueries().build()
        repo = SpeakrRepository(SpeakrApi({ store.session.value.serverUrl }, { store.session.value.token }), db, store)
    }

    @After
    fun tearDown() {
        store.clear()
        db.close()
        server.shutdown()
    }

    private fun changes(request: RecordedRequest, pages: Map<String?, String>): MockResponse? {
        if (!request.path!!.contains("/recordings/changes")) return null
        return pages[request.requestUrl!!.queryParameter("cursor")]?.let(::ok)
    }

    @Test
    fun aFullSyncReadsEveryPageOfTheOwnAndSharedRecordings() = runBlocking {
        answer = {
            changes(
                it,
                mapOf(
                    null to """{"changes":[{"type":"upsert","id":1,"recording":${rec(1)}}],"next_cursor":"a","has_more":true}""",
                    "a" to """{"changes":[{"type":"upsert","id":2,"recording":${rec(2)}}],"next_cursor":"b","has_more":false}""",
                ),
            ) ?: if (it.path!!.contains("/recordings?")) ok("""{"recordings":[${rec(3)}]}""") else null
        }
        repo.syncAll()
        assertEquals(listOf("R1", "R2", "R3"), (1L..3L).map { db.recordingDao().getById(it)?.title })
        assertEquals("b", store.session.value.changesCursor)
        assertTrue(requests.filter { "/changes" in it }.all { "scope=all" in it })
    }

    @Test
    fun anExpiredCursorStartsAFullSync() = runBlocking {
        store.updateCursor("old")
        answer = {
            if (it.requestUrl!!.queryParameter("cursor") == "old") {
                MockResponse().setResponseCode(410).setBody("""{"error":"x","code":"cursor_expired"}""")
            } else {
                changes(it, mapOf(null to """{"changes":[{"type":"upsert","id":1,"recording":${rec(1)}}],"next_cursor":"n"}"""))
            }
        }
        repo.syncAll()
        assertNotNull(db.recordingDao().getById(1))
        assertEquals("n", store.session.value.changesCursor)
    }

    @Test
    fun withoutTheChangesFeedAllPagesAreRead() = runBlocking {
        changesFeed = false
        answer = {
            val page = it.requestUrl!!.queryParameter("page")
            if (it.path!!.contains("/recordings?")) ok("""{"recordings":[${rec(page!!.toInt())}],"pagination":{"total_pages":12}}""") else null
        }
        repo.syncAll()
        assertNotNull(db.recordingDao().getById(12))
    }

    @Test
    fun loadingARecordingKeepsWhatItsAnswerLeavesOut() = runBlocking {
        answer = {
            val path = it.path!!
            when {
                path.contains("/recordings/changes") -> ok(
                    """{"changes":[{"type":"upsert","id":1,"recording":${rec(1, ""","is_shared":true,"has_transcription":true,"attachment_count":2""")}}],"next_cursor":"a"}""",
                )
                path.contains("/attachments") -> MockResponse().setResponseCode(500).setBody("{}")
                path.contains("/recordings/1?") -> ok(rec(1, ""","summary":"S","events":[{"id":5,"title":"E"}]"""))
                else -> null
            }
        }
        repo.syncAll()
        repo.loadRecordingDetail(1)
        val row = db.recordingDao().getById(1)!!
        assertTrue(row.isShared && row.hasTranscription)
        assertEquals(2, row.attachmentCount)
        assertEquals("S", db.recordingDetailDao().get(1)!!.summaryMarkdown)

        answer = { MockResponse().setResponseCode(500).setBody("{}") }
        repo.loadRecordingDetail(1)
        val detail = db.recordingDetailDao().get(1)!!
        assertEquals("S", detail.summaryMarkdown)
        assertTrue(detail.eventsJson!!.contains("\"E\""))
    }

    private suspend fun oneRecording() {
        answer = { changes(it, mapOf(null to """{"changes":[{"type":"upsert","id":1,"recording":${rec(1)}}],"next_cursor":"a"}""")) }
        repo.syncAll()
        requests.clear()
    }

    @Test
    fun aRefusedDeleteIsReportedAndTheRecordingStays() = runBlocking {
        oneRecording()
        answer = { MockResponse().setResponseCode(403).setBody("""{"error":"Not allowed","code":"forbidden"}""") }
        val error = runCatching { repo.deleteRecording(1) }.exceptionOrNull()
        assertTrue(error is ApiException)
        assertNotNull(db.recordingDao().getById(1))
        assertFalse(repo.hasQueuedEdits())
    }

    @Test
    fun editsMadeOfflineAreSentInTheirOrder() = runBlocking {
        oneRecording()
        var queued = 0
        repo.onEditQueued = { queued++ }
        answer = { MockResponse().setResponseCode(503).setBody("{}") }
        repo.updateTitle(1, "First")
        repo.updateTitle(1, "Second")
        assertEquals("Second", db.recordingDao().getById(1)!!.title)
        assertEquals(2, db.pendingOpDao().getAll().size)
        assertEquals(2, queued)

        val sent = CopyOnWriteArrayList<String>()
        answer = {
            sent += it.body.readUtf8()
            ok(rec(1))
        }
        assertEquals(2, repo.drainOutbox())
        assertTrue("First" in sent[0] && "Second" in sent[1])
        assertNull(db.pendingOpDao().getAll().firstOrNull())
    }

    @Test
    fun aDeleteMadeOfflineAndRefusedLaterBringsTheRecordingBack() = runBlocking {
        answer = { if (it.requestUrl!!.encodedPath.endsWith("/recordings/5")) ok(rec(5)) else null }
        repo.loadRecordingDetail(5)
        answer = { MockResponse().setResponseCode(503) }
        repo.deleteRecording(5)
        assertNull(db.recordingDao().getById(5))
        answer = {
            when {
                it.method == "DELETE" -> MockResponse().setResponseCode(403).setBody("""{"error":"Not allowed"}""")
                it.requestUrl!!.encodedPath.endsWith("/recordings/5") -> ok(rec(5))
                else -> null
            }
        }
        val refused = async(start = CoroutineStart.UNDISPATCHED) { repo.refusedEdits.first() }
        repo.drainOutbox()
        assertEquals(1, refused.await())
        assertNotNull(db.recordingDao().getById(5))
        assertFalse(repo.hasQueuedEdits())
    }

    @Test
    fun anAnswerOfTheServerDoesNotReplaceNotesThatWaitToBeSent() = runBlocking {
        answer = { if (it.requestUrl!!.encodedPath.endsWith("/recordings/5")) ok(rec(5, ""","notes":"old"""")) else null }
        repo.loadRecordingDetail(5)
        assertEquals("old", db.recordingDetailDao().get(5)?.notesMarkdown)
        answer = { MockResponse().setResponseCode(503) }
        repo.saveNotes(5, "new")
        answer = { if (it.method == "GET" && it.requestUrl!!.encodedPath.endsWith("/recordings/5")) ok(rec(5, ""","notes":"old"""")) else null }
        repo.loadRecordingDetail(5)
        assertEquals("new", db.recordingDetailDao().get(5)?.notesMarkdown)
    }

    @Test
    fun notesAreNotEditableBeforeTheRecordingWasRead() = runBlocking {
        answer = { MockResponse().setResponseCode(503) }
        repo.loadRecordingDetail(5)
        assertFalse(repo.observeDetail(5).first()!!.isLoaded)
        answer = { if (it.requestUrl!!.encodedPath.endsWith("/recordings/5")) ok(rec(5)) else null }
        repo.loadRecordingDetail(5)
        assertTrue(repo.observeDetail(5).first()!!.isLoaded)
    }
}

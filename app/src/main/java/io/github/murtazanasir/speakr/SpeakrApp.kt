package io.github.murtazanasir.speakr

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import io.github.murtazanasir.speakr.data.api.SpeakrApi
import io.github.murtazanasir.speakr.data.auth.AuthManager
import io.github.murtazanasir.speakr.data.auth.SessionStore
import io.github.murtazanasir.speakr.data.db.SpeakrDatabase
import io.github.murtazanasir.speakr.data.prefs.AppPrefs
import io.github.murtazanasir.speakr.data.recorder.PendingClip
import io.github.murtazanasir.speakr.data.recorder.PendingClips
import io.github.murtazanasir.speakr.data.recorder.SyncAndUploadWorker
import io.github.murtazanasir.speakr.data.widget.RecordWidget
import io.github.murtazanasir.speakr.data.repo.AudioPlayerController
import io.github.murtazanasir.speakr.data.repo.ProcessingJobTracker
import io.github.murtazanasir.speakr.data.repo.SpeakrRepository

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class AppGraph(application: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val sessionStore = SessionStore(application)
    val prefs = AppPrefs(application)
    val database = SpeakrDatabase.build(application)
    val pendingClips = PendingClips(application)
    private val app = application

    private val sharedOkHttp = SpeakrApi.defaultClient(application.cacheDir)

    private fun createApi(url: String, token: String?): SpeakrApi = SpeakrApi(
        baseUrlProvider = { url },
        tokenProvider = { token },
        client = sharedOkHttp,
    )

    val api = SpeakrApi(
        baseUrlProvider = { sessionStore.session.value.serverUrl },
        tokenProvider = { sessionStore.session.value.token },
        client = sharedOkHttp,
        onTokenRejected = sessionStore::removeRejectedToken,
    )

    val authManager = AuthManager(
        sessionStore = sessionStore,
        apiFactory = ::createApi,
    )

    val nativeSso = io.github.murtazanasir.speakr.data.auth.NativeSsoFlow(
        context = application,
        sessionStore = sessionStore,
        authManager = authManager,
        okHttp = sharedOkHttp,
        apiFactory = ::createApi,
    )

    val repository = SpeakrRepository(api = api, db = database, sessionStore = sessionStore)
    val jobTracker = ProcessingJobTracker(
        api = api,
        repository = repository,
        sessionStore = sessionStore,
        scope = appScope,
        isInForeground = { ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) },
    )
    val audioPlayer = AudioPlayerController(context = application, okHttp = sharedOkHttp)

    init {
        repository.onEditQueued = {
            appScope.launch { SyncAndUploadWorker.enqueue(application, prefs.prefs.first().wifiOnlyUpload) }
        }
        appScope.launch { audioPlayer.setSpeed(prefs.prefs.first().playbackSpeed) }
        authManager.onAccountChanged = {
            withContext(Dispatchers.Main) {
                jobTracker.reset()
                audioPlayer.stop()
            }
            repository.clearLocalCache()
        }
        // Left over when the process ended between the stop and the upload queue
        pendingClips.clips.value.filter { !it.review }.forEach(::queuePresetClip)
    }

    /** Queues a recording made with a widget for upload, with the folder, tags and language of the widget. */
    fun queuePresetClip(clip: PendingClip) {
        val preset = clip.preset ?: return
        appScope.launch {
            if (repository.localUploads.first().any { it.filePath == clip.path }) {
                pendingClips.remove(clip.path)
                return@launch
            }
            // A folder or tag deleted since the widget was set up would make the server refuse the upload
            val folders = repository.folders.first().map { it.id }
            val tags = repository.tags.first().map { it.id }
            repository.queueLocalUpload(
                file = File(clip.path),
                mimeType = "audio/mp4",
                title = "",
                notes = "",
                folderId = preset.folderId?.takeIf { it in folders },
                tagIds = preset.tagIds.filter { it in tags },
                durationSec = clip.durationSec,
                language = preset.language,
            )
            pendingClips.remove(clip.path)
            SyncAndUploadWorker.enqueue(app, prefs.prefs.first().wifiOnlyUpload)
        }
    }
}

class SpeakrApp : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
        createNotificationChannels()
        // A widget can still show a recording that ended with the process
        graph.appScope.launch(Dispatchers.Default) { runCatching { RecordWidget.updateAll(this@SpeakrApp) } }
    }

    private fun createNotificationChannels() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_RECORDING,
                "Active Audio Recording",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Shown while Speakr is recording audio in the background"
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_TRANSCRIPTION,
                "Transcription & Uploads",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Status updates for queued uploads and completed transcriptions"
            },
        )
    }

    companion object {
        const val CHANNEL_RECORDING = "speakr_recording"
        const val CHANNEL_TRANSCRIPTION = "speakr_transcription"
    }
}

package io.github.murtazanasir.speakr

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import io.github.murtazanasir.speakr.data.api.SpeakrApi
import io.github.murtazanasir.speakr.data.auth.AuthManager
import io.github.murtazanasir.speakr.data.auth.SessionStore
import io.github.murtazanasir.speakr.data.db.SpeakrDatabase
import io.github.murtazanasir.speakr.data.prefs.AppPrefs
import io.github.murtazanasir.speakr.data.repo.AudioPlayerController
import io.github.murtazanasir.speakr.data.repo.ProcessingJobTracker
import io.github.murtazanasir.speakr.data.repo.SpeakrRepository

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext

class AppGraph(application: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val sessionStore = SessionStore(application)
    val prefs = AppPrefs(application)
    val database = SpeakrDatabase.build(application)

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
    )
    val audioPlayer = AudioPlayerController(context = application, okHttp = sharedOkHttp)

    init {
        authManager.onAccountChanged = {
            withContext(Dispatchers.Main) {
                jobTracker.reset()
                audioPlayer.stop()
            }
            repository.clearLocalCache()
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

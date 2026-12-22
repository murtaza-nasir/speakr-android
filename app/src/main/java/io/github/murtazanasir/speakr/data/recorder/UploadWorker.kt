package io.github.murtazanasir.speakr.data.recorder

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.murtazanasir.speakr.SpeakrApp
import java.util.concurrent.TimeUnit

class SyncAndUploadWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? SpeakrApp ?: return Result.failure()
        val repo = app.graph.repository
        return try {
            repo.drainOutbox()
            repo.uploadPendingLocalRecordings()
            // What did not reach the server is still queued and is tried again later
            if (app.graph.sessionStore.session.value.isSignedIn && (repo.hasQueuedUploads() || repo.hasQueuedEdits())) Result.retry() else Result.success()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "speakr_sync_upload"

        fun enqueue(context: Context, wifiOnly: Boolean = false) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .build()
            val req = OneTimeWorkRequestBuilder<SyncAndUploadWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.LINEAR, 30, TimeUnit.SECONDS)
                .build()
            val manager = WorkManager.getInstance(context)
            val current = manager.getWorkInfosForUniqueWork(WORK_NAME)
            current.addListener({
                // A running upload is not disturbed. Work that waits for its next attempt is
                // replaced, or the new request would wait behind it, for hours after a long outage.
                val running = runCatching { current.get().any { it.state == WorkInfo.State.RUNNING } }.getOrDefault(true)
                val policy = if (running) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.REPLACE
                manager.enqueueUniqueWork(WORK_NAME, policy, req)
            }, Runnable::run)
        }
    }
}

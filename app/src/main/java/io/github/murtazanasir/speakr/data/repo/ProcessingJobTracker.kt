package io.github.murtazanasir.speakr.data.repo

import io.github.murtazanasir.speakr.data.api.JobStatusDto
import io.github.murtazanasir.speakr.data.api.SpeakrApi
import io.github.murtazanasir.speakr.data.auth.SessionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch

/**
 * Optimistic placeholder inserted immediately when the user queues an async job
 * (summary, re-transcription, translation, merge, or retry) so the UI reflects
 * queued state on frame 0 before `/api/v1/jobs` responds, and so fast-finishing
 * jobs (<2s) still trigger a detail + list refresh on completion.
 */
data class OptimisticJob(
    val recordingId: Long,
    val jobType: String,
    val jobId: Long? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
) {
    fun toSyntheticDto(): JobStatusDto = JobStatusDto(
        id = jobId ?: -recordingId,
        recordingId = recordingId,
        jobType = jobType,
        jobStatus = "queued",
        stage = "queued",
    )
}

/**
 * Typed UI notification emitted whenever a tracked server job finishes or fails.
 */
data class JobCompletionEvent(
    val jobId: Long,
    val recordingId: Long?,
    val recordingTitle: String?,
    val jobType: String,
    val succeeded: Boolean,
    val errorMessage: String? = null,
)

/** The success of a step in between, such as the conversion of the audio, is not reported; its failure is. */
internal fun JobCompletionEvent.isShown(): Boolean = !succeeded || jobKindLabel(jobType) != "Processing"

/**
 * A transcription without text ends as a completed job of a failed recording. It is then reported as
 * failed; the job itself cannot be retried, so the event has no job.
 */
internal fun JobCompletionEvent.withRecordingStatus(status: String?): JobCompletionEvent =
    if (succeeded && jobKindLabel(jobType) == "Transcription" && status.equals("failed", ignoreCase = true)) {
        copy(jobId = 0, succeeded = false, errorMessage = "No text was returned. The recording may contain no speech.")
    } else {
        this
    }

/**
 * Pure transition diff computed between two snapshots of `/api/v1/jobs` plus any
 * optimistic markers. Extracted for deterministic unit testing.
 */
data class JobTransitionDiff(
    val finishedRecordingIds: Set<Long>,
    val events: List<JobCompletionEvent>,
    val remainingOptimistic: Map<Long, OptimisticJob>,
    val shouldSyncAll: Boolean,
)

fun isJobActiveStatus(status: String?): Boolean =
    status?.lowercase() in ACTIVE_JOB_STATUSES

fun isRecordingProcessingStatus(status: String?): Boolean =
    status?.lowercase() in ACTIVE_RECORDING_STATUSES

fun jobKindLabel(jobType: String): String = when (jobType.lowercase()) {
    "summarize", "reprocess_summary", "summary" -> "Summary"
    "transcribe", "reprocess_transcription", "transcription", "audio_processing" -> "Transcription"
    "translate_transcription", "translate", "translation" -> "Translation"
    "merge", "merge_recordings" -> "Merge"
    "trim", "trim_audio" -> "Audio trim"
    else -> "Processing"
}

fun jobActiveVerb(jobType: String): String = when (jobType.lowercase()) {
    "summarize", "reprocess_summary", "summary" -> "Generating AI summary"
    "transcribe", "reprocess_transcription", "transcription", "audio_processing" -> "Transcribing audio"
    "translate_transcription", "translate", "translation" -> "Translating transcript"
    "merge", "merge_recordings" -> "Merging recordings"
    "trim", "trim_audio" -> "Trimming audio"
    else -> "Processing recording"
}

fun JobStatusDto.isSummaryJob(): Boolean =
    jobType.lowercase() in setOf("summarize", "reprocess_summary", "summary")

fun JobStatusDto.isTranscriptionJob(): Boolean =
    jobType.lowercase() in setOf("transcribe", "reprocess_transcription", "transcription", "audio_processing")

fun JobStatusDto.isTranslationJob(): Boolean =
    jobType.lowercase() in setOf("translate_transcription", "translate", "translation")

private val ACTIVE_JOB_STATUSES = setOf("queued", "processing", "pending", "running")
private val ACTIVE_RECORDING_STATUSES = setOf("queued", "processing", "transcribing", "summarizing", "pending")
private const val OPTIMISTIC_GRACE_MS = 12_000L

/**
 * Pure diff between previous active job snapshot, new server jobs list, and
 * currently optimistic markers. Handles:
 *  - Normal queued/processing -> completed/failed transitions
 *  - Fast-completion race (optimistic job already `completed`/`failed` on very first poll)
 *  - Multi-job concurrency (Job A finishing while Job B is still active refreshes Job A immediately)
 *  - Disappeared active jobs (e.g. finished & cleared or completed outside queue window)
 *  - Optimistic timeout fallback (never leaves UI stuck spinning if server ran synchronously)
 */
fun diffJobTransitions(
    previousJobs: List<JobStatusDto>,
    freshJobs: List<JobStatusDto>,
    optimistic: Map<Long, OptimisticJob>,
    nowMs: Long,
): JobTransitionDiff {
    val prevActiveById = previousJobs.filter { isJobActiveStatus(it.resolvedStatus) }.associateBy { it.id }
    val prevFinishedIds = previousJobs.filter { !isJobActiveStatus(it.resolvedStatus) }.map { it.id }.toSet()
    val freshById = freshJobs.associateBy { it.id }

    val finishedRecIds = mutableSetOf<Long>()
    val events = mutableListOf<JobCompletionEvent>()
    val emittedJobIds = mutableSetOf<Long>()
    var shouldSyncAll = false

    // 1. Any previously-active server job that transitioned to completed/failed or left the active list
    for ((id, prevJob) in prevActiveById) {
        val current = freshById[id]
        val currentStatus = current?.resolvedStatus?.lowercase()
        when {
            current == null -> {
                // Job vanished from queue response (completed & cleared or aged out) -> refresh defensively
                prevJob.recordingId?.let { finishedRecIds += it }
                shouldSyncAll = true
            }
            !isJobActiveStatus(currentStatus) -> {
                val succeeded = currentStatus == "completed"
                current.recordingId?.let { finishedRecIds += it }
                shouldSyncAll = true
                if (currentStatus == "completed" || currentStatus == "failed") {
                    emittedJobIds += id
                    events += JobCompletionEvent(
                        jobId = id,
                        recordingId = current.recordingId,
                        recordingTitle = current.recordingTitle,
                        jobType = current.jobType,
                        succeeded = succeeded,
                        errorMessage = current.errorMessage,
                    )
                }
            }
        }
    }

    // 2. Reconcile optimistic jobs
    val nextOptimistic = mutableMapOf<Long, OptimisticJob>()
    for ((recId, opt) in optimistic) {
        // Did we already find an active server job matching this optimistic marker?
        val matchingActive = freshJobs.firstOrNull { j ->
            isJobActiveStatus(j.resolvedStatus) &&
                ((opt.jobId != null && j.id == opt.jobId) ||
                    (j.recordingId == recId && jobKindLabel(j.jobType) == jobKindLabel(opt.jobType)))
        }
        if (matchingActive != null) {
            // Real server job is now tracked in `freshJobs`, so drop optimistic placeholder.
            continue
        }

        // Did the job finish SO fast that it's already completed/failed on the first poll?
        val matchingFinished = freshJobs.firstOrNull { j ->
            !isJobActiveStatus(j.resolvedStatus) &&
                ((opt.jobId != null && j.id == opt.jobId) ||
                    (opt.jobId == null && j.id !in prevFinishedIds &&
                        j.recordingId == recId && jobKindLabel(j.jobType) == jobKindLabel(opt.jobType)))
        }
        if (matchingFinished != null) {
            finishedRecIds += recId
            shouldSyncAll = true
            val st = matchingFinished.resolvedStatus.lowercase()
            if (matchingFinished.id !in emittedJobIds && (st == "completed" || st == "failed")) {
                emittedJobIds += matchingFinished.id
                events += JobCompletionEvent(
                    jobId = matchingFinished.id,
                    recordingId = recId,
                    recordingTitle = matchingFinished.recordingTitle,
                    jobType = matchingFinished.jobType,
                    succeeded = st == "completed",
                    errorMessage = matchingFinished.errorMessage,
                )
            }
            continue
        }

        // Not seen yet: keep briefly while server enqueues, or fall back to refresh after grace period
        if (nowMs - opt.createdAtMs >= OPTIMISTIC_GRACE_MS) {
            finishedRecIds += recId
            shouldSyncAll = true
        } else {
            nextOptimistic[recId] = opt
        }
    }

    return JobTransitionDiff(
        finishedRecordingIds = finishedRecIds,
        events = events,
        remainingOptimistic = nextOptimistic,
        shouldSyncAll = shouldSyncAll,
    )
}

/**
 * Application-scoped, recomposition-proof live processing tracker.
 *
 * Unlike a Compose `LaunchedEffect` keyed on `hasActiveProcessing` (which cancels itself
 * mid-refresh the instant the last job completes!), this tracker runs on `AppGraph.appScope`,
 * polls `/api/v1/jobs` only while work is active, refreshes each recording's Room detail & list
 * immediately as its individual job completes, and emits completion/failure events.
 */
class ProcessingJobTracker(
    private val api: SpeakrApi,
    private val repository: SpeakrRepository,
    private val sessionStore: SessionStore,
    private val scope: CoroutineScope,
    private val isInForeground: () -> Boolean = { true },
) {
    private val _jobs = MutableStateFlow<List<JobStatusDto>>(emptyList())
    val jobs: StateFlow<List<JobStatusDto>> = _jobs.asStateFlow()

    private val _optimistic = MutableStateFlow<Map<Long, OptimisticJob>>(emptyMap())

    val activeJobsByRecording: StateFlow<Map<Long, JobStatusDto>> =
        combine(_jobs, _optimistic) { serverJobs, optMap ->
            val result = linkedMapOf<Long, JobStatusDto>()
            // Optimistic jobs first (overridden by real server jobs with live progress/stage)
            for ((recId, opt) in optMap) {
                result[recId] = opt.toSyntheticDto()
            }
            // Server jobs are ordered newest-first; keep the newest active job per recording
            for (job in serverJobs) {
                val recId = job.recordingId ?: continue
                if (isJobActiveStatus(job.resolvedStatus)) {
                    val existing = result[recId]
                    if (existing == null || existing.id < 0) {
                        result[recId] = job
                    }
                }
            }
            result
        }.stateIn(scope, SharingStarted.Eagerly, emptyMap())

    private val _events = MutableSharedFlow<JobCompletionEvent>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val events: SharedFlow<JobCompletionEvent> = _events.asSharedFlow()

    @Volatile
    private var openRecordingId: Long? = null

    @Volatile
    private var hasActiveRecordingRow: Boolean = false

    private var pollLoopJob: Job? = null

    // A recording can stay in a processing status without a job; the list is then read less and less often
    private var staleSyncs = 0
    private var nextStaleSyncAtMs = 0L

    fun setOpenRecordingId(recordingId: Long?) {
        openRecordingId = recordingId
    }

    /**
     * Called when Room recordings list changes so background uploads or server-side jobs
     * reflected via `recording.status` automatically wake the tracker.
     */
    fun notifyRecordingStatuses(recordings: List<RecordingItem>) {
        val active = recordings.any { isRecordingProcessingStatus(it.status) }
        val wasActive = hasActiveRecordingRow
        hasActiveRecordingRow = active
        if (active && !wasActive) {
            ensurePolling()
        }
    }

    /**
     * Immediately marks a recording as queued optimistically and wakes polling.
     */
    fun trackAction(recordingId: Long?, jobType: String, jobId: Long? = null) {
        if (recordingId != null) {
            _optimistic.value = _optimistic.value + (
                recordingId to OptimisticJob(
                    recordingId = recordingId,
                    jobType = jobType,
                    jobId = jobId,
                )
            )
        }
        scope.launch {
            pollOnce(forceSyncIfNoActive = recordingId == null)
            ensurePolling()
        }
    }

    fun trackBatch(recordingIds: Collection<Long>, jobType: String) {
        if (recordingIds.isEmpty()) return
        val now = System.currentTimeMillis()
        val additions = recordingIds.associateWith { OptimisticJob(it, jobType, null, now) }
        _optimistic.value = _optimistic.value + additions
        scope.launch {
            pollOnce(forceSyncIfNoActive = false)
            ensurePolling()
        }
    }

    /**
     * One-shot refresh (e.g., on sign-in, pull-to-refresh, ON_RESUME, or after upload completion).
     */
    fun refreshNow(alsoReloadOpenDetail: Boolean = false) {
        if (!sessionStore.session.value.isSignedIn) return
        scope.launch {
            val active = pollOnce(forceSyncIfNoActive = false)
            if (alsoReloadOpenDetail) {
                openRecordingId?.let { id -> runCatching { repository.loadRecordingDetail(id) } }
            }
            if (active || hasActiveRecordingRow || _optimistic.value.isNotEmpty()) {
                ensurePolling()
            }
        }
    }

    fun reset() {
        pollLoopJob?.cancel()
        pollLoopJob = null
        _jobs.value = emptyList()
        _optimistic.value = emptyMap()
        hasActiveRecordingRow = false
    }

    private fun ensurePolling() {
        if (!sessionStore.session.value.isSignedIn) return
        if (pollLoopJob?.isActive == true) return
        pollLoopJob = scope.launch {
            try {
                while (sessionStore.session.value.isSignedIn) {
                    // In steps, so that a job started during a long wait is followed at once
                    var waitedMs = 0L
                    while (waitedMs < pollDelayMs()) {
                        delay(1000L)
                        waitedMs += 1000L
                    }
                    // ON_RESUME starts the loop again
                    if (!isInForeground()) break
                    val stillActive = pollOnce(forceSyncIfNoActive = false)
                    if (!stillActive && !hasActiveRecordingRow && _optimistic.value.isEmpty()) {
                        break
                    }
                }
            } finally {
                pollLoopJob = null
            }
        }
    }

    private fun pollDelayMs(): Long {
        val open = openRecordingId
        val openIsActive = open != null && (activeJobsByRecording.value.containsKey(open) || _optimistic.value.containsKey(open))
        return if (staleSyncs > 0) staleDelayMs() else if (openIsActive) 2000L else 4000L
    }

    private fun staleDelayMs(): Long = (4_000L shl staleSyncs.coerceAtMost(5)).coerceAtMost(60_000L)

    private suspend fun pollOnce(forceSyncIfNoActive: Boolean): Boolean {
        if (!sessionStore.session.value.isSignedIn) return false
        val previous = _jobs.value
        val fresh = runCatching { api.listJobs() }.getOrNull() ?: return previous.any { isJobActiveStatus(it.resolvedStatus) }

        val diff = diffJobTransitions(
            previousJobs = previous,
            freshJobs = fresh,
            optimistic = _optimistic.value,
            nowMs = System.currentTimeMillis(),
        )
        val stillActive = fresh.any { isJobActiveStatus(it.resolvedStatus) }
        val recordingsToReload = LinkedHashSet<Long>(diff.finishedRecordingIds)
        val currentOpen = openRecordingId
        if (diff.shouldSyncAll && currentOpen != null && currentOpen in diff.finishedRecordingIds) {
            recordingsToReload += currentOpen
        }

        val stale = !stillActive && hasActiveRecordingRow && diff.remainingOptimistic.isEmpty()
        val now = System.currentTimeMillis()
        val needsStaleRowSync = stale && now >= nextStaleSyncAtMs
        if (!stale) {
            staleSyncs = 0
            nextStaleSyncAtMs = 0L
        } else if (needsStaleRowSync) {
            staleSyncs++
            nextStaleSyncAtMs = now + staleDelayMs()
        }
        if (diff.shouldSyncAll || needsStaleRowSync || (forceSyncIfNoActive && !stillActive)) {
            // Fetch updated details & list into Room BEFORE clearing the live processing banner
            // so the UI transitions directly from "Generating..." to the fresh content with zero flicker.
            for (recId in recordingsToReload) {
                runCatching { repository.loadRecordingDetail(recId) }
            }
            runCatching { repository.syncAll() }
            if (needsStaleRowSync && currentOpen != null && currentOpen !in recordingsToReload) {
                runCatching { repository.loadRecordingDetail(currentOpen) }
            }
        }

        _jobs.value = fresh
        _optimistic.value = diff.remainingOptimistic
        diff.events.filter { it.isShown() }.forEach { event ->
            val status = event.recordingId?.let { id -> runCatching { repository.recordingStatus(id) }.getOrNull() }
            _events.tryEmit(event.withRecordingStatus(status))
        }
        return stillActive
    }
}

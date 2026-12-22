package io.github.murtazanasir.speakr.data.repo

import io.github.murtazanasir.speakr.data.api.ApiException
import io.github.murtazanasir.speakr.data.api.AttachmentDto
import io.github.murtazanasir.speakr.data.api.CalendarEventDto
import io.github.murtazanasir.speakr.data.api.CapabilitiesDto
import io.github.murtazanasir.speakr.data.api.FolderDto
import io.github.murtazanasir.speakr.data.api.RecordingDto
import io.github.murtazanasir.speakr.data.api.SpeakerDto
import io.github.murtazanasir.speakr.data.api.SpeakrApi
import io.github.murtazanasir.speakr.data.api.TagDto
import io.github.murtazanasir.speakr.data.api.TranscriptResponseDto
import io.github.murtazanasir.speakr.data.api.TranscriptSegmentDto
import io.github.murtazanasir.speakr.data.api.isVideoMedia
import io.github.murtazanasir.speakr.data.auth.SessionStore
import io.github.murtazanasir.speakr.data.db.FolderEntity
import io.github.murtazanasir.speakr.data.db.LocalUploadEntity
import io.github.murtazanasir.speakr.data.db.PendingOpEntity
import io.github.murtazanasir.speakr.data.db.RecordingDetailEntity
import io.github.murtazanasir.speakr.data.db.RecordingEntity
import io.github.murtazanasir.speakr.data.db.SpeakerEntity
import io.github.murtazanasir.speakr.data.db.SpeakrDatabase
import io.github.murtazanasir.speakr.data.db.TagEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

data class RecordingItem(
    val id: Long,
    val title: String,
    val status: String,
    val audioDuration: Double?,
    val fileSize: Long?,
    val createdAt: String,
    val updatedAt: String,
    val meetingDate: String?,
    val participants: String?,
    val folderId: Long?,
    val folderName: String?,
    val folderColor: String?,
    val tags: List<TagDto>,
    val hasTranscription: Boolean,
    val hasSummary: Boolean,
    val hasTranslation: Boolean,
    val isInbox: Boolean,
    val isHighlighted: Boolean,
    val isArchived: Boolean,
    val isShared: Boolean,
    val keepAudioOnly: Boolean,
    val deletionExempt: Boolean,
    val audioDeleted: Boolean,
    val ownerName: String?,
    val sharePermission: String?,
    val attachmentCount: Int,
    val summaryPreview: String?,
    val mimeType: String? = null,
    val originalFilename: String? = null,
) {
    /** True when the stored media file is a video (mirrors Speakr Web `isVideoRecording`). */
    val isVideo: Boolean
        get() = isVideoMedia(mimeType, originalFilename, keepAudioOnly)

    /** Mirrors Speakr Web `showsVideoMark`: video recording whose media has not been removed. */
    val showsVideoMark: Boolean
        get() = isVideo && !audioDeleted
}

data class RecordingDetail(
    val recordingId: Long,
    val transcript: TranscriptResponseDto?,
    val translatedTranscript: TranscriptResponseDto?,
    val summaryMarkdown: String,
    val notesMarkdown: String,
    val peaks: List<Float>,
    val events: List<CalendarEventDto>,
    val attachments: List<AttachmentDto>,
)

@Serializable
private data class PatchRecordingPayload(
    val title: String? = null,
    val folderId: Long? = null,
    val clearFolder: Boolean = false,
    val isInbox: Boolean? = null,
    val isHighlighted: Boolean? = null,
    val isArchived: Boolean? = null,
)

@Serializable
private data class TextPayload(val text: String)

@Serializable
private data class TagsPayload(val tagIds: List<Long>)

class SpeakrRepository(
    val api: SpeakrApi,
    private val db: SpeakrDatabase,
    private val sessionStore: SessionStore,
) {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
    private val uploadMutex = Mutex()

    private val _capabilities = MutableStateFlow(CapabilitiesDto())
    val capabilities: StateFlow<CapabilitiesDto> = _capabilities.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    val recordings: Flow<List<RecordingItem>> = db.recordingDao().observeAll()
        .map { list -> list.map { it.toDomain() } }
        .flowOn(Dispatchers.Default)

    val folders: Flow<List<FolderEntity>> = db.folderDao().observeAll()
    val tags: Flow<List<TagEntity>> = db.tagDao().observeAll()
    val speakers: Flow<List<SpeakerEntity>> = db.speakerDao().observeAll()
    val pendingOpCount: Flow<Int> = db.pendingOpDao().observeCount()
    val localUploads: Flow<List<LocalUploadEntity>> = db.localUploadDao().observeAll()

    fun observeRecording(id: Long): Flow<RecordingItem?> =
        db.recordingDao().observeById(id)
            .map { it?.toDomain() }
            .flowOn(Dispatchers.Default)

    fun observeDetail(id: Long): Flow<RecordingDetail?> =
        db.recordingDetailDao().observe(id)
            .map { it?.toDomain() }
            .flowOn(Dispatchers.Default)

    suspend fun syncAll(fullRefresh: Boolean = false) {
        if (!sessionStore.session.value.isSignedIn) return
        _isSyncing.value = true
        try {
            drainOutbox()
            coroutineScope {
                val capsJob = async { runCatching { api.getCapabilities() }.getOrNull() }
                val foldersJob = async { runCatching { api.listFolders() }.getOrNull() }
                val tagsJob = async { runCatching { api.listTags() }.getOrNull() }
                val speakersJob = async { runCatching { api.listSpeakers() }.getOrNull() }

                capsJob.await()?.let { _capabilities.value = it }
                foldersJob.await()?.let { list ->
                    db.folderDao().replaceAll(list.map { it.toEntity() })
                }
                tagsJob.await()?.let { list ->
                    db.tagDao().replaceAll(list.map { it.toEntity() })
                }
                speakersJob.await()?.let { list ->
                    db.speakerDao().replaceAll(list.map { it.toEntity() })
                }
            }

            // Clean up any stale already-uploaded queue entries from earlier sessions
            db.localUploadDao().clearUploaded()

            val cursor = if (fullRefresh) null else sessionStore.session.value.changesCursor
            if (cursor != null && _capabilities.value.changesFeedEnabled) {
                syncDelta(cursor)
            } else {
                syncFullRecordings()
            }
        } finally {
            _isSyncing.value = false
        }
    }

    private suspend fun syncDelta(startCursor: String) {
        var cursor: String? = startCursor
        var hasMore = true
        while (hasMore) {
            val resp = api.getRecordingChanges(cursor = cursor, limit = 100)
            val upserts = mutableListOf<RecordingEntity>()
            val deletes = mutableListOf<Long>()
            resp.changes.forEach { change ->
                if (change.type == "delete") {
                    deletes.add(change.id)
                } else {
                    change.recording?.let { upserts.add(it.toEntity()) }
                }
            }
            if (upserts.isNotEmpty()) db.recordingDao().upsertAll(upserts)
            if (deletes.isNotEmpty()) db.recordingDao().deleteByIds(deletes)
            cursor = resp.nextCursor
            hasMore = resp.hasMore && !cursor.isNullOrBlank()
        }
        if (!cursor.isNullOrBlank()) {
            sessionStore.updateCursor(cursor)
        }
    }

    private suspend fun syncFullRecordings() {
        val all = mutableListOf<RecordingEntity>()
        val first = api.listRecordings(page = 1, perPage = 100, scope = "all")
        all.addAll(first.recordings.map { it.toEntity() })
        val totalPages = (first.pagination?.pages ?: first.pages).coerceAtMost(10)
        if (totalPages > 1 && first.recordings.isNotEmpty()) {
            // Fetch remaining pages in bounded parallel batches of 3 to cut multi-page sync latency.
            for (batch in (2..totalPages).chunked(3)) {
                val batchResults = coroutineScope {
                    batch.map { page ->
                        async { api.listRecordings(page = page, perPage = 100, scope = "all") }
                    }.awaitAll()
                }
                batchResults.forEach { resp ->
                    all.addAll(resp.recordings.map { it.toEntity() })
                }
            }
        }
        db.recordingDao().replaceAll(all)
        // Capture current cursor for subsequent delta syncs
        runCatching {
            val delta = api.getRecordingChanges(cursor = null, limit = 1)
            if (!delta.nextCursor.isNullOrBlank()) {
                sessionStore.updateCursor(delta.nextCursor)
            }
        }
    }

    suspend fun loadRecordingDetail(recordingId: Long): RecordingDetail {
        val existing = db.recordingDetailDao().get(recordingId)
        val rec = runCatching { api.getRecording(recordingId) }.getOrNull()
        rec?.let { db.recordingDao().upsert(it.toEntity()) }

        return coroutineScope {
            val transcriptJob = async { runCatching { api.getTranscript(recordingId) }.getOrNull() }
            val translatedJob = async {
                if (rec?.hasTranslation == true) runCatching { api.getTranscript(recordingId, translated = true) }.getOrNull()
                else null
            }
            val summaryJob = async { runCatching { api.getSummary(recordingId) }.getOrNull() }
            val notesJob = async { runCatching { api.getNotes(recordingId) }.getOrNull() }
            val peaksJob = async {
                if (rec?.isAudioRemoved == true) null else api.getPeaks(recordingId)
            }
            val eventsJob = async { runCatching { api.getRecordingEvents(recordingId) }.getOrDefault(emptyList()) }
            val attachmentsJob = async { api.listAttachments(recordingId) }

            val transcript = transcriptJob.await()
            val translated = translatedJob.await()
            val summary = summaryJob.await()?.summary ?: rec?.summary ?: existing?.summaryMarkdown.orEmpty()
            val notes = notesJob.await()?.notes ?: rec?.notes ?: existing?.notesMarkdown.orEmpty()
            val peaks = peaksJob.await()?.peaks ?: emptyList()
            val events = eventsJob.await()
            val attachments = attachmentsJob.await()

            val entity = RecordingDetailEntity(
                recordingId = recordingId,
                transcriptJson = transcript?.let { json.encodeToString(it) } ?: existing?.transcriptJson,
                translatedTranscriptJson = translated?.let { json.encodeToString(it) } ?: existing?.translatedTranscriptJson,
                summaryMarkdown = summary,
                notesMarkdown = notes,
                peaksJson = if (peaks.isNotEmpty()) json.encodeToString(peaks) else existing?.peaksJson,
                eventsJson = json.encodeToString(events),
                attachmentsJson = json.encodeToString(attachments),
                syncedAtEpochMs = System.currentTimeMillis(),
            )
            db.recordingDetailDao().upsert(entity)
            entity.toDomain()
        }
    }

    // ---- Optimistic Mutations + Offline Outbox ---------------------------------------------

    suspend fun toggleStar(recordingId: Long) {
        val current = db.recordingDao().getById(recordingId) ?: return
        val next = !current.isHighlighted
        db.recordingDao().upsert(current.copy(isHighlighted = next))
        executeOrQueue(
            opType = "UPDATE_RECORDING",
            recordingId = recordingId,
            payloadJson = json.encodeToString(PatchRecordingPayload(isHighlighted = next)),
        ) { key ->
            val updated = api.updateRecording(recordingId, isHighlighted = next, idempotencyKey = key)
            upsertMergedPatch(recordingId, updated)
        }
    }

    suspend fun toggleInbox(recordingId: Long) {
        val current = db.recordingDao().getById(recordingId) ?: return
        val next = !current.isInbox
        db.recordingDao().upsert(current.copy(isInbox = next))
        executeOrQueue(
            opType = "UPDATE_RECORDING",
            recordingId = recordingId,
            payloadJson = json.encodeToString(PatchRecordingPayload(isInbox = next)),
        ) { key ->
            val updated = api.updateRecording(recordingId, isInbox = next, idempotencyKey = key)
            upsertMergedPatch(recordingId, updated)
        }
    }

    suspend fun toggleArchive(recordingId: Long) {
        val current = db.recordingDao().getById(recordingId) ?: return
        val next = !current.isArchived
        db.recordingDao().upsert(current.copy(isArchived = next))
        executeOrQueue(
            opType = "UPDATE_RECORDING",
            recordingId = recordingId,
            payloadJson = json.encodeToString(PatchRecordingPayload(isArchived = next)),
        ) { key ->
            val updated = api.updateRecording(recordingId, isArchived = next, idempotencyKey = key)
            upsertMergedPatch(recordingId, updated)
        }
    }

    suspend fun updateTitle(recordingId: Long, title: String) {
        val current = db.recordingDao().getById(recordingId) ?: return
        db.recordingDao().upsert(current.copy(title = title))
        executeOrQueue(
            opType = "UPDATE_RECORDING",
            recordingId = recordingId,
            payloadJson = json.encodeToString(PatchRecordingPayload(title = title)),
        ) { key ->
            val updated = api.updateRecording(recordingId, title = title, idempotencyKey = key)
            upsertMergedPatch(recordingId, updated)
        }
    }

    suspend fun moveToFolder(recordingId: Long, folder: FolderEntity?) {
        val current = db.recordingDao().getById(recordingId) ?: return
        db.recordingDao().upsert(
            current.copy(
                folderId = folder?.id,
                folderName = folder?.name,
                folderColor = folder?.color,
            ),
        )
        executeOrQueue(
            opType = "UPDATE_RECORDING",
            recordingId = recordingId,
            payloadJson = json.encodeToString(
                PatchRecordingPayload(folderId = folder?.id, clearFolder = folder == null),
            ),
        ) { key ->
            val updated = api.updateRecording(
                recordingId,
                folderId = folder?.id,
                clearFolder = folder == null,
                idempotencyKey = key,
            )
            upsertMergedPatch(recordingId, updated)
        }
    }

    suspend fun saveNotes(recordingId: Long, notes: String) {
        val detail = db.recordingDetailDao().get(recordingId)
            ?: RecordingDetailEntity(recordingId, null, null, "", notes, null, null, null, System.currentTimeMillis())
        db.recordingDetailDao().upsert(detail.copy(notesMarkdown = notes))
        executeOrQueue(
            opType = "UPDATE_NOTES",
            recordingId = recordingId,
            payloadJson = json.encodeToString(TextPayload(notes)),
        ) {
            api.updateNotes(recordingId, notes)
        }
    }

    suspend fun saveSummary(recordingId: Long, summary: String) {
        val detail = db.recordingDetailDao().get(recordingId)
            ?: RecordingDetailEntity(recordingId, null, null, summary, "", null, null, null, System.currentTimeMillis())
        db.recordingDetailDao().upsert(detail.copy(summaryMarkdown = summary))
        executeOrQueue(
            opType = "UPDATE_SUMMARY",
            recordingId = recordingId,
            payloadJson = json.encodeToString(TextPayload(summary)),
        ) {
            api.updateSummary(recordingId, summary)
        }
    }

    suspend fun saveTags(recordingId: Long, selectedTags: List<TagDto>) {
        val current = db.recordingDao().getById(recordingId)
        if (current != null) {
            db.recordingDao().upsert(current.copy(tagsJson = json.encodeToString(selectedTags)))
        }
        val tagIds = selectedTags.map { it.id }
        executeOrQueue(
            opType = "SET_TAGS",
            recordingId = recordingId,
            payloadJson = json.encodeToString(TagsPayload(tagIds)),
        ) {
            api.setRecordingTags(recordingId, tagIds)
        }
    }

    suspend fun deleteRecording(recordingId: Long) {
        db.recordingDao().deleteById(recordingId)
        db.recordingDetailDao().delete(recordingId)
        executeOrQueue(
            opType = "DELETE_RECORDING",
            recordingId = recordingId,
            payloadJson = "{}",
        ) {
            api.deleteRecording(recordingId)
        }
    }

    suspend fun queueLocalUpload(
        file: File,
        mimeType: String,
        title: String,
        notes: String,
        folderId: Long?,
        tagIds: List<Long>,
        durationSec: Double,
        keepAudioOnly: Boolean = false,
        language: String? = null,
        transcriptionModel: String? = null,
        minSpeakers: Int? = null,
        maxSpeakers: Int? = null,
        hotwords: String? = null,
        initialPrompt: String? = null,
    ): LocalUploadEntity {
        val key = UUID.randomUUID().toString()
        val entity = LocalUploadEntity(
            idempotencyKey = key,
            filePath = file.absolutePath,
            fileName = file.name,
            mimeType = mimeType,
            title = title,
            notes = notes,
            folderId = folderId,
            tagIdsCsv = tagIds.joinToString(","),
            durationSec = durationSec,
            fileSizeBytes = file.length(),
            keepAudioOnly = keepAudioOnly,
            language = language?.trim()?.takeIf { it.isNotBlank() },
            transcriptionModel = transcriptionModel?.trim()?.takeIf { it.isNotBlank() },
            minSpeakers = minSpeakers,
            maxSpeakers = maxSpeakers,
            hotwords = hotwords?.trim()?.takeIf { it.isNotBlank() },
            initialPrompt = initialPrompt?.trim()?.takeIf { it.isNotBlank() },
            status = "QUEUED",
            createdAtMs = System.currentTimeMillis(),
        )
        db.localUploadDao().upsert(entity)
        return entity
    }

    suspend fun uploadLocalUpload(idempotencyKey: String): Result<RecordingEntity> = uploadMutex.withLock {
        val item = db.localUploadDao().getPending().firstOrNull { it.idempotencyKey == idempotencyKey }
            ?: return@withLock Result.failure(IllegalStateException("Queued recording not found"))
        uploadSingleEntity(item)
    }

    suspend fun uploadPendingLocalRecordings(): List<RecordingEntity> = uploadMutex.withLock {
        val uploaded = mutableListOf<RecordingEntity>()
        // Uploads run one at a time under this lock, so none is running now
        db.localUploadDao().requeueInterrupted()
        for (item in db.localUploadDao().getPending()) {
            if (!sessionStore.session.value.isSignedIn) break
            uploadSingleEntity(item).onSuccess { uploaded.add(it) }
        }
        uploaded
    }

    private suspend fun uploadSingleEntity(item: LocalUploadEntity): Result<RecordingEntity> {
        val file = File(item.filePath)
        if (!file.exists()) {
            db.localUploadDao().updateStatus(item.idempotencyKey, "FAILED", "Local audio file missing")
            return Result.failure(IllegalStateException("Local audio file missing"))
        }
        db.localUploadDao().updateStatus(item.idempotencyKey, "UPLOADING")
        return try {
            val tagIds = item.tagIdsCsv.split(",").mapNotNull { it.trim().toLongOrNull() }
            val rec = api.uploadRecording(
                file = file,
                mimeType = item.mimeType,
                title = item.title,
                notes = item.notes,
                folderId = item.folderId,
                tagIds = tagIds,
                language = item.language,
                transcriptionModel = item.transcriptionModel,
                minSpeakers = item.minSpeakers,
                maxSpeakers = item.maxSpeakers,
                hotwords = item.hotwords,
                initialPrompt = item.initialPrompt,
                keepAudioOnly = item.keepAudioOnly,
                idempotencyKey = item.idempotencyKey,
            )
            val entity = rec.toEntity()
            db.recordingDao().upsert(entity)
            // Immediately remove the completed upload from the queue and clean up the local staging copy
            db.localUploadDao().delete(item.idempotencyKey)
            runCatching { file.delete() }
            Result.success(entity)
        } catch (e: ApiException) {
            val nextStatus = if (isPermanentRejection(e.statusCode)) "FAILED" else "QUEUED"
            db.localUploadDao().updateStatus(item.idempotencyKey, nextStatus, e.message ?: "Upload failed")
            Result.failure(e)
        } catch (e: Exception) {
            // Network/IO failure -> keep QUEUED so WorkManager retries automatically when back online
            db.localUploadDao().updateStatus(item.idempotencyKey, "QUEUED", e.message ?: "Waiting for server connection")
            Result.failure(e)
        }
    }

    suspend fun hasQueuedUploads(): Boolean = db.localUploadDao().observeAll().first().any { it.status == "QUEUED" || it.status == "UPLOADING" }

    suspend fun removeLocalUpload(idempotencyKey: String) {
        val existing = db.localUploadDao().getPending().firstOrNull { it.idempotencyKey == idempotencyKey }
        db.localUploadDao().delete(idempotencyKey)
        existing?.filePath?.let { path -> runCatching { File(path).delete() } }
    }

    suspend fun clearUploadedLocalUploads() {
        db.localUploadDao().clearUploaded()
    }

    suspend fun drainOutbox(): Int {
        var drained = 0
        for (op in db.pendingOpDao().getAll()) {
            try {
                when (op.opType) {
                    "UPDATE_RECORDING" -> {
                        val p = json.decodeFromString<PatchRecordingPayload>(op.payloadJson)
                        val updated = api.updateRecording(
                            id = op.recordingId,
                            title = p.title,
                            folderId = p.folderId,
                            clearFolder = p.clearFolder,
                            isInbox = p.isInbox,
                            isHighlighted = p.isHighlighted,
                            isArchived = p.isArchived,
                            idempotencyKey = op.idempotencyKey,
                        )
                        upsertMergedPatch(op.recordingId, updated)
                    }
                    "UPDATE_NOTES" -> {
                        val p = json.decodeFromString<TextPayload>(op.payloadJson)
                        api.updateNotes(op.recordingId, p.text)
                    }
                    "UPDATE_SUMMARY" -> {
                        val p = json.decodeFromString<TextPayload>(op.payloadJson)
                        api.updateSummary(op.recordingId, p.text)
                    }
                    "SET_TAGS" -> {
                        val p = json.decodeFromString<TagsPayload>(op.payloadJson)
                        api.setRecordingTags(op.recordingId, p.tagIds)
                    }
                    "DELETE_RECORDING" -> api.deleteRecording(op.recordingId)
                }
                db.pendingOpDao().delete(op.opId)
                drained++
            } catch (e: ApiException) {
                if (isPermanentRejection(e.statusCode)) {
                    // Permanent 4xx rejection: drop operation so queue does not stall forever.
                    db.pendingOpDao().delete(op.opId)
                } else {
                    db.pendingOpDao().recordFailure(op.opId, e.message)
                }
            } catch (e: Exception) {
                db.pendingOpDao().recordFailure(op.opId, e.message ?: "Network error")
            }
        }
        return drained
    }

    private suspend fun executeOrQueue(
        opType: String,
        recordingId: Long,
        payloadJson: String,
        remoteAction: suspend (idempotencyKey: String) -> Unit,
    ) {
        val key = UUID.randomUUID().toString()
        try {
            remoteAction(key)
        } catch (e: ApiException) {
            if (!isPermanentRejection(e.statusCode)) {
                db.pendingOpDao().insert(
                    PendingOpEntity(
                        idempotencyKey = key,
                        opType = opType,
                        recordingId = recordingId,
                        payloadJson = payloadJson,
                        createdAtMs = System.currentTimeMillis(),
                        lastError = e.message,
                    ),
                )
            } else {
                throw e
            }
        } catch (e: Exception) {
            db.pendingOpDao().insert(
                PendingOpEntity(
                    idempotencyKey = key,
                    opType = opType,
                    recordingId = recordingId,
                    payloadJson = payloadJson,
                    createdAtMs = System.currentTimeMillis(),
                    lastError = e.message,
                ),
            )
        }
    }

    suspend fun clearLocalCache() {
        db.recordingDao().clearAll()
        db.recordingDetailDao().clearAll()
        db.folderDao().clearAll()
        db.tagDao().clearAll()
        db.speakerDao().clearAll()
        db.pendingOpDao().clearAll()
    }

    // ---- Mappers ---------------------------------------------------------------------------

    /**
     * Merges a partial `PATCH /api/v1/recordings/{id}` response into the cached Room row so
     * list-only fields omitted from the PATCH payload (`createdAt`, `audioDuration`, `tagsJson`,
     * `folderName`, `hasTranscription`, `attachmentCount`, etc.) are never clobbered.
     */
    private suspend fun upsertMergedPatch(recordingId: Long, dto: RecordingDto) {
        val existing = db.recordingDao().getById(recordingId)
        val merged = if (existing != null) mergeRecordingPatch(existing, dto) else dto.toEntity()
        db.recordingDao().upsert(merged)
    }

    fun RecordingDto.toEntity(): RecordingEntity = RecordingEntity(
        id = id,
        title = title?.takeIf { it.isNotBlank() } ?: "Untitled recording #$id",
        status = status,
        audioDuration = audioDuration,
        fileSize = fileSize,
        createdAt = createdAt.orEmpty(),
        updatedAt = updatedAt ?: createdAt.orEmpty(),
        meetingDate = meetingDate,
        participants = participants,
        folderId = folderId ?: folder?.id,
        folderName = folder?.name,
        folderColor = folder?.color,
        tagsJson = json.encodeToString(tags),
        hasTranscription = hasTranscription || !transcription.isNullOrBlank(),
        hasSummary = hasSummary || !summary.isNullOrBlank(),
        hasTranslation = hasTranslation || !transcriptionTranslation.isNullOrBlank(),
        isInbox = isInbox,
        isHighlighted = isHighlighted,
        isArchived = isArchived,
        isShared = isShared || share != null,
        keepAudioOnly = keepAudioOnly,
        deletionExempt = deletionExempt,
        audioDeleted = isAudioRemoved,
        ownerName = owner?.name?.takeIf { it.isNotBlank() } ?: owner?.username,
        sharePermission = share?.permission,
        attachmentCount = attachmentCount,
        summaryPreview = summary?.take(220),
        mimeType = mimeType,
        originalFilename = originalFilename,
    )

    private fun RecordingEntity.toDomain(): RecordingItem = RecordingItem(
        id = id,
        title = title,
        status = status,
        audioDuration = audioDuration,
        fileSize = fileSize,
        createdAt = createdAt,
        updatedAt = updatedAt,
        meetingDate = meetingDate,
        participants = participants,
        folderId = folderId,
        folderName = folderName,
        folderColor = folderColor,
        tags = runCatching { json.decodeFromString<List<TagDto>>(tagsJson) }.getOrDefault(emptyList()),
        hasTranscription = hasTranscription,
        hasSummary = hasSummary,
        hasTranslation = hasTranslation,
        isInbox = isInbox,
        isHighlighted = isHighlighted,
        isArchived = isArchived,
        isShared = isShared,
        keepAudioOnly = keepAudioOnly,
        deletionExempt = deletionExempt,
        audioDeleted = audioDeleted,
        ownerName = ownerName,
        sharePermission = sharePermission,
        attachmentCount = attachmentCount,
        summaryPreview = summaryPreview,
        mimeType = mimeType,
        originalFilename = originalFilename,
    )

    private fun RecordingDetailEntity.toDomain(): RecordingDetail = RecordingDetail(
        recordingId = recordingId,
        transcript = transcriptJson?.let { runCatching { json.decodeFromString<TranscriptResponseDto>(it) }.getOrNull() },
        translatedTranscript = translatedTranscriptJson?.let { runCatching { json.decodeFromString<TranscriptResponseDto>(it) }.getOrNull() },
        summaryMarkdown = summaryMarkdown.orEmpty(),
        notesMarkdown = notesMarkdown.orEmpty(),
        peaks = peaksJson?.let { runCatching { json.decodeFromString<List<Float>>(it) }.getOrDefault(emptyList()) } ?: emptyList(),
        events = eventsJson?.let { runCatching { json.decodeFromString<List<CalendarEventDto>>(it) }.getOrDefault(emptyList()) } ?: emptyList(),
        attachments = attachmentsJson?.let { runCatching { json.decodeFromString<List<AttachmentDto>>(it) }.getOrDefault(emptyList()) } ?: emptyList(),
    )

    private fun FolderDto.toEntity() = FolderEntity(
        id = id,
        name = name,
        color = color,
        parentId = parentId,
        customPrompt = customPrompt,
        titlePrompt = titlePrompt,
        defaultLanguage = defaultLanguage,
        defaultTranscriptionModel = defaultTranscriptionModel,
        defaultHotwords = defaultHotwords,
        defaultInitialPrompt = defaultInitialPrompt,
        defaultMinSpeakers = defaultMinSpeakers,
        defaultMaxSpeakers = defaultMaxSpeakers,
        retentionDays = retentionDays,
        protectFromDeletion = protectFromDeletion || retentionDays == -1,
        isGroupFolder = isGroupFolder,
        recordingCount = recordingCount,
        totalRecordingCount = totalRecordingCount,
    )

    private fun TagDto.toEntity() = TagEntity(
        id = id,
        name = name,
        color = color,
        customPrompt = customPrompt,
        titlePrompt = titlePrompt,
        defaultLanguage = defaultLanguage,
        defaultTranscriptionModel = defaultTranscriptionModel,
        defaultHotwords = defaultHotwords,
        defaultInitialPrompt = defaultInitialPrompt,
        defaultMinSpeakers = defaultMinSpeakers,
        defaultMaxSpeakers = defaultMaxSpeakers,
        retentionDays = retentionDays,
        isAutoProcess = isAutoProcess,
        isGroupTag = isGroupTag,
        recordingCount = recordingCount,
    )

    private fun SpeakerDto.toEntity() = SpeakerEntity(
        id = id, name = name, useCount = useCount, hasVoiceProfile = hasVoiceProfile,
    )
}

/**
 * Pure merge helper for partial `PATCH /api/v1/recordings/{id}` payloads so fields omitted from
 * the PATCH response (`createdAt`, `audioDuration`, `tagsJson`, `folderName`, etc.) stay intact
 * and the row never jumps or loses metadata after a toggle.
 */
/**
 * Whether sending the same request again cannot help. A 401 is not permanent: the edit or the
 * recording is sent after the next sign-in.
 */
internal fun isPermanentRejection(statusCode: Int): Boolean =
    statusCode in 400..499 && statusCode != 401 && statusCode != 408 && statusCode != 429

internal fun mergeRecordingPatch(existing: RecordingEntity, dto: RecordingDto): RecordingEntity {
    val resolvedFolderId = dto.folderId ?: dto.folder?.id
    val folderUnchanged = resolvedFolderId == existing.folderId
    return existing.copy(
        title = dto.title?.takeIf { it.isNotBlank() } ?: existing.title,
        participants = dto.participants ?: existing.participants,
        meetingDate = dto.meetingDate ?: existing.meetingDate,
        createdAt = dto.createdAt?.takeIf { it.isNotBlank() } ?: existing.createdAt,
        updatedAt = dto.updatedAt?.takeIf { it.isNotBlank() } ?: existing.updatedAt,
        isInbox = dto.isInbox,
        isHighlighted = dto.isHighlighted,
        isArchived = dto.isArchived,
        audioDeleted = if (dto.audioAvailable != null || dto.audioDeleted || !dto.audioDeletedAt.isNullOrBlank()) {
            dto.isAudioRemoved
        } else {
            existing.audioDeleted
        },
        folderId = resolvedFolderId,
        folderName = dto.folder?.name ?: if (folderUnchanged) existing.folderName else null,
        folderColor = dto.folder?.color ?: if (folderUnchanged) existing.folderColor else null,
        // Preserve list-row uniformity: GET /recordings omits `summary`, while PATCH returns it.
        // Only refresh summaryPreview if the cached row already displayed one.
        summaryPreview = if (existing.summaryPreview != null) {
            dto.summary?.replace(Regex("\\s+"), " ")?.trim()?.take(220) ?: existing.summaryPreview
        } else {
            null
        },
        hasSummary = existing.hasSummary || dto.hasSummary || !dto.summary.isNullOrBlank(),
        mimeType = dto.mimeType?.takeIf { it.isNotBlank() } ?: existing.mimeType,
        originalFilename = dto.originalFilename?.takeIf { it.isNotBlank() } ?: existing.originalFilename,
    )
}

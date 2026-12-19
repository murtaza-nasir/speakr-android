package io.github.murtazanasir.speakr.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "recordings",
    indices = [
        Index(value = ["createdAt"]),
        Index(value = ["folderId"]),
        Index(value = ["status"]),
        Index(value = ["isArchived"]),
    ],
)
data class RecordingEntity(
    @PrimaryKey val id: Long,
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
    val tagsJson: String,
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
)

@Entity(tableName = "recording_details")
data class RecordingDetailEntity(
    @PrimaryKey val recordingId: Long,
    val transcriptJson: String?,
    val translatedTranscriptJson: String?,
    val summaryMarkdown: String?,
    val notesMarkdown: String?,
    val peaksJson: String?,
    val eventsJson: String?,
    val attachmentsJson: String?,
    val syncedAtEpochMs: Long,
)

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val id: Long,
    val name: String,
    val color: String?,
    val parentId: Long?,
    val customPrompt: String?,
    val titlePrompt: String? = null,
    val defaultLanguage: String? = null,
    val defaultTranscriptionModel: String? = null,
    val defaultHotwords: String? = null,
    val defaultInitialPrompt: String? = null,
    val defaultMinSpeakers: Int? = null,
    val defaultMaxSpeakers: Int? = null,
    val retentionDays: Int?,
    val protectFromDeletion: Boolean,
    val isGroupFolder: Boolean,
    val recordingCount: Int,
    val totalRecordingCount: Int,
)

@Entity(tableName = "tags")
data class TagEntity(
    @PrimaryKey val id: Long,
    val name: String,
    val color: String?,
    val customPrompt: String?,
    val titlePrompt: String? = null,
    val defaultLanguage: String? = null,
    val defaultTranscriptionModel: String? = null,
    val defaultHotwords: String? = null,
    val defaultInitialPrompt: String? = null,
    val defaultMinSpeakers: Int? = null,
    val defaultMaxSpeakers: Int? = null,
    val retentionDays: Int? = null,
    val isAutoProcess: Boolean = false,
    val isGroupTag: Boolean,
    val recordingCount: Int,
)

@Entity(tableName = "speakers")
data class SpeakerEntity(
    @PrimaryKey val id: Long,
    val name: String,
    val useCount: Int,
    val hasVoiceProfile: Boolean,
)

/**
 * Offline mutation outbox: optimistic writes are persisted here with an Idempotency-Key
 * and drained by WorkManager once connectivity returns.
 */
@Entity(tableName = "pending_ops")
data class PendingOpEntity(
    @PrimaryKey(autoGenerate = true) val opId: Long = 0,
    val idempotencyKey: String,
    val opType: String, // UPDATE_RECORDING, UPDATE_SUMMARY, UPDATE_NOTES, SET_TAGS, DELETE_RECORDING
    val recordingId: Long,
    val payloadJson: String,
    val createdAtMs: Long,
    val attempts: Int = 0,
    val lastError: String? = null,
)

/**
 * Local offline audio recordings & imported files awaiting upload to Speakr.
 */
@Entity(
    tableName = "local_uploads",
    indices = [
        Index(value = ["status", "createdAtMs"]),
    ],
)
data class LocalUploadEntity(
    @PrimaryKey val idempotencyKey: String,
    val filePath: String,
    val fileName: String,
    val mimeType: String,
    val title: String,
    val notes: String,
    val folderId: Long?,
    val tagIdsCsv: String,
    val durationSec: Double,
    val fileSizeBytes: Long,
    val keepAudioOnly: Boolean,
    val language: String? = null,
    val transcriptionModel: String? = null,
    val minSpeakers: Int? = null,
    val maxSpeakers: Int? = null,
    val hotwords: String? = null,
    val initialPrompt: String? = null,
    val status: String, // QUEUED, UPLOADING, UPLOADED, FAILED
    val errorMessage: String? = null,
    val remoteRecordingId: Long? = null,
    val createdAtMs: Long,
)

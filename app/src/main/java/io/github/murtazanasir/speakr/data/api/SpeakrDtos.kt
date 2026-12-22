package io.github.murtazanasir.speakr.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

@Serializable
data class ApiErrorDto(
    val error: String = "Request failed",
    val code: String? = null,
    @SerialName("required_scopes") val requiredScopes: List<String> = emptyList(),
    @SerialName("token_scopes") val tokenScopes: List<String> = emptyList(),
)

@Serializable
data class SsoStatusDto(
    @SerialName("sso_token_exchange") val ssoTokenExchange: Boolean = false,
    @SerialName("exchange_client_allowed") val exchangeClientAllowed: Boolean? = null,
)

@Serializable
data class NativeAuthConfigDto(
    @SerialName("password_login") val passwordLogin: Boolean = true,
    @SerialName("sso_enabled") val ssoEnabled: Boolean = false,
    @SerialName("sso_mode") val ssoMode: String = "none", // "server_pkce", "direct_oidc", "none"
    @SerialName("sso_provider_name") val ssoProviderName: String? = null,
    @SerialName("oidc_issuer") val oidcIssuer: String? = null,
    @SerialName("oidc_discovery_url") val oidcDiscoveryUrl: String? = null,
    @SerialName("oidc_client_id") val oidcClientId: String? = null,
    @SerialName("oidc_scopes") val oidcScopes: String = "openid profile email",
    @SerialName("sso_token_exchange") val ssoTokenExchange: Boolean = false,
    @SerialName("registration_enabled") val registrationEnabled: Boolean = false,
)

@Serializable
data class NativeSsoExchangeCodeRequestDto(
    val code: String,
    @SerialName("code_verifier") val codeVerifier: String,
    @SerialName("redirect_uri") val redirectUri: String,
    @SerialName("token_name") val tokenName: String = "Speakr Android",
)

@Serializable
data class NativeLoginRequestDto(
    val username: String,
    val password: String,
    @SerialName("token_name") val tokenName: String = "Speakr Android",
    @SerialName("expires_in_days") val expiresInDays: Int = 0,
)

@Serializable
data class NativeLoginResponseDto(
    val token: String,
    @SerialName("token_id") val tokenId: Long? = null,
    val user: UserProfileDto? = null,
)

@Serializable
data class TokenExchangeRequestDto(
    val name: String = "Speakr Android",
    @SerialName("expires_in_days") val expiresInDays: Int = 0,
    val scopes: List<String>? = null,
)

@Serializable
data class TokenExchangeResponseDto(
    val token: String,
    val id: Long? = null,
    val name: String? = null,
    val scopes: List<String> = emptyList(),
)

@Serializable
data class TokenInfoDto(
    val id: Long? = null,
    val name: String? = null,
    val scopes: List<String> = emptyList(),
    val via: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("last_used_at") val lastUsedAt: String? = null,
    @SerialName("sso_client_id") val ssoClientId: String? = null,
    @SerialName("sso_client_name") val ssoClientName: String? = null,
)

@Serializable
data class CapabilitiesDto(
    @SerialName("speakr_version") val speakrVersion: String = "",
    @SerialName("api_version") val apiVersion: String = "1.0",
    @SerialName("models_local") val modelsLocal: Boolean = false,
    val features: JsonObject = JsonObject(emptyMap()),
) {
    fun hasFeature(key: String): Boolean {
        val el = features[key] ?: return false
        return el.toString() == "true" || el.toString().contains("\"enabled\":true")
    }

    val inquireEnabled: Boolean get() = hasFeature("inquire")
    val voiceIdentifyEnabled: Boolean get() = hasFeature("voice_identify")
    val internalSharingEnabled: Boolean get() = hasFeature("internal_sharing")
    val publicSharingEnabled: Boolean get() = hasFeature("public_sharing")
    val attachmentsEnabled: Boolean get() = hasFeature("attachments")
    val semanticSearchEnabled: Boolean get() = features["search"]?.toString()?.contains("\"semantic\":true") == true
    val autoExportEnabled: Boolean get() = hasFeature("auto_export")
    val autoProcessingEnabled: Boolean get() = hasFeature("auto_processing")
    val changesFeedEnabled: Boolean get() = hasFeature("changes_feed")
    val meetingBotsEnabled: Boolean get() = hasFeature("meeting_bots")
}

@Serializable
data class UserProfileDto(
    val id: Long = 0,
    val username: String = "",
    val email: String? = null,
    val name: String? = null,
    @SerialName("job_title") val jobTitle: String? = null,
    val company: String? = null,
    @SerialName("is_admin") val isAdmin: Boolean = false,
    @SerialName("email_verified") val emailVerified: Boolean = false,
    @SerialName("sso_provider") val ssoProvider: String? = null,
    @SerialName("can_share_publicly") val canSharePublicly: Boolean = false,
    @SerialName("can_create_groups") val canCreateGroups: Boolean = false,
    @SerialName("auto_summarization") val autoSummarization: Boolean? = null,
    @SerialName("auto_speaker_labelling") val autoSpeakerLabelling: Boolean? = null,
    val preferences: JsonObject? = null,
    val storage: StorageQuotaDto? = null,
)

@Serializable
data class StorageQuotaDto(
    @SerialName("used_bytes") val usedBytes: Long = 0,
    @SerialName("quota_bytes") val quotaBytes: Long? = null,
    @SerialName("recording_count") val recordingCount: Int = 0,
)

@Serializable
data class RecordingOwnerDto(
    val id: Long = 0,
    val username: String = "",
    val name: String? = null,
)

@Serializable
data class RecordingFolderRefDto(
    val id: Long = 0,
    val name: String = "",
    val color: String? = null,
)

@Serializable
data class TagDto(
    val id: Long = 0,
    val name: String = "",
    val color: String? = null,
    @SerialName("custom_prompt") val customPrompt: String? = null,
    @SerialName("title_prompt") val titlePrompt: String? = null,
    @SerialName("default_language") val defaultLanguage: String? = null,
    @SerialName("default_transcription_model") val defaultTranscriptionModel: String? = null,
    @SerialName("default_hotwords") val defaultHotwords: String? = null,
    @SerialName("default_initial_prompt") val defaultInitialPrompt: String? = null,
    @SerialName("default_min_speakers") val defaultMinSpeakers: Int? = null,
    @SerialName("default_max_speakers") val defaultMaxSpeakers: Int? = null,
    @SerialName("retention_days") val retentionDays: Int? = null,
    @SerialName("is_auto_process") val isAutoProcess: Boolean = false,
    @SerialName("is_group_tag") val isGroupTag: Boolean = false,
    @SerialName("group_id") val groupId: Long? = null,
    @SerialName("recording_count") val recordingCount: Int = 0,
)

@Serializable
data class FolderDto(
    val id: Long = 0,
    val name: String = "",
    val color: String? = null,
    @SerialName("parent_id") val parentId: Long? = null,
    @SerialName("custom_prompt") val customPrompt: String? = null,
    @SerialName("title_prompt") val titlePrompt: String? = null,
    @SerialName("default_language") val defaultLanguage: String? = null,
    @SerialName("default_transcription_model") val defaultTranscriptionModel: String? = null,
    @SerialName("default_hotwords") val defaultHotwords: String? = null,
    @SerialName("default_initial_prompt") val defaultInitialPrompt: String? = null,
    @SerialName("default_min_speakers") val defaultMinSpeakers: Int? = null,
    @SerialName("default_max_speakers") val defaultMaxSpeakers: Int? = null,
    @SerialName("retention_days") val retentionDays: Int? = null,
    @SerialName("protect_from_deletion") val protectFromDeletion: Boolean = false,
    @SerialName("is_group_folder") val isGroupFolder: Boolean = false,
    @SerialName("group_id") val groupId: Long? = null,
    @SerialName("auto_share_on_apply") val autoShareOnApply: Boolean = false,
    @SerialName("share_with_group_lead") val shareWithGroupLead: Boolean = false,
    @SerialName("recording_count") val recordingCount: Int = 0,
    @SerialName("total_recording_count") val totalRecordingCount: Int = 0,
)

@Serializable
data class RecordingShareInfoDto(
    val permission: String? = null,
    @SerialName("shared_by") val sharedBy: String? = null,
    @SerialName("shared_at") val sharedAt: String? = null,
)

@Serializable
data class RecordingDto(
    val id: Long = 0,
    val title: String? = null,
    val status: String = "pending",
    @SerialName("audio_duration") val audioDuration: Double? = null,
    @SerialName("file_size") val fileSize: Long? = null,
    @SerialName("original_filename") val originalFilename: String? = null,
    @SerialName("mime_type") val mimeType: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("meeting_date") val meetingDate: String? = null,
    val participants: String? = null,
    @SerialName("folder_id") val folderId: Long? = null,
    val folder: RecordingFolderRefDto? = null,
    val tags: List<TagDto> = emptyList(),
    @SerialName("has_transcription") val hasTranscription: Boolean = false,
    @SerialName("has_summary") val hasSummary: Boolean = false,
    @SerialName("has_translation") val hasTranslation: Boolean = false,
    @SerialName("is_inbox") val isInbox: Boolean = false,
    @SerialName("is_highlighted") val isHighlighted: Boolean = false,
    @SerialName("is_archived") val isArchived: Boolean = false,
    @SerialName("is_shared") val isShared: Boolean = false,
    @SerialName("keep_audio_only") val keepAudioOnly: Boolean = false,
    @SerialName("deletion_exempt") val deletionExempt: Boolean = false,
    @SerialName("audio_available") val audioAvailable: Boolean? = null,
    @SerialName("audio_deleted") val audioDeleted: Boolean = false,
    @SerialName("audio_deleted_at") val audioDeletedAt: String? = null,
    @SerialName("transcription_translation") val transcriptionTranslation: String? = null,
    @SerialName("transcription_translation_language") val transcriptionTranslationLanguage: String? = null,
    @SerialName("transcription_duration_seconds") val transcriptionDurationSeconds: Int? = null,
    @SerialName("summarization_duration_seconds") val summarizationDurationSeconds: Int? = null,
    val owner: RecordingOwnerDto? = null,
    val share: RecordingShareInfoDto? = null,
    val events: List<CalendarEventDto> = emptyList(),
    @SerialName("external_refs") val externalRefs: List<ExternalRefDto> = emptyList(),
    @SerialName("attachment_count") val attachmentCount: Int = 0,
    val transcription: String? = null,
    val summary: String? = null,
    val notes: String? = null,
) {
    /**
     * Speakr API v1 reports audio availability via `audio_available: false` (and/or
     * `audio_deleted_at` timestamp). Treat any of those signals as audio removed.
     */
    val isAudioRemoved: Boolean
        get() = audioDeleted || audioAvailable == false || !audioDeletedAt.isNullOrBlank()

    val isVideoRecording: Boolean
        get() = isVideoMedia(mimeType, originalFilename, keepAudioOnly)
}

private val VIDEO_FILE_EXTENSIONS = setOf("mp4", "m4v", "webm", "mkv", "mov", "avi", "ogv", "3gp")

/**
 * Matches Speakr Web's `isVideoRecording` (`mime_type.startsWith('video/')`), with a
 * filename-extension fallback for older servers (<= v0.12.7) whose list endpoint
 * omitted `mime_type` (unless `keepAudioOnly` stripped the video stream).
 */
internal fun isVideoMedia(
    mimeType: String?,
    originalFilename: String?,
    keepAudioOnly: Boolean = false,
): Boolean {
    if (!mimeType.isNullOrBlank()) {
        return mimeType.startsWith("video/", ignoreCase = true)
    }
    if (keepAudioOnly) return false
    val ext = originalFilename?.substringAfterLast('.', missingDelimiterValue = "")?.lowercase()
    return ext != null && ext in VIDEO_FILE_EXTENSIONS
}

@Serializable
data class RecordingsListResponseDto(
    val recordings: List<RecordingDto> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    @SerialName("per_page") val perPage: Int = 50,
    val pages: Int = 1,
    val pagination: PaginationDto? = null,
)

@Serializable
data class PaginationDto(
    val page: Int = 1,
    @SerialName("per_page") val perPage: Int = 50,
    val total: Int = 0,
    @SerialName("total_pages") val pages: Int = 1,
    @SerialName("has_next") val hasNext: Boolean = false,
    @SerialName("has_prev") val hasPrev: Boolean = false,
)

@Serializable
data class RecordingChangeDto(
    val type: String = "upsert",
    val id: Long = 0,
    val recording: RecordingDto? = null,
    @SerialName("deleted_at") val deletedAt: String? = null,
    val reason: String? = null,
)

@Serializable
data class RecordingsChangesResponseDto(
    val changes: List<RecordingChangeDto> = emptyList(),
    @SerialName("next_cursor") val nextCursor: String? = null,
    @SerialName("has_more") val hasMore: Boolean = false,
)

@Serializable
data class TranscriptSegmentDto(
    val index: Int? = null,
    val speaker: String? = null,
    val text: String = "",
    val start: Double? = null,
    val end: Double? = null,
    @SerialName("start_time") val startTime: Double? = null,
    @SerialName("end_time") val endTime: Double? = null,
) {
    val startSec: Double get() = start ?: startTime ?: 0.0
    val endSec: Double get() = end ?: endTime ?: startSec
}

@Serializable
data class TranscriptResponseDto(
    val format: String = "json",
    val kind: String = "segments",
    val duration: Double? = null,
    val segments: List<TranscriptSegmentDto> = emptyList(),
    val content: String? = null,
    val raw: String? = null,
    val language: String? = null,
)

@Serializable
data class SummaryResponseDto(
    val summary: String? = null,
    @SerialName("has_summary") val hasSummary: Boolean = false,
)

@Serializable
data class NotesResponseDto(
    val notes: String? = null,
    @SerialName("has_notes") val hasNotes: Boolean = false,
)

@Serializable
data class RecordingStatusDto(
    val id: Long = 0,
    val status: String = "pending",
    val progress: Int? = null,
    @SerialName("error_message") val errorMessage: String? = null,
    @SerialName("has_transcription") val hasTranscription: Boolean = false,
    @SerialName("has_summary") val hasSummary: Boolean = false,
)

@Serializable
data class PeaksResponseDto(
    val peaks: List<Float> = emptyList(),
    val duration: Double? = null,
)

@Serializable
data class SpeakerDto(
    val id: Long = 0,
    val name: String = "",
    @SerialName("use_count") val useCount: Int = 0,
    @SerialName("has_voice_profile") val hasVoiceProfile: Boolean = false,
    @SerialName("voice_sample_count") val voiceSampleCount: Int = 0,
)

@Serializable
data class RecordingSpeakersResponseDto(
    val speakers: List<JsonElement> = emptyList(),
    val suggestions: JsonElement? = null,
)

@Serializable
data class CalendarEventDto(
    val id: Long = 0,
    val title: String = "",
    val description: String? = null,
    @SerialName("start_time") val startTime: String? = null,
    @SerialName("end_time") val endTime: String? = null,
    val location: String? = null,
    @SerialName("all_day") val allDay: Boolean = false,
)

@Serializable
data class ExternalRefDto(
    val id: Long = 0,
    val system: String = "",
    val ref: String = "",
    val kind: String? = null,
    val label: String? = null,
    val url: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class ShareLinkDto(
    val id: Long = 0,
    @SerialName("share_url") val shareUrl: String = "",
    val active: Boolean = true,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("share_summary") val shareSummary: Boolean = true,
    @SerialName("share_notes") val shareNotes: Boolean = false,
    @SerialName("share_attachments") val shareAttachments: Boolean = false,
)

@Serializable
data class InternalShareDto(
    val id: Long? = null,
    @SerialName("recording_id") val recordingId: Long = 0,
    @SerialName("owner_id") val ownerId: Long? = null,
    @SerialName("owner_username") val ownerUsername: String? = null,
    @SerialName("user_id") val userId: Long? = null,
    val username: String? = null,
    val name: String? = null,
    val email: String? = null,
    @SerialName("can_edit") val canEdit: Boolean = false,
    @SerialName("can_reshare") val canReshare: Boolean = false,
    @SerialName("is_owner") val isOwner: Boolean = false,
    @SerialName("permissions_editable") val permissionsEditable: Boolean = false,
    @SerialName("source_type") val sourceType: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
) {
    val permission: String
        get() = when {
            isOwner -> "owner"
            canReshare -> "reshare"
            canEdit -> "edit"
            else -> "view"
        }
}

@Serializable
data class AttachmentDto(
    val id: String = "",
    @SerialName("recording_id") val recordingId: Long = 0,
    val filename: String = "",
    @SerialName("content_type") val contentType: String = "application/octet-stream",
    @SerialName("file_size") val fileSize: Long = 0,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("uploaded_by") val uploadedBy: String? = null,
)

@Serializable
data class ChatMessageDto(
    val role: String,
    val content: String,
)

@Serializable
data class VoiceSuggestionDto(
    @SerialName("speaker_id") val speakerId: Long = 0,
    val name: String = "",
    val similarity: Double? = null,
    val confidence: Double? = null,
)

@Serializable
data class SpeakerIdentifyResponseDto(
    val success: Boolean = false,
    @SerialName("speaker_map") val speakerMap: Map<String, String> = emptyMap(),
)

@Serializable
data class SpeakerSuggestionsResponseDto(
    val success: Boolean = false,
    val suggestions: Map<String, List<VoiceSuggestionDto>> = emptyMap(),
)

@Serializable
data class ChatCitationDto(
    val n: Int? = null,
    @SerialName("recording_id") val recordingId: Long? = null,
    val title: String? = null,
    @SerialName("recording_title") val recordingTitle: String? = null,
    @SerialName("segment_index") val segmentIndex: Int? = null,
    @SerialName("start_time") val startTime: Double? = null,
    @SerialName("end_time") val endTime: Double? = null,
    val seconds: Double? = null,
    val speaker: String? = null,
    val quote: String? = null,
    val snippet: String? = null,
    val url: String? = null,
) {
    val resolvedTitle: String? get() = title?.takeIf { it.isNotBlank() } ?: recordingTitle?.takeIf { it.isNotBlank() }
    val resolvedStartSec: Double? get() = startTime ?: seconds
    val resolvedQuote: String? get() = quote?.takeIf { it.isNotBlank() } ?: snippet?.takeIf { it.isNotBlank() }
}

@Serializable
data class RecordingChatResponseDto(
    val response: String? = null,
    val answer: String? = null,
    val message: String? = null,
    val sources: List<ChatCitationDto> = emptyList(),
    val citations: List<ChatCitationDto> = emptyList(),
) {
    val text: String get() = response ?: answer ?: message ?: ""
    val allCitations: List<ChatCitationDto> get() = if (sources.isNotEmpty()) sources else citations
}

@Serializable
data class InquireResponseDto(
    val answer: String = "",
    val citations: List<ChatCitationDto> = emptyList(),
    val sources: List<ChatCitationDto> = emptyList(),
    val mode: String? = null,
    @SerialName("searched_count") val searchedCount: Int? = null,
) {
    val allCitations: List<ChatCitationDto> get() = if (citations.isNotEmpty()) citations else sources
}

@Serializable
data class SearchHitDto(
    @SerialName("recording_id") val recordingId: Long = 0,
    val title: String? = null,
    val field: String? = null,
    val snippet: String? = null,
    val text: String? = null,
    val score: Double? = null,
    @SerialName("segment_index") val segmentIndex: Int? = null,
    @SerialName("start_time") val startTime: Double? = null,
    @SerialName("end_time") val endTime: Double? = null,
    val speaker: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
) {
    val displaySnippet: String?
        get() = snippet?.takeIf { it.isNotBlank() } ?: text?.takeIf { it.isNotBlank() }
}

@Serializable
data class SearchResponseDto(
    val results: List<SearchHitDto> = emptyList(),
    val hits: List<SearchHitDto> = emptyList(),
    val total: Int = 0,
    val mode: String = "keyword",
) {
    val allHits: List<SearchHitDto> get() = if (results.isNotEmpty()) results else hits
}

@Serializable
data class TranscriptionConnectorDto(
    val connector: String? = null,
    @SerialName("default_model") val defaultModel: String? = null,
    val models: List<JsonElement> = emptyList(),
    val capabilities: Map<String, Boolean> = emptyMap(),
) {
    fun modelOptions(): List<Pair<String, String>> = models.mapNotNull { el ->
        when (el) {
            is kotlinx.serialization.json.JsonPrimitive -> el.content.takeIf { it.isNotBlank() }?.let { it to it }
            is JsonObject -> {
                val v = (el["value"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: return@mapNotNull null
                val l = (el["label"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.takeIf { it.isNotBlank() } ?: v
                v to l
            }
            else -> null
        }
    }
}

@Serializable
data class NotificationDto(
    val id: Long = 0,
    val type: String = "info",
    val title: String = "",
    val message: String = "",
    @SerialName("recording_id") val recordingId: Long? = null,
    @SerialName("is_read") val isRead: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class JobStatusDto(
    val id: Long = 0,
    @SerialName("recording_id") val recordingId: Long? = null,
    @SerialName("recording_title") val recordingTitle: String? = null,
    @SerialName("job_type") val jobType: String = "transcription",
    @SerialName("job_status") val jobStatus: String? = null,
    val status: String? = null,
    @SerialName("queue_type") val queueType: String? = null,
    @SerialName("queue_position") val queuePosition: Int? = null,
    @SerialName("progress_done") val progressDone: Int? = null,
    @SerialName("progress_total") val progressTotal: Int? = null,
    val stage: String? = null,
    @SerialName("stage_detail") val stageDetail: String? = null,
    @SerialName("can_cancel") val canCancel: Boolean = false,
    @SerialName("cancel_requested") val cancelRequested: Boolean = false,
    @SerialName("error_message") val errorMessage: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("completed_at") val completedAt: String? = null,
) {
    val resolvedStatus: String get() = jobStatus ?: status ?: "pending"
}

@Serializable
data class PromptTemplateDto(
    val id: Long = 0,
    val name: String = "",
    val description: String? = null,
    val template: String? = null,
    val content: String? = null,
    val hotwords: String? = null,
    val kind: String = "summary",
    @SerialName("is_default") val isDefault: Boolean = false,
) {
    val resolvedContent: String get() = template ?: content ?: ""
}

@Serializable
data class WebhookDto(
    val id: Long = 0,
    val name: String = "",
    val url: String = "",
    val events: List<String> = emptyList(),
    val enabled: Boolean = true,
    @SerialName("auto_paused") val autoPaused: Boolean = false,
    @SerialName("consecutive_failures") val consecutiveFailures: Int = 0,
    @SerialName("include_shared") val includeShared: Boolean = false,
    @SerialName("last_delivery_at") val lastDeliveryAt: String? = null,
)

@Serializable
data class StatsDto(
    @SerialName("total_recordings") val totalRecordings: Int = 0,
    @SerialName("total_duration_seconds") val totalDurationSeconds: Double = 0.0,
    @SerialName("total_speakers") val totalSpeakers: Int = 0,
    @SerialName("total_folders") val totalFolders: Int = 0,
    @SerialName("total_tags") val totalTags: Int = 0,
)

@Serializable
data class UserSearchCandidateDto(
    val id: Long = 0,
    val username: String = "",
    val name: String? = null,
    val email: String? = null,
)

@Serializable
data class AccountUsageStorageDto(
    @SerialName("used_bytes") val usedBytes: Long = 0,
    @SerialName("quota_bytes") val quotaBytes: Long? = null,
    @SerialName("used_display") val usedDisplay: String? = null,
    @SerialName("quota_display") val quotaDisplay: String? = null,
    val percentage: Double = 0.0,
    val level: String? = null,
)

@Serializable
data class AccountUsageDto(
    @SerialName("has_budget") val hasBudget: Boolean = false,
    val budget: Long? = null,
    val usage: Long = 0,
    val percentage: Double = 0.0,
    val level: String? = null,
    val storage: AccountUsageStorageDto? = null,
)

@Serializable
data class WebhookDeliveryDto(
    val id: Long = 0,
    val event: String = "",
    val status: String = "",
    @SerialName("http_status") val httpStatus: Int? = null,
    val error: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("delivered_at") val deliveredAt: String? = null,
)

@Serializable
data class SharesOverviewPublicItemDto(
    val id: Long = 0,
    @SerialName("recording_id") val recordingId: Long = 0,
    @SerialName("recording_title") val recordingTitle: String? = null,
    @SerialName("share_url") val shareUrl: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class SharesOverviewInternalItemDto(
    val id: Long = 0,
    @SerialName("recording_id") val recordingId: Long = 0,
    @SerialName("recording_title") val recordingTitle: String? = null,
    val username: String? = null,
    @SerialName("owner_username") val ownerUsername: String? = null,
    @SerialName("can_edit") val canEdit: Boolean = false,
    @SerialName("can_reshare") val canReshare: Boolean = false,
)

@Serializable
data class SharesOverviewDto(
    @SerialName("public_shares") val publicShares: List<SharesOverviewPublicItemDto> = emptyList(),
    @SerialName("internal_shares") val internalShares: List<SharesOverviewInternalItemDto> = emptyList(),
    @SerialName("shared_with_me") val sharedWithMe: List<SharesOverviewInternalItemDto> = emptyList(),
)

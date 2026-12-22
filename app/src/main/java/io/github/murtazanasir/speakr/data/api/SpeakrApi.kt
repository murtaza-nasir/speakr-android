package io.github.murtazanasir.speakr.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.Cache
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit

class ApiException(
    val statusCode: Int,
    val code: String?,
    override val message: String,
    val retryAfterSeconds: Long? = null,
    val requiredScopes: List<String> = emptyList(),
) : IOException(message)

/** Scopes (null = full access) and expiry (0 = none) for a token created with [TokenInfoDto]. */
data class TokenLimits(val scopes: List<String>?, val expiresInDays: Int)

fun tokenLimits(current: TokenInfoDto, now: Instant): TokenLimits {
    val full = current.scopes.isEmpty() || "full" in current.scopes
    // The server gives the voice scope in the web settings only, never to a token request.
    val scopes = if (full) null else current.scopes - "voice"
    if (scopes != null && scopes.isEmpty()) {
        throw IOException("The API token of this sign-in cannot create other tokens. Create the token in the web app.")
    }
    val expiresAt = current.expiresAt?.takeIf { it.isNotBlank() } ?: return TokenLimits(scopes, 0)
    // The server sends UTC without an offset. A minute is left for a difference between the clocks.
    val expiry = runCatching { LocalDateTime.parse(expiresAt.removeSuffix("Z")).toInstant(ZoneOffset.UTC) }
        .getOrElse { throw IOException("The expiry date of this sign-in could not be read.") }
    val days = Duration.between(now.plusSeconds(60), expiry).toDays()
    if (days < 1) {
        throw IOException("The API token of this sign-in expires in less than a day. Sign in again or create the token in the web app.")
    }
    return TokenLimits(scopes, days.toInt())
}

/**
 * Complete REST API v1 client for Speakr (covers all 64 v0.12.5 endpoints plus
 * the Android parity extensions on /api/v1).
 */
class SpeakrApi(
    private val baseUrlProvider: () -> String,
    private val tokenProvider: () -> String?,
    val client: OkHttpClient = defaultClient(),
    /** Called with the token of a request that the server refused as invalid, expired or revoked. */
    private val onTokenRejected: (token: String) -> Unit = {},
) {
    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }

    companion object {
        const val CODE_AUTHENTICATION_REQUIRED = "authentication_required"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(cacheDir: File? = null): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(180, TimeUnit.SECONDS)
            .apply {
                if (cacheDir != null) {
                    // 20 MB disk cache enables automatic If-None-Match / 304 Not Modified on ETag endpoints.
                    cache(Cache(File(cacheDir, "http_cache"), 20L * 1024L * 1024L))
                }
            }
            .build()

        fun normalizeServerUrl(raw: String): String {
            var u = raw.trim()
            if (u.isEmpty()) return ""
            if (!u.startsWith("http://") && !u.startsWith("https://")) {
                u = "https://$u"
            }
            return u.trimEnd('/')
        }
    }

    private fun apiUrl(path: String, query: Map<String, String?> = emptyMap()): String {
        val base = normalizeServerUrl(baseUrlProvider())
        require(base.isNotEmpty()) { "Server URL is not configured" }
        val cleanPath = if (path.startsWith("/")) path else "/$path"
        val full = "$base/api/v1$cleanPath"
        val parsed = full.toHttpUrlOrNull() ?: throw IllegalArgumentException("Invalid URL: $full")
        val builder = parsed.newBuilder()
        query.forEach { (k, v) -> if (!v.isNullOrBlank()) builder.addQueryParameter(k, v) }
        return builder.build().toString()
    }

    fun audioStreamUrl(recordingId: Long): String = apiUrl("/recordings/$recordingId/audio")

    fun attachmentDownloadUrl(recordingId: Long, attachmentId: String): String =
        apiUrl("/recordings/$recordingId/attachments/$attachmentId/download")

    fun authHeaders(): Map<String, String> {
        val token = tokenProvider()
        return if (!token.isNullOrBlank()) mapOf("Authorization" to "Bearer $token") else emptyMap()
    }

    /**
     * Only the answer of Speakr itself counts: a 401 without this code can come from a proxy in
     * front of the server and says nothing about the token.
     */
    private fun reportRejectedToken(statusCode: Int, code: String?, sentToken: String?) {
        if (statusCode == 401 && code == CODE_AUTHENTICATION_REQUIRED && !sentToken.isNullOrBlank()) {
            onTokenRejected(sentToken)
        }
    }

    private suspend fun executeRaw(
        method: String,
        path: String,
        query: Map<String, String?> = emptyMap(),
        jsonBody: String? = null,
        headers: Map<String, String> = emptyMap(),
        authenticated: Boolean = true,
        overrideToken: String? = null,
    ): Pair<Int, String> = withContext(Dispatchers.IO) {
        val url = apiUrl(path, query)
        val reqBuilder = Request.Builder().url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "SpeakrAndroid/0.1")

        val bearer = overrideToken ?: if (authenticated) tokenProvider() else null
        if (!bearer.isNullOrBlank()) {
            reqBuilder.header("Authorization", "Bearer $bearer")
        }
        headers.forEach { (k, v) -> reqBuilder.header(k, v) }

        val body = jsonBody?.toRequestBody(JSON_MEDIA)
        when (method.uppercase()) {
            "GET" -> reqBuilder.get()
            "DELETE" -> if (body != null) reqBuilder.delete(body) else reqBuilder.delete()
            "POST" -> reqBuilder.post(body ?: "{}".toRequestBody(JSON_MEDIA))
            "PUT" -> reqBuilder.put(body ?: "{}".toRequestBody(JSON_MEDIA))
            "PATCH" -> reqBuilder.patch(body ?: "{}".toRequestBody(JSON_MEDIA))
            else -> reqBuilder.method(method, body)
        }

        client.newCall(reqBuilder.build()).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val parsed = runCatching { json.decodeFromString<ApiErrorDto>(raw) }.getOrNull()
                val retryAfter = resp.header("Retry-After")?.toLongOrNull()
                if (overrideToken == null) reportRejectedToken(resp.code, parsed?.code, bearer)
                throw ApiException(
                    statusCode = resp.code,
                    code = parsed?.code,
                    message = parsed?.error ?: "HTTP ${resp.code}: ${resp.message}",
                    retryAfterSeconds = retryAfter,
                    requiredScopes = parsed?.requiredScopes ?: emptyList(),
                )
            }
            resp.code to raw
        }
    }

    private inline fun <reified T> decodeEntity(raw: String, wrapperKey: String): T {
        val obj = json.parseToJsonElement(raw).jsonObject
        val target = obj[wrapperKey]
        return if (target != null) json.decodeFromJsonElement(target) else json.decodeFromString(raw)
    }

    private inline fun <reified T> decodeList(raw: String, wrapperKey: String): List<T> {
        val el = json.parseToJsonElement(raw)
        val arr = if (el is JsonArray) el else el.jsonObject[wrapperKey]?.jsonArray ?: JsonArray(emptyList())
        return arr.map { json.decodeFromJsonElement(it) }
    }

    private fun buildOrganizerPayload(
        name: String,
        color: String?,
        includeNulls: Boolean,
        parentId: Long? = null,
        includeParent: Boolean = false,
        customPrompt: String? = null,
        titlePrompt: String? = null,
        defaultLanguage: String? = null,
        defaultTranscriptionModel: String? = null,
        defaultHotwords: String? = null,
        defaultInitialPrompt: String? = null,
        defaultMinSpeakers: Int? = null,
        defaultMaxSpeakers: Int? = null,
        retentionDays: Int? = null,
        protectFromDeletion: Boolean = false,
        includeProtectFlag: Boolean = false,
        isAutoProcess: Boolean? = null,
    ): String = buildJsonObject {
        fun putOptionalString(key: String, value: String?) {
            val clean = value?.takeIf { it.isNotBlank() }
            if (clean != null) put(key, clean)
            else if (includeNulls) put(key, JsonPrimitive(null as String?))
        }
        fun putOptionalLong(key: String, value: Long?) {
            if (value != null) put(key, value)
            else if (includeNulls) put(key, JsonPrimitive(null as String?))
        }
        fun putOptionalInt(key: String, value: Int?) {
            if (value != null) put(key, value)
            else if (includeNulls) put(key, JsonPrimitive(null as String?))
        }
        put("name", name)
        color?.let { put("color", it) }
        if (includeParent) putOptionalLong("parent_id", parentId)
        putOptionalString("custom_prompt", customPrompt)
        putOptionalString("title_prompt", titlePrompt)
        putOptionalString("default_language", defaultLanguage)
        putOptionalString("default_transcription_model", defaultTranscriptionModel)
        putOptionalString("default_hotwords", defaultHotwords)
        putOptionalString("default_initial_prompt", defaultInitialPrompt)
        putOptionalInt("default_min_speakers", defaultMinSpeakers)
        putOptionalInt("default_max_speakers", defaultMaxSpeakers)
        if (includeProtectFlag && (protectFromDeletion || includeNulls)) {
            put("protect_from_deletion", protectFromDeletion)
        }
        if (protectFromDeletion) {
            put("retention_days", -1)
        } else {
            putOptionalInt("retention_days", retentionDays)
        }
        if (isAutoProcess != null && (isAutoProcess || includeNulls)) {
            put("is_auto_process", isAutoProcess)
        }
    }.toString()

    // ---- Auth & Discovery ------------------------------------------------------------------

    suspend fun getSsoStatus(clientId: String? = null): SsoStatusDto {
        val (_, raw) = executeRaw(
            "GET", "/sso/status",
            query = mapOf("client_id" to clientId),
            authenticated = false,
        )
        return json.decodeFromString(raw)
    }

    suspend fun getNativeAuthConfig(): NativeAuthConfigDto? = runCatching {
        val (_, raw) = executeRaw("GET", "/auth/native-config", authenticated = false)
        json.decodeFromString<NativeAuthConfigDto>(raw)
    }.getOrNull()

    suspend fun loginWithPassword(req: NativeLoginRequestDto): NativeLoginResponseDto {
        val (_, raw) = executeRaw(
            "POST", "/auth/login",
            jsonBody = json.encodeToString(req),
            authenticated = false,
        )
        return json.decodeFromString(raw)
    }

    suspend fun exchangeNativeSsoCode(req: NativeSsoExchangeCodeRequestDto): NativeLoginResponseDto {
        val (_, raw) = executeRaw(
            "POST", "/auth/sso/exchange-code",
            jsonBody = json.encodeToString(req),
            authenticated = false,
        )
        return json.decodeFromString(raw)
    }

    suspend fun exchangeSsoToken(ssoAccessToken: String, req: TokenExchangeRequestDto): TokenExchangeResponseDto {
        val (_, raw) = executeRaw(
            "POST", "/tokens/exchange",
            jsonBody = json.encodeToString(req),
            authenticated = false,
            overrideToken = ssoAccessToken,
        )
        return json.decodeFromString(raw)
    }

    suspend fun getCapabilities(): CapabilitiesDto {
        val (_, raw) = executeRaw("GET", "/capabilities")
        return json.decodeFromString(raw)
    }

    suspend fun getCurrentUser(): UserProfileDto {
        val (_, raw) = executeRaw("GET", "/users/me")
        return json.decodeFromString(raw)
    }

    suspend fun getCurrentToken(): TokenInfoDto {
        val (_, raw) = executeRaw("GET", "/tokens/current")
        return json.decodeFromString(raw)
    }

    suspend fun revokeCurrentToken() {
        executeRaw("DELETE", "/tokens/current")
    }

    suspend fun getTranscriptionConnector(): TranscriptionConnectorDto {
        val (_, raw) = executeRaw("GET", "/transcription")
        return json.decodeFromString(raw)
    }

    suspend fun getStats(): StatsDto {
        val (_, raw) = executeRaw("GET", "/stats")
        return json.decodeFromString(raw)
    }

    // ---- Recordings ------------------------------------------------------------------------

    suspend fun listRecordings(
        page: Int = 1,
        perPage: Int = 50,
        scope: String? = null,
        folderId: Long? = null,
        tagId: Long? = null,
        speakerId: Long? = null,
        inbox: Boolean? = null,
        highlighted: Boolean? = null,
        archived: Boolean? = null,
        status: String? = null,
        sort: String? = null,
        search: String? = null,
    ): RecordingsListResponseDto {
        val q = buildMap<String, String?> {
            put("page", page.toString())
            put("per_page", perPage.toString())
            put("scope", scope)
            put("folder_id", folderId?.toString())
            put("tag_id", tagId?.toString())
            put("speaker_id", speakerId?.toString())
            if (inbox != null) put("is_inbox", inbox.toString())
            if (highlighted != null) put("is_highlighted", highlighted.toString())
            if (archived != null) put("is_archived", archived.toString())
            put("status", status)
            put("sort", sort)
            put("search", search)
        }
        val (_, raw) = executeRaw("GET", "/recordings", query = q)
        return json.decodeFromString(raw)
    }

    /** Changes to the own and the shared recordings since a cursor; without a cursor every recording. */
    suspend fun getRecordingChanges(cursor: String? = null, limit: Int = 100): RecordingsChangesResponseDto {
        val (_, raw) = executeRaw(
            "GET", "/recordings/changes",
            query = mapOf("cursor" to cursor, "limit" to limit.toString(), "scope" to "all"),
        )
        return json.decodeFromString(raw)
    }

    suspend fun getRecording(id: Long): RecordingDto {
        // The transcript is loaded on its own, with its timestamps
        val (_, raw) = executeRaw("GET", "/recordings/$id", query = mapOf("include" to "summary,notes"))
        return decodeEntity(raw, "recording")
    }

    suspend fun getRecordingStatus(id: Long): RecordingStatusDto {
        val (_, raw) = executeRaw("GET", "/recordings/$id/status")
        return json.decodeFromString(raw)
    }

    suspend fun updateRecording(
        id: Long,
        title: String? = null,
        participants: String? = null,
        meetingDate: String? = null,
        folderId: Long? = null,
        clearFolder: Boolean = false,
        isInbox: Boolean? = null,
        isHighlighted: Boolean? = null,
        isArchived: Boolean? = null,
        idempotencyKey: String? = null,
    ): RecordingDto {
        val payload = buildJsonObject {
            title?.let { put("title", it) }
            participants?.let { put("participants", it) }
            meetingDate?.let { put("meeting_date", it) }
            if (clearFolder) put("folder_id", JsonPrimitive(null as String?))
            else folderId?.let { put("folder_id", it) }
            isInbox?.let { put("is_inbox", it) }
            isHighlighted?.let { put("is_highlighted", it) }
            isArchived?.let { put("is_archived", it) }
        }
        val headers = idempotencyKey?.let { mapOf("Idempotency-Key" to it) } ?: emptyMap()
        val (_, raw) = executeRaw("PATCH", "/recordings/$id", jsonBody = payload.toString(), headers = headers)
        return decodeEntity(raw, "recording")
    }

    suspend fun deleteRecording(id: Long) {
        executeRaw("DELETE", "/recordings/$id")
    }

    suspend fun deleteRecordingAudio(id: Long) {
        executeRaw("POST", "/recordings/$id/delete-audio")
    }

    suspend fun batchUpdateRecordings(
        ids: List<Long>,
        folderId: Long? = null,
        clearFolder: Boolean = false,
        isInbox: Boolean? = null,
        isHighlighted: Boolean? = null,
        isArchived: Boolean? = null,
        addTagIds: List<Long>? = null,
        removeTagIds: List<Long>? = null,
    ) {
        val payload = buildJsonObject {
            put("recording_ids", buildJsonArray { ids.forEach { add(JsonPrimitive(it)) } })
            if (clearFolder) put("folder_id", JsonPrimitive(null as String?))
            else folderId?.let { put("folder_id", it) }
            isInbox?.let { put("is_inbox", it) }
            isHighlighted?.let { put("is_highlighted", it) }
            isArchived?.let { put("is_archived", it) }
            addTagIds?.let { list -> put("add_tag_ids", buildJsonArray { list.forEach { add(JsonPrimitive(it)) } }) }
            removeTagIds?.let { list -> put("remove_tag_ids", buildJsonArray { list.forEach { add(JsonPrimitive(it)) } }) }
        }
        executeRaw("PATCH", "/recordings/batch", jsonBody = payload.toString())
    }

    suspend fun batchDeleteRecordings(ids: List<Long>) {
        val payload = buildJsonObject {
            put("recording_ids", buildJsonArray { ids.forEach { add(JsonPrimitive(it)) } })
        }
        executeRaw("DELETE", "/recordings/batch", jsonBody = payload.toString())
    }

    suspend fun batchTranscribeRecordings(ids: List<Long>, model: String? = null) {
        val payload = buildJsonObject {
            put("recording_ids", buildJsonArray { ids.forEach { add(JsonPrimitive(it)) } })
            model?.let { put("transcription_model", it) }
        }
        executeRaw("POST", "/recordings/batch/transcribe", jsonBody = payload.toString())
    }

    // ---- Upload ----------------------------------------------------------------------------

    suspend fun uploadRecording(
        file: File,
        mimeType: String = "audio/mp4",
        title: String? = null,
        notes: String? = null,
        folderId: Long? = null,
        tagIds: List<Long> = emptyList(),
        language: String? = null,
        transcriptionModel: String? = null,
        minSpeakers: Int? = null,
        maxSpeakers: Int? = null,
        hotwords: String? = null,
        initialPrompt: String? = null,
        meetingDate: String? = null,
        participants: String? = null,
        keepAudioOnly: Boolean = false,
        autoSummarize: Boolean? = null,
        idempotencyKey: String? = null,
    ): RecordingDto = withContext(Dispatchers.IO) {
        val url = apiUrl("/recordings/upload")
        val multipart = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("file", file.name, file.asRequestBody(mimeType.toMediaType()))
        title?.takeIf { it.isNotBlank() }?.let { multipart.addFormDataPart("title", it) }
        notes?.takeIf { it.isNotBlank() }?.let { multipart.addFormDataPart("notes", it) }
        folderId?.let { multipart.addFormDataPart("folder_id", it.toString()) }
        tagIds.forEachIndexed { idx, tagId ->
            multipart.addFormDataPart("tag_ids[$idx]", tagId.toString())
        }
        language?.takeIf { it.isNotBlank() }?.let { multipart.addFormDataPart("language", it) }
        transcriptionModel?.takeIf { it.isNotBlank() }?.let { multipart.addFormDataPart("transcription_model", it) }
        minSpeakers?.let { multipart.addFormDataPart("min_speakers", it.toString()) }
        maxSpeakers?.let { multipart.addFormDataPart("max_speakers", it.toString()) }
        hotwords?.takeIf { it.isNotBlank() }?.let { multipart.addFormDataPart("hotwords", it) }
        initialPrompt?.takeIf { it.isNotBlank() }?.let { multipart.addFormDataPart("initial_prompt", it) }
        meetingDate?.takeIf { it.isNotBlank() }?.let { multipart.addFormDataPart("meeting_date", it) }
        participants?.takeIf { it.isNotBlank() }?.let { multipart.addFormDataPart("participants", it) }
        if (keepAudioOnly) multipart.addFormDataPart("keep_audio_only", "true")
        autoSummarize?.let { multipart.addFormDataPart("auto_summarize", it.toString()) }
        idempotencyKey?.let { multipart.addFormDataPart("idempotency_key", it) }

        val reqBuilder = Request.Builder().url(url)
            .header("Accept", "application/json")
            .post(multipart.build())
        val sentToken = tokenProvider()?.takeIf { it.isNotBlank() }
        sentToken?.let { reqBuilder.header("Authorization", "Bearer $it") }

        client.newCall(reqBuilder.build()).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val parsed = runCatching { json.decodeFromString<ApiErrorDto>(raw) }.getOrNull()
                reportRejectedToken(resp.code, parsed?.code, sentToken)
                throw ApiException(resp.code, parsed?.code, parsed?.error ?: "Upload failed (${resp.code})")
            }
            decodeEntity(raw, "recording")
        }
    }

    // ---- Transcript, Summary, Notes, Peaks, Processing -------------------------------------

    suspend fun getTranscript(id: Long, translated: Boolean = false): TranscriptResponseDto {
        val q = buildMap<String, String?> {
            put("format", "json")
            if (translated) put("translation", "true")
        }
        val (_, raw) = executeRaw("GET", "/recordings/$id/transcript", query = q)
        return json.decodeFromString(raw)
    }

    suspend fun exportTranscript(
        id: Long,
        format: String = "text",
        translated: Boolean = false,
        templateId: Long? = null,
    ): String {
        val q = buildMap<String, String?> {
            put("format", format)
            if (translated) put("translation", "true")
            templateId?.let { put("template_id", it.toString()) }
        }
        val (_, raw) = executeRaw("GET", "/recordings/$id/transcript", query = q)
        return runCatching {
            val obj = json.parseToJsonElement(raw).jsonObject
            (obj["content"] as? JsonPrimitive)?.content ?: raw
        }.getOrDefault(raw)
    }

    suspend fun updateTranscriptSegments(id: Long, segments: List<TranscriptSegmentDto>) {
        val payload = buildJsonObject {
            put("segments", json.encodeToJsonElement(kotlinx.serialization.builtins.ListSerializer(TranscriptSegmentDto.serializer()), segments))
        }
        executeRaw("PUT", "/recordings/$id/transcript", jsonBody = payload.toString())
    }

    private fun extractJobId(raw: String): Long? = runCatching {
        json.parseToJsonElement(raw).jsonObject["job_id"]?.jsonPrimitive?.longOrNull
    }.getOrNull()

    suspend fun translateTranscript(id: Long, targetLanguage: String): Long? {
        val payload = buildJsonObject { put("target_language", targetLanguage) }
        val (_, raw) = executeRaw("POST", "/recordings/$id/translate", jsonBody = payload.toString())
        return extractJobId(raw)
    }

    suspend fun getPeaks(id: Long): PeaksResponseDto? = runCatching {
        val (_, raw) = executeRaw("GET", "/recordings/$id/peaks")
        json.decodeFromString<PeaksResponseDto>(raw)
    }.getOrNull()

    suspend fun getSummary(id: Long): SummaryResponseDto {
        val (_, raw) = executeRaw("GET", "/recordings/$id/summary")
        return json.decodeFromString(raw)
    }

    suspend fun updateSummary(id: Long, summary: String) {
        val payload = buildJsonObject { put("summary", summary) }
        executeRaw("PUT", "/recordings/$id/summary", jsonBody = payload.toString())
    }

    suspend fun summarizeRecording(
        id: Long,
        customPrompt: String? = null,
        promptMode: String? = null,
        additionalInstructions: String? = null,
        promptVariables: Map<String, String>? = null,
    ): Long? {
        val payload = buildJsonObject {
            customPrompt?.takeIf { it.isNotBlank() }?.let { put("custom_prompt", it) }
            promptMode?.takeIf { it.isNotBlank() }?.let { put("prompt_mode", it) }
            additionalInstructions?.takeIf { it.isNotBlank() }?.let { put("additional_instructions", it) }
            if (!promptVariables.isNullOrEmpty()) {
                put("prompt_variables", buildJsonObject {
                    promptVariables.forEach { (k, v) -> put(k, v) }
                })
            }
        }
        val (_, raw) = executeRaw("POST", "/recordings/$id/summarize", jsonBody = payload.toString())
        return extractJobId(raw)
    }

    suspend fun transcribeRecording(
        id: Long,
        language: String? = null,
        transcriptionModel: String? = null,
        minSpeakers: Int? = null,
        maxSpeakers: Int? = null,
        hotwords: String? = null,
        initialPrompt: String? = null,
    ): Long? {
        val payload = buildJsonObject {
            language?.let { put("language", it) }
            transcriptionModel?.takeIf { it.isNotBlank() }?.let { put("transcription_model", it) }
            minSpeakers?.let { put("min_speakers", it) }
            maxSpeakers?.let { put("max_speakers", it) }
            hotwords?.takeIf { it.isNotBlank() }?.let { put("hotwords", it) }
            initialPrompt?.takeIf { it.isNotBlank() }?.let { put("initial_prompt", it) }
        }
        val (_, raw) = executeRaw("POST", "/recordings/$id/transcribe", jsonBody = payload.toString())
        return extractJobId(raw)
    }

    suspend fun resetRecordingStatus(id: Long) {
        executeRaw("POST", "/recordings/$id/reset-status")
    }

    suspend fun mergeRecordings(recordingIds: List<Long>, title: String? = null) {
        val payload = buildJsonObject {
            put("recording_ids", buildJsonArray { recordingIds.forEach { add(JsonPrimitive(it)) } })
            title?.takeIf { it.isNotBlank() }?.let { put("title", it) }
        }
        executeRaw("POST", "/recordings/merge", jsonBody = payload.toString())
    }

    suspend fun regenerateTitle(id: Long): String? {
        val (_, raw) = executeRaw("POST", "/recordings/$id/regenerate_title")
        val obj = json.parseToJsonElement(raw).jsonObject
        return obj["title"]?.let { json.decodeFromJsonElement<String>(it) }
    }

    suspend fun getNotes(id: Long): NotesResponseDto {
        val (_, raw) = executeRaw("GET", "/recordings/$id/notes")
        return json.decodeFromString(raw)
    }

    suspend fun updateNotes(id: Long, notes: String) {
        val payload = buildJsonObject { put("notes", notes) }
        executeRaw("PUT", "/recordings/$id/notes", jsonBody = payload.toString())
    }

    // ---- Chat & Inquire (Ambrose) & Search -------------------------------------------------

    suspend fun chatAboutRecording(
        id: Long,
        message: String,
        history: List<ChatMessageDto> = emptyList(),
    ): RecordingChatResponseDto {
        val payload = buildJsonObject {
            put("message", message)
            put("conversation_history", buildJsonArray {
                history.forEach { m ->
                    add(buildJsonObject {
                        put("role", m.role)
                        put("content", m.content)
                    })
                }
            })
        }
        val (_, raw) = executeRaw("POST", "/recordings/$id/chat", jsonBody = payload.toString())
        return json.decodeFromString(raw)
    }

    suspend fun inquire(
        question: String,
        history: List<ChatMessageDto> = emptyList(),
        scope: String = "all",
        mode: String = "auto",
        folderId: Long? = null,
        folderIds: List<Long> = emptyList(),
        tagIds: List<Long> = emptyList(),
        speakers: List<String> = emptyList(),
        dateFrom: String? = null,
        dateTo: String? = null,
    ): InquireResponseDto {
        val payload = buildInquirePayload(
            question = question,
            history = history,
            scope = scope,
            mode = mode,
            stream = false,
            folderId = folderId,
            folderIds = folderIds,
            tagIds = tagIds,
            speakers = speakers,
            dateFrom = dateFrom,
            dateTo = dateTo,
        )
        val (_, raw) = executeRaw("POST", "/inquire", jsonBody = payload)
        return json.decodeFromString(raw)
    }

    /**
     * Streams an Ambrose Inquire response via SSE (`POST /api/v1/inquire` with `stream: true`),
     * surfacing live agent steps and text deltas, with automatic fallback if the server responds
     * with a single `application/json` payload (e.g. empty filter scope).
     */
    suspend fun inquireStream(
        question: String,
        history: List<ChatMessageDto> = emptyList(),
        scope: String = "all",
        mode: String = "auto",
        folderId: Long? = null,
        folderIds: List<Long> = emptyList(),
        tagIds: List<Long> = emptyList(),
        speakers: List<String> = emptyList(),
        dateFrom: String? = null,
        dateTo: String? = null,
        onAgentStep: suspend (label: String, status: String, detail: String?) -> Unit = { _, _, _ -> },
        onDelta: suspend (String) -> Unit = {},
        onCompleteJson: suspend (InquireResponseDto) -> Unit = {},
    ) = withContext(Dispatchers.IO) {
        val payload = buildInquirePayload(
            question = question,
            history = history,
            scope = scope,
            mode = mode,
            stream = true,
            folderId = folderId,
            folderIds = folderIds,
            tagIds = tagIds,
            speakers = speakers,
            dateFrom = dateFrom,
            dateTo = dateTo,
        )
        val url = apiUrl("/inquire")
        val reqBuilder = Request.Builder()
            .url(url)
            .header("Accept", "text/event-stream, application/json")
            .header("Cache-Control", "no-cache")
            .header("User-Agent", "SpeakrAndroid/0.1")
            .post(payload.toRequestBody(JSON_MEDIA))
        val sentToken = tokenProvider()?.takeIf { it.isNotBlank() }
        sentToken?.let { reqBuilder.header("Authorization", "Bearer $it") }

        val streamingClient = client.newBuilder()
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .build()

        streamingClient.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) {
                val errBody = resp.body?.string().orEmpty()
                val parsed = runCatching { json.decodeFromString<ApiErrorDto>(errBody) }.getOrNull()
                reportRejectedToken(resp.code, parsed?.code, sentToken)
                throw ApiException(resp.code, parsed?.code, parsed?.error ?: "HTTP ${resp.code}")
            }
            val ct = resp.header("Content-Type").orEmpty()
            val body = resp.body ?: return@use
            if (!ct.contains("text/event-stream", ignoreCase = true)) {
                val raw = body.string()
                onCompleteJson(json.decodeFromString<InquireResponseDto>(raw))
                return@use
            }

            val reader = body.charStream().buffered()
            while (true) {
                val line = reader.readLine() ?: break
                if (!line.startsWith("data:")) continue
                val dataStr = line.removePrefix("data:").trim()
                if (dataStr.isEmpty() || dataStr == "[DONE]") continue
                val obj = runCatching { json.parseToJsonElement(dataStr).jsonObject }.getOrNull() ?: continue

                val err = obj["error"]?.let { (it as? JsonPrimitive)?.content }
                if (!err.isNullOrBlank()) {
                    throw ApiException(502, "inquire_failed", err)
                }

                val stepObj = obj["agent_step"] as? JsonObject
                if (stepObj != null) {
                    val label = (stepObj["label"] as? JsonPrimitive)?.content.orEmpty()
                    val status = (stepObj["status"] as? JsonPrimitive)?.content.orEmpty()
                    val detail = (stepObj["detail"] as? JsonPrimitive)?.content
                    if (label.isNotBlank()) onAgentStep(label, status, detail)
                }

                val delta = (obj["delta"] as? JsonPrimitive)?.content
                if (!delta.isNullOrEmpty()) {
                    onDelta(delta)
                }

                val ended = (obj["end_of_stream"] as? JsonPrimitive)?.booleanOrNull == true
                if (ended) break
            }
        }
    }

    private fun buildInquirePayload(
        question: String,
        history: List<ChatMessageDto>,
        scope: String,
        mode: String,
        stream: Boolean,
        folderId: Long?,
        folderIds: List<Long>,
        tagIds: List<Long>,
        speakers: List<String>,
        dateFrom: String?,
        dateTo: String?,
    ): String {
        val resolvedFolders = (folderIds + listOfNotNull(folderId)).distinct()
        return buildJsonObject {
            put("question", question)
            put("scope", scope)
            put("mode", mode)
            put("stream", stream)
            put("history", buildJsonArray {
                history.forEach { m ->
                    add(buildJsonObject {
                        put("role", m.role)
                        put("content", m.content)
                    })
                }
            })
            if (resolvedFolders.isNotEmpty() || tagIds.isNotEmpty() || speakers.isNotEmpty() || !dateFrom.isNullOrBlank() || !dateTo.isNullOrBlank()) {
                put("filters", buildJsonObject {
                    if (resolvedFolders.isNotEmpty()) {
                        put("folder_ids", buildJsonArray { resolvedFolders.forEach { add(JsonPrimitive(it)) } })
                    }
                    if (tagIds.isNotEmpty()) {
                        put("tag_ids", buildJsonArray { tagIds.forEach { add(JsonPrimitive(it)) } })
                    }
                    if (speakers.isNotEmpty()) {
                        put("speakers", buildJsonArray { speakers.forEach { add(JsonPrimitive(it)) } })
                    }
                    dateFrom?.takeIf { it.isNotBlank() }?.let { put("date_from", it) }
                    dateTo?.takeIf { it.isNotBlank() }?.let { put("date_to", it) }
                })
            }
        }.toString()
    }

    suspend fun search(
        query: String,
        mode: String = "keyword",
        scope: String = "all",
        folderId: Long? = null,
        tagId: Long? = null,
    ): SearchResponseDto {
        val q = buildMap<String, String?> {
            put("q", query)
            put("mode", mode)
            put("scope", scope)
            put("folder_id", folderId?.toString())
            put("tag_id", tagId?.toString())
        }
        val (_, raw) = executeRaw("GET", "/search", query = q)
        return json.decodeFromString(raw)
    }

    // ---- Folders, Tags, Speakers -----------------------------------------------------------

    suspend fun listFolders(): List<FolderDto> {
        val (_, raw) = executeRaw("GET", "/folders")
        return decodeList(raw, "folders")
    }

    suspend fun createFolder(
        name: String,
        color: String?,
        parentId: Long? = null,
        customPrompt: String? = null,
        titlePrompt: String? = null,
        defaultLanguage: String? = null,
        defaultTranscriptionModel: String? = null,
        defaultHotwords: String? = null,
        defaultInitialPrompt: String? = null,
        defaultMinSpeakers: Int? = null,
        defaultMaxSpeakers: Int? = null,
        retentionDays: Int? = null,
        protectFromDeletion: Boolean = false,
    ): FolderDto {
        val body = buildOrganizerPayload(
            name = name,
            color = color,
            includeNulls = false,
            parentId = parentId,
            includeParent = true,
            customPrompt = customPrompt,
            titlePrompt = titlePrompt,
            defaultLanguage = defaultLanguage,
            defaultTranscriptionModel = defaultTranscriptionModel,
            defaultHotwords = defaultHotwords,
            defaultInitialPrompt = defaultInitialPrompt,
            defaultMinSpeakers = defaultMinSpeakers,
            defaultMaxSpeakers = defaultMaxSpeakers,
            retentionDays = retentionDays,
            protectFromDeletion = protectFromDeletion,
            includeProtectFlag = true,
        )
        val (_, raw) = executeRaw("POST", "/folders", jsonBody = body)
        return decodeEntity(raw, "folder")
    }

    suspend fun updateFolder(
        id: Long,
        name: String,
        color: String?,
        parentId: Long? = null,
        customPrompt: String? = null,
        titlePrompt: String? = null,
        defaultLanguage: String? = null,
        defaultTranscriptionModel: String? = null,
        defaultHotwords: String? = null,
        defaultInitialPrompt: String? = null,
        defaultMinSpeakers: Int? = null,
        defaultMaxSpeakers: Int? = null,
        retentionDays: Int? = null,
        protectFromDeletion: Boolean = false,
    ): FolderDto {
        val body = buildOrganizerPayload(
            name = name,
            color = color,
            includeNulls = true,
            parentId = parentId,
            includeParent = true,
            customPrompt = customPrompt,
            titlePrompt = titlePrompt,
            defaultLanguage = defaultLanguage,
            defaultTranscriptionModel = defaultTranscriptionModel,
            defaultHotwords = defaultHotwords,
            defaultInitialPrompt = defaultInitialPrompt,
            defaultMinSpeakers = defaultMinSpeakers,
            defaultMaxSpeakers = defaultMaxSpeakers,
            retentionDays = retentionDays,
            protectFromDeletion = protectFromDeletion,
            includeProtectFlag = true,
        )
        val (_, raw) = executeRaw("PATCH", "/folders/$id", jsonBody = body)
        return decodeEntity(raw, "folder")
    }

    suspend fun deleteFolder(id: Long) {
        executeRaw("DELETE", "/folders/$id")
    }

    suspend fun listTags(): List<TagDto> {
        val (_, raw) = executeRaw("GET", "/tags")
        return decodeList(raw, "tags")
    }

    suspend fun createTag(
        name: String,
        color: String?,
        customPrompt: String? = null,
        titlePrompt: String? = null,
        defaultLanguage: String? = null,
        defaultTranscriptionModel: String? = null,
        defaultHotwords: String? = null,
        defaultInitialPrompt: String? = null,
        defaultMinSpeakers: Int? = null,
        defaultMaxSpeakers: Int? = null,
        retentionDays: Int? = null,
        protectFromDeletion: Boolean = false,
        isAutoProcess: Boolean = false,
    ): TagDto {
        val body = buildOrganizerPayload(
            name = name,
            color = color,
            includeNulls = false,
            customPrompt = customPrompt,
            titlePrompt = titlePrompt,
            defaultLanguage = defaultLanguage,
            defaultTranscriptionModel = defaultTranscriptionModel,
            defaultHotwords = defaultHotwords,
            defaultInitialPrompt = defaultInitialPrompt,
            defaultMinSpeakers = defaultMinSpeakers,
            defaultMaxSpeakers = defaultMaxSpeakers,
            retentionDays = retentionDays,
            protectFromDeletion = protectFromDeletion,
            isAutoProcess = isAutoProcess,
        )
        val (_, raw) = executeRaw("POST", "/tags", jsonBody = body)
        return decodeEntity(raw, "tag")
    }

    suspend fun updateTag(
        id: Long,
        name: String,
        color: String?,
        customPrompt: String? = null,
        titlePrompt: String? = null,
        defaultLanguage: String? = null,
        defaultTranscriptionModel: String? = null,
        defaultHotwords: String? = null,
        defaultInitialPrompt: String? = null,
        defaultMinSpeakers: Int? = null,
        defaultMaxSpeakers: Int? = null,
        retentionDays: Int? = null,
        protectFromDeletion: Boolean = false,
        isAutoProcess: Boolean = false,
    ): TagDto {
        val body = buildOrganizerPayload(
            name = name,
            color = color,
            includeNulls = true,
            customPrompt = customPrompt,
            titlePrompt = titlePrompt,
            defaultLanguage = defaultLanguage,
            defaultTranscriptionModel = defaultTranscriptionModel,
            defaultHotwords = defaultHotwords,
            defaultInitialPrompt = defaultInitialPrompt,
            defaultMinSpeakers = defaultMinSpeakers,
            defaultMaxSpeakers = defaultMaxSpeakers,
            retentionDays = retentionDays,
            protectFromDeletion = protectFromDeletion,
            isAutoProcess = isAutoProcess,
        )
        val (_, raw) = executeRaw("PUT", "/tags/$id", jsonBody = body)
        return decodeEntity(raw, "tag")
    }

    suspend fun deleteTag(id: Long) {
        executeRaw("DELETE", "/tags/$id")
    }

    suspend fun setRecordingTags(recordingId: Long, tagIds: List<Long>) {
        val payload = buildJsonObject {
            put("tag_ids", buildJsonArray { tagIds.forEach { add(JsonPrimitive(it)) } })
        }
        executeRaw("PUT", "/recordings/$recordingId/tags", jsonBody = payload.toString())
    }

    suspend fun listSpeakers(): List<SpeakerDto> {
        val (_, raw) = executeRaw("GET", "/speakers")
        return decodeList(raw, "speakers")
    }

    suspend fun createSpeaker(name: String): SpeakerDto {
        val payload = buildJsonObject { put("name", name) }
        val (_, raw) = executeRaw("POST", "/speakers", jsonBody = payload.toString())
        return decodeEntity(raw, "speaker")
    }

    suspend fun updateSpeaker(id: Long, name: String): SpeakerDto {
        val payload = buildJsonObject { put("name", name) }
        val (_, raw) = executeRaw("PUT", "/speakers/$id", jsonBody = payload.toString())
        return decodeEntity(raw, "speaker")
    }

    suspend fun deleteSpeaker(id: Long) {
        executeRaw("DELETE", "/speakers/$id")
    }

    suspend fun mergeSpeakers(sourceId: Long, targetId: Long) {
        val payload = buildJsonObject {
            put("target_id", targetId)
            put("source_ids", buildJsonArray { add(JsonPrimitive(sourceId)) })
        }
        executeRaw("POST", "/speakers/merge", jsonBody = payload.toString())
    }

    suspend fun clearSpeakerEmbeddings(id: Long) {
        executeRaw("POST", "/speakers/$id/clear-embeddings")
    }

    suspend fun getSpeakerSuggestions(recordingId: Long): Map<String, List<VoiceSuggestionDto>> = runCatching {
        val (_, raw) = executeRaw("GET", "/recordings/$recordingId/speakers/suggestions")
        json.decodeFromString<SpeakerSuggestionsResponseDto>(raw).suggestions
    }.getOrDefault(emptyMap())

    suspend fun assignRecordingSpeakers(
        recordingId: Long,
        mapping: Map<String, String>,
        regenerateSummary: Boolean = false,
    ) {
        val payload = buildJsonObject {
            put("speaker_map", buildJsonObject {
                mapping.forEach { (k, v) -> put(k, v) }
            })
            if (regenerateSummary) {
                put("regenerate_summary", true)
            }
        }
        executeRaw("PUT", "/recordings/$recordingId/speakers/assign", jsonBody = payload.toString())
    }

    suspend fun autoIdentifySpeakers(recordingId: Long): Map<String, String> {
        val (_, raw) = executeRaw("POST", "/recordings/$recordingId/speakers/identify")
        return json.decodeFromString<SpeakerIdentifyResponseDto>(raw).speakerMap
    }

    // ---- Events, Shares, Attachments, Notifications, Queue, Settings, Webhooks -------------

    suspend fun getRecordingEvents(recordingId: Long): List<CalendarEventDto> {
        val (_, raw) = executeRaw("GET", "/recordings/$recordingId/events")
        return decodeList(raw, "events")
    }

    suspend fun listPublicShares(recordingId: Long): List<ShareLinkDto> {
        val (_, raw) = executeRaw("GET", "/recordings/$recordingId/shares")
        return decodeList(raw, "shares")
    }

    suspend fun createPublicShare(
        recordingId: Long,
        shareSummary: Boolean = true,
        shareNotes: Boolean = false,
        shareAttachments: Boolean = false,
        expiresInDays: Int? = null,
    ): ShareLinkDto {
        val payload = buildJsonObject {
            put("share_summary", shareSummary)
            put("share_notes", shareNotes)
            put("share_attachments", shareAttachments)
            expiresInDays?.let { put("expires_in_days", it) }
        }
        val (_, raw) = executeRaw("POST", "/recordings/$recordingId/share", jsonBody = payload.toString())
        return decodeEntity(raw, "share")
    }

    suspend fun revokePublicShare(shareId: Long) {
        executeRaw("DELETE", "/shares/$shareId")
    }

    suspend fun listInternalShares(recordingId: Long): List<InternalShareDto> = runCatching {
        val (_, raw) = executeRaw("GET", "/recordings/$recordingId/internal-shares")
        decodeList<InternalShareDto>(raw, "shares")
    }.getOrDefault(emptyList())

    suspend fun createInternalShare(recordingId: Long, usernameOrEmail: String, permission: String): InternalShareDto {
        val normalized = permission.trim().lowercase()
        val payload = buildJsonObject {
            put("identifier", usernameOrEmail)
            put("can_edit", normalized == "edit" || normalized == "reshare")
            put("can_reshare", normalized == "reshare")
        }
        val (_, raw) = executeRaw("POST", "/recordings/$recordingId/internal-shares", jsonBody = payload.toString())
        return decodeEntity(raw, "share")
    }

    suspend fun updateInternalShare(shareId: Long, canEdit: Boolean, canReshare: Boolean): InternalShareDto {
        val payload = buildJsonObject {
            put("can_edit", canEdit)
            put("can_reshare", canReshare)
        }
        val (_, raw) = executeRaw("PATCH", "/internal-shares/$shareId", jsonBody = payload.toString())
        return decodeEntity(raw, "share")
    }

    suspend fun revokeInternalShare(shareId: Long) {
        executeRaw("DELETE", "/internal-shares/$shareId")
    }

    suspend fun listAttachments(recordingId: Long): List<AttachmentDto> {
        val (_, raw) = executeRaw("GET", "/recordings/$recordingId/attachments")
        return decodeList(raw, "attachments")
    }

    suspend fun downloadAttachment(recordingId: Long, attachmentId: String, target: File) = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(attachmentDownloadUrl(recordingId, attachmentId))
        authHeaders().forEach { (k, v) -> request.header(k, v) }
        client.newCall(request.build()).execute().use { resp ->
            if (!resp.isSuccessful) throw ApiException(resp.code, null, "The file could not be downloaded (HTTP ${resp.code})")
            target.parentFile?.mkdirs()
            target.outputStream().use { out -> resp.body.byteStream().copyTo(out) }
        }
    }

    suspend fun uploadAttachment(recordingId: Long, file: File, mimeType: String): AttachmentDto =
        withContext(Dispatchers.IO) {
            val url = apiUrl("/recordings/$recordingId/attachments")
            val body = MultipartBody.Builder().setType(MultipartBody.FORM)
                .addFormDataPart("file", file.name, file.asRequestBody(mimeType.toMediaType()))
                .build()
            val reqBuilder = Request.Builder().url(url).post(body)
            val sentToken = tokenProvider()?.takeIf { it.isNotBlank() }
            sentToken?.let { reqBuilder.header("Authorization", "Bearer $it") }
            client.newCall(reqBuilder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val parsed = runCatching { json.decodeFromString<ApiErrorDto>(raw) }.getOrNull()
                    reportRejectedToken(resp.code, parsed?.code, sentToken)
                    throw ApiException(resp.code, parsed?.code, parsed?.error ?: "Attachment upload failed")
                }
                decodeEntity(raw, "attachment")
            }
        }

    suspend fun deleteAttachment(recordingId: Long, attachmentId: String) {
        executeRaw("DELETE", "/recordings/$recordingId/attachments/$attachmentId")
    }

    suspend fun listNotifications(): List<NotificationDto> = runCatching {
        val (_, raw) = executeRaw("GET", "/notifications")
        decodeList<NotificationDto>(raw, "notifications")
    }.getOrDefault(emptyList())

    suspend fun markNotificationsRead(ids: List<Long>? = null) {
        val payload = buildJsonObject {
            if (ids != null) put("ids", buildJsonArray { ids.forEach { add(JsonPrimitive(it)) } })
        }
        executeRaw("POST", "/notifications/read", jsonBody = payload.toString())
    }

    suspend fun dismissNotification(notificationId: Long) {
        executeRaw("DELETE", "/notifications/$notificationId")
    }

    suspend fun listJobs(): List<JobStatusDto> {
        val (_, raw) = executeRaw("GET", "/jobs")
        return decodeList(raw, "jobs")
    }

    suspend fun retryJob(jobId: Long) {
        executeRaw("POST", "/jobs/$jobId/retry")
    }

    suspend fun deleteJob(jobId: Long) {
        executeRaw("DELETE", "/jobs/$jobId")
    }

    suspend fun listTemplates(kind: String = "summary"): List<PromptTemplateDto> = runCatching {
        val (_, raw) = executeRaw("GET", "/templates", query = mapOf("kind" to kind))
        decodeList<PromptTemplateDto>(raw, "templates")
    }.getOrDefault(emptyList())

    suspend fun setAutoSummarization(enabled: Boolean) {
        val payload = buildJsonObject { put("enabled", enabled) }
        executeRaw("PUT", "/settings/auto-summarization", jsonBody = payload.toString())
    }

    suspend fun listWebhooks(): List<WebhookDto> = runCatching {
        val (_, raw) = executeRaw("GET", "/webhooks")
        decodeList<WebhookDto>(raw, "webhooks")
    }.getOrDefault(emptyList())

    suspend fun testWebhook(webhookId: Long) {
        executeRaw("POST", "/webhooks/$webhookId/test")
    }

    suspend fun createWebhook(name: String, url: String, events: List<String>, includeShared: Boolean = false, allowHttp: Boolean = false): WebhookDto {
        val payload = buildJsonObject {
            put("name", name)
            put("url", url)
            put("events", buildJsonArray { events.forEach { add(JsonPrimitive(it)) } })
            put("include_shared", includeShared)
            put("allow_http", allowHttp)
        }
        val (_, raw) = executeRaw("POST", "/webhooks", jsonBody = payload.toString())
        return decodeEntity(raw, "webhook")
    }

    suspend fun toggleWebhook(webhookId: Long, enabled: Boolean): WebhookDto {
        val payload = buildJsonObject { put("enabled", enabled) }
        val (_, raw) = executeRaw("PATCH", "/webhooks/$webhookId", jsonBody = payload.toString())
        return decodeEntity(raw, "webhook")
    }

    suspend fun rotateWebhookSecret(webhookId: Long): String? {
        val (_, raw) = executeRaw("POST", "/webhooks/$webhookId/rotate-secret")
        val obj = json.parseToJsonElement(raw).jsonObject
        return (obj["secret"] as? JsonPrimitive)?.content
    }

    suspend fun listWebhookDeliveries(webhookId: Long): List<WebhookDeliveryDto> = runCatching {
        val (_, raw) = executeRaw("GET", "/webhooks/$webhookId/deliveries")
        decodeList<WebhookDeliveryDto>(raw, "deliveries")
    }.getOrDefault(emptyList())

    suspend fun replayWebhookDelivery(webhookId: Long, deliveryId: Long) {
        executeRaw("POST", "/webhooks/$webhookId/deliveries/$deliveryId/replay")
    }

    suspend fun deleteWebhook(webhookId: Long) {
        executeRaw("DELETE", "/webhooks/$webhookId")
    }

    suspend fun searchUsers(query: String): List<UserSearchCandidateDto> = runCatching {
        if (query.trim().length < 2) return emptyList()
        val (_, raw) = executeRaw("GET", "/users/search", query = mapOf("q" to query.trim()))
        decodeList<UserSearchCandidateDto>(raw, "users")
    }.getOrDefault(emptyList())

    suspend fun getSharesOverview(): SharesOverviewDto? = runCatching {
        val (_, raw) = executeRaw("GET", "/shares/overview")
        json.decodeFromString<SharesOverviewDto>(raw)
    }.getOrNull()

    suspend fun deleteEvent(eventId: Long) {
        executeRaw("DELETE", "/events/$eventId")
    }

    suspend fun clearCompletedJobs() {
        executeRaw("POST", "/jobs/clear-completed")
    }

    suspend fun clearFailedJobs() {
        executeRaw("POST", "/jobs/clear-failed")
    }

    suspend fun createTemplate(kind: String, name: String, template: String, hotwords: String? = null, isDefault: Boolean = false) {
        val payload = buildJsonObject {
            put("name", name)
            put("template", template)
            hotwords?.takeIf { it.isNotBlank() }?.let { put("hotwords", it) }
            put("is_default", isDefault)
        }
        executeRaw("POST", "/templates", query = mapOf("kind" to kind), jsonBody = payload.toString())
    }

    suspend fun updateTemplate(id: Long, kind: String, name: String, template: String, hotwords: String? = null, isDefault: Boolean = false) {
        val payload = buildJsonObject {
            put("name", name)
            put("template", template)
            hotwords?.takeIf { it.isNotBlank() }?.let { put("hotwords", it) }
            put("is_default", isDefault)
        }
        executeRaw("PUT", "/templates/$id", query = mapOf("kind" to kind), jsonBody = payload.toString())
    }

    suspend fun deleteTemplate(id: Long, kind: String) {
        executeRaw("DELETE", "/templates/$id", query = mapOf("kind" to kind))
    }

    suspend fun listTokens(): List<TokenInfoDto> = runCatching {
        val (_, raw) = executeRaw("GET", "/tokens")
        decodeList<TokenInfoDto>(raw, "tokens")
    }.getOrDefault(emptyList())

    suspend fun createToken(name: String, expiresInDays: Int = 0, scopes: List<String>? = null): TokenExchangeResponseDto {
        val payload = buildJsonObject {
            put("name", name)
            put("expires_in_days", expiresInDays)
            if (!scopes.isNullOrEmpty()) {
                put("scopes", buildJsonArray { scopes.forEach { add(JsonPrimitive(it)) } })
            }
        }
        val (_, raw) = executeRaw("POST", "/tokens", jsonBody = payload.toString())
        return json.decodeFromString(raw)
    }

    /**
     * Creates a token with the scopes and the expiry of the token of this sign-in. The server
     * refuses a token with more access than the one that asks for it, so a full token without an
     * expiry is requested only when this sign-in has one.
     */
    suspend fun createTokenLikeCurrent(name: String): TokenExchangeResponseDto {
        val limits = tokenLimits(getCurrentToken(), Instant.now())
        return createToken(name, expiresInDays = limits.expiresInDays, scopes = limits.scopes)
    }

    suspend fun revokeToken(tokenId: Long) {
        executeRaw("DELETE", "/tokens/$tokenId")
    }

    suspend fun getAccountUsage(): AccountUsageDto? = runCatching {
        val (_, raw) = executeRaw("GET", "/account/usage")
        json.decodeFromString<AccountUsageDto>(raw)
    }.getOrNull()

    suspend fun updateCurrentUser(
        name: String? = null,
        jobTitle: String? = null,
        company: String? = null,
        summaryPrompt: String? = null,
        titlePrompt: String? = null,
        transcriptionLanguage: String? = null,
        outputLanguage: String? = null,
        autoSummarization: Boolean? = null,
        autoSpeakerLabelling: Boolean? = null,
        extractEvents: Boolean? = null,
        summaryIncludeNotes: Boolean? = null,
    ): UserProfileDto {
        val payload = buildJsonObject {
            name?.let { put("name", it) }
            jobTitle?.let { put("job_title", it) }
            company?.let { put("company", it) }
            summaryPrompt?.let { put("summary_prompt", it) }
            titlePrompt?.let { put("title_prompt", it) }
            transcriptionLanguage?.let { put("transcription_language", it) }
            outputLanguage?.let { put("output_language", it) }
            autoSummarization?.let { put("auto_summarization", it) }
            autoSpeakerLabelling?.let { put("auto_speaker_labelling", it) }
            extractEvents?.let { put("extract_events", it) }
            summaryIncludeNotes?.let { put("summary_include_notes", it) }
        }
        val (_, raw) = executeRaw("PATCH", "/users/me", jsonBody = payload.toString())
        return json.decodeFromString(raw)
    }
}

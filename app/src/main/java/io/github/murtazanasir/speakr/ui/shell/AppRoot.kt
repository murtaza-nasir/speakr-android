package io.github.murtazanasir.speakr.ui.shell

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.murtazanasir.speakr.data.api.SpeakrApi
import io.github.murtazanasir.speakr.AppGraph
import io.github.murtazanasir.speakr.BuildConfig
import io.github.murtazanasir.speakr.data.api.AccountUsageDto
import io.github.murtazanasir.speakr.data.api.ChatMessageDto
import io.github.murtazanasir.speakr.data.api.InternalShareDto
import io.github.murtazanasir.speakr.data.api.NotificationDto
import io.github.murtazanasir.speakr.data.api.PromptTemplateDto
import io.github.murtazanasir.speakr.data.api.SearchHitDto
import io.github.murtazanasir.speakr.data.api.ShareLinkDto
import io.github.murtazanasir.speakr.data.api.SharesOverviewDto
import io.github.murtazanasir.speakr.data.api.TokenInfoDto
import io.github.murtazanasir.speakr.data.api.TranscriptionConnectorDto
import io.github.murtazanasir.speakr.data.api.UserProfileDto
import io.github.murtazanasir.speakr.data.api.VoiceSuggestionDto
import io.github.murtazanasir.speakr.data.api.WebhookDeliveryDto
import io.github.murtazanasir.speakr.data.api.WebhookDto
import io.github.murtazanasir.speakr.data.auth.ServerProbeResult
import io.github.murtazanasir.speakr.data.prefs.UserPrefs
import io.github.murtazanasir.speakr.data.recorder.RecordingService
import io.github.murtazanasir.speakr.data.recorder.RecorderState
import io.github.murtazanasir.speakr.data.recorder.SyncAndUploadWorker
import io.github.murtazanasir.speakr.data.repo.jobKindLabel
import io.github.murtazanasir.speakr.ui.IncomingLaunch
import io.github.murtazanasir.speakr.ui.capture.CaptureOptions
import io.github.murtazanasir.speakr.ui.capture.LastUploadedBanner
import io.github.murtazanasir.speakr.ui.capture.PendingRecordedClip
import io.github.murtazanasir.speakr.ui.capture.RecordScreen
import io.github.murtazanasir.speakr.ui.inquire.AmbroseCitationStreamBuffer
import io.github.murtazanasir.speakr.ui.inquire.InquireScreen
import io.github.murtazanasir.speakr.ui.inquire.InquireTurn
import io.github.murtazanasir.speakr.ui.look.CollapsibleTwoPaneLayout
import io.github.murtazanasir.speakr.ui.look.EmptyStateView
import io.github.murtazanasir.speakr.ui.onboarding.OnboardingScreen
import io.github.murtazanasir.speakr.ui.organize.NotificationsSheet
import io.github.murtazanasir.speakr.ui.organize.OrganizeSubTab
import io.github.murtazanasir.speakr.ui.recordings.ExportTranscriptSheet
import io.github.murtazanasir.speakr.ui.recordings.FolderPickerSheet
import io.github.murtazanasir.speakr.ui.recordings.RecordingChatTurn
import io.github.murtazanasir.speakr.ui.recordings.RecordingDetailPane
import io.github.murtazanasir.speakr.ui.recordings.RecordingFilterState
import io.github.murtazanasir.speakr.ui.recordings.RecordingsListPane
import io.github.murtazanasir.speakr.ui.recordings.RegenerateSummarySheet
import io.github.murtazanasir.speakr.ui.recordings.RenameTitleDialog
import io.github.murtazanasir.speakr.ui.recordings.ReprocessTranscriptionSheet
import io.github.murtazanasir.speakr.ui.recordings.ShareRecordingSheet
import io.github.murtazanasir.speakr.ui.recordings.SpeakerIdentificationSheet
import io.github.murtazanasir.speakr.ui.recordings.TagPickerSheet
import io.github.murtazanasir.speakr.ui.recordings.TranslateTranscriptDialog
import io.github.murtazanasir.speakr.ui.settings.SettingsScreen
import io.github.murtazanasir.speakr.ui.settings.SettingsSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

internal const val SIGN_IN_ENDED_MESSAGE =
    "Your sign-in is no longer valid. Sign in again. Recordings that are waiting for upload are kept."

@Composable
fun AppRoot(
    graph: AppGraph,
    prefs: UserPrefs,
    incomingLaunch: IncomingLaunch?,
    onConsumeLaunch: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val session by graph.sessionStore.session.collectAsState()

    var probeResult by remember { mutableStateOf<ServerProbeResult?>(null) }
    var authBusy by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    // Handle SSO OAuth redirect callback (${applicationId}:/oauth2redirect?code=...)
    // Runs on graph.appScope so clearing incomingLaunch or folding/rotating never cancels token exchange.
    LaunchedEffect(incomingLaunch?.nonce) {
        val uri = incomingLaunch?.deepLink ?: return@LaunchedEffect
        if (uri.scheme == BuildConfig.APPLICATION_ID && uri.path == "/oauth2redirect") {
            onConsumeLaunch()
            graph.appScope.launch {
                authBusy = true
                authError = null
                try {
                    graph.nativeSso.completeCallback(uri)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    authError = e.message ?: "SSO sign-in failed"
                } finally {
                    authBusy = false
                }
            }
        }
    }

    // Without the time and the level, which change several times per second
    val recorderState by remember {
        RecordingService.state.map { it.withoutLevels() }.distinctUntilChanged()
    }.collectAsState(initial = RecordingService.state.value.withoutLevels())
    // Finished recordings are kept on disk and reviewed one after another
    val pendingClips by graph.pendingClips.clips.collectAsState()
    val clipInReview = pendingClips.firstOrNull { it.review }
    val pendingRecordedClip = remember(clipInReview) {
        clipInReview?.let { PendingRecordedClip(file = File(it.path), durationSec = it.durationSec) }
    }

    LaunchedEffect(session.needsNewSignIn) {
        if (session.needsNewSignIn) probeResult = graph.authManager.probeServer(session.serverUrl)
    }

    // A recording in progress or in review stays on the screen until it is saved or discarded.
    val hasOpenRecording = recorderState.isRecording || recorderState.completedFile != null || pendingRecordedClip != null
    if (!session.isSignedIn && !(session.needsNewSignIn && hasOpenRecording)) {
        OnboardingScreen(
            initialServer = session.serverUrl.ifBlank { BuildConfig.DEFAULT_SERVER },
            initialUsername = session.username,
            probeResult = probeResult,
            isBusy = authBusy,
            errorMessage = authError ?: if (session.needsNewSignIn) SIGN_IN_ENDED_MESSAGE else null,
            onProbeServer = { url ->
                scope.launch {
                    authBusy = true
                    authError = null
                    probeResult = graph.authManager.probeServer(url)
                    if (probeResult?.reachable == false) authError = probeResult?.error
                    authBusy = false
                }
            },
            onChangeServer = {
                probeResult = null
                authError = null
            },
            onSignInWithToken = { url, token ->
                scope.launch {
                    authBusy = true
                    authError = null
                    runCatching { graph.authManager.signInWithToken(url, token) }
                        .onFailure { authError = it.message ?: "Sign-in failed" }
                    authBusy = false
                }
            },
            onSignInWithPassword = { url, user, pass ->
                scope.launch {
                    authBusy = true
                    authError = null
                    runCatching { graph.authManager.signInWithPassword(url, user, pass) }
                        .onFailure { authError = it.message ?: "Sign-in failed" }
                    authBusy = false
                }
            },
            onSignInWithSso = { url, cfg ->
                scope.launch {
                    authBusy = true
                    authError = null
                    runCatching { graph.nativeSso.launchSso(url, cfg) }
                        .onFailure {
                            authError = it.message ?: "Unable to launch SSO"
                            authBusy = false
                        }
                    // Reset busy once Custom Tab returns or user cancels
                    authBusy = false
                }
            },
        )
        return
    }

    val layout = LocalAdaptiveLayout.current
    val loadedRecordings by graph.repository.recordings.collectAsState(initial = null)
    val recordings = loadedRecordings.orEmpty()
    val folders by graph.repository.folders.collectAsState(initial = emptyList())
    val tags by graph.repository.tags.collectAsState(initial = emptyList())
    val speakers by graph.repository.speakers.collectAsState(initial = emptyList())
    val localUploads by graph.repository.localUploads.collectAsState(initial = emptyList())
    val pendingOpCount by graph.repository.pendingOpCount.collectAsState(initial = 0)
    val capabilities by graph.repository.capabilities.collectAsState()
    val isSyncing by graph.repository.isSyncing.collectAsState()
    val playbackState by graph.audioPlayer.state.collectAsState()

    var selectedTab by rememberSaveable { mutableStateOf(SpeakrTab.RECORDINGS) }
    var selectedRecordingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var recordingsSidebarCollapsed by rememberSaveable { mutableStateOf(false) }
    var filterState by remember { mutableStateOf(RecordingFilterState()) }
    val recordingsListState = rememberLazyListState()
    var multiSelection by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var semanticHits by remember { mutableStateOf<List<SearchHitDto>>(emptyList()) }
    var isSearchingSemantic by remember { mutableStateOf(false) }
    var semanticSearchJob by remember { mutableStateOf<Job?>(null) }
    var isLoadingDetail by remember { mutableStateOf(false) }

    // Capture form state
    var captureTitle by rememberSaveable { mutableStateOf("") }
    var captureNotes by rememberSaveable { mutableStateOf("") }
    var captureFolderId by rememberSaveable { mutableStateOf<Long?>(prefs.defaultFolderId) }
    var captureTagIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var captureOptions by remember { mutableStateOf(CaptureOptions()) }
    var isUploadingClip by remember { mutableStateOf(false) }
    var lastUploadedBanner by remember { mutableStateOf<LastUploadedBanner?>(null) }
    var pendingVideoImportUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var initialPromptTemplates by remember { mutableStateOf<List<PromptTemplateDto>>(emptyList()) }

    // Per-recording chat & Ambrose Inquire state
    var recordingChatMap by remember { mutableStateOf<Map<Long, List<RecordingChatTurn>>>(emptyMap()) }
    var isRecChatBusy by remember { mutableStateOf(false) }
    var inquireTurns by remember { mutableStateOf<List<InquireTurn>>(emptyList()) }
    var isInquireBusy by remember { mutableStateOf(false) }
    var inquireStatusLabel by remember { mutableStateOf("Searching recordings...") }
    var inquireFolderId by rememberSaveable { mutableStateOf<Long?>(null) }
    var inquireTagIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var inquireSpeakers by remember { mutableStateOf<Set<String>>(emptySet()) }
    var inquireDateFrom by rememberSaveable { mutableStateOf("") }
    var inquireDateTo by rememberSaveable { mutableStateOf("") }

    // Auxiliary server data
    var notifications by remember { mutableStateOf<List<NotificationDto>>(emptyList()) }
    var connector by remember { mutableStateOf<TranscriptionConnectorDto?>(null) }
    val jobs by graph.jobTracker.jobs.collectAsState()
    val activeJobsByRec by graph.jobTracker.activeJobsByRecording.collectAsState()
    var webhooks by remember { mutableStateOf<List<WebhookDto>>(emptyList()) }
    var webhookDeliveries by remember { mutableStateOf<Map<Long, List<WebhookDeliveryDto>>>(emptyMap()) }
    var tokens by remember { mutableStateOf<List<TokenInfoDto>>(emptyList()) }
    var currentTokenId by remember { mutableStateOf<Long?>(null) }
    var lastCreatedToken by remember { mutableStateOf<String?>(null) }
    var sharesOverview by remember { mutableStateOf<SharesOverviewDto?>(null) }
    var userProfile by remember { mutableStateOf<UserProfileDto?>(null) }
    var accountUsage by remember { mutableStateOf<AccountUsageDto?>(null) }
    var selectedTemplateKind by rememberSaveable { mutableStateOf("summary") }
    var templates by remember { mutableStateOf<List<PromptTemplateDto>>(emptyList()) }

    // Active modal sheets
    val edit: (suspend () -> Unit) -> Unit = { change ->
        graph.appScope.launch {
            runCatching { change() }.onFailure { snackbar.showSnackbar(it.message ?: "The change was not saved") }
        }
    }

    var showNotificationsSheet by remember { mutableStateOf(false) }
    var settingsDeepLinkSection by remember { mutableStateOf<SettingsSection?>(null) }
    var settingsDeepLinkOrgTab by remember { mutableStateOf(OrganizeSubTab.FOLDERS) }
    var settingsDeepLinkNonce by remember { mutableStateOf(0) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showFolderSheet by remember { mutableStateOf(false) }
    var showTagSheet by remember { mutableStateOf(false) }
    var showBatchFolderSheet by remember { mutableStateOf(false) }
    var showBatchTagSheet by remember { mutableStateOf(false) }
    var showReprocessSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showSpeakerSheet by remember { mutableStateOf(false) }
    var speakerInitialLabel by remember { mutableStateOf<String?>(null) }
    var speakerVoiceSuggestions by remember { mutableStateOf<Map<String, List<VoiceSuggestionDto>>>(emptyMap()) }
    var speakerAiSuggestions by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var isRunningSpeakerAi by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }
    var showRegenerateSummary by remember { mutableStateOf(false) }
    var showTranslateDialog by remember { mutableStateOf(false) }
    var activePublicShares by remember { mutableStateOf<List<ShareLinkDto>>(emptyList()) }
    var activeInternalShares by remember { mutableStateOf<List<InternalShareDto>>(emptyList()) }

    val refreshCaptureServerData: () -> Unit = {
        scope.launch {
            runCatching { connector = graph.api.getTranscriptionConnector() }
            runCatching { initialPromptTemplates = graph.api.listTemplates("initial_prompt") }
        }
    }
    val refreshSettingsServerData: () -> Unit = {
        graph.jobTracker.refreshNow()
        refreshCaptureServerData()
        scope.launch {
            runCatching { userProfile = graph.api.getCurrentUser() }
            runCatching { accountUsage = graph.api.getAccountUsage() }
            runCatching { webhooks = graph.api.listWebhooks() }
            runCatching { tokens = graph.api.listTokens() }
            runCatching { currentTokenId = graph.api.getCurrentToken().id }
            runCatching { sharesOverview = graph.api.getSharesOverview() }
            runCatching { templates = graph.api.listTemplates(selectedTemplateKind) }
        }
    }

    // Initial sync on sign-in
    LaunchedEffect(session.serverUrl, session.token) {
        if (!session.isSignedIn) {
            snackbar.showSnackbar("Your sign-in has ended. Save or discard this recording, then sign in again.", duration = SnackbarDuration.Long)
            return@LaunchedEffect
        }
        runCatching { graph.repository.syncAll() }
        if (graph.repository.hasQueuedUploads()) SyncAndUploadWorker.enqueue(ctx, prefs.wifiOnlyUpload)
        refreshCaptureServerData()
    }

    // Feed live UI state into the application-scoped ProcessingJobTracker (recomposition-proof)
    LaunchedEffect(selectedRecordingId) {
        graph.jobTracker.setOpenRecordingId(selectedRecordingId)
    }
    LaunchedEffect(recordings) {
        graph.jobTracker.notifyRecordingStatuses(recordings)
    }

    // When a local upload completes, refresh recordings + start tracking server processing jobs
    var prevPendingUploads by remember { mutableStateOf(0) }
    LaunchedEffect(localUploads) {
        val pending = localUploads.count { it.status != "UPLOADED" }
        if (prevPendingUploads > pending) {
            runCatching { graph.repository.syncAll() }
            graph.jobTracker.refreshNow(alsoReloadOpenDetail = true)
        }
        prevPendingUploads = pending
    }

    // Refresh jobs & open recording whenever returning to the foreground
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, session.isSignedIn) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && session.isSignedIn) {
                graph.jobTracker.refreshNow(alsoReloadOpenDetail = true)
                scope.launch { runCatching { notifications = graph.api.listNotifications() } }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Surface completion & failure feedback (with one-tap Retry on failure)
    LaunchedEffect(Unit) {
        graph.repository.refusedEdits.collect {
            snackbar.showSnackbar("The server refused a change made offline. The recording is shown as it is on the server.", duration = SnackbarDuration.Long)
        }
    }
    LaunchedEffect(Unit) {
        graph.jobTracker.events.collect { event ->
            val kind = jobKindLabel(event.jobType)
            if (event.succeeded) {
                val msg = if (event.recordingId == selectedRecordingId || event.recordingTitle.isNullOrBlank()) {
                    "$kind ready"
                } else {
                    "$kind ready: ${event.recordingTitle}"
                }
                snackbar.showSnackbar(msg, duration = SnackbarDuration.Short)
            } else {
                val detailMsg = event.errorMessage?.takeIf { it.isNotBlank() }?.let { ": $it" }.orEmpty()
                val res = snackbar.showSnackbar(
                    message = "$kind failed$detailMsg",
                    actionLabel = if (event.jobId > 0) "Retry" else null,
                    duration = SnackbarDuration.Long,
                )
                if (res == SnackbarResult.ActionPerformed && event.jobId > 0) {
                    runCatching {
                        graph.api.retryJob(event.jobId)
                        graph.jobTracker.trackAction(event.recordingId, event.jobType, event.jobId)
                    }.onFailure { snackbar.showSnackbar(it.message ?: "Retry failed") }
                }
            }
        }
    }

    // Load detail whenever selectedRecordingId changes
    val selectedRecording = recordings.firstOrNull { it.id == selectedRecordingId }
    val selectedDetail by remember(selectedRecordingId) {
        selectedRecordingId?.let { graph.repository.observeDetail(it) }
            ?: kotlinx.coroutines.flow.flowOf(null)
    }.collectAsState(initial = null)

    LaunchedEffect(selectedRecordingId) {
        val id = selectedRecordingId ?: return@LaunchedEffect
        isLoadingDetail = true
        runCatching { graph.repository.loadRecordingDetail(id) }
        isLoadingDetail = false
    }

    // Hand off completed recording from foreground service into Review mode (non-suspending so
    // clearing completedFile never cancels an in-flight upload or state reset).
    LaunchedEffect(recorderState.completedFile) {
        if (recorderState.completedFile == null) return@LaunchedEffect
        lastUploadedBanner = null
        RecordingService.clearCompleted()
    }
    // A recording made with a widget is reviewed with the settings of that widget
    LaunchedEffect(clipInReview?.path) {
        val preset = clipInReview?.preset ?: return@LaunchedEffect
        captureFolderId = preset.folderId
        captureTagIds = preset.tagIds.toSet()
        captureOptions = captureOptions.copy(language = preset.language)
    }
    val hasDraft = captureTitle.isNotBlank() || captureNotes.isNotBlank()
    SideEffect { RecordingService.hasDraft = hasDraft }

    // Handle deep links & Android Share Target URIs (after sign-in)
    LaunchedEffect(incomingLaunch?.nonce) {
        val launch = incomingLaunch ?: return@LaunchedEffect
        if (launch.deepLink?.scheme == BuildConfig.APPLICATION_ID && launch.deepLink.path == "/oauth2redirect") {
            return@LaunchedEffect
        }
        onConsumeLaunch()
        graph.appScope.launch {
            launch.deepLink?.let { uri ->
                when (uri.host) {
                    "record" -> selectedTab = SpeakrTab.RECORD
                    "inquire" -> selectedTab = SpeakrTab.INQUIRE
                    "recording" -> {
                        val id = uri.lastPathSegment?.toLongOrNull()
                        if (id != null) {
                            selectedTab = SpeakrTab.RECORDINGS
                            selectedRecordingId = id
                        }
                    }
                }
            }
            if (launch.sharedUris.isNotEmpty()) {
                selectedTab = SpeakrTab.RECORD
                var unreadable = 0
                for (uri in launch.sharedUris) {
                    val copied = copyUriToLocalFile(ctx, uri)
                    if (copied == null) {
                        unreadable++
                    } else {
                        val mime = ctx.contentResolver.getType(uri) ?: "audio/mpeg"
                        graph.repository.queueLocalUpload(
                            file = copied,
                            mimeType = mime,
                            title = copied.nameWithoutExtension,
                            notes = "",
                            folderId = prefs.defaultFolderId,
                            tagIds = emptyList(),
                            durationSec = 0.0,
                        )
                    }
                }
                if (unreadable > 0) launch { snackbar.showSnackbar(unreadableFilesMessage(unreadable)) }
                if (unreadable < launch.sharedUris.size) {
                    SyncAndUploadWorker.enqueue(ctx, prefs.wifiOnlyUpload)
                    snackbar.showSnackbar("Shared audio queued for upload")
                    if (canUploadImmediately(ctx, prefs.wifiOnlyUpload)) {
                        runCatching { graph.repository.uploadPendingLocalRecordings() }
                    }
                }
            }
        }
    }

    // Permissions & file pickers
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            RecordingService.start(ctx, prefs.recordingQuality)
        } else {
            scope.launch { snackbar.showSnackbar("Microphone permission is required to record") }
        }
    }

    val queueImportedUris: (List<Uri>, Boolean) -> Unit = { uris, keepAudioOnlyForVideo ->
        val snapshotTitle = captureTitle.trim()
        val snapshotNotes = captureNotes.trim()
        val snapshotFolderId = captureFolderId
        val snapshotTagIds = captureTagIds.toList()
        val snapshotOptions = captureOptions
        captureTitle = ""
        captureNotes = ""
        lastUploadedBanner = null
        graph.appScope.launch {
            isUploadingClip = true
            val queuedKeys = mutableListOf<String>()
            for (uri in uris) {
                val file = copyUriToLocalFile(ctx, uri)
                if (file != null) {
                    val mime = ctx.contentResolver.getType(uri) ?: "audio/mpeg"
                    val isVideo = isVideoMediaUri(ctx, uri, mime)
                    val entity = graph.repository.queueLocalUpload(
                        file = file,
                        mimeType = mime,
                        title = if (uris.size == 1 && snapshotTitle.isNotBlank()) snapshotTitle else file.nameWithoutExtension,
                        notes = snapshotNotes,
                        folderId = snapshotFolderId,
                        tagIds = snapshotTagIds,
                        durationSec = 0.0,
                        keepAudioOnly = isVideo && keepAudioOnlyForVideo,
                        language = snapshotOptions.language,
                        transcriptionModel = snapshotOptions.transcriptionModel,
                        minSpeakers = snapshotOptions.minSpeakers.toIntOrNull(),
                        maxSpeakers = snapshotOptions.maxSpeakers.toIntOrNull(),
                        hotwords = snapshotOptions.hotwords,
                        initialPrompt = snapshotOptions.initialPrompt,
                    )
                    queuedKeys.add(entity.idempotencyKey)
                }
            }
            val unreadable = uris.size - queuedKeys.size
            if (unreadable > 0) launch { snackbar.showSnackbar(unreadableFilesMessage(unreadable)) }
            if (queuedKeys.isNotEmpty()) {
                if (canUploadImmediately(ctx, prefs.wifiOnlyUpload)) {
                    val uploaded = queuedKeys.mapNotNull { key ->
                        graph.repository.uploadLocalUpload(key).getOrNull()
                    }
                    isUploadingClip = false
                    if (uploaded.size == queuedKeys.size) {
                        graph.jobTracker.refreshNow()
                        val first = uploaded.first()
                        lastUploadedBanner = LastUploadedBanner(
                            recordingId = first.id,
                            title = if (uploaded.size == 1) first.title else "${uploaded.size} recordings",
                            hadNotes = snapshotNotes.isNotBlank(),
                        )
                        val res = snackbar.showSnackbar(
                            message = if (uploaded.size == 1) "Uploaded \"${first.title}\"" else "Uploaded ${uploaded.size} files",
                            actionLabel = if (uploaded.size == 1) "Open" else null,
                            duration = SnackbarDuration.Short,
                        )
                        if (res == SnackbarResult.ActionPerformed && uploaded.size == 1) {
                            selectedTab = SpeakrTab.RECORDINGS
                            selectedRecordingId = first.id
                        }
                    } else {
                        SyncAndUploadWorker.enqueue(ctx, prefs.wifiOnlyUpload)
                        val remaining = queuedKeys.size - uploaded.size
                        snackbar.showSnackbar("$remaining file${if (remaining == 1) "" else "s"} saved to offline queue")
                    }
                } else {
                    isUploadingClip = false
                    SyncAndUploadWorker.enqueue(ctx, prefs.wifiOnlyUpload)
                    snackbar.showSnackbar(
                        if (prefs.wifiOnlyUpload) "Waiting for Wi-Fi — saved to offline queue"
                        else "Offline — saved to upload queue until connected",
                    )
                }
            } else {
                isUploadingClip = false
                // Nothing was added, so the typed title and notes are put back.
                if (captureTitle.isBlank()) captureTitle = snapshotTitle
                if (captureNotes.isBlank()) captureNotes = snapshotNotes
            }
        }
    }

    val audioImportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            val hasVideo = uris.any { uri ->
                val mime = ctx.contentResolver.getType(uri)
                isVideoMediaUri(ctx, uri, mime)
            }
            if (hasVideo) {
                pendingVideoImportUris = uris
            } else {
                queueImportedUris(uris, false)
            }
        }
    }

    val attachmentPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val recId = selectedRecordingId ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            scope.launch {
                val file = copyUriToLocalFile(ctx, uri)
                if (file == null) {
                    snackbar.showSnackbar(unreadableFilesMessage(1))
                    return@launch
                }
                val mime = ctx.contentResolver.getType(uri) ?: "application/octet-stream"
                runCatching {
                    graph.api.uploadAttachment(recId, file, mime)
                    graph.repository.loadRecordingDetail(recId)
                    snackbar.showSnackbar("Attachment uploaded")
                }.onFailure {
                    snackbar.showSnackbar(it.message ?: "Attachment upload failed")
                }
            }
        }
    }

    // Back button exits recording detail and stops active playback on compact phones
    val closeCompactDetail: () -> Unit = {
        graph.audioPlayer.stop()
        selectedRecordingId = null
    }
    BackHandler(enabled = !layout.showTwoPaneListDetail && selectedTab == SpeakrTab.RECORDINGS && selectedRecordingId != null) {
        closeCompactDetail()
    }
    BackHandler(enabled = layout.showTwoPaneListDetail && selectedTab == SpeakrTab.RECORDINGS && recordingsSidebarCollapsed) {
        recordingsSidebarCollapsed = false
    }

    val recordingTitlesById = remember(recordings) {
        recordings.associate { it.id to it.title }
    }

    val copyToClipboard: (String) -> Unit = { text ->
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Speakr", text))
        scope.launch { snackbar.showSnackbar("Copied to clipboard") }
    }

    val shareTextIntent: (String, String) -> Unit = { subject, text ->
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching { ctx.startActivity(Intent.createChooser(intent, "Share via")) }
    }

    val openRecordingAt: (Long, Double?) -> Unit = { id, seekSec ->
        selectedTab = SpeakrTab.RECORDINGS
        selectedRecordingId = id
        val targetRec = recordings.firstOrNull { it.id == id }
        if (seekSec != null && targetRec?.audioDeleted != true) {
            val recTitle = targetRec?.title ?: "Recording #$id"
            graph.audioPlayer.loadAndPlay(
                recordingId = id,
                title = recTitle,
                streamUrl = graph.api.audioStreamUrl(id),
                headers = graph.api.authHeaders(),
                initialPositionSec = seekSec,
            )
        }
    }

    // When folding from two-pane (unfolded) to single-pane (cover screen) while on another tab,
    // clear any background recording selection so tapping Recordings shows the list + bottom nav bar.
    var prevTwoPane by remember { mutableStateOf(layout.showTwoPaneListDetail) }
    LaunchedEffect(layout.showTwoPaneListDetail) {
        if (prevTwoPane && !layout.showTwoPaneListDetail && selectedTab != SpeakrTab.RECORDINGS) {
            selectedRecordingId = null
        }
        prevTwoPane = layout.showTwoPaneListDetail
    }

    val showCompactDetail = !layout.showTwoPaneListDetail && selectedTab == SpeakrTab.RECORDINGS && selectedRecording != null

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(bottom = innerPadding.calculateBottomPadding() * 0f)) {
            AdaptiveShell(
                selectedTab = selectedTab,
                onSelectTab = { tab ->
                    // In compact single-pane mode (phone / folded cover), tapping Recordings always
                    // returns to the Recordings list so the bottom navigation bar stays accessible.
                    // Tapping Recordings while already on the list smoothly scrolls back to top.
                    if (tab == SpeakrTab.RECORDINGS && selectedTab == SpeakrTab.RECORDINGS) {
                        if (!layout.showTwoPaneListDetail && selectedRecordingId != null) {
                            selectedRecordingId = null
                        } else if (recordingsListState.firstVisibleItemIndex > 0 || recordingsListState.firstVisibleItemScrollOffset > 0) {
                            scope.launch { recordingsListState.animateScrollToItem(0) }
                        }
                    } else if (!layout.showTwoPaneListDetail && tab == SpeakrTab.RECORDINGS) {
                        selectedRecordingId = null
                    }
                    selectedTab = tab
                    if (tab == SpeakrTab.SETTINGS) {
                        refreshSettingsServerData()
                    }
                },
                recorderState = recorderState,
                playbackState = playbackState,
                positionMsFlow = graph.audioPlayer.positionMs,
                pendingUploadCount = localUploads.count { it.status != "UPLOADED" },
                onToggleMiniPlayPause = { graph.audioPlayer.togglePlayPause() },
                onCloseMiniPlayer = { graph.audioPlayer.stop() },
                onOpenPlayingRecording = { id -> openRecordingAt(id, null) },
                showBottomBar = !showCompactDetail,
                showMiniPlayer = playbackState.recordingId != null &&
                    !(selectedTab == SpeakrTab.RECORDINGS && selectedRecordingId == playbackState.recordingId),
            ) {
                when (selectedTab) {
                    SpeakrTab.RECORDINGS -> {
                        val listPane: @Composable (Modifier) -> Unit = { mod ->
                            RecordingsListPane(
                                recordings = recordings,
                                isLoading = loadedRecordings == null,
                                localUploads = localUploads,
                                folders = folders,
                                tags = tags,
                                speakers = speakers,
                                activeJobsByRecordingId = activeJobsByRec,
                                filter = filterState,
                                semanticHits = semanticHits,
                                semanticEnabled = capabilities.semanticSearchEnabled,
                                isSearchingSemantic = isSearchingSemantic,
                                selectedRecordingId = selectedRecordingId,
                                multiSelection = multiSelection,
                                isSyncing = isSyncing,
                                pendingOpCount = pendingOpCount,
                                unreadNotificationCount = notifications.count { !it.isRead },
                                onFilterChange = { nextFilter ->
                                    val criteriaChanged = nextFilter.copy(query = "", semanticSearch = false) !=
                                        filterState.copy(query = "", semanticSearch = false)
                                    filterState = nextFilter
                                    if (criteriaChanged) {
                                        scope.launch { recordingsListState.scrollToItem(0) }
                                    }
                                    if (!nextFilter.semanticSearch || nextFilter.query.trim().length < 3) {
                                        semanticSearchJob?.cancel()
                                        isSearchingSemantic = false
                                        semanticHits = emptyList()
                                    }
                                },
                                onRunSemanticSearch = { q ->
                                    semanticSearchJob?.cancel()
                                    val trimmed = q.trim()
                                    if (trimmed.length < 3) {
                                        isSearchingSemantic = false
                                        semanticHits = emptyList()
                                    } else {
                                        isSearchingSemantic = true
                                        semanticSearchJob = scope.launch {
                                            delay(350)
                                            runCatching {
                                                graph.api.search(
                                                    query = trimmed,
                                                    mode = "semantic",
                                                    folderId = filterState.folderId,
                                                    tagId = filterState.tagId,
                                                ).allHits
                                            }.onSuccess { hits ->
                                                semanticHits = hits
                                            }.onFailure { err ->
                                                if (err !is kotlinx.coroutines.CancellationException) {
                                                    snackbar.showSnackbar(err.message ?: "Semantic search failed")
                                                }
                                            }
                                            isSearchingSemantic = false
                                        }
                                    }
                                },
                                onSelectRecording = { id, seekSec -> openRecordingAt(id, seekSec) },
                                onToggleMultiSelect = { id ->
                                    multiSelection = if (id in multiSelection) multiSelection - id else multiSelection + id
                                },
                                onClearMultiSelect = { multiSelection = emptySet() },
                                onToggleStar = { id -> edit { graph.repository.toggleStar(id) } },
                                onToggleInbox = { id ->
                                    scope.launch {
                                        val wasInbox = recordings.firstOrNull { it.id == id }?.isInbox == true
                                        runCatching {
                                            graph.repository.toggleInbox(id)
                                            snackbar.showSnackbar(if (wasInbox) "Marked as read" else "Moved to inbox")
                                        }
                                    }
                                },
                                onBatchToggleInbox = { ids ->
                                    scope.launch {
                                        val selected = recordings.filter { it.id in ids }
                                        val nextInbox = !selected.any { it.isInbox }
                                        runCatching {
                                            graph.api.batchUpdateRecordings(ids.toList(), isInbox = nextInbox)
                                            multiSelection = emptySet()
                                            graph.repository.syncAll()
                                            snackbar.showSnackbar(
                                                if (nextInbox) "Moved ${ids.size} recording(s) to inbox"
                                                else "Marked ${ids.size} recording(s) as read",
                                            )
                                        }.onFailure { snackbar.showSnackbar(it.message ?: "Inbox update failed") }
                                    }
                                },
                                onBatchArchive = { ids ->
                                    scope.launch {
                                        val selected = recordings.filter { it.id in ids }
                                        val shouldArchive = selected.any { !it.isArchived }
                                        runCatching {
                                            graph.api.batchUpdateRecordings(ids.toList(), isArchived = shouldArchive)
                                            multiSelection = emptySet()
                                            graph.repository.syncAll()
                                            snackbar.showSnackbar(
                                                if (shouldArchive) "Archived ${ids.size} recording(s)"
                                                else "Unarchived ${ids.size} recording(s)",
                                            )
                                        }.onFailure { snackbar.showSnackbar(it.message ?: "Archive update failed") }
                                    }
                                },
                                onBatchDelete = { ids ->
                                    scope.launch {
                                        runCatching {
                                            graph.api.batchDeleteRecordings(ids.toList())
                                            multiSelection = emptySet()
                                            if (selectedRecordingId in ids) selectedRecordingId = null
                                            graph.repository.syncAll(fullRefresh = true)
                                            snackbar.showSnackbar("Deleted ${ids.size} recording(s)")
                                        }
                                    }
                                },
                                onBatchTranscribe = { ids ->
                                    scope.launch {
                                        runCatching {
                                            graph.api.batchTranscribeRecordings(ids.toList())
                                            multiSelection = emptySet()
                                            graph.jobTracker.trackBatch(ids, "reprocess_transcription")
                                            snackbar.showSnackbar("Queued ${ids.size} recording(s) for transcription")
                                        }.onFailure { snackbar.showSnackbar(it.message ?: "Batch transcribe failed") }
                                    }
                                },
                                onBatchMoveFolder = { showBatchFolderSheet = true },
                                onBatchEditTags = { showBatchTagSheet = true },
                                onBatchMerge = { ids ->
                                    scope.launch {
                                        runCatching {
                                            graph.api.mergeRecordings(ids.toList())
                                            multiSelection = emptySet()
                                            graph.jobTracker.trackAction(null, "merge")
                                            graph.repository.syncAll()
                                            snackbar.showSnackbar("Merge queued for ${ids.size} recordings")
                                        }.onFailure { snackbar.showSnackbar(it.message ?: "Merge failed") }
                                    }
                                },
                                onOpenNotifications = {
                                    showNotificationsSheet = true
                                    scope.launch { runCatching { notifications = graph.api.listNotifications() } }
                                },
                                onManageFolders = {
                                    settingsDeepLinkSection = SettingsSection.ORGANIZE
                                    settingsDeepLinkOrgTab = OrganizeSubTab.FOLDERS
                                    settingsDeepLinkNonce++
                                    selectedTab = SpeakrTab.SETTINGS
                                },
                                onManageTags = {
                                    settingsDeepLinkSection = SettingsSection.ORGANIZE
                                    settingsDeepLinkOrgTab = OrganizeSubTab.TAGS
                                    settingsDeepLinkNonce++
                                    selectedTab = SpeakrTab.SETTINGS
                                },
                                onRefresh = {
                                    scope.launch { runCatching { graph.repository.syncAll() } }
                                    graph.jobTracker.refreshNow(alsoReloadOpenDetail = true)
                                },
                                onRetryUploads = {
                                    SyncAndUploadWorker.enqueue(ctx, false)
                                    scope.launch { runCatching { graph.repository.uploadPendingLocalRecordings() } }
                                },
                                onStartRecord = { selectedTab = SpeakrTab.RECORD },
                                listState = recordingsListState,
                                modifier = mod,
                            )
                        }

                        val detailPane: @Composable (Modifier, Boolean) -> Unit = { mod, showBack ->
                            val rec = selectedRecording
                            if (rec == null) {
                                EmptyStateView(
                                    icon = Icons.Outlined.GraphicEq,
                                    title = "Select a recording",
                                    subtitle = "Pick a recording from the list to listen, read its summary and transcript, or ask Ambrose.",
                                    modifier = mod.fillMaxSize(),
                                )
                            } else {
                                key(rec.id) {
                                RecordingDetailPane(
                                    recording = rec,
                                    detail = selectedDetail?.takeIf { it.recordingId == rec.id },
                                    isLoadingDetail = isLoadingDetail,
                                    activeJob = activeJobsByRec[rec.id],
                                    onCancelActiveJob = { jobId ->
                                        scope.launch {
                                            runCatching {
                                                graph.api.deleteJob(jobId)
                                                graph.jobTracker.refreshNow(alsoReloadOpenDetail = true)
                                                snackbar.showSnackbar("Cancellation requested")
                                            }.onFailure { snackbar.showSnackbar(it.message ?: "Cancel failed") }
                                        }
                                    },
                                    playbackState = playbackState,
                                    positionMsFlow = graph.audioPlayer.positionMs,
                                    chatTurns = recordingChatMap[rec.id].orEmpty(),
                                    isChatBusy = isRecChatBusy,
                                    showBackButton = showBack,
                                    isSidebarOpen = !recordingsSidebarCollapsed,
                                    onToggleSidebar = if (layout.showTwoPaneListDetail) {
                                        { recordingsSidebarCollapsed = !recordingsSidebarCollapsed }
                                    } else {
                                        null
                                    },
                                    onBack = closeCompactDetail,
                                    onPlayOrSeek = { seekSec ->
                                        if (!rec.audioDeleted) {
                                            graph.audioPlayer.loadAndPlay(
                                                recordingId = rec.id,
                                                title = rec.title,
                                                streamUrl = graph.api.audioStreamUrl(rec.id),
                                                headers = graph.api.authHeaders(),
                                                initialPositionSec = seekSec,
                                            )
                                        }
                                    },
                                    onTogglePlayPause = { graph.audioPlayer.togglePlayPause() },
                                    onSeekFraction = { graph.audioPlayer.seekToFraction(it) },
                                    onSkipSec = { graph.audioPlayer.skipBySec(it) },
                                    onSelectSpeed = { spd ->
                                        graph.audioPlayer.setSpeed(spd)
                                        scope.launch { graph.prefs.setPlaybackSpeed(spd) }
                                    },
                                    onAttachVideoSurface = { surface ->
                                        graph.audioPlayer.attachVideoSurface(rec.id, surface)
                                    },
                                    onDetachVideoSurface = { surface ->
                                        graph.audioPlayer.detachVideoSurface(surface)
                                    },
                                    onToggleStar = { edit { graph.repository.toggleStar(rec.id) } },
                                    onToggleInbox = {
                                        scope.launch {
                                            val wasInbox = rec.isInbox
                                            runCatching {
                                                graph.repository.toggleInbox(rec.id)
                                                snackbar.showSnackbar(if (wasInbox) "Marked as read" else "Moved to inbox")
                                            }
                                        }
                                    },
                                    onToggleArchive = {
                                        scope.launch {
                                            val wasArchived = rec.isArchived
                                            runCatching {
                                                graph.repository.toggleArchive(rec.id)
                                                snackbar.showSnackbar(if (wasArchived) "Moved out of archive" else "Recording archived")
                                            }
                                        }
                                    },
                                    onOpenShare = {
                                        showShareSheet = true
                                        scope.launch {
                                            activePublicShares = runCatching { graph.api.listPublicShares(rec.id) }.getOrDefault(emptyList())
                                            activeInternalShares = runCatching { graph.api.listInternalShares(rec.id) }.getOrDefault(emptyList())
                                        }
                                    },
                                    onOpenRename = { showRenameDialog = true },
                                    onOpenFolders = { showFolderSheet = true },
                                    onOpenTags = { showTagSheet = true },
                                    onOpenSpeakers = { focusSpeaker ->
                                        speakerInitialLabel = focusSpeaker
                                        speakerAiSuggestions = emptyMap()
                                        showSpeakerSheet = true
                                        scope.launch {
                                            speakerVoiceSuggestions = graph.api.getSpeakerSuggestions(rec.id)
                                        }
                                    },
                                    onOpenTranslate = { showTranslateDialog = true },
                                    onOpenRegenerateSummary = { showRegenerateSummary = true },
                                    onRegenerateTitle = {
                                        scope.launch {
                                            runCatching {
                                                graph.api.regenerateTitle(rec.id)
                                                graph.repository.loadRecordingDetail(rec.id)
                                                graph.repository.syncAll()
                                                snackbar.showSnackbar("Title regenerated")
                                            }.onFailure { snackbar.showSnackbar(it.message ?: "Failed") }
                                        }
                                    },
                                    onRetranscribe = { showReprocessSheet = true },
                                    onAutoIdentifySpeakers = {
                                        speakerInitialLabel = null
                                        speakerAiSuggestions = emptyMap()
                                        showSpeakerSheet = true
                                        scope.launch {
                                            isRunningSpeakerAi = true
                                            speakerVoiceSuggestions = graph.api.getSpeakerSuggestions(rec.id)
                                            runCatching { graph.api.autoIdentifySpeakers(rec.id) }
                                                .onSuccess { map ->
                                                    speakerAiSuggestions = map
                                                    if (map.isEmpty()) snackbar.showSnackbar("AI could not infer any speaker names")
                                                }
                                                .onFailure { snackbar.showSnackbar(it.message ?: "Auto-ID failed") }
                                            isRunningSpeakerAi = false
                                        }
                                    },
                                    onDeleteAudioOnly = {
                                        scope.launch {
                                            runCatching {
                                                graph.api.deleteRecordingAudio(rec.id)
                                                graph.repository.syncAll()
                                                snackbar.showSnackbar("Audio removed, transcript kept")
                                            }.onFailure { snackbar.showSnackbar(it.message ?: "Failed") }
                                        }
                                    },
                                    onDeleteRecording = {
                                        scope.launch {
                                            graph.audioPlayer.stop()
                                            selectedRecordingId = null
                                            runCatching { graph.repository.deleteRecording(rec.id) }
                                                .onSuccess { snackbar.showSnackbar("Recording deleted") }
                                                .onFailure { snackbar.showSnackbar(it.message ?: "The recording was not deleted") }
                                        }
                                    },
                                    onSaveSummary = { text ->
                                        scope.launch {
                                            runCatching {
                                                graph.repository.saveSummary(rec.id, text)
                                                snackbar.showSnackbar("Summary saved")
                                            }.onFailure { snackbar.showSnackbar(it.message ?: "The change was not saved") }
                                        }
                                    },
                                    onSaveNotes = { text ->
                                        // Also called when the screen is left, when its own scope has ended
                                        graph.appScope.launch {
                                            runCatching {
                                                graph.repository.saveNotes(rec.id, text)
                                                snackbar.showSnackbar("Notes saved")
                                            }.onFailure { snackbar.showSnackbar(it.message ?: "The change was not saved") }
                                        }
                                    },
                                    onSaveTranscriptSegments = { segs ->
                                        scope.launch {
                                            runCatching {
                                                graph.api.updateTranscriptSegments(rec.id, segs)
                                                graph.repository.loadRecordingDetail(rec.id)
                                                snackbar.showSnackbar("Transcript updated")
                                            }.onFailure { snackbar.showSnackbar(it.message ?: "Transcript update failed") }
                                        }
                                    },
                                    onSendChat = { msg ->
                                        val prev = recordingChatMap[rec.id].orEmpty()
                                        val withUser = prev + RecordingChatTurn(ChatMessageDto("user", msg))
                                        recordingChatMap = recordingChatMap + (rec.id to withUser)
                                        scope.launch {
                                            isRecChatBusy = true
                                            runCatching {
                                                val res = graph.api.chatAboutRecording(rec.id, msg, prev.map { it.message })
                                                val reply = RecordingChatTurn(ChatMessageDto("assistant", res.text), res.allCitations)
                                                recordingChatMap = recordingChatMap + (rec.id to (withUser + reply))
                                            }.onFailure {
                                                snackbar.showSnackbar(it.message ?: "Chat request failed")
                                            }
                                            isRecChatBusy = false
                                        }
                                    },
                                    onOpenCitationRecording = { targetId, sec -> openRecordingAt(targetId, sec) },
                                    recordingTitlesById = recordingTitlesById,
                                    onAddAttachment = { attachmentPicker.launch(arrayOf("*/*")) },
                                    onDeleteAttachment = { attId ->
                                        scope.launch {
                                            runCatching {
                                                graph.api.deleteAttachment(rec.id, attId)
                                                graph.repository.loadRecordingDetail(rec.id)
                                                snackbar.showSnackbar("Attachment deleted")
                                            }
                                        }
                                    },
                                    onOpenAttachment = { attId, name ->
                                        scope.launch {
                                            runCatching { openAttachment(ctx, graph.api, rec.id, attId, name) }
                                                .onFailure { snackbar.showSnackbar(attachmentErrorMessage(it)) }
                                        }
                                    },
                                    onOpenExportTranscript = { showExportSheet = true },
                                    onDeleteEvent = { evId ->
                                        scope.launch {
                                            runCatching {
                                                graph.api.deleteEvent(evId)
                                                graph.repository.loadRecordingDetail(rec.id)
                                                snackbar.showSnackbar("Event deleted")
                                            }.onFailure { snackbar.showSnackbar(it.message ?: "Failed") }
                                        }
                                    },
                                    onUpdateMetadata = { mDate, parts ->
                                        scope.launch {
                                            runCatching {
                                                graph.api.updateRecording(
                                                    id = rec.id,
                                                    meetingDate = mDate,
                                                    participants = parts,
                                                )
                                                graph.repository.syncAll()
                                                snackbar.showSnackbar("Recording metadata saved")
                                            }.onFailure { snackbar.showSnackbar(it.message ?: "Failed") }
                                        }
                                    },
                                    onResetStatus = {
                                        scope.launch {
                                            runCatching {
                                                graph.api.resetRecordingStatus(rec.id)
                                                graph.repository.loadRecordingDetail(rec.id)
                                                graph.repository.syncAll()
                                                graph.jobTracker.refreshNow()
                                                snackbar.showSnackbar("Recording status reset")
                                            }.onFailure { snackbar.showSnackbar(it.message ?: "Failed") }
                                        }
                                    },
                                    onCopyText = copyToClipboard,
                                    modifier = mod,
                                )
                                }
                            }
                        }

                        if (layout.showTwoPaneListDetail) {
                            val showListSidebar = !recordingsSidebarCollapsed || selectedRecording == null
                            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                val sidebarW = (maxWidth * layout.listPaneWeight).coerceIn(280.dp, 420.dp)
                                CollapsibleTwoPaneLayout(
                                    sidebarVisible = showListSidebar,
                                    sidebarWidth = sidebarW,
                                    sidebar = { listPane(Modifier.fillMaxSize()) },
                                    detail = { detailPane(Modifier.fillMaxSize(), false) },
                                )
                            }
                        } else if (selectedRecording != null) {
                            detailPane(Modifier.fillMaxSize(), true)
                        } else {
                            listPane(Modifier.fillMaxSize())
                        }
                    }

                    SpeakrTab.RECORD -> {
                        val live by RecordingService.state.collectAsState()
                        val liveRecorderState = if (prefs.silenceWarningEnabled) live else live.copy(silenceWarning = false)
                        val view = LocalView.current
                        DisposableEffect(live.isRecording && prefs.keepScreenOnRecording) {
                            view.keepScreenOn = live.isRecording && prefs.keepScreenOnRecording
                            onDispose { view.keepScreenOn = false }
                        }
                        RecordScreen(
                            recorderState = liveRecorderState,
                            folders = folders,
                            tags = tags,
                            localUploads = localUploads,
                            connector = connector,
                            initialPromptTemplates = initialPromptTemplates,
                            title = captureTitle,
                            notes = captureNotes,
                            selectedFolderId = captureFolderId,
                            selectedTagIds = captureTagIds,
                            captureOptions = captureOptions,
                            pendingClip = pendingRecordedClip,
                            isUploadingNow = isUploadingClip,
                            lastUploaded = lastUploadedBanner,
                            onTitleChange = { captureTitle = it },
                            onNotesChange = { captureNotes = it },
                            onSelectFolder = { captureFolderId = it },
                            onToggleTag = { id ->
                                captureTagIds = if (id in captureTagIds) captureTagIds - id else captureTagIds + id
                            },
                            onCaptureOptionsChange = { captureOptions = it },
                            onStartRecording = {
                                lastUploadedBanner = null
                                val hasMic = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) ==
                                    PackageManager.PERMISSION_GRANTED
                                if (hasMic) {
                                    RecordingService.start(ctx, prefs.recordingQuality)
                                    // The notification has the pause and stop buttons; without this permission it is not shown
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
                                        PackageManager.PERMISSION_GRANTED
                                    ) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            onPauseRecording = { RecordingService.sendAction(ctx, RecordingService.ACTION_PAUSE) },
                            onResumeRecording = { RecordingService.sendAction(ctx, RecordingService.ACTION_RESUME) },
                            onStopAndSave = { RecordingService.stopForReview(ctx) },
                            onCancelRecording = { RecordingService.sendAction(ctx, RecordingService.ACTION_CANCEL) },
                            onUploadPendingClip = {
                                val clip = pendingRecordedClip ?: return@RecordScreen
                                val snapshotTitle = captureTitle.trim()
                                val snapshotNotes = captureNotes.trim()
                                val snapshotFolderId = captureFolderId
                                val snapshotTagIds = captureTagIds.toList()
                                val snapshotOptions = captureOptions
                                // Clear notes/title & exit Review immediately; keep folder, tags, and ASR options for next recording
                                captureTitle = ""
                                captureNotes = ""
                                isUploadingClip = true
                                graph.appScope.launch {
                                    val entity = graph.repository.queueLocalUpload(
                                        file = clip.file,
                                        mimeType = "audio/mp4",
                                        title = snapshotTitle,
                                        notes = snapshotNotes,
                                        folderId = snapshotFolderId,
                                        tagIds = snapshotTagIds,
                                        durationSec = clip.durationSec,
                                        keepAudioOnly = false,
                                        language = snapshotOptions.language,
                                        transcriptionModel = snapshotOptions.transcriptionModel,
                                        minSpeakers = snapshotOptions.minSpeakers.toIntOrNull(),
                                        maxSpeakers = snapshotOptions.maxSpeakers.toIntOrNull(),
                                        hotwords = snapshotOptions.hotwords,
                                        initialPrompt = snapshotOptions.initialPrompt,
                                    )
                                    graph.pendingClips.remove(clip.file.absolutePath)
                                    if (canUploadImmediately(ctx, prefs.wifiOnlyUpload)) {
                                        val result = graph.repository.uploadLocalUpload(entity.idempotencyKey)
                                        isUploadingClip = false
                                        result.onSuccess { uploaded ->
                                            graph.jobTracker.refreshNow()
                                            lastUploadedBanner = LastUploadedBanner(
                                                recordingId = uploaded.id,
                                                title = uploaded.title,
                                                hadNotes = snapshotNotes.isNotBlank(),
                                            )
                                            val res = snackbar.showSnackbar(
                                                message = if (snapshotNotes.isNotBlank()) "Uploaded with your notes" else "Uploaded to Speakr",
                                                actionLabel = "Open",
                                                duration = SnackbarDuration.Short,
                                            )
                                            if (res == SnackbarResult.ActionPerformed) {
                                                openRecordingAt(uploaded.id, null)
                                            }
                                        }.onFailure {
                                            SyncAndUploadWorker.enqueue(ctx, prefs.wifiOnlyUpload)
                                            snackbar.showSnackbar("Server unreachable — saved to offline queue with your notes")
                                        }
                                    } else {
                                        isUploadingClip = false
                                        SyncAndUploadWorker.enqueue(ctx, prefs.wifiOnlyUpload)
                                        snackbar.showSnackbar(
                                            if (prefs.wifiOnlyUpload) "Waiting for Wi-Fi — saved offline with your notes"
                                            else "Offline — saved to upload queue with your notes",
                                        )
                                    }
                                }
                            },
                            onDiscardPendingClip = {
                                pendingRecordedClip?.file?.let { f ->
                                    runCatching { f.delete() }
                                    graph.pendingClips.remove(f.absolutePath)
                                }
                                captureTitle = ""
                                captureNotes = ""
                            },
                            onOpenUploadedRecording = { id ->
                                lastUploadedBanner = null
                                openRecordingAt(id, null)
                            },
                            onDismissUploadedBanner = { lastUploadedBanner = null },
                            onImportAudioFile = { audioImportPicker.launch(arrayOf("audio/*", "video/*")) },
                            onRetryUploads = {
                                graph.appScope.launch {
                                    isUploadingClip = true
                                    val uploaded = runCatching { graph.repository.uploadPendingLocalRecordings() }.getOrDefault(emptyList())
                                    isUploadingClip = false
                                    if (uploaded.isNotEmpty()) {
                                        graph.jobTracker.refreshNow()
                                        val first = uploaded.first()
                                        lastUploadedBanner = LastUploadedBanner(
                                            recordingId = first.id,
                                            title = if (uploaded.size == 1) first.title else "${uploaded.size} recordings",
                                            hadNotes = false,
                                        )
                                        snackbar.showSnackbar("Uploaded ${uploaded.size} queued recording${if (uploaded.size == 1) "" else "s"}")
                                    } else {
                                        SyncAndUploadWorker.enqueue(ctx, false)
                                        snackbar.showSnackbar("Still unable to reach server — will retry automatically")
                                    }
                                }
                            },
                            onDismissUpload = { key ->
                                scope.launch { graph.repository.removeLocalUpload(key) }
                            },
                        )
                    }

                    SpeakrTab.INQUIRE -> {
                        val capsLoaded = capabilities.features.isNotEmpty()
                        InquireScreen(
                            inquireEnabled = !capsLoaded || capabilities.inquireEnabled,
                            turns = inquireTurns,
                            isBusy = isInquireBusy,
                            busyLabel = inquireStatusLabel,
                            folders = folders,
                            tags = tags,
                            speakers = speakers,
                            recordingTitlesById = recordingTitlesById,
                            selectedFolderId = inquireFolderId,
                            selectedTagIds = inquireTagIds,
                            selectedSpeakers = inquireSpeakers,
                            dateFrom = inquireDateFrom,
                            dateTo = inquireDateTo,
                            onFolderChange = { inquireFolderId = it },
                            onToggleTag = { id ->
                                inquireTagIds = if (id in inquireTagIds) inquireTagIds - id else inquireTagIds + id
                            },
                            onToggleSpeaker = { spk ->
                                inquireSpeakers = if (spk in inquireSpeakers) inquireSpeakers - spk else inquireSpeakers + spk
                            },
                            onDateRangeChange = { f, t ->
                                inquireDateFrom = f
                                inquireDateTo = t
                            },
                            onAsk = { q ->
                                val prev = inquireTurns
                                val withUser = prev + InquireTurn(ChatMessageDto("user", q))
                                inquireTurns = withUser
                                scope.launch {
                                    isInquireBusy = true
                                    inquireStatusLabel = "Searching recordings..."
                                    val buffer = AmbroseCitationStreamBuffer(recordingTitlesById)
                                    val streamed = StringBuilder()
                                    var handledJson = false
                                    runCatching {
                                        graph.api.inquireStream(
                                            question = q,
                                            history = prev.map { it.message },
                                            scope = "all",
                                            mode = "auto",
                                            folderId = inquireFolderId,
                                            tagIds = inquireTagIds.toList(),
                                            speakers = inquireSpeakers.toList(),
                                            dateFrom = inquireDateFrom.takeIf { it.isNotBlank() },
                                            dateTo = inquireDateTo.takeIf { it.isNotBlank() },
                                            onAgentStep = { label, status, detail ->
                                                withContext(Dispatchers.Main) {
                                                    inquireStatusLabel = if (!detail.isNullOrBlank() && status != "running") {
                                                        "$label · $detail"
                                                    } else {
                                                        label
                                                    }
                                                }
                                            },
                                            onDelta = { piece ->
                                                val safeChunk = buffer.feed(piece)
                                                if (safeChunk.isNotEmpty()) {
                                                    streamed.append(safeChunk)
                                                    val snapshotText = streamed.toString()
                                                    val snapshotCites = buffer.citations
                                                    withContext(Dispatchers.Main) {
                                                        inquireStatusLabel = "Writing response..."
                                                        inquireTurns = withUser + InquireTurn(
                                                            ChatMessageDto("assistant", snapshotText),
                                                            snapshotCites,
                                                        )
                                                    }
                                                }
                                            },
                                            onCompleteJson = { res ->
                                                handledJson = true
                                                withContext(Dispatchers.Main) {
                                                    inquireTurns = withUser + InquireTurn(
                                                        ChatMessageDto("assistant", res.answer),
                                                        res.allCitations,
                                                    )
                                                }
                                            },
                                        )
                                        if (!handledJson) {
                                            val tail = buffer.flush()
                                            if (tail.isNotEmpty()) streamed.append(tail)
                                            val finalText = streamed.toString()
                                            if (finalText.isNotBlank()) {
                                                inquireTurns = withUser + InquireTurn(
                                                    ChatMessageDto("assistant", finalText),
                                                    buffer.citations,
                                                )
                                            }
                                        }
                                    }.onFailure {
                                        snackbar.showSnackbar(it.message ?: "Ambrose request failed")
                                    }
                                    isInquireBusy = false
                                }
                            },
                            onClearChat = { inquireTurns = emptyList() },
                            onOpenCitation = { id, sec -> openRecordingAt(id, sec) },
                        )
                    }

                    SpeakrTab.SETTINGS -> {
                        SettingsScreen(
                            session = session,
                            prefs = prefs,
                            capabilities = capabilities,
                            connector = connector,
                            userProfile = userProfile,
                            accountUsage = accountUsage,
                            jobs = jobs,
                            webhooks = webhooks,
                            webhookDeliveries = webhookDeliveries,
                            tokens = tokens,
                            currentTokenId = currentTokenId,
                            lastCreatedToken = lastCreatedToken,
                            sharesOverview = sharesOverview,
                            selectedTemplateKind = selectedTemplateKind,
                            templates = templates,
                            folders = folders,
                            tags = tags,
                            speakers = speakers,
                            deepLinkSection = settingsDeepLinkSection,
                            deepLinkOrganizeTab = settingsDeepLinkOrgTab,
                            deepLinkNonce = settingsDeepLinkNonce,
                            onSaveFolder = { form ->
                                scope.launch {
                                    runCatching {
                                        if (form.id == null) {
                                            graph.api.createFolder(
                                                name = form.name,
                                                color = form.color,
                                                parentId = form.parentId,
                                                customPrompt = form.customPrompt,
                                                titlePrompt = form.titlePrompt,
                                                defaultLanguage = form.defaultLanguage,
                                                defaultTranscriptionModel = form.defaultTranscriptionModel,
                                                defaultHotwords = form.defaultHotwords,
                                                defaultInitialPrompt = form.defaultInitialPrompt,
                                                defaultMinSpeakers = form.defaultMinSpeakers,
                                                defaultMaxSpeakers = form.defaultMaxSpeakers,
                                                retentionDays = form.retentionDays,
                                                protectFromDeletion = form.protectFromDeletion,
                                            )
                                        } else {
                                            graph.api.updateFolder(
                                                id = form.id,
                                                name = form.name,
                                                color = form.color,
                                                parentId = form.parentId,
                                                customPrompt = form.customPrompt,
                                                titlePrompt = form.titlePrompt,
                                                defaultLanguage = form.defaultLanguage,
                                                defaultTranscriptionModel = form.defaultTranscriptionModel,
                                                defaultHotwords = form.defaultHotwords,
                                                defaultInitialPrompt = form.defaultInitialPrompt,
                                                defaultMinSpeakers = form.defaultMinSpeakers,
                                                defaultMaxSpeakers = form.defaultMaxSpeakers,
                                                retentionDays = form.retentionDays,
                                                protectFromDeletion = form.protectFromDeletion,
                                            )
                                        }
                                        graph.repository.syncAll()
                                        snackbar.showSnackbar(if (form.id == null) "Folder created" else "Folder updated")
                                    }.onFailure { snackbar.showSnackbar(it.message ?: "Failed to save folder") }
                                }
                            },
                            onDeleteFolder = { id ->
                                scope.launch {
                                    runCatching {
                                        graph.api.deleteFolder(id)
                                        graph.repository.syncAll()
                                    }.onFailure { snackbar.showSnackbar(it.message ?: "Failed") }
                                }
                            },
                            onOpenFolder = { folderId ->
                                filterState = RecordingFilterState(folderId = folderId)
                                selectedTab = SpeakrTab.RECORDINGS
                            },
                            onSaveTag = { form ->
                                scope.launch {
                                    runCatching {
                                        if (form.id == null) {
                                            graph.api.createTag(
                                                name = form.name,
                                                color = form.color,
                                                customPrompt = form.customPrompt,
                                                titlePrompt = form.titlePrompt,
                                                defaultLanguage = form.defaultLanguage,
                                                defaultTranscriptionModel = form.defaultTranscriptionModel,
                                                defaultHotwords = form.defaultHotwords,
                                                defaultInitialPrompt = form.defaultInitialPrompt,
                                                defaultMinSpeakers = form.defaultMinSpeakers,
                                                defaultMaxSpeakers = form.defaultMaxSpeakers,
                                                retentionDays = form.retentionDays,
                                                protectFromDeletion = form.protectFromDeletion,
                                                isAutoProcess = form.isAutoProcess,
                                            )
                                        } else {
                                            graph.api.updateTag(
                                                id = form.id,
                                                name = form.name,
                                                color = form.color,
                                                customPrompt = form.customPrompt,
                                                titlePrompt = form.titlePrompt,
                                                defaultLanguage = form.defaultLanguage,
                                                defaultTranscriptionModel = form.defaultTranscriptionModel,
                                                defaultHotwords = form.defaultHotwords,
                                                defaultInitialPrompt = form.defaultInitialPrompt,
                                                defaultMinSpeakers = form.defaultMinSpeakers,
                                                defaultMaxSpeakers = form.defaultMaxSpeakers,
                                                retentionDays = form.retentionDays,
                                                protectFromDeletion = form.protectFromDeletion,
                                                isAutoProcess = form.isAutoProcess,
                                            )
                                        }
                                        graph.repository.syncAll()
                                        snackbar.showSnackbar(if (form.id == null) "Tag created" else "Tag updated")
                                    }.onFailure { snackbar.showSnackbar(it.message ?: "Failed to save tag") }
                                }
                            },
                            onDeleteTag = { id ->
                                scope.launch {
                                    runCatching {
                                        graph.api.deleteTag(id)
                                        graph.repository.syncAll()
                                    }.onFailure { snackbar.showSnackbar(it.message ?: "Failed") }
                                }
                            },
                            onOpenTag = { tagId ->
                                filterState = RecordingFilterState(tagId = tagId)
                                selectedTab = SpeakrTab.RECORDINGS
                            },
                            onCreateSpeaker = { name ->
                                scope.launch {
                                    runCatching {
                                        graph.api.createSpeaker(name)
                                        graph.repository.syncAll()
                                        snackbar.showSnackbar("Speaker created")
                                    }.onFailure { snackbar.showSnackbar(it.message ?: "Failed") }
                                }
                            },
                            onRenameSpeaker = { id, newName ->
                                scope.launch {
                                    runCatching {
                                        graph.api.updateSpeaker(id, newName)
                                        graph.repository.syncAll()
                                        snackbar.showSnackbar("Speaker renamed")
                                    }.onFailure { snackbar.showSnackbar(it.message ?: "Failed") }
                                }
                            },
                            onMergeSpeakers = { srcId, dstId ->
                                scope.launch {
                                    runCatching {
                                        graph.api.mergeSpeakers(srcId, dstId)
                                        graph.repository.syncAll()
                                        snackbar.showSnackbar("Speakers merged")
                                    }.onFailure { snackbar.showSnackbar(it.message ?: "Merge failed") }
                                }
                            },
                            onClearSpeakerEmbeddings = { id ->
                                scope.launch {
                                    runCatching {
                                        graph.api.clearSpeakerEmbeddings(id)
                                        graph.repository.syncAll()
                                        snackbar.showSnackbar("Voice embeddings cleared")
                                    }.onFailure { snackbar.showSnackbar(it.message ?: "Failed") }
                                }
                            },
                            onDeleteSpeaker = { id ->
                                scope.launch {
                                    runCatching {
                                        graph.api.deleteSpeaker(id)
                                        graph.repository.syncAll()
                                    }.onFailure { snackbar.showSnackbar(it.message ?: "Failed") }
                                }
                            },
                            onThemeModeChange = { scope.launch { graph.prefs.setThemeMode(it) } },
                            onLookStyleChange = { scope.launch { graph.prefs.setLookStyle(it) } },
                            onColorSchemeChange = { scope.launch { graph.prefs.setColorScheme(it) } },
                            onDynamicColorChange = { scope.launch { graph.prefs.setDynamicColor(it) } },
                            onRecordingQualityChange = { scope.launch { graph.prefs.setRecordingQuality(it) } },
                            onWifiOnlyChange = { scope.launch { graph.prefs.setWifiOnlyUpload(it) } },
                            onKeepScreenOnChange = { scope.launch { graph.prefs.setKeepScreenOnRecording(it) } },
                            onSilenceWarningChange = { scope.launch { graph.prefs.setSilenceWarning(it) } },
                            onSaveAccountFields = { name, jobTitle, company, summaryPrompt, titlePrompt, tLang, outLang, autoSum, autoSpk, extEv, incNotes ->
                                scope.launch {
                                    runCatching {
                                        userProfile = graph.api.updateCurrentUser(
                                            name = name,
                                            jobTitle = jobTitle,
                                            company = company,
                                            summaryPrompt = summaryPrompt,
                                            titlePrompt = titlePrompt,
                                            transcriptionLanguage = tLang,
                                            outputLanguage = outLang,
                                            autoSummarization = autoSum,
                                            autoSpeakerLabelling = autoSpk,
                                            extractEvents = extEv,
                                            summaryIncludeNotes = incNotes,
                                        )
                                        snackbar.showSnackbar("Saved to Speakr account")
                                    }.onFailure { snackbar.showSnackbar(it.message ?: "Save failed") }
                                }
                            },
                            onSelectTemplateKind = { kind ->
                                selectedTemplateKind = kind
                                scope.launch { templates = graph.api.listTemplates(kind) }
                            },
                            onCreateTemplate = { kind, name, content, hotwords ->
                                scope.launch {
                                    runCatching {
                                        graph.api.createTemplate(kind, name, content, hotwords)
                                        templates = graph.api.listTemplates(kind)
                                        snackbar.showSnackbar("Template created")
                                    }.onFailure { snackbar.showSnackbar(it.message ?: "Failed") }
                                }
                            },
                            onUpdateTemplate = { id, kind, name, content, hotwords ->
                                scope.launch {
                                    runCatching {
                                        graph.api.updateTemplate(id, kind, name, content, hotwords)
                                        templates = graph.api.listTemplates(kind)
                                        snackbar.showSnackbar("Template updated")
                                    }.onFailure { snackbar.showSnackbar(it.message ?: "Failed") }
                                }
                            },
                            onDeleteTemplate = { id, kind ->
                                scope.launch {
                                    runCatching {
                                        graph.api.deleteTemplate(id, kind)
                                        templates = graph.api.listTemplates(kind)
                                        snackbar.showSnackbar("Template deleted")
                                    }.onFailure { snackbar.showSnackbar(it.message ?: "Failed") }
                                }
                            },
                            onRetryJob = { id ->
                                scope.launch {
                                    runCatching {
                                        val existing = jobs.firstOrNull { it.id == id }
                                        graph.api.retryJob(id)
                                        graph.jobTracker.trackAction(existing?.recordingId, existing?.jobType ?: "processing", id)
                                    }.onFailure { snackbar.showSnackbar(it.message ?: "Retry failed") }
                                }
                            },
                            onDeleteJob = { id ->
                                scope.launch {
                                    runCatching {
                                        graph.api.deleteJob(id)
                                        graph.jobTracker.refreshNow()
                                    }
                                }
                            },
                            onClearCompletedJobs = {
                                scope.launch {
                                    runCatching {
                                        graph.api.clearCompletedJobs()
                                        graph.jobTracker.refreshNow()
                                    }
                                }
                            },
                            onClearFailedJobs = {
                                scope.launch {
                                    runCatching {
                                        graph.api.clearFailedJobs()
                                        graph.jobTracker.refreshNow()
                                    }
                                }
                            },
                            onCreateToken = { name ->
                                scope.launch {
                                    runCatching {
                                        val res = graph.api.createTokenLikeCurrent(name)
                                        lastCreatedToken = res.token
                                        tokens = graph.api.listTokens()
                                        snackbar.showSnackbar("Token created — copy it now")
                                    }.onFailure { snackbar.showSnackbar(it.message ?: "Token creation failed") }
                                }
                            },
                            onRevokeToken = { id ->
                                scope.launch {
                                    runCatching {
                                        graph.api.revokeToken(id)
                                        tokens = graph.api.listTokens()
                                        snackbar.showSnackbar("Token revoked")
                                    }.onFailure { snackbar.showSnackbar(it.message ?: "Revoke failed") }
                                }
                            },
                            onCreateWebhook = { name, url, events, allowHttp ->
                                scope.launch {
                                    runCatching {
                                        graph.api.createWebhook(name, url, events, allowHttp = allowHttp)
                                        webhooks = graph.api.listWebhooks()
                                        snackbar.showSnackbar("Webhook created")
                                    }.onFailure { snackbar.showSnackbar(it.message ?: "Failed") }
                                }
                            },
                            onToggleWebhook = { id, enabled ->
                                scope.launch {
                                    runCatching {
                                        graph.api.toggleWebhook(id, enabled)
                                        webhooks = graph.api.listWebhooks()
                                    }
                                }
                            },
                            onRotateWebhookSecret = { id ->
                                scope.launch {
                                    runCatching {
                                        val secret = graph.api.rotateWebhookSecret(id)
                                        if (!secret.isNullOrBlank()) copyToClipboard(secret)
                                        snackbar.showSnackbar("Webhook secret rotated & copied")
                                    }.onFailure { snackbar.showSnackbar(it.message ?: "Failed") }
                                }
                            },
                            onTestWebhook = { id ->
                                scope.launch {
                                    runCatching {
                                        graph.api.testWebhook(id)
                                        snackbar.showSnackbar("Test webhook queued")
                                    }
                                }
                            },
                            onLoadWebhookDeliveries = { id ->
                                scope.launch {
                                    val list = graph.api.listWebhookDeliveries(id)
                                    webhookDeliveries = webhookDeliveries + (id to list)
                                }
                            },
                            onReplayWebhookDelivery = { whId, delId ->
                                scope.launch {
                                    runCatching {
                                        graph.api.replayWebhookDelivery(whId, delId)
                                        webhookDeliveries = webhookDeliveries + (whId to graph.api.listWebhookDeliveries(whId))
                                        snackbar.showSnackbar("Webhook delivery replayed")
                                    }
                                }
                            },
                            onDeleteWebhook = { id ->
                                scope.launch {
                                    runCatching {
                                        graph.api.deleteWebhook(id)
                                        webhooks = graph.api.listWebhooks()
                                    }
                                }
                            },
                            onRevokePublicShare = { id ->
                                scope.launch {
                                    runCatching {
                                        graph.api.revokePublicShare(id)
                                        sharesOverview = graph.api.getSharesOverview()
                                    }
                                }
                            },
                            onRevokeInternalShare = { id ->
                                scope.launch {
                                    runCatching {
                                        graph.api.revokeInternalShare(id)
                                        sharesOverview = graph.api.getSharesOverview()
                                    }
                                }
                            },
                            onCopyText = copyToClipboard,
                            onRefreshServerInfo = {
                                scope.launch { runCatching { graph.repository.syncAll() } }
                                refreshSettingsServerData()
                            },
                            onSignOut = {
                                scope.launch {
                                    graph.jobTracker.reset()
                                    graph.audioPlayer.stop()
                                    graph.authManager.signOut(revokeOnServer = true)
                                    graph.repository.clearLocalCache()
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    if (showNotificationsSheet) {
        NotificationsSheet(
            notifications = notifications,
            onMarkAllRead = {
                scope.launch {
                    runCatching {
                        graph.api.markNotificationsRead(null)
                        notifications = graph.api.listNotifications()
                    }
                }
            },
            onDismissNotification = { id ->
                scope.launch {
                    runCatching {
                        graph.api.dismissNotification(id)
                        notifications = graph.api.listNotifications()
                    }
                }
            },
            onOpenRecording = { id -> openRecordingAt(id, null) },
            onDismiss = { showNotificationsSheet = false },
        )
    }

    // Bulk action sheets
    if (showBatchFolderSheet && multiSelection.isNotEmpty()) {
        FolderPickerSheet(
            folders = folders,
            currentFolderId = null,
            title = "Move ${multiSelection.size} recording(s) to folder",
            onSelect = { folder ->
                val ids = multiSelection.toList()
                scope.launch {
                    runCatching {
                        graph.api.batchUpdateRecordings(ids, folderId = folder?.id, clearFolder = folder == null)
                        multiSelection = emptySet()
                        graph.repository.syncAll()
                        snackbar.showSnackbar("Moved ${ids.size} recording(s)")
                    }.onFailure { snackbar.showSnackbar(it.message ?: "Bulk move failed") }
                }
            },
            onDismiss = { showBatchFolderSheet = false },
        )
    }
    if (showBatchTagSheet && multiSelection.isNotEmpty()) {
        TagPickerSheet(
            allTags = tags,
            selectedTagIds = emptySet(),
            title = "Add tags to ${multiSelection.size} recording(s)",
            onSave = { chosen ->
                val ids = multiSelection.toList()
                scope.launch {
                    runCatching {
                        graph.api.batchUpdateRecordings(ids, addTagIds = chosen.map { it.id })
                        multiSelection = emptySet()
                        graph.repository.syncAll()
                        snackbar.showSnackbar("Tagged ${ids.size} recording(s)")
                    }.onFailure { snackbar.showSnackbar(it.message ?: "Bulk tag failed") }
                }
            },
            onDismiss = { showBatchTagSheet = false },
        )
    }

    // Detail modals
    val rec = selectedRecording
    if (rec != null) {
        if (showRenameDialog) {
            RenameTitleDialog(
                currentTitle = rec.title,
                onDismiss = { showRenameDialog = false },
                onConfirm = { newTitle ->
                    showRenameDialog = false
                    edit { graph.repository.updateTitle(rec.id, newTitle) }
                },
            )
        }
        if (showFolderSheet) {
            FolderPickerSheet(
                folders = folders,
                currentFolderId = rec.folderId,
                onSelect = { folder -> edit { graph.repository.moveToFolder(rec.id, folder) } },
                onDismiss = { showFolderSheet = false },
            )
        }
        if (showTagSheet) {
            TagPickerSheet(
                allTags = tags,
                selectedTagIds = rec.tags.map { it.id }.toSet(),
                onSave = { list -> edit { graph.repository.saveTags(rec.id, list) } },
                onDismiss = { showTagSheet = false },
            )
        }
        if (showSpeakerSheet) {
            SpeakerIdentificationSheet(
                segments = selectedDetail?.transcript?.segments.orEmpty(),
                knownSpeakers = speakers,
                currentUserDisplayName = session.displayName.ifBlank { session.username },
                voiceSuggestions = speakerVoiceSuggestions,
                aiSuggestions = speakerAiSuggestions,
                isRunningAi = isRunningSpeakerAi,
                initialSelectedSpeaker = speakerInitialLabel,
                onRunAiIdentify = {
                    scope.launch {
                        isRunningSpeakerAi = true
                        runCatching { graph.api.autoIdentifySpeakers(rec.id) }
                            .onSuccess { map ->
                                speakerAiSuggestions = map
                                if (map.isEmpty()) snackbar.showSnackbar("AI could not infer any speaker names")
                            }
                            .onFailure { snackbar.showSnackbar(it.message ?: "Auto-ID failed") }
                        isRunningSpeakerAi = false
                    }
                },
                onPlaySampleAt = { sec ->
                    graph.audioPlayer.loadAndPlay(
                        recordingId = rec.id,
                        title = rec.title,
                        streamUrl = graph.api.audioStreamUrl(rec.id),
                        headers = graph.api.authHeaders(),
                        initialPositionSec = sec,
                    )
                },
                onApply = { map, regenSummary ->
                    scope.launch {
                        runCatching {
                            graph.api.assignRecordingSpeakers(rec.id, map, regenerateSummary = regenSummary)
                            if (regenSummary) {
                                graph.jobTracker.trackAction(rec.id, "reprocess_summary")
                            }
                            graph.repository.loadRecordingDetail(rec.id)
                            graph.repository.syncAll()
                            snackbar.showSnackbar(
                                if (regenSummary) "Speakers saved — generating updated summary…" else "Speakers updated",
                            )
                        }.onFailure { snackbar.showSnackbar(it.message ?: "Failed to save speakers") }
                    }
                },
                onDismiss = { showSpeakerSheet = false },
            )
        }
        if (showShareSheet) {
            val capsLoaded = capabilities.features.isNotEmpty()
            ShareRecordingSheet(
                publicShares = activePublicShares,
                internalShares = activeInternalShares,
                publicSharingEnabled = !capsLoaded || capabilities.publicSharingEnabled,
                internalSharingEnabled = !capsLoaded || capabilities.internalSharingEnabled,
                onSearchUsers = { q -> graph.api.searchUsers(q) },
                onCreatePublicShare = { s, n, a, exp ->
                    scope.launch {
                        runCatching {
                            graph.api.createPublicShare(rec.id, s, n, a, exp)
                            activePublicShares = graph.api.listPublicShares(rec.id)
                            snackbar.showSnackbar("Public share link created")
                        }.onFailure { snackbar.showSnackbar(it.message ?: "Share failed") }
                    }
                },
                onRevokePublicShare = { id ->
                    scope.launch {
                        runCatching {
                            graph.api.revokePublicShare(id)
                            activePublicShares = graph.api.listPublicShares(rec.id)
                        }
                    }
                },
                onCreateInternalShare = { user, perm ->
                    scope.launch {
                        runCatching {
                            graph.api.createInternalShare(rec.id, user, perm)
                            activeInternalShares = graph.api.listInternalShares(rec.id)
                            snackbar.showSnackbar("Shared with $user")
                        }.onFailure { snackbar.showSnackbar(it.message ?: "Internal share failed") }
                    }
                },
                onUpdateInternalShare = { shareId, canEdit, canReshare ->
                    scope.launch {
                        runCatching {
                            graph.api.updateInternalShare(shareId, canEdit, canReshare)
                            activeInternalShares = graph.api.listInternalShares(rec.id)
                            snackbar.showSnackbar("Permissions updated")
                        }.onFailure { snackbar.showSnackbar(it.message ?: "Update failed") }
                    }
                },
                onRevokeInternalShare = { id ->
                    scope.launch {
                        runCatching {
                            graph.api.revokeInternalShare(id)
                            activeInternalShares = graph.api.listInternalShares(rec.id)
                        }
                    }
                },
                onCopyUrl = copyToClipboard,
                onShareUrl = { url -> shareTextIntent(rec.title, url) },
                onDismiss = { showShareSheet = false },
            )
        }
        if (showReprocessSheet) {
            ReprocessTranscriptionSheet(
                connector = connector,
                onConfirm = { opts ->
                    scope.launch {
                        runCatching {
                            val jobId = graph.api.transcribeRecording(
                                id = rec.id,
                                language = opts.language,
                                transcriptionModel = opts.transcriptionModel,
                                minSpeakers = opts.minSpeakers,
                                maxSpeakers = opts.maxSpeakers,
                                hotwords = opts.hotwords,
                                initialPrompt = opts.initialPrompt,
                            )
                            graph.jobTracker.trackAction(rec.id, "reprocess_transcription", jobId)
                            snackbar.showSnackbar("Re-transcription queued")
                        }.onFailure { snackbar.showSnackbar(it.message ?: "Failed") }
                    }
                },
                onDismiss = { showReprocessSheet = false },
            )
        }
        if (showExportSheet) {
            ExportTranscriptSheet(
                hasTranslation = selectedDetail?.translatedTranscript != null || rec.hasTranslation,
                onExport = { format, translated, share ->
                    scope.launch {
                        runCatching {
                            val exported = graph.api.exportTranscript(rec.id, format = format, translated = translated)
                            if (share) shareTextIntent("${rec.title} ($format)", exported)
                            else copyToClipboard(exported)
                        }.onFailure { snackbar.showSnackbar(it.message ?: "Export failed") }
                    }
                },
                onDismiss = { showExportSheet = false },
            )
        }
        if (showRegenerateSummary) {
            val recFolder = folders.firstOrNull { it.id == rec.folderId }
            val recTagPrompts = rec.tags.mapNotNull { t ->
                val p = t.customPrompt?.takeIf { it.isNotBlank() }
                    ?: tags.firstOrNull { it.id == t.id }?.customPrompt?.takeIf { it.isNotBlank() }
                p?.let { t.name to it }
            }
            RegenerateSummarySheet(
                folderPrompt = recFolder?.customPrompt,
                tagPrompts = recTagPrompts,
                onDismiss = { showRegenerateSummary = false },
                onConfirm = { req ->
                    scope.launch {
                        runCatching {
                            val jobId = graph.api.summarizeRecording(
                                id = rec.id,
                                customPrompt = req.customPrompt,
                                promptMode = req.promptMode,
                                additionalInstructions = req.additionalInstructions,
                                promptVariables = req.promptVariables.takeIf { it.isNotEmpty() },
                            )
                            graph.jobTracker.trackAction(rec.id, "reprocess_summary", jobId)
                            snackbar.showSnackbar("Generating summary…")
                        }.onFailure { snackbar.showSnackbar(it.message ?: "Failed") }
                    }
                },
            )
        }
        if (showTranslateDialog) {
            TranslateTranscriptDialog(
                onDismiss = { showTranslateDialog = false },
                onConfirm = { lang ->
                    showTranslateDialog = false
                    scope.launch {
                        runCatching {
                            val jobId = graph.api.translateTranscript(rec.id, lang)
                            graph.jobTracker.trackAction(rec.id, "translate_transcription", jobId)
                            snackbar.showSnackbar("Translating transcript to $lang…")
                        }.onFailure { snackbar.showSnackbar(it.message ?: "Translation failed") }
                    }
                },
            )
        }
    }

    if (pendingVideoImportUris.isNotEmpty()) {
        val urisToImport = pendingVideoImportUris
        var stripVideo by remember(urisToImport) { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { pendingVideoImportUris = emptyList() },
            title = { Text("Import video file${if (urisToImport.size > 1) "s" else ""}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "You selected a video file. Speakr can discard the video stream on the server and store only the extracted audio track.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Keep audio only", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Strip video track to save storage (transcription still runs normally)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = stripVideo, onCheckedChange = { stripVideo = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingVideoImportUris = emptyList()
                        queueImportedUris(urisToImport, stripVideo)
                    },
                ) { Text("Import") }
            },
            dismissButton = {
                TextButton(onClick = { pendingVideoImportUris = emptyList() }) { Text("Cancel") }
            },
        )
    }
}

private fun isVideoMediaUri(context: Context, uri: Uri, mimeType: String?): Boolean {
    if (mimeType?.startsWith("video/", ignoreCase = true) == true) return true
    var name: String? = uri.lastPathSegment
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.let { name = it }
        }
    }
    val ext = name?.substringAfterLast('.', "")?.lowercase() ?: return false
    return ext in setOf("mp4", "mov", "mkv", "webm", "avi", "m4v", "3gp", "wmv", "flv")
}

/** Shown when shared, imported or attached files cannot be read, for example without permission. */
internal fun unreadableFilesMessage(count: Int): String =
    if (count == 1) "The file could not be read and was not added"
    else "$count files could not be read and were not added"

/** Copies the file into the app's own storage. Returns null, and leaves nothing behind, if it cannot be read. */
internal suspend fun copyUriToLocalFile(context: Context, uri: Uri): File? = withContext(Dispatchers.IO) {
    var dest: File? = null
    runCatching {
        var displayName = "imported_audio.m4a"
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                c.getString(0)?.takeIf { it.isNotBlank() }?.let { displayName = it }
            }
        }
        val dir = File(context.filesDir, "recordings").apply { mkdirs() }
        val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val target = File(dir, "${System.currentTimeMillis()}_$safeName")
        context.contentResolver.openInputStream(uri)?.use { input ->
            dest = target
            target.outputStream().use { out -> input.copyTo(out) }
            target
        }
    }.getOrElse {
        dest?.delete()
        null
    }
}

private fun canUploadImmediately(context: Context, wifiOnly: Boolean): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    if (!hasInternet) return false
    return if (wifiOnly) caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) else true
}

private fun RecorderState.withoutLevels() = copy(elapsedMs = 0L, amplitudes = emptyList(), silenceWarning = false)

internal fun attachmentErrorMessage(error: Throwable): String =
    if (error is android.content.ActivityNotFoundException) "No app on this device opens this file" else error.message ?: "The file could not be opened"

/** Downloads an attachment with the token of the app and opens it in another app. */
private suspend fun openAttachment(ctx: Context, api: SpeakrApi, recordingId: Long, attachmentId: String, name: String) {
    val fileName = File(name).name.ifBlank { "attachment" }
    val file = File(ctx.cacheDir, "exports/$recordingId/$attachmentId/$fileName")
    if (!file.exists()) {
        val part = File(file.path + ".part")
        try {
            api.downloadAttachment(recordingId, attachmentId, part)
            part.renameTo(file)
        } finally {
            part.delete()
        }
    }
    val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
    val type = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase())
    ctx.startActivity(
        Intent(Intent.ACTION_VIEW).setDataAndType(uri, type ?: "application/octet-stream").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
    )
}

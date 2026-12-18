package io.github.murtazanasir.speakr

import android.app.Application
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.murtazanasir.speakr.data.api.AttachmentDto
import io.github.murtazanasir.speakr.data.api.CalendarEventDto
import io.github.murtazanasir.speakr.data.api.CapabilitiesDto
import io.github.murtazanasir.speakr.data.api.ChatCitationDto
import io.github.murtazanasir.speakr.data.api.ChatMessageDto
import io.github.murtazanasir.speakr.data.api.TagDto
import io.github.murtazanasir.speakr.data.api.TranscriptResponseDto
import io.github.murtazanasir.speakr.data.api.TranscriptSegmentDto
import io.github.murtazanasir.speakr.data.api.TranscriptionConnectorDto
import io.github.murtazanasir.speakr.data.api.NativeAuthConfigDto
import io.github.murtazanasir.speakr.data.api.SsoStatusDto
import io.github.murtazanasir.speakr.data.auth.ServerProbeResult
import io.github.murtazanasir.speakr.data.auth.StoredSession
import io.github.murtazanasir.speakr.data.db.FolderEntity
import io.github.murtazanasir.speakr.data.db.TagEntity
import io.github.murtazanasir.speakr.data.prefs.UserPrefs
import io.github.murtazanasir.speakr.data.recorder.RecorderState
import io.github.murtazanasir.speakr.data.repo.PlaybackState
import io.github.murtazanasir.speakr.data.repo.RecordingDetail
import io.github.murtazanasir.speakr.data.repo.RecordingItem
import io.github.murtazanasir.speakr.ui.capture.RecordScreen
import io.github.murtazanasir.speakr.ui.inquire.InquireScreen
import io.github.murtazanasir.speakr.ui.inquire.InquireTurn
import io.github.murtazanasir.speakr.ui.look.SpeakrTheme
import io.github.murtazanasir.speakr.ui.look.ThemeMode
import io.github.murtazanasir.speakr.ui.onboarding.OnboardingScreen
import io.github.murtazanasir.speakr.ui.recordings.RecordingDetailPane
import io.github.murtazanasir.speakr.ui.recordings.RecordingFilterState
import io.github.murtazanasir.speakr.ui.recordings.RecordingsListPane
import io.github.murtazanasir.speakr.ui.settings.SettingsScreen
import io.github.murtazanasir.speakr.ui.shell.AdaptiveLayoutState
import io.github.murtazanasir.speakr.ui.shell.AdaptiveShell
import io.github.murtazanasir.speakr.ui.shell.FoldingPosture
import io.github.murtazanasir.speakr.ui.shell.LocalAdaptiveLayout
import io.github.murtazanasir.speakr.ui.shell.SpeakrTab
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34])
class DeviceShotsTest(
    private val device: String,
    private val qualifiers: String,
    private val dark: Boolean,
) {
    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}-dark={2}")
        fun params(): List<Array<Any>> {
            val devices = listOf(
                "phone" to "w411dp-h891dp-port|xxhdpi",
                "fold-open" to "w841dp-h701dp-land|xxhdpi",
                "tablet" to "w1280dp-h800dp-land|xhdpi",
            )
            return devices.flatMap { (name, q) ->
                listOf(arrayOf<Any>(name, q, false), arrayOf<Any>(name, q, true))
            }
        }
    }

    @get:Rule
    val compose = createComposeRule()

    @Before
    fun setUp() {
        val (size, density) = qualifiers.split('|')
        RuntimeEnvironment.setQualifiers("$size-${if (dark) "night" else "notnight"}-$density")
    }

    private fun shot(name: String, content: @Composable () -> Unit) {
        compose.setContent {
            SpeakrTheme(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT) {
                Surface(Modifier.fillMaxSize()) {
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        CompositionLocalProvider(
                            LocalAdaptiveLayout provides AdaptiveLayoutState(maxWidth, maxHeight),
                        ) {
                            content()
                        }
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/$device-${if (dark) "dark" else "light"}-$name.png")
    }

    private val sampleFolders = listOf(
        FolderEntity(1, "Engineering", "#10B981", null, "Extract technical decisions.", null, null, null, null, null, null, null, null, true, false, 4, 4),
        FolderEntity(2, "Product Sync", "#2563EB", null, null, null, null, null, null, null, null, null, 30, false, false, 3, 3),
    )

    private val sampleTags = listOf(
        TagEntity(1, "Action Items", "#2563EB", "List owners and deadlines.", null, null, null, null, null, null, null, null, false, false, 5),
        TagEntity(2, "Architecture", "#7C3AED", null, null, null, null, null, null, null, null, null, false, false, 3),
        TagEntity(3, "Mobile", "#0F766E", null, null, null, null, null, null, null, null, null, false, false, 2),
    )

    private val sampleRecordings = listOf(
        RecordingItem(
            id = 101,
            title = "Speakr Android & Foldable UX Kickoff",
            status = "completed",
            audioDuration = 1842.0,
            fileSize = 18_400_000,
            createdAt = "2026-12-17T09:15:00Z",
            updatedAt = "2026-12-17T09:46:00Z",
            meetingDate = "2026-12-17T09:15:00Z",
            participants = "Sam, Alex, Priya",
            folderId = 1,
            folderName = "Engineering",
            folderColor = "#10B981",
            tags = listOf(
                TagDto(1, "Action Items", "#2563EB"),
                TagDto(3, "Mobile", "#0F766E"),
            ),
            hasTranscription = true,
            hasSummary = true,
            hasTranslation = true,
            isInbox = true,
            isHighlighted = true,
            isArchived = false,
            isShared = false,
            keepAudioOnly = false,
            deletionExempt = true,
            audioDeleted = false,
            ownerName = null,
            sharePermission = null,
            attachmentCount = 2,
            summaryPreview = "Agreed on native Kotlin + Jetpack Compose with Speakr's Classic theme and hinge-aware two-pane layouts.",
        ),
        RecordingItem(
            id = 102,
            title = "Weekly Homelab & v0.12.5 Release Retro",
            status = "completed",
            audioDuration = 925.0,
            fileSize = 9_100_000,
            createdAt = "2026-12-16T16:30:00Z",
            updatedAt = "2026-12-16T16:48:00Z",
            meetingDate = "2026-12-16T16:30:00Z",
            participants = "Sam",
            folderId = 2,
            folderName = "Product Sync",
            folderColor = "#2563EB",
            tags = listOf(TagDto(2, "Architecture", "#7C3AED")),
            hasTranscription = true,
            hasSummary = true,
            hasTranslation = false,
            isInbox = false,
            isHighlighted = false,
            isArchived = false,
            isShared = true,
            keepAudioOnly = false,
            deletionExempt = false,
            audioDeleted = false,
            ownerName = "Alex",
            sharePermission = "edit",
            attachmentCount = 0,
            summaryPreview = "Attachments shipped in v0.12.5; next milestone exposes attachments and internal sharing over API v1.",
        ),
        RecordingItem(
            id = 103,
            title = "Voice Note: Offline Queue & Wake Lock Ideas",
            status = "transcribing",
            audioDuration = 214.0,
            fileSize = 2_400_000,
            createdAt = "2026-12-16T11:05:00Z",
            updatedAt = "2026-12-16T11:05:00Z",
            meetingDate = null,
            participants = null,
            folderId = null,
            folderName = null,
            folderColor = null,
            tags = emptyList(),
            hasTranscription = false,
            hasSummary = false,
            hasTranslation = false,
            isInbox = true,
            isHighlighted = false,
            isArchived = false,
            isShared = false,
            keepAudioOnly = false,
            deletionExempt = false,
            audioDeleted = false,
            ownerName = null,
            sharePermission = null,
            attachmentCount = 0,
            summaryPreview = null,
        ),
    )

    private val sampleDetail = RecordingDetail(
        recordingId = 101,
        transcript = TranscriptResponseDto(
            segments = listOf(
                TranscriptSegmentDto(0, "Sam", "Let's make sure the unfolded Fold shows the recording list and detail side by side cleanly.", 12.0, 21.0),
                TranscriptSegmentDto(1, "Sam", "And we should group consecutive speaker lines together with a Follow Player toggle.", 21.2, 26.0),
                TranscriptSegmentDto(2, "Alex", "Agreed. On compact phones we keep the single-row filter chips and upgraded waveform player.", 26.5, 34.0),
                TranscriptSegmentDto(3, "Priya", "And during live recording, unfolding should open the Markdown notes pad beside the waveform.", 34.5, 42.0),
            ),
        ),
        translatedTranscript = null,
        summaryMarkdown = """
            ## Key Decisions
            - Build official native Android app in **Kotlin + Jetpack Compose** using Speakr's Classic theme and all six color schemes.
            - Support phones, folded cover screens, unfolded foldables (book & tabletop), and tablets.
            
            ## Action Items
            - **Sam**: Verify API v1 parity endpoints on staging.
            - **Alex**: Verify Roborazzi screenshots across phone, Fold unfolded, and tablet.
        """.trimIndent(),
        notesMarkdown = "- Check apricot paper-fold S icon\n- Verify offline outbox replay with Idempotency-Key",
        peaks = List(48) { idx -> (0.2f + 0.7f * kotlin.math.abs(kotlin.math.sin(idx * 0.35)).toFloat()) },
        events = listOf(
            CalendarEventDto(1, "Android Beta Walkthrough", "Review foldable layouts on Pixel Fold", "2026-12-20 14:00", "2026-12-20 14:45", "Meet"),
        ),
        attachments = listOf(
            AttachmentDto("att1", 101, "foldable-wireframes.pdf", "application/pdf", 1_450_000),
            AttachmentDto("att2", 101, "api-parity-checklist.md", "text/markdown", 14_200),
        ),
    )

    @Test
    fun onboardingShot() = shot("onboarding") {
        OnboardingScreen(
            initialServer = "https://speakr.example.com",
            probeResult = ServerProbeResult(
                normalizedUrl = "https://speakr.example.com",
                reachable = true,
                ssoStatus = SsoStatusDto(true, null),
                nativeConfig = NativeAuthConfigDto(
                    passwordLogin = true,
                    ssoEnabled = true,
                    ssoMode = "server_pkce",
                    ssoProviderName = "SSO",
                    ssoTokenExchange = true,
                ),
            ),
            isBusy = false,
            errorMessage = null,
            onProbeServer = {},
            onChangeServer = {},
            onSignInWithToken = { _, _ -> },
            onSignInWithPassword = { _, _, _ -> },
            onSignInWithSso = { _, _ -> },
        )
    }

    @Test
    fun onboardingServerStepShot() {
        if (device != "phone") return
        shot("onboarding-server") {
            OnboardingScreen(
                initialServer = "https://speakr.example.com",
                probeResult = null,
                isBusy = false,
                errorMessage = null,
                onProbeServer = {},
                onChangeServer = {},
                onSignInWithToken = { _, _ -> },
                onSignInWithPassword = { _, _, _ -> },
                onSignInWithSso = { _, _ -> },
            )
        }
    }

    @Test
    fun recordingsHomeShot() = shot("recordings") {
        val layout = LocalAdaptiveLayout.current
        AdaptiveShell(
            selectedTab = SpeakrTab.RECORDINGS,
            onSelectTab = {},
            recorderState = RecorderState(),
            playbackState = PlaybackState(),
            pendingUploadCount = 0,
            onToggleMiniPlayPause = {},
            onCloseMiniPlayer = {},
            onOpenPlayingRecording = {},
        ) {
            if (layout.showTwoPaneListDetail) {
                Row(Modifier.fillMaxSize()) {
                    RecordingsListPane(
                        recordings = sampleRecordings,
                        localUploads = emptyList(),
                        folders = sampleFolders,
                        tags = sampleTags,
                        filter = RecordingFilterState(),
                        semanticHits = emptyList(),
                        semanticEnabled = true,
                        selectedRecordingId = 101L,
                        multiSelection = emptySet(),
                        isSyncing = false,
                        pendingOpCount = 0,
                        unreadNotificationCount = 2,
                        onFilterChange = {},
                        onRunSemanticSearch = {},
                        onSelectRecording = { _, _ -> },
                        onToggleMultiSelect = {},
                        onClearMultiSelect = {},
                        onToggleStar = {},
                        onBatchArchive = {},
                        onBatchDelete = {},
                        onBatchTranscribe = {},
                        onRefresh = {},
                        onRetryUploads = {},
                        onStartRecord = {},
                        modifier = Modifier.weight(layout.listPaneWeight).fillMaxHeight(),
                    )
                    VerticalDivider()
                    RecordingDetailPane(
                        recording = sampleRecordings.first(),
                        detail = sampleDetail,
                        isLoadingDetail = false,
                        playbackState = PlaybackState(recordingId = 101, title = sampleRecordings.first().title, isPlaying = false, positionMs = 24_000, durationMs = 1_842_000),
                        chatTurns = emptyList(),
                        isChatBusy = false,
                        showBackButton = false,
                        isSidebarOpen = true,
                        onToggleSidebar = {},
                        onBack = {},
                        onPlayOrSeek = {},
                        onTogglePlayPause = {},
                        onSeekFraction = {},
                        onSkipSec = {},
                        onSelectSpeed = {},
                        onToggleStar = {},
                        onToggleInbox = {},
                        onToggleArchive = {},
                        onOpenShare = {},
                        onOpenRename = {},
                        onOpenFolders = {},
                        onOpenTags = {},
                        onOpenSpeakers = {},
                        onOpenTranslate = {},
                        onOpenRegenerateSummary = {},
                        onRegenerateTitle = {},
                        onRetranscribe = {},
                        onAutoIdentifySpeakers = {},
                        onDeleteAudioOnly = {},
                        onDeleteRecording = {},
                        onSaveSummary = {},
                        onSaveNotes = {},
                        onSaveTranscriptSegments = {},
                        onSendChat = {},
                        onAddAttachment = {},
                        onDeleteAttachment = {},
                        onOpenAttachment = { _, _ -> },
                        onCopyText = {},
                        modifier = Modifier.weight(1f - layout.listPaneWeight).fillMaxHeight(),
                    )
                }
            } else {
                RecordingsListPane(
                    recordings = sampleRecordings,
                    localUploads = emptyList(),
                    folders = sampleFolders,
                    tags = sampleTags,
                    filter = RecordingFilterState(),
                    semanticHits = emptyList(),
                    semanticEnabled = true,
                    selectedRecordingId = null,
                    multiSelection = emptySet(),
                    isSyncing = false,
                    pendingOpCount = 0,
                    onFilterChange = {},
                    onRunSemanticSearch = {},
                    onSelectRecording = { _, _ -> },
                    onToggleMultiSelect = {},
                    onClearMultiSelect = {},
                    onToggleStar = {},
                    onBatchArchive = {},
                    onBatchDelete = {},
                    onBatchTranscribe = {},
                    onRefresh = {},
                    onRetryUploads = {},
                    onStartRecord = {},
                )
            }
        }
    }

    @Test
    fun foldCollapsedSidebarDetailShot() {
        if (device != "fold-open") return
        shot("detail-expanded") {
            AdaptiveShell(
                selectedTab = SpeakrTab.RECORDINGS,
                onSelectTab = {},
                recorderState = RecorderState(),
                playbackState = PlaybackState(),
                pendingUploadCount = 0,
                onToggleMiniPlayPause = {},
                onCloseMiniPlayer = {},
                onOpenPlayingRecording = {},
            ) {
                RecordingDetailPane(
                    recording = sampleRecordings.first(),
                    detail = sampleDetail,
                    isLoadingDetail = false,
                    playbackState = PlaybackState(recordingId = 101, title = sampleRecordings.first().title, isPlaying = false, positionMs = 24_000, durationMs = 1_842_000),
                    chatTurns = emptyList(),
                    isChatBusy = false,
                    showBackButton = false,
                    isSidebarOpen = false,
                    onToggleSidebar = {},
                    onBack = {},
                    onPlayOrSeek = {},
                    onTogglePlayPause = {},
                    onSeekFraction = {},
                    onSkipSec = {},
                    onSelectSpeed = {},
                    onToggleStar = {},
                    onToggleInbox = {},
                    onToggleArchive = {},
                    onOpenShare = {},
                    onOpenRename = {},
                    onOpenFolders = {},
                    onOpenTags = {},
                    onOpenSpeakers = {},
                    onOpenTranslate = {},
                    onOpenRegenerateSummary = {},
                    onRegenerateTitle = {},
                    onRetranscribe = {},
                    onAutoIdentifySpeakers = {},
                    onDeleteAudioOnly = {},
                    onDeleteRecording = {},
                    onSaveSummary = {},
                    onSaveNotes = {},
                    onSaveTranscriptSegments = {},
                    onSendChat = {},
                    onAddAttachment = {},
                    onDeleteAttachment = {},
                    onOpenAttachment = { _, _ -> },
                    onCopyText = {},
                )
            }
        }
    }

    @Test
    fun phoneDetailShot() {
        if (device != "phone") return
        shot("detail") {
            RecordingDetailPane(
                recording = sampleRecordings.first(),
                detail = sampleDetail,
                isLoadingDetail = false,
                playbackState = PlaybackState(
                    recordingId = 101,
                    title = sampleRecordings.first().title,
                    isPlaying = false,
                    positionMs = 24_000,
                    durationMs = 1_842_000,
                ),
                chatTurns = emptyList(),
                isChatBusy = false,
                showBackButton = true,
                onBack = {},
                onPlayOrSeek = {},
                onTogglePlayPause = {},
                onSeekFraction = {},
                onSkipSec = {},
                onSelectSpeed = {},
                onToggleStar = {},
                onToggleInbox = {},
                onToggleArchive = {},
                onOpenShare = {},
                onOpenRename = {},
                onOpenFolders = {},
                onOpenTags = {},
                onOpenSpeakers = {},
                onOpenTranslate = {},
                onOpenRegenerateSummary = {},
                onRegenerateTitle = {},
                onRetranscribe = {},
                onAutoIdentifySpeakers = {},
                onDeleteAudioOnly = {},
                onDeleteRecording = {},
                onSaveSummary = {},
                onSaveNotes = {},
                onSaveTranscriptSegments = {},
                onSendChat = {},
                onAddAttachment = {},
                onDeleteAttachment = {},
                onOpenAttachment = { _, _ -> },
                onCopyText = {},
            )
        }
    }

    @Test
    fun phoneDetailTranscriptShot() {
        if (device != "phone") return
        compose.setContent {
            SpeakrTheme(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT) {
                Surface(Modifier.fillMaxSize()) {
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        CompositionLocalProvider(
                            LocalAdaptiveLayout provides AdaptiveLayoutState(maxWidth, maxHeight),
                        ) {
                            RecordingDetailPane(
                                recording = sampleRecordings.first(),
                                detail = sampleDetail,
                                isLoadingDetail = false,
                                playbackState = PlaybackState(
                                    recordingId = 101,
                                    title = sampleRecordings.first().title,
                                    isPlaying = true,
                                    positionMs = 24_000,
                                    durationMs = 1_842_000,
                                ),
                                chatTurns = emptyList(),
                                isChatBusy = false,
                                showBackButton = true,
                                onBack = {},
                                onPlayOrSeek = {},
                                onTogglePlayPause = {},
                                onSeekFraction = {},
                                onSkipSec = {},
                                onSelectSpeed = {},
                                onToggleStar = {},
                                onToggleInbox = {},
                                onToggleArchive = {},
                                onOpenShare = {},
                                onOpenRename = {},
                                onOpenFolders = {},
                                onOpenTags = {},
                                onOpenSpeakers = {},
                                onOpenTranslate = {},
                                onOpenRegenerateSummary = {},
                                onRegenerateTitle = {},
                                onRetranscribe = {},
                                onAutoIdentifySpeakers = {},
                                onDeleteAudioOnly = {},
                                onDeleteRecording = {},
                                onSaveSummary = {},
                                onSaveNotes = {},
                                onSaveTranscriptSegments = {},
                                onSendChat = {},
                                onAddAttachment = {},
                                onDeleteAttachment = {},
                                onOpenAttachment = { _, _ -> },
                                onCopyText = {},
                            )
                        }
                    }
                }
            }
        }
        compose.onNodeWithText("Transcript").performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("screenshots/$device-${if (dark) "dark" else "light"}-detail-transcript.png")
    }

    @Test
    fun foldTabletopRecordShot() {
        if (device != "fold-open") return
        compose.setContent {
            SpeakrTheme(themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT) {
                Surface(Modifier.fillMaxSize()) {
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        CompositionLocalProvider(
                            LocalAdaptiveLayout provides AdaptiveLayoutState(
                                widthDp = maxWidth,
                                heightDp = maxHeight,
                                posture = FoldingPosture.Tabletop(hingeHeightPx = 0, isSeparating = true),
                            ),
                        ) {
                            AdaptiveShell(
                                selectedTab = SpeakrTab.RECORD,
                                onSelectTab = {},
                                recorderState = RecorderState(
                                    isRecording = true,
                                    isPaused = false,
                                    elapsedMs = 312_000,
                                    amplitudes = List(40) { i -> (0.18f + 0.75f * kotlin.math.abs(kotlin.math.sin(i * 0.4)).toFloat()) },
                                ),
                                playbackState = PlaybackState(),
                                pendingUploadCount = 0,
                                onToggleMiniPlayPause = {},
                                onCloseMiniPlayer = {},
                                onOpenPlayingRecording = {},
                            ) {
                                RecordScreen(
                                    recorderState = RecorderState(
                                        isRecording = true,
                                        isPaused = false,
                                        elapsedMs = 312_000,
                                        amplitudes = List(40) { i -> (0.18f + 0.75f * kotlin.math.abs(kotlin.math.sin(i * 0.4)).toFloat()) },
                                    ),
                                    folders = sampleFolders,
                                    tags = sampleTags,
                                    localUploads = emptyList(),
                                    title = "Product Architecture Check-in",
                                    notes = "# Agenda\n- Folding phone studio layout\n- API v1 attachments endpoint",
                                    selectedFolderId = 1,
                                    selectedTagIds = setOf(1, 3),
                                    onTitleChange = {},
                                    onNotesChange = {},
                                    onSelectFolder = {},
                                    onToggleTag = {},
                                    onStartRecording = {},
                                    onPauseRecording = {},
                                    onResumeRecording = {},
                                    onStopAndSave = {},
                                    onCancelRecording = {},
                                    onImportAudioFile = {},
                                    onRetryUploads = {},
                                )
                            }
                        }
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/$device-${if (dark) "dark" else "light"}-record-tabletop.png")
    }

    @Test
    fun phoneDetailGeneratingShot() {
        if (device != "phone") return
        shot("detail-generating") {
            RecordingDetailPane(
                recording = sampleRecordings.first(),
                detail = sampleDetail.copy(summaryMarkdown = ""),
                isLoadingDetail = false,
                activeJob = io.github.murtazanasir.speakr.data.api.JobStatusDto(
                    id = 88,
                    recordingId = 101,
                    jobType = "reprocess_summary",
                    jobStatus = "processing",
                    stageDetail = "Summarizing transcript",
                    canCancel = true,
                ),
                onCancelActiveJob = {},
                playbackState = PlaybackState(
                    recordingId = 101,
                    title = sampleRecordings.first().title,
                    isPlaying = false,
                    positionMs = 24_000,
                    durationMs = 1_842_000,
                ),
                chatTurns = emptyList(),
                isChatBusy = false,
                showBackButton = true,
                onBack = {},
                onPlayOrSeek = {},
                onTogglePlayPause = {},
                onSeekFraction = {},
                onSkipSec = {},
                onSelectSpeed = {},
                onToggleStar = {},
                onToggleInbox = {},
                onToggleArchive = {},
                onOpenShare = {},
                onOpenRename = {},
                onOpenFolders = {},
                onOpenTags = {},
                onOpenSpeakers = {},
                onOpenTranslate = {},
                onOpenRegenerateSummary = {},
                onRegenerateTitle = {},
                onRetranscribe = {},
                onAutoIdentifySpeakers = {},
                onDeleteAudioOnly = {},
                onDeleteRecording = {},
                onSaveSummary = {},
                onSaveNotes = {},
                onSaveTranscriptSegments = {},
                onSendChat = {},
                onAddAttachment = {},
                onDeleteAttachment = {},
                onOpenAttachment = { _, _ -> },
                onCopyText = {},
            )
        }
    }

    @Test
    fun recordStudioShot() = shot("record") {
        AdaptiveShell(
            selectedTab = SpeakrTab.RECORD,
            onSelectTab = {},
            recorderState = RecorderState(
                isRecording = true,
                isPaused = false,
                elapsedMs = 312_000,
                amplitudes = List(40) { i -> (0.18f + 0.75f * kotlin.math.abs(kotlin.math.sin(i * 0.4)).toFloat()) },
            ),
            playbackState = PlaybackState(),
            pendingUploadCount = 0,
            onToggleMiniPlayPause = {},
            onCloseMiniPlayer = {},
            onOpenPlayingRecording = {},
        ) {
            RecordScreen(
                recorderState = RecorderState(
                    isRecording = true,
                    isPaused = false,
                    elapsedMs = 312_000,
                    amplitudes = List(40) { i -> (0.18f + 0.75f * kotlin.math.abs(kotlin.math.sin(i * 0.4)).toFloat()) },
                ),
                folders = sampleFolders,
                tags = sampleTags,
                localUploads = emptyList(),
                title = "Product Architecture Check-in",
                notes = "# Agenda\n- Folding phone studio layout\n- API v1 attachments endpoint",
                selectedFolderId = 1,
                selectedTagIds = setOf(1, 3),
                onTitleChange = {},
                onNotesChange = {},
                onSelectFolder = {},
                onToggleTag = {},
                onStartRecording = {},
                onPauseRecording = {},
                onResumeRecording = {},
                onStopAndSave = {},
                onCancelRecording = {},
                onImportAudioFile = {},
                onRetryUploads = {},
            )
        }
    }

    @Test
    fun inquireAmbroseShot() = shot("inquire") {
        AdaptiveShell(
            selectedTab = SpeakrTab.INQUIRE,
            onSelectTab = {},
            recorderState = RecorderState(),
            playbackState = PlaybackState(),
            pendingUploadCount = 0,
            onToggleMiniPlayPause = {},
            onCloseMiniPlayer = {},
            onOpenPlayingRecording = {},
        ) {
            InquireScreen(
                inquireEnabled = true,
                turns = listOf(
                    InquireTurn(ChatMessageDto("user", "What did we decide for the Pixel Fold layout?")),
                    InquireTurn(
                        message = ChatMessageDto(
                            "assistant",
                            "You agreed to use an adaptive two-pane shell [1] and expose attachments and internal sharing over API v1 [2].",
                        ),
                        citations = listOf(
                            ChatCitationDto(n = 1, recordingId = 101, title = "Speakr Android & Foldable UX Kickoff", startTime = 12.0, speaker = "Sam"),
                            ChatCitationDto(n = 2, recordingId = 102, title = "Weekly Homelab & v0.12.5 Release Retro", startTime = 185.0, speaker = "Alex"),
                        ),
                    ),
                ),
                isBusy = false,
                folders = sampleFolders,
                tags = sampleTags,
                recordingTitlesById = sampleRecordings.associate { it.id to it.title },
                scope = "all",
                selectedFolderId = null,
                selectedTagIds = emptySet(),
                onScopeChange = {},
                onFolderChange = {},
                onToggleTag = {},
                onAsk = {},
                onClearChat = {},
                onOpenCitation = { _, _ -> },
            )
        }
    }

    @Test
    fun settingsShot() = shot("settings") {
        AdaptiveShell(
            selectedTab = SpeakrTab.SETTINGS,
            onSelectTab = {},
            recorderState = RecorderState(),
            playbackState = PlaybackState(),
            pendingUploadCount = 0,
            onToggleMiniPlayPause = {},
            onCloseMiniPlayer = {},
            onOpenPlayingRecording = {},
        ) {
            SettingsScreen(
                session = StoredSession(
                    serverUrl = "https://speakr.example.com",
                    token = "spk_test",
                    username = "sam",
                    displayName = "Sam Rivera",
                    email = "sam@example.com",
                ),
                prefs = UserPrefs(),
                capabilities = CapabilitiesDto(
                    speakrVersion = "0.12.5-dev",
                    apiVersion = "1.1",
                    features = JsonObject(
                        mapOf(
                            "inquire" to JsonPrimitive(true),
                            "attachments" to JsonPrimitive(true),
                            "internal_sharing" to JsonPrimitive(true),
                            "voice_identify" to JsonPrimitive(true),
                        ),
                    ),
                ),
                connector = TranscriptionConnectorDto("asr_endpoint", "whisper-large-v3", listOf(JsonPrimitive("whisper-large-v3"))),
                jobs = emptyList(),
                webhooks = emptyList(),
                onThemeModeChange = {},
                onLookStyleChange = {},
                onColorSchemeChange = {},
                onRecordingQualityChange = {},
                onWifiOnlyChange = {},
                onKeepScreenOnChange = {},
                onSilenceWarningChange = {},
                onAutoSummarizeServerChange = {},
                onRetryJob = {},
                onTestWebhook = {},
                onDeleteWebhook = {},
                onRefreshServerInfo = {},
                onSignOut = {},
            )
        }
    }
}

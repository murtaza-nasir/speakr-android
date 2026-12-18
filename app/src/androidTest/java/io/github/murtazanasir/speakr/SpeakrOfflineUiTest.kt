package io.github.murtazanasir.speakr

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.murtazanasir.speakr.data.api.ChatCitationDto
import io.github.murtazanasir.speakr.data.api.ChatMessageDto
import io.github.murtazanasir.speakr.data.api.JobStatusDto
import io.github.murtazanasir.speakr.data.api.TagDto
import io.github.murtazanasir.speakr.data.api.TranscriptResponseDto
import io.github.murtazanasir.speakr.data.api.TranscriptSegmentDto
import io.github.murtazanasir.speakr.data.repo.PlaybackState
import io.github.murtazanasir.speakr.data.repo.RecordingDetail
import io.github.murtazanasir.speakr.data.repo.RecordingItem
import io.github.murtazanasir.speakr.ui.inquire.AmbroseChatPane
import io.github.murtazanasir.speakr.ui.inquire.AmbroseChatTurn
import io.github.murtazanasir.speakr.ui.look.SpeakrTheme
import io.github.murtazanasir.speakr.ui.look.ThemeMode
import io.github.murtazanasir.speakr.ui.recordings.RecordingDetailPane
import io.github.murtazanasir.speakr.ui.recordings.SpeakerIdentificationSheet
import io.github.murtazanasir.speakr.ui.shell.AdaptiveLayoutState
import io.github.murtazanasir.speakr.ui.shell.LocalAdaptiveLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Deterministic Compose instrumentation tests that run directly on any connected Android device
 * or CI emulator without modifying real user sessions or requiring server state.
 */
@RunWith(AndroidJUnit4::class)
class SpeakrOfflineUiTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Composable
    private fun TestHost(content: @Composable () -> Unit) {
        SpeakrTheme(themeMode = ThemeMode.LIGHT) {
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

    private fun sampleRecording() = RecordingItem(
        id = 101L,
        title = "Weekly Architecture Sync",
        status = "completed",
        audioDuration = 600.0,
        fileSize = 4_200_000L,
        createdAt = "2026-12-17T10:00:00Z",
        updatedAt = "2026-12-17T10:15:00Z",
        meetingDate = "2026-12-17T10:00:00Z",
        participants = "Murtaza, Alex",
        folderId = 1L,
        folderName = "Engineering",
        folderColor = "#10B981",
        tags = listOf(TagDto(1L, "Mobile", "#2563EB")),
        hasTranscription = true,
        hasSummary = true,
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
        summaryPreview = "Initial preview.",
    )

    private fun sampleDetail(summary: String = "") = RecordingDetail(
        recordingId = 101L,
        transcript = TranscriptResponseDto(
            segments = listOf(
                TranscriptSegmentDto(0, "SPEAKER_00", "First line from the kickoff meeting.", 0.0, 8.0),
                TranscriptSegmentDto(1, "SPEAKER_00", "Second line about collapsible sidebars.", 8.5, 16.0),
                TranscriptSegmentDto(2, "SPEAKER_01", "Confirmed, live summary auto-refresh is ready.", 17.0, 25.0),
            ),
        ),
        translatedTranscript = null,
        summaryMarkdown = summary,
        notesMarkdown = "Existing note",
        peaks = List(40) { 0.4f },
        events = emptyList(),
        attachments = emptyList(),
    )

    @Test
    fun summaryLiveGenerationBannerTransitionsCleanlyToFreshSummaryInPlace() {
        var activeJob by mutableStateOf<JobStatusDto?>(
            JobStatusDto(
                id = 77L,
                recordingId = 101L,
                jobType = "reprocess_summary",
                jobStatus = "processing",
                stageDetail = "Summarizing transcript",
                canCancel = true,
            ),
        )
        var detail by mutableStateOf(sampleDetail(summary = ""))
        var cancelledJobId: Long? = null

        compose.setContent {
            TestHost {
                RecordingDetailPane(
                    recording = sampleRecording(),
                    detail = detail,
                    isLoadingDetail = false,
                    activeJob = activeJob,
                    onCancelActiveJob = { cancelledJobId = it },
                    playbackState = PlaybackState(recordingId = 101L, positionMs = 10_000L, durationMs = 600_000L),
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

        // While queued/processing: banner, cancel button, disabled button, and inline card appear
        compose.onNodeWithText("Generating AI summary").assertIsDisplayed()
        compose.onAllNodesWithText("Summarizing transcript").onFirst().assertIsDisplayed()
        compose.onNodeWithText("Generating…").assertIsDisplayed().assertIsNotEnabled()
        compose.onNodeWithText("Cancel").assertIsDisplayed().performClick()
        assertEquals(77L, cancelledJobId)

        // Job finishes & Room pushes updated summary without navigating away
        compose.runOnUiThread {
            activeJob = null
            detail = sampleDetail(summary = "### Key Outcomes\n\nLive summary refreshed automatically.")
        }
        compose.waitForIdle()

        compose.onNodeWithText("Generating AI summary").assertDoesNotExist()
        compose.onNodeWithText("Regenerate").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("Live summary refreshed automatically.", substring = true).assertIsDisplayed()
    }

    @Test
    fun transcriptEditModeAndFindFilterWorkEndToEnd() {
        var savedSegments: List<TranscriptSegmentDto>? = null

        compose.setContent {
            TestHost {
                RecordingDetailPane(
                    recording = sampleRecording(),
                    detail = sampleDetail(summary = "Ready summary"),
                    isLoadingDetail = false,
                    playbackState = PlaybackState(recordingId = 101L, positionMs = 10_000L, durationMs = 600_000L),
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
                    onSaveTranscriptSegments = { savedSegments = it },
                    onSendChat = {},
                    onAddAttachment = {},
                    onDeleteAttachment = {},
                    onOpenAttachment = { _, _ -> },
                    onCopyText = {},
                )
            }
        }

        // Open Transcript tab (if not already rendered in wide split mode)
        if (compose.onAllNodesWithText("Transcript").fetchSemanticsNodes().isNotEmpty()) {
            compose.onAllNodesWithText("Transcript").onFirst().performClick()
            compose.waitForIdle()
        }

        compose.onNodeWithText("First line from the kickoff meeting.").assertIsDisplayed()

        // Toggle Edit mode -> tap a segment -> edit -> Save
        compose.onNodeWithText("Edit").performClick()
        compose.onNodeWithText("Edit mode — tap any line to edit text").assertIsDisplayed()
        compose.onNodeWithText("First line from the kickoff meeting.").performClick()
        compose.onNodeWithText("First line from the kickoff meeting.")
            .performTextReplacement("Updated kickoff sentence.")
        compose.onNodeWithText("Save").performClick()
        compose.waitForIdle()

        assertTrue(savedSegments != null)
        assertEquals("Updated kickoff sentence.", savedSegments!!.first().text)

        // Exit edit mode & test Find filter
        compose.onAllNodesWithText("Done").onFirst().performClick()
        compose.onNodeWithContentDescription("Find & replace").performScrollTo().performClick()
        compose.onNodeWithText("Find words or speaker...").performTextInput("sidebars")
        compose.onNodeWithText("1 hit").assertIsDisplayed()
        compose.onNodeWithText("Second line about collapsible sidebars.").assertIsDisplayed()
    }

    @Test
    fun notesTimestampInsertPreviewAndSaveWork() {
        var savedNotes: String? = null

        compose.setContent {
            TestHost {
                RecordingDetailPane(
                    recording = sampleRecording(),
                    detail = sampleDetail(summary = "Ready summary"),
                    isLoadingDetail = false,
                    playbackState = PlaybackState(recordingId = 101L, positionMs = 24_000L, durationMs = 600_000L),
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
                    onSaveNotes = { savedNotes = it },
                    onSaveTranscriptSegments = {},
                    onSendChat = {},
                    onAddAttachment = {},
                    onDeleteAttachment = {},
                    onOpenAttachment = { _, _ -> },
                    onCopyText = {},
                )
            }
        }

        compose.onNodeWithText("Notes").performClick()
        compose.onNodeWithText("0:24").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithText("Preview").performClick()
        compose.onNodeWithText("[0:24]", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Save").performClick()

        assertTrue(savedNotes?.contains("[0:24]") == true)
    }

    @Test
    fun ambroseCitationsRenderNumberedCardsAndJumpToTimestamp() {
        var openedTarget: Pair<Long?, Double?>? = null
        val turns = listOf(
            AmbroseChatTurn(ChatMessageDto("user", "What did we agree on?")),
            AmbroseChatTurn(
                message = ChatMessageDto(
                    "assistant",
                    "We agreed on collapsible sidebars [[rec:101@12]] for foldables.",
                ),
                citations = listOf(
                    ChatCitationDto(
                        recordingId = 101L,
                        recordingTitle = "Weekly Architecture Sync",
                        startTime = 12.0,
                    ),
                ),
            ),
        )

        compose.setContent {
            TestHost {
                AmbroseChatPane(
                    turns = turns,
                    isBusy = false,
                    recordingTitlesById = mapOf(101L to "Weekly Architecture Sync"),
                    emptyTitle = "Ask Ambrose",
                    emptySubtitle = "Ask across recordings",
                    starterPrompts = emptyList(),
                    busyLabel = "Thinking...",
                    inputPlaceholder = "Ask Ambrose...",
                    onSend = {},
                    onClickCitation = { citation ->
                        openedTarget = citation.recordingId to citation.startSec
                    },
                )
            }
        }

        compose.onNodeWithText("SOURCES (1)").assertIsDisplayed()
        compose.onNodeWithText("Weekly Architecture Sync").assertIsDisplayed().performClick()
        assertEquals(101L to 12.0, openedTarget)
    }

    @Test
    fun detailSidebarToggleFlipsBetweenCollapseAndExpand() {
        var isSidebarOpen by mutableStateOf(true)

        compose.setContent {
            TestHost {
                RecordingDetailPane(
                    recording = sampleRecording(),
                    detail = sampleDetail(summary = "Summary"),
                    isLoadingDetail = false,
                    playbackState = PlaybackState(),
                    chatTurns = emptyList(),
                    isChatBusy = false,
                    showBackButton = false,
                    isSidebarOpen = isSidebarOpen,
                    onToggleSidebar = { isSidebarOpen = !isSidebarOpen },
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

        compose.onNodeWithContentDescription("Collapse sidebar").assertIsDisplayed().performClick()
        compose.onNodeWithContentDescription("Expand sidebar").assertIsDisplayed().performClick()
        compose.onNodeWithContentDescription("Collapse sidebar").assertIsDisplayed()
    }

    @Test
    fun speakerIdentificationSheetAppliesMappingAndRegenerateFlag() {
        var appliedMap: Map<String, String>? = null
        var appliedRegen: Boolean? = null

        compose.setContent {
            TestHost {
                SpeakerIdentificationSheet(
                    segments = sampleDetail().transcript!!.segments,
                    knownSpeakers = emptyList(),
                    currentUserDisplayName = "Murtaza",
                    voiceSuggestions = emptyMap(),
                    aiSuggestions = mapOf("SPEAKER_00" to "Murtaza", "SPEAKER_01" to "Alex"),
                    isRunningAi = false,
                    initialSelectedSpeaker = "SPEAKER_00",
                    onRunAiIdentify = {},
                    onPlaySampleAt = {},
                    onApply = { map, regen ->
                        appliedMap = map
                        appliedRegen = regen
                    },
                    onDismiss = {},
                )
            }
        }

        compose.onNodeWithText("Identify Speakers").assertIsDisplayed()
        compose.onNodeWithText("Regenerate AI summary with updated speaker names").performClick()
        compose.onNodeWithText("Save Speakers").performClick()

        assertEquals(mapOf("SPEAKER_00" to "Murtaza", "SPEAKER_01" to "Alex"), appliedMap)
        assertEquals(true, appliedRegen)
    }
}

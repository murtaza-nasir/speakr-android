package io.github.murtazanasir.speakr.ui.recordings

import android.graphics.SurfaceTexture
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VideocamOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.murtazanasir.speakr.data.api.JobStatusDto
import io.github.murtazanasir.speakr.data.api.TranscriptSegmentDto
import io.github.murtazanasir.speakr.data.repo.PlaybackState
import io.github.murtazanasir.speakr.data.repo.RecordingDetail
import io.github.murtazanasir.speakr.data.repo.RecordingItem
import io.github.murtazanasir.speakr.data.repo.isRecordingProcessingStatus
import io.github.murtazanasir.speakr.data.repo.jobActiveVerb
import io.github.murtazanasir.speakr.ui.inquire.AmbroseChatTurn
import androidx.compose.foundation.clickable
import io.github.murtazanasir.speakr.ui.look.HorizontalScrollFadeRow
import io.github.murtazanasir.speakr.ui.look.MonoTextStyle
import io.github.murtazanasir.speakr.ui.look.SidebarToggleButton
import io.github.murtazanasir.speakr.ui.look.SpeakerPill
import io.github.murtazanasir.speakr.ui.look.SpeakrCard
import io.github.murtazanasir.speakr.ui.look.SpeakrColors
import io.github.murtazanasir.speakr.ui.look.SpeakrTopBar
import io.github.murtazanasir.speakr.ui.look.WaveformScrubber
import io.github.murtazanasir.speakr.ui.look.formatDuration
import io.github.murtazanasir.speakr.ui.look.speakrLook
import io.github.murtazanasir.speakr.ui.shell.LocalAdaptiveLayout

enum class DetailTab(val label: String) {
    SUMMARY("Summary"),
    TRANSCRIPT("Transcript"),
    NOTES("Notes"),
    CHAT("Ambrose"),
    STATS("Stats"),
    EVENTS("Events"),
    ATTACHMENTS("Files"),
    DETAILS("Details"),
}

/**
 * Opens directly on Transcript when a recording has no summary yet,
 * and on Summary when one is already available.
 */
fun defaultDetailTab(hasSummary: Boolean): DetailTab =
    if (hasSummary) DetailTab.SUMMARY else DetailTab.TRANSCRIPT

typealias RecordingChatTurn = AmbroseChatTurn

@Composable
fun RecordingDetailPane(
    recording: RecordingItem,
    detail: RecordingDetail?,
    isLoadingDetail: Boolean,
    activeJob: JobStatusDto? = null,
    onCancelActiveJob: ((Long) -> Unit)? = null,
    playbackState: PlaybackState,
    positionMsFlow: StateFlow<Long>? = null,
    chatTurns: List<RecordingChatTurn>,
    isChatBusy: Boolean,
    showBackButton: Boolean,
    isSidebarOpen: Boolean = true,
    onToggleSidebar: (() -> Unit)? = null,
    onBack: () -> Unit,
    onPlayOrSeek: (Double?) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onSkipSec: (Int) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onAttachVideoSurface: (Surface?) -> Unit = {},
    onDetachVideoSurface: (Surface?) -> Unit = {},
    onToggleStar: () -> Unit,
    onToggleInbox: () -> Unit,
    onToggleArchive: () -> Unit,
    onOpenShare: () -> Unit,
    onOpenRename: () -> Unit,
    onOpenFolders: () -> Unit,
    onOpenTags: () -> Unit,
    onOpenSpeakers: (String?) -> Unit,
    onOpenTranslate: () -> Unit,
    onOpenRegenerateSummary: () -> Unit,
    onRegenerateTitle: () -> Unit,
    onRetranscribe: () -> Unit,
    onAutoIdentifySpeakers: () -> Unit,
    onDeleteAudioOnly: () -> Unit,
    onDeleteRecording: () -> Unit,
    onSaveSummary: (String) -> Unit,
    onSaveNotes: (String) -> Unit,
    onSaveTranscriptSegments: (List<TranscriptSegmentDto>) -> Unit,
    onSendChat: (String) -> Unit,
    onOpenCitationRecording: (Long, Double?) -> Unit = { _, _ -> },
    recordingTitlesById: Map<Long, String> = emptyMap(),
    onAddAttachment: () -> Unit,
    onDeleteAttachment: (String) -> Unit,
    onOpenAttachment: (String, String) -> Unit,
    onOpenExportTranscript: () -> Unit = {},
    onDeleteEvent: (Long) -> Unit = {},
    onUpdateMetadata: (meetingDate: String?, participants: String?) -> Unit = { _, _ -> },
    onResetStatus: () -> Unit = {},
    onCopyText: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val layout = LocalAdaptiveLayout.current
    val palette = speakrLook.palette
    val initiallyHasSummary = recording.hasSummary || !detail?.summaryMarkdown.isNullOrBlank()
    var selectedTab by rememberSaveable(recording.id) {
        mutableStateOf(defaultDetailTab(initiallyHasSummary))
    }
    var showOverflow by remember { mutableStateOf(false) }
    var videoVisible by rememberSaveable(recording.id) { mutableStateOf(true) }
    var videoFullscreen by remember(recording.id) { mutableStateOf(false) }

    val isThisPlaying = playbackState.recordingId == recording.id
    val hasVideo = recording.showsVideoMark

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        // Canonical 64 dp Detail Top App Bar (aligned seamlessly with RecordingsListPane search bar)
        SpeakrTopBar(
            title = recording.title,
            subtitle = buildString {
                append(formatShortDate(recording.meetingDate ?: recording.createdAt))
                recording.audioDuration?.let { append(" · ${formatDuration(it)}") }
                recording.folderName?.let { append(" · $it") }
            },
            compactTitle = true,
            navigationIcon = when {
                showBackButton -> ({
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                })
                onToggleSidebar != null -> ({
                    SidebarToggleButton(
                        isSidebarOpen = isSidebarOpen,
                        onClick = onToggleSidebar,
                    )
                })
                else -> null
            },
            actions = {
                if (layout.showTwoPaneListDetail) {
                    IconButton(onClick = onToggleInbox) {
                        Icon(
                            if (recording.isInbox) Icons.Filled.Inbox else Icons.Outlined.Inbox,
                            contentDescription = if (recording.isInbox) "Mark as read" else "Move to inbox",
                            tint = if (recording.isInbox) palette.info else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = onToggleStar) {
                    Icon(
                        if (recording.isHighlighted) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = if (recording.isHighlighted) "Unstar" else "Star",
                        tint = if (recording.isHighlighted) palette.star else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onOpenShare) {
                    Icon(Icons.Outlined.Share, contentDescription = "Share")
                }
                Box {
                    IconButton(onClick = { showOverflow = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "More actions")
                    }
                    DropdownMenu(expanded = showOverflow, onDismissRequest = { showOverflow = false }) {
                        // Group 1: Status & Triage
                        DropdownMenuItem(
                            text = { Text(if (recording.isInbox) "Mark as read" else "Move to inbox") },
                            leadingIcon = {
                                Icon(
                                    if (recording.isInbox) Icons.Filled.Inbox else Icons.Outlined.Inbox,
                                    null,
                                    tint = if (recording.isInbox) palette.info else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            onClick = { showOverflow = false; onToggleInbox() },
                        )
                        DropdownMenuItem(
                            text = { Text(if (recording.isArchived) "Unarchive" else "Archive") },
                            leadingIcon = { Icon(Icons.Outlined.Archive, null) },
                            onClick = { showOverflow = false; onToggleArchive() },
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Group 2: Organize & Title
                        DropdownMenuItem(
                            text = { Text("Move to folder") },
                            leadingIcon = { Icon(Icons.Outlined.Folder, null) },
                            onClick = { showOverflow = false; onOpenFolders() },
                        )
                        DropdownMenuItem(
                            text = { Text("Edit tags") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Label, null) },
                            onClick = { showOverflow = false; onOpenTags() },
                        )
                        DropdownMenuItem(
                            text = { Text("Rename title") },
                            leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                            onClick = { showOverflow = false; onOpenRename() },
                        )
                        DropdownMenuItem(
                            text = { Text("Regenerate AI title") },
                            leadingIcon = { Icon(Icons.Outlined.AutoAwesome, null) },
                            onClick = { showOverflow = false; onRegenerateTitle() },
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Group 3: Transcript & Processing
                        DropdownMenuItem(
                            text = { Text("Identify speakers") },
                            leadingIcon = { Icon(Icons.Outlined.RecordVoiceOver, null) },
                            onClick = { showOverflow = false; onOpenSpeakers(null) },
                        )
                        DropdownMenuItem(
                            text = { Text("Translate transcript") },
                            leadingIcon = { Icon(Icons.Outlined.Translate, null) },
                            onClick = { showOverflow = false; onOpenTranslate() },
                        )
                        if (!recording.audioDeleted) {
                            DropdownMenuItem(
                                text = { Text("Re-transcribe audio") },
                                leadingIcon = { Icon(Icons.Outlined.GraphicEq, null) },
                                onClick = { showOverflow = false; onRetranscribe() },
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Group 4: Destructive
                        if (!recording.audioDeleted) {
                            DropdownMenuItem(
                                text = { Text("Delete audio (keep transcript)") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.VolumeOff, null) },
                                onClick = { showOverflow = false; onDeleteAudioOnly() },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Delete recording", color = palette.danger) },
                            leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = palette.danger) },
                            onClick = { showOverflow = false; onDeleteRecording() },
                        )
                    }
                }
            },
        )

        // Compact-phone Inbox triage strip: keeps the top bar uncluttered while making new
        // recordings unmistakable and one-tap to mark as read.
        AnimatedVisibility(
            visible = !layout.showTwoPaneListDetail && recording.isInbox,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.infoContainer.copy(alpha = 0.7f))
                        .padding(start = 14.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Filled.Inbox,
                        contentDescription = null,
                        tint = palette.info,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "In Inbox",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.onInfoContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = onToggleInbox,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    ) {
                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp), tint = palette.info)
                        Spacer(Modifier.width(4.dp))
                        Text("Mark as read", color = palette.info, style = MaterialTheme.typography.labelMedium)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        // Live processing banner whenever this recording has a queued/active job
        LiveProcessingBanner(
            activeJob = activeJob,
            recordingStatus = recording.status,
            onCancelJob = onCancelActiveJob,
        )

        // Sticky audio player: automatically collapses to a compact 1-line strip while the
        // soft keyboard is visible so Notes & Summary editing gets maximum vertical writing space.
        val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        if (recording.audioDeleted) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.VolumeOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Audio removed · Transcript and summary preserved",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        } else {
            val segments = detail?.transcript?.segments.orEmpty()
            val durationFallback = recording.audioDuration?.takeIf { it > 0.0 }
                ?: segments.lastOrNull()?.endSec?.takeIf { it > 0.0 }
                ?: 0.0
            val speakerIndexMap = remember(segments) {
                SpeakrColors.speakerIndex(segments.mapNotNull { it.speaker })
            }
            if (imeVisible) {
                CompactInlineAudioStrip(
                    isThisPlaying = isThisPlaying,
                    playbackState = playbackState,
                    positionMsFlow = positionMsFlow,
                    durationFallbackSec = durationFallback,
                    onPlayOrToggle = {
                        if (isThisPlaying) onTogglePlayPause() else onPlayOrSeek(null)
                    },
                )
            } else {
                AudioPlayerCard(
                    peaks = detail?.peaks.orEmpty(),
                    segments = segments,
                    speakerIndexMap = speakerIndexMap,
                    isThisPlaying = isThisPlaying,
                    playbackState = playbackState,
                    positionMsFlow = positionMsFlow,
                    durationFallbackSec = durationFallback,
                    isVideo = hasVideo,
                    videoVisible = videoVisible,
                    videoFullscreen = videoFullscreen,
                    isWideLayout = layout.showTwoPaneListDetail,
                    onToggleVideoVisible = { videoVisible = !videoVisible },
                    onOpenVideoFullscreen = {
                        videoVisible = true
                        videoFullscreen = true
                        if (!isThisPlaying) onPlayOrSeek(null)
                    },
                    onAttachVideoSurface = onAttachVideoSurface,
                    onDetachVideoSurface = onDetachVideoSurface,
                    onPlayOrToggle = {
                        if (isThisPlaying) onTogglePlayPause() else onPlayOrSeek(null)
                    },
                    onSeekFraction = { frac ->
                        if (isThisPlaying) onSeekFraction(frac)
                        else onPlayOrSeek(durationFallback * frac)
                    },
                    onSkipSec = onSkipSec,
                    onSelectSpeed = onSelectSpeed,
                    onTapSpeaker = { spk -> onOpenSpeakers(spk) },
                )
            }

            if (hasVideo && videoFullscreen) {
                FullscreenVideoDialog(
                    title = recording.title,
                    segments = segments,
                    speakerIndexMap = speakerIndexMap,
                    isThisPlaying = isThisPlaying,
                    playbackState = playbackState,
                    positionMsFlow = positionMsFlow,
                    durationFallbackSec = durationFallback,
                    onAttachVideoSurface = onAttachVideoSurface,
                    onDetachVideoSurface = onDetachVideoSurface,
                    onPlayOrToggle = {
                        if (isThisPlaying) onTogglePlayPause() else onPlayOrSeek(null)
                    },
                    onSeekFraction = { frac ->
                        if (isThisPlaying) onSeekFraction(frac)
                        else onPlayOrSeek(durationFallback * frac)
                    },
                    onSkipSec = onSkipSec,
                    onSelectSpeed = onSelectSpeed,
                    onDismiss = { videoFullscreen = false },
                )
            }
        }

        val renderTabBody: @Composable (DetailTab) -> Unit = { tab ->
            DetailTabBody(
                tab = tab,
                recording = recording,
                detail = detail,
                isLoading = isLoadingDetail,
                activeJob = activeJob,
                isThisPlaying = isThisPlaying,
                fallbackPlaybackMs = playbackState.positionMs,
                positionMsFlow = positionMsFlow,
                chatTurns = chatTurns,
                isChatBusy = isChatBusy,
                onSeekToSec = { onPlayOrSeek(it) },
                onSaveSummary = onSaveSummary,
                onOpenRegenerateSummary = onOpenRegenerateSummary,
                onSaveNotes = onSaveNotes,
                onSaveSegments = onSaveTranscriptSegments,
                onOpenSpeakers = onOpenSpeakers,
                onAutoIdentifySpeakers = onAutoIdentifySpeakers,
                onSendChat = onSendChat,
                onOpenCitationRecording = onOpenCitationRecording,
                recordingTitlesById = recordingTitlesById,
                onAddAttachment = onAddAttachment,
                onDeleteAttachment = onDeleteAttachment,
                onOpenAttachment = onOpenAttachment,
                onOpenExportTranscript = onOpenExportTranscript,
                onDeleteEvent = onDeleteEvent,
                onUpdateMetadata = onUpdateMetadata,
                onResetStatus = onResetStatus,
                onOpenReprocess = onRetranscribe,
                onOpenFolders = onOpenFolders,
                onOpenTags = onOpenTags,
                onCopyText = onCopyText,
            )
        }

        // Reactively unlock Split Transcript + Summary/Notes whenever the detail pane has >= 660dp
        // (automatically triggers on tablets AND on unfolded Pixel 9 Pro Fold when the list sidebar collapses!)
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val useSplitPanels = layout.showSplitDetailPanels || maxWidth >= 660.dp
            if (useSplitPanels) {
                val rightTabs = DetailTab.entries.filter { it != DetailTab.TRANSCRIPT }
                val activeRightTab = if (selectedTab == DetailTab.TRANSCRIPT) DetailTab.SUMMARY else selectedTab
                Row(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.weight(0.52f).fillMaxHeight()) {
                        renderTabBody(DetailTab.TRANSCRIPT)
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Column(modifier = Modifier.weight(0.48f).fillMaxHeight()) {
                        DetailTabStrip(
                            tabs = rightTabs,
                            selectedTab = activeRightTab,
                            detail = detail,
                            onSelectTab = { selectedTab = it },
                        )
                        renderTabBody(activeRightTab)
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    DetailTabStrip(
                        tabs = DetailTab.entries,
                        selectedTab = selectedTab,
                        detail = detail,
                        onSelectTab = { selectedTab = it },
                    )
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        renderTabBody(selectedTab)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailTabStrip(
    tabs: List<DetailTab>,
    selectedTab: DetailTab,
    detail: RecordingDetail?,
    onSelectTab: (DetailTab) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        HorizontalScrollFadeRow(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            fadeColor = MaterialTheme.colorScheme.surface,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            tabs.forEach { tab ->
                val isSelected = selectedTab == tab
                Column(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Text(
                        text = tabLabelWithBadge(tab, detail),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .width(if (isSelected) 36.dp else 0.dp)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

private fun tabLabelWithBadge(tab: DetailTab, detail: RecordingDetail?): String = when (tab) {
    DetailTab.EVENTS -> {
        val c = detail?.events?.size ?: 0
        if (c > 0) "${tab.label} ($c)" else tab.label
    }
    DetailTab.ATTACHMENTS -> {
        val c = detail?.attachments?.size ?: 0
        if (c > 0) "${tab.label} ($c)" else tab.label
    }
    else -> tab.label
}

@Composable
private fun CompactInlineAudioStrip(
    isThisPlaying: Boolean,
    playbackState: PlaybackState,
    positionMsFlow: StateFlow<Long>?,
    durationFallbackSec: Double,
    onPlayOrToggle: () -> Unit,
) {
    val livePosMs = if (isThisPlaying) {
        positionMsFlow?.collectAsState()?.value ?: playbackState.positionMs
    } else {
        0L
    }
    val posSec = if (isThisPlaying) livePosMs / 1000.0 else 0.0
    val totalSec = if (isThisPlaying && playbackState.durationMs > 0) {
        playbackState.durationMs / 1000.0
    } else {
        durationFallbackSec
    }
    val progress = if (totalSec > 0.0) (posSec / totalSec).toFloat().coerceIn(0f, 1f) else 0f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        IconButton(onClick = onPlayOrToggle, modifier = Modifier.size(30.dp)) {
            Icon(
                imageVector = if (isThisPlaying && playbackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (isThisPlaying && playbackState.isPlaying) "Pause" else "Play",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .weight(1f)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp)),
        )
        Text(
            text = "${formatDuration(posSec)} / ${formatDuration(totalSec)}",
            style = MaterialTheme.typography.labelSmall.merge(MonoTextStyle),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun AudioPlayerCard(
    peaks: List<Float>,
    segments: List<TranscriptSegmentDto>,
    speakerIndexMap: Map<String, Int>,
    isThisPlaying: Boolean,
    playbackState: PlaybackState,
    positionMsFlow: StateFlow<Long>?,
    durationFallbackSec: Double,
    isVideo: Boolean,
    videoVisible: Boolean,
    videoFullscreen: Boolean,
    isWideLayout: Boolean,
    onToggleVideoVisible: () -> Unit,
    onOpenVideoFullscreen: () -> Unit,
    onAttachVideoSurface: (Surface?) -> Unit,
    onDetachVideoSurface: (Surface?) -> Unit,
    onPlayOrToggle: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onSkipSec: (Int) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onTapSpeaker: (String) -> Unit,
) {
    val livePosMs = if (isThisPlaying) {
        positionMsFlow?.collectAsState()?.value ?: playbackState.positionMs
    } else {
        0L
    }
    val progress = if (isThisPlaying && playbackState.durationMs > 0) {
        (livePosMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val posSec = if (isThisPlaying) livePosMs / 1000.0 else 0.0
    val totalSec = if (isThisPlaying && playbackState.durationMs > 0) {
        playbackState.durationMs / 1000.0
    } else {
        durationFallbackSec
    }
    val activeSpeaker = remember(segments, isThisPlaying, posSec) {
        if (!isThisPlaying) null
        else {
            val idx = findActiveSegmentIndex(segments, posSec)
            segments.getOrNull(idx)?.speaker?.takeIf { it.isNotBlank() }
        }
    }
    val activeSpeakerColorIndex = activeSpeaker?.let { speakerIndexMap[it] } ?: 0
    var showSpeedMenu by remember { mutableStateOf(false) }
    val speedOptions = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f)

    SpeakrCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    ) {
        // Top strip: active speaker pill + video controls (when video) + elapsed / total clock
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (!activeSpeaker.isNullOrBlank()) {
                SpeakerPill(
                    name = activeSpeaker,
                    colorIndex = activeSpeakerColorIndex,
                    onClick = { onTapSpeaker(activeSpeaker) },
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        if (isVideo) Icons.Outlined.Videocam else Icons.Outlined.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = when {
                            isThisPlaying && playbackState.isPlaying -> "Playing"
                            isVideo -> "Video"
                            else -> "Audio"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (isVideo) {
                    IconButton(
                        onClick = onToggleVideoVisible,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = if (videoVisible) Icons.Outlined.Videocam else Icons.Outlined.VideocamOff,
                            contentDescription = if (videoVisible) "Hide video" else "Show video",
                            tint = if (videoVisible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onOpenVideoFullscreen,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Fullscreen,
                            contentDescription = "Fullscreen video",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Text(
                    text = "${formatDuration(posSec)} / ${formatDuration(totalSec)}",
                    style = MaterialTheme.typography.labelMedium.merge(MonoTextStyle).copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        AnimatedVisibility(
            visible = isVideo && videoVisible && !videoFullscreen,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column {
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = if (isWideLayout) 250.dp else 210.dp)
                        .clip(speakrLook.fieldShape)
                        .background(Color.Black)
                        .clickable { onPlayOrToggle() },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isThisPlaying) {
                        VideoSurfaceBox(
                            onAttachSurface = onAttachVideoSurface,
                            onDetachSurface = onDetachVideoSurface,
                            modifier = Modifier
                                .aspectRatio(playbackState.videoAspectRatio, matchHeightConstraintsFirst = true)
                                .fillMaxSize(),
                        )
                        if (playbackState.isBuffering) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                strokeWidth = 2.5.dp,
                                color = Color.White,
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.16f),
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Filled.PlayArrow,
                                            contentDescription = "Play video",
                                            tint = Color.White,
                                            modifier = Modifier.size(28.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = "Tap to play video",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.78f),
                                )
                            }
                        }
                    }
                    Surface(
                        onClick = onOpenVideoFullscreen,
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .size(32.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Outlined.Fullscreen,
                                contentDescription = "Fullscreen video",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Tonal waveform well
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(speakrLook.fieldShape)
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            WaveformScrubber(
                peaks = peaks,
                progress = progress,
                onSeek = onSeekFraction,
                barHeight = 34.dp,
            )
        }

        Spacer(Modifier.height(8.dp))

        // Transport bar: Speed pill | -10s  [Play/Pause]  +10s | Remaining
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box {
                Surface(
                    onClick = { showSpeedMenu = true },
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Outlined.Speed, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "${playbackState.speed}x",
                            style = MaterialTheme.typography.labelMedium.merge(MonoTextStyle).copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                DropdownMenu(expanded = showSpeedMenu, onDismissRequest = { showSpeedMenu = false }) {
                    speedOptions.forEach { spd ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "${spd}x",
                                    fontWeight = if (kotlin.math.abs(playbackState.speed - spd) < 0.01f) FontWeight.Bold else FontWeight.Normal,
                                    color = if (kotlin.math.abs(playbackState.speed - spd) < 0.01f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                            },
                            onClick = {
                                showSpeedMenu = false
                                onSelectSpeed(spd)
                            },
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    onClick = { onSkipSec(-10) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Replay10, contentDescription = "Back 10s", modifier = Modifier.size(20.dp))
                    }
                }
                Surface(
                    onClick = onPlayOrToggle,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isThisPlaying && playbackState.isBuffering) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(
                                imageVector = if (isThisPlaying && playbackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isThisPlaying && playbackState.isPlaying) "Pause" else "Play",
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }
                Surface(
                    onClick = { onSkipSec(10) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Forward10, contentDescription = "Forward 10s", modifier = Modifier.size(20.dp))
                    }
                }
            }

            val remainingSec = (totalSec - posSec).coerceAtLeast(0.0)
            Text(
                text = "-${formatDuration(remainingSec)}",
                style = MaterialTheme.typography.labelSmall.merge(MonoTextStyle),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (isThisPlaying && !playbackState.error.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = playbackState.error,
                style = MaterialTheme.typography.bodySmall,
                color = speakrLook.palette.danger,
            )
        }
    }
}

@Composable
private fun VideoSurfaceBox(
    onAttachSurface: (Surface?) -> Unit,
    onDetachSurface: (Surface?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeSurface = remember { arrayOfNulls<Surface>(1) }
    DisposableEffect(Unit) {
        onDispose {
            activeSurface[0]?.let { s ->
                onDetachSurface(s)
                runCatching { s.release() }
                activeSurface[0] = null
            }
        }
    }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = true
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                        activeSurface[0]?.let { old ->
                            onDetachSurface(old)
                            runCatching { old.release() }
                        }
                        val surface = Surface(st)
                        activeSurface[0] = surface
                        onAttachSurface(surface)
                    }

                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) = Unit

                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        activeSurface[0]?.let { old ->
                            onDetachSurface(old)
                            runCatching { old.release() }
                            activeSurface[0] = null
                        }
                        return true
                    }

                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                }
            }
        },
    )
}

@Composable
private fun FullscreenVideoDialog(
    title: String,
    segments: List<TranscriptSegmentDto>,
    speakerIndexMap: Map<String, Int>,
    isThisPlaying: Boolean,
    playbackState: PlaybackState,
    positionMsFlow: StateFlow<Long>?,
    durationFallbackSec: Double,
    onAttachVideoSurface: (Surface?) -> Unit,
    onDetachVideoSurface: (Surface?) -> Unit,
    onPlayOrToggle: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onSkipSec: (Int) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val livePosMs = if (isThisPlaying) {
        positionMsFlow?.collectAsState()?.value ?: playbackState.positionMs
    } else {
        0L
    }
    val posSec = if (isThisPlaying) livePosMs / 1000.0 else 0.0
    val totalSec = if (isThisPlaying && playbackState.durationMs > 0) {
        playbackState.durationMs / 1000.0
    } else {
        durationFallbackSec
    }
    val progress = if (totalSec > 0.0) (posSec / totalSec).toFloat().coerceIn(0f, 1f) else 0f
    val activeSpeaker = remember(segments, isThisPlaying, posSec) {
        if (!isThisPlaying) null
        else {
            val idx = findActiveSegmentIndex(segments, posSec)
            segments.getOrNull(idx)?.speaker?.takeIf { it.isNotBlank() }
        }
    }
    var showHud by remember { mutableStateOf(true) }
    val speedOptions = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f)

    LaunchedEffect(showHud, playbackState.isPlaying) {
        if (showHud && playbackState.isPlaying) {
            delay(3500)
            showHud = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable { showHud = !showHud },
            contentAlignment = Alignment.Center,
        ) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                val containerAspect = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else 16f / 9f
                val videoAspect = playbackState.videoAspectRatio
                val videoMod = if (videoAspect >= containerAspect) {
                    Modifier.fillMaxWidth().aspectRatio(videoAspect)
                } else {
                    Modifier.fillMaxHeight().aspectRatio(videoAspect)
                }
                VideoSurfaceBox(
                    onAttachSurface = onAttachVideoSurface,
                    onDetachSurface = onDetachVideoSurface,
                    modifier = videoMod,
                )
            }

            if (isThisPlaying && playbackState.isBuffering) {
                CircularProgressIndicator(
                    modifier = Modifier.size(36.dp),
                    strokeWidth = 3.dp,
                    color = Color.White,
                )
            }

            AnimatedVisibility(
                visible = showHud,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Top overlay bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .background(Color.Black.copy(alpha = 0.62f))
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!activeSpeaker.isNullOrBlank()) {
                                Text(
                                    text = activeSpeaker,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                Icons.Outlined.FullscreenExit,
                                contentDescription = "Exit fullscreen",
                                tint = Color.White,
                            )
                        }
                    }

                    // Bottom transport HUD
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(Color.Black.copy(alpha = 0.68f))
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Slider(
                            value = progress,
                            onValueChange = { onSeekFraction(it) },
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                            ),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${formatDuration(posSec)} / ${formatDuration(totalSec)}",
                                style = MaterialTheme.typography.labelMedium.merge(MonoTextStyle),
                                color = Color.White.copy(alpha = 0.9f),
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                IconButton(onClick = { onSkipSec(-10) }) {
                                    Icon(Icons.Outlined.Replay10, contentDescription = "Back 10s", tint = Color.White)
                                }
                                Surface(
                                    onClick = onPlayOrToggle,
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(46.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isThisPlaying && playbackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = if (isThisPlaying && playbackState.isPlaying) "Pause" else "Play",
                                            modifier = Modifier.size(26.dp),
                                        )
                                    }
                                }
                                IconButton(onClick = { onSkipSec(10) }) {
                                    Icon(Icons.Outlined.Forward10, contentDescription = "Forward 10s", tint = Color.White)
                                }
                            }
                            TextButton(
                                onClick = {
                                    val idx = speedOptions.indexOfFirst { kotlin.math.abs(it - playbackState.speed) < 0.01f }
                                    val next = speedOptions[(if (idx < 0) 2 else idx + 1) % speedOptions.size]
                                    onSelectSpeed(next)
                                },
                            ) {
                                Text(
                                    text = "${playbackState.speed}x",
                                    style = MaterialTheme.typography.labelMedium.merge(MonoTextStyle),
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveProcessingBanner(
    activeJob: JobStatusDto?,
    recordingStatus: String,
    onCancelJob: ((Long) -> Unit)?,
) {
    val showBanner = activeJob != null || isRecordingProcessingStatus(recordingStatus)
    AnimatedVisibility(
        visible = showBanner,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        val palette = speakrLook.palette
        val title = if (activeJob != null) {
            jobActiveVerb(activeJob.jobType)
        } else {
            when (recordingStatus.lowercase()) {
                "summarizing" -> "Generating AI summary"
                "transcribing" -> "Transcribing audio"
                "queued" -> "Queued for processing"
                else -> "Processing recording"
            }
        }
        val subtitle = when {
            activeJob?.cancelRequested == true -> "Cancelling…"
            !activeJob?.stageDetail.isNullOrBlank() -> activeJob?.stageDetail
            activeJob?.resolvedStatus.equals("queued", ignoreCase = true) && activeJob?.queuePosition != null ->
                "Position #${activeJob.queuePosition} in queue"
            activeJob?.resolvedStatus.equals("queued", ignoreCase = true) -> "Waiting in queue…"
            else -> null
        }
        val total = activeJob?.progressTotal ?: 0
        val done = activeJob?.progressDone ?: 0
        val progress = if (total > 0) (done.toFloat() / total.toFloat()).coerceIn(0f, 1f) else null

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.rowSelected),
        ) {
            val jobIcon = when {
                activeJob?.jobType?.contains("summar", ignoreCase = true) == true ||
                    recordingStatus.equals("summarizing", ignoreCase = true) -> Icons.Outlined.AutoAwesome
                activeJob?.jobType?.contains("translat", ignoreCase = true) == true -> Icons.Outlined.Translate
                else -> Icons.Outlined.GraphicEq
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = jobIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = buildString {
                        subtitle?.let { append(it) }
                        if (progress != null) {
                            if (isNotEmpty()) append(" · ")
                            append("$done of $total")
                        }
                    }
                    if (meta.isNotEmpty()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (activeJob != null && activeJob.id > 0 && activeJob.canCancel &&
                    !activeJob.cancelRequested && onCancelJob != null
                ) {
                    TextButton(
                        onClick = { onCancelJob(activeJob.id) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) {
                        Text("Cancel", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun DetailTabBody(
    tab: DetailTab,
    recording: RecordingItem,
    detail: RecordingDetail?,
    isLoading: Boolean,
    activeJob: JobStatusDto?,
    isThisPlaying: Boolean,
    fallbackPlaybackMs: Long,
    positionMsFlow: StateFlow<Long>?,
    chatTurns: List<RecordingChatTurn>,
    isChatBusy: Boolean,
    onSeekToSec: (Double) -> Unit,
    onSaveSummary: (String) -> Unit,
    onOpenRegenerateSummary: () -> Unit,
    onSaveNotes: (String) -> Unit,
    onSaveSegments: (List<TranscriptSegmentDto>) -> Unit,
    onOpenSpeakers: (String?) -> Unit,
    onAutoIdentifySpeakers: () -> Unit,
    onSendChat: (String) -> Unit,
    onOpenCitationRecording: (Long, Double?) -> Unit,
    recordingTitlesById: Map<Long, String>,
    onAddAttachment: () -> Unit,
    onDeleteAttachment: (String) -> Unit,
    onOpenAttachment: (String, String) -> Unit,
    onOpenExportTranscript: () -> Unit,
    onDeleteEvent: (Long) -> Unit,
    onUpdateMetadata: (meetingDate: String?, participants: String?) -> Unit,
    onResetStatus: () -> Unit,
    onOpenReprocess: () -> Unit,
    onOpenFolders: () -> Unit,
    onOpenTags: () -> Unit,
    onCopyText: (String) -> Unit,
) {
    when (tab) {
        DetailTab.SUMMARY -> SummaryTabContent(
            summary = detail?.summaryMarkdown.orEmpty(),
            isLoading = isLoading,
            activeJob = activeJob,
            recordingStatus = recording.status,
            onSaveSummary = onSaveSummary,
            onRegenerate = onOpenRegenerateSummary,
            onCopy = onCopyText,
        )
        DetailTab.TRANSCRIPT -> {
            val currentPlaybackSec = if (isThisPlaying) {
                (positionMsFlow?.collectAsState()?.value ?: fallbackPlaybackMs) / 1000.0
            } else {
                null
            }
            TranscriptTabContent(
                detail = detail,
                isLoading = isLoading,
                activeJob = activeJob,
                recordingStatus = recording.status,
                currentPlaybackSec = currentPlaybackSec,
                onSeekToSec = onSeekToSec,
                onOpenSpeakers = onOpenSpeakers,
                onAutoIdentifySpeakers = onAutoIdentifySpeakers,
                onSaveSegments = onSaveSegments,
                onOpenExport = onOpenExportTranscript,
                onCopyText = onCopyText,
            )
        }
        DetailTab.NOTES -> {
            val currentPlaybackSec = if (isThisPlaying) {
                (positionMsFlow?.collectAsState()?.value ?: fallbackPlaybackMs) / 1000.0
            } else {
                null
            }
            NotesTabContent(
                notes = detail?.notesMarkdown.orEmpty(),
                currentPlaybackSec = currentPlaybackSec,
                onSaveNotes = onSaveNotes,
            )
        }
        DetailTab.CHAT -> RecordingChatTabContent(
            turns = chatTurns,
            isBusy = isChatBusy,
            recordingTitlesById = recordingTitlesById,
            onSend = onSendChat,
            onJumpToTimestamp = onSeekToSec,
            onOpenCitationRecording = onOpenCitationRecording,
        )
        DetailTab.STATS -> SpeakerStatsTabContent(
            segments = detail?.transcript?.segments.orEmpty(),
            onPlaySampleAt = onSeekToSec,
            onIdentifySpeaker = { onOpenSpeakers(it) },
        )
        DetailTab.EVENTS -> EventsTabContent(
            events = detail?.events.orEmpty(),
            onDeleteEvent = onDeleteEvent,
        )
        DetailTab.ATTACHMENTS -> AttachmentsTabContent(
            attachments = detail?.attachments.orEmpty(),
            onAdd = onAddAttachment,
            onOpen = onOpenAttachment,
            onDelete = onDeleteAttachment,
        )
        DetailTab.DETAILS -> DetailsTabContent(
            recording = recording,
            onOpenFolders = onOpenFolders,
            onOpenTags = onOpenTags,
            onUpdateMetadata = onUpdateMetadata,
            onOpenReprocess = onOpenReprocess,
            onResetStatus = onResetStatus,
        )
    }
}

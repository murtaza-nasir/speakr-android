package io.github.murtazanasir.speakr.ui.capture

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.murtazanasir.speakr.data.api.PromptTemplateDto
import io.github.murtazanasir.speakr.data.api.TranscriptionConnectorDto
import io.github.murtazanasir.speakr.data.db.FolderEntity
import io.github.murtazanasir.speakr.data.db.LocalUploadEntity
import io.github.murtazanasir.speakr.data.db.TagEntity
import io.github.murtazanasir.speakr.data.recorder.RecorderState
import io.github.murtazanasir.speakr.ui.look.AsrLanguageCatalog
import io.github.murtazanasir.speakr.ui.look.LanguagePickerDialog
import io.github.murtazanasir.speakr.ui.look.MonoTextStyle
import io.github.murtazanasir.speakr.ui.look.RichMarkdownEditor
import io.github.murtazanasir.speakr.ui.look.SectionLabel
import io.github.murtazanasir.speakr.ui.look.SpeakrActionPill
import io.github.murtazanasir.speakr.ui.look.SpeakrCard
import io.github.murtazanasir.speakr.ui.look.SpeakrColors
import io.github.murtazanasir.speakr.ui.look.SpeakrSelectorRow
import io.github.murtazanasir.speakr.ui.look.SpeakrTopBar
import io.github.murtazanasir.speakr.ui.look.StatusPill
import io.github.murtazanasir.speakr.ui.look.StatusTone
import io.github.murtazanasir.speakr.ui.look.formatDuration
import io.github.murtazanasir.speakr.ui.look.speakrLook
import io.github.murtazanasir.speakr.ui.shell.FoldingPosture
import io.github.murtazanasir.speakr.ui.shell.LocalAdaptiveLayout
import java.io.File

/**
 * Completed local audio clip held in Review mode right after tapping Stop so the user can
 * finalize notes, title, folder, tags, and transcription options before uploading.
 */
data class PendingRecordedClip(
    val file: File,
    val durationSec: Double,
)

/**
 * Confirmation banner shown on the Record screen right after a recording finishes uploading.
 */
data class LastUploadedBanner(
    val recordingId: Long,
    val title: String,
    val hadNotes: Boolean,
)

data class CaptureOptions(
    val language: String = "",
    val transcriptionModel: String = "",
    val minSpeakers: String = "",
    val maxSpeakers: String = "",
    val hotwords: String = "",
    val initialPrompt: String = "",
) {
    val activeOverrideCount: Int
        get() = listOf(
            language.isNotBlank(),
            transcriptionModel.isNotBlank(),
            minSpeakers.isNotBlank() || maxSpeakers.isNotBlank(),
            hotwords.isNotBlank(),
            initialPrompt.isNotBlank(),
        ).count { it }

    fun summaryLabel(): String {
        val parts = buildList {
            if (language.isNotBlank()) add(AsrLanguageCatalog.labelForTranscriptionCode(language).substringBefore(" ("))
            if (transcriptionModel.isNotBlank()) add(transcriptionModel)
            if (minSpeakers.isNotBlank() || maxSpeakers.isNotBlank()) {
                val lo = minSpeakers.ifBlank { "1" }
                val hi = maxSpeakers.ifBlank { "∞" }
                add("$lo–$hi spk")
            }
            if (hotwords.isNotBlank()) add("hotwords")
            if (initialPrompt.isNotBlank()) add("prompt")
        }
        return if (parts.isEmpty()) "Server defaults" else parts.joinToString(" · ")
    }
}

/**
 * Studio audio recorder optimized for phones and foldables:
 * - Compact phone: stacked waveform, timer, transport controls, rich Markdown live notes, and upload queue.
 * - Unfolded Fold Tabletop posture: top half displays live meter/timer; bottom half holds rich notes & options.
 * - Unfolded Fold / Tablet (two-pane): left capture studio & options + right full-height rich Markdown notes pad.
 */
@Composable
fun RecordScreen(
    recorderState: RecorderState,
    folders: List<FolderEntity>,
    tags: List<TagEntity>,
    localUploads: List<LocalUploadEntity>,
    connector: TranscriptionConnectorDto? = null,
    initialPromptTemplates: List<PromptTemplateDto> = emptyList(),
    title: String,
    notes: String,
    selectedFolderId: Long?,
    selectedTagIds: Set<Long>,
    captureOptions: CaptureOptions = CaptureOptions(),
    pendingClip: PendingRecordedClip? = null,
    isUploadingNow: Boolean = false,
    lastUploaded: LastUploadedBanner? = null,
    onTitleChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onSelectFolder: (Long?) -> Unit,
    onToggleTag: (Long) -> Unit,
    onCaptureOptionsChange: (CaptureOptions) -> Unit = {},
    onStartRecording: () -> Unit,
    onPauseRecording: () -> Unit,
    onResumeRecording: () -> Unit,
    onStopAndSave: () -> Unit,
    onCancelRecording: () -> Unit,
    onUploadPendingClip: () -> Unit = {},
    onDiscardPendingClip: () -> Unit = {},
    onOpenUploadedRecording: (Long) -> Unit = {},
    onDismissUploadedBanner: () -> Unit = {},
    onImportAudioFile: () -> Unit,
    onRetryUploads: () -> Unit,
    onDismissUpload: (String) -> Unit = {},
) {
    val layout = LocalAdaptiveLayout.current
    val isTabletop = layout.posture is FoldingPosture.Tabletop
    val pendingUploads = remember(localUploads) { localUploads.filter { it.status != "UPLOADED" } }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    val liveTimestampLabel = remember(recorderState.elapsedMs, recorderState.isRecording, pendingClip) {
        when {
            recorderState.isRecording -> formatDuration(recorderState.elapsedMs / 1000.0)
            pendingClip != null -> formatDuration(pendingClip.durationSec)
            else -> "0:00"
        }
    }
    val requestDiscardPending: () -> Unit = {
        val clip = pendingClip
        if (clip != null && (clip.durationSec >= 5.0 || notes.isNotBlank() || title.isNotBlank())) {
            showDiscardConfirm = true
        } else {
            onDiscardPendingClip()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding(),
    ) {
        // Canonical 64 dp Header
        SpeakrTopBar(
            title = "Record",
            subtitle = when {
                recorderState.isRecording && recorderState.isPaused -> "Paused · Wake lock active"
                recorderState.isRecording -> "Recording in background · Wake lock active"
                pendingClip != null -> "Recorded ${formatDuration(pendingClip.durationSec)}"
                else -> "Capture audio or import audio and video files"
            },
            actions = {
                SpeakrActionPill(
                    label = "Import",
                    icon = Icons.Outlined.FileUpload,
                    enabled = !recorderState.isRecording && pendingClip == null && !isUploadingNow,
                    onClick = onImportAudioFile,
                )
            },
        )

        AnimatedVisibility(
            visible = lastUploaded != null && !recorderState.isRecording && pendingClip == null,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            lastUploaded?.let { info ->
                val palette = speakrLook.palette
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.successContainer.copy(alpha = 0.75f))
                            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = palette.onSuccessContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Uploaded \"${info.title}\"",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.onSuccessContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (info.hadNotes) "Audio and notes sent to Speakr" else "Sent to Speakr for processing",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.onSuccessContainer.copy(alpha = 0.85f),
                                maxLines = 1,
                            )
                        }
                        TextButton(
                            onClick = { onOpenUploadedRecording(info.recordingId) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text("Open", color = palette.onSuccessContainer, fontWeight = FontWeight.SemiBold)
                        }
                        IconButton(
                            onClick = onDismissUploadedBanner,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = "Dismiss upload banner",
                                tint = palette.onSuccessContainer,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }

        if (isTabletop) {
            Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .weight(0.46f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    RecorderStudioCard(
                        state = recorderState,
                        pendingClip = pendingClip,
                        isUploadingNow = isUploadingNow,
                        compact = true,
                        onStart = onStartRecording,
                        onPause = onPauseRecording,
                        onResume = onResumeRecording,
                        onStop = onStopAndSave,
                        onCancel = onCancelRecording,
                        onUploadPending = onUploadPendingClip,
                        onDiscardPending = requestDiscardPending,
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .weight(0.54f)
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        SectionLabel("Live Meeting Notes (Tabletop)")
                        Spacer(Modifier.height(6.dp))
                        RichMarkdownEditor(
                            value = notes,
                            onValueChange = onNotesChange,
                            placeholder = "Take hands-free desk notes while recording...",
                            fillAvailableHeight = true,
                            timestampLabel = liveTimestampLabel,
                            onInsertTimestamp = { "[${formatDuration(recorderState.elapsedMs / 1000.0)}]" },
                            modifier = Modifier.fillMaxWidth().weight(1f),
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(0.8f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CaptureMetadataCard(
                            title = title,
                            folders = folders,
                            tags = tags,
                            connector = connector,
                            initialPromptTemplates = initialPromptTemplates,
                            selectedFolderId = selectedFolderId,
                            selectedTagIds = selectedTagIds,
                            captureOptions = captureOptions,
                            onTitleChange = onTitleChange,
                            onSelectFolder = onSelectFolder,
                            onToggleTag = onToggleTag,
                            onCaptureOptionsChange = onCaptureOptionsChange,
                        )
                    }
                }
            }
        } else if (layout.showTwoPaneListDetail) {
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .weight(0.48f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    RecorderStudioCard(
                        state = recorderState,
                        pendingClip = pendingClip,
                        isUploadingNow = isUploadingNow,
                        onStart = onStartRecording,
                        onPause = onPauseRecording,
                        onResume = onResumeRecording,
                        onStop = onStopAndSave,
                        onCancel = onCancelRecording,
                        onUploadPending = onUploadPendingClip,
                        onDiscardPending = requestDiscardPending,
                    )
                    CaptureMetadataCard(
                        title = title,
                        folders = folders,
                        tags = tags,
                        connector = connector,
                        initialPromptTemplates = initialPromptTemplates,
                        selectedFolderId = selectedFolderId,
                        selectedTagIds = selectedTagIds,
                        captureOptions = captureOptions,
                        onTitleChange = onTitleChange,
                        onSelectFolder = onSelectFolder,
                        onToggleTag = onToggleTag,
                        onCaptureOptionsChange = onCaptureOptionsChange,
                    )
                    UploadQueueSection(
                        localUploads = pendingUploads,
                        onRetry = onRetryUploads,
                        onDismiss = onDismissUpload,
                    )
                }
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(
                    modifier = Modifier
                        .weight(0.52f)
                        .fillMaxHeight()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SectionLabel("Live Meeting Notes")
                    RichMarkdownEditor(
                        value = notes,
                        onValueChange = onNotesChange,
                        placeholder = "Take notes while recording — saved as Markdown and attached automatically when you stop...",
                        fillAvailableHeight = true,
                        timestampLabel = liveTimestampLabel,
                        onInsertTimestamp = { "[${formatDuration(recorderState.elapsedMs / 1000.0)}]" },
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                RecorderStudioCard(
                    state = recorderState,
                    pendingClip = pendingClip,
                    isUploadingNow = isUploadingNow,
                    onStart = onStartRecording,
                    onPause = onPauseRecording,
                    onResume = onResumeRecording,
                    onStop = onStopAndSave,
                    onCancel = onCancelRecording,
                    onUploadPending = onUploadPendingClip,
                    onDiscardPending = requestDiscardPending,
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionLabel("Live Meeting Notes")
                    RichMarkdownEditor(
                        value = notes,
                        onValueChange = onNotesChange,
                        placeholder = "Jot down agenda items, names, or key moments...",
                        minHeight = 148.dp,
                        timestampLabel = liveTimestampLabel,
                        onInsertTimestamp = { "[${formatDuration(recorderState.elapsedMs / 1000.0)}]" },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                CaptureMetadataCard(
                    title = title,
                    folders = folders,
                    tags = tags,
                    connector = connector,
                    initialPromptTemplates = initialPromptTemplates,
                    selectedFolderId = selectedFolderId,
                    selectedTagIds = selectedTagIds,
                    captureOptions = captureOptions,
                    onTitleChange = onTitleChange,
                    onSelectFolder = onSelectFolder,
                    onToggleTag = onToggleTag,
                    onCaptureOptionsChange = onCaptureOptionsChange,
                )
                UploadQueueSection(
                    localUploads = pendingUploads,
                    onRetry = onRetryUploads,
                    onDismiss = onDismissUpload,
                )
            }
        }
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text("Discard recording?") },
            text = { Text("This will permanently delete the recorded audio clip and clear your current meeting notes.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardConfirm = false
                        onDiscardPendingClip()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = speakrLook.palette.danger),
                ) { Text("Discard") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) { Text("Keep") }
            },
        )
    }
}

@Composable
private fun RecorderStudioCard(
    state: RecorderState,
    pendingClip: PendingRecordedClip? = null,
    isUploadingNow: Boolean = false,
    compact: Boolean = false,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onCancel: () -> Unit,
    onUploadPending: () -> Unit = {},
    onDiscardPending: () -> Unit = {},
) {
    val palette = speakrLook.palette
    val isReview = !state.isRecording && pendingClip != null
    if (isReview) {
        SpeakrCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                StatusPill(
                    text = if (isUploadingNow) "UPLOADING" else "READY TO UPLOAD",
                    tone = if (isUploadingNow) StatusTone.PROCESSING else StatusTone.SUCCESS,
                )
                Text(
                    text = formatDuration(pendingClip!!.durationSec),
                    style = MaterialTheme.typography.titleLarge.merge(MonoTextStyle).copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDiscardPending,
                    enabled = !isUploadingNow,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.DeleteOutline, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Discard", maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = onUploadPending,
                    enabled = !isUploadingNow,
                    modifier = Modifier.weight(1.4f),
                ) {
                    if (isUploadingNow) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Uploading…", maxLines = 1, softWrap = false)
                    } else {
                        Icon(Icons.Outlined.CloudUpload, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Upload", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
        return
    }

    SpeakrCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = if (compact) PaddingValues(horizontal = 20.dp, vertical = 12.dp) else PaddingValues(20.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when {
                    state.isRecording && !state.isPaused -> StatusPill(
                        text = "LIVE",
                        tone = StatusTone.DANGER,
                        icon = Icons.Filled.FiberManualRecord,
                    )
                    state.isPaused -> StatusPill(text = "PAUSED", tone = StatusTone.WARNING)
                    isUploadingNow -> StatusPill(text = "UPLOADING", tone = StatusTone.PROCESSING)
                    else -> StatusPill(text = "READY", tone = StatusTone.NEUTRAL)
                }
            }

            Spacer(Modifier.height(if (compact) 6.dp else 12.dp))
            Text(
                text = formatDuration(state.elapsedMs / 1000.0),
                style = MaterialTheme.typography.headlineMedium.merge(MonoTextStyle).copy(
                    fontSize = if (compact) 32.sp else 40.sp,
                    lineHeight = if (compact) 38.sp else 46.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(Modifier.height(if (compact) 8.dp else 16.dp))
            LiveWaveformVisualizer(
                amplitudes = state.amplitudes,
                isActive = state.isRecording && !state.isPaused,
                modifier = Modifier.fillMaxWidth().height(if (compact) 42.dp else 64.dp),
            )

            if (state.silenceWarning) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.warningContainer)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.WarningAmber, null, tint = palette.onWarningContainer, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Microphone input is very quiet — check if muted.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.onWarningContainer,
                    )
                }
            }

            if (!state.error.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(state.error, color = palette.danger, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(Modifier.height(if (compact) 12.dp else 20.dp))

            if (!state.isRecording) {
                Surface(
                    onClick = onStart,
                    enabled = !isUploadingNow,
                    shape = CircleShape,
                    color = palette.danger,
                    contentColor = MaterialTheme.colorScheme.onError,
                    modifier = Modifier.size(72.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Mic, contentDescription = "Start recording", modifier = Modifier.size(32.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Tap to start recording",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        shape = CircleShape,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Discard")
                    }
                    Surface(
                        onClick = if (state.isPaused) onResume else onPause,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(52.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                if (state.isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                contentDescription = if (state.isPaused) "Resume" else "Pause",
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                    Button(
                        onClick = onStop,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(26.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 13.dp),
                    ) {
                        Icon(Icons.Filled.Stop, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Stop", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveWaveformVisualizer(
    amplitudes: List<Float>,
    isActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val activeColor = if (isActive) speakrLook.palette.danger else MaterialTheme.colorScheme.primary
    val idleColor = MaterialTheme.colorScheme.outlineVariant
    val bars = if (amplitudes.isEmpty()) List(40) { 0.12f } else amplitudes

    Canvas(modifier = modifier) {
        val count = 48
        val padded = if (bars.size < count) List(count - bars.size) { 0.08f } + bars else bars.takeLast(count)
        val step = size.width / count
        val barWidth = (step * 0.58f).coerceAtLeast(2.dp.toPx())
        val midY = size.height / 2f
        padded.forEachIndexed { i, amp ->
            val h = (amp.coerceIn(0.08f, 1f) * size.height * 0.9f)
            drawRoundRect(
                color = if (amp > 0.12f) activeColor else idleColor,
                topLeft = Offset(i * step + (step - barWidth) / 2f, midY - h / 2f),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CaptureMetadataCard(
    title: String,
    folders: List<FolderEntity>,
    tags: List<TagEntity>,
    connector: TranscriptionConnectorDto?,
    initialPromptTemplates: List<PromptTemplateDto>,
    selectedFolderId: Long?,
    selectedTagIds: Set<Long>,
    captureOptions: CaptureOptions,
    onTitleChange: (String) -> Unit,
    onSelectFolder: (Long?) -> Unit,
    onToggleTag: (Long) -> Unit,
    onCaptureOptionsChange: (CaptureOptions) -> Unit,
) {
    var showAdvanced by rememberSaveable { mutableStateOf(false) }
    var showFolderMenu by remember { mutableStateOf(false) }
    var showLanguagePicker by remember { mutableStateOf(false) }
    val modelOptions = remember(connector) { connector?.modelOptions().orEmpty() }
    val selectedFolder = remember(folders, selectedFolderId) { folders.firstOrNull { it.id == selectedFolderId } }

    SpeakrCard(modifier = Modifier.fillMaxWidth()) {
        SectionLabel("Recording details")
        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = title,
            onValueChange = onTitleChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Title (optional)") },
            placeholder = { Text("AI generates a title if left blank") },
            shape = speakrLook.fieldShape,
        )

        if (folders.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Box(modifier = Modifier.fillMaxWidth()) {
                SpeakrSelectorRow(
                    label = "Folder",
                    value = selectedFolder?.name ?: "No folder (root)",
                    leadingIcon = Icons.Outlined.Folder,
                    leadingIconTint = selectedFolder?.color?.let { SpeakrColors.parseHex(it, MaterialTheme.colorScheme.primary) }
                        ?: MaterialTheme.colorScheme.onSurfaceVariant,
                    placeholder = selectedFolder == null,
                    onClick = { showFolderMenu = true },
                )
                DropdownMenu(expanded = showFolderMenu, onDismissRequest = { showFolderMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("No folder") },
                        trailingIcon = if (selectedFolderId == null) {
                            { Icon(Icons.Filled.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary) }
                        } else null,
                        onClick = { onSelectFolder(null); showFolderMenu = false },
                    )
                    if (folders.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    folders.forEach { folder ->
                        val fColor = SpeakrColors.parseHex(folder.color, SpeakrColors.FOLDER_FALLBACK)
                        DropdownMenuItem(
                            text = { Text(folder.name) },
                            leadingIcon = {
                                Box(Modifier.size(10.dp).clip(CircleShape).background(fColor))
                            },
                            trailingIcon = if (selectedFolderId == folder.id) {
                                { Icon(Icons.Filled.Check, null, Modifier.size(16.dp)) }
                            } else null,
                            onClick = { onSelectFolder(folder.id); showFolderMenu = false },
                        )
                    }
                }
            }
        }

        if (tags.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.Label,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                )
                Text("Tags", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                tags.forEach { tag ->
                    val selected = tag.id in selectedTagIds
                    val dotColor = SpeakrColors.parseHex(tag.color, SpeakrColors.TAG_FALLBACK)
                    FilterChip(
                        selected = selected,
                        onClick = { onToggleTag(tag.id) },
                        leadingIcon = {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(dotColor))
                        },
                        label = { Text(tag.name) },
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(12.dp))

        // Polished collapsible Transcription Options header
        Surface(
            onClick = { showAdvanced = !showAdvanced },
            shape = speakrLook.fieldShape,
            color = if (captureOptions.activeOverrideCount > 0) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
            border = BorderStroke(
                1.dp,
                if (captureOptions.activeOverrideCount > 0) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    Icons.Outlined.Tune,
                    contentDescription = null,
                    tint = if (captureOptions.activeOverrideCount > 0) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Transcription options",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        captureOptions.summaryLabel(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    if (showAdvanced) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        AnimatedVisibility(
            visible = showAdvanced,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Language selector row
                SpeakrSelectorRow(
                    label = "Spoken language",
                    value = AsrLanguageCatalog.labelForTranscriptionCode(captureOptions.language),
                    leadingIcon = Icons.Outlined.Language,
                    onClick = { showLanguagePicker = true },
                )

                // Transcription model chips
                if (modelOptions.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Transcription model",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FilterChip(
                                selected = captureOptions.transcriptionModel.isBlank(),
                                onClick = { onCaptureOptionsChange(captureOptions.copy(transcriptionModel = "")) },
                                label = { Text("Server default") },
                            )
                            modelOptions.forEach { (value, label) ->
                                FilterChip(
                                    selected = captureOptions.transcriptionModel == value,
                                    onClick = { onCaptureOptionsChange(captureOptions.copy(transcriptionModel = value)) },
                                    label = { Text(label) },
                                )
                            }
                        }
                    }
                }

                // Speaker count steppers (Min / Max)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Expected speakers (optional)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SpeakerCountStepper(
                            label = "Min",
                            value = captureOptions.minSpeakers.toIntOrNull(),
                            onValueChange = { next ->
                                val maxVal = captureOptions.maxSpeakers.toIntOrNull()
                                val adjustedMax = if (next != null && maxVal != null && maxVal < next) next.toString() else captureOptions.maxSpeakers
                                onCaptureOptionsChange(
                                    captureOptions.copy(
                                        minSpeakers = next?.toString().orEmpty(),
                                        maxSpeakers = adjustedMax,
                                    ),
                                )
                            },
                            modifier = Modifier.weight(1f),
                        )
                        SpeakerCountStepper(
                            label = "Max",
                            value = captureOptions.maxSpeakers.toIntOrNull(),
                            onValueChange = { next ->
                                val minVal = captureOptions.minSpeakers.toIntOrNull()
                                val adjustedMin = if (next != null && minVal != null && minVal > next) next.toString() else captureOptions.minSpeakers
                                onCaptureOptionsChange(
                                    captureOptions.copy(
                                        minSpeakers = adjustedMin,
                                        maxSpeakers = next?.toString().orEmpty(),
                                    ),
                                )
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Quick-fill from saved Initial Prompt Templates
                if (initialPromptTemplates.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                            Text(
                                "Initial prompt presets",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            initialPromptTemplates.forEach { tpl ->
                                val active = captureOptions.initialPrompt == tpl.resolvedContent &&
                                    (tpl.hotwords.isNullOrBlank() || captureOptions.hotwords == tpl.hotwords)
                                FilterChip(
                                    selected = active,
                                    onClick = {
                                        onCaptureOptionsChange(
                                            captureOptions.copy(
                                                initialPrompt = tpl.resolvedContent,
                                                hotwords = tpl.hotwords ?: captureOptions.hotwords,
                                            ),
                                        )
                                    },
                                    label = { Text(tpl.name) },
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = captureOptions.hotwords,
                    onValueChange = { onCaptureOptionsChange(captureOptions.copy(hotwords = it)) },
                    label = { Text("Hotwords & proper names") },
                    placeholder = { Text("Comma-separated terms, acronyms, names") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = speakrLook.fieldShape,
                )
                OutlinedTextField(
                    value = captureOptions.initialPrompt,
                    onValueChange = { onCaptureOptionsChange(captureOptions.copy(initialPrompt = it)) },
                    label = { Text("Initial ASR prompt") },
                    placeholder = { Text("Context or spelling hints for transcription...") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                    shape = speakrLook.fieldShape,
                )

                if (captureOptions.activeOverrideCount > 0) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { onCaptureOptionsChange(CaptureOptions()) }) {
                            Text("Reset to server defaults")
                        }
                    }
                }
            }
        }
    }

    if (showLanguagePicker) {
        LanguagePickerDialog(
            title = "Spoken language",
            options = AsrLanguageCatalog.transcriptionLanguages,
            selectedCode = captureOptions.language,
            onSelect = { code -> onCaptureOptionsChange(captureOptions.copy(language = code)) },
            onDismiss = { showLanguagePicker = false },
        )
    }
}

@Composable
private fun SpeakerCountStepper(
    label: String,
    value: Int?,
    onValueChange: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = speakrLook.fieldShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = {
                    val next = when {
                        value == null -> null
                        value <= 1 -> null
                        else -> value - 1
                    }
                    onValueChange(next)
                },
                enabled = value != null,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(Icons.Outlined.Remove, contentDescription = "Decrease $label speakers", modifier = Modifier.size(16.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = value?.toString() ?: "Auto",
                    style = MaterialTheme.typography.titleSmall.merge(MonoTextStyle),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            IconButton(
                onClick = {
                    val next = ((value ?: 0) + 1).coerceAtMost(20)
                    onValueChange(next)
                },
                enabled = (value ?: 0) < 20,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Increase $label speakers", modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun UploadQueueSection(
    localUploads: List<LocalUploadEntity>,
    onRetry: () -> Unit,
    onDismiss: (String) -> Unit,
) {
    if (localUploads.isEmpty()) return
    SpeakrCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionLabel("Offline upload queue (${localUploads.size})")
            TextButton(onClick = onRetry) { Text("Upload now") }
        }
        Text(
            text = "Uploads automatically when connected.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        localUploads.take(6).forEach { item ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.CloudUpload, null, Modifier.size(18.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        item.title.ifBlank { item.fileName },
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            append(
                                when (item.status) {
                                    "UPLOADING" -> "Uploading..."
                                    "FAILED" -> item.errorMessage ?: "Upload failed"
                                    else -> item.errorMessage?.takeIf { it.isNotBlank() } ?: "Waiting for connection"
                                },
                            )
                            if (item.durationSec > 0) append(" · ${formatDuration(item.durationSec)}")
                            if (item.notes.isNotBlank()) append(" · notes attached")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (item.status == "FAILED") speakrLook.palette.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                StatusPill(
                    text = item.status,
                    tone = when (item.status) {
                        "UPLOADING" -> StatusTone.PROCESSING
                        "FAILED" -> StatusTone.DANGER
                        else -> StatusTone.PENDING
                    },
                )
                if (item.status == "FAILED" || item.status == "QUEUED") {
                    IconButton(
                        onClick = { onDismiss(item.idempotencyKey) },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Remove queued upload", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

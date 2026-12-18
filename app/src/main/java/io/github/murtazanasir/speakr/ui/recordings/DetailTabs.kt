package io.github.murtazanasir.speakr.ui.recordings

import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.murtazanasir.speakr.data.api.AttachmentDto
import io.github.murtazanasir.speakr.data.api.CalendarEventDto
import io.github.murtazanasir.speakr.data.api.JobStatusDto
import io.github.murtazanasir.speakr.data.api.TranscriptSegmentDto
import io.github.murtazanasir.speakr.data.repo.RecordingDetail
import io.github.murtazanasir.speakr.data.repo.RecordingItem
import io.github.murtazanasir.speakr.data.repo.isSummaryJob
import io.github.murtazanasir.speakr.data.repo.isTranscriptionJob
import io.github.murtazanasir.speakr.data.repo.isTranslationJob
import io.github.murtazanasir.speakr.ui.inquire.AmbroseChatPane
import io.github.murtazanasir.speakr.ui.inquire.AmbroseChatTurn
import io.github.murtazanasir.speakr.ui.look.EmptyStateView
import io.github.murtazanasir.speakr.ui.look.HorizontalScrollFadeRow
import io.github.murtazanasir.speakr.ui.look.MonoTextStyle
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.murtazanasir.speakr.ui.look.RichMarkdownEditor
import io.github.murtazanasir.speakr.ui.look.SectionLabel
import io.github.murtazanasir.speakr.ui.look.SpeakerPill
import io.github.murtazanasir.speakr.ui.look.SpeakrActionPill
import io.github.murtazanasir.speakr.ui.look.SpeakrCard
import io.github.murtazanasir.speakr.ui.look.SpeakrColors
import io.github.murtazanasir.speakr.ui.look.SpeakrMarkdown
import io.github.murtazanasir.speakr.ui.look.StatusPill
import io.github.murtazanasir.speakr.ui.look.StatusTone
import io.github.murtazanasir.speakr.ui.look.TagPill
import io.github.murtazanasir.speakr.ui.look.formatDuration
import io.github.murtazanasir.speakr.ui.look.formatFileSize
import io.github.murtazanasir.speakr.ui.look.speakrLook
import kotlinx.coroutines.launch

@Composable
fun SummaryTabContent(
    summary: String,
    isLoading: Boolean,
    activeJob: JobStatusDto? = null,
    recordingStatus: String = "COMPLETED",
    onSaveSummary: (String) -> Unit,
    onRegenerate: () -> Unit,
    onCopy: (String) -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    var draft by remember { mutableStateOf(summary) }
    LaunchedEffect(summary) {
        if (!editing) draft = summary
    }
    val isGenerating = activeJob?.isSummaryJob() == true ||
        recordingStatus.equals("summarizing", ignoreCase = true)

    if (editing) {
        val headerRow: @Composable () -> Unit = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionLabel("Edit AI Summary", modifier = Modifier.weight(1f))
                TextButton(onClick = { editing = false; fullscreen = false }) { Text("Cancel") }
                Button(
                    onClick = { onSaveSummary(draft); editing = false; fullscreen = false },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save")
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            headerRow()
            RichMarkdownEditor(
                value = draft,
                onValueChange = { draft = it },
                placeholder = "Write or edit the summary in Markdown...",
                fillAvailableHeight = true,
                isFullscreen = false,
                onToggleFullscreen = { fullscreen = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
        }

        if (fullscreen) {
            Dialog(
                onDismissRequest = { fullscreen = false },
                properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .imePadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        headerRow()
                        RichMarkdownEditor(
                            value = draft,
                            onValueChange = { draft = it },
                            placeholder = "Write or edit the summary in Markdown...",
                            fillAvailableHeight = true,
                            isFullscreen = true,
                            onToggleFullscreen = { fullscreen = false },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        )
                    }
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionLabel("AI Summary", modifier = Modifier.weight(1f))
            if (summary.isNotBlank()) {
                IconButton(onClick = { onCopy(summary) }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy summary", modifier = Modifier.size(18.dp))
                }
            }
            IconButton(
                onClick = { draft = summary; editing = true },
                enabled = !isGenerating,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(Icons.Outlined.Edit, contentDescription = "Edit summary", modifier = Modifier.size(18.dp))
            }
            SpeakrActionPill(
                label = if (isGenerating) "Generating…" else if (summary.isBlank()) "Generate" else "Regenerate",
                icon = Icons.Outlined.Refresh,
                loading = isGenerating,
                enabled = !isGenerating,
                onClick = onRegenerate,
            )
        }

        if (isLoading && summary.isBlank()) {
            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (summary.isBlank() && isGenerating) {
            SpeakrCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = activeJob?.stageDetail?.takeIf { it.isNotBlank() }
                                ?: "Generating AI summary…",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "This screen updates automatically as soon as it's ready.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else if (summary.isBlank()) {
            EmptyStateView(
                icon = Icons.Outlined.Summarize,
                title = "No summary yet",
                subtitle = "Generate an AI summary using your default or custom prompt template.",
                actionLabel = "Generate summary",
                onAction = onRegenerate,
            )
        } else {
            SpeakrCard(modifier = Modifier.fillMaxWidth()) {
                SpeakrMarkdown(content = summary, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

/** Consecutive segments by the same speaker grouped into one clean speaker run (matching Speakr web). */
data class SpeakerRun(
    val speaker: String?,
    val segments: List<Pair<Int, TranscriptSegmentDto>>,
)

/**
 * Flattened LazyColumn row model so every segment is its own lazily-composed item.
 * This lets Follow scroll accurately to any individual spoken line even inside a
 * 30-minute solo monologue, without boxing or flashing an entire speaker block.
 */
sealed interface TranscriptRow {
    val stableKey: String

    data class SpeakerHeader(
        val runIndex: Int,
        val speaker: String?,
        val startSec: Double,
        val colorIndex: Int,
    ) : TranscriptRow {
        override val stableKey: String = "hdr_${runIndex}_${speaker.orEmpty()}"
    }

    data class SegmentLine(
        val segIndex: Int,
        val segment: TranscriptSegmentDto,
        val colorIndex: Int,
        val hasSpeaker: Boolean,
        val isLastInRun: Boolean,
    ) : TranscriptRow {
        override val stableKey: String = "seg_$segIndex"
    }
}

fun groupSegmentsIntoSpeakerRuns(segments: List<Pair<Int, TranscriptSegmentDto>>): List<SpeakerRun> {
    if (segments.isEmpty()) return emptyList()
    val runs = mutableListOf<SpeakerRun>()
    var currentSpeaker = segments.first().second.speaker?.trim()?.takeIf { it.isNotBlank() }
    var bucket = mutableListOf(segments.first())
    for (i in 1 until segments.size) {
        val spk = segments[i].second.speaker?.trim()?.takeIf { it.isNotBlank() }
        if (spk == currentSpeaker) {
            bucket.add(segments[i])
        } else {
            runs.add(SpeakerRun(currentSpeaker, bucket))
            currentSpeaker = spk
            bucket = mutableListOf(segments[i])
        }
    }
    runs.add(SpeakerRun(currentSpeaker, bucket))
    return runs
}

fun buildTranscriptRows(
    runs: List<SpeakerRun>,
    speakerIndexMap: Map<String, Int>,
): List<TranscriptRow> = buildList {
    runs.forEachIndexed { runIdx, run ->
        val colorIdx = run.speaker?.let { speakerIndexMap[it] } ?: 0
        add(
            TranscriptRow.SpeakerHeader(
                runIndex = runIdx,
                speaker = run.speaker,
                startSec = run.segments.first().second.startSec,
                colorIndex = colorIdx,
            ),
        )
        run.segments.forEachIndexed { pos, (segIdx, seg) ->
            add(
                TranscriptRow.SegmentLine(
                    segIndex = segIdx,
                    segment = seg,
                    colorIndex = colorIdx,
                    hasSpeaker = run.speaker != null,
                    isLastInRun = pos == run.segments.lastIndex,
                ),
            )
        }
    }
}

/**
 * Resolves the active spoken segment for a playback timestamp without dropping to -1
 * during brief breath/silence gaps between consecutive segments.
 */
fun findActiveSegmentIndex(
    segments: List<TranscriptSegmentDto>,
    currentPlaybackSec: Double?,
): Int {
    if (currentPlaybackSec == null || segments.isEmpty()) return -1
    // 1. Exact range hit
    val exact = segments.indexOfFirst { seg ->
        val end = seg.endSec.takeIf { it > seg.startSec } ?: (seg.startSec + 4.0)
        currentPlaybackSec >= seg.startSec && currentPlaybackSec <= end
    }
    if (exact >= 0) return exact
    // 2. Sticky bridge across brief pauses between segments (never snap back to top)
    val lastStarted = segments.indexOfLast { it.startSec <= currentPlaybackSec }
    return lastStarted
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TranscriptTabContent(
    detail: RecordingDetail?,
    isLoading: Boolean,
    activeJob: JobStatusDto? = null,
    recordingStatus: String = "COMPLETED",
    currentPlaybackSec: Double?,
    onSeekToSec: (Double) -> Unit,
    onOpenSpeakers: (String?) -> Unit,
    onAutoIdentifySpeakers: () -> Unit,
    onSaveSegments: (List<TranscriptSegmentDto>) -> Unit,
    onOpenExport: () -> Unit = {},
    onCopyText: (String) -> Unit,
) {
    var findQuery by rememberSaveable { mutableStateOf("") }
    var replaceText by rememberSaveable { mutableStateOf("") }
    var showFind by rememberSaveable { mutableStateOf(false) }
    var showTranslated by rememberSaveable { mutableStateOf(false) }
    var followPlayer by rememberSaveable { mutableStateOf(true) }
    var editMode by rememberSaveable { mutableStateOf(false) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var editText by remember { mutableStateOf("") }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    val hasTranslation = detail?.translatedTranscript != null
    val activeTranscript = if (showTranslated && hasTranslation) detail?.translatedTranscript else detail?.transcript
    val segments = activeTranscript?.segments.orEmpty()
    val speakerIndexMap = remember(segments) {
        SpeakrColors.speakerIndex(segments.mapNotNull { it.speaker })
    }

    val q = findQuery.trim().lowercase()
    val visibleSegments = remember(segments, q) {
        if (q.isEmpty()) segments.mapIndexed { i, s -> i to s }
        else segments.mapIndexedNotNull { i, s ->
            if (q in s.text.lowercase() || q in (s.speaker?.lowercase().orEmpty())) i to s else null
        }
    }
    val runs = remember(visibleSegments) { groupSegmentsIntoSpeakerRuns(visibleSegments) }
    val rows = remember(runs, speakerIndexMap) { buildTranscriptRows(runs, speakerIndexMap) }

    val activeSegIdx = remember(segments, currentPlaybackSec) {
        findActiveSegmentIndex(segments, currentPlaybackSec)
    }
    val activeRowIndex = remember(rows, activeSegIdx) {
        if (activeSegIdx < 0) -1
        else rows.indexOfFirst { it is TranscriptRow.SegmentLine && it.segIndex == activeSegIdx }
    }

    // Pause Follow automatically when the user manually drags the transcript so we never fight their scroll
    LaunchedEffect(listState.interactionSource) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start && followPlayer) {
                followPlayer = false
            }
        }
    }

    // Smoothly center the exact active spoken line in the upper-third of the viewport when Follow is active
    LaunchedEffect(activeRowIndex, followPlayer) {
        if (followPlayer && activeRowIndex >= 0 && activeRowIndex < rows.size) {
            val viewportH = listState.layoutInfo.viewportSize.height
            val targetOffset = if (viewportH > 0) -(viewportH / 4) else -140
            listState.animateScrollToItem(index = activeRowIndex, scrollOffset = targetOffset)
        }
    }

    // Offer a one-tap "Follow · MM:SS" FAB whenever playback is active and either Follow is paused or the active line is off-screen
    val showReturnToPlaying by remember(activeRowIndex, followPlayer) {
        derivedStateOf {
            if (activeRowIndex < 0) false
            else !followPlayer || listState.layoutInfo.visibleItemsInfo.none { it.index == activeRowIndex }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        HorizontalScrollFadeRow(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(MaterialTheme.colorScheme.surface),
            fadeColor = MaterialTheme.colorScheme.surface,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(
                selected = followPlayer,
                onClick = {
                    followPlayer = !followPlayer
                    if (followPlayer && activeRowIndex >= 0) {
                        val viewportH = listState.layoutInfo.viewportSize.height
                        val offset = if (viewportH > 0) -(viewportH / 4) else -140
                        coroutineScope.launch { listState.animateScrollToItem(activeRowIndex, offset) }
                    }
                },
                label = { Text("Follow") },
                leadingIcon = { Icon(Icons.Outlined.MyLocation, null, Modifier.size(16.dp)) },
            )
            if (!showTranslated) {
                FilterChip(
                    selected = editMode,
                    onClick = {
                        editMode = !editMode
                        if (!editMode) editingIndex = null
                    },
                    label = { Text(if (editMode) "Done" else "Edit") },
                    leadingIcon = { Icon(if (editMode) Icons.Outlined.Check else Icons.Outlined.Edit, null, Modifier.size(16.dp)) },
                )
            }
            if (hasTranslation) {
                FilterChip(
                    selected = showTranslated,
                    onClick = {
                        showTranslated = !showTranslated
                        if (showTranslated) {
                            editMode = false
                            editingIndex = null
                        }
                    },
                    label = { Text(if (showTranslated) "Translated" else "Original") },
                )
            }
            AssistChip(
                onClick = { onOpenSpeakers(null) },
                label = { Text("Speakers") },
                leadingIcon = { Icon(Icons.Outlined.RecordVoiceOver, null, Modifier.size(16.dp)) },
            )
            AssistChip(
                onClick = onAutoIdentifySpeakers,
                label = { Text("Auto-ID") },
                leadingIcon = { Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(16.dp)) },
            )
            IconButton(onClick = { showFind = !showFind }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Outlined.Search, contentDescription = "Find & replace", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onOpenExport, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Outlined.Download, contentDescription = "Export transcript", modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = {
                    val plain = if (segments.isNotEmpty()) {
                        segments.joinToString("\n\n") { s ->
                            val who = s.speaker?.takeIf { it.isNotBlank() }?.let { "$it: " }.orEmpty()
                            "[${formatDuration(s.startSec)}] $who${s.text}"
                        }
                    } else {
                        activeTranscript?.content ?: activeTranscript?.raw.orEmpty()
                    }
                    if (plain.isNotBlank()) onCopyText(plain)
                },
                modifier = Modifier.size(34.dp),
            ) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy transcript", modifier = Modifier.size(18.dp))
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (editMode && !showTranslated) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Edit mode — tap any line to edit text",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                TextButton(
                    onClick = { editMode = false; editingIndex = null },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) { Text("Done") }
            }
        }

        if (showFind) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = findQuery,
                        onValueChange = { findQuery = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text("Find words or speaker...") },
                        shape = speakrLook.fieldShape,
                    )
                    if (q.isNotEmpty()) {
                        Text(
                            "${visibleSegments.size} hit${if (visibleSegments.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelMedium.merge(MonoTextStyle),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                if (!showTranslated && q.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = replaceText,
                            onValueChange = { replaceText = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            placeholder = { Text("Replace with...") },
                            shape = speakrLook.fieldShape,
                        )
                        Button(
                            onClick = {
                                val regex = Regex(Regex.escape(findQuery.trim()), RegexOption.IGNORE_CASE)
                                val updated = segments.map { seg ->
                                    if (regex.containsMatchIn(seg.text)) {
                                        seg.copy(text = regex.replace(seg.text, Regex.escapeReplacement(replaceText)))
                                    } else {
                                        seg
                                    }
                                }
                                onSaveSegments(updated)
                                findQuery = ""
                                replaceText = ""
                            },
                            enabled = visibleSegments.isNotEmpty(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        ) { Text("Replace all") }
                    }
                }
            }
        }

        val isTranscribing = activeJob?.isTranscriptionJob() == true ||
            recordingStatus.lowercase() in setOf("transcribing", "queued", "processing")
        val isTranslating = activeJob?.isTranslationJob() == true

        if (isLoading && segments.isEmpty() && activeTranscript == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (segments.isEmpty()) {
            val rawText = activeTranscript?.content ?: activeTranscript?.raw.orEmpty()
            if (rawText.isBlank() && (isTranscribing || isTranslating)) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    SpeakrCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = activeJob?.stageDetail?.takeIf { it.isNotBlank() }
                                        ?: if (isTranslating) "Translating transcript…" else "Transcribing audio…",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "The transcript will appear automatically as soon as it finishes.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            } else if (rawText.isBlank()) {
                EmptyStateView(
                    icon = Icons.Outlined.Description,
                    title = "No transcript available",
                    subtitle = "This recording has not been transcribed yet.",
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                ) {
                    SpeakrCard(modifier = Modifier.fillMaxWidth()) {
                        Text(rawText, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        } else {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 84.dp),
                ) {
                    items(rows, key = { it.stableKey }) { row ->
                        when (row) {
                            is TranscriptRow.SpeakerHeader -> {
                                val speakerCol = SpeakrColors.speakerColor(row.colorIndex, speakrLook.dark)
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    if (row.runIndex > 0) {
                                        Spacer(Modifier.height(10.dp))
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                        Spacer(Modifier.height(10.dp))
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 4.dp, bottom = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        if (row.speaker != null) {
                                            SpeakerPill(
                                                name = row.speaker,
                                                colorIndex = row.colorIndex,
                                                onClick = { onOpenSpeakers(row.speaker) },
                                            )
                                        }
                                        Text(
                                            text = formatDuration(row.startSec),
                                            style = MaterialTheme.typography.labelSmall.merge(MonoTextStyle),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        if (row.runIndex == 0 && !showTranslated && !editMode) {
                                            Spacer(Modifier.weight(1f))
                                            Text(
                                                text = "Hold line to edit",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                            )
                                        }
                                    }
                                }
                            }

                            is TranscriptRow.SegmentLine -> {
                                val segIdx = row.segIndex
                                val seg = row.segment
                                val isCurrent = segIdx == activeSegIdx
                                val speakerCol = SpeakrColors.speakerColor(row.colorIndex, speakrLook.dark)
                                val railColor = if (row.hasSpeaker) {
                                    speakerCol.fg.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Min)
                                        .padding(bottom = if (row.isLastInRun) 4.dp else 1.dp),
                                ) {
                                    // Quiet, steady left speaker rail (never flashes on/off)
                                    Box(
                                        modifier = Modifier
                                            .padding(start = 4.dp, end = 8.dp)
                                            .width(2.5.dp)
                                            .fillMaxHeight()
                                            .background(railColor),
                                    )
                                    if (editingIndex == segIdx) {
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(vertical = 4.dp),
                                        ) {
                                            OutlinedTextField(
                                                value = editText,
                                                onValueChange = { editText = it },
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = speakrLook.fieldShape,
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                TextButton(onClick = { editingIndex = null }) { Text("Cancel") }
                                                Button(
                                                    onClick = {
                                                        val updated = segments.toMutableList()
                                                        updated[segIdx] = seg.copy(text = editText)
                                                        onSaveSegments(updated)
                                                        editingIndex = null
                                                    },
                                                ) { Text("Save") }
                                            }
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (isCurrent) speakrLook.palette.rowSelected
                                                    else androidx.compose.ui.graphics.Color.Transparent,
                                                )
                                                .combinedClickable(
                                                    onClick = {
                                                        if (editMode && !showTranslated) {
                                                            editingIndex = segIdx
                                                            editText = seg.text
                                                        } else {
                                                            onSeekToSec(seg.startSec)
                                                        }
                                                    },
                                                    onLongClick = {
                                                        if (!showTranslated) {
                                                            editingIndex = segIdx
                                                            editText = seg.text
                                                        }
                                                    },
                                                )
                                                .padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Text(
                                                text = formatDuration(seg.startSec),
                                                style = MaterialTheme.typography.labelSmall.merge(MonoTextStyle),
                                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                                modifier = Modifier.padding(top = 3.dp),
                                            )
                                            Text(
                                                text = seg.text,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = if (isCurrent) FontWeight.Medium else FontWeight.Normal,
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (editMode && !showTranslated) {
                                                Icon(
                                                    Icons.Outlined.Edit,
                                                    contentDescription = "Edit line",
                                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                                    modifier = Modifier.padding(top = 3.dp).size(15.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (showReturnToPlaying && activeRowIndex >= 0) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            followPlayer = true
                            val viewportH = listState.layoutInfo.viewportSize.height
                            val offset = if (viewportH > 0) -(viewportH / 4) else -140
                            coroutineScope.launch { listState.animateScrollToItem(activeRowIndex, offset) }
                        },
                        icon = { Icon(Icons.Outlined.MyLocation, null, Modifier.size(18.dp)) },
                        text = {
                            val ts = currentPlaybackSec?.let { formatDuration(it) }
                            Text(if (ts != null) "Follow · $ts" else "Jump to playing")
                        },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun NotesTabContent(
    notes: String,
    currentPlaybackSec: Double? = null,
    onSaveNotes: (String) -> Unit,
) {
    var draft by remember { mutableStateOf(notes) }
    var dirty by remember { mutableStateOf(false) }
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(notes) {
        if (!dirty) draft = notes
    }

    val headerRow: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SectionLabel("Personal Notes")
            Button(
                onClick = { onSaveNotes(draft); dirty = false },
                enabled = dirty,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Icon(Icons.Outlined.Check, null, Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (dirty) "Save" else "Saved")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        headerRow()
        RichMarkdownEditor(
            value = draft,
            onValueChange = { draft = it; dirty = true },
            placeholder = "Write personal notes for this recording...",
            fillAvailableHeight = true,
            timestampLabel = formatDuration(currentPlaybackSec ?: 0.0),
            onInsertTimestamp = { "[${formatDuration(currentPlaybackSec ?: 0.0)}]" },
            isFullscreen = false,
            onToggleFullscreen = { fullscreen = true },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )
    }

    if (fullscreen) {
        Dialog(
            onDismissRequest = { fullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    headerRow()
                    RichMarkdownEditor(
                        value = draft,
                        onValueChange = { draft = it; dirty = true },
                        placeholder = "Write personal notes for this recording...",
                        fillAvailableHeight = true,
                        timestampLabel = formatDuration(currentPlaybackSec ?: 0.0),
                        onInsertTimestamp = { "[${formatDuration(currentPlaybackSec ?: 0.0)}]" },
                        isFullscreen = true,
                        onToggleFullscreen = { fullscreen = false },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                }
            }
        }
    }
}

/**
 * Speaking-time breakdown and turn statistics tab (reuses computeSpeakerStats from SpeakerIdSheet
 * so there is one source of truth for speaker duration and share calculations).
 */
@Composable
fun SpeakerStatsTabContent(
    segments: List<TranscriptSegmentDto>,
    onPlaySampleAt: (Double) -> Unit,
    onIdentifySpeaker: (String) -> Unit,
) {
    val stats = remember(segments) { computeSpeakerStats(segments) }
    val wordsBySpeaker = remember(segments) {
        segments.filter { !it.speaker.isNullOrBlank() }
            .groupBy { it.speaker!!.trim() }
            .mapValues { (_, list) ->
                list.sumOf { it.text.trim().split(Regex("\\s+")).count { w -> w.isNotBlank() } }
            }
    }

    if (stats.isEmpty()) {
        EmptyStateView(
            icon = Icons.Outlined.BarChart,
            title = "No speaker statistics yet",
            subtitle = "Speaker speaking-time analytics appear once a diarized transcript is ready.",
            modifier = Modifier.fillMaxSize(),
        )
        return
    }

    val totalSec = stats.sumOf { it.totalSeconds }.coerceAtLeast(1.0)
    val totalWords = wordsBySpeaker.values.sum()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            SpeakrCard(modifier = Modifier.fillMaxWidth()) {
                SectionLabel("Conversation Overview")
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("${stats.size}", style = MaterialTheme.typography.titleLarge)
                        Text("Speakers", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column {
                        Text(formatDuration(totalSec), style = MaterialTheme.typography.titleLarge.merge(MonoTextStyle))
                        Text("Talk time", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column {
                        Text("$totalWords", style = MaterialTheme.typography.titleLarge.merge(MonoTextStyle))
                        Text("Words", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        items(stats, key = { it.label }) { info ->
            val spkCol = SpeakrColors.speakerColor(info.colorIndex, speakrLook.palette.dark)
            val words = wordsBySpeaker[info.label] ?: 0
            val wpm = if (info.totalSeconds >= 5.0) ((words / info.totalSeconds) * 60.0).toInt() else 0
            val pct = (info.shareFraction * 100f).toInt()

            SpeakrCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SpeakerPill(
                        name = info.label,
                        colorIndex = info.colorIndex,
                        onClick = { onIdentifySpeaker(info.label) },
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "${formatDuration(info.totalSeconds)} · $pct%",
                            style = MaterialTheme.typography.labelMedium.merge(MonoTextStyle),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        IconButton(
                            onClick = { onPlaySampleAt(info.sampleStartSec) },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = "Play speaker sample", modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { info.shareFraction.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = spkCol.fg,
                    trackColor = spkCol.bg,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "${info.segmentCount} turn${if (info.segmentCount == 1) "" else "s"} · $words words",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (wpm > 0) {
                        Text(
                            "$wpm wpm",
                            style = MaterialTheme.typography.bodySmall.merge(MonoTextStyle),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RecordingChatTabContent(
    turns: List<AmbroseChatTurn>,
    isBusy: Boolean,
    recordingTitlesById: Map<Long, String> = emptyMap(),
    onSend: (String) -> Unit,
    onJumpToTimestamp: (Double) -> Unit,
    onOpenCitationRecording: (Long, Double?) -> Unit = { _, _ -> },
) {
    AmbroseChatPane(
        turns = turns,
        isBusy = isBusy,
        recordingTitlesById = recordingTitlesById,
        emptyTitle = "Ask Ambrose about this recording",
        emptySubtitle = "Answers include numbered clickable timestamp citations to jump straight to the audio.",
        starterPrompts = listOf(
            "List all action items and owners",
            "Summarize the key decisions",
            "What open questions remain?",
        ),
        busyLabel = "Ambrose is thinking...",
        inputPlaceholder = "Ask Ambrose...",
        onSend = onSend,
        onClickCitation = { cite ->
            if (cite.recordingId != null) {
                onOpenCitationRecording(cite.recordingId, cite.startSec)
            } else if (cite.startSec != null) {
                onJumpToTimestamp(cite.startSec)
            }
        },
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    )
}

@Composable
fun EventsTabContent(
    events: List<CalendarEventDto>,
    onDeleteEvent: (Long) -> Unit = {},
) {
    val ctx = LocalContext.current
    if (events.isEmpty()) {
        EmptyStateView(
            icon = Icons.Outlined.Event,
            title = "No calendar events extracted",
            subtitle = "Dates and meetings detected in the recording will appear here.",
            modifier = Modifier.fillMaxSize(),
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(events, key = { it.id }) { ev ->
            SpeakrCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(ev.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { onDeleteEvent(ev.id) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Delete event", tint = speakrLook.palette.danger, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.height(4.dp))
                if (!ev.startTime.isNullOrBlank()) {
                    Text(
                        text = buildString {
                            append(ev.startTime)
                            ev.endTime?.let { append(" → $it") }
                        },
                        style = MaterialTheme.typography.bodySmall.merge(MonoTextStyle),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (!ev.location.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text("Location: ${ev.location}", style = MaterialTheme.typography.bodySmall)
                }
                if (!ev.description.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(ev.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_INSERT).apply {
                            data = CalendarContract.Events.CONTENT_URI
                            putExtra(CalendarContract.Events.TITLE, ev.title)
                            putExtra(CalendarContract.Events.DESCRIPTION, ev.description.orEmpty())
                            putExtra(CalendarContract.Events.EVENT_LOCATION, ev.location.orEmpty())
                        }
                        runCatching { ctx.startActivity(intent) }
                    },
                ) {
                    Icon(Icons.Outlined.CalendarToday, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add to Calendar")
                }
            }
        }
    }
}

@Composable
fun AttachmentsTabContent(
    attachments: List<AttachmentDto>,
    onAdd: () -> Unit,
    onOpen: (String, String) -> Unit,
    onDelete: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SectionLabel("Attachments (${attachments.size})")
            SpeakrActionPill(
                label = "Attach file",
                icon = Icons.Outlined.Add,
                active = true,
                onClick = onAdd,
            )
        }
        Spacer(Modifier.height(10.dp))
        if (attachments.isEmpty()) {
            EmptyStateView(
                icon = Icons.Outlined.AttachFile,
                title = "No attachments",
                subtitle = "Attach slides, PDFs, images, or meeting handouts to keep them alongside this recording.",
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(attachments, key = { it.id }) { att ->
                    SpeakrCard(
                        onClick = { onOpen(att.id, att.filename) },
                        contentPadding = PaddingValues(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.AttachFile, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(att.filename, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${formatFileSize(att.fileSize)} · ${att.contentType}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { onDelete(att.id) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete attachment", tint = speakrLook.palette.danger)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailsTabContent(
    recording: RecordingItem,
    onOpenFolders: () -> Unit,
    onOpenTags: () -> Unit,
    onUpdateMetadata: (meetingDate: String?, participants: String?, deletionExempt: Boolean) -> Unit = { _, _, _ -> },
    onOpenReprocess: () -> Unit = {},
    onResetStatus: () -> Unit = {},
) {
    var meetingDate by remember(recording.id, recording.meetingDate) {
        mutableStateOf(recording.meetingDate?.substringBefore("T").orEmpty())
    }
    var participants by remember(recording.id, recording.participants) {
        mutableStateOf(recording.participants.orEmpty())
    }
    var deletionExempt by remember(recording.id, recording.deletionExempt) {
        mutableStateOf(recording.deletionExempt)
    }
    val metaDirty = meetingDate != recording.meetingDate?.substringBefore("T").orEmpty() ||
        participants != recording.participants.orEmpty() ||
        deletionExempt != recording.deletionExempt

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SpeakrCard(modifier = Modifier.fillMaxWidth()) {
            SectionLabel("Recording Info")
            Spacer(Modifier.height(10.dp))
            DetailRow("Status", recording.status.replaceFirstChar { it.uppercase() })
            DetailRow("Duration", formatDuration(recording.audioDuration))
            DetailRow("File size", formatFileSize(recording.fileSize))
            DetailRow("Created", formatShortDate(recording.createdAt))
            if (!recording.ownerName.isNullOrBlank()) {
                DetailRow("Owner", recording.ownerName)
            }
        }

        SpeakrCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionLabel("Metadata & Retention")
                if (metaDirty) {
                    Button(
                        onClick = {
                            onUpdateMetadata(
                                meetingDate.trim().takeIf { it.isNotBlank() },
                                participants.trim().takeIf { it.isNotBlank() },
                                deletionExempt,
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    ) { Text("Save") }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = meetingDate,
                onValueChange = { meetingDate = it },
                label = { Text("Meeting date (YYYY-MM-DD)") },
                placeholder = { Text("2026-12-17") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = speakrLook.fieldShape,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = participants,
                onValueChange = { participants = it },
                label = { Text("Participants") },
                placeholder = { Text("Alice, Bob, Priya...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = speakrLook.fieldShape,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Protect from auto-deletion", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Exempt this recording from retention cleanup",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = deletionExempt,
                    onCheckedChange = {
                        deletionExempt = it
                        onUpdateMetadata(
                            meetingDate.trim().takeIf { s -> s.isNotBlank() },
                            participants.trim().takeIf { s -> s.isNotBlank() },
                            it,
                        )
                    },
                )
            }
        }

        SpeakrCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionLabel("Organization")
                Row {
                    TextButton(onClick = onOpenFolders) { Text("Folder") }
                    TextButton(onClick = onOpenTags) { Text("Tags") }
                }
            }
            Spacer(Modifier.height(6.dp))
            DetailRow("Folder", recording.folderName ?: "None")
            Spacer(Modifier.height(8.dp))
            if (recording.tags.isEmpty()) {
                Text("No tags assigned", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    recording.tags.forEach { TagPill(name = it.name, hexColor = it.color) }
                }
            }
        }

        SpeakrCard(modifier = Modifier.fillMaxWidth()) {
            SectionLabel("Processing Actions")
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!recording.audioDeleted) {
                    OutlinedButton(onClick = onOpenReprocess, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.GraphicEq, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Re-transcribe")
                    }
                }
                if (recording.status.lowercase() in setOf("processing", "transcribing", "summarizing", "queued", "failed", "error")) {
                    OutlinedButton(onClick = onResetStatus, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Refresh, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reset status")
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
    }
}

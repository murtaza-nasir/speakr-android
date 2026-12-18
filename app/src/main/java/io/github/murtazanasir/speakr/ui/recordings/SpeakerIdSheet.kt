package io.github.murtazanasir.speakr.ui.recordings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.automirrored.outlined.MergeType
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.murtazanasir.speakr.data.api.TranscriptSegmentDto
import io.github.murtazanasir.speakr.data.api.VoiceSuggestionDto
import io.github.murtazanasir.speakr.data.db.SpeakerEntity
import io.github.murtazanasir.speakr.ui.look.MonoTextStyle
import io.github.murtazanasir.speakr.ui.look.SectionLabel
import io.github.murtazanasir.speakr.ui.look.SpeakrActionPill
import io.github.murtazanasir.speakr.ui.look.SpeakrColors
import io.github.murtazanasir.speakr.ui.look.StatusPill
import io.github.murtazanasir.speakr.ui.look.StatusTone
import io.github.murtazanasir.speakr.ui.look.formatDuration
import io.github.murtazanasir.speakr.ui.look.speakrLook
import io.github.murtazanasir.speakr.ui.shell.LocalAdaptiveLayout

data class SpeakerStatInfo(
    val label: String,
    val colorIndex: Int,
    val totalSeconds: Double,
    val segmentCount: Int,
    val shareFraction: Float,
    val sampleStartSec: Double,
    val sampleQuotes: List<Pair<Double, String>>,
    val firstAppearanceIndex: Int,
)

enum class SpeakerSortOrder(val label: String) {
    TALK_TIME("Talk time"),
    ORDER("Order"),
    NAME("Name"),
}

fun computeSpeakerStats(segments: List<TranscriptSegmentDto>): List<SpeakerStatInfo> {
    val ordered = SpeakrColors.speakerIndex(segments.mapNotNull { it.speaker })
    if (ordered.isEmpty()) return emptyList()
    val grouped = segments.filter { !it.speaker.isNullOrBlank() }.groupBy { it.speaker!!.trim() }
    val durations = grouped.mapValues { (_, list) ->
        list.sumOf { (it.endSec - it.startSec).coerceAtLeast(0.5) }
    }
    val totalDur = durations.values.sum().coerceAtLeast(1.0)
    return ordered.entries.mapIndexed { appearIdx, (label, colorIdx) ->
        val list = grouped[label].orEmpty()
        val dur = durations[label] ?: 0.0
        // Pick the longest clean segment for the audio sample preview
        val bestSample = list.maxByOrNull { (it.endSec - it.startSec) } ?: list.firstOrNull()
        val quotes = list.take(5).map { it.startSec to it.text }
        SpeakerStatInfo(
            label = label,
            colorIndex = colorIdx,
            totalSeconds = dur,
            segmentCount = list.size,
            shareFraction = (dur / totalDur).toFloat().coerceIn(0f, 1f),
            sampleStartSec = bestSample?.startSec ?: 0.0,
            sampleQuotes = quotes,
            firstAppearanceIndex = appearIdx,
        )
    }
}

/**
 * Full-parity Speaker Identification modal (matching Speakr web's templates/modals/speaker-modal.html):
 *  - Sort by Talk time / Order / Name
 *  - Per-speaker talk-time bar, "Me" checkbox, Play sample clip, saved-speaker autocomplete chips
 *  - Voice-match suggestions with confidence % and one-tap Accept
 *  - "Auto-ID with AI" button that runs LLM identification and populates reviewable AI suggestion badges
 *  - Collapsible Minor Speakers (<10s) section with bulk "Merge all into..." picker
 *  - "Regenerate summary after saving" option
 *  - Two-pane layout on unfolded Pixel Fold / Tablet showing sample quotes beside the speaker list.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeakerIdentificationSheet(
    segments: List<TranscriptSegmentDto>,
    knownSpeakers: List<SpeakerEntity>,
    currentUserDisplayName: String,
    voiceSuggestions: Map<String, List<VoiceSuggestionDto>>,
    aiSuggestions: Map<String, String>,
    isRunningAi: Boolean,
    initialSelectedSpeaker: String? = null,
    onRunAiIdentify: () -> Unit,
    onPlaySampleAt: (Double) -> Unit,
    onApply: (mapping: Map<String, String>, regenerateSummary: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val layout = LocalAdaptiveLayout.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val stats = remember(segments) { computeSpeakerStats(segments) }

    var sortOrder by remember { mutableStateOf(SpeakerSortOrder.TALK_TIME) }
    var selectedLabel by remember(stats, initialSelectedSpeaker) {
        mutableStateOf(initialSelectedSpeaker ?: stats.firstOrNull()?.label)
    }
    var showMinor by remember { mutableStateOf(false) }
    var showMergeMinorMenu by remember { mutableStateOf(false) }
    var regenerateSummary by remember { mutableStateOf(false) }

    val nameMap = remember(stats) {
        mutableStateMapOf<String, String>().apply {
            stats.forEach { put(it.label, it.label) }
        }
    }
    val isMeMap = remember(stats) { mutableStateMapOf<String, Boolean>() }
    val aiAppliedLabels = remember { mutableStateMapOf<String, Boolean>() }

    // Apply incoming AI suggestions when Auto-ID completes
    LaunchedEffect(aiSuggestions) {
        if (aiSuggestions.isNotEmpty()) {
            aiSuggestions.forEach { (orig, suggested) ->
                if (suggested.isNotBlank() && orig in nameMap) {
                    nameMap[orig] = suggested
                    aiAppliedLabels[orig] = true
                    isMeMap[orig] = currentUserDisplayName.isNotBlank() &&
                        suggested.equals(currentUserDisplayName, ignoreCase = true)
                }
            }
        }
    }

    val sorted = remember(stats, sortOrder) {
        when (sortOrder) {
            SpeakerSortOrder.TALK_TIME -> stats.sortedByDescending { it.totalSeconds }
            SpeakerSortOrder.ORDER -> stats.sortedBy { it.firstAppearanceIndex }
            SpeakerSortOrder.NAME -> stats.sortedBy { it.label.lowercase() }
        }
    }
    val mainSpeakers = remember(sorted) {
        val m = sorted.filter { it.totalSeconds >= 10.0 }
        if (m.isEmpty()) sorted else m
    }
    val minorSpeakers = remember(sorted, mainSpeakers) {
        if (mainSpeakers.size == sorted.size) emptyList() else sorted.filter { it.totalSeconds < 10.0 }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .padding(horizontal = 16.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Identify Speakers", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${stats.size} speaker${if (stats.size == 1) "" else "s"} detected",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SpeakrActionPill(
                    label = if (isRunningAi) "Analyzing..." else "Auto-ID with AI",
                    icon = Icons.Outlined.AutoAwesome,
                    loading = isRunningAi,
                    enabled = !isRunningAi && stats.isNotEmpty(),
                    onClick = onRunAiIdentify,
                )
            }

            Spacer(Modifier.height(8.dp))

            // Sort bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Sort:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SpeakerSortOrder.entries.forEach { order ->
                    val active = sortOrder == order
                    AssistChip(
                        onClick = { sortOrder = order },
                        label = {
                            Text(
                                order.label,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        },
                    )
                }
            }

            if (aiSuggestions.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(speakrLook.palette.infoContainer)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "AI suggested ${aiSuggestions.size} speaker name${if (aiSuggestions.size == 1) "" else "s"} — review or edit below, then tap Save Speakers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = speakrLook.palette.onInfoContainer,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            val listContent: @Composable (Modifier) -> Unit = { mod ->
                LazyColumn(
                    modifier = mod,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                ) {
                    items(mainSpeakers, key = { it.label }) { info ->
                        SpeakerEditorRow(
                            info = info,
                            value = nameMap[info.label].orEmpty(),
                            isMe = isMeMap[info.label] == true,
                            isSelected = selectedLabel == info.label,
                            isAiSuggested = aiAppliedLabels[info.label] == true,
                            voiceMatches = voiceSuggestions[info.label].orEmpty(),
                            knownSpeakers = knownSpeakers,
                            currentUserDisplayName = currentUserDisplayName,
                            onSelect = { selectedLabel = info.label },
                            onNameChange = { next ->
                                nameMap[info.label] = next
                                aiAppliedLabels.remove(info.label)
                            },
                            onToggleMe = { checked ->
                                isMeMap[info.label] = checked
                                if (checked && currentUserDisplayName.isNotBlank()) {
                                    // Uncheck others
                                    isMeMap.keys.toList().forEach { k -> if (k != info.label) isMeMap[k] = false }
                                    nameMap[info.label] = currentUserDisplayName
                                }
                            },
                            onPlaySample = { onPlaySampleAt(info.sampleStartSec) },
                        )
                    }

                    if (minorSpeakers.isNotEmpty()) {
                        item(key = "minor_header") {
                            Surface(
                                shape = speakrLook.fieldShape,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showMinor = !showMinor }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        if (showMinor) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "${minorSpeakers.size} minor speaker${if (minorSpeakers.size == 1) "" else "s"} (< 10s)",
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Box {
                                        TextButton(onClick = { showMergeMinorMenu = true }) {
                                            Icon(Icons.AutoMirrored.Outlined.MergeType, null, Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Merge all")
                                        }
                                        DropdownMenu(
                                            expanded = showMergeMinorMenu,
                                            onDismissRequest = { showMergeMinorMenu = false },
                                        ) {
                                            mainSpeakers.forEach { target ->
                                                val targetName = nameMap[target.label]?.takeIf { it.isNotBlank() } ?: target.label
                                                DropdownMenuItem(
                                                    text = { Text("Merge into $targetName") },
                                                    onClick = {
                                                        minorSpeakers.forEach { m -> nameMap[m.label] = targetName }
                                                        showMergeMinorMenu = false
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (showMinor) {
                            items(minorSpeakers, key = { it.label }) { info ->
                                SpeakerEditorRow(
                                    info = info,
                                    value = nameMap[info.label].orEmpty(),
                                    isMe = isMeMap[info.label] == true,
                                    isSelected = selectedLabel == info.label,
                                    isAiSuggested = aiAppliedLabels[info.label] == true,
                                    voiceMatches = voiceSuggestions[info.label].orEmpty(),
                                    knownSpeakers = knownSpeakers,
                                    currentUserDisplayName = currentUserDisplayName,
                                    onSelect = { selectedLabel = info.label },
                                    onNameChange = { nameMap[info.label] = it },
                                    onToggleMe = { checked ->
                                        isMeMap[info.label] = checked
                                        if (checked && currentUserDisplayName.isNotBlank()) nameMap[info.label] = currentUserDisplayName
                                    },
                                    onPlaySample = { onPlaySampleAt(info.sampleStartSec) },
                                )
                            }
                        }
                    }
                }
            }

            if (layout.showTwoPaneListDetail) {
                val activeInfo = stats.firstOrNull { it.label == selectedLabel } ?: stats.firstOrNull()
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    listContent(Modifier.weight(0.55f).fillMaxHeight())
                    VerticalDivider(Modifier.padding(horizontal = 10.dp))
                    Column(modifier = Modifier.weight(0.45f).fillMaxHeight()) {
                        SectionLabel("Sample lines — ${activeInfo?.label ?: ""}")
                        Spacer(Modifier.height(8.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(activeInfo?.sampleQuotes.orEmpty()) { (sec, text) ->
                                Surface(
                                    shape = speakrLook.fieldShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(speakrLook.fieldShape)
                                        .clickable { onPlaySampleAt(sec) },
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            formatDuration(sec),
                                            style = MaterialTheme.typography.labelSmall.merge(MonoTextStyle),
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        Text(text, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                listContent(Modifier.weight(1f).fillMaxWidth())
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { regenerateSummary = !regenerateSummary }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = regenerateSummary, onCheckedChange = { regenerateSummary = it })
                Text("Regenerate AI summary with updated speaker names", style = MaterialTheme.typography.bodySmall)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                Button(
                    onClick = {
                        val cleaned = nameMap.filterValues { it.isNotBlank() }
                        onApply(cleaned, regenerateSummary)
                        onDismiss()
                    },
                    enabled = stats.isNotEmpty(),
                    modifier = Modifier.weight(1.4f),
                ) {
                    Icon(Icons.Outlined.Check, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Speakers")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpeakerEditorRow(
    info: SpeakerStatInfo,
    value: String,
    isMe: Boolean,
    isSelected: Boolean,
    isAiSuggested: Boolean,
    voiceMatches: List<VoiceSuggestionDto>,
    knownSpeakers: List<SpeakerEntity>,
    currentUserDisplayName: String,
    onSelect: () -> Unit,
    onNameChange: (String) -> Unit,
    onToggleMe: (Boolean) -> Unit,
    onPlaySample: () -> Unit,
) {
    val sc = SpeakrColors.speakerColor(info.colorIndex, speakrLook.dark)
    val pct = (info.shareFraction * 100).toInt()

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(speakrLook.cardShape)
            .clickable(onClick = onSelect),
        shape = speakrLook.cardShape,
        color = if (isSelected) speakrLook.palette.rowSelected.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            if (isSelected) 1.5.dp else 1.dp,
            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(sc.fg))
                Text(
                    text = info.label,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (isAiSuggested) {
                    StatusPill(text = "AI suggested", tone = StatusTone.INFO)
                }
                if (currentUserDisplayName.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { onToggleMe(!isMe) },
                    ) {
                        Checkbox(checked = isMe, onCheckedChange = onToggleMe, modifier = Modifier.size(28.dp))
                        Text("Me", style = MaterialTheme.typography.labelMedium)
                    }
                }
                IconButton(onClick = onPlaySample, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Play voice sample", tint = MaterialTheme.colorScheme.primary)
                }
            }

            // Talk-time stats + share bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "${formatDuration(info.totalSeconds)} ($pct%) · ${info.segmentCount} turns",
                    style = MaterialTheme.typography.bodySmall.merge(MonoTextStyle),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LinearProgressIndicator(
                    progress = { info.shareFraction },
                    modifier = Modifier.weight(1f).height(5.dp).clip(CircleShape),
                    color = sc.fg,
                    trackColor = sc.bg,
                )
            }

            // Voice-match suggestions from embeddings
            if (voiceMatches.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    voiceMatches.take(2).forEach { match ->
                        val sim = match.similarity?.toInt() ?: ((match.confidence ?: 0.0) * 100).toInt()
                        AssistChip(
                            onClick = { onNameChange(match.name) },
                            label = { Text("Voice match: ${match.name} ($sim%)") },
                        )
                    }
                }
            }

            // Name field
            OutlinedTextField(
                value = value,
                onValueChange = onNameChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !isMe,
                placeholder = { Text("Enter speaker name...") },
                shape = speakrLook.fieldShape,
            )

            // Quick-pick autocomplete chips from saved speakers
            val quickPicks = remember(knownSpeakers, value) {
                val q = value.trim().lowercase()
                knownSpeakers.filter {
                    q.isEmpty() || q == info.label.lowercase() || it.name.lowercase().contains(q)
                }.take(5)
            }
            if (!isMe && quickPicks.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    quickPicks.forEach { spk ->
                        AssistChip(
                            onClick = { onNameChange(spk.name) },
                            label = { Text(spk.name, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }
        }
    }
}

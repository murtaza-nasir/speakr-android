package io.github.murtazanasir.speakr.ui.organize

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MergeType
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.murtazanasir.speakr.data.api.TranscriptionConnectorDto
import io.github.murtazanasir.speakr.data.db.FolderEntity
import io.github.murtazanasir.speakr.data.db.SpeakerEntity
import io.github.murtazanasir.speakr.data.db.TagEntity
import io.github.murtazanasir.speakr.ui.look.SectionLabel
import io.github.murtazanasir.speakr.ui.look.SpeakrColors
import io.github.murtazanasir.speakr.ui.look.SpeakrSheetHeader
import io.github.murtazanasir.speakr.ui.look.speakrLook

val ORGANIZER_PALETTE = listOf(
    "#2563EB", "#0F766E", "#10B981", "#7C3AED", "#E11D48", "#D97706",
    "#0284C7", "#4F46E5", "#DB2777", "#DC2626", "#65A30D", "#64748B",
)

/** Common editable fields shared by Folders and Tags in Speakr. */
private data class OrganizerCommonDraft(
    val name: String,
    val color: String,
    val customPrompt: String,
    val titlePrompt: String,
    val defaultLanguage: String,
    val defaultModel: String,
    val defaultHotwords: String,
    val defaultInitialPrompt: String,
    val minSpeakersText: String,
    val maxSpeakersText: String,
    val protectFromDeletion: Boolean,
    val retentionDaysText: String,
)

data class FolderFormValues(
    val id: Long? = null,
    val name: String = "",
    val color: String = "#10B981",
    val parentId: Long? = null,
    val customPrompt: String = "",
    val titlePrompt: String = "",
    val defaultLanguage: String = "",
    val defaultTranscriptionModel: String = "",
    val defaultHotwords: String = "",
    val defaultInitialPrompt: String = "",
    val defaultMinSpeakers: Int? = null,
    val defaultMaxSpeakers: Int? = null,
    val retentionDays: Int? = null,
    val protectFromDeletion: Boolean = false,
)

data class TagFormValues(
    val id: Long? = null,
    val name: String = "",
    val color: String = "#2563EB",
    val customPrompt: String = "",
    val titlePrompt: String = "",
    val defaultLanguage: String = "",
    val defaultTranscriptionModel: String = "",
    val defaultHotwords: String = "",
    val defaultInitialPrompt: String = "",
    val defaultMinSpeakers: Int? = null,
    val defaultMaxSpeakers: Int? = null,
    val retentionDays: Int? = null,
    val protectFromDeletion: Boolean = false,
    val isAutoProcess: Boolean = false,
)

/**
 * Full-parity Folder Create & Edit sheet (mirrors Speakr web's organizer_modals.html).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FolderEditorSheet(
    editing: FolderEntity?,
    allFolders: List<FolderEntity>,
    connector: TranscriptionConnectorDto?,
    onSave: (FolderFormValues) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(editing) {
        mutableStateOf(
            OrganizerCommonDraft(
                name = editing?.name.orEmpty(),
                color = editing?.color ?: "#10B981",
                customPrompt = editing?.customPrompt.orEmpty(),
                titlePrompt = editing?.titlePrompt.orEmpty(),
                defaultLanguage = editing?.defaultLanguage.orEmpty(),
                defaultModel = editing?.defaultTranscriptionModel.orEmpty(),
                defaultHotwords = editing?.defaultHotwords.orEmpty(),
                defaultInitialPrompt = editing?.defaultInitialPrompt.orEmpty(),
                minSpeakersText = editing?.defaultMinSpeakers?.toString().orEmpty(),
                maxSpeakersText = editing?.defaultMaxSpeakers?.toString().orEmpty(),
                protectFromDeletion = editing?.protectFromDeletion == true || editing?.retentionDays == -1,
                retentionDaysText = editing?.retentionDays?.takeIf { it > 0 }?.toString().orEmpty(),
            ),
        )
    }
    var parentId by remember(editing) { mutableStateOf(editing?.parentId) }
    val eligibleParents = remember(allFolders, editing) { allFolders.filter { it.id != editing?.id } }

    OrganizerEditorScaffold(
        title = if (editing == null) "New Folder" else "Edit Folder",
        nameLabel = "Folder name",
        summaryPlaceholder = "Applied automatically to recordings in this folder...",
        retentionSectionTitle = "Retention & Protection",
        protectSubtitle = "Never automatically purge recordings in this folder",
        confirmLabel = if (editing == null) "Create Folder" else "Save Changes",
        draft = draft,
        onDraftChange = { draft = it },
        connector = connector,
        expandPromptsInitially = draft.customPrompt.isNotBlank() || draft.titlePrompt.isNotBlank(),
        onDismiss = onDismiss,
        onConfirm = {
            onSave(
                FolderFormValues(
                    id = editing?.id,
                    name = draft.name.trim(),
                    color = draft.color.trim().ifBlank { "#10B981" },
                    parentId = parentId,
                    customPrompt = draft.customPrompt.trim(),
                    titlePrompt = draft.titlePrompt.trim(),
                    defaultLanguage = draft.defaultLanguage.trim(),
                    defaultTranscriptionModel = draft.defaultModel.trim(),
                    defaultHotwords = draft.defaultHotwords.trim(),
                    defaultInitialPrompt = draft.defaultInitialPrompt.trim(),
                    defaultMinSpeakers = draft.minSpeakersText.toIntOrNull(),
                    defaultMaxSpeakers = draft.maxSpeakersText.toIntOrNull(),
                    retentionDays = draft.retentionDaysText.toIntOrNull(),
                    protectFromDeletion = draft.protectFromDeletion,
                ),
            )
            onDismiss()
        },
        afterColorContent = {
            if (eligibleParents.isNotEmpty()) {
                SectionLabel("Parent folder")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(
                        selected = parentId == null,
                        onClick = { parentId = null },
                        label = { Text("Top level") },
                    )
                    eligibleParents.forEach { p ->
                        FilterChip(
                            selected = parentId == p.id,
                            onClick = { parentId = p.id },
                            label = { Text(p.name) },
                        )
                    }
                }
            }
        },
    )
}

/**
 * Full-parity Tag Create & Edit sheet (mirrors Speakr web's organizer_modals.html).
 */
@Composable
fun TagEditorSheet(
    editing: TagEntity?,
    connector: TranscriptionConnectorDto?,
    autoProcessingEnabled: Boolean = false,
    onSave: (TagFormValues) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(editing) {
        mutableStateOf(
            OrganizerCommonDraft(
                name = editing?.name.orEmpty(),
                color = editing?.color ?: "#2563EB",
                customPrompt = editing?.customPrompt.orEmpty(),
                titlePrompt = editing?.titlePrompt.orEmpty(),
                defaultLanguage = editing?.defaultLanguage.orEmpty(),
                defaultModel = editing?.defaultTranscriptionModel.orEmpty(),
                defaultHotwords = editing?.defaultHotwords.orEmpty(),
                defaultInitialPrompt = editing?.defaultInitialPrompt.orEmpty(),
                minSpeakersText = editing?.defaultMinSpeakers?.toString().orEmpty(),
                maxSpeakersText = editing?.defaultMaxSpeakers?.toString().orEmpty(),
                protectFromDeletion = editing?.retentionDays == -1,
                retentionDaysText = editing?.retentionDays?.takeIf { it > 0 }?.toString().orEmpty(),
            ),
        )
    }
    var isAutoProcess by remember(editing) { mutableStateOf(editing?.isAutoProcess == true) }

    OrganizerEditorScaffold(
        title = if (editing == null) "New Tag" else "Edit Tag",
        nameLabel = "Tag name",
        summaryPlaceholder = "Stackable instructions for recordings with this tag...",
        retentionSectionTitle = if (autoProcessingEnabled) "Retention & Auto-Process" else "Retention & Protection",
        protectSubtitle = "Never automatically purge recordings with this tag",
        confirmLabel = if (editing == null) "Create Tag" else "Save Changes",
        draft = draft,
        onDraftChange = { draft = it },
        connector = connector,
        expandPromptsInitially = true,
        onDismiss = onDismiss,
        onConfirm = {
            onSave(
                TagFormValues(
                    id = editing?.id,
                    name = draft.name.trim(),
                    color = draft.color.trim().ifBlank { "#2563EB" },
                    customPrompt = draft.customPrompt.trim(),
                    titlePrompt = draft.titlePrompt.trim(),
                    defaultLanguage = draft.defaultLanguage.trim(),
                    defaultTranscriptionModel = draft.defaultModel.trim(),
                    defaultHotwords = draft.defaultHotwords.trim(),
                    defaultInitialPrompt = draft.defaultInitialPrompt.trim(),
                    defaultMinSpeakers = draft.minSpeakersText.toIntOrNull(),
                    defaultMaxSpeakers = draft.maxSpeakersText.toIntOrNull(),
                    retentionDays = draft.retentionDaysText.toIntOrNull(),
                    protectFromDeletion = draft.protectFromDeletion,
                    isAutoProcess = isAutoProcess,
                ),
            )
            onDismiss()
        },
        afterRetentionContent = {
            if (autoProcessingEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Apply to auto-processed files", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isAutoProcess, onCheckedChange = { isAutoProcess = it })
                }
            }
        },
    )
}

/**
 * Single canonical organizer form shared by FolderEditorSheet and TagEditorSheet so
 * color swatches, AI prompts, connector-aware transcription defaults, and retention
 * controls stay in 100% lockstep.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrganizerEditorScaffold(
    title: String,
    nameLabel: String,
    summaryPlaceholder: String,
    retentionSectionTitle: String,
    protectSubtitle: String,
    confirmLabel: String,
    draft: OrganizerCommonDraft,
    onDraftChange: (OrganizerCommonDraft) -> Unit,
    connector: TranscriptionConnectorDto?,
    expandPromptsInitially: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    afterColorContent: @Composable ColumnScope.() -> Unit = {},
    afterRetentionContent: @Composable ColumnScope.() -> Unit = {},
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showPrompts by remember { mutableStateOf(expandPromptsInitially) }
    var showTranscription by remember {
        mutableStateOf(
            draft.defaultLanguage.isNotBlank() ||
                draft.defaultModel.isNotBlank() ||
                draft.defaultHotwords.isNotBlank() ||
                draft.minSpeakersText.isNotBlank(),
        )
    }
    val modelOptions = remember(connector) { connector?.modelOptions().orEmpty() }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .padding(horizontal = 20.dp),
        ) {
            SpeakrSheetHeader(title = title)
            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { onDraftChange(draft.copy(name = it)) },
                    label = { Text(nameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = speakrLook.fieldShape,
                )

                ColorSwatchPicker(
                    selectedHex = draft.color,
                    onSelect = { onDraftChange(draft.copy(color = it)) },
                )

                afterColorContent()

                CollapsibleSectionHeader(
                    title = "AI Summary & Title Prompts",
                    expanded = showPrompts,
                    onToggle = { showPrompts = !showPrompts },
                )
                if (showPrompts) {
                    OutlinedTextField(
                        value = draft.customPrompt,
                        onValueChange = { onDraftChange(draft.copy(customPrompt = it)) },
                        label = { Text("Custom summary prompt") },
                        placeholder = { Text(summaryPlaceholder) },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                        shape = speakrLook.fieldShape,
                    )
                    OutlinedTextField(
                        value = draft.titlePrompt,
                        onValueChange = { onDraftChange(draft.copy(titlePrompt = it)) },
                        label = { Text("Custom title prompt") },
                        placeholder = { Text("Instructions for auto-generated titles...") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                        shape = speakrLook.fieldShape,
                    )
                }

                CollapsibleSectionHeader(
                    title = "Transcription Defaults",
                    expanded = showTranscription,
                    onToggle = { showTranscription = !showTranscription },
                )
                if (showTranscription) {
                    OutlinedTextField(
                        value = draft.defaultLanguage,
                        onValueChange = { onDraftChange(draft.copy(defaultLanguage = it)) },
                        label = { Text("Default language (e.g. en, de, es, auto)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = speakrLook.fieldShape,
                    )
                    if (modelOptions.isNotEmpty()) {
                        SectionLabel("Default transcription model")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilterChip(
                                selected = draft.defaultModel.isBlank(),
                                onClick = { onDraftChange(draft.copy(defaultModel = "")) },
                                label = { Text("Server default") },
                            )
                            modelOptions.forEach { (value, label) ->
                                FilterChip(
                                    selected = draft.defaultModel == value,
                                    onClick = { onDraftChange(draft.copy(defaultModel = value)) },
                                    label = { Text(label) },
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = draft.minSpeakersText,
                            onValueChange = { onDraftChange(draft.copy(minSpeakersText = it.filter(Char::isDigit))) },
                            label = { Text("Min speakers") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = speakrLook.fieldShape,
                        )
                        OutlinedTextField(
                            value = draft.maxSpeakersText,
                            onValueChange = { onDraftChange(draft.copy(maxSpeakersText = it.filter(Char::isDigit))) },
                            label = { Text("Max speakers") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = speakrLook.fieldShape,
                        )
                    }
                    OutlinedTextField(
                        value = draft.defaultHotwords,
                        onValueChange = { onDraftChange(draft.copy(defaultHotwords = it)) },
                        label = { Text("Hotwords / domain terms") },
                        placeholder = { Text("Comma-separated names, acronyms...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = speakrLook.fieldShape,
                    )
                    OutlinedTextField(
                        value = draft.defaultInitialPrompt,
                        onValueChange = { onDraftChange(draft.copy(defaultInitialPrompt = it)) },
                        label = { Text("Initial ASR prompt") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                        shape = speakrLook.fieldShape,
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SectionLabel(retentionSectionTitle)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Protect from auto-deletion", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            protectSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = draft.protectFromDeletion,
                        onCheckedChange = { onDraftChange(draft.copy(protectFromDeletion = it)) },
                    )
                }
                if (!draft.protectFromDeletion) {
                    OutlinedTextField(
                        value = draft.retentionDaysText,
                        onValueChange = { onDraftChange(draft.copy(retentionDaysText = it.filter(Char::isDigit))) },
                        label = { Text("Retention days (blank = server default)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = speakrLook.fieldShape,
                    )
                }
                afterRetentionContent()
                Spacer(Modifier.height(6.dp))
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                Button(
                    onClick = onConfirm,
                    enabled = draft.name.isNotBlank(),
                    modifier = Modifier.weight(1.4f),
                ) { Text(confirmLabel) }
            }
        }
    }
}

@Composable
fun SpeakerDirectoryEditorSheet(
    speaker: SpeakerEntity?,
    allSpeakers: List<SpeakerEntity>,
    onCreate: (String) -> Unit,
    onRename: (Long, String) -> Unit,
    onMergeInto: (sourceId: Long, targetId: Long) -> Unit,
    onClearVoiceProfile: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(speaker) { mutableStateOf(speaker?.name.orEmpty()) }
    var showMergeMenu by remember { mutableStateOf(false) }
    val mergeTargets = remember(allSpeakers, speaker) {
        allSpeakers.filter { it.id != speaker?.id }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SpeakrSheetHeader(title = if (speaker == null) "New Speaker" else "Edit Speaker")
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Speaker name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = speakrLook.fieldShape,
            )
            if (speaker != null) {
                if (mergeTargets.isNotEmpty()) {
                    Box {
                        OutlinedButton(
                            onClick = { showMergeMenu = true },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.MergeType, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Merge \"${speaker.name}\" into another speaker...")
                        }
                        DropdownMenu(expanded = showMergeMenu, onDismissRequest = { showMergeMenu = false }) {
                            mergeTargets.forEach { target ->
                                DropdownMenuItem(
                                    text = { Text("Merge into ${target.name}") },
                                    onClick = {
                                        showMergeMenu = false
                                        onMergeInto(speaker.id, target.id)
                                        onDismiss()
                                    },
                                )
                            }
                        }
                    }
                }
                if (speaker.hasVoiceProfile) {
                    OutlinedButton(
                        onClick = { onClearVoiceProfile(speaker.id); onDismiss() },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Clear saved voice embeddings", color = speakrLook.palette.danger)
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                Button(
                    onClick = {
                        if (speaker == null) onCreate(name.trim()) else onRename(speaker.id, name.trim())
                        onDismiss()
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.weight(1.4f),
                ) { Text(if (speaker == null) "Create" else "Save") }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorSwatchPicker(
    selectedHex: String,
    onSelect: (String) -> Unit,
) {
    SectionLabel("Color")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ORGANIZER_PALETTE.forEach { hex ->
            val col = SpeakrColors.parseHex(hex, Color.Gray)
            val isSelected = selectedHex.equals(hex, ignoreCase = true)
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(col)
                    .then(
                        if (isSelected) Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                        else Modifier,
                    )
                    .clickable { onSelect(hex) },
                contentAlignment = Alignment.Center,
            ) {
                if (isSelected) {
                    Icon(Icons.Filled.Check, contentDescription = hex, tint = SpeakrColors.contrastOn(col), modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun CollapsibleSectionHeader(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(speakrLook.fieldShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Icon(
            if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
    }
}

package io.github.murtazanasir.speakr.ui.recordings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.murtazanasir.speakr.data.api.InternalShareDto
import io.github.murtazanasir.speakr.data.api.ShareLinkDto
import io.github.murtazanasir.speakr.data.api.TagDto
import io.github.murtazanasir.speakr.data.api.TranscriptionConnectorDto
import io.github.murtazanasir.speakr.data.api.UserSearchCandidateDto
import io.github.murtazanasir.speakr.data.db.FolderEntity
import io.github.murtazanasir.speakr.data.db.TagEntity
import io.github.murtazanasir.speakr.ui.look.SectionLabel
import io.github.murtazanasir.speakr.ui.look.SpeakrSheetHeader
import io.github.murtazanasir.speakr.ui.look.TagPill
import io.github.murtazanasir.speakr.ui.look.speakrLook
import kotlinx.coroutines.delay

data class ReprocessOptions(
    val language: String? = null,
    val transcriptionModel: String? = null,
    val minSpeakers: Int? = null,
    val maxSpeakers: Int? = null,
    val hotwords: String? = null,
    val initialPrompt: String? = null,
)

data class RegenerateSummaryRequest(
    val customPrompt: String? = null,
    val promptMode: String? = null,
    val additionalInstructions: String? = null,
    val promptVariables: Map<String, String> = emptyMap(),
)

private val PROMPT_VAR_REGEX = Regex("""\{\{\s*([A-Za-z0-9_]+)\s*\}\}""")

@Composable
fun RenameTitleDialog(
    currentTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var title by remember(currentTitle) { mutableStateOf(currentTitle) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename recording") },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Title") },
                shape = speakrLook.fieldShape,
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(title.trim()) }, enabled = title.isNotBlank()) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun FolderPickerSheet(
    folders: List<FolderEntity>,
    currentFolderId: Long?,
    onSelect: (FolderEntity?) -> Unit,
    onDismiss: () -> Unit,
    title: String = "Move to folder",
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
            SpeakrSheetHeader(title = title)
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(null); onDismiss() }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = currentFolderId == null, onClick = { onSelect(null); onDismiss() })
                Spacer(Modifier.width(8.dp))
                Text("No folder")
            }
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp)) {
                items(folders, key = { it.id }) { folder ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(folder); onDismiss() }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = currentFolderId == folder.id,
                            onClick = { onSelect(folder); onDismiss() },
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(folder.name, modifier = Modifier.weight(1f))
                        Text("${folder.totalRecordingCount}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
fun TagPickerSheet(
    allTags: List<TagEntity>,
    selectedTagIds: Set<Long>,
    onSave: (List<TagDto>) -> Unit,
    onDismiss: () -> Unit,
    title: String = "Tags",
) {
    var chosen by remember(selectedTagIds) { mutableStateOf(selectedTagIds) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Button(
                    onClick = {
                        val out = allTags.filter { it.id in chosen }.map {
                            TagDto(id = it.id, name = it.name, color = it.color, customPrompt = it.customPrompt)
                        }
                        onSave(out)
                        onDismiss()
                    },
                ) { Text("Apply") }
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                items(allTags, key = { it.id }) { tag ->
                    val checked = tag.id in chosen
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { chosen = if (checked) chosen - tag.id else chosen + tag.id }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { chosen = if (it) chosen + tag.id else chosen - tag.id },
                        )
                        Spacer(Modifier.width(8.dp))
                        TagPill(name = tag.name, hexColor = tag.color)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

/**
 * Full-parity unified Share Sheet (mirrors Speakr web's unified-share-modal.html):
 * Two-tab sheet (People | Public Link) with live user search autocomplete,
 * inline permission updates, public link expiration, and native Android share intent.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShareRecordingSheet(
    publicShares: List<ShareLinkDto>,
    internalShares: List<InternalShareDto>,
    publicSharingEnabled: Boolean,
    internalSharingEnabled: Boolean,
    onSearchUsers: suspend (String) -> List<UserSearchCandidateDto> = { emptyList() },
    onCreatePublicShare: (summary: Boolean, notes: Boolean, attachments: Boolean, expiresInDays: Int?) -> Unit,
    onRevokePublicShare: (Long) -> Unit,
    onCreateInternalShare: (user: String, permission: String) -> Unit,
    onUpdateInternalShare: (shareId: Long, canEdit: Boolean, canReshare: Boolean) -> Unit = { _, _, _ -> },
    onRevokeInternalShare: (Long) -> Unit,
    onCopyUrl: (String) -> Unit,
    onShareUrl: (String) -> Unit = onCopyUrl,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tabs = buildList {
        if (internalSharingEnabled) add("People")
        if (publicSharingEnabled) add("Public Link")
    }
    var selectedTab by remember { mutableStateOf(tabs.firstOrNull() ?: "Public Link") }

    var includeSummary by remember { mutableStateOf(true) }
    var includeNotes by remember { mutableStateOf(false) }
    var includeAttachments by remember { mutableStateOf(false) }
    var expiresInDays by remember { mutableStateOf<Int?>(null) }

    var targetUser by remember { mutableStateOf("") }
    var permission by remember { mutableStateOf("view") }
    var userSuggestions by remember { mutableStateOf<List<UserSearchCandidateDto>>(emptyList()) }

    LaunchedEffect(targetUser) {
        val q = targetUser.trim()
        if (q.length < 2) {
            userSuggestions = emptyList()
        } else {
            delay(250)
            userSuggestions = onSearchUsers(q)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SpeakrSheetHeader(title = "Share recording", onDone = onDismiss)

            if (tabs.size > 1) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    tabs.forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = selectedTab == label,
                            onClick = { selectedTab = label },
                            shape = SegmentedButtonDefaults.itemShape(idx, tabs.size),
                        ) { Text(label) }
                    }
                }
            }

            if (selectedTab == "People" && internalSharingEnabled) {
                SectionLabel("Share with Speakr user")
                OutlinedTextField(
                    value = targetUser,
                    onValueChange = { targetUser = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Search username or email") },
                    shape = speakrLook.fieldShape,
                )
                if (userSuggestions.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        userSuggestions.forEach { candidate ->
                            AssistChip(
                                onClick = {
                                    targetUser = candidate.username
                                    userSuggestions = emptyList()
                                },
                                leadingIcon = { Icon(Icons.Outlined.PersonAdd, null, Modifier.size(16.dp)) },
                                label = {
                                    Text(
                                        buildString {
                                            append(candidate.name?.takeIf { it.isNotBlank() } ?: candidate.username)
                                            if (!candidate.name.isNullOrBlank()) append(" (@${candidate.username})")
                                        },
                                    )
                                },
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("view" to "View", "edit" to "Edit", "reshare" to "Reshare").forEach { (id, label) ->
                        FilterChip(
                            selected = permission == id,
                            onClick = { permission = id },
                            label = { Text(label) },
                        )
                    }
                }
                Button(
                    onClick = {
                        onCreateInternalShare(targetUser.trim(), permission)
                        targetUser = ""
                        userSuggestions = emptyList()
                    },
                    enabled = targetUser.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Share internally") }

                if (internalShares.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SectionLabel("Access list (${internalShares.size})")
                    internalShares.forEach { s ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    s.name ?: s.username ?: "User",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    s.permission.replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            val shareId = s.id
                            if (!s.isOwner && shareId != null) {
                                if (s.permissionsEditable) {
                                    TextButton(
                                        onClick = {
                                            val nextEdit = !s.canEdit
                                            val nextReshare = if (!nextEdit) false else s.canReshare
                                            onUpdateInternalShare(shareId, nextEdit, nextReshare)
                                        },
                                    ) { Text(if (s.canEdit) "Set View" else "Allow Edit") }
                                }
                                IconButton(onClick = { onRevokeInternalShare(shareId) }) {
                                    Icon(Icons.Outlined.Delete, "Revoke", tint = speakrLook.palette.danger)
                                }
                            }
                        }
                    }
                }
            }

            if (selectedTab == "Public Link" && publicSharingEnabled) {
                SectionLabel("Public share link options")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Include AI summary")
                    Switch(checked = includeSummary, onCheckedChange = { includeSummary = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Include personal notes")
                    Switch(checked = includeNotes, onCheckedChange = { includeNotes = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Include attachments")
                    Switch(checked = includeAttachments, onCheckedChange = { includeAttachments = it })
                }
                SectionLabel("Expiration")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(null to "Never", 7 to "7 days", 30 to "30 days", 90 to "90 days").forEach { (days, label) ->
                        FilterChip(
                            selected = expiresInDays == days,
                            onClick = { expiresInDays = days },
                            label = { Text(label) },
                        )
                    }
                }
                Button(
                    onClick = { onCreatePublicShare(includeSummary, includeNotes, includeAttachments, expiresInDays) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.Link, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Create public link")
                }
                if (publicShares.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SectionLabel("Active links (${publicShares.size})")
                    publicShares.forEach { link ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = link.shareUrl,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { onCopyUrl(link.shareUrl) }) {
                                Icon(Icons.Outlined.ContentCopy, "Copy link")
                            }
                            IconButton(onClick = { onShareUrl(link.shareUrl) }) {
                                Icon(Icons.Outlined.Share, "Share link")
                            }
                            IconButton(onClick = { onRevokePublicShare(link.id) }) {
                                Icon(Icons.Outlined.Delete, "Revoke", tint = speakrLook.palette.danger)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}

/**
 * Full-parity Reprocess Transcription Sheet (mirrors Speakr web's reprocess-modal.html):
 * connector-aware model selector, language, speaker count (Range vs Exact), hotwords,
 * and initial ASR prompt.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReprocessTranscriptionSheet(
    connector: TranscriptionConnectorDto?,
    title: String = "Re-transcribe recording",
    onConfirm: (ReprocessOptions) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var language by remember { mutableStateOf("") }
    var selectedModel by remember { mutableStateOf("") }
    var exactSpeakerMode by remember { mutableStateOf(false) }
    var minSpeakersText by remember { mutableStateOf("") }
    var maxSpeakersText by remember { mutableStateOf("") }
    var exactSpeakersText by remember { mutableStateOf("") }
    var hotwords by remember { mutableStateOf("") }
    var initialPrompt by remember { mutableStateOf("") }
    val modelOptions = remember(connector) { connector?.modelOptions().orEmpty() }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SpeakrSheetHeader(title = title)
            Text(
                "Leave any field blank to inherit folder, tag, or server defaults.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = language,
                onValueChange = { language = it },
                label = { Text("Language code (e.g. en, de, es, auto)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = speakrLook.fieldShape,
            )

            if (modelOptions.isNotEmpty()) {
                SectionLabel("Transcription model")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(
                        selected = selectedModel.isBlank(),
                        onClick = { selectedModel = "" },
                        label = { Text("Server default") },
                    )
                    modelOptions.forEach { (value, label) ->
                        FilterChip(
                            selected = selectedModel == value,
                            onClick = { selectedModel = value },
                            label = { Text(label) },
                        )
                    }
                }
            }

            SectionLabel("Speaker count")
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                listOf(false to "Range (min–max)", true to "Exact count").forEachIndexed { idx, (exact, label) ->
                    SegmentedButton(
                        selected = exactSpeakerMode == exact,
                        onClick = { exactSpeakerMode = exact },
                        shape = SegmentedButtonDefaults.itemShape(idx, 2),
                    ) { Text(label) }
                }
            }
            if (exactSpeakerMode) {
                OutlinedTextField(
                    value = exactSpeakersText,
                    onValueChange = { exactSpeakersText = it.filter(Char::isDigit) },
                    label = { Text("Exact number of speakers") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = speakrLook.fieldShape,
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = minSpeakersText,
                        onValueChange = { minSpeakersText = it.filter(Char::isDigit) },
                        label = { Text("Min speakers") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = speakrLook.fieldShape,
                    )
                    OutlinedTextField(
                        value = maxSpeakersText,
                        onValueChange = { maxSpeakersText = it.filter(Char::isDigit) },
                        label = { Text("Max speakers") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = speakrLook.fieldShape,
                    )
                }
            }

            OutlinedTextField(
                value = hotwords,
                onValueChange = { hotwords = it },
                label = { Text("Hotwords / domain terms") },
                placeholder = { Text("Names, acronyms, product terms...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = speakrLook.fieldShape,
            )
            OutlinedTextField(
                value = initialPrompt,
                onValueChange = { initialPrompt = it },
                label = { Text("Initial ASR prompt") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
                shape = speakrLook.fieldShape,
            )

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                Button(
                    onClick = {
                        val exact = exactSpeakersText.toIntOrNull()
                        onConfirm(
                            ReprocessOptions(
                                language = language.trim().takeIf { it.isNotBlank() },
                                transcriptionModel = selectedModel.trim().takeIf { it.isNotBlank() },
                                minSpeakers = if (exactSpeakerMode) exact else minSpeakersText.toIntOrNull(),
                                maxSpeakers = if (exactSpeakerMode) exact else maxSpeakersText.toIntOrNull(),
                                hotwords = hotwords.trim().takeIf { it.isNotBlank() },
                                initialPrompt = initialPrompt.trim().takeIf { it.isNotBlank() },
                            ),
                        )
                        onDismiss()
                    },
                    modifier = Modifier.weight(1.4f),
                ) { Text("Queue Transcription") }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

/**
 * Full-parity Regenerate Summary Sheet (mirrors Speakr web's regenerate-summary-modal.html):
 * prompt source presets (Default, Folder prompt, Tag prompts, Custom), editable prompt,
 * additional follow-up instructions, and automatic {{variable}} fields.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RegenerateSummarySheet(
    folderPrompt: String?,
    tagPrompts: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onConfirm: (RegenerateSummaryRequest) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var preset by remember { mutableStateOf("default") }
    var customPrompt by remember { mutableStateOf("") }
    var additionalInstructions by remember { mutableStateOf("") }
    val promptVars = remember { mutableStateMapOf<String, String>() }

    val detectedVars = remember(customPrompt, additionalInstructions) {
        (PROMPT_VAR_REGEX.findAll(customPrompt) + PROMPT_VAR_REGEX.findAll(additionalInstructions))
            .map { it.groupValues[1] }
            .distinct()
            .toList()
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SpeakrSheetHeader(title = "Generate AI Summary")

            SectionLabel("Prompt source")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(
                    selected = preset == "default",
                    onClick = { preset = "default"; customPrompt = "" },
                    label = { Text("Server / Account default") },
                )
                if (!folderPrompt.isNullOrBlank()) {
                    FilterChip(
                        selected = preset == "folder",
                        onClick = { preset = "folder"; customPrompt = folderPrompt },
                        label = { Text("Folder prompt") },
                    )
                }
                tagPrompts.forEach { (tagName, pText) ->
                    FilterChip(
                        selected = preset == "tag:$tagName",
                        onClick = { preset = "tag:$tagName"; customPrompt = pText },
                        label = { Text("Tag: $tagName") },
                    )
                }
                FilterChip(
                    selected = preset == "custom",
                    onClick = { preset = "custom" },
                    label = { Text("Custom") },
                )
            }

            OutlinedTextField(
                value = customPrompt,
                onValueChange = {
                    customPrompt = it
                    if (preset == "default" && it.isNotBlank()) preset = "custom"
                },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                label = { Text("Summary prompt (optional)") },
                placeholder = { Text("Leave blank to use Speakr's default & tag prompts, or write custom instructions...") },
                shape = speakrLook.fieldShape,
            )

            OutlinedTextField(
                value = additionalInstructions,
                onValueChange = { additionalInstructions = it },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                label = { Text("Follow-up / additional instructions") },
                placeholder = { Text("e.g. Emphasize risks, owners, and deadlines...") },
                shape = speakrLook.fieldShape,
            )

            if (detectedVars.isNotEmpty()) {
                SectionLabel("Prompt variables")
                detectedVars.forEach { v ->
                    OutlinedTextField(
                        value = promptVars[v].orEmpty(),
                        onValueChange = { promptVars[v] = it },
                        label = { Text("{{$v}}") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = speakrLook.fieldShape,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                Button(
                    onClick = {
                        val cleanedVars = detectedVars.associateWith { promptVars[it].orEmpty() }
                            .filterValues { it.isNotBlank() }
                        onConfirm(
                            RegenerateSummaryRequest(
                                customPrompt = customPrompt.trim().takeIf { it.isNotBlank() },
                                promptMode = if (customPrompt.isNotBlank()) "replace" else null,
                                additionalInstructions = additionalInstructions.trim().takeIf { it.isNotBlank() },
                                promptVariables = cleanedVars,
                            ),
                        )
                        onDismiss()
                    },
                    modifier = Modifier.weight(1.4f),
                ) { Text("Generate Summary") }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
fun ExportTranscriptSheet(
    hasTranslation: Boolean,
    onExport: (format: String, translated: Boolean, shareInsteadOfCopy: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var translated by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SpeakrSheetHeader(title = "Export transcript", onDone = onDismiss)
            if (hasTranslation) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Export translated transcript", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = translated, onCheckedChange = { translated = it })
                }
            }
            listOf(
                Triple("text", "Plain text (.txt)", "Formatted speakers and timestamps"),
                Triple("srt", "SubRip Subtitles (.srt)", "Standard subtitle timing format"),
                Triple("vtt", "WebVTT Subtitles (.vtt)", "Web subtitle format"),
            ).forEach { (fmt, title, subtitle) ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleSmall)
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onExport(fmt, translated, false); onDismiss() }) {
                        Icon(Icons.Outlined.ContentCopy, "Copy $title")
                    }
                    IconButton(onClick = { onExport(fmt, translated, true); onDismiss() }) {
                        Icon(Icons.Outlined.Share, "Share $title")
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
fun TranslateTranscriptDialog(
    onDismiss: () -> Unit,
    onConfirm: (language: String) -> Unit,
) {
    var lang by remember { mutableStateOf("English") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Translate transcript") },
        text = {
            OutlinedTextField(
                value = lang,
                onValueChange = { lang = it },
                singleLine = true,
                label = { Text("Target language") },
                placeholder = { Text("English, Spanish, German, French...") },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(lang.trim()) }, enabled = lang.isNotBlank()) { Text("Translate") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

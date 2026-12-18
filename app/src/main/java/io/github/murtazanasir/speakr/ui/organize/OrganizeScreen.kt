package io.github.murtazanasir.speakr.ui.organize

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.github.murtazanasir.speakr.data.api.NotificationDto
import io.github.murtazanasir.speakr.data.api.TranscriptionConnectorDto
import io.github.murtazanasir.speakr.data.db.FolderEntity
import io.github.murtazanasir.speakr.data.db.SpeakerEntity
import io.github.murtazanasir.speakr.data.db.TagEntity
import io.github.murtazanasir.speakr.ui.look.EmptyStateView
import io.github.murtazanasir.speakr.ui.look.SectionLabel
import io.github.murtazanasir.speakr.ui.look.SpeakrActionPill
import io.github.murtazanasir.speakr.ui.look.SpeakrCard
import io.github.murtazanasir.speakr.ui.look.SpeakrColors
import io.github.murtazanasir.speakr.ui.look.SpeakrSheetHeader
import io.github.murtazanasir.speakr.ui.look.StatusPill
import io.github.murtazanasir.speakr.ui.look.StatusTone
import io.github.murtazanasir.speakr.ui.look.TagPill
import io.github.murtazanasir.speakr.ui.look.speakrLook

enum class OrganizeSubTab(val label: String) {
    FOLDERS("Folders"),
    TAGS("Tags"),
    SPEAKERS("Speakers"),
}

/**
 * Full-parity Folders, Tags & Speakers manager embedded inside Settings (matching Speakr web's
 * Account -> Organize / Speakers sections) and jumpable directly from Recordings' filter menus.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OrganizeManagementPane(
    folders: List<FolderEntity>,
    tags: List<TagEntity>,
    speakers: List<SpeakerEntity>,
    connector: TranscriptionConnectorDto? = null,
    autoProcessingEnabled: Boolean = false,
    initialSubTab: OrganizeSubTab = OrganizeSubTab.FOLDERS,
    onSaveFolder: (FolderFormValues) -> Unit,
    onDeleteFolder: (Long) -> Unit,
    onOpenFolder: (Long) -> Unit,
    onSaveTag: (TagFormValues) -> Unit,
    onDeleteTag: (Long) -> Unit,
    onOpenTag: (Long) -> Unit,
    onCreateSpeaker: (String) -> Unit,
    onRenameSpeaker: (Long, String) -> Unit,
    onMergeSpeakers: (sourceId: Long, targetId: Long) -> Unit,
    onClearSpeakerEmbeddings: (Long) -> Unit,
    onDeleteSpeaker: (Long) -> Unit,
) {
    var subTab by rememberSaveable { mutableStateOf(initialSubTab) }
    LaunchedEffect(initialSubTab) { subTab = initialSubTab }

    var showNewFolder by remember { mutableStateOf(false) }
    var editingFolder by remember { mutableStateOf<FolderEntity?>(null) }
    var showNewTag by remember { mutableStateOf(false) }
    var editingTag by remember { mutableStateOf<TagEntity?>(null) }
    var showNewSpeaker by remember { mutableStateOf(false) }
    var editingSpeaker by remember { mutableStateOf<SpeakerEntity?>(null) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            OrganizeSubTab.entries.forEachIndexed { idx, t ->
                SegmentedButton(
                    selected = subTab == t,
                    onClick = { subTab = t },
                    shape = SegmentedButtonDefaults.itemShape(idx, OrganizeSubTab.entries.size),
                ) { Text(t.label) }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val count = when (subTab) {
                OrganizeSubTab.FOLDERS -> folders.size
                OrganizeSubTab.TAGS -> tags.size
                OrganizeSubTab.SPEAKERS -> speakers.size
            }
            SectionLabel("${subTab.label} ($count)")
            SpeakrActionPill(
                label = "New ${subTab.label.dropLast(1)}",
                icon = Icons.Outlined.Add,
                active = true,
                onClick = {
                    when (subTab) {
                        OrganizeSubTab.FOLDERS -> showNewFolder = true
                        OrganizeSubTab.TAGS -> showNewTag = true
                        OrganizeSubTab.SPEAKERS -> showNewSpeaker = true
                    }
                },
            )
        }

        when (subTab) {
            OrganizeSubTab.FOLDERS -> {
                if (folders.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Outlined.Folder,
                        title = "No folders yet",
                        subtitle = "Create folders with dedicated prompts, transcription defaults, and retention policies.",
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    )
                } else {
                    val parentNames = remember(folders) { folders.associate { it.id to it.name } }
                    folders.forEach { folder ->
                        SpeakrCard(
                            onClick = { onOpenFolder(folder.id) },
                            contentPadding = PaddingValues(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(SpeakrColors.parseHex(folder.color, SpeakrColors.FOLDER_FALLBACK)),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(folder.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        buildString {
                                            append("${folder.totalRecordingCount} recording${if (folder.totalRecordingCount == 1) "" else "s"}")
                                            folder.parentId?.let { pid -> parentNames[pid]?.let { append(" · in $it") } }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (!folder.customPrompt.isNullOrBlank()) StatusPill("Summary prompt", StatusTone.INFO)
                                        if (!folder.defaultLanguage.isNullOrBlank() || !folder.defaultTranscriptionModel.isNullOrBlank()) {
                                            StatusPill("ASR defaults", StatusTone.NEUTRAL)
                                        }
                                        if (folder.protectFromDeletion || folder.retentionDays == -1) {
                                            StatusPill("Protected", StatusTone.SUCCESS)
                                        } else if (folder.retentionDays != null && folder.retentionDays > 0) {
                                            StatusPill("${folder.retentionDays}d retention", StatusTone.WARNING)
                                        }
                                    }
                                }
                                IconButton(onClick = { editingFolder = folder }) {
                                    Icon(Icons.Outlined.Edit, "Edit folder")
                                }
                                IconButton(onClick = { onDeleteFolder(folder.id) }) {
                                    Icon(Icons.Outlined.Delete, "Delete folder", tint = speakrLook.palette.danger)
                                }
                            }
                        }
                    }
                }
            }

            OrganizeSubTab.TAGS -> {
                if (tags.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.AutoMirrored.Outlined.Label,
                        title = "No tags yet",
                        subtitle = "Tags carry stackable LLM summary prompts, transcription defaults, and retention rules.",
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    )
                } else {
                    tags.forEach { tag ->
                        SpeakrCard(
                            onClick = { onOpenTag(tag.id) },
                            contentPadding = PaddingValues(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    TagPill(name = tag.name, hexColor = tag.color)
                                    if (!tag.customPrompt.isNullOrBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            tag.customPrompt,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (!tag.titlePrompt.isNullOrBlank()) StatusPill("Title prompt", StatusTone.INFO)
                                        if (!tag.defaultLanguage.isNullOrBlank() || !tag.defaultTranscriptionModel.isNullOrBlank()) {
                                            StatusPill("ASR defaults", StatusTone.NEUTRAL)
                                        }
                                        if (tag.retentionDays == -1) StatusPill("Protected", StatusTone.SUCCESS)
                                        else if (tag.retentionDays != null && tag.retentionDays > 0) StatusPill("${tag.retentionDays}d", StatusTone.WARNING)
                                        if (tag.isAutoProcess) StatusPill("Auto-process", StatusTone.PROCESSING)
                                    }
                                }
                                IconButton(onClick = { editingTag = tag }) {
                                    Icon(Icons.Outlined.Edit, "Edit tag")
                                }
                                IconButton(onClick = { onDeleteTag(tag.id) }) {
                                    Icon(Icons.Outlined.Delete, "Delete tag", tint = speakrLook.palette.danger)
                                }
                            }
                        }
                    }
                }
            }

            OrganizeSubTab.SPEAKERS -> {
                if (speakers.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Outlined.RecordVoiceOver,
                        title = "No speakers saved",
                        subtitle = "Speakers you identify across recordings appear here for renaming, merging, and voice matching.",
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    )
                } else {
                    speakers.forEach { spk ->
                        SpeakrCard(
                            onClick = { editingSpeaker = spk },
                            contentPadding = PaddingValues(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(spk.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${spk.useCount} appearance${if (spk.useCount == 1) "" else "s"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (spk.hasVoiceProfile) {
                                    StatusPill(text = "Voice profile", tone = StatusTone.SUCCESS)
                                    Spacer(Modifier.width(4.dp))
                                }
                                IconButton(onClick = { editingSpeaker = spk }) {
                                    Icon(Icons.Outlined.Edit, "Edit or merge speaker")
                                }
                                IconButton(onClick = { onDeleteSpeaker(spk.id) }) {
                                    Icon(Icons.Outlined.Delete, "Delete speaker", tint = speakrLook.palette.danger)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewFolder || editingFolder != null) {
        FolderEditorSheet(
            editing = editingFolder,
            allFolders = folders,
            connector = connector,
            onSave = onSaveFolder,
            onDismiss = { showNewFolder = false; editingFolder = null },
        )
    }

    if (showNewTag || editingTag != null) {
        TagEditorSheet(
            editing = editingTag,
            connector = connector,
            autoProcessingEnabled = autoProcessingEnabled,
            onSave = onSaveTag,
            onDismiss = { showNewTag = false; editingTag = null },
        )
    }

    if (showNewSpeaker || editingSpeaker != null) {
        SpeakerDirectoryEditorSheet(
            speaker = editingSpeaker,
            allSpeakers = speakers,
            onCreate = onCreateSpeaker,
            onRename = onRenameSpeaker,
            onMergeInto = onMergeSpeakers,
            onClearVoiceProfile = onClearSpeakerEmbeddings,
            onDismiss = { showNewSpeaker = false; editingSpeaker = null },
        )
    }
}

/**
 * Clean Notifications modal bottom sheet opened from the Recordings top-bar bell
 * (matching Speakr web's header notification bell).
 */
@Composable
fun NotificationsSheet(
    notifications: List<NotificationDto>,
    onMarkAllRead: () -> Unit,
    onDismissNotification: (Long) -> Unit,
    onOpenRecording: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .padding(horizontal = 20.dp),
        ) {
            SpeakrSheetHeader(
                title = "Notifications",
                onDone = if (notifications.any { !it.isRead }) onMarkAllRead else null,
                doneLabel = "Mark all read",
            )
            Spacer(Modifier.height(10.dp))
            if (notifications.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Outlined.Notifications,
                    title = "All caught up",
                    subtitle = "Shared recording invites and transcription updates appear here.",
                    modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(notifications, key = { it.id }) { n ->
                        SpeakrCard(
                            onClick = {
                                n.recordingId?.let { id ->
                                    onOpenRecording(id)
                                    onDismiss()
                                }
                            },
                            containerColor = if (n.isRead) MaterialTheme.colorScheme.surface else speakrLook.palette.rowSelected,
                            contentPadding = PaddingValues(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(n.title.ifBlank { "Notification" }, style = MaterialTheme.typography.titleSmall)
                                    Spacer(Modifier.height(4.dp))
                                    Text(n.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(
                                    onClick = { onDismissNotification(n.id) },
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

package io.github.murtazanasir.speakr.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.github.murtazanasir.speakr.data.api.AccountUsageDto
import io.github.murtazanasir.speakr.data.api.CapabilitiesDto
import io.github.murtazanasir.speakr.data.api.JobStatusDto
import io.github.murtazanasir.speakr.data.api.PromptTemplateDto
import io.github.murtazanasir.speakr.data.api.SharesOverviewDto
import io.github.murtazanasir.speakr.data.api.TokenInfoDto
import io.github.murtazanasir.speakr.data.api.TranscriptionConnectorDto
import io.github.murtazanasir.speakr.data.api.UserProfileDto
import io.github.murtazanasir.speakr.data.api.WebhookDeliveryDto
import io.github.murtazanasir.speakr.data.api.WebhookDto
import io.github.murtazanasir.speakr.data.auth.StoredSession
import io.github.murtazanasir.speakr.ui.look.AsrLanguageCatalog
import io.github.murtazanasir.speakr.ui.look.LanguagePickerDialog
import io.github.murtazanasir.speakr.ui.look.MonoTextStyle
import io.github.murtazanasir.speakr.ui.look.SectionLabel
import io.github.murtazanasir.speakr.ui.look.SpeakrActionPill
import io.github.murtazanasir.speakr.ui.look.SpeakrCard
import io.github.murtazanasir.speakr.ui.look.SpeakrSelectorRow
import io.github.murtazanasir.speakr.ui.look.StatusPill
import io.github.murtazanasir.speakr.ui.look.StatusTone
import io.github.murtazanasir.speakr.ui.look.speakrLook
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/** Event names of the server (WEBHOOK_EVENT_TYPES). */
internal val DEFAULT_WEBHOOK_EVENTS = listOf("recording.transcription.completed", "recording.summary.completed")

@Composable
internal fun AiPromptsSettingsPane(
    userProfile: UserProfileDto?,
    onSaveAccountFields: (
        name: String?,
        jobTitle: String?,
        company: String?,
        summaryPrompt: String?,
        titlePrompt: String?,
        transcriptionLang: String?,
        outputLang: String?,
        autoSummarize: Boolean?,
        autoSpeakerLabel: Boolean?,
        extractEvents: Boolean?,
        includeNotes: Boolean?,
    ) -> Unit,
) {
    val prefsObj = userProfile?.preferences
    fun prefStr(k: String): String = (prefsObj?.get(k) as? JsonPrimitive)?.content.orEmpty()
    fun prefBool(k: String, default: Boolean = false): Boolean =
        (prefsObj?.get(k) as? JsonPrimitive)?.booleanOrNull ?: default

    var summaryPrompt by remember(userProfile) { mutableStateOf(prefStr("summary_prompt")) }
    var titlePrompt by remember(userProfile) { mutableStateOf(prefStr("title_prompt")) }
    var transcriptionLang by remember(userProfile) { mutableStateOf(prefStr("transcription_language")) }
    var outputLang by remember(userProfile) { mutableStateOf(prefStr("output_language")) }
    var autoSummarize by remember(userProfile) { mutableStateOf(userProfile?.autoSummarization ?: prefBool("auto_summarization", true)) }
    var autoSpeakerLabel by remember(userProfile) { mutableStateOf(userProfile?.autoSpeakerLabelling ?: prefBool("auto_speaker_labelling", false)) }
    var extractEvents by remember(userProfile) { mutableStateOf(prefBool("extract_events", false)) }
    var includeNotes by remember(userProfile) { mutableStateOf(prefBool("summary_include_notes", false)) }

    var showTranscriptionLangPicker by remember { mutableStateOf(false) }
    var showOutputLangPicker by remember { mutableStateOf(false) }

    SpeakrCard(modifier = Modifier.fillMaxWidth()) {
        SectionLabel("AI & Transcription Defaults")
        Spacer(Modifier.height(4.dp))
        Text(
            "Synced with your Speakr server account preferences.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        SpeakrSelectorRow(
            label = "Default transcription language",
            value = AsrLanguageCatalog.labelForTranscriptionCode(transcriptionLang),
            leadingIcon = Icons.Outlined.Language,
            onClick = { showTranscriptionLangPicker = true },
        )
        Spacer(Modifier.height(8.dp))
        SpeakrSelectorRow(
            label = "AI output language",
            value = AsrLanguageCatalog.labelForOutputLanguage(outputLang),
            leadingIcon = Icons.Outlined.Language,
            onClick = { showOutputLangPicker = true },
        )
        Spacer(Modifier.height(8.dp))
        SettingSwitchRow(
            title = "Auto-summarization",
            subtitle = "Automatically generate an AI summary after transcription",
            checked = autoSummarize,
            onCheckedChange = { autoSummarize = it },
        )
        SettingSwitchRow(
            title = "Auto speaker labelling",
            subtitle = "Apply high-confidence voice profile matches automatically",
            checked = autoSpeakerLabel,
            onCheckedChange = { autoSpeakerLabel = it },
        )
        SettingSwitchRow(
            title = "Extract calendar events",
            subtitle = "Detect dates and meetings from transcripts automatically",
            checked = extractEvents,
            onCheckedChange = { extractEvents = it },
        )
        SettingSwitchRow(
            title = "Include personal notes in AI summary",
            subtitle = "Feed your personal notes as extra context when summarizing",
            checked = includeNotes,
            onCheckedChange = { includeNotes = it },
        )
    }

    if (showTranscriptionLangPicker) {
        LanguagePickerDialog(
            title = "Default transcription language",
            options = AsrLanguageCatalog.transcriptionLanguages,
            selectedCode = transcriptionLang,
            onSelect = { transcriptionLang = it },
            onDismiss = { showTranscriptionLangPicker = false },
        )
    }
    if (showOutputLangPicker) {
        LanguagePickerDialog(
            title = "AI output language",
            options = AsrLanguageCatalog.outputLanguages,
            selectedCode = outputLang,
            onSelect = { outputLang = it },
            onDismiss = { showOutputLangPicker = false },
        )
    }

    SpeakrCard(modifier = Modifier.fillMaxWidth()) {
        SectionLabel("Custom Default Prompts")
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = summaryPrompt,
            onValueChange = { summaryPrompt = it },
            label = { Text("Default summary prompt") },
            placeholder = { Text("Leave blank to use Speakr's built-in summary prompt...") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
            shape = speakrLook.fieldShape,
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = titlePrompt,
            onValueChange = { titlePrompt = it },
            label = { Text("Default title prompt") },
            placeholder = { Text("Instructions for auto-generated recording titles...") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
            shape = speakrLook.fieldShape,
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                onSaveAccountFields(
                    null, null, null,
                    summaryPrompt, titlePrompt,
                    transcriptionLang, outputLang,
                    autoSummarize, autoSpeakerLabel, extractEvents, includeNotes,
                )
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Save AI Preferences") }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TemplatesSettingsPane(
    selectedKind: String,
    templates: List<PromptTemplateDto>,
    autoExportEnabled: Boolean = false,
    onSelectKind: (String) -> Unit,
    onCreateTemplate: (kind: String, name: String, content: String, hotwords: String?) -> Unit,
    onUpdateTemplate: (id: Long, kind: String, name: String, content: String, hotwords: String?) -> Unit,
    onDeleteTemplate: (id: Long, kind: String) -> Unit,
) {
    var editingTemplate by remember { mutableStateOf<PromptTemplateDto?>(null) }
    var creatingNew by remember { mutableStateOf(false) }

    SpeakrCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionLabel("Template Kind")
            SpeakrActionPill(
                label = "New",
                icon = Icons.Outlined.Add,
                active = true,
                onClick = { creatingNew = true },
            )
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            buildList {
                add("summary" to "Transcript")
                add("initial_prompt" to "Initial Prompt")
                if (autoExportEnabled) add("export" to "Export")
                add("naming" to "Naming")
            }.forEach { (kind, label) ->
                FilterChip(
                    selected = selectedKind == kind,
                    onClick = { onSelectKind(kind) },
                    label = { Text(label) },
                )
            }
        }
    }

    SpeakrCard(modifier = Modifier.fillMaxWidth()) {
        SectionLabel("Saved Templates (${templates.size})")
        Spacer(Modifier.height(8.dp))
        if (templates.isEmpty()) {
            Text(
                "No templates in this category yet. Tap New to create one.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            templates.forEach { tpl ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tpl.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            tpl.resolvedContent.take(100),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                        )
                    }
                    IconButton(onClick = { editingTemplate = tpl }) {
                        Icon(Icons.Outlined.Edit, "Edit template")
                    }
                    IconButton(onClick = { onDeleteTemplate(tpl.id, selectedKind) }) {
                        Icon(Icons.Outlined.Delete, "Delete template", tint = speakrLook.palette.danger)
                    }
                }
            }
        }
    }

    if (creatingNew || editingTemplate != null) {
        val current = editingTemplate
        var name by remember(current) { mutableStateOf(current?.name.orEmpty()) }
        var body by remember(current) { mutableStateOf(current?.resolvedContent.orEmpty()) }
        var hotwords by remember(current) { mutableStateOf(current?.hotwords.orEmpty()) }
        AlertDialog(
            onDismissRequest = { creatingNew = false; editingTemplate = null },
            title = { Text(if (current == null) "New Template" else "Edit Template") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Template name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = speakrLook.fieldShape,
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("Template content") },
                        minLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                        shape = speakrLook.fieldShape,
                    )
                    if (selectedKind == "initial_prompt") {
                        OutlinedTextField(
                            value = hotwords,
                            onValueChange = { hotwords = it },
                            label = { Text("Hotwords (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = speakrLook.fieldShape,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (current == null) {
                            onCreateTemplate(selectedKind, name.trim(), body.trim(), hotwords.trim().takeIf { it.isNotBlank() })
                        } else {
                            onUpdateTemplate(current.id, selectedKind, name.trim(), body.trim(), hotwords.trim().takeIf { it.isNotBlank() })
                        }
                        creatingNew = false
                        editingTemplate = null
                    },
                    enabled = name.isNotBlank() && body.isNotBlank(),
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { creatingNew = false; editingTemplate = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
internal fun JobQueueSettingsPane(
    jobs: List<JobStatusDto>,
    onRetryJob: (Long) -> Unit,
    onDeleteJob: (Long) -> Unit,
    onClearCompletedJobs: () -> Unit,
    onClearFailedJobs: () -> Unit,
) {
    val activeOrFailed = remember(jobs) { jobs.filter { it.resolvedStatus != "completed" } }
    val completedJobs = remember(jobs) { jobs.filter { it.resolvedStatus == "completed" } }

    SpeakrCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionLabel("Active Queue (${activeOrFailed.size})")
            if (activeOrFailed.any { it.resolvedStatus == "failed" }) {
                TextButton(onClick = onClearFailedJobs) { Text("Clear failed") }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (activeOrFailed.isEmpty()) {
            Text(
                "No active or failed jobs right now.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            activeOrFailed.forEach { job ->
                JobQueueRowItem(job = job, onRetryJob = onRetryJob, onDeleteJob = onDeleteJob)
            }
        }
    }

    if (completedJobs.isNotEmpty()) {
        SpeakrCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionLabel("Recent Completed (${completedJobs.size})")
                TextButton(onClick = onClearCompletedJobs) { Text("Clear done") }
            }
            Text(
                "Completed jobs stay in server history for 7 days before being pruned automatically, or tap Clear done to remove them now.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            completedJobs.forEach { job ->
                JobQueueRowItem(job = job, onRetryJob = onRetryJob, onDeleteJob = onDeleteJob)
            }
        }
    }
}

@Composable
private fun JobQueueRowItem(
    job: JobStatusDto,
    onRetryJob: (Long) -> Unit,
    onDeleteJob: (Long) -> Unit,
) {
    val status = job.resolvedStatus
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(job.recordingTitle ?: "Recording #${job.recordingId}", style = MaterialTheme.typography.bodyMedium)
                Text(
                    buildString {
                        append(job.jobType)
                        append(" · ")
                        append(job.stageDetail?.takeIf { it.isNotBlank() } ?: job.stage ?: status)
                        job.queuePosition?.let { append(" (#$it in queue)") }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!job.errorMessage.isNullOrBlank()) {
                    Text(job.errorMessage, style = MaterialTheme.typography.bodySmall, color = speakrLook.palette.danger)
                }
            }
            if (status == "failed") {
                TextButton(onClick = { onRetryJob(job.id) }) { Text("Retry") }
            } else {
                StatusPill(
                    text = status,
                    tone = if (status == "completed") StatusTone.SUCCESS else StatusTone.PROCESSING,
                )
            }
            IconButton(onClick = { onDeleteJob(job.id) }) {
                Icon(Icons.Outlined.Delete, contentDescription = "Cancel or remove job", tint = speakrLook.palette.danger, modifier = Modifier.size(18.dp))
            }
        }
        val total = job.progressTotal ?: 0
        val done = job.progressDone ?: 0
        if (status == "processing" && total > 0) {
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { (done.toFloat() / total.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun IntegrationsSettingsPane(
    tokens: List<TokenInfoDto>,
    currentTokenId: Long? = null,
    lastCreatedToken: String?,
    webhooks: List<WebhookDto>,
    webhookDeliveries: Map<Long, List<WebhookDeliveryDto>>,
    sharesOverview: SharesOverviewDto?,
    onCreateToken: (name: String) -> Unit,
    onRevokeToken: (Long) -> Unit,
    onCreateWebhook: (name: String, url: String, events: List<String>, allowHttp: Boolean) -> Unit,
    onToggleWebhook: (Long, Boolean) -> Unit,
    onRotateWebhookSecret: (Long) -> Unit,
    onTestWebhook: (Long) -> Unit,
    onLoadWebhookDeliveries: (Long) -> Unit,
    onReplayWebhookDelivery: (Long, Long) -> Unit,
    onDeleteWebhook: (Long) -> Unit,
    onRevokePublicShare: (Long) -> Unit,
    onRevokeInternalShare: (Long) -> Unit,
    onCopyText: (String) -> Unit,
) {
    var showCreateToken by remember { mutableStateOf(false) }
    var showCreateWebhook by remember { mutableStateOf(false) }
    var expandedWebhookId by remember { mutableStateOf<Long?>(null) }
    var confirmRevokeSelfId by remember { mutableStateOf<Long?>(null) }

    // API Tokens
    SpeakrCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionLabel("API Tokens (${tokens.size})")
            TextButton(onClick = { showCreateToken = true }) {
                Icon(Icons.Outlined.Add, null, Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("New token")
            }
        }
        if (!lastCreatedToken.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    lastCreatedToken,
                    style = MaterialTheme.typography.bodySmall.merge(MonoTextStyle),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                IconButton(onClick = { onCopyText(lastCreatedToken) }) {
                    Icon(Icons.Outlined.ContentCopy, "Copy new token")
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        tokens.forEach { tok ->
            val isThisDevice = currentTokenId != null && tok.id == currentTokenId
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Key, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            tok.name ?: "API Token #${tok.id}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (isThisDevice) {
                            StatusPill(text = "This device", tone = StatusTone.SUCCESS)
                        }
                    }
                    Text(
                        buildString {
                            append(tok.scopes.ifEmpty { listOf("full") }.joinToString(", "))
                            tok.createdAt?.substringBefore("T")?.takeIf { it.isNotBlank() }?.let { append(" · Created $it") }
                            tok.lastUsedAt?.substringBefore("T")?.takeIf { it.isNotBlank() }?.let { append(" · Used $it") }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                tok.id?.let { id ->
                    IconButton(
                        onClick = {
                            if (isThisDevice) confirmRevokeSelfId = id else onRevokeToken(id)
                        },
                    ) {
                        Icon(Icons.Outlined.Delete, "Revoke token", tint = speakrLook.palette.danger)
                    }
                }
            }
        }
        if (confirmRevokeSelfId != null) {
            val targetId = confirmRevokeSelfId!!
            AlertDialog(
                onDismissRequest = { confirmRevokeSelfId = null },
                title = { Text("Revoke this device's token?") },
                text = { Text("This API key is currently used by this Android device. Revoking it will sign you out.") },
                confirmButton = {
                    Button(
                        onClick = { confirmRevokeSelfId = null; onRevokeToken(targetId) },
                        colors = ButtonDefaults.buttonColors(containerColor = speakrLook.palette.danger),
                    ) { Text("Revoke") }
                },
                dismissButton = { TextButton(onClick = { confirmRevokeSelfId = null }) { Text("Cancel") } },
            )
        }
    }

    // Webhooks
    SpeakrCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionLabel("Webhooks (${webhooks.size})")
            TextButton(onClick = { showCreateWebhook = true }) {
                Icon(Icons.Outlined.Add, null, Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add")
            }
        }
        Spacer(Modifier.height(6.dp))
        if (webhooks.isEmpty()) {
            Text(
                "No webhooks configured yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            webhooks.forEach { wh ->
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(wh.name, style = MaterialTheme.typography.titleSmall)
                            Text(wh.url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = wh.enabled, onCheckedChange = { onToggleWebhook(wh.id, it) })
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { onTestWebhook(wh.id) }) {
                            Icon(Icons.AutoMirrored.Outlined.Send, null, Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Test")
                        }
                        TextButton(onClick = { onRotateWebhookSecret(wh.id) }) { Text("Rotate secret") }
                        TextButton(
                            onClick = {
                                if (expandedWebhookId == wh.id) {
                                    expandedWebhookId = null
                                } else {
                                    expandedWebhookId = wh.id
                                    onLoadWebhookDeliveries(wh.id)
                                }
                            },
                        ) { Text("Deliveries") }
                        TextButton(onClick = { onDeleteWebhook(wh.id) }) {
                            Text("Delete", color = speakrLook.palette.danger)
                        }
                    }
                    if (expandedWebhookId == wh.id) {
                        val deliveries = webhookDeliveries[wh.id].orEmpty()
                        if (deliveries.isEmpty()) {
                            Text("No deliveries recorded yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            deliveries.take(6).forEach { del ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "${del.event} · HTTP ${del.httpStatus ?: "—"} (${del.status})",
                                        style = MaterialTheme.typography.bodySmall.merge(MonoTextStyle),
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = { onReplayWebhookDelivery(wh.id, del.id) },
                                        modifier = Modifier.size(30.dp),
                                    ) {
                                        Icon(Icons.Outlined.Replay, "Replay delivery", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }

    // Shares Overview
    if (sharesOverview != null) {
        SpeakrCard(modifier = Modifier.fillMaxWidth()) {
            SectionLabel("Shares Overview")
            Spacer(Modifier.height(8.dp))
            Text(
                "${sharesOverview.publicShares.size} public link(s) · ${sharesOverview.internalShares.size} shared by you · ${sharesOverview.sharedWithMe.size} shared with you",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            sharesOverview.publicShares.take(6).forEach { ps ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        ps.recordingTitle ?: "Recording #${ps.recordingId}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    ps.shareUrl?.let { url ->
                        IconButton(onClick = { onCopyText(url) }) {
                            Icon(Icons.Outlined.ContentCopy, "Copy share URL", modifier = Modifier.size(18.dp))
                        }
                    }
                    IconButton(onClick = { onRevokePublicShare(ps.id) }) {
                        Icon(Icons.Outlined.Delete, "Revoke link", tint = speakrLook.palette.danger, modifier = Modifier.size(18.dp))
                    }
                }
            }
            sharesOverview.internalShares.take(6).forEach { ishare ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${ishare.recordingTitle ?: "Recording #${ishare.recordingId}"} → ${ishare.username ?: "user"}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { onRevokeInternalShare(ishare.id) }) {
                        Icon(Icons.Outlined.Delete, "Revoke share", tint = speakrLook.palette.danger, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }

    if (showCreateToken) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateToken = false },
            title = { Text("Create API Token") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Token name") },
                    placeholder = { Text("e.g. Home Assistant, CLI script") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = speakrLook.fieldShape,
                )
            },
            confirmButton = {
                Button(
                    onClick = { onCreateToken(name.trim()); showCreateToken = false },
                    enabled = name.isNotBlank(),
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateToken = false }) { Text("Cancel") } },
        )
    }

    if (showCreateWebhook) {
        var draft by remember { mutableStateOf(WebhookDraft()) }
        AlertDialog(
            onDismissRequest = { showCreateWebhook = false },
            title = { Text("Add Webhook") },
            text = { WebhookForm(draft = draft, onChange = { draft = it }) },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateWebhook(draft.name.trim(), draft.url.trim(), DEFAULT_WEBHOOK_EVENTS, draft.isHttp && draft.allowHttp)
                        showCreateWebhook = false
                    },
                    enabled = draft.canCreate,
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateWebhook = false }) { Text("Cancel") } },
        )
    }
}

internal data class WebhookDraft(val name: String = "", val url: String = "https://", val allowHttp: Boolean = false) {
    val isHttp: Boolean get() = url.trim().startsWith("http://", ignoreCase = true)
    val canCreate: Boolean
        get() = name.isNotBlank() && (if (isHttp) allowHttp else url.trim().startsWith("https://", ignoreCase = true) && url.trim().length > "https://".length)
}

@Composable
internal fun WebhookForm(draft: WebhookDraft, onChange: (WebhookDraft) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = draft.name,
            onValueChange = { onChange(draft.copy(name = it)) },
            label = { Text("Webhook name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = speakrLook.fieldShape,
        )
        OutlinedTextField(
            value = draft.url,
            onValueChange = { onChange(draft.copy(url = it)) },
            label = { Text("Target URL") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = speakrLook.fieldShape,
        )
        if (draft.isHttp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(value = draft.allowHttp, role = Role.Checkbox, onValueChange = { onChange(draft.copy(allowHttp = it)) })
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = draft.allowHttp, onCheckedChange = null)
                Spacer(Modifier.width(8.dp))
                Text("Allow http:// (not encrypted)", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AccountSettingsPane(
    session: StoredSession,
    userProfile: UserProfileDto?,
    accountUsage: AccountUsageDto?,
    capabilities: CapabilitiesDto,
    connector: TranscriptionConnectorDto?,
    onSaveProfile: (name: String?, jobTitle: String?, company: String?) -> Unit,
    onRefreshServerInfo: () -> Unit,
    onSignOut: () -> Unit,
) {
    val palette = speakrLook.palette
    var name by remember(userProfile, session) { mutableStateOf(userProfile?.name ?: session.displayName) }
    var jobTitle by remember(userProfile) { mutableStateOf(userProfile?.jobTitle.orEmpty()) }
    var company by remember(userProfile) { mutableStateOf(userProfile?.company.orEmpty()) }

    SpeakrCard(modifier = Modifier.fillMaxWidth()) {
        SectionLabel("Profile")
        Spacer(Modifier.height(10.dp))
        Text("@${session.username}" + if (session.email.isNotBlank()) " · ${session.email}" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Display name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = speakrLook.fieldShape,
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = jobTitle,
            onValueChange = { jobTitle = it },
            label = { Text("Job title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = speakrLook.fieldShape,
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = company,
            onValueChange = { company = it },
            label = { Text("Company / Organization") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = speakrLook.fieldShape,
        )
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = { onSaveProfile(name.trim(), jobTitle.trim(), company.trim()) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Save Profile") }
    }

    if (accountUsage != null) {
        SpeakrCard(modifier = Modifier.fillMaxWidth()) {
            SectionLabel("Storage & Usage Budgets")
            Spacer(Modifier.height(10.dp))
            accountUsage.storage?.let { st ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Storage used", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        if (!st.quotaDisplay.isNullOrBlank()) "${st.usedDisplay ?: "0"} / ${st.quotaDisplay}" else (st.usedDisplay ?: "Unlimited"),
                        style = MaterialTheme.typography.bodySmall.merge(MonoTextStyle),
                    )
                }
                if (st.quotaBytes != null && st.quotaBytes > 0) {
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (st.percentage.toFloat() / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                    )
                }
            }
            if (accountUsage.hasBudget && accountUsage.budget != null) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Monthly LLM tokens", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "${accountUsage.usage} / ${accountUsage.budget}",
                        style = MaterialTheme.typography.bodySmall.merge(MonoTextStyle),
                    )
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (accountUsage.percentage.toFloat() / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                )
            }
        }
    }

    SpeakrCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionLabel("Server & Capabilities")
            IconButton(onClick = onRefreshServerInfo) {
                Icon(Icons.Outlined.Refresh, contentDescription = "Refresh")
            }
        }
        Text("Server: ${session.serverUrl}", style = MaterialTheme.typography.bodyMedium)
        if (capabilities.speakrVersion.isNotBlank()) {
            Text(
                "Speakr ${capabilities.speakrVersion} · API v${capabilities.apiVersion}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        connector?.let { c ->
            Spacer(Modifier.height(4.dp))
            Text(
                "ASR Connector: ${c.connector ?: "Configured"} (${c.defaultModel ?: "default"})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (capabilities.inquireEnabled) StatusPill("Ambrose Inquire", StatusTone.SUCCESS)
            if (capabilities.semanticSearchEnabled) StatusPill("Semantic Search", StatusTone.SUCCESS)
            if (capabilities.voiceIdentifyEnabled) StatusPill("Voice ID", StatusTone.INFO)
            if (capabilities.attachmentsEnabled) StatusPill("Attachments", StatusTone.INFO)
            if (capabilities.internalSharingEnabled) StatusPill("Internal Sharing", StatusTone.INFO)
        }
        Spacer(Modifier.height(16.dp))
        OutlinedButton(
            onClick = onSignOut,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.danger),
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 12.dp),
        ) {
            Icon(Icons.AutoMirrored.Outlined.Logout, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Sign out & revoke token")
        }
    }
}

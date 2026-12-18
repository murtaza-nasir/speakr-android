package io.github.murtazanasir.speakr.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Queue
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import io.github.murtazanasir.speakr.data.db.FolderEntity
import io.github.murtazanasir.speakr.data.db.SpeakerEntity
import io.github.murtazanasir.speakr.data.db.TagEntity
import io.github.murtazanasir.speakr.data.prefs.RecordingQuality
import io.github.murtazanasir.speakr.data.prefs.UserPrefs
import android.os.Build
import io.github.murtazanasir.speakr.ui.look.CollapsibleTwoPaneLayout
import io.github.murtazanasir.speakr.ui.look.LookStyle
import io.github.murtazanasir.speakr.ui.look.SectionLabel
import io.github.murtazanasir.speakr.ui.look.SidebarToggleButton
import io.github.murtazanasir.speakr.ui.look.SpeakrCard
import io.github.murtazanasir.speakr.ui.look.SpeakrColorScheme
import io.github.murtazanasir.speakr.ui.look.SpeakrTopBar
import io.github.murtazanasir.speakr.ui.look.ThemeMode
import io.github.murtazanasir.speakr.ui.look.speakrLook
import io.github.murtazanasir.speakr.ui.organize.FolderFormValues
import io.github.murtazanasir.speakr.ui.organize.OrganizeManagementPane
import io.github.murtazanasir.speakr.ui.organize.OrganizeSubTab
import io.github.murtazanasir.speakr.ui.organize.TagFormValues
import io.github.murtazanasir.speakr.ui.shell.LocalAdaptiveLayout

enum class SettingsSection(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
) {
    ORGANIZE("Folders, Tags & Speakers", "Manage folders, tags, prompts, retention & speaker directory", Icons.Outlined.Folder),
    APPEARANCE("Appearance & Theme", "Classic / Material look, 6 Speakr color schemes, Dark mode", Icons.Outlined.Palette),
    RECORDING("Recording & Audio", "Audio quality, Wi-Fi upload, wake lock, silence monitor", Icons.Outlined.Mic),
    AI_PROMPTS("AI Prompts & Preferences", "Default summary & title prompts, languages, auto actions", Icons.Outlined.AutoAwesome),
    TEMPLATES("Templates", "Transcript, initial prompt, export, and naming templates", Icons.Outlined.Description),
    QUEUE("Processing Queue", "Live jobs, retry, cancel, clear completed or failed", Icons.Outlined.Queue),
    INTEGRATIONS("Tokens, Webhooks & Shares", "API tokens, webhook deliveries & replay, shares overview", Icons.Outlined.Key),
    ACCOUNT("Account & Storage", "Profile, storage quota, usage budgets, server info, sign out", Icons.Outlined.Person),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    session: StoredSession,
    prefs: UserPrefs,
    capabilities: CapabilitiesDto,
    connector: TranscriptionConnectorDto?,
    userProfile: UserProfileDto? = null,
    accountUsage: AccountUsageDto? = null,
    jobs: List<JobStatusDto>,
    webhooks: List<WebhookDto>,
    webhookDeliveries: Map<Long, List<WebhookDeliveryDto>> = emptyMap(),
    tokens: List<TokenInfoDto> = emptyList(),
    currentTokenId: Long? = null,
    lastCreatedToken: String? = null,
    sharesOverview: SharesOverviewDto? = null,
    selectedTemplateKind: String = "summary",
    templates: List<PromptTemplateDto> = emptyList(),
    folders: List<FolderEntity> = emptyList(),
    tags: List<TagEntity> = emptyList(),
    speakers: List<SpeakerEntity> = emptyList(),
    deepLinkSection: SettingsSection? = null,
    deepLinkOrganizeTab: OrganizeSubTab = OrganizeSubTab.FOLDERS,
    deepLinkNonce: Int = 0,
    onSaveFolder: (FolderFormValues) -> Unit = {},
    onDeleteFolder: (Long) -> Unit = {},
    onOpenFolder: (Long) -> Unit = {},
    onSaveTag: (TagFormValues) -> Unit = {},
    onDeleteTag: (Long) -> Unit = {},
    onOpenTag: (Long) -> Unit = {},
    onCreateSpeaker: (String) -> Unit = {},
    onRenameSpeaker: (Long, String) -> Unit = { _, _ -> },
    onMergeSpeakers: (sourceId: Long, targetId: Long) -> Unit = { _, _ -> },
    onClearSpeakerEmbeddings: (Long) -> Unit = {},
    onDeleteSpeaker: (Long) -> Unit = {},
    onThemeModeChange: (ThemeMode) -> Unit,
    onLookStyleChange: (LookStyle) -> Unit,
    onColorSchemeChange: (SpeakrColorScheme) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit = {},
    onRecordingQualityChange: (RecordingQuality) -> Unit,
    onWifiOnlyChange: (Boolean) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onSilenceWarningChange: (Boolean) -> Unit,
    onAutoSummarizeServerChange: (Boolean) -> Unit,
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
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _ -> },
    onSelectTemplateKind: (String) -> Unit = {},
    onCreateTemplate: (kind: String, name: String, content: String, hotwords: String?) -> Unit = { _, _, _, _ -> },
    onUpdateTemplate: (id: Long, kind: String, name: String, content: String, hotwords: String?) -> Unit = { _, _, _, _, _ -> },
    onDeleteTemplate: (id: Long, kind: String) -> Unit = { _, _ -> },
    onRetryJob: (Long) -> Unit,
    onDeleteJob: (Long) -> Unit = {},
    onClearCompletedJobs: () -> Unit = {},
    onClearFailedJobs: () -> Unit = {},
    onCreateToken: (String) -> Unit = {},
    onRevokeToken: (Long) -> Unit = {},
    onCreateWebhook: (name: String, url: String, events: List<String>) -> Unit = { _, _, _ -> },
    onToggleWebhook: (Long, Boolean) -> Unit = { _, _ -> },
    onRotateWebhookSecret: (Long) -> Unit = {},
    onTestWebhook: (Long) -> Unit,
    onLoadWebhookDeliveries: (Long) -> Unit = {},
    onReplayWebhookDelivery: (Long, Long) -> Unit = { _, _ -> },
    onDeleteWebhook: (Long) -> Unit,
    onRevokePublicShare: (Long) -> Unit = {},
    onRevokeInternalShare: (Long) -> Unit = {},
    onCopyText: (String) -> Unit = {},
    onRefreshServerInfo: () -> Unit,
    onSignOut: () -> Unit,
) {
    val layout = LocalAdaptiveLayout.current
    var activeSection by rememberSaveable { mutableStateOf<SettingsSection?>(null) }
    var categoriesSidebarCollapsed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(deepLinkNonce) {
        if (deepLinkSection != null && deepLinkNonce > 0) {
            activeSection = deepLinkSection
        }
    }
    val effectiveWideSection = activeSection ?: SettingsSection.APPEARANCE

    val renderSectionContent: @Composable (SettingsSection) -> Unit = { section ->
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (section) {
                SettingsSection.ORGANIZE -> OrganizeManagementPane(
                    folders = folders,
                    tags = tags,
                    speakers = speakers,
                    connector = connector,
                    initialSubTab = deepLinkOrganizeTab,
                    onSaveFolder = onSaveFolder,
                    onDeleteFolder = onDeleteFolder,
                    onOpenFolder = onOpenFolder,
                    onSaveTag = onSaveTag,
                    onDeleteTag = onDeleteTag,
                    onOpenTag = onOpenTag,
                    onCreateSpeaker = onCreateSpeaker,
                    onRenameSpeaker = onRenameSpeaker,
                    onMergeSpeakers = onMergeSpeakers,
                    onClearSpeakerEmbeddings = onClearSpeakerEmbeddings,
                    onDeleteSpeaker = onDeleteSpeaker,
                )

                SettingsSection.APPEARANCE -> {
                    SpeakrCard(modifier = Modifier.fillMaxWidth()) {
                        SectionLabel("Appearance")
                        Spacer(Modifier.height(12.dp))
                        Text("Style", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            LookStyle.entries.forEachIndexed { i, style ->
                                SegmentedButton(
                                    selected = prefs.lookStyle == style,
                                    onClick = { onLookStyleChange(style) },
                                    shape = SegmentedButtonDefaults.itemShape(i, LookStyle.entries.size),
                                ) { Text(style.label) }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (prefs.lookStyle == LookStyle.CLASSIC) {
                                "Crisp flat surfaces with hairline borders matching Speakr Web."
                            } else {
                                "Soft tonal surfaces, rounded cards, and Material You color palettes."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        if (prefs.lookStyle == LookStyle.MATERIAL && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Spacer(Modifier.height(10.dp))
                            SettingSwitchRow(
                                title = "Use wallpaper colors (Dynamic Color)",
                                subtitle = "Adapt surfaces and accents automatically from your Android wallpaper",
                                checked = prefs.dynamicColor,
                                onCheckedChange = onDynamicColorChange,
                            )
                        }

                        Spacer(Modifier.height(12.dp))
                        Text("Theme", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            ThemeMode.entries.forEachIndexed { i, mode ->
                                SegmentedButton(
                                    selected = prefs.themeMode == mode,
                                    onClick = { onThemeModeChange(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size),
                                ) { Text(mode.label) }
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        Text("Speakr Color Scheme", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SpeakrColorScheme.entries.forEach { scheme ->
                                val selected = prefs.colorScheme == scheme
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable { onColorSchemeChange(scheme) },
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(scheme.primary)
                                            .then(
                                                if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                                else Modifier,
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (selected) {
                                            Icon(Icons.Filled.Check, contentDescription = scheme.label, tint = Color.White, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(scheme.label, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }

                SettingsSection.RECORDING -> {
                    SpeakrCard(modifier = Modifier.fillMaxWidth()) {
                        SectionLabel("Recording & Upload")
                        Spacer(Modifier.height(10.dp))
                        Text("Audio Quality", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RecordingQuality.entries.forEach { q ->
                                FilterChip(
                                    selected = prefs.recordingQuality == q,
                                    onClick = { onRecordingQualityChange(q) },
                                    label = { Text(q.label) },
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        SettingSwitchRow(
                            title = "Upload on Wi-Fi only",
                            subtitle = "Keep offline recordings queued until connected to unmetered Wi-Fi",
                            checked = prefs.wifiOnlyUpload,
                            onCheckedChange = onWifiOnlyChange,
                        )
                        SettingSwitchRow(
                            title = "Keep screen awake while recording",
                            subtitle = "Prevent display timeout during long sessions",
                            checked = prefs.keepScreenOnRecording,
                            onCheckedChange = onKeepScreenOnChange,
                        )
                        SettingSwitchRow(
                            title = "Silence monitor alert",
                            subtitle = "Warn if the microphone stays silent for 12+ seconds",
                            checked = prefs.silenceWarningEnabled,
                            onCheckedChange = onSilenceWarningChange,
                        )
                        SettingSwitchRow(
                            title = "Auto-summarization (server account)",
                            subtitle = "Automatically generate an AI summary after transcription",
                            checked = userProfile?.autoSummarization ?: true,
                            onCheckedChange = onAutoSummarizeServerChange,
                        )
                    }
                }

                SettingsSection.AI_PROMPTS -> AiPromptsSettingsPane(
                    userProfile = userProfile,
                    onSaveAccountFields = onSaveAccountFields,
                )

                SettingsSection.TEMPLATES -> TemplatesSettingsPane(
                    selectedKind = selectedTemplateKind,
                    templates = templates,
                    onSelectKind = onSelectTemplateKind,
                    onCreateTemplate = onCreateTemplate,
                    onUpdateTemplate = onUpdateTemplate,
                    onDeleteTemplate = onDeleteTemplate,
                )

                SettingsSection.QUEUE -> JobQueueSettingsPane(
                    jobs = jobs,
                    onRetryJob = onRetryJob,
                    onDeleteJob = onDeleteJob,
                    onClearCompletedJobs = onClearCompletedJobs,
                    onClearFailedJobs = onClearFailedJobs,
                )

                SettingsSection.INTEGRATIONS -> IntegrationsSettingsPane(
                    tokens = tokens,
                    currentTokenId = currentTokenId,
                    lastCreatedToken = lastCreatedToken,
                    webhooks = webhooks,
                    webhookDeliveries = webhookDeliveries,
                    sharesOverview = sharesOverview,
                    onCreateToken = onCreateToken,
                    onRevokeToken = onRevokeToken,
                    onCreateWebhook = onCreateWebhook,
                    onToggleWebhook = onToggleWebhook,
                    onRotateWebhookSecret = onRotateWebhookSecret,
                    onTestWebhook = onTestWebhook,
                    onLoadWebhookDeliveries = onLoadWebhookDeliveries,
                    onReplayWebhookDelivery = onReplayWebhookDelivery,
                    onDeleteWebhook = onDeleteWebhook,
                    onRevokePublicShare = onRevokePublicShare,
                    onRevokeInternalShare = onRevokeInternalShare,
                    onCopyText = onCopyText,
                )

                SettingsSection.ACCOUNT -> AccountSettingsPane(
                    session = session,
                    userProfile = userProfile,
                    accountUsage = accountUsage,
                    capabilities = capabilities,
                    connector = connector,
                    onSaveProfile = { n, j, c ->
                        onSaveAccountFields(n, j, c, null, null, null, null, null, null, null, null)
                    },
                    onRefreshServerInfo = onRefreshServerInfo,
                    onSignOut = onSignOut,
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        SpeakrTopBar(
            title = when {
                layout.showTwoPaneListDetail && categoriesSidebarCollapsed -> effectiveWideSection.title
                !layout.showTwoPaneListDetail && activeSection != null -> activeSection!!.title
                else -> "Settings"
            },
            navigationIcon = when {
                layout.showTwoPaneListDetail -> ({
                    SidebarToggleButton(
                        isSidebarOpen = !categoriesSidebarCollapsed,
                        onClick = { categoriesSidebarCollapsed = !categoriesSidebarCollapsed },
                    )
                })
                activeSection != null -> ({
                    IconButton(onClick = { activeSection = null }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to Settings")
                    }
                })
                else -> null
            },
            actions = {
                IconButton(onClick = onRefreshServerInfo) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh server info")
                }
            },
        )

        if (layout.showTwoPaneListDetail) {
            CollapsibleTwoPaneLayout(
                sidebarVisible = !categoriesSidebarCollapsed,
                sidebarWidth = 300.dp,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                sidebar = {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SettingsSection.entries.forEach { section ->
                            SettingsCategoryRow(
                                section = section,
                                selected = effectiveWideSection == section,
                                badge = sectionBadge(section, jobs, webhooks, tokens),
                                onClick = { activeSection = section },
                            )
                        }
                    }
                },
                detail = {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        renderSectionContent(effectiveWideSection)
                    }
                },
            )
        } else if (activeSection == null) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SettingsSection.entries.forEach { section ->
                    SettingsCategoryRow(
                        section = section,
                        selected = false,
                        badge = sectionBadge(section, jobs, webhooks, tokens),
                        onClick = { activeSection = section },
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
        } else {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.TopCenter,
            ) {
                renderSectionContent(activeSection!!)
            }
        }
    }
}

private fun sectionBadge(
    section: SettingsSection,
    jobs: List<JobStatusDto>,
    webhooks: List<WebhookDto>,
    tokens: List<TokenInfoDto>,
): String? = when (section) {
    SettingsSection.QUEUE -> jobs.count { it.resolvedStatus in setOf("queued", "processing", "failed") }.takeIf { it > 0 }?.toString()
    SettingsSection.INTEGRATIONS -> (webhooks.size + tokens.size).takeIf { it > 0 }?.toString()
    else -> null
}

@Composable
private fun SettingsCategoryRow(
    section: SettingsSection,
    selected: Boolean,
    badge: String?,
    onClick: () -> Unit,
) {
    val palette = speakrLook.palette
    SpeakrCard(
        onClick = onClick,
        containerColor = if (selected) palette.rowSelected else MaterialTheme.colorScheme.surface,
        borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                section.icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(section.title, style = MaterialTheme.typography.titleSmall)
                Text(
                    section.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
            if (!badge.isNullOrBlank()) {
                Text(
                    badge,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

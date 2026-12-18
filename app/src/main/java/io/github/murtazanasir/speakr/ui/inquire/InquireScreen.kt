package io.github.murtazanasir.speakr.ui.inquire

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.murtazanasir.speakr.data.api.InquireSessionDto
import io.github.murtazanasir.speakr.data.db.FolderEntity
import io.github.murtazanasir.speakr.data.db.SpeakerEntity
import io.github.murtazanasir.speakr.data.db.TagEntity
import io.github.murtazanasir.speakr.ui.look.CollapsibleTwoPaneLayout
import io.github.murtazanasir.speakr.ui.look.EmptyStateView
import io.github.murtazanasir.speakr.ui.look.MonoTextStyle
import io.github.murtazanasir.speakr.ui.look.SectionLabel
import io.github.murtazanasir.speakr.ui.look.SidebarSide
import io.github.murtazanasir.speakr.ui.look.SpeakrActionPill
import io.github.murtazanasir.speakr.ui.look.SpeakrCard
import io.github.murtazanasir.speakr.ui.look.SpeakrColors
import io.github.murtazanasir.speakr.ui.look.SpeakrSelectorRow
import io.github.murtazanasir.speakr.ui.look.SpeakrSheetHeader
import io.github.murtazanasir.speakr.ui.look.SpeakrTopBar
import io.github.murtazanasir.speakr.ui.look.speakrLook
import io.github.murtazanasir.speakr.ui.shell.LocalAdaptiveLayout
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

typealias InquireTurn = AmbroseChatTurn

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun InquireScreen(
    inquireEnabled: Boolean,
    turns: List<AmbroseChatTurn>,
    isBusy: Boolean,
    busyLabel: String = "Searching recordings...",
    folders: List<FolderEntity>,
    tags: List<TagEntity>,
    speakers: List<SpeakerEntity> = emptyList(),
    sessions: List<InquireSessionDto> = emptyList(),
    recordingTitlesById: Map<Long, String> = emptyMap(),
    scope: String,
    mode: String = "auto",
    selectedFolderId: Long?,
    selectedTagIds: Set<Long>,
    selectedSpeakers: Set<String> = emptySet(),
    dateFrom: String = "",
    dateTo: String = "",
    onScopeChange: (String) -> Unit,
    onModeChange: (String) -> Unit = {},
    onFolderChange: (Long?) -> Unit,
    onToggleTag: (Long) -> Unit,
    onToggleSpeaker: (String) -> Unit = {},
    onDateRangeChange: (from: String, to: String) -> Unit = { _, _ -> },
    onSaveSession: (String) -> Unit = {},
    onLoadSession: (InquireSessionDto) -> Unit = {},
    onAsk: (String) -> Unit,
    onClearChat: () -> Unit,
    onOpenCitation: (recordingId: Long, startSec: Double?) -> Unit,
) {
    val layout = LocalAdaptiveLayout.current
    var showFiltersSheet by remember { mutableStateOf(false) }
    var showSessionsSheet by remember { mutableStateOf(false) }
    // Collapsed by default on foldables/tablets so the Ambrose conversation gets full width
    var filtersSidebarOpen by rememberSaveable { mutableStateOf(false) }
    var pickingDateField by remember { mutableStateOf<String?>(null) } // "from" or "to"

    val activeFilterCount = remember(scope, mode, selectedFolderId, selectedTagIds, selectedSpeakers, dateFrom, dateTo) {
        (if (scope != "all") 1 else 0) +
            (if (mode != "auto") 1 else 0) +
            (if (selectedFolderId != null) 1 else 0) +
            selectedTagIds.size +
            selectedSpeakers.size +
            (if (dateFrom.isNotBlank() || dateTo.isNotBlank()) 1 else 0)
    }

    val resetAllFilters: () -> Unit = {
        onScopeChange("all")
        onModeChange("auto")
        onFolderChange(null)
        selectedTagIds.toList().forEach { onToggleTag(it) }
        selectedSpeakers.toList().forEach { onToggleSpeaker(it) }
        onDateRangeChange("", "")
    }

    val filterControls: @Composable () -> Unit = {
        AmbroseFiltersPanel(
            scope = scope,
            mode = mode,
            folders = folders,
            tags = tags,
            speakers = speakers,
            selectedFolderId = selectedFolderId,
            selectedTagIds = selectedTagIds,
            selectedSpeakers = selectedSpeakers,
            dateFrom = dateFrom,
            dateTo = dateTo,
            activeFilterCount = activeFilterCount,
            onScopeChange = onScopeChange,
            onModeChange = onModeChange,
            onFolderChange = onFolderChange,
            onToggleTag = onToggleTag,
            onToggleSpeaker = onToggleSpeaker,
            onDateRangeChange = onDateRangeChange,
            onPickFromDate = { pickingDateField = "from" },
            onPickToDate = { pickingDateField = "to" },
            onResetAll = resetAllFilters,
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding(),
    ) {
        // Canonical 64 dp Header bar
        val filtersActive = (layout.showTwoPaneListDetail && filtersSidebarOpen) || activeFilterCount > 0
        SpeakrTopBar(
            title = "Ambrose",
            subtitle = "Ask questions across all your recordings",
            actions = {
                SpeakrActionPill(
                    label = if (activeFilterCount > 0) "Filters ($activeFilterCount)" else "Filters",
                    icon = Icons.Outlined.Tune,
                    active = filtersActive,
                    onClick = {
                        if (layout.showTwoPaneListDetail) {
                            filtersSidebarOpen = !filtersSidebarOpen
                        } else {
                            showFiltersSheet = true
                        }
                    },
                )
                IconButton(onClick = { showSessionsSheet = true }) {
                    Icon(Icons.Outlined.History, contentDescription = "Saved sessions")
                }
                if (turns.isNotEmpty()) {
                    IconButton(onClick = onClearChat) {
                        Icon(Icons.Outlined.DeleteSweep, contentDescription = "Clear conversation")
                    }
                }
            },
        )

        if (!inquireEnabled) {
            EmptyStateView(
                icon = Icons.Outlined.AutoAwesome,
                title = "Ambrose Inquire is disabled on this server",
                subtitle = "Enable ENABLE_INQUIRE_MODE on your Speakr server to ask questions across recordings.",
                modifier = Modifier.weight(1f),
            )
            return
        }

        val chatBody: @Composable (Modifier) -> Unit = { mod ->
            AmbroseChatPane(
                turns = turns,
                isBusy = isBusy,
                recordingTitlesById = recordingTitlesById,
                emptyTitle = "Ask across your library",
                emptySubtitle = "Search decisions, action items, or quotes across every meeting and jump directly to cited moments.",
                starterPrompts = listOf(
                    "What action items did I commit to this week?",
                    "Summarize our recent architecture discussions",
                    "What deadlines were mentioned recently?",
                ),
                busyLabel = busyLabel,
                inputPlaceholder = "Ask Ambrose across your recordings...",
                onSend = onAsk,
                onClickCitation = { cite ->
                    cite.recordingId?.let { id -> onOpenCitation(id, cite.startSec) }
                },
                modifier = mod,
                headerContent = if (activeFilterCount > 0 && (!layout.showTwoPaneListDetail || !filtersSidebarOpen)) {
                    {
                        ActiveFilterSummaryStrip(
                            scope = scope,
                            mode = mode,
                            folderName = folders.firstOrNull { it.id == selectedFolderId }?.name,
                            tagCount = selectedTagIds.size,
                            speakerCount = selectedSpeakers.size,
                            dateFrom = dateFrom,
                            dateTo = dateTo,
                            onReset = resetAllFilters,
                        )
                    }
                } else {
                    null
                },
            )
        }

        if (layout.showTwoPaneListDetail) {
            CollapsibleTwoPaneLayout(
                sidebarVisible = filtersSidebarOpen,
                sidebarWidth = 300.dp,
                sidebarSide = SidebarSide.END,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                sidebar = {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        filterControls()
                    }
                },
                detail = {
                    chatBody(Modifier.fillMaxSize())
                },
            )
        } else {
            chatBody(Modifier.weight(1f).fillMaxWidth())
        }
    }

    if (showFiltersSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFiltersSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 660.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SpeakrSheetHeader(
                    title = "Ambrose Filters",
                    onDone = { showFiltersSheet = false },
                )
                filterControls()
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (pickingDateField != null) {
        val field = pickingDateField!!
        val initialMillis = remember(field, dateFrom, dateTo) {
            val raw = if (field == "from") dateFrom else dateTo
            runCatching {
                LocalDate.parse(raw).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            }.getOrNull()
        }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { pickingDateField = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val ms = pickerState.selectedDateMillis
                        if (ms != null) {
                            val formatted = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toString()
                            if (field == "from") onDateRangeChange(formatted, dateTo)
                            else onDateRangeChange(dateFrom, formatted)
                        }
                        pickingDateField = null
                    },
                ) { Text("Select") }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            if (field == "from") onDateRangeChange("", dateTo)
                            else onDateRangeChange(dateFrom, "")
                            pickingDateField = null
                        },
                    ) { Text("Clear") }
                    TextButton(onClick = { pickingDateField = null }) { Text("Cancel") }
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showSessionsSheet) {
        var newSessionName by remember { mutableStateOf("") }
        ModalBottomSheet(onDismissRequest = { showSessionsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SpeakrSheetHeader(
                    title = "Saved Ambrose Sessions",
                    onDone = { showSessionsSheet = false },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = newSessionName,
                        onValueChange = { newSessionName = it },
                        label = { Text("Save current filters as...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = speakrLook.fieldShape,
                    )
                    Button(
                        onClick = {
                            onSaveSession(newSessionName.trim())
                            newSessionName = ""
                        },
                        enabled = newSessionName.isNotBlank(),
                    ) { Text("Save") }
                }
                if (sessions.isEmpty()) {
                    Text(
                        "No saved sessions yet. Save your active scope, folders, tags, and speaker filters for one-tap reuse.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    sessions.forEach { sess ->
                        SpeakrCard(
                            onClick = {
                                onLoadSession(sess)
                                showSessionsSheet = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(sess.sessionName ?: "Session #${sess.id}", style = MaterialTheme.typography.titleSmall)
                            sess.lastUsed?.let {
                                Text(
                                    "Last used ${it.substringBefore("T")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AmbroseFiltersPanel(
    scope: String,
    mode: String,
    folders: List<FolderEntity>,
    tags: List<TagEntity>,
    speakers: List<SpeakerEntity>,
    selectedFolderId: Long?,
    selectedTagIds: Set<Long>,
    selectedSpeakers: Set<String>,
    dateFrom: String,
    dateTo: String,
    activeFilterCount: Int,
    onScopeChange: (String) -> Unit,
    onModeChange: (String) -> Unit,
    onFolderChange: (Long?) -> Unit,
    onToggleTag: (Long) -> Unit,
    onToggleSpeaker: (String) -> Unit,
    onDateRangeChange: (String, String) -> Unit,
    onPickFromDate: () -> Unit,
    onPickToDate: () -> Unit,
    onResetAll: () -> Unit,
) {
    var folderMenuExpanded by remember { mutableStateOf(false) }
    var speakerQuery by remember { mutableStateOf("") }
    var showAllSpeakers by remember { mutableStateOf(false) }
    val selectedFolder = remember(folders, selectedFolderId) { folders.firstOrNull { it.id == selectedFolderId } }
    val speakerIndexMap = remember(speakers) { SpeakrColors.speakerIndex(speakers.map { it.name }) }

    if (activeFilterCount > 0) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "$activeFilterCount active filter${if (activeFilterCount == 1) "" else "s"}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            TextButton(
                onClick = onResetAll,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text("Reset all")
            }
        }
    }

    // Scope & Search Mode (clean segmented controls)
    SpeakrCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        SectionLabel("Scope")
        Spacer(Modifier.height(8.dp))
        val scopes = listOf("all" to "All", "own" to "Mine", "shared" to "Shared")
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            scopes.forEachIndexed { idx, (id, label) ->
                SegmentedButton(
                    selected = scope == id,
                    onClick = { onScopeChange(id) },
                    shape = SegmentedButtonDefaults.itemShape(idx, scopes.size),
                    icon = {},
                ) { Text(label, maxLines = 1, style = MaterialTheme.typography.labelMedium) }
            }
        }

        Spacer(Modifier.height(14.dp))
        SectionLabel("Search Mode")
        Spacer(Modifier.height(8.dp))
        val modes = listOf("auto" to "Auto", "rag" to "Fast", "agent" to "Deep")
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            modes.forEachIndexed { idx, (id, label) ->
                SegmentedButton(
                    selected = mode == id,
                    onClick = { onModeChange(id) },
                    shape = SegmentedButtonDefaults.itemShape(idx, modes.size),
                    icon = {},
                ) { Text(label, maxLines = 1, style = MaterialTheme.typography.labelMedium) }
            }
        }
    }

    // Folder & Tags
    if (folders.isNotEmpty() || tags.isNotEmpty()) {
        SpeakrCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
            if (folders.isNotEmpty()) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    SpeakrSelectorRow(
                        label = "Folder",
                        value = selectedFolder?.name ?: "All folders",
                        leadingIcon = Icons.Outlined.Folder,
                        leadingIconTint = selectedFolder?.color?.let { SpeakrColors.parseHex(it, MaterialTheme.colorScheme.primary) }
                            ?: MaterialTheme.colorScheme.onSurfaceVariant,
                        placeholder = selectedFolder == null,
                        onClick = { folderMenuExpanded = true },
                    )
                    DropdownMenu(expanded = folderMenuExpanded, onDismissRequest = { folderMenuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("All folders") },
                            trailingIcon = if (selectedFolderId == null) {
                                { Icon(Icons.Filled.Check, null, Modifier.size(16.dp)) }
                            } else null,
                            onClick = { onFolderChange(null); folderMenuExpanded = false },
                        )
                        folders.forEach { folder ->
                            val dot = SpeakrColors.parseHex(folder.color, SpeakrColors.FOLDER_FALLBACK)
                            DropdownMenuItem(
                                text = { Text(folder.name) },
                                leadingIcon = { Box(Modifier.size(10.dp).clip(CircleShape).background(dot)) },
                                trailingIcon = if (selectedFolderId == folder.id) {
                                    { Icon(Icons.Filled.Check, null, Modifier.size(16.dp)) }
                                } else null,
                                onClick = { onFolderChange(folder.id); folderMenuExpanded = false },
                            )
                        }
                    }
                }
            }

            if (tags.isNotEmpty()) {
                if (folders.isNotEmpty()) Spacer(Modifier.height(14.dp))
                SectionLabel("Tags")
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    tags.forEach { tag ->
                        val dot = SpeakrColors.parseHex(tag.color, SpeakrColors.TAG_FALLBACK)
                        FilterChip(
                            selected = tag.id in selectedTagIds,
                            onClick = { onToggleTag(tag.id) },
                            leadingIcon = { Box(Modifier.size(8.dp).clip(CircleShape).background(dot)) },
                            label = { Text(tag.name) },
                        )
                    }
                }
            }
        }
    }

    // Speakers (searchable + collapsible)
    if (speakers.isNotEmpty()) {
        SpeakrCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionLabel("Speakers (${speakers.size})")
                if (selectedSpeakers.isNotEmpty()) {
                    Text(
                        "${selectedSpeakers.size} selected",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (speakers.size > 6) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = speakerQuery,
                    onValueChange = { speakerQuery = it },
                    placeholder = { Text("Filter speakers...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null, Modifier.size(16.dp)) },
                    trailingIcon = if (speakerQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { speakerQuery = "" }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Outlined.Close, "Clear", Modifier.size(14.dp))
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = speakrLook.fieldShape,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(8.dp))
            val filteredSpeakers = remember(speakers, speakerQuery, selectedSpeakers) {
                val q = speakerQuery.trim().lowercase()
                val base = if (q.isEmpty()) speakers else speakers.filter { it.name.lowercase().contains(q) }
                base.sortedByDescending { it.name in selectedSpeakers }
            }
            val visibleSpeakers = if (showAllSpeakers || speakerQuery.isNotBlank()) filteredSpeakers else filteredSpeakers.take(6)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                visibleSpeakers.forEach { spk ->
                    val color = SpeakrColors.speakerColor(speakerIndexMap[spk.name] ?: 0, false)
                    FilterChip(
                        selected = spk.name in selectedSpeakers,
                        onClick = { onToggleSpeaker(spk.name) },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(color.bg),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    spk.name.trim().firstOrNull()?.uppercase() ?: "?",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = color.fg,
                                )
                            }
                        },
                        label = { Text(spk.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
            if (speakerQuery.isBlank() && filteredSpeakers.size > 6) {
                Spacer(Modifier.height(4.dp))
                TextButton(
                    onClick = { showAllSpeakers = !showAllSpeakers },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                ) {
                    Text(if (showAllSpeakers) "Show fewer speakers" else "Show all ${filteredSpeakers.size} speakers")
                }
            }
        }
    }

    // Date range (quick presets + real Material 3 DatePicker buttons)
    SpeakrCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        SectionLabel("Date Range")
        Spacer(Modifier.height(8.dp))
        val today = remember { LocalDate.now() }
        val presets = listOf(
            "Any" to ("" to ""),
            "7d" to (today.minusDays(7).toString() to today.toString()),
            "30d" to (today.minusDays(30).toString() to today.toString()),
            "90d" to (today.minusDays(90).toString() to today.toString()),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            presets.forEach { (label, range) ->
                val isSelected = dateFrom == range.first && dateTo == range.second
                FilterChip(
                    selected = isSelected,
                    onClick = { onDateRangeChange(range.first, range.second) },
                    label = { Text(label) },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            DatePickerFieldButton(
                label = "From",
                value = dateFrom,
                onClick = onPickFromDate,
                modifier = Modifier.weight(1f),
            )
            DatePickerFieldButton(
                label = "To",
                value = dateTo,
                onClick = onPickToDate,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DatePickerFieldButton(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = speakrLook.fieldShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                Icons.Outlined.CalendarToday,
                contentDescription = null,
                tint = if (value.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    value.ifBlank { "Any date" },
                    style = MaterialTheme.typography.bodySmall.merge(MonoTextStyle),
                    color = if (value.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ActiveFilterSummaryStrip(
    scope: String,
    mode: String,
    folderName: String?,
    tagCount: Int,
    speakerCount: Int,
    dateFrom: String,
    dateTo: String,
    onReset: () -> Unit,
) {
    val chips = buildList {
        if (scope != "all") add(if (scope == "own") "Mine" else "Shared")
        if (mode != "auto") add(if (mode == "rag") "Fast" else "Deep")
        if (!folderName.isNullOrBlank()) add(folderName)
        if (tagCount > 0) add("$tagCount tag${if (tagCount == 1) "" else "s"}")
        if (speakerCount > 0) add("$speakerCount speaker${if (speakerCount == 1) "" else "s"}")
        if (dateFrom.isNotBlank() || dateTo.isNotBlank()) {
            add("${dateFrom.ifBlank { "…" }} → ${dateTo.ifBlank { "now" }}")
        }
    }
    if (chips.isEmpty()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.65f))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        chips.forEach { text ->
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
            ) {
                Text(
                    text,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                )
            }
        }
        TextButton(
            onClick = onReset,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
        ) {
            Text("Reset", style = MaterialTheme.typography.labelSmall)
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

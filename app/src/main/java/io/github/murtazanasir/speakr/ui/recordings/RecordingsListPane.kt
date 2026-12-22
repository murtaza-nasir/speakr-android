package io.github.murtazanasir.speakr.ui.recordings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallMerge
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.murtazanasir.speakr.data.api.JobStatusDto
import io.github.murtazanasir.speakr.data.api.SearchHitDto
import io.github.murtazanasir.speakr.data.db.FolderEntity
import io.github.murtazanasir.speakr.data.db.LocalUploadEntity
import io.github.murtazanasir.speakr.data.db.SpeakerEntity
import io.github.murtazanasir.speakr.data.db.TagEntity
import io.github.murtazanasir.speakr.ui.look.SectionLabel
import io.github.murtazanasir.speakr.data.repo.RecordingItem
import io.github.murtazanasir.speakr.ui.look.EmptyStateView
import io.github.murtazanasir.speakr.ui.look.HorizontalScrollFadeRow
import io.github.murtazanasir.speakr.ui.look.MonoTextStyle
import io.github.murtazanasir.speakr.ui.look.SpeakrCard
import io.github.murtazanasir.speakr.ui.look.SpeakrColors
import io.github.murtazanasir.speakr.ui.look.SpeakrSheetHeader
import io.github.murtazanasir.speakr.ui.look.SpeakrTokens
import io.github.murtazanasir.speakr.ui.look.StatusPill
import io.github.murtazanasir.speakr.ui.look.StatusTone
import io.github.murtazanasir.speakr.ui.look.TagPill
import io.github.murtazanasir.speakr.ui.look.formatDuration
import io.github.murtazanasir.speakr.ui.look.speakrLook

enum class RecordingSort(val label: String) {
    NEWEST("Newest"),
    MEETING_DATE("Meeting date"),
    OLDEST("Oldest"),
    LONGEST("Longest"),
    SHORTEST("Shortest"),
    TITLE("Title A–Z"),
}

data class RecordingFilterState(
    val query: String = "",
    val semanticSearch: Boolean = false,
    val sort: RecordingSort = RecordingSort.NEWEST,
    val folderId: Long? = null,
    val onlyUnfiled: Boolean = false,
    val tagId: Long? = null,
    val tagIds: Set<Long> = emptySet(),
    val speakerName: String? = null,
    val dateFrom: String? = null,
    val dateTo: String? = null,
    val statusFilter: String? = null,
    val onlyInbox: Boolean = false,
    val onlyStarred: Boolean = false,
    val showArchived: Boolean = false,
    val onlySharedWithMe: Boolean = false,
    val onlyAudioRemoved: Boolean = false,
) {
    val activeAdvancedCount: Int
        get() = listOfNotNull(
            speakerName?.takeIf { it.isNotBlank() },
            dateFrom?.takeIf { it.isNotBlank() },
            dateTo?.takeIf { it.isNotBlank() },
            statusFilter?.takeIf { it.isNotBlank() },
        ).size + tagIds.size + (if (onlyAudioRemoved) 1 else 0)

    val hasActiveFilters: Boolean
        get() = folderId != null || onlyUnfiled || tagId != null || tagIds.isNotEmpty() || !speakerName.isNullOrBlank() ||
            !dateFrom.isNullOrBlank() || !dateTo.isNullOrBlank() || !statusFilter.isNullOrBlank() ||
            onlyInbox || onlyStarred || showArchived || onlySharedWithMe || onlyAudioRemoved
}

fun applyRecordingFilters(
    items: List<RecordingItem>,
    filter: RecordingFilterState,
): List<RecordingItem> {
    val q = filter.query.trim().lowercase()
    val requiredTags = (filter.tagIds + listOfNotNull(filter.tagId))
    val spkFilter = filter.speakerName?.trim()?.lowercase().orEmpty()
    val from = filter.dateFrom?.trim().orEmpty()
    val to = filter.dateTo?.trim().orEmpty()
    val statusF = filter.statusFilter?.trim()?.lowercase().orEmpty()

    val filtered = items.filter { r ->
        // Matches Speakr Web: archived recordings stay hidden in normal browsing,
        // appear in Archive view, and surface with an Archived badge in search results.
        if (!filter.showArchived && q.isEmpty() && r.isArchived) return@filter false
        if (filter.showArchived && !r.isArchived) return@filter false
        if (filter.onlyInbox && !r.isInbox) return@filter false
        if (filter.onlyStarred && !r.isHighlighted) return@filter false
        if (filter.onlySharedWithMe && !r.isShared) return@filter false
        if (filter.onlyAudioRemoved && !r.audioDeleted) return@filter false
        if (filter.onlyUnfiled && r.folderId != null) return@filter false
        if (filter.folderId != null && r.folderId != filter.folderId) return@filter false
        if (requiredTags.isNotEmpty()) {
            val recTagIds = r.tags.map { it.id }.toSet()
            if (!requiredTags.all { it in recTagIds }) return@filter false
        }
        if (spkFilter.isNotEmpty()) {
            val match = spkFilter in r.participants.orEmpty().lowercase() || spkFilter in r.title.lowercase()
            if (!match) return@filter false
        }
        val recDate = formatShortDate(r.meetingDate ?: r.createdAt)
        if (from.length == 10 && recDate.length == 10 && recDate < from) return@filter false
        if (to.length == 10 && recDate.length == 10 && recDate > to) return@filter false
        if (statusF.isNotEmpty() && r.status.lowercase() != statusF) return@filter false
        if (q.isNotEmpty() && !filter.semanticSearch) {
            val haystack = buildString {
                append(r.title).append(' ')
                append(r.summaryPreview.orEmpty()).append(' ')
                append(r.participants.orEmpty()).append(' ')
                append(r.folderName.orEmpty()).append(' ')
                r.tags.forEach { append(it.name).append(' ') }
            }.lowercase()
            if (q !in haystack) return@filter false
        }
        true
    }
    return when (filter.sort) {
        RecordingSort.NEWEST -> filtered.sortedByDescending { it.createdAt }
        RecordingSort.MEETING_DATE -> filtered.sortedByDescending { it.meetingDate ?: it.createdAt }
        RecordingSort.OLDEST -> filtered.sortedBy { it.createdAt }
        RecordingSort.LONGEST -> filtered.sortedByDescending { it.audioDuration ?: 0.0 }
        RecordingSort.SHORTEST -> filtered.sortedBy { it.audioDuration ?: Double.MAX_VALUE }
        RecordingSort.TITLE -> filtered.sortedBy { it.title.lowercase() }
    }
}

@Composable
fun RecordingsListPane(
    recordings: List<RecordingItem>,
    localUploads: List<LocalUploadEntity>,
    isLoading: Boolean = false,
    folders: List<FolderEntity>,
    tags: List<TagEntity>,
    speakers: List<SpeakerEntity> = emptyList(),
    activeJobsByRecordingId: Map<Long, JobStatusDto> = emptyMap(),
    filter: RecordingFilterState,
    semanticHits: List<SearchHitDto>,
    semanticEnabled: Boolean,
    isSearchingSemantic: Boolean = false,
    selectedRecordingId: Long?,
    multiSelection: Set<Long>,
    isSyncing: Boolean,
    pendingOpCount: Int,
    unreadNotificationCount: Int = 0,
    onFilterChange: (RecordingFilterState) -> Unit,
    onRunSemanticSearch: (String) -> Unit,
    onSelectRecording: (Long, Double?) -> Unit,
    onToggleMultiSelect: (Long) -> Unit,
    onClearMultiSelect: () -> Unit,
    onToggleStar: (Long) -> Unit,
    onToggleInbox: (Long) -> Unit = {},
    onBatchToggleInbox: (Set<Long>) -> Unit = {},
    onBatchArchive: (Set<Long>) -> Unit,
    onBatchDelete: (Set<Long>) -> Unit,
    onBatchTranscribe: (Set<Long>) -> Unit,
    onBatchMoveFolder: (Set<Long>) -> Unit = {},
    onBatchEditTags: (Set<Long>) -> Unit = {},
    onBatchMerge: (Set<Long>) -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onManageFolders: () -> Unit = {},
    onManageTags: () -> Unit = {},
    onRefresh: () -> Unit,
    onRetryUploads: () -> Unit,
    onStartRecord: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
) {
    val palette = speakrLook.palette
    val filtered = remember(recordings, filter) { applyRecordingFilters(recordings, filter) }
    val inboxCount = remember(recordings) { recordings.count { it.isInbox && !it.isArchived } }
    var showSortMenu by remember { mutableStateOf(false) }
    var showFolderMenu by remember { mutableStateOf(false) }
    var showTagMenu by remember { mutableStateOf(false) }
    var showAdvancedFilters by remember { mutableStateOf(false) }
    var showBatchOverflow by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        // Contextual multi-select toolbar OR canonical 64 dp search top bar
        if (multiSelection.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(SpeakrTokens.TopBarHeight)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = SpeakrTokens.SpaceXs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClearMultiSelect) {
                    Icon(Icons.Outlined.Close, contentDescription = "Cancel selection")
                }
                Text(
                    text = "${multiSelection.size} selected",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                val selectedItems = recordings.filter { it.id in multiSelection }
                val anySelectedInbox = selectedItems.any { it.isInbox }
                val allSelectedArchived = selectedItems.isNotEmpty() && selectedItems.all { it.isArchived }
                IconButton(onClick = { onBatchToggleInbox(multiSelection) }) {
                    Icon(
                        if (anySelectedInbox) Icons.Filled.Inbox else Icons.Outlined.Inbox,
                        contentDescription = if (anySelectedInbox) "Mark as read" else "Move to inbox",
                    )
                }
                IconButton(onClick = { onBatchArchive(multiSelection) }) {
                    Icon(
                        Icons.Outlined.Archive,
                        contentDescription = if (allSelectedArchived) "Unarchive" else "Archive",
                    )
                }
                IconButton(onClick = { onBatchDelete(multiSelection) }) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = palette.danger)
                }
                Box {
                    IconButton(onClick = { showBatchOverflow = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "More batch actions")
                    }
                    DropdownMenu(expanded = showBatchOverflow, onDismissRequest = { showBatchOverflow = false }) {
                        DropdownMenuItem(
                            text = { Text("Move to folder") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.DriveFileMove, null) },
                            onClick = { showBatchOverflow = false; onBatchMoveFolder(multiSelection) },
                        )
                        DropdownMenuItem(
                            text = { Text("Edit tags") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Label, null) },
                            onClick = { showBatchOverflow = false; onBatchEditTags(multiSelection) },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        DropdownMenuItem(
                            text = { Text("Re-transcribe") },
                            leadingIcon = { Icon(Icons.Outlined.GraphicEq, null) },
                            onClick = { showBatchOverflow = false; onBatchTranscribe(multiSelection) },
                        )
                        if (multiSelection.size >= 2) {
                            DropdownMenuItem(
                                text = { Text("Merge recordings") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.CallMerge, null) },
                                onClick = { showBatchOverflow = false; onBatchMerge(multiSelection) },
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(SpeakrTokens.TopBarHeight)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(start = SpeakrTokens.SpaceMd, end = SpeakrTokens.SpaceSm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SpeakrTokens.SpaceXs),
            ) {
                Surface(
                    shape = RoundedCornerShape(SpeakrTokens.RadiusPill),
                    color = palette.inputBg,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 12.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            if (filter.semanticSearch) Icons.Outlined.AutoAwesome else Icons.Outlined.Search,
                            contentDescription = null,
                            tint = if (filter.semanticSearch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(SpeakrTokens.IconMd),
                        )
                        BasicTextField(
                            value = filter.query,
                            onValueChange = { next ->
                                onFilterChange(filter.copy(query = next))
                                if (filter.semanticSearch && next.trim().length >= 3) {
                                    onRunSemanticSearch(next.trim())
                                }
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.weight(1f),
                            decorationBox = { innerTextField ->
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    if (filter.query.isEmpty()) {
                                        Text(
                                            text = if (filter.semanticSearch) "Semantic AI search..." else "Search recordings...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    innerTextField()
                                }
                            },
                        )
                        if (filter.query.isNotEmpty()) {
                            IconButton(
                                onClick = { onFilterChange(filter.copy(query = "")) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear", modifier = Modifier.size(SpeakrTokens.IconMd))
                            }
                        }
                        if (semanticEnabled) {
                            IconButton(
                                onClick = {
                                    val nextSem = !filter.semanticSearch
                                    onFilterChange(filter.copy(semanticSearch = nextSem))
                                    if (nextSem && filter.query.trim().length >= 3) {
                                        onRunSemanticSearch(filter.query.trim())
                                    }
                                },
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.AutoAwesome,
                                    contentDescription = "Toggle semantic search",
                                    tint = if (filter.semanticSearch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(SpeakrTokens.IconMd),
                                )
                            }
                        }
                        IconButton(
                            onClick = { showAdvancedFilters = true },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Tune,
                                contentDescription = "Advanced filters",
                                tint = if (filter.activeAdvancedCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(SpeakrTokens.IconMd),
                            )
                        }
                    }
                }
                IconButton(onClick = onOpenNotifications) {
                    BadgedBox(
                        badge = {
                            if (unreadNotificationCount > 0) {
                                Badge { Text(if (unreadNotificationCount > 9) "9+" else "$unreadNotificationCount") }
                            }
                        },
                    ) {
                        Icon(
                            Icons.Outlined.Notifications,
                            contentDescription = "Notifications",
                        )
                    }
                }
                IconButton(onClick = onRefresh) {
                    Icon(
                        Icons.Outlined.Refresh,
                        contentDescription = "Sync recordings",
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }

        if (isSyncing) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(2.dp))
        }

        // Single-row swipeable filter chips with scroll fade + chevron hints
        HorizontalScrollFadeRow(
            modifier = Modifier.fillMaxWidth(),
            fadeColor = MaterialTheme.colorScheme.background,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box {
                FilterChip(
                    selected = filter.sort != RecordingSort.NEWEST,
                    onClick = { showSortMenu = true },
                    label = { Text(filter.sort.label) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                    val dateSorts = listOf(RecordingSort.NEWEST, RecordingSort.MEETING_DATE, RecordingSort.OLDEST)
                    val durationSorts = listOf(RecordingSort.LONGEST, RecordingSort.SHORTEST)
                    val alphaSorts = listOf(RecordingSort.TITLE)
                    listOf(dateSorts, durationSorts, alphaSorts).forEachIndexed { groupIdx, group ->
                        if (groupIdx > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        group.forEach { s ->
                            DropdownMenuItem(
                                text = { Text(s.label) },
                                trailingIcon = if (filter.sort == s) {
                                    { Icon(Icons.Filled.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary) }
                                } else null,
                                onClick = {
                                    onFilterChange(filter.copy(sort = s))
                                    showSortMenu = false
                                },
                            )
                        }
                    }
                }
            }

            val selectedFolder = folders.firstOrNull { it.id == filter.folderId }
            Box {
                FilterChip(
                    selected = selectedFolder != null || filter.onlyUnfiled,
                    onClick = { showFolderMenu = true },
                    label = {
                        Text(
                            when {
                                filter.onlyUnfiled -> "Unfiled"
                                selectedFolder != null -> selectedFolder.name
                                else -> "Folder"
                            },
                        )
                    },
                    leadingIcon = { Icon(Icons.Outlined.Folder, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
                DropdownMenu(expanded = showFolderMenu, onDismissRequest = { showFolderMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("All folders") },
                        trailingIcon = if (filter.folderId == null && !filter.onlyUnfiled) {
                            { Icon(Icons.Filled.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary) }
                        } else null,
                        onClick = {
                            onFilterChange(filter.copy(folderId = null, onlyUnfiled = false))
                            showFolderMenu = false
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Unfiled (no folder)") },
                        trailingIcon = if (filter.onlyUnfiled) {
                            { Icon(Icons.Filled.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary) }
                        } else null,
                        onClick = {
                            onFilterChange(filter.copy(folderId = null, onlyUnfiled = true))
                            showFolderMenu = false
                        },
                    )
                    if (folders.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    folders.forEach { f ->
                        val fColor = SpeakrColors.parseHex(f.color, SpeakrColors.FOLDER_FALLBACK)
                        DropdownMenuItem(
                            text = { Text("${f.name} (${f.totalRecordingCount})") },
                            leadingIcon = { Box(Modifier.size(10.dp).clip(CircleShape).background(fColor)) },
                            trailingIcon = if (filter.folderId == f.id) {
                                { Icon(Icons.Filled.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary) }
                            } else null,
                            onClick = {
                                onFilterChange(filter.copy(folderId = f.id, onlyUnfiled = false))
                                showFolderMenu = false
                            },
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DropdownMenuItem(
                        text = { Text("Manage folders…", color = MaterialTheme.colorScheme.primary) },
                        leadingIcon = { Icon(Icons.Outlined.Settings, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            showFolderMenu = false
                            onManageFolders()
                        },
                    )
                }
            }

            FilterChip(
                selected = filter.onlyInbox,
                onClick = { onFilterChange(filter.copy(onlyInbox = !filter.onlyInbox)) },
                label = { Text(if (inboxCount > 0) "Inbox ($inboxCount)" else "Inbox") },
                leadingIcon = { Icon(Icons.Outlined.Inbox, contentDescription = null, modifier = Modifier.size(16.dp)) },
            )
            FilterChip(
                selected = filter.onlyStarred,
                onClick = { onFilterChange(filter.copy(onlyStarred = !filter.onlyStarred)) },
                label = { Text("Starred") },
                leadingIcon = { Icon(Icons.Outlined.StarBorder, contentDescription = null, modifier = Modifier.size(16.dp)) },
            )
            FilterChip(
                selected = filter.showArchived,
                onClick = { onFilterChange(filter.copy(showArchived = !filter.showArchived)) },
                label = { Text("Archived") },
                leadingIcon = { Icon(Icons.Outlined.Archive, contentDescription = null, modifier = Modifier.size(16.dp)) },
            )
            FilterChip(
                selected = filter.onlySharedWithMe,
                onClick = { onFilterChange(filter.copy(onlySharedWithMe = !filter.onlySharedWithMe)) },
                label = { Text("From others") },
                leadingIcon = { Icon(Icons.Outlined.Group, contentDescription = null, modifier = Modifier.size(16.dp)) },
            )

            val selectedTag = tags.firstOrNull { it.id == filter.tagId }
            Box {
                FilterChip(
                    selected = selectedTag != null,
                    onClick = { showTagMenu = true },
                    label = { Text(selectedTag?.name ?: "Tag") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Label, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
                DropdownMenu(expanded = showTagMenu, onDismissRequest = { showTagMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("All tags") },
                        trailingIcon = if (filter.tagId == null) {
                            { Icon(Icons.Filled.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary) }
                        } else null,
                        onClick = {
                            onFilterChange(filter.copy(tagId = null))
                            showTagMenu = false
                        },
                    )
                    if (tags.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    tags.forEach { t ->
                        val tColor = SpeakrColors.parseHex(t.color, SpeakrColors.TAG_FALLBACK)
                        DropdownMenuItem(
                            text = { Text(t.name) },
                            leadingIcon = { Box(Modifier.size(10.dp).clip(CircleShape).background(tColor)) },
                            trailingIcon = if (filter.tagId == t.id) {
                                { Icon(Icons.Filled.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary) }
                            } else null,
                            onClick = {
                                onFilterChange(filter.copy(tagId = t.id))
                                showTagMenu = false
                            },
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DropdownMenuItem(
                        text = { Text("Manage tags…", color = MaterialTheme.colorScheme.primary) },
                        leadingIcon = { Icon(Icons.Outlined.Settings, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            showTagMenu = false
                            onManageTags()
                        },
                    )
                }
            }

            if (filter.hasActiveFilters) {
                FilterChip(
                    selected = false,
                    onClick = { onFilterChange(RecordingFilterState(query = filter.query, semanticSearch = filter.semanticSearch, sort = filter.sort)) },
                    label = { Text("Clear") },
                    leadingIcon = { Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
            }
        }

        AnimatedVisibility(visible = pendingOpCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.warningContainer)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.Sync, contentDescription = null, tint = palette.onWarningContainer, modifier = Modifier.size(16.dp))
                Text(
                    text = "$pendingOpCount offline change${if (pendingOpCount == 1) "" else "s"} waiting to sync",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onWarningContainer,
                )
            }
        }

        // Semantic hits mode
        if (filter.semanticSearch && filter.query.trim().length >= 3) {
            if (isSearchingSemantic) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(2.dp))
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (semanticHits.isEmpty() && !isSearchingSemantic) {
                    item {
                        EmptyStateView(
                            icon = Icons.Outlined.AutoAwesome,
                            title = "No semantic matches",
                            subtitle = "Try rephrasing your question or switch back to keyword search.",
                        )
                    }
                } else {
                    itemsIndexed(
                        items = semanticHits,
                        key = { idx, hit -> "${idx}:${hit.recordingId}:${hit.segmentIndex ?: -1}" },
                    ) { _, hit ->
                        SpeakrCard(
                            onClick = { onSelectRecording(hit.recordingId, hit.startTime) },
                            contentPadding = PaddingValues(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = hit.title ?: "Recording #${hit.recordingId}",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                hit.startTime?.let {
                                    Spacer(Modifier.width(8.dp))
                                    StatusPill(text = formatDuration(it), tone = StatusTone.INFO)
                                }
                            }
                            if (!hit.speaker.isNullOrBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = hit.speaker,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            val snippetText = hit.displaySnippet
                            if (!snippetText.isNullOrBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = snippetText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            return
        }

        val activeUploads = localUploads.filter { it.status != "UPLOADED" }

        if (isLoading) {
            Spacer(Modifier.weight(1f))
        } else if (filtered.isEmpty() && activeUploads.isEmpty()) {
            EmptyStateView(
                icon = Icons.Outlined.GraphicEq,
                title = if (filter.hasActiveFilters || filter.query.isNotBlank()) "No matching recordings" else "No recordings yet",
                subtitle = if (filter.hasActiveFilters || filter.query.isNotBlank()) {
                    "Clear or adjust your filters to see more recordings."
                } else {
                    "Tap Record to capture your first meeting, lecture, or voice note."
                },
                actionLabel = if (filter.hasActiveFilters) "Clear filters" else "Start recording",
                onAction = {
                    if (filter.hasActiveFilters) onFilterChange(RecordingFilterState())
                    else onStartRecord()
                },
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(activeUploads, key = { "upload_${it.idempotencyKey}" }) { upload ->
                    LocalUploadCard(upload = upload, onRetry = onRetryUploads)
                }
                items(filtered, key = { it.id }) { item ->
                    val isSelected = item.id == selectedRecordingId
                    val isChecked = item.id in multiSelection
                    RecordingRowCard(
                        item = item,
                        activeJob = activeJobsByRecordingId[item.id],
                        isActive = isSelected,
                        isChecked = isChecked,
                        selectionMode = multiSelection.isNotEmpty(),
                        onClick = {
                            if (multiSelection.isNotEmpty()) onToggleMultiSelect(item.id)
                            else onSelectRecording(item.id, null)
                        },
                        onLongClick = { onToggleMultiSelect(item.id) },
                        onToggleStar = { onToggleStar(item.id) },
                        onToggleInbox = { onToggleInbox(item.id) },
                    )
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    if (showAdvancedFilters) {
        AdvancedFiltersSheet(
            filter = filter,
            tags = tags,
            speakers = speakers,
            onApply = {
                onFilterChange(it)
                showAdvancedFilters = false
            },
            onReset = {
                onFilterChange(RecordingFilterState(query = filter.query, semanticSearch = filter.semanticSearch))
                showAdvancedFilters = false
            },
            onDismiss = { showAdvancedFilters = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdvancedFiltersSheet(
    filter: RecordingFilterState,
    tags: List<TagEntity>,
    speakers: List<SpeakerEntity>,
    onApply: (RecordingFilterState) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tagIds by remember(filter) { mutableStateOf(filter.tagIds + listOfNotNull(filter.tagId)) }
    var speakerName by remember(filter) { mutableStateOf(filter.speakerName.orEmpty()) }
    var dateFrom by remember(filter) { mutableStateOf(filter.dateFrom.orEmpty()) }
    var dateTo by remember(filter) { mutableStateOf(filter.dateTo.orEmpty()) }
    var statusFilter by remember(filter) { mutableStateOf(filter.statusFilter) }
    var onlyAudioRemoved by remember(filter) { mutableStateOf(filter.onlyAudioRemoved) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SpeakrSheetHeader(
                title = "Advanced Filters",
                onDone = onReset,
                doneLabel = "Reset all",
            )

            if (tags.isNotEmpty()) {
                SectionLabel("Multi-tag filter (must match all)")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    tags.forEach { tag ->
                        val selected = tag.id in tagIds
                        FilterChip(
                            selected = selected,
                            onClick = { tagIds = if (selected) tagIds - tag.id else tagIds + tag.id },
                            label = { Text(tag.name) },
                        )
                    }
                }
            }

            if (speakers.isNotEmpty()) {
                SectionLabel("Speaker / participant")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    speakers.take(12).forEach { spk ->
                        val selected = speakerName.equals(spk.name, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = { speakerName = if (selected) "" else spk.name },
                            label = { Text(spk.name) },
                        )
                    }
                }
            }

            SectionLabel("Date range (YYYY-MM-DD)")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = dateFrom,
                    onValueChange = { dateFrom = it },
                    label = { Text("From") },
                    placeholder = { Text("2026-01-01") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = speakrLook.fieldShape,
                )
                OutlinedTextField(
                    value = dateTo,
                    onValueChange = { dateTo = it },
                    label = { Text("To") },
                    placeholder = { Text("2026-12-31") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = speakrLook.fieldShape,
                )
            }

            SectionLabel("Status")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(null to "Any", "completed" to "Completed", "processing" to "Processing", "failed" to "Failed")
                    .forEach { (st, label) ->
                        FilterChip(
                            selected = statusFilter == st,
                            onClick = { statusFilter = st },
                            label = { Text(label) },
                        )
                    }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Audio removed only", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = onlyAudioRemoved, onCheckedChange = { onlyAudioRemoved = it })
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                Button(
                    onClick = {
                        onApply(
                            filter.copy(
                                tagId = null,
                                tagIds = tagIds,
                                speakerName = speakerName.trim().takeIf { it.isNotBlank() },
                                dateFrom = dateFrom.trim().takeIf { it.isNotBlank() },
                                dateTo = dateTo.trim().takeIf { it.isNotBlank() },
                                statusFilter = statusFilter,
                                onlyAudioRemoved = onlyAudioRemoved,
                            ),
                        )
                    },
                    modifier = Modifier.weight(1.4f),
                ) { Text("Apply Filters") }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun LocalUploadCard(
    upload: LocalUploadEntity,
    onRetry: () -> Unit,
) {
    val palette = speakrLook.palette
    SpeakrCard(
        containerColor = if (upload.status == "FAILED") palette.dangerContainer else palette.infoContainer,
        borderColor = MaterialTheme.colorScheme.outlineVariant,
        contentPadding = PaddingValues(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                Icons.Outlined.CloudUpload,
                contentDescription = null,
                tint = if (upload.status == "FAILED") palette.onDangerContainer else palette.onInfoContainer,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = upload.title.ifBlank { upload.fileName },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when (upload.status) {
                        "UPLOADING" -> "Uploading to Speakr..."
                        "FAILED" -> upload.errorMessage ?: "Upload failed"
                        else -> "Queued offline (${formatDuration(upload.durationSec)})"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (upload.status == "FAILED" || upload.status == "QUEUED") {
                TextButton(onClick = onRetry) { Text("Retry") }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecordingRowCard(
    item: RecordingItem,
    activeJob: JobStatusDto? = null,
    isActive: Boolean,
    isChecked: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleStar: () -> Unit,
    onToggleInbox: () -> Unit = {},
) {
    val palette = speakrLook.palette
    val containerColor = when {
        isChecked -> palette.rowSelected
        isActive -> palette.rowSelected
        else -> MaterialTheme.colorScheme.surface
    }
    val borderColor = if (isActive || isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    val shape = speakrLook.cardShape

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = shape,
        color = containerColor,
        border = BorderStroke(if (isActive || isChecked) 1.5.dp else 1.dp, borderColor),
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (selectionMode) {
                    Icon(
                        imageVector = if (isChecked) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = if (isChecked) "Selected" else "Not selected",
                        tint = if (isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp).size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = if (item.isInbox) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = formatShortDate(item.meetingDate ?: item.createdAt),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (item.audioDuration != null) {
                            Text(
                                text = "·",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = formatDuration(item.audioDuration),
                                style = MaterialTheme.typography.bodySmall.merge(MonoTextStyle),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (item.showsVideoMark) {
                            Icon(
                                imageVector = Icons.Outlined.Videocam,
                                contentDescription = "Video recording",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        if (item.isShared && !item.ownerName.isNullOrBlank()) {
                            Text(
                                text = "· ${item.ownerName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (item.isInbox) {
                        Surface(
                            onClick = onToggleInbox,
                            shape = RoundedCornerShape(999.dp),
                            color = palette.infoContainer,
                            border = BorderStroke(1.dp, palette.info.copy(alpha = 0.45f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Inbox,
                                    contentDescription = "Mark as read",
                                    tint = palette.info,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onToggleStar,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = if (item.isHighlighted) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = if (item.isHighlighted) "Unstar" else "Star",
                            tint = if (item.isHighlighted) palette.star else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            if (activeJob != null && activeJob.resolvedStatus in setOf("queued", "processing")) {
                Spacer(Modifier.height(6.dp))
                val done = activeJob.progressDone ?: 0
                val total = activeJob.progressTotal ?: 0
                val stageText = activeJob.stageDetail?.takeIf { it.isNotBlank() }
                    ?: activeJob.stage?.replaceFirstChar { it.uppercase() }
                    ?: activeJob.resolvedStatus.replaceFirstChar { it.uppercase() }
                Text(
                    text = if (total > 0) "$stageText ($done / $total)" else stageText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(3.dp))
                if (total > 0) {
                    LinearProgressIndicator(
                        progress = { (done.toFloat() / total.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                    )
                }
            }

            if (!item.summaryPreview.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = item.summaryPreview.replace(Regex("[#*_`]"), "").replace(Regex("\\s+"), " ").trim(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            val hasMetaChips = recordingStatusPill(item.status) != null ||
                item.isArchived ||
                item.audioDeleted ||
                !item.folderName.isNullOrBlank() ||
                item.tags.isNotEmpty() ||
                item.attachmentCount > 0
            if (hasMetaChips) {
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    recordingStatusPill(item.status)?.let { (label, tone) ->
                        StatusPill(text = label, tone = tone)
                    }
                    if (item.isArchived) {
                        StatusPill(text = "Archived", tone = StatusTone.NEUTRAL, icon = Icons.Outlined.Archive)
                    }
                    if (item.audioDeleted) {
                        StatusPill(text = "Audio deleted", tone = StatusTone.NEUTRAL, icon = Icons.AutoMirrored.Outlined.VolumeOff)
                    }
                    if (!item.folderName.isNullOrBlank()) {
                        val fColor = SpeakrColors.parseHex(item.folderColor, SpeakrColors.FOLDER_FALLBACK)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .padding(horizontal = 8.dp, vertical = 2.5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(fColor))
                            Text(
                                text = item.folderName,
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    item.tags.take(3).forEach { tag ->
                        TagPill(name = tag.name, hexColor = tag.color)
                    }
                    if (item.tags.size > 3) {
                        StatusPill(text = "+${item.tags.size - 3}", tone = StatusTone.NEUTRAL)
                    }
                    if (item.attachmentCount > 0) {
                        Spacer(Modifier.weight(1f, fill = false))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(
                                Icons.Outlined.AttachFile,
                                contentDescription = "Attachments",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "${item.attachmentCount}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

fun recordingStatusPill(status: String): Pair<String, StatusTone>? = when (status.lowercase()) {
    "processing", "transcribing" -> "Transcribing" to StatusTone.PROCESSING
    "summarizing" -> "Summarizing" to StatusTone.PROCESSING
    "pending", "queued" -> "Queued" to StatusTone.PENDING
    "failed", "error" -> "Failed" to StatusTone.DANGER
    else -> null
}

fun formatShortDate(iso: String?): String {
    if (iso.isNullOrBlank()) return ""
    // Clean YYYY-MM-DD display from ISO timestamp without throwing on varied formats
    val datePart = iso.substringBefore("T").substringBefore(" ")
    return if (datePart.length == 10 && datePart[4] == '-') datePart else iso.take(16)
}

package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.AudioRipperEncoder
import com.example.engine.CapacityCalculator
import com.example.i18n.LocalAppStrings
import com.example.model.AudioPreviewState
import com.example.model.AudioRipFormat
import com.example.model.ExplorerTaskProgress
import com.example.model.ImageChecksumResult
import com.example.model.ImageInspectionResult
import com.example.model.InspectedAudioTrack
import com.example.model.InspectedDiscEntry
import com.example.engine.ExplorerEntryInspection
import com.example.ui.components.DiscDetailsDashboardCard
import com.example.ui.components.ExplorerFileInspectorDialog
import com.example.ui.components.ExplorerSortMode
import com.example.ui.components.ExplorerStorageBreakdownCard
import com.example.ui.components.ExplorerTypeFilter
import com.example.ui.components.matchesExplorerTypeFilter
import com.example.ui.theme.ApplyWindowBackdropBlur
import com.example.ui.theme.LaserError
import com.example.ui.theme.LaserSuccess
import com.example.ui.theme.LaserWarning
import com.example.ui.theme.LocalContentBarPadding
import java.util.Locale

@Composable
fun IsoExplorerScreen(
    inspected: ImageInspectionResult?,
    isInspecting: Boolean,
    statusMessage: String?,
    extractionMessage: String?,
    taskProgress: ExplorerTaskProgress? = null,
    audioPreviewState: AudioPreviewState? = null,
    inspectedEntry: InspectedDiscEntry? = null,
    inspectedEntryPreview: ExplorerEntryInspection? = null,
    isLoadingEntryPreview: Boolean = false,
    isHashingEntryPreview: Boolean = false,
    entryPreviewError: String? = null,
    onOpenIsoClick: () -> Unit,
    onOpenCueSheetClick: () -> Unit = {},
    onClearImageClick: () -> Unit = {},
    onLocateAudioBinClick: () -> Unit = {},
    onLocateTrackBinClick: (Int, String) -> Unit = { _, _ -> },
    onLocateMultipleBinsClick: () -> Unit = {},
    onAutoMatchBinFolderClick: () -> Unit = {},
    onToggleAudioPreviewClick: (InspectedAudioTrack) -> Unit = {},
    onStopAudioPreviewClick: () -> Unit = {},
    onRipAudioTrackClick: (InspectedAudioTrack, AudioRipFormat) -> Unit = { _, _ -> },
    onRipTracksClick: (AudioRipFormat, Boolean, Boolean, Set<Int>?) -> Unit = { _, _, _, _ -> },
    onExtractAllClick: () -> Unit,
    onExtractFolderClick: (String) -> Unit,
    onExtractSelectedClick: (Set<String>) -> Unit = {},
    onExtractZipClick: (String?, Set<String>?) -> Unit = { _, _ -> },
    onExtractFileClick: (InspectedDiscEntry) -> Unit,
    onPreviewFileClick: (InspectedDiscEntry) -> Unit = {},
    onComputeEntryHashesClick: (InspectedDiscEntry) -> Unit = {},
    onDismissEntryPreview: () -> Unit = {},
    onEditInWorkspaceClick: () -> Unit,
    onInspectPropertiesClick: () -> Unit,
    onCancelTask: () -> Unit = {},
    onDismissExtraction: () -> Unit
) {
    val strings = LocalAppStrings.current
    val barPadding = LocalContentBarPadding.current
    var currentPath by remember(inspected?.uriString, inspected?.filename) { mutableStateOf("") }
    var searchQuery by remember(inspected?.uriString, inspected?.filename) { mutableStateOf("") }
    var sortMode by remember(inspected?.uriString, inspected?.filename) { mutableStateOf(ExplorerSortMode.NAME) }
    var typeFilter by remember(inspected?.uriString, inspected?.filename) { mutableStateOf(ExplorerTypeFilter.ALL) }
    var selectedRipFormat by remember { mutableStateOf(AudioRipFormat.WAV) }
    var includeM3uPlaylist by remember { mutableStateOf(true) }
    var compressAsZip by remember { mutableStateOf(true) }
    var trackSelectionMode by remember(inspected?.uriString, inspected?.filename) { mutableStateOf(false) }
    var selectedTrackNumbers by remember(inspected?.uriString, inspected?.filename) { mutableStateOf<Set<Int>>(emptySet()) }
    var entrySelectionMode by remember(inspected?.uriString, inspected?.filename) { mutableStateOf(false) }
    var selectedEntryPaths by remember(inspected?.uriString, inspected?.filename) { mutableStateOf<Set<String>>(emptySet()) }
    var showCueSheetDialog by remember(inspected?.uriString, inspected?.filename) { mutableStateOf(false) }
    var expandedBinFileIndices by remember(inspected?.uriString, inspected?.filename, inspected?.cueSheetSource) {
        mutableStateOf<Set<Int>>(emptySet())
    }
    var isMultiBinGroupExpanded by remember(inspected?.uriString, inspected?.filename, inspected?.cueSheetSource) {
        mutableStateOf(false)
    }
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    val clearExplorerAndResetLocalState = {
        currentPath = ""
        searchQuery = ""
        sortMode = ExplorerSortMode.NAME
        typeFilter = ExplorerTypeFilter.ALL
        trackSelectionMode = false
        selectedTrackNumbers = emptySet()
        entrySelectionMode = false
        selectedEntryPaths = emptySet()
        expandedBinFileIndices = emptySet()
        isMultiBinGroupExpanded = false
        showCueSheetDialog = false
        onDismissEntryPreview()
        onClearImageClick()
    }

    BackHandler(enabled = searchQuery.isNotBlank() || currentPath.isNotEmpty() || entrySelectionMode || trackSelectionMode) {
        when {
            searchQuery.isNotBlank() -> searchQuery = ""
            currentPath.isNotEmpty() -> currentPath = currentPath.substringBeforeLast('/', "")
            entrySelectionMode -> entrySelectionMode = false
            trackSelectionMode -> trackSelectionMode = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = barPadding.calculateTopPadding() + 16.dp
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isWide = maxWidth >= 600.dp
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.explorerTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = inspected?.filename ?: strings.explorerSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (inspected != null || statusMessage != null) {
                            OutlinedButton(
                                onClick = clearExplorerAndResetLocalState,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("explorer_clear_button")
                            ) {
                                Icon(Icons.Filled.Clear, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.clearButton, maxLines = 1, softWrap = false)
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenCueSheetClick,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("explorer_open_cue_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.openCue, maxLines = 1, softWrap = false)
                        }
                        Button(
                            onClick = onOpenIsoClick,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("explorer_open_iso_button")
                        ) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.openImage, maxLines = 1, softWrap = false)
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = strings.explorerTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = inspected?.filename ?: strings.explorerSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (inspected != null || statusMessage != null) {
                            OutlinedButton(
                                onClick = clearExplorerAndResetLocalState,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("explorer_clear_button")
                            ) {
                                Icon(Icons.Filled.Clear, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.clearButton, maxLines = 1, softWrap = false)
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenCueSheetClick,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("explorer_open_cue_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.openCue, maxLines = 1, softWrap = false)
                        }
                        Button(
                            onClick = onOpenIsoClick,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("explorer_open_iso_button")
                        ) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.openImage, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        // Pre-index folder hierarchy and sorted list ONCE per inspected image so folder navigation is O(1) and lag-free
        val indexedEntries = remember(inspected?.uriString, inspected?.filename, inspected?.entries?.size) {
            val entries = inspected?.entries.orEmpty()
            val byParent = HashMap<String, MutableList<InspectedDiscEntry>>()
            val comparator = compareByDescending<InspectedDiscEntry> { it.isDirectory }
                .thenBy { it.name.lowercase() }
            for (entry in entries) {
                val parent = entry.path.substringBeforeLast('/', "")
                byParent.getOrPut(parent) { ArrayList() }.add(entry)
            }
            for (list in byParent.values) {
                list.sortWith(comparator)
            }
            val allSorted = entries.sortedWith(comparator)
            byParent to allSorted
        }

        var debouncedSearchQuery by remember(inspected?.uriString, inspected?.filename) { mutableStateOf("") }
        LaunchedEffect(searchQuery, inspected?.entries?.size) {
            if (searchQuery.isBlank() || (inspected?.entries?.size ?: 0) <= 500) {
                debouncedSearchQuery = searchQuery
            } else {
                kotlinx.coroutines.delay(100L)
                debouncedSearchQuery = searchQuery
            }
        }

        val visibleEntries = remember(
            indexedEntries,
            currentPath,
            debouncedSearchQuery,
            sortMode,
            typeFilter,
            inspected == null
        ) {
            if (inspected == null) emptyList()
            else {
                val baseList = if (debouncedSearchQuery.isNotBlank()) {
                    val q = debouncedSearchQuery.trim()
                    indexedEntries.second.filter { it.name.contains(q, ignoreCase = true) }
                } else {
                    indexedEntries.first[currentPath].orEmpty()
                }
                val filtered = if (typeFilter == ExplorerTypeFilter.ALL) {
                    baseList
                } else {
                    baseList.filter { matchesExplorerTypeFilter(it, typeFilter) }
                }
                when (sortMode) {
                    ExplorerSortMode.NAME -> filtered
                    ExplorerSortMode.SIZE_DESC -> filtered.sortedWith(
                        compareByDescending<InspectedDiscEntry> { it.isDirectory }
                            .thenByDescending { it.sizeBytes }
                            .thenBy { it.name.lowercase(Locale.US) }
                    )
                    ExplorerSortMode.SIZE_ASC -> filtered.sortedWith(
                        compareByDescending<InspectedDiscEntry> { it.isDirectory }
                            .thenBy { it.sizeBytes }
                            .thenBy { it.name.lowercase(Locale.US) }
                    )
                    ExplorerSortMode.LBA -> filtered.sortedWith(
                        compareBy<InspectedDiscEntry> { it.extentLba }
                            .thenBy { it.name.lowercase(Locale.US) }
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = barPadding.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isInspecting) {
                item(key = "inspecting_bar") {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            if (taskProgress != null) {
                item(key = "explorer_task_progress_card") {
                    val containerColor = when {
                        taskProgress.isCompleted -> LaserSuccess.copy(alpha = 0.14f)
                        taskProgress.isError -> LaserError.copy(alpha = 0.14f)
                        taskProgress.isRunning -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.secondaryContainer
                    }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("explorer_task_progress_card"),
                        colors = CardDefaults.cardColors(containerColor = containerColor)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = taskProgress.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(
                                        text = "${taskProgress.percent}%",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                            .testTag("explorer_task_percent_text")
                                    )
                                }
                            }
                            LinearProgressIndicator(
                                progress = { taskProgress.fraction },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = taskProgress.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (taskProgress.totalItems > 0 || taskProgress.totalBytes > 0L) {
                                        val statsParts = buildList {
                                            if (taskProgress.totalItems > 0) {
                                                add("${taskProgress.completedItems}/${taskProgress.totalItems} item(s)")
                                            }
                                            if (taskProgress.totalBytes > 0L) {
                                                add(
                                                    "${CapacityCalculator.formatBytes(taskProgress.bytesProcessed)} / " +
                                                        CapacityCalculator.formatBytes(taskProgress.totalBytes)
                                                )
                                            }
                                        }
                                        Text(
                                            text = statsParts.joinToString(" • "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (taskProgress.isRunning) {
                                    OutlinedButton(
                                        onClick = onCancelTask,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("explorer_task_cancel_button")
                                    ) {
                                        Text("Cancel")
                                    }
                                } else {
                                    TextButton(
                                        onClick = onDismissExtraction,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("explorer_task_dismiss_button")
                                    ) {
                                        Text("Dismiss")
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                extractionMessage?.let { msg ->
                    item(key = "extraction_message") {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(msg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                TextButton(onClick = onDismissExtraction) { Text("Dismiss") }
                            }
                        }
                    }
                }
            }

            if (inspected == null) {
                item(key = "empty_explorer_card") {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 180.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DiscFull,
                                contentDescription = "No image opened",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(strings.noImageLoaded, style = MaterialTheme.typography.titleMedium)
                            Text(
                                strings.noImageDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            statusMessage?.let {
                                Spacer(Modifier.height(8.dp))
                                Text(it, style = MaterialTheme.typography.bodySmall, color = LaserError)
                            }
                        }
                    }
                }
            } else {
                item(key = "image_summary_card") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(inspected.volumeLabel, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${inspected.filesystemSummary} • ${inspected.fileCount} files, ${inspected.directoryCount} folders",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Icon(
                                    imageVector = if (inspected.integrity.isValid) Icons.Filled.Verified else Icons.Filled.Warning,
                                    contentDescription = inspected.integrity.summary,
                                    tint = if (inspected.integrity.isValid) LaserSuccess else LaserWarning
                                )
                            }
                            val groupedBinFiles = remember(inspected.cueFileTracks) {
                                inspected.cueFileTracks.groupBy { it.fileIndex }
                            }
                            val isMultiBinCue = groupedBinFiles.size > 1
                            val readyAudioTracks = inspected.audioTracks.filter { it.binUriString.isNotBlank() && it.sectorCount > 0L }
                            val hasReadyDataEntries = inspected.entries.isNotEmpty() && inspected.uriString.isNotBlank()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (inspected.isAudioCd) {
                                    if (readyAudioTracks.isEmpty()) {
                                        Button(
                                            onClick = {
                                                if (isMultiBinCue) onLocateMultipleBinsClick()
                                                else onLocateAudioBinClick()
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("locate_audio_bin_button")
                                        ) {
                                            Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (isMultiBinCue) "Locate .BINs" else "Locate .BIN", maxLines = 1, softWrap = false)
                                        }
                                    } else {
                                        if (selectedTrackNumbers.isNotEmpty()) {
                                            Button(
                                                onClick = {
                                                    onRipTracksClick(
                                                        selectedRipFormat,
                                                        includeM3uPlaylist,
                                                        compressAsZip,
                                                        selectedTrackNumbers
                                                    )
                                                },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("rip_selected_tracks_button")
                                            ) {
                                                Icon(Icons.Filled.FolderZip, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    "Rip Selected (${selectedTrackNumbers.size})${if (compressAsZip) " .ZIP" else ""}"
                                                )
                                            }
                                        }
                                        Button(
                                            onClick = {
                                                onRipTracksClick(
                                                    selectedRipFormat,
                                                    includeM3uPlaylist,
                                                    compressAsZip,
                                                    null
                                                )
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("rip_all_tracks_button")
                                        ) {
                                            Icon(Icons.Filled.LibraryMusic, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                "Rip All (${readyAudioTracks.size})${if (compressAsZip) " .ZIP" else ""}"
                                            )
                                        }
                                    }
                                    if (hasReadyDataEntries) {
                                        FilledTonalButton(
                                            onClick = onExtractAllClick,
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("extract_all_button")
                                        ) {
                                            Icon(Icons.Filled.Unarchive, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Extract Data")
                                        }
                                        FilledTonalButton(
                                            onClick = { onExtractZipClick(null, null) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("extract_all_zip_button")
                                        ) {
                                            Icon(Icons.Filled.FolderZip, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("ZIP Data")
                                        }
                                        FilledTonalButton(
                                            onClick = { entrySelectionMode = !entrySelectionMode },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("explorer_select_mode_button")
                                        ) {
                                            Icon(Icons.Filled.Checklist, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (entrySelectionMode) strings.doneSelect else strings.selectButton)
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            if (isMultiBinCue) onLocateMultipleBinsClick()
                                            else onLocateAudioBinClick()
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("attach_cue_or_bin_button")
                                    ) {
                                        Text(
                                            text = when {
                                                isMultiBinCue -> "Select .BINs"
                                                inspected.uriString.isBlank() -> "Select .BIN"
                                                else -> "Switch .BIN"
                                            },
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                } else {
                                    Button(
                                        onClick = onExtractAllClick,
                                        modifier = Modifier.testTag("extract_all_button")
                                    ) {
                                        Icon(Icons.Filled.Unarchive, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(strings.extractAll)
                                    }
                                    FilledTonalButton(
                                        onClick = { onExtractZipClick(null, null) },
                                        modifier = Modifier.testTag("extract_all_zip_button")
                                    ) {
                                        Icon(Icons.Filled.FolderZip, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(strings.extractZip)
                                    }
                                    FilledTonalButton(
                                        onClick = { entrySelectionMode = !entrySelectionMode },
                                        modifier = Modifier.testTag("explorer_select_mode_button")
                                    ) {
                                        Icon(Icons.Filled.Checklist, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (entrySelectionMode) strings.doneSelect else strings.selectButton)
                                    }
                                    FilledTonalButton(
                                        onClick = onEditInWorkspaceClick,
                                        modifier = Modifier.testTag("edit_iso_in_workspace_button")
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(strings.editInAuthor)
                                    }
                                    if (currentPath.isNotEmpty()) {
                                        FilledTonalButton(onClick = { onExtractFolderClick(currentPath) }) {
                                            Text("Extract Folder")
                                        }
                                        OutlinedButton(onClick = { onExtractZipClick(currentPath, null) }) {
                                            Text("ZIP Folder")
                                        }
                                    }
                                }
                                if (!inspected.cueSheetSource.isNullOrBlank()) {
                                    OutlinedButton(
                                        onClick = { showCueSheetDialog = true },
                                        modifier = Modifier.testTag("view_cue_sheet_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(strings.viewCue)
                                    }
                                }
                                OutlinedButton(
                                    onClick = onInspectPropertiesClick,
                                    modifier = Modifier.testTag("view_properties_button")
                                ) {
                                    Text(strings.sectionDiscDetails)
                                }
                                OutlinedButton(
                                    onClick = clearExplorerAndResetLocalState,
                                    modifier = Modifier.testTag("explorer_clear_disc_button")
                                ) {
                                    Icon(Icons.Filled.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.clearDiscButton)
                                }
                            }
                        }
                    }
                }

                if (inspected.hasCopyProtection) {
                    item(key = "explorer_copy_protection_card", contentType = "protection_banner") {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("explorer_copy_protection_card"),
                            colors = CardDefaults.cardColors(containerColor = LaserWarning.copy(alpha = 0.16f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Security,
                                            contentDescription = strings.copyProtectionDetected,
                                            tint = LaserWarning,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = strings.copyProtectionDetected,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Surface(
                                        color = LaserWarning.copy(alpha = 0.25f),
                                        shape = MaterialTheme.shapes.small
                                    ) {
                                        Text(
                                            text = inspected.copyProtectionScheme ?: "Protected Disc",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                                .testTag("explorer_copy_protection_scheme")
                                        )
                                    }
                                }
                                Text(
                                    text = inspected.copyProtectionDetails
                                        ?: "Anti-copying structure or license protection detected on this optical disc image.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "Note: Plain .ISO files only store standard 2048-byte user sectors and cannot preserve physical/subchannel protection rings.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (inspected.cueFileTracks.isNotEmpty()) {
                    item(key = "cue_track_bin_mapping_card") {
                        val groupedBinFiles = remember(inspected.cueFileTracks) {
                            inspected.cueFileTracks.groupBy { it.fileIndex }.toSortedMap()
                        }
                        val isMultiBinCue = groupedBinFiles.size > 1
                        val hasDataTrack = inspected.cueFileTracks.any { !it.isAudio }
                        val hasAudioTrack = inspected.cueFileTracks.any { it.isAudio }
                        val isMixedCue = hasDataTrack && hasAudioTrack
                        val totalBinFiles = groupedBinFiles.size
                        val linkedBinFiles = groupedBinFiles.values.count { tracks -> tracks.any { it.isAttached } }
                        val totalFileTracks = inspected.cueFileTracks.size
                        val totalDataCount = inspected.cueFileTracks.count { !it.isAudio }
                        val totalAudioCount = inspected.cueFileTracks.count { it.isAudio }
                        val groupBinaryName = remember(inspected.filename, groupedBinFiles) {
                            deriveGroupBinaryDiscName(
                                cueFilename = inspected.filename,
                                binFilenames = groupedBinFiles.values.mapNotNull { it.firstOrNull()?.binFilename }
                            )
                        }
                        val totalLinkedBytes = remember(groupedBinFiles) {
                            groupedBinFiles.values.sumOf { tracks ->
                                val rep = tracks.firstOrNull()
                                if (rep != null && tracks.any { it.isAttached }) rep.fileByteSize else 0L
                            }
                        }

                        val headerTitle = when {
                            isMultiBinCue && isMixedCue -> "Multi-BIN Mixed Disc ($totalBinFiles .BIN files)"
                            isMultiBinCue -> "Multi-BIN Audio CD ($totalBinFiles .BIN files)"
                            isMixedCue -> "Binary Disc (Mixed CD • 1 .BIN file)"
                            else -> "Audio CD Binary Disc (1 .BIN • $totalFileTracks Tracks)"
                        }
                        val headerSubtitle = when {
                            isMultiBinCue -> "$linkedBinFiles/$totalBinFiles .BIN files linked • Tap 'v' to view all $totalBinFiles files"
                            linkedBinFiles == totalBinFiles -> "1 .BIN linked ($totalFileTracks track(s)) • Tap 'v' to view tracks inside binary"
                            else -> "1 .BIN file required ($totalFileTracks track(s)) • Locate/Select BIN or tap 'v'"
                        }

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cue_track_bin_mapping_card"),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = headerTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = headerSubtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (linkedBinFiles == totalBinFiles) LaserSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        color = if (linkedBinFiles == totalBinFiles) LaserSuccess.copy(alpha = 0.16f)
                                        else MaterialTheme.colorScheme.primaryContainer,
                                        shape = MaterialTheme.shapes.small
                                    ) {
                                        Text(
                                            text = "$linkedBinFiles/$totalBinFiles",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (isMultiBinCue) {
                                        Button(
                                            onClick = onLocateMultipleBinsClick,
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("locate_multiple_bins_button")
                                        ) {
                                            Icon(Icons.Filled.LibraryAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Locate BIN (Multi)", maxLines = 1, softWrap = false)
                                        }
                                    }
                                    FilledTonalButton(
                                        onClick = onAutoMatchBinFolderClick,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("auto_match_bin_folder_button")
                                    ) {
                                        Icon(Icons.Filled.DriveFolderUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Auto-Match Folder", maxLines = 1, softWrap = false)
                                    }
                                }

                                if (isMultiBinCue) {
                                    val allGroupLinked = linkedBinFiles == totalBinFiles
                                    Surface(
                                        color = if (allGroupLinked) {
                                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHighest
                                        },
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("multi_bin_group_card")
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { isMultiBinGroupExpanded = !isMultiBinGroupExpanded }
                                                    .testTag("multi_bin_group_header"),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "Name Binary Disc",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    Text(
                                                        text = "$groupBinaryName ($totalBinFiles files)",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    val groupSummary = buildList {
                                                        if (totalDataCount > 0) add("$totalDataCount Data")
                                                        if (totalAudioCount > 0) add("$totalAudioCount Music Track(s)")
                                                        if (totalLinkedBytes > 0L) add(CapacityCalculator.formatBytes(totalLinkedBytes))
                                                    }.joinToString(" • ")
                                                    if (groupSummary.isNotBlank()) {
                                                        Text(
                                                            text = groupSummary,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Surface(
                                                        color = if (allGroupLinked) LaserSuccess.copy(alpha = 0.18f)
                                                        else LaserWarning.copy(alpha = 0.18f),
                                                        shape = MaterialTheme.shapes.small
                                                    ) {
                                                        Text(
                                                            text = if (allGroupLinked) "Linked" else "Unlinked",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = if (allGroupLinked) LaserSuccess else LaserWarning,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = { isMultiBinGroupExpanded = !isMultiBinGroupExpanded },
                                                        modifier = Modifier
                                                            .size(48.dp)
                                                            .testTag("expand_multi_bin_group")
                                                    ) {
                                                        Icon(
                                                            imageVector = if (isMultiBinGroupExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                                            contentDescription = if (isMultiBinGroupExpanded) "Collapse binary files" else "Expand binary files"
                                                        )
                                                    }
                                                }
                                            }

                                            AnimatedVisibility(
                                                visible = isMultiBinGroupExpanded
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(top = 2.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    groupedBinFiles.forEach { (fileIdx, fileTracks) ->
                                                        val representative = fileTracks.first()
                                                        val isBinLinked = fileTracks.any { it.isAttached }
                                                        val binDataCount = fileTracks.count { !it.isAudio }
                                                        val binAudioCount = fileTracks.count { it.isAudio }
                                                        val singleTitledTrack = fileTracks.singleOrNull()?.title?.takeIf { it.isNotBlank() }

                                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                                                        Column(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(start = 4.dp),
                                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Column(modifier = Modifier.weight(1f)) {
                                                                    Text(
                                                                        text = representative.binFilename,
                                                                        style = MaterialTheme.typography.bodySmall,
                                                                        fontWeight = FontWeight.SemiBold,
                                                                        maxLines = 2,
                                                                        overflow = TextOverflow.Ellipsis
                                                                    )
                                                                    val itemSummary = buildList {
                                                                        if (singleTitledTrack != null) {
                                                                            add("Track %02d • %s".format(representative.trackNumber, singleTitledTrack))
                                                                        } else {
                                                                            if (binDataCount > 0) add("Track %02d • Data (%s)".format(representative.trackNumber, representative.trackMode))
                                                                            if (binAudioCount > 0) add("Track %02d • Music Track(s)".format(representative.trackNumber))
                                                                        }
                                                                        if (representative.sectorCount > 0L) {
                                                                            add(representative.durationMsf)
                                                                        }
                                                                        if (isBinLinked && representative.fileByteSize > 0L) {
                                                                            add(CapacityCalculator.formatBytes(representative.fileByteSize))
                                                                        }
                                                                    }.joinToString(" • ")
                                                                    if (itemSummary.isNotBlank()) {
                                                                        Text(
                                                                            text = itemSummary,
                                                                            style = MaterialTheme.typography.labelSmall,
                                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                            maxLines = 1,
                                                                            overflow = TextOverflow.Ellipsis
                                                                        )
                                                                    }
                                                                }
                                                                Surface(
                                                                    color = if (isBinLinked) LaserSuccess.copy(alpha = 0.18f)
                                                                    else LaserWarning.copy(alpha = 0.18f),
                                                                    shape = MaterialTheme.shapes.small
                                                                ) {
                                                                    Text(
                                                                        text = if (isBinLinked) "Linked" else "Unlinked",
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        fontWeight = FontWeight.SemiBold,
                                                                        color = if (isBinLinked) LaserSuccess else LaserWarning,
                                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                                    )
                                                                }
                                                            }
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                            ) {
                                                                OutlinedButton(
                                                                    onClick = {
                                                                        onLocateTrackBinClick(fileIdx, representative.binFilename)
                                                                    },
                                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                                                    modifier = Modifier
                                                                        .weight(1f)
                                                                        .heightIn(min = 48.dp)
                                                                        .testTag("locate_track_bin_${representative.trackNumber}")
                                                                ) {
                                                                    Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                                                    Spacer(Modifier.width(4.dp))
                                                                    Text("Locate BIN", maxLines = 1, softWrap = false)
                                                                }
                                                                FilledTonalButton(
                                                                    onClick = {
                                                                        onLocateTrackBinClick(fileIdx, representative.binFilename)
                                                                    },
                                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                                                    modifier = Modifier
                                                                        .weight(1f)
                                                                        .heightIn(min = 48.dp)
                                                                        .testTag("select_track_bin_${representative.trackNumber}")
                                                                ) {
                                                                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                                                    Spacer(Modifier.width(4.dp))
                                                                    Text("Select BIN", maxLines = 1, softWrap = false)
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    groupedBinFiles.forEach { (fileIdx, fileTracks) ->
                                        val representative = fileTracks.first()
                                        val isBinLinked = fileTracks.any { it.isAttached }
                                        val isExpanded = fileIdx in expandedBinFileIndices
                                        val binDataCount = fileTracks.count { !it.isAudio }
                                        val binAudioCount = fileTracks.count { it.isAudio }
                                        val singleTitledTrack = fileTracks.singleOrNull()?.title?.takeIf { it.isNotBlank() }

                                        Surface(
                                            color = if (isBinLinked) {
                                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHighest
                                            },
                                            shape = MaterialTheme.shapes.small
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            expandedBinFileIndices = if (isExpanded) {
                                                                expandedBinFileIndices - fileIdx
                                                            } else {
                                                                expandedBinFileIndices + fileIdx
                                                            }
                                                        },
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = "Name Binary Disc",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.primary
                                                        )
                                                        Text(
                                                            text = "${representative.binFilename} (${fileTracks.size} tracks)",
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        val insideSummary = buildList {
                                                            if (singleTitledTrack != null) {
                                                                add("Track %02d • %s".format(representative.trackNumber, singleTitledTrack))
                                                            } else {
                                                                if (binDataCount > 0) add("$binDataCount Data")
                                                                if (binAudioCount > 0) add("$binAudioCount Music Track(s)")
                                                            }
                                                            if (isBinLinked && representative.fileByteSize > 0L) {
                                                                add(CapacityCalculator.formatBytes(representative.fileByteSize))
                                                            }
                                                        }.joinToString(" • ")
                                                        if (insideSummary.isNotBlank()) {
                                                            Text(
                                                                text = insideSummary,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Surface(
                                                            color = if (isBinLinked) LaserSuccess.copy(alpha = 0.18f)
                                                            else LaserWarning.copy(alpha = 0.18f),
                                                            shape = MaterialTheme.shapes.small
                                                        ) {
                                                            Text(
                                                                text = if (isBinLinked) "Linked" else "Unlinked",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = if (isBinLinked) LaserSuccess else LaserWarning,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                        IconButton(
                                                            onClick = {
                                                                expandedBinFileIndices = if (isExpanded) {
                                                                    expandedBinFileIndices - fileIdx
                                                                } else {
                                                                    expandedBinFileIndices + fileIdx
                                                                }
                                                            },
                                                            modifier = Modifier
                                                                .size(48.dp)
                                                                .testTag("expand_binary_disc_${fileIdx}")
                                                        ) {
                                                            Icon(
                                                                imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                                                contentDescription = if (isExpanded) "Hide binary tracks" else "View binary tracks"
                                                            )
                                                        }
                                                    }
                                                }

                                                AnimatedVisibility(
                                                    visible = isExpanded
                                                ) {
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(start = 6.dp),
                                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                                        fileTracks.forEach { fileTrack ->
                                                            val matchingAudioTitle = fileTrack.title.takeIf { it.isNotBlank() }
                                                                ?: inspected.audioTracks.firstOrNull { it.trackNumber == fileTrack.trackNumber }
                                                                    ?.title?.takeIf { it.isNotBlank() }
                                                            val trackHeader = if (!fileTrack.isAudio) {
                                                                "Track %02d • DATA (%s)".format(fileTrack.trackNumber, fileTrack.trackMode)
                                                            } else if (!matchingAudioTitle.isNullOrBlank()) {
                                                                "Track %02d • %s".format(fileTrack.trackNumber, matchingAudioTitle)
                                                            } else {
                                                                "Track %02d • Music Track (AUDIO)".format(fileTrack.trackNumber)
                                                            }
                                                            Row(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .padding(vertical = 2.dp),
                                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Column(modifier = Modifier.weight(1f)) {
                                                                    Text(
                                                                        text = trackHeader,
                                                                        style = MaterialTheme.typography.bodySmall,
                                                                        fontWeight = FontWeight.Medium,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis
                                                                    )
                                                                    val detail = buildList {
                                                                        add("Start LBA ${fileTrack.startSectorInFile}")
                                                                        if (fileTrack.sectorCount > 0L) {
                                                                            add("${fileTrack.sectorCount} sectors")
                                                                            add(fileTrack.durationMsf)
                                                                        }
                                                                    }.joinToString(" • ")
                                                                    Text(
                                                                        text = detail,
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }

                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    OutlinedButton(
                                                        onClick = {
                                                            onLocateTrackBinClick(representative.fileIndex, representative.binFilename)
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .heightIn(min = 48.dp)
                                                            .testTag("locate_track_bin_${representative.trackNumber}")
                                                    ) {
                                                        Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Locate BIN", maxLines = 1, softWrap = false)
                                                    }
                                                    FilledTonalButton(
                                                        onClick = {
                                                            onLocateTrackBinClick(representative.fileIndex, representative.binFilename)
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .heightIn(min = 48.dp)
                                                            .testTag("select_track_bin_${representative.trackNumber}")
                                                    ) {
                                                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Select BIN", maxLines = 1, softWrap = false)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (inspected.isAudioCd) {
                    item(key = "audio_ripper_format_card") {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = strings.audioCdRipperTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AudioRipFormat.entries.forEach { fmt ->
                                        FilterChip(
                                            selected = selectedRipFormat == fmt,
                                            onClick = { selectedRipFormat = fmt },
                                            label = { Text(fmt.label) },
                                            modifier = Modifier.testTag("rip_format_${fmt.name.lowercase()}")
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Compress output as .zip archive",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Text(
                                            text = "Packages Rip All / Rip Selected into a single .zip file",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                        )
                                    }
                                    Switch(
                                        checked = compressAsZip,
                                        onCheckedChange = { compressAsZip = it },
                                        modifier = Modifier.testTag("rip_compress_zip_switch")
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Generate .m3u playlist on Rip All / Selected",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Switch(
                                        checked = includeM3uPlaylist,
                                        onCheckedChange = { includeM3uPlaylist = it },
                                        modifier = Modifier.testTag("rip_include_m3u_switch")
                                    )
                                }
                                if (inspected.audioTracks.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        FilterChip(
                                            selected = trackSelectionMode,
                                            onClick = { trackSelectionMode = !trackSelectionMode },
                                            leadingIcon = {
                                                Icon(Icons.Filled.Checklist, contentDescription = null, modifier = Modifier.size(16.dp))
                                            },
                                            label = { Text(if (trackSelectionMode) "Checklist On" else "Select Tracks") },
                                            modifier = Modifier.testTag("rip_select_tracks_chip")
                                        )
                                        if (trackSelectionMode || selectedTrackNumbers.isNotEmpty()) {
                                            TextButton(
                                                onClick = {
                                                    selectedTrackNumbers = inspected.audioTracks.map { it.trackNumber }.toSet()
                                                },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("rip_select_all_tracks_button")
                                            ) {
                                                Text("Select All")
                                            }
                                            TextButton(
                                                onClick = { selectedTrackNumbers = emptySet() },
                                                enabled = selectedTrackNumbers.isNotEmpty(),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("rip_clear_selected_tracks_button")
                                            ) {
                                                Text("Clear (${selectedTrackNumbers.size})")
                                            }
                                        }
                                        val readyTrackCount = inspected.audioTracks.count { it.binUriString.isNotBlank() && it.sectorCount > 0L }
                                        val readySelectedCount = inspected.audioTracks.count {
                                            it.trackNumber in selectedTrackNumbers && it.binUriString.isNotBlank() && it.sectorCount > 0L
                                        }
                                        if (selectedTrackNumbers.isNotEmpty()) {
                                            Button(
                                                onClick = {
                                                    onRipTracksClick(
                                                        selectedRipFormat,
                                                        includeM3uPlaylist,
                                                        compressAsZip,
                                                        selectedTrackNumbers
                                                    )
                                                },
                                                enabled = readySelectedCount > 0,
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("rip_card_selected_button")
                                            ) {
                                                Icon(Icons.Filled.FolderZip, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Rip Selected ($readySelectedCount)${if (compressAsZip) " .ZIP" else ""}")
                                            }
                                        }
                                        FilledTonalButton(
                                            onClick = {
                                                onRipTracksClick(
                                                    selectedRipFormat,
                                                    includeM3uPlaylist,
                                                    compressAsZip,
                                                    null
                                                )
                                            },
                                            enabled = readyTrackCount > 0,
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("rip_card_all_button")
                                        ) {
                                            Text("Rip All ($readyTrackCount)${if (compressAsZip) " .ZIP" else ""}")
                                        }
                                    }
                                }
                                if (inspected.publisherId.isNotBlank()) {
                                    Text(
                                        text = "Performer: ${inspected.publisherId}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }

                    audioPreviewState?.let { preview ->
                        item(key = "audio_preview_player_card") {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.GraphicEq,
                                            contentDescription = "Previewing audio",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Previewing Track %02d • %s".format(preview.trackNumber, preview.trackTitle),
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${preview.currentMsf} / ${preview.totalMsf} • 16-bit 44.1 kHz Stereo PCM",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                        FilledTonalButton(
                                            onClick = onStopAudioPreviewClick,
                                            modifier = Modifier.heightIn(min = 48.dp).testTag("stop_audio_preview_button")
                                        ) {
                                            Icon(Icons.Filled.Stop, contentDescription = "Stop preview", modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Stop")
                                        }
                                    }
                                    LinearProgressIndicator(
                                        progress = { preview.progress },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }

                    items(
                        items = inspected.audioTracks,
                        key = { "audio_track_${it.trackNumber}_${it.startSector}" },
                        contentType = { "audio_track" }
                    ) { track ->
                        val isTrackPlaying = audioPreviewState?.trackNumber == track.trackNumber && audioPreviewState.isPlaying
                        val isTrackChecked = track.trackNumber in selectedTrackNumbers
                        val estWavBytes = AudioRipperEncoder.estimateRippedWavSizeBytes(track)
                        val toggleTrackSelection = {
                            selectedTrackNumbers = if (isTrackChecked) {
                                selectedTrackNumbers - track.trackNumber
                            } else {
                                selectedTrackNumbers + track.trackNumber
                            }
                        }
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (trackSelectionMode) {
                                        Modifier.clickable { toggleTrackSelection() }
                                    } else {
                                        Modifier
                                    }
                                ),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isTrackChecked) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                contentColor = if (isTrackChecked) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (trackSelectionMode) {
                                    Checkbox(
                                        checked = isTrackChecked,
                                        onCheckedChange = { toggleTrackSelection() },
                                        modifier = Modifier.testTag("audio_track_checkbox_${track.trackNumber}")
                                    )
                                }
                                val isTrackBinReady = track.binUriString.isNotBlank() && track.sectorCount > 0L
                                FilledTonalIconButton(
                                    onClick = { onToggleAudioPreviewClick(track) },
                                    enabled = isTrackBinReady,
                                    modifier = Modifier.size(48.dp).testTag("preview_track_${track.trackNumber}")
                                ) {
                                    Icon(
                                        imageVector = if (isTrackPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                        contentDescription = if (isTrackPlaying) "Stop preview" else "Play track preview"
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Track %02d • %s".format(track.trackNumber, track.title),
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val metaParts = buildList {
                                        if (track.binFilename.isNotBlank()) add(track.binFilename)
                                        if (isTrackBinReady) {
                                            add(track.durationMsf)
                                            add("${track.sectorCount} sec")
                                            add("~${CapacityCalculator.formatBytes(estWavBytes)} WAV")
                                        } else {
                                            add("Locate/Select .BIN required")
                                        }
                                        if (track.performer.isNotBlank()) add(track.performer)
                                        if (track.isrc.isNotBlank()) add("ISRC ${track.isrc}")
                                        if (track.flags.isNotEmpty()) add("FLAGS ${track.flags.joinToString(",") { it.code }}")
                                    }
                                    Text(
                                        text = metaParts.joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isTrackBinReady) MaterialTheme.colorScheme.onSurfaceVariant else LaserWarning
                                    )
                                }
                                FilledTonalButton(
                                    onClick = { onRipAudioTrackClick(track, selectedRipFormat) },
                                    enabled = isTrackBinReady,
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("rip_track_${track.trackNumber}")
                                ) {
                                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Rip ${selectedRipFormat.extension.uppercase()}")
                                }
                            }
                        }
                    }
                }
                if (!inspected.isAudioCd || inspected.entries.isNotEmpty()) {
                    if (inspected.entries.isNotEmpty()) {
                        item(key = "explorer_storage_breakdown") {
                            ExplorerStorageBreakdownCard(
                                entries = inspected.entries,
                                onInspectFile = onPreviewFileClick
                            )
                        }
                    }

                    if (currentPath.isNotEmpty()) {
                        item(key = "explorer_breadcrumb_bar") {
                            val segments = currentPath.split('/').filter { it.isNotBlank() }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .testTag("explorer_breadcrumb_bar"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                AssistChip(
                                    onClick = { currentPath = "" },
                                    label = { Text("ROOT") },
                                    modifier = Modifier.testTag("explorer_breadcrumb_root")
                                )
                                var cumulative = ""
                                segments.forEachIndexed { idx, seg ->
                                    cumulative = if (cumulative.isEmpty()) seg else "$cumulative/$seg"
                                    val target = cumulative
                                    Icon(
                                        Icons.Filled.ChevronRight,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    AssistChip(
                                        onClick = { currentPath = target },
                                        label = {
                                            Text(
                                                seg,
                                                fontWeight = if (idx == segments.lastIndex) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        modifier = Modifier.testTag("explorer_breadcrumb_$idx")
                                    )
                                }
                            }
                        }
                    }

                    item(key = "explorer_search_bar") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (currentPath.isNotEmpty()) {
                                    FilledTonalIconButton(
                                        onClick = { currentPath = currentPath.substringBeforeLast('/', "") },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Filled.ArrowUpward, contentDescription = "Up directory")
                                    }
                                }
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text("Filter in ${currentPath.ifEmpty { "/" }}...") },
                                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                    trailingIcon = if (searchQuery.isNotEmpty()) {
                                        {
                                            IconButton(
                                                onClick = { searchQuery = "" },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                                            }
                                        }
                                    } else null,
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                FilterChip(
                                    selected = entrySelectionMode,
                                    onClick = { entrySelectionMode = !entrySelectionMode },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Checklist, contentDescription = "Toggle checklist selection", modifier = Modifier.size(18.dp))
                                    },
                                    label = { Text("Select") },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("explorer_search_select_chip")
                                )
                            }

                            // Sort & Type Filter Strip
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AssistChip(
                                    onClick = {
                                        val allModes = ExplorerSortMode.entries
                                        val next = (allModes.indexOf(sortMode) + 1) % allModes.size
                                        sortMode = allModes[next]
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Sort, contentDescription = "Sort order", modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text("Sort: ${sortMode.label}") },
                                    modifier = Modifier.testTag("explorer_sort_cycle_chip")
                                )
                                ExplorerTypeFilter.entries.forEach { filter ->
                                    FilterChip(
                                        selected = typeFilter == filter,
                                        onClick = { typeFilter = filter },
                                        label = { Text(filter.label) },
                                        modifier = Modifier.testTag("explorer_filter_${filter.name.lowercase(Locale.US)}")
                                    )
                                }
                            }
                        }
                    }

                    if (entrySelectionMode || selectedEntryPaths.isNotEmpty()) {
                        item(key = "explorer_selection_bar") {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("explorer_selection_bar"),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${selectedEntryPaths.size} item(s) checked",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            TextButton(
                                                onClick = {
                                                    selectedEntryPaths = selectedEntryPaths + visibleEntries.map { it.path }
                                                },
                                                enabled = visibleEntries.isNotEmpty(),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("explorer_select_visible_button")
                                            ) {
                                                Text("Select Visible")
                                            }
                                            TextButton(
                                                onClick = { selectedEntryPaths = emptySet() },
                                                enabled = selectedEntryPaths.isNotEmpty(),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("explorer_clear_selection_button")
                                            ) {
                                                Text("Clear")
                                            }
                                            TextButton(
                                                onClick = { entrySelectionMode = false },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text("Done")
                                            }
                                        }
                                    }
                                    if (selectedEntryPaths.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                onClick = { onExtractSelectedClick(selectedEntryPaths) },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("explorer_extract_selected_button")
                                            ) {
                                                Icon(Icons.Filled.Unarchive, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Extract Selected (${selectedEntryPaths.size})")
                                            }
                                            FilledTonalButton(
                                                onClick = { onExtractZipClick(null, selectedEntryPaths) },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("explorer_zip_selected_button")
                                            ) {
                                                Icon(Icons.Filled.FolderZip, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Compress .ZIP (${selectedEntryPaths.size})")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    items(
                        items = visibleEntries,
                        key = { it.path },
                        contentType = { if (it.isDirectory) "dir" else "file" }
                    ) { entry ->
                        val isEntryChecked = entry.path in selectedEntryPaths
                        val toggleEntrySelection = {
                            selectedEntryPaths = if (isEntryChecked) {
                                selectedEntryPaths - entry.path
                            } else {
                                selectedEntryPaths + entry.path
                            }
                        }
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    when {
                                        entry.isDirectory -> {
                                            currentPath = entry.path
                                            searchQuery = ""
                                        }
                                        entrySelectionMode -> toggleEntrySelection()
                                        else -> onExtractFileClick(entry)
                                    }
                                },
                            colors = CardDefaults.cardColors(
                                containerColor = if (isEntryChecked) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                contentColor = if (isEntryChecked) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (entrySelectionMode) {
                                    Checkbox(
                                        checked = isEntryChecked,
                                        onCheckedChange = { toggleEntrySelection() },
                                        modifier = Modifier.testTag("explorer_entry_checkbox_${entry.name}")
                                    )
                                }
                                Icon(
                                    imageVector = if (entry.isDirectory) Icons.Filled.Folder else Icons.AutoMirrored.Filled.InsertDriveFile,
                                    contentDescription = entry.name,
                                    tint = if (entry.isDirectory) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        if (entry.isDirectory) entry.path
                                        else if (entry.inlineData != null) "${CapacityCalculator.formatBytes(entry.sizeBytes)} • Inline UDF"
                                        else "${CapacityCalculator.formatBytes(entry.sizeBytes)} • LBA ${entry.extentLba}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (entry.isDirectory) {
                                    IconButton(
                                        onClick = { onExtractFolderClick(entry.path) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Filled.DriveFolderUpload, contentDescription = "Extract folder")
                                    }
                                } else {
                                    IconButton(
                                        onClick = { onPreviewFileClick(entry) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("explorer_preview_file_${entry.name}")
                                    ) {
                                        Icon(Icons.Filled.Visibility, contentDescription = "Preview & hash file")
                                    }
                                    IconButton(
                                        onClick = { onExtractFileClick(entry) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Filled.Download, contentDescription = "Extract file")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (inspectedEntry != null) {
        ExplorerFileInspectorDialog(
            entry = inspectedEntry,
            inspection = inspectedEntryPreview,
            isLoading = isLoadingEntryPreview,
            isHashing = isHashingEntryPreview,
            errorMessage = entryPreviewError,
            onComputeHashes = { onComputeEntryHashesClick(inspectedEntry) },
            onExtractFile = { onExtractFileClick(inspectedEntry) },
            onDismiss = onDismissEntryPreview
        )
    }

    val cueText = inspected?.cueSheetSource
    if (showCueSheetDialog && !cueText.isNullOrBlank()) {
        AlertDialog(
            onDismissRequest = { showCueSheetDialog = false },
            title = { Text(inspected.filename) },
            text = {
                ApplyWindowBackdropBlur()
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)
                ) {
                    Text(
                        text = cueText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                            .padding(12.dp)
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        clipboard.setText(AnnotatedString(cueText))
                        showCueSheetDialog = false
                    }) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy")
                    }
                    Button(onClick = { showCueSheetDialog = false }) {
                        Text("Close")
                    }
                }
            }
        )
    }
}

@Composable
fun ImagePropertiesScreen(
    inspected: ImageInspectionResult?,
    checksumResult: ImageChecksumResult?,
    isComputingChecksums: Boolean,
    onComputeChecksums: () -> Unit,
    onOpenIsoClick: () -> Unit
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val barPadding = LocalContentBarPadding.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = barPadding.calculateTopPadding() + 16.dp,
                bottom = barPadding.calculateBottomPadding() + 16.dp
            ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Disc Details Dashboard",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = onOpenIsoClick,
                modifier = Modifier.testTag("properties_open_iso_button")
            ) {
                Text("Open ISO", maxLines = 1)
            }
        }

        if (inspected == null) {
            DiscDetailsDashboardCard(
                inspected = null,
                onOpenDiscClick = onOpenIsoClick
            )
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("No image selected", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Open an existing .iso or .bin optical image to inspect volume descriptors, UDF revision, ISO 9660 level, sector counts, bootable status, checksums, and run an integrity audit.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            DiscDetailsDashboardCard(
                inspected = inspected,
                onOpenDiscClick = onOpenIsoClick
            )

            // Integrity Banner
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (inspected.integrity.isValid)
                        LaserSuccess.copy(alpha = 0.14f) else LaserWarning.copy(alpha = 0.14f),
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = if (inspected.integrity.isValid) Icons.Filled.Verified else Icons.Filled.Warning,
                            contentDescription = "Integrity check",
                            tint = if (inspected.integrity.isValid) LaserSuccess else LaserWarning
                        )
                        Text(inspected.integrity.summary, style = MaterialTheme.typography.titleMedium)
                    }
                    inspected.integrity.checks.forEach { chk ->
                        Text("✓ $chk", style = MaterialTheme.typography.bodySmall)
                    }
                    inspected.integrity.warnings.forEach { warn ->
                        Text("! $warn", style = MaterialTheme.typography.bodySmall, color = LaserError)
                    }
                }
            }

            // Checksums (MD5 / SHA-1 / SHA-256) Verification Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Cryptographic Checksums", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Verify MD5, SHA-1, and SHA-256 hashes of the disc image file.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = onComputeChecksums,
                            enabled = !isComputingChecksums,
                            modifier = Modifier.testTag("compute_checksums_button")
                        ) {
                            Text(if (isComputingChecksums) "Hashing..." else "Compute")
                        }
                    }

                    if (isComputingChecksums) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    checksumResult?.let { hash ->
                        ChecksumRow("MD5", hash.md5) { clipboard.setText(AnnotatedString(hash.md5)) }
                        ChecksumRow("SHA-1", hash.sha1) { clipboard.setText(AnnotatedString(hash.sha1)) }
                        ChecksumRow("SHA-256", hash.sha256) { clipboard.setText(AnnotatedString(hash.sha256)) }
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PropertyRow("Image Filename", inspected.filename)
                    PropertyRow("Image Format", inspected.imageFormat)
                    PropertyRow("Filesystem Type", inspected.filesystemSummary)
                    PropertyRow("ISO 9660 Level", inspected.iso9660Level ?: "Not present")
                    PropertyRow("Joliet Extension", if (inspected.hasJoliet) "Present (UCS-2BE)" else "No")
                    PropertyRow("Rock Ridge Extension", if (inspected.hasRockRidge) "Present (SUSP/RRIP)" else "No")
                    PropertyRow("UDF Revision", inspected.udfRevision ?: "Not present")
                    PropertyRow("Volume Label", inspected.volumeLabel)
                    PropertyRow("Total Image Size", "${CapacityCalculator.formatBytes(inspected.totalImageBytes)} (${inspected.totalImageBytes} B)")
                    PropertyRow("Sector Count", "${inspected.sectorCount}")
                    PropertyRow("Sector Size", "${inspected.sectorSize} bytes")
                    PropertyRow("File Count", "${inspected.fileCount}")
                    PropertyRow("Directory Count", "${inspected.directoryCount}")
                    PropertyRow("Creation Timestamp", inspected.creationTimestamp)
                    PropertyRow("Disc Capacity Profile", inspected.discCapacityProfile)
                    PropertyRow("Bootable Status", if (inspected.isBootable) inspected.bootDetails ?: "El Torito Bootable" else "Non-bootable")
                    PropertyRow(
                        "Copy Protection",
                        if (inspected.hasCopyProtection) inspected.copyProtectionDetails ?: "Detected (Flagged)"
                        else "None detected (Plain data sectors)"
                    )
                    inspected.copyProtectionScheme?.let { scheme ->
                        PropertyRow("Protection Scheme", scheme)
                    }
                    if (inspected.systemId.isNotBlank()) PropertyRow("System Identifier", inspected.systemId)
                    if (inspected.publisherId.isNotBlank()) PropertyRow("Publisher Identifier", inspected.publisherId)
                    if (inspected.applicationId.isNotBlank()) PropertyRow("Application Identifier", inspected.applicationId)
                }
            }
        }
    }
}

@Composable
private fun ChecksumRow(label: String, value: String, onCopy: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
        }
        IconButton(onClick = onCopy) {
            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy $label checksum", modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun PropertyRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.42f))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(0.58f))
    }
}

internal fun deriveGroupBinaryDiscName(cueFilename: String, binFilenames: List<String>): String {
    val cleanCue = cueFilename.trim()
    if (cleanCue.isNotBlank()) {
        val lower = cleanCue.lowercase()
        val sheetExts = listOf(".cue", ".toc", ".ccd", ".mds")
        val stripped = sheetExts.firstOrNull { lower.endsWith(it) }?.let { ext ->
            cleanCue.dropLast(ext.length)
        } ?: cleanCue.substringBeforeLast('.', cleanCue)
        val withoutBinExt = if (stripped.lowercase().endsWith(".bin")) stripped.dropLast(4) else stripped
        if (withoutBinExt.isNotBlank()) return "$withoutBinExt.bin"
    }
    val firstBin = binFilenames.firstOrNull { it.isNotBlank() }?.trim().orEmpty()
    if (firstBin.isNotBlank()) {
        val noExt = firstBin.substringBeforeLast('.', firstBin)
        val strippedTrack = noExt
            .replace(Regex("(?i)\\s*[\\(\\[]?\\s*track\\s*\\d+\\s*[\\)\\]]?\\s*$"), "")
            .replace(Regex("(?i)[_\\-\\s]+\\d{1,2}$"), "")
            .trim()
        val base = strippedTrack.ifBlank { noExt }
        return "$base.bin"
    }
    return "Disc_Image.bin"
}


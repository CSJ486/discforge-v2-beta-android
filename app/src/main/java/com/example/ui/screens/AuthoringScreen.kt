package com.example.ui.screens

import android.app.Activity
import android.content.ClipDescription
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.engine.AudioCdEngine
import com.example.engine.CapacityCalculator
import com.example.engine.CcdCueSheetParser
import com.example.engine.DiscFormatRules
import com.example.engine.DiscTreeManager
import com.example.engine.OpticalContainerCodec
import com.example.i18n.LocalAppStrings
import com.example.model.*
import com.example.ui.components.CdgLyricsEditorDialog
import com.example.ui.components.DiscUsageIndicator
import com.example.ui.theme.ApplyWindowBackdropBlur
import com.example.ui.theme.LaserError
import com.example.ui.theme.LaserSuccess
import com.example.ui.theme.LaserWarning
import com.example.ui.theme.LocalContentBarPadding
import com.example.ui.viewmodel.AppDestination
import com.example.ui.viewmodel.DiscProjectUiState
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun AuthoringScreen(
    state: DiscProjectUiState,
    isWideScreen: Boolean,
    onProjectNameChange: (String) -> Unit,
    onVolumeLabelChange: (String) -> Unit,
    onSystemIdChange: (String) -> Unit,
    onPublisherIdChange: (String) -> Unit,
    onApplicationIdChange: (String) -> Unit,
    onSelectFsPreset: (FileSystemPreset) -> Unit,
    onSelectIsoLevel: (Iso9660Level) -> Unit,
    onToggleJoliet: (Boolean) -> Unit,
    onToggleRockRidge: (Boolean) -> Unit,
    onToggleUdf: (Boolean) -> Unit,
    onSelectUdfRevision: (UdfRevision) -> Unit,
    onSelectOutputFormat: (OutputImageFormat) -> Unit,
    onSelectIsoFilesystemOutput: (FileSystemPreset, Boolean, Boolean, Boolean, UdfRevision) -> Unit = { _, _, _, _, _ -> },
    onSelectSectorMode: (SectorMode) -> Unit,
    onToggleCopyProtection: (Boolean) -> Unit = {},
    onToggleLegacyVcdFiles: (Boolean) -> Unit,
    onToggleBootable: (Boolean) -> Unit,
    onSelectBootEmulation: (BootEmulationType) -> Unit,
    onSelectBootPlatform: (BootPlatform) -> Unit,
    onToggleBootInfoTable: (Boolean) -> Unit = {},
    onSectorsToLoadChange: (Int) -> Unit = {},
    onLoadSegmentChange: (Int) -> Unit = {},
    onPickBootImage: () -> Unit,
    onPickSecondaryEfiImage: () -> Unit = {},
    onClearSecondaryEfiImage: () -> Unit = {},
    onNavigateFolder: (String) -> Unit,
    onAddFilesClick: () -> Unit,
    onAddAudioFilesClick: () -> Unit = onAddFilesClick,
    onAddFolderClick: () -> Unit,
    onCreateNewFolder: (String) -> Unit,
    onRemoveEntry: (String) -> Unit,
    onRenameEntry: (String, String) -> Unit,
    onMoveEntry: (String, String) -> Unit,
    onMoveEntryOrder: (String, Int) -> Unit,
    onExportAudioAsWav: (DiscFile) -> Unit,
    onCueSheetChange: (String) -> Unit,
    onRegenerateCue: () -> Unit,
    onLoadCueFile: () -> Unit,
    onSaveCueFile: () -> Unit,
    onDropUris: (List<Uri>) -> Unit,
    onSortChange: (DiscSortField) -> Unit,
    onSearchChange: (String) -> Unit,
    onAutoFixIssue: (FilenameValidationIssue) -> Unit,
    onClearWorkspace: () -> Unit,
    onNavigate: (AppDestination) -> Unit,
    onCreateImageClick: () -> Unit,
    onUpdateAudioCdMetadata: ((AudioCdDiscMetadata) -> AudioCdDiscMetadata) -> Unit = {},
    onUpdateAudioTrackMetadata: (String, AudioTrackMetadata) -> Unit = { _, _ -> },
    onToggleEnhancedCdExtra: (Boolean) -> Unit = {},
    onApplyBatchPregap: (Long) -> Unit = {},
    onAutoTagAudioTracks: () -> Unit = {},
    onToggleBatchCopyPermit: () -> Unit = {},
    onNavigateFloppyCreator: () -> Unit = { onNavigate(AppDestination.FLOPPY_CREATOR) },
    onAttachWorkspaceFileAsBoot: (DiscFile) -> Unit = {},
    onSetManualCompressionRatio: (Int?) -> Unit = {},
    importedCdgLyrics: Pair<String, String>? = null,
    onConsumeImportedCdgLyrics: () -> Unit = {},
    onRequestImportCdgLyrics: () -> Unit = {},
    onExportCdgBytes: (String, ByteArray) -> Unit = { _, _ -> },
    onExportLrcText: (String, String) -> Unit = { _, _ -> }
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showClearConfirmDialog by remember { mutableStateOf(false) }
    var showAudioDiscMetaDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<DiscEntry?>(null) }
    var moveTarget by remember { mutableStateOf<DiscEntry?>(null) }
    var infoTarget by remember { mutableStateOf<DiscEntry?>(null) }
    var trackMetaTarget by remember { mutableStateOf<DiscFile?>(null) }
    var cdgLyricsTarget by remember { mutableStateOf<DiscFile?>(null) }

    val memoCapacityStats = remember(
        state.rootFolder,
        state.fsConfig,
        state.capacityConfig,
        state.bootConfig,
        state.isMixedAudioDataProject
    ) { state.capacityStats }

    val memoCompressionEstimate = remember(
        state.rootFolder,
        state.capacityConfig.sectorMode,
        state.manualCompressionRatioPercent,
        state.isMixedAudioDataProject
    ) { state.compressionEstimate }

    val memoValidationIssues = remember(
        state.rootFolder,
        state.fsConfig,
        state.audioCdMetadata.isEnhancedCdExtra,
        state.isMixedAudioDataProject
    ) { state.validationIssues }

    BackHandler(enabled = state.searchQuery.isNotBlank() || state.currentFolderId != "root") {
        when {
            state.searchQuery.isNotBlank() -> onSearchChange("")
            state.currentFolderId != "root" -> {
                onNavigateFolder(state.currentFolder.parentId ?: "root")
            }
        }
    }

    val barPadding = LocalContentBarPadding.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = barPadding.calculateTopPadding())
    ) {
        // Top Action Bar for Create Image & Quick Links
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 2.dp
        ) {
            if (isWideScreen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val displayProjectName = if (state.projectName.isBlank() || state.projectName == "Untitled Optical Disc") {
                            strings.author.untitledDisc
                        } else {
                            state.projectName
                        }
                        Text(
                            text = displayProjectName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val fmtPair = state.fsConfig.outputFormat.primaryPlusSidecarLabel
                        val modeSubtitle = when {
                            state.isMixedAudioDataProject ->
                                "Audio / Data CD (Mixed-Mode Track 01 + Audio) • $fmtPair"
                            state.fsConfig.outputFormat.isRaw2352 &&
                                state.capacityConfig.sectorMode == SectorMode.AUDIO_2352 &&
                                state.audioCdMetadata.isEnhancedCdExtra ->
                                "Enhanced Audio CD (CD-Extra Session 2) • $fmtPair"
                            state.fsConfig.outputFormat.isRaw2352 &&
                                state.capacityConfig.sectorMode == SectorMode.AUDIO_2352 ->
                                "Audio CD (CD-DA 16-bit PCM) • $fmtPair"
                            else ->
                                "${state.fsConfig.summaryLabel()} • $fmtPair"
                        }
                        Text(
                            text = modeSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onNavigate(AppDestination.CAPACITY) },
                            modifier = Modifier.testTag("author_capacity_button")
                        ) {
                            Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.capacityButton)
                        }
                        Button(
                            onClick = onCreateImageClick,
                            enabled = !memoCapacityStats.exceedsCapacity,
                            modifier = Modifier.testTag("create_image_button")
                        ) {
                            Icon(Icons.Filled.Album, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("${strings.createButton} ${state.fsConfig.outputFormat.primaryPlusSidecarLabel}")
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        val displayProjectName = if (state.projectName.isBlank() || state.projectName == "Untitled Optical Disc") {
                            strings.author.untitledDisc
                        } else {
                            state.projectName
                        }
                        Text(
                            text = displayProjectName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val fmtPair = state.fsConfig.outputFormat.primaryPlusSidecarLabel
                        val modeSubtitle = when {
                            state.isMixedAudioDataProject ->
                                "Audio / Data CD (Mixed-Mode Track 01 + Audio) • $fmtPair"
                            state.fsConfig.outputFormat.isRaw2352 &&
                                state.capacityConfig.sectorMode == SectorMode.AUDIO_2352 &&
                                state.audioCdMetadata.isEnhancedCdExtra ->
                                "Enhanced Audio CD (CD-Extra Session 2) • $fmtPair"
                            state.fsConfig.outputFormat.isRaw2352 &&
                                state.capacityConfig.sectorMode == SectorMode.AUDIO_2352 ->
                                "Audio CD (CD-DA 16-bit PCM) • $fmtPair"
                            else ->
                                "${state.fsConfig.summaryLabel()} • $fmtPair"
                        }
                        Text(
                            text = modeSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onNavigate(AppDestination.CAPACITY) },
                            modifier = Modifier.testTag("author_capacity_button")
                        ) {
                            Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.capacityButton)
                        }
                        Button(
                            onClick = onCreateImageClick,
                            enabled = !memoCapacityStats.exceedsCapacity,
                            modifier = Modifier.testTag("create_image_button")
                        ) {
                            Icon(Icons.Filled.Album, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("${strings.createButton} ${state.fsConfig.outputFormat.primaryPlusSidecarLabel}")
                        }
                    }
                }
            }
        }

        val tabs = listOf(strings.tabDiscContent, strings.tabFilesystemInfo, strings.tabBootOutput)
        TabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("author_tab_$idx")
                )
            }
        }

        when (selectedTab) {
            0 -> DiscContentTab(
                state = state,
                capacityStats = memoCapacityStats,
                compressionEstimate = memoCompressionEstimate,
                validationIssues = memoValidationIssues,
                isWideScreen = isWideScreen,
                onNavigateFolder = onNavigateFolder,
                onAddFilesClick = onAddFilesClick,
                onAddAudioFilesClick = onAddAudioFilesClick,
                onAddFolderClick = onAddFolderClick,
                onOpenNewFolderDialog = { showNewFolderDialog = true },
                onRequestClearWorkspace = { showClearConfirmDialog = true },
                onOpenCueEditor = { selectedTab = 2 },
                onOpenBootTab = { selectedTab = 2 },
                onOpenAudioDiscMetadata = { showAudioDiscMetaDialog = true },
                onEditTrackMeta = { trackMetaTarget = it },
                onOpenCdgLyrics = { cdgLyricsTarget = it },
                onToggleEnhancedCdExtra = onToggleEnhancedCdExtra,
                onApplyBatchPregap = onApplyBatchPregap,
                onAutoTagAudioTracks = onAutoTagAudioTracks,
                onToggleBatchCopyPermit = onToggleBatchCopyPermit,
                onSortChange = onSortChange,
                onSearchChange = onSearchChange,
                onDropUris = onDropUris,
                onAutoFixIssue = onAutoFixIssue,
                onRename = { renameTarget = it },
                onMove = { moveTarget = it },
                onMoveEntryToFolder = { entryId, destFolderId -> onMoveEntry(entryId, destFolderId) },
                onMoveOrder = { entry, delta -> onMoveEntryOrder(entry.id, delta) },
                onExportWav = onExportAudioAsWav,
                onInfo = { infoTarget = it },
                onRemove = { onRemoveEntry(it.id) },
                onOpenCapacity = { onNavigate(AppDestination.CAPACITY) },
                onSetManualCompressionRatio = onSetManualCompressionRatio
            )
            1 -> FilesystemMetadataTab(
                state = state,
                onProjectNameChange = onProjectNameChange,
                onVolumeLabelChange = onVolumeLabelChange,
                onSystemIdChange = onSystemIdChange,
                onPublisherIdChange = onPublisherIdChange,
                onApplicationIdChange = onApplicationIdChange,
                onSelectFsPreset = onSelectFsPreset,
                onSelectIsoLevel = onSelectIsoLevel,
                onToggleJoliet = onToggleJoliet,
                onToggleRockRidge = onToggleRockRidge,
                onToggleUdf = onToggleUdf,
                onSelectUdfRevision = onSelectUdfRevision,
                onToggleCopyProtection = onToggleCopyProtection,
                onSelectOutputFormat = onSelectOutputFormat,
                onToggleLegacyVcdFiles = onToggleLegacyVcdFiles,
                onOpenAudioDiscMetadata = { showAudioDiscMetaDialog = true },
                onNavigateTemplates = { onNavigate(AppDestination.TEMPLATES) }
            )
            2 -> BootAndOutputTab(
                state = state,
                onSelectOutputFormat = onSelectOutputFormat,
                onSelectIsoFilesystemOutput = onSelectIsoFilesystemOutput,
                onSelectSectorMode = onSelectSectorMode,
                onToggleCopyProtection = onToggleCopyProtection,
                onCueSheetChange = onCueSheetChange,
                onRegenerateCue = onRegenerateCue,
                onLoadCueFile = onLoadCueFile,
                onSaveCueFile = onSaveCueFile,
                onToggleBootable = onToggleBootable,
                onSelectBootEmulation = onSelectBootEmulation,
                onSelectBootPlatform = onSelectBootPlatform,
                onToggleBootInfoTable = onToggleBootInfoTable,
                onSectorsToLoadChange = onSectorsToLoadChange,
                onLoadSegmentChange = onLoadSegmentChange,
                onPickBootImage = onPickBootImage,
                onPickSecondaryEfiImage = onPickSecondaryEfiImage,
                onClearSecondaryEfiImage = onClearSecondaryEfiImage,
                onNavigateFloppyCreator = onNavigateFloppyCreator,
                onAttachWorkspaceFileAsBoot = onAttachWorkspaceFileAsBoot,
                onNavigateCapacity = { onNavigate(AppDestination.CAPACITY) }
            )
        }
    }

    if (showClearConfirmDialog) {
        val a = strings.author
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            title = { Text(a.clearWorkspaceTitle) },
            text = {
                ApplyWindowBackdropBlur()
                Text(a.clearWorkspaceDesc)
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClearWorkspace()
                        showClearConfirmDialog = false
                    },
                    modifier = Modifier.testTag("confirm_clear_workspace_button")
                ) { Text(a.clearVerb) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmDialog = false }) { Text(a.cancelVerb) }
            }
        )
    }

    if (showNewFolderDialog) {
        val a = strings.author
        var folderName by remember { mutableStateOf("NewFolder") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text(a.createFolderTitle) },
            text = {
                ApplyWindowBackdropBlur()
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    label = { Text(a.folderNameLabel) },
                    singleLine = true,
                    modifier = Modifier.testTag("new_folder_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateNewFolder(folderName)
                        showNewFolderDialog = false
                    },
                    modifier = Modifier.testTag("confirm_new_folder_button")
                ) { Text(a.createVerb) }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text(a.cancelVerb) }
            }
        )
    }

    renameTarget?.let { entry ->
        val a = strings.author
        var newName by remember(entry.id) { mutableStateOf(entry.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(a.renameItemTitle) },
            text = {
                ApplyWindowBackdropBlur()
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text(a.newNameLabel) },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenameEntry(entry.id, newName)
                    renameTarget = null
                }) { Text(a.saveVerb) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text(a.cancelVerb) }
            }
        )
    }

    moveTarget?.let { entry ->
        val a = strings.author
        val allFolders = remember(state.rootFolder) { DiscTreeManager.getAllFolders(state.rootFolder) }
        AlertDialog(
            onDismissRequest = { moveTarget = null },
            title = { Text("${a.moveToTitle}: ${entry.name}") },
            text = {
                ApplyWindowBackdropBlur()
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    for ((folder, path) in allFolders) {
                        if (folder.id != entry.id) {
                            ListItem(
                                headlineContent = { Text(path) },
                                leadingContent = { Icon(Icons.Filled.Folder, contentDescription = null) },
                                modifier = Modifier.clickable {
                                    onMoveEntry(entry.id, folder.id)
                                    moveTarget = null
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { moveTarget = null }) { Text(strings.close) }
            }
        )
    }

    infoTarget?.let { entry ->
        val a = strings.author
        AlertDialog(
            onDismissRequest = { infoTarget = null },
            title = { Text(entry.name) },
            text = {
                ApplyWindowBackdropBlur()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${a.sortType}: ${if (entry is DiscFolder) a.foldersUnit else "${(entry as DiscFile).extension.ifBlank { "BIN" }}"}")
                    val size = when (entry) {
                        is DiscFile -> entry.source.sizeBytes
                        is DiscFolder -> DiscTreeManager.computeFolderSize(entry)
                    }
                    Text("${a.sortSize}: ${CapacityCalculator.formatBytes(size)} ($size B)")
                    if (entry is DiscFolder) {
                        Text("${a.itemsUnit}: ${entry.children.size}")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { infoTarget = null }) { Text(a.okVerb) }
            }
        )
    }

    if (showAudioDiscMetaDialog) {
        val trackSectorsForDiscId = remember(state.rootFolder, state.isMixedAudioDataProject) {
            val tracks = if (state.isMixedAudioDataProject) {
                AudioCdEngine.collectMixedDataAndAudio(state.rootFolder).second
            } else {
                AudioCdEngine.collectOrderedAudioTracks(state.rootFolder)
            }
            tracks.map { AudioCdEngine.estimateAudioCdTrackSectors(it) }
        }
        val suggestedDiscId = remember(trackSectorsForDiscId) {
            AudioCdEngine.computeCddbDiscId(trackSectorsForDiscId)
        }
        AudioCdDiscMetadataDialog(
            initial = state.audioCdMetadata,
            suggestedDiscId = suggestedDiscId,
            onDismiss = { showAudioDiscMetaDialog = false },
            onSave = { updated ->
                onUpdateAudioCdMetadata { updated }
                showAudioDiscMetaDialog = false
            }
        )
    }

    trackMetaTarget?.let { file ->
        AudioTrackMetadataDialog(
            trackFilename = file.name,
            initial = state.trackMetadataMap[file.id] ?: AudioTrackMetadata(),
            onOpenCdgLyrics = {
                trackMetaTarget = null
                cdgLyricsTarget = file
            },
            onDismiss = { trackMetaTarget = null },
            onSave = { updated ->
                onUpdateAudioTrackMetadata(file.id, updated)
                trackMetaTarget = null
            }
        )
    }

    cdgLyricsTarget?.let { file ->
        val estSectors = remember(file) { AudioCdEngine.estimateAudioCdTrackSectors(file) }
        val estDurationMs = (estSectors * 1000L) / 75L
        CdgLyricsEditorDialog(
            trackFilename = file.name,
            trackDurationMs = estDurationMs,
            initial = state.trackMetadataMap[file.id] ?: AudioTrackMetadata(),
            importedLyricsEvent = importedCdgLyrics,
            onConsumeImportedLyrics = onConsumeImportedCdgLyrics,
            onRequestImportLrcOrTxt = onRequestImportCdgLyrics,
            onExportCdgFile = onExportCdgBytes,
            onExportLrcFile = onExportLrcText,
            onDismiss = { cdgLyricsTarget = null },
            onSave = { updated ->
                onUpdateAudioTrackMetadata(file.id, updated)
                if (updated.cdgEnabled &&
                    state.capacityConfig.sectorMode == SectorMode.AUDIO_2352 &&
                    !state.audioCdMetadata.isEnhancedCdExtra
                ) {
                    onToggleEnhancedCdExtra(true)
                }
                cdgLyricsTarget = null
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DiscContentTab(
    state: DiscProjectUiState,
    capacityStats: DiscCapacityStats,
    compressionEstimate: DiscCompressionEstimate,
    validationIssues: List<FilenameValidationIssue>,
    isWideScreen: Boolean,
    onNavigateFolder: (String) -> Unit,
    onAddFilesClick: () -> Unit,
    onAddAudioFilesClick: () -> Unit,
    onAddFolderClick: () -> Unit,
    onOpenNewFolderDialog: () -> Unit,
    onRequestClearWorkspace: () -> Unit,
    onOpenCueEditor: () -> Unit,
    onOpenBootTab: () -> Unit,
    onOpenAudioDiscMetadata: () -> Unit,
    onEditTrackMeta: (DiscFile) -> Unit,
    onOpenCdgLyrics: (DiscFile) -> Unit = {},
    onToggleEnhancedCdExtra: (Boolean) -> Unit,
    onApplyBatchPregap: (Long) -> Unit,
    onAutoTagAudioTracks: () -> Unit = {},
    onToggleBatchCopyPermit: () -> Unit = {},
    onSortChange: (DiscSortField) -> Unit,
    onSearchChange: (String) -> Unit,
    onDropUris: (List<Uri>) -> Unit,
    onAutoFixIssue: (FilenameValidationIssue) -> Unit,
    onRename: (DiscEntry) -> Unit,
    onMove: (DiscEntry) -> Unit,
    onMoveEntryToFolder: (String, String) -> Unit,
    onMoveOrder: (DiscEntry, Int) -> Unit,
    onExportWav: (DiscFile) -> Unit,
    onInfo: (DiscEntry) -> Unit,
    onRemove: (DiscEntry) -> Unit,
    onOpenCapacity: () -> Unit = {},
    onSetManualCompressionRatio: (Int?) -> Unit = {}
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val barPadding = LocalContentBarPadding.current
    var isDragHover by remember { mutableStateOf(false) }

    // Internal Drag & Drop Move state (files & folders)
    var draggingEntry by remember(state.rootFolder) { mutableStateOf<DiscEntry?>(null) }
    var dragPointerInWindow by remember { mutableStateOf(Offset.Zero) }
    var containerOriginInWindow by remember { mutableStateOf(Offset.Zero) }
    val dropZones = remember { mutableStateMapOf<String, DropZoneTarget>() }

    val draggedParentId = remember(draggingEntry, state.rootFolder) {
        val dragged = draggingEntry ?: return@remember null
        DiscTreeManager.findParentFolder(state.rootFolder, dragged.id)?.id ?: dragged.parentId
    }

    val isValidDropDestination: (DiscEntry, String) -> Boolean = remember(state.rootFolder, draggedParentId) {
        { dragged, destFolderId ->
            destFolderId != dragged.id &&
                destFolderId != draggedParentId &&
                !(dragged is DiscFolder && DiscTreeManager.isDescendant(dragged, destFolderId))
        }
    }

    val hoveredDropTarget = remember(draggingEntry, dragPointerInWindow, dropZones.toMap()) {
        val dragged = draggingEntry ?: return@remember null
        val candidates = dropZones.entries
            .filter { (_, target) ->
                target.boundsInWindow.contains(dragPointerInWindow) &&
                    isValidDropDestination(dragged, target.folderId)
            }
        // Prefer pinned Root / Breadcrumb / Sidebar drop zones first if overlapping
        candidates.sortedBy { it.value.priority }.firstOrNull()?.value
    }

    val finishInternalDrag: () -> Unit = {
        val dragged = draggingEntry
        val target = hoveredDropTarget
        if (dragged != null && target != null) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onMoveEntryToFolder(dragged.id, target.folderId)
        }
        draggingEntry = null
    }

    val dropTarget = remember(context) {
        object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) {
                isDragHover = true
            }
            override fun onExited(event: DragAndDropEvent) {
                isDragHover = false
            }
            override fun onEnded(event: DragAndDropEvent) {
                isDragHover = false
            }
            override fun onDrop(event: DragAndDropEvent): Boolean {
                isDragHover = false
                val androidEvent = event.toAndroidDragEvent()
                (context as? Activity)?.requestDragAndDropPermissions(androidEvent)
                val clip = androidEvent.clipData ?: return false
                val uris = mutableListOf<Uri>()
                for (i in 0 until clip.itemCount) {
                    clip.getItemAt(i).uri?.let { uris.add(it) }
                }
                if (uris.isNotEmpty()) {
                    onDropUris(uris)
                    return true
                }
                return false
            }
        }
    }

    val allFolders = remember(state.rootFolder) { DiscTreeManager.getAllFolders(state.rootFolder) }
    val isAudioCd = state.capacityConfig.sectorMode == SectorMode.AUDIO_2352
    val isMixedCd = state.isMixedAudioDataProject
    val isAudioCapable = isAudioCd || isMixedCd
    val showFolderSidebar = !isAudioCd || state.audioCdMetadata.isEnhancedCdExtra || isMixedCd
    val isInMixedAudioTracks = isMixedCd && state.currentFolder.name.equals("AUDIO_TRACKS", ignoreCase = true)
    val isInPureAudioTracks = isAudioCd && !state.currentFolder.name.equals("EXTRAS_DATA", ignoreCase = true) && state.currentFolderId == "root"
    val isTrackRowAudio = isInPureAudioTracks || isInMixedAudioTracks

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    containerOriginInWindow = coords.positionInWindow()
                }
            }
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            // Folder Tree sidebar on Tablet / Wide Screens (hidden for standard folder-less Audio CDs unless CD-Extra / Mixed-Mode)
            if (isWideScreen && showFolderSidebar) {
                Surface(
                    modifier = Modifier
                        .width(240.dp)
                        .fillMaxHeight(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            top = 12.dp,
                            end = 12.dp,
                            bottom = barPadding.calculateBottomPadding() + 12.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        item {
                            Text(
                                strings.author.directoryTree,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                        items(allFolders, key = { it.first.id }) { (folder, path) ->
                            val selected = folder.id == state.currentFolderId
                            val treeZoneKey = "tree_${folder.id}"
                            val treeLabel = if (folder.parentId == null) "Root Optical Disc (/)" else folder.name
                            val canDropHere = draggingEntry?.let { isValidDropDestination(it, folder.id) } ?: false
                            val isHoveredHere = canDropHere && hoveredDropTarget?.folderId == folder.id

                            DisposableEffect(treeZoneKey) {
                                onDispose { dropZones.remove(treeZoneKey) }
                            }

                            NavigationDrawerItem(
                                label = { Text(path, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                icon = { Icon(Icons.Filled.Folder, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                selected = selected || isHoveredHere,
                                onClick = { onNavigateFolder(folder.id) },
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag(if (folder.parentId == null) "author_tree_folder_root" else "author_tree_folder_${folder.id}")
                                    .onGloballyPositioned { coords ->
                                        if (coords.isAttached) {
                                            dropZones[treeZoneKey] = DropZoneTarget(
                                                folderId = folder.id,
                                                label = treeLabel,
                                                boundsInWindow = coords.boundsInWindow(),
                                                priority = if (folder.parentId == null) 1 else 2
                                            )
                                        }
                                    }
                                    .then(
                                        if (isHoveredHere) {
                                            Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(24.dp))
                                        } else Modifier
                                    )
                            )
                        }
                    }
                }
            }

            val entriesToShow = if (state.searchQuery.isNotBlank()) {
                state.searchResults.map { it.first }
            } else {
                state.displayedEntries
            }

            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                // Dedicated Pinned "Root Optical Disc (/)" Drop Target while dragging
                AnimatedVisibility(visible = draggingEntry != null) {
                    val activeDragged = draggingEntry
                    val canDropToRoot = activeDragged != null && isValidDropDestination(activeDragged, state.rootFolder.id)
                    val isRootHovered = canDropToRoot && hoveredDropTarget?.folderId == state.rootFolder.id
                    val rootBannerKey = "pinned_root_drop"

                    DisposableEffect(rootBannerKey) {
                        onDispose { dropZones.remove(rootBannerKey) }
                    }

                    Surface(
                        color = when {
                            isRootHovered -> MaterialTheme.colorScheme.primaryContainer
                            canDropToRoot -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
                            else -> MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .testTag("author_drop_root_zone")
                            .onGloballyPositioned { coords ->
                                if (coords.isAttached) {
                                    dropZones[rootBannerKey] = DropZoneTarget(
                                        folderId = state.rootFolder.id,
                                        label = "Root Optical Disc (/)",
                                        boundsInWindow = coords.boundsInWindow(),
                                        priority = 0
                                    )
                                }
                            }
                            .then(
                                if (canDropToRoot) {
                                    Modifier.border(
                                        width = if (isRootHovered) 2.dp else 1.dp,
                                        color = if (isRootHovered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                } else Modifier
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Album,
                                contentDescription = "Root Optical Disc",
                                tint = if (isRootHovered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (canDropToRoot) {
                                        if (isRootHovered) "Release to move to Root Optical Disc (/)"
                                        else "Drop here to move to Root Optical Disc (/)"
                                    } else {
                                        "Already in Root Optical Disc (/)"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isRootHovered) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (canDropToRoot) {
                                        "Or drop directly onto any folder below"
                                    } else {
                                        "Drag onto a folder below to move into it"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("author_content_list")
                        .dragAndDropTarget(
                            shouldStartDragAndDrop = { event ->
                                val androidEvent = event.toAndroidDragEvent()
                                androidEvent.clipDescription?.hasMimeType(ClipDescription.MIMETYPE_TEXT_URILIST) == true ||
                                    (androidEvent.clipDescription?.mimeTypeCount ?: 0) > 0
                            },
                            target = dropTarget
                        )
                        .then(
                            if (isDragHover) {
                                Modifier.border(2.dp, MaterialTheme.colorScheme.primary)
                            } else Modifier
                        ),
                    userScrollEnabled = draggingEntry == null,
                    contentPadding = PaddingValues(
                        start = 14.dp,
                        top = 14.dp,
                        end = 14.dp,
                        bottom = barPadding.calculateBottomPadding() + 14.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
            item(key = "capacity_meter") {
                DiscUsageIndicator(
                    stats = capacityStats,
                    capacityConfig = state.capacityConfig,
                    onChangeCapacityClick = onOpenCapacity
                )
            }

            item(key = "compression_ratio_card") {
                AuthorCompressionRatioCard(
                    estimate = compressionEstimate,
                    onSetManualRatio = onSetManualCompressionRatio
                )
            }

            state.supportedFormatSpec?.let { spec ->
                item(key = "supported_formats_card") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (state.capacityConfig.sectorMode == SectorMode.AUDIO_2352) Icons.Filled.Audiotrack else Icons.Filled.VideoFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = spec.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Text(
                                text = spec.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            state.vcdComplianceNote?.let { note ->
                val localizedNote = if (state.activeTemplate != null && state.activeTemplate.id != DiscTemplateId.VCD_2_0) {
                    strings.templates.templateFor(state.activeTemplate.id)?.complianceNote ?: note
                } else {
                    note
                }
                item(key = "vcd_compliance_note") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.Info,
                                contentDescription = "Compliance info",
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = localizedNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }

            if (state.bootConfig.enabled && state.bootConfig.bootImageSource == null) {
                item(key = "missing_boot_banner") {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = LaserWarning.copy(alpha = 0.16f),
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = LaserWarning, modifier = Modifier.size(18.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.author.bootImageMissingTitle, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    strings.author.bootImageMissingDesc,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            TextButton(onClick = onOpenBootTab) {
                                Text(strings.author.bootSetupButton)
                            }
                        }
                    }
                }
            }

            if (isAudioCapable) {
                item(key = "audio_enhanced_controls_card") {
                    val a = strings.author
                    val audioTracksList = remember(state.rootFolder, isMixedCd) {
                        if (isMixedCd) AudioCdEngine.collectMixedDataAndAudio(state.rootFolder).second
                        else AudioCdEngine.collectOrderedAudioTracks(state.rootFolder)
                    }
                    val totalAudioSectors = remember(audioTracksList) {
                        audioTracksList.sumOf { AudioCdEngine.estimateAudioCdTrackSectors(it) }
                    }
                    val allTracksDcp = remember(audioTracksList, state.trackMetadataMap) {
                        audioTracksList.isNotEmpty() && audioTracksList.all { file ->
                            CueSubcodeFlag.DCP in (state.trackMetadataMap[file.id]?.flags ?: emptySet())
                        }
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.testTag("audio_enhanced_controls_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isAudioCd) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = a.enhancedCdExtraTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = a.enhancedCdExtraDesc,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = state.audioCdMetadata.isEnhancedCdExtra,
                                        onCheckedChange = onToggleEnhancedCdExtra,
                                        modifier = Modifier.testTag("enhanced_cd_extra_switch")
                                    )
                                }
                                if (state.audioCdMetadata.isEnhancedCdExtra) {
                                    val extrasFolder = state.rootFolder.children
                                        .filterIsInstance<DiscFolder>()
                                        .firstOrNull { it.name.equals("EXTRAS_DATA", ignoreCase = true) || it.name.equals("DATA", ignoreCase = true) }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilterChip(
                                            selected = state.currentFolderId == "root",
                                            onClick = { onNavigateFolder("root") },
                                            label = { Text("${a.audioTracksRootChip} (${audioTracksList.size})") },
                                            modifier = Modifier.testTag("enhanced_nav_audio_chip")
                                        )
                                        if (extrasFolder != null) {
                                            FilterChip(
                                                selected = state.currentFolderId == extrasFolder.id,
                                                onClick = { onNavigateFolder(extrasFolder.id) },
                                                label = { Text("${a.sessionExtrasChip} (${extrasFolder.children.size})") },
                                                modifier = Modifier.testTag("enhanced_nav_extras_chip")
                                            )
                                            val cdgDir = extrasFolder.children
                                                .filterIsInstance<DiscFolder>()
                                                .firstOrNull { it.name.equals("CDG_LYRICS", ignoreCase = true) }
                                            if (cdgDir != null) {
                                                FilterChip(
                                                    selected = state.currentFolderId == cdgDir.id,
                                                    onClick = { onNavigateFolder(cdgDir.id) },
                                                    leadingIcon = {
                                                        Icon(
                                                            Icons.Filled.Lyrics,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    },
                                                    label = { Text("CDG_LYRICS (${cdgDir.children.size})") },
                                                    modifier = Modifier.testTag("enhanced_nav_cdg_lyrics_chip")
                                                )
                                            }
                                        }
                                    }
                                }
                            } else if (isMixedCd) {
                                val dataFolder = state.rootFolder.children
                                    .filterIsInstance<DiscFolder>()
                                    .firstOrNull { it.name.equals("DATA", ignoreCase = true) }
                                val audioFolder = state.rootFolder.children
                                    .filterIsInstance<DiscFolder>()
                                    .firstOrNull { it.name.equals("AUDIO_TRACKS", ignoreCase = true) }
                                Text(
                                    text = a.mixedModeGuideSummary,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (dataFolder != null) {
                                        FilterChip(
                                            selected = state.currentFolderId == dataFolder.id,
                                            onClick = { onNavigateFolder(dataFolder.id) },
                                            label = { Text("Track 01: DATA/ (${dataFolder.children.size})") },
                                            modifier = Modifier.testTag("mixed_nav_data_chip")
                                        )
                                    }
                                    if (audioFolder != null) {
                                        FilterChip(
                                            selected = state.currentFolderId == audioFolder.id,
                                            onClick = { onNavigateFolder(audioFolder.id) },
                                            label = { Text("Tracks 02+: AUDIO_TRACKS/ (${audioFolder.children.size})") },
                                            modifier = Modifier.testTag("mixed_nav_audio_chip")
                                        )
                                    }
                                }
                            }

                            if (audioTracksList.isNotEmpty()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${audioTracksList.size} Audio Track(s)",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Text(
                                            text = "Est. Runtime: ${AudioCdEngine.formatCdMsf(totalAudioSectors)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${a.pregapPresetLabel}:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = { onApplyBatchPregap(0L) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("pregap_gapless_button")
                                ) {
                                    Text(a.pregapGaplessChip)
                                }
                                OutlinedButton(
                                    onClick = { onApplyBatchPregap(150L) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("pregap_standard_button")
                                ) {
                                    Text(a.pregapStandardChip)
                                }
                                if (audioTracksList.isNotEmpty()) {
                                    FilledTonalButton(
                                        onClick = onAutoTagAudioTracks,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("auto_tag_audio_tracks_button")
                                    ) {
                                        Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(a.autoTagTitles)
                                    }
                                    FilterChip(
                                        selected = allTracksDcp,
                                        onClick = onToggleBatchCopyPermit,
                                        label = { Text(a.copyPermitFlagChip) },
                                        modifier = Modifier.testTag("batch_dcp_flag_chip")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Toolbar: Add Files/Tracks, Folder tools, Add Audio Files, Metadata & Subcodes, Edit .CUE
            item(key = "content_toolbar") {
                val a = strings.author
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isMixedCd) {
                        Button(
                            onClick = onAddFilesClick,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("add_files_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.addFiles)
                        }
                        FilledTonalButton(
                            onClick = onAddFolderClick,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("add_folder_button")
                        ) {
                            Icon(Icons.Filled.DriveFolderUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.addFolder)
                        }
                        OutlinedButton(
                            onClick = onOpenNewFolderDialog,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("new_folder_button")
                        ) {
                            Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.newFolder)
                        }
                        Button(
                            onClick = onAddAudioFilesClick,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("add_audio_files_button")
                        ) {
                            Icon(Icons.Filled.LibraryMusic, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(a.addAudioFiles)
                        }
                        FilledTonalButton(
                            onClick = onOpenAudioDiscMetadata,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("audio_disc_metadata_button")
                        ) {
                            Icon(Icons.Filled.Album, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.albumAndSubcodes)
                        }
                        if (state.fsConfig.outputFormat.hasSidecarSheet) {
                            val extUpper = (state.fsConfig.outputFormat.sidecarExtension ?: "cue").uppercase()
                            FilledTonalButton(
                                onClick = onOpenCueEditor,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("open_cue_editor_button")
                            ) {
                                Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(a.editSheetLabel(extUpper))
                            }
                        }
                    } else {
                        Button(
                            onClick = if (isAudioCd) onAddAudioFilesClick else onAddFilesClick,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("add_files_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isAudioCd) strings.addAudioTracks else strings.addFiles)
                        }
                        if (!isAudioCd || state.audioCdMetadata.isEnhancedCdExtra) {
                            if (isAudioCd) {
                                FilledTonalButton(
                                    onClick = onAddFilesClick,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("add_extra_data_files_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.addFiles)
                                }
                            }
                            FilledTonalButton(
                                onClick = onAddFolderClick,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("add_folder_button")
                            ) {
                                Icon(Icons.Filled.DriveFolderUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.addFolder)
                            }
                        }
                        if (isAudioCd) {
                            FilledTonalButton(
                                onClick = onOpenAudioDiscMetadata,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("audio_disc_metadata_button")
                            ) {
                                Icon(Icons.Filled.Album, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.albumAndSubcodes)
                            }
                        }
                        if (state.fsConfig.outputFormat.hasSidecarSheet) {
                            val extUpper = (state.fsConfig.outputFormat.sidecarExtension ?: "cue").uppercase()
                            FilledTonalButton(
                                onClick = onOpenCueEditor,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("open_cue_editor_button")
                            ) {
                                Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(a.editSheetLabel(extUpper))
                            }
                        }
                        if (!isAudioCd || state.audioCdMetadata.isEnhancedCdExtra) {
                            OutlinedButton(
                                onClick = onOpenNewFolderDialog,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("new_folder_button")
                            ) {
                                Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.newFolder)
                            }
                        }
                    }
                    if (state.rootFolder.children.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onRequestClearWorkspace,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("clear_workspace_button")
                        ) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.clearAll)
                        }
                    }
                }
            }

            // Full-width Search input + Sort chips stacked cleanly below (prevents narrow-screen squishing)
            item(key = "search_sort_row") {
                val a = strings.author
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text(a.searchFilesHint) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Filled.Clear, contentDescription = a.clearVerb)
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("disc_search_input")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = a.sortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        listOf(
                            DiscSortField.NAME to a.sortName,
                            DiscSortField.SIZE to a.sortSize,
                            DiscSortField.TYPE to a.sortType
                        ).forEach { (field, label) ->
                            val isSelected = state.sortField == field
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSortChange(field) },
                                label = { Text(label) },
                                trailingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = if (state.sortAscending) Icons.Filled.ArrowUpward else Icons.Filled.ArrowDownward,
                                            contentDescription = if (state.sortAscending) "Ascending" else "Descending",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null
                            )
                        }
                    }
                }
            }

            // Breadcrumbs & Current Directory Count (each breadcrumb is also a Drop Target)
            item(key = "breadcrumbs_row") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        state.breadcrumbs.forEachIndexed { idx, folder ->
                            if (idx > 0) {
                                Icon(
                                    Icons.Filled.ChevronRight,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val crumbZoneKey = "crumb_${folder.id}"
                            val crumbTitle = if (folder.parentId == null) "Root Optical Disc (/)" else folder.name
                            val canDropCrumb = draggingEntry?.let { isValidDropDestination(it, folder.id) } ?: false
                            val isCrumbHovered = canDropCrumb && hoveredDropTarget?.folderId == folder.id

                            DisposableEffect(crumbZoneKey) {
                                onDispose { dropZones.remove(crumbZoneKey) }
                            }

                            Surface(
                                color = if (isCrumbHovered) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface.copy(alpha = 0f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .testTag(if (folder.parentId == null) "author_breadcrumb_root" else "author_breadcrumb_${folder.id}")
                                    .onGloballyPositioned { coords ->
                                        if (coords.isAttached) {
                                            dropZones[crumbZoneKey] = DropZoneTarget(
                                                folderId = folder.id,
                                                label = crumbTitle,
                                                boundsInWindow = coords.boundsInWindow(),
                                                priority = 1
                                            )
                                        }
                                    }
                                    .then(
                                        if (isCrumbHovered) {
                                            Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp))
                                        } else Modifier
                                    )
                            ) {
                                TextButton(onClick = { onNavigateFolder(folder.id) }) {
                                    Text(if (folder.parentId == null) "/" else folder.name)
                                }
                            }
                        }
                    }
                    Text(
                        text = "${entriesToShow.size} ${strings.author.itemsUnit}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                }
            }

            // Filename Validation Warnings
            if (validationIssues.isNotEmpty()) {
                item(key = "validation_warning") {
                    val firstIssue = validationIssues.first()
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (firstIssue.severity == ValidationSeverity.ERROR)
                                LaserError.copy(alpha = 0.14f) else LaserWarning.copy(alpha = 0.14f),
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${validationIssues.size} filesystem naming notice(s)",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    "${firstIssue.originalName}: ${firstIssue.reason}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (firstIssue.suggestedName != firstIssue.originalName) {
                                TextButton(onClick = { onAutoFixIssue(firstIssue) }) {
                                    Text("Auto-Fix")
                                }
                            }
                        }
                    }
                }
            }

            // Entry List or Empty Dropzone
            if (entriesToShow.isEmpty()) {
                item(key = "empty_folder_card") {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 140.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudUpload,
                                contentDescription = "Empty disc folder",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            val a = strings.author
                            Text(
                                text = when {
                                    isDragHover -> if (isAudioCd) a.dropAudioTitle else a.dropFilesTitle
                                    isAudioCd -> a.emptyAudioTitle
                                    else -> a.emptyFolderTitle
                                },
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (isAudioCd) a.emptyAudioDesc else a.emptyFolderDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(entriesToShow.size, key = { idx -> entriesToShow[idx].id }) { idx ->
                    val entry = entriesToShow[idx]
                    val isAudioEntry = isTrackRowAudio && entry is DiscFile
                    val trackMeta = if (isAudioEntry) state.trackMetadataMap[entry.id] else null
                    val seqTrackNumber = if (isAudioEntry) {
                        val fileOrdinal = entriesToShow.take(idx + 1).count { it is DiscFile }
                        if (isMixedCd) fileOrdinal + 1 else fileOrdinal
                    } else null
                    val isProtectedContainerFolder = state.currentFolderId == "root" &&
                        (isMixedCd || state.audioCdMetadata.isEnhancedCdExtra) &&
                        entry is DiscFolder &&
                        entry.name.uppercase() in setOf("DATA", "AUDIO_TRACKS", "EXTRAS_DATA")
                    val canDragEntry = !(isAudioCd && !state.audioCdMetadata.isEnhancedCdExtra) && !isProtectedContainerFolder

                    val rowZoneKey = "entry_folder_${entry.id}"
                    val canAcceptDrop = entry is DiscFolder &&
                        (draggingEntry?.let { isValidDropDestination(it, entry.id) } ?: false)
                    val isDropTargetHovered = canAcceptDrop && hoveredDropTarget?.folderId == entry.id

                    if (entry is DiscFolder) {
                        DisposableEffect(rowZoneKey) {
                            onDispose { dropZones.remove(rowZoneKey) }
                        }
                    }

                    DiscEntryRow(
                        entry = entry,
                        trackNumber = seqTrackNumber,
                        trackMeta = trackMeta,
                        isAudioCd = isAudioCd && !state.audioCdMetadata.isEnhancedCdExtra,
                        canReorder = isAudioEntry && state.searchQuery.isBlank(),
                        canMoveUp = entriesToShow.take(idx).any { it is DiscFile } || (!isAudioEntry && idx > 0),
                        canMoveDown = idx < entriesToShow.lastIndex,
                        canDragMove = canDragEntry,
                        isBeingDragged = draggingEntry?.id == entry.id,
                        isDropTargetHovered = isDropTargetHovered,
                        onFolderBoundsChanged = { bounds ->
                            if (entry is DiscFolder) {
                                dropZones[rowZoneKey] = DropZoneTarget(
                                    folderId = entry.id,
                                    label = entry.name,
                                    boundsInWindow = bounds,
                                    priority = 3
                                )
                            }
                        },
                        onDragStart = { startWindowOffset ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            draggingEntry = entry
                            dragPointerInWindow = startWindowOffset
                        },
                        onDragDelta = { delta ->
                            dragPointerInWindow += delta
                        },
                        onDragEnd = { finishInternalDrag() },
                        onDragCancel = { draggingEntry = null },
                        onMoveUp = { onMoveOrder(entry, -1) },
                        onMoveDown = { onMoveOrder(entry, 1) },
                        onOpenFolder = { if (entry is DiscFolder) onNavigateFolder(entry.id) },
                        onEditTrackMeta = if (isAudioEntry) {
                            { onEditTrackMeta(entry as DiscFile) }
                        } else null,
                        onOpenCdgLyrics = if (isAudioEntry) {
                            { onOpenCdgLyrics(entry as DiscFile) }
                        } else null,
                        onExportWav = if (entry is DiscFile && DiscFormatRules.isAudioTrackExtension(entry.extension)) {
                            { onExportWav(entry) }
                        } else null,
                        onRename = { onRename(entry) },
                        onMove = { onMove(entry) },
                        onInfo = { onInfo(entry) },
                        onRemove = { onRemove(entry) }
                    )
                }
            }
                }
            }
        }

        // Floating Drag Ghost Pill following pointer while dragging an entry
        val activeDrag = draggingEntry
        if (activeDrag != null) {
            val liftOffsetPx = with(density) { 42.dp.roundToPx() }
            val localX = (dragPointerInWindow.x - containerOriginInWindow.x).roundToInt()
            val localY = (dragPointerInWindow.y - containerOriginInWindow.y).roundToInt() - liftOffsetPx
            val activeTarget = hoveredDropTarget
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (activeTarget != null) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
                contentColor = if (activeTarget != null) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                shadowElevation = 10.dp,
                modifier = Modifier
                    .zIndex(20f)
                    .offset { IntOffset((localX - 110).coerceAtLeast(8), localY.coerceAtLeast(8)) }
                    .widthIn(min = 180.dp, max = 280.dp)
                    .testTag("author_drag_ghost_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (activeDrag is DiscFolder) Icons.Filled.Folder else Icons.AutoMirrored.Filled.InsertDriveFile,
                        contentDescription = null,
                        tint = if (activeDrag is DiscFolder) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = activeDrag.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                activeTarget?.folderId == state.rootFolder.id -> "Move to Root Optical Disc (/)"
                                activeTarget != null -> "Drop into \"${activeTarget.label}\""
                                else -> "Drag onto folder or Root (/)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (activeTarget != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private data class DropZoneTarget(
    val folderId: String,
    val label: String,
    val boundsInWindow: Rect,
    val priority: Int
)

@Composable
private fun DiscEntryRow(
    entry: DiscEntry,
    trackNumber: Int?,
    trackMeta: AudioTrackMetadata?,
    isAudioCd: Boolean,
    canReorder: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    canDragMove: Boolean,
    isBeingDragged: Boolean,
    isDropTargetHovered: Boolean,
    onFolderBoundsChanged: (Rect) -> Unit,
    onDragStart: (Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onOpenFolder: () -> Unit,
    onEditTrackMeta: (() -> Unit)?,
    onOpenCdgLyrics: (() -> Unit)? = null,
    onExportWav: (() -> Unit)?,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onInfo: () -> Unit,
    onRemove: () -> Unit
) {
    val strings = LocalAppStrings.current
    val a = strings.author
    var menuExpanded by remember { mutableStateOf(false) }
    var rowCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var handleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("author_entry_row_${entry.id}")
            .onGloballyPositioned { coords ->
                rowCoords = coords
                if (coords.isAttached && entry is DiscFolder) {
                    onFolderBoundsChanged(coords.boundsInWindow())
                }
            }
            .graphicsLayer {
                alpha = if (isBeingDragged) 0.42f else 1f
            }
            .then(
                if (isDropTargetHovered) {
                    Modifier.border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.medium)
                } else Modifier
            )
            .then(
                if (canDragMove) {
                    Modifier.pointerInput(entry.id) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { localOffset ->
                                val coords = rowCoords
                                val winPos = if (coords != null && coords.isAttached) {
                                    coords.localToWindow(localOffset)
                                } else {
                                    localOffset
                                }
                                onDragStart(winPos)
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                onDragDelta(dragAmount)
                            },
                            onDragEnd = onDragEnd,
                            onDragCancel = onDragCancel
                        )
                    }
                } else Modifier
            )
            .clickable { if (entry is DiscFolder) onOpenFolder() else onInfo() },
        colors = CardDefaults.cardColors(
            containerColor = if (isDropTargetHovered) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (canDragMove) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("author_drag_handle_${entry.id}")
                        .onGloballyPositioned { coords ->
                            handleCoords = coords
                        }
                        .pointerInput(entry.id) {
                            detectDragGestures(
                                onDragStart = { localOffset ->
                                    val coords = handleCoords
                                    val winPos = if (coords != null && coords.isAttached) {
                                        coords.localToWindow(localOffset)
                                    } else {
                                        localOffset
                                    }
                                    onDragStart(winPos)
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    onDragDelta(dragAmount)
                                },
                                onDragEnd = onDragEnd,
                                onDragCancel = onDragCancel
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.DragIndicator,
                        contentDescription = "Drag to move ${entry.name}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                imageVector = when {
                    entry is DiscFolder -> Icons.Filled.Folder
                    entry is DiscFile && DiscFormatRules.isAudioTrackExtension(entry.extension) -> Icons.Filled.AudioFile
                    else -> Icons.AutoMirrored.Filled.InsertDriveFile
                },
                contentDescription = entry.name,
                tint = if (entry is DiscFolder) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                val displayTitle = trackMeta?.title?.takeIf { it.isNotBlank() } ?: entry.name
                Text(
                    text = if (trackNumber != null) "Track %02d • %s".format(trackNumber, displayTitle) else entry.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = when (entry) {
                    is DiscFolder -> if (isDropTargetHovered) {
                        "Release to drop into ${entry.name}"
                    } else {
                        "${entry.children.size} ${a.itemsUnit} • ${CapacityCalculator.formatBytes(DiscTreeManager.computeFolderSize(entry))}"
                    }
                    is DiscFile -> {
                        val extLabel = entry.extension.ifBlank { "FILE" }
                        val estMsf = if (trackNumber != null) {
                            " • ~${AudioCdEngine.formatCdMsf(AudioCdEngine.estimateAudioCdTrackSectors(entry)).substringBeforeLast(':')}"
                        } else ""
                        val audioTag = when {
                            trackNumber != null && DiscFormatRules.isWavExtension(entry.extension) -> " • 16-bit WAV ready"
                            trackNumber != null && DiscFormatRules.isAudioTrackExtension(entry.extension) -> " • Auto-converts to 16-bit WAV PCM"
                            else -> ""
                        }
                        val metaFlags = buildList {
                            trackMeta?.performer?.takeIf { it.isNotBlank() }?.let { add(it) }
                            trackMeta?.isrc?.takeIf { it.isNotBlank() }?.let { add("ISRC:$it") }
                            if (trackMeta != null && trackMeta.flags.isNotEmpty()) {
                                add("FLAGS:${trackMeta.flags.joinToString(",") { it.code }}")
                            }
                            trackMeta?.pregapMsf?.takeIf { it.isNotBlank() }?.let { add("PREGAP $it") }
                            if (trackMeta?.cdgEnabled == true && trackMeta.cdgLyricsText.isNotBlank()) {
                                add("CD+G Lyrics")
                            }
                        }.joinToString(" • ")
                        val extra = if (metaFlags.isNotBlank()) " • $metaFlags" else ""
                        "$extLabel • ${CapacityCalculator.formatBytes(entry.source.sizeBytes)}$estMsf$audioTag$extra"
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isDropTargetHovered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (canReorder) {
                IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                    Icon(Icons.Filled.ArrowUpward, contentDescription = "Move track up", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                    Icon(Icons.Filled.ArrowDownward, contentDescription = "Move track down", modifier = Modifier.size(18.dp))
                }
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Item actions")
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    onEditTrackMeta?.let { editMeta ->
                        DropdownMenuItem(
                            text = { Text(a.menuMetadataSubcodes) },
                            leadingIcon = { Icon(Icons.Filled.EditNote, contentDescription = null) },
                            onClick = { menuExpanded = false; editMeta() }
                        )
                    }
                    onOpenCdgLyrics?.let { openCdg ->
                        DropdownMenuItem(
                            text = { Text("CD+G Lyrics (.lrc / .txt)") },
                            leadingIcon = { Icon(Icons.Filled.Lyrics, contentDescription = null) },
                            onClick = { menuExpanded = false; openCdg() }
                        )
                    }
                    onExportWav?.let { exportAction ->
                        DropdownMenuItem(
                            text = { Text(a.menuConvertWav) },
                            leadingIcon = { Icon(Icons.Filled.Transform, contentDescription = null) },
                            onClick = { menuExpanded = false; exportAction() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(a.menuRename) },
                        leadingIcon = { Icon(Icons.Filled.DriveFileRenameOutline, contentDescription = null) },
                        onClick = { menuExpanded = false; onRename() }
                    )
                    if (!isAudioCd) {
                        DropdownMenuItem(
                            text = { Text(a.menuMoveToFolder) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null) },
                            onClick = { menuExpanded = false; onMove() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(a.menuFileInfo) },
                        leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) },
                        onClick = { menuExpanded = false; onInfo() }
                    )
                    DropdownMenuItem(
                        text = { Text(a.menuRemove) },
                        leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                        onClick = { menuExpanded = false; onRemove() }
                    )
                }
            }
        }
    }
}

@Composable
private fun FilesystemMetadataTab(
    state: DiscProjectUiState,
    onProjectNameChange: (String) -> Unit,
    onVolumeLabelChange: (String) -> Unit,
    onSystemIdChange: (String) -> Unit,
    onPublisherIdChange: (String) -> Unit,
    onApplicationIdChange: (String) -> Unit,
    onSelectFsPreset: (FileSystemPreset) -> Unit,
    onSelectIsoLevel: (Iso9660Level) -> Unit,
    onToggleJoliet: (Boolean) -> Unit,
    onToggleRockRidge: (Boolean) -> Unit,
    onToggleUdf: (Boolean) -> Unit,
    onSelectUdfRevision: (UdfRevision) -> Unit,
    onToggleCopyProtection: (Boolean) -> Unit,
    onSelectOutputFormat: (OutputImageFormat) -> Unit,
    onToggleLegacyVcdFiles: (Boolean) -> Unit,
    onOpenAudioDiscMetadata: () -> Unit,
    onNavigateTemplates: () -> Unit
) {
    val a = LocalAppStrings.current.author
    val barPadding = LocalContentBarPadding.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                start = 16.dp,
                top = 16.dp,
                end = 16.dp,
                bottom = barPadding.calculateBottomPadding() + 16.dp
            ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (state.capacityConfig.sectorMode == SectorMode.AUDIO_2352 || state.isMixedAudioDataProject) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(a.audioCdMetadataSubcodesTitle, style = MaterialTheme.typography.titleMedium)
                        FilledTonalButton(
                            onClick = onOpenAudioDiscMetadata,
                            modifier = Modifier.testTag("edit_audio_disc_metadata_button")
                        ) {
                            Text(a.editMetadataButton)
                        }
                    }
                    Text(
                        "Album: ${state.audioCdMetadata.albumTitle.ifBlank { state.projectName }} • Performer: ${state.audioCdMetadata.albumPerformer.ifBlank { "Various Artists" }}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "Genre: ${state.audioCdMetadata.genre.ifBlank { "Audio CD" }} • Catalog: ${state.audioCdMetadata.catalogMcn.ifBlank { "None" }} • DiscID: ${state.audioCdMetadata.discId.ifBlank { "None" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(a.volumeProjectMetadata, style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = onNavigateTemplates) {
                Text(a.changeTemplate)
            }
        }

        OutlinedTextField(
            value = state.projectName,
            onValueChange = onProjectNameChange,
            label = { Text(a.projectNameLabel) },
            modifier = Modifier.fillMaxWidth().testTag("project_name_input"),
            singleLine = true
        )

        OutlinedTextField(
            value = state.metadata.volumeLabel,
            onValueChange = onVolumeLabelChange,
            label = { Text(a.volumeLabelField) },
            modifier = Modifier.fillMaxWidth().testTag("volume_label_input"),
            singleLine = true
        )

        OutlinedTextField(
            value = state.metadata.systemId,
            onValueChange = onSystemIdChange,
            label = { Text(a.systemIdLabel) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        OutlinedTextField(
            value = state.metadata.publisherId,
            onValueChange = onPublisherIdChange,
            label = { Text(a.publisherIdLabel) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        OutlinedTextField(
            value = state.metadata.applicationId,
            onValueChange = onApplicationIdChange,
            label = { Text(a.applicationIdLabel) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        HorizontalDivider()
        Text(a.filesystemArchitecture, style = MaterialTheme.typography.titleMedium)

        FileSystemPreset.entries.forEach { preset ->
            val selected = state.fsConfig.preset == preset
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectFsPreset(preset) }
                    .testTag("fs_preset_${preset.name.lowercase()}"),
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainer
                )
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RadioButton(selected = selected, onClick = { onSelectFsPreset(preset) })
                    Column {
                        Text(preset.displayName, style = MaterialTheme.typography.titleSmall)
                        Text(a.presetDescriptions[preset] ?: preset.description, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        if (state.fsConfig.usesIso9660) {
            Text(a.isoLevelExtensions, style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Iso9660Level.entries.forEach { lvl ->
                    FilterChip(
                        selected = state.fsConfig.isoLevel == lvl,
                        onClick = { onSelectIsoLevel(lvl) },
                        label = { Text(lvl.label) }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(a.jolietExtensionToggle, style = MaterialTheme.typography.bodyMedium)
                Switch(checked = state.fsConfig.usesJoliet, onCheckedChange = onToggleJoliet)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(a.rockRidgeExtensionToggle, style = MaterialTheme.typography.bodyMedium)
                Switch(checked = state.fsConfig.includeRockRidge, onCheckedChange = onToggleRockRidge)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(a.includeUdfToggle, style = MaterialTheme.typography.bodyMedium)
            Switch(checked = state.fsConfig.usesUdf, onCheckedChange = onToggleUdf)
        }

        if (state.fsConfig.usesUdf) {
            Text(a.udfRevisionTitle, style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UdfRevision.entries.forEach { rev ->
                    FilterChip(
                        selected = state.fsConfig.udfRevision == rev,
                        onClick = { onSelectUdfRevision(rev) },
                        label = { Text(rev.label) }
                    )
                }
            }
        }

        if (state.capacityConfig.sectorMode != SectorMode.AUDIO_2352) {
            HorizontalDivider()
            CopyProtectionCard(
                enabled = state.fsConfig.copyProtectionEnabled,
                outputFormat = state.fsConfig.outputFormat,
                onToggle = onToggleCopyProtection,
                onSwitchToBinCue = { onSelectOutputFormat(OutputImageFormat.BIN_CUE) },
                testTagPrefix = "fs"
            )
        }

        if (state.activeTemplate?.supportsLegacyAutorunToggle == true) {
            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(a.preserveLegacyAutorunTitle, style = MaterialTheme.typography.titleSmall)
                    Text(
                        a.preserveLegacyAutorunDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = state.preserveLegacyVcdFiles,
                    onCheckedChange = onToggleLegacyVcdFiles
                )
            }
        }
    }
}

@Composable
private fun BootAndOutputTab(
    state: DiscProjectUiState,
    onSelectOutputFormat: (OutputImageFormat) -> Unit,
    onSelectIsoFilesystemOutput: (FileSystemPreset, Boolean, Boolean, Boolean, UdfRevision) -> Unit,
    onSelectSectorMode: (SectorMode) -> Unit,
    onToggleCopyProtection: (Boolean) -> Unit,
    onCueSheetChange: (String) -> Unit,
    onRegenerateCue: () -> Unit,
    onLoadCueFile: () -> Unit,
    onSaveCueFile: () -> Unit,
    onToggleBootable: (Boolean) -> Unit,
    onSelectBootEmulation: (BootEmulationType) -> Unit,
    onSelectBootPlatform: (BootPlatform) -> Unit,
    onToggleBootInfoTable: (Boolean) -> Unit,
    onSectorsToLoadChange: (Int) -> Unit,
    onLoadSegmentChange: (Int) -> Unit,
    onPickBootImage: () -> Unit,
    onPickSecondaryEfiImage: () -> Unit,
    onClearSecondaryEfiImage: () -> Unit,
    onNavigateFloppyCreator: () -> Unit,
    onAttachWorkspaceFileAsBoot: (DiscFile) -> Unit,
    onNavigateCapacity: () -> Unit
) {
    val a = LocalAppStrings.current.author
    val barPadding = LocalContentBarPadding.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                start = 16.dp,
                top = 16.dp,
                end = 16.dp,
                bottom = barPadding.calculateBottomPadding() + 16.dp
            ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(a.outputContainerFormat, style = MaterialTheme.typography.titleMedium)

        Text(
            text = a.outputCategoryFilesystem,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        val isIsoOut = state.fsConfig.outputFormat == OutputImageFormat.ISO
        val isoProfiles = listOf(
            Triple(
                "ISO 9660 (.iso)",
                a.outputIso9660Desc,
                isIsoOut && state.fsConfig.usesIso9660 && !state.fsConfig.usesJoliet && !state.fsConfig.includeRockRidge && !state.fsConfig.usesUdf
            ) to {
                onSelectIsoFilesystemOutput(FileSystemPreset.ISO_9660, false, false, false, UdfRevision.REV_1_02)
            },
            Triple(
                "ISO 9660 + Joliet (.iso)",
                a.outputIsoJolietDesc,
                isIsoOut && state.fsConfig.usesIso9660 && state.fsConfig.usesJoliet && !state.fsConfig.includeRockRidge && !state.fsConfig.usesUdf
            ) to {
                onSelectIsoFilesystemOutput(FileSystemPreset.ISO_9660_JOLIET, true, false, false, UdfRevision.REV_1_02)
            },
            Triple(
                "ISO 9660 + Rock Ridge (.iso)",
                a.outputIsoRockRidgeDesc,
                isIsoOut && state.fsConfig.usesIso9660 && state.fsConfig.includeRockRidge && !state.fsConfig.usesUdf
            ) to {
                onSelectIsoFilesystemOutput(FileSystemPreset.ISO_9660_JOLIET, false, true, false, UdfRevision.REV_1_02)
            },
            Triple(
                "UDF (.iso)",
                a.outputUdfDesc,
                isIsoOut && !state.fsConfig.usesIso9660 && state.fsConfig.usesUdf
            ) to {
                val targetUdf = if (state.fsConfig.usesUdf) state.fsConfig.udfRevision else UdfRevision.REV_2_01
                onSelectIsoFilesystemOutput(FileSystemPreset.UDF_ONLY, false, false, true, targetUdf)
            },
            Triple(
                "ISO 9660 + UDF Bridge (.iso)",
                a.outputIsoUdfBridgeDesc,
                isIsoOut && state.fsConfig.usesIso9660 && state.fsConfig.usesUdf
            ) to {
                val targetUdf = if (state.fsConfig.usesUdf) state.fsConfig.udfRevision else UdfRevision.REV_1_02
                onSelectIsoFilesystemOutput(FileSystemPreset.ISO_9660_UDF, false, false, true, targetUdf)
            }
        )
        isoProfiles.forEachIndexed { idx, (meta, onPick) ->
            val (title, desc, selected) = meta
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPick() }
                    .testTag("output_fs_profile_$idx"),
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainer
                )
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = selected,
                        onClick = onPick,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                    Column {
                        Text(title, style = MaterialTheme.typography.titleSmall)
                        Text(desc, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        HorizontalDivider()
        Text(
            text = a.outputCategoryContainerRaw,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        OutputImageFormat.entries.forEach { fmt ->
            val selected = state.fsConfig.outputFormat == fmt
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectOutputFormat(fmt) }
                    .testTag("output_format_${fmt.name.lowercase()}"),
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainer
                )
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = selected,
                        onClick = { onSelectOutputFormat(fmt) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                    Column {
                        Text(fmt.label, style = MaterialTheme.typography.titleSmall)
                        Text(
                            a.outputFormatDescription(fmt),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        val isMultiTrackAudioProject = state.capacityConfig.sectorMode == SectorMode.AUDIO_2352 ||
            state.activeTemplate?.id == DiscTemplateId.AUDIO_CD ||
            state.isMixedAudioDataProject
        if (isMultiTrackAudioProject && !state.fsConfig.outputFormat.isRaw2352 && state.fsConfig.outputFormat != OutputImageFormat.NRG) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = LaserWarning.copy(alpha = 0.16f),
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.testTag("audio_iso_warning_card")
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(a.audioDataIsoWarning, style = MaterialTheme.typography.bodySmall)
                    FilledTonalButton(
                        onClick = { onSelectOutputFormat(OutputImageFormat.BIN_CUE) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("audio_switch_bincue_button")
                    ) {
                        Text(a.switchToBinCueButton)
                    }
                }
            }
        }

        if (state.capacityConfig.sectorMode != SectorMode.AUDIO_2352) {
            CopyProtectionCard(
                enabled = state.fsConfig.copyProtectionEnabled,
                outputFormat = state.fsConfig.outputFormat,
                onToggle = onToggleCopyProtection,
                onSwitchToBinCue = { onSelectOutputFormat(OutputImageFormat.BIN_CUE) },
                testTagPrefix = "output"
            )
        }

        val showRawSectorOptions = state.fsConfig.outputFormat.isRaw2352 || state.fsConfig.outputFormat == OutputImageFormat.NRG
        AnimatedVisibility(visible = showRawSectorOptions) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(a.binCueTrackMode, style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SectorMode.entries.forEach { mode ->
                        FilterChip(
                            selected = state.capacityConfig.sectorMode == mode,
                            onClick = { onSelectSectorMode(mode) },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("sector_mode_${mode.name.lowercase()}")
                        )
                    }
                }

                AnimatedVisibility(visible = state.fsConfig.outputFormat.hasSidecarSheet) {
                    val activeFmt = state.fsConfig.outputFormat
                    val sidecarUpper = (activeFmt.sidecarExtension ?: "cue").uppercase()
                    var sheetDraft by remember(activeFmt) { mutableStateOf(state.cueSheetText) }
                    LaunchedEffect(state.cueSheetText) {
                        if (state.cueSheetText != sheetDraft) {
                            sheetDraft = state.cueSheetText
                        }
                    }
                    var sheetIssues by remember(activeFmt) { mutableStateOf<List<String>>(emptyList()) }
                    LaunchedEffect(sheetDraft, activeFmt) {
                        delay(180L)
                        sheetIssues = if (sheetDraft.isBlank()) {
                            emptyList()
                        } else {
                            when (activeFmt) {
                                OutputImageFormat.CCD_BIN -> CcdCueSheetParser.validateCcdSheet(sheetDraft)
                                OutputImageFormat.TOC_BIN -> OpticalContainerCodec.validateTocSheet(sheetDraft)
                                OutputImageFormat.MDF_MDS -> CcdCueSheetParser.validateMdsSheet(sheetDraft)
                                else -> AudioCdEngine.validateCueSheet(sheetDraft)
                            }
                        }
                    }

                    val sheetPlaceholder = when (activeFmt) {
                        OutputImageFormat.TOC_BIN -> "CD_DA\nTRACK AUDIO\nFILE \"disc_image.bin\" 0"
                        OutputImageFormat.CCD_BIN -> "[CloneCD]\nVersion=3\n\n[Disc]\nTocEntries=1\nSessions=1"
                        OutputImageFormat.MDF_MDS -> "[Alcohol120-MDS]\nVersion=1.4\nImage=disc_image.mdf\n\n[TRACK 01]\nMode=MODE1_RAW"
                        else -> "FILE \"disc_image.bin\" BINARY\n  TRACK 01 AUDIO\n    INDEX 01 00:00:00"
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                        modifier = Modifier.testTag("sheet_editor_card")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(a.sheetEditorTitle(sidecarUpper), style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        if (sheetIssues.isEmpty()) a.sheetSyntaxValidLabel(activeFmt.primaryPlusSidecarLabel)
                                        else "${sheetIssues.size}: ${sheetIssues.first()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (sheetIssues.isEmpty()) LaserSuccess else LaserWarning
                                    )
                                }
                                Icon(
                                    imageVector = if (sheetIssues.isEmpty()) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                    contentDescription = null,
                                    tint = if (sheetIssues.isEmpty()) LaserSuccess else LaserWarning
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = onRegenerateCue,
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("sync_cue_button")
                                ) {
                                    Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(a.syncTracks)
                                }
                                OutlinedButton(
                                    onClick = onLoadCueFile,
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("load_cue_button")
                                ) {
                                    Icon(Icons.Filled.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(a.loadSheetLabel(sidecarUpper))
                                }
                                OutlinedButton(
                                    onClick = onSaveCueFile,
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("save_cue_button")
                                ) {
                                    Icon(Icons.Filled.SaveAs, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(a.saveSheetLabel(sidecarUpper))
                                }
                            }

                            OutlinedTextField(
                                value = sheetDraft,
                                onValueChange = { updated ->
                                    sheetDraft = updated
                                    onCueSheetChange(updated)
                                },
                                label = { Text(a.sheetScriptLabel(sidecarUpper)) },
                                placeholder = { Text(sheetPlaceholder) },
                                minLines = 6,
                                maxLines = 14,
                                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("cue_sheet_editor_input")
                            )
                        }
                    }
                }
            }
        }

        val isAudioCdMode = state.capacityConfig.sectorMode == SectorMode.AUDIO_2352 ||
            state.activeTemplate?.id == DiscTemplateId.AUDIO_CD

        if (isAudioCdMode) {
            HorizontalDivider()
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.testTag("audio_cd_no_boot_notice")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        a.audioCdNoBootNotice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(a.elToritoBootableDisc, style = MaterialTheme.typography.titleMedium)
                    Text(
                        a.elToritoDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = state.bootConfig.enabled,
                    onCheckedChange = onToggleBootable,
                    enabled = state.fsConfig.usesIso9660
                )
            }

            AnimatedVisibility(visible = state.bootConfig.enabled && state.fsConfig.usesIso9660) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onPickBootImage,
                        modifier = Modifier.fillMaxWidth().testTag("pick_boot_image_button")
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (state.bootConfig.bootImageSource != null) {
                                "${state.bootConfig.bootImageName} (${CapacityCalculator.formatBytes(state.bootConfig.bootImageSize)})"
                            } else {
                                a.selectBootImage
                            }
                        )
                    }

                    if (state.bootConfig.bootImageSource == null) {
                        val candidateBootFiles = remember(state.rootFolder) {
                            val candidates = mutableListOf<DiscFile>()
                            fun walk(f: DiscFolder) {
                                f.children.forEach { entry ->
                                    when (entry) {
                                        is DiscFile -> if (entry.extension.uppercase() in setOf("IMG", "IMA", "IMZ", "BIF", "BIN", "EFI")) {
                                            candidates.add(entry)
                                        }
                                        is DiscFolder -> walk(entry)
                                    }
                                }
                            }
                            walk(state.rootFolder)
                            candidates.take(3)
                        }
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = LaserWarning.copy(alpha = 0.14f),
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    a.noBootImageAttached,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilledTonalButton(
                                        onClick = onNavigateFloppyCreator,
                                        modifier = Modifier.testTag("boot_open_floppy_creator_button")
                                    ) {
                                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(a.openFloppyCreator)
                                    }
                                    candidateBootFiles.forEach { cand ->
                                        OutlinedButton(onClick = { onAttachWorkspaceFileAsBoot(cand) }) {
                                            Text(cand.name)
                                        }
                                    }
                                }
                            }
                        }
                    }

                Text(a.bootPlatformTitle, style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BootPlatform.entries.forEach { platform ->
                        FilterChip(
                            selected = state.bootConfig.platform == platform,
                            onClick = { onSelectBootPlatform(platform) },
                            label = { Text(platform.label) }
                        )
                    }
                }

                Text(a.emulationModeTitle, style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BootEmulationType.entries.forEach { emu ->
                        FilterChip(
                            selected = state.bootConfig.emulationType == emu,
                            onClick = { onSelectBootEmulation(emu) },
                            label = { Text(emu.label) },
                            modifier = Modifier.testTag("boot_emu_${emu.name.lowercase()}")
                        )
                    }
                }

                if (state.bootConfig.emulationType == BootEmulationType.NO_EMULATION &&
                    state.bootConfig.platform == BootPlatform.X86_BIOS
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(a.patchBootInfoTable, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                a.patchBootInfoDesc,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.bootConfig.patchBootInfoTable,
                            onCheckedChange = onToggleBootInfoTable,
                            modifier = Modifier.testTag("boot_info_table_switch")
                        )
                    }
                }

                if (state.bootConfig.emulationType == BootEmulationType.NO_EMULATION) {
                    var sectorsInput by remember(state.bootConfig.sectorsToLoad) {
                        mutableStateOf(state.bootConfig.sectorsToLoad.toString())
                    }
                    var segInput by remember(state.bootConfig.loadSegment) {
                        mutableStateOf("%04X".format(state.bootConfig.loadSegment))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = sectorsInput,
                            onValueChange = { raw ->
                                val filtered = raw.filter { it.isDigit() }.take(5)
                                sectorsInput = filtered
                                filtered.toIntOrNull()?.let { v ->
                                    if (v in 1..65535) onSectorsToLoadChange(v)
                                }
                            },
                            label = { Text(a.sectorsToLoadLabel) },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("boot_sectors_input")
                        )
                        OutlinedTextField(
                            value = segInput,
                            onValueChange = { raw ->
                                val filtered = raw.uppercase().filter { it in '0'..'9' || it in 'A'..'F' }.take(4)
                                segInput = filtered
                                filtered.toIntOrNull(16)?.let { onLoadSegmentChange(it) }
                            },
                            label = { Text(a.loadSegmentLabel) },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("boot_segment_input")
                        )
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = "El Torito ${state.bootConfig.emulationType.label}: Initial boot load = 1 sector (512 B) to 0x%04X; BIOS INT 13h serves remaining disk sectors."
                                .format(state.bootConfig.loadSegment),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (state.bootConfig.platform == BootPlatform.X86_BIOS) {
                    HorizontalDivider()
                    Text(a.dualBiosUefiTitle, style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onPickSecondaryEfiImage,
                            modifier = Modifier.weight(1f).testTag("pick_secondary_efi_button")
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (state.bootConfig.secondaryEfiSource != null) {
                                    "UEFI: ${state.bootConfig.secondaryEfiName} (${CapacityCalculator.formatBytes(state.bootConfig.secondaryEfiSize)})"
                                } else {
                                    a.addSecondaryEfi
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (state.bootConfig.secondaryEfiSource != null) {
                            IconButton(onClick = onClearSecondaryEfiImage) {
                                Icon(Icons.Filled.Clear, contentDescription = a.menuRemove)
                            }
                        }
                    }
                }
            }
        }
    }

        HorizontalDivider()
        OutlinedButton(onClick = onNavigateCapacity, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Tune, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("${a.configureCapacityPadding} (${state.capacityConfig.mediaPreset.displayName})")
        }
    }
}

@Composable
private fun AudioCdDiscMetadataDialog(
    initial: AudioCdDiscMetadata,
    suggestedDiscId: String = "",
    onDismiss: () -> Unit,
    onSave: (AudioCdDiscMetadata) -> Unit
) {
    var albumTitle by remember(initial) { mutableStateOf(initial.albumTitle) }
    var albumPerformer by remember(initial) { mutableStateOf(initial.albumPerformer) }
    var songwriter by remember(initial) { mutableStateOf(initial.songwriter) }
    var composer by remember(initial) { mutableStateOf(initial.composer) }
    var arranger by remember(initial) { mutableStateOf(initial.arranger) }
    var message by remember(initial) { mutableStateOf(initial.message) }
    var genre by remember(initial) { mutableStateOf(initial.genre) }
    var date by remember(initial) { mutableStateOf(initial.date) }
    var catalogMcn by remember(initial) { mutableStateOf(initial.catalogMcn) }
    var discId by remember(initial) { mutableStateOf(initial.discId) }
    var comment by remember(initial) { mutableStateOf(initial.comment) }

    val a = LocalAppStrings.current.author

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Audio CD Metadata & Subcodes") },
        text = {
            ApplyWindowBackdropBlur()
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = albumTitle,
                    onValueChange = { albumTitle = it },
                    label = { Text("Album Title (TITLE)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("audio_meta_album_title")
                )
                OutlinedTextField(
                    value = albumPerformer,
                    onValueChange = { albumPerformer = it },
                    label = { Text("Album Performer / Artist (PERFORMER)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("audio_meta_album_performer")
                )
                OutlinedTextField(
                    value = songwriter,
                    onValueChange = { songwriter = it },
                    label = { Text("Songwriter (SONGWRITER)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = composer,
                    onValueChange = { composer = it },
                    label = { Text(a.composerLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = arranger,
                    onValueChange = { arranger = it },
                    label = { Text(a.arrangerLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = genre,
                        onValueChange = { genre = it },
                        label = { Text("Genre") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = date,
                        onValueChange = { date = it },
                        label = { Text("Year / Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = catalogMcn,
                    onValueChange = { catalogMcn = it.filter { c -> c.isDigit() }.take(13) },
                    label = { Text("Media Catalog Number / UPC (13 digits)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = discId,
                        onValueChange = { discId = it.uppercase().take(8) },
                        label = { Text("CDDB Disc ID (REM DISCID)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    if (suggestedDiscId.isNotBlank()) {
                        FilledTonalButton(
                            onClick = { discId = suggestedDiscId },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("auto_generate_disc_id_button")
                        ) {
                            Text(a.autoGenerateDiscId)
                        }
                    }
                }
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text("REM COMMENT") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text(a.messageLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        AudioCdDiscMetadata(
                            albumTitle = albumTitle,
                            albumPerformer = albumPerformer,
                            songwriter = songwriter,
                            composer = composer,
                            arranger = arranger,
                            message = message,
                            genre = genre,
                            date = date,
                            catalogMcn = catalogMcn,
                            discId = discId,
                            comment = comment,
                            isEnhancedCdExtra = initial.isEnhancedCdExtra
                        )
                    )
                },
                modifier = Modifier.testTag("save_audio_disc_metadata_button")
            ) { Text(a.saveVerb) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(a.cancelVerb) }
        }
    )
}

@Composable
private fun AudioTrackMetadataDialog(
    trackFilename: String,
    initial: AudioTrackMetadata,
    onOpenCdgLyrics: () -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (AudioTrackMetadata) -> Unit
) {
    var title by remember(initial) { mutableStateOf(initial.title) }
    var performer by remember(initial) { mutableStateOf(initial.performer) }
    var songwriter by remember(initial) { mutableStateOf(initial.songwriter) }
    var isrc by remember(initial) { mutableStateOf(initial.isrc) }
    var flags by remember(initial) { mutableStateOf(initial.flags) }
    var pregap by remember(initial) { mutableStateOf(initial.pregapMsf) }
    var postgap by remember(initial) { mutableStateOf(initial.postgapMsf) }
    var index00Frames by remember(initial) { mutableStateOf(initial.index00PauseFrames.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Track Subcodes & Metadata") },
        text = {
            ApplyWindowBackdropBlur()
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    trackFilename,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Track Title (CD-Text TITLE)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("track_meta_title_input")
                )
                OutlinedTextField(
                    value = performer,
                    onValueChange = { performer = it },
                    label = { Text("Track Performer (PERFORMER)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = songwriter,
                    onValueChange = { songwriter = it },
                    label = { Text("Track Songwriter (SONGWRITER)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = isrc,
                    onValueChange = { isrc = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(12) },
                    label = { Text("ISRC (12 chars, e.g. USRC17607839)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("track_meta_isrc_input")
                )
                Text("Subcode FLAGS (Q-Channel)", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CueSubcodeFlag.entries.forEach { flag ->
                        val selected = flag in flags
                        FilterChip(
                            selected = selected,
                            onClick = {
                                flags = if (selected) flags - flag else flags + flag
                            },
                            label = { Text(flag.code) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pregap,
                        onValueChange = { pregap = it },
                        label = { Text("PREGAP (MM:SS:FF)") },
                        placeholder = { Text("00:02:00") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = postgap,
                        onValueChange = { postgap = it },
                        label = { Text("POSTGAP (MM:SS:FF)") },
                        placeholder = { Text("00:02:00") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = index00Frames,
                    onValueChange = { index00Frames = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("INDEX 00 Pre-gap Pause (CD Frames, 75 = 1s)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FilledTonalButton(
                    onClick = onOpenCdgLyrics,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("track_meta_open_cdg_button")
                ) {
                    Icon(Icons.Filled.Lyrics, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (initial.cdgEnabled && initial.cdgLyricsText.isNotBlank())
                            "Edit CD+G Lyrics (.LRC / .TXT Attached)"
                        else
                            "Add CD+G Graphics & Lyrics (.lrc / .txt)"
                    )
                }
            }
        },
        confirmButton = {
            val a = LocalAppStrings.current.author
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            title = title,
                            performer = performer,
                            songwriter = songwriter,
                            isrc = isrc,
                            flags = flags,
                            pregapMsf = pregap,
                            postgapMsf = postgap,
                            index00PauseFrames = index00Frames.toLongOrNull() ?: 0L
                        )
                    )
                },
                modifier = Modifier.testTag("save_track_metadata_button")
            ) { Text(a.applyVerb) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(LocalAppStrings.current.author.cancelVerb) }
        }
    )
}

@Composable
private fun AuthorCompressionRatioCard(
    estimate: DiscCompressionEstimate,
    onSetManualRatio: (Int?) -> Unit
) {
    val a = LocalAppStrings.current.author
    var manualInputText by remember(estimate.isManualOverride, estimate.manualRatioPercent) {
        mutableStateOf(
            (estimate.manualRatioPercent ?: estimate.compressionRatioPercent.roundToInt().coerceIn(1, 100)).toString()
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("author_compression_ratio_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                        imageVector = Icons.Filled.Compress,
                        contentDescription = a.compressionRatioTitle,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = a.compressionRatioTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (estimate.isManualOverride) a.manualTargetOverride else a.autoContentBased,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                val badgeText = when {
                    estimate.isManualOverride ->
                        "${estimate.manualRatioPercent ?: estimate.compressionRatioPercent.roundToInt()}% (${a.manualBadgeSuffix})"
                    estimate.originalBytes > 0L ->
                        "${"%.0f".format(estimate.compressionRatioPercent)}% (${"%.0f".format(estimate.spaceSavingsPercent)}% ${a.savedSuffix})"
                    else -> a.autoAddFilesBadge
                }
                Surface(
                    color = if (estimate.isManualOverride) MaterialTheme.colorScheme.tertiaryContainer
                    else MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (estimate.isManualOverride) MaterialTheme.colorScheme.onTertiaryContainer
                        else MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("compression_ratio_percent_text")
                    )
                }
            }

            // Mode & Quick Ratio Presets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = !estimate.isManualOverride,
                    onClick = { onSetManualRatio(null) },
                    label = { Text(a.autoChip) },
                    modifier = Modifier.testTag("compression_ratio_auto_chip")
                )
                listOf(15, 35, 50, 75, 95).forEach { presetPct ->
                    FilterChip(
                        selected = estimate.isManualOverride && estimate.manualRatioPercent == presetPct,
                        onClick = { onSetManualRatio(presetPct) },
                        label = { Text("$presetPct%") },
                        modifier = Modifier.testTag("compression_ratio_preset_$presetPct")
                    )
                }
            }

            // Manual Percentage Slider & Numeric Control
            val activePercent = (estimate.manualRatioPercent
                ?: estimate.compressionRatioPercent.roundToInt().takeIf { estimate.originalBytes > 0L }
                ?: 70).coerceIn(1, 100)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Slider(
                    value = activePercent.toFloat(),
                    onValueChange = { value ->
                        val rounded = value.roundToInt().coerceIn(1, 100)
                        manualInputText = rounded.toString()
                        onSetManualRatio(rounded)
                    },
                    valueRange = 1f..100f,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("compression_ratio_slider")
                )
                OutlinedTextField(
                    value = manualInputText,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(3)
                        manualInputText = digits
                        digits.toIntOrNull()?.let { pct ->
                            if (pct in 1..100) {
                                onSetManualRatio(pct)
                            }
                        }
                    },
                    label = { Text(a.ratioPercentLabel) },
                    suffix = { Text("%") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .width(102.dp)
                        .testTag("compression_ratio_percent_input")
                )
            }

            if (estimate.originalBytes > 0L) {
                val ratioFraction = (estimate.compressionRatioPercent / 100f).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { ratioFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    color = if (estimate.spaceSavingsPercent >= 35f) LaserSuccess else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${a.payloadLabel}: ${CapacityCalculator.formatBytes(estimate.originalBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${a.estArchiveLabel}: ${CapacityCalculator.formatBytes(estimate.estimatedCompressedBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${a.compressibleLabel}: ${CapacityCalculator.formatBytes(estimate.compressibleBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = LaserSuccess
                    )
                    Text(
                        text = "${a.preCompressedLabel}: ${CapacityCalculator.formatBytes(estimate.incompressibleBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            val localizedNote = when {
                estimate.isManualOverride -> {
                    val pct = estimate.manualRatioPercent ?: estimate.compressionRatioPercent.roundToInt()
                    if (estimate.originalBytes > 0L) {
                        "${a.compressionManualPrefix} $pct% (${"%.0f".format(estimate.spaceSavingsPercent)}% ${a.compressionManualTargetApplied})"
                    } else {
                        "${a.compressionManualPrefix} $pct% (${(100 - pct).coerceAtLeast(0)}% ${a.compressionManualAddFilesSuffix})"
                    }
                }
                estimate.originalBytes == 0L -> a.compressionEmptyNote
                estimate.spaceSavingsPercent >= 45f -> a.compressionHighNote
                estimate.spaceSavingsPercent >= 15f -> a.compressionMixedNote
                else -> a.compressionLowNote
            }

            Text(
                text = localizedNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = a.compressionFooterNote,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CopyProtectionCard(
    enabled: Boolean,
    outputFormat: OutputImageFormat,
    onToggle: (Boolean) -> Unit,
    onSwitchToBinCue: () -> Unit,
    testTagPrefix: String
) {
    val a = LocalAppStrings.current.author
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_copy_protection_card"),
        colors = CardDefaults.cardColors(
            containerColor = if (enabled) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = if (enabled) MaterialTheme.colorScheme.onTertiaryContainer
            else MaterialTheme.colorScheme.onSurface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (enabled) Icons.Filled.Lock else Icons.Filled.LockOpen,
                        contentDescription = a.copyProtectionTitle,
                        tint = if (enabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "${a.copyProtectionTitle} (${if (enabled) a.onWord else a.offWord})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (enabled) a.copyProtectionActiveSub else a.copyProtectionInactiveSub,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag("${testTagPrefix}_copy_protection_switch")
                )
            }

            Text(
                text = a.copyProtectionDesc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            AnimatedVisibility(visible = enabled) {
                Surface(
                    color = if (!outputFormat.isRaw2352) LaserWarning.copy(alpha = 0.16f)
                    else LaserSuccess.copy(alpha = 0.14f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = MaterialTheme.shapes.small
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (!outputFormat.isRaw2352) {
                                a.copyProtectionIsoModeNote
                            } else {
                                a.copyProtectionBinCueNote
                            },
                            style = MaterialTheme.typography.labelSmall
                        )
                        if (!outputFormat.isRaw2352) {
                            OutlinedButton(
                                onClick = onSwitchToBinCue,
                                modifier = Modifier.testTag("${testTagPrefix}_switch_bincue_button")
                            ) {
                                Text(a.switchToBinCueButton)
                            }
                        }
                    }
                }
            }
        }
    }
}


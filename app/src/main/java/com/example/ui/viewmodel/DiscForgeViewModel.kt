package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.engine.*
import com.example.model.*
import com.example.storage.AppSettings
import com.example.storage.ProjectStorageRepository
import com.example.storage.SafDocumentHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import com.example.service.DiscNotificationHelper
import com.example.service.DiscProcessingService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.FilterOutputStream
import java.util.Locale
import kotlin.math.pow

private const val TAG = "DiscForgeViewModel"

enum class AppDestination(val route: String, val label: String) {
    DASHBOARD("dashboard", "Dashboard"),
    AUTHOR("author", "Author ISO"),
    EXPLORER("explorer", "Explorer"),
    TEMPLATES("templates", "Templates"),
    CAPACITY("capacity", "Capacity"),
    PROPERTIES("properties", "Disc Details"),
    FLOPPY_CREATOR("floppy_creator", "Floppy Creator"),
    CONVERTER("converter", "CDs Converter"),
    AUDIO_CONVERTER_PRO("audio_converter_pro", "Audio Converter Pro"),
    CAPACITY_CALCULATOR("capacity_calculator", "Calculator Capacity"),
    DISCUTILS("discutils", "DiscUtils"),
    V2_BETA_LAB("v2_beta_lab", "DiscForge v2 (Beta)"),
    SETTINGS("settings", "Settings"),
    ABOUT("about", "About"),
    HELP_GUIDE("help_guide", "Help Guide"),
    LICENSE("license", "App License"),
    OPEN_SOURCE_LICENSES("oss_licenses", "Open Source Licenses"),
    PRIVACY_POLICY("privacy_policy", "Privacy Policy")
}

data class DiscProjectUiState(
    val projectId: String = UUID.randomUUID().toString(),
    val projectName: String = "Untitled Optical Disc",
    val activeTemplate: DiscTemplateSpec? = null,
    val rootFolder: DiscFolder = DiscFolder(id = "root", name = "ROOT", parentId = null),
    val currentFolderId: String = "root",
    val fsConfig: FileSystemConfig = FileSystemConfig(),
    val capacityConfig: DiscCapacityConfig = DiscCapacityConfig(),
    val metadata: DiscMetadata = DiscMetadata(),
    val audioCdMetadata: AudioCdDiscMetadata = AudioCdDiscMetadata(),
    val trackMetadataMap: Map<String, AudioTrackMetadata> = emptyMap(),
    val bootConfig: BootConfig = BootConfig(),
    val sortField: DiscSortField = DiscSortField.NAME,
    val sortAscending: Boolean = true,
    val searchQuery: String = "",
    val preserveLegacyVcdFiles: Boolean = true,
    val cueSheetText: String = "",
    val cueManuallyEdited: Boolean = false,
    val manualCompressionRatioPercent: Int? = null,
    val statusBanner: String? = null
) {
    val isMixedAudioDataProject: Boolean
        get() = activeTemplate?.id == DiscTemplateId.AUDIO_DATA_CD

    val authoringMode: DiscAuthoringMode
        get() = when {
            activeTemplate?.id == DiscTemplateId.AUDIO_DATA_CD -> DiscAuthoringMode.MIXED_AUDIO_DATA
            capacityConfig.sectorMode == SectorMode.AUDIO_2352 && audioCdMetadata.isEnhancedCdExtra ->
                DiscAuthoringMode.AUDIO_CD_ENHANCED
            capacityConfig.sectorMode == SectorMode.AUDIO_2352 -> DiscAuthoringMode.AUDIO_CD_STANDARD
            else -> DiscAuthoringMode.STANDARD_DATA
        }

    val currentFolder: DiscFolder by lazy {
        DiscTreeManager.findFolder(rootFolder, currentFolderId) ?: rootFolder
    }

    val breadcrumbs: List<DiscFolder> by lazy {
        DiscTreeManager.getBreadcrumbs(rootFolder, currentFolderId)
    }

    val displayedEntries: List<DiscEntry> by lazy {
        val isAudioOrderedFolder = capacityConfig.sectorMode == SectorMode.AUDIO_2352 ||
            (isMixedAudioDataProject && currentFolder.name.equals("AUDIO_TRACKS", ignoreCase = true))
        if (isAudioOrderedFolder) {
            currentFolder.children
        } else {
            DiscTreeManager.sortEntries(currentFolder.children, sortField, sortAscending)
        }
    }

    val searchResults: List<Pair<DiscEntry, String>> by lazy {
        if (searchQuery.isBlank()) emptyList() else DiscTreeManager.searchEntries(rootFolder, searchQuery)
    }

    val capacityStats: DiscCapacityStats by lazy {
        CapacityCalculator.calculate(
            root = rootFolder,
            fsConfig = fsConfig,
            capacityConfig = capacityConfig,
            bootConfig = bootConfig,
            isMixedAudioDataProject = isMixedAudioDataProject
        )
    }

    val compressionEstimate: DiscCompressionEstimate by lazy {
        CapacityCalculator.estimateCompression(
            root = rootFolder,
            sectorMode = capacityConfig.sectorMode,
            manualRatioPercent = manualCompressionRatioPercent,
            isMixedAudioDataProject = isMixedAudioDataProject
        )
    }

    val validationIssues: List<FilenameValidationIssue> by lazy {
        when {
            isMixedAudioDataProject -> {
                val (dataRoot, _) = AudioCdEngine.collectMixedDataAndAudio(rootFolder)
                FilenameValidator.validateTree(dataRoot, fsConfig)
            }
            capacityConfig.sectorMode == SectorMode.AUDIO_2352 -> {
                val extraRoot = if (audioCdMetadata.isEnhancedCdExtra) {
                    AudioCdEngine.collectEnhancedExtraDataRoot(rootFolder)
                } else null
                if (extraRoot != null) FilenameValidator.validateTree(extraRoot, fsConfig) else emptyList()
            }
            else -> FilenameValidator.validateTree(rootFolder, fsConfig)
        }
    }

    val vcdComplianceNote: String? by lazy {
        if (activeTemplate?.id == DiscTemplateId.VCD_2_0) {
            VcdAuthoringEngine.evaluateVcdCompliance(rootFolder, fsConfig)
        } else activeTemplate?.complianceNote
    }

    val supportedFormatSpec: DiscSupportedFormatSpec? by lazy {
        DiscFormatRules.formatSpecForTemplate(activeTemplate?.id)
    }

    fun suggestedOutputBaseName(): String {
        val rawCandidate = if (capacityConfig.sectorMode == SectorMode.AUDIO_2352 || isMixedAudioDataProject) {
            audioCdMetadata.albumTitle.ifBlank {
                projectName.takeUnless {
                    it.isBlank() || it.startsWith("Untitled", true) || it == "New Disc Project" ||
                        it.startsWith("Audio CD", true) || it.startsWith("Audio / Data", true)
                } ?: ""
            }.ifBlank { metadata.volumeLabel }
        } else {
            projectName.takeUnless {
                it.isBlank() || it.startsWith("Untitled", true) || it == "New Disc Project"
            } ?: metadata.volumeLabel
        }
        return rawCandidate
            .trim()
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
            .lowercase()
            .ifBlank { "disc_image" }
    }
}

class DiscForgeViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val storageRepo = ProjectStorageRepository(appContext)
    private val streamResolver = ContentStreamResolver(appContext)
    private val writerEngine = DiscImageWriterEngine(streamResolver)
    private val imageReader = IsoImageReader()

    private val _projectState = MutableStateFlow(DiscProjectUiState())
    val projectState: StateFlow<DiscProjectUiState> = _projectState.asStateFlow()

    val settings: StateFlow<AppSettings> = storageRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val _buildProgress = MutableStateFlow<ImageCreationProgress?>(null)
    val buildProgress: StateFlow<ImageCreationProgress?> = _buildProgress.asStateFlow()
    private val _isBuildDialogMinimized = MutableStateFlow(false)
    val isBuildDialogMinimized: StateFlow<Boolean> = _isBuildDialogMinimized.asStateFlow()
    private var activeBuildJob: Job? = null

    private val activeBackgroundTaskTitles = LinkedHashMap<String, String>()
    private var lastOsProgressUpdateMs: Long = 0L
    private var lastOsProgressPercent: Int = -1

    private val _inspectedImage = MutableStateFlow<ImageInspectionResult?>(null)
    val inspectedImage: StateFlow<ImageInspectionResult?> = _inspectedImage.asStateFlow()

    private val _explorerStatus = MutableStateFlow<String?>(null)
    val explorerStatus: StateFlow<String?> = _explorerStatus.asStateFlow()

    private val _isInspecting = MutableStateFlow(false)
    val isInspecting: StateFlow<Boolean> = _isInspecting.asStateFlow()

    private val _extractionProgress = MutableStateFlow<String?>(null)
    val extractionProgress: StateFlow<String?> = _extractionProgress.asStateFlow()

    private val _explorerTaskProgress = MutableStateFlow<ExplorerTaskProgress?>(null)
    val explorerTaskProgress: StateFlow<ExplorerTaskProgress?> = _explorerTaskProgress.asStateFlow()
    private var activeExplorerTaskJob: Job? = null

    private val _checksumResult = MutableStateFlow<ImageChecksumResult?>(null)
    val checksumResult: StateFlow<ImageChecksumResult?> = _checksumResult.asStateFlow()

    private val _isComputingChecksums = MutableStateFlow(false)
    val isComputingChecksums: StateFlow<Boolean> = _isComputingChecksums.asStateFlow()

    // Dashboard Disc Details MD5 & SHA-256 Checksum Dialog state
    private val _lastGeneratedImageInfo = MutableStateFlow<Pair<String, String>?>(null)
    val lastGeneratedImageInfo: StateFlow<Pair<String, String>?> = _lastGeneratedImageInfo.asStateFlow()

    private val _dialogChecksumFilename = MutableStateFlow<String?>(null)
    val dialogChecksumFilename: StateFlow<String?> = _dialogChecksumFilename.asStateFlow()

    private val _dialogChecksumResult = MutableStateFlow<ImageChecksumResult?>(null)
    val dialogChecksumResult: StateFlow<ImageChecksumResult?> = _dialogChecksumResult.asStateFlow()

    private val _isComputingDialogChecksums = MutableStateFlow(false)
    val isComputingDialogChecksums: StateFlow<Boolean> = _isComputingDialogChecksums.asStateFlow()

    private val _dialogChecksumError = MutableStateFlow<String?>(null)
    val dialogChecksumError: StateFlow<String?> = _dialogChecksumError.asStateFlow()

    // Audio Converter Pro state
    private var proAudioSourceUri: Uri? = null
    private val _proAudioSourceMeta = MutableStateFlow<AudioProSourceMetadata?>(null)
    val proAudioSourceMeta: StateFlow<AudioProSourceMetadata?> = _proAudioSourceMeta.asStateFlow()

    private val _proAudioOptions = MutableStateFlow(AudioProConversionOptions())
    val proAudioOptions: StateFlow<AudioProConversionOptions> = _proAudioOptions.asStateFlow()

    private val _proAudioIsProbing = MutableStateFlow(false)
    val proAudioIsProbing: StateFlow<Boolean> = _proAudioIsProbing.asStateFlow()

    private val _proAudioIsConverting = MutableStateFlow(false)
    val proAudioIsConverting: StateFlow<Boolean> = _proAudioIsConverting.asStateFlow()

    private val _proAudioProgress = MutableStateFlow(0f)
    val proAudioProgress: StateFlow<Float> = _proAudioProgress.asStateFlow()

    private val _proAudioStage = MutableStateFlow("")
    val proAudioStage: StateFlow<String> = _proAudioStage.asStateFlow()

    private val _proAudioIsPlayingPreview = MutableStateFlow(false)
    val proAudioIsPlayingPreview: StateFlow<Boolean> = _proAudioIsPlayingPreview.asStateFlow()

    private val _proAudioPreviewProgress = MutableStateFlow(0f)
    val proAudioPreviewProgress: StateFlow<Float> = _proAudioPreviewProgress.asStateFlow()

    private val _proAudioPreviewPositionMs = MutableStateFlow(0L)
    val proAudioPreviewPositionMs: StateFlow<Long> = _proAudioPreviewPositionMs.asStateFlow()

    private val _proAudioLastReport = MutableStateFlow<AudioProConversionReport?>(null)
    val proAudioLastReport: StateFlow<AudioProConversionReport?> = _proAudioLastReport.asStateFlow()

    private val _proAudioStatus = MutableStateFlow<String?>(null)
    val proAudioStatus: StateFlow<String?> = _proAudioStatus.asStateFlow()

    private val _proAudioFfmpegStatus = MutableStateFlow(FfmpegNativeStatus())
    val proAudioFfmpegStatus: StateFlow<FfmpegNativeStatus> = _proAudioFfmpegStatus.asStateFlow()

    private var proAudioPreviewJob: Job? = null
    private var activeProMediaPlayer: MediaPlayer? = null
    private var activeProAudioTrack: AudioTrack? = null

    // CD+G Imported lyrics event (filename to raw text)
    private val _importedCdgLyrics = MutableStateFlow<Pair<String, String>?>(null)
    val importedCdgLyrics: StateFlow<Pair<String, String>?> = _importedCdgLyrics.asStateFlow()

    private val _processingMessage = MutableStateFlow<String?>(null)
    val processingMessage: StateFlow<String?> = _processingMessage.asStateFlow()

    private val _fileConflictPrompt = MutableStateFlow<FileConflictPrompt?>(null)
    val fileConflictPrompt: StateFlow<FileConflictPrompt?> = _fileConflictPrompt.asStateFlow()
    private val conflictPromptMutex = Mutex()
    private var activeConflictDeferred: CompletableDeferred<FileConflictDecision>? = null

    private suspend fun requestConflictDecision(
        filename: String,
        targetLocation: String,
        detailMessage: String,
        remainingConflictCount: Int = 0
    ): FileConflictDecision = conflictPromptMutex.withLock {
        val deferred = CompletableDeferred<FileConflictDecision>()
        activeConflictDeferred = deferred
        _fileConflictPrompt.value = FileConflictPrompt(
            id = UUID.randomUUID().toString(),
            filename = filename,
            targetLocation = targetLocation,
            detailMessage = detailMessage,
            remainingConflictCount = remainingConflictCount
        )
        return try {
            deferred.await()
        } finally {
            if (activeConflictDeferred === deferred) {
                activeConflictDeferred = null
                _fileConflictPrompt.value = null
            }
        }
    }

    fun resolveFileConflict(action: FileConflictAction, applyToAll: Boolean = false) {
        activeConflictDeferred?.complete(FileConflictDecision(action, applyToAll))
        activeConflictDeferred = null
        _fileConflictPrompt.value = null
    }

    // Explorer CUE / BIN & Audio CD preview state
    private var pendingCueText: String? = null
    private var pendingCueFilename: String? = null
    private val attachedCueBinUris = linkedMapOf<String, Pair<String, Uri>>()
    private val _audioPreviewState = MutableStateFlow<AudioPreviewState?>(null)
    val audioPreviewState: StateFlow<AudioPreviewState?> = _audioPreviewState.asStateFlow()
    private var audioPreviewJob: Job? = null
    @Volatile
    private var activeAudioTrack: AudioTrack? = null

    // Floppy Disk Creator state
    private val _floppyFiles = MutableStateFlow<List<FloppyInputFile>>(emptyList())
    val floppyFiles: StateFlow<List<FloppyInputFile>> = _floppyFiles.asStateFlow()
    private val _floppyStatus = MutableStateFlow<String?>(null)
    val floppyStatus: StateFlow<String?> = _floppyStatus.asStateFlow()

    // CDs Converter state
    private var converterSourceUri: Uri? = null
    private var converterDescriptorUri: Uri? = null
    private var converterJob: Job? = null
    private val _converterSourceFilename = MutableStateFlow<String?>(null)
    val converterSourceFilename: StateFlow<String?> = _converterSourceFilename.asStateFlow()
    private val _converterSourceBytes = MutableStateFlow(0L)
    val converterSourceBytes: StateFlow<Long> = _converterSourceBytes.asStateFlow()
    private val _converterDetectedLayout = MutableStateFlow<DetectedOpticalImageLayout?>(null)
    val converterDetectedLayout: StateFlow<DetectedOpticalImageLayout?> = _converterDetectedLayout.asStateFlow()
    private val _converterDescriptorFilename = MutableStateFlow<String?>(null)
    val converterDescriptorFilename: StateFlow<String?> = _converterDescriptorFilename.asStateFlow()
    private val _converterParsedSheet = MutableStateFlow<ParsedCueOrCcdSheet?>(null)
    val converterParsedSheet: StateFlow<ParsedCueOrCcdSheet?> = _converterParsedSheet.asStateFlow()
    private val _converterOptions = MutableStateFlow(DiscConversionOptions())
    val converterOptions: StateFlow<DiscConversionOptions> = _converterOptions.asStateFlow()
    private val _converterLastReport = MutableStateFlow<DiscConversionReport?>(null)
    val converterLastReport: StateFlow<DiscConversionReport?> = _converterLastReport.asStateFlow()
    private val _converterLastOutputUri = MutableStateFlow<Uri?>(null)
    val converterLastOutputUri: StateFlow<Uri?> = _converterLastOutputUri.asStateFlow()
    private val _converterProgress = MutableStateFlow(0f)
    val converterProgress: StateFlow<Float> = _converterProgress.asStateFlow()
    private val _converterIsConverting = MutableStateFlow(false)
    val converterIsConverting: StateFlow<Boolean> = _converterIsConverting.asStateFlow()
    private val _converterStatus = MutableStateFlow<String?>(null)
    val converterStatus: StateFlow<String?> = _converterStatus.asStateFlow()

    // DiscUtils state
    private var discUtilsSourceUri: Uri? = null
    private val _discUtilsAnalysis = MutableStateFlow<DiscUtilsAnalysis?>(null)
    val discUtilsAnalysis: StateFlow<DiscUtilsAnalysis?> = _discUtilsAnalysis.asStateFlow()
    private val _discUtilsSectorLba = MutableStateFlow(0L)
    val discUtilsSectorLba: StateFlow<Long> = _discUtilsSectorLba.asStateFlow()
    private val _discUtilsSectorHex = MutableStateFlow("")
    val discUtilsSectorHex: StateFlow<String> = _discUtilsSectorHex.asStateFlow()
    private val _discUtilsStatus = MutableStateFlow<String?>(null)
    val discUtilsStatus: StateFlow<String?> = _discUtilsStatus.asStateFlow()

    private var activeSectorSource: RandomAccessSectorSource? = null

    fun createNewBlankProject() {
        val currentSettings = settings.value
        val preset = currentSettings.defaultFileSystemPreset
        val media = currentSettings.defaultMediaPreset
        _projectState.value = DiscProjectUiState(
            projectName = "New Disc Project",
            fsConfig = FileSystemConfig(
                preset = preset,
                includeJoliet = preset.hasJoliet,
                includeUdf = preset.hasUdf,
                udfRevision = preset.defaultUdfRevision
            ),
            capacityConfig = DiscCapacityConfig(
                mediaPreset = media,
                totalSectors = media.defaultSectors,
                sectorMode = media.defaultSectorMode
            ),
            preserveLegacyVcdFiles = currentSettings.preserveLegacyVcdFiles,
            statusBanner = "Created blank disc project"
        )
    }

    fun applyTemplate(template: DiscTemplateSpec) {
        val preserveLegacy = _projectState.value.preserveLegacyVcdFiles
        val root = TemplateRepository.instantiateTemplateRoot(
            context = appContext,
            templateId = template.id,
            volumeLabel = template.defaultVolumeLabel,
            preserveLegacyAutorun = preserveLegacy
        )
        val defaultAudioMeta = when (template.id) {
            DiscTemplateId.AUDIO_CD -> AudioCdDiscMetadata(
                albumTitle = "My Audio Album",
                albumPerformer = "Artist",
                isEnhancedCdExtra = true
            )
            DiscTemplateId.AUDIO_DATA_CD -> AudioCdDiscMetadata(albumTitle = "Mixed Audio/Data CD", albumPerformer = "Artist")
            else -> AudioCdDiscMetadata()
        }
        val effectiveProjectName = when (template.id) {
            DiscTemplateId.AUDIO_CD -> "My Audio Album"
            else -> template.title
        }
        val initialCue = buildDefaultCueForState(
            root = root,
            fsConfig = template.defaultFileSystem,
            capacityConfig = template.defaultCapacity,
            volumeLabel = template.defaultVolumeLabel,
            publisherId = _projectState.value.metadata.publisherId,
            audioCdMeta = defaultAudioMeta,
            trackMetaMap = emptyMap(),
            projectName = effectiveProjectName,
            templateId = template.id
        )
        _projectState.update {
            it.copy(
                projectId = UUID.randomUUID().toString(),
                projectName = effectiveProjectName,
                activeTemplate = template,
                rootFolder = root,
                currentFolderId = "root",
                fsConfig = template.defaultFileSystem,
                capacityConfig = template.defaultCapacity,
                metadata = it.metadata.copy(volumeLabel = template.defaultVolumeLabel),
                audioCdMetadata = defaultAudioMeta,
                trackMetadataMap = emptyMap(),
                bootConfig = if (template.id in setOf(
                        DiscTemplateId.BOOTABLE_DVD,
                        DiscTemplateId.BOOTABLE_DATA_CD,
                        DiscTemplateId.BOOTABLE_DATA_DVD
                    )
                ) it.bootConfig.copy(enabled = true) else BootConfig(),
                cueSheetText = initialCue,
                cueManuallyEdited = false,
                statusBanner = "Loaded template: ${template.title}"
            )
        }
    }

    fun togglePreserveLegacyVcdFiles(preserve: Boolean) {
        _projectState.update { state ->
            val updatedRoot = if (state.activeTemplate?.id == DiscTemplateId.VCD_2_0) {
                VcdAuthoringEngine.loadVcdTemplateTree(appContext, state.metadata.volumeLabel, preserve)
            } else state.rootFolder
            state.copy(preserveLegacyVcdFiles = preserve, rootFolder = updatedRoot)
        }
    }

    fun updateProjectName(name: String) {
        _projectState.update { state ->
            val next = state.copy(projectName = name)
            next.withSyncedCue(next.rootFolder)
        }
    }

    fun setManualCompressionRatio(percent: Int?) {
        val clamped = percent?.coerceIn(1, 100)
        _projectState.update { state ->
            state.copy(manualCompressionRatioPercent = clamped)
        }
    }

    fun updateMetadata(transform: (DiscMetadata) -> DiscMetadata) {
        _projectState.update { state ->
            val updatedMeta = transform(state.metadata)
            val updatedRoot = if (state.activeTemplate?.id == DiscTemplateId.VCD_2_0) {
                VcdAuthoringEngine.regenerateVcdControlFiles(state.rootFolder, updatedMeta.volumeLabel)
            } else state.rootFolder
            state.copy(metadata = updatedMeta).withSyncedCue(updatedRoot)
        }
    }

    fun updateAudioCdMetadata(transform: (AudioCdDiscMetadata) -> AudioCdDiscMetadata) {
        _projectState.update { state ->
            val updated = transform(state.audioCdMetadata)
            val updatedProjectName = if (updated.albumTitle.isNotBlank() && state.capacityConfig.sectorMode == SectorMode.AUDIO_2352) {
                updated.albumTitle
            } else state.projectName
            state.copy(
                audioCdMetadata = updated,
                projectName = updatedProjectName,
                cueManuallyEdited = false
            ).withSyncedCue(state.rootFolder, "Updated Audio CD metadata & subcodes")
        }
    }

    fun toggleEnhancedCdExtra(enabled: Boolean) {
        _projectState.update { state ->
            var nextRoot = state.rootFolder
            if (enabled) {
                nextRoot = ensureExtrasAndCdgFolder(nextRoot)
            } else {
                nextRoot.children
                    .filterIsInstance<DiscFolder>()
                    .filter { it.name.equals("EXTRAS_DATA", ignoreCase = true) }
                    .forEach { folder ->
                        nextRoot = DiscTreeManager.removeEntry(nextRoot, folder.id)
                    }
            }
            val nextFolderId = if (DiscTreeManager.findFolder(nextRoot, state.currentFolderId) == null) {
                "root"
            } else {
                state.currentFolderId
            }
            state.copy(
                audioCdMetadata = state.audioCdMetadata.copy(isEnhancedCdExtra = enabled),
                currentFolderId = nextFolderId,
                cueManuallyEdited = false
            ).withSyncedCue(
                nextRoot,
                if (enabled) "Enhanced CD-Extra session enabled (EXTRAS_DATA/CDG_LYRICS/)"
                else "Enhanced CD-Extra disabled & EXTRAS_DATA/ removed"
            )
        }
    }

    fun applyBatchPregapPreset(pauseFrames: Long) {
        val safePause = pauseFrames.coerceAtLeast(0L)
        _projectState.update { state ->
            val audioTracks = if (state.isMixedAudioDataProject) {
                AudioCdEngine.collectMixedDataAndAudio(state.rootFolder).second
            } else {
                AudioCdEngine.collectOrderedAudioTracks(state.rootFolder)
            }
            val nextMap = state.trackMetadataMap.toMutableMap()
            audioTracks.forEach { file ->
                val cur = nextMap[file.id] ?: AudioTrackMetadata()
                nextMap[file.id] = cur.copy(index00PauseFrames = safePause)
            }
            val label = if (safePause == 0L) "Gapless (0s)" else "${"%.1f".format(safePause / 75.0)}s pause"
            state.copy(
                trackMetadataMap = nextMap,
                cueManuallyEdited = false
            ).withSyncedCue(state.rootFolder, "Applied $label pregap to ${audioTracks.size} track(s)")
        }
    }

    fun autoTagAudioTracksFromFilenames() {
        _projectState.update { state ->
            val audioTracks = if (state.isMixedAudioDataProject) {
                AudioCdEngine.collectMixedDataAndAudio(state.rootFolder).second
            } else {
                AudioCdEngine.collectOrderedAudioTracks(state.rootFolder)
            }
            if (audioTracks.isEmpty()) return@update state
            val nextMap = state.trackMetadataMap.toMutableMap()
            audioTracks.forEach { file ->
                val cur = nextMap[file.id] ?: AudioTrackMetadata()
                val (parsedTitle, parsedArtist) = AudioCdEngine.parseTrackMetadataFromFilename(file.name)
                nextMap[file.id] = cur.copy(
                    title = parsedTitle,
                    performer = if (parsedArtist.isNotBlank()) parsedArtist else cur.performer
                )
            }
            state.copy(
                trackMetadataMap = nextMap,
                cueManuallyEdited = false
            ).withSyncedCue(state.rootFolder, "Auto-tagged CD-TEXT for ${audioTracks.size} track(s)")
        }
    }

    fun toggleBatchCopyPermitFlag() {
        _projectState.update { state ->
            val audioTracks = if (state.isMixedAudioDataProject) {
                AudioCdEngine.collectMixedDataAndAudio(state.rootFolder).second
            } else {
                AudioCdEngine.collectOrderedAudioTracks(state.rootFolder)
            }
            if (audioTracks.isEmpty()) return@update state
            val allHaveDcp = audioTracks.all { file ->
                CueSubcodeFlag.DCP in (state.trackMetadataMap[file.id]?.flags ?: emptySet())
            }
            val nextMap = state.trackMetadataMap.toMutableMap()
            audioTracks.forEach { file ->
                val cur = nextMap[file.id] ?: AudioTrackMetadata()
                val nextFlags = if (allHaveDcp) cur.flags - CueSubcodeFlag.DCP else cur.flags + CueSubcodeFlag.DCP
                nextMap[file.id] = cur.copy(flags = nextFlags)
            }
            state.copy(
                trackMetadataMap = nextMap,
                cueManuallyEdited = false
            ).withSyncedCue(
                state.rootFolder,
                if (allHaveDcp) "Cleared DCP Copy-Permit flag on tracks" else "Enabled DCP Copy-Permit on ${audioTracks.size} track(s)"
            )
        }
    }

    fun updateAudioTrackMetadata(fileId: String, meta: AudioTrackMetadata) {
        _projectState.update { state ->
            val nextMap = state.trackMetadataMap.toMutableMap()
            nextMap[fileId] = meta
            val shouldEnableCdExtra = state.audioCdMetadata.isEnhancedCdExtra ||
                (state.activeTemplate?.id == DiscTemplateId.AUDIO_CD && meta.cdgEnabled && meta.cdgLyricsText.isNotBlank())
            val nextAudioMeta = if (shouldEnableCdExtra != state.audioCdMetadata.isEnhancedCdExtra) {
                state.audioCdMetadata.copy(isEnhancedCdExtra = shouldEnableCdExtra)
            } else {
                state.audioCdMetadata
            }
            state.copy(
                audioCdMetadata = nextAudioMeta,
                trackMetadataMap = nextMap,
                cueManuallyEdited = false
            ).withSyncedCue(state.rootFolder, "Updated track subcode & CD+G lyrics")
        }
    }

    fun updateFileSystemConfig(transform: (FileSystemConfig) -> FileSystemConfig) {
        _projectState.update { state ->
            var updatedFs = transform(state.fsConfig)
            val formatChanged = updatedFs.outputFormat != state.fsConfig.outputFormat
            val isAudioProject = state.activeTemplate?.id == DiscTemplateId.AUDIO_CD
            if (formatChanged) {
                if (isAudioProject && (updatedFs.outputFormat.isRaw2352 || updatedFs.outputFormat == OutputImageFormat.NRG)) {
                    updatedFs = updatedFs.copy(sectorMode = SectorMode.AUDIO_2352)
                } else if (isAudioProject && updatedFs.sectorMode == SectorMode.AUDIO_2352 && !updatedFs.outputFormat.isRaw2352 && updatedFs.outputFormat != OutputImageFormat.NRG) {
                    updatedFs = updatedFs.copy(sectorMode = SectorMode.MODE_1_2048)
                }
            }
            val updatedCap = state.capacityConfig.copy(sectorMode = updatedFs.sectorMode)
            val updatedBoot = if (updatedFs.sectorMode == SectorMode.AUDIO_2352) BootConfig() else state.bootConfig
            val next = state.copy(
                fsConfig = updatedFs,
                capacityConfig = updatedCap,
                bootConfig = updatedBoot,
                cueManuallyEdited = if (formatChanged) false else state.cueManuallyEdited
            )
            if (updatedFs.outputFormat.hasSidecarSheet && (formatChanged || !state.cueManuallyEdited || state.cueSheetText.isBlank())) {
                next.copy(
                    cueSheetText = buildDefaultCueForState(
                        root = next.rootFolder,
                        fsConfig = updatedFs,
                        capacityConfig = updatedCap,
                        volumeLabel = next.metadata.volumeLabel,
                        publisherId = next.metadata.publisherId,
                        audioCdMeta = next.audioCdMetadata,
                        trackMetaMap = next.trackMetadataMap,
                        projectName = next.projectName,
                        templateId = next.activeTemplate?.id
                    )
                )
            } else if (!updatedFs.outputFormat.hasSidecarSheet && formatChanged) {
                next.copy(cueSheetText = "")
            } else next
        }
    }

    fun selectIsoFilesystemOutput(
        preset: FileSystemPreset,
        includeJoliet: Boolean,
        includeRockRidge: Boolean,
        includeUdf: Boolean,
        udfRevision: UdfRevision = UdfRevision.REV_1_02
    ) {
        updateFileSystemConfig { fs ->
            fs.copy(
                preset = preset,
                includeJoliet = includeJoliet,
                includeRockRidge = includeRockRidge,
                includeUdf = includeUdf,
                udfRevision = if (includeUdf) udfRevision else fs.udfRevision,
                outputFormat = OutputImageFormat.ISO
            )
        }
    }

    fun updateCapacityConfig(transform: (DiscCapacityConfig) -> DiscCapacityConfig) {
        _projectState.update { state ->
            val updatedCap = transform(state.capacityConfig)
            val updatedFs = state.fsConfig.copy(sectorMode = updatedCap.sectorMode)
            val updatedBoot = if (updatedCap.sectorMode == SectorMode.AUDIO_2352) BootConfig() else state.bootConfig
            val next = state.copy(capacityConfig = updatedCap, fsConfig = updatedFs, bootConfig = updatedBoot)
            if (updatedFs.outputFormat.hasSidecarSheet && (!state.cueManuallyEdited || state.cueSheetText.isBlank())) {
                next.copy(
                    cueSheetText = buildDefaultCueForState(
                        root = next.rootFolder,
                        fsConfig = updatedFs,
                        capacityConfig = updatedCap,
                        volumeLabel = next.metadata.volumeLabel,
                        publisherId = next.metadata.publisherId,
                        audioCdMeta = next.audioCdMetadata,
                        trackMetaMap = next.trackMetadataMap,
                        projectName = next.projectName,
                        templateId = next.activeTemplate?.id
                    )
                )
            } else next
        }
    }

    fun applyCapacityWithFeedback(newConfig: DiscCapacityConfig, volumeLabel: String) {
        _projectState.update { state ->
            val updatedMeta = state.metadata.copy(volumeLabel = volumeLabel)
            val updatedRoot = if (state.activeTemplate?.id == DiscTemplateId.VCD_2_0) {
                VcdAuthoringEngine.regenerateVcdControlFiles(state.rootFolder, updatedMeta.volumeLabel)
            } else state.rootFolder
            val updatedBoot = if (newConfig.sectorMode == SectorMode.AUDIO_2352) BootConfig() else state.bootConfig
            state.copy(
                metadata = updatedMeta,
                rootFolder = updatedRoot,
                capacityConfig = newConfig,
                fsConfig = state.fsConfig.copy(sectorMode = newConfig.sectorMode),
                bootConfig = updatedBoot,
                statusBanner = "Applied ${newConfig.mediaPreset.displayName}: ${CapacityCalculator.formatBytes(newConfig.totalUserCapacityBytes)} (${newConfig.totalSectors} sectors)"
            )
        }
    }

    fun updateBootConfig(transform: (BootConfig) -> BootConfig) {
        _projectState.update { state ->
            if (state.capacityConfig.sectorMode == SectorMode.AUDIO_2352) {
                state.copy(bootConfig = BootConfig())
            } else {
                state.copy(bootConfig = transform(state.bootConfig))
            }
        }
    }

    fun setBootImageUri(uri: Uri) {
        if (_projectState.value.capacityConfig.sectorMode == SectorMode.AUDIO_2352) {
            _projectState.update {
                it.copy(
                    bootConfig = BootConfig(),
                    statusBanner = "Bootable Disc is not supported on Audio CD templates."
                )
            }
            return
        }
        viewModelScope.launch {
            _processingMessage.value = "Processing..... Inspecting boot image..."
            try {
                val (resolvedName, resolvedSource, inferred, note) = withContext(Dispatchers.IO) {
                    runCatching {
                        appContext.contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                    val doc = SafDocumentHelper.resolveDocumentFile(appContext, uri, "boot")
                    val rawSize = doc.source.sizeBytes

                    // Read up to 16 MB into memory when size is unknown/zero or compact, or first 512 bytes otherwise
                    val readLimit = if (rawSize <= 0L || rawSize <= 16L * 1024L * 1024L) 16 * 1024 * 1024 else 512
                    val probeBuf = java.io.ByteArrayOutputStream()
                    var fullyRead = false
                    runCatching {
                        appContext.contentResolver.openInputStream(uri)?.use { ins ->
                            val tmp = ByteArray(16 * 1024)
                            var total = 0
                            while (total < readLimit) {
                                val want = minOf(tmp.size, readLimit - total)
                                val n = ins.read(tmp, 0, want)
                                if (n < 0) {
                                    fullyRead = true
                                    break
                                }
                                if (n > 0) {
                                    probeBuf.write(tmp, 0, n)
                                    total += n
                                }
                            }
                            if (!fullyRead && ins.read() < 0) fullyRead = true
                        }
                    }
                    val bytes = probeBuf.toByteArray()

                    // 1. Check for .IMZ / .ZIP compressed floppy image (PK\x03\x04)
                    if (bytes.size >= 4 &&
                        bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte() &&
                        bytes[2] == 0x03.toByte() && bytes[3] == 0x04.toByte() &&
                        fullyRead
                    ) {
                        var extractedEntryName: String? = null
                        var extractedBytes: ByteArray? = null
                        runCatching {
                            java.util.zip.ZipInputStream(bytes.inputStream()).use { zis ->
                                var entry = zis.nextEntry
                                while (entry != null) {
                                    if (!entry.isDirectory) {
                                        val en = entry.name.lowercase()
                                        if (extractedBytes == null || en.endsWith(".ima") || en.endsWith(".img") || en.endsWith(".bin") || en.endsWith(".bif")) {
                                            extractedEntryName = entry.name.substringAfterLast('/')
                                            extractedBytes = zis.readBytes()
                                            if (en.endsWith(".ima") || en.endsWith(".img") || en.endsWith(".bin") || en.endsWith(".bif")) break
                                        }
                                    }
                                    entry = zis.nextEntry
                                }
                            }
                        }
                        val validExtracted = extractedBytes
                        if (validExtracted != null && validExtracted.isNotEmpty()) {
                            val inf = inferBootDefaults(extractedEntryName ?: doc.name, validExtracted.size.toLong(), validExtracted, minOf(512, validExtracted.size))
                            return@withContext BootAttachmentResolution(
                                name = extractedEntryName ?: doc.name,
                                source = FileContentSource.InMemoryBytes(validExtracted),
                                inferred = inf,
                                note = "Unzipped from .IMZ/.ZIP archive"
                            )
                        }
                    }

                    // 2. Check if user picked a full .ISO that already contains an El Torito boot image
                    val hasCd001AtPvd = (bytes.size >= 32768 + 6 &&
                        String(bytes, 32769, 5, java.nio.charset.StandardCharsets.US_ASCII) == "CD001")
                    if (doc.name.endsWith(".iso", ignoreCase = true) || hasCd001AtPvd) {
                        val extractedIsoBoot = runCatching {
                            imageReader.openSafUri(appContext, uri).use { secSrc ->
                                val info = imageReader.inspectImage(secSrc, doc.name, uri.toString())
                                val primaryBoot = info.bootEntries.firstOrNull()
                                if (info.isBootable && primaryBoot != null) {
                                    val bootSize = primaryBoot.estimatedSizeBytes.coerceIn(512L, 32L * 1024L * 1024L)
                                    val secCount = ((bootSize + 2047L) / 2048L).toInt()
                                    val outBaos = java.io.ByteArrayOutputStream()
                                    for (s in 0 until secCount) {
                                        outBaos.write(secSrc.readSector(primaryBoot.bootImageLba + s))
                                    }
                                    val rawExtracted = outBaos.toByteArray()
                                    val trimmed = if (rawExtracted.size > bootSize.toInt()) rawExtracted.copyOf(bootSize.toInt()) else rawExtracted
                                    val inf = InferredBootSettings(
                                        platform = primaryBoot.platform,
                                        emulationType = primaryBoot.emulationType,
                                        loadSegment = primaryBoot.loadSegment,
                                        sectorsToLoad = primaryBoot.sectorCount.coerceAtLeast(1),
                                        patchBootInfoTable = primaryBoot.hasBootInfoTable
                                    )
                                    BootAttachmentResolution(
                                        name = "${doc.name.substringBeforeLast('.')}_eltorito.img",
                                        source = FileContentSource.InMemoryBytes(trimmed),
                                        inferred = inf,
                                        note = "Extracted El Torito boot image from ${doc.name}"
                                    )
                                } else null
                            }
                        }.getOrNull()
                        if (extractedIsoBoot != null) {
                            return@withContext extractedIsoBoot
                        }
                    }

                    // 3. Regular boot image (.img / .ima / .bin / .bif / .efi)
                    val finalSource = if (fullyRead && bytes.isNotEmpty()) {
                        FileContentSource.InMemoryBytes(bytes)
                    } else {
                        doc.source
                    }
                    val actualSize = finalSource.sizeBytes
                    val inf = inferBootDefaults(doc.name, actualSize, bytes, minOf(512, bytes.size))
                    BootAttachmentResolution(doc.name, finalSource, inf, null)
                }

                _projectState.update {
                    val bannerExtra = if (note != null) " ($note)" else ""
                    it.copy(
                        bootConfig = it.bootConfig.copy(
                            enabled = true,
                            bootImageName = resolvedName,
                            bootImageSource = resolvedSource,
                            bootImageSize = resolvedSource.sizeBytes,
                            emulationType = inferred.emulationType,
                            platform = inferred.platform,
                            loadSegment = inferred.loadSegment,
                            sectorsToLoad = inferred.sectorsToLoad,
                            patchBootInfoTable = inferred.patchBootInfoTable
                        ),
                        statusBanner = "Attached boot image: $resolvedName (${inferred.emulationType.label})$bannerExtra"
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to attach boot image", e)
                _projectState.update {
                    it.copy(statusBanner = "Failed to inspect boot image: ${e.localizedMessage}")
                }
            } finally {
                _processingMessage.value = null
            }
        }
    }

    fun attachWorkspaceFileAsBoot(file: DiscFile) {
        if (_projectState.value.capacityConfig.sectorMode == SectorMode.AUDIO_2352) {
            _projectState.update {
                it.copy(
                    bootConfig = BootConfig(),
                    statusBanner = "Bootable Disc is not supported on Audio CD templates."
                )
            }
            return
        }
        viewModelScope.launch {
            _processingMessage.value = "Processing..... Reading ${file.name}..."
            try {
                val (resolvedSource, inferred) = withContext(Dispatchers.IO) {
                    val bytes = ByteArray(minOf(512, file.source.sizeBytes.toInt().coerceAtLeast(512)))
                    var readLen = 0
                    runCatching {
                        streamResolver.openStream(file.source).use { ins ->
                            while (readLen < bytes.size) {
                                val n = ins.read(bytes, readLen, bytes.size - readLen)
                                if (n <= 0) break
                                readLen += n
                            }
                        }
                    }
                    file.source to inferBootDefaults(file.name, file.source.sizeBytes, bytes, readLen)
                }
                _projectState.update {
                    it.copy(
                        bootConfig = it.bootConfig.copy(
                            enabled = true,
                            bootImageName = file.name,
                            bootImageSource = resolvedSource,
                            bootImageSize = resolvedSource.sizeBytes,
                            emulationType = inferred.emulationType,
                            platform = inferred.platform,
                            loadSegment = inferred.loadSegment,
                            sectorsToLoad = inferred.sectorsToLoad,
                            patchBootInfoTable = inferred.patchBootInfoTable
                        ),
                        statusBanner = "Attached '${file.name}' as El Torito boot image (${inferred.emulationType.label})"
                    )
                }
            } finally {
                _processingMessage.value = null
            }
        }
    }

    private data class BootAttachmentResolution(
        val name: String,
        val source: FileContentSource,
        val inferred: InferredBootSettings,
        val note: String?
    )

    fun setSecondaryEfiBootImageUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                appContext.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val docFile = withContext(Dispatchers.IO) {
                SafDocumentHelper.resolveDocumentFile(appContext, uri, "efi_boot")
            }
            _projectState.update {
                it.copy(
                    bootConfig = it.bootConfig.copy(
                        enabled = true,
                        secondaryEfiSource = docFile.source,
                        secondaryEfiName = docFile.name,
                        secondaryEfiSize = docFile.source.sizeBytes
                    ),
                    statusBanner = "Attached secondary UEFI boot image: ${docFile.name}"
                )
            }
        }
    }

    fun clearSecondaryEfiBootImage() {
        _projectState.update {
            it.copy(
                bootConfig = it.bootConfig.copy(
                    secondaryEfiSource = null,
                    secondaryEfiName = "",
                    secondaryEfiSize = 0L
                )
            )
        }
    }

    private data class InferredBootSettings(
        val platform: BootPlatform,
        val emulationType: BootEmulationType,
        val loadSegment: Int,
        val sectorsToLoad: Int,
        val patchBootInfoTable: Boolean
    )

    private fun inferBootDefaults(
        filename: String,
        sizeBytes: Long,
        header: ByteArray,
        headerLen: Int
    ): InferredBootSettings {
        val lower = filename.lowercase()
        val hasBootSig = headerLen >= 512 && (header[510].toInt() and 0xFF) == 0x55 && (header[511].toInt() and 0xFF) == 0xAA
        val bytesPerSec = if (hasBootSig) BinaryPrimitives.getU16LE(header, 11) else 0
        val tot16 = if (hasBootSig) BinaryPrimitives.getU16LE(header, 19) else 0
        val tot32 = if (hasBootSig) BinaryPrimitives.getU32LE(header, 32) else 0L
        val fatSectors = if (tot16 > 0) tot16.toLong() else tot32

        val isEfiHint = lower.contains("efisys") || lower.contains("efiboot") || lower.endsWith(".efi")
        if (isEfiHint) {
            val efiSecs = ((sizeBytes + 511L) / 512L).let { if (it in 1L..65535L) it.toInt() else 0 }
            return InferredBootSettings(
                platform = BootPlatform.EFI,
                emulationType = BootEmulationType.NO_EMULATION,
                loadSegment = 0,
                sectorsToLoad = efiSecs,
                patchBootInfoTable = false
            )
        }

        // Exact floppy sizes or FAT BPB geometry (MS-DOS, Windows 95/98/ME boot disks)
        if (sizeBytes == 1_228_800L || (hasBootSig && bytesPerSec == 512 && fatSectors in 2380L..2420L)) {
            return InferredBootSettings(BootPlatform.X86_BIOS, BootEmulationType.FLOPPY_1_20, 0x07C0, 1, false)
        }
        if (sizeBytes == 1_474_560L || (hasBootSig && bytesPerSec == 512 && fatSectors in 2860L..2900L)) {
            return InferredBootSettings(BootPlatform.X86_BIOS, BootEmulationType.FLOPPY_1_44, 0x07C0, 1, false)
        }
        if (sizeBytes == 2_949_120L || (hasBootSig && bytesPerSec == 512 && fatSectors in 5740L..5780L)) {
            return InferredBootSettings(BootPlatform.X86_BIOS, BootEmulationType.FLOPPY_2_88, 0x07C0, 1, false)
        }

        // MBR Partitioned Hard Disk Image (> 3 MB with 0x55AA and a valid partition entry)
        if (hasBootSig && sizeBytes > 3_000_000L) {
            val partType0 = header[450].toInt() and 0xFF
            val partType1 = header[466].toInt() and 0xFF
            if (partType0 != 0 || partType1 != 0) {
                return InferredBootSettings(BootPlatform.X86_BIOS, BootEmulationType.HARD_DISK, 0x07C0, 1, false)
            }
        }

        val isIsolinuxOrGrub = lower.contains("isolinux") ||
            lower.contains("syslinux") ||
            lower.contains("eltorito") ||
            lower.contains("cdboot")
        if (isIsolinuxOrGrub) {
            return InferredBootSettings(
                platform = BootPlatform.X86_BIOS,
                emulationType = BootEmulationType.NO_EMULATION,
                loadSegment = 0x07C0,
                sectorsToLoad = 4,
                patchBootInfoTable = true
            )
        }

        // Safe NO_EMULATION fallback: NEVER attempt to load > 64KB (e.g. 2880 sectors) at 0x07C0 in BIOS real mode,
        // as overwriting VGA/EBDA memory causes ultra-slow ATAPI reads followed by VM freeze/crash.
        val safeSectors = if (sizeBytes > 65_536L || sizeBytes <= 0L) {
            4
        } else {
            ((sizeBytes + 511L) / 512L).coerceIn(1L, 128L).toInt()
        }
        return InferredBootSettings(
            platform = BootPlatform.X86_BIOS,
            emulationType = BootEmulationType.NO_EMULATION,
            loadSegment = 0x07C0,
            sectorsToLoad = safeSectors,
            patchBootInfoTable = false
        )
    }

    fun navigateToFolder(folderId: String) {
        _projectState.update { it.copy(currentFolderId = folderId) }
    }

    fun setSort(field: DiscSortField) {
        _projectState.update { state ->
            val asc = if (state.sortField == field) !state.sortAscending else true
            state.copy(sortField = field, sortAscending = asc)
        }
    }

    fun setSearchQuery(query: String) {
        _projectState.update { it.copy(searchQuery = query) }
    }

    private fun resolveDataTargetFolderId(state: DiscProjectUiState): String {
        val current = state.currentFolder
        return when {
            state.isMixedAudioDataProject -> {
                if (current.id == "root" || current.name.equals("AUDIO_TRACKS", ignoreCase = true)) {
                    state.rootFolder.children
                        .filterIsInstance<DiscFolder>()
                        .firstOrNull { it.name.equals("DATA", ignoreCase = true) }
                        ?.id ?: "root"
                } else {
                    state.currentFolderId
                }
            }
            state.capacityConfig.sectorMode == SectorMode.AUDIO_2352 && state.audioCdMetadata.isEnhancedCdExtra && current.id == "root" -> {
                state.rootFolder.children
                    .filterIsInstance<DiscFolder>()
                    .firstOrNull { it.name.equals("EXTRAS_DATA", ignoreCase = true) || it.name.equals("DATA", ignoreCase = true) }
                    ?.id ?: "root"
            }
            else -> state.currentFolderId
        }
    }

    private fun ensureSpecialFolder(root: DiscFolder, folderName: String): Pair<DiscFolder, String> {
        val existing = root.children
            .filterIsInstance<DiscFolder>()
            .firstOrNull { it.name.equals(folderName, ignoreCase = true) }
        if (existing != null) return root to existing.id
        val updatedRoot = DiscTreeManager.createSubfolder(root, "root", folderName)
        val created = updatedRoot.children
            .filterIsInstance<DiscFolder>()
            .first { it.name.equals(folderName, ignoreCase = true) }
        return updatedRoot to created.id
    }

    fun addAudioTracksFromUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _processingMessage.value = "Processing..... Adding ${uris.size} audio track(s)..."
            try {
                val initialState = _projectState.value
                var workingRoot = initialState.rootFolder
                val targetId = when {
                    initialState.isMixedAudioDataProject -> {
                        val (r, id) = ensureSpecialFolder(workingRoot, "AUDIO_TRACKS")
                        workingRoot = r
                        id
                    }
                    initialState.capacityConfig.sectorMode == SectorMode.AUDIO_2352 -> "root"
                    else -> resolveDataTargetFolderId(initialState)
                }

                val files = withContext(Dispatchers.IO) {
                    uris.map { uri ->
                        runCatching {
                            appContext.contentResolver.takePersistableUriPermission(
                                uri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        }
                        SafDocumentHelper.resolveDocumentFile(appContext, uri, targetId)
                    }
                }
                val conflicts = DiscTreeManager.findConflictingNames(workingRoot, targetId, files)
                val perEntryActions = mutableMapOf<String, FileConflictAction>()
                var batchAction: FileConflictAction? = null

                for ((idx, conflictName) in conflicts.withIndex()) {
                    val chosen = batchAction ?: run {
                        val decision = requestConflictDecision(
                            filename = conflictName,
                            targetLocation = DiscTreeManager.findFolder(workingRoot, targetId)?.name ?: "AUDIO_TRACKS",
                            detailMessage = "\"$conflictName\" already exists in audio tracks. Choose Overwrite, Copy, or Cancel.",
                            remainingConflictCount = (conflicts.size - idx - 1).coerceAtLeast(0)
                        )
                        if (decision.applyToAll) batchAction = decision.action
                        decision.action
                    }
                    perEntryActions[conflictName.lowercase()] = chosen
                }

                val addedCount = files.count {
                    val act = perEntryActions[it.name.lowercase()]
                    act == null || act != FileConflictAction.CANCEL
                }

                _projectState.update { state ->
                    var baseRoot = state.rootFolder
                    val finalTargetId = if (state.isMixedAudioDataProject) {
                        val (r, id) = ensureSpecialFolder(baseRoot, "AUDIO_TRACKS")
                        baseRoot = r
                        id
                    } else targetId
                    val newRoot = DiscTreeManager.addEntriesToFolder(
                        root = baseRoot,
                        targetFolderId = finalTargetId,
                        newEntries = files,
                        perEntryActions = perEntryActions
                    )
                    val destNote = if (state.isMixedAudioDataProject) " to AUDIO_TRACKS/" else ""
                    val banner = when {
                        conflicts.isEmpty() -> "Added ${files.size} audio track(s)$destNote"
                        addedCount == 0 -> "Cancelled adding conflicting track(s)"
                        else -> "Processed ${files.size} audio track(s)$destNote ($addedCount applied)"
                    }
                    state.withSyncedCue(newRoot, banner)
                }
            } finally {
                _processingMessage.value = null
            }
        }
    }

    fun addFilesFromUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _processingMessage.value = "Processing..... Adding ${uris.size} file(s)..."
            try {
                val snap = _projectState.value
                var workingRoot = snap.rootFolder
                val targetId = if (snap.isMixedAudioDataProject) {
                    val resolved = resolveDataTargetFolderId(snap)
                    if (resolved == "root") {
                        val (r, dataId) = ensureSpecialFolder(workingRoot, "DATA")
                        workingRoot = r
                        dataId
                    } else resolved
                } else {
                    resolveDataTargetFolderId(snap)
                }
                val files = withContext(Dispatchers.IO) {
                    uris.map { uri ->
                        runCatching {
                            appContext.contentResolver.takePersistableUriPermission(
                                uri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        }
                        SafDocumentHelper.resolveDocumentFile(appContext, uri, targetId)
                    }
                }
                val conflicts = DiscTreeManager.findConflictingNames(workingRoot, targetId, files)
                val perEntryActions = mutableMapOf<String, FileConflictAction>()
                var batchAction: FileConflictAction? = null

                for ((idx, conflictName) in conflicts.withIndex()) {
                    val chosen = batchAction ?: run {
                        val decision = requestConflictDecision(
                            filename = conflictName,
                            targetLocation = DiscTreeManager.findFolder(workingRoot, targetId)?.name ?: "DATA",
                            detailMessage = "\"$conflictName\" already exists in this CD folder. Choose Overwrite, Copy, or Cancel.",
                            remainingConflictCount = (conflicts.size - idx - 1).coerceAtLeast(0)
                        )
                        if (decision.applyToAll) batchAction = decision.action
                        decision.action
                    }
                    perEntryActions[conflictName.lowercase()] = chosen
                }

                val addedCount = files.count {
                    val key = it.name.lowercase()
                    val act = perEntryActions[key]
                    act == null || act != FileConflictAction.CANCEL
                }

                _projectState.update { state ->
                    var baseRoot = state.rootFolder
                    val finalTargetId = if (state.isMixedAudioDataProject &&
                        (state.currentFolder.id == "root" || state.currentFolder.name.equals("AUDIO_TRACKS", ignoreCase = true))
                    ) {
                        val (r, dataId) = ensureSpecialFolder(baseRoot, "DATA")
                        baseRoot = r
                        dataId
                    } else targetId
                    var newRoot = DiscTreeManager.addEntriesToFolder(
                        root = baseRoot,
                        targetFolderId = finalTargetId,
                        newEntries = files,
                        perEntryActions = perEntryActions
                    )
                    if (state.activeTemplate?.id == DiscTemplateId.VCD_2_0) {
                        newRoot = VcdAuthoringEngine.regenerateVcdControlFiles(newRoot, state.metadata.volumeLabel)
                    }
                    val destNote = if (state.isMixedAudioDataProject && DiscTreeManager.findFolder(newRoot, finalTargetId)?.name.equals("DATA", true)) " to DATA/" else ""
                    val banner = when {
                        conflicts.isEmpty() -> "Added ${files.size} file(s)$destNote"
                        addedCount == 0 -> "Cancelled adding conflicting file(s)"
                        else -> "Processed ${files.size} file(s)$destNote ($addedCount applied)"
                    }
                    state.copy(currentFolderId = finalTargetId).withSyncedCue(newRoot, banner)
                }
            } finally {
                _processingMessage.value = null
            }
        }
    }

    fun importFolderFromTreeUri(treeUri: Uri) {
        viewModelScope.launch {
            val snap = _projectState.value
            var workingRoot = snap.rootFolder
            val targetId = if (snap.isMixedAudioDataProject) {
                val resolved = resolveDataTargetFolderId(snap)
                if (resolved == "root") {
                    val (r, dataId) = ensureSpecialFolder(workingRoot, "DATA")
                    workingRoot = r
                    dataId
                } else resolved
            } else {
                resolveDataTargetFolderId(snap)
            }
            _processingMessage.value = "Processing..... Reading folder contents..."
            try {
                val imported = SafDocumentHelper.importDocumentTree(appContext, treeUri, targetId)
                val existing = DiscTreeManager.findEntryInFolderByName(workingRoot, targetId, imported.name)
                val action = if (existing != null) {
                    requestConflictDecision(
                        filename = imported.name,
                        targetLocation = DiscTreeManager.findFolder(workingRoot, targetId)?.name ?: "DATA",
                        detailMessage = "Folder \"${imported.name}\" already exists in this CD directory. Choose Overwrite, Copy, or Cancel."
                    ).action
                } else FileConflictAction.OVERWRITE

                if (action == FileConflictAction.CANCEL) {
                    _projectState.update { it.copy(statusBanner = "Cancelled importing folder '${imported.name}'") }
                    return@launch
                }

                _projectState.update { state ->
                    var baseRoot = state.rootFolder
                    val finalTargetId = if (state.isMixedAudioDataProject &&
                        (state.currentFolder.id == "root" || state.currentFolder.name.equals("AUDIO_TRACKS", ignoreCase = true))
                    ) {
                        val (r, dataId) = ensureSpecialFolder(baseRoot, "DATA")
                        baseRoot = r
                        dataId
                    } else targetId
                    var newRoot = DiscTreeManager.addEntriesToFolder(
                        root = baseRoot,
                        targetFolderId = finalTargetId,
                        newEntries = listOf(imported),
                        conflictAction = action
                    )
                    if (state.activeTemplate?.id == DiscTemplateId.VCD_2_0) {
                        newRoot = VcdAuthoringEngine.regenerateVcdControlFiles(newRoot, state.metadata.volumeLabel)
                    }
                    val destNote = if (state.isMixedAudioDataProject && DiscTreeManager.findFolder(newRoot, finalTargetId)?.name.equals("DATA", true)) " into DATA/" else ""
                    val msg = if (action == FileConflictAction.COPY && existing != null) {
                        "Copied folder '${imported.name}'$destNote"
                    } else {
                        "Imported folder '${imported.name}'$destNote"
                    }
                    state.copy(currentFolderId = finalTargetId).withSyncedCue(newRoot, msg)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Folder import failed", e)
                _projectState.update { it.copy(statusBanner = "Folder import failed: ${e.localizedMessage}") }
            } finally {
                _processingMessage.value = null
            }
        }
    }

    fun createNewFolder(name: String) {
        val cleanName = name.trim().ifEmpty { "New Folder" }
        val state = _projectState.value
        var workingRoot = state.rootFolder
        val targetId = if (state.isMixedAudioDataProject) {
            val resolved = resolveDataTargetFolderId(state)
            if (resolved == "root") {
                val (r, dataId) = ensureSpecialFolder(workingRoot, "DATA")
                workingRoot = r
                dataId
            } else resolved
        } else {
            resolveDataTargetFolderId(state)
        }
        val existing = DiscTreeManager.findEntryInFolderByName(workingRoot, targetId, cleanName)
        if (existing == null) {
            _projectState.update { s ->
                var baseRoot = s.rootFolder
                val finalTargetId = if (s.isMixedAudioDataProject &&
                    (s.currentFolder.id == "root" || s.currentFolder.name.equals("AUDIO_TRACKS", ignoreCase = true))
                ) {
                    val (r, dataId) = ensureSpecialFolder(baseRoot, "DATA")
                    baseRoot = r
                    dataId
                } else targetId
                val newRoot = DiscTreeManager.createSubfolder(baseRoot, finalTargetId, cleanName)
                s.copy(currentFolderId = finalTargetId).withSyncedCue(newRoot)
            }
            return
        }
        viewModelScope.launch {
            val action = requestConflictDecision(
                filename = cleanName,
                targetLocation = DiscTreeManager.findFolder(workingRoot, targetId)?.name ?: "DATA",
                detailMessage = "\"$cleanName\" already exists in this folder. Choose Overwrite, Copy, or Cancel."
            ).action
            if (action == FileConflictAction.CANCEL) return@launch
            _projectState.update { s ->
                var baseRoot = s.rootFolder
                val finalTargetId = if (s.isMixedAudioDataProject &&
                    (s.currentFolder.id == "root" || s.currentFolder.name.equals("AUDIO_TRACKS", ignoreCase = true))
                ) {
                    val (r, dataId) = ensureSpecialFolder(baseRoot, "DATA")
                    baseRoot = r
                    dataId
                } else targetId
                val newFolder = DiscFolder(
                    id = "dir_${UUID.randomUUID()}",
                    name = cleanName,
                    parentId = finalTargetId
                )
                val newRoot = DiscTreeManager.addEntriesToFolder(
                    root = baseRoot,
                    targetFolderId = finalTargetId,
                    newEntries = listOf(newFolder),
                    conflictAction = action
                )
                s.copy(currentFolderId = finalTargetId).withSyncedCue(newRoot)
            }
        }
    }

    fun removeEntry(entryId: String) {
        _projectState.update { state ->
            var newRoot = DiscTreeManager.removeEntry(state.rootFolder, entryId)
            if (state.activeTemplate?.id == DiscTemplateId.VCD_2_0) {
                newRoot = VcdAuthoringEngine.regenerateVcdControlFiles(newRoot, state.metadata.volumeLabel)
            }
            val nextFolderId = if (DiscTreeManager.findFolder(newRoot, state.currentFolderId) == null) {
                "root"
            } else {
                state.currentFolderId
            }
            val hasExtrasFolder = newRoot.children.any {
                it is DiscFolder && (it.name.equals("EXTRAS_DATA", ignoreCase = true) || it.name.equals("DATA", ignoreCase = true))
            }
            val nextAudioMeta = if (
                state.capacityConfig.sectorMode == SectorMode.AUDIO_2352 &&
                state.audioCdMetadata.isEnhancedCdExtra &&
                !hasExtrasFolder
            ) {
                state.audioCdMetadata.copy(isEnhancedCdExtra = false)
            } else {
                state.audioCdMetadata
            }
            state.copy(
                currentFolderId = nextFolderId,
                audioCdMetadata = nextAudioMeta,
                cueManuallyEdited = false
            ).withSyncedCue(newRoot)
        }
    }

    fun renameEntry(entryId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        val state = _projectState.value
        val conflict = DiscTreeManager.findEntryInFolderByName(state.rootFolder, state.currentFolderId, clean)
            ?.takeIf { it.id != entryId }
        if (conflict == null) {
            _projectState.update { s ->
                var newRoot = DiscTreeManager.renameEntry(s.rootFolder, entryId, clean)
                if (s.activeTemplate?.id == DiscTemplateId.VCD_2_0) {
                    newRoot = VcdAuthoringEngine.regenerateVcdControlFiles(newRoot, s.metadata.volumeLabel)
                }
                s.withSyncedCue(newRoot)
            }
            return
        }
        viewModelScope.launch {
            val action = requestConflictDecision(
                filename = clean,
                targetLocation = DiscTreeManager.findFolder(state.rootFolder, state.currentFolderId)?.name ?: "ROOT",
                detailMessage = "\"$clean\" already exists in this folder. Choose Overwrite, Copy, or Cancel."
            ).action
            if (action == FileConflictAction.CANCEL) return@launch
            _projectState.update { s ->
                var workingRoot = s.rootFolder
                val finalName = when (action) {
                    FileConflictAction.OVERWRITE -> {
                        workingRoot = DiscTreeManager.removeEntry(workingRoot, conflict.id)
                        clean
                    }
                    FileConflictAction.COPY -> {
                        val folder = DiscTreeManager.findFolder(workingRoot, s.currentFolderId)
                        val names = folder?.children?.map { it.name.lowercase() }?.toSet().orEmpty()
                        val targetEntry = folder?.children?.firstOrNull { it.id == entryId }
                        DiscTreeManager.makeUniqueCopyName(names, clean, targetEntry is DiscFolder)
                    }
                    FileConflictAction.CANCEL -> return@update s
                }
                workingRoot = DiscTreeManager.renameEntry(workingRoot, entryId, finalName)
                if (s.activeTemplate?.id == DiscTemplateId.VCD_2_0) {
                    workingRoot = VcdAuthoringEngine.regenerateVcdControlFiles(workingRoot, s.metadata.volumeLabel)
                }
                s.withSyncedCue(workingRoot)
            }
        }
    }

    fun moveEntry(entryId: String, destinationFolderId: String) {
        val state = _projectState.value
        val entry = DiscTreeManager.findEntry(state.rootFolder, entryId) ?: return
        val currentParentId = DiscTreeManager.findParentFolder(state.rootFolder, entryId)?.id ?: entry.parentId
        if (entryId == state.rootFolder.id || entryId == destinationFolderId || currentParentId == destinationFolderId) {
            return
        }
        if (entry is DiscFolder && DiscTreeManager.isDescendant(entry, destinationFolderId)) {
            return
        }
        val destFolder = DiscTreeManager.findFolder(state.rootFolder, destinationFolderId) ?: return
        val destDisplay = if (destFolder.parentId == null) "Root Optical Disc (/)" else destFolder.name
        val existingInDest = DiscTreeManager.findEntryInFolderByName(state.rootFolder, destinationFolderId, entry.name)
            ?.takeIf { found -> found.id != entryId }
        if (existingInDest == null) {
            _projectState.update { s ->
                var newRoot = DiscTreeManager.moveEntry(s.rootFolder, entryId, destinationFolderId)
                if (s.activeTemplate?.id == DiscTemplateId.VCD_2_0) {
                    newRoot = VcdAuthoringEngine.regenerateVcdControlFiles(newRoot, s.metadata.volumeLabel)
                }
                s.withSyncedCue(newRoot).copy(statusBanner = "Moved \"${entry.name}\" to $destDisplay.")
            }
            return
        }
        viewModelScope.launch {
            val action = requestConflictDecision(
                filename = entry.name,
                targetLocation = destDisplay,
                detailMessage = "\"${entry.name}\" already exists in destination folder. Choose Overwrite, Copy, or Cancel."
            ).action
            if (action == FileConflictAction.CANCEL) return@launch
            _projectState.update { s ->
                val withoutEntry = DiscTreeManager.removeEntry(s.rootFolder, entryId)
                var newRoot = DiscTreeManager.addEntriesToFolder(
                    root = withoutEntry,
                    targetFolderId = destinationFolderId,
                    newEntries = listOf(entry),
                    conflictAction = action
                )
                if (s.activeTemplate?.id == DiscTemplateId.VCD_2_0) {
                    newRoot = VcdAuthoringEngine.regenerateVcdControlFiles(newRoot, s.metadata.volumeLabel)
                }
                s.withSyncedCue(newRoot).copy(statusBanner = "Moved \"${entry.name}\" to $destDisplay.")
            }
        }
    }

    fun moveEntryOrder(entryId: String, delta: Int) {
        _projectState.update { state ->
            val newRoot = DiscTreeManager.moveEntryOrder(state.rootFolder, state.currentFolderId, entryId, delta)
            state.withSyncedCue(newRoot)
        }
    }

    fun updateCueSheetText(text: String) {
        _projectState.update { it.copy(cueSheetText = text, cueManuallyEdited = true) }
    }

    fun regenerateCueSheetFromTracks() {
        _projectState.update { state ->
            val generated = buildDefaultCueForState(
                root = state.rootFolder,
                fsConfig = state.fsConfig,
                capacityConfig = state.capacityConfig,
                volumeLabel = state.metadata.volumeLabel,
                publisherId = state.metadata.publisherId,
                audioCdMeta = state.audioCdMetadata,
                trackMetaMap = state.trackMetadataMap,
                projectName = state.projectName,
                templateId = state.activeTemplate?.id
            )
            val extLabel = (state.fsConfig.outputFormat.sidecarExtension ?: "cue").uppercase()
            state.copy(
                cueSheetText = generated,
                cueManuallyEdited = false,
                statusBanner = ".$extLabel sheet synced from current project tracks"
            )
        }
    }

    fun loadCueFileFromUri(uri: Uri) {
        viewModelScope.launch {
            _processingMessage.value = "Processing..... Reading track sheet..."
            try {
                val curState = _projectState.value
                val (sheetName, sheetBytes) = withContext(Dispatchers.IO) {
                    val name = SafDocumentHelper.resolveDisplayName(appContext, uri) ?: "disc_sheet.cue"
                    val bytes = appContext.contentResolver.openInputStream(uri)?.use { ins ->
                        val maxBytes = 4 * 1024 * 1024
                        val out = java.io.ByteArrayOutputStream()
                        val buf = ByteArray(16_384)
                        while (out.size() < maxBytes) {
                            val n = ins.read(buf, 0, minOf(buf.size, maxBytes - out.size()))
                            if (n <= 0) break
                            out.write(buf, 0, n)
                        }
                        out.toByteArray()
                    } ?: throw IllegalStateException("Cannot open sheet file")
                    name to bytes
                }

                val baseImgName = curState.suggestedOutputBaseName()
                val isBinaryMds = sheetBytes.size >= 16 &&
                    String(sheetBytes, 0, 16, java.nio.charset.StandardCharsets.US_ASCII) == "MEDIA DESCRIPTOR"
                val sheetContent = if (isBinaryMds) {
                    CcdCueSheetParser.decodeBinaryMdsToSheetText(sheetBytes, "$baseImgName.mdf")
                        ?: throw IllegalStateException("Unable to decode binary .MDS descriptor")
                } else {
                    String(sheetBytes, java.nio.charset.StandardCharsets.UTF_8)
                }

                val targetFormat = when {
                    isBinaryMds || sheetName.endsWith(".mds", ignoreCase = true) ||
                        sheetContent.contains("[Alcohol120-MDS]", ignoreCase = true) -> OutputImageFormat.MDF_MDS
                    sheetName.endsWith(".toc", ignoreCase = true) -> OutputImageFormat.TOC_BIN
                    sheetName.endsWith(".ccd", ignoreCase = true) ||
                        sheetContent.contains("[CloneCD]", ignoreCase = true) -> OutputImageFormat.CCD_BIN
                    sheetName.endsWith(".cue", ignoreCase = true) -> OutputImageFormat.BIN_CUE
                    curState.fsConfig.outputFormat.hasSidecarSheet -> curState.fsConfig.outputFormat
                    else -> OutputImageFormat.BIN_CUE
                }

                _projectState.update {
                    it.copy(
                        cueSheetText = sheetContent,
                        cueManuallyEdited = true,
                        fsConfig = it.fsConfig.copy(outputFormat = targetFormat),
                        statusBanner = "Loaded '$sheetName' (${sheetContent.lines().size} lines)"
                    )
                }
            } catch (e: Exception) {
                _projectState.update { it.copy(statusBanner = "Failed to load sheet: ${e.localizedMessage}") }
            } finally {
                _processingMessage.value = null
            }
        }
    }

    fun saveCueFileToUri(uri: Uri) {
        val s = _projectState.value
        val sidecarExt = (s.fsConfig.outputFormat.sidecarExtension ?: "cue").uppercase()
        val text = s.cueSheetText.ifBlank {
            buildDefaultCueForState(
                root = s.rootFolder,
                fsConfig = s.fsConfig,
                capacityConfig = s.capacityConfig,
                volumeLabel = s.metadata.volumeLabel,
                publisherId = s.metadata.publisherId,
                audioCdMeta = s.audioCdMetadata,
                trackMetaMap = s.trackMetadataMap,
                projectName = s.projectName,
                templateId = s.activeTemplate?.id
            )
        }
        viewModelScope.launch {
            _processingMessage.value = "Processing..... Saving .$sidecarExt file..."
            try {
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                        if (s.fsConfig.outputFormat == OutputImageFormat.MDF_MDS) {
                            val (planned, _) = buildPlannedDescriptorsAndTitles(
                                root = s.rootFolder,
                                fsConfig = s.fsConfig,
                                capacityConfig = s.capacityConfig,
                                audioCdMeta = s.audioCdMetadata,
                                trackMetaMap = s.trackMetadataMap,
                                templateId = s.activeTemplate?.id
                            )
                            val parsedTracks = if (text.contains("[Alcohol120-MDS]", ignoreCase = true)) {
                                CcdCueSheetParser.parseMdsSheetText(text).tracks.ifEmpty { planned }
                            } else planned
                            val totalSectors = parsedTracks.sumOf { it.frameCount }.coerceAtLeast(150L)
                            val defaultMode2 = s.capacityConfig.sectorMode == SectorMode.MODE_2_FORM_1_2048 ||
                                s.capacityConfig.sectorMode == SectorMode.MODE_2_FORM_2_2324
                            val mdsBytes = DiscConverterEngine.buildAlcoholMdsDescriptorMultiTrack(
                                tracks = parsedTracks,
                                totalSectors = totalSectors,
                                defaultIsMode2 = defaultMode2
                            )
                            out.write(mdsBytes)
                        } else {
                            out.write(text.toByteArray(java.nio.charset.StandardCharsets.UTF_8))
                        }
                        out.flush()
                    } ?: throw IllegalStateException("Cannot write .$sidecarExt file")
                }
                _projectState.update { it.copy(statusBanner = "Saved .$sidecarExt sheet successfully") }
            } catch (e: Exception) {
                _projectState.update { it.copy(statusBanner = "Failed to save .$sidecarExt: ${e.localizedMessage}") }
            } finally {
                _processingMessage.value = null
            }
        }
    }

    fun convertAudioFileToWav(entry: DiscFile, outputUri: Uri) {
        viewModelScope.launch {
            val taskId = "wav_${System.currentTimeMillis()}"
            _processingMessage.value = "Processing..... Converting '${entry.name}' to 16-bit 44.1 kHz WAV..."
            beginBackgroundTask(
                taskId = taskId,
                title = "Converting ${entry.name} to WAV",
                message = "Decoding 16-bit 44.1 kHz PCM audio..."
            )
            try {
                val wavBytes = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(outputUri, "wt")?.use { out ->
                        AudioCdEngine.convertSourceToWav16Bit(
                            streamResolver = streamResolver,
                            source = entry.source,
                            filename = entry.name,
                            outputStream = out
                        )
                    } ?: throw IllegalStateException("Cannot open output WAV destination")
                }
                val summary = CapacityCalculator.formatBytes(wavBytes)
                _projectState.update {
                    it.copy(
                        statusBanner = "Converted '${entry.name}' to 16-bit WAV ($summary)"
                    )
                }
                finishBackgroundTask(
                    taskId = taskId,
                    title = "Audio Converted to WAV",
                    message = "${entry.name} converted to 16-bit WAV ($summary).",
                    isSuccess = true
                )
            } catch (e: Exception) {
                Log.e(TAG, "Audio conversion to WAV failed", e)
                SafDocumentHelper.deleteDocumentSilently(appContext, outputUri)
                val msg = e.localizedMessage ?: "Audio conversion error"
                _projectState.update {
                    it.copy(statusBanner = "WAV conversion failed: $msg")
                }
                finishBackgroundTask(
                    taskId = taskId,
                    title = "WAV Conversion Failed",
                    message = "${entry.name}: $msg",
                    isSuccess = false
                )
            } finally {
                _processingMessage.value = null
            }
        }
    }

    fun autoFixFilenameIssue(issue: FilenameValidationIssue) {
        renameEntry(issue.entryId, issue.suggestedName)
    }

    fun startImageCreation(outputUri: Uri, cueUri: Uri? = null, binDisplayName: String = "disc_image.bin") {
        val state = _projectState.value
        val outFormat = state.fsConfig.outputFormat
        val isAudioCd = state.capacityConfig.sectorMode == SectorMode.AUDIO_2352
        val isMixedCd = state.isMixedAudioDataProject
        val taskId = "build_${System.currentTimeMillis()}"
        val jobTitle = when {
            isMixedCd -> "Building Mixed Audio/Data CD ($binDisplayName)"
            isAudioCd -> "Building Audio CD ($binDisplayName)"
            else -> "Mastering ${state.projectName} (${outFormat.extension.uppercase()})"
        }

        _isBuildDialogMinimized.value = false
        activeBuildJob?.cancel()
        activeBuildJob = viewModelScope.launch {
            var succeeded = false
            beginBackgroundTask(
                taskId = taskId,
                title = jobTitle,
                message = "Writing optical sectors in background..."
            )
            var tempBuildFile: File? = null
            try {
                val outStream = appContext.contentResolver.openOutputStream(outputUri, "wt")
                    ?: throw IllegalStateException("Cannot open destination URI for writing")
                val cueStream = cueUri?.let { appContext.contentResolver.openOutputStream(it, "wt") }

                outStream.use { os ->
                    cueStream.use { cs ->
                        when (outFormat) {
                            OutputImageFormat.CSO -> {
                                val tmpIso = File.createTempFile("discforge_cso_src_", ".iso", appContext.cacheDir)
                                tempBuildFile = tmpIso
                                val effectiveFs = state.fsConfig.copy(
                                    outputFormat = OutputImageFormat.ISO,
                                    sectorMode = SectorMode.MODE_1_2048
                                )
                                val effectiveCap = state.capacityConfig.copy(sectorMode = SectorMode.MODE_1_2048)
                                FileOutputStream(tmpIso).use { tmpOs ->
                                    writerEngine.writeImage(
                                        root = state.rootFolder,
                                        fsConfig = effectiveFs,
                                        capacityConfig = effectiveCap,
                                        metadata = state.metadata,
                                        bootConfig = state.bootConfig,
                                        outputStream = tmpOs,
                                        audioCdMetadata = state.audioCdMetadata,
                                        trackMetadataMap = state.trackMetadataMap,
                                        authoringMode = DiscAuthoringMode.STANDARD_DATA
                                    ).collect { prog ->
                                        val scaled = prog.copy(
                                            currentOperation = "Phase 1/2 (ISO): ${prog.currentOperation}",
                                            bytesWritten = prog.bytesWritten / 2L,
                                            totalBytes = maxOf(prog.totalBytes, 1L)
                                        )
                                        _buildProgress.value = scaled
                                        updateBackgroundTaskProgress(taskId, scaled.currentOperation, (prog.percentage * 0.55f).coerceIn(0f, 0.55f))
                                    }
                                }
                                val totalIsoBytes = tmpIso.length().coerceAtLeast(1L)
                                val totalSectors = (totalIsoBytes / BinaryPrimitives.SECTOR_SIZE.toLong()).coerceAtLeast(1L)
                                var lastPct = -1
                                imageReader.openLocalFile(tmpIso).use { src ->
                                    val csoRes = OpticalContainerCodec.writeCso(
                                        source = src,
                                        inputLogicalSectorSize = BinaryPrimitives.SECTOR_SIZE,
                                        inputUserDataOffset = 0,
                                        totalSectors = totalSectors,
                                        zlibLevel = 6,
                                        computeHashes = true,
                                        primaryOut = os,
                                        cacheDir = appContext.cacheDir,
                                        onProgress = { done, tot ->
                                            val frac = if (tot > 0L) (done.toFloat() / tot.toFloat()).coerceIn(0f, 1f) else 1f
                                            val pctInt = (55 + (frac * 45f).toInt()).coerceIn(55, 100)
                                            if (pctInt != lastPct) {
                                                lastPct = pctInt
                                                val p = ImageCreationProgress(
                                                    currentOperation = "Phase 2/2: Compressing CSO archive ($pctInt%)...",
                                                    bytesWritten = (totalIsoBytes * pctInt) / 100L,
                                                    totalBytes = totalIsoBytes,
                                                    currentFilename = binDisplayName,
                                                    sectorsWritten = done,
                                                    totalSectors = totalSectors
                                                )
                                                _buildProgress.value = p
                                                updateBackgroundTaskProgress(taskId, p.currentOperation, pctInt / 100f)
                                            }
                                        }
                                    )
                                    _buildProgress.value = ImageCreationProgress(
                                        currentOperation = "Compressed ISO (.CSO) completed",
                                        bytesWritten = csoRes.csoFileBytes,
                                        totalBytes = csoRes.csoFileBytes,
                                        currentFilename = binDisplayName,
                                        sectorsWritten = totalSectors,
                                        totalSectors = totalSectors,
                                        isCompleted = true
                                    )
                                    succeeded = true
                                }
                            }
                            OutputImageFormat.CHD -> {
                                val tmpRaw = File.createTempFile("discforge_chd_src_", ".bin", appContext.cacheDir)
                                tempBuildFile = tmpRaw
                                var plannedTracks: List<DiscTrackDescriptor> = emptyList()
                                FileOutputStream(tmpRaw).use { tmpOs ->
                                    writerEngine.writeImage(
                                        root = state.rootFolder,
                                        fsConfig = state.fsConfig,
                                        capacityConfig = state.capacityConfig,
                                        metadata = state.metadata,
                                        bootConfig = state.bootConfig,
                                        outputStream = tmpOs,
                                        audioCdMetadata = state.audioCdMetadata,
                                        trackMetadataMap = state.trackMetadataMap,
                                        authoringMode = state.authoringMode,
                                        forceRaw2352 = true,
                                        onTracksPlanned = { plannedTracks = it }
                                    ).collect { prog ->
                                        val scaled = prog.copy(
                                            currentOperation = "Phase 1/2 (Raw BIN): ${prog.currentOperation}",
                                            bytesWritten = prog.bytesWritten / 2L,
                                            totalBytes = maxOf(prog.totalBytes, 1L)
                                        )
                                        _buildProgress.value = scaled
                                        updateBackgroundTaskProgress(taskId, scaled.currentOperation, (prog.percentage * 0.50f).coerceIn(0f, 0.50f))
                                    }
                                }
                                val totalRawBytes = tmpRaw.length().coerceAtLeast(1L)
                                val totalFrames = plannedTracks.lastOrNull()
                                    ?.let { it.startLba + it.frameCount }
                                    ?.takeIf { it > 0L }
                                    ?: (totalRawBytes / 2352L).coerceAtLeast(1L)
                                var lastPct = -1
                                imageReader.openLocalFile(tmpRaw).use { src ->
                                    val chdRes = ChdCodecEngine.writeChd(
                                        source = src,
                                        inputLogicalSectorSize = 2352,
                                        inputUserDataOffset = 0,
                                        inputIsMode2 = plannedTracks.any { it.isMode2 },
                                        totalSectors = totalFrames,
                                        tracks = plannedTracks,
                                        options = DiscConversionOptions(
                                            chdOutputMode = ChdOutputMode.V4_ZLIB,
                                            chdZlibLevel = 6
                                        ),
                                        primaryOut = os,
                                        cacheDir = appContext.cacheDir,
                                        onProgress = { done, tot ->
                                            val frac = if (tot > 0L) (done.toFloat() / tot.toFloat()).coerceIn(0f, 1f) else 1f
                                            val pctInt = (50 + (frac * 50f).toInt()).coerceIn(50, 100)
                                            if (pctInt != lastPct) {
                                                lastPct = pctInt
                                                val p = ImageCreationProgress(
                                                    currentOperation = "Phase 2/2: Encoding MAME CHD hunks ($pctInt%)...",
                                                    bytesWritten = (totalRawBytes * pctInt) / 100L,
                                                    totalBytes = totalRawBytes,
                                                    currentFilename = binDisplayName,
                                                    sectorsWritten = done,
                                                    totalSectors = tot.coerceAtLeast(1L)
                                                )
                                                _buildProgress.value = p
                                                updateBackgroundTaskProgress(taskId, p.currentOperation, pctInt / 100f)
                                            }
                                        }
                                    )
                                    _buildProgress.value = ImageCreationProgress(
                                        currentOperation = "MAME CHD Archive completed",
                                        bytesWritten = chdRes.chdFileBytes,
                                        totalBytes = chdRes.chdFileBytes,
                                        currentFilename = binDisplayName,
                                        sectorsWritten = totalFrames,
                                        totalSectors = totalFrames,
                                        isCompleted = true
                                    )
                                    succeeded = true
                                }
                            }
                            OutputImageFormat.NRG -> {
                                val useRaw2352 = state.capacityConfig.sectorMode == SectorMode.AUDIO_2352 || state.isMixedAudioDataProject
                                var dataBytesWritten = 0L
                                val countingWrapper = object : FilterOutputStream(os) {
                                    override fun write(b: Int) {
                                        out.write(b)
                                        dataBytesWritten++
                                    }
                                    override fun write(b: ByteArray, off: Int, len: Int) {
                                        out.write(b, off, len)
                                        dataBytesWritten += len.toLong()
                                    }
                                }
                                var plannedTracks: List<DiscTrackDescriptor> = emptyList()
                                var finalProgress: ImageCreationProgress? = null
                                writerEngine.writeImage(
                                    root = state.rootFolder,
                                    fsConfig = state.fsConfig,
                                    capacityConfig = state.capacityConfig,
                                    metadata = state.metadata,
                                    bootConfig = state.bootConfig,
                                    outputStream = countingWrapper,
                                    audioCdMetadata = state.audioCdMetadata,
                                    trackMetadataMap = state.trackMetadataMap,
                                    authoringMode = state.authoringMode,
                                    forceRaw2352 = useRaw2352,
                                    onTracksPlanned = { plannedTracks = it }
                                ).collect { prog ->
                                    finalProgress = prog
                                    if (!prog.isCompleted) {
                                        _buildProgress.value = prog
                                        updateBackgroundTaskProgress(taskId, prog.currentOperation, (prog.percentage * 0.96f).coerceIn(0f, 0.96f))
                                    }
                                }
                                countingWrapper.flush()
                                val defaultSecSz = if (useRaw2352) 2352 else BinaryPrimitives.SECTOR_SIZE
                                val defaultIsMode2 = state.capacityConfig.sectorMode == SectorMode.MODE_2_FORM_1_2048 ||
                                    state.capacityConfig.sectorMode == SectorMode.MODE_2_FORM_2_2324
                                val footer = OpticalContainerCodec.buildNrgNer5Footer(
                                    tracks = plannedTracks,
                                    dataByteLength = dataBytesWritten,
                                    defaultSectorSize = defaultSecSz,
                                    defaultIsMode2 = defaultIsMode2,
                                    defaultIsAudio = state.capacityConfig.sectorMode == SectorMode.AUDIO_2352
                                )
                                os.write(footer)
                                os.flush()
                                val totalNrgBytes = dataBytesWritten + footer.size.toLong()
                                val totalSecs = (dataBytesWritten / defaultSecSz.toLong()).coerceAtLeast(1L)
                                _buildProgress.value = (finalProgress ?: ImageCreationProgress(
                                    currentOperation = "Nero Image (.NRG) completed",
                                    bytesWritten = totalNrgBytes,
                                    totalBytes = totalNrgBytes,
                                    currentFilename = binDisplayName,
                                    sectorsWritten = totalSecs,
                                    totalSectors = totalSecs,
                                    isCompleted = true
                                )).copy(
                                    currentOperation = "Nero Image (.NRG) completed",
                                    bytesWritten = totalNrgBytes,
                                    totalBytes = totalNrgBytes,
                                    isCompleted = true
                                )
                                succeeded = true
                            }
                            else -> {
                                writerEngine.writeImage(
                                    root = state.rootFolder,
                                    fsConfig = state.fsConfig,
                                    capacityConfig = state.capacityConfig,
                                    metadata = state.metadata,
                                    bootConfig = state.bootConfig,
                                    outputStream = os,
                                    cueOutputStream = cs,
                                    binFilenameForCue = binDisplayName,
                                    customCueSheetText = state.cueSheetText.takeIf { it.isNotBlank() && state.cueManuallyEdited },
                                    audioCdMetadata = state.audioCdMetadata,
                                    trackMetadataMap = state.trackMetadataMap,
                                    authoringMode = state.authoringMode
                                ).collect { progress ->
                                    _buildProgress.value = progress
                                    updateBackgroundTaskProgress(
                                        taskId = taskId,
                                        detail = progress.currentOperation,
                                        progressFloat = progress.percentage
                                    )
                                    if (progress.isCompleted) {
                                        succeeded = true
                                    }
                                }
                            }
                        }
                    }
                }

                if (succeeded) {
                    _lastGeneratedImageInfo.value = outputUri.toString() to binDisplayName
                    var completionDetail = "Created $binDisplayName (${CapacityCalculator.formatBytes(_buildProgress.value?.totalBytes ?: 0L)})"
                    if (settings.value.verifyAfterWrite && cueUri == null && outFormat == OutputImageFormat.ISO) {
                        _buildProgress.value = _buildProgress.value?.copy(
                            currentOperation = "Verifying written ISO structure..."
                        )
                        updateBackgroundTaskProgress(taskId, "Verifying written ISO structure...", 0.99f)
                        try {
                            val verified = imageReader.openSafUri(appContext, outputUri).use { src ->
                                imageReader.inspectImage(src, binDisplayName, outputUri.toString())
                            }
                            completionDetail = if (verified.integrity.isValid) {
                                "Completed & Verified: ${verified.fileCount} file(s), ${verified.sectorCount} sectors (${verified.filesystemSummary})"
                            } else {
                                "Image written with verification notice: ${verified.integrity.summary}"
                            }
                            _buildProgress.value = _buildProgress.value?.copy(currentOperation = completionDetail)
                        } catch (verifyEx: Exception) {
                            Log.w(TAG, "Post-write verification skipped", verifyEx)
                        }
                    }

                    finishBackgroundTask(
                        taskId = taskId,
                        title = if (isAudioCd) "Audio CD Completed" else "Disc Image Completed",
                        message = completionDetail,
                        isSuccess = true
                    )
                }
            } catch (e: CancellationException) {
                SafDocumentHelper.deleteDocumentSilently(appContext, outputUri)
                if (cueUri != null) SafDocumentHelper.deleteDocumentSilently(appContext, cueUri)
                _buildProgress.value = ImageCreationProgress(
                    currentOperation = "Build cancelled. Incomplete output removed.",
                    bytesWritten = 0L,
                    totalBytes = 0L,
                    currentFilename = "",
                    sectorsWritten = 0L,
                    totalSectors = 0L,
                    isCancelled = true
                )
                finishBackgroundTask(
                    taskId = taskId,
                    title = "Disc Build Cancelled",
                    message = "$jobTitle was cancelled and incomplete files were removed.",
                    isSuccess = false
                )
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed", e)
                SafDocumentHelper.deleteDocumentSilently(appContext, outputUri)
                if (cueUri != null) SafDocumentHelper.deleteDocumentSilently(appContext, cueUri)
                val errMsg = e.localizedMessage ?: "Write error or insufficient storage."
                _buildProgress.value = ImageCreationProgress(
                    currentOperation = "Image generation failed",
                    bytesWritten = 0L,
                    totalBytes = 0L,
                    currentFilename = "",
                    sectorsWritten = 0L,
                    totalSectors = 0L,
                    errorMessage = errMsg
                )
                finishBackgroundTask(
                    taskId = taskId,
                    title = "Disc Build Failed",
                    message = errMsg,
                    isSuccess = false
                )
            } finally {
                runCatching { tempBuildFile?.delete() }
            }
        }
    }

    fun cancelImageBuild() {
        activeBuildJob?.cancel()
    }

    fun minimizeBuildDialog() {
        _isBuildDialogMinimized.value = true
    }

    fun reopenBuildDialog() {
        _isBuildDialogMinimized.value = false
    }

    fun dismissBuildProgress() {
        if (activeBuildJob?.isActive != true) {
            _buildProgress.value = null
            _isBuildDialogMinimized.value = false
        }
    }

    fun openAndInspectIso(uri: Uri) {
        stopAudioTrackPreview()
        viewModelScope.launch {
            _isInspecting.value = true
            _processingMessage.value = "Processing..... Reading disc descriptors..."
            _explorerStatus.value = null
            _checksumResult.value = null
            try {
                runCatching {
                    appContext.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                val resolvedName = withContext(Dispatchers.IO) {
                    SafDocumentHelper.resolveDisplayName(appContext, uri)
                        ?: SafDocumentHelper.resolveDocumentFile(appContext, uri, "root").name
                }
                if (resolvedName.endsWith(".cue", ignoreCase = true)) {
                    openCueSheetInternal(uri, resolvedName)
                    return@launch
                }

                val newSource = withContext(Dispatchers.IO) {
                    imageReader.openOpticalSafUri(appContext, uri)
                }
                val result = imageReader.inspectImage(newSource, resolvedName, uri.toString())
                pendingCueText = null
                pendingCueFilename = null
                attachedCueBinUris.clear()
                activeSectorSource?.close()
                activeSectorSource = newSource
                _inspectedImage.value = result
                _explorerStatus.value = result.integrity.summary
            } catch (e: Exception) {
                Log.e(TAG, "Failed to open ISO", e)
                _explorerStatus.value = "Failed to open image: ${e.localizedMessage}"
            } finally {
                _isInspecting.value = false
                _processingMessage.value = null
            }
        }
    }

    fun computeOpenedImageChecksums() {
        val inspected = _inspectedImage.value ?: return
        if (_isComputingChecksums.value || inspected.uriString.isBlank()) return
        viewModelScope.launch {
            _isComputingChecksums.value = true
            try {
                val res = imageReader.computeChecksums(appContext, Uri.parse(inspected.uriString))
                _checksumResult.value = res
            } catch (e: Exception) {
                Log.e(TAG, "Checksum computation failed", e)
                _projectState.update { it.copy(statusBanner = "Checksum failed: ${e.localizedMessage}") }
            } finally {
                _isComputingChecksums.value = false
            }
        }
    }

    fun computeDialogChecksumsForOpened() {
        val inspected = _inspectedImage.value ?: return
        if (inspected.uriString.isBlank()) return
        computeDialogChecksumsForUri(Uri.parse(inspected.uriString), inspected.filename)
    }

    fun computeDialogChecksumsForLastGenerated() {
        val info = _lastGeneratedImageInfo.value ?: return
        computeDialogChecksumsForUri(Uri.parse(info.first), info.second)
    }

    fun computeDialogChecksumsForUri(uri: Uri, overrideName: String? = null) {
        if (_isComputingDialogChecksums.value) return
        viewModelScope.launch {
            _isComputingDialogChecksums.value = true
            _dialogChecksumError.value = null
            _dialogChecksumResult.value = null
            try {
                val resolvedName = overrideName ?: withContext(Dispatchers.IO) {
                    SafDocumentHelper.resolveDisplayName(appContext, uri)
                        ?: SafDocumentHelper.resolveDocumentFile(appContext, uri, "root").name
                }
                _dialogChecksumFilename.value = resolvedName
                val res = imageReader.computeChecksums(appContext, uri)
                _dialogChecksumResult.value = res
            } catch (e: Exception) {
                Log.e(TAG, "Dialog checksum computation failed", e)
                _dialogChecksumError.value = "Checksum failed: ${e.localizedMessage ?: "Cannot read image stream"}"
            } finally {
                _isComputingDialogChecksums.value = false
            }
        }
    }

    fun clearDialogChecksumState() {
        if (!_isComputingDialogChecksums.value) {
            _dialogChecksumError.value = null
        }
    }

    fun importOpenedIsoToWorkspace(onComplete: () -> Unit = {}) {
        val inspected = _inspectedImage.value ?: return
        if (inspected.uriString.isBlank()) {
            _explorerStatus.value = "Cannot open image in Author: missing source URI."
            return
        }

        viewModelScope.launch {
            _processingMessage.value = "Processing..... Loading ${inspected.fileCount} files (zero-copy)..."
            try {
                val newState = withContext(Dispatchers.Default) {
                    val folderMap = linkedMapOf<String, DiscFolder>()
                    val subDirPathsByParent = linkedMapOf<String, MutableList<String>>()
                    val filesByParent = linkedMapOf<String, MutableList<DiscEntry>>()
                    subDirPathsByParent[""] = mutableListOf()
                    filesByParent[""] = mutableListOf()

                    fun ensureDir(path: String): String {
                        val clean = path.trim('/')
                        if (clean.isEmpty()) return ""
                        if (folderMap.containsKey(clean)) return clean
                        val parent = clean.substringBeforeLast('/', "")
                        if (parent.isNotEmpty()) ensureDir(parent)
                        val name = clean.substringAfterLast('/')
                        val id = "iso_dir_$clean"
                        folderMap[clean] = DiscFolder(
                            id = id,
                            name = name,
                            parentId = if (parent.isEmpty()) "root" else "iso_dir_$parent"
                        )
                        subDirPathsByParent.getOrPut(parent) { mutableListOf() }.add(clean)
                        subDirPathsByParent.getOrPut(clean) { mutableListOf() }
                        filesByParent.getOrPut(clean) { mutableListOf() }
                        return clean
                    }

                    for ((idx, entry) in inspected.entries.withIndex()) {
                        val cleanPath = entry.path.trim('/')
                        if (cleanPath.isEmpty()) continue
                        if (entry.isDirectory) {
                            ensureDir(cleanPath)
                        } else {
                            val parentPath = cleanPath.substringBeforeLast('/', "")
                            if (parentPath.isNotEmpty()) ensureDir(parentPath)
                            val parentId = if (parentPath.isEmpty()) "root" else "iso_dir_$parentPath"
                            val contentSource: FileContentSource = if (entry.inlineData != null) {
                                FileContentSource.InMemoryBytes(entry.inlineData)
                            } else {
                                FileContentSource.IsoExtentSlice(
                                    uriString = inspected.uriString,
                                    extentLba = entry.extentLba,
                                    sizeBytes = entry.sizeBytes,
                                    displayName = entry.name
                                )
                            }
                            val file = DiscFile(
                                id = "iso_file_$idx",
                                name = entry.name,
                                parentId = parentId,
                                source = contentSource
                            )
                            filesByParent.getOrPut(parentPath) { mutableListOf() }.add(file)
                        }
                    }

                    fun assemble(path: String): DiscFolder {
                        val folder = if (path.isEmpty()) {
                            DiscFolder(id = "root", name = "ROOT", parentId = null)
                        } else {
                            folderMap.getValue(path)
                        }
                        val subPaths = subDirPathsByParent[path].orEmpty()
                        val subFolders = subPaths.map { assemble(it) }
                        val files = filesByParent[path].orEmpty()
                        return folder.copy(children = subFolders + files)
                    }

                    val hasIso = inspected.iso9660Level != null
                    val hasUdf = inspected.udfRevision != null
                    val preset = when {
                        hasIso && inspected.hasJoliet && hasUdf -> FileSystemPreset.ISO_9660_JOLIET_UDF
                        hasIso && hasUdf -> FileSystemPreset.ISO_9660_UDF
                        hasUdf -> FileSystemPreset.UDF_ONLY
                        hasIso && inspected.hasJoliet -> FileSystemPreset.ISO_9660_JOLIET
                        else -> FileSystemPreset.ISO_9660
                    }
                    val udfRev = UdfRevision.entries.firstOrNull { it.label == inspected.udfRevision } ?: UdfRevision.REV_1_02
                    val isoLevel = if (inspected.iso9660Level?.contains("Level 1") == true) Iso9660Level.LEVEL_1 else Iso9660Level.LEVEL_2

                    val assembledRoot = assemble("")
                    val totalPayload = DiscTreeManager.computeFolderSize(assembledRoot)
                    val mediaPreset = when {
                        totalPayload > DiscMediaPreset.DVD_9.defaultSectors * 2048L -> DiscMediaPreset.BLURAY_25
                        totalPayload > DiscMediaPreset.DVD_5.defaultSectors * 2048L -> DiscMediaPreset.DVD_9
                        totalPayload > DiscMediaPreset.CD_R_700.defaultSectors * 2048L -> DiscMediaPreset.DVD_5
                        else -> DiscMediaPreset.CD_R_700
                    }

                    val outputFormat = if (inspected.sectorSize == 2352) OutputImageFormat.BIN_CUE else OutputImageFormat.ISO
                    val sectorMode = if (inspected.sectorSize == 2352) SectorMode.MODE_2_FORM_1_2048 else SectorMode.MODE_1_2048

                    val primaryBoot = inspected.bootEntries.firstOrNull()
                    val secondaryEfi = inspected.bootEntries.drop(1).firstOrNull { it.platform == BootPlatform.EFI }
                    val importedBootConfig = if (inspected.isBootable && primaryBoot != null) {
                        val matchingEntry = inspected.entries.firstOrNull { !it.isDirectory && it.extentLba == primaryBoot.bootImageLba }
                        val bootName = matchingEntry?.name ?: "el_torito_boot.img"
                        val bootSize = matchingEntry?.sizeBytes ?: primaryBoot.estimatedSizeBytes
                        val bootSrc = FileContentSource.IsoExtentSlice(
                            uriString = inspected.uriString,
                            extentLba = primaryBoot.bootImageLba,
                            sizeBytes = bootSize,
                            displayName = bootName
                        )
                        val efiMatching = secondaryEfi?.let { e ->
                            inspected.entries.firstOrNull { !it.isDirectory && it.extentLba == e.bootImageLba }
                        }
                        val efiName = efiMatching?.name ?: "uefi_boot.img"
                        val efiSize = efiMatching?.sizeBytes ?: (secondaryEfi?.estimatedSizeBytes ?: 0L)
                        val efiSrc = secondaryEfi?.let { e ->
                            FileContentSource.IsoExtentSlice(
                                uriString = inspected.uriString,
                                extentLba = e.bootImageLba,
                                sizeBytes = efiSize,
                                displayName = efiName
                            )
                        }
                        BootConfig(
                            enabled = true,
                            bootImageName = bootName,
                            bootImageSource = bootSrc,
                            bootImageSize = bootSize,
                            emulationType = primaryBoot.emulationType,
                            platform = primaryBoot.platform,
                            loadSegment = primaryBoot.loadSegment,
                            sectorsToLoad = primaryBoot.sectorCount.coerceAtLeast(1),
                            patchBootInfoTable = primaryBoot.hasBootInfoTable,
                            secondaryEfiSource = efiSrc,
                            secondaryEfiName = if (efiSrc != null) efiName else "",
                            secondaryEfiSize = if (efiSrc != null) efiSize else 0L
                        )
                    } else {
                        BootConfig()
                    }

                    val bootStatusNote = if (importedBootConfig.enabled) ", El Torito boot preserved" else ""
                    DiscProjectUiState(
                        projectName = inspected.filename.substringBeforeLast('.').ifBlank { "Imported Disc" },
                        rootFolder = assembledRoot,
                        currentFolderId = "root",
                        fsConfig = FileSystemConfig(
                            preset = preset,
                            isoLevel = isoLevel,
                            includeJoliet = inspected.hasJoliet,
                            includeRockRidge = inspected.hasRockRidge,
                            includeUdf = hasUdf,
                            udfRevision = udfRev,
                            outputFormat = outputFormat,
                            sectorMode = sectorMode,
                            copyProtectionEnabled = inspected.hasCopyProtection
                        ),
                        capacityConfig = DiscCapacityConfig(
                            mediaPreset = mediaPreset,
                            totalSectors = mediaPreset.defaultSectors,
                            sectorMode = sectorMode
                        ),
                        metadata = DiscMetadata(
                            volumeLabel = inspected.volumeLabel.ifBlank { "IMPORTED_DISC" },
                            systemId = inspected.systemId.ifBlank { "ANDROID_DISCFORGE" },
                            publisherId = inspected.publisherId,
                            applicationId = inspected.applicationId.ifBlank { "DISCFORGE_AUTHORING_ENGINE" }
                        ),
                        bootConfig = importedBootConfig,
                        statusBanner = "Loaded '${inspected.filename}' (${inspected.fileCount} files, zero-copy$bootStatusNote)"
                    )
                }

                _projectState.value = newState
                _processingMessage.value = null
                onComplete()
            } catch (e: Exception) {
                Log.e(TAG, "Import to workspace failed", e)
                _processingMessage.value = null
                _explorerStatus.value = "Failed to load image into Author: ${e.localizedMessage}"
            }
        }
    }

    private fun ensureExtrasAndCdgFolder(root: DiscFolder): DiscFolder {
        var nextRoot = root
        var extrasFolder = nextRoot.children
            .filterIsInstance<DiscFolder>()
            .firstOrNull { it.name.equals("EXTRAS_DATA", ignoreCase = true) || it.name.equals("DATA", ignoreCase = true) }
        if (extrasFolder == null) {
            nextRoot = DiscTreeManager.createSubfolder(nextRoot, "root", "EXTRAS_DATA")
            extrasFolder = nextRoot.children
                .filterIsInstance<DiscFolder>()
                .firstOrNull { it.name.equals("EXTRAS_DATA", ignoreCase = true) }
        }
        if (extrasFolder != null) {
            val hasCdgDir = extrasFolder.children
                .filterIsInstance<DiscFolder>()
                .any { it.name.equals("CDG_LYRICS", ignoreCase = true) }
            if (!hasCdgDir) {
                nextRoot = DiscTreeManager.createSubfolder(nextRoot, extrasFolder.id, "CDG_LYRICS")
            }
        }
        return nextRoot
    }

    private fun syncEnhancedCdgFolderIfNeeded(
        root: DiscFolder,
        capacityConfig: DiscCapacityConfig,
        audioCdMeta: AudioCdDiscMetadata,
        trackMetaMap: Map<String, AudioTrackMetadata>,
        templateId: DiscTemplateId?
    ): DiscFolder {
        val isAudioEnhanced = (templateId == DiscTemplateId.AUDIO_CD || capacityConfig.sectorMode == SectorMode.AUDIO_2352) &&
            audioCdMeta.isEnhancedCdExtra
        if (!isAudioEnhanced) return root

        val workingRoot = ensureExtrasAndCdgFolder(root)
        val extrasFolder = workingRoot.children
            .filterIsInstance<DiscFolder>()
            .firstOrNull { it.name.equals("EXTRAS_DATA", ignoreCase = true) || it.name.equals("DATA", ignoreCase = true) }
            ?: return workingRoot
        val cdgFolder = extrasFolder.children
            .filterIsInstance<DiscFolder>()
            .firstOrNull { it.name.equals("CDG_LYRICS", ignoreCase = true) }
            ?: return workingRoot

        val orderedTracks = AudioCdEngine.collectOrderedAudioTracks(workingRoot)
        val generatedEntries = mutableListOf<DiscFile>()
        orderedTracks.forEachIndexed { idx, trackFile ->
            val tMeta = trackMetaMap[trackFile.id]
            if (tMeta != null && tMeta.cdgEnabled && tMeta.cdgLyricsText.isNotBlank()) {
                val trackNum = idx + 1
                val title = tMeta.title.ifBlank { trackFile.name.substringBeforeLast('.') }
                val artist = tMeta.performer.ifBlank { audioCdMeta.albumPerformer }
                val durMs = (AudioCdEngine.estimateAudioCdTrackSectors(trackFile) * 1000L) / 75L
                val stem = "%02d_%s".format(
                    trackNum,
                    title.replace(Regex("[^a-zA-Z0-9_-]"), "_").trim('_').ifBlank { "track" }
                )
                val cdgBytes = CdgLyricsEngine.generateCdgFileBytes(
                    rawLyricsText = tMeta.cdgLyricsText,
                    trackTitle = title,
                    artist = artist,
                    durationMs = durMs,
                    palette = tMeta.cdgPalette
                )
                val lrcBytes = CdgLyricsEngine.convertTxtToLrc(
                    rawText = tMeta.cdgLyricsText,
                    trackTitle = title,
                    artist = artist,
                    durationMs = durMs
                ).toByteArray(Charsets.UTF_8)
                val txtBytes = tMeta.cdgLyricsText.toByteArray(Charsets.UTF_8)

                generatedEntries.add(
                    DiscFile(
                        id = "auto_cdg_${trackFile.id}",
                        name = "$stem.cdg",
                        parentId = cdgFolder.id,
                        extension = "CDG",
                        source = FileContentSource.InMemoryBytes(cdgBytes)
                    )
                )
                generatedEntries.add(
                    DiscFile(
                        id = "auto_lrc_${trackFile.id}",
                        name = "$stem.lrc",
                        parentId = cdgFolder.id,
                        extension = "LRC",
                        source = FileContentSource.InMemoryBytes(lrcBytes)
                    )
                )
                generatedEntries.add(
                    DiscFile(
                        id = "auto_txt_${trackFile.id}",
                        name = "$stem.txt",
                        parentId = cdgFolder.id,
                        extension = "TXT",
                        source = FileContentSource.InMemoryBytes(txtBytes)
                    )
                )
            }
        }

        val generatedNamesLower = generatedEntries.map { it.name.lowercase(Locale.US) }.toSet()
        val preservedUserChildren = cdgFolder.children.filter { entry ->
            val isAuto = entry.id.startsWith("auto_cdg_") || entry.id.startsWith("auto_lrc_") || entry.id.startsWith("auto_txt_")
            !isAuto && entry.name.lowercase(Locale.US) !in generatedNamesLower
        }
        val mergedChildren = preservedUserChildren + generatedEntries
        if (mergedChildren == cdgFolder.children) return workingRoot

        fun replaceFolder(folder: DiscFolder): DiscFolder {
            if (folder.id == cdgFolder.id) return folder.copy(children = mergedChildren)
            return folder.copy(
                children = folder.children.map { child ->
                    if (child is DiscFolder) replaceFolder(child) else child
                }
            )
        }
        return replaceFolder(workingRoot)
    }

    private fun DiscProjectUiState.withSyncedCue(newRoot: DiscFolder, banner: String? = null): DiscProjectUiState {
        val syncedRoot = syncEnhancedCdgFolderIfNeeded(
            root = newRoot,
            capacityConfig = capacityConfig,
            audioCdMeta = audioCdMetadata,
            trackMetaMap = trackMetadataMap,
            templateId = activeTemplate?.id
        )
        val updatedCue = if (!cueManuallyEdited && fsConfig.outputFormat.hasSidecarSheet) {
            buildDefaultCueForState(
                root = syncedRoot,
                fsConfig = fsConfig,
                capacityConfig = capacityConfig,
                volumeLabel = metadata.volumeLabel,
                publisherId = metadata.publisherId,
                audioCdMeta = audioCdMetadata,
                trackMetaMap = trackMetadataMap,
                projectName = projectName,
                templateId = activeTemplate?.id
            )
        } else cueSheetText
        return copy(
            rootFolder = syncedRoot,
            cueSheetText = updatedCue,
            statusBanner = banner ?: statusBanner
        )
    }

    private fun buildPlannedDescriptorsAndTitles(
        root: DiscFolder,
        fsConfig: FileSystemConfig,
        capacityConfig: DiscCapacityConfig,
        audioCdMeta: AudioCdDiscMetadata,
        trackMetaMap: Map<String, AudioTrackMetadata>,
        templateId: DiscTemplateId?
    ): Pair<List<DiscTrackDescriptor>, List<String>> {
        val track01IsMode2 = capacityConfig.sectorMode == SectorMode.MODE_2_FORM_1_2048 ||
            capacityConfig.sectorMode == SectorMode.MODE_2_FORM_2_2324
        if (templateId == DiscTemplateId.AUDIO_DATA_CD) {
            val (dataRoot, audioTracks) = AudioCdEngine.collectMixedDataAndAudio(root)
            val estDataSectors = CapacityCalculator.calculate(
                root = dataRoot,
                fsConfig = fsConfig,
                capacityConfig = capacityConfig,
                bootConfig = BootConfig()
            ).totalSectorsRequired.coerceAtLeast(300L)
            val gap = if (audioTracks.isNotEmpty()) 150L else 0L
            val list = buildList {
                add(
                    DiscTrackDescriptor(
                        trackNumber = 1,
                        modeLabel = if (track01IsMode2) "MODE2_RAW" else "MODE1_RAW",
                        sectorSize = 2352,
                        startLba = 0L,
                        frameCount = estDataSectors,
                        pregapFrames = 150L,
                        controlFlags = 0x14,
                        isAudio = false,
                        isMode2 = track01IsMode2
                    )
                )
                var cursor = estDataSectors + gap
                audioTracks.forEachIndexed { idx, file ->
                    val secCnt = AudioCdEngine.estimateAudioCdTrackSectors(file)
                    val pregap = if (idx == 0) gap else (trackMetaMap[file.id]?.index00PauseFrames?.takeIf { it > 0L } ?: 150L)
                    add(
                        DiscTrackDescriptor(
                            trackNumber = idx + 2,
                            modeLabel = "AUDIO",
                            sectorSize = 2352,
                            startLba = cursor,
                            frameCount = secCnt,
                            pregapFrames = pregap,
                            controlFlags = 0x10,
                            isAudio = true,
                            isMode2 = false
                        )
                    )
                    cursor += secCnt
                }
            }
            return list to audioTracks.map { it.name }
        }
        if (capacityConfig.sectorMode == SectorMode.AUDIO_2352) {
            val audioTracks = AudioCdEngine.collectOrderedAudioTracks(root)
            val extraDataRoot = if (audioCdMeta.isEnhancedCdExtra) {
                AudioCdEngine.collectEnhancedExtraDataRoot(root)
            } else null
            var cursor = 0L
            val list = buildList {
                audioTracks.forEachIndexed { idx, file ->
                    val secCnt = AudioCdEngine.estimateAudioCdTrackSectors(file)
                    val tMeta = trackMetaMap[file.id]
                    val hasCdg = tMeta != null && tMeta.cdgEnabled && tMeta.cdgLyricsText.isNotBlank()
                    val pregap = if (idx == 0) 0L else (tMeta?.index00PauseFrames?.takeIf { it > 0L } ?: 150L)
                    add(
                        DiscTrackDescriptor(
                            trackNumber = idx + 1,
                            modeLabel = if (hasCdg) "CDG" else "AUDIO",
                            sectorSize = if (hasCdg) 2448 else 2352,
                            startLba = cursor,
                            frameCount = secCnt,
                            pregapFrames = pregap,
                            controlFlags = 0x10,
                            isAudio = true,
                            isMode2 = false,
                            hasSubchannel = hasCdg
                        )
                    )
                    cursor += secCnt
                }
                if (extraDataRoot != null) {
                    val estExtra = CapacityCalculator.calculate(
                        root = extraDataRoot,
                        fsConfig = fsConfig.copy(preset = FileSystemPreset.ISO_9660_JOLIET, includeJoliet = true, includeUdf = false),
                        capacityConfig = DiscCapacityConfig(mediaPreset = DiscMediaPreset.CD_R_700, totalSectors = 300L, sectorMode = SectorMode.MODE_1_2048),
                        bootConfig = BootConfig()
                    ).totalSectorsRequired.coerceAtLeast(300L)
                    add(
                        DiscTrackDescriptor(
                            trackNumber = audioTracks.size + 1,
                            modeLabel = "MODE1_RAW",
                            sectorSize = 2352,
                            startLba = cursor + 150L,
                            frameCount = estExtra,
                            pregapFrames = 150L,
                            controlFlags = 0x14,
                            isAudio = false,
                            isMode2 = false
                        )
                    )
                }
            }
            return list to audioTracks.map { it.name }
        }
        val estDataSectors = CapacityCalculator.calculate(
            root = root,
            fsConfig = fsConfig,
            capacityConfig = capacityConfig,
            bootConfig = BootConfig()
        ).totalSectorsRequired.coerceAtLeast(150L)
        return listOf(
            DiscTrackDescriptor(
                trackNumber = 1,
                modeLabel = if (track01IsMode2) "MODE2_RAW" else "MODE1_RAW",
                sectorSize = 2352,
                startLba = 0L,
                frameCount = estDataSectors,
                pregapFrames = 150L,
                controlFlags = 0x14,
                isAudio = false,
                isMode2 = track01IsMode2
            )
        ) to emptyList()
    }

    private fun buildDefaultCueForState(
        root: DiscFolder,
        fsConfig: FileSystemConfig,
        capacityConfig: DiscCapacityConfig,
        volumeLabel: String,
        publisherId: String,
        audioCdMeta: AudioCdDiscMetadata = AudioCdDiscMetadata(),
        trackMetaMap: Map<String, AudioTrackMetadata> = emptyMap(),
        projectName: String = "",
        templateId: DiscTemplateId? = null
    ): String {
        if (!fsConfig.outputFormat.hasSidecarSheet) return ""
        val baseTitle = audioCdMeta.albumTitle.ifBlank {
            projectName.takeUnless { it.isBlank() || it.startsWith("Untitled", true) || it == "New Disc Project" } ?: ""
        }.ifBlank { volumeLabel }
        val cleanStem = baseTitle.trim()
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
            .lowercase()
            .ifBlank { "disc_image" }
        val primaryFilename = "$cleanStem.${fsConfig.outputFormat.extension}"
        val defaultIsMode2 = capacityConfig.sectorMode == SectorMode.MODE_2_FORM_1_2048 ||
            capacityConfig.sectorMode == SectorMode.MODE_2_FORM_2_2324

        when (fsConfig.outputFormat) {
            OutputImageFormat.CCD_BIN -> {
                val (tracks, _) = buildPlannedDescriptorsAndTitles(
                    root = root,
                    fsConfig = fsConfig,
                    capacityConfig = capacityConfig,
                    audioCdMeta = audioCdMeta,
                    trackMetaMap = trackMetaMap,
                    templateId = templateId
                )
                val totalSecs = tracks.lastOrNull()?.let { it.startLba + it.frameCount }?.coerceAtLeast(150L) ?: 150L
                return CcdCueSheetParser.buildCcdDescriptor(
                    tracks = tracks,
                    totalSectors = totalSecs,
                    defaultIsMode2 = defaultIsMode2
                )
            }
            OutputImageFormat.TOC_BIN -> {
                val (tracks, titles) = buildPlannedDescriptorsAndTitles(
                    root = root,
                    fsConfig = fsConfig,
                    capacityConfig = capacityConfig,
                    audioCdMeta = audioCdMeta,
                    trackMetaMap = trackMetaMap,
                    templateId = templateId
                )
                val audioTrackFiles = if (templateId == DiscTemplateId.AUDIO_DATA_CD) {
                    AudioCdEngine.collectMixedDataAndAudio(root).second
                } else if (capacityConfig.sectorMode == SectorMode.AUDIO_2352) {
                    AudioCdEngine.collectOrderedAudioTracks(root)
                } else emptyList()
                return OpticalContainerCodec.buildCdrdaoTocDescriptor(
                    binFilename = primaryFilename,
                    tracks = tracks,
                    defaultIsMode2 = defaultIsMode2,
                    discMeta = if (audioTrackFiles.isNotEmpty()) audioCdMeta else null,
                    trackTitles = titles,
                    trackMetaList = audioTrackFiles.map { trackMetaMap[it.id] ?: AudioTrackMetadata() },
                    copyProtectionEnabled = fsConfig.copyProtectionEnabled
                )
            }
            OutputImageFormat.MDF_MDS -> {
                val (tracks, titles) = buildPlannedDescriptorsAndTitles(
                    root = root,
                    fsConfig = fsConfig,
                    capacityConfig = capacityConfig,
                    audioCdMeta = audioCdMeta,
                    trackMetaMap = trackMetaMap,
                    templateId = templateId
                )
                return CcdCueSheetParser.buildMdsSheetText(
                    imageFilename = primaryFilename,
                    tracks = tracks,
                    defaultIsMode2 = defaultIsMode2,
                    volumeLabel = volumeLabel.ifBlank { baseTitle },
                    trackTitles = titles,
                    copyProtectionEnabled = fsConfig.copyProtectionEnabled
                )
            }
            else -> Unit
        }

        val binName = primaryFilename
        if (templateId == DiscTemplateId.AUDIO_DATA_CD) {
            val (dataRoot, audioTracks) = AudioCdEngine.collectMixedDataAndAudio(root)
            val estDataSectors = CapacityCalculator.calculate(
                root = dataRoot,
                fsConfig = fsConfig,
                capacityConfig = capacityConfig,
                bootConfig = BootConfig()
            ).totalSectorsRequired.coerceAtLeast(300L)
            val dataMode = when (capacityConfig.sectorMode) {
                SectorMode.MODE_2_FORM_1_2048, SectorMode.MODE_2_FORM_2_2324 -> "MODE2/2352"
                else -> "MODE1/2352"
            }
            return AudioCdEngine.buildMixedAudioDataCueSheet(
                binFilename = binName,
                volumeLabel = volumeLabel.ifBlank { baseTitle },
                dataTrackMode = dataMode,
                dataTrackSectors = estDataSectors,
                dataPregapGapSectors = if (audioTracks.isNotEmpty()) 150L else 0L,
                audioTrackTitles = audioTracks.map { it.name },
                audioTrackSectorCounts = audioTracks.map { AudioCdEngine.estimateAudioCdTrackSectors(it) },
                discMeta = audioCdMeta,
                audioTrackMetaList = audioTracks.map { trackMetaMap[it.id] ?: AudioTrackMetadata() },
                copyProtectionEnabled = fsConfig.copyProtectionEnabled
            )
        }
        if (capacityConfig.sectorMode == SectorMode.AUDIO_2352) {
            val tracks = AudioCdEngine.collectOrderedAudioTracks(root)
            val trackSectors = tracks.map { AudioCdEngine.estimateAudioCdTrackSectors(it) }
            val baseCue = AudioCdEngine.buildAudioCdCueSheet(
                binFilename = binName,
                title = baseTitle.ifBlank { "My Audio Album" },
                performer = audioCdMeta.albumPerformer.ifBlank { publisherId.ifBlank { "Artist" } },
                trackTitles = tracks.map { it.name },
                trackSectorCounts = trackSectors,
                discMeta = audioCdMeta,
                trackMetaList = tracks.map { trackMetaMap[it.id] ?: AudioTrackMetadata() }
            )
            val extraDataRoot = if (audioCdMeta.isEnhancedCdExtra) {
                AudioCdEngine.collectEnhancedExtraDataRoot(root)
            } else null
            return if (extraDataRoot != null && tracks.isNotEmpty()) {
                val extraStart = trackSectors.sum()
                val hasCdgDir = DiscTreeManager.findFolder(extraDataRoot, "root")?.children
                    ?.filterIsInstance<DiscFolder>()?.any { it.name.equals("CDG_LYRICS", ignoreCase = true) } == true ||
                    tracks.any { trackMetaMap[it.id]?.let { m -> m.cdgEnabled && m.cdgLyricsText.isNotBlank() } == true }
                buildString {
                    append(baseCue.trimEnd())
                    appendLine()
                    appendLine("  REM SESSION 02 (CD-Extra Data)")
                    if (hasCdgDir) {
                        appendLine("  REM CDG_LYRICS_DIR \"CDG_LYRICS/\"")
                    }
                    appendLine("  TRACK %02d MODE1/2352".format(tracks.size + 1))
                    appendLine("    TITLE \"CD-Extra Data\"")
                    appendLine("    INDEX 00 ${AudioCdEngine.formatCdMsf(extraStart)}")
                    appendLine("    INDEX 01 ${AudioCdEngine.formatCdMsf(extraStart + 150L)}")
                }
            } else baseCue
        }
        val mode = when (capacityConfig.sectorMode) {
            SectorMode.MODE_2_FORM_1_2048, SectorMode.MODE_2_FORM_2_2324 -> "MODE2/2352"
            SectorMode.AUDIO_2352 -> "AUDIO"
            SectorMode.MODE_1_2048 -> "MODE1/2352"
        }
        return buildString {
            if (fsConfig.copyProtectionEnabled) {
                appendLine("REM COPY_PROTECTION ON")
            }
            appendLine("FILE \"$binName\" BINARY")
            appendLine("  TRACK 01 $mode")
            appendLine("    INDEX 01 00:00:00")
        }
    }

    fun clearWorkspace() {
        _projectState.update { state ->
            val emptyRoot = DiscFolder(id = "root", name = "ROOT", parentId = null)
            val restoredRoot = if (state.isMixedAudioDataProject) {
                val (r1, _) = ensureSpecialFolder(emptyRoot, "DATA")
                val (r2, _) = ensureSpecialFolder(r1, "AUDIO_TRACKS")
                r2
            } else {
                emptyRoot
            }
            state.copy(
                currentFolderId = "root",
                searchQuery = "",
                trackMetadataMap = emptyMap(),
                audioCdMetadata = state.audioCdMetadata.copy(isEnhancedCdExtra = false),
                cueManuallyEdited = false
            ).withSyncedCue(restoredRoot, "Workspace cleared")
        }
    }

    fun cancelExplorerTask() {
        activeExplorerTaskJob?.cancel()
    }

    fun extractSingleFile(entry: InspectedDiscEntry, destUri: Uri) {
        val source = activeSectorSource ?: return
        activeExplorerTaskJob?.cancel()
        activeExplorerTaskJob = viewModelScope.launch {
            val total = entry.sizeBytes.coerceAtLeast(1L)
            var lastUiMs = 0L
            var lastPct = -1
            _explorerTaskProgress.value = ExplorerTaskProgress(
                title = "Extracting File",
                detail = entry.name,
                percent = 0,
                completedItems = 0,
                totalItems = 1,
                bytesProcessed = 0L,
                totalBytes = entry.sizeBytes,
                isRunning = true
            )
            try {
                _extractionProgress.value = "Extracting ${entry.name} (0%)..."
                appContext.contentResolver.openOutputStream(destUri, "wt")?.use { out ->
                    imageReader.extractEntryToStream(source, entry, out) { done, _ ->
                        val pct = ((done.toDouble() / total.toDouble()) * 100.0).toInt().coerceIn(0, 100)
                        val now = System.currentTimeMillis()
                        if (now - lastUiMs >= 60L || pct != lastPct) {
                            lastUiMs = now
                            lastPct = pct
                            _explorerTaskProgress.value = ExplorerTaskProgress(
                                title = "Extracting File",
                                detail = "${entry.name} (${CapacityCalculator.formatBytes(done)} / ${CapacityCalculator.formatBytes(entry.sizeBytes)})",
                                percent = pct,
                                completedItems = if (pct >= 100) 1 else 0,
                                totalItems = 1,
                                bytesProcessed = done,
                                totalBytes = entry.sizeBytes,
                                isRunning = true
                            )
                        }
                    }
                } ?: throw IllegalStateException("Cannot open destination URI")
                val doneMsg = "Extracted '${entry.name}' (100%)"
                _extractionProgress.value = doneMsg
                _explorerTaskProgress.value = ExplorerTaskProgress(
                    title = "Extraction Completed",
                    detail = doneMsg,
                    percent = 100,
                    completedItems = 1,
                    totalItems = 1,
                    bytesProcessed = entry.sizeBytes,
                    totalBytes = entry.sizeBytes,
                    isRunning = false,
                    isCompleted = true
                )
            } catch (e: CancellationException) {
                SafDocumentHelper.deleteDocumentSilently(appContext, destUri)
                val cancelMsg = "Extraction of '${entry.name}' cancelled"
                _extractionProgress.value = cancelMsg
                _explorerTaskProgress.value = ExplorerTaskProgress(
                    title = "Extraction Cancelled",
                    detail = cancelMsg,
                    percent = 0,
                    isRunning = false,
                    isError = true
                )
            } catch (e: Exception) {
                Log.e(TAG, "Extraction failed", e)
                SafDocumentHelper.deleteDocumentSilently(appContext, destUri)
                val err = "Extraction failed: ${e.localizedMessage}"
                _extractionProgress.value = err
                _explorerTaskProgress.value = ExplorerTaskProgress(
                    title = "Extraction Failed",
                    detail = err,
                    percent = 0,
                    isRunning = false,
                    isError = true
                )
            }
        }
    }

    fun extractAllToTree(
        treeUri: Uri,
        folderPrefix: String? = null,
        selectedPaths: Set<String>? = null
    ) {
        val source = activeSectorSource ?: return
        val inspected = _inspectedImage.value ?: return
        activeExplorerTaskJob?.cancel()
        activeExplorerTaskJob = viewModelScope.launch {
            val taskId = "extract_${System.currentTimeMillis()}"
            val label = when {
                !selectedPaths.isNullOrEmpty() -> "${selectedPaths.size} selected item(s)"
                folderPrefix != null -> folderPrefix
                else -> inspected.filename
            }
            beginBackgroundTask(
                taskId = taskId,
                title = "Extracting $label",
                message = "Preparing extraction (0%)..."
            )
            _explorerTaskProgress.value = ExplorerTaskProgress(
                title = "Extracting $label",
                detail = "Scanning disc entries...",
                percent = 0,
                isRunning = true
            )
            try {
                val targetEntries = when {
                    !selectedPaths.isNullOrEmpty() ->
                        imageReader.resolveSelectedEntries(inspected.entries, selectedPaths)
                    folderPrefix != null ->
                        inspected.entries.filter { entry ->
                            entry.path == folderPrefix || entry.path.startsWith("$folderPrefix/")
                        }
                    else -> inspected.entries
                }
                val dirs = targetEntries.filter { it.isDirectory }
                val files = targetEntries.filter { !it.isDirectory }
                val totalAllBytes = files.sumOf { it.sizeBytes.coerceAtLeast(0L) }
                val folderStripPrefix = folderPrefix?.substringBeforeLast('/').orEmpty()

                fun relativePathFor(discPath: String): String {
                    return if (folderPrefix != null && folderStripPrefix.isNotEmpty()) {
                        discPath.removePrefix(folderStripPrefix).trim('/')
                    } else {
                        discPath.trim('/')
                    }
                }

                withContext(Dispatchers.IO) {
                    for (dir in dirs) {
                        currentCoroutineContext().ensureActive()
                        val rel = relativePathFor(dir.path)
                        if (rel.isNotEmpty()) {
                            SafDocumentHelper.ensureSubfolderInTree(appContext, treeUri, rel)
                        }
                    }
                }

                var batchAction: FileConflictAction? = null
                var extractedCount = 0
                var cancelledFile: String? = null
                var completedBytesBeforeFile = 0L
                var lastUiMs = 0L
                var lastPct = -1

                for ((index, file) in files.withIndex()) {
                    currentCoroutineContext().ensureActive()
                    val relPath = relativePathFor(file.path)
                    val parentRel = relPath.substringBeforeLast('/', "")
                    val parentDirUri = withContext(Dispatchers.IO) {
                        SafDocumentHelper.ensureSubfolderInTree(appContext, treeUri, parentRel)
                    }
                    val existingUri = withContext(Dispatchers.IO) {
                        SafDocumentHelper.findChildDocument(appContext, treeUri, parentDirUri, file.name)
                    }
                    val chosenAction = if (existingUri != null) {
                        batchAction ?: run {
                            val decision = requestConflictDecision(
                                filename = file.name,
                                targetLocation = parentRel.ifBlank { "Selected Folder" },
                                detailMessage = "\"${file.name}\" already exists in the destination folder. Choose Overwrite, Copy, or Cancel.",
                                remainingConflictCount = (files.size - index - 1).coerceAtLeast(0)
                            )
                            if (decision.applyToAll) batchAction = decision.action
                            decision.action
                        }
                    } else null

                    if (chosenAction == FileConflictAction.CANCEL) {
                        cancelledFile = file.name
                        break
                    }

                    fun publishExtractPercent(doneInCurrentFile: Long) {
                        val overallDone = completedBytesBeforeFile + doneInCurrentFile
                        val pct = if (totalAllBytes > 0L) {
                            ((overallDone.toDouble() / totalAllBytes.toDouble()) * 100.0).toInt().coerceIn(0, 100)
                        } else {
                            (((index + 1).toDouble() / files.size.coerceAtLeast(1).toDouble()) * 100.0).toInt().coerceIn(0, 100)
                        }
                        val now = System.currentTimeMillis()
                        if (now - lastUiMs >= 60L || pct != lastPct) {
                            lastUiMs = now
                            lastPct = pct
                            val detail = "(${index + 1}/${files.size}) ${file.name}"
                            _extractionProgress.value = "Extracting ($pct%): $detail"
                            _explorerTaskProgress.value = ExplorerTaskProgress(
                                title = "Extracting $label",
                                detail = detail,
                                percent = pct,
                                completedItems = index,
                                totalItems = files.size,
                                bytesProcessed = overallDone,
                                totalBytes = totalAllBytes,
                                isRunning = true
                            )
                            updateBackgroundTaskProgress(
                                taskId = taskId,
                                detail = "($pct%) $detail",
                                progressFloat = pct / 100f
                            )
                        }
                    }

                    publishExtractPercent(0L)

                    val outStream = withContext(Dispatchers.IO) {
                        when {
                            existingUri != null && chosenAction == FileConflictAction.OVERWRITE -> {
                                SafDocumentHelper.openOverwriteOutputStream(
                                    context = appContext,
                                    treeUri = treeUri,
                                    parentDocUri = parentDirUri,
                                    existingUri = existingUri,
                                    filename = file.name
                                )
                            }
                            existingUri != null && chosenAction == FileConflictAction.COPY -> {
                                val copyName = SafDocumentHelper.makeUniqueCopyFilenameInDirectory(
                                    context = appContext,
                                    treeUri = treeUri,
                                    parentDocUri = parentDirUri,
                                    desiredName = file.name
                                )
                                val outUri = SafDocumentHelper.createFileInDirectory(appContext, parentDirUri, copyName)
                                appContext.contentResolver.openOutputStream(outUri, "wt")
                                    ?: throw IllegalStateException("Cannot open destination URI for $copyName")
                            }
                            else -> {
                                val outUri = SafDocumentHelper.createFileInDirectory(appContext, parentDirUri, file.name)
                                appContext.contentResolver.openOutputStream(outUri, "wt")
                                    ?: throw IllegalStateException("Cannot open destination URI for ${file.name}")
                            }
                        }
                    }
                    outStream.use { out ->
                        imageReader.extractEntryToStream(source, file, out) { done, _ ->
                            publishExtractPercent(done)
                        }
                    }
                    completedBytesBeforeFile += file.sizeBytes.coerceAtLeast(0L)
                    extractedCount++
                }

                if (cancelledFile != null) {
                    val cancelMsg = "Extraction cancelled: '$cancelledFile' already exists ($extractedCount/${files.size} written)"
                    _extractionProgress.value = cancelMsg
                    _explorerTaskProgress.value = ExplorerTaskProgress(
                        title = "Extraction Cancelled",
                        detail = cancelMsg,
                        percent = 0,
                        completedItems = extractedCount,
                        totalItems = files.size,
                        bytesProcessed = completedBytesBeforeFile,
                        totalBytes = totalAllBytes,
                        isRunning = false,
                        isError = true
                    )
                    finishBackgroundTask(
                        taskId = taskId,
                        title = "Extraction Cancelled",
                        message = cancelMsg,
                        isSuccess = false
                    )
                } else {
                    val doneMsg = "Extracted $extractedCount file(s) successfully (100%)"
                    _extractionProgress.value = doneMsg
                    _explorerTaskProgress.value = ExplorerTaskProgress(
                        title = "Extraction Completed",
                        detail = doneMsg,
                        percent = 100,
                        completedItems = extractedCount,
                        totalItems = files.size,
                        bytesProcessed = totalAllBytes,
                        totalBytes = totalAllBytes,
                        isRunning = false,
                        isCompleted = true
                    )
                    finishBackgroundTask(
                        taskId = taskId,
                        title = "Extraction Completed",
                        message = doneMsg,
                        isSuccess = true
                    )
                }
            } catch (e: CancellationException) {
                val cancelMsg = "Extraction cancelled by user"
                _extractionProgress.value = cancelMsg
                _explorerTaskProgress.value = ExplorerTaskProgress(
                    title = "Extraction Cancelled",
                    detail = cancelMsg,
                    percent = 0,
                    isRunning = false,
                    isError = true
                )
                finishBackgroundTask(
                    taskId = taskId,
                    title = "Extraction Cancelled",
                    message = cancelMsg,
                    isSuccess = false
                )
            } catch (e: Exception) {
                Log.e(TAG, "Batch extraction failed", e)
                val err = e.localizedMessage ?: "Extraction error"
                _extractionProgress.value = "Extraction error: $err"
                _explorerTaskProgress.value = ExplorerTaskProgress(
                    title = "Extraction Failed",
                    detail = err,
                    percent = 0,
                    isRunning = false,
                    isError = true
                )
                finishBackgroundTask(
                    taskId = taskId,
                    title = "Extraction Failed",
                    message = err,
                    isSuccess = false
                )
            }
        }
    }

    fun extractEntriesToZip(
        destUri: Uri,
        folderPrefix: String? = null,
        selectedPaths: Set<String>? = null
    ) {
        val source = activeSectorSource ?: return
        val inspected = _inspectedImage.value ?: return
        activeExplorerTaskJob?.cancel()
        activeExplorerTaskJob = viewModelScope.launch {
            val taskId = "extract_zip_${System.currentTimeMillis()}"
            val label = when {
                !selectedPaths.isNullOrEmpty() -> "${selectedPaths.size} selected item(s)"
                folderPrefix != null -> folderPrefix
                else -> inspected.filename
            }
            beginBackgroundTask(
                taskId = taskId,
                title = "Archiving $label to .ZIP",
                message = "Compressing disc files (0%)..."
            )
            _explorerTaskProgress.value = ExplorerTaskProgress(
                title = "Creating .ZIP Archive",
                detail = "Preparing $label...",
                percent = 0,
                isRunning = true
            )
            try {
                val targetEntries = when {
                    !selectedPaths.isNullOrEmpty() ->
                        imageReader.resolveSelectedEntries(inspected.entries, selectedPaths)
                    folderPrefix != null ->
                        inspected.entries.filter { entry ->
                            entry.path == folderPrefix || entry.path.startsWith("$folderPrefix/")
                        }
                    else -> inspected.entries
                }
                if (targetEntries.isEmpty()) {
                    throw IllegalStateException("No matching files or folders selected.")
                }
                val fileCountTotal = targetEntries.count { !it.isDirectory }
                val totalBytesAll = targetEntries.filter { !it.isDirectory }.sumOf { it.sizeBytes.coerceAtLeast(0L) }
                var lastUiMs = 0L
                var lastPct = -1

                val compressedCount = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(destUri, "wt")?.use { out ->
                        imageReader.extractEntriesToZipStream(
                            source = source,
                            entries = targetEntries,
                            output = out
                        ) { idx, totalFiles, currentName, doneBytes, totalBytes ->
                            val pct = if (totalBytes > 0L) {
                                ((doneBytes.toDouble() / totalBytes.toDouble()) * 100.0).toInt().coerceIn(0, 100)
                            } else {
                                ((idx.toDouble() / totalFiles.coerceAtLeast(1).toDouble()) * 100.0).toInt().coerceIn(0, 100)
                            }
                            val now = System.currentTimeMillis()
                            if (now - lastUiMs >= 60L || pct != lastPct || idx >= totalFiles) {
                                lastUiMs = now
                                lastPct = pct
                                val detail = "($idx/$totalFiles) $currentName"
                                _extractionProgress.value = "Compressing to .ZIP ($pct%): $detail"
                                _explorerTaskProgress.value = ExplorerTaskProgress(
                                    title = "Creating .ZIP Archive",
                                    detail = detail,
                                    percent = pct,
                                    completedItems = idx,
                                    totalItems = totalFiles,
                                    bytesProcessed = doneBytes,
                                    totalBytes = totalBytes,
                                    isRunning = true
                                )
                                updateBackgroundTaskProgress(taskId, "($pct%) $detail", pct / 100f)
                            }
                        }
                    } ?: throw IllegalStateException("Cannot open destination .ZIP file")
                }

                val doneMsg = "Compressed $compressedCount file(s) into .ZIP (100%)"
                _extractionProgress.value = doneMsg
                _explorerTaskProgress.value = ExplorerTaskProgress(
                    title = "ZIP Archive Completed",
                    detail = doneMsg,
                    percent = 100,
                    completedItems = fileCountTotal,
                    totalItems = fileCountTotal,
                    bytesProcessed = totalBytesAll,
                    totalBytes = totalBytesAll,
                    isRunning = false,
                    isCompleted = true
                )
                finishBackgroundTask(
                    taskId = taskId,
                    title = "ZIP Archive Completed",
                    message = doneMsg,
                    isSuccess = true
                )
            } catch (e: CancellationException) {
                SafDocumentHelper.deleteDocumentSilently(appContext, destUri)
                val cancelMsg = "ZIP extraction cancelled"
                _extractionProgress.value = cancelMsg
                _explorerTaskProgress.value = ExplorerTaskProgress(
                    title = "ZIP Extraction Cancelled",
                    detail = cancelMsg,
                    percent = 0,
                    isRunning = false,
                    isError = true
                )
                finishBackgroundTask(taskId, "ZIP Extraction Cancelled", cancelMsg, isSuccess = false)
            } catch (e: Exception) {
                Log.e(TAG, "ZIP extraction failed", e)
                SafDocumentHelper.deleteDocumentSilently(appContext, destUri)
                val err = e.localizedMessage ?: "ZIP extraction failed"
                _extractionProgress.value = "ZIP extraction error: $err"
                _explorerTaskProgress.value = ExplorerTaskProgress(
                    title = "ZIP Extraction Failed",
                    detail = err,
                    percent = 0,
                    isRunning = false,
                    isError = true
                )
                finishBackgroundTask(taskId, "ZIP Extraction Failed", err, isSuccess = false)
            }
        }
    }

    // ---------------- Audio CD Explorer (.CUE / .BIN) & Ripper ----------------

    fun openCueSheetForExplorer(uri: Uri) {
        stopAudioTrackPreview()
        viewModelScope.launch {
            _isInspecting.value = true
            _processingMessage.value = "Processing..... Parsing .CUE sheet..."
            _explorerStatus.value = null
            _checksumResult.value = null
            try {
                runCatching {
                    appContext.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                val resolvedName = withContext(Dispatchers.IO) {
                    SafDocumentHelper.resolveDisplayName(appContext, uri) ?: "disc_sheet.cue"
                }
                openCueSheetInternal(uri, resolvedName)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to open .CUE in Explorer", e)
                _explorerStatus.value = "Failed to open .CUE: ${e.localizedMessage}"
            } finally {
                _isInspecting.value = false
                _processingMessage.value = null
            }
        }
    }

    private suspend fun openCueSheetInternal(uri: Uri, cueName: String) {
        val cueText = withContext(Dispatchers.IO) {
            appContext.contentResolver.openInputStream(uri)?.use { ins ->
                ins.bufferedReader().readText()
            } ?: throw IllegalStateException("Unable to read .CUE sheet")
        }
        val parsedHint = AudioCdEngine.parseCueSheetMultiBin(cueText, emptyMap(), 0L, "")
        pendingCueText = cueText
        pendingCueFilename = cueName
        attachedCueBinUris.clear()

        // Reuse an already-opened standalone .BIN if it matches one of the CUE's BIN entries
        val currentInspected = _inspectedImage.value
        val existingBin = currentInspected?.takeIf { cur ->
            if (cur.uriString.isBlank()) return@takeIf false
            val isBin = cur.imageFormat.contains("BIN", true) || cur.sectorSize == 2352
            if (!isBin || cur.cueSheetSource != null) return@takeIf false
            parsedHint.fileNames.any { expected ->
                cur.filename.equals(expected, ignoreCase = true) ||
                    cur.filename.substringBeforeLast('.').equals(expected.substringBeforeLast('.'), ignoreCase = true)
            } || (parsedHint.fileNames.isEmpty() &&
                cur.filename.substringBeforeLast('.').equals(cueName.substringBeforeLast('.'), ignoreCase = true))
        }
        if (existingBin != null) {
            val matchedIdx = parsedHint.fileNames.indexOfFirst { expected ->
                existingBin.filename.equals(expected, ignoreCase = true) ||
                    existingBin.filename.substringBeforeLast('.').equals(expected.substringBeforeLast('.'), ignoreCase = true)
            }.takeIf { it >= 0 } ?: 0
            val existingUri = Uri.parse(existingBin.uriString)
            attachedCueBinUris[existingBin.filename.lowercase(Locale.US)] = existingBin.filename to existingUri
            attachedCueBinUris["file_idx:$matchedIdx"] = existingBin.filename to existingUri
            parsedHint.fileNames.getOrNull(matchedIdx)?.let { expected ->
                attachedCueBinUris[expected.lowercase(Locale.US)] = existingBin.filename to existingUri
            }
        }

        val (result, newPrimarySource) = inspectCueWithAttachedBinsInternal(cueName, cueText)
        activeSectorSource?.close()
        activeSectorSource = newPrimarySource
        _inspectedImage.value = result
        val linkedCount = result.cueFileTracks.count { it.isAttached }
        val totalTracks = result.cueFileTracks.size.coerceAtLeast(result.audioTracks.size)
        val binFileCount = result.cueFileTracks.map { it.fileIndex }.distinct().size.coerceAtLeast(parsedHint.fileCount).coerceAtLeast(1)
        _explorerStatus.value = when {
            existingBin != null && result.cueFileTracks.all { it.isAttached } ->
                "Loaded $cueName linked to ${existingBin.filename}"
            linkedCount > 0 ->
                "Parsed $cueName ($linkedCount/$totalTracks track(s) linked across $binFileCount .BIN file(s))."
            else ->
                "Parsed $cueName ($binFileCount .BIN file(s), $totalTracks track(s)). Tap 'Locate BIN' or 'Select BIN'."
        }
    }

    private suspend fun inspectCueWithAttachedBinsInternal(
        cueName: String,
        cueText: String
    ): Pair<ImageInspectionResult, RandomAccessSectorSource?> {
        val parsedHint = AudioCdEngine.parseCueSheetMultiBin(cueText, emptyMap(), 0L, "")
        val distinctSourcesByUri = linkedMapOf<String, IsoImageReader.AttachedBinSource>()
        val sourcesByKey = linkedMapOf<String, IsoImageReader.AttachedBinSource>()
        var dataSourceToKeepOpen: RandomAccessSectorSource? = null

        try {
            withContext(Dispatchers.IO) {
                for ((key, pair) in attachedCueBinUris) {
                    val (binName, uri) = pair
                    val uriKey = uri.toString()
                    val attached = distinctSourcesByUri[uriKey] ?: run {
                        val src = imageReader.openSafUri(appContext, uri)
                        IsoImageReader.AttachedBinSource(
                            filename = binName,
                            uriString = uriKey,
                            source = src
                        ).also { distinctSourcesByUri[uriKey] = it }
                    }
                    sourcesByKey[key.lowercase(Locale.US)] = attached
                }
            }

            val dataTrackFileIdx = parsedHint.allFileTracks.firstOrNull { !it.isAudio }?.fileIndex ?: 0
            val primaryDataKey = "file_idx:$dataTrackFileIdx"
            val primaryDataAttached = sourcesByKey[primaryDataKey]
                ?: parsedHint.fileNames.getOrNull(dataTrackFileIdx)?.lowercase(Locale.US)?.let { sourcesByKey[it] }
                ?: distinctSourcesByUri.values.firstOrNull()

            val fallbackSingle = if (parsedHint.fileCount <= 1) distinctSourcesByUri.values.firstOrNull() else null
            val slicedDataSource = imageReader.buildCueDataTrackSectorSource(
                cueText = cueText,
                attachedSourcesByKey = sourcesByKey,
                fallbackSingleBin = fallbackSingle
            )
            dataSourceToKeepOpen = if (slicedDataSource != null) {
                slicedDataSource.delegate
            } else {
                primaryDataAttached?.source
            }

            val result = imageReader.inspectCueSheetWithBins(
                cueFilename = cueName,
                cueText = cueText,
                attachedSourcesByKey = sourcesByKey,
                primaryBinHint = primaryDataAttached?.filename ?: parsedHint.binFilename.orEmpty(),
                fallbackSingleBin = fallbackSingle
            )
            return result to (slicedDataSource ?: dataSourceToKeepOpen)
        } finally {
            distinctSourcesByUri.values.forEach { attached ->
                if (attached.source !== dataSourceToKeepOpen) {
                    runCatching { attached.source.close() }
                }
            }
        }
    }

    private fun extractTrackToken(name: String): Int? {
        val m = Regex("""(?:track[\s_-]*|t)(\d{1,2})""", RegexOption.IGNORE_CASE).find(name)
        return m?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    private fun bindBinUriIntoCueMap(
        binName: String,
        binUri: Uri,
        parsedHint: AudioCdEngine.ParsedCueSheet,
        explicitFileIndex: Int?,
        explicitExpectedFilename: String?
    ) {
        val lowerBin = binName.lowercase(Locale.US)
        attachedCueBinUris[lowerBin] = binName to binUri
        if (explicitFileIndex != null) {
            attachedCueBinUris["file_idx:$explicitFileIndex"] = binName to binUri
            if (!explicitExpectedFilename.isNullOrBlank()) {
                attachedCueBinUris[explicitExpectedFilename.lowercase(Locale.US)] = binName to binUri
            }
            parsedHint.fileNames.getOrNull(explicitFileIndex)?.let { expected ->
                attachedCueBinUris[expected.lowercase(Locale.US)] = binName to binUri
            }
            return
        }

        // Exact match across FILE entries
        var matched = false
        parsedHint.fileNames.forEachIndexed { idx, expected ->
            if (expected.equals(binName, ignoreCase = true) ||
                expected.substringBeforeLast('.').equals(binName.substringBeforeLast('.'), ignoreCase = true)
            ) {
                attachedCueBinUris["file_idx:$idx"] = binName to binUri
                attachedCueBinUris[expected.lowercase(Locale.US)] = binName to binUri
                matched = true
            }
        }
        if (matched) return

        // Match by "(Track XX)" number if multi-BIN Redump style
        val pickedTrackNum = extractTrackToken(binName)
        if (pickedTrackNum != null) {
            parsedHint.allFileTracks.firstOrNull { it.trackNumber == pickedTrackNum }?.let { tr ->
                attachedCueBinUris["file_idx:${tr.fileIndex}"] = binName to binUri
                attachedCueBinUris[tr.binFilename.lowercase(Locale.US)] = binName to binUri
                matched = true
            }
        }
        if (!matched && parsedHint.fileCount <= 1) {
            attachedCueBinUris["file_idx:0"] = binName to binUri
            parsedHint.binFilename?.lowercase(Locale.US)?.let {
                attachedCueBinUris[it] = binName to binUri
            }
        }
    }

    fun locateAudioBinForExplorer(binUri: Uri) {
        locateAudioBinsForExplorer(listOf(binUri))
    }

    fun locateAudioBinsForExplorer(
        binUris: List<Uri>,
        targetFileIndex: Int? = null,
        targetExpectedFilename: String? = null
    ) {
        if (binUris.isEmpty()) return
        stopAudioTrackPreview()
        viewModelScope.launch {
            _isInspecting.value = true
            _processingMessage.value = "Processing..... Linking ${binUris.size} .BIN file(s)..."
            try {
                val resolvedBins = withContext(Dispatchers.IO) {
                    binUris.map { uri ->
                        runCatching {
                            appContext.contentResolver.takePersistableUriPermission(
                                uri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        }
                        val name = SafDocumentHelper.resolveDisplayName(appContext, uri) ?: "disc_image.bin"
                        name to uri
                    }
                }
                val cueText = pendingCueText ?: _inspectedImage.value?.cueSheetSource
                val cueName = pendingCueFilename
                    ?: _inspectedImage.value?.filename?.takeIf { it.endsWith(".cue", ignoreCase = true) }
                    ?: resolvedBins.first().first

                if (!cueText.isNullOrBlank()) {
                    pendingCueText = cueText
                    pendingCueFilename = cueName
                    val parsedHint = AudioCdEngine.parseCueSheetMultiBin(cueText, emptyMap(), 0L, "")
                    resolvedBins.forEachIndexed { idx, (name, uri) ->
                        bindBinUriIntoCueMap(
                            binName = name,
                            binUri = uri,
                            parsedHint = parsedHint,
                            explicitFileIndex = if (resolvedBins.size == 1) targetFileIndex else null,
                            explicitExpectedFilename = if (resolvedBins.size == 1) targetExpectedFilename else null
                        )
                    }
                    val (result, newPrimarySource) = inspectCueWithAttachedBinsInternal(cueName, cueText)
                    activeSectorSource?.close()
                    activeSectorSource = newPrimarySource
                    _inspectedImage.value = result
                    val linkedTracks = result.cueFileTracks.count { it.isAttached }
                    val totalTracks = result.cueFileTracks.size.coerceAtLeast(result.audioTracks.size)
                    val readyAudio = result.audioTracks.count { it.binUriString.isNotBlank() }
                    _explorerStatus.value = "Linked $linkedTracks/$totalTracks track(s) ($readyAudio/${result.audioTracks.size} audio track(s) ready)"
                } else {
                    val (binName, firstUri) = resolvedBins.first()
                    val source = withContext(Dispatchers.IO) { imageReader.openSafUri(appContext, firstUri) }
                    val result = imageReader.inspectImage(source, binName, firstUri.toString())
                    activeSectorSource?.close()
                    activeSectorSource = source
                    _inspectedImage.value = result
                    _explorerStatus.value = "Linked $binName (${result.audioTracks.size} audio track(s) ready)"
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to locate .BIN", e)
                _explorerStatus.value = "Failed to open .BIN: ${e.localizedMessage}"
            } finally {
                _isInspecting.value = false
                _processingMessage.value = null
            }
        }
    }

    fun locateAudioBinsFromFolderTree(treeUri: Uri) {
        stopAudioTrackPreview()
        viewModelScope.launch {
            _isInspecting.value = true
            _processingMessage.value = "Processing..... Scanning folder for matching .BIN files..."
            try {
                runCatching {
                    appContext.contentResolver.takePersistableUriPermission(
                        treeUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                val children = SafDocumentHelper.listFilesInTree(appContext, treeUri)

                var cueText = pendingCueText ?: _inspectedImage.value?.cueSheetSource
                var cueName = pendingCueFilename ?: _inspectedImage.value?.filename?.takeIf { it.endsWith(".cue", true) }
                if (cueText.isNullOrBlank()) {
                    val cueEntry = children.firstOrNull { (n, _) -> n.endsWith(".cue", ignoreCase = true) }
                    if (cueEntry != null) {
                        cueName = cueEntry.first
                        cueText = withContext(Dispatchers.IO) {
                            appContext.contentResolver.openInputStream(cueEntry.second)?.use { ins ->
                                ins.bufferedReader().readText()
                            }
                        }
                        pendingCueText = cueText
                        pendingCueFilename = cueName
                        attachedCueBinUris.clear()
                    }
                }

                if (cueText.isNullOrBlank() || cueName.isNullOrBlank()) {
                    _explorerStatus.value = "No .CUE sheet loaded or found in that folder."
                    return@launch
                }

                val parsedHint = AudioCdEngine.parseCueSheetMultiBin(cueText, emptyMap(), 0L, "")
                val byLowerName = children.associateBy { it.first.lowercase(Locale.US) }
                var matchedFiles = 0
                parsedHint.fileNames.forEachIndexed { fileIdx, expectedName ->
                    val exact = byLowerName[expectedName.lowercase(Locale.US)]
                    val stem = expectedName.substringBeforeLast('.').lowercase(Locale.US)
                    val trackNum = extractTrackToken(expectedName)
                    val matchedPair = exact
                        ?: children.firstOrNull { (n, _) ->
                            n.endsWith(".bin", true) && n.substringBeforeLast('.').equals(stem, true)
                        }
                        ?: trackNum?.let { tn ->
                            children.firstOrNull { (n, _) ->
                                n.endsWith(".bin", true) && extractTrackToken(n) == tn
                            }
                        }
                    if (matchedPair != null) {
                        bindBinUriIntoCueMap(
                            binName = matchedPair.first,
                            binUri = matchedPair.second,
                            parsedHint = parsedHint,
                            explicitFileIndex = fileIdx,
                            explicitExpectedFilename = expectedName
                        )
                        matchedFiles++
                    }
                }

                val (result, newPrimarySource) = inspectCueWithAttachedBinsInternal(cueName, cueText)
                activeSectorSource?.close()
                activeSectorSource = newPrimarySource
                _inspectedImage.value = result
                val linkedTracks = result.cueFileTracks.count { it.isAttached }
                val totalTracks = result.cueFileTracks.size.coerceAtLeast(result.audioTracks.size)
                _explorerStatus.value = "Auto-matched $matchedFiles .BIN file(s): $linkedTracks/$totalTracks track(s) linked"
            } catch (e: Exception) {
                Log.e(TAG, "Folder BIN matching failed", e)
                _explorerStatus.value = "Auto-match folder failed: ${e.localizedMessage}"
            } finally {
                _isInspecting.value = false
                _processingMessage.value = null
            }
        }
    }

    fun stopAudioTrackPreview() {
        audioPreviewJob?.cancel()
        audioPreviewJob = null
        val at = activeAudioTrack
        activeAudioTrack = null
        if (at != null) {
            runCatching { at.pause() }
            runCatching { at.flush() }
            runCatching { at.stop() }
            runCatching { at.release() }
        }
        _audioPreviewState.value = null
    }

    fun toggleAudioTrackPreview(track: InspectedAudioTrack) {
        val current = _audioPreviewState.value
        if (current != null && current.trackNumber == track.trackNumber && current.isPlaying) {
            stopAudioTrackPreview()
            return
        }
        if (track.binUriString.isBlank() || track.sectorCount <= 0L) {
            _explorerStatus.value = "Tap 'Locate .BIN' first to preview CD-DA audio."
            return
        }
        stopAudioTrackPreview()
        val totalSectors = track.sectorCount
        val totalMsf = AudioCdEngine.formatCdMsf(totalSectors)
        _audioPreviewState.value = AudioPreviewState(
            trackNumber = track.trackNumber,
            trackTitle = track.title,
            currentMsf = "00:00:00",
            totalMsf = totalMsf,
            progress = 0f,
            isPlaying = true
        )

        audioPreviewJob = viewModelScope.launch(Dispatchers.IO) {
            var trackPlayer: AudioTrack? = null
            try {
                val minBuf = AudioTrack.getMinBufferSize(
                    44_100,
                    AudioFormat.CHANNEL_OUT_STEREO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(16 * 2352)
                val bufSize = maxOf(minBuf, 16 * 2352)
                trackPlayer = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(44_100)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufSize)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                activeAudioTrack = trackPlayer
                trackPlayer.play()

                imageReader.openSafUri(appContext, Uri.parse(track.binUriString)).use { binSource ->
                    val chunkSectors = 16
                    val stride = track.sectorByteSize.coerceAtLeast(2352)
                    val baseOffset = if (track.startByteOffsetInFile > 0L || stride != 2352) {
                        track.startByteOffsetInFile
                    } else {
                        track.startSector * 2352L
                    }
                    val chunkBuf = ByteArray(chunkSectors * 2352)
                    val rawSectorBuf = if (stride != 2352) ByteArray(stride) else null
                    var doneSectors = 0L
                    while (doneSectors < totalSectors && isActive) {
                        val count = minOf(chunkSectors.toLong(), totalSectors - doneSectors).toInt()
                        val readBytes: Int
                        if (stride == 2352) {
                            val wantBytes = count * 2352
                            val filePos = baseOffset + doneSectors * 2352L
                            readBytes = binSource.readRawBytesAt(filePos, chunkBuf, 0, wantBytes)
                        } else {
                            var pcmCollected = 0
                            for (s in 0 until count) {
                                val secPos = baseOffset + (doneSectors + s) * stride.toLong()
                                val n = binSource.readRawBytesAt(secPos, rawSectorBuf!!, 0, stride)
                                if (n < 2352) break
                                System.arraycopy(rawSectorBuf, 0, chunkBuf, pcmCollected, 2352)
                                pcmCollected += 2352
                            }
                            readBytes = if (pcmCollected > 0) pcmCollected else -1
                        }
                        if (readBytes <= 0) break
                        var offset = 0
                        while (offset < readBytes) {
                            val written = trackPlayer.write(chunkBuf, offset, readBytes - offset)
                            if (written <= 0) break
                            offset += written
                        }
                        doneSectors += count
                        _audioPreviewState.value = AudioPreviewState(
                            trackNumber = track.trackNumber,
                            trackTitle = track.title,
                            currentMsf = AudioCdEngine.formatCdMsf(doneSectors),
                            totalMsf = totalMsf,
                            progress = (doneSectors.toFloat() / totalSectors.toFloat()).coerceIn(0f, 1f),
                            isPlaying = true
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Audio preview failed", e)
                _explorerStatus.value = "Preview error: ${e.localizedMessage ?: "Cannot play CD-DA sectors"}"
            } finally {
                if (activeAudioTrack === trackPlayer) activeAudioTrack = null
                runCatching { trackPlayer?.pause() }
                runCatching { trackPlayer?.flush() }
                runCatching { trackPlayer?.stop() }
                runCatching { trackPlayer?.release() }
                _audioPreviewState.value = null
            }
        }
    }

    fun ripSingleAudioTrack(track: InspectedAudioTrack, format: AudioRipFormat, destUri: Uri) {
        stopAudioTrackPreview()
        if (track.binUriString.isBlank()) {
            _extractionProgress.value = "Please tap 'Locate .BIN' first to link the CD-DA .bin image."
            return
        }
        activeExplorerTaskJob?.cancel()
        activeExplorerTaskJob = viewModelScope.launch {
            val taskId = "rip_single_${System.currentTimeMillis()}"
            val trackLabel = "Track %02d (%s)".format(track.trackNumber, track.title)
            val trackPcmTotal = (track.sectorCount.coerceAtLeast(1L) * AudioCdEngine.CD_SECTOR_SIZE.toLong())
            var lastUiMs = 0L
            var lastPct = -1

            _explorerTaskProgress.value = ExplorerTaskProgress(
                title = "Ripping $trackLabel",
                detail = "Encoding ${format.label} (0%)...",
                percent = 0,
                completedItems = 0,
                totalItems = 1,
                bytesProcessed = 0L,
                totalBytes = trackPcmTotal,
                isRunning = true
            )
            beginBackgroundTask(
                taskId = taskId,
                title = "Ripping $trackLabel",
                message = "Encoding ${format.label} in background..."
            )
            try {
                val albumTitle = _inspectedImage.value?.volumeLabel.orEmpty()
                val writtenBytes = withContext(Dispatchers.IO) {
                    var totalBytesOut = 0L
                    imageReader.openSafUri(appContext, Uri.parse(track.binUriString)).use { binSource ->
                        appContext.contentResolver.openOutputStream(destUri, "wt")?.use { rawOut ->
                            val countingOut = object : java.io.OutputStream() {
                                override fun write(b: Int) {
                                    rawOut.write(b)
                                    totalBytesOut++
                                }

                                override fun write(b: ByteArray, off: Int, len: Int) {
                                    rawOut.write(b, off, len)
                                    totalBytesOut += len
                                }

                                override fun flush() = rawOut.flush()
                            }
                            AudioRipperEncoder.ripTrackToStream(
                                sectorSource = binSource,
                                track = track,
                                format = format,
                                albumTitle = albumTitle,
                                output = countingOut,
                                onProgress = { donePcm, totalPcm ->
                                    val pct = ((donePcm.toDouble() / totalPcm.coerceAtLeast(1L).toDouble()) * 100.0)
                                        .toInt().coerceIn(0, 100)
                                    val now = System.currentTimeMillis()
                                    if (now - lastUiMs >= 60L || pct != lastPct) {
                                        lastUiMs = now
                                        lastPct = pct
                                        val detail = "$trackLabel • ${format.extension.uppercase()} ($pct%)"
                                        _extractionProgress.value = "Ripping ($pct%): $trackLabel"
                                        _explorerTaskProgress.value = ExplorerTaskProgress(
                                            title = "Ripping $trackLabel",
                                            detail = detail,
                                            percent = pct,
                                            completedItems = if (pct >= 100) 1 else 0,
                                            totalItems = 1,
                                            bytesProcessed = donePcm,
                                            totalBytes = totalPcm,
                                            isRunning = true
                                        )
                                        updateBackgroundTaskProgress(taskId, detail, pct / 100f)
                                    }
                                }
                            )
                        } ?: throw IllegalStateException("Cannot open destination URI")
                    }
                    totalBytesOut
                }
                val doneMsg = "Ripped Track %02d as %s (%s, 100%%)".format(
                    track.trackNumber,
                    format.extension.uppercase(),
                    CapacityCalculator.formatBytes(writtenBytes)
                )
                _extractionProgress.value = doneMsg
                _explorerTaskProgress.value = ExplorerTaskProgress(
                    title = "Audio Track Ripped",
                    detail = doneMsg,
                    percent = 100,
                    completedItems = 1,
                    totalItems = 1,
                    bytesProcessed = trackPcmTotal,
                    totalBytes = trackPcmTotal,
                    isRunning = false,
                    isCompleted = true
                )
                finishBackgroundTask(
                    taskId = taskId,
                    title = "Audio CD Track Ripped",
                    message = doneMsg,
                    isSuccess = true
                )
            } catch (e: CancellationException) {
                SafDocumentHelper.deleteDocumentSilently(appContext, destUri)
                val cancelMsg = "Rip cancelled for $trackLabel"
                _extractionProgress.value = cancelMsg
                _explorerTaskProgress.value = ExplorerTaskProgress(
                    title = "Audio Rip Cancelled",
                    detail = cancelMsg,
                    percent = 0,
                    isRunning = false,
                    isError = true
                )
                finishBackgroundTask(taskId, "Audio Rip Cancelled", cancelMsg, isSuccess = false)
            } catch (e: Exception) {
                Log.e(TAG, "Audio CD rip failed", e)
                SafDocumentHelper.deleteDocumentSilently(appContext, destUri)
                val err = e.localizedMessage ?: "Audio rip failed"
                _extractionProgress.value = "Rip failed: $err"
                _explorerTaskProgress.value = ExplorerTaskProgress(
                    title = "Audio Rip Failed",
                    detail = err,
                    percent = 0,
                    isRunning = false,
                    isError = true
                )
                finishBackgroundTask(
                    taskId = taskId,
                    title = "Audio Rip Failed",
                    message = err,
                    isSuccess = false
                )
            }
        }
    }

    fun ripAllAudioTracksToTree(
        format: AudioRipFormat,
        treeUri: Uri,
        createM3uPlaylist: Boolean = true,
        selectedTrackNumbers: Set<Int>? = null
    ) {
        stopAudioTrackPreview()
        val inspected = _inspectedImage.value ?: return
        val baseTracks = inspected.audioTracks.filter { it.binUriString.isNotBlank() }
        val tracks = if (!selectedTrackNumbers.isNullOrEmpty()) {
            baseTracks.filter { it.trackNumber in selectedTrackNumbers }
        } else baseTracks
        if (tracks.isEmpty()) {
            _extractionProgress.value = "Please tap 'Locate .BIN' and select at least 1 audio track."
            return
        }
        activeExplorerTaskJob?.cancel()
        activeExplorerTaskJob = viewModelScope.launch {
            val taskId = "rip_all_${System.currentTimeMillis()}"
            val totalAllPcmBytes = tracks.sumOf { it.sectorCount.coerceAtLeast(1L) * AudioCdEngine.CD_SECTOR_SIZE.toLong() }.coerceAtLeast(1L)
            var completedPcmBytesBeforeTrack = 0L
            var lastUiMs = 0L
            var lastPct = -1

            _explorerTaskProgress.value = ExplorerTaskProgress(
                title = "Ripping ${tracks.size} Audio Track(s)",
                detail = "Output format: ${format.label} (0%)",
                percent = 0,
                completedItems = 0,
                totalItems = tracks.size,
                bytesProcessed = 0L,
                totalBytes = totalAllPcmBytes,
                isRunning = true
            )
            beginBackgroundTask(
                taskId = taskId,
                title = "Ripping ${tracks.size} Audio CD Tracks",
                message = "Output format: ${format.label}"
            )
            try {
                val albumTitle = inspected.volumeLabel
                val rootDirUri = withContext(Dispatchers.IO) {
                    SafDocumentHelper.ensureSubfolderInTree(appContext, treeUri, "")
                }
                var batchAction: FileConflictAction? = null
                var rippedCount = 0
                var cancelledTrack: String? = null
                val rippedTracksList = mutableListOf<InspectedAudioTrack>()
                val rippedFilenames = mutableListOf<String>()

                val sourceCache = LinkedHashMap<String, RandomAccessSectorSource>()
                fun getSourceForTrack(tr: InspectedAudioTrack): RandomAccessSectorSource {
                    return sourceCache.getOrPut(tr.binUriString) {
                        imageReader.openSafUri(appContext, Uri.parse(tr.binUriString))
                    }
                }
                try {
                    for ((idx, track) in tracks.withIndex()) {
                        currentCoroutineContext().ensureActive()
                        val cleanTitle = track.title.replace(Regex("[/\\\\:*?\"<>|]"), "_").ifBlank {
                            "Track_%02d".format(track.trackNumber)
                        }
                        val outName = "%02d - %s.%s".format(track.trackNumber, cleanTitle, format.extension)
                        val existingUri = withContext(Dispatchers.IO) {
                            SafDocumentHelper.findChildDocument(appContext, treeUri, rootDirUri, outName)
                        }
                        val chosenAction = if (existingUri != null) {
                            batchAction ?: run {
                                val decision = requestConflictDecision(
                                    filename = outName,
                                    targetLocation = "Selected Folder",
                                    detailMessage = "\"$outName\" already exists in the destination folder. Choose Overwrite, Copy, or Cancel.",
                                    remainingConflictCount = (tracks.size - idx - 1).coerceAtLeast(0)
                                )
                                if (decision.applyToAll) batchAction = decision.action
                                decision.action
                            }
                        } else null

                        if (chosenAction == FileConflictAction.CANCEL) {
                            cancelledTrack = outName
                            break
                        }

                        val trackPcmBytes = track.sectorCount.coerceAtLeast(1L) * AudioCdEngine.CD_SECTOR_SIZE.toLong()
                        fun publishRipPercent(doneInTrack: Long) {
                            val overallDone = (completedPcmBytesBeforeTrack + minOf(doneInTrack, trackPcmBytes))
                                .coerceIn(0L, totalAllPcmBytes)
                            val pct = ((overallDone.toDouble() / totalAllPcmBytes.toDouble()) * 100.0).toInt().coerceIn(0, 100)
                            val now = System.currentTimeMillis()
                            if (now - lastUiMs >= 110L || pct == 100 || pct - lastPct >= 2) {
                                lastUiMs = now
                                lastPct = pct
                                val stepMsg = "Ripping ($pct%) • (${idx + 1}/${tracks.size}): ${track.title}.${format.extension}"
                                _extractionProgress.value = stepMsg
                                _explorerTaskProgress.value = ExplorerTaskProgress(
                                    title = "Ripping ${tracks.size} Audio Track(s)",
                                    detail = "(${idx + 1}/${tracks.size}) ${track.title}.${format.extension}",
                                    percent = pct,
                                    completedItems = idx,
                                    totalItems = tracks.size,
                                    bytesProcessed = overallDone,
                                    totalBytes = totalAllPcmBytes,
                                    isRunning = true
                                )
                                updateBackgroundTaskProgress(taskId, stepMsg, pct / 100f)
                            }
                        }

                        publishRipPercent(0L)

                        var actualSavedName = outName
                        withContext(Dispatchers.IO) {
                            val src = getSourceForTrack(track)
                            val outStream = when {
                                existingUri != null && chosenAction == FileConflictAction.OVERWRITE -> {
                                    SafDocumentHelper.openOverwriteOutputStream(
                                        context = appContext,
                                        treeUri = treeUri,
                                        parentDocUri = rootDirUri,
                                        existingUri = existingUri,
                                        filename = outName,
                                        mimeType = format.mimeType
                                    )
                                }
                                existingUri != null && chosenAction == FileConflictAction.COPY -> {
                                    val copyName = SafDocumentHelper.makeUniqueCopyFilenameInDirectory(
                                        context = appContext,
                                        treeUri = treeUri,
                                        parentDocUri = rootDirUri,
                                        desiredName = outName
                                    )
                                    actualSavedName = copyName
                                    val fileUri = SafDocumentHelper.createFileInDirectory(
                                        appContext,
                                        rootDirUri,
                                        copyName,
                                        format.mimeType
                                    )
                                    appContext.contentResolver.openOutputStream(fileUri, "wt")
                                        ?: throw IllegalStateException("Cannot open output stream for $copyName")
                                }
                                else -> {
                                    val fileUri = SafDocumentHelper.createFileInDirectory(
                                        appContext,
                                        rootDirUri,
                                        outName,
                                        format.mimeType
                                    )
                                    appContext.contentResolver.openOutputStream(fileUri, "wt")
                                        ?: throw IllegalStateException("Cannot open output stream for $outName")
                                }
                            }
                            outStream.use { out ->
                                AudioRipperEncoder.ripTrackToStream(
                                    sectorSource = src,
                                    track = track,
                                    format = format,
                                    albumTitle = albumTitle,
                                    output = out,
                                    onProgress = { doneInTrack, _ -> publishRipPercent(doneInTrack) }
                                )
                            }
                        }
                        completedPcmBytesBeforeTrack += trackPcmBytes
                        rippedCount++
                        rippedTracksList.add(track)
                        rippedFilenames.add(actualSavedName)
                    }
                } finally {
                    sourceCache.values.forEach { runCatching { it.close() } }
                }

                var m3uSavedName: String? = null
                if (cancelledTrack == null && createM3uPlaylist && rippedFilenames.isNotEmpty()) {
                    val m3uStem = albumTitle
                        .replace(Regex("[/\\\\:*?\"<>|]"), "_")
                        .trim()
                        .ifBlank { "audio_cd_playlist" }
                    val m3uName = "$m3uStem.m3u"
                    val existingM3u = withContext(Dispatchers.IO) {
                        SafDocumentHelper.findChildDocument(appContext, treeUri, rootDirUri, m3uName)
                    }
                    val m3uAction = if (existingM3u != null) {
                        batchAction ?: requestConflictDecision(
                            filename = m3uName,
                            targetLocation = "Selected Folder",
                            detailMessage = "\"$m3uName\" playlist already exists. Choose Overwrite, Copy, or Cancel.",
                            remainingConflictCount = 0
                        ).action
                    } else null

                    if (m3uAction != FileConflictAction.CANCEL) {
                        val playlistContent = AudioRipperEncoder.buildM3uPlaylist(
                            tracks = rippedTracksList,
                            albumTitle = albumTitle,
                            exportedFilenames = rippedFilenames
                        ).toByteArray(Charsets.UTF_8)
                        withContext(Dispatchers.IO) {
                            val outStream = when {
                                existingM3u != null && m3uAction == FileConflictAction.OVERWRITE -> {
                                    m3uSavedName = m3uName
                                    SafDocumentHelper.openOverwriteOutputStream(
                                        context = appContext,
                                        treeUri = treeUri,
                                        parentDocUri = rootDirUri,
                                        existingUri = existingM3u,
                                        filename = m3uName,
                                        mimeType = "audio/x-mpegurl"
                                    )
                                }
                                existingM3u != null && m3uAction == FileConflictAction.COPY -> {
                                    val copyM3u = SafDocumentHelper.makeUniqueCopyFilenameInDirectory(
                                        context = appContext,
                                        treeUri = treeUri,
                                        parentDocUri = rootDirUri,
                                        desiredName = m3uName
                                    )
                                    m3uSavedName = copyM3u
                                    val fileUri = SafDocumentHelper.createFileInDirectory(
                                        appContext,
                                        rootDirUri,
                                        copyM3u,
                                        "audio/x-mpegurl"
                                    )
                                    appContext.contentResolver.openOutputStream(fileUri, "wt")
                                        ?: throw IllegalStateException("Cannot open output stream for $copyM3u")
                                }
                                else -> {
                                    m3uSavedName = m3uName
                                    val fileUri = SafDocumentHelper.createFileInDirectory(
                                        appContext,
                                        rootDirUri,
                                        m3uName,
                                        "audio/x-mpegurl"
                                    )
                                    appContext.contentResolver.openOutputStream(fileUri, "wt")
                                        ?: throw IllegalStateException("Cannot open output stream for $m3uName")
                                }
                            }
                            outStream.use { it.write(playlistContent) }
                        }
                    }
                }

                if (cancelledTrack != null) {
                    val cancelMsg = "Audio rip cancelled: '$cancelledTrack' already exists ($rippedCount/${tracks.size} ripped)"
                    _extractionProgress.value = cancelMsg
                    _explorerTaskProgress.value = ExplorerTaskProgress(
                        title = "Audio CD Rip Cancelled",
                        detail = cancelMsg,
                        percent = 0,
                        completedItems = rippedCount,
                        totalItems = tracks.size,
                        bytesProcessed = completedPcmBytesBeforeTrack,
                        totalBytes = totalAllPcmBytes,
                        isRunning = false,
                        isError = true
                    )
                    finishBackgroundTask(
                        taskId = taskId,
                        title = "Audio CD Rip Cancelled",
                        message = cancelMsg,
                        isSuccess = false
                    )
                } else {
                    val playlistNote = if (m3uSavedName != null) " + $m3uSavedName" else ""
                    val doneMsg = "Ripped $rippedCount Audio CD track(s) as ${format.extension.uppercase()}$playlistNote (100%)"
                    _extractionProgress.value = doneMsg
                    _explorerTaskProgress.value = ExplorerTaskProgress(
                        title = "Audio CD Rip Completed",
                        detail = doneMsg,
                        percent = 100,
                        completedItems = tracks.size,
                        totalItems = tracks.size,
                        bytesProcessed = totalAllPcmBytes,
                        totalBytes = totalAllPcmBytes,
                        isRunning = false,
                        isCompleted = true
                    )
                    finishBackgroundTask(
                        taskId = taskId,
                        title = "Audio CD Rip Completed",
                        message = doneMsg,
                        isSuccess = true
                    )
                }
            } catch (e: CancellationException) {
                val cancelMsg = "Audio CD rip cancelled by user"
                _extractionProgress.value = cancelMsg
                _explorerTaskProgress.value = ExplorerTaskProgress(
                    title = "Audio CD Rip Cancelled",
                    detail = cancelMsg,
                    percent = 0,
                    isRunning = false,
                    isError = true
                )
                finishBackgroundTask(taskId, "Audio CD Rip Cancelled", cancelMsg, isSuccess = false)
            } catch (e: Exception) {
                Log.e(TAG, "Batch rip failed", e)
                val err = e.localizedMessage ?: "Batch rip error"
                _extractionProgress.value = "Batch rip error: $err"
                _explorerTaskProgress.value = ExplorerTaskProgress(
                    title = "Audio CD Rip Failed",
                    detail = err,
                    percent = 0,
                    isRunning = false,
                    isError = true
                )
                finishBackgroundTask(
                    taskId = taskId,
                    title = "Audio CD Rip Failed",
                    message = err,
                    isSuccess = false
                )
            }
        }
    }

    fun ripAudioTracksToZip(
        format: AudioRipFormat,
        destUri: Uri,
        createM3uPlaylist: Boolean = true,
        selectedTrackNumbers: Set<Int>? = null
    ) {
        stopAudioTrackPreview()
        val inspected = _inspectedImage.value ?: return
        val baseTracks = inspected.audioTracks.filter { it.binUriString.isNotBlank() }
        val tracks = if (!selectedTrackNumbers.isNullOrEmpty()) {
            baseTracks.filter { it.trackNumber in selectedTrackNumbers }
        } else baseTracks
        if (tracks.isEmpty()) {
            _extractionProgress.value = "Please tap 'Locate .BIN' and select at least 1 audio track."
            return
        }
        activeExplorerTaskJob?.cancel()
        activeExplorerTaskJob = viewModelScope.launch {
            val taskId = "rip_zip_${System.currentTimeMillis()}"
            val totalAllPcmBytes = tracks.sumOf { it.sectorCount.coerceAtLeast(1L) * AudioCdEngine.CD_SECTOR_SIZE.toLong() }.coerceAtLeast(1L)
            var lastUiMs = 0L
            var lastPct = -1

            _explorerTaskProgress.value = ExplorerTaskProgress(
                title = "Ripping & Compressing ${tracks.size} Track(s) to .ZIP",
                detail = "Encoding ${format.label} -> .ZIP (0%)",
                percent = 0,
                completedItems = 0,
                totalItems = tracks.size,
                bytesProcessed = 0L,
                totalBytes = totalAllPcmBytes,
                isRunning = true
            )
            beginBackgroundTask(
                taskId = taskId,
                title = "Ripping ${tracks.size} Track(s) to .ZIP",
                message = "Compressing ${format.label} tracks..."
            )
            try {
                val albumTitle = inspected.volumeLabel
                val exportedNames = withContext(Dispatchers.IO) {
                    val sourceCache = LinkedHashMap<String, RandomAccessSectorSource>()
                    try {
                        appContext.contentResolver.openOutputStream(destUri, "wt")?.use { out ->
                            AudioRipperEncoder.ripTracksToZipStream(
                                tracks = tracks,
                                format = format,
                                albumTitle = albumTitle,
                                includeM3uPlaylist = createM3uPlaylist,
                                output = out,
                                trackSourceProvider = { tr ->
                                    sourceCache.getOrPut(tr.binUriString) {
                                        imageReader.openSafUri(appContext, Uri.parse(tr.binUriString))
                                    }
                                },
                                onProgress = { trackIdx, totalTracks, trackTitle, doneBytes, totalBytes ->
                                    val pct = ((doneBytes.toDouble() / totalBytes.coerceAtLeast(1L).toDouble()) * 100.0)
                                        .toInt().coerceIn(0, 100)
                                    val now = System.currentTimeMillis()
                                    if (now - lastUiMs >= 110L || pct == 100 || pct - lastPct >= 2 || trackIdx >= totalTracks) {
                                        lastUiMs = now
                                        lastPct = pct
                                        val detail = "(${trackIdx.coerceAtMost(totalTracks)}/$totalTracks) $trackTitle (${format.extension.uppercase()})"
                                        _extractionProgress.value = "Ripping & Zipping ($pct%): $detail"
                                        _explorerTaskProgress.value = ExplorerTaskProgress(
                                            title = "Ripping & Compressing to .ZIP",
                                            detail = detail,
                                            percent = pct,
                                            completedItems = trackIdx,
                                            totalItems = totalTracks,
                                            bytesProcessed = doneBytes,
                                            totalBytes = totalBytes,
                                            isRunning = true
                                        )
                                        updateBackgroundTaskProgress(taskId, "($pct%) $detail", pct / 100f)
                                    }
                                }
                            )
                        } ?: throw IllegalStateException("Cannot open destination .ZIP file")
                    } finally {
                        sourceCache.values.forEach { runCatching { it.close() } }
                    }
                }
                val m3uNote = if (createM3uPlaylist) " + .m3u playlist" else ""
                val doneMsg = "Ripped & compressed ${exportedNames.size} track(s) (${format.extension.uppercase()}$m3uNote) as .ZIP (100%)"
                _extractionProgress.value = doneMsg
                _explorerTaskProgress.value = ExplorerTaskProgress(
                    title = "Audio CD ZIP Completed",
                    detail = doneMsg,
                    percent = 100,
                    completedItems = tracks.size,
                    totalItems = tracks.size,
                    bytesProcessed = totalAllPcmBytes,
                    totalBytes = totalAllPcmBytes,
                    isRunning = false,
                    isCompleted = true
                )
                finishBackgroundTask(
                    taskId = taskId,
                    title = "Audio CD ZIP Completed",
                    message = doneMsg,
                    isSuccess = true
                )
            } catch (e: CancellationException) {
                SafDocumentHelper.deleteDocumentSilently(appContext, destUri)
                val cancelMsg = "Audio CD ZIP rip cancelled"
                _extractionProgress.value = cancelMsg
                _explorerTaskProgress.value = ExplorerTaskProgress(
                    title = "Audio CD ZIP Cancelled",
                    detail = cancelMsg,
                    percent = 0,
                    isRunning = false,
                    isError = true
                )
                finishBackgroundTask(taskId, "Audio CD ZIP Cancelled", cancelMsg, isSuccess = false)
            } catch (e: Exception) {
                Log.e(TAG, "Audio CD ZIP rip failed", e)
                SafDocumentHelper.deleteDocumentSilently(appContext, destUri)
                val err = e.localizedMessage ?: "Audio ZIP rip failed"
                _extractionProgress.value = "ZIP rip error: $err"
                _explorerTaskProgress.value = ExplorerTaskProgress(
                    title = "Audio CD ZIP Failed",
                    detail = err,
                    percent = 0,
                    isRunning = false,
                    isError = true
                )
                finishBackgroundTask(
                    taskId = taskId,
                    title = "Audio CD ZIP Failed",
                    message = err,
                    isSuccess = false
                )
            }
        }
    }

    // ---------------- Floppy Disk Creator ----------------

    fun addFloppyFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val incoming = withContext(Dispatchers.IO) {
                uris.map { uri ->
                    val doc = SafDocumentHelper.resolveDocumentFile(appContext, uri, "floppy")
                    FloppyInputFile(name = doc.name, source = doc.source)
                }
            }
            val currentList = _floppyFiles.value.toMutableList()
            val existingNamesLower = currentList.map { it.name.lowercase() }.toMutableSet()
            var batchAction: FileConflictAction? = null
            var applied = 0

            for ((idx, file) in incoming.withIndex()) {
                val lower = file.name.lowercase()
                if (lower in existingNamesLower) {
                    val action = batchAction ?: run {
                        val decision = requestConflictDecision(
                            filename = file.name,
                            targetLocation = "Floppy Image Payload",
                            detailMessage = "\"${file.name}\" already exists in the floppy payload. Choose Overwrite, Copy, or Cancel.",
                            remainingConflictCount = (incoming.size - idx - 1).coerceAtLeast(0)
                        )
                        if (decision.applyToAll) batchAction = decision.action
                        decision.action
                    }
                    when (action) {
                        FileConflictAction.OVERWRITE -> {
                            val replaceIdx = currentList.indexOfFirst { it.name.equals(file.name, ignoreCase = true) }
                            if (replaceIdx >= 0) currentList[replaceIdx] = file
                            applied++
                        }
                        FileConflictAction.COPY -> {
                            val unique = DiscTreeManager.makeUniqueCopyName(existingNamesLower, file.name, isDirectory = false)
                            existingNamesLower.add(unique.lowercase())
                            currentList.add(file.copy(name = unique))
                            applied++
                        }
                        FileConflictAction.CANCEL -> {
                            // Keep existing
                        }
                    }
                } else {
                    existingNamesLower.add(lower)
                    currentList.add(file)
                    applied++
                }
            }
            _floppyFiles.value = currentList
            _floppyStatus.value = "Processed ${incoming.size} file(s) ($applied added/updated)"
        }
    }

    fun removeFloppyFile(index: Int) {
        _floppyFiles.update { list ->
            if (index in list.indices) list.toMutableList().apply { removeAt(index) } else list
        }
    }

    fun clearFloppyFiles() {
        _floppyFiles.value = emptyList()
        _floppyStatus.value = "Cleared floppy payload files"
    }

    fun exportFloppyImg(
        preset: FloppyPreset,
        tracks: Int,
        heads: Int,
        spt: Int,
        volumeLabel: String,
        oemName: String,
        writeBootStub: Boolean,
        destUri: Uri
    ) {
        viewModelScope.launch {
            val taskId = "floppy_${System.currentTimeMillis()}"
            _processingMessage.value = "Processing..... Building FAT12 floppy image..."
            beginBackgroundTask(
                taskId = taskId,
                title = "Creating ${preset.label} Floppy",
                message = "Formatting FAT12 tables and injecting files..."
            )
            try {
                val geom = FloppyDiskEngine.geometryFromPreset(preset, tracks, heads, spt)
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(destUri, "wt")?.use { out ->
                        FloppyDiskEngine.writeFloppyImage(
                            streamResolver = streamResolver,
                            geometry = geom,
                            volumeLabel = volumeLabel,
                            oemName = oemName,
                            files = _floppyFiles.value,
                            writeBootablePromptStub = writeBootStub,
                            outputStream = out
                        )
                    } ?: throw IllegalStateException("Cannot open destination URI")
                }
                val doneMsg = "Exported ${preset.label} FAT12 image (${CapacityCalculator.formatBytes(geom.totalBytes)})"
                _floppyStatus.value = doneMsg
                finishBackgroundTask(
                    taskId = taskId,
                    title = "Floppy Image Created",
                    message = doneMsg,
                    isSuccess = true
                )
            } catch (e: Exception) {
                Log.e(TAG, "Floppy export failed", e)
                SafDocumentHelper.deleteDocumentSilently(appContext, destUri)
                val err = e.localizedMessage ?: "Floppy export error"
                _floppyStatus.value = "Floppy creation failed: $err"
                finishBackgroundTask(
                    taskId = taskId,
                    title = "Floppy Creation Failed",
                    message = err,
                    isSuccess = false
                )
            } finally {
                _processingMessage.value = null
            }
        }
    }

    fun buildAndAttachFloppyToElTorito(
        preset: FloppyPreset,
        tracks: Int,
        heads: Int,
        spt: Int,
        volumeLabel: String,
        oemName: String,
        writeBootStub: Boolean,
        onAttached: () -> Unit
    ) {
        if (_projectState.value.capacityConfig.sectorMode == SectorMode.AUDIO_2352) {
            _floppyStatus.value = "Audio CD projects do not support El Torito boot images."
            _projectState.update {
                it.copy(statusBanner = "Bootable Disc is not supported on Audio CD templates.")
            }
            return
        }
        viewModelScope.launch {
            _processingMessage.value = "Processing..... Building & attaching El Torito floppy..."
            try {
                val geom = FloppyDiskEngine.geometryFromPreset(preset, tracks, heads, spt)
                val floppyBytes = withContext(Dispatchers.IO) {
                    FloppyDiskEngine.buildFloppyImageBytes(
                        streamResolver = streamResolver,
                        geometry = geom,
                        volumeLabel = volumeLabel,
                        oemName = oemName,
                        files = _floppyFiles.value,
                        writeBootablePromptStub = writeBootStub
                    )
                }
                val bootFilename = (volumeLabel.lowercase().replace(Regex("[^a-z0-9_-]"), "_").ifBlank { "boot_floppy" }) + ".img"
                val inferred = inferBootDefaults(bootFilename, floppyBytes.size.toLong(), floppyBytes, 512)
                _projectState.update {
                    it.copy(
                        bootConfig = it.bootConfig.copy(
                            enabled = true,
                            bootImageName = bootFilename,
                            bootImageSource = FileContentSource.InMemoryBytes(floppyBytes),
                            bootImageSize = floppyBytes.size.toLong(),
                            emulationType = inferred.emulationType,
                            platform = inferred.platform,
                            loadSegment = inferred.loadSegment,
                            sectorsToLoad = inferred.sectorsToLoad,
                            patchBootInfoTable = false
                        ),
                        statusBanner = "Attached $bootFilename (${inferred.emulationType.label}) for El Torito booting"
                    )
                }
                _floppyStatus.value = "Attached $bootFilename to active El Torito project"
                onAttached()
            } catch (e: Exception) {
                Log.e(TAG, "Attach floppy to El Torito failed", e)
                _floppyStatus.value = "Error: ${e.localizedMessage}"
            } finally {
                _processingMessage.value = null
            }
        }
    }

    // ---------------- CDs & Optical Image Converter ----------------

    fun updateConverterOptions(transform: (DiscConversionOptions) -> DiscConversionOptions) {
        _converterOptions.value = transform(_converterOptions.value)
    }

    fun resetConverterOptions() {
        if (_converterIsConverting.value) return
        _converterOptions.value = DiscConversionOptions()
    }

    fun clearConverterSource() {
        if (_converterIsConverting.value) return
        converterSourceUri = null
        converterDescriptorUri = null
        _converterSourceFilename.value = null
        _converterSourceBytes.value = 0L
        _converterDetectedLayout.value = null
        _converterDescriptorFilename.value = null
        _converterParsedSheet.value = null
        _converterLastReport.value = null
        _converterLastOutputUri.value = null
        _converterOptions.value = _converterOptions.value.copy(customVolumeLabel = "")
        _converterProgress.value = 0f
        _converterStatus.value = null
    }

    fun clearConverterDescriptor() {
        if (_converterIsConverting.value) return
        converterDescriptorUri = null
        _converterDescriptorFilename.value = null
        _converterParsedSheet.value = null
        val srcUri = converterSourceUri
        val srcName = _converterSourceFilename.value
        if (srcUri != null && srcName != null) {
            viewModelScope.launch {
                val layout = withContext(Dispatchers.IO) {
                    imageReader.openSafUri(appContext, srcUri).use { secSrc ->
                        DiscConverterEngine.detectInputLayout(secSrc, srcName, null)
                    }
                }
                _converterDetectedLayout.value = layout
            }
        }
    }

    fun cancelConverterTask() {
        converterJob?.cancel()
    }

    fun pickConverterSourceUri(uri: Uri) {
        viewModelScope.launch {
            _processingMessage.value = "Processing..... Detecting optical image layout..."
            try {
                runCatching {
                    appContext.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                val doc = withContext(Dispatchers.IO) {
                    SafDocumentHelper.resolveDocumentFile(appContext, uri, "conv")
                }
                val ext = doc.name.substringAfterLast('.', "").lowercase()
                if ((ext == "ccd" || ext == "cue") && doc.source.sizeBytes in 1L..(1024L * 1024L)) {
                    val sheet = withContext(Dispatchers.IO) {
                        val text = appContext.contentResolver.openInputStream(uri)?.use {
                            it.bufferedReader().readText()
                        } ?: ""
                        if (ext == "ccd") CcdCueSheetParser.parseCcd(text) else CcdCueSheetParser.parseCue(text)
                    }
                    converterDescriptorUri = uri
                    _converterDescriptorFilename.value = doc.name
                    _converterParsedSheet.value = sheet
                    _converterLastReport.value = null

                    // If a data image (.img/.bin) is already loaded, re-inspect it paired with this sheet!
                    val existingDataUri = converterSourceUri
                    val existingDataName = _converterSourceFilename.value
                    if (existingDataUri != null && existingDataName != null && _converterDetectedLayout.value?.isDescriptorOnly != true) {
                        val updatedLayout = withContext(Dispatchers.IO) {
                            imageReader.openSafUri(appContext, existingDataUri).use { secSrc ->
                                DiscConverterEngine.detectInputLayout(secSrc, existingDataName, sheet)
                            }
                        }
                        _converterDetectedLayout.value = updatedLayout
                        _converterStatus.value = "Paired ${doc.name} (${sheet.tracks.size} track(s)) with $existingDataName"
                    } else {
                        converterSourceUri = null
                        _converterSourceFilename.value = doc.name
                        _converterSourceBytes.value = doc.source.sizeBytes
                        _converterDetectedLayout.value = DetectedOpticalImageLayout(
                            detectedFormatLabel = "${sheet.formatLabel} (${sheet.tracks.size} track(s))",
                            physicalSectorSize = 2352,
                            userDataOffset = if (sheet.tracks.firstOrNull()?.isMode2 == true) 24 else 16,
                            isMode2 = sheet.tracks.firstOrNull()?.isMode2 == true,
                            sectorCount = 0L,
                            isDescriptorOnly = true,
                            tracks = sheet.tracks
                        )
                        _converterProgress.value = 0f
                        _converterStatus.value = "Loaded ${doc.name} (${sheet.tracks.size} track(s)). Now pick the paired .img / .bin optical data file."
                    }
                    return@launch
                }

                // Regular image (.iso, .bin, .img, .mdf, .chd)
                // Keep existing parsed descriptor sheet if one was previously loaded!
                val currentSheet = _converterParsedSheet.value
                val (size, layout) = withContext(Dispatchers.IO) {
                    imageReader.openSafUri(appContext, uri).use { secSrc ->
                        val detected = DiscConverterEngine.detectInputLayout(secSrc, doc.name, currentSheet)
                        val exactBytes = secSrc.totalRawBytes.coerceAtLeast(doc.source.sizeBytes)
                        exactBytes to detected
                    }
                }
                converterSourceUri = uri
                _converterSourceFilename.value = doc.name
                _converterSourceBytes.value = size
                _converterDetectedLayout.value = layout
                _converterLastReport.value = null
                _converterLastOutputUri.value = null
                _converterOptions.value = _converterOptions.value.copy(customVolumeLabel = "")
                _converterProgress.value = 0f
                _converterStatus.value = if (layout.isChd && layout.chdInfo?.isReadableCodec == false) {
                    layout.chdInfo.unsupportedCodecReason
                } else if (currentSheet != null) {
                    "Ready: ${layout.detectedFormatLabel} + ${ _converterDescriptorFilename.value }"
                } else {
                    "Ready: ${layout.detectedFormatLabel}"
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to inspect converter source", e)
                _converterStatus.value = "Failed to open source image: ${e.localizedMessage}"
            } finally {
                _processingMessage.value = null
            }
        }
    }

    fun pickConverterDescriptorUri(uri: Uri) {
        viewModelScope.launch {
            _processingMessage.value = "Processing..... Parsing .ccd / .cue descriptor..."
            try {
                val (name, sheet) = withContext(Dispatchers.IO) {
                    val doc = SafDocumentHelper.resolveDocumentFile(appContext, uri, "desc")
                    val text = appContext.contentResolver.openInputStream(uri)?.use {
                        it.bufferedReader().readText()
                    } ?: throw IllegalStateException("Cannot read descriptor file")
                    val ext = doc.name.substringAfterLast('.', "").lowercase()
                    val parsed = if (ext == "ccd" || text.contains("[CloneCD]", ignoreCase = true)) {
                        CcdCueSheetParser.parseCcd(text)
                    } else {
                        CcdCueSheetParser.parseCue(text)
                    }
                    doc.name to parsed
                }
                converterDescriptorUri = uri
                _converterDescriptorFilename.value = name
                _converterParsedSheet.value = sheet

                val srcUri = converterSourceUri
                val srcName = _converterSourceFilename.value
                if (srcUri != null && srcName != null) {
                    val updated = withContext(Dispatchers.IO) {
                        imageReader.openSafUri(appContext, srcUri).use { secSrc ->
                            DiscConverterEngine.detectInputLayout(secSrc, srcName, sheet)
                        }
                    }
                    _converterDetectedLayout.value = updated
                    _converterStatus.value = "Attached $name (${sheet.tracks.size} track(s))"
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to parse descriptor", e)
                _converterStatus.value = "Failed to parse descriptor: ${e.localizedMessage}"
            } finally {
                _processingMessage.value = null
            }
        }
    }

    fun inspectConverterSourceInExplorer(onReady: () -> Unit) {
        val srcUri = converterSourceUri ?: return
        val layout = _converterDetectedLayout.value
        if (layout?.isDescriptorOnly == true || layout?.chdInfo?.isReadableCodec == false) return
        openAndInspectIso(srcUri)
        onReady()
    }

    fun inspectConverterOutputInExplorer(onReady: () -> Unit) {
        val outUri = _converterLastOutputUri.value ?: return
        openAndInspectIso(outUri)
        onReady()
    }

    fun convertOpticalImage(
        targetFormat: DiscConvertFormat,
        primaryOutUri: Uri,
        sidecarOutUri: Uri?,
        primaryDisplayName: String,
        sidecarDisplayName: String? = null
    ) {
        val srcUri = converterSourceUri ?: return
        val srcName = _converterSourceFilename.value ?: "disc.iso"
        val currentSheet = _converterParsedSheet.value
        val currentOptions = _converterOptions.value
        converterJob?.cancel()
        converterJob = viewModelScope.launch {
            val taskId = "conv_${System.currentTimeMillis()}"
            _converterIsConverting.value = true
            _converterProgress.value = 0f
            _converterLastReport.value = null
            _converterLastOutputUri.value = null
            _converterStatus.value = "Converting to ${targetFormat.label}..."
            beginBackgroundTask(
                taskId = taskId,
                title = "Converting $srcName",
                message = "Converting to ${targetFormat.label}..."
            )
            try {
                var lastConvUiMs = 0L
                val outcome = withContext(Dispatchers.IO) {
                    val outStream = appContext.contentResolver.openOutputStream(primaryOutUri, "wt")
                        ?: throw IllegalStateException("Cannot open primary output destination")
                    val sidecarStream = sidecarOutUri?.let { appContext.contentResolver.openOutputStream(it, "wt") }
                    outStream.use { os ->
                        sidecarStream.use { ss ->
                            imageReader.openSafUri(appContext, srcUri).use { src ->
                                DiscConverterEngine.convertImageWithReport(
                                    source = src,
                                    sourceFilename = srcName,
                                    targetFormat = targetFormat,
                                    primaryOut = os,
                                    sidecarOut = ss,
                                    primaryOutputFilename = primaryDisplayName,
                                    sidecarOutputFilename = sidecarDisplayName,
                                    attachedSheet = currentSheet,
                                    options = currentOptions,
                                    cacheDir = appContext.cacheDir,
                                    onProgress = { done, total ->
                                        val now = System.currentTimeMillis()
                                        if (now - lastConvUiMs >= 120L || done >= total) {
                                            lastConvUiMs = now
                                            val frac = (done.toFloat() / total.coerceAtLeast(1L)).coerceIn(0f, 1f)
                                            _converterProgress.value = frac
                                            updateBackgroundTaskProgress(
                                                taskId = taskId,
                                                detail = "Sector $done / $total -> ${targetFormat.label}",
                                                progressFloat = frac
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
                val report = outcome.report
                val resultMsg = buildString {
                    append("Converted ${report.sectorCount} sectors (${CapacityCalculator.formatBytes(report.outputBytes)}) to ${targetFormat.label}")
                    report.filesystemSummary?.takeIf { targetFormat.isFilesystemRebuild }?.let { fs ->
                        append(" [$fs]")
                    }
                    report.compressionSavedPercent?.let { saved ->
                        if (saved > 0.0) {
                            append(" • Saved ${"%.1f".format(saved)}%")
                        }
                    }
                }
                _converterProgress.value = 1f
                _converterLastReport.value = report
                _converterLastOutputUri.value = primaryOutUri
                if (targetFormat.isFilesystemRebuild || targetFormat == DiscConvertFormat.ISO) {
                    _lastGeneratedImageInfo.value = primaryOutUri.toString() to primaryDisplayName
                }
                _converterStatus.value = resultMsg
                finishBackgroundTask(
                    taskId = taskId,
                    title = "Disc Conversion Completed",
                    message = resultMsg,
                    isSuccess = true
                )
            } catch (ce: CancellationException) {
                SafDocumentHelper.deleteDocumentSilently(appContext, primaryOutUri)
                if (sidecarOutUri != null) SafDocumentHelper.deleteDocumentSilently(appContext, sidecarOutUri)
                _converterStatus.value = "Conversion cancelled."
                finishBackgroundTask(
                    taskId = taskId,
                    title = "Disc Conversion Cancelled",
                    message = "Cancelled by user.",
                    isSuccess = false
                )
                throw ce
            } catch (e: Exception) {
                Log.e(TAG, "Optical image conversion failed", e)
                SafDocumentHelper.deleteDocumentSilently(appContext, primaryOutUri)
                if (sidecarOutUri != null) SafDocumentHelper.deleteDocumentSilently(appContext, sidecarOutUri)
                val err = e.localizedMessage ?: "Conversion failed"
                _converterStatus.value = "Conversion failed: $err"
                finishBackgroundTask(
                    taskId = taskId,
                    title = "Disc Conversion Failed",
                    message = err,
                    isSuccess = false
                )
            } finally {
                _converterIsConverting.value = false
            }
        }
    }

    // ---------------- DiscUtils Toolkit ----------------

    private fun inferredDiscUtilsSectorSize(analysis: DiscUtilsAnalysis): Int = when {
        analysis.detectedContainer.contains("2352") -> 2352
        analysis.detectedContainer.contains("ISO 9660") || analysis.detectedContainer.contains("UDF") -> 2048
        else -> 512
    }

    fun openDiscUtilsUri(uri: Uri) {
        viewModelScope.launch {
            _processingMessage.value = "Processing..... Analyzing disk & filesystem structures..."
            try {
                runCatching {
                    appContext.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                val analysis = withContext(Dispatchers.IO) {
                    val name = SafDocumentHelper.resolveDisplayName(appContext, uri) ?: "disk_image.img"
                    imageReader.openSafUri(appContext, uri).use { src ->
                        DiscUtilsEngine.inspectContainerAndFilesystems(src, name)
                    }
                }
                discUtilsSourceUri = uri
                _discUtilsAnalysis.value = analysis
                _discUtilsSectorLba.value = 0L
                _discUtilsSectorHex.value = analysis.lba0HexDump
                _discUtilsStatus.value = "Analyzed ${analysis.filename} (${analysis.detectedContainer})"
            } catch (e: Exception) {
                Log.e(TAG, "DiscUtils analysis failed", e)
                _discUtilsStatus.value = "Analysis failed: ${e.localizedMessage}"
            } finally {
                _processingMessage.value = null
            }
        }
    }

    fun readDiscUtilsSector(lba: Long) {
        val uri = discUtilsSourceUri ?: return
        val analysis = _discUtilsAnalysis.value ?: return
        viewModelScope.launch {
            try {
                val secSize = inferredDiscUtilsSectorSize(analysis)
                val maxSectors = (analysis.totalBytes / secSize.toLong()).coerceAtLeast(1L)
                val safeLba = lba.coerceIn(0L, maxSectors - 1L)
                val hex = withContext(Dispatchers.IO) {
                    imageReader.openSafUri(appContext, uri).use { src ->
                        val offset = safeLba * secSize.toLong()
                        val avail = (src.totalRawBytes - offset).coerceIn(0L, secSize.toLong()).toInt()
                        val buf = ByteArray(avail)
                        val n = if (avail > 0) src.readRawBytesAt(offset, buf, 0, avail) else 0
                        DiscUtilsEngine.formatSectorHexDump(
                            data = buf.copyOf(n),
                            baseOffset = offset,
                            maxBytes = minOf(n, 512)
                        )
                    }
                }
                _discUtilsSectorLba.value = safeLba
                _discUtilsSectorHex.value = hex
            } catch (e: Exception) {
                _discUtilsStatus.value = "Sector read error: ${e.localizedMessage}"
            }
        }
    }

    fun extractDiscUtilsSector0(destUri: Uri) {
        val uri = discUtilsSourceUri ?: return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    imageReader.openSafUri(appContext, uri).use { src ->
                        val buf = ByteArray(512)
                        val n = src.readRawBytesAt(0L, buf, 0, minOf(512, src.totalRawBytes.toInt()))
                        appContext.contentResolver.openOutputStream(destUri, "wt")?.use { out ->
                            out.write(buf, 0, n)
                            out.flush()
                        } ?: throw IllegalStateException("Cannot write Sector 0")
                    }
                }
                _discUtilsStatus.value = "Extracted 512-byte Boot Sector / MBR (LBA 0)"
            } catch (e: Exception) {
                SafDocumentHelper.deleteDocumentSilently(appContext, destUri)
                _discUtilsStatus.value = "Sector 0 extract failed: ${e.localizedMessage}"
            }
        }
    }

    fun convertDiscUtilsImgToVhd(destUri: Uri) {
        val uri = discUtilsSourceUri ?: return
        viewModelScope.launch {
            _processingMessage.value = "Processing..... Converting raw disk to Fixed .VHD..."
            try {
                val vhdSize = withContext(Dispatchers.IO) {
                    imageReader.openSafUri(appContext, uri).use { src ->
                        val expectedVhdBytes = ((src.totalRawBytes + 511L) / 512L) * 512L + 512L
                        appContext.contentResolver.openOutputStream(destUri, "wt")?.use { out ->
                            DiscUtilsEngine.convertRawImgToFixedVhd(src, out)
                        } ?: throw IllegalStateException("Cannot open .VHD destination")
                        expectedVhdBytes
                    }
                }
                _discUtilsStatus.value = "Exported Fixed Virtual Hard Disk (.vhd, ${CapacityCalculator.formatBytes(vhdSize)})"
            } catch (e: Exception) {
                SafDocumentHelper.deleteDocumentSilently(appContext, destUri)
                _discUtilsStatus.value = "VHD conversion failed: ${e.localizedMessage}"
            } finally {
                _processingMessage.value = null
            }
        }
    }

    fun convertDiscUtilsVhdToImg(destUri: Uri) {
        val uri = discUtilsSourceUri ?: return
        viewModelScope.launch {
            _processingMessage.value = "Processing..... Extracting raw .IMG from Fixed .VHD..."
            try {
                val rawSize = withContext(Dispatchers.IO) {
                    imageReader.openSafUri(appContext, uri).use { src ->
                        val expectedRawBytes = (src.totalRawBytes - 512L).coerceAtLeast(0L)
                        appContext.contentResolver.openOutputStream(destUri, "wt")?.use { out ->
                            DiscUtilsEngine.convertFixedVhdToRawImg(src, out)
                        } ?: throw IllegalStateException("Cannot open .IMG destination")
                        expectedRawBytes
                    }
                }
                _discUtilsStatus.value = "Extracted Raw Disk Image (${CapacityCalculator.formatBytes(rawSize)})"
            } catch (e: Exception) {
                SafDocumentHelper.deleteDocumentSilently(appContext, destUri)
                _discUtilsStatus.value = "Raw .IMG extract failed: ${e.localizedMessage}"
            } finally {
                _processingMessage.value = null
            }
        }
    }

    // ---------------- Background Processing Service & System Notifications ----------------

    private fun beginBackgroundTask(
        taskId: String,
        title: String,
        message: String
    ) {
        synchronized(activeBackgroundTaskTitles) {
            activeBackgroundTaskTitles[taskId] = title
        }
        lastOsProgressUpdateMs = 0L
        lastOsProgressPercent = -1
        pushProgressNotificationToOs(title, message, 0)
    }

    private fun updateBackgroundTaskProgress(
        taskId: String,
        detail: String,
        progressFloat: Float
    ) {
        val currentTitle = synchronized(activeBackgroundTaskTitles) {
            activeBackgroundTaskTitles[taskId]
        } ?: "Processing Optical Disc"
        val pct = (progressFloat.coerceIn(0f, 1f) * 100f).toInt().coerceIn(0, 100)
        val now = System.currentTimeMillis()
        if (now - lastOsProgressUpdateMs >= 400L || kotlin.math.abs(pct - lastOsProgressPercent) >= 3 || pct == 100) {
            lastOsProgressUpdateMs = now
            lastOsProgressPercent = pct
            pushProgressNotificationToOs(currentTitle, detail, pct)
        }
    }

    private fun pushProgressNotificationToOs(title: String, detail: String, percent: Int) {
        val cfg = settings.value
        if (cfg.keepAliveForegroundService) {
            DiscProcessingService.startOrUpdate(appContext, title, detail, percent)
        } else if (cfg.showBackgroundProgressNotification) {
            DiscNotificationHelper.postProgressNotification(appContext, title, detail, percent)
        }
    }

    private fun finishBackgroundTask(
        taskId: String,
        title: String,
        message: String,
        isSuccess: Boolean
    ) {
        val stillActive = synchronized(activeBackgroundTaskTitles) {
            activeBackgroundTaskTitles.remove(taskId)
            activeBackgroundTaskTitles.isNotEmpty()
        }
        if (!stillActive) {
            DiscProcessingService.stop(appContext)
        }

        DiscNotificationHelper.postCompletionNotification(
            context = appContext,
            taskKey = taskId,
            title = title,
            body = message,
            isSuccess = isSuccess,
            playDefaultSound = settings.value.notifyWithDefaultSound
        )
    }

    fun clearExplorerImage() {
        stopAudioTrackPreview()
        activeExplorerTaskJob?.cancel()
        activeExplorerTaskJob = null
        activeSectorSource?.close()
        activeSectorSource = null
        pendingCueText = null
        pendingCueFilename = null
        attachedCueBinUris.clear()
        _inspectedImage.value = null
        _explorerStatus.value = null
        _extractionProgress.value = null
        _explorerTaskProgress.value = null
        _checksumResult.value = null
        _isInspecting.value = false
        _isComputingChecksums.value = false
    }

    fun clearExtractionMessage() {
        _extractionProgress.value = null
        if (_explorerTaskProgress.value?.isRunning != true) {
            _explorerTaskProgress.value = null
        }
    }

    fun clearStatusBanner() {
        _projectState.update { it.copy(statusBanner = null) }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            storageRepo.updateSettings(transform)
        }
    }

    // ---------------- Audio Converter Pro & CD+G Lyrics ----------------

    fun refreshProAudioFfmpegStatus(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            val status = withContext(Dispatchers.IO) {
                FfmpegNativeEngine.inspectNativeEnvironment(appContext, forceRefresh = forceRefresh)
            }
            _proAudioFfmpegStatus.value = status
        }
    }

    fun pickProAudioSource(uri: Uri) {
        stopProAudioPreview()
        viewModelScope.launch {
            _proAudioIsProbing.value = true
            _proAudioStatus.value = null
            _proAudioLastReport.value = null
            try {
                runCatching {
                    appContext.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                val docFile = withContext(Dispatchers.IO) {
                    SafDocumentHelper.resolveDocumentFile(appContext, uri, "root")
                }
                val meta = AudioConverterProEngine.probeSourceAudio(
                    context = appContext,
                    streamResolver = streamResolver,
                    source = docFile.source,
                    filename = docFile.name
                )
                proAudioSourceUri = uri
                _proAudioSourceMeta.value = meta
                _proAudioOptions.update { cur ->
                    cur.copy(
                        tagTitle = meta.detectedTitle.ifBlank { meta.filename.substringBeforeLast('.') },
                        tagArtist = meta.detectedArtist,
                        tagAlbum = meta.detectedAlbum,
                        trimStartMs = 0L,
                        trimEndMs = 0L
                    )
                }
                _proAudioStatus.value = "Loaded ${meta.filename} (${meta.codecLabel}, ${meta.sampleRate} Hz)"
            } catch (e: Exception) {
                Log.e(TAG, "Audio Converter Pro probe failed", e)
                _proAudioStatus.value = "Failed to inspect audio: ${e.localizedMessage}"
            } finally {
                _proAudioIsProbing.value = false
            }
        }
    }

    fun clearProAudioSource() {
        stopProAudioPreview()
        proAudioSourceUri = null
        _proAudioSourceMeta.value = null
        _proAudioLastReport.value = null
        _proAudioStatus.value = null
    }

    fun updateProAudioOptions(transform: (AudioProConversionOptions) -> AudioProConversionOptions) {
        _proAudioOptions.update(transform)
    }

    fun seekProAudioPreview(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        val meta = _proAudioSourceMeta.value ?: return
        val dur = meta.durationMs.coerceAtLeast(1L)
        val targetMs = (clamped * dur).toLong()
        _proAudioPreviewProgress.value = clamped
        _proAudioPreviewPositionMs.value = targetMs
        runCatching {
            activeProMediaPlayer?.let { mp ->
                if (mp.duration > 0) {
                    mp.seekTo((clamped * mp.duration).toInt())
                }
            }
        }
    }

    fun toggleProAudioPreview() {
        if (_proAudioIsPlayingPreview.value) {
            stopProAudioPreview()
            return
        }
        val uri = proAudioSourceUri ?: return
        val meta = _proAudioSourceMeta.value ?: return
        stopAudioTrackPreview()
        stopProAudioPreview()
        val initialSeekFrac = _proAudioPreviewProgress.value.coerceIn(0f, 0.98f)
        proAudioPreviewJob = viewModelScope.launch(Dispatchers.IO) {
            var player: MediaPlayer? = null
            var audioTrack: AudioTrack? = null
            try {
                _proAudioIsPlayingPreview.value = true
                val opts = _proAudioOptions.value
                val docFile = SafDocumentHelper.resolveDocumentFile(appContext, uri, "root")

                // 1. Primary path: Hardware-accelerated Android MediaPlayer (instant start, zero temp file lag)
                val startedWithMediaPlayer = runCatching {
                    val mp = MediaPlayer().apply {
                        setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build()
                        )
                        setDataSource(appContext, uri)
                        prepare()
                    }
                    player = mp
                    activeProMediaPlayer = mp
                    val totalDurMs = mp.duration.toLong().coerceAtLeast(meta.durationMs.coerceAtLeast(1L))
                    val trimStart = opts.trimStartMs.coerceIn(0L, (totalDurMs - 100L).coerceAtLeast(0L))
                    val trimEnd = if (opts.trimEndMs > trimStart && opts.trimEndMs > 0L) minOf(opts.trimEndMs, totalDurMs) else totalDurMs
                    val initialStartMs = maxOf(trimStart, (initialSeekFrac * totalDurMs).toLong()).coerceIn(0L, (trimEnd - 50L).coerceAtLeast(0L))
                    if (initialStartMs > 0L) {
                        mp.seekTo(initialStartMs.toInt())
                    }
                    val baseVol = 10.0.pow(opts.preampGainDb.coerceIn(-12f, 0f) / 20.0).toFloat().coerceIn(0.15f, 1.0f)
                    mp.setVolume(baseVol, baseVol)
                    var completed = false
                    mp.setOnCompletionListener { completed = true }
                    mp.start()

                    while (isActive && !completed) {
                        val posMs = runCatching { mp.currentPosition.toLong() }.getOrDefault(0L)
                        _proAudioPreviewPositionMs.value = posMs
                        _proAudioPreviewProgress.value = (posMs.toFloat() / totalDurMs.toFloat()).coerceIn(0f, 1f)
                        if (trimEnd > trimStart && posMs >= trimEnd) {
                            break
                        }
                        // Live preview of fade-in / fade-out volume envelope
                        val latestOpts = _proAudioOptions.value
                        var env = 1.0f
                        val relPos = (posMs - trimStart).coerceAtLeast(0L)
                        val relEnd = (trimEnd - posMs).coerceAtLeast(0L)
                        if (latestOpts.fadeInMs > 0 && relPos < latestOpts.fadeInMs) {
                            env *= (relPos.toFloat() / latestOpts.fadeInMs.toFloat()).coerceIn(0.05f, 1f)
                        }
                        if (latestOpts.fadeOutMs > 0 && relEnd < latestOpts.fadeOutMs) {
                            env *= (relEnd.toFloat() / latestOpts.fadeOutMs.toFloat()).coerceIn(0f, 1f)
                        }
                        val v = (baseVol * env).coerceIn(0f, 1f)
                        runCatching { mp.setVolume(v, v) }
                        if (!runCatching { mp.isPlaying }.getOrDefault(false) && posMs > trimStart + 200L) {
                            break
                        }
                        delay(60L)
                    }
                    true
                }.getOrElse { false }

                // 2. Streaming PCM AudioTrack fallback (for AIFF / raw PCM / exotic URIs not handled by MediaPlayer)
                if (!startedWithMediaPlayer && isActive) {
                    runCatching { player?.release() }
                    player = null
                    activeProMediaPlayer = null

                    val minBuf = AudioTrack.getMinBufferSize(
                        44_100,
                        AudioFormat.CHANNEL_OUT_STEREO,
                        AudioFormat.ENCODING_PCM_16BIT
                    ).coerceAtLeast(8192)
                    val trackBufBytes = maxOf(minBuf * 4, 32_768)
                    val track = AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build()
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setSampleRate(44_100)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .build()
                        )
                        .setBufferSizeInBytes(trackBufBytes)
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build()
                    if (track.state != AudioTrack.STATE_INITIALIZED) {
                        track.release()
                        throw IllegalStateException("AudioTrack failed to initialize for preview")
                    }
                    audioTrack = track
                    activeProAudioTrack = track
                    track.play()

                    val totalDurMs = meta.durationMs.coerceAtLeast(1L)
                    val startMs = maxOf(opts.trimStartMs, (initialSeekFrac * totalDurMs).toLong())
                    val gainLin = 10.0.pow(opts.preampGainDb.coerceIn(-12f, 12f) / 20.0).toFloat()

                    AudioConverterProEngine.streamPreviewPcm44kS16LE(
                        context = appContext,
                        streamResolver = streamResolver,
                        source = docFile.source,
                        filename = meta.filename,
                        trimStartMs = startMs,
                        trimEndMs = opts.trimEndMs,
                        gainLinear = gainLin
                    ) { pcmBytes, len, playedMs ->
                        if (!isActive || !_proAudioIsPlayingPreview.value) return@streamPreviewPcm44kS16LE false
                        var written = 0
                        while (written < len && isActive) {
                            val w = track.write(pcmBytes, written, len - written, AudioTrack.WRITE_BLOCKING)
                            if (w <= 0) break
                            written += w
                        }
                        _proAudioPreviewPositionMs.value = playedMs
                        _proAudioPreviewProgress.value = (playedMs.toFloat() / totalDurMs.toFloat()).coerceIn(0f, 1f)
                        isActive
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.e(TAG, "Pro audio preview playback error", e)
                _proAudioStatus.value = "Preview error: ${e.localizedMessage}"
            } finally {
                if (activeProMediaPlayer === player) activeProMediaPlayer = null
                if (activeProAudioTrack === audioTrack) activeProAudioTrack = null
                runCatching {
                    player?.stop()
                    player?.release()
                }
                runCatching {
                    audioTrack?.pause()
                    audioTrack?.flush()
                    audioTrack?.stop()
                    audioTrack?.release()
                }
                _proAudioIsPlayingPreview.value = false
                _proAudioPreviewProgress.value = 0f
                _proAudioPreviewPositionMs.value = 0L
            }
        }
    }

    private fun stopProAudioPreview() {
        _proAudioIsPlayingPreview.value = false
        proAudioPreviewJob?.cancel()
        proAudioPreviewJob = null
        runCatching {
            activeProMediaPlayer?.stop()
            activeProMediaPlayer?.release()
        }
        activeProMediaPlayer = null
        runCatching {
            activeProAudioTrack?.pause()
            activeProAudioTrack?.flush()
            activeProAudioTrack?.stop()
            activeProAudioTrack?.release()
        }
        activeProAudioTrack = null
        _proAudioPreviewProgress.value = 0f
        _proAudioPreviewPositionMs.value = 0L
    }

    fun convertProAudioToUri(destUri: Uri, outputFilename: String) {
        val srcUri = proAudioSourceUri ?: return
        val meta = _proAudioSourceMeta.value ?: return
        val opts = _proAudioOptions.value
        stopProAudioPreview()
        viewModelScope.launch {
            val taskId = "audiopro_${System.currentTimeMillis()}"
            _proAudioIsConverting.value = true
            _proAudioProgress.value = 0f
            _proAudioStage.value = "Preparing audio engine..."
            _proAudioStatus.value = null
            beginBackgroundTask(
                taskId = taskId,
                title = "Audio Converter Pro ($outputFilename)",
                message = "Converting to ${opts.outputFormat.label}..."
            )
            try {
                val docFile = withContext(Dispatchers.IO) {
                    SafDocumentHelper.resolveDocumentFile(appContext, srcUri, "root")
                }
                val report = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(destUri, "wt")?.use { out ->
                        AudioConverterProEngine.convertAudioPro(
                            context = appContext,
                            streamResolver = streamResolver,
                            source = docFile.source,
                            sourceFilename = meta.filename,
                            outputFilename = outputFilename,
                            options = opts,
                            outputStream = out,
                            onProgress = { pct, stage ->
                                _proAudioProgress.value = pct
                                _proAudioStage.value = stage
                                updateBackgroundTaskProgress(taskId, stage, pct)
                            }
                        )
                    } ?: throw IllegalStateException("Cannot open destination audio URI for writing")
                }
                _proAudioProgress.value = 1f
                _proAudioLastReport.value = report
                _proAudioStatus.value = "Saved $outputFilename (${CapacityCalculator.formatBytes(report.outputBytes)})"
                finishBackgroundTask(
                    taskId = taskId,
                    title = "Audio Converted",
                    message = "$outputFilename (${CapacityCalculator.formatBytes(report.outputBytes)})",
                    isSuccess = true
                )
            } catch (e: Exception) {
                Log.e(TAG, "Audio Converter Pro failed", e)
                SafDocumentHelper.deleteDocumentSilently(appContext, destUri)
                val msg = e.localizedMessage ?: "Audio conversion failed"
                _proAudioStatus.value = "Conversion failed: $msg"
                finishBackgroundTask(
                    taskId = taskId,
                    title = "Audio Conversion Failed",
                    message = msg,
                    isSuccess = false
                )
            } finally {
                _proAudioIsConverting.value = false
            }
        }
    }

    fun sendProAudioToAudioCd() {
        val uri = proAudioSourceUri ?: return
        addAudioTracksFromUris(listOf(uri))
        _proAudioStatus.value = "Sent track to Author Audio CD workspace"
    }

    fun applyCalculatorCapacityPreset(preset: DiscMediaPreset, totalSectors: Long, sectorMode: SectorMode) {
        _projectState.update { state ->
            val nextCap = state.capacityConfig.copy(
                mediaPreset = preset,
                totalSectors = totalSectors.coerceAtLeast(32L),
                sectorMode = sectorMode
            )
            val nextFs = state.fsConfig.copy(sectorMode = sectorMode)
            state.copy(
                capacityConfig = nextCap,
                fsConfig = nextFs,
                statusBanner = "Applied ${preset.displayName} ($totalSectors sectors)"
            )
        }
    }

    fun importCdgLyricsFileFromUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val (name, text) = withContext(Dispatchers.IO) {
                    val filename = SafDocumentHelper.resolveDisplayName(appContext, uri) ?: "lyrics.lrc"
                    val rawBytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Cannot read lyrics file")
                    filename to rawBytes.toString(Charsets.UTF_8)
                }
                _importedCdgLyrics.value = name to text
            } catch (e: Exception) {
                _projectState.update { it.copy(statusBanner = "Failed to load lyrics: ${e.localizedMessage}") }
            }
        }
    }

    fun consumeImportedCdgLyrics() {
        _importedCdgLyrics.value = null
    }

    fun writeBytesToSafUri(uri: Uri, bytes: ByteArray, label: String) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                        out.write(bytes)
                        out.flush()
                    } ?: throw IllegalStateException("Cannot write $label")
                }
                _projectState.update { it.copy(statusBanner = "Exported $label (${CapacityCalculator.formatBytes(bytes.size.toLong())})") }
            } catch (e: Exception) {
                _projectState.update { it.copy(statusBanner = "Export $label failed: ${e.localizedMessage}") }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopAudioTrackPreview()
        stopProAudioPreview()
        DiscProcessingService.stop(appContext)
        activeSectorSource?.close()
    }
}

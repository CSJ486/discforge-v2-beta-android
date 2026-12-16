package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.engine.AudioCdEngine
import com.example.engine.BinCueMergeEngine
import com.example.engine.CueIndexPoint
import com.example.engine.DiscForgeV2BetaEngine
import com.example.engine.ExplorerEntryInspection
import com.example.engine.IsoImageReader
import com.example.engine.MergeBinInput
import com.example.engine.MergeCueTrackSpec
import com.example.engine.MultiBinMergeReport
import com.example.engine.ParsedMultiBinCue
import com.example.model.ImageInspectionResult
import com.example.model.InspectedDiscEntry
import com.example.storage.SafDocumentHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.Locale

enum class ConverterScreenTab(val label: String) {
    CONVERT("Convert"),
    MULTI_BIN_MERGE("Multi-BIN Merge"),
    CUE_TOOLS("CUE Tools")
}

data class PickedBinTrackItem(
    val uriString: String,
    val filename: String,
    val sizeBytes: Long,
    val detectedMode: String
)

data class BinMergeSlot(
    val fileIndex: Int,
    val expectedFilename: String,
    val tracks: List<MergeCueTrackSpec>,
    val matchedBin: PickedBinTrackItem? = null
)

data class BinCueToolsUiState(
    val activeTab: ConverterScreenTab = ConverterScreenTab.CONVERT,

    // Multi-BIN -> Single BIN + Single-FILE CUE Merger
    val mergeCueFilename: String? = null,
    val parsedMergeCue: ParsedMultiBinCue? = null,
    val mergeSlots: List<BinMergeSlot> = emptyList(),
    val standaloneBins: List<PickedBinTrackItem> = emptyList(),
    val mergeOutputBaseName: String = "merged_disc",
    val isMerging: Boolean = false,
    val mergeProgress: Float = 0f,
    val mergeStage: String = "",
    val lastMergeReport: MultiBinMergeReport? = null,
    val mergeStatusMessage: String? = null,
    val mergeErrorMessage: String? = null,

    // CUE Sheet Generator & Path Repair
    val cueToolSourceName: String = "",
    val cueToolText: String = "",
    val cueToolOverrideBinName: String = "",
    val cueToolValidationIssues: List<String> = emptyList(),
    val cueToolStatusMessage: String? = null,
    val cueToolErrorMessage: String? = null,

    // Disc Explorer Quick File Inspector
    val inspectedEntry: InspectedDiscEntry? = null,
    val inspectedEntryPreview: ExplorerEntryInspection? = null,
    val isLoadingEntryPreview: Boolean = false,
    val isHashingEntryPreview: Boolean = false,
    val entryPreviewError: String? = null
) {
    val hasLoadedCue: Boolean get() = parsedMergeCue != null && mergeSlots.isNotEmpty()
    val matchedSlotCount: Int get() = mergeSlots.count { it.matchedBin != null }
    val allCueSlotsMatched: Boolean get() = hasLoadedCue && mergeSlots.all { it.matchedBin != null }
    val readyToMerge: Boolean
        get() = if (hasLoadedCue) {
            allCueSlotsMatched && !isMerging
        } else {
            standaloneBins.size >= 2 && !isMerging
        }
    val totalQueuedMergeBytes: Long
        get() = if (hasLoadedCue) {
            mergeSlots.sumOf { it.matchedBin?.sizeBytes ?: 0L }
        } else {
            standaloneBins.sumOf { it.sizeBytes }
        }
    val queuedSourceCount: Int
        get() = if (hasLoadedCue) matchedSlotCount else standaloneBins.size

    fun buildLiveMergedCuePreview(): String {
        val outBin = "${mergeOutputBaseName.ifBlank { "merged_disc" }}.bin"
        val inputs = buildPreviewInputs()
        if (inputs.isEmpty()) return ""
        return BinCueMergeEngine.buildMergedCueSheetText(
            outputBinFilename = outBin,
            cueHeader = parsedMergeCue,
            orderedInputs = inputs
        ).first
    }

    private fun buildPreviewInputs(): List<MergeBinInput> {
        return if (hasLoadedCue) {
            mergeSlots.mapNotNull { slot ->
                val bin = slot.matchedBin ?: return@mapNotNull null
                MergeBinInput(
                    filename = bin.filename,
                    sizeBytes = bin.sizeBytes,
                    tracks = slot.tracks,
                    openStream = { throw IllegalStateException("Preview only") }
                )
            }
        } else {
            standaloneBins.mapIndexed { idx, bin ->
                MergeBinInput(
                    filename = bin.filename,
                    sizeBytes = bin.sizeBytes,
                    tracks = listOf(
                        MergeCueTrackSpec(
                            trackNumber = idx + 1,
                            mode = bin.detectedMode,
                            sectorSize = BinCueMergeEngine.resolveSectorSizeForMode(bin.detectedMode),
                            fileIndex = idx,
                            sourceBinFilename = bin.filename,
                            indices = listOf(CueIndexPoint(1, 0L))
                        )
                    ),
                    openStream = { throw IllegalStateException("Preview only") }
                )
            }
        }
    }
}

class BinCueToolsViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val _uiState = MutableStateFlow(BinCueToolsUiState())
    val uiState: StateFlow<BinCueToolsUiState> = _uiState.asStateFlow()

    private var mergeJob: Job? = null
    private var inspectJob: Job? = null

    fun selectTab(tab: ConverterScreenTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun updateMergeOutputBaseName(raw: String) {
        val sanitized = raw.replace(Regex("[/\\\\:*?\"<>|]"), "").take(80)
        _uiState.update { it.copy(mergeOutputBaseName = sanitized) }
    }

    fun clearMergeWorkspace() {
        mergeJob?.cancel()
        _uiState.update {
            it.copy(
                mergeCueFilename = null,
                parsedMergeCue = null,
                mergeSlots = emptyList(),
                standaloneBins = emptyList(),
                mergeOutputBaseName = "merged_disc",
                isMerging = false,
                mergeProgress = 0f,
                mergeStage = "",
                lastMergeReport = null,
                mergeStatusMessage = null,
                mergeErrorMessage = null
            )
        }
    }

    fun loadMergeCueUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val (cueName, cueText) = withContext(Dispatchers.IO) {
                    val doc = SafDocumentHelper.resolveDocumentFile(appContext, uri, "merge_cue")
                    val text = readSmallTextFromUri(uri)
                    doc.name to text
                }
                val parsed = BinCueMergeEngine.parseMultiBinCueForMerge(cueText)
                if (parsed.fileBlocks.isEmpty()) {
                    _uiState.update {
                        it.copy(mergeErrorMessage = "No FILE/TRACK entries found in $cueName.")
                    }
                    return@launch
                }
                val existingPool = _uiState.value.standaloneBins +
                    _uiState.value.mergeSlots.mapNotNull { it.matchedBin }
                val slots = parsed.fileBlocks.map { blk ->
                    BinMergeSlot(
                        fileIndex = blk.fileIndex,
                        expectedFilename = blk.expectedFilename,
                        tracks = blk.tracks
                    )
                }
                val matched = matchBinsToSlots(slots, existingPool.distinctBy { it.uriString })
                val baseName = cueName.substringBeforeLast('.').ifBlank { "merged_disc" } + " (Merged)"
                val matchedCount = matched.count { it.matchedBin != null }
                _uiState.update {
                    it.copy(
                        mergeCueFilename = cueName,
                        parsedMergeCue = parsed,
                        mergeSlots = matched,
                        mergeOutputBaseName = baseName,
                        lastMergeReport = null,
                        mergeErrorMessage = null,
                        mergeStatusMessage = "Loaded $cueName (${parsed.fileBlocks.size} BIN slot${if (parsed.fileBlocks.size == 1) "" else "s"}, ${parsed.totalTrackCount} tracks; $matchedCount matched)."
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(mergeErrorMessage = e.message ?: "Failed to read .CUE sheet.") }
            }
        }
    }

    fun pickMergeBinUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            try {
                val picked = withContext(Dispatchers.IO) {
                    val resolved = uris.mapIndexed { idx, uri ->
                        val doc = SafDocumentHelper.resolveDocumentFile(appContext, uri, "merge_bin")
                        val header = readOpeningBytes(uri, 36 * 1024)
                        val mode = BinCueMergeEngine.detectTrackModeFromHeader(
                            headerBytes = header,
                            fileSizeBytes = doc.source.sizeBytes,
                            isFirstTrack = idx == 0
                        )
                        PickedBinTrackItem(
                            uriString = uri.toString(),
                            filename = doc.name,
                            sizeBytes = doc.source.sizeBytes,
                            detectedMode = mode
                        )
                    }
                    DiscForgeV2BetaEngine.sortSplitPartsNaturally(resolved) { it.filename }
                }

                val current = _uiState.value
                if (current.hasLoadedCue) {
                    val existingMatched = current.mergeSlots.mapNotNull { it.matchedBin }
                    val combinedPool = (existingMatched + picked).distinctBy { it.uriString }
                    val updatedSlots = matchBinsToSlots(current.mergeSlots, combinedPool)
                    val matchedNow = updatedSlots.count { it.matchedBin != null }
                    _uiState.update {
                        it.copy(
                            mergeSlots = updatedSlots,
                            lastMergeReport = null,
                            mergeErrorMessage = null,
                            mergeStatusMessage = "Matched $matchedNow/${updatedSlots.size} .BIN files to ${current.mergeCueFilename}."
                        )
                    }
                } else {
                    val combined = DiscForgeV2BetaEngine.sortSplitPartsNaturally(
                        (current.standaloneBins + picked).distinctBy { it.uriString }
                    ) { it.filename }
                    val suggestedBase = deriveBaseNameFromTrackFilename(combined.first().filename)
                    _uiState.update {
                        it.copy(
                            standaloneBins = combined,
                            mergeOutputBaseName = if (it.mergeOutputBaseName == "merged_disc") suggestedBase else it.mergeOutputBaseName,
                            lastMergeReport = null,
                            mergeErrorMessage = null,
                            mergeStatusMessage = "Queued ${combined.size} .BIN files in natural track order."
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(mergeErrorMessage = e.message ?: "Failed to inspect selected .BIN files.") }
            }
        }
    }

    fun autoMatchMergeFolderTree(treeUri: Uri) {
        viewModelScope.launch {
            try {
                val treeFiles = withContext(Dispatchers.IO) {
                    SafDocumentHelper.listFilesInTree(appContext, treeUri)
                }
                if (treeFiles.isEmpty()) {
                    _uiState.update { it.copy(mergeErrorMessage = "Selected folder contains no readable files.") }
                    return@launch
                }

                val cueCandidate = treeFiles.firstOrNull { (name, _) ->
                    name.endsWith(".cue", ignoreCase = true)
                }
                val binCandidates = treeFiles.filter { (name, _) ->
                    val lower = name.lowercase(Locale.US)
                    lower.endsWith(".bin") || lower.endsWith(".img") || lower.endsWith(".raw")
                }

                var currentState = _uiState.value
                if (!currentState.hasLoadedCue && cueCandidate != null) {
                    val cueText = withContext(Dispatchers.IO) { readSmallTextFromUri(cueCandidate.second) }
                    val parsed = BinCueMergeEngine.parseMultiBinCueForMerge(cueText)
                    if (parsed.fileBlocks.isNotEmpty()) {
                        val baseName = cueCandidate.first.substringBeforeLast('.').ifBlank { "merged_disc" } + " (Merged)"
                        currentState = currentState.copy(
                            mergeCueFilename = cueCandidate.first,
                            parsedMergeCue = parsed,
                            mergeSlots = parsed.fileBlocks.map { blk ->
                                BinMergeSlot(blk.fileIndex, blk.expectedFilename, blk.tracks)
                            },
                            mergeOutputBaseName = baseName
                        )
                    }
                }

                if (binCandidates.isEmpty()) {
                    _uiState.update {
                        currentState.copy(mergeErrorMessage = "No .BIN / .IMG track files found in the selected folder.")
                    }
                    return@launch
                }

                val resolvedBins = withContext(Dispatchers.IO) {
                    val sorted = DiscForgeV2BetaEngine.sortSplitPartsNaturally(binCandidates) { it.first }
                    sorted.mapIndexed { idx, (name, uri) ->
                        val doc = SafDocumentHelper.resolveDocumentFile(appContext, uri, "folder_bin")
                        val header = readOpeningBytes(uri, 36 * 1024)
                        val mode = BinCueMergeEngine.detectTrackModeFromHeader(
                            headerBytes = header,
                            fileSizeBytes = doc.source.sizeBytes,
                            isFirstTrack = idx == 0
                        )
                        PickedBinTrackItem(
                            uriString = uri.toString(),
                            filename = name,
                            sizeBytes = doc.source.sizeBytes,
                            detectedMode = mode
                        )
                    }
                }

                if (currentState.hasLoadedCue) {
                    val matchedSlots = matchBinsToSlots(currentState.mergeSlots, resolvedBins)
                    val matchedCount = matchedSlots.count { it.matchedBin != null }
                    _uiState.update {
                        currentState.copy(
                            mergeSlots = matchedSlots,
                            lastMergeReport = null,
                            mergeErrorMessage = null,
                            mergeStatusMessage = "Auto-matched $matchedCount/${matchedSlots.size} .BIN files from folder."
                        )
                    }
                } else {
                    val baseName = deriveBaseNameFromTrackFilename(resolvedBins.first().filename)
                    _uiState.update {
                        currentState.copy(
                            standaloneBins = resolvedBins,
                            mergeOutputBaseName = baseName,
                            lastMergeReport = null,
                            mergeErrorMessage = null,
                            mergeStatusMessage = "Loaded ${resolvedBins.size} .BIN files from folder in natural track order."
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(mergeErrorMessage = e.message ?: "Failed to scan folder.") }
            }
        }
    }

    fun moveStandaloneBin(index: Int, delta: Int) {
        _uiState.update { state ->
            val list = state.standaloneBins.toMutableList()
            val target = index + delta
            if (index !in list.indices || target !in list.indices) return@update state
            val item = list.removeAt(index)
            list.add(target, item)
            state.copy(standaloneBins = list, lastMergeReport = null)
        }
    }

    fun cycleStandaloneBinMode(index: Int) {
        val modes = listOf("MODE1/2352", "MODE2/2352", "AUDIO", "MODE1/2048")
        _uiState.update { state ->
            val list = state.standaloneBins.toMutableList()
            if (index !in list.indices) return@update state
            val current = list[index]
            val nextIdx = (modes.indexOf(current.detectedMode.uppercase(Locale.US)) + 1) % modes.size
            list[index] = current.copy(detectedMode = modes[nextIdx])
            state.copy(standaloneBins = list, lastMergeReport = null)
        }
    }

    fun removeStandaloneBin(index: Int) {
        _uiState.update { state ->
            val list = state.standaloneBins.toMutableList()
            if (index !in list.indices) return@update state
            list.removeAt(index)
            state.copy(standaloneBins = list, lastMergeReport = null)
        }
    }

    fun cancelActiveMerge() {
        mergeJob?.cancel()
        _uiState.update {
            it.copy(
                isMerging = false,
                mergeStage = "",
                mergeStatusMessage = "Multi-BIN merge cancelled."
            )
        }
    }

    fun mergeBinsToSafUri(
        destBinUri: Uri,
        onMergedCueReady: (suggestedCueName: String, cueText: String) -> Unit
    ) {
        val snapshot = _uiState.value
        val orderedInputs = buildExecutableMergeInputs(snapshot)
        if (orderedInputs.isEmpty()) {
            _uiState.update { it.copy(mergeErrorMessage = "Match or select at least 2 .BIN files before merging.") }
            return
        }

        mergeJob?.cancel()
        mergeJob = viewModelScope.launch {
            try {
                val resolvedBinName = withContext(Dispatchers.IO) {
                    val doc = SafDocumentHelper.resolveDocumentFile(appContext, destBinUri, "merged_bin")
                    val clean = doc.name.ifBlank { "${snapshot.mergeOutputBaseName.ifBlank { "merged_disc" }}.bin" }
                    if (clean.endsWith(".bin", ignoreCase = true)) clean else "$clean.bin"
                }
                val suggestedCueName = resolvedBinName.substringBeforeLast('.') + ".cue"

                _uiState.update {
                    it.copy(
                        isMerging = true,
                        mergeProgress = 0.02f,
                        mergeStage = "Preparing single-BIN merge...",
                        mergeErrorMessage = null,
                        mergeStatusMessage = null
                    )
                }

                val report = withContext(Dispatchers.IO) {
                    val out = appContext.contentResolver.openOutputStream(destBinUri, "w")
                        ?: throw IOException("Unable to open destination .BIN for writing.")
                    out.use { stream ->
                        BinCueMergeEngine.mergeBinsToSingleBinCue(
                            orderedInputs = orderedInputs,
                            outputBinStream = stream,
                            outputBinFilename = resolvedBinName,
                            outputCueFilename = null,
                            cueHeader = snapshot.parsedMergeCue,
                            onProgress = { progress, stage ->
                                _uiState.update {
                                    it.copy(mergeProgress = progress, mergeStage = stage)
                                }
                            }
                        )
                    }
                }

                _uiState.update {
                    it.copy(
                        isMerging = false,
                        mergeProgress = 1f,
                        mergeStage = "Merge complete — save matching .CUE sheet",
                        lastMergeReport = report,
                        mergeStatusMessage = "Merged ${report.sourceBinCount} .BIN files (${report.trackCount} tracks) into ${report.mergedBinFilename}."
                    )
                }
                onMergedCueReady(suggestedCueName, report.generatedCueText)
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(isMerging = false, mergeStage = "", mergeStatusMessage = "Merge cancelled.")
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isMerging = false,
                        mergeStage = "",
                        mergeErrorMessage = e.message ?: "Multi-BIN merge failed."
                    )
                }
            }
        }
    }

    fun savePendingMergedCueToUri(destCueUri: Uri) {
        val report = _uiState.value.lastMergeReport ?: return
        viewModelScope.launch {
            try {
                val cueName = withContext(Dispatchers.IO) {
                    val doc = SafDocumentHelper.resolveDocumentFile(appContext, destCueUri, "merged_cue")
                    val out = appContext.contentResolver.openOutputStream(destCueUri, "w")
                        ?: throw IOException("Unable to write .CUE file.")
                    out.use { it.write(report.generatedCueText.toByteArray(StandardCharsets.UTF_8)) }
                    doc.name
                }
                _uiState.update {
                    it.copy(
                        lastMergeReport = report.copy(mergedCueFilename = cueName),
                        mergeStatusMessage = "Saved single-FILE .CUE sheet: $cueName",
                        mergeErrorMessage = null
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(mergeErrorMessage = e.message ?: "Failed to save .CUE file.") }
            }
        }
    }

    // ---------------- CUE Sheet Generator & Path Repair ----------------

    fun generateCueFromBinaryUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val (name, mode, cueText) = withContext(Dispatchers.IO) {
                    val doc = SafDocumentHelper.resolveDocumentFile(appContext, uri, "cue_gen")
                    val header = readOpeningBytes(uri, 36 * 1024)
                    val detected = BinCueMergeEngine.detectTrackModeFromHeader(
                        headerBytes = header,
                        fileSizeBytes = doc.source.sizeBytes,
                        isFirstTrack = true
                    )
                    val generated = BinCueMergeEngine.generateCueForBinaryFile(doc.name, detected)
                    Triple(doc.name, detected, generated)
                }
                val issues = AudioCdEngine.validateCueSheet(cueText)
                _uiState.update {
                    it.copy(
                        cueToolSourceName = name,
                        cueToolText = cueText,
                        cueToolOverrideBinName = name,
                        cueToolValidationIssues = issues,
                        cueToolErrorMessage = null,
                        cueToolStatusMessage = "Generated .CUE for $name (detected $mode)."
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(cueToolErrorMessage = e.message ?: "Failed to inspect binary image.") }
            }
        }
    }

    fun loadCueForRepairUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val (name, text) = withContext(Dispatchers.IO) {
                    val doc = SafDocumentHelper.resolveDocumentFile(appContext, uri, "cue_repair")
                    doc.name to readSmallTextFromUri(uri)
                }
                val issues = AudioCdEngine.validateCueSheet(text)
                _uiState.update {
                    it.copy(
                        cueToolSourceName = name,
                        cueToolText = text,
                        cueToolOverrideBinName = "",
                        cueToolValidationIssues = issues,
                        cueToolErrorMessage = null,
                        cueToolStatusMessage = "Loaded $name (${issues.size} validation note${if (issues.size == 1) "" else "s"})."
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(cueToolErrorMessage = e.message ?: "Failed to read .CUE file.") }
            }
        }
    }

    fun updateCueToolText(newText: String) {
        val issues = if (newText.isBlank()) emptyList() else AudioCdEngine.validateCueSheet(newText)
        _uiState.update {
            it.copy(
                cueToolText = newText,
                cueToolValidationIssues = issues,
                cueToolErrorMessage = null
            )
        }
    }

    fun updateCueToolOverrideBinName(name: String) {
        _uiState.update { it.copy(cueToolOverrideBinName = name) }
    }

    fun applyCuePathRepair() {
        val current = _uiState.value
        if (current.cueToolText.isBlank()) {
            _uiState.update { it.copy(cueToolErrorMessage = "Load or paste a .CUE sheet first.") }
            return
        }
        val (repaired, count) = BinCueMergeEngine.repairCueSheetPaths(
            rawCueText = current.cueToolText,
            overrideSingleBinFilename = current.cueToolOverrideBinName.trim().ifBlank { null }
        )
        val issues = AudioCdEngine.validateCueSheet(repaired)
        _uiState.update {
            it.copy(
                cueToolText = repaired,
                cueToolValidationIssues = issues,
                cueToolErrorMessage = null,
                cueToolStatusMessage = if (count > 0) {
                    "Normalized $count FILE path${if (count == 1) "" else "s"} in .CUE sheet."
                } else {
                    "All FILE paths are already clean relative filenames."
                }
            )
        }
    }

    fun saveCueToolToUri(destUri: Uri) {
        val text = _uiState.value.cueToolText
        if (text.isBlank()) return
        viewModelScope.launch {
            try {
                val savedName = withContext(Dispatchers.IO) {
                    val doc = SafDocumentHelper.resolveDocumentFile(appContext, destUri, "cue_save")
                    val out = appContext.contentResolver.openOutputStream(destUri, "w")
                        ?: throw IOException("Unable to open destination .CUE for writing.")
                    out.use { it.write(text.toByteArray(StandardCharsets.UTF_8)) }
                    doc.name
                }
                _uiState.update {
                    it.copy(
                        cueToolStatusMessage = "Saved .CUE sheet: $savedName",
                        cueToolErrorMessage = null
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(cueToolErrorMessage = e.message ?: "Failed to save .CUE file.") }
            }
        }
    }

    // ---------------- Disc Explorer Quick File Inspector ----------------

    fun openExplorerFileInspector(inspected: ImageInspectionResult, entry: InspectedDiscEntry) {
        inspectJob?.cancel()
        _uiState.update {
            it.copy(
                inspectedEntry = entry,
                inspectedEntryPreview = null,
                isLoadingEntryPreview = true,
                isHashingEntryPreview = false,
                entryPreviewError = null
            )
        }
        inspectJob = viewModelScope.launch {
            try {
                val result = runEntryInspection(inspected, entry, computeHashes = false)
                _uiState.update {
                    it.copy(
                        inspectedEntryPreview = result,
                        isLoadingEntryPreview = false
                    )
                }
            } catch (e: Exception) {
                if (e is CancellationException) return@launch
                _uiState.update {
                    it.copy(
                        isLoadingEntryPreview = false,
                        entryPreviewError = e.message ?: "Unable to read file preview from disc image."
                    )
                }
            }
        }
    }

    fun computeInspectedEntryHashes(inspected: ImageInspectionResult, entry: InspectedDiscEntry) {
        inspectJob?.cancel()
        _uiState.update { it.copy(isHashingEntryPreview = true, entryPreviewError = null) }
        inspectJob = viewModelScope.launch {
            try {
                val result = runEntryInspection(inspected, entry, computeHashes = true)
                _uiState.update {
                    it.copy(
                        inspectedEntryPreview = result,
                        isHashingEntryPreview = false
                    )
                }
            } catch (e: Exception) {
                if (e is CancellationException) return@launch
                _uiState.update {
                    it.copy(
                        isHashingEntryPreview = false,
                        entryPreviewError = e.message ?: "Failed to hash file."
                    )
                }
            }
        }
    }

    fun dismissExplorerFileInspector() {
        inspectJob?.cancel()
        _uiState.update {
            it.copy(
                inspectedEntry = null,
                inspectedEntryPreview = null,
                isLoadingEntryPreview = false,
                isHashingEntryPreview = false,
                entryPreviewError = null
            )
        }
    }

    private suspend fun runEntryInspection(
        inspected: ImageInspectionResult,
        entry: InspectedDiscEntry,
        computeHashes: Boolean
    ): ExplorerEntryInspection = withContext(Dispatchers.IO) {
        val dataTrackUri = inspected.cueFileTracks
            .firstOrNull { !it.isAudio && it.binUriString.isNotBlank() }
            ?.binUriString
            ?: inspected.uriString
        val reader = IsoImageReader()
        reader.openOpticalSafUri(appContext, Uri.parse(dataTrackUri)).use { source ->
            BinCueMergeEngine.inspectEntryPreview(
                reader = reader,
                source = source,
                entry = entry,
                computeHashes = computeHashes
            )
        }
    }

    // ---------------- Helpers ----------------

    private fun buildExecutableMergeInputs(state: BinCueToolsUiState): List<MergeBinInput> {
        return if (state.hasLoadedCue) {
            if (!state.allCueSlotsMatched) return emptyList()
            state.mergeSlots.mapNotNull { slot ->
                val bin = slot.matchedBin ?: return@mapNotNull null
                val uri = Uri.parse(bin.uriString)
                MergeBinInput(
                    filename = bin.filename,
                    sizeBytes = bin.sizeBytes,
                    tracks = slot.tracks,
                    openStream = {
                        appContext.contentResolver.openInputStream(uri)
                            ?: throw IOException("Cannot open ${bin.filename}")
                    }
                )
            }
        } else {
            state.standaloneBins.mapIndexed { idx, bin ->
                val uri = Uri.parse(bin.uriString)
                MergeBinInput(
                    filename = bin.filename,
                    sizeBytes = bin.sizeBytes,
                    tracks = listOf(
                        MergeCueTrackSpec(
                            trackNumber = idx + 1,
                            mode = bin.detectedMode,
                            sectorSize = BinCueMergeEngine.resolveSectorSizeForMode(bin.detectedMode),
                            fileIndex = idx,
                            sourceBinFilename = bin.filename,
                            indices = listOf(CueIndexPoint(1, 0L))
                        )
                    ),
                    openStream = {
                        appContext.contentResolver.openInputStream(uri)
                            ?: throw IOException("Cannot open ${bin.filename}")
                    }
                )
            }
        }
    }

    private fun matchBinsToSlots(
        slots: List<BinMergeSlot>,
        pool: List<PickedBinTrackItem>
    ): List<BinMergeSlot> {
        val remaining = pool.toMutableList()
        val matched = slots.map { it.copy() }.toMutableList()

        // Pass 1: exact case-insensitive filename match
        matched.forEachIndexed { idx, slot ->
            val hit = remaining.firstOrNull { it.filename.equals(slot.expectedFilename, ignoreCase = true) }
            if (hit != null) {
                matched[idx] = slot.copy(matchedBin = hit)
                remaining.remove(hit)
            }
        }
        // Pass 2: normalized stem match (ignores spaces/punctuation differences)
        matched.forEachIndexed { idx, slot ->
            if (slot.matchedBin != null) return@forEachIndexed
            val targetStem = normalizeMatchKey(slot.expectedFilename)
            val hit = remaining.firstOrNull { normalizeMatchKey(it.filename) == targetStem }
            if (hit != null) {
                matched[idx] = slot.copy(matchedBin = hit)
                remaining.remove(hit)
            }
        }
        // Pass 3: track number match (e.g., "(Track 2)" or "Track 02")
        val trackRegex = Regex("""track\s*0*(\d+)""", RegexOption.IGNORE_CASE)
        matched.forEachIndexed { idx, slot ->
            if (slot.matchedBin != null) return@forEachIndexed
            val expectedNum = trackRegex.find(slot.expectedFilename)?.groupValues?.get(1)?.toIntOrNull()
                ?: slot.tracks.firstOrNull()?.trackNumber
                ?: (idx + 1)
            val hit = remaining.firstOrNull { candidate ->
                trackRegex.find(candidate.filename)?.groupValues?.get(1)?.toIntOrNull() == expectedNum
            }
            if (hit != null) {
                matched[idx] = slot.copy(matchedBin = hit)
                remaining.remove(hit)
            }
        }
        // Pass 4: sequential fallback if remaining count matches unmatched slots exactly
        val unmatchedIndices = matched.indices.filter { matched[it].matchedBin == null }
        if (unmatchedIndices.isNotEmpty() && remaining.size == unmatchedIndices.size) {
            unmatchedIndices.forEachIndexed { pos, slotIdx ->
                matched[slotIdx] = matched[slotIdx].copy(matchedBin = remaining[pos])
            }
        }
        return matched
    }

    private fun normalizeMatchKey(name: String): String =
        name.substringBeforeLast('.').lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")

    private fun deriveBaseNameFromTrackFilename(filename: String): String {
        val stem = filename.substringBeforeLast('.')
        val stripped = stem
            .replace(Regex("""\s*\(track\s*\d+\)\s*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""[\s._-]*track\s*\d+$""", RegexOption.IGNORE_CASE), "")
            .trim()
        return (stripped.ifBlank { stem }).ifBlank { "merged_disc" } + " (Merged)"
    }

    private fun readSmallTextFromUri(uri: Uri): String {
        val bytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IOException("Unable to read selected file.")
        return String(bytes, StandardCharsets.UTF_8)
    }

    private fun readOpeningBytes(uri: Uri, maxBytes: Int): ByteArray {
        return appContext.contentResolver.openInputStream(uri)?.use { ins ->
            val buf = ByteArray(maxBytes)
            var offset = 0
            while (offset < maxBytes) {
                val n = ins.read(buf, offset, maxBytes - offset)
                if (n <= 0) break
                offset += n
            }
            if (offset == maxBytes) buf else buf.copyOf(offset)
        } ?: ByteArray(0)
    }
}

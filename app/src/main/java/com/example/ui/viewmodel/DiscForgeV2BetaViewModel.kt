package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.engine.CapacityCalculator
import com.example.engine.DiscForgeV2BetaAdvancedEngine
import com.example.engine.DiscForgeV2BetaEngine
import com.example.engine.IsoImageReader
import com.example.model.DiscForgeV2BetaTab
import com.example.model.DiscImageDiffReport
import com.example.model.DiscManifestFormat
import com.example.model.DiscManifestReport
import com.example.model.DiscRejoinReport
import com.example.model.DiscSplitReport
import com.example.model.IsoHeaderFields
import com.example.model.IsoHeaderPatchReport
import com.example.model.SplitVolumePreset
import com.example.model.SurfaceScanReport
import com.example.storage.SafDocumentHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.nio.charset.StandardCharsets

data class V2PickedFile(
    val uri: Uri,
    val name: String,
    val sizeBytes: Long
)

data class DiscForgeV2BetaUiState(
    val activeTab: DiscForgeV2BetaTab = DiscForgeV2BetaTab.IMAGE_DIFF,
    val isBusy: Boolean = false,
    val progress: Float = 0f,
    val stageMessage: String = "",
    val statusMessage: String? = null,
    val isErrorStatus: Boolean = false,

    // Tab 1: ISO Diff
    val diffImageA: V2PickedFile? = null,
    val diffImageB: V2PickedFile? = null,
    val diffDeepHashVerify: Boolean = true,
    val diffReport: DiscImageDiffReport? = null,

    // Tab 2: Multi-Volume Splitter & Rejoiner
    val splitSourceFile: V2PickedFile? = null,
    val splitPreset: SplitVolumePreset = SplitVolumePreset.SHARE_100MB,
    val splitCustomMb: Int = 100,
    val splitWriteSfv: Boolean = true,
    val splitReport: DiscSplitReport? = null,
    val rejoinParts: List<V2PickedFile> = emptyList(),
    val rejoinReport: DiscRejoinReport? = null,

    // Tab 3: Archival Manifest Generator
    val manifestSourceFile: V2PickedFile? = null,
    val manifestComputeSha256: Boolean = true,
    val manifestFormat: DiscManifestFormat = DiscManifestFormat.SFV,
    val manifestReport: DiscManifestReport? = null,
    val manifestPreviewText: String = "",

    // Tab 4: ISO 9660 / Joliet Header Patcher
    val patchSourceFile: V2PickedFile? = null,
    val patchFields: IsoHeaderFields? = null,
    val patchReport: IsoHeaderPatchReport? = null,

    // Tab 5: Optical Surface Integrity & Hash Scanner
    val scanSourceFile: V2PickedFile? = null,
    val scanReport: SurfaceScanReport? = null
)

class DiscForgeV2BetaViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val isoReader = IsoImageReader()

    private val _uiState = MutableStateFlow(DiscForgeV2BetaUiState())
    val uiState: StateFlow<DiscForgeV2BetaUiState> = _uiState.asStateFlow()

    fun selectTab(tab: DiscForgeV2BetaTab) {
        _uiState.update { it.copy(activeTab = tab, statusMessage = null, isErrorStatus = false) }
    }

    // ---------------- Tab 1: ISO Diff ----------------

    fun pickDiffImageA(uri: Uri) {
        viewModelScope.launch {
            val file = resolveSafFile(uri)
            _uiState.update {
                it.copy(
                    diffImageA = file,
                    diffReport = null,
                    statusMessage = "Loaded Image A: ${file.name}",
                    isErrorStatus = false
                )
            }
        }
    }

    fun pickDiffImageB(uri: Uri) {
        viewModelScope.launch {
            val file = resolveSafFile(uri)
            _uiState.update {
                it.copy(
                    diffImageB = file,
                    diffReport = null,
                    statusMessage = "Loaded Image B: ${file.name}",
                    isErrorStatus = false
                )
            }
        }
    }

    fun setDiffDeepHashVerify(enabled: Boolean) {
        _uiState.update { it.copy(diffDeepHashVerify = enabled) }
    }

    fun runImageDiff() {
        val state = _uiState.value
        val imgA = state.diffImageA ?: return
        val imgB = state.diffImageB ?: return
        if (state.isBusy) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    progress = 0.02f,
                    stageMessage = "Opening disc images...",
                    statusMessage = null,
                    isErrorStatus = false
                )
            }
            try {
                val report = withContext(Dispatchers.IO) {
                    isoReader.openOpticalSafUri(appContext, imgA.uri).use { srcA ->
                        isoReader.openOpticalSafUri(appContext, imgB.uri).use { srcB ->
                            DiscForgeV2BetaEngine.compareDiscImages(
                                reader = isoReader,
                                sourceA = srcA,
                                nameA = imgA.name,
                                sourceB = srcB,
                                nameB = imgB.name,
                                deepHashVerify = state.diffDeepHashVerify
                            ) { frac, stage ->
                                _uiState.update { cur -> cur.copy(progress = frac, stageMessage = stage) }
                            }
                        }
                    }
                }
                val summary = if (report.isStructurallyIdentical) {
                    "Images match cleanly (${report.identicalCount} identical files)"
                } else {
                    "Diff finished: ${report.modifiedCount} modified, ${report.addedCount} added, ${report.removedCount} removed"
                }
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        progress = 1f,
                        stageMessage = "",
                        diffReport = report,
                        statusMessage = summary,
                        isErrorStatus = false
                    )
                }
            } catch (e: Exception) {
                Log.e("DiscForgeV2BetaVM", "Image diff failed", e)
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        progress = 0f,
                        stageMessage = "",
                        statusMessage = "Compare failed: ${e.localizedMessage ?: "Unsupported disc image"}",
                        isErrorStatus = true
                    )
                }
            }
        }
    }

    fun exportDiffReportToUri(destUri: Uri) {
        val report = _uiState.value.diffReport ?: return
        viewModelScope.launch {
            try {
                val text = DiscForgeV2BetaEngine.formatDiffReportText(report)
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(destUri, "wt")?.use { os ->
                        os.write(text.toByteArray(StandardCharsets.UTF_8))
                        os.flush()
                    } ?: throw IOException("Cannot open destination URI")
                }
                _uiState.update {
                    it.copy(statusMessage = "Saved diff report (${CapacityCalculator.formatBytes(text.length.toLong())})", isErrorStatus = false)
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(statusMessage = "Export failed: ${e.localizedMessage}", isErrorStatus = true)
                }
            }
        }
    }

    // ---------------- Tab 2: Multi-Volume Split & Rejoin ----------------

    fun pickSplitSource(uri: Uri) {
        viewModelScope.launch {
            val file = resolveSafFile(uri)
            _uiState.update {
                it.copy(
                    splitSourceFile = file,
                    splitReport = null,
                    statusMessage = "Ready to split ${file.name} (${CapacityCalculator.formatBytes(file.sizeBytes)})",
                    isErrorStatus = false
                )
            }
        }
    }

    fun selectSplitPreset(preset: SplitVolumePreset) {
        _uiState.update { it.copy(splitPreset = preset) }
    }

    fun updateSplitCustomMb(mb: Int) {
        _uiState.update { it.copy(splitCustomMb = mb.coerceIn(1, 4096)) }
    }

    fun setSplitWriteSfv(enabled: Boolean) {
        _uiState.update { it.copy(splitWriteSfv = enabled) }
    }

    fun resolveSplitChunkBytes(): Long {
        val st = _uiState.value
        return if (st.splitPreset == SplitVolumePreset.CUSTOM) {
            st.splitCustomMb.coerceIn(1, 4096).toLong() * 1024L * 1024L
        } else {
            st.splitPreset.chunkSizeBytes
        }
    }

    fun splitSourceIntoTreeUri(treeUri: Uri) {
        val state = _uiState.value
        val src = state.splitSourceFile ?: return
        if (state.isBusy) return
        val chunkBytes = resolveSplitChunkBytes()

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    progress = 0.02f,
                    stageMessage = "Preparing multi-volume split...",
                    statusMessage = null,
                    isErrorStatus = false
                )
            }
            try {
                val report = withContext(Dispatchers.IO) {
                    val parentDocUri = SafDocumentHelper.ensureSubfolderInTree(appContext, treeUri, "")
                    val input = appContext.contentResolver.openInputStream(src.uri)
                        ?: throw IOException("Cannot read source file ${src.name}")
                    input.use { ins ->
                        DiscForgeV2BetaEngine.splitStreamToVolumes(
                            inputStream = ins,
                            totalBytes = src.sizeBytes,
                            sourceFilename = src.name,
                            chunkSizeBytes = chunkBytes,
                            openPartStream = { partName ->
                                val existing = SafDocumentHelper.findChildDocument(appContext, treeUri, parentDocUri, partName)
                                if (existing != null) {
                                    SafDocumentHelper.openOverwriteOutputStream(
                                        appContext,
                                        treeUri,
                                        parentDocUri,
                                        existing,
                                        partName,
                                        "application/octet-stream"
                                    )
                                } else {
                                    val created = SafDocumentHelper.createFileInDirectory(
                                        appContext,
                                        parentDocUri,
                                        partName,
                                        "application/octet-stream"
                                    )
                                    appContext.contentResolver.openOutputStream(created, "wt")
                                        ?: appContext.contentResolver.openOutputStream(created, "w")
                                        ?: throw IOException("Cannot write split volume $partName")
                                }
                            },
                            writeSfvManifest = if (state.splitWriteSfv) { manifestName, content ->
                                val existing = SafDocumentHelper.findChildDocument(appContext, treeUri, parentDocUri, manifestName)
                                val out = if (existing != null) {
                                    SafDocumentHelper.openOverwriteOutputStream(
                                        appContext,
                                        treeUri,
                                        parentDocUri,
                                        existing,
                                        manifestName,
                                        "text/plain"
                                    )
                                } else {
                                    val created = SafDocumentHelper.createFileInDirectory(
                                        appContext,
                                        parentDocUri,
                                        manifestName,
                                        "text/plain"
                                    )
                                    appContext.contentResolver.openOutputStream(created, "wt")
                                        ?: throw IOException("Cannot write $manifestName")
                                }
                                out.use { os ->
                                    os.write(content.toByteArray(StandardCharsets.UTF_8))
                                    os.flush()
                                }
                            } else null
                        ) { frac, stage ->
                            _uiState.update { cur -> cur.copy(progress = frac, stageMessage = stage) }
                        }
                    }
                }
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        progress = 1f,
                        stageMessage = "",
                        splitReport = report,
                        statusMessage = "Split into ${report.parts.size} parts (${CapacityCalculator.formatBytes(report.totalBytes)})",
                        isErrorStatus = false
                    )
                }
            } catch (e: Exception) {
                Log.e("DiscForgeV2BetaVM", "Volume split failed", e)
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        progress = 0f,
                        stageMessage = "",
                        statusMessage = "Split failed: ${e.localizedMessage}",
                        isErrorStatus = true
                    )
                }
            }
        }
    }

    fun pickRejoinParts(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val resolved = withContext(Dispatchers.IO) {
                val items = uris.map { u ->
                    val doc = SafDocumentHelper.resolveDocumentFile(appContext, u, "v2")
                    V2PickedFile(u, doc.name, doc.source.sizeBytes)
                }
                DiscForgeV2BetaEngine.sortSplitPartsNaturally(items) { it.name }
            }
            _uiState.update {
                it.copy(
                    rejoinParts = resolved,
                    rejoinReport = null,
                    statusMessage = "Queued ${resolved.size} split parts in natural order",
                    isErrorStatus = false
                )
            }
        }
    }

    fun clearRejoinParts() {
        _uiState.update { it.copy(rejoinParts = emptyList(), rejoinReport = null) }
    }

    fun rejoinPartsToUri(destUri: Uri, outputFilename: String) {
        val state = _uiState.value
        val parts = state.rejoinParts
        if (parts.isEmpty() || state.isBusy) return
        val expectedBytes = parts.sumOf { it.sizeBytes }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    progress = 0.02f,
                    stageMessage = "Rejoining ${parts.size} parts...",
                    statusMessage = null,
                    isErrorStatus = false
                )
            }
            try {
                val report = withContext(Dispatchers.IO) {
                    val out = appContext.contentResolver.openOutputStream(destUri, "wt")
                        ?: throw IOException("Cannot open destination image for writing")
                    out.use { os ->
                        val openers = parts.map { p ->
                            p.name to {
                                appContext.contentResolver.openInputStream(p.uri)
                                    ?: throw IOException("Cannot open split part ${p.name}")
                            }
                        }
                        DiscForgeV2BetaEngine.rejoinSplitVolumes(
                            orderedParts = openers,
                            outputStream = os,
                            outputFilename = outputFilename,
                            expectedTotalBytes = expectedBytes
                        ) { frac, stage ->
                            _uiState.update { cur -> cur.copy(progress = frac, stageMessage = stage) }
                        }
                    }
                }
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        progress = 1f,
                        stageMessage = "",
                        rejoinReport = report,
                        statusMessage = "Rejoined ${report.partCount} parts into $outputFilename (${CapacityCalculator.formatBytes(report.totalBytes)})",
                        isErrorStatus = false
                    )
                }
            } catch (e: Exception) {
                Log.e("DiscForgeV2BetaVM", "Volume rejoin failed", e)
                SafDocumentHelper.deleteDocumentSilently(appContext, destUri)
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        progress = 0f,
                        stageMessage = "",
                        statusMessage = "Rejoin failed: ${e.localizedMessage}",
                        isErrorStatus = true
                    )
                }
            }
        }
    }

    // ---------------- Tab 3: Archival Manifest Generator ----------------

    fun pickManifestSource(uri: Uri) {
        viewModelScope.launch {
            val file = resolveSafFile(uri)
            _uiState.update {
                it.copy(
                    manifestSourceFile = file,
                    manifestReport = null,
                    manifestPreviewText = "",
                    statusMessage = "Loaded ${file.name} for archival manifest",
                    isErrorStatus = false
                )
            }
        }
    }

    fun setManifestComputeSha256(enabled: Boolean) {
        _uiState.update { it.copy(manifestComputeSha256 = enabled) }
    }

    fun selectManifestFormat(format: DiscManifestFormat) {
        _uiState.update { cur ->
            val preview = cur.manifestReport?.let { rep ->
                DiscForgeV2BetaEngine.formatManifest(rep, format).take(3500)
            }.orEmpty()
            cur.copy(manifestFormat = format, manifestPreviewText = preview)
        }
    }

    fun generateManifest() {
        val state = _uiState.value
        val src = state.manifestSourceFile ?: return
        if (state.isBusy) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    progress = 0.02f,
                    stageMessage = "Scanning optical disc entries...",
                    statusMessage = null,
                    isErrorStatus = false
                )
            }
            try {
                val report = withContext(Dispatchers.IO) {
                    isoReader.openOpticalSafUri(appContext, src.uri).use { sectorSrc ->
                        DiscForgeV2BetaEngine.generateDiscManifest(
                            reader = isoReader,
                            source = sectorSrc,
                            filename = src.name,
                            computeSha256 = state.manifestComputeSha256
                        ) { frac, stage ->
                            _uiState.update { cur -> cur.copy(progress = frac, stageMessage = stage) }
                        }
                    }
                }
                val preview = DiscForgeV2BetaEngine.formatManifest(report, state.manifestFormat).take(3500)
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        progress = 1f,
                        stageMessage = "",
                        manifestReport = report,
                        manifestPreviewText = preview,
                        statusMessage = "Cataloged ${report.fileCount} files & ${report.directoryCount} folders in ${report.elapsedMs} ms",
                        isErrorStatus = false
                    )
                }
            } catch (e: Exception) {
                Log.e("DiscForgeV2BetaVM", "Manifest generation failed", e)
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        progress = 0f,
                        stageMessage = "",
                        statusMessage = "Manifest failed: ${e.localizedMessage}",
                        isErrorStatus = true
                    )
                }
            }
        }
    }

    fun exportManifestToUri(destUri: Uri) {
        val state = _uiState.value
        val report = state.manifestReport ?: return
        viewModelScope.launch {
            try {
                val text = DiscForgeV2BetaEngine.formatManifest(report, state.manifestFormat)
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(destUri, "wt")?.use { os ->
                        os.write(text.toByteArray(StandardCharsets.UTF_8))
                        os.flush()
                    } ?: throw IOException("Cannot open destination URI")
                }
                _uiState.update {
                    it.copy(
                        statusMessage = "Saved ${state.manifestFormat.label} (${CapacityCalculator.formatBytes(text.length.toLong())})",
                        isErrorStatus = false
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(statusMessage = "Export failed: ${e.localizedMessage}", isErrorStatus = true)
                }
            }
        }
    }

    // ---------------- Tab 4: ISO 9660 / Joliet Volume Header Patcher ----------------

    fun pickPatchSource(uri: Uri) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    progress = 0.25f,
                    stageMessage = "Reading ISO 9660 Primary Volume Descriptor...",
                    statusMessage = null,
                    isErrorStatus = false
                )
            }
            try {
                val file = resolveSafFile(uri)
                val fields = withContext(Dispatchers.IO) {
                    val ins = appContext.contentResolver.openInputStream(uri)
                        ?: throw IOException("Cannot open ISO image ${file.name}")
                    ins.use { stream ->
                        DiscForgeV2BetaAdvancedEngine.readIsoHeaderFields(stream, file.name, file.sizeBytes)
                    }
                }
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        progress = 1f,
                        stageMessage = "",
                        patchSourceFile = file,
                        patchFields = fields,
                        patchReport = null,
                        statusMessage = if (fields.hasJolietDescriptor) {
                            "Loaded ISO 9660 PVD (LBA ${fields.pvdSectorIndex}) + Joliet SVD (LBA ${fields.jolietSvdSectorIndex})"
                        } else {
                            "Loaded ISO 9660 PVD (LBA ${fields.pvdSectorIndex})"
                        },
                        isErrorStatus = false
                    )
                }
            } catch (e: Exception) {
                Log.e("DiscForgeV2BetaVM", "Read ISO header failed", e)
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        progress = 0f,
                        stageMessage = "",
                        patchSourceFile = null,
                        patchFields = null,
                        patchReport = null,
                        statusMessage = e.localizedMessage ?: "Unsupported disc image for header patching",
                        isErrorStatus = true
                    )
                }
            }
        }
    }

    fun updatePatchFields(transform: (IsoHeaderFields) -> IsoHeaderFields) {
        _uiState.update { cur ->
            val current = cur.patchFields ?: return@update cur
            cur.copy(patchFields = transform(current))
        }
    }

    fun savePatchedIsoToUri(destUri: Uri, outputFilename: String) {
        val state = _uiState.value
        val src = state.patchSourceFile ?: return
        val fields = state.patchFields ?: return
        if (state.isBusy) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    progress = 0.02f,
                    stageMessage = "Patching ISO volume headers...",
                    statusMessage = null,
                    isErrorStatus = false
                )
            }
            try {
                val report = withContext(Dispatchers.IO) {
                    val ins = appContext.contentResolver.openInputStream(src.uri)
                        ?: throw IOException("Cannot read source ISO ${src.name}")
                    val out = appContext.contentResolver.openOutputStream(destUri, "wt")
                        ?: throw IOException("Cannot write patched ISO")
                    ins.use { input ->
                        out.use { output ->
                            DiscForgeV2BetaAdvancedEngine.patchIsoHeaderStream(
                                inputStream = input,
                                totalBytes = src.sizeBytes,
                                outputStream = output,
                                outputFilename = outputFilename,
                                fields = fields
                            ) { frac, stage ->
                                _uiState.update { cur -> cur.copy(progress = frac, stageMessage = stage) }
                            }
                        }
                    }
                }
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        progress = 1f,
                        stageMessage = "",
                        patchReport = report,
                        statusMessage = "Patched ISO saved as $outputFilename (${CapacityCalculator.formatBytes(report.totalBytes)})",
                        isErrorStatus = false
                    )
                }
            } catch (e: Exception) {
                Log.e("DiscForgeV2BetaVM", "Patch ISO failed", e)
                SafDocumentHelper.deleteDocumentSilently(appContext, destUri)
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        progress = 0f,
                        stageMessage = "",
                        statusMessage = "Header patch failed: ${e.localizedMessage}",
                        isErrorStatus = true
                    )
                }
            }
        }
    }

    // ---------------- Tab 5: Optical Surface Integrity & Hash Scanner ----------------

    fun pickScanSource(uri: Uri) {
        viewModelScope.launch {
            val file = resolveSafFile(uri)
            _uiState.update {
                it.copy(
                    scanSourceFile = file,
                    scanReport = null,
                    statusMessage = "Ready to scan ${file.name} (${CapacityCalculator.formatBytes(file.sizeBytes)})",
                    isErrorStatus = false
                )
            }
        }
    }

    fun runSurfaceScan() {
        val state = _uiState.value
        val src = state.scanSourceFile ?: return
        if (state.isBusy) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    progress = 0.02f,
                    stageMessage = "Starting full optical surface scan...",
                    statusMessage = null,
                    isErrorStatus = false
                )
            }
            try {
                val report = withContext(Dispatchers.IO) {
                    val ins = appContext.contentResolver.openInputStream(src.uri)
                        ?: throw IOException("Cannot read image ${src.name}")
                    ins.use { stream ->
                        DiscForgeV2BetaAdvancedEngine.scanOpticalSurface(
                            inputStream = stream,
                            totalBytes = src.sizeBytes,
                            filename = src.name
                        ) { frac, stage ->
                            _uiState.update { cur -> cur.copy(progress = frac, stageMessage = stage) }
                        }
                    }
                }
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        progress = 1f,
                        stageMessage = "",
                        scanReport = report,
                        statusMessage = "Scanned ${report.totalSectors} sectors in ${report.elapsedMs} ms • CRC-32 ${report.crc32Hex}",
                        isErrorStatus = false
                    )
                }
            } catch (e: Exception) {
                Log.e("DiscForgeV2BetaVM", "Surface scan failed", e)
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        progress = 0f,
                        stageMessage = "",
                        statusMessage = "Surface scan failed: ${e.localizedMessage}",
                        isErrorStatus = true
                    )
                }
            }
        }
    }

    fun exportSurfaceScanReportToUri(destUri: Uri) {
        val report = _uiState.value.scanReport ?: return
        viewModelScope.launch {
            try {
                val text = DiscForgeV2BetaAdvancedEngine.formatSurfaceScanReportText(report)
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(destUri, "wt")?.use { os ->
                        os.write(text.toByteArray(StandardCharsets.UTF_8))
                        os.flush()
                    } ?: throw IOException("Cannot open destination URI")
                }
                _uiState.update {
                    it.copy(
                        statusMessage = "Saved surface verification report (${CapacityCalculator.formatBytes(text.length.toLong())})",
                        isErrorStatus = false
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(statusMessage = "Export failed: ${e.localizedMessage}", isErrorStatus = true)
                }
            }
        }
    }

    private suspend fun resolveSafFile(uri: Uri): V2PickedFile = withContext(Dispatchers.IO) {
        val doc = SafDocumentHelper.resolveDocumentFile(appContext, uri, "v2_beta")
        V2PickedFile(uri = uri, name = doc.name, sizeBytes = doc.source.sizeBytes)
    }
}

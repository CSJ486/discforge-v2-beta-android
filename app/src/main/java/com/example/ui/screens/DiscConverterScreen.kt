package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.CapacityCalculator
import com.example.engine.DetectedOpticalImageLayout
import com.example.i18n.ConverterStrings
import com.example.i18n.LocalAppStrings
import com.example.model.ChdOutputMode
import com.example.model.ConvertFormatCategory
import com.example.model.ConverterSectorOverride
import com.example.model.DiscConversionOptions
import com.example.model.DiscConversionReport
import com.example.model.DiscConvertFormat
import com.example.model.Iso9660Level
import com.example.model.ParsedCueOrCcdSheet
import com.example.model.UdfRevision
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.filled.Bolt
import com.example.ui.theme.LocalContentBarPadding
import com.example.ui.viewmodel.BinCueToolsUiState
import com.example.ui.viewmodel.ConverterScreenTab
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun DiscConverterScreen(
    sourceFilename: String?,
    sourceBytes: Long,
    detectedLayout: DetectedOpticalImageLayout?,
    descriptorFilename: String?,
    parsedSheet: ParsedCueOrCcdSheet?,
    options: DiscConversionOptions,
    lastReport: DiscConversionReport?,
    isConverting: Boolean,
    conversionProgress: Float,
    statusMessage: String?,
    hasLastOutputToInspect: Boolean = false,
    binCueState: BinCueToolsUiState = BinCueToolsUiState(),
    onSelectConverterTab: (ConverterScreenTab) -> Unit = {},
    onPickMergeCue: () -> Unit = {},
    onPickMergeBins: () -> Unit = {},
    onAutoMatchMergeFolder: () -> Unit = {},
    onUpdateMergeOutputName: (String) -> Unit = {},
    onMoveStandaloneBin: (Int, Int) -> Unit = { _, _ -> },
    onCycleStandaloneBinMode: (Int) -> Unit = {},
    onRemoveStandaloneBin: (Int) -> Unit = {},
    onClearMergeWorkspace: () -> Unit = {},
    onStartMultiBinMerge: () -> Unit = {},
    onCancelMultiBinMerge: () -> Unit = {},
    onSaveMergedCue: () -> Unit = {},
    onGenerateCueFromBinary: () -> Unit = {},
    onLoadCueForRepair: () -> Unit = {},
    onUpdateCueToolText: (String) -> Unit = {},
    onUpdateCueToolOverrideBinName: (String) -> Unit = {},
    onApplyCuePathRepair: () -> Unit = {},
    onSaveCueTool: () -> Unit = {},
    onPickSourceImage: () -> Unit,
    onPickDescriptorSheet: () -> Unit,
    onClearDescriptorSheet: () -> Unit,
    onClearSource: () -> Unit,
    onUpdateOptions: ((DiscConversionOptions) -> DiscConversionOptions) -> Unit,
    onResetOptions: () -> Unit = { onUpdateOptions { DiscConversionOptions() } },
    onCancelConversion: () -> Unit,
    onInspectInExplorer: () -> Unit,
    onInspectConvertedOutput: () -> Unit = {},
    onConvertClick: (DiscConvertFormat) -> Unit
) {
    val conv = LocalAppStrings.current.converter
    var targetFormat by remember { mutableStateOf(DiscConvertFormat.ISO_9660_JOLIET) }
    var activeCategory by remember { mutableStateOf(ConvertFormatCategory.FILESYSTEM) }
    var showTracksInspector by remember(sourceFilename) { mutableStateOf(false) }
    var showSidecarPreview by remember(lastReport) { mutableStateOf(false) }

    LaunchedEffect(sourceFilename, detectedLayout?.hasOpticalFilesystem, detectedLayout?.isDescriptorOnly) {
        val layout = detectedLayout ?: return@LaunchedEffect
        if (!layout.isDescriptorOnly && !layout.hasOpticalFilesystem && targetFormat.isFilesystemRebuild) {
            activeCategory = ConvertFormatCategory.CONTAINER_RAW
            targetFormat = DiscConvertFormat.BIN_CUE
        }
    }

    val missingRequiredFilesystem = targetFormat.isFilesystemRebuild &&
        detectedLayout != null &&
        !detectedLayout.isDescriptorOnly &&
        !detectedLayout.hasOpticalFilesystem

    val canConvert = detectedLayout != null &&
        !detectedLayout.isDescriptorOnly &&
        (detectedLayout.chdInfo?.isReadableCodec ?: true) &&
        !missingRequiredFilesystem &&
        !isConverting

    val activeFormatText = conv.formatText(targetFormat)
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
        // Hero Banner
        Surface(
            shape = RoundedCornerShape(18.dp),
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                        )
                    )
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Filled.SwapHoriz,
                            contentDescription = conv.heroTitle,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            conv.heroTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        conv.heroSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Converter Tool Mode Tabs
        val tabs = ConverterScreenTab.entries
        PrimaryTabRow(
            selectedTabIndex = tabs.indexOf(binCueState.activeTab).coerceAtLeast(0),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .testTag("converter_mode_tabs")
        ) {
            tabs.forEach { tab ->
                Tab(
                    selected = binCueState.activeTab == tab,
                    onClick = { onSelectConverterTab(tab) },
                    modifier = Modifier.testTag("converter_tab_${tab.name.lowercase(Locale.US)}"),
                    text = {
                        Text(
                            tab.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (binCueState.activeTab == tab) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                )
            }
        }

        when (binCueState.activeTab) {
            ConverterScreenTab.MULTI_BIN_MERGE -> {
                MultiBinMergeTabContent(
                    state = binCueState,
                    onPickMergeCue = onPickMergeCue,
                    onPickMergeBins = onPickMergeBins,
                    onAutoMatchFolder = onAutoMatchMergeFolder,
                    onUpdateOutputBaseName = onUpdateMergeOutputName,
                    onMoveStandaloneBin = onMoveStandaloneBin,
                    onCycleStandaloneBinMode = onCycleStandaloneBinMode,
                    onRemoveStandaloneBin = onRemoveStandaloneBin,
                    onClearWorkspace = onClearMergeWorkspace,
                    onStartMerge = onStartMultiBinMerge,
                    onCancelMerge = onCancelMultiBinMerge,
                    onSaveMergedCue = onSaveMergedCue
                )
            }
            ConverterScreenTab.CUE_TOOLS -> {
                CueToolsTabContent(
                    state = binCueState,
                    onGenerateCueFromBinary = onGenerateCueFromBinary,
                    onLoadCueForRepair = onLoadCueForRepair,
                    onUpdateCueText = onUpdateCueToolText,
                    onUpdateOverrideBinName = onUpdateCueToolOverrideBinName,
                    onApplyPathRepair = onApplyCuePathRepair,
                    onSaveCue = onSaveCueTool
                )
            }
            ConverterScreenTab.CONVERT -> {
                // Quick Presets Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Bolt,
                        contentDescription = "Quick presets",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    AssistChip(
                        onClick = {
                            activeCategory = ConvertFormatCategory.CONTAINER_RAW
                            targetFormat = DiscConvertFormat.BIN_CUE
                            onUpdateOptions {
                                it.copy(
                                    sectorOverride = ConverterSectorOverride.MODE_2_XA,
                                    verifyChecksums = true
                                )
                            }
                        },
                        enabled = !isConverting,
                        label = { Text("PS1 / Retro BIN+CUE") },
                        modifier = Modifier.testTag("converter_preset_ps1_bin_cue")
                    )
                    AssistChip(
                        onClick = {
                            activeCategory = ConvertFormatCategory.CONTAINER_RAW
                            targetFormat = DiscConvertFormat.CHD
                            onUpdateOptions {
                                it.copy(
                                    chdOutputMode = ChdOutputMode.V4_ZLIB,
                                    chdZlibLevel = 6
                                )
                            }
                        },
                        enabled = !isConverting,
                        label = { Text("Emulator CHD") },
                        modifier = Modifier.testTag("converter_preset_chd")
                    )
                    AssistChip(
                        onClick = {
                            activeCategory = ConvertFormatCategory.CONTAINER_RAW
                            targetFormat = DiscConvertFormat.CSO
                            onUpdateOptions { it.copy(csoZlibLevel = 6) }
                        },
                        enabled = !isConverting,
                        label = { Text("PSP CSO") },
                        modifier = Modifier.testTag("converter_preset_cso")
                    )
                    AssistChip(
                        onClick = {
                            activeCategory = ConvertFormatCategory.FILESYSTEM
                            targetFormat = DiscConvertFormat.ISO_9660_JOLIET
                            onUpdateOptions { it.copy(isoLevel = Iso9660Level.LEVEL_3) }
                        },
                        enabled = !isConverting,
                        label = { Text("PC ISO+Joliet") },
                        modifier = Modifier.testTag("converter_preset_pc_iso")
                    )
                    AssistChip(
                        onClick = {
                            activeCategory = ConvertFormatCategory.FILESYSTEM
                            targetFormat = DiscConvertFormat.UDF
                            onUpdateOptions { it.copy(udfRevision = UdfRevision.REV_2_50) }
                        },
                        enabled = !isConverting,
                        label = { Text("Large >4GB UDF") },
                        modifier = Modifier.testTag("converter_preset_udf")
                    )
                }

        // 1. Source Disc Image Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        conv.sourceSectionTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    if (sourceFilename != null && !isConverting) {
                        TextButton(
                            onClick = onClearSource,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("converter_clear_source_button")
                        ) {
                            Icon(Icons.Filled.Clear, contentDescription = conv.clearButton, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(conv.clearButton)
                        }
                    }
                }

                Text(
                    conv.supportedInputs,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = onPickSourceImage,
                    enabled = !isConverting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("converter_pick_source_button")
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (detectedLayout?.isDescriptorOnly == true) {
                            conv.pickSourcePaired
                        } else {
                            sourceFilename ?: conv.pickSourceDefault
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Optional Descriptor Pairing (.CCD / .CUE)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onPickDescriptorSheet,
                        enabled = !isConverting,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("converter_pick_descriptor_button")
                    ) {
                        Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            descriptorFilename ?: conv.attachDescriptor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (descriptorFilename != null && !isConverting) {
                        IconButton(
                            onClick = onClearDescriptorSheet,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("converter_clear_descriptor_button")
                        ) {
                            Icon(Icons.Filled.Clear, contentDescription = conv.clearButton)
                        }
                    }
                }

                if (detectedLayout != null && sourceFilename != null) {
                    val isWarn = detectedLayout.isDescriptorOnly || (detectedLayout.chdInfo?.isReadableCodec == false)
                    Surface(
                        color = if (isWarn) {
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        },
                        contentColor = if (isWarn) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        shape = RoundedCornerShape(12.dp)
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
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        if (isWarn) Icons.Filled.Warning else Icons.Filled.Album,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        detectedLayout.detectedFormatLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            if (detectedLayout.isDescriptorOnly) {
                                Text(
                                    conv.descriptorNotice,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            } else {
                                Text(
                                    "${CapacityCalculator.formatBytes(sourceBytes)} • ${detectedLayout.sectorCount} ${conv.sectorsUnit} x ${detectedLayout.physicalSectorSize} B" +
                                        if (detectedLayout.subchannelBytes > 0) " (+${detectedLayout.subchannelBytes}B ${conv.subchannelNoteSuffix})" else "",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (detectedLayout.hasOpticalFilesystem || detectedLayout.isBootable) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        detectedLayout.filesystemSummary?.let { fs ->
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    fs,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        if (detectedLayout.isBootable) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                                modifier = Modifier.testTag("converter_bootable_badge")
                                            ) {
                                                Text(
                                                    conv.bootableBadge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        detectedLayout.volumeLabel?.let { vol ->
                                            Text(
                                                "${conv.labelPrefix}: $vol",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.align(Alignment.CenterVertically)
                                            )
                                        }
                                    }
                                }
                            }

                            detectedLayout.chdInfo?.let { chd ->
                                Text(
                                    "CHD v${chd.version} • ${chd.totalHunks} hunks (${chd.hunkBytes} B/hunk, unit ${chd.unitBytes} B) • Raw SHA-1: ${chd.rawSha1Hex.take(12)}...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (chd.unsupportedCodecReason != null) {
                                    Text(
                                        chd.unsupportedCodecReason,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }

                            detectedLayout.csoInfo?.let { cso ->
                                Text(
                                    "CISO v${cso.version} • ${cso.totalBlocks} blocks (${CapacityCalculator.formatBytes(cso.totalBytes)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // Track & metadata collapsible inspector + Explore handoff
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val tracks = detectedLayout.tracks.ifEmpty { parsedSheet?.tracks.orEmpty() }
                                if (tracks.isNotEmpty() || detectedLayout.chdInfo != null) {
                                    TextButton(
                                        onClick = { showTracksInspector = !showTracksInspector },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("converter_toggle_tracks_button")
                                    ) {
                                        Icon(
                                            if (showTracksInspector) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            String.format(Locale.getDefault(), conv.tracksButtonFormat, tracks.size.coerceAtLeast(1)),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (!detectedLayout.isDescriptorOnly && (detectedLayout.chdInfo?.isReadableCodec != false)) {
                                    TextButton(
                                        onClick = onInspectInExplorer,
                                        enabled = !isConverting,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("converter_inspect_explorer_button")
                                    ) {
                                        Icon(Icons.Filled.Search, contentDescription = conv.exploreFiles, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            conv.exploreFiles,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(visible = showTracksInspector) {
                                val tracks = detectedLayout.tracks.ifEmpty { parsedSheet?.tracks.orEmpty() }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.65f))
                                        .padding(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (tracks.isEmpty()) {
                                        Text(
                                            String.format(Locale.getDefault(), conv.singleDataTrackSummary, detectedLayout.sectorCount),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    } else {
                                        tracks.forEach { trk ->
                                            Text(
                                                "Track %02d • %s • LBA %d (%d frames)".format(
                                                    Locale.US,
                                                    trk.trackNumber,
                                                    trk.modeLabel,
                                                    trk.startLba,
                                                    trk.frameCount
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Output Format Card (Grouped by Filesystem vs Container/Raw)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        conv.targetSectionTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            activeFormatText.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConvertFormatCategory.entries.forEach { cat ->
                        val catTitle = when (cat) {
                            ConvertFormatCategory.FILESYSTEM -> conv.categoryFilesystem
                            ConvertFormatCategory.CONTAINER_RAW -> conv.categoryContainerRaw
                        }
                        FilterChip(
                            selected = activeCategory == cat,
                            onClick = { activeCategory = cat },
                            label = {
                                Text(
                                    catTitle,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            enabled = !isConverting,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("converter_category_${cat.name.lowercase(Locale.US)}")
                        )
                    }
                }

                DiscConvertFormat.entries
                    .filter { it.category == activeCategory }
                    .forEach { fmt ->
                        val fmtText = conv.formatText(fmt)
                        val selected = targetFormat == fmt
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isConverting) { targetFormat = fmt }
                                .testTag("converter_target_${fmt.name.lowercase(Locale.US)}"),
                            colors = CardDefaults.cardColors(
                                containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = { if (!isConverting) targetFormat = fmt },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            fmtText.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f, fill = false),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (fmt.sidecarExtension != null) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    "+.${fmt.sidecarExtension.uppercase(Locale.US)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        } else if (fmt == DiscConvertFormat.CHD || fmt == DiscConvertFormat.CSO) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.tertiaryContainer
                                            ) {
                                                Text(
                                                    conv.badgeCompressed,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        } else if (fmt.isFilesystemRebuild) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    conv.badgeRebuildFs,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        fmtText.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                if (missingRequiredFilesystem) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Text(
                                conv.missingFsWarning,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        }

        // 3. Conversion Options Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        conv.optionsSectionTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    if (options != DiscConversionOptions() && !isConverting) {
                        TextButton(
                            onClick = onResetOptions,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("converter_reset_options_button")
                        ) {
                            Icon(Icons.Filled.RestartAlt, contentDescription = conv.resetOptionsButton, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(conv.resetOptionsButton)
                        }
                    }
                }

                // Filesystem Rebuild Settings (ISO 9660, Joliet, Rock Ridge, UDF, Bridge)
                AnimatedVisibility(visible = targetFormat.isFilesystemRebuild) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Storage, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                conv.targetFsConfigTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        OutlinedTextField(
                            value = options.customVolumeLabel,
                            onValueChange = { text ->
                                onUpdateOptions { it.copy(customVolumeLabel = text.take(32)) }
                            },
                            label = { Text(conv.volumeLabelOverrideLabel) },
                            placeholder = {
                                Text(detectedLayout?.volumeLabel ?: conv.volumeLabelPlaceholder)
                            },
                            singleLine = true,
                            enabled = !isConverting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("converter_volume_label_input")
                        )

                        if (targetFormat != DiscConvertFormat.UDF) {
                            Text(
                                conv.isoLevelLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    Iso9660Level.LEVEL_1 to conv.isoLevel1Short,
                                    Iso9660Level.LEVEL_2 to conv.isoLevel2Short,
                                    Iso9660Level.LEVEL_3 to conv.isoLevel3Short
                                ).forEach { (lvl, shortLbl) ->
                                    FilterChip(
                                        selected = options.isoLevel == lvl,
                                        onClick = {
                                            if (!isConverting) onUpdateOptions { it.copy(isoLevel = lvl) }
                                        },
                                        label = {
                                            Text(
                                                shortLbl,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        enabled = !isConverting,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("converter_iso_level_${lvl.name.lowercase(Locale.US)}")
                                    )
                                }
                            }
                        }

                        if (targetFormat == DiscConvertFormat.UDF || targetFormat == DiscConvertFormat.ISO_UDF_BRIDGE) {
                            Text(
                                conv.udfRevisionLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    UdfRevision.REV_1_02 to "1.02",
                                    UdfRevision.REV_1_50 to "1.50",
                                    UdfRevision.REV_2_01 to "2.01",
                                    UdfRevision.REV_2_50 to "2.50"
                                ).forEach { (rev, shortLbl) ->
                                    FilterChip(
                                        selected = options.udfRevision == rev,
                                        onClick = {
                                            if (!isConverting) onUpdateOptions { it.copy(udfRevision = rev) }
                                        },
                                        label = { Text(shortLbl) },
                                        enabled = !isConverting,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("converter_udf_rev_${shortLbl.replace(".", "_")}")
                                    )
                                }
                            }
                        }

                        if (targetFormat == DiscConvertFormat.ISO_UDF_BRIDGE) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        conv.bridgeIncludeJolietTitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        conv.bridgeIncludeJolietDesc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = options.bridgeIncludeJoliet,
                                    onCheckedChange = { checked ->
                                        if (!isConverting) onUpdateOptions { it.copy(bridgeIncludeJoliet = checked) }
                                    },
                                    enabled = !isConverting,
                                    modifier = Modifier.testTag("converter_bridge_joliet_switch")
                                )
                            }
                        }

                        if (targetFormat != DiscConvertFormat.UDF) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        conv.preserveBootTitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        conv.preserveBootDesc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = options.preserveElToritoBoot,
                                    onCheckedChange = { checked ->
                                        if (!isConverting) onUpdateOptions { it.copy(preserveElToritoBoot = checked) }
                                    },
                                    enabled = !isConverting,
                                    modifier = Modifier.testTag("converter_preserve_boot_switch")
                                )
                            }
                        }
                        HorizontalDivider()
                    }
                }

                Text(
                    conv.sectorLayoutLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        ConverterSectorOverride.AUTO to conv.sectorAuto,
                        ConverterSectorOverride.MODE_1 to conv.sectorMode1,
                        ConverterSectorOverride.MODE_2_XA to conv.sectorMode2Xa
                    ).forEach { (mode, shortText) ->
                        FilterChip(
                            selected = options.sectorOverride == mode,
                            onClick = {
                                if (!isConverting) onUpdateOptions { it.copy(sectorOverride = mode) }
                            },
                            label = {
                                Text(
                                    shortText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            enabled = !isConverting,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("converter_sector_${mode.name.lowercase(Locale.US)}")
                        )
                    }
                }

                AnimatedVisibility(visible = targetFormat == DiscConvertFormat.CHD) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HorizontalDivider()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                conv.chdSettingsTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ChdOutputMode.entries.forEach { mode ->
                                val modeLabel = when (mode) {
                                    ChdOutputMode.V4_ZLIB -> conv.chdV4Short
                                    ChdOutputMode.V5_UNCOMPRESSED -> conv.chdV5Short
                                }
                                FilterChip(
                                    selected = options.chdOutputMode == mode,
                                    onClick = {
                                        if (!isConverting) onUpdateOptions { it.copy(chdOutputMode = mode) }
                                    },
                                    label = {
                                        Text(
                                            modeLabel,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    enabled = !isConverting,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("converter_chd_mode_${mode.name.lowercase(Locale.US)}")
                                )
                            }
                        }

                        if (options.chdOutputMode == ChdOutputMode.V4_ZLIB) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(conv.deflateLevelLabel, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        "${conv.levelShort} ${options.chdZlibLevel} (${compressionLevelLabel(options.chdZlibLevel, conv)})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Slider(
                                    value = options.chdZlibLevel.toFloat(),
                                    onValueChange = { raw ->
                                        onUpdateOptions { it.copy(chdZlibLevel = raw.roundToInt().coerceIn(1, 9)) }
                                    },
                                    valueRange = 1f..9f,
                                    steps = 7,
                                    enabled = !isConverting,
                                    modifier = Modifier.testTag("converter_chd_zlib_slider")
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = targetFormat == DiscConvertFormat.CSO) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HorizontalDivider()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                conv.csoSettingsTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(conv.zlibDeflateLevelLabel, style = MaterialTheme.typography.bodySmall)
                            Text(
                                "${conv.levelShort} ${options.csoZlibLevel} (${compressionLevelLabel(options.csoZlibLevel, conv)})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = options.csoZlibLevel.toFloat(),
                            onValueChange = { raw ->
                                onUpdateOptions { it.copy(csoZlibLevel = raw.roundToInt().coerceIn(1, 9)) }
                            },
                            valueRange = 1f..9f,
                            steps = 7,
                            enabled = !isConverting,
                            modifier = Modifier.testTag("converter_cso_zlib_slider")
                        )
                    }
                }

                AnimatedVisibility(visible = targetFormat == DiscConvertFormat.CCD_IMG) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    conv.ccdSubchannelTitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    conv.ccdSubchannelDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = options.ccdInclude2448Subchannel,
                                onCheckedChange = { checked ->
                                    if (!isConverting) onUpdateOptions { it.copy(ccdInclude2448Subchannel = checked) }
                                },
                                enabled = !isConverting,
                                modifier = Modifier.testTag("converter_ccd_subchannel_switch")
                            )
                        }
                    }
                }

                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Column {
                            Text(
                                conv.checksumTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                conv.checksumDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = options.verifyChecksums,
                        onCheckedChange = { checked ->
                            if (!isConverting) onUpdateOptions { it.copy(verifyChecksums = checked) }
                        },
                        enabled = !isConverting,
                        modifier = Modifier.testTag("converter_verify_checksums_switch")
                    )
                }
            }
        }

        // Progress Card
        if (isConverting) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth()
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
                        Text(
                            String.format(Locale.getDefault(), conv.convertingProgressFormat, (conversionProgress * 100).toInt()),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onCancelConversion,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("converter_cancel_button")
                        ) {
                            Icon(Icons.Filled.Cancel, contentDescription = conv.cancelButton, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(conv.cancelButton)
                        }
                    }
                    LinearProgressIndicator(
                        progress = { conversionProgress },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        statusMessage?.let { msg ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Album, contentDescription = null)
                    Text(msg, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // Conversion Report & Sidecar Preview Card
        lastReport?.let { report ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("converter_report_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = conv.summaryTitle,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            conv.summaryTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        "${report.primaryOutputFilename} (${CapacityCalculator.formatBytes(report.outputBytes)})" +
                            (report.sidecarOutputFilename?.let { " + $it" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                    report.filesystemSummary?.takeIf { report.targetFormat.isFilesystemRebuild }?.let { fs ->
                        Text(
                            "${conv.summaryFilesystemPrefix}: $fs",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        "${conv.summarySectorsPrefix}: ${report.sectorCount} x ${report.outputSectorSize} B • ${conv.summaryTimePrefix}: ${report.elapsedMs} ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    report.compressionSavedPercent?.let { saved ->
                        val label = if (saved >= 0.0) {
                            "${conv.summarySpaceSavedPrefix}: ${"%.1f".format(Locale.US, saved)}% (${CapacityCalculator.formatBytes(report.inputBytes)} -> ${CapacityCalculator.formatBytes(report.outputBytes)})"
                        } else {
                            "${conv.summaryOverheadPrefix}: ${CapacityCalculator.formatBytes(report.outputBytes)}"
                        }
                        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    report.crc32Hex?.let { crc ->
                        Text(
                            "CRC-32: $crc",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    report.sha1Hex?.let { sha ->
                        Text(
                            "SHA-1: $sha",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (hasLastOutputToInspect) {
                            FilledTonalButton(
                                onClick = onInspectConvertedOutput,
                                enabled = !isConverting,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("converter_inspect_output_button")
                            ) {
                                Icon(Icons.Filled.Search, contentDescription = conv.inspectOutputButton, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(conv.inspectOutputButton)
                            }
                        }
                        if (!report.generatedSidecarPreview.isNullOrBlank()) {
                            TextButton(
                                onClick = { showSidecarPreview = !showSidecarPreview },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("converter_sidecar_preview_button")
                            ) {
                                Icon(
                                    if (showSidecarPreview) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = conv.previewSidecarButton,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(conv.previewSidecarButton)
                            }
                        }
                    }

                    if (!report.generatedSidecarPreview.isNullOrBlank()) {
                        AnimatedVisibility(visible = showSidecarPreview) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    report.generatedSidecarPreview,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = { onConvertClick(targetFormat) },
            enabled = canConvert,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("converter_start_button")
        ) {
            Icon(Icons.Filled.SwapHoriz, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
                "${conv.convertSaveCtaPrefix} ${activeFormatText.label}",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
            }
        }
    }
}

private fun compressionLevelLabel(level: Int, conv: ConverterStrings): String = when {
    level <= 3 -> conv.compFast
    level <= 6 -> conv.compBalanced
    else -> conv.compBestRatio
}

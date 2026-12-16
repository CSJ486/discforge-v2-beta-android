package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.CapacityCalculator
import com.example.model.*
import com.example.ui.theme.LaserSuccess
import com.example.ui.theme.LaserWarning
import com.example.ui.theme.LocalContentBarPadding
import com.example.ui.viewmodel.DiscForgeV2BetaUiState
import kotlin.math.ceil
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscForgeV2BetaScreen(
    uiState: DiscForgeV2BetaUiState,
    onSelectTab: (DiscForgeV2BetaTab) -> Unit,
    onPickDiffImageA: () -> Unit,
    onPickDiffImageB: () -> Unit,
    onToggleDiffDeepHash: (Boolean) -> Unit,
    onRunImageDiff: () -> Unit,
    onExportDiffReport: () -> Unit,
    onPickSplitSource: () -> Unit,
    onSelectSplitPreset: (SplitVolumePreset) -> Unit,
    onUpdateSplitCustomMb: (Int) -> Unit,
    onToggleSplitSfv: (Boolean) -> Unit,
    onStartSplitToFolder: () -> Unit,
    onPickRejoinParts: () -> Unit,
    onClearRejoinParts: () -> Unit,
    onStartRejoinSave: () -> Unit,
    onPickManifestSource: () -> Unit,
    onToggleManifestSha256: (Boolean) -> Unit,
    onGenerateManifest: () -> Unit,
    onSelectManifestFormat: (DiscManifestFormat) -> Unit,
    onExportManifest: () -> Unit,
    onPickPatchSource: () -> Unit = {},
    onUpdatePatchFields: ((IsoHeaderFields) -> IsoHeaderFields) -> Unit = {},
    onSavePatchedIso: () -> Unit = {},
    onPickScanSource: () -> Unit = {},
    onRunSurfaceScan: () -> Unit = {},
    onExportSurfaceReport: () -> Unit = {}
) {
    val barPadding = LocalContentBarPadding.current
    var diffFilterMode by remember { mutableStateOf(0) } // 0 = All, 1 = Differences only, 2 = Identical

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = barPadding.calculateTopPadding() + 14.dp,
            bottom = barPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // DiscForge v2 Beta Hero Header
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("v2_beta_hero_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Science,
                                contentDescription = "DiscForge v2 Beta",
                                modifier = Modifier
                                    .padding(10.dp)
                                    .size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "DiscForge v2",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    color = LaserWarning.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "BETA",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = LaserWarning,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Beta Preview Channel • Experimental offline disc tools",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                    Text(
                        text = "Preview next-generation DiscForge v2 capabilities locally on-device: ISO Diff, Multi-Volume Split & Join, Archival Manifests, ISO 9660/Joliet Header Patcher, and Optical Surface & Redump Hash Scanner.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f)
                    )
                }
            }
        }

        // Scrollable 5-Tab Switcher
        item {
            PrimaryScrollableTabRow(
                selectedTabIndex = DiscForgeV2BetaTab.entries.indexOf(uiState.activeTab),
                edgePadding = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                DiscForgeV2BetaTab.entries.forEach { tab ->
                    Tab(
                        selected = uiState.activeTab == tab,
                        onClick = { onSelectTab(tab) },
                        text = {
                            Text(
                                text = tab.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier.testTag("v2_beta_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        // Busy Progress Banner
        item {
            AnimatedVisibility(visible = uiState.isBusy) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = uiState.stageMessage.ifBlank { "Processing..." },
                            style = MaterialTheme.typography.titleSmall
                        )
                        LinearProgressIndicator(
                            progress = { uiState.progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "${(uiState.progress * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }

        // Status Banner
        uiState.statusMessage?.let { msg ->
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (uiState.isErrorStatus) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (uiState.isErrorStatus) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        when (uiState.activeTab) {
            DiscForgeV2BetaTab.IMAGE_DIFF -> {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Optical Disc Image Compare (ISO Diff)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Compare two ISO, BIN, IMG, NRG, CSO, or CHD images file-by-file to detect modified, added, or missing entries.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = onPickDiffImageA,
                                enabled = !uiState.isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("v2_diff_pick_a")
                            ) {
                                Icon(Icons.Filled.Album, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = uiState.diffImageA?.let {
                                        "Image A: ${it.name} (${CapacityCalculator.formatBytes(it.sizeBytes)})"
                                    } ?: "Select Image A (Baseline Disc)",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = onPickDiffImageB,
                                enabled = !uiState.isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("v2_diff_pick_b")
                            ) {
                                Icon(Icons.Filled.Difference, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = uiState.diffImageB?.let {
                                        "Image B: ${it.name} (${CapacityCalculator.formatBytes(it.sizeBytes)})"
                                    } ?: "Select Image B (Comparison Disc)",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Deep Byte-Hash Verify (CRC-32)", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Streams matching-size files through CRC-32 to catch single-byte edits.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = uiState.diffDeepHashVerify,
                                    onCheckedChange = onToggleDiffDeepHash,
                                    modifier = Modifier.testTag("v2_diff_deep_hash_switch")
                                )
                            }
                            Button(
                                onClick = onRunImageDiff,
                                enabled = !uiState.isBusy && uiState.diffImageA != null && uiState.diffImageB != null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("v2_diff_run_button")
                            ) {
                                Icon(Icons.Filled.CompareArrows, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Compare Disc Images")
                            }
                        }
                    }
                }

                uiState.diffReport?.let { rep ->
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("v2_diff_report_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (rep.isStructurallyIdentical) "Bit-Exact Match" else "Differences Found",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (rep.isStructurallyIdentical) LaserSuccess else LaserWarning
                                    )
                                    Text(
                                        text = "${rep.elapsedMs} ms",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "A: ${rep.imageALabel} (${rep.imageAFilesystem}) • ${CapacityCalculator.formatBytes(rep.imageABytes)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "B: ${rep.imageBLabel} (${rep.imageBFilesystem}) • ${CapacityCalculator.formatBytes(rep.imageBBytes)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    DiffCounterPill("Identical", rep.identicalCount, LaserSuccess)
                                    DiffCounterPill("Modified", rep.modifiedCount, LaserWarning)
                                    DiffCounterPill("Added in B", rep.addedCount, MaterialTheme.colorScheme.primary)
                                    DiffCounterPill("Only in A", rep.removedCount, MaterialTheme.colorScheme.error)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = diffFilterMode == 0,
                                        onClick = { diffFilterMode = 0 },
                                        label = { Text("All (${rep.entries.size})") }
                                    )
                                    FilterChip(
                                        selected = diffFilterMode == 1,
                                        onClick = { diffFilterMode = 1 },
                                        label = { Text("Changed (${rep.modifiedCount + rep.addedCount + rep.removedCount})") }
                                    )
                                    FilterChip(
                                        selected = diffFilterMode == 2,
                                        onClick = { diffFilterMode = 2 },
                                        label = { Text("Identical (${rep.identicalCount})") }
                                    )
                                }
                                OutlinedButton(
                                    onClick = onExportDiffReport,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("v2_diff_export_button")
                                ) {
                                    Icon(Icons.Filled.Download, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Export Diff Report (.txt)")
                                }
                            }
                        }
                    }

                    val filtered = when (diffFilterMode) {
                        1 -> rep.entries.filter { it.status != DiscDiffEntryStatus.IDENTICAL }
                        2 -> rep.entries.filter { it.status == DiscDiffEntryStatus.IDENTICAL }
                        else -> rep.entries
                    }
                    items(filtered.take(250), key = { "${it.status.name}:${it.path}" }) { entry ->
                        val tint = when (entry.status) {
                            DiscDiffEntryStatus.IDENTICAL -> LaserSuccess
                            DiscDiffEntryStatus.MODIFIED -> LaserWarning
                            DiscDiffEntryStatus.ADDED_IN_B -> MaterialTheme.colorScheme.primary
                            DiscDiffEntryStatus.REMOVED_FROM_A -> MaterialTheme.colorScheme.error
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = tint.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = when (entry.status) {
                                            DiscDiffEntryStatus.IDENTICAL -> "="
                                            DiscDiffEntryStatus.MODIFIED -> "~"
                                            DiscDiffEntryStatus.ADDED_IN_B -> "+"
                                            DiscDiffEntryStatus.REMOVED_FROM_A -> "-"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = tint,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.path,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = entry.detail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            DiscForgeV2BetaTab.VOLUME_SPLIT -> {
                // Multi-Volume Splitter Card
                item {
                    var customMbText by remember(uiState.splitCustomMb) {
                        mutableStateOf(uiState.splitCustomMb.toString())
                    }
                    val chunkBytes = if (uiState.splitPreset == SplitVolumePreset.CUSTOM) {
                        uiState.splitCustomMb.coerceIn(1, 4096).toLong() * 1024L * 1024L
                    } else {
                        uiState.splitPreset.chunkSizeBytes
                    }
                    val estParts = uiState.splitSourceFile?.let { src ->
                        if (src.sizeBytes > 0L) ceil(src.sizeBytes.toDouble() / chunkBytes.toDouble()).toInt().coerceAtLeast(1) else 0
                    } ?: 0

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "1. Multi-Volume Image Splitter (.001 / .002)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Split oversized DVD/Blu-ray ISO or BIN images for FAT32 USB drives, optical spanning, or archival transfer with automatic CRC-32 .sfv verification.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = onPickSplitSource,
                                enabled = !uiState.isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("v2_split_pick_source")
                            ) {
                                Icon(Icons.Filled.ContentCut, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = uiState.splitSourceFile?.let {
                                        "${it.name} (${CapacityCalculator.formatBytes(it.sizeBytes)})"
                                    } ?: "Select Disc Image to Split",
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
                                SplitVolumePreset.entries.forEach { preset ->
                                    FilterChip(
                                        selected = uiState.splitPreset == preset,
                                        onClick = { onSelectSplitPreset(preset) },
                                        label = { Text(preset.label) },
                                        modifier = Modifier.testTag("v2_split_preset_${preset.name.lowercase()}")
                                    )
                                }
                            }

                            AnimatedVisibility(visible = uiState.splitPreset == SplitVolumePreset.CUSTOM) {
                                OutlinedTextField(
                                    value = customMbText,
                                    onValueChange = { raw ->
                                        val digits = raw.filter { it.isDigit() }.take(4)
                                        customMbText = digits
                                        digits.toIntOrNull()?.let { mb ->
                                            if (mb >= 1) onUpdateSplitCustomMb(mb)
                                        }
                                    },
                                    label = { Text("Custom Volume Size (1 – 4096 MB)") },
                                    suffix = { Text("MB") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Generate .sfv Verification File", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Writes CRC-32 per part and source SHA-256 alongside volumes.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = uiState.splitWriteSfv,
                                    onCheckedChange = onToggleSplitSfv
                                )
                            }

                            if (estParts > 0) {
                                Text(
                                    text = "Estimated output: $estParts volume part${if (estParts == 1) "" else "s"} (${CapacityCalculator.formatBytes(chunkBytes)} max each)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Button(
                                onClick = onStartSplitToFolder,
                                enabled = !uiState.isBusy && uiState.splitSourceFile != null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("v2_split_start_button")
                            ) {
                                Icon(Icons.Filled.FolderCopy, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Choose Output Folder & Split")
                            }

                            uiState.splitReport?.let { rep ->
                                Surface(
                                    color = LaserSuccess.copy(alpha = 0.14f),
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "Split Complete • ${rep.parts.size} volumes (${rep.elapsedMs} ms)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = LaserSuccess
                                        )
                                        Text(
                                            text = "Source SHA-256: ${rep.sourceSha256}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = FontFamily.Monospace
                                        )
                                        rep.manifestFilename?.let { mf ->
                                            Text(
                                                text = "Manifest written: $mf",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Multi-Volume Rejoiner Card
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "2. Multi-Volume Rejoiner",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (uiState.rejoinParts.isNotEmpty()) {
                                    TextButton(onClick = onClearRejoinParts) {
                                        Text("Clear")
                                    }
                                }
                            }
                            Text(
                                text = "Select split volume parts (.001, .002, .003...) to automatically sort and stream back into one verified disc image.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = onPickRejoinParts,
                                enabled = !uiState.isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("v2_rejoin_pick_parts")
                            ) {
                                Icon(Icons.Filled.CallMerge, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (uiState.rejoinParts.isEmpty()) "Select Split Parts (.001, .002...)"
                                    else "${uiState.rejoinParts.size} Parts Selected (${CapacityCalculator.formatBytes(uiState.rejoinParts.sumOf { it.sizeBytes })})"
                                )
                            }

                            if (uiState.rejoinParts.isNotEmpty()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        uiState.rejoinParts.take(8).forEachIndexed { idx, part ->
                                            Text(
                                                text = "${idx + 1}. ${part.name} (${CapacityCalculator.formatBytes(part.sizeBytes)})",
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (uiState.rejoinParts.size > 8) {
                                            Text(
                                                text = "+ ${uiState.rejoinParts.size - 8} more parts...",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = onStartRejoinSave,
                                enabled = !uiState.isBusy && uiState.rejoinParts.isNotEmpty(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("v2_rejoin_start_button")
                            ) {
                                Icon(Icons.Filled.SaveAlt, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Rejoin & Save Disc Image")
                            }

                            uiState.rejoinReport?.let { rep ->
                                Surface(
                                    color = LaserSuccess.copy(alpha = 0.14f),
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "Rejoined ${rep.partCount} parts -> ${rep.outputFilename}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = LaserSuccess
                                        )
                                        Text(
                                            text = "Total: ${CapacityCalculator.formatBytes(rep.totalBytes)} • ${rep.elapsedMs} ms",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            text = "SHA-256: ${rep.sha256Hex}",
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

            DiscForgeV2BetaTab.MANIFEST -> {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Archival Disc Manifest Generator",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Scan every file inside an optical disc image and generate archival SFV, SHA-256, JSON, or CSV verification catalogs with LBA offsets.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = onPickManifestSource,
                                enabled = !uiState.isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("v2_manifest_pick_source")
                            ) {
                                Icon(Icons.Filled.Inventory2, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = uiState.manifestSourceFile?.let {
                                        "${it.name} (${CapacityCalculator.formatBytes(it.sizeBytes)})"
                                    } ?: "Select Disc Image (.iso, .bin, .nrg, .cso, .chd)",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Compute Per-File SHA-256", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Computes both CRC-32 and SHA-256 in a single streaming pass.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = uiState.manifestComputeSha256,
                                    onCheckedChange = onToggleManifestSha256
                                )
                            }

                            Button(
                                onClick = onGenerateManifest,
                                enabled = !uiState.isBusy && uiState.manifestSourceFile != null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("v2_manifest_generate_button")
                            ) {
                                Icon(Icons.Filled.FactCheck, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Scan & Build Disc Manifest")
                            }
                        }
                    }
                }

                uiState.manifestReport?.let { rep ->
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("v2_manifest_report_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "${rep.volumeLabel} • ${rep.fileCount} files (${rep.filesystemSummary})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    DiscManifestFormat.entries.forEach { fmt ->
                                        FilterChip(
                                            selected = uiState.manifestFormat == fmt,
                                            onClick = { onSelectManifestFormat(fmt) },
                                            label = { Text(fmt.label) },
                                            modifier = Modifier.testTag("v2_manifest_fmt_${fmt.name.lowercase()}")
                                        )
                                    }
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = uiState.manifestPreviewText.ifBlank { "(empty)" },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                                Button(
                                    onClick = onExportManifest,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("v2_manifest_export_button")
                                ) {
                                    Icon(Icons.Filled.Download, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Export ${uiState.manifestFormat.label} (.${uiState.manifestFormat.extension})")
                                }
                            }
                        }
                    }
                }
            }

            DiscForgeV2BetaTab.HEADER_PATCHER -> {
                headerPatcherTabItems(
                    uiState = uiState,
                    onPickPatchSource = onPickPatchSource,
                    onUpdatePatchFields = onUpdatePatchFields,
                    onSavePatchedIso = onSavePatchedIso
                )
            }

            DiscForgeV2BetaTab.SURFACE_SCAN -> {
                surfaceScanTabItems(
                    uiState = uiState,
                    onPickScanSource = onPickScanSource,
                    onRunSurfaceScan = onRunSurfaceScan,
                    onExportSurfaceReport = onExportSurfaceReport
                )
            }
        }
    }
}

@Composable
private fun DiffCounterPill(label: String, count: Int, color: androidx.compose.ui.graphics.Color) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text = "$label: $count",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

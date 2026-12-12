package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.CapacityCalculator
import com.example.engine.DiscUtilsAnalysis
import com.example.engine.DiscUtilsEngine
import com.example.ui.theme.LocalContentBarPadding

@Composable
fun DiscUtilsScreen(
    analysis: DiscUtilsAnalysis?,
    activeSectorLba: Long,
    activeSectorHex: String,
    statusMessage: String?,
    onOpenImageForDiscUtils: () -> Unit,
    onReadSectorLba: (Long) -> Unit,
    onExtractBootSector512: () -> Unit,
    onConvertImgToFixedVhd: () -> Unit,
    onConvertVhdToRawImg: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    var lbaInput by remember(activeSectorLba) { mutableStateOf(activeSectorLba.toString()) }
    var calcLbaInput by remember { mutableStateOf("16") }
    var calcSectorSize by remember { mutableIntStateOf(2048) }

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
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("DiscUtils Low-Level Toolkit", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Inspired by github.com/DiscUtils/DiscUtils • Sector hex viewer, MBR/FAT/ISO/UDF/VHD analyzer & tools",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = { runCatching { uriHandler.openUri("https://github.com/DiscUtils/DiscUtils") } },
                modifier = Modifier.testTag("discutils_github_link_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open DiscUtils GitHub")
            }
        }

        statusMessage?.let { msg ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Text(msg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
            }
        }

        // Open Disc / Virtual Disk for Low-Level Analysis
        Button(
            onClick = onOpenImageForDiscUtils,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("discutils_open_image_button")
        ) {
            Icon(Icons.Filled.Search, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(analysis?.filename ?: "Open Image (.iso / .bin / .img / .ima / .vhd)")
        }

        if (analysis != null) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(analysis.detectedContainer, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${analysis.geometrySummary} • Total ${CapacityCalculator.formatBytes(analysis.totalBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    HorizontalDivider()
                    analysis.partitionOrVolumeLines.forEach { line ->
                        Text("• $line", style = MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onExtractBootSector512,
                            modifier = Modifier.testTag("discutils_extract_sector0_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Extract Sector 0 (512B)")
                        }
                        if (!analysis.isVhdFixed) {
                            OutlinedButton(
                                onClick = onConvertImgToFixedVhd,
                                modifier = Modifier.testTag("discutils_wrap_vhd_button")
                            ) {
                                Text("Wrap IMG -> Fixed .VHD")
                            }
                        } else {
                            OutlinedButton(
                                onClick = onConvertVhdToRawImg,
                                modifier = Modifier.testTag("discutils_unwrap_vhd_button")
                            ) {
                                Text("Extract Fixed .VHD -> .IMG")
                            }
                        }
                    }
                }
            }

            // Sector Hex Inspector
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Sector Hex & ASCII Inspector", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(0L to "LBA 0 (MBR/BPB)", 16L to "LBA 16 (PVD)", 17L to "LBA 17 (El Torito)", 256L to "LBA 256 (UDF AVDP)").forEach { (lba, label) ->
                            FilterChip(
                                selected = activeSectorLba == lba,
                                onClick = { onReadSectorLba(lba) },
                                label = { Text(label) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedIconButton(
                            onClick = { onReadSectorLba((activeSectorLba - 1L).coerceAtLeast(0L)) },
                            enabled = activeSectorLba > 0L,
                            modifier = Modifier.size(48.dp).testTag("discutils_prev_lba_button")
                        ) {
                            Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous sector")
                        }
                        OutlinedTextField(
                            value = lbaInput,
                            onValueChange = { lbaInput = it.filter(Char::isDigit).take(10) },
                            label = { Text("Custom LBA") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("discutils_lba_input")
                        )
                        OutlinedIconButton(
                            onClick = { onReadSectorLba(activeSectorLba + 1L) },
                            modifier = Modifier.size(48.dp).testTag("discutils_next_lba_button")
                        ) {
                            Icon(Icons.Filled.ChevronRight, contentDescription = "Next sector")
                        }
                        FilledTonalButton(
                            onClick = { onReadSectorLba((lbaInput.toLongOrNull() ?: 0L).coerceAtLeast(0L)) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Read")
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = activeSectorHex.ifBlank { analysis.lba0HexDump },
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(10.dp)
                        )
                    }
                }
            }
        }

        // Offline LBA <-> MSF <-> Byte Offset <-> CHS Calculator
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("LBA / MSF / Byte / CHS Calculator", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = calcLbaInput,
                        onValueChange = { calcLbaInput = it.filter(Char::isDigit).take(10) },
                        label = { Text("LBA Sector") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("discutils_calc_lba_input")
                    )
                    listOf(512, 2048, 2352).forEach { sz ->
                        FilterChip(
                            selected = calcSectorSize == sz,
                            onClick = { calcSectorSize = sz },
                            label = { Text("${sz}B") }
                        )
                    }
                }
                val calcText = remember(calcLbaInput, calcSectorSize) {
                    DiscUtilsEngine.calculateDiscAddresses(
                        lba = calcLbaInput.toLongOrNull() ?: 0L,
                        sectorSize = calcSectorSize,
                        heads = 2,
                        spt = 18
                    )
                }
                Text(
                    text = calcText,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                )
            }
        }
    }
}

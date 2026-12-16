package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.CapacityCalculator
import com.example.model.IsoHeaderFields
import com.example.ui.theme.LaserSuccess
import com.example.ui.theme.LaserWarning
import com.example.ui.viewmodel.DiscForgeV2BetaUiState

fun LazyListScope.headerPatcherTabItems(
    uiState: DiscForgeV2BetaUiState,
    onPickPatchSource: () -> Unit,
    onUpdatePatchFields: ((IsoHeaderFields) -> IsoHeaderFields) -> Unit,
    onSavePatchedIso: () -> Unit
) {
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
                    text = "ISO 9660 / Joliet Volume Header Patcher",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Edit Volume Label, System ID, Publisher, and Application metadata directly inside an ISO image's Primary & Joliet Volume Descriptors without re-authoring any data sectors.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onPickPatchSource,
                    enabled = !uiState.isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("v2_patch_pick_source")
                ) {
                    Icon(Icons.Filled.Album, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = uiState.patchSourceFile?.let {
                            "${it.name} (${CapacityCalculator.formatBytes(it.sizeBytes)})"
                        } ?: "Select .ISO Image to Patch",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                uiState.patchFields?.let { fields ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "PVD LBA ${fields.pvdSectorIndex}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        if (fields.hasJolietDescriptor) {
                            Surface(
                                color = LaserSuccess.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "Joliet SVD LBA ${fields.jolietSvdSectorIndex} (Auto-Synced)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LaserSuccess,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = fields.volumeLabel,
                        onValueChange = { v ->
                            onUpdatePatchFields { it.copy(volumeLabel = v.take(32)) }
                        },
                        label = { Text("Volume Label (max 32 chars / 16 Joliet)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("v2_patch_volume_label_input")
                    )

                    OutlinedTextField(
                        value = fields.systemId,
                        onValueChange = { v ->
                            onUpdatePatchFields { it.copy(systemId = v.take(32)) }
                        },
                        label = { Text("System Identifier (max 32 chars)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("v2_patch_system_id_input")
                    )

                    OutlinedTextField(
                        value = fields.volumeSetId,
                        onValueChange = { v ->
                            onUpdatePatchFields { it.copy(volumeSetId = v.take(128)) }
                        },
                        label = { Text("Volume Set Identifier (max 128 chars)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("v2_patch_volume_set_input")
                    )

                    OutlinedTextField(
                        value = fields.publisherId,
                        onValueChange = { v ->
                            onUpdatePatchFields { it.copy(publisherId = v.take(128)) }
                        },
                        label = { Text("Publisher Identifier (max 128 chars)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("v2_patch_publisher_input")
                    )

                    OutlinedTextField(
                        value = fields.dataPreparerId,
                        onValueChange = { v ->
                            onUpdatePatchFields { it.copy(dataPreparerId = v.take(128)) }
                        },
                        label = { Text("Data Preparer Identifier (max 128 chars)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("v2_patch_preparer_input")
                    )

                    OutlinedTextField(
                        value = fields.applicationId,
                        onValueChange = { v ->
                            onUpdatePatchFields { it.copy(applicationId = v.take(128)) }
                        },
                        label = { Text("Application Identifier (max 128 chars)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("v2_patch_application_input")
                    )

                    Button(
                        onClick = onSavePatchedIso,
                        enabled = !uiState.isBusy && fields.volumeLabel.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("v2_patch_save_button")
                    ) {
                        Icon(Icons.Filled.SaveAs, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Save Patched .ISO Copy")
                    }
                }
            }
        }
    }

    uiState.patchReport?.let { rep ->
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("v2_patch_report_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = LaserSuccess)
                        Text(
                            text = "Patched ISO Saved (${rep.elapsedMs} ms)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "${rep.outputFilename} • ${CapacityCalculator.formatBytes(rep.totalBytes)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = buildString {
                            append("New Volume Label: ${rep.newVolumeLabel} • Patched PVD LBA ${rep.patchedPvdSector}")
                            rep.patchedJolietSector?.let { append(" + Joliet LBA $it") }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "SHA-256: ${rep.outputSha256Hex}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

fun LazyListScope.surfaceScanTabItems(
    uiState: DiscForgeV2BetaUiState,
    onPickScanSource: () -> Unit,
    onRunSurfaceScan: () -> Unit,
    onExportSurfaceReport: () -> Unit
) {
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
                    text = "Optical Surface Integrity & Redump Hash Scanner",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Stream-scan every sector of an optical disc image (.iso, .bin, .img, .nrg, .cso, .chd) to compute archival CRC-32, MD5, SHA-1, SHA-256 hashes and map active vs zero-padded sectors.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onPickScanSource,
                    enabled = !uiState.isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("v2_scan_pick_source")
                ) {
                    Icon(Icons.Filled.Radar, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = uiState.scanSourceFile?.let {
                            "${it.name} (${CapacityCalculator.formatBytes(it.sizeBytes)})"
                        } ?: "Select Disc Image to Scan",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = onRunSurfaceScan,
                    enabled = !uiState.isBusy && uiState.scanSourceFile != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("v2_scan_run_button")
                ) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Run Full Surface & Hash Scan")
                }
            }
        }
    }

    uiState.scanReport?.let { rep ->
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("v2_scan_report_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = rep.sourceFilename,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${rep.detectedFormatNote} • ${rep.detectedSectorSize} B/sector • ${rep.elapsedMs} ms",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ScanMetricTile(
                            label = "Total Sectors",
                            value = rep.totalSectors.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        ScanMetricTile(
                            label = "Data Sectors",
                            value = rep.dataSectors.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        ScanMetricTile(
                            label = "Zero Padding",
                            value = rep.zeroSectors.toString(),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Visual Radial Sector Density Heatbar
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Radial Sector Density Map (Inner LBA 0 -> Outer Edge)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        SectorDensityHeatbar(
                            buckets = rep.densityBuckets,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(34.dp)
                        )
                        val dataPct = if (rep.totalSectors > 0L) {
                            (rep.dataSectors * 100L) / rep.totalSectors
                        } else 0L
                        Text(
                            text = "Active Data Density: $dataPct% • Trailing Zero Padding: ${rep.trailingZeroSectors} sectors (${CapacityCalculator.formatBytes(rep.trailingZeroBytes)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (rep.trailingZeroSectors > 0L) LaserWarning else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    HorizontalDivider()

                    // Archival Checksums Block
                    Text(
                        text = "Archival Checksums (Redump / TOSEC)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "CRC-32 : ${rep.crc32Hex}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "MD5    : ${rep.md5Hex}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "SHA-1  : ${rep.sha1Hex}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "SHA-256: ${rep.sha256Hex}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    Button(
                        onClick = onExportSurfaceReport,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("v2_scan_export_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Export Surface & Hash Report (.txt)")
                    }
                }
            }
        }
    }
}

@Composable
private fun ScanMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
private fun SectorDensityHeatbar(
    buckets: List<Float>,
    modifier: Modifier = Modifier
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val emptyColor = MaterialTheme.colorScheme.surfaceContainerHighest
    Canvas(modifier = modifier) {
        val count = buckets.size.coerceAtLeast(1)
        val gap = 2.dp.toPx()
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1f)
        val corner = CornerRadius(3.dp.toPx(), 3.dp.toPx())
        buckets.forEachIndexed { idx, ratio ->
            val x = idx * (barWidth + gap)
            drawRoundRect(
                color = emptyColor,
                topLeft = Offset(x, 0f),
                size = Size(barWidth, size.height),
                cornerRadius = corner
            )
            val clamped = ratio.coerceIn(0f, 1f)
            if (clamped > 0f) {
                val fillH = (size.height * clamped).coerceAtLeast(size.height * 0.14f)
                drawRoundRect(
                    color = activeColor.copy(alpha = 0.35f + 0.65f * clamped),
                    topLeft = Offset(x, size.height - fillH),
                    size = Size(barWidth, fillH),
                    cornerRadius = corner
                )
            }
        }
    }
}

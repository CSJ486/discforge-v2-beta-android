package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.CapacityCalculator
import com.example.i18n.LocalAppStrings
import com.example.model.ImageInspectionResult
import com.example.model.OpticalDiscType
import com.example.ui.theme.LaserError
import com.example.ui.theme.LaserSuccess
import com.example.ui.theme.LaserWarning

/**
 * Reusable 'Disc Details' dashboard card displaying optical metadata for a loaded disc image:
 * disc type (CD-R/RW, Audio CD, DVD, Blu-ray), total capacity, used size, remaining free space,
 * and key volume/integrity metrics.
 */
@Composable
fun DiscDetailsDashboardCard(
    inspected: ImageInspectionResult?,
    modifier: Modifier = Modifier,
    onOpenDiscClick: (() -> Unit)? = null,
    onOpenExplorerClick: (() -> Unit)? = null,
    onOpenFullDetailsClick: (() -> Unit)? = null,
    onOpenChecksumDialog: (() -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    if (inspected == null) {
        Card(
            modifier = modifier
                .fillMaxWidth()
                .testTag("disc_details_empty_card"),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                contentColor = MaterialTheme.colorScheme.onSurface
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Album,
                            contentDescription = strings.sectionDiscDetails,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(10.dp).size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.sectionDiscDetails,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = strings.discDetailsEmptyHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (onOpenDiscClick != null || onOpenChecksumDialog != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onOpenDiscClick != null) {
                            FilledTonalButton(
                                onClick = onOpenDiscClick,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("disc_details_open_button")
                            ) {
                                Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.loadOpticalDisc, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (onOpenChecksumDialog != null) {
                            OutlinedButton(
                                onClick = onOpenChecksumDialog,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("disc_details_checksum_button")
                            ) {
                                Icon(Icons.Filled.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("MD5 / SHA-256", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
        return
    }

    var mediaOverride by remember(inspected.uriString, inspected.filename) {
        mutableStateOf<OpticalDiscType?>(null)
    }
    val details = remember(inspected, mediaOverride) {
        CapacityCalculator.calculateLoadedDiscDetails(inspected, mediaOverride)
    }

    val integrityColor = if (inspected.integrity.isValid) LaserSuccess else LaserWarning

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("disc_details_dashboard"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header with optical disc badge & volume title
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = if (inspected.isAudioCd) Icons.Filled.LibraryMusic else Icons.Filled.Album,
                            contentDescription = details.discTypeDisplay,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(10.dp).size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = inspected.volumeLabel.ifBlank { inspected.filename },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("disc_details_volume_label")
                        )
                        Text(
                            text = "${inspected.filename} • ${details.filesystemSummary}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    color = integrityColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (inspected.integrity.isValid) Icons.Filled.Verified else Icons.Filled.Warning,
                            contentDescription = inspected.integrity.summary,
                            tint = integrityColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = details.discType.shortCode,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = integrityColor,
                            modifier = Modifier.testTag("disc_details_type_badge")
                        )
                    }
                }
            }

            // Target Optical Medium Selector (Auto / CD-R/RW / DVD / Blu-ray)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = mediaOverride == null,
                    onClick = { mediaOverride = null },
                    label = { Text(strings.autoDetect) },
                    modifier = Modifier.testTag("disc_details_media_auto")
                )
                listOf(
                    OpticalDiscType.CD_R,
                    OpticalDiscType.DVD,
                    OpticalDiscType.DVD_DL,
                    OpticalDiscType.HD_DVD,
                    OpticalDiscType.BLURAY
                ).forEach { discOpt ->
                    FilterChip(
                        selected = mediaOverride == discOpt,
                        onClick = { mediaOverride = discOpt },
                        label = { Text(discOpt.shortCode) },
                        modifier = Modifier.testTag("disc_details_media_${discOpt.name.lowercase()}")
                    )
                }
            }

            // Visual Capacity & Remaining Free Space Meter
            DiscUsageIndicator(
                usedFileBytes = details.usedSpaceBytes,
                totalCapacityBytes = details.standardCapacityBytes,
                targetCapacityLabel = details.discTypeDisplay,
                targetCategory = details.discType.shortCode,
                fileCount = inspected.fileCount,
                folderCount = inspected.directoryCount,
                sectorSummary = "${inspected.sectorCount} / ${details.totalSectorsCapacity} sectors (${inspected.sectorSize} B)",
                exceedsCapacity = details.exceedsStandardCapacity
            )

            // Structured Metadata Tiles (Disc Type, Capacity, Remaining Free Space, Image Format)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DiscDetailMetricTile(
                    label = strings.discType,
                    value = details.discTypeDisplay,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("disc_details_disc_type")
                )
                DiscDetailMetricTile(
                    label = strings.discCapacity,
                    value = CapacityCalculator.formatBytes(details.standardCapacityBytes),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("disc_details_capacity")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DiscDetailMetricTile(
                    label = strings.remainingFreeSpace,
                    value = if (details.exceedsStandardCapacity) {
                        "0 B (${details.discType.shortCode})"
                    } else {
                        CapacityCalculator.formatBytes(details.remainingFreeBytes)
                    },
                    valueColor = if (details.exceedsStandardCapacity) LaserError else LaserSuccess,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("disc_details_free_space")
                )
                DiscDetailMetricTile(
                    label = strings.imageFormat,
                    value = details.imageFormat,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("disc_details_format")
                )
            }

            // Optional Boot / Copy Protection Badges
            if (inspected.isBootable || inspected.hasCopyProtection || details.isFullCapacityDump) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (inspected.isBootable) {
                        AssistChip(
                            onClick = { onOpenFullDetailsClick?.invoke() },
                            leadingIcon = {
                                Icon(Icons.Filled.SettingsBackupRestore, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Bootable (El Torito)") }
                        )
                    }
                    if (inspected.hasCopyProtection) {
                        AssistChip(
                            onClick = { onOpenFullDetailsClick?.invoke() },
                            leadingIcon = {
                                Icon(Icons.Filled.Security, contentDescription = null, tint = LaserWarning, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(inspected.copyProtectionScheme ?: "Copy Protected") }
                        )
                    }
                    if (details.isFullCapacityDump) {
                        AssistChip(
                            onClick = { onOpenFullDetailsClick?.invoke() },
                            label = { Text("Padded Full-Sector Image") }
                        )
                    }
                }
            }

            if (onOpenExplorerClick != null || onOpenFullDetailsClick != null || onOpenChecksumDialog != null || onOpenDiscClick != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onOpenExplorerClick != null) {
                        Button(
                            onClick = onOpenExplorerClick,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("disc_details_explorer_button")
                        ) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.browseFiles)
                        }
                    }
                    if (onOpenChecksumDialog != null) {
                        FilledTonalButton(
                            onClick = onOpenChecksumDialog,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("disc_details_checksum_button")
                        ) {
                            Icon(Icons.Filled.Fingerprint, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("MD5 / SHA-256")
                        }
                    }
                    if (onOpenFullDetailsClick != null) {
                        FilledTonalButton(
                            onClick = onOpenFullDetailsClick,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("disc_details_full_button")
                        ) {
                            Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.fullDiscDetails)
                        }
                    }
                    if (onOpenDiscClick != null) {
                        OutlinedButton(
                            onClick = onOpenDiscClick,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("disc_details_switch_button")
                        ) {
                            Text(strings.openAnother)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscDetailMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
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
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = valueColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

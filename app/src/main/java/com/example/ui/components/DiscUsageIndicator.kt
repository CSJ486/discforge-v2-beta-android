package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.CapacityCalculator
import com.example.i18n.LocalAppStrings
import com.example.model.DiscCapacityConfig
import com.example.model.DiscCapacityStats
import com.example.ui.theme.LaserError
import com.example.ui.theme.LaserSuccess
import com.example.ui.theme.LaserWarning

/**
 * Reusable Compose indicator tracking total file sizes against target disc capacity
 * (CD, DVD, Blu-ray, or Custom), animating the fill progress bar and displaying remaining space.
 */
@Composable
fun DiscUsageIndicator(
    usedFileBytes: Long,
    totalCapacityBytes: Long,
    targetCapacityLabel: String,
    targetCategory: String,
    modifier: Modifier = Modifier,
    metadataOverheadBytes: Long = 0L,
    estimatedImageBytes: Long? = null,
    fileCount: Int = 0,
    folderCount: Int = 0,
    sectorSummary: String? = null,
    exceedsCapacity: Boolean = (usedFileBytes + metadataOverheadBytes) > totalCapacityBytes,
    onChangeCapacityClick: (() -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val safeTotal = totalCapacityBytes.coerceAtLeast(1L)
    val effectiveUsed = (usedFileBytes.coerceAtLeast(0L) + metadataOverheadBytes.coerceAtLeast(0L))
    val rawPercent = ((effectiveUsed.toDouble() / safeTotal.toDouble()) * 100.0).toFloat()
    val clampedFraction by animateFloatAsState(
        targetValue = (rawPercent / 100f).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "disc_usage_fraction"
    )
    val isOverCapacity = exceedsCapacity || effectiveUsed > totalCapacityBytes
    val remainingBytes = (totalCapacityBytes - effectiveUsed).coerceAtLeast(0L)
    val overageBytes = (effectiveUsed - totalCapacityBytes).coerceAtLeast(0L)

    val statusColor = when {
        isOverCapacity -> LaserError
        rawPercent >= 85f -> LaserWarning
        else -> MaterialTheme.colorScheme.primary
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("disc_usage_indicator"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                        imageVector = Icons.Filled.Album,
                        contentDescription = "Target optical disc capacity",
                        tint = statusColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = targetCapacityLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${strings.targetMedia}: $targetCategory • ${CapacityCalculator.formatBytes(totalCapacityBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = statusColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (targetCategory == "BD") "Blu-ray" else targetCategory.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = statusColor,
                            modifier = Modifier
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                                .testTag("disc_usage_target_badge")
                        )
                    }
                    Text(
                        text = if (isOverCapacity && rawPercent > 100f) {
                            "${"%.1f".format(rawPercent)}%"
                        } else {
                            "${"%.1f".format(rawPercent.coerceIn(0f, 100f))}%"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.testTag("disc_usage_percent_text")
                    )
                }
            }

            LinearProgressIndicator(
                progress = { clampedFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .testTag("disc_usage_progress_bar"),
                color = statusColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                UsageMetricColumn(
                    title = strings.filesAdded,
                    value = CapacityCalculator.formatBytes(usedFileBytes),
                    modifier = Modifier.testTag("disc_usage_used_text")
                )
                if (metadataOverheadBytes > 0L) {
                    UsageMetricColumn(
                        title = strings.fsOverhead,
                        value = CapacityCalculator.formatBytes(metadataOverheadBytes)
                    )
                }
                UsageMetricColumn(
                    title = if (isOverCapacity) strings.overLimit else strings.remaining,
                    value = if (isOverCapacity) {
                        "-${CapacityCalculator.formatBytes(overageBytes)}"
                    } else {
                        CapacityCalculator.formatBytes(remainingBytes)
                    },
                    valueColor = if (isOverCapacity) LaserError else LaserSuccess,
                    modifier = Modifier.testTag("disc_usage_remaining_text")
                )
                UsageMetricColumn(
                    title = if (estimatedImageBytes != null) strings.estImage else strings.capacity,
                    value = CapacityCalculator.formatBytes(estimatedImageBytes ?: totalCapacityBytes),
                    modifier = Modifier.testTag("disc_usage_capacity_text")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val infoText = buildList {
                    if (fileCount > 0 || folderCount > 0) {
                        add("$fileCount ${strings.author.filesUnit} • $folderCount ${strings.author.foldersUnit}")
                    }
                    if (!sectorSummary.isNullOrBlank()) {
                        add(sectorSummary)
                    }
                }.joinToString(" • ")

                if (infoText.isNotBlank()) {
                    Text(
                        text = infoText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }

                if (onChangeCapacityClick != null) {
                    TextButton(
                        onClick = onChangeCapacityClick,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("disc_usage_adjust_target_button")
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.targetDisc)
                    }
                }
            }

            AnimatedVisibility(visible = isOverCapacity) {
                Surface(
                    color = LaserError.copy(alpha = 0.12f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${strings.author.overCapacityWarningPrefix} $targetCategory ${strings.author.overCapacityWarningMid} ${CapacityCalculator.formatBytes(overageBytes)}. ${strings.author.overCapacityWarningSuffix}",
                        style = MaterialTheme.typography.bodySmall,
                        color = LaserError,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

/**
 * Convenience overload bound directly to DiscForge authoring capacity stats & config.
 */
@Composable
fun DiscUsageIndicator(
    stats: DiscCapacityStats,
    capacityConfig: DiscCapacityConfig,
    modifier: Modifier = Modifier,
    onChangeCapacityClick: (() -> Unit)? = null
) {
    DiscUsageIndicator(
        usedFileBytes = stats.usedDataBytes,
        totalCapacityBytes = stats.totalCapacityBytes,
        targetCapacityLabel = capacityConfig.mediaPreset.displayName,
        targetCategory = capacityConfig.mediaPreset.category,
        metadataOverheadBytes = stats.metadataOverheadBytes,
        estimatedImageBytes = stats.estimatedImageBytes,
        fileCount = stats.fileCount,
        folderCount = stats.folderCount,
        sectorSummary = "${stats.totalSectorsRequired} / ${stats.discTotalSectors} ${LocalAppStrings.current.author.sectorsUnit} (${capacityConfig.sectorMode.userDataBytes} B)",
        exceedsCapacity = stats.exceedsCapacity,
        modifier = modifier,
        onChangeCapacityClick = onChangeCapacityClick
    )
}

@Composable
private fun UsageMetricColumn(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Column(modifier = modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = valueColor
        )
    }
}

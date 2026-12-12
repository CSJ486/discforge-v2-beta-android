package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.engine.CapacityCalculator
import com.example.model.DiscCapacityConfig
import com.example.model.DiscCapacityStats
import com.example.model.ImageCreationProgress
import com.example.ui.theme.ApplyWindowBackdropBlur
import com.example.ui.theme.LaserError
import com.example.ui.theme.LaserSuccess
import com.example.ui.theme.LaserWarning
import com.example.ui.theme.LocalBackdropCapture
import com.example.ui.theme.TranslucentBlurFullscreenOverlay

@Composable
fun DiscCapacityMeterCard(
    stats: DiscCapacityStats,
    capacityConfig: DiscCapacityConfig,
    modifier: Modifier = Modifier,
    onChangeCapacityClick: (() -> Unit)? = null
) {
    DiscUsageIndicator(
        stats = stats,
        capacityConfig = capacityConfig,
        modifier = modifier,
        onChangeCapacityClick = onChangeCapacityClick
    )
}

@Composable
fun ImageBuildProgressDialog(
    progress: ImageCreationProgress,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    onMinimize: (() -> Unit)? = null
) {
    val isFinished = progress.isCompleted || progress.isCancelled || progress.errorMessage != null
    val hasCapture = LocalBackdropCapture.current != null
    val isDark = isSystemInDarkTheme()

    val cardContent: @Composable () -> Unit = {
        Card(
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            modifier = Modifier.widthIn(max = 520.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(
                        imageVector = when {
                            progress.errorMessage != null -> Icons.Filled.Error
                            progress.isCompleted -> Icons.Filled.CheckCircle
                            progress.isCancelled -> Icons.Filled.Cancel
                            else -> Icons.Filled.DiscFull
                        },
                        contentDescription = "Build status",
                        tint = when {
                            progress.errorMessage != null -> LaserError
                            progress.isCompleted -> LaserSuccess
                            progress.isCancelled -> LaserWarning
                            else -> MaterialTheme.colorScheme.primary
                        }
                    )
                    Text(
                        text = when {
                            progress.errorMessage != null -> "Image Build Failed"
                            progress.isCompleted -> "Image Created"
                            progress.isCancelled -> "Build Cancelled"
                            else -> "Mastering Optical Image"
                        },
                        style = MaterialTheme.typography.titleLarge
                    )
                }

                Text(
                    text = progress.errorMessage ?: progress.currentOperation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (progress.errorMessage != null) LaserError else MaterialTheme.colorScheme.onSurface
                )

                if (!isFinished || progress.isCompleted) {
                    LinearProgressIndicator(
                        progress = { if (progress.isCompleted) 1f else progress.percentage },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${(progress.percentage * 100f).toInt()}%",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = "${CapacityCalculator.formatBytes(progress.bytesWritten)} / ${CapacityCalculator.formatBytes(progress.totalBytes)}",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    Text(
                        text = "Sectors: ${progress.sectorsWritten} / ${progress.totalSectors}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (progress.currentFilename.isNotBlank()) {
                        Text(
                            text = "Item: ${progress.currentFilename}",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!isFinished) {
                        Text(
                            text = "Runs in background — you can hide this dialog or open other apps and receive a default sound notification when completed.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    if (!isFinished) {
                        if (onMinimize != null) {
                            TextButton(
                                onClick = onMinimize,
                                modifier = Modifier.testTag("minimize_build_dialog_button")
                            ) {
                                Text("Run in Background")
                            }
                        }
                        OutlinedButton(
                            onClick = onCancel,
                            modifier = Modifier.testTag("cancel_build_button")
                        ) {
                            Text("Cancel")
                        }
                    } else {
                        Button(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_build_dialog_button")
                        ) {
                            Text("Done")
                        }
                    }
                }
            }
        }
    }

    if (hasCapture) {
        TranslucentBlurFullscreenOverlay(
            visible = true,
            isDarkTheme = isDark,
            onDismiss = { if (isFinished) onDismiss() },
            dismissOnBackdropClick = false
        ) {
            cardContent()
        }
    } else {
        Dialog(
            onDismissRequest = { if (isFinished) onDismiss() },
            properties = DialogProperties(
                dismissOnBackPress = isFinished,
                dismissOnClickOutside = false
            )
        ) {
            ApplyWindowBackdropBlur()
            cardContent()
        }
    }
}

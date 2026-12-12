package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.engine.CapacityCalculator
import com.example.model.ImageChecksumResult
import com.example.model.ImageInspectionResult
import com.example.ui.theme.ApplyWindowBackdropBlur
import com.example.ui.theme.LaserError
import com.example.ui.theme.LaserSuccess

@Composable
fun ChecksumCalculatorDialog(
    inspectedImage: ImageInspectionResult?,
    lastGeneratedImageName: String?,
    targetFilename: String?,
    checksumResult: ImageChecksumResult?,
    isComputing: Boolean,
    errorMessage: String?,
    onCalculateOpenedImage: () -> Unit,
    onCalculateLastGeneratedImage: () -> Unit,
    onPickIsoOrUdfFile: () -> Unit,
    onDismiss: () -> Unit
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var expectedHashInput by remember { mutableStateOf("") }
    var copiedBanner by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ApplyWindowBackdropBlur()
        Surface(
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 6.dp,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 580.dp)
                .testTag("checksum_calculator_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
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
                                imageVector = Icons.Filled.Fingerprint,
                                contentDescription = "MD5 and SHA-256 Checksum Calculator",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "MD5 & SHA-256 Checksum",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Verify integrity of generated .ISO & .UDF images",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close dialog")
                    }
                }

                // Target source action buttons
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onPickIsoOrUdfFile,
                        enabled = !isComputing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("checksum_pick_file_button")
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Pick Generated .ISO / .UDF Image")
                    }

                    if (lastGeneratedImageName != null) {
                        FilledTonalButton(
                            onClick = onCalculateLastGeneratedImage,
                            enabled = !isComputing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("checksum_last_generated_button")
                        ) {
                            Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Hash Last Generated: $lastGeneratedImageName",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (inspectedImage != null && inspectedImage.uriString.isNotBlank()) {
                        OutlinedButton(
                            onClick = onCalculateOpenedImage,
                            enabled = !isComputing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("checksum_current_opened_button")
                        ) {
                            Icon(Icons.Filled.Album, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Hash Loaded Disc: ${inspectedImage.filename}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (isComputing) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                                Text(
                                    text = "Calculating MD5 & SHA-256 for ${targetFilename ?: "image"}...",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                }

                errorMessage?.let { err ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                checksumResult?.let { res ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("checksum_results_card")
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = targetFilename ?: "Optical Disc Image",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${CapacityCalculator.formatBytes(res.byteCount)} (${res.byteCount} B)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        val block = buildString {
                                            appendLine("File: ${targetFilename ?: "disc_image"}")
                                            appendLine("Size: ${res.byteCount} bytes")
                                            appendLine("MD5: ${res.md5}")
                                            appendLine("SHA-256: ${res.sha256}")
                                            appendLine("SHA-1: ${res.sha1}")
                                        }
                                        clipboard.setText(AnnotatedString(block))
                                        copiedBanner = "Copied all hashes to clipboard"
                                    }
                                ) {
                                    Text("Copy All")
                                }
                            }

                            HashValueBlock(
                                algorithm = "MD5 (128-bit)",
                                value = res.md5,
                                testTag = "checksum_md5_value",
                                onCopy = {
                                    clipboard.setText(AnnotatedString(res.md5))
                                    copiedBanner = "MD5 copied"
                                }
                            )

                            HashValueBlock(
                                algorithm = "SHA-256 (256-bit)",
                                value = res.sha256,
                                testTag = "checksum_sha256_value",
                                onCopy = {
                                    clipboard.setText(AnnotatedString(res.sha256))
                                    copiedBanner = "SHA-256 copied"
                                }
                            )

                            HashValueBlock(
                                algorithm = "SHA-1 (160-bit)",
                                value = res.sha1,
                                testTag = "checksum_sha1_value",
                                onCopy = {
                                    clipboard.setText(AnnotatedString(res.sha1))
                                    copiedBanner = "SHA-1 copied"
                                }
                            )

                            HorizontalDivider()

                            OutlinedTextField(
                                value = expectedHashInput,
                                onValueChange = { expectedHashInput = it },
                                label = { Text("Compare Expected MD5 / SHA-256") },
                                placeholder = { Text("Paste expected checksum to verify...") },
                                singleLine = true,
                                trailingIcon = {
                                    if (expectedHashInput.isNotEmpty()) {
                                        IconButton(onClick = { expectedHashInput = "" }) {
                                            Icon(Icons.Filled.Clear, contentDescription = "Clear comparison")
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("checksum_compare_input")
                            )

                            val normalizedExpected = expectedHashInput.trim().lowercase().replace(" ", "")
                            if (normalizedExpected.isNotEmpty()) {
                                val matchLabel = when (normalizedExpected) {
                                    res.md5.lowercase() -> "MATCH • Valid MD5 Checksum"
                                    res.sha256.lowercase() -> "MATCH • Valid SHA-256 Checksum"
                                    res.sha1.lowercase() -> "MATCH • Valid SHA-1 Checksum"
                                    else -> null
                                }
                                val isMatch = matchLabel != null
                                Surface(
                                    color = (if (isMatch) LaserSuccess else LaserError).copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isMatch) Icons.Filled.CheckCircle else Icons.Filled.Error,
                                            contentDescription = null,
                                            tint = if (isMatch) LaserSuccess else LaserError,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = matchLabel ?: "MISMATCH • Does not match MD5, SHA-1, or SHA-256",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isMatch) LaserSuccess else LaserError
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                copiedBanner?.let { note ->
                    Text(
                        text = note,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

@Composable
private fun HashValueBlock(
    algorithm: String,
    value: String,
    testTag: String,
    onCopy: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = algorithm,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .testTag(testTag)
                )
            }
            IconButton(
                onClick = onCopy,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "Copy $algorithm",
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

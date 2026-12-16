package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.CapacityCalculator
import com.example.engine.ExplorerEntryInspection
import com.example.model.InspectedDiscEntry
import com.example.ui.theme.ApplyWindowBackdropBlur
import java.util.Locale

enum class ExplorerSortMode(val label: String) {
    NAME("Name"),
    SIZE_DESC("Largest"),
    SIZE_ASC("Smallest"),
    LBA("LBA Order")
}

enum class ExplorerTypeFilter(val label: String) {
    ALL("All"),
    FOLDERS("Folders"),
    FILES("Files"),
    MEDIA("Media"),
    BINARIES("Binaries"),
    TEXT("Text/Config")
}

fun matchesExplorerTypeFilter(entry: InspectedDiscEntry, filter: ExplorerTypeFilter): Boolean {
    if (filter == ExplorerTypeFilter.ALL) return true
    if (filter == ExplorerTypeFilter.FOLDERS) return entry.isDirectory
    if (entry.isDirectory) return false
    if (filter == ExplorerTypeFilter.FILES) return true

    val ext = entry.name.substringAfterLast('.', "").lowercase(Locale.US)
    return when (filter) {
        ExplorerTypeFilter.MEDIA -> ext in setOf(
            "mp3", "wav", "flac", "ogg", "aac", "m4a", "xa", "str", "dat",
            "mpg", "mpeg", "mp4", "avi", "mkv", "mov", "bik", "bmp", "png", "jpg", "jpeg", "tim", "tga"
        )
        ExplorerTypeFilter.BINARIES -> ext in setOf(
            "exe", "dll", "sys", "bin", "elf", "so", "com", "efi", "img", "iso", "rom", "pak", "wad", "arc", "cab", "zip"
        )
        ExplorerTypeFilter.TEXT -> ext in setOf(
            "txt", "nfo", "diz", "ini", "cfg", "cnf", "conf", "xml", "json", "csv",
            "cue", "toc", "ccd", "m3u", "sfv", "md5", "sha1", "sha256", "log", "md", "inf", "bat", "sh", "htm", "html"
        )
        else -> true
    }
}

private data class ExtensionBucket(
    val extLabel: String,
    val fileCount: Int,
    val totalBytes: Long
)

@Composable
fun ExplorerStorageBreakdownCard(
    entries: List<InspectedDiscEntry>,
    onInspectFile: (InspectedDiscEntry) -> Unit
) {
    var expanded by remember(entries.size) { mutableStateOf(false) }

    val stats = remember(entries) {
        val files = entries.filter { !it.isDirectory }
        val totalBytes = files.sumOf { it.sizeBytes }.coerceAtLeast(1L)
        val byExt = files.groupBy { file ->
            val raw = file.name.substringAfterLast('.', "")
            if (raw.isBlank() || raw == file.name) "(no ext)" else ".${raw.uppercase(Locale.US)}"
        }.map { (ext, list) ->
            ExtensionBucket(
                extLabel = ext,
                fileCount = list.size,
                totalBytes = list.sumOf { it.sizeBytes }
            )
        }.sortedByDescending { it.totalBytes }.take(6)

        val largestFiles = files.sortedByDescending { it.sizeBytes }.take(3)
        Triple(totalBytes, byExt, largestFiles)
    }

    val totalDataBytes = stats.first
    val topBuckets = stats.second
    val largestFiles = stats.third
    if (topBuckets.isEmpty()) return

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("explorer_storage_breakdown_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Filled.Analytics,
                        contentDescription = "Storage breakdown",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            "Disc Content Breakdown",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "${topBuckets.first().extLabel} leads • ${CapacityCalculator.formatBytes(totalDataBytes)} indexed files",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse breakdown" else "Expand breakdown"
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider()
                    topBuckets.forEach { bucket ->
                        val ratio = (bucket.totalBytes.toFloat() / totalDataBytes.toFloat()).coerceIn(0.02f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "${bucket.extLabel} (${bucket.fileCount})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    CapacityCalculator.formatBytes(bucket.totalBytes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                        }
                    }

                    if (largestFiles.isNotEmpty()) {
                        HorizontalDivider()
                        Text(
                            "Largest Files (tap to inspect)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        largestFiles.forEach { file ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onInspectFile(file) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            Icons.Filled.Visibility,
                                            contentDescription = "Inspect",
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            file.path,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        CapacityCalculator.formatBytes(file.sizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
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

@Composable
fun ExplorerFileInspectorDialog(
    entry: InspectedDiscEntry,
    inspection: ExplorerEntryInspection?,
    isLoading: Boolean,
    isHashing: Boolean,
    errorMessage: String?,
    onComputeHashes: () -> Unit,
    onExtractFile: () -> Unit,
    onDismiss: () -> Unit
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var showHexMode by remember(entry.path, inspection?.isLikelyText) {
        mutableStateOf(inspection?.isLikelyText == false)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("explorer_file_inspector_dialog"),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    entry.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${entry.path} • ${CapacityCalculator.formatBytes(entry.sizeBytes)} • LBA ${entry.extentLba}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            ApplyWindowBackdropBlur()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isLoading) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Reading file sectors...", style = MaterialTheme.typography.bodySmall)
                    }
                }

                errorMessage?.let { err ->
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                inspection?.let { data ->
                    // Mode toggle (Text / Hex) + Copy
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (data.isLikelyText) {
                            FilterChip(
                                selected = !showHexMode,
                                onClick = { showHexMode = false },
                                leadingIcon = {
                                    Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text("Text") },
                                modifier = Modifier.testTag("inspector_mode_text_chip")
                            )
                        }
                        FilterChip(
                            selected = showHexMode || !data.isLikelyText,
                            onClick = { showHexMode = true },
                            leadingIcon = {
                                Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Hex Dump") },
                            modifier = Modifier.testTag("inspector_mode_hex_chip")
                        )
                        Spacer(Modifier.weight(1f))
                        IconButton(
                            onClick = {
                                val content = if (!showHexMode && data.isLikelyText) data.textPreview else data.hexDumpPreview
                                clipboard.setText(AnnotatedString(content))
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy preview", modifier = Modifier.size(18.dp))
                        }
                    }

                    // Preview box
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 260.dp)
                    ) {
                        val content = if (!showHexMode && data.isLikelyText) {
                            data.textPreview.ifEmpty { "(Empty file)" }
                        } else {
                            data.hexDumpPreview
                        }
                        Text(
                            text = content,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .horizontalScroll(rememberScrollState())
                                .padding(10.dp)
                        )
                    }

                    if (data.truncated) {
                        Text(
                            "Showing first ${CapacityCalculator.formatBytes(data.previewByteCount.toLong())} of ${CapacityCalculator.formatBytes(data.sizeBytes)}.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Single-File Checksums section
                    HorizontalDivider()
                    if (data.crc32Hex != null && data.md5Hex != null && data.sha256Hex != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "File Integrity Hashes",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    TextButton(
                                        onClick = {
                                            val block = "File: ${data.entryPath}\nCRC-32: ${data.crc32Hex}\nMD5: ${data.md5Hex}\nSHA-256: ${data.sha256Hex}"
                                            clipboard.setText(AnnotatedString(block))
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Copy")
                                    }
                                }
                                Text(
                                    "CRC-32:  ${data.crc32Hex}\nMD5:     ${data.md5Hex}\nSHA-256: ${data.sha256Hex}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = onComputeHashes,
                            enabled = !isHashing && !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("inspector_compute_hashes_button")
                        ) {
                            if (isHashing) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Computing CRC-32 / MD5 / SHA-256...")
                            } else {
                                Icon(Icons.Filled.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Compute File CRC-32 / MD5 / SHA-256")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = {
                        onDismiss()
                        onExtractFile()
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("inspector_extract_file_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Extract")
                }
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("inspector_close_button")
                ) {
                    Text("Close")
                }
            }
        }
    )
}

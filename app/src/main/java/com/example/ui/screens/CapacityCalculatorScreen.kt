package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.engine.AudioCdEngine
import com.example.engine.CapacityCalculator
import com.example.engine.CapacityCalculator.CapacitySimAudioItem
import com.example.engine.CapacityCalculator.CapacitySimDataItem
import com.example.i18n.LocalAppStrings
import com.example.model.*
import com.example.ui.theme.LaserError
import com.example.ui.theme.LaserSuccess
import com.example.ui.theme.LaserWarning
import com.example.ui.theme.LocalContentBarPadding
import java.util.UUID

@Composable
fun CapacityCalculatorScreen(
    activeProjectConfig: DiscCapacityConfig,
    activeProjectFs: FileSystemConfig,
    activeProjectDataBytes: Long,
    activeProjectAudioSeconds: Long,
    onApplyPresetToProject: (DiscMediaPreset, Long, SectorMode) -> Unit
) {
    val strings = LocalAppStrings.current
    val barPadding = LocalContentBarPadding.current

    var selectedMedia by remember(activeProjectConfig.mediaPreset) {
        mutableStateOf(activeProjectConfig.mediaPreset)
    }
    var customSectorsText by remember(activeProjectConfig.totalSectors) {
        mutableStateOf(activeProjectConfig.totalSectors.toString())
    }
    var selectedSectorMode by remember(activeProjectConfig.sectorMode) {
        mutableStateOf(activeProjectConfig.sectorMode)
    }
    var selectedFsPreset by remember(activeProjectFs.preset) {
        mutableStateOf(activeProjectFs.preset)
    }
    var includeRockRidge by remember(activeProjectFs.includeRockRidge) {
        mutableStateOf(activeProjectFs.includeRockRidge)
    }
    var includeBootloader by remember { mutableStateOf(false) }

    var dataItems by remember { mutableStateOf(emptyList<CapacitySimDataItem>()) }
    var audioItems by remember { mutableStateOf(emptyList<CapacitySimAudioItem>()) }

    var newFileSizeInput by remember { mutableStateOf("128") }
    var newFileUnit by remember { mutableStateOf(CapacityUnit.MB) }
    var newTrackMinInput by remember { mutableStateOf("3") }
    var newTrackSecInput by remember { mutableStateOf("45") }

    val customSectors = customSectorsText.toLongOrNull()?.coerceAtLeast(32L) ?: selectedMedia.defaultSectors
    val simResult = remember(
        selectedMedia,
        customSectors,
        selectedSectorMode,
        selectedFsPreset,
        includeRockRidge,
        includeBootloader,
        dataItems,
        audioItems
    ) {
        CapacityCalculator.simulateOpticalCapacity(
            mediaPreset = selectedMedia,
            customTotalSectors = customSectors,
            sectorMode = selectedSectorMode,
            fsPreset = selectedFsPreset,
            includeRockRidge = includeRockRidge,
            includeBootloader = includeBootloader,
            dataItems = dataItems,
            audioItems = audioItems
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = barPadding.calculateTopPadding() + 16.dp,
            bottom = barPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Live Fill Result Card
        item {
            val statusColor = when {
                !simResult.fitsDisc -> LaserError
                simResult.fillPercent >= 88f -> LaserWarning
                else -> LaserSuccess
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("capacity_calc_summary_card")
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.titleCapacityCalculator,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${selectedMedia.displayName} • ${selectedSectorMode.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Surface(
                            color = statusColor.copy(alpha = 0.18f),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = if (simResult.fitsDisc) "${"%.1f".format(simResult.fillPercent)}% FIT" else "OVERFLOW",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { (simResult.fillPercent / 100f).coerceIn(0f, 1f) },
                        color = statusColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Disc Capacity", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(CapacityCalculator.formatBytes(simResult.discCapacityBytes), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        }
                        Column {
                            Text("FS Overhead", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(CapacityCalculator.formatBytes(simResult.fsOverheadBytes), style = MaterialTheme.typography.titleSmall)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(if (simResult.fitsDisc) "Remaining" else "Over Limit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = CapacityCalculator.formatBytes(if (simResult.fitsDisc) simResult.remainingBytes else simResult.overflowBytes),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = statusColor
                            )
                        }
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Sectors: ${simResult.totalRequiredSectors} / ${simResult.discTotalSectors} (${simResult.physicalSectorSizeBytes} B)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val audioMin = simResult.audioTotalSeconds / 60L
                        val audioSec = simResult.audioTotalSeconds % 60L
                        val maxMin = simResult.audioMaxSeconds / 60L
                        val maxSec = simResult.audioMaxSeconds % 60L
                        Text(
                            text = "Audio CD: %02d:%02d / %02d:%02d".format(audioMin, audioSec, maxMin, maxSec),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val nextData = if (activeProjectDataBytes > 0L) {
                                    listOf(CapacitySimDataItem(UUID.randomUUID().toString(), "Active Project Data Payload", activeProjectDataBytes))
                                } else emptyList()
                                val nextAudio = if (activeProjectAudioSeconds > 0L) {
                                    listOf(CapacitySimAudioItem(UUID.randomUUID().toString(), "Active Project Audio Tracks", activeProjectAudioSeconds, pregapSeconds = 0))
                                } else emptyList()
                                dataItems = nextData
                                audioItems = nextAudio
                                selectedMedia = activeProjectConfig.mediaPreset
                                customSectorsText = activeProjectConfig.totalSectors.toString()
                                selectedSectorMode = activeProjectConfig.sectorMode
                                selectedFsPreset = activeProjectFs.preset
                                includeRockRidge = activeProjectFs.includeRockRidge
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("capacity_calc_import_project_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Load Project")
                        }
                        Button(
                            onClick = { onApplyPresetToProject(selectedMedia, customSectors, selectedSectorMode) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("capacity_calc_apply_project_button")
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Apply Disc")
                        }
                    }
                }
            }
        }

        // 1. Target Disc Media & Sector Geometry
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("1. Target Disc Preset", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DiscMediaPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = selectedMedia == preset,
                                onClick = {
                                    selectedMedia = preset
                                    customSectorsText = preset.defaultSectors.toString()
                                    if (!preset.isConfigurable) {
                                        selectedSectorMode = preset.defaultSectorMode
                                    }
                                },
                                label = { Text(preset.displayName) },
                                modifier = Modifier.testTag("calc_media_${preset.name.lowercase()}")
                            )
                        }
                    }

                    if (selectedMedia.isConfigurable) {
                        OutlinedTextField(
                            value = customSectorsText,
                            onValueChange = { raw -> customSectorsText = raw.filter { it.isDigit() }.take(10) },
                            label = { Text("Custom Total Sectors") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Text("Sector Geometry & Filesystem", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SectorMode.entries.forEach { mode ->
                            FilterChip(
                                selected = selectedSectorMode == mode,
                                onClick = { selectedSectorMode = mode },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FileSystemPreset.entries.forEach { fs ->
                            FilterChip(
                                selected = selectedFsPreset == fs,
                                onClick = { selectedFsPreset = fs },
                                label = { Text(fs.shortCode) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = includeRockRidge,
                            onClick = { includeRockRidge = !includeRockRidge },
                            label = { Text("Rock Ridge") }
                        )
                        FilterChip(
                            selected = includeBootloader,
                            onClick = { includeBootloader = !includeBootloader },
                            label = { Text("El Torito Boot (+1.44 MB)") }
                        )
                    }
                }
            }
        }

        // 2. Payload & Track Simulator
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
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
                        Text("2. Add Files or Audio Tracks to Test Fit", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        if (dataItems.isNotEmpty() || audioItems.isNotEmpty()) {
                            TextButton(onClick = {
                                dataItems = emptyList()
                                audioItems = emptyList()
                            }) {
                                Text("Clear")
                            }
                        }
                    }

                    // Data size adder
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(CapacityUnit.KB, CapacityUnit.MB, CapacityUnit.GB).forEach { u ->
                            FilterChip(
                                selected = newFileUnit == u,
                                onClick = { newFileUnit = u },
                                label = { Text(u.name) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newFileSizeInput,
                            onValueChange = { raw -> newFileSizeInput = raw.filter { it.isDigit() || it == '.' }.take(10) },
                            label = { Text("Data Size (${newFileUnit.name})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("calc_data_size_input")
                        )
                        Button(
                            onClick = {
                                val parsed = newFileSizeInput.toDoubleOrNull() ?: 0.0
                                if (parsed > 0.0) {
                                    val bytes = (parsed * newFileUnit.multiplierBytes.toDouble()).toLong().coerceAtLeast(1L)
                                    dataItems = dataItems + CapacitySimDataItem(
                                        id = UUID.randomUUID().toString(),
                                        name = "Data Payload #${dataItems.size + 1} (${CapacityCalculator.formatBytes(bytes)})",
                                        sizeBytes = bytes
                                    )
                                }
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("calc_add_data_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Data")
                        }
                    }

                    HorizontalDivider()

                    // Audio CD Track duration adder
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newTrackMinInput,
                            onValueChange = { raw -> newTrackMinInput = raw.filter { it.isDigit() }.take(3) },
                            label = { Text("Min") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = newTrackSecInput,
                            onValueChange = { raw -> newTrackSecInput = raw.filter { it.isDigit() }.take(2) },
                            label = { Text("Sec") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = {
                                val m = (newTrackMinInput.toLongOrNull() ?: 0L).coerceAtLeast(0L)
                                val s = (newTrackSecInput.toLongOrNull() ?: 0L).coerceIn(0L, 59L)
                                val secs = m * 60L + s
                                if (secs > 0L) {
                                    audioItems = audioItems + CapacitySimAudioItem(
                                        id = UUID.randomUUID().toString(),
                                        title = "Audio Track %02d (%02d:%02d)".format(audioItems.size + 1, m, s),
                                        durationSeconds = secs
                                    )
                                }
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("calc_add_audio_track_button")
                        ) {
                            Icon(Icons.Filled.Audiotrack, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Track")
                        }
                    }

                    // Active items list
                    dataItems.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(item.name, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            IconButton(onClick = { dataItems = dataItems.filterNot { it.id == item.id } }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove ${item.name}", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    audioItems.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val secCount = (item.durationSeconds + item.pregapSeconds) * 75L
                            Text(
                                "${item.title} • ${AudioCdEngine.formatCdMsf(secCount)} (+2s pregap)",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { audioItems = audioItems.filterNot { it.id == item.id } }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove ${item.title}", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

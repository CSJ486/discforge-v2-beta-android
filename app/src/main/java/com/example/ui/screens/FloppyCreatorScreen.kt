package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.CapacityCalculator
import com.example.engine.FloppyDiskEngine
import com.example.engine.FloppyInputFile
import com.example.model.FloppyPreset
import com.example.ui.theme.LocalContentBarPadding

@Composable
fun FloppyCreatorScreen(
    attachedFiles: List<FloppyInputFile>,
    statusMessage: String?,
    onPickFilesToInject: () -> Unit,
    onRemoveFileAt: (Int) -> Unit,
    onClearFiles: () -> Unit,
    onExportFloppyImg: (FloppyPreset, Int, Int, Int, String, String, Boolean) -> Unit,
    onAttachAsElToritoBoot: (FloppyPreset, Int, Int, Int, String, String, Boolean) -> Unit
) {
    var selectedPreset by remember { mutableStateOf(FloppyPreset.FLOPPY_1_44M) }
    var customTracks by remember { mutableStateOf("80") }
    var customHeads by remember { mutableStateOf("2") }
    var customSpt by remember { mutableStateOf("18") }
    var volumeLabel by remember { mutableStateOf("BOOTDISK") }
    var oemName by remember { mutableStateOf("MSDOS5.0") }
    var writeBootPromptStub by remember { mutableStateOf(true) }

    val geom = remember(selectedPreset, customTracks, customHeads, customSpt) {
        FloppyDiskEngine.geometryFromPreset(
            preset = selectedPreset,
            customTracks = customTracks.toIntOrNull() ?: 80,
            customHeads = customHeads.toIntOrNull() ?: 2,
            customSpt = customSpt.toIntOrNull() ?: 18
        )
    }
    val usedBytes = remember(attachedFiles) { attachedFiles.sumOf { it.source.sizeBytes } }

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
        Text("Floppy Disk Creator (FAT12 .img / .ima)", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Build blank or file-populated FAT12 floppy disk images for MS-DOS, Windows 9x/ME, VMs, or 1-tap El Torito CD/DVD booting.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        statusMessage?.let { msg ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Text(msg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
            }
        }

        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Floppy Capacity Preset", style = MaterialTheme.typography.titleMedium)
                FloppyPreset.entries.forEach { preset ->
                    val selected = selectedPreset == preset
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedPreset = preset }
                            .testTag("floppy_preset_${preset.name.lowercase()}"),
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RadioButton(selected = selected, onClick = { selectedPreset = preset })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(preset.label, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${preset.tracks}C / ${preset.heads}H / ${preset.sectorsPerTrack} SPT • ${preset.totalBytes / 1024} KB (${preset.totalSectors} sectors)" +
                                        (preset.bootEmulation?.let { " • El Torito Bootable" } ?: ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        if (selectedPreset == FloppyPreset.CUSTOM) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = customTracks,
                    onValueChange = { customTracks = it.filter(Char::isDigit).take(3) },
                    label = { Text("Tracks") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("floppy_custom_tracks")
                )
                OutlinedTextField(
                    value = customHeads,
                    onValueChange = { customHeads = it.filter(Char::isDigit).take(1) },
                    label = { Text("Heads (1-2)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("floppy_custom_heads")
                )
                OutlinedTextField(
                    value = customSpt,
                    onValueChange = { customSpt = it.filter(Char::isDigit).take(2) },
                    label = { Text("SPT") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("floppy_custom_spt")
                )
            }
        }

        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("FAT12 Volume Parameters", style = MaterialTheme.typography.titleMedium)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = volumeLabel,
                        onValueChange = { volumeLabel = it.uppercase().take(11) },
                        label = { Text("Volume Label (11 chars)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("floppy_volume_label_input")
                    )
                    OutlinedTextField(
                        value = oemName,
                        onValueChange = { oemName = it.take(8) },
                        label = { Text("OEM ID (8 chars)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("floppy_oem_input")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Write 0x55AA Boot Sector & Prompt Stub", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Embeds valid DOS BPB geometry & real-mode reboot stub at 0x7C00.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = writeBootPromptStub,
                        onCheckedChange = { writeBootPromptStub = it },
                        modifier = Modifier.testTag("floppy_boot_stub_switch")
                    )
                }
                Text(
                    "Geometry Summary: ${CapacityCalculator.formatBytes(geom.totalBytes)} (${geom.totalSectors} x 512B sectors) • Used by files: ${CapacityCalculator.formatBytes(usedBytes)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Optional Files in Floppy Root (${attachedFiles.size})", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (attachedFiles.isNotEmpty()) {
                            TextButton(onClick = onClearFiles) { Text("Clear") }
                        }
                        FilledTonalButton(
                            onClick = onPickFilesToInject,
                            modifier = Modifier.testTag("floppy_add_files_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Files")
                        }
                    }
                }
                if (attachedFiles.isEmpty()) {
                    Text(
                        "Leave empty to generate a clean blank formatted FAT12 floppy (.img/.ima), or add DOS system/driver files.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    attachedFiles.forEachIndexed { idx, file ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${file.name} (${CapacityCalculator.formatBytes(file.source.sizeBytes)})",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onRemoveFileAt(idx) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove ${file.name}")
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = {
                onExportFloppyImg(
                    selectedPreset,
                    customTracks.toIntOrNull() ?: 80,
                    customHeads.toIntOrNull() ?: 2,
                    customSpt.toIntOrNull() ?: 18,
                    volumeLabel,
                    oemName,
                    writeBootPromptStub
                )
            },
            enabled = usedBytes <= geom.totalBytes,
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("export_floppy_img_button")
        ) {
            Icon(Icons.Filled.Save, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Build & Export Floppy Image (.img)")
        }

        val bootEmu = selectedPreset.bootEmulation
        if (bootEmu != null) {
            FilledTonalButton(
                onClick = {
                    onAttachAsElToritoBoot(
                        selectedPreset,
                        customTracks.toIntOrNull() ?: 80,
                        customHeads.toIntOrNull() ?: 2,
                        customSpt.toIntOrNull() ?: 18,
                        volumeLabel,
                        oemName,
                        writeBootPromptStub
                    )
                },
                enabled = usedBytes <= geom.totalBytes,
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("attach_floppy_eltorito_button")
            ) {
                Icon(Icons.Filled.Album, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Build & Attach as El Torito Boot Image (${bootEmu.label})", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.engine.CapacityCalculator
import com.example.model.*
import com.example.ui.components.DiscUsageIndicator
import com.example.ui.theme.LocalContentBarPadding
import kotlin.math.roundToLong

private enum class CustomEditField { CAPACITY, SECTORS }

@Composable
fun CapacityConfigScreen(
    capacityConfig: DiscCapacityConfig,
    capacityStats: DiscCapacityStats,
    volumeLabel: String,
    onVolumeLabelChange: (String) -> Unit,
    onUpdateCapacity: ((DiscCapacityConfig) -> DiscCapacityConfig) -> Unit,
    onApplyCapacity: (DiscCapacityConfig, String) -> Unit
) {
    var selectedUnit by remember { mutableStateOf(CapacityUnit.MB) }
    var targetCategory by remember(capacityConfig.mediaPreset) {
        mutableStateOf(capacityConfig.mediaPreset.category)
    }

    fun formatBytesInUnit(bytes: Long, unit: CapacityUnit): String {
        if (unit == CapacityUnit.BYTES) return bytes.toString()
        val exact = bytes.toDouble() / unit.multiplierBytes.toDouble()
        return if (exact % 1.0 == 0.0) {
            exact.toLong().toString()
        } else {
            "%.2f".format(exact)
        }
    }

    var customInput by remember(capacityConfig.totalSectors, capacityConfig.sectorMode, selectedUnit) {
        mutableStateOf(formatBytesInUnit(capacityConfig.totalUserCapacityBytes, selectedUnit))
    }
    var sectorInput by remember(capacityConfig.totalSectors) {
        mutableStateOf(capacityConfig.totalSectors.toString())
    }
    var lastEditedField by remember(capacityConfig.totalSectors) {
        mutableStateOf(CustomEditField.CAPACITY)
    }
    var validationError by remember { mutableStateOf<String?>(null) }
    var labelDraft by remember(volumeLabel) { mutableStateOf(volumeLabel) }

    fun resolveCustomPresetForCategory(category: String): DiscMediaPreset {
        return when (category) {
            "CD" -> if (capacityConfig.mediaPreset == DiscMediaPreset.MINI_CD) DiscMediaPreset.MINI_CD else DiscMediaPreset.CUSTOM_CD
            "DVD" -> if (capacityConfig.mediaPreset == DiscMediaPreset.MINI_DVD) DiscMediaPreset.MINI_DVD else DiscMediaPreset.CUSTOM_DVD
            "HD-DVD" -> DiscMediaPreset.CUSTOM_HD_DVD
            "BD" -> DiscMediaPreset.CUSTOM_BLURAY
            else -> DiscMediaPreset.CUSTOM
        }
    }

    fun applyCustomAmount(rawValue: String, category: String) {
        val parsed = rawValue.replace(',', '.').toDoubleOrNull()
        if (parsed == null || parsed <= 0.0) {
            validationError = "Enter a positive capacity value in ${selectedUnit.name}."
            return
        }
        validationError = null
        val bytes = (parsed * selectedUnit.multiplierBytes.toDouble()).roundToLong()
            .coerceAtLeast(capacityConfig.sectorMode.userDataBytes.toLong() * 32L)
        val sectors = (bytes / capacityConfig.sectorMode.userDataBytes).coerceAtLeast(32L)
        val preset = resolveCustomPresetForCategory(category)
        sectorInput = sectors.toString()
        onApplyCapacity(
            capacityConfig.copy(
                mediaPreset = preset,
                totalSectors = sectors
            ),
            labelDraft
        )
    }

    fun applySectorCount(rawSectors: String, category: String) {
        val parsed = rawSectors.toLongOrNull()
        if (parsed == null || parsed < 32L) {
            validationError = "Sector count must be at least 32 sectors."
            return
        }
        validationError = null
        val preset = resolveCustomPresetForCategory(category)
        customInput = formatBytesInUnit(parsed * capacityConfig.sectorMode.userDataBytes, selectedUnit)
        onApplyCapacity(
            capacityConfig.copy(
                mediaPreset = preset,
                totalSectors = parsed
            ),
            labelDraft
        )
    }

    val barPadding = LocalContentBarPadding.current

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = barPadding.calculateTopPadding() + 16.dp,
                    bottom = 16.dp
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Optical Disc Capacity Configuration", style = MaterialTheme.typography.headlineSmall)

            DiscUsageIndicator(stats = capacityStats, capacityConfig = capacityConfig)

            OutlinedTextField(
                value = labelDraft,
                onValueChange = {
                    labelDraft = it
                    onVolumeLabelChange(it)
                },
                label = { Text("Disc Volume Label") },
                modifier = Modifier.fillMaxWidth().testTag("capacity_volume_label_input"),
                singleLine = true
            )

            // Custom Capacity Builder for CD, DVD, Blu-ray & Custom
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Custom Capacity (CD, DVD, HD-DVD, BD)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Choose the disc media class, enter any size or sector count, and tap Apply.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("CD", "DVD", "HD-DVD", "BD", "Custom").forEach { cat ->
                            FilterChip(
                                selected = targetCategory == cat,
                                onClick = {
                                    targetCategory = cat
                                    val preset = resolveCustomPresetForCategory(cat)
                                    onUpdateCapacity { it.copy(mediaPreset = preset) }
                                },
                                label = { Text(if (cat == "BD") "Blu-ray (BD)" else cat) },
                                modifier = Modifier.testTag("custom_category_${cat.lowercase().replace('-', '_')}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CapacityUnit.entries.forEach { unit ->
                            FilterChip(
                                selected = selectedUnit == unit,
                                onClick = {
                                    selectedUnit = unit
                                    val activeSectors = sectorInput.toLongOrNull() ?: capacityConfig.totalSectors
                                    customInput = formatBytesInUnit(
                                        activeSectors * capacityConfig.sectorMode.userDataBytes,
                                        unit
                                    )
                                },
                                label = { Text(unit.label) },
                                modifier = Modifier.testTag("unit_${unit.name.lowercase()}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customInput,
                            onValueChange = { input ->
                                val filtered = input.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }
                                customInput = filtered
                                lastEditedField = CustomEditField.CAPACITY
                                validationError = null
                                val parsed = filtered.replace(',', '.').toDoubleOrNull()
                                if (parsed != null && parsed > 0.0) {
                                    val estBytes = (parsed * selectedUnit.multiplierBytes.toDouble()).roundToLong()
                                    val estSectors = (estBytes / capacityConfig.sectorMode.userDataBytes).coerceAtLeast(32L)
                                    sectorInput = estSectors.toString()
                                }
                            },
                            label = { Text("Capacity (${selectedUnit.name})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f).testTag("custom_capacity_input"),
                            singleLine = true
                        )
                        Button(
                            onClick = { applyCustomAmount(customInput, targetCategory) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("apply_custom_capacity_button")
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Apply")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = sectorInput,
                            onValueChange = { input ->
                                val filtered = input.filter { ch -> ch.isDigit() }
                                sectorInput = filtered
                                lastEditedField = CustomEditField.SECTORS
                                validationError = null
                                val sec = filtered.toLongOrNull()
                                if (sec != null && sec > 0L) {
                                    customInput = formatBytesInUnit(
                                        sec * capacityConfig.sectorMode.userDataBytes,
                                        selectedUnit
                                    )
                                }
                            },
                            label = { Text("Total Sector Count") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f).testTag("custom_sectors_input"),
                            singleLine = true
                        )
                        FilledTonalButton(
                            onClick = { applySectorCount(sectorInput, targetCategory) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("apply_sectors_button")
                        ) {
                            Text("Apply Sectors")
                        }
                    }

                    validationError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("capacity_validation_error")
                        )
                    }
                }
            }

            Text("CD, DVD, HD-DVD & Blu-ray Presets", style = MaterialTheme.typography.titleMedium)

            val grouped = DiscMediaPreset.entries.groupBy { it.category }
            grouped.forEach { (category, presets) ->
                Text(
                    text = if (category == "BD") "Blu-ray (BD)" else category,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                presets.forEach { preset ->
                    val selected = capacityConfig.mediaPreset == preset
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                targetCategory = preset.category
                                lastEditedField = CustomEditField.CAPACITY
                                validationError = null
                                val nextConfig = capacityConfig.copy(
                                    mediaPreset = preset,
                                    totalSectors = preset.defaultSectors,
                                    sectorMode = preset.defaultSectorMode
                                )
                                onApplyCapacity(nextConfig, labelDraft)
                            }
                            .testTag("capacity_preset_${preset.name.lowercase()}"),
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                RadioButton(
                                    selected = selected,
                                    onClick = {
                                        targetCategory = preset.category
                                        lastEditedField = CustomEditField.CAPACITY
                                        validationError = null
                                        val nextConfig = capacityConfig.copy(
                                            mediaPreset = preset,
                                            totalSectors = preset.defaultSectors,
                                            sectorMode = preset.defaultSectorMode
                                        )
                                        onApplyCapacity(nextConfig, labelDraft)
                                    }
                                )
                                Column {
                                    Text(preset.displayName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${preset.defaultSectors} sectors • ${CapacityCalculator.formatBytes(preset.defaultSectors * preset.defaultSectorMode.userDataBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(Icons.Filled.Album, contentDescription = null)
                        }
                    }
                }
            }

            HorizontalDivider()
            Text("Sector Geometry", style = MaterialTheme.typography.titleSmall)
            SectorMode.entries.forEach { mode ->
                val selected = capacityConfig.sectorMode == mode
                Card(
                    modifier = Modifier.fillMaxWidth().clickable {
                        onUpdateCapacity { it.copy(sectorMode = mode) }
                    },
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = selected, onClick = { onUpdateCapacity { it.copy(sectorMode = mode) } })
                        Column {
                            Text(mode.label, style = MaterialTheme.typography.titleSmall)
                            Text(mode.description, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Full-Capacity Zero Padding", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Off by default so an empty or small project stays compact instead of writing a multi-gigabyte image.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = capacityConfig.fullCapacityPadding,
                    onCheckedChange = { pad -> onUpdateCapacity { it.copy(fullCapacityPadding = pad) } },
                    modifier = Modifier.testTag("full_capacity_padding_switch")
                )
            }

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Exact Telemetry", style = MaterialTheme.typography.titleSmall)
                    Text("Exact Capacity: ${capacityConfig.totalUserCapacityBytes} bytes", style = MaterialTheme.typography.labelSmall)
                    Text("Total Sectors: ${capacityConfig.totalSectors}", style = MaterialTheme.typography.labelSmall)
                    Text("User Data / Sector: ${capacityConfig.sectorMode.userDataBytes} bytes", style = MaterialTheme.typography.labelSmall)
                    Text("Physical Sector Size: ${capacityConfig.sectorMode.physicalSectorBytes} bytes", style = MaterialTheme.typography.labelSmall)
                    Text("Estimated Output Image: ${CapacityCalculator.formatBytes(capacityStats.estimatedImageBytes)}", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        // Sticky Apply Configuration footer
        Surface(
            tonalElevation = 4.dp,
            color = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = 10.dp,
                        bottom = barPadding.calculateBottomPadding() + 10.dp
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        capacityConfig.mediaPreset.displayName,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        "${CapacityCalculator.formatBytes(capacityConfig.totalUserCapacityBytes)} • ${capacityConfig.totalSectors} sectors",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = {
                        if (lastEditedField == CustomEditField.SECTORS) {
                            applySectorCount(sectorInput, targetCategory)
                        } else {
                            applyCustomAmount(customInput, targetCategory)
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("capacity_apply_footer_button")
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Apply Changes")
                }
            }
        }
    }
}

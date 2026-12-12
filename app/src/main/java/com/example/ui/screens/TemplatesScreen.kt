package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.engine.TemplateRepository
import com.example.i18n.LocalAppStrings
import com.example.model.DiscTemplateCategory
import com.example.model.DiscTemplateId
import com.example.model.DiscTemplateSpec
import com.example.ui.theme.LocalContentBarPadding

@Composable
fun TemplatesScreen(
    activeTemplateId: DiscTemplateId?,
    preserveLegacyVcdFiles: Boolean,
    onToggleLegacyVcd: (Boolean) -> Unit,
    onSelectTemplate: (DiscTemplateSpec) -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedCategory by remember { mutableStateOf<DiscTemplateCategory?>(null) }
    val filtered = remember(selectedCategory) {
        if (selectedCategory == null) TemplateRepository.allTemplates
        else TemplateRepository.allTemplates.filter { it.category == selectedCategory }
    }

    val barPadding = LocalContentBarPadding.current

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("templates_list"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = barPadding.calculateTopPadding() + 16.dp,
            bottom = barPadding.calculateBottomPadding() + 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(strings.templatesHeader, style = MaterialTheme.typography.headlineSmall)
            Text(
                strings.templatesDesc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("${strings.allCategories} (${TemplateRepository.allTemplates.size})") }
                )
                DiscTemplateCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(strings.templates.categoryLabel(cat)) }
                    )
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.legacyVcdTitle, style = MaterialTheme.typography.titleSmall)
                        Text(
                            strings.preserveLegacyVcdDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preserveLegacyVcdFiles,
                        onCheckedChange = onToggleLegacyVcd,
                        modifier = Modifier.testTag("vcd_legacy_toggle")
                    )
                }
            }
        }

        items(filtered, key = { it.id.name }) { tpl ->
            val isActive = tpl.id == activeTemplateId
            val loc = strings.templates.templateFor(tpl.id)
            val displayTitle = loc?.title ?: tpl.title
            val displaySubtitle = loc?.subtitle ?: tpl.subtitle
            val displayDescription = loc?.description ?: tpl.description
            val displayCompliance = loc?.complianceNote ?: tpl.complianceNote
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("template_${tpl.id.name.lowercase()}")
                    .clickable { onSelectTemplate(tpl) },
                colors = CardDefaults.cardColors(
                    containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurface
                )
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(
                            imageVector = templateIcon(tpl.id),
                            contentDescription = displayTitle,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(12.dp).size(26.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(displayTitle, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            if (isActive) {
                                AssistChip(onClick = {}, label = { Text(strings.activeChip) })
                            }
                        }
                        Text(
                            displaySubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(displayDescription, style = MaterialTheme.typography.bodySmall)
                        displayCompliance?.let { note ->
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = note,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun templateIcon(id: DiscTemplateId): ImageVector = when (id) {
    DiscTemplateId.BLANK_DATA_CD, DiscTemplateId.BLANK_CD_ROM, DiscTemplateId.BLANK_DVD -> Icons.Filled.Album
    DiscTemplateId.VCD_2_0, DiscTemplateId.SVCD, DiscTemplateId.DVD_VIDEO -> Icons.Filled.Movie
    DiscTemplateId.AUDIO_CD -> Icons.Filled.AudioFile
    DiscTemplateId.AUDIO_DATA_CD -> Icons.Filled.LibraryMusic
    DiscTemplateId.BOOTABLE_DVD, DiscTemplateId.BOOTABLE_DATA_CD, DiscTemplateId.BOOTABLE_DATA_DVD, DiscTemplateId.RECOVERY_DISC -> Icons.Filled.Memory
    DiscTemplateId.SOFTWARE_INSTALL_DISC -> Icons.Filled.InstallDesktop
    DiscTemplateId.BLURAY_DATA_DISC, DiscTemplateId.HD_DVD_DISC -> Icons.Filled.Hd
    else -> Icons.Filled.DiscFull
}

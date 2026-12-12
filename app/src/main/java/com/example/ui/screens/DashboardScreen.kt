package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.i18n.LocalAppStrings
import com.example.model.ImageInspectionResult
import com.example.ui.components.DiscDetailsDashboardCard
import com.example.ui.components.DiscUsageIndicator
import com.example.ui.theme.LaserWarning
import com.example.ui.theme.LocalContentBarPadding
import com.example.ui.viewmodel.AppDestination
import com.example.ui.viewmodel.DiscProjectUiState

private data class DashboardAction(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val testTag: String,
    val isBeta: Boolean = false,
    val onClick: () -> Unit
)

@Composable
fun DashboardScreen(
    projectState: DiscProjectUiState,
    inspectedImage: ImageInspectionResult? = null,
    isWideScreen: Boolean,
    betaV2FeaturesEnabled: Boolean = true,
    onNewDiscImage: () -> Unit,
    onOpenExistingIso: () -> Unit,
    onExtractIso: () -> Unit,
    onOpenChecksumDialog: () -> Unit = {},
    onNavigate: (AppDestination) -> Unit
) {
    val strings = LocalAppStrings.current
    val actions = buildList {
        if (betaV2FeaturesEnabled) {
            add(
                DashboardAction(
                    title = strings.dashV2BetaTitle,
                    subtitle = strings.dashV2BetaSub,
                    icon = Icons.Filled.Science,
                    testTag = "dash_v2_beta_lab",
                    isBeta = true
                ) {
                    onNavigate(AppDestination.V2_BETA_LAB)
                }
            )
        }
        add(
            DashboardAction(strings.dashNewDiscTitle, strings.dashNewDiscSub, Icons.Filled.CreateNewFolder, "dash_new_disc") {
                onNewDiscImage()
            }
        )
        add(
            DashboardAction(strings.dashOpenIsoTitle, strings.dashOpenIsoSub, Icons.Filled.FolderOpen, "dash_open_iso") {
                onOpenExistingIso()
            }
        )
        add(
            DashboardAction(strings.dashExtractIsoTitle, strings.dashExtractIsoSub, Icons.Filled.Unarchive, "dash_extract_iso") {
                onExtractIso()
            }
        )
        add(
            DashboardAction(strings.dashBrowseContentsTitle, strings.dashBrowseContentsSub, Icons.Filled.AccountTree, "dash_browse_contents") {
                onNavigate(AppDestination.AUTHOR)
            }
        )
        add(
            DashboardAction(strings.dashTemplatesTitle, strings.dashTemplatesSub, Icons.Filled.ViewCarousel, "dash_templates") {
                onNavigate(AppDestination.TEMPLATES)
            }
        )
        add(
            DashboardAction(strings.dashFloppyTitle, strings.dashFloppySub, Icons.Filled.Save, "dash_floppy_creator") {
                onNavigate(AppDestination.FLOPPY_CREATOR)
            }
        )
        add(
            DashboardAction(strings.dashConverterTitle, strings.dashConverterSub, Icons.Filled.SwapHoriz, "dash_converter") {
                onNavigate(AppDestination.CONVERTER)
            }
        )
        add(
            DashboardAction(strings.dashDiscUtilsTitle, strings.dashDiscUtilsSub, Icons.Filled.BuildCircle, "dash_discutils") {
                onNavigate(AppDestination.DISCUTILS)
            }
        )
        add(
            DashboardAction(strings.dashAudioConverterProTitle, strings.dashAudioConverterProSub, Icons.Filled.GraphicEq, "dash_audio_converter_pro") {
                onNavigate(AppDestination.AUDIO_CONVERTER_PRO)
            }
        )
        add(
            DashboardAction(strings.dashCapacityCalcTitle, strings.dashCapacityCalcSub, Icons.Filled.Calculate, "dash_capacity_calculator") {
                onNavigate(AppDestination.CAPACITY_CALCULATOR)
            }
        )
        add(
            DashboardAction(strings.dashCustomCapacityTitle, strings.dashCustomCapacitySub, Icons.Filled.Tune, "dash_custom_capacity") {
                onNavigate(AppDestination.CAPACITY)
            }
        )
        add(
            DashboardAction(strings.dashDiscDetailsTitle, strings.dashDiscDetailsSub, Icons.Filled.Verified, "dash_image_properties") {
                onNavigate(AppDestination.PROPERTIES)
            }
        )
        add(
            DashboardAction(strings.dashSettingsTitle, strings.dashSettingsSub, Icons.Filled.Settings, "dash_settings") {
                onNavigate(AppDestination.SETTINGS)
            }
        )
        add(
            DashboardAction(strings.dashAboutTitle, strings.dashAboutSub, Icons.Filled.Info, "dash_about") {
                onNavigate(AppDestination.ABOUT)
            }
        )
    }

    val columns = if (isWideScreen) 3 else 2
    val chunkedActions = actions.chunked(columns)
    val barPadding = LocalContentBarPadding.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = barPadding.calculateTopPadding() + 16.dp,
            bottom = barPadding.calculateBottomPadding() + 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Banner Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(MaterialTheme.shapes.large)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_disc_hero_banner),
                    contentDescription = "DiscForge Optical Authoring Banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xEE080D18),
                                    Color(0xAA080D18),
                                    Color(0x33080D18)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = strings.heroBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF7BE3FF),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                color = LaserWarning.copy(alpha = 0.28f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "BETA",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFFE082),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = "DiscForge v2",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        val displayProjectName = if (projectState.projectName.isBlank() || projectState.projectName == "Untitled Optical Disc") {
                            strings.author.untitledDisc
                        } else {
                            projectState.projectName
                        }
                        Text(
                            text = "$displayProjectName • ${projectState.fsConfig.summaryLabel()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { onNavigate(AppDestination.AUTHOR) },
                            modifier = Modifier.testTag("hero_open_workspace_button")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.openWorkspace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (betaV2FeaturesEnabled) {
                            FilledTonalButton(
                                onClick = { onNavigate(AppDestination.V2_BETA_LAB) },
                                modifier = Modifier.testTag("hero_open_v2_beta_button")
                            ) {
                                Icon(Icons.Filled.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("v2 Beta", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = strings.sectionProjectStorage,
                style = MaterialTheme.typography.titleMedium
            )
        }

        item {
            DiscUsageIndicator(
                stats = projectState.capacityStats,
                capacityConfig = projectState.capacityConfig,
                onChangeCapacityClick = { onNavigate(AppDestination.CAPACITY) }
            )
        }

        item {
            Text(
                text = strings.sectionDiscDetails,
                style = MaterialTheme.typography.titleMedium
            )
        }

        item {
            DiscDetailsDashboardCard(
                inspected = inspectedImage,
                onOpenDiscClick = onOpenExistingIso,
                onOpenExplorerClick = { onNavigate(AppDestination.EXPLORER) },
                onOpenFullDetailsClick = { onNavigate(AppDestination.PROPERTIES) },
                onOpenChecksumDialog = onOpenChecksumDialog
            )
        }

        item {
            Text(
                text = strings.sectionTools,
                style = MaterialTheme.typography.titleMedium
            )
        }

        // 9-function Action Grid
        items(chunkedActions) { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                for (item in rowItems) {
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 104.dp)
                            .testTag(item.testTag)
                            .clickable(onClick = item.onClick),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = if (item.isBeta) {
                                        MaterialTheme.colorScheme.tertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer
                                    },
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = item.title,
                                        tint = if (item.isBeta) {
                                            MaterialTheme.colorScheme.onTertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        },
                                        modifier = Modifier.padding(8.dp).size(22.dp)
                                    )
                                }
                                if (item.isBeta) {
                                    Surface(
                                        color = LaserWarning.copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = "BETA",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = LaserWarning,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                repeat(columns - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

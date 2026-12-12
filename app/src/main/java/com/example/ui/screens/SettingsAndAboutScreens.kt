package com.example.ui.screens

import android.app.LocaleManager
import android.os.Build
import android.os.LocaleList
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppStrings
import com.example.model.FileSystemPreset
import com.example.model.HelpCategory
import com.example.model.HelpGuideRepository
import com.example.storage.AppSettings
import com.example.ui.theme.ApplyWindowBackdropBlur
import com.example.ui.theme.LaserSuccess
import com.example.ui.theme.LaserWarning
import com.example.ui.theme.LocalContentBarPadding
import com.example.ui.theme.ThemeMode
import java.util.Locale

private data class SocialLinkItem(
    val platform: String,
    val subtitle: String,
    val url: String,
    val icon: ImageVector,
    val testTag: String
)

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onOpenV2BetaLab: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onOpenLicense: () -> Unit = {},
    onOpenOpenSourceLicenses: () -> Unit = {},
    onOpenPrivacyPolicy: () -> Unit = {}
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    var showLanguageDialog by remember { mutableStateOf(false) }
    var languageSearchQuery by remember { mutableStateOf("") }

    val selectedLanguage = remember(settings.languageCode) {
        AppLanguage.fromCode(settings.languageCode)
    }
    val resolvedSystemLanguage = remember(settings.languageCode) {
        AppLanguage.resolveEffective(settings.languageCode)
    }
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
        Text(strings.titleSettings, style = MaterialTheme.typography.headlineSmall)

        // App Language Selector
        Text(strings.languageSection, style = MaterialTheme.typography.titleMedium)
        Text(
            strings.languageDescription,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_language_button")
                .clickable {
                    languageSearchQuery = ""
                    showLanguageDialog = true
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Language,
                    contentDescription = strings.languageSection,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (selectedLanguage == AppLanguage.SYSTEM) {
                            "${strings.systemDefault} (${resolvedSystemLanguage.nativeName})"
                        } else {
                            selectedLanguage.nativeName
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (selectedLanguage == AppLanguage.SYSTEM) {
                            "${resolvedSystemLanguage.englishName} • 26+ languages"
                        } else {
                            selectedLanguage.englishName
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = strings.selectLanguageTitle,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        HorizontalDivider()
        Text(strings.appearance, style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeMode.entries.forEach { mode ->
                val label = when (mode) {
                    ThemeMode.SYSTEM -> strings.themeSystem
                    ThemeMode.LIGHT -> strings.themeLight
                    ThemeMode.DARK -> strings.themeDark
                }
                FilterChip(
                    selected = settings.themeMode == mode,
                    onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        labelColor = MaterialTheme.colorScheme.onSurface,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ),
                    modifier = Modifier.testTag("theme_${mode.name.lowercase()}")
                )
            }
        }

        // Clean Material 3 Dynamic Color Matching Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable {
                        onUpdateSettings { it.copy(dynamicColorEnabled = !settings.dynamicColorEnabled) }
                    }
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ColorLens,
                        contentDescription = strings.dynamicColorTitle,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.dynamicColorTitle, style = MaterialTheme.typography.titleSmall)
                        Text(
                            strings.dynamicColorDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = settings.dynamicColorEnabled,
                    onCheckedChange = { checked ->
                        onUpdateSettings { it.copy(dynamicColorEnabled = checked) }
                    },
                    modifier = Modifier.testTag("settings_dynamic_color_switch")
                )
            }
        }

        // DiscForge v2 (Beta) Channel Program Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable {
                            onUpdateSettings { it.copy(betaV2FeaturesEnabled = !settings.betaV2FeaturesEnabled) }
                        },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Science,
                            contentDescription = "DiscForge v2 Beta Program",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("DiscForge v2 Beta Lab", style = MaterialTheme.typography.titleSmall)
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
                            Text(
                                "Enable preview v2 tools (ISO Diff, Multi-Volume Splitter/Rejoiner, and Archival Manifests) on the Dashboard.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = settings.betaV2FeaturesEnabled,
                        onCheckedChange = { checked ->
                            onUpdateSettings { it.copy(betaV2FeaturesEnabled = checked) }
                        },
                        modifier = Modifier.testTag("settings_v2_beta_switch")
                    )
                }
                if (settings.betaV2FeaturesEnabled) {
                    FilledTonalButton(
                        onClick = onOpenV2BetaLab,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_open_v2_beta_button")
                    ) {
                        Icon(Icons.Filled.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Open DiscForge v2 (Beta) Lab")
                    }
                }
            }
        }

        HorizontalDivider()
        Text(strings.authoringDefaults, style = MaterialTheme.typography.titleMedium)

        FileSystemPreset.entries.forEach { preset ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onUpdateSettings { it.copy(defaultFileSystemPreset = preset) } }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = settings.defaultFileSystemPreset == preset,
                    onClick = { onUpdateSettings { it.copy(defaultFileSystemPreset = preset) } }
                )
                Text(preset.displayName, style = MaterialTheme.typography.bodyMedium)
            }
        }

        HorizontalDivider()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(strings.preserveLegacyVcdTitle, style = MaterialTheme.typography.titleSmall)
                Text(
                    strings.preserveLegacyVcdDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = settings.preserveLegacyVcdFiles,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(preserveLegacyVcdFiles = checked) } }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(strings.verifyIntegrityTitle, style = MaterialTheme.typography.titleSmall)
                Text(
                    strings.verifyIntegrityDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = settings.verifyAfterWrite,
                onCheckedChange = { checked -> onUpdateSettings { it.copy(verifyAfterWrite = checked) } },
                modifier = Modifier.testTag("verify_after_write_switch")
            )
        }

        HorizontalDivider()
        FilledTonalButton(
            onClick = onOpenAbout,
            modifier = Modifier.fillMaxWidth().testTag("settings_open_about_button")
        ) {
            Icon(Icons.Filled.Info, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(strings.aboutButton)
        }

        HorizontalDivider()
        Text(strings.legalSectionTitle, style = MaterialTheme.typography.titleMedium)
        OutlinedButton(
            onClick = onOpenLicense,
            modifier = Modifier.fillMaxWidth().testTag("settings_license_button")
        ) {
            Icon(Icons.Filled.Gavel, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(strings.appLicense)
        }
        OutlinedButton(
            onClick = onOpenOpenSourceLicenses,
            modifier = Modifier.fillMaxWidth().testTag("settings_oss_licenses_button")
        ) {
            Icon(Icons.Filled.Code, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(strings.ossLicenses)
        }
        OutlinedButton(
            onClick = onOpenPrivacyPolicy,
            modifier = Modifier.fillMaxWidth().testTag("settings_privacy_policy_button")
        ) {
            Icon(Icons.Filled.PrivacyTip, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(strings.privacyPolicy)
        }
    }

    if (showLanguageDialog) {
        val filteredLanguages = remember(languageSearchQuery) {
            val q = languageSearchQuery.trim()
            if (q.isEmpty()) AppLanguage.entries
            else AppLanguage.entries.filter { lang ->
                lang.englishName.contains(q, ignoreCase = true) ||
                    lang.nativeName.contains(q, ignoreCase = true) ||
                    lang.code.contains(q, ignoreCase = true)
            }
        }
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            modifier = Modifier.testTag("language_picker_dialog"),
            icon = {
                Icon(
                    imageVector = Icons.Filled.Language,
                    contentDescription = strings.selectLanguageTitle,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text(strings.selectLanguageTitle) },
            text = {
                ApplyWindowBackdropBlur()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = languageSearchQuery,
                        onValueChange = { languageSearchQuery = it },
                        placeholder = { Text(strings.searchLanguagesHint) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (languageSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { languageSearchQuery = "" }) {
                                    Icon(Icons.Filled.Clear, contentDescription = strings.clearButton)
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("language_search_input")
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        items(filteredLanguages, key = { it.code }) { lang ->
                            val isSelected = selectedLanguage == lang
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("lang_option_${lang.code}")
                                    .clickable {
                                        onUpdateSettings { it.copy(languageCode = lang.code) }
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            runCatching {
                                                val lm = context.getSystemService(LocaleManager::class.java)
                                                lm?.applicationLocales = if (lang == AppLanguage.SYSTEM) {
                                                    LocaleList.getEmptyLocaleList()
                                                } else {
                                                    LocaleList.forLanguageTags(lang.bcp47Tag)
                                                }
                                            }
                                        }
                                        showLanguageDialog = false
                                    }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = if (lang == AppLanguage.SYSTEM) strings.systemDefault else lang.nativeName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (lang.isRtl) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(
                                                    text = "RTL",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = if (lang == AppLanguage.SYSTEM) {
                                            resolvedSystemLanguage.nativeName
                                        } else {
                                            lang.englishName
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = strings.activeChip,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showLanguageDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(strings.close)
                }
            }
        )
    }
}

@Composable
fun AboutScreen(
    onOpenV2BetaLab: () -> Unit = {},
    onOpenHelpGuide: (HelpCategory?) -> Unit = {},
    onOpenLicense: () -> Unit = {},
    onOpenOpenSourceLicenses: () -> Unit = {},
    onOpenPrivacyPolicy: () -> Unit = {}
) {
    val uriHandler = LocalUriHandler.current
    val strings = LocalAppStrings.current

    val socialLinks = listOf(
        SocialLinkItem(
            platform = "YouTube",
            subtitle = "m.youtube.com/@csjarchive",
            url = "https://m.youtube.com/@csjarchive",
            icon = Icons.Filled.PlayCircle,
            testTag = "social_youtube"
        ),
        SocialLinkItem(
            platform = "Discord Server",
            subtitle = "discord.gg/mB2n8tQGCq",
            url = "https://discord.gg/mB2n8tQGCq",
            icon = Icons.Filled.Forum,
            testTag = "social_discord"
        ),
        SocialLinkItem(
            platform = "DeviantArt",
            subtitle = "deviantart.com/riziqmaulana",
            url = "https://deviantart.com/riziqmaulana",
            icon = Icons.Filled.Palette,
            testTag = "social_deviantart"
        ),
        SocialLinkItem(
            platform = "Internet Archive",
            subtitle = "archive.org/details/@riziq_maulana",
            url = "https://archive.org/details/@riziq_maulana",
            icon = Icons.Filled.Archive,
            testTag = "social_archive"
        ),
        SocialLinkItem(
            platform = "GitHub",
            subtitle = "github.com/CSJ486/",
            url = "https://github.com/CSJ486/",
            icon = Icons.Filled.Code,
            testTag = "social_github"
        )
    )

    val matrix = listOf(
        Triple("ISO 9660 (Levels 1, 2, 3 >4GB)", "Implemented & Tested", true),
        Triple("Joliet Unicode Extension (UCS-2BE)", "Implemented & Tested", true),
        Triple("Rock Ridge POSIX (SUSP/NM/PX/TF)", "Implemented & Tested", true),
        Triple("El Torito Bootable Catalog & Image", "Implemented & Tested", true),
        Triple("UDF 1.02 / 1.50 / 2.00 / 2.01 / 2.50 / 2.60", "Implemented & Tested", true),
        Triple("Hybrid & Bridge (ISO+Joliet+UDF)", "Implemented & Tested", true),
        Triple("BIN / CUE Raw 2352-byte Output", "Implemented & Tested", true),
        Triple("Audio Converter Pro (Built-in Native FFmpeg .so)", "Implemented & Tested", true),
        Triple("ISO / Disc Image Compare (Diff) [v2 Beta]", "Beta Preview", false),
        Triple("Multi-Volume Splitter & Rejoiner [v2 Beta]", "Beta Preview", false),
        Triple("Archival Manifests (SFV/SHA-256/JSON/CSV) [v2 Beta]", "Beta Preview", false),
        Triple("VCD 2.0 Archive + INFO/ENTRIES Authoring", "Folder Layout + Control Data", false),
        Triple("DVD-Video (VIDEO_TS / AUDIO_TS Bridge)", "Folder Template (Import IFO/VOB)", false),
        Triple("Direct Hardware Optical Burner Drive", "Not Supported on Android API", false)
    )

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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(strings.aboutTitle, style = MaterialTheme.typography.headlineSmall)
            Surface(
                color = LaserWarning.copy(alpha = 0.22f),
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = "v2 BETA",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = LaserWarning,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Text(
            "DiscForge v2 (Beta) is a native offline Android optical disc authoring engine built with Kotlin, Jetpack Compose, Storage Access Framework, native FFmpeg audio codecs, and deterministic streaming sector pipelines.",
            style = MaterialTheme.typography.bodyMedium
        )
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Application ID: ${BuildConfig.APPLICATION_ID}", style = MaterialTheme.typography.labelMedium)
                        Text(
                            "Version: ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = LaserWarning.copy(alpha = 0.20f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "BETA CHANNEL",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = LaserWarning,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    "This release is a DiscForge v2 Beta preview. Core v1 authoring and conversion engines remain production-stable while new v2 Beta Lab tools are actively evolving.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilledTonalButton(
                    onClick = onOpenV2BetaLab,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("about_open_v2_beta_button")
                ) {
                    Icon(Icons.Filled.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Explore DiscForge v2 (Beta) Lab")
                }
            }
        }

        val helpStrings = strings.helpGuide
        val topicCount = HelpGuideRepository.allTopics.size
        Text(
            helpStrings.aboutHelpSectionTitle,
            style = MaterialTheme.typography.titleMedium
        )
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.68f)
            ),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = helpStrings.titleHelpGuide,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(10.dp).size(24.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = String.format(Locale.getDefault(), helpStrings.aboutHelpCardTitleFormat, topicCount),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = helpStrings.aboutHelpCardDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }

                Button(
                    onClick = { onOpenHelpGuide(null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("about_open_help_guide_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(String.format(Locale.getDefault(), helpStrings.aboutHelpOpenButtonFormat, topicCount))
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.14f)
                )

                Text(
                    text = helpStrings.aboutHelpBrowseByChapter,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )

                val categoryRows = remember { HelpCategory.entries.chunked(2) }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    categoryRows.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { cat ->
                                val shortCat = helpStrings.categoryShortTitle(cat)
                                Surface(
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                        .testTag("about_help_cat_${cat.name.lowercase()}")
                                        .clickable { onOpenHelpGuide(cat) }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = cat.icon,
                                            contentDescription = shortCat,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = shortCat,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = String.format(Locale.getDefault(), helpStrings.aboutHelpTopicsRangeFormat, cat.rangeLabel),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        Text(strings.creatorTitle, style = MaterialTheme.typography.titleMedium)
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = strings.creatorTitle,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(10.dp).size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "RiziqMaulana",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "AKA CSJArchive, CSJA, and CSJ486",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Text(strings.followSocial, style = MaterialTheme.typography.titleMedium)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                socialLinks.forEachIndexed { index, item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(item.testTag)
                            .clickable {
                                runCatching { uriHandler.openUri(item.url) }
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.platform,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.platform,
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
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open ${item.platform}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (index < socialLinks.lastIndex) {
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 14.dp))
                    }
                }
            }
        }

        Text("Format Compatibility Matrix", style = MaterialTheme.typography.titleMedium)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                matrix.forEach { (format, status, full) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(format, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.55f))
                        Text(
                            status,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (full) LaserSuccess else LaserWarning,
                            modifier = Modifier.weight(0.45f)
                        )
                    }
                }
            }
        }

        Text("App Legal & Privacy", style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onOpenLicense,
                modifier = Modifier.weight(1f).testTag("about_license_button")
            ) {
                Text("License", maxLines = 1)
            }
            OutlinedButton(
                onClick = onOpenOpenSourceLicenses,
                modifier = Modifier.weight(1f).testTag("about_oss_button")
            ) {
                Text("OSS Notices", maxLines = 1)
            }
            OutlinedButton(
                onClick = onOpenPrivacyPolicy,
                modifier = Modifier.weight(1f).testTag("about_privacy_button")
            ) {
                Text("Privacy", maxLines = 1)
            }
        }
    }
}

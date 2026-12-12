package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.theme.LocalContentBarPadding

@Composable
fun LicenseScreen() {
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
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Filled.Gavel, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("DiscForge App License", style = MaterialTheme.typography.headlineSmall)
        }
        Text(
            "End-User Application License Agreement for DiscForge (${BuildConfig.APPLICATION_ID})",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("1. Grant of License", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Copyright (c) 2026 RiziqMaulana (CSJ486 / CSJArchive). You are granted a personal, non-exclusive, royalty-free right to install and use the DiscForge Android application to author, inspect, convert, extract, and manage optical disc images (.iso, .bin/.cue, .mdf/.mds), floppy disk images (.img/.ima), and virtual disk files (.vhd) locally on your device.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text("2. Offline User Responsibility", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "All disc images, bootable floppy images, audio tracks, and archives authored or extracted using DiscForge remain entirely under your control on device storage. You are solely responsible for ensuring you possess the rights to any media, operating system installers, or bootloaders you package into disc images.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text("3. Warranty Disclaimer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "THE DISCFORGE APPLICATION IS PROVIDED \"AS IS\", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE, AND NON-INFRINGEMENT. ALWAYS VERIFY CRITICAL BOOTABLE OR ARCHIVAL IMAGES BEFORE DEPLOYMENT.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
fun OpenSourceLicensesScreen() {
    val uriHandler = LocalUriHandler.current
    val components = listOf(
        Triple(
            "DiscUtils Concepts & Optical/Disk Format Utilities",
            "MIT License • https://github.com/DiscUtils/DiscUtils",
            "DiscForge's DiscUtils Toolkit integrates design concepts for MBR, FAT12/FAT16/FAT32 BPB, ISO 9660, Joliet, El Torito, UDF, and Microsoft Fixed VHD footer inspection and sector math."
        ),
        Triple(
            "AndroidX, Jetpack Compose & Material 3",
            "Apache License 2.0",
            "Used for declarative UI components, Navigation Compose, WindowInsets edge-to-edge rendering, DataStore preferences, and DocumentFile SAF storage access."
        ),
        Triple(
            "Kotlin Standard Library & Kotlinx Coroutines",
            "Apache License 2.0",
            "Used for asynchronous streaming sector writers, audio/video image conversion pipelines, and structured concurrency."
        ),
        Triple(
            "ECMA-119, OSTA UDF, El Torito, Red Book & RFC 9639",
            "Open Industry Format Specifications",
            "Used natively in pure Kotlin by DiscForge for offline ISO/UDF mastering, El Torito bootable discs, and lossless WAV / FLAC Audio CD ripping."
        )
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
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Filled.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Open Source Licenses", style = MaterialTheme.typography.headlineSmall)
        }
        Text(
            "Third-party libraries, specifications, and open-source notices included inside the DiscForge Android application.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("open_discutils_github_card")
                .clickable { runCatching { uriHandler.openUri("https://github.com/DiscUtils/DiscUtils") } },
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("DiscUtils Project on GitHub", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("github.com/DiscUtils/DiscUtils", style = MaterialTheme.typography.bodySmall)
                }
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open DiscUtils GitHub")
            }
        }

        components.forEach { (name, license, desc) ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(license, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun PrivacyPolicyScreen() {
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
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Filled.PrivacyTip, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("App Privacy Policy", style = MaterialTheme.typography.headlineSmall)
        }
        Text(
            "Effective for the DiscForge Android application (${BuildConfig.APPLICATION_ID})",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("100% Offline & Zero Tracking", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Text(
                    "DiscForge does NOT collect, transmit, sell, or share any personal data, analytics, crash telemetry, advertising identifiers, or user file contents to any external server.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text("Storage Access Framework (SAF) Permissions", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "DiscForge accesses only the specific files, folders, and output destinations you explicitly pick via Android's system file picker. Persistent URI grants are stored locally on your device so authored projects can read source files without unnecessary copies.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text("Local Preferences & Cache", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "App settings (theme mode, default authoring profile, and notification preferences) are stored solely in private app DataStore storage. Temporary files used during compressed boot image (.imz) unpacking or audio transcoding live in app cache storage and are cleaned up automatically.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text("External Links", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Optional creator social links and open-source repository links in About/Licenses open your device browser only when you tap them.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

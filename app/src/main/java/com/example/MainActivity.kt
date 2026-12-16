package com.example

import android.Manifest
import android.app.LocaleManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.LocaleList
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.engine.AudioCdEngine
import com.example.i18n.AppLocalization
import com.example.i18n.LocalAppStrings
import com.example.model.*
import com.example.service.DiscNotificationHelper
import com.example.storage.SafDocumentHelper
import com.example.ui.components.ChecksumCalculatorDialog
import com.example.ui.components.ImageBuildProgressDialog
import com.example.ui.screens.*
import com.example.ui.theme.BackdropCaptureState
import com.example.ui.theme.DiscForgeTheme
import com.example.ui.theme.LocalBackdropCapture
import com.example.ui.theme.LocalContentBarPadding
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.TranslucentBlurAppBarSurface
import com.example.ui.theme.TranslucentBlurFullscreenOverlay
import com.example.ui.viewmodel.AppDestination
import com.example.ui.viewmodel.BinCueToolsViewModel
import com.example.ui.viewmodel.DiscForgeV2BetaViewModel
import com.example.ui.viewmodel.DiscForgeViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DiscNotificationHelper.ensureChannels(this)

        enableEdgeToEdge()
        setContent {
            val viewModel: DiscForgeViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val isDark = when (settings.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }

            DisposableEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                )
                onDispose {}
            }

            val (effectiveLanguage, appStrings) = remember(settings.languageCode) {
                AppLocalization.resolve(settings.languageCode)
            }
            val layoutDirection = if (effectiveLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

            CompositionLocalProvider(
                LocalAppStrings provides appStrings,
                LocalLayoutDirection provides layoutDirection
            ) {
                DiscForgeTheme(
                    themeMode = settings.themeMode,
                    dynamicColor = settings.dynamicColorEnabled
                ) {
                    DiscForgeApp(
                        viewModel = viewModel,
                        incomingUri = intent?.data
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscForgeApp(
    viewModel: DiscForgeViewModel,
    incomingUri: Uri?
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppDestination.DASHBOARD.route

    val projectState by viewModel.projectState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val buildProgress by viewModel.buildProgress.collectAsStateWithLifecycle()
    val isBuildDialogMinimized by viewModel.isBuildDialogMinimized.collectAsStateWithLifecycle()
    val inspectedImage by viewModel.inspectedImage.collectAsStateWithLifecycle()
    val isInspecting by viewModel.isInspecting.collectAsStateWithLifecycle()
    val explorerStatus by viewModel.explorerStatus.collectAsStateWithLifecycle()
    val extractionProgress by viewModel.extractionProgress.collectAsStateWithLifecycle()
    val explorerTaskProgress by viewModel.explorerTaskProgress.collectAsStateWithLifecycle()
    val checksumResult by viewModel.checksumResult.collectAsStateWithLifecycle()
    val isComputingChecksums by viewModel.isComputingChecksums.collectAsStateWithLifecycle()
    val processingMessage by viewModel.processingMessage.collectAsStateWithLifecycle()
    val fileConflictPrompt by viewModel.fileConflictPrompt.collectAsStateWithLifecycle()
    val audioPreviewState by viewModel.audioPreviewState.collectAsStateWithLifecycle()

    val floppyFiles by viewModel.floppyFiles.collectAsStateWithLifecycle()
    val floppyStatus by viewModel.floppyStatus.collectAsStateWithLifecycle()
    val converterSourceFilename by viewModel.converterSourceFilename.collectAsStateWithLifecycle()
    val converterSourceBytes by viewModel.converterSourceBytes.collectAsStateWithLifecycle()
    val converterDetectedLayout by viewModel.converterDetectedLayout.collectAsStateWithLifecycle()
    val converterDescriptorFilename by viewModel.converterDescriptorFilename.collectAsStateWithLifecycle()
    val converterParsedSheet by viewModel.converterParsedSheet.collectAsStateWithLifecycle()
    val converterOptions by viewModel.converterOptions.collectAsStateWithLifecycle()
    val converterLastReport by viewModel.converterLastReport.collectAsStateWithLifecycle()
    val converterLastOutputUri by viewModel.converterLastOutputUri.collectAsStateWithLifecycle()
    val converterProgress by viewModel.converterProgress.collectAsStateWithLifecycle()
    val converterIsConverting by viewModel.converterIsConverting.collectAsStateWithLifecycle()
    val converterStatus by viewModel.converterStatus.collectAsStateWithLifecycle()
    val discUtilsAnalysis by viewModel.discUtilsAnalysis.collectAsStateWithLifecycle()
    val discUtilsSectorLba by viewModel.discUtilsSectorLba.collectAsStateWithLifecycle()
    val discUtilsSectorHex by viewModel.discUtilsSectorHex.collectAsStateWithLifecycle()
    val discUtilsStatus by viewModel.discUtilsStatus.collectAsStateWithLifecycle()

    val lastGeneratedImageInfo by viewModel.lastGeneratedImageInfo.collectAsStateWithLifecycle()
    val dialogChecksumFilename by viewModel.dialogChecksumFilename.collectAsStateWithLifecycle()
    val dialogChecksumResult by viewModel.dialogChecksumResult.collectAsStateWithLifecycle()
    val isComputingDialogChecksums by viewModel.isComputingDialogChecksums.collectAsStateWithLifecycle()
    val dialogChecksumError by viewModel.dialogChecksumError.collectAsStateWithLifecycle()

    val proAudioSourceMeta by viewModel.proAudioSourceMeta.collectAsStateWithLifecycle()
    val proAudioOptions by viewModel.proAudioOptions.collectAsStateWithLifecycle()
    val proAudioIsProbing by viewModel.proAudioIsProbing.collectAsStateWithLifecycle()
    val proAudioIsConverting by viewModel.proAudioIsConverting.collectAsStateWithLifecycle()
    val proAudioProgress by viewModel.proAudioProgress.collectAsStateWithLifecycle()
    val proAudioStage by viewModel.proAudioStage.collectAsStateWithLifecycle()
    val proAudioIsPlayingPreview by viewModel.proAudioIsPlayingPreview.collectAsStateWithLifecycle()
    val proAudioPreviewProgress by viewModel.proAudioPreviewProgress.collectAsStateWithLifecycle()
    val proAudioPreviewPositionMs by viewModel.proAudioPreviewPositionMs.collectAsStateWithLifecycle()
    val proAudioLastReport by viewModel.proAudioLastReport.collectAsStateWithLifecycle()
    val proAudioStatus by viewModel.proAudioStatus.collectAsStateWithLifecycle()
    val proAudioFfmpegStatus by viewModel.proAudioFfmpegStatus.collectAsStateWithLifecycle()

    val importedCdgLyrics by viewModel.importedCdgLyrics.collectAsStateWithLifecycle()

    val v2BetaViewModel: DiscForgeV2BetaViewModel = viewModel()
    val v2BetaUiState by v2BetaViewModel.uiState.collectAsStateWithLifecycle()
    var pendingV2RejoinFilename by remember { mutableStateOf("rejoined_disc.iso") }
    var pendingV2PatchedFilename by remember { mutableStateOf("patched_disc.iso") }

    val binCueToolsViewModel: BinCueToolsViewModel = viewModel()
    val binCueToolsState by binCueToolsViewModel.uiState.collectAsStateWithLifecycle()

    val requestNotificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !DiscNotificationHelper.hasNotificationPermission(context)) {
            requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    var pendingBinUri by remember { mutableStateOf<Uri?>(null) }
    var pendingBinDisplayName by remember { mutableStateOf("disc_image.bin") }
    var pendingExtractEntry by remember { mutableStateOf<InspectedDiscEntry?>(null) }
    var pendingExtractFolderPrefix by remember { mutableStateOf<String?>(null) }
    var pendingExtractSelectedPaths by remember { mutableStateOf<Set<String>?>(null) }
    var pendingExtractZipFolderPrefix by remember { mutableStateOf<String?>(null) }
    var pendingExtractZipSelectedPaths by remember { mutableStateOf<Set<String>?>(null) }
    var pendingWavSourceFile by remember { mutableStateOf<DiscFile?>(null) }
    var pendingRipTrack by remember { mutableStateOf<InspectedAudioTrack?>(null) }
    var pendingRipFormat by remember { mutableStateOf(AudioRipFormat.WAV) }
    var pendingRipAllFormat by remember { mutableStateOf(AudioRipFormat.WAV) }
    var pendingRipAllCreateM3u by remember { mutableStateOf(true) }
    var pendingRipSelectedTracks by remember { mutableStateOf<Set<Int>?>(null) }
    var pendingRipZipFormat by remember { mutableStateOf(AudioRipFormat.WAV) }
    var pendingRipZipCreateM3u by remember { mutableStateOf(true) }
    var pendingRipZipSelectedTracks by remember { mutableStateOf<Set<Int>?>(null) }
    var pendingTargetCueFileIndex by remember { mutableStateOf<Int?>(null) }
    var pendingTargetCueBinFilename by remember { mutableStateOf<String?>(null) }

    var pendingFloppyParams by remember {
        mutableStateOf<FloppyExportRequest?>(null)
    }
    var pendingConvertFormat by remember { mutableStateOf(DiscConvertFormat.ISO) }
    var pendingConvertPrimaryUri by remember { mutableStateOf<Uri?>(null) }
    var pendingConvertPrimaryName by remember { mutableStateOf("converted.bin") }

    var showChecksumDialog by remember { mutableStateOf(false) }
    var pendingProAudioFormat by remember { mutableStateOf(AudioProOutputFormat.WAV_16) }
    var pendingExportCdgBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingExportCdgLabel by remember { mutableStateOf("track.cdg") }
    var pendingExportLrcBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingExportLrcLabel by remember { mutableStateOf("track.lrc") }
    var pendingHelpGuideCategory by remember { mutableStateOf<HelpCategory?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(incomingUri) {
        if (incomingUri != null) {
            viewModel.openAndInspectIso(incomingUri)
            navController.navigate(AppDestination.EXPLORER.route)
        }
    }

    LaunchedEffect(projectState.statusBanner) {
        projectState.statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    fun switchPrimaryTab(dest: AppDestination) {
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openScreen(dest: AppDestination) {
        navController.navigate(dest.route) {
            launchSingleTop = true
        }
    }

    // SAF Launchers
    val addFilesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.addFilesFromUris(uris)
    }

    val addAudioFilesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.addAudioTracksFromUris(uris)
    }

    val addFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) viewModel.importFolderFromTreeUri(treeUri)
    }

    val pickBootImageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.setBootImageUri(uri)
    }

    val pickSecondaryEfiBootLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.setSecondaryEfiBootImageUri(uri)
    }

    val openIsoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.openAndInspectIso(uri)
            switchPrimaryTab(AppDestination.EXPLORER)
        }
    }

    val createIsoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/x-iso9660-image")
    ) { uri ->
        if (uri != null) {
            val resolvedName = SafDocumentHelper.resolveDisplayName(context, uri)
                ?.takeIf { it.isNotBlank() }
                ?: (projectState.suggestedOutputBaseName() + ".iso")
            viewModel.startImageCreation(outputUri = uri, binDisplayName = resolvedName)
        }
    }

    val createArchiveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            val ext = projectState.fsConfig.outputFormat.extension
            val resolvedName = SafDocumentHelper.resolveDisplayName(context, uri)
                ?.takeIf { it.isNotBlank() }
                ?: (projectState.suggestedOutputBaseName() + ".$ext")
            viewModel.startImageCreation(outputUri = uri, binDisplayName = resolvedName)
        }
    }

    val createCueLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { cueUri ->
        val binUri = pendingBinUri
        val actualBinName = pendingBinDisplayName
        pendingBinUri = null
        if (binUri != null) {
            viewModel.startImageCreation(outputUri = binUri, cueUri = cueUri, binDisplayName = actualBinName)
        }
    }

    val createBinLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { binUri ->
        if (binUri != null) {
            val fmt = projectState.fsConfig.outputFormat
            val resolvedName = SafDocumentHelper.resolveDisplayName(context, binUri)
                ?.takeIf { it.isNotBlank() }
                ?: (projectState.suggestedOutputBaseName() + ".${fmt.extension}")
            pendingBinUri = binUri
            pendingBinDisplayName = resolvedName
            val sidecarExt = fmt.sidecarExtension ?: "cue"
            val sidecarName = resolvedName.substringBeforeLast('.') + ".$sidecarExt"
            createCueLauncher.launch(sidecarName)
        }
    }

    val extractFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { destUri ->
        val entry = pendingExtractEntry
        pendingExtractEntry = null
        if (destUri != null && entry != null) {
            viewModel.extractSingleFile(entry, destUri)
        }
    }

    val extractTreeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        val prefix = pendingExtractFolderPrefix
        val selected = pendingExtractSelectedPaths
        pendingExtractFolderPrefix = null
        pendingExtractSelectedPaths = null
        if (treeUri != null) {
            viewModel.extractAllToTree(treeUri, prefix, selected)
        }
    }

    val extractZipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { destUri ->
        val prefix = pendingExtractZipFolderPrefix
        val selected = pendingExtractZipSelectedPaths
        pendingExtractZipFolderPrefix = null
        pendingExtractZipSelectedPaths = null
        if (destUri != null) {
            viewModel.extractEntriesToZip(destUri, prefix, selected)
        }
    }

    val exportWavLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("audio/wav")
    ) { destUri ->
        val srcFile = pendingWavSourceFile
        pendingWavSourceFile = null
        if (destUri != null && srcFile != null) {
            viewModel.convertAudioFileToWav(srcFile, destUri)
        }
    }

    val loadCueLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.loadCueFileFromUri(uri)
        }
    }

    val saveCueLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            viewModel.saveCueFileToUri(uri)
        }
    }

    // Explorer CUE / BIN & Audio CD Ripper Launchers
    val openCueForExplorerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.openCueSheetForExplorer(uri)
    }

    val locateBinForCueLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val fileIdx = pendingTargetCueFileIndex
        val expectedName = pendingTargetCueBinFilename
        pendingTargetCueFileIndex = null
        pendingTargetCueBinFilename = null
        if (uri != null) {
            viewModel.locateAudioBinsForExplorer(
                binUris = listOf(uri),
                targetFileIndex = fileIdx,
                targetExpectedFilename = expectedName
            )
        }
    }

    val locateMultipleBinsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.locateAudioBinsForExplorer(uris)
        }
    }

    val autoMatchBinFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.locateAudioBinsFromFolderTree(treeUri)
        }
    }

    val ripSingleTrackLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("audio/*")
    ) { destUri ->
        val track = pendingRipTrack
        val format = pendingRipFormat
        pendingRipTrack = null
        if (destUri != null && track != null) {
            viewModel.ripSingleAudioTrack(track, format, destUri)
        }
    }

    val ripAllTreeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        val format = pendingRipAllFormat
        val includeM3u = pendingRipAllCreateM3u
        val selectedTracks = pendingRipSelectedTracks
        pendingRipSelectedTracks = null
        if (treeUri != null) {
            viewModel.ripAllAudioTracksToTree(format, treeUri, includeM3u, selectedTracks)
        }
    }

    val ripTracksZipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { destUri ->
        val format = pendingRipZipFormat
        val includeM3u = pendingRipZipCreateM3u
        val selectedTracks = pendingRipZipSelectedTracks
        pendingRipZipSelectedTracks = null
        if (destUri != null) {
            viewModel.ripAudioTracksToZip(format, destUri, includeM3u, selectedTracks)
        }
    }

    // Floppy Creator Launchers
    val floppyAddFilesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.addFloppyFiles(uris)
    }

    val exportFloppyImgLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { destUri ->
        val req = pendingFloppyParams
        pendingFloppyParams = null
        if (destUri != null && req != null) {
            viewModel.exportFloppyImg(
                preset = req.preset,
                tracks = req.tracks,
                heads = req.heads,
                spt = req.spt,
                volumeLabel = req.volumeLabel,
                oemName = req.oemName,
                writeBootStub = req.writeBootStub,
                destUri = destUri
            )
        }
    }

    // CDs Converter Launchers
    val pickConverterSourceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.pickConverterSourceUri(uri)
    }

    val pickConverterDescriptorLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.pickConverterDescriptorUri(uri)
    }

    val convertSidecarOutputLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { sidecarUri ->
        val primaryUri = pendingConvertPrimaryUri
        val fmt = pendingConvertFormat
        val primaryName = pendingConvertPrimaryName
        pendingConvertPrimaryUri = null
        val sidecarName = sidecarUri?.let { SafDocumentHelper.resolveDisplayName(context, it) }
        if (primaryUri != null) {
            viewModel.convertOpticalImage(fmt, primaryUri, sidecarUri, primaryName, sidecarName)
        }
    }

    val convertPrimaryOutputLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { primaryUri ->
        if (primaryUri != null) {
            val fmt = pendingConvertFormat
            val resolvedPrimary = SafDocumentHelper.resolveDisplayName(context, primaryUri)
                ?.takeIf { it.isNotBlank() }
                ?: ("converted." + fmt.extension)
            val sidecarExt = fmt.sidecarExtension
            if (sidecarExt != null) {
                pendingConvertPrimaryUri = primaryUri
                pendingConvertPrimaryName = resolvedPrimary
                val sidecarName = resolvedPrimary.substringBeforeLast('.') + ".$sidecarExt"
                convertSidecarOutputLauncher.launch(sidecarName)
            } else {
                viewModel.convertOpticalImage(fmt, primaryUri, null, resolvedPrimary, null)
            }
        }
    }

    // DiscUtils Launchers
    val discUtilsOpenLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.openDiscUtilsUri(uri)
    }

    val discUtilsSector0Launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) viewModel.extractDiscUtilsSector0(uri)
    }

    val discUtilsVhdOutputLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) viewModel.convertDiscUtilsImgToVhd(uri)
    }

    val discUtilsImgOutputLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) viewModel.convertDiscUtilsVhdToImg(uri)
    }

    // Dashboard MD5/SHA-256 Checksum Dialog Picker
    val pickChecksumFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.computeDialogChecksumsForUri(uri)
    }

    // Audio Converter Pro Launchers
    val proAudioPickLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.pickProAudioSource(uri)
    }

    val proAudioSaveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { destUri ->
        if (destUri != null) {
            val fmt = pendingProAudioFormat
            val stem = (proAudioSourceMeta?.filename?.substringBeforeLast('.') ?: "audio_output")
                .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                .ifBlank { "audio_output" }
            val resolvedName = SafDocumentHelper.resolveDisplayName(context, destUri)
                ?.takeIf { it.isNotBlank() }
                ?: "$stem.${fmt.extension}"
            viewModel.convertProAudioToUri(destUri, resolvedName)
        }
    }

    // CD+G Lyrics Import / Export Launchers
    val importCdgLyricsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importCdgLyricsFileFromUri(uri)
    }

    val exportCdgBinaryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val bytes = pendingExportCdgBytes
        val label = pendingExportCdgLabel
        pendingExportCdgBytes = null
        if (uri != null && bytes != null) {
            viewModel.writeBytesToSafUri(uri, bytes, label)
        }
    }

    val exportLrcTextLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val bytes = pendingExportLrcBytes
        val label = pendingExportLrcLabel
        pendingExportLrcBytes = null
        if (uri != null && bytes != null) {
            viewModel.writeBytesToSafUri(uri, bytes, label)
        }
    }

    // DiscForge v2 (Beta) Lab Launchers
    val v2DiffPickALauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) v2BetaViewModel.pickDiffImageA(uri)
    }

    val v2DiffPickBLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) v2BetaViewModel.pickDiffImageB(uri)
    }

    val v2DiffExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) v2BetaViewModel.exportDiffReportToUri(uri)
    }

    val v2SplitPickSourceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) v2BetaViewModel.pickSplitSource(uri)
    }

    val v2SplitTreeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) v2BetaViewModel.splitSourceIntoTreeUri(treeUri)
    }

    val v2RejoinPickPartsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) v2BetaViewModel.pickRejoinParts(uris)
    }

    val v2RejoinSaveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { destUri ->
        if (destUri != null) {
            val resolvedName = SafDocumentHelper.resolveDisplayName(context, destUri)
                ?.takeIf { it.isNotBlank() }
                ?: pendingV2RejoinFilename
            v2BetaViewModel.rejoinPartsToUri(destUri, resolvedName)
        }
    }

    val v2ManifestPickSourceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) v2BetaViewModel.pickManifestSource(uri)
    }

    val v2ManifestExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        if (uri != null) v2BetaViewModel.exportManifestToUri(uri)
    }

    val v2PatchPickSourceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) v2BetaViewModel.pickPatchSource(uri)
    }

    val v2PatchSaveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { destUri ->
        if (destUri != null) {
            val resolvedName = SafDocumentHelper.resolveDisplayName(context, destUri)
                ?.takeIf { it.isNotBlank() }
                ?: pendingV2PatchedFilename
            v2BetaViewModel.savePatchedIsoToUri(destUri, resolvedName)
        }
    }

    val v2ScanPickSourceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) v2BetaViewModel.pickScanSource(uri)
    }

    val v2ScanExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) v2BetaViewModel.exportSurfaceScanReportToUri(uri)
    }

    // Multi-BIN Merge & CUE Tools SAF Launchers
    val mergeCuePickLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) binCueToolsViewModel.loadMergeCueUri(uri)
    }

    val mergeBinsPickLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) binCueToolsViewModel.pickMergeBinUris(uris)
    }

    val mergeFolderTreeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) binCueToolsViewModel.autoMatchMergeFolderTree(treeUri)
    }

    val mergeSaveCueLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { destCueUri ->
        if (destCueUri != null) binCueToolsViewModel.savePendingMergedCueToUri(destCueUri)
    }

    val mergeSaveBinLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { destBinUri ->
        if (destBinUri != null) {
            binCueToolsViewModel.mergeBinsToSafUri(destBinUri) { suggestedCueName, _ ->
                mergeSaveCueLauncher.launch(suggestedCueName)
            }
        }
    }

    val cueToolGenBinLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) binCueToolsViewModel.generateCueFromBinaryUri(uri)
    }

    val cueToolLoadCueLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) binCueToolsViewModel.loadCueForRepairUri(uri)
    }

    val cueToolSaveCueLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { destUri ->
        if (destUri != null) binCueToolsViewModel.saveCueToolToUri(destUri)
    }

    val primaryNavItems = listOf(
        Triple(AppDestination.DASHBOARD, Icons.Filled.Dashboard, strings.navHome),
        Triple(AppDestination.AUTHOR, Icons.Filled.CreateNewFolder, strings.navAuthor),
        Triple(AppDestination.EXPLORER, Icons.Filled.FolderOpen, strings.navExplorer),
        Triple(AppDestination.TEMPLATES, Icons.Filled.ViewCarousel, strings.navTemplates),
        Triple(AppDestination.SETTINGS, Icons.Filled.Settings, strings.navSettings)
    )
    val primaryRoutes = remember { primaryNavItems.map { it.first.route }.toSet() }

    val isDarkTheme = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val density = LocalDensity.current
    val contentLayer = rememberGraphicsLayer()
    var contentOriginInWindow by remember { mutableStateOf(Offset.Zero) }
    val backdropCapture = remember(contentLayer) {
        BackdropCaptureState(
            layer = contentLayer,
            rootOriginProvider = { contentOriginInWindow }
        )
    }

    var topBarHeightPx by remember { mutableIntStateOf(0) }
    var bottomBarHeightPx by remember { mutableIntStateOf(0) }
    val statusBarTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val effectiveTopPadding = if (topBarHeightPx > 0) {
        with(density) { topBarHeightPx.toDp() }
    } else {
        statusBarTopDp + 64.dp
    }

    CompositionLocalProvider(LocalBackdropCapture provides backdropCapture) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            val isWideScreen = maxWidth >= 700.dp
            val effectiveBottomPadding = if (isWideScreen) {
                navBarBottomDp
            } else if (bottomBarHeightPx > 0) {
                with(density) { bottomBarHeightPx.toDp() }
            } else {
                navBarBottomDp + 80.dp
            }
            val barPadding = remember(effectiveTopPadding, effectiveBottomPadding) {
                PaddingValues(top = effectiveTopPadding, bottom = effectiveBottomPadding)
            }

            // Underlying scrollable content captured once per draw pass for live app-bar & overlay blur
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { coords ->
                        if (coords.isAttached) {
                            contentOriginInWindow = coords.positionInWindow()
                        }
                    }
                    .drawWithContent {
                        contentLayer.record {
                            this@drawWithContent.drawContent()
                        }
                        drawLayer(contentLayer)
                    }
            ) {
                CompositionLocalProvider(LocalContentBarPadding provides barPadding) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (isWideScreen) {
                            NavigationRail(
                                modifier = Modifier.padding(top = effectiveTopPadding),
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    primaryNavItems.forEach { (dest, icon, shortLabel) ->
                                        NavigationRailItem(
                                            selected = currentRoute == dest.route,
                                            onClick = { switchPrimaryTab(dest) },
                                            icon = { Icon(icon, contentDescription = shortLabel) },
                                            label = { Text(shortLabel) },
                                            modifier = Modifier.testTag("rail_${dest.route}")
                                        )
                                    }
                                }
                            }
                        }

                        NavHost(
                            navController = navController,
                            startDestination = AppDestination.DASHBOARD.route,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        ) {
                    composable(AppDestination.DASHBOARD.route) {
                        DashboardScreen(
                            projectState = projectState,
                            inspectedImage = inspectedImage,
                            isWideScreen = isWideScreen,
                            betaV2FeaturesEnabled = settings.betaV2FeaturesEnabled,
                            onNewDiscImage = {
                                viewModel.createNewBlankProject()
                                switchPrimaryTab(AppDestination.AUTHOR)
                            },
                            onOpenExistingIso = {
                                openIsoLauncher.launch(arrayOf("*/*"))
                            },
                            onExtractIso = {
                                if (inspectedImage == null) {
                                    openIsoLauncher.launch(arrayOf("*/*"))
                                } else {
                                    switchPrimaryTab(AppDestination.EXPLORER)
                                }
                            },
                            onOpenChecksumDialog = {
                                showChecksumDialog = true
                            },
                            onNavigate = { dest ->
                                if (dest.route in primaryRoutes) switchPrimaryTab(dest) else openScreen(dest)
                            }
                        )
                    }

                    composable(AppDestination.AUTHOR.route) {
                        AuthoringScreen(
                            state = projectState,
                            isWideScreen = isWideScreen,
                            onProjectNameChange = viewModel::updateProjectName,
                            onVolumeLabelChange = { lbl -> viewModel.updateMetadata { it.copy(volumeLabel = lbl) } },
                            onSystemIdChange = { id -> viewModel.updateMetadata { it.copy(systemId = id) } },
                            onPublisherIdChange = { id -> viewModel.updateMetadata { it.copy(publisherId = id) } },
                            onApplicationIdChange = { id -> viewModel.updateMetadata { it.copy(applicationId = id) } },
                            onSelectFsPreset = { preset ->
                                viewModel.updateFileSystemConfig {
                                    it.copy(
                                        preset = preset,
                                        includeJoliet = preset.hasJoliet,
                                        includeUdf = preset.hasUdf,
                                        udfRevision = if (preset.hasUdf) preset.defaultUdfRevision else it.udfRevision
                                    )
                                }
                            },
                            onSelectIsoLevel = { lvl -> viewModel.updateFileSystemConfig { it.copy(isoLevel = lvl) } },
                            onToggleJoliet = { on -> viewModel.updateFileSystemConfig { it.copy(includeJoliet = on) } },
                            onToggleRockRidge = { on -> viewModel.updateFileSystemConfig { it.copy(includeRockRidge = on) } },
                            onToggleUdf = { on -> viewModel.updateFileSystemConfig { it.copy(includeUdf = on) } },
                            onSelectUdfRevision = { rev -> viewModel.updateFileSystemConfig { it.copy(udfRevision = rev) } },
                            onSelectOutputFormat = { fmt -> viewModel.updateFileSystemConfig { it.copy(outputFormat = fmt) } },
                            onSelectIsoFilesystemOutput = viewModel::selectIsoFilesystemOutput,
                            onSelectSectorMode = { mode -> viewModel.updateFileSystemConfig { it.copy(sectorMode = mode) } },
                            onToggleCopyProtection = { on -> viewModel.updateFileSystemConfig { it.copy(copyProtectionEnabled = on) } },
                            onToggleLegacyVcdFiles = viewModel::togglePreserveLegacyVcdFiles,
                            onToggleBootable = { on -> viewModel.updateBootConfig { it.copy(enabled = on) } },
                            onSelectBootEmulation = { emu -> viewModel.updateBootConfig { it.copy(emulationType = emu) } },
                            onSelectBootPlatform = { plat -> viewModel.updateBootConfig { it.copy(platform = plat) } },
                            onToggleBootInfoTable = { on -> viewModel.updateBootConfig { it.copy(patchBootInfoTable = on) } },
                            onSectorsToLoadChange = { secs -> viewModel.updateBootConfig { it.copy(sectorsToLoad = secs) } },
                            onLoadSegmentChange = { seg -> viewModel.updateBootConfig { it.copy(loadSegment = seg) } },
                            onPickBootImage = { pickBootImageLauncher.launch(arrayOf("*/*")) },
                            onPickSecondaryEfiImage = { pickSecondaryEfiBootLauncher.launch(arrayOf("*/*")) },
                            onClearSecondaryEfiImage = viewModel::clearSecondaryEfiBootImage,
                            onNavigateFolder = viewModel::navigateToFolder,
                            onAddFilesClick = { addFilesLauncher.launch(arrayOf("*/*")) },
                            onAddAudioFilesClick = { addAudioFilesLauncher.launch(arrayOf("audio/*", "*/*")) },
                            onAddFolderClick = { addFolderLauncher.launch(null) },
                            onCreateNewFolder = viewModel::createNewFolder,
                            onRemoveEntry = viewModel::removeEntry,
                            onRenameEntry = viewModel::renameEntry,
                            onMoveEntry = viewModel::moveEntry,
                            onMoveEntryOrder = viewModel::moveEntryOrder,
                            onExportAudioAsWav = { discFile ->
                                pendingWavSourceFile = discFile
                                val wavName = discFile.name.substringBeforeLast('.').ifBlank { "audio_track" } + ".wav"
                                exportWavLauncher.launch(wavName)
                            },
                            onCueSheetChange = viewModel::updateCueSheetText,
                            onRegenerateCue = viewModel::regenerateCueSheetFromTracks,
                            onLoadCueFile = { loadCueLauncher.launch(arrayOf("*/*")) },
                            onSaveCueFile = {
                                val sidecarExt = projectState.fsConfig.outputFormat.sidecarExtension ?: "cue"
                                val sheetName = "${projectState.suggestedOutputBaseName()}.$sidecarExt"
                                saveCueLauncher.launch(sheetName)
                            },
                            onDropUris = viewModel::addFilesFromUris,
                            onSortChange = viewModel::setSort,
                            onSearchChange = viewModel::setSearchQuery,
                            onAutoFixIssue = viewModel::autoFixFilenameIssue,
                            onClearWorkspace = viewModel::clearWorkspace,
                            onNavigate = { dest ->
                                if (dest.route in primaryRoutes) switchPrimaryTab(dest) else openScreen(dest)
                            },
                            onCreateImageClick = {
                                val baseName = projectState.suggestedOutputBaseName()
                                val outFmt = projectState.fsConfig.outputFormat
                                when {
                                    outFmt.sidecarExtension != null -> createBinLauncher.launch("$baseName.${outFmt.extension}")
                                    outFmt == OutputImageFormat.ISO -> createIsoLauncher.launch("$baseName.iso")
                                    else -> createArchiveLauncher.launch("$baseName.${outFmt.extension}")
                                }
                            },
                            onUpdateAudioCdMetadata = viewModel::updateAudioCdMetadata,
                            onUpdateAudioTrackMetadata = viewModel::updateAudioTrackMetadata,
                            onToggleEnhancedCdExtra = viewModel::toggleEnhancedCdExtra,
                            onApplyBatchPregap = viewModel::applyBatchPregapPreset,
                            onAutoTagAudioTracks = viewModel::autoTagAudioTracksFromFilenames,
                            onToggleBatchCopyPermit = viewModel::toggleBatchCopyPermitFlag,
                            onNavigateFloppyCreator = { openScreen(AppDestination.FLOPPY_CREATOR) },
                            onAttachWorkspaceFileAsBoot = viewModel::attachWorkspaceFileAsBoot,
                            onSetManualCompressionRatio = viewModel::setManualCompressionRatio,
                            importedCdgLyrics = importedCdgLyrics,
                            onConsumeImportedCdgLyrics = viewModel::consumeImportedCdgLyrics,
                            onRequestImportCdgLyrics = { importCdgLyricsLauncher.launch(arrayOf("*/*")) },
                            onExportCdgBytes = { suggestedName, bytes ->
                                pendingExportCdgBytes = bytes
                                pendingExportCdgLabel = suggestedName
                                exportCdgBinaryLauncher.launch(suggestedName)
                            },
                            onExportLrcText = { suggestedName, lrcText ->
                                pendingExportLrcBytes = lrcText.toByteArray(Charsets.UTF_8)
                                pendingExportLrcLabel = suggestedName
                                exportLrcTextLauncher.launch(suggestedName)
                            }
                        )
                    }

                    composable(AppDestination.EXPLORER.route) {
                        IsoExplorerScreen(
                            inspected = inspectedImage,
                            isInspecting = isInspecting,
                            statusMessage = explorerStatus,
                            extractionMessage = extractionProgress,
                            taskProgress = explorerTaskProgress,
                            audioPreviewState = audioPreviewState,
                            inspectedEntry = binCueToolsState.inspectedEntry,
                            inspectedEntryPreview = binCueToolsState.inspectedEntryPreview,
                            isLoadingEntryPreview = binCueToolsState.isLoadingEntryPreview,
                            isHashingEntryPreview = binCueToolsState.isHashingEntryPreview,
                            entryPreviewError = binCueToolsState.entryPreviewError,
                            onOpenIsoClick = { openIsoLauncher.launch(arrayOf("*/*")) },
                            onOpenCueSheetClick = { openCueForExplorerLauncher.launch(arrayOf("*/*")) },
                            onClearImageClick = viewModel::clearExplorerImage,
                            onLocateAudioBinClick = {
                                pendingTargetCueFileIndex = null
                                pendingTargetCueBinFilename = null
                                locateBinForCueLauncher.launch(arrayOf("*/*"))
                            },
                            onLocateTrackBinClick = { fileIndex, expectedFilename ->
                                pendingTargetCueFileIndex = fileIndex
                                pendingTargetCueBinFilename = expectedFilename
                                locateBinForCueLauncher.launch(arrayOf("*/*"))
                            },
                            onLocateMultipleBinsClick = {
                                locateMultipleBinsLauncher.launch(arrayOf("*/*"))
                            },
                            onAutoMatchBinFolderClick = {
                                autoMatchBinFolderLauncher.launch(null)
                            },
                            onToggleAudioPreviewClick = viewModel::toggleAudioTrackPreview,
                            onStopAudioPreviewClick = viewModel::stopAudioTrackPreview,
                            onRipAudioTrackClick = { track, format ->
                                pendingRipTrack = track
                                pendingRipFormat = format
                                val cleanTitle = track.title.replace(Regex("[/\\\\:*?\"<>|]"), "_").ifBlank {
                                    "Track_%02d".format(track.trackNumber)
                                }
                                ripSingleTrackLauncher.launch("%02d - %s.%s".format(track.trackNumber, cleanTitle, format.extension))
                            },
                            onRipTracksClick = { format, includeM3u, compressAsZip, selectedTrackNums ->
                                if (compressAsZip) {
                                    pendingRipZipFormat = format
                                    pendingRipZipCreateM3u = includeM3u
                                    pendingRipZipSelectedTracks = selectedTrackNums
                                    val rawStem = inspectedImage?.volumeLabel
                                        ?.takeIf { it.isNotBlank() && !it.equals("AUDIO_CD", ignoreCase = true) }
                                        ?: inspectedImage?.filename?.substringBeforeLast('.')
                                        ?: "disc_tracks"
                                    val cleanStem = rawStem.lowercase()
                                        .replace(Regex("[^a-z0-9_-]"), "_")
                                        .trim('_')
                                        .ifBlank { "disc_tracks" }
                                    val part = if (!selectedTrackNums.isNullOrEmpty()) "_selected" else ""
                                    ripTracksZipLauncher.launch("${cleanStem}${part}_${format.extension}.zip")
                                } else {
                                    pendingRipAllFormat = format
                                    pendingRipAllCreateM3u = includeM3u
                                    pendingRipSelectedTracks = selectedTrackNums
                                    ripAllTreeLauncher.launch(null)
                                }
                            },
                            onExtractAllClick = {
                                pendingExtractFolderPrefix = null
                                pendingExtractSelectedPaths = null
                                extractTreeLauncher.launch(null)
                            },
                            onExtractFolderClick = { folderPath ->
                                pendingExtractFolderPrefix = folderPath
                                pendingExtractSelectedPaths = null
                                extractTreeLauncher.launch(null)
                            },
                            onExtractSelectedClick = { selectedPaths ->
                                pendingExtractFolderPrefix = null
                                pendingExtractSelectedPaths = selectedPaths
                                extractTreeLauncher.launch(null)
                            },
                            onExtractZipClick = { folderPrefix, selectedPaths ->
                                pendingExtractZipFolderPrefix = folderPrefix
                                pendingExtractZipSelectedPaths = selectedPaths
                                val rawStem = when {
                                    !folderPrefix.isNullOrBlank() -> folderPrefix.substringAfterLast('/')
                                    else -> inspectedImage?.volumeLabel
                                        ?.takeIf {
                                            it.isNotBlank() &&
                                                !it.equals("CDROM", ignoreCase = true) &&
                                                !it.equals("AUDIO_CD", ignoreCase = true)
                                        }
                                        ?: inspectedImage?.filename?.substringBeforeLast('.')
                                        ?: "disc_files"
                                }
                                val cleanStem = rawStem.lowercase()
                                    .replace(Regex("[^a-z0-9_-]"), "_")
                                    .trim('_')
                                    .ifBlank { "disc_files" }
                                val suffix = if (!selectedPaths.isNullOrEmpty()) "_selected.zip" else ".zip"
                                extractZipLauncher.launch("$cleanStem$suffix")
                            },
                            onExtractFileClick = { entry ->
                                pendingExtractEntry = entry
                                extractFileLauncher.launch(entry.name)
                            },
                            onPreviewFileClick = { entry ->
                                inspectedImage?.let { img ->
                                    binCueToolsViewModel.openExplorerFileInspector(img, entry)
                                }
                            },
                            onComputeEntryHashesClick = { entry ->
                                inspectedImage?.let { img ->
                                    binCueToolsViewModel.computeInspectedEntryHashes(img, entry)
                                }
                            },
                            onDismissEntryPreview = binCueToolsViewModel::dismissExplorerFileInspector,
                            onEditInWorkspaceClick = {
                                viewModel.importOpenedIsoToWorkspace {
                                    switchPrimaryTab(AppDestination.AUTHOR)
                                }
                            },
                            onInspectPropertiesClick = { openScreen(AppDestination.PROPERTIES) },
                            onCancelTask = viewModel::cancelExplorerTask,
                            onDismissExtraction = viewModel::clearExtractionMessage
                        )
                    }

                    composable(AppDestination.TEMPLATES.route) {
                        TemplatesScreen(
                            activeTemplateId = projectState.activeTemplate?.id,
                            preserveLegacyVcdFiles = projectState.preserveLegacyVcdFiles,
                            onToggleLegacyVcd = viewModel::togglePreserveLegacyVcdFiles,
                            onSelectTemplate = { tpl ->
                                viewModel.applyTemplate(tpl)
                                switchPrimaryTab(AppDestination.AUTHOR)
                            }
                        )
                    }

                    composable(AppDestination.CAPACITY.route) {
                        CapacityConfigScreen(
                            capacityConfig = projectState.capacityConfig,
                            capacityStats = projectState.capacityStats,
                            volumeLabel = projectState.metadata.volumeLabel,
                            onVolumeLabelChange = { lbl -> viewModel.updateMetadata { it.copy(volumeLabel = lbl) } },
                            onUpdateCapacity = viewModel::updateCapacityConfig,
                            onApplyCapacity = viewModel::applyCapacityWithFeedback
                        )
                    }

                    composable(AppDestination.PROPERTIES.route) {
                        ImagePropertiesScreen(
                            inspected = inspectedImage,
                            checksumResult = checksumResult,
                            isComputingChecksums = isComputingChecksums,
                            onComputeChecksums = viewModel::computeOpenedImageChecksums,
                            onOpenIsoClick = { openIsoLauncher.launch(arrayOf("*/*")) }
                        )
                    }

                    composable(AppDestination.FLOPPY_CREATOR.route) {
                        FloppyCreatorScreen(
                            attachedFiles = floppyFiles,
                            statusMessage = floppyStatus,
                            onPickFilesToInject = { floppyAddFilesLauncher.launch(arrayOf("*/*")) },
                            onRemoveFileAt = viewModel::removeFloppyFile,
                            onClearFiles = viewModel::clearFloppyFiles,
                            onExportFloppyImg = { preset, tracks, heads, spt, vol, oem, stub ->
                                pendingFloppyParams = FloppyExportRequest(preset, tracks, heads, spt, vol, oem, stub)
                                val stem = vol.lowercase().replace(Regex("[^a-z0-9_-]"), "_").ifBlank { "floppy" }
                                exportFloppyImgLauncher.launch("${stem}_${preset.totalSectors / 2}k.img")
                            },
                            onAttachAsElToritoBoot = { preset, tracks, heads, spt, vol, oem, stub ->
                                viewModel.buildAndAttachFloppyToElTorito(preset, tracks, heads, spt, vol, oem, stub) {
                                    switchPrimaryTab(AppDestination.AUTHOR)
                                }
                            }
                        )
                    }

                    composable(AppDestination.CONVERTER.route) {
                        DiscConverterScreen(
                            sourceFilename = converterSourceFilename,
                            sourceBytes = converterSourceBytes,
                            detectedLayout = converterDetectedLayout,
                            descriptorFilename = converterDescriptorFilename,
                            parsedSheet = converterParsedSheet,
                            options = converterOptions,
                            lastReport = converterLastReport,
                            isConverting = converterIsConverting,
                            conversionProgress = converterProgress,
                            statusMessage = converterStatus,
                            hasLastOutputToInspect = converterLastOutputUri != null,
                            binCueState = binCueToolsState,
                            onSelectConverterTab = binCueToolsViewModel::selectTab,
                            onPickMergeCue = { mergeCuePickLauncher.launch(arrayOf("*/*")) },
                            onPickMergeBins = { mergeBinsPickLauncher.launch(arrayOf("*/*")) },
                            onAutoMatchMergeFolder = { mergeFolderTreeLauncher.launch(null) },
                            onUpdateMergeOutputName = binCueToolsViewModel::updateMergeOutputBaseName,
                            onMoveStandaloneBin = binCueToolsViewModel::moveStandaloneBin,
                            onCycleStandaloneBinMode = binCueToolsViewModel::cycleStandaloneBinMode,
                            onRemoveStandaloneBin = binCueToolsViewModel::removeStandaloneBin,
                            onClearMergeWorkspace = binCueToolsViewModel::clearMergeWorkspace,
                            onStartMultiBinMerge = {
                                val base = binCueToolsState.mergeOutputBaseName.ifBlank { "merged_disc" }
                                mergeSaveBinLauncher.launch("$base.bin")
                            },
                            onCancelMultiBinMerge = binCueToolsViewModel::cancelActiveMerge,
                            onSaveMergedCue = {
                                val cueName = binCueToolsState.lastMergeReport?.mergedBinFilename
                                    ?.substringBeforeLast('.')
                                    ?.plus(".cue")
                                    ?: "${binCueToolsState.mergeOutputBaseName.ifBlank { "merged_disc" }}.cue"
                                mergeSaveCueLauncher.launch(cueName)
                            },
                            onGenerateCueFromBinary = { cueToolGenBinLauncher.launch(arrayOf("*/*")) },
                            onLoadCueForRepair = { cueToolLoadCueLauncher.launch(arrayOf("*/*")) },
                            onUpdateCueToolText = binCueToolsViewModel::updateCueToolText,
                            onUpdateCueToolOverrideBinName = binCueToolsViewModel::updateCueToolOverrideBinName,
                            onApplyCuePathRepair = binCueToolsViewModel::applyCuePathRepair,
                            onSaveCueTool = {
                                val stem = binCueToolsState.cueToolSourceName
                                    .substringBeforeLast('.')
                                    .ifBlank { "repaired_disc" }
                                cueToolSaveCueLauncher.launch("$stem.cue")
                            },
                            onPickSourceImage = { pickConverterSourceLauncher.launch(arrayOf("*/*")) },
                            onPickDescriptorSheet = { pickConverterDescriptorLauncher.launch(arrayOf("*/*")) },
                            onClearDescriptorSheet = viewModel::clearConverterDescriptor,
                            onClearSource = viewModel::clearConverterSource,
                            onUpdateOptions = viewModel::updateConverterOptions,
                            onResetOptions = viewModel::resetConverterOptions,
                            onCancelConversion = viewModel::cancelConverterTask,
                            onInspectInExplorer = {
                                viewModel.inspectConverterSourceInExplorer {
                                    switchPrimaryTab(AppDestination.EXPLORER)
                                }
                            },
                            onInspectConvertedOutput = {
                                viewModel.inspectConverterOutputInExplorer {
                                    switchPrimaryTab(AppDestination.EXPLORER)
                                }
                            },
                            onConvertClick = { targetFmt ->
                                pendingConvertFormat = targetFmt
                                val stem = (converterSourceFilename?.substringBeforeLast('.') ?: "converted")
                                    .lowercase()
                                    .replace(Regex("[^a-z0-9_-]"), "_")
                                    .ifBlank { "converted_disc" }
                                val fsSuffix = when (targetFmt) {
                                    DiscConvertFormat.ISO_9660 -> "_iso9660"
                                    DiscConvertFormat.ISO_9660_JOLIET -> "_joliet"
                                    DiscConvertFormat.ISO_9660_ROCK_RIDGE -> "_rockridge"
                                    DiscConvertFormat.UDF -> "_udf"
                                    DiscConvertFormat.ISO_UDF_BRIDGE -> "_udf_bridge"
                                    else -> ""
                                }
                                convertPrimaryOutputLauncher.launch("$stem$fsSuffix.${targetFmt.extension}")
                            }
                        )
                    }

                    composable(AppDestination.DISCUTILS.route) {
                        DiscUtilsScreen(
                            analysis = discUtilsAnalysis,
                            activeSectorLba = discUtilsSectorLba,
                            activeSectorHex = discUtilsSectorHex,
                            statusMessage = discUtilsStatus,
                            onOpenImageForDiscUtils = { discUtilsOpenLauncher.launch(arrayOf("*/*")) },
                            onReadSectorLba = viewModel::readDiscUtilsSector,
                            onExtractBootSector512 = {
                                val stem = discUtilsAnalysis?.filename?.substringBeforeLast('.') ?: "disk"
                                discUtilsSector0Launcher.launch("${stem}_mbr_bootsec.bin")
                            },
                            onConvertImgToFixedVhd = {
                                val stem = discUtilsAnalysis?.filename?.substringBeforeLast('.') ?: "disk"
                                discUtilsVhdOutputLauncher.launch("$stem.vhd")
                            },
                            onConvertVhdToRawImg = {
                                val stem = discUtilsAnalysis?.filename?.substringBeforeLast('.') ?: "disk"
                                discUtilsImgOutputLauncher.launch("$stem.img")
                            }
                        )
                    }

                    composable(AppDestination.AUDIO_CONVERTER_PRO.route) {
                        LaunchedEffect(Unit) {
                            viewModel.refreshProAudioFfmpegStatus()
                        }
                        AudioConverterProScreen(
                            sourceMeta = proAudioSourceMeta,
                            options = proAudioOptions,
                            ffmpegStatus = proAudioFfmpegStatus,
                            isProbing = proAudioIsProbing,
                            isConverting = proAudioIsConverting,
                            conversionProgress = proAudioProgress,
                            conversionStage = proAudioStage,
                            isPlayingPreview = proAudioIsPlayingPreview,
                            previewProgress = proAudioPreviewProgress,
                            previewPositionMs = proAudioPreviewPositionMs,
                            lastReport = proAudioLastReport,
                            statusMessage = proAudioStatus,
                            onRefreshFfmpegStatus = { viewModel.refreshProAudioFfmpegStatus(forceRefresh = true) },
                            onPickSourceAudio = { proAudioPickLauncher.launch(arrayOf("audio/*", "*/*")) },
                            onClearSource = viewModel::clearProAudioSource,
                            onTogglePreviewPlay = viewModel::toggleProAudioPreview,
                            onSeekPreview = viewModel::seekProAudioPreview,
                            onUpdateOptions = viewModel::updateProAudioOptions,
                            onConvertAndSave = { targetFmt ->
                                pendingProAudioFormat = targetFmt
                                val stem = (proAudioSourceMeta?.filename?.substringBeforeLast('.') ?: "audio_pro")
                                    .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                                    .ifBlank { "audio_pro" }
                                proAudioSaveLauncher.launch("$stem.${targetFmt.extension}")
                            },
                            onAddSourceOrOutputToAudioCd = {
                                viewModel.sendProAudioToAudioCd()
                                switchPrimaryTab(AppDestination.AUTHOR)
                            }
                        )
                    }

                    composable(AppDestination.CAPACITY_CALCULATOR.route) {
                        val projectAudioSecs = remember(projectState.rootFolder, projectState.isMixedAudioDataProject) {
                            val tracks = if (projectState.isMixedAudioDataProject) {
                                AudioCdEngine.collectMixedDataAndAudio(projectState.rootFolder).second
                            } else {
                                AudioCdEngine.collectOrderedAudioTracks(projectState.rootFolder)
                            }
                            tracks.sumOf { AudioCdEngine.estimateAudioCdTrackSectors(it) } / 75L
                        }
                        CapacityCalculatorScreen(
                            activeProjectConfig = projectState.capacityConfig,
                            activeProjectFs = projectState.fsConfig,
                            activeProjectDataBytes = projectState.capacityStats.usedDataBytes,
                            activeProjectAudioSeconds = projectAudioSecs,
                            onApplyPresetToProject = { preset, sectors, sectorMode ->
                                viewModel.applyCalculatorCapacityPreset(preset, sectors, sectorMode)
                                switchPrimaryTab(AppDestination.AUTHOR)
                            }
                        )
                    }

                    composable(AppDestination.V2_BETA_LAB.route) {
                        DiscForgeV2BetaScreen(
                            uiState = v2BetaUiState,
                            onSelectTab = v2BetaViewModel::selectTab,
                            onPickDiffImageA = { v2DiffPickALauncher.launch(arrayOf("*/*")) },
                            onPickDiffImageB = { v2DiffPickBLauncher.launch(arrayOf("*/*")) },
                            onToggleDiffDeepHash = v2BetaViewModel::setDiffDeepHashVerify,
                            onRunImageDiff = v2BetaViewModel::runImageDiff,
                            onExportDiffReport = {
                                val stemA = (v2BetaUiState.diffImageA?.name?.substringBeforeLast('.') ?: "image_a")
                                    .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                                    .ifBlank { "image_a" }
                                v2DiffExportLauncher.launch("${stemA}_diff_report.txt")
                            },
                            onPickSplitSource = { v2SplitPickSourceLauncher.launch(arrayOf("*/*")) },
                            onSelectSplitPreset = v2BetaViewModel::selectSplitPreset,
                            onUpdateSplitCustomMb = v2BetaViewModel::updateSplitCustomMb,
                            onToggleSplitSfv = v2BetaViewModel::setSplitWriteSfv,
                            onStartSplitToFolder = { v2SplitTreeLauncher.launch(null) },
                            onPickRejoinParts = { v2RejoinPickPartsLauncher.launch(arrayOf("*/*")) },
                            onClearRejoinParts = v2BetaViewModel::clearRejoinParts,
                            onStartRejoinSave = {
                                val firstPart = v2BetaUiState.rejoinParts.firstOrNull()?.name ?: "rejoined_disc.iso.001"
                                val suggested = firstPart
                                    .replace(Regex("\\.\\d{3}$"), "")
                                    .replace(Regex("\\.part\\d+$", RegexOption.IGNORE_CASE), "")
                                    .ifBlank { "rejoined_disc.iso" }
                                pendingV2RejoinFilename = suggested
                                v2RejoinSaveLauncher.launch(suggested)
                            },
                            onPickManifestSource = { v2ManifestPickSourceLauncher.launch(arrayOf("*/*")) },
                            onToggleManifestSha256 = v2BetaViewModel::setManifestComputeSha256,
                            onGenerateManifest = v2BetaViewModel::generateManifest,
                            onSelectManifestFormat = v2BetaViewModel::selectManifestFormat,
                            onExportManifest = {
                                val stem = (v2BetaUiState.manifestSourceFile?.name?.substringBeforeLast('.') ?: "disc_manifest")
                                    .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                                    .ifBlank { "disc_manifest" }
                                val ext = v2BetaUiState.manifestFormat.extension
                                v2ManifestExportLauncher.launch("${stem}_manifest.$ext")
                            },
                            onPickPatchSource = { v2PatchPickSourceLauncher.launch(arrayOf("*/*")) },
                            onUpdatePatchFields = v2BetaViewModel::updatePatchFields,
                            onSavePatchedIso = {
                                val stem = (v2BetaUiState.patchSourceFile?.name?.substringBeforeLast('.') ?: "disc")
                                    .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                                    .ifBlank { "disc" }
                                val suggested = "${stem}_patched.iso"
                                pendingV2PatchedFilename = suggested
                                v2PatchSaveLauncher.launch(suggested)
                            },
                            onPickScanSource = { v2ScanPickSourceLauncher.launch(arrayOf("*/*")) },
                            onRunSurfaceScan = v2BetaViewModel::runSurfaceScan,
                            onExportSurfaceReport = {
                                val stem = (v2BetaUiState.scanSourceFile?.name?.substringBeforeLast('.') ?: "disc")
                                    .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                                    .ifBlank { "disc" }
                                v2ScanExportLauncher.launch("${stem}_surface_report.txt")
                            }
                        )
                    }

                    composable(AppDestination.SETTINGS.route) {
                        SettingsScreen(
                            settings = settings,
                            onUpdateSettings = viewModel::updateSettings,
                            onOpenV2BetaLab = { openScreen(AppDestination.V2_BETA_LAB) },
                            onOpenAbout = { openScreen(AppDestination.ABOUT) },
                            onOpenLicense = { openScreen(AppDestination.LICENSE) },
                            onOpenOpenSourceLicenses = { openScreen(AppDestination.OPEN_SOURCE_LICENSES) },
                            onOpenPrivacyPolicy = { openScreen(AppDestination.PRIVACY_POLICY) }
                        )
                    }

                    composable(AppDestination.ABOUT.route) {
                        AboutScreen(
                            onOpenV2BetaLab = { openScreen(AppDestination.V2_BETA_LAB) },
                            onOpenHelpGuide = { cat ->
                                pendingHelpGuideCategory = cat
                                openScreen(AppDestination.HELP_GUIDE)
                            },
                            onOpenLicense = { openScreen(AppDestination.LICENSE) },
                            onOpenOpenSourceLicenses = { openScreen(AppDestination.OPEN_SOURCE_LICENSES) },
                            onOpenPrivacyPolicy = { openScreen(AppDestination.PRIVACY_POLICY) }
                        )
                    }

                    composable(AppDestination.HELP_GUIDE.route) {
                        HelpGuideScreen(
                            initialCategory = pendingHelpGuideCategory,
                            onNavigateToDestination = { dest ->
                                if (dest.route in primaryRoutes) {
                                    switchPrimaryTab(dest)
                                } else {
                                    openScreen(dest)
                                }
                            }
                        )
                    }

                    composable(AppDestination.LICENSE.route) {
                        LicenseScreen()
                    }

                    composable(AppDestination.OPEN_SOURCE_LICENSES.route) {
                        OpenSourceLicensesScreen()
                    }

                    composable(AppDestination.PRIVACY_POLICY.route) {
                        PrivacyPolicyScreen()
                    }
                }
            }
            }
            }

            // Floating Translucent Blur TopAppBar
            TranslucentBlurAppBarSurface(
                isDarkTheme = isDarkTheme,
                isTopBar = true,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .zIndex(20f)
                    .onSizeChanged { topBarHeightPx = it.height }
            ) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                        actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    title = {
                        val dest = AppDestination.entries.firstOrNull { it.route == currentRoute }
                        val titleText = when (dest) {
                            AppDestination.DASHBOARD -> strings.titleDashboard
                            AppDestination.AUTHOR -> strings.titleAuthor
                            AppDestination.EXPLORER -> strings.titleExplorer
                            AppDestination.TEMPLATES -> strings.titleTemplates
                            AppDestination.CAPACITY -> strings.titleCapacity
                            AppDestination.PROPERTIES -> strings.titleDiscDetails
                            AppDestination.FLOPPY_CREATOR -> strings.titleFloppyCreator
                            AppDestination.CONVERTER -> strings.titleConverter
                            AppDestination.AUDIO_CONVERTER_PRO -> strings.titleAudioConverterPro
                            AppDestination.CAPACITY_CALCULATOR -> strings.titleCapacityCalculator
                            AppDestination.DISCUTILS -> strings.titleDiscUtils
                            AppDestination.V2_BETA_LAB -> strings.titleV2BetaLab
                            AppDestination.SETTINGS -> strings.titleSettings
                            AppDestination.ABOUT -> strings.titleAbout
                            AppDestination.HELP_GUIDE -> strings.titleHelpGuide
                            AppDestination.LICENSE -> strings.titleLicense
                            AppDestination.OPEN_SOURCE_LICENSES -> strings.titleOssLicenses
                            AppDestination.PRIVACY_POLICY -> strings.titlePrivacyPolicy
                            null -> "DiscForge v2 (Beta)"
                        }
                        Text(titleText)
                    },
                    navigationIcon = {
                        if (currentRoute !in primaryRoutes) {
                            IconButton(
                                onClick = { navController.popBackStack() },
                                modifier = Modifier.testTag("top_back_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back)
                            }
                        }
                    },
                    actions = {
                        val activeBuild = buildProgress
                        if (activeBuild != null && isBuildDialogMinimized &&
                            !activeBuild.isCompleted && !activeBuild.isCancelled && activeBuild.errorMessage == null
                        ) {
                            FilledTonalButton(
                                onClick = viewModel::reopenBuildDialog,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("top_resume_build_chip")
                            ) {
                                Text("Building ${(activeBuild.percentage * 100f).toInt()}%", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                )
            }

            // Floating Translucent Blur Bottom NavigationBar
            if (!isWideScreen) {
                TranslucentBlurAppBarSurface(
                    isDarkTheme = isDarkTheme,
                    isTopBar = false,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .zIndex(20f)
                        .onSizeChanged { bottomBarHeightPx = it.height }
                ) {
                    NavigationBar(
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        primaryNavItems.forEach { (dest, icon, shortLabel) ->
                            NavigationBarItem(
                                selected = currentRoute == dest.route,
                                onClick = { switchPrimaryTab(dest) },
                                icon = { Icon(icon, contentDescription = shortLabel) },
                                label = {
                                    Text(
                                        text = shortLabel,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        fontSize = 11.sp
                                    )
                                },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = effectiveBottomPadding + 8.dp)
            )

            // Full-Screen Translucent Blur Overlays (Build Progress, Conflict Prompt, Processing)
            val currentProgress = buildProgress
            if (currentProgress != null && !isBuildDialogMinimized) {
                ImageBuildProgressDialog(
                    progress = currentProgress,
                    onCancel = viewModel::cancelImageBuild,
                    onDismiss = viewModel::dismissBuildProgress,
                    onMinimize = viewModel::minimizeBuildDialog
                )
            }

            val currentConflict = fileConflictPrompt
            if (currentConflict != null) {
                var applyToAll by remember(currentConflict.id) { mutableStateOf(false) }
                TranslucentBlurFullscreenOverlay(
                    visible = true,
                    isDarkTheme = isDarkTheme,
                    onDismiss = { viewModel.resolveFileConflict(FileConflictAction.CANCEL, applyToAll) },
                    dismissOnBackdropClick = false
                ) {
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FileCopy,
                                    contentDescription = "File already exists",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "File Already Exists",
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                            Text(
                                text = currentConflict.detailMessage,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = currentConflict.filename,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Location: ${currentConflict.targetLocation}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (currentConflict.remainingConflictCount > 0) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = applyToAll,
                                        onCheckedChange = { applyToAll = it },
                                        modifier = Modifier.testTag("conflict_apply_all_checkbox")
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "Apply to remaining files (${currentConflict.remainingConflictCount} more)",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilledTonalButton(
                                        onClick = { viewModel.resolveFileConflict(FileConflictAction.COPY, applyToAll) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("conflict_copy_button")
                                    ) {
                                        Text("COPY", maxLines = 1)
                                    }
                                    Button(
                                        onClick = { viewModel.resolveFileConflict(FileConflictAction.OVERWRITE, applyToAll) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("conflict_overwrite_button")
                                    ) {
                                        Text("OVERWRITE", maxLines = 1)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { viewModel.resolveFileConflict(FileConflictAction.CANCEL, applyToAll) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("conflict_cancel_button")
                                ) {
                                    Text("CANCEL", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            } else {
                processingMessage?.let { msg ->
                    TranslucentBlurFullscreenOverlay(
                        visible = true,
                        isDarkTheme = isDarkTheme,
                        dismissOnBackdropClick = false
                    ) {
                        Card(
                            shape = MaterialTheme.shapes.extraLarge,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                            modifier = Modifier.widthIn(max = 420.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Text("Processing.....", style = MaterialTheme.typography.titleLarge)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                                    Text(msg, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }

            if (showChecksumDialog) {
                ChecksumCalculatorDialog(
                    inspectedImage = inspectedImage,
                    lastGeneratedImageName = lastGeneratedImageInfo?.second,
                    targetFilename = dialogChecksumFilename,
                    checksumResult = dialogChecksumResult,
                    isComputing = isComputingDialogChecksums,
                    errorMessage = dialogChecksumError,
                    onCalculateOpenedImage = viewModel::computeDialogChecksumsForOpened,
                    onCalculateLastGeneratedImage = viewModel::computeDialogChecksumsForLastGenerated,
                    onPickIsoOrUdfFile = { pickChecksumFileLauncher.launch(arrayOf("*/*")) },
                    onDismiss = {
                        showChecksumDialog = false
                        viewModel.clearDialogChecksumState()
                    }
                )
            }
        }
    }
}

private data class FloppyExportRequest(
    val preset: FloppyPreset,
    val tracks: Int,
    val heads: Int,
    val spt: Int,
    val volumeLabel: String,
    val oemName: String,
    val writeBootStub: Boolean
)

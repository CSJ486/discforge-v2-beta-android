package com.example.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import com.example.model.DiscConvertFormat
import com.example.model.DiscTemplateCategory
import com.example.model.DiscTemplateId
import com.example.model.FileSystemPreset
import com.example.model.HelpCategory
import com.example.model.HelpTopic
import com.example.model.OutputImageFormat
import com.example.ui.viewmodel.AppDestination
import java.util.Locale

enum class AppLanguage(
    val code: String,
    val englishName: String,
    val nativeName: String,
    val bcp47Tag: String,
    val isRtl: Boolean = false
) {
    SYSTEM("system", "System Default", "System Default", ""),
    ARABIC("ar", "Arabic", "العربية", "ar", isRtl = true),
    CHINESE_SIMPLIFIED("zh-CN", "Chinese (Simplified)", "简体中文", "zh-CN"),
    CHINESE_TRADITIONAL("zh-TW", "Chinese (Traditional)", "繁體中文", "zh-TW"),
    CZECH("cs", "Czech", "Čeština", "cs"),
    DUTCH("nl", "Dutch", "Nederlands", "nl"),
    ENGLISH("en", "English", "English", "en"),
    FILIPINO("fil", "Filipino", "Filipino", "fil"),
    FINNISH("fi", "Finnish", "Suomi", "fi"),
    FRENCH("fr", "French", "Français", "fr"),
    GERMAN("de", "German", "Deutsch", "de"),
    GREEK("el", "Greek", "Ελληνικά", "el"),
    HINDI("hi", "Hindi", "हिन्दी", "hi"),
    INDONESIAN("id", "Indonesian", "Bahasa Indonesia", "id"),
    ITALIAN("it", "Italian", "Italiano", "it"),
    JAPANESE("ja", "Japanese", "日本語", "ja"),
    KOREAN("ko", "Korean", "한국어", "ko"),
    MALAY("ms", "Malay", "Bahasa Melayu", "ms"),
    POLISH("pl", "Polish", "Polski", "pl"),
    PORTUGUESE("pt", "Portuguese", "Português", "pt"),
    RUSSIAN("ru", "Russian", "Русский", "ru"),
    SPANISH("es", "Spanish", "Español", "es"),
    SWEDISH("sv", "Swedish", "Svenska", "sv"),
    THAI("th", "Thai", "ไทย", "th"),
    TURKISH("tr", "Turkish", "Türkçe", "tr"),
    UKRAINIAN("uk", "Ukrainian", "Українська", "uk"),
    VIETNAMESE("vi", "Vietnamese", "Tiếng Việt", "vi");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: SYSTEM

        fun resolveEffective(code: String?, deviceLocale: Locale = Locale.getDefault()): AppLanguage {
            val selected = fromCode(code)
            if (selected != SYSTEM) return selected
            return fromDeviceLocale(deviceLocale)
        }

        fun fromDeviceLocale(locale: Locale): AppLanguage {
            val lang = locale.language.lowercase(Locale.ROOT)
            val country = locale.country.uppercase(Locale.ROOT)
            val script = locale.script
            return when (lang) {
                "ar" -> ARABIC
                "zh" -> if (script.equals("Hant", true) || country in setOf("TW", "HK", "MO")) {
                    CHINESE_TRADITIONAL
                } else {
                    CHINESE_SIMPLIFIED
                }
                "cs" -> CZECH
                "nl" -> DUTCH
                "fil", "tl" -> FILIPINO
                "fi" -> FINNISH
                "fr" -> FRENCH
                "de" -> GERMAN
                "el" -> GREEK
                "hi" -> HINDI
                "id", "in" -> INDONESIAN
                "it" -> ITALIAN
                "ja" -> JAPANESE
                "ko" -> KOREAN
                "ms" -> MALAY
                "pl" -> POLISH
                "pt" -> PORTUGUESE
                "ru" -> RUSSIAN
                "es" -> SPANISH
                "sv" -> SWEDISH
                "th" -> THAI
                "tr" -> TURKISH
                "uk" -> UKRAINIAN
                "vi" -> VIETNAMESE
                else -> ENGLISH
            }
        }
    }
}

data class LocalizedTemplateText(
    val title: String,
    val subtitle: String,
    val description: String,
    val complianceNote: String? = null
)

data class TemplatesStrings(
    val categoryCd: String = "CD Templates",
    val categoryDvd: String = "DVD Templates",
    val categorySpecial: String = "Boot & High-Capacity",
    val items: Map<DiscTemplateId, LocalizedTemplateText> = emptyMap()
) {
    fun categoryLabel(category: DiscTemplateCategory): String = when (category) {
        DiscTemplateCategory.CD -> categoryCd
        DiscTemplateCategory.DVD -> categoryDvd
        DiscTemplateCategory.SPECIAL -> categorySpecial
    }

    fun templateFor(id: DiscTemplateId): LocalizedTemplateText? = items[id]
}

data class LocalizedConvertFormatText(
    val label: String,
    val description: String
)

data class ConverterStrings(
    val heroTitle: String = "CDs & Optical Image Converter",
    val heroSubtitle: String = "Convert filesystems (ISO 9660, Joliet, Rock Ridge, UDF, Bridge) and disc containers (.ISO, .BIN/.CUE, .CCD/.IMG, .TOC/.BIN, .NRG, .CSO, .CHD, .MDF/.MDS).",
    val sourceSectionTitle: String = "1. Source Optical Image",
    val clearButton: String = "Clear",
    val supportedInputs: String = "Supported inputs: .iso, .bin, .ccd, .img, .chd, .cso, .nrg, .mdf, .cue",
    val pickSourceDefault: String = "Select Source Optical Image",
    val pickSourcePaired: String = "Select Paired .IMG / .BIN Data Image",
    val attachDescriptor: String = "Attach .CCD / .CUE Sheet",
    val descriptorNotice: String = "CloneCD/CUE descriptor loaded. Tap \"Select Paired .IMG / .BIN Data Image\" above to finish loading.",
    val bootableBadge: String = "Bootable (El Torito)",
    val labelPrefix: String = "Label",
    val sectorsUnit: String = "sectors",
    val subchannelNoteSuffix: String = "subchannel",
    val tracksButtonFormat: String = "%d Track(s)",
    val exploreFiles: String = "Explore Files",
    val singleDataTrackSummary: String = "Single data track (LBA 0 • %d sectors)",
    val targetSectionTitle: String = "2. Target Output Format",
    val categoryFilesystem: String = "ISO & Optical Filesystem",
    val categoryContainerRaw: String = "CD Track, Raw & Archive",
    val badgeCompressed: String = "COMPRESSED",
    val badgeRebuildFs: String = "REBUILD FS",
    val missingFsWarning: String = "This source has no ISO 9660 or UDF filesystem (e.g. Audio CD or raw binary). Switch to 'CD Track, Raw & Archive' and pick ISO Direct Copy or BIN / CUE.",
    val optionsSectionTitle: String = "3. Conversion Options",
    val resetOptionsButton: String = "Reset",
    val targetFsConfigTitle: String = "Target Filesystem Configuration",
    val volumeLabelOverrideLabel: String = "Volume Label Override (Optional)",
    val volumeLabelPlaceholder: String = "Preserve source volume label",
    val isoLevelLabel: String = "ISO 9660 Conformance Level",
    val isoLevel1Short: String = "Level 1",
    val isoLevel2Short: String = "Level 2",
    val isoLevel3Short: String = "Level 3",
    val udfRevisionLabel: String = "UDF Standard Revision",
    val bridgeIncludeJolietTitle: String = "Include Joliet in Bridge",
    val bridgeIncludeJolietDesc: String = "Adds Joliet UCS-2 descriptor alongside ISO 9660 + UDF.",
    val preserveBootTitle: String = "Preserve El Torito Boot Catalog",
    val preserveBootDesc: String = "Carries BIOS / UEFI boot images from bootable source discs.",
    val sectorLayoutLabel: String = "Sector Layout Handling",
    val sectorAuto: String = "Auto",
    val sectorMode1: String = "Mode 1",
    val sectorMode2Xa: String = "Mode 2 XA",
    val chdSettingsTitle: String = "MAME CHD Archive Settings",
    val chdV4Short: String = "v4 Zlib",
    val chdV5Short: String = "v5 Uncompressed",
    val deflateLevelLabel: String = "Deflate Compression Level",
    val csoSettingsTitle: String = "CISO (.cso) Compression Settings",
    val zlibDeflateLevelLabel: String = "Zlib Deflate Level",
    val levelShort: String = "Level",
    val compFast: String = "Fast",
    val compBalanced: String = "Balanced",
    val compBestRatio: String = "Best Ratio",
    val ccdSubchannelTitle: String = "CloneCD Raw + 96B Subchannels (2448 B)",
    val ccdSubchannelDesc: String = "Off writes standard 2352 B/sector .img + .ccd; On appends 96-byte P-W subcode frames.",
    val checksumTitle: String = "Compute SHA-1 & CRC-32 Checksums",
    val checksumDesc: String = "Generates verification hashes for converted output files.",
    val convertingProgressFormat: String = "Converting sectors (%d%%)...",
    val cancelButton: String = "Cancel",
    val summaryTitle: String = "Conversion Summary",
    val summaryFilesystemPrefix: String = "Filesystem",
    val summarySectorsPrefix: String = "Sectors",
    val summaryTimePrefix: String = "Time",
    val summarySpaceSavedPrefix: String = "Space saved",
    val summaryOverheadPrefix: String = "Archive overhead",
    val previewSidecarButton: String = "Preview Generated Sidecar",
    val inspectOutputButton: String = "Inspect Output in Explorer",
    val convertSaveCtaPrefix: String = "Convert & Save as",
    val formats: Map<DiscConvertFormat, LocalizedConvertFormatText> = emptyMap()
) {
    fun formatText(fmt: DiscConvertFormat): LocalizedConvertFormatText =
        formats[fmt] ?: LocalizedConvertFormatText(fmt.label, fmt.description)
}

data class LocalizedHelpCategoryText(
    val title: String,
    val shortTitle: String
)

data class LocalizedHelpTopicText(
    val title: String,
    val summary: String,
    val steps: List<String>,
    val proTip: String
)

data class HelpGuideStrings(
    val titleHelpGuide: String = "Help Guide",
    val aboutHelpSectionTitle: String = "Help Guide & Tutorials",
    val aboutHelpCardTitleFormat: String = "DiscForge Help Guide (%d Topics)",
    val aboutHelpCardDesc: String = "Step-by-step tutorials covering ISO/UDF authoring, El Torito boot discs, CD+G lyrics, Audio Pro, DiscUtils & more.",
    val aboutHelpOpenButtonFormat: String = "Open Full Help Guide (%d Topics)",
    val aboutHelpBrowseByChapter: String = "Browse by Chapter",
    val aboutHelpTopicsRangeFormat: String = "Topics %s",
    val heroTitle: String = "DiscForge Tutorial & Reference",
    val heroSubtitleFormat: String = "%1\$d Topics • %2\$d Chapters covering authoring, CD+G, bootable discs, conversion & tools.",
    val searchPlaceholderFormat: String = "Search %d topics (e.g. CD+G, El Torito, UDF, SHA-256)...",
    val clearSearchDesc: String = "Clear search",
    val allCountFormat: String = "All (%d)",
    val allTopicsTitle: String = "All Tutorial Topics",
    val shownCountFormat: String = "%d shown",
    val emptyTitle: String = "No matching tutorial topics",
    val emptyDesc: String = "Try searching another keyword such as BIN/CUE, UDF, ISO, CD+G, Floppy, or CHD.",
    val resetFilter: String = "Reset Filter",
    val readerBackToIndexFormat: String = "All %d Topics",
    val readerTopicCounterFormat: String = "Topic %1\$s / %2\$d",
    val readerStepByStepTitle: String = "Step-by-Step Guide",
    val readerTechnicalTipTitle: String = "Technical Tip",
    val readerOpenToolFormat: String = "Open %s",
    val readerPrev: String = "Previous",
    val readerNext: String = "Next Topic",
    val categories: Map<HelpCategory, LocalizedHelpCategoryText> = emptyMap(),
    val topics: Map<String, LocalizedHelpTopicText> = emptyMap()
) {
    fun categoryTitle(cat: HelpCategory): String = categories[cat]?.title ?: cat.title
    fun categoryShortTitle(cat: HelpCategory): String = categories[cat]?.shortTitle ?: cat.shortTitle

    fun resolveTopic(topic: HelpTopic): HelpTopic {
        val loc = topics[topic.id] ?: return topic
        return topic.copy(
            title = loc.title,
            summary = loc.summary,
            steps = loc.steps,
            proTip = loc.proTip
        )
    }
}

data class AuthorExtendedStrings(
    val untitledDisc: String = "Untitled Optical Disc",
    val filesUnit: String = "files",
    val foldersUnit: String = "folders",
    val sectorsUnit: String = "sectors",
    val overCapacityWarningPrefix: String = "Added files exceed selected",
    val overCapacityWarningMid: String = "capacity by",
    val overCapacityWarningSuffix: String = "Switch to DVD, Blu-ray, or Custom Capacity.",

    // Compression Ratio Card
    val compressionRatioTitle: String = "Compression Ratio",
    val autoContentBased: String = "Auto (Content-Based)",
    val manualTargetOverride: String = "Manual Target Override",
    val autoChip: String = "Auto",
    val autoAddFilesBadge: String = "Auto (Add files)",
    val manualBadgeSuffix: String = "Manual",
    val savedSuffix: String = "saved",
    val ratioPercentLabel: String = "Ratio %",
    val payloadLabel: String = "Payload",
    val estArchiveLabel: String = "Est. Archive (.zip/.7z)",
    val compressibleLabel: String = "Compressible",
    val preCompressedLabel: String = "Pre-compressed",
    val compressionEmptyNote: String = "Depends heavily on what is inside the disc image rather than the .ISO format itself — add files to estimate.",
    val compressionHighNote: String = "High compressibility — payload is mostly text, scripts, executables, disk images, or uncompressed PCM.",
    val compressionMixedNote: String = "Mixed payload — contains both compressible data and pre-compressed media/archives.",
    val compressionLowNote: String = "Low compressibility — payload is mostly pre-compressed video, audio, images, or ZIP/7z archives (near 1:1 inside .ISO).",
    val compressionManualPrefix: String = "Manual compression ratio set to",
    val compressionManualTargetApplied: String = "target size reduction applied to payload.",
    val compressionManualAddFilesSuffix: String = "reduction — add files to apply to disc payload.",
    val compressionFooterNote: String = "Note: Compression ratio depends heavily on what files are inside the disc image rather than the .ISO format itself.",

    // Content Tab Search / Sort / Empty / Tree / Menus / Dialogs
    val directoryTree: String = "Directory Tree",
    val bootImageMissingTitle: String = "El Torito Boot Image Missing",
    val bootImageMissingDesc: String = "Select a .img/.ima/.imz/.bin/.efi boot image (or build a DOS floppy in Floppy Creator) so VMs can boot this disc.",
    val bootSetupButton: String = "Boot Setup",
    val searchFilesHint: String = "Search disc files...",
    val sortLabel: String = "Sort:",
    val sortName: String = "Name",
    val sortSize: String = "Size",
    val sortType: String = "Type",
    val itemsUnit: String = "items",
    val emptyFolderTitle: String = "Folder is empty",
    val emptyAudioTitle: String = "No audio tracks yet",
    val dropFilesTitle: String = "Drop files here to add to disc",
    val dropAudioTitle: String = "Drop audio tracks here",
    val emptyFolderDesc: String = "Tap Add Files, Add Folder, or drag and drop files directly into this workspace.",
    val emptyAudioDesc: String = "Tap Add Audio Tracks or drag & drop .wav (16-bit), .mp3, .aiff/.aif, .m4a, .wma, .flac, or .ogg tracks. Audio CDs use sequential tracks without folders.",
    val clearWorkspaceTitle: String = "Clear Workspace",
    val clearWorkspaceDesc: String = "Remove all files and folders from this authoring session?",
    val clearVerb: String = "Clear",
    val cancelVerb: String = "Cancel",
    val createVerb: String = "Create",
    val saveVerb: String = "Save",
    val applyVerb: String = "Apply",
    val okVerb: String = "OK",
    val createFolderTitle: String = "Create Folder",
    val folderNameLabel: String = "Folder name",
    val renameItemTitle: String = "Rename Item",
    val newNameLabel: String = "New name",
    val moveToTitle: String = "Move to",
    val menuRename: String = "Rename",
    val menuMoveToFolder: String = "Move to Folder",
    val menuFileInfo: String = "File Info",
    val menuRemove: String = "Remove",
    val menuConvertWav: String = "Convert & Export 16-bit WAV",
    val menuMetadataSubcodes: String = "Metadata & Subcodes",

    // Filesystem & Info Tab + Copy Protection
    val volumeProjectMetadata: String = "Volume & Project Metadata",
    val changeTemplate: String = "Change Template",
    val projectNameLabel: String = "Project Name",
    val volumeLabelField: String = "Disc Volume Label",
    val systemIdLabel: String = "System Identifier",
    val publisherIdLabel: String = "Publisher Identifier",
    val applicationIdLabel: String = "Application Identifier",
    val filesystemArchitecture: String = "Filesystem Architecture",
    val isoLevelExtensions: String = "ISO 9660 Level & Extensions",
    val jolietExtensionToggle: String = "Joliet Unicode Extension (64 chars)",
    val rockRidgeExtensionToggle: String = "Rock Ridge POSIX Extension (SUSP/NM)",
    val includeUdfToggle: String = "Include UDF Bridge / Volume",
    val udfRevisionTitle: String = "UDF Revision",
    val copyProtectionTitle: String = "Copy Protection",
    val onWord: String = "On",
    val offWord: String = "Off",
    val copyProtectionActiveSub: String = "ECMA-119 PVD Copyright Marker & Protection Flag Active",
    val copyProtectionInactiveSub: String = "Standard unprotected optical data sectors",
    val copyProtectionDesc: String = "Optical discs (CD, DVD, or console discs) can include anti-copying mechanisms in their data structure, file layout, or encryption. Standard .ISO files only capture plain 2048-byte data sectors, so they often fail to preserve physical/low-level protections without raw formats like BIN/CUE or MDF/MDS.",
    val copyProtectionIsoModeNote: String = "Plain .ISO mode: DiscForge will stamp the ECMA-119 PVD Copyright/Protection identifier (COPY_PROTECTED_MEDIA;1), but 2048-byte .ISO sectors cannot hold raw subchannel or EDC/ECC protection rings.",
    val copyProtectionBinCueNote: String = "Raw BIN/CUE (2352 B/sector) active: Sync headers, EDC fields, PVD protection identifier, and CUE protection remarks (REM COPY_PROTECTION ON) will be written.",
    val switchToBinCueButton: String = "Switch to BIN/CUE (2352 B/sector)",
    val preserveLegacyAutorunTitle: String = "Preserve Legacy Windows Autorun Files",
    val preserveLegacyAutorunDesc: String = "Includes AUTORUN.INF, VCD_PLAY.EXE, and desktop.ini from the VCD archive (never executed).",

    // Boot & Output Tab
    val outputContainerFormat: String = "Output Container Format",
    val isoOutputDesc: String = "Single 2048 B/sector optical image for data CD/DVD/BD.",
    val binCueOutputDesc: String = "Raw 2352 B/sector image + CUE sheet for Audio CD (CD-DA 16-bit PCM) & VCD Mode 2 XA.",
    val binCueTrackMode: String = "BIN/CUE Track Mode",
    val cueSheetEditorTitle: String = ".CUE Sheet Editor",
    val cueSyntaxValid: String = "Syntax valid • Ready for .BIN+.CUE export",
    val syncTracks: String = "Sync Tracks",
    val loadCue: String = "Load .CUE",
    val saveCue: String = "Save .CUE",
    val cueSheetScriptLabel: String = "CUE Sheet Script (.cue)",
    val outputCategoryFilesystem: String = "ISO & Optical Filesystem (.iso)",
    val outputCategoryContainerRaw: String = "CD Track, Raw & Archive",
    val outputIso9660Desc: String = "Pure ECMA-119 ISO 9660 standard directory tree for DOS, BIOS & broad OS compatibility.",
    val outputIsoJolietDesc: String = "ISO 9660 with Joliet UCS-2 Unicode long filenames for Windows & modern desktops.",
    val outputIsoRockRidgeDesc: String = "ISO 9660 with POSIX Rock Ridge (SUSP/NM) long names & Unix metadata for Linux/BSD.",
    val outputUdfDesc: String = "Universal Disk Format (UDF 1.02 / 2.50) for DVD-Video, HD-DVD, Blu-ray & >4 GB files.",
    val outputIsoUdfBridgeDesc: String = "Hybrid ISO 9660 + UDF dual bridge readable by both legacy BIOS/DOS & modern OSes.",
    val outputCcdBinDesc: String = "CloneCD raw 2352 B/sector image (.bin) paired with CloneCD control sheet (.ccd).",
    val outputTocBinDesc: String = "cdrdao raw 2352 B/sector disc image (.bin) paired with TOC sheet (.toc) & CD-TEXT.",
    val outputNrgDesc: String = "Nero Burning ROM container (.nrg) with NER5/ETN2 single or multi-track footer.",
    val outputCsoDesc: String = "Zlib block-compressed ISO archive (.cso) with 2048-byte sector index table.",
    val outputChdDesc: String = "MAME Compressed Hunks of Data (.chd) lossless optical disc archive.",
    val outputMdfMdsDesc: String = "Alcohol 120% raw disc image (.mdf) paired with Media Descriptor sheet (.mds).",
    val outputImgRawDesc: String = "Standalone raw 2352 B/sector optical .IMG image without a sidecar cue file.",
    val audioDataIsoWarning: String = "Multi-track Audio CD and Mixed-Mode projects require BIN/CUE, TOC/BIN, CCD/BIN, MDF/MDS, or NRG to preserve audio tracks. Exporting as plain .ISO writes only data.",
    val editSheetFormat: String = "Edit .%s",
    val sheetEditorTitleFormat: String = ".%s Sheet Editor",
    val sheetSyntaxValidFormat: String = "Syntax valid • Ready for .%s export",
    val loadSheetFormat: String = "Load .%s",
    val saveSheetFormat: String = "Save .%s",
    val sheetScriptLabelFormat: String = "%s Sheet Script (.%s)",
    val audioCdNoBootNotice: String = "Audio CD (Red Book CD-DA) outputs 16-bit 44.1 kHz PCM tracks as .BIN + .CUE. El Torito bootable disc options are disabled for Audio CDs.",
    val audioCdMetadataSubcodesTitle: String = "Audio CD Disc Metadata & Subcodes",
    val editMetadataButton: String = "Edit Metadata",
    val elToritoBootableDisc: String = "El Torito Bootable Disc",
    val elToritoDesc: String = "Generates a Boot Record Volume Descriptor and Validation Boot Catalog (requires ISO 9660).",
    val selectBootImage: String = "Select Boot Image (.img / .ima / .imz / .bin / .bif / .efi)",
    val noBootImageAttached: String = "No boot image attached yet. VMs (MS-DOS, Windows 9x/ME, Linux) require an El Torito floppy (.img/.ima/.imz) or bootloader (.bin/.bif) to boot.",
    val openFloppyCreator: String = "Open Floppy Creator",
    val bootPlatformTitle: String = "Boot Platform",
    val emulationModeTitle: String = "Emulation Mode",
    val patchBootInfoTable: String = "Patch Boot Info Table",
    val patchBootInfoDesc: String = "Required for ISOLINUX, SYSLINUX & GRUB2 (cdboot/eltorito.img).",
    val sectorsToLoadLabel: String = "Sectors to Load (512B)",
    val loadSegmentLabel: String = "Load Segment (Hex)",
    val dualBiosUefiTitle: String = "Dual BIOS + UEFI Boot (Optional)",
    val addSecondaryEfi: String = "Add Secondary UEFI Boot Image (efisys.bin)",
    val configureCapacityPadding: String = "Configure Disc Capacity & Padding",

    val addAudioFiles: String = "Add Audio Files",
    val enhancedCdExtraTitle: String = "Enhanced Audio CD (CD-Extra / Blue Book)",
    val enhancedCdExtraDesc: String = "Adds Session 2 bonus data files (EXTRAS_DATA/) alongside Red Book Audio tracks.",
    val pregapPresetLabel: String = "Track Pregap Preset",
    val pregapGaplessChip: String = "Gapless (0s)",
    val pregapStandardChip: String = "Standard (2s Pause)",
    val mixedModeGuideSummary: String = "Mixed-Mode CD: Track 01 Data (MODE1/2352) + Audio Tracks 02..N",
    val composerLabel: String = "Composer (REM COMPOSER)",
    val arrangerLabel: String = "Arranger (REM ARRANGER)",
    val messageLabel: String = "Message / Notes (REM MESSAGE)",
    val autoTagTitles: String = "Auto-Tag Titles",
    val copyPermitFlagChip: String = "Copy-Permit (DCP)",
    val autoGenerateDiscId: String = "Auto ID",
    val audioTracksRootChip: String = "Audio Tracks (ROOT)",
    val sessionExtrasChip: String = "Session 2: EXTRAS_DATA/",

    val presetDescriptions: Map<FileSystemPreset, String> = emptyMap()
) {
    fun outputFormatDescription(fmt: OutputImageFormat): String = when (fmt) {
        OutputImageFormat.ISO -> isoOutputDesc
        OutputImageFormat.BIN_CUE -> binCueOutputDesc
        OutputImageFormat.CCD_BIN -> outputCcdBinDesc
        OutputImageFormat.TOC_BIN -> outputTocBinDesc
        OutputImageFormat.NRG -> outputNrgDesc
        OutputImageFormat.CSO -> outputCsoDesc
        OutputImageFormat.CHD -> outputChdDesc
        OutputImageFormat.MDF_MDS -> outputMdfMdsDesc
        OutputImageFormat.IMG_RAW -> outputImgRawDesc
    }

    fun editSheetLabel(extUpper: String): String =
        editSheetFormat.replace("%s", extUpper)

    fun sheetEditorTitle(extUpper: String): String =
        sheetEditorTitleFormat.replace("%s", extUpper)

    fun sheetSyntaxValidLabel(pairLabel: String): String =
        sheetSyntaxValidFormat.replace("%s", pairLabel)

    fun loadSheetLabel(extUpper: String): String =
        loadSheetFormat.replace("%s", extUpper)

    fun saveSheetLabel(extUpper: String): String =
        saveSheetFormat.replace("%s", extUpper)

    fun sheetScriptLabel(extUpper: String): String {
        val withFirst = sheetScriptLabelFormat.replaceFirst("%s", extUpper)
        return withFirst.replaceFirst("%s", extUpper.lowercase(Locale.ROOT))
    }
}

data class AppStrings(
    // Navigation & Destination Titles
    val navHome: String,
    val navAuthor: String,
    val navExplorer: String,
    val navTemplates: String,
    val navSettings: String,
    val back: String,
    val titleDashboard: String,
    val titleAuthor: String,
    val titleExplorer: String,
    val titleTemplates: String,
    val titleCapacity: String,
    val titleDiscDetails: String,
    val titleFloppyCreator: String,
    val titleConverter: String,
    val titleDiscUtils: String,
    val titleSettings: String,
    val titleAbout: String,
    val titleHelpGuide: String = "Help Guide",
    val titleLicense: String,
    val titleOssLicenses: String,
    val titlePrivacyPolicy: String,
    val titleAudioConverterPro: String = "Audio Converter Pro",
    val titleCapacityCalculator: String = "Calculator Capacity",
    val titleV2BetaLab: String = "DiscForge v2 (Beta)",

    // Dashboard
    val heroBadge: String,
    val openWorkspace: String,
    val sectionProjectStorage: String,
    val sectionDiscDetails: String,
    val sectionTools: String,
    val dashNewDiscTitle: String,
    val dashNewDiscSub: String,
    val dashOpenIsoTitle: String,
    val dashOpenIsoSub: String,
    val dashExtractIsoTitle: String,
    val dashExtractIsoSub: String,
    val dashBrowseContentsTitle: String,
    val dashBrowseContentsSub: String,
    val dashTemplatesTitle: String,
    val dashTemplatesSub: String,
    val dashFloppyTitle: String,
    val dashFloppySub: String,
    val dashConverterTitle: String,
    val dashConverterSub: String,
    val dashDiscUtilsTitle: String,
    val dashDiscUtilsSub: String,
    val dashCustomCapacityTitle: String,
    val dashCustomCapacitySub: String,
    val dashDiscDetailsTitle: String,
    val dashDiscDetailsSub: String,
    val dashSettingsTitle: String,
    val dashSettingsSub: String,
    val dashAboutTitle: String,
    val dashAboutSub: String,
    val dashAudioConverterProTitle: String = "Audio Converter Pro",
    val dashAudioConverterProSub: String = "MP3 / OGG / M4A / FLAC / WAV",
    val dashCapacityCalcTitle: String = "Calculator Capacity",
    val dashCapacityCalcSub: String = "Disc size, tracks & overhead",
    val dashV2BetaTitle: String = "DiscForge v2 (Beta)",
    val dashV2BetaSub: String = "Diff, Split, Manifest, Patch & Scan",

    // DiscUsageIndicator & DiscDetailsDashboard
    val targetMedia: String,
    val filesAdded: String,
    val fsOverhead: String,
    val remaining: String,
    val overLimit: String,
    val estImage: String,
    val capacity: String,
    val targetDisc: String,
    val discDetailsEmptyHint: String,
    val loadOpticalDisc: String,
    val autoDetect: String,
    val discType: String,
    val discCapacity: String,
    val remainingFreeSpace: String,
    val imageFormat: String,
    val browseFiles: String,
    val fullDiscDetails: String,
    val openAnother: String,

    // Authoring
    val tabDiscContent: String,
    val tabFilesystemInfo: String,
    val tabBootOutput: String,
    val capacityButton: String,
    val createButton: String,
    val addFiles: String,
    val addAudioTracks: String,
    val addFolder: String,
    val newFolder: String,
    val clearAll: String,
    val albumAndSubcodes: String,
    val editCue: String,

    // Explorer
    val explorerTitle: String,
    val explorerSubtitle: String,
    val openCue: String,
    val openImage: String,
    val clearButton: String,
    val clearDiscButton: String,
    val noImageLoaded: String,
    val noImageDesc: String,
    val extractAll: String,
    val extractZip: String,
    val selectButton: String,
    val doneSelect: String,
    val editInAuthor: String,
    val viewCue: String,
    val copyProtectionDetected: String,
    val audioCdRipperTitle: String,
    val discDetailsDashboardTitle: String,
    val openIso: String,

    // Templates
    val templatesHeader: String,
    val templatesDesc: String,
    val allCategories: String,
    val legacyVcdTitle: String,
    val activeChip: String,

    // Settings & About
    val appearance: String,
    val themeSystem: String,
    val themeLight: String,
    val themeDark: String,
    val dynamicColorTitle: String = "Dynamic Color Matching",
    val dynamicColorDesc: String = "Adapt Material 3 accents and surfaces to your wallpaper colors (Android 12+).",
    val languageSection: String,
    val languageDescription: String,
    val selectLanguageTitle: String,
    val searchLanguagesHint: String,
    val systemDefault: String,
    val authoringDefaults: String,
    val preserveLegacyVcdTitle: String,
    val preserveLegacyVcdDesc: String,
    val verifyIntegrityTitle: String,
    val verifyIntegrityDesc: String,
    val aboutButton: String,
    val legalSectionTitle: String,
    val appLicense: String,
    val ossLicenses: String,
    val privacyPolicy: String,
    val aboutTitle: String,
    val creatorTitle: String,
    val followSocial: String,
    val close: String,

    // Extended Author ISO, Templates, Converter & Help Guide Packs
    val author: AuthorExtendedStrings = AuthorExtendedStrings(),
    val templates: TemplatesStrings = TemplatesStrings(),
    val converter: ConverterStrings = ConverterStrings(),
    val helpGuide: HelpGuideStrings = HelpGuideStrings()
) {
    fun destinationTitle(dest: AppDestination): String = when (dest) {
        AppDestination.DASHBOARD -> titleDashboard
        AppDestination.AUTHOR -> titleAuthor
        AppDestination.EXPLORER -> titleExplorer
        AppDestination.TEMPLATES -> titleTemplates
        AppDestination.CAPACITY -> titleCapacity
        AppDestination.PROPERTIES -> titleDiscDetails
        AppDestination.FLOPPY_CREATOR -> titleFloppyCreator
        AppDestination.CONVERTER -> titleConverter
        AppDestination.AUDIO_CONVERTER_PRO -> titleAudioConverterPro
        AppDestination.CAPACITY_CALCULATOR -> titleCapacityCalculator
        AppDestination.DISCUTILS -> titleDiscUtils
        AppDestination.V2_BETA_LAB -> titleV2BetaLab
        AppDestination.SETTINGS -> titleSettings
        AppDestination.ABOUT -> titleAbout
        AppDestination.HELP_GUIDE -> helpGuide.titleHelpGuide
        AppDestination.LICENSE -> titleLicense
        AppDestination.OPEN_SOURCE_LICENSES -> titleOssLicenses
        AppDestination.PRIVACY_POLICY -> titlePrivacyPolicy
    }
}

val LocalAppStrings = staticCompositionLocalOf { EnglishStrings }

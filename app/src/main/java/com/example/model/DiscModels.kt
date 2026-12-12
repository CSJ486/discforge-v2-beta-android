package com.example.model

import android.net.Uri

enum class Iso9660Level(val label: String, val maxNameLength: Int, val allowsMultiExtent: Boolean) {
    LEVEL_1("Level 1 (8.3 DOS)", 12, false),
    LEVEL_2("Level 2 (31 chars)", 31, false),
    LEVEL_3("Level 3 (>4GB Multi-Extent)", 31, true)
}

enum class UdfRevision(val code: Int, val label: String, val nsrDescriptor: String) {
    REV_1_02(0x0102, "UDF 1.02", "NSR02"),
    REV_1_50(0x0150, "UDF 1.50", "NSR02"),
    REV_2_00(0x0200, "UDF 2.00", "NSR03"),
    REV_2_01(0x0201, "UDF 2.01", "NSR03"),
    REV_2_50(0x0250, "UDF 2.50", "NSR03"),
    REV_2_60(0x0260, "UDF 2.60", "NSR03")
}

enum class FileSystemPreset(
    val displayName: String,
    val shortCode: String,
    val description: String,
    val hasIso9660: Boolean,
    val hasJoliet: Boolean,
    val hasUdf: Boolean,
    val defaultUdfRevision: UdfRevision = UdfRevision.REV_1_02
) {
    ISO_9660(
        displayName = "ISO 9660",
        shortCode = "ISO9660",
        description = "Standard cross-platform optical filesystem (Level 1/2/3)",
        hasIso9660 = true,
        hasJoliet = false,
        hasUdf = false
    ),
    ISO_9660_JOLIET(
        displayName = "ISO 9660 + Joliet",
        shortCode = "ISO+Joliet",
        description = "ISO 9660 with Unicode long filenames up to 64 chars",
        hasIso9660 = true,
        hasJoliet = true,
        hasUdf = false
    ),
    UDF_ONLY(
        displayName = "UDF (Universal Disk Format)",
        shortCode = "UDF",
        description = "Modern optical filesystem supporting large files & Unicode",
        hasIso9660 = false,
        hasJoliet = false,
        hasUdf = true,
        defaultUdfRevision = UdfRevision.REV_2_01
    ),
    ISO_9660_UDF(
        displayName = "ISO 9660 + UDF Bridge",
        shortCode = "ISO+UDF",
        description = "Interoperable bridge sharing extents between ISO 9660 & UDF",
        hasIso9660 = true,
        hasJoliet = false,
        hasUdf = true,
        defaultUdfRevision = UdfRevision.REV_1_02
    ),
    ISO_9660_JOLIET_UDF(
        displayName = "ISO 9660 + Joliet + UDF",
        shortCode = "ISO+Jol+UDF",
        description = "Maximum compatibility across legacy BIOS, Windows, macOS & Linux",
        hasIso9660 = true,
        hasJoliet = true,
        hasUdf = true,
        defaultUdfRevision = UdfRevision.REV_1_02
    ),
    UDF_BRIDGE(
        displayName = "UDF Bridge (DVD Compatible)",
        shortCode = "UDF Bridge",
        description = "ECMA-167 / OSTA UDF 1.02 + ISO 9660 bridge for DVD players & OSes",
        hasIso9660 = true,
        hasJoliet = false,
        hasUdf = true,
        defaultUdfRevision = UdfRevision.REV_1_02
    )
}

enum class OutputImageFormat(
    val extension: String,
    val label: String,
    val sidecarExtension: String? = null,
    val isRaw2352: Boolean = false
) {
    ISO("iso", "Standard ISO Image (.iso)", null, false),
    BIN_CUE("bin", "BIN / CUE (.bin + .cue)", "cue", true),
    CCD_BIN("bin", "CCD / BIN (.bin + .ccd)", "ccd", true),
    TOC_BIN("bin", "TOC / BIN (.bin + .toc)", "toc", true),
    NRG("nrg", "Nero Image (.nrg)", null, false),
    CSO("cso", "Compressed ISO / CSO (.cso)", null, false),
    CHD("chd", "MAME CHD (.chd)", null, true),
    MDF_MDS("mdf", "MDF / MDS (.mdf + .mds)", "mds", true),
    IMG_RAW("img", "Raw Optical IMG (.img)", null, false);

    val hasSidecarSheet: Boolean
        get() = sidecarExtension in setOf("cue", "toc", "ccd", "mds")

    val isContainerArchive: Boolean
        get() = this == NRG || this == CSO || this == CHD

    val primaryPlusSidecarLabel: String
        get() = if (sidecarExtension != null) {
            "${extension.uppercase()}+${sidecarExtension.uppercase()}"
        } else {
            extension.uppercase()
        }
}

enum class SectorMode(
    val label: String,
    val physicalSectorBytes: Int,
    val userDataBytes: Int,
    val description: String
) {
    MODE_1_2048("Mode 1 (2048 B)", 2048, 2048, "Standard data CD/DVD/BD sector layout"),
    MODE_2_FORM_1_2048("Mode 2 Form 1 (2048 B)", 2352, 2048, "CD-ROM XA data sector inside 2352-byte raw frame"),
    MODE_2_FORM_2_2324("Mode 2 Form 2 (2324 B)", 2352, 2324, "VCD/SVCD MPEG payload sector inside 2352-byte raw frame"),
    AUDIO_2352("CD-DA Audio (2352 B)", 2352, 2352, "Raw PCM audio track sector (BIN/CUE only)")
}

data class FileSystemConfig(
    val preset: FileSystemPreset = FileSystemPreset.ISO_9660_JOLIET,
    val isoLevel: Iso9660Level = Iso9660Level.LEVEL_2,
    val includeJoliet: Boolean = true,
    val includeRockRidge: Boolean = false,
    val includeUdf: Boolean = false,
    val udfRevision: UdfRevision = UdfRevision.REV_1_02,
    val outputFormat: OutputImageFormat = OutputImageFormat.ISO,
    val sectorMode: SectorMode = SectorMode.MODE_1_2048,
    val copyProtectionEnabled: Boolean = false
) {
    val usesIso9660: Boolean get() = preset.hasIso9660
    val usesJoliet: Boolean get() = preset.hasJoliet || (preset.hasIso9660 && includeJoliet)
    val usesUdf: Boolean get() = preset.hasUdf || includeUdf

    fun summaryLabel(): String {
        val parts = mutableListOf<String>()
        if (usesIso9660) parts.add("ISO 9660 ${isoLevel.name.replace('_', ' ')}")
        if (usesJoliet) parts.add("Joliet")
        if (includeRockRidge && usesIso9660) parts.add("Rock Ridge")
        if (usesUdf) parts.add(udfRevision.label)
        if (copyProtectionEnabled) parts.add("Copy-Protected")
        return parts.joinToString(" + ")
    }
}

enum class CapacityUnit(val label: String, val multiplierBytes: Long) {
    BYTES("Bytes", 1L),
    KB("KB (1024 B)", 1024L),
    MB("MB (1024 KB)", 1024L * 1024L),
    GB("GB (1024 MB)", 1024L * 1024L * 1024L)
}

enum class DiscMediaPreset(
    val displayName: String,
    val category: String,
    val defaultSectors: Long,
    val defaultSectorMode: SectorMode,
    val isConfigurable: Boolean
) {
    CD_ROM_650("CD-ROM 650 MB", "CD", 333_000L, SectorMode.MODE_1_2048, false),
    CD_R_700("CD-R 700 MB", "CD", 360_000L, SectorMode.MODE_1_2048, false),
    MINI_CD("Mini CD (185 MB)", "CD", 94_500L, SectorMode.MODE_1_2048, true),
    CUSTOM_CD("Custom CD Size", "CD", 360_000L, SectorMode.MODE_1_2048, true),
    DVD_5("DVD-5 Single Layer (4.7 GB)", "DVD", 2_295_104L, SectorMode.MODE_1_2048, false),
    DVD_9("DVD-9 Dual Layer (8.5 GB)", "DVD", 4_173_824L, SectorMode.MODE_1_2048, false),
    MINI_DVD("Mini DVD (1.46 GB)", "DVD", 714_544L, SectorMode.MODE_1_2048, true),
    CUSTOM_DVD("Custom DVD Size", "DVD", 2_295_104L, SectorMode.MODE_1_2048, true),
    BLURAY_25("Blu-ray BD-R (25 GB)", "BD", 12_219_392L, SectorMode.MODE_1_2048, false),
    CUSTOM_BLURAY("Custom Blu-ray Size", "BD", 12_219_392L, SectorMode.MODE_1_2048, true),
    HD_DVD_15("HD-DVD Single Layer (15 GB)", "HD-DVD", 7_324_218L, SectorMode.MODE_1_2048, false),
    HD_DVD_30("HD-DVD Dual Layer (30 GB)", "HD-DVD", 14_648_437L, SectorMode.MODE_1_2048, false),
    CUSTOM_HD_DVD("Custom HD-DVD Size", "HD-DVD", 7_324_218L, SectorMode.MODE_1_2048, true),
    CUSTOM("Custom Capacity", "Custom", 360_000L, SectorMode.MODE_1_2048, true)
}

data class DiscCapacityConfig(
    val mediaPreset: DiscMediaPreset = DiscMediaPreset.CD_R_700,
    val totalSectors: Long = mediaPreset.defaultSectors,
    val sectorMode: SectorMode = mediaPreset.defaultSectorMode,
    val fullCapacityPadding: Boolean = false
) {
    val totalUserCapacityBytes: Long get() = totalSectors * sectorMode.userDataBytes
    val totalPhysicalCapacityBytes: Long get() = totalSectors * sectorMode.physicalSectorBytes
}

data class DiscCapacityStats(
    val totalCapacityBytes: Long,
    val usedDataBytes: Long,
    val metadataOverheadBytes: Long,
    val estimatedImageBytes: Long,
    val availableCapacityBytes: Long,
    val fileCount: Int,
    val folderCount: Int,
    val totalSectorsRequired: Long,
    val discTotalSectors: Long,
    val percentConsumed: Float,
    val exceedsCapacity: Boolean
)

data class DiscCompressionEstimate(
    val originalBytes: Long,
    val estimatedCompressedBytes: Long,
    val compressionRatioPercent: Float,
    val spaceSavingsPercent: Float,
    val compressibleBytes: Long,
    val incompressibleBytes: Long,
    val dominantContentNote: String,
    val isManualOverride: Boolean = false,
    val manualRatioPercent: Int? = null
)

data class DiscMetadata(
    val volumeLabel: String = "DISCFORGE_DISC",
    val systemId: String = "ANDROID_DISCFORGE",
    val publisherId: String = "",
    val applicationId: String = "DISCFORGE_AUTHORING_ENGINE",
    val creationTimestampMillis: Long = System.currentTimeMillis()
)

enum class BootEmulationType(val code: Int, val label: String, val fixedSectors: Int?) {
    NO_EMULATION(0x00, "No Emulation", null),
    FLOPPY_1_20(0x01, "1.2 MB Floppy", 1),
    FLOPPY_1_44(0x02, "1.44 MB Floppy", 1),
    FLOPPY_2_88(0x03, "2.88 MB Floppy", 1),
    HARD_DISK(0x04, "Hard Disk Emulation", 1)
}

enum class BootPlatform(val code: Int, val label: String) {
    X86_BIOS(0x00, "80x86 / Legacy BIOS"),
    EFI(0xEF, "UEFI / EFI")
}

data class BootConfig(
    val enabled: Boolean = false,
    val bootImageName: String = "",
    val bootImageSource: FileContentSource? = null,
    val bootImageSize: Long = 0L,
    val emulationType: BootEmulationType = BootEmulationType.NO_EMULATION,
    val platform: BootPlatform = BootPlatform.X86_BIOS,
    val loadSegment: Int = 0x07C0,
    val sectorsToLoad: Int = 4,
    val patchBootInfoTable: Boolean = false,
    val secondaryEfiSource: FileContentSource? = null,
    val secondaryEfiName: String = "",
    val secondaryEfiSize: Long = 0L
)

sealed interface FileContentSource {
    val sizeBytes: Long

    data class SafUri(
        val uriString: String,
        override val sizeBytes: Long,
        val displayName: String
    ) : FileContentSource {
        val uri: Uri get() = Uri.parse(uriString)
    }

    data class LocalFile(
        val path: String,
        override val sizeBytes: Long
    ) : FileContentSource

    data class AssetZipEntry(
        val zipAssetPath: String,
        val entryPath: String,
        override val sizeBytes: Long
    ) : FileContentSource

    data class IsoExtentSlice(
        val uriString: String,
        val extentLba: Long,
        override val sizeBytes: Long,
        val displayName: String
    ) : FileContentSource {
        val uri: Uri get() = Uri.parse(uriString)
    }

    data class LocalIsoExtentSlice(
        val filePath: String,
        val extentLba: Long,
        override val sizeBytes: Long
    ) : FileContentSource

    data class InMemoryBytes(
        val bytes: ByteArray
    ) : FileContentSource {
        override val sizeBytes: Long get() = bytes.size.toLong()
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is InMemoryBytes) return false
            return bytes.contentEquals(other.bytes)
        }
        override fun hashCode(): Int = bytes.contentHashCode()
    }
}

sealed interface DiscEntry {
    val id: String
    val name: String
    val parentId: String?
    val modifiedAtMillis: Long
}

data class DiscFolder(
    override val id: String,
    override val name: String,
    override val parentId: String?,
    override val modifiedAtMillis: Long = System.currentTimeMillis(),
    val children: List<DiscEntry> = emptyList()
) : DiscEntry

data class DiscFile(
    override val id: String,
    override val name: String,
    override val parentId: String?,
    override val modifiedAtMillis: Long = System.currentTimeMillis(),
    val source: FileContentSource,
    val extension: String = name.substringAfterLast('.', "").uppercase(),
    val isTemplateLegacyFile: Boolean = false
) : DiscEntry

enum class DiscSortField {
    NAME, SIZE, TYPE
}

enum class ValidationSeverity {
    INFO, WARNING, ERROR
}

data class FilenameValidationIssue(
    val entryId: String,
    val originalName: String,
    val suggestedName: String,
    val reason: String,
    val severity: ValidationSeverity
)

enum class DiscTemplateCategory(val label: String) {
    CD("CD Templates"),
    DVD("DVD Templates"),
    SPECIAL("Boot & High-Capacity")
}

enum class DiscTemplateId {
    BLANK_DATA_CD,
    BLANK_CD_ROM,
    VCD_2_0,
    SVCD,
    AUDIO_CD,
    AUDIO_DATA_CD,
    BLANK_DVD,
    DVD_DATA_DISC,
    DVD_VIDEO,
    BOOTABLE_DVD,
    BOOTABLE_DATA_CD,
    BOOTABLE_DATA_DVD,
    MIXED_DATA_DISC,
    SOFTWARE_INSTALL_DISC,
    RECOVERY_DISC,
    BLURAY_DATA_DISC,
    HD_DVD_DISC
}

data class DiscTemplateSpec(
    val id: DiscTemplateId,
    val title: String,
    val subtitle: String,
    val description: String,
    val category: DiscTemplateCategory,
    val defaultFileSystem: FileSystemConfig,
    val defaultCapacity: DiscCapacityConfig,
    val defaultVolumeLabel: String,
    val complianceNote: String? = null,
    val supportsLegacyAutorunToggle: Boolean = false
)

data class ImageCreationProgress(
    val currentOperation: String,
    val bytesWritten: Long,
    val totalBytes: Long,
    val currentFilename: String,
    val sectorsWritten: Long,
    val totalSectors: Long,
    val isCompleted: Boolean = false,
    val isCancelled: Boolean = false,
    val errorMessage: String? = null
) {
    val percentage: Float
        get() = if (totalBytes <= 0L) 0f else (bytesWritten.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
}

data class InspectedDiscEntry(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val extentLba: Long,
    val modifiedTimestamp: String,
    val inlineData: ByteArray? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is InspectedDiscEntry) return false
        return path == other.path &&
            name == other.name &&
            isDirectory == other.isDirectory &&
            sizeBytes == other.sizeBytes &&
            extentLba == other.extentLba &&
            modifiedTimestamp == other.modifiedTimestamp &&
            (inlineData?.contentEquals(other.inlineData) ?: (other.inlineData == null))
    }

    override fun hashCode(): Int {
        var result = path.hashCode()
        result = 31 * result + name.hashCode()
        result = 31 * result + isDirectory.hashCode()
        result = 31 * result + sizeBytes.hashCode()
        result = 31 * result + extentLba.hashCode()
        result = 31 * result + modifiedTimestamp.hashCode()
        result = 31 * result + (inlineData?.contentHashCode() ?: 0)
        return result
    }
}

data class IntegrityCheckResult(
    val isValid: Boolean,
    val summary: String,
    val checks: List<String>,
    val warnings: List<String>
)

data class InspectedBootEntry(
    val platform: BootPlatform,
    val emulationType: BootEmulationType,
    val bootable: Boolean,
    val loadSegment: Int,
    val systemType: Int,
    val sectorCount: Int,
    val bootImageLba: Long,
    val estimatedSizeBytes: Long,
    val hasBootInfoTable: Boolean = false
)

data class ImageInspectionResult(
    val filename: String,
    val uriString: String,
    val imageFormat: String,
    val filesystemSummary: String,
    val iso9660Level: String?,
    val hasJoliet: Boolean,
    val hasRockRidge: Boolean,
    val udfRevision: String?,
    val volumeLabel: String,
    val systemId: String,
    val publisherId: String,
    val applicationId: String,
    val totalImageBytes: Long,
    val sectorCount: Long,
    val sectorSize: Int,
    val fileCount: Int,
    val directoryCount: Int,
    val creationTimestamp: String,
    val discCapacityProfile: String,
    val isBootable: Boolean,
    val bootDetails: String?,
    val bootEntries: List<InspectedBootEntry> = emptyList(),
    val entries: List<InspectedDiscEntry>,
    val integrity: IntegrityCheckResult,
    val isAudioCd: Boolean = false,
    val audioTracks: List<InspectedAudioTrack> = emptyList(),
    val cueSheetSource: String? = null,
    val hasCopyProtection: Boolean = false,
    val copyProtectionScheme: String? = null,
    val copyProtectionDetails: String? = null,
    val cueFileTracks: List<InspectedCueFileTrack> = emptyList()
)

enum class DiscAuthoringMode {
    STANDARD_DATA,
    AUDIO_CD_STANDARD,
    AUDIO_CD_ENHANCED,
    MIXED_AUDIO_DATA
}

data class ImageChecksumResult(
    val md5: String,
    val sha1: String,
    val sha256: String,
    val byteCount: Long
)

enum class CueSubcodeFlag(val code: String, val label: String) {
    DCP("DCP", "DCP (Digital Copy Permitted)"),
    FOUR_CH("4CH", "4CH (Quad / 4-Channel Audio)"),
    PRE("PRE", "PRE (50/15µs Pre-Emphasis)"),
    SCMS("SCMS", "SCMS (Serial Copy Management)")
}

data class AudioCdDiscMetadata(
    val albumTitle: String = "",
    val albumPerformer: String = "",
    val songwriter: String = "",
    val composer: String = "",
    val arranger: String = "",
    val genre: String = "Audio CD",
    val date: String = "",
    val catalogMcn: String = "",
    val discId: String = "",
    val comment: String = "Authored with DiscForge Audio CD Engine (16-bit 44.1 kHz PCM)",
    val message: String = "",
    val isEnhancedCdExtra: Boolean = false
)

data class AudioTrackMetadata(
    val title: String = "",
    val performer: String = "",
    val songwriter: String = "",
    val isrc: String = "",
    val flags: Set<CueSubcodeFlag> = emptySet(),
    val pregapMsf: String = "",
    val postgapMsf: String = "",
    val index00PauseFrames: Long = 0L,
    val cdgLyricsText: String = "",
    val cdgLyricsFilename: String = "",
    val cdgEnabled: Boolean = false,
    val cdgPalette: CdgPalettePreset = CdgPalettePreset.CLASSIC_BLUE
)

enum class CdgPalettePreset(
    val label: String,
    val bgArgb: Int,
    val primaryTextArgb: Int,
    val highlightArgb: Int,
    val borderArgb: Int
) {
    CLASSIC_BLUE("Classic Blue Karaoke", 0xFF0A1D56.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFD60A.toInt(), 0xFF071238.toInt()),
    OBSIDIAN_GOLD("Obsidian Gold", 0xFF10131A.toInt(), 0xFFE2E8F0.toInt(), 0xFFF59E0B.toInt(), 0xFF090B10.toInt()),
    CYAN_NEON("Cyber Cyan", 0xFF071E26.toInt(), 0xFFE0F7FA.toInt(), 0xFF00E5FF.toInt(), 0xFF041117.toInt()),
    EMERALD_STAGE("Emerald Concert", 0xFF062C1E.toInt(), 0xFFECFDF5.toInt(), 0xFF34D399.toInt(), 0xFF031810.toInt())
}

data class CdgLyricLine(
    val timestampMs: Long,
    val text: String
)

data class CdgParsedLyrics(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val lines: List<CdgLyricLine> = emptyList(),
    val isSyncedLrc: Boolean = false
)

enum class AudioRipFormat(val extension: String, val mimeType: String, val label: String) {
    WAV("wav", "audio/wav", "WAV (16-bit 44.1 kHz PCM)"),
    FLAC("flac", "audio/flac", "FLAC (Lossless 16-bit)")
}

data class AudioPreviewState(
    val trackNumber: Int,
    val trackTitle: String,
    val currentMsf: String = "00:00:00",
    val totalMsf: String = "00:00:00",
    val progress: Float = 0f,
    val isPlaying: Boolean = true
)

data class InspectedAudioTrack(
    val trackNumber: Int,
    val title: String,
    val performer: String = "",
    val isrc: String = "",
    val flags: Set<CueSubcodeFlag> = emptySet(),
    val startSector: Long,
    val sectorCount: Long,
    val durationMsf: String,
    val binUriString: String,
    val binFilename: String = "",
    val fileIndex: Int = 0,
    val sectorByteSize: Int = 2352,
    val startByteOffsetInFile: Long = 0L,
    val hasCdgSubchannel: Boolean = false
)

data class InspectedCueFileTrack(
    val trackNumber: Int,
    val trackMode: String,
    val isAudio: Boolean,
    val fileIndex: Int,
    val binFilename: String,
    val title: String = "",
    val binUriString: String = "",
    val fileByteSize: Long = 0L,
    val startSectorInFile: Long = 0L,
    val sectorCount: Long = 0L,
    val durationMsf: String = "--:--:--",
    val isAttached: Boolean = false,
    val sectorByteSize: Int = 2352,
    val startByteOffsetInFile: Long = 0L,
    val hasCdgSubchannel: Boolean = false
)

enum class FloppyPreset(
    val label: String,
    val tracks: Int,
    val heads: Int,
    val sectorsPerTrack: Int,
    val mediaByte: Int,
    val sectorsPerCluster: Int,
    val rootDirEntries: Int,
    val sectorsPerFat: Int,
    val bootEmulation: BootEmulationType?
) {
    FLOPPY_360K("360 KB (5.25\" DS/DD)", 40, 2, 9, 0xFD, 2, 112, 2, null),
    FLOPPY_720K("720 KB (3.5\" DS/DD)", 80, 2, 9, 0xF9, 2, 112, 3, null),
    FLOPPY_1_20M("1.2 MB (5.25\" DS/HD)", 80, 2, 15, 0xF9, 1, 224, 7, BootEmulationType.FLOPPY_1_20),
    FLOPPY_1_44M("1.44 MB (3.5\" DS/HD)", 80, 2, 18, 0xF0, 1, 224, 9, BootEmulationType.FLOPPY_1_44),
    FLOPPY_1_68M_DMF("1.68 MB DMF (3.5\" MS)", 80, 2, 21, 0xF0, 2, 224, 5, null),
    FLOPPY_2_88M("2.88 MB (3.5\" DS/ED)", 80, 2, 36, 0xF0, 2, 240, 9, BootEmulationType.FLOPPY_2_88),
    CUSTOM("Custom CHS Floppy", 80, 2, 18, 0xF0, 1, 224, 9, BootEmulationType.FLOPPY_1_44);

    val totalSectors: Int get() = tracks * heads * sectorsPerTrack
    val totalBytes: Long get() = totalSectors.toLong() * 512L
}

enum class ConvertFormatCategory(val label: String) {
    FILESYSTEM("ISO & Optical Filesystem"),
    CONTAINER_RAW("CD Track, Raw & Archive")
}

enum class DiscConvertFormat(
    val extension: String,
    val label: String,
    val description: String,
    val sidecarExtension: String? = null,
    val category: ConvertFormatCategory = ConvertFormatCategory.CONTAINER_RAW,
    val isFilesystemRebuild: Boolean = false
) {
    ISO_9660(
        extension = "iso",
        label = "ISO 9660 (.iso)",
        description = "Rebuilds pure ECMA-119 ISO 9660 filesystem (DOS, legacy BIOS & retro systems)",
        category = ConvertFormatCategory.FILESYSTEM,
        isFilesystemRebuild = true
    ),
    ISO_9660_JOLIET(
        extension = "iso",
        label = "ISO 9660 + Joliet (.iso)",
        description = "Rebuilds ISO 9660 with Joliet UCS-2 Unicode long filenames (Windows & cross-OS)",
        category = ConvertFormatCategory.FILESYSTEM,
        isFilesystemRebuild = true
    ),
    ISO_9660_ROCK_RIDGE(
        extension = "iso",
        label = "ISO 9660 + Rock Ridge (.iso)",
        description = "Rebuilds ISO 9660 with POSIX Rock Ridge long names & permissions (Linux / Unix)",
        category = ConvertFormatCategory.FILESYSTEM,
        isFilesystemRebuild = true
    ),
    UDF(
        extension = "iso",
        label = "UDF (.iso)",
        description = "Rebuilds pure Universal Disk Format (UDF 1.02–2.60) for large files & DVD/BD",
        category = ConvertFormatCategory.FILESYSTEM,
        isFilesystemRebuild = true
    ),
    ISO_UDF_BRIDGE(
        extension = "iso",
        label = "ISO 9660 + UDF Bridge (.iso)",
        description = "Rebuilds hybrid ISO 9660 / Joliet + UDF bridge for DVD players & modern OSes",
        category = ConvertFormatCategory.FILESYSTEM,
        isFilesystemRebuild = true
    ),
    ISO(
        extension = "iso",
        label = "ISO Direct Copy (.iso)",
        description = "Raw 2048 B/sector copy (preserves original descriptors, console & boot sectors)"
    ),
    BIN_CUE(
        extension = "bin",
        label = "BIN / CUE (.bin + .cue)",
        description = "Raw 2352 B/sector image with CUE track sheet",
        sidecarExtension = "cue"
    ),
    CCD_IMG(
        extension = "img",
        label = "CCD / IMG (.img + .ccd)",
        description = "CloneCD raw optical image + .ccd TOC & track descriptor",
        sidecarExtension = "ccd"
    ),
    TOC_BIN(
        extension = "bin",
        label = "TOC / BIN (.bin + .toc)",
        description = "Raw 2352 B/sector CD image + cdrdao .toc track descriptor",
        sidecarExtension = "toc"
    ),
    NRG(
        extension = "nrg",
        label = "Nero Image (.nrg)",
        description = "Nero Burning ROM optical image with NER5 / ETN2 track trailer"
    ),
    CSO(
        extension = "cso",
        label = "Compressed ISO / CSO (.cso)",
        description = "CISO v1 Zlib-compressed 2048 B sector archive"
    ),
    CHD(
        extension = "chd",
        label = "MAME CHD (.chd)",
        description = "Compressed Hunks of Data optical archive with track metadata"
    ),
    MDF_MDS(
        extension = "mdf",
        label = "MDF / MDS (.mdf + .mds)",
        description = "Alcohol 120% raw 2352 B image + Media Descriptor sidecar",
        sidecarExtension = "mds"
    ),
    IMG_RAW(
        extension = "img",
        label = "Raw Optical IMG (.img)",
        description = "Unpacked 2048 B/sector raw optical image"
    )
}

enum class ChdOutputMode(val label: String, val shortLabel: String) {
    V4_ZLIB("CHD v4 (Zlib Compressed)", "v4 Zlib"),
    V5_UNCOMPRESSED("CHD v5 (Uncompressed 4B Map)", "v5 Uncompressed")
}

enum class ConverterSectorOverride(val label: String) {
    AUTO("Auto (Detect from Source)"),
    MODE_1("Force Mode 1 (2048 B Data)"),
    MODE_2_XA("Force Mode 2 / XA (CD-ROM XA)")
}

data class DiscTrackDescriptor(
    val trackNumber: Int,
    val modeLabel: String, // "MODE1", "MODE1_RAW", "MODE2_RAW", "AUDIO", "CDG"
    val sectorSize: Int = 2352,
    val startLba: Long = 0L,
    val frameCount: Long = 0L,
    val pregapFrames: Long = 0L,
    val controlFlags: Int = 0x14,
    val isAudio: Boolean = false,
    val isMode2: Boolean = false,
    val hasSubchannel: Boolean = false
)

data class ParsedCueOrCcdSheet(
    val formatLabel: String, // "CloneCD (.ccd)" or "CUE Sheet (.cue)"
    val version: String = "3",
    val sessions: Int = 1,
    val tocEntries: Int = 0,
    val dataTracksScrambled: Boolean = false,
    val referencedImageFilename: String? = null,
    val tracks: List<DiscTrackDescriptor> = emptyList(),
    val rawText: String = ""
)

data class ChdImageHeaderInfo(
    val version: Int,
    val compressionLabel: String,
    val isReadableCodec: Boolean,
    val logicalBytes: Long,
    val hunkBytes: Int,
    val unitBytes: Int,
    val totalHunks: Int,
    val totalFrames: Long,
    val rawSha1Hex: String,
    val sha1Hex: String,
    val tracks: List<DiscTrackDescriptor> = emptyList(),
    val metadataTags: List<String> = emptyList(),
    val unsupportedCodecReason: String? = null
)

data class DiscConversionOptions(
    val sectorOverride: ConverterSectorOverride = ConverterSectorOverride.AUTO,
    val chdOutputMode: ChdOutputMode = ChdOutputMode.V4_ZLIB,
    val chdZlibLevel: Int = 6,
    val csoZlibLevel: Int = 6,
    val ccdInclude2448Subchannel: Boolean = false,
    val verifyChecksums: Boolean = true,
    val isoLevel: Iso9660Level = Iso9660Level.LEVEL_2,
    val udfRevision: UdfRevision = UdfRevision.REV_2_01,
    val bridgeIncludeJoliet: Boolean = true,
    val customVolumeLabel: String = "",
    val preserveElToritoBoot: Boolean = true
)

data class DiscConversionReport(
    val sourceFilename: String,
    val targetFormat: DiscConvertFormat,
    val primaryOutputFilename: String,
    val sidecarOutputFilename: String?,
    val inputBytes: Long,
    val outputBytes: Long,
    val sidecarBytes: Long,
    val sectorCount: Long,
    val outputSectorSize: Int,
    val sha1Hex: String?,
    val crc32Hex: String?,
    val elapsedMs: Long,
    val generatedSidecarPreview: String? = null,
    val compressionSavedPercent: Double? = null,
    val filesystemSummary: String? = null
)

enum class FileConflictAction {
    OVERWRITE,
    COPY,
    CANCEL
}

data class FileConflictPrompt(
    val id: String,
    val filename: String,
    val targetLocation: String,
    val detailMessage: String,
    val remainingConflictCount: Int = 0
)

data class FileConflictDecision(
    val action: FileConflictAction,
    val applyToAll: Boolean = false
)

data class ExplorerTaskProgress(
    val title: String,
    val detail: String,
    val percent: Int = 0,
    val completedItems: Int = 0,
    val totalItems: Int = 0,
    val bytesProcessed: Long = 0L,
    val totalBytes: Long = 0L,
    val isRunning: Boolean = true,
    val isCompleted: Boolean = false,
    val isError: Boolean = false
) {
    val fraction: Float
        get() = (percent.coerceIn(0, 100)) / 100f
}

enum class OpticalDiscType(
    val label: String,
    val shortCode: String,
    val standardPreset: DiscMediaPreset
) {
    CD_R("CD-R / CD-RW (700 MB)", "CD-R/RW", DiscMediaPreset.CD_R_700),
    CD_ROM("CD-ROM (650 MB)", "CD-ROM", DiscMediaPreset.CD_ROM_650),
    AUDIO_CD("Audio CD-DA (80 min)", "Audio CD", DiscMediaPreset.CD_R_700),
    DVD("DVD (DVD-R / DVD+R / DVD-RW)", "DVD", DiscMediaPreset.DVD_5),
    DVD_DL("DVD-9 Dual Layer (8.5 GB)", "DVD-9 DL", DiscMediaPreset.DVD_9),
    HD_DVD("HD-DVD (15 GB / 30 GB)", "HD-DVD", DiscMediaPreset.HD_DVD_15),
    BLURAY("Blu-ray (BD-R / BD-RE)", "Blu-ray", DiscMediaPreset.BLURAY_25),
    CUSTOM("Custom Optical Disc", "Custom", DiscMediaPreset.CUSTOM)
}

data class LoadedDiscDetailsSummary(
    val discType: OpticalDiscType,
    val discTypeDisplay: String,
    val standardCapacityBytes: Long,
    val totalSectorsCapacity: Long,
    val usedSpaceBytes: Long,
    val payloadContentBytes: Long,
    val remainingFreeBytes: Long,
    val percentUsed: Float,
    val exceedsStandardCapacity: Boolean,
    val isFullCapacityDump: Boolean,
    val volumeLabel: String,
    val filesystemSummary: String,
    val sectorSize: Int,
    val imageFormat: String
)

enum class AudioProEngineMode(val label: String, val description: String) {
    AUTO_FFMPEG(
        "FFmpeg Native (.so)",
        "Uses APK built-in native FFmpeg .so libraries (FFmpegKit / libffmpeg.so) with automatic DSP fallback"
    ),
    BUILTIN_KOTLIN_DSP(
        "Built-in Kotlin / MediaCodec",
        "Uses DiscForge pure-Kotlin & Android MediaCodec DSP pipeline"
    )
}

enum class FfmpegBackendType {
    FFMPEG_KIT_JNI,
    LIBFFMPEG_SO_BINARY,
    UNAVAILABLE
}

data class FfmpegNativeStatus(
    val isAvailable: Boolean = false,
    val backendType: FfmpegBackendType = FfmpegBackendType.UNAVAILABLE,
    val backendLabel: String = "Kotlin DSP Fallback",
    val ffmpegVersion: String = "",
    val abiName: String = "",
    val nativeLibDir: String = "",
    val hasLibFfmpegSoBinary: Boolean = false,
    val bundledSoLibraries: List<String> = emptyList(),
    val supportedAudioEncoders: List<String> = emptyList()
)

enum class AudioProOutputFormat(
    val extension: String,
    val mimeType: String,
    val label: String,
    val description: String,
    val supportsBitrate: Boolean = false
) {
    WAV_16("wav", "audio/wav", "WAV 16-bit PCM", "Uncompressed Red Book / studio 16-bit signed PCM (.wav)"),
    WAV_24("wav", "audio/wav", "WAV 24-bit PCM", "High-resolution 24-bit studio mastering PCM (.wav)"),
    FLAC("flac", "audio/flac", "FLAC Lossless", "Bit-exact compressed lossless audio with metadata tags (.flac)"),
    MP3("mp3", "audio/mpeg", "MP3 (MPEG Layer III)", "Universal MPEG Layer III audio via FFmpeg LAME / ID3v2 & custom bitrate (.mp3)", supportsBitrate = true),
    M4A_AAC("m4a", "audio/mp4", "AAC / M4A", "MPEG-4 AAC audio via FFmpeg / hardware encoder with custom bitrate (.m4a)", supportsBitrate = true),
    OGG("ogg", "audio/ogg", "OGG Vorbis", "Open-source Ogg Vorbis audio via FFmpeg libvorbis with custom bitrate (.ogg)", supportsBitrate = true),
    OPUS("opus", "audio/opus", "Opus (FFmpeg libopus)", "Ultra-efficient modern Opus audio powered by FFmpeg libopus (.opus)", supportsBitrate = true),
    AIFF("aiff", "audio/aiff", "AIFF Uncompressed", "Big-endian Apple/Broadcast 16-bit PCM (.aiff)"),
    RAW_PCM("pcm", "application/octet-stream", "CD-DA Raw PCM", "Headerless 16-bit Red Book raw PCM stream (.pcm)")
}

data class AudioProConversionOptions(
    val outputFormat: AudioProOutputFormat = AudioProOutputFormat.WAV_16,
    val targetSampleRate: Int = 44_100,
    val stereoChannels: Boolean = true,
    val bitrateKbps: Int = 192,
    val normalizePeak: Boolean = false,
    val preampGainDb: Float = 0f,
    val removeDcOffset: Boolean = false,
    val fadeInMs: Int = 0,
    val fadeOutMs: Int = 0,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val tagTitle: String = "",
    val tagArtist: String = "",
    val tagAlbum: String = "",
    val engineMode: AudioProEngineMode = AudioProEngineMode.AUTO_FFMPEG,
    val customFfmpegFilter: String = ""
)

data class AudioProSourceMetadata(
    val filename: String,
    val uriString: String = "",
    val codecLabel: String,
    val sampleRate: Int,
    val channels: Int,
    val bitsPerSample: Int,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val waveformPeaks: List<Float> = emptyList(),
    val detectedTitle: String = "",
    val detectedArtist: String = "",
    val detectedAlbum: String = ""
)

data class AudioProConversionReport(
    val sourceFilename: String,
    val outputFilename: String,
    val outputFormat: AudioProOutputFormat,
    val outputBytes: Long,
    val targetSampleRate: Int,
    val channels: Int,
    val bitrateKbps: Int? = null,
    val durationMs: Long,
    val peakNormalizedGainDb: Float = 0f,
    val elapsedMs: Long = 0L,
    val engineUsed: String = "Built-in Kotlin DSP"
)





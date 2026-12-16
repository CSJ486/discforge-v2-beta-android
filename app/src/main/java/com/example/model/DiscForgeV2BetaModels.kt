package com.example.model

enum class DiscForgeV2BetaTab(val label: String) {
    IMAGE_DIFF("ISO Diff"),
    VOLUME_SPLIT("Split & Join"),
    MANIFEST("Manifest"),
    HEADER_PATCHER("Header Patch"),
    SURFACE_SCAN("Surface Scan")
}

enum class DiscDiffEntryStatus(val label: String) {
    IDENTICAL("Identical"),
    MODIFIED("Modified"),
    ADDED_IN_B("Added in B"),
    REMOVED_FROM_A("Only in A")
}

data class DiscDiffFileEntry(
    val path: String,
    val status: DiscDiffEntryStatus,
    val sizeA: Long? = null,
    val sizeB: Long? = null,
    val crc32A: String? = null,
    val crc32B: String? = null,
    val detail: String = ""
)

data class DiscImageDiffReport(
    val imageAName: String,
    val imageBName: String,
    val imageALabel: String,
    val imageBLabel: String,
    val imageAFilesystem: String,
    val imageBFilesystem: String,
    val imageABytes: Long,
    val imageBBytes: Long,
    val imageASectors: Long,
    val imageBSectors: Long,
    val imageABootable: Boolean,
    val imageBBootable: Boolean,
    val deepHashVerified: Boolean,
    val identicalCount: Int,
    val modifiedCount: Int,
    val addedCount: Int,
    val removedCount: Int,
    val entries: List<DiscDiffFileEntry>,
    val elapsedMs: Long
) {
    val isStructurallyIdentical: Boolean
        get() = modifiedCount == 0 && addedCount == 0 && removedCount == 0
}

enum class SplitVolumePreset(val label: String, val chunkSizeBytes: Long) {
    FAT32_4GB("FAT32 Safe (3.99 GB)", 4_290_000_000L),
    DVD_5_4_4GB("DVD-5 (4.35 GB)", 4_670_000_000L),
    CD_R_700MB("CD-R (700 MB)", 700L * 1024L * 1024L),
    USB_512MB("512 MB Parts", 512L * 1024L * 1024L),
    ARCHIVE_256MB("256 MB Parts", 256L * 1024L * 1024L),
    SHARE_100MB("100 MB Parts", 100L * 1024L * 1024L),
    CUSTOM("Custom MB", 100L * 1024L * 1024L)
}

data class SplitVolumePartInfo(
    val partIndex: Int,
    val filename: String,
    val sizeBytes: Long,
    val crc32Hex: String
)

data class DiscSplitReport(
    val sourceFilename: String,
    val totalBytes: Long,
    val chunkSizeBytes: Long,
    val parts: List<SplitVolumePartInfo>,
    val sourceSha256: String,
    val manifestFilename: String?,
    val elapsedMs: Long
)

data class DiscRejoinReport(
    val outputFilename: String,
    val partCount: Int,
    val totalBytes: Long,
    val sha256Hex: String,
    val elapsedMs: Long
)

enum class DiscManifestFormat(
    val extension: String,
    val mimeType: String,
    val label: String
) {
    SFV("sfv", "text/plain", "SFV (CRC-32)"),
    SHA256("sha256", "text/plain", "SHA-256 Sums"),
    JSON("json", "application/json", "JSON Catalog"),
    CSV("csv", "text/csv", "CSV Inventory")
}

data class DiscManifestEntry(
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val extentLba: Long,
    val crc32Hex: String,
    val sha256Hex: String
)

data class DiscManifestReport(
    val sourceFilename: String,
    val volumeLabel: String,
    val filesystemSummary: String,
    val totalImageBytes: Long,
    val sectorCount: Long,
    val fileCount: Int,
    val directoryCount: Int,
    val entries: List<DiscManifestEntry>,
    val elapsedMs: Long
)

data class IsoHeaderFields(
    val sourceFilename: String,
    val imageSizeBytes: Long,
    val pvdSectorIndex: Long,
    val jolietSvdSectorIndex: Long? = null,
    val volumeLabel: String = "",
    val systemId: String = "",
    val volumeSetId: String = "",
    val publisherId: String = "",
    val dataPreparerId: String = "",
    val applicationId: String = ""
) {
    val hasJolietDescriptor: Boolean get() = jolietSvdSectorIndex != null
}

data class IsoHeaderPatchReport(
    val outputFilename: String,
    val totalBytes: Long,
    val patchedPvdSector: Long,
    val patchedJolietSector: Long?,
    val newVolumeLabel: String,
    val outputSha256Hex: String,
    val elapsedMs: Long
)

data class SurfaceScanReport(
    val sourceFilename: String,
    val totalBytes: Long,
    val detectedSectorSize: Int,
    val detectedFormatNote: String,
    val totalSectors: Long,
    val dataSectors: Long,
    val zeroSectors: Long,
    val trailingZeroSectors: Long,
    val trailingZeroBytes: Long,
    val densityBuckets: List<Float>,
    val crc32Hex: String,
    val md5Hex: String,
    val sha1Hex: String,
    val sha256Hex: String,
    val elapsedMs: Long
)


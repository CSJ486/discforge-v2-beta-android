package com.example.engine

import com.example.model.*
import kotlin.math.ceil

object CapacityCalculator {

    fun calculate(
        root: DiscFolder,
        fsConfig: FileSystemConfig,
        capacityConfig: DiscCapacityConfig,
        bootConfig: BootConfig,
        isMixedAudioDataProject: Boolean = false
    ): DiscCapacityStats {
        var fileCount = 0
        var folderCount = 0
        var usedDataBytes = 0L
        var dataSectors = 0L

        val userSectorSize = capacityConfig.sectorMode.userDataBytes.toLong()
        val physicalSectorSize = capacityConfig.sectorMode.physicalSectorBytes.toLong()

        fun isAudioTrackContext(folder: DiscFolder, file: DiscFile): Boolean {
            if (capacityConfig.sectorMode == SectorMode.AUDIO_2352) {
                return DiscFormatRules.isAudioTrackExtension(file.extension) ||
                    folder.id == "root" ||
                    folder.name.equals("AUDIO_TRACKS", ignoreCase = true)
            }
            if (isMixedAudioDataProject && folder.name.equals("AUDIO_TRACKS", ignoreCase = true)) {
                return true
            }
            return false
        }

        fun traverse(folder: DiscFolder, inAudioFolder: Boolean) {
            val hereAudioFolder = inAudioFolder || folder.name.equals("AUDIO_TRACKS", ignoreCase = true)
            for (child in folder.children) {
                when (child) {
                    is DiscFolder -> {
                        folderCount++
                        traverse(child, hereAudioFolder)
                    }
                    is DiscFile -> {
                        fileCount++
                        val fileSize = child.source.sizeBytes
                        if (hereAudioFolder && isMixedAudioDataProject || isAudioTrackContext(folder, child)) {
                            val sectors = AudioCdEngine.estimateAudioCdTrackSectors(child)
                            val pcmBytes = sectors * AudioCdEngine.CD_SECTOR_SIZE
                            usedDataBytes += pcmBytes
                            dataSectors += sectors
                        } else {
                            usedDataBytes += fileSize
                            if (fileSize > 0L) {
                                dataSectors += ceil(fileSize.toDouble() / userSectorSize.toDouble()).toLong()
                            }
                        }
                    }
                }
            }
        }
        traverse(root, false)

        val totalDirCount = 1 + folderCount
        // System area (16 sectors) + Volume Descriptors (2..4 sectors)
        var metadataSectors = 18L

        if (fsConfig.usesIso9660) {
            // Path tables (L + M) + Directory records (~1 sector per folder + extra per 30 entries)
            val estimatedDirSectors = totalDirCount + ((fileCount + totalDirCount) / 28L)
            metadataSectors += 2L + estimatedDirSectors
        }
        if (fsConfig.usesJoliet) {
            val estimatedJolietDirSectors = totalDirCount + ((fileCount + totalDirCount) / 18L)
            metadataSectors += 3L + estimatedJolietDirSectors
        }
        if (fsConfig.usesUdf) {
            // VRS(3) + Main VDS(16) + Reserve VDS(16) + LVID(2) + AVDP(2) + FSD(2) + FE per file/dir
            // UDF minimum anchor at LBA 256 ensures minimum 257 sectors when UDF is active
            metadataSectors += 45L + totalDirCount + fileCount
        }
        if (bootConfig.enabled && bootConfig.bootImageSource != null) {
            val bootSectors = ceil(bootConfig.bootImageSize.toDouble() / userSectorSize.toDouble()).toLong().coerceAtLeast(1L)
            val efiSectors = if (bootConfig.secondaryEfiSource != null) {
                ceil(bootConfig.secondaryEfiSize.toDouble() / userSectorSize.toDouble()).toLong().coerceAtLeast(1L)
            } else 0L
            metadataSectors += 2L + bootSectors + efiSectors
        }
        if (isMixedAudioDataProject) {
            // Track 01 Yellow Book lead-out/pregap buffer before Track 02 audio
            metadataSectors += 150L
        }

        val rawImageSectors = if (fsConfig.usesUdf) {
            maxOf(258L, metadataSectors + dataSectors + 2L)
        } else {
            maxOf(20L, metadataSectors + dataSectors)
        }

        val finalImageSectors = if (capacityConfig.fullCapacityPadding) {
            maxOf(rawImageSectors, capacityConfig.totalSectors)
        } else {
            rawImageSectors
        }

        val metadataOverheadBytes = metadataSectors * physicalSectorSize
        val estimatedImageBytes = finalImageSectors * physicalSectorSize
        val totalCapacityBytes = capacityConfig.totalUserCapacityBytes
        val unpaddedPayloadPlusMeta = rawImageSectors * userSectorSize
        val availableBytes = (totalCapacityBytes - unpaddedPayloadPlusMeta).coerceAtLeast(0L)
        val percentConsumed = if (totalCapacityBytes > 0L) {
            ((unpaddedPayloadPlusMeta.toDouble() / totalCapacityBytes.toDouble()) * 100.0).toFloat()
                .coerceIn(0f, 100f)
        } else 0f

        return DiscCapacityStats(
            totalCapacityBytes = totalCapacityBytes,
            usedDataBytes = usedDataBytes,
            metadataOverheadBytes = metadataOverheadBytes,
            estimatedImageBytes = estimatedImageBytes,
            availableCapacityBytes = availableBytes,
            fileCount = fileCount,
            folderCount = folderCount,
            totalSectorsRequired = rawImageSectors,
            discTotalSectors = capacityConfig.totalSectors,
            percentConsumed = percentConsumed,
            exceedsCapacity = rawImageSectors > capacityConfig.totalSectors
        )
    }

    private val HIGHLY_COMPRESSIBLE_EXTS = setOf(
        "TXT", "LOG", "CSV", "TSV", "JSON", "XML", "YAML", "YML", "HTML", "HTM",
        "CSS", "JS", "TS", "KT", "KTS", "JAVA", "C", "CPP", "CC", "H", "HPP",
        "PY", "SH", "BAT", "CMD", "PS1", "INI", "CFG", "CONF", "INF", "CUE",
        "MDS", "MD", "SQL", "SVG", "ASM", "REG", "PROPERTIES", "PRO", "M3U"
    )
    private val MODERATELY_COMPRESSIBLE_EXTS = setOf(
        "EXE", "DLL", "SYS", "COM", "BIN", "IMG", "IMA", "VHD", "ISO", "MDF",
        "BMP", "WAV", "AIFF", "AIF", "TGA", "TIFF", "TIF", "DOC", "XLS", "PPT",
        "TAR", "SO", "O", "A", "ELF", "ROM", "BIF", "EFI"
    )
    private val LIGHTLY_COMPRESSIBLE_EXTS = setOf("PDF", "RTF", "ICS", "EML")
    private val ALREADY_COMPRESSED_EXTS = setOf(
        "ZIP", "7Z", "RAR", "GZ", "TGZ", "BZ2", "XZ", "ZST", "CAB", "IMZ",
        "MP3", "AAC", "M4A", "OGG", "OPUS", "WMA", "FLAC", "MP4", "MKV",
        "AVI", "MOV", "WEBM", "M4V", "MPG", "MPEG", "VOB", "DAT", "M2V",
        "JPG", "JPEG", "PNG", "WEBP", "GIF", "HEIC", "DMG", "PAK", "PK3",
        "PK4", "APK", "JAR", "AAR", "DOCX", "XLSX", "PPTX", "ODT", "ODS"
    )

    fun estimateCompression(
        root: DiscFolder,
        sectorMode: SectorMode,
        manualRatioPercent: Int? = null,
        isMixedAudioDataProject: Boolean = false
    ): DiscCompressionEstimate {
        var originalBytes = 0L
        var estCompressedFloat = 0.0
        var compressibleBytes = 0L
        var incompressibleBytes = 0L

        fun walk(folder: DiscFolder, inAudioFolder: Boolean) {
            val hereAudio = inAudioFolder || folder.name.equals("AUDIO_TRACKS", ignoreCase = true)
            for (child in folder.children) {
                when (child) {
                    is DiscFolder -> walk(child, hereAudio)
                    is DiscFile -> {
                        val isAudioTrack = (sectorMode == SectorMode.AUDIO_2352 && (DiscFormatRules.isAudioTrackExtension(child.extension) || folder.id == "root")) ||
                            (isMixedAudioDataProject && hereAudio)
                        if (isAudioTrack) {
                            val sectors = AudioCdEngine.estimateAudioCdTrackSectors(child)
                            val pcmBytes = sectors * AudioCdEngine.CD_SECTOR_SIZE
                            originalBytes += pcmBytes
                            // Uncompressed 16-bit PCM typically compresses to ~55% (FLAC / lossless)
                            estCompressedFloat += pcmBytes * 0.55
                            compressibleBytes += pcmBytes
                        } else {
                            val size = child.source.sizeBytes
                            if (size > 0L) {
                                originalBytes += size
                                val ext = child.extension.uppercase()
                                val factor = when (ext) {
                                    in HIGHLY_COMPRESSIBLE_EXTS -> 0.25
                                    in MODERATELY_COMPRESSIBLE_EXTS -> 0.52
                                    in LIGHTLY_COMPRESSIBLE_EXTS -> 0.80
                                    in ALREADY_COMPRESSED_EXTS -> 0.98
                                    else -> 0.72
                                }
                                estCompressedFloat += size * factor
                                if (factor <= 0.75) {
                                    compressibleBytes += size
                                } else {
                                    incompressibleBytes += size
                                }
                            }
                        }
                    }
                }
            }
        }
        walk(root, false)

        val clampedManual = manualRatioPercent?.coerceIn(1, 100)
        if (clampedManual != null) {
            val estCompressed = if (originalBytes > 0L) {
                (originalBytes.toDouble() * clampedManual / 100.0).toLong().coerceIn(1L, originalBytes)
            } else 0L
            val savings = (100 - clampedManual).toFloat()
            val note = if (originalBytes > 0L) {
                "Manual compression ratio set to $clampedManual% ($savings% target size reduction applied to payload)."
            } else {
                "Manual compression ratio set to $clampedManual% ($savings% reduction) — add files to apply to disc payload."
            }
            return DiscCompressionEstimate(
                originalBytes = originalBytes,
                estimatedCompressedBytes = estCompressed,
                compressionRatioPercent = clampedManual.toFloat(),
                spaceSavingsPercent = savings,
                compressibleBytes = compressibleBytes,
                incompressibleBytes = incompressibleBytes,
                dominantContentNote = note,
                isManualOverride = true,
                manualRatioPercent = clampedManual
            )
        }

        if (originalBytes <= 0L) {
            return DiscCompressionEstimate(
                originalBytes = 0L,
                estimatedCompressedBytes = 0L,
                compressionRatioPercent = 0f,
                spaceSavingsPercent = 0f,
                compressibleBytes = 0L,
                incompressibleBytes = 0L,
                dominantContentNote = "Depends heavily on what is inside the disc image rather than the .ISO format itself — add files to estimate."
            )
        }

        val estCompressed = estCompressedFloat.toLong().coerceIn(1L, originalBytes)
        val ratioPercent = ((estCompressed.toDouble() / originalBytes.toDouble()) * 100.0).toFloat().coerceIn(1f, 100f)
        val savingsPercent = (100f - ratioPercent).coerceIn(0f, 99f)

        val note = when {
            savingsPercent >= 45f ->
                "High compressibility — payload is mostly text, scripts, executables, disk images, or uncompressed PCM."
            savingsPercent >= 15f ->
                "Mixed payload — contains both compressible data and pre-compressed media/archives."
            else ->
                "Low compressibility — payload is mostly pre-compressed video, audio, images, or ZIP/7z archives (near 1:1 inside .ISO)."
        }

        return DiscCompressionEstimate(
            originalBytes = originalBytes,
            estimatedCompressedBytes = estCompressed,
            compressionRatioPercent = ratioPercent,
            spaceSavingsPercent = savingsPercent,
            compressibleBytes = compressibleBytes,
            incompressibleBytes = incompressibleBytes,
            dominantContentNote = note
        )
    }

    fun calculateLoadedDiscDetails(
        inspected: ImageInspectionResult,
        targetDiscOverride: OpticalDiscType? = null
    ): LoadedDiscDetailsSummary {
        val hasHdDvdTree = inspected.entries.any {
            it.path.startsWith("/HVDVD_TS", ignoreCase = true) ||
                it.path.startsWith("/ADV_OBJ", ignoreCase = true)
        }
        val hasBdTree = inspected.entries.any {
            it.path.startsWith("/BDMV", ignoreCase = true) ||
                it.path.startsWith("/AACS", ignoreCase = true)
        }
        val hasDvdTree = inspected.entries.any {
            it.path.startsWith("/VIDEO_TS", ignoreCase = true) ||
                it.path.startsWith("/AUDIO_TS", ignoreCase = true)
        }
        val detectedType = when {
            inspected.isAudioCd && inspected.entries.isEmpty() -> OpticalDiscType.AUDIO_CD
            hasHdDvdTree -> OpticalDiscType.HD_DVD
            hasBdTree || inspected.totalImageBytes > 16_000_000_000L -> OpticalDiscType.BLURAY
            inspected.totalImageBytes > 8_600_000_000L -> OpticalDiscType.HD_DVD
            inspected.totalImageBytes > 4_800_000_000L -> OpticalDiscType.DVD_DL
            hasDvdTree ||
                inspected.totalImageBytes > 750_000_000L ||
                (inspected.udfRevision != null && !inspected.hasJoliet && inspected.iso9660Level == null) -> OpticalDiscType.DVD
            inspected.totalImageBytes in 660_000_000L..682_000_000L -> OpticalDiscType.CD_ROM
            else -> OpticalDiscType.CD_R
        }

        val effectiveType = targetDiscOverride ?: detectedType
        val userSectorBytes = if (effectiveType == OpticalDiscType.AUDIO_CD || inspected.sectorSize == 2352 && inspected.isAudioCd) {
            2352L
        } else {
            2048L
        }
        val presetSectors = effectiveType.standardPreset.defaultSectors
        val nominalCapacityBytes = presetSectors * userSectorBytes

        val actualImageBytes = inspected.totalImageBytes.coerceAtLeast(0L)
        val payloadBytes = if (inspected.isAudioCd && inspected.audioTracks.isNotEmpty()) {
            inspected.audioTracks.sumOf { it.sectorCount.coerceAtLeast(0L) * 2352L } +
                inspected.entries.filter { !it.isDirectory }.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        } else {
            inspected.entries.filter { !it.isDirectory }.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        }

        val isFullCapacityDump = actualImageBytes in (nominalCapacityBytes * 0.95).toLong()..(nominalCapacityBytes * 1.05).toLong() &&
            payloadBytes > 0L &&
            payloadBytes < (actualImageBytes * 0.95).toLong()

        val usedBytes = if (isFullCapacityDump) payloadBytes else actualImageBytes

        val finalCapacityBytes: Long
        val finalCapacitySectors: Long
        val exceeds: Boolean
        if (actualImageBytes > nominalCapacityBytes && targetDiscOverride == null) {
            finalCapacityBytes = actualImageBytes
            finalCapacitySectors = inspected.sectorCount.coerceAtLeast(actualImageBytes / userSectorBytes)
            exceeds = false
        } else {
            finalCapacityBytes = nominalCapacityBytes
            finalCapacitySectors = presetSectors
            exceeds = usedBytes > nominalCapacityBytes
        }

        val remainingBytes = (finalCapacityBytes - usedBytes).coerceAtLeast(0L)
        val percentUsed = if (finalCapacityBytes > 0L) {
            ((usedBytes.toDouble() / finalCapacityBytes.toDouble()) * 100.0).toFloat().coerceIn(0f, 100f)
        } else 0f

        return LoadedDiscDetailsSummary(
            discType = effectiveType,
            discTypeDisplay = effectiveType.label,
            standardCapacityBytes = finalCapacityBytes,
            totalSectorsCapacity = finalCapacitySectors,
            usedSpaceBytes = usedBytes,
            payloadContentBytes = payloadBytes,
            remainingFreeBytes = remainingBytes,
            percentUsed = percentUsed,
            exceedsStandardCapacity = exceeds,
            isFullCapacityDump = isFullCapacityDump,
            volumeLabel = inspected.volumeLabel,
            filesystemSummary = inspected.filesystemSummary,
            sectorSize = inspected.sectorSize,
            imageFormat = inspected.imageFormat
        )
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return "%.1f KB".format(kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return "%.2f MB".format(mb)
        val gb = mb / 1024.0
        return "%.2f GB".format(gb)
    }

    data class CapacitySimDataItem(
        val id: String,
        val name: String,
        val sizeBytes: Long
    )

    data class CapacitySimAudioItem(
        val id: String,
        val title: String,
        val durationSeconds: Long,
        val pregapSeconds: Int = 2
    )

    data class CapacitySimulationResult(
        val discTotalSectors: Long,
        val discCapacityBytes: Long,
        val userSectorSizeBytes: Int,
        val physicalSectorSizeBytes: Int,
        val dataPayloadBytes: Long,
        val dataSectors: Long,
        val audioSectors: Long,
        val audioTotalSeconds: Long,
        val audioMaxSeconds: Long,
        val fsOverheadSectors: Long,
        val fsOverheadBytes: Long,
        val totalRequiredSectors: Long,
        val totalEstimatedImageBytes: Long,
        val remainingBytes: Long,
        val overflowBytes: Long,
        val fillPercent: Float,
        val fitsDisc: Boolean
    )

    fun simulateOpticalCapacity(
        mediaPreset: DiscMediaPreset,
        customTotalSectors: Long,
        sectorMode: SectorMode,
        fsPreset: FileSystemPreset,
        includeRockRidge: Boolean,
        includeBootloader: Boolean,
        dataItems: List<CapacitySimDataItem>,
        audioItems: List<CapacitySimAudioItem>
    ): CapacitySimulationResult {
        val discSectors = (if (mediaPreset.isConfigurable) customTotalSectors else mediaPreset.defaultSectors)
            .coerceAtLeast(32L)
        val userBytesPerSec = sectorMode.userDataBytes
        val physBytesPerSec = sectorMode.physicalSectorBytes
        val discCapBytes = discSectors * userBytesPerSec.toLong()

        val dataBytes = dataItems.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        val dataSectors = dataItems.sumOf { item ->
            if (item.sizeBytes <= 0L) 0L else (item.sizeBytes + userBytesPerSec - 1L) / userBytesPerSec.toLong()
        }

        val audioSecs = audioItems.sumOf { it.durationSeconds.coerceAtLeast(0L) + it.pregapSeconds.coerceAtLeast(0).toLong() }
        val audioSectors = audioItems.sumOf { item ->
            (item.durationSeconds.coerceAtLeast(0L) * 75L) + (item.pregapSeconds.coerceAtLeast(0).toLong() * 75L)
        }

        val itemCount = dataItems.size + audioItems.size
        var overheadSectors = if (sectorMode == SectorMode.AUDIO_2352 && dataItems.isEmpty()) {
            0L // Audio CD lead-in/lead-out lives outside program area sectors
        } else {
            18L
        }
        if (sectorMode != SectorMode.AUDIO_2352 || dataItems.isNotEmpty()) {
            if (fsPreset.hasIso9660) {
                overheadSectors += 4L + (dataItems.size / 26L)
                if (includeRockRidge) overheadSectors += 2L + (dataItems.size / 22L)
            }
            if (fsPreset.hasJoliet) {
                overheadSectors += 4L + (dataItems.size / 18L)
            }
            if (fsPreset.hasUdf) {
                overheadSectors += 45L + itemCount.toLong()
            }
            if (includeBootloader) {
                overheadSectors += 722L // Standard 1.44MB El Torito + catalog
            }
            if (dataItems.isNotEmpty() && audioItems.isNotEmpty()) {
                overheadSectors += 150L // Mixed-Mode post-data 2s pregap
            }
        }

        val rawRequired = dataSectors + audioSectors + overheadSectors
        val totalRequiredSectors = if (fsPreset.hasUdf && sectorMode != SectorMode.AUDIO_2352) {
            maxOf(258L, rawRequired + 2L)
        } else {
            maxOf(if (sectorMode == SectorMode.AUDIO_2352) 0L else 20L, rawRequired)
        }

        val totalUserConsumed = totalRequiredSectors * userBytesPerSec.toLong()
        val totalEstimatedImageBytes = totalRequiredSectors * physBytesPerSec.toLong()
        val remaining = (discCapBytes - totalUserConsumed).coerceAtLeast(0L)
        val overflow = (totalUserConsumed - discCapBytes).coerceAtLeast(0L)
        val fillPct = if (discCapBytes > 0L) {
            ((totalUserConsumed.toDouble() / discCapBytes.toDouble()) * 100.0).toFloat().coerceIn(0f, 150f)
        } else 0f

        return CapacitySimulationResult(
            discTotalSectors = discSectors,
            discCapacityBytes = discCapBytes,
            userSectorSizeBytes = userBytesPerSec,
            physicalSectorSizeBytes = physBytesPerSec,
            dataPayloadBytes = dataBytes,
            dataSectors = dataSectors,
            audioSectors = audioSectors,
            audioTotalSeconds = audioSecs,
            audioMaxSeconds = discSectors / 75L,
            fsOverheadSectors = overheadSectors,
            fsOverheadBytes = overheadSectors * physBytesPerSec.toLong(),
            totalRequiredSectors = totalRequiredSectors,
            totalEstimatedImageBytes = totalEstimatedImageBytes,
            remainingBytes = remaining,
            overflowBytes = overflow,
            fillPercent = fillPct,
            fitsDisc = totalRequiredSectors <= discSectors
        )
    }
}


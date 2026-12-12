package com.example.engine

import com.example.engine.BinaryPrimitives.SECTOR_SIZE
import com.example.engine.BinaryPrimitives.computeEdc
import com.example.engine.BinaryPrimitives.getU16LE
import com.example.engine.BinaryPrimitives.intToBcd
import com.example.engine.BinaryPrimitives.putU16LE
import com.example.engine.BinaryPrimitives.putU32LE
import com.example.model.BootConfig
import com.example.model.ChdImageHeaderInfo
import com.example.model.ConverterSectorOverride
import com.example.model.DiscCapacityConfig
import com.example.model.DiscConversionOptions
import com.example.model.DiscConversionReport
import com.example.model.DiscConvertFormat
import com.example.model.DiscEntry
import com.example.model.DiscFile
import com.example.model.DiscFolder
import com.example.model.DiscMediaPreset
import com.example.model.DiscMetadata
import com.example.model.DiscTrackDescriptor
import com.example.model.FileContentSource
import com.example.model.FileSystemConfig
import com.example.model.FileSystemPreset
import com.example.model.OutputImageFormat
import com.example.model.ParsedCueOrCcdSheet
import com.example.model.SectorMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.io.BufferedOutputStream
import java.io.File
import java.io.FilterOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.CRC32

data class DetectedOpticalImageLayout(
    val detectedFormatLabel: String,
    val physicalSectorSize: Int,
    val userDataOffset: Int,
    val isMode2: Boolean,
    val sectorCount: Long,
    val isChd: Boolean = false,
    val isCso: Boolean = false,
    val isNrg: Boolean = false,
    val isDescriptorOnly: Boolean = false,
    val chdInfo: ChdImageHeaderInfo? = null,
    val csoInfo: CsoHeaderInfo? = null,
    val nrgInfo: NrgHeaderInfo? = null,
    val tracks: List<DiscTrackDescriptor> = emptyList(),
    val subchannelBytes: Int = 0,
    val volumeLabel: String? = null,
    val filesystemSummary: String? = null,
    val hasOpticalFilesystem: Boolean = false,
    val isBootable: Boolean = false
)

data class DiscConversionOutcome(
    val detectedLayout: DetectedOpticalImageLayout,
    val report: DiscConversionReport
)

private class DigestCountingOutputStream(
    out: OutputStream,
    private val computeHashes: Boolean
) : FilterOutputStream(out) {
    var bytesWritten: Long = 0L
        private set
    private val sha1 = if (computeHashes) MessageDigest.getInstance("SHA-1") else null
    private val crc32 = if (computeHashes) CRC32() else null

    override fun write(b: Int) {
        out.write(b)
        bytesWritten++
        if (computeHashes) {
            val byteVal = byteArrayOf(b.toByte())
            sha1?.update(byteVal, 0, 1)
            crc32?.update(b)
        }
    }

    override fun write(b: ByteArray, off: Int, len: Int) {
        out.write(b, off, len)
        bytesWritten += len.toLong()
        if (computeHashes && len > 0) {
            sha1?.update(b, off, len)
            crc32?.update(b, off, len)
        }
    }

    fun sha1HexOrNull(): String? = sha1?.digest()?.joinToString("") { "%02x".format(Locale.US, it.toInt() and 0xFF) }
    fun crc32HexOrNull(): String? = crc32?.let { "%08X".format(Locale.US, it.value) }
}

/**
 * Wraps any raw/packed RandomAccessSectorSource so 2048 B logical sector reads account
 * for 2448 B (CloneCD+subchannel), 2352 B Mode1/Mode2, or forced user-data offsets cleanly.
 */
private class LayoutNormalizedSectorSource(
    private val delegate: RandomAccessSectorSource,
    private val physicalSectorSize: Int,
    private val userDataOffset: Int,
    private val totalSectors: Long
) : RandomAccessSectorSource {
    override val totalRawBytes: Long = totalSectors * physicalSectorSize.toLong()
    override val logicalSectorSize: Int = SECTOR_SIZE
    override val isRaw2352: Boolean = physicalSectorSize >= 2352

    override fun readRawBytesAt(fileOffset: Long, dest: ByteArray, destOff: Int, length: Int): Int {
        return delegate.readRawBytesAt(fileOffset, dest, destOff, length)
    }

    override fun readSector(lba: Long): ByteArray {
        val out = ByteArray(SECTOR_SIZE)
        if (lba < 0L || lba >= totalSectors) {
            throw IOException("Sector $lba out of bounds (total $totalSectors)")
        }
        val rawPos = lba * physicalSectorSize.toLong() + userDataOffset.toLong()
        delegate.readRawBytesAt(rawPos, out, 0, SECTOR_SIZE)
        return out
    }

    override fun readBytesAtLba(lba: Long, offsetInExtent: Long, buffer: ByteArray, length: Int): Int {
        val secOff = offsetInExtent / SECTOR_SIZE
        val byteInSec = (offsetInExtent % SECTOR_SIZE).toInt()
        val curLba = lba + secOff
        if (curLba < 0L || curLba >= totalSectors) return -1
        return if (physicalSectorSize == SECTOR_SIZE && userDataOffset == 0) {
            delegate.readRawBytesAt(curLba * SECTOR_SIZE.toLong() + byteInSec, buffer, 0, length)
        } else {
            val sec = readSector(curLba)
            val copyLen = minOf(length, SECTOR_SIZE - byteInSec)
            System.arraycopy(sec, byteInSec, buffer, 0, copyLen)
            copyLen
        }
    }

    override fun close() {
        // Non-owning wrapper; lifecycle is managed by outer converter block
    }
}

object DiscConverterEngine {

    private const val CONVERTER_SRC_SENTINEL = "__discforge_converter_source__"

    private data class QuickFsProbe(
        val volumeLabel: String?,
        val summary: String?,
        val hasFilesystem: Boolean,
        val isBootable: Boolean = false
    )

    private fun probeOpticalFilesystem(
        sectorSource: RandomAccessSectorSource,
        physicalSectorSize: Int,
        userDataOffset: Int,
        totalSectors: Long
    ): QuickFsProbe {
        if (totalSectors <= 16L) return QuickFsProbe(null, null, false, false)
        return runCatching {
            val norm = LayoutNormalizedSectorSource(sectorSource, physicalSectorSize, userDataOffset, totalSectors)
            var hasIso = false
            var hasJoliet = false
            var hasUdf = false
            var isBootable = false
            var udfRev = ""
            var isoVol = ""
            var jolietVol = ""
            val limit = minOf(totalSectors, 40L)
            var lba = 16L
            while (lba < limit) {
                val sec = norm.readSector(lba)
                val sig = String(sec, 1, 5, StandardCharsets.US_ASCII)
                if (sig == "CD001") {
                    when (sec[0].toInt() and 0xFF) {
                        0 -> {
                            val bootSysId = String(sec, 7, 32, StandardCharsets.US_ASCII).trim('\u0000', ' ')
                            if (bootSysId.startsWith("EL TORITO")) {
                                isBootable = true
                            }
                        }
                        1 -> {
                            hasIso = true
                            isoVol = String(sec, 40, 32, StandardCharsets.US_ASCII).trim()
                        }
                        2 -> {
                            val esc1 = sec[88].toInt() and 0xFF
                            val esc2 = sec[89].toInt() and 0xFF
                            val esc3 = sec[90].toInt() and 0xFF
                            if (esc1 == 0x25 && esc2 == 0x2F && (esc3 == 0x40 || esc3 == 0x43 || esc3 == 0x45)) {
                                hasJoliet = true
                                val nameBytes = ByteArray(32)
                                System.arraycopy(sec, 40, nameBytes, 0, 32)
                                jolietVol = String(nameBytes, StandardCharsets.UTF_16BE).trim('\u0000', ' ')
                            }
                        }
                    }
                } else if (sig == "BEA01" || sig == "NSR02" || sig == "NSR03") {
                    hasUdf = true
                    if (sig == "NSR03") udfRev = "UDF 2.x" else if (sig == "NSR02" && udfRev.isEmpty()) udfRev = "UDF 1.x"
                } else if (sig == "TEA01") {
                    break
                } else if (hasIso && !hasUdf) {
                    break
                }
                lba++
            }
            if (!hasUdf && totalSectors > 256L) {
                val avdp = norm.readSector(256L)
                if (getU16LE(avdp, 0) == 2) {
                    hasUdf = true
                    if (udfRev.isEmpty()) udfRev = "UDF"
                }
            }
            val summary = buildList {
                if (hasIso && hasJoliet) add("ISO 9660 + Joliet") else if (hasIso) add("ISO 9660")
                if (hasUdf) add(udfRev.ifBlank { "UDF" })
            }.joinToString(" + ").ifBlank { null }
            val label = jolietVol.ifBlank { isoVol }.ifBlank { null }
            QuickFsProbe(label, summary, hasIso || hasUdf, isBootable)
        }.getOrDefault(QuickFsProbe(null, null, false, false))
    }

    fun detectInputLayout(
        source: RandomAccessSectorSource,
        filename: String,
        attachedSheet: ParsedCueOrCcdSheet? = null
    ): DetectedOpticalImageLayout {
        val totalBytes = source.totalRawBytes
        val ext = filename.substringAfterLast('.', "").lowercase(Locale.US)

        if (ext in listOf("ccd", "cue", "mds") && totalBytes in 1L..(1024L * 1024L)) {
            return DetectedOpticalImageLayout(
                detectedFormatLabel = when (ext) {
                    "ccd" -> "CloneCD Descriptor (.ccd)"
                    "cue" -> "CUE Sheet Descriptor (.cue)"
                    else -> "Media Descriptor (.mds)"
                },
                physicalSectorSize = 2352,
                userDataOffset = 16,
                isMode2 = false,
                sectorCount = 0L,
                isDescriptorOnly = true,
                tracks = attachedSheet?.tracks ?: emptyList()
            )
        }

        // Check CISO (.cso)
        if (totalBytes >= 24L) {
            val probe4 = ByteArray(16)
            source.readRawBytesAt(0L, probe4, 0, minOf(16, totalBytes.toInt()))
            if (OpticalContainerCodec.isCsoHeader(probe4)) {
                val csoInfo = OpticalContainerCodec.inspectCso(source)
                if (csoInfo != null) {
                    val sectorCount = (csoInfo.totalBytes / SECTOR_SIZE.toLong()).coerceAtLeast(1L)
                    val fsProbe = runCatching {
                        OpticalContainerCodec.CsoSectorSource(source, csoInfo, closeRawOnClose = false).use { csoSrc ->
                            probeOpticalFilesystem(csoSrc, SECTOR_SIZE, 0, sectorCount)
                        }
                    }.getOrNull()
                    return DetectedOpticalImageLayout(
                        detectedFormatLabel = "Compressed ISO / CISO v${csoInfo.version} (.cso)",
                        physicalSectorSize = SECTOR_SIZE,
                        userDataOffset = 0,
                        isMode2 = false,
                        sectorCount = sectorCount,
                        isCso = true,
                        csoInfo = csoInfo,
                        volumeLabel = fsProbe?.volumeLabel,
                        filesystemSummary = fsProbe?.summary,
                        hasOpticalFilesystem = fsProbe?.hasFilesystem == true,
                        isBootable = fsProbe?.isBootable == true
                    )
                }
            }
        }

        // Check MAME CHD (.chd)
        if (totalBytes >= 108L) {
            val magicProbe = ByteArray(16)
            source.readRawBytesAt(0L, magicProbe, 0, 16)
            if (ChdCodecEngine.isChdHeader(magicProbe)) {
                val chdInfo = ChdCodecEngine.inspectChd(source)
                if (chdInfo != null) {
                    val isRaw = chdInfo.unitBytes >= 2352
                    val firstTrackMode2 = chdInfo.tracks.any { it.isMode2 }
                    var probedOffset = if (isRaw) (if (firstTrackMode2) 24 else 16) else 0
                    var probedMode2 = firstTrackMode2
                    var fsProbe: QuickFsProbe? = null
                    if (chdInfo.isReadableCodec && chdInfo.totalFrames > 0L) {
                        runCatching {
                            ChdCodecEngine.openChdAsSectorSource(source).use { chdSrc ->
                                if (isRaw) {
                                    val frameProbe = ByteArray(24)
                                    chdSrc.readRawBytesAt(0L, frameProbe, 0, 24)
                                    val hasSync = frameProbe[0] == 0x00.toByte() &&
                                        (1..10).all { frameProbe[it] == 0xFF.toByte() } &&
                                        frameProbe[11] == 0x00.toByte()
                                    if (hasSync) {
                                        probedMode2 = frameProbe[15] == 0x02.toByte()
                                        probedOffset = if (probedMode2) 24 else 16
                                    } else if (chdInfo.tracks.firstOrNull()?.isAudio == true) {
                                        probedOffset = 0
                                    }
                                }
                                fsProbe = probeOpticalFilesystem(
                                    chdSrc,
                                    chdSrc.exportedSectorSize,
                                    probedOffset,
                                    chdInfo.totalFrames
                                )
                            }
                        }
                    }
                    return DetectedOpticalImageLayout(
                        detectedFormatLabel = "MAME CHD v${chdInfo.version} (${chdInfo.compressionLabel})",
                        physicalSectorSize = if (isRaw) 2352 else SECTOR_SIZE,
                        userDataOffset = probedOffset,
                        isMode2 = probedMode2,
                        sectorCount = chdInfo.totalFrames,
                        isChd = true,
                        chdInfo = chdInfo,
                        tracks = chdInfo.tracks,
                        subchannelBytes = if (chdInfo.unitBytes == 2448) 96 else 0,
                        volumeLabel = fsProbe?.volumeLabel,
                        filesystemSummary = fsProbe?.summary,
                        hasOpticalFilesystem = fsProbe?.hasFilesystem == true,
                        isBootable = fsProbe?.isBootable == true
                    )
                }
            }
        }

        // Check Nero Burning ROM (.nrg)
        val nrgInfo = OpticalContainerCodec.inspectNrg(source)
        if (nrgInfo != null && nrgInfo.dataByteLength >= 2048L) {
            val secCount = (nrgInfo.dataByteLength / nrgInfo.physicalSectorSize.toLong()).coerceAtLeast(1L)
            val fsProbe = runCatching {
                OpticalContainerCodec.NrgSectorSource(source, nrgInfo, closeRawOnClose = false).use { nrgSrc ->
                    probeOpticalFilesystem(nrgSrc, nrgInfo.physicalSectorSize, nrgInfo.userDataOffset, secCount)
                }
            }.getOrNull()
            return DetectedOpticalImageLayout(
                detectedFormatLabel = "Nero Burning ROM (${nrgInfo.versionLabel}, ${nrgInfo.physicalSectorSize} B/sector)",
                physicalSectorSize = nrgInfo.physicalSectorSize,
                userDataOffset = nrgInfo.userDataOffset,
                isMode2 = nrgInfo.isMode2,
                sectorCount = secCount,
                isNrg = true,
                nrgInfo = nrgInfo,
                tracks = nrgInfo.tracks,
                volumeLabel = fsProbe?.volumeLabel,
                filesystemSummary = fsProbe?.summary,
                hasOpticalFilesystem = fsProbe?.hasFilesystem == true,
                isBootable = fsProbe?.isBootable == true
            )
        }

        if (totalBytes < 2048L) {
            return DetectedOpticalImageLayout("Raw Small File (<2KB)", 2048, 0, false, 0L)
        }

        val probe = ByteArray(24)
        source.readRawBytesAt(0L, probe, 0, 24)
        val hasSyncHeader = probe[0] == 0x00.toByte() &&
            (1..10).all { probe[it] == 0xFF.toByte() } &&
            probe[11] == 0x00.toByte()

        val sheetTracks = attachedSheet?.tracks.orEmpty()
        val sheetMode2 = sheetTracks.firstOrNull()?.isMode2 ?: false

        if (hasSyncHeader) {
            val isMode2 = probe[15] == 0x02.toByte() || sheetMode2
            val userOff = if (probe[15] == 0x02.toByte()) 24 else 16
            if (totalBytes % 2448L == 0L && (totalBytes % 2352L != 0L || ext == "ccd" || ext == "img")) {
                val secCount = totalBytes / 2448L
                val fsProbe = probeOpticalFilesystem(source, 2448, userOff, secCount)
                return DetectedOpticalImageLayout(
                    detectedFormatLabel = if (isMode2) "CloneCD RAW 2448 Mode 2 + Subchannel" else "CloneCD RAW 2448 Mode 1 + Subchannel",
                    physicalSectorSize = 2448,
                    userDataOffset = userOff,
                    isMode2 = isMode2,
                    sectorCount = secCount,
                    tracks = sheetTracks,
                    subchannelBytes = 96,
                    volumeLabel = fsProbe.volumeLabel,
                    filesystemSummary = fsProbe.summary,
                    hasOpticalFilesystem = fsProbe.hasFilesystem,
                    isBootable = fsProbe.isBootable
                )
            }
            if (totalBytes % 2352L == 0L || ext in listOf("bin", "mdf", "img")) {
                val label = when (ext) {
                    "mdf" -> if (isMode2) "MDF Mode 2 (2352 B/sector)" else "MDF Mode 1 (2352 B/sector)"
                    "img" -> if (isMode2) "CloneCD .IMG Mode 2 (2352 B/sector)" else "CloneCD .IMG Mode 1 (2352 B/sector)"
                    else -> if (isMode2) "BIN Mode 2/XA (2352 B/sector)" else "BIN Mode 1 (2352 B/sector)"
                }
                val secCount = totalBytes / 2352L
                val fsProbe = probeOpticalFilesystem(source, 2352, userOff, secCount)
                return DetectedOpticalImageLayout(
                    detectedFormatLabel = label,
                    physicalSectorSize = 2352,
                    userDataOffset = userOff,
                    isMode2 = isMode2,
                    sectorCount = secCount,
                    tracks = sheetTracks,
                    volumeLabel = fsProbe.volumeLabel,
                    filesystemSummary = fsProbe.summary,
                    hasOpticalFilesystem = fsProbe.hasFilesystem,
                    isBootable = fsProbe.isBootable
                )
            }
        }

        if ((ext == "bin" || ext == "img") && totalBytes % 2352L == 0L && (attachedSheet != null || ext == "bin")) {
            val tracks = sheetTracks.ifEmpty {
                listOf(
                    DiscTrackDescriptor(
                        trackNumber = 1,
                        modeLabel = "AUDIO",
                        sectorSize = 2352,
                        startLba = 0L,
                        frameCount = totalBytes / 2352L,
                        isAudio = true
                    )
                )
            }
            return DetectedOpticalImageLayout(
                detectedFormatLabel = if (ext == "img") "CloneCD Raw 2352 .IMG (Audio/Data)" else "CD-DA Audio / Raw 2352 BIN",
                physicalSectorSize = 2352,
                userDataOffset = 0,
                isMode2 = sheetMode2,
                sectorCount = totalBytes / 2352L,
                tracks = tracks
            )
        }

        val sectors = (totalBytes + SECTOR_SIZE - 1L) / SECTOR_SIZE
        val fsProbe = probeOpticalFilesystem(source, SECTOR_SIZE, 0, sectors)
        return DetectedOpticalImageLayout(
            detectedFormatLabel = when {
                fsProbe.summary != null -> "Optical Image (${fsProbe.summary})"
                ext == "img" -> "Raw 2048 Optical IMG"
                ext == "iso" -> "Standard ISO 9660 / UDF (.iso)"
                else -> "Standard 2048 B/sector Image"
            },
            physicalSectorSize = SECTOR_SIZE,
            userDataOffset = 0,
            isMode2 = sheetMode2,
            sectorCount = sectors,
            tracks = sheetTracks,
            volumeLabel = fsProbe.volumeLabel,
            filesystemSummary = fsProbe.summary,
            hasOpticalFilesystem = fsProbe.hasFilesystem,
            isBootable = fsProbe.isBootable
        )
    }

    suspend fun convertImage(
        source: RandomAccessSectorSource,
        sourceFilename: String,
        targetFormat: DiscConvertFormat,
        primaryOut: OutputStream,
        sidecarOut: OutputStream?,
        primaryOutputFilename: String,
        onProgress: ((Long, Long) -> Unit)? = null
    ): DetectedOpticalImageLayout {
        return convertImageWithReport(
            source = source,
            sourceFilename = sourceFilename,
            targetFormat = targetFormat,
            primaryOut = primaryOut,
            sidecarOut = sidecarOut,
            primaryOutputFilename = primaryOutputFilename,
            onProgress = onProgress
        ).detectedLayout
    }

    suspend fun convertImageWithReport(
        source: RandomAccessSectorSource,
        sourceFilename: String,
        targetFormat: DiscConvertFormat,
        primaryOut: OutputStream,
        sidecarOut: OutputStream?,
        primaryOutputFilename: String,
        sidecarOutputFilename: String? = null,
        attachedSheet: ParsedCueOrCcdSheet? = null,
        options: DiscConversionOptions = DiscConversionOptions(),
        cacheDir: File? = null,
        onProgress: ((Long, Long) -> Unit)? = null
    ): DiscConversionOutcome = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val layout = detectInputLayout(source, sourceFilename, attachedSheet)
        if (layout.isDescriptorOnly) {
            throw IllegalStateException("'$sourceFilename' is a descriptor sheet. Select its paired .img / .bin optical data file first.")
        }

        val unwrappedSource: RandomAccessSectorSource = when {
            layout.isChd -> ChdCodecEngine.openChdAsSectorSource(source)
            layout.isCso && layout.csoInfo != null -> OpticalContainerCodec.CsoSectorSource(source, layout.csoInfo, closeRawOnClose = false)
            layout.isNrg && layout.nrgInfo != null -> OpticalContainerCodec.NrgSectorSource(source, layout.nrgInfo, closeRawOnClose = false)
            else -> source
        }

        try {
            val effectiveSectorSize = when (unwrappedSource) {
                is ChdCodecEngine.ChdSectorSource -> unwrappedSource.exportedSectorSize
                is OpticalContainerCodec.NrgSectorSource -> unwrappedSource.info.physicalSectorSize
                is OpticalContainerCodec.CsoSectorSource -> SECTOR_SIZE
                else -> layout.physicalSectorSize
            }
            val effectiveUserOffset = when (options.sectorOverride) {
                ConverterSectorOverride.AUTO -> layout.userDataOffset
                ConverterSectorOverride.MODE_1 -> if (effectiveSectorSize >= 2352) 16 else 0
                ConverterSectorOverride.MODE_2_XA -> if (effectiveSectorSize >= 2352) 24 else 0
            }
            val effectiveIsMode2 = when (options.sectorOverride) {
                ConverterSectorOverride.AUTO -> layout.isMode2
                ConverterSectorOverride.MODE_1 -> false
                ConverterSectorOverride.MODE_2_XA -> true
            }
            val totalSectors = layout.sectorCount.coerceAtLeast(1L)
            val resolvedTracks = layout.tracks.ifEmpty {
                listOf(
                    DiscTrackDescriptor(
                        trackNumber = 1,
                        modeLabel = if (effectiveIsMode2) "MODE2_RAW" else "MODE1_RAW",
                        sectorSize = 2352,
                        startLba = 0L,
                        frameCount = totalSectors,
                        isAudio = false,
                        isMode2 = effectiveIsMode2
                    )
                )
            }

            // 1. Filesystem Rebuild Modes (ISO 9660, ISO + Joliet, ISO + Rock Ridge, UDF, ISO + UDF Bridge)
            if (targetFormat.isFilesystemRebuild) {
                return@withContext convertByRebuildingFilesystem(
                    rawInputBytes = source.totalRawBytes,
                    unwrappedSource = unwrappedSource,
                    effectiveSectorSize = effectiveSectorSize,
                    effectiveUserOffset = effectiveUserOffset,
                    totalSectors = totalSectors,
                    layout = layout,
                    sourceFilename = sourceFilename,
                    targetFormat = targetFormat,
                    primaryOut = primaryOut,
                    primaryOutputFilename = primaryOutputFilename,
                    options = options,
                    startMs = startMs,
                    onProgress = onProgress
                )
            }

            // 2. MAME CHD Archive
            if (targetFormat == DiscConvertFormat.CHD) {
                val chdResult = ChdCodecEngine.writeChd(
                    source = unwrappedSource,
                    inputLogicalSectorSize = effectiveSectorSize,
                    inputUserDataOffset = effectiveUserOffset,
                    inputIsMode2 = effectiveIsMode2,
                    totalSectors = totalSectors,
                    tracks = resolvedTracks,
                    options = options,
                    primaryOut = primaryOut,
                    cacheDir = cacheDir,
                    onProgress = onProgress
                )
                val savedPct = if (source.totalRawBytes > 0L) {
                    ((1.0 - (chdResult.chdFileBytes.toDouble() / source.totalRawBytes.toDouble())) * 100.0)
                } else null
                val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                return@withContext DiscConversionOutcome(
                    detectedLayout = layout,
                    report = DiscConversionReport(
                        sourceFilename = sourceFilename,
                        targetFormat = targetFormat,
                        primaryOutputFilename = primaryOutputFilename,
                        sidecarOutputFilename = null,
                        inputBytes = source.totalRawBytes,
                        outputBytes = chdResult.chdFileBytes,
                        sidecarBytes = 0L,
                        sectorCount = totalSectors,
                        outputSectorSize = chdResult.headerInfo.unitBytes,
                        sha1Hex = if (options.verifyChecksums) chdResult.sha1Hex else null,
                        crc32Hex = if (options.verifyChecksums) chdResult.crc32Hex else null,
                        elapsedMs = elapsed,
                        compressionSavedPercent = savedPct
                    )
                )
            }

            // 3. Compressed ISO / CISO (.cso)
            if (targetFormat == DiscConvertFormat.CSO) {
                val csoRes = OpticalContainerCodec.writeCso(
                    source = unwrappedSource,
                    inputLogicalSectorSize = effectiveSectorSize,
                    inputUserDataOffset = effectiveUserOffset,
                    totalSectors = totalSectors,
                    zlibLevel = options.csoZlibLevel,
                    computeHashes = options.verifyChecksums,
                    primaryOut = primaryOut,
                    cacheDir = cacheDir,
                    onProgress = onProgress
                )
                val savedPct = if (source.totalRawBytes > 0L) {
                    ((1.0 - (csoRes.csoFileBytes.toDouble() / source.totalRawBytes.toDouble())) * 100.0)
                } else null
                val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                return@withContext DiscConversionOutcome(
                    detectedLayout = layout,
                    report = DiscConversionReport(
                        sourceFilename = sourceFilename,
                        targetFormat = targetFormat,
                        primaryOutputFilename = primaryOutputFilename,
                        sidecarOutputFilename = null,
                        inputBytes = source.totalRawBytes,
                        outputBytes = csoRes.csoFileBytes,
                        sidecarBytes = 0L,
                        sectorCount = totalSectors,
                        outputSectorSize = SECTOR_SIZE,
                        sha1Hex = csoRes.sha1Hex,
                        crc32Hex = csoRes.crc32Hex,
                        elapsedMs = elapsed,
                        compressionSavedPercent = savedPct
                    )
                )
            }

            // 4. Sector-streaming formats (ISO Direct, IMG_RAW, BIN_CUE, CCD_IMG, TOC_BIN, MDF_MDS, NRG)
            val bufferedOut = if (primaryOut is BufferedOutputStream) primaryOut else BufferedOutputStream(primaryOut, 262_144)
            val countingOut = DigestCountingOutputStream(bufferedOut, options.verifyChecksums)
            val srcBuf = ByteArray(effectiveSectorSize)
            val user2048 = ByteArray(SECTOR_SIZE)
            val frame2352Buf = ByteArray(2352)
            val subcodeBuf = ByteArray(96)
            val forceRebuild = options.sectorOverride != ConverterSectorOverride.AUTO &&
                options.sectorOverride != (if (layout.isMode2) ConverterSectorOverride.MODE_2_XA else ConverterSectorOverride.MODE_1)
            val nrgIsAudioOnly = targetFormat == DiscConvertFormat.NRG && resolvedTracks.all { it.isAudio }
            var lastProgressEmitMs = 0L
            var sectorsProcessed = 0L

            for (lba in 0L until totalSectors) {
                if ((lba and 0x1FFL) == 0L) {
                    currentCoroutineContext().ensureActive()
                    yield()
                }
                srcBuf.fill(0)
                val filePos = lba * effectiveSectorSize.toLong()
                val n = unwrappedSource.readRawBytesAt(filePos, srcBuf, 0, effectiveSectorSize)
                if (n <= 0) break
                sectorsProcessed++

                when (targetFormat) {
                    DiscConvertFormat.ISO, DiscConvertFormat.IMG_RAW -> {
                        val copyLen = minOf(SECTOR_SIZE, maxOf(0, n - effectiveUserOffset))
                        user2048.fill(0)
                        if (copyLen > 0) {
                            System.arraycopy(srcBuf, effectiveUserOffset, user2048, 0, copyLen)
                        }
                        countingOut.write(user2048, 0, SECTOR_SIZE)
                    }
                    DiscConvertFormat.NRG -> {
                        if (nrgIsAudioOnly && n >= 2352) {
                            countingOut.write(srcBuf, 0, 2352)
                        } else {
                            val copyLen = minOf(SECTOR_SIZE, maxOf(0, n - effectiveUserOffset))
                            user2048.fill(0)
                            if (copyLen > 0) {
                                System.arraycopy(srcBuf, effectiveUserOffset, user2048, 0, copyLen)
                            }
                            countingOut.write(user2048, 0, SECTOR_SIZE)
                        }
                    }
                    DiscConvertFormat.BIN_CUE,
                    DiscConvertFormat.TOC_BIN,
                    DiscConvertFormat.MDF_MDS,
                    DiscConvertFormat.CCD_IMG -> {
                        val trackForLba = findTrackForLba(resolvedTracks, lba)
                        if (!forceRebuild && effectiveSectorSize >= 2352 && (effectiveUserOffset > 0 || trackForLba?.isAudio == true) && n >= 2352) {
                            countingOut.write(srcBuf, 0, 2352)
                        } else {
                            val copyLen = minOf(SECTOR_SIZE, maxOf(0, n - effectiveUserOffset))
                            user2048.fill(0)
                            if (copyLen > 0) {
                                System.arraycopy(srcBuf, effectiveUserOffset, user2048, 0, copyLen)
                            }
                            wrapDataSector2352Into(user2048, lba, effectiveIsMode2, frame2352Buf)
                            countingOut.write(frame2352Buf, 0, 2352)
                        }

                        if (targetFormat == DiscConvertFormat.CCD_IMG && options.ccdInclude2448Subchannel) {
                            if (effectiveSectorSize == 2448 && n >= 2448) {
                                countingOut.write(srcBuf, 2352, 96)
                            } else {
                                subcodeBuf.fill(0)
                                countingOut.write(subcodeBuf, 0, 96)
                            }
                        }
                    }
                    else -> Unit
                }

                if ((lba and 0x7FL) == 0L || lba == totalSectors - 1L) {
                    val nowMs = System.currentTimeMillis()
                    if (lba == totalSectors - 1L || nowMs - lastProgressEmitMs >= 120L) {
                        lastProgressEmitMs = nowMs
                        onProgress?.invoke(lba + 1L, totalSectors)
                    }
                }
            }

            if (targetFormat == DiscConvertFormat.NRG) {
                val nrgSecSize = if (nrgIsAudioOnly) 2352 else SECTOR_SIZE
                val nrgFooter = OpticalContainerCodec.buildNrgNer5Footer(
                    dataByteLength = countingOut.bytesWritten,
                    totalSectors = sectorsProcessed,
                    sectorSize = nrgSecSize,
                    isMode2 = effectiveIsMode2,
                    isAudio = nrgIsAudioOnly
                )
                countingOut.write(nrgFooter)
            }
            countingOut.flush()

            var sidecarBytesLen = 0L
            var sidecarPreviewText: String? = null
            val sidecarText = when (targetFormat) {
                DiscConvertFormat.BIN_CUE -> CcdCueSheetParser.buildCueSheet(
                    primaryFilename = primaryOutputFilename,
                    tracks = resolvedTracks,
                    defaultIsMode2 = effectiveIsMode2
                )
                DiscConvertFormat.CCD_IMG -> CcdCueSheetParser.buildCcdDescriptor(
                    tracks = resolvedTracks,
                    totalSectors = sectorsProcessed,
                    defaultIsMode2 = effectiveIsMode2
                )
                DiscConvertFormat.TOC_BIN -> OpticalContainerCodec.buildCdrdaoTocDescriptor(
                    binFilename = primaryOutputFilename,
                    tracks = resolvedTracks,
                    defaultIsMode2 = effectiveIsMode2
                )
                else -> null
            }

            if (sidecarText != null) {
                sidecarPreviewText = sidecarText
                val bytes = sidecarText.toByteArray(StandardCharsets.UTF_8)
                sidecarBytesLen = bytes.size.toLong()
                sidecarOut?.apply {
                    write(bytes)
                    flush()
                }
            } else if (targetFormat == DiscConvertFormat.MDF_MDS) {
                val mdsBytes = buildAlcoholMdsDescriptor(
                    totalSectors = sectorsProcessed,
                    isMode2 = effectiveIsMode2
                )
                sidecarBytesLen = mdsBytes.size.toLong()
                sidecarOut?.apply {
                    write(mdsBytes)
                    flush()
                }
                sidecarPreviewText = "Alcohol 120% v1.4 MDS binary descriptor (${mdsBytes.size} bytes, ${if (effectiveIsMode2) "Mode 2" else "Mode 1"}, $sectorsProcessed sectors)"
            }

            val outSectorBytes = when (targetFormat) {
                DiscConvertFormat.BIN_CUE, DiscConvertFormat.TOC_BIN, DiscConvertFormat.MDF_MDS -> 2352
                DiscConvertFormat.CCD_IMG -> if (options.ccdInclude2448Subchannel) 2448 else 2352
                DiscConvertFormat.NRG -> if (nrgIsAudioOnly) 2352 else 2048
                else -> 2048
            }
            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            DiscConversionOutcome(
                detectedLayout = layout,
                report = DiscConversionReport(
                    sourceFilename = sourceFilename,
                    targetFormat = targetFormat,
                    primaryOutputFilename = primaryOutputFilename,
                    sidecarOutputFilename = sidecarOutputFilename,
                    inputBytes = source.totalRawBytes,
                    outputBytes = countingOut.bytesWritten,
                    sidecarBytes = sidecarBytesLen,
                    sectorCount = sectorsProcessed,
                    outputSectorSize = outSectorBytes,
                    sha1Hex = countingOut.sha1HexOrNull(),
                    crc32Hex = countingOut.crc32HexOrNull(),
                    elapsedMs = elapsed,
                    generatedSidecarPreview = sidecarPreviewText,
                    filesystemSummary = layout.filesystemSummary
                )
            )
        } finally {
            if (unwrappedSource !== source) {
                runCatching { unwrappedSource.close() }
            }
        }
    }

    private suspend fun convertByRebuildingFilesystem(
        rawInputBytes: Long,
        unwrappedSource: RandomAccessSectorSource,
        effectiveSectorSize: Int,
        effectiveUserOffset: Int,
        totalSectors: Long,
        layout: DetectedOpticalImageLayout,
        sourceFilename: String,
        targetFormat: DiscConvertFormat,
        primaryOut: OutputStream,
        primaryOutputFilename: String,
        options: DiscConversionOptions,
        startMs: Long,
        onProgress: ((Long, Long) -> Unit)?
    ): DiscConversionOutcome {
        val normSource = LayoutNormalizedSectorSource(
            delegate = unwrappedSource,
            physicalSectorSize = effectiveSectorSize,
            userDataOffset = effectiveUserOffset,
            totalSectors = totalSectors
        )
        val reader = IsoImageReader()
        val inspected = reader.inspectImage(normSource, sourceFilename, "")
        if (inspected.iso9660Level == null && inspected.udfRevision == null) {
            throw IllegalStateException(
                "Source image contains no ISO 9660 or UDF filesystem (e.g. raw Audio CD or unformatted binary). " +
                    "Use 'ISO Direct Copy (.iso)' or 'BIN / CUE' instead."
            )
        }

        val folderMap = linkedMapOf<String, DiscFolder>()
        val subDirPathsByParent = linkedMapOf<String, MutableList<String>>()
        val filesByParent = linkedMapOf<String, MutableList<DiscEntry>>()
        subDirPathsByParent[""] = mutableListOf()
        filesByParent[""] = mutableListOf()

        fun ensureDir(path: String): String {
            val clean = path.trim('/')
            if (clean.isEmpty()) return ""
            if (folderMap.containsKey(clean)) return clean
            val parent = clean.substringBeforeLast('/', "")
            if (parent.isNotEmpty()) ensureDir(parent)
            val name = clean.substringAfterLast('/')
            folderMap[clean] = DiscFolder(
                id = "conv_dir_$clean",
                name = name,
                parentId = if (parent.isEmpty()) "root" else "conv_dir_$parent"
            )
            subDirPathsByParent.getOrPut(parent) { mutableListOf() }.add(clean)
            subDirPathsByParent.getOrPut(clean) { mutableListOf() }
            filesByParent.getOrPut(clean) { mutableListOf() }
            return clean
        }

        for ((idx, entry) in inspected.entries.withIndex()) {
            val cleanPath = entry.path.trim('/')
            if (cleanPath.isEmpty()) continue
            if (entry.isDirectory) {
                ensureDir(cleanPath)
            } else {
                val parentPath = cleanPath.substringBeforeLast('/', "")
                if (parentPath.isNotEmpty()) ensureDir(parentPath)
                val parentId = if (parentPath.isEmpty()) "root" else "conv_dir_$parentPath"
                val contentSource: FileContentSource = if (entry.inlineData != null) {
                    FileContentSource.InMemoryBytes(entry.inlineData)
                } else {
                    FileContentSource.LocalIsoExtentSlice(
                        filePath = CONVERTER_SRC_SENTINEL,
                        extentLba = entry.extentLba,
                        sizeBytes = entry.sizeBytes
                    )
                }
                filesByParent.getOrPut(parentPath) { mutableListOf() }.add(
                    DiscFile(
                        id = "conv_file_$idx",
                        name = entry.name,
                        parentId = parentId,
                        source = contentSource
                    )
                )
            }
        }

        fun assemble(path: String): DiscFolder {
            val folder = if (path.isEmpty()) {
                DiscFolder(id = "root", name = "ROOT", parentId = null)
            } else {
                folderMap.getValue(path)
            }
            val subFolders = subDirPathsByParent[path].orEmpty().map { assemble(it) }
            val files = filesByParent[path].orEmpty()
            return folder.copy(children = subFolders + files)
        }

        val rootFolder = assemble("")
        val payloadBytes = inspected.entries.filter { !it.isDirectory }.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        val estSectors = ((payloadBytes + SECTOR_SIZE - 1L) / SECTOR_SIZE + 512L).coerceAtLeast(400L)

        val fsConfig = when (targetFormat) {
            DiscConvertFormat.ISO_9660 -> FileSystemConfig(
                preset = FileSystemPreset.ISO_9660,
                isoLevel = options.isoLevel,
                includeJoliet = false,
                includeRockRidge = false,
                includeUdf = false,
                outputFormat = OutputImageFormat.ISO,
                sectorMode = SectorMode.MODE_1_2048
            )
            DiscConvertFormat.ISO_9660_JOLIET -> FileSystemConfig(
                preset = FileSystemPreset.ISO_9660_JOLIET,
                isoLevel = options.isoLevel,
                includeJoliet = true,
                includeRockRidge = false,
                includeUdf = false,
                outputFormat = OutputImageFormat.ISO,
                sectorMode = SectorMode.MODE_1_2048
            )
            DiscConvertFormat.ISO_9660_ROCK_RIDGE -> FileSystemConfig(
                preset = FileSystemPreset.ISO_9660,
                isoLevel = options.isoLevel,
                includeJoliet = false,
                includeRockRidge = true,
                includeUdf = false,
                outputFormat = OutputImageFormat.ISO,
                sectorMode = SectorMode.MODE_1_2048
            )
            DiscConvertFormat.UDF -> FileSystemConfig(
                preset = FileSystemPreset.UDF_ONLY,
                isoLevel = options.isoLevel,
                includeJoliet = false,
                includeRockRidge = false,
                includeUdf = true,
                udfRevision = options.udfRevision,
                outputFormat = OutputImageFormat.ISO,
                sectorMode = SectorMode.MODE_1_2048
            )
            DiscConvertFormat.ISO_UDF_BRIDGE -> FileSystemConfig(
                preset = if (options.bridgeIncludeJoliet) FileSystemPreset.ISO_9660_JOLIET_UDF else FileSystemPreset.ISO_9660_UDF,
                isoLevel = options.isoLevel,
                includeJoliet = options.bridgeIncludeJoliet,
                includeRockRidge = false,
                includeUdf = true,
                udfRevision = options.udfRevision,
                outputFormat = OutputImageFormat.ISO,
                sectorMode = SectorMode.MODE_1_2048
            )
            else -> FileSystemConfig()
        }

        val volumeLabel = options.customVolumeLabel.trim()
            .ifBlank { inspected.volumeLabel.takeIf { it.isNotBlank() && it != "UNTITLED" } ?: "DISCFORGE_DISC" }
        val metadata = DiscMetadata(
            volumeLabel = volumeLabel,
            systemId = inspected.systemId.ifBlank { "ANDROID_DISCFORGE" },
            publisherId = inspected.publisherId,
            applicationId = inspected.applicationId.ifBlank { "DISCFORGE_CONVERTER" }
        )

        val primaryBoot = inspected.bootEntries.firstOrNull()
        val secondaryEfi = inspected.bootEntries.drop(1).firstOrNull { it.platform == com.example.model.BootPlatform.EFI }
        val bootConfig = if (fsConfig.usesIso9660 && options.preserveElToritoBoot && inspected.isBootable && primaryBoot != null) {
            val matching = inspected.entries.firstOrNull { !it.isDirectory && it.extentLba == primaryBoot.bootImageLba }
            val bootSize = matching?.sizeBytes ?: primaryBoot.estimatedSizeBytes
            val bootSrc = FileContentSource.LocalIsoExtentSlice(
                filePath = CONVERTER_SRC_SENTINEL,
                extentLba = primaryBoot.bootImageLba,
                sizeBytes = bootSize
            )
            val efiMatching = secondaryEfi?.let { e ->
                inspected.entries.firstOrNull { !it.isDirectory && it.extentLba == e.bootImageLba }
            }
            val efiSize = efiMatching?.sizeBytes ?: (secondaryEfi?.estimatedSizeBytes ?: 0L)
            val efiSrc = secondaryEfi?.let { e ->
                FileContentSource.LocalIsoExtentSlice(
                    filePath = CONVERTER_SRC_SENTINEL,
                    extentLba = e.bootImageLba,
                    sizeBytes = efiSize
                )
            }
            BootConfig(
                enabled = true,
                bootImageName = matching?.name ?: "el_torito_boot.img",
                bootImageSource = bootSrc,
                bootImageSize = bootSize,
                emulationType = primaryBoot.emulationType,
                platform = primaryBoot.platform,
                loadSegment = primaryBoot.loadSegment,
                sectorsToLoad = primaryBoot.sectorCount.coerceAtLeast(1),
                patchBootInfoTable = primaryBoot.hasBootInfoTable,
                secondaryEfiSource = efiSrc,
                secondaryEfiName = if (efiSrc != null) (efiMatching?.name ?: "uefi_boot.img") else "",
                secondaryEfiSize = if (efiSrc != null) efiSize else 0L
            )
        } else {
            BootConfig()
        }

        val converterResolver = object : ContentStreamResolver(null) {
            override fun openStream(source: FileContentSource): InputStream {
                if (source is FileContentSource.LocalIsoExtentSlice && source.filePath == CONVERTER_SRC_SENTINEL) {
                    return reader.openExtentStream(
                        source = normSource,
                        extentLba = source.extentLba,
                        sizeBytes = source.sizeBytes,
                        closeSource = false
                    )
                }
                return super.openStream(source)
            }
        }

        val writer = DiscImageWriterEngine(converterResolver)
        val bufferedOut = if (primaryOut is BufferedOutputStream) primaryOut else BufferedOutputStream(primaryOut, 262_144)
        val countingOut = DigestCountingOutputStream(bufferedOut, options.verifyChecksums)
        val capacityConfig = DiscCapacityConfig(
            mediaPreset = DiscMediaPreset.CUSTOM,
            totalSectors = estSectors,
            sectorMode = SectorMode.MODE_1_2048,
            fullCapacityPadding = false
        )

        var lastProgressMs = 0L
        var sectorsWritten = 0L
        writer.writeImage(
            root = rootFolder,
            fsConfig = fsConfig,
            capacityConfig = capacityConfig,
            metadata = metadata,
            bootConfig = bootConfig,
            outputStream = countingOut
        ).collect { prog ->
            sectorsWritten = prog.sectorsWritten
            val now = System.currentTimeMillis()
            if (prog.isCompleted || now - lastProgressMs >= 120L) {
                lastProgressMs = now
                onProgress?.invoke(prog.sectorsWritten, prog.totalSectors.coerceAtLeast(1L))
            }
        }
        countingOut.flush()

        val finalSectors = sectorsWritten.coerceAtLeast(countingOut.bytesWritten / SECTOR_SIZE.toLong())
        val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
        return DiscConversionOutcome(
            detectedLayout = layout,
            report = DiscConversionReport(
                sourceFilename = sourceFilename,
                targetFormat = targetFormat,
                primaryOutputFilename = primaryOutputFilename,
                sidecarOutputFilename = null,
                inputBytes = rawInputBytes,
                outputBytes = countingOut.bytesWritten,
                sidecarBytes = 0L,
                sectorCount = finalSectors,
                outputSectorSize = SECTOR_SIZE,
                sha1Hex = countingOut.sha1HexOrNull(),
                crc32Hex = countingOut.crc32HexOrNull(),
                elapsedMs = elapsed,
                filesystemSummary = fsConfig.summaryLabel()
            )
        )
    }

    private fun findTrackForLba(tracks: List<DiscTrackDescriptor>, lba: Long): DiscTrackDescriptor? {
        var matched: DiscTrackDescriptor? = tracks.firstOrNull()
        for (t in tracks) {
            if (lba >= t.startLba) matched = t else break
        }
        return matched
    }

    private fun wrapDataSector2352Into(data2048: ByteArray, lba: Long, isMode2: Boolean, raw: ByteArray) {
        raw.fill(0)
        raw[0] = 0x00
        for (i in 1..10) raw[i] = 0xFF.toByte()
        raw[11] = 0x00
        val totalFrames = (lba + 150L).toInt()
        raw[12] = intToBcd(totalFrames / (75 * 60))
        raw[13] = intToBcd((totalFrames / 75) % 60)
        raw[14] = intToBcd(totalFrames % 75)

        if (isMode2) {
            raw[15] = 0x02
            raw[16] = 0x00; raw[17] = 0x00; raw[18] = 0x08; raw[19] = 0x00
            raw[20] = 0x00; raw[21] = 0x00; raw[22] = 0x08; raw[23] = 0x00
            System.arraycopy(data2048, 0, raw, 24, SECTOR_SIZE)
            putU32LE(raw, 2072, computeEdc(raw, 16, 2056))
        } else {
            raw[15] = 0x01
            System.arraycopy(data2048, 0, raw, 16, SECTOR_SIZE)
            putU32LE(raw, 2064, computeEdc(raw, 0, 2064))
        }
    }

    /**
     * Generates a compliant Alcohol 120% v1.4 binary Media Descriptor (.MDS) file
     * matching the accompanying .MDF 2352-byte track image.
     */
    fun buildAlcoholMdsDescriptor(totalSectors: Long, isMode2: Boolean): ByteArray =
        buildAlcoholMdsDescriptorMultiTrack(
            tracks = listOf(
                DiscTrackDescriptor(
                    trackNumber = 1,
                    modeLabel = if (isMode2) "MODE2_RAW" else "MODE1_RAW",
                    sectorSize = 2352,
                    startLba = 0L,
                    frameCount = totalSectors,
                    pregapFrames = 150L,
                    isAudio = false,
                    isMode2 = isMode2
                )
            ),
            totalSectors = totalSectors,
            defaultIsMode2 = isMode2
        )

    fun buildAlcoholMdsDescriptorMultiTrack(
        tracks: List<DiscTrackDescriptor>,
        totalSectors: Long,
        defaultIsMode2: Boolean = false
    ): ByteArray {
        val effectiveTracks = tracks.ifEmpty {
            listOf(
                DiscTrackDescriptor(
                    trackNumber = 1,
                    modeLabel = if (defaultIsMode2) "MODE2_RAW" else "MODE1_RAW",
                    sectorSize = 2352,
                    startLba = 0L,
                    frameCount = totalSectors.coerceAtLeast(1L),
                    pregapFrames = 150L,
                    isAudio = false,
                    isMode2 = defaultIsMode2
                )
            )
        }
        val headerSize = 88
        val sessionSize = 24
        val trackSize = 80
        val extraSize = 8
        val footerSize = 16

        val sessionOffset = headerSize
        val trackOffset = sessionOffset + sessionSize
        val extraOffset = trackOffset + (trackSize * effectiveTracks.size)
        val footerOffset = extraOffset + (extraSize * effectiveTracks.size)
        val totalLen = footerOffset + footerSize

        val mds = ByteArray(totalLen)
        System.arraycopy("MEDIA DESCRIPTOR".toByteArray(StandardCharsets.US_ASCII), 0, mds, 0, 16)
        mds[16] = 0x01
        mds[17] = 0x04
        putU16LE(mds, 18, 0x0000)
        putU16LE(mds, 20, 1)
        putU32LE(mds, 80, sessionOffset.toLong())

        val leadOutStart = totalSectors.coerceAtLeast(effectiveTracks.last().startLba + effectiveTracks.last().frameCount)
        val firstTrackNum = effectiveTracks.first().trackNumber.coerceIn(1, 99)
        val lastTrackNum = effectiveTracks.last().trackNumber.coerceIn(firstTrackNum, 99)
        putU32LE(mds, sessionOffset + 0, -150L and 0xFFFFFFFFL)
        putU32LE(mds, sessionOffset + 4, leadOutStart)
        putU16LE(mds, sessionOffset + 8, effectiveTracks.size)
        mds[sessionOffset + 10] = effectiveTracks.size.coerceAtMost(99).toByte()
        mds[sessionOffset + 11] = 0
        putU16LE(mds, sessionOffset + 12, firstTrackNum)
        putU16LE(mds, sessionOffset + 14, lastTrackNum)
        putU32LE(mds, sessionOffset + 16, trackOffset.toLong())

        effectiveTracks.forEachIndexed { idx, trk ->
            val tOff = trackOffset + idx * trackSize
            val eOff = extraOffset + idx * extraSize
            val modeByte = when {
                trk.isAudio -> 0xA8
                trk.isMode2 -> 0xEC
                else -> 0xA9
            }
            val ctl = if (trk.isAudio) 0x00 else 0x14
            val secSz = trk.sectorSize.takeIf { it > 0 } ?: 2352
            val startByteOff = trk.startLba * secSz.toLong()
            val frames = trk.frameCount.coerceAtLeast(1L)
            val pregap = if (trk.pregapFrames > 0L) trk.pregapFrames else if (idx == 0) 150L else 0L

            mds[tOff + 0] = modeByte.toByte()
            mds[tOff + 1] = 0x00
            mds[tOff + 2] = ctl.toByte()
            mds[tOff + 4] = trk.trackNumber.coerceIn(1, 99).toByte()
            mds[tOff + 9] = 0x00
            mds[tOff + 10] = 0x02
            mds[tOff + 11] = 0x00
            putU32LE(mds, tOff + 12, eOff.toLong())
            putU16LE(mds, tOff + 16, secSz)
            putU32LE(mds, tOff + 28, trk.startLba)
            putU32LE(mds, tOff + 32, startByteOff and 0xFFFFFFFFL)
            putU32LE(mds, tOff + 36, 1L)
            putU32LE(mds, tOff + 40, footerOffset.toLong())

            putU32LE(mds, eOff + 0, pregap)
            putU32LE(mds, eOff + 4, frames)
        }

        putU32LE(mds, footerOffset + 0, 0L)
        putU32LE(mds, footerOffset + 4, 0L)
        return mds
    }
}

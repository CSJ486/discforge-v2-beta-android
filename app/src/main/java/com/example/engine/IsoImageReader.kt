package com.example.engine

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.example.engine.BinaryPrimitives.SECTOR_SIZE
import com.example.engine.BinaryPrimitives.decodeUdfCs0
import com.example.engine.BinaryPrimitives.getU16LE
import com.example.engine.BinaryPrimitives.getU32LE
import com.example.engine.BinaryPrimitives.getU64LE
import com.example.engine.BinaryPrimitives.udfCrc16
import com.example.model.BootEmulationType
import com.example.model.BootPlatform
import com.example.model.CueSubcodeFlag
import com.example.model.ImageChecksumResult
import com.example.model.ImageInspectionResult
import com.example.model.InspectedAudioTrack
import com.example.model.InspectedBootEntry
import com.example.model.InspectedCueFileTrack
import com.example.model.InspectedDiscEntry
import com.example.model.IntegrityCheckResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.Locale
import java.io.Closeable
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

interface RandomAccessSectorSource : Closeable {
    val totalRawBytes: Long
    val logicalSectorSize: Int
    val isRaw2352: Boolean
    fun readSector(lba: Long): ByteArray
    fun readBytesAtLba(lba: Long, offsetInExtent: Long, buffer: ByteArray, length: Int): Int
    fun readRawBytesAt(fileOffset: Long, dest: ByteArray, destOff: Int, length: Int): Int
}

class ChannelSectorSource(
    private val channel: FileChannel,
    private val closer: Closeable
) : RandomAccessSectorSource {

    override val totalRawBytes: Long = channel.size()
    override val logicalSectorSize: Int = SECTOR_SIZE
    override val isRaw2352: Boolean
    private val rawMode2Offset: Int

    private val blockSize = 65_536L
    private val maxCachedBlocks = 24
    private val blockCache = object : LinkedHashMap<Long, ByteArray>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, ByteArray>?): Boolean {
            return size > maxCachedBlocks
        }
    }

    init {
        val probe = ByteArray(24)
        if (totalRawBytes >= 2352L) {
            val bb = ByteBuffer.wrap(probe)
            channel.position(0L)
            channel.read(bb)
            val syncMatch = probe[0] == 0x00.toByte() &&
                (1..10).all { probe[it] == 0xFF.toByte() } &&
                probe[11] == 0x00.toByte()
            isRaw2352 = syncMatch
            rawMode2Offset = if (syncMatch && probe[15] == 0x02.toByte()) 24 else 16
        } else {
            isRaw2352 = false
            rawMode2Offset = 0
        }
    }

    @Synchronized
    private fun readRawAt(filePos: Long, dest: ByteArray, destOff: Int, length: Int): Int {
        if (filePos < 0L || filePos >= totalRawBytes) return -1
        var remaining = minOf(length.toLong(), totalRawBytes - filePos).toInt()
        var curPos = filePos
        var outOff = destOff
        var totalRead = 0
        while (remaining > 0) {
            val blockIdx = curPos / blockSize
            val inBlockOff = (curPos % blockSize).toInt()
            var block = blockCache[blockIdx]
            if (block == null) {
                val blockStart = blockIdx * blockSize
                val toLoad = minOf(blockSize, totalRawBytes - blockStart).toInt()
                block = ByteArray(toLoad)
                val bb = ByteBuffer.wrap(block)
                channel.position(blockStart)
                var loaded = 0
                while (loaded < toLoad) {
                    val n = channel.read(bb)
                    if (n <= 0) break
                    loaded += n
                }
                if (loaded < toLoad) {
                    block = block.copyOf(loaded)
                }
                blockCache[blockIdx] = block
            }
            if (inBlockOff >= block.size) break
            val copyLen = minOf(remaining, block.size - inBlockOff)
            System.arraycopy(block, inBlockOff, dest, outOff, copyLen)
            curPos += copyLen
            outOff += copyLen
            remaining -= copyLen
            totalRead += copyLen
        }
        return if (totalRead == 0) -1 else totalRead
    }

    override fun readSector(lba: Long): ByteArray {
        val buf = ByteArray(SECTOR_SIZE)
        val filePos = if (isRaw2352) {
            lba * 2352L + rawMode2Offset
        } else {
            lba * SECTOR_SIZE.toLong()
        }
        if (filePos < 0 || filePos >= totalRawBytes) {
            throw IOException("Sector $lba out of image bounds")
        }
        readRawAt(filePos, buf, 0, SECTOR_SIZE)
        return buf
    }

    override fun readBytesAtLba(lba: Long, offsetInExtent: Long, buffer: ByteArray, length: Int): Int {
        val sectorOffset = offsetInExtent / SECTOR_SIZE
        val byteInSector = (offsetInExtent % SECTOR_SIZE).toInt()
        val currentLba = lba + sectorOffset
        return if (!isRaw2352) {
            val filePos = currentLba * SECTOR_SIZE.toLong() + byteInSector
            readRawAt(filePos, buffer, 0, length)
        } else {
            val sector = readSector(currentLba)
            val copyLen = minOf(length, SECTOR_SIZE - byteInSector)
            System.arraycopy(sector, byteInSector, buffer, 0, copyLen)
            copyLen
        }
    }

    override fun readRawBytesAt(fileOffset: Long, dest: ByteArray, destOff: Int, length: Int): Int =
        readRawAt(fileOffset, dest, destOff, length)

    @Synchronized
    override fun close() {
        blockCache.clear()
        closer.close()
    }
}

/**
 * Slices a single data track (e.g. Session 2 MODE1/2352 on an Enhanced Audio CD) out of a multi-track BIN,
 * adjusting LBA reads by [trackStartByteOffset], [trackSectorSize], and [userDataOffset].
 */
class TrackSlicedSectorSource(
    val delegate: RandomAccessSectorSource,
    private val trackStartByteOffset: Long,
    private val trackSectorSize: Int,
    private val userDataOffset: Int,
    private val trackByteLength: Long
) : RandomAccessSectorSource {
    override val totalRawBytes: Long = trackByteLength
    override val logicalSectorSize: Int = SECTOR_SIZE
    override val isRaw2352: Boolean = trackSectorSize >= 2352

    override fun readSector(lba: Long): ByteArray {
        val sectorOffset = if (isRaw2352) {
            lba * trackSectorSize.toLong() + userDataOffset.toLong()
        } else {
            lba * SECTOR_SIZE.toLong()
        }
        if (sectorOffset < 0L || sectorOffset + SECTOR_SIZE > trackByteLength) {
            throw IOException("Sector $lba out of track bounds")
        }
        val out = ByteArray(SECTOR_SIZE)
        delegate.readRawBytesAt(trackStartByteOffset + sectorOffset, out, 0, SECTOR_SIZE)
        return out
    }

    override fun readBytesAtLba(lba: Long, offsetInExtent: Long, buffer: ByteArray, length: Int): Int {
        val sectorOff = offsetInExtent / SECTOR_SIZE
        val byteInSec = (offsetInExtent % SECTOR_SIZE).toInt()
        val sec = readSector(lba + sectorOff)
        val copyLen = minOf(length, SECTOR_SIZE - byteInSec)
        System.arraycopy(sec, byteInSec, buffer, 0, copyLen)
        return copyLen
    }

    override fun readRawBytesAt(fileOffset: Long, dest: ByteArray, destOff: Int, length: Int): Int {
        if (fileOffset < 0L || fileOffset >= trackByteLength) return -1
        val clampedLen = minOf(length.toLong(), trackByteLength - fileOffset).toInt()
        return delegate.readRawBytesAt(trackStartByteOffset + fileOffset, dest, destOff, clampedLen)
    }

    override fun close() {
        delegate.close()
    }
}

class IsoImageReader {

    fun openLocalFile(file: File): RandomAccessSectorSource {
        val fis = FileInputStream(file)
        return ChannelSectorSource(fis.channel, fis)
    }

    fun openOpticalLocalFile(file: File): RandomAccessSectorSource {
        return wrapOpticalContainerIfNeeded(openLocalFile(file))
    }

    fun openSafUri(context: Context, uri: Uri): RandomAccessSectorSource {
        val pfd: ParcelFileDescriptor = context.contentResolver.openFileDescriptor(uri, "r")
            ?: throw IOException("Cannot open file descriptor for URI: $uri")
        val fis = FileInputStream(pfd.fileDescriptor)
        return ChannelSectorSource(fis.channel, Closeable {
            fis.close()
            pfd.close()
        })
    }

    fun openOpticalSafUri(context: Context, uri: Uri): RandomAccessSectorSource {
        return wrapOpticalContainerIfNeeded(openSafUri(context, uri))
    }

    private fun wrapOpticalContainerIfNeeded(raw: RandomAccessSectorSource): RandomAccessSectorSource {
        return try {
            val probe = ByteArray(16)
            val n = raw.readRawBytesAt(0L, probe, 0, 16)
            if (n >= 8 && ChdCodecEngine.isChdHeader(probe)) {
                val chdInfo = ChdCodecEngine.inspectChd(raw)
                if (chdInfo != null && chdInfo.isReadableCodec) {
                    val chdSrc = ChdCodecEngine.openChdAsSectorSource(raw)
                    return object : RandomAccessSectorSource by chdSrc {
                        override fun close() {
                            chdSrc.close()
                            raw.close()
                        }
                    }
                }
            }
            if (n >= 4 && OpticalContainerCodec.isCsoHeader(probe)) {
                val csoInfo = OpticalContainerCodec.inspectCso(raw)
                if (csoInfo != null) {
                    return OpticalContainerCodec.CsoSectorSource(raw, csoInfo, closeRawOnClose = true)
                }
            }
            val nrgInfo = OpticalContainerCodec.inspectNrg(raw)
            if (nrgInfo != null) {
                return OpticalContainerCodec.NrgSectorSource(raw, nrgInfo, closeRawOnClose = true)
            }
            raw
        } catch (t: Throwable) {
            raw.close()
            throw t
        }
    }

    suspend fun inspectImage(
        source: RandomAccessSectorSource,
        filename: String,
        uriString: String
    ): ImageInspectionResult = withContext(Dispatchers.IO) {
        val totalBytes = source.totalRawBytes
        val physicalSectorSize = if (source.isRaw2352) 2352 else SECTOR_SIZE
        val totalSectors = totalBytes / physicalSectorSize
        val checks = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        var hasIso = false
        var hasJoliet = false
        var hasRockRidge = false
        var isBootable = false
        var bootDetails: String? = null
        var bootCatalogLba = 0L

        var isoVolumeLabel = ""
        var jolietVolumeLabel = ""
        var systemId = ""
        var publisherId = ""
        var applicationId = ""
        var creationTimestamp = ""
        var pvdSpaceSectors = 0L
        var isoRootLba = 0L
        var isoRootSize = 0L
        var jolietRootLba = 0L
        var jolietRootSize = 0L
        var hasCopyProtection = false
        var copyProtectionScheme: String? = null
        var copyProtectionDetails: String? = null

        // O(1) System Area probe (LBA 0..4 is already in the first 64 KB block cache — zero extra I/O)
        if (totalSectors > 16L) {
            runCatching {
                val lba0 = source.readSector(0L)
                val lba4 = source.readSector(4L)
                val sysHeader0 = String(lba0, 0, minOf(512, lba0.size), StandardCharsets.US_ASCII)
                val sysHeader4 = String(lba4, 0, minOf(512, lba4.size), StandardCharsets.US_ASCII)
                val combinedSys = "$sysHeader0 $sysHeader4"
                when {
                    combinedSys.contains("LICENSED BY SONY", ignoreCase = true) ||
                        combinedSys.contains("CD-XA001", ignoreCase = true) -> {
                        hasCopyProtection = true
                        copyProtectionScheme = "Console Disc (PlayStation)"
                        copyProtectionDetails = "PlayStation System Area license header detected (LICENSED BY SONY / CD-XA)"
                        checks.add("PlayStation console license header detected in System Area")
                    }
                    combinedSys.contains("SEGA SEGASATURN", ignoreCase = true) ||
                        combinedSys.contains("SEGA DREAMCAST", ignoreCase = true) ||
                        combinedSys.contains("SEGAKATANA", ignoreCase = true) -> {
                        hasCopyProtection = true
                        copyProtectionScheme = "Console Disc (SEGA)"
                        copyProtectionDetails = "SEGA hardware ring/IP.BIN header detected in System Area"
                        checks.add("SEGA console protection header detected in System Area")
                    }
                    combinedSys.contains("MICROSOFT*XBOX", ignoreCase = true) -> {
                        hasCopyProtection = true
                        copyProtectionScheme = "Console Disc (Xbox)"
                        copyProtectionDetails = "Xbox XDVDFS optical header detected"
                        checks.add("Xbox console header detected in System Area")
                    }
                }
            }
        }

        // Scan Volume Descriptors from LBA 16
        var lba = 16L
        var udfVrsFound = false
        var udfNsr = ""
        while (lba < minOf(totalSectors, 48L)) {
            currentCoroutineContext().ensureActive()
            val sec = source.readSector(lba)
            val sig = String(sec, 1, 5, StandardCharsets.US_ASCII)
            if (sig == "CD001") {
                val type = sec[0].toInt() and 0xFF
                when (type) {
                    1 -> {
                        hasIso = true
                        systemId = String(sec, 8, 32, StandardCharsets.US_ASCII).trim()
                        isoVolumeLabel = String(sec, 40, 32, StandardCharsets.US_ASCII).trim()
                        pvdSpaceSectors = getU32LE(sec, 80)
                        isoRootLba = getU32LE(sec, 158)
                        isoRootSize = getU32LE(sec, 166)
                        publisherId = String(sec, 318, 128, StandardCharsets.US_ASCII).trim()
                        applicationId = String(sec, 574, 128, StandardCharsets.US_ASCII).trim()
                        val copyrightId = String(sec, 702, 37, StandardCharsets.US_ASCII).trim()
                        val abstractId = String(sec, 739, 37, StandardCharsets.US_ASCII).trim()
                        val pvdMetaCombined = "$copyrightId $abstractId"
                        if (pvdMetaCombined.contains("COPY_PROTECT", ignoreCase = true) ||
                            pvdMetaCombined.contains("ANTI_COPY", ignoreCase = true) ||
                            pvdMetaCombined.contains("STARFORCE", ignoreCase = true) ||
                            pvdMetaCombined.contains("SECUROM", ignoreCase = true) ||
                            pvdMetaCombined.contains("SAFEDISC", ignoreCase = true) ||
                            pvdMetaCombined.contains("LASERLOCK", ignoreCase = true) ||
                            pvdMetaCombined.contains("TAGES", ignoreCase = true)
                        ) {
                            hasCopyProtection = true
                            if (copyProtectionScheme == null) {
                                copyProtectionScheme = "ECMA-119 PVD Marker"
                            }
                            if (copyProtectionDetails == null) {
                                copyProtectionDetails = "ECMA-119 Protection Marker ($copyrightId)"
                            }
                            checks.add("Copy-protection marker detected in PVD ($copyrightId)")
                        }
                        creationTimestamp = parseIso17Date(sec, 813)
                        checks.add("ISO 9660 Primary Volume Descriptor valid at LBA $lba")
                    }
                    0 -> {
                        val bootSysId = String(sec, 7, 32, StandardCharsets.US_ASCII).trim('\u0000', ' ')
                        if (bootSysId.startsWith("EL TORITO")) {
                            isBootable = true
                            bootCatalogLba = getU32LE(sec, 71)
                            checks.add("El Torito Boot Record detected at LBA $lba (Catalog LBA $bootCatalogLba)")
                        }
                    }
                    2 -> {
                        val esc1 = sec[88].toInt() and 0xFF
                        val esc2 = sec[89].toInt() and 0xFF
                        val esc3 = sec[90].toInt() and 0xFF
                        if (esc1 == 0x25 && esc2 == 0x2F && (esc3 == 0x40 || esc3 == 0x43 || esc3 == 0x45)) {
                            hasJoliet = true
                            jolietVolumeLabel = decodeJolietString(sec, 40, 32)
                            jolietRootLba = getU32LE(sec, 158)
                            jolietRootSize = getU32LE(sec, 166)
                            checks.add("Joliet Supplementary Volume Descriptor valid at LBA $lba")
                        }
                    }
                    255 -> {
                        // Terminator; continue briefly in case UDF VRS follows
                    }
                }
            } else if (sig == "BEA01") {
                udfVrsFound = true
            } else if (sig == "NSR02" || sig == "NSR03") {
                udfNsr = sig
            } else if (sig == "TEA01") {
                break
            } else if (hasIso && !udfVrsFound) {
                break
            }
            lba++
        }

        // Verify El Torito Boot Catalog (Initial/Default Entry + optional BIOS/UEFI Section Entries)
        val rawBootEntries = mutableListOf<InspectedBootEntry>()
        if (isBootable && bootCatalogLba in 1 until totalSectors) {
            val cat = source.readSector(bootCatalogLba)
            var sum = 0
            for (i in 0 until 32 step 2) {
                sum = (sum + getU16LE(cat, i)) and 0xFFFF
            }
            val sigOk = (cat[30].toInt() and 0xFF) == 0x55 && (cat[31].toInt() and 0xFF) == 0xAA
            if (sum == 0 && sigOk) {
                checks.add("El Torito Boot Catalog checksum & 0x55AA signature verified")
                val initialPlatform = if ((cat[1].toInt() and 0xFF) == 0xEF) BootPlatform.EFI else BootPlatform.X86_BIOS
                parseCatalogEntry(cat, 32, initialPlatform, source, totalSectors)?.let { rawBootEntries.add(it) }

                // Scan subsequent Section Headers (0x90 more sections, 0x91 final section)
                var pos = 64
                while (pos + 32 <= SECTOR_SIZE) {
                    val headerId = cat[pos].toInt() and 0xFF
                    if (headerId != 0x90 && headerId != 0x91) break
                    val secPlatform = if ((cat[pos + 1].toInt() and 0xFF) == 0xEF) BootPlatform.EFI else BootPlatform.X86_BIOS
                    val entryCount = getU16LE(cat, pos + 2).coerceIn(0, 60)
                    pos += 32
                    for (eIdx in 0 until entryCount) {
                        if (pos + 32 > SECTOR_SIZE) break
                        parseCatalogEntry(cat, pos, secPlatform, source, totalSectors)?.let { rawBootEntries.add(it) }
                        pos += 32
                    }
                    if (headerId == 0x91) break
                }

                if (rawBootEntries.isNotEmpty()) {
                    val descriptions = rawBootEntries.joinToString(" + ") { b ->
                        val pLabel = if (b.platform == BootPlatform.EFI) "UEFI" else "BIOS"
                        val bitTag = if (b.hasBootInfoTable) ", BIT" else ""
                        "$pLabel (${b.emulationType.label}$bitTag, LBA ${b.bootImageLba}, ${b.sectorCount} sec)"
                    }
                    bootDetails = "El Torito: $descriptions"
                } else {
                    val bootFlag = cat[32].toInt() and 0xFF
                    val loadRba = getU32LE(cat, 40)
                    bootDetails = "El Torito, Boot Flag=0x%02X, Boot Image LBA=$loadRba".format(bootFlag)
                }
            } else {
                warnings.add("El Torito Boot Catalog checksum verification failed")
            }
        }

        // Inspect UDF if VRS or AVDP exists (check standard LBA 256, then N-1, then N-256)
        var hasUdf = false
        var udfRevisionStr: String? = null
        var udfPartitionStart = 0L
        var udfFsdRelLba = 0L
        var udfFsdPartRef = 0
        var udfVolumeLabel = ""
        val physicalPartitions = mutableMapOf<Int, Long>()
        val logicalPartitionStarts = mutableMapOf<Int, Long>()
        var metadataPartRefPending: Triple<Int, Int, Long>? = null // (logicalRef, physNum, metaFileRelLba)

        val avdpCandidates = listOfNotNull(
            256L.takeIf { it < totalSectors },
            (totalSectors - 1L).takeIf { it > 256L },
            (totalSectors - 256L).takeIf { it > 256L }
        ).distinct()

        for (avdpLba in avdpCandidates) {
            val avdp = source.readSector(avdpLba)
            val tagId = getU16LE(avdp, 0)
            if (tagId == 2 && verifyUdfTag(avdp, 0, avdpLba)) {
                hasUdf = true
                checks.add("UDF Anchor Volume Descriptor Pointer (AVDP) verified at LBA $avdpLba")

                val vdsExtents = listOf(
                    getU32LE(avdp, 16) to getU32LE(avdp, 20),
                    getU32LE(avdp, 24) to getU32LE(avdp, 28)
                ).filter { it.first > 0L && it.second in 1 until totalSectors }

                for ((vdsLen, vdsLba) in vdsExtents) {
                    val vdsSectors = ((vdsLen + SECTOR_SIZE - 1L) / SECTOR_SIZE).coerceIn(1L, 32L)
                    for (i in 0 until vdsSectors) {
                        val absLba = vdsLba + i
                        if (absLba >= totalSectors) break
                        val vSec = source.readSector(absLba)
                        val vTag = getU16LE(vSec, 0)
                        if (vTag == 8 || vTag == 0) break
                        if (!verifyUdfTag(vSec, 0, absLba)) {
                            warnings.add("UDF VDS descriptor tag CRC mismatch at LBA $absLba")
                        }
                        when (vTag) {
                            1 -> {
                                if (udfVolumeLabel.isBlank()) {
                                    val dLen = (vSec[24 + 31].toInt() and 0xFF).coerceAtMost(31)
                                    if (dLen > 1) {
                                        udfVolumeLabel = decodeUdfCs0(vSec, 24, dLen)
                                    }
                                }
                            }
                            5 -> {
                                val pNum = getU16LE(vSec, 22)
                                val pStart = getU32LE(vSec, 188)
                                physicalPartitions[pNum] = pStart
                                if (pNum == 0 || udfPartitionStart == 0L) {
                                    udfPartitionStart = pStart
                                }
                            }
                            6 -> {
                                val revLo = vSec[240].toInt() and 0xFF
                                val revHi = vSec[241].toInt() and 0xFF
                                val rev = (revHi shl 8) or revLo
                                udfRevisionStr = "UDF %x.%02x".format(rev ushr 8, rev and 0xFF)
                                udfFsdRelLba = getU32LE(vSec, 252)
                                udfFsdPartRef = getU16LE(vSec, 256)

                                val mapLen = getU32LE(vSec, 264).toInt().coerceIn(0, SECTOR_SIZE - 440)
                                val mapCount = getU32LE(vSec, 268).toInt().coerceIn(0, 16)
                                var mpPos = 440
                                var mpIdx = 0
                                while (mpIdx < mapCount && mpPos + 6 <= 440 + mapLen) {
                                    val mapType = vSec[mpPos].toInt() and 0xFF
                                    val entryLen = vSec[mpPos + 1].toInt() and 0xFF
                                    if (entryLen < 6 || mpPos + entryLen > 440 + mapLen) break
                                    if (mapType == 1) {
                                        val physNum = getU16LE(vSec, mpPos + 4)
                                        logicalPartitionStarts[mpIdx] = physicalPartitions[physNum] ?: udfPartitionStart
                                    } else if (mapType == 2 && entryLen >= 64) {
                                        val mapId = String(vSec, mpPos + 5, 23, StandardCharsets.US_ASCII)
                                        val physNum = getU16LE(vSec, mpPos + 38)
                                        if (mapId.startsWith("*UDF Metadata")) {
                                            val metaFeRel = getU32LE(vSec, mpPos + 40)
                                            metadataPartRefPending = Triple(mpIdx, physNum, metaFeRel)
                                        } else {
                                            logicalPartitionStarts[mpIdx] = physicalPartitions[physNum] ?: udfPartitionStart
                                        }
                                    }
                                    mpPos += entryLen
                                    mpIdx++
                                }
                            }
                        }
                    }
                    if (physicalPartitions.isNotEmpty() && udfRevisionStr != null) break
                }

                // Resolve logical partition table after both Tag 5 and Tag 6 are scanned
                for ((idx, baseLba) in physicalPartitions) {
                    logicalPartitionStarts.putIfAbsent(idx, baseLba)
                }
                metadataPartRefPending?.let { (logRef, physNum, metaFeRel) ->
                    val basePhys = physicalPartitions[physNum] ?: udfPartitionStart
                    val resolvedMetaStart = resolveUdfMetadataPartitionStart(source, basePhys, metaFeRel)
                    if (resolvedMetaStart > 0L) {
                        logicalPartitionStarts[logRef] = resolvedMetaStart
                    }
                }

                if (udfVrsFound) {
                    checks.add("UDF Volume Recognition Sequence ($udfNsr) verified")
                }
                break
            }
        }

        // Traverse directory hierarchy (prefer Joliet -> UDF -> ISO 9660 with fallback)
        val entries = mutableListOf<InspectedDiscEntry>()
        var fileCount = 0
        var dirCount = 0
        var isoLevelDetected: String? = null

        if (hasIso) {
            // Probe root "." record for Rock Ridge SP entry anywhere in its SUSP area
            if (isoRootLba > 0L && isoRootLba < totalSectors) {
                val rootSec = source.readSector(isoRootLba)
                val recLen = rootSec[0].toInt() and 0xFF
                val idLen = rootSec[32].toInt() and 0xFF
                var p = 33 + idLen + if (idLen % 2 == 0) 1 else 0
                while (p + 4 <= recLen && p + 4 <= SECTOR_SIZE) {
                    val sig1 = rootSec[p].toInt() and 0xFF
                    val sig2 = rootSec[p + 1].toInt() and 0xFF
                    val eLen = rootSec[p + 2].toInt() and 0xFF
                    if (eLen < 4 || p + eLen > recLen) break
                    if (sig1 == 'S'.code && sig2 == 'P'.code) {
                        hasRockRidge = true
                        checks.add("Rock Ridge SUSP System Use Sharing Protocol detected")
                        break
                    }
                    p += eLen
                }
            }

            if (hasJoliet && jolietRootLba > 0L) {
                traverseIsoTree(source, jolietRootLba, jolietRootSize, totalSectors, "", isJoliet = true, hasRockRidge = false, visitedDirLbas = mutableSetOf(), out = entries)
                isoLevelDetected = "ISO 9660 + Joliet"
            } else if (hasUdf && udfPartitionStart > 0L) {
                traverseUdfTree(
                    source = source,
                    defaultPartStart = udfPartitionStart,
                    logicalPartitionStarts = logicalPartitionStarts,
                    fsdRelLba = udfFsdRelLba,
                    fsdPartRef = udfFsdPartRef,
                    totalSectors = totalSectors,
                    out = entries
                )
                isoLevelDetected = "ISO 9660"
                if (entries.isEmpty() && isoRootLba > 0L) {
                    traverseIsoTree(source, isoRootLba, isoRootSize, totalSectors, "", isJoliet = false, hasRockRidge = hasRockRidge, visitedDirLbas = mutableSetOf(), out = entries)
                    isoLevelDetected = detectIsoLevel(entries)
                }
            } else if (isoRootLba > 0L) {
                traverseIsoTree(source, isoRootLba, isoRootSize, totalSectors, "", isJoliet = false, hasRockRidge = hasRockRidge, visitedDirLbas = mutableSetOf(), out = entries)
                isoLevelDetected = detectIsoLevel(entries)
            }
        } else if (hasUdf && udfPartitionStart > 0L) {
            traverseUdfTree(
                source = source,
                defaultPartStart = udfPartitionStart,
                logicalPartitionStarts = logicalPartitionStarts,
                fsdRelLba = udfFsdRelLba,
                fsdPartRef = udfFsdPartRef,
                totalSectors = totalSectors,
                out = entries
            )
        }

        // Refine El Torito boot image sizes from matching ISO/UDF entries if present in directory tree
        val refinedBootEntries = rawBootEntries.map { boot ->
            val match = entries.firstOrNull { !it.isDirectory && it.extentLba == boot.bootImageLba && it.sizeBytes > 0L }
            if (match != null) boot.copy(estimatedSizeBytes = match.sizeBytes) else boot
        }

        for (e in entries) {
            if (e.isDirectory) dirCount++ else fileCount++
            if (!e.isDirectory && e.sizeBytes > 0L) {
                val endSector = e.extentLba + ((e.sizeBytes + SECTOR_SIZE - 1L) / SECTOR_SIZE)
                if (endSector > totalSectors) {
                    warnings.add("File '${e.path}' extent exceeds image boundary (ends at sector $endSector > $totalSectors)")
                }
            }
        }

        if (pvdSpaceSectors > 0L && pvdSpaceSectors > totalSectors) {
            warnings.add("PVD declares $pvdSpaceSectors sectors, but file only contains $totalSectors sectors (image may be truncated)")
        } else if (hasIso || hasUdf) {
            checks.add("All ${entries.size} filesystem entries reside within image sector bounds")
        }

        val isRawAudioBin = !hasIso && !hasUdf && !source.isRaw2352 &&
            filename.lowercase().endsWith(".bin") &&
            totalBytes >= 2352L && totalBytes % 2352L == 0L

        if (isRawAudioBin) {
            val cdDaSectors = totalBytes / 2352L
            val durationMsf = AudioCdEngine.formatCdMsf(cdDaSectors)
            val audioTrack = InspectedAudioTrack(
                trackNumber = 1,
                title = filename.substringBeforeLast('.').ifBlank { "Track 01" },
                performer = "Audio CD BIN",
                startSector = 0L,
                sectorCount = cdDaSectors,
                durationMsf = durationMsf,
                binUriString = uriString
            )
            return@withContext ImageInspectionResult(
                filename = filename,
                uriString = uriString,
                imageFormat = "CD-DA Audio BIN (2352 B/sector)",
                filesystemSummary = "Red Book Audio CD (PCM 16-bit 44.1 kHz)",
                iso9660Level = null,
                hasJoliet = false,
                hasRockRidge = false,
                udfRevision = null,
                volumeLabel = filename.substringBeforeLast('.').ifBlank { "AUDIO_CD" },
                systemId = "CD-DA",
                publisherId = "",
                applicationId = "DiscForge Audio CD Inspector",
                totalImageBytes = totalBytes,
                sectorCount = cdDaSectors,
                sectorSize = 2352,
                fileCount = 1,
                directoryCount = 0,
                creationTimestamp = "Unspecified",
                discCapacityProfile = "Audio CD ($durationMsf)",
                isBootable = false,
                bootDetails = null,
                bootEntries = emptyList(),
                entries = emptyList(),
                integrity = IntegrityCheckResult(
                    isValid = true,
                    summary = "Audio CD BIN detected ($cdDaSectors sectors, $durationMsf). Attach a .CUE sheet for multi-track ripping.",
                    checks = listOf(
                        "2352-byte aligned CD-DA PCM sector stream ($cdDaSectors sectors)",
                        "Ready for lossless WAV / FLAC ripping"
                    ),
                    warnings = emptyList()
                ),
                isAudioCd = true,
                audioTracks = listOf(audioTrack)
            )
        }

        if (!hasIso && !hasUdf) {
            warnings.add("Unrecognized optical disc volume signature (no ISO 9660 CD001 or UDF AVDP found)")
        }

        val fsSummary = buildList {
            if (hasIso) add(isoLevelDetected ?: "ISO 9660")
            if (hasRockRidge) add("Rock Ridge")
            if (hasUdf) add(udfRevisionStr ?: "UDF")
        }.joinToString(" + ").ifEmpty { "Unknown / Raw Binary" }

        val finalLabel = when {
            jolietVolumeLabel.isNotBlank() -> jolietVolumeLabel
            udfVolumeLabel.isNotBlank() -> udfVolumeLabel
            isoVolumeLabel.isNotBlank() -> isoVolumeLabel
            else -> "UNTITLED"
        }

        val profileGuess = when {
            totalBytes <= 200_000_000L -> "Mini CD / Partial Image"
            totalBytes <= 750_000_000L -> "CD-ROM / CD-R (650–700 MB)"
            totalBytes <= 4_800_000_000L -> "DVD-5 Single Layer (4.7 GB)"
            totalBytes <= 8_600_000_000L -> "DVD-9 Dual Layer (8.5 GB)"
            else -> "Blu-ray / Custom High-Capacity"
        }

        val isValid = (hasIso || hasUdf) && warnings.isEmpty()
        val summary = if (isValid) {
            "Integrity Verified — ${checks.size} checks passed"
        } else if (hasIso || hasUdf) {
            "Valid with ${warnings.size} warning(s)"
        } else {
            "Invalid or corrupted optical disc image"
        }

        // Single O(N) in-memory pass over already-indexed entries to detect disc protection schemes (zero extra I/O)
        detectProtectionInEntries(entries)?.let { (scheme, detail) ->
            hasCopyProtection = true
            if (copyProtectionScheme == null || copyProtectionScheme == "ECMA-119 PVD Marker") {
                copyProtectionScheme = scheme
                copyProtectionDetails = detail
            } else {
                copyProtectionDetails = "${copyProtectionDetails ?: ""} • $detail".trim(' ', '•')
            }
            checks.add("Copy protection signature detected: $scheme")
        }

        ImageInspectionResult(
            filename = filename,
            uriString = uriString,
            imageFormat = if (source.isRaw2352) "RAW BIN (2352 B/sector)" else "Standard ISO (2048 B/sector)",
            filesystemSummary = fsSummary,
            iso9660Level = isoLevelDetected,
            hasJoliet = hasJoliet,
            hasRockRidge = hasRockRidge,
            udfRevision = udfRevisionStr,
            volumeLabel = finalLabel,
            systemId = systemId,
            publisherId = publisherId,
            applicationId = applicationId,
            totalImageBytes = totalBytes,
            sectorCount = totalSectors,
            sectorSize = physicalSectorSize,
            fileCount = fileCount,
            directoryCount = dirCount,
            creationTimestamp = creationTimestamp.ifBlank { "Unspecified" },
            discCapacityProfile = profileGuess,
            isBootable = isBootable,
            bootDetails = bootDetails,
            bootEntries = refinedBootEntries,
            entries = entries,
            integrity = IntegrityCheckResult(
                isValid = isValid,
                summary = summary,
                checks = checks,
                warnings = warnings
            ),
            hasCopyProtection = hasCopyProtection,
            copyProtectionScheme = copyProtectionScheme,
            copyProtectionDetails = copyProtectionDetails
        )
    }

    data class AttachedBinSource(
        val filename: String,
        val uriString: String,
        val source: RandomAccessSectorSource
    )

    suspend fun inspectCueSheetWithBin(
        cueFilename: String,
        cueText: String,
        binSource: RandomAccessSectorSource?,
        binFilename: String,
        binUriString: String
    ): ImageInspectionResult {
        val map = linkedMapOf<String, AttachedBinSource>()
        if (binSource != null && binSource.totalRawBytes > 0L) {
            val attached = AttachedBinSource(
                filename = binFilename,
                uriString = binUriString,
                source = binSource
            )
            if (binFilename.isNotBlank()) {
                map[binFilename.lowercase(Locale.US)] = attached
            }
            map["file_idx:0"] = attached
        }
        return inspectCueSheetWithBins(
            cueFilename = cueFilename,
            cueText = cueText,
            attachedSourcesByKey = map,
            primaryBinHint = binFilename,
            fallbackSingleBin = if (binSource != null && binSource.totalRawBytes > 0L) {
                AttachedBinSource(binFilename, binUriString, binSource)
            } else null
        )
    }

    fun buildCueDataTrackSectorSource(
        cueText: String,
        attachedSourcesByKey: Map<String, AttachedBinSource>,
        fallbackSingleBin: AttachedBinSource? = null
    ): TrackSlicedSectorSource? {
        val binsByKey = linkedMapOf<String, Pair<Long, String>>()
        attachedSourcesByKey.forEach { (k, v) ->
            binsByKey[k.lowercase(Locale.US)] = v.source.totalRawBytes to v.uriString
        }
        val parsed = AudioCdEngine.parseCueSheetMultiBin(
            cueText = cueText,
            attachedBinsByKey = binsByKey,
            fallbackSingleBytes = fallbackSingleBin?.source?.totalRawBytes ?: 0L,
            fallbackSingleUri = fallbackSingleBin?.uriString.orEmpty()
        )
        val firstDataTrack = parsed.allFileTracks.firstOrNull { !it.isAudio && it.isAttached } ?: return null
        val dataBinEntry = attachedSourcesByKey["file_idx:${firstDataTrack.fileIndex}"]
            ?: attachedSourcesByKey[firstDataTrack.binFilename.lowercase(Locale.US)]
            ?: fallbackSingleBin
            ?: return null

        val modeUp = firstDataTrack.trackMode.uppercase(Locale.US)
        val secByteSize = firstDataTrack.sectorByteSize.takeIf { it > 0 } ?: 2352
        val userDataOffset = when {
            secByteSize == 2048 || modeUp.contains("2048") -> 0
            modeUp.contains("MODE2") -> 24
            else -> 16
        }
        val remainingBytes = (dataBinEntry.source.totalRawBytes - firstDataTrack.startByteOffsetInFile).coerceAtLeast(0L)
        val trackByteLength = if (firstDataTrack.sectorCount > 0L) {
            minOf(firstDataTrack.sectorCount * secByteSize.toLong(), remainingBytes)
        } else {
            remainingBytes
        }
        if (trackByteLength < SECTOR_SIZE.toLong()) return null

        return TrackSlicedSectorSource(
            delegate = dataBinEntry.source,
            trackStartByteOffset = firstDataTrack.startByteOffsetInFile,
            trackSectorSize = secByteSize,
            userDataOffset = userDataOffset,
            trackByteLength = trackByteLength
        )
    }

    suspend fun inspectCueSheetWithBins(
        cueFilename: String,
        cueText: String,
        attachedSourcesByKey: Map<String, AttachedBinSource>,
        primaryBinHint: String = "",
        fallbackSingleBin: AttachedBinSource? = null
    ): ImageInspectionResult = withContext(Dispatchers.IO) {
        val binsByKey = linkedMapOf<String, Pair<Long, String>>()
        attachedSourcesByKey.forEach { (k, v) ->
            binsByKey[k.lowercase(Locale.US)] = v.source.totalRawBytes to v.uriString
        }
        val parsed = AudioCdEngine.parseCueSheetMultiBin(
            cueText = cueText,
            attachedBinsByKey = binsByKey,
            fallbackSingleBytes = fallbackSingleBin?.source?.totalRawBytes ?: 0L,
            fallbackSingleUri = fallbackSingleBin?.uriString.orEmpty()
        )

        val uniqueAttachedTracks = parsed.allFileTracks.filter { it.isAttached }
        val uniqueAttachedBytes = uniqueAttachedTracks
            .distinctBy { "${it.fileIndex}:${it.binUriString}" }
            .sumOf { it.fileByteSize }
        val fallbackBytes = if (uniqueAttachedBytes > 0L) uniqueAttachedBytes else (fallbackSingleBin?.source?.totalRawBytes ?: 0L)
        val totalSectors = uniqueAttachedTracks.sumOf { it.sectorCount }.takeIf { it > 0L } ?: (fallbackBytes / 2352L)
        val durationMsf = AudioCdEngine.formatCdMsf(totalSectors)

        // Locate attached BIN source for first Data Track (e.g. Track 01 or Session 2 Data Track)
        val firstDataCueTrack = parsed.allFileTracks.firstOrNull { !it.isAudio && it.isAttached }
        val dataBinEntry: AttachedBinSource? = when {
            firstDataCueTrack != null -> {
                attachedSourcesByKey["file_idx:${firstDataCueTrack.fileIndex}"]
                    ?: attachedSourcesByKey[firstDataCueTrack.binFilename.lowercase(Locale.US)]
                    ?: fallbackSingleBin
            }
            parsed.dataTrackCount > 0 -> fallbackSingleBin ?: attachedSourcesByKey.values.firstOrNull()
            else -> null
        }

        val slicedDataSource = buildCueDataTrackSectorSource(cueText, attachedSourcesByKey, fallbackSingleBin)
        val sourceForDataInspect: RandomAccessSectorSource? = slicedDataSource ?: dataBinEntry?.source
        val dataInspection = if (sourceForDataInspect != null && sourceForDataInspect.totalRawBytes > 0L && parsed.dataTrackCount > 0) {
            runCatching {
                inspectImage(sourceForDataInspect, cueFilename.ifBlank { dataBinEntry?.filename ?: "disc.bin" }, dataBinEntry?.uriString.orEmpty())
            }.getOrNull()
        } else null

        if (parsed.tracks.isEmpty() && dataInspection != null && (dataInspection.iso9660Level != null || dataInspection.udfRevision != null)) {
            return@withContext dataInspection.copy(
                filename = cueFilename.ifBlank { dataInspection.filename },
                imageFormat = "Data CD (.BIN + .CUE • ${parsed.firstDataTrackMode ?: "2352 B/sector"})",
                cueSheetSource = cueText,
                cueFileTracks = parsed.allFileTracks
            )
        }

        val isMixedMode = parsed.dataTrackCount > 0 && parsed.tracks.isNotEmpty()
        val hasAnyCdg = parsed.tracks.any { it.hasCdgSubchannel }
        val targetBinHint = parsed.binFilename ?: primaryBinHint.ifBlank { cueFilename.substringBeforeLast('.') + ".bin" }
        val totalTrackFiles = parsed.allFileTracks.size
        val attachedTrackFiles = parsed.allFileTracks.count { it.isAttached }
        val missingTrackFiles = parsed.allFileTracks.filter { !it.isAttached }
        val hasAnyAttachedAudio = parsed.tracks.any { it.binUriString.isNotBlank() && it.sectorCount > 0L }
        val hasDataAttached = dataBinEntry != null && (dataBinEntry.source.totalRawBytes > 0L)
        val hasAnyAttached = uniqueAttachedTracks.isNotEmpty() || hasDataAttached
        val primaryDataUri = dataBinEntry?.uriString
            ?: uniqueAttachedTracks.firstOrNull()?.binUriString
            ?: fallbackSingleBin?.uriString.orEmpty()

        val checks = buildList {
            if (isMixedMode) {
                add("Mixed-Mode CUE parsed (${parsed.dataTrackCount} data + ${parsed.tracks.size} audio track(s))")
            } else {
                add("CUE sheet parsed (${parsed.tracks.size} audio track(s))")
            }
            if (hasAnyCdg) {
                add("CD+G RW_RAW subchannel graphics detected (2448 B/sector)")
            }
            if (parsed.fileCount > 1) {
                add("Multi-file CUE: $attachedTrackFiles/$totalTrackFiles track BIN(s) linked across ${parsed.fileCount} files")
            } else if (hasAnyAttached) {
                add("Paired BIN stream attached: ${dataBinEntry?.filename ?: targetBinHint} ($totalSectors sectors, $durationMsf)")
            }
            if (dataInspection != null && dataInspection.fileCount > 0) {
                add("Data track ISO/UDF indexed (${dataInspection.fileCount} file(s), ${dataInspection.directoryCount} folder(s))")
            }
        }
        val warnings = buildList {
            if (!hasAnyAttached) {
                add("Paired .BIN image ('$targetBinHint') is not attached yet. Tap 'Locate BIN' or 'Select BIN' below to inspect files or rip tracks.")
            } else if (missingTrackFiles.isNotEmpty()) {
                val previewNames = missingTrackFiles.take(3).joinToString(", ") { "T%02d (${it.binFilename})".format(it.trackNumber) }
                val extra = if (missingTrackFiles.size > 3) " +${missingTrackFiles.size - 3} more" else ""
                add("${missingTrackFiles.size} track BIN file(s) not attached yet: $previewNames$extra. Use Locate/Select BIN or Select Multiple .BINs.")
            }
        }

        val displayFilename = cueFilename.ifBlank { primaryBinHint.ifBlank { "disc_sheet.cue" } }
        val resolvedTitle = parsed.discTitle.ifBlank {
            dataInspection?.volumeLabel?.takeIf { it.isNotBlank() && it != "UNTITLED" }
                ?: cueFilename.substringBeforeLast('.').ifBlank { "Audio CD" }
        }
        val formatLabel = when {
            isMixedMode && parsed.fileCount > 1 -> "Multi-BIN Mixed-Mode CD (${parsed.firstDataTrackMode ?: "DATA"} + ${parsed.tracks.size} AUDIO)"
            isMixedMode && hasAnyCdg -> "Enhanced CD-Extra + CD+G (.BIN + .CUE • RW_RAW + ${parsed.firstDataTrackMode ?: "DATA"})"
            isMixedMode -> "Mixed-Mode CD (.BIN + .CUE • ${parsed.firstDataTrackMode ?: "DATA"} + AUDIO)"
            parsed.tracks.isEmpty() && parsed.dataTrackCount > 0 -> "Data CD (.BIN + .CUE • ${parsed.firstDataTrackMode ?: "MODE1/2352"})"
            parsed.fileCount > 1 -> "Multi-BIN Audio CD (.BIN + .CUE • ${parsed.tracks.size} tracks)"
            hasAnyCdg -> "Audio CD+G (.BIN + .CUE • 2448 B RW_RAW)"
            else -> "Audio CD (.BIN + .CUE • 2352 B/sector)"
        }
        val fsLabel = when {
            isMixedMode && dataInspection?.iso9660Level != null ->
                "${dataInspection.filesystemSummary} + Red Book ${if (hasAnyCdg) "CD+G" else "Audio"} (${parsed.tracks.size} tracks)"
            isMixedMode -> "Mixed-Mode (${parsed.firstDataTrackMode ?: "DATA"} + ${parsed.tracks.size} CD-DA Audio tracks)"
            parsed.tracks.isEmpty() && parsed.dataTrackCount > 0 ->
                dataInspection?.filesystemSummary ?: "Data Track (${parsed.firstDataTrackMode ?: "MODE1/2352"})"
            hasAnyCdg -> "Red Book Audio CD+G (16-bit 44.1 kHz PCM + RW_RAW Subcode)"
            else -> "Red Book Audio CD (PCM 16-bit 44.1 kHz)"
        }

        val hasCueRemarkProt = cueText.contains("REM COPY_PROTECTION ON", ignoreCase = true)
        val hasScmsFlag = parsed.tracks.any { CueSubcodeFlag.SCMS in it.flags }
        val resolvedProtectionScheme = dataInspection?.copyProtectionScheme ?: when {
            hasCueRemarkProt && hasScmsFlag -> "CUE Copy Protection + SCMS"
            hasCueRemarkProt -> "CUE Protection Remark"
            hasScmsFlag -> "SCMS (Serial Copy Management)"
            else -> null
        }
        val resolvedProtectionDetails = dataInspection?.copyProtectionDetails ?: when {
            hasCueRemarkProt && hasScmsFlag -> "CUE remark REM COPY_PROTECTION ON & Red Book SCMS subcode flag"
            hasCueRemarkProt -> "CUE Sheet Copy Protection Flag (REM COPY_PROTECTION ON)"
            hasScmsFlag -> "CD-DA Q-Channel SCMS anti-copying flag present in CUE sheet"
            else -> null
        }

        ImageInspectionResult(
            filename = displayFilename,
            uriString = primaryDataUri,
            imageFormat = formatLabel,
            filesystemSummary = fsLabel,
            iso9660Level = dataInspection?.iso9660Level,
            hasJoliet = dataInspection?.hasJoliet ?: false,
            hasRockRidge = dataInspection?.hasRockRidge ?: false,
            udfRevision = dataInspection?.udfRevision,
            volumeLabel = resolvedTitle,
            systemId = if (isMixedMode) "MIXED-MODE CD" else "CD-DA",
            publisherId = parsed.discPerformer,
            applicationId = if (hasAnyAttached) "${attachedTrackFiles}/${totalTrackFiles} BIN(s) linked (CUE: $cueFilename)" else targetBinHint,
            totalImageBytes = fallbackBytes,
            sectorCount = totalSectors,
            sectorSize = 2352,
            fileCount = (dataInspection?.fileCount ?: 0).takeIf { it > 0 } ?: parsed.tracks.size,
            directoryCount = dataInspection?.directoryCount ?: 0,
            creationTimestamp = dataInspection?.creationTimestamp ?: "Unspecified",
            discCapacityProfile = if (hasAnyAttached) "CD-DA / BIN ($attachedTrackFiles/$totalTrackFiles tracks • $durationMsf)" else "CUE Sheet (${parsed.tracks.size} audio, ${parsed.dataTrackCount} data)",
            isBootable = dataInspection?.isBootable ?: false,
            bootDetails = dataInspection?.bootDetails,
            bootEntries = dataInspection?.bootEntries ?: emptyList(),
            entries = dataInspection?.entries ?: emptyList(),
            integrity = IntegrityCheckResult(
                isValid = hasAnyAttached && (hasAnyAttachedAudio || hasDataAttached),
                summary = when {
                    !hasAnyAttached -> "CUE parsed (${parsed.tracks.size} audio, ${parsed.dataTrackCount} data track(s)) — Locate BIN to inspect/rip"
                    missingTrackFiles.isNotEmpty() -> "Partially linked ($attachedTrackFiles/$totalTrackFiles BINs attached) — Locate remaining track BINs"
                    isMixedMode -> "Mixed-Mode CD ready (${parsed.dataTrackCount} data + ${parsed.tracks.size} audio tracks, $durationMsf)"
                    else -> "Audio CD ready (${parsed.tracks.size} track(s), $durationMsf)"
                },
                checks = checks,
                warnings = warnings
            ),
            isAudioCd = parsed.tracks.isNotEmpty(),
            audioTracks = parsed.tracks,
            cueSheetSource = cueText,
            hasCopyProtection = (dataInspection?.hasCopyProtection == true) || hasCueRemarkProt || hasScmsFlag,
            copyProtectionScheme = resolvedProtectionScheme,
            copyProtectionDetails = resolvedProtectionDetails,
            cueFileTracks = parsed.allFileTracks
        )
    }

    private fun parseCatalogEntry(
        cat: ByteArray,
        offset: Int,
        platform: BootPlatform,
        source: RandomAccessSectorSource,
        totalSectors: Long
    ): InspectedBootEntry? {
        val bootFlag = cat[offset].toInt() and 0xFF
        if (bootFlag != 0x88) return null
        val mediaType = cat[offset + 1].toInt() and 0x0F
        val loadSegment = getU16LE(cat, offset + 2)
        val systemType = cat[offset + 4].toInt() and 0xFF
        val sectorCount = getU16LE(cat, offset + 6)
        val loadRba = getU32LE(cat, offset + 8)
        val emulation = BootEmulationType.entries.firstOrNull { it.code == mediaType } ?: BootEmulationType.NO_EMULATION

        var hasBit = false
        var estSize = when (emulation) {
            BootEmulationType.FLOPPY_1_20 -> 1_228_800L
            BootEmulationType.FLOPPY_1_44 -> 1_474_560L
            BootEmulationType.FLOPPY_2_88 -> 2_949_120L
            else -> maxOf(sectorCount.toLong() * 512L, 2048L)
        }

        if (loadRba in 1 until totalSectors) {
            runCatching {
                val sec0 = source.readSector(loadRba)
                val bitPvd = getU32LE(sec0, 8)
                val bitFile = getU32LE(sec0, 12)
                val bitLen = getU32LE(sec0, 16)
                if (bitPvd == 16L && bitFile == loadRba && bitLen in 64L..64L * 1024L * 1024L) {
                    hasBit = true
                    estSize = bitLen
                } else if ((sec0[510].toInt() and 0xFF) == 0x55 && (sec0[511].toInt() and 0xFF) == 0xAA) {
                    val bytesPerSec = getU16LE(sec0, 11)
                    val totSec16 = getU16LE(sec0, 19)
                    val totSec32 = getU32LE(sec0, 32)
                    val totalFatSectors = if (totSec16 > 0) totSec16.toLong() else totSec32
                    if (bytesPerSec == 512 && totalFatSectors in 100L..1_048_576L) {
                        val fatBytes = totalFatSectors * 512L
                        if (fatBytes > estSize || sectorCount == 0 || sectorCount == 1) {
                            estSize = fatBytes
                        }
                    }
                }
            }
        }

        return InspectedBootEntry(
            platform = platform,
            emulationType = emulation,
            bootable = true,
            loadSegment = if (loadSegment == 0) 0x07C0 else loadSegment,
            systemType = systemType,
            sectorCount = sectorCount,
            bootImageLba = loadRba,
            estimatedSizeBytes = estSize,
            hasBootInfoTable = hasBit
        )
    }

    suspend fun extractEntryToStream(
        source: RandomAccessSectorSource,
        entry: InspectedDiscEntry,
        output: OutputStream,
        onProgress: ((Long, Long) -> Unit)? = null
    ) = withContext(Dispatchers.IO) {
        if (entry.isDirectory || entry.sizeBytes == 0L) return@withContext
        val inline = entry.inlineData
        if (inline != null) {
            output.write(inline)
            onProgress?.invoke(inline.size.toLong(), entry.sizeBytes)
            output.flush()
            return@withContext
        }
        val buf = ByteArray(64 * 1024)
        var remaining = entry.sizeBytes
        var offset = 0L
        while (remaining > 0L) {
            currentCoroutineContext().ensureActive()
            val toRead = minOf(buf.size.toLong(), remaining).toInt()
            val n = source.readBytesAtLba(entry.extentLba, offset, buf, toRead)
            if (n <= 0) throw IOException("Unexpected EOF extracting ${entry.path}")
            output.write(buf, 0, n)
            remaining -= n
            offset += n
            onProgress?.invoke(offset, entry.sizeBytes)
        }
        output.flush()
    }

    fun resolveSelectedEntries(
        allEntries: List<InspectedDiscEntry>,
        selectedPaths: Set<String>
    ): List<InspectedDiscEntry> {
        if (selectedPaths.isEmpty()) return emptyList()
        val normalizedSelected = selectedPaths.map { "/" + it.trim('/') }.filter { it != "/" }
        if (normalizedSelected.isEmpty()) return emptyList()
        val selectedDirs = normalizedSelected.toSet()
        return allEntries.filter { entry ->
            val norm = "/" + entry.path.trim('/')
            norm in selectedDirs || selectedDirs.any { prefix -> norm.startsWith("$prefix/") }
        }
    }

    suspend fun extractEntriesToZipStream(
        source: RandomAccessSectorSource,
        entries: List<InspectedDiscEntry>,
        output: OutputStream,
        onProgress: ((itemIndex: Int, totalItems: Int, currentName: String, doneBytes: Long, totalBytes: Long) -> Unit)? = null
    ): Int = withContext(Dispatchers.IO) {
        val dirs = entries.filter { it.isDirectory }
        val files = entries.filter { !it.isDirectory }
        val totalBytes = files.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        var completedBytes = 0L
        var lastEmitBytes = -1L

        ZipOutputStream(output).use { zos ->
            zos.setLevel(4)
            val createdDirPaths = HashSet<String>()
            for (dir in dirs) {
                currentCoroutineContext().ensureActive()
                val dirZipPath = dir.path.trim('/') + "/"
                if (dirZipPath != "/" && createdDirPaths.add(dirZipPath)) {
                    zos.putNextEntry(ZipEntry(dirZipPath))
                    zos.closeEntry()
                }
            }

            val createdFilePaths = HashSet<String>()
            files.forEachIndexed { idx, file ->
                currentCoroutineContext().ensureActive()
                val fileZipPath = file.path.trim('/')
                if (fileZipPath.isNotEmpty() && createdFilePaths.add(fileZipPath)) {
                    zos.putNextEntry(ZipEntry(fileZipPath))
                    extractEntryToStream(source, file, zos) { doneInFile, _ ->
                        val overallDone = completedBytes + doneInFile
                        if (overallDone - lastEmitBytes >= 32_768L || doneInFile == file.sizeBytes) {
                            lastEmitBytes = overallDone
                            onProgress?.invoke(idx, files.size, file.name, overallDone, totalBytes)
                        }
                    }
                    zos.closeEntry()
                }
                completedBytes += file.sizeBytes.coerceAtLeast(0L)
                onProgress?.invoke(idx + 1, files.size, file.name, completedBytes, totalBytes)
            }
            zos.finish()
        }
        files.size
    }

    private fun detectProtectionInEntries(entries: List<InspectedDiscEntry>): Pair<String, String>? {
        var hasSystemCnf = false
        var hasPsxBinary = false
        for (entry in entries) {
            val upperName = entry.name.uppercase()
            val upperPath = entry.path.uppercase()
            when {
                upperName in SAFEDISC_FILES ->
                    return "SafeDisc" to "SafeDisc DRM loader ($upperName) found on disc"
                upperName in SECUROM_FILES ->
                    return "SecuROM" to "SecuROM protection module ($upperName) found on disc"
                upperName in STARFORCE_FILES ->
                    return "StarForce" to "StarForce driver/module ($upperName) found on disc"
                upperName in LASERLOCK_FILES || upperPath == "/LASERLOK" || upperPath.startsWith("/LASERLOK/") ->
                    return "LaserLock" to "LaserLock protection marker (${entry.path}) found on disc"
                upperName in AACS_FILES || upperPath == "/AACS" || upperPath.startsWith("/AACS/") ->
                    return "AACS / BD+" to "Blu-ray AACS encryption metadata (${entry.path}) found on disc"
                upperName == "SYSTEM.CNF" -> hasSystemCnf = true
                upperName == "PSX.EXE" ||
                    upperName.startsWith("SLUS_") ||
                    upperName.startsWith("SCUS_") ||
                    upperName.startsWith("SLES_") ||
                    upperName.startsWith("SCES_") ||
                    upperName.startsWith("SLPS_") ||
                    upperName.startsWith("SCPS_") -> hasPsxBinary = true
            }
        }
        if (hasSystemCnf && hasPsxBinary) {
            return "Console Disc (PlayStation)" to "PlayStation boot & binary signatures (SYSTEM.CNF + executable) detected"
        }
        return null
    }

    private companion object {
        val SAFEDISC_FILES = setOf("CLCD16.DLL", "CLCD32.DLL", "CLOKSPL.EXE", "SECDRV.SYS", "DRVMGT.DLL", "00000001.TMP")
        val SECUROM_FILES = setOf("CMS16.DLL", "CMS32_95.DLL", "CMS32_NT.DLL", "CMS_95.DLL", "CMS_NT.DLL")
        val STARFORCE_FILES = setOf("PROTECT.EXE", "PROTECT.DLL", "SFDRV01.SYS", "SFSYNC02.SYS")
        val LASERLOCK_FILES = setOf("LASERLOK.IN")
        val AACS_FILES = setOf("MKB_RO.INF", "UNIT_KEY_RO.INF", "AACS_AUTH.BIN")
    }

    private suspend fun traverseIsoTree(
        source: RandomAccessSectorSource,
        dirLba: Long,
        dirSize: Long,
        totalImageSectors: Long,
        parentPath: String,
        isJoliet: Boolean,
        hasRockRidge: Boolean,
        visitedDirLbas: MutableSet<Long>,
        out: MutableList<InspectedDiscEntry>
    ) {
        // Bounds + recursion trap guard so obfuscated/protected discs never freeze or throw EOF
        if (dirLba !in 0L until totalImageSectors) return
        if (visitedDirLbas.size >= 20_000) return
        if (!visitedDirLbas.add(dirLba)) return
        val requestedSectors = ((dirSize + SECTOR_SIZE - 1L) / SECTOR_SIZE).coerceIn(1L, 4096L)
        val totalSectors = minOf(requestedSectors, totalImageSectors - dirLba).coerceAtLeast(1L)
        val raw = ByteArray((totalSectors * SECTOR_SIZE).toInt())
        var loadedSectors = 0L
        for (s in 0 until totalSectors) {
            val absLba = dirLba + s
            if (absLba >= totalImageSectors) break
            val sec = runCatching { source.readSector(absLba) }.getOrNull() ?: break
            System.arraycopy(sec, 0, raw, (s * SECTOR_SIZE).toInt(), SECTOR_SIZE)
            loadedSectors++
        }
        if (loadedSectors == 0L) return

        // Support ISO Level 3 multi-extent files by merging consecutive identical names
        val pendingChildren = mutableListOf<InspectedDiscEntry>()
        var pos = 0
        val limitBytes = (loadedSectors * SECTOR_SIZE).toInt()
        while (pos < limitBytes) {
            currentCoroutineContext().ensureActive()
            val recLen = raw[pos].toInt() and 0xFF
            if (recLen == 0) {
                val nextSectorBoundary = ((pos / SECTOR_SIZE) + 1) * SECTOR_SIZE
                pos = nextSectorBoundary
                continue
            }
            if (pos + recLen > limitBytes || recLen < 33) break

            val extentLba = getU32LE(raw, pos + 2)
            val dataLen = getU32LE(raw, pos + 10)
            val flags = raw[pos + 25].toInt() and 0xFF
            val isDir = (flags and 0x02) != 0
            val idLen = raw[pos + 32].toInt() and 0xFF
            if (pos + 33 + idLen > limitBytes) break

            val isSpecialDot = idLen == 1 && (raw[pos + 33] == 0x00.toByte() || raw[pos + 33] == 0x01.toByte())
            if (!isSpecialDot && idLen > 0) {
                var name = if (isJoliet) {
                    decodeJolietString(raw, pos + 33, idLen)
                } else {
                    String(raw, pos + 33, idLen, StandardCharsets.US_ASCII)
                }.substringBefore(';')

                if (!isJoliet && hasRockRidge) {
                    val rrName = extractRockRidgeNm(raw, pos, recLen, idLen)
                    if (!rrName.isNullOrEmpty()) name = rrName
                }

                val path = if (parentPath.isEmpty()) "/$name" else "$parentPath/$name"
                val ts = parseIso7Date(raw, pos + 18)

                // Merge multi-extent records if non-final flag was used on previous record
                val prev = pendingChildren.lastOrNull()
                if (!isDir && prev != null && prev.path == path && prev.extentLba + ((prev.sizeBytes + SECTOR_SIZE - 1) / SECTOR_SIZE) == extentLba) {
                    pendingChildren[pendingChildren.lastIndex] = prev.copy(sizeBytes = prev.sizeBytes + dataLen)
                } else {
                    pendingChildren.add(
                        InspectedDiscEntry(
                            path = path,
                            name = name,
                            isDirectory = isDir,
                            sizeBytes = dataLen,
                            extentLba = extentLba,
                            modifiedTimestamp = ts
                        )
                    )
                }
            }
            pos += recLen
        }

        for (entry in pendingChildren) {
            out.add(entry)
            if (entry.isDirectory) {
                traverseIsoTree(source, entry.extentLba, entry.sizeBytes, totalImageSectors, entry.path, isJoliet, hasRockRidge, visitedDirLbas, out)
            }
        }
    }

    private fun resolveUdfMetadataPartitionStart(
        source: RandomAccessSectorSource,
        physicalPartStart: Long,
        metaFeRelLba: Long
    ): Long {
        return try {
            val absLba = physicalPartStart + metaFeRelLba
            if (absLba * SECTOR_SIZE >= source.totalRawBytes) return 0L
            val fe = source.readSector(absLba)
            val tagId = getU16LE(fe, 0)
            if (tagId != 261 && tagId != 266) return 0L
            val eaLen = getU32LE(fe, if (tagId == 266) 192 else 168).toInt()
            val adLen = getU32LE(fe, if (tagId == 266) 196 else 172).toInt()
            val adOff = (if (tagId == 266) 216 else 176) + eaLen
            val adType = getU16LE(fe, 34) and 0x07
            if (adOff + 8 > SECTOR_SIZE || adLen < 8) return 0L
            val relLoc = when (adType) {
                0 -> getU32LE(fe, adOff + 4)
                1 -> getU32LE(fe, adOff + 4)
                2 -> if (adOff + 16 <= SECTOR_SIZE) getU32LE(fe, adOff + 12) else 0L
                else -> 0L
            }
            if (relLoc > 0L) physicalPartStart + relLoc else 0L
        } catch (_: Exception) {
            0L
        }
    }

    private suspend fun traverseUdfTree(
        source: RandomAccessSectorSource,
        defaultPartStart: Long,
        logicalPartitionStarts: Map<Int, Long>,
        fsdRelLba: Long,
        fsdPartRef: Int,
        totalSectors: Long,
        out: MutableList<InspectedDiscEntry>
    ) {
        val fsdBase = logicalPartitionStarts[fsdPartRef] ?: defaultPartStart
        val fsdAbs = fsdBase + fsdRelLba
        if (fsdAbs < 0L || fsdAbs >= totalSectors) return
        val fsdSec = source.readSector(fsdAbs)
        if (getU16LE(fsdSec, 0) != 256) return
        val rootFeRelLba = getU32LE(fsdSec, 404)
        val rootFePartRef = getU16LE(fsdSec, 408)
        traverseUdfDir(
            source = source,
            defaultPartStart = defaultPartStart,
            logicalPartitionStarts = logicalPartitionStarts,
            partRef = rootFePartRef,
            feRelLba = rootFeRelLba,
            parentPath = "",
            totalSectors = totalSectors,
            visited = mutableSetOf(),
            out = out
        )
    }

    private fun readUdfFileEntryData(
        source: RandomAccessSectorSource,
        defaultPartStart: Long,
        logicalPartitionStarts: Map<Int, Long>,
        partRef: Int,
        feSec: ByteArray,
        totalSectors: Long
    ): ByteArray {
        val tagId = getU16LE(feSec, 0)
        if (tagId != 261 && tagId != 266) return ByteArray(0)
        val infoLen = getU64LE(feSec, 56).coerceIn(0L, 16L * 1024L * 1024L).toInt()
        if (infoLen == 0) return ByteArray(0)

        val eaLen = getU32LE(feSec, if (tagId == 266) 192 else 168).toInt().coerceAtLeast(0)
        val adLen = getU32LE(feSec, if (tagId == 266) 196 else 172).toInt().coerceAtLeast(0)
        val adOff = (if (tagId == 266) 216 else 176) + eaLen
        val adType = getU16LE(feSec, 34) and 0x07
        if (adOff >= SECTOR_SIZE) return ByteArray(0)
        val safeAdEnd = minOf(SECTOR_SIZE, adOff + adLen)

        if (adType == 3) {
            val copyLen = minOf(infoLen, safeAdEnd - adOff)
            return if (copyLen > 0) feSec.copyOfRange(adOff, adOff + copyLen) else ByteArray(0)
        }

        val out = ByteArray(infoLen)
        var written = 0
        var p = adOff
        val step = when (adType) {
            0 -> 8
            1 -> 16
            2 -> 20
            else -> return ByteArray(0)
        }

        val currentPartBase = logicalPartitionStarts[partRef] ?: defaultPartStart
        while (p + step <= safeAdEnd && written < infoLen) {
            val rawLen = getU32LE(feSec, p)
            val extType = (rawLen ushr 30).toInt() and 0x03
            val extBytes = (rawLen and 0x3FFFFFFFL).toInt()
            if (extBytes == 0) break

            val extRelLba: Long
            val extPartBase: Long
            when (adType) {
                0 -> {
                    extRelLba = getU32LE(feSec, p + 4)
                    extPartBase = currentPartBase
                }
                1 -> {
                    extRelLba = getU32LE(feSec, p + 4)
                    val targetRef = getU16LE(feSec, p + 8)
                    extPartBase = logicalPartitionStarts[targetRef] ?: currentPartBase
                }
                else -> {
                    extRelLba = getU32LE(feSec, p + 12)
                    val targetRef = getU16LE(feSec, p + 16)
                    extPartBase = logicalPartitionStarts[targetRef] ?: currentPartBase
                }
            }

            if (extType == 3) {
                // Continuation Allocation Descriptor pointing to next AD sector
                val nextAbs = extPartBase + extRelLba
                if (nextAbs in 0 until totalSectors) {
                    val contSec = source.readSector(nextAbs)
                    // Copy continuation ADs into local loop? Break safely after reading up to infoLen.
                    var cp = 0
                    val contEnd = minOf(SECTOR_SIZE, extBytes)
                    while (cp + step <= contEnd && written < infoLen) {
                        val cRawLen = getU32LE(contSec, cp)
                        val cBytes = (cRawLen and 0x3FFFFFFFL).toInt()
                        if (cBytes == 0) break
                        val cRelLba = when (adType) {
                            0, 1 -> getU32LE(contSec, cp + 4)
                            else -> getU32LE(contSec, cp + 12)
                        }
                        val cPart = when (adType) {
                            1 -> logicalPartitionStarts[getU16LE(contSec, cp + 8)] ?: extPartBase
                            2 -> logicalPartitionStarts[getU16LE(contSec, cp + 16)] ?: extPartBase
                            else -> extPartBase
                        }
                        val toCopy = minOf(cBytes, infoLen - written)
                        var extDone = 0
                        val sectors = (toCopy + SECTOR_SIZE - 1) / SECTOR_SIZE
                        for (s in 0 until sectors) {
                            val abs = cPart + cRelLba + s
                            if (abs !in 0 until totalSectors) break
                            val secData = source.readSector(abs)
                            val chunk = minOf(SECTOR_SIZE, toCopy - extDone, infoLen - written)
                            if (chunk <= 0) break
                            System.arraycopy(secData, 0, out, written, chunk)
                            written += chunk
                            extDone += chunk
                        }
                        cp += step
                    }
                }
                break
            } else if (extType == 0) {
                val toCopy = minOf(extBytes, infoLen - written)
                var extDone = 0
                val sectors = (toCopy + SECTOR_SIZE - 1) / SECTOR_SIZE
                for (s in 0 until sectors) {
                    val abs = extPartBase + extRelLba + s
                    if (abs !in 0 until totalSectors) break
                    val secData = source.readSector(abs)
                    val chunk = minOf(SECTOR_SIZE, toCopy - extDone, infoLen - written)
                    if (chunk <= 0) break
                    System.arraycopy(secData, 0, out, written, chunk)
                    written += chunk
                    extDone += chunk
                }
            } else {
                // Unrecorded extent (zeros)
                val toZero = minOf(extBytes, infoLen - written)
                written += toZero
            }
            p += step
        }
        return if (written == infoLen) out else out.copyOf(written)
    }

    private fun extractFirstExtentInfo(
        defaultPartStart: Long,
        logicalPartitionStarts: Map<Int, Long>,
        partRef: Int,
        feSec: ByteArray,
        infoLen: Long
    ): Pair<Long, ByteArray?> {
        if (infoLen <= 0L) return 0L to null
        val tagId = getU16LE(feSec, 0)
        if (tagId != 261 && tagId != 266) return 0L to null
        val eaLen = getU32LE(feSec, if (tagId == 266) 192 else 168).toInt().coerceAtLeast(0)
        val adLen = getU32LE(feSec, if (tagId == 266) 196 else 172).toInt().coerceAtLeast(0)
        val adOff = (if (tagId == 266) 216 else 176) + eaLen
        val adType = getU16LE(feSec, 34) and 0x07
        if (adOff >= SECTOR_SIZE) return 0L to null
        val safeEnd = minOf(SECTOR_SIZE, adOff + adLen)

        if (adType == 3) {
            val inlineSize = minOf(infoLen.toInt(), safeEnd - adOff)
            return if (inlineSize > 0) {
                0L to feSec.copyOfRange(adOff, adOff + inlineSize)
            } else 0L to null
        }
        val partBase = logicalPartitionStarts[partRef] ?: defaultPartStart
        return when (adType) {
            0 -> if (adOff + 8 <= safeEnd) (partBase + getU32LE(feSec, adOff + 4)) to null else 0L to null
            1 -> if (adOff + 16 <= safeEnd) {
                val targetRef = getU16LE(feSec, adOff + 8)
                val base = logicalPartitionStarts[targetRef] ?: partBase
                (base + getU32LE(feSec, adOff + 4)) to null
            } else 0L to null
            2 -> if (adOff + 20 <= safeEnd) {
                val targetRef = getU16LE(feSec, adOff + 16)
                val base = logicalPartitionStarts[targetRef] ?: partBase
                (base + getU32LE(feSec, adOff + 12)) to null
            } else 0L to null
            else -> 0L to null
        }
    }

    private suspend fun traverseUdfDir(
        source: RandomAccessSectorSource,
        defaultPartStart: Long,
        logicalPartitionStarts: Map<Int, Long>,
        partRef: Int,
        feRelLba: Long,
        parentPath: String,
        totalSectors: Long,
        visited: MutableSet<Pair<Int, Long>>,
        out: MutableList<InspectedDiscEntry>
    ) {
        if (!visited.add(partRef to feRelLba)) return
        val partBase = logicalPartitionStarts[partRef] ?: defaultPartStart
        val feAbs = partBase + feRelLba
        if (feAbs !in 0 until totalSectors) return

        val feSec = source.readSector(feAbs)
        val tagId = getU16LE(feSec, 0)
        if (tagId != 261 && tagId != 266) return

        val fidBuf = readUdfFileEntryData(source, defaultPartStart, logicalPartitionStarts, partRef, feSec, totalSectors)
        if (fidBuf.size < 38) return

        var pos = 0
        while (pos + 38 <= fidBuf.size) {
            currentCoroutineContext().ensureActive()
            val fidTag = getU16LE(fidBuf, pos)
            if (fidTag == 0) {
                val nextSec = ((pos / SECTOR_SIZE) + 1) * SECTOR_SIZE
                if (nextSec > pos && nextSec + 38 <= fidBuf.size) {
                    pos = nextSec
                    continue
                }
                break
            }
            if (fidTag != 257) break
            val chars = fidBuf[pos + 18].toInt() and 0xFF
            val idLen = fidBuf[pos + 19].toInt() and 0xFF
            val childFeRelLba = getU32LE(fidBuf, pos + 24)
            val childPartRef = getU16LE(fidBuf, pos + 28)
            val implLen = getU16LE(fidBuf, pos + 36)
            val isParent = (chars and 0x08) != 0
            val isDeleted = (chars and 0x04) != 0
            val isDir = (chars and 0x02) != 0

            val rawLen = 38 + implLen + idLen
            val paddedLen = (rawLen + 3) and 3.inv()
            if (paddedLen <= 0 || pos + rawLen > fidBuf.size) break

            if (!isParent && !isDeleted && idLen > 0) {
                val name = decodeUdfCs0(fidBuf, pos + 38 + implLen, idLen)
                if (name.isNotEmpty()) {
                    val path = if (parentPath.isEmpty()) "/$name" else "$parentPath/$name"
                    val childBase = logicalPartitionStarts[childPartRef] ?: defaultPartStart
                    val childFeAbs = childBase + childFeRelLba
                    if (childFeAbs in 0 until totalSectors) {
                        val childFe = source.readSector(childFeAbs)
                        val childInfoLen = getU64LE(childFe, 56)
                        val (extentAbsLba, inlineData) = if (isDir) {
                            0L to null
                        } else {
                            extractFirstExtentInfo(defaultPartStart, logicalPartitionStarts, childPartRef, childFe, childInfoLen)
                        }

                        out.add(
                            InspectedDiscEntry(
                                path = path,
                                name = name,
                                isDirectory = isDir,
                                sizeBytes = childInfoLen,
                                extentLba = extentAbsLba,
                                modifiedTimestamp = "",
                                inlineData = inlineData
                            )
                        )
                        if (isDir) {
                            traverseUdfDir(
                                source = source,
                                defaultPartStart = defaultPartStart,
                                logicalPartitionStarts = logicalPartitionStarts,
                                partRef = childPartRef,
                                feRelLba = childFeRelLba,
                                parentPath = path,
                                totalSectors = totalSectors,
                                visited = visited,
                                out = out
                            )
                        }
                    }
                }
            }
            pos += paddedLen
        }
    }

    private fun verifyUdfTag(buf: ByteArray, offset: Int, expectedLba: Long): Boolean {
        var sum = 0
        for (i in 0 until 16) {
            if (i != 4) sum = (sum + (buf[offset + i].toInt() and 0xFF)) and 0xFF
        }
        if (sum != (buf[offset + 4].toInt() and 0xFF)) return false
        val tagLoc = getU32LE(buf, offset + 12)
        if (tagLoc != expectedLba) return false
        val crc = getU16LE(buf, offset + 8)
        val crcLen = getU16LE(buf, offset + 10)
        if (crcLen > 0 && offset + 16 + crcLen <= buf.size) {
            val computed = udfCrc16(buf, offset + 16, crcLen)
            return computed == crc
        }
        return true
    }

    private fun extractRockRidgeNm(raw: ByteArray, recStart: Int, recLen: Int, idLen: Int): String? {
        var p = recStart + 33 + idLen + if (idLen % 2 == 0) 1 else 0
        val end = recStart + recLen
        while (p + 4 <= end) {
            val sig1 = raw[p].toInt() and 0xFF
            val sig2 = raw[p + 1].toInt() and 0xFF
            val entryLen = raw[p + 2].toInt() and 0xFF
            if (entryLen < 4 || p + entryLen > end) break
            if (sig1 == 'N'.code && sig2 == 'M'.code && entryLen > 5) {
                return String(raw, p + 5, entryLen - 5, StandardCharsets.UTF_8)
            }
            p += entryLen
        }
        return null
    }

    private fun decodeJolietString(buf: ByteArray, offset: Int, len: Int): String {
        val evenLen = len - (len % 2)
        return String(buf, offset, evenLen, StandardCharsets.UTF_16BE).trim('\u0000', ' ')
    }

    private fun parseIso17Date(buf: ByteArray, offset: Int): String {
        val raw = String(buf, offset, 14, StandardCharsets.US_ASCII)
        if (raw.length < 14 || raw.any { !it.isDigit() }) return ""
        return "${raw.substring(0, 4)}-${raw.substring(4, 6)}-${raw.substring(6, 8)} " +
            "${raw.substring(8, 10)}:${raw.substring(10, 12)}:${raw.substring(12, 14)} UTC"
    }

    private fun parseIso7Date(buf: ByteArray, offset: Int): String {
        val year = 1900 + (buf[offset].toInt() and 0xFF)
        val month = buf[offset + 1].toInt() and 0xFF
        val day = buf[offset + 2].toInt() and 0xFF
        val hour = buf[offset + 3].toInt() and 0xFF
        val min = buf[offset + 4].toInt() and 0xFF
        val sec = buf[offset + 5].toInt() and 0xFF
        return "%04d-%02d-%02d %02d:%02d:%02d".format(year, month, day, hour, min, sec)
    }

    private fun detectIsoLevel(entries: List<InspectedDiscEntry>): String {
        val hasMultiExtentOrLong = entries.any { it.name.length > 12 }
        return if (hasMultiExtentOrLong) "ISO 9660 Level 2/3" else "ISO 9660 Level 1"
    }

    fun openExtentStream(
        source: RandomAccessSectorSource,
        extentLba: Long,
        sizeBytes: Long,
        closeSource: Boolean = true
    ): InputStream {
        return object : InputStream() {
            private var offset = 0L
            private val single = ByteArray(1)

            override fun read(): Int {
                val n = read(single, 0, 1)
                return if (n <= 0) -1 else single[0].toInt() and 0xFF
            }

            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (offset >= sizeBytes) return -1
                val remaining = sizeBytes - offset
                val toRead = minOf(len.toLong(), remaining).toInt()
                if (toRead <= 0) return 0
                val n = if (off == 0) {
                    source.readBytesAtLba(extentLba, offset, b, toRead)
                } else {
                    val tmp = ByteArray(toRead)
                    val readCount = source.readBytesAtLba(extentLba, offset, tmp, toRead)
                    if (readCount > 0) System.arraycopy(tmp, 0, b, off, readCount)
                    readCount
                }
                if (n <= 0) return -1
                offset += n
                return n
            }

            override fun close() {
                if (closeSource) source.close()
            }
        }
    }

    suspend fun computeChecksums(context: Context, uri: Uri): ImageChecksumResult = withContext(Dispatchers.IO) {
        val ins = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Cannot open image stream for checksums: $uri")
        ins.use { computeChecksumsFromStream(it) }
    }

    suspend fun computeChecksums(file: File): ImageChecksumResult = withContext(Dispatchers.IO) {
        FileInputStream(file).use { computeChecksumsFromStream(it) }
    }

    private suspend fun computeChecksumsFromStream(stream: InputStream): ImageChecksumResult {
        val md5 = MessageDigest.getInstance("MD5")
        val sha1 = MessageDigest.getInstance("SHA-1")
        val sha256 = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            currentCoroutineContext().ensureActive()
            val n = stream.read(buf)
            if (n <= 0) break
            md5.update(buf, 0, n)
            sha1.update(buf, 0, n)
            sha256.update(buf, 0, n)
            total += n
        }
        fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
        return ImageChecksumResult(
            md5 = md5.digest().toHex(),
            sha1 = sha1.digest().toHex(),
            sha256 = sha256.digest().toHex(),
            byteCount = total
        )
    }
}

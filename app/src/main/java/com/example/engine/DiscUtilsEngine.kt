package com.example.engine

import com.example.engine.BinaryPrimitives.SECTOR_SIZE
import com.example.engine.BinaryPrimitives.getU16LE
import com.example.engine.BinaryPrimitives.getU32LE
import com.example.engine.BinaryPrimitives.putAsciiPadded
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.nio.charset.StandardCharsets

data class DiscUtilsAnalysis(
    val filename: String,
    val totalBytes: Long,
    val detectedContainer: String,
    val geometrySummary: String,
    val partitionOrVolumeLines: List<String>,
    val lba0HexDump: String,
    val isVhdFixed: Boolean = false
)

/**
 * Low-level disc & filesystem utility toolkit inspired by DiscUtils
 * (https://github.com/DiscUtils/DiscUtils): sector hex viewer, MBR/FAT BPB/ISO PVD/
 * El Torito/UDF/Fixed-VHD structure decoder, LBA/MSF/CHS calculator, and VHD <-> IMG tools.
 */
object DiscUtilsEngine {

    fun formatSectorHexDump(data: ByteArray, baseOffset: Long = 0L, maxBytes: Int = 512): String {
        val limit = minOf(data.size, maxBytes)
        val sb = StringBuilder()
        var pos = 0
        while (pos < limit) {
            sb.append("%08X  ".format(baseOffset + pos))
            for (i in 0 until 16) {
                if (pos + i < limit) {
                    sb.append("%02X ".format(data[pos + i].toInt() and 0xFF))
                } else {
                    sb.append("   ")
                }
                if (i == 7) sb.append(' ')
            }
            sb.append(" |")
            for (i in 0 until 16) {
                if (pos + i < limit) {
                    val c = data[pos + i].toInt() and 0xFF
                    sb.append(if (c in 32..126) c.toChar() else '.')
                }
            }
            sb.appendLine("|")
            pos += 16
        }
        return sb.toString()
    }

    fun inspectContainerAndFilesystems(
        source: RandomAccessSectorSource,
        filename: String
    ): DiscUtilsAnalysis {
        val totalBytes = source.totalRawBytes
        val lines = mutableListOf<String>()

        val sec0 = ByteArray(minOf(512L, totalBytes).toInt().coerceAtLeast(1))
        if (totalBytes > 0L) source.readRawBytesAt(0L, sec0, 0, sec0.size)

        var detected = "Raw Disc / Unknown"
        var geomSummary = "$totalBytes bytes (${totalBytes / 512L} x 512B sectors)"
        var isVhdFixed = false

        // 1. Check VHD Footer in last 512 bytes ("conectix")
        if (totalBytes >= 1024L) {
            val tail = ByteArray(512)
            source.readRawBytesAt(totalBytes - 512L, tail, 0, 512)
            val cookie = String(tail, 0, 8, StandardCharsets.US_ASCII)
            if (cookie == "conectix") {
                isVhdFixed = getU32BE(tail, 60) == 2L
                val origSize = getU64BE(tail, 40)
                val curSize = getU64BE(tail, 48)
                val cyls = getU16BE(tail, 56)
                val heads = tail[58].toInt() and 0xFF
                val spt = tail[59].toInt() and 0xFF
                val creator = String(tail, 28, 4, StandardCharsets.US_ASCII)
                val diskType = when (getU32BE(tail, 60).toInt()) {
                    2 -> "Fixed Hard Disk"
                    3 -> "Dynamic Hard Disk"
                    4 -> "Differencing Hard Disk"
                    else -> "Unknown"
                }
                detected = "Microsoft Virtual Hard Disk (.VHD • $diskType)"
                geomSummary = "Virtual Size: ${CapacityCalculator.formatBytes(curSize)} • CHS $cyls/$heads/$spt"
                lines.add("VHD Cookie: conectix | Creator: '$creator' | Original: $origSize B")
            }
        }

        // 2. Check ISO 9660 PVD at LBA 16 (2048 B or 2352 B raw)
        if (totalBytes >= 17L * SECTOR_SIZE) {
            val lba16 = runCatching { source.readSector(16L) }.getOrNull()
            if (lba16 != null && String(lba16, 1, 5, StandardCharsets.US_ASCII) == "CD001") {
                val vol = String(lba16, 40, 32, StandardCharsets.US_ASCII).trim()
                val volSecs = getU32LE(lba16, 80)
                val secModeStr = if (source.isRaw2352) "2352 B Raw BIN/MDF" else "2048 B ISO"
                detected = "Optical Disc Image ($secModeStr • ISO 9660)"
                geomSummary = "$volSecs logical sectors x ${if (source.isRaw2352) 2352 else 2048} B"
                lines.add("ISO 9660 PVD: Volume '$vol' ($volSecs sectors)")
            }
        }

        // 3. Check UDF AVDP at LBA 256
        if (totalBytes >= 257L * SECTOR_SIZE) {
            val lba256 = runCatching { source.readSector(256L) }.getOrNull()
            if (lba256 != null && getU16LE(lba256, 0) == 2 && getU32LE(lba256, 12) == 256L) {
                lines.add("UDF AVDP Tag 2 found at LBA 256 (VDS LBA ${getU32LE(lba256, 20)})")
                if (!detected.contains("Optical")) detected = "UDF Optical Disc Image"
            }
        }

        // 4. Check Sector 0 (Boot Signature 0x55AA: FAT12/16/32 BPB or MBR Partition Table)
        if (sec0.size >= 512 && (sec0[510].toInt() and 0xFF) == 0x55 && (sec0[511].toInt() and 0xFF) == 0xAA) {
            lines.add("Sector 0 Boot Signature: 0x55AA present")
            val bps = getU16LE(sec0, 11)
            val spc = sec0[13].toInt() and 0xFF
            val fats = sec0[16].toInt() and 0xFF
            val tot16 = getU16LE(sec0, 19)
            val tot32 = getU32LE(sec0, 32)
            val fatTotal = if (tot16 > 0) tot16.toLong() else tot32
            if (bps == 512 && spc in listOf(1, 2, 4, 8, 16, 32, 64) && fats in 1..2 && fatTotal > 0L) {
                val oem = String(sec0, 3, 8, StandardCharsets.US_ASCII).trim()
                val fsHint = String(sec0, 54, 8, StandardCharsets.US_ASCII).trim()
                val label = String(sec0, 43, 11, StandardCharsets.US_ASCII).trim()
                val heads = getU16LE(sec0, 26)
                val spt = getU16LE(sec0, 24)
                if (detected.startsWith("Raw Disc")) {
                    detected = "FAT Floppy / Partition Image (${fsHint.ifBlank { "FAT" }})"
                    geomSummary = "$fatTotal sectors • SPT=$spt, Heads=$heads"
                }
                lines.add("FAT BPB: OEM='$oem', Type='$fsHint', Label='$label', Total=$fatTotal sectors (${fatTotal * 512L / 1024L} KB)")
            }

            // MBR Partitions (offsets 446, 462, 478, 494)
            var foundPart = false
            for (p in 0 until 4) {
                val off = 446 + p * 16
                val status = sec0[off].toInt() and 0xFF
                val partType = sec0[off + 4].toInt() and 0xFF
                val lbaStart = getU32LE(sec0, off + 8)
                val partSecs = getU32LE(sec0, off + 12)
                if (partType != 0 && partSecs > 0L) {
                    if (!foundPart) {
                        if (detected.startsWith("Raw Disc")) detected = "MBR Partitioned Disk Image"
                        foundPart = true
                    }
                    val bootFlag = if (status == 0x80) "Active" else "Inactive"
                    lines.add("MBR Partition ${p + 1}: Type 0x%02X ($bootFlag), Start LBA $lbaStart, Size ${CapacityCalculator.formatBytes(partSecs * 512L)}".format(partType))
                }
            }
        }

        if (lines.isEmpty()) {
            lines.add("No MBR, FAT BPB, ISO 9660, UDF, or VHD headers matched in Sector 0 / LBA 16 / Footer.")
        }

        return DiscUtilsAnalysis(
            filename = filename,
            totalBytes = totalBytes,
            detectedContainer = detected,
            geometrySummary = geomSummary,
            partitionOrVolumeLines = lines,
            lba0HexDump = formatSectorHexDump(sec0, 0L, minOf(sec0.size, 512)),
            isVhdFixed = isVhdFixed
        )
    }

    suspend fun convertRawImgToFixedVhd(
        source: RandomAccessSectorSource,
        output: OutputStream,
        onProgress: ((Long, Long) -> Unit)? = null
    ) = withContext(Dispatchers.IO) {
        val rawSize = source.totalRawBytes
        val paddedSize = ((rawSize + 511L) / 512L) * 512L
        val buf = ByteArray(64 * 1024)
        var pos = 0L
        while (pos < rawSize) {
            currentCoroutineContext().ensureActive()
            val toRead = minOf(buf.size.toLong(), rawSize - pos).toInt()
            val n = source.readRawBytesAt(pos, buf, 0, toRead)
            if (n <= 0) break
            output.write(buf, 0, n)
            pos += n
            onProgress?.invoke(pos, paddedSize)
        }
        val rem = (paddedSize - rawSize).toInt()
        if (rem > 0) output.write(ByteArray(rem))
        output.write(buildFixedVhdFooter(paddedSize))
        output.flush()
    }

    suspend fun convertFixedVhdToRawImg(
        source: RandomAccessSectorSource,
        output: OutputStream,
        onProgress: ((Long, Long) -> Unit)? = null
    ) = withContext(Dispatchers.IO) {
        val total = source.totalRawBytes
        if (total <= 512L) throw IllegalArgumentException("File is too small to be a Fixed VHD image.")
        val tail = ByteArray(512)
        source.readRawBytesAt(total - 512L, tail, 0, 512)
        val hasFooter = String(tail, 0, 8, StandardCharsets.US_ASCII) == "conectix"
        val payloadBytes = if (hasFooter) total - 512L else total
        val buf = ByteArray(64 * 1024)
        var pos = 0L
        while (pos < payloadBytes) {
            currentCoroutineContext().ensureActive()
            val toRead = minOf(buf.size.toLong(), payloadBytes - pos).toInt()
            val n = source.readRawBytesAt(pos, buf, 0, toRead)
            if (n <= 0) break
            output.write(buf, 0, n)
            pos += n
            onProgress?.invoke(pos, payloadBytes)
        }
        output.flush()
    }

    fun buildFixedVhdFooter(virtualSizeBytes: Long): ByteArray {
        val footer = ByteArray(512)
        System.arraycopy("conectix".toByteArray(StandardCharsets.US_ASCII), 0, footer, 0, 8)
        putU32BE(footer, 8, 0x00000002L) // Features: Reserved bit always set
        putU32BE(footer, 12, 0x00010000L) // File Format Version 1.0
        putU64BE(footer, 16, -1L) // Data Offset: 0xFFFFFFFFFFFFFFFF for Fixed VHD
        putU32BE(footer, 24, ((System.currentTimeMillis() / 1000L) - 946684800L).coerceAtLeast(0L)) // Seconds since Jan 1, 2000
        putAsciiPadded(footer, 28, 4, "dfrg", 0x20) // Creator App
        putU32BE(footer, 32, 0x00010000L) // Creator Version 1.0
        putAsciiPadded(footer, 36, 4, "Wi2k", 0x20) // Creator Host OS
        putU64BE(footer, 40, virtualSizeBytes) // Original Size
        putU64BE(footer, 48, virtualSizeBytes) // Current Size

        // Compute standard VHD CHS per Microsoft VHD Spec
        val totalSectors = (virtualSizeBytes / 512L).coerceAtMost(65535L * 16L * 255L)
        val spt: Int
        val heads: Int
        val cyls: Int
        if (totalSectors <= 2880L) {
            spt = 18; heads = 2; cyls = (totalSectors / 36L).toInt().coerceAtLeast(1)
        } else {
            val sectorsPerTrack = if (totalSectors > 65535L * 16L * 63L) 255 else 63
            val hh = if (totalSectors > 65535L * 16L * 63L) 16 else 16
            spt = sectorsPerTrack
            heads = hh
            cyls = (totalSectors / (spt * heads)).toInt().coerceIn(1, 65535)
        }
        footer[56] = ((cyls ushr 8) and 0xFF).toByte()
        footer[57] = (cyls and 0xFF).toByte()
        footer[58] = heads.toByte()
        footer[59] = spt.toByte()
        putU32BE(footer, 60, 2L) // Disk Type = 2 (Fixed)

        // Unique 16-byte UUID
        val uuid = java.util.UUID.randomUUID()
        putU64BE(footer, 68, uuid.mostSignificantBits)
        putU64BE(footer, 76, uuid.leastSignificantBits)

        // Checksum (one's complement sum of all 512 bytes with checksum field [64..67] zeroed)
        var sum = 0L
        for (i in 0 until 512) {
            sum += (footer[i].toInt() and 0xFF)
        }
        putU32BE(footer, 64, sum.inv() and 0xFFFFFFFFL)
        return footer
    }

    fun calculateDiscAddresses(lba: Long, sectorSize: Int, heads: Int, spt: Int): String {
        val safeLba = lba.coerceAtLeast(0L)
        val byteOffset = safeLba * sectorSize.toLong()
        val msfTotal = safeLba + 150L
        val m = msfTotal / (75L * 60L)
        val s = (msfTotal / 75L) % 60L
        val f = msfTotal % 75L
        val safeSpt = spt.coerceAtLeast(1)
        val safeHeads = heads.coerceAtLeast(1)
        val cyl = safeLba / (safeHeads.toLong() * safeSpt.toLong())
        val rem = safeLba % (safeHeads.toLong() * safeSpt.toLong())
        val head = rem / safeSpt.toLong()
        val sector = (rem % safeSpt.toLong()) + 1L
        return buildString {
            appendLine("LBA: $safeLba (0x${safeLba.toString(16).uppercase()})")
            appendLine("Byte Offset (@ $sectorSize B): $byteOffset bytes (0x${byteOffset.toString(16).uppercase()})")
            appendLine("CD MSF (+150 pregap): %02d:%02d:%02d".format(m, s, f))
            append("CHS ($safeHeads H / $safeSpt SPT): Cylinder $cyl, Head $head, Sector $sector")
        }
    }

    private fun getU16BE(buf: ByteArray, offset: Int): Int =
        ((buf[offset].toInt() and 0xFF) shl 8) or (buf[offset + 1].toInt() and 0xFF)

    private fun getU32BE(buf: ByteArray, offset: Int): Long =
        ((buf[offset].toLong() and 0xFF) shl 24) or
            ((buf[offset + 1].toLong() and 0xFF) shl 16) or
            ((buf[offset + 2].toLong() and 0xFF) shl 8) or
            (buf[offset + 3].toLong() and 0xFF)

    private fun getU64BE(buf: ByteArray, offset: Int): Long {
        var r = 0L
        for (i in 0 until 8) r = (r shl 8) or (buf[offset + i].toLong() and 0xFF)
        return r
    }

    private fun putU32BE(buf: ByteArray, offset: Int, value: Long) {
        buf[offset] = ((value ushr 24) and 0xFF).toByte()
        buf[offset + 1] = ((value ushr 16) and 0xFF).toByte()
        buf[offset + 2] = ((value ushr 8) and 0xFF).toByte()
        buf[offset + 3] = (value and 0xFF).toByte()
    }

    private fun putU64BE(buf: ByteArray, offset: Int, value: Long) {
        for (i in 0 until 8) {
            buf[offset + i] = ((value ushr ((7 - i) * 8)) and 0xFF).toByte()
        }
    }
}

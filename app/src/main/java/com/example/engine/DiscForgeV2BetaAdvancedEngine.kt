package com.example.engine

import com.example.model.IsoHeaderFields
import com.example.model.IsoHeaderPatchReport
import com.example.model.SurfaceScanReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.CRC32

/**
 * Additional DiscForge v2 (Beta) Engine modules:
 * 1) Non-destructive ISO 9660 / Joliet Volume Header Patcher (PVD + Joliet SVD)
 * 2) Streaming Optical Surface Integrity & Archival Hash Scanner (CRC-32, MD5, SHA-1, SHA-256 + Radial Sector Map)
 */
object DiscForgeV2BetaAdvancedEngine {

    private const val ISO_SECTOR_SIZE = 2048
    private const val RAW_SECTOR_SIZE = 2352
    private const val DESCRIPTOR_SCAN_START_SECTOR = 16
    private const val DESCRIPTOR_SCAN_MAX_SECTOR = 32
    private const val STREAM_BUFFER_BYTES = 131_072
    private const val DENSITY_BUCKET_COUNT = 64

    private val CD_SYNC_HEADER = byteArrayOf(
        0x00, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(),
        0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(),
        0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x00
    )

    // ---------------- 4. ISO 9660 / Joliet Volume Header Patcher ----------------

    suspend fun readIsoHeaderFields(
        inputStream: InputStream,
        filename: String,
        imageSizeBytes: Long
    ): IsoHeaderFields = withContext(Dispatchers.IO) {
        val headerAreaBytes = DESCRIPTOR_SCAN_MAX_SECTOR * ISO_SECTOR_SIZE
        val buf = readUpTo(inputStream, headerAreaBytes)
        if (buf.size < (DESCRIPTOR_SCAN_START_SECTOR + 1) * ISO_SECTOR_SIZE) {
            throw IllegalArgumentException("Image is too small to contain an ISO 9660 Primary Volume Descriptor.")
        }

        var pvdSector = -1
        var pvdOffset = -1
        var jolietSvdSector: Long? = null

        for (sector in DESCRIPTOR_SCAN_START_SECTOR until DESCRIPTOR_SCAN_MAX_SECTOR) {
            val off = sector * ISO_SECTOR_SIZE
            if (off + ISO_SECTOR_SIZE > buf.size) break
            if (!matchesAscii(buf, off + 1, "CD001")) continue
            val type = buf[off].toInt() and 0xFF
            if (type == 1 && pvdSector < 0) {
                pvdSector = sector
                pvdOffset = off
            } else if (type == 2 && jolietSvdSector == null && isJolietEscape(buf, off + 88)) {
                jolietSvdSector = sector.toLong()
            } else if (type == 255) {
                break
            }
        }

        if (pvdSector < 0 || pvdOffset < 0) {
            throw IllegalArgumentException(
                "No standard 2048-byte ISO 9660 Primary Volume Descriptor found. Convert raw BIN/NRG/CHD images to ISO first."
            )
        }

        IsoHeaderFields(
            sourceFilename = filename,
            imageSizeBytes = imageSizeBytes,
            pvdSectorIndex = pvdSector.toLong(),
            jolietSvdSectorIndex = jolietSvdSector,
            systemId = readIsoAsciiField(buf, pvdOffset + 8, 32),
            volumeLabel = readIsoAsciiField(buf, pvdOffset + 40, 32),
            volumeSetId = readIsoAsciiField(buf, pvdOffset + 190, 128),
            publisherId = readIsoAsciiField(buf, pvdOffset + 318, 128),
            dataPreparerId = readIsoAsciiField(buf, pvdOffset + 446, 128),
            applicationId = readIsoAsciiField(buf, pvdOffset + 574, 128)
        )
    }

    suspend fun patchIsoHeaderStream(
        inputStream: InputStream,
        totalBytes: Long,
        outputStream: OutputStream,
        outputFilename: String,
        fields: IsoHeaderFields,
        onProgress: ((Float, String) -> Unit)? = null
    ): IsoHeaderPatchReport = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val sha256 = MessageDigest.getInstance("SHA-256")
        val maxPatchedSector = maxOf(fields.pvdSectorIndex, fields.jolietSvdSectorIndex ?: fields.pvdSectorIndex)
        val headerSectorCount = (maxPatchedSector + 1L).toInt().coerceAtLeast(DESCRIPTOR_SCAN_START_SECTOR + 1)

        onProgress?.invoke(0.03f, "Patching ISO 9660 / Joliet volume descriptors...")
        val sectorBuf = ByteArray(ISO_SECTOR_SIZE)
        var totalWritten = 0L

        for (sectorIdx in 0 until headerSectorCount) {
            currentCoroutineContext().ensureActive()
            val n = readFullyOrEof(inputStream, sectorBuf)
            if (n <= 0) break
            if (n == ISO_SECTOR_SIZE) {
                if (sectorIdx.toLong() == fields.pvdSectorIndex) {
                    if (!matchesAscii(sectorBuf, 1, "CD001") || (sectorBuf[0].toInt() and 0xFF) != 1) {
                        throw IOException("Primary Volume Descriptor verification failed at sector $sectorIdx")
                    }
                    writeIsoAsciiField(sectorBuf, 8, 32, fields.systemId)
                    writeIsoAsciiField(sectorBuf, 40, 32, fields.volumeLabel)
                    writeIsoAsciiField(sectorBuf, 190, 128, fields.volumeSetId)
                    writeIsoAsciiField(sectorBuf, 318, 128, fields.publisherId)
                    writeIsoAsciiField(sectorBuf, 446, 128, fields.dataPreparerId)
                    writeIsoAsciiField(sectorBuf, 574, 128, fields.applicationId)
                } else if (fields.jolietSvdSectorIndex != null && sectorIdx.toLong() == fields.jolietSvdSectorIndex) {
                    if (matchesAscii(sectorBuf, 1, "CD001") && (sectorBuf[0].toInt() and 0xFF) == 2) {
                        writeJolietUcs2BeField(sectorBuf, 8, 32, fields.systemId)
                        writeJolietUcs2BeField(sectorBuf, 40, 32, fields.volumeLabel)
                        writeJolietUcs2BeField(sectorBuf, 190, 128, fields.volumeSetId)
                        writeJolietUcs2BeField(sectorBuf, 318, 128, fields.publisherId)
                        writeJolietUcs2BeField(sectorBuf, 446, 128, fields.dataPreparerId)
                        writeJolietUcs2BeField(sectorBuf, 574, 128, fields.applicationId)
                    }
                }
            }
            outputStream.write(sectorBuf, 0, n)
            sha256.update(sectorBuf, 0, n)
            totalWritten += n
        }

        // Stream remaining disc sectors untouched at full speed
        val copyBuf = ByteArray(STREAM_BUFFER_BYTES)
        var lastEmit = 0L
        while (true) {
            currentCoroutineContext().ensureActive()
            val n = inputStream.read(copyBuf)
            if (n <= 0) break
            outputStream.write(copyBuf, 0, n)
            sha256.update(copyBuf, 0, n)
            totalWritten += n
            val now = System.currentTimeMillis()
            if (totalBytes > 0L && now - lastEmit > 120L) {
                lastEmit = now
                val frac = (totalWritten.toFloat() / totalBytes.toFloat()).coerceIn(0.05f, 0.99f)
                onProgress?.invoke(frac, "Writing patched ISO (${CapacityCalculator.formatBytes(totalWritten)})...")
            }
        }
        outputStream.flush()
        onProgress?.invoke(1.0f, "Patched ISO saved successfully")

        IsoHeaderPatchReport(
            outputFilename = outputFilename,
            totalBytes = totalWritten,
            patchedPvdSector = fields.pvdSectorIndex,
            patchedJolietSector = fields.jolietSvdSectorIndex,
            newVolumeLabel = fields.volumeLabel.trim(),
            outputSha256Hex = bytesToHexLower(sha256.digest()),
            elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
        )
    }

    // ---------------- 5. Optical Surface Integrity & Archival Hash Scanner ----------------

    suspend fun scanOpticalSurface(
        inputStream: InputStream,
        totalBytes: Long,
        filename: String,
        onProgress: ((Float, String) -> Unit)? = null
    ): SurfaceScanReport = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        onProgress?.invoke(0.02f, "Detecting optical sector geometry...")

        // Read initial probe window (up to 64 KB) to detect 2048 vs 2352 sector format
        val probeWindow = readUpTo(inputStream, 65_536)
        val (sectorSize, formatNote) = detectSectorFormat(probeWindow, totalBytes)

        val crc32 = CRC32()
        val md5 = MessageDigest.getInstance("MD5")
        val sha1 = MessageDigest.getInstance("SHA-1")
        val sha256 = MessageDigest.getInstance("SHA-256")

        val estimatedTotalSectors = if (totalBytes > 0L) {
            ((totalBytes + sectorSize - 1L) / sectorSize).coerceAtLeast(1L)
        } else {
            1L
        }
        val bucketDataCounts = LongArray(DENSITY_BUCKET_COUNT)
        val bucketTotalCounts = LongArray(DENSITY_BUCKET_COUNT)

        var totalSectors = 0L
        var dataSectors = 0L
        var zeroSectors = 0L
        var trailingZeroSectors = 0L
        var processedBytes = 0L
        var lastEmit = 0L

        val sectorCarry = ByteArray(sectorSize)
        var carryLen = 0

        fun processSector(sec: ByteArray, length: Int) {
            var allZero = true
            for (i in 0 until length) {
                if (sec[i].toInt() != 0) {
                    allZero = false
                    break
                }
            }
            val bucketIdx = if (estimatedTotalSectors > 1L) {
                ((totalSectors * DENSITY_BUCKET_COUNT) / estimatedTotalSectors)
                    .toInt()
                    .coerceIn(0, DENSITY_BUCKET_COUNT - 1)
            } else {
                0
            }
            bucketTotalCounts[bucketIdx]++
            if (allZero) {
                zeroSectors++
                trailingZeroSectors++
            } else {
                dataSectors++
                trailingZeroSectors = 0L
                bucketDataCounts[bucketIdx]++
            }
            totalSectors++
        }

        fun consumeChunk(chunk: ByteArray, len: Int) {
            crc32.update(chunk, 0, len)
            md5.update(chunk, 0, len)
            sha1.update(chunk, 0, len)
            sha256.update(chunk, 0, len)
            processedBytes += len

            var offset = 0
            while (offset < len) {
                val need = sectorSize - carryLen
                val take = minOf(need, len - offset)
                System.arraycopy(chunk, offset, sectorCarry, carryLen, take)
                carryLen += take
                offset += take
                if (carryLen == sectorSize) {
                    processSector(sectorCarry, sectorSize)
                    carryLen = 0
                }
            }
        }

        if (probeWindow.isNotEmpty()) {
            consumeChunk(probeWindow, probeWindow.size)
        }

        val ioBuf = ByteArray(STREAM_BUFFER_BYTES)
        while (true) {
            currentCoroutineContext().ensureActive()
            val n = inputStream.read(ioBuf)
            if (n <= 0) break
            consumeChunk(ioBuf, n)
            val now = System.currentTimeMillis()
            if (totalBytes > 0L && now - lastEmit > 120L) {
                lastEmit = now
                val frac = (processedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0.03f, 0.99f)
                onProgress?.invoke(
                    frac,
                    "Scanning sector $totalSectors (${CapacityCalculator.formatBytes(processedBytes)})..."
                )
            }
        }
        if (carryLen > 0) {
            processSector(sectorCarry, carryLen)
        }

        val densityBuckets = List(DENSITY_BUCKET_COUNT) { idx ->
            val tot = bucketTotalCounts[idx]
            if (tot <= 0L) 0f else (bucketDataCounts[idx].toFloat() / tot.toFloat()).coerceIn(0f, 1f)
        }

        onProgress?.invoke(1.0f, "Surface scan complete")
        SurfaceScanReport(
            sourceFilename = filename,
            totalBytes = processedBytes,
            detectedSectorSize = sectorSize,
            detectedFormatNote = formatNote,
            totalSectors = totalSectors,
            dataSectors = dataSectors,
            zeroSectors = zeroSectors,
            trailingZeroSectors = trailingZeroSectors,
            trailingZeroBytes = trailingZeroSectors * sectorSize.toLong(),
            densityBuckets = densityBuckets,
            crc32Hex = String.format(Locale.US, "%08X", crc32.value),
            md5Hex = bytesToHexLower(md5.digest()),
            sha1Hex = bytesToHexLower(sha1.digest()),
            sha256Hex = bytesToHexLower(sha256.digest()),
            elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
        )
    }

    fun formatSurfaceScanReportText(report: SurfaceScanReport): String = buildString {
        appendLine("DiscForge v2 (Beta) — Optical Surface & Archival Hash Report")
        appendLine("============================================================")
        appendLine("File: ${report.sourceFilename}")
        appendLine("Size: ${report.totalBytes} bytes (${CapacityCalculator.formatBytes(report.totalBytes)})")
        appendLine("Geometry: ${report.detectedSectorSize} bytes/sector • ${report.detectedFormatNote}")
        appendLine("Sectors: ${report.totalSectors} total | ${report.dataSectors} data | ${report.zeroSectors} zero-filled")
        appendLine("Trailing Zero Padding: ${report.trailingZeroSectors} sectors (${CapacityCalculator.formatBytes(report.trailingZeroBytes)})")
        appendLine("Scan Duration: ${report.elapsedMs} ms")
        appendLine()
        appendLine("Archival Checksums (Redump / TOSEC Compatible)")
        appendLine("------------------------------------------------------------")
        appendLine("CRC-32 : ${report.crc32Hex}")
        appendLine("MD5    : ${report.md5Hex}")
        appendLine("SHA-1  : ${report.sha1Hex}")
        appendLine("SHA-256: ${report.sha256Hex}")
    }

    // ---------------- Helpers ----------------

    private fun detectSectorFormat(probe: ByteArray, totalBytes: Long): Pair<Int, String> {
        val hasRawSync0 = probe.size >= 12 && CD_SYNC_HEADER.indices.all { probe[it] == CD_SYNC_HEADER[it] }
        val hasRawSync1 = probe.size >= RAW_SECTOR_SIZE + 12 &&
            CD_SYNC_HEADER.indices.all { probe[RAW_SECTOR_SIZE + it] == CD_SYNC_HEADER[it] }
        if (hasRawSync0 && (hasRawSync1 || totalBytes % RAW_SECTOR_SIZE == 0L)) {
            val modeByte = if (probe.size >= 16) probe[15].toInt() and 0xFF else 1
            return RAW_SECTOR_SIZE to "Raw 2352-byte CD-ROM Mode $modeByte"
        }
        val isoPvdOff = 16 * ISO_SECTOR_SIZE
        if (probe.size >= isoPvdOff + 6 && matchesAscii(probe, isoPvdOff + 1, "CD001")) {
            return ISO_SECTOR_SIZE to "ISO 9660 / Hybrid 2048-byte Sectors"
        }
        if (probe.size >= isoPvdOff + 6 && matchesAscii(probe, isoPvdOff + 1, "BEA01")) {
            return ISO_SECTOR_SIZE to "Pure UDF 2048-byte Sectors"
        }
        if (totalBytes > 0L && totalBytes % RAW_SECTOR_SIZE == 0L && totalBytes % ISO_SECTOR_SIZE != 0L) {
            return RAW_SECTOR_SIZE to "Raw 2352-byte Audio/Data Stream"
        }
        return ISO_SECTOR_SIZE to "Standard 2048-byte Logical Sectors"
    }

    private fun isJolietEscape(buf: ByteArray, offset: Int): Boolean {
        if (offset + 3 > buf.size) return false
        val b0 = buf[offset].toInt() and 0xFF
        val b1 = buf[offset + 1].toInt() and 0xFF
        val b2 = buf[offset + 2].toInt() and 0xFF
        return b0 == 0x25 && b1 == 0x2F && (b2 == 0x40 || b2 == 0x43 || b2 == 0x45)
    }

    private fun matchesAscii(buf: ByteArray, offset: Int, token: String): Boolean {
        if (offset < 0 || offset + token.length > buf.size) return false
        for (i in token.indices) {
            if (buf[offset + i].toInt().toChar() != token[i]) return false
        }
        return true
    }

    private fun readIsoAsciiField(buf: ByteArray, offset: Int, length: Int): String {
        val raw = String(buf, offset, length, StandardCharsets.ISO_8859_1)
        return raw.trimEnd(' ', '\u0000')
    }

    private fun writeIsoAsciiField(buf: ByteArray, offset: Int, length: Int, value: String) {
        val sanitized = value.trim().map { ch ->
            if (ch.code in 0x20..0x7E) ch else '_'
        }.joinToString("")
        for (i in 0 until length) {
            buf[offset + i] = if (i < sanitized.length) sanitized[i].code.toByte() else 0x20.toByte()
        }
    }

    private fun writeJolietUcs2BeField(buf: ByteArray, offset: Int, byteLength: Int, value: String) {
        val maxChars = byteLength / 2
        val trimmed = value.trim().take(maxChars)
        for (i in 0 until maxChars) {
            val ch = if (i < trimmed.length) trimmed[i].code else 0x0020
            buf[offset + i * 2] = ((ch ushr 8) and 0xFF).toByte()
            buf[offset + i * 2 + 1] = (ch and 0xFF).toByte()
        }
    }

    private fun readUpTo(input: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArray(maxBytes)
        var total = 0
        while (total < maxBytes) {
            val n = input.read(out, total, maxBytes - total)
            if (n <= 0) break
            total += n
        }
        return if (total == maxBytes) out else out.copyOf(total)
    }

    private fun readFullyOrEof(input: InputStream, target: ByteArray): Int {
        var total = 0
        while (total < target.size) {
            val n = input.read(target, total, target.size - total)
            if (n <= 0) break
            total += n
        }
        return total
    }

    private fun bytesToHexLower(bytes: ByteArray): String = buildString(bytes.size * 2) {
        for (b in bytes) {
            append(String.format(Locale.US, "%02x", b.toInt() and 0xFF))
        }
    }
}

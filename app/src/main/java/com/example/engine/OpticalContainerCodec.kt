package com.example.engine

import com.example.engine.BinaryPrimitives.SECTOR_SIZE
import com.example.engine.BinaryPrimitives.getU32LE
import com.example.engine.BinaryPrimitives.putU32LE
import com.example.model.AudioCdDiscMetadata
import com.example.model.AudioTrackMetadata
import com.example.model.CueSubcodeFlag
import com.example.model.DiscTrackDescriptor
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.yield
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.Inflater

data class CsoHeaderInfo(
    val version: Int,
    val headerSize: Int,
    val totalBytes: Long,
    val blockSize: Int,
    val totalBlocks: Int,
    val align: Int
)

data class NrgHeaderInfo(
    val versionLabel: String, // "NER5" or "NERO"
    val chunkTableOffset: Long,
    val dataStartOffset: Long,
    val dataByteLength: Long,
    val physicalSectorSize: Int,
    val userDataOffset: Int,
    val isMode2: Boolean,
    val tracks: List<DiscTrackDescriptor>
)

data class CsoWriteResult(
    val csoFileBytes: Long,
    val uncompressedBytes: Long,
    val totalBlocks: Long,
    val sha1Hex: String?,
    val crc32Hex: String?
)

object OpticalContainerCodec {

    private val CISO_MAGIC = byteArrayOf('C'.code.toByte(), 'I'.code.toByte(), 'S'.code.toByte(), 'O'.code.toByte())

    fun isCsoHeader(probe: ByteArray): Boolean {
        if (probe.size < 4) return false
        return probe[0] == CISO_MAGIC[0] &&
            probe[1] == CISO_MAGIC[1] &&
            probe[2] == CISO_MAGIC[2] &&
            probe[3] == CISO_MAGIC[3]
    }

    fun inspectCso(source: RandomAccessSectorSource): CsoHeaderInfo? {
        if (source.totalRawBytes < 24L) return null
        val hdr = ByteArray(24)
        val n = source.readRawBytesAt(0L, hdr, 0, 24)
        if (n < 24 || !isCsoHeader(hdr)) return null
        val headerSize = getU32LE(hdr, 4).toInt().let { if (it <= 0) 24 else it }
        val totalBytes = getU64LE(hdr, 8)
        val blockSize = getU32LE(hdr, 16).toInt()
        val version = hdr[20].toInt() and 0xFF
        val align = hdr[21].toInt() and 0xFF
        if (blockSize !in 512..65536 || totalBytes <= 0L) return null
        val totalBlocks = ((totalBytes + blockSize - 1L) / blockSize.toLong()).toInt()
        if (totalBlocks <= 0) return null
        return CsoHeaderInfo(
            version = if (version == 0) 1 else version,
            headerSize = headerSize,
            totalBytes = totalBytes,
            blockSize = blockSize,
            totalBlocks = totalBlocks,
            align = align
        )
    }

    class CsoSectorSource(
        private val rawSource: RandomAccessSectorSource,
        val info: CsoHeaderInfo,
        private val closeRawOnClose: Boolean = false
    ) : RandomAccessSectorSource {

        override val totalRawBytes: Long = info.totalBytes
        override val logicalSectorSize: Int = SECTOR_SIZE
        override val isRaw2352: Boolean = false

        private val indexTable: LongArray by lazy {
            val count = info.totalBlocks + 1
            val buf = ByteArray(count * 4)
            rawSource.readRawBytesAt(info.headerSize.toLong(), buf, 0, buf.size)
            LongArray(count) { i -> getU32LE(buf, i * 4) }
        }

        private val blockCache = object : LinkedHashMap<Int, ByteArray>(32, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, ByteArray>?): Boolean = size > 48
        }

        @Synchronized
        private fun readBlock(blockIdx: Int): ByteArray {
            if (blockIdx !in 0 until info.totalBlocks) {
                throw IOException("CSO block $blockIdx out of bounds (total ${info.totalBlocks})")
            }
            blockCache[blockIdx]?.let { return it }

            val rawIdx = indexTable[blockIdx]
            val nextIdx = indexTable[blockIdx + 1]
            val isUncompressed = (rawIdx and 0x80000000L) != 0L
            val offset = (rawIdx and 0x7FFFFFFFL) shl info.align
            val nextOffset = (nextIdx and 0x7FFFFFFFL) shl info.align
            val compSize = (nextOffset - offset).toInt().coerceAtLeast(0)
            val out = ByteArray(info.blockSize)

            if (isUncompressed) {
                val toRead = minOf(info.blockSize, compSize.takeIf { it > 0 } ?: info.blockSize)
                rawSource.readRawBytesAt(offset, out, 0, toRead)
            } else if (compSize > 0) {
                val compBuf = ByteArray(compSize)
                val read = rawSource.readRawBytesAt(offset, compBuf, 0, compSize)
                if (read > 0) {
                    val inflater = Inflater(true)
                    try {
                        inflater.setInput(compBuf, 0, read)
                        var off = 0
                        while (!inflater.finished() && off < out.size) {
                            val n = inflater.inflate(out, off, out.size - off)
                            if (n == 0) {
                                if (inflater.needsInput() || inflater.needsDictionary()) break
                            }
                            off += n
                        }
                    } finally {
                        inflater.end()
                    }
                }
            }
            blockCache[blockIdx] = out
            return out
        }

        override fun readRawBytesAt(fileOffset: Long, dest: ByteArray, destOff: Int, length: Int): Int {
            if (fileOffset < 0L || fileOffset >= totalRawBytes) return -1
            var remaining = minOf(length.toLong(), totalRawBytes - fileOffset).toInt()
            var curPos = fileOffset
            var outOff = destOff
            var totalRead = 0
            while (remaining > 0) {
                val blockIdx = (curPos / info.blockSize.toLong()).toInt()
                val inBlockOff = (curPos % info.blockSize.toLong()).toInt()
                val block = readBlock(blockIdx)
                val copyLen = minOf(remaining, info.blockSize - inBlockOff)
                if (copyLen <= 0) break
                System.arraycopy(block, inBlockOff, dest, outOff, copyLen)
                curPos += copyLen
                outOff += copyLen
                remaining -= copyLen
                totalRead += copyLen
            }
            return if (totalRead == 0) -1 else totalRead
        }

        override fun readSector(lba: Long): ByteArray {
            val pos = lba * SECTOR_SIZE.toLong()
            if (pos < 0L || pos >= totalRawBytes) throw IOException("CSO sector $lba out of bounds")
            val out = ByteArray(SECTOR_SIZE)
            readRawBytesAt(pos, out, 0, SECTOR_SIZE)
            return out
        }

        override fun readBytesAtLba(lba: Long, offsetInExtent: Long, buffer: ByteArray, length: Int): Int {
            val filePos = lba * SECTOR_SIZE.toLong() + offsetInExtent
            return readRawBytesAt(filePos, buffer, 0, length)
        }

        override fun close() {
            blockCache.clear()
            if (closeRawOnClose) rawSource.close()
        }
    }

    suspend fun writeCso(
        source: RandomAccessSectorSource,
        inputLogicalSectorSize: Int,
        inputUserDataOffset: Int,
        totalSectors: Long,
        zlibLevel: Int,
        computeHashes: Boolean,
        primaryOut: OutputStream,
        cacheDir: File?,
        onProgress: ((Long, Long) -> Unit)? = null
    ): CsoWriteResult {
        val safeSectors = totalSectors.coerceAtLeast(1L)
        val totalBytes = safeSectors * SECTOR_SIZE.toLong()
        val totalBlocks = safeSectors.toInt()
        val headerSize = 24
        val indexTableBytes = (totalBlocks + 1) * 4

        val tempFile = if (cacheDir != null && cacheDir.exists()) {
            File.createTempFile("discforge_cso_", ".tmp", cacheDir)
        } else {
            File.createTempFile("discforge_cso_", ".tmp")
        }

        try {
            val srcBuf = ByteArray(inputLogicalSectorSize.coerceAtLeast(SECTOR_SIZE))
            val user2048 = ByteArray(SECTOR_SIZE)
            val deflateOut = ByteArray(SECTOR_SIZE + 512)
            val indexTable = ByteArray(indexTableBytes)
            val deflater = Deflater(zlibLevel.coerceIn(1, 9), true)
            var lastProgressMs = 0L

            try {
                RandomAccessFile(tempFile, "rw").use { raf ->
                    val dataStartOffset = headerSize.toLong() + indexTableBytes.toLong()
                    raf.seek(dataStartOffset)
                    var writeOffset = dataStartOffset

                    for (blockIdx in 0 until totalBlocks) {
                        if ((blockIdx and 0x1FF) == 0) {
                            currentCoroutineContext().ensureActive()
                            yield()
                        }
                        srcBuf.fill(0)
                        user2048.fill(0)
                        val srcPos = blockIdx.toLong() * inputLogicalSectorSize.toLong()
                        val n = source.readRawBytesAt(srcPos, srcBuf, 0, inputLogicalSectorSize)
                        val copyLen = if (n > 0) minOf(SECTOR_SIZE, maxOf(0, n - inputUserDataOffset)) else 0
                        if (copyLen > 0) {
                            System.arraycopy(srcBuf, inputUserDataOffset, user2048, 0, copyLen)
                        }

                        deflater.reset()
                        deflater.setInput(user2048, 0, SECTOR_SIZE)
                        deflater.finish()
                        var compLen = 0
                        while (!deflater.finished() && compLen < deflateOut.size) {
                            val written = deflater.deflate(deflateOut, compLen, deflateOut.size - compLen)
                            if (written == 0) break
                            compLen += written
                        }

                        val storeRaw = compLen <= 0 || compLen >= SECTOR_SIZE
                        val indexVal = if (storeRaw) {
                            raf.write(user2048, 0, SECTOR_SIZE)
                            val v = writeOffset or 0x80000000L
                            writeOffset += SECTOR_SIZE.toLong()
                            v
                        } else {
                            raf.write(deflateOut, 0, compLen)
                            val v = writeOffset
                            writeOffset += compLen.toLong()
                            v
                        }
                        putU32LE(indexTable, blockIdx * 4, indexVal)

                        if ((blockIdx and 0x7F) == 0 || blockIdx == totalBlocks - 1) {
                            val now = System.currentTimeMillis()
                            if (blockIdx == totalBlocks - 1 || now - lastProgressMs >= 120L) {
                                lastProgressMs = now
                                onProgress?.invoke(blockIdx + 1L, safeSectors)
                            }
                        }
                    }

                    putU32LE(indexTable, totalBlocks * 4, writeOffset)

                    val header = ByteArray(headerSize)
                    System.arraycopy(CISO_MAGIC, 0, header, 0, 4)
                    putU32LE(header, 4, headerSize.toLong())
                    putU64LE(header, 8, totalBytes)
                    putU32LE(header, 16, SECTOR_SIZE.toLong())
                    header[20] = 0x01
                    header[21] = 0x00

                    raf.seek(0L)
                    raf.write(header)
                    raf.write(indexTable)
                }

                // Stream completed CSO to destination with optional SHA-1 / CRC-32 digest
                val md = if (computeHashes) java.security.MessageDigest.getInstance("SHA-1") else null
                val crc = if (computeHashes) CRC32() else null
                val ioBuf = ByteArray(262_144)
                var copied = 0L
                FileInputStream(tempFile).use { fis ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = fis.read(ioBuf)
                        if (read <= 0) break
                        primaryOut.write(ioBuf, 0, read)
                        md?.update(ioBuf, 0, read)
                        crc?.update(ioBuf, 0, read)
                        copied += read
                    }
                }
                primaryOut.flush()

                val sha1Hex = md?.digest()?.joinToString("") { "%02x".format(Locale.US, it.toInt() and 0xFF) }
                val crc32Hex = crc?.let { "%08X".format(Locale.US, it.value) }
                return CsoWriteResult(
                    csoFileBytes = copied,
                    uncompressedBytes = totalBytes,
                    totalBlocks = safeSectors,
                    sha1Hex = sha1Hex,
                    crc32Hex = crc32Hex
                )
            } finally {
                deflater.end()
            }
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    fun inspectNrg(source: RandomAccessSectorSource): NrgHeaderInfo? {
        val total = source.totalRawBytes
        if (total < 16L) return null

        var chunkOffset = -1L
        var versionLabel = ""

        if (total >= 12L) {
            val tail12 = ByteArray(12)
            if (source.readRawBytesAt(total - 12L, tail12, 0, 12) == 12) {
                val sig = String(tail12, 0, 4, StandardCharsets.US_ASCII)
                if (sig == "NER5") {
                    chunkOffset = getU64BE(tail12, 4)
                    versionLabel = "NER5"
                }
            }
        }
        if (chunkOffset < 0L && total >= 8L) {
            val tail8 = ByteArray(8)
            if (source.readRawBytesAt(total - 8L, tail8, 0, 8) == 8) {
                val sig = String(tail8, 0, 4, StandardCharsets.US_ASCII)
                if (sig == "NERO") {
                    chunkOffset = getU32BE(tail8, 4)
                    versionLabel = "NERO"
                }
            }
        }
        if (versionLabel.isEmpty() || chunkOffset !in 2048L until total) return null

        val chunkBytesLen = (total - chunkOffset - if (versionLabel == "NER5") 12L else 8L)
            .coerceIn(0L, 512L * 1024L).toInt()
        val chunkBuf = ByteArray(chunkBytesLen)
        source.readRawBytesAt(chunkOffset, chunkBuf, 0, chunkBytesLen)

        val tracks = mutableListOf<DiscTrackDescriptor>()
        var minDataOffset = 0L
        var maxDataEnd = chunkOffset
        var pos = 0

        while (pos + 8 <= chunkBuf.size) {
            val id = String(chunkBuf, pos, 4, StandardCharsets.US_ASCII)
            val len = getU32BE(chunkBuf, pos + 4).toInt()
            pos += 8
            if (len < 0 || pos + len > chunkBuf.size) break
            when (id) {
                "ETN2" -> {
                    var ep = pos
                    var tNum = 1
                    var curLba = 0L
                    while (ep + 32 <= pos + len) {
                        val trkOff = getU64BE(chunkBuf, ep)
                        val trkLen = getU64BE(chunkBuf, ep + 8)
                        val mode = getU32BE(chunkBuf, ep + 16).toInt()
                        val (secSize, isAudio, isMode2, modeLbl) = decodeNrgMode(mode)
                        val frames = if (secSize > 0) trkLen / secSize.toLong() else 0L
                        if (tNum == 1) minDataOffset = trkOff
                        maxDataEnd = maxOf(maxDataEnd, trkOff + trkLen)
                        tracks.add(
                            DiscTrackDescriptor(
                                trackNumber = tNum++,
                                modeLabel = modeLbl,
                                sectorSize = secSize,
                                startLba = curLba,
                                frameCount = frames,
                                isAudio = isAudio,
                                isMode2 = isMode2
                            )
                        )
                        curLba += frames
                        ep += 32
                    }
                }
                "ETNF" -> {
                    var ep = pos
                    var tNum = 1
                    var curLba = 0L
                    while (ep + 20 <= pos + len) {
                        val trkOff = getU32BE(chunkBuf, ep)
                        val trkLen = getU32BE(chunkBuf, ep + 4)
                        val mode = getU32BE(chunkBuf, ep + 8).toInt()
                        val (secSize, isAudio, isMode2, modeLbl) = decodeNrgMode(mode)
                        val frames = if (secSize > 0) trkLen / secSize.toLong() else 0L
                        if (tNum == 1) minDataOffset = trkOff
                        maxDataEnd = maxOf(maxDataEnd, trkOff + trkLen)
                        tracks.add(
                            DiscTrackDescriptor(
                                trackNumber = tNum++,
                                modeLabel = modeLbl,
                                sectorSize = secSize,
                                startLba = curLba,
                                frameCount = frames,
                                isAudio = isAudio,
                                isMode2 = isMode2
                            )
                        )
                        curLba += frames
                        ep += 20
                    }
                }
                "DAOX" -> {
                    if (len >= 22 + 42) {
                        var ep = pos + 22
                        var tNum = 1
                        var curLba = 0L
                        while (ep + 42 <= pos + len) {
                            val secSize = getU16BE(chunkBuf, ep + 12).let { if (it in 2048..2448) it else 2352 }
                            val modeCode = getU16BE(chunkBuf, ep + 14)
                            val index0 = getU64BE(chunkBuf, ep + 18)
                            val index1 = getU64BE(chunkBuf, ep + 26)
                            val nextOff = getU64BE(chunkBuf, ep + 34)
                            val trkOff = index1
                            val trkLen = (nextOff - index1).coerceAtLeast(0L)
                            val isAudio = modeCode == 0x0700 || (secSize == 2352 && modeCode == 0x07)
                            val isMode2 = (modeCode and 0x03) == 0x03 || (modeCode ushr 8) == 0x03
                            val frames = if (secSize > 0) trkLen / secSize.toLong() else 0L
                            if (tNum == 1) minDataOffset = trkOff
                            maxDataEnd = maxOf(maxDataEnd, nextOff.coerceAtMost(chunkOffset))
                            tracks.add(
                                DiscTrackDescriptor(
                                    trackNumber = tNum++,
                                    modeLabel = when {
                                        isAudio -> "AUDIO"
                                        secSize == 2048 -> "MODE1"
                                        isMode2 -> "MODE2_RAW"
                                        else -> "MODE1_RAW"
                                    },
                                    sectorSize = secSize,
                                    startLba = curLba,
                                    frameCount = frames,
                                    pregapFrames = if (index1 > index0 && secSize > 0) (index1 - index0) / secSize else 0L,
                                    isAudio = isAudio,
                                    isMode2 = isMode2
                                )
                            )
                            curLba += frames
                            ep += 42
                        }
                    }
                }
                "END!" -> break
            }
            pos += len
        }

        val firstSecSize = tracks.firstOrNull()?.sectorSize ?: 2048
        val dataLen = (minOf(chunkOffset, maxDataEnd) - minDataOffset).coerceAtLeast(0L)
        var userOff = 0
        var isMode2 = tracks.firstOrNull()?.isMode2 ?: false
        if (firstSecSize >= 2352 && dataLen >= 24L) {
            val probe = ByteArray(24)
            source.readRawBytesAt(minDataOffset, probe, 0, 24)
            val hasSync = probe[0] == 0x00.toByte() &&
                (1..10).all { probe[it] == 0xFF.toByte() } &&
                probe[11] == 0x00.toByte()
            if (hasSync) {
                isMode2 = probe[15] == 0x02.toByte()
                userOff = if (isMode2) 24 else 16
            }
        }

        return NrgHeaderInfo(
            versionLabel = versionLabel,
            chunkTableOffset = chunkOffset,
            dataStartOffset = minDataOffset,
            dataByteLength = dataLen,
            physicalSectorSize = firstSecSize,
            userDataOffset = userOff,
            isMode2 = isMode2,
            tracks = tracks
        )
    }

    private data class NrgModeDecoded(
        val sectorSize: Int,
        val isAudio: Boolean,
        val isMode2: Boolean,
        val modeLabel: String
    )

    private fun decodeNrgMode(mode: Int): NrgModeDecoded = when (mode) {
        0 -> NrgModeDecoded(2048, false, false, "MODE1")
        2 -> NrgModeDecoded(2048, false, true, "MODE2_FORM1")
        3 -> NrgModeDecoded(2336, false, true, "MODE2")
        5 -> NrgModeDecoded(2352, false, false, "MODE1_RAW")
        6 -> NrgModeDecoded(2352, false, true, "MODE2_RAW")
        7 -> NrgModeDecoded(2352, true, false, "AUDIO")
        else -> NrgModeDecoded(2048, false, false, "MODE1")
    }

    class NrgSectorSource(
        private val rawSource: RandomAccessSectorSource,
        val info: NrgHeaderInfo,
        private val closeRawOnClose: Boolean = false
    ) : RandomAccessSectorSource {
        override val totalRawBytes: Long = info.dataByteLength
        override val logicalSectorSize: Int = SECTOR_SIZE
        override val isRaw2352: Boolean = info.physicalSectorSize >= 2352

        override fun readRawBytesAt(fileOffset: Long, dest: ByteArray, destOff: Int, length: Int): Int {
            if (fileOffset < 0L || fileOffset >= totalRawBytes) return -1
            val avail = minOf(length.toLong(), totalRawBytes - fileOffset).toInt()
            if (avail <= 0) return -1
            return rawSource.readRawBytesAt(info.dataStartOffset + fileOffset, dest, destOff, avail)
        }

        override fun readSector(lba: Long): ByteArray {
            val out = ByteArray(SECTOR_SIZE)
            val fileOff = lba * info.physicalSectorSize.toLong() + info.userDataOffset.toLong()
            if (fileOff < 0L || fileOff >= totalRawBytes) throw IOException("NRG sector $lba out of bounds")
            readRawBytesAt(fileOff, out, 0, SECTOR_SIZE)
            return out
        }

        override fun readBytesAtLba(lba: Long, offsetInExtent: Long, buffer: ByteArray, length: Int): Int {
            val secOff = offsetInExtent / SECTOR_SIZE
            val byteInSec = (offsetInExtent % SECTOR_SIZE).toInt()
            val sec = readSector(lba + secOff)
            val copyLen = minOf(length, SECTOR_SIZE - byteInSec)
            System.arraycopy(sec, byteInSec, buffer, 0, copyLen)
            return copyLen
        }

        override fun close() {
            if (closeRawOnClose) rawSource.close()
        }
    }

    fun buildNrgNer5Footer(
        dataByteLength: Long,
        totalSectors: Long,
        sectorSize: Int,
        isMode2: Boolean,
        isAudio: Boolean
    ): ByteArray = buildNrgNer5Footer(
        tracks = listOf(
            DiscTrackDescriptor(
                trackNumber = 1,
                modeLabel = when {
                    isAudio -> "AUDIO"
                    isMode2 -> "MODE2_RAW"
                    else -> "MODE1_RAW"
                },
                sectorSize = sectorSize,
                startLba = 0L,
                frameCount = totalSectors,
                isAudio = isAudio,
                isMode2 = isMode2
            )
        ),
        dataByteLength = dataByteLength,
        defaultSectorSize = sectorSize,
        defaultIsMode2 = isMode2,
        defaultIsAudio = isAudio
    )

    fun buildNrgNer5Footer(
        tracks: List<DiscTrackDescriptor>,
        dataByteLength: Long,
        defaultSectorSize: Int = SECTOR_SIZE,
        defaultIsMode2: Boolean = false,
        defaultIsAudio: Boolean = false
    ): ByteArray {
        val effectiveTracks = tracks.ifEmpty {
            listOf(
                DiscTrackDescriptor(
                    trackNumber = 1,
                    modeLabel = if (defaultIsAudio) "AUDIO" else if (defaultIsMode2) "MODE2_RAW" else "MODE1",
                    sectorSize = defaultSectorSize,
                    startLba = 0L,
                    frameCount = if (defaultSectorSize > 0) dataByteLength / defaultSectorSize else 0L,
                    isAudio = defaultIsAudio,
                    isMode2 = defaultIsMode2
                )
            )
        }
        val etn2PayloadBytes = effectiveTracks.size * 32
        val baos = ByteArrayOutputStream(32 + etn2PayloadBytes)

        // ETN2 chunk (32 bytes per track)
        val etn2Header = ByteArray(8)
        System.arraycopy("ETN2".toByteArray(StandardCharsets.US_ASCII), 0, etn2Header, 0, 4)
        putU32BE(etn2Header, 4, etn2PayloadBytes.toLong())
        baos.write(etn2Header)

        var runningOffset = 0L
        effectiveTracks.forEachIndexed { idx, trk ->
            val secSz = trk.sectorSize.coerceAtLeast(SECTOR_SIZE)
            val byteOffset = if (trk.startLba > 0L) trk.startLba * secSz.toLong() else runningOffset
            val remaining = (dataByteLength - byteOffset).coerceAtLeast(0L)
            val trackLen = if (trk.frameCount > 0L) {
                minOf(remaining, trk.frameCount * secSz.toLong())
            } else if (idx == effectiveTracks.lastIndex) {
                remaining
            } else {
                0L
            }
            runningOffset = (byteOffset + trackLen).coerceAtMost(dataByteLength)

            val entry = ByteArray(32)
            putU64BE(entry, 0, byteOffset)
            putU64BE(entry, 8, trackLen)
            val nrgMode = when {
                trk.isAudio -> 7L
                secSz == 2352 && trk.isMode2 -> 6L
                secSz == 2352 -> 5L
                trk.isMode2 -> 2L
                else -> 0L
            }
            putU32BE(entry, 16, nrgMode)
            putU32BE(entry, 20, trk.startLba)
            baos.write(entry)
        }

        // SINF chunk (tracks count in first session)
        val sinf = ByteArray(12)
        System.arraycopy("SINF".toByteArray(StandardCharsets.US_ASCII), 0, sinf, 0, 4)
        putU32BE(sinf, 4, 4L)
        putU32BE(sinf, 8, effectiveTracks.size.toLong())
        baos.write(sinf)

        // END! chunk
        val endChunk = ByteArray(8)
        System.arraycopy("END!".toByteArray(StandardCharsets.US_ASCII), 0, endChunk, 0, 4)
        putU32BE(endChunk, 4, 0L)
        baos.write(endChunk)

        // NER5 12-byte trailer pointing to ETN2 offset (= dataByteLength)
        val ner5 = ByteArray(12)
        System.arraycopy("NER5".toByteArray(StandardCharsets.US_ASCII), 0, ner5, 0, 4)
        putU64BE(ner5, 4, dataByteLength)
        baos.write(ner5)

        return baos.toByteArray()
    }

    fun buildCdrdaoTocDescriptor(
        binFilename: String,
        tracks: List<DiscTrackDescriptor>,
        defaultIsMode2: Boolean,
        discMeta: AudioCdDiscMetadata? = null,
        trackTitles: List<String> = emptyList(),
        trackMetaList: List<AudioTrackMetadata> = emptyList(),
        copyProtectionEnabled: Boolean = false
    ): String {
        val hasAudio = tracks.any { it.isAudio }
        val hasData = tracks.any { !it.isAudio }
        val isXa = tracks.any { it.isMode2 } || defaultIsMode2
        val headerType = when {
            hasData && isXa -> "CD_ROM_XA"
            hasData -> "CD_ROM"
            hasAudio -> "CD_DA"
            else -> "CD_ROM"
        }
        return buildString {
            appendLine(headerType)
            val mcn = discMeta?.catalogMcn?.filter { it.isDigit() }.orEmpty()
            if (mcn.length == 13) {
                appendLine("CATALOG \"$mcn\"")
            }
            if (copyProtectionEnabled) {
                appendLine("// COPY_PROTECTION ON")
            }
            if (discMeta != null && (discMeta.albumTitle.isNotBlank() || discMeta.albumPerformer.isNotBlank())) {
                appendLine("CD_TEXT {")
                appendLine("  LANGUAGE_MAP {")
                appendLine("    0 : EN")
                appendLine("  }")
                appendLine("  LANGUAGE 0 {")
                if (discMeta.albumTitle.isNotBlank()) {
                    appendLine("    TITLE \"${discMeta.albumTitle.replace("\"", "'")}\"")
                }
                if (discMeta.albumPerformer.isNotBlank()) {
                    appendLine("    PERFORMER \"${discMeta.albumPerformer.replace("\"", "'")}\"")
                }
                appendLine("  }")
                appendLine("}")
            }
            appendLine()
            val effectiveTracks = tracks.ifEmpty {
                listOf(
                    DiscTrackDescriptor(
                        trackNumber = 1,
                        modeLabel = if (defaultIsMode2) "MODE2_RAW" else "MODE1_RAW",
                        sectorSize = 2352,
                        startLba = 0L,
                        frameCount = 0L,
                        isAudio = false,
                        isMode2 = defaultIsMode2
                    )
                )
            }
            var audioIdx = 0
            var byteCursor = 0L
            var prevEndLba = 0L
            effectiveTracks.forEachIndexed { idx, trk ->
                val tocMode = when {
                    trk.isAudio && trk.hasSubchannel -> "AUDIO RW_RAW"
                    trk.isAudio -> "AUDIO"
                    trk.isMode2 -> "MODE2_RAW"
                    else -> "MODE1_RAW"
                }
                appendLine("// Track %02d".format(Locale.US, trk.trackNumber))
                appendLine("TRACK $tocMode")
                if (trk.isAudio) {
                    val tMeta = trackMetaList.getOrNull(audioIdx)
                    val rawTitle = tMeta?.title?.takeIf { it.isNotBlank() }
                        ?: trackTitles.getOrNull(audioIdx)?.substringBeforeLast('.')
                        ?: ""
                    val performer = tMeta?.performer?.takeIf { it.isNotBlank() }
                        ?: discMeta?.albumPerformer.orEmpty()
                    val flags = tMeta?.flags ?: emptySet()
                    appendLine(if (CueSubcodeFlag.DCP in flags && !copyProtectionEnabled) "COPY" else "NO COPY")
                    appendLine(if (CueSubcodeFlag.PRE in flags) "PRE_EMPHASIS" else "NO PRE_EMPHASIS")
                    if (CueSubcodeFlag.FOUR_CH in flags) {
                        appendLine("FOUR_CHANNEL_AUDIO")
                    }
                    val cleanIsrc = tMeta?.isrc?.trim()?.uppercase(Locale.US).orEmpty()
                    if (cleanIsrc.length == 12) {
                        appendLine("ISRC \"$cleanIsrc\"")
                    }
                    if (rawTitle.isNotBlank() || performer.isNotBlank()) {
                        appendLine("CD_TEXT {")
                        appendLine("  LANGUAGE 0 {")
                        if (rawTitle.isNotBlank()) {
                            appendLine("    TITLE \"${rawTitle.replace("\"", "'")}\"")
                        }
                        if (performer.isNotBlank()) {
                            appendLine("    PERFORMER \"${performer.replace("\"", "'")}\"")
                        }
                        appendLine("  }")
                        appendLine("}")
                    }
                    audioIdx++
                }
                val pregapGap = (trk.startLba - prevEndLba).coerceAtLeast(0L)
                val startByteOffset = byteCursor + pregapGap * trk.sectorSize.toLong()
                val lengthFrames = trk.frameCount.coerceAtLeast(1L)
                byteCursor = startByteOffset + lengthFrames * trk.sectorSize.toLong()
                prevEndLba = trk.startLba + trk.frameCount

                val lengthMsf = formatTocMsf(lengthFrames)
                val directive = if (trk.isAudio) "AUDIOFILE" else "DATAFILE"
                if (idx == 0 && startByteOffset == 0L) {
                    appendLine("$directive \"$binFilename\" $lengthMsf")
                } else {
                    appendLine("$directive \"$binFilename\" #$startByteOffset $lengthMsf")
                }
                if (trk.pregapFrames > 0L) {
                    appendLine("START ${formatTocMsf(trk.pregapFrames)}")
                }
                appendLine()
            }
        }.trimEnd() + "\n"
    }

    fun patchTocBinFilename(tocText: String, binFilename: String): String {
        val quoteRegex = Regex("(?i)(AUDIOFILE|DATAFILE|FILE)\\s+\"[^\"]+\"")
        return tocText.lines().joinToString("\n") { line ->
            quoteRegex.replace(line) { mr ->
                "${mr.groupValues[1]} \"$binFilename\""
            }
        }.let { if (tocText.endsWith("\n")) "$it\n" else it }
    }

    fun validateTocSheet(tocText: String): List<String> {
        val issues = mutableListOf<String>()
        val trimmed = tocText.trim()
        if (trimmed.isEmpty()) {
            issues.add("Empty .TOC script")
            return issues
        }
        val lines = trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("//") && !it.startsWith("#") }
        val firstToken = lines.firstOrNull()?.uppercase(Locale.US) ?: ""
        if (firstToken !in setOf("CD_DA", "CD_ROM", "CD_ROM_XA", "CD_I")) {
            issues.add("Missing disc type header (CD_DA, CD_ROM, or CD_ROM_XA)")
        }
        val trackCount = lines.count { it.uppercase(Locale.US).startsWith("TRACK ") }
        if (trackCount == 0) {
            issues.add("No TRACK entries found in .TOC script")
        }
        val fileRefCount = lines.count {
            val u = it.uppercase(Locale.US)
            u.startsWith("AUDIOFILE ") || u.startsWith("DATAFILE ") || u.startsWith("FILE ")
        }
        if (fileRefCount == 0) {
            issues.add("Missing AUDIOFILE or DATAFILE directive")
        }
        return issues
    }

    private fun formatTocMsf(framesTotal: Long): String {
        val safe = framesTotal.coerceAtLeast(0L)
        val mins = safe / (75L * 60L)
        val secs = (safe / 75L) % 60L
        val frames = safe % 75L
        return "%02d:%02d:%02d".format(Locale.US, mins, secs, frames)
    }

    private fun getU16BE(buf: ByteArray, off: Int): Int =
        ((buf[off].toInt() and 0xFF) shl 8) or (buf[off + 1].toInt() and 0xFF)

    private fun getU32BE(buf: ByteArray, off: Int): Long =
        ((buf[off].toLong() and 0xFFL) shl 24) or
            ((buf[off + 1].toLong() and 0xFFL) shl 16) or
            ((buf[off + 2].toLong() and 0xFFL) shl 8) or
            (buf[off + 3].toLong() and 0xFFL)

    private fun getU64BE(buf: ByteArray, off: Int): Long {
        var v = 0L
        for (i in 0 until 8) {
            v = (v shl 8) or (buf[off + i].toLong() and 0xFFL)
        }
        return v
    }

    private fun getU64LE(buf: ByteArray, off: Int): Long {
        var v = 0L
        for (i in 7 downTo 0) {
            v = (v shl 8) or (buf[off + i].toLong() and 0xFFL)
        }
        return v
    }

    private fun putU32BE(buf: ByteArray, off: Int, value: Long) {
        buf[off] = ((value ushr 24) and 0xFF).toByte()
        buf[off + 1] = ((value ushr 16) and 0xFF).toByte()
        buf[off + 2] = ((value ushr 8) and 0xFF).toByte()
        buf[off + 3] = (value and 0xFF).toByte()
    }

    private fun putU64LE(buf: ByteArray, off: Int, value: Long) {
        for (i in 0 until 8) {
            buf[off + i] = ((value ushr (i * 8)) and 0xFF).toByte()
        }
    }

    private fun putU64BE(buf: ByteArray, off: Int, value: Long) {
        for (i in 0 until 8) {
            buf[off + i] = ((value ushr ((7 - i) * 8)) and 0xFF).toByte()
        }
    }
}

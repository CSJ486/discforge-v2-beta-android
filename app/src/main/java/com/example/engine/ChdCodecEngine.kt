package com.example.engine

import com.example.engine.BinaryPrimitives.SECTOR_SIZE
import com.example.engine.BinaryPrimitives.computeEdc
import com.example.engine.BinaryPrimitives.intToBcd
import com.example.engine.BinaryPrimitives.putU32LE
import com.example.model.ChdImageHeaderInfo
import com.example.model.ChdOutputMode
import com.example.model.ConverterSectorOverride
import com.example.model.DiscConversionOptions
import com.example.model.DiscTrackDescriptor
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.yield
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.Inflater

data class ChdWriteResult(
    val headerInfo: ChdImageHeaderInfo,
    val totalFrames: Long,
    val chdFileBytes: Long,
    val uncompressedBytes: Long,
    val sha1Hex: String,
    val crc32Hex: String
)

object ChdCodecEngine {

    private val CHD_MAGIC = "MComprHD".toByteArray(StandardCharsets.US_ASCII)
    private const val V3_HEADER_SIZE = 120
    private const val V4_HEADER_SIZE = 108
    private const val V5_HEADER_SIZE = 124

    private const val COMPRESSION_NONE = 0
    private const val COMPRESSION_ZLIB = 1
    private const val COMPRESSION_ZLIB_PLUS = 2

    private const val V34_MAP_ENTRY_INVALID = 0
    private const val V34_MAP_ENTRY_COMPRESSED = 1
    private const val V34_MAP_ENTRY_UNCOMPRESSED = 2
    private const val V34_MAP_ENTRY_MINI = 3
    private const val V34_MAP_ENTRY_SELF_HUNK = 4
    private const val V34_MAP_ENTRY_PARENT_HUNK = 5
    private const val V34_MAP_ENTRY_2ND_COMPRESSED = 6

    private const val META_FLAG_CHECKSUM = 0x01
    private const val FRAMES_PER_CD_HUNK = 8

    fun isChdHeader(probe: ByteArray): Boolean {
        if (probe.size < 8) return false
        for (i in 0 until 8) {
            if (probe[i] != CHD_MAGIC[i]) return false
        }
        return true
    }

    fun inspectChd(source: RandomAccessSectorSource): ChdImageHeaderInfo? {
        if (source.totalRawBytes < 108L) return null
        val hdr = ByteArray(128)
        val read = source.readRawBytesAt(0L, hdr, 0, hdr.size)
        if (read < 108 || !isChdHeader(hdr)) return null

        val headerLen = getU32BE(hdr, 8).toInt()
        val version = getU32BE(hdr, 12).toInt()

        return when {
            version == 5 && headerLen >= V5_HEADER_SIZE && read >= V5_HEADER_SIZE -> {
                val c0 = getU32BE(hdr, 16).toInt()
                val c1 = getU32BE(hdr, 20).toInt()
                val c2 = getU32BE(hdr, 24).toInt()
                val c3 = getU32BE(hdr, 28).toInt()
                val codecs = listOf(c0, c1, c2, c3).filter { it != 0 }.map(::fourCcToString)
                val codecLabel = if (codecs.isEmpty()) "Uncompressed (NONE)" else codecs.joinToString(", ")
                val logicalBytes = getU64BE(hdr, 32)
                val metaOffset = getU64BE(hdr, 48)
                val hunkBytes = getU32BE(hdr, 56).toInt().coerceAtLeast(1)
                val unitBytes = getU32BE(hdr, 60).toInt().coerceAtLeast(1)
                val rawSha1 = toHex(hdr, 64, 20)
                val sha1 = toHex(hdr, 84, 20)
                val totalHunks = ((logicalBytes + hunkBytes.toLong() - 1L) / hunkBytes.toLong()).toInt()
                val (tracks, tags) = readMetadataChain(source, metaOffset)
                val frames = tracks.sumOf { it.frameCount }.takeIf { it > 0L }
                    ?: (logicalBytes / unitBytes.toLong())
                val isReadable = codecs.isEmpty()
                ChdImageHeaderInfo(
                    version = 5,
                    compressionLabel = codecLabel,
                    isReadableCodec = isReadable,
                    logicalBytes = logicalBytes,
                    hunkBytes = hunkBytes,
                    unitBytes = unitBytes,
                    totalHunks = totalHunks,
                    totalFrames = frames,
                    rawSha1Hex = rawSha1,
                    sha1Hex = sha1,
                    tracks = tracks,
                    metadataTags = tags,
                    unsupportedCodecReason = if (isReadable) null else "CHD v5 compressed codec ($codecLabel) uses variable bitstream Huffman map; uncompressed CHD v5 and CHD v3/v4 Zlib are supported for decoding."
                )
            }
            (version == 3 || version == 4) && headerLen >= V4_HEADER_SIZE -> {
                val compression = getU32BE(hdr, 20).toInt()
                val totalHunks = getU32BE(hdr, 24).toInt()
                val logicalBytes = getU64BE(hdr, 28)
                val metaOffset = getU64BE(hdr, 36)
                val hunkBytes = if (version == 3) getU32BE(hdr, 76).toInt() else getU32BE(hdr, 44).toInt()
                val safeHunkBytes = hunkBytes.coerceAtLeast(1)
                val rawSha1 = if (version >= 4) toHex(hdr, 88, 20) else toHex(hdr, 80, 20)
                val sha1 = if (version >= 4) toHex(hdr, 48, 20) else toHex(hdr, 80, 20)
                val (tracks, tags) = readMetadataChain(source, metaOffset)
                val inferredUnit = inferUnitBytes(safeHunkBytes, tracks, tags)
                val frames = tracks.sumOf { it.frameCount }.takeIf { it > 0L }
                    ?: (logicalBytes / inferredUnit.toLong())
                val compLabel = when (compression) {
                    COMPRESSION_NONE -> "Uncompressed (NONE)"
                    COMPRESSION_ZLIB -> "Zlib (Deflate)"
                    COMPRESSION_ZLIB_PLUS -> "Zlib+ (Deflate)"
                    else -> "Codec #$compression"
                }
                val isReadable = compression == COMPRESSION_NONE ||
                    compression == COMPRESSION_ZLIB ||
                    compression == COMPRESSION_ZLIB_PLUS
                ChdImageHeaderInfo(
                    version = version,
                    compressionLabel = compLabel,
                    isReadableCodec = isReadable,
                    logicalBytes = logicalBytes,
                    hunkBytes = safeHunkBytes,
                    unitBytes = inferredUnit,
                    totalHunks = totalHunks,
                    totalFrames = frames,
                    rawSha1Hex = rawSha1,
                    sha1Hex = sha1,
                    tracks = tracks,
                    metadataTags = tags,
                    unsupportedCodecReason = if (isReadable) null else "CHD v$version codec $compLabel is not supported by built-in zlib decoder."
                )
            }
            else -> null
        }
    }

    fun openChdAsSectorSource(rawSource: RandomAccessSectorSource): ChdSectorSource {
        val info = inspectChd(rawSource)
            ?: throw IOException("Not a valid MAME CHD v3/v4/v5 image")
        if (!info.isReadableCodec) {
            throw IOException(info.unsupportedCodecReason ?: "Unsupported CHD codec: ${info.compressionLabel}")
        }
        return ChdSectorSource(rawSource, info)
    }

    suspend fun writeChd(
        source: RandomAccessSectorSource,
        inputLogicalSectorSize: Int,
        inputUserDataOffset: Int,
        inputIsMode2: Boolean,
        totalSectors: Long,
        tracks: List<DiscTrackDescriptor>,
        options: DiscConversionOptions,
        primaryOut: OutputStream,
        cacheDir: File?,
        onProgress: ((Long, Long) -> Unit)? = null
    ): ChdWriteResult {
        val safeSectors = totalSectors.coerceAtLeast(1L)
        val effectiveMode2 = when (options.sectorOverride) {
            ConverterSectorOverride.AUTO -> inputIsMode2
            ConverterSectorOverride.MODE_1 -> false
            ConverterSectorOverride.MODE_2_XA -> true
        }
        val effectiveTracks = tracks.ifEmpty {
            listOf(
                DiscTrackDescriptor(
                    trackNumber = 1,
                    modeLabel = if (effectiveMode2) "MODE2_RAW" else "MODE1_RAW",
                    sectorSize = 2352,
                    startLba = 0L,
                    frameCount = safeSectors,
                    isAudio = false,
                    isMode2 = effectiveMode2
                )
            )
        }

        // Standard MAME CD CHDs use 2448-byte units (2352 raw sector + 96 subcode bytes), 8 frames/hunk
        val unitBytes = 2448
        val hunkBytes = FRAMES_PER_CD_HUNK * unitBytes // 19584 B
        val logicalBytes = safeSectors * unitBytes.toLong()
        val totalHunks = ((logicalBytes + hunkBytes.toLong() - 1L) / hunkBytes.toLong()).toInt()
        val useV5Uncompressed = options.chdOutputMode == ChdOutputMode.V5_UNCOMPRESSED

        val metaRecords = buildChdCdMetadataEntries(effectiveTracks, safeSectors)

        val tempFile = if (cacheDir != null && cacheDir.exists()) {
            File.createTempFile("discforge_chd_", ".tmp", cacheDir)
        } else {
            File.createTempFile("discforge_chd_", ".tmp")
        }

        try {
            val rawShaDigest = MessageDigest.getInstance("SHA-1")
            val combinedShaDigest = MessageDigest.getInstance("SHA-1")
            val outCrc32 = CRC32()
            val hunkBuf = ByteArray(hunkBytes)
            val srcSectorBuf = ByteArray(maxOf(inputLogicalSectorSize, 2448))
            val frame2352Buf = ByteArray(2352)
            val user2048Buf = ByteArray(SECTOR_SIZE)
            val deflateOutBuf = ByteArray(hunkBytes + 4096)

            val v4HeaderSize = V4_HEADER_SIZE
            val mapSize = if (useV5Uncompressed) totalHunks * 4L else totalHunks * 16L
            val headerSize = if (useV5Uncompressed) V5_HEADER_SIZE else v4HeaderSize
            val metaOffsetStart = headerSize.toLong() + mapSize
            var rawSha1Bytes = ByteArray(20)
            var combinedSha1Bytes = ByteArray(20)

            RandomAccessFile(tempFile, "rw").use { raf ->
                // Write placeholder header & map
                val placeholder = ByteArray(headerSize + mapSize.toInt())
                raf.seek(0L)
                raf.write(placeholder)

                // Write metadata records right after map
                var nextMetaPos = metaOffsetStart
                metaRecords.forEachIndexed { idx, (tag, payloadBytes) ->
                    val entryHeader = ByteArray(16)
                    val tagBytes = tag.toByteArray(StandardCharsets.US_ASCII)
                    System.arraycopy(tagBytes, 0, entryHeader, 0, minOf(4, tagBytes.size))
                    entryHeader[4] = META_FLAG_CHECKSUM.toByte()
                    entryHeader[5] = ((payloadBytes.size ushr 16) and 0xFF).toByte()
                    entryHeader[6] = ((payloadBytes.size ushr 8) and 0xFF).toByte()
                    entryHeader[7] = (payloadBytes.size and 0xFF).toByte()
                    val nextPtr = if (idx + 1 < metaRecords.size) nextMetaPos + 16L + payloadBytes.size else 0L
                    putU64BE(entryHeader, 8, nextPtr)
                    raf.seek(nextMetaPos)
                    raf.write(entryHeader)
                    raf.write(payloadBytes)
                    nextMetaPos += 16L + payloadBytes.size
                }

                val dataStartPos = nextMetaPos
                raf.seek(dataStartPos)

                val v4MapBytes = if (!useV5Uncompressed) ByteArray(totalHunks * 16) else ByteArray(0)
                val v5MapBytes = if (useV5Uncompressed) ByteArray(totalHunks * 4) else ByteArray(0)
                val zlibLevel = options.chdZlibLevel.coerceIn(1, 9)
                val reusableDeflater = if (!useV5Uncompressed) Deflater(zlibLevel, true) else null
                val reusableHunkCrc = CRC32()
                var lastProgressEmitMs = 0L

                try {
                    var lbaCursor = 0L
                    var srcByteOffset = 0L
                    for (hunkIdx in 0 until totalHunks) {
                        if ((hunkIdx and 0x3F) == 0) {
                            currentCoroutineContext().ensureActive()
                            yield()
                        }
                        hunkBuf.fill(0)
                        var validBytesInHunk = 0
                        for (f in 0 until FRAMES_PER_CD_HUNK) {
                            if (lbaCursor >= safeSectors) break
                            val activeTrack = findExactTrackForLba(effectiveTracks, lbaCursor)
                            val frameSrcSize = if (activeTrack != null && activeTrack.hasSubchannel && activeTrack.sectorSize == 2448) {
                                2448
                            } else {
                                inputLogicalSectorSize
                            }
                            srcSectorBuf.fill(0)
                            val readBytes = source.readRawBytesAt(srcByteOffset, srcSectorBuf, 0, frameSrcSize)
                            srcByteOffset += frameSrcSize.toLong()

                            if (readBytes > 0) {
                                val isAlreadyRaw2352 = frameSrcSize >= 2352 && (
                                    inputUserDataOffset > 0 ||
                                        activeTrack?.isAudio == true ||
                                        activeTrack?.modeLabel?.endsWith("_RAW") == true ||
                                        hasRaw2352SyncHeader(srcSectorBuf)
                                    )
                                if (isAlreadyRaw2352) {
                                    System.arraycopy(srcSectorBuf, 0, frame2352Buf, 0, 2352)
                                    if (activeTrack?.isAudio == true) {
                                        // MAME CHD stores CD-DA audio samples in big-endian 16-bit order
                                        swap16InPlace(frame2352Buf, 0, 2352)
                                    }
                                } else {
                                    user2048Buf.fill(0)
                                    val copyLen = minOf(SECTOR_SIZE, maxOf(0, readBytes - inputUserDataOffset))
                                    if (copyLen > 0) {
                                        System.arraycopy(srcSectorBuf, inputUserDataOffset, user2048Buf, 0, copyLen)
                                    }
                                    buildRaw2352Frame(
                                        data2048 = user2048Buf,
                                        lba = lbaCursor,
                                        isMode2 = effectiveMode2 || (activeTrack?.isMode2 == true),
                                        dest = frame2352Buf
                                    )
                                }
                                val frameDestOff = f * unitBytes
                                System.arraycopy(frame2352Buf, 0, hunkBuf, frameDestOff, 2352)
                                if (frameSrcSize == 2448 && readBytes >= 2448) {
                                    System.arraycopy(srcSectorBuf, 2352, hunkBuf, frameDestOff + 2352, 96)
                                }
                            }
                            validBytesInHunk += unitBytes
                            lbaCursor++
                        }

                        rawShaDigest.update(hunkBuf, 0, validBytesInHunk)
                        combinedShaDigest.update(hunkBuf, 0, validBytesInHunk)

                        reusableHunkCrc.reset()
                        reusableHunkCrc.update(hunkBuf, 0, hunkBytes)
                        val hunkCrc = reusableHunkCrc.value
                        val currentFilePos = raf.filePointer

                        if (useV5Uncompressed) {
                            val rem = currentFilePos % hunkBytes.toLong()
                            val alignedPos = if (rem == 0L) currentFilePos else currentFilePos + (hunkBytes.toLong() - rem)
                            if (alignedPos > currentFilePos) {
                                raf.seek(alignedPos)
                            }
                            raf.write(hunkBuf)
                            val exactBlockIdx = (alignedPos / hunkBytes.toLong()).toInt()
                            putU32BE(v5MapBytes, hunkIdx * 4, exactBlockIdx.toLong())
                        } else {
                            // CHD v4: Reuse native Zlib Deflater across all hunks (fallback to UNCOMPRESSED if compressed >= hunkBytes)
                            val deflater = reusableDeflater!!
                            deflater.reset()
                            deflater.setInput(hunkBuf, 0, hunkBytes)
                            deflater.finish()
                            val compLen = deflater.deflate(deflateOutBuf)
                            val finished = deflater.finished()

                            val mapOff = hunkIdx * 16
                            if (finished && compLen in 1 until hunkBytes) {
                                raf.write(deflateOutBuf, 0, compLen)
                                putU64BE(v4MapBytes, mapOff, currentFilePos)
                                putU32BE(v4MapBytes, mapOff + 8, hunkCrc)
                                putU16BE(v4MapBytes, mapOff + 12, compLen and 0xFFFF)
                                v4MapBytes[mapOff + 14] = ((compLen ushr 16) and 0xFF).toByte()
                                v4MapBytes[mapOff + 15] = V34_MAP_ENTRY_COMPRESSED.toByte()
                            } else {
                                raf.write(hunkBuf, 0, hunkBytes)
                                putU64BE(v4MapBytes, mapOff, currentFilePos)
                                putU32BE(v4MapBytes, mapOff + 8, hunkCrc)
                                putU16BE(v4MapBytes, mapOff + 12, hunkBytes and 0xFFFF)
                                v4MapBytes[mapOff + 14] = ((hunkBytes ushr 16) and 0xFF).toByte()
                                v4MapBytes[mapOff + 15] = V34_MAP_ENTRY_UNCOMPRESSED.toByte()
                            }
                        }

                        if ((hunkIdx and 0xF) == 0 || hunkIdx == totalHunks - 1) {
                            val nowMs = System.currentTimeMillis()
                            if (hunkIdx == totalHunks - 1 || nowMs - lastProgressEmitMs >= 120L) {
                                lastProgressEmitMs = nowMs
                                onProgress?.invoke(lbaCursor.coerceAtMost(safeSectors), safeSectors)
                            }
                        }
                    }
                } finally {
                    reusableDeflater?.end()
                }

                // Append checksummed metadata to combined SHA-1 (tagged in tag+payload order)
                metaRecords.forEach { (tag, payload) ->
                    combinedShaDigest.update(tag.toByteArray(StandardCharsets.US_ASCII), 0, 4)
                    combinedShaDigest.update(payload)
                }

                rawSha1Bytes = rawShaDigest.digest()
                combinedSha1Bytes = combinedShaDigest.digest()

                val finalHeader = ByteArray(headerSize)
                System.arraycopy(CHD_MAGIC, 0, finalHeader, 0, 8)
                putU32BE(finalHeader, 8, headerSize.toLong())
                if (useV5Uncompressed) {
                    putU32BE(finalHeader, 12, 5L)
                    // compressors[0..3] = 0 (uncompressed)
                    putU64BE(finalHeader, 32, logicalBytes)
                    putU64BE(finalHeader, 40, headerSize.toLong()) // mapOffset
                    putU64BE(finalHeader, 48, if (metaRecords.isEmpty()) 0L else metaOffsetStart)
                    putU32BE(finalHeader, 56, hunkBytes.toLong())
                    putU32BE(finalHeader, 60, unitBytes.toLong())
                    System.arraycopy(rawSha1Bytes, 0, finalHeader, 64, 20)
                    System.arraycopy(combinedSha1Bytes, 0, finalHeader, 84, 20)
                } else {
                    putU32BE(finalHeader, 12, 4L)
                    putU32BE(finalHeader, 16, 0x00000002L) // writeable / standalone
                    putU32BE(finalHeader, 20, COMPRESSION_ZLIB.toLong())
                    putU32BE(finalHeader, 24, totalHunks.toLong())
                    putU64BE(finalHeader, 28, logicalBytes)
                    putU64BE(finalHeader, 36, if (metaRecords.isEmpty()) 0L else metaOffsetStart)
                    putU32BE(finalHeader, 44, hunkBytes.toLong())
                    System.arraycopy(combinedSha1Bytes, 0, finalHeader, 48, 20)
                    // parentSha1 (68..87) stays 0
                    System.arraycopy(rawSha1Bytes, 0, finalHeader, 88, 20)
                }

                raf.seek(0L)
                raf.write(finalHeader)
                raf.write(if (useV5Uncompressed) v5MapBytes else v4MapBytes)
            }

            // Stream tempFile to primaryOut using large buffer while computing whole-file CRC-32
            val totalChdBytes = tempFile.length()
            val copyBuf = ByteArray(131_072)
            val bufferedOut = if (primaryOut is BufferedOutputStream) primaryOut else BufferedOutputStream(primaryOut, 262_144)
            FileInputStream(tempFile).use { fis ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val n = fis.read(copyBuf)
                    if (n <= 0) break
                    bufferedOut.write(copyBuf, 0, n)
                    outCrc32.update(copyBuf, 0, n)
                }
            }
            bufferedOut.flush()

            val shaHex = toHex(rawSha1Bytes, 0, 20)
            val combinedHex = toHex(combinedSha1Bytes, 0, 20)
            val crcHex = "%08X".format(Locale.US, outCrc32.value)
            val info = ChdImageHeaderInfo(
                version = if (useV5Uncompressed) 5 else 4,
                compressionLabel = if (useV5Uncompressed) "Uncompressed (NONE)" else "Zlib (Deflate L${options.chdZlibLevel})",
                isReadableCodec = true,
                logicalBytes = logicalBytes,
                hunkBytes = hunkBytes,
                unitBytes = unitBytes,
                totalHunks = totalHunks,
                totalFrames = safeSectors,
                rawSha1Hex = shaHex,
                sha1Hex = combinedHex,
                tracks = effectiveTracks,
                metadataTags = metaRecords.map { it.first }
            )
            return ChdWriteResult(
                headerInfo = info,
                totalFrames = safeSectors,
                chdFileBytes = totalChdBytes,
                uncompressedBytes = safeSectors * 2352L,
                sha1Hex = shaHex,
                crc32Hex = crcHex
            )
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    private fun buildChdCdMetadataEntries(
        tracks: List<DiscTrackDescriptor>,
        totalSectors: Long
    ): List<Pair<String, ByteArray>> {
        return tracks.mapIndexed { idx, track ->
            val nextStart = tracks.getOrNull(idx + 1)?.startLba ?: totalSectors
            val baseFrames = if (track.frameCount > 0L) track.frameCount else (nextStart - track.startLba).coerceAtLeast(1L)
            val pregapGap = if (idx > 0) {
                val prevEnd = tracks[idx - 1].let { it.startLba + it.frameCount }
                (track.startLba - prevEnd).coerceAtLeast(0L)
            } else 0L
            val frames = baseFrames + pregapGap
            val typeStr = when {
                track.isAudio -> "AUDIO"
                track.isMode2 -> "MODE2_RAW"
                else -> "MODE1_RAW"
            }
            val subTypeStr = if (track.hasSubchannel) "RW_RAW" else "NONE"
            val metaText = "TRACK:${track.trackNumber} TYPE:$typeStr SUBTYPE:$subTypeStr FRAMES:$frames PREGAP:${track.pregapFrames} PGTYPE:MODE1 PGSUB:NONE POSTGAP:0\u0000"
            "CHT2" to metaText.toByteArray(StandardCharsets.US_ASCII)
        }
    }

    private fun findExactTrackForLba(tracks: List<DiscTrackDescriptor>, lba: Long): DiscTrackDescriptor? {
        for (t in tracks) {
            if (lba >= t.startLba && lba < (t.startLba + t.frameCount)) return t
        }
        return null
    }

    private fun hasRaw2352SyncHeader(buf: ByteArray): Boolean {
        if (buf.size < 16) return false
        if (buf[0] != 0x00.toByte() || buf[11] != 0x00.toByte()) return false
        for (i in 1..10) {
            if (buf[i] != 0xFF.toByte()) return false
        }
        return true
    }

    private fun findTrackForLba(tracks: List<DiscTrackDescriptor>, lba: Long): DiscTrackDescriptor? {
        var matched: DiscTrackDescriptor? = tracks.firstOrNull()
        for (t in tracks) {
            if (lba >= t.startLba) matched = t else break
        }
        return matched
    }

    private fun readMetadataChain(
        source: RandomAccessSectorSource,
        firstOffset: Long
    ): Pair<List<DiscTrackDescriptor>, List<String>> {
        val tracks = mutableListOf<DiscTrackDescriptor>()
        val tags = mutableListOf<String>()
        var offset = firstOffset
        var guard = 0
        var cumulativeLba = 0L

        while (offset > 0L && offset + 16L <= source.totalRawBytes && guard++ < 256) {
            val hdr = ByteArray(16)
            val r = source.readRawBytesAt(offset, hdr, 0, 16)
            if (r < 16) break
            val tag = String(hdr, 0, 4, StandardCharsets.US_ASCII)
            val len = ((hdr[5].toInt() and 0xFF) shl 16) or
                ((hdr[6].toInt() and 0xFF) shl 8) or
                (hdr[7].toInt() and 0xFF)
            val next = getU64BE(hdr, 8)
            tags.add(tag)

            if (len in 1..65_536 && offset + 16L + len <= source.totalRawBytes) {
                val payload = ByteArray(len)
                source.readRawBytesAt(offset + 16L, payload, 0, len)
                if (tag == "CHT2" || tag == "CHTR") {
                    val str = String(payload, StandardCharsets.UTF_8).trimEnd('\u0000', ' ')
                    val parsed = parseCht2Track(str, cumulativeLba)
                    if (parsed != null) {
                        tracks.add(parsed)
                        cumulativeLba += parsed.frameCount
                    }
                } else if (tag == "CHCD") {
                    // Legacy binary CD track table (CHCD): count tracks if present
                    // Format: numTracks(4B) + per-track structs
                    if (payload.size >= 4) {
                        val count = getU32BE(payload, 0).toInt().coerceIn(0, 99)
                        var pos = 4
                        for (t in 0 until count) {
                            if (pos + 24 > payload.size) break
                            val type = getU32BE(payload, pos).toInt()
                            val frames = getU32BE(payload, pos + 12)
                            val pregap = getU32BE(payload, pos + 16)
                            val isAudio = type == 5 || type == 6
                            val isMode2 = type == 2 || type == 3 || type == 4
                            tracks.add(
                                DiscTrackDescriptor(
                                    trackNumber = t + 1,
                                    modeLabel = if (isAudio) "AUDIO" else if (isMode2) "MODE2_RAW" else "MODE1_RAW",
                                    sectorSize = 2352,
                                    startLba = cumulativeLba,
                                    frameCount = frames,
                                    pregapFrames = pregap,
                                    isAudio = isAudio,
                                    isMode2 = isMode2
                                )
                            )
                            cumulativeLba += frames
                            pos += 24
                        }
                    }
                }
            }
            if (next <= offset) break
            offset = next
        }

        return tracks to tags.distinct()
    }

    private fun parseCht2Track(text: String, defaultStartLba: Long): DiscTrackDescriptor? {
        val tokens = text.split(Regex("\\s+")).mapNotNull { part ->
            val idx = part.indexOf(':')
            if (idx > 0) part.substring(0, idx).uppercase(Locale.US) to part.substring(idx + 1) else null
        }.toMap()
        val trackNum = tokens["TRACK"]?.toIntOrNull() ?: return null
        val type = tokens["TYPE"]?.uppercase(Locale.US) ?: "MODE1_RAW"
        val subType = tokens["SUBTYPE"]?.uppercase(Locale.US) ?: "NONE"
        val hasSub = subType == "RW_RAW" || subType == "RW"
        val frames = tokens["FRAMES"]?.toLongOrNull() ?: 0L
        val pregap = tokens["PREGAP"]?.toLongOrNull() ?: 0L
        val isAudio = type.contains("AUDIO")
        val isMode2 = type.contains("MODE2")
        val secSize = when {
            type.contains("2048") || type == "MODE1" || type == "MODE2_FORM1" -> 2048
            else -> 2352
        }
        return DiscTrackDescriptor(
            trackNumber = trackNum,
            modeLabel = type,
            sectorSize = secSize,
            startLba = defaultStartLba,
            frameCount = frames,
            pregapFrames = pregap,
            controlFlags = if (isAudio) 0x10 else 0x14,
            isAudio = isAudio,
            isMode2 = isMode2,
            hasSubchannel = hasSub
        )
    }

    private fun inferUnitBytes(
        hunkBytes: Int,
        tracks: List<DiscTrackDescriptor>,
        tags: List<String>
    ): Int {
        if (tracks.isNotEmpty() || tags.any { it == "CHT2" || it == "CHTR" || it == "CHCD" }) {
            if (hunkBytes % 2448 == 0) return 2448
        }
        return when {
            hunkBytes % 2448 == 0 -> 2448
            hunkBytes % 2352 == 0 -> 2352
            else -> SECTOR_SIZE
        }
    }

    internal fun buildRaw2352Frame(
        data2048: ByteArray,
        lba: Long,
        isMode2: Boolean,
        dest: ByteArray
    ) {
        dest.fill(0)
        dest[0] = 0x00
        for (i in 1..10) dest[i] = 0xFF.toByte()
        dest[11] = 0x00
        val totalFrames = (lba + 150L).toInt()
        dest[12] = intToBcd(totalFrames / (75 * 60))
        dest[13] = intToBcd((totalFrames / 75) % 60)
        dest[14] = intToBcd(totalFrames % 75)
        if (isMode2) {
            dest[15] = 0x02
            dest[16] = 0x00; dest[17] = 0x00; dest[18] = 0x08; dest[19] = 0x00
            dest[20] = 0x00; dest[21] = 0x00; dest[22] = 0x08; dest[23] = 0x00
            System.arraycopy(data2048, 0, dest, 24, SECTOR_SIZE)
            putU32LE(dest, 2072, computeEdc(dest, 16, 2056))
        } else {
            dest[15] = 0x01
            System.arraycopy(data2048, 0, dest, 16, SECTOR_SIZE)
            putU32LE(dest, 2064, computeEdc(dest, 0, 2064))
        }
    }

    internal fun swap16InPlace(buf: ByteArray, offset: Int, length: Int) {
        var i = offset
        val end = offset + length - 1
        while (i < end) {
            val b = buf[i]
            buf[i] = buf[i + 1]
            buf[i + 1] = b
            i += 2
        }
    }

    internal fun getU16BE(buf: ByteArray, off: Int): Int =
        ((buf[off].toInt() and 0xFF) shl 8) or (buf[off + 1].toInt() and 0xFF)

    internal fun getU32BE(buf: ByteArray, off: Int): Long =
        ((buf[off].toLong() and 0xFFL) shl 24) or
            ((buf[off + 1].toLong() and 0xFFL) shl 16) or
            ((buf[off + 2].toLong() and 0xFFL) shl 8) or
            (buf[off + 3].toLong() and 0xFFL)

    internal fun getU64BE(buf: ByteArray, off: Int): Long {
        var v = 0L
        for (i in 0 until 8) {
            v = (v shl 8) or (buf[off + i].toLong() and 0xFFL)
        }
        return v
    }

    private fun putU16BE(buf: ByteArray, off: Int, value: Int) {
        buf[off] = ((value ushr 8) and 0xFF).toByte()
        buf[off + 1] = (value and 0xFF).toByte()
    }

    private fun putU32BE(buf: ByteArray, off: Int, value: Long) {
        buf[off] = ((value ushr 24) and 0xFF).toByte()
        buf[off + 1] = ((value ushr 16) and 0xFF).toByte()
        buf[off + 2] = ((value ushr 8) and 0xFF).toByte()
        buf[off + 3] = (value and 0xFF).toByte()
    }

    private fun putU64BE(buf: ByteArray, off: Int, value: Long) {
        for (i in 0 until 8) {
            buf[off + i] = ((value ushr ((7 - i) * 8)) and 0xFF).toByte()
        }
    }

    private fun fourCcToString(v: Int): String {
        val b = byteArrayOf(
            ((v ushr 24) and 0xFF).toByte(),
            ((v ushr 16) and 0xFF).toByte(),
            ((v ushr 8) and 0xFF).toByte(),
            (v and 0xFF).toByte()
        )
        return String(b, StandardCharsets.US_ASCII)
    }

    private fun toHex(buf: ByteArray, off: Int, len: Int): String = buildString(len * 2) {
        for (i in 0 until len) {
            append("%02x".format(Locale.US, buf[off + i].toInt() and 0xFF))
        }
    }

    class ChdSectorSource(
        private val rawSource: RandomAccessSectorSource,
        val info: ChdImageHeaderInfo
    ) : RandomAccessSectorSource {

        // Exported stream exposes 2352-byte frames for 2448/2352 CD CHDs, or 2048-byte sectors for 2048 CHDs
        val exportedSectorSize: Int = if (info.unitBytes >= 2352) 2352 else SECTOR_SIZE
        val totalExportedFrames: Long = info.totalFrames.coerceAtLeast(info.logicalBytes / info.unitBytes.toLong())
        override val totalRawBytes: Long = totalExportedFrames * exportedSectorSize.toLong()
        override val logicalSectorSize: Int = SECTOR_SIZE
        override val isRaw2352: Boolean = exportedSectorSize == 2352

        private val hunkCache = object : LinkedHashMap<Int, ByteArray>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, ByteArray>?): Boolean = size > 12
        }

        private val v34MapBytes: ByteArray by lazy {
            if (info.version == 3 || info.version == 4) {
                val mapOffset = if (info.version == 3) V3_HEADER_SIZE.toLong() else V4_HEADER_SIZE.toLong()
                val mapLen = info.totalHunks * 16
                ByteArray(mapLen).also { buf ->
                    rawSource.readRawBytesAt(mapOffset, buf, 0, mapLen)
                }
            } else {
                ByteArray(0)
            }
        }

        private val v5MapBytes: ByteArray by lazy {
            if (info.version == 5) {
                val hdr = ByteArray(V5_HEADER_SIZE)
                rawSource.readRawBytesAt(0L, hdr, 0, V5_HEADER_SIZE)
                val mapOff = getU64BE(hdr, 40)
                val mapLen = info.totalHunks * 4
                ByteArray(mapLen).also { buf ->
                    rawSource.readRawBytesAt(mapOff, buf, 0, mapLen)
                }
            } else {
                ByteArray(0)
            }
        }

        @Synchronized
        private fun readHunk(hunkIdx: Int, depth: Int = 0): ByteArray {
            if (depth > 8) throw IOException("Cyclic CHD self-hunk reference at #$hunkIdx")
            hunkCache[hunkIdx]?.let { return it }
            val out = ByteArray(info.hunkBytes)

            if (info.version == 5) {
                val blockIdx = getU32BE(v5MapBytes, hunkIdx * 4)
                if (blockIdx > 0L) {
                    val fileOffset = blockIdx * info.hunkBytes.toLong()
                    rawSource.readRawBytesAt(fileOffset, out, 0, info.hunkBytes)
                }
            } else {
                val mapOff = hunkIdx * 16
                if (mapOff + 16 <= v34MapBytes.size) {
                    val offsetVal = getU64BE(v34MapBytes, mapOff)
                    val lenLo = getU16BE(v34MapBytes, mapOff + 12)
                    val lenHi = v34MapBytes[mapOff + 14].toInt() and 0xFF
                    val compLen = lenLo or (lenHi shl 16)
                    val type = v34MapBytes[mapOff + 15].toInt() and 0x0F

                    when (type) {
                        V34_MAP_ENTRY_INVALID -> {
                            // Zero-filled hunk
                        }
                        V34_MAP_ENTRY_UNCOMPRESSED -> {
                            rawSource.readRawBytesAt(offsetVal, out, 0, minOf(compLen.takeIf { it > 0 } ?: info.hunkBytes, info.hunkBytes))
                        }
                        V34_MAP_ENTRY_COMPRESSED -> {
                            val compBuf = ByteArray(compLen)
                            val read = rawSource.readRawBytesAt(offsetVal, compBuf, 0, compLen)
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
                        V34_MAP_ENTRY_MINI -> {
                            for (i in 0 until info.hunkBytes step 8) {
                                val rem = minOf(8, info.hunkBytes - i)
                                System.arraycopy(v34MapBytes, mapOff, out, i, rem)
                            }
                        }
                        V34_MAP_ENTRY_SELF_HUNK -> {
                            val targetIdx = offsetVal.toInt().coerceIn(0, info.totalHunks - 1)
                            System.arraycopy(readHunk(targetIdx, depth + 1), 0, out, 0, info.hunkBytes)
                        }
                        else -> {
                            throw IOException("Unsupported CHD v${info.version} map entry type: $type")
                        }
                    }
                }
            }

            // Convert CHD CD-DA audio frames back from big-endian PCM to standard little-endian
            if (info.unitBytes >= 2352 && info.tracks.any { it.isAudio }) {
                val framesPerHunk = info.hunkBytes / info.unitBytes
                val baseFrame = hunkIdx.toLong() * framesPerHunk.toLong()
                for (f in 0 until framesPerHunk) {
                    val lba = baseFrame + f.toLong()
                    val track = findTrackForLba(info.tracks, lba)
                    if (track?.isAudio == true) {
                        swap16InPlace(out, f * info.unitBytes, 2352)
                    }
                }
            }

            hunkCache[hunkIdx] = out
            return out
        }

        @Synchronized
        override fun readRawBytesAt(fileOffset: Long, dest: ByteArray, destOff: Int, length: Int): Int {
            if (fileOffset < 0L || fileOffset >= totalRawBytes) return -1
            var remaining = minOf(length.toLong(), totalRawBytes - fileOffset).toInt()
            var curPos = fileOffset
            var outOff = destOff
            var totalRead = 0
            val framesPerHunk = (info.hunkBytes / info.unitBytes).coerceAtLeast(1)

            while (remaining > 0) {
                val frameIdx = curPos / exportedSectorSize.toLong()
                val inFrameOff = (curPos % exportedSectorSize.toLong()).toInt()
                val hunkIdx = (frameIdx / framesPerHunk.toLong()).toInt()
                val frameInHunk = (frameIdx % framesPerHunk.toLong()).toInt()
                val hunk = readHunk(hunkIdx)
                val hunkByteOffset = frameInHunk * info.unitBytes + inFrameOff
                val copyLen = minOf(remaining, exportedSectorSize - inFrameOff, hunk.size - hunkByteOffset)
                if (copyLen <= 0) break
                System.arraycopy(hunk, hunkByteOffset, dest, outOff, copyLen)
                curPos += copyLen
                outOff += copyLen
                remaining -= copyLen
                totalRead += copyLen
            }
            return if (totalRead == 0) -1 else totalRead
        }

        override fun readSector(lba: Long): ByteArray {
            val out = ByteArray(SECTOR_SIZE)
            if (exportedSectorSize == 2048) {
                readRawBytesAt(lba * SECTOR_SIZE.toLong(), out, 0, SECTOR_SIZE)
            } else {
                val raw = ByteArray(2352)
                readRawBytesAt(lba * 2352L, raw, 0, 2352)
                val isMode2 = raw[0] == 0x00.toByte() && raw[11] == 0x00.toByte() && raw[15] == 0x02.toByte()
                val off = if (raw[0] == 0x00.toByte() && raw[11] == 0x00.toByte()) {
                    if (isMode2) 24 else 16
                } else 0
                System.arraycopy(raw, off, out, 0, SECTOR_SIZE)
            }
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
            hunkCache.clear()
        }
    }
}

package com.example.engine

import com.example.model.AudioRipFormat
import com.example.model.InspectedAudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object AudioRipperEncoder {

    private const val CD_SECTOR_SIZE = 2352
    private const val SAMPLE_RATE = 44100
    private const val CHANNELS = 2

    private class ReusableByteArrayOutputStream(initialCapacity: Int) : ByteArrayOutputStream(initialCapacity) {
        fun backingBuffer(): ByteArray = buf
        fun currentLength(): Int = count
        fun writeDirectTo(target: OutputStream) {
            target.write(buf, 0, count)
        }
    }

    private val FLAC_CRC8_TABLE = IntArray(256).apply {
        for (i in 0 until 256) {
            var crc = i
            for (bit in 0 until 8) {
                crc = if ((crc and 0x80) != 0) ((crc shl 1) xor 0x07) and 0xFF else (crc shl 1) and 0xFF
            }
            this[i] = crc
        }
    }

    private val FLAC_CRC16_TABLE = IntArray(256).apply {
        for (i in 0 until 256) {
            var crc = i shl 8
            for (bit in 0 until 8) {
                crc = if ((crc and 0x8000) != 0) ((crc shl 1) xor 0x8005) and 0xFFFF else (crc shl 1) and 0xFFFF
            }
            this[i] = crc
        }
    }

    fun estimateRippedWavSizeBytes(track: InspectedAudioTrack): Long =
        44L + track.sectorCount.coerceAtLeast(0L) * CD_SECTOR_SIZE.toLong()

    fun buildM3uPlaylist(
        tracks: List<InspectedAudioTrack>,
        albumTitle: String,
        exportedFilenames: List<String>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("#EXTM3U")
        if (albumTitle.isNotBlank()) {
            sb.appendLine("#PLAYLIST:$albumTitle")
        }
        tracks.forEachIndexed { index, track ->
            val fname = exportedFilenames.getOrNull(index) ?: return@forEachIndexed
            val durationSec = (track.sectorCount / 75L).coerceAtLeast(0L)
            val artistPart = track.performer.trim()
            val titlePart = track.title.ifBlank { "Track %02d".format(track.trackNumber) }
            val display = if (artistPart.isNotBlank()) "$artistPart - $titlePart" else titlePart
            sb.appendLine("#EXTINF:$durationSec,$display")
            sb.appendLine(fname)
        }
        return sb.toString()
    }

    suspend fun ripTrackToStream(
        sectorSource: RandomAccessSectorSource,
        track: InspectedAudioTrack,
        format: AudioRipFormat,
        albumTitle: String,
        output: OutputStream,
        onProgress: ((Long, Long) -> Unit)? = null
    ) = withContext(Dispatchers.IO) {
        val totalSectors = track.sectorCount.coerceAtLeast(0L)
        val totalPcmBytes = totalSectors * CD_SECTOR_SIZE.toLong()
        if (totalSectors <= 0L) {
            throw IllegalArgumentException("Track ${track.trackNumber} has 0 sectors to rip.")
        }

        val buffered = if (output is BufferedOutputStream || output is ZipOutputStream) {
            output
        } else {
            BufferedOutputStream(output, 131_072)
        }
        when (format) {
            AudioRipFormat.WAV -> ripAsWav(sectorSource, track, totalPcmBytes, buffered, onProgress)
            AudioRipFormat.FLAC -> ripAsFlac(sectorSource, track, totalPcmBytes, albumTitle, buffered, onProgress)
        }
        buffered.flush()
    }

    suspend fun ripTracksToZipStream(
        sectorSource: RandomAccessSectorSource,
        tracks: List<InspectedAudioTrack>,
        format: AudioRipFormat,
        albumTitle: String,
        includeM3uPlaylist: Boolean,
        output: OutputStream,
        onProgress: ((trackIndex: Int, totalTracks: Int, trackTitle: String, doneBytes: Long, totalBytes: Long) -> Unit)? = null
    ): List<String> = ripTracksToZipStream(
        tracks = tracks,
        format = format,
        albumTitle = albumTitle,
        includeM3uPlaylist = includeM3uPlaylist,
        output = output,
        trackSourceProvider = { sectorSource },
        onProgress = onProgress
    )

    suspend fun ripTracksToZipStream(
        tracks: List<InspectedAudioTrack>,
        format: AudioRipFormat,
        albumTitle: String,
        includeM3uPlaylist: Boolean,
        output: OutputStream,
        trackSourceProvider: (InspectedAudioTrack) -> RandomAccessSectorSource,
        onProgress: ((trackIndex: Int, totalTracks: Int, trackTitle: String, doneBytes: Long, totalBytes: Long) -> Unit)? = null
    ): List<String> = withContext(Dispatchers.IO) {
        require(tracks.isNotEmpty()) { "No audio tracks selected to rip." }
        val totalAllPcmBytes = tracks.sumOf { (it.sectorCount.coerceAtLeast(1L) * CD_SECTOR_SIZE.toLong()) }.coerceAtLeast(1L)
        val bufferedOut = if (output is BufferedOutputStream) output else BufferedOutputStream(output, 262_144)
        val zipOut = ZipOutputStream(bufferedOut)
        // Use fast compression for PCM WAV and minimal deflation for already-compressed FLAC
        zipOut.setLevel(if (format == AudioRipFormat.WAV) 3 else 1)

        val usedNamesLower = HashSet<String>()
        val exportedNames = ArrayList<String>(tracks.size)
        var completedPcmBytes = 0L

        zipOut.use { zos ->
            tracks.forEachIndexed { idx, track ->
                currentCoroutineContext().ensureActive()
                val rawTitle = track.title.replace(Regex("[/\\\\:*?\"<>|]"), "_").trim().ifBlank {
                    "Track_%02d".format(track.trackNumber)
                }
                val baseName = "%02d - %s.%s".format(track.trackNumber, rawTitle, format.extension)
                val uniqueName = makeUniqueZipEntryName(usedNamesLower, baseName)
                usedNamesLower.add(uniqueName.lowercase())
                exportedNames.add(uniqueName)

                val trackSource = trackSourceProvider(track)
                val trackPcmBytes = (track.sectorCount.coerceAtLeast(1L) * CD_SECTOR_SIZE.toLong())
                zos.putNextEntry(ZipEntry(uniqueName))
                ripTrackToStream(
                    sectorSource = trackSource,
                    track = track,
                    format = format,
                    albumTitle = albumTitle,
                    output = zos,
                    onProgress = { doneInTrack, trackTotal ->
                        val overallDone = (completedPcmBytes + minOf(doneInTrack, trackTotal))
                            .coerceIn(0L, totalAllPcmBytes)
                        onProgress?.invoke(idx, tracks.size, track.title, overallDone, totalAllPcmBytes)
                    }
                )
                zos.closeEntry()
                completedPcmBytes += trackPcmBytes
                onProgress?.invoke(idx + 1, tracks.size, track.title, completedPcmBytes.coerceAtMost(totalAllPcmBytes), totalAllPcmBytes)
            }

            if (includeM3uPlaylist && exportedNames.isNotEmpty()) {
                val m3uStem = albumTitle
                    .replace(Regex("[/\\\\:*?\"<>|]"), "_")
                    .trim()
                    .ifBlank { "audio_cd_playlist" }
                val m3uName = makeUniqueZipEntryName(usedNamesLower, "$m3uStem.m3u")
                val m3uBytes = buildM3uPlaylist(tracks, albumTitle, exportedNames)
                    .toByteArray(StandardCharsets.UTF_8)
                zos.putNextEntry(ZipEntry(m3uName))
                zos.write(m3uBytes)
                zos.closeEntry()
            }
            zos.finish()
        }
        exportedNames
    }

    private fun makeUniqueZipEntryName(existingLower: Set<String>, desired: String): String {
        if (desired.lowercase() !in existingLower) return desired
        val hasExt = desired.contains('.') && !desired.startsWith('.')
        val stem = if (hasExt) desired.substringBeforeLast('.') else desired
        val ext = if (hasExt) "." + desired.substringAfterLast('.') else ""
        var counter = 1
        while (true) {
            val candidate = "$stem ($counter)$ext"
            if (candidate.lowercase() !in existingLower) return candidate
            counter++
        }
    }

    private fun resolveTrackStride(track: InspectedAudioTrack): Int =
        track.sectorByteSize.takeIf { it >= CD_SECTOR_SIZE } ?: CD_SECTOR_SIZE

    private fun resolveTrackStartByteOffset(track: InspectedAudioTrack, stride: Int): Long =
        if (track.startByteOffsetInFile > 0L || track.startSector == 0L) {
            track.startByteOffsetInFile
        } else {
            track.startSector * stride.toLong()
        }

    private fun readTrackPcmAt(
        sectorSource: RandomAccessSectorSource,
        trackStartByteOffset: Long,
        trackStride: Int,
        pcmByteOffset: Long,
        dest: ByteArray,
        length: Int
    ): Int {
        if (trackStride == CD_SECTOR_SIZE) {
            return sectorSource.readRawBytesAt(trackStartByteOffset + pcmByteOffset, dest, 0, length)
        }
        var remaining = length
        var curPcmOff = pcmByteOffset
        var outOff = 0
        var totalRead = 0
        while (remaining > 0) {
            val secIdx = curPcmOff / CD_SECTOR_SIZE.toLong()
            val inSecOff = (curPcmOff % CD_SECTOR_SIZE.toLong()).toInt()
            val toRead = minOf(remaining, CD_SECTOR_SIZE - inSecOff)
            val filePos = trackStartByteOffset + secIdx * trackStride.toLong() + inSecOff.toLong()
            val n = sectorSource.readRawBytesAt(filePos, dest, outOff, toRead)
            if (n <= 0) break
            curPcmOff += n
            outOff += n
            remaining -= n
            totalRead += n
            if (n < toRead) break
        }
        return if (totalRead == 0) -1 else totalRead
    }

    private suspend fun ripAsWav(
        sectorSource: RandomAccessSectorSource,
        track: InspectedAudioTrack,
        totalPcmBytes: Long,
        output: OutputStream,
        onProgress: ((Long, Long) -> Unit)?
    ) {
        output.write(AudioCdEngine.buildWavHeader44(totalPcmBytes))
        val stride = resolveTrackStride(track)
        val startBytePos = resolveTrackStartByteOffset(track, stride)
        val chunkBytes = 64 * CD_SECTOR_SIZE
        val buf = ByteArray(chunkBytes)
        var donePcm = 0L
        var lastEmitMs = 0L
        while (donePcm < totalPcmBytes) {
            currentCoroutineContext().ensureActive()
            val wantBytes = minOf(chunkBytes.toLong(), totalPcmBytes - donePcm).toInt()
            val read = readTrackPcmAt(sectorSource, startBytePos, stride, donePcm, buf, wantBytes)
            if (read <= 0) break
            output.write(buf, 0, read)
            donePcm += read
            val nowMs = System.currentTimeMillis()
            if (donePcm >= totalPcmBytes || nowMs - lastEmitMs >= 100L) {
                lastEmitMs = nowMs
                onProgress?.invoke(donePcm, totalPcmBytes)
                yield()
            }
        }
    }

    private suspend fun ripAsFlac(
        sectorSource: RandomAccessSectorSource,
        track: InspectedAudioTrack,
        totalPcmBytes: Long,
        albumTitle: String,
        output: OutputStream,
        onProgress: ((Long, Long) -> Unit)?
    ) {
        val totalSamples = totalPcmBytes / 4L
        val stride = resolveTrackStride(track)
        val startBytePos = resolveTrackStartByteOffset(track, stride)

        // Pass 1: Compute exact RFC 9639 STREAMINFO MD5 of unencoded signed 16-bit LE PCM (0..25% progress)
        val md5 = MessageDigest.getInstance("MD5")
        val scanBuf = ByteArray(128 * 1024)
        var scanned = 0L
        var lastEmitMs = 0L
        while (scanned < totalPcmBytes) {
            currentCoroutineContext().ensureActive()
            val toRead = minOf(scanBuf.size.toLong(), totalPcmBytes - scanned).toInt()
            val n = readTrackPcmAt(sectorSource, startBytePos, stride, scanned, scanBuf, toRead)
            if (n <= 0) break
            md5.update(scanBuf, 0, n)
            scanned += n
            val nowMs = System.currentTimeMillis()
            if (scanned >= totalPcmBytes || nowMs - lastEmitMs >= 100L) {
                lastEmitMs = nowMs
                onProgress?.invoke((scanned / 4L).coerceAtMost(totalPcmBytes / 4L), totalPcmBytes)
                yield()
            }
        }
        val md5Digest = md5.digest()

        // "fLaC" stream marker
        output.write(byteArrayOf('f'.code.toByte(), 'L'.code.toByte(), 'a'.code.toByte(), 'C'.code.toByte()))

        // Metadata Block 0: STREAMINFO (34 bytes, isLast = 0 because VORBIS_COMMENT follows)
        val streamInfo = ByteArray(38)
        streamInfo[0] = 0x00 // not last, type 0 (STREAMINFO)
        streamInfo[1] = 0x00; streamInfo[2] = 0x00; streamInfo[3] = 34
        val blockSize = 4096
        streamInfo[4] = (blockSize ushr 8).toByte(); streamInfo[5] = (blockSize and 0xFF).toByte()
        streamInfo[6] = (blockSize ushr 8).toByte(); streamInfo[7] = (blockSize and 0xFF).toByte()
        // 20-bit sampleRate (44100), 3-bit channels-1 (1), 5-bit bps-1 (15), 36-bit totalSamples
        val meta64 = ((SAMPLE_RATE.toLong() and 0xFFFFFL) shl 44) or
            (((CHANNELS - 1).toLong() and 0x7L) shl 41) or
            ((15L and 0x1FL) shl 36) or
            (totalSamples and 0xFFFFFFFFFL)
        for (i in 0 until 8) {
            streamInfo[14 + i] = ((meta64 ushr ((7 - i) * 8)) and 0xFFL).toByte()
        }
        System.arraycopy(md5Digest, 0, streamInfo, 22, 16)
        output.write(streamInfo)

        // Metadata Block 1: VORBIS_COMMENT (isLast = 1, type = 4)
        val vorbisPayload = buildFlacVorbisComment(track, albumTitle)
        val vLen = vorbisPayload.size
        output.write(
            byteArrayOf(
                0x84.toByte(), // last=1, type=4
                ((vLen ushr 16) and 0xFF).toByte(),
                ((vLen ushr 8) and 0xFF).toByte(),
                (vLen and 0xFF).toByte()
            )
        )
        output.write(vorbisPayload)

        // Pass 2: Encode 4096-sample stereo FLAC frames reusing a single pre-sized buffer
        val frameBufferBytes = ByteArray(blockSize * 4)
        val singleReadBuf = ByteArray(blockSize * 4)
        val reusableFrameOut = ReusableByteArrayOutputStream(blockSize * 4 + 64)
        var offsetBytes = 0L
        var frameIdx = 0L

        while (offsetBytes < totalPcmBytes) {
            currentCoroutineContext().ensureActive()
            val wantBytes = minOf(frameBufferBytes.size.toLong(), totalPcmBytes - offsetBytes).toInt()
            var got = 0
            while (got < wantBytes) {
                val n = readTrackPcmAt(sectorSource, startBytePos, stride, offsetBytes + got, singleReadBuf, wantBytes - got)
                if (n <= 0) break
                System.arraycopy(singleReadBuf, 0, frameBufferBytes, got, n)
                got += n
            }
            if (got < 4) break
            val samplesInBlock = got / 4
            encodeFlacFrameInto(frameBufferBytes, samplesInBlock, frameIdx, reusableFrameOut)
            reusableFrameOut.writeDirectTo(output)
            offsetBytes += got
            frameIdx++
            val nowMs = System.currentTimeMillis()
            if (offsetBytes >= totalPcmBytes || nowMs - lastEmitMs >= 100L) {
                lastEmitMs = nowMs
                val phase2Done = (totalPcmBytes / 4L) + ((offsetBytes * 3L) / 4L)
                onProgress?.invoke(phase2Done.coerceIn(0L, totalPcmBytes), totalPcmBytes)
                yield()
            }
        }
    }

    private fun buildFlacVorbisComment(track: InspectedAudioTrack, albumTitle: String): ByteArray {
        val baos = ByteArrayOutputStream()
        fun writeU32LE(v: Int) {
            baos.write(v and 0xFF)
            baos.write((v ushr 8) and 0xFF)
            baos.write((v ushr 16) and 0xFF)
            baos.write((v ushr 24) and 0xFF)
        }
        val vendor = "DiscForge Audio CD Ripper".toByteArray(StandardCharsets.UTF_8)
        writeU32LE(vendor.size)
        baos.write(vendor)

        val comments = mutableListOf<String>()
        if (track.title.isNotBlank()) comments.add("TITLE=${track.title}")
        if (track.performer.isNotBlank()) comments.add("ARTIST=${track.performer}")
        if (albumTitle.isNotBlank()) comments.add("ALBUM=$albumTitle")
        comments.add("TRACKNUMBER=%02d".format(track.trackNumber))
        if (track.isrc.isNotBlank()) comments.add("ISRC=${track.isrc}")

        writeU32LE(comments.size)
        for (c in comments) {
            val cb = c.toByteArray(StandardCharsets.UTF_8)
            writeU32LE(cb.size)
            baos.write(cb)
        }
        return baos.toByteArray()
    }

    private fun encodeFlacFrameInto(
        pcmLe: ByteArray,
        sampleCount: Int,
        frameIdx: Long,
        out: ReusableByteArrayOutputStream
    ) {
        out.reset()
        // Frame sync 0xFFF8 (fixed blocksize)
        out.write(0xFF)
        out.write(0xF8)

        val blockCode = when (sampleCount) {
            4096 -> 0xC
            2048 -> 0xB
            1024 -> 0xA
            512 -> 0x9
            256 -> 0x8
            else -> 0x7 // 16-bit (sampleCount - 1) follows
        }
        // sampleRate code 9 = 44.1 kHz
        out.write((blockCode shl 4) or 0x09)
        // channel assignment 1 = Left/Right stereo, sample size 4 = 16-bit, reserved 0
        out.write((1 shl 4) or (4 shl 1))
        writeFlacUtf8Number(out, frameIdx)
        if (blockCode == 0x7) {
            val v = sampleCount - 1
            out.write((v ushr 8) and 0xFF)
            out.write(v and 0xFF)
        }
        val crc8 = flacCrc8(out.backingBuffer(), 0, out.currentLength())
        out.write(crc8)

        // Encode Channel 0 (Left) & Channel 1 (Right)
        for (ch in 0 until 2) {
            val firstLo = pcmLe[ch * 2].toInt() and 0xFF
            val firstHi = pcmLe[ch * 2 + 1].toInt() and 0xFF
            var allConstant = true
            for (s in 1 until sampleCount) {
                val base = s * 4 + ch * 2
                if ((pcmLe[base].toInt() and 0xFF) != firstLo || (pcmLe[base + 1].toInt() and 0xFF) != firstHi) {
                    allConstant = false
                    break
                }
            }
            if (allConstant) {
                out.write(0x00) // SUBFRAME_CONSTANT
                out.write(firstHi)
                out.write(firstLo)
            } else {
                out.write(0x02) // SUBFRAME_VERBATIM
                for (s in 0 until sampleCount) {
                    val base = s * 4 + ch * 2
                    out.write(pcmLe[base + 1].toInt() and 0xFF) // Big-endian high byte
                    out.write(pcmLe[base].toInt() and 0xFF)     // Big-endian low byte
                }
            }
        }

        val crc16 = flacCrc16(out.backingBuffer(), 0, out.currentLength())
        out.write((crc16 ushr 8) and 0xFF)
        out.write(crc16 and 0xFF)
    }

    private fun writeFlacUtf8Number(out: ByteArrayOutputStream, value: Long) {
        when {
            value < 0x80L -> out.write(value.toInt())
            value < 0x800L -> {
                out.write((0xC0 or (value ushr 6).toInt()))
                out.write((0x80 or (value and 0x3FL).toInt()))
            }
            value < 0x10000L -> {
                out.write((0xE0 or (value ushr 12).toInt()))
                out.write((0x80 or ((value ushr 6) and 0x3FL).toInt()))
                out.write((0x80 or (value and 0x3FL).toInt()))
            }
            value < 0x200000L -> {
                out.write((0xF0 or (value ushr 18).toInt()))
                out.write((0x80 or ((value ushr 12) and 0x3FL).toInt()))
                out.write((0x80 or ((value ushr 6) and 0x3FL).toInt()))
                out.write((0x80 or (value and 0x3FL).toInt()))
            }
            else -> {
                out.write((0xF8 or (value ushr 24).toInt()))
                out.write((0x80 or ((value ushr 18) and 0x3FL).toInt()))
                out.write((0x80 or ((value ushr 12) and 0x3FL).toInt()))
                out.write((0x80 or ((value ushr 6) and 0x3FL).toInt()))
                out.write((0x80 or (value and 0x3FL).toInt()))
            }
        }
    }

    private fun flacCrc8(buf: ByteArray, off: Int, len: Int): Int {
        var crc = 0
        for (i in 0 until len) {
            crc = FLAC_CRC8_TABLE[(crc xor (buf[off + i].toInt() and 0xFF)) and 0xFF]
        }
        return crc and 0xFF
    }

    private fun flacCrc16(buf: ByteArray, off: Int, len: Int): Int {
        var crc = 0
        for (i in 0 until len) {
            crc = ((crc shl 8) xor FLAC_CRC16_TABLE[((crc ushr 8) xor (buf[off + i].toInt() and 0xFF)) and 0xFF]) and 0xFFFF
        }
        return crc and 0xFFFF
    }
}

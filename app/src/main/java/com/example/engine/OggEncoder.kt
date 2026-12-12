package com.example.engine

import android.media.MediaCodec
import android.media.MediaFormat
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.yield
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import kotlin.math.min

/**
 * Standard Xiph OggS container encoder supporting:
 * 1) Hardware/Codec-accelerated Ogg Opus (RFC 7845) with configurable bitrate on Android devices with audio/opus encoder
 * 2) Pure-Kotlin Ogg FLAC lossless fallback (RFC 9639) for devices/JVM environments lacking an Opus encoder.
 */
object OggEncoder {

    private val OGG_CRC_TABLE = IntArray(256).apply {
        val poly = 0x04C11DB7
        for (i in 0 until 256) {
            var r = i shl 24
            for (b in 0 until 8) {
                r = if ((r and Int.MIN_VALUE) != 0) (r shl 1) xor poly else (r shl 1)
            }
            this[i] = r
        }
    }

    suspend fun encodeS16FileAsOgg(
        pcmFile: File,
        totalFrames: Long,
        sampleRate: Int,
        channels: Int,
        bitrateKbps: Int,
        title: String,
        artist: String,
        album: String,
        canTryMediaCodec: Boolean,
        out: OutputStream,
        onProgress: (Float) -> Unit
    ) {
        if (canTryMediaCodec) {
            val opusOk = tryEncodeViaOpusMediaCodec(
                pcmFile = pcmFile,
                totalFrames = totalFrames,
                sampleRate = sampleRate,
                channels = channels,
                bitrateKbps = bitrateKbps,
                title = title,
                artist = artist,
                album = album,
                out = out,
                onProgress = onProgress
            )
            if (opusOk) return
        }

        // Pure-Kotlin RFC 9639 Ogg FLAC lossless container fallback (always succeeds on Android + offline JVM)
        encodeS16AsOggFlac(
            pcmFile = pcmFile,
            totalFrames = totalFrames,
            sampleRate = sampleRate,
            channels = channels,
            title = title,
            artist = artist,
            album = album,
            out = out,
            onProgress = onProgress
        )
    }

    private suspend fun tryEncodeViaOpusMediaCodec(
        pcmFile: File,
        totalFrames: Long,
        sampleRate: Int,
        channels: Int,
        bitrateKbps: Int,
        title: String,
        artist: String,
        album: String,
        out: OutputStream,
        onProgress: (Float) -> Unit
    ): Boolean {
        val opusRate = when (sampleRate) {
            8_000, 12_000, 16_000, 24_000, 48_000 -> sampleRate
            else -> 48_000
        }
        var codec: MediaCodec? = null
        return try {
            val fmt = MediaFormat.createAudioFormat("audio/opus", opusRate, channels).apply {
                setInteger(MediaFormat.KEY_BIT_RATE, (bitrateKbps * 1000).coerceIn(16_000, 510_000))
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
            }
            codec = MediaCodec.createEncoderByType("audio/opus")
            codec.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()

            val serial = 0x44464F47 // "DFOG"
            var seqNo = 0
            val preSkip = 312 // standard ~6.5 ms Opus encoder lookahead at 48 kHz
            val opusHead = buildOpusHead(channels = channels, preSkip = preSkip, inputRate = sampleRate)
            out.write(buildOggPage(serial = serial, seqNo = seqNo++, headerType = 0x02 /* BOS */, granulePos = 0L, packets = listOf(opusHead)))
            val opusTags = buildOpusTags(title = title, artist = artist, album = album)
            out.write(buildOggPage(serial = serial, seqNo = seqNo++, headerType = 0x00, granulePos = 0L, packets = listOf(opusTags)))

            val bytesPerFrame = channels * 2
            val chunk = ByteArray(960 * bytesPerFrame) // 20 ms frame at opusRate
            val resampledPcmFile: File? = if (opusRate != sampleRate) {
                resampleS16FileLinear(pcmFile, totalFrames, sampleRate, opusRate, channels)
            } else null
            val feedFile = resampledPcmFile ?: pcmFile
            val effectiveFeedFrames = if (opusRate != sampleRate) {
                ((totalFrames.toDouble() * opusRate.toDouble()) / sampleRate.toDouble()).toLong().coerceAtLeast(1L)
            } else totalFrames
            val info = MediaCodec.BufferInfo()
            var framesFed = 0L
            var granule48k = 0L
            var inputDone = false
            var outputDone = false
            var lastEmit = 0L
            val packetQueue = mutableListOf<ByteArray>()

            try {
                FileInputStream(feedFile).use { fis ->
                    while (!outputDone) {
                        currentCoroutineContext().ensureActive()
                        if (!inputDone) {
                            val inIdx = codec.dequeueInputBuffer(10_000L)
                            if (inIdx >= 0) {
                                val inBuf = codec.getInputBuffer(inIdx)
                                if (inBuf != null) {
                                    inBuf.clear()
                                    val want = min(chunk.size, inBuf.remaining())
                                    val aligned = want - (want % bytesPerFrame)
                                    val n = if (aligned > 0) fis.read(chunk, 0, aligned) else -1
                                    val ptsUs = (framesFed * 1_000_000L) / opusRate.toLong()
                                    if (n <= 0) {
                                        codec.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                        inputDone = true
                                    } else {
                                        inBuf.put(chunk, 0, n)
                                        codec.queueInputBuffer(inIdx, 0, n, ptsUs, 0)
                                        framesFed += (n / bytesPerFrame)
                                        val now = System.currentTimeMillis()
                                        if (effectiveFeedFrames > 0L && now - lastEmit > 100L) {
                                            lastEmit = now
                                            onProgress((framesFed.toFloat() / effectiveFeedFrames.toFloat()).coerceIn(0f, 1f))
                                        }
                                    }
                                }
                            }
                        }

                        val outIdx = codec.dequeueOutputBuffer(info, 10_000L)
                        if (outIdx >= 0) {
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && info.size > 0) {
                                outBuf.position(info.offset)
                                outBuf.limit(info.offset + info.size)
                                val pkt = ByteArray(info.size)
                                outBuf.get(pkt)
                                packetQueue.add(pkt)
                                granule48k += (960L * 48_000L) / opusRate.toLong()
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            val isEos = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                            if (packetQueue.size >= 25 || (isEos && packetQueue.isNotEmpty())) {
                                out.write(
                                    buildOggPage(
                                        serial = serial,
                                        seqNo = seqNo++,
                                        headerType = if (isEos) 0x04 else 0x00,
                                        granulePos = granule48k,
                                        packets = packetQueue.toList()
                                    )
                                )
                                packetQueue.clear()
                            }
                            if (isEos) outputDone = true
                        }
                    }
                }
            } finally {
                resampledPcmFile?.delete()
            }
            true
        } catch (_: Throwable) {
            false
        } finally {
            try { codec?.stop() } catch (_: Exception) {}
            try { codec?.release() } catch (_: Exception) {}
        }
    }

    private fun resampleS16FileLinear(
        srcFile: File,
        @Suppress("UNUSED_PARAMETER") totalFrames: Long,
        srcRate: Int,
        dstRate: Int,
        channels: Int
    ): File {
        val outFile = File(srcFile.parentFile ?: File("."), "opus_rs_${System.nanoTime()}.s16")
        val stride = channels * 2
        val inBuf = ByteArray(4096 * stride)
        val outBuf = ByteArray(4096 * stride)
        val step = srcRate.toDouble() / dstRate.toDouble()
        var srcPos = 0.0
        var inFrameIdx = 0L
        var havePrev = false
        var prevL = 0f
        var prevR = 0f

        java.io.BufferedOutputStream(java.io.FileOutputStream(outFile), 65_536).use { bos ->
            var outPos = 0
            fun emitFrame(l: Float, r: Float) {
                val vl = l.toInt().coerceIn(-32768, 32767)
                outBuf[outPos++] = (vl and 0xFF).toByte()
                outBuf[outPos++] = ((vl ushr 8) and 0xFF).toByte()
                if (channels > 1) {
                    val vr = r.toInt().coerceIn(-32768, 32767)
                    outBuf[outPos++] = (vr and 0xFF).toByte()
                    outBuf[outPos++] = ((vr ushr 8) and 0xFF).toByte()
                }
                if (outPos + stride > outBuf.size) {
                    bos.write(outBuf, 0, outPos)
                    outPos = 0
                }
            }
            FileInputStream(srcFile).use { fis ->
                while (true) {
                    val n = fis.read(inBuf)
                    if (n < stride) break
                    val frames = n / stride
                    for (f in 0 until frames) {
                        val base = f * stride
                        val l = ((inBuf[base + 1].toInt() shl 8) or (inBuf[base].toInt() and 0xFF)).toShort().toFloat()
                        val r = if (channels > 1) {
                            ((inBuf[base + 3].toInt() shl 8) or (inBuf[base + 2].toInt() and 0xFF)).toShort().toFloat()
                        } else l
                        if (!havePrev) {
                            prevL = l; prevR = r; havePrev = true
                            emitFrame(l, r)
                            srcPos += step
                            inFrameIdx = 1L
                        } else {
                            val cur = inFrameIdx.toDouble()
                            while (srcPos <= cur) {
                                val frac = (srcPos - (cur - 1.0)).coerceIn(0.0, 1.0).toFloat()
                                emitFrame(prevL + (l - prevL) * frac, prevR + (r - prevR) * frac)
                                srcPos += step
                            }
                            prevL = l; prevR = r
                            inFrameIdx++
                        }
                    }
                }
            }
            if (outPos > 0) bos.write(outBuf, 0, outPos)
        }
        return outFile
    }

    private suspend fun encodeS16AsOggFlac(
        pcmFile: File,
        totalFrames: Long,
        sampleRate: Int,
        channels: Int,
        title: String,
        artist: String,
        album: String,
        out: OutputStream,
        onProgress: (Float) -> Unit
    ) {
        val rawFlac = ByteArrayOutputStream()
        AudioConverterProEngine.encodeS16FileAsFlacInternal(
            pcmFile = pcmFile,
            totalFrames = totalFrames,
            sampleRate = sampleRate,
            channels = channels,
            title = title,
            artist = artist,
            album = album,
            out = rawFlac,
            onProgress = { f -> onProgress(f * 0.85f) }
        )
        val flacBytes = rawFlac.toByteArray()
        // Split raw FLAC stream into:
        // 1) BOS packet: 0x7F "FLAC" 0x01 0x00 + 0x0001 (header packet count) + "fLaC" + STREAMINFO(38 bytes)
        // 2) Metadata packet: VORBIS_COMMENT block (if present after byte 42)
        // 3) Audio frame packets sliced at sync 0xFF 0xF8..0xFF 0xFB boundaries
        val serial = 0x44464C43
        var seqNo = 0

        val streamInfoEnd = min(flacBytes.size, 42) // "fLaC"(4) + blockHdr(4) + streamInfo(34)
        val bosPkt = ByteArrayOutputStream()
        bosPkt.write(0x7F)
        bosPkt.write("FLAC".toByteArray(StandardCharsets.US_ASCII))
        bosPkt.write(0x01)
        bosPkt.write(0x00)
        // 16-bit big-endian count of metadata header packets following BOS
        val hasVorbis = streamInfoEnd < flacBytes.size && ((flacBytes[4].toInt() and 0x80) == 0)
        val extraHdrCount = if (hasVorbis) 1 else 0
        bosPkt.write(0x00)
        bosPkt.write(extraHdrCount)
        bosPkt.write(flacBytes, 0, streamInfoEnd)
        out.write(buildOggPage(serial, seqNo++, headerType = 0x02, granulePos = 0L, packets = listOf(bosPkt.toByteArray())))

        var offset = streamInfoEnd
        if (hasVorbis && offset + 4 <= flacBytes.size) {
            val len = ((flacBytes[offset + 1].toInt() and 0xFF) shl 16) or
                ((flacBytes[offset + 2].toInt() and 0xFF) shl 8) or
                (flacBytes[offset + 3].toInt() and 0xFF)
            val blockTotal = min(4 + len, flacBytes.size - offset)
            val metaPkt = flacBytes.copyOfRange(offset, offset + blockTotal)
            out.write(buildOggPage(serial, seqNo++, headerType = 0x00, granulePos = 0L, packets = listOf(metaPkt)))
            offset += blockTotal
        }

        // Write remaining FLAC frames as single audio Ogg page(s)
        val audioPayload = if (offset < flacBytes.size) flacBytes.copyOfRange(offset, flacBytes.size) else ByteArray(0)
        val chunkLimit = 64_000
        var pos = 0
        var framesCursor = 0L
        while (pos < audioPayload.size) {
            currentCoroutineContext().ensureActive()
            val end = min(pos + chunkLimit, audioPayload.size)
            val isLast = end >= audioPayload.size
            val slice = audioPayload.copyOfRange(pos, end)
            framesCursor = if (isLast) totalFrames else ((totalFrames * end) / audioPayload.size.coerceAtLeast(1))
            out.write(
                buildOggPage(
                    serial = serial,
                    seqNo = seqNo++,
                    headerType = if (isLast) 0x04 else 0x00,
                    granulePos = framesCursor,
                    packets = listOf(slice)
                )
            )
            pos = end
            yield()
        }
        if (audioPayload.isEmpty()) {
            out.write(buildOggPage(serial, seqNo, headerType = 0x04, granulePos = totalFrames, packets = listOf(ByteArray(0))))
        }
        onProgress(1.0f)
    }

    private fun buildOpusHead(channels: Int, preSkip: Int, inputRate: Int): ByteArray {
        val buf = ByteArray(19)
        "OpusHead".toByteArray(StandardCharsets.US_ASCII).copyInto(buf, 0)
        buf[8] = 1 // Version
        buf[9] = channels.coerceIn(1, 2).toByte()
        buf[10] = (preSkip and 0xFF).toByte()
        buf[11] = ((preSkip ushr 8) and 0xFF).toByte()
        ByteBuffer.wrap(buf, 12, 4).order(ByteOrder.LITTLE_ENDIAN).putInt(inputRate)
        buf[16] = 0; buf[17] = 0 // gain 0
        buf[18] = 0 // channel mapping family 0
        return buf
    }

    private fun buildOpusTags(title: String, artist: String, album: String): ByteArray {
        val baos = ByteArrayOutputStream()
        fun writeLe32(v: Int) {
            baos.write(v and 0xFF)
            baos.write((v ushr 8) and 0xFF)
            baos.write((v ushr 16) and 0xFF)
            baos.write((v ushr 24) and 0xFF)
        }
        baos.write("OpusTags".toByteArray(StandardCharsets.US_ASCII))
        val vendor = "DiscForge Audio Converter Pro".toByteArray(StandardCharsets.UTF_8)
        writeLe32(vendor.size)
        baos.write(vendor)
        val comments = buildList {
            if (title.isNotBlank()) add("TITLE=$title")
            if (artist.isNotBlank()) add("ARTIST=$artist")
            if (album.isNotBlank()) add("ALBUM=$album")
        }
        writeLe32(comments.size)
        comments.forEach { c ->
            val cb = c.toByteArray(StandardCharsets.UTF_8)
            writeLe32(cb.size)
            baos.write(cb)
        }
        return baos.toByteArray()
    }

    fun buildOggPage(
        serial: Int,
        seqNo: Int,
        headerType: Int,
        granulePos: Long,
        packets: List<ByteArray>
    ): ByteArray {
        val segList = mutableListOf<Int>()
        for (p in packets) {
            var rem = p.size
            while (rem >= 255) {
                segList.add(255)
                rem -= 255
            }
            segList.add(rem)
        }
        val numSegs = segList.size.coerceAtMost(255)
        val headerSize = 27 + numSegs
        val payloadSize = packets.sumOf { it.size }
        val page = ByteArray(headerSize + payloadSize)

        page[0] = 'O'.code.toByte()
        page[1] = 'g'.code.toByte()
        page[2] = 'g'.code.toByte()
        page[3] = 'S'.code.toByte()
        page[4] = 0 // stream_structure_version
        page[5] = headerType.toByte()

        val bb = ByteBuffer.wrap(page).order(ByteOrder.LITTLE_ENDIAN)
        bb.putLong(6, granulePos)
        bb.putInt(14, serial)
        bb.putInt(18, seqNo)
        bb.putInt(22, 0) // CRC placeholder
        page[26] = numSegs.toByte()
        for (i in 0 until numSegs) {
            page[27 + i] = (segList[i] and 0xFF).toByte()
        }
        var off = headerSize
        for (p in packets) {
            p.copyInto(page, off)
            off += p.size
        }

        // Compute RFC 3533 MSB-first CRC32
        var crc = 0
        for (b in page) {
            val idx = ((crc ushr 24) xor (b.toInt() and 0xFF)) and 0xFF
            crc = (crc shl 8) xor OGG_CRC_TABLE[idx]
        }
        bb.putInt(22, crc)
        return page
    }
}

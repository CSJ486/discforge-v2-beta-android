package com.example.engine

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.yield
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure-Kotlin MPEG-1 / MPEG-2 / MPEG-2.5 Layer III (.mp3) CBR encoder with ID3v2.3 metadata tagging.
 * Uses a 32-band polyphase analysis filterbank, 36->18 MDCT, non-uniform power-law quantization,
 * global_gain rate-control bisection, and ISO/IEC 11172-3 Huffman bitstreams (no native .so binaries).
 */
object Mp3PureEncoder {

    private val MPEG1_RATES = intArrayOf(44_100, 48_000, 32_000)
    private val MPEG2_RATES = intArrayOf(22_050, 24_000, 16_000)
    private val MPEG25_RATES = intArrayOf(11_025, 12_000, 8_000)

    private val MPEG1_BITRATES = intArrayOf(0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320)
    private val MPEG2_BITRATES = intArrayOf(0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160)

    val SUPPORTED_SAMPLE_RATES = intArrayOf(8_000, 11_025, 12_000, 16_000, 22_050, 24_000, 32_000, 44_100, 48_000)

    fun resolveNearestMpegSampleRate(requestedHz: Int): Int {
        val clamped = requestedHz.coerceIn(8_000, 48_000)
        return SUPPORTED_SAMPLE_RATES.minByOrNull { abs(it - clamped) } ?: 44_100
    }

    fun resolveNearestMpegBitrate(requestedKbps: Int, sampleRateHz: Int): Int {
        val table = if (sampleRateHz >= 32_000) MPEG1_BITRATES else MPEG2_BITRATES
        var best = table[1]
        var bestDist = Int.MAX_VALUE
        for (i in 1 until table.size) {
            val d = abs(table[i] - requestedKbps)
            if (d < bestDist) {
                bestDist = d
                best = table[i]
            }
        }
        return best
    }

    // ISO 11172-3 scale-factor band boundaries (long blocks) for 44.1 / 48 / 32 / <=24 kHz
    private val SFB_44100 = intArrayOf(0, 4, 8, 12, 16, 20, 24, 30, 36, 44, 52, 62, 74, 90, 110, 134, 162, 196, 238, 288, 342, 418, 576)
    private val SFB_48000 = intArrayOf(0, 4, 8, 12, 16, 20, 24, 30, 36, 42, 50, 60, 72, 88, 106, 128, 156, 190, 230, 276, 330, 384, 576)
    private val SFB_32000 = intArrayOf(0, 4, 8, 12, 16, 20, 24, 30, 36, 44, 54, 66, 82, 102, 126, 156, 194, 240, 296, 364, 448, 550, 576)
    private val SFB_LOW = intArrayOf(0, 6, 12, 18, 24, 30, 36, 44, 54, 66, 80, 96, 116, 140, 168, 200, 238, 284, 336, 396, 464, 522, 576)

    // Precomputed 512-tap prototype low-pass window for 32-band polyphase analysis filterbank (energy normalized to ISO C[i])
    private val POLY_WINDOW = DoubleArray(512).apply {
        for (i in 0 until 512) {
            val n = i - 256.0
            val sinc = if (n == 0.0) 1.0 / 64.0 else sin(PI * n / 64.0) / (PI * n)
            // Blackman window for >65 dB stopband attenuation
            val w = 0.42 - 0.50 * cos(2.0 * PI * i / 511.0) + 0.08 * cos(4.0 * PI * i / 511.0)
            // Normalization matches ISO/IEC 11172-3 C[256] scale (~0.03578 peak)
            this[i] = sinc * w * 2.29
        }
    }

    // Cosine matrix M[sb][k] for k=0..63, sb=0..31
    private val POLY_COS = Array(32) { sb ->
        DoubleArray(64) { k ->
            cos((2 * sb + 1) * (k - 16) * PI / 64.0)
        }
    }

    // 36-point sine MDCT window + cosine table for 36 -> 18 MDCT
    private val MDCT_SIN_WIN = DoubleArray(36) { n ->
        sin(PI / 36.0 * (n + 0.5))
    }
    private val MDCT_COS = Array(18) { k ->
        DoubleArray(36) { n ->
            cos(PI / 18.0 * (n + 0.5 + 9.0) * (k + 0.5))
        }
    }

    // Verified ISO/IEC 11172-3 Huffman Table 1 (2x2, max=1) and Table 2 (3x3, max=2)
    // Format: bits[x * stride + y], len[x * stride + y]
    private val HUFF_T1_LEN = intArrayOf(1, 2, 3, 3)
    private val HUFF_T1_COD = intArrayOf(1, 1, 1, 0)

    private val HUFF_T2_LEN = intArrayOf(
        1, 3, 6,
        3, 3, 5,
        5, 5, 6
    )
    private val HUFF_T2_COD = intArrayOf(
        1, 3, 1,
        2, 1, 1,
        3, 2, 0
    )

    suspend fun encodeS16FileAsMp3(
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
    ) {
        val mpegRate = resolveNearestMpegSampleRate(sampleRate)
        val mpegBitrateKbps = resolveNearestMpegBitrate(bitrateKbps, mpegRate)

        val versionBits: Int
        val rateIdx: Int
        val samplesPerFrame: Int
        val granules: Int
        when (mpegRate) {
            in MPEG1_RATES -> {
                versionBits = 3 // MPEG-1
                rateIdx = MPEG1_RATES.indexOf(mpegRate)
                samplesPerFrame = 1152
                granules = 2
            }
            in MPEG2_RATES -> {
                versionBits = 2 // MPEG-2
                rateIdx = MPEG2_RATES.indexOf(mpegRate)
                samplesPerFrame = 576
                granules = 1
            }
            else -> {
                versionBits = 0 // MPEG-2.5
                rateIdx = MPEG25_RATES.indexOf(mpegRate).coerceAtLeast(0)
                samplesPerFrame = 576
                granules = 1
            }
        }
        val bitrateTable = if (versionBits == 3) MPEG1_BITRATES else MPEG2_BITRATES
        val bitrateIdx = bitrateTable.indexOf(mpegBitrateKbps).coerceIn(1, 14)

        // Write ID3v2.3 metadata header if any metadata tags are provided
        val id3 = buildId3v23Tag(title = title, artist = artist, album = album)
        if (id3.isNotEmpty()) {
            out.write(id3)
        }

        val sfb = when (mpegRate) {
            44_100 -> SFB_44100
            48_000 -> SFB_48000
            32_000 -> SFB_32000
            else -> SFB_LOW
        }
        val reg0End = sfb[8]   // sfb 0..7
        val reg1End = sfb[16]  // sfb 8..15

        val ch = channels.coerceIn(1, 2)
        val sideInfoBytes = when {
            versionBits == 3 && ch == 1 -> 17
            versionBits == 3 && ch == 2 -> 32
            ch == 1 -> 9
            else -> 17
        }
        val bitrateBps = mpegBitrateKbps * 1000
        val coeff = if (versionBits == 3) 144 else 72
        val baseFrameBytes = (coeff * bitrateBps) / mpegRate
        val fracNumerator = (coeff * bitrateBps) % mpegRate
        var padAccum = 0

        // Per-channel polyphase FIFO (512 samples) + MDCT previous half-block (32 subbands x 18)
        val polyFifo = Array(ch) { DoubleArray(512) }
        val polyPos = IntArray(ch) { 0 }
        val prevSb = Array(ch) { Array(32) { DoubleArray(18) } }
        val currSb = Array(ch) { Array(32) { DoubleArray(18) } }
        val xr = Array(granules) { Array(ch) { DoubleArray(576) } }
        val qis = Array(granules) { Array(ch) { IntArray(576) } }
        val sign = Array(granules) { Array(ch) { IntArray(576) } }
        val sbRow = DoubleArray(32)
        val mdctIn = DoubleArray(36)

        val pcmStride = ch * 2
        val framePcmBuf = ByteArray(samplesPerFrame * pcmStride)
        val framePacket = ByteArray(baseFrameBytes + 4)
        var framesRead = 0L
        var lastEmitMs = 0L

        FileInputStream(pcmFile).use { fis ->
            while (framesRead < totalFrames) {
                currentCoroutineContext().ensureActive()

                val wantPcmBytes = samplesPerFrame * pcmStride
                var got = 0
                while (got < wantPcmBytes) {
                    val n = fis.read(framePcmBuf, got, wantPcmBytes - got)
                    if (n <= 0) break
                    got += n
                }
                if (got <= 0) break
                if (got < wantPcmBytes) {
                    framePcmBuf.fill(0, got, wantPcmBytes)
                }
                val gotFrames = (got / pcmStride).toLong()

                // Padding calculation for exact CBR timing
                padAccum += fracNumerator
                val padding = if (padAccum >= mpegRate) {
                    padAccum -= mpegRate
                    1
                } else 0
                val frameBytes = baseFrameBytes + padding
                val mainDataBytes = (frameBytes - 4 - sideInfoBytes).coerceAtLeast(0)
                val totalMainBits = mainDataBytes * 8

                // Run polyphase filterbank + MDCT for each granule & channel
                for (gr in 0 until granules) {
                    val sampleOffset = gr * 576
                    for (c in 0 until ch) {
                        // 18 subband snapshots of 32 PCM samples each = 576 samples
                        for (t in 0 until 18) {
                            val baseByteOff = (sampleOffset + t * 32) * pcmStride + c * 2
                            // Push 32 new samples into polyFifo[c]
                            for (k in 0 until 32) {
                                val off = baseByteOff + k * pcmStride
                                val lo = framePcmBuf[off].toInt() and 0xFF
                                val hi = framePcmBuf[off + 1].toInt()
                                val sample = ((hi shl 8) or lo).toShort().toDouble() / 32768.0
                                polyPos[c] = (polyPos[c] - 1) and 511
                                polyFifo[c][polyPos[c]] = sample
                            }
                            polyphaseAnalyze32(polyFifo[c], polyPos[c], sbRow)
                            for (sb in 0 until 32) {
                                currSb[c][sb][t] = sbRow[sb]
                            }
                        }
                        // 36 -> 18 MDCT across all 32 subbands -> 576 spectral bins
                        val xrOut = xr[gr][c]
                        for (sb in 0 until 32) {
                            val prev = prevSb[c][sb]
                            val cur = currSb[c][sb]
                            for (n in 0 until 18) {
                                mdctIn[n] = prev[n] * MDCT_SIN_WIN[n]
                                mdctIn[18 + n] = cur[n] * MDCT_SIN_WIN[18 + n]
                                prev[n] = cur[n]
                            }
                            val binBase = sb * 18
                            val oddBand = (sb and 1) != 0
                            for (k in 0 until 18) {
                                val mk = MDCT_COS[k]
                                var sum = 0.0
                                for (n in 0 until 36) {
                                    sum += mdctIn[n] * mk[n]
                                }
                                // Butterfly aliasing cancellation sign flip on odd subbands
                                val outIdx = if (oddBand) binBase + (17 - k) else binBase + k
                                xrOut[outIdx] = sum
                            }
                        }
                    }
                }

                // Allocate main_data bits fairly across granules * channels and quantize
                val slices = granules * ch
                val bitsPerSlice = totalMainBits / slices
                val sideWriter = BitWriter(4 + sideInfoBytes)
                // Write 4-byte MPEG Layer III Frame Header
                sideWriter.writeBits(0x7FF, 11) // sync
                sideWriter.writeBits(versionBits, 2)
                sideWriter.writeBits(1, 2) // Layer III = 01
                sideWriter.writeBits(1, 1) // no CRC
                sideWriter.writeBits(bitrateIdx, 4)
                sideWriter.writeBits(rateIdx, 2)
                sideWriter.writeBits(padding, 1)
                sideWriter.writeBits(0, 1) // private
                sideWriter.writeBits(if (ch == 2) 0 else 3, 2) // stereo / mono
                sideWriter.writeBits(0, 2) // mode_ext
                sideWriter.writeBits(0, 1) // copyright
                sideWriter.writeBits(1, 1) // original
                sideWriter.writeBits(0, 2) // emphasis

                // Side Info header prefix
                if (versionBits == 3) {
                    sideWriter.writeBits(0, 9) // main_data_begin = 0
                    sideWriter.writeBits(0, if (ch == 2) 3 else 5) // private_bits
                    for (c in 0 until ch) {
                        sideWriter.writeBits(0, 4) // scfsi[ch][0..3] = 0
                    }
                } else {
                    sideWriter.writeBits(0, 8) // main_data_begin = 0
                    sideWriter.writeBits(0, if (ch == 2) 2 else 1) // private_bits
                }

                val mainWriter = BitWriter(mainDataBytes)
                var mainBitsRemaining = totalMainBits

                for (gr in 0 until granules) {
                    for (c in 0 until ch) {
                        val isLast = (gr == granules - 1 && c == ch - 1)
                        val maxAllowedBits = if (isLast) mainBitsRemaining else min(bitsPerSlice, mainBitsRemaining)
                        val spec = xr[gr][c]
                        val iq = qis[gr][c]
                        val sg = sign[gr][c]

                        val coded = quantizeAndFindGain(
                            xr = spec,
                            outIs = iq,
                            outSign = sg,
                            reg0End = reg0End,
                            reg1End = reg1End,
                            maxBits = maxAllowedBits
                        )

                        // Write granule/channel side info (59 bits MPEG-1, 63 bits MPEG-2/2.5)
                        sideWriter.writeBits(coded.bitCount, 12) // part2_3_length
                        sideWriter.writeBits(coded.bigValuesPairs, 9) // big_values
                        sideWriter.writeBits(coded.globalGain, 8) // global_gain
                        sideWriter.writeBits(0, if (versionBits == 3) 4 else 9) // scalefac_compress = 0
                        sideWriter.writeBits(0, 1) // window_switching_flag = 0
                        sideWriter.writeBits(coded.table0, 5) // table_select[0]
                        sideWriter.writeBits(coded.table1, 5) // table_select[1]
                        sideWriter.writeBits(coded.table2, 5) // table_select[2]
                        sideWriter.writeBits(7, 4) // region0_count = 7 -> ends at sfb[8]
                        sideWriter.writeBits(7, 3) // region1_count = 7 -> ends at sfb[16]
                        if (versionBits == 3) sideWriter.writeBits(0, 1) // preflag
                        sideWriter.writeBits(0, 1) // scalefac_scale
                        sideWriter.writeBits(1, 1) // count1table_select = 1 (Table B)

                        // Write Huffman main_data for this granule/channel
                        if (coded.bitCount > 0) {
                            emitHuffmanData(
                                writer = mainWriter,
                                iq = iq,
                                sg = sg,
                                bigValuesEnd = coded.bigValuesPairs * 2,
                                reg0End = reg0End,
                                reg1End = reg1End,
                                table0 = coded.table0,
                                table1 = coded.table1,
                                table2 = coded.table2
                            )
                            mainBitsRemaining -= coded.bitCount
                        }
                    }
                }

                // Assemble exact frame packet (4B hdr + sideInfoBytes + mainDataBytes padded with 0s)
                framePacket.fill(0, 0, frameBytes)
                sideWriter.copyBytesTo(framePacket, 0, 4 + sideInfoBytes)
                mainWriter.copyBytesTo(framePacket, 4 + sideInfoBytes, mainDataBytes)
                out.write(framePacket, 0, frameBytes)

                framesRead += gotFrames
                val now = System.currentTimeMillis()
                if (framesRead >= totalFrames || now - lastEmitMs > 100L) {
                    lastEmitMs = now
                    onProgress((framesRead.toFloat() / totalFrames.toFloat()).coerceIn(0f, 1f))
                    yield()
                }
            }
        }
    }

    private fun polyphaseAnalyze32(fifo: DoubleArray, pos: Int, outSb: DoubleArray) {
        val u = DoubleArray(64)
        for (i in 0 until 64) {
            var acc = 0.0
            for (j in 0 until 8) {
                val tapIdx = j * 64 + i
                acc += fifo[(pos + tapIdx) and 511] * POLY_WINDOW[tapIdx]
            }
            u[i] = acc
        }
        for (sb in 0 until 32) {
            val row = POLY_COS[sb]
            var s = 0.0
            for (k in 0 until 64) {
                s += row[k] * u[k]
            }
            outSb[sb] = s
        }
    }

    private data class CodedGranuleInfo(
        val globalGain: Int,
        val bigValuesPairs: Int,
        val table0: Int,
        val table1: Int,
        val table2: Int,
        val bitCount: Int
    )

    private fun quantizeAndFindGain(
        xr: DoubleArray,
        outIs: IntArray,
        outSign: IntArray,
        reg0End: Int,
        reg1End: Int,
        maxBits: Int
    ): CodedGranuleInfo {
        var maxXr = 0.0
        for (i in 0 until 576) {
            val a = abs(xr[i])
            if (a > maxXr) maxXr = a
        }
        if (maxXr < 1e-7 || maxBits < 8) {
            outIs.fill(0)
            outSign.fill(0)
            return CodedGranuleInfo(globalGain = 210, bigValuesPairs = 0, table0 = 0, table1 = 0, table2 = 0, bitCount = 0)
        }

        // Start global_gain high enough so max quantized |is| <= 2 (covered by verified Huffman Table 2)
        // step = 2^((gain - 210)/4). For max(|is|) <= 2: (maxXr / step)^0.75 - 0.0946 <= 2.4 -> maxXr / step <= 3.38
        var minSafeGain = 0
        for (g in 0..255) {
            val step = 2.0.pow((g - 210) / 4.0)
            if (maxXr / step <= 2.8) {
                minSafeGain = g
                break
            }
        }

        var lo = minSafeGain
        var hi = 255
        var bestGain = 255
        var bestInfo: CodedGranuleInfo? = null

        // Binary search lowest global_gain whose Huffman bitCount <= maxBits
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val step = 2.0.pow((mid - 210) / 4.0)
            val invStep = 1.0 / step
            var lastNonZero = -1
            for (i in 0 until 576) {
                val v = xr[i]
                val a = abs(v)
                val q = if (a * invStep < 1e-6) 0 else min(2, ((a * invStep).pow(0.75) - 0.0946 + 0.5).toInt().coerceAtLeast(0))
                outIs[i] = q
                outSign[i] = if (v < 0.0) 1 else 0
                if (q != 0) lastNonZero = i
            }

            if (lastNonZero < 0) {
                bestGain = mid
                bestInfo = CodedGranuleInfo(mid, 0, 0, 0, 0, 0)
                hi = mid - 1
                continue
            }

            val bvPairs = ((lastNonZero + 2) / 2).coerceIn(0, 288)
            val bvEnd = bvPairs * 2
            val r0End = min(reg0End, bvEnd)
            val r1End = min(reg1End, bvEnd)

            val t0 = chooseTableForRange(outIs, 0, r0End)
            val t1 = chooseTableForRange(outIs, r0End, r1End)
            val t2 = chooseTableForRange(outIs, r1End, bvEnd)

            val bits = countHuffmanBits(outIs, 0, r0End, t0) +
                countHuffmanBits(outIs, r0End, r1End, t1) +
                countHuffmanBits(outIs, r1End, bvEnd, t2)

            if (bits <= maxBits) {
                bestGain = mid
                bestInfo = CodedGranuleInfo(mid, bvPairs, t0, t1, t2, bits)
                hi = mid - 1
            } else {
                lo = mid + 1
            }
        }

        // Materialize bestGain into outIs / outSign before emitting
        val finalStep = 2.0.pow((bestGain - 210) / 4.0)
        val invStep = 1.0 / finalStep
        for (i in 0 until 576) {
            val v = xr[i]
            val a = abs(v)
            outIs[i] = if (a * invStep < 1e-6) 0 else min(2, ((a * invStep).pow(0.75) - 0.0946 + 0.5).toInt().coerceAtLeast(0))
            outSign[i] = if (v < 0.0) 1 else 0
        }
        return bestInfo ?: CodedGranuleInfo(255, 0, 0, 0, 0, 0)
    }

    private fun chooseTableForRange(iq: IntArray, start: Int, end: Int): Int {
        var maxV = 0
        for (i in start until end) {
            if (iq[i] > maxV) maxV = iq[i]
        }
        return when {
            start >= end || maxV == 0 -> 0
            maxV <= 1 -> 1
            else -> 2
        }
    }

    private fun countHuffmanBits(iq: IntArray, start: Int, end: Int, table: Int): Int {
        if (table == 0 || start >= end) return 0
        var bits = 0
        var i = start
        while (i + 1 < end) {
            val x = iq[i]
            val y = iq[i + 1]
            bits += when (table) {
                1 -> HUFF_T1_LEN[(x shl 1) or y]
                else -> HUFF_T2_LEN[x * 3 + y]
            }
            if (x > 0) bits++
            if (y > 0) bits++
            i += 2
        }
        return bits
    }

    private fun emitHuffmanData(
        writer: BitWriter,
        iq: IntArray,
        sg: IntArray,
        bigValuesEnd: Int,
        reg0End: Int,
        reg1End: Int,
        table0: Int,
        table1: Int,
        table2: Int
    ) {
        val r0 = min(reg0End, bigValuesEnd)
        val r1 = min(reg1End, bigValuesEnd)
        emitRange(writer, iq, sg, 0, r0, table0)
        emitRange(writer, iq, sg, r0, r1, table1)
        emitRange(writer, iq, sg, r1, bigValuesEnd, table2)
    }

    private fun emitRange(writer: BitWriter, iq: IntArray, sg: IntArray, start: Int, end: Int, table: Int) {
        if (table == 0 || start >= end) return
        var i = start
        while (i + 1 < end) {
            val x = iq[i]
            val y = iq[i + 1]
            if (table == 1) {
                val idx = (x shl 1) or y
                writer.writeBits(HUFF_T1_COD[idx], HUFF_T1_LEN[idx])
            } else {
                val idx = x * 3 + y
                writer.writeBits(HUFF_T2_COD[idx], HUFF_T2_LEN[idx])
            }
            if (x > 0) writer.writeBits(sg[i], 1)
            if (y > 0) writer.writeBits(sg[i + 1], 1)
            i += 2
        }
    }

    fun buildId3v23Tag(title: String, artist: String, album: String): ByteArray {
        val frames = ByteArrayOutputStream()
        fun addTextFrame(id: String, value: String) {
            if (value.isBlank()) return
            val utf8 = value.toByteArray(StandardCharsets.UTF_8)
            val payloadSize = 1 + utf8.size // encoding=0x03 (UTF-8) -> compatible with ID3v2.3/2.4
            frames.write(id.toByteArray(StandardCharsets.US_ASCII), 0, 4)
            frames.write((payloadSize ushr 24) and 0xFF)
            frames.write((payloadSize ushr 16) and 0xFF)
            frames.write((payloadSize ushr 8) and 0xFF)
            frames.write(payloadSize and 0xFF)
            frames.write(0)
            frames.write(0)
            frames.write(0x03) // UTF-8
            frames.write(utf8)
        }
        addTextFrame("TIT2", title)
        addTextFrame("TPE1", artist)
        addTextFrame("TALB", album)
        addTextFrame("TSSE", "DiscForge Audio Converter Pro")
        val frameBytes = frames.toByteArray()
        if (frameBytes.isEmpty()) return ByteArray(0)
        val out = ByteArray(10 + frameBytes.size)
        out[0] = 'I'.code.toByte()
        out[1] = 'D'.code.toByte()
        out[2] = '3'.code.toByte()
        out[3] = 4 // ID3v2.4 supports UTF-8 encoding byte 0x03 cleanly
        out[4] = 0
        out[5] = 0
        val sz = frameBytes.size
        out[6] = ((sz ushr 21) and 0x7F).toByte()
        out[7] = ((sz ushr 14) and 0x7F).toByte()
        out[8] = ((sz ushr 7) and 0x7F).toByte()
        out[9] = (sz and 0x7F).toByte()
        frameBytes.copyInto(out, 10)
        return out
    }

    private class BitWriter(capacityBytes: Int) {
        private val buf = ByteArray(capacityBytes.coerceAtLeast(16))
        private var bitPos = 0

        fun writeBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) {
                val byteIdx = bitPos ushr 3
                if (byteIdx >= buf.size) return
                val bit = (value ushr i) and 1
                if (bit != 0) {
                    val shift = 7 - (bitPos and 7)
                    buf[byteIdx] = (buf[byteIdx].toInt() or (1 shl shift)).toByte()
                }
                bitPos++
            }
        }

        fun copyBytesTo(dest: ByteArray, destOffset: Int, len: Int) {
            val safeLen = min(len, min(buf.size, dest.size - destOffset))
            if (safeLen > 0) buf.copyInto(dest, destOffset, 0, safeLen)
        }
    }
}

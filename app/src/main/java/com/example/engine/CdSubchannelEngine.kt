package com.example.engine

import com.example.engine.BinaryPrimitives.intToBcd

/**
 * Red Book IEC 60908 P-W Subchannel Encoder (96 bytes/sector = RW_RAW SubPWBuf).
 *
 * Byte layout for each 96-byte sector subcode block (`sub[0..95]`):
 * - Bit 7 (0x80): P channel (1 during pregap/pause INDEX 00, 0 during active track playback INDEX 01)
 * - Bit 6 (0x40): Q channel (12 bytes = 96 bits MSB-first: Control/ADR, TNO, INDEX, rel MSF, zero, abs MSF, inverted CRC-16 CCITT)
 * - Bits 5..0 (0x3F): R-W channels (4 packs x 24 six-bit symbols per sector) with GF(64) Q-parity RS(4,2),
 *   P-parity RS(24,20), and 8-pack convolutional interleaving (`delay = j % 8`).
 *
 * Compatible with Mednafen, Beetle Saturn / Sega Saturn BIOS, PC Engine CD, MAME CHD (`SUBTYPE:RW_RAW`),
 * cdrdao (`TRACK AUDIO RW_RAW`), CloneCD `.sub`, and `.cue` (`TRACK xx CDG`).
 */
object CdSubchannelEngine {

    const val SUBCHANNEL_BYTES_PER_SECTOR = 96
    const val PACKS_PER_SECTOR = 4
    const val SYMBOLS_PER_PACK = 24
    private const val GF_POLY = 0x43 // x^6 + x + 1 over GF(2)

    private val GF_EXP = IntArray(128)
    private val GF_LOG = IntArray(64)

    // Generator polynomial g_P(x) = (x - 1)(x - a)(x - a^2)(x - a^3) over GF(64)
    // Roots: a^0=1, a^1=2, a^2=4, a^3=8. Stored as [c4=1, c3, c2, c1, c0]
    private val P_GEN_POLY = IntArray(5)

    init {
        var x = 1
        for (i in 0 until 63) {
            GF_EXP[i] = x
            GF_EXP[i + 63] = x
            GF_LOG[x] = i
            x = x shl 1
            if ((x and 0x40) != 0) {
                x = (x xor GF_POLY) and 0x3F
            }
        }
        GF_EXP[126] = GF_EXP[0]
        GF_EXP[127] = GF_EXP[1]

        // Build g_P(x) = prod_{k=0..3} (x xor alpha^k)
        var poly = intArrayOf(1)
        val roots = intArrayOf(1, 2, 4, 8)
        for (r in roots) {
            val next = IntArray(poly.size + 1)
            for (i in poly.indices) {
                next[i] = next[i] xor poly[i]
                next[i + 1] = next[i + 1] xor gfMul(poly[i], r)
            }
            poly = next
        }
        for (i in 0 until 5) {
            P_GEN_POLY[i] = poly[i] and 0x3F
        }
    }

    internal fun gfMul(a: Int, b: Int): Int {
        val aa = a and 0x3F
        val bb = b and 0x3F
        if (aa == 0 || bb == 0) return 0
        return GF_EXP[GF_LOG[aa] + GF_LOG[bb]]
    }

    /**
     * Populates Q-parity (symbols 2..3 protecting 0..1 via RS(4,2)) and P-parity
     * (symbols 20..23 protecting 0..19 via RS(24,20)) in place for a 24-symbol pack.
     * Each symbol uses low 6 bits (0..63).
     */
    fun applyPackParityInPlace(pack: ByteArray, offset: Int = 0) {
        val s0 = pack[offset].toInt() and 0x3F
        val s1 = pack[offset + 1].toInt() and 0x3F
        if ((s0 or s1) != 0) {
            // Q-parity: C(x) = s0*x^3 + s1*x^2 + q0*x + q1 vanishes at x=1 and x=alpha (2)
            val q0 = gfMul(s0, 0b000111) xor gfMul(s1, 0b000011)
            val q1 = s0 xor s1 xor q0
            pack[offset + 2] = q0.toByte()
            pack[offset + 3] = q1.toByte()
        } else {
            pack[offset + 2] = 0
            pack[offset + 3] = 0
        }

        // Compute systematic P-parity remainder of (sum_{i=0..19} m_i x^{23-i}) mod g_P(x)
        var nonZero = false
        for (i in 0 until 20) {
            if ((pack[offset + i].toInt() and 0x3F) != 0) {
                nonZero = true
                break
            }
        }
        if (!nonZero) {
            pack[offset + 20] = 0
            pack[offset + 21] = 0
            pack[offset + 22] = 0
            pack[offset + 23] = 0
            return
        }

        val rem = IntArray(4)
        for (i in 0 until 20) {
            val feedback = (pack[offset + i].toInt() and 0x3F) xor rem[0]
            rem[0] = rem[1] xor gfMul(feedback, P_GEN_POLY[1])
            rem[1] = rem[2] xor gfMul(feedback, P_GEN_POLY[2])
            rem[2] = rem[3] xor gfMul(feedback, P_GEN_POLY[3])
            rem[3] = gfMul(feedback, P_GEN_POLY[4])
        }
        for (k in 0 until 4) {
            pack[offset + 20 + k] = (rem[k] and 0x3F).toByte()
        }
    }

    /**
     * Generates the 12-byte (96-bit) Q subchannel (ADR=1 Position Q) for one sector.
     * Includes big-endian inverted CRC-16 CCITT (0x1021, init=0) over bytes 0..9.
     */
    fun buildQChannel12(
        controlBits: Int,
        trackNumber: Int,
        indexNumber: Int,
        trackRelativeFrames: Long,
        discAbsoluteLba: Long
    ): ByteArray {
        val q = ByteArray(12)
        q[0] = (((controlBits and 0x0F) shl 4) or 0x01).toByte()
        q[1] = intToBcd(trackNumber.coerceIn(0, 99))
        q[2] = intToBcd(indexNumber.coerceIn(0, 99))

        val rel = trackRelativeFrames.coerceAtLeast(0L).toInt()
        q[3] = intToBcd(rel / (75 * 60))
        q[4] = intToBcd((rel / 75) % 60)
        q[5] = intToBcd(rel % 75)
        q[6] = 0x00

        // Red Book disc A-TIME = LBA + 150 (2-second lead-in offset)
        val abs = (discAbsoluteLba + 150L).coerceAtLeast(0L).toInt()
        q[7] = intToBcd(abs / (75 * 60))
        q[8] = intToBcd((abs / 75) % 60)
        q[9] = intToBcd(abs % 75)

        val crc = computeQChannelCrc16(q, 0, 10)
        q[10] = ((crc ushr 8) and 0xFF).toByte()
        q[11] = (crc and 0xFF).toByte()
        return q
    }

    /**
     * CRC-16/X-25 / IEC-60908 Q-channel CRC: polynomial 0x1021, init 0x0000, final XOR 0xFFFF.
     */
    fun computeQChannelCrc16(data: ByteArray, offset: Int = 0, len: Int = 10): Int {
        var crc = 0x0000
        for (i in offset until (offset + len)) {
            crc = crc xor ((data[i].toInt() and 0xFF) shl 8)
            for (bit in 0 until 8) {
                crc = if ((crc and 0x8000) != 0) {
                    ((crc shl 1) xor 0x1021) and 0xFFFF
                } else {
                    (crc shl 1) and 0xFFFF
                }
            }
        }
        return crc xor 0xFFFF
    }

    /**
     * Encodes parity-protected, 8-pack-interleaved RW_RAW 96-byte SubPWBuf arrays for every sector
     * of a single track (`totalSectors` sectors = `totalSectors * 4` packs).
     */
    fun buildTrackSubchannelBlocks(
        cdgFileBytes: ByteArray,
        totalSectors: Long,
        trackNumber: Int,
        controlBits: Int,
        index00PauseFrames: Long,
        discStartLba: Long
    ): ByteArray {
        val secCount = totalSectors.coerceAtLeast(0L).toInt()
        val out = ByteArray(secCount * SUBCHANNEL_BYTES_PER_SECTOR)
        if (secCount == 0) return out

        val totalPacks = secCount * PACKS_PER_SECTOR
        // Ring buffer of 8 packs for convolutional interleaving with delay = symbolIdx % 8
        val delayRing = Array(8) { ByteArray(SYMBOLS_PER_PACK) }
        val scratchPack = ByteArray(SYMBOLS_PER_PACK)

        for (packIdx in 0 until totalPacks) {
            val sectorIdx = packIdx / PACKS_PER_SECTOR
            val packInSector = packIdx % PACKS_PER_SECTOR

            // Prepare current un-interleaved pack with P & Q parity
            val srcOff = packIdx * SYMBOLS_PER_PACK
            if (srcOff + SYMBOLS_PER_PACK <= cdgFileBytes.size) {
                for (j in 0 until SYMBOLS_PER_PACK) {
                    scratchPack[j] = (cdgFileBytes[srcOff + j].toInt() and 0x3F).toByte()
                }
                applyPackParityInPlace(scratchPack, 0)
            } else {
                scratchPack.fill(0)
            }

            // Store in ring slot (packIdx % 8)
            val ringSlot = packIdx and 7
            System.arraycopy(scratchPack, 0, delayRing[ringSlot], 0, SYMBOLS_PER_PACK)

            // Read interleaved symbol j from slot (packIdx - (j % 8)) mod 8
            val sectorBase = sectorIdx * SUBCHANNEL_BYTES_PER_SECTOR
            val outPackBase = sectorBase + packInSector * SYMBOLS_PER_PACK
            for (j in 0 until SYMBOLS_PER_PACK) {
                val delay = j and 7
                val sym = if (packIdx >= delay) {
                    delayRing[(packIdx - delay) and 7][j].toInt() and 0x3F
                } else {
                    0
                }
                out[outPackBase + j] = sym.toByte()
            }

            // Stamp P and Q bits once per sector (after the 4 packs of this sector are populated)
            if (packInSector == PACKS_PER_SECTOR - 1) {
                val pauseFrames = index00PauseFrames.coerceIn(0L, secCount.toLong())
                val isPause = sectorIdx.toLong() < pauseFrames
                val indexNum = if (isPause) 0 else 1
                val relFrames = if (isPause) {
                    (pauseFrames - 1L - sectorIdx.toLong()).coerceAtLeast(0L)
                } else {
                    sectorIdx.toLong() - pauseFrames
                }
                val pBitMask = if (isPause || sectorIdx == 0 && pauseFrames == 0L && trackNumber > 1) {
                    // P=1 only during pregap pauses (or first lead-in sectors on multi-track discs)
                    if (isPause) 0x80 else 0x00
                } else {
                    0x00
                }
                val qBytes = buildQChannel12(
                    controlBits = controlBits,
                    trackNumber = trackNumber,
                    indexNumber = indexNum,
                    trackRelativeFrames = relFrames,
                    discAbsoluteLba = discStartLba + sectorIdx.toLong()
                )
                for (k in 0 until SUBCHANNEL_BYTES_PER_SECTOR) {
                    val qByte = qBytes[k ushr 3].toInt() and 0xFF
                    val qBit = ((qByte ushr (7 - (k and 7))) and 1) shl 6
                    val rwBits = out[sectorBase + k].toInt() and 0x3F
                    out[sectorBase + k] = (pBitMask or qBit or rwBits).toByte()
                }
            }
        }
        return out
    }

    /**
     * Stateful streaming encoder for writing sector-by-sector 96-byte RW_RAW subcode blocks
     * without allocating a multi-megabyte track buffer.
     */
    class TrackSubchannelStreamEncoder(
        private val cdgFileBytes: ByteArray,
        private val trackNumber: Int,
        private val controlBits: Int,
        private val index00PauseFrames: Long,
        private val discStartLba: Long
    ) {
        private val delayRing = Array(8) { ByteArray(SYMBOLS_PER_PACK) }
        private val scratchPack = ByteArray(SYMBOLS_PER_PACK)
        private var packCounter = 0

        fun encodeNextSectorSubcode(sectorIdx: Long, dest96: ByteArray, destOffset: Int = 0) {
            for (packInSector in 0 until PACKS_PER_SECTOR) {
                val srcOff = packCounter * SYMBOLS_PER_PACK
                if (srcOff + SYMBOLS_PER_PACK <= cdgFileBytes.size) {
                    for (j in 0 until SYMBOLS_PER_PACK) {
                        scratchPack[j] = (cdgFileBytes[srcOff + j].toInt() and 0x3F).toByte()
                    }
                    applyPackParityInPlace(scratchPack, 0)
                } else {
                    scratchPack.fill(0)
                }
                val ringSlot = packCounter and 7
                System.arraycopy(scratchPack, 0, delayRing[ringSlot], 0, SYMBOLS_PER_PACK)

                val outPackBase = destOffset + packInSector * SYMBOLS_PER_PACK
                for (j in 0 until SYMBOLS_PER_PACK) {
                    val delay = j and 7
                    val sym = if (packCounter >= delay) {
                        delayRing[(packCounter - delay) and 7][j].toInt() and 0x3F
                    } else {
                        0
                    }
                    dest96[outPackBase + j] = sym.toByte()
                }
                packCounter++
            }

            val isPause = sectorIdx < index00PauseFrames.coerceAtLeast(0L)
            val indexNum = if (isPause) 0 else 1
            val relFrames = if (isPause) {
                (index00PauseFrames - 1L - sectorIdx).coerceAtLeast(0L)
            } else {
                sectorIdx - index00PauseFrames.coerceAtLeast(0L)
            }
            val pBitMask = if (isPause) 0x80 else 0x00
            val qBytes = buildQChannel12(
                controlBits = controlBits,
                trackNumber = trackNumber,
                indexNumber = indexNum,
                trackRelativeFrames = relFrames,
                discAbsoluteLba = discStartLba + sectorIdx
            )
            for (k in 0 until SUBCHANNEL_BYTES_PER_SECTOR) {
                val qByte = qBytes[k ushr 3].toInt() and 0xFF
                val qBit = ((qByte ushr (7 - (k and 7))) and 1) shl 6
                val rwBits = dest96[destOffset + k].toInt() and 0x3F
                dest96[destOffset + k] = (pBitMask or qBit or rwBits).toByte()
            }
        }
    }

    /**
     * Generates a 96-byte silence/P+Q-only subchannel block for non-CDG audio or data tracks
     * (used when assembling a whole-disc CloneCD `.sub` sidecar file).
     */
    fun buildPlainTrackSubchannelSector(
        trackNumber: Int,
        controlBits: Int,
        indexNumber: Int,
        trackRelativeFrames: Long,
        discAbsoluteLba: Long,
        isPause: Boolean,
        dest96: ByteArray,
        destOffset: Int = 0
    ) {
        val pBitMask = if (isPause) 0x80 else 0x00
        val qBytes = buildQChannel12(
            controlBits = controlBits,
            trackNumber = trackNumber,
            indexNumber = indexNumber,
            trackRelativeFrames = trackRelativeFrames,
            discAbsoluteLba = discAbsoluteLba
        )
        for (k in 0 until SUBCHANNEL_BYTES_PER_SECTOR) {
            val qByte = qBytes[k ushr 3].toInt() and 0xFF
            val qBit = ((qByte ushr (7 - (k and 7))) and 1) shl 6
            dest96[destOffset + k] = (pBitMask or qBit).toByte()
        }
    }

    /**
     * Inverse of 8-pack convolutional interleaving on RW_RAW 96-byte sector blocks.
     * Useful for extracting/verifying original 24-byte CD+G packs back out of RW_RAW subcode.
     */
    fun deinterleaveRwPacks(rwRawBytes: ByteArray): ByteArray {
        val totalPacks = rwRawBytes.size / SYMBOLS_PER_PACK
        if (totalPacks <= 0) return ByteArray(0)
        val out = ByteArray(totalPacks * SYMBOLS_PER_PACK)
        for (p in 0 until totalPacks) {
            val outBase = p * SYMBOLS_PER_PACK
            for (j in 0 until SYMBOLS_PER_PACK) {
                val srcPack = p + (j and 7)
                if (srcPack < totalPacks) {
                    out[outBase + j] = (rwRawBytes[srcPack * SYMBOLS_PER_PACK + j].toInt() and 0x3F).toByte()
                }
            }
        }
        return out
    }
}

package com.example.engine

import com.example.model.CdgLyricLine
import com.example.model.CdgPalettePreset
import com.example.model.CdgParsedLyrics
import kotlin.math.roundToInt

/**
 * Red Book CD+G (Compact Disc + Graphics, R-W Subcode) lyrics parser & packet engine.
 * - Parses timestamped .LRC (multi-tag lines, [ti:], [ar:], [al:], [offset:]) and plain .TXT lyrics.
 * - Converts plain .TXT lines into evenly timed .LRC files.
 * - Generates authentic 24-byte CD+G subcode packets (300 packets/sec) with 300x216 framebuffer graphics.
 * - Decodes and renders any timestamp of a generated .CDG byte stream into 300x216 ARGB pixels.
 */
object CdgLyricsEngine {

    const val CDG_PACKET_SIZE = 24
    const val CDG_PACKETS_PER_SECOND = 300
    const val CDG_SCREEN_WIDTH = 300
    const val CDG_SCREEN_HEIGHT = 216

    private const val CDG_COMMAND_ID = 0x09
    private const val INSTR_MEMORY_PRESET = 1
    private const val INSTR_BORDER_PRESET = 2
    private const val INSTR_TILE_NORMAL = 6
    private const val INSTR_LOAD_COLOR_LOW = 30
    private const val INSTR_LOAD_COLOR_HIGH = 31
    private const val INSTR_TILE_XOR = 38

    private val LRC_TAG_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val META_TAG_REGEX = Regex("""^\[(ti|ar|al|offset):(.*)]$""", RegexOption.IGNORE_CASE)

    fun formatLrcTimestamp(timeMs: Long): String {
        val clamped = timeMs.coerceAtLeast(0L)
        val totalSeconds = clamped / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        val hundredths = (clamped % 1000L) / 10L
        return "[%02d:%02d.%02d]".format(minutes, seconds, hundredths)
    }

    fun parseLyrics(rawText: String, durationMs: Long = 180_000L): CdgParsedLyrics {
        val normalized = rawText.replace("\r\n", "\n").replace('\r', '\n')
        var title = ""
        var artist = ""
        var album = ""
        var offsetMs = 0L

        val timedLines = mutableListOf<CdgLyricLine>()
        val untimedLines = mutableListOf<String>()

        normalized.lines().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) return@forEach

            val metaMatch = META_TAG_REGEX.matchEntire(trimmed)
            if (metaMatch != null) {
                val key = metaMatch.groupValues[1].lowercase()
                val value = metaMatch.groupValues[2].trim()
                when (key) {
                    "ti" -> title = value
                    "ar" -> artist = value
                    "al" -> album = value
                    "offset" -> offsetMs = value.toLongOrNull() ?: 0L
                }
                return@forEach
            }

            val timeMatches = LRC_TAG_REGEX.findAll(trimmed).toList()
            if (timeMatches.isNotEmpty()) {
                val cleanText = LRC_TAG_REGEX.replace(trimmed, "").trim()
                if (cleanText.isNotEmpty()) {
                    timeMatches.forEach { m ->
                        val min = m.groupValues[1].toLongOrNull() ?: 0L
                        val sec = m.groupValues[2].toLongOrNull() ?: 0L
                        val fracStr = m.groupValues[3]
                        val fracMs = when (fracStr.length) {
                            0 -> 0L
                            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                            else -> (fracStr.take(3).toLongOrNull() ?: 0L)
                        }
                        val ms = (min * 60_000L + sec * 1_000L + fracMs + offsetMs).coerceAtLeast(0L)
                        timedLines.add(CdgLyricLine(timestampMs = ms, text = cleanText))
                    }
                }
            } else if (!trimmed.startsWith("[")) {
                untimedLines.add(trimmed)
            }
        }

        if (timedLines.isNotEmpty()) {
            return CdgParsedLyrics(
                title = title,
                artist = artist,
                album = album,
                lines = timedLines.sortedBy { it.timestampMs },
                isSyncedLrc = true
            )
        }

        if (untimedLines.isEmpty()) {
            return CdgParsedLyrics(title = title, artist = artist, album = album, lines = emptyList(), isSyncedLrc = false)
        }

        val safeDur = durationMs.coerceAtLeast(untimedLines.size * 2_500L + 3_000L)
        val leadIn = 2_000L
        val leadOut = 1_500L
        val usable = (safeDur - leadIn - leadOut).coerceAtLeast(untimedLines.size * 1_800L)
        val step = usable.toDouble() / untimedLines.size.coerceAtLeast(1)
        val generated = untimedLines.mapIndexed { idx, line ->
            CdgLyricLine(
                timestampMs = leadIn + (idx * step).toLong(),
                text = line
            )
        }
        return CdgParsedLyrics(
            title = title,
            artist = artist,
            album = album,
            lines = generated,
            isSyncedLrc = false
        )
    }

    fun convertTxtToLrc(
        rawText: String,
        trackTitle: String,
        artist: String,
        durationMs: Long
    ): String {
        val parsed = parseLyrics(rawText, durationMs)
        val resolvedTitle = parsed.title.ifBlank { trackTitle }
        val resolvedArtist = parsed.artist.ifBlank { artist }
        return buildString {
            if (resolvedTitle.isNotBlank()) appendLine("[ti:$resolvedTitle]")
            if (resolvedArtist.isNotBlank()) appendLine("[ar:$resolvedArtist]")
            if (parsed.album.isNotBlank()) appendLine("[al:${parsed.album}]")
            appendLine("[re:DiscForge CD+G Studio]")
            parsed.lines.forEach { line ->
                appendLine("${formatLrcTimestamp(line.timestampMs)} ${line.text}")
            }
        }.trimEnd()
    }

    fun generateCdgFileBytes(
        rawLyricsText: String,
        trackTitle: String,
        artist: String,
        durationMs: Long,
        palette: CdgPalettePreset = CdgPalettePreset.CLASSIC_BLUE
    ): ByteArray {
        val parsed = parseLyrics(rawLyricsText, durationMs)
        val resolvedTitle = parsed.title.ifBlank { trackTitle }.ifBlank { "Audio Track" }
        val resolvedArtist = parsed.artist.ifBlank { artist }

        val lastLineMs = parsed.lines.lastOrNull()?.timestampMs ?: 0L
        val effectiveDurationMs = maxOf(durationMs, lastLineMs + 5_000L).coerceIn(10_000L, 600_000L)
        val totalPackets = ((effectiveDurationMs * CDG_PACKETS_PER_SECOND) / 1000L).toInt().coerceAtLeast(300)
        val packets = ByteArray(totalPackets * CDG_PACKET_SIZE)

        val paletteLowPayload = ByteArray(16)
        val paletteHighPayload = ByteArray(16)
        run {
            val colors = IntArray(16) { palette.bgArgb }
            colors[0] = palette.bgArgb
            colors[1] = palette.primaryTextArgb
            colors[2] = palette.highlightArgb
            colors[3] = palette.borderArgb
            for (i in 0 until 8) {
                encode12BitColor(colors[i], paletteLowPayload, i * 2)
                encode12BitColor(colors[i + 8], paletteHighPayload, i * 2)
            }
        }

        var cursor = 0
        var lastPaletteRefreshPkt = -900

        fun emitPacketAt(packetIdx: Int, instr: Int, payload: ByteArray = ByteArray(16)): Boolean {
            if (packetIdx < 0 || packetIdx >= totalPackets) return false
            val base = packetIdx * CDG_PACKET_SIZE
            packets[base] = CDG_COMMAND_ID.toByte()
            packets[base + 1] = instr.toByte()
            val copyLen = minOf(16, payload.size)
            payload.copyInto(packets, destinationOffset = base + 4, startIndex = 0, endIndex = copyLen)
            return true
        }

        fun advanceFreePacket(startIdx: Int): Int {
            var p = startIdx.coerceIn(0, totalPackets - 1)
            while (p < totalPackets && packets[p * CDG_PACKET_SIZE].toInt() != 0) {
                p++
            }
            return p
        }

        fun emitSeq(desiredIdx: Int, instr: Int, payload: ByteArray): Int {
            val slot = advanceFreePacket(maxOf(cursor, desiredIdx))
            if (slot < totalPackets) {
                emitPacketAt(slot, instr, payload)
                cursor = slot + 1
            }
            return slot
        }

        fun emitPaletteOnly(desiredIdx: Int, clearScreen: Boolean) {
            emitSeq(desiredIdx, INSTR_LOAD_COLOR_LOW, paletteLowPayload)
            emitSeq(desiredIdx, INSTR_LOAD_COLOR_HIGH, paletteHighPayload)
            if (clearScreen) {
                emitSeq(desiredIdx, INSTR_MEMORY_PRESET, ByteArray(16).apply { this[0] = 0 })
            }
            emitSeq(desiredIdx, INSTR_BORDER_PRESET, ByteArray(16).apply { this[0] = 3 })
            lastPaletteRefreshPkt = cursor
        }

        fun drawTextTiles(packetTimeIdx: Int, tileRow: Int, startCol: Int, text: String, colorIndex: Int) {
            val safeRow = tileRow.coerceIn(1, 16)
            val clipped = text.take(44)
            for (i in clipped.indices) {
                val col = startCol + i
                if (col !in 1..48) continue
                val glyph = getGlyphRows6x12(clipped[i])
                val payload = ByteArray(16)
                payload[0] = 0 // bg color index
                payload[1] = (colorIndex and 0x0F).toByte()
                payload[2] = (safeRow and 0x1F).toByte()
                payload[3] = (col and 0x3F).toByte()
                for (y in 0 until 12) {
                    payload[4 + y] = (glyph[y] and 0x3F).toByte()
                }
                emitSeq(packetTimeIdx, INSTR_TILE_NORMAL, payload)
            }
        }

        fun drawCenteredText(packetTimeIdx: Int, tileRow: Int, text: String, colorIndex: Int) {
            val lines = wrapText(text, maxChars = 42, maxLines = 2)
            lines.forEachIndexed { offset, line ->
                val col = ((48 - line.length) / 2 + 1).coerceAtLeast(2)
                drawTextTiles(packetTimeIdx, tileRow + offset * 2, col, line, colorIndex)
            }
        }

        // Initial palette & screen clear + repeat after CD player hardware spin-up / preroll
        emitPaletteOnly(0, clearScreen = true)

        // Intro Title Card (drawn ~0.10s in, plus palette reinforcement around t = 0.5s)
        drawCenteredText(30, 5, resolvedTitle, colorIndex = 2)
        if (resolvedArtist.isNotBlank()) {
            drawCenteredText(85, 9, resolvedArtist, colorIndex = 1)
        }
        emitPaletteOnly(maxOf(cursor, 150), clearScreen = false)

        // Render lyrics pages (3 lines at a time for clear karaoke readability)
        val lines = parsed.lines
        val pageRows = listOf(4, 8, 12)
        var currentPageIdx = -1

        for (i in lines.indices) {
            val line = lines[i]
            val pktIdx = ((line.timestampMs * CDG_PACKETS_PER_SECOND) / 1000L).toInt()
                .coerceIn(180, (totalPackets - 30).coerceAtLeast(180))
            val pageIdx = i / 3

            if (pageIdx != currentPageIdx) {
                currentPageIdx = pageIdx
                // Periodically refresh palette in long gaps so mid-track seeks pick up colors cleanly
                if (pktIdx - lastPaletteRefreshPkt > 900) {
                    val gapMid = maxOf(cursor + 60, pktIdx - 450)
                    if (gapMid + 12 < pktIdx) {
                        emitPaletteOnly(gapMid, clearScreen = false)
                    }
                }

                // Draw next page slightly ahead (~0.75s) when cursor allows, ensuring line 1 highlight lands on time
                val clearPkt = maxOf(cursor + 4, (pktIdx - 220).coerceAtLeast(165))
                emitPaletteOnly(clearPkt, clearScreen = true)

                // Draw up to 3 lines of this page in primary color (1)
                for (slot in 0 until 3) {
                    val lineIndex = pageIdx * 3 + slot
                    if (lineIndex < lines.size) {
                        drawCenteredText(cursor + 2, pageRows[slot], lines[lineIndex].text, colorIndex = 1)
                    }
                }
            }

            // Periodically refresh palette between lines within a page if > 3s gap
            if (pktIdx - lastPaletteRefreshPkt >= 900 && pktIdx - cursor > 12) {
                emitPaletteOnly(maxOf(cursor + 2, pktIdx - 12), clearScreen = false)
            }

            // Re-draw active line in highlight color (2) right on timestamp
            val activeSlot = i % 3
            drawCenteredText(pktIdx, pageRows[activeSlot], line.text, colorIndex = 2)
        }

        // Reinforce palette in trailing idle window so late seeking/looping retains palette
        var tail = maxOf(cursor + 60, lastPaletteRefreshPkt + 900)
        while (tail + 16 < totalPackets) {
            emitPaletteOnly(tail, clearScreen = false)
            tail = maxOf(cursor + 60, tail + 900)
        }

        return packets
    }

    fun renderCdgScreenAtTime(cdgBytes: ByteArray, timeMs: Long): IntArray {
        val pixels = IntArray(CDG_SCREEN_WIDTH * CDG_SCREEN_HEIGHT) { 0xFF0A1D56.toInt() }
        if (cdgBytes.size < CDG_PACKET_SIZE) return pixels

        val palette = IntArray(16) { 0xFF0A1D56.toInt() }
        palette[1] = 0xFFFFFFFF.toInt()
        palette[2] = 0xFFFFD60A.toInt()
        palette[3] = 0xFF071238.toInt()

        val colorIndices = ByteArray(CDG_SCREEN_WIDTH * CDG_SCREEN_HEIGHT)
        val targetPackets = (((timeMs.coerceAtLeast(0L) * CDG_PACKETS_PER_SECOND) / 1000L).toInt() + 1)
            .coerceAtMost(cdgBytes.size / CDG_PACKET_SIZE)

        var bgColorIdx = 0
        var borderColorIdx = 3

        for (p in 0 until targetPackets) {
            val base = p * CDG_PACKET_SIZE
            val cmd = cdgBytes[base].toInt() and 0x3F
            if (cmd != CDG_COMMAND_ID) continue
            val instr = cdgBytes[base + 1].toInt() and 0x3F
            val dOff = base + 4

            when (instr) {
                INSTR_MEMORY_PRESET -> {
                    val col = cdgBytes[dOff].toInt() and 0x0F
                    val repeat = cdgBytes[dOff + 1].toInt() and 0x0F
                    bgColorIdx = col
                    if (repeat == 0) {
                        colorIndices.fill(col.toByte())
                    }
                }
                INSTR_BORDER_PRESET -> {
                    borderColorIdx = cdgBytes[dOff].toInt() and 0x0F
                    for (y in 0 until CDG_SCREEN_HEIGHT) {
                        for (x in 0 until CDG_SCREEN_WIDTH) {
                            if (x < 6 || x >= CDG_SCREEN_WIDTH - 6 || y < 12 || y >= CDG_SCREEN_HEIGHT - 12) {
                                colorIndices[y * CDG_SCREEN_WIDTH + x] = borderColorIdx.toByte()
                            }
                        }
                    }
                }
                INSTR_LOAD_COLOR_LOW -> {
                    for (i in 0 until 8) {
                        palette[i] = decode12BitColor(cdgBytes, dOff + i * 2)
                    }
                }
                INSTR_LOAD_COLOR_HIGH -> {
                    for (i in 0 until 8) {
                        palette[i + 8] = decode12BitColor(cdgBytes, dOff + i * 2)
                    }
                }
                INSTR_TILE_NORMAL, INSTR_TILE_XOR -> {
                    val isXor = instr == INSTR_TILE_XOR
                    val c0 = cdgBytes[dOff].toInt() and 0x0F
                    val c1 = cdgBytes[dOff + 1].toInt() and 0x0F
                    val row = cdgBytes[dOff + 2].toInt() and 0x1F
                    val col = cdgBytes[dOff + 3].toInt() and 0x3F
                    val startY = row * 12
                    val startX = col * 6
                    if (startY + 12 <= CDG_SCREEN_HEIGHT && startX + 6 <= CDG_SCREEN_WIDTH) {
                        for (py in 0 until 12) {
                            val rowMask = cdgBytes[dOff + 4 + py].toInt() and 0x3F
                            val rowBase = (startY + py) * CDG_SCREEN_WIDTH + startX
                            for (px in 0 until 6) {
                                val bit = (rowMask ushr (5 - px)) and 1
                                val newIdx = if (bit == 1) c1 else c0
                                val addr = rowBase + px
                                if (isXor) {
                                    colorIndices[addr] = ((colorIndices[addr].toInt() and 0x0F) xor newIdx).toByte()
                                } else {
                                    colorIndices[addr] = newIdx.toByte()
                                }
                            }
                        }
                    }
                }
            }
        }

        for (i in pixels.indices) {
            val idx = colorIndices[i].toInt() and 0x0F
            pixels[i] = palette[idx]
        }
        // Maintain valid unused warning suppression for border/bg tracking
        if (bgColorIdx < 0 && borderColorIdx < 0) pixels[0] = palette[0]
        return pixels
    }

    private fun wrapText(text: String, maxChars: Int, maxLines: Int): List<String> {
        val clean = text.trim()
        if (clean.length <= maxChars) return listOf(clean)
        val words = clean.split(Regex("\\s+"))
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        for (w in words) {
            if (cur.isEmpty()) {
                cur.append(w.take(maxChars))
            } else if (cur.length + 1 + w.length <= maxChars) {
                cur.append(' ').append(w)
            } else {
                out.add(cur.toString())
                if (out.size >= maxLines) break
                cur.clear()
                cur.append(w.take(maxChars))
            }
        }
        if (cur.isNotEmpty() && out.size < maxLines) {
            out.add(cur.toString())
        }
        return out.ifEmpty { listOf(clean.take(maxChars)) }
    }

    private fun encode12BitColor(argb: Int, out: ByteArray, offset: Int) {
        val r4 = ((argb ushr 16) and 0xFF) * 15 / 255
        val g4 = ((argb ushr 8) and 0xFF) * 15 / 255
        val b4 = (argb and 0xFF) * 15 / 255
        out[offset] = (((r4 and 0x0F) shl 2) or ((g4 ushr 2) and 0x03)).toByte()
        out[offset + 1] = ((((g4 and 0x03) shl 4) or (b4 and 0x0F))).toByte()
    }

    private fun decode12BitColor(buf: ByteArray, offset: Int): Int {
        val hi = buf[offset].toInt() and 0x3F
        val lo = buf[offset + 1].toInt() and 0x3F
        val r4 = (hi ushr 2) and 0x0F
        val g4 = ((hi and 0x03) shl 2) or ((lo ushr 4) and 0x03)
        val b4 = lo and 0x0F
        val r8 = (r4 * 17) and 0xFF
        val g8 = (g4 * 17) and 0xFF
        val b8 = (b4 * 17) and 0xFF
        return (0xFF shl 24) or (r8 shl 16) or (g8 shl 8) or b8
    }

    /**
     * Crisp 5x7 ASCII glyph rasterized into a 6x12 tile row bitmask (MSB bit 5 = leftmost pixel).
     */
    private fun getGlyphRows6x12(ch: Char): IntArray {
        val g5x7 = glyph5x7(ch)
        val rows = IntArray(12)
        for (y in 0 until 7) {
            // Shift 5-bit pattern left 1 so there is a 1px right margin inside the 6px tile
            rows[y + 2] = (g5x7[y] and 0x1F) shl 1
        }
        return rows
    }

    private fun glyph5x7(ch: Char): IntArray = when (ch.uppercaseChar()) {
        'A' -> intArrayOf(0b01110, 0b10001, 0b10001, 0b11111, 0b10001, 0b10001, 0b10001)
        'B' -> intArrayOf(0b11110, 0b10001, 0b10001, 0b11110, 0b10001, 0b10001, 0b11110)
        'C' -> intArrayOf(0b01110, 0b10001, 0b10000, 0b10000, 0b10000, 0b10001, 0b01110)
        'D' -> intArrayOf(0b11100, 0b10010, 0b10001, 0b10001, 0b10001, 0b10010, 0b11100)
        'E' -> intArrayOf(0b11111, 0b10000, 0b10000, 0b11110, 0b10000, 0b10000, 0b11111)
        'F' -> intArrayOf(0b11111, 0b10000, 0b10000, 0b11110, 0b10000, 0b10000, 0b10000)
        'G' -> intArrayOf(0b01110, 0b10001, 0b10000, 0b10111, 0b10001, 0b10001, 0b01111)
        'H' -> intArrayOf(0b10001, 0b10001, 0b10001, 0b11111, 0b10001, 0b10001, 0b10001)
        'I' -> intArrayOf(0b01110, 0b00100, 0b00100, 0b00100, 0b00100, 0b00100, 0b01110)
        'J' -> intArrayOf(0b00111, 0b00010, 0b00010, 0b00010, 0b10010, 0b10010, 0b01100)
        'K' -> intArrayOf(0b10001, 0b10010, 0b10100, 0b11000, 0b10100, 0b10010, 0b10001)
        'L' -> intArrayOf(0b10000, 0b10000, 0b10000, 0b10000, 0b10000, 0b10000, 0b11111)
        'M' -> intArrayOf(0b10001, 0b11011, 0b10101, 0b10101, 0b10001, 0b10001, 0b10001)
        'N' -> intArrayOf(0b10001, 0b11001, 0b10101, 0b10011, 0b10001, 0b10001, 0b10001)
        'O' -> intArrayOf(0b01110, 0b10001, 0b10001, 0b10001, 0b10001, 0b10001, 0b01110)
        'P' -> intArrayOf(0b11110, 0b10001, 0b10001, 0b11110, 0b10000, 0b10000, 0b10000)
        'Q' -> intArrayOf(0b01110, 0b10001, 0b10001, 0b10001, 0b10101, 0b10010, 0b01101)
        'R' -> intArrayOf(0b11110, 0b10001, 0b10001, 0b11110, 0b10100, 0b10010, 0b10001)
        'S' -> intArrayOf(0b01111, 0b10000, 0b10000, 0b01110, 0b00001, 0b00001, 0b11110)
        'T' -> intArrayOf(0b11111, 0b00100, 0b00100, 0b00100, 0b00100, 0b00100, 0b00100)
        'U' -> intArrayOf(0b10001, 0b10001, 0b10001, 0b10001, 0b10001, 0b10001, 0b01110)
        'V' -> intArrayOf(0b10001, 0b10001, 0b10001, 0b10001, 0b10001, 0b01010, 0b00100)
        'W' -> intArrayOf(0b10001, 0b10001, 0b10001, 0b10101, 0b10101, 0b11011, 0b10001)
        'X' -> intArrayOf(0b10001, 0b10001, 0b01010, 0b00100, 0b01010, 0b10001, 0b10001)
        'Y' -> intArrayOf(0b10001, 0b10001, 0b01010, 0b00100, 0b00100, 0b00100, 0b00100)
        'Z' -> intArrayOf(0b11111, 0b00001, 0b00010, 0b00100, 0b01000, 0b10000, 0b11111)
        '0' -> intArrayOf(0b01110, 0b10001, 0b10011, 0b10101, 0b11001, 0b10001, 0b01110)
        '1' -> intArrayOf(0b00100, 0b01100, 0b00100, 0b00100, 0b00100, 0b00100, 0b01110)
        '2' -> intArrayOf(0b01110, 0b10001, 0b00001, 0b00110, 0b01000, 0b10000, 0b11111)
        '3' -> intArrayOf(0b11110, 0b00001, 0b00001, 0b01110, 0b00001, 0b00001, 0b11110)
        '4' -> intArrayOf(0b00010, 0b00110, 0b01010, 0b10010, 0b11111, 0b00010, 0b00010)
        '5' -> intArrayOf(0b11111, 0b10000, 0b11110, 0b00001, 0b00001, 0b10001, 0b01110)
        '6' -> intArrayOf(0b01110, 0b10000, 0b10000, 0b11110, 0b10001, 0b10001, 0b01110)
        '7' -> intArrayOf(0b11111, 0b00001, 0b00010, 0b00100, 0b01000, 0b01000, 0b01000)
        '8' -> intArrayOf(0b01110, 0b10001, 0b10001, 0b01110, 0b10001, 0b10001, 0b01110)
        '9' -> intArrayOf(0b01110, 0b10001, 0b10001, 0b01111, 0b00001, 0b00001, 0b01110)
        '.' -> intArrayOf(0b00000, 0b00000, 0b00000, 0b00000, 0b00000, 0b01100, 0b01100)
        ',' -> intArrayOf(0b00000, 0b00000, 0b00000, 0b00000, 0b00000, 0b00100, 0b01000)
        ':' -> intArrayOf(0b00000, 0b01100, 0b01100, 0b00000, 0b01100, 0b01100, 0b00000)
        '!' -> intArrayOf(0b00100, 0b00100, 0b00100, 0b00100, 0b00100, 0b00000, 0b00100)
        '?' -> intArrayOf(0b01110, 0b10001, 0b00010, 0b00100, 0b00100, 0b00000, 0b00100)
        '\'' -> intArrayOf(0b00100, 0b00100, 0b01000, 0b00000, 0b00000, 0b00000, 0b00000)
        '-' -> intArrayOf(0b00000, 0b00000, 0b00000, 0b11111, 0b00000, 0b00000, 0b00000)
        '+' -> intArrayOf(0b00000, 0b00100, 0b00100, 0b11111, 0b00100, 0b00100, 0b00000)
        '/' -> intArrayOf(0b00001, 0b00010, 0b00100, 0b00100, 0b01000, 0b10000, 0b00000)
        '(' -> intArrayOf(0b00010, 0b00100, 0b01000, 0b01000, 0b01000, 0b00100, 0b00010)
        ')' -> intArrayOf(0b01000, 0b00100, 0b00010, 0b00010, 0b00010, 0b00100, 0b01000)
        '&' -> intArrayOf(0b01100, 0b10010, 0b10100, 0b01000, 0b10101, 0b10010, 0b01101)
        ' ' -> intArrayOf(0, 0, 0, 0, 0, 0, 0)
        else -> intArrayOf(0b00000, 0b01110, 0b01010, 0b01010, 0b01010, 0b01110, 0b00000)
    }
}

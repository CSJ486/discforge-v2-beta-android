package com.example.engine

import com.example.model.InspectedDiscEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.CRC32

/**
 * Represents one INDEX line inside a CUE track (e.g., INDEX 00 00:00:00 or INDEX 01 00:02:00).
 */
data class CueIndexPoint(
    val indexNumber: Int,
    val localLba: Long
)

/**
 * Detailed track definition parsed from a CUE sheet (single-BIN or multi-BIN),
 * preserving all subcode metadata, flags, pregaps, postgaps, and index points.
 */
data class MergeCueTrackSpec(
    val trackNumber: Int,
    val mode: String, // e.g. MODE1/2352, MODE2/2352, AUDIO, MODE1/2048
    val sectorSize: Int,
    val fileIndex: Int,
    val sourceBinFilename: String,
    val title: String? = null,
    val performer: String? = null,
    val songwriter: String? = null,
    val isrc: String? = null,
    val flags: List<String> = emptyList(),
    val pregapMsf: String? = null,
    val postgapMsf: String? = null,
    val indices: List<CueIndexPoint> = listOf(CueIndexPoint(1, 0L))
)

/**
 * One FILE "..." BINARY entry from a multi-BIN CUE sheet.
 */
data class MergeCueFileBlock(
    val fileIndex: Int,
    val expectedFilename: String,
    val fileType: String = "BINARY",
    val tracks: List<MergeCueTrackSpec>
)

/**
 * Parsed multi-BIN CUE sheet preserving disc-level headers (REM, CATALOG, TITLE, PERFORMER, SONGWRITER)
 * and every FILE block with its tracks.
 */
data class ParsedMultiBinCue(
    val remLines: List<String> = emptyList(),
    val catalog: String? = null,
    val discTitle: String? = null,
    val discPerformer: String? = null,
    val discSongwriter: String? = null,
    val fileBlocks: List<MergeCueFileBlock> = emptyList()
) {
    val totalTrackCount: Int get() = fileBlocks.sumOf { it.tracks.size }
    val isMultiBin: Boolean get() = fileBlocks.size > 1
}

/**
 * One concrete BIN input bound to a file block for merging into a single BIN.
 */
data class MergeBinInput(
    val filename: String,
    val sizeBytes: Long,
    val tracks: List<MergeCueTrackSpec>,
    val openStream: () -> InputStream
)

/**
 * Result of merging multiple .BIN files into a single .BIN + single-FILE .CUE sheet.
 */
data class MultiBinMergeReport(
    val mergedBinFilename: String,
    val mergedCueFilename: String?,
    val sourceBinCount: Int,
    val trackCount: Int,
    val totalBytes: Long,
    val totalSectors: Long,
    val generatedCueText: String,
    val crc32Hex: String,
    val sha1Hex: String,
    val elapsedMs: Long
)

/**
 * Result of quick in-app inspection & hashing of a single file inside an optical disc image.
 */
data class ExplorerEntryInspection(
    val entryPath: String,
    val entryName: String,
    val sizeBytes: Long,
    val extentLba: Long,
    val isLikelyText: Boolean,
    val textPreview: String,
    val hexDumpPreview: String,
    val previewByteCount: Int,
    val truncated: Boolean,
    val crc32Hex: String? = null,
    val md5Hex: String? = null,
    val sha256Hex: String? = null
)

/**
 * Engine for:
 * 1) Redump-compatible Multi-BIN -> Single BIN + Single-FILE CUE merging (binmerge algorithm)
 * 2) CUE Sheet Generator (auto-detecting sector mode from BIN/IMG/ISO) & CUE Path Repair
 * 3) Disc Explorer quick file preview (text + hex dump) and on-demand per-file hashing
 */
object BinCueMergeEngine {

    private const val STREAM_BUFFER_BYTES = 131_072
    private const val PREVIEW_MAX_TEXT_BYTES = 32_768
    private const val PREVIEW_MAX_HEX_BYTES = 2_048

    private val CD_SYNC_HEADER = byteArrayOf(
        0x00, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(),
        0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(),
        0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x00
    )

    private val QUOTED_REGEX = Regex("\"([^\"]*)\"")
    private val MSF_REGEX = Regex("""(\d{1,3}):(\d{2}):(\d{2})""")

    fun parseMultiBinCueForMerge(cueText: String): ParsedMultiBinCue {
        val normalized = cueText.removePrefix("\uFEFF")
        val remLines = mutableListOf<String>()
        var catalog: String? = null
        var discTitle: String? = null
        var discPerformer: String? = null
        var discSongwriter: String? = null

        data class MutableTrack(
            val trackNumber: Int,
            val mode: String,
            val sectorSize: Int,
            val fileIndex: Int,
            val sourceBinFilename: String,
            var title: String? = null,
            var performer: String? = null,
            var songwriter: String? = null,
            var isrc: String? = null,
            val flags: MutableList<String> = mutableListOf(),
            var pregapMsf: String? = null,
            var postgapMsf: String? = null,
            val indices: MutableList<CueIndexPoint> = mutableListOf()
        )

        data class MutableFileBlock(
            val fileIndex: Int,
            val expectedFilename: String,
            val fileType: String,
            val tracks: MutableList<MutableTrack> = mutableListOf()
        )

        val blocks = mutableListOf<MutableFileBlock>()
        var currentBlock: MutableFileBlock? = null
        var currentTrack: MutableTrack? = null

        for (rawLine in normalized.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            val upper = line.uppercase(Locale.US)
            when {
                upper.startsWith("REM ") || upper == "REM" -> {
                    if (currentBlock == null && currentTrack == null) {
                        remLines += line
                    }
                }
                upper.startsWith("CATALOG ") -> {
                    if (currentTrack == null) {
                        catalog = line.substringAfter(' ').trim()
                    }
                }
                upper.startsWith("FILE ") -> {
                    val quoted = QUOTED_REGEX.find(line)?.groupValues?.get(1)
                    val afterFile = line.substring(5).trim()
                    val rawPath = quoted ?: afterFile.substringBeforeLast(' ', afterFile).trim()
                    val fileType = if (quoted != null) {
                        line.substringAfterLast('"').trim().ifBlank { "BINARY" }
                    } else {
                        afterFile.substringAfterLast(' ', "BINARY").trim().ifBlank { "BINARY" }
                    }
                    val cleanName = rawPath.substringAfterLast('/').substringAfterLast('\\').trim()
                        .ifBlank { "Track_${blocks.size + 1}.bin" }
                    currentBlock = MutableFileBlock(
                        fileIndex = blocks.size,
                        expectedFilename = cleanName,
                        fileType = fileType.uppercase(Locale.US)
                    ).also { blocks += it }
                    currentTrack = null
                }
                upper.startsWith("TRACK ") -> {
                    val blk = currentBlock ?: MutableFileBlock(
                        fileIndex = blocks.size,
                        expectedFilename = "disc.bin",
                        fileType = "BINARY"
                    ).also {
                        blocks += it
                        currentBlock = it
                    }
                    val parts = line.split(Regex("\\s+"))
                    val trackNum = parts.getOrNull(1)?.toIntOrNull()
                        ?: (blocks.sumOf { it.tracks.size } + 1)
                    val mode = parts.getOrNull(2)?.uppercase(Locale.US) ?: "MODE1/2352"
                    val sectorSize = resolveSectorSizeForMode(mode)
                    currentTrack = MutableTrack(
                        trackNumber = trackNum,
                        mode = mode,
                        sectorSize = sectorSize,
                        fileIndex = blk.fileIndex,
                        sourceBinFilename = blk.expectedFilename
                    ).also { blk.tracks += it }
                }
                upper.startsWith("TITLE ") -> {
                    val value = extractCueValue(line)
                    if (currentTrack == null) discTitle = value else currentTrack.title = value
                }
                upper.startsWith("PERFORMER ") -> {
                    val value = extractCueValue(line)
                    if (currentTrack == null) discPerformer = value else currentTrack.performer = value
                }
                upper.startsWith("SONGWRITER ") -> {
                    val value = extractCueValue(line)
                    if (currentTrack == null) discSongwriter = value else currentTrack.songwriter = value
                }
                upper.startsWith("ISRC ") -> {
                    currentTrack?.isrc = line.substringAfter(' ').trim()
                }
                upper.startsWith("FLAGS ") -> {
                    val tokens = line.substringAfter(' ').trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                    currentTrack?.flags?.addAll(tokens)
                }
                upper.startsWith("PREGAP ") -> {
                    currentTrack?.pregapMsf = line.substringAfter(' ').trim()
                }
                upper.startsWith("POSTGAP ") -> {
                    currentTrack?.postgapMsf = line.substringAfter(' ').trim()
                }
                upper.startsWith("INDEX ") -> {
                    val parts = line.split(Regex("\\s+"))
                    val idxNum = parts.getOrNull(1)?.toIntOrNull()
                    val lba = parseMsfToLba(parts.getOrNull(2) ?: "")
                    if (idxNum != null && lba != null && currentTrack != null) {
                        currentTrack.indices += CueIndexPoint(idxNum, lba)
                    }
                }
            }
        }

        val finalBlocks = blocks.map { blk ->
            MergeCueFileBlock(
                fileIndex = blk.fileIndex,
                expectedFilename = blk.expectedFilename,
                fileType = blk.fileType,
                tracks = blk.tracks.map { t ->
                    MergeCueTrackSpec(
                        trackNumber = t.trackNumber,
                        mode = t.mode,
                        sectorSize = t.sectorSize,
                        fileIndex = t.fileIndex,
                        sourceBinFilename = t.sourceBinFilename,
                        title = t.title,
                        performer = t.performer,
                        songwriter = t.songwriter,
                        isrc = t.isrc,
                        flags = t.flags.distinct(),
                        pregapMsf = t.pregapMsf,
                        postgapMsf = t.postgapMsf,
                        indices = if (t.indices.isNotEmpty()) t.indices.sortedBy { it.indexNumber }
                        else listOf(CueIndexPoint(1, 0L))
                    )
                }
            )
        }

        return ParsedMultiBinCue(
            remLines = remLines,
            catalog = catalog,
            discTitle = discTitle,
            discPerformer = discPerformer,
            discSongwriter = discSongwriter,
            fileBlocks = finalBlocks
        )
    }

    /**
     * Auto-detects the most appropriate CUE track mode from the opening bytes of a binary image.
     */
    fun detectTrackModeFromHeader(headerBytes: ByteArray, fileSizeBytes: Long, isFirstTrack: Boolean): String {
        val hasSync = headerBytes.size >= 16 && CD_SYNC_HEADER.indices.all { headerBytes[it] == CD_SYNC_HEADER[it] }
        if (hasSync) {
            val modeByte = headerBytes[15].toInt() and 0xFF
            return when (modeByte) {
                2 -> "MODE2/2352"
                else -> "MODE1/2352"
            }
        }
        val pvdOff = 16 * 2048
        if (headerBytes.size >= pvdOff + 6) {
            val sig = String(headerBytes, pvdOff + 1, 5, StandardCharsets.US_ASCII)
            if (sig == "CD001" || sig == "BEA01") {
                return "MODE1/2048"
            }
        }
        return when {
            !isFirstTrack && fileSizeBytes % 2352L == 0L -> "AUDIO"
            fileSizeBytes % 2352L == 0L -> if (isFirstTrack) "MODE1/2352" else "AUDIO"
            fileSizeBytes % 2048L == 0L -> "MODE1/2048"
            else -> if (isFirstTrack) "MODE1/2352" else "AUDIO"
        }
    }

    /**
     * Builds a preview of the single-FILE .CUE sheet before merging (useful for live UI preview).
     */
    fun buildMergedCueSheetText(
        outputBinFilename: String,
        cueHeader: ParsedMultiBinCue?,
        orderedInputs: List<MergeBinInput>
    ): Pair<String, Long> {
        var cumulativeSectors = 0L
        val sb = StringBuilder()

        cueHeader?.remLines?.forEach { sb.appendLine(it) }
        cueHeader?.catalog?.takeIf { it.isNotBlank() }?.let { sb.appendLine("CATALOG $it") }
        cueHeader?.discTitle?.takeIf { it.isNotBlank() }?.let { sb.appendLine("TITLE \"${escapeCueQuote(it)}\"") }
        cueHeader?.discPerformer?.takeIf { it.isNotBlank() }?.let { sb.appendLine("PERFORMER \"${escapeCueQuote(it)}\"") }
        cueHeader?.discSongwriter?.takeIf { it.isNotBlank() }?.let { sb.appendLine("SONGWRITER \"${escapeCueQuote(it)}\"") }

        sb.appendLine("FILE \"${escapeCueQuote(outputBinFilename)}\" BINARY")

        var nextTrackNo = 1
        orderedInputs.forEach { input ->
            val tracks = if (input.tracks.isNotEmpty()) {
                input.tracks
            } else {
                val mode = if (nextTrackNo == 1) "MODE1/2352" else "AUDIO"
                listOf(
                    MergeCueTrackSpec(
                        trackNumber = nextTrackNo,
                        mode = mode,
                        sectorSize = resolveSectorSizeForMode(mode),
                        fileIndex = 0,
                        sourceBinFilename = input.filename,
                        indices = listOf(CueIndexPoint(1, 0L))
                    )
                )
            }

            val primarySectorSize = tracks.first().sectorSize.coerceAtLeast(1)
            tracks.forEach { t ->
                val effectiveNo = if (t.trackNumber > 0) t.trackNumber else nextTrackNo
                nextTrackNo = maxOf(nextTrackNo + 1, effectiveNo + 1)
                sb.appendLine(String.format(Locale.US, "  TRACK %02d %s", effectiveNo, t.mode))
                t.title?.takeIf { it.isNotBlank() }?.let { sb.appendLine("    TITLE \"${escapeCueQuote(it)}\"") }
                t.performer?.takeIf { it.isNotBlank() }?.let { sb.appendLine("    PERFORMER \"${escapeCueQuote(it)}\"") }
                t.songwriter?.takeIf { it.isNotBlank() }?.let { sb.appendLine("    SONGWRITER \"${escapeCueQuote(it)}\"") }
                t.isrc?.takeIf { it.isNotBlank() }?.let { sb.appendLine("    ISRC $it") }
                if (t.flags.isNotEmpty()) {
                    sb.appendLine("    FLAGS ${t.flags.joinToString(" ")}")
                }
                t.pregapMsf?.takeIf { it.isNotBlank() }?.let { sb.appendLine("    PREGAP $it") }

                val indices = t.indices.ifEmpty { listOf(CueIndexPoint(1, 0L)) }
                indices.forEach { idx ->
                    val mergedLba = cumulativeSectors + idx.localLba
                    sb.appendLine(String.format(Locale.US, "    INDEX %02d %s", idx.indexNumber, formatLbaToMsf(mergedLba)))
                }
                t.postgapMsf?.takeIf { it.isNotBlank() }?.let { sb.appendLine("    POSTGAP $it") }
            }

            val fileSectors = if (input.sizeBytes > 0L) {
                input.sizeBytes / primarySectorSize.toLong()
            } else 0L
            cumulativeSectors += fileSectors
        }

        return sb.toString() to cumulativeSectors
    }

    /**
     * Streams all ordered .BIN files sequentially into a single output .BIN file while
     * simultaneously generating the single-FILE .CUE sheet with recalculated cumulative MSF offsets
     * and computing CRC-32 + SHA-1 hashes.
     */
    suspend fun mergeBinsToSingleBinCue(
        orderedInputs: List<MergeBinInput>,
        outputBinStream: OutputStream,
        outputBinFilename: String,
        outputCueFilename: String?,
        cueHeader: ParsedMultiBinCue? = null,
        onProgress: ((Float, String) -> Unit)? = null
    ): MultiBinMergeReport = withContext(Dispatchers.IO) {
        require(orderedInputs.isNotEmpty()) { "At least one .BIN file is required to merge." }
        val startMs = System.currentTimeMillis()
        val expectedTotalBytes = orderedInputs.sumOf { it.sizeBytes }.coerceAtLeast(1L)

        val crc32 = CRC32()
        val sha1 = MessageDigest.getInstance("SHA-1")
        val buf = ByteArray(STREAM_BUFFER_BYTES)

        val resolvedSizes = LongArray(orderedInputs.size)
        var totalWritten = 0L
        var lastEmit = 0L

        orderedInputs.forEachIndexed { idx, input ->
            currentCoroutineContext().ensureActive()
            onProgress?.invoke(
                (totalWritten.toFloat() / expectedTotalBytes.toFloat()).coerceIn(0f, 0.98f),
                "Merging BIN ${idx + 1}/${orderedInputs.size}: ${input.filename}"
            )
            var fileBytes = 0L
            input.openStream().use { ins ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val n = ins.read(buf)
                    if (n <= 0) break
                    outputBinStream.write(buf, 0, n)
                    crc32.update(buf, 0, n)
                    sha1.update(buf, 0, n)
                    fileBytes += n
                    totalWritten += n
                    val now = System.currentTimeMillis()
                    if (now - lastEmit > 120L) {
                        lastEmit = now
                        val frac = (totalWritten.toFloat() / expectedTotalBytes.toFloat()).coerceIn(0.01f, 0.99f)
                        onProgress?.invoke(
                            frac,
                            "Merging BIN ${idx + 1}/${orderedInputs.size} (${CapacityCalculator.formatBytes(totalWritten)})"
                        )
                    }
                }
            }
            resolvedSizes[idx] = fileBytes
        }
        outputBinStream.flush()

        val sizedInputs = orderedInputs.mapIndexed { idx, item ->
            item.copy(sizeBytes = resolvedSizes[idx])
        }
        val (cueText, totalSectors) = buildMergedCueSheetText(
            outputBinFilename = outputBinFilename,
            cueHeader = cueHeader,
            orderedInputs = sizedInputs
        )
        val totalTracks = sizedInputs.sumOf { it.tracks.size.coerceAtLeast(1) }

        onProgress?.invoke(1.0f, "Merged ${orderedInputs.size} BIN files into $outputBinFilename")
        MultiBinMergeReport(
            mergedBinFilename = outputBinFilename,
            mergedCueFilename = outputCueFilename,
            sourceBinCount = orderedInputs.size,
            trackCount = totalTracks,
            totalBytes = totalWritten,
            totalSectors = totalSectors,
            generatedCueText = cueText,
            crc32Hex = String.format(Locale.US, "%08X", crc32.value),
            sha1Hex = bytesToHexLower(sha1.digest()),
            elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
        )
    }

    // ---------------- Standalone CUE Sheet Generator & Path Repair ----------------

    fun generateCueForBinaryFile(
        binFilename: String,
        trackMode: String
    ): String = buildString {
        appendLine("FILE \"${escapeCueQuote(binFilename)}\" BINARY")
        appendLine("  TRACK 01 ${trackMode.uppercase(Locale.US)}")
        appendLine("    INDEX 01 00:00:00")
    }

    /**
     * Repairs broken absolute paths (e.g., `C:\PSX\Game\Track 1.bin` or `/Users/.../disc.bin`)
     * in any CUE sheet by normalizing every `FILE` directive to clean relative filenames, or
     * optionally replacing a single-FILE target filename.
     */
    fun repairCueSheetPaths(
        rawCueText: String,
        overrideSingleBinFilename: String? = null
    ): Pair<String, Int> {
        val normalized = rawCueText.removePrefix("\uFEFF")
        val lines = normalized.lines()
        val fileLineIndices = lines.indices.filter { lines[it].trim().startsWith("FILE ", ignoreCase = true) }
        val singleFileMode = fileLineIndices.size == 1 && !overrideSingleBinFilename.isNullOrBlank()
        var repairedCount = 0

        val out = buildString {
            lines.forEach { rawLine ->
                val trimmed = rawLine.trim()
                if (trimmed.startsWith("FILE ", ignoreCase = true)) {
                    val quoted = QUOTED_REGEX.find(trimmed)?.groupValues?.get(1)
                    val afterFile = trimmed.substring(5).trim()
                    val oldPath = quoted ?: afterFile.substringBeforeLast(' ', afterFile).trim()
                    val fileType = if (quoted != null) {
                        trimmed.substringAfterLast('"').trim().ifBlank { "BINARY" }
                    } else {
                        afterFile.substringAfterLast(' ', "BINARY").trim().ifBlank { "BINARY" }
                    }
                    val newName = if (singleFileMode) {
                        overrideSingleBinFilename!!.trim()
                    } else {
                        oldPath.substringAfterLast('/').substringAfterLast('\\').trim().ifBlank { oldPath }
                    }
                    if (newName != oldPath) repairedCount++
                    appendLine("FILE \"${escapeCueQuote(newName)}\" ${fileType.uppercase(Locale.US)}")
                } else {
                    appendLine(rawLine)
                }
            }
        }
        return out.trimEnd() + "\n" to repairedCount
    }

    // ---------------- Disc Explorer Quick File Preview & Single-File Hash ----------------

    suspend fun inspectEntryPreview(
        reader: IsoImageReader,
        source: RandomAccessSectorSource,
        entry: InspectedDiscEntry,
        computeHashes: Boolean = false
    ): ExplorerEntryInspection = withContext(Dispatchers.IO) {
        val previewCap = if (computeHashes) Long.MAX_VALUE else PREVIEW_MAX_TEXT_BYTES.toLong()
        val captured = ByteArrayOutputStream(minOf(entry.sizeBytes, PREVIEW_MAX_TEXT_BYTES.toLong()).toInt().coerceAtLeast(64))
        val crc = if (computeHashes) CRC32() else null
        val md5 = if (computeHashes) MessageDigest.getInstance("MD5") else null
        val sha256 = if (computeHashes) MessageDigest.getInstance("SHA-256") else null
        var seenBytes = 0L

        val sink = object : OutputStream() {
            override fun write(b: Int) {
                if (seenBytes < PREVIEW_MAX_TEXT_BYTES) captured.write(b)
                crc?.update(b)
                md5?.update(b.toByte())
                sha256?.update(b.toByte())
                seenBytes++
            }

            override fun write(b: ByteArray, off: Int, len: Int) {
                val room = (PREVIEW_MAX_TEXT_BYTES - seenBytes).coerceAtLeast(0L).toInt()
                if (room > 0) {
                    captured.write(b, off, minOf(len, room))
                }
                crc?.update(b, off, len)
                md5?.update(b, off, len)
                sha256?.update(b, off, len)
                seenBytes += len
            }
        }

        if (computeHashes || entry.sizeBytes <= previewCap) {
            reader.extractEntryToStream(source, entry, sink)
        } else {
            // Read only the first PREVIEW_MAX_TEXT_BYTES directly for ultra-fast preview of large files
            val toRead = minOf(entry.sizeBytes, PREVIEW_MAX_TEXT_BYTES.toLong()).toInt()
            if (entry.inlineData != null) {
                val len = minOf(entry.inlineData.size, toRead)
                captured.write(entry.inlineData, 0, len)
                seenBytes = len.toLong()
            } else {
                val chunkBuf = ByteArray(4096)
                var offset = 0L
                while (offset < toRead) {
                    currentCoroutineContext().ensureActive()
                    val want = minOf(chunkBuf.size, (toRead - offset).toInt())
                    val n = source.readBytesAtLba(entry.extentLba, offset, chunkBuf, want)
                    if (n <= 0) break
                    captured.write(chunkBuf, 0, n)
                    offset += n
                }
                seenBytes = offset
            }
        }

        val bytes = captured.toByteArray()
        val likelyText = isLikelyTextBytes(bytes, entry.name)
        val textPreview = if (likelyText) {
            String(bytes, StandardCharsets.UTF_8)
                .replace("\r\n", "\n")
                .replace('\r', '\n')
        } else {
            ""
        }
        val hexDump = formatHexDump(bytes, minOf(bytes.size, PREVIEW_MAX_HEX_BYTES))

        ExplorerEntryInspection(
            entryPath = entry.path,
            entryName = entry.name,
            sizeBytes = entry.sizeBytes,
            extentLba = entry.extentLba,
            isLikelyText = likelyText,
            textPreview = textPreview,
            hexDumpPreview = hexDump,
            previewByteCount = bytes.size,
            truncated = entry.sizeBytes > bytes.size.toLong(),
            crc32Hex = crc?.let { String.format(Locale.US, "%08X", it.value) },
            md5Hex = md5?.let { bytesToHexLower(it.digest()) },
            sha256Hex = sha256?.let { bytesToHexLower(it.digest()) }
        )
    }

    fun formatHexDump(bytes: ByteArray, maxBytes: Int = bytes.size): String {
        val len = minOf(bytes.size, maxBytes)
        if (len <= 0) return "(0 bytes)"
        val sb = StringBuilder(len * 4)
        var off = 0
        while (off < len) {
            sb.append(String.format(Locale.US, "%06X  ", off))
            for (i in 0 until 16) {
                if (off + i < len) {
                    sb.append(String.format(Locale.US, "%02X ", bytes[off + i].toInt() and 0xFF))
                } else {
                    sb.append("   ")
                }
                if (i == 7) sb.append(' ')
            }
            sb.append(" |")
            for (i in 0 until 16) {
                if (off + i < len) {
                    val v = bytes[off + i].toInt() and 0xFF
                    sb.append(if (v in 0x20..0x7E) v.toChar() else '.')
                }
            }
            sb.appendLine("|")
            off += 16
        }
        return sb.toString().trimEnd()
    }

    fun resolveSectorSizeForMode(mode: String): Int {
        val upper = mode.uppercase(Locale.US)
        return when {
            upper == "CDG" -> 2448
            upper.endsWith("/2048") -> 2048
            upper.endsWith("/2336") -> 2336
            upper.endsWith("/2352") -> 2352
            upper.endsWith("/2448") -> 2448
            upper == "AUDIO" -> 2352
            else -> 2352
        }
    }

    fun parseMsfToLba(msf: String): Long? {
        val m = MSF_REGEX.find(msf.trim()) ?: return null
        val min = m.groupValues[1].toLongOrNull() ?: return null
        val sec = m.groupValues[2].toLongOrNull() ?: return null
        val frm = m.groupValues[3].toLongOrNull() ?: return null
        return min * 60L * 75L + sec * 75L + frm
    }

    fun formatLbaToMsf(lba: Long): String {
        val safe = lba.coerceAtLeast(0L)
        val minutes = safe / (60L * 75L)
        val seconds = (safe / 75L) % 60L
        val frames = safe % 75L
        return String.format(Locale.US, "%02d:%02d:%02d", minutes, seconds, frames)
    }

    private fun extractCueValue(line: String): String {
        return QUOTED_REGEX.find(line)?.groupValues?.get(1) ?: line.substringAfter(' ').trim()
    }

    private fun escapeCueQuote(s: String): String = s.replace("\"", "")

    private fun isLikelyTextBytes(bytes: ByteArray, filename: String): Boolean {
        if (bytes.isEmpty()) return true
        val ext = filename.substringAfterLast('.', "").lowercase(Locale.US)
        val knownTextExts = setOf(
            "txt", "nfo", "diz", "ini", "cfg", "cnf", "conf", "xml", "json", "csv",
            "cue", "toc", "ccd", "m3u", "sfv", "md5", "sha1", "sha256", "log", "md",
            "bat", "cmd", "sh", "inf", "htm", "html", "css", "js", "py", "c", "h", "cpp"
        )
        var nonTextCount = 0
        val sampleLen = minOf(bytes.size, 4096)
        for (i in 0 until sampleLen) {
            val b = bytes[i].toInt() and 0xFF
            if (b == 0) return false
            if (b < 0x09 || (b in 0x0E..0x1F)) nonTextCount++
        }
        return if (ext in knownTextExts) nonTextCount < sampleLen / 10 else nonTextCount < sampleLen / 40
    }

    private fun bytesToHexLower(bytes: ByteArray): String = buildString(bytes.size * 2) {
        for (b in bytes) {
            append(String.format(Locale.US, "%02x", b.toInt() and 0xFF))
        }
    }
}

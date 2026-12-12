package com.example.engine

import com.example.model.DiscTrackDescriptor
import com.example.model.ParsedCueOrCcdSheet
import java.util.Locale

object CcdCueSheetParser {

    fun parseCcd(text: String): ParsedCueOrCcdSheet {
        var version = "3"
        var sessions = 1
        var tocEntries = 0
        var scrambled = false

        var currentSection = ""
        val trackModes = sortedMapOf<Int, Int>()
        val trackIndices = sortedMapOf<Int, Long>()
        val entryModes = mutableMapOf<Int, Pair<Int, Long>>() // point -> (control, plba)

        text.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith(";") || line.startsWith("#")) return@forEach
            if (line.startsWith("[") && line.endsWith("]")) {
                currentSection = line.substring(1, line.length - 1).trim()
                return@forEach
            }
            val eqIdx = line.indexOf('=')
            if (eqIdx <= 0) return@forEach
            val key = line.substring(0, eqIdx).trim()
            val value = line.substring(eqIdx + 1).trim()

            when {
                currentSection.equals("CloneCD", ignoreCase = true) -> {
                    if (key.equals("Version", ignoreCase = true)) version = value
                }
                currentSection.equals("Disc", ignoreCase = true) -> {
                    when {
                        key.equals("Sessions", ignoreCase = true) -> sessions = value.toIntOrNull() ?: 1
                        key.equals("TocEntries", ignoreCase = true) -> tocEntries = value.toIntOrNull() ?: 0
                        key.equals("DataTracksScrambled", ignoreCase = true) -> scrambled = value == "1"
                    }
                }
                currentSection.startsWith("TRACK ", ignoreCase = true) -> {
                    val trackNum = currentSection.substringAfter("TRACK ", "").trim().toIntOrNull() ?: return@forEach
                    when {
                        key.equals("MODE", ignoreCase = true) -> {
                            trackModes[trackNum] = value.toIntOrNull() ?: 1
                        }
                        key.equals("INDEX 1", ignoreCase = true) -> {
                            trackIndices[trackNum] = value.toLongOrNull() ?: 0L
                        }
                        key.equals("INDEX 0", ignoreCase = true) && !trackIndices.containsKey(trackNum) -> {
                            trackIndices[trackNum] = value.toLongOrNull() ?: 0L
                        }
                    }
                }
                currentSection.startsWith("Entry ", ignoreCase = true) -> {
                    val idx = currentSection.substringAfter("Entry ", "").trim().toIntOrNull() ?: return@forEach
                    if (key.equals("PLBA", ignoreCase = true)) {
                        val plba = value.toLongOrNull() ?: 0L
                        val existing = entryModes[idx]
                        entryModes[idx] = (existing?.first ?: 0x14) to plba
                    } else if (key.equals("Control", ignoreCase = true)) {
                        val ctrl = parseHexOrInt(value)
                        val existing = entryModes[idx]
                        entryModes[idx] = ctrl to (existing?.second ?: 0L)
                    }
                }
            }
        }

        val tracks = if (trackModes.isNotEmpty() || trackIndices.isNotEmpty()) {
            val allTrackNums = (trackModes.keys + trackIndices.keys).toSortedSet()
            val ordered = allTrackNums.toList()
            ordered.mapIndexed { idx, trackNum ->
                val modeInt = trackModes[trackNum] ?: 1
                val start = trackIndices[trackNum] ?: 0L
                val nextStart = if (idx + 1 < ordered.size) trackIndices[ordered[idx + 1]] else null
                val frames = if (nextStart != null && nextStart > start) nextStart - start else 0L
                val isAudio = modeInt == 0
                val isMode2 = modeInt == 2
                DiscTrackDescriptor(
                    trackNumber = trackNum,
                    modeLabel = when (modeInt) {
                        0 -> "AUDIO"
                        2 -> "MODE2_RAW"
                        else -> "MODE1_RAW"
                    },
                    sectorSize = 2352,
                    startLba = start,
                    frameCount = frames,
                    controlFlags = if (isAudio) 0x10 else 0x14,
                    isAudio = isAudio,
                    isMode2 = isMode2
                )
            }
        } else {
            listOf(
                DiscTrackDescriptor(
                    trackNumber = 1,
                    modeLabel = "MODE1_RAW",
                    sectorSize = 2352,
                    startLba = 0L,
                    isAudio = false,
                    isMode2 = false
                )
            )
        }

        return ParsedCueOrCcdSheet(
            formatLabel = "CloneCD (.ccd)",
            version = version,
            sessions = sessions,
            tocEntries = tocEntries,
            dataTracksScrambled = scrambled,
            tracks = tracks,
            rawText = text
        )
    }

    fun parseCue(text: String): ParsedCueOrCcdSheet {
        var fileRef: String? = null
        val tracks = mutableListOf<DiscTrackDescriptor>()
        var currentTrackNum: Int? = null
        var currentMode = "MODE1/2352"
        var currentSectorSize = 2352
        var currentIndex0: Long? = null

        text.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("REM", ignoreCase = true)) return@forEach
            val upper = line.uppercase(Locale.US)
            when {
                upper.startsWith("FILE ") -> {
                    val firstQuote = line.indexOf('"')
                    val lastQuote = line.lastIndexOf('"')
                    fileRef = if (firstQuote >= 0 && lastQuote > firstQuote) {
                        line.substring(firstQuote + 1, lastQuote)
                    } else {
                        line.substringAfter("FILE ").substringBeforeLast(' ').trim()
                    }
                }
                upper.startsWith("TRACK ") -> {
                    val parts = line.split(Regex("\\s+"))
                    currentTrackNum = parts.getOrNull(1)?.toIntOrNull()
                    currentMode = parts.getOrNull(2)?.uppercase(Locale.US) ?: "MODE1/2352"
                    currentSectorSize = currentMode.substringAfter('/', "").toIntOrNull() ?: 2352
                    currentIndex0 = null
                }
                upper.startsWith("INDEX ") -> {
                    val parts = line.split(Regex("\\s+"))
                    val idxNo = parts.getOrNull(1)?.toIntOrNull()
                    val msf = parts.getOrNull(2)?.let(::parseMsfToLba) ?: 0L
                    val tNum = currentTrackNum ?: return@forEach
                    if (idxNo == 0) {
                        currentIndex0 = msf
                    } else if (idxNo == 1) {
                        val isAudio = currentMode.contains("AUDIO")
                        val isMode2 = currentMode.contains("MODE2")
                        val pregap = if (currentIndex0 != null && msf >= currentIndex0!!) msf - currentIndex0!! else 0L
                        tracks.add(
                            DiscTrackDescriptor(
                                trackNumber = tNum,
                                modeLabel = when {
                                    isAudio -> "AUDIO"
                                    isMode2 -> "MODE2_RAW"
                                    else -> "MODE1_RAW"
                                },
                                sectorSize = currentSectorSize,
                                startLba = msf,
                                pregapFrames = pregap,
                                controlFlags = if (isAudio) 0x10 else 0x14,
                                isAudio = isAudio,
                                isMode2 = isMode2
                            )
                        )
                    }
                }
            }
        }

        val resolved = tracks.mapIndexed { idx, t ->
            val next = tracks.getOrNull(idx + 1)
            val count = if (next != null && next.startLba > t.startLba) next.startLba - t.startLba else t.frameCount
            t.copy(frameCount = count)
        }.ifEmpty {
            listOf(
                DiscTrackDescriptor(
                    trackNumber = 1,
                    modeLabel = "MODE1_RAW",
                    sectorSize = 2352,
                    startLba = 0L
                )
            )
        }

        return ParsedCueOrCcdSheet(
            formatLabel = "CUE Sheet (.cue)",
            version = "1",
            sessions = 1,
            tocEntries = resolved.size,
            referencedImageFilename = fileRef,
            tracks = resolved,
            rawText = text
        )
    }

    fun buildCcdDescriptor(
        tracks: List<DiscTrackDescriptor>,
        totalSectors: Long,
        defaultIsMode2: Boolean = false
    ): String {
        val effectiveTracks = tracks.ifEmpty {
            listOf(
                DiscTrackDescriptor(
                    trackNumber = 1,
                    modeLabel = if (defaultIsMode2) "MODE2_RAW" else "MODE1_RAW",
                    sectorSize = 2352,
                    startLba = 0L,
                    frameCount = totalSectors,
                    isAudio = false,
                    isMode2 = defaultIsMode2
                )
            )
        }
        val firstTrack = effectiveTracks.first()
        val lastTrack = effectiveTracks.last()
        val firstIsMode2 = firstTrack.isMode2
        val tocEntries = 3 + effectiveTracks.size

        fun lbaToMsfTriple(lbaWithPregap: Long): Triple<Int, Int, Int> {
            val frames = (lbaWithPregap + 150L).coerceAtLeast(0L)
            val m = (frames / (75L * 60L)).toInt()
            val s = ((frames / 75L) % 60L).toInt()
            val f = (frames % 75L).toInt()
            return Triple(m, s, f)
        }

        val (leadOutM, leadOutS, leadOutF) = lbaToMsfTriple(totalSectors)

        return buildString {
            appendLine("[CloneCD]")
            appendLine("Version=3")
            appendLine()
            appendLine("[Disc]")
            appendLine("TocEntries=$tocEntries")
            appendLine("Sessions=1")
            appendLine("DataTracksScrambled=0")
            appendLine("CDTextLength=0")
            appendLine()
            appendLine("[Session 1]")
            appendLine("PreGapMode=${if (firstIsMode2) 2 else if (firstTrack.isAudio) 0 else 1}")
            appendLine("PreGapSubC=0")
            appendLine()
            // Entry 0: Point 0xa0 (First track)
            appendLine("[Entry 0]")
            appendLine("Session=1")
            appendLine("Point=0xa0")
            appendLine("ADR=0x01")
            appendLine("Control=0x${if (firstTrack.isAudio) "00" else "04"}")
            appendLine("TrackNo=0")
            appendLine("AMin=0")
            appendLine("ASec=0")
            appendLine("AFrame=0")
            appendLine("ALBA=-150")
            appendLine("Zero=0")
            appendLine("PMin=${firstTrack.trackNumber}")
            appendLine("PSec=${if (firstTrack.isMode2) 32 else 0}")
            appendLine("PFrame=0")
            appendLine("PLBA=0")
            appendLine()
            // Entry 1: Point 0xa1 (Last track)
            appendLine("[Entry 1]")
            appendLine("Session=1")
            appendLine("Point=0xa1")
            appendLine("ADR=0x01")
            appendLine("Control=0x${if (lastTrack.isAudio) "00" else "04"}")
            appendLine("TrackNo=0")
            appendLine("AMin=0")
            appendLine("ASec=0")
            appendLine("AFrame=0")
            appendLine("ALBA=-150")
            appendLine("Zero=0")
            appendLine("PMin=${lastTrack.trackNumber}")
            appendLine("PSec=0")
            appendLine("PFrame=0")
            appendLine("PLBA=0")
            appendLine()
            // Entry 2: Point 0xa2 (Lead-out)
            appendLine("[Entry 2]")
            appendLine("Session=1")
            appendLine("Point=0xa2")
            appendLine("ADR=0x01")
            appendLine("Control=0x${if (lastTrack.isAudio) "00" else "04"}")
            appendLine("TrackNo=0")
            appendLine("AMin=0")
            appendLine("ASec=0")
            appendLine("AFrame=0")
            appendLine("ALBA=-150")
            appendLine("Zero=0")
            appendLine("PMin=$leadOutM")
            appendLine("PSec=$leadOutS")
            appendLine("PFrame=$leadOutF")
            appendLine("PLBA=$totalSectors")
            appendLine()

            effectiveTracks.forEachIndexed { idx, track ->
                val (m, s, f) = lbaToMsfTriple(track.startLba)
                val entryIdx = 3 + idx
                val ctrlHex = if (track.isAudio) "00" else "04"
                appendLine("[Entry $entryIdx]")
                appendLine("Session=1")
                appendLine("Point=0x%02x".format(Locale.US, track.trackNumber))
                appendLine("ADR=0x01")
                appendLine("Control=0x$ctrlHex")
                appendLine("TrackNo=0")
                appendLine("AMin=0")
                appendLine("ASec=0")
                appendLine("AFrame=0")
                appendLine("ALBA=-150")
                appendLine("Zero=0")
                appendLine("PMin=$m")
                appendLine("PSec=$s")
                appendLine("PFrame=$f")
                appendLine("PLBA=${track.startLba}")
                appendLine()
            }

            effectiveTracks.forEach { track ->
                val modeNum = when {
                    track.isAudio -> 0
                    track.isMode2 -> 2
                    else -> 1
                }
                appendLine("[TRACK ${track.trackNumber}]")
                appendLine("MODE=$modeNum")
                if (track.pregapFrames > 0L) {
                    appendLine("INDEX 0=${(track.startLba - track.pregapFrames).coerceAtLeast(0L)}")
                }
                appendLine("INDEX 1=${track.startLba}")
                appendLine()
            }
        }
    }

    fun buildCueSheet(
        primaryFilename: String,
        tracks: List<DiscTrackDescriptor>,
        defaultIsMode2: Boolean = false
    ): String {
        val effectiveTracks = tracks.ifEmpty {
            listOf(
                DiscTrackDescriptor(
                    trackNumber = 1,
                    modeLabel = if (defaultIsMode2) "MODE2_RAW" else "MODE1_RAW",
                    sectorSize = 2352,
                    startLba = 0L,
                    isAudio = false,
                    isMode2 = defaultIsMode2
                )
            )
        }
        return buildString {
            appendLine("FILE \"$primaryFilename\" BINARY")
            effectiveTracks.forEach { track ->
                val cueMode = when {
                    track.isAudio -> "AUDIO"
                    track.isMode2 -> "MODE2/2352"
                    else -> "MODE1/2352"
                }
                appendLine("  TRACK %02d %s".format(Locale.US, track.trackNumber, cueMode))
                if (track.pregapFrames > 0L) {
                    val pregapStart = (track.startLba - track.pregapFrames).coerceAtLeast(0L)
                    appendLine("    INDEX 00 ${formatLbaAsMsf(pregapStart)}")
                }
                appendLine("    INDEX 01 ${formatLbaAsMsf(track.startLba)}")
            }
        }
    }

    fun validateCcdSheet(ccdText: String): List<String> {
        val issues = mutableListOf<String>()
        val trimmed = ccdText.trim()
        if (trimmed.isEmpty()) {
            issues.add("Empty CloneCD .CCD sheet")
            return issues
        }
        val parsed = parseCcd(trimmed)
        if (!trimmed.contains("[CloneCD]", ignoreCase = true)) {
            issues.add("Missing [CloneCD] header section")
        }
        if (!trimmed.contains("[Disc]", ignoreCase = true)) {
            issues.add("Missing [Disc] descriptor section")
        }
        if (parsed.tracks.isEmpty() || !trimmed.contains("[TRACK ", ignoreCase = true)) {
            issues.add("Missing [TRACK N] entries")
        }
        return issues
    }

    fun buildMdsSheetText(
        imageFilename: String,
        tracks: List<DiscTrackDescriptor>,
        defaultIsMode2: Boolean = false,
        volumeLabel: String = "",
        trackTitles: List<String> = emptyList(),
        sessions: Int = 1,
        copyProtectionEnabled: Boolean = false
    ): String {
        val effectiveTracks = tracks.ifEmpty {
            listOf(
                DiscTrackDescriptor(
                    trackNumber = 1,
                    modeLabel = if (defaultIsMode2) "MODE2_RAW" else "MODE1_RAW",
                    sectorSize = 2352,
                    startLba = 0L,
                    frameCount = 300L,
                    isAudio = false,
                    isMode2 = defaultIsMode2
                )
            )
        }
        val hasAudio = effectiveTracks.any { it.isAudio }
        val hasData = effectiveTracks.any { !it.isAudio }
        val mediaType = when {
            hasAudio && hasData -> "CD_MIXED"
            hasAudio -> "CD_DA"
            defaultIsMode2 -> "CD_ROM_XA"
            else -> "CD_ROM"
        }
        val resolvedSessions = if (sessions > 1) sessions else {
            // Detect CD-Extra: audio followed by data
            val lastAudioIdx = effectiveTracks.indexOfLast { it.isAudio }
            val trailingDataIdx = effectiveTracks.indexOfLast { !it.isAudio }
            if (lastAudioIdx >= 0 && trailingDataIdx > lastAudioIdx) 2 else 1
        }
        return buildString {
            appendLine("[Alcohol120-MDS]")
            appendLine("Version=1.4")
            appendLine("Image=$imageFilename")
            if (volumeLabel.isNotBlank()) {
                appendLine("Label=$volumeLabel")
            }
            appendLine("MediaType=$mediaType")
            appendLine("Sessions=$resolvedSessions")
            appendLine("Tracks=${effectiveTracks.size}")
            appendLine("CopyProtection=${if (copyProtectionEnabled) 1 else 0}")
            appendLine()
            var audioSeen = false
            effectiveTracks.forEachIndexed { idx, trk ->
                if (trk.isAudio) audioSeen = true
                val sessionNum = if (resolvedSessions > 1 && audioSeen && !trk.isAudio) 2 else 1
                val modeStr = when {
                    trk.isAudio -> "AUDIO"
                    trk.isMode2 -> "MODE2_RAW"
                    else -> "MODE1_RAW"
                }
                appendLine("[TRACK %02d]".format(Locale.US, trk.trackNumber))
                appendLine("Session=$sessionNum")
                appendLine("Mode=$modeStr")
                appendLine("SectorSize=${trk.sectorSize}")
                appendLine("StartLBA=${trk.startLba}")
                appendLine("Frames=${trk.frameCount.coerceAtLeast(1L)}")
                if (trk.pregapFrames > 0L) {
                    appendLine("Pregap=${trk.pregapFrames}")
                }
                val title = trackTitles.getOrNull(idx)?.takeIf { it.isNotBlank() }
                if (title != null) {
                    appendLine("Title=$title")
                }
                appendLine()
            }
        }.trimEnd() + "\n"
    }

    fun parseMdsSheetText(text: String): ParsedCueOrCcdSheet {
        var version = "1.4"
        var sessions = 1
        var imageRef: String? = null
        var currentSection = ""
        val tracks = mutableListOf<DiscTrackDescriptor>()

        var curTrackNum: Int? = null
        var curMode = "MODE1_RAW"
        var curSecSize = 2352
        var curStartLba = 0L
        var curFrames = 0L
        var curPregap = 0L

        fun flushTrack() {
            val tNum = curTrackNum ?: return
            val isAudio = curMode.equals("AUDIO", ignoreCase = true)
            val isMode2 = curMode.contains("MODE2", ignoreCase = true)
            tracks.add(
                DiscTrackDescriptor(
                    trackNumber = tNum,
                    modeLabel = curMode.uppercase(Locale.US),
                    sectorSize = curSecSize,
                    startLba = curStartLba,
                    frameCount = curFrames,
                    pregapFrames = curPregap,
                    controlFlags = if (isAudio) 0x10 else 0x14,
                    isAudio = isAudio,
                    isMode2 = isMode2
                )
            )
            curTrackNum = null
        }

        text.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith(";") || line.startsWith("#")) return@forEach
            if (line.startsWith("[") && line.endsWith("]")) {
                flushTrack()
                currentSection = line.substring(1, line.length - 1).trim()
                if (currentSection.startsWith("TRACK ", ignoreCase = true)) {
                    curTrackNum = currentSection.substringAfter("TRACK ", "").trim().toIntOrNull()
                    curMode = "MODE1_RAW"
                    curSecSize = 2352
                    curStartLba = 0L
                    curFrames = 0L
                    curPregap = 0L
                }
                return@forEach
            }
            val eqIdx = line.indexOf('=')
            if (eqIdx <= 0) return@forEach
            val key = line.substring(0, eqIdx).trim()
            val value = line.substring(eqIdx + 1).trim()
            if (currentSection.equals("Alcohol120-MDS", ignoreCase = true)) {
                when {
                    key.equals("Version", ignoreCase = true) -> version = value
                    key.equals("Sessions", ignoreCase = true) -> sessions = value.toIntOrNull() ?: 1
                    key.equals("Image", ignoreCase = true) -> imageRef = value
                }
            } else if (curTrackNum != null) {
                when {
                    key.equals("Mode", ignoreCase = true) -> curMode = value.uppercase(Locale.US)
                    key.equals("SectorSize", ignoreCase = true) -> curSecSize = value.toIntOrNull() ?: 2352
                    key.equals("StartLBA", ignoreCase = true) -> curStartLba = value.toLongOrNull() ?: 0L
                    key.equals("Frames", ignoreCase = true) -> curFrames = value.toLongOrNull() ?: 0L
                    key.equals("Pregap", ignoreCase = true) -> curPregap = value.toLongOrNull() ?: 0L
                }
            }
        }
        flushTrack()

        return ParsedCueOrCcdSheet(
            formatLabel = "Alcohol 120% (.mds)",
            version = version,
            sessions = sessions.coerceAtLeast(1),
            tocEntries = tracks.size,
            referencedImageFilename = imageRef,
            tracks = tracks,
            rawText = text
        )
    }

    fun validateMdsSheet(mdsText: String): List<String> {
        val issues = mutableListOf<String>()
        val trimmed = mdsText.trim()
        if (trimmed.isEmpty()) {
            issues.add("Empty .MDS descriptor")
            return issues
        }
        if (trimmed.startsWith("MEDIA DESCRIPTOR")) {
            return emptyList()
        }
        if (!trimmed.contains("[Alcohol120-MDS]", ignoreCase = true)) {
            issues.add("Missing [Alcohol120-MDS] header section")
        }
        val parsed = parseMdsSheetText(trimmed)
        if (parsed.tracks.isEmpty()) {
            issues.add("Missing [TRACK NN] entries in .MDS descriptor")
        }
        return issues
    }

    fun decodeBinaryMdsToSheetText(
        bytes: ByteArray,
        fallbackImageName: String = "disc_image.mdf"
    ): String? {
        if (bytes.size < 88) return null
        val magic = String(bytes, 0, 16, java.nio.charset.StandardCharsets.US_ASCII)
        if (magic != "MEDIA DESCRIPTOR") return null

        fun u16(off: Int): Int =
            if (off + 2 <= bytes.size) ((bytes[off].toInt() and 0xFF) or ((bytes[off + 1].toInt() and 0xFF) shl 8)) else 0

        fun u32(off: Int): Long =
            if (off + 4 <= bytes.size) {
                (bytes[off].toLong() and 0xFFL) or
                    ((bytes[off + 1].toLong() and 0xFFL) shl 8) or
                    ((bytes[off + 2].toLong() and 0xFFL) shl 16) or
                    ((bytes[off + 3].toLong() and 0xFFL) shl 24)
            } else 0L

        val numSessions = u16(20).coerceAtLeast(1)
        val sessionsOff = u32(80).toInt().coerceIn(88, bytes.size)
        val tracks = mutableListOf<DiscTrackDescriptor>()

        var sOff = sessionsOff
        for (sIdx in 0 until numSessions) {
            if (sOff + 24 > bytes.size) break
            val totalTracksBlockCount = u16(sOff + 8).coerceAtLeast(0)
            val tracksOff = u32(sOff + 16).toInt()
            var tOff = tracksOff
            for (t in 0 until totalTracksBlockCount) {
                if (tOff + 80 > bytes.size) break
                val modeByte = bytes[tOff + 0].toInt() and 0xFF
                val point = bytes[tOff + 4].toInt() and 0xFF
                if (point in 1..99) {
                    val sectorSz = u16(tOff + 16).takeIf { it > 0 } ?: 2352
                    val startSector = u32(tOff + 28)
                    val extraOff = u32(tOff + 12).toInt()
                    val pregap = if (extraOff > 0 && extraOff + 8 <= bytes.size) u32(extraOff) else 0L
                    val frames = if (extraOff > 0 && extraOff + 8 <= bytes.size) u32(extraOff + 4) else 0L
                    val isAudio = (modeByte == 0xA9 && (bytes[tOff + 2].toInt() and 0x04) == 0) || modeByte == 0xA8
                    val isMode2 = modeByte == 0xEC || modeByte == 0xED
                    tracks.add(
                        DiscTrackDescriptor(
                            trackNumber = point,
                            modeLabel = when {
                                isAudio -> "AUDIO"
                                isMode2 -> "MODE2_RAW"
                                else -> "MODE1_RAW"
                            },
                            sectorSize = sectorSz,
                            startLba = startSector,
                            frameCount = frames,
                            pregapFrames = pregap,
                            controlFlags = if (isAudio) 0x10 else 0x14,
                            isAudio = isAudio,
                            isMode2 = isMode2
                        )
                    )
                }
                tOff += 80
            }
            sOff += 24
        }
        return buildMdsSheetText(
            imageFilename = fallbackImageName,
            tracks = tracks,
            sessions = numSessions
        )
    }

    private fun formatLbaAsMsf(lba: Long): String {
        val safe = lba.coerceAtLeast(0L)
        val m = safe / (75L * 60L)
        val s = (safe / 75L) % 60L
        val f = safe % 75L
        return "%02d:%02d:%02d".format(Locale.US, m, s, f)
    }

    private fun parseMsfToLba(msf: String): Long {
        val parts = msf.trim().split(':')
        if (parts.size != 3) return 0L
        val m = parts[0].toLongOrNull() ?: 0L
        val s = parts[1].toLongOrNull() ?: 0L
        val f = parts[2].toLongOrNull() ?: 0L
        return (m * 60L + s) * 75L + f
    }

    private fun parseHexOrInt(raw: String): Int {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("0x", ignoreCase = true)) {
            trimmed.substring(2).toIntOrNull(16) ?: 0
        } else {
            trimmed.toIntOrNull() ?: 0
        }
    }
}

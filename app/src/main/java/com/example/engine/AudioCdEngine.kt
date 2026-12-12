package com.example.engine

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import com.example.model.AudioCdDiscMetadata
import com.example.model.AudioTrackMetadata
import com.example.model.CdgPalettePreset
import com.example.model.CueSubcodeFlag
import com.example.model.DiscEntry
import com.example.model.DiscFolder
import com.example.model.DiscFile
import com.example.model.DiscTemplateId
import com.example.model.FileContentSource
import com.example.model.InspectedAudioTrack
import com.example.model.InspectedCueFileTrack
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.yield
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.UUID
import kotlin.math.pow
import kotlin.math.roundToInt

data class DiscSupportedFormatSpec(
    val title: String,
    val primaryExtensions: List<String>,
    val autoConvertedExtensions: List<String> = emptyList(),
    val summary: String
)

object DiscFormatRules {

    val VCD_SVCD_SACD_EXTENSIONS = listOf("MPG", "MPEG", "DAT", "AVI", "M2V")
    val DVD_VIDEO_AUDIO_EXTENSIONS = listOf("MPG", "MPEG", "VOB", "M2V")
    val DVD_CONTAINER_META_EXTENSIONS = listOf("IFO", "BUP", "AOB")
    val AUDIO_CD_DIRECT_WAV_EXTENSIONS = listOf("WAV")
    val AUDIO_CD_CONVERTIBLE_EXTENSIONS = listOf("MP3", "AIFF", "AIF", "M4A", "WMA", "AAC", "FLAC", "OGG", "OPUS", "MP4", "3GP")

    fun formatSpecForTemplate(templateId: DiscTemplateId?): DiscSupportedFormatSpec? = when (templateId) {
        DiscTemplateId.VCD_2_0, DiscTemplateId.SVCD -> DiscSupportedFormatSpec(
            title = "Video CD / Super Video CD / Super Audio CD Formats",
            primaryExtensions = VCD_SVCD_SACD_EXTENSIONS,
            summary = "Supported video & stream formats: .mpg, .mpeg, .dat, .avi, .m2v"
        )
        DiscTemplateId.DVD_VIDEO -> DiscSupportedFormatSpec(
            title = "DVD-Video & DVD-Audio Formats",
            primaryExtensions = DVD_VIDEO_AUDIO_EXTENSIONS,
            autoConvertedExtensions = DVD_CONTAINER_META_EXTENSIONS,
            summary = "Supported media formats: .mpg, .mpeg, .vob, .m2v (plus authored .ifo, .bup, .aob)"
        )
        DiscTemplateId.AUDIO_CD -> DiscSupportedFormatSpec(
            title = "Enhanced Audio CD (.BIN/.CUE) 16-bit PCM + CD-TEXT",
            primaryExtensions = AUDIO_CD_DIRECT_WAV_EXTENSIONS,
            autoConvertedExtensions = AUDIO_CD_CONVERTIBLE_EXTENSIONS,
            summary = "Native 16-bit WAV (.wav). Auto-converts .mp3, .aiff/.aif, .m4a, .wma, .aac, .flac, .ogg, .opus into 16-bit 44.1 kHz stereo WAV/CD-DA frames with CD-TEXT & optional CD-Extra data."
        )
        DiscTemplateId.AUDIO_DATA_CD -> DiscSupportedFormatSpec(
            title = "Mixed-Mode Audio / Data CD (.BIN/.CUE)",
            primaryExtensions = AUDIO_CD_DIRECT_WAV_EXTENSIONS,
            autoConvertedExtensions = AUDIO_CD_CONVERTIBLE_EXTENSIONS,
            summary = "Track 01 builds ISO 9660/Joliet DATA/ files & folders; Tracks 02..N convert AUDIO_TRACKS/ (.wav, .mp3, .flac, .m4a, .ogg, .aiff, .wma) to CD-DA audio."
        )
        else -> null
    }

    fun isAudioTrackExtension(ext: String): Boolean {
        val up = ext.uppercase()
        return up in AUDIO_CD_DIRECT_WAV_EXTENSIONS || up in AUDIO_CD_CONVERTIBLE_EXTENSIONS
    }

    fun isWavExtension(ext: String): Boolean = ext.equals("WAV", ignoreCase = true)

    fun isRecognizedVcdMedia(ext: String): Boolean = ext.uppercase() in VCD_SVCD_SACD_EXTENSIONS
}

data class AudioPcmStreamMeta(
    val sampleRate: Int,
    val channels: Int,
    val bitsPerSample: Int,
    val isBigEndian: Boolean,
    val isFloat: Boolean,
    val dataLengthBytes: Long
)

object AudioCdEngine {

    const val CD_SAMPLE_RATE = 44_100
    const val CD_CHANNELS = 2
    const val CD_BITS_PER_SAMPLE = 16
    const val CD_BYTES_PER_FRAME = 4 // 2 ch * 16-bit (2 bytes)
    const val CD_SECTOR_SIZE = 2352 // 588 stereo frames = 1/75 second

    private val NON_AUDIO_SIDECAR_EXTENSIONS = setOf(
        "LRC", "TXT", "CDG", "CUE", "SUB", "TOC", "CCD", "MDS", "MD5", "SHA256", "ISO", "BIN", "CHD", "NRG", "ZIP"
    )

    fun collectOrderedAudioTracks(root: DiscFolder): List<DiscFile> {
        val tracks = mutableListOf<DiscFile>()
        fun walk(folder: DiscFolder) {
            if (folder.name.equals("EXTRAS_DATA", ignoreCase = true) ||
                folder.name.equals("DATA", ignoreCase = true) ||
                folder.name.equals("CDG_LYRICS", ignoreCase = true)
            ) {
                return
            }
            for (entry in folder.children) {
                when (entry) {
                    is DiscFile -> {
                        val extUp = entry.extension.uppercase(Locale.US)
                        if (DiscFormatRules.isAudioTrackExtension(entry.extension) ||
                            (folder.id == "root" && extUp !in NON_AUDIO_SIDECAR_EXTENSIONS)
                        ) {
                            tracks.add(entry)
                        }
                    }
                    is DiscFolder -> walk(entry)
                }
            }
        }
        walk(root)
        return tracks
    }

    fun collectMixedDataAndAudio(root: DiscFolder): Pair<DiscFolder, List<DiscFile>> {
        val audioTracks = mutableListOf<DiscFile>()
        fun walkAudioFolder(folder: DiscFolder) {
            for (entry in folder.children) {
                when (entry) {
                    is DiscFile -> audioTracks.add(entry)
                    is DiscFolder -> walkAudioFolder(entry)
                }
            }
        }

        val dataChildren = mutableListOf<DiscEntry>()
        for (entry in root.children) {
            if (entry is DiscFolder && entry.name.equals("AUDIO_TRACKS", ignoreCase = true)) {
                walkAudioFolder(entry)
            } else {
                dataChildren.add(entry)
            }
        }
        val dataRoot = root.copy(children = dataChildren)
        return dataRoot to audioTracks
    }

    fun collectEnhancedExtraDataRoot(root: DiscFolder): DiscFolder? {
        val extrasFolder = root.children
            .filterIsInstance<DiscFolder>()
            .firstOrNull { it.name.equals("EXTRAS_DATA", ignoreCase = true) || it.name.equals("DATA", ignoreCase = true) }
        val nonAudioRootEntries = root.children.filter { entry ->
            when (entry) {
                is DiscFolder -> entry.name.equals("EXTRAS_DATA", ignoreCase = true) ||
                    entry.name.equals("DATA", ignoreCase = true) ||
                    entry.name.equals("CDG_LYRICS", ignoreCase = true)
                is DiscFile -> !DiscFormatRules.isAudioTrackExtension(entry.extension)
            }
        }
        val combined = buildList {
            if (extrasFolder != null) addAll(extrasFolder.children)
            nonAudioRootEntries.forEach { entry ->
                if (entry !is DiscFolder || entry !== extrasFolder) add(entry)
            }
        }
        if (combined.isEmpty()) return null
        return root.copy(children = combined)
    }

    fun estimateAudioCdTrackSectors(file: DiscFile): Long {
        val ext = file.extension.uppercase()
        val bytes = file.source.sizeBytes
        val estPcmBytes = when (ext) {
            "WAV", "AIFF", "AIF" -> (bytes - 44L).coerceAtLeast(CD_SECTOR_SIZE.toLong())
            // Compressed tracks expand roughly 8x–11x when decoded to 16-bit 44.1kHz stereo PCM
            "MP3", "M4A", "AAC", "WMA", "OGG", "OPUS", "MP4", "3GP" -> (bytes * 9L).coerceAtLeast(CD_SECTOR_SIZE.toLong())
            "FLAC" -> (bytes * 2L).coerceAtLeast(CD_SECTOR_SIZE.toLong())
            else -> bytes.coerceAtLeast(CD_SECTOR_SIZE.toLong())
        }
        return ((estPcmBytes + CD_SECTOR_SIZE - 1L) / CD_SECTOR_SIZE).coerceAtLeast(150L)
    }

    fun formatCdMsf(sectorOffset: Long): String {
        val safe = sectorOffset.coerceAtLeast(0L)
        val totalSeconds = safe / 75L
        val frames = (safe % 75L).toInt()
        val minutes = (totalSeconds / 60L).toInt()
        val seconds = (totalSeconds % 60L).toInt()
        return "%02d:%02d:%02d".format(minutes, seconds, frames)
    }

    fun computeCddbDiscId(trackSectorCounts: List<Long>): String {
        if (trackSectorCounts.isEmpty()) return ""
        fun sumDigits(n: Long): Int {
            var v = n.coerceAtLeast(0L)
            var s = 0
            while (v > 0L) {
                s += (v % 10L).toInt()
                v /= 10L
            }
            return s
        }
        var offsetSectors = 150L // Standard 2-second lead-in
        var checksum = 0
        for (sectors in trackSectorCounts) {
            checksum += sumDigits(offsetSectors / 75L)
            offsetSectors += sectors.coerceAtLeast(1L)
        }
        val totalSeconds = ((offsetSectors - 150L) / 75L).coerceAtLeast(1L)
        val id = (((checksum % 0xFF).toLong() and 0xFFL) shl 24) or
            ((totalSeconds and 0xFFFFL) shl 8) or
            (trackSectorCounts.size.toLong() and 0xFFL)
        return "%08X".format(id and 0xFFFFFFFFL)
    }

    fun parseTrackMetadataFromFilename(filename: String): Pair<String, String> {
        val noExt = filename.substringBeforeLast('.').trim()
        if (noExt.isBlank()) return filename to ""
        var cleaned = noExt.replace('_', ' ').replace(Regex("\\s+"), " ").trim()
        cleaned = cleaned
            .replace(Regex("^(?i)(?:track\\s*)?\\d{1,2}\\s*[-.)_:]\\s*"), "")
            .replace(Regex("^(?i)track\\s*\\d{1,2}\\s+"), "")
            .trim()
        if (cleaned.isBlank()) cleaned = noExt
        val dashIdx = cleaned.indexOf(" - ")
        return if (dashIdx > 0 && dashIdx + 3 < cleaned.length) {
            val artist = cleaned.substring(0, dashIdx).trim()
            val title = cleaned.substring(dashIdx + 3).trim()
            if (title.isNotBlank()) title to artist else cleaned to ""
        } else {
            cleaned to ""
        }
    }

    fun buildAudioCdCueSheet(
        binFilename: String,
        title: String,
        performer: String,
        trackTitles: List<String>,
        trackSectorCounts: List<Long>,
        discMeta: AudioCdDiscMetadata = AudioCdDiscMetadata(),
        trackMetaList: List<AudioTrackMetadata> = emptyList()
    ): String {
        val sb = StringBuilder()
        val cleanTitle = (discMeta.albumTitle.ifBlank { title }).replace("\"", "'").ifBlank { "Audio CD" }
        val cleanPerformer = (discMeta.albumPerformer.ifBlank { performer }).replace("\"", "'").ifBlank { "Various Artists" }
        val genre = discMeta.genre.replace("\"", "'").ifBlank { "Audio CD" }
        val comment = discMeta.comment.replace("\"", "'").ifBlank { "Authored with DiscForge Audio CD Engine (16-bit 44.1 kHz PCM)" }

        if (discMeta.catalogMcn.filter { it.isDigit() }.length == 13) {
            sb.appendLine("CATALOG ${discMeta.catalogMcn.filter { it.isDigit() }}")
        }
        sb.appendLine("REM GENRE \"$genre\"")
        if (discMeta.date.isNotBlank()) {
            sb.appendLine("REM DATE ${discMeta.date.trim()}")
        }
        if (discMeta.discId.isNotBlank()) {
            sb.appendLine("REM DISCID ${discMeta.discId.trim().uppercase()}")
        }
        sb.appendLine("REM COMMENT \"$comment\"")
        sb.appendLine("TITLE \"$cleanTitle\"")
        sb.appendLine("PERFORMER \"$cleanPerformer\"")
        if (discMeta.songwriter.isNotBlank()) {
            sb.appendLine("SONGWRITER \"${discMeta.songwriter.replace("\"", "'")}\"")
        }
        if (discMeta.composer.isNotBlank()) {
            sb.appendLine("REM COMPOSER \"${discMeta.composer.replace("\"", "'")}\"")
        }
        if (discMeta.arranger.isNotBlank()) {
            sb.appendLine("REM ARRANGER \"${discMeta.arranger.replace("\"", "'")}\"")
        }
        if (discMeta.message.isNotBlank()) {
            sb.appendLine("REM MESSAGE \"${discMeta.message.replace("\"", "'")}\"")
        }
        if (discMeta.isEnhancedCdExtra) {
            sb.appendLine("REM ENHANCED_CD_EXTRA ON")
        }
        val anyCdgTracks = trackMetaList.any { it.cdgEnabled && it.cdgLyricsText.isNotBlank() }
        if (anyCdgTracks) {
            sb.appendLine("REM CDG_GRAPHICS ON")
            sb.appendLine("REM CDG_SUBCHANNEL RW_RAW (2448-byte Subcode Lyrics)")
        }
        sb.appendLine("FILE \"$binFilename\" BINARY")

        var cursorSector = 0L
        trackTitles.forEachIndexed { idx, rawTrackName ->
            val trackNum = idx + 1
            val meta = trackMetaList.getOrNull(idx)
            val fallbackTitle = rawTrackName.substringBeforeLast('.').replace("\"", "'").ifBlank { "Track %02d".format(trackNum) }
            val cleanTrackTitle = (meta?.title?.takeIf { it.isNotBlank() } ?: fallbackTitle).replace("\"", "'")
            val trackPerformer = meta?.performer?.takeIf { it.isNotBlank() }?.replace("\"", "'")
            val trackSongwriter = meta?.songwriter?.takeIf { it.isNotBlank() }?.replace("\"", "'")
            val isrc = meta?.isrc?.trim()?.uppercase()?.replace(Regex("[^A-Z0-9]"), "")
            val flags = meta?.flags.orEmpty()
            val sectors = trackSectorCounts.getOrElse(idx) { 150L }.coerceAtLeast(1L)
            val hasCdg = meta != null && meta.cdgEnabled && meta.cdgLyricsText.isNotBlank()
            val trackMode = if (hasCdg) "CDG" else "AUDIO"

            sb.appendLine("  TRACK %02d $trackMode".format(trackNum))
            sb.appendLine("    TITLE \"$cleanTrackTitle\"")
            if (!trackPerformer.isNullOrBlank()) {
                sb.appendLine("    PERFORMER \"$trackPerformer\"")
            }
            if (!trackSongwriter.isNullOrBlank()) {
                sb.appendLine("    SONGWRITER \"$trackSongwriter\"")
            }
            if (!isrc.isNullOrBlank() && isrc.length == 12) {
                sb.appendLine("    ISRC $isrc")
            }
            if (flags.isNotEmpty()) {
                sb.appendLine("    FLAGS ${flags.joinToString(" ") { it.code }}")
            }
            if (meta != null && meta.cdgEnabled && meta.cdgLyricsText.isNotBlank()) {
                val cdgStem = "%02d_%s".format(
                    trackNum,
                    cleanTrackTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").trim('_').ifBlank { "track" }
                )
                sb.appendLine("    REM CDG_FILE \"CDG_LYRICS/$cdgStem.cdg\"")
                sb.appendLine("    REM CDG_THEME \"${meta.cdgPalette.label}\"")
            }
            val pregap = meta?.pregapMsf?.trim().orEmpty()
            if (pregap.matches(Regex("""\d{1,3}:\d{2}:\d{2}"""))) {
                sb.appendLine("    PREGAP $pregap")
            }
            val pauseFrames = meta?.index00PauseFrames?.coerceAtLeast(0L) ?: 0L
            if (pauseFrames > 0L && cursorSector + pauseFrames < cursorSector + sectors) {
                sb.appendLine("    INDEX 00 ${formatCdMsf(cursorSector)}")
                sb.appendLine("    INDEX 01 ${formatCdMsf(cursorSector + pauseFrames)}")
            } else {
                sb.appendLine("    INDEX 01 ${formatCdMsf(cursorSector)}")
            }
            val postgap = meta?.postgapMsf?.trim().orEmpty()
            if (postgap.matches(Regex("""\d{1,3}:\d{2}:\d{2}"""))) {
                sb.appendLine("    POSTGAP $postgap")
            }
            cursorSector += sectors
        }
        return sb.toString()
    }

    fun buildMixedAudioDataCueSheet(
        binFilename: String,
        volumeLabel: String,
        dataTrackMode: String,
        dataTrackSectors: Long,
        dataPregapGapSectors: Long,
        audioTrackTitles: List<String>,
        audioTrackSectorCounts: List<Long>,
        discMeta: AudioCdDiscMetadata = AudioCdDiscMetadata(),
        audioTrackMetaList: List<AudioTrackMetadata> = emptyList(),
        copyProtectionEnabled: Boolean = false
    ): String {
        val sb = StringBuilder()
        val cleanTitle = (discMeta.albumTitle.ifBlank { volumeLabel }).replace("\"", "'").ifBlank { "Mixed Audio/Data CD" }
        val cleanPerformer = discMeta.albumPerformer.replace("\"", "'").ifBlank { "Various Artists" }
        if (copyProtectionEnabled) {
            sb.appendLine("REM COPY_PROTECTION ON")
        }
        if (discMeta.catalogMcn.filter { it.isDigit() }.length == 13) {
            sb.appendLine("CATALOG ${discMeta.catalogMcn.filter { it.isDigit() }}")
        }
        sb.appendLine("REM MIXED_MODE ON")
        if (discMeta.genre.isNotBlank()) {
            sb.appendLine("REM GENRE \"${discMeta.genre.replace("\"", "'")}\"")
        }
        if (discMeta.date.isNotBlank()) {
            sb.appendLine("REM DATE ${discMeta.date.trim()}")
        }
        sb.appendLine("REM COMMENT \"${discMeta.comment.replace("\"", "'")}\"")
        sb.appendLine("TITLE \"$cleanTitle\"")
        sb.appendLine("PERFORMER \"$cleanPerformer\"")
        if (discMeta.songwriter.isNotBlank()) {
            sb.appendLine("SONGWRITER \"${discMeta.songwriter.replace("\"", "'")}\"")
        }
        sb.appendLine("FILE \"$binFilename\" BINARY")
        sb.appendLine("  TRACK 01 $dataTrackMode")
        sb.appendLine("    TITLE \"$cleanTitle (Data)\"")
        sb.appendLine("    INDEX 01 00:00:00")

        var cursorSector = dataTrackSectors.coerceAtLeast(1L)
        audioTrackTitles.forEachIndexed { idx, rawName ->
            val trackNum = idx + 2
            val meta = audioTrackMetaList.getOrNull(idx)
            val fallbackTitle = rawName.substringBeforeLast('.').replace("\"", "'").ifBlank { "Track %02d".format(trackNum) }
            val cleanTrackTitle = (meta?.title?.takeIf { it.isNotBlank() } ?: fallbackTitle).replace("\"", "'")
            val trackPerformer = meta?.performer?.takeIf { it.isNotBlank() }?.replace("\"", "'")
            val trackSongwriter = meta?.songwriter?.takeIf { it.isNotBlank() }?.replace("\"", "'")
            val isrc = meta?.isrc?.trim()?.uppercase()?.replace(Regex("[^A-Z0-9]"), "")
            val flags = meta?.flags.orEmpty()
            val sectors = audioTrackSectorCounts.getOrElse(idx) { 150L }.coerceAtLeast(1L)

            sb.appendLine("  TRACK %02d AUDIO".format(trackNum))
            sb.appendLine("    TITLE \"$cleanTrackTitle\"")
            if (!trackPerformer.isNullOrBlank()) sb.appendLine("    PERFORMER \"$trackPerformer\"")
            if (!trackSongwriter.isNullOrBlank()) sb.appendLine("    SONGWRITER \"$trackSongwriter\"")
            if (!isrc.isNullOrBlank() && isrc.length == 12) sb.appendLine("    ISRC $isrc")
            if (flags.isNotEmpty()) sb.appendLine("    FLAGS ${flags.joinToString(" ") { it.code }}")

            if (idx == 0 && dataPregapGapSectors > 0L) {
                sb.appendLine("    INDEX 00 ${formatCdMsf(cursorSector)}")
                cursorSector += dataPregapGapSectors
                sb.appendLine("    INDEX 01 ${formatCdMsf(cursorSector)}")
            } else {
                val pauseFrames = meta?.index00PauseFrames?.coerceAtLeast(0L) ?: 0L
                if (pauseFrames > 0L && pauseFrames < sectors) {
                    sb.appendLine("    INDEX 00 ${formatCdMsf(cursorSector)}")
                    sb.appendLine("    INDEX 01 ${formatCdMsf(cursorSector + pauseFrames)}")
                } else {
                    sb.appendLine("    INDEX 01 ${formatCdMsf(cursorSector)}")
                }
            }
            cursorSector += sectors
        }
        return sb.toString()
    }

    data class ParsedCueSheet(
        val discTitle: String,
        val discPerformer: String,
        val binFilename: String?,
        val tracks: List<InspectedAudioTrack>,
        val dataTrackCount: Int = 0,
        val firstDataTrackMode: String? = null,
        val fileCount: Int = 0,
        val allFileTracks: List<InspectedCueFileTrack> = emptyList(),
        val fileNames: List<String> = emptyList()
    )

    fun parseCueSheet(
        cueText: String,
        totalBinBytes: Long,
        binUriString: String
    ): ParsedCueSheet {
        return parseCueSheetMultiBin(
            cueText = cueText,
            attachedBinsByKey = emptyMap(),
            fallbackSingleBytes = totalBinBytes,
            fallbackSingleUri = binUriString
        )
    }

    fun parseCueSheetMultiBin(
        cueText: String,
        attachedBinsByKey: Map<String, Pair<Long, String>>,
        fallbackSingleBytes: Long = 0L,
        fallbackSingleUri: String = ""
    ): ParsedCueSheet {
        val quotedRegex = Regex("\"([^\"]*)\"")
        val msfRegex = Regex("""(\d{1,3}):(\d{2}):(\d{2})""")
        val filePrefixRegex = Regex("""^FILE\s+""", RegexOption.IGNORE_CASE)

        fun parseMsfToSectors(line: String): Long? {
            val m = msfRegex.find(line) ?: return null
            val min = m.groupValues[1].toLongOrNull() ?: return null
            val sec = m.groupValues[2].toLongOrNull() ?: return null
            val frm = m.groupValues[3].toLongOrNull() ?: return null
            return min * 60L * 75L + sec * 75L + frm
        }

        var discTitle = ""
        var discPerformer = ""
        val orderedFilenames = mutableListOf<String>()
        var dataTrackCount = 0
        var firstDataTrackMode: String? = null

        data class RawTrackBuilder(
            val number: Int,
            val mode: String,
            val isAudio: Boolean,
            val hasCdgSubchannel: Boolean,
            val sectorByteSize: Int,
            val fileIndex: Int,
            val binFilename: String,
            var title: String = "",
            var performer: String = "",
            var isrc: String = "",
            val flags: MutableSet<CueSubcodeFlag> = linkedSetOf(),
            var index01Sector: Long? = null,
            var index00Sector: Long? = null
        )

        val allTracks = mutableListOf<RawTrackBuilder>()
        var currentTrack: RawTrackBuilder? = null

        val normalizedCue = cueText.removePrefix("\uFEFF")
        for (rawLine in normalizedCue.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("REM ", ignoreCase = true) || line.equals("REM", ignoreCase = true)) continue
            when {
                line.startsWith("FILE ", ignoreCase = true) -> {
                    val rawPath = quotedRegex.find(line)?.groupValues?.get(1)
                        ?: line.replace(filePrefixRegex, "").trim().substringBefore(' ')
                    val cleanName = rawPath.substringAfterLast('/').substringAfterLast('\\').trim()
                        .ifBlank { "track_${orderedFilenames.size + 1}.bin" }
                    orderedFilenames.add(cleanName)
                    currentTrack = null
                }
                line.startsWith("TRACK ", ignoreCase = true) -> {
                    if (orderedFilenames.isEmpty()) {
                        orderedFilenames.add("disc.bin")
                    }
                    val curFileIdx = (orderedFilenames.size - 1).coerceAtLeast(0)
                    val parts = line.split(Regex("\\s+"))
                    val num = parts.getOrNull(1)?.toIntOrNull() ?: (allTracks.size + 1)
                    val mode = parts.getOrNull(2)?.uppercase() ?: "AUDIO"
                    val isAudio = mode == "AUDIO" || mode == "CDG"
                    val hasCdgSub = mode == "CDG"
                    val trackSecSize = when {
                        mode == "CDG" -> 2448
                        mode == "MODE1/2048" || mode == "MODE2/2048" -> 2048
                        else -> CD_SECTOR_SIZE
                    }
                    if (!isAudio) {
                        dataTrackCount++
                        if (firstDataTrackMode == null) firstDataTrackMode = mode
                    }
                    currentTrack = RawTrackBuilder(
                        number = num,
                        mode = mode,
                        isAudio = isAudio,
                        hasCdgSubchannel = hasCdgSub,
                        sectorByteSize = trackSecSize,
                        fileIndex = curFileIdx,
                        binFilename = orderedFilenames[curFileIdx]
                    ).also { allTracks.add(it) }
                }
                line.startsWith("TITLE ", ignoreCase = true) -> {
                    val value = quotedRegex.find(line)?.groupValues?.get(1) ?: line.substringAfter(' ').trim()
                    if (currentTrack == null) discTitle = value else currentTrack.title = value
                }
                line.startsWith("PERFORMER ", ignoreCase = true) -> {
                    val value = quotedRegex.find(line)?.groupValues?.get(1) ?: line.substringAfter(' ').trim()
                    if (currentTrack == null) discPerformer = value else currentTrack.performer = value
                }
                line.startsWith("ISRC ", ignoreCase = true) -> {
                    currentTrack?.isrc = line.substringAfter(' ').trim()
                }
                line.startsWith("FLAGS ", ignoreCase = true) -> {
                    val tokens = line.substringAfter(' ').trim().split(Regex("\\s+"))
                    for (t in tokens) {
                        CueSubcodeFlag.entries.firstOrNull { it.code.equals(t, ignoreCase = true) }
                            ?.let { currentTrack?.flags?.add(it) }
                    }
                }
                line.startsWith("INDEX ", ignoreCase = true) -> {
                    val parts = line.split(Regex("\\s+"))
                    val idxNum = parts.getOrNull(1)?.toIntOrNull()
                    val secVal = parseMsfToSectors(line)
                    if (secVal != null && currentTrack != null) {
                        when (idxNum) {
                            0 -> if (currentTrack.index00Sector == null) currentTrack.index00Sector = secVal
                            1 -> currentTrack.index01Sector = secVal
                        }
                    }
                }
            }
        }

        val fileCount = orderedFilenames.size
        fun resolveFileBinding(fileIdx: Int, binName: String): Pair<Long, String> {
            val byIdx = attachedBinsByKey["file_idx:$fileIdx"]
            if (byIdx != null && byIdx.first > 0L) return byIdx
            val byName = attachedBinsByKey[binName.lowercase(Locale.US)]
            if (byName != null && byName.first > 0L) return byName
            if (fileCount <= 1 && fallbackSingleBytes > 0L) {
                return fallbackSingleBytes to fallbackSingleUri
            }
            return 0L to ""
        }

        val resolvedAudio = mutableListOf<InspectedAudioTrack>()
        val resolvedAllTracks = mutableListOf<InspectedCueFileTrack>()

        // Track cumulative frame & byte offsets per FILE so mixed 2448-byte CDG + 2352-byte MODE1 tracks resolve exact offsets.
        val perFileByteCursor = mutableMapOf<Int, Long>()
        val perFilePrevEndSector = mutableMapOf<Int, Long>()
        val perFilePrevSectorSize = mutableMapOf<Int, Int>()

        for (i in allTracks.indices) {
            val cur = allTracks[i]
            val (fileBytes, fileUri) = resolveFileBinding(cur.fileIndex, cur.binFilename)
            val hasFileBin = fileBytes > 0L && fileUri.isNotBlank()

            val prevEndSec = perFilePrevEndSector[cur.fileIndex] ?: 0L
            val prevByteCursor = perFileByteCursor[cur.fileIndex] ?: 0L
            val prevSecSize = perFilePrevSectorSize[cur.fileIndex] ?: cur.sectorByteSize

            val boundarySector = cur.index00Sector ?: cur.index01Sector ?: prevEndSec
            val gapBeforeBoundary = (boundarySector - prevEndSec).coerceAtLeast(0L)
            val pregapSectors = if (cur.index00Sector != null && cur.index01Sector != null && cur.index01Sector!! > cur.index00Sector!!) {
                cur.index01Sector!! - cur.index00Sector!!
            } else 0L

            val startSector = cur.index01Sector ?: cur.index00Sector ?: prevEndSec
            val startByteOffset = prevByteCursor + gapBeforeBoundary * prevSecSize.toLong() + pregapSectors * cur.sectorByteSize.toLong()

            val nextTrackInSameFile = allTracks.getOrNull(i + 1)?.takeIf { it.fileIndex == cur.fileIndex }
            val sectorCount = when {
                nextTrackInSameFile != null -> {
                    val nextBoundary = nextTrackInSameFile.index00Sector ?: nextTrackInSameFile.index01Sector ?: startSector
                    (nextBoundary - startSector).coerceAtLeast(0L)
                }
                hasFileBin -> {
                    val remainingBytes = (fileBytes - startByteOffset).coerceAtLeast(0L)
                    remainingBytes / cur.sectorByteSize.toLong()
                }
                else -> 0L
            }
            perFileByteCursor[cur.fileIndex] = startByteOffset + sectorCount * cur.sectorByteSize.toLong()
            perFilePrevEndSector[cur.fileIndex] = startSector + sectorCount
            perFilePrevSectorSize[cur.fileIndex] = cur.sectorByteSize

            val durationStr = if (sectorCount > 0L) formatCdMsf(sectorCount) else "--:--:--"

            resolvedAllTracks.add(
                InspectedCueFileTrack(
                    trackNumber = cur.number,
                    trackMode = cur.mode,
                    isAudio = cur.isAudio,
                    fileIndex = cur.fileIndex,
                    binFilename = cur.binFilename,
                    title = cur.title,
                    binUriString = fileUri,
                    fileByteSize = fileBytes,
                    startSectorInFile = startSector,
                    sectorCount = sectorCount,
                    durationMsf = durationStr,
                    isAttached = hasFileBin,
                    sectorByteSize = cur.sectorByteSize,
                    startByteOffsetInFile = startByteOffset,
                    hasCdgSubchannel = cur.hasCdgSubchannel
                )
            )

            if (cur.isAudio) {
                resolvedAudio.add(
                    InspectedAudioTrack(
                        trackNumber = cur.number,
                        title = cur.title.ifBlank { "Track %02d".format(cur.number) },
                        performer = cur.performer.ifBlank { discPerformer },
                        isrc = cur.isrc,
                        flags = cur.flags.toSet(),
                        startSector = startSector,
                        sectorCount = sectorCount,
                        durationMsf = durationStr,
                        binUriString = fileUri,
                        binFilename = cur.binFilename,
                        fileIndex = cur.fileIndex,
                        sectorByteSize = cur.sectorByteSize,
                        startByteOffsetInFile = startByteOffset,
                        hasCdgSubchannel = cur.hasCdgSubchannel
                    )
                )
            }
        }

        return ParsedCueSheet(
            discTitle = discTitle,
            discPerformer = discPerformer,
            binFilename = orderedFilenames.firstOrNull(),
            tracks = resolvedAudio,
            dataTrackCount = dataTrackCount,
            firstDataTrackMode = firstDataTrackMode,
            fileCount = fileCount,
            allFileTracks = resolvedAllTracks,
            fileNames = orderedFilenames
        )
    }

    fun validateCueSheet(cueText: String): List<String> {
        val issues = mutableListOf<String>()
        val lines = cueText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.none { it.startsWith("FILE ", ignoreCase = true) }) {
            issues.add("Missing FILE \"<filename.bin>\" BINARY directive.")
        }
        val trackCount = lines.count { it.startsWith("TRACK ", ignoreCase = true) }
        if (trackCount == 0) {
            issues.add("No TRACK entries defined.")
        }
        val indexRegex = Regex("""INDEX\s+\d+\s+(\d{1,3}):(\d{2}):(\d{2})""", RegexOption.IGNORE_CASE)
        lines.filter { it.startsWith("INDEX", ignoreCase = true) }.forEach { line ->
            val match = indexRegex.find(line)
            if (match == null) {
                issues.add("Invalid INDEX format in '$line' (expected MM:SS:FF).")
            } else {
                val sec = match.groupValues[2].toIntOrNull() ?: 99
                val frm = match.groupValues[3].toIntOrNull() ?: 99
                if (sec > 59 || frm > 74) {
                    issues.add("Timestamp out of range in '$line' (SS <= 59, FF <= 74).")
                }
            }
        }
        return issues
    }

    fun patchCueBinFilename(cueText: String, actualBinFilename: String): String {
        val fileRegex = Regex("""(?im)^(\s*FILE\s+")([^"]+)("\s+\S+.*)$""")
        return if (fileRegex.containsMatchIn(cueText)) {
            fileRegex.replace(cueText) { m -> "${m.groupValues[1]}$actualBinFilename${m.groupValues[3]}" }
        } else {
            "FILE \"$actualBinFilename\" BINARY\n$cueText"
        }
    }

    /**
     * Converts any supported audio source (.wav, .mp3, .aiff/.aif, .m4a, .wma, .aac, .flac, .ogg, etc.)
     * into a standard 16-bit 44,100 Hz stereo PCM RIFF/WAVE file written to [outputStream].
     * Uses exact PCM byte count for the 44-byte RIFF header before streaming to SAF output.
     */
    suspend fun convertSourceToWav16Bit(
        streamResolver: ContentStreamResolver,
        source: FileContentSource,
        filename: String,
        outputStream: OutputStream,
        onPcmBytesWritten: ((Long) -> Unit)? = null
    ): Long {
        val cacheDir = streamResolver.context?.cacheDir
        val tempPcmFile = if (cacheDir != null) {
            File(cacheDir, "discforge_wav_${UUID.randomUUID()}.pcm")
        } else null

        if (tempPcmFile != null) {
            try {
                var pcmTotal = 0L
                FileOutputStream(tempPcmFile).use { pcmOut ->
                    pcmTotal = decodeSourceToCdDaPcmStream(
                        streamResolver = streamResolver,
                        source = source,
                        filename = filename,
                        output = pcmOut,
                        padToCdDaSector = false,
                        onBytesWritten = onPcmBytesWritten
                    )
                }
                outputStream.write(buildWavHeader44(pcmTotal))
                FileInputStream(tempPcmFile).use { fis ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = fis.read(buf)
                        if (n <= 0) break
                        outputStream.write(buf, 0, n)
                    }
                }
                outputStream.flush()
                return 44L + pcmTotal
            } finally {
                tempPcmFile.delete()
            }
        } else {
            val baos = ByteArrayOutputStream()
            val pcmTotal = decodeSourceToCdDaPcmStream(
                streamResolver = streamResolver,
                source = source,
                filename = filename,
                output = baos,
                padToCdDaSector = false,
                onBytesWritten = onPcmBytesWritten
            )
            outputStream.write(buildWavHeader44(pcmTotal))
            outputStream.write(baos.toByteArray())
            outputStream.flush()
            return 44L + pcmTotal
        }
    }

    /**
     * Converts any supported audio source into 16-bit 44,100 Hz stereo PCM CD-DA sectors (2352 bytes each).
     * Returns the exact number of 2352-byte CD-DA sectors written to [output].
     */
    suspend fun writeTrackAsCdDaSectors(
        streamResolver: ContentStreamResolver,
        source: FileContentSource,
        filename: String,
        output: OutputStream,
        onBytesWritten: ((Long) -> Unit)? = null
    ): Long {
        val totalBytes = decodeSourceToCdDaPcmStream(
            streamResolver = streamResolver,
            source = source,
            filename = filename,
            output = output,
            padToCdDaSector = true,
            onBytesWritten = onBytesWritten
        )
        return totalBytes / CD_SECTOR_SIZE
    }

    /**
     * Converts an audio track into interleaved 2448-byte Red Book Audio + CD+G RW_RAW sectors
     * (`2352 bytes PCM + 96 bytes P-W subcode` per frame).
     * Decodes audio first to obtain exact frame duration so `.CDG` lyric timing aligns sample-accurately.
     * Returns `(sectorCount, generatedCdgBytes)`.
     */
    suspend fun writeTrackAsCdDaWithSubchannelSectors(
        streamResolver: ContentStreamResolver,
        source: FileContentSource,
        filename: String,
        trackNumber: Int,
        trackStartLba: Long,
        index00PauseFrames: Long = 0L,
        rawLyricsText: String,
        trackTitle: String,
        artist: String,
        palette: CdgPalettePreset,
        controlBits: Int = 0x00,
        output: OutputStream,
        onBytesWritten: ((Long) -> Unit)? = null
    ): Pair<Long, ByteArray> {
        val cacheDir = streamResolver.context?.cacheDir
        val tempPcmFile = if (cacheDir != null && cacheDir.exists()) {
            File(cacheDir, "discforge_cdg_pcm_${UUID.randomUUID()}.pcm")
        } else null

        val subBuf = ByteArray(CdSubchannelEngine.SUBCHANNEL_BYTES_PER_SECTOR)
        val pcmSector = ByteArray(CD_SECTOR_SIZE)

        if (tempPcmFile != null) {
            try {
                var pcmTotal = 0L
                FileOutputStream(tempPcmFile).use { pcmOut ->
                    pcmTotal = decodeSourceToCdDaPcmStream(
                        streamResolver = streamResolver,
                        source = source,
                        filename = filename,
                        output = pcmOut,
                        padToCdDaSector = true,
                        onBytesWritten = null
                    )
                }
                val actualSectors = (pcmTotal / CD_SECTOR_SIZE.toLong()).coerceAtLeast(1L)
                val exactDurationMs = (actualSectors * 1000L) / 75L
                val cdgBytes = CdgLyricsEngine.generateCdgFileBytes(
                    rawLyricsText = rawLyricsText,
                    trackTitle = trackTitle,
                    artist = artist,
                    durationMs = exactDurationMs,
                    palette = palette
                )
                val subEncoder = CdSubchannelEngine.TrackSubchannelStreamEncoder(
                    cdgFileBytes = cdgBytes,
                    trackNumber = trackNumber,
                    controlBits = controlBits,
                    index00PauseFrames = index00PauseFrames,
                    discStartLba = trackStartLba
                )
                var totalOutBytes = 0L
                FileInputStream(tempPcmFile).use { fis ->
                    for (secIdx in 0L until actualSectors) {
                        if ((secIdx and 0x7FL) == 0L) {
                            currentCoroutineContext().ensureActive()
                        }
                        pcmSector.fill(0)
                        var got = 0
                        while (got < CD_SECTOR_SIZE) {
                            val n = fis.read(pcmSector, got, CD_SECTOR_SIZE - got)
                            if (n <= 0) break
                            got += n
                        }
                        output.write(pcmSector, 0, CD_SECTOR_SIZE)
                        subEncoder.encodeNextSectorSubcode(secIdx, subBuf, 0)
                        output.write(subBuf, 0, CdSubchannelEngine.SUBCHANNEL_BYTES_PER_SECTOR)
                        totalOutBytes += (CD_SECTOR_SIZE + CdSubchannelEngine.SUBCHANNEL_BYTES_PER_SECTOR)
                        if ((secIdx and 0x3FL) == 0L || secIdx == actualSectors - 1L) {
                            onBytesWritten?.invoke(totalOutBytes)
                        }
                    }
                }
                output.flush()
                return actualSectors to cdgBytes
            } finally {
                runCatching { tempPcmFile.delete() }
            }
        } else {
            val baos = ByteArrayOutputStream()
            val pcmTotal = decodeSourceToCdDaPcmStream(
                streamResolver = streamResolver,
                source = source,
                filename = filename,
                output = baos,
                padToCdDaSector = true,
                onBytesWritten = null
            )
            val pcmBytes = baos.toByteArray()
            val actualSectors = (pcmTotal / CD_SECTOR_SIZE.toLong()).coerceAtLeast(1L)
            val exactDurationMs = (actualSectors * 1000L) / 75L
            val cdgBytes = CdgLyricsEngine.generateCdgFileBytes(
                rawLyricsText = rawLyricsText,
                trackTitle = trackTitle,
                artist = artist,
                durationMs = exactDurationMs,
                palette = palette
            )
            val subEncoder = CdSubchannelEngine.TrackSubchannelStreamEncoder(
                cdgFileBytes = cdgBytes,
                trackNumber = trackNumber,
                controlBits = controlBits,
                index00PauseFrames = index00PauseFrames,
                discStartLba = trackStartLba
            )
            var totalOutBytes = 0L
            for (secIdx in 0L until actualSectors) {
                pcmSector.fill(0)
                val off = (secIdx * CD_SECTOR_SIZE.toLong()).toInt()
                if (off < pcmBytes.size) {
                    val copyLen = minOf(CD_SECTOR_SIZE, pcmBytes.size - off)
                    System.arraycopy(pcmBytes, off, pcmSector, 0, copyLen)
                }
                output.write(pcmSector, 0, CD_SECTOR_SIZE)
                subEncoder.encodeNextSectorSubcode(secIdx, subBuf, 0)
                output.write(subBuf, 0, CdSubchannelEngine.SUBCHANNEL_BYTES_PER_SECTOR)
                totalOutBytes += (CD_SECTOR_SIZE + CdSubchannelEngine.SUBCHANNEL_BYTES_PER_SECTOR)
            }
            onBytesWritten?.invoke(totalOutBytes)
            output.flush()
            return actualSectors to cdgBytes
        }
    }

    fun buildWavHeader44(pcmDataBytes: Long): ByteArray {
        val header = ByteArray(44)
        val riffSize = (36L + pcmDataBytes).coerceAtMost(0xFFFFFFFFL)
        val dataSize = pcmDataBytes.coerceAtMost(0xFFFFFFFFL)
        val byteRate = CD_SAMPLE_RATE.toLong() * CD_CHANNELS * (CD_BITS_PER_SAMPLE / 8)
        val blockAlign = CD_CHANNELS * (CD_BITS_PER_SAMPLE / 8)

        System.arraycopy("RIFF".toByteArray(StandardCharsets.US_ASCII), 0, header, 0, 4)
        BinaryPrimitives.putU32LE(header, 4, riffSize)
        System.arraycopy("WAVE".toByteArray(StandardCharsets.US_ASCII), 0, header, 8, 4)
        System.arraycopy("fmt ".toByteArray(StandardCharsets.US_ASCII), 0, header, 12, 4)
        BinaryPrimitives.putU32LE(header, 16, 16L) // PCM fmt chunk size
        BinaryPrimitives.putU16LE(header, 20, 1) // AudioFormat = 1 (PCM)
        BinaryPrimitives.putU16LE(header, 22, CD_CHANNELS)
        BinaryPrimitives.putU32LE(header, 24, CD_SAMPLE_RATE.toLong())
        BinaryPrimitives.putU32LE(header, 28, byteRate)
        BinaryPrimitives.putU16LE(header, 32, blockAlign)
        BinaryPrimitives.putU16LE(header, 34, CD_BITS_PER_SAMPLE)
        System.arraycopy("data".toByteArray(StandardCharsets.US_ASCII), 0, header, 36, 4)
        BinaryPrimitives.putU32LE(header, 40, dataSize)
        return header
    }

    private suspend fun decodeSourceToCdDaPcmStream(
        streamResolver: ContentStreamResolver,
        source: FileContentSource,
        filename: String,
        output: OutputStream,
        padToCdDaSector: Boolean,
        onBytesWritten: ((Long) -> Unit)?
    ): Long {
        val probe = ByteArray(16)
        val probeLen = streamResolver.openStream(source).use { it.read(probe) }
        val ext = filename.substringAfterLast('.', "").uppercase()
        val magic4 = if (probeLen >= 4) String(probe, 0, 4, StandardCharsets.US_ASCII) else ""
        val sub4 = if (probeLen >= 12) String(probe, 8, 4, StandardCharsets.US_ASCII) else ""

        val sectorTailStream = SectorTrackingOutputStream(output, CD_SECTOR_SIZE, onBytesWritten)

        var decodedViaDirectParser = false
        if (magic4 == "RIFF" && sub4 == "WAVE") {
            decodedViaDirectParser = tryDecodePcmWav(streamResolver, source, sectorTailStream)
        } else if (magic4 == "FORM" && (sub4 == "AIFF" || sub4 == "AIFC")) {
            decodedViaDirectParser = tryDecodeAiff(streamResolver, source, sub4 == "AIFC", sectorTailStream)
        }

        if (!decodedViaDirectParser) {
            val ctx = streamResolver.context
                ?: throw IOException("Unsupported container or compressed format '$ext' in pure-JVM environment; use PCM WAV/AIFF or run on Android device.")
            decodeViaMediaCodec(ctx, streamResolver, source, filename, sectorTailStream)
        }

        if (padToCdDaSector) {
            sectorTailStream.padToSectorBoundary()
        }
        sectorTailStream.flush()
        return sectorTailStream.totalWrittenBytes
    }

    private suspend fun tryDecodePcmWav(
        streamResolver: ContentStreamResolver,
        source: FileContentSource,
        out: OutputStream
    ): Boolean {
        streamResolver.openStream(source).use { ins ->
            val riffHeader = readExactOrNull(ins, 12) ?: return false
            if (String(riffHeader, 0, 4, StandardCharsets.US_ASCII) != "RIFF" ||
                String(riffHeader, 8, 4, StandardCharsets.US_ASCII) != "WAVE"
            ) return false

            var audioFormat = 0
            var channels = 0
            var sampleRate = 0
            var bitsPerSample = 0
            var fmtFound = false

            while (true) {
                currentCoroutineContext().ensureActive()
                val chunkHdr = readExactOrNull(ins, 8) ?: return false
                val chunkId = String(chunkHdr, 0, 4, StandardCharsets.US_ASCII)
                val chunkSize = BinaryPrimitives.getU32LE(chunkHdr, 4)

                when (chunkId) {
                    "fmt " -> {
                        val fmtBytes = readExactOrNull(ins, chunkSize.toInt().coerceIn(16, 4096)) ?: return false
                        audioFormat = BinaryPrimitives.getU16LE(fmtBytes, 0)
                        channels = BinaryPrimitives.getU16LE(fmtBytes, 2)
                        sampleRate = BinaryPrimitives.getU32LE(fmtBytes, 4).toInt()
                        bitsPerSample = BinaryPrimitives.getU16LE(fmtBytes, 14)
                        if (audioFormat == 0xFFFE && fmtBytes.size >= 26) {
                            audioFormat = BinaryPrimitives.getU16LE(fmtBytes, 24)
                        }
                        if ((chunkSize and 1L) != 0L) skipExact(ins, 1L)
                        fmtFound = true
                    }
                    "data" -> {
                        if (!fmtFound) return false
                        val isPcm = audioFormat == 1 && bitsPerSample in setOf(8, 16, 24, 32)
                        val isFloat = audioFormat == 3 && bitsPerSample == 32
                        if ((!isPcm && !isFloat) || channels <= 0 || sampleRate <= 0) {
                            return false // Hand off ADPCM / compressed WAV to MediaCodec
                        }
                        resamplePcmStream(
                            input = ins,
                            meta = AudioPcmStreamMeta(
                                sampleRate = sampleRate,
                                channels = channels,
                                bitsPerSample = bitsPerSample,
                                isBigEndian = false,
                                isFloat = isFloat,
                                dataLengthBytes = chunkSize
                            ),
                            out = out
                        )
                        return true
                    }
                    else -> {
                        val toSkip = chunkSize + (chunkSize and 1L)
                        skipExact(ins, toSkip)
                    }
                }
            }
        }
    }

    private suspend fun tryDecodeAiff(
        streamResolver: ContentStreamResolver,
        source: FileContentSource,
        isAifc: Boolean,
        out: OutputStream
    ): Boolean {
        streamResolver.openStream(source).use { ins ->
            val formHdr = readExactOrNull(ins, 12) ?: return false
            if (String(formHdr, 0, 4, StandardCharsets.US_ASCII) != "FORM") return false
            val formType = String(formHdr, 8, 4, StandardCharsets.US_ASCII)
            if (formType != "AIFF" && formType != "AIFC") return false

            var channels = 0
            var sampleRate = 0
            var bitsPerSample = 0
            var bigEndian = true
            var isFloat = false
            var commFound = false

            while (true) {
                currentCoroutineContext().ensureActive()
                val chunkHdr = readExactOrNull(ins, 8) ?: return false
                val chunkId = String(chunkHdr, 0, 4, StandardCharsets.US_ASCII)
                val chunkSize = getU32BE(chunkHdr, 0 + 4)

                when (chunkId) {
                    "COMM" -> {
                        val sizeInt = chunkSize.toInt().coerceIn(18, 4096)
                        val comm = readExactOrNull(ins, sizeInt) ?: return false
                        channels = getU16BE(comm, 0)
                        bitsPerSample = getU16BE(comm, 6)
                        sampleRate = decodeIeee80Extended(comm, 8).roundToInt()
                        if (isAifc && comm.size >= 22) {
                            val compression = String(comm, 18, 4, StandardCharsets.US_ASCII)
                            when (compression) {
                                "NONE" -> { bigEndian = true; isFloat = false }
                                "sowt" -> { bigEndian = false; isFloat = false }
                                "fl32", "FL32" -> { bigEndian = true; isFloat = true }
                                else -> return false // Compressed AIFC -> hand off to MediaCodec
                            }
                        }
                        if ((chunkSize and 1L) != 0L) skipExact(ins, 1L)
                        commFound = true
                    }
                    "SSND" -> {
                        if (!commFound || channels <= 0 || sampleRate <= 0) return false
                        val ssndHdr = readExactOrNull(ins, 8) ?: return false
                        val dataOffset = getU32BE(ssndHdr, 0)
                        if (dataOffset > 0L) skipExact(ins, dataOffset)
                        val payloadBytes = (chunkSize - 8L - dataOffset).coerceAtLeast(0L)
                        if (bitsPerSample !in setOf(8, 16, 24, 32)) return false
                        resamplePcmStream(
                            input = ins,
                            meta = AudioPcmStreamMeta(
                                sampleRate = sampleRate,
                                channels = channels,
                                bitsPerSample = bitsPerSample,
                                isBigEndian = bigEndian,
                                isFloat = isFloat,
                                dataLengthBytes = payloadBytes
                            ),
                            out = out
                        )
                        return true
                    }
                    else -> {
                        val toSkip = chunkSize + (chunkSize and 1L)
                        skipExact(ins, toSkip)
                    }
                }
            }
        }
    }

    private suspend fun resamplePcmStream(
        input: InputStream,
        meta: AudioPcmStreamMeta,
        out: OutputStream
    ) {
        val bytesPerSample = meta.bitsPerSample / 8
        val frameSize = bytesPerSample * meta.channels
        if (frameSize <= 0) return

        // Fast pass-through if already 44,100 Hz 16-bit LE Stereo PCM
        if (meta.sampleRate == CD_SAMPLE_RATE && meta.channels == 2 && meta.bitsPerSample == 16 && !meta.isBigEndian && !meta.isFloat) {
            val buf = ByteArray(64 * 1024)
            var remaining = meta.dataLengthBytes
            while (remaining > 0L) {
                currentCoroutineContext().ensureActive()
                val toRead = minOf(buf.size.toLong(), remaining).toInt()
                val n = input.read(buf, 0, toRead)
                if (n <= 0) break
                val aligned = n - (n % 4)
                if (aligned > 0) out.write(buf, 0, aligned)
                remaining -= n
            }
            return
        }

        val resampler = StreamingStereoResampler(meta.sampleRate, CD_SAMPLE_RATE, out)
        val rawBuf = ByteArray(frameSize * 2048)
        var remaining = meta.dataLengthBytes
        while (remaining > 0L) {
            currentCoroutineContext().ensureActive()
            val maxBytes = minOf(rawBuf.size.toLong(), remaining).toInt()
            val n = readUpToFrameMultiple(input, rawBuf, maxBytes, frameSize)
            if (n < frameSize) break
            remaining -= n
            val frameCount = n / frameSize
            for (f in 0 until frameCount) {
                val base = f * frameSize
                var leftSum = 0.0f
                var rightSum = 0.0f
                if (meta.channels == 1) {
                    val s = readNormalizedSample(rawBuf, base, meta)
                    leftSum = s
                    rightSum = s
                } else {
                    leftSum = readNormalizedSample(rawBuf, base, meta)
                    rightSum = readNormalizedSample(rawBuf, base + bytesPerSample, meta)
                    if (meta.channels > 2) {
                        for (c in 2 until meta.channels) {
                            val extra = readNormalizedSample(rawBuf, base + c * bytesPerSample, meta) * 0.5f
                            leftSum += extra
                            rightSum += extra
                        }
                    }
                }
                resampler.pushInputFrame(leftSum.coerceIn(-1f, 1f), rightSum.coerceIn(-1f, 1f))
            }
        }
        resampler.finish()
    }

    private fun readNormalizedSample(buf: ByteArray, offset: Int, meta: AudioPcmStreamMeta): Float {
        if (meta.isFloat && meta.bitsPerSample == 32) {
            val bits = if (meta.isBigEndian) getU32BE(buf, offset).toInt() else BinaryPrimitives.getU32LE(buf, offset).toInt()
            return Float.fromBits(bits).coerceIn(-1f, 1f)
        }
        return when (meta.bitsPerSample) {
            8 -> {
                if (meta.isBigEndian) {
                    // AIFF 8-bit PCM is signed
                    buf[offset].toInt() / 128.0f
                } else {
                    // WAV 8-bit PCM is unsigned 0..255
                    ((buf[offset].toInt() and 0xFF) - 128) / 128.0f
                }
            }
            16 -> {
                val v = if (meta.isBigEndian) {
                    ((buf[offset].toInt() shl 8) or (buf[offset + 1].toInt() and 0xFF)).toShort().toInt()
                } else {
                    ((buf[offset + 1].toInt() shl 8) or (buf[offset].toInt() and 0xFF)).toShort().toInt()
                }
                v / 32768.0f
            }
            24 -> {
                val raw = if (meta.isBigEndian) {
                    (buf[offset].toInt() shl 16) or
                        ((buf[offset + 1].toInt() and 0xFF) shl 8) or
                        (buf[offset + 2].toInt() and 0xFF)
                } else {
                    (buf[offset + 2].toInt() shl 16) or
                        ((buf[offset + 1].toInt() and 0xFF) shl 8) or
                        (buf[offset].toInt() and 0xFF)
                }
                raw / 8388608.0f
            }
            32 -> {
                val raw = if (meta.isBigEndian) {
                    getU32BE(buf, offset).toInt()
                } else {
                    BinaryPrimitives.getU32LE(buf, offset).toInt()
                }
                raw / 2147483648.0f
            }
            else -> 0f
        }
    }

    private suspend fun decodeViaMediaCodec(
        context: Context,
        streamResolver: ContentStreamResolver,
        source: FileContentSource,
        filename: String,
        out: OutputStream
    ) {
        var tempInputFile: File? = null
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            when (source) {
                is FileContentSource.SafUri -> extractor.setDataSource(context, source.uri, null)
                is FileContentSource.LocalFile -> extractor.setDataSource(source.path)
                else -> {
                    val ext = filename.substringAfterLast('.', "tmp")
                    val temp = File(context.cacheDir, "discforge_src_${UUID.randomUUID()}.$ext")
                    tempInputFile = temp
                    streamResolver.openStream(source).use { ins ->
                        FileOutputStream(temp).use { fos ->
                            val copyBuf = ByteArray(64 * 1024)
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val n = ins.read(copyBuf)
                                if (n <= 0) break
                                fos.write(copyBuf, 0, n)
                            }
                        }
                    }
                    extractor.setDataSource(temp.absolutePath)
                }
            }

            var audioTrackIdx = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIdx = i
                    trackFormat = fmt
                    break
                }
            }
            if (audioTrackIdx < 0 || trackFormat == null) {
                throw IOException("No audio track found in '$filename'")
            }

            extractor.selectTrack(audioTrackIdx)
            val mime = trackFormat.getString(MediaFormat.KEY_MIME)
                ?: throw IOException("Missing MIME type for '$filename'")

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(trackFormat, null, null, 0)
            codec.start()

            var sampleRate = trackFormat.getIntegerOrDefault(MediaFormat.KEY_SAMPLE_RATE, CD_SAMPLE_RATE)
            var channels = trackFormat.getIntegerOrDefault(MediaFormat.KEY_CHANNEL_COUNT, 2)
            var isFloatPcm = false
            var resampler = StreamingStereoResampler(sampleRate, CD_SAMPLE_RATE, out)

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                currentCoroutineContext().ensureActive()

                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec.outputFormat
                        sampleRate = outFmt.getIntegerOrDefault(MediaFormat.KEY_SAMPLE_RATE, sampleRate)
                        channels = outFmt.getIntegerOrDefault(MediaFormat.KEY_CHANNEL_COUNT, channels)
                        val pcmEncoding = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                            outFmt.getIntegerOrDefault(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
                        } else {
                            AudioFormat.ENCODING_PCM_16BIT
                        }
                        isFloatPcm = pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT
                        resampler = StreamingStereoResampler(sampleRate, CD_SAMPLE_RATE, out)
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            pumpCodecPcmBuffer(outBuf, channels, isFloatPcm, sampleRate, resampler)
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }
            resampler.finish()
        } catch (e: IOException) {
            throw e
        } catch (e: Exception) {
            throw IOException("Audio decode failed for '$filename': ${e.localizedMessage ?: e::class.java.simpleName}", e)
        } finally {
            try { codec?.stop() } catch (_: Exception) {}
            try { codec?.release() } catch (_: Exception) {}
            try { extractor.release() } catch (_: Exception) {}
            tempInputFile?.delete()
        }
    }

    private fun pumpCodecPcmBuffer(
        buf: ByteBuffer,
        channels: Int,
        isFloatPcm: Boolean,
        sampleRate: Int,
        resampler: StreamingStereoResampler
    ) {
        val leBuf = buf.order(ByteOrder.LITTLE_ENDIAN)
        if (!isFloatPcm && channels == 2 && sampleRate == CD_SAMPLE_RATE) {
            // Zero-resampling fast copy
            val raw = ByteArray(leBuf.remaining())
            leBuf.get(raw)
            resampler.writeDirect16BitStereoLe(raw)
            return
        }

        if (isFloatPcm) {
            val floats = leBuf.asFloatBuffer()
            val ch = channels.coerceAtLeast(1)
            val totalFrames = floats.remaining() / ch
            for (f in 0 until totalFrames) {
                val l = floats.get(f * ch).coerceIn(-1f, 1f)
                val r = if (ch > 1) floats.get(f * ch + 1).coerceIn(-1f, 1f) else l
                resampler.pushInputFrame(l, r)
            }
        } else {
            val shorts = leBuf.asShortBuffer()
            val ch = channels.coerceAtLeast(1)
            val totalFrames = shorts.remaining() / ch
            for (f in 0 until totalFrames) {
                val l = shorts.get(f * ch) / 32768.0f
                val r = if (ch > 1) shorts.get(f * ch + 1) / 32768.0f else l
                resampler.pushInputFrame(l, r)
            }
        }
    }

    private class StreamingStereoResampler(
        private val srcRate: Int,
        private val dstRate: Int,
        private val out: OutputStream
    ) {
        private val step = srcRate.toDouble() / dstRate.toDouble()
        private var srcPos = 0.0
        private var havePrev = false
        private var prevL = 0f
        private var prevR = 0f
        private var totalInputFrames = 0L
        private val chunkBuf = ByteArray(8192)
        private var chunkPos = 0

        fun writeDirect16BitStereoLe(bytes: ByteArray) {
            flushChunk()
            out.write(bytes)
        }

        fun pushInputFrame(curL: Float, curR: Float) {
            if (!havePrev) {
                prevL = curL
                prevR = curR
                havePrev = true
                emitFrame(curL, curR)
                srcPos += step
                totalInputFrames = 1L
                return
            }

            if (srcRate == dstRate) {
                emitFrame(curL, curR)
                prevL = curL
                prevR = curR
                totalInputFrames++
                return
            }

            val curIdx = totalInputFrames.toDouble()
            while (srcPos <= curIdx) {
                val frac = (srcPos - (curIdx - 1.0)).coerceIn(0.0, 1.0).toFloat()
                val l = prevL + (curL - prevL) * frac
                val r = prevR + (curR - prevR) * frac
                emitFrame(l, r)
                srcPos += step
            }
            prevL = curL
            prevR = curR
            totalInputFrames++
        }

        fun finish() {
            flushChunk()
        }

        private fun emitFrame(l: Float, r: Float) {
            val sL = (l * 32767.0f).roundToInt().coerceIn(-32768, 32767)
            val sR = (r * 32767.0f).roundToInt().coerceIn(-32768, 32767)
            if (chunkPos + 4 > chunkBuf.size) flushChunk()
            chunkBuf[chunkPos++] = (sL and 0xFF).toByte()
            chunkBuf[chunkPos++] = ((sL ushr 8) and 0xFF).toByte()
            chunkBuf[chunkPos++] = (sR and 0xFF).toByte()
            chunkBuf[chunkPos++] = ((sR ushr 8) and 0xFF).toByte()
        }

        private fun flushChunk() {
            if (chunkPos > 0) {
                out.write(chunkBuf, 0, chunkPos)
                chunkPos = 0
            }
        }
    }

    private class SectorTrackingOutputStream(
        private val delegate: OutputStream,
        private val sectorSize: Int,
        private val onBytesWritten: ((Long) -> Unit)?
    ) : OutputStream() {
        var totalWrittenBytes: Long = 0L
            private set

        override fun write(b: Int) {
            delegate.write(b)
            totalWrittenBytes++
            if ((totalWrittenBytes and 0xFFFFL) == 0L) onBytesWritten?.invoke(totalWrittenBytes)
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            delegate.write(b, off, len)
            totalWrittenBytes += len
            onBytesWritten?.invoke(totalWrittenBytes)
        }

        fun padToSectorBoundary() {
            val rem = (totalWrittenBytes % sectorSize).toInt()
            if (rem != 0) {
                val pad = ByteArray(sectorSize - rem)
                write(pad, 0, pad.size)
            }
        }

        override fun flush() {
            delegate.flush()
        }
    }

    private fun readExactOrNull(ins: InputStream, count: Int): ByteArray? {
        if (count <= 0) return ByteArray(0)
        val buf = ByteArray(count)
        var pos = 0
        while (pos < count) {
            val n = ins.read(buf, pos, count - pos)
            if (n < 0) return null
            pos += n
        }
        return buf
    }

    private fun readUpToFrameMultiple(ins: InputStream, buf: ByteArray, maxBytes: Int, frameSize: Int): Int {
        val target = maxBytes - (maxBytes % frameSize)
        if (target <= 0) return 0
        var pos = 0
        while (pos < target) {
            val n = ins.read(buf, pos, target - pos)
            if (n < 0) break
            pos += n
        }
        return pos - (pos % frameSize)
    }

    private fun skipExact(ins: InputStream, bytes: Long) {
        var rem = bytes
        val trash = ByteArray(4096)
        while (rem > 0L) {
            val n = ins.read(trash, 0, minOf(trash.size.toLong(), rem).toInt())
            if (n <= 0) break
            rem -= n
        }
    }

    private fun getU16BE(buf: ByteArray, offset: Int): Int =
        ((buf[offset].toInt() and 0xFF) shl 8) or (buf[offset + 1].toInt() and 0xFF)

    private fun getU32BE(buf: ByteArray, offset: Int): Long =
        ((buf[offset].toLong() and 0xFF) shl 24) or
            ((buf[offset + 1].toLong() and 0xFF) shl 16) or
            ((buf[offset + 2].toLong() and 0xFF) shl 8) or
            (buf[offset + 3].toLong() and 0xFF)

    private fun decodeIeee80Extended(buf: ByteArray, offset: Int): Double {
        val expon = ((buf[offset].toInt() and 0x7F) shl 8) or (buf[offset + 1].toInt() and 0xFF)
        var hiMant = 0L
        for (i in 0 until 4) {
            hiMant = (hiMant shl 8) or (buf[offset + 2 + i].toLong() and 0xFF)
        }
        var loMant = 0L
        for (i in 0 until 4) {
            loMant = (loMant shl 8) or (buf[offset + 6 + i].toLong() and 0xFF)
        }
        if (expon == 0 && hiMant == 0L && loMant == 0L) return 0.0
        val e = expon - 16383
        val value = hiMant.toDouble() * 2.0.pow(e - 31) + loMant.toDouble() * 2.0.pow(e - 63)
        return if ((buf[offset].toInt() and 0x80) != 0) -value else value
    }

    private fun MediaFormat.getIntegerOrDefault(key: String, defaultVal: Int): Int {
        return if (containsKey(key)) getInteger(key) else defaultVal
    }
}

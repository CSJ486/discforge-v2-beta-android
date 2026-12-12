package com.example.engine

import android.content.Context
import com.example.model.*
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.zip.ZipInputStream

object VcdAuthoringEngine {

    const val VCD_TEMPLATE_ZIP = "templates/vcd_template.zip"
    private val LEGACY_ROOT_FILES_UPPER = setOf("AUTORUN.INF", "VCD_PLAY.EXE", "DESKTOP.INI")

    fun loadVcdTemplateTree(
        context: Context,
        volumeLabel: String,
        preserveLegacyAutorunFiles: Boolean
    ): DiscFolder {
        return context.assets.open(VCD_TEMPLATE_ZIP).use { raw ->
            loadVcdTemplateFromStream(raw, volumeLabel, preserveLegacyAutorunFiles)
        }
    }

    private data class RawZipEntry(
        val path: String,
        val isDirectory: Boolean,
        val bytes: ByteArray
    )

    fun loadVcdTemplateFromStream(
        zipStream: java.io.InputStream,
        volumeLabel: String,
        preserveLegacyAutorunFiles: Boolean
    ): DiscFolder {
        val rawEntries = mutableListOf<RawZipEntry>()

        ZipInputStream(zipStream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val normalized = entry.name
                    .replace('\\', '/')
                    .removePrefix("./")
                    .trim('/')
                val isDir = entry.isDirectory || entry.name.endsWith("/") || entry.name.endsWith("\\")
                val topSegment = normalized.substringBefore('/')
                val leafName = normalized.substringAfterLast('/')
                val isJunk = normalized.isEmpty() ||
                    topSegment.equals("__MACOSX", ignoreCase = true) ||
                    leafName.equals(".DS_Store", ignoreCase = true) ||
                    leafName.equals("Thumbs.db", ignoreCase = true)

                if (!isJunk) {
                    val data = if (isDir) ByteArray(0) else zis.readBytes()
                    rawEntries.add(RawZipEntry(normalized, isDir, data))
                }
                entry = zis.nextEntry
            }
        }

        // If the user zipped a wrapper folder (e.g. "MyVcdTemplate/VCD/INFO.VCD"), strip that single prefix
        val hasDirectVcd = rawEntries.any {
            it.path.substringBefore('/').equals("VCD", ignoreCase = true)
        }
        val topSegments = rawEntries.map { it.path.substringBefore('/') }.distinct()
        val wrapperPrefix = if (!hasDirectVcd && topSegments.size == 1) {
            val candidate = topSegments.first()
            val nestedHasVcd = rawEntries.any {
                it.path.startsWith("$candidate/", ignoreCase = true) &&
                    it.path.substringAfter('/').substringBefore('/').equals("VCD", ignoreCase = true)
            }
            if (nestedHasVcd) "$candidate/" else ""
        } else ""

        val rootId = "root"
        val folderMap = linkedMapOf<String, DiscFolder>()
        val childrenByParent = linkedMapOf<String, MutableList<DiscEntry>>()
        val seenFiles = hashSetOf<String>()
        childrenByParent[""] = mutableListOf()

        fun ensureFolder(path: String): String {
            val clean = path.trim('/')
            if (clean.isEmpty()) return ""
            if (folderMap.containsKey(clean)) return clean
            val parentPath = clean.substringBeforeLast('/', "")
            if (parentPath.isNotEmpty()) ensureFolder(parentPath)
            val name = clean.substringAfterLast('/')
            val id = "vcd_dir_$clean"
            folderMap[clean] = DiscFolder(
                id = id,
                name = name,
                parentId = if (parentPath.isEmpty()) rootId else "vcd_dir_$parentPath"
            )
            childrenByParent.getOrPut(clean) { mutableListOf() }
            return clean
        }

        val wrapperDirName = wrapperPrefix.trimEnd('/')
        for (raw in rawEntries) {
            if (wrapperDirName.isNotEmpty() && raw.path.equals(wrapperDirName, ignoreCase = true)) {
                continue
            }
            val entryName = if (wrapperPrefix.isNotEmpty() && raw.path.startsWith(wrapperPrefix, ignoreCase = true)) {
                raw.path.substring(wrapperPrefix.length).trim('/')
            } else {
                raw.path
            }
            if (entryName.isEmpty()) continue

            if (raw.isDirectory) {
                ensureFolder(entryName)
            } else {
                val isLegacy = entryName.uppercase() in LEGACY_ROOT_FILES_UPPER
                if (!isLegacy || preserveLegacyAutorunFiles) {
                    val dedupKey = entryName.lowercase()
                    if (!seenFiles.add(dedupKey)) continue

                    val parentPath = entryName.substringBeforeLast('/', "")
                    if (parentPath.isNotEmpty()) ensureFolder(parentPath)
                    val fileName = entryName.substringAfterLast('/')
                    val finalBytes = when {
                        entryName.equals("VCD/INFO.VCD", ignoreCase = true) -> buildInfoVcd(volumeLabel, trackCount = 0)
                        entryName.equals("VCD/ENTRIES.VCD", ignoreCase = true) -> buildEntriesVcd(emptyList())
                        else -> raw.bytes
                    }
                    val parentId = if (parentPath.isEmpty()) rootId else "vcd_dir_$parentPath"
                    val file = DiscFile(
                        id = "vcd_file_${UUID.randomUUID()}",
                        name = fileName,
                        parentId = parentId,
                        source = FileContentSource.InMemoryBytes(finalBytes),
                        isTemplateLegacyFile = isLegacy
                    )
                    childrenByParent.getOrPut(parentPath) { mutableListOf() }.add(file)
                }
            }
        }

        fun assemble(path: String): DiscFolder {
            val folder = if (path.isEmpty()) {
                DiscFolder(id = rootId, name = "ROOT", parentId = null)
            } else {
                folderMap[path]!!
            }
            val subFolderPaths = folderMap.keys.filter { it.substringBeforeLast('/', "") == path }
            val subFolders = subFolderPaths.map { assemble(it) }
            val files = childrenByParent[path].orEmpty()
            return folder.copy(children = subFolders + files)
        }

        return regenerateVcdControlFiles(assemble(""), volumeLabel)
    }

    fun regenerateVcdControlFiles(
        root: DiscFolder,
        volumeLabel: String
    ): DiscFolder {
        val mpegAvFolder = root.children
            .filterIsInstance<DiscFolder>()
            .firstOrNull { it.name.equals("MPEGAV", ignoreCase = true) }
        val videoTracks = mpegAvFolder?.children
            ?.filterIsInstance<DiscFile>()
            ?.filter { DiscFormatRules.isRecognizedVcdMedia(it.extension) }
            .orEmpty()

        val newInfo = buildInfoVcd(volumeLabel, videoTracks.size)
        val newEntries = buildEntriesVcd(videoTracks)

        return root.copy(
            children = root.children.map { child ->
                if (child is DiscFolder && child.name.equals("VCD", ignoreCase = true)) {
                    child.copy(
                        children = child.children.map { vcdItem ->
                            if (vcdItem is DiscFile && vcdItem.name.equals("INFO.VCD", ignoreCase = true)) {
                                vcdItem.copy(source = FileContentSource.InMemoryBytes(newInfo))
                            } else if (vcdItem is DiscFile && vcdItem.name.equals("ENTRIES.VCD", ignoreCase = true)) {
                                vcdItem.copy(source = FileContentSource.InMemoryBytes(newEntries))
                            } else vcdItem
                        }
                    )
                } else child
            }
        )
    }

    fun evaluateVcdCompliance(
        root: DiscFolder,
        fsConfig: FileSystemConfig
    ): String {
        val mpegAv = root.children.filterIsInstance<DiscFolder>()
            .firstOrNull { it.name.equals("MPEGAV", ignoreCase = true) }
        val videoCount = mpegAv?.children?.filterIsInstance<DiscFile>()
            ?.count { DiscFormatRules.isRecognizedVcdMedia(it.extension) } ?: 0

        return when {
            videoCount == 0 ->
                "VCD 2.0 Folder-Layout Template (MPEGAV/ is empty; supported: .mpg, .mpeg, .dat, .avi, .m2v)"
            !fsConfig.outputFormat.isRaw2352 ->
                "VCD Layout + Control Metadata ($videoCount track(s)), exported as Mode 1 ISO. Select BIN/CUE Mode 2 XA for hardware VCD players."
            else ->
                "VCD 2.0 BIN/CUE Mode 2/XA Structure ($videoCount video track(s) indexed in ENTRIES.VCD & INFO.VCD)"
        }
    }

    private fun buildInfoVcd(volumeLabel: String, trackCount: Int): ByteArray {
        val buf = ByteArray(2048)
        val sig = "VIDEO_CD".toByteArray(StandardCharsets.US_ASCII)
        System.arraycopy(sig, 0, buf, 0, sig.size)
        buf[8] = 2 // VCD 2.0
        buf[9] = 0
        val label = volumeLabel.uppercase().take(16).padEnd(16, ' ').toByteArray(StandardCharsets.US_ASCII)
        System.arraycopy(label, 0, buf, 10, 16)
        // Disc count = 1, disc seq = 1
        buf[26] = 1; buf[27] = 0
        buf[28] = 1; buf[29] = 0
        // Status flags & track count hint
        buf[30] = trackCount.coerceAtMost(99).toByte()
        return buf
    }

    private fun buildEntriesVcd(tracks: List<DiscFile>): ByteArray {
        val buf = ByteArray(2048)
        val sig = "ENTRYVCD".toByteArray(StandardCharsets.US_ASCII)
        System.arraycopy(sig, 0, buf, 0, sig.size)
        buf[8] = 2
        buf[9] = 0
        val count = tracks.size.coerceAtMost(500)
        buf[10] = (count and 0xFF).toByte()
        buf[11] = ((count ushr 8) and 0xFF).toByte()
        var currentSector = 450L // Standard lead-in + track 1 ISO offset
        for (i in 0 until count) {
            val offset = 12 + i * 4
            buf[offset] = (i + 2).toByte() // Track number (Track 2+)
            val min = ((currentSector / 75) / 60).toInt()
            val sec = ((currentSector / 75) % 60).toInt()
            val frm = (currentSector % 75).toInt()
            buf[offset + 1] = BinaryPrimitives.intToBcd(min)
            buf[offset + 2] = BinaryPrimitives.intToBcd(sec)
            buf[offset + 3] = BinaryPrimitives.intToBcd(frm)
            val trackSectors = ((tracks[i].source.sizeBytes + 2323L) / 2324L).coerceAtLeast(150L)
            currentSector += trackSectors
        }
        return buf
    }
}

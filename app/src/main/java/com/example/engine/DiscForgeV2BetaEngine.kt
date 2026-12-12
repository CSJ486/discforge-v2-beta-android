package com.example.engine

import com.example.model.DiscDiffEntryStatus
import com.example.model.DiscDiffFileEntry
import com.example.model.DiscImageDiffReport
import com.example.model.DiscManifestEntry
import com.example.model.DiscManifestFormat
import com.example.model.DiscManifestReport
import com.example.model.DiscRejoinReport
import com.example.model.DiscSplitReport
import com.example.model.InspectedDiscEntry
import com.example.model.SplitVolumePartInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.CRC32

/**
 * DiscForge v2 (Beta) Engine — offline optical disc comparison (diff),
 * multi-volume image splitter & rejoiner, and archival manifest generator (SFV/SHA-256/JSON/CSV).
 */
object DiscForgeV2BetaEngine {

    private const val STREAM_BUFFER_BYTES = 131_072

    // ---------------- 1. ISO / Disc Image Compare (Diff) ----------------

    suspend fun compareDiscImages(
        reader: IsoImageReader,
        sourceA: RandomAccessSectorSource,
        nameA: String,
        sourceB: RandomAccessSectorSource,
        nameB: String,
        deepHashVerify: Boolean = true,
        onProgress: ((Float, String) -> Unit)? = null
    ): DiscImageDiffReport = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        onProgress?.invoke(0.05f, "Inspecting Image A ($nameA)...")
        val infoA = reader.inspectImage(sourceA, nameA, "")
        currentCoroutineContext().ensureActive()

        onProgress?.invoke(0.20f, "Inspecting Image B ($nameB)...")
        val infoB = reader.inspectImage(sourceB, nameB, "")
        currentCoroutineContext().ensureActive()

        val filesA = infoA.entries
            .filterNot { it.isDirectory }
            .associateBy { normalizeDiscPath(it.path) }
        val filesB = infoB.entries
            .filterNot { it.isDirectory }
            .associateBy { normalizeDiscPath(it.path) }

        val allPaths = (filesA.keys + filesB.keys).sorted()
        val totalPaths = allPaths.size.coerceAtLeast(1)
        val diffEntries = ArrayList<DiscDiffFileEntry>(allPaths.size)

        var identicalCount = 0
        var modifiedCount = 0
        var addedCount = 0
        var removedCount = 0

        allPaths.forEachIndexed { idx, path ->
            currentCoroutineContext().ensureActive()
            val entryA = filesA[path]
            val entryB = filesB[path]
            val frac = 0.22f + (idx.toFloat() / totalPaths.toFloat()) * 0.76f
            if (idx % 4 == 0 || idx == allPaths.lastIndex) {
                onProgress?.invoke(frac, "Comparing ${idx + 1}/$totalPaths: ${path.substringAfterLast('/')}")
            }

            when {
                entryA != null && entryB == null -> {
                    removedCount++
                    diffEntries += DiscDiffFileEntry(
                        path = path,
                        status = DiscDiffEntryStatus.REMOVED_FROM_A,
                        sizeA = entryA.sizeBytes,
                        sizeB = null,
                        detail = "Present only in Image A (${CapacityCalculator.formatBytes(entryA.sizeBytes)})"
                    )
                }
                entryA == null && entryB != null -> {
                    addedCount++
                    diffEntries += DiscDiffFileEntry(
                        path = path,
                        status = DiscDiffEntryStatus.ADDED_IN_B,
                        sizeA = null,
                        sizeB = entryB.sizeBytes,
                        detail = "Added in Image B (${CapacityCalculator.formatBytes(entryB.sizeBytes)})"
                    )
                }
                entryA != null && entryB != null -> {
                    if (entryA.sizeBytes != entryB.sizeBytes) {
                        modifiedCount++
                        diffEntries += DiscDiffFileEntry(
                            path = path,
                            status = DiscDiffEntryStatus.MODIFIED,
                            sizeA = entryA.sizeBytes,
                            sizeB = entryB.sizeBytes,
                            detail = "Size changed: ${CapacityCalculator.formatBytes(entryA.sizeBytes)} -> ${CapacityCalculator.formatBytes(entryB.sizeBytes)}"
                        )
                    } else if (deepHashVerify) {
                        val crcA = computeEntryCrc32Hex(reader, sourceA, entryA)
                        val crcB = computeEntryCrc32Hex(reader, sourceB, entryB)
                        if (crcA == crcB) {
                            identicalCount++
                            diffEntries += DiscDiffFileEntry(
                                path = path,
                                status = DiscDiffEntryStatus.IDENTICAL,
                                sizeA = entryA.sizeBytes,
                                sizeB = entryB.sizeBytes,
                                crc32A = crcA,
                                crc32B = crcB,
                                detail = "Byte-exact match (CRC32 $crcA)"
                            )
                        } else {
                            modifiedCount++
                            diffEntries += DiscDiffFileEntry(
                                path = path,
                                status = DiscDiffEntryStatus.MODIFIED,
                                sizeA = entryA.sizeBytes,
                                sizeB = entryB.sizeBytes,
                                crc32A = crcA,
                                crc32B = crcB,
                                detail = "Content hash mismatch: $crcA vs $crcB"
                            )
                        }
                    } else {
                        identicalCount++
                        diffEntries += DiscDiffFileEntry(
                            path = path,
                            status = DiscDiffEntryStatus.IDENTICAL,
                            sizeA = entryA.sizeBytes,
                            sizeB = entryB.sizeBytes,
                            detail = "Same path & size (${CapacityCalculator.formatBytes(entryA.sizeBytes)})"
                        )
                    }
                }
            }
        }

        // Order differences first for rapid review
        val sortedEntries = diffEntries.sortedWith(
            compareBy<DiscDiffFileEntry> {
                when (it.status) {
                    DiscDiffEntryStatus.MODIFIED -> 0
                    DiscDiffEntryStatus.ADDED_IN_B -> 1
                    DiscDiffEntryStatus.REMOVED_FROM_A -> 2
                    DiscDiffEntryStatus.IDENTICAL -> 3
                }
            }.thenBy { it.path }
        )

        onProgress?.invoke(1.0f, "Comparison complete")
        DiscImageDiffReport(
            imageAName = nameA,
            imageBName = nameB,
            imageALabel = infoA.volumeLabel,
            imageBLabel = infoB.volumeLabel,
            imageAFilesystem = infoA.filesystemSummary,
            imageBFilesystem = infoB.filesystemSummary,
            imageABytes = infoA.totalImageBytes,
            imageBBytes = infoB.totalImageBytes,
            imageASectors = infoA.sectorCount,
            imageBSectors = infoB.sectorCount,
            imageABootable = infoA.isBootable,
            imageBBootable = infoB.isBootable,
            deepHashVerified = deepHashVerify,
            identicalCount = identicalCount,
            modifiedCount = modifiedCount,
            addedCount = addedCount,
            removedCount = removedCount,
            entries = sortedEntries,
            elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
        )
    }

    fun formatDiffReportText(report: DiscImageDiffReport): String = buildString {
        appendLine("DiscForge v2 (Beta) — Optical Disc Image Diff Report")
        appendLine("====================================================")
        appendLine("Image A: ${report.imageAName} | Label: ${report.imageALabel} | FS: ${report.imageAFilesystem} | ${report.imageABytes} B (${report.imageASectors} sectors)")
        appendLine("Image B: ${report.imageBName} | Label: ${report.imageBLabel} | FS: ${report.imageBFilesystem} | ${report.imageBBytes} B (${report.imageBSectors} sectors)")
        appendLine("Deep CRC-32 Verification: ${if (report.deepHashVerified) "Enabled" else "Size-only"}")
        appendLine("Summary: ${report.identicalCount} Identical | ${report.modifiedCount} Modified | ${report.addedCount} Added in B | ${report.removedCount} Only in A")
        appendLine("Elapsed: ${report.elapsedMs} ms")
        appendLine()
        report.entries.forEach { e ->
            val tag = when (e.status) {
                DiscDiffEntryStatus.IDENTICAL -> "[=]"
                DiscDiffEntryStatus.MODIFIED -> "[~]"
                DiscDiffEntryStatus.ADDED_IN_B -> "[+]"
                DiscDiffEntryStatus.REMOVED_FROM_A -> "[-]"
            }
            appendLine("$tag ${e.path}  (${e.detail})")
        }
    }

    // ---------------- 2. Multi-Volume Image Splitter & Rejoiner ----------------

    suspend fun splitStreamToVolumes(
        inputStream: InputStream,
        totalBytes: Long,
        sourceFilename: String,
        chunkSizeBytes: Long,
        openPartStream: (partFilename: String) -> OutputStream,
        writeSfvManifest: ((manifestFilename: String, content: String) -> Unit)? = null,
        onProgress: ((Float, String) -> Unit)? = null
    ): DiscSplitReport = withContext(Dispatchers.IO) {
        require(chunkSizeBytes >= 4096L) { "Chunk size must be at least 4096 bytes" }
        val startMs = System.currentTimeMillis()
        val buf = ByteArray(STREAM_BUFFER_BYTES)
        val fullSha256 = MessageDigest.getInstance("SHA-256")
        val parts = mutableListOf<SplitVolumePartInfo>()

        var partIndex = 0
        var totalProcessed = 0L
        var curOut: OutputStream? = null
        var curPartName = ""
        var curPartBytes = 0L
        var curPartCrc = CRC32()
        var lastEmit = 0L

        fun closeCurrentPart() {
            curOut?.let { os ->
                os.flush()
                os.close()
                parts += SplitVolumePartInfo(
                    partIndex = partIndex,
                    filename = curPartName,
                    sizeBytes = curPartBytes,
                    crc32Hex = String.format(Locale.US, "%08X", curPartCrc.value)
                )
            }
            curOut = null
            curPartBytes = 0L
            curPartCrc = CRC32()
        }

        try {
            while (true) {
                currentCoroutineContext().ensureActive()
                val read = inputStream.read(buf)
                if (read <= 0) break

                fullSha256.update(buf, 0, read)
                var offset = 0
                var remaining = read

                while (remaining > 0) {
                    if (curOut == null) {
                        partIndex++
                        curPartName = String.format(Locale.US, "%s.%03d", sourceFilename, partIndex)
                        curOut = openPartStream(curPartName)
                        curPartBytes = 0L
                        curPartCrc = CRC32()
                    }
                    val roomInPart = (chunkSizeBytes - curPartBytes).coerceAtLeast(0L)
                    val toWrite = minOf(remaining.toLong(), roomInPart).toInt()
                    if (toWrite > 0) {
                        curOut!!.write(buf, offset, toWrite)
                        curPartCrc.update(buf, offset, toWrite)
                        curPartBytes += toWrite
                        offset += toWrite
                        remaining -= toWrite
                        totalProcessed += toWrite
                    }
                    if (curPartBytes >= chunkSizeBytes) {
                        closeCurrentPart()
                    }
                }

                val now = System.currentTimeMillis()
                if (now - lastEmit > 100L) {
                    lastEmit = now
                    val frac = if (totalBytes > 0L) (totalProcessed.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.98f) else 0.5f
                    onProgress?.invoke(frac, "Writing part $partIndex ($curPartName)...")
                }
            }
            closeCurrentPart()
        } catch (t: Throwable) {
            runCatching { curOut?.close() }
            throw t
        }

        val shaHex = bytesToHexLower(fullSha256.digest())
        var manifestName: String? = null
        if (writeSfvManifest != null && parts.isNotEmpty()) {
            manifestName = "$sourceFilename.sfv"
            val sfv = buildString {
                appendLine("; DiscForge v2 (Beta) Multi-Volume Split Verification Manifest")
                appendLine("; Source: $sourceFilename ($totalProcessed bytes)")
                appendLine("; Source SHA-256: $shaHex")
                appendLine("; Parts: ${parts.size}")
                parts.forEach { p ->
                    appendLine("${p.filename} ${p.crc32Hex}")
                }
            }
            writeSfvManifest(manifestName, sfv)
        }

        onProgress?.invoke(1.0f, "Split complete (${parts.size} parts)")
        DiscSplitReport(
            sourceFilename = sourceFilename,
            totalBytes = totalProcessed,
            chunkSizeBytes = chunkSizeBytes,
            parts = parts,
            sourceSha256 = shaHex,
            manifestFilename = manifestName,
            elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
        )
    }

    fun <T> sortSplitPartsNaturally(items: List<T>, nameSelector: (T) -> String): List<T> {
        val trailingNumRegex = Regex("""\.(\d+)$""")
        return items.sortedWith(
            compareBy<T>(
                { trailingNumRegex.find(nameSelector(it))?.groupValues?.getOrNull(1)?.toLongOrNull() ?: Long.MAX_VALUE },
                { nameSelector(it).lowercase(Locale.ROOT) }
            )
        )
    }

    suspend fun rejoinSplitVolumes(
        orderedParts: List<Pair<String, () -> InputStream>>,
        outputStream: OutputStream,
        outputFilename: String,
        expectedTotalBytes: Long = 0L,
        onProgress: ((Float, String) -> Unit)? = null
    ): DiscRejoinReport = withContext(Dispatchers.IO) {
        require(orderedParts.isNotEmpty()) { "Select at least one split part to rejoin" }
        val startMs = System.currentTimeMillis()
        val buf = ByteArray(STREAM_BUFFER_BYTES)
        val sha256 = MessageDigest.getInstance("SHA-256")
        var totalWritten = 0L
        var lastEmit = 0L

        orderedParts.forEachIndexed { idx, (partName, opener) ->
            currentCoroutineContext().ensureActive()
            onProgress?.invoke(
                if (expectedTotalBytes > 0L) (totalWritten.toFloat() / expectedTotalBytes.toFloat()).coerceIn(0f, 0.99f)
                else (idx.toFloat() / orderedParts.size.toFloat()),
                "Rejoining part ${idx + 1}/${orderedParts.size}: $partName"
            )
            opener().use { ins ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val n = ins.read(buf)
                    if (n <= 0) break
                    outputStream.write(buf, 0, n)
                    sha256.update(buf, 0, n)
                    totalWritten += n
                    val now = System.currentTimeMillis()
                    if (expectedTotalBytes > 0L && now - lastEmit > 120L) {
                        lastEmit = now
                        onProgress?.invoke(
                            (totalWritten.toFloat() / expectedTotalBytes.toFloat()).coerceIn(0f, 0.99f),
                            "Rejoining part ${idx + 1}/${orderedParts.size}: $partName"
                        )
                    }
                }
            }
        }
        outputStream.flush()
        onProgress?.invoke(1.0f, "Rejoin complete")
        DiscRejoinReport(
            outputFilename = outputFilename,
            partCount = orderedParts.size,
            totalBytes = totalWritten,
            sha256Hex = bytesToHexLower(sha256.digest()),
            elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
        )
    }

    // ---------------- 3. Archival Manifest Generator (SFV / SHA-256 / JSON / CSV) ----------------

    suspend fun generateDiscManifest(
        reader: IsoImageReader,
        source: RandomAccessSectorSource,
        filename: String,
        computeSha256: Boolean = true,
        onProgress: ((Float, String) -> Unit)? = null
    ): DiscManifestReport = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        onProgress?.invoke(0.05f, "Inspecting optical disc filesystem...")
        val info = reader.inspectImage(source, filename, "")
        val sorted = info.entries.sortedBy { normalizeDiscPath(it.path) }
        val total = sorted.size.coerceAtLeast(1)
        val results = ArrayList<DiscManifestEntry>(sorted.size)

        sorted.forEachIndexed { idx, entry ->
            currentCoroutineContext().ensureActive()
            val normPath = normalizeDiscPath(entry.path)
            if (idx % 3 == 0 || idx == sorted.lastIndex) {
                onProgress?.invoke(
                    0.10f + (idx.toFloat() / total.toFloat()) * 0.88f,
                    "Hashing ${idx + 1}/$total: ${entry.name}"
                )
            }
            if (entry.isDirectory) {
                results += DiscManifestEntry(
                    path = normPath,
                    isDirectory = true,
                    sizeBytes = 0L,
                    extentLba = entry.extentLba,
                    crc32Hex = "",
                    sha256Hex = ""
                )
            } else {
                val (crc, sha) = computeEntryHashes(reader, source, entry, computeSha256)
                results += DiscManifestEntry(
                    path = normPath,
                    isDirectory = false,
                    sizeBytes = entry.sizeBytes,
                    extentLba = entry.extentLba,
                    crc32Hex = crc,
                    sha256Hex = sha
                )
            }
        }

        onProgress?.invoke(1.0f, "Manifest ready (${info.fileCount} files)")
        DiscManifestReport(
            sourceFilename = filename,
            volumeLabel = info.volumeLabel,
            filesystemSummary = info.filesystemSummary,
            totalImageBytes = info.totalImageBytes,
            sectorCount = info.sectorCount,
            fileCount = info.fileCount,
            directoryCount = info.directoryCount,
            entries = results,
            elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
        )
    }

    fun formatManifest(report: DiscManifestReport, format: DiscManifestFormat): String {
        val filesOnly = report.entries.filterNot { it.isDirectory }
        return when (format) {
            DiscManifestFormat.SFV -> buildString {
                appendLine("; DiscForge v2 (Beta) SFV Verification Manifest")
                appendLine("; Image: ${report.sourceFilename}")
                appendLine("; Volume: ${report.volumeLabel} | FS: ${report.filesystemSummary}")
                appendLine("; Files: ${report.fileCount} | Size: ${report.totalImageBytes} bytes")
                filesOnly.forEach { f ->
                    appendLine("${f.path.removePrefix("/")} ${f.crc32Hex}")
                }
            }
            DiscManifestFormat.SHA256 -> buildString {
                appendLine("# DiscForge v2 (Beta) SHA-256 Verification Manifest")
                appendLine("# Image: ${report.sourceFilename} (${report.volumeLabel})")
                filesOnly.forEach { f ->
                    val hash = f.sha256Hex.ifBlank { f.crc32Hex }
                    appendLine("$hash  ${f.path.removePrefix("/")}")
                }
            }
            DiscManifestFormat.CSV -> buildString {
                appendLine("path,type,size_bytes,extent_lba,crc32,sha256")
                report.entries.forEach { e ->
                    val escapedPath = "\"${e.path.replace("\"", "\"\"")}\""
                    val type = if (e.isDirectory) "DIR" else "FILE"
                    appendLine("$escapedPath,$type,${e.sizeBytes},${e.extentLba},${e.crc32Hex},${e.sha256Hex}")
                }
            }
            DiscManifestFormat.JSON -> buildString {
                appendLine("{")
                appendLine("  \"generator\": \"DiscForge v2 (Beta)\",")
                appendLine("  \"sourceFilename\": \"${jsonEscape(report.sourceFilename)}\",")
                appendLine("  \"volumeLabel\": \"${jsonEscape(report.volumeLabel)}\",")
                appendLine("  \"filesystem\": \"${jsonEscape(report.filesystemSummary)}\",")
                appendLine("  \"totalImageBytes\": ${report.totalImageBytes},")
                appendLine("  \"sectorCount\": ${report.sectorCount},")
                appendLine("  \"fileCount\": ${report.fileCount},")
                appendLine("  \"directoryCount\": ${report.directoryCount},")
                appendLine("  \"entries\": [")
                report.entries.forEachIndexed { idx, e ->
                    val comma = if (idx < report.entries.lastIndex) "," else ""
                    appendLine(
                        "    {\"path\": \"${jsonEscape(e.path)}\", \"isDirectory\": ${e.isDirectory}, \"sizeBytes\": ${e.sizeBytes}, \"extentLba\": ${e.extentLba}, \"crc32\": \"${e.crc32Hex}\", \"sha256\": \"${e.sha256Hex}\"}$comma"
                    )
                }
                appendLine("  ]")
                appendLine("}")
            }
        }
    }

    private suspend fun computeEntryCrc32Hex(
        reader: IsoImageReader,
        source: RandomAccessSectorSource,
        entry: InspectedDiscEntry
    ): String {
        val crc = CRC32()
        val sink = object : OutputStream() {
            override fun write(b: Int) { crc.update(b) }
            override fun write(b: ByteArray, off: Int, len: Int) { crc.update(b, off, len) }
        }
        reader.extractEntryToStream(source, entry, sink)
        return String.format(Locale.US, "%08X", crc.value)
    }

    private suspend fun computeEntryHashes(
        reader: IsoImageReader,
        source: RandomAccessSectorSource,
        entry: InspectedDiscEntry,
        computeSha256: Boolean
    ): Pair<String, String> {
        val crc = CRC32()
        val sha = if (computeSha256) MessageDigest.getInstance("SHA-256") else null
        val sink = object : OutputStream() {
            override fun write(b: Int) {
                crc.update(b)
                sha?.update(b.toByte())
            }
            override fun write(b: ByteArray, off: Int, len: Int) {
                crc.update(b, off, len)
                sha?.update(b, off, len)
            }
        }
        reader.extractEntryToStream(source, entry, sink)
        val crcHex = String.format(Locale.US, "%08X", crc.value)
        val shaHex = sha?.let { bytesToHexLower(it.digest()) }.orEmpty()
        return crcHex to shaHex
    }

    private fun normalizeDiscPath(raw: String): String {
        val trimmed = raw.trim().replace('\\', '/')
        return if (trimmed.startsWith("/")) trimmed else "/$trimmed"
    }

    private fun jsonEscape(s: String): String = buildString(s.length) {
        for (ch in s) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
    }

    private fun bytesToHexLower(bytes: ByteArray): String = buildString(bytes.size * 2) {
        for (b in bytes) {
            append(String.format(Locale.US, "%02x", b.toInt() and 0xFF))
        }
    }
}

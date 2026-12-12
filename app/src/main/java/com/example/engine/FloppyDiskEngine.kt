package com.example.engine

import com.example.engine.BinaryPrimitives.putAsciiPadded
import com.example.engine.BinaryPrimitives.putU16LE
import com.example.engine.BinaryPrimitives.putU32LE
import com.example.model.FileContentSource
import com.example.model.FloppyPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.Calendar
import java.util.TimeZone

data class FloppyGeometry(
    val tracks: Int,
    val heads: Int,
    val sectorsPerTrack: Int,
    val mediaByte: Int,
    val sectorsPerCluster: Int,
    val rootDirEntries: Int,
    val sectorsPerFat: Int
) {
    val totalSectors: Int get() = tracks * heads * sectorsPerTrack
    val totalBytes: Long get() = totalSectors.toLong() * 512L
}

data class FloppyInputFile(
    val name: String,
    val source: FileContentSource
)

object FloppyDiskEngine {

    private const val SECTOR_SIZE = 512

    fun geometryFromPreset(
        preset: FloppyPreset,
        customTracks: Int = 80,
        customHeads: Int = 2,
        customSpt: Int = 18
    ): FloppyGeometry {
        if (preset != FloppyPreset.CUSTOM) {
            return FloppyGeometry(
                tracks = preset.tracks,
                heads = preset.heads,
                sectorsPerTrack = preset.sectorsPerTrack,
                mediaByte = preset.mediaByte,
                sectorsPerCluster = preset.sectorsPerCluster,
                rootDirEntries = preset.rootDirEntries,
                sectorsPerFat = preset.sectorsPerFat
            )
        }
        val tracks = customTracks.coerceIn(40, 160)
        val heads = customHeads.coerceIn(1, 2)
        val spt = customSpt.coerceIn(8, 36)
        val totalSecs = tracks * heads * spt
        val spc = if (totalSecs > 3200) 2 else 1
        val estClusters = (totalSecs / spc).coerceAtLeast(10)
        val fatBytes = ((estClusters + 2) * 3 + 1) / 2
        val spf = ((fatBytes + SECTOR_SIZE - 1) / SECTOR_SIZE).coerceIn(1, 12)
        return FloppyGeometry(
            tracks = tracks,
            heads = heads,
            sectorsPerTrack = spt,
            mediaByte = 0xF0,
            sectorsPerCluster = spc,
            rootDirEntries = 224,
            sectorsPerFat = spf
        )
    }

    suspend fun buildFloppyImageBytes(
        streamResolver: ContentStreamResolver?,
        geometry: FloppyGeometry,
        volumeLabel: String = "DISCFORGE",
        oemName: String = "MSDOS5.0",
        files: List<FloppyInputFile> = emptyList(),
        writeBootablePromptStub: Boolean = true
    ): ByteArray = withContext(Dispatchers.Default) {
        val baos = ByteArrayOutputStream(geometry.totalBytes.coerceAtMost(8L * 1024L * 1024L).toInt())
        writeFloppyImage(
            streamResolver = streamResolver,
            geometry = geometry,
            volumeLabel = volumeLabel,
            oemName = oemName,
            files = files,
            writeBootablePromptStub = writeBootablePromptStub,
            outputStream = baos
        )
        baos.toByteArray()
    }

    suspend fun writeFloppyImage(
        streamResolver: ContentStreamResolver?,
        geometry: FloppyGeometry,
        volumeLabel: String = "DISCFORGE",
        oemName: String = "MSDOS5.0",
        files: List<FloppyInputFile> = emptyList(),
        writeBootablePromptStub: Boolean = true,
        outputStream: OutputStream,
        onProgress: ((Long, Long) -> Unit)? = null
    ) = withContext(Dispatchers.IO) {
        val totalSectors = geometry.totalSectors
        val totalBytes = geometry.totalBytes
        val cleanLabel = sanitizeFatLabel(volumeLabel)

        val rootDirSectors = ((geometry.rootDirEntries * 32) + SECTOR_SIZE - 1) / SECTOR_SIZE
        val dataStartSector = 1 + (2 * geometry.sectorsPerFat) + rootDirSectors
        val clusterBytes = geometry.sectorsPerCluster * SECTOR_SIZE
        val maxDataClusters = ((totalSectors - dataStartSector) / geometry.sectorsPerCluster).coerceAtLeast(0)

        // FAT12 table (single copy, mirrored identically to FAT2)
        val fatSizeBytes = geometry.sectorsPerFat * SECTOR_SIZE
        val fatTable = ByteArray(fatSizeBytes)
        setFat12Entry(fatTable, 0, 0xF00 or (geometry.mediaByte and 0xFF))
        setFat12Entry(fatTable, 1, 0xFFF)

        val rootDirBytes = ByteArray(rootDirSectors * SECTOR_SIZE)
        var rootSlot = 0

        // Slot 0: Volume Label entry (attribute 0x08)
        if (cleanLabel.isNotBlank()) {
            putAsciiPadded(rootDirBytes, 0, 11, cleanLabel, 0x20)
            rootDirBytes[11] = 0x08
            val (dosTime, dosDate) = currentDosDateTime()
            putU16LE(rootDirBytes, 22, dosTime)
            putU16LE(rootDirBytes, 24, dosDate)
            rootSlot = 1
        }

        // Allocate clusters & prepare data image buffer for files
        val dataRegionBytes = ByteArray((totalSectors - dataStartSector).coerceAtLeast(0) * SECTOR_SIZE)
        val usedNames = mutableSetOf<String>()
        var nextCluster = 2
        val (dosTime, dosDate) = currentDosDateTime()

        for (file in files) {
            currentCoroutineContext().ensureActive()
            if (rootSlot >= geometry.rootDirEntries) break
            val fileSize = file.source.sizeBytes
            val neededClusters = if (fileSize <= 0L) 0 else {
                ((fileSize + clusterBytes - 1L) / clusterBytes).toInt()
            }
            if (nextCluster - 2 + neededClusters > maxDataClusters) {
                throw IllegalStateException("Floppy image capacity (${totalBytes / 1024} KB) exceeded while adding '${file.name}'.")
            }

            val firstCluster = if (neededClusters > 0) nextCluster else 0
            if (neededClusters > 0) {
                val resolver = streamResolver
                    ?: throw IllegalStateException("ContentStreamResolver is required when adding files to floppy.")
                var remaining = fileSize
                var clusterOffsetBytes = (firstCluster - 2) * clusterBytes
                resolver.openStream(file.source).use { ins ->
                    val buf = ByteArray(4096)
                    while (remaining > 0L) {
                        currentCoroutineContext().ensureActive()
                        val toRead = minOf(buf.size.toLong(), remaining).toInt()
                        val n = ins.read(buf, 0, toRead)
                        if (n <= 0) break
                        System.arraycopy(buf, 0, dataRegionBytes, clusterOffsetBytes, n)
                        clusterOffsetBytes += n
                        remaining -= n
                    }
                }
                for (c in 0 until neededClusters) {
                    val curC = firstCluster + c
                    val nextC = if (c == neededClusters - 1) 0xFFF else curC + 1
                    setFat12Entry(fatTable, curC, nextC)
                }
                nextCluster += neededClusters
            }

            val dosName83 = toUniqueFat83Name(file.name, usedNames)
            val entryOff = rootSlot * 32
            System.arraycopy(dosName83, 0, rootDirBytes, entryOff, 11)
            val upper = file.name.uppercase()
            val attr = when {
                upper == "IO.SYS" || upper == "MSDOS.SYS" || upper == "IBMBIO.COM" || upper == "IBMDOS.COM" -> 0x27 // Arch + Sys + Hid + RO
                else -> 0x20 // Archive
            }
            rootDirBytes[entryOff + 11] = attr.toByte()
            putU16LE(rootDirBytes, entryOff + 14, dosTime)
            putU16LE(rootDirBytes, entryOff + 16, dosDate)
            putU16LE(rootDirBytes, entryOff + 18, dosDate)
            putU16LE(rootDirBytes, entryOff + 22, dosTime)
            putU16LE(rootDirBytes, entryOff + 24, dosDate)
            putU16LE(rootDirBytes, entryOff + 26, firstCluster)
            putU32LE(rootDirBytes, entryOff + 28, fileSize)
            rootSlot++
        }

        val bootSector = buildBootSector(
            geometry = geometry,
            volumeLabel = cleanLabel,
            oemName = oemName,
            writeBootablePromptStub = writeBootablePromptStub
        )

        outputStream.write(bootSector)
        onProgress?.invoke(512L, totalBytes)
        outputStream.write(fatTable)
        outputStream.write(fatTable)
        outputStream.write(rootDirBytes)

        var writtenData = 0
        val chunk = 16_384
        while (writtenData < dataRegionBytes.size) {
            currentCoroutineContext().ensureActive()
            val len = minOf(chunk, dataRegionBytes.size - writtenData)
            outputStream.write(dataRegionBytes, writtenData, len)
            writtenData += len
            val doneBytes = (dataStartSector.toLong() * SECTOR_SIZE) + writtenData
            onProgress?.invoke(doneBytes, totalBytes)
        }
        outputStream.flush()
    }

    private fun buildBootSector(
        geometry: FloppyGeometry,
        volumeLabel: String,
        oemName: String,
        writeBootablePromptStub: Boolean
    ): ByteArray {
        val sec = ByteArray(SECTOR_SIZE)
        // Standard FAT12 short jump + NOP (EB 3C 90)
        sec[0] = 0xEB.toByte()
        sec[1] = 0x3C
        sec[2] = 0x90.toByte()
        putAsciiPadded(sec, 3, 8, oemName.ifBlank { "MSDOS5.0" }, 0x20)

        // DOS 2.0 / 3.31 BPB
        putU16LE(sec, 11, SECTOR_SIZE) // bytes per sector
        sec[13] = geometry.sectorsPerCluster.toByte()
        putU16LE(sec, 14, 1) // reserved sectors
        sec[16] = 2 // number of FATs
        putU16LE(sec, 17, geometry.rootDirEntries)
        val totalSecs = geometry.totalSectors
        if (totalSecs <= 0xFFFF) {
            putU16LE(sec, 19, totalSecs)
            putU32LE(sec, 32, 0L)
        } else {
            putU16LE(sec, 19, 0)
            putU32LE(sec, 32, totalSecs.toLong())
        }
        sec[21] = (geometry.mediaByte and 0xFF).toByte()
        putU16LE(sec, 22, geometry.sectorsPerFat)
        putU16LE(sec, 24, geometry.sectorsPerTrack)
        putU16LE(sec, 26, geometry.heads)
        putU32LE(sec, 28, 0L) // hidden sectors

        // Extended BPB (DOS 4.0+)
        sec[36] = 0x00 // physical drive number (A:)
        sec[37] = 0x00
        sec[38] = 0x29 // extended boot signature
        val serial = (System.currentTimeMillis() xor 0x44465247L) and 0xFFFFFFFFL
        putU32LE(sec, 39, serial)
        putAsciiPadded(sec, 43, 11, volumeLabel.ifBlank { "NO NAME" }, 0x20)
        putAsciiPadded(sec, 54, 8, "FAT12   ", 0x20)

        if (writeBootablePromptStub) {
            // Valid real-mode x86 bootstrap at offset 0x3E (prints banner + waits for keypress + INT 19h reboot)
            val msg = "\r\nDiscForge FAT12 Floppy - Non-system disk.\r\nPress any key to reboot...\r\n\u0000"
            val msgBytes = msg.toByteArray(StandardCharsets.US_ASCII)
            val codeStart = 0x3E
            val msgOffset = 0x7C00 + codeStart + 22
            val code = byteArrayOf(
                0xFA.toByte(),                         // cli
                0x31, 0xC0.toByte(),                   // xor ax, ax
                0x8E.toByte(), 0xD8.toByte(),          // mov ds, ax
                0xBE.toByte(),                         // mov si, msgOffset
                (msgOffset and 0xFF).toByte(),
                ((msgOffset ushr 8) and 0xFF).toByte(),
                0xFC.toByte(),                         // cld
                0xAC.toByte(),                         // lodsb
                0x08, 0xC0.toByte(),                   // or al, al
                0x74, 0x06,                            // jz +6
                0xB4.toByte(), 0x0E,                   // mov ah, 0Eh
                0xCD.toByte(), 0x10,                   // int 10h
                0xEB.toByte(), 0xF5.toByte(),          // jmp -11
                0x30, 0xE4.toByte(),                   // xor ah, ah
                0xCD.toByte(), 0x16,                   // int 16h (wait key)
                0xCD.toByte(), 0x19                    // int 19h (reboot)
            )
            // Adjust msgOffset cleanly to match exact code.size = 26
            val exactMsgAddr = 0x7C00 + codeStart + code.size
            code[6] = (exactMsgAddr and 0xFF).toByte()
            code[7] = ((exactMsgAddr ushr 8) and 0xFF).toByte()
            System.arraycopy(code, 0, sec, codeStart, code.size)
            System.arraycopy(msgBytes, 0, sec, codeStart + code.size, minOf(msgBytes.size, 510 - (codeStart + code.size)))
        }

        sec[510] = 0x55
        sec[511] = 0xAA.toByte()
        return sec
    }

    private fun setFat12Entry(fat: ByteArray, cluster: Int, value: Int) {
        val byteOffset = cluster + (cluster ushr 1)
        if (byteOffset + 1 >= fat.size) return
        val v = value and 0xFFF
        if ((cluster and 1) == 0) {
            fat[byteOffset] = (v and 0xFF).toByte()
            fat[byteOffset + 1] = ((fat[byteOffset + 1].toInt() and 0xF0) or ((v ushr 8) and 0x0F)).toByte()
        } else {
            fat[byteOffset] = ((fat[byteOffset].toInt() and 0x0F) or ((v and 0x0F) shl 4)).toByte()
            fat[byteOffset + 1] = ((v ushr 4) and 0xFF).toByte()
        }
    }

    private fun sanitizeFatLabel(input: String): String {
        val clean = input.uppercase().map { c ->
            if (c in 'A'..'Z' || c in '0'..'9' || c == '_' || c == '-' || c == ' ') c else '_'
        }.joinToString("").trim().take(11)
        return clean.ifBlank { "DISCFORGE" }
    }

    private fun toUniqueFat83Name(rawName: String, used: MutableSet<String>): ByteArray {
        val cleanChar = { c: Char ->
            val u = c.uppercaseChar()
            if (u in 'A'..'Z' || u in '0'..'9' || u in listOf('_', '-', '$', '~', '!')) u else '_'
        }
        val dot = rawName.lastIndexOf('.')
        val rawStem = if (dot > 0) rawName.substring(0, dot) else rawName
        val rawExt = if (dot > 0 && dot < rawName.length - 1) rawName.substring(dot + 1) else ""
        val baseStem = rawStem.map(cleanChar).joinToString("").take(8).ifEmpty { "FILE" }
        val ext = rawExt.map(cleanChar).joinToString("").take(3)

        var stem = baseStem
        var idx = 1
        while (!used.add("$stem.$ext")) {
            val tag = "~$idx"
            stem = baseStem.take((8 - tag.length).coerceAtLeast(1)) + tag
            idx++
        }
        val out = ByteArray(11) { 0x20 }
        val sb = stem.toByteArray(StandardCharsets.US_ASCII)
        System.arraycopy(sb, 0, out, 0, minOf(sb.size, 8))
        val eb = ext.toByteArray(StandardCharsets.US_ASCII)
        System.arraycopy(eb, 0, out, 8, minOf(eb.size, 3))
        return out
    }

    private fun currentDosDateTime(): Pair<Int, Int> {
        val cal = Calendar.getInstance(TimeZone.getDefault())
        val year = (cal.get(Calendar.YEAR) - 1980).coerceIn(0, 127)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val min = cal.get(Calendar.MINUTE)
        val sec = cal.get(Calendar.SECOND) / 2
        val dosTime = (hour shl 11) or (min shl 5) or sec
        val dosDate = (year shl 9) or (month shl 5) or day
        return dosTime to dosDate
    }
}

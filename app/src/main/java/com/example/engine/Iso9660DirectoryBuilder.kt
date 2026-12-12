package com.example.engine

import com.example.engine.BinaryPrimitives.SECTOR_SIZE
import com.example.engine.BinaryPrimitives.putAsciiPadded
import com.example.engine.BinaryPrimitives.putBoth16
import com.example.engine.BinaryPrimitives.putBoth32
import com.example.engine.BinaryPrimitives.putIso17DateTime
import com.example.engine.BinaryPrimitives.putIso7DateTime
import com.example.engine.BinaryPrimitives.putJolietPadded
import com.example.engine.BinaryPrimitives.putU16BE
import com.example.engine.BinaryPrimitives.putU16LE
import com.example.engine.BinaryPrimitives.putU32BE
import com.example.engine.BinaryPrimitives.putU32LE
import com.example.model.*
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

internal data class PlannedFile(
    val file: DiscFile,
    val isoName: String,
    val jolietName: String,
    val rockRidgeName: String,
    var dataStartLba: Long = 0L,
    val sectorCount: Long
)

internal data class PlannedDir(
    val folder: DiscFolder,
    val parent: PlannedDir?,
    val dirNumber: Int,
    val isoName: String,
    val jolietName: String,
    val rockRidgeName: String,
    val subDirs: MutableList<PlannedDir> = mutableListOf(),
    val files: MutableList<PlannedFile> = mutableListOf(),
    var isoDirLba: Long = 0L,
    var isoDirBytes: Int = 0,
    var jolietDirLba: Long = 0L,
    var jolietDirBytes: Int = 0,
    var udfFeRelLba: Long = 0L,
    var udfFidRelLba: Long = 0L,
    var udfFidBytes: Long = 0L,
    var udfUniqueId: Long = 0L
) {
    override fun equals(other: Any?): Boolean = this === other
    override fun hashCode(): Int = System.identityHashCode(this)
    override fun toString(): String = "PlannedDir(dirNumber=$dirNumber, isoName=$isoName, jolietName=$jolietName)"
}

internal object Iso9660DirectoryBuilder {

    private sealed interface DirChildItem {
        val sortKey: String
        data class DirItem(val d: PlannedDir, override val sortKey: String) : DirChildItem
        data class FileItem(val f: PlannedFile, override val sortKey: String) : DirChildItem
    }

    const val MAX_EXTENT_BYTES: Long = 0xFFFFF800L // 4 GiB - 2048 (sector aligned)

    fun buildPathTables(allDirsBfs: List<PlannedDir>, isJoliet: Boolean): Pair<ByteArray, ByteArray> {
        val little = ByteArrayOutputStream()
        val big = ByteArrayOutputStream()

        val orderedDirs = if (!isJoliet) {
            allDirsBfs
        } else {
            val result = mutableListOf<PlannedDir>()
            val q = ArrayDeque<PlannedDir>()
            if (allDirsBfs.isNotEmpty()) {
                q.add(allDirsBfs.first())
                while (q.isNotEmpty()) {
                    val cur = q.removeFirst()
                    result.add(cur)
                    cur.subDirs.sortedBy { it.jolietName }.forEach { q.add(it) }
                }
            }
            result
        }

        val dirNumMap = java.util.IdentityHashMap<PlannedDir, Int>(orderedDirs.size)
        orderedDirs.forEachIndexed { index, d -> dirNumMap[d] = index + 1 }

        for (dir in orderedDirs) {
            val idBytes = if (dir.parent == null) {
                byteArrayOf(0x00)
            } else if (isJoliet) {
                dir.jolietName.toByteArray(StandardCharsets.UTF_16BE)
            } else {
                dir.isoName.toByteArray(StandardCharsets.US_ASCII)
            }
            val len = idBytes.size.coerceAtMost(255)
            val lba = if (isJoliet) dir.jolietDirLba else dir.isoDirLba
            val parentNum = if (dir.parent == null) 1 else (dirNumMap[dir.parent] ?: 1)

            // L-Path record
            little.write(len)
            little.write(0)
            val lbaLe = ByteArray(4).also { putU32LE(it, 0, lba) }
            little.write(lbaLe)
            val parLe = ByteArray(2).also { putU16LE(it, 0, parentNum) }
            little.write(parLe)
            little.write(idBytes, 0, len)
            if (len % 2 == 1) little.write(0)

            // M-Path record
            big.write(len)
            big.write(0)
            val lbaBe = ByteArray(4).also { putU32BE(it, 0, lba) }
            big.write(lbaBe)
            val parBe = ByteArray(2).also { putU16BE(it, 0, parentNum) }
            big.write(parBe)
            big.write(idBytes, 0, len)
            if (len % 2 == 1) big.write(0)
        }

        return little.toByteArray() to big.toByteArray()
    }

    fun buildDirectoryBytes(
        dir: PlannedDir,
        isJoliet: Boolean,
        includeRockRidge: Boolean,
        allowsMultiExtent: Boolean,
        isRoot: Boolean
    ): ByteArray {
        val out = ByteArrayOutputStream()
        val continuationBlocks = ByteArrayOutputStream()

        fun ensureSectorFit(recordLen: Int) {
            val posInSector = out.size() % SECTOR_SIZE
            if (posInSector + recordLen > SECTOR_SIZE) {
                val pad = SECTOR_SIZE - posInSector
                repeat(pad) { out.write(0) }
            }
        }

        val selfLba = if (isJoliet) dir.jolietDirLba else dir.isoDirLba
        val selfSize = if (isJoliet) dir.jolietDirBytes else dir.isoDirBytes
        val parentDir = dir.parent ?: dir
        val parentLba = if (isJoliet) parentDir.jolietDirLba else parentDir.isoDirLba
        val parentSize = if (isJoliet) parentDir.jolietDirBytes else parentDir.isoDirBytes

        // "." entry
        val dotSusp = if (!isJoliet && includeRockRidge) {
            buildSuspEntries(
                isRootDot = isRoot,
                isDir = true,
                name = null,
                timestampMillis = dir.folder.modifiedAtMillis
            )
        } else ByteArray(0)
        val dotRec = createDirectoryRecord(
            identifier = byteArrayOf(0x00),
            extentLba = selfLba,
            dataLength = selfSize.toLong(),
            isDir = true,
            isMultiExtentNonFinal = false,
            timestampMillis = dir.folder.modifiedAtMillis,
            suspBytes = dotSusp
        )
        ensureSectorFit(dotRec.size)
        out.write(dotRec)

        // ".." entry
        val dotDotSusp = if (!isJoliet && includeRockRidge) {
            buildSuspEntries(
                isRootDot = false,
                isDir = true,
                name = null,
                timestampMillis = parentDir.folder.modifiedAtMillis
            )
        } else ByteArray(0)
        val dotDotRec = createDirectoryRecord(
            identifier = byteArrayOf(0x01),
            extentLba = parentLba,
            dataLength = parentSize.toLong(),
            isDir = true,
            isMultiExtentNonFinal = false,
            timestampMillis = parentDir.folder.modifiedAtMillis,
            suspBytes = dotDotSusp
        )
        ensureSectorFit(dotDotRec.size)
        out.write(dotDotRec)

        // Combine subdirs and files sorted by encoded identifier bytes
        val items = mutableListOf<DirChildItem>()
        for (sub in dir.subDirs) {
            val key = if (isJoliet) sub.jolietName else sub.isoName
            items.add(DirChildItem.DirItem(sub, key))
        }
        for (f in dir.files) {
            val key = if (isJoliet) f.jolietName else f.isoName
            items.add(DirChildItem.FileItem(f, key))
        }
        items.sortBy { it.sortKey }

        for (item in items) {
            when (item) {
                is DirChildItem.DirItem -> {
                    val sub = item.d
                    val idBytes = if (isJoliet) {
                        sub.jolietName.toByteArray(StandardCharsets.UTF_16BE)
                    } else {
                        sub.isoName.toByteArray(StandardCharsets.US_ASCII)
                    }
                    val susp = if (!isJoliet && includeRockRidge) {
                        buildSuspEntries(
                            isRootDot = false,
                            isDir = true,
                            name = sub.rockRidgeName,
                            timestampMillis = sub.folder.modifiedAtMillis
                        )
                    } else ByteArray(0)
                    val rec = createDirectoryRecord(
                        identifier = idBytes,
                        extentLba = if (isJoliet) sub.jolietDirLba else sub.isoDirLba,
                        dataLength = (if (isJoliet) sub.jolietDirBytes else sub.isoDirBytes).toLong(),
                        isDir = true,
                        isMultiExtentNonFinal = false,
                        timestampMillis = sub.folder.modifiedAtMillis,
                        suspBytes = susp
                    )
                    ensureSectorFit(rec.size)
                    out.write(rec)
                }
                is DirChildItem.FileItem -> {
                    val pf = item.f
                    val baseId = if (isJoliet) {
                        "${pf.jolietName};1".toByteArray(StandardCharsets.UTF_16BE)
                    } else {
                        "${pf.isoName};1".toByteArray(StandardCharsets.US_ASCII)
                    }
                    val totalSize = pf.file.source.sizeBytes
                    val susp = if (!isJoliet && includeRockRidge) {
                        buildSuspEntries(
                            isRootDot = false,
                            isDir = false,
                            name = pf.rockRidgeName,
                            timestampMillis = pf.file.modifiedAtMillis
                        )
                    } else ByteArray(0)

                    if (totalSize == 0L) {
                        val rec = createDirectoryRecord(
                            identifier = baseId,
                            extentLba = 0L,
                            dataLength = 0L,
                            isDir = false,
                            isMultiExtentNonFinal = false,
                            timestampMillis = pf.file.modifiedAtMillis,
                            suspBytes = susp
                        )
                        ensureSectorFit(rec.size)
                        out.write(rec)
                    } else if (!allowsMultiExtent || totalSize <= MAX_EXTENT_BYTES) {
                        val rec = createDirectoryRecord(
                            identifier = baseId,
                            extentLba = pf.dataStartLba,
                            dataLength = totalSize,
                            isDir = false,
                            isMultiExtentNonFinal = false,
                            timestampMillis = pf.file.modifiedAtMillis,
                            suspBytes = susp
                        )
                        ensureSectorFit(rec.size)
                        out.write(rec)
                    } else {
                        // ISO 9660 Level 3 multi-extent split
                        var remaining = totalSize
                        var currentLba = pf.dataStartLba
                        var first = true
                        while (remaining > 0L) {
                            val chunkLen = minOf(remaining, MAX_EXTENT_BYTES)
                            val nonFinal = remaining > MAX_EXTENT_BYTES
                            val rec = createDirectoryRecord(
                                identifier = baseId,
                                extentLba = currentLba,
                                dataLength = chunkLen,
                                isDir = false,
                                isMultiExtentNonFinal = nonFinal,
                                timestampMillis = pf.file.modifiedAtMillis,
                                suspBytes = if (first) susp else ByteArray(0)
                            )
                            ensureSectorFit(rec.size)
                            out.write(rec)
                            remaining -= chunkLen
                            currentLba += (chunkLen + SECTOR_SIZE - 1) / SECTOR_SIZE
                            first = false
                        }
                    }
                }
            }
        }

        // Pad final sector
        val rem = out.size() % SECTOR_SIZE
        if (rem != 0) {
            repeat(SECTOR_SIZE - rem) { out.write(0) }
        } else if (out.size() == 0) {
            repeat(SECTOR_SIZE) { out.write(0) }
        }
        val extra = continuationBlocks.toByteArray()
        if (extra.isNotEmpty()) out.write(extra)
        return out.toByteArray()
    }

    private fun createDirectoryRecord(
        identifier: ByteArray,
        extentLba: Long,
        dataLength: Long,
        isDir: Boolean,
        isMultiExtentNonFinal: Boolean,
        timestampMillis: Long,
        suspBytes: ByteArray
    ): ByteArray {
        val idLen = identifier.size.coerceAtMost(220)
        val padAfterId = if (idLen % 2 == 0) 1 else 0
        val baseLen = 33 + idLen + padAfterId
        val maxSusp = (254 - baseLen).coerceAtLeast(0)
        val clippedSuspLen = minOf(suspBytes.size, maxSusp)
        var totalLen = baseLen + clippedSuspLen
        if (totalLen % 2 == 1) totalLen++

        val rec = ByteArray(totalLen)
        rec[0] = totalLen.toByte()
        rec[1] = 0 // Extended attribute record length
        putBoth32(rec, 2, extentLba)
        putBoth32(rec, 10, dataLength)
        putIso7DateTime(rec, 18, timestampMillis)
        var flags = if (isDir) 0x02 else 0x00
        if (isMultiExtentNonFinal) flags = flags or 0x80
        rec[25] = flags.toByte()
        rec[26] = 0 // File unit size
        rec[27] = 0 // Interleave gap size
        putBoth16(rec, 28, 1) // Volume sequence number
        rec[32] = idLen.toByte()
        System.arraycopy(identifier, 0, rec, 33, idLen)
        if (clippedSuspLen > 0) {
            System.arraycopy(suspBytes, 0, rec, baseLen, clippedSuspLen)
        }
        return rec
    }

    private fun buildSuspEntries(
        isRootDot: Boolean,
        isDir: Boolean,
        name: String?,
        timestampMillis: Long
    ): ByteArray {
        val out = ByteArrayOutputStream()
        if (isRootDot) {
            // SP (System Use Sharing Protocol Indicator) 7 bytes
            out.write('S'.code)
            out.write('P'.code)
            out.write(7)
            out.write(1)
            out.write(0xBE)
            out.write(0xEF)
            out.write(0)
        }
        // PX (POSIX file attributes) 44 bytes (SUSP 1.12 / RRIP 1.12)
        val px = ByteArray(44)
        px[0] = 'P'.code.toByte()
        px[1] = 'X'.code.toByte()
        px[2] = 44
        px[3] = 1
        val mode = if (isDir) 0x41EDL else 0x81A4L // drwxr-xr-x or -rw-r--r--
        putBoth32(px, 4, mode)
        putBoth32(px, 12, if (isDir) 2L else 1L) // st_nlink
        putBoth32(px, 20, 0L) // uid
        putBoth32(px, 28, 0L) // gid
        putBoth32(px, 36, 1L) // serial
        out.write(px)

        // NM (Alternate Name) if provided and fits cleanly
        if (!name.isNullOrEmpty()) {
            val utf8 = name.toByteArray(StandardCharsets.UTF_8)
            val maxNameBytes = 160
            val clipped = utf8.copyOf(minOf(utf8.size, maxNameBytes))
            val nmLen = 5 + clipped.size
            val nm = ByteArray(nmLen)
            nm[0] = 'N'.code.toByte()
            nm[1] = 'M'.code.toByte()
            nm[2] = nmLen.toByte()
            nm[3] = 1
            nm[4] = 0 // flags
            System.arraycopy(clipped, 0, nm, 5, clipped.size)
            out.write(nm)
        }

        // TF (Timestamps - Modify) 12 bytes
        val tf = ByteArray(12)
        tf[0] = 'T'.code.toByte()
        tf[1] = 'F'.code.toByte()
        tf[2] = 12
        tf[3] = 1
        tf[4] = 0x02 // Modify bit
        putIso7DateTime(tf, 5, timestampMillis)
        out.write(tf)

        return out.toByteArray()
    }

    fun buildVolumeDescriptor(
        type: Int,
        metadata: DiscMetadata,
        totalSectors: Long,
        pathTableBytes: Int,
        lPathLba: Long,
        mPathLba: Long,
        rootDirLba: Long,
        rootDirBytes: Int,
        isJoliet: Boolean,
        copyProtectionEnabled: Boolean = false
    ): ByteArray {
        val sec = ByteArray(SECTOR_SIZE)
        sec[0] = type.toByte()
        putAsciiPadded(sec, 1, 5, "CD001", 0x20)
        sec[6] = 1 // Volume descriptor version
        sec[7] = 0

        if (isJoliet) {
            putJolietPadded(sec, 8, 32, metadata.systemId.ifBlank { "ANDROID DISCFORGE" })
            putJolietPadded(sec, 40, 32, metadata.volumeLabel.take(16).ifBlank { "DISCFORGE" })
            // Escape sequence for Joliet UCS-2 Level 3: %/E
            sec[88] = 0x25
            sec[89] = 0x2F
            sec[90] = 0x45
        } else {
            putAsciiPadded(sec, 8, 32, metadata.systemId.uppercase().ifBlank { "ANDROID_DISCFORGE" })
            putAsciiPadded(sec, 40, 32, metadata.volumeLabel.uppercase().take(32).ifBlank { "DISCFORGE" })
        }

        putBoth32(sec, 80, totalSectors)
        putBoth16(sec, 120, 1) // Volume set size
        putBoth16(sec, 124, 1) // Volume sequence number
        putBoth16(sec, 128, SECTOR_SIZE) // Logical block size
        putBoth32(sec, 132, pathTableBytes.toLong())
        putU32LE(sec, 140, lPathLba)
        putU32BE(sec, 148, mPathLba)

        // Root directory record (34 bytes at offset 156)
        val rootRec = createDirectoryRecord(
            identifier = byteArrayOf(0x00),
            extentLba = rootDirLba,
            dataLength = rootDirBytes.toLong(),
            isDir = true,
            isMultiExtentNonFinal = false,
            timestampMillis = metadata.creationTimestampMillis,
            suspBytes = ByteArray(0)
        )
        System.arraycopy(rootRec, 0, sec, 156, minOf(rootRec.size, 34))

        if (isJoliet) {
            putJolietPadded(sec, 190, 128, metadata.volumeLabel.ifBlank { "DISCFORGE" })
            putJolietPadded(sec, 318, 128, metadata.publisherId)
            putJolietPadded(sec, 446, 128, metadata.publisherId)
            putJolietPadded(sec, 574, 128, metadata.applicationId.ifBlank { "DISCFORGE" })
            putJolietPadded(sec, 702, 36, if (copyProtectionEnabled) "COPY_PROTECTED;1" else "")
            putJolietPadded(sec, 739, 36, if (copyProtectionEnabled) "ANTI_COPY_FLAG" else "")
            putJolietPadded(sec, 776, 36, "")
        } else {
            putAsciiPadded(sec, 190, 128, metadata.volumeLabel.uppercase().ifBlank { "DISCFORGE" })
            putAsciiPadded(sec, 318, 128, metadata.publisherId.uppercase())
            putAsciiPadded(sec, 446, 128, metadata.publisherId.uppercase())
            putAsciiPadded(sec, 574, 128, metadata.applicationId.uppercase().ifBlank { "DISCFORGE" })
            sec.fill(0x20, 702, 813) // Copyright / Abstract / Bibliographic File IDs
            if (copyProtectionEnabled) {
                putAsciiPadded(sec, 702, 37, "COPY_PROTECTED_MEDIA;1")
                putAsciiPadded(sec, 739, 37, "ANTI_COPY_PROTECTED")
            }
        }

        putIso17DateTime(sec, 813, metadata.creationTimestampMillis)
        putIso17DateTime(sec, 830, metadata.creationTimestampMillis)
        sec.fill('0'.code.toByte(), 847, 863) // Expiration unspecified (ECMA-119)
        sec[863] = 0
        putIso17DateTime(sec, 864, metadata.creationTimestampMillis)
        sec[881] = 1 // File structure version
        return sec
    }

    fun buildTerminatorDescriptor(): ByteArray {
        val sec = ByteArray(SECTOR_SIZE)
        sec[0] = 255.toByte()
        putAsciiPadded(sec, 1, 5, "CD001", 0x20)
        sec[6] = 1
        return sec
    }

    fun buildElToritoBootRecord(bootCatalogLba: Long): ByteArray {
        val sec = ByteArray(SECTOR_SIZE)
        sec[0] = 0
        putAsciiPadded(sec, 1, 5, "CD001", 0x20)
        sec[6] = 1
        putAsciiPadded(sec, 7, 32, "EL TORITO SPECIFICATION", 0x00)
        putU32LE(sec, 71, bootCatalogLba)
        return sec
    }

    fun resolveCatalogSectorCount(bootConfig: BootConfig): Int {
        bootConfig.emulationType.fixedSectors?.let { return it }
        if (bootConfig.platform == BootPlatform.EFI) {
            val secs = (bootConfig.bootImageSize + 511L) / 512L
            return if (secs in 1L..65535L) secs.toInt() else 0
        }
        return bootConfig.sectorsToLoad.coerceIn(1, 65535)
    }

    fun resolveSecondaryEfiSectorCount(efiImageSize: Long): Int {
        val secs = (efiImageSize + 511L) / 512L
        return if (secs in 1L..65535L) secs.toInt() else 0
    }

    fun buildElToritoBootCatalog(
        bootConfig: BootConfig,
        bootImageLba: Long,
        efiBootImageLba: Long = 0L,
        systemTypeByte: Int = 0
    ): ByteArray {
        val sec = ByteArray(SECTOR_SIZE)
        // Validation Entry (32 bytes at offset 0)
        sec[0] = 0x01 // Header ID
        sec[1] = bootConfig.platform.code.toByte()
        putAsciiPadded(sec, 4, 24, "DISCFORGE", 0x00)
        sec[30] = 0x55
        sec[31] = 0xAA.toByte()
        var sum = 0
        for (i in 0 until 32 step 2) {
            if (i != 28) {
                sum += BinaryPrimitives.getU16LE(sec, i)
            }
        }
        val checksum = (-sum) and 0xFFFF
        putU16LE(sec, 28, checksum)

        // Initial / Default Entry (32 bytes at offset 32)
        sec[32] = 0x88.toByte() // Bootable
        sec[33] = bootConfig.emulationType.code.toByte()
        val loadSeg = if (bootConfig.platform == BootPlatform.EFI) 0 else bootConfig.loadSegment
        putU16LE(sec, 34, loadSeg and 0xFFFF)
        sec[36] = (systemTypeByte and 0xFF).toByte()
        val sectorCount = resolveCatalogSectorCount(bootConfig)
        putU16LE(sec, 38, sectorCount)
        putU32LE(sec, 40, bootImageLba)

        // Optional UEFI Section Header + Section Entry (Dual BIOS + UEFI boot)
        if (bootConfig.secondaryEfiSource != null && efiBootImageLba > 0L) {
            // Section Header Entry at offset 64
            sec[64] = 0x91.toByte() // Final Section Header
            sec[65] = BootPlatform.EFI.code.toByte()
            putU16LE(sec, 66, 1) // 1 Section Entry follows
            putAsciiPadded(sec, 68, 28, "DISCFORGE EFI", 0x00)

            // Section Entry at offset 96
            sec[96] = 0x88.toByte() // Bootable
            sec[97] = BootEmulationType.NO_EMULATION.code.toByte()
            putU16LE(sec, 98, 0) // Load Segment (0 for UEFI)
            sec[100] = 0
            val efiSecCount = resolveSecondaryEfiSectorCount(bootConfig.secondaryEfiSize)
            putU16LE(sec, 102, efiSecCount)
            putU32LE(sec, 104, efiBootImageLba)
        }

        return sec
    }

    fun patchBootInfoTableSector(
        sector0: ByteArray,
        pvdLba: Long = 16L,
        bootImageLba: Long,
        bootImageLength: Long,
        checksumFromByte64: Long
    ) {
        if (sector0.size < 64) return
        sector0.fill(0, 8, 64)
        putU32LE(sector0, 8, pvdLba)
        putU32LE(sector0, 12, bootImageLba)
        putU32LE(sector0, 16, bootImageLength)
        putU32LE(sector0, 20, checksumFromByte64 and 0xFFFFFFFFL)
    }
}


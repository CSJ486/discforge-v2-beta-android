package com.example.engine

import com.example.engine.BinaryPrimitives.SECTOR_SIZE
import com.example.engine.BinaryPrimitives.encodeUdfCs0Identifier
import com.example.engine.BinaryPrimitives.putAsciiPadded
import com.example.engine.BinaryPrimitives.putU16LE
import com.example.engine.BinaryPrimitives.putU32LE
import com.example.engine.BinaryPrimitives.putU64LE
import com.example.engine.BinaryPrimitives.putUdfDString
import com.example.engine.BinaryPrimitives.putUdfEntityId
import com.example.engine.BinaryPrimitives.putUdfTimestamp
import com.example.engine.BinaryPrimitives.writeUdfDescriptorTag
import com.example.model.DiscMetadata
import com.example.model.UdfRevision
import java.io.ByteArrayOutputStream

internal object UdfVolumeBuilder {

    private const val MAX_SHORT_AD_BYTES = 0x3FFFF800L

    fun buildVrsSectors(revision: UdfRevision): List<ByteArray> {
        val bea = ByteArray(SECTOR_SIZE).apply {
            this[0] = 0
            putAsciiPadded(this, 1, 5, "BEA01", 0x20)
            this[6] = 1
        }
        val nsr = ByteArray(SECTOR_SIZE).apply {
            this[0] = 0
            putAsciiPadded(this, 1, 5, revision.nsrDescriptor, 0x20)
            this[6] = 1
        }
        val tea = ByteArray(SECTOR_SIZE).apply {
            this[0] = 0
            putAsciiPadded(this, 1, 5, "TEA01", 0x20)
            this[6] = 1
        }
        return listOf(bea, nsr, tea)
    }

    fun buildVolumeDescriptorSequence(
        baseLba: Long,
        revision: UdfRevision,
        metadata: DiscMetadata,
        partitionStartLba: Long,
        partitionLengthSectors: Long,
        lvidLba: Long
    ): ByteArray {
        val out = ByteArrayOutputStream()
        val descVersion = if (revision.code >= 0x0200) 3 else 2
        val revSuffix = byteArrayOf(
            (revision.code and 0xFF).toByte(),
            ((revision.code ushr 8) and 0xFF).toByte(),
            0x00, 0x00, 0x00, 0x00, 0x00, 0x00
        )
        val udfSuffix = byteArrayOf(
            (revision.code and 0xFF).toByte(),
            ((revision.code ushr 8) and 0xFF).toByte(),
            0x02, 0x00, 0x00, 0x00, 0x00, 0x00 // OS Class 2 (UNIX/Android)
        )
        val volSetId = "%08XDISCFORGE".format((metadata.creationTimestampMillis and 0xFFFFFFFFL).toInt())

        // 0: Primary Volume Descriptor (Tag 1)
        val pvd = ByteArray(SECTOR_SIZE)
        putU32LE(pvd, 16, 1L) // Volume Descriptor Sequence Number
        putU32LE(pvd, 20, 0L) // Primary Volume Descriptor Number
        putUdfDString(pvd, 24, 32, metadata.volumeLabel.ifBlank { "DISCFORGE" })
        putU16LE(pvd, 56, 1) // Volume Sequence Number
        putU16LE(pvd, 58, 1) // Maximum Volume Sequence Number
        putU16LE(pvd, 60, 2) // Interchange Level
        putU16LE(pvd, 62, 3) // Maximum Interchange Level
        putU32LE(pvd, 64, 1L) // Character Set List
        putU32LE(pvd, 68, 1L) // Maximum Character Set List
        putUdfDString(pvd, 72, 128, volSetId)
        // Descriptor Character Set (CS0)
        pvd[200] = 0
        putAsciiPadded(pvd, 201, 63, "OSTA Compressed Unicode", 0x00)
        // Explanatory Character Set (CS0)
        pvd[264] = 0
        putAsciiPadded(pvd, 265, 63, "OSTA Compressed Unicode", 0x00)
        putUdfEntityId(pvd, 344, 0, "*DiscForge UDF", udfSuffix)
        putUdfTimestamp(pvd, 376, metadata.creationTimestampMillis)
        pvd[488] = 0 // Flags
        writeUdfDescriptorTag(pvd, 0, 1, descVersion, 1, baseLba + 0, 512)
        out.write(pvd)

        // 1: Implementation Use Volume Descriptor (Tag 4)
        val iuvd = ByteArray(SECTOR_SIZE)
        putU32LE(iuvd, 16, 2L)
        putUdfEntityId(iuvd, 20, 0, "*UDF LV Info", revSuffix)
        iuvd[52] = 0
        putAsciiPadded(iuvd, 53, 63, "OSTA Compressed Unicode", 0x00)
        putUdfDString(iuvd, 116, 128, metadata.volumeLabel.ifBlank { "DISCFORGE" })
        putUdfDString(iuvd, 244, 36, metadata.applicationId.ifBlank { "DiscForge" })
        putUdfDString(iuvd, 280, 36, metadata.publisherId)
        putUdfEntityId(iuvd, 388, 0, "*DiscForge UDF", udfSuffix)
        writeUdfDescriptorTag(iuvd, 0, 4, descVersion, 1, baseLba + 1, 512)
        out.write(iuvd)

        // 2: Partition Descriptor (Tag 5)
        val pd = ByteArray(SECTOR_SIZE)
        putU32LE(pd, 16, 3L) // VDS Number
        putU16LE(pd, 20, 1) // Partition Flags (Allocated)
        putU16LE(pd, 22, 0) // Partition Number 0
        putUdfEntityId(pd, 24, 0, "+NSR0${if (revision.code >= 0x0200) "3" else "2"}", ByteArray(8))
        putU32LE(pd, 184, 1L) // Access Type: Read-Only
        putU32LE(pd, 188, partitionStartLba)
        putU32LE(pd, 192, partitionLengthSectors)
        putUdfEntityId(pd, 196, 0, "*DiscForge UDF", udfSuffix)
        writeUdfDescriptorTag(pd, 0, 5, descVersion, 1, baseLba + 2, 512)
        out.write(pd)

        // 3: Logical Volume Descriptor (Tag 6)
        val lvd = ByteArray(SECTOR_SIZE)
        putU32LE(lvd, 16, 4L)
        lvd[20] = 0
        putAsciiPadded(lvd, 21, 63, "OSTA Compressed Unicode", 0x00)
        putUdfDString(lvd, 84, 128, metadata.volumeLabel.ifBlank { "DISCFORGE" })
        putU32LE(lvd, 212, SECTOR_SIZE.toLong()) // Logical Block Size
        putUdfEntityId(lvd, 216, 0, "*OSTA UDF Compliant", revSuffix)
        // Logical Volume Contents Use (FSD LongAD: length=2048, lba=0, part=0)
        putU32LE(lvd, 248, SECTOR_SIZE.toLong())
        putU32LE(lvd, 252, 0L) // Partition-relative LBA 0
        putU16LE(lvd, 256, 0) // Partition 0
        putU32LE(lvd, 264, 6L) // Map Table Length (1 Type 1 map = 6 bytes)
        putU32LE(lvd, 268, 1L) // Number of Partition Maps
        putUdfEntityId(lvd, 272, 0, "*DiscForge UDF", udfSuffix)
        // Integrity Sequence Extent (8 bytes at 432)
        putU32LE(lvd, 432, (2 * SECTOR_SIZE).toLong())
        putU32LE(lvd, 436, lvidLba)
        // Partition Map 0: Type 1 (6 bytes at offset 440)
        lvd[440] = 1
        lvd[441] = 6
        putU16LE(lvd, 442, 1) // Volume Sequence Number
        putU16LE(lvd, 444, 0) // Partition Number 0
        writeUdfDescriptorTag(lvd, 0, 6, descVersion, 1, baseLba + 3, 446)
        out.write(lvd)

        // 4: Unallocated Space Descriptor (Tag 7)
        val usd = ByteArray(SECTOR_SIZE)
        putU32LE(usd, 16, 5L)
        putU32LE(usd, 20, 0L)
        writeUdfDescriptorTag(usd, 0, 7, descVersion, 1, baseLba + 4, 24)
        out.write(usd)

        // 5: Terminating Descriptor (Tag 8)
        out.write(buildTerminatingDescriptor(baseLba + 5, descVersion))

        // Pad remaining 10 sectors to make a clean 16-sector VDS
        repeat(10) { out.write(ByteArray(SECTOR_SIZE)) }
        return out.toByteArray()
    }

    fun buildLvidSectors(
        lvidLba: Long,
        revision: UdfRevision,
        metadata: DiscMetadata,
        fileCount: Int,
        dirCount: Int,
        nextUniqueId: Long,
        partitionLengthSectors: Long
    ): ByteArray {
        val descVersion = if (revision.code >= 0x0200) 3 else 2
        val out = ByteArrayOutputStream()
        val lvid = ByteArray(SECTOR_SIZE)
        putUdfTimestamp(lvid, 16, metadata.creationTimestampMillis)
        putU32LE(lvid, 28, 1L) // Integrity Type = 1 (Closed)
        // Logical Volume Contents Use (32 bytes at 40): UniqueID (8 bytes)
        putU64LE(lvid, 40, nextUniqueId)
        putU32LE(lvid, 72, 1L) // Number of Partitions
        putU32LE(lvid, 76, 46L) // Length of Implementation Use
        putU32LE(lvid, 80, 0L) // Free Space Table (0 for read-only)
        putU32LE(lvid, 84, partitionLengthSectors) // Size Table
        // Implementation Use (46 bytes at 88)
        putUdfEntityId(lvid, 88, 0, "*DiscForge UDF", ByteArray(8))
        putU32LE(lvid, 120, fileCount.toLong())
        putU32LE(lvid, 124, dirCount.toLong())
        putU16LE(lvid, 128, revision.code) // Min UDF Read Revision
        putU16LE(lvid, 130, revision.code) // Min UDF Write Revision
        putU16LE(lvid, 132, revision.code) // Max UDF Write Revision
        writeUdfDescriptorTag(lvid, 0, 9, descVersion, 1, lvidLba, 134)
        out.write(lvid)
        out.write(buildTerminatingDescriptor(lvidLba + 1, descVersion))
        return out.toByteArray()
    }

    fun buildAvdpSector(
        avdpLba: Long,
        revision: UdfRevision,
        mainVdsLba: Long,
        reserveVdsLba: Long
    ): ByteArray {
        val descVersion = if (revision.code >= 0x0200) 3 else 2
        val avdp = ByteArray(SECTOR_SIZE)
        // Main VDS Extent (length = 16 * 2048)
        putU32LE(avdp, 16, (16 * SECTOR_SIZE).toLong())
        putU32LE(avdp, 20, mainVdsLba)
        // Reserve VDS Extent
        putU32LE(avdp, 24, (16 * SECTOR_SIZE).toLong())
        putU32LE(avdp, 28, reserveVdsLba)
        writeUdfDescriptorTag(avdp, 0, 2, descVersion, 1, avdpLba, 512)
        return avdp
    }

    fun buildFileSetDescriptor(
        revision: UdfRevision,
        metadata: DiscMetadata,
        rootDirFeRelLba: Long
    ): ByteArray {
        val descVersion = if (revision.code >= 0x0200) 3 else 2
        val revSuffix = byteArrayOf(
            (revision.code and 0xFF).toByte(),
            ((revision.code ushr 8) and 0xFF).toByte(),
            0x00, 0x00, 0x00, 0x00, 0x00, 0x00
        )
        val out = ByteArrayOutputStream()
        val fsd = ByteArray(SECTOR_SIZE)
        putUdfTimestamp(fsd, 16, metadata.creationTimestampMillis)
        putU16LE(fsd, 28, 3) // Interchange Level
        putU16LE(fsd, 30, 3) // Max Interchange Level
        putU32LE(fsd, 32, 1L) // Character Set List
        putU32LE(fsd, 36, 1L) // Max Character Set List
        putU32LE(fsd, 40, 0L) // File Set Number
        putU32LE(fsd, 44, 0L) // File Set Descriptor Number
        fsd[48] = 0
        putAsciiPadded(fsd, 49, 63, "OSTA Compressed Unicode", 0x00)
        putUdfDString(fsd, 112, 128, metadata.volumeLabel.ifBlank { "DISCFORGE" })
        fsd[240] = 0
        putAsciiPadded(fsd, 241, 63, "OSTA Compressed Unicode", 0x00)
        putUdfDString(fsd, 304, 32, metadata.volumeLabel.ifBlank { "DISCFORGE" })
        putUdfDString(fsd, 336, 32, "DISCFORGE")
        putUdfDString(fsd, 368, 32, "")
        // Root Directory ICB (LongAD at offset 400: 16 bytes)
        putU32LE(fsd, 400, SECTOR_SIZE.toLong())
        putU32LE(fsd, 404, rootDirFeRelLba)
        putU16LE(fsd, 408, 0) // Partition 0
        putUdfEntityId(fsd, 416, 0, "*OSTA UDF Compliant", revSuffix)
        writeUdfDescriptorTag(fsd, 0, 256, descVersion, 1, 0L, 512)
        out.write(fsd)
        out.write(buildTerminatingDescriptor(1L, descVersion))
        return out.toByteArray()
    }

    fun buildDirectoryFids(dir: PlannedDir, revision: UdfRevision): ByteArray {
        val descVersion = if (revision.code >= 0x0200) 3 else 2
        val out = ByteArrayOutputStream()
        val parentRelLba = dir.parent?.udfFeRelLba ?: dir.udfFeRelLba

        // Parent entry (characteristics = 0x0A: Directory + Parent)
        out.write(
            buildSingleFid(
                tagLocationRelLba = dir.udfFidRelLba + (out.size() / SECTOR_SIZE),
                descVersion = descVersion,
                characteristics = 0x0A,
                fileIdBytes = ByteArray(0),
                icbExtentRelLba = parentRelLba,
                uniqueId = dir.parent?.udfUniqueId ?: 0L
            )
        )

        for (sub in dir.subDirs) {
            val idBytes = encodeUdfCs0Identifier(sub.folder.name)
            out.write(
                buildSingleFid(
                    tagLocationRelLba = dir.udfFidRelLba + (out.size() / SECTOR_SIZE),
                    descVersion = descVersion,
                    characteristics = 0x02, // Directory
                    fileIdBytes = idBytes,
                    icbExtentRelLba = sub.udfFeRelLba,
                    uniqueId = sub.udfUniqueId
                )
            )
        }

        for ((idx, pf) in dir.files.withIndex()) {
            val idBytes = encodeUdfCs0Identifier(pf.file.name)
            out.write(
                buildSingleFid(
                    tagLocationRelLba = dir.udfFidRelLba + (out.size() / SECTOR_SIZE),
                    descVersion = descVersion,
                    characteristics = 0x00, // File
                    fileIdBytes = idBytes,
                    icbExtentRelLba = dir.udfFeRelLba + 1L + idx.toLong(), // placeholder overridden by caller
                    uniqueId = pf.file.id.hashCode().toLong() and 0x7FFFFFFFL
                )
            )
        }

        return out.toByteArray()
    }

    fun buildDirectoryFidsWithExactIcb(
        dir: PlannedDir,
        fileIcbMap: Map<String, Pair<Long, Long>>,
        revision: UdfRevision
    ): ByteArray {
        val descVersion = if (revision.code >= 0x0200) 3 else 2
        val out = ByteArrayOutputStream()
        val parentRelLba = dir.parent?.udfFeRelLba ?: dir.udfFeRelLba

        out.write(
            buildSingleFid(
                tagLocationRelLba = dir.udfFidRelLba + (out.size() / SECTOR_SIZE),
                descVersion = descVersion,
                characteristics = 0x0A,
                fileIdBytes = ByteArray(0),
                icbExtentRelLba = parentRelLba,
                uniqueId = dir.parent?.udfUniqueId ?: 0L
            )
        )

        for (sub in dir.subDirs) {
            val idBytes = encodeUdfCs0Identifier(sub.folder.name)
            out.write(
                buildSingleFid(
                    tagLocationRelLba = dir.udfFidRelLba + (out.size() / SECTOR_SIZE),
                    descVersion = descVersion,
                    characteristics = 0x02,
                    fileIdBytes = idBytes,
                    icbExtentRelLba = sub.udfFeRelLba,
                    uniqueId = sub.udfUniqueId
                )
            )
        }

        for (pf in dir.files) {
            val idBytes = encodeUdfCs0Identifier(pf.file.name)
            val (feRelLba, uniqueId) = fileIcbMap[pf.file.id] ?: (0L to 16L)
            out.write(
                buildSingleFid(
                    tagLocationRelLba = dir.udfFidRelLba + (out.size() / SECTOR_SIZE),
                    descVersion = descVersion,
                    characteristics = 0x00,
                    fileIdBytes = idBytes,
                    icbExtentRelLba = feRelLba,
                    uniqueId = uniqueId
                )
            )
        }
        return out.toByteArray()
    }

    private fun buildSingleFid(
        tagLocationRelLba: Long,
        descVersion: Int,
        characteristics: Int,
        fileIdBytes: ByteArray,
        icbExtentRelLba: Long,
        uniqueId: Long
    ): ByteArray {
        val rawLen = 38 + fileIdBytes.size
        val paddedLen = (rawLen + 3) and 3.inv()
        val fid = ByteArray(paddedLen)
        putU16LE(fid, 16, 1) // File Version Number
        fid[18] = characteristics.toByte()
        fid[19] = fileIdBytes.size.toByte()
        // ICB LongAD (16 bytes at 20)
        putU32LE(fid, 20, SECTOR_SIZE.toLong())
        putU32LE(fid, 24, icbExtentRelLba)
        putU16LE(fid, 28, 0) // Partition 0
        putU64LE(fid, 32, uniqueId) // Impl Use / UniqueID hint
        putU16LE(fid, 36, 0) // Length of Implementation Use = 0
        System.arraycopy(fileIdBytes, 0, fid, 38, fileIdBytes.size)
        writeUdfDescriptorTag(fid, 0, 257, descVersion, 1, tagLocationRelLba, paddedLen)
        return fid
    }

    fun buildFileEntrySector(
        feRelLba: Long,
        revision: UdfRevision,
        isDirectory: Boolean,
        informationLength: Long,
        logicalBlocksRecorded: Long,
        linkCount: Int,
        timestampMillis: Long,
        uniqueId: Long,
        dataStartRelLba: Long,
        useExtendedEntry: Boolean
    ): ByteArray {
        val descVersion = if (revision.code >= 0x0200) 3 else 2
        val sec = ByteArray(SECTOR_SIZE)

        // Short Allocation Descriptors for extent(s)
        val adList = ByteArrayOutputStream()
        if (informationLength > 0L) {
            var remaining = informationLength
            var curRelLba = dataStartRelLba
            while (remaining > 0L) {
                val chunk = minOf(remaining, MAX_SHORT_AD_BYTES)
                val ad = ByteArray(8)
                putU32LE(ad, 0, chunk)
                putU32LE(ad, 4, curRelLba)
                adList.write(ad)
                remaining -= chunk
                curRelLba += (chunk + SECTOR_SIZE - 1) / SECTOR_SIZE
            }
        }
        val adBytes = adList.toByteArray()

        // ICB Tag (20 bytes at offset 16)
        putU32LE(sec, 16, 0L) // Prior Recorded Direct Entries
        putU16LE(sec, 20, 4) // Strategy Type 4
        putU16LE(sec, 22, 0) // Strategy Parameter
        putU16LE(sec, 24, 1) // Maximum Number of Entries
        sec[27] = if (isDirectory) 4 else 5 // File Type: 4 = Directory, 5 = Random-access byte sequence
        putU16LE(sec, 34, 0) // Flags: 0 = Short Allocation Descriptors

        putU32LE(sec, 36, 0L) // UID
        putU32LE(sec, 40, 0L) // GID
        putU32LE(sec, 44, if (isDirectory) 0x14A5L else 0x1084L) // Permissions
        putU16LE(sec, 48, linkCount)
        sec[50] = 0 // Record Format
        sec[51] = 0 // Record Display Attributes
        putU32LE(sec, 52, 0L) // Record Length
        putU64LE(sec, 56, informationLength)

        if (useExtendedEntry) {
            // Tag 266 (Extended File Entry) layout
            putU64LE(sec, 64, informationLength) // Object Size
            putU64LE(sec, 72, logicalBlocksRecorded)
            putUdfTimestamp(sec, 80, timestampMillis) // Access
            putUdfTimestamp(sec, 92, timestampMillis) // Modification
            putUdfTimestamp(sec, 104, timestampMillis) // Creation
            putUdfTimestamp(sec, 116, timestampMillis) // Attribute
            putU32LE(sec, 128, 1L) // Checkpoint
            // Implementation ID at 152 (32 bytes)
            putUdfEntityId(sec, 152, 0, "*DiscForge UDF", ByteArray(8))
            putU64LE(sec, 184, uniqueId)
            putU32LE(sec, 192, 0L) // Length of Extended Attributes
            putU32LE(sec, 196, adBytes.size.toLong()) // Length of Allocation Descriptors
            val totalLen = 216 + adBytes.size
            if (totalLen <= SECTOR_SIZE) {
                System.arraycopy(adBytes, 0, sec, 216, adBytes.size)
            }
            writeUdfDescriptorTag(sec, 0, 266, descVersion, 1, feRelLba, minOf(totalLen, SECTOR_SIZE))
        } else {
            // Tag 261 (File Entry) layout
            putU64LE(sec, 64, logicalBlocksRecorded)
            putUdfTimestamp(sec, 72, timestampMillis) // Access
            putUdfTimestamp(sec, 84, timestampMillis) // Modification
            putUdfTimestamp(sec, 96, timestampMillis) // Attribute
            putU32LE(sec, 108, 1L) // Checkpoint
            // Implementation ID at 128 (32 bytes)
            putUdfEntityId(sec, 128, 0, "*DiscForge UDF", ByteArray(8))
            putU64LE(sec, 160, uniqueId)
            putU32LE(sec, 168, 0L) // Length of Extended Attributes
            putU32LE(sec, 172, adBytes.size.toLong()) // Length of Allocation Descriptors
            val totalLen = 176 + adBytes.size
            if (totalLen <= SECTOR_SIZE) {
                System.arraycopy(adBytes, 0, sec, 176, adBytes.size)
            }
            writeUdfDescriptorTag(sec, 0, 261, descVersion, 1, feRelLba, minOf(totalLen, SECTOR_SIZE))
        }
        return sec
    }

    private fun buildTerminatingDescriptor(lba: Long, descVersion: Int): ByteArray {
        val td = ByteArray(SECTOR_SIZE)
        writeUdfDescriptorTag(td, 0, 8, descVersion, 1, lba, 512)
        return td
    }
}

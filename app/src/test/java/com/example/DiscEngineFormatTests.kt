package com.example

import com.example.engine.*
import com.example.i18n.*
import com.example.model.*
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

class DiscEngineFormatTests {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun buildSampleTree(): Pair<DiscFolder, Map<String, ByteArray>> {
        val payloadA = "DiscForge ISO9660 Payload Alpha\n".repeat(120).toByteArray()
        val payloadB = ByteArray(16_384) { (it * 31 and 0xFF).toByte() }
        val payloadC = "Unicode Joliet & UDF Nested File Content!".toByteArray()

        val subFolder = DiscFolder(
            id = "sub1",
            name = "Documents & Media",
            parentId = "root",
            children = listOf(
                DiscFile(
                    id = "f3",
                    name = "Long Mixed-Case Report (2026) — Résumé.txt",
                    parentId = "sub1",
                    source = FileContentSource.InMemoryBytes(payloadC)
                )
            )
        )

        val root = DiscFolder(
            id = "root",
            name = "ROOT",
            parentId = null,
            children = listOf(
                subFolder,
                DiscFile(
                    id = "f1",
                    name = "README.TXT",
                    parentId = "root",
                    source = FileContentSource.InMemoryBytes(payloadA)
                ),
                DiscFile(
                    id = "f2",
                    name = "BINARY.BIN",
                    parentId = "root",
                    source = FileContentSource.InMemoryBytes(payloadB)
                )
            )
        )

        return root to mapOf(
            "README.TXT" to payloadA,
            "BINARY.BIN" to payloadB,
            "Long Mixed-Case Report (2026) — Résumé.txt" to payloadC
        )
    }

    @Test
    fun `iso9660 level 1 creation, inspection, and byte-exact extraction`() = runBlocking {
        val (root, payloads) = buildSampleTree()
        val isoFile = File(tempFolder.root, "iso9660_l1.iso")
        val fsConfig = FileSystemConfig(
            preset = FileSystemPreset.ISO_9660,
            isoLevel = Iso9660Level.LEVEL_1,
            includeJoliet = false,
            includeUdf = false
        )
        val writer = DiscImageWriterEngine(ContentStreamResolver(null))
        FileOutputStream(isoFile).use { os ->
            val progressList = writer.writeImage(
                root = root,
                fsConfig = fsConfig,
                capacityConfig = DiscCapacityConfig(mediaPreset = DiscMediaPreset.CD_R_700),
                metadata = DiscMetadata(volumeLabel = "ISO_L1_TEST"),
                bootConfig = BootConfig(),
                outputStream = os
            ).toList()
            assertTrue(progressList.last().isCompleted)
        }

        val reader = IsoImageReader()
        reader.openLocalFile(isoFile).use { src ->
            val info = reader.inspectImage(src, isoFile.name, isoFile.toURI().toString())
            assertTrue(info.integrity.isValid)
            assertEquals("ISO_L1_TEST", info.volumeLabel)
            assertEquals(3, info.fileCount)
            assertEquals(1, info.directoryCount)

            val readmeEntry = info.entries.first { it.name == "README.TXT" }
            val out = ByteArrayOutputStream()
            reader.extractEntryToStream(src, readmeEntry, out)
            assertArrayEquals(payloads["README.TXT"], out.toByteArray())

            val binEntry = info.entries.first { it.name == "BINARY.BIN" }
            val binOut = ByteArrayOutputStream()
            reader.extractEntryToStream(src, binEntry, binOut)
            assertArrayEquals(payloads["BINARY.BIN"], binOut.toByteArray())
        }
    }

    @Test
    fun `joliet unicode creation preserves long mixed-case unicode filenames`() = runBlocking {
        val (root, payloads) = buildSampleTree()
        val isoFile = File(tempFolder.root, "joliet.iso")
        val fsConfig = FileSystemConfig(
            preset = FileSystemPreset.ISO_9660_JOLIET,
            isoLevel = Iso9660Level.LEVEL_2,
            includeJoliet = true
        )
        val writer = DiscImageWriterEngine(ContentStreamResolver(null))
        FileOutputStream(isoFile).use { os ->
            writer.writeImage(
                root = root,
                fsConfig = fsConfig,
                capacityConfig = DiscCapacityConfig(),
                metadata = DiscMetadata(volumeLabel = "JOLIET_DISC"),
                bootConfig = BootConfig(),
                outputStream = os
            ).toList()
        }

        val reader = IsoImageReader()
        reader.openLocalFile(isoFile).use { src ->
            val info = reader.inspectImage(src, isoFile.name, "")
            assertTrue(info.integrity.isValid)
            assertTrue(info.hasJoliet)
            val longEntry = info.entries.firstOrNull { it.name == "Long Mixed-Case Report (2026) — Résumé.txt" }
            assertNotNull("Expected Joliet Unicode filename", longEntry)

            val out = ByteArrayOutputStream()
            reader.extractEntryToStream(src, longEntry!!, out)
            assertArrayEquals(payloads["Long Mixed-Case Report (2026) — Résumé.txt"], out.toByteArray())
        }
    }

    @Test
    fun `rock ridge extension embeds SUSP SP and NM entries`() = runBlocking {
        val (root, _) = buildSampleTree()
        val isoFile = File(tempFolder.root, "rockridge.iso")
        val fsConfig = FileSystemConfig(
            preset = FileSystemPreset.ISO_9660,
            isoLevel = Iso9660Level.LEVEL_2,
            includeJoliet = false,
            includeRockRidge = true
        )
        val writer = DiscImageWriterEngine(ContentStreamResolver(null))
        FileOutputStream(isoFile).use { os ->
            writer.writeImage(
                root = root,
                fsConfig = fsConfig,
                capacityConfig = DiscCapacityConfig(),
                metadata = DiscMetadata(volumeLabel = "RR_DISC"),
                bootConfig = BootConfig(),
                outputStream = os
            ).toList()
        }

        val reader = IsoImageReader()
        reader.openLocalFile(isoFile).use { src ->
            val info = reader.inspectImage(src, isoFile.name, "")
            assertTrue(info.integrity.isValid)
            assertTrue(info.hasRockRidge)
            assertTrue(info.entries.any { it.name == "Documents & Media" })
        }
    }

    @Test
    fun `udf 201 and udf 250 creation and reader verification`() = runBlocking {
        val (root, payloads) = buildSampleTree()
        for (rev in listOf(UdfRevision.REV_1_02, UdfRevision.REV_2_01, UdfRevision.REV_2_50)) {
            val isoFile = File(tempFolder.root, "udf_${rev.name}.iso")
            val fsConfig = FileSystemConfig(
                preset = FileSystemPreset.UDF_ONLY,
                includeUdf = true,
                udfRevision = rev
            )
            val writer = DiscImageWriterEngine(ContentStreamResolver(null))
            FileOutputStream(isoFile).use { os ->
                writer.writeImage(
                    root = root,
                    fsConfig = fsConfig,
                    capacityConfig = DiscCapacityConfig(mediaPreset = DiscMediaPreset.DVD_5),
                    metadata = DiscMetadata(volumeLabel = "UDF_${rev.name}"),
                    bootConfig = BootConfig(),
                    outputStream = os
                ).toList()
            }

            val reader = IsoImageReader()
            reader.openLocalFile(isoFile).use { src ->
                val info = reader.inspectImage(src, isoFile.name, "")
                assertTrue("Integrity failed for $rev: ${info.integrity.warnings}", info.integrity.isValid)
                assertEquals(rev.label, info.udfRevision)
                assertEquals(3, info.fileCount)

                val nested = info.entries.first { it.name == "Long Mixed-Case Report (2026) — Résumé.txt" }
                val out = ByteArrayOutputStream()
                reader.extractEntryToStream(src, nested, out)
                assertArrayEquals(payloads["Long Mixed-Case Report (2026) — Résumé.txt"], out.toByteArray())
            }
        }
    }

    @Test
    fun `hybrid iso9660 plus joliet plus udf bridge image shares data sectors validly`() = runBlocking {
        val (root, payloads) = buildSampleTree()
        val isoFile = File(tempFolder.root, "hybrid_bridge.iso")
        val fsConfig = FileSystemConfig(
            preset = FileSystemPreset.ISO_9660_JOLIET_UDF,
            isoLevel = Iso9660Level.LEVEL_3,
            includeJoliet = true,
            includeUdf = true,
            udfRevision = UdfRevision.REV_1_02
        )
        val writer = DiscImageWriterEngine(ContentStreamResolver(null))
        FileOutputStream(isoFile).use { os ->
            writer.writeImage(
                root = root,
                fsConfig = fsConfig,
                capacityConfig = DiscCapacityConfig(mediaPreset = DiscMediaPreset.DVD_5),
                metadata = DiscMetadata(volumeLabel = "HYBRID_BRIDGE"),
                bootConfig = BootConfig(),
                outputStream = os
            ).toList()
        }

        val reader = IsoImageReader()
        reader.openLocalFile(isoFile).use { src ->
            val info = reader.inspectImage(src, isoFile.name, "")
            assertTrue("Bridge integrity failed: ${info.integrity.warnings}", info.integrity.isValid)
            assertTrue(info.hasJoliet)
            assertEquals("UDF 1.02", info.udfRevision)
            assertEquals(3, info.fileCount)

            val binEntry = info.entries.first { it.name == "BINARY.BIN" }
            val out = ByteArrayOutputStream()
            reader.extractEntryToStream(src, binEntry, out)
            assertArrayEquals(payloads["BINARY.BIN"], out.toByteArray())
        }
    }

    @Test
    fun `el torito bootable iso writes valid boot catalog`() = runBlocking {
        val (root, _) = buildSampleTree()
        val bootPayload = ByteArray(4096) { 0x90.toByte() }
        val isoFile = File(tempFolder.root, "bootable.iso")
        val writer = DiscImageWriterEngine(ContentStreamResolver(null))
        FileOutputStream(isoFile).use { os ->
            writer.writeImage(
                root = root,
                fsConfig = FileSystemConfig(preset = FileSystemPreset.ISO_9660_JOLIET),
                capacityConfig = DiscCapacityConfig(),
                metadata = DiscMetadata(volumeLabel = "BOOT_TEST"),
                bootConfig = BootConfig(
                    enabled = true,
                    bootImageName = "isolinux.bin",
                    bootImageSource = FileContentSource.InMemoryBytes(bootPayload),
                    bootImageSize = bootPayload.size.toLong(),
                    emulationType = BootEmulationType.NO_EMULATION,
                    sectorsToLoad = 4
                ),
                outputStream = os
            ).toList()
        }

        val reader = IsoImageReader()
        reader.openLocalFile(isoFile).use { src ->
            val info = reader.inspectImage(src, isoFile.name, "")
            assertTrue(info.integrity.isValid)
            assertTrue(info.isBootable)
            assertNotNull(info.bootDetails)
        }
    }

    @Test
    fun `bin cue raw 2352 sector output is readable and generates cue sheet`() = runBlocking {
        val (root, payloads) = buildSampleTree()
        val binFile = File(tempFolder.root, "vcd_mode2.bin")
        val cueOut = ByteArrayOutputStream()
        val fsConfig = FileSystemConfig(
            preset = FileSystemPreset.ISO_9660,
            isoLevel = Iso9660Level.LEVEL_1,
            includeJoliet = false,
            outputFormat = OutputImageFormat.BIN_CUE,
            sectorMode = SectorMode.MODE_2_FORM_1_2048
        )
        val writer = DiscImageWriterEngine(ContentStreamResolver(null))
        FileOutputStream(binFile).use { os ->
            writer.writeImage(
                root = root,
                fsConfig = fsConfig,
                capacityConfig = DiscCapacityConfig(sectorMode = SectorMode.MODE_2_FORM_1_2048),
                metadata = DiscMetadata(volumeLabel = "RAW_BIN"),
                bootConfig = BootConfig(),
                outputStream = os,
                cueOutputStream = cueOut,
                binFilenameForCue = "vcd_mode2.bin"
            ).toList()
        }

        val cueStr = cueOut.toString()
        assertTrue(cueStr.contains("FILE \"vcd_mode2.bin\" BINARY"))
        assertTrue(cueStr.contains("MODE2/2352"))
        assertEquals(0L, binFile.length() % 2352L)

        val reader = IsoImageReader()
        reader.openLocalFile(binFile).use { src ->
            assertTrue(src.isRaw2352)
            val info = reader.inspectImage(src, binFile.name, "")
            assertTrue(info.integrity.isValid)
            val readme = info.entries.first { it.name == "README.TXT" }
            val extracted = ByteArrayOutputStream()
            reader.extractEntryToStream(src, readme, extracted)
            assertArrayEquals(payloads["README.TXT"], extracted.toByteArray())
        }
    }

    @Test
    fun `capacity calculator distinguishes nominal disc size from unpadded output size`() {
        val emptyRoot = DiscFolder(id = "root", name = "ROOT", parentId = null)
        val dvdUnpadded = CapacityCalculator.calculate(
            root = emptyRoot,
            fsConfig = FileSystemConfig(preset = FileSystemPreset.UDF_ONLY, includeUdf = true),
            capacityConfig = DiscCapacityConfig(mediaPreset = DiscMediaPreset.DVD_5, fullCapacityPadding = false),
            bootConfig = BootConfig()
        )
        assertTrue("Unpadded empty DVD should be < 2 MB", dvdUnpadded.estimatedImageBytes < 2L * 1024L * 1024L)
        assertEquals(DiscMediaPreset.DVD_5.defaultSectors * 2048L, dvdUnpadded.totalCapacityBytes)

        val dvdPadded = CapacityCalculator.calculate(
            root = emptyRoot,
            fsConfig = FileSystemConfig(preset = FileSystemPreset.UDF_ONLY, includeUdf = true),
            capacityConfig = DiscCapacityConfig(mediaPreset = DiscMediaPreset.DVD_5, fullCapacityPadding = true),
            bootConfig = BootConfig()
        )
        assertEquals(DiscMediaPreset.DVD_5.defaultSectors * 2048L, dvdPadded.estimatedImageBytes)
    }

    @Test
    fun `filename validator detects collisions and level 1 conversions`() {
        val root = DiscFolder(
            id = "root",
            name = "ROOT",
            parentId = null,
            children = listOf(
                DiscFile("1", "my document.txt", "root", source = FileContentSource.InMemoryBytes(ByteArray(10))),
                DiscFile("2", "my_docum.txt", "root", source = FileContentSource.InMemoryBytes(ByteArray(10)))
            )
        )
        val issues = FilenameValidator.validateTree(
            root,
            FileSystemConfig(preset = FileSystemPreset.ISO_9660, isoLevel = Iso9660Level.LEVEL_1, includeJoliet = false)
        )
        assertTrue(issues.any { it.severity == ValidationSeverity.WARNING })
    }

    @Test
    fun `vcd template archive preserves exact directory hierarchy and builds valid iso`() = runBlocking {
        val zipFile = listOf(
            File("src/main/assets/templates/vcd_template.zip"),
            File("app/src/main/assets/templates/vcd_template.zip")
        ).first { it.exists() }

        val vcdRoot = zipFile.inputStream().use { ins ->
            VcdAuthoringEngine.loadVcdTemplateFromStream(ins, "TEST_VCD", preserveLegacyAutorunFiles = true)
        }
        assertTrue("VCD template archive should not be empty", vcdRoot.children.isNotEmpty())
        val topNamesUpper = vcdRoot.children.map { it.name.uppercase() }.toSet()
        assertTrue("Expected VCD directory in template archive, found: $topNamesUpper", "VCD" in topNamesUpper)

        val cleanVcdRoot = zipFile.inputStream().use { ins ->
            VcdAuthoringEngine.loadVcdTemplateFromStream(ins, "TEST_VCD", preserveLegacyAutorunFiles = false)
        }
        assertFalse(
            cleanVcdRoot.children.any {
                it.name.equals("VCD_PLAY.EXE", ignoreCase = true) ||
                    it.name.equals("AUTORUN.INF", ignoreCase = true)
            }
        )

        val outFile = File(tempFolder.root, "vcd_template.iso")
        val writer = DiscImageWriterEngine(ContentStreamResolver(null))
        FileOutputStream(outFile).use { os ->
            val progress = writer.writeImage(
                root = vcdRoot,
                fsConfig = FileSystemConfig(preset = FileSystemPreset.ISO_9660, isoLevel = Iso9660Level.LEVEL_1, includeJoliet = false),
                capacityConfig = DiscCapacityConfig(),
                metadata = DiscMetadata(volumeLabel = "TEST_VCD"),
                bootConfig = BootConfig(),
                outputStream = os
            ).toList()
            assertTrue(progress.last().isCompleted)
        }

        val reader = IsoImageReader()
        reader.openLocalFile(outFile).use { src ->
            val info = reader.inspectImage(src, outFile.name, "")
            assertTrue(info.integrity.isValid)
            assertTrue(info.entries.any { it.path.equals("/VCD/INFO.VCD", ignoreCase = true) })
        }
    }

    @Test
    fun `vcd authoring engine unwraps root folder and handles canonical 8-entry vcd structure`() = runBlocking {
        val baos = ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(baos).use { zos ->
            fun addDir(path: String) {
                zos.putNextEntry(java.util.zip.ZipEntry(path))
                zos.closeEntry()
            }
            fun addFile(path: String, data: ByteArray) {
                zos.putNextEntry(java.util.zip.ZipEntry(path))
                zos.write(data)
                zos.closeEntry()
            }
            addDir("VCD_Wrapper/VCD/")
            addDir("VCD_Wrapper/EXT/")
            addDir("VCD_Wrapper/MPEGAV/")
            addDir("VCD_Wrapper/SEGMENT/")
            addDir("VCD_Wrapper/CDI/")
            addFile("VCD_Wrapper/VCD/INFO.VCD", ByteArray(2048))
            addFile("VCD_Wrapper/VCD/ENTRIES.VCD", ByteArray(2048))
            addFile("VCD_Wrapper/EXT/SCANDATA.DAT", ByteArray(2048))
            addFile("VCD_Wrapper/AUTORUN.INF", "[autorun]\n".toByteArray())
            addFile("VCD_Wrapper/VCD_PLAY.EXE", "PLACEHOLDER".toByteArray())
            addFile("VCD_Wrapper/desktop.ini", "[.ShellClassInfo]\n".toByteArray())
        }
        val zipBytes = baos.toByteArray()

        val withLegacy = VcdAuthoringEngine.loadVcdTemplateFromStream(
            zipBytes.inputStream(),
            "CANON_VCD",
            preserveLegacyAutorunFiles = true
        )
        val topNames = withLegacy.children.map { it.name }.toSet()
        assertTrue(topNames.containsAll(setOf("VCD", "EXT", "MPEGAV", "SEGMENT", "CDI", "AUTORUN.INF", "VCD_PLAY.EXE", "desktop.ini")))

        val withoutLegacy = VcdAuthoringEngine.loadVcdTemplateFromStream(
            zipBytes.inputStream(),
            "CANON_VCD",
            preserveLegacyAutorunFiles = false
        )
        assertFalse(withoutLegacy.children.any { it.name == "AUTORUN.INF" || it.name == "VCD_PLAY.EXE" || it.name == "desktop.ini" })

        val outFile = File(tempFolder.root, "canon_vcd.iso")
        val writer = DiscImageWriterEngine(ContentStreamResolver(null))
        FileOutputStream(outFile).use { os ->
            val progress = writer.writeImage(
                root = withLegacy,
                fsConfig = FileSystemConfig(preset = FileSystemPreset.ISO_9660, isoLevel = Iso9660Level.LEVEL_1, includeJoliet = false),
                capacityConfig = DiscCapacityConfig(),
                metadata = DiscMetadata(volumeLabel = "CANON_VCD"),
                bootConfig = BootConfig(),
                outputStream = os
            ).toList()
            assertTrue(progress.last().isCompleted)
        }

        val reader = IsoImageReader()
        reader.openLocalFile(outFile).use { src ->
            val info = reader.inspectImage(src, outFile.name, "")
            assertTrue(info.integrity.isValid)
            assertTrue(info.entries.any { it.path == "/VCD/INFO.VCD" })
            assertTrue(info.entries.any { it.path == "/EXT/SCANDATA.DAT" })
        }
    }

    @Test
    fun `custom capacity presets support cd dvd and blu-ray configurations`() {
        val emptyRoot = DiscFolder(id = "root", name = "ROOT", parentId = null)
        val presets = listOf(
            DiscMediaPreset.CUSTOM_CD to 409_600L,      // 800 MiB CD
            DiscMediaPreset.CUSTOM_DVD to 2_500_000L,   // ~4.76 GiB DVD
            DiscMediaPreset.CUSTOM_BLURAY to 24_438_784L // ~46.6 GiB BD-DL
        )
        presets.forEach { (preset, sectors) ->
            val cfg = DiscCapacityConfig(
                mediaPreset = preset,
                totalSectors = sectors,
                sectorMode = SectorMode.MODE_1_2048,
                fullCapacityPadding = false
            )
            val stats = CapacityCalculator.calculate(
                root = emptyRoot,
                fsConfig = FileSystemConfig(preset = FileSystemPreset.ISO_9660_JOLIET),
                capacityConfig = cfg,
                bootConfig = BootConfig()
            )
            assertEquals(sectors * 2048L, stats.totalCapacityBytes)
            assertTrue(stats.availableCapacityBytes > 0L)
            assertTrue(stats.estimatedImageBytes < 2L * 1024L * 1024L)
        }
    }

    @Test
    fun `iso image reader computes accurate md5 sha1 and sha256 checksums`() = runBlocking {
        val (root, _) = buildSampleTree()
        val isoFile = File(tempFolder.root, "checksum_test.iso")
        val writer = DiscImageWriterEngine(ContentStreamResolver(null))
        FileOutputStream(isoFile).use { os ->
            writer.writeImage(
                root = root,
                fsConfig = FileSystemConfig(preset = FileSystemPreset.ISO_9660_JOLIET),
                capacityConfig = DiscCapacityConfig(),
                metadata = DiscMetadata(volumeLabel = "HASH_TEST"),
                bootConfig = BootConfig(),
                outputStream = os
            ).toList()
        }

        val reader = IsoImageReader()
        val result = reader.computeChecksums(isoFile)
        val rawBytes = isoFile.readBytes()

        fun expectedHash(alg: String): String =
            java.security.MessageDigest.getInstance(alg)
                .digest(rawBytes)
                .joinToString("") { "%02x".format(it) }

        assertEquals(isoFile.length(), result.byteCount)
        assertEquals(32, result.md5.length)
        assertEquals(40, result.sha1.length)
        assertEquals(64, result.sha256.length)
        assertEquals(expectedHash("MD5"), result.md5)
        assertEquals(expectedHash("SHA-1"), result.sha1)
        assertEquals(expectedHash("SHA-256"), result.sha256)
    }

    @Test
    fun `local iso extent slice remasters existing iso cleanly with bit-exact payloads`() = runBlocking {
        val (root, payloads) = buildSampleTree()
        val originalIso = File(tempFolder.root, "original.iso")
        val writer = DiscImageWriterEngine(ContentStreamResolver(null))
        FileOutputStream(originalIso).use { os ->
            writer.writeImage(
                root = root,
                fsConfig = FileSystemConfig(preset = FileSystemPreset.ISO_9660_JOLIET),
                capacityConfig = DiscCapacityConfig(),
                metadata = DiscMetadata(volumeLabel = "ORIG_DISC"),
                bootConfig = BootConfig(),
                outputStream = os
            ).toList()
        }

        val reader = IsoImageReader()
        val info = reader.openLocalFile(originalIso).use { src ->
            reader.inspectImage(src, originalIso.name, "")
        }

        val readmeEntry = info.entries.first { it.name == "README.TXT" }
        val nestedEntry = info.entries.first { it.name == "Long Mixed-Case Report (2026) — Résumé.txt" }
        val extraPayload = "Added during re-mastering workflow".toByteArray()

        val remasteredRoot = DiscFolder(
            id = "root",
            name = "ROOT",
            parentId = null,
            children = listOf(
                DiscFile(
                    id = "s1",
                    name = readmeEntry.name,
                    parentId = "root",
                    source = FileContentSource.LocalIsoExtentSlice(
                        filePath = originalIso.absolutePath,
                        extentLba = readmeEntry.extentLba,
                        sizeBytes = readmeEntry.sizeBytes
                    )
                ),
                DiscFile(
                    id = "s2",
                    name = nestedEntry.name,
                    parentId = "root",
                    source = FileContentSource.LocalIsoExtentSlice(
                        filePath = originalIso.absolutePath,
                        extentLba = nestedEntry.extentLba,
                        sizeBytes = nestedEntry.sizeBytes
                    )
                ),
                DiscFile(
                    id = "added",
                    name = "ADDED.TXT",
                    parentId = "root",
                    source = FileContentSource.InMemoryBytes(extraPayload)
                )
            )
        )

        val remasteredIso = File(tempFolder.root, "remastered.iso")
        FileOutputStream(remasteredIso).use { os ->
            val progress = writer.writeImage(
                root = remasteredRoot,
                fsConfig = FileSystemConfig(preset = FileSystemPreset.ISO_9660_JOLIET),
                capacityConfig = DiscCapacityConfig(),
                metadata = DiscMetadata(volumeLabel = "REMASTERED"),
                bootConfig = BootConfig(),
                outputStream = os
            ).toList()
            assertTrue(progress.last().isCompleted)
        }

        reader.openLocalFile(remasteredIso).use { src ->
            val info2 = reader.inspectImage(src, remasteredIso.name, "")
            assertTrue(info2.integrity.isValid)
            assertEquals("REMASTERED", info2.volumeLabel)
            assertEquals(3, info2.fileCount)

            val outReadme = ByteArrayOutputStream()
            reader.extractEntryToStream(src, info2.entries.first { it.name == "README.TXT" }, outReadme)
            assertArrayEquals(payloads["README.TXT"], outReadme.toByteArray())

            val outNested = ByteArrayOutputStream()
            reader.extractEntryToStream(src, info2.entries.first { it.name == "Long Mixed-Case Report (2026) — Résumé.txt" }, outNested)
            assertArrayEquals(payloads["Long Mixed-Case Report (2026) — Résumé.txt"], outNested.toByteArray())

            val outAdded = ByteArrayOutputStream()
            reader.extractEntryToStream(src, info2.entries.first { it.name == "ADDED.TXT" }, outAdded)
            assertArrayEquals(extraPayload, outAdded.toByteArray())
        }
    }

    @Test
    fun `udf 102 inline allocation descriptors and extended attributes list and extract files`() = runBlocking {
        // Build a synthetic UDF 1.02 image where the root directory FE uses adType=3 (inline FIDs)
        // and a file FE uses adType=3 (inline payload bytes) + eaLen=16.
        val inlineFileBytes = "DVD UDF Inline Payload OK!".toByteArray()
        val fsdSec = ByteArray(2048)
        val fidOut = ByteArrayOutputStream()

        fun makeFid(chars: Int, name: String, feRelLba: Long, fidRelLba: Long): ByteArray {
            val idBytes = if (name.isEmpty()) ByteArray(0) else BinaryPrimitives.encodeUdfCs0Identifier(name)
            val rawLen = 38 + idBytes.size
            val padded = (rawLen + 3) and 3.inv()
            return ByteArray(padded).apply {
                BinaryPrimitives.putU16LE(this, 16, 1)
                this[18] = chars.toByte()
                this[19] = idBytes.size.toByte()
                BinaryPrimitives.putU32LE(this, 20, 2048L)
                BinaryPrimitives.putU32LE(this, 24, feRelLba)
                BinaryPrimitives.putU16LE(this, 28, 0)
                BinaryPrimitives.putU16LE(this, 36, 0)
                System.arraycopy(idBytes, 0, this, 38, idBytes.size)
                BinaryPrimitives.writeUdfDescriptorTag(this, 0, 257, 2, 1, fidRelLba, padded)
            }
        }

        // Root FE at relLba=2, VIDEO_TS folder FE at relLba=3, TINY.IFO inline file FE at relLba=4
        fidOut.write(makeFid(0x0A, "", 2L, 2L))
        fidOut.write(makeFid(0x02, "VIDEO_TS", 3L, 2L))
        val rootFidBytes = fidOut.toByteArray()

        val rootFe = ByteArray(2048).apply {
            BinaryPrimitives.putU16LE(this, 20, 4)
            this[27] = 4
            BinaryPrimitives.putU16LE(this, 34, 3) // adType = 3 (inline!)
            BinaryPrimitives.putU64LE(this, 56, rootFidBytes.size.toLong())
            BinaryPrimitives.putU32LE(this, 168, 16L) // eaLen = 16
            BinaryPrimitives.putU32LE(this, 172, rootFidBytes.size.toLong())
            System.arraycopy(rootFidBytes, 0, this, 176 + 16, rootFidBytes.size)
            BinaryPrimitives.writeUdfDescriptorTag(this, 0, 261, 2, 1, 2L, 176 + 16 + rootFidBytes.size)
        }

        val subFidOut = ByteArrayOutputStream().apply {
            write(makeFid(0x0A, "", 2L, 3L))
            write(makeFid(0x00, "TINY.IFO", 4L, 3L))
        }
        val subFidBytes = subFidOut.toByteArray()
        val videoTsFe = ByteArray(2048).apply {
            BinaryPrimitives.putU16LE(this, 20, 4)
            this[27] = 4
            BinaryPrimitives.putU16LE(this, 34, 3) // adType = 3 inline!
            BinaryPrimitives.putU64LE(this, 56, subFidBytes.size.toLong())
            BinaryPrimitives.putU32LE(this, 168, 0L)
            BinaryPrimitives.putU32LE(this, 172, subFidBytes.size.toLong())
            System.arraycopy(subFidBytes, 0, this, 176, subFidBytes.size)
            BinaryPrimitives.writeUdfDescriptorTag(this, 0, 261, 2, 1, 3L, 176 + subFidBytes.size)
        }

        val tinyFileFe = ByteArray(2048).apply {
            BinaryPrimitives.putU16LE(this, 20, 4)
            this[27] = 5
            BinaryPrimitives.putU16LE(this, 34, 3) // adType = 3 inline!
            BinaryPrimitives.putU64LE(this, 56, inlineFileBytes.size.toLong())
            BinaryPrimitives.putU32LE(this, 168, 16L) // eaLen = 16
            BinaryPrimitives.putU32LE(this, 172, inlineFileBytes.size.toLong())
            System.arraycopy(inlineFileBytes, 0, this, 176 + 16, inlineFileBytes.size)
            BinaryPrimitives.writeUdfDescriptorTag(this, 0, 261, 2, 1, 4L, 176 + 16 + inlineFileBytes.size)
        }

        val partStart = 257L
        val totalSectors = 270L
        val imageBytes = ByteArray((totalSectors * 2048L).toInt())
        fun writeSec(lba: Long, data: ByteArray) {
            System.arraycopy(data, 0, imageBytes, (lba * 2048L).toInt(), minOf(data.size, 2048))
        }
        val meta = DiscMetadata(volumeLabel = "DVD_INLINE")
        for ((idx, sec) in UdfVolumeBuilder.buildVrsSectors(UdfRevision.REV_1_02).withIndex()) {
            writeSec(16L + idx, sec)
        }
        val vds = UdfVolumeBuilder.buildVolumeDescriptorSequence(32L, UdfRevision.REV_1_02, meta, partStart, 10L, 64L)
        for (i in 0 until 16) writeSec(32L + i, vds.copyOfRange(i * 2048, (i + 1) * 2048))
        writeSec(256L, UdfVolumeBuilder.buildAvdpSector(256L, UdfRevision.REV_1_02, 32L, 32L))
        val builtFsd = UdfVolumeBuilder.buildFileSetDescriptor(UdfRevision.REV_1_02, meta, 2L)
        writeSec(partStart + 0L, builtFsd.copyOfRange(0, 2048))
        writeSec(partStart + 2L, rootFe)
        writeSec(partStart + 3L, videoTsFe)
        writeSec(partStart + 4L, tinyFileFe)

        val udfIso = File(tempFolder.root, "dvd_udf_inline.iso")
        udfIso.writeBytes(imageBytes)

        val reader = IsoImageReader()
        reader.openLocalFile(udfIso).use { src ->
            val info = reader.inspectImage(src, udfIso.name, "")
            assertEquals(1, info.directoryCount)
            assertEquals(1, info.fileCount)
            val entry = info.entries.first { it.path == "/VIDEO_TS/TINY.IFO" }
            assertNotNull(entry.inlineData)
            val extracted = ByteArrayOutputStream()
            reader.extractEntryToStream(src, entry, extracted)
            assertArrayEquals(inlineFileBytes, extracted.toByteArray())
        }
    }

    @Test
    fun `audio cd engine converts mono wav and aiff to 16bit wav and builds multi-track bin cue`() = runBlocking {
        // 1. Build a 22,050 Hz Mono 16-bit LE WAV (approx 0.1s = 2205 samples -> doubles to ~4410 stereo frames at 44100Hz)
        val wavSamples = 2205
        val wavDataBytes = wavSamples * 2
        val wavOut = ByteArrayOutputStream().apply {
            write("RIFF".toByteArray())
            val u32 = ByteArray(4)
            BinaryPrimitives.putU32LE(u32, 0, (36 + wavDataBytes).toLong()); write(u32)
            write("WAVE".toByteArray())
            write("fmt ".toByteArray())
            BinaryPrimitives.putU32LE(u32, 0, 16L); write(u32)
            val u16 = ByteArray(2)
            BinaryPrimitives.putU16LE(u16, 0, 1); write(u16) // PCM
            BinaryPrimitives.putU16LE(u16, 0, 1); write(u16) // Mono
            BinaryPrimitives.putU32LE(u32, 0, 22050L); write(u32) // 22.05 kHz
            BinaryPrimitives.putU32LE(u32, 0, 44100L); write(u32) // byteRate
            BinaryPrimitives.putU16LE(u16, 0, 2); write(u16) // blockAlign
            BinaryPrimitives.putU16LE(u16, 0, 16); write(u16) // 16-bit
            write("data".toByteArray())
            BinaryPrimitives.putU32LE(u32, 0, wavDataBytes.toLong()); write(u32)
            for (i in 0 until wavSamples) {
                val sample = ((i * 17) % 10000).toShort()
                write(sample.toInt() and 0xFF)
                write((sample.toInt() ushr 8) and 0xFF)
            }
        }
        val monoWavBytes = wavOut.toByteArray()

        // 2. Build a 44,100 Hz Stereo 16-bit BE AIFF (588 frames = exact 1 CD-DA sector = 2352 bytes PCM)
        val aiffFrames = 588
        val aiffPcmBytes = aiffFrames * 4
        val aiffOut = ByteArrayOutputStream().apply {
            fun put32BE(v: Long) {
                write(((v ushr 24) and 0xFF).toInt())
                write(((v ushr 16) and 0xFF).toInt())
                write(((v ushr 8) and 0xFF).toInt())
                write((v and 0xFF).toInt())
            }
            fun put16BE(v: Int) {
                write((v ushr 8) and 0xFF)
                write(v and 0xFF)
            }
            write("FORM".toByteArray())
            put32BE((4 + 26 + 16 + aiffPcmBytes).toLong())
            write("AIFF".toByteArray())
            write("COMM".toByteArray())
            put32BE(18L)
            put16BE(2) // channels
            put32BE(aiffFrames.toLong())
            put16BE(16) // bits
            // 44100 Hz in 80-bit IEEE 754 extended: 0x400E, 0xAC44, 0x0000...
            write(byteArrayOf(0x40, 0x0E, 0xAC.toByte(), 0x44, 0, 0, 0, 0, 0, 0))
            write("SSND".toByteArray())
            put32BE((8 + aiffPcmBytes).toLong())
            put32BE(0L); put32BE(0L)
            for (i in 0 until aiffFrames * 2) {
                put16BE((i * 13) % 5000)
            }
        }
        val aiffBytes = aiffOut.toByteArray()

        val resolver = ContentStreamResolver(null)
        val convertedWav = ByteArrayOutputStream()
        AudioCdEngine.convertSourceToWav16Bit(
            streamResolver = resolver,
            source = FileContentSource.InMemoryBytes(monoWavBytes),
            filename = "track_mono.wav",
            outputStream = convertedWav
        )
        val outWavBytes = convertedWav.toByteArray()
        assertEquals("RIFF", String(outWavBytes, 0, 4))
        assertEquals("WAVE", String(outWavBytes, 8, 4))
        assertEquals(2, BinaryPrimitives.getU16LE(outWavBytes, 22))
        assertEquals(44100L, BinaryPrimitives.getU32LE(outWavBytes, 24))
        assertEquals(16, BinaryPrimitives.getU16LE(outWavBytes, 34))
        assertTrue(outWavBytes.size > 44 + 4400 * 4)

        // Build multi-track Audio CD BIN + CUE
        val audioRoot = DiscFolder(
            id = "root",
            name = "ROOT",
            parentId = null,
            children = listOf(
                DiscFile("t1", "01_Track.wav", "root", source = FileContentSource.InMemoryBytes(monoWavBytes)),
                DiscFile("t2", "02_Track.aiff", "root", source = FileContentSource.InMemoryBytes(aiffBytes))
            )
        )
        val binFile = File(tempFolder.root, "audio_cd.bin")
        val cueOut = ByteArrayOutputStream()
        val writer = DiscImageWriterEngine(resolver)
        val fsCfg = FileSystemConfig(
            preset = FileSystemPreset.ISO_9660,
            isoLevel = Iso9660Level.LEVEL_1,
            includeJoliet = false,
            outputFormat = OutputImageFormat.BIN_CUE,
            sectorMode = SectorMode.AUDIO_2352
        )
        val capCfg = DiscCapacityConfig(
            mediaPreset = DiscMediaPreset.CD_R_700,
            totalSectors = DiscMediaPreset.CD_R_700.defaultSectors,
            sectorMode = SectorMode.AUDIO_2352
        )
        FileOutputStream(binFile).use { os ->
            val prog = writer.writeImage(
                root = audioRoot,
                fsConfig = fsCfg,
                capacityConfig = capCfg,
                metadata = DiscMetadata(volumeLabel = "MY_MIX"),
                bootConfig = BootConfig(),
                outputStream = os,
                cueOutputStream = cueOut,
                binFilenameForCue = "audio_cd.bin"
            ).toList()
            assertTrue(prog.last().isCompleted)
        }
        assertTrue(binFile.length() >= 2352L * 2L)
        assertEquals(0L, binFile.length() % 2352L)
        val cueText = cueOut.toString()
        assertTrue(cueText.contains("FILE \"audio_cd.bin\" BINARY"))
        assertTrue(cueText.contains("TRACK 01 AUDIO"))
        assertTrue(cueText.contains("TRACK 02 AUDIO"))
        assertTrue(cueText.contains("INDEX 01 00:00:00"))
        assertTrue(AudioCdEngine.validateCueSheet(cueText).isEmpty())
    }

    @Test
    fun `supported format specs list requested vcd, sacd, dvd, and audio cd extensions`() {
        val vcdSpec = DiscFormatRules.formatSpecForTemplate(DiscTemplateId.VCD_2_0)!!
        assertTrue(vcdSpec.primaryExtensions.containsAll(listOf("MPG", "MPEG", "DAT", "AVI", "M2V")))

        val dvdSpec = DiscFormatRules.formatSpecForTemplate(DiscTemplateId.DVD_VIDEO)!!
        assertTrue(dvdSpec.primaryExtensions.containsAll(listOf("MPG", "MPEG", "VOB", "M2V")))

        val audioSpec = DiscFormatRules.formatSpecForTemplate(DiscTemplateId.AUDIO_CD)!!
        assertTrue("WAV" in audioSpec.primaryExtensions)
        assertTrue(audioSpec.autoConvertedExtensions.containsAll(listOf("MP3", "AIFF", "AIF", "M4A", "WMA")))
    }

    @Test
    fun `el torito floppy emulation sets 1 initial sector, patches boot info table, and supports dual uefi sections`() = runBlocking {
        val (root, _) = buildSampleTree()
        val writer = DiscImageWriterEngine(ContentStreamResolver(null))
        val reader = IsoImageReader()

        // 1. 1.44 MB Floppy emulation must write SectorCount = 1 (never 2880) so BIOS loads 512B to 0x7C00
        val floppyBytes = ByteArray(1_474_560).apply {
            BinaryPrimitives.putU16LE(this, 11, 512)
            BinaryPrimitives.putU16LE(this, 19, 2880)
            this[510] = 0x55
            this[511] = 0xAA.toByte()
        }
        val floppyIso = File(tempFolder.root, "floppy_boot.iso")
        FileOutputStream(floppyIso).use { os ->
            writer.writeImage(
                root = root,
                fsConfig = FileSystemConfig(preset = FileSystemPreset.ISO_9660_JOLIET),
                capacityConfig = DiscCapacityConfig(),
                metadata = DiscMetadata(volumeLabel = "FLOPPY_BOOT"),
                bootConfig = BootConfig(
                    enabled = true,
                    bootImageName = "dos144.img",
                    bootImageSource = FileContentSource.InMemoryBytes(floppyBytes),
                    bootImageSize = floppyBytes.size.toLong(),
                    emulationType = BootEmulationType.FLOPPY_1_44,
                    platform = BootPlatform.X86_BIOS
                ),
                outputStream = os
            ).toList()
        }
        reader.openLocalFile(floppyIso).use { src ->
            val info = reader.inspectImage(src, floppyIso.name, "")
            assertTrue(info.integrity.isValid)
            assertTrue(info.isBootable)
            assertEquals(1, info.bootEntries.size)
            val entry = info.bootEntries.first()
            assertEquals(BootEmulationType.FLOPPY_1_44, entry.emulationType)
            assertEquals(1, entry.sectorCount)
            assertEquals(1_474_560L, entry.estimatedSizeBytes)
        }

        // 2. Dual BIOS (No-Emulation + Boot Info Table) + Secondary UEFI section
        val isolinuxPayload = ByteArray(10_243) { idx -> if (idx < 64) 0 else ((idx * 7) and 0xFF).toByte() }
        val efiPayload = ByteArray(512 * 32).apply {
            BinaryPrimitives.putU16LE(this, 11, 512)
            BinaryPrimitives.putU16LE(this, 19, 32)
            this[510] = 0x55
            this[511] = 0xAA.toByte()
        }
        val dualIso = File(tempFolder.root, "dual_bios_uefi.iso")
        FileOutputStream(dualIso).use { os ->
            writer.writeImage(
                root = root,
                fsConfig = FileSystemConfig(preset = FileSystemPreset.ISO_9660_JOLIET),
                capacityConfig = DiscCapacityConfig(),
                metadata = DiscMetadata(volumeLabel = "DUAL_BOOT"),
                bootConfig = BootConfig(
                    enabled = true,
                    bootImageName = "isolinux.bin",
                    bootImageSource = FileContentSource.InMemoryBytes(isolinuxPayload),
                    bootImageSize = isolinuxPayload.size.toLong(),
                    emulationType = BootEmulationType.NO_EMULATION,
                    platform = BootPlatform.X86_BIOS,
                    sectorsToLoad = 4,
                    patchBootInfoTable = true,
                    secondaryEfiSource = FileContentSource.InMemoryBytes(efiPayload),
                    secondaryEfiName = "efisys.bin",
                    secondaryEfiSize = efiPayload.size.toLong()
                ),
                outputStream = os
            ).toList()
        }
        reader.openLocalFile(dualIso).use { src ->
            val info = reader.inspectImage(src, dualIso.name, "")
            assertTrue(info.integrity.isValid)
            assertTrue(info.sectorCount >= 150L)
            assertEquals(2, info.bootEntries.size)
            val bios = info.bootEntries[0]
            val efi = info.bootEntries[1]
            assertEquals(BootPlatform.X86_BIOS, bios.platform)
            assertTrue(bios.hasBootInfoTable)
            assertEquals(isolinuxPayload.size.toLong(), bios.estimatedSizeBytes)

            val patchedSec0 = src.readSector(bios.bootImageLba)
            assertEquals(16L, BinaryPrimitives.getU32LE(patchedSec0, 8))
            assertEquals(bios.bootImageLba, BinaryPrimitives.getU32LE(patchedSec0, 12))
            assertEquals(isolinuxPayload.size.toLong(), BinaryPrimitives.getU32LE(patchedSec0, 16))
            assertTrue(BinaryPrimitives.getU32LE(patchedSec0, 20) != 0L)

            assertEquals(BootPlatform.EFI, efi.platform)
            assertEquals(32, efi.sectorCount)
        }
    }

    @Test
    fun `bootable udf plus iso dvd writes avdp at lba 256 and valid 1_44m el torito boot`() = runBlocking {
        val (root, _) = buildSampleTree()
        val writer = DiscImageWriterEngine(ContentStreamResolver(null))
        val reader = IsoImageReader()

        val floppyBytes = FloppyDiskEngine.buildFloppyImageBytes(
            streamResolver = ContentStreamResolver(null),
            geometry = FloppyDiskEngine.geometryFromPreset(FloppyPreset.FLOPPY_1_44M),
            volumeLabel = "WIN98BOOT"
        )

        val bootDvd = File(tempFolder.root, "boot_dvd_udf.iso")
        FileOutputStream(bootDvd).use { os ->
            writer.writeImage(
                root = root,
                fsConfig = FileSystemConfig(preset = FileSystemPreset.ISO_9660_UDF),
                capacityConfig = DiscCapacityConfig(mediaPreset = DiscMediaPreset.DVD_5),
                metadata = DiscMetadata(volumeLabel = "WIN98_DVD"),
                bootConfig = BootConfig(
                    enabled = true,
                    bootImageName = "win98.img",
                    bootImageSource = FileContentSource.InMemoryBytes(floppyBytes),
                    bootImageSize = floppyBytes.size.toLong(),
                    emulationType = BootEmulationType.FLOPPY_1_44,
                    platform = BootPlatform.X86_BIOS
                ),
                outputStream = os
            ).toList()
        }

        reader.openLocalFile(bootDvd).use { src ->
            val avdp = src.readSector(256L)
            assertEquals(2, BinaryPrimitives.getU16LE(avdp, 0))
            assertEquals(256L, BinaryPrimitives.getU32LE(avdp, 12))

            val info = reader.inspectImage(src, bootDvd.name, "")
            assertTrue(info.integrity.isValid)
            assertTrue(info.isBootable)
            assertNotNull(info.udfRevision)
            assertEquals(1, info.bootEntries.size)
            val entry = info.bootEntries.first()
            assertEquals(BootEmulationType.FLOPPY_1_44, entry.emulationType)
            assertEquals(1, entry.sectorCount)
            assertEquals(1_474_560L, entry.estimatedSizeBytes)
        }
    }

    @Test
    fun `audio cd subcode metadata cue sheet parses cleanly and ripper encodes lossless wav flac and m3u`() = runBlocking {
        assertEquals(listOf(AudioRipFormat.WAV, AudioRipFormat.FLAC), AudioRipFormat.entries)

        val discMeta = AudioCdDiscMetadata(
            albumTitle = "Midnight Sessions",
            albumPerformer = "CSJArchive",
            genre = "Synthwave",
            catalogMcn = "0123456789012",
            discId = "A1092B02",
            date = "2026"
        )
        val trackMetas = listOf(
            AudioTrackMetadata(
                title = "Neon Drive",
                performer = "Riziq",
                isrc = "USRC12600001",
                flags = setOf(CueSubcodeFlag.DCP, CueSubcodeFlag.PRE),
                pregapMsf = "00:02:00",
                index00PauseFrames = 75L,
                postgapMsf = "00:01:00"
            ),
            AudioTrackMetadata(
                title = "Horizon",
                performer = "Riziq",
                flags = setOf(CueSubcodeFlag.FOUR_CH)
            )
        )
        val cueText = AudioCdEngine.buildAudioCdCueSheet(
            binFilename = "Midnight_Sessions.bin",
            title = "Midnight Sessions",
            performer = "CSJArchive",
            trackTitles = listOf("01.wav", "02.wav"),
            trackSectorCounts = listOf(150L, 150L),
            discMeta = discMeta,
            trackMetaList = trackMetas
        )
        assertTrue(cueText.contains("CATALOG 0123456789012"))
        assertTrue(cueText.contains("REM GENRE \"Synthwave\""))
        assertTrue(cueText.contains("REM DISCID A1092B02"))
        assertTrue(cueText.contains("ISRC USRC12600001"))
        assertTrue(cueText.contains("FLAGS DCP PRE"))
        assertTrue(cueText.contains("PREGAP 00:02:00"))
        assertTrue(cueText.contains("INDEX 00 00:00:00"))
        assertTrue(cueText.contains("INDEX 01 00:01:00"))
        assertTrue(cueText.contains("POSTGAP 00:01:00"))
        assertTrue(AudioCdEngine.validateCueSheet(cueText).isEmpty())

        // Create 300 sectors (705,600 bytes) of 16-bit 44.1kHz stereo CD-DA audio
        val binFile = File(tempFolder.root, "Midnight_Sessions.bin")
        val pcmBytes = ByteArray(300 * 2352) { i -> ((i * 17) and 0xFF).toByte() }
        binFile.writeBytes(pcmBytes)

        val parsed = AudioCdEngine.parseCueSheet(cueText, binFile.length(), binFile.absolutePath)
        assertEquals("Midnight Sessions", parsed.discTitle)
        assertEquals(2, parsed.tracks.size)
        val t1 = parsed.tracks[0]
        assertEquals("Neon Drive", t1.title)
        assertEquals("USRC12600001", t1.isrc)
        assertEquals(75L, t1.startSector) // INDEX 01 is at 00:01:00 = 75 sectors
        assertEquals(44L + t1.sectorCount * 2352L, AudioRipperEncoder.estimateRippedWavSizeBytes(t1))

        val reader = IsoImageReader()
        reader.openLocalFile(binFile).use { src ->
            // WAV rip check
            val wavOut = ByteArrayOutputStream()
            AudioRipperEncoder.ripTrackToStream(src, t1, AudioRipFormat.WAV, "Midnight Sessions", wavOut)
            val wav = wavOut.toByteArray()
            assertEquals("RIFF", String(wav, 0, 4))
            assertEquals("WAVE", String(wav, 8, 4))
            assertEquals(44 + t1.sectorCount.toInt() * 2352, wav.size)

            // FLAC rip check
            val flacOut = ByteArrayOutputStream()
            AudioRipperEncoder.ripTrackToStream(src, t1, AudioRipFormat.FLAC, "Midnight Sessions", flacOut)
            val flac = flacOut.toByteArray()
            assertEquals("fLaC", String(flac, 0, 4))
            assertTrue(flac.size > 128)
        }

        val m3u = AudioRipperEncoder.buildM3uPlaylist(
            tracks = parsed.tracks,
            albumTitle = "Midnight Sessions",
            exportedFilenames = listOf("01 - Neon Drive.flac", "02 - Horizon.flac")
        )
        assertTrue(m3u.startsWith("#EXTM3U"))
        assertTrue(m3u.contains("#PLAYLIST:Midnight Sessions"))
        assertTrue(m3u.contains("#EXTINF:1,Riziq - Neon Drive"))
        assertTrue(m3u.contains("01 - Neon Drive.flac"))
    }

    @Test
    fun `floppy disk engine builds valid 1_44m fat12 image with custom label and injected file`() = runBlocking {
        val geom = FloppyDiskEngine.geometryFromPreset(FloppyPreset.FLOPPY_1_44M)
        val payload = "ECHO HELLO FROM DISCFORGE\r\n".toByteArray()
        val floppyBytes = FloppyDiskEngine.buildFloppyImageBytes(
            streamResolver = ContentStreamResolver(null),
            geometry = geom,
            volumeLabel = "MSDOS622",
            files = listOf(FloppyInputFile("AUTOEXEC.BAT", FileContentSource.InMemoryBytes(payload)))
        )

        assertEquals(1_474_560, floppyBytes.size)
        assertEquals(0x55, floppyBytes[510].toInt() and 0xFF)
        assertEquals(0xAA, floppyBytes[511].toInt() and 0xFF)
        assertEquals(512, BinaryPrimitives.getU16LE(floppyBytes, 11))
        assertEquals(2880, BinaryPrimitives.getU16LE(floppyBytes, 19))

        // Root directory starts at sector 1 + 2*9 = 19 (offset 19 * 512 = 9728)
        val rootDirStart = 19 * 512
        val volLabel = String(floppyBytes, rootDirStart, 8).trim()
        assertEquals("MSDOS622", volLabel)
        // Next 32-byte slot holds AUTOEXEC.BAT -> "AUTOEXECBAT"
        val fileEntry = String(floppyBytes, rootDirStart + 32, 11)
        assertEquals("AUTOEXECBAT", fileEntry)
        assertEquals(payload.size.toLong(), BinaryPrimitives.getU32LE(floppyBytes, rootDirStart + 32 + 28))
    }

    @Test
    fun `disc converter engine roundtrips iso to bin cue to iso and builds mdf mds`() = runBlocking {
        val (root, _) = buildSampleTree()
        val writer = DiscImageWriterEngine(ContentStreamResolver(null))
        val isoFile = File(tempFolder.root, "source.iso")
        FileOutputStream(isoFile).use { os ->
            writer.writeImage(
                root = root,
                fsConfig = FileSystemConfig(preset = FileSystemPreset.ISO_9660_JOLIET),
                capacityConfig = DiscCapacityConfig(),
                metadata = DiscMetadata(volumeLabel = "CONV_TEST"),
                bootConfig = BootConfig(),
                outputStream = os
            ).toList()
        }

        val reader = IsoImageReader()
        val binFile = File(tempFolder.root, "converted.bin")
        val cueOut = ByteArrayOutputStream()
        reader.openLocalFile(isoFile).use { src ->
            FileOutputStream(binFile).use { os ->
                DiscConverterEngine.convertImage(
                    source = src,
                    sourceFilename = isoFile.name,
                    targetFormat = DiscConvertFormat.BIN_CUE,
                    primaryOut = os,
                    sidecarOut = cueOut,
                    primaryOutputFilename = binFile.name
                )
            }
        }
        assertEquals(0L, binFile.length() % 2352L)
        assertTrue(cueOut.toString().contains("MODE1/2352"))

        val roundtripIso = File(tempFolder.root, "roundtrip.iso")
        reader.openLocalFile(binFile).use { src ->
            FileOutputStream(roundtripIso).use { os ->
                DiscConverterEngine.convertImage(
                    source = src,
                    sourceFilename = binFile.name,
                    targetFormat = DiscConvertFormat.ISO,
                    primaryOut = os,
                    sidecarOut = null,
                    primaryOutputFilename = roundtripIso.name
                )
            }
        }
        assertEquals(isoFile.length(), roundtripIso.length())
        assertArrayEquals(isoFile.readBytes(), roundtripIso.readBytes())

        val mdfFile = File(tempFolder.root, "converted.mdf")
        val mdsOut = ByteArrayOutputStream()
        reader.openLocalFile(isoFile).use { src ->
            FileOutputStream(mdfFile).use { os ->
                DiscConverterEngine.convertImage(
                    source = src,
                    sourceFilename = isoFile.name,
                    targetFormat = DiscConvertFormat.MDF_MDS,
                    primaryOut = os,
                    sidecarOut = mdsOut,
                    primaryOutputFilename = mdfFile.name
                )
            }
        }
        val mdsBytes = mdsOut.toByteArray()
        assertEquals("MEDIA DESCRIPTOR", String(mdsBytes, 0, 16))
        assertEquals(binFile.length(), mdfFile.length())
    }

    @Test
    fun `disc utils engine inspects fat12 and roundtrips fixed vhd cleanly`() = runBlocking {
        val rawFloppy = FloppyDiskEngine.buildFloppyImageBytes(
            streamResolver = ContentStreamResolver(null),
            geometry = FloppyDiskEngine.geometryFromPreset(FloppyPreset.FLOPPY_720K),
            volumeLabel = "UTILS720"
        )
        val rawFile = File(tempFolder.root, "disk720.img").apply { writeBytes(rawFloppy) }
        val vhdFile = File(tempFolder.root, "disk720.vhd")
        val unpackedFile = File(tempFolder.root, "disk720_unpacked.img")

        val reader = IsoImageReader()
        reader.openLocalFile(rawFile).use { src ->
            val rawInfo = DiscUtilsEngine.inspectContainerAndFilesystems(src, rawFile.name)
            assertTrue(rawInfo.detectedContainer.contains("FAT12"))
            assertFalse(rawInfo.isVhdFixed)

            FileOutputStream(vhdFile).use { os ->
                DiscUtilsEngine.convertRawImgToFixedVhd(src, os)
            }
        }

        assertEquals(rawFloppy.size.toLong() + 512L, vhdFile.length())
        reader.openLocalFile(vhdFile).use { src ->
            val vhdInfo = DiscUtilsEngine.inspectContainerAndFilesystems(src, vhdFile.name)
            assertTrue(vhdInfo.isVhdFixed)
            assertTrue(vhdInfo.detectedContainer.contains("Fixed Hard Disk"))

            FileOutputStream(unpackedFile).use { os ->
                DiscUtilsEngine.convertFixedVhdToRawImg(src, os)
            }
        }
        assertArrayEquals(rawFloppy, unpackedFile.readBytes())
    }

    @Test
    fun `audio cd template disallows bootable sectors even if stale bootConfig is passed`() = runBlocking {
        val audioTpl = TemplateRepository.allTemplates.first { it.id == DiscTemplateId.AUDIO_CD }
        assertEquals(SectorMode.AUDIO_2352, audioTpl.defaultCapacity.sectorMode)
        assertEquals(OutputImageFormat.BIN_CUE, audioTpl.defaultFileSystem.outputFormat)

        val pcm588Frames = ByteArray(44 + 588 * 4).apply {
            "RIFF".toByteArray().copyInto(this, 0)
            BinaryPrimitives.putU32LE(this, 4, (36 + 588 * 4).toLong())
            "WAVE".toByteArray().copyInto(this, 8)
            "fmt ".toByteArray().copyInto(this, 12)
            BinaryPrimitives.putU32LE(this, 16, 16L)
            BinaryPrimitives.putU16LE(this, 20, 1)
            BinaryPrimitives.putU16LE(this, 22, 2)
            BinaryPrimitives.putU32LE(this, 24, 44100L)
            BinaryPrimitives.putU32LE(this, 28, 176400L)
            BinaryPrimitives.putU16LE(this, 32, 4)
            BinaryPrimitives.putU16LE(this, 34, 16)
            "data".toByteArray().copyInto(this, 36)
            BinaryPrimitives.putU32LE(this, 40, (588 * 4).toLong())
        }
        val audioRoot = DiscFolder(
            id = "root",
            name = "ROOT",
            parentId = null,
            children = listOf(
                DiscFile("t1", "01.wav", "root", source = FileContentSource.InMemoryBytes(pcm588Frames))
            )
        )
        val staleBoot = BootConfig(
            enabled = true,
            bootImageName = "dos.img",
            bootImageSource = FileContentSource.InMemoryBytes(ByteArray(1_474_560)),
            bootImageSize = 1_474_560L,
            emulationType = BootEmulationType.FLOPPY_1_44
        )
        val binFile = File(tempFolder.root, "audio_only.bin")
        val cueOut = ByteArrayOutputStream()
        FileOutputStream(binFile).use { os ->
            DiscImageWriterEngine(ContentStreamResolver(null)).writeImage(
                root = audioRoot,
                fsConfig = audioTpl.defaultFileSystem,
                capacityConfig = audioTpl.defaultCapacity,
                metadata = DiscMetadata(volumeLabel = "PURE_AUDIO"),
                bootConfig = staleBoot,
                outputStream = os,
                cueOutputStream = cueOut,
                binFilenameForCue = "audio_only.bin"
            ).toList()
        }
        // Raw CD-DA sectors must match pure audio track size with no ISO/El Torito boot volume descriptor
        assertEquals(2352L, binFile.length())
        assertTrue(cueOut.toString().contains("TRACK 01 AUDIO"))
        assertFalse(cueOut.toString().contains("MODE1"))
    }

    @Test
    fun `cue sheet inspection preserves original cue filename and parses mixed-mode data plus audio tracks`() = runBlocking {
        val quakeCue = """
            FILE "Quake 1.bin" BINARY
              TRACK 01 MODE1/2352
                INDEX 01 00:00:00
              TRACK 02 AUDIO
                PREGAP 00:02:00
                INDEX 01 03:00:00
              TRACK 03 AUDIO
                INDEX 00 05:00:00
                INDEX 01 05:02:00
        """.trimIndent()

        val reader = IsoImageReader()
        val cueOnly = reader.inspectCueSheetWithBin(
            cueFilename = "Quake 1.cue",
            cueText = quakeCue,
            binSource = null,
            binFilename = "",
            binUriString = ""
        )
        assertEquals("Quake 1.cue", cueOnly.filename)
        assertEquals("Quake 1", cueOnly.volumeLabel)
        assertTrue(cueOnly.isAudioCd)
        assertEquals(2, cueOnly.audioTracks.size)
        assertEquals(2, cueOnly.audioTracks[0].trackNumber)
        assertEquals(3, cueOnly.audioTracks[1].trackNumber)
        // Track 02 runs from 03:00:00 (13500) to Track 03 INDEX 00 at 05:00:00 (22500) = 9000 sectors (02:00:00)
        assertEquals(9000L, cueOnly.audioTracks[0].sectorCount)
        assertEquals("02:00:00", cueOnly.audioTracks[0].durationMsf)

        // Linking an ISO+Audio BIN must still keep the original selected .cue filename
        val binFile = File(tempFolder.root, "Quake 1.bin")
        binFile.writeBytes(ByteArray(24_000 * 2352))
        reader.openLocalFile(binFile).use { src ->
            val linked = reader.inspectCueSheetWithBin(
                cueFilename = "Quake 1.cue",
                cueText = quakeCue,
                binSource = src,
                binFilename = "Quake 1.bin",
                binUriString = binFile.toURI().toString()
            )
            assertEquals("Quake 1.cue", linked.filename)
            assertEquals(2, linked.audioTracks.size)
            assertEquals(9000L, linked.audioTracks[0].sectorCount)
            // Track 03 runs from 05:02:00 (22650) to end (24000) = 1350 sectors
            assertEquals(1350L, linked.audioTracks[1].sectorCount)
        }
    }

    @Test
    fun `disc tree manager handles overwrite copy and cancel for existing files`() {
        val origBytes = "original".toByteArray()
        val newBytes = "updated-content".toByteArray()
        val root = DiscFolder(
            id = "root",
            name = "ROOT",
            parentId = null,
            children = listOf(
                DiscFile("old_1", "README.TXT", "root", source = FileContentSource.InMemoryBytes(origBytes))
            )
        )
        val incoming = listOf(
            DiscFile("new_1", "README.TXT", "root", source = FileContentSource.InMemoryBytes(newBytes)),
            DiscFile("new_2", "EXTRA.BIN", "root", source = FileContentSource.InMemoryBytes(newBytes))
        )

        val conflicts = DiscTreeManager.findConflictingNames(root, "root", incoming)
        assertEquals(listOf("README.TXT"), conflicts)

        // 1. OVERWRITE keeps single README.TXT with new id/content + EXTRA.BIN
        val overwritten = DiscTreeManager.addEntriesToFolder(root, "root", incoming, FileConflictAction.OVERWRITE)
        assertEquals(2, overwritten.children.size)
        assertEquals("new_1", overwritten.children.first { it.name == "README.TXT" }.id)

        // 2. COPY keeps old README.TXT and adds README (1).TXT + EXTRA.BIN
        val copied = DiscTreeManager.addEntriesToFolder(root, "root", incoming, FileConflictAction.COPY)
        assertEquals(3, copied.children.size)
        assertTrue(copied.children.any { it.id == "old_1" && it.name == "README.TXT" })
        assertTrue(copied.children.any { it.id == "new_1" && it.name == "README (1).TXT" })
        assertTrue(copied.children.any { it.name == "EXTRA.BIN" })

        // 3. CANCEL keeps old README.TXT unchanged and ignores conflicting incoming README.TXT
        val cancelled = DiscTreeManager.addEntriesToFolder(root, "root", incoming, FileConflictAction.CANCEL)
        assertEquals(2, cancelled.children.size)
        assertEquals("old_1", cancelled.children.first { it.name == "README.TXT" }.id)
        assertTrue(cancelled.children.any { it.name == "EXTRA.BIN" })
    }

    @Test
    fun `compression ratio estimate reflects inner file types rather than iso container`() {
        val textRoot = DiscFolder(
            id = "root",
            name = "ROOT",
            parentId = null,
            children = listOf(
                DiscFile("t1", "README.TXT", "root", source = FileContentSource.InMemoryBytes(ByteArray(100_000))),
                DiscFile("t2", "CONFIG.JSON", "root", source = FileContentSource.InMemoryBytes(ByteArray(100_000)))
            )
        )
        val textEstimate = CapacityCalculator.estimateCompression(textRoot, SectorMode.MODE_1_2048)
        assertEquals(200_000L, textEstimate.originalBytes)
        assertTrue(textEstimate.compressionRatioPercent < 30f)
        assertTrue(textEstimate.spaceSavingsPercent > 70f)
        assertEquals(200_000L, textEstimate.compressibleBytes)
        assertEquals(0L, textEstimate.incompressibleBytes)

        val mediaRoot = DiscFolder(
            id = "root",
            name = "ROOT",
            parentId = null,
            children = listOf(
                DiscFile("m1", "MOVIE.MP4", "root", source = FileContentSource.InMemoryBytes(ByteArray(100_000))),
                DiscFile("m2", "ARCHIVE.ZIP", "root", source = FileContentSource.InMemoryBytes(ByteArray(100_000)))
            )
        )
        val mediaEstimate = CapacityCalculator.estimateCompression(mediaRoot, SectorMode.MODE_1_2048)
        assertEquals(200_000L, mediaEstimate.originalBytes)
        assertTrue(mediaEstimate.compressionRatioPercent >= 95f)
        assertTrue(mediaEstimate.spaceSavingsPercent <= 5f)
        assertEquals(0L, mediaEstimate.compressibleBytes)
        assertEquals(200_000L, mediaEstimate.incompressibleBytes)

        val emptyEstimate = CapacityCalculator.estimateCompression(
            DiscFolder(id = "root", name = "ROOT", parentId = null),
            SectorMode.MODE_1_2048
        )
        assertEquals(0L, emptyEstimate.originalBytes)
        assertEquals(0f, emptyEstimate.compressionRatioPercent)
    }

    @Test
    fun `copy protection toggle writes ecma119 pvd copyright marker and cue remark detected on inspect`() = runBlocking {
        val (root, _) = buildSampleTree()
        val writer = DiscImageWriterEngine(ContentStreamResolver(null))
        val reader = IsoImageReader()

        // Unprotected ISO -> hasCopyProtection false
        val plainIso = File(tempFolder.root, "plain.iso")
        FileOutputStream(plainIso).use { os ->
            writer.writeImage(
                root = root,
                fsConfig = FileSystemConfig(preset = FileSystemPreset.ISO_9660_JOLIET, copyProtectionEnabled = false),
                capacityConfig = DiscCapacityConfig(),
                metadata = DiscMetadata(volumeLabel = "PLAIN_DISC"),
                bootConfig = BootConfig(),
                outputStream = os
            ).toList()
        }
        reader.openLocalFile(plainIso).use { src ->
            val info = reader.inspectImage(src, plainIso.name, "")
            assertFalse(info.hasCopyProtection)
            assertNull(info.copyProtectionDetails)
        }

        // Copy-protected BIN/CUE -> hasCopyProtection true in both PVD and CUE sheet
        val protectedBin = File(tempFolder.root, "protected.bin")
        val protectedCue = ByteArrayOutputStream()
        FileOutputStream(protectedBin).use { os ->
            writer.writeImage(
                root = root,
                fsConfig = FileSystemConfig(
                    preset = FileSystemPreset.ISO_9660_JOLIET,
                    outputFormat = OutputImageFormat.BIN_CUE,
                    copyProtectionEnabled = true
                ),
                capacityConfig = DiscCapacityConfig(sectorMode = SectorMode.MODE_1_2048),
                metadata = DiscMetadata(volumeLabel = "PROTECTED_DISC"),
                bootConfig = BootConfig(),
                outputStream = os,
                cueOutputStream = protectedCue,
                binFilenameForCue = "protected.bin"
            ).toList()
        }
        val cueText = protectedCue.toString()
        assertTrue(cueText.contains("REM COPY_PROTECTION ON"))

        reader.openLocalFile(protectedBin).use { src ->
            val binInfo = reader.inspectImage(src, protectedBin.name, "")
            assertTrue(binInfo.hasCopyProtection)
            assertTrue(binInfo.copyProtectionDetails?.contains("COPY_PROTECTED_MEDIA;1") == true)

            val cueInfo = reader.inspectCueSheetWithBin(
                cueFilename = "protected.cue",
                cueText = cueText,
                binSource = src,
                binFilename = "protected.bin",
                binUriString = protectedBin.toURI().toString()
            )
            assertTrue(cueInfo.hasCopyProtection)
        }
    }

    @Test
    fun `manual compression ratio override sets exact percentage and resets cleanly to auto`() {
        val textRoot = DiscFolder(
            id = "root",
            name = "ROOT",
            parentId = null,
            children = listOf(
                DiscFile("t1", "DOCS.TXT", "root", source = FileContentSource.InMemoryBytes(ByteArray(200_000)))
            )
        )

        val manual37 = CapacityCalculator.estimateCompression(textRoot, SectorMode.MODE_1_2048, manualRatioPercent = 37)
        assertTrue(manual37.isManualOverride)
        assertEquals(37, manual37.manualRatioPercent)
        assertEquals(37f, manual37.compressionRatioPercent)
        assertEquals(63f, manual37.spaceSavingsPercent)
        assertEquals(74_000L, manual37.estimatedCompressedBytes)

        val clampedLow = CapacityCalculator.estimateCompression(textRoot, SectorMode.MODE_1_2048, manualRatioPercent = 0)
        assertEquals(1, clampedLow.manualRatioPercent)
        assertEquals(1f, clampedLow.compressionRatioPercent)

        val clampedHigh = CapacityCalculator.estimateCompression(textRoot, SectorMode.MODE_1_2048, manualRatioPercent = 180)
        assertEquals(100, clampedHigh.manualRatioPercent)
        assertEquals(200_000L, clampedHigh.estimatedCompressedBytes)

        val autoReset = CapacityCalculator.estimateCompression(textRoot, SectorMode.MODE_1_2048, manualRatioPercent = null)
        assertFalse(autoReset.isManualOverride)
        assertNull(autoReset.manualRatioPercent)
        assertTrue(autoReset.compressionRatioPercent < 30f)
    }

    @Test
    fun `iso image reader detects safedisc console header and survives out of bounds protection directory cleanly`() = runBlocking {
        val writer = DiscImageWriterEngine(ContentStreamResolver(null))
        val reader = IsoImageReader()

        // 1. SafeDisc signature file (CLCD32.DLL)
        val safediscRoot = DiscFolder(
            id = "root",
            name = "ROOT",
            parentId = null,
            children = listOf(
                DiscFile("sd1", "CLCD32.DLL", "root", source = FileContentSource.InMemoryBytes(ByteArray(1024))),
                DiscFolder("sub1", "CORRUPT_TRAP", "root")
            )
        )
        val safediscIso = File(tempFolder.root, "safedisc_test.iso")
        FileOutputStream(safediscIso).use { os ->
            writer.writeImage(
                root = safediscRoot,
                fsConfig = FileSystemConfig(preset = FileSystemPreset.ISO_9660_JOLIET),
                capacityConfig = DiscCapacityConfig(),
                metadata = DiscMetadata(volumeLabel = "GAME_DISC"),
                bootConfig = BootConfig(),
                outputStream = os
            ).toList()
        }
        reader.openLocalFile(safediscIso).use { src ->
            val info = reader.inspectImage(src, safediscIso.name, "")
            assertTrue(info.hasCopyProtection)
            assertEquals("SafeDisc", info.copyProtectionScheme)
            assertTrue(info.copyProtectionDetails?.contains("CLCD32.DLL") == true)
        }

        // 2. Console System Area header ("LICENSED BY SONY") + corrupted extent in plain bytes
        val plainBytes = safediscIso.readBytes()
        val sonyBanner = "LICENSED BY SONY COMPUTER ENTERTAINMENT".toByteArray(Charsets.US_ASCII)
        System.arraycopy(sonyBanner, 0, plainBytes, 0, sonyBanner.size)
        val consoleIso = File(tempFolder.root, "psx_header.iso")
        consoleIso.writeBytes(plainBytes)

        reader.openLocalFile(consoleIso).use { src ->
            val info = reader.inspectImage(src, consoleIso.name, "")
            assertTrue(info.hasCopyProtection)
            assertEquals("Console Disc (PlayStation)", info.copyProtectionScheme)
        }
    }

    @Test
    fun `cue sheet scms copy protection flag detected in explorer inspector`() = runBlocking {
        val reader = IsoImageReader()
        val cue = """
            TITLE "Protected Audio"
            PERFORMER "Studio"
            FILE "audio.bin" BINARY
              TRACK 01 AUDIO
                FLAGS SCMS
                INDEX 01 00:00:00
        """.trimIndent()
        val inspected = reader.inspectCueSheetWithBin(
            cueFilename = "audio.cue",
            cueText = cue,
            binSource = null,
            binFilename = "audio.bin",
            binUriString = ""
        )
        assertTrue(inspected.hasCopyProtection)
        assertEquals("SCMS (Serial Copy Management)", inspected.copyProtectionScheme)
    }

    @Test
    fun `explorer checklist selection resolves nested folders and compresses selected entries to zip with progress`() = runBlocking {
        val (root, payloads) = buildSampleTree()
        val isoFile = File(tempFolder.root, "checklist_zip.iso")
        val writer = DiscImageWriterEngine(ContentStreamResolver(null))
        FileOutputStream(isoFile).use { os ->
            writer.writeImage(
                root = root,
                fsConfig = FileSystemConfig(preset = FileSystemPreset.ISO_9660_JOLIET),
                capacityConfig = DiscCapacityConfig(),
                metadata = DiscMetadata(volumeLabel = "ZIP_SELECT"),
                bootConfig = BootConfig(),
                outputStream = os
            ).toList()
        }

        val reader = IsoImageReader()
        reader.openLocalFile(isoFile).use { src ->
            val info = reader.inspectImage(src, isoFile.name, "")
            val resolvedFolder = reader.resolveSelectedEntries(info.entries, setOf("/Documents & Media"))
            assertEquals(2, resolvedFolder.size)
            assertTrue(resolvedFolder.any { it.isDirectory && it.name == "Documents & Media" })
            assertTrue(resolvedFolder.any { !it.isDirectory && it.name == "Long Mixed-Case Report (2026) — Résumé.txt" })

            // Selecting both a parent folder and one of its files + a root file must deduplicate cleanly
            val resolvedMulti = reader.resolveSelectedEntries(
                info.entries,
                setOf(
                    "/Documents & Media",
                    "/Documents & Media/Long Mixed-Case Report (2026) — Résumé.txt",
                    "/README.TXT"
                )
            )
            assertEquals(2, resolvedMulti.count { !it.isDirectory })

            val zipOut = ByteArrayOutputStream()
            val progressSnapshots = mutableListOf<Int>()
            val count = reader.extractEntriesToZipStream(src, resolvedMulti, zipOut) { _, _, _, done, total ->
                val pct = if (total > 0L) ((done * 100L) / total).toInt() else 100
                progressSnapshots.add(pct)
            }
            assertEquals(2, count)
            assertTrue(progressSnapshots.isNotEmpty())
            assertEquals(100, progressSnapshots.last())

            val extractedMap = linkedMapOf<String, ByteArray>()
            java.util.zip.ZipInputStream(zipOut.toByteArray().inputStream()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        extractedMap[entry.name] = zis.readBytes()
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            assertEquals(2, extractedMap.size)
            assertArrayEquals(payloads["README.TXT"], extractedMap["README.TXT"])
            assertArrayEquals(
                payloads["Long Mixed-Case Report (2026) — Résumé.txt"],
                extractedMap["Documents & Media/Long Mixed-Case Report (2026) — Résumé.txt"]
            )
        }
    }

    @Test
    fun `audio cd ripper zips selected wav and flac tracks with m3u playlist and monotonic percentage progress`() = runBlocking {
        val cueText = """
            TITLE "Live Concert"
            PERFORMER "Synth Band"
            FILE "Live_Concert.bin" BINARY
              TRACK 01 AUDIO
                TITLE "Opening"
                INDEX 01 00:00:00
              TRACK 02 AUDIO
                TITLE "Interlude"
                INDEX 01 00:02:00
              TRACK 03 AUDIO
                TITLE "Finale"
                INDEX 01 00:04:00
        """.trimIndent()
        val binFile = File(tempFolder.root, "Live_Concert.bin")
        val pcmData = ByteArray(450 * 2352) { i -> ((i * 29) and 0xFF).toByte() }
        binFile.writeBytes(pcmData)

        val parsed = AudioCdEngine.parseCueSheet(cueText, binFile.length(), binFile.absolutePath)
        assertEquals(3, parsed.tracks.size)
        val selected = parsed.tracks.filter { it.trackNumber in setOf(1, 3) }

        val reader = IsoImageReader()
        reader.openLocalFile(binFile).use { src ->
            // 1. Selected WAV tracks -> .zip
            val wavZipOut = ByteArrayOutputStream()
            val wavPct = mutableListOf<Int>()
            val wavExported = AudioRipperEncoder.ripTracksToZipStream(
                sectorSource = src,
                tracks = selected,
                format = AudioRipFormat.WAV,
                albumTitle = "Live Concert",
                includeM3uPlaylist = true,
                output = wavZipOut
            ) { _, _, _, done, total ->
                wavPct.add(((done * 100L) / total.coerceAtLeast(1L)).toInt())
            }
            assertEquals(listOf("01 - Opening.wav", "03 - Finale.wav"), wavExported)
            assertTrue(wavPct.zipWithNext().all { (a, b) -> a <= b })
            assertEquals(100, wavPct.last())

            val wavZipEntries = linkedMapOf<String, ByteArray>()
            java.util.zip.ZipInputStream(wavZipOut.toByteArray().inputStream()).use { zis ->
                var e = zis.nextEntry
                while (e != null) {
                    wavZipEntries[e.name] = zis.readBytes()
                    zis.closeEntry()
                    e = zis.nextEntry
                }
            }
            assertTrue(wavZipEntries.containsKey("01 - Opening.wav"))
            assertTrue(wavZipEntries.containsKey("03 - Finale.wav"))
            assertTrue(wavZipEntries.containsKey("Live Concert.m3u"))
            assertEquals("RIFF", String(wavZipEntries.getValue("01 - Opening.wav"), 0, 4))
            val m3uBody = String(wavZipEntries.getValue("Live Concert.m3u"), Charsets.UTF_8)
            assertTrue(m3uBody.contains("01 - Opening.wav"))
            assertTrue(m3uBody.contains("03 - Finale.wav"))
            assertFalse(m3uBody.contains("Interlude"))

            // 2. Selected FLAC tracks -> .zip with smooth 2-pass intra-track progress
            val flacZipOut = ByteArrayOutputStream()
            val flacPct = mutableListOf<Int>()
            val flacExported = AudioRipperEncoder.ripTracksToZipStream(
                sectorSource = src,
                tracks = selected,
                format = AudioRipFormat.FLAC,
                albumTitle = "Live Concert",
                includeM3uPlaylist = true,
                output = flacZipOut
            ) { _, _, _, done, total ->
                flacPct.add(((done * 100L) / total.coerceAtLeast(1L)).toInt())
            }
            assertEquals(listOf("01 - Opening.flac", "03 - Finale.flac"), flacExported)
            assertTrue(flacPct.any { it in 1..49 })
            assertTrue(flacPct.zipWithNext().all { (a, b) -> a <= b })
            assertEquals(100, flacPct.last())

            val flacZipEntries = linkedMapOf<String, ByteArray>()
            java.util.zip.ZipInputStream(flacZipOut.toByteArray().inputStream()).use { zis ->
                var e = zis.nextEntry
                while (e != null) {
                    flacZipEntries[e.name] = zis.readBytes()
                    zis.closeEntry()
                    e = zis.nextEntry
                }
            }
            assertEquals("fLaC", String(flacZipEntries.getValue("03 - Finale.flac"), 0, 4))
            assertTrue(flacZipEntries.containsKey("Live Concert.m3u"))
        }
    }

    @Test
    fun `loaded disc details dashboard calculates type capacity and remaining free space across optical media`() {
        fun makeInspected(
            filename: String,
            sectorSize: Int = 2048,
            sectorCount: Long,
            entries: List<InspectedDiscEntry> = emptyList(),
            filesystemSummary: String = "ISO 9660 + Joliet",
            udfRevision: String? = null,
            isAudioCd: Boolean = false
        ): ImageInspectionResult {
            return ImageInspectionResult(
                filename = filename,
                uriString = "file:///$filename",
                imageFormat = if (sectorSize == 2352) "BIN/CUE Raw 2352" else "ISO 2048",
                filesystemSummary = filesystemSummary,
                iso9660Level = if (isAudioCd) null else "Level 2",
                hasJoliet = !isAudioCd,
                hasRockRidge = false,
                udfRevision = udfRevision,
                volumeLabel = "DISC_TEST",
                systemId = "",
                publisherId = "",
                applicationId = "",
                totalImageBytes = sectorCount * sectorSize,
                sectorCount = sectorCount,
                sectorSize = sectorSize,
                fileCount = entries.count { !it.isDirectory },
                directoryCount = entries.count { it.isDirectory },
                creationTimestamp = "2026-12-06",
                discCapacityProfile = "Auto",
                isBootable = false,
                bootDetails = null,
                entries = entries,
                integrity = IntegrityCheckResult(
                    isValid = true,
                    summary = "OK",
                    checks = listOf("Valid"),
                    warnings = emptyList()
                ),
                isAudioCd = isAudioCd
            )
        }

        // 1. Standard CD-R/RW image (250 MB payload in unpadded ISO -> 700 MB CD-R/RW capacity, ~450 MB free)
        val cdFileSize = 250L * 1024L * 1024L
        val cdInspected = makeInspected(
            filename = "game_cd.iso",
            sectorCount = cdFileSize / 2048L + 100L,
            entries = listOf(InspectedDiscEntry("/DATA.BIN", "DATA.BIN", false, cdFileSize, 20L, "", null))
        )
        val cdDetails = CapacityCalculator.calculateLoadedDiscDetails(cdInspected)
        assertEquals(OpticalDiscType.CD_R, cdDetails.discType)
        assertEquals(DiscMediaPreset.CD_R_700.defaultSectors * 2048L, cdDetails.standardCapacityBytes)
        assertEquals(cdInspected.totalImageBytes, cdDetails.usedSpaceBytes)
        assertEquals(cdDetails.standardCapacityBytes - cdInspected.totalImageBytes, cdDetails.remainingFreeBytes)
        assertFalse(cdDetails.exceedsStandardCapacity)

        // 2. Audio CD-DA BIN (2352 B/sector, 4500 sectors -> 1 minute)
        val audioInspected = makeInspected(
            filename = "album.bin",
            sectorSize = 2352,
            sectorCount = 4500L,
            filesystemSummary = "CD-DA Audio (16-bit PCM)",
            isAudioCd = true
        )
        val audioDetails = CapacityCalculator.calculateLoadedDiscDetails(audioInspected)
        assertEquals(OpticalDiscType.AUDIO_CD, audioDetails.discType)
        assertEquals(DiscMediaPreset.CD_R_700.defaultSectors * 2352L, audioDetails.standardCapacityBytes)
        assertEquals((DiscMediaPreset.CD_R_700.defaultSectors - 4500L) * 2352L, audioDetails.remainingFreeBytes)

        // 3. DVD Video (VIDEO_TS directory -> DVD-5 even if small test payload)
        val dvdInspected = makeInspected(
            filename = "movie.iso",
            sectorCount = 50_000L,
            filesystemSummary = "ISO 9660 + UDF 1.02",
            udfRevision = "UDF 1.02",
            entries = listOf(
                InspectedDiscEntry("/VIDEO_TS", "VIDEO_TS", true, 0L, 30L, "", null),
                InspectedDiscEntry("/VIDEO_TS/VTS_01_1.VOB", "VTS_01_1.VOB", false, 90L * 1024L * 1024L, 40L, "", null)
            )
        )
        val dvdDetails = CapacityCalculator.calculateLoadedDiscDetails(dvdInspected)
        assertEquals(OpticalDiscType.DVD, dvdDetails.discType)
        assertEquals(DiscMediaPreset.DVD_5.defaultSectors * 2048L, dvdDetails.standardCapacityBytes)
        assertTrue(dvdDetails.remainingFreeBytes > 4_000_000_000L)

        // 4. Blu-ray (BDMV directory -> Blu-ray 25 GB)
        val bdInspected = makeInspected(
            filename = "bluray_movie.iso",
            sectorCount = 500_000L,
            filesystemSummary = "UDF 2.50",
            udfRevision = "UDF 2.50",
            entries = listOf(
                InspectedDiscEntry("/BDMV", "BDMV", true, 0L, 260L, "", null),
                InspectedDiscEntry("/BDMV/STREAM/00000.m2ts", "00000.m2ts", false, 800L * 1024L * 1024L, 300L, "", null)
            )
        )
        val bdDetails = CapacityCalculator.calculateLoadedDiscDetails(bdInspected)
        assertEquals(OpticalDiscType.BLURAY, bdDetails.discType)
        assertEquals(DiscMediaPreset.BLURAY_25.defaultSectors * 2048L, bdDetails.standardCapacityBytes)
        assertTrue(bdDetails.remainingFreeBytes > 23_000_000_000L)

        // 5. Padded full-capacity CD-R dump (sectorCount == CD_R_700.defaultSectors, 100 MB actual payload)
        val paddedCdInspected = makeInspected(
            filename = "padded_cd.iso",
            sectorCount = DiscMediaPreset.CD_R_700.defaultSectors,
            entries = listOf(InspectedDiscEntry("/APP.EXE", "APP.EXE", false, 100L * 1024L * 1024L, 25L, "", null))
        )
        val paddedDetails = CapacityCalculator.calculateLoadedDiscDetails(paddedCdInspected)
        assertTrue(paddedDetails.isFullCapacityDump)
        assertEquals(100L * 1024L * 1024L, paddedDetails.usedSpaceBytes)
        assertEquals(paddedDetails.standardCapacityBytes - paddedDetails.usedSpaceBytes, paddedDetails.remainingFreeBytes)

        // 6. Manual override of 1.2 GB image onto CD-R shows exceedsStandardCapacity = true & 0 remaining
        val oversizedOnCd = CapacityCalculator.calculateLoadedDiscDetails(
            inspected = dvdInspected.copy(
                totalImageBytes = 1_200_000_000L,
                sectorCount = 1_200_000_000L / 2048L,
                entries = listOf(
                    InspectedDiscEntry("/VIDEO_TS", "VIDEO_TS", true, 0L, 30L, "", null),
                    InspectedDiscEntry("/VIDEO_TS/VTS_01_1.VOB", "VTS_01_1.VOB", false, 1_150_000_000L, 40L, "", null)
                )
            ),
            targetDiscOverride = OpticalDiscType.CD_R
        )
        assertEquals(OpticalDiscType.CD_R, oversizedOnCd.discType)
        assertTrue(oversizedOnCd.exceedsStandardCapacity)
        assertEquals(0L, oversizedOnCd.remainingFreeBytes)
    }

    @Test
    fun `multi language localization supports 26 languages with distinct strings and rtl detection`() {
        val concreteLanguages = AppLanguage.entries.filter { it != AppLanguage.SYSTEM }
        assertEquals(26, concreteLanguages.size)

        // Ensure all 26 concrete languages resolve a non-blank string table and RTL is set only for Arabic
        val distinctStringTables = concreteLanguages.map { lang ->
            val resolvedStrings = AppLocalization.stringsFor(lang)
            assertTrue(resolvedStrings.navHome.isNotBlank())
            assertTrue(resolvedStrings.titleSettings.isNotBlank())
            assertTrue(resolvedStrings.languageSection.isNotBlank())
            assertEquals(lang == AppLanguage.ARABIC, lang.isRtl)
            resolvedStrings
        }.toSet()
        assertEquals(26, distinctStringTables.size)

        // Device locale fallback mapping checks including legacy Android ISO-639 codes
        assertEquals(AppLanguage.INDONESIAN, AppLanguage.fromDeviceLocale(Locale("in", "ID")))
        assertEquals(AppLanguage.FILIPINO, AppLanguage.fromDeviceLocale(Locale("tl", "PH")))
        assertEquals(AppLanguage.CHINESE_TRADITIONAL, AppLanguage.fromDeviceLocale(Locale("zh", "TW")))
        assertEquals(AppLanguage.CHINESE_SIMPLIFIED, AppLanguage.fromDeviceLocale(Locale("zh", "CN")))
        assertEquals(AppLanguage.ARABIC, AppLanguage.fromDeviceLocale(Locale("ar", "SA")))

        val (effectiveAr, arStrings) = AppLocalization.resolve("ar", Locale.ENGLISH)
        assertEquals(AppLanguage.ARABIC, effectiveAr)
        assertTrue(effectiveAr.isRtl)
        assertNotEquals(EnglishStrings.navHome, arStrings.navHome)

        val (effectiveSystemJa, jaStrings) = AppLocalization.resolve("system", Locale.JAPANESE)
        assertEquals(AppLanguage.JAPANESE, effectiveSystemJa)
        assertFalse(effectiveSystemJa.isRtl)
        assertEquals(JapaneseStrings.navHome, jaStrings.navHome)
    }

    @Test
    fun `author iso and templates strings are localized across all 26 languages`() {
        val concreteLanguages = AppLanguage.entries.filter { it != AppLanguage.SYSTEM }
        val en = AppLocalization.stringsFor(AppLanguage.ENGLISH)

        assertEquals("Untitled Optical Disc", en.author.untitledDisc)
        assertEquals("Compression Ratio", en.author.compressionRatioTitle)
        assertEquals("Copy Protection", en.author.copyProtectionTitle)
        assertEquals("CD Templates", en.templates.categoryCd)
        assertEquals("DVD Templates", en.templates.categoryDvd)
        assertEquals("Boot & High-Capacity", en.templates.categorySpecial)

        val expectedTemplateIds = DiscTemplateId.entries.toSet()

        concreteLanguages.forEach { lang ->
            val s = AppLocalization.stringsFor(lang)

            // Author extended pack completeness
            assertTrue("${lang.name} untitledDisc blank", s.author.untitledDisc.isNotBlank())
            assertTrue("${lang.name} compressionRatioTitle blank", s.author.compressionRatioTitle.isNotBlank())
            assertTrue("${lang.name} copyProtectionTitle blank", s.author.copyProtectionTitle.isNotBlank())
            assertTrue("${lang.name} directoryTree blank", s.author.directoryTree.isNotBlank())
            assertTrue("${lang.name} emptyFolderTitle blank", s.author.emptyFolderTitle.isNotBlank())
            assertTrue("${lang.name} volumeProjectMetadata blank", s.author.volumeProjectMetadata.isNotBlank())
            assertTrue("${lang.name} outputContainerFormat blank", s.author.outputContainerFormat.isNotBlank())
            assertTrue("${lang.name} elToritoBootableDisc blank", s.author.elToritoBootableDisc.isNotBlank())
            assertEquals(
                "${lang.name} missing FileSystemPreset descriptions",
                FileSystemPreset.entries.toSet(),
                s.author.presetDescriptions.keys
            )
            assertTrue(s.author.presetDescriptions.values.all { it.isNotBlank() })

            // Templates pack completeness for all 16 templates and 3 categories
            assertTrue("${lang.name} categoryCd blank", s.templates.categoryCd.isNotBlank())
            assertTrue("${lang.name} categoryDvd blank", s.templates.categoryDvd.isNotBlank())
            assertTrue("${lang.name} categorySpecial blank", s.templates.categorySpecial.isNotBlank())
            assertEquals(
                "${lang.name} missing template localizations",
                expectedTemplateIds,
                s.templates.items.keys
            )
            s.templates.items.forEach { (id, text) ->
                assertTrue("${lang.name} ${id.name} title blank", text.title.isNotBlank())
                assertTrue("${lang.name} ${id.name} subtitle blank", text.subtitle.isNotBlank())
                assertTrue("${lang.name} ${id.name} description blank", text.description.isNotBlank())
            }

            if (lang != AppLanguage.ENGLISH) {
                assertNotEquals("${lang.name} untitledDisc still English", en.author.untitledDisc, s.author.untitledDisc)
                assertNotEquals("${lang.name} compressionRatioTitle still English", en.author.compressionRatioTitle, s.author.compressionRatioTitle)
                assertNotEquals("${lang.name} copyProtectionTitle still English", en.author.copyProtectionTitle, s.author.copyProtectionTitle)
                assertNotEquals("${lang.name} directoryTree still English", en.author.directoryTree, s.author.directoryTree)
                assertNotEquals("${lang.name} categoryCd still English", en.templates.categoryCd, s.templates.categoryCd)
                assertNotEquals(
                    "${lang.name} BLANK_DATA_CD description still English",
                    en.templates.templateFor(DiscTemplateId.BLANK_DATA_CD)?.description,
                    s.templates.templateFor(DiscTemplateId.BLANK_DATA_CD)?.description
                )
                assertNotEquals(
                    "${lang.name} VCD_2_0 description still English",
                    en.templates.templateFor(DiscTemplateId.VCD_2_0)?.description,
                    s.templates.templateFor(DiscTemplateId.VCD_2_0)?.description
                )
                assertNotEquals(
                    "${lang.name} BLANK_DATA_CD title still English",
                    en.templates.templateFor(DiscTemplateId.BLANK_DATA_CD)?.title,
                    s.templates.templateFor(DiscTemplateId.BLANK_DATA_CD)?.title
                )
                assertNotEquals(
                    "${lang.name} AUDIO_CD description still English",
                    en.templates.templateFor(DiscTemplateId.AUDIO_CD)?.description,
                    s.templates.templateFor(DiscTemplateId.AUDIO_CD)?.description
                )
            }
        }
    }

    @Test
    fun `clonecd ccd descriptor parsing generation and img roundtrip`() = runBlocking {
        val sampleCcd = """
            [CloneCD]
            Version=3

            [Disc]
            TocEntries=5
            Sessions=1
            DataTracksScrambled=0

            [Session 1]
            PreGapMode=2
            PreGapSubC=0

            [TRACK 1]
            MODE=2
            INDEX 1=0

            [TRACK 2]
            MODE=0
            INDEX 0=150
            INDEX 1=300
        """.trimIndent()

        val parsed = CcdCueSheetParser.parseCcd(sampleCcd)
        assertEquals(2, parsed.tracks.size)
        assertEquals("MODE2_RAW", parsed.tracks[0].modeLabel)
        assertTrue(parsed.tracks[0].isMode2)
        assertEquals(0L, parsed.tracks[0].startLba)
        assertEquals(300L, parsed.tracks[0].frameCount)
        assertEquals("AUDIO", parsed.tracks[1].modeLabel)
        assertTrue(parsed.tracks[1].isAudio)
        assertEquals(300L, parsed.tracks[1].startLba)

        val (root, _) = buildSampleTree()
        val isoFile = File(tempFolder.root, "source_ccd.iso")
        val writer = DiscImageWriterEngine(ContentStreamResolver(null))
        FileOutputStream(isoFile).use { os ->
            writer.writeImage(
                root = root,
                fsConfig = FileSystemConfig(preset = FileSystemPreset.ISO_9660_JOLIET),
                capacityConfig = DiscCapacityConfig(),
                metadata = DiscMetadata(volumeLabel = "CCD_ROUNDTRIP"),
                bootConfig = BootConfig(),
                outputStream = os
            ).toList()
        }

        val reader = IsoImageReader()
        // 1. ISO -> CloneCD .img (2448 B + subchannel) + .ccd descriptor
        val ccdImgFile = File(tempFolder.root, "clonecd_2448.img")
        val ccdOut = ByteArrayOutputStream()
        reader.openLocalFile(isoFile).use { src ->
            FileOutputStream(ccdImgFile).use { os ->
                val outcome = DiscConverterEngine.convertImageWithReport(
                    source = src,
                    sourceFilename = isoFile.name,
                    targetFormat = DiscConvertFormat.CCD_IMG,
                    primaryOut = os,
                    sidecarOut = ccdOut,
                    primaryOutputFilename = ccdImgFile.name,
                    sidecarOutputFilename = "clonecd_2448.ccd",
                    options = DiscConversionOptions(ccdInclude2448Subchannel = true, verifyChecksums = true),
                    cacheDir = tempFolder.root
                )
                assertEquals(2448, outcome.report.outputSectorSize)
                assertNotNull(outcome.report.sha1Hex)
                assertNotNull(outcome.report.crc32Hex)
            }
        }
        assertEquals(0L, ccdImgFile.length() % 2448L)
        val ccdText = ccdOut.toString(Charsets.UTF_8.name())
        assertTrue(ccdText.contains("[CloneCD]"))
        assertTrue(ccdText.contains("[TRACK 1]"))
        assertTrue(ccdText.contains("MODE=1"))

        val reParsedCcd = CcdCueSheetParser.parseCcd(ccdText)
        // 2. Detect CloneCD .ccd descriptor-only input
        val ccdDescFile = File(tempFolder.root, "clonecd_2448.ccd").apply { writeText(ccdText) }
        reader.openLocalFile(ccdDescFile).use { descSrc ->
            val descLayout = DiscConverterEngine.detectInputLayout(descSrc, ccdDescFile.name, reParsedCcd)
            assertTrue(descLayout.isDescriptorOnly)
        }

        // 3. Pair CloneCD 2448 .img + .ccd -> roundtrip back to .iso and verify byte-exact equality
        val roundtripIso = File(tempFolder.root, "from_ccd.iso")
        reader.openLocalFile(ccdImgFile).use { src ->
            val detected = DiscConverterEngine.detectInputLayout(src, ccdImgFile.name, reParsedCcd)
            assertEquals(2448, detected.physicalSectorSize)
            assertEquals(96, detected.subchannelBytes)
            FileOutputStream(roundtripIso).use { os ->
                DiscConverterEngine.convertImage(
                    source = src,
                    sourceFilename = ccdImgFile.name,
                    targetFormat = DiscConvertFormat.ISO,
                    primaryOut = os,
                    sidecarOut = null,
                    primaryOutputFilename = roundtripIso.name
                )
            }
        }
        assertArrayEquals(isoFile.readBytes(), roundtripIso.readBytes())
    }

    @Test
    fun `chd v4 zlib and v5 uncompressed encode inspect and roundtrip cleanly`() = runBlocking {
        val (root, _) = buildSampleTree()
        val isoFile = File(tempFolder.root, "source_chd.iso")
        val writer = DiscImageWriterEngine(ContentStreamResolver(null))
        FileOutputStream(isoFile).use { os ->
            writer.writeImage(
                root = root,
                fsConfig = FileSystemConfig(preset = FileSystemPreset.ISO_9660_JOLIET),
                capacityConfig = DiscCapacityConfig(),
                metadata = DiscMetadata(volumeLabel = "CHD_TEST"),
                bootConfig = BootConfig(),
                outputStream = os
            ).toList()
        }

        val reader = IsoImageReader()

        // 1. ISO -> CHD v4 (Zlib compressed)
        val chdV4File = File(tempFolder.root, "disc_v4.chd")
        reader.openLocalFile(isoFile).use { src ->
            FileOutputStream(chdV4File).use { os ->
                val outcome = DiscConverterEngine.convertImageWithReport(
                    source = src,
                    sourceFilename = isoFile.name,
                    targetFormat = DiscConvertFormat.CHD,
                    primaryOut = os,
                    sidecarOut = null,
                    primaryOutputFilename = chdV4File.name,
                    options = DiscConversionOptions(
                        chdOutputMode = ChdOutputMode.V4_ZLIB,
                        chdZlibLevel = 6,
                        verifyChecksums = true
                    ),
                    cacheDir = tempFolder.root
                )
                assertTrue(outcome.report.outputBytes < isoFile.length())
                assertNotNull(outcome.report.sha1Hex)
            }
        }

        // Inspect CHD v4 header + CHT2 metadata & convert CHD v4 -> ISO and CCD/IMG
        val fromChdV4Iso = File(tempFolder.root, "from_chd_v4.iso")
        val fromChdV4Img = File(tempFolder.root, "from_chd_v4.img")
        val fromChdV4Ccd = ByteArrayOutputStream()
        reader.openLocalFile(chdV4File).use { chdSrc ->
            val detected = DiscConverterEngine.detectInputLayout(chdSrc, chdV4File.name)
            assertTrue(detected.isChd)
            assertEquals(4, detected.chdInfo?.version)
            assertEquals(true, detected.chdInfo?.isReadableCodec)
            assertEquals(1, detected.chdInfo?.tracks?.size)
            assertEquals("MODE1_RAW", detected.chdInfo?.tracks?.first()?.modeLabel)

            FileOutputStream(fromChdV4Iso).use { os ->
                DiscConverterEngine.convertImage(
                    source = chdSrc,
                    sourceFilename = chdV4File.name,
                    targetFormat = DiscConvertFormat.ISO,
                    primaryOut = os,
                    sidecarOut = null,
                    primaryOutputFilename = fromChdV4Iso.name
                )
            }
            FileOutputStream(fromChdV4Img).use { os ->
                DiscConverterEngine.convertImage(
                    source = chdSrc,
                    sourceFilename = chdV4File.name,
                    targetFormat = DiscConvertFormat.CCD_IMG,
                    primaryOut = os,
                    sidecarOut = fromChdV4Ccd,
                    primaryOutputFilename = fromChdV4Img.name
                )
            }
        }
        assertArrayEquals(isoFile.readBytes(), fromChdV4Iso.readBytes())
        assertEquals(0L, fromChdV4Img.length() % 2352L)
        assertTrue(fromChdV4Ccd.toString().contains("[CloneCD]"))

        // 2. ISO -> CHD v5 (Uncompressed 4B map) -> ISO roundtrip
        val chdV5File = File(tempFolder.root, "disc_v5.chd")
        reader.openLocalFile(isoFile).use { src ->
            FileOutputStream(chdV5File).use { os ->
                DiscConverterEngine.convertImageWithReport(
                    source = src,
                    sourceFilename = isoFile.name,
                    targetFormat = DiscConvertFormat.CHD,
                    primaryOut = os,
                    sidecarOut = null,
                    primaryOutputFilename = chdV5File.name,
                    options = DiscConversionOptions(chdOutputMode = ChdOutputMode.V5_UNCOMPRESSED),
                    cacheDir = tempFolder.root
                )
            }
        }

        val fromChdV5Iso = File(tempFolder.root, "from_chd_v5.iso")
        reader.openLocalFile(chdV5File).use { chdSrc ->
            val detected = DiscConverterEngine.detectInputLayout(chdSrc, chdV5File.name)
            assertTrue(detected.isChd)
            assertEquals(5, detected.chdInfo?.version)
            assertEquals(true, detected.chdInfo?.isReadableCodec)
            FileOutputStream(fromChdV5Iso).use { os ->
                DiscConverterEngine.convertImage(
                    source = chdSrc,
                    sourceFilename = chdV5File.name,
                    targetFormat = DiscConvertFormat.ISO,
                    primaryOut = os,
                    sidecarOut = null,
                    primaryOutputFilename = fromChdV5Iso.name
                )
            }
        }
        assertArrayEquals(isoFile.readBytes(), fromChdV5Iso.readBytes())
    }

    @Test
    fun `multi bin mixed audio and data cue sheet parses track 1 data iso and rips separate audio track bins`() = runBlocking {
        val (root, _) = buildSampleTree()
        val writer = DiscImageWriterEngine(ContentStreamResolver(null))
        val track01Iso = File(tempFolder.root, "t1.iso")
        FileOutputStream(track01Iso).use { os ->
            writer.writeImage(
                root = root,
                fsConfig = FileSystemConfig(preset = FileSystemPreset.ISO_9660_JOLIET),
                capacityConfig = DiscCapacityConfig(),
                metadata = DiscMetadata(volumeLabel = "MTM2_DATA"),
                bootConfig = BootConfig(),
                outputStream = os
            ).toList()
        }

        val reader = IsoImageReader()
        val track01Bin = File(tempFolder.root, "Monster Truck (Track 01).bin")
        reader.openLocalFile(track01Iso).use { src ->
            FileOutputStream(track01Bin).use { os ->
                DiscConverterEngine.convertImage(
                    source = src,
                    sourceFilename = track01Iso.name,
                    targetFormat = DiscConvertFormat.BIN_CUE,
                    primaryOut = os,
                    sidecarOut = null,
                    primaryOutputFilename = track01Bin.name
                )
            }
        }

        val track02Bin = File(tempFolder.root, "Monster Truck (Track 02).bin").apply {
            writeBytes(ByteArray(300 * 2352) { i -> ((i * 11) and 0xFF).toByte() })
        }
        val track03Bin = File(tempFolder.root, "Monster Truck (Track 03).bin").apply {
            writeBytes(ByteArray(120 * 2352) { i -> ((i * 29) and 0xFF).toByte() })
        }

        val multiBinCue = """
            FILE "Monster Truck (Track 01).bin" BINARY
              TRACK 01 MODE1/2352
                INDEX 01 00:00:00
            FILE "Monster Truck (Track 02).bin" BINARY
              TRACK 02 AUDIO
                INDEX 00 00:00:00
                INDEX 01 00:02:00
            FILE "Monster Truck (Track 03).bin" BINARY
              TRACK 03 AUDIO
                INDEX 01 00:00:00
        """.trimIndent()

        reader.openLocalFile(track01Bin).use { s1 ->
            reader.openLocalFile(track02Bin).use { s2 ->
                reader.openLocalFile(track03Bin).use { s3 ->
                    val attachedMap = mapOf(
                        track01Bin.name.lowercase() to IsoImageReader.AttachedBinSource(track01Bin.name, track01Bin.toURI().toString(), s1),
                        track02Bin.name.lowercase() to IsoImageReader.AttachedBinSource(track02Bin.name, track02Bin.toURI().toString(), s2),
                        track03Bin.name.lowercase() to IsoImageReader.AttachedBinSource(track03Bin.name, track03Bin.toURI().toString(), s3)
                    )
                    val inspected = reader.inspectCueSheetWithBins(
                        cueFilename = "Monster Truck (USA).cue",
                        cueText = multiBinCue,
                        attachedSourcesByKey = attachedMap,
                        primaryBinHint = track01Bin.name
                    )

                    assertTrue(inspected.isAudioCd)
                    assertEquals(3, inspected.cueFileTracks.size)
                    assertTrue(inspected.cueFileTracks.all { it.isAttached })
                    assertFalse(inspected.cueFileTracks[0].isAudio)
                    assertTrue(inspected.cueFileTracks[1].isAudio)
                    assertTrue(inspected.cueFileTracks[2].isAudio)
                    assertEquals(2, inspected.audioTracks.size)
                    assertEquals(2, inspected.audioTracks[0].trackNumber)
                    assertEquals(track02Bin.name, inspected.audioTracks[0].binFilename)
                    assertEquals(150L, inspected.audioTracks[0].sectorCount)
                    assertEquals(120L, inspected.audioTracks[1].sectorCount)
                    assertTrue(inspected.entries.any { it.name.equals("README.TXT", ignoreCase = true) })

                    val zipOut = ByteArrayOutputStream()
                    val exported = AudioRipperEncoder.ripTracksToZipStream(
                        tracks = inspected.audioTracks,
                        format = AudioRipFormat.WAV,
                        albumTitle = "Monster Truck 2",
                        includeM3uPlaylist = true,
                        output = zipOut,
                        trackSourceProvider = { tr ->
                            when (tr.trackNumber) {
                                2 -> s2
                                3 -> s3
                                else -> s1
                            }
                        }
                    )
                    assertEquals(2, exported.size)
                    assertTrue(zipOut.size() > 1000)
                }
            }
        }
    }

    @Test
    fun `audio data cd template builds mixed mode bin cue with track 1 data and track 2 audio`() = runBlocking {
        val dataBytes = "MIXED_DISC_TRACK_01_HELLO".toByteArray()
        val wav588 = ByteArray(44 + 588 * 4 * 10).apply {
            "RIFF".toByteArray().copyInto(this, 0)
            BinaryPrimitives.putU32LE(this, 4, (36 + 588 * 4 * 10).toLong())
            "WAVE".toByteArray().copyInto(this, 8)
            "fmt ".toByteArray().copyInto(this, 12)
            BinaryPrimitives.putU32LE(this, 16, 16L)
            BinaryPrimitives.putU16LE(this, 20, 1)
            BinaryPrimitives.putU16LE(this, 22, 2)
            BinaryPrimitives.putU32LE(this, 24, 44100L)
            BinaryPrimitives.putU32LE(this, 28, 176400L)
            BinaryPrimitives.putU16LE(this, 32, 4)
            BinaryPrimitives.putU16LE(this, 34, 16)
            "data".toByteArray().copyInto(this, 36)
            BinaryPrimitives.putU32LE(this, 40, (588 * 4 * 10).toLong())
        }
        val root = DiscFolder(
            id = "root",
            name = "ROOT",
            parentId = null,
            children = listOf(
                DiscFolder(
                    id = "f_data",
                    name = "DATA",
                    parentId = "root",
                    children = listOf(
                        DiscFile("d1", "README.TXT", "f_data", source = FileContentSource.InMemoryBytes(dataBytes))
                    )
                ),
                DiscFolder(
                    id = "f_audio",
                    name = "AUDIO_TRACKS",
                    parentId = "root",
                    children = listOf(
                        DiscFile("a1", "01_Theme.wav", "f_audio", source = FileContentSource.InMemoryBytes(wav588))
                    )
                )
            )
        )

        val mixedTpl = TemplateRepository.allTemplates.first { it.id == DiscTemplateId.AUDIO_DATA_CD }
        val binFile = File(tempFolder.root, "mixed_cd.bin")
        val cueOut = ByteArrayOutputStream()
        FileOutputStream(binFile).use { os ->
            val progress = DiscImageWriterEngine(ContentStreamResolver(null)).writeImage(
                root = root,
                fsConfig = mixedTpl.defaultFileSystem,
                capacityConfig = mixedTpl.defaultCapacity,
                metadata = DiscMetadata(volumeLabel = "MIXED_TEST"),
                bootConfig = BootConfig(),
                outputStream = os,
                cueOutputStream = cueOut,
                binFilenameForCue = "mixed_cd.bin",
                authoringMode = DiscAuthoringMode.MIXED_AUDIO_DATA
            ).toList()
            assertTrue(progress.last().isCompleted)
        }

        val cueText = cueOut.toString()
        assertTrue(cueText.contains("TRACK 01 MODE1/2352"))
        assertTrue(cueText.contains("TRACK 02 AUDIO"))

        val reader = IsoImageReader()
        reader.openLocalFile(binFile).use { src ->
            val inspected = reader.inspectCueSheetWithBin(
                cueFilename = "mixed_cd.cue",
                cueText = cueText,
                binSource = src,
                binFilename = binFile.name,
                binUriString = binFile.toURI().toString()
            )
            assertTrue(inspected.isAudioCd)
            assertEquals(1, inspected.audioTracks.size)
            assertEquals(2, inspected.audioTracks[0].trackNumber)
            val readmeEntry = inspected.entries.firstOrNull { it.name.equals("README.TXT", ignoreCase = true) }
            assertNotNull(readmeEntry)
            val extracted = ByteArrayOutputStream()
            reader.extractEntryToStream(src, readmeEntry!!, extracted)
            assertArrayEquals(dataBytes, extracted.toByteArray())
        }
    }

    @Test
    fun `enhanced audio cd supports cd text composer arranger message and session 2 extras data`() = runBlocking {
        val wavFrames = ByteArray(44 + 588 * 4 * 5).apply {
            "RIFF".toByteArray().copyInto(this, 0)
            BinaryPrimitives.putU32LE(this, 4, (36 + 588 * 4 * 5).toLong())
            "WAVE".toByteArray().copyInto(this, 8)
            "fmt ".toByteArray().copyInto(this, 12)
            BinaryPrimitives.putU32LE(this, 16, 16L)
            BinaryPrimitives.putU16LE(this, 20, 1)
            BinaryPrimitives.putU16LE(this, 22, 2)
            BinaryPrimitives.putU32LE(this, 24, 44100L)
            BinaryPrimitives.putU32LE(this, 28, 176400L)
            BinaryPrimitives.putU16LE(this, 32, 4)
            BinaryPrimitives.putU16LE(this, 34, 16)
            "data".toByteArray().copyInto(this, 36)
            BinaryPrimitives.putU32LE(this, 40, (588 * 4 * 5).toLong())
        }
        val audioRoot = DiscFolder(
            id = "root",
            name = "ROOT",
            parentId = null,
            children = listOf(
                DiscFile("t1", "01_Track.wav", "root", source = FileContentSource.InMemoryBytes(wavFrames)),
                DiscFolder(
                    id = "extras",
                    name = "EXTRAS_DATA",
                    parentId = "root",
                    children = listOf(
                        DiscFile("e1", "LINER.TXT", "extras", source = FileContentSource.InMemoryBytes("CD-EXTRA BONUS".toByteArray()))
                    )
                )
            )
        )
        val audioTpl = TemplateRepository.allTemplates.first { it.id == DiscTemplateId.AUDIO_CD }
        val enhancedMeta = AudioCdDiscMetadata(
            albumTitle = "Blue Book Album",
            albumPerformer = "CSJ",
            composer = "Alex Composer",
            arranger = "Sam Arranger",
            message = "Enhanced CD-Extra liner notes",
            isEnhancedCdExtra = true
        )
        val binFile = File(tempFolder.root, "enhanced.bin")
        val cueOut = ByteArrayOutputStream()
        FileOutputStream(binFile).use { os ->
            val progress = DiscImageWriterEngine(ContentStreamResolver(null)).writeImage(
                root = audioRoot,
                fsConfig = audioTpl.defaultFileSystem,
                capacityConfig = audioTpl.defaultCapacity,
                metadata = DiscMetadata(volumeLabel = "BLUEBOOK"),
                bootConfig = BootConfig(),
                outputStream = os,
                cueOutputStream = cueOut,
                binFilenameForCue = "enhanced.bin",
                audioCdMetadata = enhancedMeta,
                authoringMode = DiscAuthoringMode.AUDIO_CD_ENHANCED
            ).toList()
            assertTrue(progress.last().isCompleted)
        }

        val cueText = cueOut.toString()
        assertTrue(cueText.contains("REM COMPOSER \"Alex Composer\""))
        assertTrue(cueText.contains("REM ARRANGER \"Sam Arranger\""))
        assertTrue(cueText.contains("REM MESSAGE \"Enhanced CD-Extra liner notes\""))
        assertTrue(cueText.contains("REM ENHANCED_CD_EXTRA ON"))
        assertTrue(binFile.length() > 5L * 2352L + 20L * 2352L)
    }

    @Test
    fun `disabling enhanced cd extra removes extras data folder and preserves audio tracks`() {
        val wavTrack = DiscFile("t1", "01_Track.wav", "root", source = FileContentSource.InMemoryBytes(ByteArray(1024)))
        var root = DiscFolder(id = "root", name = "ROOT", parentId = null, children = listOf(wavTrack))

        // Enable CD-Extra -> adds EXTRAS_DATA
        root = DiscTreeManager.createSubfolder(root, "root", "EXTRAS_DATA")
        val extras = root.children.filterIsInstance<DiscFolder>().first { it.name == "EXTRAS_DATA" }
        root = DiscTreeManager.addEntriesToFolder(
            root,
            extras.id,
            listOf(DiscFile("e1", "NOTES.TXT", extras.id, source = FileContentSource.InMemoryBytes("hi".toByteArray())))
        )
        assertNotNull(AudioCdEngine.collectEnhancedExtraDataRoot(root))

        // Disable CD-Extra -> removes EXTRAS_DATA while keeping Audio tracks
        root.children.filterIsInstance<DiscFolder>()
            .filter { it.name.equals("EXTRAS_DATA", ignoreCase = true) }
            .forEach { folder -> root = DiscTreeManager.removeEntry(root, folder.id) }

        assertTrue(root.children.none { it is DiscFolder && it.name.equals("EXTRAS_DATA", ignoreCase = true) })
        assertNull(AudioCdEngine.collectEnhancedExtraDataRoot(root))
        assertEquals(1, AudioCdEngine.collectOrderedAudioTracks(root).size)
    }

    @Test
    fun `cddb disc id and filename auto tagger produce valid metadata`() {
        val discId = AudioCdEngine.computeCddbDiscId(listOf(15_000L, 18_750L, 12_000L))
        assertEquals(8, discId.length)
        assertTrue(discId.matches(Regex("[0-9A-F]{8}")))
        assertTrue(discId.endsWith("03"))

        val (title1, artist1) = AudioCdEngine.parseTrackMetadataFromFilename("01 - Kraftwerk - Autobahn.flac")
        assertEquals("Autobahn", title1)
        assertEquals("Kraftwerk", artist1)

        val (title2, artist2) = AudioCdEngine.parseTrackMetadataFromFilename("Track 04_Main_Menu_Theme.wav")
        assertEquals("Main Menu Theme", title2)
        assertEquals("", artist2)
    }

    @Test
    fun `single bin pure audio cd cue keeps fileCount 1 and preserves track music titles`() {
        val singleBinCue = """
            TITLE "Virtual Flights"
            PERFORMER "Stan Lepard"
            FILE "Stan Lepard - Virtual Flights.bin" BINARY
              TRACK 01 AUDIO
                TITLE "Pacific Rim Flight"
                INDEX 01 00:00:00
              TRACK 02 AUDIO
                TITLE "Alpine Glider"
                INDEX 01 03:15:00
              TRACK 03 AUDIO
                TITLE "Sahara Horizon"
                INDEX 01 06:40:00
        """.trimIndent()

        val parsed = AudioCdEngine.parseCueSheetMultiBin(
            cueText = singleBinCue,
            attachedBinsByKey = emptyMap(),
            fallbackSingleBytes = 0L,
            fallbackSingleUri = ""
        )
        assertEquals(1, parsed.fileCount)
        assertEquals(0, parsed.dataTrackCount)
        assertEquals(3, parsed.allFileTracks.size)
        assertTrue(parsed.allFileTracks.all { it.fileIndex == 0 && it.isAudio })
        assertEquals("Pacific Rim Flight", parsed.allFileTracks[0].title)
        assertEquals("Alpine Glider", parsed.allFileTracks[1].title)
        assertEquals("Sahara Horizon", parsed.allFileTracks[2].title)
    }

    @Test
    fun `converter rebuilds ISO 9660 to Joliet, Rock Ridge, UDF, and ISO UDF Bridge accurately`() = runBlocking {
        val dir = tempFolder.newFolder("conv_fs_rebuild")
        val isoSrcFile = File(dir, "source_iso9660.iso")
        val payloadA = "Hello Optical Filesystem Conversion!".toByteArray()
        val payloadB = ByteArray(4096) { (it % 251).toByte() }
        val root = DiscFolder(
            id = "root",
            name = "ROOT",
            parentId = null,
            children = listOf(
                DiscFolder(
                    id = "d1",
                    name = "Documents & Media",
                    parentId = "root",
                    children = listOf(
                        DiscFile("f1", "readme_notes.txt", "d1", source = FileContentSource.InMemoryBytes(payloadA))
                    )
                ),
                DiscFile("f2", "DATA.BIN", "root", source = FileContentSource.InMemoryBytes(payloadB))
            )
        )

        // Create source ISO 9660 Level 2 image
        FileOutputStream(isoSrcFile).use { os ->
            DiscImageWriterEngine(ContentStreamResolver(null)).writeImage(
                root = root,
                fsConfig = FileSystemConfig(preset = FileSystemPreset.ISO_9660, isoLevel = Iso9660Level.LEVEL_2),
                capacityConfig = DiscCapacityConfig(mediaPreset = DiscMediaPreset.CUSTOM, totalSectors = 300L),
                metadata = DiscMetadata(volumeLabel = "ORIG_DISC"),
                bootConfig = BootConfig(),
                outputStream = os
            ).toList()
        }

        val reader = IsoImageReader()

        // 1. Convert ISO 9660 -> ISO 9660 + Joliet
        val jolietFile = File(dir, "out_joliet.iso")
        reader.openLocalFile(isoSrcFile).use { src ->
            FileOutputStream(jolietFile).use { out ->
                val outcome = DiscConverterEngine.convertImageWithReport(
                    source = src,
                    sourceFilename = "source_iso9660.iso",
                    targetFormat = DiscConvertFormat.ISO_9660_JOLIET,
                    primaryOut = out,
                    sidecarOut = null,
                    primaryOutputFilename = "out_joliet.iso",
                    options = DiscConversionOptions(customVolumeLabel = "JOLIET_CONV")
                )
                assertTrue(outcome.report.filesystemSummary?.contains("Joliet") == true)
            }
        }
        val inspectedJoliet = reader.openLocalFile(jolietFile).use { src ->
            reader.inspectImage(src, "out_joliet.iso", "")
        }
        assertTrue(inspectedJoliet.hasJoliet)
        assertNull(inspectedJoliet.udfRevision)
        assertEquals("JOLIET_CONV", inspectedJoliet.volumeLabel)
        assertTrue(inspectedJoliet.entries.any { !it.isDirectory && it.name.equals("DATA.BIN", ignoreCase = true) && it.sizeBytes == payloadB.size.toLong() })

        // 2. Convert ISO 9660 + Joliet -> Pure UDF 2.01
        val udfFile = File(dir, "out_udf.iso")
        reader.openLocalFile(jolietFile).use { src ->
            FileOutputStream(udfFile).use { out ->
                DiscConverterEngine.convertImageWithReport(
                    source = src,
                    sourceFilename = "out_joliet.iso",
                    targetFormat = DiscConvertFormat.UDF,
                    primaryOut = out,
                    sidecarOut = null,
                    primaryOutputFilename = "out_udf.iso",
                    options = DiscConversionOptions(udfRevision = UdfRevision.REV_2_01, customVolumeLabel = "UDF_TARGET")
                )
            }
        }
        val inspectedUdf = reader.openLocalFile(udfFile).use { src ->
            reader.inspectImage(src, "out_udf.iso", "")
        }
        assertNull(inspectedUdf.iso9660Level)
        assertEquals("UDF 2.01", inspectedUdf.udfRevision)
        assertEquals("UDF_TARGET", inspectedUdf.volumeLabel)
        val udfDataEntry = inspectedUdf.entries.first { !it.isDirectory && it.name == "DATA.BIN" }
        val extractedFromUdf = ByteArrayOutputStream()
        reader.openLocalFile(udfFile).use { src ->
            reader.extractEntryToStream(src, udfDataEntry, extractedFromUdf)
        }
        assertArrayEquals(payloadB, extractedFromUdf.toByteArray())

        // 3. Convert UDF -> ISO 9660 + Rock Ridge
        val rrFile = File(dir, "out_rr.iso")
        reader.openLocalFile(udfFile).use { src ->
            FileOutputStream(rrFile).use { out ->
                DiscConverterEngine.convertImageWithReport(
                    source = src,
                    sourceFilename = "out_udf.iso",
                    targetFormat = DiscConvertFormat.ISO_9660_ROCK_RIDGE,
                    primaryOut = out,
                    sidecarOut = null,
                    primaryOutputFilename = "out_rr.iso"
                )
            }
        }
        val inspectedRr = reader.openLocalFile(rrFile).use { src ->
            reader.inspectImage(src, "out_rr.iso", "")
        }
        assertNotNull(inspectedRr.iso9660Level)
        assertTrue(inspectedRr.hasRockRidge)
        assertNull(inspectedRr.udfRevision)

        // 4. Convert -> ISO 9660 + UDF Bridge
        val bridgeFile = File(dir, "out_bridge.iso")
        reader.openLocalFile(rrFile).use { src ->
            FileOutputStream(bridgeFile).use { out ->
                DiscConverterEngine.convertImageWithReport(
                    source = src,
                    sourceFilename = "out_rr.iso",
                    targetFormat = DiscConvertFormat.ISO_UDF_BRIDGE,
                    primaryOut = out,
                    sidecarOut = null,
                    primaryOutputFilename = "out_bridge.iso",
                    options = DiscConversionOptions(udfRevision = UdfRevision.REV_1_02, bridgeIncludeJoliet = true)
                )
            }
        }
        val inspectedBridge = reader.openLocalFile(bridgeFile).use { src ->
            reader.inspectImage(src, "out_bridge.iso", "")
        }
        assertNotNull(inspectedBridge.iso9660Level)
        assertTrue(inspectedBridge.hasJoliet)
        assertEquals("UDF 1.02", inspectedBridge.udfRevision)
    }

    @Test
    fun `converter writes and reads CSO, Nero NRG NER5, and cdrdao TOC BIN accurately`() = runBlocking {
        val dir = tempFolder.newFolder("conv_containers")
        val isoSrc = File(dir, "base.iso")
        val payload = ByteArray(8192) { (it * 7 and 0xFF).toByte() }
        val root = DiscFolder(
            id = "root",
            name = "ROOT",
            parentId = null,
            children = listOf(DiscFile("f1", "TESTFILE.DAT", "root", source = FileContentSource.InMemoryBytes(payload)))
        )
        FileOutputStream(isoSrc).use { os ->
            DiscImageWriterEngine(ContentStreamResolver(null)).writeImage(
                root = root,
                fsConfig = FileSystemConfig(preset = FileSystemPreset.ISO_9660_JOLIET),
                capacityConfig = DiscCapacityConfig(mediaPreset = DiscMediaPreset.CUSTOM, totalSectors = 180L),
                metadata = DiscMetadata(volumeLabel = "CONTAINER_TEST"),
                bootConfig = BootConfig(),
                outputStream = os
            ).toList()
        }

        val reader = IsoImageReader()

        // 1. ISO -> CSO & CSO -> ISO round-trip
        val csoFile = File(dir, "disc.cso")
        reader.openLocalFile(isoSrc).use { src ->
            FileOutputStream(csoFile).use { out ->
                val res = DiscConverterEngine.convertImageWithReport(
                    source = src,
                    sourceFilename = "base.iso",
                    targetFormat = DiscConvertFormat.CSO,
                    primaryOut = out,
                    sidecarOut = null,
                    primaryOutputFilename = "disc.cso",
                    cacheDir = dir
                )
                assertTrue(res.report.outputBytes < isoSrc.length())
            }
        }
        val inspectedCso = reader.openOpticalLocalFile(csoFile).use { src ->
            reader.inspectImage(src, "disc.cso", "")
        }
        assertEquals("CONTAINER_TEST", inspectedCso.volumeLabel)
        val csoEntry = inspectedCso.entries.first { !it.isDirectory && it.name == "TESTFILE.DAT" }
        val csoBytes = ByteArrayOutputStream()
        reader.openOpticalLocalFile(csoFile).use { src ->
            reader.extractEntryToStream(src, csoEntry, csoBytes)
        }
        assertArrayEquals(payload, csoBytes.toByteArray())

        // 2. CSO -> NRG (NER5 trailer) & inspect NRG
        val nrgFile = File(dir, "disc.nrg")
        reader.openLocalFile(csoFile).use { src ->
            val layout = DiscConverterEngine.detectInputLayout(src, "disc.cso")
            assertTrue(layout.isCso)
            assertTrue(layout.hasOpticalFilesystem)
            FileOutputStream(nrgFile).use { out ->
                DiscConverterEngine.convertImageWithReport(
                    source = src,
                    sourceFilename = "disc.cso",
                    targetFormat = DiscConvertFormat.NRG,
                    primaryOut = out,
                    sidecarOut = null,
                    primaryOutputFilename = "disc.nrg"
                )
            }
        }
        val nrgTail = nrgFile.readBytes().let { it.copyOfRange(it.size - 12, it.size) }
        assertEquals("NER5", String(nrgTail, 0, 4))
        val inspectedNrg = reader.openOpticalLocalFile(nrgFile).use { src ->
            reader.inspectImage(src, "disc.nrg", "")
        }
        assertEquals("CONTAINER_TEST", inspectedNrg.volumeLabel)
        assertTrue(inspectedNrg.entries.any { !it.isDirectory && it.name == "TESTFILE.DAT" })

        // 3. NRG -> TOC / BIN
        val tocBinFile = File(dir, "disc_toc.bin")
        val tocSidecar = ByteArrayOutputStream()
        reader.openLocalFile(nrgFile).use { src ->
            val nrgLayout = DiscConverterEngine.detectInputLayout(src, "disc.nrg")
            assertTrue(nrgLayout.isNrg)
            FileOutputStream(tocBinFile).use { out ->
                val res = DiscConverterEngine.convertImageWithReport(
                    source = src,
                    sourceFilename = "disc.nrg",
                    targetFormat = DiscConvertFormat.TOC_BIN,
                    primaryOut = out,
                    sidecarOut = tocSidecar,
                    primaryOutputFilename = "disc_toc.bin",
                    sidecarOutputFilename = "disc_toc.toc"
                )
                assertEquals(2352, res.report.outputSectorSize)
            }
        }
        val tocText = tocSidecar.toString()
        assertTrue(tocText.contains("CD_ROM"))
        assertTrue(tocText.contains("TRACK MODE1_RAW"))
        assertTrue(tocText.contains("DATAFILE \"disc_toc.bin\""))
        assertEquals(0L, tocBinFile.length() % 2352L)
    }

    @Test
    fun `converter rejects filesystem rebuild on raw audio cd bin with clear error`() = runBlocking {
        val dir = tempFolder.newFolder("conv_audio_guard")
        val rawAudioBin = File(dir, "audio_only.bin")
        rawAudioBin.writeBytes(ByteArray(2352 * 40) { 0x22 })
        val out = ByteArrayOutputStream()
        var threw = false
        try {
            IsoImageReader().openLocalFile(rawAudioBin).use { src ->
                DiscConverterEngine.convertImageWithReport(
                    source = src,
                    sourceFilename = "audio_only.bin",
                    targetFormat = DiscConvertFormat.ISO_9660,
                    primaryOut = out,
                    sidecarOut = null,
                    primaryOutputFilename = "audio_only.iso"
                )
            }
        } catch (e: IllegalStateException) {
            threw = e.message?.contains("no ISO 9660 or UDF filesystem", ignoreCase = true) == true
        }
        assertTrue(threw)
    }

    @Test
    fun `cd converter strings are localized across all 26 languages including german and rtl`() {
        val concreteLanguages = AppLanguage.entries.filter { it != AppLanguage.SYSTEM }
        val en = AppLocalization.stringsFor(AppLanguage.ENGLISH)

        assertEquals("CDs & Optical Image Converter", en.converter.heroTitle)
        assertEquals("Bootable (El Torito)", en.converter.bootableBadge)
        assertEquals("Inspect Output in Explorer", en.converter.inspectOutputButton)

        concreteLanguages.forEach { lang ->
            val conv = AppLocalization.stringsFor(lang).converter
            assertTrue("${lang.name} heroTitle blank", conv.heroTitle.isNotBlank())
            assertTrue("${lang.name} sourceSectionTitle blank", conv.sourceSectionTitle.isNotBlank())
            assertTrue("${lang.name} targetSectionTitle blank", conv.targetSectionTitle.isNotBlank())
            assertTrue("${lang.name} optionsSectionTitle blank", conv.optionsSectionTitle.isNotBlank())
            assertTrue("${lang.name} categoryFilesystem blank", conv.categoryFilesystem.isNotBlank())
            assertTrue("${lang.name} categoryContainerRaw blank", conv.categoryContainerRaw.isNotBlank())
            assertTrue("${lang.name} convertSaveCtaPrefix blank", conv.convertSaveCtaPrefix.isNotBlank())
            assertTrue("${lang.name} inspectOutputButton blank", conv.inspectOutputButton.isNotBlank())
            assertTrue("${lang.name} resetOptionsButton blank", conv.resetOptionsButton.isNotBlank())

            DiscConvertFormat.entries.forEach { fmt ->
                val fmtText = conv.formatText(fmt)
                assertTrue("${lang.name} ${fmt.name} label blank", fmtText.label.isNotBlank())
                assertTrue("${lang.name} ${fmt.name} description blank", fmtText.description.isNotBlank())
            }

            if (lang != AppLanguage.ENGLISH) {
                assertNotEquals("${lang.name} heroTitle still English", en.converter.heroTitle, conv.heroTitle)
                assertNotEquals("${lang.name} sourceSectionTitle still English", en.converter.sourceSectionTitle, conv.sourceSectionTitle)
                assertNotEquals("${lang.name} optionsSectionTitle still English", en.converter.optionsSectionTitle, conv.optionsSectionTitle)
                assertNotEquals("${lang.name} inspectOutputButton still English", en.converter.inspectOutputButton, conv.inspectOutputButton)
            }
        }

        // German deep check across sections, options, and format descriptions
        val de = AppLocalization.stringsFor(AppLanguage.GERMAN).converter
        assertEquals("CD- & Abbild-Konverter", de.heroTitle)
        assertEquals("Bootfähig (El Torito)", de.bootableBadge)
        assertEquals("Ausgabe im Explorer prüfen", de.inspectOutputButton)
        assertEquals("Zurücksetzen", de.resetOptionsButton)
        assertNotEquals(
            en.converter.formatText(DiscConvertFormat.ISO_9660_JOLIET).description,
            de.formatText(DiscConvertFormat.ISO_9660_JOLIET).description
        )
        assertNotEquals(
            en.converter.formatText(DiscConvertFormat.UDF).description,
            de.formatText(DiscConvertFormat.UDF).description
        )
    }

    @Test
    fun `converter detectInputLayout reports bootable flag on el torito iso`() = runBlocking {
        val dir = tempFolder.newFolder("conv_boot_probe")
        val bootPayload = ByteArray(1_474_560) { 0x55 }
        val root = DiscFolder(
            id = "root",
            name = "ROOT",
            parentId = null,
            children = listOf(
                DiscFile("f1", "BOOTTEST.TXT", "root", source = FileContentSource.InMemoryBytes("boot".toByteArray()))
            )
        )
        val bootIso = File(dir, "bootable_dos.iso")
        FileOutputStream(bootIso).use { os ->
            DiscImageWriterEngine(ContentStreamResolver(null)).writeImage(
                root = root,
                fsConfig = FileSystemConfig(preset = FileSystemPreset.ISO_9660_JOLIET),
                capacityConfig = DiscCapacityConfig(),
                metadata = DiscMetadata(volumeLabel = "BOOT_TEST"),
                bootConfig = BootConfig(
                    enabled = true,
                    bootImageName = "dos.img",
                    bootImageSource = FileContentSource.InMemoryBytes(bootPayload),
                    bootImageSize = bootPayload.size.toLong(),
                    emulationType = BootEmulationType.FLOPPY_1_44
                ),
                outputStream = os
            ).toList()
        }
        IsoImageReader().openLocalFile(bootIso).use { src ->
            val layout = DiscConverterEngine.detectInputLayout(src, bootIso.name)
            assertTrue(layout.hasOpticalFilesystem)
            assertTrue("Expected El Torito bootable disc detection", layout.isBootable)
        }
    }

    @Test
    fun `hd dvd template udf 250 authoring, detection, and 26 language output localization`() = runBlocking {
        val spec = TemplateRepository.allTemplates.first { it.id == DiscTemplateId.HD_DVD_DISC }
        assertEquals(DiscMediaPreset.HD_DVD_15, spec.defaultCapacity.mediaPreset)
        assertEquals(FileSystemPreset.UDF_ONLY, spec.defaultFileSystem.preset)
        assertEquals(UdfRevision.REV_2_50, spec.defaultFileSystem.udfRevision)

        // Author tiny UDF 2.50 HD-DVD layout and verify CapacityCalculator classifies it as HD_DVD
        val dir = tempFolder.newFolder("hddvd_probe")
        val hvdvdTs = DiscFolder(
            id = "hvdvd",
            name = "HVDVD_TS",
            parentId = "root",
            children = listOf(
                DiscFile(
                    id = "ifo",
                    name = "HV000I01.IFO",
                    parentId = "hvdvd",
                    source = FileContentSource.InMemoryBytes("HDDVD-VMG12".toByteArray())
                )
            )
        )
        val advObj = DiscFolder(
            id = "advobj",
            name = "ADV_OBJ",
            parentId = "root",
            children = listOf(
                DiscFile(
                    id = "discid",
                    name = "DISCID.DAT",
                    parentId = "advobj",
                    source = FileContentSource.InMemoryBytes("HD-DVD-ADV".toByteArray())
                )
            )
        )
        val hdRoot = DiscFolder(id = "root", name = "ROOT", parentId = null, children = listOf(hvdvdTs, advObj))
        val hdIso = File(dir, "hddvd_sample.iso")
        FileOutputStream(hdIso).use { os ->
            DiscImageWriterEngine(ContentStreamResolver(null)).writeImage(
                root = hdRoot,
                fsConfig = spec.defaultFileSystem,
                capacityConfig = spec.defaultCapacity,
                metadata = DiscMetadata(volumeLabel = spec.defaultVolumeLabel),
                bootConfig = BootConfig(),
                outputStream = os
            ).toList()
        }
        val reader = IsoImageReader()
        val inspected = reader.openOpticalLocalFile(hdIso).use { src ->
            reader.inspectImage(src, hdIso.name, "")
        }
        val details = CapacityCalculator.calculateLoadedDiscDetails(inspected)
        assertEquals(OpticalDiscType.HD_DVD, details.discType)

        // Verify all 26 concrete languages cover HD-DVD template and all Author output/sheet strings
        val concreteLanguages = AppLanguage.entries.filter { it != AppLanguage.SYSTEM }
        val en = AppLocalization.stringsFor(AppLanguage.ENGLISH)
        val enHdDvd = en.templates.templateFor(DiscTemplateId.HD_DVD_DISC)
        assertNotNull(enHdDvd)
        assertTrue(en.author.outputCategoryFilesystem.isNotBlank())
        assertTrue(en.author.outputCategoryContainerRaw.isNotBlank())

        concreteLanguages.forEach { lang ->
            val strings = AppLocalization.stringsFor(lang)
            val hdDvdText = strings.templates.templateFor(DiscTemplateId.HD_DVD_DISC)
            assertNotNull("${lang.name} missing HD_DVD_DISC template localization", hdDvdText)
            assertTrue("${lang.name} HD_DVD_DISC title blank", hdDvdText!!.title.isNotBlank())
            assertTrue("${lang.name} HD_DVD_DISC subtitle blank", hdDvdText.subtitle.isNotBlank())
            assertTrue("${lang.name} HD_DVD_DISC description blank", hdDvdText.description.isNotBlank())

            val a = strings.author
            assertTrue("${lang.name} outputCategoryFilesystem blank", a.outputCategoryFilesystem.isNotBlank())
            assertTrue("${lang.name} outputCategoryContainerRaw blank", a.outputCategoryContainerRaw.isNotBlank())
            assertTrue("${lang.name} outputIso9660Desc blank", a.outputIso9660Desc.isNotBlank())
            assertTrue("${lang.name} outputUdfDesc blank", a.outputUdfDesc.isNotBlank())
            assertTrue("${lang.name} audioDataIsoWarning blank", a.audioDataIsoWarning.isNotBlank())
            OutputImageFormat.entries.forEach { fmt ->
                assertTrue("${lang.name} ${fmt.name} desc blank", a.outputFormatDescription(fmt).isNotBlank())
            }
            assertTrue("${lang.name} editSheetLabel blank", a.editSheetLabel("TOC").isNotBlank())
            assertTrue("${lang.name} sheetEditorTitle blank", a.sheetEditorTitle("MDS").isNotBlank())
            assertTrue("${lang.name} sheetSyntaxValidLabel blank", a.sheetSyntaxValidLabel("BIN + CCD").isNotBlank())
            assertTrue("${lang.name} loadSheetLabel blank", a.loadSheetLabel("CCD").isNotBlank())
            assertTrue("${lang.name} saveSheetLabel blank", a.saveSheetLabel("TOC").isNotBlank())
            assertTrue("${lang.name} sheetScriptLabel blank", a.sheetScriptLabel("MDS").isNotBlank())

            if (lang != AppLanguage.ENGLISH) {
                assertNotEquals("${lang.name} HD_DVD_DISC title still English", enHdDvd!!.title, hdDvdText.title)
                assertNotEquals("${lang.name} outputCategoryFilesystem still English", en.author.outputCategoryFilesystem, a.outputCategoryFilesystem)
                assertNotEquals("${lang.name} outputNrgDesc still English", en.author.outputNrgDesc, a.outputNrgDesc)
                assertNotEquals("${lang.name} outputChdDesc still English", en.author.outputChdDesc, a.outputChdDesc)
                assertNotEquals("${lang.name} outputMdfMdsDesc still English", en.author.outputMdfMdsDesc, a.outputMdfMdsDesc)
                assertNotEquals("${lang.name} audioDataIsoWarning still English", en.author.audioDataIsoWarning, a.audioDataIsoWarning)
                assertNotEquals("${lang.name} sheetEditorTitle still English", en.author.sheetEditorTitle("TOC"), a.sheetEditorTitle("TOC"))
            }
        }
    }

    @Test
    fun `multi-format sheet roundtrips and validation for toc ccd and mds`() {
        val tracks = listOf(
            DiscTrackDescriptor(
                trackNumber = 1,
                modeLabel = "AUDIO",
                sectorSize = 2352,
                startLba = 0L,
                frameCount = 450L,
                pregapFrames = 150L,
                controlFlags = 0x10,
                isAudio = true,
                isMode2 = false
            ),
            DiscTrackDescriptor(
                trackNumber = 2,
                modeLabel = "MODE1_RAW",
                sectorSize = 2352,
                startLba = 450L,
                frameCount = 600L,
                pregapFrames = 150L,
                controlFlags = 0x14,
                isAudio = false,
                isMode2 = false
            )
        )

        // 1. Cdrdao .TOC generation, filename patch, and validation
        val tocText = OpticalContainerCodec.buildCdrdaoTocDescriptor(
            binFilename = "original.bin",
            tracks = tracks,
            defaultIsMode2 = false,
            discMeta = AudioCdDiscMetadata(
                albumTitle = "Test Album",
                albumPerformer = "DiscForge Band",
                catalogMcn = "1234567890123"
            ),
            trackTitles = listOf("Intro Track"),
            trackMetaList = listOf(
                AudioTrackMetadata(
                    title = "Intro Track",
                    performer = "DiscForge Band",
                    isrc = "USDF12600001",
                    flags = setOf(CueSubcodeFlag.DCP, CueSubcodeFlag.PRE)
                )
            ),
            copyProtectionEnabled = false
        )
        assertTrue(tocText.contains("CATALOG \"1234567890123\""))
        assertTrue(tocText.contains("CD_TEXT {"))
        assertTrue(tocText.contains("ISRC \"USDF12600001\""))
        assertTrue(tocText.contains("PRE_EMPHASIS"))
        assertTrue(tocText.contains("TRACK AUDIO"))
        assertTrue(tocText.contains("TRACK MODE1_RAW"))
        assertTrue(OpticalContainerCodec.validateTocSheet(tocText).isEmpty())
        val patchedToc = OpticalContainerCodec.patchTocBinFilename(tocText, "renamed_disc.bin")
        assertTrue(patchedToc.contains("AUDIOFILE \"renamed_disc.bin\""))
        assertTrue(patchedToc.contains("DATAFILE \"renamed_disc.bin\""))
        assertTrue(OpticalContainerCodec.validateTocSheet("INVALID HEADER").isNotEmpty())

        // 2. CloneCD .CCD generation and validation
        val ccdText = CcdCueSheetParser.buildCcdDescriptor(
            tracks = tracks,
            totalSectors = 1050L,
            defaultIsMode2 = false
        )
        assertTrue(CcdCueSheetParser.validateCcdSheet(ccdText).isEmpty())
        assertTrue(CcdCueSheetParser.validateCcdSheet("[CloneCD]\nVersion=3").isNotEmpty())

        // 3. Alcohol 120% .MDS text sheet + binary roundtrip
        val mdsText = CcdCueSheetParser.buildMdsSheetText(
            imageFilename = "mixed_disc.mdf",
            tracks = tracks,
            volumeLabel = "MIXED_MDS",
            trackTitles = listOf("Intro Track", "Bonus Data"),
            sessions = 2,
            copyProtectionEnabled = true
        )
        assertTrue(CcdCueSheetParser.validateMdsSheet(mdsText).isEmpty())
        val parsedTextMds = CcdCueSheetParser.parseMdsSheetText(mdsText)
        assertEquals(2, parsedTextMds.tracks.size)
        assertEquals(2, parsedTextMds.sessions)
        assertTrue(parsedTextMds.tracks[0].isAudio)
        assertFalse(parsedTextMds.tracks[1].isAudio)
        assertEquals(450L, parsedTextMds.tracks[0].frameCount)
        assertEquals(600L, parsedTextMds.tracks[1].frameCount)
        assertTrue(CcdCueSheetParser.validateMdsSheet("No header here").isNotEmpty())

        val binaryMds = DiscConverterEngine.buildAlcoholMdsDescriptorMultiTrack(
            tracks = tracks,
            totalSectors = 1050L,
            defaultIsMode2 = false
        )
        val decodedText = CcdCueSheetParser.decodeBinaryMdsToSheetText(binaryMds, "mixed_disc.mdf")
        assertNotNull(decodedText)
        val reparsed = CcdCueSheetParser.parseMdsSheetText(decodedText!!)
        assertEquals(2, reparsed.tracks.size)
        assertTrue(reparsed.tracks[0].isAudio)
        assertEquals(0L, reparsed.tracks[0].startLba)
        assertEquals(450L, reparsed.tracks[0].frameCount)
        assertFalse(reparsed.tracks[1].isAudio)
        assertEquals(450L, reparsed.tracks[1].startLba)
        assertEquals(600L, reparsed.tracks[1].frameCount)
    }

    @Test
    fun `multi-track nero nrg etn2 ner5 footer writes and inspects cleanly`() {
        val dir = tempFolder.newFolder("nrg_multitrack")
        val tracks = listOf(
            DiscTrackDescriptor(
                trackNumber = 1,
                modeLabel = "AUDIO",
                sectorSize = 2352,
                startLba = 0L,
                frameCount = 20L,
                isAudio = true,
                isMode2 = false
            ),
            DiscTrackDescriptor(
                trackNumber = 2,
                modeLabel = "MODE1_RAW",
                sectorSize = 2352,
                startLba = 20L,
                frameCount = 15L,
                isAudio = false,
                isMode2 = false
            )
        )
        val dataBytes = ByteArray(35 * 2352) { (it % 251).toByte() }
        val footer = OpticalContainerCodec.buildNrgNer5Footer(
            tracks = tracks,
            dataByteLength = dataBytes.size.toLong(),
            defaultSectorSize = 2352,
            defaultIsMode2 = false,
            defaultIsAudio = false
        )
        val nrgFile = File(dir, "multitrack.nrg")
        FileOutputStream(nrgFile).use { fos ->
            fos.write(dataBytes)
            fos.write(footer)
        }
        val info = IsoImageReader().openLocalFile(nrgFile).use { src ->
            OpticalContainerCodec.inspectNrg(src)
        }
        assertNotNull(info)
        assertEquals("NER5", info!!.versionLabel)
        assertEquals(2, info.tracks.size)
        assertTrue(info.tracks[0].isAudio)
        assertEquals(20L, info.tracks[0].frameCount)
        assertEquals(0L, info.tracks[0].startLba)
        assertFalse(info.tracks[1].isAudio)
        assertEquals(15L, info.tracks[1].frameCount)
        assertEquals(20L, info.tracks[1].startLba)
        assertEquals(2352, info.tracks[1].sectorSize)
    }

    @Test
    fun `deriveGroupBinaryDiscName formats single summary bin label for multi bin cue discs`() {
        assertEquals(
            "Monster Truck Madness 2 (USA) (OEM).bin",
            com.example.ui.screens.deriveGroupBinaryDiscName(
                cueFilename = "Monster Truck Madness 2 (USA) (OEM).cue",
                binFilenames = (1..10).map { "Monster Truck Madness 2 (USA) (OEM) (Track %02d).bin".format(it) }
            )
        )
        assertEquals(
            "Game Disc.bin",
            com.example.ui.screens.deriveGroupBinaryDiscName(
                cueFilename = "",
                binFilenames = listOf("Game Disc (Track 01).bin", "Game Disc (Track 02).bin")
            )
        )
    }

    @Test
    fun `app settings preserve themeMode and dynamicColor defaults cleanly`() {
        val defaults = com.example.storage.AppSettings()
        assertEquals(com.example.ui.theme.ThemeMode.SYSTEM, defaults.themeMode)
        assertTrue(defaults.dynamicColorEnabled)
        assertFalse(defaults.copy(dynamicColorEnabled = false).dynamicColorEnabled)

        val concreteLanguages = AppLanguage.entries.filter { it != AppLanguage.SYSTEM }
        assertEquals(26, concreteLanguages.size)
        concreteLanguages.forEach { lang ->
            val strings = AppLocalization.stringsFor(lang)
            assertTrue("Missing dynamicColorTitle for ${lang.code}", strings.dynamicColorTitle.isNotBlank())
            assertTrue("Missing dynamicColorDesc for ${lang.code}", strings.dynamicColorDesc.isNotBlank())
        }
    }

    @Test
    fun `author drag and drop moveEntry moves files and folders into target folder or root optical disc`() {
        val fileA = com.example.model.DiscFile(
            id = "file_a",
            name = "setup.exe",
            extension = "EXE",
            source = com.example.model.FileContentSource.InMemoryBytes(byteArrayOf(1, 2, 3)),
            parentId = "root"
        )
        val fileNested = com.example.model.DiscFile(
            id = "file_nested",
            name = "readme.txt",
            extension = "TXT",
            source = com.example.model.FileContentSource.InMemoryBytes(byteArrayOf(4, 5)),
            parentId = "dir_sub"
        )
        val subFolder = com.example.model.DiscFolder(
            id = "dir_sub",
            name = "DOCS",
            parentId = "dir_main",
            children = listOf(fileNested)
        )
        val mainFolder = com.example.model.DiscFolder(
            id = "dir_main",
            name = "ASSETS",
            parentId = "root",
            children = listOf(subFolder)
        )
        val root = com.example.model.DiscFolder(
            id = "root",
            name = "DISC_ROOT",
            parentId = null,
            children = listOf(fileA, mainFolder)
        )

        // Move root file into subfolder DOCS
        val afterMoveToSub = com.example.engine.DiscTreeManager.moveEntry(root, "file_a", "dir_sub")
        assertNull(afterMoveToSub.children.firstOrNull { it.id == "file_a" })
        val movedFileInSub = com.example.engine.DiscTreeManager.findFolder(afterMoveToSub, "dir_sub")
            ?.children?.firstOrNull { it.id == "file_a" }
        assertNotNull(movedFileInSub)
        assertEquals("dir_sub", movedFileInSub!!.parentId)

        // Move nested file directly to Root Optical Disc ("root") on release
        val afterMoveToRoot = com.example.engine.DiscTreeManager.moveEntry(afterMoveToSub, "file_nested", "root")
        val movedToRoot = afterMoveToRoot.children.firstOrNull { it.id == "file_nested" }
        assertNotNull(movedToRoot)
        assertEquals("root", movedToRoot!!.parentId)
        assertNull(
            com.example.engine.DiscTreeManager.findFolder(afterMoveToRoot, "dir_sub")
                ?.children?.firstOrNull { it.id == "file_nested" }
        )

        // Move folder DOCS from ASSETS directly to Root Optical Disc ("root")
        val afterFolderMove = com.example.engine.DiscTreeManager.moveEntry(afterMoveToRoot, "dir_sub", "root")
        assertNotNull(afterFolderMove.children.firstOrNull { it.id == "dir_sub" })
        assertTrue(
            com.example.engine.DiscTreeManager.findFolder(afterFolderMove, "dir_main")
                ?.children?.none { it.id == "dir_sub" } == true
        )

        // Guard: moving a folder into itself or a descendant is a safe no-op
        val selfGuard = com.example.engine.DiscTreeManager.moveEntry(afterMoveToRoot, "dir_main", "dir_sub")
        assertEquals(afterMoveToRoot, selfGuard)
    }

    @Test
    fun `cdg lyrics engine parses lrc and txt converts and embeds enhanced cd session files`() = runBlocking {
        val rawTxt = "Opening verse line\nChorus singing along"
        val convertedLrc = CdgLyricsEngine.convertTxtToLrc(
            rawText = rawTxt,
            trackTitle = "Anthem",
            artist = "DiscForge Band",
            durationMs = 20_000L
        )
        assertTrue(convertedLrc.contains("[ti:Anthem]"))
        assertTrue(convertedLrc.contains("[ar:DiscForge Band]"))
        assertTrue(convertedLrc.contains("Opening verse line"))

        val parsed = CdgLyricsEngine.parseLyrics(convertedLrc, 20_000L)
        assertTrue(parsed.isSyncedLrc)
        assertEquals(2, parsed.lines.size)

        val cdgBytes = CdgLyricsEngine.generateCdgFileBytes(
            rawLyricsText = convertedLrc,
            trackTitle = "Anthem",
            artist = "DiscForge Band",
            durationMs = 12_000L,
            palette = CdgPalettePreset.CLASSIC_BLUE
        )
        assertTrue(cdgBytes.isNotEmpty())
        assertEquals(0, cdgBytes.size % CdgLyricsEngine.CDG_PACKET_SIZE)
        val rendered = CdgLyricsEngine.renderCdgScreenAtTime(cdgBytes, 4_000L)
        assertEquals(CdgLyricsEngine.CDG_SCREEN_WIDTH * CdgLyricsEngine.CDG_SCREEN_HEIGHT, rendered.size)

        // Enhanced Audio CD BIN/CUE embeds CDG_LYRICS folder inside Session 2
        val wavTrack = ByteArray(44 + 44_100 * 4 / 2).apply {
            val wavHdr = AudioConverterProEngine.buildWavHeader44((size - 44).toLong(), 44_100, 2, 16)
            wavHdr.copyInto(this, 0)
        }
        val audioFile = DiscFile(
            id = "track_1",
            name = "01_Anthem.wav",
            extension = "WAV",
            parentId = "root",
            source = FileContentSource.InMemoryBytes(wavTrack)
        )
        val extrasDir = DiscFolder(
            id = "extras",
            name = "EXTRAS_DATA",
            parentId = "root",
            children = listOf(
                DiscFile(
                    id = "note",
                    name = "NOTES.TXT",
                    extension = "TXT",
                    parentId = "extras",
                    source = FileContentSource.InMemoryBytes("Bonus Notes".toByteArray())
                )
            )
        )
        val root = DiscFolder(id = "root", name = "ROOT", parentId = null, children = listOf(audioFile, extrasDir))
        val trackMeta = mapOf(
            "track_1" to AudioTrackMetadata(
                title = "Anthem",
                performer = "DiscForge Band",
                cdgLyricsText = convertedLrc,
                cdgLyricsFilename = "anthem.lrc",
                cdgEnabled = true,
                cdgPalette = CdgPalettePreset.CYAN_NEON
            )
        )

        val binFile = File(tempFolder.root, "enhanced_cdg.bin")
        val cueOut = ByteArrayOutputStream()
        val writer = DiscImageWriterEngine(ContentStreamResolver(null))
        FileOutputStream(binFile).use { bos ->
            writer.writeImage(
                root = root,
                fsConfig = FileSystemConfig(
                    outputFormat = OutputImageFormat.BIN_CUE,
                    sectorMode = SectorMode.AUDIO_2352
                ),
                capacityConfig = DiscCapacityConfig(sectorMode = SectorMode.AUDIO_2352),
                metadata = DiscMetadata(volumeLabel = "CDG_ENHANCED"),
                bootConfig = BootConfig(),
                outputStream = bos,
                cueOutputStream = cueOut,
                binFilenameForCue = binFile.name,
                audioCdMetadata = AudioCdDiscMetadata(albumTitle = "Live Album", isEnhancedCdExtra = true),
                trackMetadataMap = trackMeta,
                authoringMode = DiscAuthoringMode.AUDIO_CD_ENHANCED
            ).toList()
        }
        val cueStr = cueOut.toString(Charsets.UTF_8.name())
        assertTrue(cueStr.contains("REM CDG_GRAPHICS ON"))
        assertTrue(cueStr.contains("CDG_LYRICS/"))
    }

    @Test
    fun `audio converter pro transcodes wav to flac aiff wav24 and raw pcm`() = runBlocking {
        val sampleCount = 4410 * 2 // 0.1s stereo 44.1 kHz
        val wavBytes = ByteArray(44 + sampleCount * 2)
        AudioConverterProEngine.buildWavHeader44((sampleCount * 2).toLong(), 44_100, 2, 16).copyInto(wavBytes, 0)
        for (i in 0 until sampleCount) {
            val s = ((i % 200) - 100) * 100
            wavBytes[44 + i * 2] = (s and 0xFF).toByte()
            wavBytes[44 + i * 2 + 1] = ((s ushr 8) and 0xFF).toByte()
        }
        val source = FileContentSource.InMemoryBytes(wavBytes)
        val resolver = ContentStreamResolver(null)

        val meta = AudioConverterProEngine.probeSourceAudio(null, resolver, source, "tone.wav")
        assertEquals(44_100, meta.sampleRate)
        assertEquals(2, meta.channels)
        assertTrue(meta.waveformPeaks.isNotEmpty())

        // FLAC lossless
        val flacOut = ByteArrayOutputStream()
        val flacRep = AudioConverterProEngine.convertAudioPro(
            context = null,
            streamResolver = resolver,
            source = source,
            sourceFilename = "tone.wav",
            outputFilename = "tone.flac",
            options = AudioProConversionOptions(outputFormat = AudioProOutputFormat.FLAC, normalizePeak = true),
            outputStream = flacOut
        )
        val flacBytes = flacOut.toByteArray()
        assertTrue(flacBytes.size > 40)
        assertEquals("fLaC", String(flacBytes, 0, 4, Charsets.US_ASCII))
        assertTrue(flacRep.peakNormalizedGainDb > 0f)

        // AIFF big-endian
        val aiffOut = ByteArrayOutputStream()
        AudioConverterProEngine.convertAudioPro(
            context = null,
            streamResolver = resolver,
            source = source,
            sourceFilename = "tone.wav",
            outputFilename = "tone.aiff",
            options = AudioProConversionOptions(outputFormat = AudioProOutputFormat.AIFF),
            outputStream = aiffOut
        )
        val aiffBytes = aiffOut.toByteArray()
        assertEquals("FORM", String(aiffBytes, 0, 4, Charsets.US_ASCII))
        assertEquals("AIFF", String(aiffBytes, 8, 4, Charsets.US_ASCII))

        // WAV 24-bit & Raw PCM sector-aligned
        val rawOut = ByteArrayOutputStream()
        AudioConverterProEngine.convertAudioPro(
            context = null,
            streamResolver = resolver,
            source = source,
            sourceFilename = "tone.wav",
            outputFilename = "tone.pcm",
            options = AudioProConversionOptions(outputFormat = AudioProOutputFormat.RAW_PCM),
            outputStream = rawOut
        )
        assertEquals(0, rawOut.size() % 2352)
    }

    @Test
    fun `capacity simulator calculates fit overflow and overhead across data and audio tracks`() {
        val cdResult = CapacityCalculator.simulateOpticalCapacity(
            mediaPreset = DiscMediaPreset.CD_R_700,
            customTotalSectors = DiscMediaPreset.CD_R_700.defaultSectors,
            sectorMode = SectorMode.AUDIO_2352,
            fsPreset = FileSystemPreset.ISO_9660_JOLIET,
            includeRockRidge = false,
            includeBootloader = false,
            dataItems = listOf(CapacityCalculator.CapacitySimDataItem("d1", "Extras", 50L * 1024L * 1024L)),
            audioItems = listOf(CapacityCalculator.CapacitySimAudioItem("a1", "Song 1", 240L))
        )
        assertTrue(cdResult.fitsDisc)
        assertEquals(18_150L, cdResult.audioSectors) // (240 + 2) * 75

        val overflowResult = CapacityCalculator.simulateOpticalCapacity(
            mediaPreset = DiscMediaPreset.CD_R_700,
            customTotalSectors = DiscMediaPreset.CD_R_700.defaultSectors,
            sectorMode = SectorMode.MODE_1_2048,
            fsPreset = FileSystemPreset.ISO_9660,
            includeRockRidge = true,
            includeBootloader = true,
            dataItems = listOf(CapacityCalculator.CapacitySimDataItem("big", "Big.bin", 900L * 1024L * 1024L)),
            audioItems = emptyList()
        )
        assertFalse(overflowResult.fitsDisc)
        assertTrue(overflowResult.overflowBytes > 0L)
    }

    @Test
    fun `iso and udf checksum calculation returns valid deterministic md5 and sha256`() = runBlocking {
        val (root, _) = buildSampleTree()
        val udfFile = File(tempFolder.root, "checksum_test.iso")
        val writer = DiscImageWriterEngine(ContentStreamResolver(null))
        FileOutputStream(udfFile).use { os ->
            writer.writeImage(
                root = root,
                fsConfig = FileSystemConfig(
                    preset = FileSystemPreset.UDF_ONLY,
                    includeUdf = true,
                    udfRevision = UdfRevision.REV_1_02
                ),
                capacityConfig = DiscCapacityConfig(mediaPreset = DiscMediaPreset.DVD_5),
                metadata = DiscMetadata(volumeLabel = "HASH_UDF"),
                bootConfig = BootConfig(),
                outputStream = os
            ).toList()
        }
        val reader = IsoImageReader()
        val res = reader.computeChecksums(udfFile)
        assertEquals(32, res.md5.length)
        assertEquals(64, res.sha256.length)
        assertEquals(40, res.sha1.length)
        assertEquals(udfFile.length(), res.byteCount)

        // Recomputing yields identical hashes
        val res2 = reader.computeChecksums(udfFile)
        assertEquals(res.md5, res2.md5)
        assertEquals(res.sha256, res2.sha256)
    }

    @Test
    fun `audio converter pro encodes mp3 and ogg with custom sample rates bitrates and metadata`() = runBlocking {
        // Check supportsBitrate restriction: ONLY MP3, M4A_AAC, OGG support bitrate
        assertTrue(AudioProOutputFormat.MP3.supportsBitrate)
        assertTrue(AudioProOutputFormat.M4A_AAC.supportsBitrate)
        assertTrue(AudioProOutputFormat.OGG.supportsBitrate)
        assertFalse(AudioProOutputFormat.WAV_16.supportsBitrate)
        assertFalse(AudioProOutputFormat.WAV_24.supportsBitrate)
        assertFalse(AudioProOutputFormat.FLAC.supportsBitrate)
        assertFalse(AudioProOutputFormat.AIFF.supportsBitrate)
        assertFalse(AudioProOutputFormat.RAW_PCM.supportsBitrate)

        // Generate 0.5s 440 Hz stereo 44.1 kHz sine tone WAV
        val sr = 44_100
        val totalSamples = sr / 2
        val pcmBytes = ByteArray(totalSamples * 4)
        for (i in 0 until totalSamples) {
            val s = (kotlin.math.sin(2.0 * kotlin.math.PI * 440.0 * i / sr.toDouble()) * 16000.0).toInt()
            val lo = (s and 0xFF).toByte()
            val hi = ((s ushr 8) and 0xFF).toByte()
            pcmBytes[i * 4] = lo; pcmBytes[i * 4 + 1] = hi
            pcmBytes[i * 4 + 2] = lo; pcmBytes[i * 4 + 3] = hi
        }
        val wavBytes = AudioConverterProEngine.buildWavHeader44(pcmBytes.size.toLong(), sr, 2, 16) + pcmBytes
        val source = FileContentSource.InMemoryBytes(wavBytes)
        val resolver = ContentStreamResolver(null)

        // 1. Encode to .MP3 with custom bitrate (192 kbps), custom sample rate (48000 Hz), ID3 tags, and DC offset removal
        val mp3Out = ByteArrayOutputStream()
        val mp3Report = AudioConverterProEngine.convertAudioPro(
            context = null,
            streamResolver = resolver,
            source = source,
            sourceFilename = "test_tone.wav",
            outputFilename = "test_tone.mp3",
            options = AudioProConversionOptions(
                outputFormat = AudioProOutputFormat.MP3,
                targetSampleRate = 48_000,
                bitrateKbps = 192,
                removeDcOffset = true,
                preampGainDb = 2.0f,
                tagTitle = "Sine 440",
                tagArtist = "DiscForge Studio",
                tagAlbum = "Lab"
            ),
            outputStream = mp3Out
        )
        val mp3Bytes = mp3Out.toByteArray()
        assertTrue(mp3Bytes.size > 1000)
        assertEquals("ID3", String(mp3Bytes, 0, 3, Charsets.US_ASCII))
        assertEquals(48_000, mp3Report.targetSampleRate)
        assertEquals(192, mp3Report.bitrateKbps)
        // Verify MPEG-1 Layer III frame sync word exists after ID3 header
        val id3Size = ((mp3Bytes[6].toInt() and 0x7F) shl 21) or
            ((mp3Bytes[7].toInt() and 0x7F) shl 14) or
            ((mp3Bytes[8].toInt() and 0x7F) shl 7) or
            (mp3Bytes[9].toInt() and 0x7F)
        val frameStart = 10 + id3Size
        assertEquals(0xFF, mp3Bytes[frameStart].toInt() and 0xFF)
        assertEquals(0xFA, mp3Bytes[frameStart + 1].toInt() and 0xFE) // MPEG-1 Layer III no-CRC = 0xFB

        // 2. Encode to .OGG with custom sample rate (24000 Hz) & bitrate
        val oggOut = ByteArrayOutputStream()
        val oggReport = AudioConverterProEngine.convertAudioPro(
            context = null,
            streamResolver = resolver,
            source = source,
            sourceFilename = "test_tone.wav",
            outputFilename = "test_tone.ogg",
            options = AudioProConversionOptions(
                outputFormat = AudioProOutputFormat.OGG,
                targetSampleRate = 24_000,
                bitrateKbps = 128,
                tagTitle = "Ogg Track"
            ),
            outputStream = oggOut
        )
        val oggBytes = oggOut.toByteArray()
        assertTrue(oggBytes.size > 500)
        assertEquals("OggS", String(oggBytes, 0, 4, Charsets.US_ASCII))
        assertEquals(24_000, oggReport.targetSampleRate)
        assertEquals(128, oggReport.bitrateKbps)

        // 3. Custom sample rate works for RAW_PCM / WAV_16 (e.g. 88200 Hz)
        val customRateOut = ByteArrayOutputStream()
        val customRep = AudioConverterProEngine.convertAudioPro(
            context = null,
            streamResolver = resolver,
            source = source,
            sourceFilename = "test_tone.wav",
            outputFilename = "custom_88k.pcm",
            options = AudioProConversionOptions(
                outputFormat = AudioProOutputFormat.RAW_PCM,
                targetSampleRate = 88_200,
                stereoChannels = false
            ),
            outputStream = customRateOut
        )
        assertEquals(88_200, customRep.targetSampleRate)
        assertEquals(1, customRep.channels)
        assertEquals(null, customRep.bitrateKbps)
        assertTrue(AudioConverterProEngine.estimateOutputSizeBytes(10_000L, AudioProConversionOptions(outputFormat = AudioProOutputFormat.MP3, bitrateKbps = 320)) > 350_000L)
    }

    @Test
    fun `audio cd enhanced embeds red book cdg rw_raw subchannels session 2 cdg_lyrics chd and toc cleanly`() = runBlocking {
        // 1. Template creates EXTRAS_DATA/CDG_LYRICS directory by default
        val audioTpl = TemplateRepository.allTemplates.first { it.id == DiscTemplateId.AUDIO_CD }
        val tplRoot = TemplateRepository.instantiateTemplateRoot(
            context = null,
            templateId = audioTpl.id,
            volumeLabel = audioTpl.defaultVolumeLabel,
            preserveLegacyAutorun = false
        )
        val tplExtras = tplRoot.children.filterIsInstance<DiscFolder>().firstOrNull { it.name == "EXTRAS_DATA" }
        assertNotNull(tplExtras)
        val tplCdg = tplExtras!!.children.filterIsInstance<DiscFolder>().firstOrNull { it.name == "CDG_LYRICS" }
        assertNotNull(tplCdg)

        // 2. Lyrics rendering at 11s (00:11 screenshot check) has visible foreground pixels (not blank screen)
        val lyricsScript = """
            [ti:Neon Anthem]
            [ar:DiscForge Band]
            [00:02.00] Intro melody playing
            [00:08.50] Singing at eleven seconds
            [00:14.00] Chorus lights up
        """.trimIndent()
        val cdgStreamBytes = CdgLyricsEngine.generateCdgFileBytes(
            rawLyricsText = lyricsScript,
            trackTitle = "Neon Anthem",
            artist = "DiscForge Band",
            durationMs = 18_000L,
            palette = CdgPalettePreset.CYAN_NEON
        )
        val renderedAt11s = CdgLyricsEngine.renderCdgScreenAtTime(cdgStreamBytes, 11_000L)
        assertTrue(renderedAt11s.distinct().size >= 2)

        // 3. Red Book IEC 60908 P-W encoding: Q CRC-16, GF(64) parity & 8-pack interleave roundtrip
        val encodedSub = CdSubchannelEngine.buildTrackSubchannelBlocks(
            cdgFileBytes = cdgStreamBytes,
            totalSectors = 150L,
            trackNumber = 1,
            controlBits = 0x00,
            index00PauseFrames = 0L,
            discStartLba = 0L
        )
        assertEquals(150 * 96, encodedSub.size)
        // Extract Q channel bits from sector 75 (abs LBA 75 + 150 = 225 = 00:03:00) and check inverted CRC-16
        val qSec75 = ByteArray(12)
        for (k in 0 until 96) {
            val bit = (encodedSub[75 * 96 + k].toInt() ushr 6) and 1
            if (bit == 1) {
                qSec75[k ushr 3] = (qSec75[k ushr 3].toInt() or (1 shl (7 - (k and 7)))).toByte()
            }
        }
        val expectedCrc = CdSubchannelEngine.computeQChannelCrc16(qSec75, 0, 10)
        val actualCrc = ((qSec75[10].toInt() and 0xFF) shl 8) or (qSec75[11].toInt() and 0xFF)
        assertEquals(expectedCrc, actualCrc)
        assertEquals(0x01, qSec75[1].toInt() and 0xFF) // Track 01 BCD
        assertEquals(0x03, qSec75[8].toInt() and 0xFF) // A-TIME seconds = 03

        // De-interleave first 20 packs and verify byte-exact low 6-bit match on first 2-byte command header
        val deinterleaved = CdSubchannelEngine.deinterleaveRwPacks(encodedSub)
        assertEquals(cdgStreamBytes[0].toInt() and 0x3F, deinterleaved[0].toInt() and 0x3F)
        assertEquals(cdgStreamBytes[1].toInt() and 0x3F, deinterleaved[1].toInt() and 0x3F)

        // 4. Write full Enhanced Audio CD BIN/CUE with 2s WAV audio (150 sectors) + CDG_LYRICS Session 2 (avoiding duplicates)
        val pcmSamples = 44_100 * 2 * 2 // 2 seconds stereo 16-bit
        val pcmData = ByteArray(pcmSamples) { (it and 0x7F).toByte() }
        val wavBytes = AudioConverterProEngine.buildWavHeader44(pcmSamples.toLong(), 44_100, 2, 16) + pcmData
        val audioFile = DiscFile(
            id = "t1_neon",
            name = "01_Neon_Anthem.wav",
            extension = "WAV",
            parentId = "root",
            source = FileContentSource.InMemoryBytes(wavBytes)
        )
        val extrasFolder = DiscFolder(
            id = "extras_data",
            name = "EXTRAS_DATA",
            parentId = "root",
            children = listOf(
                DiscFolder(
                    id = "cdg_lyrics",
                    name = "CDG_LYRICS",
                    parentId = "extras_data",
                    children = listOf(
                        DiscFile(
                            id = "auto_lrc_t1_neon",
                            name = "01_Neon_Anthem.lrc",
                            extension = "LRC",
                            parentId = "cdg_lyrics",
                            source = FileContentSource.InMemoryBytes(lyricsScript.toByteArray())
                        )
                    )
                )
            )
        )
        val discRoot = DiscFolder(id = "root", name = "ROOT", parentId = null, children = listOf(audioFile, extrasFolder))
        val trackMeta = mapOf(
            "t1_neon" to AudioTrackMetadata(
                title = "Neon Anthem",
                performer = "DiscForge Band",
                cdgLyricsText = lyricsScript,
                cdgEnabled = true,
                cdgPalette = CdgPalettePreset.CYAN_NEON
            )
        )

        val binFile = File(tempFolder.root, "neon_cdg_extra.bin")
        val cueOut = ByteArrayOutputStream()
        var plannedTracks: List<DiscTrackDescriptor> = emptyList()
        val writer = DiscImageWriterEngine(ContentStreamResolver(null))
        FileOutputStream(binFile).use { bos ->
            writer.writeImage(
                root = discRoot,
                fsConfig = FileSystemConfig(outputFormat = OutputImageFormat.BIN_CUE, sectorMode = SectorMode.AUDIO_2352),
                capacityConfig = DiscCapacityConfig(sectorMode = SectorMode.AUDIO_2352),
                metadata = DiscMetadata(volumeLabel = "NEON_CDG"),
                bootConfig = BootConfig(),
                outputStream = bos,
                cueOutputStream = cueOut,
                binFilenameForCue = binFile.name,
                audioCdMetadata = AudioCdDiscMetadata(albumTitle = "Neon Live", isEnhancedCdExtra = true),
                trackMetadataMap = trackMeta,
                authoringMode = DiscAuthoringMode.AUDIO_CD_ENHANCED,
                onTracksPlanned = { plannedTracks = it }
            ).toList()
        }

        val cueStr = cueOut.toString(Charsets.UTF_8.name())
        assertTrue(cueStr.contains("TRACK 01 CDG"))
        assertTrue(cueStr.contains("REM CDG_SUBCHANNEL RW_RAW"))
        assertTrue(cueStr.contains("TRACK 02 MODE1/2352"))
        assertEquals(2, plannedTracks.size)
        assertTrue(plannedTracks[0].hasSubchannel)
        assertEquals(2448, plannedTracks[0].sectorSize)

        // 5. Inspect BIN+CUE via IsoImageReader, verify single non-duplicated CDG_LYRICS folder & extractable .cdg/.lrc/.txt
        val isoReader = IsoImageReader()
        val inspected = isoReader.openLocalFile(binFile).use { binSrc ->
            isoReader.inspectCueSheetWithBin(
                cueFilename = "neon_cdg_extra.cue",
                cueText = cueStr,
                binSource = binSrc,
                binFilename = binFile.name,
                binUriString = binFile.toURI().toString()
            )
        }
        assertTrue(inspected.isAudioCd)
        assertEquals(1, inspected.audioTracks.size)
        assertTrue(inspected.audioTracks[0].hasCdgSubchannel)
        assertEquals(2448, inspected.audioTracks[0].sectorByteSize)
        val cdgFoldersInIso = inspected.entries.filter { it.isDirectory && it.name.equals("CDG_LYRICS", ignoreCase = true) }
        assertEquals(1, cdgFoldersInIso.size)
        assertTrue(inspected.entries.any { it.name == "01_Neon_Anthem.cdg" })
        assertTrue(inspected.entries.any { it.name == "01_Neon_Anthem.lrc" })
        assertTrue(inspected.entries.any { it.name == "01_Neon_Anthem.txt" })

        // Extract 01_Neon_Anthem.cdg using sliced Session 2 source and verify valid CDG packet length
        isoReader.openLocalFile(binFile).use { binSrc ->
            val attachedMap = mapOf(
                binFile.name.lowercase() to IsoImageReader.AttachedBinSource(binFile.name, binFile.toURI().toString(), binSrc),
                "file_idx:0" to IsoImageReader.AttachedBinSource(binFile.name, binFile.toURI().toString(), binSrc)
            )
            val sliced = isoReader.buildCueDataTrackSectorSource(cueStr, attachedMap, attachedMap["file_idx:0"])
            assertNotNull(sliced)
            val cdgEntry = inspected.entries.first { it.name == "01_Neon_Anthem.cdg" }
            val extractedCdg = ByteArrayOutputStream()
            isoReader.extractEntryToStream(sliced!!, cdgEntry, extractedCdg)
            assertEquals(cdgEntry.sizeBytes.toInt(), extractedCdg.size())
            assertEquals(0, extractedCdg.size() % 24)

            // Rip Track 01 (2448-byte CDG) to clean WAV PCM without 96-byte subcode noise
            val rippedWav = ByteArrayOutputStream()
            AudioRipperEncoder.ripTrackToStream(
                sectorSource = binSrc,
                track = inspected.audioTracks[0],
                format = AudioRipFormat.WAV,
                albumTitle = "Neon Live",
                output = rippedWav
            )
            val wavOutBytes = rippedWav.toByteArray()
            assertEquals(44 + pcmData.size, wavOutBytes.size)
            assertArrayEquals(pcmData, wavOutBytes.copyOfRange(44, wavOutBytes.size))
        }

        // 6. Cdrdao TOC & MAME CHD encode RW_RAW subchannels and mixed-stride byte offsets properly
        val tocStr = OpticalContainerCodec.buildCdrdaoTocDescriptor(
            binFilename = binFile.name,
            tracks = plannedTracks,
            defaultIsMode2 = false,
            discMeta = AudioCdDiscMetadata(albumTitle = "Neon Live", isEnhancedCdExtra = true),
            trackTitles = listOf("01_Neon_Anthem.wav"),
            trackMetaList = listOf(trackMeta.getValue("t1_neon"))
        )
        assertTrue(tocStr.contains("TRACK AUDIO RW_RAW"))
        val expectedDataOffset = plannedTracks[0].frameCount * 2448L + 150L * 2352L
        assertTrue(tocStr.contains("DATAFILE \"${binFile.name}\" #$expectedDataOffset"))

        val chdOut = File(tempFolder.root, "neon_cdg.chd")
        val totalFrames = plannedTracks.last().let { it.startLba + it.frameCount }
        isoReader.openLocalFile(binFile).use { binSrc ->
            FileOutputStream(chdOut).use { fos ->
                ChdCodecEngine.writeChd(
                    source = binSrc,
                    inputLogicalSectorSize = 2352,
                    inputUserDataOffset = 0,
                    inputIsMode2 = false,
                    totalSectors = totalFrames,
                    tracks = plannedTracks,
                    options = DiscConversionOptions(chdOutputMode = ChdOutputMode.V4_ZLIB),
                    primaryOut = fos,
                    cacheDir = tempFolder.root
                )
            }
        }
        val chdInfo = isoReader.openLocalFile(chdOut).use { ChdCodecEngine.inspectChd(it) }
        assertNotNull(chdInfo)
        assertEquals(2, chdInfo!!.tracks.size)
        assertTrue(chdInfo.tracks[0].hasSubchannel)
        assertFalse(chdInfo.tracks[1].hasSubchannel)
    }

    @Test
    fun `help guide repository provides 64 unique tutorial topics across 8 categories and filters cleanly`() {
        val topics = HelpGuideRepository.allTopics
        assertEquals(64, topics.size)
        assertEquals((1..64).toList(), topics.map { it.number })
        assertEquals(64, topics.map { it.id }.toSet().size)

        HelpCategory.entries.forEach { cat ->
            val catTopics = HelpGuideRepository.topicsForCategory(cat)
            assertEquals(8, catTopics.size)
        }

        topics.forEach { topic ->
            assertTrue(topic.title.isNotBlank())
            assertTrue(topic.summary.isNotBlank())
            assertTrue(topic.steps.size >= 3)
            assertTrue(topic.proTip.isNotBlank())
        }

        assertTrue(HelpGuideRepository.searchTopics("CD+G").isNotEmpty())
        assertTrue(HelpGuideRepository.searchTopics("El Torito").isNotEmpty())
        assertTrue(HelpGuideRepository.searchTopics("SHA-256").isNotEmpty())
        assertTrue(HelpGuideRepository.searchTopics("nonexistent_xyz_keyword").isEmpty())
    }

    @Test
    fun `help guide is localized across all 26 languages, 8 categories, and all 64 topics with localized search`() {
        val canonicalTopicIds = HelpGuideRepository.allTopics.map { it.id }.toSet()
        val englishStrings = AppLocalization.stringsFor(AppLanguage.ENGLISH)
        val languages = AppLanguage.entries.filter { it != AppLanguage.SYSTEM }
        assertEquals(26, languages.size)

        languages.forEach { lang ->
            val strings = AppLocalization.stringsFor(lang)
            val hg = strings.helpGuide

            assertTrue("titleHelpGuide blank for $lang", strings.titleHelpGuide.isNotBlank())
            assertEquals("titleHelpGuide mismatch for $lang", hg.titleHelpGuide, strings.titleHelpGuide)
            assertTrue(hg.aboutHelpSectionTitle.isNotBlank())
            assertTrue(hg.aboutHelpCardTitleFormat.contains("%d"))
            assertTrue(hg.aboutHelpCardDesc.isNotBlank())
            assertTrue(hg.aboutHelpOpenButtonFormat.contains("%d"))
            assertTrue(hg.aboutHelpBrowseByChapter.isNotBlank())
            assertTrue(hg.aboutHelpTopicsRangeFormat.contains("%s"))
            assertTrue(hg.heroTitle.isNotBlank())
            assertTrue(hg.searchPlaceholderFormat.isNotBlank())
            assertTrue(hg.clearSearchDesc.isNotBlank())
            assertTrue(hg.allCountFormat.contains("%d"))
            assertTrue(hg.allTopicsTitle.isNotBlank())
            assertTrue(hg.shownCountFormat.contains("%d"))
            assertTrue(hg.emptyTitle.isNotBlank())
            assertTrue(hg.emptyDesc.isNotBlank())
            assertTrue(hg.resetFilter.isNotBlank())
            assertTrue(hg.readerBackToIndexFormat.contains("%d"))
            assertTrue(hg.readerStepByStepTitle.isNotBlank())
            assertTrue(hg.readerTechnicalTipTitle.isNotBlank())
            assertTrue(hg.readerOpenToolFormat.contains("%s"))
            assertTrue(hg.readerPrev.isNotBlank())
            assertTrue(hg.readerNext.isNotBlank())

            HelpCategory.entries.forEach { cat ->
                assertTrue("Category title blank for $lang $cat", hg.categoryTitle(cat).isNotBlank())
                assertTrue("Category shortTitle blank for $lang $cat", hg.categoryShortTitle(cat).isNotBlank())
            }

            val resolvedTopics = HelpGuideRepository.searchTopics("", null, hg)
            assertEquals("Topic count mismatch for $lang", 64, resolvedTopics.size)

            if (lang != AppLanguage.ENGLISH) {
                assertEquals("Topic keys mismatch for $lang", canonicalTopicIds, hg.topics.keys)
                assertEquals("Category keys mismatch for $lang", HelpCategory.entries.toSet(), hg.categories.keys)
                assertNotEquals("Expected non-English hero title for $lang", englishStrings.helpGuide.heroTitle, hg.heroTitle)
            }

            // Verify format strings execute cleanly without IllegalFormatException
            assertTrue(String.format(Locale.getDefault(), hg.aboutHelpCardTitleFormat, 64).isNotBlank())
            assertTrue(String.format(Locale.getDefault(), hg.aboutHelpOpenButtonFormat, 64).isNotBlank())
            assertTrue(String.format(Locale.getDefault(), hg.aboutHelpTopicsRangeFormat, "01–08").isNotBlank())
            assertTrue(String.format(Locale.getDefault(), hg.heroSubtitleFormat, 64, 8).isNotBlank())
            assertTrue(String.format(Locale.getDefault(), hg.searchPlaceholderFormat, 64).isNotBlank())
            assertTrue(String.format(Locale.getDefault(), hg.allCountFormat, 64).isNotBlank())
            assertTrue(String.format(Locale.getDefault(), hg.shownCountFormat, 8).isNotBlank())
            assertTrue(String.format(Locale.getDefault(), hg.readerBackToIndexFormat, 64).isNotBlank())
            assertTrue(String.format(Locale.getDefault(), hg.readerTopicCounterFormat, "01", 64).isNotBlank())
            assertTrue(String.format(Locale.getDefault(), hg.readerOpenToolFormat, strings.titleAuthor).isNotBlank())

            resolvedTopics.forEach { topic ->
                assertTrue("Topic ${topic.id} title blank in $lang", topic.title.isNotBlank())
                assertTrue("Topic ${topic.id} summary blank in $lang", topic.summary.isNotBlank())
                assertTrue("Topic ${topic.id} steps < 3 in $lang", topic.steps.size >= 3)
                assertTrue("Topic ${topic.id} has blank step in $lang", topic.steps.all { it.isNotBlank() })
                assertTrue("Topic ${topic.id} proTip blank in $lang", topic.proTip.isNotBlank())
                if (lang != AppLanguage.ENGLISH) {
                    val enTopic = HelpGuideRepository.findTopicById(topic.id, englishStrings.helpGuide)!!
                    assertNotEquals("Topic ${topic.id} summary fell back to English in $lang", enTopic.summary, topic.summary)
                    assertNotEquals("Topic ${topic.id} proTip fell back to English in $lang", enTopic.proTip, topic.proTip)
                }
            }
        }

        // Verify localized search works across scripts
        assertTrue(HelpGuideRepository.searchTopics("Kéo", localized = AppLocalization.stringsFor(AppLanguage.VIETNAMESE).helpGuide).isNotEmpty())
        assertTrue(HelpGuideRepository.searchTopics("ฟลอปปี", localized = AppLocalization.stringsFor(AppLanguage.THAI).helpGuide).isNotEmpty())
        assertTrue(HelpGuideRepository.searchTopics("カラオケ", localized = AppLocalization.stringsFor(AppLanguage.JAPANESE).helpGuide).isNotEmpty())
        assertTrue(HelpGuideRepository.searchTopics("إقلاع", localized = AppLocalization.stringsFor(AppLanguage.ARABIC).helpGuide).isNotEmpty())
        assertTrue(HelpGuideRepository.searchTopics("Pamagat", localized = AppLocalization.stringsFor(AppLanguage.FILIPINO).helpGuide).isNotEmpty())
        assertTrue(HelpGuideRepository.searchTopics("Démarrage", localized = AppLocalization.stringsFor(AppLanguage.FRENCH).helpGuide).isNotEmpty())
    }

    @Test
    fun `ffmpeg native engine builds compliant transcode args, filters, opus rates, and safe headless status`() {
        val status = FfmpegNativeEngine.inspectNativeEnvironment(null)
        assertFalse(status.isAvailable)
        assertEquals(FfmpegBackendType.UNAVAILABLE, status.backendType)

        assertEquals(48_000, AudioConverterProEngine.resolveEffectiveSampleRate(44_100, AudioProOutputFormat.OPUS))
        assertEquals(16_000, AudioConverterProEngine.resolveEffectiveSampleRate(16_000, AudioProOutputFormat.OPUS))
        assertEquals(128, AudioConverterProEngine.resolveEffectiveBitrateKbps(128, AudioProOutputFormat.OPUS, 48_000))
        assertTrue(AudioProOutputFormat.OPUS.supportsBitrate)

        val mp3Args = FfmpegNativeEngine.buildTranscodeArguments(
            inputPath = "/tmp/input track.flac",
            outputPath = "/tmp/out.mp3",
            options = AudioProConversionOptions(
                outputFormat = AudioProOutputFormat.MP3,
                targetSampleRate = 44_100,
                stereoChannels = true,
                bitrateKbps = 320,
                removeDcOffset = true,
                fadeInMs = 1000,
                fadeOutMs = 1500,
                trimStartMs = 2000L,
                trimEndMs = 12_000L,
                customFfmpegFilter = "bass=g=4"
            ),
            effectiveSampleRate = 44_100,
            effectiveChannels = 2,
            effectiveBitrateKbps = 320,
            totalGainDb = 2.5f,
            effectiveDurationMs = 10_000L,
            tagTitle = "Studio Track",
            tagArtist = "DiscForge Band",
            tagAlbum = "Master Disc"
        )
        assertTrue(mp3Args.contains("libmp3lame"))
        assertTrue(mp3Args.contains("320k"))
        assertTrue(mp3Args.contains("-ss"))
        assertTrue(mp3Args.contains("-t"))
        assertTrue(mp3Args.contains("title=Studio Track"))
        val afIdx = mp3Args.indexOf("-af")
        assertTrue(afIdx >= 0)
        val afValue = mp3Args[afIdx + 1]
        assertTrue(afValue.contains("highpass=f=5"))
        assertTrue(afValue.contains("volume=2.50dB"))
        assertTrue(afValue.contains("afade=t=in"))
        assertTrue(afValue.contains("afade=t=out"))
        assertTrue(afValue.contains("bass=g=4"))

        val opusArgs = FfmpegNativeEngine.buildTranscodeArguments(
            inputPath = "/tmp/in.wav",
            outputPath = "/tmp/out.opus",
            options = AudioProConversionOptions(outputFormat = AudioProOutputFormat.OPUS, bitrateKbps = 128),
            effectiveSampleRate = 48_000,
            effectiveChannels = 2,
            effectiveBitrateKbps = 128,
            totalGainDb = 0f,
            effectiveDurationMs = 5_000L,
            tagTitle = "Opus Track",
            tagArtist = "",
            tagAlbum = ""
        )
        assertTrue(opusArgs.contains("libopus"))
        assertTrue(opusArgs.contains("48000"))

        assertEquals("", FfmpegNativeEngine.sanitizeCustomAudioFilter("-i /etc/passwd"))
        assertEquals("bass=g=3,treble=g=2", FfmpegNativeEngine.sanitizeCustomAudioFilter("-af bass=g=3,treble=g=2"))
        assertEquals(203_450L, FfmpegNativeEngine.parseDurationMsFromOutput("  Duration: 00:03:23.45, start: 0.000000"))
    }

    @Test
    fun `discforge v2 beta engine compares iso images, splits and rejoins volumes bit-exact, and exports archival manifests`() = runBlocking {
        val writer = DiscImageWriterEngine(ContentStreamResolver(null))
        val reader = IsoImageReader()

        val sharedPayload = "DISCFORGE_V2_SHARED_PAYLOAD_DATA_1234567890".repeat(80).toByteArray()
        val modifiedPayloadA = "VERSION_A_CONTENT_ALPHA".repeat(60).toByteArray()
        val modifiedPayloadB = "VERSION_B_CONTENT_OMEGA".repeat(60).toByteArray() // exact same byte length as A!
        val removedPayload = "ONLY_IN_IMAGE_A".repeat(30).toByteArray()
        val addedPayload = "ONLY_IN_IMAGE_B_EXTRA".repeat(40).toByteArray()

        val rootA = DiscFolder(
            id = "rootA",
            name = "ROOT",
            parentId = null,
            children = listOf(
                DiscFile(
                    id = "f1",
                    name = "shared.txt",
                    parentId = "rootA",
                    source = FileContentSource.InMemoryBytes(sharedPayload)
                ),
                DiscFile(
                    id = "f2",
                    name = "config.dat",
                    parentId = "rootA",
                    source = FileContentSource.InMemoryBytes(modifiedPayloadA)
                ),
                DiscFile(
                    id = "f3",
                    name = "legacy.bin",
                    parentId = "rootA",
                    source = FileContentSource.InMemoryBytes(removedPayload)
                )
            )
        )
        val rootB = DiscFolder(
            id = "rootB",
            name = "ROOT",
            parentId = null,
            children = listOf(
                DiscFile(
                    id = "f1b",
                    name = "shared.txt",
                    parentId = "rootB",
                    source = FileContentSource.InMemoryBytes(sharedPayload)
                ),
                DiscFile(
                    id = "f2b",
                    name = "config.dat",
                    parentId = "rootB",
                    source = FileContentSource.InMemoryBytes(modifiedPayloadB)
                ),
                DiscFile(
                    id = "f4b",
                    name = "patch_v2.bin",
                    parentId = "rootB",
                    source = FileContentSource.InMemoryBytes(addedPayload)
                )
            )
        )

        val isoA = File(tempFolder.root, "disc_v1.iso")
        val isoB = File(tempFolder.root, "disc_v2.iso")
        FileOutputStream(isoA).use { os ->
            writer.writeImage(
                root = rootA,
                fsConfig = FileSystemConfig(preset = FileSystemPreset.ISO_9660_JOLIET),
                capacityConfig = DiscCapacityConfig(),
                metadata = DiscMetadata(volumeLabel = "DISC_A"),
                bootConfig = BootConfig(),
                outputStream = os
            ).toList()
        }
        FileOutputStream(isoB).use { os ->
            writer.writeImage(
                root = rootB,
                fsConfig = FileSystemConfig(preset = FileSystemPreset.ISO_9660_JOLIET),
                capacityConfig = DiscCapacityConfig(),
                metadata = DiscMetadata(volumeLabel = "DISC_B"),
                bootConfig = BootConfig(),
                outputStream = os
            ).toList()
        }

        // 1. ISO / Disc Image Compare (Deep CRC-32 Hash Verification)
        val diffReport = reader.openLocalFile(isoA).use { srcA ->
            reader.openLocalFile(isoB).use { srcB ->
                DiscForgeV2BetaEngine.compareDiscImages(
                    reader = reader,
                    sourceA = srcA,
                    nameA = isoA.name,
                    sourceB = srcB,
                    nameB = isoB.name,
                    deepHashVerify = true
                )
            }
        }
        assertFalse(diffReport.isStructurallyIdentical)
        assertEquals(1, diffReport.identicalCount)
        assertEquals(1, diffReport.modifiedCount) // caught same-size content difference via CRC-32
        assertEquals(1, diffReport.addedCount)
        assertEquals(1, diffReport.removedCount)
        val diffText = DiscForgeV2BetaEngine.formatDiffReportText(diffReport)
        assertTrue(diffText.contains("DiscForge v2 (Beta)"))
        assertTrue(diffText.contains("[~]"))
        assertTrue(diffText.contains("[+]"))
        assertTrue(diffText.contains("[-]"))

        // 2. Multi-Volume Splitter & Natural-Order Rejoiner
        val partBuffers = linkedMapOf<String, ByteArrayOutputStream>()
        var sfvContent: String? = null
        val splitReport = isoB.inputStream().use { ins ->
            DiscForgeV2BetaEngine.splitStreamToVolumes(
                inputStream = ins,
                totalBytes = isoB.length(),
                sourceFilename = isoB.name,
                chunkSizeBytes = 16_384L,
                openPartStream = { partName ->
                    val baos = ByteArrayOutputStream()
                    partBuffers[partName] = baos
                    baos
                },
                writeSfvManifest = { _, content -> sfvContent = content }
            )
        }
        assertTrue(splitReport.parts.size >= 3)
        assertEquals(isoB.length(), splitReport.totalBytes)
        assertNotNull(sfvContent)
        assertTrue(sfvContent!!.contains("disc_v2.iso.001"))

        val scrambledNames = partBuffers.keys.reversed()
        val sortedNames = DiscForgeV2BetaEngine.sortSplitPartsNaturally(scrambledNames) { it }
        assertEquals("disc_v2.iso.001", sortedNames.first())

        val rejoinedBytesOut = ByteArrayOutputStream()
        val rejoinReport = DiscForgeV2BetaEngine.rejoinSplitVolumes(
            orderedParts = sortedNames.map { name -> name to { partBuffers[name]!!.toByteArray().inputStream() } },
            outputStream = rejoinedBytesOut,
            outputFilename = "rejoined_disc_v2.iso",
            expectedTotalBytes = isoB.length()
        )
        assertEquals(splitReport.parts.size, rejoinReport.partCount)
        assertEquals(isoB.length(), rejoinReport.totalBytes)
        assertEquals(splitReport.sourceSha256, rejoinReport.sha256Hex)
        assertArrayEquals(isoB.readBytes(), rejoinedBytesOut.toByteArray())

        // 3. Archival Disc Manifest Generator (SFV, SHA-256, JSON, CSV)
        val manifestReport = reader.openLocalFile(isoB).use { srcB ->
            DiscForgeV2BetaEngine.generateDiscManifest(
                reader = reader,
                source = srcB,
                filename = isoB.name,
                computeSha256 = true
            )
        }
        assertEquals(3, manifestReport.fileCount)
        assertTrue(manifestReport.entries.all { it.crc32Hex.length == 8 && it.sha256Hex.length == 64 })

        val sfvOut = DiscForgeV2BetaEngine.formatManifest(manifestReport, DiscManifestFormat.SFV)
        val shaOut = DiscForgeV2BetaEngine.formatManifest(manifestReport, DiscManifestFormat.SHA256)
        val jsonOut = DiscForgeV2BetaEngine.formatManifest(manifestReport, DiscManifestFormat.JSON)
        val csvOut = DiscForgeV2BetaEngine.formatManifest(manifestReport, DiscManifestFormat.CSV)

        assertTrue(sfvOut.contains("shared.txt"))
        assertTrue(shaOut.contains("  shared.txt"))
        assertTrue(jsonOut.contains("\"generator\": \"DiscForge v2 (Beta)\""))
        assertTrue(csvOut.startsWith("path,type,size_bytes,extent_lba,crc32,sha256"))
    }

    @Test
    fun `discforge v2 beta advanced engine patches iso9660 plus joliet headers non-destructively and scans optical surface hashes`() = runBlocking {
        val (root, payloads) = buildSampleTree()
        val writer = DiscImageWriterEngine(ContentStreamResolver(null))
        val reader = IsoImageReader()

        val origIso = File(tempFolder.root, "orig_header.iso")
        FileOutputStream(origIso).use { os ->
            writer.writeImage(
                root = root,
                fsConfig = FileSystemConfig(preset = FileSystemPreset.ISO_9660_JOLIET),
                capacityConfig = DiscCapacityConfig(),
                metadata = DiscMetadata(
                    volumeLabel = "ORIG_LABEL",
                    publisherId = "OLD_PUB",
                    applicationId = "OLD_APP"
                ),
                bootConfig = BootConfig(),
                outputStream = os
            ).toList()
        }

        val initialFields = origIso.inputStream().use { ins ->
            DiscForgeV2BetaAdvancedEngine.readIsoHeaderFields(ins, origIso.name, origIso.length())
        }
        assertEquals(16L, initialFields.pvdSectorIndex)
        assertTrue(initialFields.hasJolietDescriptor)
        assertEquals("ORIG_LABEL", initialFields.volumeLabel)
        assertEquals("OLD_PUB", initialFields.publisherId)

        val patchedIso = File(tempFolder.root, "patched_header.iso")
        val updatedFields = initialFields.copy(
            volumeLabel = "V2_BETA_DISC",
            publisherId = "CSJArchive Studio",
            applicationId = "DiscForge v2 Beta"
        )
        val patchReport = origIso.inputStream().use { ins ->
            FileOutputStream(patchedIso).use { os ->
                DiscForgeV2BetaAdvancedEngine.patchIsoHeaderStream(
                    inputStream = ins,
                    totalBytes = origIso.length(),
                    outputStream = os,
                    outputFilename = patchedIso.name,
                    fields = updatedFields
                )
            }
        }
        assertEquals(origIso.length(), patchReport.totalBytes)
        assertEquals(16L, patchReport.patchedPvdSector)
        assertNotNull(patchReport.patchedJolietSector)
        assertEquals(64, patchReport.outputSha256Hex.length)

        val verifiedFields = patchedIso.inputStream().use { ins ->
            DiscForgeV2BetaAdvancedEngine.readIsoHeaderFields(ins, patchedIso.name, patchedIso.length())
        }
        assertEquals("V2_BETA_DISC", verifiedFields.volumeLabel)
        assertEquals("CSJArchive Studio", verifiedFields.publisherId)
        assertEquals("DiscForge v2 Beta", verifiedFields.applicationId)

        // Confirm filesystem integrity & file payloads remain 100% intact after header patch
        reader.openLocalFile(patchedIso).use { src ->
            val inspected = reader.inspectImage(src, patchedIso.name, "")
            assertTrue(inspected.integrity.isValid)
            assertEquals("V2_BETA_DISC", inspected.volumeLabel)
            val readmeEntry = inspected.entries.first { it.name.equals("README.TXT", ignoreCase = true) }
            val extracted = ByteArrayOutputStream()
            reader.extractEntryToStream(src, readmeEntry, extracted)
            assertArrayEquals(payloads["README.TXT"], extracted.toByteArray())
        }

        // Surface Integrity & Archival Hash Scanner (with 4 appended trailing zero sectors)
        val paddedIso = File(tempFolder.root, "padded_scan.iso")
        paddedIso.writeBytes(patchedIso.readBytes() + ByteArray(4 * 2048))
        val scanReport = paddedIso.inputStream().use { ins ->
            DiscForgeV2BetaAdvancedEngine.scanOpticalSurface(
                inputStream = ins,
                totalBytes = paddedIso.length(),
                filename = paddedIso.name
            )
        }
        assertEquals(2048, scanReport.detectedSectorSize)
        assertEquals(paddedIso.length(), scanReport.totalBytes)
        assertTrue(scanReport.dataSectors > 0L)
        assertTrue(scanReport.trailingZeroSectors >= 4L)
        assertEquals(64, scanReport.densityBuckets.size)
        assertEquals(8, scanReport.crc32Hex.length)
        assertEquals(32, scanReport.md5Hex.length)
        assertEquals(40, scanReport.sha1Hex.length)
        assertEquals(64, scanReport.sha256Hex.length)

        val scanText = DiscForgeV2BetaAdvancedEngine.formatSurfaceScanReportText(scanReport)
        assertTrue(scanText.contains(scanReport.crc32Hex))
        assertTrue(scanText.contains(scanReport.md5Hex))
        assertTrue(scanText.contains(scanReport.sha1Hex))
        assertTrue(scanText.contains(scanReport.sha256Hex))
    }

    @Test
    fun `multi-bin to single bin cue merger recalculates msf offsets repairs cue paths and inspects explorer files`() = runBlocking {
        // 1. Parse multi-BIN Redump-style CUE with 3 FILE blocks (MODE2/2352 + 2 AUDIO tracks with INDEX 00/01 & metadata)
        val multiCue = """
            REM GENRE Action
            CATALOG 0012345678901
            TITLE "Retro Anthology"
            PERFORMER "Arcade Studio"
            FILE "Retro Anthology (Track 1).bin" BINARY
              TRACK 01 MODE2/2352
                INDEX 01 00:00:00
            FILE "Retro Anthology (Track 2).bin" BINARY
              TRACK 02 AUDIO
                TITLE "Stage One"
                FLAGS DCP
                INDEX 00 00:00:00
                INDEX 01 00:00:02
            FILE "Retro Anthology (Track 3).bin" BINARY
              TRACK 03 AUDIO
                TITLE "Boss Theme"
                ISRC USABC2600003
                INDEX 01 00:00:00
        """.trimIndent()

        val parsed = BinCueMergeEngine.parseMultiBinCueForMerge(multiCue)
        assertTrue(parsed.isMultiBin)
        assertEquals(3, parsed.fileBlocks.size)
        assertEquals(3, parsed.totalTrackCount)
        assertEquals("0012345678901", parsed.catalog)
        assertEquals("Retro Anthology", parsed.discTitle)

        // Track 1: 10 sectors (23520 B), Track 2: 15 sectors (35280 B), Track 3: 5 sectors (11760 B)
        val bin1 = ByteArray(10 * 2352) { 0x11 }
        val bin2 = ByteArray(15 * 2352) { 0x22 }
        val bin3 = ByteArray(5 * 2352) { 0x33 }
        val rawBins = listOf(bin1, bin2, bin3)

        val inputs = parsed.fileBlocks.mapIndexed { idx, blk ->
            MergeBinInput(
                filename = blk.expectedFilename,
                sizeBytes = rawBins[idx].size.toLong(),
                tracks = blk.tracks,
                openStream = { rawBins[idx].inputStream() }
            )
        }

        val mergedOut = ByteArrayOutputStream()
        val report = BinCueMergeEngine.mergeBinsToSingleBinCue(
            orderedInputs = inputs,
            outputBinStream = mergedOut,
            outputBinFilename = "Retro Anthology (Merged).bin",
            outputCueFilename = "Retro Anthology (Merged).cue",
            cueHeader = parsed
        )

        val mergedBytes = mergedOut.toByteArray()
        assertEquals((10 + 15 + 5) * 2352, mergedBytes.size)
        assertArrayEquals(bin1 + bin2 + bin3, mergedBytes)
        assertEquals(3, report.sourceBinCount)
        assertEquals(3, report.trackCount)
        assertEquals(30L, report.totalSectors)
        assertEquals(8, report.crc32Hex.length)
        assertEquals(40, report.sha1Hex.length)

        // Verify single FILE directive and exact cumulative MSF timestamps:
        // Track 01 INDEX 01 -> 00:00:00 (LBA 0)
        // Track 02 INDEX 00 -> 00:00:10 (LBA 10), INDEX 01 -> 00:00:12 (LBA 12)
        // Track 03 INDEX 01 -> 00:00:25 (LBA 25)
        val cueLines = report.generatedCueText.lines()
        assertEquals(1, cueLines.count { it.trim().startsWith("FILE ") })
        assertTrue(report.generatedCueText.contains("FILE \"Retro Anthology (Merged).bin\" BINARY"))
        assertTrue(report.generatedCueText.contains("INDEX 01 00:00:00"))
        assertTrue(report.generatedCueText.contains("INDEX 00 00:00:10"))
        assertTrue(report.generatedCueText.contains("INDEX 01 00:00:12"))
        assertTrue(report.generatedCueText.contains("INDEX 01 00:00:25"))
        assertTrue(report.generatedCueText.contains("FLAGS DCP"))
        assertTrue(report.generatedCueText.contains("ISRC USABC2600003"))
        assertTrue(AudioCdEngine.validateCueSheet(report.generatedCueText).isEmpty())

        // 2. Mode auto-detection & CUE path repair
        val mode2Header = ByteArray(2352).apply {
            this[0] = 0x00
            for (i in 1..10) this[i] = 0xFF.toByte()
            this[11] = 0x00
            this[15] = 0x02 // MODE2
        }
        assertEquals("MODE2/2352", BinCueMergeEngine.detectTrackModeFromHeader(mode2Header, 23520L, true))
        val generatedCue = BinCueMergeEngine.generateCueForBinaryFile("game.bin", "MODE2/2352")
        assertTrue(generatedCue.contains("FILE \"game.bin\" BINARY"))
        assertTrue(generatedCue.contains("TRACK 01 MODE2/2352"))

        val brokenCue = """
            FILE "C:\Retro\PSX\My Game (Track 1).bin" BINARY
              TRACK 01 MODE2/2352
                INDEX 01 00:00:00
        """.trimIndent()
        val (repairedCue, fixedCount) = BinCueMergeEngine.repairCueSheetPaths(brokenCue, "MyGame.bin")
        assertEquals(1, fixedCount)
        assertTrue(repairedCue.contains("FILE \"MyGame.bin\" BINARY"))

        // 3. Disc Explorer Quick File Inspector (text preview, hex dump, CRC-32/MD5/SHA-256)
        val (root, payloads) = buildSampleTree()
        val isoFile = File(tempFolder.root, "explorer_preview_test.iso")
        val writer = DiscImageWriterEngine(ContentStreamResolver(null))
        FileOutputStream(isoFile).use { os ->
            writer.writeImage(
                root = root,
                fsConfig = FileSystemConfig(preset = FileSystemPreset.ISO_9660_JOLIET),
                capacityConfig = DiscCapacityConfig(),
                metadata = DiscMetadata(volumeLabel = "PREVIEW_TEST"),
                bootConfig = BootConfig(),
                outputStream = os
            ).toList()
        }
        val reader = IsoImageReader()
        reader.openLocalFile(isoFile).use { src ->
            val inspected = reader.inspectImage(src, isoFile.name, "")
            val readmeEntry = inspected.entries.first { it.name.equals("README.TXT", ignoreCase = true) }
            val preview = BinCueMergeEngine.inspectEntryPreview(reader, src, readmeEntry, computeHashes = true)
            assertTrue(preview.isLikelyText)
            assertEquals(String(payloads["README.TXT"]!!, Charsets.UTF_8).replace("\r\n", "\n"), preview.textPreview)
            assertTrue(preview.hexDumpPreview.startsWith("000000"))
            assertEquals(8, preview.crc32Hex?.length)
            assertEquals(32, preview.md5Hex?.length)
            assertEquals(64, preview.sha256Hex?.length)
        }
    }
}





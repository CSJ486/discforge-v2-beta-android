package com.example.engine

import com.example.engine.BinaryPrimitives.SECTOR_SIZE
import com.example.engine.BinaryPrimitives.intToBcd
import com.example.engine.BinaryPrimitives.putU32LE
import com.example.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.yield
import java.io.BufferedOutputStream
import java.io.OutputStream
import kotlin.coroutines.cancellation.CancellationException

class DiscImageWriterEngine(private val streamResolver: ContentStreamResolver) {

    fun writeImage(
        root: DiscFolder,
        fsConfig: FileSystemConfig,
        capacityConfig: DiscCapacityConfig,
        metadata: DiscMetadata,
        bootConfig: BootConfig,
        outputStream: OutputStream,
        cueOutputStream: OutputStream? = null,
        binFilenameForCue: String = "disc_image.bin",
        customCueSheetText: String? = null,
        audioCdMetadata: AudioCdDiscMetadata = AudioCdDiscMetadata(),
        trackMetadataMap: Map<String, AudioTrackMetadata> = emptyMap(),
        authoringMode: DiscAuthoringMode = DiscAuthoringMode.STANDARD_DATA,
        forceRaw2352: Boolean = false,
        onTracksPlanned: ((List<DiscTrackDescriptor>) -> Unit)? = null
    ): Flow<ImageCreationProgress> = flow {
        val isBinCue = fsConfig.outputFormat.isRaw2352 || forceRaw2352
        val bufferedOut = BufferedOutputStream(outputStream, 262_144)
        if (isBinCue && capacityConfig.sectorMode == SectorMode.AUDIO_2352) {
            val tracks = AudioCdEngine.collectOrderedAudioTracks(root)
            if (tracks.isEmpty()) {
                throw IllegalStateException("Audio CD requires at least one audio track (.wav, .mp3, .aiff, .m4a, .wma, .flac, .ogg).")
            }
            val writeInlineSubchannel = fsConfig.outputFormat in setOf(
                OutputImageFormat.BIN_CUE,
                OutputImageFormat.TOC_BIN,
                OutputImageFormat.CHD
            )
            val extraDataRoot = if (authoringMode == DiscAuthoringMode.AUDIO_CD_ENHANCED && audioCdMetadata.isEnhancedCdExtra) {
                AudioCdEngine.collectEnhancedExtraDataRoot(root)
            } else null

            val estimatedSectorsPerTrack = tracks.map { AudioCdEngine.estimateAudioCdTrackSectors(it) }
            val estAudioSectors = estimatedSectorsPerTrack.sum().coerceAtLeast(150L)
            val estTotalSectors = (estAudioSectors + if (extraDataRoot != null) 450L else 0L).coerceAtLeast(150L)
            val estTotalBytes = tracks.indices.sumOf { idx ->
                val trk = tracks[idx]
                val sec = estimatedSectorsPerTrack[idx]
                val tMeta = trackMetadataMap[trk.id]
                val hasCdg = writeInlineSubchannel && tMeta != null && tMeta.cdgEnabled && tMeta.cdgLyricsText.isNotBlank()
                sec * (if (hasCdg) 2448L else 2352L)
            } + if (extraDataRoot != null) 450L * 2352L else 0L

            var totalSectorsWritten = 0L
            var totalBytesWritten = 0L
            val actualTrackSectors = mutableListOf<Long>()
            val generatedCdgByTrackId = linkedMapOf<String, ByteArray>()

            emit(
                ImageCreationProgress(
                    currentOperation = "Converting ${tracks.size} audio track(s) to 16-bit 44.1 kHz PCM...",
                    bytesWritten = 0L,
                    totalBytes = estTotalBytes,
                    currentFilename = tracks.first().name,
                    sectorsWritten = 0L,
                    totalSectors = estTotalSectors
                )
            )

            try {
                for ((idx, track) in tracks.withIndex()) {
                    currentCoroutineContext().ensureActive()
                    yield()
                    val trackNum = idx + 1
                    val tMeta = trackMetadataMap[track.id]
                    val hasCdg = tMeta != null && tMeta.cdgEnabled && tMeta.cdgLyricsText.isNotBlank()
                    val writeSubForTrack = hasCdg && writeInlineSubchannel

                    val opLabel = if (writeSubForTrack) {
                        "Encoding Track %02d/%02d (%s) + CD+G RW_RAW...".format(trackNum, tracks.size, track.name)
                    } else {
                        "Converting Track %02d/%02d (%s) to 16-bit WAV PCM...".format(trackNum, tracks.size, track.name)
                    }
                    emit(
                        ImageCreationProgress(
                            currentOperation = opLabel,
                            bytesWritten = totalBytesWritten,
                            totalBytes = maxOf(estTotalBytes, totalBytesWritten + 2448L),
                            currentFilename = track.name,
                            sectorsWritten = totalSectorsWritten,
                            totalSectors = maxOf(estTotalSectors, totalSectorsWritten + 1L)
                        )
                    )

                    val sectorsForTrack: Long
                    if (writeSubForTrack) {
                        var qControl = 0
                        if (CueSubcodeFlag.PRE in tMeta!!.flags) qControl = qControl or 0x01
                        if (CueSubcodeFlag.DCP in tMeta.flags && !fsConfig.copyProtectionEnabled) qControl = qControl or 0x02
                        if (CueSubcodeFlag.FOUR_CH in tMeta.flags) qControl = qControl or 0x08

                        val (secCount, cdgBytes) = AudioCdEngine.writeTrackAsCdDaWithSubchannelSectors(
                            streamResolver = streamResolver,
                            source = track.source,
                            filename = track.name,
                            trackNumber = trackNum,
                            trackStartLba = totalSectorsWritten,
                            index00PauseFrames = tMeta.index00PauseFrames.coerceAtLeast(0L),
                            rawLyricsText = tMeta.cdgLyricsText,
                            trackTitle = tMeta.title.ifBlank { track.name.substringBeforeLast('.') },
                            artist = tMeta.performer.ifBlank { audioCdMetadata.albumPerformer },
                            palette = tMeta.cdgPalette,
                            controlBits = qControl,
                            output = bufferedOut
                        )
                        sectorsForTrack = secCount
                        generatedCdgByTrackId[track.id] = cdgBytes
                        totalSectorsWritten += sectorsForTrack
                        totalBytesWritten += sectorsForTrack * 2448L
                    } else {
                        sectorsForTrack = AudioCdEngine.writeTrackAsCdDaSectors(
                            streamResolver = streamResolver,
                            source = track.source,
                            filename = track.name,
                            output = bufferedOut
                        )
                        totalSectorsWritten += sectorsForTrack
                        totalBytesWritten += sectorsForTrack * 2352L
                    }
                    actualTrackSectors.add(sectorsForTrack)
                    emit(
                        ImageCreationProgress(
                            currentOperation = if (writeSubForTrack) {
                                "Encoded Track %02d (%d sectors • 2448 B CD+G RW_RAW)".format(trackNum, sectorsForTrack)
                            } else {
                                "Encoded Track %02d (%d sectors • 16-bit PCM)".format(trackNum, sectorsForTrack)
                            },
                            bytesWritten = totalBytesWritten,
                            totalBytes = maxOf(estTotalBytes, totalBytesWritten),
                            currentFilename = track.name,
                            sectorsWritten = totalSectorsWritten,
                            totalSectors = maxOf(estTotalSectors, totalSectorsWritten)
                        )
                    )
                }

                var extraDataSectorsWritten = 0L
                val extraDataStartSector = totalSectorsWritten
                val cdgFolderChildren: List<DiscFile> = tracks.mapIndexedNotNull { idx, trk ->
                    val tMeta = trackMetadataMap[trk.id]
                    if (tMeta != null && tMeta.cdgEnabled && tMeta.cdgLyricsText.isNotBlank()) {
                        val trkNum = idx + 1
                        val title = tMeta.title.ifBlank { trk.name.substringBeforeLast('.') }
                        val artist = tMeta.performer.ifBlank { audioCdMetadata.albumPerformer }
                        val secCnt = actualTrackSectors.getOrElse(idx) { 150L }
                        val durMs = (secCnt * 1000L) / 75L
                        val stem = "%02d_%s".format(
                            trkNum,
                            title.replace(Regex("[^a-zA-Z0-9_-]"), "_").trim('_').ifBlank { "track" }
                        )
                        val cdgBytes = generatedCdgByTrackId[trk.id] ?: CdgLyricsEngine.generateCdgFileBytes(
                            rawLyricsText = tMeta.cdgLyricsText,
                            trackTitle = title,
                            artist = artist,
                            durationMs = durMs,
                            palette = tMeta.cdgPalette
                        )
                        val lrcText = CdgLyricsEngine.convertTxtToLrc(
                            rawText = tMeta.cdgLyricsText,
                            trackTitle = title,
                            artist = artist,
                            durationMs = durMs
                        )
                        val rawTxt = tMeta.cdgLyricsText.trim()
                        buildList<DiscFile> {
                            add(
                                DiscFile(
                                    id = "cdg_${trk.id}",
                                    name = "$stem.cdg",
                                    extension = "CDG",
                                    parentId = "cdg_dir",
                                    source = FileContentSource.InMemoryBytes(cdgBytes)
                                )
                            )
                            add(
                                DiscFile(
                                    id = "lrc_${trk.id}",
                                    name = "$stem.lrc",
                                    extension = "LRC",
                                    parentId = "cdg_dir",
                                    source = FileContentSource.InMemoryBytes(lrcText.toByteArray(java.nio.charset.StandardCharsets.UTF_8))
                                )
                            )
                            if (rawTxt.isNotEmpty()) {
                                add(
                                    DiscFile(
                                        id = "txt_${trk.id}",
                                        name = "$stem.txt",
                                        extension = "TXT",
                                        parentId = "cdg_dir",
                                        source = FileContentSource.InMemoryBytes(rawTxt.toByteArray(java.nio.charset.StandardCharsets.UTF_8))
                                    )
                                )
                            }
                        }
                    } else null
                }.flatten()

                val existingCdgFolder = extraDataRoot?.children
                    ?.filterIsInstance<DiscFolder>()
                    ?.firstOrNull { it.name.equals("CDG_LYRICS", ignoreCase = true) }

                val generatedNamesLower = cdgFolderChildren.map { it.name.lowercase() }.toSet()
                val keptUserCdgChildren = existingCdgFolder?.children?.filterNot { entry ->
                    entry is DiscFile && (
                        entry.id.startsWith("auto_cdg_") ||
                            entry.id.startsWith("auto_lrc_") ||
                            entry.id.startsWith("auto_txt_") ||
                            entry.name.lowercase() in generatedNamesLower
                        )
                }.orEmpty()

                val cdgFolder = if (authoringMode == DiscAuthoringMode.AUDIO_CD_ENHANCED &&
                    audioCdMetadata.isEnhancedCdExtra &&
                    (cdgFolderChildren.isNotEmpty() || existingCdgFolder != null)
                ) {
                    val merged = keptUserCdgChildren + cdgFolderChildren
                    DiscFolder(
                        id = existingCdgFolder?.id ?: "cdg_dir",
                        name = "CDG_LYRICS",
                        parentId = extraDataRoot?.id ?: "extra_root",
                        children = merged
                    )
                } else null

                val effectiveExtraRoot = when {
                    extraDataRoot != null && cdgFolder != null -> {
                        val withoutOldCdg = extraDataRoot.children.filterNot {
                            it is DiscFolder && it.name.equals("CDG_LYRICS", ignoreCase = true)
                        }
                        extraDataRoot.copy(children = withoutOldCdg + cdgFolder)
                    }
                    extraDataRoot != null -> extraDataRoot
                    cdgFolder != null -> DiscFolder(
                        id = "extra_root",
                        name = "ROOT",
                        parentId = null,
                        children = listOf(cdgFolder)
                    )
                    else -> null
                }

                if (effectiveExtraRoot != null) {
                    val zeroFrame = ByteArray(2352)
                    repeat(150) {
                        bufferedOut.write(zeroFrame, 0, 2352)
                    }
                    totalSectorsWritten += 150L
                    totalBytesWritten += 150L * 2352L
                    extraDataSectorsWritten = writeRawIsoSessionToStream(
                        root = effectiveExtraRoot,
                        fsConfig = fsConfig.copy(preset = FileSystemPreset.ISO_9660_JOLIET, includeJoliet = true, includeUdf = false),
                        sectorMode = SectorMode.MODE_1_2048,
                        metadata = metadata,
                        bootConfig = BootConfig(),
                        bufferedOut = bufferedOut,
                        startingSectorOffset = totalSectorsWritten
                    )
                    totalSectorsWritten += extraDataSectorsWritten
                    totalBytesWritten += extraDataSectorsWritten * 2352L
                }

                bufferedOut.flush()

                val plannedAudioDescriptors = buildList {
                    var cursor = 0L
                    tracks.forEachIndexed { idx, trk ->
                        val secCnt = actualTrackSectors.getOrElse(idx) { 150L }
                        val tMeta = trackMetadataMap[trk.id]
                        val hasCdg = writeInlineSubchannel && tMeta != null && tMeta.cdgEnabled && tMeta.cdgLyricsText.isNotBlank()
                        val pregap = if (idx == 0) 0L else {
                            tMeta?.index00PauseFrames?.takeIf { it > 0L } ?: 150L
                        }
                        var ctrlFlags = 0x10
                        if (tMeta != null) {
                            if (CueSubcodeFlag.PRE in tMeta.flags) ctrlFlags = ctrlFlags or 0x01
                            if (CueSubcodeFlag.DCP in tMeta.flags && !fsConfig.copyProtectionEnabled) ctrlFlags = ctrlFlags or 0x02
                            if (CueSubcodeFlag.FOUR_CH in tMeta.flags) ctrlFlags = ctrlFlags or 0x08
                        }
                        add(
                            DiscTrackDescriptor(
                                trackNumber = idx + 1,
                                modeLabel = if (hasCdg) "CDG" else "AUDIO",
                                sectorSize = if (hasCdg) 2448 else AudioCdEngine.CD_SECTOR_SIZE,
                                startLba = cursor,
                                frameCount = secCnt,
                                pregapFrames = pregap,
                                controlFlags = ctrlFlags,
                                isAudio = true,
                                isMode2 = false,
                                hasSubchannel = hasCdg
                            )
                        )
                        cursor += secCnt
                    }
                    if (effectiveExtraRoot != null && extraDataSectorsWritten > 0L) {
                        add(
                            DiscTrackDescriptor(
                                trackNumber = tracks.size + 1,
                                modeLabel = "MODE1_RAW",
                                sectorSize = AudioCdEngine.CD_SECTOR_SIZE,
                                startLba = extraDataStartSector + 150L,
                                frameCount = extraDataSectorsWritten,
                                pregapFrames = 150L,
                                controlFlags = 0x14,
                                isAudio = false,
                                isMode2 = false
                            )
                        )
                    }
                }
                onTracksPlanned?.invoke(plannedAudioDescriptors)

                if (cueOutputStream != null) {
                    when (fsConfig.outputFormat) {
                        OutputImageFormat.CCD_BIN -> {
                            val ccdContent = customCueSheetText?.takeIf { it.isNotBlank() }
                                ?: CcdCueSheetParser.buildCcdDescriptor(
                                    tracks = plannedAudioDescriptors,
                                    totalSectors = totalSectorsWritten,
                                    defaultIsMode2 = false
                                )
                            cueOutputStream.write(ccdContent.toByteArray(java.nio.charset.StandardCharsets.UTF_8))
                        }
                        OutputImageFormat.TOC_BIN -> {
                            val tocContent = if (!customCueSheetText.isNullOrBlank()) {
                                OpticalContainerCodec.patchTocBinFilename(customCueSheetText, binFilenameForCue)
                            } else {
                                OpticalContainerCodec.buildCdrdaoTocDescriptor(
                                    binFilename = binFilenameForCue,
                                    tracks = plannedAudioDescriptors,
                                    defaultIsMode2 = false,
                                    discMeta = audioCdMetadata,
                                    trackTitles = tracks.map { it.name },
                                    trackMetaList = tracks.map { trackMetadataMap[it.id] ?: AudioTrackMetadata() },
                                    copyProtectionEnabled = fsConfig.copyProtectionEnabled
                                )
                            }
                            cueOutputStream.write(tocContent.toByteArray(java.nio.charset.StandardCharsets.UTF_8))
                        }
                        OutputImageFormat.MDF_MDS -> {
                            val tracksForMds = if (!customCueSheetText.isNullOrBlank() &&
                                customCueSheetText.contains("[Alcohol120-MDS]", ignoreCase = true)
                            ) {
                                CcdCueSheetParser.parseMdsSheetText(customCueSheetText).tracks.ifEmpty { plannedAudioDescriptors }
                            } else plannedAudioDescriptors
                            val mdsBytes = DiscConverterEngine.buildAlcoholMdsDescriptorMultiTrack(
                                tracks = tracksForMds,
                                totalSectors = totalSectorsWritten,
                                defaultIsMode2 = false
                            )
                            cueOutputStream.write(mdsBytes)
                        }
                        else -> {
                            val baseCue = if (!customCueSheetText.isNullOrBlank()) {
                                AudioCdEngine.patchCueBinFilename(customCueSheetText, binFilenameForCue)
                            } else {
                                AudioCdEngine.buildAudioCdCueSheet(
                                    binFilename = binFilenameForCue,
                                    title = audioCdMetadata.albumTitle.ifBlank { metadata.volumeLabel.ifBlank { "Audio CD" } },
                                    performer = audioCdMetadata.albumPerformer.ifBlank { metadata.publisherId.ifBlank { "Various Artists" } },
                                    trackTitles = tracks.map { it.name },
                                    trackSectorCounts = actualTrackSectors,
                                    discMeta = audioCdMetadata,
                                    trackMetaList = tracks.map { trackMetadataMap[it.id] ?: AudioTrackMetadata() }
                                )
                            }
                            val finalCue = if (effectiveExtraRoot != null && extraDataSectorsWritten > 0L && customCueSheetText.isNullOrBlank()) {
                                val extraTrackNum = tracks.size + 1
                                buildString {
                                    append(baseCue.trimEnd())
                                    appendLine()
                                    appendLine("  REM SESSION 02 (CD-Extra Data)")
                                    if (cdgFolder != null) {
                                        appendLine("  REM CDG_LYRICS_DIR \"CDG_LYRICS/\"")
                                    }
                                    appendLine("  TRACK %02d MODE1/2352".format(extraTrackNum))
                                    appendLine("    TITLE \"CD-Extra Data\"")
                                    appendLine("    INDEX 00 ${AudioCdEngine.formatCdMsf(extraDataStartSector)}")
                                    appendLine("    INDEX 01 ${AudioCdEngine.formatCdMsf(extraDataStartSector + 150L)}")
                                }
                            } else baseCue

                            cueOutputStream.write(finalCue.toByteArray(java.nio.charset.StandardCharsets.UTF_8))
                        }
                    }
                    cueOutputStream.flush()
                }

                emit(
                    ImageCreationProgress(
                        currentOperation = "Audio CD ${fsConfig.outputFormat.primaryPlusSidecarLabel} completed (${tracks.size} track(s), $totalSectorsWritten sectors)",
                        bytesWritten = totalBytesWritten,
                        totalBytes = totalBytesWritten,
                        currentFilename = binFilenameForCue,
                        sectorsWritten = totalSectorsWritten,
                        totalSectors = totalSectorsWritten,
                        isCompleted = true
                    )
                )
            } catch (e: CancellationException) {
                emit(
                    ImageCreationProgress(
                        currentOperation = "Audio CD conversion cancelled",
                        bytesWritten = totalBytesWritten,
                        totalBytes = maxOf(estTotalBytes, totalBytesWritten),
                        currentFilename = "",
                        sectorsWritten = totalSectorsWritten,
                        totalSectors = estTotalSectors,
                        isCancelled = true
                    )
                )
                throw e
            }
            return@flow
        }

        val mixedPartition = if (isBinCue && authoringMode == DiscAuthoringMode.MIXED_AUDIO_DATA) {
            AudioCdEngine.collectMixedDataAndAudio(root)
        } else null
        val effectiveRoot = mixedPartition?.first ?: root
        val mixedAudioTracks = mixedPartition?.second.orEmpty()
        val hasMixedAudio = mixedAudioTracks.isNotEmpty()

        val physicalSectorSize = if (isBinCue) 2352 else SECTOR_SIZE

        // 1. Build deterministic directory & file tree
        val allDirsBfs = mutableListOf<PlannedDir>()
        val allFiles = mutableListOf<PlannedFile>()
        var nextDirNum = 1
        var nextUniqueId = 16L

        val rootPlanned = PlannedDir(
            folder = effectiveRoot,
            parent = null,
            dirNumber = nextDirNum++,
            isoName = "",
            jolietName = "",
            rockRidgeName = "",
            udfUniqueId = 0L
        )
        val queue = ArrayDeque<PlannedDir>()
        queue.add(rootPlanned)
        allDirsBfs.add(rootPlanned)

        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            val usedIso = mutableSetOf<String>()
            val usedJoliet = mutableSetOf<String>()

            val subFolders = cur.folder.children.filterIsInstance<DiscFolder>()
            val files = cur.folder.children.filterIsInstance<DiscFile>().sortedBy { it.name.lowercase() }

            val pendingSubDirs = mutableListOf<PlannedDir>()
            for (sub in subFolders) {
                val baseIso = FilenameValidator.normalizeForPrimaryFs(sub.name, true, fsConfig)
                val uniqueIso = deduplicateName(baseIso, usedIso, isDir = true, maxLen = if (fsConfig.isoLevel == Iso9660Level.LEVEL_1) 8 else 31)
                val baseJoliet = FilenameValidator.toJolietName(sub.name)
                val uniqueJoliet = deduplicateName(baseJoliet, usedJoliet, isDir = true, maxLen = 64)

                pendingSubDirs.add(
                    PlannedDir(
                        folder = sub,
                        parent = cur,
                        dirNumber = 0, // assigned strictly after ISO ASCII sorting below
                        isoName = uniqueIso,
                        jolietName = uniqueJoliet,
                        rockRidgeName = sub.name,
                        udfUniqueId = nextUniqueId++
                    )
                )
            }
            // ECMA-119 Path Table must be sorted ascending by ASCII isoName per parent level
            pendingSubDirs.sortBy { it.isoName }
            for (child in pendingSubDirs) {
                val assigned = child.copy(dirNumber = nextDirNum++)
                cur.subDirs.add(assigned)
                allDirsBfs.add(assigned)
                queue.add(assigned)
            }

            for (file in files) {
                val baseIso = FilenameValidator.normalizeForPrimaryFs(file.name, false, fsConfig)
                val uniqueIso = deduplicateName(baseIso, usedIso, isDir = false, maxLen = if (fsConfig.isoLevel == Iso9660Level.LEVEL_1) 12 else 31)
                val baseJoliet = FilenameValidator.toJolietName(file.name)
                val uniqueJoliet = deduplicateName(baseJoliet, usedJoliet, isDir = false, maxLen = 64)

                val secCount = if (file.source.sizeBytes == 0L) 0L else {
                    (file.source.sizeBytes + SECTOR_SIZE - 1L) / SECTOR_SIZE
                }
                val pf = PlannedFile(
                    file = file,
                    isoName = uniqueIso,
                    jolietName = uniqueJoliet,
                    rockRidgeName = file.name,
                    sectorCount = secCount
                )
                cur.files.add(pf)
                allFiles.add(pf)
            }
        }

        // 2. Plan LBA layout deterministically
        val usesIso = fsConfig.usesIso9660
        val usesJoliet = fsConfig.usesJoliet
        val usesUdf = fsConfig.usesUdf
        val usesBoot = usesIso && bootConfig.enabled && bootConfig.bootImageSource != null
        val allowsMultiExtent = fsConfig.isoLevel.allowsMultiExtent
        val useExtendedUdfEntry = fsConfig.udfRevision.code >= 0x0250

        // Count Volume Descriptors starting at LBA 16
        var vdCount = 0
        if (usesIso) {
            vdCount++ // PVD
            if (usesBoot) vdCount++ // El Torito BRVD
            if (usesJoliet) vdCount++ // Joliet SVD
            vdCount++ // VDT
        }
        val vrsCount = if (usesUdf) 3 else 0

        // Calculate metadata sector sizes via 2-pass convergence for ISO & Joliet directories
        // Pass A: compute directory byte sizes
        if (usesIso) {
            for (dir in allDirsBfs.asReversed()) {
                val isoBytes = Iso9660DirectoryBuilder.buildDirectoryBytes(
                    dir = dir,
                    isJoliet = false,
                    includeRockRidge = fsConfig.includeRockRidge,
                    allowsMultiExtent = allowsMultiExtent,
                    isRoot = dir.parent == null
                )
                dir.isoDirBytes = isoBytes.size
            }
        }
        if (usesJoliet) {
            for (dir in allDirsBfs.asReversed()) {
                val jolietBytes = Iso9660DirectoryBuilder.buildDirectoryBytes(
                    dir = dir,
                    isJoliet = true,
                    includeRockRidge = false,
                    allowsMultiExtent = allowsMultiExtent,
                    isRoot = dir.parent == null
                )
                dir.jolietDirBytes = jolietBytes.size
            }
        }

        // Assign LBAs after VDs (LBA 16 + vdCount + vrsCount)
        var cursorLba = if (usesUdf) 66L else (16L + vdCount)

        // If UDF is used, LBA 32..65 are Main VDS (16), Reserve VDS (16), LVID (2).
        // Also LBA 256 MUST be reserved exclusively for AVDP!
        var lPathLba = 0L
        var mPathLba = 0L
        var pathTableBytes = 0
        var jLPathLba = 0L
        var jMPathLba = 0L
        var jPathTableBytes = 0
        var bootCatalogLba = 0L
        var bootImageLba = 0L
        val rawBootSectors = if (usesBoot) {
            ((bootConfig.bootImageSize + SECTOR_SIZE - 1L) / SECTOR_SIZE).coerceAtLeast(1L)
        } else 0L
        val canonicalMinBootSectors = if (usesBoot) {
            when (bootConfig.emulationType) {
                BootEmulationType.FLOPPY_1_20 -> 600L // 1,228,800 B / 2048
                BootEmulationType.FLOPPY_1_44 -> 720L // 1,474,560 B / 2048
                BootEmulationType.FLOPPY_2_88 -> 1440L // 2,949,120 B / 2048
                else -> 1L
            }
        } else 0L
        val bootImageSectors = maxOf(rawBootSectors, canonicalMinBootSectors)
        val usesSecondaryEfi = usesBoot && bootConfig.secondaryEfiSource != null
        var efiBootImageLba = 0L
        val efiBootImageSectors = if (usesSecondaryEfi) {
            ((bootConfig.secondaryEfiSize + SECTOR_SIZE - 1L) / SECTOR_SIZE).coerceAtLeast(1L)
        } else 0L

        if (usesIso) {
            val (lBytes, mBytes) = Iso9660DirectoryBuilder.buildPathTables(allDirsBfs, false)
            pathTableBytes = lBytes.size
            val ptSectors = ((pathTableBytes + SECTOR_SIZE - 1) / SECTOR_SIZE).coerceAtLeast(1)
            val neededIsoSectors = (ptSectors * 2) +
                allDirsBfs.sumOf { (it.isoDirBytes + SECTOR_SIZE - 1) / SECTOR_SIZE } +
                (if (usesJoliet) {
                    val (jl, _) = Iso9660DirectoryBuilder.buildPathTables(allDirsBfs, true)
                    jPathTableBytes = jl.size
                    val jptSec = ((jPathTableBytes + SECTOR_SIZE - 1) / SECTOR_SIZE).coerceAtLeast(1)
                    (jptSec * 2) + allDirsBfs.sumOf { (it.jolietDirBytes + SECTOR_SIZE - 1) / SECTOR_SIZE }
                } else 0) +
                (if (usesBoot) 1 + bootImageSectors.toInt() + efiBootImageSectors.toInt() else 0)

            // If UDF active and ISO/Joliet metadata would cross LBA 256, start it cleanly at LBA 257
            if (usesUdf && cursorLba + neededIsoSectors > 255L) {
                cursorLba = 257L
            }

            lPathLba = cursorLba
            cursorLba += ptSectors
            mPathLba = cursorLba
            cursorLba += ptSectors

            if (usesJoliet) {
                val (jl, _) = Iso9660DirectoryBuilder.buildPathTables(allDirsBfs, true)
                jPathTableBytes = jl.size
                val jptSec = ((jPathTableBytes + SECTOR_SIZE - 1) / SECTOR_SIZE).coerceAtLeast(1)
                jLPathLba = cursorLba
                cursorLba += jptSec
                jMPathLba = cursorLba
                cursorLba += jptSec
            }

            if (usesBoot) {
                bootCatalogLba = cursorLba
                cursorLba += 1L
                bootImageLba = cursorLba
                cursorLba += bootImageSectors
                if (usesSecondaryEfi) {
                    efiBootImageLba = cursorLba
                    cursorLba += efiBootImageSectors
                }
            }

            for (dir in allDirsBfs) {
                dir.isoDirLba = cursorLba
                cursorLba += ((dir.isoDirBytes + SECTOR_SIZE - 1) / SECTOR_SIZE).coerceAtLeast(1)
            }
            if (usesJoliet) {
                for (dir in allDirsBfs) {
                    dir.jolietDirLba = cursorLba
                    cursorLba += ((dir.jolietDirBytes + SECTOR_SIZE - 1) / SECTOR_SIZE).coerceAtLeast(1)
                }
            }
        }

        // Now plan UDF Partition if enabled
        var partitionStartLba = 0L
        var partitionLengthSectors = 0L
        val fileUdfUniqueIdMap = mutableMapOf<String, Pair<Long, Long>>() // fileId -> (feRelLba, uniqueId)

        if (usesUdf) {
            if (cursorLba <= 256L) {
                cursorLba = 257L
            }
            partitionStartLba = cursorLba
            var relCursor = 2L // 0 = FSD, 1 = Terminator

            // Assign UDF Directory FE + FID relative LBAs
            for (dir in allDirsBfs) {
                dir.udfFeRelLba = relCursor++
                val sampleFids = UdfVolumeBuilder.buildDirectoryFids(dir, fsConfig.udfRevision)
                dir.udfFidBytes = sampleFids.size.toLong()
                dir.udfFidRelLba = relCursor
                val fidSectors = ((sampleFids.size + SECTOR_SIZE - 1) / SECTOR_SIZE).coerceAtLeast(1)
                relCursor += fidSectors
            }

            // Assign UDF File FE relative LBAs
            for (pf in allFiles) {
                val uid = nextUniqueId++
                fileUdfUniqueIdMap[pf.file.id] = relCursor to uid
                relCursor++
            }

            // Assign shared File Data LBAs
            for (pf in allFiles) {
                if (pf.sectorCount > 0L) {
                    pf.dataStartLba = partitionStartLba + relCursor
                    relCursor += pf.sectorCount
                } else {
                    pf.dataStartLba = 0L
                }
            }

            partitionLengthSectors = relCursor
            cursorLba = partitionStartLba + partitionLengthSectors
        } else {
            // Non-UDF shared File Data LBAs
            for (pf in allFiles) {
                if (pf.sectorCount > 0L) {
                    pf.dataStartLba = cursorLba
                    cursorLba += pf.sectorCount
                } else {
                    pf.dataStartLba = 0L
                }
            }
        }

        val trailingAvdpNeeded = usesUdf
        val rawMinSectors = if (trailingAvdpNeeded) cursorLba + 1L else cursorLba
        // VMs & optical drivers often read ahead 32-64KB past the last file; pad bootable/ISO images to at least 150 sectors (300 KB)
        val minImageSectors = if (!trailingAvdpNeeded && usesBoot) {
            maxOf(rawMinSectors + 16L, 150L)
        } else {
            rawMinSectors
        }
        val dataTrackSectorsTarget = if (hasMixedAudio) {
            maxOf(minImageSectors, 300L)
        } else if (capacityConfig.fullCapacityPadding) {
            maxOf(minImageSectors, capacityConfig.totalSectors)
        } else {
            minImageSectors
        }
        val finalTotalSectors = dataTrackSectorsTarget
        val estMixedAudioSectors = if (hasMixedAudio) {
            150L + mixedAudioTracks.sumOf { AudioCdEngine.estimateAudioCdTrackSectors(it) }
        } else 0L
        val totalOutputBytes = (finalTotalSectors + estMixedAudioSectors) * physicalSectorSize

        // 3. Stream sectors sequentially from LBA 0 to finalTotalSectors - 1
        var currentSector = 0L
        var bytesWritten = 0L
        val reusableRaw2352 = ByteArray(2352)
        var lastEmitMs = 0L

        suspend fun emitSector(data2048: ByteArray, filenameLabel: String, operation: String) {
            if ((currentSector and 0x1FFL) == 0L) {
                currentCoroutineContext().ensureActive()
                yield()
            }
            if (isBinCue) {
                wrapAsRaw2352SectorInto(
                    data2048 = data2048,
                    lba = currentSector,
                    mode = capacityConfig.sectorMode,
                    raw = reusableRaw2352
                )
                bufferedOut.write(reusableRaw2352, 0, 2352)
                bytesWritten += 2352L
            } else {
                bufferedOut.write(data2048, 0, SECTOR_SIZE)
                bytesWritten += SECTOR_SIZE.toLong()
            }
            currentSector++
            if ((currentSector and 0x7FL) == 0L || currentSector == finalTotalSectors) {
                val nowMs = System.currentTimeMillis()
                if (currentSector == finalTotalSectors || nowMs - lastEmitMs >= 120L) {
                    lastEmitMs = nowMs
                    emit(
                        ImageCreationProgress(
                            currentOperation = operation,
                            bytesWritten = bytesWritten,
                            totalBytes = maxOf(totalOutputBytes, bytesWritten),
                            currentFilename = filenameLabel,
                            sectorsWritten = currentSector,
                            totalSectors = finalTotalSectors + estMixedAudioSectors
                        )
                    )
                }
            }
        }

        suspend fun padToLba(targetLba: Long, operation: String) {
            val zero = ByteArray(SECTOR_SIZE)
            while (currentSector < targetLba) {
                emitSector(zero, "", operation)
            }
        }

        try {
            emit(
                ImageCreationProgress(
                    currentOperation = "Initializing optical volume structures...",
                    bytesWritten = 0L,
                    totalBytes = totalOutputBytes,
                    currentFilename = metadata.volumeLabel,
                    sectorsWritten = 0L,
                    totalSectors = finalTotalSectors
                )
            )

            // System Area (LBA 0..15)
            padToLba(16L, "Writing System Area (Sectors 0–15)...")

            // ISO / Joliet / Boot Volume Descriptors
            if (usesIso) {
                val rootIso = allDirsBfs.first()
                emitSector(
                    Iso9660DirectoryBuilder.buildVolumeDescriptor(
                        type = 1,
                        metadata = metadata,
                        totalSectors = finalTotalSectors,
                        pathTableBytes = pathTableBytes,
                        lPathLba = lPathLba,
                        mPathLba = mPathLba,
                        rootDirLba = rootIso.isoDirLba,
                        rootDirBytes = rootIso.isoDirBytes,
                        isJoliet = false,
                        copyProtectionEnabled = fsConfig.copyProtectionEnabled
                    ),
                    metadata.volumeLabel,
                    "Writing ISO 9660 Primary Volume Descriptor..."
                )
                if (usesBoot) {
                    emitSector(
                        Iso9660DirectoryBuilder.buildElToritoBootRecord(bootCatalogLba),
                        bootConfig.bootImageName,
                        "Writing El Torito Boot Record..."
                    )
                }
                if (usesJoliet) {
                    emitSector(
                        Iso9660DirectoryBuilder.buildVolumeDescriptor(
                            type = 2,
                            metadata = metadata,
                            totalSectors = finalTotalSectors,
                            pathTableBytes = jPathTableBytes,
                            lPathLba = jLPathLba,
                            mPathLba = jMPathLba,
                            rootDirLba = rootIso.jolietDirLba,
                            rootDirBytes = rootIso.jolietDirBytes,
                            isJoliet = true,
                            copyProtectionEnabled = fsConfig.copyProtectionEnabled
                        ),
                        metadata.volumeLabel,
                        "Writing Joliet Supplementary Volume Descriptor..."
                    )
                }
                emitSector(
                    Iso9660DirectoryBuilder.buildTerminatorDescriptor(),
                    "",
                    "Writing Volume Descriptor Terminator..."
                )
            }

            // UDF Volume Recognition Sequence & VDS
            if (usesUdf) {
                for (sec in UdfVolumeBuilder.buildVrsSectors(fsConfig.udfRevision)) {
                    emitSector(sec, "", "Writing UDF Volume Recognition Sequence...")
                }
                padToLba(32L, "Aligning to UDF Main VDS...")

                val mainVds = UdfVolumeBuilder.buildVolumeDescriptorSequence(
                    baseLba = 32L,
                    revision = fsConfig.udfRevision,
                    metadata = metadata,
                    partitionStartLba = partitionStartLba,
                    partitionLengthSectors = partitionLengthSectors,
                    lvidLba = 64L
                )
                writeChunkedSectors(mainVds, "Writing UDF Main Volume Descriptor Sequence...") { sec, op ->
                    emitSector(sec, "", op)
                }

                val reserveVds = UdfVolumeBuilder.buildVolumeDescriptorSequence(
                    baseLba = 48L,
                    revision = fsConfig.udfRevision,
                    metadata = metadata,
                    partitionStartLba = partitionStartLba,
                    partitionLengthSectors = partitionLengthSectors,
                    lvidLba = 64L
                )
                writeChunkedSectors(reserveVds, "Writing UDF Reserve Volume Descriptor Sequence...") { sec, op ->
                    emitSector(sec, "", op)
                }

                val lvid = UdfVolumeBuilder.buildLvidSectors(
                    lvidLba = 64L,
                    revision = fsConfig.udfRevision,
                    metadata = metadata,
                    fileCount = allFiles.size,
                    dirCount = allDirsBfs.size,
                    nextUniqueId = nextUniqueId,
                    partitionLengthSectors = partitionLengthSectors
                )
                writeChunkedSectors(lvid, "Writing UDF Logical Volume Integrity...") { sec, op ->
                    emitSector(sec, "", op)
                }
            }

            // If UDF is active and ISO metadata was relocated past LBA 256, emit AVDP at LBA 256 FIRST
            if (usesUdf && usesIso && lPathLba >= 257L) {
                padToLba(256L, "Padding to UDF Anchor LBA 256...")
                emitSector(
                    UdfVolumeBuilder.buildAvdpSector(256L, fsConfig.udfRevision, 32L, 48L),
                    "",
                    "Writing UDF Anchor Volume Descriptor Pointer..."
                )
            }

            // ISO / Joliet Path Tables, Boot Catalog, Boot Image, and Directory Records
            if (usesIso) {
                padToLba(lPathLba, "Aligning ISO Path Tables...")
                val (lBytes, mBytes) = Iso9660DirectoryBuilder.buildPathTables(allDirsBfs, false)
                writeChunkedSectors(padToSector(lBytes), "Writing ISO L-Path Table...") { sec, op ->
                    emitSector(sec, "", op)
                }
                writeChunkedSectors(padToSector(mBytes), "Writing ISO M-Path Table...") { sec, op ->
                    emitSector(sec, "", op)
                }

                if (usesJoliet) {
                    val (jl, jm) = Iso9660DirectoryBuilder.buildPathTables(allDirsBfs, true)
                    writeChunkedSectors(padToSector(jl), "Writing Joliet L-Path Table...") { sec, op ->
                        emitSector(sec, "", op)
                    }
                    writeChunkedSectors(padToSector(jm), "Writing Joliet M-Path Table...") { sec, op ->
                        emitSector(sec, "", op)
                    }
                }

                if (usesBoot) {
                    val bootSrc = bootConfig.bootImageSource
                    val sysType = if (bootConfig.emulationType == BootEmulationType.HARD_DISK) {
                        extractHardDiskPartitionType(bootSrc)
                    } else 0
                    emitSector(
                        Iso9660DirectoryBuilder.buildElToritoBootCatalog(
                            bootConfig = bootConfig,
                            bootImageLba = bootImageLba,
                            efiBootImageLba = efiBootImageLba,
                            systemTypeByte = sysType
                        ),
                        bootConfig.bootImageName,
                        "Writing El Torito Boot Catalog..."
                    )
                    val shouldPatchBit = bootConfig.patchBootInfoTable &&
                        bootConfig.emulationType == BootEmulationType.NO_EMULATION &&
                        bootConfig.platform == BootPlatform.X86_BIOS &&
                        bootConfig.bootImageSize >= 64L
                    val bitChecksum = if (shouldPatchBit) {
                        computeBootInfoTableChecksum(bootSrc, bootConfig.bootImageSize)
                    } else 0L

                    var bootSecIdx = 0L
                    streamSourceSectors(
                        source = bootSrc,
                        filename = bootConfig.bootImageName,
                        operation = "Writing Boot Image (${bootConfig.bootImageName})...",
                        emitSector = { sec, fname, op ->
                            if (bootSecIdx == 0L && shouldPatchBit) {
                                Iso9660DirectoryBuilder.patchBootInfoTableSector(
                                    sector0 = sec,
                                    pvdLba = 16L,
                                    bootImageLba = bootImageLba,
                                    bootImageLength = bootConfig.bootImageSize,
                                    checksumFromByte64 = bitChecksum
                                )
                            }
                            bootSecIdx++
                            emitSector(sec, fname, op)
                        }
                    )
                    padToLba(bootImageLba + bootImageSectors, "Aligning El Torito Boot Image...")

                    val efiSrc = bootConfig.secondaryEfiSource
                    if (efiSrc != null) {
                        streamSourceSectors(
                            source = efiSrc,
                            filename = bootConfig.secondaryEfiName,
                            operation = "Writing UEFI Boot Image (${bootConfig.secondaryEfiName})...",
                            emitSector = ::emitSector
                        )
                        padToLba(efiBootImageLba + efiBootImageSectors, "Aligning UEFI Boot Image...")
                    }
                }

                for (dir in allDirsBfs) {
                    val dirBytes = Iso9660DirectoryBuilder.buildDirectoryBytes(
                        dir = dir,
                        isJoliet = false,
                        includeRockRidge = fsConfig.includeRockRidge,
                        allowsMultiExtent = allowsMultiExtent,
                        isRoot = dir.parent == null
                    )
                    writeChunkedSectors(dirBytes, "Writing ISO Directory: /${dir.isoName}") { sec, op ->
                        emitSector(sec, dir.folder.name, op)
                    }
                }

                if (usesJoliet) {
                    for (dir in allDirsBfs) {
                        val jDirBytes = Iso9660DirectoryBuilder.buildDirectoryBytes(
                            dir = dir,
                            isJoliet = true,
                            includeRockRidge = false,
                            allowsMultiExtent = allowsMultiExtent,
                            isRoot = dir.parent == null
                        )
                        writeChunkedSectors(jDirBytes, "Writing Joliet Directory: /${dir.jolietName}") { sec, op ->
                            emitSector(sec, dir.folder.name, op)
                        }
                    }
                }
            }

            // UDF AVDP at LBA 256 (if not already written prior to relocated ISO region) + Partition Metadata
            if (usesUdf) {
                if (currentSector <= 256L) {
                    padToLba(256L, "Padding to UDF Anchor LBA 256...")
                    emitSector(
                        UdfVolumeBuilder.buildAvdpSector(256L, fsConfig.udfRevision, 32L, 48L),
                        "",
                        "Writing UDF Anchor Volume Descriptor Pointer..."
                    )
                }
                padToLba(partitionStartLba, "Aligning UDF Partition Start...")

                val fsd = UdfVolumeBuilder.buildFileSetDescriptor(
                    revision = fsConfig.udfRevision,
                    metadata = metadata,
                    rootDirFeRelLba = rootPlanned.udfFeRelLba
                )
                writeChunkedSectors(fsd, "Writing UDF File Set Descriptor...") { sec, op ->
                    emitSector(sec, "", op)
                }

                for (dir in allDirsBfs) {
                    val fidBytes = UdfVolumeBuilder.buildDirectoryFidsWithExactIcb(
                        dir = dir,
                        fileIcbMap = fileUdfUniqueIdMap,
                        revision = fsConfig.udfRevision
                    )
                    val fidSectors = ((fidBytes.size + SECTOR_SIZE - 1) / SECTOR_SIZE).toLong()
                    val feSector = UdfVolumeBuilder.buildFileEntrySector(
                        feRelLba = dir.udfFeRelLba,
                        revision = fsConfig.udfRevision,
                        isDirectory = true,
                        informationLength = fidBytes.size.toLong(),
                        logicalBlocksRecorded = fidSectors,
                        linkCount = 1 + dir.subDirs.size,
                        timestampMillis = dir.folder.modifiedAtMillis,
                        uniqueId = dir.udfUniqueId,
                        dataStartRelLba = dir.udfFidRelLba,
                        useExtendedEntry = useExtendedUdfEntry
                    )
                    emitSector(feSector, dir.folder.name, "Writing UDF Directory Entry: ${dir.folder.name}")
                    writeChunkedSectors(padToSector(fidBytes), "Writing UDF Directory FIDs: ${dir.folder.name}") { sec, op ->
                        emitSector(sec, dir.folder.name, op)
                    }
                }

                for (pf in allFiles) {
                    val (feRelLba, uid) = fileUdfUniqueIdMap[pf.file.id]!!
                    val dataStartRelLba = if (pf.sectorCount > 0L) pf.dataStartLba - partitionStartLba else 0L
                    val feSector = UdfVolumeBuilder.buildFileEntrySector(
                        feRelLba = feRelLba,
                        revision = fsConfig.udfRevision,
                        isDirectory = false,
                        informationLength = pf.file.source.sizeBytes,
                        logicalBlocksRecorded = pf.sectorCount,
                        linkCount = 1,
                        timestampMillis = pf.file.modifiedAtMillis,
                        uniqueId = uid,
                        dataStartRelLba = dataStartRelLba,
                        useExtendedEntry = useExtendedUdfEntry
                    )
                    emitSector(feSector, pf.file.name, "Writing UDF File Entry: ${pf.file.name}")
                }
            }

            // Stream all file data payloads sequentially
            for (pf in allFiles) {
                if (pf.sectorCount > 0L) {
                    padToLba(pf.dataStartLba, "Aligning file extent...")
                    streamSourceSectors(
                        source = pf.file.source,
                        filename = pf.file.name,
                        operation = "Writing data: ${pf.file.name}",
                        emitSector = ::emitSector
                    )
                }
            }

            // Optional full-capacity padding & trailing AVDP for Track 01
            if (trailingAvdpNeeded) {
                val trailingAvdpLba = finalTotalSectors - 1L
                padToLba(trailingAvdpLba, "Padding disc image capacity...")
                emitSector(
                    UdfVolumeBuilder.buildAvdpSector(trailingAvdpLba, fsConfig.udfRevision, 32L, 48L),
                    "",
                    "Writing Closing UDF Anchor Descriptor..."
                )
            } else {
                padToLba(finalTotalSectors, "Padding Track 01 data boundary...")
            }

            // Append Mixed-Mode Audio Tracks 02..N if authoring AUDIO_DATA_CD
            val mixedAudioSectors = mutableListOf<Long>()
            val mixedDataPregapSectors = if (hasMixedAudio) 150L else 0L
            if (hasMixedAudio) {
                val silentAudioSector = ByteArray(2352)
                repeat(mixedDataPregapSectors.toInt()) {
                    bufferedOut.write(silentAudioSector, 0, 2352)
                }
                currentSector += mixedDataPregapSectors
                bytesWritten += mixedDataPregapSectors * 2352L

                for ((idx, track) in mixedAudioTracks.withIndex()) {
                    currentCoroutineContext().ensureActive()
                    yield()
                    val trackNum = idx + 2
                    emit(
                        ImageCreationProgress(
                            currentOperation = "Encoding Mixed Audio Track %02d (%s)...".format(trackNum, track.name),
                            bytesWritten = bytesWritten,
                            totalBytes = maxOf(totalOutputBytes, bytesWritten + 2352L),
                            currentFilename = track.name,
                            sectorsWritten = currentSector,
                            totalSectors = maxOf(finalTotalSectors + estMixedAudioSectors, currentSector + 1L)
                        )
                    )
                    val secCount = AudioCdEngine.writeTrackAsCdDaSectors(
                        streamResolver = streamResolver,
                        source = track.source,
                        filename = track.name,
                        output = bufferedOut
                    )
                    mixedAudioSectors.add(secCount)
                    currentSector += secCount
                    bytesWritten += secCount * 2352L
                }
            }

            val track01IsMode2 = capacityConfig.sectorMode == SectorMode.MODE_2_FORM_1_2048 ||
                capacityConfig.sectorMode == SectorMode.MODE_2_FORM_2_2324
            val plannedDescriptors = buildList {
                add(
                    DiscTrackDescriptor(
                        trackNumber = 1,
                        modeLabel = when {
                            !isBinCue -> if (track01IsMode2) "MODE2" else "MODE1"
                            track01IsMode2 -> "MODE2_RAW"
                            else -> "MODE1_RAW"
                        },
                        sectorSize = physicalSectorSize,
                        startLba = 0L,
                        frameCount = finalTotalSectors,
                        pregapFrames = 150L,
                        controlFlags = 0x14,
                        isAudio = false,
                        isMode2 = track01IsMode2
                    )
                )
                if (hasMixedAudio) {
                    var audioCursor = finalTotalSectors + mixedDataPregapSectors
                    mixedAudioTracks.forEachIndexed { idx, trk ->
                        val secCnt = mixedAudioSectors.getOrElse(idx) { 150L }
                        val tMeta = trackMetadataMap[trk.id]
                        val pregap = if (idx == 0) mixedDataPregapSectors else {
                            tMeta?.index00PauseFrames?.takeIf { it > 0L } ?: 150L
                        }
                        add(
                            DiscTrackDescriptor(
                                trackNumber = idx + 2,
                                modeLabel = "AUDIO",
                                sectorSize = 2352,
                                startLba = audioCursor,
                                frameCount = secCnt,
                                pregapFrames = pregap,
                                controlFlags = 0x10,
                                isAudio = true,
                                isMode2 = false
                            )
                        )
                        audioCursor += secCnt
                    }
                }
            }
            onTracksPlanned?.invoke(plannedDescriptors)

            // Write optional sidecar sheet (.cue / .ccd / .toc / .mds)
            if (isBinCue && cueOutputStream != null) {
                when (fsConfig.outputFormat) {
                    OutputImageFormat.CCD_BIN -> {
                        val ccdContent = customCueSheetText?.takeIf { it.isNotBlank() }
                            ?: CcdCueSheetParser.buildCcdDescriptor(
                                tracks = plannedDescriptors,
                                totalSectors = currentSector,
                                defaultIsMode2 = track01IsMode2
                            )
                        cueOutputStream.write(ccdContent.toByteArray(java.nio.charset.StandardCharsets.UTF_8))
                    }
                    OutputImageFormat.TOC_BIN -> {
                        val tocContent = if (!customCueSheetText.isNullOrBlank()) {
                            OpticalContainerCodec.patchTocBinFilename(customCueSheetText, binFilenameForCue)
                        } else {
                            OpticalContainerCodec.buildCdrdaoTocDescriptor(
                                binFilename = binFilenameForCue,
                                tracks = plannedDescriptors,
                                defaultIsMode2 = track01IsMode2,
                                discMeta = if (hasMixedAudio) audioCdMetadata else null,
                                trackTitles = mixedAudioTracks.map { it.name },
                                trackMetaList = mixedAudioTracks.map { trackMetadataMap[it.id] ?: AudioTrackMetadata() },
                                copyProtectionEnabled = fsConfig.copyProtectionEnabled
                            )
                        }
                        cueOutputStream.write(tocContent.toByteArray(java.nio.charset.StandardCharsets.UTF_8))
                    }
                    OutputImageFormat.MDF_MDS -> {
                        val tracksForMds = if (!customCueSheetText.isNullOrBlank() &&
                            customCueSheetText.contains("[Alcohol120-MDS]", ignoreCase = true)
                        ) {
                            CcdCueSheetParser.parseMdsSheetText(customCueSheetText).tracks.ifEmpty { plannedDescriptors }
                        } else plannedDescriptors
                        val mdsBytes = DiscConverterEngine.buildAlcoholMdsDescriptorMultiTrack(
                            tracks = tracksForMds,
                            totalSectors = currentSector,
                            defaultIsMode2 = track01IsMode2
                        )
                        cueOutputStream.write(mdsBytes)
                    }
                    else -> {
                        val trackMode = when (capacityConfig.sectorMode) {
                            SectorMode.MODE_2_FORM_1_2048, SectorMode.MODE_2_FORM_2_2324 -> "MODE2/2352"
                            SectorMode.AUDIO_2352 -> "AUDIO"
                            SectorMode.MODE_1_2048 -> "MODE1/2352"
                        }
                        val cueContent = if (!customCueSheetText.isNullOrBlank()) {
                            AudioCdEngine.patchCueBinFilename(customCueSheetText, binFilenameForCue)
                        } else if (hasMixedAudio) {
                            AudioCdEngine.buildMixedAudioDataCueSheet(
                                binFilename = binFilenameForCue,
                                volumeLabel = metadata.volumeLabel,
                                dataTrackMode = trackMode,
                                dataTrackSectors = finalTotalSectors,
                                dataPregapGapSectors = mixedDataPregapSectors,
                                audioTrackTitles = mixedAudioTracks.map { it.name },
                                audioTrackSectorCounts = mixedAudioSectors,
                                discMeta = audioCdMetadata,
                                audioTrackMetaList = mixedAudioTracks.map { trackMetadataMap[it.id] ?: AudioTrackMetadata() },
                                copyProtectionEnabled = fsConfig.copyProtectionEnabled
                            )
                        } else {
                            buildString {
                                if (fsConfig.copyProtectionEnabled) {
                                    appendLine("REM COPY_PROTECTION ON")
                                    appendLine("REM NOTICE \"Optical copy-protection marker flagged (plain data sectors only)\"")
                                }
                                appendLine("FILE \"$binFilenameForCue\" BINARY")
                                appendLine("  TRACK 01 $trackMode")
                                appendLine("    INDEX 01 00:00:00")
                            }
                        }
                        cueOutputStream.write(cueContent.toByteArray(java.nio.charset.StandardCharsets.UTF_8))
                    }
                }
                cueOutputStream.flush()
            }

            bufferedOut.flush()
            outputStream.flush()
            emit(
                ImageCreationProgress(
                    currentOperation = "Image generation completed successfully",
                    bytesWritten = bytesWritten,
                    totalBytes = bytesWritten.coerceAtLeast(1L),
                    currentFilename = metadata.volumeLabel,
                    sectorsWritten = currentSector,
                    totalSectors = currentSector.coerceAtLeast(1L),
                    isCompleted = true
                )
            )
        } catch (e: CancellationException) {
            emit(
                ImageCreationProgress(
                    currentOperation = "Image generation cancelled",
                    bytesWritten = bytesWritten,
                    totalBytes = totalOutputBytes,
                    currentFilename = "",
                    sectorsWritten = currentSector,
                    totalSectors = finalTotalSectors,
                    isCancelled = true
                )
            )
            throw e
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun writeChunkedSectors(
        bytes: ByteArray,
        operation: String,
        emitSector: suspend (ByteArray, String) -> Unit
    ) {
        var offset = 0
        while (offset < bytes.size) {
            val sec = ByteArray(SECTOR_SIZE)
            val len = minOf(SECTOR_SIZE, bytes.size - offset)
            System.arraycopy(bytes, offset, sec, 0, len)
            emitSector(sec, operation)
            offset += SECTOR_SIZE
        }
    }

    private suspend fun streamSourceSectors(
        source: FileContentSource,
        filename: String,
        operation: String,
        emitSector: suspend (ByteArray, String, String) -> Unit
    ) {
        val expectedBytes = source.sizeBytes
        var remaining = expectedBytes
        streamResolver.openStream(source).use { input ->
            val buf = ByteArray(SECTOR_SIZE)
            while (remaining > 0L) {
                currentCoroutineContext().ensureActive()
                buf.fill(0)
                val toRead = minOf(SECTOR_SIZE.toLong(), remaining).toInt()
                var readTotal = 0
                while (readTotal < toRead) {
                    val n = input.read(buf, readTotal, toRead - readTotal)
                    if (n < 0) break
                    readTotal += n
                }
                if (readTotal < toRead) {
                    throw java.io.IOException("Unexpected EOF while reading $filename (expected $expectedBytes bytes)")
                }
                emitSector(buf, filename, operation)
                remaining -= toRead
            }
        }
    }

    private fun extractHardDiskPartitionType(source: FileContentSource): Int {
        return try {
            streamResolver.openStream(source).use { input ->
                val mbr = ByteArray(512)
                var read = 0
                while (read < 512) {
                    val n = input.read(mbr, read, 512 - read)
                    if (n <= 0) break
                    read += n
                }
                if (read >= 512 && (mbr[510].toInt() and 0xFF) == 0x55 && (mbr[511].toInt() and 0xFF) == 0xAA) {
                    mbr[450].toInt() and 0xFF
                } else 0
            }
        } catch (_: Exception) {
            0
        }
    }

    private fun computeBootInfoTableChecksum(source: FileContentSource, totalSize: Long): Long {
        if (totalSize <= 64L) return 0L
        var sum = 0L
        streamResolver.openStream(source).use { input ->
            // Skip first 64 bytes
            var skipped = 0L
            while (skipped < 64L) {
                val n = input.skip(64L - skipped)
                if (n <= 0L) {
                    if (input.read() < 0) return 0L
                    skipped++
                } else {
                    skipped += n
                }
            }
            val buf = ByteArray(64 * 1024)
            val word = ByteArray(4)
            var wordIdx = 0
            var remaining = totalSize - 64L
            while (remaining > 0L) {
                val toRead = minOf(buf.size.toLong(), remaining).toInt()
                val n = input.read(buf, 0, toRead)
                if (n <= 0) break
                for (i in 0 until n) {
                    word[wordIdx++] = buf[i]
                    if (wordIdx == 4) {
                        val v = (word[0].toLong() and 0xFFL) or
                            ((word[1].toLong() and 0xFFL) shl 8) or
                            ((word[2].toLong() and 0xFFL) shl 16) or
                            ((word[3].toLong() and 0xFFL) shl 24)
                        sum = (sum + v) and 0xFFFFFFFFL
                        wordIdx = 0
                    }
                }
                remaining -= n
            }
            if (wordIdx > 0) {
                for (k in wordIdx until 4) word[k] = 0
                val v = (word[0].toLong() and 0xFFL) or
                    ((word[1].toLong() and 0xFFL) shl 8) or
                    ((word[2].toLong() and 0xFFL) shl 16) or
                    ((word[3].toLong() and 0xFFL) shl 24)
                sum = (sum + v) and 0xFFFFFFFFL
            }
        }
        return sum and 0xFFFFFFFFL
    }

    private fun padToSector(bytes: ByteArray): ByteArray {
        if (bytes.isEmpty()) return ByteArray(SECTOR_SIZE)
        val rem = bytes.size % SECTOR_SIZE
        return if (rem == 0) bytes else bytes.copyOf(bytes.size + (SECTOR_SIZE - rem))
    }

    private fun wrapAsRaw2352SectorInto(data2048: ByteArray, lba: Long, mode: SectorMode, raw: ByteArray) {
        raw.fill(0)
        // 12-byte sync header
        raw[0] = 0x00
        for (i in 1..10) raw[i] = 0xFF.toByte()
        raw[11] = 0x00
        // MSF header (LBA + 150 pregap)
        val totalFrames = (lba + 150L).toInt()
        val minutes = totalFrames / (75 * 60)
        val seconds = (totalFrames / 75) % 60
        val frames = totalFrames % 75
        raw[12] = intToBcd(minutes)
        raw[13] = intToBcd(seconds)
        raw[14] = intToBcd(frames)

        when (mode) {
            SectorMode.MODE_1_2048 -> {
                raw[15] = 0x01
                System.arraycopy(data2048, 0, raw, 16, SECTOR_SIZE)
                val edc = BinaryPrimitives.computeEdc(raw, 0, 2064)
                putU32LE(raw, 2064, edc)
            }
            SectorMode.MODE_2_FORM_1_2048, SectorMode.MODE_2_FORM_2_2324 -> {
                raw[15] = 0x02
                // 8-byte XA subheader (Form 1: 00 00 08 00 repeated)
                raw[16] = 0x00; raw[17] = 0x00; raw[18] = 0x08; raw[19] = 0x00
                raw[20] = 0x00; raw[21] = 0x00; raw[22] = 0x08; raw[23] = 0x00
                System.arraycopy(data2048, 0, raw, 24, SECTOR_SIZE)
                val edc = BinaryPrimitives.computeEdc(raw, 16, 2056)
                putU32LE(raw, 2072, edc)
            }
            SectorMode.AUDIO_2352 -> {
                System.arraycopy(data2048, 0, raw, 0, SECTOR_SIZE)
            }
        }
    }

    private suspend fun writeRawIsoSessionToStream(
        root: DiscFolder,
        fsConfig: FileSystemConfig,
        sectorMode: SectorMode,
        metadata: DiscMetadata,
        bootConfig: BootConfig,
        bufferedOut: BufferedOutputStream,
        startingSectorOffset: Long
    ): Long {
        val ctx = streamResolver.context
        if (ctx != null) {
            val tmpFile = java.io.File.createTempFile("discforge_extra_", ".iso", ctx.cacheDir)
            try {
                java.io.FileOutputStream(tmpFile).use { fos ->
                    writeImage(
                        root = root,
                        fsConfig = fsConfig.copy(outputFormat = OutputImageFormat.ISO),
                        capacityConfig = DiscCapacityConfig(
                            mediaPreset = DiscMediaPreset.CD_R_700,
                            totalSectors = 300L,
                            sectorMode = SectorMode.MODE_1_2048,
                            fullCapacityPadding = false
                        ),
                        metadata = metadata,
                        bootConfig = bootConfig,
                        outputStream = fos
                    ).collect { }
                }
                val isoSectors = (tmpFile.length() / SECTOR_SIZE.toLong()).toInt().coerceAtLeast(1)
                val paddedSectors = maxOf(isoSectors, 300)
                val secBuf = ByteArray(SECTOR_SIZE)
                val rawBuf = ByteArray(2352)
                java.io.FileInputStream(tmpFile).use { fis ->
                    for (i in 0 until paddedSectors) {
                        if ((i and 0x7F) == 0) {
                            currentCoroutineContext().ensureActive()
                            yield()
                        }
                        secBuf.fill(0)
                        var readTotal = 0
                        if (i < isoSectors) {
                            while (readTotal < SECTOR_SIZE) {
                                val n = fis.read(secBuf, readTotal, SECTOR_SIZE - readTotal)
                                if (n <= 0) break
                                readTotal += n
                            }
                        }
                        wrapAsRaw2352SectorInto(secBuf, startingSectorOffset + i.toLong(), sectorMode, rawBuf)
                        bufferedOut.write(rawBuf, 0, 2352)
                    }
                }
                return paddedSectors.toLong()
            } finally {
                runCatching { tmpFile.delete() }
            }
        } else {
            val tempMem = java.io.ByteArrayOutputStream()
            writeImage(
                root = root,
                fsConfig = fsConfig.copy(outputFormat = OutputImageFormat.ISO),
                capacityConfig = DiscCapacityConfig(
                    mediaPreset = DiscMediaPreset.CD_R_700,
                    totalSectors = 300L,
                    sectorMode = SectorMode.MODE_1_2048,
                    fullCapacityPadding = false
                ),
                metadata = metadata,
                bootConfig = bootConfig,
                outputStream = tempMem
            ).collect { }
            val isoBytes = tempMem.toByteArray()
            val isoSectors = (isoBytes.size / SECTOR_SIZE).coerceAtLeast(1)
            val paddedSectors = maxOf(isoSectors, 300)
            val secBuf = ByteArray(SECTOR_SIZE)
            val rawBuf = ByteArray(2352)
            for (i in 0 until paddedSectors) {
                if ((i and 0x7F) == 0) {
                    currentCoroutineContext().ensureActive()
                    yield()
                }
                secBuf.fill(0)
                val off = i * SECTOR_SIZE
                if (off + SECTOR_SIZE <= isoBytes.size) {
                    System.arraycopy(isoBytes, off, secBuf, 0, SECTOR_SIZE)
                }
                wrapAsRaw2352SectorInto(secBuf, startingSectorOffset + i.toLong(), sectorMode, rawBuf)
                bufferedOut.write(rawBuf, 0, 2352)
            }
            return paddedSectors.toLong()
        }
    }

    private fun deduplicateName(base: String, used: MutableSet<String>, isDir: Boolean, maxLen: Int): String {
        val key = base.uppercase()
        if (used.add(key)) return base
        var idx = 2
        while (true) {
            val suffix = "_$idx"
            val candidate = if (!isDir && base.contains('.')) {
                val dot = base.lastIndexOf('.')
                val ext = base.substring(dot)
                val stem = base.substring(0, dot).take((maxLen - ext.length - suffix.length).coerceAtLeast(1))
                "$stem$suffix$ext"
            } else {
                base.take((maxLen - suffix.length).coerceAtLeast(1)) + suffix
            }
            if (used.add(candidate.uppercase())) return candidate
            idx++
        }
    }
}

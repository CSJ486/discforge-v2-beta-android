package com.example.engine

import android.content.Context
import com.example.model.*
import java.util.UUID

object TemplateRepository {

    val allTemplates: List<DiscTemplateSpec> = listOf(
        // CD Templates
        DiscTemplateSpec(
            id = DiscTemplateId.BLANK_DATA_CD,
            title = "Blank Data CD",
            subtitle = "ISO 9660 + Joliet • 700 MB",
            description = "Empty ISO 9660 Level 2 project with optional Joliet long filenames and custom volume label.",
            category = DiscTemplateCategory.CD,
            defaultFileSystem = FileSystemConfig(
                preset = FileSystemPreset.ISO_9660_JOLIET,
                isoLevel = Iso9660Level.LEVEL_2,
                includeJoliet = true
            ),
            defaultCapacity = DiscCapacityConfig(
                mediaPreset = DiscMediaPreset.CD_R_700,
                totalSectors = DiscMediaPreset.CD_R_700.defaultSectors
            ),
            defaultVolumeLabel = "DATA_CD"
        ),
        DiscTemplateSpec(
            id = DiscTemplateId.BLANK_CD_ROM,
            title = "Blank CD-ROM",
            subtitle = "ISO 9660 L1/L2/L3 • 650 MB",
            description = "Classic CD-ROM layout supporting strict Level 1 (8.3), Level 2 (31 chars), or Level 3.",
            category = DiscTemplateCategory.CD,
            defaultFileSystem = FileSystemConfig(
                preset = FileSystemPreset.ISO_9660,
                isoLevel = Iso9660Level.LEVEL_1,
                includeJoliet = false
            ),
            defaultCapacity = DiscCapacityConfig(
                mediaPreset = DiscMediaPreset.CD_ROM_650,
                totalSectors = DiscMediaPreset.CD_ROM_650.defaultSectors
            ),
            defaultVolumeLabel = "CDROM_DISC"
        ),
        DiscTemplateSpec(
            id = DiscTemplateId.VCD_2_0,
            title = "Video CD (VCD 2.0)",
            subtitle = "Bundled VCD Archive • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Loads the bundled VCD starter archive (VCD/, EXT/, MPEGAV/, SEGMENT/, CDI/) with INFO.VCD & ENTRIES.VCD generation.",
            category = DiscTemplateCategory.CD,
            defaultFileSystem = FileSystemConfig(
                preset = FileSystemPreset.ISO_9660,
                isoLevel = Iso9660Level.LEVEL_1,
                includeJoliet = false,
                outputFormat = OutputImageFormat.BIN_CUE,
                sectorMode = SectorMode.MODE_2_FORM_2_2324
            ),
            defaultCapacity = DiscCapacityConfig(
                mediaPreset = DiscMediaPreset.CD_R_700,
                totalSectors = DiscMediaPreset.CD_R_700.defaultSectors,
                sectorMode = SectorMode.MODE_2_FORM_2_2324
            ),
            defaultVolumeLabel = "VIDEOCD_20",
            complianceNote = "Supported formats for VCD / Super Audio CD: .mpg, .mpeg, .dat, .avi, .m2v. Output Mode 2/XA BIN+CUE for hardware players.",
            supportsLegacyAutorunToggle = true
        ),
        DiscTemplateSpec(
            id = DiscTemplateId.SVCD,
            title = "Super Video CD / Super Audio CD",
            subtitle = "SVCD/ + MPEG2/ • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Super Video CD / Super Audio CD directory structure (SVCD/, MPEG2/, EXT/, SEGMENT/) prepared for video/audio stream imports.",
            category = DiscTemplateCategory.CD,
            defaultFileSystem = FileSystemConfig(
                preset = FileSystemPreset.ISO_9660,
                isoLevel = Iso9660Level.LEVEL_1,
                includeJoliet = false,
                outputFormat = OutputImageFormat.BIN_CUE,
                sectorMode = SectorMode.MODE_2_FORM_2_2324
            ),
            defaultCapacity = DiscCapacityConfig(
                mediaPreset = DiscMediaPreset.CD_R_700,
                totalSectors = DiscMediaPreset.CD_R_700.defaultSectors,
                sectorMode = SectorMode.MODE_2_FORM_2_2324
            ),
            defaultVolumeLabel = "SUPER_VCD",
            complianceNote = "Supported formats: .mpg, .mpeg, .dat, .avi, .m2v. Produces Mode 2/XA BIN+CUE sectors & editable .CUE sheet."
        ),
        DiscTemplateSpec(
            id = DiscTemplateId.AUDIO_CD,
            title = "Audio CD (CD-DA) Enhanced",
            subtitle = "Playable .BIN/.CUE/.CHD • CD+G Lyrics & CD-Extra",
            description = "Enhanced Red Book Audio CD creator with embedded CD+G R-W subchannel graphics, EXTRAS_DATA/CDG_LYRICS/ Session 2 files, CD-TEXT, and pregap control.",
            category = DiscTemplateCategory.CD,
            defaultFileSystem = FileSystemConfig(
                preset = FileSystemPreset.ISO_9660,
                isoLevel = Iso9660Level.LEVEL_1,
                includeJoliet = false,
                outputFormat = OutputImageFormat.BIN_CUE,
                sectorMode = SectorMode.AUDIO_2352
            ),
            defaultCapacity = DiscCapacityConfig(
                mediaPreset = DiscMediaPreset.CD_R_700,
                totalSectors = DiscMediaPreset.CD_R_700.defaultSectors,
                sectorMode = SectorMode.AUDIO_2352
            ),
            defaultVolumeLabel = "MY_ALBUM",
            complianceNote = "Enhanced Audio CD: supports 16-bit 44.1 kHz WAV and auto-converted MP3/AIFF/M4A/WMA/FLAC/OGG tracks, Red Book CD+G R-W subchannel lyrics (.lrc/.txt/.cdg), and Session 2 EXTRAS_DATA/CDG_LYRICS/."
        ),
        DiscTemplateSpec(
            id = DiscTemplateId.AUDIO_DATA_CD,
            title = "Audio / Data CD Project",
            subtitle = "Mixed-Mode CD • Track 01 Data + Tracks 02..N Audio (.BIN/.CUE)",
            description = "Mixed-Mode optical project combining Track 01 ISO 9660/Joliet DATA/ files & folders with Red Book AUDIO_TRACKS/ into a unified .BIN/.CUE image.",
            category = DiscTemplateCategory.CD,
            defaultFileSystem = FileSystemConfig(
                preset = FileSystemPreset.ISO_9660_JOLIET,
                isoLevel = Iso9660Level.LEVEL_2,
                includeJoliet = true,
                outputFormat = OutputImageFormat.BIN_CUE,
                sectorMode = SectorMode.MODE_1_2048
            ),
            defaultCapacity = DiscCapacityConfig(
                mediaPreset = DiscMediaPreset.CD_R_700,
                totalSectors = DiscMediaPreset.CD_R_700.defaultSectors
            ),
            defaultVolumeLabel = "MIXED_CD",
            complianceNote = "Mixed-Mode CD: Add data files/folders to DATA/ (Track 01) and music tracks to AUDIO_TRACKS/ (Tracks 02..N) to generate a compliant .BIN + .CUE image."
        ),

        // DVD Templates
        DiscTemplateSpec(
            id = DiscTemplateId.BLANK_DVD,
            title = "Blank DVD",
            subtitle = "UDF 2.01 / Bridge • 4.7 GB",
            description = "Empty UDF or ISO 9660/UDF Bridge DVD-5 layout with configurable disc capacity.",
            category = DiscTemplateCategory.DVD,
            defaultFileSystem = FileSystemConfig(
                preset = FileSystemPreset.UDF_ONLY,
                includeUdf = true,
                udfRevision = UdfRevision.REV_2_01
            ),
            defaultCapacity = DiscCapacityConfig(
                mediaPreset = DiscMediaPreset.DVD_5,
                totalSectors = DiscMediaPreset.DVD_5.defaultSectors
            ),
            defaultVolumeLabel = "BLANK_DVD"
        ),
        DiscTemplateSpec(
            id = DiscTemplateId.DVD_DATA_DISC,
            title = "DVD Data Disc",
            subtitle = "UDF 2.01 + ISO Bridge • 4.7 GB",
            description = "Universal DVD data disc with UDF 2.01 + ISO 9660 + Joliet compatibility.",
            category = DiscTemplateCategory.DVD,
            defaultFileSystem = FileSystemConfig(
                preset = FileSystemPreset.ISO_9660_JOLIET_UDF,
                isoLevel = Iso9660Level.LEVEL_3,
                includeJoliet = true,
                includeUdf = true,
                udfRevision = UdfRevision.REV_2_01
            ),
            defaultCapacity = DiscCapacityConfig(
                mediaPreset = DiscMediaPreset.DVD_5,
                totalSectors = DiscMediaPreset.DVD_5.defaultSectors
            ),
            defaultVolumeLabel = "DVD_DATA"
        ),
        DiscTemplateSpec(
            id = DiscTemplateId.DVD_VIDEO,
            title = "DVD-Video / DVD-Audio",
            subtitle = "VIDEO_TS + AUDIO_TS • .mpg/.mpeg/.vob/.m2v • UDF 1.02",
            description = "DVD-Video & DVD-Audio template with VIDEO_TS/ and AUDIO_TS/ on a UDF 1.02 + ISO 9660 Bridge filesystem.",
            category = DiscTemplateCategory.DVD,
            defaultFileSystem = FileSystemConfig(
                preset = FileSystemPreset.UDF_BRIDGE,
                isoLevel = Iso9660Level.LEVEL_1,
                includeJoliet = false,
                includeUdf = true,
                udfRevision = UdfRevision.REV_1_02
            ),
            defaultCapacity = DiscCapacityConfig(
                mediaPreset = DiscMediaPreset.DVD_5,
                totalSectors = DiscMediaPreset.DVD_5.defaultSectors
            ),
            defaultVolumeLabel = "DVD_VIDEO",
            complianceNote = "Supported DVD-Video / DVD-Audio formats: .mpg, .mpeg, .vob, .m2v (plus authored .ifo, .bup, .aob inside VIDEO_TS/ or AUDIO_TS/)."
        ),
        DiscTemplateSpec(
            id = DiscTemplateId.BOOTABLE_DVD,
            title = "Bootable DVD",
            subtitle = "El Torito + UDF Bridge • 4.7 GB",
            description = "Bootable DVD image with El Torito boot catalog configuration and ISO/UDF Bridge.",
            category = DiscTemplateCategory.DVD,
            defaultFileSystem = FileSystemConfig(
                preset = FileSystemPreset.ISO_9660_JOLIET_UDF,
                isoLevel = Iso9660Level.LEVEL_2,
                includeJoliet = true,
                includeUdf = true,
                udfRevision = UdfRevision.REV_1_02
            ),
            defaultCapacity = DiscCapacityConfig(
                mediaPreset = DiscMediaPreset.DVD_5,
                totalSectors = DiscMediaPreset.DVD_5.defaultSectors
            ),
            defaultVolumeLabel = "BOOT_DVD"
        ),

        // Special & High-Capacity Templates
        DiscTemplateSpec(
            id = DiscTemplateId.BOOTABLE_DATA_CD,
            title = "Bootable Data CD",
            subtitle = "El Torito + ISO 9660 • 700 MB",
            description = "Bootable 700 MB CD-R preset with El Torito boot catalog support.",
            category = DiscTemplateCategory.SPECIAL,
            defaultFileSystem = FileSystemConfig(
                preset = FileSystemPreset.ISO_9660_JOLIET,
                isoLevel = Iso9660Level.LEVEL_2,
                includeJoliet = true
            ),
            defaultCapacity = DiscCapacityConfig(
                mediaPreset = DiscMediaPreset.CD_R_700,
                totalSectors = DiscMediaPreset.CD_R_700.defaultSectors
            ),
            defaultVolumeLabel = "BOOT_CD"
        ),
        DiscTemplateSpec(
            id = DiscTemplateId.BOOTABLE_DATA_DVD,
            title = "Bootable Data DVD",
            subtitle = "El Torito + ISO/UDF • 8.5 GB",
            description = "Dual-layer DVD-9 bootable data image supporting large payloads and UEFI/BIOS boot images.",
            category = DiscTemplateCategory.SPECIAL,
            defaultFileSystem = FileSystemConfig(
                preset = FileSystemPreset.ISO_9660_JOLIET_UDF,
                isoLevel = Iso9660Level.LEVEL_3,
                includeJoliet = true,
                includeUdf = true,
                udfRevision = UdfRevision.REV_1_02
            ),
            defaultCapacity = DiscCapacityConfig(
                mediaPreset = DiscMediaPreset.DVD_9,
                totalSectors = DiscMediaPreset.DVD_9.defaultSectors
            ),
            defaultVolumeLabel = "BOOT_DVD9"
        ),
        DiscTemplateSpec(
            id = DiscTemplateId.MIXED_DATA_DISC,
            title = "Mixed Data Disc",
            subtitle = "ISO + Joliet + Rock Ridge + UDF",
            description = "Maximum cross-OS compatibility with Windows, macOS, and Linux POSIX metadata.",
            category = DiscTemplateCategory.SPECIAL,
            defaultFileSystem = FileSystemConfig(
                preset = FileSystemPreset.ISO_9660_JOLIET_UDF,
                isoLevel = Iso9660Level.LEVEL_3,
                includeJoliet = true,
                includeRockRidge = true,
                includeUdf = true,
                udfRevision = UdfRevision.REV_2_01
            ),
            defaultCapacity = DiscCapacityConfig(
                mediaPreset = DiscMediaPreset.DVD_5,
                totalSectors = DiscMediaPreset.DVD_5.defaultSectors
            ),
            defaultVolumeLabel = "MIXED_DATA"
        ),
        DiscTemplateSpec(
            id = DiscTemplateId.SOFTWARE_INSTALL_DISC,
            title = "Software Installation Disc",
            subtitle = "SETUP/ + DOCS/ + REDIST/",
            description = "Structured installer layout with SETUP/, DOCS/, and REDIST/ folders ready for binaries.",
            category = DiscTemplateCategory.SPECIAL,
            defaultFileSystem = FileSystemConfig(
                preset = FileSystemPreset.ISO_9660_JOLIET_UDF,
                isoLevel = Iso9660Level.LEVEL_2,
                includeJoliet = true,
                includeUdf = true,
                udfRevision = UdfRevision.REV_1_50
            ),
            defaultCapacity = DiscCapacityConfig(
                mediaPreset = DiscMediaPreset.CD_R_700,
                totalSectors = DiscMediaPreset.CD_R_700.defaultSectors
            ),
            defaultVolumeLabel = "SOFTWARE_SETUP"
        ),
        DiscTemplateSpec(
            id = DiscTemplateId.RECOVERY_DISC,
            title = "Recovery Disc",
            subtitle = "BOOT/ + RECOVERY/ + TOOLS/",
            description = "System recovery disc layout with EFI/BIOS boot structure and rescue utilities folders.",
            category = DiscTemplateCategory.SPECIAL,
            defaultFileSystem = FileSystemConfig(
                preset = FileSystemPreset.ISO_9660_JOLIET_UDF,
                isoLevel = Iso9660Level.LEVEL_2,
                includeJoliet = true,
                includeUdf = true,
                udfRevision = UdfRevision.REV_1_02
            ),
            defaultCapacity = DiscCapacityConfig(
                mediaPreset = DiscMediaPreset.DVD_5,
                totalSectors = DiscMediaPreset.DVD_5.defaultSectors
            ),
            defaultVolumeLabel = "RECOVERY_DISC"
        ),
        DiscTemplateSpec(
            id = DiscTemplateId.BLURAY_DATA_DISC,
            title = "Blu-ray Data Disc",
            subtitle = "UDF 2.50 • 25 GB BD-R",
            description = "High-capacity 25 GB Blu-ray data disc using UDF 2.50 Extended File Entries.",
            category = DiscTemplateCategory.SPECIAL,
            defaultFileSystem = FileSystemConfig(
                preset = FileSystemPreset.UDF_ONLY,
                includeUdf = true,
                udfRevision = UdfRevision.REV_2_50
            ),
            defaultCapacity = DiscCapacityConfig(
                mediaPreset = DiscMediaPreset.BLURAY_25,
                totalSectors = DiscMediaPreset.BLURAY_25.defaultSectors
            ),
            defaultVolumeLabel = "BLURAY_25GB"
        ),
        DiscTemplateSpec(
            id = DiscTemplateId.HD_DVD_DISC,
            title = "HD-DVD Data / Video Disc",
            subtitle = "UDF 2.50 • HVDVD_TS/ + ADV_OBJ/ • 15 GB",
            description = "High-Density DVD (HD-DVD 15 GB / 30 GB) layout using UDF 2.50 Extended File Entries with HVDVD_TS/ and ADV_OBJ/ folders.",
            category = DiscTemplateCategory.SPECIAL,
            defaultFileSystem = FileSystemConfig(
                preset = FileSystemPreset.UDF_ONLY,
                includeUdf = true,
                udfRevision = UdfRevision.REV_2_50
            ),
            defaultCapacity = DiscCapacityConfig(
                mediaPreset = DiscMediaPreset.HD_DVD_15,
                totalSectors = DiscMediaPreset.HD_DVD_15.defaultSectors
            ),
            defaultVolumeLabel = "HDDVD_DISC",
            complianceNote = "HD-DVD uses UDF 2.50 with HVDVD_TS/ (.evo, .ifo, .bup) and optional ADV_OBJ/ interactivity folders."
        )
    )

    fun instantiateTemplateRoot(
        context: Context?,
        templateId: DiscTemplateId,
        volumeLabel: String,
        preserveLegacyAutorun: Boolean
    ): DiscFolder {
        return when (templateId) {
            DiscTemplateId.VCD_2_0 -> VcdAuthoringEngine.loadVcdTemplateTree(
                context = requireNotNull(context) { "Android Context is required for VCD template" },
                volumeLabel = volumeLabel,
                preserveLegacyAutorunFiles = preserveLegacyAutorun
            )
            DiscTemplateId.SVCD -> folderTree("SVCD", "MPEG2", "EXT", "SEGMENT")
            DiscTemplateId.AUDIO_CD -> {
                val extrasId = "dir_${UUID.randomUUID()}"
                val cdgDirId = "dir_${UUID.randomUUID()}"
                DiscFolder(
                    id = "root",
                    name = "ROOT",
                    parentId = null,
                    children = listOf(
                        DiscFolder(
                            id = extrasId,
                            name = "EXTRAS_DATA",
                            parentId = "root",
                            children = listOf(
                                DiscFolder(
                                    id = cdgDirId,
                                    name = "CDG_LYRICS",
                                    parentId = extrasId
                                )
                            )
                        )
                    )
                )
            }
            DiscTemplateId.AUDIO_DATA_CD -> folderTree("AUDIO_TRACKS", "DATA")
            DiscTemplateId.DVD_VIDEO -> folderTree("VIDEO_TS", "AUDIO_TS")
            DiscTemplateId.BOOTABLE_DVD,
            DiscTemplateId.BOOTABLE_DATA_CD,
            DiscTemplateId.BOOTABLE_DATA_DVD -> folderTree("BOOT")
            DiscTemplateId.SOFTWARE_INSTALL_DISC -> folderTree("SETUP", "DOCS", "REDIST")
            DiscTemplateId.RECOVERY_DISC -> folderTree("BOOT", "RECOVERY", "TOOLS")
            DiscTemplateId.HD_DVD_DISC -> folderTree("HVDVD_TS", "ADV_OBJ")
            else -> DiscFolder(id = "root", name = "ROOT", parentId = null)
        }
    }

    private fun folderTree(vararg names: String): DiscFolder {
        return DiscFolder(
            id = "root",
            name = "ROOT",
            parentId = null,
            children = names.map { name ->
                DiscFolder(
                    id = "dir_${UUID.randomUUID()}",
                    name = name,
                    parentId = "root"
                )
            }
        )
    }
}

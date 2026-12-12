package com.example.model

import com.example.ui.viewmodel.AppDestination

internal val helpTopicsPart1: List<HelpTopic> = listOf(
    // Category 1: Getting Started & Workspace (01–08)
    HelpTopic(
        number = 1,
        id = "overview_architecture",
        category = HelpCategory.GETTING_STARTED,
        title = "DiscForge Overview & Core Workflow",
        summary = "Learn how DiscForge builds, inspects, converts, and verifies optical disc and disk images completely offline.",
        steps = listOf(
            "Start on the Home tab to review current project storage usage, inspect an opened disc image, or launch any specialized tool.",
            "Choose a Template or use the Author tab to add files, configure ISO 9660/Joliet/Rock Ridge/UDF filesystems, and attach boot images.",
            "Tap Create to stream your final .ISO, .BIN/.CUE, .CCD/.BIN, .TOC/.BIN, .MDF/.MDS, .NRG, .CSO, or .CHD image to device storage."
        ),
        proTip = "All sector pipelines stream directly through Android Storage Access Framework (SAF), so multi-gigabyte DVD and Blu-ray images never exhaust device RAM.",
        relatedDestination = AppDestination.DASHBOARD,
        tags = listOf("overview", "workflow", "offline", "saf", "quickstart")
    ),
    HelpTopic(
        number = 2,
        id = "dashboard_navigation",
        category = HelpCategory.GETTING_STARTED,
        title = "Navigating the Dashboard & Tool Grid",
        summary = "Understand the Home screen cards, bottom navigation bar, and quick shortcuts across all 16 destinations.",
        steps = listOf(
            "Use the bottom Navigation Bar (or side Navigation Rail on tablets) to switch between Home, Author, Explorer, Templates, and Settings.",
            "On Home, tap Open Workspace in the hero banner to jump straight into editing your current optical disc layout.",
            "Scroll to Tools to open Floppy Creator, CDs Converter, DiscUtils, Audio Converter Pro, Calculator Capacity, or Disc Details."
        ),
        proTip = "On tablets and landscape foldables, DiscForge automatically switches to a side Navigation Rail and wider multi-column tool grid.",
        relatedDestination = AppDestination.DASHBOARD,
        tags = listOf("dashboard", "home", "navigation", "tablet", "tools")
    ),
    HelpTopic(
        number = 3,
        id = "new_disc_project",
        category = HelpCategory.GETTING_STARTED,
        title = "Creating a New Optical Disc Project",
        summary = "Reset the workspace cleanly for a fresh CD, DVD, HD-DVD, or Blu-ray project.",
        steps = listOf(
            "Tap New Disc on the Dashboard or choose a preset layout from the Templates tab.",
            "Confirm whether you want to start blank or populate standard folders like VIDEO_TS, BOOT, or EXTRAS_DATA/CDG_LYRICS.",
            "Verify your target disc media preset (CD-R 700 MB, DVD-5, BD-R 25 GB) before importing large files."
        ),
        proTip = "Selecting a template automatically configures the ideal filesystem, sector mode, and default volume label for that optical format.",
        relatedDestination = AppDestination.TEMPLATES,
        tags = listOf("new", "project", "reset", "blank", "disc")
    ),
    HelpTopic(
        number = 4,
        id = "auto_save_project_state",
        category = HelpCategory.GETTING_STARTED,
        title = "Project Auto-Save & Session Persistence",
        summary = "Keep your authored folder tree, filesystem settings, and track metadata safe across app restarts.",
        steps = listOf(
            "DiscForge continuously saves your workspace tree, volume metadata, boot settings, and track lists locally as you edit.",
            "Reopen the app at any time to resume from your last active folder and filesystem configuration.",
            "To start completely fresh without previous items, use Clear All in the Author toolbar or pick a new template."
        ),
        proTip = "Because SAF file references are persisted via URI permissions, avoid moving or deleting original source files on external storage before building.",
        relatedDestination = AppDestination.AUTHOR,
        tags = listOf("save", "restore", "persistence", "uri", "session")
    ),
    HelpTopic(
        number = 5,
        id = "importing_files_folders",
        category = HelpCategory.GETTING_STARTED,
        title = "Importing Files & Folders via Android SAF",
        summary = "Add individual files, entire directory trees, or audio tracks into your optical disc workspace.",
        steps = listOf(
            "Open the Author tab and make sure you are inside the target folder shown in the breadcrumb bar.",
            "Tap Add Files to pick one or multiple files using Android's system document picker, or Add Folder to import a nested directory tree recursively.",
            "If an item with the same name already exists in the destination folder, choose Overwrite, Keep Both (Rename), Skip, or Cancel."
        ),
        proTip = "Use Apply to All in the conflict prompt when merging large folder trees containing dozens of duplicate filenames.",
        relatedDestination = AppDestination.AUTHOR,
        tags = listOf("import", "saf", "add files", "add folder", "conflict")
    ),
    HelpTopic(
        number = 6,
        id = "drag_drop_organization",
        category = HelpCategory.GETTING_STARTED,
        title = "Drag-and-Drop File & Folder Organization",
        summary = "Move files and subfolders effortlessly between directories or back to the ROOT disc level.",
        steps = listOf(
            "In the Author tab's Disc Content view, press and hold any file or folder row to start dragging.",
            "Drag the item over a destination folder card to highlight it, then release to move the item inside that folder.",
            "To move an item from a subfolder back to the top level, drop it onto the Root Optical Disc drop target bar."
        ),
        proTip = "Audio tracks in Audio CD mode can also be reordered cleanly using track move controls without breaking your CD+G lyrics associations.",
        relatedDestination = AppDestination.AUTHOR,
        tags = listOf("drag", "drop", "move", "organize", "folders", "root")
    ),
    HelpTopic(
        number = 7,
        id = "sorting_searching_breadcrumbs",
        category = HelpCategory.GETTING_STARTED,
        title = "Sorting, Searching & Breadcrumb Navigation",
        summary = "Locate files quickly inside large optical layouts using instant filters and path breadcrumbs.",
        steps = listOf(
            "Tap any folder segment in the top breadcrumb bar (ROOT > EXTRAS_DATA > CDG_LYRICS) to jump directly up the hierarchy.",
            "Use the search bar in Author or Explorer to filter visible entries by filename in real time.",
            "Toggle sort order by Name, Size, or File Type to audit large directories before writing."
        ),
        proTip = "Sorting only changes the workspace display; ISO 9660 and Joliet directory tables are automatically sorted in strict ASCII/UCS-2 specification order during build.",
        relatedDestination = AppDestination.AUTHOR,
        tags = listOf("sort", "search", "breadcrumbs", "filter", "navigate")
    ),
    HelpTopic(
        number = 8,
        id = "authoring_templates_presets",
        category = HelpCategory.GETTING_STARTED,
        title = "Using the 17 Built-in Disc Templates",
        summary = "Choose preconfigured CD, DVD, HD-DVD, and Blu-ray templates tailored to standard optical specs.",
        steps = listOf(
            "Open the Templates tab and filter by CD Templates, DVD Templates, or Boot & High-Capacity.",
            "Review each template's filesystem, sector mode, and default directory tree (e.g., VIDEO_TS, SVCD, BOOT, HVDVD_TS).",
            "Tap a template card to initialize your workspace with compliant folders and media capacity settings."
        ),
        proTip = "You can toggle Preserve Legacy VCD Files before applying Video CD 2.0 to keep or skip classic VCD companion files.",
        relatedDestination = AppDestination.TEMPLATES,
        tags = listOf("templates", "presets", "cd", "dvd", "bluray", "hddvd")
    ),

    // Category 2: Filesystems & Metadata (09–16)
    HelpTopic(
        number = 9,
        id = "iso9660_levels",
        category = HelpCategory.FILESYSTEMS,
        title = "ISO 9660 Level 1 (8.3 DOS) vs Level 2 vs Level 3",
        summary = "Select the right ECMA-119 ISO 9660 compliance level for vintage OSes, consoles, or modern large files.",
        steps = listOf(
            "Open Author -> Filesystem & Info tab and choose an ISO 9660 preset.",
            "Select Level 1 (8.3 DOS) for MS-DOS, early consoles, and legacy boot loaders requiring uppercase A-Z, 0-9, underscore names.",
            "Choose Level 2 for up to 31-character names, or Level 3 when storing files larger than 4 GB across multiple ISO extents."
        ),
        proTip = "Many vintage hardware players (VCD, PlayStation/Saturn data tracks, DOS CD-ROM drivers) strictly expect Level 1 filenames.",
        relatedDestination = AppDestination.AUTHOR,
        tags = listOf("iso9660", "level 1", "level 2", "level 3", "ecma-119", "8.3")
    ),
    HelpTopic(
        number = 10,
        id = "joliet_unicode",
        category = HelpCategory.FILESYSTEMS,
        title = "Joliet Unicode Extension (UCS-2BE 64-Char Names)",
        summary = "Preserve mixed-case, accented, Arabic, CJK, and long filenames up to 64 UTF-16 characters on Windows and macOS.",
        steps = listOf(
            "Pick ISO 9660 + Joliet or enable the Joliet toggle in Author -> Filesystem & Info.",
            "DiscForge writes a Supplementary Volume Descriptor (SVD) with UCS-2 Big Endian escape sequences alongside standard ISO 9660.",
            "Legacy systems still see safe 8.3 fallback names while modern OSes automatically mount the Unicode Joliet tree."
        ),
        proTip = "Joliet supports up to 64 Unicode characters per path component and keeps spaces and punctuation intact without modifying ISO Level 1 compatibility.",
        relatedDestination = AppDestination.AUTHOR,
        tags = listOf("joliet", "unicode", "ucs2", "svd", "long filenames")
    ),
    HelpTopic(
        number = 11,
        id = "rock_ridge_posix",
        category = HelpCategory.FILESYSTEMS,
        title = "Rock Ridge POSIX Extensions (SUSP/NM/PX/TF)",
        summary = "Embed POSIX permissions, long case-sensitive filenames, and high-precision timestamps for Linux and BSD systems.",
        steps = listOf(
            "In Author -> Filesystem & Info, enable Rock Ridge whenever targeting Linux Live CDs, Unix installers, or macOS/BSD.",
            "DiscForge writes SUSP Continuation Areas, NM (alternate long name), PX (POSIX mode/UID/GID), and TF timestamp entries.",
            "Combine ISO 9660 + Joliet + Rock Ridge for universal cross-platform readability across Windows and POSIX hosts."
        ),
        proTip = "Rock Ridge preserves exact Unix case sensitivity and long names without truncating extensions like .tar.gz or hidden dotfiles.",
        relatedDestination = AppDestination.AUTHOR,
        tags = listOf("rock ridge", "posix", "susp", "linux", "permissions")
    ),
    HelpTopic(
        number = 12,
        id = "udf_revisions",
        category = HelpCategory.FILESYSTEMS,
        title = "Universal Disk Format (UDF 1.02 to 2.60)",
        summary = "Configure ECMA-167 / OSTA UDF revisions for DVD-Video, large single files, HD-DVD, and Blu-ray media.",
        steps = listOf(
            "Choose UDF Only or an ISO+UDF Bridge preset in Filesystem & Info.",
            "Pick UDF 1.02 for DVD-Video (VIDEO_TS) compatibility, UDF 2.01 for modern DVD data discs, or UDF 2.50/2.60 for Blu-ray and HD-DVD.",
            "DiscForge writes Anchor Volume Descriptor Pointers, Metadata/Partition Maps, and File Entries with valid CRC-ITU-T checksums."
        ),
        proTip = "UDF 2.50+ uses Extended File Entries (Tag 266) and Metadata Partitions, which Blu-ray players and Windows 10/11 expect for BD-R images.",
        relatedDestination = AppDestination.AUTHOR,
        tags = listOf("udf", "1.02", "2.01", "2.50", "2.60", "ecma-167")
    ),
    HelpTopic(
        number = 13,
        id = "bridge_hybrid_presets",
        category = HelpCategory.FILESYSTEMS,
        title = "Choosing Bridge & Hybrid Filesystem Presets",
        summary = "Share file data extents cleanly between ISO 9660, Joliet, and UDF without doubling image size.",
        steps = listOf(
            "Select ISO 9660 + UDF Bridge or ISO 9660 + Joliet + UDF when a disc must work in both DVD players and desktop computers.",
            "DiscForge maps each file's physical LBA extent into both the ISO/Joliet directory records and the UDF File Entry.",
            "Check Capacity Usage to see the tiny metadata overhead added for dual descriptors."
        ),
        proTip = "UDF Bridge (UDF 1.02 + ISO 9660) is the standard format required by standalone DVD-Video players and console media readers.",
        relatedDestination = AppDestination.AUTHOR,
        tags = listOf("bridge", "hybrid", "udf bridge", "shared extents")
    ),
    HelpTopic(
        number = 14,
        id = "filename_compliance_scanner",
        category = HelpCategory.FILESYSTEMS,
        title = "Filename Compliance Scanner & Auto-Sanitizer",
        summary = "Detect illegal characters, deep directory nesting, or name collisions before building an image.",
        steps = listOf(
            "Open Author -> Filesystem & Info or inspect warnings displayed above the workspace list.",
            "Review flagged filenames that violate ISO 9660 Level 1/2 rules (such as spaces, symbols, or >8.3 lengths).",
            "Even if you keep original names for Joliet/UDF, DiscForge deterministically generates collision-free 8.3 ISO fallback names during build."
        ),
        proTip = "Keeping directory depth within 8 levels guarantees strict ECMA-119 compliance when Joliet or Rock Ridge is disabled.",
        relatedDestination = AppDestination.AUTHOR,
        tags = listOf("filename", "validator", "sanitize", "8.3", "warnings")
    ),
    HelpTopic(
        number = 15,
        id = "multi_extent_large_files",
        category = HelpCategory.FILESYSTEMS,
        title = "Multi-Extent Large Files (>4 GB ISO Level 3 & UDF)",
        summary = "Author Blu-ray, HD-DVD, and archive discs containing single files larger than 4 GiB.",
        steps = listOf(
            "Choose a DVD-9, HD-DVD, or Blu-ray capacity preset so the disc fits files exceeding 4 GiB.",
            "Select UDF 2.01/2.50 or ISO 9660 Level 3 in Filesystem & Info.",
            "DiscForge automatically splits >4 GiB file extents into sequential 4 GiB-aligned multi-extent directory records with the continuation flag."
        ),
        proTip = "ISO Level 1 and Level 2 are capped at 4 GiB minus 1 byte per file; always use Level 3 or UDF for large archives and MKV/WIM payloads.",
        relatedDestination = AppDestination.AUTHOR,
        tags = listOf("large files", "4gb", "multi-extent", "level 3", "bluray")
    ),
    HelpTopic(
        number = 16,
        id = "volume_metadata_ids",
        category = HelpCategory.FILESYSTEMS,
        title = "Volume Label, System ID & Publisher Metadata",
        summary = "Customize Primary Volume Descriptor identifiers shown when mounting your disc on any computer.",
        steps = listOf(
            "Open Author -> Filesystem & Info and locate the Volume Metadata fields.",
            "Enter a concise Volume Label (normalized cleanly for ISO 9660 and preserved in Joliet/UDF) plus optional System ID and Publisher ID.",
            "Check Capacity & Label settings if you also want to mirror the label from the Capacity screen."
        ),
        proTip = "Use uppercase letters, digits, and underscores for Volume Labels if your disc targets DOS, retro consoles, or BIOS boot scripts.",
        relatedDestination = AppDestination.AUTHOR,
        tags = listOf("volume label", "pvd", "metadata", "publisher", "system id")
    ),

    // Category 3: Bootable Discs & El Torito (17–24)
    HelpTopic(
        number = 17,
        id = "el_torito_basics",
        category = HelpCategory.BOOTABLE_DISCS,
        title = "El Torito Bootable Disc Basics",
        summary = "Turn any ISO or ISO+UDF disc into a BIOS or UEFI bootable optical image using El Torito descriptors.",
        steps = listOf(
            "Switch to the Boot & Output tab inside the Author screen and enable El Torito Bootable Image.",
            "Pick your primary boot binary (such as isolinux.bin, grub2 eltorito.img, efiboot.img, or a 1.44 MB DOS floppy .img).",
            "DiscForge automatically injects the Boot Record Volume Descriptor at Sector 17 and builds the Boot Catalog."
        ),
        proTip = "El Torito works across standard .ISO, .IMG, and Mode 1 BIN/CUE or CHD disc images.",
        relatedDestination = AppDestination.AUTHOR,
        tags = listOf("el torito", "bootable", "sector 17", "boot catalog")
    ),
    HelpTopic(
        number = 18,
        id = "bios_vs_uefi_boot",
        category = HelpCategory.BOOTABLE_DISCS,
        title = "Legacy x86 BIOS vs UEFI / EFI Boot Platforms",
        summary = "Choose the right El Torito Platform ID (0x00 x86 BIOS or 0xEF EFI) for your target hardware or VM.",
        steps = listOf(
            "In Author -> Boot & Output, select 80x86 / Legacy BIOS for classic PCs, QEMU legacy BIOS, DOS, or ISOLINUX.",
            "Select UEFI / EFI when booting modern UEFI firmware or VMware/QEMU OVMF using a FAT-formatted EFI System Partition image (efiboot.img).",
            "Inspect your generated ISO in Explorer to confirm the platform code and Bootable flag."
        ),
        proTip = "UEFI firmware strictly expects No-Emulation mode pointing to a FAT12/FAT16/FAT32 ESP image containing /EFI/BOOT/BOOTX64.EFI.",
        relatedDestination = AppDestination.AUTHOR,
        tags = listOf("bios", "uefi", "efi", "0xef", "platform id")
    ),
    HelpTopic(
        number = 19,
        id = "no_emulation_boot",
        category = HelpCategory.BOOTABLE_DISCS,
        title = "No-Emulation Boot Images (ISOLINUX / GRUB / Windows)",
        summary = "Configure modern boot loaders that read directly from the optical disc via BIOS INT 13h extensions.",
        steps = listOf(
            "Enable El Torito in Author -> Boot & Output and set Emulation Type to No Emulation.",
            "Select your boot loader binary (e.g., isolinux.bin, cdboot.bin, or etfsboot.com).",
            "Adjust Sectors to Load (commonly 4 sectors = 2048 bytes for ISOLINUX, or 8 for Windows etfsboot.com)."
        ),
        proTip = "If your ISOLINUX image boots to a checksum error in QEMU or VirtualBox, enable Patch Boot Info Table.",
        relatedDestination = AppDestination.AUTHOR,
        tags = listOf("no emulation", "isolinux", "grub", "etfsboot", "windows")
    ),
    HelpTopic(
        number = 20,
        id = "floppy_hdd_boot_emulation",
        category = HelpCategory.BOOTABLE_DISCS,
        title = "Floppy & Hard Disk Boot Emulation Modes",
        summary = "Emulate a classic 1.2 MB, 1.44 MB, 2.88 MB floppy (drive A:) or hard disk image from a bootable CD.",
        steps = listOf(
            "Build a FAT12 floppy image in Floppy Creator (or import an existing .IMA/.IMG floppy image).",
            "Choose Attach to El Torito Boot directly from Floppy Creator, or pick 1.44 MB / 2.88 MB / 1.2 MB Floppy emulation in Boot & Output.",
            "When booted on legacy BIOS or PCem/DOSBox/QEMU, the disc mounts your floppy image as drive A:."
        ),
        proTip = "Floppy emulation automatically sets Sectors to Load to 1 (512-byte boot sector) as mandated by the El Torito 1.0 specification.",
        relatedDestination = AppDestination.FLOPPY_CREATOR,
        tags = listOf("floppy", "emulation", "1.44mb", "dos", "drive a")
    ),
    HelpTopic(
        number = 21,
        id = "load_segment_sectors",
        category = HelpCategory.BOOTABLE_DISCS,
        title = "Load Segment (0x07C0) & Boot Sector Count",
        summary = "Fine-tune the real-mode memory segment and 512-byte virtual sector count for custom boot loaders.",
        steps = listOf(
            "Keep Load Segment at 0x07C0 (standard 0000:7C00 entry address) unless your boot loader documentation specifies otherwise.",
            "Set Sectors to Load to the number of 512-byte blocks the BIOS should load into memory before jumping (e.g., 4 for 2048-byte ISOLINUX).",
            "Leave Sector Count at 1 when using Floppy or Hard Disk emulation."
        ),
        proTip = "Using hexadecimal 07C0 is standard for almost all x86 BIOS boot stubs; custom OS kernels sometimes specify 0x0000 as a shorthand for 0x07C0.",
        relatedDestination = AppDestination.AUTHOR,
        tags = listOf("load segment", "0x07c0", "sector count", "512 byte")
    ),
    HelpTopic(
        number = 22,
        id = "boot_info_table",
        category = HelpCategory.BOOTABLE_DISCS,
        title = "Boot Info Table (ISOLINUX / mkisofs Compatibility)",
        summary = "Patch the 56-byte Boot Information Table at offset 8 inside boot loader binaries automatically.",
        steps = listOf(
            "Enable Patch Boot Info Table in Author -> Boot & Output when using ISOLINUX or SYSLINUX-based CD boot images.",
            "During build, DiscForge injects the Primary Volume Descriptor LBA (16), boot file start LBA, exact byte length, and 32-bit additive checksum.",
            "Leave this disabled for Windows etfsboot.com, EFI images, or floppy emulation images."
        ),
        proTip = "Without Boot Info Table patching, ISOLINUX prints 'ISOLINUX: Image checksum error, sorry...' at boot.",
        relatedDestination = AppDestination.AUTHOR,
        tags = listOf("boot info table", "isolinux", "mkisofs", "checksum", "offset 8")
    ),
    HelpTopic(
        number = 23,
        id = "dual_bios_uefi_boot",
        category = HelpCategory.BOOTABLE_DISCS,
        title = "Dual BIOS + UEFI Hybrid Bootable Discs",
        summary = "Include both a legacy x86 BIOS boot entry and a secondary UEFI Section Header in one El Torito catalog.",
        steps = listOf(
            "Configure your primary x86 BIOS boot image (such as isolinux.bin or a DOS floppy image) in Author -> Boot & Output.",
            "Attach an optional Secondary EFI Boot Image (e.g., efiboot.img) in the Hybrid UEFI section below.",
            "DiscForge appends an El Torito Section Header (0x91) with Platform ID 0xEF so both legacy BIOS and UEFI systems can boot the same ISO."
        ),
        proTip = "Inspect the built image in Disc Details to verify both BIOS and UEFI boot entries appear cleanly in the catalog.",
        relatedDestination = AppDestination.AUTHOR,
        tags = listOf("dual boot", "hybrid", "bios", "uefi", "section header")
    ),
    HelpTopic(
        number = 24,
        id = "inspecting_boot_catalog",
        category = HelpCategory.BOOTABLE_DISCS,
        title = "Inspecting & Verifying Boot Catalogs",
        summary = "Audit your generated disc's El Torito catalog, boot LBA, platform ID, and Boot Info Table flag.",
        steps = listOf(
            "Open your generated .ISO in Explorer or tap Disc Details after building.",
            "Check the El Torito Boot Inspection section for Bootable status, Platform (BIOS or UEFI), Emulation mode, and Boot Image LBA.",
            "Confirm that the boot image byte size and checksum verification checks pass with zero warnings."
        ),
        proTip = "You can also enable Post-Write Verification in Settings to automatically validate Volume Descriptors and Boot Catalogs right after every build.",
        relatedDestination = AppDestination.PROPERTIES,
        tags = listOf("verify", "boot catalog", "inspect", "disc details")
    ),

    // Category 4: Audio CD, CD+G & CD-Extra (25–32)
    HelpTopic(
        number = 25,
        id = "red_book_audio_cd",
        category = HelpCategory.AUDIO_CD_CDG,
        title = "Red Book Audio CD (16-bit 44.1 kHz Stereo PCM)",
        summary = "Understand how DiscForge encodes 2352-byte audio frames at 75 frames per second for real players and emulators.",
        steps = listOf(
            "Pick the Audio CD (CD-DA) Enhanced template or set Sector Mode to CD-DA Audio (2352 B).",
            "Add your music tracks directly into the ROOT workspace (or AUDIO_TRACKS in Mixed-Mode CD).",
            "DiscForge decodes, resamples to 44,100 Hz 16-bit little-endian stereo PCM, and aligns each track cleanly to 2352-byte CD frames."
        ),
        proTip = "Each second of Red Book audio occupies exactly 75 sectors (176,400 bytes/sec), up to ~74–80 minutes on a standard CD-R.",
        relatedDestination = AppDestination.TEMPLATES,
        tags = listOf("red book", "cd-da", "pcm", "44100", "2352", "audio cd")
    ),
    HelpTopic(
        number = 26,
        id = "supported_audio_formats",
        category = HelpCategory.AUDIO_CD_CDG,
        title = "Supported Audio Track Formats & Auto-Conversion",
        summary = "Import WAV, MP3, FLAC, OGG, M4A/AAC, AIFF, or WMA tracks without converting them manually first.",
        steps = listOf(
            "In Author with Audio CD active, tap Add Audio Tracks to choose files in any supported audio format.",
            "DiscForge automatically decodes MP3, FLAC, OGG, M4A, AIFF, WMA, and non-44.1 kHz WAV files using Android MediaExtractor/MediaCodec during build.",
            "Preview any track in place or convert tracks beforehand with custom filters in Audio Converter Pro."
        ),
        proTip = "Notice how non-audio sidecars (.lrc, .txt, .cdg) inside EXTRAS_DATA/CDG_LYRICS/ are automatically excluded from the audio track list.",
        relatedDestination = AppDestination.AUTHOR,
        tags = listOf("mp3", "flac", "ogg", "m4a", "wav", "aiff", "wma")
    ),
    HelpTopic(
        number = 27,
        id = "track_reordering_pregap_flags",
        category = HelpCategory.AUDIO_CD_CDG,
        title = "Track Reordering, Index 00 Pregap & Subcode Flags",
        summary = "Control track sequence, 2-second silence pregaps, Pre-Emphasis (PRE), Copy Permitted (DCP), and 4CH flags.",
        steps = listOf(
            "Use the track ordering buttons in Audio CD mode to arrange Tracks 01..99 cleanly.",
            "Tap Track Metadata / CD+G on any track row to set Index 00 pregap pause frames (150 frames = 2.00 seconds).",
            "Toggle optional CUE subcode flags (PRE, DCP, 4CH) written into both the .CUE/.TOC sheet and Q-channel subcode control bits."
        ),
        proTip = "Keep Track 01 free of custom pregap overrides unless needed; Track 01's mandatory 2-second lead-in pause is automatically handled by CUE/CHD standards.",
        relatedDestination = AppDestination.AUTHOR,
        tags = listOf("pregap", "index 00", "flags", "pre", "dcp", "4ch", "reorder")
    ),
    HelpTopic(
        number = 28,
        id = "cd_text_metadata",
        category = HelpCategory.AUDIO_CD_CDG,
        title = "Editing CD-TEXT Metadata (Album, Performer, ISRC)",
        summary = "Embed album titles, track performers, songwriters, and ISRC codes into CUE sheets and CDRDAO TOC files.",
        steps = listOf(
            "Tap Album & Subcodes in the Author Audio CD toolbar to configure disc-wide Album Title, Album Performer, Songwriter, and UPC/EAN catalog.",
            "Open individual track metadata to assign per-track Title, Performer, and 12-character ISRC codes.",
            "DiscForge emits compliant TITLE, PERFORMER, CATALOG, and ISRC directives in your .CUE and .TOC descriptors."
        ),
        proTip = "CD-TEXT titles appear automatically in compatible car stereos, standalone CD players, and media players like foobar2000 or VLC.",
        relatedDestination = AppDestination.AUTHOR,
        tags = listOf("cd-text", "title", "performer", "isrc", "catalog", "upc")
    ),
    HelpTopic(
        number = 29,
        id = "cdg_lyrics_editor_import",
        category = HelpCategory.AUDIO_CD_CDG,
        title = "CD+G Graphics Lyrics Editor (.lrc & .txt Import)",
        summary = "Author karaoke graphics from timestamped .lrc lyrics or plain .txt lines directly inside each audio track.",
        steps = listOf(
            "Tap the Lyrics / CD+G icon on any audio track in the Author workspace to open the CD+G Graphics Lyrics Studio.",
            "Paste lyrics or tap Import .LRC / .TXT to load an existing lyric file from storage.",
            "For plain .txt lines without timestamps, DiscForge auto-spaces lines evenly across your track's duration, or you can fine-tune [mm:ss.xx] timestamps manually."
        ),
        proTip = "Enabling CD+G Lyrics on a track automatically activates both Red Book R-W subchannel graphics and synced .cdg/.lrc/.txt files inside EXTRAS_DATA/CDG_LYRICS/.",
        relatedDestination = AppDestination.AUTHOR,
        tags = listOf("cd+g", "cdg", "lyrics", "lrc", "txt", "karaoke")
    ),
    HelpTopic(
        number = 30,
        id = "cdg_palettes_preview",
        category = HelpCategory.AUDIO_CD_CDG,
        title = "Customizing CD+G Palettes, Borders & Live Preview",
        summary = "Preview real-time 300x216 karaoke graphics frames and customize color palettes before building.",
        steps = listOf(
            "Inside the CD+G Lyrics Studio dialog, pick a visual color scheme (Classic Blue, Midnight Neon, Amber Retro, Emerald, or Crimson).",
            "Use the timestamp scrubber or Play Preview to inspect rendered 12x6-pixel tile graphics at any point in the song.",
            "Export standalone .CDG or .LRC files anytime using the dialog's export buttons."
        ),
        proTip = "DiscForge repeats Load Color Table and Border Preset instructions cleanly after lead-in and every ~3 seconds so emulators never miss palette updates.",
        relatedDestination = AppDestination.AUTHOR,
        tags = listOf("palette", "preview", "300x216", "karaoke", "border", "tile")
    ),
    HelpTopic(
        number = 31,
        id = "rw_raw_subchannels",
        category = HelpCategory.AUDIO_CD_CDG,
        title = "Embedded RW_RAW Subchannels (2448-Byte BIN & CHD)",
        summary = "Understand how Red Book P-W 96-byte subcodes are interleaved into playable CD+G BIN/CUE, TOC/BIN, and CHD discs.",
        steps = listOf(
            "Whenever one or more tracks have CD+G lyrics enabled, choose BIN/CUE, TOC/BIN, or MAME CHD output format.",
            "DiscForge encodes 96-byte P-W subchannels per sector using IEC 60908 P-Q parity Reed-Solomon GF(64), 8-pack convolutional interleaving, and CRC-16 Q-channel timecodes.",
            "Your .CUE sheet marks CD+G tracks as TRACK xx CDG (2448 bytes/sector) while plain audio tracks stay TRACK xx AUDIO (2352 bytes/sector)."
        ),
        proTip = "Load the generated .CUE or .CHD in Sega Saturn, CD-i, RetroArch (Beetle Saturn / Mednafen), or VLC with CD+G support to see lyrics rendered on screen.",
        relatedDestination = AppDestination.AUTHOR,
        tags = listOf("rw_raw", "2448", "subchannel", "iec 60908", "saturn", "mednafen", "chd")
    ),
    HelpTopic(
        number = 32,
        id = "enhanced_cd_extra_session2",
        category = HelpCategory.AUDIO_CD_CDG,
        title = "Enhanced CD-Extra Session 2 & EXTRAS_DATA/CDG_LYRICS",
        summary = "Deliver computer-readable lyric files and bonus extras in Session 2 alongside Red Book audio tracks.",
        steps = listOf(
            "Use the Audio CD (CD-DA) Enhanced template or toggle Enhanced CD-Extra (Session 2) inside Album & Subcodes.",
            "Place any bonus computer files in EXTRAS_DATA/; generated .cdg, .lrc, and .txt files sync automatically into EXTRAS_DATA/CDG_LYRICS/.",
            "During build, DiscForge appends a 150-sector post-gap and writes a clean Mode 1 ISO 9660 + Joliet Session 2 track without duplicating files."
        ),
        proTip = "When opening an Enhanced CD BIN/CUE in DiscForge Explorer, you can both play/rip Session 1 audio tracks and browse/extract Session 2 CDG_LYRICS files.",
        relatedDestination = AppDestination.EXPLORER,
        tags = listOf("cd-extra", "session 2", "extras_data", "cdg_lyrics", "enhanced")
    )
)

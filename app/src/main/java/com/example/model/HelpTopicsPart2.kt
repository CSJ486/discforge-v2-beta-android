package com.example.model

import com.example.ui.viewmodel.AppDestination

internal val helpTopicsPart2: List<HelpTopic> = listOf(
    // Category 5: Mixed-Mode, VCD, DVD & BD Templates (33–40)
    HelpTopic(
        number = 33,
        id = "mixed_mode_audio_data",
        category = HelpCategory.MEDIA_TEMPLATES,
        title = "Mixed-Mode Audio / Data CD Layout (Track 01 + Audio)",
        summary = "Combine a PC/Mac data filesystem in Track 01 with playable Red Book music tracks in Tracks 02..N.",
        steps = listOf(
            "Select the Audio / Data CD Project template on the Templates tab.",
            "Place PC game files, manuals, or installers inside DATA/ (written as Track 01 Mode 1/2352) and music files inside AUDIO_TRACKS/ (Tracks 02..N).",
            "Build as BIN/CUE, TOC/BIN, or CHD so emulators and retro PCs see both the data disc and CD soundtrack."
        ),
        proTip = "Mixed-Mode CD differs from Enhanced CD-Extra: Mixed-Mode puts Data on Track 01 first, whereas CD-Extra puts Audio first and Data in Session 2.",
        relatedDestination = AppDestination.TEMPLATES,
        tags = listOf("mixed mode", "track 01", "data", "audio_tracks", "game cd")
    ),
    HelpTopic(
        number = 34,
        id = "vcd_2_0_authoring",
        category = HelpCategory.MEDIA_TEMPLATES,
        title = "Video CD (VCD 2.0) Structure & Starter Archive",
        summary = "Author White Book Video CD 2.0 BIN/CUE discs with compliant VCD/, MPEGAV/, EXT/, and CDI/ folders.",
        steps = listOf(
            "Choose Video CD (VCD 2.0) on the Templates tab to load the bundled starter directory tree.",
            "Import your MPEG-1 (.mpg, .mpeg, .dat) streams into MPEGAV/ or SEGMENT/.",
            "DiscForge generates INFO.VCD and ENTRIES.VCD control tables and outputs Mode 2/XA 2352-byte BIN+CUE sectors."
        ),
        proTip = "For strict VCD hardware players, encode MPEG-1 video at 352x240 (NTSC) or 352x288 (PAL) with 44.1 kHz MP2 stereo audio.",
        relatedDestination = AppDestination.TEMPLATES,
        tags = listOf("vcd", "video cd", "white book", "mpegav", "info.vcd", "entries.vcd")
    ),
    HelpTopic(
        number = 35,
        id = "svcd_authoring",
        category = HelpCategory.MEDIA_TEMPLATES,
        title = "Super Video CD (SVCD / MPEG2) Mode 2 XA Authoring",
        summary = "Prepare Super Video CD layouts with SVCD/, MPEG2/, EXT/, and SEGMENT/ folders in Mode 2 Form 2 format.",
        steps = listOf(
            "Apply the Super Video CD / Super Audio CD template from Templates.",
            "Import MPEG-2 program streams (.mpg, .mpeg, .m2v, .dat) into MPEG2/ and optional still menus into SEGMENT/.",
            "Export as BIN/CUE or CDRDAO TOC/BIN using Mode 2 Form 2 (2324-byte user payload inside 2352-byte raw frames)."
        ),
        proTip = "Keep ISO 9660 Level 1 enabled on SVCD and VCD builds so standalone DVD/VCD players can locate control files quickly.",
        relatedDestination = AppDestination.TEMPLATES,
        tags = listOf("svcd", "mpeg2", "mode 2", "xa", "2324")
    ),
    HelpTopic(
        number = 36,
        id = "dvd_video_bridge",
        category = HelpCategory.MEDIA_TEMPLATES,
        title = "DVD-Video (VIDEO_TS / AUDIO_TS) & UDF 1.02 Bridge",
        summary = "Package authored IFO, BUP, and VOB DVD-Video sets into compliant UDF 1.02 + ISO 9660 Bridge ISOs.",
        steps = listOf(
            "Select the DVD-Video template on Templates to create VIDEO_TS/ and AUDIO_TS/ folders.",
            "Import your VIDEO_TS.IFO, VIDEO_TS.BUP, VTS_01_0.IFO, and VTS_01_x.VOB files into VIDEO_TS/.",
            "Keep UDF Bridge (UDF 1.02 + ISO 9660) selected and set capacity to DVD-5 (4.7 GB) or DVD-9 (8.5 GB) before building your .ISO."
        ),
        proTip = "DVD-Video players require uppercase filenames inside VIDEO_TS/ and UDF 1.02 Revision 0x0102 for set-top compatibility.",
        relatedDestination = AppDestination.TEMPLATES,
        tags = listOf("dvd-video", "video_ts", "audio_ts", "vob", "ifo", "udf 1.02")
    ),
    HelpTopic(
        number = 37,
        id = "bluray_udf_250",
        category = HelpCategory.MEDIA_TEMPLATES,
        title = "Blu-ray BD-R (UDF 2.50 Extended File Entries)",
        summary = "Build 25 GB+ high-capacity BD-R data or BDMV backup discs using UDF 2.50 metadata partitions.",
        steps = listOf(
            "Choose Blu-ray Data Disc from the Templates tab (configured for 25 GB BD-R and UDF 2.50).",
            "Add your archives, disk backups, or BDMV/CERTIFICATE folders directly into ROOT.",
            "If you need >25 GB, adjust sectors on the Capacity screen before generating your .ISO image."
        ),
        proTip = "DiscForge writes real ECMA-167 Extended File Entries (Tag 266) and Metadata Partition Mirrors for UDF 2.50/2.60.",
        relatedDestination = AppDestination.TEMPLATES,
        tags = listOf("blu-ray", "bd-r", "udf 2.50", "25gb", "bdmv")
    ),
    HelpTopic(
        number = 38,
        id = "hddvd_authoring",
        category = HelpCategory.MEDIA_TEMPLATES,
        title = "HD-DVD (HVDVD_TS & ADV_OBJ) Authoring",
        summary = "Create 15 GB single-layer or 30 GB dual-layer HD-DVD UDF 2.50 disc images cleanly.",
        steps = listOf(
            "Select HD-DVD Data / Video Disc in Templates to generate HVDVD_TS/ and ADV_OBJ/ directories.",
            "Place .EVO, .IFO, and .BUP media files inside HVDVD_TS/ and interactive XML/manifest files in ADV_OBJ/.",
            "Pick HD-DVD 15 GB or HD-DVD 30 GB in Capacity before writing your .ISO."
        ),
        proTip = "HD-DVD uses UDF 2.50 just like Blu-ray; DiscForge automatically applies UDF Revision 0x0250 when using this template.",
        relatedDestination = AppDestination.TEMPLATES,
        tags = listOf("hd-dvd", "hvdvd_ts", "adv_obj", "15gb", "30gb", "evo")
    ),
    HelpTopic(
        number = 39,
        id = "sector_modes_explained",
        category = HelpCategory.MEDIA_TEMPLATES,
        title = "Mode 1 (2048 B) vs Mode 2 Form 1 & Form 2 (2324 B)",
        summary = "Understand physical sector framing, sync headers, EDC/ECC error correction, and payload sizes.",
        steps = listOf(
            "Use Mode 1 (2048 B) for standard data CDs, DVDs, and Blu-ray .ISO images with full EDC/ECC protection.",
            "Use Mode 2 Form 1 (2048 B inside 2352 B raw frames) for CD-ROM XA data tracks.",
            "Use Mode 2 Form 2 (2324 B inside 2352 B raw frames) for VCD/SVCD video streams where extra payload bandwidth trades off ECC bytes."
        ),
        proTip = "When exporting raw 2352-byte containers (BIN/CUE, CCD, MDF, CHD), DiscForge computes genuine 12-byte sync headers, MSF addresses, and Reed-Solomon P/Q ECC parity.",
        relatedDestination = AppDestination.CAPACITY,
        tags = listOf("mode 1", "mode 2", "2048", "2324", "2352", "ecc", "edc")
    ),
    HelpTopic(
        number = 40,
        id = "cue_sheet_editing",
        category = HelpCategory.MEDIA_TEMPLATES,
        title = "Direct CUE Sheet Editing & Custom Track Layouts",
        summary = "Inspect and hand-edit the generated .CUE descriptor before writing BIN/CUE optical images.",
        steps = listOf(
            "Set Output Format to BIN/CUE in Author -> Boot & Output, then tap Edit CUE.",
            "Review FILE, TRACK (AUDIO / CDG / MODE1/2352 / MODE2/2352), FLAGS, INDEX 00/01, and CD-TEXT lines.",
            "Save custom edits to override the auto-generated CUE sheet, or tap Reset to regenerate dynamically from your workspace."
        ),
        proTip = "Even if you customize CUE comments or track titles, keep TRACK numbers and FILE references aligned with your actual workspace tracks.",
        relatedDestination = AppDestination.AUTHOR,
        tags = listOf("cue", "edit cue", "index", "track", "custom")
    ),

    // Category 6: Containers & CDs Converter (41–48)
    HelpTopic(
        number = 41,
        id = "iso_vs_img_formats",
        category = HelpCategory.CONTAINERS_CONVERTER,
        title = "Standard ISO (.iso) vs Raw Optical Image (.img)",
        summary = "Know when to export a universal 2048-byte .ISO versus a raw sector .IMG dump.",
        steps = listOf(
            "Keep Output Format on Standard ISO (.iso) for data CDs, bootable installers, DVD-Video, HD-DVD, and Blu-ray images.",
            "Select Raw Optical IMG (.img) when a legacy burner or VM utility explicitly asks for a .img extension.",
            "Note that Audio CD and Mode 2/XA projects require multi-track raw containers like BIN/CUE, TOC/BIN, or CHD."
        ),
        proTip = ".ISO images always use 2048-byte logical sectors and cannot contain Red Book audio tracks or Mode 2 Form 2 streams.",
        relatedDestination = AppDestination.AUTHOR,
        tags = listOf("iso", "img", "output format", "2048")
    ),
    HelpTopic(
        number = 42,
        id = "bin_cue_multitrack",
        category = HelpCategory.CONTAINERS_CONVERTER,
        title = "BIN/CUE Multi-Track & Multi-BIN Cue Sheets",
        summary = "Understand single-BIN and multi-BIN CUE sheets across Audio CD, Mixed-Mode, and CD-Extra discs.",
        steps = listOf(
            "In Author -> Boot & Output, select BIN / CUE (.bin + .cue) and export both the .bin image and companion .cue file when prompted.",
            "Keep both files in the same folder with matching filenames so emulators and players resolve FILE references automatically.",
            "When opening third-party multi-BIN CUE sheets (Track 1.bin, Track 2.bin) in Explorer or Converter, use Auto-Match Folder or Locate Track BINs."
        ),
        proTip = "For Enhanced Audio CDs with CD+G, DiscForge writes 2448-byte CDG tracks and 2352-byte Session 2 Mode 1 tracks seamlessly into one unified .bin file.",
        relatedDestination = AppDestination.EXPLORER,
        tags = listOf("bin", "cue", "multi-bin", "multitrack")
    ),
    HelpTopic(
        number = 43,
        id = "ccd_toc_formats",
        category = HelpCategory.CONTAINERS_CONVERTER,
        title = "CloneCD (CCD/BIN) & Cdrdao (TOC/BIN) Formats",
        summary = "Author and convert optical images using CloneCD .ccd control files or cdrdao .toc descriptors.",
        steps = listOf(
            "Select CCD / BIN or TOC / BIN in Author -> Boot & Output or CDs Converter.",
            "CCD/BIN pairs raw 2352-byte sector images with structured [Entry] TOC tables compatible with CloneCD and retro emulators.",
            "TOC/BIN emits cdrdao-compatible TRACK AUDIO / RW_RAW, CD_TEXT, PREGAP, and DATAFILE offsets (including 2448-byte CD+G stride support)."
        ),
        proTip = "TOC/BIN is ideal for Linux cdrdao burning workflows and preserves CD-TEXT and CD+G RW_RAW subchannels cleanly.",
        relatedDestination = AppDestination.CONVERTER,
        tags = listOf("ccd", "clonecd", "toc", "cdrdao", "bin")
    ),
    HelpTopic(
        number = 44,
        id = "mdf_nrg_containers",
        category = HelpCategory.CONTAINERS_CONVERTER,
        title = "Alcohol 120% (MDF/MDS) & Nero (.nrg) Containers",
        summary = "Work with Alcohol 120% descriptor pairs and single-file Nero DAO/TAO (.nrg) disc containers.",
        steps = listOf(
            "Pick MDF / MDS (.mdf + .mds) when an archiving tool or emulator prefers Alcohol 120% track descriptors.",
            "Pick Nero Image (.nrg) to wrap ISO/UDF data tracks with a NER5 footer and DAOI/ETNF session tables in a single file.",
            "Use CDs Converter to unpack or convert existing .nrg or .mdf/.mds images back to standard .iso or .chd."
        ),
        proTip = "Nero .nrg stores session descriptors at the tail of the file using the NER5 signature, keeping sector 0–15 compatible with ISO 9660 readers.",
        relatedDestination = AppDestination.CONVERTER,
        tags = listOf("mdf", "mds", "nrg", "nero", "alcohol 120")
    ),
    HelpTopic(
        number = 45,
        id = "cso_and_chd_archives",
        category = HelpCategory.CONTAINERS_CONVERTER,
        title = "Compressed ISO (.cso) & MAME CHD (.chd) Creation",
        summary = "Save gigabytes of storage by compressing optical images into lossless .CSO or MAME .CHD v4/v5 containers.",
        steps = listOf(
            "Select Compressed ISO (.cso) for standard 2048-byte ISO archives with zlib block compression.",
            "Select MAME CHD (.chd) for CD-ROM, Audio CD, CD+G, Mixed-Mode, or DVD images with CHT2/CHGD track metadata.",
            "Open .CSO or .CHD files back in Explorer or CDs Converter anytime to browse files, rip audio, or decompress back to .ISO/.BIN."
        ),
        proTip = "DiscForge's CHD v5 codec handles 2448-byte CD+G subchannel frames natively, writing proper SUBTYPE:RW_RAW tags for Beetle Saturn and RetroArch.",
        relatedDestination = AppDestination.CONVERTER,
        tags = listOf("cso", "chd", "mame", "compress", "v5", "cht2")
    ),
    HelpTopic(
        number = 46,
        id = "cds_image_converter_overview",
        category = HelpCategory.CONTAINERS_CONVERTER,
        title = "CDs Image Converter & Format Transcoding",
        summary = "Convert between container formats or rebuild filesystems on existing disc images in a few taps.",
        steps = listOf(
            "Open CDs Converter from the Home screen and pick a source image (.iso, .bin, .img, .nrg, .cso, .chd, .mdf).",
            "For raw .BIN/.MDF images, optionally attach the companion .CUE, .CCD, .TOC, or .MDS sheet so multi-track geometry is detected accurately.",
            "Choose a target container or filesystem conversion mode, customize compression options, and tap Convert."
        ),
        proTip = "You can inspect either the source image or converted output directly in Explorer with one tap right from the Converter screen.",
        relatedDestination = AppDestination.CONVERTER,
        tags = listOf("converter", "transcode", "image converter", "cue")
    ),
    HelpTopic(
        number = 47,
        id = "converting_iso_bin_chd_fs",
        category = HelpCategory.CONTAINERS_CONVERTER,
        title = "Converting Between ISO, BIN/CUE, CHD, CSO & Filesystems",
        summary = "Upgrade an ISO 9660 image to Joliet, Rock Ridge, or UDF, or repack raw BIN/CUE discs into single-file CHD.",
        steps = listOf(
            "Load an existing .ISO in CDs Converter and choose Target Mode: ISO+Joliet, ISO+Rock Ridge, UDF, or ISO+UDF Bridge to rebuild its filesystem.",
            "Load a multi-track .BIN + .CUE and pick CHD (.chd) to archive all audio + data tracks with compression.",
            "Choose ISO (.iso) on any single-track Mode 1/2048 or Mode 2 Form 1 image to strip 2352-byte sync/ECC headers cleanly."
        ),
        proTip = "Audio CDs and multi-track discs cannot flatten to .ISO; use CHD, BIN/CUE, CCD/BIN, or TOC/BIN to preserve every audio track.",
        relatedDestination = AppDestination.CONVERTER,
        tags = listOf("convert", "chd", "udf", "joliet", "rock ridge", "strip")
    ),
    HelpTopic(
        number = 48,
        id = "post_write_verification_checksums",
        category = HelpCategory.CONTAINERS_CONVERTER,
        title = "Post-Write Integrity Verification & Hash Checksums",
        summary = "Ensure your generated optical images have valid Primary Volume Descriptors, El Torito catalogs, and exact hashes.",
        steps = listOf(
            "Enable Verify Image After Writing in Settings so DiscForge runs structural integrity checks right after building.",
            "After creating an .ISO or UDF image, tap Checksum Verification in the completion banner or Disc Details card.",
            "Compare the computed MD5 and SHA-256 digests against official release hashes or share them for archive verification."
        ),
        proTip = "MD5 and SHA-256 hashing streams files in 1 MB chunks, making verification fast and crash-free even on 4.7 GB+ DVD images.",
        relatedDestination = AppDestination.SETTINGS,
        tags = listOf("verify", "integrity", "md5", "sha-256", "checksum")
    ),

    // Category 7: Explorer, Ripper & DiscUtils (49–56)
    HelpTopic(
        number = 49,
        id = "opening_browsing_images",
        category = HelpCategory.EXPLORER_DISCUTILS,
        title = "Opening & Browsing Existing Optical Images",
        summary = "Inspect ISO 9660, Joliet, Rock Ridge, UDF, CSO, NRG, CHD, BIN/CUE, and MDF/MDS contents without extracting first.",
        steps = listOf(
            "Open the Explorer tab and tap Open Image (or Open CUE for .cue/.ccd/.toc/.mds descriptor sheets).",
            "DiscForge parses volume descriptors, file trees, timestamps, LBA extents, and audio tracks automatically.",
            "Tap any folder to drill down, or tap Edit in Author to import the opened image's entire tree into the authoring workspace."
        ),
        proTip = "You can also open .ISO/.CUE files directly from Android file managers via 'Open with DiscForge'.",
        relatedDestination = AppDestination.EXPLORER,
        tags = listOf("explorer", "open", "browse", "mount", "lba")
    ),
    HelpTopic(
        number = 50,
        id = "extracting_files_folders_zip",
        category = HelpCategory.EXPLORER_DISCUTILS,
        title = "Extracting Single Files, Folders & ZIP Archives",
        summary = "Unpack individual items, selected multi-file sets, entire folders, or full discs as clean folders or .ZIP archives.",
        steps = listOf(
            "Tap any file row in Explorer to extract that single file directly via Android's save picker.",
            "Use Select mode to check multiple files/folders and tap Extract Selected or Extract ZIP.",
            "Tap Extract All to unpack the entire filesystem into any SAF folder on internal storage or an SD card."
        ),
        proTip = "All long extractions run with live progress and a Cancel button so you stay in control during multi-gigabyte unzips.",
        relatedDestination = AppDestination.EXPLORER,
        tags = listOf("extract", "zip", "unzip", "folder", "select")
    ),
    HelpTopic(
        number = 51,
        id = "mounting_multifile_cue_bin",
        category = HelpCategory.EXPLORER_DISCUTILS,
        title = "Mounting Multi-File CUE + BIN Sets Together",
        summary = "Bind split Redump or Track-01/Track-02 .BIN files to their .CUE sheet effortlessly on Android SAF.",
        steps = listOf(
            "Tap Open CUE in Explorer and pick your .cue sheet.",
            "If the CUE references one or multiple external .bin files, tap Auto-Match Folder and select the directory containing the BIN files.",
            "Alternatively, tap Locate BIN on an individual track or Locate Multi-BINs to pick all track files in one batch."
        ),
        proTip = "Auto-Match Folder matches every FILE \"...\" entry case-insensitively in seconds—even for discs with 40+ split audio track BINs.",
        relatedDestination = AppDestination.EXPLORER,
        tags = listOf("multi-bin", "redump", "auto-match", "cue", "saf")
    ),
    HelpTopic(
        number = 52,
        id = "audio_cd_playback_preview",
        category = HelpCategory.EXPLORER_DISCUTILS,
        title = "Audio CD Track Preview & Playback Controls",
        summary = "Listen to Red Book PCM tracks inside BIN/CUE, CHD, TOC/BIN, and CCD/BIN images before ripping.",
        steps = listOf(
            "Open any Audio CD or Mixed-Mode disc in Explorer to reveal the Audio CD Tracks section.",
            "Tap Play on any track row to stream raw 44.1 kHz 16-bit PCM directly through Android AudioTrack.",
            "DiscForge automatically strips 96-byte CD+G RW_RAW subchannels on 2448-byte tracks so playback stays crystal clear."
        ),
        proTip = "When opening an Enhanced CD-Extra disc, Session 1 audio tracks and Session 2 ISO/Joliet files both appear cleanly in Explorer.",
        relatedDestination = AppDestination.EXPLORER,
        tags = listOf("preview", "play", "audio cd", "audiotrack", "playback")
    ),
    HelpTopic(
        number = 53,
        id = "ripping_audio_cds",
        category = HelpCategory.EXPLORER_DISCUTILS,
        title = "Ripping Audio CDs to WAV, FLAC, MP3, OGG & M3U",
        summary = "Extract lossless or compressed music tracks plus an optional M3U playlist from any mounted Audio CD image.",
        steps = listOf(
            "In Explorer's Audio CD Tracks panel, tap Rip on a single track or select multiple tracks to batch-rip.",
            "Pick WAV (16-bit PCM), FLAC (lossless compression), MP3, or OGG Vorbis, and optionally toggle Include M3U Playlist.",
            "Choose a destination folder (or ZIP archive) to save cleanly named, tagged track files."
        ),
        proTip = "Tracks marked with CD+G RW_RAW automatically strip subchannel bytes during ripping so your WAV/FLAC/MP3 output has zero static noise.",
        relatedDestination = AppDestination.EXPLORER,
        tags = listOf("rip", "wav", "flac", "mp3", "ogg", "m3u", "cd ripper")
    ),
    HelpTopic(
        number = 54,
        id = "disc_details_checksum_dialog",
        category = HelpCategory.EXPLORER_DISCUTILS,
        title = "Disc Details & MD5 / SHA-256 Checksum Dialog",
        summary = "Review volume descriptors, track maps, boot metadata, and calculate MD5 & SHA-256 hashes.",
        steps = listOf(
            "Open Disc Details from the Home tool grid or Explorer toolbar to view filesystems, PVD timestamps, block size, and track table.",
            "Tap Checksums (MD5 / SHA-256) on the Dashboard Disc Details card or inside the Disc Details screen.",
            "Copy either digest to your clipboard to verify ISO and UDF image integrity."
        ),
        proTip = "Right after authoring a new ISO or UDF image, you can launch the MD5 & SHA-256 dialog immediately from the Dashboard summary card.",
        relatedDestination = AppDestination.PROPERTIES,
        tags = listOf("disc details", "checksum", "md5", "sha-256", "properties")
    ),
    HelpTopic(
        number = 55,
        id = "discutils_partition_inspector",
        category = HelpCategory.EXPLORER_DISCUTILS,
        title = "DiscUtils Disk Inspector & Partition Table Viewer",
        summary = "Analyze MBR, GPT, VHD fixed-disk footers, VMDK headers, and FAT/NTFS/ext4/ISO signatures.",
        steps = listOf(
            "Launch DiscUtils from the Home screen Tools grid and open any raw .IMG, .VHD, .VMDK, .BIN, or .ISO file.",
            "Inspect the detected container type, CHS/LBA geometry, partition table entries (MBR/GPT), and detected filesystems.",
            "Export the 512-byte Sector 0 boot sector directly for bootloader inspection or recovery analysis."
        ),
        proTip = "DiscUtils detects Microsoft Connectix VHD footers automatically and displays virtual cylinder/head/sector geometry alongside partition LBAs.",
        relatedDestination = AppDestination.DISCUTILS,
        tags = listOf("discutils", "mbr", "gpt", "vhd", "vmdk", "partition")
    ),
    HelpTopic(
        number = 56,
        id = "discutils_hex_vhd_converter",
        category = HelpCategory.EXPLORER_DISCUTILS,
        title = "Hex Sector Inspector & Fixed VHD <-> Raw IMG Tools",
        summary = "Browse raw 512-byte sectors in hex+ASCII and convert seamlessly between Raw IMG and Virtual PC Fixed VHD.",
        steps = listOf(
            "Inside DiscUtils, enter any LBA sector number (or use Prev/Next arrows) to inspect the raw hex and ASCII dump.",
            "Tap Convert IMG -> Fixed VHD to append a valid Connectix 512-byte footer with checksum for Hyper-V, VirtualBox, or QEMU.",
            "Tap Convert VHD -> Raw IMG to strip the VHD footer into a clean raw disk image."
        ),
        proTip = "Check Sector 0 ending bytes 55 AA in the hex viewer to verify whether a disk or floppy image has a valid x86 boot signature.",
        relatedDestination = AppDestination.DISCUTILS,
        tags = listOf("hex", "sector", "lba", "vhd", "img", "55 aa")
    ),

    // Category 8: Audio Converter Pro, Capacity & Settings (57–64)
    HelpTopic(
        number = 57,
        id = "audio_converter_pro_overview",
        category = HelpCategory.PRO_TOOLS_SETTINGS,
        title = "Audio Converter Pro Overview & Real-Time Preview",
        summary = "Inspect audio stream metadata, preview playback smoothly with seek scrubbing, and prepare clean audio assets.",
        steps = listOf(
            "Open Audio Converter Pro from the Home Tools grid and tap Select Audio File to load MP3, WAV, FLAC, OGG, M4A, AIFF, or WMA audio.",
            "View detected codec, channels, sample rate, duration, and estimated output file size immediately.",
            "Press Play to audition your source audio using the real-time waveform/seek slider before exporting."
        ),
        proTip = "Preview playback works even on RAW PCM or uncommon WAV encodings because DiscForge decodes to PCM for reliable Android playback.",
        relatedDestination = AppDestination.AUDIO_CONVERTER_PRO,
        tags = listOf("audio converter pro", "preview", "play", "seek", "probe")
    ),
    HelpTopic(
        number = 58,
        id = "audio_pro_formats",
        category = HelpCategory.PRO_TOOLS_SETTINGS,
        title = "Transcoding to MP3, M4A, OGG, FLAC, WAV & Raw PCM",
        summary = "Convert audio files offline into six popular lossless and lossy formats using pure Kotlin & hardware codecs.",
        steps = listOf(
            "Choose your Output Format pill in Audio Converter Pro: WAV (16-bit/24-bit), FLAC, MP3, M4A (AAC), OGG (Vorbis), or RAW PCM.",
            "Toggle Stereo or Mono channel output and review the estimated file size card.",
            "Tap Convert & Save to stream the transcoded file to any location via SAF."
        ),
        proTip = "WAV 16-bit at 44,100 Hz Stereo matches Red Book CD-DA natively; FLAC gives lossless archiving at roughly half the size.",
        relatedDestination = AppDestination.AUDIO_CONVERTER_PRO,
        tags = listOf("mp3", "m4a", "ogg", "flac", "wav", "pcm", "transcode")
    ),
    HelpTopic(
        number = 59,
        id = "audio_pro_sample_rate_bitrate",
        category = HelpCategory.PRO_TOOLS_SETTINGS,
        title = "Customizing Sample Rate (All Formats) & Bitrate",
        summary = "Dial in exact sample rates from 8 kHz to 96 kHz across all formats, plus custom kbps bitrates for MP3, M4A & OGG.",
        steps = listOf(
            "Pick any Target Sample Rate preset (e.g., 22,050 Hz, 44,100 Hz, 48,000 Hz, 88,200 Hz, 96,000 Hz) or enter a custom Hz rate for any format.",
            "When MP3, M4A, or OGG is selected, adjust the custom Bitrate selector (64 kbps up to 320 kbps).",
            "Lossless formats (WAV, FLAC, RAW PCM) stay bit-exact without lossy bitrate compression."
        ),
        proTip = "If preparing files for CD-DA Audio authoring, convert at 44,100 Hz Stereo to avoid extra resampling during disc creation.",
        relatedDestination = AppDestination.AUDIO_CONVERTER_PRO,
        tags = listOf("sample rate", "bitrate", "44100", "48000", "320kbps", "hz")
    ),
    HelpTopic(
        number = 60,
        id = "send_audio_pro_to_cd",
        category = HelpCategory.PRO_TOOLS_SETTINGS,
        title = "Sending Tracks Directly from Audio Pro to Audio CD",
        summary = "Push prepared or converted audio files straight into your active Audio CD authoring project.",
        steps = listOf(
            "Once you have loaded or converted an audio file in Audio Converter Pro, tap Add to Audio CD Project.",
            "DiscForge automatically switches your workspace to Audio CD mode (if needed) and appends the track.",
            "Open Lyrics / CD+G on the newly added track to attach .lrc or .txt karaoke lyrics."
        ),
        proTip = "Using Add to Audio CD keeps your original SAF permissions intact without creating duplicate temporary copies.",
        relatedDestination = AppDestination.AUDIO_CONVERTER_PRO,
        tags = listOf("send to cd", "audio cd", "workflow", "add track")
    ),
    HelpTopic(
        number = 61,
        id = "capacity_calculator_tool",
        category = HelpCategory.PRO_TOOLS_SETTINGS,
        title = "Calculator Capacity & Media Preset Comparison",
        summary = "Calculate disc utilization across CD-R, Mini CD, DVD-5/9, HD-DVD, and Blu-ray media before authoring.",
        steps = listOf(
            "Launch Calculator Capacity from the Home Tools grid to compare your project's payload against optical media limits.",
            "Switch between CD (650/700 MB), DVD (4.7/8.5 GB), HD-DVD (15/30 GB), and BD-R (25 GB) presets to find the smallest disc that fits.",
            "Tap Apply Preset to Project to copy your chosen media capacity directly into your active workspace."
        ),
        proTip = "The calculator accounts for ISO 9660/Joliet/UDF filesystem overhead and Red Book 75-sector/sec audio duration automatically.",
        relatedDestination = AppDestination.CAPACITY_CALCULATOR,
        tags = listOf("capacity calculator", "cd-r", "dvd-5", "dvd-9", "bluray", "preset")
    ),
    HelpTopic(
        number = 62,
        id = "custom_sectors_overburn_compression",
        category = HelpCategory.PRO_TOOLS_SETTINGS,
        title = "Custom Sectors, Overburn Margin & Compression Estimator",
        summary = "Define exact custom sector counts, check overburn safety, and estimate .CSO or .CHD compressed output size.",
        steps = listOf(
            "Open Capacity Settings (or Calculator Capacity) and select a Custom preset to enter exact total sectors or target MB/GB.",
            "Toggle Full Capacity Padding if an emulator or burning tool requires a disc padded to full media length.",
            "Adjust or inspect the Compression Estimator on Capacity/Converter to preview likely space savings for .CSO and .CHD containers."
        ),
        proTip = "Standard 700 MB CD-R media holds 360,000 sectors (80 minutes of audio); pushing up to ~369,000 sectors is 82-minute overburn territory.",
        relatedDestination = AppDestination.CAPACITY,
        tags = listOf("custom sectors", "overburn", "padding", "compression", "estimate")
    ),
    HelpTopic(
        number = 63,
        id = "floppy_disk_creator",
        category = HelpCategory.PRO_TOOLS_SETTINGS,
        title = "Floppy Disk Creator (1.44 MB / 2.88 MB / 1.2 MB FAT12)",
        summary = "Build authentic FAT12 floppy .IMG files with optional DOS boot sector stubs for VMs or El Torito booting.",
        steps = listOf(
            "Open Floppy Creator from the Home Tools grid and choose 1.44 MB (3.5\" HD), 2.88 MB (3.5\" ED), or 1.2 MB (5.25\" HD).",
            "Add your DOS utilities, drivers, or BIOS flashers and customize the 11-char Volume Label and 8-char OEM Name.",
            "Tap Export Floppy .IMG to save a standalone disk image, or Attach to El Torito Boot to embed it into a bootable CD/DVD."
        ),
        proTip = "Enable the built-in Boot Sector Stub when creating bootable floppy disks so BIOSes recognize valid BPB geometry and 55 AA signature bytes.",
        relatedDestination = AppDestination.FLOPPY_CREATOR,
        tags = listOf("floppy", "fat12", "1.44mb", "2.88mb", "1.2mb", "oem", "boot stub")
    ),
    HelpTopic(
        number = 64,
        id = "themes_blur_dynamic_languages",
        category = HelpCategory.PRO_TOOLS_SETTINGS,
        title = "Themes, Translucent Blur, Dynamic Color & 26+ Languages",
        summary = "Personalize DiscForge's appearance with Light/Dark/System themes, Material 3 Dynamic Color, and 26+ languages.",
        steps = listOf(
            "Open the Settings tab and select System, Light, or Dark theme (with crisp high-contrast white typography on Dark surfaces).",
            "Toggle Dynamic Color Matching on Android 12+ to match accents to your wallpaper while keeping translucent blurred app bars smooth.",
            "Tap App Language and search among 26+ supported languages including English, Indonesian, Japanese, Arabic (RTL), French, German, Spanish, Korean, and more."
        ),
        proTip = "Right-to-left (RTL) languages such as Arabic automatically mirror navigation icons, breadcrumbs, and list layouts across the entire app.",
        relatedDestination = AppDestination.SETTINGS,
        tags = listOf("settings", "theme", "dark", "dynamic color", "language", "rtl", "blur")
    )
)

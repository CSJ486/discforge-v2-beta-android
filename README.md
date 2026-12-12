iOS Version is now Available (Now on Beta)

[https://github.com/CSJ486/DiscForge-iOS](https://github.com/CSJ486/DiscForge-iOS)

---

# **BETA** DiscForge **(V2)** — Native Android Optical Disc Authoring & ISO/UDF Creator

**DiscForge** is an offline-first native Android optical disc authoring tool built with Kotlin, Jetpack Compose (Material 3), Coroutines/Flow, and Android Storage Access Framework (SAF).

## Build use

This app was building using **Gemini 4 Hydrogen** from Google AI Studio.

## Architecture

- **UI Layer (`com.example.ui`)**: Material 3 adaptive screens (`NavigationBar` on phones, `NavigationRail` + two-pane folder tree on tablets), & drag-and-drop file addition, live capacity telemetry.
- **ViewModel (`com.example.ui.viewmodel`)**: `DiscForgeViewModel` coordinates immutable tree edits, streaming image builds, SAF extraction, and DataStore persistence.
- **Authoring & Reader Engines (`com.example.engine`)**:
  - `DiscImageWriterEngine`: Deterministic single-pass streaming sector writer supporting `.iso` (2048 B) and `.bin + .cue` (2352 B raw Mode 1 / Mode 2 XA).
  - `Iso9660DirectoryBuilder`: ECMA-119 Level 1/2/3 (multi-extent `> 4 GiB`), Joliet UCS-2BE, Rock Ridge SUSP/RRIP (`SP`, `PX`, `NM`, `TF`), and El Torito boot catalogs.
  - `UdfVolumeBuilder`: ECMA-167 / OSTA UDF 1.02, 1.50, 2.00, 2.01, 2.50, and 2.60 with VRS (`BEA01`, `NSR02`/`NSR03`, `TEA01`), AVDP, VDS, LVID, FSD, FIDs, File Entries (Tag 261), and Extended File Entries (Tag 266), including shared-extent Hybrid/Bridge mode.
  - `IsoImageReader`: Random-access streaming inspector & extractor supporting `.iso` and raw 2352-byte `.bin` images via `FileChannel` / SAF `ParcelFileDescriptor`, plus integrity verification.
  - `VcdAuthoringEngine`: Parses the bundled `assets/templates/vcd_template.zip` starter archive and generates `INFO.VCD` & `ENTRIES.VCD` control structures.

## Optical Format Support Matrix

| Format / Feature | Status | Notes |
| --- | --- | --- |
| ISO 9660 Level 1 / 2 / 3 (`> 4 GiB`) | **Implemented & Tested** | Pure Kotlin streaming ECMA-119 writer & reader |
| Joliet Extension (UCS-2BE, 64 chars) | **Implemented & Tested** | UTF-16BE Supplementary Volume Descriptor + path tables |
| Rock Ridge (`SUSP` / `NM` / `PX` / `TF`) | **Implemented & Tested** | POSIX attributes & UTF-8 long filenames |
| El Torito Bootable CD/DVD | **Implemented & Tested** | Validation Entry checksum + No Emulation / Floppy / HDD |
| UDF 1.02 / 1.50 / 2.00 / 2.01 / 2.50 / 2.60 | **Implemented & Tested** | Type 1 Partition + CRC-16-CCITT tags + Tag 261 / Tag 266 |
| Hybrid & Bridge (ISO + Joliet + UDF) | **Implemented & Tested** | Shared file data extents across ISO, Joliet, and UDF |
| Raw BIN + CUE (2352-byte sectors) | **Implemented & Tested** | Mode 1 & Mode 2 XA formatting + `.cue` generator |
| Video CD (VCD 2.0) & SVCD | **Partially Supported** | Bundled VCD starter ZIP + `INFO.VCD`/`ENTRIES.VCD`; requires external MPEG-1/MPEG-2 streams for hardware playback |
| DVD-Video (`VIDEO_TS` / `AUDIO_TS`) | **Partially Supported** | UDF 1.02 + ISO Bridge folder template; user must import genuine `.IFO`/`.BUP`/`.VOB` files |
| Direct Physical Burner Hardware | **Not Supported** | Android SDK does not provide raw SCSI/ATAPI optical drive access |

## Build & Test Instructions

```bash
# Assemble debug APK
gradle assembleDebug

# Run all JVM unit & Robolectric format verification tests
gradle :app:testDebugUnitTest
```

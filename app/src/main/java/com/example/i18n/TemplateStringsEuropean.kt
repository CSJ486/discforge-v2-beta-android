package com.example.i18n

import com.example.model.DiscTemplateId

val EnglishTemplateStrings = TemplatesStrings(
    categoryCd = "CD Templates",
    categoryDvd = "DVD Templates",
    categorySpecial = "Boot & High-Capacity",
    items = mapOf(
        DiscTemplateId.BLANK_DATA_CD to LocalizedTemplateText(
            title = "Blank Data CD",
            subtitle = "ISO 9660 + Joliet • 700 MB",
            description = "Empty ISO 9660 Level 2 project with optional Joliet long filenames and custom volume label."
        ),
        DiscTemplateId.BLANK_CD_ROM to LocalizedTemplateText(
            title = "Blank CD-ROM",
            subtitle = "ISO 9660 L1/L2/L3 • 650 MB",
            description = "Classic CD-ROM layout supporting strict Level 1 (8.3), Level 2 (31 chars), or Level 3."
        ),
        DiscTemplateId.VCD_2_0 to LocalizedTemplateText(
            title = "Video CD (VCD 2.0)",
            subtitle = "Bundled VCD Archive • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Loads the bundled VCD starter archive (VCD/, EXT/, MPEGAV/, SEGMENT/, CDI/) with INFO.VCD & ENTRIES.VCD generation.",
            complianceNote = "Supported formats for VCD / Super Audio CD: .mpg, .mpeg, .dat, .avi, .m2v. Output Mode 2/XA BIN+CUE for hardware players."
        ),
        DiscTemplateId.SVCD to LocalizedTemplateText(
            title = "Super Video CD / Super Audio CD",
            subtitle = "SVCD/ + MPEG2/ • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Super Video CD / Super Audio CD directory structure (SVCD/, MPEG2/, EXT/, SEGMENT/) prepared for video/audio stream imports.",
            complianceNote = "Supported formats: .mpg, .mpeg, .dat, .avi, .m2v. Produces Mode 2/XA BIN+CUE sectors & editable .CUE sheet."
        ),
        DiscTemplateId.AUDIO_CD to LocalizedTemplateText(
            title = "Audio CD (CD-DA) Enhanced",
            subtitle = "Playable .BIN/.CUE • CD-Extra Session 2 • Gapless & Subcodes",
            description = "Enhanced Red Book Audio CD creator outputting .BIN/.CUE with optional CD-Extra Session 2 data (EXTRAS_DATA/), extended CD-TEXT, gapless/2s pregap presets, and offline .wav/.mp3/.aiff/.m4a/.wma/.flac/.ogg conversion.",
            complianceNote = "Native 16-bit 44.1 kHz WAV (.wav) plus offline conversion from .mp3, .aiff/.aif, .m4a, .wma, .flac & .ogg. Supports CD-TEXT, ISRC, subcode flags, gapless/2s pregap presets, and optional Session 2 extras."
        ),
        DiscTemplateId.AUDIO_DATA_CD to LocalizedTemplateText(
            title = "Audio / Data CD Project",
            subtitle = "Mixed-Mode Track 01 Data + Track 02..N Audio • BIN/CUE",
            description = "Genuine Mixed-Mode CD builder: Track 01 stores files & folders from Add Files / Add Folder / New Folder (MODE1/2352), followed by CD-DA Audio tracks added via Add Audio Files.",
            complianceNote = "Track 01 writes an ISO 9660/Joliet data filesystem (MODE1/2352) followed by a 2-second pregap and 16-bit PCM audio tracks in .BIN + .CUE."
        ),
        DiscTemplateId.BLANK_DVD to LocalizedTemplateText(
            title = "Blank DVD",
            subtitle = "UDF 2.01 / Bridge • 4.7 GB",
            description = "Empty UDF or ISO 9660/UDF Bridge DVD-5 layout with configurable disc capacity."
        ),
        DiscTemplateId.DVD_DATA_DISC to LocalizedTemplateText(
            title = "DVD Data Disc",
            subtitle = "UDF 2.01 + ISO Bridge • 4.7 GB",
            description = "Universal DVD data disc with UDF 2.01 + ISO 9660 + Joliet compatibility."
        ),
        DiscTemplateId.DVD_VIDEO to LocalizedTemplateText(
            title = "DVD-Video / DVD-Audio",
            subtitle = "VIDEO_TS + AUDIO_TS • .mpg/.mpeg/.vob/.m2v • UDF 1.02",
            description = "DVD-Video & DVD-Audio template with VIDEO_TS/ and AUDIO_TS/ on a UDF 1.02 + ISO 9660 Bridge filesystem.",
            complianceNote = "Supported DVD-Video / DVD-Audio formats: .mpg, .mpeg, .vob, .m2v (plus authored .ifo, .bup, .aob inside VIDEO_TS/ or AUDIO_TS/)."
        ),
        DiscTemplateId.BOOTABLE_DVD to LocalizedTemplateText(
            title = "Bootable DVD",
            subtitle = "El Torito + UDF Bridge • 4.7 GB",
            description = "Bootable DVD image with El Torito boot catalog configuration and ISO/UDF Bridge."
        ),
        DiscTemplateId.BOOTABLE_DATA_CD to LocalizedTemplateText(
            title = "Bootable Data CD",
            subtitle = "El Torito + ISO 9660 • 700 MB",
            description = "Bootable 700 MB CD-R preset with El Torito boot catalog support."
        ),
        DiscTemplateId.BOOTABLE_DATA_DVD to LocalizedTemplateText(
            title = "Bootable Data DVD",
            subtitle = "El Torito + ISO/UDF • 8.5 GB",
            description = "Dual-layer DVD-9 bootable data image supporting large payloads and UEFI/BIOS boot images."
        ),
        DiscTemplateId.MIXED_DATA_DISC to LocalizedTemplateText(
            title = "Mixed Data Disc",
            subtitle = "ISO + Joliet + Rock Ridge + UDF",
            description = "Maximum cross-OS compatibility with Windows, macOS, and Linux POSIX metadata."
        ),
        DiscTemplateId.SOFTWARE_INSTALL_DISC to LocalizedTemplateText(
            title = "Software Installation Disc",
            subtitle = "SETUP/ + DOCS/ + REDIST/",
            description = "Structured installer layout with SETUP/, DOCS/, and REDIST/ folders ready for binaries."
        ),
        DiscTemplateId.RECOVERY_DISC to LocalizedTemplateText(
            title = "Recovery Disc",
            subtitle = "BOOT/ + RECOVERY/ + TOOLS/",
            description = "System recovery disc layout with EFI/BIOS boot structure and rescue utilities folders."
        ),
        DiscTemplateId.BLURAY_DATA_DISC to LocalizedTemplateText(
            title = "Blu-ray Data Disc",
            subtitle = "UDF 2.50 • 25 GB BD-R",
            description = "High-capacity 25 GB Blu-ray data disc using UDF 2.50 Extended File Entries."
        ),
        DiscTemplateId.HD_DVD_DISC to LocalizedTemplateText(
            title = "HD-DVD Disc",
            subtitle = "HVDVD_TS/ + ADV_OBJ/ • UDF 2.50 • 15 / 30 GB",
            description = "HD-DVD video/data disc layout (HVDVD_TS/ & ADV_OBJ/) formatted with UDF 2.50 (15 GB SL / 30 GB DL).",
            complianceNote = "HD-DVD uses UDF 2.50 volume structures. Populate HVDVD_TS/ (.EVO, .MAP, .IFO) and ADV_OBJ/ for interactive HD-DVD titles."
        )
    )
)

val GermanTemplateStrings = TemplatesStrings(
    categoryCd = "CD-Vorlagen",
    categoryDvd = "DVD-Vorlagen",
    categorySpecial = "Boot & Hohe Kapazität",
    items = mapOf(
        DiscTemplateId.BLANK_DATA_CD to LocalizedTemplateText(
            title = "Leere Daten-CD",
            subtitle = "ISO 9660 + Joliet • 700 MB",
            description = "Leeres ISO-9660-Level-2-Projekt mit optionalen langen Joliet-Dateinamen und eigener Volumebezeichnung."
        ),
        DiscTemplateId.BLANK_CD_ROM to LocalizedTemplateText(
            title = "Leere CD-ROM",
            subtitle = "ISO 9660 L1/L2/L3 • 650 MB",
            description = "Klassisches CD-ROM-Layout mit strengem Level 1 (8.3), Level 2 (31 Zeichen) oder Level 3."
        ),
        DiscTemplateId.VCD_2_0 to LocalizedTemplateText(
            title = "Video CD (VCD 2.0)",
            subtitle = "Integriertes VCD-Archiv • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Lädt das integrierte VCD-Starterarchiv (VCD/, EXT/, MPEGAV/, SEGMENT/, CDI/) inklusive INFO.VCD- und ENTRIES.VCD-Erstellung.",
            complianceNote = "Unterstützte Formate für VCD / Super Audio CD: .mpg, .mpeg, .dat, .avi, .m2v. Ausgabe als Mode 2/XA BIN+CUE für Hardware-Player."
        ),
        DiscTemplateId.SVCD to LocalizedTemplateText(
            title = "Super Video CD / Super Audio CD",
            subtitle = "SVCD/ + MPEG2/ • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Verzeichnisstruktur für Super Video CD / Super Audio CD (SVCD/, MPEG2/, EXT/, SEGMENT/) für Video- und Audiostreams.",
            complianceNote = "Unterstützte Formate: .mpg, .mpeg, .dat, .avi, .m2v. Erzeugt Mode-2/XA-BIN+CUE-Sektoren und eine bearbeitbare .CUE-Datei."
        ),
        DiscTemplateId.AUDIO_CD to LocalizedTemplateText(
            title = "Audio-CD (CD-DA) Erweitert",
            subtitle = "Abspielbares .BIN/.CUE • CD-Extra Session 2 • Gapless & Subcodes",
            description = "Erweiterter Red-Book-Audio-CD-Ersteller mit .BIN/.CUE-Ausgabe, optionaler CD-Extra-Datensession (EXTRAS_DATA/), erweitertem CD-TEXT, Gapless/2s-Pregap und Offline-Konvertierung aus .wav, .mp3, .aiff/.aif, .m4a, .wma, .flac & .ogg.",
            complianceNote = "Natives 16-Bit-44,1-kHz-WAV sowie Konvertierung aus .mp3, .aiff/.aif, .m4a, .wma, .flac & .ogg. Mit CD-TEXT, ISRC, Subcode-Flags, Pregap-Vorgaben und optionaler Session 2."
        ),
        DiscTemplateId.AUDIO_DATA_CD to LocalizedTemplateText(
            title = "Audio- / Daten-CD-Projekt",
            subtitle = "Mixed-Mode Track 01 Daten + Track 02..N Audio • BIN/CUE",
            description = "Echter Mixed-Mode-CD-Builder: Track 01 speichert Dateien & Ordner über Dateien/Ordner hinzufügen (MODE1/2352), gefolgt von CD-DA-Audiotracks über Audiodateien hinzufügen.",
            complianceNote = "Track 01 schreibt ein ISO-9660/Joliet-Dateisystem (MODE1/2352), gefolgt von 2 Sekunden Pause und 16-Bit-PCM-Audiotracks in .BIN + .CUE."
        ),
        DiscTemplateId.BLANK_DVD to LocalizedTemplateText(
            title = "Leere DVD",
            subtitle = "UDF 2.01 / Bridge • 4,7 GB",
            description = "Leeres UDF- oder ISO-9660/UDF-Bridge-DVD-5-Layout mit konfigurierbarer Disc-Kapazität."
        ),
        DiscTemplateId.DVD_DATA_DISC to LocalizedTemplateText(
            title = "DVD-Daten-Disc",
            subtitle = "UDF 2.01 + ISO Bridge • 4,7 GB",
            description = "Universelle DVD-Daten-Disc mit UDF-2.01-, ISO-9660- und Joliet-Kompatibilität."
        ),
        DiscTemplateId.DVD_VIDEO to LocalizedTemplateText(
            title = "DVD-Video / DVD-Audio",
            subtitle = "VIDEO_TS + AUDIO_TS • .mpg/.mpeg/.vob/.m2v • UDF 1.02",
            description = "DVD-Video- & DVD-Audio-Vorlage mit VIDEO_TS/ und AUDIO_TS/ auf einem UDF-1.02- + ISO-9660-Bridge-Dateisystem.",
            complianceNote = "Unterstützte DVD-Video-/DVD-Audio-Formate: .mpg, .mpeg, .vob, .m2v (sowie erstellte .ifo, .bup, .aob in VIDEO_TS/ oder AUDIO_TS/)."
        ),
        DiscTemplateId.BOOTABLE_DVD to LocalizedTemplateText(
            title = "Startfähige DVD",
            subtitle = "El Torito + UDF Bridge • 4,7 GB",
            description = "Bootfähiges DVD-Image mit El-Torito-Bootkatalog-Konfiguration und ISO/UDF Bridge."
        ),
        DiscTemplateId.BOOTABLE_DATA_CD to LocalizedTemplateText(
            title = "Startfähige Daten-CD",
            subtitle = "El Torito + ISO 9660 • 700 MB",
            description = "Bootfähige 700-MB-CD-R-Vorgabe mit El-Torito-Bootkatalog-Unterstützung."
        ),
        DiscTemplateId.BOOTABLE_DATA_DVD to LocalizedTemplateText(
            title = "Startfähige Daten-DVD",
            subtitle = "El Torito + ISO/UDF • 8,5 GB",
            description = "Bootfähiges Dual-Layer-DVD-9-Image für große Nutzdaten sowie UEFI-/BIOS-Boot-Images."
        ),
        DiscTemplateId.MIXED_DATA_DISC to LocalizedTemplateText(
            title = "Gemischte Daten-Disc",
            subtitle = "ISO + Joliet + Rock Ridge + UDF",
            description = "Maximale Betriebssystem-Kompatibilität für Windows, macOS und Linux-POSIX-Metadaten."
        ),
        DiscTemplateId.SOFTWARE_INSTALL_DISC to LocalizedTemplateText(
            title = "Software-Installations-Disc",
            subtitle = "SETUP/ + DOCS/ + REDIST/",
            description = "Strukturiertes Installer-Layout mit SETUP/-, DOCS/- und REDIST/-Ordnern für Programmpakete."
        ),
        DiscTemplateId.RECOVERY_DISC to LocalizedTemplateText(
            title = "Wiederherstellungs-Disc",
            subtitle = "BOOT/ + RECOVERY/ + TOOLS/",
            description = "System-Wiederherstellungs-Layout mit EFI/BIOS-Bootstruktur und Ordnern für Rettungstools."
        ),
        DiscTemplateId.BLURAY_DATA_DISC to LocalizedTemplateText(
            title = "Blu-ray-Daten-Disc",
            subtitle = "UDF 2.50 • 25 GB BD-R",
            description = "Große 25-GB-Blu-ray-Daten-Disc mit erweiterten UDF-2.50-Dateieinträgen."
        ),
        DiscTemplateId.HD_DVD_DISC to LocalizedTemplateText(
            title = "HD-DVD-Disc",
            subtitle = "HVDVD_TS/ + ADV_OBJ/ • UDF 2.50 • 15 / 30 GB",
            description = "HD-DVD-Video-/Daten-Layout (HVDVD_TS/ & ADV_OBJ/) mit UDF 2.50 (15 GB SL / 30 GB DL).",
            complianceNote = "HD-DVD nutzt UDF-2.50-Strukturen. Legen Sie .EVO-, .MAP- und .IFO-Dateien in HVDVD_TS/ und ADV_OBJ/ ab."
        )
    )
)

val FrenchTemplateStrings = TemplatesStrings(
    categoryCd = "Modèles CD",
    categoryDvd = "Modèles DVD",
    categorySpecial = "Démarrage & Haute capacité",
    items = mapOf(
        DiscTemplateId.BLANK_DATA_CD to LocalizedTemplateText(
            title = "CD de données vierge",
            subtitle = "ISO 9660 + Joliet • 700 Mo",
            description = "Projet ISO 9660 Niveau 2 vide avec noms longs Joliet et nom de volume personnalisé."
        ),
        DiscTemplateId.BLANK_CD_ROM to LocalizedTemplateText(
            title = "CD-ROM vierge",
            subtitle = "ISO 9660 N1/N2/N3 • 650 Mo",
            description = "Disposition CD-ROM classique compatible Niveau 1 (8.3), Niveau 2 (31 car.) ou Niveau 3."
        ),
        DiscTemplateId.VCD_2_0 to LocalizedTemplateText(
            title = "Video CD (VCD 2.0)",
            subtitle = "Archive VCD intégrée • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Charge l'archive VCD de démarrage (VCD/, EXT/, MPEGAV/, SEGMENT/, CDI/) avec génération INFO.VCD et ENTRIES.VCD.",
            complianceNote = "Formats pris en charge pour VCD / Super Audio CD : .mpg, .mpeg, .dat, .avi, .m2v. Sortie Mode 2/XA BIN+CUE pour lecteurs matériels."
        ),
        DiscTemplateId.SVCD to LocalizedTemplateText(
            title = "Super Video CD / Super Audio CD",
            subtitle = "SVCD/ + MPEG2/ • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Structure de dossiers Super Video CD / Super Audio CD (SVCD/, MPEG2/, EXT/, SEGMENT/) prête pour vos flux vidéo/audio.",
            complianceNote = "Formats pris en charge : .mpg, .mpeg, .dat, .avi, .m2v. Produit des secteurs Mode 2/XA BIN+CUE et un fichier .CUE éditable."
        ),
        DiscTemplateId.AUDIO_CD to LocalizedTemplateText(
            title = "CD Audio (CD-DA)",
            subtitle = ".BIN/.CUE lisible • WAV 16 bits & conversion MP3/AIFF/M4A/WMA",
            description = "Créateur de CD Audio Red Book exportant en .BIN/.CUE. Prise en charge native .wav 16 bits et conversion hors ligne depuis .mp3, .aiff/.aif, .m4a, .wma, .flac et .ogg.",
            complianceNote = "WAV natif 16 bits 44,1 kHz (.wav). Les autres formats audio sont convertis automatiquement en pistes WAV / PCM BIN+CUE. Inclut métadonnées, subcodes et éditeur .CUE."
        ),
        DiscTemplateId.AUDIO_DATA_CD to LocalizedTemplateText(
            title = "Projet CD Audio / Données",
            subtitle = "Pistes mixtes • Guide BIN/CUE",
            description = "Organise les dossiers AUDIO_TRACKS/ et DATA/ avec sortie brute BIN/CUE 2352 octets/secteur.",
            complianceNote = "Les fichiers .iso standard ne gèrent qu'une piste de données ; les CD Audio requièrent l'indexation BIN/CUE."
        ),
        DiscTemplateId.BLANK_DVD to LocalizedTemplateText(
            title = "DVD vierge",
            subtitle = "UDF 2.01 / Bridge • 4,7 Go",
            description = "Disposition DVD-5 vide en UDF ou ISO 9660/UDF Bridge avec capacité configurable."
        ),
        DiscTemplateId.DVD_DATA_DISC to LocalizedTemplateText(
            title = "DVD de données",
            subtitle = "UDF 2.01 + ISO Bridge • 4,7 Go",
            description = "Disque de données DVD universel compatible UDF 2.01 + ISO 9660 + Joliet."
        ),
        DiscTemplateId.DVD_VIDEO to LocalizedTemplateText(
            title = "DVD-Vidéo / DVD-Audio",
            subtitle = "VIDEO_TS + AUDIO_TS • .mpg/.mpeg/.vob/.m2v • UDF 1.02",
            description = "Modèle DVD-Vidéo & DVD-Audio avec dossiers VIDEO_TS/ et AUDIO_TS/ en UDF 1.02 + ISO 9660 Bridge.",
            complianceNote = "Formats DVD-Vidéo / DVD-Audio acceptés : .mpg, .mpeg, .vob, .m2v (et fichiers .ifo, .bup, .aob dans VIDEO_TS/ ou AUDIO_TS/)."
        ),
        DiscTemplateId.BOOTABLE_DVD to LocalizedTemplateText(
            title = "DVD amorçable",
            subtitle = "El Torito + UDF Bridge • 4,7 Go",
            description = "Image DVD amorçable avec catalogue de démarrage El Torito et pont ISO/UDF."
        ),
        DiscTemplateId.BOOTABLE_DATA_CD to LocalizedTemplateText(
            title = "CD de données amorçable",
            subtitle = "El Torito + ISO 9660 • 700 Mo",
            description = "Préréglage CD-R 700 Mo amorçable avec catalogue de démarrage El Torito."
        ),
        DiscTemplateId.BOOTABLE_DATA_DVD to LocalizedTemplateText(
            title = "DVD de données amorçable",
            subtitle = "El Torito + ISO/UDF • 8,5 Go",
            description = "Image DVD-9 double couche amorçable prenant en charge de gros volumes et les démarrages UEFI/BIOS."
        ),
        DiscTemplateId.MIXED_DATA_DISC to LocalizedTemplateText(
            title = "Disque de données mixtes",
            subtitle = "ISO + Joliet + Rock Ridge + UDF",
            description = "Compatibilité maximale multi-OS entre Windows, macOS et les métadonnées POSIX Linux."
        ),
        DiscTemplateId.SOFTWARE_INSTALL_DISC to LocalizedTemplateText(
            title = "Disque d'installation logicielle",
            subtitle = "SETUP/ + DOCS/ + REDIST/",
            description = "Structure d'installateur organisée avec les dossiers SETUP/, DOCS/ et REDIST/."
        ),
        DiscTemplateId.RECOVERY_DISC to LocalizedTemplateText(
            title = "Disque de récupération",
            subtitle = "BOOT/ + RECOVERY/ + TOOLS/",
            description = "Modèle de disque de dépannage système avec amorçage EFI/BIOS et dossiers d'outils."
        ),
        DiscTemplateId.BLURAY_DATA_DISC to LocalizedTemplateText(
            title = "Disque Blu-ray de données",
            subtitle = "UDF 2.50 • BD-R 25 Go",
            description = "Disque de données Blu-ray haute capacité 25 Go utilisant les entrées étendues UDF 2.50."
        ),
        DiscTemplateId.HD_DVD_DISC to LocalizedTemplateText(
            title = "Disque HD-DVD",
            subtitle = "HVDVD_TS/ + ADV_OBJ/ • UDF 2.50 • 15 / 30 Go",
            description = "Structure vidéo/données HD-DVD (HVDVD_TS/ et ADV_OBJ/) formatée en UDF 2.50 (15 Go SL / 30 Go DL).",
            complianceNote = "Le HD-DVD utilise UDF 2.50. Placez les fichiers .EVO, .MAP et .IFO dans HVDVD_TS/ et ADV_OBJ/."
        )
    )
)

val SpanishTemplateStrings = TemplatesStrings(
    categoryCd = "Plantillas CD",
    categoryDvd = "Plantillas DVD",
    categorySpecial = "Arranque y Alta capacidad",
    items = mapOf(
        DiscTemplateId.BLANK_DATA_CD to LocalizedTemplateText(
            title = "CD de datos vacío",
            subtitle = "ISO 9660 + Joliet • 700 MB",
            description = "Proyecto ISO 9660 Nivel 2 vacío con nombres largos Joliet opcionales y etiqueta de volumen."
        ),
        DiscTemplateId.BLANK_CD_ROM to LocalizedTemplateText(
            title = "CD-ROM vacío",
            subtitle = "ISO 9660 N1/N2/N3 • 650 MB",
            description = "Diseño clásico de CD-ROM compatible con Nivel 1 (8.3), Nivel 2 (31 car.) o Nivel 3."
        ),
        DiscTemplateId.VCD_2_0 to LocalizedTemplateText(
            title = "Video CD (VCD 2.0)",
            subtitle = "Archivo VCD incluido • Modo 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Carga el archivo inicial de VCD (VCD/, EXT/, MPEGAV/, SEGMENT/, CDI/) generando INFO.VCD y ENTRIES.VCD.",
            complianceNote = "Formatos admitidos para VCD / Super Audio CD: .mpg, .mpeg, .dat, .avi, .m2v. Salida Modo 2/XA BIN+CUE para reproductores."
        ),
        DiscTemplateId.SVCD to LocalizedTemplateText(
            title = "Super Video CD / Super Audio CD",
            subtitle = "SVCD/ + MPEG2/ • Modo 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Estructura de carpetas Super Video CD / Super Audio CD (SVCD/, MPEG2/, EXT/, SEGMENT/) lista para importar vídeo/audio.",
            complianceNote = "Formatos admitidos: .mpg, .mpeg, .dat, .avi, .m2v. Genera sectores Modo 2/XA BIN+CUE y hoja .CUE editable."
        ),
        DiscTemplateId.AUDIO_CD to LocalizedTemplateText(
            title = "Audio CD (CD-DA)",
            subtitle = ".BIN/.CUE reproducible • WAV 16-bit y conversión MP3/AIFF/M4A/WMA",
            description = "Creador de Audio CD Red Book con salida .BIN/.CUE. Soporte nativo .wav (16-bit) y conversión sin conexión de .mp3, .aiff/.aif, .m4a, .wma, .flac y .ogg.",
            complianceNote = "WAV nativo de 16-bit 44,1 kHz (.wav). Otros audios se convierten automáticamente a pistas WAV/PCM BIN+CUE. Incluye metadatos, subcódigos y editor .CUE."
        ),
        DiscTemplateId.AUDIO_DATA_CD to LocalizedTemplateText(
            title = "Proyecto CD Audio / Datos",
            subtitle = "Pistas mixtas • Guía BIN/CUE",
            description = "Organiza carpetas AUDIO_TRACKS/ y DATA/ con salida BIN/CUE en sectores crudos de 2352 bytes.",
            complianceNote = "Los archivos .iso estándar solo admiten una pista de datos; los Audio CD requieren índices BIN/CUE."
        ),
        DiscTemplateId.BLANK_DVD to LocalizedTemplateText(
            title = "DVD vacío",
            subtitle = "UDF 2.01 / Bridge • 4,7 GB",
            description = "Diseño DVD-5 vacío en UDF o ISO 9660/UDF Bridge con capacidad configurable."
        ),
        DiscTemplateId.DVD_DATA_DISC to LocalizedTemplateText(
            title = "DVD de datos",
            subtitle = "UDF 2.01 + ISO Bridge • 4,7 GB",
            description = "Disco de datos DVD universal compatible con UDF 2.01 + ISO 9660 + Joliet."
        ),
        DiscTemplateId.DVD_VIDEO to LocalizedTemplateText(
            title = "DVD-Video / DVD-Audio",
            subtitle = "VIDEO_TS + AUDIO_TS • .mpg/.mpeg/.vob/.m2v • UDF 1.02",
            description = "Plantilla DVD-Video y DVD-Audio con carpetas VIDEO_TS/ y AUDIO_TS/ en sistema UDF 1.02 + ISO 9660 Bridge.",
            complianceNote = "Formatos compatibles: .mpg, .mpeg, .vob, .m2v (además de .ifo, .bup, .aob en VIDEO_TS/ o AUDIO_TS/)."
        ),
        DiscTemplateId.BOOTABLE_DVD to LocalizedTemplateText(
            title = "DVD arrancable",
            subtitle = "El Torito + UDF Bridge • 4,7 GB",
            description = "Imagen DVD de arranque con catálogo El Torito y puente ISO/UDF."
        ),
        DiscTemplateId.BOOTABLE_DATA_CD to LocalizedTemplateText(
            title = "CD de datos arrancable",
            subtitle = "El Torito + ISO 9660 • 700 MB",
            description = "Preajuste CD-R de 700 MB arrancable con soporte de catálogo El Torito."
        ),
        DiscTemplateId.BOOTABLE_DATA_DVD to LocalizedTemplateText(
            title = "DVD de datos arrancable",
            subtitle = "El Torito + ISO/UDF • 8,5 GB",
            description = "Imagen DVD-9 doble capa de arranque para grandes archivos e imágenes UEFI/BIOS."
        ),
        DiscTemplateId.MIXED_DATA_DISC to LocalizedTemplateText(
            title = "Disco de datos mixtos",
            subtitle = "ISO + Joliet + Rock Ridge + UDF",
            description = "Máxima compatibilidad multiplataforma con metadatos de Windows, macOS y Linux POSIX."
        ),
        DiscTemplateId.SOFTWARE_INSTALL_DISC to LocalizedTemplateText(
            title = "Disco de instalación de software",
            subtitle = "SETUP/ + DOCS/ + REDIST/",
            description = "Diseño de instalador estructurado con carpetas SETUP/, DOCS/ y REDIST/."
        ),
        DiscTemplateId.RECOVERY_DISC to LocalizedTemplateText(
            title = "Disco de recuperación",
            subtitle = "BOOT/ + RECOVERY/ + TOOLS/",
            description = "Diseño de disco de rescate del sistema con estructura de arranque EFI/BIOS y utilidades."
        ),
        DiscTemplateId.BLURAY_DATA_DISC to LocalizedTemplateText(
            title = "Disco Blu-ray de datos",
            subtitle = "UDF 2.50 • 25 GB BD-R",
            description = "Disco Blu-ray de 25 GB de alta capacidad con entradas de archivo extendidas UDF 2.50."
        ),
        DiscTemplateId.HD_DVD_DISC to LocalizedTemplateText(
            title = "Disco HD-DVD",
            subtitle = "HVDVD_TS/ + ADV_OBJ/ • UDF 2.50 • 15 / 30 GB",
            description = "Diseño de vídeo/datos HD-DVD (HVDVD_TS/ y ADV_OBJ/) con UDF 2.50 (15 GB SL / 30 GB DL).",
            complianceNote = "HD-DVD usa UDF 2.50. Coloca archivos .EVO, .MAP e .IFO dentro de HVDVD_TS/ y ADV_OBJ/."
        )
    )
)

val PortugueseTemplateStrings = TemplatesStrings(
    categoryCd = "Modelos de CD",
    categoryDvd = "Modelos de DVD",
    categorySpecial = "Boot e Alta Capacidade",
    items = mapOf(
        DiscTemplateId.BLANK_DATA_CD to LocalizedTemplateText(
            title = "CD de Dados Vazio",
            subtitle = "ISO 9660 + Joliet • 700 MB",
            description = "Projeto ISO 9660 Nível 2 vazio com nomes longos Joliet e rótulo de volume personalizado."
        ),
        DiscTemplateId.BLANK_CD_ROM to LocalizedTemplateText(
            title = "CD-ROM Vazio",
            subtitle = "ISO 9660 N1/N2/N3 • 650 MB",
            description = "Layout clássico de CD-ROM compatível com Nível 1 (8.3), Nível 2 (31 car.) ou Nível 3."
        ),
        DiscTemplateId.VCD_2_0 to LocalizedTemplateText(
            title = "Video CD (VCD 2.0)",
            subtitle = "Arquivo VCD incluído • Modo 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Carrega o arquivo inicial VCD (VCD/, EXT/, MPEGAV/, SEGMENT/, CDI/) gerando INFO.VCD e ENTRIES.VCD.",
            complianceNote = "Formatos suportados para VCD / Super Audio CD: .mpg, .mpeg, .dat, .avi, .m2v. Saída Modo 2/XA BIN+CUE para players."
        ),
        DiscTemplateId.SVCD to LocalizedTemplateText(
            title = "Super Video CD / Super Audio CD",
            subtitle = "SVCD/ + MPEG2/ • Modo 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Estrutura de pastas Super Video CD / Super Audio CD (SVCD/, MPEG2/, EXT/, SEGMENT/) para streams de vídeo e áudio.",
            complianceNote = "Formatos suportados: .mpg, .mpeg, .dat, .avi, .m2v. Gera setores Modo 2/XA BIN+CUE e folha .CUE editável."
        ),
        DiscTemplateId.AUDIO_CD to LocalizedTemplateText(
            title = "Audio CD (CD-DA)",
            subtitle = ".BIN/.CUE reproduzível • WAV 16-bit e conversão MP3/AIFF/M4A/WMA",
            description = "Criador de Audio CD Red Book com saída .BIN/.CUE. Suporte nativo .wav (16-bit) e conversão offline de .mp3, .aiff/.aif, .m4a, .wma, .flac e .ogg.",
            complianceNote = "WAV nativo 16-bit 44,1 kHz (.wav). Outros formatos são convertidos para faixas WAV/PCM BIN+CUE. Inclui metadados, subcódigos e editor .CUE."
        ),
        DiscTemplateId.AUDIO_DATA_CD to LocalizedTemplateText(
            title = "Projeto CD Áudio / Dados",
            subtitle = "Faixas Mistas • Guia BIN/CUE",
            description = "Organiza pastas AUDIO_TRACKS/ e DATA/ com saída bruta BIN/CUE de 2352 bytes por setor.",
            complianceNote = "Arquivos .iso padrão representam apenas uma faixa de dados; Audio CDs requerem indexação BIN/CUE."
        ),
        DiscTemplateId.BLANK_DVD to LocalizedTemplateText(
            title = "DVD Vazio",
            subtitle = "UDF 2.01 / Bridge • 4,7 GB",
            description = "Layout DVD-5 vazio em UDF ou ISO 9660/UDF Bridge com capacidade configurável."
        ),
        DiscTemplateId.DVD_DATA_DISC to LocalizedTemplateText(
            title = "DVD de Dados",
            subtitle = "UDF 2.01 + ISO Bridge • 4,7 GB",
            description = "Disco de dados DVD universal com compatibilidade UDF 2.01 + ISO 9660 + Joliet."
        ),
        DiscTemplateId.DVD_VIDEO to LocalizedTemplateText(
            title = "DVD-Video / DVD-Audio",
            subtitle = "VIDEO_TS + AUDIO_TS • .mpg/.mpeg/.vob/.m2v • UDF 1.02",
            description = "Modelo DVD-Video & DVD-Audio com pastas VIDEO_TS/ e AUDIO_TS/ em UDF 1.02 + ISO 9660 Bridge.",
            complianceNote = "Formatos DVD-Video / DVD-Audio aceitos: .mpg, .mpeg, .vob, .m2v (e .ifo, .bup, .aob em VIDEO_TS/ ou AUDIO_TS/)."
        ),
        DiscTemplateId.BOOTABLE_DVD to LocalizedTemplateText(
            title = "DVD Inicializável",
            subtitle = "El Torito + UDF Bridge • 4,7 GB",
            description = "Imagem DVD inicializável com catálogo de boot El Torito e ponte ISO/UDF."
        ),
        DiscTemplateId.BOOTABLE_DATA_CD to LocalizedTemplateText(
            title = "CD de Dados Inicializável",
            subtitle = "El Torito + ISO 9660 • 700 MB",
            description = "Predefinição de CD-R de 700 MB inicializável com suporte ao catálogo El Torito."
        ),
        DiscTemplateId.BOOTABLE_DATA_DVD to LocalizedTemplateText(
            title = "DVD de Dados Inicializável",
            subtitle = "El Torito + ISO/UDF • 8,5 GB",
            description = "Imagem DVD-9 dupla camada inicializável para grandes arquivos e boot UEFI/BIOS."
        ),
        DiscTemplateId.MIXED_DATA_DISC to LocalizedTemplateText(
            title = "Disco de Dados Mistos",
            subtitle = "ISO + Joliet + Rock Ridge + UDF",
            description = "Máxima compatibilidade entre sistemas Windows, macOS e metadados POSIX do Linux."
        ),
        DiscTemplateId.SOFTWARE_INSTALL_DISC to LocalizedTemplateText(
            title = "Disco de Instalação de Software",
            subtitle = "SETUP/ + DOCS/ + REDIST/",
            description = "Layout estruturado de instalador com pastas SETUP/, DOCS/ e REDIST/."
        ),
        DiscTemplateId.RECOVERY_DISC to LocalizedTemplateText(
            title = "Disco de Recuperação",
            subtitle = "BOOT/ + RECOVERY/ + TOOLS/",
            description = "Layout de disco de recuperação do sistema com estrutura EFI/BIOS e utilitários."
        ),
        DiscTemplateId.BLURAY_DATA_DISC to LocalizedTemplateText(
            title = "Disco Blu-ray de Dados",
            subtitle = "UDF 2.50 • 25 GB BD-R",
            description = "Disco Blu-ray de alta capacidade de 25 GB com entradas de arquivo estendidas UDF 2.50."
        ),
        DiscTemplateId.HD_DVD_DISC to LocalizedTemplateText(
            title = "Disco HD-DVD",
            subtitle = "HVDVD_TS/ + ADV_OBJ/ • UDF 2.50 • 15 / 30 GB",
            description = "Estrutura HD-DVD de vídeo/dados (HVDVD_TS/ e ADV_OBJ/) formatada em UDF 2.50 (15 GB SL / 30 GB DL).",
            complianceNote = "O HD-DVD utiliza UDF 2.50. Adicione arquivos .EVO, .MAP e .IFO em HVDVD_TS/ e ADV_OBJ/."
        )
    )
)

val DutchTemplateStrings = TemplatesStrings(
    categoryCd = "CD-sjablonen",
    categoryDvd = "DVD-sjablonen",
    categorySpecial = "Boot & Hoge capaciteit",
    items = mapOf(
        DiscTemplateId.BLANK_DATA_CD to LocalizedTemplateText(
            title = "Lege gegevens-cd",
            subtitle = "ISO 9660 + Joliet • 700 MB",
            description = "Leeg ISO 9660 Level 2-project met optionele lange Joliet-bestandsnamen en aangepast volumelabel."
        ),
        DiscTemplateId.BLANK_CD_ROM to LocalizedTemplateText(
            title = "Lege cd-rom",
            subtitle = "ISO 9660 L1/L2/L3 • 650 MB",
            description = "Klassieke cd-rom-indeling met ondersteuning voor Level 1 (8.3), Level 2 (31 tekens) of Level 3."
        ),
        DiscTemplateId.VCD_2_0 to LocalizedTemplateText(
            title = "Video CD (VCD 2.0)",
            subtitle = "Ingebouwd VCD-archief • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Laadt het ingebouwde VCD-startarchief (VCD/, EXT/, MPEGAV/, SEGMENT/, CDI/) met INFO.VCD- en ENTRIES.VCD-generatie.",
            complianceNote = "Ondersteunde formaten voor VCD / Super Audio CD: .mpg, .mpeg, .dat, .avi, .m2v. Uitvoer Mode 2/XA BIN+CUE voor spelers."
        ),
        DiscTemplateId.SVCD to LocalizedTemplateText(
            title = "Super Video CD / Super Audio CD",
            subtitle = "SVCD/ + MPEG2/ • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Mapstructuur voor Super Video CD / Super Audio CD (SVCD/, MPEG2/, EXT/, SEGMENT/) gereed voor video-/audiostreams.",
            complianceNote = "Ondersteunde formaten: .mpg, .mpeg, .dat, .avi, .m2v. Maakt Mode 2/XA BIN+CUE-sectoren en een bewerkbaar .CUE-blad."
        ),
        DiscTemplateId.AUDIO_CD to LocalizedTemplateText(
            title = "Audio-cd (CD-DA)",
            subtitle = "Afspeelbare .BIN/.CUE • 16-bit WAV & MP3/AIFF/M4A/WMA-conversie",
            description = "Red Book Audio-cd-maker met .BIN/.CUE-uitvoer. Native 16-bit .wav-ondersteuning plus offline conversie van .mp3, .aiff/.aif, .m4a, .wma, .flac & .ogg.",
            complianceNote = "Native 16-bit 44,1 kHz WAV (.wav). Andere audio wordt automatisch omgezet naar 16-bit stereo WAV / PCM BIN+CUE-tracks. Met metadata-, subcode- & .CUE-editor."
        ),
        DiscTemplateId.AUDIO_DATA_CD to LocalizedTemplateText(
            title = "Audio- / Gegevens-cd-project",
            subtitle = "Gemengde tracks • BIN/CUE-gids",
            description = "Organiseert AUDIO_TRACKS/- en DATA/-mappen met ruwe 2352-byte BIN/CUE-sectoruitvoer.",
            complianceNote = "Standaard .iso-bestanden bevatten één datatrack; Audio-cd's vereisen BIN/CUE-trackindexering."
        ),
        DiscTemplateId.BLANK_DVD to LocalizedTemplateText(
            title = "Lege dvd",
            subtitle = "UDF 2.01 / Bridge • 4,7 GB",
            description = "Lege UDF- of ISO 9660/UDF Bridge DVD-5-indeling met instelbare schijfcapaciteit."
        ),
        DiscTemplateId.DVD_DATA_DISC to LocalizedTemplateText(
            title = "Dvd-gegevensschijf",
            subtitle = "UDF 2.01 + ISO Bridge • 4,7 GB",
            description = "Universele dvd-gegevensschijf met UDF 2.01 + ISO 9660 + Joliet-compatibiliteit."
        ),
        DiscTemplateId.DVD_VIDEO to LocalizedTemplateText(
            title = "Dvd-video / Dvd-audio",
            subtitle = "VIDEO_TS + AUDIO_TS • .mpg/.mpeg/.vob/.m2v • UDF 1.02",
            description = "Dvd-video- & dvd-audio-sjabloon met VIDEO_TS/ en AUDIO_TS/ op een UDF 1.02 + ISO 9660 Bridge-bestandssysteem.",
            complianceNote = "Ondersteunde formaten: .mpg, .mpeg, .vob, .m2v (plus .ifo, .bup, .aob in VIDEO_TS/ of AUDIO_TS/)."
        ),
        DiscTemplateId.BOOTABLE_DVD to LocalizedTemplateText(
            title = "Opstartbare dvd",
            subtitle = "El Torito + UDF Bridge • 4,7 GB",
            description = "Opstartbare dvd-image met El Torito-opstartcatalogus en ISO/UDF Bridge."
        ),
        DiscTemplateId.BOOTABLE_DATA_CD to LocalizedTemplateText(
            title = "Opstartbare gegevens-cd",
            subtitle = "El Torito + ISO 9660 • 700 MB",
            description = "Opstartbare 700 MB CD-R-voorinstelling met El Torito-opstartcatalogus."
        ),
        DiscTemplateId.BOOTABLE_DATA_DVD to LocalizedTemplateText(
            title = "Opstartbare gegevens-dvd",
            subtitle = "El Torito + ISO/UDF • 8,5 GB",
            description = "Dubbellaags DVD-9 opstartbare data-image voor grote bestanden en UEFI/BIOS-opstartimages."
        ),
        DiscTemplateId.MIXED_DATA_DISC to LocalizedTemplateText(
            title = "Gemengde gegevensschijf",
            subtitle = "ISO + Joliet + Rock Ridge + UDF",
            description = "Maximale compatibiliteit voor Windows, macOS en Linux POSIX-metadata."
        ),
        DiscTemplateId.SOFTWARE_INSTALL_DISC to LocalizedTemplateText(
            title = "Software-installatieschijf",
            subtitle = "SETUP/ + DOCS/ + REDIST/",
            description = "Gestructureerde installatie-indeling met mappen SETUP/, DOCS/ en REDIST/."
        ),
        DiscTemplateId.RECOVERY_DISC to LocalizedTemplateText(
            title = "Herstelschijf",
            subtitle = "BOOT/ + RECOVERY/ + TOOLS/",
            description = "Systeemherstelschijf met EFI/BIOS-opstartstructuur en mappen voor herstelhulpprogramma's."
        ),
        DiscTemplateId.BLURAY_DATA_DISC to LocalizedTemplateText(
            title = "Blu-ray gegevensschijf",
            subtitle = "UDF 2.50 • 25 GB BD-R",
            description = "25 GB Blu-ray gegevensschijf met hoge capaciteit via UDF 2.50 Extended File Entries."
        ),
        DiscTemplateId.HD_DVD_DISC to LocalizedTemplateText(
            title = "HD-DVD-schijf",
            subtitle = "HVDVD_TS/ + ADV_OBJ/ • UDF 2.50 • 15 / 30 GB",
            description = "HD-DVD video-/gegevensindeling (HVDVD_TS/ & ADV_OBJ/) met UDF 2.50 (15 GB SL / 30 GB DL).",
            complianceNote = "HD-DVD gebruikt UDF 2.50. Plaats .EVO-, .MAP- en .IFO-bestanden in HVDVD_TS/ en ADV_OBJ/."
        )
    )
)

val PolishTemplateStrings = TemplatesStrings(
    categoryCd = "Szablony CD",
    categoryDvd = "Szablony DVD",
    categorySpecial = "Rozruchowe i dużej pojemności",
    items = mapOf(
        DiscTemplateId.BLANK_DATA_CD to LocalizedTemplateText(
            title = "Pusta płyta CD z danymi",
            subtitle = "ISO 9660 + Joliet • 700 MB",
            description = "Pusty projekt ISO 9660 Poziom 2 z opcjonalnymi długimi nazwami Joliet i etykietą woluminu."
        ),
        DiscTemplateId.BLANK_CD_ROM to LocalizedTemplateText(
            title = "Pusty CD-ROM",
            subtitle = "ISO 9660 L1/L2/L3 • 650 MB",
            description = "Klasyczny układ CD-ROM obsługujący Poziom 1 (8.3), Poziom 2 (31 znaków) lub Poziom 3."
        ),
        DiscTemplateId.VCD_2_0 to LocalizedTemplateText(
            title = "Video CD (VCD 2.0)",
            subtitle = "Wbudowane archiwum VCD • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Wczytuje wbudowane archiwum startowe VCD (VCD/, EXT/, MPEGAV/, SEGMENT/, CDI/) z generowaniem INFO.VCD i ENTRIES.VCD.",
            complianceNote = "Obsługiwane formaty VCD / Super Audio CD: .mpg, .mpeg, .dat, .avi, .m2v. Zapis Mode 2/XA BIN+CUE dla odtwarzaczy."
        ),
        DiscTemplateId.SVCD to LocalizedTemplateText(
            title = "Super Video CD / Super Audio CD",
            subtitle = "SVCD/ + MPEG2/ • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Struktura folderów Super Video CD / Super Audio CD (SVCD/, MPEG2/, EXT/, SEGMENT/) gotowa na strumienie wideo/audio.",
            complianceNote = "Obsługiwane formaty: .mpg, .mpeg, .dat, .avi, .m2v. Tworzy sektory Mode 2/XA BIN+CUE oraz edytowalny arkusz .CUE."
        ),
        DiscTemplateId.AUDIO_CD to LocalizedTemplateText(
            title = "Audio CD (CD-DA)",
            subtitle = "Odtwarzalny .BIN/.CUE • WAV 16-bit i konwersja MP3/AIFF/M4A/WMA",
            description = "Kreator Audio CD Red Book zapisujący .BIN/.CUE. Natywne .wav (16-bit) oraz konwersja offline z .mp3, .aiff/.aif, .m4a, .wma, .flac i .ogg.",
            complianceNote = "Natywny 16-bit 44,1 kHz WAV (.wav). Inne formaty audio konwertują się automatycznie do ścieżek WAV/PCM BIN+CUE. Zawiera metadane, subkody i edytor .CUE."
        ),
        DiscTemplateId.AUDIO_DATA_CD to LocalizedTemplateText(
            title = "Projekt płyty Audio / Dane",
            subtitle = "Ścieżki mieszane • Przewodnik BIN/CUE",
            description = "Organizuje foldery AUDIO_TRACKS/ i DATA/ z surowym zapisem sektorów 2352 B w BIN/CUE.",
            complianceNote = "Standardowe pliki .iso przechowują jedną ścieżkę danych; płyty Audio CD wymagają indeksowania ścieżek BIN/CUE."
        ),
        DiscTemplateId.BLANK_DVD to LocalizedTemplateText(
            title = "Pusta płyta DVD",
            subtitle = "UDF 2.01 / Bridge • 4,7 GB",
            description = "Pusty układ DVD-5 w UDF lub ISO 9660/UDF Bridge z regulowaną pojemnością."
        ),
        DiscTemplateId.DVD_DATA_DISC to LocalizedTemplateText(
            title = "Płyta DVD z danymi",
            subtitle = "UDF 2.01 + ISO Bridge • 4,7 GB",
            description = "Uniwersalna płyta DVD z danymi ze zgodnością UDF 2.01 + ISO 9660 + Joliet."
        ),
        DiscTemplateId.DVD_VIDEO to LocalizedTemplateText(
            title = "DVD-Video / DVD-Audio",
            subtitle = "VIDEO_TS + AUDIO_TS • .mpg/.mpeg/.vob/.m2v • UDF 1.02",
            description = "Szablon DVD-Video i DVD-Audio z folderami VIDEO_TS/ oraz AUDIO_TS/ w systemie UDF 1.02 + ISO 9660 Bridge.",
            complianceNote = "Obsługiwane formaty DVD-Video / DVD-Audio: .mpg, .mpeg, .vob, .m2v (oraz .ifo, .bup, .aob w VIDEO_TS/ lub AUDIO_TS/)."
        ),
        DiscTemplateId.BOOTABLE_DVD to LocalizedTemplateText(
            title = "Rozruchowa płyta DVD",
            subtitle = "El Torito + UDF Bridge • 4,7 GB",
            description = "Rozruchowy obraz DVD z katalogiem startowym El Torito i mostem ISO/UDF."
        ),
        DiscTemplateId.BOOTABLE_DATA_CD to LocalizedTemplateText(
            title = "Rozruchowa płyta CD",
            subtitle = "El Torito + ISO 9660 • 700 MB",
            description = "Rozruchowy szablon CD-R 700 MB z obsługą katalogu startowego El Torito."
        ),
        DiscTemplateId.BOOTABLE_DATA_DVD to LocalizedTemplateText(
            title = "Rozruchowa płyta DVD (DL)",
            subtitle = "El Torito + ISO/UDF • 8,5 GB",
            description = "Dwuwarstwowy obraz rozruchowy DVD-9 obsługujący duże dane oraz obrazy UEFI/BIOS."
        ),
        DiscTemplateId.MIXED_DATA_DISC to LocalizedTemplateText(
            title = "Płyta mieszana z danymi",
            subtitle = "ISO + Joliet + Rock Ridge + UDF",
            description = "Maksymalna zgodność między systemami Windows, macOS oraz atrybutami POSIX w Linux."
        ),
        DiscTemplateId.SOFTWARE_INSTALL_DISC to LocalizedTemplateText(
            title = "Płyta instalacyjna programu",
            subtitle = "SETUP/ + DOCS/ + REDIST/",
            description = "Uporządkowany układ instalatora z folderami SETUP/, DOCS/ i REDIST/."
        ),
        DiscTemplateId.RECOVERY_DISC to LocalizedTemplateText(
            title = "Płyta ratunkowa",
            subtitle = "BOOT/ + RECOVERY/ + TOOLS/",
            description = "Układ dysku odzyskiwania systemu ze strukturą rozruchową EFI/BIOS i narzędziami."
        ),
        DiscTemplateId.BLURAY_DATA_DISC to LocalizedTemplateText(
            title = "Płyta Blu-ray z danymi",
            subtitle = "UDF 2.50 • 25 GB BD-R",
            description = "Pojemna płyta Blu-ray 25 GB z rozszerzonymi wpisami plików UDF 2.50."
        ),
        DiscTemplateId.HD_DVD_DISC to LocalizedTemplateText(
            title = "Płyta HD-DVD",
            subtitle = "HVDVD_TS/ + ADV_OBJ/ • UDF 2.50 • 15 / 30 GB",
            description = "Układ wideo/danych HD-DVD (HVDVD_TS/ i ADV_OBJ/) sformatowany w UDF 2.50 (15 GB SL / 30 GB DL).",
            complianceNote = "HD-DVD używa struktury UDF 2.50. Umieść pliki .EVO, .MAP i .IFO w HVDVD_TS/ oraz ADV_OBJ/."
        )
    )
)

val FinnishTemplateStrings = TemplatesStrings(
    categoryCd = "CD-mallit",
    categoryDvd = "DVD-mallit",
    categorySpecial = "Käynnistys ja suuri kapasiteetti",
    items = mapOf(
        DiscTemplateId.BLANK_DATA_CD to LocalizedTemplateText(
            title = "Tyhjä data-CD",
            subtitle = "ISO 9660 + Joliet • 700 Mt",
            description = "Tyhjä ISO 9660 Level 2 -projekti pitkillä Joliet-tiedostonimillä ja mukautetulla levyotsikolla."
        ),
        DiscTemplateId.BLANK_CD_ROM to LocalizedTemplateText(
            title = "Tyhjä CD-ROM",
            subtitle = "ISO 9660 L1/L2/L3 • 650 Mt",
            description = "Perinteinen CD-ROM-asettelu, joka tukee Level 1 (8.3), Level 2 (31 merkkiä) tai Level 3 -tasoa."
        ),
        DiscTemplateId.VCD_2_0 to LocalizedTemplateText(
            title = "Video CD (VCD 2.0)",
            subtitle = "Sisäinen VCD-arkisto • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Lataa valmiin VCD-aloitusarkiston (VCD/, EXT/, MPEGAV/, SEGMENT/, CDI/) ja luo INFO.VCD- sekä ENTRIES.VCD-tiedostot.",
            complianceNote = "Tuetut muodot VCD / Super Audio CD -levyille: .mpg, .mpeg, .dat, .avi, .m2v. Tallentaa Mode 2/XA BIN+CUE -muodossa laitteistoille."
        ),
        DiscTemplateId.SVCD to LocalizedTemplateText(
            title = "Super Video CD / Super Audio CD",
            subtitle = "SVCD/ + MPEG2/ • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Super Video CD / Super Audio CD -hakemistorakenne (SVCD/, MPEG2/, EXT/, SEGMENT/) video- ja äänivirroille.",
            complianceNote = "Tuetut muodot: .mpg, .mpeg, .dat, .avi, .m2v. Tuottaa Mode 2/XA BIN+CUE -sektorit ja muokattavan .CUE-tiedoston."
        ),
        DiscTemplateId.AUDIO_CD to LocalizedTemplateText(
            title = "Audio CD (CD-DA)",
            subtitle = "Toistettava .BIN/.CUE • 16-bit WAV & MP3/AIFF/M4A/WMA-muunnos",
            description = "Red Book Audio CD -luonti .BIN/.CUE-muodossa. Natiivi 16-bit .wav-tuki sekä offline-muunnos .mp3-, .aiff/.aif-, .m4a-, .wma-, .flac- ja .ogg-tiedostoista.",
            complianceNote = "Natiivi 16-bit 44,1 kHz WAV (.wav). Muut äänitiedostot muunnetaan automaattisesti 16-bit stereo WAV / PCM BIN+CUE -raidoiksi. Sisältää metatieto-, alikoodi- & .CUE-editorin."
        ),
        DiscTemplateId.AUDIO_DATA_CD to LocalizedTemplateText(
            title = "Audio- / Data-CD-projekti",
            subtitle = "Sekaraita • BIN/CUE-opas",
            description = "Järjestää AUDIO_TRACKS/- ja DATA/-kansiot raa'alla 2352 tavun BIN/CUE-sektoritulosteella.",
            complianceNote = "Tavalliset .iso-tiedostot sisältävät vain yhden dataradan; Audio CD vaatii BIN/CUE-raitaindeksoinnin."
        ),
        DiscTemplateId.BLANK_DVD to LocalizedTemplateText(
            title = "Tyhjä DVD",
            subtitle = "UDF 2.01 / Bridge • 4,7 Gt",
            description = "Tyhjä UDF- tai ISO 9660/UDF Bridge DVD-5 -asettelu säädettävällä kapasiteetilla."
        ),
        DiscTemplateId.DVD_DATA_DISC to LocalizedTemplateText(
            title = "DVD-datalevy",
            subtitle = "UDF 2.01 + ISO Bridge • 4,7 Gt",
            description = "Yleiskäyttöinen DVD-datalevy UDF 2.01 + ISO 9660 + Joliet -yhteensopivuudella."
        ),
        DiscTemplateId.DVD_VIDEO to LocalizedTemplateText(
            title = "DVD-Video / DVD-Audio",
            subtitle = "VIDEO_TS + AUDIO_TS • .mpg/.mpeg/.vob/.m2v • UDF 1.02",
            description = "DVD-Video- & DVD-Audio-malli VIDEO_TS/- ja AUDIO_TS/-kansioilla UDF 1.02 + ISO 9660 Bridge -tiedostojärjestelmässä.",
            complianceNote = "Tuetut DVD-Video / DVD-Audio -muodot: .mpg, .mpeg, .vob, .m2v (sekä .ifo, .bup, .aob VIDEO_TS/- tai AUDIO_TS/-kansiossa)."
        ),
        DiscTemplateId.BOOTABLE_DVD to LocalizedTemplateText(
            title = "Käynnistyvä DVD",
            subtitle = "El Torito + UDF Bridge • 4,7 Gt",
            description = "Käynnistyvä DVD-levykuva El Torito -käynnistysluettelolla ja ISO/UDF Bridge -tuella."
        ),
        DiscTemplateId.BOOTABLE_DATA_CD to LocalizedTemplateText(
            title = "Käynnistyvä data-CD",
            subtitle = "El Torito + ISO 9660 • 700 Mt",
            description = "Käynnistyvä 700 Mt CD-R -esiasetus El Torito -käynnistysluettelotuella."
        ),
        DiscTemplateId.BOOTABLE_DATA_DVD to LocalizedTemplateText(
            title = "Käynnistyvä data-DVD",
            subtitle = "El Torito + ISO/UDF • 8,5 Gt",
            description = "Kaksikerroksinen DVD-9-käynnistyslevy suurille tiedostoille ja UEFI/BIOS-käynnistyskuville."
        ),
        DiscTemplateId.MIXED_DATA_DISC to LocalizedTemplateText(
            title = "Yhdistelmädatalevy",
            subtitle = "ISO + Joliet + Rock Ridge + UDF",
            description = "Laajin yhteensopivuus Windowsin, macOS:n ja Linuxin POSIX-metatietojen välillä."
        ),
        DiscTemplateId.SOFTWARE_INSTALL_DISC to LocalizedTemplateText(
            title = "Ohjelmiston asennuslevy",
            subtitle = "SETUP/ + DOCS/ + REDIST/",
            description = "Jäsennelty asennuslevyn rakenne SETUP/-, DOCS/- ja REDIST/-kansioilla."
        ),
        DiscTemplateId.RECOVERY_DISC to LocalizedTemplateText(
            title = "Palautuslevy",
            subtitle = "BOOT/ + RECOVERY/ + TOOLS/",
            description = "Järjestelmän palautuslevyn rakenne EFI/BIOS-käynnistyksellä ja pelastustyökaluilla."
        ),
        DiscTemplateId.BLURAY_DATA_DISC to LocalizedTemplateText(
            title = "Blu-ray-datalevy",
            subtitle = "UDF 2.50 • 25 Gt BD-R",
            description = "Suurikapasiteettinen 25 Gt Blu-ray-datalevy UDF 2.50 Extended File Entries -tuella."
        ),
        DiscTemplateId.HD_DVD_DISC to LocalizedTemplateText(
            title = "HD-DVD-levy",
            subtitle = "HVDVD_TS/ + ADV_OBJ/ • UDF 2.50 • 15 / 30 Gt",
            description = "HD-DVD-video- ja datalevyn rakenne (HVDVD_TS/ & ADV_OBJ/) UDF 2.50 -muodossa (15 Gt SL / 30 Gt DL).",
            complianceNote = "HD-DVD käyttää UDF 2.50 -järjestelmää. Lisää .EVO-, .MAP- ja .IFO-tiedostot HVDVD_TS/- ja ADV_OBJ/-kansioihin."
        )
    )
)

val RussianTemplateStrings = TemplatesStrings(
    categoryCd = "Шаблоны CD",
    categoryDvd = "Шаблоны DVD",
    categorySpecial = "Загрузочные и большой ёмкости",
    items = mapOf(
        DiscTemplateId.BLANK_DATA_CD to LocalizedTemplateText(
            title = "Пустой CD с данными",
            subtitle = "ISO 9660 + Joliet • 700 МБ",
            description = "Пустой проект ISO 9660 Level 2 с длинными именами Joliet и пользовательской меткой тома."
        ),
        DiscTemplateId.BLANK_CD_ROM to LocalizedTemplateText(
            title = "Пустой CD-ROM",
            subtitle = "ISO 9660 L1/L2/L3 • 650 МБ",
            description = "Классическая структура CD-ROM с поддержкой Level 1 (8.3), Level 2 (31 символ) или Level 3."
        ),
        DiscTemplateId.VCD_2_0 to LocalizedTemplateText(
            title = "Video CD (VCD 2.0)",
            subtitle = "Встроенный архив VCD • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Загружает готовый архив VCD (VCD/, EXT/, MPEGAV/, SEGMENT/, CDI/) с генерацией INFO.VCD и ENTRIES.VCD.",
            complianceNote = "Поддерживаемые форматы для VCD / Super Audio CD: .mpg, .mpeg, .dat, .avi, .m2v. Вывод в Mode 2/XA BIN+CUE для плееров."
        ),
        DiscTemplateId.SVCD to LocalizedTemplateText(
            title = "Super Video CD / Super Audio CD",
            subtitle = "SVCD/ + MPEG2/ • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Структура папок Super Video CD / Super Audio CD (SVCD/, MPEG2/, EXT/, SEGMENT/) для видео- и аудиопотоков.",
            complianceNote = "Поддерживаемые форматы: .mpg, .mpeg, .dat, .avi, .m2v. Создаёт сектора Mode 2/XA BIN+CUE и редактируемый файл .CUE."
        ),
        DiscTemplateId.AUDIO_CD to LocalizedTemplateText(
            title = "Audio CD (CD-DA)",
            subtitle = "Воспроизводимый .BIN/.CUE • 16-бит WAV и конвертация MP3/AIFF/M4A/WMA",
            description = "Создание Audio CD стандарта Red Book в формате .BIN/.CUE. Поддержка 16-бит .wav и офлайн-конвертация .mp3, .aiff/.aif, .m4a, .wma, .flac и .ogg.",
            complianceNote = "Исходный 16-бит 44,1 кГц WAV (.wav). Другие форматы автоматически конвертируются в 16-бит стерео WAV / PCM BIN+CUE. Есть редактор метаданных, субкодов и .CUE."
        ),
        DiscTemplateId.AUDIO_DATA_CD to LocalizedTemplateText(
            title = "Проект Audio / Data CD",
            subtitle = "Смешанные дорожки • BIN/CUE",
            description = "Организует папки AUDIO_TRACKS/ и DATA/ с выводом необработанных секторов 2352 Б в BIN/CUE.",
            complianceNote = "Обычный .iso содержит одну дорожку данных; Audio CD требует индексации дорожек в BIN/CUE."
        ),
        DiscTemplateId.BLANK_DVD to LocalizedTemplateText(
            title = "Пустой DVD",
            subtitle = "UDF 2.01 / Bridge • 4,7 ГБ",
            description = "Пустой макет DVD-5 с UDF или мостом ISO 9660/UDF и настраиваемой ёмкостью."
        ),
        DiscTemplateId.DVD_DATA_DISC to LocalizedTemplateText(
            title = "DVD с данными",
            subtitle = "UDF 2.01 + ISO Bridge • 4,7 ГБ",
            description = "Универсальный DVD-диск с данными и совместимостью UDF 2.01 + ISO 9660 + Joliet."
        ),
        DiscTemplateId.DVD_VIDEO to LocalizedTemplateText(
            title = "DVD-Video / DVD-Audio",
            subtitle = "VIDEO_TS + AUDIO_TS • .mpg/.mpeg/.vob/.m2v • UDF 1.02",
            description = "Шаблон DVD-Video и DVD-Audio с папками VIDEO_TS/ и AUDIO_TS/ на базе UDF 1.02 + ISO 9660 Bridge.",
            complianceNote = "Поддерживаемые форматы DVD-Video / DVD-Audio: .mpg, .mpeg, .vob, .m2v (и .ifo, .bup, .aob в VIDEO_TS/ или AUDIO_TS/)."
        ),
        DiscTemplateId.BOOTABLE_DVD to LocalizedTemplateText(
            title = "Загрузочный DVD",
            subtitle = "El Torito + UDF Bridge • 4,7 ГБ",
            description = "Загрузочный образ DVD с каталогом загрузки El Torito и мостом ISO/UDF."
        ),
        DiscTemplateId.BOOTABLE_DATA_CD to LocalizedTemplateText(
            title = "Загрузочный CD",
            subtitle = "El Torito + ISO 9660 • 700 МБ",
            description = "Загрузочный шаблон CD-R 700 МБ с поддержкой каталога загрузки El Torito."
        ),
        DiscTemplateId.BOOTABLE_DATA_DVD to LocalizedTemplateText(
            title = "Загрузочный DVD (DL)",
            subtitle = "El Torito + ISO/UDF • 8,5 ГБ",
            description = "Двухслойный загрузочный образ DVD-9 для крупных данных и загрузочных образов UEFI/BIOS."
        ),
        DiscTemplateId.MIXED_DATA_DISC to LocalizedTemplateText(
            title = "Смешанный диск с данными",
            subtitle = "ISO + Joliet + Rock Ridge + UDF",
            description = "Максимальная совместимость между Windows, macOS и метаданными POSIX Linux."
        ),
        DiscTemplateId.SOFTWARE_INSTALL_DISC to LocalizedTemplateText(
            title = "Диск установки ПО",
            subtitle = "SETUP/ + DOCS/ + REDIST/",
            description = "Структурированный макет установщика с папками SETUP/, DOCS/ и REDIST/."
        ),
        DiscTemplateId.RECOVERY_DISC to LocalizedTemplateText(
            title = "Диск восстановления",
            subtitle = "BOOT/ + RECOVERY/ + TOOLS/",
            description = "Макет диска восстановления системы со структурой загрузки EFI/BIOS и утилитами."
        ),
        DiscTemplateId.BLURAY_DATA_DISC to LocalizedTemplateText(
            title = "Blu-ray диск с данными",
            subtitle = "UDF 2.50 • 25 ГБ BD-R",
            description = "Ёмкий Blu-ray диск на 25 ГБ с расширенными записями файлов UDF 2.50."
        ),
        DiscTemplateId.HD_DVD_DISC to LocalizedTemplateText(
            title = "Диск HD-DVD",
            subtitle = "HVDVD_TS/ + ADV_OBJ/ • UDF 2.50 • 15 / 30 ГБ",
            description = "Структура видео и данных HD-DVD (HVDVD_TS/ и ADV_OBJ/) в формате UDF 2.50 (15 ГБ SL / 30 ГБ DL).",
            complianceNote = "HD-DVD использует файловую систему UDF 2.50. Поместите файлы .EVO, .MAP и .IFO в HVDVD_TS/ и ADV_OBJ/."
        )
    )
)

val TurkishTemplateStrings = TemplatesStrings(
    categoryCd = "CD Şablonları",
    categoryDvd = "DVD Şablonları",
    categorySpecial = "Önyükleme & Yüksek Kapasite",
    items = mapOf(
        DiscTemplateId.BLANK_DATA_CD to LocalizedTemplateText(
            title = "Boş Veri CD'si",
            subtitle = "ISO 9660 + Joliet • 700 MB",
            description = "İsteğe bağlı Joliet uzun dosya adları ve özel birim etiketi ile boş ISO 9660 Seviye 2 projesi."
        ),
        DiscTemplateId.BLANK_CD_ROM to LocalizedTemplateText(
            title = "Boş CD-ROM",
            subtitle = "ISO 9660 S1/S2/S3 • 650 MB",
            description = "Seviye 1 (8.3), Seviye 2 (31 karakter) veya Seviye 3 destekli klasik CD-ROM düzeni."
        ),
        DiscTemplateId.VCD_2_0 to LocalizedTemplateText(
            title = "Video CD (VCD 2.0)",
            subtitle = "Dahili VCD Arşivi • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "INFO.VCD ve ENTRIES.VCD oluşturma ile dahili VCD başlangıç arşivini (VCD/, EXT/, MPEGAV/, SEGMENT/, CDI/) yükler.",
            complianceNote = "VCD / Super Audio CD için desteklenen biçimler: .mpg, .mpeg, .dat, .avi, .m2v. Donanım oynatıcılar için Mode 2/XA BIN+CUE üretir."
        ),
        DiscTemplateId.SVCD to LocalizedTemplateText(
            title = "Super Video CD / Super Audio CD",
            subtitle = "SVCD/ + MPEG2/ • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Video/ses akışı aktarımları için hazırlanmış Super Video CD / Super Audio CD dizin yapısı (SVCD/, MPEG2/, EXT/, SEGMENT/).",
            complianceNote = "Desteklenen biçimler: .mpg, .mpeg, .dat, .avi, .m2v. Mode 2/XA BIN+CUE sektörleri ve düzenlenebilir .CUE dosyası üretir."
        ),
        DiscTemplateId.AUDIO_CD to LocalizedTemplateText(
            title = "Ses CD'si (CD-DA)",
            subtitle = "Oynatılabilir .BIN/.CUE • 16-bit WAV & MP3/AIFF/M4A/WMA Dönüştürme",
            description = ".BIN/.CUE çıkışı veren Red Book Audio CD oluşturucu. Yerel 16-bit .wav desteği ve .mp3, .aiff/.aif, .m4a, .wma, .flac, .ogg çevrimdışı dönüşümü.",
            complianceNote = "Yerel 16-bit 44,1 kHz WAV (.wav). Diğer ses dosyaları otomatik olarak 16-bit stereo WAV / PCM BIN+CUE parçalarına dönüştürülür. Meta veri, alt kod ve .CUE düzenleyici içerir."
        ),
        DiscTemplateId.AUDIO_DATA_CD to LocalizedTemplateText(
            title = "Ses / Veri CD Projesi",
            subtitle = "Karma Parça • BIN/CUE Kılavuzu",
            description = "Parça tabanlı optik medya için ham 2352 bayt BIN/CUE çıkışıyla AUDIO_TRACKS/ ve DATA/ klasörlerini düzenler.",
            complianceNote = "Standart .iso dosyaları tek bir veri parçasını temsil eder; Ses CD'leri için BIN/CUE parça dizinlemesi gerekir."
        ),
        DiscTemplateId.BLANK_DVD to LocalizedTemplateText(
            title = "Boş DVD",
            subtitle = "UDF 2.01 / Bridge • 4,7 GB",
            description = "Ayarlanabilir disk kapasitesine sahip boş UDF veya ISO 9660/UDF Bridge DVD-5 düzeni."
        ),
        DiscTemplateId.DVD_DATA_DISC to LocalizedTemplateText(
            title = "DVD Veri Diski",
            subtitle = "UDF 2.01 + ISO Bridge • 4,7 GB",
            description = "UDF 2.01 + ISO 9660 + Joliet uyumluluğuna sahip evrensel DVD veri diski."
        ),
        DiscTemplateId.DVD_VIDEO to LocalizedTemplateText(
            title = "DVD-Video / DVD-Audio",
            subtitle = "VIDEO_TS + AUDIO_TS • .mpg/.mpeg/.vob/.m2v • UDF 1.02",
            description = "UDF 1.02 + ISO 9660 Bridge dosya sisteminde VIDEO_TS/ ve AUDIO_TS/ içeren DVD-Video & DVD-Audio şablonu.",
            complianceNote = "Desteklenen DVD-Video / DVD-Audio biçimleri: .mpg, .mpeg, .vob, .m2v (ve VIDEO_TS/ veya AUDIO_TS/ içindeki .ifo, .bup, .aob)."
        ),
        DiscTemplateId.BOOTABLE_DVD to LocalizedTemplateText(
            title = "Önyüklemeli DVD",
            subtitle = "El Torito + UDF Bridge • 4,7 GB",
            description = "El Torito önyükleme kataloğu yapılandırması ve ISO/UDF Bridge içeren önyüklemeli DVD kalıbı."
        ),
        DiscTemplateId.BOOTABLE_DATA_CD to LocalizedTemplateText(
            title = "Önyüklemeli Veri CD'si",
            subtitle = "El Torito + ISO 9660 • 700 MB",
            description = "El Torito önyükleme kataloğu destekli önyüklemeli 700 MB CD-R önayarı."
        ),
        DiscTemplateId.BOOTABLE_DATA_DVD to LocalizedTemplateText(
            title = "Önyüklemeli Veri DVD'si",
            subtitle = "El Torito + ISO/UDF • 8,5 GB",
            description = "Büyük verileri ve UEFI/BIOS önyükleme kalıplarını destekleyen çift katmanlı DVD-9 önyüklemeli veri kalıbı."
        ),
        DiscTemplateId.MIXED_DATA_DISC to LocalizedTemplateText(
            title = "Karma Veri Diski",
            subtitle = "ISO + Joliet + Rock Ridge + UDF",
            description = "Windows, macOS ve Linux POSIX meta verileriyle maksimum işletim sistemi uyumluluğu."
        ),
        DiscTemplateId.SOFTWARE_INSTALL_DISC to LocalizedTemplateText(
            title = "Yazılım Kurulum Diski",
            subtitle = "SETUP/ + DOCS/ + REDIST/",
            description = "Kurulum dosyaları için hazır SETUP/, DOCS/ ve REDIST/ klasörlü yapılandırılmış düzen."
        ),
        DiscTemplateId.RECOVERY_DISC to LocalizedTemplateText(
            title = "Kurtarma Diski",
            subtitle = "BOOT/ + RECOVERY/ + TOOLS/",
            description = "EFI/BIOS önyükleme yapısı ve kurtarma araçları klasörlerine sahip sistem kurtarma diski düzeni."
        ),
        DiscTemplateId.BLURAY_DATA_DISC to LocalizedTemplateText(
            title = "Blu-ray Veri Diski",
            subtitle = "UDF 2.50 • 25 GB BD-R",
            description = "UDF 2.50 Genişletilmiş Dosya Girişlerini kullanan yüksek kapasiteli 25 GB Blu-ray veri diski."
        ),
        DiscTemplateId.HD_DVD_DISC to LocalizedTemplateText(
            title = "HD-DVD Disk",
            subtitle = "HVDVD_TS/ + ADV_OBJ/ • UDF 2.50 • 15 / 30 GB",
            description = "UDF 2.50 (15 GB SL / 30 GB DL) ile biçimlendirilmiş HD-DVD video/veri düzeni (HVDVD_TS/ ve ADV_OBJ/).",
            complianceNote = "HD-DVD, UDF 2.50 yapısını kullanır. .EVO, .MAP ve .IFO dosyalarını HVDVD_TS/ ve ADV_OBJ/ klasörlerine ekleyin."
        )
    )
)

val ItalianTemplateStrings = TemplatesStrings(
    categoryCd = "Modelli CD",
    categoryDvd = "Modelli DVD",
    categorySpecial = "Avvio e Alta capacità",
    items = mapOf(
        DiscTemplateId.BLANK_DATA_CD to LocalizedTemplateText(
            title = "CD Dati Vuoto",
            subtitle = "ISO 9660 + Joliet • 700 MB",
            description = "Progetto ISO 9660 Livello 2 vuoto con nomi lunghi Joliet facoltativi ed etichetta volume."
        ),
        DiscTemplateId.BLANK_CD_ROM to LocalizedTemplateText(
            title = "CD-ROM Vuoto",
            subtitle = "ISO 9660 L1/L2/L3 • 650 MB",
            description = "Layout CD-ROM classico compatibile con Livello 1 (8.3), Livello 2 (31 car.) o Livello 3."
        ),
        DiscTemplateId.VCD_2_0 to LocalizedTemplateText(
            title = "Video CD (VCD 2.0)",
            subtitle = "Archivio VCD integrato • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Carica l'archivio iniziale VCD (VCD/, EXT/, MPEGAV/, SEGMENT/, CDI/) generando INFO.VCD ed ENTRIES.VCD.",
            complianceNote = "Formati supportati per VCD / Super Audio CD: .mpg, .mpeg, .dat, .avi, .m2v. Esportazione Mode 2/XA BIN+CUE per lettori."
        ),
        DiscTemplateId.SVCD to LocalizedTemplateText(
            title = "Super Video CD / Super Audio CD",
            subtitle = "SVCD/ + MPEG2/ • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Struttura cartelle Super Video CD / Super Audio CD (SVCD/, MPEG2/, EXT/, SEGMENT/) pronta per flussi video e audio.",
            complianceNote = "Formati supportati: .mpg, .mpeg, .dat, .avi, .m2v. Produce settori Mode 2/XA BIN+CUE e foglio .CUE modificabile."
        ),
        DiscTemplateId.AUDIO_CD to LocalizedTemplateText(
            title = "Audio CD (CD-DA)",
            subtitle = ".BIN/.CUE riproducibile • WAV 16-bit e conversione MP3/AIFF/M4A/WMA",
            description = "Creatore Audio CD Red Book con uscita .BIN/.CUE. Supporto nativo .wav 16-bit e conversione offline da .mp3, .aiff/.aif, .m4a, .wma, .flac e .ogg.",
            complianceNote = "WAV nativo 16-bit 44,1 kHz (.wav). Altri audio vengono convertiti in tracce WAV/PCM BIN+CUE. Include metadati, subcode ed editor .CUE."
        ),
        DiscTemplateId.AUDIO_DATA_CD to LocalizedTemplateText(
            title = "Progetto CD Audio / Dati",
            subtitle = "Tracce miste • Guida BIN/CUE",
            description = "Organizza le cartelle AUDIO_TRACKS/ e DATA/ con uscita grezza BIN/CUE da 2352 byte/settore.",
            complianceNote = "I file .iso standard gestiscono una sola traccia dati; i CD Audio richiedono l'indicizzazione BIN/CUE."
        ),
        DiscTemplateId.BLANK_DVD to LocalizedTemplateText(
            title = "DVD Vuoto",
            subtitle = "UDF 2.01 / Bridge • 4,7 GB",
            description = "Layout DVD-5 vuoto UDF o ISO 9660/UDF Bridge con capacità disco configurabile."
        ),
        DiscTemplateId.DVD_DATA_DISC to LocalizedTemplateText(
            title = "DVD Dati",
            subtitle = "UDF 2.01 + ISO Bridge • 4,7 GB",
            description = "Disco dati DVD universale compatibile con UDF 2.01 + ISO 9660 + Joliet."
        ),
        DiscTemplateId.DVD_VIDEO to LocalizedTemplateText(
            title = "DVD-Video / DVD-Audio",
            subtitle = "VIDEO_TS + AUDIO_TS • .mpg/.mpeg/.vob/.m2v • UDF 1.02",
            description = "Modello DVD-Video e DVD-Audio con cartelle VIDEO_TS/ e AUDIO_TS/ su filesystem UDF 1.02 + ISO 9660 Bridge.",
            complianceNote = "Formati supportati: .mpg, .mpeg, .vob, .m2v (e file .ifo, .bup, .aob in VIDEO_TS/ o AUDIO_TS/)."
        ),
        DiscTemplateId.BOOTABLE_DVD to LocalizedTemplateText(
            title = "DVD Avviabile",
            subtitle = "El Torito + UDF Bridge • 4,7 GB",
            description = "Immagine DVD avviabile con catalogo di boot El Torito e ponte ISO/UDF."
        ),
        DiscTemplateId.BOOTABLE_DATA_CD to LocalizedTemplateText(
            title = "CD Dati Avviabile",
            subtitle = "El Torito + ISO 9660 • 700 MB",
            description = "Preset CD-R da 700 MB avviabile con supporto catalogo di boot El Torito."
        ),
        DiscTemplateId.BOOTABLE_DATA_DVD to LocalizedTemplateText(
            title = "DVD Dati Avviabile",
            subtitle = "El Torito + ISO/UDF • 8,5 GB",
            description = "Immagine dati DVD-9 doppio strato avviabile per file grandi e immagini boot UEFI/BIOS."
        ),
        DiscTemplateId.MIXED_DATA_DISC to LocalizedTemplateText(
            title = "Disco Dati Misto",
            subtitle = "ISO + Joliet + Rock Ridge + UDF",
            description = "Massima compatibilità tra Windows, macOS e metadati POSIX di Linux."
        ),
        DiscTemplateId.SOFTWARE_INSTALL_DISC to LocalizedTemplateText(
            title = "Disco Installazione Software",
            subtitle = "SETUP/ + DOCS/ + REDIST/",
            description = "Layout strutturato per installer con cartelle SETUP/, DOCS/ e REDIST/."
        ),
        DiscTemplateId.RECOVERY_DISC to LocalizedTemplateText(
            title = "Disco di Ripristino",
            subtitle = "BOOT/ + RECOVERY/ + TOOLS/",
            description = "Layout disco di ripristino di sistema con struttura di avvio EFI/BIOS e strumenti."
        ),
        DiscTemplateId.BLURAY_DATA_DISC to LocalizedTemplateText(
            title = "Disco Blu-ray Dati",
            subtitle = "UDF 2.50 • 25 GB BD-R",
            description = "Disco dati Blu-ray da 25 GB ad alta capacità con voci file estese UDF 2.50."
        ),
        DiscTemplateId.HD_DVD_DISC to LocalizedTemplateText(
            title = "Disco HD-DVD",
            subtitle = "HVDVD_TS/ + ADV_OBJ/ • UDF 2.50 • 15 / 30 GB",
            description = "Layout video/dati HD-DVD (HVDVD_TS/ e ADV_OBJ/) formattato in UDF 2.50 (15 GB SL / 30 GB DL).",
            complianceNote = "HD-DVD usa strutture UDF 2.50. Inserisci i file .EVO, .MAP e .IFO in HVDVD_TS/ e ADV_OBJ/."
        )
    )
)

val UkrainianTemplateStrings = TemplatesStrings(
    categoryCd = "Шаблони CD",
    categoryDvd = "Шаблони DVD",
    categorySpecial = "Завантажувальні та великі",
    items = mapOf(
        DiscTemplateId.BLANK_DATA_CD to LocalizedTemplateText(
            title = "Порожній CD з даними",
            subtitle = "ISO 9660 + Joliet • 700 МБ",
            description = "Порожній проєкт ISO 9660 Level 2 з довгими іменами Joliet та власною міткою тому."
        ),
        DiscTemplateId.BLANK_CD_ROM to LocalizedTemplateText(
            title = "Порожній CD-ROM",
            subtitle = "ISO 9660 L1/L2/L3 • 650 МБ",
            description = "Класична структура CD-ROM з підтримкою Level 1 (8.3), Level 2 (31 символ) або Level 3."
        ),
        DiscTemplateId.VCD_2_0 to LocalizedTemplateText(
            title = "Video CD (VCD 2.0)",
            subtitle = "Вбудований архів VCD • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Завантажує вбудований архів VCD (VCD/, EXT/, MPEGAV/, SEGMENT/, CDI/) зі створенням INFO.VCD і ENTRIES.VCD.",
            complianceNote = "Підтримувані формати для VCD / Super Audio CD: .mpg, .mpeg, .dat, .avi, .m2v. Вивід Mode 2/XA BIN+CUE для плеєрів."
        ),
        DiscTemplateId.SVCD to LocalizedTemplateText(
            title = "Super Video CD / Super Audio CD",
            subtitle = "SVCD/ + MPEG2/ • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Структура тек Super Video CD / Super Audio CD (SVCD/, MPEG2/, EXT/, SEGMENT/) для відео- та аудіопотоків.",
            complianceNote = "Підтримувані формати: .mpg, .mpeg, .dat, .avi, .m2v. Створює сектори Mode 2/XA BIN+CUE та редагований .CUE."
        ),
        DiscTemplateId.AUDIO_CD to LocalizedTemplateText(
            title = "Audio CD (CD-DA)",
            subtitle = "Відтворюваний .BIN/.CUE • 16-біт WAV і конвертація MP3/AIFF/M4A/WMA",
            description = "Створення Audio CD стандарту Red Book у .BIN/.CUE. Підтримка 16-біт .wav і офлайн-конвертація .mp3, .aiff/.aif, .m4a, .wma, .flac та .ogg.",
            complianceNote = "Нативний 16-біт 44,1 кГц WAV (.wav). Інше аудіо автоматично конвертується в доріжки WAV/PCM BIN+CUE. Є редактор метаданих, субкодів і .CUE."
        ),
        DiscTemplateId.AUDIO_DATA_CD to LocalizedTemplateText(
            title = "Проєкт Audio / Data CD",
            subtitle = "Змішані доріжки • BIN/CUE",
            description = "Організує теки AUDIO_TRACKS/ і DATA/ із записом секторів 2352 Б у BIN/CUE.",
            complianceNote = "Звичайний .iso містить одну доріжку даних; Audio CD потребує індексації доріжок BIN/CUE."
        ),
        DiscTemplateId.BLANK_DVD to LocalizedTemplateText(
            title = "Порожній DVD",
            subtitle = "UDF 2.01 / Bridge • 4,7 ГБ",
            description = "Порожній макет DVD-5 із UDF або мостом ISO 9660/UDF та налаштуванням місткості."
        ),
        DiscTemplateId.DVD_DATA_DISC to LocalizedTemplateText(
            title = "DVD з даними",
            subtitle = "UDF 2.01 + ISO Bridge • 4,7 ГБ",
            description = "Універсальний DVD-диск з даними та сумісністю UDF 2.01 + ISO 9660 + Joliet."
        ),
        DiscTemplateId.DVD_VIDEO to LocalizedTemplateText(
            title = "DVD-Video / DVD-Audio",
            subtitle = "VIDEO_TS + AUDIO_TS • .mpg/.mpeg/.vob/.m2v • UDF 1.02",
            description = "Шаблон DVD-Video та DVD-Audio з теками VIDEO_TS/ і AUDIO_TS/ на UDF 1.02 + ISO 9660 Bridge.",
            complianceNote = "Підтримувані формати: .mpg, .mpeg, .vob, .m2v (і .ifo, .bup, .aob у VIDEO_TS/ або AUDIO_TS/)."
        ),
        DiscTemplateId.BOOTABLE_DVD to LocalizedTemplateText(
            title = "Завантажувальний DVD",
            subtitle = "El Torito + UDF Bridge • 4,7 ГБ",
            description = "Завантажувальний образ DVD з каталогом завантаження El Torito та мостом ISO/UDF."
        ),
        DiscTemplateId.BOOTABLE_DATA_CD to LocalizedTemplateText(
            title = "Завантажувальний CD",
            subtitle = "El Torito + ISO 9660 • 700 МБ",
            description = "Завантажувальний шаблон CD-R 700 МБ з підтримкою каталогу El Torito."
        ),
        DiscTemplateId.BOOTABLE_DATA_DVD to LocalizedTemplateText(
            title = "Завантажувальний DVD (DL)",
            subtitle = "El Torito + ISO/UDF • 8,5 ГБ",
            description = "Двошаровий завантажувальний образ DVD-9 для великих даних і завантаження UEFI/BIOS."
        ),
        DiscTemplateId.MIXED_DATA_DISC to LocalizedTemplateText(
            title = "Змішаний диск з даними",
            subtitle = "ISO + Joliet + Rock Ridge + UDF",
            description = "Максимальна сумісність між Windows, macOS і POSIX-метаданими Linux."
        ),
        DiscTemplateId.SOFTWARE_INSTALL_DISC to LocalizedTemplateText(
            title = "Диск встановлення ПЗ",
            subtitle = "SETUP/ + DOCS/ + REDIST/",
            description = "Структурований макет інсталятора з теками SETUP/, DOCS/ і REDIST/."
        ),
        DiscTemplateId.RECOVERY_DISC to LocalizedTemplateText(
            title = "Диск відновлення",
            subtitle = "BOOT/ + RECOVERY/ + TOOLS/",
            description = "Макет диска відновлення системи із завантаженням EFI/BIOS та утилітами."
        ),
        DiscTemplateId.BLURAY_DATA_DISC to LocalizedTemplateText(
            title = "Blu-ray диск з даними",
            subtitle = "UDF 2.50 • 25 ГБ BD-R",
            description = "Місткий Blu-ray диск на 25 ГБ з розширеними записами файлів UDF 2.50."
        ),
        DiscTemplateId.HD_DVD_DISC to LocalizedTemplateText(
            title = "Диск HD-DVD",
            subtitle = "HVDVD_TS/ + ADV_OBJ/ • UDF 2.50 • 15 / 30 ГБ",
            description = "Структура відео та даних HD-DVD (HVDVD_TS/ і ADV_OBJ/) у форматі UDF 2.50 (15 ГБ SL / 30 ГБ DL).",
            complianceNote = "HD-DVD використовує файлову систему UDF 2.50. Додайте файли .EVO, .MAP і .IFO у HVDVD_TS/ та ADV_OBJ/."
        )
    )
)

val CzechTemplateStrings = TemplatesStrings(
    categoryCd = "Šablony CD",
    categoryDvd = "Šablony DVD",
    categorySpecial = "Spouštěcí a velkokapacitní",
    items = mapOf(
        DiscTemplateId.BLANK_DATA_CD to LocalizedTemplateText(
            title = "Prázdné datové CD",
            subtitle = "ISO 9660 + Joliet • 700 MB",
            description = "Prázdný projekt ISO 9660 Úroveň 2 s volitelnými dlouhými názvy Joliet a popiskem svazku."
        ),
        DiscTemplateId.BLANK_CD_ROM to LocalizedTemplateText(
            title = "Prázdné CD-ROM",
            subtitle = "ISO 9660 L1/L2/L3 • 650 MB",
            description = "Klasické rozvržení CD-ROM s podporou Úrovně 1 (8.3), Úrovně 2 (31 znaků) nebo Úrovně 3."
        ),
        DiscTemplateId.VCD_2_0 to LocalizedTemplateText(
            title = "Video CD (VCD 2.0)",
            subtitle = "Vestavěný archiv VCD • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Načte výchozí archiv VCD (VCD/, EXT/, MPEGAV/, SEGMENT/, CDI/) včetně generování INFO.VCD a ENTRIES.VCD.",
            complianceNote = "Podporované formáty pro VCD / Super Audio CD: .mpg, .mpeg, .dat, .avi, .m2v. Výstup Mode 2/XA BIN+CUE pro přehrávače."
        ),
        DiscTemplateId.SVCD to LocalizedTemplateText(
            title = "Super Video CD / Super Audio CD",
            subtitle = "SVCD/ + MPEG2/ • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Adresářová struktura Super Video CD / Super Audio CD (SVCD/, MPEG2/, EXT/, SEGMENT/) připravená pro video/audio.",
            complianceNote = "Podporované formáty: .mpg, .mpeg, .dat, .avi, .m2v. Vytváří sektory Mode 2/XA BIN+CUE a upravitelný soubor .CUE."
        ),
        DiscTemplateId.AUDIO_CD to LocalizedTemplateText(
            title = "Audio CD (CD-DA)",
            subtitle = "Přehratelný .BIN/.CUE • 16-bit WAV & převod MP3/AIFF/M4A/WMA",
            description = "Tvůrce Red Book Audio CD s výstupem .BIN/.CUE. Nativní podpora 16-bit .wav a offline převod z .mp3, .aiff/.aif, .m4a, .wma, .flac a .ogg.",
            complianceNote = "Nativní 16-bit 44,1 kHz WAV (.wav). Ostatní audio se automaticky převede na stopy WAV/PCM BIN+CUE. Obsahuje editor metadat, subkódů a .CUE."
        ),
        DiscTemplateId.AUDIO_DATA_CD to LocalizedTemplateText(
            title = "Projekt Audio / Data CD",
            subtitle = "Smíšené stopy • Průvodce BIN/CUE",
            description = "Organizuje složky AUDIO_TRACKS/ a DATA/ se surovým 2352bajtovým výstupem sektorů BIN/CUE.",
            complianceNote = "Běžné soubory .iso obsahují jednu datovou stopu; Audio CD vyžadují indexování stop BIN/CUE."
        ),
        DiscTemplateId.BLANK_DVD to LocalizedTemplateText(
            title = "Prázdné DVD",
            subtitle = "UDF 2.01 / Bridge • 4,7 GB",
            description = "Prázdné rozvržení DVD-5 v UDF nebo ISO 9660/UDF Bridge s nastavitelnou kapacitou."
        ),
        DiscTemplateId.DVD_DATA_DISC to LocalizedTemplateText(
            title = "Datové DVD",
            subtitle = "UDF 2.01 + ISO Bridge • 4,7 GB",
            description = "Univerzální datový DVD disk s kompatibilitou UDF 2.01 + ISO 9660 + Joliet."
        ),
        DiscTemplateId.DVD_VIDEO to LocalizedTemplateText(
            title = "DVD-Video / DVD-Audio",
            subtitle = "VIDEO_TS + AUDIO_TS • .mpg/.mpeg/.vob/.m2v • UDF 1.02",
            description = "Šablona DVD-Video a DVD-Audio se složkami VIDEO_TS/ a AUDIO_TS/ na UDF 1.02 + ISO 9660 Bridge.",
            complianceNote = "Podporované formáty: .mpg, .mpeg, .vob, .m2v (a .ifo, .bup, .aob ve složkách VIDEO_TS/ nebo AUDIO_TS/)."
        ),
        DiscTemplateId.BOOTABLE_DVD to LocalizedTemplateText(
            title = "Spouštěcí DVD",
            subtitle = "El Torito + UDF Bridge • 4,7 GB",
            description = "Spouštěcí obraz DVD s katalogem spouštění El Torito a mostem ISO/UDF."
        ),
        DiscTemplateId.BOOTABLE_DATA_CD to LocalizedTemplateText(
            title = "Spouštěcí datové CD",
            subtitle = "El Torito + ISO 9660 • 700 MB",
            description = "Spouštěcí předvolba CD-R 700 MB s podporou katalogu El Torito."
        ),
        DiscTemplateId.BOOTABLE_DATA_DVD to LocalizedTemplateText(
            title = "Spouštěcí datové DVD",
            subtitle = "El Torito + ISO/UDF • 8,5 GB",
            description = "Dvouvrstvý spouštěcí datový obraz DVD-9 pro velké soubory a spouštění UEFI/BIOS."
        ),
        DiscTemplateId.MIXED_DATA_DISC to LocalizedTemplateText(
            title = "Smíšený datový disk",
            subtitle = "ISO + Joliet + Rock Ridge + UDF",
            description = "Maximální kompatibilita napříč systémy Windows, macOS a POSIX metadaty Linuxu."
        ),
        DiscTemplateId.SOFTWARE_INSTALL_DISC to LocalizedTemplateText(
            title = "Instalační disk softwaru",
            subtitle = "SETUP/ + DOCS/ + REDIST/",
            description = "Strukturované rozvržení instalátoru se složkami SETUP/, DOCS/ a REDIST/."
        ),
        DiscTemplateId.RECOVERY_DISC to LocalizedTemplateText(
            title = "Obnovovací disk",
            subtitle = "BOOT/ + RECOVERY/ + TOOLS/",
            description = "Rozvržení disku pro obnovení systému se strukturou EFI/BIOS a záchrannými nástroji."
        ),
        DiscTemplateId.BLURAY_DATA_DISC to LocalizedTemplateText(
            title = "Datový Blu-ray disk",
            subtitle = "UDF 2.50 • 25 GB BD-R",
            description = "Vysokokapacitní 25 GB Blu-ray datový disk s rozšířenými záznamy souborů UDF 2.50."
        ),
        DiscTemplateId.HD_DVD_DISC to LocalizedTemplateText(
            title = "Disk HD-DVD",
            subtitle = "HVDVD_TS/ + ADV_OBJ/ • UDF 2.50 • 15 / 30 GB",
            description = "Rozložení videa a dat HD-DVD (HVDVD_TS/ a ADV_OBJ/) se souborovým systémem UDF 2.50 (15 GB SL / 30 GB DL).",
            complianceNote = "HD-DVD používá UDF 2.50. Vložte soubory .EVO, .MAP a .IFO do složek HVDVD_TS/ a ADV_OBJ/."
        )
    )
)

val SwedishTemplateStrings = TemplatesStrings(
    categoryCd = "CD-mallar",
    categoryDvd = "DVD-mallar",
    categorySpecial = "Start & Hög kapacitet",
    items = mapOf(
        DiscTemplateId.BLANK_DATA_CD to LocalizedTemplateText(
            title = "Tom data-CD",
            subtitle = "ISO 9660 + Joliet • 700 MB",
            description = "Tomt ISO 9660 Level 2-projekt med långa Joliet-filnamn och anpassad volymetikett."
        ),
        DiscTemplateId.BLANK_CD_ROM to LocalizedTemplateText(
            title = "Tom CD-ROM",
            subtitle = "ISO 9660 L1/L2/L3 • 650 MB",
            description = "Klassisk CD-ROM-layout med stöd för Nivå 1 (8.3), Nivå 2 (31 tecken) eller Nivå 3."
        ),
        DiscTemplateId.VCD_2_0 to LocalizedTemplateText(
            title = "Video CD (VCD 2.0)",
            subtitle = "Inbyggt VCD-arkiv • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Läser in det inbyggda VCD-startarkivet (VCD/, EXT/, MPEGAV/, SEGMENT/, CDI/) med INFO.VCD och ENTRIES.VCD.",
            complianceNote = "Format som stöds för VCD / Super Audio CD: .mpg, .mpeg, .dat, .avi, .m2v. Skapar Mode 2/XA BIN+CUE för spelare."
        ),
        DiscTemplateId.SVCD to LocalizedTemplateText(
            title = "Super Video CD / Super Audio CD",
            subtitle = "SVCD/ + MPEG2/ • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Mappstruktur för Super Video CD / Super Audio CD (SVCD/, MPEG2/, EXT/, SEGMENT/) för video- och ljudströmmar.",
            complianceNote = "Format som stöds: .mpg, .mpeg, .dat, .avi, .m2v. Skapar Mode 2/XA BIN+CUE-sektorer och redigerbar .CUE-fil."
        ),
        DiscTemplateId.AUDIO_CD to LocalizedTemplateText(
            title = "Audio CD (CD-DA)",
            subtitle = "Spelbar .BIN/.CUE • 16-bit WAV & konvertering av MP3/AIFF/M4A/WMA",
            description = "Red Book Audio CD-skapare med .BIN/.CUE-utdata. Inbyggt 16-bit .wav-stöd samt offline-konvertering från .mp3, .aiff/.aif, .m4a, .wma, .flac och .ogg.",
            complianceNote = "Inbyggd 16-bit 44,1 kHz WAV (.wav). Övrigt ljud konverteras automatiskt till 16-bit stereo WAV / PCM BIN+CUE-spår. Innehåller metadata-, subkod- & .CUE-redigerare."
        ),
        DiscTemplateId.AUDIO_DATA_CD to LocalizedTemplateText(
            title = "Ljud- / Data-CD-projekt",
            subtitle = "Blandade spår • BIN/CUE-guide",
            description = "Ordnar mapparna AUDIO_TRACKS/ och DATA/ med rå 2352-bytes BIN/CUE-sektorutdata.",
            complianceNote = "Vanliga .iso-filer rymmer ett dataspår; ljud-CD kräver BIN/CUE-spårindexering."
        ),
        DiscTemplateId.BLANK_DVD to LocalizedTemplateText(
            title = "Tom DVD",
            subtitle = "UDF 2.01 / Bridge • 4,7 GB",
            description = "Tom UDF- eller ISO 9660/UDF Bridge DVD-5-layout med inställningsbar kapacitet."
        ),
        DiscTemplateId.DVD_DATA_DISC to LocalizedTemplateText(
            title = "DVD-dataskiva",
            subtitle = "UDF 2.01 + ISO Bridge • 4,7 GB",
            description = "Universell DVD-dataskiva med kompatibilitet för UDF 2.01 + ISO 9660 + Joliet."
        ),
        DiscTemplateId.DVD_VIDEO to LocalizedTemplateText(
            title = "DVD-Video / DVD-Audio",
            subtitle = "VIDEO_TS + AUDIO_TS • .mpg/.mpeg/.vob/.m2v • UDF 1.02",
            description = "Mall för DVD-Video & DVD-Audio med VIDEO_TS/ och AUDIO_TS/ i filsystemet UDF 1.02 + ISO 9660 Bridge.",
            complianceNote = "Format som stöds: .mpg, .mpeg, .vob, .m2v (samt .ifo, .bup, .aob i VIDEO_TS/ eller AUDIO_TS/)."
        ),
        DiscTemplateId.BOOTABLE_DVD to LocalizedTemplateText(
            title = "Startbar DVD",
            subtitle = "El Torito + UDF Bridge • 4,7 GB",
            description = "Startbar DVD-avbildning med El Torito-startkatalog och ISO/UDF Bridge."
        ),
        DiscTemplateId.BOOTABLE_DATA_CD to LocalizedTemplateText(
            title = "Startbar data-CD",
            subtitle = "El Torito + ISO 9660 • 700 MB",
            description = "Startbar 700 MB CD-R-förinställning med stöd för El Torito-startkatalog."
        ),
        DiscTemplateId.BOOTABLE_DATA_DVD to LocalizedTemplateText(
            title = "Startbar data-DVD",
            subtitle = "El Torito + ISO/UDF • 8,5 GB",
            description = "Tvålagers DVD-9 startbar dataavbildning för stora filer och UEFI/BIOS-startavbildningar."
        ),
        DiscTemplateId.MIXED_DATA_DISC to LocalizedTemplateText(
            title = "Blandad dataskiva",
            subtitle = "ISO + Joliet + Rock Ridge + UDF",
            description = "Maximal kompatibilitet för Windows, macOS och Linux POSIX-metadata."
        ),
        DiscTemplateId.SOFTWARE_INSTALL_DISC to LocalizedTemplateText(
            title = "Programinstallationsskiva",
            subtitle = "SETUP/ + DOCS/ + REDIST/",
            description = "Strukturerad installationslayout med mapparna SETUP/, DOCS/ och REDIST/."
        ),
        DiscTemplateId.RECOVERY_DISC to LocalizedTemplateText(
            title = "Återställningsskiva",
            subtitle = "BOOT/ + RECOVERY/ + TOOLS/",
            description = "Layout för systemåterställning med EFI/BIOS-startstruktur och verktygsmappar."
        ),
        DiscTemplateId.BLURAY_DATA_DISC to LocalizedTemplateText(
            title = "Blu-ray-dataskiva",
            subtitle = "UDF 2.50 • 25 GB BD-R",
            description = "Högkapacitets 25 GB Blu-ray-dataskiva med UDF 2.50 utökade filposter."
        ),
        DiscTemplateId.HD_DVD_DISC to LocalizedTemplateText(
            title = "HD-DVD-skiva",
            subtitle = "HVDVD_TS/ + ADV_OBJ/ • UDF 2.50 • 15 / 30 GB",
            description = "HD-DVD video-/dataskiva (HVDVD_TS/ och ADV_OBJ/) formaterad med UDF 2.50 (15 GB SL / 30 GB DL).",
            complianceNote = "HD-DVD använder UDF 2.50. Lägg .EVO-, .MAP- och .IFO-filer i HVDVD_TS/ och ADV_OBJ/."
        )
    )
)

val GreekTemplateStrings = TemplatesStrings(
    categoryCd = "Πρότυπα CD",
    categoryDvd = "Πρότυπα DVD",
    categorySpecial = "Εκκίνηση & Μεγάλη χωρητικότητα",
    items = mapOf(
        DiscTemplateId.BLANK_DATA_CD to LocalizedTemplateText(
            title = "Κενό CD δεδομένων",
            subtitle = "ISO 9660 + Joliet • 700 MB",
            description = "Κενό έργο ISO 9660 Επίπεδο 2 με προαιρετικά μεγάλα ονόματα Joliet και ετικέτα τόμου."
        ),
        DiscTemplateId.BLANK_CD_ROM to LocalizedTemplateText(
            title = "Κενό CD-ROM",
            subtitle = "ISO 9660 L1/L2/L3 • 650 MB",
            description = "Κλασική διάταξη CD-ROM με υποστήριξη Επιπέδου 1 (8.3), Επιπέδου 2 (31 χαρακτ.) ή Επιπέδου 3."
        ),
        DiscTemplateId.VCD_2_0 to LocalizedTemplateText(
            title = "Video CD (VCD 2.0)",
            subtitle = "Ενσωματωμένο αρχείο VCD • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Φορτώνει το αρχείο εκκίνησης VCD (VCD/, EXT/, MPEGAV/, SEGMENT/, CDI/) με δημιουργία INFO.VCD και ENTRIES.VCD.",
            complianceNote = "Υποστηριζόμενες μορφές για VCD / Super Audio CD: .mpg, .mpeg, .dat, .avi, .m2v. Έξοδος Mode 2/XA BIN+CUE για συσκευές αναπαραγωγής."
        ),
        DiscTemplateId.SVCD to LocalizedTemplateText(
            title = "Super Video CD / Super Audio CD",
            subtitle = "SVCD/ + MPEG2/ • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Δομή φακέλων Super Video CD / Super Audio CD (SVCD/, MPEG2/, EXT/, SEGMENT/) έτοιμη για ροές βίντεο/ήχου.",
            complianceNote = "Υποστηριζόμενες μορφές: .mpg, .mpeg, .dat, .avi, .m2v. Δημιουργεί τομείς Mode 2/XA BIN+CUE και επεξεργάσιμο .CUE."
        ),
        DiscTemplateId.AUDIO_CD to LocalizedTemplateText(
            title = "Audio CD (CD-DA)",
            subtitle = "Αναπαραγώγιμο .BIN/.CUE • 16-bit WAV & μετατροπή MP3/AIFF/M4A/WMA",
            description = "Δημιουργός Audio CD Red Book με έξοδο .BIN/.CUE. Εγγενές 16-bit .wav και μετατροπή εκτός σύνδεσης από .mp3, .aiff/.aif, .m4a, .wma, .flac & .ogg.",
            complianceNote = "Εγγενές 16-bit 44,1 kHz WAV (.wav). Άλλος ήχος μετατρέπεται αυτόματα σε κομμάτια WAV/PCM BIN+CUE. Περιλαμβάνει μεταδεδομένα, subcodes & επεξεργαστή .CUE."
        ),
        DiscTemplateId.AUDIO_DATA_CD to LocalizedTemplateText(
            title = "Έργο Audio / Data CD",
            subtitle = "Μικτά κομμάτια • Οδηγός BIN/CUE",
            description = "Οργανώνει φακέλους AUDIO_TRACKS/ και DATA/ με ακατέργαστη έξοδο BIN/CUE 2352 byte/τομέα.",
            complianceNote = "Τα τυπικά αρχεία .iso περιέχουν ένα κομμάτι δεδομένων· τα Audio CD απαιτούν ευρετηρίαση BIN/CUE."
        ),
        DiscTemplateId.BLANK_DVD to LocalizedTemplateText(
            title = "Κενό DVD",
            subtitle = "UDF 2.01 / Bridge • 4,7 GB",
            description = "Κενή διάταξη DVD-5 σε UDF ή ISO 9660/UDF Bridge με ρυθμιζόμενη χωρητικότητα."
        ),
        DiscTemplateId.DVD_DATA_DISC to LocalizedTemplateText(
            title = "DVD δεδομένων",
            subtitle = "UDF 2.01 + ISO Bridge • 4,7 GB",
            description = "Καθολικός δίσκος δεδομένων DVD συμβατός με UDF 2.01 + ISO 9660 + Joliet."
        ),
        DiscTemplateId.DVD_VIDEO to LocalizedTemplateText(
            title = "DVD-Video / DVD-Audio",
            subtitle = "VIDEO_TS + AUDIO_TS • .mpg/.mpeg/.vob/.m2v • UDF 1.02",
            description = "Πρότυπο DVD-Video & DVD-Audio με φακέλους VIDEO_TS/ και AUDIO_TS/ σε σύστημα UDF 1.02 + ISO 9660 Bridge.",
            complianceNote = "Υποστηριζόμενες μορφές: .mpg, .mpeg, .vob, .m2v (και .ifo, .bup, .aob σε VIDEO_TS/ ή AUDIO_TS/)."
        ),
        DiscTemplateId.BOOTABLE_DVD to LocalizedTemplateText(
            title = "Εκκινήσιμο DVD",
            subtitle = "El Torito + UDF Bridge • 4,7 GB",
            description = "Εκκινήσιμη εικόνα DVD με κατάλογο εκκίνησης El Torito και γέφυρα ISO/UDF."
        ),
        DiscTemplateId.BOOTABLE_DATA_CD to LocalizedTemplateText(
            title = "Εκκινήσιμο CD δεδομένων",
            subtitle = "El Torito + ISO 9660 • 700 MB",
            description = "Εκκινήσιμη προεπιλογή CD-R 700 MB με υποστήριξη καταλόγου El Torito."
        ),
        DiscTemplateId.BOOTABLE_DATA_DVD to LocalizedTemplateText(
            title = "Εκκινήσιμο DVD δεδομένων",
            subtitle = "El Torito + ISO/UDF • 8,5 GB",
            description = "Εκκινήσιμη εικόνα DVD-9 διπλής στρώσης για μεγάλα αρχεία και εκκίνηση UEFI/BIOS."
        ),
        DiscTemplateId.MIXED_DATA_DISC to LocalizedTemplateText(
            title = "Μικτός δίσκος δεδομένων",
            subtitle = "ISO + Joliet + Rock Ridge + UDF",
            description = "Μέγιστη συμβατότητα σε Windows, macOS και μεταδεδομένα POSIX του Linux."
        ),
        DiscTemplateId.SOFTWARE_INSTALL_DISC to LocalizedTemplateText(
            title = "Δίσκος εγκατάστασης λογισμικού",
            subtitle = "SETUP/ + DOCS/ + REDIST/",
            description = "Δομημένη διάταξη εγκατάστασης με φακέλους SETUP/, DOCS/ και REDIST/."
        ),
        DiscTemplateId.RECOVERY_DISC to LocalizedTemplateText(
            title = "Δίσκος αποκατάστασης",
            subtitle = "BOOT/ + RECOVERY/ + TOOLS/",
            description = "Διάταξη δίσκου αποκατάστασης συστήματος με δομή εκκίνησης EFI/BIOS και εργαλεία."
        ),
        DiscTemplateId.BLURAY_DATA_DISC to LocalizedTemplateText(
            title = "Δίσκος δεδομένων Blu-ray",
            subtitle = "UDF 2.50 • 25 GB BD-R",
            description = "Δίσκος δεδομένων Blu-ray 25 GB μεγάλης χωρητικότητας με εκτεταμένες εγγραφές UDF 2.50."
        ),
        DiscTemplateId.HD_DVD_DISC to LocalizedTemplateText(
            title = "Δίσκος HD-DVD",
            subtitle = "HVDVD_TS/ + ADV_OBJ/ • UDF 2.50 • 15 / 30 GB",
            description = "Δομή βίντεο/δεδομένων HD-DVD (HVDVD_TS/ και ADV_OBJ/) με σύστημα αρχείων UDF 2.50 (15 GB SL / 30 GB DL).",
            complianceNote = "Το HD-DVD χρησιμοποιεί UDF 2.50. Προσθέστε αρχεία .EVO, .MAP και .IFO στους φακέλους HVDVD_TS/ και ADV_OBJ/."
        )
    )
)

fun europeanTemplateStringsFor(language: AppLanguage): TemplatesStrings = when (language) {
    AppLanguage.ENGLISH -> EnglishTemplateStrings
    AppLanguage.GERMAN -> GermanTemplateStrings
    AppLanguage.FRENCH -> FrenchTemplateStrings
    AppLanguage.SPANISH -> SpanishTemplateStrings
    AppLanguage.PORTUGUESE -> PortugueseTemplateStrings
    AppLanguage.DUTCH -> DutchTemplateStrings
    AppLanguage.POLISH -> PolishTemplateStrings
    AppLanguage.FINNISH -> FinnishTemplateStrings
    AppLanguage.RUSSIAN -> RussianTemplateStrings
    AppLanguage.TURKISH -> TurkishTemplateStrings
    AppLanguage.ITALIAN -> ItalianTemplateStrings
    AppLanguage.UKRAINIAN -> UkrainianTemplateStrings
    AppLanguage.CZECH -> CzechTemplateStrings
    AppLanguage.SWEDISH -> SwedishTemplateStrings
    AppLanguage.GREEK -> GreekTemplateStrings
    else -> EnglishTemplateStrings
}

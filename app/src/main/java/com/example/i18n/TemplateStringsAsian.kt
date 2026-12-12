package com.example.i18n

import com.example.model.DiscTemplateId

val ArabicTemplateStrings = TemplatesStrings(
    categoryCd = "قوالب CD",
    categoryDvd = "قوالب DVD",
    categorySpecial = "إقلاع وسعة عالية",
    items = mapOf(
        DiscTemplateId.BLANK_DATA_CD to LocalizedTemplateText(
            title = "قرص بيانات CD فارغ",
            subtitle = "ISO 9660 + Joliet • 700 MB",
            description = "مشروع ISO 9660 المستوى 2 فارغ مع دعم أسماء Joliet الطويلة وتسمية وحدة تخزين مخصصة."
        ),
        DiscTemplateId.BLANK_CD_ROM to LocalizedTemplateText(
            title = "قرص CD-ROM فارغ",
            subtitle = "ISO 9660 L1/L2/L3 • 650 MB",
            description = "تخطيط CD-ROM كلاسيكي يدعم المستوى 1 (8.3) أو المستوى 2 (31 حرفاً) أو المستوى 3."
        ),
        DiscTemplateId.VCD_2_0 to LocalizedTemplateText(
            title = "قرص فيديو (VCD 2.0)",
            subtitle = "أرشيف VCD مدمج • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "يحمل أرشيف بدء VCD المدمج (VCD/, EXT/, MPEGAV/, SEGMENT/, CDI/) مع إنشاء INFO.VCD و ENTRIES.VCD.",
            complianceNote = "الصيغ المدعومة لـ VCD / Super Audio CD: .mpg, .mpeg, .dat, .avi, .m2v. يخرج بصيغة Mode 2/XA BIN+CUE للمشغلات."
        ),
        DiscTemplateId.SVCD to LocalizedTemplateText(
            title = "قرص فيديو فائق / صوت فائق",
            subtitle = "SVCD/ + MPEG2/ • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "هيكل مجلدات Super Video CD / Super Audio CD (SVCD/, MPEG2/, EXT/, SEGMENT/) جاهز لاستيراد الفيديو والصوت.",
            complianceNote = "الصيغ المدعومة: .mpg, .mpeg, .dat, .avi, .m2v. ينتج قطاعات Mode 2/XA BIN+CUE وملف .CUE قابل للتعديل."
        ),
        DiscTemplateId.AUDIO_CD to LocalizedTemplateText(
            title = "قرص صوتي (CD-DA)",
            subtitle = ".BIN/.CUE قابل للتشغيل • WAV 16-bit وتحويل MP3/AIFF/M4A/WMA",
            description = "منشئ أقراص Audio CD بمعيار Red Book بصيغة .BIN/.CUE. دعم أصلي لـ .wav 16-bit مع تحويل دون إنترنت من .mp3 و .aiff و .m4a و .wma و .flac و .ogg.",
            complianceNote = "صوت WAV أصلي 16-bit 44.1 kHz. يتم تحويل الصوتيات الأخرى تلقائياً إلى مسارات WAV/PCM BIN+CUE. يشمل محرر البيانات الوصفية والرموز الفرعية و .CUE."
        ),
        DiscTemplateId.AUDIO_DATA_CD to LocalizedTemplateText(
            title = "مشروع قرص صوت / بيانات",
            subtitle = "مسارات مختلطة • دليل BIN/CUE",
            description = "ينظم مجلدات AUDIO_TRACKS/ و DATA/ مع إخراج خام BIN/CUE بحجم 2352 بايت للقطاع.",
            complianceNote = "ملفات .iso القياسية تمثل مسار بيانات واحداً؛ تتطلب أقراص Audio CD فهرسة مسارات BIN/CUE."
        ),
        DiscTemplateId.BLANK_DVD to LocalizedTemplateText(
            title = "قرص DVD فارغ",
            subtitle = "UDF 2.01 / Bridge • 4.7 GB",
            description = "تخطيط DVD-5 فارغ بنظام UDF أو جسر ISO 9660/UDF مع سعة قرص قابلة للتخصيص."
        ),
        DiscTemplateId.DVD_DATA_DISC to LocalizedTemplateText(
            title = "قرص بيانات DVD",
            subtitle = "UDF 2.01 + ISO Bridge • 4.7 GB",
            description = "قرص بيانات DVD شامل متوافق مع UDF 2.01 و ISO 9660 و Joliet."
        ),
        DiscTemplateId.DVD_VIDEO to LocalizedTemplateText(
            title = "DVD-Video / DVD-Audio",
            subtitle = "VIDEO_TS + AUDIO_TS • .mpg/.mpeg/.vob/.m2v • UDF 1.02",
            description = "قالب DVD-Video و DVD-Audio مع مجلدات VIDEO_TS/ و AUDIO_TS/ على نظام ملفات UDF 1.02 + ISO 9660 Bridge.",
            complianceNote = "صيغ DVD-Video / DVD-Audio المدعومة: .mpg, .mpeg, .vob, .m2v (بالإضافة إلى .ifo, .bup, .aob داخل VIDEO_TS/ أو AUDIO_TS/)."
        ),
        DiscTemplateId.BOOTABLE_DVD to LocalizedTemplateText(
            title = "قرص DVD قابل للإقلاع",
            subtitle = "El Torito + UDF Bridge • 4.7 GB",
            description = "صورة DVD قابلة للإقلاع مع إعداد سجل إقلاع El Torito وجسر ISO/UDF."
        ),
        DiscTemplateId.BOOTABLE_DATA_CD to LocalizedTemplateText(
            title = "قرص CD بيانات قابل للإقلاع",
            subtitle = "El Torito + ISO 9660 • 700 MB",
            description = "إعداد مسبق لقرص CD-R بسعة 700 MB قابل للإقلاع مع دعم سجل إقلاع El Torito."
        ),
        DiscTemplateId.BOOTABLE_DATA_DVD to LocalizedTemplateText(
            title = "قرص DVD بيانات قابل للإقلاع",
            subtitle = "El Torito + ISO/UDF • 8.5 GB",
            description = "صورة بيانات DVD-9 ثنائية الطبقة قابلة للإقلاع تدعم الأحجام الكبيرة وصور إقلاع UEFI/BIOS."
        ),
        DiscTemplateId.MIXED_DATA_DISC to LocalizedTemplateText(
            title = "قرص بيانات مختلط",
            subtitle = "ISO + Joliet + Rock Ridge + UDF",
            description = "أقصى توافق عبر أنظمة Windows و macOS وبيانات Linux POSIX."
        ),
        DiscTemplateId.SOFTWARE_INSTALL_DISC to LocalizedTemplateText(
            title = "قرص تثبيت البرامج",
            subtitle = "SETUP/ + DOCS/ + REDIST/",
            description = "تخطيط مثبّت منظم يحتوي على مجلدات SETUP/ و DOCS/ و REDIST/."
        ),
        DiscTemplateId.RECOVERY_DISC to LocalizedTemplateText(
            title = "قرص استرداد النظام",
            subtitle = "BOOT/ + RECOVERY/ + TOOLS/",
            description = "تخطيط قرص استرداد النظام مع بنية إقلاع EFI/BIOS ومجلدات أدوات الإنقاذ."
        ),
        DiscTemplateId.BLURAY_DATA_DISC to LocalizedTemplateText(
            title = "قرص بيانات Blu-ray",
            subtitle = "UDF 2.50 • 25 GB BD-R",
            description = "قرص بيانات Blu-ray عالي السعة 25 GB يستخدم إدخالات UDF 2.50 الموسعة."
        ),
        DiscTemplateId.HD_DVD_DISC to LocalizedTemplateText(
            title = "قرص HD-DVD",
            subtitle = "HVDVD_TS/ + ADV_OBJ/ • UDF 2.50 • 15 / 30 GB",
            description = "تخطيط قرص HD-DVD للفيديو والبيانات (HVDVD_TS/ و ADV_OBJ/) بنظام UDF 2.50 (15 GB SL / 30 GB DL).",
            complianceNote = "يستخدم HD-DVD بنية UDF 2.50. أضف ملفات .EVO و .MAP و .IFO داخل HVDVD_TS/ و ADV_OBJ/."
        )
    )
)

val ChineseSimplifiedTemplateStrings = TemplatesStrings(
    categoryCd = "CD 模板",
    categoryDvd = "DVD 模板",
    categorySpecial = "引导与大容量",
    items = mapOf(
        DiscTemplateId.BLANK_DATA_CD to LocalizedTemplateText(
            title = "空白数据 CD",
            subtitle = "ISO 9660 + Joliet • 700 MB",
            description = "空白 ISO 9660 Level 2 项目，支持可选 Joliet 长文件名和自定义卷标。"
        ),
        DiscTemplateId.BLANK_CD_ROM to LocalizedTemplateText(
            title = "空白 CD-ROM",
            subtitle = "ISO 9660 L1/L2/L3 • 650 MB",
            description = "经典 CD-ROM 布局，支持严格的 Level 1 (8.3)、Level 2 (31 字符) 或 Level 3。"
        ),
        DiscTemplateId.VCD_2_0 to LocalizedTemplateText(
            title = "Video CD (VCD 2.0)",
            subtitle = "内置 VCD 归档 • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "加载内置 VCD 起始目录 (VCD/, EXT/, MPEGAV/, SEGMENT/, CDI/) 并生成 INFO.VCD 与 ENTRIES.VCD。",
            complianceNote = "VCD / Super Audio CD 支持格式：.mpg、.mpeg、.dat、.avi、.m2v。输出 Mode 2/XA BIN+CUE 供硬件播放器使用。"
        ),
        DiscTemplateId.SVCD to LocalizedTemplateText(
            title = "超级 VCD / 超级音频 CD",
            subtitle = "SVCD/ + MPEG2/ • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "预设 Super Video CD / Super Audio CD 目录结构 (SVCD/, MPEG2/, EXT/, SEGMENT/)，用于导入音视频流。",
            complianceNote = "支持格式：.mpg、.mpeg、.dat、.avi、.m2v。生成 Mode 2/XA BIN+CUE 扇区与可编辑 .CUE 表。"
        ),
        DiscTemplateId.AUDIO_CD to LocalizedTemplateText(
            title = "音乐 CD (CD-DA)",
            subtitle = "可播放 .BIN/.CUE • 16-bit WAV 与 MP3/AIFF/M4A/WMA 转换",
            description = "Red Book 音乐 CD 创建器，输出 .BIN/.CUE。原生支持 16-bit .wav，并支持离线转换 .mp3、.aiff/.aif、.m4a、.wma、.flac 与 .ogg。",
            complianceNote = "原生支持 16-bit 44.1 kHz WAV (.wav)。其他音频自动转为 16-bit 立体声 WAV / PCM BIN+CUE 音轨，含元数据、子码与 .CUE 编辑器。"
        ),
        DiscTemplateId.AUDIO_DATA_CD to LocalizedTemplateText(
            title = "音频 / 数据混合 CD",
            subtitle = "混合轨道 • BIN/CUE 指南",
            description = "组织 AUDIO_TRACKS/ 和 DATA/ 文件夹，并以 BIN/CUE 原始 2352 字节扇区输出。",
            complianceNote = "标准 .iso 文件仅表示单个数据轨；音乐 CD 需要 BIN/CUE 音轨索引。"
        ),
        DiscTemplateId.BLANK_DVD to LocalizedTemplateText(
            title = "空白 DVD",
            subtitle = "UDF 2.01 / 桥接 • 4.7 GB",
            description = "空白 UDF 或 ISO 9660/UDF 桥接 DVD-5 布局，支持自定义光盘容量。"
        ),
        DiscTemplateId.DVD_DATA_DISC to LocalizedTemplateText(
            title = "DVD 数据光盘",
            subtitle = "UDF 2.01 + ISO 桥接 • 4.7 GB",
            description = "具备 UDF 2.01 + ISO 9660 + Joliet 兼容性的通用 DVD 数据光盘。"
        ),
        DiscTemplateId.DVD_VIDEO to LocalizedTemplateText(
            title = "DVD-Video / DVD-Audio",
            subtitle = "VIDEO_TS + AUDIO_TS • .mpg/.mpeg/.vob/.m2v • UDF 1.02",
            description = "在 UDF 1.02 + ISO 9660 桥接文件系统上创建包含 VIDEO_TS/ 和 AUDIO_TS/ 的 DVD 影音模板。",
            complianceNote = "支持的 DVD-Video / DVD-Audio 格式：.mpg、.mpeg、.vob、.m2v（以及 VIDEO_TS/ 或 AUDIO_TS/ 内的 .ifo、.bup、.aob）。"
        ),
        DiscTemplateId.BOOTABLE_DVD to LocalizedTemplateText(
            title = "可引导 DVD",
            subtitle = "El Torito + UDF 桥接 • 4.7 GB",
            description = "带有 El Torito 引导目录配置和 ISO/UDF 桥接的可引导 DVD 镜像。"
        ),
        DiscTemplateId.BOOTABLE_DATA_CD to LocalizedTemplateText(
            title = "可引导数据 CD",
            subtitle = "El Torito + ISO 9660 • 700 MB",
            description = "支持 El Torito 引导目录的可引导 700 MB CD-R 预设。"
        ),
        DiscTemplateId.BOOTABLE_DATA_DVD to LocalizedTemplateText(
            title = "可引导数据 DVD",
            subtitle = "El Torito + ISO/UDF • 8.5 GB",
            description = "支持大容量数据及 UEFI/BIOS 引导镜像的双层 DVD-9 可引导数据镜像。"
        ),
        DiscTemplateId.MIXED_DATA_DISC to LocalizedTemplateText(
            title = "混合数据光盘",
            subtitle = "ISO + Joliet + Rock Ridge + UDF",
            description = "为 Windows、macOS 和 Linux POSIX 元数据提供最高跨平台兼容性。"
        ),
        DiscTemplateId.SOFTWARE_INSTALL_DISC to LocalizedTemplateText(
            title = "软件安装光盘",
            subtitle = "SETUP/ + DOCS/ + REDIST/",
            description = "包含 SETUP/、DOCS/ 和 REDIST/ 文件夹的结构化安装光盘布局。"
        ),
        DiscTemplateId.RECOVERY_DISC to LocalizedTemplateText(
            title = "系统恢复光盘",
            subtitle = "BOOT/ + RECOVERY/ + TOOLS/",
            description = "具有 EFI/BIOS 引导结构和救援工具文件夹的系统恢复光盘布局。"
        ),
        DiscTemplateId.BLURAY_DATA_DISC to LocalizedTemplateText(
            title = "蓝光数据光盘",
            subtitle = "UDF 2.50 • 25 GB BD-R",
            description = "使用 UDF 2.50 扩展文件项的大容量 25 GB 蓝光数据光盘。"
        ),
        DiscTemplateId.HD_DVD_DISC to LocalizedTemplateText(
            title = "HD-DVD 光盘",
            subtitle = "HVDVD_TS/ + ADV_OBJ/ • UDF 2.50 • 15 / 30 GB",
            description = "使用 UDF 2.50（15 GB 单层 / 30 GB 双层）的 HD-DVD 视频/数据光盘布局 (HVDVD_TS/ 与 ADV_OBJ/)。",
            complianceNote = "HD-DVD 采用 UDF 2.50 卷结构。请将 .EVO、.MAP 与 .IFO 文件放入 HVDVD_TS/ 和 ADV_OBJ/。"
        )
    )
)

val ChineseTraditionalTemplateStrings = TemplatesStrings(
    categoryCd = "CD 範本",
    categoryDvd = "DVD 範本",
    categorySpecial = "開機與大容量",
    items = mapOf(
        DiscTemplateId.BLANK_DATA_CD to LocalizedTemplateText(
            title = "空白資料 CD",
            subtitle = "ISO 9660 + Joliet • 700 MB",
            description = "空白 ISO 9660 Level 2 專案，支援選用 Joliet 長檔名與自訂磁碟區標籤。"
        ),
        DiscTemplateId.BLANK_CD_ROM to LocalizedTemplateText(
            title = "空白 CD-ROM",
            subtitle = "ISO 9660 L1/L2/L3 • 650 MB",
            description = "經典 CD-ROM 配置，支援嚴格 Level 1 (8.3)、Level 2 (31 字元) 或 Level 3。"
        ),
        DiscTemplateId.VCD_2_0 to LocalizedTemplateText(
            title = "Video CD (VCD 2.0)",
            subtitle = "內建 VCD 封存檔 • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "載入內建 VCD 起始結構 (VCD/, EXT/, MPEGAV/, SEGMENT/, CDI/) 並產生 INFO.VCD 與 ENTRIES.VCD。",
            complianceNote = "VCD / Super Audio CD 支援格式：.mpg、.mpeg、.dat、.avi、.m2v。輸出 Mode 2/XA BIN+CUE 供硬體播放器使用。"
        ),
        DiscTemplateId.SVCD to LocalizedTemplateText(
            title = "超級 VCD / 超級音訊 CD",
            subtitle = "SVCD/ + MPEG2/ • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "為影音串流匯入準備的 Super Video CD / Super Audio CD 目錄結構 (SVCD/, MPEG2/, EXT/, SEGMENT/)。",
            complianceNote = "支援格式：.mpg、.mpeg、.dat、.avi、.m2v。產生 Mode 2/XA BIN+CUE 磁區與可編輯 .CUE 檔。"
        ),
        DiscTemplateId.AUDIO_CD to LocalizedTemplateText(
            title = "音樂 CD (CD-DA)",
            subtitle = "可播放 .BIN/.CUE • 16-bit WAV 與 MP3/AIFF/M4A/WMA 轉換",
            description = "Red Book 音樂 CD 建立器，輸出 .BIN/.CUE。原生支援 16-bit .wav 與離線轉換 .mp3、.aiff/.aif、.m4a、.wma、.flac 及 .ogg。",
            complianceNote = "原生 16-bit 44.1 kHz WAV (.wav)。其他音訊自動轉換為 16-bit 立體聲 WAV / PCM BIN+CUE 音軌。含中繼資料、子碼與 .CUE 編輯器。"
        ),
        DiscTemplateId.AUDIO_DATA_CD to LocalizedTemplateText(
            title = "音樂 / 資料混合 CD",
            subtitle = "混合音軌 • BIN/CUE 指南",
            description = "整理 AUDIO_TRACKS/ 與 DATA/ 資料夾，並以 BIN/CUE 原始 2352 位元組磁區輸出。",
            complianceNote = "標準 .iso 檔案僅代表單一資料軌；音樂 CD 需要 BIN/CUE 音軌索引。"
        ),
        DiscTemplateId.BLANK_DVD to LocalizedTemplateText(
            title = "空白 DVD",
            subtitle = "UDF 2.01 / 橋接 • 4.7 GB",
            description = "空白 UDF 或 ISO 9660/UDF 橋接 DVD-5 配置，支援自訂光碟容量。"
        ),
        DiscTemplateId.DVD_DATA_DISC to LocalizedTemplateText(
            title = "DVD 資料光碟",
            subtitle = "UDF 2.01 + ISO 橋接 • 4.7 GB",
            description = "具備 UDF 2.01 + ISO 9660 + Joliet 相容性的通用 DVD 資料光碟。"
        ),
        DiscTemplateId.DVD_VIDEO to LocalizedTemplateText(
            title = "DVD-Video / DVD-Audio",
            subtitle = "VIDEO_TS + AUDIO_TS • .mpg/.mpeg/.vob/.m2v • UDF 1.02",
            description = "基於 UDF 1.02 + ISO 9660 橋接檔案系統的 DVD-Video 與 DVD-Audio 範本 (含 VIDEO_TS/ 與 AUDIO_TS/)。",
            complianceNote = "支援的 DVD-Video / DVD-Audio 格式：.mpg、.mpeg、.vob、.m2v（及 VIDEO_TS/ 或 AUDIO_TS/ 內的 .ifo、.bup、.aob）。"
        ),
        DiscTemplateId.BOOTABLE_DVD to LocalizedTemplateText(
            title = "可開機 DVD",
            subtitle = "El Torito + UDF 橋接 • 4.7 GB",
            description = "具備 El Torito 開機目錄設定與 ISO/UDF 橋接的可開機 DVD 映像。"
        ),
        DiscTemplateId.BOOTABLE_DATA_CD to LocalizedTemplateText(
            title = "可開機資料 CD",
            subtitle = "El Torito + ISO 9660 • 700 MB",
            description = "支援 El Torito 開機目錄的可開機 700 MB CD-R 預設。"
        ),
        DiscTemplateId.BOOTABLE_DATA_DVD to LocalizedTemplateText(
            title = "可開機資料 DVD",
            subtitle = "El Torito + ISO/UDF • 8.5 GB",
            description = "支援大容量資料及 UEFI/BIOS 開機映像的雙層 DVD-9 可開機資料映像。"
        ),
        DiscTemplateId.MIXED_DATA_DISC to LocalizedTemplateText(
            title = "混合資料光碟",
            subtitle = "ISO + Joliet + Rock Ridge + UDF",
            description = "為 Windows、macOS 與 Linux POSIX 中繼資料提供最佳跨平台相容性。"
        ),
        DiscTemplateId.SOFTWARE_INSTALL_DISC to LocalizedTemplateText(
            title = "軟體安裝光碟",
            subtitle = "SETUP/ + DOCS/ + REDIST/",
            description = "包含 SETUP/、DOCS/ 與 REDIST/ 資料夾的結構化安裝光碟配置。"
        ),
        DiscTemplateId.RECOVERY_DISC to LocalizedTemplateText(
            title = "系統救援光碟",
            subtitle = "BOOT/ + RECOVERY/ + TOOLS/",
            description = "具有 EFI/BIOS 開機結構與救援工具資料夾的系統還原光碟配置。"
        ),
        DiscTemplateId.BLURAY_DATA_DISC to LocalizedTemplateText(
            title = "藍光資料光碟",
            subtitle = "UDF 2.50 • 25 GB BD-R",
            description = "使用 UDF 2.50 延伸檔案項目的大容量 25 GB 藍光資料光碟。"
        ),
        DiscTemplateId.HD_DVD_DISC to LocalizedTemplateText(
            title = "HD-DVD 光碟",
            subtitle = "HVDVD_TS/ + ADV_OBJ/ • UDF 2.50 • 15 / 30 GB",
            description = "採用 UDF 2.50（15 GB 單層 / 30 GB 雙層）的 HD-DVD 視訊/資料光碟架構 (HVDVD_TS/ 與 ADV_OBJ/)。",
            complianceNote = "HD-DVD 使用 UDF 2.50 卷冊結構。請將 .EVO、.MAP 與 .IFO 檔案放入 HVDVD_TS/ 與 ADV_OBJ/。"
        )
    )
)

val HindiTemplateStrings = TemplatesStrings(
    categoryCd = "CD टेम्पलेट्स",
    categoryDvd = "DVD टेम्पलेट्स",
    categorySpecial = "बूट और उच्च क्षमता",
    items = mapOf(
        DiscTemplateId.BLANK_DATA_CD to LocalizedTemplateText(
            title = "खाली डेटा CD",
            subtitle = "ISO 9660 + Joliet • 700 MB",
            description = "वैकल्पिक Joliet लंबे फ़ाइल नाम और कस्टम वॉल्यूम लेबल के साथ खाली ISO 9660 लेवल 2 प्रोजेक्ट।"
        ),
        DiscTemplateId.BLANK_CD_ROM to LocalizedTemplateText(
            title = "खाली CD-ROM",
            subtitle = "ISO 9660 L1/L2/L3 • 650 MB",
            description = "लेवल 1 (8.3), लेवल 2 (31 वर्ण) या लेवल 3 का समर्थन करने वाला क्लासिक CD-ROM लेआउट।"
        ),
        DiscTemplateId.VCD_2_0 to LocalizedTemplateText(
            title = "Video CD (VCD 2.0)",
            subtitle = "बंडल VCD आर्काइव • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "INFO.VCD और ENTRIES.VCD निर्माण के साथ बंडल VCD स्टार्टर आर्काइव (VCD/, EXT/, MPEGAV/, SEGMENT/, CDI/) लोड करता है।",
            complianceNote = "VCD / Super Audio CD के लिए समर्थित प्रारूप: .mpg, .mpeg, .dat, .avi, .m2v। हार्डवेयर प्लेयर के लिए Mode 2/XA BIN+CUE आउटपुट।"
        ),
        DiscTemplateId.SVCD to LocalizedTemplateText(
            title = "सुपर वीडियो CD / सुपर ऑडियो CD",
            subtitle = "SVCD/ + MPEG2/ • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "वीडियो/ऑडियो स्ट्रीम आयात के लिए तैयार Super Video CD / Super Audio CD फ़ोल्डर संरचना।",
            complianceNote = "समर्थित प्रारूप: .mpg, .mpeg, .dat, .avi, .m2v। Mode 2/XA BIN+CUE सेक्टर और संपादन योग्य .CUE शीट बनाता है।"
        ),
        DiscTemplateId.AUDIO_CD to LocalizedTemplateText(
            title = "ऑडियो CD (CD-DA)",
            subtitle = "चलाने योग्य .BIN/.CUE • 16-बिट WAV और MP3/AIFF/M4A/WMA कन्वर्ट",
            description = ".BIN/.CUE आउटपुट के साथ Red Book ऑडियो CD निर्माता। मूल .wav (16-बिट) और .mp3, .aiff, .m4a, .wma, .flac, .ogg का ऑफ़लाइन रूपांतरण।",
            complianceNote = "मूल 16-बिट 44.1 kHz WAV (.wav)। अन्य ऑडियो स्वतः 16-बिट स्टीरियो WAV / PCM BIN+CUE ट्रैक में बदल जाते हैं। मेटाडेटा और .CUE संपादक शामिल।"
        ),
        DiscTemplateId.AUDIO_DATA_CD to LocalizedTemplateText(
            title = "ऑडियो / डेटा CD प्रोजेक्ट",
            subtitle = "मिश्रित ट्रैक • BIN/CUE गाइड",
            description = "ट्रैक-आधारित मीडिया के लिए रॉ 2352-बाइट BIN/CUE आउटपुट के साथ AUDIO_TRACKS/ और DATA/ फ़ोल्डर व्यवस्थित करता है।",
            complianceNote = "मानक .iso फ़ाइलें केवल एक डेटा ट्रैक दर्शाती हैं; ऑडियो CD के लिए BIN/CUE ट्रैक अनुक्रमण आवश्यक है।"
        ),
        DiscTemplateId.BLANK_DVD to LocalizedTemplateText(
            title = "खाली DVD",
            subtitle = "UDF 2.01 / ब्रिज • 4.7 GB",
            description = "कॉन्फ़िगर करने योग्य डिस्क क्षमता के साथ खाली UDF या ISO 9660/UDF ब्रिज DVD-5 लेआउट।"
        ),
        DiscTemplateId.DVD_DATA_DISC to LocalizedTemplateText(
            title = "DVD डेटा डिस्क",
            subtitle = "UDF 2.01 + ISO ब्रिज • 4.7 GB",
            description = "UDF 2.01 + ISO 9660 + Joliet संगतता के साथ सार्वभौमिक DVD डेटा डिस्क।"
        ),
        DiscTemplateId.DVD_VIDEO to LocalizedTemplateText(
            title = "DVD-वीडियो / DVD-ऑडियो",
            subtitle = "VIDEO_TS + AUDIO_TS • .mpg/.mpeg/.vob/.m2v • UDF 1.02",
            description = "UDF 1.02 + ISO 9660 ब्रिज फ़ाइल सिस्टम पर VIDEO_TS/ और AUDIO_TS/ के साथ DVD-वीडियो और DVD-ऑडियो टेम्पलेट।",
            complianceNote = "समर्थित प्रारूप: .mpg, .mpeg, .vob, .m2v (और VIDEO_TS/ या AUDIO_TS/ के भीतर .ifo, .bup, .aob)।"
        ),
        DiscTemplateId.BOOTABLE_DVD to LocalizedTemplateText(
            title = "बूटेबल DVD",
            subtitle = "El Torito + UDF ब्रिज • 4.7 GB",
            description = "El Torito बूट कैटलॉग और ISO/UDF ब्रिज के साथ बूटेबल DVD इमेज।"
        ),
        DiscTemplateId.BOOTABLE_DATA_CD to LocalizedTemplateText(
            title = "बूटेबल डेटा CD",
            subtitle = "El Torito + ISO 9660 • 700 MB",
            description = "El Torito बूट कैटलॉग समर्थन के साथ बूटेबल 700 MB CD-R प्रीसेट।"
        ),
        DiscTemplateId.BOOTABLE_DATA_DVD to LocalizedTemplateText(
            title = "बूटेबल डेटा DVD",
            subtitle = "El Torito + ISO/UDF • 8.5 GB",
            description = "बड़े डेटा और UEFI/BIOS बूट इमेज का समर्थन करने वाली डुअल-लेयर DVD-9 बूटेबल इमेज।"
        ),
        DiscTemplateId.MIXED_DATA_DISC to LocalizedTemplateText(
            title = "मिश्रित डेटा डिस्क",
            subtitle = "ISO + Joliet + Rock Ridge + UDF",
            description = "Windows, macOS और Linux POSIX मेटाडेटा के साथ अधिकतम क्रॉस-OS संगतता।"
        ),
        DiscTemplateId.SOFTWARE_INSTALL_DISC to LocalizedTemplateText(
            title = "सॉफ़्टवेयर इंस्टॉलेशन डिस्क",
            subtitle = "SETUP/ + DOCS/ + REDIST/",
            description = "बायनरी के लिए तैयार SETUP/, DOCS/ और REDIST/ फ़ोल्डर के साथ संरचित इंस्टॉलर लेआउट।"
        ),
        DiscTemplateId.RECOVERY_DISC to LocalizedTemplateText(
            title = "रिकवरी डिस्क",
            subtitle = "BOOT/ + RECOVERY/ + TOOLS/",
            description = "EFI/BIOS बूट संरचना और बचाव टूल फ़ोल्डर के साथ सिस्टम रिकवरी डिस्क लेआउट।"
        ),
        DiscTemplateId.BLURAY_DATA_DISC to LocalizedTemplateText(
            title = "ब्लू-रे डेटा डिस्क",
            subtitle = "UDF 2.50 • 25 GB BD-R",
            description = "UDF 2.50 एक्सटेंडेड फ़ाइल एंट्रीज़ का उपयोग करने वाली उच्च क्षमता वाली 25 GB ब्लू-रे डेटा डिस्क।"
        ),
        DiscTemplateId.HD_DVD_DISC to LocalizedTemplateText(
            title = "HD-DVD डिस्क",
            subtitle = "HVDVD_TS/ + ADV_OBJ/ • UDF 2.50 • 15 / 30 GB",
            description = "UDF 2.50 (15 GB SL / 30 GB DL) पर आधारित HD-DVD वीडियो/डेटा डिस्क लेआउट (HVDVD_TS/ और ADV_OBJ/)।",
            complianceNote = "HD-DVD में UDF 2.50 संरचना का उपयोग होता है। HVDVD_TS/ और ADV_OBJ/ में .EVO, .MAP व .IFO फ़ाइलें जोड़ें।"
        )
    )
)

val IndonesianTemplateStrings = TemplatesStrings(
    categoryCd = "Templat CD",
    categoryDvd = "Templat DVD",
    categorySpecial = "Boot & Kapasitas Besar",
    items = mapOf(
        DiscTemplateId.BLANK_DATA_CD to LocalizedTemplateText(
            title = "CD Data Kosong",
            subtitle = "ISO 9660 + Joliet • 700 MB",
            description = "Proyek ISO 9660 Level 2 kosong dengan nama file panjang Joliet opsional dan label volume khusus."
        ),
        DiscTemplateId.BLANK_CD_ROM to LocalizedTemplateText(
            title = "CD-ROM Kosong",
            subtitle = "ISO 9660 L1/L2/L3 • 650 MB",
            description = "Tata letak CD-ROM klasik yang mendukung Level 1 (8.3), Level 2 (31 karakter), atau Level 3."
        ),
        DiscTemplateId.VCD_2_0 to LocalizedTemplateText(
            title = "Video CD (VCD 2.0)",
            subtitle = "Arsip VCD Bawaan • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Memuat arsip awal VCD bawaan (VCD/, EXT/, MPEGAV/, SEGMENT/, CDI/) beserta pembuatan INFO.VCD & ENTRIES.VCD.",
            complianceNote = "Format yang didukung untuk VCD / Super Audio CD: .mpg, .mpeg, .dat, .avi, .m2v. Output Mode 2/XA BIN+CUE untuk pemutar fisik."
        ),
        DiscTemplateId.SVCD to LocalizedTemplateText(
            title = "Super Video CD / Super Audio CD",
            subtitle = "SVCD/ + MPEG2/ • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Struktur direktori Super Video CD / Super Audio CD (SVCD/, MPEG2/, EXT/, SEGMENT/) siap untuk impor stream video/audio.",
            complianceNote = "Format yang didukung: .mpg, .mpeg, .dat, .avi, .m2v. Menghasilkan sektor Mode 2/XA BIN+CUE & lembar .CUE yang dapat diedit."
        ),
        DiscTemplateId.AUDIO_CD to LocalizedTemplateText(
            title = "Audio CD (CD-DA)",
            subtitle = ".BIN/.CUE Siap Putar • 16-bit WAV & Konversi MP3/AIFF/M4A/WMA",
            description = "Pembuat Audio CD Red Book dengan output .BIN/.CUE. Dukungan native .wav (16-bit) serta konversi offline dari .mp3, .aiff/.aif, .m4a, .wma, .flac & .ogg.",
            complianceNote = "WAV native 16-bit 44,1 kHz (.wav). Audio lain otomatis dikonversi ke trek WAV/PCM BIN+CUE. Dilengkapi editor Metadata, Subkode & .CUE."
        ),
        DiscTemplateId.AUDIO_DATA_CD to LocalizedTemplateText(
            title = "Proyek CD Audio / Data",
            subtitle = "Trek Campuran • Panduan BIN/CUE",
            description = "Mengatur folder AUDIO_TRACKS/ dan DATA/ dengan output sektor mentah BIN/CUE 2352 byte untuk media optik berbasis trek.",
            complianceNote = "File .iso standar hanya mewakili satu trek data; Audio CD memerlukan pengindeksan trek BIN/CUE untuk trek audio PCM."
        ),
        DiscTemplateId.BLANK_DVD to LocalizedTemplateText(
            title = "DVD Kosong",
            subtitle = "UDF 2.01 / Bridge • 4,7 GB",
            description = "Tata letak DVD-5 UDF atau ISO 9660/UDF Bridge kosong dengan kapasitas disk yang dapat diatur."
        ),
        DiscTemplateId.DVD_DATA_DISC to LocalizedTemplateText(
            title = "Disk Data DVD",
            subtitle = "UDF 2.01 + ISO Bridge • 4,7 GB",
            description = "Disk data DVD universal dengan kompatibilitas UDF 2.01 + ISO 9660 + Joliet."
        ),
        DiscTemplateId.DVD_VIDEO to LocalizedTemplateText(
            title = "DVD-Video / DVD-Audio",
            subtitle = "VIDEO_TS + AUDIO_TS • .mpg/.mpeg/.vob/.m2v • UDF 1.02",
            description = "Templat DVD-Video & DVD-Audio dengan VIDEO_TS/ dan AUDIO_TS/ pada sistem file UDF 1.02 + ISO 9660 Bridge.",
            complianceNote = "Format DVD-Video / DVD-Audio yang didukung: .mpg, .mpeg, .vob, .m2v (serta .ifo, .bup, .aob di dalam VIDEO_TS/ atau AUDIO_TS/)."
        ),
        DiscTemplateId.BOOTABLE_DVD to LocalizedTemplateText(
            title = "DVD Bootable",
            subtitle = "El Torito + UDF Bridge • 4,7 GB",
            description = "Image DVD bootable dengan konfigurasi katalog boot El Torito dan ISO/UDF Bridge."
        ),
        DiscTemplateId.BOOTABLE_DATA_CD to LocalizedTemplateText(
            title = "CD Data Bootable",
            subtitle = "El Torito + ISO 9660 • 700 MB",
            description = "Prasetel CD-R 700 MB bootable dengan dukungan katalog boot El Torito."
        ),
        DiscTemplateId.BOOTABLE_DATA_DVD to LocalizedTemplateText(
            title = "DVD Data Bootable",
            subtitle = "El Torito + ISO/UDF • 8,5 GB",
            description = "Image data bootable DVD-9 dua lapis yang mendukung payload besar dan image boot UEFI/BIOS."
        ),
        DiscTemplateId.MIXED_DATA_DISC to LocalizedTemplateText(
            title = "Disk Data Campuran",
            subtitle = "ISO + Joliet + Rock Ridge + UDF",
            description = "Kompatibilitas lintas-OS maksimal untuk metadata Windows, macOS, dan Linux POSIX."
        ),
        DiscTemplateId.SOFTWARE_INSTALL_DISC to LocalizedTemplateText(
            title = "Disk Instalasi Perangkat Lunak",
            subtitle = "SETUP/ + DOCS/ + REDIST/",
            description = "Tata letak penginstal terstruktur dengan folder SETUP/, DOCS/, dan REDIST/."
        ),
        DiscTemplateId.RECOVERY_DISC to LocalizedTemplateText(
            title = "Disk Pemulihan",
            subtitle = "BOOT/ + RECOVERY/ + TOOLS/",
            description = "Tata letak disk pemulihan sistem dengan struktur boot EFI/BIOS dan folder utilitas penyelamatan."
        ),
        DiscTemplateId.BLURAY_DATA_DISC to LocalizedTemplateText(
            title = "Disk Data Blu-ray",
            subtitle = "UDF 2.50 • 25 GB BD-R",
            description = "Disk data Blu-ray 25 GB berkapasitas besar menggunakan UDF 2.50 Extended File Entries."
        ),
        DiscTemplateId.HD_DVD_DISC to LocalizedTemplateText(
            title = "Disk HD-DVD",
            subtitle = "HVDVD_TS/ + ADV_OBJ/ • UDF 2.50 • 15 / 30 GB",
            description = "Tata letak disk video/data HD-DVD (HVDVD_TS/ & ADV_OBJ/) dengan format UDF 2.50 (15 GB SL / 30 GB DL).",
            complianceNote = "HD-DVD menggunakan struktur UDF 2.50. Tambahkan berkas .EVO, .MAP, dan .IFO ke HVDVD_TS/ serta ADV_OBJ/."
        )
    )
)

val MalayTemplateStrings = TemplatesStrings(
    categoryCd = "Templat CD",
    categoryDvd = "Templat DVD",
    categorySpecial = "But & Kapasiti Tinggi",
    items = IndonesianTemplateStrings.items + mapOf(
        DiscTemplateId.BLANK_DATA_CD to LocalizedTemplateText(
            title = "CD Data Kosong",
            subtitle = "ISO 9660 + Joliet • 700 MB",
            description = "Projek ISO 9660 Tahap 2 kosong dengan nama fail panjang Joliet pilihan dan label volum tersuai."
        ),
        DiscTemplateId.DVD_DATA_DISC to LocalizedTemplateText(
            title = "Cakera Data DVD",
            subtitle = "UDF 2.01 + ISO Bridge • 4.7 GB",
            description = "Cakera data DVD universal dengan keserasian UDF 2.01 + ISO 9660 + Joliet."
        ),
        DiscTemplateId.SOFTWARE_INSTALL_DISC to LocalizedTemplateText(
            title = "Cakera Pemasangan Perisian",
            subtitle = "SETUP/ + DOCS/ + REDIST/",
            description = "Susun atur pemasang berstruktur dengan folder SETUP/, DOCS/, dan REDIST/."
        ),
        DiscTemplateId.RECOVERY_DISC to LocalizedTemplateText(
            title = "Cakera Pemulihan",
            subtitle = "BOOT/ + RECOVERY/ + TOOLS/",
            description = "Susun atur cakera pemulihan sistem dengan struktur but EFI/BIOS dan folder utiliti penyelamat."
        ),
        DiscTemplateId.BLURAY_DATA_DISC to LocalizedTemplateText(
            title = "Cakera Data Blu-ray",
            subtitle = "UDF 2.50 • 25 GB BD-R",
            description = "Cakera data Blu-ray 25 GB berkapasiti tinggi menggunakan Entri Fail Lanjutan UDF 2.50."
        ),
        DiscTemplateId.HD_DVD_DISC to LocalizedTemplateText(
            title = "Cakera HD-DVD",
            subtitle = "HVDVD_TS/ + ADV_OBJ/ • UDF 2.50 • 15 / 30 GB",
            description = "Susun atur cakera video/data HD-DVD (HVDVD_TS/ & ADV_OBJ/) dengan UDF 2.50 (15 GB SL / 30 GB DL).",
            complianceNote = "HD-DVD menggunakan struktur UDF 2.50. Letakkan fail .EVO, .MAP dan .IFO di dalam HVDVD_TS/ serta ADV_OBJ/."
        )
    )
)

val JapaneseTemplateStrings = TemplatesStrings(
    categoryCd = "CD テンプレート",
    categoryDvd = "DVD テンプレート",
    categorySpecial = "ブート・大容量",
    items = mapOf(
        DiscTemplateId.BLANK_DATA_CD to LocalizedTemplateText(
            title = "空のデータ CD",
            subtitle = "ISO 9660 + Joliet • 700 MB",
            description = "Joliet 長いファイル名とカスタムボリュームラベルに対応した空の ISO 9660 レベル 2 プロジェクト。"
        ),
        DiscTemplateId.BLANK_CD_ROM to LocalizedTemplateText(
            title = "空の CD-ROM",
            subtitle = "ISO 9660 L1/L2/L3 • 650 MB",
            description = "厳格な Level 1 (8.3)、Level 2 (31文字)、または Level 3 に対応したクラシック CD-ROM レイアウト。"
        ),
        DiscTemplateId.VCD_2_0 to LocalizedTemplateText(
            title = "ビデオ CD (VCD 2.0)",
            subtitle = "内蔵 VCD アーカイブ • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "内蔵 VCD スターターアーカイブ (VCD/, EXT/, MPEGAV/, SEGMENT/, CDI/) を読み込み、INFO.VCD と ENTRIES.VCD を生成します。",
            complianceNote = "VCD / Super Audio CD 対応形式: .mpg, .mpeg, .dat, .avi, .m2v。実機プレーヤー向けに Mode 2/XA BIN+CUE で出力します。"
        ),
        DiscTemplateId.SVCD to LocalizedTemplateText(
            title = "スーパービデオ CD / スーパーオーディオ CD",
            subtitle = "SVCD/ + MPEG2/ • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "映像・音声ストリーム取込用の Super Video CD / Super Audio CD フォルダ構成 (SVCD/, MPEG2/, EXT/, SEGMENT/)。",
            complianceNote = "対応形式: .mpg, .mpeg, .dat, .avi, .m2v。Mode 2/XA BIN+CUE セクタと編集可能な .CUE シートを生成します。"
        ),
        DiscTemplateId.AUDIO_CD to LocalizedTemplateText(
            title = "オーディオ CD (CD-DA)",
            subtitle = "再生可能 .BIN/.CUE • 16-bit WAV & MP3/AIFF/M4A/WMA 変換",
            description = ".BIN/.CUE を出力する Red Book オーディオ CD 作成ツール。16-bit .wav ネイティブ対応と .mp3, .aiff/.aif, .m4a, .wma, .flac, .ogg のオフライン変換に対応。",
            complianceNote = "ネイティブ 16-bit 44.1 kHz WAV (.wav)。その他の音声は自動的に 16-bit ステレオ WAV / PCM BIN+CUE トラックへ変換されます。メタデータ・サブコード・.CUE エディター付き。"
        ),
        DiscTemplateId.AUDIO_DATA_CD to LocalizedTemplateText(
            title = "オーディオ / データ混合 CD",
            subtitle = "ミックストラック • BIN/CUE ガイド",
            description = "AUDIO_TRACKS/ と DATA/ フォルダを整理し、トラック対応の 2352 バイト生 BIN/CUE セクタで出力します。",
            complianceNote = "標準の .iso ファイルは単一データトラックのみ表現します。オーディオ CD には BIN/CUE トラック索引が必要です。"
        ),
        DiscTemplateId.BLANK_DVD to LocalizedTemplateText(
            title = "空の DVD",
            subtitle = "UDF 2.01 / ブリッジ • 4.7 GB",
            description = "ディスク容量を設定できる空の UDF または ISO 9660/UDF ブリッジ DVD-5 レイアウト。"
        ),
        DiscTemplateId.DVD_DATA_DISC to LocalizedTemplateText(
            title = "DVD データディスク",
            subtitle = "UDF 2.01 + ISO ブリッジ • 4.7 GB",
            description = "UDF 2.01 + ISO 9660 + Joliet 互換の汎用 DVD データディスク。"
        ),
        DiscTemplateId.DVD_VIDEO to LocalizedTemplateText(
            title = "DVD-Video / DVD-Audio",
            subtitle = "VIDEO_TS + AUDIO_TS • .mpg/.mpeg/.vob/.m2v • UDF 1.02",
            description = "UDF 1.02 + ISO 9660 ブリッジファイルシステム上の VIDEO_TS/ と AUDIO_TS/ を備えた DVD-Video & DVD-Audio テンプレート。",
            complianceNote = "対応 DVD-Video / DVD-Audio 形式: .mpg, .mpeg, .vob, .m2v (VIDEO_TS/ または AUDIO_TS/ 内の .ifo, .bup, .aob も可)。"
        ),
        DiscTemplateId.BOOTABLE_DVD to LocalizedTemplateText(
            title = "ブータブル DVD",
            subtitle = "El Torito + UDF ブリッジ • 4.7 GB",
            description = "El Torito ブートカタログ設定と ISO/UDF ブリッジを備えた起動可能 DVD イメージ。"
        ),
        DiscTemplateId.BOOTABLE_DATA_CD to LocalizedTemplateText(
            title = "ブータブルデータ CD",
            subtitle = "El Torito + ISO 9660 • 700 MB",
            description = "El Torito ブートカタログ対応の起動可能 700 MB CD-R プリセット。"
        ),
        DiscTemplateId.BOOTABLE_DATA_DVD to LocalizedTemplateText(
            title = "ブータブルデータ DVD",
            subtitle = "El Torito + ISO/UDF • 8.5 GB",
            description = "大容量データおよび UEFI/BIOS ブートイメージに対応した2層 DVD-9 起動可能イメージ。"
        ),
        DiscTemplateId.MIXED_DATA_DISC to LocalizedTemplateText(
            title = "混合データディスク",
            subtitle = "ISO + Joliet + Rock Ridge + UDF",
            description = "Windows、macOS、Linux POSIX メタデータ間の最大互換性を実現。"
        ),
        DiscTemplateId.SOFTWARE_INSTALL_DISC to LocalizedTemplateText(
            title = "ソフトウェア導入ディスク",
            subtitle = "SETUP/ + DOCS/ + REDIST/",
            description = "SETUP/、DOCS/、REDIST/ フォルダを備えた構造化インストーラーレイアウト。"
        ),
        DiscTemplateId.RECOVERY_DISC to LocalizedTemplateText(
            title = "リカバリーディスク",
            subtitle = "BOOT/ + RECOVERY/ + TOOLS/",
            description = "EFI/BIOS ブート構造と復旧ユーティリティフォルダを備えたシステム回復ディスク構成。"
        ),
        DiscTemplateId.BLURAY_DATA_DISC to LocalizedTemplateText(
            title = "Blu-ray データディスク",
            subtitle = "UDF 2.50 • 25 GB BD-R",
            description = "UDF 2.50 拡張ファイルエントリを使用する大容量 25 GB Blu-ray データディスク。"
        ),
        DiscTemplateId.HD_DVD_DISC to LocalizedTemplateText(
            title = "HD-DVD ディスク",
            subtitle = "HVDVD_TS/ + ADV_OBJ/ • UDF 2.50 • 15 / 30 GB",
            description = "UDF 2.50 (15 GB SL / 30 GB DL) 形式の HD-DVD ビデオ/データディスク構造 (HVDVD_TS/ & ADV_OBJ/)。",
            complianceNote = "HD-DVD は UDF 2.50 ボリューム構造を使用します。.EVO、.MAP、.IFO ファイルを HVDVD_TS/ と ADV_OBJ/ に配置してください。"
        )
    )
)

val KoreanTemplateStrings = TemplatesStrings(
    categoryCd = "CD 템플릿",
    categoryDvd = "DVD 템플릿",
    categorySpecial = "부팅 및 대용량",
    items = mapOf(
        DiscTemplateId.BLANK_DATA_CD to LocalizedTemplateText(
            title = "빈 데이터 CD",
            subtitle = "ISO 9660 + Joliet • 700 MB",
            description = "선택적 Joliet 긴 파일 이름과 사용자 지정 볼륨 레이블이 포함된 빈 ISO 9660 레벨 2 프로젝트."
        ),
        DiscTemplateId.BLANK_CD_ROM to LocalizedTemplateText(
            title = "빈 CD-ROM",
            subtitle = "ISO 9660 L1/L2/L3 • 650 MB",
            description = "엄격한 레벨 1(8.3), 레벨 2(31자) 또는 레벨 3을 지원하는 클래식 CD-ROM 레이아웃."
        ),
        DiscTemplateId.VCD_2_0 to LocalizedTemplateText(
            title = "비디오 CD (VCD 2.0)",
            subtitle = "내장 VCD 아카이브 • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "INFO.VCD 및 ENTRIES.VCD 생성과 함께 내장 VCD 시작 아카이브(VCD/, EXT/, MPEGAV/, SEGMENT/, CDI/)를 불러옵니다.",
            complianceNote = "VCD / Super Audio CD 지원 형식: .mpg, .mpeg, .dat, .avi, .m2v. 하드웨어 플레이어용 Mode 2/XA BIN+CUE 출력."
        ),
        DiscTemplateId.SVCD to LocalizedTemplateText(
            title = "슈퍼 비디오 CD / 슈퍼 오디오 CD",
            subtitle = "SVCD/ + MPEG2/ • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "비디오/오디오 스트림 가져오기를 위해 준비된 Super Video CD / Super Audio CD 디렉터리 구조.",
            complianceNote = "지원 형식: .mpg, .mpeg, .dat, .avi, .m2v. Mode 2/XA BIN+CUE 섹터와 편집 가능한 .CUE 시트를 생성합니다."
        ),
        DiscTemplateId.AUDIO_CD to LocalizedTemplateText(
            title = "오디오 CD (CD-DA)",
            subtitle = "재생 가능한 .BIN/.CUE • 16-bit WAV & MP3/AIFF/M4A/WMA 변환",
            description = ".BIN/.CUE를 출력하는 Red Book 오디오 CD 제작기. 기본 .wav(16-bit) 지원 및 .mp3, .aiff, .m4a, .wma, .flac, .ogg 오프라인 변환.",
            complianceNote = "기본 16-bit 44.1 kHz WAV (.wav). 기타 오디오는 16-bit 스테레오 WAV / PCM BIN+CUE 트랙으로 자동 변환됩니다. 메타데이터, 서브코드 및 .CUE 편집기 포함."
        ),
        DiscTemplateId.AUDIO_DATA_CD to LocalizedTemplateText(
            title = "오디오 / 데이터 CD 프로젝트",
            subtitle = "혼합 트랙 • BIN/CUE 가이드",
            description = "트랙 기반 광학 미디어를 위한 원시 2352바이트 BIN/CUE 출력과 함께 AUDIO_TRACKS/ 및 DATA/ 폴더를 구성합니다.",
            complianceNote = "표준 .iso 파일은 단일 데이터 트랙만 나타냅니다. 오디오 CD는 PCM 오디오 트랙을 위해 BIN/CUE 트랙 인덱싱이 필요합니다."
        ),
        DiscTemplateId.BLANK_DVD to LocalizedTemplateText(
            title = "빈 DVD",
            subtitle = "UDF 2.01 / 브리지 • 4.7 GB",
            description = "디스크 용량을 구성할 수 있는 빈 UDF 또는 ISO 9660/UDF 브리지 DVD-5 레이아웃."
        ),
        DiscTemplateId.DVD_DATA_DISC to LocalizedTemplateText(
            title = "DVD 데이터 디스크",
            subtitle = "UDF 2.01 + ISO 브리지 • 4.7 GB",
            description = "UDF 2.01 + ISO 9660 + Joliet 호환성을 갖춘 범용 DVD 데이터 디스크."
        ),
        DiscTemplateId.DVD_VIDEO to LocalizedTemplateText(
            title = "DVD-비디오 / DVD-오디오",
            subtitle = "VIDEO_TS + AUDIO_TS • .mpg/.mpeg/.vob/.m2v • UDF 1.02",
            description = "UDF 1.02 + ISO 9660 브리지 파일 시스템에 VIDEO_TS/ 및 AUDIO_TS/가 포함된 DVD-비디오 및 DVD-오디오 템플릿.",
            complianceNote = "지원되는 형식: .mpg, .mpeg, .vob, .m2v (VIDEO_TS/ 또는 AUDIO_TS/ 내부의 .ifo, .bup, .aob 포함)."
        ),
        DiscTemplateId.BOOTABLE_DVD to LocalizedTemplateText(
            title = "부팅 가능한 DVD",
            subtitle = "El Torito + UDF 브리지 • 4.7 GB",
            description = "El Torito 부팅 카탈로그 구성 및 ISO/UDF 브리지가 포함된 부팅 가능 DVD 이미지."
        ),
        DiscTemplateId.BOOTABLE_DATA_CD to LocalizedTemplateText(
            title = "부팅 가능한 데이터 CD",
            subtitle = "El Torito + ISO 9660 • 700 MB",
            description = "El Torito 부팅 카탈로그를 지원하는 부팅 가능 700 MB CD-R 프리셋."
        ),
        DiscTemplateId.BOOTABLE_DATA_DVD to LocalizedTemplateText(
            title = "부팅 가능한 데이터 DVD",
            subtitle = "El Torito + ISO/UDF • 8.5 GB",
            description = "대용량 페이로드 및 UEFI/BIOS 부팅 이미지를 지원하는 듀얼 레이어 DVD-9 부팅 가능 데이터 이미지."
        ),
        DiscTemplateId.MIXED_DATA_DISC to LocalizedTemplateText(
            title = "혼합 데이터 디스크",
            subtitle = "ISO + Joliet + Rock Ridge + UDF",
            description = "Windows, macOS 및 Linux POSIX 메타데이터 간의 최대 OS 호환성."
        ),
        DiscTemplateId.SOFTWARE_INSTALL_DISC to LocalizedTemplateText(
            title = "소프트웨어 설치 디스크",
            subtitle = "SETUP/ + DOCS/ + REDIST/",
            description = "바이너리 파일용 SETUP/, DOCS/, REDIST/ 폴더로 구성된 설치 디스크 레이아웃."
        ),
        DiscTemplateId.RECOVERY_DISC to LocalizedTemplateText(
            title = "복구 디스크",
            subtitle = "BOOT/ + RECOVERY/ + TOOLS/",
            description = "EFI/BIOS 부팅 구조 및 복구 유틸리티 폴더가 포함된 시스템 복구 디스크 레이아웃."
        ),
        DiscTemplateId.BLURAY_DATA_DISC to LocalizedTemplateText(
            title = "블루레이 데이터 디스크",
            subtitle = "UDF 2.50 • 25 GB BD-R",
            description = "UDF 2.50 확장 파일 항목을 사용하는 대용량 25 GB 블루레이 데이터 디스크."
        ),
        DiscTemplateId.HD_DVD_DISC to LocalizedTemplateText(
            title = "HD-DVD 디스크",
            subtitle = "HVDVD_TS/ + ADV_OBJ/ • UDF 2.50 • 15 / 30 GB",
            description = "UDF 2.50(15 GB SL / 30 GB DL) 형식의 HD-DVD 비디오/데이터 디스크 구조(HVDVD_TS/ 및 ADV_OBJ/)입니다.",
            complianceNote = "HD-DVD는 UDF 2.50 볼륨 구조를 사용합니다. HVDVD_TS/ 및 ADV_OBJ/ 폴더에 .EVO, .MAP, .IFO 파일을 추가하세요."
        )
    )
)

val VietnameseTemplateStrings = TemplatesStrings(
    categoryCd = "Mẫu CD",
    categoryDvd = "Mẫu DVD",
    categorySpecial = "Khởi động & Dung lượng lớn",
    items = mapOf(
        DiscTemplateId.BLANK_DATA_CD to LocalizedTemplateText(
            title = "CD Dữ Liệu Trống",
            subtitle = "ISO 9660 + Joliet • 700 MB",
            description = "Dự án ISO 9660 Level 2 trống hỗ trợ tên tệp dài Joliet tùy chọn và nhãn ổ đĩa tùy chỉnh."
        ),
        DiscTemplateId.BLANK_CD_ROM to LocalizedTemplateText(
            title = "CD-ROM Trống",
            subtitle = "ISO 9660 L1/L2/L3 • 650 MB",
            description = "Bố cục CD-ROM cổ điển hỗ trợ Level 1 (8.3), Level 2 (31 ký tự) hoặc Level 3."
        ),
        DiscTemplateId.VCD_2_0 to LocalizedTemplateText(
            title = "Video CD (VCD 2.0)",
            subtitle = "Kho VCD tích hợp • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Tải cấu trúc VCD khởi đầu có sẵn (VCD/, EXT/, MPEGAV/, SEGMENT/, CDI/) kèm tạo INFO.VCD & ENTRIES.VCD.",
            complianceNote = "Định dạng hỗ trợ cho VCD / Super Audio CD: .mpg, .mpeg, .dat, .avi, .m2v. Xuất Mode 2/XA BIN+CUE cho đầu phát."
        ),
        DiscTemplateId.SVCD to LocalizedTemplateText(
            title = "Super Video CD / Super Audio CD",
            subtitle = "SVCD/ + MPEG2/ • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Cấu trúc thư mục Super Video CD / Super Audio CD (SVCD/, MPEG2/, EXT/, SEGMENT/) sẵn sàng cho luồng video/âm thanh.",
            complianceNote = "Định dạng hỗ trợ: .mpg, .mpeg, .dat, .avi, .m2v. Tạo các sector Mode 2/XA BIN+CUE và bảng .CUE chỉnh sửa được."
        ),
        DiscTemplateId.AUDIO_CD to LocalizedTemplateText(
            title = "Đĩa Audio CD (CD-DA)",
            subtitle = ".BIN/.CUE phát được • 16-bit WAV & chuyển đổi MP3/AIFF/M4A/WMA",
            description = "Trình tạo Audio CD chuẩn Red Book xuất .BIN/.CUE. Hỗ trợ gốc .wav (16-bit) và chuyển đổi ngoại tuyến từ .mp3, .aiff, .m4a, .wma, .flac & .ogg.",
            complianceNote = "WAV gốc 16-bit 44,1 kHz (.wav). Âm thanh khác tự động chuyển sang track WAV/PCM BIN+CUE. Có trình sửa siêu dữ liệu, subcode & .CUE."
        ),
        DiscTemplateId.AUDIO_DATA_CD to LocalizedTemplateText(
            title = "Dự Án CD Âm Thanh / Dữ Liệu",
            subtitle = "Track hỗn hợp • Hướng dẫn BIN/CUE",
            description = "Sắp xếp thư mục AUDIO_TRACKS/ và DATA/ với đầu ra sector thô BIN/CUE 2352 byte.",
            complianceNote = "Tệp .iso chuẩn chỉ biểu diễn một track dữ liệu; Audio CD cần lập chỉ mục track BIN/CUE."
        ),
        DiscTemplateId.BLANK_DVD to LocalizedTemplateText(
            title = "DVD Trống",
            subtitle = "UDF 2.01 / Bridge • 4,7 GB",
            description = "Bố cục DVD-5 UDF hoặc ISO 9660/UDF Bridge trống với dung lượng đĩa tùy chỉnh."
        ),
        DiscTemplateId.DVD_DATA_DISC to LocalizedTemplateText(
            title = "Đĩa Dữ Liệu DVD",
            subtitle = "UDF 2.01 + ISO Bridge • 4,7 GB",
            description = "Đĩa dữ liệu DVD đa năng tương thích UDF 2.01 + ISO 9660 + Joliet."
        ),
        DiscTemplateId.DVD_VIDEO to LocalizedTemplateText(
            title = "DVD-Video / DVD-Audio",
            subtitle = "VIDEO_TS + AUDIO_TS • .mpg/.mpeg/.vob/.m2v • UDF 1.02",
            description = "Mẫu DVD-Video & DVD-Audio với thư mục VIDEO_TS/ và AUDIO_TS/ trên hệ thống tệp UDF 1.02 + ISO 9660 Bridge.",
            complianceNote = "Định dạng hỗ trợ: .mpg, .mpeg, .vob, .m2v (cùng .ifo, .bup, .aob trong VIDEO_TS/ hoặc AUDIO_TS/)."
        ),
        DiscTemplateId.BOOTABLE_DVD to LocalizedTemplateText(
            title = "DVD Khởi Động",
            subtitle = "El Torito + UDF Bridge • 4,7 GB",
            description = "Ảnh đĩa DVD khởi động với danh mục boot El Torito và cầu nối ISO/UDF."
        ),
        DiscTemplateId.BOOTABLE_DATA_CD to LocalizedTemplateText(
            title = "CD Dữ Liệu Khởi Động",
            subtitle = "El Torito + ISO 9660 • 700 MB",
            description = "Mẫu CD-R 700 MB khởi động có hỗ trợ danh mục boot El Torito."
        ),
        DiscTemplateId.BOOTABLE_DATA_DVD to LocalizedTemplateText(
            title = "DVD Dữ Liệu Khởi Động",
            subtitle = "El Torito + ISO/UDF • 8,5 GB",
            description = "Ảnh dữ liệu khởi động DVD-9 hai lớp hỗ trợ dung lượng lớn và ảnh boot UEFI/BIOS."
        ),
        DiscTemplateId.MIXED_DATA_DISC to LocalizedTemplateText(
            title = "Đĩa Dữ Liệu Hỗn Hợp",
            subtitle = "ISO + Joliet + Rock Ridge + UDF",
            description = "Tương thích đa hệ điều hành tối đa với Windows, macOS và siêu dữ liệu POSIX Linux."
        ),
        DiscTemplateId.SOFTWARE_INSTALL_DISC to LocalizedTemplateText(
            title = "Đĩa Cài Đặt Phần Mềm",
            subtitle = "SETUP/ + DOCS/ + REDIST/",
            description = "Bố cục bộ cài có cấu trúc với các thư mục SETUP/, DOCS/ và REDIST/."
        ),
        DiscTemplateId.RECOVERY_DISC to LocalizedTemplateText(
            title = "Đĩa Cứu Hộ Hệ Thống",
            subtitle = "BOOT/ + RECOVERY/ + TOOLS/",
            description = "Bố cục đĩa khôi phục hệ thống với cấu trúc khởi động EFI/BIOS và thư mục công cụ cứu hộ."
        ),
        DiscTemplateId.BLURAY_DATA_DISC to LocalizedTemplateText(
            title = "Đĩa Dữ Liệu Blu-ray",
            subtitle = "UDF 2.50 • 25 GB BD-R",
            description = "Đĩa dữ liệu Blu-ray 25 GB dung lượng cao dùng mục tệp mở rộng UDF 2.50."
        ),
        DiscTemplateId.HD_DVD_DISC to LocalizedTemplateText(
            title = "Đĩa HD-DVD",
            subtitle = "HVDVD_TS/ + ADV_OBJ/ • UDF 2.50 • 15 / 30 GB",
            description = "Bố cục đĩa video/dữ liệu HD-DVD (HVDVD_TS/ & ADV_OBJ/) định dạng UDF 2.50 (15 GB SL / 30 GB DL).",
            complianceNote = "HD-DVD dùng cấu trúc UDF 2.50. Thêm tệp .EVO, .MAP và .IFO vào HVDVD_TS/ cùng ADV_OBJ/."
        )
    )
)

val ThaiTemplateStrings = TemplatesStrings(
    categoryCd = "เทมเพลต CD",
    categoryDvd = "เทมเพลต DVD",
    categorySpecial = "บูตและความจุสูง",
    items = mapOf(
        DiscTemplateId.BLANK_DATA_CD to LocalizedTemplateText(
            title = "CD ข้อมูลเปล่า",
            subtitle = "ISO 9660 + Joliet • 700 MB",
            description = "โปรเจกต์ ISO 9660 Level 2 เปล่า พร้อมชื่อไฟล์ยาว Joliet และป้ายกำกับโวลุ่มที่กำหนดเอง"
        ),
        DiscTemplateId.BLANK_CD_ROM to LocalizedTemplateText(
            title = "CD-ROM เปล่า",
            subtitle = "ISO 9660 L1/L2/L3 • 650 MB",
            description = "โครงสร้าง CD-ROM มาตรฐาน รองรับ Level 1 (8.3), Level 2 (31 ตัวอักษร) หรือ Level 3"
        ),
        DiscTemplateId.VCD_2_0 to LocalizedTemplateText(
            title = "Video CD (VCD 2.0)",
            subtitle = "ไฟล์เริ่มต้น VCD ในตัว • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "โหลดโครงสร้างเริ่มต้นของ VCD (VCD/, EXT/, MPEGAV/, SEGMENT/, CDI/) พร้อมสร้าง INFO.VCD และ ENTRIES.VCD",
            complianceNote = "รูปแบบที่รองรับสำหรับ VCD / Super Audio CD: .mpg, .mpeg, .dat, .avi, .m2v ส่งออก Mode 2/XA BIN+CUE สำหรับเครื่องเล่น"
        ),
        DiscTemplateId.SVCD to LocalizedTemplateText(
            title = "Super Video CD / Super Audio CD",
            subtitle = "SVCD/ + MPEG2/ • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "โครงสร้างโฟลเดอร์ Super Video CD / Super Audio CD (SVCD/, MPEG2/, EXT/, SEGMENT/) สำหรับไฟล์วิดีโอ/เสียง",
            complianceNote = "รูปแบบที่รองรับ: .mpg, .mpeg, .dat, .avi, .m2v สร้างเซกเตอร์ Mode 2/XA BIN+CUE และไฟล์ .CUE ที่แก้ไขได้"
        ),
        DiscTemplateId.AUDIO_CD to LocalizedTemplateText(
            title = "Audio CD (CD-DA)",
            subtitle = ".BIN/.CUE ที่เล่นได้ • WAV 16-bit & แปลง MP3/AIFF/M4A/WMA",
            description = "เครื่องมือสร้าง Audio CD มาตรฐาน Red Book ส่งออก .BIN/.CUE รองรับ .wav 16-bit และแปลงออฟไลน์จาก .mp3, .aiff, .m4a, .wma, .flac, .ogg",
            complianceNote = "WAV ต้นฉบับ 16-bit 44.1 kHz (.wav) เสียงอื่นจะถูกแปลงเป็นแทร็ก WAV/PCM BIN+CUE อัตโนมัติ พร้อมตัวแก้ไขอัลบั้ม ซับโค้ด และ .CUE"
        ),
        DiscTemplateId.AUDIO_DATA_CD to LocalizedTemplateText(
            title = "โปรเจกต์ Audio / Data CD",
            subtitle = "แทร็กผสม • คู่มือ BIN/CUE",
            description = "จัดระเบียบโฟลเดอร์ AUDIO_TRACKS/ และ DATA/ พร้อมส่งออกเซกเตอร์ดิบ BIN/CUE ขนาด 2352 ไบต์",
            complianceNote = "ไฟล์ .iso ทั่วไปเก็บได้เพียงหนึ่งแทร็กข้อมูล ส่วน Audio CD ต้องใช้การจัดทำดัชนีแทร็กแบบ BIN/CUE"
        ),
        DiscTemplateId.BLANK_DVD to LocalizedTemplateText(
            title = "DVD เปล่า",
            subtitle = "UDF 2.01 / Bridge • 4.7 GB",
            description = "โครงสร้าง DVD-5 แบบ UDF หรือ ISO 9660/UDF Bridge เปล่าที่ปรับแต่งความจุแผ่นได้"
        ),
        DiscTemplateId.DVD_DATA_DISC to LocalizedTemplateText(
            title = "แผ่นข้อมูล DVD",
            subtitle = "UDF 2.01 + ISO Bridge • 4.7 GB",
            description = "แผ่นข้อมูล DVD สากลที่เข้ากันได้กับ UDF 2.01 + ISO 9660 + Joliet"
        ),
        DiscTemplateId.DVD_VIDEO to LocalizedTemplateText(
            title = "DVD-Video / DVD-Audio",
            subtitle = "VIDEO_TS + AUDIO_TS • .mpg/.mpeg/.vob/.m2v • UDF 1.02",
            description = "เทมเพลต DVD-Video & DVD-Audio พร้อมโฟลเดอร์ VIDEO_TS/ และ AUDIO_TS/ บนระบบไฟล์ UDF 1.02 + ISO 9660 Bridge",
            complianceNote = "รูปแบบที่รองรับ: .mpg, .mpeg, .vob, .m2v (รวมถึง .ifo, .bup, .aob ใน VIDEO_TS/ หรือ AUDIO_TS/)"
        ),
        DiscTemplateId.BOOTABLE_DVD to LocalizedTemplateText(
            title = "DVD ที่บูตได้",
            subtitle = "El Torito + UDF Bridge • 4.7 GB",
            description = "อิมเมจ DVD ที่บูตได้พร้อมการตั้งค่า El Torito boot catalog และ ISO/UDF Bridge"
        ),
        DiscTemplateId.BOOTABLE_DATA_CD to LocalizedTemplateText(
            title = "CD ข้อมูลที่บูตได้",
            subtitle = "El Torito + ISO 9660 • 700 MB",
            description = "ค่าเริ่มต้น CD-R 700 MB ที่บูตได้พร้อมรองรับ El Torito boot catalog"
        ),
        DiscTemplateId.BOOTABLE_DATA_DVD to LocalizedTemplateText(
            title = "DVD ข้อมูลที่บูตได้",
            subtitle = "El Torito + ISO/UDF • 8.5 GB",
            description = "อิมเมจ DVD-9 แบบสองชั้นที่บูตได้ รองรับไฟล์ขนาดใหญ่และอิมเมจบูต UEFI/BIOS"
        ),
        DiscTemplateId.MIXED_DATA_DISC to LocalizedTemplateText(
            title = "แผ่นข้อมูลผสม",
            subtitle = "ISO + Joliet + Rock Ridge + UDF",
            description = "ความเข้ากันได้สูงสุดข้ามระบบปฏิบัติการทั้ง Windows, macOS และเมตาดาตา POSIX ของ Linux"
        ),
        DiscTemplateId.SOFTWARE_INSTALL_DISC to LocalizedTemplateText(
            title = "แผ่นติดตั้งซอฟต์แวร์",
            subtitle = "SETUP/ + DOCS/ + REDIST/",
            description = "โครงสร้างแผ่นติดตั้งที่เป็นระเบียบพร้อมโฟลเดอร์ SETUP/, DOCS/ และ REDIST/"
        ),
        DiscTemplateId.RECOVERY_DISC to LocalizedTemplateText(
            title = "แผ่นกู้คืนระบบ",
            subtitle = "BOOT/ + RECOVERY/ + TOOLS/",
            description = "โครงสร้างแผ่นกู้คืนระบบพร้อมโครงสร้างบูต EFI/BIOS และโฟลเดอร์เครื่องมือกู้ภัย"
        ),
        DiscTemplateId.BLURAY_DATA_DISC to LocalizedTemplateText(
            title = "แผ่นข้อมูล Blu-ray",
            subtitle = "UDF 2.50 • 25 GB BD-R",
            description = "แผ่นข้อมูล Blu-ray ความจุสูง 25 GB ที่ใช้ UDF 2.50 Extended File Entries"
        ),
        DiscTemplateId.HD_DVD_DISC to LocalizedTemplateText(
            title = "แผ่น HD-DVD",
            subtitle = "HVDVD_TS/ + ADV_OBJ/ • UDF 2.50 • 15 / 30 GB",
            description = "โครงสร้างแผ่นวิดีโอและข้อมูล HD-DVD (HVDVD_TS/ และ ADV_OBJ/) ในรูปแบบ UDF 2.50 (15 GB SL / 30 GB DL)",
            complianceNote = "HD-DVD ใช้ระบบไฟล์ UDF 2.50 เพิ่มไฟล์ .EVO, .MAP และ .IFO ลงใน HVDVD_TS/ และ ADV_OBJ/"
        )
    )
)

val FilipinoTemplateStrings = TemplatesStrings(
    categoryCd = "Mga Template ng CD",
    categoryDvd = "Mga Template ng DVD",
    categorySpecial = "Boot at Mataas na Kapasidad",
    items = mapOf(
        DiscTemplateId.BLANK_DATA_CD to LocalizedTemplateText(
            title = "Blankong Data CD",
            subtitle = "ISO 9660 + Joliet • 700 MB",
            description = "Walang lamang proyektong ISO 9660 Level 2 na may opsyonal na mahahabang pangalan sa Joliet at custom volume label."
        ),
        DiscTemplateId.BLANK_CD_ROM to LocalizedTemplateText(
            title = "Blankong CD-ROM",
            subtitle = "ISO 9660 L1/L2/L3 • 650 MB",
            description = "Klasikong layout ng CD-ROM na sumusuporta sa Level 1 (8.3), Level 2 (31 karakter), o Level 3."
        ),
        DiscTemplateId.VCD_2_0 to LocalizedTemplateText(
            title = "Video CD (VCD 2.0)",
            subtitle = "Naka-bundle na VCD Archive • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Ikinakarga ang nakalakip na VCD starter archive (VCD/, EXT/, MPEGAV/, SEGMENT/, CDI/) kasama ang pagbuo ng INFO.VCD at ENTRIES.VCD.",
            complianceNote = "Mga suportadong format para sa VCD / Super Audio CD: .mpg, .mpeg, .dat, .avi, .m2v. Output na Mode 2/XA BIN+CUE para sa mga player."
        ),
        DiscTemplateId.SVCD to LocalizedTemplateText(
            title = "Super Video CD / Super Audio CD",
            subtitle = "SVCD/ + MPEG2/ • Mode 2 XA • .mpg/.mpeg/.dat/.avi/.m2v",
            description = "Istraktura ng folder para sa Super Video CD / Super Audio CD (SVCD/, MPEG2/, EXT/, SEGMENT/) na handa para sa video/audio streams.",
            complianceNote = "Mga suportadong format: .mpg, .mpeg, .dat, .avi, .m2v. Gumagawa ng mga sektor na Mode 2/XA BIN+CUE at nae-edit na .CUE sheet."
        ),
        DiscTemplateId.AUDIO_CD to LocalizedTemplateText(
            title = "Audio CD (CD-DA)",
            subtitle = "Napapatugtog na .BIN/.CUE • 16-bit WAV & MP3/AIFF/M4A/WMA Convert",
            description = "Red Book Audio CD creator na nag-ooutput ng .BIN/.CUE. Native na suporta sa .wav (16-bit) at offline conversion mula sa .mp3, .aiff, .m4a, .wma, .flac at .ogg.",
            complianceNote = "Native 16-bit 44.1 kHz WAV (.wav). Ang ibang audio ay awtomatikong kino-convert sa 16-bit stereo WAV / PCM BIN+CUE tracks. May Metadata, Subcodes & .CUE editor."
        ),
        DiscTemplateId.AUDIO_DATA_CD to LocalizedTemplateText(
            title = "Proyektong Audio / Data CD",
            subtitle = "Pinaghalong Track • Gabay sa BIN/CUE",
            description = "Inaayos ang mga folder na AUDIO_TRACKS/ at DATA/ na may raw 2352-byte sector output ng BIN/CUE.",
            complianceNote = "Ang karaniwang .iso file ay may iisang data track lamang; ang Audio CD ay nangangailangan ng BIN/CUE track indexing."
        ),
        DiscTemplateId.BLANK_DVD to LocalizedTemplateText(
            title = "Blankong DVD",
            subtitle = "UDF 2.01 / Bridge • 4.7 GB",
            description = "Walang lamang layout ng DVD-5 na UDF o ISO 9660/UDF Bridge na may nako-configure na kapasidad."
        ),
        DiscTemplateId.DVD_DATA_DISC to LocalizedTemplateText(
            title = "DVD Data Disc",
            subtitle = "UDF 2.01 + ISO Bridge • 4.7 GB",
            description = "Universal DVD data disc na tugma sa UDF 2.01 + ISO 9660 + Joliet."
        ),
        DiscTemplateId.DVD_VIDEO to LocalizedTemplateText(
            title = "DVD-Video / DVD-Audio",
            subtitle = "VIDEO_TS + AUDIO_TS • .mpg/.mpeg/.vob/.m2v • UDF 1.02",
            description = "Template ng DVD-Video at DVD-Audio na may VIDEO_TS/ at AUDIO_TS/ sa UDF 1.02 + ISO 9660 Bridge filesystem.",
            complianceNote = "Mga suportadong format: .mpg, .mpeg, .vob, .m2v (kasama ang .ifo, .bup, .aob sa loob ng VIDEO_TS/ o AUDIO_TS/)."
        ),
        DiscTemplateId.BOOTABLE_DVD to LocalizedTemplateText(
            title = "Bootable DVD",
            subtitle = "El Torito + UDF Bridge • 4.7 GB",
            description = "Bootable DVD image na may El Torito boot catalog configuration at ISO/UDF Bridge."
        ),
        DiscTemplateId.BOOTABLE_DATA_CD to LocalizedTemplateText(
            title = "Bootable Data CD",
            subtitle = "El Torito + ISO 9660 • 700 MB",
            description = "Bootable 700 MB CD-R preset na may suporta sa El Torito boot catalog."
        ),
        DiscTemplateId.BOOTABLE_DATA_DVD to LocalizedTemplateText(
            title = "Bootable Data DVD",
            subtitle = "El Torito + ISO/UDF • 8.5 GB",
            description = "Dual-layer DVD-9 bootable data image na sumusuporta sa malalaking payload at UEFI/BIOS boot images."
        ),
        DiscTemplateId.MIXED_DATA_DISC to LocalizedTemplateText(
            title = "Mixed Data Disc",
            subtitle = "ISO + Joliet + Rock Ridge + UDF",
            description = "Pinakamataas na cross-OS compatibility sa Windows, macOS, at Linux POSIX metadata."
        ),
        DiscTemplateId.SOFTWARE_INSTALL_DISC to LocalizedTemplateText(
            title = "Disc sa Pag-install ng Software",
            subtitle = "SETUP/ + DOCS/ + REDIST/",
            description = "Organisadong installer layout na may SETUP/, DOCS/, at REDIST/ folders."
        ),
        DiscTemplateId.RECOVERY_DISC to LocalizedTemplateText(
            title = "Recovery Disc",
            subtitle = "BOOT/ + RECOVERY/ + TOOLS/",
            description = "System recovery disc layout na may EFI/BIOS boot structure at mga rescue utility folder."
        ),
        DiscTemplateId.BLURAY_DATA_DISC to LocalizedTemplateText(
            title = "Blu-ray Data Disc",
            subtitle = "UDF 2.50 • 25 GB BD-R",
            description = "Mataas na kapasidad na 25 GB Blu-ray data disc gamit ang UDF 2.50 Extended File Entries."
        ),
        DiscTemplateId.HD_DVD_DISC to LocalizedTemplateText(
            title = "HD-DVD na Disc",
            subtitle = "HVDVD_TS/ + ADV_OBJ/ • UDF 2.50 • 15 / 30 GB",
            description = "Layout ng HD-DVD video/data disc (HVDVD_TS/ at ADV_OBJ/) na naka-format sa UDF 2.50 (15 GB SL / 30 GB DL).",
            complianceNote = "Gumagamit ang HD-DVD ng UDF 2.50. Ilagay ang mga .EVO, .MAP, at .IFO file sa HVDVD_TS/ at ADV_OBJ/."
        )
    )
)

fun asianTemplateStringsFor(language: AppLanguage): TemplatesStrings = when (language) {
    AppLanguage.ARABIC -> ArabicTemplateStrings
    AppLanguage.CHINESE_SIMPLIFIED -> ChineseSimplifiedTemplateStrings
    AppLanguage.CHINESE_TRADITIONAL -> ChineseTraditionalTemplateStrings
    AppLanguage.HINDI -> HindiTemplateStrings
    AppLanguage.INDONESIAN -> IndonesianTemplateStrings
    AppLanguage.MALAY -> MalayTemplateStrings
    AppLanguage.JAPANESE -> JapaneseTemplateStrings
    AppLanguage.KOREAN -> KoreanTemplateStrings
    AppLanguage.VIETNAMESE -> VietnameseTemplateStrings
    AppLanguage.THAI -> ThaiTemplateStrings
    AppLanguage.FILIPINO -> FilipinoTemplateStrings
    else -> EnglishTemplateStrings
}

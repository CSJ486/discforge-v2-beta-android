package com.example.i18n

internal val vietnameseHelpTopics: Map<String, LocalizedHelpTopicText> = mapOf(
    ht(
        "overview_architecture",
        "Tổng quan & Quy trình cốt lõi DiscForge",
        "Tìm hiểu cách DiscForge tạo, kiểm tra, chuyển đổi và xác minh ảnh đĩa quang và đĩa từ hoàn toàn ngoại tuyến.",
        "Bắt đầu từ thẻ Trang chủ để xem dung lượng dự án hiện tại, kiểm tra ảnh đĩa đang mở hoặc mở bất kỳ công cụ chuyên dụng nào.",
        "Chọn một Mẫu hoặc dùng thẻ Soạn thảo để thêm tệp, cấu hình hệ thống tệp ISO 9660/Joliet/Rock Ridge/UDF và gắn ảnh khởi động.",
        "Nhấn Tạo để xuất ảnh .ISO, .BIN/.CUE, .CCD/.BIN, .TOC/.BIN, .MDF/.MDS, .NRG, .CSO hoặc .CHD vào bộ nhớ thiết bị."
        , "Tất cả luồng sector chạy trực tiếp qua Storage Access Framework (SAF) của Android nên ảnh DVD và Blu-ray nhiều gigabyte không làm tràn RAM."
    ),
    ht(
        "dashboard_navigation",
        "Điều hướng Bảng điều khiển & Lưới công cụ",
        "Nắm rõ các thẻ trên Trang chủ, thanh điều hướng dưới cùng và lối tắt nhanh đến 16 màn hình chức năng.",
        "Dùng thanh điều hướng dưới cùng (hoặc thanh bên trên máy tính bảng) để chuyển giữa Trang chủ, Soạn thảo, Trình khám phá, Mẫu và Cài đặt.",
        "Trên Trang chủ, nhấn Mở không gian làm việc trong biểu ngữ để vào chỉnh sửa bố cục đĩa quang hiện tại ngay lập tức.",
        "Cuộn xuống phần Công cụ để mở Tạo đĩa mềm, Chuyển đổi CDs, DiscUtils, Audio Converter Pro, Tính dung lượng hoặc Chi tiết đĩa.",
        "Trên máy tính bảng và màn hình gập ngang, DiscForge tự động chuyển sang thanh điều hướng bên và lưới công cụ nhiều cột."
    ),
    ht(
        "new_disc_project",
        "Tạo dự án đĩa quang mới",
        "Đặt lại không gian làm việc sạch sẽ cho một dự án CD, DVD, HD-DVD hoặc Blu-ray mới.",
        "Nhấn Đĩa mới trên Bảng điều khiển hoặc chọn một bố cục mẫu sẵn trong thẻ Mẫu.",
        "Xác nhận bắt đầu trống hoặc tạo sẵn các thư mục chuẩn như VIDEO_TS, BOOT hay EXTRAS_DATA/CDG_LYRICS.",
        "Kiểm tra cấu hình dung lượng đĩa đích (CD-R 700 MB, DVD-5, BD-R 25 GB) trước khi nhập tệp lớn.",
        "Chọn một mẫu sẽ tự động thiết lập hệ thống tệp, chế độ sector và nhãn đĩa mặc định phù hợp với định dạng quang đó."
    ),
    ht(
        "auto_save_project_state",
        "Tự động lưu dự án & Giữ trạng thái phiên",
        "Bảo toàn cây thư mục, cài đặt hệ thống tệp và siêu dữ liệu track khi khởi động lại ứng dụng.",
        "DiscForge liên tục lưu cục bộ cây thư mục làm việc, siêu dữ liệu nhãn đĩa, cấu hình boot và danh sách track khi bạn chỉnh sửa.",
        "Mở lại ứng dụng bất cứ lúc nào để tiếp tục từ thư mục và cấu hình hệ thống tệp gần nhất.",
        "Để làm mới hoàn toàn và xóa các mục cũ, nhấn Xóa tất cả trên thanh công cụ Soạn thảo hoặc chọn mẫu mới.",
        "Vì tham chiếu tệp SAF được lưu bằng quyền URI, tránh di chuyển hoặc xóa tệp nguồn trên bộ nhớ ngoài trước khi tạo ảnh."
    ),
    ht(
        "importing_files_folders",
        "Nhập tệp & Thư mục qua Android SAF",
        "Thêm từng tệp, toàn bộ cây thư mục hoặc track âm thanh vào không gian làm việc đĩa quang.",
        "Mở thẻ Soạn thảo và đảm bảo bạn đang ở đúng thư mục đích hiển thị trên thanh đường dẫn.",
        "Nhấn Thêm tệp để chọn một hoặc nhiều tệp qua trình chọn hệ thống Android, hoặc Thêm thư mục để nhập đệ quy cả cây thư mục.",
        "Nếu đã có mục trùng tên trong thư mục đích, chọn Ghi đè, Giữ cả hai (Đổi tên), Bỏ qua hoặc Hủy.",
        "Dùng Áp dụng cho tất cả trong hộp thoại trùng tên khi gộp cây thư mục lớn có nhiều tệp trùng lặp."
    ),
    ht(
        "drag_drop_organization",
        "Kéo & Thả để sắp xếp tệp và thư mục",
        "Di chuyển tệp và thư mục con giữa các thư mục hoặc quay lại cấp Gốc đĩa quang một cách dễ dàng.",
        "Trong chế độ xem Nội dung đĩa của thẻ Soạn thảo, nhấn giữ bất kỳ hàng tệp hoặc thư mục nào để bắt đầu kéo.",
        "Kéo mục lên thẻ thư mục đích để tô sáng rồi thả ra để di chuyển mục vào bên trong thư mục đó.",
        "Để đưa một mục từ thư mục con về cấp trên cùng, thả nó vào thanh đích Đĩa quang gốc (Root).",
        "Các track trong chế độ Audio CD cũng có thể sắp xếp lại dễ dàng bằng nút di chuyển track mà không làm mất liên kết lời CD+G."
    ),
    ht(
        "sorting_searching_breadcrumbs",
        "Sắp xếp, Tìm kiếm & Điều hướng đường dẫn",
        "Tìm nhanh tệp trong bố cục đĩa lớn bằng bộ lọc tức thì và thanh đường dẫn breadcrumb.",
        "Nhấn vào bất kỳ thư mục nào trên thanh đường dẫn phía trên (ROOT > EXTRAS_DATA > CDG_LYRICS) để nhảy thẳng lên cấp tương ứng.",
        "Dùng thanh tìm kiếm trong Soạn thảo hoặc Trình khám phá để lọc các mục đang hiển thị theo tên tệp theo thời gian thực.",
        "Đổi kiểu sắp xếp theo Tên, Dung lượng hoặc Loại tệp để rà soát thư mục lớn trước khi ghi.",
        "Sắp xếp chỉ thay đổi hiển thị; bảng thư mục ISO 9660 và Joliet luôn được sắp theo chuẩn ASCII/UCS-2 khi tạo ảnh."
    ),
    ht(
        "authoring_templates_presets",
        "Sử dụng 17 Mẫu đĩa tích hợp sẵn",
        "Chọn các mẫu CD, DVD, HD-DVD và Blu-ray cấu hình sẵn theo đúng thông số đĩa quang tiêu chuẩn.",
        "Mở thẻ Mẫu và lọc theo Mẫu CD, Mẫu DVD hoặc Khởi động & Dung lượng cao.",
        "Xem lại hệ thống tệp, chế độ sector và cây thư mục mặc định của từng mẫu (ví dụ VIDEO_TS, SVCD, BOOT, HVDVD_TS).",
        "Nhấn vào thẻ mẫu để khởi tạo không gian làm việc với cấu trúc thư mục và dung lượng đĩa đạt chuẩn.",
        "Bạn có thể bật Giữ tệp VCD cũ trước khi áp dụng Video CD 2.0 để giữ hoặc bỏ qua tệp đi kèm cổ điển."
    ),
    ht(
        "iso9660_levels",
        "ISO 9660 Cấp 1 (8.3 DOS) so với Cấp 2 & Cấp 3",
        "Chọn đúng cấp tuân thủ ECMA-119 ISO 9660 cho hệ điều hành cổ, máy chơi game hoặc tệp dung lượng lớn.",
        "Mở Soạn thảo -> Hệ thống tệp & Thông tin rồi chọn cấu hình ISO 9660.",
        "Chọn Cấp 1 (8.3 DOS) cho MS-DOS, máy chơi game đời cũ và trình nạp boot yêu cầu tên chữ hoa A-Z, 0-9 và gạch dưới.",
        "Chọn Cấp 2 cho tên tối đa 31 ký tự, hoặc Cấp 3 khi lưu tệp lớn hơn 4 GB qua nhiều extent ISO.",
        "Nhiều đầu phát phần cứng cổ (VCD, track dữ liệu PlayStation/Saturn, trình điều khiển CD-ROM DOS) yêu cầu nghiêm ngặt tên Cấp 1."
    ),
    ht(
        "joliet_unicode",
        "Mở rộng Joliet Unicode (UCS-2BE 64 ký tự)",
        "Giữ nguyên chữ hoa/thường, dấu tiếng Việt, tiếng Ả Rập, CJK và tên tệp dài tới 64 ký tự UTF-16 trên Windows và macOS.",
        "Chọn ISO 9660 + Joliet hoặc bật công tắc Joliet trong Soạn thảo -> Hệ thống tệp & Thông tin.",
        "DiscForge ghi Bộ mô tả khối bổ sung (SVD) với chuỗi thoát UCS-2 Big Endian song song với ISO 9660 chuẩn.",
        "Hệ thống cũ vẫn đọc được tên dự phòng 8.3 an toàn trong khi hệ điều hành hiện đại tự động gắn cây Unicode Joliet.",
        "Joliet hỗ trợ tối đa 64 ký tự Unicode mỗi thành phần đường dẫn và giữ nguyên khoảng trắng lẫn dấu câu."
    ),
    ht(
        "rock_ridge_posix",
        "Mở rộng Rock Ridge POSIX (SUSP/NM/PX/TF)",
        "Nhúng quyền POSIX, tên tệp dài phân biệt hoa thường và dấu thời gian chính xác cho hệ thống Linux và BSD.",
        "Trong Soạn thảo -> Hệ thống tệp & Thông tin, bật Rock Ridge khi tạo Live CD Linux, bộ cài Unix hoặc macOS/BSD.",
        "DiscForge ghi vùng tiếp nối SUSP, NM (tên dài thay thế), PX (chế độ POSIX/UID/GID) và mục dấu thời gian TF.",
        "Kết hợp ISO 9660 + Joliet + Rock Ridge để tương thích đa nền tảng tối đa giữa Windows và hệ POSIX.",
        "Rock Ridge bảo toàn chính xác chữ hoa/thường kiểu Unix và tên dài mà không cắt cụt đuôi như .tar.gz hoặc tệp ẩn."
    ),
    ht(
        "udf_revisions",
        "Định dạng đĩa đa năng (UDF 1.02 đến 2.60)",
        "Cấu hình phiên bản ECMA-167 / OSTA UDF cho DVD-Video, tệp đơn lớn, HD-DVD và đĩa Blu-ray.",
        "Chọn Chỉ UDF hoặc cấu hình cầu nối ISO+UDF trong Hệ thống tệp & Thông tin.",
        "Chọn UDF 1.02 cho DVD-Video (VIDEO_TS), UDF 2.01 cho đĩa dữ liệu DVD hiện đại hoặc UDF 2.50/2.60 cho Blu-ray và HD-DVD.",
        "DiscForge ghi con trỏ Anchor Volume Descriptor, bảng phân vùng Metadata và File Entry với tổng kiểm CRC-ITU-T hợp lệ.",
        "UDF 2.50+ dùng Extended File Entry (Tag 266) và phân vùng Metadata mà đầu phát Blu-ray và Windows 10/11 yêu cầu cho BD-R."
    ),
    ht(
        "bridge_hybrid_presets",
        "Chọn cấu hình Hệ thống tệp Cầu nối & Lai",
        "Chia sẻ vùng dữ liệu tệp gọn gàng giữa ISO 9660, Joliet và UDF mà không làm tăng gấp đôi dung lượng ảnh.",
        "Chọn ISO 9660 + UDF Bridge hoặc ISO 9660 + Joliet + UDF khi đĩa cần chạy trên cả đầu DVD lẫn máy tính.",
        "DiscForge ánh xạ cùng một LBA vật lý của tệp vào cả bản ghi thư mục ISO/Joliet và File Entry của UDF.",
        "Kiểm tra mức sử dụng dung lượng để xem phần siêu dữ liệu rất nhỏ được thêm cho bộ mô tả kép.",
        "UDF Bridge (UDF 1.02 + ISO 9660) là định dạng tiêu chuẩn được đầu phát DVD-Video độc lập và máy console yêu cầu."
    ),
    ht(
        "filename_compliance_scanner",
        "Trình quét tuân thủ tên tệp & Chuẩn hóa tự động",
        "Phát hiện ký tự không hợp lệ, thư mục lồng quá sâu hoặc trùng tên trước khi tạo ảnh đĩa.",
        "Mở Soạn thảo -> Hệ thống tệp & Thông tin hoặc xem các cảnh báo hiển thị phía trên danh sách làm việc.",
        "Kiểm tra các tên tệp vi phạm quy tắc ISO 9660 Cấp 1/2 (như khoảng trắng, ký hiệu đặc biệt hoặc dài hơn chuẩn 8.3).",
        "Ngay cả khi giữ nguyên tên gốc cho Joliet/UDF, DiscForge vẫn tạo tên dự phòng ISO 8.3 không trùng lặp khi xuất ảnh.",
        "Giữ độ sâu thư mục tối đa 8 cấp giúp đảm bảo tuân thủ nghiêm ngặt ECMA-119 khi tắt Joliet hoặc Rock Ridge."
    ),
    ht(
        "multi_extent_large_files",
        "Tệp lớn Multi-Extent (>4 GB ISO Cấp 3 & UDF)",
        "Tạo đĩa Blu-ray, HD-DVD và đĩa lưu trữ chứa tệp đơn lớn hơn 4 GiB.",
        "Chọn mức dung lượng DVD-9, HD-DVD hoặc Blu-ray để đủ chỗ cho tệp vượt quá 4 GiB.",
        "Chọn UDF 2.01/2.50 hoặc ISO 9660 Cấp 3 trong Hệ thống tệp & Thông tin.",
        "DiscForge tự động chia vùng dữ liệu tệp >4 GiB thành chuỗi bản ghi thư mục nối tiếp nhau với cờ tiếp tục.",
        "ISO Cấp 1 và Cấp 2 bị giới hạn 4 GiB trừ 1 byte mỗi tệp; luôn dùng Cấp 3 hoặc UDF cho kho nén và tệp MKV/WIM lớn."
    ),
    ht(
        "volume_metadata_ids",
        "Nhãn đĩa, ID Hệ thống & Siêu dữ liệu Nhà xuất bản",
        "Tùy chỉnh các mã định danh Primary Volume Descriptor hiển thị khi gắn đĩa trên mọi máy tính.",
        "Mở Soạn thảo -> Hệ thống tệp & Thông tin và tìm mục Siêu dữ liệu đĩa.",
        "Nhập Nhãn đĩa ngắn gọn (tự chuẩn hóa cho ISO 9660 và giữ nguyên trong Joliet/UDF) cùng ID Hệ thống và Nhà xuất bản tùy chọn.",
        "Kiểm tra cài đặt Dung lượng & Nhãn nếu bạn muốn đồng bộ nhãn từ màn hình Dung lượng.",
        "Dùng chữ in hoa, chữ số và dấu gạch dưới cho Nhãn đĩa nếu đĩa dùng trên DOS, máy cổ hoặc tập lệnh khởi động BIOS."
    ),
    ht(
        "el_torito_basics",
        "Kiến thức cơ bản về Đĩa khởi động El Torito",
        "Biến bất kỳ đĩa ISO hoặc ISO+UDF nào thành ảnh đĩa quang khởi động BIOS hoặc UEFI bằng bộ mô tả El Torito.",
        "Chuyển sang thẻ Boot & Đầu ra trong màn hình Soạn thảo rồi bật Ảnh khởi động El Torito.",
        "Chọn tệp nhị phân khởi động chính (như isolinux.bin, grub2 eltorito.img, efiboot.img hoặc ảnh đĩa mềm DOS 1.44 MB).",
        "DiscForge tự động chèn Boot Record Volume Descriptor tại Sector 17 và xây dựng Boot Catalog.",
        "El Torito hoạt động trên ảnh .ISO, .IMG chuẩn và ảnh đĩa BIN/CUE Mode 1 hoặc CHD."
    ),
    ht(
        "bios_vs_uefi_boot",
        "Nền tảng Legacy x86 BIOS so với UEFI / EFI",
        "Chọn đúng Platform ID El Torito (0x00 x86 BIOS hoặc 0xEF EFI) cho phần cứng hoặc máy ảo mục tiêu.",
        "Trong Soạn thảo -> Boot & Đầu ra, chọn 80x86 / Legacy BIOS cho PC cổ, QEMU Legacy BIOS, DOS hoặc ISOLINUX.",
        "Chọn UEFI / EFI khi khởi động phần sụn UEFI hiện đại hoặc VMware/QEMU OVMF bằng ảnh phân vùng hệ thống EFI định dạng FAT (efiboot.img).",
        "Kiểm tra tệp ISO tạo ra trong Trình khám phá để xác nhận mã nền tảng và cờ Khởi động.",
        "Phần sụn UEFI yêu cầu chặt chẽ chế độ Không giả lập trỏ đến ảnh ESP FAT12/FAT16/FAT32 chứa /EFI/BOOT/BOOTX64.EFI."
    ),
    ht(
        "no_emulation_boot",
        "Ảnh khởi động Không giả lập (ISOLINUX / GRUB / Windows)",
        "Cấu hình trình nạp khởi động hiện đại đọc trực tiếp từ đĩa quang qua mở rộng BIOS INT 13h.",
        "Bật El Torito trong Soạn thảo -> Boot & Đầu ra và đặt Kiểu giả lập thành Không giả lập.",
        "Chọn tệp nhị phân trình nạp khởi động của bạn (ví dụ isolinux.bin, cdboot.bin hoặc etfsboot.com).",
        "Điều chỉnh Số sector cần nạp (thường là 4 sector = 2048 byte cho ISOLINUX, hoặc 8 cho etfsboot.com của Windows).",
        "Nếu ảnh ISOLINUX báo lỗi checksum khi chạy trong QEMU hoặc VirtualBox, hãy bật Vá bảng Boot Info Table."
    ),
    ht(
        "floppy_hdd_boot_emulation",
        "Chế độ Giả lập Đĩa mềm & Ổ cứng khi khởi động",
        "Giả lập đĩa mềm 1.2 MB, 1.44 MB, 2.88 MB (ổ A:) hoặc ảnh ổ cứng từ một đĩa CD khởi động.",
        "Tạo ảnh đĩa mềm FAT12 trong Tạo đĩa mềm (hoặc nhập tệp .IMA/.IMG có sẵn).",
        "Chọn Gắn vào El Torito Boot ngay từ Tạo đĩa mềm, hoặc chọn giả lập Đĩa mềm 1.44 / 2.88 / 1.2 MB trong Boot & Đầu ra.",
        "Khi khởi động trên Legacy BIOS hoặc PCem/DOSBox/QEMU, đĩa sẽ gắn ảnh đĩa mềm làm ổ A:.",
        "Giả lập đĩa mềm tự động đặt Số sector cần nạp về 1 (sector boot 512 byte) đúng theo chuẩn El Torito 1.0."
    ),
    ht(
        "load_segment_sectors",
        "Đoạn nạp (0x07C0) & Số lượng Sector khởi động",
        "Tinh chỉnh phân đoạn bộ nhớ real-mode và số sector ảo 512 byte cho các trình nạp khởi động tùy biến.",
        "Giữ Đoạn nạp ở 0x07C0 (địa chỉ vào chuẩn 0000:7C00) trừ khi tài liệu trình nạp yêu cầu khác.",
        "Đặt Số sector cần nạp bằng số khối 512 byte mà BIOS phải nạp vào RAM trước khi nhảy tới thực thi (ví dụ 4 cho ISOLINUX 2048 byte).",
        "Giữ Số sector bằng 1 khi sử dụng chế độ giả lập Đĩa mềm hoặc Ổ cứng.",
        "Giá trị thập lục phân 07C0 là chuẩn cho hầu hết stub boot x86 BIOS; một số nhân HĐH riêng dùng 0x0000 làm viết tắt của 0x07C0."
    ),
    ht(
        "boot_info_table",
        "Bảng Boot Info Table (Tương thích ISOLINUX / mkisofs)",
        "Tự động vá bảng Boot Information Table dài 56 byte tại offset 8 bên trong tệp nhị phân khởi động.",
        "Bật Vá Boot Info Table trong Soạn thảo -> Boot & Đầu ra khi dùng ảnh khởi động ISOLINUX hoặc SYSLINUX.",
        "Khi tạo ảnh, DiscForge chèn PVD LBA (16), LBA bắt đầu của tệp boot, độ dài byte chính xác và tổng kiểm cộng 32-bit.",
        "Tắt tùy chọn này đối với etfsboot.com của Windows, ảnh EFI hoặc ảnh giả lập đĩa mềm.",
        "Nếu không vá Boot Info Table, ISOLINUX sẽ báo lỗi 'ISOLINUX: Image checksum error, sorry...' khi khởi động."
    ),
    ht(
        "dual_bios_uefi_boot",
        "Đĩa khởi động kép BIOS + UEFI Hybrid",
        "Chèn cả mục khởi động Legacy x86 BIOS và Section Header UEFI phụ trong cùng một danh mục El Torito.",
        "Cấu hình ảnh khởi động x86 BIOS chính (như isolinux.bin hoặc ảnh đĩa mềm DOS) trong Soạn thảo -> Boot & Đầu ra.",
        "Gắn thêm Ảnh khởi động EFI phụ (ví dụ efiboot.img) ở phần Hybrid UEFI ngay bên dưới.",
        "DiscForge nối thêm El Torito Section Header (0x91) với Platform ID 0xEF để cả Legacy BIOS và UEFI đều boot được cùng một ISO.",
        "Kiểm tra ảnh sau khi tạo trong Chi tiết đĩa để xác nhận cả hai mục BIOS và UEFI hiển thị đầy đủ."
    ),
    ht(
        "inspecting_boot_catalog",
        "Kiểm tra & Xác minh Boot Catalog",
        "Rà soát danh mục El Torito, LBA khởi động, Platform ID và cờ Boot Info Table của đĩa vừa tạo.",
        "Mở tệp .ISO vừa tạo trong Trình khám phá hoặc nhấn Chi tiết đĩa sau khi hoàn tất.",
        "Kiểm tra mục El Torito Boot để xem trạng thái Bootable, Nền tảng (BIOS hoặc UEFI), Chế độ giả lập và Boot Image LBA.",
        "Xác nhận kích thước byte của ảnh boot và các bước kiểm tra checksum đều đạt mà không có cảnh báo.",
        "Bạn cũng có thể bật Xác minh sau khi ghi trong Cài đặt để tự động kiểm tra bộ mô tả khối và Boot Catalog ngay sau mỗi lần tạo."
    ),
    ht(
        "red_book_audio_cd",
        "Audio CD Red Book (PCM Stereo 16-bit 44.1 kHz)",
        "Tìm hiểu cách DiscForge mã hóa các khung âm thanh 2352 byte ở tốc độ 75 khung/giây cho đầu đĩa thật và trình giả lập.",
        "Chọn mẫu Audio CD (CD-DA) Nâng cao hoặc đặt Chế độ Sector sang CD-DA Audio (2352 B).",
        "Thêm trực tiếp các bản nhạc vào không gian ROOT (hoặc AUDIO_TRACKS trong Mixed-Mode CD).",
        "DiscForge giải mã, lấy mẫu lại về PCM stereo little-endian 44,100 Hz 16-bit và căn chỉnh từng track chuẩn khung CD 2352 byte.",
        "Mỗi giây âm thanh Red Book chiếm đúng 75 sector (176,400 byte/giây), tối đa ~74–80 phút trên một đĩa CD-R tiêu chuẩn."
    ),
    ht(
        "supported_audio_formats",
        "Định dạng Audio hỗ trợ & Tự động chuyển đổi",
        "Nhập các tệp WAV, MP3, FLAC, OGG, M4A/AAC, AIFF hoặc WMA mà không cần chuyển đổi thủ công trước.",
        "Trong Soạn thảo ở chế độ Audio CD, nhấn Thêm track âm thanh để chọn tệp ở bất kỳ định dạng nào được hỗ trợ.",
        "DiscForge tự động giải mã MP3, FLAC, OGG, M4A, AIFF, WMA và tệp WAV khác tần số 44.1 kHz qua Android MediaExtractor/MediaCodec khi tạo đĩa.",
        "Nghe thử từng track ngay tại chỗ hoặc chuyển đổi trước bằng bộ lọc tùy chỉnh trong Audio Converter Pro.",
        "Các tệp phụ trợ không phải âm thanh (.lrc, .txt, .cdg) trong EXTRAS_DATA/CDG_LYRICS/ sẽ tự động được loại khỏi danh sách track nhạc."
    ),
    ht(
        "track_reordering_pregap_flags",
        "Sắp xếp Track, Khoảng nghỉ Index 00 & Cờ Subcode",
        "Điều chỉnh thứ tự track, khoảng lặng pregap 2 giây, Pre-Emphasis (PRE), Copy Permitted (DCP) và cờ 4CH.",
        "Dùng các nút đổi vị trí track trong chế độ Audio CD để sắp xếp Track 01..99 theo ý muốn.",
        "Nhấn Siêu dữ liệu Track / CD+G trên bất kỳ hàng track nào để đặt số khung nghỉ Index 00 (150 khung = 2.00 giây).",
        "Bật/tắt các cờ subcode CUE tùy chọn (PRE, DCP, 4CH) để ghi vào cả tệp .CUE/.TOC và bit điều khiển subcode kênh Q.",
        "Không cần ghi đè pregap riêng cho Track 01 trừ khi cần thiết; khoảng nghỉ 2 giây bắt buộc của Track 01 luôn được chuẩn CUE/CHD xử lý tự động."
    ),
    ht(
        "cd_text_metadata",
        "Chỉnh sửa siêu dữ liệu CD-TEXT (Album, Ca sĩ, ISRC)",
        "Nhúng tên album, nghệ sĩ biểu diễn, nhạc sĩ và mã ISRC vào tệp CUE sheet và CDRDAO TOC.",
        "Nhấn Album & Subcode trên thanh công cụ Audio CD để cấu hình Tên Album, Nghệ sĩ Album, Nhạc sĩ và mã UPC/EAN toàn đĩa.",
        "Mở siêu dữ liệu từng track để gán Tên bài hát, Ca sĩ và mã ISRC 12 ký tự riêng cho mỗi track.",
        "DiscForge xuất các chỉ thị TITLE, PERFORMER, CATALOG và ISRC chuẩn vào trình mô tả .CUE và .TOC.",
        "Thông tin CD-TEXT sẽ tự động hiển thị trên đầu đĩa ô tô tương thích, đầu CD dân dụng và trình phát như foobar2000 hoặc VLC."
    ),
    ht(
        "cdg_lyrics_editor_import",
        "Trình soạn lời đồ họa CD+G (Nhập .lrc & .txt)",
        "Tạo đồ họa karaoke từ tệp lời có mốc thời gian .lrc hoặc dòng văn bản .txt trực tiếp trong từng track âm thanh.",
        "Nhấn biểu tượng Lời bài hát / CD+G trên bất kỳ track nhạc nào trong Soạn thảo để mở Studio Lời Đồ họa CD+G.",
        "Dán lời bài hát hoặc nhấn Nhập .LRC / .TXT để nạp tệp lời có sẵn từ bộ nhớ.",
        "Với tệp .txt thuần không có mốc thời gian, DiscForge tự động chia đều các dòng theo thời lượng bài hát, hoặc bạn có thể chỉnh tay [mm:ss.xx].",
        "Bật Lời CD+G trên một track sẽ tự động kích hoạt cả đồ họa subchannel R-W Red Book và tệp đồng bộ .cdg/.lrc/.txt trong EXTRAS_DATA/CDG_LYRICS/."
    ),
    ht(
        "cdg_palettes_preview",
        "Tùy chỉnh Bảng màu CD+G, Viền & Xem trước trực tiếp",
        "Xem trước khung hình đồ họa karaoke 300x216 theo thời gian thực và đổi bảng màu trước khi tạo đĩa.",
        "Trong hộp thoại Studio Lời CD+G, chọn một bảng màu hiển thị (Classic Blue, Midnight Neon, Amber Retro, Emerald hoặc Crimson).",
        "Dùng thanh trượt thời gian hoặc Phát xem trước để kiểm tra đồ họa ô 12x6 pixel tại bất kỳ đoạn nào của bài hát.",
        "Xuất tệp .CDG hoặc .LRC độc lập bất cứ lúc nào bằng các nút xuất ngay trong hộp thoại.",
        "DiscForge lặp lại lệnh Load Color Table và Border Preset sau đoạn dẫn đầu và mỗi ~3 giây để trình giả lập không bị lỡ cập nhật bảng màu."
    ),
    ht(
        "rw_raw_subchannels",
        "Subchannel RW_RAW nhúng (BIN & CHD 2448-Byte)",
        "Hiểu cách 96 byte subcode Red Book P-W được đan xen vào đĩa BIN/CUE, TOC/BIN và CHD phát được CD+G.",
        "Khi có ít nhất một track bật lời CD+G, hãy chọn định dạng đầu ra BIN/CUE, TOC/BIN hoặc MAME CHD.",
        "DiscForge mã hóa 96 byte subchannel P-W mỗi sector bằng chẵn lẻ Reed-Solomon GF(64) IEC 60908, đan xen 8 gói và mã thời gian CRC-16 kênh Q.",
        "Tệp .CUE ghi rõ track CD+G là TRACK xx CDG (2448 byte/sector) trong khi track nhạc thường vẫn là TRACK xx AUDIO (2352 byte/sector).",
        "Nạp tệp .CUE hoặc .CHD tạo ra vào Sega Saturn, CD-i, RetroArch (Beetle Saturn / Mednafen) hoặc VLC hỗ trợ CD+G để xem lời chạy trên màn hình."
    ),
    ht(
        "enhanced_cd_extra_session2",
        "Enhanced CD-Extra Phiên 2 & EXTRAS_DATA/CDG_LYRICS",
        "Cung cấp tệp lời đọc được trên máy tính và nội dung tặng kèm ở Phiên 2 cùng với các track nhạc Red Book.",
        "Dùng mẫu Audio CD (CD-DA) Nâng cao hoặc bật Enhanced CD-Extra (Phiên 2) trong mục Album & Subcode.",
        "Đặt mọi tệp dữ liệu máy tính tặng kèm vào EXTRAS_DATA/; các tệp .cdg, .lrc và .txt tạo ra sẽ tự động đồng bộ vào EXTRAS_DATA/CDG_LYRICS/.",
        "Khi tạo đĩa, DiscForge nối thêm 150 sector post-gap và ghi một track Phiên 2 ISO 9660 + Joliet Mode 1 sạch sẽ không trùng lặp tệp.",
        "Khi mở BIN/CUE Enhanced CD trong Trình khám phá DiscForge, bạn có thể vừa phát/trích xuất nhạc Phiên 1 vừa duyệt/giải nén tệp CDG_LYRICS ở Phiên 2."
    ),
    ht(
        "mixed_mode_audio_data",
        "Bố cục Mixed-Mode Audio / Data CD (Track 01 + Nhạc)",
        "Kết hợp hệ thống tệp dữ liệu PC/Mac ở Track 01 cùng các track nhạc Red Book phát được từ Track 02..N.",
        "Chọn mẫu Dự án Audio / Data CD trong thẻ Mẫu.",
        "Đặt tệp game PC, sách hướng dẫn hoặc bộ cài vào DATA/ (ghi thành Track 01 Mode 1/2352) và tệp nhạc vào AUDIO_TRACKS/ (Track 02..N).",
        "Xuất dưới dạng BIN/CUE, TOC/BIN hoặc CHD để trình giả lập và máy tính cổ nhận diện đồng thời cả đĩa dữ liệu lẫn nhạc nền CD.",
        "Mixed-Mode CD khác Enhanced CD-Extra: Mixed-Mode đặt Dữ liệu ở Track 01 trước, còn CD-Extra đặt Nhạc trước và Dữ liệu ở Phiên 2."
    ),
    ht(
        "vcd_2_0_authoring",
        "Cấu trúc Video CD (VCD 2.0) & Kho khởi tạo",
        "Tạo đĩa BIN/CUE White Book Video CD 2.0 với các thư mục chuẩn VCD/, MPEGAV/, EXT/ và CDI/.",
        "Chọn Video CD (VCD 2.0) trong thẻ Mẫu để nạp cây thư mục khởi tạo tích hợp sẵn.",
        "Nhập luồng video MPEG-1 (.mpg, .mpeg, .dat) của bạn vào thư mục MPEGAV/ hoặc SEGMENT/.",
        "DiscForge tạo bảng điều khiển INFO.VCD và ENTRIES.VCD rồi xuất các sector BIN+CUE Mode 2/XA 2352 byte.",
        "Để đầu đĩa VCD phần cứng đọc mượt, hãy mã hóa video MPEG-1 ở 352x240 (NTSC) hoặc 352x288 (PAL) với âm thanh MP2 stereo 44.1 kHz."
    ),
    ht(
        "svcd_authoring",
        "Soạn thảo Super Video CD (SVCD / MPEG2) Mode 2 XA",
        "Chuẩn bị bố cục Super Video CD với các thư mục SVCD/, MPEG2/, EXT/ và SEGMENT/ theo định dạng Mode 2 Form 2.",
        "Áp dụng mẫu Super Video CD / Super Audio CD từ thẻ Mẫu.",
        "Nhập luồng chương trình MPEG-2 (.mpg, .mpeg, .m2v, .dat) vào MPEG2/ và menu ảnh tĩnh tùy chọn vào SEGMENT/.",
        "Xuất ra BIN/CUE hoặc CDRDAO TOC/BIN dùng Mode 2 Form 2 (tải dữ liệu 2324 byte trong khung thô 2352 byte).",
        "Luôn bật ISO 9660 Cấp 1 khi tạo SVCD và VCD để đầu phát DVD/VCD độc lập tìm thấy tệp điều khiển nhanh chóng."
    ),
    ht(
        "dvd_video_bridge",
        "DVD-Video (VIDEO_TS / AUDIO_TS) & Cầu nối UDF 1.02",
        "Đóng gói bộ tệp DVD-Video IFO, BUP và VOB thành ảnh ISO chuẩn UDF 1.02 + ISO 9660 Bridge.",
        "Chọn mẫu DVD-Video trong thẻ Mẫu để tạo hai thư mục VIDEO_TS/ và AUDIO_TS/.",
        "Nhập các tệp VIDEO_TS.IFO, VIDEO_TS.BUP, VTS_01_0.IFO và VTS_01_x.VOB vào VIDEO_TS/.",
        "Giữ nguyên tùy chọn UDF Bridge (UDF 1.02 + ISO 9660) và đặt dung lượng DVD-5 (4.7 GB) hoặc DVD-9 (8.5 GB) trước khi tạo .ISO.",
        "Đầu phát DVD-Video đòi hỏi tên tệp chữ IN HOA trong VIDEO_TS/ và UDF Revision 0x0102 để tương thích với đầu máy dân dụng."
    ),
    ht(
        "bluray_udf_250",
        "Blu-ray BD-R (UDF 2.50 Extended File Entries)",
        "Tạo đĩa dữ liệu BD-R 25 GB+ hoặc sao lưu BDMV dùng phân vùng metadata UDF 2.50.",
        "Chọn Đĩa dữ liệu Blu-ray từ thẻ Mẫu (đã cấu hình sẵn BD-R 25 GB và UDF 2.50).",
        "Thêm các tệp nén, bản sao lưu hoặc thư mục BDMV/CERTIFICATE trực tiếp vào ROOT.",
        "Nếu cần vượt quá 25 GB, hãy điều chỉnh số sector trong màn hình Dung lượng trước khi tạo ảnh .ISO.",
        "DiscForge ghi chính xác ECMA-167 Extended File Entries (Tag 266) và Metadata Partition Mirror cho UDF 2.50/2.60."
    ),
    ht(
        "hddvd_authoring",
        "Soạn thảo HD-DVD (HVDVD_TS & ADV_OBJ)",
        "Tạo ảnh đĩa HD-DVD UDF 2.50 một lớp 15 GB hoặc hai lớp 30 GB hoàn chỉnh.",
        "Chọn Đĩa dữ liệu / Video HD-DVD trong Mẫu để khởi tạo thư mục HVDVD_TS/ và ADV_OBJ/.",
        "Đặt tệp .EVO, .IFO và .BUP vào HVDVD_TS/ và tệp XML/manifest tương tác vào ADV_OBJ/.",
        "Chọn HD-DVD 15 GB hoặc HD-DVD 30 GB trong Dung lượng trước khi xuất tệp .ISO.",
        "HD-DVD sử dụng UDF 2.50 tương tự Blu-ray; DiscForge tự động áp dụng UDF Revision 0x0250 khi dùng mẫu này."
    ),
    ht(
        "sector_modes_explained",
        "Giải thích Mode 1 (2048 B) vs Mode 2 Form 1 & Form 2 (2324 B)",
        "Hiểu rõ khung sector vật lý, phần đầu đồng bộ sync, mã sửa lỗi EDC/ECC và kích thước dữ liệu hữu ích.",
        "Dùng Mode 1 (2048 B) cho đĩa CD dữ liệu, DVD và ảnh .ISO Blu-ray chuẩn có bảo vệ EDC/ECC đầy đủ.",
        "Dùng Mode 2 Form 1 (2048 B trong khung thô 2352 B) cho các track dữ liệu CD-ROM XA.",
        "Dùng Mode 2 Form 2 (2324 B trong khung thô 2352 B) cho luồng video VCD/SVCD nơi băng thông cao thay cho byte ECC.",
        "Khi xuất định dạng thô 2352 byte (BIN/CUE, CCD, MDF, CHD), DiscForge tính đủ header sync 12 byte, địa chỉ MSF và chẵn lẻ Reed-Solomon P/Q ECC."
    ),
    ht(
        "cue_sheet_editing",
        "Chỉnh sửa trực tiếp CUE Sheet & Bố cục Track tùy biến",
        "Xem lại và tự chỉnh sửa trình mô tả .CUE được sinh ra trước khi ghi ảnh đĩa quang BIN/CUE.",
        "Đặt Định dạng đầu ra thành BIN/CUE trong Soạn thảo -> Boot & Đầu ra rồi nhấn Sửa CUE.",
        "Kiểm tra các dòng FILE, TRACK (AUDIO / CDG / MODE1/2352 / MODE2/2352), FLAGS, INDEX 00/01 và CD-TEXT.",
        "Lưu chỉnh sửa để ghi đè CUE tự động, hoặc nhấn Đặt lại để sinh lại động từ không gian làm việc.",
        "Dù có chỉnh chú thích hay tiêu đề track trong CUE, hãy giữ đúng số thứ tự TRACK và tham chiếu FILE khớp với workspace."
    ),
    ht(
        "iso_vs_img_formats",
        "ISO chuẩn (.iso) so với Ảnh đĩa quang thô (.img)",
        "Biết khi nào nên xuất .ISO 2048 byte phổ thông và khi nào chọn bản kết xuất sector thô .IMG.",
        "Giữ Định dạng đầu ra ở ISO chuẩn (.iso) cho CD dữ liệu, bộ cài khởi động, DVD-Video, HD-DVD và Blu-ray.",
        "Chọn Ảnh quang thô IMG (.img) khi phần mềm ghi hoặc máy ảo đời cũ yêu cầu cụ thể phần mở rộng .img.",
        "Lưu ý rằng dự án Audio CD và Mode 2/XA bắt buộc dùng định dạng đa track thô như BIN/CUE, TOC/BIN hoặc CHD.",
        "Ảnh .ISO luôn sử dụng sector logic 2048 byte và không thể chứa track âm thanh Red Book hoặc luồng Mode 2 Form 2."
    ),
    ht(
        "bin_cue_multitrack",
        "BIN/CUE Đa Track & CUE Sheet Nhiều Tệp BIN",
        "Hiểu cách hoạt động của CUE đơn-BIN và đa-BIN trên Audio CD, Mixed-Mode và Enhanced CD-Extra.",
        "Trong Soạn thảo -> Boot & Đầu ra, chọn BIN / CUE (.bin + .cue) và lưu cả tệp ảnh .bin lẫn tệp .cue đi kèm khi được hỏi.",
        "Giữ cả hai tệp trong cùng thư mục với tên khớp nhau để trình giả lập và trình phát tự động tìm đúng FILE.",
        "Khi mở CUE nhiều BIN của bên thứ ba (Track 1.bin, Track 2.bin) trong Trình khám phá hoặc Trình chuyển đổi, dùng Tự khớp thư mục hoặc Định vị BIN.",
        "Với Enhanced Audio CD có CD+G, DiscForge ghi liền mạch các track CDG 2448 byte và track Phiên 2 Mode 1 2352 byte vào một tệp .bin duy nhất."
    ),
    ht(
        "ccd_toc_formats",
        "Định dạng CloneCD (CCD/BIN) & Cdrdao (TOC/BIN)",
        "Tạo và chuyển đổi ảnh đĩa quang bằng tệp điều khiển .ccd của CloneCD hoặc trình mô tả .toc của cdrdao.",
        "Chọn CCD / BIN hoặc TOC / BIN trong Soạn thảo -> Boot & Đầu ra hoặc CDs Converter.",
        "CCD/BIN ghép ảnh sector thô 2352 byte với bảng TOC [Entry] có cấu trúc tương thích CloneCD và các trình giả lập cổ.",
        "TOC/BIN xuất định dạng TRACK AUDIO / RW_RAW, CD_TEXT, PREGAP và DATAFILE chuẩn cdrdao (hỗ trợ cả bước nhảy CD+G 2448 byte).",
        "TOC/BIN rất phù hợp cho quy trình ghi đĩa cdrdao trên Linux và bảo toàn trọn vẹn CD-TEXT lẫn subchannel RW_RAW CD+G."
    ),
    ht(
        "mdf_nrg_containers",
        "Định dạng Alcohol 120% (MDF/MDS) & Nero (.nrg)",
        "Làm việc với cặp mô tả Alcohol 120% và tệp đĩa đơn DAO/TAO (.nrg) của Nero.",
        "Chọn MDF / MDS (.mdf + .mds) khi công cụ lưu trữ hoặc trình giả lập ưu tiên bộ mô tả track của Alcohol 120%.",
        "Chọn Nero Image (.nrg) để đóng gói track dữ liệu ISO/UDF kèm phần cuối NER5 và bảng phiên DAOI/ETNF trong một tệp duy nhất.",
        "Dùng CDs Converter để giải nén hoặc chuyển ảnh .nrg hay .mdf/.mds có sẵn sang .iso hoặc .chd chuẩn.",
        "Nero .nrg lưu bộ mô tả phiên ở cuối tệp với chữ ký NER5, giúp các sector 0–15 vẫn đọc được bởi trình đọc ISO 9660."
    ),
    ht(
        "cso_and_chd_archives",
        "Tạo ảnh nén ISO (.cso) & MAME CHD (.chd)",
        "Tiết kiệm hàng gigabyte dung lượng bằng cách nén ảnh đĩa quang không mất dữ liệu sang .CSO hoặc MAME .CHD v4/v5.",
        "Chọn Compressed ISO (.cso) cho ảnh lưu trữ ISO 2048 byte tiêu chuẩn dùng nén khối zlib.",
        "Chọn MAME CHD (.chd) cho ảnh CD-ROM, Audio CD, CD+G, Mixed-Mode hoặc DVD kèm siêu dữ liệu track CHT2/CHGD.",
        "Mở lại tệp .CSO hoặc .CHD trong Trình khám phá hoặc CDs Converter bất kỳ lúc nào để duyệt tệp, trích xuất nhạc hoặc giải nén về .ISO/.BIN.",
        "Bộ mã hóa CHD v5 của DiscForge xử lý tự nhiên khung subchannel CD+G 2448 byte, ghi đúng thẻ SUBTYPE:RW_RAW cho Beetle Saturn và RetroArch."
    ),
    ht(
        "cds_image_converter_overview",
        "Tổng quan Trình chuyển đổi CDs & Đổi định dạng",
        "Chuyển đổi giữa các định dạng tệp chứa hoặc dựng lại hệ thống tệp trên ảnh đĩa có sẵn chỉ với vài chạm.",
        "Mở CDs Converter từ Trang chủ và chọn một ảnh nguồn (.iso, .bin, .img, .nrg, .cso, .chd, .mdf).",
        "Với tệp .BIN/.MDF thô, tùy chọn gắn kèm tệp .CUE, .CCD, .TOC hoặc .MDS để nhận diện chính xác cấu trúc đa track.",
        "Chọn định dạng đích hoặc chế độ chuyển đổi hệ thống tệp, chỉnh tùy chọn nén rồi nhấn Chuyển đổi.",
        "Bạn có thể mở kiểm tra trực tiếp ảnh nguồn hoặc ảnh đầu ra trong Trình khám phá chỉ bằng một chạm ngay từ màn hình Chuyển đổi."
    ),
    ht(
        "converting_iso_bin_chd_fs",
        "Chuyển đổi qua lại ISO, BIN/CUE, CHD, CSO & Hệ thống tệp",
        "Nâng cấp ảnh ISO 9660 lên Joliet, Rock Ridge hoặc UDF, hoặc đóng gói BIN/CUE thô thành một tệp CHD gọn nhẹ.",
        "Nạp tệp .ISO vào CDs Converter và chọn Chế độ đích: ISO+Joliet, ISO+Rock Ridge, UDF hoặc ISO+UDF Bridge để dựng lại hệ thống tệp.",
        "Nạp .BIN + .CUE đa track và chọn CHD (.chd) để lưu trữ toàn bộ track âm thanh + dữ liệu có nén.",
        "Chọn ISO (.iso) trên mọi ảnh đơn track Mode 1/2048 hoặc Mode 2 Form 1 để lọc bỏ phần đầu sync/ECC 2352 byte gọn gàng.",
        "Audio CD và đĩa đa track không thể làm phẳng thành .ISO; hãy dùng CHD, BIN/CUE, CCD/BIN hoặc TOC/BIN để giữ nguyên mọi track nhạc."
    ),
    ht(
        "post_write_verification_checksums",
        "Xác minh toàn vẹn sau khi ghi & Tổng kiểm Hash",
        "Đảm bảo ảnh đĩa quang tạo ra có Primary Volume Descriptor, Boot Catalog hợp lệ và mã hash chính xác.",
        "Bật Xác minh ISO sau khi tạo trong Cài đặt để DiscForge tự kiểm tra cấu trúc ngay sau khi ghi xong.",
        "Sau khi tạo ảnh .ISO hoặc UDF, nhấn Kiểm tra Checksum trên biểu ngữ hoàn tất hoặc thẻ Chi tiết đĩa.",
        "Đối chiếu mã MD5 và SHA-256 tính được với mã hash phát hành chính thức hoặc sao chép để lưu trữ kiểm chứng.",
        "Quá trình băm MD5 và SHA-256 đọc luồng theo từng khối 1 MB nên rất nhanh và không gây treo máy kể cả trên ảnh DVD >4.7 GB."
    ),
    ht(
        "opening_browsing_images",
        "Mở & Duyệt ảnh đĩa quang có sẵn",
        "Xem nội dung ISO 9660, Joliet, Rock Ridge, UDF, CSO, NRG, CHD, BIN/CUE và MDF/MDS mà không cần giải nén trước.",
        "Mở thẻ Trình khám phá và nhấn Mở ảnh (hoặc Mở .CUE cho tệp mô tả .cue/.ccd/.toc/.mds).",
        "DiscForge tự động phân tích bộ mô tả khối, cây tệp, mốc thời gian, LBA và danh sách track âm thanh.",
        "Nhấn vào thư mục bất kỳ để mở sâu vào trong, hoặc nhấn Sửa trong Soạn thảo để nhập toàn bộ cây tệp vào không gian làm việc.",
        "Bạn cũng có thể mở trực tiếp tệp .ISO/.CUE từ trình quản lý tệp Android bằng tùy chọn 'Mở bằng DiscForge'."
    ),
    ht(
        "extracting_files_folders_zip",
        "Giải nén Tệp lẻ, Thư mục & Kho lưu trữ ZIP",
        "Trích xuất từng mục riêng lẻ, nhiều mục đã chọn, toàn bộ thư mục hoặc cả đĩa thành thư mục sạch hay tệp .ZIP.",
        "Nhấn vào bất kỳ hàng tệp nào trong Trình khám phá để lưu trực tiếp tệp đó qua trình chọn vị trí của Android.",
        "Dùng chế độ Chọn để đánh dấu nhiều tệp/thư mục rồi nhấn Giải nén mục đã chọn hoặc Giải nén ZIP.",
        "Nhấn Giải nén tất cả để giải nén toàn bộ hệ thống tệp vào bất kỳ thư mục SAF nào trên bộ nhớ trong hoặc thẻ SD.",
        "Mọi tác vụ giải nén dài đều hiển thị tiến trình trực tiếp cùng nút Hủy giúp bạn chủ động kiểm soát với ảnh nhiều gigabyte."
    ),
    ht(
        "mounting_multifile_cue_bin",
        "Gắn bộ CUE + BIN nhiều tệp cùng lúc",
        "Liên kết các tệp .BIN tách track kiểu Redump (Track-01/Track-02) với tệp .CUE nhanh chóng trên Android SAF.",
        "Nhấn Mở .CUE trong Trình khám phá và chọn tệp .cue của bạn.",
        "Nếu CUE tham chiếu tới một hoặc nhiều tệp .bin bên ngoài, nhấn Tự khớp thư mục rồi chọn thư mục chứa các tệp BIN.",
        "Hoặc nhấn Định vị BIN trên từng track riêng lẻ hay Định vị nhiều BIN để chọn tất cả tệp track trong một lần.",
        "Tự khớp thư mục đối chiếu mọi mục FILE \"...\" không phân biệt hoa thường chỉ trong tích tắc—kể cả đĩa có hơn 40 track âm thanh rời."
    ),
    ht(
        "audio_cd_playback_preview",
        "Nghe thử Track Audio CD & Điều khiển phát",
        "Nghe trước các track PCM Red Book trong ảnh BIN/CUE, CHD, TOC/BIN và CCD/BIN trước khi trích xuất.",
        "Mở bất kỳ đĩa Audio CD hoặc Mixed-Mode nào trong Trình khám phá để hiện phần Track Audio CD.",
        "Nhấn Phát trên bất kỳ hàng track nào để phát trực tiếp PCM 44.1 kHz 16-bit thô qua Android AudioTrack.",
        "DiscForge tự động tách bỏ 96 byte subchannel CD+G RW_RAW trên track 2448 byte để âm thanh nghe thử trong trẻo.",
        "Khi mở đĩa Enhanced CD-Extra, cả các track nhạc Phiên 1 lẫn tệp ISO/Joliet Phiên 2 đều hiển thị rõ ràng trong Trình khám phá."
    ),
    ht(
        "ripping_audio_cds",
        "Trích xuất Audio CD sang WAV, FLAC, MP3, OGG & M3U",
        "Lưu các bản nhạc không mất dữ liệu hoặc nén gọn kèm danh sách phát M3U tùy chọn từ mọi ảnh Audio CD đang gắn.",
        "Trong bảng Track Audio CD của Trình khám phá, nhấn Trích xuất trên một track hoặc chọn nhiều track để trích xuất hàng loạt.",
        "Chọn WAV (PCM 16-bit), FLAC (nén không mất dữ liệu), MP3 hoặc OGG Vorbis, và bật Kèm danh sách phát M3U nếu cần.",
        "Chọn thư mục đích (hoặc kho lưu trữ ZIP) để lưu các tệp nhạc được đặt tên và gắn thẻ gọn gàng.",
        "Các track có CD+G RW_RAW sẽ tự động lọc bỏ byte subchannel khi trích xuất nên tệp WAV/FLAC/MP3 hoàn toàn không bị rè nhiễu."
    ),
    ht(
        "disc_details_checksum_dialog",
        "Chi tiết đĩa & Hộp thoại Checksum MD5 / SHA-256",
        "Xem bộ mô tả khối, sơ đồ track, thông tin khởi động và tính mã băm MD5 & SHA-256.",
        "Mở Chi tiết đĩa từ lưới công cụ Trang chủ hoặc thanh công cụ Trình khám phá để xem hệ thống tệp, dấu thời gian PVD, kích thước khối và bảng track.",
        "Nhấn Checksums (MD5 / SHA-256) trên thẻ Chi tiết đĩa ở Bảng điều khiển hoặc ngay bên trong màn hình Chi tiết đĩa.",
        "Sao chép từng mã băm vào khay nhớ tạm để kiểm chứng tính toàn vẹn của ảnh ISO và UDF.",
        "Ngay sau khi tạo xong một ảnh ISO hoặc UDF mới, bạn có thể mở hộp thoại MD5 & SHA-256 tức thì từ thẻ tóm tắt trên Bảng điều khiển."
    ),
    ht(
        "discutils_partition_inspector",
        "Trình kiểm tra đĩa DiscUtils & Bảng phân vùng",
        "Phân tích MBR, GPT, phần cuối VHD fixed-disk, tiêu đề VMDK và chữ ký FAT/NTFS/ext4/ISO.",
        "Mở DiscUtils từ lưới Công cụ Trang chủ và mở bất kỳ tệp .IMG, .VHD, .VMDK, .BIN hoặc .ISO thô nào.",
        "Xem loại tệp chứa nhận diện được, hình học CHS/LBA, các mục bảng phân vùng (MBR/GPT) và hệ thống tệp tìm thấy.",
        "Xuất trực tiếp 512 byte Sector 0 boot sector để phân tích trình nạp khởi động hoặc khôi phục dữ liệu.",
        "DiscUtils tự động phát hiện footer Microsoft Connectix VHD và hiển thị thông số cylinder/head/sector ảo cùng LBA phân vùng."
    ),
    ht(
        "discutils_hex_vhd_converter",
        "Trình xem Hex Sector & Chuyển đổi Fixed VHD <-> Raw IMG",
        "Duyệt các sector thô 512 byte ở dạng hex+ASCII và chuyển đổi qua lại giữa Raw IMG và Virtual PC Fixed VHD.",
        "Trong DiscUtils, nhập số sector LBA bất kỳ (hoặc dùng mũi tên Trước/Sau) để kiểm tra bản kết xuất hex và ASCII thô.",
        "Nhấn Chuyển IMG -> Fixed VHD để gắn footer Connectix 512 byte kèm checksum hợp lệ cho Hyper-V, VirtualBox hoặc QEMU.",
        "Nhấn Chuyển VHD -> Raw IMG để tách bỏ footer VHD thành ảnh đĩa thô sạch.",
        "Kiểm tra 2 byte cuối 55 AA của Sector 0 trong trình xem hex để xác nhận đĩa hoặc đĩa mềm có chữ ký boot x86 hợp lệ hay không."
    ),
    ht(
        "audio_converter_pro_overview",
        "Tổng quan Audio Converter Pro & Nghe thử thời gian thực",
        "Kiểm tra siêu dữ liệu luồng âm thanh, nghe thử mượt mà với thanh tua và chuẩn bị tệp nhạc sạch sẽ.",
        "Mở Audio Converter Pro từ lưới Công cụ Trang chủ và nhấn Chọn tệp âm thanh để nạp MP3, WAV, FLAC, OGG, M4A, AIFF hoặc WMA.",
        "Xem ngay codec phát hiện được, số kênh, tần số mẫu, thời lượng và dung lượng tệp đầu ra ước tính.",
        "Nhấn Phát để nghe thử tệp nguồn bằng thanh tua trực tiếp trước khi xuất tệp.",
        "Tính năng nghe thử hoạt động ngay cả với RAW PCM hoặc các tệp WAV hiếm vì DiscForge giải mã sang PCM để phát ổn định trên Android."
    ),
    ht(
        "audio_pro_formats",
        "Chuyển mã sang MP3, M4A, OGG, FLAC, WAV & Raw PCM",
        "Chuyển đổi tệp âm thanh ngoại tuyến sang sáu định dạng phổ biến (không mất và có mất dữ liệu) bằng codec thuần Kotlin & phần cứng.",
        "Chọn thẻ Định dạng đầu ra trong Audio Converter Pro: WAV (16-bit/24-bit), FLAC, MP3, M4A (AAC), OGG (Vorbis) hoặc RAW PCM.",
        "Chuyển đổi kênh đầu ra Stereo hoặc Mono và theo dõi thẻ dung lượng tệp ước tính.",
        "Nhấn Chuyển đổi & Lưu để ghi tệp đã chuyển mã ra bất kỳ vị trí nào qua SAF.",
        "WAV 16-bit ở 44,100 Hz Stereo khớp nguyên bản với CD-DA Red Book; còn FLAC nén lưu trữ không mất dữ liệu chỉ bằng khoảng một nửa dung lượng."
    ),
    ht(
        "audio_pro_sample_rate_bitrate",
        "Tùy chỉnh Tần số mẫu (Mọi định dạng) & Bitrate",
        "Chỉnh chính xác tần số mẫu từ 8 kHz đến 96 kHz cho mọi định dạng, cùng bitrate kbps tùy chỉnh cho MP3, M4A & OGG.",
        "Chọn mức Tần số mẫu đích (ví dụ 22,050 Hz, 44,100 Hz, 48,000 Hz, 88,200 Hz, 96,000 Hz) hoặc nhập số Hz tùy ý cho bất kỳ định dạng nào.",
        "Khi chọn MP3, M4A hoặc OGG, điều chỉnh bộ chọn Bitrate tùy chỉnh (từ 64 kbps đến 320 kbps).",
        "Các định dạng không mất dữ liệu (WAV, FLAC, RAW PCM) giữ nguyên độ chính xác bit mà không nén bitrate suy hao.",
        "Nếu chuẩn bị nhạc để tạo CD-DA Audio, hãy chuyển sang 44,100 Hz Stereo để tránh phải lấy mẫu lại khi đóng đĩa."
    ),
    ht(
        "send_audio_pro_to_cd",
        "Gửi track trực tiếp từ Audio Pro sang Audio CD",
        "Đưa thẳng tệp âm thanh đã chuẩn bị hoặc chuyển đổi vào dự án Audio CD đang mở.",
        "Sau khi nạp hoặc chuyển đổi xong tệp âm thanh trong Audio Converter Pro, nhấn Thêm vào dự án Audio CD.",
        "DiscForge tự động chuyển không gian làm việc sang chế độ Audio CD (nếu cần) và nối track vào danh sách.",
        "Mở Lời bài hát / CD+G trên track vừa thêm để gắn lời karaoke .lrc hoặc .txt.",
        "Dùng Thêm vào Audio CD giúp giữ nguyên quyền truy cập SAF gốc mà không tạo thêm bản sao tạm trùng lặp."
    ),
    ht(
        "capacity_calculator_tool",
        "Máy tính dung lượng & So sánh chuẩn đĩa quang",
        "Tính tỷ lệ sử dụng đĩa trên CD-R, Mini CD, DVD-5/9, HD-DVD và Blu-ray trước khi xuất ảnh.",
        "Mở Tính dung lượng từ lưới Công cụ Trang chủ để đối chiếu dữ liệu dự án với giới hạn các loại đĩa quang.",
        "Chuyển qua lại giữa các mẫu CD (650/700 MB), DVD (4.7/8.5 GB), HD-DVD (15/30 GB) và BD-R (25 GB) để tìm loại đĩa nhỏ nhất vừa khít.",
        "Nhấn Áp dụng mẫu vào dự án để sao chép trực tiếp dung lượng đĩa đã chọn vào không gian làm việc hiện tại.",
        "Công cụ tự động tính cả phần chi phí hệ thống tệp ISO 9660/Joliet/UDF và thời lượng âm thanh Red Book 75 sector/giây."
    ),
    ht(
        "custom_sectors_overburn_compression",
        "Số Sector tùy chỉnh, Ngưỡng Overburn & Ước tính nén",
        "Thiết lập số sector chính xác, kiểm tra giới hạn ghi tràn (overburn) và ước tính dung lượng nén .CSO hoặc .CHD.",
        "Mở Cài đặt dung lượng (hoặc Tính dung lượng) và chọn Tùy chỉnh để nhập chính xác tổng số sector hoặc MB/GB mong muốn.",
        "Bật Đệm đủ dung lượng đĩa nếu trình giả lập hoặc công cụ ghi yêu cầu ảnh đĩa được đệm tròn đúng kích thước vật lý.",
        "Xem hoặc điều chỉnh Bộ ước tính nén trên màn hình Dung lượng/Chuyển đổi để dự đoán mức tiết kiệm dung lượng cho .CSO và .CHD.",
        "Đĩa CD-R 700 MB chuẩn chứa 360,000 sector (80 phút nhạc); đẩy lên khoảng ~369,000 sector là vùng overburn 82 phút."
    ),
    ht(
        "floppy_disk_creator",
        "Tạo đĩa mềm (FAT12 1.44 MB / 2.88 MB / 1.2 MB)",
        "Tạo tệp ảnh đĩa mềm .IMG chuẩn FAT12 kèm mã khởi động DOS tùy chọn cho máy ảo hoặc khởi động El Torito.",
        "Mở Tạo đĩa mềm từ lưới Công cụ Trang chủ và chọn 1.44 MB (3.5\" HD), 2.88 MB (3.5\" ED) hoặc 1.2 MB (5.25\" HD).",
        "Thêm tiện ích DOS, trình điều khiển hoặc công cụ nạp BIOS và đặt Nhãn đĩa 11 ký tự cùng Tên OEM 8 ký tự.",
        "Nhấn Xuất đĩa mềm .IMG để lưu ảnh độc lập, hoặc Gắn vào El Torito Boot để nhúng vào đĩa CD/DVD khởi động.",
        "Bật Stub Boot Sector tích hợp khi tạo đĩa mềm khởi động để BIOS nhận diện đúng hình học BPB và hai byte chữ ký 55 AA."
    ),
    ht(
        "themes_blur_dynamic_languages",
        "Giao diện, Làm mờ xuyên thấu, Màu động & 26+ Ngôn ngữ",
        "Cá nhân hóa giao diện DiscForge với chế độ Sáng/Tối/Hệ thống, Material 3 Dynamic Color và hơn 26 ngôn ngữ.",
        "Mở thẻ Cài đặt và chọn giao diện Hệ thống, Sáng hoặc Tối (với chữ trắng độ tương phản cao sắc nét trên nền Tối).",
        "Bật Phối màu động trên Android 12+ để đồng bộ màu nhấn theo hình nền mà vẫn giữ thanh ứng dụng mờ xuyên thấu mượt mà.",
        "Nhấn Ngôn ngữ ứng dụng và tìm trong hơn 26 ngôn ngữ hỗ trợ gồm Tiếng Việt, Tiếng Anh, Tiếng Nhật, Tiếng Ả Rập (RTL), Tiếng Pháp, Tiếng Đức, v.v.",
        "Các ngôn ngữ viết từ phải sang trái (RTL) như Tiếng Ả Rập sẽ tự động đảo chiều biểu tượng điều hướng, đường dẫn và bố cục danh sách toàn ứng dụng."
    )
)

internal val thaiHelpTopics: Map<String, LocalizedHelpTopicText> = mapOf(
    ht(
        "overview_architecture",
        "ภาพรวม DiscForge และขั้นตอนการทำงานหลัก",
        "เรียนรู้วิธีสร้าง ตรวจสอบ แปลง และยืนยันความถูกต้องของไฟล์อิมเมจแผ่นดิสก์ออปติคัลและฟลอปปีแบบออฟไลน์เต็มรูปแบบ",
        "เริ่มต้นที่แท็บ หน้าหลัก เพื่อดูพื้นที่จัดเก็บของโปรเจกต์ปัจจุบัน ตรวจสอบอิมเมจที่เปิดอยู่ หรือเปิดเครื่องมือเฉพาะทาง",
        "เลือก เทมเพลต หรือใช้แท็บ สร้าง/แก้ไข เพื่อเพิ่มไฟล์ ตั้งค่าระบบไฟล์ ISO 9660/Joliet/Rock Ridge/UDF และแนบอิมเมจสำหรับบูต",
        "แตะ สร้าง เพื่อสตรีมไฟล์ .ISO, .BIN/.CUE, .CCD/.BIN, .TOC/.BIN, .MDF/.MDS, .NRG, .CSO หรือ .CHD ลงในหน่วยความจำเครื่อง",
        "ไพพ์ไลน์เซกเตอร์ทั้งหมดทำงานแบบสตรีมผ่าน Android Storage Access Framework (SAF) โดยตรง ทำให้สร้างแผ่น DVD และ Blu-ray ขนาดหลายกิกะไบต์ได้โดยไม่กิน RAM"
    ),
    ht(
        "dashboard_navigation",
        "การใช้งานแดชบอร์ดและตารางเครื่องมือ",
        "ทำความเข้าใจการ์ดบนหน้าหลัก แถบนำทางด้านล่าง และทางลัดไปยังหน้าจอทั้งหมด 16 หน้า",
        "ใช้แถบนำทางด้านล่าง (หรือแถบด้านข้างบนแท็บเล็ต) เพื่อสลับระหว่าง หน้าหลัก, สร้าง/แก้ไข, สำรวจ, เทมเพลต และ ตั้งค่า",
        "บนหน้าหลัก แตะ เปิดพื้นที่ทำงาน ในแบนเนอร์ด้านบนเพื่อเข้าสู่การแก้ไขเลย์เอาต์แผ่นดิสก์ปัจจุบันทันที",
        "เลื่อนลงไปที่ส่วน เครื่องมือ เพื่อเปิด ตัวสร้างฟลอปปี, ตัวแปลง CD, DiscUtils, Audio Converter Pro, ตัวคำนวณความจุ หรือ รายละเอียดแผ่น",
        "บนแท็บเล็ตและจอพับแนวนอน DiscForge จะสลับเป็นแถบนำทางด้านข้างและตารางเครื่องมือหลายคอลัมน์ให้อัตโนมัติ"
    ),
    ht(
        "new_disc_project",
        "การสร้างโปรเจกต์แผ่นดิสก์ใหม่",
        "รีเซ็ตพื้นที่ทำงานให้สะอาดสำหรับโปรเจกต์ CD, DVD, HD-DVD หรือ Blu-ray แผ่นใหม่",
        "แตะ แผ่นใหม่ บนแดชบอร์ด หรือเลือกโครงสร้างสำเร็จรูปจากแท็บ เทมเพลต",
        "ยืนยันว่าต้องการเริ่มจากแผ่นเปล่าหรือสร้างโฟลเดอร์มาตรฐาน เช่น VIDEO_TS, BOOT หรือ EXTRAS_DATA/CDG_LYRICS",
        "ตรวจสอบขนาดความจุแผ่นปลายทาง (CD-R 700 MB, DVD-5, BD-R 25 GB) ก่อนนำเข้าไฟล์ขนาดใหญ่",
        "การเลือกเทมเพลตจะตั้งค่าระบบไฟล์ โหมดเซกเตอร์ และชื่อ Volume เริ่มต้นให้เหมาะกับรูปแบบแผ่นนั้นโดยอัตโนมัติ"
    ),
    ht(
        "auto_save_project_state",
        "การบันทึกโปรเจกต์อัตโนมัติและสถานะเซสชัน",
        "เก็บรักษาโครงสร้างโฟลเดอร์ การตั้งค่าระบบไฟล์ และข้อมูลแทร็กอย่างปลอดภัยแม้ปิดแล้วเปิดแอปใหม่",
        "DiscForge บันทึกโครงสร้างไฟล์ในพื้นที่ทำงาน ข้อมูล Volume การตั้งค่าบูต และรายการแทร็กไว้ในเครื่องอย่างต่อเนื่องขณะคุณแก้ไข",
        "เปิดแอปอีกครั้งได้ทุกเมื่อเพื่อทำงานต่อจากโฟลเดอร์และระบบไฟล์ล่าสุดที่ค้างไว้",
        "หากต้องการเริ่มใหม่ทั้งหมดโดยล้างรายการเดิม ให้ใช้ ล้างทั้งหมด บนแถบเครื่องมือหรือเลือกเทมเพลตใหม่",
        "เนื่องจากระบบเก็บการอ้างอิงไฟล์ SAF ผ่านสิทธิ์ URI จึงควรหลีกเลี่ยงการย้ายหรือลบไฟล์ต้นฉบับก่อนสั่งสร้างอิมเมจ"
    ),
    ht(
        "importing_files_folders",
        "การนำเข้าไฟล์และโฟลเดอร์ผ่าน Android SAF",
        "เพิ่มไฟล์เดี่ยว โครงสร้างโฟลเดอร์ทั้งหมด หรือแทร็กเสียงเข้าสู่พื้นที่ทำงานแผ่นดิสก์",
        "เปิดแท็บ สร้าง/แก้ไข และตรวจสอบให้แน่ใจว่าคุณอยู่ในโฟลเดอร์ปลายทางที่แสดงบนแถบเส้นทางด้านบน",
        "แตะ เพิ่มไฟล์ เพื่อเลือกหนึ่งหรือหลายไฟล์ผ่านตัวเลือกเอกสารของ Android หรือ เพิ่มโฟลเดอร์ เพื่อนำเข้าทั้งโฟลเดอร์ย่อย",
        "หากมีชื่อซ้ำในโฟลเดอร์ปลายทาง ให้เลือก เขียนทับ, เก็บทั้งคู่ (เปลี่ยนชื่อ), ข้าม หรือ ยกเลิก",
        "ใช้ ใช้กับทั้งหมด ในหน้าต่างแจ้งชื่อซ้ำเมื่อรวมโฟลเดอร์ขนาดใหญ่ที่มีไฟล์ชื่อซ้ำกันจำนวนมาก"
    ),
    ht(
        "drag_drop_organization",
        "การจัดระเบียบไฟล์และโฟลเดอร์ด้วยการลากและวาง",
        "ย้ายไฟล์และโฟลเดอร์ย่อยระหว่างโฟลเดอร์ หรือย้ายกลับไปยังระดับ Root ของแผ่นได้อย่างง่ายดาย",
        "ในมุมมอง เนื้อหาแผ่น ของแท็บ สร้าง/แก้ไข ให้กดค้างที่แถวไฟล์หรือโฟลเดอร์ใดก็ได้เพื่อเริ่มลาก",
        "ลากรายการไปวางเหนือการ์ดโฟลเดอร์ปลายทางจนไฮไลต์ขึ้น แล้วปล่อยเพื่อย้ายรายการเข้าไปในโฟลเดอร์นั้น",
        "หากต้องการย้ายรายการจากโฟลเดอร์ย่อยกลับไปชั้นบนสุด ให้วางลงบนแถบเป้าหมาย Root ของแผ่นดิสก์",
        "แทร็กในโหมด Audio CD ยังสามารถจัดลำดับใหม่ได้ด้วยปุ่มเลื่อนแทร็กโดยไม่ทำให้ลิงก์เนื้อเพลง CD+G เสียหาย"
    ),
    ht(
        "sorting_searching_breadcrumbs",
        "การเรียงลำดับ ค้นหา และแถบนำทางเส้นทาง",
        "ค้นหาไฟล์อย่างรวดเร็วในแผ่นขนาดใหญ่ด้วยตัวกรองทันทีและแถบเส้นทาง Breadcrumb",
        "แตะชื่อโฟลเดอร์ใดก็ได้บนแถบเส้นทางด้านบน (ROOT > EXTRAS_DATA > CDG_LYRICS) เพื่อกระโดดกลับขึ้นไปตามลำดับชั้น",
        "ใช้ช่องค้นหาในหน้า สร้าง/แก้ไข หรือ สำรวจ เพื่อกรองรายการที่แสดงตามชื่อไฟล์แบบเรียลไทม์",
        "สลับการเรียงลำดับตาม ชื่อ, ขนาด หรือ ประเภทไฟล์ เพื่อตรวจสอบโฟลเดอร์ขนาดใหญ่ก่อนเขียนแผ่น",
        "การเรียงลำดับมีผลเฉพาะการแสดงผล ตารางไดเรกทอรี ISO 9660 และ Joliet จะถูกเรียงตามมาตรฐาน ASCII/UCS-2 เสมอขณะสร้างอิมเมจ"
    ),
    ht(
        "authoring_templates_presets",
        "การใช้เทมเพลตแผ่นมาตรฐาน 17 แบบในตัว",
        "เลือกพรีเซ็ต CD, DVD, HD-DVD และ Blu-ray ที่ตั้งค่าตรงตามข้อกำหนดมาตรฐานแผ่นออปติคัล",
        "เปิดแท็บ เทมเพลต แล้วกรองดูตาม เทมเพลต CD, เทมเพลต DVD หรือ บูตและความจุสูง",
        "ตรวจสอบระบบไฟล์ โหมดเซกเตอร์ และโครงสร้างโฟลเดอร์เริ่มต้นของแต่ละเทมเพลต (เช่น VIDEO_TS, SVCD, BOOT, HVDVD_TS)",
        "แตะการ์ดเทมเพลตเพื่อเริ่มต้นพื้นที่ทำงานพร้อมโฟลเดอร์และการตั้งค่าความจุที่ถูกต้องทันที",
        "คุณสามารถเปิดสวิตช์ เก็บไฟล์ VCD รุ่นเก่า ก่อนใช้เทมเพลต Video CD 2.0 เพื่อคงไว้หรือข้ามไฟล์เสริมยุคเก่าได้"
    ),
    ht(
        "iso9660_levels",
        "ISO 9660 Level 1 (8.3 DOS) เทียบกับ Level 2 และ Level 3",
        "เลือกระดับมาตรฐาน ECMA-119 ISO 9660 ให้เหมาะกับระบบปฏิบัติการยุคเก่า เครื่องเกม หรือไฟล์ขนาดใหญ่",
        "เปิด สร้าง/แก้ไข -> ระบบไฟล์และข้อมูล แล้วเลือกพรีเซ็ต ISO 9660",
        "เลือก Level 1 (8.3 DOS) สำหรับ MS-DOS เครื่องเกมยุคเก่า และบูตโหลดเดอร์ที่บังคับชื่อพิมพ์ใหญ่ A-Z, 0-9 และขีดล่าง",
        "เลือก Level 2 สำหรับชื่อยาวสูงสุด 31 ตัวอักษร หรือ Level 3 เมื่อต้องเก็บไฟล์ขนาดใหญ่กว่า 4 GB ข้ามหลาย Extent",
        "เครื่องเล่นฮาร์ดแวร์ยุคเก่าจำนวนมาก (VCD, แทร็กข้อมูล PlayStation/Saturn, ไดรเวอร์ DOS CD-ROM) บังคับใช้ชื่อแบบ Level 1"
    ),
    ht(
        "joliet_unicode",
        "ส่วนขยาย Joliet Unicode (UCS-2BE 64 ตัวอักษร)",
        "คงตัวพิมพ์ใหญ่/เล็ก วรรณยุกต์ภาษาไทย อารบิก CJK และชื่อไฟล์ยาวสูงสุด 64 ตัวอักษร UTF-16 บน Windows และ macOS",
        "เลือก ISO 9660 + Joliet หรือเปิดสวิตช์ Joliet ในหน้า สร้าง/แก้ไข -> ระบบไฟล์และข้อมูล",
        "DiscForge จะเขียน Supplementary Volume Descriptor (SVD) ด้วยรหัส UCS-2 Big Endian ควบคู่กับ ISO 9660 มาตรฐาน",
        "ระบบเก่าจะยังคงเห็นชื่อสำรองแบบ 8.3 ที่ปลอดภัย ขณะที่ OS สมัยใหม่จะอ่านโครงสร้าง Unicode Joliet โดยอัตโนมัติ",
        "Joliet รองรับสูงสุด 64 ตัวอักษร Unicode ต่อหนึ่งโฟลเดอร์หรือชื่อไฟล์ พร้อมคงช่องว่างและเครื่องหมายวรรคตอนครบถ้วน"
    ),
    ht(
        "rock_ridge_posix",
        "ส่วนขยาย Rock Ridge POSIX (SUSP/NM/PX/TF)",
        "ฝังสิทธิ์ไฟล์ POSIX ชื่อไฟล์ยาวแบบแยกพิมพ์ใหญ่-เล็ก และเวลาไฟล์ความละเอียดสูงสำหรับ Linux และ BSD",
        "ใน สร้าง/แก้ไข -> ระบบไฟล์และข้อมูล ให้เปิด Rock Ridge เมื่อสร้าง Linux Live CD ตัวติดตั้ง Unix หรือ macOS/BSD",
        "DiscForge จะเขียนส่วนต่อ SUSP, NM (ชื่อยาว), PX (โหมด POSIX/UID/GID) และข้อมูลเวลา TF",
        "ใช้ ISO 9660 + Joliet + Rock Ridge ร่วมกันเพื่อให้อ่านได้สมบูรณ์ทั้งบน Windows และระบบตระกูล POSIX",
        "Rock Ridge รักษาตัวพิมพ์ใหญ่/เล็กแบบ Unix และชื่อยาวโดยไม่ตัดนามสกุลเช่น .tar.gz หรือไฟล์ซ่อน"
    ),
    ht(
        "udf_revisions",
        "ระบบไฟล์ Universal Disk Format (UDF 1.02 ถึง 2.60)",
        "ตั้งค่ามาตรฐาน ECMA-167 / OSTA UDF สำหรับ DVD-Video, ไฟล์ขนาดใหญ่, HD-DVD และ Blu-ray",
        "เลือก เฉพาะ UDF หรือพรีเซ็ตสะพานเชื่อม ISO+UDF ในหน้าระบบไฟล์และข้อมูล",
        "เลือก UDF 1.02 สำหรับ DVD-Video (VIDEO_TS), UDF 2.01 สำหรับแผ่นข้อมูล DVD ทั่วไป หรือ UDF 2.50/2.60 สำหรับ Blu-ray และ HD-DVD",
        "DiscForge เขียน Anchor Volume Descriptor Pointer, ตาราง Metadata Partition และ File Entry พร้อม CRC-ITU-T ที่ถูกต้อง",
        "UDF 2.50+ ใช้ Extended File Entry (Tag 266) และ Metadata Partition ซึ่งเป็นสิ่งที่เครื่องเล่น Blu-ray และ Windows 10/11 ต้องการ"
    ),
    ht(
        "bridge_hybrid_presets",
        "การเลือกพรีเซ็ตระบบไฟล์แบบ Bridge และ Hybrid",
        "แชร์พื้นที่จัดเก็บข้อมูลไฟล์เดียวกันร่วมกันระหว่าง ISO 9660, Joliet และ UDF โดยไม่ทำให้อิมเมจโตเป็นสองเท่า",
        "เลือก ISO 9660 + UDF Bridge หรือ ISO 9660 + Joliet + UDF เมื่อแผ่นต้องใช้งานได้ทั้งบนเครื่องเล่น DVD และคอมพิวเตอร์",
        "DiscForge ชี้ตำแหน่ง LBA จริงของแต่ละไฟล์เข้าสู่ทั้งไดเรกทอรี ISO/Joliet และ UDF File Entry พร้อมกัน",
        "ตรวจสอบแถบการใช้ความจุเพื่อดูพื้นที่ส่วน Metadata ที่เพิ่มขึ้นเพียงเล็กน้อย",
        "UDF Bridge (UDF 1.02 + ISO 9660) เป็นมาตรฐานหลักที่เครื่องเล่น DVD-Video และเครื่องเกมคอนโซลต้องการ"
    ),
    ht(
        "filename_compliance_scanner",
        "ตัวสแกนความถูกต้องของชื่อไฟล์และการแปลงอัตโนมัติ",
        "ตรวจจับอักขระต้องห้าม โฟลเดอร์ซ้อนลึกเกินกำหนด หรือชื่อซ้ำกันก่อนเริ่มสร้างไฟล์อิมเมจ",
        "เปิด สร้าง/แก้ไข -> ระบบไฟล์และข้อมูล หรือตรวจสอบคำเตือนที่แสดงด้านบนรายการไฟล์ในพื้นที่ทำงาน",
        "ตรวจสอบชื่อไฟล์ที่ขัดกับกฎ ISO 9660 Level 1/2 (เช่น มีช่องว่าง สัญลักษณ์พิเศษ หรือยาวเกิน 8.3)",
        "แม้จะคงชื่อเดิมไว้สำหรับ Joliet/UDF แต่ DiscForge จะสร้างชื่อสำรอง ISO 8.3 ที่ไม่ชนกันให้อัตโนมัติตอนเขียนแผ่น",
        "การจำกัดความลึกโฟลเดอร์ไม่เกิน 8 ชั้นช่วยให้ผ่านมาตรฐาน ECMA-119 อย่างเคร่งครัดเมื่อปิด Joliet และ Rock Ridge"
    ),
    ht(
        "multi_extent_large_files",
        "ไฟล์ขนาดใหญ่แบบ Multi-Extent (>4 GB ISO Level 3 & UDF)",
        "สร้างแผ่น Blu-ray, HD-DVD และแผ่นสำรองข้อมูลที่มีไฟล์เดี่ยวขนาดใหญ่กว่า 4 GiB",
        "เลือกพรีเซ็ตความจุ DVD-9, HD-DVD หรือ Blu-ray เพื่อรองรับไฟล์ที่เกิน 4 GiB",
        "เลือก UDF 2.01/2.50 หรือ ISO 9660 Level 3 ในหน้าระบบไฟล์และข้อมูล",
        "DiscForge จะแบ่งไฟล์ที่ใหญ่กว่า 4 GiB ออกเป็นเรกคอร์ดไดเรกทอรีต่อเนื่องที่จัดแนว 4 GiB พร้อมแฟล็กต่อเนื่องโดยอัตโนมัติ",
        "ISO Level 1 และ Level 2 จำกัดขนาดไฟล์ไว้ที่ 4 GiB ลบ 1 ไบต์ ควรใช้ Level 3 หรือ UDF เสมอสำหรับไฟล์ MKV, WIM หรือไฟล์บีบอัดขนาดใหญ่"
    ),
    ht(
        "volume_metadata_ids",
        "ชื่อ Volume Label, System ID และข้อมูลผู้เผยแพร่",
        "ปรับแต่งตัวระบุใน Primary Volume Descriptor ที่จะแสดงเมื่อต่อแผ่นเข้ากับคอมพิวเตอร์",
        "เปิด สร้าง/แก้ไข -> ระบบไฟล์และข้อมูล แล้วเลื่อนหาช่อง ข้อมูลเมตาของ Volume",
        "กรอก ชื่อ Volume สั้นกระชับ (ปรับอัตโนมัติสำหรับ ISO 9660 และคงรูปเดิมใน Joliet/UDF) พร้อม System ID และ Publisher ID ตามต้องการ",
        "ตรวจสอบการตั้งค่า ความจุและชื่อป้าย หากต้องการให้ชื่อ Volume ตรงกับหน้าจอความจุ",
        "ควรใช้อักษรภาษาอังกฤษพิมพ์ใหญ่ ตัวเลข และขีดล่าง สำหรับชื่อ Volume หากใช้งานกับ DOS เครื่องเกมเก่า หรือสคริปต์บูต BIOS"
    ),
    ht(
        "el_torito_basics",
        "พื้นฐานแผ่นบูตมาตรฐาน El Torito",
        "เปลี่ยนแผ่น ISO หรือ ISO+UDF ให้กลายเป็นแผ่นบูต BIOS หรือ UEFI ด้วยตัวระบุ El Torito",
        "สลับไปที่แท็บ บูตและเอาต์พุต ในหน้า สร้าง/แก้ไข แล้วเปิด อิมเมจบูต El Torito",
        "เลือกไฟล์ไบนารีสำหรับบูตหลัก (เช่น isolinux.bin, grub2 eltorito.img, efiboot.img หรืออิมเมจฟลอปปี DOS 1.44 MB)",
        "DiscForge จะแทรก Boot Record Volume Descriptor ที่เซกเตอร์ 17 และสร้าง Boot Catalog ให้อัตโนมัติ",
        "El Torito ใช้งานได้ทั้งบน .ISO, .IMG มาตรฐาน และ BIN/CUE หรือ CHD โหมด 1"
    ),
    ht(
        "bios_vs_uefi_boot",
        "แพลตฟอร์มบูต Legacy x86 BIOS เทียบกับ UEFI / EFI",
        "เลือก Platform ID ของ El Torito (0x00 x86 BIOS หรือ 0xEF EFI) ให้ตรงกับเครื่องจริงหรือ VM เป้าหมาย",
        "ใน สร้าง/แก้ไข -> บูตและเอาต์พุต เลือก 80x86 / Legacy BIOS สำหรับ PC ยุคเก่า, QEMU BIOS, DOS หรือ ISOLINUX",
        "เลือก UEFI / EFI เมื่อบูตเฟิร์มแวร์ UEFI รุ่นใหม่ หรือ VMware/QEMU OVMF โดยใช้อิมเมจ FAT EFI System Partition (efiboot.img)",
        "ตรวจสอบไฟล์ ISO ที่สร้างได้ในแท็บ สำรวจ เพื่อยืนยันรหัสแพลตฟอร์มและสถานะ Bootable",
        "เฟิร์มแวร์ UEFI บังคับใช้โหมด No-Emulation ที่ชี้ไปยังอิมเมจ ESP FAT12/FAT16/FAT32 ที่มีไฟล์ /EFI/BOOT/BOOTX64.EFI"
    ),
    ht(
        "no_emulation_boot",
        "อิมเมจบูตแบบ No-Emulation (ISOLINUX / GRUB / Windows)",
        "ตั้งค่าบูตโหลดเดอร์สมัยใหม่ที่อ่านข้อมูลจากแผ่นโดยตรงผ่านส่วนขยาย BIOS INT 13h",
        "เปิด El Torito ใน สร้าง/แก้ไข -> บูตและเอาต์พุต แล้วตั้งค่าชนิดการจำลองเป็น No Emulation",
        "เลือกไฟล์ไบนารีบูตโหลดเดอร์ของคุณ (เช่น isolinux.bin, cdboot.bin หรือ etfsboot.com)",
        "ปรับ จำนวนเซกเตอร์ที่โหลด (โดยทั่วไป 4 เซกเตอร์ = 2048 ไบต์สำหรับ ISOLINUX หรือ 8 สำหรับ etfsboot.com ของ Windows)",
        "หากอิมเมจ ISOLINUX แสดงข้อผิดพลาด checksum ใน QEMU หรือ VirtualBox ให้เปิด แพตช์ตาราง Boot Info Table"
    ),
    ht(
        "floppy_hdd_boot_emulation",
        "โหมดจำลองการบูตแบบฟลอปปีและฮาร์ดดิสก์",
        "จำลองแผ่นฟลอปปี 1.2 MB, 1.44 MB, 2.88 MB (ไดรฟ์ A:) หรืออิมเมจฮาร์ดดิสก์จากแผ่น CD บูต",
        "สร้างไฟล์อิมเมจฟลอปปี FAT12 ใน ตัวสร้างฟลอปปี (หรือนำเข้าไฟล์ .IMA/.IMG ที่มีอยู่)",
        "เลือก แนบเข้า El Torito Boot จากหน้าตัวสร้างฟลอปปีโดยตรง หรือเลือกการจำลอง 1.44 MB / 2.88 MB / 1.2 MB ใน บูตและเอาต์พุต",
        "เมื่อบูตบน Legacy BIOS หรือ PCem/DOSBox/QEMU แผ่นจะถูกเมานต์เป็นฟลอปปีไดรฟ์ A: ทันที",
        "โหมดจำลองฟลอปปีจะตั้ง จำนวนเซกเตอร์ที่โหลด เป็น 1 (บูตเซกเตอร์ 512 ไบต์) ตามข้อกำหนด El Torito 1.0 โดยอัตโนมัติ"
    ),
    ht(
        "load_segment_sectors",
        "Load Segment (0x07C0) และจำนวนเซกเตอร์บูต",
        "ปรับแต่งเซกเมนต์หน่วยความจำ real-mode และจำนวนบล็อก 512 ไบต์สำหรับบูตโหลดเดอร์เฉพาะทาง",
        "คงค่า Load Segment ไว้ที่ 0x07C0 (แอดเดรสมาตรฐาน 0000:7C00) เว้นแต่เอกสารของบูตโหลดเดอร์จะระบุเป็นอย่างอื่น",
        "ตั้ง จำนวนเซกเตอร์ที่โหลด ตามจำนวนบล็อก 512 ไบต์ที่ BIOS ต้องโหลดเข้า RAM ก่อนกระโดดไปทำงาน (เช่น 4 สำหรับ ISOLINUX 2048 ไบต์)",
        "คงจำนวนเซกเตอร์ไว้ที่ 1 เมื่อใช้โหมดจำลองฟลอปปีหรือฮาร์ดดิสก์",
        "เลขฐานสิบหก 07C0 เป็นมาตรฐานของโค้ดบูต x86 BIOS เกือบทั้งหมด โดยเคอร์เนลเฉพาะทางบางตัวอาจระบุ 0x0000 แทน 0x07C0"
    ),
    ht(
        "boot_info_table",
        "Boot Info Table (ความเข้ากันได้กับ ISOLINUX / mkisofs)",
        "แพตช์ตารางข้อมูลบูตขนาด 56 ไบต์ที่ตำแหน่ง offset 8 ภายในไฟล์ไบนารีบูตโหลดเดอร์โดยอัตโนมัติ",
        "เปิด แพตช์ Boot Info Table ใน สร้าง/แก้ไข -> บูตและเอาต์พุต เมื่อใช้อิมเมจบูตตระกูล ISOLINUX หรือ SYSLINUX",
        "ระหว่างสร้างอิมเมจ DiscForge จะฝัง PVD LBA (16), LBA เริ่มต้นของไฟล์บูต, ขนาดไบต์จริง และ checksum แบบบวก 32 บิต",
        "ปิดตัวเลือกนี้สำหรับ etfsboot.com ของ Windows, อิมเมจ EFI หรือโหมดจำลองฟลอปปี",
        "หากไม่แพตช์ Boot Info Table ตัว ISOLINUX จะขึ้นข้อความ 'ISOLINUX: Image checksum error, sorry...' ขณะบูต"
    ),
    ht(
        "dual_bios_uefi_boot",
        "แผ่นบูตคู่แบบ Dual BIOS + UEFI Hybrid",
        "รวมทั้งรายการบูต Legacy x86 BIOS และ UEFI Section Header เสริมไว้ใน El Torito Catalog เดียว",
        "ตั้งค่าอิมเมจบูต x86 BIOS หลัก (เช่น isolinux.bin หรือฟลอปปี DOS) ใน สร้าง/แก้ไข -> บูตและเอาต์พุต",
        "แนบ อิมเมจบูต EFI เสริม (เช่น efiboot.img) ในส่วน Hybrid UEFI ด้านล่าง",
        "DiscForge จะต่อท้าย El Torito Section Header (0x91) พร้อม Platform ID 0xEF เพื่อให้ทั้งเครื่อง BIOS เก่าและ UEFI ใหม่บูตได้จาก ISO เดียว",
        "ตรวจสอบอิมเมจที่สร้างเสร็จใน รายละเอียดแผ่น เพื่อยืนยันว่าพบรายการบูตทั้ง BIOS และ UEFI ครบถ้วน"
    ),
    ht(
        "inspecting_boot_catalog",
        "การตรวจสอบและยืนยัน El Torito Boot Catalog",
        "ตรวจทานแคตตาล็อกบูต, ค่า LBA ของไฟล์บูต, Platform ID และสถานะ Boot Info Table ของแผ่นที่สร้าง",
        "เปิดไฟล์ .ISO ที่สร้างเสร็จในแท็บ สำรวจ หรือแตะ รายละเอียดแผ่น หลังสร้างเสร็จ",
        "ตรวจสอบส่วน El Torito Boot Inspection เพื่อดูสถานะ Bootable, แพลตฟอร์ม (BIOS หรือ UEFI), โหมดจำลอง และ Boot Image LBA",
        "ยืนยันว่าขนาดไบต์ของอิมเมจบูตและการตรวจสอบ checksum ผ่านทั้งหมดโดยไม่มีคำเตือน",
        "คุณยังสามารถเปิด การตรวจสอบหลังเขียน ใน ตั้งค่า เพื่อตรวจเช็ก Volume Descriptors และ Boot Catalog ทันทีหลังสร้างทุกครั้ง"
    ),
    ht(
        "red_book_audio_cd",
        "Audio CD มาตรฐาน Red Book (PCM 16-bit 44.1 kHz Stereo)",
        "เข้าใจวิธีที่ DiscForge เข้ารหัสเฟรมเสียง 2352 ไบต์ที่ 75 เฟรมต่อวินาทีสำหรับเครื่องเล่นจริงและอีมูเลเตอร์",
        "เลือกเทมเพลต Audio CD (CD-DA) ขั้นสูง หรือตั้งโหมดเซกเตอร์เป็น CD-DA Audio (2352 B)",
        "เพิ่มไฟล์เพลงของคุณลงใน ROOT โดยตรง (หรือใน AUDIO_TRACKS สำหรับ Mixed-Mode CD)",
        "DiscForge จะถอดรหัส รีแซมเปิลเป็น PCM สเตอริโอ 44,100 Hz 16-bit little-endian และจัดแนวทุกแทร็กให้ลงตัวกับเฟรม CD 2352 ไบต์",
        "เสียง Red Book ทุก 1 วินาทีใช้ 75 เซกเตอร์พอดิบพอดี (176,400 ไบต์/วินาที) จุได้ราว 74–80 นาทีบนแผ่น CD-R มาตรฐาน"
    ),
    ht(
        "supported_audio_formats",
        "รูปแบบไฟล์เสียงที่รองรับและการแปลงอัตโนมัติ",
        "นำเข้าเพลง WAV, MP3, FLAC, OGG, M4A/AAC, AIFF หรือ WMA ได้ทันทีโดยไม่ต้องแปลงไฟล์ล่วงหน้า",
        "ในแท็บ สร้าง/แก้ไข ขณะเปิดโหมด Audio CD ให้แตะ เพิ่มแทร็กเสียง เพื่อเลือกไฟล์เสียงรูปแบบใดก็ได้ที่รองรับ",
        "DiscForge จะถอดรหัส MP3, FLAC, OGG, M4A, AIFF, WMA และ WAV ที่ไม่ใช่ 44.1 kHz ผ่าน Android MediaExtractor/MediaCodec อัตโนมัติขณะสร้างแผ่น",
        "กดฟังตัวอย่างแต่ละแทร็กได้ทันที หรือนำไปแปลงล่วงหน้าพร้อมปรับค่าละเอียดใน Audio Converter Pro",
        "ไฟล์เสริมที่ไม่ใช่เสียง (.lrc, .txt, .cdg) ภายในโฟลเดอร์ EXTRAS_DATA/CDG_LYRICS/ จะถูกคัดออกจากการเป็นแทร็กเพลงโดยอัตโนมัติ"
    ),
    ht(
        "track_reordering_pregap_flags",
        "การจัดลำดับแทร็ก, ช่วงเงียบ Index 00 และแฟล็ก Subcode",
        "ควบคุมลำดับเพลง ช่วงเงียบ Pregap 2 วินาที แฟล็ก Pre-Emphasis (PRE), Copy Permitted (DCP) และ 4CH",
        "ใช้ปุ่มเลื่อนลำดับแทร็กในโหมด Audio CD เพื่อจัดเรียง Track 01..99 ตามต้องการ",
        "แตะ เมตาดาตาแทร็ก / CD+G บนแถวเพลงเพื่อกำหนดจำนวนเฟรมหยุด Index 00 (150 เฟรม = 2.00 วินาที)",
        "เปิดหรือปิดแฟล็ก CUE subcode (PRE, DCP, 4CH) ที่เขียนลงทั้งในไฟล์ .CUE/.TOC และบิตควบคุม Q-channel subcode",
        "ไม่จำเป็นต้องแก้ไข pregap ของ Track 01 หากไม่จำเป็น เนื่องจากมาตรฐาน CUE/CHD จัดการช่วงนำร่อง 2 วินาทีของ Track 01 ให้โดยอัตโนมัติ"
    ),
    ht(
        "cd_text_metadata",
        "การแก้ไขเมตาดาตา CD-TEXT (อัลบั้ม, ศิลปิน, ISRC)",
        "ฝังชื่ออัลบั้ม ชื่อศิลปิน ผู้แต่งเพลง และรหัส ISRC ลงในไฟล์ CUE sheet และ CDRDAO TOC",
        "แตะ อัลบั้มและ Subcodes บนแถบเครื่องมือ Audio CD เพื่อตั้งชื่ออัลบั้ม ศิลปินอัลบั้ม ผู้แต่งเพลง และรหัส UPC/EAN ของแผ่น",
        "เปิดเมตาดาตาของแต่ละแทร็กเพื่อกำหนดชื่อเพลง ศิลปิน และรหัส ISRC 12 หลักรายเพลง",
        "DiscForge จะสร้างคำสั่ง TITLE, PERFORMER, CATALOG และ ISRC ตามมาตรฐานในไฟล์ .CUE และ .TOC",
        "ข้อมูล CD-TEXT จะแสดงขึ้นอัตโนมัติบนเครื่องเสียงรถยนต์ เครื่องเล่น CD ที่รองรับ และโปรแกรมอย่าง foobar2000 หรือ VLC"
    ),
    ht(
        "cdg_lyrics_editor_import",
        "ตัวแก้ไขเนื้อเพลงกราฟิก CD+G (นำเข้า .lrc และ .txt)",
        "สร้างกราฟิกคาราโอเกะจากไฟล์เนื้อเพลงระบุเวลา .lrc หรือไฟล์ข้อความ .txt ภายในแต่ละแทร็กเสียงโดยตรง",
        "แตะไอคอน เนื้อเพลง / CD+G บนแทร็กเสียงใดก็ได้ในหน้า สร้าง/แก้ไข เพื่อเปิดสตูดิโอเนื้อเพลงกราฟิก CD+G",
        "วางเนื้อเพลงหรือแตะ นำเข้า .LRC / .TXT เพื่อโหลดไฟล์เนื้อเพลงที่มีอยู่จากเครื่อง",
        "สำหรับไฟล์ .txt ที่ไม่มีเวลา DiscForge จะเฉลี่ยจังหวะบรรทัดตามความยาวเพลงให้อัตโนมัติ หรือคุณสามารถปรับเวลา [mm:ss.xx] เองได้",
        "การเปิดใช้งาน CD+G Lyrics บนแทร็กจะเปิดทั้งกราฟิกซับแชนเนล R-W Red Book และสร้างไฟล์ .cdg/.lrc/.txt ที่ซิงค์กันใน EXTRAS_DATA/CDG_LYRICS/"
    ),
    ht(
        "cdg_palettes_preview",
        "การปรับจานสี CD+G, ขอบจอ และดูตัวอย่างแบบสด",
        "แสดงตัวอย่างเฟรมคาราโอเกะขนาด 300x216 แบบเรียลไทม์และเปลี่ยนโทนสีได้ก่อนสร้างแผ่น",
        "ภายในหน้าต่างสตูดิโอ CD+G เลือกชุดสีที่ต้องการ (Classic Blue, Midnight Neon, Amber Retro, Emerald หรือ Crimson)",
        "ใช้แถบเลื่อนเวลาหรือ เล่นตัวอย่าง เพื่อตรวจสอบกราฟิกไทล์ขนาด 12x6 พิกเซลในจุดใดก็ได้ของเพลง",
        "ส่งออกเป็นไฟล์ .CDG หรือ .LRC แยกต่างหากได้ทุกเมื่อผ่านปุ่มส่งออกในหน้าต่าง",
        "DiscForge ส่งคำสั่ง Load Color Table และ Border Preset ซ้ำหลังช่วงเริ่มต้นและทุก ~3 วินาที เพื่อให้อีมูเลเตอร์ไม่พลาดการอัปเดตสี"
    ),
    ht(
        "rw_raw_subchannels",
        "ซับแชนเนล RW_RAW แบบฝังใน (BIN & CHD 2448 ไบต์)",
        "เข้าใจการแทรกซับโค้ด Red Book P-W ขนาด 96 ไบต์ลงในแผ่น CD+G รูปแบบ BIN/CUE, TOC/BIN และ CHD",
        "เมื่อมีแทร็กอย่างน้อยหนึ่งเพลงเปิดใช้เนื้อเพลง CD+G ให้เลือกรูปแบบเอาต์พุตเป็น BIN/CUE, TOC/BIN หรือ MAME CHD",
        "DiscForge เข้ารหัสซับแชนเนล P-W 96 ไบต์ต่อเซกเตอร์ด้วยพาริตี Reed-Solomon GF(64) IEC 60908 การอินเทอร์ลีฟ 8 แพ็ก และไทม์โค้ด CRC-16 ช่อง Q",
        "ไฟล์ .CUE จะระบุแทร็ก CD+G เป็น TRACK xx CDG (2448 ไบต์/เซกเตอร์) ขณะที่เพลงทั่วไปยังคงเป็น TRACK xx AUDIO (2352 ไบต์/เซกเตอร์)",
        "เปิดไฟล์ .CUE หรือ .CHD ที่สร้างได้ใน Sega Saturn, CD-i, RetroArch (Beetle Saturn / Mednafen) หรือ VLC เพื่อชมเนื้อเพลงบนหน้าจอ"
    ),
    ht(
        "enhanced_cd_extra_session2",
        "Enhanced CD-Extra Session 2 และ EXTRAS_DATA/CDG_LYRICS",
        "ใส่ไฟล์เนื้อเพลงสำหรับคอมพิวเตอร์และไฟล์โบนัสไว้ใน Session 2 ควบคู่กับแทร็กเพลง Red Book",
        "ใช้เทมเพลต Audio CD (CD-DA) ขั้นสูง หรือเปิด Enhanced CD-Extra (Session 2) ใน อัลบั้มและ Subcodes",
        "วางไฟล์เสริมสำหรับคอมพิวเตอร์ใน EXTRAS_DATA/ โดยไฟล์ .cdg, .lrc และ .txt ที่สร้างขึ้นจะซิงค์เข้าสู่ EXTRAS_DATA/CDG_LYRICS/ ให้อัตโนมัติ",
        "ระหว่างสร้างแผ่น DiscForge จะเติม post-gap 150 เซกเตอร์และเขียนแทร็ก Session 2 ISO 9660 + Joliet Mode 1 อย่างสมบูรณ์โดยไม่ซ้ำซ้อน",
        "เมื่อเปิด Enhanced CD BIN/CUE ในหน้า สำรวจ คุณสามารถทั้งเล่น/ริปเพลง Session 1 และเปิดดู/แตกไฟล์ CDG_LYRICS ใน Session 2 ได้พร้อมกัน"
    ),
    ht(
        "mixed_mode_audio_data",
        "เลย์เอาต์ Mixed-Mode Audio / Data CD (Track 01 + เสียง)",
        "รวมระบบไฟล์ข้อมูล PC/Mac ไว้ใน Track 01 เข้ากับแทร็กเพลง Red Book ใน Track 02..N",
        "เลือกเทมเพลต โปรเจกต์ Audio / Data CD บนแท็บ เทมเพลต",
        "วางไฟล์เกม PC คู่มือ หรือตัวติดตั้งไว้ใน DATA/ (เขียนเป็น Track 01 Mode 1/2352) และไฟล์เพลงไว้ใน AUDIO_TRACKS/ (Track 02..N)",
        "สร้างเป็น BIN/CUE, TOC/BIN หรือ CHD เพื่อให้อีมูเลเตอร์และคอมพิวเตอร์ยุคเก่ามองเห็นทั้งข้อมูลเกมและเพลงประกอบ CD",
        "Mixed-Mode CD ต่างจาก Enhanced CD-Extra ตรงที่ Mixed-Mode วางข้อมูลไว้ที่ Track 01 ก่อน ส่วน CD-Extra วางเพลงก่อนแล้วตามด้วยข้อมูลใน Session 2"
    ),
    ht(
        "vcd_2_0_authoring",
        "โครงสร้าง Video CD (VCD 2.0) และชุดไฟล์เริ่มต้น",
        "สร้างแผ่น BIN/CUE White Book Video CD 2.0 พร้อมโฟลเดอร์มาตรฐาน VCD/, MPEGAV/, EXT/ และ CDI/",
        "เลือก Video CD (VCD 2.0) ในแท็บ เทมเพลต เพื่อโหลดโครงสร้างโฟลเดอร์เริ่มต้นที่มาพร้อมแอป",
        "นำเข้าสตรีมวิดีโอ MPEG-1 (.mpg, .mpeg, .dat) ลงใน MPEGAV/ หรือ SEGMENT/",
        "DiscForge จะสร้างตารางควบคุม INFO.VCD และ ENTRIES.VCD แล้วส่งออกเซกเตอร์ BIN+CUE Mode 2/XA 2352 ไบต์",
        "เพื่อให้เครื่องเล่น VCD แท้เล่นได้ราบรื่น ควรเข้ารหัส MPEG-1 ที่ความละเอียด 352x240 (NTSC) หรือ 352x288 (PAL) เสียง MP2 สเตอริโอ 44.1 kHz"
    ),
    ht(
        "svcd_authoring",
        "การสร้าง Super Video CD (SVCD / MPEG2) Mode 2 XA",
        "เตรียมโครงสร้าง Super Video CD พร้อมโฟลเดอร์ SVCD/, MPEG2/, EXT/ และ SEGMENT/ ในรูปแบบ Mode 2 Form 2",
        "ใช้เทมเพลต Super Video CD / Super Audio CD จากแท็บ เทมเพลต",
        "นำเข้าไฟล์โปรแกรมสตรีม MPEG-2 (.mpg, .mpeg, .m2v, .dat) ลงใน MPEG2/ และเมนูภาพนิ่งใน SEGMENT/",
        "ส่งออกเป็น BIN/CUE หรือ CDRDAO TOC/BIN ด้วย Mode 2 Form 2 (ข้อมูล 2324 ไบต์ในเฟรมดิบ 2352 ไบต์)",
        "เปิดใช้ ISO 9660 Level 1 เสมอในการสร้าง SVCD และ VCD เพื่อให้เครื่องเล่น DVD/VCD หาไฟล์ควบคุมได้อย่างรวดเร็ว"
    ),
    ht(
        "dvd_video_bridge",
        "DVD-Video (VIDEO_TS / AUDIO_TS) และ UDF 1.02 Bridge",
        "รวมชุดไฟล์ IFO, BUP และ VOB ของ DVD-Video เป็นไฟล์ ISO มาตรฐาน UDF 1.02 + ISO 9660 Bridge",
        "เลือกเทมเพลต DVD-Video ในหน้า เทมเพลต เพื่อสร้างโฟลเดอร์ VIDEO_TS/ และ AUDIO_TS/",
        "นำเข้าไฟล์ VIDEO_TS.IFO, VIDEO_TS.BUP, VTS_01_0.IFO และ VTS_01_x.VOB ลงใน VIDEO_TS/",
        "คงค่า UDF Bridge (UDF 1.02 + ISO 9660) และตั้งความจุเป็น DVD-5 (4.7 GB) หรือ DVD-9 (8.5 GB) ก่อนสั่งสร้าง .ISO",
        "เครื่องเล่น DVD-Video บังคับให้ชื่อไฟล์ใน VIDEO_TS/ เป็นตัวพิมพ์ใหญ่และใช้ UDF Revision 0x0102 เพื่อความเข้ากันได้สูงสุด"
    ),
    ht(
        "bluray_udf_250",
        "Blu-ray BD-R (UDF 2.50 Extended File Entries)",
        "สร้างแผ่นข้อมูล BD-R 25 GB+ หรือแผ่นสำรอง BDMV ด้วยพาร์ติชันเมตาดาตา UDF 2.50",
        "เลือก แผ่นข้อมูล Blu-ray จากแท็บ เทมเพลต (ตั้งค่าไว้เป็น 25 GB BD-R และ UDF 2.50)",
        "เพิ่มไฟล์บีบอัด ข้อมูลสำรอง หรือโฟลเดอร์ BDMV/CERTIFICATE ลงใน ROOT โดยตรง",
        "หากต้องการความจุมากกว่า 25 GB ให้ปรับจำนวนเซกเตอร์ในหน้าจอ ความจุ ก่อนสร้างไฟล์ .ISO",
        "DiscForge เขียน ECMA-167 Extended File Entries (Tag 266) และ Metadata Partition Mirror จริงสำหรับ UDF 2.50/2.60"
    ),
    ht(
        "hddvd_authoring",
        "การสร้างแผ่น HD-DVD (HVDVD_TS & ADV_OBJ)",
        "สร้างไฟล์อิมเมจ HD-DVD UDF 2.50 แบบชั้นเดียว 15 GB หรือสองชั้น 30 GB อย่างสมบูรณ์",
        "เลือก แผ่นข้อมูล / วิดีโอ HD-DVD ใน เทมเพลต เพื่อสร้างโฟลเดอร์ HVDVD_TS/ และ ADV_OBJ/",
        "วางไฟล์ .EVO, .IFO และ .BUP ไว้ใน HVDVD_TS/ และไฟล์ XML/manifest โต้ตอบใน ADV_OBJ/",
        "เลือก HD-DVD 15 GB หรือ HD-DVD 30 GB ในหน้า ความจุ ก่อนเขียนไฟล์ .ISO",
        "HD-DVD ใช้ UDF 2.50 เช่นเดียวกับ Blu-ray โดย DiscForge จะตั้ง UDF Revision 0x0250 ให้ทันทีเมื่อใช้เทมเพลตนี้"
    ),
    ht(
        "sector_modes_explained",
        "อธิบาย Mode 1 (2048 B) vs Mode 2 Form 1 & Form 2 (2324 B)",
        "เข้าใจโครงสร้างเซกเตอร์จริง เฮดเดอร์ซิงค์ การแก้ไขข้อผิดพลาด EDC/ECC และขนาดข้อมูลสุทธิ",
        "ใช้ Mode 1 (2048 B) สำหรับแผ่น CD ข้อมูล, DVD และ Blu-ray .ISO มาตรฐานที่มีระบบป้องกัน EDC/ECC ครบถ้วน",
        "ใช้ Mode 2 Form 1 (2048 B ในเฟรมดิบ 2352 B) สำหรับแทร็กข้อมูล CD-ROM XA",
        "ใช้ Mode 2 Form 2 (2324 B ในเฟรมดิบ 2352 B) สำหรับสตรีมวิดีโอ VCD/SVCD ที่เน้นแบนด์วิดท์สูงแทนไบต์ ECC",
        "เมื่อส่งออกเป็นไฟล์ดิบ 2352 ไบต์ (BIN/CUE, CCD, MDF, CHD) ระบบจะคำนวณ sync 12 ไบต์, ที่อยู่ MSF และพาริตี Reed-Solomon P/Q ECC จริง"
    ),
    ht(
        "cue_sheet_editing",
        "การแก้ไขไฟล์ CUE Sheet โดยตรงและเลย์เอาต์แทร็กแบบกำหนดเอง",
        "ตรวจสอบและแก้ไขคำสั่ง .CUE ที่สร้างขึ้นด้วยตัวเองก่อนเขียนอิมเมจ BIN/CUE",
        "ตั้งค่า รูปแบบเอาต์พุต เป็น BIN/CUE ใน สร้าง/แก้ไข -> บูตและเอาต์พุต แล้วแตะ แก้ไข .CUE",
        "ตรวจสอบบรรทัด FILE, TRACK (AUDIO / CDG / MODE1/2352 / MODE2/2352), FLAGS, INDEX 00/01 และ CD-TEXT",
        "บันทึกการแก้ไขเพื่อใช้แทน CUE อัตโนมัติ หรือแตะ รีเซ็ต เพื่อสร้างใหม่จากพื้นที่ทำงานปัจจุบัน",
        "แม้จะปรับแต่งคอมเมนต์หรือชื่อเพลงใน CUE ควรรักษาหมายเลข TRACK และการอ้างอิง FILE ให้ตรงกับแทร็กจริงในพื้นที่ทำงาน"
    ),
    ht(
        "iso_vs_img_formats",
        "ไฟล์ ISO มาตรฐาน (.iso) เทียบกับอิมเมจแผ่นดิบ (.img)",
        "รู้ว่าเมื่อใดควรส่งออกเป็น .ISO 2048 ไบต์สากล หรือเมื่อใดควรใช้ .IMG แบบเซกเตอร์ดิบ",
        "คง รูปแบบเอาต์พุต ไว้ที่ ISO มาตรฐาน (.iso) สำหรับแผ่นข้อมูล, แผ่นบูตติดตั้ง, DVD-Video, HD-DVD และ Blu-ray",
        "เลือก Raw Optical IMG (.img) เมื่อโปรแกรมไรต์แผ่นหรือ VM รุ่นเก่าต้องการนามสกุล .img โดยเฉพาะ",
        "โปรดทราบว่า Audio CD และโปรเจกต์ Mode 2/XA ต้องใช้ฟอร์แมตดิบหลายแทร็ก เช่น BIN/CUE, TOC/BIN หรือ CHD",
        "ไฟล์ .ISO ใช้เซกเตอร์ตรรกะขนาด 2048 ไบต์เสมอ จึงไม่สามารถเก็บแทร็กเสียง Red Book หรือสตรีม Mode 2 Form 2 ได้"
    ),
    ht(
        "bin_cue_multitrack",
        "BIN/CUE แบบหลายแทร็กและ CUE Sheet แบบหลายไฟล์ BIN",
        "เข้าใจความแตกต่างของ CUE แบบ BIN เดียวและหลาย BIN สำหรับ Audio CD, Mixed-Mode และ CD-Extra",
        "ใน สร้าง/แก้ไข -> บูตและเอาต์พุต เลือก BIN / CUE (.bin + .cue) แล้วบันทึกทั้งไฟล์ .bin และไฟล์ .cue คู่กันเมื่อระบบแจ้ง",
        "เก็บไฟล์ทั้งสองไว้ในโฟลเดอร์เดียวกันและชื่อสอดคล้องกันเพื่อให้อีมูเลเตอร์และเครื่องเล่นค้นหา FILE เจออัตโนมัติ",
        "เมื่อเปิด CUE แบบหลาย BIN จากภายนอก (Track 1.bin, Track 2.bin) ใน สำรวจ หรือ ตัวแปลง ให้ใช้ จับคู่โฟลเดอร์อัตโนมัติ หรือ ระบุตำแหน่ง BIN",
        "สำหรับ Enhanced Audio CD ที่มี CD+G ระบบจะรวมแทร็ก CDG 2448 ไบต์และแทร็กข้อมูล Session 2 Mode 1 2352 ไบต์ไว้ในไฟล์ .bin เดียว"
    ),
    ht(
        "ccd_toc_formats",
        "รูปแบบ CloneCD (CCD/BIN) และ Cdrdao (TOC/BIN)",
        "สร้างและแปลงอิมเมจแผ่นโดยใช้ไฟล์ควบคุม .ccd ของ CloneCD หรือไฟล์ .toc ของ cdrdao",
        "เลือก CCD / BIN หรือ TOC / BIN ใน สร้าง/แก้ไข -> บูตและเอาต์พุต หรือใน CDs Converter",
        "CCD/BIN จับคู่อิมเมจเซกเตอร์ดิบ 2352 ไบต์กับตาราง [Entry] TOC ที่เข้ากันได้กับ CloneCD และอีมูเลเตอร์ย้อนยุค",
        "TOC/BIN สร้างคำสั่ง TRACK AUDIO / RW_RAW, CD_TEXT, PREGAP และ DATAFILE สำหรับ cdrdao (รองรับระยะห่าง CD+G 2448 ไบต์)",
        "TOC/BIN เหมาะอย่างยิ่งสำหรับงานเขียนแผ่น cdrdao บน Linux และเก็บทั้ง CD-TEXT รวมถึงซับแชนเนล RW_RAW CD+G ได้ครบถ้วน"
    ),
    ht(
        "mdf_nrg_containers",
        "คอนเทนเนอร์ Alcohol 120% (MDF/MDS) และ Nero (.nrg)",
        "ใช้งานคู่ไฟล์คำอธิบาย Alcohol 120% และไฟล์แผ่น Nero DAO/TAO (.nrg) แบบไฟล์เดียว",
        "เลือก MDF / MDS (.mdf + .mds) เมื่อเครื่องมือเก็บถาวรหรืออีมูเลเตอร์ต้องการตัวระบุแทร็กของ Alcohol 120%",
        "เลือก Nero Image (.nrg) เพื่อห่อแทร็กข้อมูล ISO/UDF พร้อมส่วนท้าย NER5 และตารางเซสชัน DAOI/ETNF ไว้ในไฟล์เดียว",
        "ใช้ CDs Converter เพื่อแตกหรือแปลงไฟล์ .nrg หรือ .mdf/.mds ที่มีอยู่กลับเป็น .iso หรือ .chd มาตรฐาน",
        "Nero .nrg เก็บตัวระบุเซสชันไว้ท้ายไฟล์ด้วยลายเซ็น NER5 ทำให้เซกเตอร์ 0–15 ยังอ่านผ่านตัวอ่าน ISO 9660 ได้"
    ),
    ht(
        "cso_and_chd_archives",
        "การสร้างไฟล์บีบอัด ISO (.cso) และ MAME CHD (.chd)",
        "ประหยัดพื้นที่หลายกิกะไบต์ด้วยการบีบอัดอิมเมจแบบไม่สูญเสียข้อมูลเป็น .CSO หรือ MAME .CHD v4/v5",
        "เลือก Compressed ISO (.cso) สำหรับเก็บอิมเมจ ISO 2048 ไบต์มาตรฐานด้วยการบีบอัดบล็อก zlib",
        "เลือก MAME CHD (.chd) สำหรับแผ่น CD-ROM, Audio CD, CD+G, Mixed-Mode หรือ DVD พร้อมเมตาดาตา CHT2/CHGD",
        "เปิดไฟล์ .CSO หรือ .CHD ใน สำรวจ หรือ CDs Converter ได้ทุกเมื่อเพื่อดูไฟล์ ริปเพลง หรือคลายกลับเป็น .ISO/.BIN",
        "ตัวเข้ารหัส CHD v5 ของ DiscForge รองรับเฟรมซับแชนเนล CD+G 2448 ไบต์โดยตรง พร้อมแท็ก SUBTYPE:RW_RAW สำหรับ Beetle Saturn และ RetroArch"
    ),
    ht(
        "cds_image_converter_overview",
        "ภาพรวม CDs Image Converter และการแปลงรูปแบบ",
        "แปลงข้ามรูปแบบคอนเทนเนอร์หรือสร้างระบบไฟล์ใหม่บนอิมเมจที่มีอยู่ได้ในไม่กี่ขั้นตอน",
        "เปิด CDs Converter จากหน้าหลัก แล้วเลือกไฟล์อิมเมจต้นทาง (.iso, .bin, .img, .nrg, .cso, .chd, .mdf)",
        "สำหรับ .BIN/.MDF ดิบ สามารถแนบไฟล์ .CUE, .CCD, .TOC หรือ .MDS คู่กันเพื่อให้ตรวจจับโครงสร้างหลายแทร็กได้แม่นยำ",
        "เลือกคอนเทนเนอร์ปลายทางหรือโหมดแปลงระบบไฟล์ ปรับตัวเลือกการบีบอัด แล้วแตะ แปลง",
        "คุณสามารถเปิดดูไฟล์ต้นฉบับหรือผลลัพธ์ในแท็บ สำรวจ ได้ทันทีด้วยปุ่มเดียวจากหน้าจอตัวแปลง"
    ),
    ht(
        "converting_iso_bin_chd_fs",
        "การแปลงระหว่าง ISO, BIN/CUE, CHD, CSO และระบบไฟล์",
        "อัปเกรดไฟล์ ISO 9660 เป็น Joliet, Rock Ridge หรือ UDF หรือรวมแผ่น BIN/CUE ดิบเป็น CHD ไฟล์เดียว",
        "โหลดไฟล์ .ISO ใน CDs Converter แล้วเลือกโหมดปลายทาง: ISO+Joliet, ISO+Rock Ridge, UDF หรือ ISO+UDF Bridge เพื่อสร้างระบบไฟล์ใหม่",
        "โหลด .BIN + .CUE หลายแทร็ก แล้วเลือก CHD (.chd) เพื่อบีบอัดเก็บทั้งแทร็กเสียงและข้อมูล",
        "เลือก ISO (.iso) กับแผ่นแทร็กเดียว Mode 1/2048 หรือ Mode 2 Form 1 เพื่อตัดเฮดเดอร์ sync/ECC 2352 ไบต์ออกให้สะอาด",
        "Audio CD และแผ่นหลายแทร็กไม่สามารถบีบแบนเป็น .ISO ได้ ควรใช้ CHD, BIN/CUE, CCD/BIN หรือ TOC/BIN เพื่อเก็บครบทุกแทร็กเพลง"
    ),
    ht(
        "post_write_verification_checksums",
        "การตรวจสอบความสมบูรณ์หลังเขียนและค่าแฮช Checksum",
        "มั่นใจว่าอิมเมจที่สร้างมี Primary Volume Descriptor, Boot Catalog ที่ถูกต้อง และค่าแฮชตรงตามต้นฉบับ",
        "เปิด ตรวจสอบความสมบูรณ์หลังสร้างใน ตั้งค่า เพื่อให้ DiscForge ตรวจโครงสร้างทันทีหลังเขียนเสร็จ",
        "หลังสร้าง .ISO หรือ UDF เสร็จ แตะ ตรวจสอบ Checksum บนแบนเนอร์สรุปผลหรือการ์ดรายละเอียดแผ่น",
        "เปรียบเทียบค่า MD5 และ SHA-256 ที่คำนวณได้กับค่าแฮชทางการ หรือคัดลอกเก็บไว้เพื่อยืนยันความถูกต้อง",
        "การคำนวณแฮช MD5 และ SHA-256 อ่านข้อมูลเป็นช่วงละ 1 MB ทำให้รวดเร็วและไม่ค้างแม้กับอิมเมจ DVD ขนาดเกิน 4.7 GB"
    ),
    ht(
        "opening_browsing_images",
        "การเปิดและสำรวจไฟล์อิมเมจแผ่นออปติคัลที่มีอยู่",
        "ตรวจดูเนื้อหาใน ISO 9660, Joliet, Rock Ridge, UDF, CSO, NRG, CHD, BIN/CUE และ MDF/MDS โดยไม่ต้องแตกไฟล์ก่อน",
        "เปิดแท็บ สำรวจ แล้วแตะ เปิดอิมเมจ (หรือ เปิด .CUE สำหรับไฟล์ .cue/.ccd/.toc/.mds)",
        "DiscForge จะวิเคราะห์ Volume Descriptor โครงสร้างไฟล์ เวลาแก้ไข ค่า LBA และแทร็กเสียงให้โดยอัตโนมัติ",
        "แตะโฟลเดอร์ใดก็ได้เพื่อเข้าไปดูด้านใน หรือแตะ แก้ไขในหน้าสร้าง เพื่อนำเข้าโครงสร้างทั้งหมดเข้าสู่พื้นที่ทำงาน",
        "คุณยังสามารถเปิดไฟล์ .ISO/.CUE จากแอปจัดการไฟล์ของ Android ได้โดยตรงผ่าน 'เปิดด้วย DiscForge'"
    ),
    ht(
        "extracting_files_folders_zip",
        "การแตกไฟล์เดี่ยว โฟลเดอร์ และไฟล์ ZIP",
        "แยกไฟล์เดี่ยว หลายรายการที่เลือก ทั้งโฟลเดอร์ หรือทั้งแผ่นออกมาเป็นโฟลเดอร์ปกติหรือไฟล์บีบอัด .ZIP",
        "แตะที่แถวไฟล์ใดก็ได้ในหน้า สำรวจ เพื่อบันทึกไฟล์นั้นออกผ่านตัวเลือกตำแหน่งของ Android",
        "ใช้โหมด เลือก เพื่อติ๊กหลายไฟล์หรือหลายโฟลเดอร์ แล้วแตะ แตกไฟล์ที่เลือก หรือ แตกเป็น ZIP",
        "แตะ แตกไฟล์ทั้งหมด เพื่อคลายระบบไฟล์ทั้งแผ่นลงในโฟลเดอร์ SAF ใดก็ได้บนเครื่องหรือ SD การ์ด",
        "การแตกไฟล์ขนาดใหญ่ทั้งหมดจะแสดงแถบความคืบหน้าพร้อมปุ่ม ยกเลิก ให้คุณควบคุมได้ตลอดเวลา"
    ),
    ht(
        "mounting_multifile_cue_bin",
        "การโหลดชุดไฟล์ CUE + BIN แบบแยกหลายไฟล์ร่วมกัน",
        "จับคู่ไฟล์ .BIN แบบแยกแทร็ก Redump (Track-01/Track-02) เข้ากับไฟล์ .CUE บน Android SAF ได้อย่างรวดเร็ว",
        "แตะ เปิด .CUE ในแท็บ สำรวจ แล้วเลือกไฟล์ .cue ของคุณ",
        "หาก CUE อ้างอิงไฟล์ .bin ภายนอกหนึ่งหรือหลายไฟล์ แตะ จับคู่โฟลเดอร์อัตโนมัติ แล้วเลือกโฟลเดอร์ที่เก็บไฟล์ BIN",
        "หรือแตะ ระบุตำแหน่ง BIN ในแต่ละแทร็ก หรือ เลือกหลาย BIN เพื่อเลือกทุกไฟล์พร้อมกันในครั้งเดียว",
        "จับคู่โฟลเดอร์อัตโนมัติ จะจับคู่ทุกบรรทัด FILE \"...\" แบบไม่สนพิมพ์ใหญ่-เล็กภายในไม่กี่วินาที แม้จะมีแทร็กเสียงแยกกว่า 40 ไฟล์"
    ),
    ht(
        "audio_cd_playback_preview",
        "การฟังตัวอย่างและควบคุมการเล่นแทร็ก Audio CD",
        "ทดลองฟังแทร็กเสียง Red Book PCM ภายในไฟล์ BIN/CUE, CHD, TOC/BIN และ CCD/BIN ก่อนสั่งริป",
        "เปิดแผ่น Audio CD หรือ Mixed-Mode ในหน้า สำรวจ เพื่อแสดงส่วนแทร็ก Audio CD",
        "แตะ เล่น บนแถวเพลงใดก็ได้เพื่อสตรีมเสียง PCM 44.1 kHz 16-bit ผ่าน Android AudioTrack โดยตรง",
        "DiscForge จะตัดข้อมูลซับแชนเนล CD+G RW_RAW 96 ไบต์บนแทร็ก 2448 ไบต์ออกให้อัตโนมัติเพื่อให้เสียงใสชัดเจน",
        "เมื่อเปิดแผ่น Enhanced CD-Extra ทั้งแทร็กเพลงใน Session 1 และไฟล์ ISO/Joliet ใน Session 2 จะแสดงครบถ้วนในหน้า สำรวจ"
    ),
    ht(
        "ripping_audio_cds",
        "การริป Audio CD เป็น WAV, FLAC, MP3, OGG และ M3U",
        "ดึงไฟล์เพลงแบบไม่สูญเสียรายละเอียดหรือแบบบีบอัด พร้อมเพลย์ลิสต์ M3U จากอิมเมจ Audio CD ที่เปิดอยู่",
        "ในแผงแทร็ก Audio CD ของหน้า สำรวจ แตะ ริป ที่เพลงเดี่ยว หรือเลือกหลายเพลงเพื่อริปพร้อมกัน",
        "เลือกรูปแบบ WAV (PCM 16-bit), FLAC (ไม่สูญเสียข้อมูล), MP3 หรือ OGG Vorbis พร้อมตัวเลือก รวมเพลย์ลิสต์ M3U",
        "เลือกโฟลเดอร์ปลายทาง (หรือไฟล์ ZIP) เพื่อบันทึกไฟล์เพลงที่ตั้งชื่อและใส่แท็กเรียบร้อย",
        "แทร็กที่มี CD+G RW_RAW จะถูกตัดไบต์ซับแชนเนลออกขณะริป ทำให้ไฟล์ WAV/FLAC/MP3 ปราศจากเสียงซ่า"
    ),
    ht(
        "disc_details_checksum_dialog",
        "รายละเอียดแผ่น และหน้าต่างคำนวณ Checksum MD5 / SHA-256",
        "ดูรายละเอียด Volume Descriptor แผนผังแทร็ก ข้อมูลบูต และคำนวณค่าแฮช MD5 กับ SHA-256",
        "เปิด รายละเอียดแผ่น จากตารางเครื่องมือหน้าหลักหรือแถบเครื่องมือหน้า สำรวจ เพื่อดูระบบไฟล์ เวลา PVD ขนาดบล็อก และตารางแทร็ก",
        "แตะ Checksums (MD5 / SHA-256) บนการ์ดรายละเอียดแผ่นที่แดชบอร์ด หรือภายในหน้าจอรายละเอียดแผ่น",
        "คัดลอกค่าแฮชไปยังคลิปบอร์ดเพื่อตรวจสอบความถูกต้องของไฟล์อิมเมจ ISO และ UDF",
        "ทันทีที่สร้างไฟล์ ISO หรือ UDF ใหม่เสร็จ คุณสามารถเปิดหน้าต่าง MD5 & SHA-256 ได้ทันทีจากการ์ดสรุปบนแดชบอร์ด"
    ),
    ht(
        "discutils_partition_inspector",
        "ตัวตรวจดิสก์ DiscUtils และตัวดูตารางพาร์ติชัน",
        "วิเคราะห์ MBR, GPT, ส่วนท้าย Fixed VHD, เฮดเดอร์ VMDK และลายเซ็นระบบไฟล์ FAT/NTFS/ext4/ISO",
        "เปิด DiscUtils จากตารางเครื่องมือหน้าหลัก แล้วเปิดไฟล์ .IMG, .VHD, .VMDK, .BIN หรือ .ISO ดิบใดก็ได้",
        "ตรวจดูชนิดคอนเทนเนอร์ รูปทรง CHS/LBA รายการพาร์ติชัน (MBR/GPT) และระบบไฟล์ที่ตรวจพบ",
        "ส่งออก Boot Sector ขนาด 512 ไบต์ที่ Sector 0 ได้โดยตรงเพื่อวิเคราะห์บูตโหลดเดอร์หรือกู้คืนระบบ",
        "DiscUtils ตรวจจับส่วนท้าย Microsoft Connectix VHD ให้อัตโนมัติ พร้อมแสดงค่าเรขาคณิต cylinder/head/sector และ LBA พาร์ติชัน"
    ),
    ht(
        "discutils_hex_vhd_converter",
        "ตัวดู Hex เซกเตอร์ และตัวแปลง Fixed VHD <-> Raw IMG",
        "เปิดดูเซกเตอร์ดิบ 512 ไบต์ในรูปแบบ Hex+ASCII และแปลงกลับไปมาระหว่าง Raw IMG กับ Virtual PC Fixed VHD",
        "ใน DiscUtils พิมพ์หมายเลขเซกเตอร์ LBA ใดก็ได้ (หรือกดลูกศร ก่อนหน้า/ถัดไป) เพื่อดูข้อมูล Hex และ ASCII",
        "แตะ แปลง IMG -> Fixed VHD เพื่อต่อท้าย Connectix 512 ไบต์พร้อม checksum ที่ถูกต้องสำหรับ Hyper-V, VirtualBox หรือ QEMU",
        "แตะ แปลง VHD -> Raw IMG เพื่อตัดส่วนท้าย VHD ออกให้เหลืออิมเมจดิสก์ดิบที่สะอาด",
        "ดูไบต์ปิดท้าย 55 AA ของ Sector 0 ในตัวดู Hex เพื่อตรวจสอบว่าอิมเมจดิสก์หรือฟลอปปีมีลายเซ็นบูต x86 ที่ถูกต้องหรือไม่"
    ),
    ht(
        "audio_converter_pro_overview",
        "ภาพรวม Audio Converter Pro และการฟังตัวอย่างแบบเรียลไทม์",
        "ตรวจสอบเมตาดาตาของไฟล์เสียง ฟังตัวอย่างพร้อมแถบเลื่อนเวลา และเตรียมไฟล์เสียงคุณภาพสูง",
        "เปิด Audio Converter Pro จากตารางเครื่องมือหน้าหลัก แล้วแตะ เลือกไฟล์เสียง เพื่อโหลด MP3, WAV, FLAC, OGG, M4A, AIFF หรือ WMA",
        "ดูโคเดก จำนวนช่อง อัตราการสุ่มตัวอย่าง ความยาว และขนาดไฟล์เอาต์พุตโดยประมาณได้ทันที",
        "กด เล่น เพื่อทดลองฟังเสียงต้นฉบับด้วยแถบเลื่อนค้นหาแบบเรียลไทม์ก่อนแปลงไฟล์",
        "การเล่นตัวอย่างใช้งานได้แม้กับ RAW PCM หรือ WAV รูปแบบพิเศษ เพราะ DiscForge ถอดรหัสเป็น PCM เพื่อให้ Android เล่นได้เสถียร"
    ),
    ht(
        "audio_pro_formats",
        "การแปลงเสียงเป็น MP3, M4A, OGG, FLAC, WAV และ Raw PCM",
        "แปลงไฟล์เสียงแบบออฟไลน์เป็น 6 รูปแบบยอดนิยมทั้งแบบไม่สูญเสียและแบบบีบอัดด้วยโคเดก Kotlin และฮาร์ดแวร์",
        "เลือกปุ่ม รูปแบบเอาต์พุต ใน Audio Converter Pro: WAV (16-bit/24-bit), FLAC, MP3, M4A (AAC), OGG (Vorbis) หรือ RAW PCM",
        "สลับโหมดเสียง Stereo หรือ Mono และตรวจสอบขนาดไฟล์โดยประมาณในการ์ดแสดงผล",
        "แตะ แปลงและบันทึก เพื่อสตรีมไฟล์ที่แปลงแล้วไปยังตำแหน่งใดก็ได้ผ่าน SAF",
        "WAV 16-bit ที่ 44,100 Hz Stereo ตรงกับมาตรฐาน Red Book CD-DA โดยตรง ส่วน FLAC เก็บไฟล์แบบไม่เสียคุณภาพโดยใช้พื้นที่ราวครึ่งเดียว"
    ),
    ht(
        "audio_pro_sample_rate_bitrate",
        "การกำหนด Sample Rate (ทุกฟอร์แมต) และ Bitrate",
        "ปรับ Sample Rate แม่นยำตั้งแต่ 8 kHz ถึง 96 kHz สำหรับทุกรูปแบบ พร้อม Bitrate แบบกำหนดเองสำหรับ MP3, M4A และ OGG",
        "เลือกค่า Target Sample Rate (เช่น 22,050 Hz, 44,100 Hz, 48,000 Hz, 88,200 Hz, 96,000 Hz) หรือป้อนค่า Hz เองได้กับทุกรูปแบบ",
        "เมื่อเลือก MP3, M4A หรือ OGG ให้ปรับตัวเลือก Bitrate ได้ตามต้องการ (ตั้งแต่ 64 kbps ถึง 320 kbps)",
        "รูปแบบไม่สูญเสียข้อมูล (WAV, FLAC, RAW PCM) จะรักษาความแม่นยำระดับบิตโดยไม่มีการบีบอัดลดคุณภาพ",
        "หากเตรียมไฟล์สำหรับทำ Audio CD (CD-DA) ควรแปลงที่ 44,100 Hz Stereo เพื่อลดการรีแซมเปิลซ้ำระหว่างสร้างแผ่น"
    ),
    ht(
        "send_audio_pro_to_cd",
        "ส่งแทร็กจาก Audio Pro เข้าสู่โปรเจกต์ Audio CD โดยตรง",
        "ส่งไฟล์เสียงที่เตรียมหรือแปลงเสร็จแล้วเข้าสู่โปรเจกต์ Audio CD ที่กำลังสร้างอยู่ได้ทันที",
        "เมื่อโหลดหรือแปลงไฟล์เสียงใน Audio Converter Pro แล้ว ให้แตะ เพิ่มไปยังโปรเจกต์ Audio CD",
        "DiscForge จะสลับพื้นที่ทำงานเป็นโหมด Audio CD ให้อัตโนมัติ (หากจำเป็น) แล้วเพิ่มแทร็กเข้าในรายการ",
        "เปิด เนื้อเพลง / CD+G บนแทร็กที่เพิ่งเพิ่มเพื่อแนบเนื้อเพลงคาราโอเกะ .lrc หรือ .txt",
        "การใช้ เพิ่มไปยัง Audio CD จะรักษาสิทธิ์เข้าถึงไฟล์ SAF เดิมไว้โดยไม่สร้างไฟล์สำเนาชั่วคราวซ้ำซ้อน"
    ),
    ht(
        "capacity_calculator_tool",
        "ตัวคำนวณความจุและการเปรียบเทียบสื่อมาตรฐาน",
        "คำนวณการใช้งานพื้นที่แผ่นเทียบกับ CD-R, Mini CD, DVD-5/9, HD-DVD และ Blu-ray ก่อนเริ่มสร้างแผ่น",
        "เปิด ตัวคำนวณความจุ จากตารางเครื่องมือหน้าหลัก เพื่อเทียบขนาดข้อมูลโปรเจกต์กับขีดจำกัดของแผ่นแต่ละชนิด",
        "สลับดูพรีเซ็ต CD (650/700 MB), DVD (4.7/8.5 GB), HD-DVD (15/30 GB) และ BD-R (25 GB) เพื่อหาขนาดแผ่นที่เล็กที่สุดที่ใส่พอดี",
        "แตะ ใช้พรีเซ็ตกับโปรเจกต์ เพื่อคัดลอกขนาดแผ่นที่เลือกเข้าสู่พื้นที่ทำงานปัจจุบันโดยตรง",
        "ตัวคำนวณจะรวมพื้นที่ Overhead ของระบบไฟล์ ISO 9660/Joliet/UDF และเวลาเสียง Red Book 75 เซกเตอร์/วินาทีให้อัตโนมัติ"
    ),
    ht(
        "custom_sectors_overburn_compression",
        "กำหนดจำนวนเซกเตอร์เอง ระยะ Overburn และตัวประมาณการบีบอัด",
        "ระบุจำนวนเซกเตอร์แบบเจาะจง ตรวจสอบระยะ Overburn ที่ปลอดภัย และคาดการณ์ขนาดไฟล์บีบอัด .CSO หรือ .CHD",
        "เปิด การตั้งค่าความจุ (หรือ ตัวคำนวณความจุ) แล้วเลือก กำหนดเอง เพื่อใส่จำนวนเซกเตอร์หรือขนาด MB/GB เป้าหมาย",
        "เปิด เติมเต็มความจุแผ่น หากอีมูเลเตอร์หรือเครื่องมือไรต์แผ่นต้องการไฟล์อิมเมจที่เติมศูนย์จนเต็มขนาดแผ่นจริง",
        "ตรวจสอบ ตัวประมาณการบีบอัด บนหน้าความจุ/ตัวแปลง เพื่อดูอัตราการประหยัดพื้นที่สำหรับคอนเทนเนอร์ .CSO และ .CHD",
        "แผ่น CD-R 700 MB มาตรฐานจุได้ 360,000 เซกเตอร์ (เสียง 80 นาที) การดันขึ้นไปถึง ~369,000 เซกเตอร์ถือเป็นช่วง Overburn 82 นาที"
    ),
    ht(
        "floppy_disk_creator",
        "ตัวสร้างแผ่นฟลอปปี (FAT12 1.44 MB / 2.88 MB / 1.2 MB)",
        "สร้างไฟล์อิมเมจฟลอปปี FAT12 (.IMG) พร้อมสตั๊บบูตเซกเตอร์ DOS สำหรับเครื่องจำลองหรือแผ่นบูต El Torito",
        "เปิด ตัวสร้างฟลอปปี จากตารางเครื่องมือหน้าหลัก แล้วเลือก 1.44 MB (3.5\" HD), 2.88 MB (3.5\" ED) หรือ 1.2 MB (5.25\" HD)",
        "เพิ่มไฟล์ยูทิลิตี DOS ไดรเวอร์ หรือแฟลช BIOS แล้วตั้ง Volume Label 11 ตัวอักษรและ OEM Name 8 ตัวอักษร",
        "แตะ ส่งออกฟลอปปี .IMG เพื่อบันทึกแยก หรือ แนบเข้า El Torito Boot เพื่อฝังลงใน CD/DVD บูต",
        "เปิดใช้ Boot Sector Stub ในตัวเมื่อสร้างแผ่นฟลอปปีบูต เพื่อให้ BIOS อ่านค่าเรขาคณิต BPB และไบต์ลายเซ็น 55 AA ได้ถูกต้อง"
    ),
    ht(
        "themes_blur_dynamic_languages",
        "ธีม, เบลอโปร่งแสง, สีไดนามิก และ 26+ ภาษา",
        "ปรับแต่งรูปลักษณ์ DiscForge ด้วยธีมสว่าง/มืด/ตามระบบ, Material 3 Dynamic Color และภาษามากกว่า 26 ภาษา",
        "เปิดแท็บ ตั้งค่า และเลือกธีม ตามระบบ, สว่าง หรือ มืด (ตัวอักษรสีขาวคมชัดตัดกับพื้นผิวโหมดมืด)",
        "เปิด จับคู่สีแบบไดนามิก บน Android 12+ เพื่อปรับสีหลักตามวอลเปเปอร์พร้อมคงแถบแอปเบลอโปร่งแสงที่ลื่นไหล",
        "แตะ ภาษาของแอป แล้วค้นหาจาก 26+ ภาษาที่รองรับ รวมถึง ไทย, อังกฤษ, ญี่ปุ่น, อาหรับ (RTL), ฝรั่งเศส, เยอรมัน, อินโดนีเซีย และอื่น ๆ",
        "ภาษาที่เขียนจากขวาไปซ้าย (RTL) เช่น ภาษาอาหรับ จะกลับทิศไอคอนนำทาง แถบเส้นทาง และเลย์เอาต์รายการทั่วทั้งแอปโดยอัตโนมัติ"
    )
)

internal val filipinoHelpTopics: Map<String, LocalizedHelpTopicText> = mapOf(
    ht(
        "overview_architecture",
        "Pangkalahatang-ideya at Daloy ng Trabaho ng DiscForge",
        "Alamin kung paano gumawa, magsuri, mag-convert, at mag-verify ng mga optical disc at disk image nang ganap na offline.",
        "Magsimula sa tab na Home upang tingnan ang nagamit na storage ng proyekto, suriin ang nakabukas na image, o maglunsad ng anumang tool.",
        "Pumili ng Template o gamitin ang tab na Author upang magdagdag ng file, i-configure ang ISO 9660/Joliet/Rock Ridge/UDF, at magkabit ng boot image.",
        "I-tap ang Gumawa upang i-stream ang huling .ISO, .BIN/.CUE, .CCD/.BIN, .TOC/.BIN, .MDF/.MDS, .NRG, .CSO, o .CHD image sa storage ng device.",
        "Lahat ng sector pipeline ay dumadaan nang direkta sa Android Storage Access Framework (SAF), kaya hindi nauubos ang RAM kahit sa multi-gigabyte na DVD at Blu-ray."
    ),
    ht(
        "dashboard_navigation",
        "Pag-navigate sa Dashboard at Tool Grid",
        "Unawain ang mga card sa Home screen, ibabang navigation bar, at mabilisang shortcut sa lahat ng 16 na destinasyon.",
        "Gamitin ang ibabang Navigation Bar (o gilid na Navigation Rail sa tablet) upang lumipat sa Home, Author, Explorer, Templates, at Settings.",
        "Sa Home, i-tap ang Buksan ang Workspace sa hero banner upang agad na i-edit ang kasalukuyang layout ng optical disc.",
        "Mag-scroll sa Mga Tool upang buksan ang Floppy Creator, CDs Converter, DiscUtils, Audio Converter Pro, Calculator Capacity, o Mga Detalye ng Disc.",
        "Sa mga tablet at nakabukas na foldable, awtomatikong lumilipat ang DiscForge sa gilid na Navigation Rail at mas malapad na tool grid."
    ),
    ht(
        "new_disc_project",
        "Paggawa ng Bagong Proyekto ng Optical Disc",
        "I-reset nang malinis ang workspace para sa bagong proyektong CD, DVD, HD-DVD, o Blu-ray.",
        "I-tap ang Bagong Disc sa Dashboard o pumili ng preset na layout mula sa tab na Mga Template.",
        "Kumpirmahin kung magsisimula nang blangko o lalagyan ng mga karaniwang folder tulad ng VIDEO_TS, BOOT, o EXTRAS_DATA/CDG_LYRICS.",
        "Tiyakin ang target na preset ng media (CD-R 700 MB, DVD-5, BD-R 25 GB) bago mag-import ng malalaking file.",
        "Ang pagpili ng template ay awtomatikong nagtatakda ng angkop na filesystem, sector mode, at default na volume label."
    ),
    ht(
        "auto_save_project_state",
        "Auto-Save ng Proyekto at Pagpapanatili ng Session",
        "Panatilihing ligtas ang folder tree, mga setting ng filesystem, at metadata ng track kahit isara ang app.",
        "Patuloy na sini-save ng DiscForge nang lokal ang iyong workspace tree, metadata ng volume, mga setting ng boot, at listahan ng track habang nag-e-edit.",
        "Buksan muli ang app anumang oras upang magpatuloy mula sa huling aktibong folder at filesystem configuration.",
        "Upang magsimula nang ganap na bago nang walang lumang item, gamitin ang I-clear Lahat sa toolbar ng Author o pumili ng bagong template.",
        "Dahil naka-save ang mga sanggunian ng SAF file gamit ang mga pahintulot ng URI, iwasang ilipat o tanggalin ang mga orihinal na file bago gumawa ng image."
    ),
    ht(
        "importing_files_folders",
        "Pag-import ng Mga File at Folder gamit ang Android SAF",
        "Magdagdag ng mga indibidwal na file, buong folder tree, o audio track sa iyong workspace ng optical disc.",
        "Buksan ang tab na Author at tiyaking nasa tamang target folder ka na nakikita sa breadcrumb bar.",
        "I-tap ang Magdagdag ng File upang pumili ng isa o maraming file sa document picker ng Android, o Magdagdag ng Folder para sa buong directory tree.",
        "Kung may kaparehong pangalan sa destinasyong folder, pumili sa Patungan, Panatilihin Pareho (Palitan ang Pangalan), Laktawan, o Kanselahin.",
        "Gamitin ang Ilapat sa Lahat sa conflict prompt kapag pinagsasama ang malalaking folder na may maraming kaparehong pangalan."
    ),
    ht(
        "drag_drop_organization",
        "Pag-aayos ng File at Folder gamit ang Drag-and-Drop",
        "Ilipat nang madali ang mga file at subfolder sa pagitan ng mga folder o pabalik sa antas ng ROOT disc.",
        "Sa view na Nilalaman ng Disc ng tab na Author, pindutin nang matagal ang alinmang row ng file o folder upang simulan ang pag-drag.",
        "I-drag ang item papunta sa target na folder card upang mag-highlight ito, saka bitawan upang ilipat sa loob ng folder na iyon.",
        "Upang ibalik ang item mula sa subfolder patungong pinakataas, ibagsak ito sa drop target bar ng Root Optical Disc.",
        "Maaari ding ayusin ang pagkakasunod-sunod ng mga audio track sa Audio CD mode gamit ang mga kontrol nang hindi nasisira ang link sa lyrics ng CD+G."
    ),
    ht(
        "sorting_searching_breadcrumbs",
        "Pag-uuri, Paghahanap at Pag-navigate sa Breadcrumb",
        "Hanapin agad ang mga file sa malalaking layout ng disc gamit ang instant filter at path breadcrumb.",
        "I-tap ang anumang bahagi ng folder sa itaas na breadcrumb bar (ROOT > EXTRAS_DATA > CDG_LYRICS) upang direktang umakyat sa hierarchy.",
        "Gamitin ang search bar sa Author o Explorer upang i-filter ang nakikitang mga entry ayon sa pangalan ng file nang real time.",
        "Baguhin ang pagkakasunod-sunod ayon sa Pangalan, Laki, o Uri ng File upang suriin ang malalaking directory bago magsulat.",
        "Ang pag-uuri ay sa display ng workspace lamang; ang mga talahanayan ng ISO 9660 at Joliet ay awtomatikong naka-sort sa mahigpit na ayos ng ASCII/UCS-2 habang ginagawa."
    ),
    ht(
        "authoring_templates_presets",
        "Paggamit ng 17 Built-in na Disc Template",
        "Pumili ng mga paunang naka-configure na template ng CD, DVD, HD-DVD, at Blu-ray na akma sa pamantayan.",
        "Buksan ang tab na Mga Template at i-filter ayon sa Mga CD Template, Mga DVD Template, o Boot at High-Capacity.",
        "Suriin ang filesystem, sector mode, at default na folder tree ng bawat template (hal. VIDEO_TS, SVCD, BOOT, HVDVD_TS).",
        "I-tap ang isang template card upang i-initialize ang iyong workspace na may tamang mga folder at kapasidad ng media.",
        "Maaari mong i-toggle ang Panatilihin ang Lumang VCD Files bago ilapat ang Video CD 2.0 upang isama o laktawan ang mga klasikong kasamang file."
    ),
    ht(
        "iso9660_levels",
        "ISO 9660 Level 1 (8.3 DOS) kumpara sa Level 2 at Level 3",
        "Piliin ang tamang antas ng pagsunod sa ECMA-119 ISO 9660 para sa mga lumang OS, console, o malalaking file.",
        "Buksan ang Author -> Filesystem at Info at pumili ng preset ng ISO 9660.",
        "Piliin ang Level 1 (8.3 DOS) para sa MS-DOS, mga lumang console, at legacy boot loader na nangangailangan ng malalaking titik A-Z, 0-9, at underscore.",
        "Piliin ang Level 2 para sa hanggang 31-character na pangalan, o Level 3 kapag naglalagay ng mga file na lagpas 4 GB gamit ang multi-extent.",
        "Maraming lumang hardware player (VCD, mga data track ng PlayStation/Saturn, DOS CD-ROM driver) ang mahigpit na naghahanap ng mga pangalang Level 1."
    ),
    ht(
        "joliet_unicode",
        "Joliet Unicode Extension (UCS-2BE 64-Character na Pangalan)",
        "Panatilihin ang malalaki/maliliit na titik, tuldik, Arabic, CJK, at mahahabang pangalan hanggang 64 UTF-16 character sa Windows at macOS.",
        "Piliin ang ISO 9660 + Joliet o i-on ang switch ng Joliet sa Author -> Filesystem at Info.",
        "Nagsusulat ang DiscForge ng Supplementary Volume Descriptor (SVD) na may UCS-2 Big Endian kasabay ng karaniwang ISO 9660.",
        "Makikita pa rin ng mga lumang system ang ligtas na 8.3 fallback na pangalan habang awtomatikong binabasa ng mga modernong OS ang Unicode Joliet tree.",
        "Sinusuportahan ng Joliet ang hanggang 64 na Unicode character bawat path component at pinananatili ang mga espasyo at bantas."
    ),
    ht(
        "rock_ridge_posix",
        "Mga Rock Ridge POSIX Extension (SUSP/NM/PX/TF)",
        "Maglagay ng mga pahintulot ng POSIX, mahahabang case-sensitive na pangalan ng file, at eksaktong timestamp para sa Linux at BSD.",
        "Sa Author -> Filesystem at Info, i-on ang Rock Ridge kapag gumagawa ng Linux Live CD, Unix installer, o macOS/BSD.",
        "Nagsusulat ang DiscForge ng mga SUSP Continuation Area, NM (mahabang pangalan), PX (POSIX mode/UID/GID), at TF timestamp entry.",
        "Pagsamahin ang ISO 9660 + Joliet + Rock Ridge para sa pinakamahusay na compatibility sa Windows at mga POSIX host.",
        "Pinananatili ng Rock Ridge ang eksaktong Unix case sensitivity at mahahabang pangalan nang hindi pinuputol ang .tar.gz o mga nakatagong dotfile."
    ),
    ht(
        "udf_revisions",
        "Universal Disk Format (UDF 1.02 hanggang 2.60)",
        "I-configure ang mga rebisyon ng ECMA-167 / OSTA UDF para sa DVD-Video, malalaking single file, HD-DVD, at Blu-ray.",
        "Piliin ang UDF Lamang o ang ISO+UDF Bridge preset sa Filesystem at Info.",
        "Piliin ang UDF 1.02 para sa DVD-Video (VIDEO_TS), UDF 2.01 para sa mga modernong DVD data disc, o UDF 2.50/2.60 para sa Blu-ray at HD-DVD.",
        "Nagsusulat ang DiscForge ng mga Anchor Volume Descriptor Pointer, Metadata/Partition Map, at File Entry na may valid na CRC-ITU-T checksum.",
        "Gumagamit ang UDF 2.50+ ng Extended File Entries (Tag 266) at Metadata Partitions na inaasahan ng mga Blu-ray player at Windows 10/11."
    ),
    ht(
        "bridge_hybrid_presets",
        "Pagpili ng Mga Bridge at Hybrid Filesystem Preset",
        "Ibahagi nang maayos ang mga data extent ng file sa pagitan ng ISO 9660, Joliet, at UDF nang hindi dumodoble ang laki ng image.",
        "Piliin ang ISO 9660 + UDF Bridge o ISO 9660 + Joliet + UDF kapag kailangang gumana ang disc sa parehong DVD player at desktop computer.",
        "Itinuturo ng DiscForge ang pisikal na LBA extent ng bawat file sa parehong ISO/Joliet directory record at UDF File Entry.",
        "Tingnan ang Paggamit ng Kapasidad upang makita ang napakaliit na metadata overhead na naidagdag para sa dalawang descriptor.",
        "Ang UDF Bridge (UDF 1.02 + ISO 9660) ang karaniwang format na kailangan ng mga standalone DVD-Video player at console."
    ),
    ht(
        "filename_compliance_scanner",
        "Scanner sa Pagsunod ng Pangalan ng File at Auto-Sanitizer",
        "Tuklasin ang mga bawal na karakter, masyadong malalim na folder, o banggaan ng pangalan bago gumawa ng image.",
        "Buksan ang Author -> Filesystem at Info o suriin ang mga babala na ipinapakita sa itaas ng listahan sa workspace.",
        "Suriin ang mga na-flag na pangalan ng file na lumalabag sa mga tuntunin ng ISO 9660 Level 1/2 (tulad ng espasyo, simbolo, o lagpas sa 8.3).",
        "Kahit panatilihin ang orihinal na pangalan para sa Joliet/UDF, awtomatikong gumagawa ang DiscForge ng walang-banggaang 8.3 ISO fallback names habang nagsusulat.",
        "Ang pagpapanatili ng lalim ng directory sa loob ng 8 antas ay tumitiyak sa mahigpit na pagsunod sa ECMA-119 kapag naka-off ang Joliet o Rock Ridge."
    ),
    ht(
        "multi_extent_large_files",
        "Malalaking File na Multi-Extent (>4 GB ISO Level 3 at UDF)",
        "Gumawa ng mga Blu-ray, HD-DVD, at archive disc na naglalaman ng mga file na mas malaki sa 4 GiB.",
        "Pumili ng preset ng kapasidad na DVD-9, HD-DVD, o Blu-ray upang magkasya ang mga file na lagpas sa 4 GiB.",
        "Piliin ang UDF 2.01/2.50 o ISO 9660 Level 3 sa Filesystem at Info.",
        "Awtomatikong hinahati ng DiscForge ang mga file extent na >4 GiB sa magkakasunod na 4 GiB-aligned multi-extent directory record na may continuation flag.",
        "Limitado sa 4 GiB minus 1 byte bawat file ang ISO Level 1 at Level 2; laging gumamit ng Level 3 o UDF para sa malalaking archive at MKV/WIM."
    ),
    ht(
        "volume_metadata_ids",
        "Volume Label, System ID at Metadata ng Publisher",
        "I-customize ang mga identifier ng Primary Volume Descriptor na lumalabas kapag ini-mount ang disc sa computer.",
        "Buksan ang Author -> Filesystem at Info at hanapin ang mga field ng Volume Metadata.",
        "Maglagay ng maikling Volume Label (inaayos para sa ISO 9660 at pinananatili sa Joliet/UDF) pati ang opsyonal na System ID at Publisher ID.",
        "Suriin ang mga setting ng Kapasidad at Label kung nais mong i-mirror ang label mula sa screen ng Kapasidad.",
        "Gumamit ng malalaking titik, numero, at underscore para sa Volume Label kung gagamitin ang disc sa DOS, retro console, o BIOS boot script."
    ),
    ht(
        "el_torito_basics",
        "Mga Pangunahing Kaalaman sa El Torito Bootable Disc",
        "Gawing BIOS o UEFI bootable optical image ang anumang ISO o ISO+UDF disc gamit ang mga descriptor ng El Torito.",
        "Lumipat sa tab na Boot at Output sa loob ng Author screen at i-enable ang El Torito Bootable Image.",
        "Piliin ang pangunahing boot binary (tulad ng isolinux.bin, grub2 eltorito.img, efiboot.img, o 1.44 MB DOS floppy .img).",
        "Awtomatikong inilalagay ng DiscForge ang Boot Record Volume Descriptor sa Sector 17 at binubuo ang Boot Catalog.",
        "Gumagana ang El Torito sa mga karaniwang .ISO, .IMG, at Mode 1 BIN/CUE o CHD disc image."
    ),
    ht(
        "bios_vs_uefi_boot",
        "Legacy x86 BIOS kumpara sa UEFI / EFI Boot Platform",
        "Piliin ang tamang El Torito Platform ID (0x00 x86 BIOS o 0xEF EFI) para sa target na hardware o VM.",
        "Sa Author -> Boot at Output, piliin ang 80x86 / Legacy BIOS para sa mga klasikong PC, QEMU legacy BIOS, DOS, o ISOLINUX.",
        "Piliin ang UEFI / EFI kapag nagbo-boot sa modernong UEFI firmware o VMware/QEMU OVMF gamit ang FAT-formatted EFI System Partition image (efiboot.img).",
        "Suriin ang nabuong ISO sa Explorer upang makumpirma ang platform code at Bootable flag.",
        "Mahigpit na nangangailangan ang UEFI firmware ng No-Emulation mode na nakaturo sa FAT12/FAT16/FAT32 ESP image na may /EFI/BOOT/BOOTX64.EFI."
    ),
    ht(
        "no_emulation_boot",
        "Mga No-Emulation Boot Image (ISOLINUX / GRUB / Windows)",
        "I-configure ang mga modernong boot loader na direktang nagbabasa mula sa optical disc gamit ang BIOS INT 13h extension.",
        "I-enable ang El Torito sa Author -> Boot at Output at itakda ang Uri ng Emulation sa No Emulation.",
        "Piliin ang iyong boot loader binary (hal. isolinux.bin, cdboot.bin, o etfsboot.com).",
        "Ayusin ang Mga Sector na Ilo-load (karaniwang 4 sector = 2048 bytes para sa ISOLINUX, o 8 para sa Windows etfsboot.com).",
        "Kung nagbibigay ng checksum error ang ISOLINUX image sa QEMU o VirtualBox, i-enable ang I-patch ang Boot Info Table."
    ),
    ht(
        "floppy_hdd_boot_emulation",
        "Mga Mode ng Floppy at Hard Disk Boot Emulation",
        "Mag-emulate ng klasikong 1.2 MB, 1.44 MB, 2.88 MB floppy (drive A:) o hard disk image mula sa bootable CD.",
        "Gumawa ng FAT12 floppy image sa Floppy Creator (o mag-import ng umiiral na .IMA/.IMG floppy image).",
        "Piliin ang Ikabit sa El Torito Boot mula mismo sa Floppy Creator, o pumili ng 1.44 MB / 2.88 MB / 1.2 MB Floppy emulation sa Boot at Output.",
        "Kapag nag-boot sa legacy BIOS o PCem/DOSBox/QEMU, imo-mount ng disc ang iyong floppy image bilang drive A:.",
        "Awtomatikong itinatakda ng Floppy emulation ang Sectors to Load sa 1 (512-byte boot sector) ayon sa pamantayan ng El Torito 1.0."
    ),
    ht(
        "load_segment_sectors",
        "Load Segment (0x07C0) at Bilang ng Boot Sector",
        "I-fine-tune ang real-mode memory segment at bilang ng 512-byte virtual sector para sa mga custom na boot loader.",
        "Panatilihin ang Load Segment sa 0x07C0 (karaniwang 0000:7C00 entry address) maliban kung iba ang hinihingi ng dokumentasyon ng boot loader.",
        "Itakda ang Mga Sector na Ilo-load sa bilang ng 512-byte block na dapat i-load ng BIOS sa memory bago tumalon (hal. 4 para sa 2048-byte ISOLINUX).",
        "Panatilihin ang Sector Count sa 1 kapag gumagamit ng Floppy o Hard Disk emulation.",
        "Ang hexadecimal 07C0 ay pamantayan para sa halos lahat ng x86 BIOS boot stub; minsan ay 0x0000 ang ginagamit ng mga custom OS kernel bilang shorthand."
    ),
    ht(
        "boot_info_table",
        "Boot Info Table (ISOLINUX / mkisofs Compatibility)",
        "Awtomatikong i-patch ang 56-byte Boot Information Table sa offset 8 sa loob ng mga boot loader binary.",
        "I-enable ang I-patch ang Boot Info Table sa Author -> Boot at Output kapag gumagamit ng ISOLINUX o SYSLINUX-based CD boot image.",
        "Habang ginagawa, inilalagay ng DiscForge ang Primary Volume Descriptor LBA (16), start LBA ng boot file, eksaktong byte length, at 32-bit checksum.",
        "Iwanang naka-off ito para sa Windows etfsboot.com, EFI image, o mga floppy emulation image.",
        "Kung walang Boot Info Table patching, magpapakita ang ISOLINUX ng 'ISOLINUX: Image checksum error, sorry...' habang nagbo-boot."
    ),
    ht(
        "dual_bios_uefi_boot",
        "Dual BIOS + UEFI Hybrid Bootable Disc",
        "Isama ang parehong legacy x86 BIOS boot entry at pangalawang UEFI Section Header sa iisang El Torito catalog.",
        "I-configure ang iyong pangunahing x86 BIOS boot image (tulad ng isolinux.bin o DOS floppy image) sa Author -> Boot at Output.",
        "Magkabit ng opsyonal na Pangalawang EFI Boot Image (hal. efiboot.img) sa seksyon ng Hybrid UEFI sa ibaba.",
        "Nagdaragdag ang DiscForge ng El Torito Section Header (0x91) na may Platform ID 0xEF upang parehong makapag-boot ang legacy BIOS at UEFI sa iisang ISO.",
        "Suriin ang nabuong image sa Mga Detalye ng Disc upang matiyak na malinaw na nakalista ang parehong BIOS at UEFI boot entry."
    ),
    ht(
        "inspecting_boot_catalog",
        "Pagsusuri at Pag-verify ng Mga Boot Catalog",
        "I-audit ang El Torito catalog, boot LBA, platform ID, at Boot Info Table flag ng nabuong disc.",
        "Buksan ang iyong nabuong .ISO sa Explorer o i-tap ang Mga Detalye ng Disc pagkatapos gawin.",
        "Tingnan ang seksyon ng El Torito Boot Inspection para sa katayuang Bootable, Platform (BIOS o UEFI), Emulation mode, at Boot Image LBA.",
        "Kumpirmahin na pumasa nang walang babala ang sukat ng boot image at pagsusuri ng checksum.",
        "Maaari mo ring i-enable ang Suriin Pagkatapos Magsulat sa Settings upang awtomatikong ma-validate ang Volume Descriptor at Boot Catalog pagkatapos ng bawat build."
    ),
    ht(
        "red_book_audio_cd",
        "Red Book Audio CD (16-bit 44.1 kHz Stereo PCM)",
        "Unawain kung paano ini-encode ng DiscForge ang 2352-byte audio frame sa 75 frame bawat segundo para sa mga player at emulator.",
        "Piliin ang template na Audio CD (CD-DA) Enhanced o itakda ang Sector Mode sa CD-DA Audio (2352 B).",
        "Idagdag ang iyong mga tugtog nang direkta sa ROOT workspace (o sa AUDIO_TRACKS sa Mixed-Mode CD).",
        "Dini-decode at ni-re-resample ng DiscForge patungong 44,100 Hz 16-bit little-endian stereo PCM, at inaayon ang bawat track sa 2352-byte CD frame.",
        "Bawat segundo ng Red Book audio ay gumagamit ng eksaktong 75 sector (176,400 bytes/sec), hanggang ~74–80 minuto sa karaniwang CD-R."
    ),
    ht(
        "supported_audio_formats",
        "Mga Suportadong Format ng Audio at Auto-Conversion",
        "Mag-import ng mga track na WAV, MP3, FLAC, OGG, M4A/AAC, AIFF, o WMA nang hindi na kailangang i-convert muna nang mano-mano.",
        "Sa Author habang aktibo ang Audio CD, i-tap ang Magdagdag ng Audio upang pumili ng file sa anumang suportadong format.",
        "Awtomatikong dini-decode ng DiscForge ang MP3, FLAC, OGG, M4A, AIFF, WMA, at hindi-44.1 kHz WAV gamit ang Android MediaExtractor/MediaCodec habang ginagawa.",
        "Pakinggan ang alinmang track o i-convert muna ang mga ito gamit ang mga custom filter sa Audio Converter Pro.",
        "Ang mga hindi-audio na sidecar (.lrc, .txt, .cdg) sa loob ng EXTRAS_DATA/CDG_LYRICS/ ay awtomatikong hindi isinasama sa listahan ng audio track."
    ),
    ht(
        "track_reordering_pregap_flags",
        "Pag-aayos ng Track, Index 00 Pregap at Mga Subcode Flag",
        "Kontrolin ang pagkakasunod-sunod ng track, 2-segundong katahimikang pregap, Pre-Emphasis (PRE), Copy Permitted (DCP), at 4CH flag.",
        "Gamitin ang mga button sa paglipat ng track sa Audio CD mode upang ayusin ang Tracks 01..99 nang malinis.",
        "I-tap ang Metadata ng Track / CD+G sa alinmang track row upang itakda ang Index 00 pregap pause frames (150 frames = 2.00 segundo).",
        "I-toggle ang opsyonal na CUE subcode flags (PRE, DCP, 4CH) na isinusulat sa parehong .CUE/.TOC sheet at Q-channel subcode bits.",
        "Huwag baguhin ang pregap ng Track 01 maliban kung kailangan; awtomatikong inaasikaso ng pamantayan ng CUE/CHD ang 2-segundong lead-in ng Track 01."
    ),
    ht(
        "cd_text_metadata",
        "Pag-edit ng CD-TEXT Metadata (Album, Performer, ISRC)",
        "Maglagay ng pamagat ng album, artist, manunulat ng kanta, at ISRC code sa mga CUE sheet at CDRDAO TOC file.",
        "I-tap ang Album at Subcodes sa toolbar ng Author Audio CD upang i-set ang Pamagat ng Album, Performer ng Album, Songwriter, at UPC/EAN.",
        "Buksan ang metadata ng bawat track upang maglagay ng indibidwal na Pamagat, Performer, at 12-character ISRC code.",
        "Naglalabas ang DiscForge ng mga tamang direktibang TITLE, PERFORMER, CATALOG, at ISRC sa iyong mga .CUE at .TOC descriptor.",
        "Awtomatikong lumalabas ang mga pamagat ng CD-TEXT sa mga compatible na car stereo, standalone CD player, at media player tulad ng foobar2000 o VLC."
    ),
    ht(
        "cdg_lyrics_editor_import",
        "CD+G Graphics Lyrics Editor (Pag-import ng .lrc at .txt)",
        "Gumawa ng karaoke graphics mula sa mga timestamped .lrc lyrics o plain .txt na linya sa loob mismo ng bawat audio track.",
        "I-tap ang icon ng Lyrics / CD+G sa alinmang audio track sa Author workspace upang buksan ang CD+G Graphics Lyrics Studio.",
        "I-paste ang lyrics o i-tap ang I-import ang .LRC / .TXT upang mag-load ng umiiral na lyric file mula sa storage.",
        "Para sa mga plain .txt file na walang timestamp, pantay na hinahati ng DiscForge ang mga linya sa tagal ng kanta, o maaari mong ayusin ang [mm:ss.xx] nang mano-mano.",
        "Ang pag-on ng CD+G Lyrics sa isang track ay awtomatikong nagpapagana ng Red Book R-W subchannel graphics at naka-sync na .cdg/.lrc/.txt sa EXTRAS_DATA/CDG_LYRICS/."
    ),
    ht(
        "cdg_palettes_preview",
        "Pag-customize ng Mga Palette ng CD+G, Border at Live Preview",
        "I-preview nang real time ang 300x216 karaoke graphics frame at pumili ng color palette bago bumuo ng disc.",
        "Sa loob ng CD+G Lyrics Studio dialog, pumili ng scheme ng kulay (Classic Blue, Midnight Neon, Amber Retro, Emerald, o Crimson).",
        "Gamitin ang timestamp scrubber o Play Preview upang suriin ang mga 12x6-pixel tile graphics sa anumang punto ng kanta.",
        "Mag-export ng standalone .CDG o .LRC file anumang oras gamit ang mga export button ng dialog.",
        "Inuulit ng DiscForge ang Load Color Table at Border Preset pagkatapos ng lead-in at bawat ~3 segundo upang hindi makaligtaan ng mga emulator ang kulay."
    ),
    ht(
        "rw_raw_subchannels",
        "Naka-embed na RW_RAW Subchannel (2448-Byte BIN at CHD)",
        "Unawain kung paano isinasama ang Red Book P-W 96-byte subcodes sa mga napapatugtog na CD+G BIN/CUE, TOC/BIN, at CHD disc.",
        "Kapag may isa o higit pang track na may CD+G lyrics, piliin ang format na BIN/CUE, TOC/BIN, o MAME CHD.",
        "Ini-encode ng DiscForge ang 96-byte P-W subchannels bawat sector gamit ang IEC 60908 P-Q parity Reed-Solomon GF(64), 8-pack interleaving, at CRC-16 Q-channel timecode.",
        "Minamarkahan ng .CUE sheet ang mga CD+G track bilang TRACK xx CDG (2448 bytes/sector) habang ang plain audio ay TRACK xx AUDIO (2352 bytes/sector).",
        "I-load ang nabuong .CUE o .CHD sa Sega Saturn, CD-i, RetroArch (Beetle Saturn / Mednafen), o VLC na may suporta sa CD+G upang makita ang lyrics."
    ),
    ht(
        "enhanced_cd_extra_session2",
        "Enhanced CD-Extra Session 2 at EXTRAS_DATA/CDG_LYRICS",
        "Maghatid ng mga lyric file na nababasa ng computer at bonus extras sa Session 2 kasabay ng Red Book audio tracks.",
        "Gamitin ang template na Audio CD (CD-DA) Enhanced o i-on ang Enhanced CD-Extra (Session 2) sa loob ng Album at Subcodes.",
        "Ilagay ang anumang bonus computer file sa EXTRAS_DATA/; ang mga nabuong .cdg, .lrc, at .txt file ay awtomatikong nagsi-sync sa EXTRAS_DATA/CDG_LYRICS/.",
        "Habang binubuo, nagdaragdag ang DiscForge ng 150-sector post-gap at nagsusulat ng malinis na Mode 1 ISO 9660 + Joliet Session 2 track nang walang nadodobleng file.",
        "Kapag binuksan ang Enhanced CD BIN/CUE sa DiscForge Explorer, maaari mong i-play/rip ang Session 1 audio at i-browse/extract ang Session 2 CDG_LYRICS."
    ),
    ht(
        "mixed_mode_audio_data",
        "Layout ng Mixed-Mode Audio / Data CD (Track 01 + Audio)",
        "Pagsamahin ang PC/Mac data filesystem sa Track 01 at ang mga napapatugtog na Red Book music track sa Tracks 02..N.",
        "Piliin ang template na Audio / Data CD Project sa tab na Mga Template.",
        "Ilagay ang mga file ng PC game, manual, o installer sa DATA/ (isusulat bilang Track 01 Mode 1/2352) at mga music file sa AUDIO_TRACKS/ (Tracks 02..N).",
        "Gawin bilang BIN/CUE, TOC/BIN, o CHD upang makita ng mga emulator at retro PC ang parehong data disc at CD soundtrack.",
        "Iba ang Mixed-Mode CD sa Enhanced CD-Extra: inilalagay ng Mixed-Mode ang Data sa Track 01 muna, samantalang ang CD-Extra ay Audio muna at Data sa Session 2."
    ),
    ht(
        "vcd_2_0_authoring",
        "Istruktura ng Video CD (VCD 2.0) at Starter Archive",
        "Gumawa ng mga White Book Video CD 2.0 BIN/CUE disc na may kumpletong folder ng VCD/, MPEGAV/, EXT/, at CDI/.",
        "Piliin ang Video CD (VCD 2.0) sa tab na Mga Template upang i-load ang naka-bundle na starter folder tree.",
        "I-import ang iyong mga MPEG-1 (.mpg, .mpeg, .dat) stream sa MPEGAV/ o SEGMENT/.",
        "Gumagawa ang DiscForge ng INFO.VCD at ENTRIES.VCD control tables at naglalabas ng Mode 2/XA 2352-byte BIN+CUE sectors.",
        "Para sa mahigpit na VCD hardware player, i-encode ang MPEG-1 video sa 352x240 (NTSC) o 352x288 (PAL) na may 44.1 kHz MP2 stereo audio."
    ),
    ht(
        "svcd_authoring",
        "Paggawa ng Super Video CD (SVCD / MPEG2) Mode 2 XA",
        "Maghanda ng mga layout ng Super Video CD na may mga folder ng SVCD/, MPEG2/, EXT/, at SEGMENT/ sa format na Mode 2 Form 2.",
        "Ilapat ang template na Super Video CD / Super Audio CD mula sa Mga Template.",
        "I-import ang mga MPEG-2 program stream (.mpg, .mpeg, .m2v, .dat) sa MPEG2/ at mga still menu sa SEGMENT/.",
        "I-export bilang BIN/CUE o CDRDAO TOC/BIN gamit ang Mode 2 Form 2 (2324-byte user payload sa loob ng 2352-byte raw frame).",
        "Panatilihing naka-enable ang ISO 9660 Level 1 sa mga SVCD at VCD build upang mabilis na mahanap ng mga standalone player ang control files."
    ),
    ht(
        "dvd_video_bridge",
        "DVD-Video (VIDEO_TS / AUDIO_TS) at UDF 1.02 Bridge",
        "I-package ang mga IFO, BUP, at VOB file ng DVD-Video sa sumusunod sa pamantayang UDF 1.02 + ISO 9660 Bridge ISO.",
        "Piliin ang template na DVD-Video sa Mga Template upang gawin ang mga folder na VIDEO_TS/ at AUDIO_TS/.",
        "I-import ang iyong mga file na VIDEO_TS.IFO, VIDEO_TS.BUP, VTS_01_0.IFO, at VTS_01_x.VOB sa VIDEO_TS/.",
        "Panatilihing nakapili ang UDF Bridge (UDF 1.02 + ISO 9660) at itakda ang kapasidad sa DVD-5 (4.7 GB) o DVD-9 (8.5 GB) bago gumawa ng .ISO.",
        "Nangangailangan ang mga DVD-Video player ng malalaking titik na pangalan sa VIDEO_TS/ at UDF 1.02 Revision 0x0102 para sa set-top compatibility."
    ),
    ht(
        "bluray_udf_250",
        "Blu-ray BD-R (UDF 2.50 Extended File Entries)",
        "Bumuo ng 25 GB+ na high-capacity BD-R data o BDMV backup disc gamit ang mga UDF 2.50 metadata partition.",
        "Piliin ang Blu-ray Data Disc mula sa tab na Mga Template (naka-configure para sa 25 GB BD-R at UDF 2.50).",
        "Idagdag ang iyong mga archive, disk backup, o BDMV/CERTIFICATE folder nang direkta sa ROOT.",
        "Kung kailangan mo ng >25 GB, i-adjust ang mga sector sa screen ng Kapasidad bago gumawa ng iyong .ISO image.",
        "Nagsusulat ang DiscForge ng tunay na ECMA-167 Extended File Entries (Tag 266) at Metadata Partition Mirrors para sa UDF 2.50/2.60."
    ),
    ht(
        "hddvd_authoring",
        "Paggawa ng HD-DVD (HVDVD_TS at ADV_OBJ)",
        "Gumawa ng 15 GB single-layer o 30 GB dual-layer HD-DVD UDF 2.50 disc image nang malinis.",
        "Piliin ang HD-DVD Data / Video Disc sa Mga Template upang buuin ang mga folder na HVDVD_TS/ at ADV_OBJ/.",
        "Ilagay ang mga .EVO, .IFO, at .BUP media file sa HVDVD_TS/ at mga interactive XML/manifest file sa ADV_OBJ/.",
        "Piliin ang HD-DVD 15 GB o HD-DVD 30 GB sa Kapasidad bago isulat ang iyong .ISO.",
        "Gumagamit ang HD-DVD ng UDF 2.50 tulad ng Blu-ray; awtomatikong inilalapat ng DiscForge ang UDF Revision 0x0250 kapag ginamit ang template na ito."
    ),
    ht(
        "sector_modes_explained",
        "Mode 1 (2048 B) vs Mode 2 Form 1 at Form 2 (2324 B)",
        "Unawain ang physical sector framing, sync headers, EDC/ECC error correction, at laki ng payload.",
        "Gamitin ang Mode 1 (2048 B) para sa mga karaniwang data CD, DVD, at Blu-ray .ISO image na may kumpletong proteksyong EDC/ECC.",
        "Gamitin ang Mode 2 Form 1 (2048 B sa loob ng 2352 B raw frames) para sa mga CD-ROM XA data track.",
        "Gamitin ang Mode 2 Form 2 (2324 B sa loob ng 2352 B raw frames) para sa VCD/SVCD video stream kung saan pinipili ang dagdag na bandwidth kaysa ECC.",
        "Kapag nag-e-export ng raw 2352-byte containers (BIN/CUE, CCD, MDF, CHD), kinakalkula ng DiscForge ang 12-byte sync headers, MSF address, at Reed-Solomon P/Q ECC."
    ),
    ht(
        "cue_sheet_editing",
        "Direktang Pag-edit ng CUE Sheet at Custom Track Layout",
        "Suriin at mano-manong i-edit ang nabuong .CUE descriptor bago isulat ang BIN/CUE optical image.",
        "Itakda ang Format ng Output sa BIN/CUE sa Author -> Boot at Output, saka i-tap ang I-edit ang .CUE.",
        "Suriin ang mga linyang FILE, TRACK (AUDIO / CDG / MODE1/2352 / MODE2/2352), FLAGS, INDEX 00/01, at CD-TEXT.",
        "I-save ang mga custom na edit upang palitan ang auto-generated na CUE sheet, o i-tap ang I-reset upang buuin muli mula sa workspace.",
        "Kahit i-customize mo ang mga komento o pamagat sa CUE, panatilihing tugma ang mga numero ng TRACK at FILE sa iyong mga track sa workspace."
    ),
    ht(
        "iso_vs_img_formats",
        "Karaniwang ISO (.iso) kumpara sa Raw Optical Image (.img)",
        "Alamin kung kailan dapat mag-export ng unibersal na 2048-byte .ISO laban sa raw sector .IMG dump.",
        "Panatilihin ang Format ng Output sa Karaniwang ISO (.iso) para sa data CD, bootable installer, DVD-Video, HD-DVD, at Blu-ray image.",
        "Piliin ang Raw Optical IMG (.img) kapag ang lumang burner o VM utility ay partikular na humihingi ng .img extension.",
        "Tandaan na ang mga proyektong Audio CD at Mode 2/XA ay nangangailangan ng multi-track raw container tulad ng BIN/CUE, TOC/BIN, o CHD.",
        "Palaging gumagamit ng 2048-byte logical sectors ang mga .ISO image at hindi maaaring maglaman ng Red Book audio track o Mode 2 Form 2 stream."
    ),
    ht(
        "bin_cue_multitrack",
        "BIN/CUE Multi-Track at Multi-BIN Cue Sheets",
        "Unawain ang single-BIN at multi-BIN CUE sheets sa Audio CD, Mixed-Mode, at CD-Extra disc.",
        "Sa Author -> Boot at Output, piliin ang BIN / CUE (.bin + .cue) at i-save ang parehong .bin image at kasamang .cue file kapag hiningi.",
        "Panatilihin ang dalawang file sa parehong folder na may magkaparehong pangalan upang awtomatikong mahanap ng emulator ang FILE reference.",
        "Kapag nagbubukas ng third-party multi-BIN CUE sheet (Track 1.bin, Track 2.bin) sa Explorer o Converter, gamitin ang Auto-Match Folder o Locate BIN.",
        "Para sa Enhanced Audio CD na may CD+G, isinusulat ng DiscForge ang 2448-byte CDG track at 2352-byte Session 2 Mode 1 track sa iisang .bin file."
    ),
    ht(
        "ccd_toc_formats",
        "Mga Format na CloneCD (CCD/BIN) at Cdrdao (TOC/BIN)",
        "Gumawa at mag-convert ng mga optical image gamit ang CloneCD .ccd control file o cdrdao .toc descriptor.",
        "Piliin ang CCD / BIN o TOC / BIN sa Author -> Boot at Output o sa CDs Converter.",
        "Pinagpapares ng CCD/BIN ang raw 2352-byte sector image at structured [Entry] TOC table na tugma sa CloneCD at retro emulator.",
        "Naglalabas ang TOC/BIN ng cdrdao-compatible TRACK AUDIO / RW_RAW, CD_TEXT, PREGAP, at DATAFILE offset (may 2448-byte CD+G stride).",
        "Mainam ang TOC/BIN para sa Linux cdrdao burning workflow at maayos na pinananatili ang CD-TEXT at CD+G RW_RAW subchannels."
    ),
    ht(
        "mdf_nrg_containers",
        "Mga Container ng Alcohol 120% (MDF/MDS) at Nero (.nrg)",
        "Gumamit ng mga pares ng descriptor ng Alcohol 120% at single-file Nero DAO/TAO (.nrg) disc container.",
        "Piliin ang MDF / MDS (.mdf + .mds) kapag mas pinipili ng archiving tool o emulator ang descriptor ng Alcohol 120%.",
        "Piliin ang Nero Image (.nrg) upang ibalot ang ISO/UDF data track kasama ang NER5 footer at DAOI/ETNF session table sa iisang file.",
        "Gamitin ang CDs Converter upang i-unpack o i-convert ang umiiral na .nrg o .mdf/.mds sa karaniwang .iso o .chd.",
        "Inilalagay ng Nero .nrg ang mga session descriptor sa dulo ng file gamit ang NER5 signature upang mabasa pa rin ng ISO 9660 ang sector 0–15."
    ),
    ht(
        "cso_and_chd_archives",
        "Paggawa ng Compressed ISO (.cso) at MAME CHD (.chd)",
        "Makatipid ng gigabytes ng storage sa pamamagitan ng lossless compression ng image sa .CSO o MAME .CHD v4/v5.",
        "Piliin ang Compressed ISO (.cso) para sa mga karaniwang 2048-byte ISO archive na may zlib block compression.",
        "Piliin ang MAME CHD (.chd) para sa CD-ROM, Audio CD, CD+G, Mixed-Mode, o DVD image na may CHT2/CHGD track metadata.",
        "Buksan muli ang .CSO o .CHD file sa Explorer o CDs Converter anumang oras upang tingnan ang files, mag-rip ng audio, o i-decompress pabalik sa .ISO/.BIN.",
        "Katutubong hinahawakan ng CHD v5 codec ng DiscForge ang 2448-byte CD+G subchannel frames at naglalagay ng SUBTYPE:RW_RAW tag para sa Beetle Saturn at RetroArch."
    ),
    ht(
        "cds_image_converter_overview",
        "Pangkalahatang-ideya ng CDs Image Converter at Transcoding",
        "Mag-convert sa pagitan ng mga format ng container o buuin muli ang mga filesystem sa umiiral na disc image.",
        "Buksan ang CDs Converter mula sa Home screen at pumili ng source image (.iso, .bin, .img, .nrg, .cso, .chd, .mdf).",
        "Para sa mga raw .BIN/.MDF image, opsyonal na ikabit ang kasamang .CUE, .CCD, .TOC, o .MDS sheet upang matukoy nang tama ang multi-track geometry.",
        "Pumili ng target container o filesystem conversion mode, ayusin ang compression options, at i-tap ang I-convert.",
        "Maaari mong agad na suriin ang source image o na-convert na output sa Explorer sa isang tap mula mismo sa Converter screen."
    ),
    ht(
        "converting_iso_bin_chd_fs",
        "Pag-convert sa Pagitan ng ISO, BIN/CUE, CHD, CSO at Filesystems",
        "I-upgrade ang ISO 9660 image sa Joliet, Rock Ridge, o UDF, o i-repack ang raw BIN/CUE sa iisang CHD file.",
        "Mag-load ng .ISO sa CDs Converter at piliin ang Target Mode: ISO+Joliet, ISO+Rock Ridge, UDF, o ISO+UDF Bridge upang buuin muli ang filesystem.",
        "Mag-load ng multi-track .BIN + .CUE at piliin ang CHD (.chd) upang i-archive ang lahat ng audio at data track nang naka-compress.",
        "Piliin ang ISO (.iso) sa alinmang single-track Mode 1/2048 o Mode 2 Form 1 image upang alisin nang malinis ang 2352-byte sync/ECC headers.",
        "Hindi maaaring gawing .ISO ang mga Audio CD at multi-track disc; gamitin ang CHD, BIN/CUE, CCD/BIN, o TOC/BIN upang mapanatili ang lahat ng track."
    ),
    ht(
        "post_write_verification_checksums",
        "Post-Write Integrity Verification at Hash Checksums",
        "Tiyaking may wastong Primary Volume Descriptor, El Torito catalog, at eksaktong hash ang nabuong optical image.",
        "I-enable ang Suriin ang Integridad Pagkatapos Gawin sa Settings upang awtomatikong mag-check ng istraktura pagkatapos mag-build.",
        "Pagkatapos gumawa ng .ISO o UDF image, i-tap ang Pag-verify ng Checksum sa completion banner o Disc Details card.",
        "Ihambing ang nakalkulang MD5 at SHA-256 digest sa opisyal na release hash o ibahagi ito para sa archive verification.",
        "Ini-stream ng MD5 at SHA-256 hashing ang mga file sa 1 MB chunks, kaya mabilis at hindi nagka-crash kahit sa 4.7 GB+ DVD images."
    ),
    ht(
        "opening_browsing_images",
        "Pagbubukas at Pag-browse ng Mga Umiiral na Optical Image",
        "Suriin ang nilalaman ng ISO 9660, Joliet, Rock Ridge, UDF, CSO, NRG, CHD, BIN/CUE, at MDF/MDS nang hindi muna nag-e-extract.",
        "Buksan ang tab na Explorer at i-tap ang Buksan ang Image (o Buksan ang .CUE para sa .cue/.ccd/.toc/.mds descriptor sheets).",
        "Awtomatikong binabasa ng DiscForge ang mga volume descriptor, file tree, timestamp, LBA extent, at audio track.",
        "I-tap ang alinmang folder upang tingnan ang laman, o i-tap ang I-edit sa Author upang i-import ang buong tree sa authoring workspace.",
        "Maaari ka ring magbukas ng .ISO/.CUE file direkta mula sa mga file manager ng Android gamit ang 'Open with DiscForge'."
    ),
    ht(
        "extracting_files_folders_zip",
        "Pag-extract ng Isang File, Folder at ZIP Archive",
        "I-unpack ang mga indibidwal na item, piniling multi-file set, buong folder, o buong disc bilang malinis na folder o .ZIP archive.",
        "I-tap ang alinmang file row sa Explorer upang direktang kunin ang file na iyon gamit ang save picker ng Android.",
        "Gamitin ang Select mode upang lagyan ng check ang maraming file/folder at i-tap ang I-extract ang Napili o I-extract .ZIP.",
        "I-tap ang I-extract Lahat upang ilabas ang buong filesystem sa alinmang SAF folder sa internal storage o SD card.",
        "Lahat ng mahabang extraction ay may live progress at Cancel button upang manatili kang may kontrol sa malalaking unzip."
    ),
    ht(
        "mounting_multifile_cue_bin",
        "Sabay na Pag-mount ng Multi-File CUE + BIN Sets",
        "Madaling ikabit ang nakahiwalay na Redump o Track-01/Track-02 .BIN file sa kanilang .CUE sheet sa Android SAF.",
        "I-tap ang Buksan ang .CUE sa Explorer at piliin ang iyong .cue sheet.",
        "Kung tumutukoy ang CUE sa isa o higit pang panlabas na .bin file, i-tap ang Auto-Match Folder at piliin ang folder na naglalaman ng mga BIN file.",
        "Bilang alternatibo, i-tap ang Locate BIN sa isang track o Locate Multi-BINs upang piliin lahat ng track file nang sabay-sabay.",
        "Pinagpapares ng Auto-Match Folder ang bawat entry ng FILE \"...\" nang hindi sensitibo sa laki ng titik—kahit sa mga disc na may 40+ split audio track BIN."
    ),
    ht(
        "audio_cd_playback_preview",
        "Audio CD Track Preview at Mga Kontrol sa Playback",
        "Pakinggan ang mga Red Book PCM track sa loob ng BIN/CUE, CHD, TOC/BIN, at CCD/BIN image bago mag-rip.",
        "Buksan ang alinmang Audio CD o Mixed-Mode disc sa Explorer upang makita ang seksyon ng Mga Audio CD Track.",
        "I-tap ang Play sa alinmang track row upang i-stream nang direkta ang raw 44.1 kHz 16-bit PCM sa Android AudioTrack.",
        "Awtomatikong tinatanggal ng DiscForge ang 96-byte CD+G RW_RAW subchannels sa 2448-byte track upang manatiling malinaw ang tunog.",
        "Kapag binubuksan ang Enhanced CD-Extra disc, parehong malinaw na lalabas sa Explorer ang Session 1 audio tracks at Session 2 ISO/Joliet files."
    ),
    ht(
        "ripping_audio_cds",
        "Pag-rip ng Audio CD patungong WAV, FLAC, MP3, OGG at M3U",
        "Mag-extract ng lossless o compressed na mga track ng musika kasama ang opsyonal na M3U playlist mula sa naka-mount na Audio CD.",
        "Sa panel ng Audio CD Tracks ng Explorer, i-tap ang Rip sa isang track o pumili ng maraming track para sa batch-rip.",
        "Piliin ang WAV (16-bit PCM), FLAC (lossless), MP3, o OGG Vorbis, at opsyonal na i-on ang Isama ang M3U Playlist.",
        "Pumili ng destinasyong folder (o ZIP archive) upang i-save ang mga malinis na pinangalanan at naka-tag na track file.",
        "Ang mga track na may CD+G RW_RAW ay awtomatikong inaalis ang subchannel bytes habang niri-rip upang walang static noise ang iyong WAV/FLAC/MP3."
    ),
    ht(
        "disc_details_checksum_dialog",
        "Mga Detalye ng Disc at Checksum Dialog (MD5 / SHA-256)",
        "Suriin ang mga volume descriptor, track map, boot metadata, at kalkulahin ang mga hash na MD5 at SHA-256.",
        "Buksan ang Mga Detalye ng Disc mula sa Home tool grid o Explorer toolbar upang makita ang filesystems, PVD timestamp, block size, at track table.",
        "I-tap ang Checksums (MD5 / SHA-256) sa Dashboard Disc Details card o sa loob ng screen ng Mga Detalye ng Disc.",
        "Kopyahin ang alinmang digest sa iyong clipboard upang i-verify ang integridad ng mga ISO at UDF image.",
        "Pagkatapos na pagkatapos gumawa ng bagong ISO o UDF image, maaari mong buksan agad ang MD5 & SHA-256 dialog mula sa summary card ng Dashboard."
    ),
    ht(
        "discutils_partition_inspector",
        "DiscUtils Disk Inspector at Partition Table Viewer",
        "Suriin ang MBR, GPT, VHD fixed-disk footer, VMDK header, at mga lagda ng FAT/NTFS/ext4/ISO.",
        "Ilunsad ang DiscUtils mula sa Home Tools grid at magbukas ng anumang raw .IMG, .VHD, .VMDK, .BIN, o .ISO file.",
        "Suriin ang natukoy na uri ng container, geometry ng CHS/LBA, partition table entry (MBR/GPT), at mga filesystem.",
        "I-export ang 512-byte Sector 0 boot sector nang direkta para sa inspeksyon ng bootloader o pagsusuri sa pag-recover.",
        "Awtomatikong natutukoy ng DiscUtils ang mga Microsoft Connectix VHD footer at ipinapakita ang virtual cylinder/head/sector geometry at partition LBA."
    ),
    ht(
        "discutils_hex_vhd_converter",
        "Hex Sector Inspector at Fixed VHD <-> Raw IMG Tools",
        "Mag-browse ng raw 512-byte sectors sa hex+ASCII at mag-convert sa pagitan ng Raw IMG at Virtual PC Fixed VHD.",
        "Sa loob ng DiscUtils, maglagay ng alinmang LBA sector number (o gumamit ng Nakaraan/Susunod) upang tingnan ang raw hex at ASCII dump.",
        "I-tap ang I-convert IMG -> Fixed VHD upang magdagdag ng wastong Connectix 512-byte footer na may checksum para sa Hyper-V, VirtualBox, o QEMU.",
        "I-tap ang I-convert VHD -> Raw IMG upang alisin ang VHD footer at gawing malinis na raw disk image.",
        "Tingnan ang huling bytes na 55 AA ng Sector 0 sa hex viewer upang masuri kung may valid na x86 boot signature ang disk o floppy image."
    ),
    ht(
        "audio_converter_pro_overview",
        "Pangkalahatang-ideya ng Audio Converter Pro at Live Preview",
        "Suriin ang metadata ng audio stream, pakinggan ang playback nang may seek scrubbing, at maghanda ng malinis na audio.",
        "Buksan ang Audio Converter Pro mula sa Home Tools grid at i-tap ang Pumili ng Audio File para sa MP3, WAV, FLAC, OGG, M4A, AIFF, o WMA.",
        "Tingnan agad ang natukoy na codec, channel, sample rate, tagal, at tinatayang laki ng output file.",
        "Pindutin ang Play upang pakinggan ang iyong source audio gamit ang real-time seek slider bago mag-export.",
        "Gumagana ang preview playback kahit sa RAW PCM o bihirang WAV encoding dahil dini-decode ng DiscForge patungong PCM para sa maaasahang playback."
    ),
    ht(
        "audio_pro_formats",
        "Pag-transcode sa MP3, M4A, OGG, FLAC, WAV at Raw PCM",
        "Mag-convert ng mga audio file offline patungo sa anim na sikat na lossless at lossy format gamit ang purong Kotlin at hardware codec.",
        "Piliin ang iyong Output Format pill sa Audio Converter Pro: WAV (16-bit/24-bit), FLAC, MP3, M4A (AAC), OGG (Vorbis), o RAW PCM.",
        "Magpalit sa pagitan ng Stereo o Mono channel output at suriin ang card ng tinatayang laki ng file.",
        "I-tap ang I-convert at I-save upang i-stream ang na-transcode na file sa anumang lokasyon sa SAF.",
        "Ang WAV 16-bit sa 44,100 Hz Stereo ay eksaktong tugma sa Red Book CD-DA; nagbibigay naman ang FLAC ng lossless archiving sa kalahating laki."
    ),
    ht(
        "audio_pro_sample_rate_bitrate",
        "Pag-customize ng Sample Rate (Lahat ng Format) at Bitrate",
        "Itakda ang eksaktong sample rate mula 8 kHz hanggang 96 kHz sa lahat ng format, pati custom kbps bitrate para sa MP3, M4A at OGG.",
        "Pumili ng Target Sample Rate preset (hal. 22,050 Hz, 44,100 Hz, 48,000 Hz, 88,200 Hz, 96,000 Hz) o maglagay ng custom Hz rate para sa kahit anong format.",
        "Kapag nakapili ang MP3, M4A, o OGG, ayusin ang custom Bitrate selector (64 kbps hanggang 320 kbps).",
        "Ang mga lossless format (WAV, FLAC, RAW PCM) ay nananatiling bit-exact nang walang lossy bitrate compression.",
        "Kung naghahanda ng file para sa CD-DA Audio authoring, mag-convert sa 44,100 Hz Stereo upang maiwasan ang dagdag na resampling habang ginagawa ang disc."
    ),
    ht(
        "send_audio_pro_to_cd",
        "Direktang Pagpapadala ng Track mula Audio Pro patungong Audio CD",
        "Ipadala nang direkta ang inihanda o na-convert na audio file sa iyong aktibong proyekto ng Audio CD.",
        "Kapag nakapag-load o nakapag-convert na ng audio file sa Audio Converter Pro, i-tap ang Idagdag sa Audio CD Project.",
        "Awtomatikong ililipat ng DiscForge ang iyong workspace sa Audio CD mode (kung kinakailangan) at idaragdag ang track.",
        "Buksan ang Lyrics / CD+G sa bagong dagdag na track upang maglagay ng .lrc o .txt karaoke lyrics.",
        "Ang paggamit ng Idagdag sa Audio CD ay nagpapanatili ng iyong orihinal na pahintulot sa SAF nang hindi gumagawa ng mga dobleng kopya."
    ),
    ht(
        "capacity_calculator_tool",
        "Calculator Capacity at Paghahambing ng Media Preset",
        "Kalkulahin ang paggamit ng disc sa CD-R, Mini CD, DVD-5/9, HD-DVD, at Blu-ray media bago gumawa.",
        "Ilunsad ang Calculator Capacity mula sa Home Tools grid upang ihambing ang payload ng proyekto sa mga limitasyon ng optical media.",
        "Magpalipat-lipat sa mga preset ng CD (650/700 MB), DVD (4.7/8.5 GB), HD-DVD (15/30 GB), at BD-R (25 GB) upang mahanap ang pinakamaliit na kasya.",
        "I-tap ang Ilapat ang Preset sa Proyekto upang kopyahin nang direkta ang napiling kapasidad ng media sa iyong aktibong workspace.",
        "Awtomatikong isinasaalang-alang ng calculator ang overhead ng ISO 9660/Joliet/UDF filesystem at tagal ng Red Book 75-sector/sec audio."
    ),
    ht(
        "custom_sectors_overburn_compression",
        "Custom Sectors, Overburn Margin at Compression Estimator",
        "Magtakda ng eksaktong bilang ng custom sector, suriin ang kaligtasan sa overburn, at tantiyahin ang laki ng .CSO o .CHD.",
        "Buksan ang Mga Setting ng Kapasidad (o Calculator Capacity) at piliin ang Custom preset upang maglagay ng eksaktong sectors o target na MB/GB.",
        "I-toggle ang Full Capacity Padding kung kailangan ng emulator o burning tool ang disc na may padding hanggang buong haba ng media.",
        "Tingnan ang Compression Estimator sa Kapasidad/Converter upang makita ang posibleng matitipid na espasyo para sa .CSO at .CHD.",
        "Ang karaniwang 700 MB CD-R media ay may 360,000 sectors (80 minutong audio); ang paglagpas hanggang ~369,000 sectors ay sakop ng 82-minute overburn."
    ),
    ht(
        "floppy_disk_creator",
        "Floppy Disk Creator (1.44 MB / 2.88 MB / 1.2 MB FAT12)",
        "Gumawa ng mga tunay na FAT12 floppy .IMG file na may opsyonal na DOS boot sector stub para sa mga VM o El Torito booting.",
        "Buksan ang Floppy Creator mula sa Home Tools grid at piliin ang 1.44 MB (3.5\" HD), 2.88 MB (3.5\" ED), o 1.2 MB (5.25\" HD).",
        "Idagdag ang iyong mga DOS utility, driver, o BIOS flasher at i-customize ang 11-char Volume Label at 8-char OEM Name.",
        "I-tap ang I-export Floppy .IMG upang i-save nang hiwalay, o Ikabit sa El Torito Boot upang isama ito sa isang bootable CD/DVD.",
        "I-enable ang built-in na Boot Sector Stub kapag gumagawa ng bootable floppy disk upang kilalanin ng BIOS ang BPB geometry at 55 AA signature bytes."
    ),
    ht(
        "themes_blur_dynamic_languages",
        "Mga Tema, Translucent Blur, Dynamic Color at 26+ na Wika",
        "I-personalize ang hitsura ng DiscForge gamit ang Light/Dark/System theme, Material 3 Dynamic Color, at 26+ na wika.",
        "Buksan ang tab na Settings at piliin ang tema ng Sistema, Maliwanag, o Madilim (na may malinaw na puting teksto sa Madilim na ibabaw).",
        "I-toggle ang Dynamic Color Matching sa Android 12+ upang itugma ang mga kulay sa iyong wallpaper habang pinananatiling makinis ang translucent blur.",
        "I-tap ang Wika ng App at maghanap sa 26+ suportadong wika kabilang ang Filipino, English, Indonesian, Japanese, Arabic (RTL), French, German, at marami pa.",
        "Awtomatikong binabaliktad ng mga wikang Right-to-Left (RTL) tulad ng Arabic ang mga icon sa pag-navigate, breadcrumb, at layout sa buong app."
    )
)

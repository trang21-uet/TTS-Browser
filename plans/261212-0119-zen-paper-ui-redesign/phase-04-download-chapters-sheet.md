# Phase 4 — Sheet Tải chương

## Context
- DESIGN.md → Tải xuống → Sheet Tải chương.
- Code: [DownloadChaptersDialog.kt](../../app/src/main/java/com/trangnx/ttsbrowser/ui/library/DownloadChaptersDialog.kt) (`AlertDialog` + `FilterChip` số cố định + ô số), [DownloadVoicePicker.kt](../../app/src/main/java/com/trangnx/ttsbrowser/ui/library/DownloadVoicePicker.kt) (chip giọng), `download/ChapterDownloader.MAX_CHAPTERS`.
- Phụ thuộc phase 1 (`MenuField`).

## Overview
Priority trung bình. Đổi dialog thành bottom sheet, bỏ chip số, chọn giọng bằng `MenuField`. Version: PATCH (cùng khả năng, giao diện khác).

## Requirements
- `ModalBottomSheet` shape `large` hai góc trên.
- Dòng đầu: "<tên truyện> · bắt đầu từ Ch. N".
- Ô nhập số chương: bàn phím số, rộng 120 dp, viền 2 dp `primary` khi focus; gợi ý "chương, từ 1 đến 500, đi lần lượt theo link Chương sau" (500 lấy từ `MAX_CHAPTERS`). Không có chip số.
- Câu "N chương đã tải sẵn sẽ không tải lại" khi có.
- `MenuField` "Tạo sẵn audio bằng giọng": nhóm Không tạo audio ("Chỉ tải chữ") / Edge TTS / VieNeu (giọng clone có nhãn "Giọng clone"). Mặc định = lựa chọn lần trước (giữ cách lưu hiện tại).
- Primary "Tải N chương" rộng hết hàng, N theo ô nhập; ô trống/không hợp lệ → nút tắt + lỗi nói rõ.
- `imePadding` để bàn phím không che nút.

## Related code files
- Thay: `ui/library/DownloadChaptersDialog.kt` → `DownloadChaptersSheet.kt` (đổi tên file, xóa file cũ).
- Thay: `ui/library/DownloadVoicePicker.kt` → hàm map danh sách giọng sang `MenuGroup` (`DownloadVoiceOptions.kt`).
- Sửa: `ui/common/AppTextField.kt` nếu cần tham số độ rộng/viền focus 2 dp (thêm vào component, không viết riêng); `ui/library/LibraryScreen.kt` (gọi sheet); `strings.xml`.

## Implementation steps
1. Map giọng → `MenuGroup`/`MenuOption` (thuần, unit test được: thứ tự nhóm, nhãn "Giọng clone").
2. Viết `DownloadChaptersSheet` theo spec, dùng lại logic validate số hiện có.
3. Thay chỗ gọi, xóa dialog và picker cũ.
4. DESIGN.md, changelog, version.

## Todo
- [ ] Map giọng sang nhóm menu + test
- [ ] `DownloadChaptersSheet`
- [ ] Thay chỗ gọi, xóa file cũ
- [ ] DESIGN.md, changelog, version

## Success criteria
- Nhập 0, 501, rỗng → nút tắt, có lỗi rõ ràng; nhập 12 → nút "Tải 12 chương".
- Không có VieNeu đã kết nối → nhóm VieNeu không hiện (hoặc hiện mục tắt kèm lý do — chọn một và ghi vào DESIGN.md).
- Bàn phím mở không che nút Primary.

## Risk
- `DropdownMenu` trong `ModalBottomSheet` có thể bị cắt khi sheet thấp → kiểm tra trên máy; nếu lỗi, dùng `ExposedDropdownMenuBox` trong `MenuField`.

## Security
Không có.

## Next
Không.

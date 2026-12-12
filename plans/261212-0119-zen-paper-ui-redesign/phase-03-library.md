# Phase 3 — Thư viện

## Context
- DESIGN.md → Thư viện.
- Code: [LibraryScreen.kt](../../app/src/main/java/com/trangnx/ttsbrowser/ui/library/LibraryScreen.kt) (227 dòng, có `DownloadProgressBar` dạng thanh, `EmptyState` một câu, dialog xóa `AlertDialog` chung chung), [BookCard.kt](../../app/src/main/java/com/trangnx/ttsbrowser/ui/library/BookCard.kt), [BookItems.kt](../../app/src/main/java/com/trangnx/ttsbrowser/ui/library/BookItems.kt), [LibraryViewModel.kt](../../app/src/main/java/com/trangnx/ttsbrowser/ui/library/LibraryViewModel.kt), [ProgressEntity.kt](../../app/src/main/java/com/trangnx/ttsbrowser/data/db/ProgressEntity.kt).

## Overview
Priority cao. Status: Done (0.18.0). Card tiến độ tải, thẻ Nghe tiếp, tiêu đề nhóm, lưới theo spec, trạng thái trống có hướng dẫn, dialog xóa nói rõ hậu quả. Version: MINOR (thẻ Nghe tiếp). Không đổi Room.

## Key insights
- `ProgressEntity` chỉ có `sentenceIndex`, không có tổng số câu. Không thêm cột: thẻ hiện "Câu x" (không có "/y"); sửa dòng này trong DESIGN.md cùng commit.
- Truyện gần nhất = `book ORDER BY updatedAt DESC` đầu tiên có progress (DAO đã sắp xếp vậy).

## Requirements
- Hàng tiêu đề: "Thư viện" Literata `headlineSmall`, nút Tải xuống, nút đổi lưới/danh sách.
- Card tiến độ tải (khi `DownloadState.Running`): nền `surfaceContainerLow`, hairline, spinner `primary` 24 dp, "Đang tải và tạo audio <tên>: 12/50" 1 dòng, thanh 3 dp, nút Secondary "Dừng"; chạm card mở màn Tải xuống. Không có voice → "Đang tải <tên>: 12/50".
- Thẻ Nghe tiếp: nền `secondaryContainer`, shape `medium`; bìa 84×112 dp trái; phải: nhãn "Nghe tiếp" `primary`, tên truyện Literata, "Ch. 476 · <tên chương>", "Câu x · 476/1200 chương", Primary "Đọc tiếp" (Primary duy nhất của tab). Chạm thẻ = Đọc tiếp.
- Tiêu đề nhóm "Tất cả truyện · N", rồi lưới 3 cột / danh sách. Bìa 3:4 bo `small`; nhãn tiến độ góc dưới trái nền `surface` mờ, shape `extraSmall`; tick `tertiary` góc trên trái khi có chương offline; menu góc trên phải; tên 2 dòng `titleSmall`.
- Trống: `EmptyState` + 3 bước đánh số + Primary "Mở trình duyệt" (chuyển tab Trình duyệt). Nếu `EmptyState` chưa nhận nội dung tùy ý thì thêm slot `content` vào component.
- Dialog xóa: tiêu đề nêu tên truyện; nội dung: mất vị trí đã lưu, N chương đã tải, X MB audio; trang web không bị ảnh hưởng. Text "Giữ lại", `Destructive` "Xóa truyện". Dung lượng tính ở ViewModel (IO), không trên main thread.
- Dialog tổng số chương: rà câu chữ theo DESIGN.md (gợi ý "Nhập một số lớn hơn 0", số tự tìm, "Để trống để dùng số này").

## Related code files
- Sửa: `ui/library/LibraryScreen.kt` → tách `LibraryHeader.kt`, `DownloadProgressCard.kt`, `ContinueListeningCard.kt`, `DeleteBookDialog.kt`, `LibraryEmptyState.kt`.
- Sửa: `ui/library/BookCard.kt`, `BookItems.kt`, `LibraryViewModel.kt` (luồng `continueBook`, `deleteInfo(book)`), `TotalChaptersDialog.kt`, `ui/common/StateViews.kt` (nếu cần slot).
- Test: unit test cho logic chọn truyện Nghe tiếp và format dòng phụ.

## Implementation steps
1. Tách `LibraryScreen.kt` theo danh sách trên (không đổi giao diện), build.
2. Card tiến độ tải, thẻ Nghe tiếp, tiêu đề nhóm.
3. Chỉnh `BookCard` (nhãn tiến độ, tick offline, tên 2 dòng).
4. Trạng thái trống và dialog xóa; dialog tổng số chương.
5. DESIGN.md, changelog, version (MINOR).

## Todo
- [x] Tách LibraryScreen
- [x] Card tiến độ tải
- [x] Thẻ Nghe tiếp
- [x] Lưới/danh sách theo spec
- [x] Trạng thái trống 3 bước
- [x] Dialog xóa + dialog tổng số chương
- [x] DESIGN.md, changelog, version

## Success criteria
- Thẻ Nghe tiếp mở đúng truyện đọc gần nhất, đúng chương và câu đã lưu.
- Đang tải → card ngay dưới tiêu đề; bấm Dừng dừng tải; chạm card mở Tải xuống.
- Chỉ một nút Primary trên tab khi có truyện.

## Risk
- Tính dung lượng audio chậm với nhiều chương → tính khi mở dialog, hiện "…" trong lúc chờ.

## Security
Không có.

## Next
Phase 4 thay dialog tải chương mở từ menu truyện ở màn này.

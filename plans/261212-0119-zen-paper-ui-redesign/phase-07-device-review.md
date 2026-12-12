# Phase 7 — Rà soát trên máy

## Context
- DESIGN.md → Kiểm tra giao diện; "Hướng bố cục": mockup chưa vẽ bản tối các màn ngoài màn đọc và menu từng truyện.

## Overview
Priority trung bình, làm sau phase 1–6. Kiểm tra toàn app trên Xiaomi 13, sửa lệch, dọn file quá 200 dòng còn lại. Version: PATCH nếu có sửa code; chỉ cập nhật docs thì không tăng.

## Requirements
Checklist cho từng tab (Thư viện, Tải xuống, Trình duyệt, Màn đọc, Cài đặt, VieNeu, Nghe khi tắt màn hình):
- Sáng / tối / theo máy: không còn chỗ dùng màu lệch token (grep hex, `Color(0x` ngoài `theme/` và `ReaderColors.kt`).
- Cỡ chữ hệ thống lớn nhất: không cắt chữ nút, tab, `SliderField`, `MenuField`.
- TalkBack: mọi nút icon có `contentDescription`; hàng chọn đọc trạng thái "đã chọn".
- Xoay ngang: thanh tab, mini player, thanh TTS không che nội dung.
- Snackbar không nằm dưới mini player / thanh TTS.
- Thao tác khi đang phát: đổi tab, mở sheet, khóa màn hình rồi mở lại.
- Menu từng truyện trong Thư viện: thống nhất với `DropdownMenu` của `MenuField` (shape, màu).

## Related code files
- Tùy kết quả. Ứng viên tách: `ui/reader/ReaderScrollbar.kt` (328), `ui/reader/ReaderScreen.kt` (219), `ui/reader/ReaderViewModel.kt` (255), `ui/library/LibraryViewModel.kt` (240), `ui/reader/ReaderText.kt` (225).

## Implementation steps
1. Grep màu/dp lẻ trong màn hình; sửa.
2. Chạy checklist trên máy, ghi lỗi vào `plans/261212-0119-zen-paper-ui-redesign/reports/device-review.md`.
3. Sửa lỗi; tách file còn quá dài nếu đụng tới.
4. Cập nhật DESIGN.md mục "Hướng bố cục" (đã làm xong 0.x), roadmap, changelog.

## Todo
- [x] Grep màu/dp
- [x] Checklist trên Xiaomi 13 ([báo cáo](reports/device-review.md))
- [x] Sửa lỗi tìm được (0.18.4)
- [x] Cập nhật DESIGN.md, roadmap, changelog

## Success criteria
- DESIGN.md không còn dấu **(chưa làm)**.
- Báo cáo rà soát không còn lỗi mở.

## Risk
Không đáng kể.

## Security
Không có.

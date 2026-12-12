# Phase 5 — Màn đọc

## Context
- DESIGN.md → Màn đọc.
- Code: [ReaderScreen.kt](../../app/src/main/java/com/trangnx/ttsbrowser/ui/reader/ReaderScreen.kt) (285 dòng; `TopAppBar` một dòng tên chương; nút hẹn giờ là icon), [ReaderControls.kt](../../app/src/main/java/com/trangnx/ttsbrowser/ui/reader/ReaderControls.kt) (thanh TTS, chỉ có `LinearProgressIndicator` khi đang mở chương), [SleepTimerSheet.kt](../../app/src/main/java/com/trangnx/ttsbrowser/ui/player/SleepTimerSheet.kt) (danh sách option, đã có "Hết chương").

## Overview
Priority trung bình. Thanh trên hai dòng + viên thuốc hẹn giờ, vạch tiến độ chương 3 dp trên thanh TTS, sheet Hẹn giờ dạng lưới. Version: PATCH.

## Requirements
- Thanh trên 56 dp: quay lại; tiêu đề 2 dòng (tên chương đậm 1 dòng; "<tên truyện> · 476/1200" `onSurfaceVariant`, bỏ phần số nếu chưa biết); nút Hẹn giờ; nút Hiển thị; menu. Chưa lưu truyện → dòng 2 là tên miền.
- Đang hẹn giờ: nút thành viên thuốc `primaryContainer` ghi "23 phút" (hoặc "Hết chương"); cập nhật mỗi phút, không mỗi giây.
- Thanh TTS: vạch tiến độ chương 3 dp `primary` trên cùng (theo câu x/y), trong shape `large` của thanh. Khi đang mở chương vẫn dùng indicator chạy vô định ở cùng chỗ.
- Sheet Hẹn giờ: dòng trạng thái ("Còn khoảng N phút. Hết giờ, giọng đọc nhỏ dần rồi dừng và lưu vị trí."), lưới 4 ô 15/30/45/60 phút (ô đang chọn `primaryContainer`), hàng "Hết chương" có mô tả, Text "Tắt hẹn giờ" chỉ khi đang hẹn.
- Kiểm tra lại: dòng "Đang dùng vùng đã chọn cho trang này" dưới tiêu đề chương, nút tốc độ là `AppButton` Secondary mở sheet Hiển thị.

## Related code files
- Sửa: `ui/reader/ReaderScreen.kt` → tách `ReaderTopBar.kt` (thanh trên + viên thuốc hẹn giờ).
- Sửa: `ui/reader/ReaderControls.kt`, `ui/player/SleepTimerSheet.kt`, `ui/theme/ZenPaperDimens.kt` (`ProgressLine 3`), `strings.xml`.
- Đọc: `ReaderViewModel.kt` để lấy tên truyện và tổng chương (đã có cho Thư viện), `playback/SleepTimerState` để biết thời gian còn lại.
- Không đụng `ReaderScrollbar.kt` (328 dòng) trừ khi cần; ghi nợ tách file vào phase 7.

## Implementation steps
1. Tách `ReaderTopBar.kt`, build, không đổi giao diện.
2. Tiêu đề hai dòng + viên thuốc hẹn giờ (nếu `SleepTimerState` chưa có thời điểm kết thúc thì thêm, không đếm ngược ở UI).
3. Vạch tiến độ 3 dp trên thanh TTS; đo lại chiều cao thanh để chữ truyện chừa đúng chỗ.
4. Viết lại `SleepTimerSheet` dạng lưới.
5. DESIGN.md, changelog, version.

## Todo
- [x] Tách ReaderTopBar
- [x] Tiêu đề hai dòng
- [x] Viên thuốc hẹn giờ
- [x] Vạch tiến độ trên thanh TTS
- [x] Sheet Hẹn giờ dạng lưới
- [x] DESIGN.md, changelog, version

## Kết quả (0.18.2)
- Tách `ReaderTopBar.kt`, `ReaderMenu.kt`, `ReaderSystemBars.kt`, `ui/player/SleepTimerMinutesLeft.kt`. `SleepTimerState.Countdown` thêm `minutes` (ô đang chọn) và `minutesLeft(now)`.
- Cả màn đọc bọc `ReaderColorTheme` (trước chỉ phần chữ) để viên thuốc và vạch tiến độ lấy màu nền đọc; icon thanh hệ thống theo độ sáng nền đọc.
- Viên thuốc chỉ có chữ, không icon: ở cỡ chữ hệ thống 1.25 icon làm tên chương bị cắt quá ngắn.
- Ô lưới hẹn giờ xếp số trên chữ "phút" vì "60 phút" một dòng vừa khít ở cỡ chữ 1.25.
- Đã thử trên Xiaomi 13 (cỡ chữ 1.25): nền Hệ thống tối và Sepia, hẹn 15 phút → "15 phút", sau 1 phút "14 phút", Tắt hẹn giờ → về icon. Chưa thử xoay ngang, Sáng, Bạc hà, Đen: để phase 7.

## Success criteria
- Thử với cả 5 nền đọc (Sáng, Tối, Sepia, Bạc hà, Đen): viên thuốc và vạch tiến độ dùng màu của nền đọc, không lấy màu app.
- Hẹn 15 phút → nút hiện "15 phút", sau 1 phút "14 phút"; Tắt hẹn giờ → về icon.
- Tên chương dài cắt "…" một dòng; cỡ chữ hệ thống lớn không đẩy các nút ra khỏi thanh.

## Risk
- Màn đọc tự quản insets và màu status bar — đổi thanh trên dễ làm lệch; kiểm tra xoay ngang.

## Security
Không có.

## Next
Phase 7 rà trên máy.

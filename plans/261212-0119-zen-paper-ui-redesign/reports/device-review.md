# Rà soát giao diện trên Xiaomi 13 — 2026-12-12

Máy: Xiaomi 13 (HyperOS), 1080×2400, 440 dpi (392 dp ngang), cỡ chữ người dùng 1.25. Bản debug 0.18.3 → 0.18.4.
Cách kiểm: `adb` chụp màn hình + `uiautomator dump` (đọc nhãn TalkBack: text, content-desc, checked, selected của từng node bấm được).

## Kết quả theo hạng mục

| Hạng mục | Kết quả |
|---|---|
| Màu lệch token | Không còn hex/`Color(0x` ngoài `theme/` và `ReaderColors.kt`. Bản tối và sáng của Thư viện, Trình duyệt (cả menu), Tải xuống, Cài đặt, Màn đọc đều theo token. |
| dp lẻ | Đã đổi sang `Spacing`/token. Còn lại là hằng có tên riêng trong file (thanh cuộn màn đọc, chiều rộng tối đa chữ/thanh TTS, ngưỡng cuộn, độ nổi `ElementPickerBar`) và độ trượt chạm của trình duyệt — giữ nguyên vì là thông số hành vi, không phải khoảng cách giao diện. |
| Cỡ chữ 2.0 | Cài đặt, `SliderField` (nhãn xuống dòng, ô số vẫn vừa), sheet Hẹn giờ, sheet Hiển thị, màn đọc: không cắt chữ. Thanh tab và nhãn bìa bị cắt → đã sửa (lỗi 2, 3). |
| TalkBack | Mọi nút icon có nhãn. Hàng chọn (nguồn giọng, Giao diện, hẹn giờ) có `checked`; tab đang chọn có `selected`. Nút tốc độ chỉ đọc "1,0x" → đã sửa (lỗi 4). |
| Xoay ngang | Thanh tab, mini player, thanh TTS không che nội dung (nội dung cuộn trong phần còn lại). Lưới Thư viện vẫn 3 cột nên bìa rất to → đã sửa (lỗi 5). |
| Snackbar | Các tab: nằm trên mini player và thanh tab. Màn đọc: snackbar chung đè lên thanh TTS → đã sửa theo code (lỗi 6). |
| Khi đang phát | Đổi tab giữ mini player; khóa màn hình vẫn đọc tiếp (câu 27 → 36), điều khiển trên màn khóa đúng; mở lại app đúng chỗ. |
| Menu từng truyện | Cùng `DropdownMenu` mặc định như `MenuField` (cùng shape và màu). Hai mục thiếu icon → đã sửa (lỗi 1). |

## Lỗi đã sửa (0.18.4)

1. Menu từng truyện: "Xóa chương đã tải" và "Xóa ảnh bìa" không có icon nên chữ lệch lề với các mục khác. Thêm icon `DeleteSweep`, `HideImage`.
2. Thanh tab ở cỡ chữ 2.0: "Trình duyệt" xuống dòng và bị cắt dưới đáy thanh. Nhãn tab theo cỡ chữ hệ thống tối đa 1.5 (`MaxFontScale` + `FixedSpaceMaxFontScale`), 1 dòng.
3. Nhãn chương trên bìa ở cỡ chữ 2.0 chỉ còn "Ch.". Không xuống dòng, cỡ chữ tối đa 1.5, thiếu chỗ thì "…".
4. Nút tốc độ trên thanh TTS: TalkBack chỉ đọc "1,0x". Thêm nhãn "Tốc độ đọc 1,0x".
5. Lưới Thư viện khi xoay ngang: 3 cột cố định, bìa ~280 dp. Dùng `GridCells.Adaptive(GridCoverMinWidth = 96 dp)`: vẫn 3 cột trên máy 360–412 dp, 7 cột khi ngang.
6. Snackbar chung (giọng dự phòng, lỗi lưu truyện) ở màn đọc nằm đè thanh TTS. Màn đọc tự đặt `SnackbarHost` ngay trên thanh TTS (hoặc trên thanh điều hướng khi thanh TTS đang ẩn); Scaffold gốc bỏ host khi ở màn đọc. Không tái hiện được trên máy (audio của chương đã có trong cache nên không bị chuyển giọng khi bật chế độ máy bay); đã build và kiểm vị trí trong code.
7. Tiêu đề "Cài đặt" thấp hơn "Thư viện" ~50 dp: các tab bọc `Box(Modifier.padding(innerPadding))` mà không `consumeWindowInsets`, nên `Scaffold` của Cài đặt cộng inset thanh trạng thái lần nữa. Sửa một chỗ trong `AppNavHost` cho mọi tab.

## Còn lại (không phải lỗi mở)

- File > 200 dòng chưa tách: `ReaderScrollbar.kt` (328), `ReaderViewModel.kt` (255), `LibraryViewModel.kt` (244), `ReaderText.kt` (225, chỉ đổi hằng khoảng cách). `ReaderScreen.kt` đã tách phần thân sang `ReaderBody.kt` (188 dòng).
- Chưa thử TalkBack bật thật (đọc bằng giọng); đã kiểm cây accessibility thay thế.

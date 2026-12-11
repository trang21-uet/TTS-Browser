# Phase 1 — Component còn thiếu

## Context
- DESIGN.md → bảng Component dùng chung: `SliderField`, `MenuField`, `AppButton` biến thể `Destructive`.
- Code: [AppButton.kt](../../app/src/main/java/com/trangnx/ttsbrowser/ui/common/AppButton.kt), slider đang dùng `Slider` trần ở [ReaderDisplaySheet.kt](../../app/src/main/java/com/trangnx/ttsbrowser/ui/reader/ReaderDisplaySheet.kt), [SettingsScreen.kt](../../app/src/main/java/com/trangnx/ttsbrowser/ui/settings/SettingsScreen.kt), [DownloadVoicePicker.kt](../../app/src/main/java/com/trangnx/ttsbrowser/ui/library/DownloadVoicePicker.kt).

## Overview
Priority cao (chặn phase 3–6). Thêm ba component, thay mọi `Slider` bằng `SliderField`, dùng `Destructive` cho dialog xóa đang có. Version: MINOR (người dùng nhập được số chính xác).

## Requirements
- `SliderField(label, value, range, steps, suffix?, decimals, onValueChange, onValueChangeFinished, enabled)`:
  - Hàng trên: nhãn `labelLarge` `onSurfaceVariant`, khoảng cho phép ("14–30", "0,5–3,0"), ô số 64×40 dp (nền `surfaceContainerHighest`, viền `outline`, shape `small`), hậu tố "×" nếu là hệ số. Slider ngay dưới.
  - Kéo slider → ô số đổi theo. Nhập số → lưu khi bấm Xong (IME Done) hoặc rời ô; ngoài khoảng thì kẹp về biên; số không hợp lệ thì trả lại giá trị cũ.
  - Số thập phân hiển thị và nhận dấu phẩy (nhận cả dấu chấm khi gõ).
  - TalkBack: ô số có nhãn trùng nhãn slider.
- `MenuField(label, selected: MenuOption, groups: List<MenuGroup>, onSelect)`:
  - Hàng ≥ 64 dp (`MinRowHeight`): 2 dòng (tên · nguồn; chi tiết) + chevron xuống, chạm cả hàng.
  - `DropdownMenu` neo theo hàng, nhóm có tiêu đề; mục đang chọn nền `primaryContainer` + nhãn "Đang dùng"; mục có thể có nhãn phụ ("Giọng clone").
- `ButtonVariant.Destructive`: `Button` với `containerColor = error`, `contentColor = onError`.

## Related code files
- Tạo: `ui/common/SliderField.kt`, `ui/common/SliderNumberFormat.kt` (parse/format/kẹp, thuần Kotlin để unit test), `ui/common/MenuField.kt`.
- Sửa: `ui/common/AppButton.kt`, `ui/reader/ReaderDisplaySheet.kt`, `ui/settings/SettingsScreen.kt`, `ui/library/LibraryScreen.kt` (dialog xóa → `Destructive` + Text "Giữ lại"), `ui/downloads/DownloadedTab.kt` (nếu có dialog xóa), `res/values/strings.xml`.
- Test: `app/src/test/.../ui/common/SliderNumberFormatTest.kt`.

## Implementation steps
1. Viết `SliderNumberFormat` (format theo `decimals` với dấu phẩy, parse chấp nhận `,`/`.`, `coerceIn(range)`, làm tròn theo `steps`). Unit test trước.
2. Viết `SliderField` dùng `AppTextField`-style nhưng cỡ cố định 64×40 — nếu `AppTextField` không cho chỉnh kích thước thì thêm tham số vào `AppTextField`, không tạo bản riêng. Thêm `NumberFieldWidth = 64.dp`, `NumberFieldHeight = 40.dp` vào `ZenPaperDimens`.
3. Thay slider cỡ chữ, tốc độ đọc trong sheet Hiển thị; tốc độ, cao độ trong Cài đặt (giữ hành vi lưu khi nhả tay và khóa khi đang ghi DataStore).
4. Viết `MenuField` (chưa dùng ở đây; phase 4 dùng). Bỏ `DownloadVoicePicker` slider nếu có, phase 4 thay picker.
5. Thêm `Destructive` vào `AppButton`, dùng cho dialog xóa truyện và xóa chương đã tải.
6. Cập nhật DESIGN.md (bỏ 3 dấu chưa làm), changelog, version.

## Todo
- [ ] `SliderNumberFormat` + test
- [ ] `SliderField`
- [ ] Thay slider ở sheet Hiển thị và Cài đặt
- [ ] `MenuField`
- [ ] `ButtonVariant.Destructive` + áp vào dialog xóa
- [ ] DESIGN.md, changelog, version

## Success criteria
- Không còn `Slider(` trực tiếp trong `ui/` ngoài `SliderField.kt` (`grep`).
- Nhập "3,5" cho tốc độ 0,5–3,0 → lưu 3,0, ô hiện "3,0".
- Cỡ chữ hệ thống lớn nhất: hàng nhãn không đè lên ô số (xuống dòng nhãn, ô số giữ cỡ).

## Risk
- Ô số và slider cùng ghi DataStore → đua giá trị. Một nguồn state duy nhất trong ViewModel; ô số chỉ commit khi Done/blur.
- Bàn phím che sheet Hiển thị → `imePadding` trong sheet.

## Security
Không có.

## Next
Phase 4 dùng `MenuField`; phase 3 dùng `Destructive` cho dialog xóa mới.

# Phase 6 — Cài đặt: Nguồn giọng đọc và màn con giọng Edge

## Context
- DESIGN.md → Cài đặt (nhóm Nguồn giọng đọc, màn con giọng Edge, nhóm Điều chỉnh giọng đọc).
- Code: [SettingsScreen.kt](../../app/src/main/java/com/trangnx/ttsbrowser/ui/settings/SettingsScreen.kt) (198 dòng; `EdgeVoiceGroup` đang trải giọng Edge ngay trong Cài đặt), [SettingsRows.kt](../../app/src/main/java/com/trangnx/ttsbrowser/ui/settings/SettingsRows.kt), [VieneuSettingsScreen.kt](../../app/src/main/java/com/trangnx/ttsbrowser/ui/settings/VieneuSettingsScreen.kt), route trong `AppNavHost.kt`.
- Phụ thuộc phase 1 (`SliderField`).

## Overview
Priority trung bình. Nhóm Nguồn giọng chỉ còn chọn máy chủ + một hàng "Giọng đọc" mở màn con; chọn giọng Edge chuyển vào màn con. Không thêm Nghe thử cho Edge (sửa dòng này trong DESIGN.md cùng commit). Version: PATCH (chức năng đổi chỗ).

## Requirements
- Nhóm **Nguồn giọng đọc**: ba `ChoiceRow` ("TTS hệ thống · Trên máy, không cần mạng", "Microsoft Edge TTS · Giọng tự nhiên, cần mạng", "VieNeu · Máy chủ riêng của bạn"), rồi `SubScreenRow` "Giọng đọc" hiện giọng đang dùng:
  - Hệ thống → mở cài đặt TTS của Android (giữ hành vi hiện có nếu đã có).
  - Edge → màn con mới `settings/edge`.
  - VieNeu → màn VieNeu đã có.
- Màn con Edge: tiêu đề "Giọng đọc" + phụ đề "Microsoft Edge TTS"; `NoticeCard` (câu đọc được gửi tới Microsoft; mất mạng thì chuyển sang TTS hệ thống); nhóm "Giọng tiếng Việt" gồm `ChoiceRow`.
- Nhóm **Điều chỉnh giọng đọc · <nguồn>**: đã dùng `SliderField` từ phase 1; rà lại khóa tương tác khi ghi và snackbar lỗi.

## Related code files
- Tạo: `ui/settings/EdgeVoiceScreen.kt`, `ui/settings/VoiceSourceGroup.kt` (tách khỏi `SettingsScreen.kt`).
- Sửa: `ui/settings/SettingsScreen.kt` (bỏ `EdgeVoiceGroup`), `ui/navigation/AppNavHost.kt` hoặc file route tách ở phase 2 (`SETTINGS_EDGE_ROUTE`), `strings.xml`.

## Implementation steps
1. Tách `VoiceSourceGroup.kt`, build.
2. Thêm route và `EdgeVoiceScreen` (chọn giọng = logic `EdgeVoiceGroup` cũ).
3. `SubScreenRow` "Giọng đọc" theo nguồn; xóa `EdgeVoiceGroup`.
4. DESIGN.md, changelog, version (PATCH).

## Todo
- [ ] Tách VoiceSourceGroup
- [ ] Route + EdgeVoiceScreen
- [ ] Hàng "Giọng đọc" theo nguồn
- [ ] DESIGN.md, changelog, version

## Success criteria
- Cài đặt chính không còn danh sách giọng nào trải ra.
- Đổi giọng Edge ở màn con → màn đọc dùng giọng mới ở câu tiếp theo.

## Risk
Không đáng kể.

## Security
Không có.

## Next
Phase 7.

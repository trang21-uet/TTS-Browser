# Zen Paper UI redesign — Plan

Nguồn: [DESIGN.md](../../DESIGN.md) (các mục **(chưa làm)**) · [PRODUCT.md](../../PRODUCT.md) · [canvas mockup](https://claude.ai/artifact/HgrVzNZqrJDbRuDBCJvM5J)

Bản hiện tại 0.15.1 đã có token Zen Paper và phần lớn bố cục (Trình duyệt 0.11, Màn đọc 0.12, Thư viện 0.13, Cài đặt 0.14). Plan này chỉ làm phần còn lệch giữa code và DESIGN.md, không viết lại màn đã đúng.

| Phase | File | Version | Status |
|-------|------|---------|--------|
| 1. Component còn thiếu: `SliderField`, `MenuField`, `Destructive` | [phase-01-shared-components.md](phase-01-shared-components.md) | MINOR (nhập số cho slider) | Done (0.17.0) |
| 2. Khung app: thứ tự tab, mở vào Thư viện, thanh tab, mini player | [phase-02-app-shell-and-mini-player.md](phase-02-app-shell-and-mini-player.md) | PATCH | Done (0.17.1) |
| 3. Thư viện: card tiến độ tải, thẻ Nghe tiếp, trạng thái trống, dialog xóa | [phase-03-library.md](phase-03-library.md) | MINOR (thẻ Nghe tiếp) | Done (0.18.0) |
| 4. Sheet Tải chương | [phase-04-download-chapters-sheet.md](phase-04-download-chapters-sheet.md) | PATCH | Done (0.18.1) |
| 5. Màn đọc: thanh trên hai dòng, vạch tiến độ, sheet Hẹn giờ | [phase-05-reader.md](phase-05-reader.md) | PATCH | Done (0.18.2) |
| 6. Cài đặt: nhóm Nguồn giọng đọc, màn con giọng Edge | [phase-06-settings-voice-source.md](phase-06-settings-voice-source.md) | PATCH | Done (0.18.3) |
| 7. Rà soát: bản tối, cỡ chữ lớn, TalkBack trên Xiaomi 13 | [phase-07-device-review.md](phase-07-device-review.md) | PATCH nếu có sửa | Done (0.18.4) — [báo cáo](reports/device-review.md) |

## Thứ tự và phụ thuộc

- Phase 1 trước tiên: phase 3, 4, 5, 6 dùng `SliderField`/`MenuField`/`Destructive`.
- Phase 2 độc lập với 1; nên làm sớm vì đổi màn mở đầu và chỗ đặt mini player mà mọi tab đều thấy.
- Phase 3 và 4 cùng sửa `library/`: làm lần lượt, không song song.
- Phase 5 và 6 độc lập với nhau và với 3/4 (khác thư mục), có thể làm song song sau phase 1.
- Phase 7 cuối cùng.

## Quy tắc chung cho mọi phase

- Mỗi phase = 1 commit; tăng `versionName` + `versionCode` (+1) và thêm mục `docs/project-changelog.md` trong cùng commit (CLAUDE.md).
- Trong cùng commit, bỏ dấu **(chưa làm)** của mục vừa làm trong DESIGN.md; nếu làm khác mockup thì sửa DESIGN.md theo quyết định mới.
- Chỉ dùng token `ui/theme` và component `ui/common`; không hex, không dp lẻ trong màn hình. Thiếu thì thêm vào `ZenPaperDimens`/component.
- File Kotlin < 200 dòng: `AppNavHost.kt` (304), `ReaderScreen.kt` (285), `ReaderScrollbar.kt` (328), `LibraryScreen.kt` (227) đã quá — tách khi đụng vào.
- Chuỗi hiển thị vào `strings.xml`, theo mục Câu chữ của DESIGN.md (không "!", không "vui lòng").
- Mỗi phase: `./gradlew assembleDebug testDebugUnitTest` pass, rồi thử trên máy. Build pass không có nghĩa là đã kiểm tra giao diện.

## Đã chốt

- Không thêm cột Room: thẻ Nghe tiếp hiện "Câu x", không có tổng số câu (phase 3).
- Không thêm Nghe thử cho giọng Edge (phase 6).
- Hai điểm này lệch DESIGN.md: sửa DESIGN.md trong commit của phase tương ứng.

# TTS Browser — Roadmap

## MVP

| Phase | Nội dung | Phụ thuộc | Trạng thái |
|-------|----------|-----------|-----------|
| 1 | Khởi tạo project: Gradle KTS, version catalog, Compose, Navigation, AppContainer, theme | — | Xong |
| 2 | Trình duyệt: WebView, thanh địa chỉ/tìm kiếm, back/forward, lịch sử, bookmark | 1 | Xong (chờ thử trên máy) |
| 3 | Trích nội dung: Readability.js, TextCleaner, ChapterLinkFinder, SentenceSegmenter, ElementPicker + site_rule + unit test (fixture akaytruyen.com) | 2 | Xong (chờ thử trên máy) |
| 4 | Lõi TTS: TtsEngine, SystemTtsEngine, TtsPlayer, PlaybackService, MediaSession, audio focus | 3 | Xong (chờ thử trên máy) |
| 5 | Reader UI: highlight câu, auto-scroll, chạm để seek, cỡ chữ/theme, mini player | 4 | Xong (chờ thử trên máy) |
| 6 | Thư viện & tiến độ: Room, lưu/khôi phục vị trí, hẹn giờ tắt, HeadlessPageLoader (chương sau) | 5 | Xong (chờ thử trên máy) |
| 7 | [Edge TTS](../plans/261024-2331-tts-browser-mvp/phase-07-edge-tts.md): WebSocket/token v2, prefetch/cache RAM, fallback, Settings, sleep fade | 4 | Xong; review 9.5/10, build + 78 test + lint pass; smoke test Xiaomi 13, còn thử âm thanh/nền |
| 8 | [Hoàn thiện](../plans/261024-2331-tts-browser-mvp/phase-08-polish-release.md): hướng dẫn pin HyperOS, xử lý lỗi, thử trên 5 trang truyện, build APK release | 6, 7 | Đã triển khai; 83 test + build/lint debug/release pass; unsigned 2,91 MiB theo lựa chọn người dùng; còn QA đầy đủ |

Phase 6 và 7 có thể làm song song.

### Còn lại trước release

- Giữ checklist thiết bị Phase 1–6 chưa hoàn tất cho tới khi có kết quả từng hạng mục.
- Phase 7: hai giọng Việt, pause/seek, mất mạng → fallback đúng câu, đổi engine khi đang đọc, tắt màn hình và sleep fade.
- Phase 8 đã sửa lỗi đồng bộ queue system và có 5 regression test; đã thêm hướng dẫn HyperOS và mở phần chọn giọng system của Android.
- Đã thử 5 domain: Akay/TruyenFull mở được Reader; 3 domain còn lại lỗi timeout/DNS/502. Cần kiểm tra toàn chương, link và chọn vùng thủ công.
- Còn thử pin/lock screen/tai nghe và APK release đã ký; hiện giữ APK unsigned theo lựa chọn người dùng. Xem [hướng dẫn release và ma trận QA](release-guide.md).

## Giọng clone VieNeu (v0.9.2)

Server và gateway: [voice-clone-server.md](voice-clone-server.md).

| Giai đoạn | Nội dung | Trạng thái |
|-----------|----------|-----------|
| 0 | Kiểm tra môi trường PC (RTX 3070 Ti, CUDA, uv, ffmpeg, yt-dlp) | Xong |
| 1 | Server VieNeu-TTS v3 Turbo trên GPU, đo RTF, thử clone; fine-tune LoRA giọng người dùng | Xong |
| 2 | `server/voice-gateway`: clone từ YouTube, token theo thiết bị, proxy speech, cửa sổ quản lý | Xong; e2e với YouTube + VieNeu thật pass |
| 3 | App: `StreamingTtsEngine` dùng chung, `VieneuTtsEngine`/`Client`, Settings, clone từ YouTube, dự phòng về giọng hệ thống | Xong; build + 141 test + lint pass; chưa thử trên máy thật |
| 4 | Tài liệu, version 0.9.2, commit | Xong |

| 5 | [Ghép nối thiết bị](../plans/261212-0218-vieneu-device-pairing/plan.md): `POST /pair` + long-poll, nút Ghép nối thiết bị và hộp duyệt trên PC, nút Kết nối trong app, bỏ token thủ công | Code xong (0.19.0); gateway 152 test, app build + unit test pass; chưa thử 7 kịch bản trên Xiaomi 13 |

Còn lại: 7 kịch bản ghép nối trên máy thật (phase 4 của plan); thử trên điện thoại qua cloudflared tunnel (đọc chương, tắt gateway giữa chừng, clone trong app), người dùng nghe đánh giá giọng clone từ video có nhạc nền (có cần tách giọng bằng Demucs không).

## Giao diện Zen Paper (0.11–0.18.4)

Plan: [261212-0119-zen-paper-ui-redesign](../plans/261212-0119-zen-paper-ui-redesign/plan.md). Thiết kế: [DESIGN.md](../DESIGN.md).

| Giai đoạn | Nội dung | Trạng thái |
|-----------|----------|-----------|
| 1–6 | Component chung, khung app + mini player, Thư viện, sheet Tải chương, Màn đọc, Cài đặt nguồn giọng | Xong (0.17.0–0.18.3) |
| 7 | Rà soát trên Xiaomi 13: bản tối/sáng, cỡ chữ 2.0, cây TalkBack, xoay ngang, snackbar, khóa màn hình khi đang phát | Xong (0.18.4); [báo cáo](../plans/261212-0119-zen-paper-ui-redesign/reports/device-review.md) |

Còn lại: tách `ReaderScrollbar.kt`, `ReaderViewModel.kt`, `LibraryViewModel.kt`, `ReaderText.kt` (> 200 dòng); thử TalkBack bật thật.

## Phase 2 (sau MVP)

- Tự động sang chương sau
- ~~Adapter CSS selector theo trang~~ — xong ở 0.25.0 (quy tắc lọc nội dung theo truyện hoặc theo trang)
- Tải trước / đọc offline
- ~~Chặn quảng cáo (host blocklist)~~ — xong ở 0.6.0
- Nhập TXT/EPUB

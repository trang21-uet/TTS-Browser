# Phase 4 — Tài liệu và thử thật

## Context Links
- [plan.md](plan.md) · [server/voice-gateway/README.md](../../server/voice-gateway/README.md) · [docs/voice-clone-server.md](../../docs/voice-clone-server.md) · [docs/system-architecture.md](../../docs/system-architecture.md) · [docs/development-roadmap.md](../../docs/development-roadmap.md)

## Overview
- Priority: trung bình. Status: Pending. Sau phase 3.
- Cập nhật hướng dẫn: thay "tạo thiết bị, chép token" bằng "bấm Ghép nối thiết bị trên PC, bấm Kết nối trên điện thoại, so mã, Đồng ý". Thử toàn luồng qua tunnel thật.

## Requirements
- README gateway + `voice-clone-server.md`: luồng ghép nối, hai file mới (`pairing.json`, `pair-requests.json`), các mã lỗi `/pair`, giới hạn (2 phút, 3 yêu cầu, 5 lần/IP/phút).
- `system-architecture.md`: sơ đồ luồng ghép nối (một sơ đồ, như trong plan.md).
- `development-roadmap.md`: thêm mục đã xong.
- Commit `docs:`, không tăng version.

## Kịch bản thử thật (Xiaomi 13, 4G, qua `tts-server.crysp.online`)
1. Máy mới cài: ghép nối thành công, đọc một chương bằng VieNeu.
2. Không bấm Ghép nối trên PC → app báo chưa mở ghép nối.
3. Từ chối trên PC → app báo bị từ chối.
4. Để quá 2 phút → app báo hết hạn.
5. Tắt cloudflared → app báo không kết nối được.
6. Xóa thiết bị trên PC → app gặp 401 → Ghép nối lại thành công.
7. `curl -X POST /pair` 6 lần liên tiếp từ máy khác → lần 6 nhận 429; `denied.log` có ghi.

## Todo List
- [ ] README gateway, voice-clone-server.md
- [ ] system-architecture.md, development-roadmap.md
- [ ] 7 kịch bản thử thật

## Success Criteria
- Cả 7 kịch bản ra đúng kết quả; tài liệu không còn nhắc chép token thủ công (trừ `GATEWAY_TOKEN` cũ).

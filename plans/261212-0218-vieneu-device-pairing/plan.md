# Ghép nối thiết bị với voice gateway — Plan

Mục tiêu: trên app chỉ cần bấm **Kết nối**; trên PC, trình quản lý gateway hiện yêu cầu kèm mã 6 số; bấm **Đồng ý** thì thiết bị được gọi API. Bị từ chối, hết hạn hoặc không tới được gateway thì app báo lỗi rõ ràng. Không còn bước chép token bằng tay.

Hiện trạng (0.16.0): địa chỉ gateway đã cố định trong app (`BuildConfig.VIENEU_GATEWAY_URL`); app nhập token; GUI tạo thiết bị và hiện token một lần ([devices_panel.py](../../server/voice-gateway/voice_gateway/gui/devices_panel.py)); gateway chỉ đọc `devices.json`, so hash token ([device_auth.py](../../server/voice-gateway/voice_gateway/device_auth.py)).

| Phase | File | Version | Status |
|-------|------|---------|--------|
| 1. Gateway: endpoint ghép nối, cửa sổ ghép nối, yêu cầu chờ duyệt | [phase-01-gateway-pairing-endpoints.md](phase-01-gateway-pairing-endpoints.md) | — (gateway không có version app) | Done |
| 2. GUI: nút Ghép nối thiết bị, hộp duyệt yêu cầu | [phase-02-gui-pairing-approval.md](phase-02-gui-pairing-approval.md) | — | Done |
| 3. App: nút Kết nối, hiện mã, chờ duyệt, lưu token | [phase-03-app-connect-flow.md](phase-03-app-connect-flow.md) | MINOR → 0.19.0 (bản hiện tại đã là 0.18.4) | Done |
| 4. Tài liệu và thử thật qua tunnel | [phase-04-docs-and-real-test.md](phase-04-docs-and-real-test.md) | — | Docs done; 7 kịch bản máy thật chưa chạy |

## Thứ tự và phụ thuộc

- 1 → 2 → 3 → 4, tuần tự. Phase 2 cần file do phase 1 định nghĩa; phase 3 cần API của phase 1.
- Phase 1 và 2 cùng sửa `server/voice-gateway`: có thể gộp một commit nếu tiện, nhưng test riêng.
- Gateway phải được triển khai lại trên PC trước khi phát hành bản app ở phase 3; app mới gặp gateway cũ sẽ nhận 404 ở `/pair` → báo "Gateway trên máy tính cần cập nhật".

## Thiết kế chung

```
App                         Gateway (FastAPI)                 GUI (tkinter)
 │ POST /pair {name}  ───►  cửa sổ ghép nối đang mở?            ghi pairing.json
 │                          sinh pair_id, code, token (RAM)     {open_until, denied[]}
 │ ◄── {pair_id, code,      ghi pair-requests.json  ─────────►  thấy yêu cầu mới (tick 1 s)
 │      expires_in}         (chỉ hash token, không token thô)    hộp thoại: tên, IP, mã
 │ GET /pair/{id}?wait=25                                        Đồng ý → devices.json
 │ ◄── pending / approved+token / denied / expired   ◄──────────  (thêm thiết bị theo hash)
                                                                 Từ chối → pairing.json.denied
```

- **Mỗi file một bên ghi**: gateway ghi `pair-requests.json`; GUI ghi `pairing.json` và `devices.json`. Không có hai tiến trình cùng ghi một file.
- **Token thô chỉ nằm trong RAM của gateway** cho đến khi trả cho đúng người giữ `pair_id`, rồi xóa. GUI duyệt bằng cách thêm thiết bị với `token_sha256` có sẵn. Gateway khởi động lại thì yêu cầu đang chờ mất → app nhận `expired`.
- Duyệt xong, app gọi API bằng `Bearer` như hiện nay: `device_auth.py`, `speech_proxy` không đổi.

## Đã chốt

- Chỉ nhận yêu cầu khi người dùng bấm **Ghép nối thiết bị** trên GUI (mở 2 phút). Ngoài lúc đó `/pair` trả 403 `pairing_closed`.
- Mã xác nhận 6 số hiện ở cả app và GUI; GUI nhắc so khớp trước khi Đồng ý.
- Tối đa 3 yêu cầu chờ cùng lúc; tối đa 5 lần `POST /pair` mỗi IP mỗi phút; yêu cầu hết hạn sau 2 phút.
- App bỏ ô nhập token. Token đã lưu của bản cũ vẫn dùng được, không phải ghép lại.
- GUI bỏ nút "Thêm thiết bị" (token thủ công) và "Đổi token"; muốn cấp lại thì xóa thiết bị rồi ghép nối lại. `GATEWAY_TOKEN` từ biến môi trường vẫn được nhập như cũ.

## Quy tắc chung

- File < 200 dòng; code gateway mới vào module riêng (`pairing.py`), không nhồi vào `app.py`.
- Gateway: `uv run pytest` trong `server/voice-gateway` pass. App: `./gradlew assembleDebug testDebugUnitTest` pass.
- Commit chỉ đổi gateway dùng `feat(server):` và không tăng version app (như các commit server trước). Commit phase 3 tăng version và ghi changelog `0.17.0` mô tả cả hai phía, kèm câu "cần cập nhật gateway trên PC".

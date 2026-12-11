# Phase 1 — Gateway: endpoint ghép nối

## Context Links
- [plan.md](plan.md) · [app.py](../../server/voice-gateway/voice_gateway/app.py) · [device_store.py](../../server/voice-gateway/voice_gateway/device_store.py) · [device_auth.py](../../server/voice-gateway/voice_gateway/device_auth.py) (`client_ip`, `RateLimiter`) · [config.py](../../server/voice-gateway/voice_gateway/config.py)

## Overview
- Priority: cao (mọi phase sau dựa vào API này). Status: Pending.
- Thêm hai endpoint không cần token: `POST /pair` và `GET /pair/{pair_id}`. Chỉ hoạt động khi GUI mở cửa sổ ghép nối.

## Key Insights
- Gateway chỉ đọc `devices.json` và tự nạp lại khi file đổi (`reload_if_changed`). Duyệt = GUI thêm thiết bị có `token_sha256` khớp yêu cầu; gateway nhận ra qua `DeviceStore.by_hash`.
- `client_ip` đã lấy IP thật từ `CF-Connecting-IP` khi cloudflared gọi từ loopback: dùng lại cho giới hạn theo IP và hiển thị trên GUI.
- Cloudflare cắt request sau ~100 s: long-poll tối đa 25 s.

## Requirements
- `POST /pair` body `{"name": str ≤ 40}`. Trả 200 `{"pair_id", "code", "expires_in"}`.
  - 403 `pairing_closed` nếu `pairing.json.open_until` đã qua hoặc không có file.
  - 429 `pairing_busy` nếu đã có 3 yêu cầu chờ; 429 `rate_limited` nếu IP gọi > 5 lần/phút (có `Retry-After`).
- `GET /pair/{pair_id}?wait=0..25`: chờ tới khi đổi trạng thái hoặc hết `wait`.
  - `{"status": "pending"}` · `{"status": "approved", "token": "tgw_..."}` (chỉ một lần, sau đó xóa) · `{"status": "denied"}` · 404 `pair_not_found` (không có hoặc đã hết hạn).
- `pair_id` = `secrets.token_urlsafe(16)`; `code` = 6 chữ số từ `secrets.randbelow`; token = `new_token()`.
- Ghi từ chối vào `denied.log` qua `ActivityLog.record_denied` với lý do `pairing_closed`/`pairing_busy`.
- Không ghi token thô ra đĩa hay log.

## Architecture
- Module mới `voice_gateway/pairing.py` (< 200 dòng):
  - `PairRequest` (dataclass: id, name, ip, code, token, token_sha256, created, expires).
  - `PairingBook`: dict trong RAM + `pairing_open()` đọc `pairing.json` (GUI ghi) + `denied_ids()` + `write_requests()` ghi `pair-requests.json` (chỉ id, name, ip, code, token_sha256, created, expires) bằng `atomic_write_json`.
  - `status(pair_id)`: hết hạn → xóa; hash có trong `DeviceStore` → approved (xóa khỏi book); id trong `denied` → denied.
  - `register_pairing_routes(app, book, devices, activity)` khai báo 2 route.
- `config.py`: thêm `pairing_path` (`pairing.json`) và `pair_requests_path` (`pair-requests.json`).
- `app.py`: tạo `PairingBook`, gọi `register_pairing_routes`. Không thêm `dependencies=auth` cho 2 route này.
- `device_store.py`: thêm `add_with_hash(name, token_sha256)` (dùng ở phase 2) — tách phần tạo `Device` dùng chung với `add` để không lặp.

## Related Code Files
- Tạo: `voice_gateway/pairing.py`, `tests/test_pairing.py`.
- Sửa: `voice_gateway/app.py`, `voice_gateway/config.py`, `voice_gateway/device_store.py`, `tests/conftest.py` (nếu cần helper mở cửa sổ ghép nối).

## Implementation Steps
1. `config.py`: hai property đường dẫn.
2. `device_store.py`: `add_with_hash`, refactor `add` dùng chung.
3. `pairing.py`: dataclass, `PairingBook`, giới hạn theo IP (dùng lại `RateLimiter(5)` với khóa là IP).
4. Long-poll: vòng `asyncio.sleep(0.5)` tới `wait`, kiểm tra `status()`; thoát sớm khi client ngắt.
5. `app.py`: nối vào.
6. Test (mục dưới), rồi `uv run pytest`.

## Todo List
- [ ] Đường dẫn trong `Settings`
- [ ] `DeviceStore.add_with_hash`
- [ ] `pairing.py` + route
- [ ] Nối vào `create_app`
- [ ] `tests/test_pairing.py`

## Success Criteria
- Test: cửa sổ đóng → 403; mở → 200 có code 6 số; yêu cầu thứ 4 → 429; IP thứ 6 lần/phút → 429.
- Test: thêm thiết bị bằng hash → GET trả approved + token; GET lần nữa → 404; token đó gọi `/health` được.
- Test: id trong `denied` → denied; quá hạn → 404; `pair-requests.json` không chứa token thô.
- Test cũ trong `tests/` vẫn pass.

## Risk Assessment
- Endpoint không xác thực lộ ra internet → chặn bằng cửa sổ 2 phút, giới hạn IP, trần 3 yêu cầu.
- Trùng giờ đồng hồ giữa GUI và gateway: cùng một máy, dùng giờ UTC ISO như `device_activity`.
- Long-poll giữ worker: FastAPI async, chỉ `asyncio.sleep`, không chặn.

## Security Considerations
- Token thô chỉ trong RAM, trả một lần cho người giữ `pair_id` 128-bit.
- Tên thiết bị do phía gọi khai: cắt độ dài, bỏ ký tự điều khiển trước khi ghi file.
- Không thêm route nào khác vào danh sách không cần token.

## Next Steps
- Phase 2 dùng `pairing.json`, `pair-requests.json`, `add_with_hash`.

# Phase 2 — GUI: ghép nối và duyệt yêu cầu

## Context Links
- [plan.md](plan.md) · [phase-01](phase-01-gateway-pairing-endpoints.md) · [devices_panel.py](../../server/voice-gateway/voice_gateway/gui/devices_panel.py) · [device_dialogs.py](../../server/voice-gateway/voice_gateway/gui/device_dialogs.py) · [main_window.py](../../server/voice-gateway/voice_gateway/gui/main_window.py) (`_tick` mỗi 1 s)

## Overview
- Priority: cao. Status: Pending. Phụ thuộc phase 1.
- Tab Thiết bị có nút **Ghép nối thiết bị**: mở cửa sổ 2 phút, hiện đếm ngược. Có yêu cầu mới thì cửa sổ GUI nổi lên và hiện hộp duyệt.

## Key Insights
- `MainWindow._tick` đã gọi `panel.refresh()` mỗi giây: đọc `pair-requests.json` ở đó (so `mtime/size` như `DeniedPanel`).
- GUI là bên ghi `devices.json` và `pairing.json`; không ghi `pair-requests.json`.

## Requirements
- Nút **Ghép nối thiết bị** → ghi `pairing.json` `{"open_until": now+120s, "denied": [...]}`; nhãn "Đang chờ thiết bị… 1:45" và nút **Dừng** (ghi `open_until` = now).
- Yêu cầu mới (id chưa từng hiện) → `root.deiconify()`, `lift()`, `bell()`, rồi hộp thoại:
  - Tên thiết bị, IP, mã 6 số cỡ chữ lớn; dòng nhắc "Chỉ đồng ý khi mã này giống mã trên điện thoại".
  - **Đồng ý** → `store.add_with_hash(name, token_sha256)`; nếu trùng tên thì thêm hậu tố " (2)".
  - **Từ chối** hoặc đóng hộp → thêm id vào `pairing.json.denied`.
- Yêu cầu hết hạn khi hộp còn mở → đóng hộp, báo "Yêu cầu đã hết hạn".
- Bỏ nút **Thêm thiết bị** (token thủ công) và **Đổi token**; xóa `TokenDialog` nếu không còn chỗ dùng. Giữ Sửa, Khóa/Mở khóa, Xóa.
- `DeniedPanel.REASONS` thêm `pairing_closed` "Ghép nối chưa mở", `pairing_busy` "Quá nhiều yêu cầu ghép nối".

## Architecture
- Module mới `gui/pairing_panel.py`: thanh trạng thái ghép nối + theo dõi `pair-requests.json` + gọi hộp duyệt. Giữ `devices_panel.py` < 200 dòng.
- `gui/device_dialogs.py`: thêm `PairApprovalDialog` (thay chỗ `TokenDialog`).
- Hàm đọc/ghi `pairing.json` đặt trong `voice_gateway/pairing.py` (phase 1) để gateway và GUI dùng chung một định dạng.

## Related Code Files
- Tạo: `gui/pairing_panel.py`.
- Sửa: `gui/devices_panel.py`, `gui/device_dialogs.py`, `gui/main_window.py`, `voice_gateway/pairing.py`.
- Test: thêm vào `tests/test_pairing.py` phần đọc/ghi `pairing.json` và logic "yêu cầu nào là mới" (không test widget tkinter).

## Implementation Steps
1. Hàm `open_pairing(path, seconds)`, `close_pairing(path)`, `deny(path, pair_id)` trong `pairing.py`.
2. `PairApprovalDialog`.
3. `PairingPanel` gắn trên đầu tab Thiết bị; `refresh()` gọi từ `_tick`.
4. Bỏ nút cũ, sửa `REASONS`.
5. Chạy GUI thật: bấm ghép nối, gọi `POST /pair` bằng `curl` từ máy khác, duyệt, `GET /pair/{id}` ra token.

## Todo List
- [ ] Hàm `pairing.json` dùng chung
- [ ] `PairApprovalDialog`
- [ ] `PairingPanel` + nối `_tick`
- [ ] Bỏ Thêm thiết bị / Đổi token
- [ ] Test logic + thử GUI bằng curl

## Success Criteria
- Bấm ghép nối → `curl POST /pair` trả 200; sau 2 phút trả 403.
- Đồng ý → thiết bị mới xuất hiện trong danh sách; `GET /pair/{id}` trả token; token gọi được `/v1/voices`.
- Từ chối → `GET` trả denied. GUI thu nhỏ vẫn nổi lên khi có yêu cầu.

## Risk Assessment
- Hộp thoại modal chặn `_tick` → dùng `Toplevel` không modal, hoặc chạy `_tick` tiếp trong khi hộp mở; chọn cách không chặn.
- Nhiều yêu cầu cùng lúc (tối đa 3) → xếp hàng, hiện lần lượt.

## Security Considerations
- Người duyệt là người ngồi ở PC; mã 6 số chống duyệt nhầm khi kẻ lạ gửi yêu cầu cùng lúc.
- Không hiện hay ghi token thô ở GUI.

## Next Steps
- Phase 3: app.

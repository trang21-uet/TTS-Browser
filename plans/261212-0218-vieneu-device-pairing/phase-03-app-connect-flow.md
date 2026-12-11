# Phase 3 — App: nút Kết nối

## Context Links
- [plan.md](plan.md) · [phase-01](phase-01-gateway-pairing-endpoints.md) (API) · [DESIGN.md](../../DESIGN.md) (mục Cài đặt → VieNeu, `AppTextField`) · [PRODUCT.md](../../PRODUCT.md) (mục 8, mục VieNeu)
- Code: `tts/vieneu/VieneuTtsClient.kt`, `tts/vieneu/VieneuHttp.kt`, `ui/settings/VieneuSettingsViewModel.kt`, `ui/settings/VieneuUiState.kt`, `ui/settings/VieneuSettingsSection.kt`, `data/settings/SettingsRepository.kt`

## Overview
- Priority: cao. Status: Pending. Phụ thuộc phase 1–2 đã chạy trên PC.
- Version: **MINOR** 0.16.0 → **0.17.0**, `versionCode` 24 → 25.
- Bỏ ô Token; thêm nút **Kết nối với máy tính**, hiện mã 6 số trong lúc chờ duyệt.

## Key Insights
- Token đã lưu ở `VIENEU_TOKEN` (credentials riêng, không vào bản sao lưu): giữ nguyên chỗ lưu, chỉ đổi cách có token.
- `fetch()` và `requireSuccess()` trong `VieneuHttp.kt` dùng lại được; lỗi `{"code","message"}` của gateway đã thành `VieneuException`.
- Người dùng đã có token: vào màn thấy "Đã kết nối" như cũ, không phải ghép lại.

## Requirements
- Trạng thái kết nối (`ConnectionState`) thêm: `Pairing(code)`; lỗi mới: bị từ chối, hết hạn, ghép nối chưa mở, gateway cũ (404 ở `/pair`).
- Bấm **Kết nối với máy tính** → `POST /pair` với `Build.MANUFACTURER + MODEL` (cắt 40 ký tự) → hiện:
  - "Mã xác nhận **123 456**. Trên máy tính, bấm Đồng ý nếu thấy cùng mã." + nút **Hủy**.
- Lặp `GET /pair/{id}?wait=25` (timeout đọc OkHttp ≥ 30 s) tới khi approved/denied/404 hoặc người dùng Hủy/rời màn (hủy coroutine).
- Approved → `setVieneuToken(token)` → `health()` → `Connected` → nạp danh sách giọng.
- Câu lỗi (theo mục Câu chữ của DESIGN.md):
  - `pairing_closed`: "Máy tính chưa mở ghép nối. Trên trình quản lý gateway, bấm Ghép nối thiết bị rồi thử lại."
  - denied: "Máy tính đã từ chối thiết bị này."
  - 404/hết hạn: "Yêu cầu đã hết hạn. Hãy thử lại."
  - không tới được gateway: dùng lại `vieneu_error_unreachable`.
- Đã kết nối: hiện nút Text **Ghép nối lại** (xóa token, chạy lại luồng) cho trường hợp thiết bị bị xóa trên PC (401).
- Lỗi 401 khi đang dùng: thông báo gợi ý "Ghép nối lại".

## Architecture
- `tts/vieneu/VieneuPairing.kt` (mới): `class VieneuPairingClient(http, baseUrl)` với `suspend fun start(name): PairTicket` và `suspend fun poll(id): PairStatus`; parse JSON tại đây (hoặc `VieneuJson.kt` nếu còn chỗ dưới 200 dòng).
- `VieneuSettingsViewModel`: thay `saveAndCheck(token)` bằng `connect()` / `cancelConnect()` / `repair()`; giữ < 200 dòng — nếu vượt, tách phần ghép nối sang `VieneuPairingController`.
- `VieneuSettingsSection.kt`: bỏ `AppTextField` token; dùng `AppButton` Primary rộng hết hàng, `InfoTable` cho địa chỉ; mã hiện trong `AppCard`. Chỉ token/component có sẵn.

## Related Code Files
- Tạo: `tts/vieneu/VieneuPairing.kt`, test `VieneuPairingTest` (MockWebServer nếu project đã có; nếu chưa, test phần parse JSON và ánh xạ lỗi).
- Sửa: `VieneuSettingsViewModel.kt`, `VieneuUiState.kt`, `VieneuSettingsSection.kt`, `res/values/strings.xml`, `app/build.gradle.kts`, `docs/project-changelog.md`, `DESIGN.md` (dòng VieNeu ở mục Cài đặt; câu "Ô bí mật (token)" giữ nếu còn ô bí mật khác, không thì bỏ), `PRODUCT.md` (mục 8 và mục VieNeu).

## Implementation Steps
1. `VieneuPairing.kt` + test parse/lỗi.
2. `ConnectionState.Pairing`, câu lỗi trong `VieneuUiState.kt` + `strings.xml`.
3. ViewModel: `connect`, `cancelConnect`, `repair`; hủy job khi `onCleared`.
4. Section UI.
5. Tăng version, changelog `## [0.17.0] - <ngày>` (`### Added` ghép nối; `### Changed` bỏ ô token, ghi rõ cần cập nhật gateway trên PC), DESIGN.md, PRODUCT.md.
6. `./gradlew assembleDebug testDebugUnitTest`, thử trên Xiaomi 13 qua `tts-server.crysp.online`.

## Todo List
- [ ] `VieneuPairingClient` + test
- [ ] Trạng thái và câu lỗi
- [ ] ViewModel
- [ ] UI
- [ ] Version, changelog, DESIGN.md, PRODUCT.md
- [ ] Build, test, thử máy thật

## Success Criteria
- Máy chưa có token: bấm Kết nối → thấy mã → Đồng ý trên PC → "Đã kết nối" và danh sách giọng, không gõ gì.
- Từ chối / chưa mở ghép nối / tắt gateway / tắt cloudflared: mỗi trường hợp ra đúng câu lỗi.
- Hủy giữa chừng: không còn request nào chạy (xem log gateway).
- Máy đã có token từ bản cũ: cập nhật app vẫn "Đã kết nối".

## Risk Assessment
- Long-poll qua Cloudflare bị cắt sớm hoặc trả 524 → coi là `pending`, gọi lại; tổng thời gian chờ ≤ 2 phút.
- Rời màn hình khi đang chờ → hủy; yêu cầu trên PC tự hết hạn.

## Security Considerations
- Token chỉ ghi vào kho credentials hiện có; `VieneuServer.toString()` vẫn che token.
- Không log `pair_id` hay token.

## Next Steps
- Phase 4.

# voice-gateway

Dịch vụ nhỏ đứng trước máy chủ VieNeu-TTS. App TTS Browser chỉ cần một base URL và một token, có được bằng cách ghép nối. Gateway clone giọng từ link YouTube và chuyển tiếp yêu cầu đọc sang VieNeu.

Cài và chạy VieNeu, cloudflared tunnel, xử lý lỗi: xem [docs/voice-clone-server.md](../../docs/voice-clone-server.md).

## Chạy

Cần `uv`, `ffmpeg` và `yt-dlp` trong PATH, hoặc chỉ đường qua `FFMPEG_BIN` / `YTDLP_BIN`. VieNeu phải đang chạy.

```powershell
cd server\voice-gateway
uv sync
uv run python -m voice_gateway.gui  # cửa sổ quản lý; hoặc chạy gateway trần:
uv run python -m voice_gateway      # mặc định 127.0.0.1:8100
```

## Cửa sổ quản lý

Double-click `open-voice-gateway-manager.cmd` (có thể tạo shortcut ra Desktop), hoặc chạy `uv run python -m voice_gateway.gui`. File `.cmd` mở cửa sổ bằng `uvw` + `pythonw`, không để lại cửa sổ dòng lệnh, và **tự bật VieNeu, gateway và cloudflared** (cờ `--autostart`). Thứ gì đã có tiến trình khác phục vụ thì bỏ qua: VieNeu đang trả lời ở `VIENEU_URL`, hoặc một gateway khác đang chiếm địa chỉ gateway; VieNeu chưa nhập thư mục hoặc cloudflared chưa có lệnh cũng bỏ qua. Lý do bỏ qua ghi ở tab **Log**; lỗi khi khởi động vì thế cũng không hiện ra, nếu cửa sổ không mở thì chạy lệnh `uv run` để xem lỗi.

Cửa sổ Tkinter nền tối (Segoe UI, Consolas cho IP/lệnh/log; màu và font khai báo ở một chỗ, `voice_gateway/gui/theme.py`) gồm: hàng tiêu đề với dòng tóm tắt (*Mọi dịch vụ đang chạy*, *n/3 dịch vụ đang chạy*, *Đã tắt hết*); ba thẻ **Gateway**, **cloudflared**, **VieNeu**, mỗi thẻ có chấm trạng thái, nút Bật (màu nhấn) / Tắt (nút viền), dòng địa chỉ và dòng trạng thái; bốn tab gạch chân **Thiết bị**, **Giọng**, **Bị từ chối**, **Log**. Dòng vàng "Chưa có thiết bị nào…" hiện giữa thẻ và tab khi danh sách thiết bị trống. Cửa sổ bật DPI awareness nên chữ nét ở màn hình scale cao, và co giãn theo cỡ cửa sổ: kích thước thiết kế 1040x720 (nhân với DPI màn hình), phóng to thì chữ, icon, dòng bảng và lề tăng dần tới 1,6 lần (hệ số = cạnh nhỏ hơn của chiều rộng/cao so với kích thước thiết kế; mọi kích thước đi qua `voice_gateway/gui/scaling.py`).


- **Gateway: Bật/Tắt** chạy gateway như một tiến trình con, ở ô **Cổng** trong thẻ (1024–65535, nhớ trong `data/gui-settings.json`; mặc định lấy từ `PORT` hoặc 8100). **Kiểm tra cổng** cho biết cổng đang rảnh, đang có một voice gateway, hay bị chương trình khác chiếm; cổng bận thì không bật được gateway. Đổi cổng thì `--url http://127.0.0.1:<cổng>` trong lệnh cloudflared đổi theo. Ô cổng bị khóa khi gateway đang chạy. Đóng cửa sổ thì gateway, cloudflared và VieNeu (nếu bật từ cửa sổ) dừng theo.
- **cloudflared: Bật/Tắt** chạy lệnh trong ô của thẻ (mặc định quick tunnel `cloudflared tunnel --protocol http2 --url http://127.0.0.1:8100`; `--protocol http2` đi qua TCP 443 vì QUIC/UDP hay bị nhà mạng chặn, URL `trycloudflare.com` đổi mỗi lần bật nên chỉ hợp để thử; app dùng địa chỉ cố định qua named tunnel, xem [docs/voice-clone-server.md](../../docs/voice-clone-server.md#kết-nối-từ-app-v092)). Lệnh được nhớ trong `data/gui-settings.json`.
- **VieNeu: Bật/Tắt** chạy `python -m apps.openai_speech` bằng Python trong `.venv` của **Thư mục VieNeu**, luôn bind `127.0.0.1`, cổng lấy từ `VIENEU_URL`. **Model fine-tune** (tùy chọn) được truyền qua `VIENEU_BACKBONE`; để trống là model gốc. Hai thư mục được nhớ trong `data/gui-settings.json`. Dòng trạng thái của thẻ là `/health`, kiểm tra mỗi 5 giây. Nạp model mất khoảng 20–70 giây.
- Tab **Thiết bị**: chỉ thiết bị trong danh sách mới gọi được API.
  - *Ghép nối thiết bị* mở ghép nối trong 2 phút (đếm ngược bên cạnh nút, *Dừng* để đóng sớm). Trong app bấm **Kết nối với máy tính**; cửa sổ quản lý tự nổi lên với hộp duyệt: tên thiết bị, IP và mã 6 số. Chỉ bấm *Đồng ý* khi mã giống mã trên điện thoại; *Từ chối* hoặc đóng hộp là từ chối. Trùng tên thì thêm " (2)". Yêu cầu hết hạn khi hộp còn mở thì hộp tự đóng. Không có nút tạo hay đổi token thủ công: muốn cấp lại thì xóa thiết bị rồi ghép nối lại.
  - *IP được phép*: mỗi dòng một IP hoặc dải CIDR, để trống là mọi IP. IP điện thoại đổi theo wifi/4G, nên chỉ đặt khi IP cố định (wifi nhà có IP tĩnh, VPN).
  - Cột **Thao tác** ghim ở cuối bảng, mỗi dòng ba nút biểu tượng (rê chuột để xem tên): *Sửa* (bút chì, hoặc bấm đúp dòng), *Khóa / Mở khóa* (ổ khóa vàng; thiết bị đang khóa hiện ổ khóa mở màu xanh), *Xóa* (thùng rác). Khóa và xóa có hiệu lực ngay, không cần tắt gateway.
  - Cột IP gần nhất, lần gọi gần nhất và số lần gọi đọc từ `data/device-activity.json`.
- Tab **Giọng**: mọi giọng VieNeu có, cột *Loại* cho biết nguồn gốc, cột *Trạng thái* là Hiện/Ẩn. Danh sách của VieNeu đọc lại mỗi 5 giây. Nút **Thêm giọng** ở trên bảng; cột **Thao tác** ghim ở cuối bảng gồm sáu nút biểu tượng: *Nghe thử* (play), *Nghe mẫu gốc* (sóng âm), *Sửa* (bút chì), *Đổi tên* (con trỏ chữ), *Ẩn / Hiện* (mắt), *Xóa* (thùng rác). Giọng Fine-tune và Mặc định chỉ dùng được *Nghe thử* và *Ẩn / Hiện*, các nút còn lại mờ đi. Nguồn, mốc, khử nhiễu và giờ tạo của giọng clone xem trong hộp *Sửa*.
  - *Clone*: giọng đã clone và lưu trên máy này, trong `data/voices/` (clip mẫu + metadata). Gateway tự clone lại khi VieNeu khởi động lại.
  - *Clone (chưa lưu)*: giọng clone VieNeu đang giữ trong bộ nhớ nhưng máy này không có đoạn mẫu (ví dụ clone bằng thư mục dữ liệu khác); sẽ mất khi VieNeu khởi động lại. *Sửa* để clone lại từ nguồn và lưu, hoặc *Xóa*.
  - *Fine-tune*: giọng đi kèm model fine-tune (`voices_v3_turbo.json` trong thư mục model). *Mặc định*: giọng có sẵn của VieNeu. Hai loại này chỉ nghe thử được.
  - *Thêm giọng*: nguồn là link YouTube hoặc file audio trên máy (*Chọn file…*), mốc bắt đầu (để trống = tự tìm đoạn nói), khử nhiễu, và xác nhận được phép dùng giọng. Cắt mẫu 3–8 giây rồi clone lên VieNeu, nên VieNeu phải đang chạy.
  - *Sửa*: đổi nguồn hoặc mốc thì cắt và clone lại; chỉ đổi tên hoặc khử nhiễu thì dùng lại clip đã lưu.
  - *Đổi tên*, *Xóa*: có hiệu lực ngay, kể cả khi VieNeu đang tắt. App đang chọn tên cũ sẽ phải chọn lại giọng. Để VieNeu quên tên cũ ngay, VieNeu cần route `DELETE /v1/voices/{name}` (xem [docs/voice-clone-server.md](../../docs/voice-clone-server.md#xóa-giọng-đã-clone-qua-api)); thiếu route thì tên cũ còn tới khi VieNeu khởi động lại.
  - *Ẩn / Hiện* (mọi loại giọng): cột *Trạng thái* cho biết giọng có hiện trong danh sách giọng của app không; giọng ẩn có tên màu xám và nhãn *Ẩn*. Gateway bỏ giọng ẩn khỏi `GET /v1/voices`, nhưng vẫn đọc được bằng giọng đó, nên app đang chọn giọng vừa ẩn vẫn đọc tiếp. Danh sách lưu ở `data/hidden-voices.json`, có hiệu lực ở lần app tải lại danh sách giọng, không cần tắt gateway. Đổi tên giữ trạng thái ẩn; xóa thì bỏ tên khỏi danh sách ẩn.
  - *Nghe thử*: phát câu mẫu do VieNeu đọc bằng giọng đó (cùng file nghe thử app dùng, trong `data/demos/`; chưa có thì VieNeu tạo, cần VieNeu đang chạy). *Nghe mẫu gốc*: phát đoạn audio gốc đã cắt để clone, để so sánh.
- Tab **Bị từ chối**: 200 request bị từ chối gần nhất (sai token, thiết bị bị khóa, IP chưa cho phép, gọi quá nhiều, ghép nối chưa mở, quá nhiều yêu cầu ghép nối) từ `data/denied.log`.
- Tab **Log**: output của gateway, cloudflared và VieNeu. Các dòng `GET /health` và `GET /v1/voices` trả 200 của VieNeu bị ẩn: đó là cửa sổ này tự kiểm tra VieNeu mỗi 5 giây; khi lỗi thì vẫn hiện. Ô **Tìm** ở đầu tab (Ctrl+F từ bất kỳ đâu trong cửa sổ) tô mọi kết quả, không phân biệt hoa thường; Enter/Shift+Enter hoặc nút Sau/Trước để nhảy, Esc để xóa. Tên nguồn `[gateway]`, `[cloudflared]`, `[vieneu]` có màu riêng. Log chỉ tự cuộn xuống khi đang ở cuối; cuộn lên đọc thì giữ nguyên chỗ.

Cửa sổ ghi `devices.json` và `pairing.json`, gateway chỉ đọc hai file này (và ghi `pair-requests.json`, cửa sổ chỉ đọc), nên có thể sửa thiết bị khi gateway đang chạy (kể cả gateway chạy bằng lệnh riêng).

| Biến | Mặc định | Ý nghĩa |
|---|---|---|
| `GATEWAY_TOKEN` | trống | Chỉ để chuyển từ bản cũ: nếu chưa có `data/devices.json`, token này được nhập thành thiết bị "GATEWAY_TOKEN" |
| `RATE_LIMIT_PER_MINUTE` | `600` | Số request tối đa mỗi thiết bị mỗi phút (mỗi câu đọc là một request); `0` để tắt |
| `PREPARE_VOICE_DEMOS` | `1` | `1`: khi khởi động, tạo sẵn file nghe thử cho mọi giọng chưa có (mỗi giọng vài giây GPU). `0`: chỉ tạo khi app xin |
| `VIENEU_URL` | `http://127.0.0.1:8000` | Địa chỉ VieNeu |
| `VIENEU_API_KEY` | trống | Khóa VieNeu, nếu VieNeu có đặt `VIENEU_API_KEY` |
| `GATEWAY_DATA_DIR` | `server/voice-gateway/data` | Nơi lưu mẫu giọng và metadata |
| `HOST`, `PORT` | `127.0.0.1`, `8100` | Không bind `0.0.0.0`; ra điện thoại bằng cloudflared tunnel |
| `SAMPLE_SEARCH_WINDOW` | `45` | Số giây đầu video dùng để tìm đoạn mẫu khi không có mốc |
| `DOWNLOAD_TIMEOUT`, `ENROLL_TIMEOUT`, `SPEECH_TIMEOUT` | `120`, `90`, `60` | Giây |

## API

Mọi endpoint, trừ hai endpoint ghép nối, cần `Authorization: Bearer <token của thiết bị>`. Lỗi trả về `{"code", "message"}`: 401 `unauthorized`, 403 `device_disabled` / `ip_not_allowed`, 429 `rate_limited` (kèm `Retry-After`).

| Endpoint | Việc |
|---|---|
| `POST /pair` | Không cần token. `{"name"}` (≤ 40 ký tự) → `{"pair_id", "code", "expires_in"}`. Chỉ nhận khi cửa sổ quản lý đang mở ghép nối: không thì 403 `pairing_closed`; đã có 3 yêu cầu chờ thì 429 `pairing_busy`; quá 5 lần mỗi IP mỗi phút thì 429 `rate_limited` |
| `GET /pair/{pair_id}?wait=0..25` | Không cần token. Chờ tối đa `wait` giây tới khi có trả lời: `{"status": "pending"}`, `{"status": "approved", "token"}` (chỉ một lần), `{"status": "denied"}`; hết hạn (2 phút) hoặc không có thì 404 `pair_not_found` |
| `GET /health` | Gateway và VieNeu đều chạy thì trả 200; VieNeu tắt thì trả 503 `vieneu_offline` |
| `POST /voices/from-youtube` | `{"url", "name", "start_seconds"?, "consent": true, "denoise"?}` → `{"voice", "sample_url", "sample_start", "sample_end"}` |
| `GET /voices/{id}/sample` | WAV của đoạn mẫu đã cắt, để nghe thử |
| `GET /v1/voices` | Danh sách giọng của VieNeu, trừ giọng bị ẩn trong cửa sổ quản lý; giọng clone có `"cloned": true` |
| `GET /v1/voices/demo?voice=<tên>` | WAV 24 kHz đọc một câu mẫu bằng giọng đó, để nghe thử. Tạo sẵn khi khởi động và ngay sau khi clone, lưu trong `data/demos/`; giọng chưa có file thì tạo khi được xin. Clone lại cùng tên thì file cũ bị xóa |
| `POST /v1/audio/speech` | Chuyển thẳng sang VieNeu, stream audio (`wav` hoặc `pcm`) |

Clone giọng:

- Không có `start_seconds`: tải 45 giây đầu, rồi chọn đoạn nói liên tục dài nhất (ngắt ở chỗ lặng dưới -35 dB, kéo dài từ 0,5 giây), cắt tối đa 8 giây.
- Nếu audio chạy liền hơn 20 giây không có chỗ ngắt (thường do nhạc nền), gateway trả `sample_no_pauses` và yêu cầu nhập mốc. Tải một đoạn mất gần bằng độ dài đoạn đó (90 s audio tải mất 50 s).
- Có `start_seconds`: lấy 8 giây kể từ mốc đó.
- Đoạn có ít hơn 3 giây tiếng nói thì bị từ chối.

Gọi lại với cùng tên và mốc khác thì giọng cũ bị thay. Gateway không nhận biết được có mấy người nói, nên hãy chọn đoạn chỉ có một người.

VieNeu chỉ giữ giọng clone trong bộ nhớ. Gateway lưu đoạn mẫu vào `data/voices/` và tự clone lại khi VieNeu khởi động lại.

## Test

```powershell
uv run pytest                      # không cần mạng, VieNeu hay YouTube
$env:E2E_YOUTUBE_URL = "<video giọng của bạn>"
uv run pytest -m e2e -s            # chạy thật: yt-dlp + ffmpeg + VieNeu
```

Chỉ dùng giọng của chính bạn hoặc giọng đã được phép dùng.

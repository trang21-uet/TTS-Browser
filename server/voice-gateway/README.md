# voice-gateway

Dịch vụ nhỏ đứng trước máy chủ VieNeu-TTS. App TTS Browser chỉ cần một base URL và một token. Gateway clone giọng từ link YouTube và chuyển tiếp yêu cầu đọc sang VieNeu.

Cài và chạy VieNeu, Tailscale, xử lý lỗi: xem [docs/voice-clone-server.md](../../docs/voice-clone-server.md).

## Chạy

Cần `uv`, `ffmpeg` và `yt-dlp` trong PATH, hoặc chỉ đường qua `FFMPEG_BIN` / `YTDLP_BIN`. VieNeu phải đang chạy.

```powershell
cd server\voice-gateway
uv sync
$env:GATEWAY_TOKEN = "<chuỗi ngẫu nhiên, ít nhất 16 ký tự>"
uv run python -m voice_gateway      # mặc định 127.0.0.1:8100
```

| Biến | Mặc định | Ý nghĩa |
|---|---|---|
| `GATEWAY_TOKEN` | (bắt buộc) | Token app gửi qua `Authorization: Bearer` |
| `VIENEU_URL` | `http://127.0.0.1:8000` | Địa chỉ VieNeu |
| `VIENEU_API_KEY` | trống | Khóa VieNeu, nếu VieNeu có đặt `VIENEU_API_KEY` |
| `GATEWAY_DATA_DIR` | `server/voice-gateway/data` | Nơi lưu mẫu giọng và metadata |
| `HOST`, `PORT` | `127.0.0.1`, `8100` | Không bind `0.0.0.0`; ra điện thoại bằng `tailscale serve` |
| `SAMPLE_SEARCH_WINDOW` | `45` | Số giây đầu video dùng để tìm đoạn mẫu khi không có mốc |
| `DOWNLOAD_TIMEOUT`, `ENROLL_TIMEOUT`, `SPEECH_TIMEOUT` | `120`, `90`, `60` | Giây |

## API

Mọi endpoint cần `Authorization: Bearer <GATEWAY_TOKEN>`. Lỗi trả về `{"code", "message"}`.

| Endpoint | Việc |
|---|---|
| `GET /health` | Gateway và VieNeu đều chạy thì trả 200; VieNeu tắt thì trả 503 `vieneu_offline` |
| `POST /voices/from-youtube` | `{"url", "name", "start_seconds"?, "consent": true, "denoise"?}` → `{"voice", "sample_url", "sample_start", "sample_end"}` |
| `GET /voices/{id}/sample` | WAV của đoạn mẫu đã cắt, để nghe thử |
| `GET /v1/voices` | Danh sách giọng của VieNeu; giọng clone có `"cloned": true` |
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

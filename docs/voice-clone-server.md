# Máy chủ giọng clone (VieNeu-TTS v3 Turbo)

Tài liệu cài và vận hành máy chủ đọc truyện bằng giọng clone, chạy trên PC (RTX 3070 Ti). App Android gọi tới qua cloudflared tunnel.

> Trạng thái: Giai đoạn 1 (server VieNeu) đã chạy và đo. Giai đoạn 2 (gateway `server/voice-gateway/`) đã chạy end-to-end với YouTube và VieNeu thật; chất lượng giọng clone từ YouTube chờ người dùng nghe. Giai đoạn 3 (app, v0.9.2) đã build và qua unit test, **chưa thử trên điện thoại**.

## Phiên bản đã kiểm chứng

| Thành phần | Giá trị |
|---|---|
| Repo | `pnnbao97/VieNeu-TTS`, commit `22dd2ef2a89bba24a77da6dbc84c75f7f4fda05b` (09/11/2026) |
| Gói `vieneu` | 3.8.4 |
| Python (venv của uv) | 3.12 (theo `.python-version` của repo) |
| torch / torchaudio | 2.8.0+cu128 |
| transformers | 4.57.6 |
| Thư mục cài | `D:\vieneu-server` (ngoài repo TTS-Browser; ban đầu ở `E:\Code\Personal\vieneu-server`, chuyển vì ổ E: đầy) |

## Cài đặt

```powershell
git clone https://github.com/pnnbao97/VieNeu-TTS E:\Code\Personal\vieneu-server
cd E:\Code\Personal\vieneu-server
uv sync --extra cuda      # torch cu128 lấy từ index pytorch đã khai báo trong pyproject
uv run python -c "import torch; print(torch.cuda.is_available())"
```

Lần chạy đầu tải model từ HuggingFace vào cache người dùng. Khi tải, `transformers` cảnh báo model có dùng code từ xa (remote code). Nên ghim commit repo và không tự động cập nhật.

## Chạy server

```powershell
$env:HOST = "127.0.0.1"          # không bind 0.0.0.0
$env:VIENEU_API_KEY = "<token>"  # bắt buộc nếu bind khác loopback
uv run python -m apps.openai_speech
```

Biến môi trường chính: `VIENEU_BACKEND` (`auto|onnx|pytorch`), `VIENEU_PRECISION` (`fp32|int8`, chỉ CPU), `VIENEU_MAX_STREAMS` (GPU mặc định 16), `VIENEU_QUEUE`, `VIENEU_QUEUE_TIMEOUT` (giây, mặc định 10), `VIENEU_WATERMARK` (mặc định bật), `HOST`, `PORT` (mặc định 8000).

## API đã xác nhận (đọc `apps/openai_speech.py`)

| Endpoint | Ghi chú |
|---|---|
| `GET /health` | `{"status","backend","max_streams","active","waiting","sample_rate"}`; 503 khi scheduler GPU chết. Không cần token. |
| `GET /v1/models` | Liệt kê định dạng, tần số hỗ trợ. |
| `GET /v1/voices` | `{"data":[{"id","name","description","gender","featured","aliases"}]}`, gồm 25 giọng có sẵn và các giọng đã thêm. |
| `POST /v1/voices` | **multipart/form-data**: `name` (1–64 ký tự chữ/số/khoảng trắng/`.`/`-`/`_`), `file` (wav/mp3/flac/ogg/m4a, ≤ 20 MB), `denoise` (mặc định `true`), `description`. Trùng tên giọng có sẵn → 409. |
| `POST /v1/audio/speech` | JSON, xem bên dưới. |

`POST /v1/audio/speech`:

- `input`: 1–20.000 ký tự, server tự chia đoạn theo `max_chars` (64–512, mặc định 256).
- `voice`: tên hoặc alias; không tồn tại → 400.
- `response_format`: **chỉ `wav` (mặc định) hoặc `pcm`**. mp3/opus/aac/flac → 400. WAV được stream với header độ dài `0xFFFFFFFF` (không biết trước độ dài). PCM là s16le mono.
- `sample_rate`: 48000 (gốc) | 24000 | 16000 | 8000, resample bằng soxr.
- `stream_format`: `audio` (mặc định) hoặc `sse`.
- `speed`, `instructions`: **bị bỏ qua** (header `X-VieNeu-Ignored`). Tốc độ phải chỉnh phía client.
- Tham số lấy mẫu: `temperature` 0–2, `top_k` 1–1024, `top_p` (0,1], `repetition_penalty` 1–2.
- Quá tải: 429 kèm `Retry-After`.

Xác thực: `Authorization: Bearer <VIENEU_API_KEY>`, so sánh hằng thời gian. Nếu không đặt key thì API mở hoàn toàn.

### Điểm khác so với giả định ban đầu

1. **Giọng clone chỉ nằm trong bộ nhớ.** `POST /v1/voices` không lưu ra đĩa, nên khởi động lại server là mất. Hàm `save_voices()` của SDK mặc định ghi đè `assets/voices_v3_turbo.json` trong gói. Khi đó giọng clone thành "giọng có sẵn" và bị mất khi cập nhật gói. **Hướng xử lý:** gateway tự lưu clip mẫu đã cắt cùng metadata (gồm cờ consent), và đăng ký lại (`POST /v1/voices`) khi khởi động hoặc khi thấy giọng chưa có trên VieNeu. Không sửa code VieNeu.
2. Không có định dạng nén. Một câu 10 giây WAV 48 kHz khoảng 0,96 MB, còn 24 kHz khoảng 0,48 MB. App nên xin `sample_rate=24000` để giảm một nửa dung lượng.
3. Server đã có sẵn bearer token. Gateway vẫn cần token riêng vì app chỉ nói chuyện với gateway; VieNeu bind localhost.

## Số đo thật (14/11/2026, i5-12400F + RTX 3070 Ti, server localhost)

| Hạng mục | Kết quả |
|---|---|
| Tải model GPU, lần đầu (gồm tải từ HF) | 64,3 s |
| Tải model GPU, cache sẵn | 17,4 s |
| Tải model CPU int8 (ONNX) | 19,2 s |
| GPU, 1 luồng, đoạn ~10 s | RTF 0,41–0,45, thời gian tới byte audio đầu (TTFA) 93–390 ms (lần đầu chậm hơn) |
| GPU, 6 luồng đồng thời, mỗi đoạn ~10 s | mỗi luồng RTF 0,43–0,44; cả 6 xong trong 4,8 s (tổng thông lượng khoảng RTF 0,08) |
| CPU ONNX int8, 1 luồng, đoạn ~10 s | RTF 0,31, TTFA khoảng 210 ms |
| VRAM khi chạy | khoảng 1,5 GB ngoài phần desktop đang dùng |
| Câu có số "Chương 12: … 3,5 kg … 45.000 đồng." | 200 OK, 3,84 s audio, RTF 0,50 |

Nhận xét: trên GPU, mỗi luồng bị giới hạn ở khoảng RTF 0,4 nhưng chạy song song gần như không chậm thêm. Vì vậy app nên tiền tải nhiều câu cùng lúc (5–6 câu). Với một luồng, CPU int8 còn nhanh hơn GPU. Chất lượng int8 **chưa được nghe kiểm tra** (README cảnh báo int8 có thể méo tiếng nếu CPU không có VNNI; i5-12400F có AVX-VNNI theo thông số Intel, chưa kiểm tra trên máy).

### Thử clone (14/11/2026)

Mẫu: bản ghi 7,0 s, stereo 48 kHz, đổi sang mono, gửi cả đoạn với `denoise=true`. Mẫu không có khoảng lặng nào dưới -35 dB.

| Hạng mục | Kết quả |
|---|---|
| `POST /v1/voices` | 200, mất 20,9 s (lần đầu, gồm cả nạp bộ khử nhiễu) |
| Câu có số, 24 kHz | 3,60 s audio, RTF 0,49 |
| Đoạn ~10 s, 24 kHz | 9,52 s audio, RTF 0,41, TTFA 93 ms |

Gateway phải đặt timeout cho bước clone ít nhất 60 s.

Người dùng đánh giá lần 1 "chưa đủ tốt". Lần 2: bản ghi 18,3 s. Mức âm lượng mỗi 0,25 s không xuống dưới -30 dB, chỉ có vài chỗ trũng ở 6,0 / 7,25 / 12,5 / 14,0 s. Thử 3 biến thể, đều trả 200, RTF 0,38–0,41:

| Biến thể | Mẫu | denoise | Thời gian clone |
|---|---|---|---|
| A | 6,05–12,55 s | true | 4,4 s |
| B | 0–6,0 s | true | 1,3 s |
| A-raw | 6,05–12,55 s | false | 0,13 s |

Lần 1 mất 20,9 s chủ yếu vì phải nạp bộ khử nhiễu lần đầu. Khi đã nạp, clone chỉ mất 1–5 s.

Người dùng đánh giá lần 2: "hơi méo, chưa giống". Lần 3 dùng bản ghi đã được làm sạch: mono 44,1 kHz, đỉnh -1 dB, nền nhiễu -52 dB, không bị clip.

- **Engine tự cắt mẫu về 8 s đầu** (`_MAX_REF_SECONDS = 8.0` trong `inference_v3_turbo.py`). Gửi mẫu dài hơn là phần sau bị bỏ, không có cảnh báo. Gateway phải tự chọn đoạn ≤ 8 s.
- Đo độ giống bằng cosine giữa speaker embedding của mẫu và của audio sinh ra, dùng chính encoder của VieNeu. Encoder này cũng là thứ model dùng để clone, nên điểm có thiên lệch; chỉ dùng để so các biến thể với nhau.

| Biến thể | Mẫu | denoise | temperature | cos |
|---|---|---|---|---|
| Lần 2, A | refA (bản ghi chưa làm sạch) | true | 0,8 | 0,856 |
| Lần 2, A-raw | refA | false | 0,8 | 0,880 |
| C1 | 0–8 s, bản đã làm sạch | false | 0,8 | 0,896 |
| **C1-t06** | 0–8 s | false | **0,6** | **0,901** |
| C2 | 6,05–12,55 s | false | 0,8 | 0,890 |
| C3 | 0–8 s | true | 0,8 | 0,881 |
| Đối chứng: giọng có sẵn "Hải Đăng" | | | | 0,340 |

Kết luận tạm: với mẫu đã sạch, **tắt khử nhiễu** (`denoise=false`) cho kết quả giống hơn, và temperature thấp nhỉnh hơn một chút. Không bản nào bị clip (đỉnh -2,3 đến -3,2 dB). Cảm nhận khi nghe vẫn chờ người dùng xác nhận.

## Fine-tune LoRA (10/12/2026)

Ổ E: đầy, nên VieNeu được cài lại ở **`D:\vieneu-server`** (cùng commit `22dd2ef`, `uv sync --extra cuda --extra finetune`, peft 0.14.0, đặt `UV_LINK_MODE=copy` vì cache uv nằm trên ổ C:).

Dữ liệu: 30 phút giọng đọc của người dùng (vocals tách bằng Demucs), xử lý theo các bước:

1. faster-whisper large-v3 (`word_timestamps=True`, `vad_filter=True`) để lấy mốc thời gian từng từ.
2. Gộp các đoạn Whisper thành clip 4–15 s, chỉ cắt ở ranh giới đoạn nên không cắt đôi từ. Chỗ ngắt không có dấu câu được thêm "," hoặc ".".
3. Lọc: xác suất từ thấp nhất ≥ 0,30 và trung bình ≥ 0,80, `avg_logprob` ≥ -0,6; khớp ≥ 90 % âm tiết với phụ đề tự động YouTube (một ASR độc lập); nhạc nền (stem `no_vocals`) thấp hơn giọng ≥ 20 dB.
4. Kết quả: giữ 150 / 188 clip, tổng 23,8 phút. Lỗi chính tả mà cả hai ASR cùng mắc vẫn còn (ví dụ "trôn" thay vì "chôn").

`prepare_dataset.py` chạy CPU mất 2 phút 48 giây.

| Lần train | Bước | Thời gian | eval loss | eval acc_cb0 |
|---|---|---|---|---|
| 3 epoch, eval 4 câu | 30 | 1,5 phút | 5,11 → 4,67 | 0,12 → 0,22 |
| 10 epoch, eval 12 câu | 90 | khoảng 4 phút | 5,10 → 4,46 (vẫn giảm đều) | 0,13 → 0,26 |

Đóng gói giọng: `make_voice.py --audio clip_0018.wav` (6,6 s), chỉ lưu speaker embedding. Dùng bằng `Vieneu(mode="v3turbo", backbone_repo="finetune/output/my_voice_e10/merged")`.

So sánh độ giống: cosine với một clip thật không dùng làm mẫu (`clip_0079`), temperature 0,6.

| | Đoạn truyện | Câu có số |
|---|---|---|
| Clone thường (base, mẫu 6,6 s, không khử nhiễu) | 0,794 | 0,775 |
| Fine-tune 3 epoch | 0,757 | 0,806 |
| Fine-tune 10 epoch | 0,807 | 0,780 |

Theo chỉ số này, fine-tune ngang clone thường. Chỉ số có thiên lệch về phía clone, vì clone dùng chính embedding và mã tham chiếu đó. Nó cũng không đo được ngữ điệu và độ tự nhiên, là thứ fine-tune có thể cải thiện. Cần người dùng nghe để kết luận.

### Lần 2: transcript đã sửa tay

Người dùng sửa 122 chỗ trong `metadata.csv` bằng công cụ review local (`D:\vieneu-server\finetune\review_tool\`). Script cắt clip cũng được sửa để chỉ đặt dấu câu ở chỗ ngừng ≥ 0,2 s.

| Lần train | Bước | eval loss | eval acc_cb0 |
|---|---|---|---|
| 20 epoch, backbone | 180 | 5,12 → 4,41 (phẳng từ khoảng bước 120) | 0,12 → 0,25 |
| 20 epoch, `--target all` | 180 | → 4,39 | 0,25 |

Độ giống so với trung bình embedding của 3 clip thật (0001, 0079, 0164). Mốc đo khác lần 1 nên không so trực tiếp với bảng trên được.

| | Đoạn truyện | Câu có số |
|---|---|---|
| Clone thường | 0,839 | 0,833 |
| Fine-tune 20 epoch, backbone | 0,862 | 0,859 |
| Fine-tune 20 epoch, all | 0,845 | 0,877 |

Whisper large-v3 nghe lại các mẫu này và tìm thấy lỗi phát âm ở cả ba bản. Cả ba đều đọc sai "Chương 12".

**Người dùng chọn bản 20 epoch, chỉ backbone (`finetune/output/v2_e20/merged`).**

### Phục vụ model fine-tune qua API

Đã thêm biến `VIENEU_BACKBONE` vào `apps/openai_speech.py` (sửa local, chưa gửi upstream). Biến này trỏ tới thư mục model đã merge. Khi đó server nạp backbone fine-tune và thêm giọng `Giong cua toi` từ `voices_v3_turbo.json` của model, cạnh 25 giọng có sẵn.

```powershell
$env:VIENEU_BACKBONE = "D:\vieneu-server\finetune\output\v2_e20\merged"
uv run python -m apps.openai_speech
```

Đã kiểm tra: server sẵn sàng sau 22,9 s. `POST /v1/audio/speech` với `voice: "Giong cua toi"` trả về 7,2 s audio trong 3,3 s (lần gọi đầu).

### Xóa giọng đã clone qua API

Sửa local thứ hai trong `apps/openai_speech.py`: `DELETE /v1/voices/{name}` gọi `remove_voice` của SDK để VieNeu quên một giọng đã thêm bằng `POST /v1/voices`. Giọng có sẵn trả 409, tên không có trả 404 `unknown voice`. Tab **Giọng** của cửa sổ quản lý gateway dùng lệnh này khi xóa hoặc đổi tên. VieNeu chưa có bản sửa này thì giọng đã xóa vẫn còn trong danh sách tới khi VieNeu khởi động lại. `GET /v1/voices` có thêm trường `builtin` và `kind`: `preset` (giọng của gói vieneu), `model` (đi kèm model fine-tune qua `VIENEU_BACKBONE`), `added` (thêm bằng `POST /v1/voices`). VieNeu chưa có `kind` thì gateway đoán: giọng của gói có giới tính, giọng của model chỉ có mô tả, giọng thêm qua API không có cả hai.

Đã kiểm tra trên VieNeu thật (11/12/2026, instance riêng ở cổng 8011): thêm từ file, đổi tên, đổi khử nhiễu, cắt lại từ mốc 1 s, xóa đều cập nhật `/v1/voices` ngay; đọc bằng tên đã xóa trả 400; xóa giọng có sẵn trả 409.

## Voice gateway (Giai đoạn 2)

App không gọi VieNeu trực tiếp mà gọi qua `server/voice-gateway/` (FastAPI). Chi tiết biến môi trường và API: [server/voice-gateway/README.md](../server/voice-gateway/README.md).

```
Điện thoại ──HTTPS──▶ Cloudflare ──cloudflared tunnel──▶ gateway 127.0.0.1:8100 ──▶ VieNeu 127.0.0.1:8000
                                          │ yt-dlp + ffmpeg (cắt mẫu 3–8 s)
                                          └ data/voices/ (mẫu + metadata, cờ consent)
```

Chạy, theo thứ tự VieNeu rồi tới gateway:

```powershell
# cửa sổ 1
cd D:\vieneu-server
$env:VIENEU_BACKBONE = "D:\vieneu-server\finetune\output\v2_e20\merged"
uv run python -m apps.openai_speech
# cửa sổ 2: cửa sổ quản lý (bật/tắt gateway, cloudflared, cấp quyền thiết bị)
cd E:\Code\Personal\TTS-Browser\server\voice-gateway
uv run python -m voice_gateway.gui
```

Cách nhanh hơn: double-click `server\voice-gateway\open-voice-gateway-manager.cmd`. Cửa sổ quản lý mở ra và tự bật VieNeu, gateway và cloudflared (lần đầu nhập **Thư mục VieNeu**, **Model fine-tune** và lệnh cloudflared trong cửa sổ), không cần cửa sổ 1. Log của VieNeu nằm ở tab **Log**.

Quyền gọi gateway cấp theo thiết bị: mỗi thiết bị một token riêng, có được bằng cách **ghép nối** (xem [Ghép nối thiết bị](#ghép-nối-thiết-bị-v0190) và [README của gateway](../server/voice-gateway/README.md#cửa-sổ-quản-lý)). Không còn token dùng chung; `GATEWAY_TOKEN` cũ được nhập thành thiết bị "GATEWAY_TOKEN" ở lần chạy đầu.

Bảo mật:

- Cả hai dịch vụ chỉ bind loopback. Mọi endpoint của gateway, kể cả `/health`, đều cần token của một thiết bị đang được cho phép, trừ `POST /pair` và `GET /pair/{id}`; hai endpoint này chỉ nhận yêu cầu trong 2 phút sau khi bấm **Ghép nối thiết bị** trên PC.
- `data/devices.json` chỉ lưu SHA-256 của token. Thiết bị có thể bị khóa, xóa, hoặc chỉ cho gọi từ một số IP/dải CIDR; thay đổi có hiệu lực từ request kế tiếp, không cần khởi động lại.
- IP thật lấy từ `CF-Connecting-IP` hoặc `X-Forwarded-For`, và chỉ tin header này khi kết nối đến từ loopback (cloudflared).
- Mỗi thiết bị tối đa `RATE_LIMIT_PER_MINUTE` request/phút (mặc định 600; mỗi câu là một request), quá thì 429 `rate_limited`. Request bị từ chối ghi vào `data/denied.log`.
- Gateway không ghi log token hay văn bản truyện.
- Lỗi chỉ trả `{"code","message"}`, không có đường dẫn hay stack trace; thông báo lỗi clone của VieNeu chỉ ghi vào log.
- URL chỉ nhận `https` tới `youtube.com`, `www.youtube.com`, `m.youtube.com`, `youtu.be`, không có userinfo hay cổng lạ.
- yt-dlp chạy không qua shell, với `--ignore-config`, `--use-extractors youtube`, `--no-playlist` và `--` trước URL; có giới hạn thời gian và chỉ tải đoạn cần.
- Mẫu được tải về thư mục tạm, xóa ngay sau khi clone xong.

Ra điện thoại bằng cloudflared tunnel, xem [Kết nối từ app](#kết-nối-từ-app-v092). cloudflared chỉ kết nối ra ngoài, nên không cần mở cổng router hay sửa Windows Firewall.

### Kiểm tra với VieNeu thật (10/12/2026)

| Ca | Kết quả |
|---|---|
| Không token hoặc token sai | 401 `unauthorized` |
| `/health` khi VieNeu chạy / tắt | 200 / 503 `vieneu_offline` |
| `consent: false` | 400 `consent_required` |
| `/v1/audio/speech` qua gateway, giọng fine-tune, 24 kHz | 200 `audio/wav`, 3,44 s audio trong 1,7 s, byte đầu 10 ms |
| Giọng clone đã lưu (`ref_0018.wav`, tên có dấu) → `GET /v1/voices` | Tự clone lên VieNeu trong 4 s, `cloned: true` |
| Khởi động lại VieNeu (mất giọng clone) → gọi thẳng `/v1/audio/speech` | Gateway nhận 400, clone lại, thử lại → 200 trong 4,8 s |
| `/voices/from-youtube` với video không tồn tại | 502 `download_failed` sau 1,8 s, thư mục tạm đã xóa |

### Clone từ YouTube thật (10/12/2026)

Video của người dùng, có nhạc nền suốt video. Gọi với `denoise: false`.

| Ca | Kết quả |
|---|---|
| `start_seconds: 1797` | 200 sau 13,6 s (gồm tải đoạn 10 s). Mẫu 1797–1805 s, 8,0 s, trung bình -10,7 dB, đỉnh 0,0 dB |
| Đọc đoạn ~9 s bằng giọng vừa clone, 24 kHz | 200, 4,3 s, byte đầu 7 ms |
| `uv run pytest -m e2e` (cùng video, mốc 1797) | pass, 17,6 s |
| Không có mốc (bản đầu, cửa sổ 90 s) | Mất 50 s và lấy 0–8 s: 90 s đầu ở mức -8 đến -12 dB, không có chỗ lặng nào kể cả ở ngưỡng -25 dB |
| Không có mốc (sau khi sửa, cửa sổ 45 s) | 422 `sample_no_pauses` sau 28 s, yêu cầu nhập mốc |

Phát hiện:

- yt-dlp đọc `--ffmpeg-location` như một đường dẫn, nên gateway truyền đường dẫn đầy đủ lấy bằng `shutil.which`.
- yt-dlp 2026.10.21 cảnh báo thiếu JavaScript runtime (deno) cho YouTube, có thể thiếu một số định dạng. Vẫn tải được audio.
- Tải một đoạn bằng `--download-sections` mất gần bằng độ dài đoạn đó, nên cửa sổ tự tìm được rút xuống 45 s.
- Với video có nhạc nền, cách chọn đoạn dựa trên khoảng lặng không dùng được, và mẫu cắt ra lẫn cả nhạc. Đỉnh 0 dB cho thấy nguồn có thể đã bị clip. Muốn có giọng sạch thì cần tách giọng (như Demucs ở phần fine-tune), hiện **chưa làm** (YAGNI, chờ người dùng nghe).

Lưu ý khi thử bằng `curl` trên Git Bash: chuỗi tiếng Việt truyền bằng `-d '...'` bị sai bảng mã, nên VieNeu trả 400. Hãy ghi JSON ra file rồi gửi bằng `--data-binary @file.json`.

## Kết nối từ app (v0.9.2)

Địa chỉ gateway được **cố định lúc build** (`VIENEU_GATEWAY_URL` trong `app/build.gradle.kts`, hiện là `https://tts-server.crysp.online/`); app không có ô nhập địa chỉ hay ô token. Đổi địa chỉ thì sửa dòng đó và build lại.

Trong app: **Cài đặt → Nguồn giọng → VieNeu (máy chủ riêng)**.

1. Đưa gateway ra điện thoại bằng một **named tunnel** của cloudflared trỏ tới đúng tên miền đã build vào app. Làm một lần (cần tài khoản Cloudflare quản lý tên miền đó):
   ```powershell
   cloudflared tunnel login
   cloudflared tunnel create tts-gateway
   cloudflared tunnel route dns tts-gateway tts-server.crysp.online
   ```
   rồi đặt lệnh trong ô cloudflared của cửa sổ quản lý thành `cloudflared tunnel run --protocol http2 --url http://127.0.0.1:8100 tts-gateway` và bấm **cloudflared: Bật**. `--protocol http2` cho cloudflared đi qua TCP 443 thay vì QUIC (UDP 7844), vốn hay bị nhà mạng hoặc router chặn. Quick tunnel (`trycloudflare.com`) đổi địa chỉ mỗi lần bật nên không dùng được với app.
2. Ghép nối: trên PC bấm **Ghép nối thiết bị** (tab Thiết bị), trong app bấm **Kết nối với máy tính**, so mã 6 số ở hai bên rồi bấm **Đồng ý** trên PC. Thành công thì app hiện backend của VieNeu và danh sách giọng.
3. Chọn giọng, hoặc **Thêm giọng từ YouTube**: dán link, đặt tên, nhập mốc bắt đầu nếu video có nhạc nền, đánh dấu xác nhận có quyền dùng giọng. Nghe thử; chưa ưng thì **Thử mốc khác**.

### Ghép nối thiết bị (v0.19.0)

```
App                         Gateway                           Trình quản lý (GUI)
 │ POST /pair {name}  ───►  đang mở ghép nối?                 ghi pairing.json
 │                          sinh pair_id, mã, token (RAM)     {open_until, denied[]}
 │ ◄── {pair_id, code,      ghi pair-requests.json  ───────►  thấy yêu cầu (mỗi 1 s)
 │      expires_in}         (chỉ hash token)                  hộp thoại: tên, IP, mã
 │ GET /pair/{id}?wait=25                                     Đồng ý → devices.json
 │ ◄── pending / approved+token / denied / 404  ◄───────────  Từ chối → pairing.json.denied
```

- Mỗi file một bên ghi: gateway ghi `data/pair-requests.json`; trình quản lý ghi `data/pairing.json` và `data/devices.json`.
- Token thô chỉ nằm trong bộ nhớ của gateway tới khi trả cho người giữ `pair_id` (128 bit), một lần, rồi xóa. Trình quản lý duyệt bằng cách thêm thiết bị với `token_sha256` của yêu cầu. Gateway khởi động lại thì yêu cầu đang chờ mất, app báo hết hạn.
- Giới hạn: cửa sổ ghép nối và mỗi yêu cầu sống 2 phút; tối đa 3 yêu cầu chờ; tối đa 5 lần `POST /pair` mỗi IP mỗi phút. Long-poll giữ tối đa 25 s (Cloudflare cắt ở ~100 s); 502/504/524 từ tunnel được coi là "đang chờ".
- Mã lỗi `POST /pair`: 403 `pairing_closed` (chưa bấm Ghép nối thiết bị), 429 `pairing_busy` (đã có 3 yêu cầu chờ), 429 `rate_limited` (kèm `Retry-After`). Cả ba ghi vào `data/denied.log`. `GET /pair/{id}`: 404 `pair_not_found` khi hết hạn hoặc không có.
- Gateway cũ không có `/pair` (404) → app báo "Gateway trên máy tính cần cập nhật để ghép nối".

Cách app dùng gateway:

- Mỗi câu gọi `POST /v1/audio/speech` với `response_format=pcm`, `sample_rate=24000`, rồi tự bọc header WAV. Tiền tải 6 câu song song, cache 16 MiB trong RAM.
- Tốc độ và cao độ do ExoPlayer áp lúc phát (VieNeu bỏ qua `speed`), nên đổi tốc độ không phải sinh lại audio.
- Token nhận được khi ghép nối lưu trong DataStore riêng của app (`vieneu_credentials`), không nằm trong bản sao lưu Android. Token của bản trước 0.19.0 vẫn dùng tiếp.
- Tunnel mở gateway ra Internet: ai biết địa chỉ cũng gọi tới được, chỉ token theo thiết bị và giới hạn request chặn lại. Cloudflare giải mã TLS ở biên, nên văn bản câu đang đọc và token đi qua hạ tầng của Cloudflare.
- App chỉ kết nối HTTPS (không có cấu hình cleartext, kể cả bản debug).
- Gateway không trả lời (PC tắt/ngủ, gateway hoặc cloudflared chưa chạy) → app chuyển sang **giọng hệ thống** và thông báo một lần. Không bao giờ chuyển sang Edge.

## Xử lý lỗi thường gặp

| Hiện tượng | Nguyên nhân thường gặp | Cách xử lý |
|---|---|---|
| App báo "Không kết nối được máy chủ" | PC tắt/ngủ, gateway hoặc cloudflared chưa bật, lệnh cloudflared đang là quick tunnel thay vì named tunnel | Bật PC, VieNeu, gateway, cloudflared; kiểm tra ô lệnh cloudflared là `tunnel run … tts-gateway` |
| App báo "Máy chủ phản hồi quá lâu", log cloudflared lặp `failed to dial to edge with quic: timeout` | Mạng chặn hoặc làm rớt UDP nên kết nối QUIC tới Cloudflare liên tục đứt | Thêm `--protocol http2` vào lệnh cloudflared, tắt rồi bật lại; log phải có `Registered tunnel connection … protocol=http2` |
| 502 / 530 từ Cloudflare | Tunnel chạy nhưng gateway tắt, hoặc cloudflared đã tắt | Bật gateway; xem tab Log của cloudflared |
| 524 khi clone giọng | Cloudflare cắt request không trả lời sau khoảng 100 s | Nhập mốc bắt đầu để gateway chỉ tải đoạn ngắn |
| App báo "Máy tính không còn nhận điện thoại này" (401) | Thiết bị đã bị xóa trong cửa sổ quản lý | Bấm **Ghép nối thiết bị** trên PC, rồi **Ghép nối lại** trong app |
| App báo "Máy tính chưa mở ghép nối" | Chưa bấm **Ghép nối thiết bị**, hoặc đã quá 2 phút | Bấm nút đó trên PC rồi thử lại trong app |
| App báo "Gateway trên máy tính cần cập nhật" | Gateway trên PC là bản trước khi có ghép nối | Cập nhật repo trên PC (`git pull`), tắt rồi bật gateway |
| 403 `device_disabled` / `ip_not_allowed` | Thiết bị bị khóa, hoặc IP điện thoại ngoài danh sách cho phép | Mở khóa, hoặc để trống ô IP được phép (IP đổi theo wifi/4G) |
| 429 `rate_limited` | Quá `RATE_LIMIT_PER_MINUTE` request/phút | Tăng biến này (tiền tải 6 câu tốn nhiều request khi tua liên tục) |
| 503 `vieneu_offline` | Gateway chạy nhưng VieNeu chưa sẵn sàng (nạp model mất khoảng 20 s) | Chờ VieNeu in dòng sẵn sàng, xem `/health` của VieNeu |
| 422 `sample_no_pauses` khi clone | Video có nhạc nền liên tục, không tìm được chỗ ngắt | Nhập mốc bắt đầu của một đoạn chỉ có giọng nói |
| 502 `download_failed` | Link sai, video riêng tư hoặc yt-dlp cũ | Kiểm tra link; cập nhật `yt-dlp` |
| Giọng clone mất sau khi khởi động lại VieNeu | VieNeu chỉ giữ giọng clone trong RAM | Không cần làm gì: gateway tự clone lại từ `data/voices/` |
| Câu đầu chậm | Lần gọi đầu sau khi nạp model | Bình thường; các câu sau được tiền tải |

## Chưa xác nhận

- Chất lượng giọng clone (người dùng chưa nghe hết; giọng fine-tune đã được chọn).
- Chất lượng audio int8 so với GPU (cần nghe).
- Kết nối từ điện thoại qua cloudflared tunnel (quick hoặc named); clone giọng có vượt giới hạn 100 s của Cloudflare không.
- App trên điện thoại thật: đọc một chương bằng VieNeu, tắt gateway giữa chừng để xem dự phòng, clone giọng từ YouTube trong app.
- Chất lượng giọng clone từ video có nhạc nền (mốc 1797 s), chờ người dùng nghe. Có nên tách giọng bằng Demucs trước khi clone không.

# Prompt: cài môi trường và implement clone giọng (VieNeu-TTS v3) trên PC

Dán toàn bộ phần dưới dòng `---` vào một phiên Claude Code mở tại repo `TTS-Browser` trên PC (i5-12400F, RTX 3070 Ti).

---

## Vai trò và mục tiêu

Bạn là kỹ sư đang thêm tính năng **đọc truyện bằng giọng clone** vào app Android TTS Browser. Model chạy local trên PC này (VieNeu-TTS v3 Turbo, GPU CUDA). Người dùng gửi link YouTube của giọng mong muốn, hệ thống cắt một mẫu ngắn, clone, lưu giọng, rồi app đọc truyện bằng giọng đó.

Làm theo từng giai đoạn bên dưới, **dừng ở mỗi cổng kiểm tra** và báo kết quả thật (số đo, log, ảnh chụp). Không giả lập, không mock để qua cổng. Điều gì chưa kiểm chứng được thì nói "chưa xác nhận".

## Đọc trước khi làm

1. `CLAUDE.md` (quy tắc version và changelog), `README.md`, `docs/system-architecture.md`, `docs/code-standards.md` nếu có. Nếu có thư mục `.claude/rules` ở repo hoặc thư mục cha thì đọc và tuân thủ (YAGNI/KISS/DRY, file dưới 200 dòng, kebab-case, conventional commits).
2. Code mẫu cần hiểu: `tts/TtsEngine.kt`, `tts/edge/EdgeTtsEngine.kt`, `tts/edge/EdgeTtsClient.kt`, `tts/edge/AudioMemoryCache.kt`, `tts/FallbackTtsEngine.kt`, `di/AppContainer.kt`, `data/settings/SettingsRepository.kt` (enum `SpeechEngine`), `ui/settings/SettingsScreen.kt` + `SettingsViewModel.kt`.

## Bối cảnh kỹ thuật (đã tra cứu, mức độ chắc chắn ghi kèm)

Từ README, model card và PyPI của VieNeu-TTS (tác giả tự công bố, một số chỗ README và PyPI mâu thuẫn):

- v3 Turbo: khoảng 0,1B tham số, 48 kHz, Việt + Anh, Apache-2.0. CPU chạy ONNX, GPU (CUDA ≥ 12.8) chạy PyTorch. PyPI ghi bản 3.8.4 (10/11/2026).
- Clone: mẫu 3–8 giây, tự khử nhiễu, **không cần transcript**. `add_voice(name, wav)` lưu giọng để dùng lại; `save_voices()` ghi file giọng.
- Server tương thích OpenAI: `uv run python -m apps.openai_speech` (cổng 8000). Endpoint: `POST /v1/audio/speech`, `GET /v1/models`, `GET /v1/voices`, `POST /v1/voices` (clone từ clip tải lên), `GET /health`. `response_format="pcm"` là s16le 48 kHz mono. **Chưa xác nhận:** các định dạng khác (wav/mp3/opus), tên field của `POST /v1/voices`, xác thực, giới hạn độ dài văn bản, tham số tốc độ.
- Benchmark của tác giả: GPU RTX 3060 phục vụ 16 luồng; CPU i5 gen 12 fp32 RTF 0,55–0,62, int8 0,35 (cần VNNI).
- Docs tác giả chưa được đọc: `docs/Deploy.md`, `docs/streaming.md`, `examples/openai_speech_client.py`, `apps/openai_speech.py`. **Đọc chúng ở Giai đoạn 1** để điền các mục "chưa xác nhận".

Ràng buộc người dùng đã chốt:

- Dùng PC làm máy chạy model. PC **không bật 24/7**, nên app phải xử lý được server offline (rơi về giọng hệ thống). Chưa làm Wake-on-LAN hay máy i3 làm cổng (để giai đoạn sau, YAGNI).
- Kết nối điện thoại ↔ PC qua **Tailscale**.
- Mẫu giọng phải là giọng của chính người dùng hoặc được phép. Xem mục An toàn.

## Giai đoạn 0: kiểm tra môi trường

Báo cáo, không tự cài gì khi chưa hỏi:

```powershell
nvidia-smi
python --version; uv --version; git --version; ffmpeg -version; yt-dlp --version
```

Cần: driver hỗ trợ CUDA ≥ 12.8, Python 3.10–3.13, `uv`, `ffmpeg`, `yt-dlp`, JDK 21 + Android SDK (build app). Thiếu cái nào thì liệt kê và **hỏi người dùng trước khi cài**. Kiểm tra thêm `lscpu`/CPU-Z xem có AVX-VNNI không (cho đường CPU int8 dự phòng).

## Giai đoạn 1: dựng server VieNeu trên GPU

1. Clone `https://github.com/pnnbao97/VieNeu-TTS` vào thư mục **riêng, ngoài repo TTS-Browser** (ví dụ `E:\Code\Personal\vieneu-server`). Ghi lại commit hash và phiên bản `vieneu` vào báo cáo.
2. Làm đúng README cho đường GPU: `torch==2.8.0` / `torchaudio==2.8.0` từ `https://download.pytorch.org/whl/cu128`, `transformers==4.57.6`, rồi cài `vieneu`. Kiểm tra `torch.cuda.is_available()` là True và thấy RTX 3070 Ti.
3. Đọc `docs/Deploy.md` và `apps/openai_speech.py`, rồi điền các mục "chưa xác nhận" ở trên. Ghi kết quả vào `docs/voice-clone-server.md` (tạo mới, tiếng Việt).
4. Chạy server `apps.openai_speech`. Kiểm tra bằng `curl`: `/health`, `/v1/voices`, một lần `/v1/audio/speech` với câu tiếng Việt có số và dấu câu (ví dụ "Chương 12: Lão Trương mua 3,5 kg gạo hết 45.000 đồng.").
5. **Đo thật:** RTF của câu 10 giây trên GPU, và thời gian load model. Nếu có thể, đo cả CPU int8/fp32 để làm phương án dự phòng.
6. Thử clone bằng một file wav người dùng cung cấp (xem An toàn). Nghe lại hoặc nhờ người dùng nghe, báo nhận xét chất lượng.

**Cổng 1 (dừng và báo):** server chạy, có số RTF, biết định dạng audio và API clone. Nếu API khác nhiều so với giả định, hoặc chất lượng giọng clone kém, **dừng và hỏi** thay vì tiếp tục.

Lưu ý bảo mật: server mặc định không thấy có xác thực. Bind vào địa chỉ Tailscale hoặc localhost, không bind `0.0.0.0` ra mạng LAN rộng. Mọi thay đổi Windows Firewall hoặc cài đặt hệ thống: **hỏi người dùng trước**.

## Giai đoạn 2: voice-gateway (xử lý YouTube)

Dịch vụ Python nhỏ (FastAPI), đặt trong repo tại `server/voice-gateway/` (mỗi file dưới 200 dòng, có `pyproject.toml` và README ngắn). Đứng trước server VieNeu, app chỉ biết một base URL và một token.

- **Xác thực:** header `Authorization: Bearer <token>`; token đọc từ biến môi trường, so sánh hằng thời gian. Không log token hoặc văn bản truyện.
- `POST /voices/from-youtube` body `{ "url", "name", "start_seconds"?: number, "consent": true }`:
  1. `consent` phải là `true`, lưu cờ này cùng metadata giọng.
  2. Kiểm tra URL: chỉ `https` và host `youtube.com`, `www.youtube.com`, `m.youtube.com`, `youtu.be` (chống SSRF). Tên giọng chỉ gồm chữ, số, khoảng trắng, `-`, `_`, tối đa 40 ký tự.
  3. `yt-dlp` chỉ tải audio và chỉ đoạn cần (`--download-sections`), gọi bằng danh sách đối số, **không dùng shell**; giới hạn thời gian chạy và dung lượng; dùng thư mục tạm riêng rồi xóa khi xong.
  4. `ffmpeg` đổi sang mono wav, chọn một đoạn 3–8 giây: nếu có `start_seconds` thì cắt từ đó, nếu không thì dùng `silencedetect` chọn đoạn nói liên tục dài nhất, một người nói. Từ chối nếu đoạn quá ngắn hoặc gần như im lặng.
  5. Gửi đoạn vào `POST /v1/voices` của VieNeu (đúng format đã xác nhận ở Giai đoạn 1) và `save_voices` nếu server cần.
  6. Trả `{ "voice": name, "sample_url": ... }` để app cho nghe thử; cho phép gọi lại với `start_seconds` khác.
- `GET /v1/voices`, `POST /v1/audio/speech`: proxy thẳng sang VieNeu (stream nội dung, giữ nguyên `response_format`).
- Lỗi trả JSON rõ ràng (`code`, `message`), không lộ đường dẫn hay stack trace.
- Test (`pytest`): validator URL (có ca độc hại: `http://`, host lạ, `youtube.com.evil.com`, `@`), chọn đoạn, xác thực token, `consent=false`. Gọi `yt-dlp`/VieNeu thật cho một ca end-to-end bằng video người dùng cung cấp.

**Cổng 2:** end-to-end bằng `curl`: link YouTube → giọng mới trong `/v1/voices` → `/v1/audio/speech` ra audio nghe được.

## Giai đoạn 3: app Android

Làm trên nhánh `feat/vieneu-voice-clone`. **Không push lên `main`** (push làm đổi version sẽ tự build release, xem `docs/release-guide.md`).

1. **Refactor trước, hành vi Edge không đổi (DRY):** `EdgeTtsEngine` chứa cả vòng tiền tải + ExoPlayer playlist. Tách phần dùng chung thành một lớp nhận hàm `synthesize(sentence): ByteArray` và các tham số (số câu tiền tải, đuôi file/MIME cho `ProgressiveMediaSource`, dung lượng cache và giới hạn mỗi câu), để Edge và VieNeu cùng dùng. Cả 78 unit test hiện có phải còn pass.
2. **`tts/vieneu/VieneuTtsClient`** (OkHttp, đã có trong dự án) gọi `/v1/audio/speech` với bearer token, timeout theo từng câu, giới hạn kích thước phản hồi, ánh xạ lỗi sang `TtsEvent.Error/Failed`. **`VieneuTtsEngine`** dùng lớp dùng chung ở trên.
   - Nên ưu tiên định dạng audio nén nếu server hỗ trợ; nếu chỉ có PCM 48 kHz thì bọc header WAV. Audio 48 kHz mono 16-bit khoảng 96 KB/giây, một câu 10 giây gần 1 MB: **tăng giới hạn cache (ví dụ 16 MiB) và mỗi câu (ví dụ 8 MiB)** so với Edge (4 MiB / 2 MiB).
   - Tiền tải rộng hơn Edge (ví dụ 5–6 câu) vì sinh có thể chậm hơn thời gian phát.
   - **Tốc độ/cao độ:** VieNeu không có SSML. Áp tốc độ bằng `ExoPlayer.setPlaybackParameters(speed, pitch)` và **không đưa rate/pitch vào cache key** (audio gốc dùng lại được).
3. **Cài đặt và dữ liệu:** thêm `VieNeu` vào enum `SpeechEngine`; khóa DataStore mới `vieneuBaseUrl`, `vieneuToken`, `vieneuVoice`, `vieneuRate`, `vieneuPitch`. Khóa cũ giữ nguyên (không mất cài đặt người dùng). Token lưu trong DataStore (bộ nhớ riêng của app), nêu rõ trong tài liệu.
4. **Màn Settings (tiếng Việt, theo `docs/design-guidelines.md`):** nguồn giọng thêm "VieNeu (máy chủ riêng)"; ô URL, ô token, nút "Kiểm tra kết nối" (gọi `/health`), danh sách giọng (từ `GET /v1/voices`), nút "Thêm giọng từ YouTube" mở hộp thoại: link, tên giọng, mốc bắt đầu (tùy chọn), **checkbox xác nhận có quyền dùng giọng này**, kết quả có nút "Nghe thử" và "Thử mốc khác". Chỉ gửi dữ liệu tới máy chủ khi người dùng chọn VieNeu; giải thích rõ như đã làm với Edge.
5. **Dự phòng:** VieNeu → giọng hệ thống bằng `FallbackTtsEngine` hiện có (server offline, PC đang ngủ, timeout). **Không rơi sang Edge**, vì Edge gửi văn bản ra Microsoft mà người dùng có thể chưa chọn. Thông báo một lần khi chuyển dự phòng, thêm chuỗi vào `strings.xml`.
6. **Mạng:** ưu tiên URL HTTPS qua `tailscale serve` (cert hợp lệ trên tên `*.ts.net`), như vậy **không cần cho phép cleartext**. Nếu cần thử HTTP trong LAN, chỉ thêm `network_security_config` cho **build debug** (`src/debug`). Không bật cleartext cho bản release.
7. **Đăng ký trong `AppContainer`:** thêm nhánh `SpeechEngine.VieNeu`, và `replace` engine khi đổi URL/token/giọng như đã làm với `edgeVoice`.
8. **Test:** unit test cho client (dùng MockWebServer; thêm dependency test nếu chưa có), ánh xạ lỗi, parse danh sách giọng, đọc/ghi DataStore, logic dự phòng. Không để test phụ thuộc vào server thật.

**Cổng 3:** `./gradlew assembleDebug testDebugUnitTest lintDebug` pass. Nếu có thiết bị adb thì cài, mở app, chọn VieNeu, đọc một chương qua Tailscale, rồi tắt gateway giữa chừng để xem dự phòng. Nếu không có thiết bị, nói rõ "chưa kiểm tra trên máy thật".

## Giai đoạn 4: tài liệu, version, commit

- Cập nhật `docs/system-architecture.md` (engine mới, gateway, luồng dữ liệu, bảo mật), `docs/development-roadmap.md`, và `docs/voice-clone-server.md` (cách cài server, chạy gateway, Tailscale, biến môi trường, xử lý lỗi thường gặp).
- Đây là khả năng mới tương thích ngược, nên theo `CLAUDE.md` là **MINOR**: tăng `versionName` (`x.Y.0`) và `versionCode` đúng 1 trong `app/build.gradle.kts`, thêm mục `## [x.y.z] - 2026-11-14` vào `docs/project-changelog.md` (`### Added` / `### Changed`) **trong cùng commit có đổi code**.
- Chạy lint trước khi commit; commit theo conventional commit, mỗi commit một việc (refactor engine dùng chung / gateway / app). Không commit `.env`, token, file giọng hay audio mẫu. Chưa push; hỏi người dùng.

## An toàn và đạo đức

- Model card của VieNeu nói rõ không clone giọng người thật khi chưa được phép và không dùng để giả mạo. Chỉ dùng giọng của chính người dùng hoặc có sự đồng ý. Khi test, **xin người dùng một link video thuộc loại này**, không tự chọn video của người nổi tiếng.
- Tải audio YouTube có thể trái điều khoản dịch vụ của họ. Chỉ phục vụ mục đích cá nhân, đừng thiết kế chức năng chia sẻ hay xuất giọng.
- Không đặt thông tin cá nhân, đường dẫn máy hay token vào URL, log hay commit.

## Cách làm việc và báo cáo

- Dùng agent `planner` lập kế hoạch ngắn trong `plans/`, `tester` chạy test, `code-reviewer` rà soát sau mỗi giai đoạn nếu có sẵn; truyền cho subagent đường dẫn repo, thư mục `plans/reports/` và phạm vi file cụ thể.
- Hỏi người dùng trước khi: cài phần mềm hệ thống, sửa Windows Firewall hoặc cài đặt bảo mật, tải file ngoài kế hoạch, push.
- Cuối mỗi giai đoạn báo: **Status** (DONE / DONE_WITH_CONCERNS / BLOCKED / NEEDS_CONTEXT), **Summary** 1–2 câu, số đo và lệnh đã chạy, điều chưa xác nhận.
- Nếu một cách thử thất bại 3 lần, dừng và báo người dùng thay vì thử lại mù quáng.

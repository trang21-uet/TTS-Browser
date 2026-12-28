# TTS Browser — Kiến trúc & Công nghệ

## 1. Tech stack

| Lớp | Lựa chọn | Lý do |
|-----|----------|-------|
| Ngôn ngữ | Kotlin 2.x | Native, coroutines/Flow |
| UI | Jetpack Compose + Material 3, Navigation Compose | UI khai báo, dễ làm highlight/auto-scroll |
| Web | Android `WebView` + `androidx.webkit` | Có sẵn trên máy, hỗ trợ `evaluateJavascript`, dark mode |
| Trích nội dung | `Readability.js` (Mozilla) bundle trong `assets/` | Thuật toán reader mode của Firefox, chạy tốt trên đa số trang |
| TTS offline | `android.speech.tts.TextToSpeech` | Miễn phí, offline, dùng engine người dùng đã cài (Google TTS…) |
| TTS online | Edge TTS qua WebSocket (OkHttp) | Giọng neural vi-VN chất lượng cao, miễn phí |
| TTS máy chủ riêng | VieNeu-TTS v3 Turbo (giọng clone) qua `server/voice-gateway` (FastAPI), HTTPS + bearer token (OkHttp) | Giọng clone chạy trên PC của người dùng, văn bản không ra bên thứ ba |
| Phát audio Edge/VieNeu | Media3 ExoPlayer | Playlist theo câu (MP3 Edge, WAV VieNeu), tiền tải giới hạn trong RAM |
| Phát nền | Media3 `MediaSessionService` + `SimpleBasePlayer` | Thông báo, màn hình khóa, tai nghe — chuẩn Android |
| Lưu trữ | Room (thư viện, tiến độ, lịch sử) + DataStore Preferences (cài đặt) | Chuẩn Jetpack |
| DI | Manual DI (`AppContainer`) | Dự án nhỏ, tránh overhead Hilt (KISS) |
| Build | AGP 9.4.1 (built-in Kotlin), Gradle 9.8.2, Kotlin 2.4.21, Kotlin DSL + version catalog, JDK 21, compileSdk 37, targetSdk 36, minSdk 26 | Chuẩn mới |
| Test | JUnit5/JUnit4, Turbine, Robolectric (logic), Compose UI test (vài màn chính) | |

## 2. Sơ đồ module (single-module, chia package)

```
app/src/main/java/com/trangnx/ttsbrowser/
├── ui/
│   ├── browser/       BrowserScreen, BrowserViewModel, BrowserWebView (WebView giữ ở AppNavHost, sống qua đổi tab), BrowserAddressBar, PageLinkList, UrlInputResolver
│   ├── reader/        ReaderScreen, ReaderViewModel, ReaderText (highlight, chạm câu, tự cuộn), ReaderControls, ReaderDisplaySheet (phông, cỡ chữ, màu nền/chữ), ReaderColors, ReaderFonts, ReaderSwatches, SentenceSpans
│   ├── common/        AutoHideBars (BarsVisibility: ẩn thanh khi cuộn xuống, hiện khi cuộn lên; dùng cho trình duyệt và reader)
│   ├── library/       LibraryScreen, LibraryViewModel (mở truyện đã lưu qua ChapterLoader), DownloadChaptersSheet (sheet tải chương offline)
│   ├── settings/      SettingsScreen, SettingsViewModel (chặn quảng cáo, tự ẩn thanh công cụ, nguồn giọng, hai giọng Edge, tốc độ/cao độ); VieneuSettingsSection, VieneuSettingsViewModel, VieneuUiState, VieneuCloneDialog, SampleAudioPlayer (máy chủ, giọng, clone từ YouTube)
│   └── player/        MiniPlayerBar, PlayPauseButton, SleepTimerSheet
├── extraction/        ReadabilityExtractor, ChapterLinkFinder, TextCleaner, JsResult/RawPage, PageScriptRunner, PageWebViewSettings, ElementPicker (chọn khối để lấy hoặc bỏ), ContentRules/ContentFilter/ChapterEnds/ChapterFilter (quy tắc lọc nội dung), StoryKey, ChapterLoader/OfflineFirstChapterLoader, StoryAddress/EditionLoader (phiên bản truyện), VerificationPage, HeadlessPageLoader, AdBlocker/AdHostBlocklist (chặn host quảng cáo từ assets/ad-hosts.txt cho WebView trình duyệt và headless)
├── text/              SentenceSegmenter, Sentence, ResumePosition (khôi phục câu theo charOffset), BookTitleSuggester
├── tts/
│   ├── TtsEngine.kt          interface chung (+ TtsEvent, TtsInitException)
│   ├── FallbackTtsEngine.kt  Edge/VieNeu lỗi → hệ thống, đọc lại câu hiện tại
│   ├── system/               SystemTtsEngine, UtteranceId
│   ├── stream/               StreamingTtsEngine (tiền tải + ExoPlayer playlist dùng chung), StreamingAudioConfig, SentenceSynthesizer, AudioMemoryCache
│   ├── edge/                 EdgeTtsEngine, EdgeTtsClient (WebSocket), EdgeProtocol, EdgeTokenGenerator
│   └── vieneu/               VieneuTtsEngine, VieneuTtsClient (HTTP tới gateway), VieneuHttp (đọc phản hồi có giới hạn, ánh xạ lỗi), VieneuJson, PcmWav
├── playback/          PlaybackService (MediaSessionService), PlaybackConnection (MediaController, state cho UI), PlaybackUiState, TtsPlayer (SimpleBasePlayer), SpeechDriver, SentencePlaylist, AudioFocusHandler, BecomingNoisyReceiver, SleepTimer, ProgressTracker, AdjacentChapterLoader
├── data/
│   ├── db/            AppDatabase, entities (Book, Progress, History, Bookmark, ContentRule), DAOs
│   ├── settings/      SpeechSettings (SpeechEngine, VieneuServer, SpeechPreferences), SettingsRepository (DataStore: chặn quảng cáo, cỡ chữ, phông, nền và màu chữ reader, tự ẩn thanh, engine/giọng, tốc độ/cao độ riêng mỗi engine)
│   └── repo/          BrowsingRepository (history, bookmark), ContentRuleRepository (quy tắc lọc nội dung), LibraryRepository (truyện + tiến độ), OfflineChapterRepository (chương tải offline)
└── di/                AppContainer
```

## 3. Luồng dữ liệu

```mermaid
flowchart LR
  WV[WebView trang chương] -- evaluateJavascript Readability --> EX[ReadabilityExtractor]
  EX --> CL[TextCleaner + ChapterLinkFinder]
  CL --> CH[Chapter: title, text, nextUrl, prevUrl]
  CH --> SEG[SentenceSegmenter]
  SEG --> Q[Danh sách Sentence]
  Q --> TP[TtsPlayer - SimpleBasePlayer]
  TP --> ENG{TtsEngine}
  ENG --> SYS[SystemTtsEngine]
  ENG --> EDGE[EdgeTtsEngine -> ExoPlayer]
  ENG --> VN[VieneuTtsEngine -> ExoPlayer]
  VN -- HTTPS + token --> GW[voice-gateway trên PC]
  PAIR[Cài đặt VieNeu: Kết nối] -- POST /pair, GET /pair/id --> GW
  GW -- pair-requests.json --> GUI[Trình quản lý: Đồng ý]
  GUI -- devices.json --> GW
  GW --> VNS[VieNeu-TTS GPU]
  TP -- Player.Listener → PlaybackUiState --> RUI[ReaderScreen highlight / MiniPlayer]
  TP -- MediaSession --> NOTI[Thông báo / Lock screen / BT]
  TP -- debounce --> PR[ProgressRepository / Room]
```

## 4. Thành phần chính

### TtsEngine (interface)
```kotlin
interface TtsEngine {
    val events: Flow<TtsEvent>          // Started(index), Done(index), Error(index, code) — chỉ của lần speak hiện tại
    suspend fun init(): Result<Unit>    // lỗi: TtsInitException(EngineUnavailable | LanguageUnsupported)
    fun speak(sentences: List<Sentence>, fromIndex: Int)
    fun stop()
    fun setRate(rate: Float); fun setPitch(pitch: Float)   // áp dụng từ lần speak sau
    fun setVolume(volume: Float) {}                      // Edge áp ngay, system không hỗ trợ
    fun release()
}
```
Không có pause/resume trong interface: player pause = `stop()` + nhớ index, resume = `speak` từ câu hiện tại. Hai giọng Edge cho phép trong Settings là `vi-VN-HoaiMyNeural` và `vi-VN-NamMinhNeural`; system dùng giọng mặc định tiếng Việt của thiết bị.
- **SystemTtsEngine:** `setLanguage(vi-VN)` (thiếu dữ liệu → lỗi), queue cuốn chiếu 5 câu với `QUEUE_ADD` (nạp thêm ở mỗi `onDone`), `speak()` bị từ chối → `Failed`, `utteranceId = "<generation>:<index>"`; generation tăng mỗi `speak/stop`, event lọc theo generation ở collector (main thread) → bỏ callback trễ. Đặt `AudioAttributes(USAGE_MEDIA, CONTENT_TYPE_SPEECH)`.
- **EdgeTtsEngine:** mỗi câu → SSML escape XML (voice allowlist, rate, pitch) → `EdgeTtsClient` → MP3 → ExoPlayer playlist (`ByteArrayDataSource`, mỗi câu 1 nguồn). Cửa sổ tiền tải tối đa 3 câu gồm câu hiện tại; cache LRU RAM 4 MiB theo `(text, voice, rate, pitch)`, không lưu audio xuống đĩa. Nguồn đã phát bị gỡ cả khi queue thiếu dữ liệu rồi phát tiếp. `stop/seek/release` hủy coroutine/request, giải phóng ExoPlayer và lọc callback theo generation. ExoPlayer không tự xin audio focus; `TtsPlayer` quản lý chung. Wake mode local chỉ dùng trong thời gian phát.
- **EdgeTtsClient:** mỗi câu một WebSocket TLS tới `speech.platform.bing.com/.../readaloud/edge/v1`. Timeout toàn yêu cầu 25s, SSML tối đa 8 KiB, audio tối đa 2 MiB/câu; không có audio hoặc framing lỗi → failure. HTTP 403 có `Date` → hiệu chỉnh lệch đồng hồ rồi thử lại một lần. Timeout yêu cầu thành `IOException`; thao tác pause/seek vẫn truyền cancellation và hủy socket.
- **EdgeTokenGenerator:** `Sec-MS-GEC` v2 theo mốc Windows ticks làm tròn 5 phút, biến thể SHA-256 + CS64, đối chiếu vector độc lập từ upstream `edge-tts`. Port từ mã LGPL-3.0-only, attribution tại đầu file và bản license bundle trong `assets/licenses/edge-tts-LICENSE.txt`, `GPL-3.0.txt`. Endpoint không chính thức có thể đổi giao thức.
- **StreamingTtsEngine** (`tts/stream`): vòng tiền tải + ExoPlayer playlist dùng chung cho Edge và VieNeu. Nhận một `SentenceSynthesizer` (câu → file audio hoàn chỉnh) và `StreamingAudioConfig` (số câu tiền tải, đuôi file gợi ý, dung lượng cache, `playerAppliesSpeed`). Khi `playerAppliesSpeed = true`, audio sinh ở tốc độ gốc, ExoPlayer áp `PlaybackParameters(speed, pitch)` và cache key không chứa rate/pitch, nên đổi tốc độ không phải sinh lại.
- **VieneuTtsEngine:** `StreamingTtsEngine` với tiền tải 6 câu (mỗi luồng GPU chạy khoảng RTF 0,4, các luồng song song gần như không chậm thêm), cache LRU RAM 16 MiB, `playerAppliesSpeed = true` (VieNeu không có SSML và bỏ qua `speed`). Khi tải chương, `ChapterAudioMaker` giữ tối đa `downloadCount` = 16 câu đang sinh (cửa sổ trượt bằng `Semaphore`, khớp `VIENEU_MAX_STREAMS`) và nén mỗi câu WAV sang Ogg Opus 32 kbps bằng `OpusAudioCompressor` (MediaCodec, Android 10+; tối đa 2 bộ mã hóa cùng lúc) + `OggOpusWriter` (đóng gói Ogg theo RFC 7845) trước khi lưu; lỗi hoặc máy cũ thì lưu WAV.
- **VieneuTtsClient:** gọi gateway (`server/voice-gateway`), không gọi VieNeu trực tiếp. `POST v1/audio/speech` với `response_format=pcm`, `sample_rate=24000` (gateway/VieNeu chỉ có WAV stream không biết trước độ dài, hoặc PCM), rồi bọc header WAV (`PcmWav`). Timeout: kết nối 5 s (PC ngủ thì rơi về dự phòng nhanh), mỗi câu 30 s, `health`/`voices`/mẫu 15 s, nghe thử giọng (`GET v1/voices/demo?voice=`) 30 s, clone 150 s. Phản hồi đọc có giới hạn: PCM 8 MiB/câu, JSON 512 KiB, mẫu 4 MiB. Lỗi `{"code","message"}` của gateway thành `VieneuException`; ánh xạ sang mã `TextToSpeech` (400 → `ERROR_INVALID_REQUEST`, 504/timeout → `ERROR_NETWORK_TIMEOUT`, lỗi khác của gateway → `ERROR_SERVICE`, còn lại `ERROR_NETWORK`). URL gateway chỉ nhận http(s), không userinfo/query/fragment.
- **FallbackTtsEngine:** dùng cho cả Edge và VieNeu. VieNeu chỉ rơi về giọng hệ thống, **không rơi sang Edge** (Edge gửi văn bản ra Microsoft mà người dùng có thể chưa chọn); URL VieNeu không hợp lệ thì dùng hệ thống ngay. Thông báo dự phòng riêng cho từng engine (`playback_edge_fallback`, `playback_vieneu_fallback`). Một lần thử Edge/VieNeu trong mỗi vòng đời engine; khi init hoặc phát lỗi, release Edge rồi init system (timeout 15s), đọc lại câu hiện tại với tốc độ/cao độ đang chọn. Giữ system qua pause/seek; lần tạo engine mới có thể thử Edge lại. Thông báo một lần: snackbar khi Activity STARTED, Toast khi nền; lỗi khởi tạo system vẫn báo lỗi phát.

### TtsPlayer (SimpleBasePlayer) — Phase 4
- Bọc engine thành `Player` của Media3 → MediaSession tự xử lý thông báo, lock screen, nút tai nghe.
- **Mỗi câu = 1 MediaItem** (`buildSentencePlaylist`, title = tên chương, artist = "Câu i/n") → `seekToNext/Previous` = câu sau/trước, `seekTo(index)` = nhảy câu. UI đọc index câu từ `currentMediaItemIndex` qua `MediaController` (không cần StateFlow riêng).
- Singleton trong `AppContainer`; UI nạp chương bằng `setChapter()` rồi `PlaybackConnection` gọi `MediaController.play()` (bind `PlaybackService`, Media3 tự lên foreground khi phát). Service `onDestroy` → `player.stop()`, không release player.
- `SpeechDriver`: tạo engine khi phát lần đầu (state BUFFERING, init timeout 15s), giải phóng khi stop/lỗi/hết chương; lỗi 1 câu bỏ qua, 3 lỗi liên tiếp hoặc 90s không callback → `playerError`.
- `PlaybackConnection.release()` khi task bị gỡ (`onTaskRemoved`) để service dừng được.
- Audio focus (`AudioFocusHandler`, pause khi bị duck), mất focus tạm → suppression `TRANSIENT_AUDIO_FOCUS_LOSS`; `BecomingNoisyReceiver` → pause.
- Phase 6: nút trước/sau trên thông báo, màn hình khoá, tai nghe chuyển chương (`ChapterSkippingPlayer`, ForwardingPlayer của session; nút tua câu trong app seek theo index) → `AdjacentChapterLoader`.
- Phase 7: `configureSpeech(rate, pitch, replaceEngine)` áp cài đặt ngay; đổi nguồn/giọng release engine cũ rồi tiếp tục từ câu hiện tại, giữ ý định play/pause. `setSpeechVolume` qua `SpeechDriver` để fade Edge mà không đổi âm lượng hệ thống.

### Reader UI — Phase 5
- FAB "Đọc" → `ExtractionViewModel` trích → `openReader` (collect ở `AppNavHost`) → `ReaderViewModel.show()` → route `reader` (toàn màn hình, trên các tab). Chương chỉ vào player (`PlaybackConnection.load()`) khi bấm Play / chạm câu, hoặc khi chuyển chương từ reader lúc đang phát.
- `PlaybackConnection.state` (`PlaybackUiState`) lấy từ `Player.Listener` của `TtsPlayer`; lệnh (play/pause, chạm câu = `seekTo(i)` + `play`, câu trước/sau) qua `MediaController`.
- Mỗi đoạn 1 item `LazyColumn`, mỗi câu 1 `LinkAnnotation.Clickable`; câu hiện tại tô nền `primaryContainer`; tự cuộn theo `TextLayoutResult`, tắt khi người dùng kéo.
- Reader gửi `PageRequest` (Pick / ClearRule / ExtractWhenLoaded) cho `ExtractionViewModel` (scope Activity), chạy khi tab trình duyệt hiện lại.
- Cài đặt reader trong DataStore; `AppContainer` áp tốc độ đã lưu vào `TtsPlayer` từ lúc tạo. Controller ngoài (thông báo, Wear…) không được đổi tốc độ.

### Settings — Phase 7
- `SettingsViewModel` đọc `speechSettings` bằng lifecycle state; UI chọn System/Edge, hai giọng Việt, tốc độ 0.5–3.0 và cao độ 0.5–2.0. Slider chỉ lưu khi nhả tay để tránh đọc lại câu liên tục; lỗi lưu hiện snackbar.
- `readerSettings.rate` phản ánh engine được chọn; tốc độ trong sheet reader và Settings cùng một nguồn dữ liệu. `rate` cũ được giữ cho system, Edge có tốc độ riêng. Giá trị không hữu hạn/không hợp lệ được đưa về mặc định hoặc giới hạn an toàn.
- Chỉ khi bật Edge mới gửi các câu đang đọc/tiền tải tới Microsoft. UI giải thích yêu cầu mạng và dữ liệu gửi đi; system là mặc định.
- VieNeu (v0.9.2, màn hình con từ v0.10.0): nguồn giọng "VieNeu (máy chủ riêng)". Khi chọn, Settings hiện dòng "Cài đặt VieNeu" mở màn hình con `settings/vieneu` (đồ thị lồng trong tab Settings, `VieneuSettingsScreen`). Màn hình này hiện địa chỉ gateway (cố định lúc build bằng `BuildConfig.VIENEU_GATEWAY_URL`), nút "Kết nối với máy tính" (từ 0.19.0: `VieneuPairingClient` gọi `POST /pair`, hiện mã 6 số trong `AppCard`, long-poll `GET /pair/{id}?wait=25` tới khi PC đồng ý, lưu token rồi `GET /health`; đã có token thì nút Text "Ghép nối lại"), danh sách giọng (`GET /v1/voices`, giọng clone có nhãn, mỗi giọng có nút nghe thử phát file demo gateway tạo sẵn), và hộp thoại "Thêm giọng từ YouTube" (link, tên, mốc bắt đầu tùy chọn, checkbox xác nhận có quyền dùng giọng; kết quả có "Nghe thử", "Thử mốc khác", "Dùng giọng này"). `AppContainer` thay engine khi đổi engine, giọng Edge, token hoặc giọng VieNeu (`engineIdentity()`).

### Trích nội dung (Phase 3)
- `assets/js/`: `Readability.js` (Mozilla 0.6.0, Apache-2.0), `extract-page.js`, `element-picker.js`.
- Mỗi lần trích: nối `Readability.js` + `extract-page.js` vào một IIFE rồi `evaluateJavascript` → chuỗi JSON (`RawPage`): text (giữ ngắt đoạn), tiêu đề, ứng viên link. Kotlin làm sạch (`TextCleaner`), chấm điểm link (`ChapterLinkFinder`), tách câu (`SentenceSegmenter`) → `Chapter` + `List<Sentence>`.
- Thứ tự: vùng đã chọn của truyện → vùng của trang web → Readability; khối cần bỏ được đánh dấu trên trang rồi xóa khỏi bản sao trước khi lấy chữ. Nội dung < 200 ký tự → lỗi, mời chọn vùng thủ công.
- `element-picker.js` cài `window.__ttsPicker`; Kotlin gọi `status/parent/selector/exclude/showExcluded/stop` qua `evaluateJavascript` (poll 500ms), không dùng JS bridge.

- Lọc nội dung (0.25.0): quy tắc ở bảng `content_rule`, phạm vi là truyện (`StoryKey`: `host/ten-truyen`) hoặc host. `Region`/`Exclude` là CSS, chỉ có tác dụng khi đọc trang. `Paragraph`/`Phrase`/`Regex` và bộ lọc tự động đầu/cuối chương (`ChapterEnds`, tắt bằng dòng `KeepEnds`) chạy trên chữ: `ContentFilter` chỉ điền `Chapter.hidden` (số thứ tự đoạn), không xóa `paragraphs`. Chương tải về vẫn lưu đủ chữ, nên bỏ quy tắc là đoạn hiện lại, và `Sentence.start`, vị trí đã lưu, audio theo câu đều còn đúng. `ChapterFilter` áp dụng ở `FilteringChapterLoader`, `ExtractionViewModel` và `ChapterAudioMaker`; `ReaderViewModel` theo dõi quy tắc để lọc lại chương đang mở và chương trong player. Quy tắc nào ẩn hết chương thì không được áp dụng.
- Tải lại sau khi đổi quy tắc CSS: `ContentRuleRepository.pageChanges` ghi phạm vi đã đổi, `ContentRulesViewModel` hỏi rồi gọi `ChapterDownloader.reload` với danh sách URL; trang mất hoặc chuyển sang chương khác thì giữ bản cũ.

### HeadlessPageLoader — Phase 6
- WebView không gắn vào UI (tạo bằng application context, hủy sau khi xong): tải URL, chờ `onPageFinished` rồi 500ms không có lần tải nào nữa (redirect, trang chờ Cloudflare), rồi chạy `ReadabilityExtractor` như tab trình duyệt (cùng quy tắc, cùng cookie). Timeout tải 15s; lỗi tải / timeout → `Reason.LoadFailed`.
- Dùng bởi `AdjacentChapterLoader` (chương trước/sau từ media player → `load` + `playFrom(0)`, một lần một lúc) và `LibraryViewModel` (mở truyện đã lưu).
- Các nơi mở chương không qua tab trình duyệt (`AdjacentChapterLoader`, `LibraryViewModel`, `ReaderViewModel.openChapter`) dùng `ChapterLoader` = `OfflineFirstChapterLoader`: có bản tải offline (`offline_chapter`, tìm theo `url` hoặc `requestedUrl`) thì tách câu từ đó, không thì `HeadlessPageLoader`. Chương đã tải luôn trả về ngay; nếu chưa có link chương sau, trang được tải ở nền (app scope) để tìm link và lưu vào `offline_chapter`: `ReaderViewModel` theo dõi `OfflineChapterRepository.nextUrl` để bật nút chương sau, `AdjacentChapterLoader` đọc lại link này khi chuyển chương. Chữ giữ nguyên bản đã tải vì audio được tìm theo đúng nguyên văn từng câu.
- Cấu hình WebView chung (`PageWebViewSettings`): JS + DOM storage bật, tắt truy cập file/content; chặn scheme khác http/https.

### Thư viện & tiến độ — Phase 6
- Không lưu nội dung chương (trừ chương đã tải offline, xem dưới): mở lại truyện = tải lại `progress.chapterUrl`, đặt câu theo `resumeIndex(sentenceIndex, charOffset)` (khớp `start` thì giữ chỉ số, không thì câu chứa `charOffset`), nạp vào player và pause. Chương đang nằm trong player thì giữ vị trí sống.
- Phiên bản truyện (0.24.0): `StoryAddress` tách URL chương thành đường dẫn truyện + phần chương; các phiên bản là những đường dẫn khác nhau đúng một đoạn trước tên truyện (`/doc-truyen/ten/`, `/doc-truyen/ai/ten/`). Trang chỉ nhận ra phiên bản khi mỗi bản có URL riêng như vậy; trang đổi bản tại chỗ mà không đổi URL thì chưa hỗ trợ. `EditionLoader` (nút chương trước/sau, thông báo, tự sang chương) đổi link sang phiên bản đang đọc trước khi tải; trang không có bản đó (`NoContent`/`TooShort`, 404, hoặc chuyển sang bản khác) thì tải link gốc, còn lỗi mạng thì báo lỗi. `ChapterDownloader` và `NewChapterScanner` dùng cùng quy tắc. Chương thay thế được lưu với `requestedUrl` là link của phiên bản đã chọn, nên mở lại không cần mạng, và lần tải sau sẽ thử lại bản đã chọn. Lựa chọn nằm ở bảng `story_preference`, khóa `host/ten-truyen`, có cả khi truyện chưa lưu.
- `VerificationPage`: trang chương bị chuyển sang trang kiểm tra người dùng (`/verify-human`, `captcha`…) hoặc có tiêu đề chờ của Cloudflare, hoặc bị khung kiểm tra che nội dung ngay tại URL của chương (chữ ngắn, có dòng như "Xác thực bảo mật") → `Reason.NeedsVerification`. App không tự vượt kiểm tra; người dùng mở trang trong tab Trình duyệt (chung cookie) rồi thử lại.
- Chương thuộc truyện nào = truyện có `progress.chapterUrl` ∈ {url, prevUrl, nextUrl} của chương (`LibraryRepository.bookOf`, Flow Room), hoặc là chương liền kề (số chương lệch tối đa 1) ở phiên bản khác của cùng truyện → đọc tiếp chương liền kề vẫn thuộc cùng truyện, không cần trạng thái "truyện đang đọc". "Lưu truyện" trùng (host, tên) thì cập nhật truyện cũ.
- Tải chương offline (v0.7.0): `ChapterDownloader` (app scope, một lần một truyện; các truyện khác chờ trong `queue`, truyện trước xong, lỗi hoặc bị dừng thì truyện sau tự chạy, truyện lỗi vào `failed` để thử lại) bắt đầu từ `progress.chapterUrl`, lặp `HeadlessPageLoader.load` → lưu `offline_chapter` → theo `nextUrl`, nghỉ 800ms giữa các trang; dừng khi đủ số chương, hết `nextUrl`, gặp URL đã đi qua, lỗi tải hoặc người dùng bấm Dừng. Chương đã có không tải lại nhưng vẫn theo `nextUrl`. Chạy trong process app (không foreground service): app bị hệ thống tắt thì dừng và mất hàng đợi, chương đã tải vẫn giữ. Bảng `offline_chapter` (Room v5, AutoMigration 4→5) có FK `bookId` CASCADE: xóa truyện xóa luôn chương đã tải. Cột `audioPending` (v10, AutoMigration 9→10): chữ được lưu trước audio nên chương có chọn giọng bắt đầu ở trạng thái chờ, xóa cờ khi đủ audio; `counts` và `urls` bỏ qua chương đang chờ. `retry(run, voice)` tải tiếp bằng giọng khác.
- `ProgressTracker` (app scope, khởi động cùng `AppContainer`): ghi khi truyện, chương đang nạp và chỉ số câu cùng một chương; tối đa 1 lần/2s, ngay khi pause/hết chương, và khi `PlaybackService` bị gỡ/hủy. `PlaybackConnection.load` đặt `loaded` trước khi đổi hàng đợi để chỉ số câu của chương mới không bị gán cho truyện của chương cũ.
- `SleepTimer` (app scope, `elapsedRealtime`, kiểm tra mỗi 15s): 15/30/45/60 phút → pause player; "hết chương" → gỡ khi chương đọc xong và chặn tự chuyển chương (`onChapterEnded()` trả true). Không có timer này, `AppContainer` gọi `AdjacentChapterLoader.openNext` khi player kết thúc chương: tự đọc tiếp chương sau, chương cuối thì dừng. Phase 7 giảm âm lượng Edge tuyến tính trong 15 giây cuối, kiểm tra mỗi giây; khi hủy hoặc hết giờ khôi phục volume 1.0 (pause trước khi khôi phục). System không hỗ trợ thay đổi âm lượng các câu đã xếp hàng nên giữ hành vi cũ.

## 5. Dữ liệu (Room)

| Bảng | Cột chính |
|------|-----------|
| `book` | id, title, host, createdAt, updatedAt, completed (v9) — unique (host, title); `updatedAt` = lần đọc gần nhất (sắp xếp thư viện); `completed` = người dùng đánh dấu truyện đã hoàn thành, `NewChapterScanner` bỏ qua |
| `progress` | bookId (PK, FK → book, xóa theo), chapterUrl (index), chapterTitle, sentenceIndex, charOffset, updatedAt |
| `history` | id, url, title, visitedAt |
| `bookmark` | id, url, title, createdAt |
| `story_preference` | storyKey (PK, `host/ten-truyen`), editionPath, editions (mỗi dòng `path<TAB>nhãn`), updatedAt — phiên bản đang đọc và các phiên bản đã thấy (v7) |
| `content_rule` | id, scope (`host/ten-truyen` hoặc host), kind, value, createdAt — unique (scope, kind, value); thay `site_rule` từ v8 (Migration 7→8 chuyển dữ liệu cũ thành `Region`) |

Schema Room export ra `app/schemas/` (Room Gradle plugin); thêm bảng ở phase sau bằng AutoMigration. Phase 2 có `history`, `bookmark` (v1); Phase 3 thêm `site_rule` (v2); Phase 6 thêm `book`, `progress` (v3). Bảng `chapter` (cache nội dung) và `book.coverUrl`/`currentChapterUrl` chưa làm: chưa có đọc offline, vị trí nằm ở `progress`.

DataStore: `engine`, `edgeVoice`, `rate` (system, giữ key cũ), `edgeRate`, `systemPitch`, `edgePitch`, `vieneuVoice`, `vieneuRate`, `vieneuPitch`, `fontSize`, `readerTheme`. Token VieNeu (`vieneuToken`) nằm ở DataStore riêng `vieneu_credentials`, bị loại khỏi sao lưu đám mây và chuyển máy (`res/xml/backup_rules.xml`, `data_extraction_rules.xml`). Khóa cũ giữ nguyên, nâng cấp không mất cài đặt. `systemVoice` chưa có lựa chọn riêng; hẹn giờ không có mặc định lưu.

## 6. Quyền & Manifest

- Đã có (Phase 4): `INTERNET`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`. Thông báo media session được miễn `POST_NOTIFICATIONS` (Android 13+) nên không xin.
- Phase 7: `WAKE_LOCK` cho ExoPlayer local wake mode. Sau: `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` (Phase 8, sideload).
- `<service android:name=".playback.PlaybackService" android:foregroundServiceType="mediaPlayback" android:exported="true">` với intent-filter `androidx.media3.session.MediaSessionService`.
- `<queries>` intent `android.intent.action.TTS_SERVICE` để liệt kê engine TTS (Android 11+).
- v0.9.2: `dataExtractionRules`/`fullBackupContent` loại token VieNeu khỏi backup. Không cho cleartext (mặc định Android), kể cả bản debug. Build debug có `applicationIdSuffix = ".debug"` để cài song song bản release.

## 7. Bảo mật

- WebView: `javaScriptEnabled=true` (cần cho trang), **không** dùng `addJavascriptInterface` cho trang bên ngoài — chỉ nhận kết quả qua callback `evaluateJavascript`.
- Không cho phép `file://` access, tắt `allowUniversalAccessFromFileURLs`.
- Không lưu cookie/mật khẩu ngoài cơ chế mặc định của WebView.
- Edge chỉ nhận văn bản câu và thông số giọng khi được bật; không gửi URL trang/cookie WebView, không ghi log văn bản. Audio cache chỉ trong RAM, bị xóa khi release engine.
- VieNeu: văn bản câu chỉ gửi tới địa chỉ gateway cố định của người dùng, và chỉ khi chọn VieNeu. Token gửi trong header `Authorization: Bearer`, lưu trong bộ nhớ riêng của app, không vào backup, `VieneuServer.toString()` che token. Gateway cấp token theo thiết bị qua ghép nối (người ở PC so mã 6 số rồi duyệt; token thô chỉ trong RAM gateway tới khi trả một lần, đĩa chỉ lưu hash), bind loopback, ra điện thoại qua cloudflared tunnel (HTTPS; mở ra Internet nên chỉ token và giới hạn request bảo vệ; Cloudflare giải mã TLS ở biên nên thấy văn bản câu và token); chi tiết ở [voice-clone-server.md](voice-clone-server.md). Clone giọng bắt buộc xác nhận quyền dùng giọng (`consent`), gateway lưu cờ này cùng mẫu.

## 8. Kiểm tra còn lại

- v0.9.2 (VieNeu): `assembleDebug testDebugUnitTest lintDebug` pass, 141 unit test (gồm MockWebServer cho client, ánh xạ lỗi, parse giọng, DataStore, trạng thái UI); lint không có lỗi, chỉ warning. **Chưa kiểm tra trên máy thật:** đọc chương qua cloudflared tunnel, tắt gateway giữa chừng để xem dự phòng, clone từ YouTube trong app.

- Phase 7: kiểm tra cuối `assembleDebug`, 78 unit tests và `lintDebug` pass; lint còn 3 warning baseline (`OldTargetApi`, `ExportedService`, `ObsoleteSdkInt`). Live endpoint trả 11.232 byte MP3 cho câu tổng hợp. Xiaomi 13 cài/mở app, cài đặt Edge Nam Minh tồn tại qua force-stop/relaunch, không crash. Giọng thật, pause/seek, mất mạng/fallback, chuyển engine khi đang đọc, phát nền và sleep fade chưa xác nhận đầy đủ.
- Phase 8: kiểm tra lỗi sẵn có `SystemTtsEngine.queueMore`: khi `speak()` từ chối đồng bộ, `Failed` được emit rồi tăng generation khiến event bị lọc bỏ; watchdog có thể chỉ báo lỗi sau 90s.

# DESIGN.md — Zen Paper

Hệ thiết kế của TTS Browser: tối giản, ấm, giống sách giấy, giảm mỏi mắt khi đọc và nghe lâu. Mọi màn hình mới hoặc sửa giao diện phải theo file này. Code nguồn của token: [ui/theme/](app/src/main/java/com/trangnx/ttsbrowser/ui/theme/); component dùng chung: [ui/common/](app/src/main/java/com/trangnx/ttsbrowser/ui/common/).

Bản thiết kế lại theo [PRODUCT.md](PRODUCT.md) nằm ở [canvas mockup](https://claude.ai/artifact/HgrVzNZqrJDbRuDBCJvM5J) (24 màn, khung 390×844). File này ghi lại quyết định của bản đó. Phần nào code chưa làm theo thì được đánh dấu **(chưa làm)**; khi làm thì bỏ dấu này trong cùng commit.

## Nguyên tắc

1. **Chữ là nhân vật chính.** Nội dung truyện luôn là serif Literata trên nền giấy; chrome (thanh, nút, nhãn) lùi lại bằng sans nhỏ và màu nhạt.
2. **Một điểm nhấn mỗi màn.** Nâu đất `primary` chỉ dành cho hành động chính (một `ButtonVariant.Primary` mỗi màn) và trạng thái đang chọn. Còn lại là mực, giấy và đường kẻ mảnh.
3. **Phẳng như giấy.** Không đổ bóng, không gradient. Phân cấp bằng màu nền `surfaceContainer*` và hairline `outlineVariant`, không dùng elevation.
4. **Một tay.** Hành động hay dùng đặt ở nửa dưới màn hình; vùng chạm ≥ 48 dp, hàng lựa chọn ≥ 64 dp (`MinRowHeight`), chạm được toàn hàng.
5. **Chuyển động trả lời thao tác.** Chỉ animate khi người dùng làm gì đó (mở sheet, hiện nút Đọc, cuộn theo câu đang đọc). Không animate trang trí.

## Màu

Bảng màu cố định, **không dùng dynamic color**. Sáng/tối theo lựa chọn **Giao diện** trong Cài đặt (mặc định theo máy); cần biết đang tối hay sáng thì đọc `LocalDarkTheme.current`, không gọi `isSystemInDarkTheme()`. Luôn đọc màu qua `MaterialTheme.colorScheme`, không viết hex trong màn hình (ngoại lệ: các nền đọc cố định trong `ReaderColors.kt`).

| Vai trò | Token | Sáng | Tối |
|---|---|---|---|
| Nền giấy | `background`, `surface` | `#FBF8F3` | `#1B1715` |
| Mực | `onBackground`, `onSurface` | `#231F1E` | `#ECE3D8` |
| Chữ phụ, icon | `onSurfaceVariant` | `#6B625C` | `#C2B6AA` |
| Nhấn (nâu đất) | `primary` / `onPrimary` | `#8C5E3C` / `#FFFFFF` | `#DDB08A` / `#46280F` |
| Highlight câu đang đọc, chip đang chọn | `primaryContainer` | `#F5E4C3` | `#4E3B24` |
| Nền chip, nút tonal | `secondaryContainer` | `#EFE7DC` | `#3A322C` |
| Thành công (đã tải, đã có audio) | `tertiary` | `#4F7A55` | `#A9C6A2` |
| Lỗi | `error` / `errorContainer` | `#A8402F` / `#F7DED7` | `#F2B8A8` / `#7D2C1C` |
| Đường kẻ mảnh | `outlineVariant` | `#E6DFD6` | `#4A423C` |
| Viền ô, đường kẻ rõ | `outline` | `#CFC6BC` | `#8C8076` |

Bậc nền (thấp → cao): `surfaceContainerLowest` → `Low` (card) → `Container` → `High` (thanh nổi, dialog) → `Highest` (ô nhập, để vẫn nổi trên dialog và thanh nổi). Nền cửa sổ trước khi Compose vẽ nằm ở `res/values*/colors.xml` (`window_background`), phải khớp với `background`.

Reader giữ các nền riêng (Sáng, Tối, Sepia, Mint, Đen) và dùng `primaryContainer` của nền đó làm màu highlight.

## Chữ

Font đóng gói sẵn trong `res/font`, **không tải font qua mạng**.

- **Literata** (serif, variable): nội dung truyện (mặc định của `ReaderFont.Default`), `display*`, `headline*`, `titleLarge` (tiêu đề màn như "Thư viện", tên truyện). `headline*` và `titleLarge` là SemiBold (600). Mỗi weight của font variable khai báo bằng `VariableResourceFont`, không dùng `Font(resId, weight, variationSettings)`: cách đó để mọi weight hiện ở 400 trên Android mới.
- **Be Vietnam Pro** (sans, 400 và 700): `titleMedium` trở xuống, nút, nhãn, danh sách, thanh điều hướng. `labelLarge` là Bold: chữ trên nút, nhãn trên ô nhập và slider, tiêu đề nhóm Cài đặt. Chưa có file 500, nên trọng lượng 500 hiển thị thành 400. Cần đậm ở chỗ khác thì dùng `FontWeight.Bold`.
- Cỡ chữ theo thang M3 (`ZenPaperTypography`), đơn vị sp để tôn trọng cỡ chữ hệ thống. Không tự đặt `fontSize` trong màn hình, trừ chữ truyện (người dùng chỉnh được).
- Chữ trong chỗ cố định (nhãn thanh tab, nhãn chương trên bìa) bọc `MaxFontScale(FixedSpaceMaxFontScale)`: theo cỡ chữ hệ thống tới 1.5 rồi dừng, 1 dòng, thiếu chỗ thì "…". Chỗ khác để chữ xuống dòng, không giới hạn.
- Viết hoa kiểu câu ("Đọc tiếp", không phải "Đọc Tiếp"). Không viết hoa toàn bộ nhãn.

## Khoảng cách và hình khối

- Khoảng cách theo `Spacing`: `xs 4` · `sm 8` · `md 12` · `lg 16` · `xl 20` · `xxl 24` · `xxxl 32` (dp). Lề màn hình 16–20 dp, giữa các nhóm 20 dp.
- Bo góc tăng theo kích thước (`MaterialTheme.shapes`): `extraSmall 6` nhãn nhỏ · `small 10` chip, ô nhập · `medium 14` card · `large 20` thanh nổi, bottom sheet · `extraLarge 28` dialog. Nút luôn là viên thuốc.
- Đường kẻ dày `Hairline` (1 dp), màu `outlineVariant`.

## Component dùng chung (`ui/common`)

| Component | Dùng khi | Ghi chú |
|---|---|---|
| `AppButton(text, onClick, variant, icon, loading)` | Mọi nút có chữ | `Primary`: hành động chính, tối đa 1/màn. `Tonal`: hành động nổi bật thứ hai, nút nổi "Đọc". `Secondary`: viền mảnh, chữ màu mực `onSurface`, đặt cạnh Primary. `Text`: trong dialog/banner. `loading = true` giữ nguyên kích thước và chặn bấm lặp. |
| `AppTextField(...)` | Ô nhập, ô tìm kiếm, địa chỉ | Nền `surfaceContainerHighest`, không gạch chân. `error` thay cho `supportingText` và phải nói rõ sai gì, sửa thế nào. Placeholder là ví dụ thật ("truyenfull.vn/…"); ô một dòng cắt placeholder dài bằng "…", không xuống dòng. Bản nhận `TextFieldValue` cho ô cần điều khiển vùng chọn (thanh địa chỉ chọn cả URL khi chạm). Ô bí mật (mật khẩu, khóa) truyền `visualTransformation = PasswordVisualTransformation()`. Ô số đứng riêng (số chương tải) truyền `focusOutline = true` để có viền 2 dp `primary` khi focus, và `isError` không kèm chữ khi lời báo lỗi nằm cạnh ô. |
| `NoticeCard(text, icon?)` | Điều người dùng nên biết trước khi dùng một màn (dữ liệu gửi đi đâu, lỗi thì sao) | Nền `secondaryContainer`, shape `medium`, icon `primary`. `icon = null` cho ghi chú ngắn ngay dưới một điều khiển (giọng tải chương). Không có nút, không dùng cho lỗi. |
| `AppCard(onClick?, contentPadding)` | Nhóm nội dung liên quan | Phẳng, viền mảnh. Danh sách dài dùng hàng + divider, không mỗi hàng một card. |
| `InfoTable(rows)` / `InfoRow(label, value)` | Thông tin về một đối tượng (nguồn truyện, tiến độ, giọng, phiên bản) | Hai cột nhãn–giá trị. Không dùng cho danh sách nhiều đối tượng. |
| `LoadingState(message?)` | Chờ nội dung chiếm cả vùng | Chờ nhỏ trong hàng/nút: `CircularProgressIndicator` 24 dp hoặc `AppButton(loading = true)`. |
| `EmptyState(message, title?, icon?, actionLabel?, onAction?, actionVariant, content?)` | Vùng chưa có gì | Là lời mời: nói cách lấp đầy, kèm bước đầu tiên nếu có. Icon `primary` nằm trong vòng tròn 88 dp `secondaryContainer`; `content` đặt dưới câu (các bước đánh số); nút mặc định Tonal, truyền `ButtonVariant.Primary` khi đó là hành động chính của màn. |
| `ErrorState(message, title?, onRetry?)` | Lỗi chiếm cả vùng | Nói chuyện gì xảy ra và cách xử lý; `onRetry` thêm nút "Thử lại". Lỗi thoáng qua dùng snackbar. |
| `SliderField(label, value, range, onValueChange, steps, decimals, suffix, onValueChangeFinished)` | Mọi giá trị số chỉnh bằng slider (cỡ chữ, tốc độ, cao độ) | Hàng trên: nhãn `labelLarge` `onSurfaceVariant`, khoảng cho phép ("14–30", "0,5–3,0"), ô nhập số rộng 64 dp cao 40 dp (nền `surfaceContainerHighest`, viền `outline`, shape `small`, số đậm căn giữa), hậu tố "×" ngay sau ô nếu là hệ số. Slider ngay dưới: nút kéo tròn 20 dp màu `primary` trên thanh mảnh 4 dp (phần đã chọn `primary`, phần còn lại `outlineVariant`), không chấm từng bước, không dùng nút kéo dạng thanh đứng của Material 3. Kéo slider thì ô số đổi theo; nhập số thì lưu khi bấm Xong, đóng bàn phím (Back) hoặc rời ô, giá trị ngoài khoảng được kẹp về biên. Số thập phân dùng dấu phẩy (gõ dấu chấm cũng được); chữ không phải số thì trả lại giá trị cũ. `onValueChangeFinished` nhận giá trị cuối, là lúc lưu. Không có slider nào trong app thiếu ô nhập. |
| `MenuField(label, selected, groups, onSelect)` | Chọn một trong nhiều mục có nhóm (giọng tạo audio) | Một hàng cao ≥ 64 dp: giá trị hiện tại 2 dòng (tên · nguồn, rồi chi tiết như tốc độ/cao độ) và chevron xuống. Chạm mở menu thả xuống neo theo hàng, cao tối đa 320 dp (`MenuMaxHeight`, dài hơn thì cuộn, mở ra đã cuộn tới mục đang chọn), chia nhóm có tiêu đề; mục trong menu cao 48 dp, chữ thường; mục đang chọn tô `primaryContainer`, chữ đậm, kèm nhãn "Đang dùng". Mục là `MenuOption(key, title, detail?, tag?)`, nhóm là `MenuGroup(title?, options)`; `tag` là nhãn phụ như "Giọng clone". Dùng khi radio list làm dialog quá dài. |
| `FullScreenDialog(title, closeLabel, onClose, closeIcon, actions, content)` | Việc trọn vẹn tách khỏi màn đang mở, cần cả màn hình (thêm giọng từ YouTube, hướng dẫn nghe khi tắt màn hình) | Cửa sổ riêng phủ cả màn đọc, nền `background`, icon thanh hệ thống theo sáng/tối của app. Hàng trên: nút `CloseIcon.Close` (X, bỏ việc đang làm) hoặc `CloseIcon.Back` (mũi tên, cho hướng dẫn) và tiêu đề `titleLarge`. Nội dung cuộn, lề 20 dp; `actions` ghim ở đáy, nằm trên bàn phím; còn dưới 280 dp (`PinnedActionsMinHeight`: xoay ngang và mở bàn phím) thì `actions` cuộn theo nội dung. Back cũng đóng. |
| `AppButton` biến thể `Destructive` | Nút xác nhận xóa trong dialog | Nền `error`, chữ `onError`. Thay cho Primary trong dialog xóa, nút còn lại là Text "Giữ lại". |

Trước khi viết một nút, ô nhập, card hay trạng thái mới trong màn hình, hãy dùng component trên. Thiếu biến thể thì sửa component, đừng tạo bản riêng.

## Câu chữ

- Nói theo góc nhìn người dùng, động từ đứng đầu: "Lưu truyện", "Đọc tiếp", không viết "Xác nhận".
- Tên hành động giữ nguyên trong cả luồng: nút "Tải chương" thì thông báo là "Đã tải 12 chương".
- Lỗi không xin lỗi, không mơ hồ: "Không kết nối được máy chủ. Kiểm tra PC đã bật và cloudflared đang chạy."
- Không dùng "!" trong chữ hệ thống, không dùng "vui lòng".

## Hành vi đã thống nhất

### Khung chung

- Điều hướng: ba tab ở đáy theo thứ tự **Thư viện · Trình duyệt · Cài đặt**; app mở vào Thư viện. Thanh tab cao 80 dp, nền `surfaceContainerLow`, hairline trên; tab đang chọn có viên thuốc 56×30 dp `primaryContainer` sau icon `primary`, nhãn đậm (`labelMedium`, chữ `onSurface`; tab khác `onSurfaceVariant`, không có viên thuốc). Đổi tab giữ trạng thái từng tab; Back ở tab Trình duyệt/Cài đặt về Thư viện. Kích thước nằm trong `ZenPaperDimens` (`TabBarHeight`, `TabIndicatorWidth/Height`).
- Mini player: cao 64 dp (`MiniPlayerHeight`), nằm ngay trên thanh tab khi có chương đang phát và không ở màn đọc. Nền `secondaryContainer`, hairline ở mép trên với vạch tiến độ chương 2 dp `primary` đè lên, tên chương 1 dòng đậm, dòng phụ "Câu x/y · nguồn giọng" (lỗi thì thay bằng câu lỗi màu `error`), nút Phát/Tạm dừng tròn 48 dp `primary` (`PlayPauseButton(filled = true, size = MiniPlayButtonSize)`). Chạm cả hàng mở màn đọc.
- Banner cập nhật nằm cùng chỗ mini player ("Đã tải xong bản X" + Text "Ẩn" + Tonal "Cài đặt"; lúc đang tải là thanh tiến độ + Text "Hủy"). Dialog cập nhật: tiêu đề "Đã có phiên bản mới", dòng phiên bản · dung lượng · bản đang dùng, các mục Thêm / Thay đổi / Sửa lỗi lấy từ ghi chú release (khối nền `surfaceContainer`, cuộn riêng), nút Text "Để sau" và Primary "Tải xuống".
- Dialog (shape `extraLarge`) dùng cho câu hỏi một bước: lưu truyện, xóa truyện, lỗi trích nội dung. Bottom sheet (shape `large` ở hai góc trên; luôn `skipPartiallyExpanded = true` để mở đủ cao cho cả nội dung, dài hơn màn hình thì cuộn) dùng cho bảng thao tác gắn với màn đang mở: Tùy chọn của màn đọc và của truyện trong Thư viện (cùng khung `OptionsSheet` trong `ui/common`: tiêu đề `titleLarge` một dòng, rồi các `OptionsSheetRow` cách đều nhau, không hairline), Hiển thị, Hẹn giờ tắt, Lịch sử, Tải chương, Chọn vùng. Việc nhiều bước cần cả màn hình dùng `FullScreenDialog`.
- Thông báo dự phòng: snackbar khi Activity STARTED, Toast khi app ở nền. Không lặp thông báo cho từng câu. Snackbar không bao giờ đè thanh dưới: ở các tab nằm trên mini player, ở màn đọc nằm ngay trên thanh TTS.

### Thư viện

- Hàng tiêu đề: "Thư viện" Literata (`headlineSmall`), nút Tải xuống và nút đổi lưới/danh sách.
- Khi đang tải: card tiến độ ngay dưới tiêu đề, đứng yên khi cuộn (`AppCard`: nền `surfaceContainerLow`, hairline, spinner `primary` 24 dp, "Đang tải và tạo audio <tên truyện>: 12/50 chương" 1 dòng, thanh `ProgressLineMedium` 3 dp, nút Secondary "Dừng"; có hàng đợi thì thêm dòng "N truyện đang chờ" `bodySmall` `onSurfaceVariant` dưới thanh). Chạm card mở màn Tải xuống.
- Thẻ **Nghe tiếp**: truyện đọc gần nhất (truyện đầu tiên có vị trí đã lưu), nền `secondaryContainer`, shape `medium`, cuộn cùng lưới. Bìa 84×112 dp (`ContinueCoverWidth/Height`) bên trái; bên phải nhãn "Nghe tiếp" `primary`, tên truyện Literata (`titleLarge`, 2 dòng), "Ch. 476 · tên chương" (bỏ tiền tố "Chương 476:" khỏi tên), "Câu x · 476/1200 chương" (không có tổng số câu vì không lưu; không biết tổng số chương thì chỉ "Câu x"), nút Primary "Đọc tiếp" có icon phát (Primary duy nhất của tab). Chạm cả thẻ cũng là Đọc tiếp; nút quay khi đang mở chương.
- Sau đó là tiêu đề nhóm "Tất cả truyện · N" (`titleSmall` đậm, `onSurfaceVariant`) rồi lưới cột rộng tối thiểu 96 dp (`GridCoverMinWidth`: 3 cột khi cầm dọc, nhiều hơn khi xoay ngang; vẫn có chế độ danh sách). Bìa 3:4 bo `small`; nhãn tiến độ `476/1200` (hoặc `Ch. 476`) ở góc dưới trái trên nền `surface` mờ nhẹ, shape `extraSmall`; góc trên trái (`CoverStatus`): truyện đã đánh dấu hoàn thành thì dấu hai tick `onTertiary` trên đĩa tròn `tertiary` (`DoneAll`, thay cho mọi trạng thái khác; dạng danh sách là dòng "Đã hoàn thành"); còn chương mới thì viên thuốc `primary` ghi số chương ("3", "30+" khi chưa quét hết), cao bằng dấu tick; đã đọc hoặc tải tới chương mới nhất thì dấu tick `tertiary` (chưa quét được thì có tick khi có chương đã tải); menu góc trên phải trên đĩa tròn nền `surface` mờ nhẹ để thấy được trên bìa tối (mở sheet **Tùy chọn** của truyện; nhấn giữ bìa hoặc hàng truyện cũng mở sheet này); tên truyện 2 dòng `titleSmall` bên dưới. Tổng số chương tự lấy từ web, không có chỗ nhập tay.
- Thư viện trống: hàng tiêu đề chỉ còn nút Tải xuống; `EmptyState` "Thư viện trống" kèm ba bước đánh số trong một `AppCard` (số trong vòng tròn 26 dp `primaryContainer`: mở chương trong Trình duyệt → bấm Đọc chương này → chọn Lưu truyện ở menu màn đọc) và nút Primary "Mở trình duyệt" (chuyển sang tab Trình duyệt).
- Dialog xóa truyện: tiêu đề "Xóa “<tên>” khỏi thư viện?", câu nói vị trí đã lưu bị xóa còn trang web thì không; có chương đã tải thì thêm khối `errorContainer` "N chương đã tải và audio X MB cũng bị xóa." (dung lượng đo trên luồng IO khi mở dialog, hiện "…" trong lúc đo; không có audio thì bỏ phần audio); Text "Giữ lại", `Destructive` "Xóa truyện".

### Tải xuống

- Màn con của tab Thư viện (nút tải ở hàng tiêu đề, hoặc chạm card tiến độ), `TopAppBar` có nút quay lại và `PrimaryTabRow` "Đang tải" / "Đã tải". Đang tải: `AppCard` tóm tắt (`InfoTable` trạng thái, chương, giọng audio; nút Secondary "Dừng" chỉ dừng truyện này; dừng lúc tạo audio thì có nút Secondary "Đổi giọng" mở `OptionsSheet` chọn giọng + Primary "Tải tiếp"), mục "Đang chờ · N" (hàng tên truyện + số chương, nút X bỏ khỏi hàng đợi; từ 2 truyện có nút Text "Bỏ hết"), mục "Chưa tải xong · N" (lý do màu `error`, nút Tonal "Thử lại", dưới nó nút Text "Đổi giọng" nếu lỗi audio), rồi hàng từng chương mới nhất trước, icon tick `tertiary` / lỗi `error` / spinner. Đã tải: hàng mỗi truyện ("50 chương · 30 có audio · 12,4 MB"), bấm để mở danh sách chương, nút xóa có hỏi lại; chương có audio đánh dấu `tertiary`, chương thiếu audio ghi "Chưa tải xong: có chữ, thiếu audio" màu `error`. Cuối tab có ghi chú: xóa ở đây không bỏ truyện khỏi Thư viện.
- Sheet Tải chương (`ModalBottomSheet` nền `surface`, mở hẳn, bám trên bàn phím): tiêu đề "Tải chương đọc offline" (`titleLarge`), dòng "tên truyện · bắt đầu từ Ch. N" (tối đa 2 dòng; chương không có số thì ghi tên chương); "Số chương" là ô **nhập** (bàn phím số, rộng 120 dp, viền 2 dp `primary` khi focus) với gợi ý "chương, từ 1 đến 500, đi lần lượt theo link Chương sau" bên cạnh, không dùng chip số cố định; ô trống hoặc ngoài 1–500 thì ô đỏ, gợi ý đổi thành "Nhập một số từ 1 đến 500" và nút tắt. Câu báo số chương đã tải sẵn sẽ không tải lại; `MenuField` "Phiên bản" khi truyện có từ 2 phiên bản (mặc định bản đang đọc); `MenuField` "Tạo sẵn audio bằng giọng" với các nhóm Không tạo audio ("Chỉ tải chữ") / Edge TTS / VieNeu (giọng clone có nhãn "Giọng clone"); hàng đang chọn ghi "Hoài My · Edge" + "Tốc độ 1,2× · cao độ 1,0×". Chưa kết nối VieNeu (máy chủ không trả danh sách giọng) thì **không hiện** nhóm VieNeu, trừ giọng VieNeu đang dùng để phát. Chọn giọng Edge thì hiện thêm hai `SliderField` Tốc độ đọc / Cao độ (lệch mockup, giữ khả năng tạo audio Edge ở tốc độ khác). `NoticeCard` không icon nói audio có được dùng khi phát không; nút Primary "Tải N chương" rộng hết hàng, N theo ô nhập; đang tải truyện khác thì nút ghi "Thêm N chương vào hàng đợi".

### Trình duyệt

- Thứ tự từ đáy lên: thanh tab, mini player, thanh địa chỉ (72 dp, nền `surfaceContainerLow`, ô `AppTextField` + nút Tải lại + menu). Cả ba ẩn khi cuộn trang xuống, hiện lại khi cuộn lên hoặc về đầu trang. Ô địa chỉ bám trên bàn phím (`imePadding`); bàn phím đóng thì bỏ focus để hiện lại URL.
- Nút **"Đọc"** là `AppButton` Tonal cao 52 dp có viền `outline`, nổi giữa màn, cách thanh địa chỉ 12 dp. Khi chọn vùng nội dung thì sheet chọn vùng thay chỗ nút.
- Màn khởi đầu (chưa mở trang): danh sách bookmark (chữ cái đầu, tên, địa chỉ; chạm để mở). Lịch sử là bottom sheet một danh sách (mới nhất trước, không chia nhóm theo ngày), mỗi hàng có nút xóa, nút Text "Xóa hết".
- Chọn vùng: khối đang trỏ có viền `primary`; khối đã bỏ mờ đi, viền đỏ nét đứt. Trong lúc chọn, thanh tab, mini player và thanh địa chỉ ẩn đi. Thanh nền `surface`: hàng trên là câu nhắc (hoặc tên khối và số ký tự, lỗi màu `error`) cạnh nút Text "Hủy" (đã bỏ ít nhất một khối thì thành "Xong"); chip phạm vi "Chỉ truyện này" / "Cả trang web" (`RuleScopeChips`); nút Secondary "Mở rộng", "Bỏ khối" (ở lại để chọn tiếp), Primary "Lấy khối" (lưu và mở màn đọc).
- Không trích được nội dung: dialog nói chuyện gì xảy ra và lối ra; Text "Đóng", Primary "Chọn vùng thủ công".
- Lưu truyện: dialog có bìa xem trước (lấy từ ảnh đại diện trang, đổi sau trong menu truyện), ô "Tên truyện" gợi ý từ đường dẫn; Text "Hủy", Primary "Lưu truyện".

### Màn đọc

- Toàn màn hình, không thanh tab, không mini player. Cả màn (thanh trên, chữ truyện, thanh TTS) lấy màu của nền đọc; icon thanh trạng thái/điều hướng đổi sáng/tối theo nền đọc và trả lại theo app khi rời màn. Sheet và dialog vẫn dùng màu app.
- Thanh trên 56 dp (cao thêm nếu cỡ chữ hệ thống lớn): quay lại; tiêu đề hai dòng (tên chương đậm 1 dòng; "tên truyện · 476/1200" `onSurfaceVariant`, "· Ch. 476" khi chưa biết tổng số chương, chỉ tên truyện khi chương không có số; truyện chưa lưu thì là tên miền); nút Hẹn giờ tắt; nút Hiển thị; menu. Khi đang hẹn giờ, nút hẹn giờ thành viên thuốc `primaryContainer` của nền đọc chỉ ghi chữ "23 phút" (hoặc "Hết chương"), cập nhật mỗi phút.
- Chữ truyện Literata, tiêu đề chương `headlineSmall`; dưới tiêu đề một dòng nhỏ khi đang dùng vùng chọn tay ("Đang dùng vùng đã chọn cho trang này"). Highlight theo câu bằng `primaryContainer` của nền đọc, tự cuộn theo giọng đọc, có nút trở lại câu đang đọc. Thanh vị trí 4 dp ở cạnh phải. Đoạn bị quy tắc ẩn không chiếm chỗ.
- Giữ vào một đoạn (rung nhẹ): bottom sheet "Ẩn đoạn này" gồm trích đoạn (`RuleExcerpt`: nền `surfaceContainer`, shape `small`, tối đa 3 dòng), hai `ChoiceRow` "Chỉ đoạn giống hệt" / "Mọi đoạn có cụm từ" (chọn cụm từ thì có ô sửa và số đoạn khớp), chip phạm vi, nút Primary "Ẩn" rộng hết hàng. Xong báo snackbar "Đã ẩn đoạn" + "Hoàn tác".
- Màn **Lọc nội dung** (`FullScreenDialog` nút Back): `SwitchRow` "Tự lọc đầu và cuối chương", nhóm "Chỉ truyện này" và "Cả trang web" (hàng: giá trị tối đa 2 dòng, "kiểu · tác dụng" `bodySmall`, nút xóa; chạm hàng để sửa), nhóm "Đang ẩn trong chương này · N" ghi lý do dưới từng trích đoạn. Đáy: một hàng Secondary "Chọn trên trang", Primary "Thêm quy tắc".
- Thêm/sửa quy tắc (`FullScreenDialog` nút X): `MenuField` kiểu quy tắc (nhóm "Theo chữ, áp dụng ngay" và "Theo khối trên trang, áp dụng khi tải trang"), ô giá trị, chip phạm vi, phần xem thử (quy tắc theo chữ hiện ngay, theo khối phải bấm "Xem thử"). Đáy: một hàng Secondary "Xem thử", Primary "Lưu quy tắc".
- Đổi quy tắc theo khối khi có chương đã tải: dialog "Tải lại N chương đã tải?", Text "Để nguyên", Primary "Tải lại".
- Thanh TTS nổi (`ReaderTtsBar`) ở đáy, shape `large`, nền `surfaceContainerHigh` của chính nền đọc, viền hairline, lề 16 dp. Trên cùng là vạch tiến độ chương 3 dp (`ProgressLineMedium`, `primary` trên nền `outlineVariant`, theo câu x/y); khi đang mở chương là indicator chạy vô định ở cùng chỗ. Hàng trên: "nguồn · giọng · **Câu x/y**", nút tốc độ `AppButton` Secondary (mở sheet Hiển thị). Hàng dưới: câu trước, chương trước, Phát/Tạm dừng (tròn 64 dp `primary`), chương sau, câu sau. Lỗi mở chương hiện `bodySmall` màu `error` trên hàng đầu; trang đòi xác minh thì kèm nút "Mở trang" `AppButton` Secondary. Thanh ẩn cùng thanh trên khi cuộn; chữ truyện chừa chỗ bằng chiều cao thanh.
- Sheet **Tùy chọn** (nút menu ở thanh trên): `OptionsSheet` tiêu đề "Tùy chọn", không phụ đề. Mỗi hàng là `OptionsSheetRow`: cao ≥ 60 dp (`OptionRowHeight`), icon `primary` 22 dp (`OptionIconSize`), tên `bodyLarge` một dòng (dài thì cắt "…"), không dòng mô tả; một danh sách cách đều nhau, không hairline. Hàng làm ngay (không chevron): Lưu truyện (đã lưu thì hàng mờ "Đã lưu trong thư viện"), Tải chương đọc offline (mở sheet Tải chương từ chương đang đọc; truyện chưa lưu thì hàng mờ), Mở trang gốc. Hàng mở chỗ khác (có chevron): "Phiên bản: Dịch AI" (chỉ khi truyện có từ 2 phiên bản; mở `OptionsSheet` "Phiên bản", mỗi bản một hàng với icon radio, chạm là đổi ngay), Lọc nội dung, Giọng đọc (mở chỗ chọn giọng của nguồn như hàng Giọng đọc trong Cài đặt, bấm Back về lại màn đọc). "Nghe khi tắt màn hình" chỉ có trong Cài đặt. Chạm hàng nào cũng đóng sheet trước.
- Sheet **Tùy chọn** của truyện trong Thư viện (nút ⋮ trên bìa/hàng, hoặc nhấn giữ; Figma "Thư viện · menu truyện"): cùng khung, tiêu đề là tên truyện; các hàng làm ngay, không chevron: Tải chương đọc offline (chỉ khi đã có tiến độ), Xóa chương đã tải (chỉ khi có), Đánh dấu đã hoàn thành (đã đánh dấu thì là Bỏ đánh dấu hoàn thành), Chọn ảnh bìa từ máy, Xóa ảnh bìa (chỉ khi có bìa), Xóa truyện (có dialog hỏi lại).
- Sheet Hiển thị: Phông chữ (chip; phông mặc định ghi "Mặc định", là Literata), Cỡ chữ (`SliderField`), Nền (chip có mẫu màu: Hệ thống, Sáng, Tối, Sepia, Bạc hà, Đen), Màu chữ (chip), Tốc độ đọc theo nguồn giọng đang chọn (`SliderField`).
- Sheet Hẹn giờ tắt: tiêu đề `titleLarge`, dòng trạng thái ("Còn khoảng N phút. Hết giờ, giọng đọc nhỏ dần rồi dừng và lưu vị trí."; chưa hẹn thì chỉ câu sau), lưới 4 ô 15/30/45/60 (số `titleLarge` đậm trên chữ "phút", cao tối thiểu 64 dp; ô đang chạy `primaryContainer`, ô khác giấy + hairline), hàng "Hết chương" có mô tả, nút Text "Tắt hẹn giờ" chỉ khi đang hẹn. Chọn xong sheet đóng.

### Cài đặt

- Tiêu đề "Cài đặt" `titleLarge` (Literata), padding 16 dp, mỗi nhóm là một `SettingsGroup` (AppCard, heading `primary`, gợi ý tùy chọn), cách nhau 12 dp. Hàng dùng chung trong `SettingsRows.kt`: `ChoiceRow` (radio; hàng đang chọn tô `secondaryContainer`), `SubScreenRow` (icon `primary` + chevron `onSurfaceVariant`, mở màn con hoặc hướng dẫn; `chevron = false` cho hàng làm ngay tại chỗ, `enabled = false` làm mờ hàng chưa dùng được), `SwitchRow` (cả hàng bật/tắt), `SettingsDivider` (đường kẻ `Hairline` `outlineVariant` trước hàng mở màn con). Màn con trong tab dùng `SubScreenTopBar` (nút quay lại, tiêu đề `titleLarge`, phụ đề tùy chọn). Lựa chọn ít mục như Giao diện cũng dùng radio, không dùng segmented button vì cắt chữ ở cỡ chữ lớn. Nội dung cuộn được.
- Nhóm **Nguồn giọng đọc** chỉ chọn máy chủ TTS: ba `ChoiceRow` mô tả một dòng ("TTS hệ thống · Trên máy, không cần mạng", "Microsoft Edge TTS · Giọng tự nhiên, cần mạng", "VieNeu · Máy chủ riêng của bạn"), `SettingsDivider`, rồi một `SubScreenRow` "Giọng đọc" (icon mic) hiện giọng đang dùng ("Hoài My · giọng nữ", tên giọng VieNeu). Chạm vào mở chỗ chọn giọng của nguồn đó: TTS hệ thống → cài đặt TTS của Android, Edge → màn con giọng Edge, VieNeu → màn VieNeu. Chọn giọng không trải ra trong Cài đặt.
- Màn con giọng Edge: `SubScreenTopBar` tiêu đề "Giọng đọc" + phụ đề "Microsoft Edge TTS", `NoticeCard` (icon khiên) về việc gửi câu đọc tới Microsoft và chuyển sang TTS hệ thống khi mất mạng, nhóm "Giọng tiếng Việt" gồm `ChoiceRow`. Không có nút "Nghe thử" (lệch mockup, đã chốt): Edge không có file mẫu, đổi giọng rồi nghe ở màn đọc.
- Nhóm **Điều chỉnh giọng đọc · <nguồn>** ("TTS hệ thống", "Edge TTS", "VieNeu"; mỗi nguồn lưu riêng): tốc độ và cao độ là `SliderField`, lưu khi nhả tay hoặc nhập xong, khóa tương tác trong lúc ghi DataStore. Lỗi lưu báo bằng snackbar.
- "Nghe khi tắt màn hình" là `SubScreenRow` (icon điện thoại khóa) mở màn hướng dẫn `FullScreenDialog` (nút quay lại, nút Tonal "Đã hiểu" ghim ở đáy; tự hiện một lần sau khi cài): bước 1 tối ưu pin Android (trạng thái hiện tại + nút Primary cho phép), mỗi bước là một `AppCard` có tiêu đề `primary`; trạng thái pin có icon `tertiary`/`error`, đã cho phép thì ẩn nút; bước 2 riêng Xiaomi/HyperOS (các bước a/b/c trong vòng tròn 26 dp `primaryContainer`, từ khóa in đậm, nút Secondary "Mở thông tin ứng dụng"), ghi chú tên menu có thể khác tùy máy và app không tự bật quyền nào.
- VieNeu: `NoticeCard` về quyền riêng tư, nhóm "Máy chủ và kết nối" (địa chỉ dạng `InfoTable`; chưa ghép nối: nút Primary "Kết nối với máy tính" rộng hết hàng; đang chờ PC: `AppCard` ghi "Mã xác nhận", mã 6 số `headlineMedium` tách "123 456" (TalkBack đọc từng chữ số), câu nhắc so mã, spinner nhỏ và nút Secondary "Hủy"; đã ghép nối: nút Text "Ghép nối lại"; nhãn "Đã kết nối" có tick `tertiary`), nhóm "Giọng VieNeu" gồm `ChoiceRow` kèm nút nghe thử, rồi nút Secondary "Thêm giọng từ YouTube" và nút Text "Làm mới danh sách".
- Thêm giọng từ YouTube là `FullScreenDialog` (nút X): câu giải thích máy chủ cắt 3–8 giây tiếng nói, nhãn `labelLarge` trên từng ô `AppTextField` có placeholder ví dụ: Link YouTube, rồi Tên giọng và Mốc bắt đầu cạnh nhau (dòng dưới "không bắt buộc, ví dụ 90 hoặc 1:30", sai thì đỏ), ô xác nhận quyền dùng giọng trong `AppCard`. Ở đáy: khi đang clone thì spinner nhỏ + "Đang tải và clone…", nút Primary "Clone" (loading). Xong: vòng tròn 88 dp `secondaryContainer` với icon mic `tertiary`, "Đã tạo giọng “…”" `headlineSmall`, "Lấy từ đoạn 12,0–18,5 giây của video.", hàng Nghe thử trong `AppCard`, gợi ý thử mốc khác; ở đáy Primary "Dùng giọng này", rồi Secondary "Thử mốc khác" (về lại form, giữ chữ đã nhập) và Text "Đóng".

## Hướng bố cục (các đợt sau)

Đã làm xong: Trình duyệt (0.11.0), Trình đọc (0.12.0, thanh trên hai dòng, vạch tiến độ và sheet Hẹn giờ 0.18.2), Thư viện (0.13.0, thẻ Nghe tiếp và card tải 0.18.0, sheet Tải chương 0.18.1), Cài đặt và VieNeu (0.14.0, nhóm Nguồn giọng đọc và màn con giọng Edge 0.18.3).

Khung app (thanh tab, mini player, mở vào Thư viện): 0.17.1. Rà soát trên Xiaomi 13 (bản tối, cỡ chữ lớn, TalkBack, xoay ngang, snackbar): 0.18.4. Mockup chưa vẽ bản tối của các màn ngoài màn đọc; hai phần này theo token màu tối ở bảng Màu.

## Kiểm tra giao diện

Trên Xiaomi 13: TalkBack, cỡ chữ hệ thống lớn, xoay ngang, sáng/tối, vị trí snackbar, thao tác khi đang phát. Build hoặc unit test pass không có nghĩa là đã kiểm tra giao diện.

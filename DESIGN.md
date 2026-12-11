# DESIGN.md — Zen Paper

Hệ thiết kế của TTS Browser: tối giản, ấm, giống sách giấy, giảm mỏi mắt khi đọc và nghe lâu. Mọi màn hình mới hoặc sửa giao diện phải theo file này. Code nguồn của token: [ui/theme/](app/src/main/java/com/trangnx/ttsbrowser/ui/theme/); component dùng chung: [ui/common/](app/src/main/java/com/trangnx/ttsbrowser/ui/common/).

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

- **Literata** (serif, variable): nội dung truyện (mặc định của `ReaderFont.Default`), `display*`, `headline*`, `titleLarge` (tiêu đề màn như "Thư viện", tên truyện).
- **Be Vietnam Pro** (sans, 400 và 700): `titleMedium` trở xuống, nút, nhãn, danh sách, thanh điều hướng. Chưa có file 500, nên trọng lượng 500 hiển thị thành 400. Cần đậm thì dùng `FontWeight.Bold`.
- Cỡ chữ theo thang M3 (`ZenPaperTypography`), đơn vị sp để tôn trọng cỡ chữ hệ thống. Không tự đặt `fontSize` trong màn hình, trừ chữ truyện (người dùng chỉnh được).
- Viết hoa kiểu câu ("Đọc tiếp", không phải "Đọc Tiếp"). Không viết hoa toàn bộ nhãn.

## Khoảng cách và hình khối

- Khoảng cách theo `Spacing`: `xs 4` · `sm 8` · `md 12` · `lg 16` · `xl 20` · `xxl 24` · `xxxl 32` (dp). Lề màn hình 16–20 dp, giữa các nhóm 20 dp.
- Bo góc tăng theo kích thước (`MaterialTheme.shapes`): `extraSmall 6` nhãn nhỏ · `small 10` chip, ô nhập · `medium 14` card · `large 20` thanh nổi, bottom sheet · `extraLarge 28` dialog. Nút luôn là viên thuốc.
- Đường kẻ dày `Hairline` (1 dp), màu `outlineVariant`.

## Component dùng chung (`ui/common`)

| Component | Dùng khi | Ghi chú |
|---|---|---|
| `AppButton(text, onClick, variant, icon, loading)` | Mọi nút có chữ | `Primary`: hành động chính, tối đa 1/màn. `Tonal`: hành động nổi bật thứ hai, nút nổi "Đọc". `Secondary`: viền, đặt cạnh Primary. `Text`: trong dialog/banner. `loading = true` giữ nguyên kích thước và chặn bấm lặp. |
| `AppTextField(...)` | Ô nhập, ô tìm kiếm, địa chỉ | Nền `surfaceContainerHighest`, không gạch chân. `error` thay cho `supportingText` và phải nói rõ sai gì, sửa thế nào. Placeholder là ví dụ thật ("truyenfull.vn/…"); ô một dòng cắt placeholder dài bằng "…", không xuống dòng. Bản nhận `TextFieldValue` cho ô cần điều khiển vùng chọn (thanh địa chỉ chọn cả URL khi chạm). Ô bí mật (token) truyền `visualTransformation = PasswordVisualTransformation()`. |
| `NoticeCard(text, icon?)` | Điều người dùng nên biết trước khi dùng một màn (dữ liệu gửi đi đâu, lỗi thì sao) | Nền `secondaryContainer`, shape `medium`, icon `primary`. Không có nút, không dùng cho lỗi. |
| `AppCard(onClick?, contentPadding)` | Nhóm nội dung liên quan | Phẳng, viền mảnh. Danh sách dài dùng hàng + divider, không mỗi hàng một card. |
| `InfoTable(rows)` / `InfoRow(label, value)` | Thông tin về một đối tượng (nguồn truyện, tiến độ, giọng, phiên bản) | Hai cột nhãn–giá trị. Không dùng cho danh sách nhiều đối tượng. |
| `LoadingState(message?)` | Chờ nội dung chiếm cả vùng | Chờ nhỏ trong hàng/nút: `CircularProgressIndicator` 24 dp hoặc `AppButton(loading = true)`. |
| `EmptyState(message, title?, icon?, actionLabel?, onAction?)` | Vùng chưa có gì | Là lời mời: nói cách lấp đầy, kèm bước đầu tiên nếu có. |
| `ErrorState(message, title?, onRetry?)` | Lỗi chiếm cả vùng | Nói chuyện gì xảy ra và cách xử lý; `onRetry` thêm nút "Thử lại". Lỗi thoáng qua dùng snackbar. |

Trước khi viết một nút, ô nhập, card hay trạng thái mới trong màn hình, hãy dùng component trên. Thiếu biến thể thì sửa component, đừng tạo bản riêng.

## Câu chữ

- Nói theo góc nhìn người dùng, động từ đứng đầu: "Lưu truyện", "Đọc tiếp", không viết "Xác nhận".
- Tên hành động giữ nguyên trong cả luồng: nút "Tải chương" thì thông báo là "Đã tải 12 chương".
- Lỗi không xin lỗi, không mơ hồ: "Không kết nối được máy chủ. Kiểm tra PC đã bật và cloudflared đang chạy."
- Không dùng "!" trong chữ hệ thống, không dùng "vui lòng".

## Hành vi đã thống nhất

- Settings: tiêu đề "Cài đặt" `titleLarge` (Literata), padding 16 dp, mỗi nhóm là một `SettingsGroup` (AppCard, heading `primary`, gợi ý tùy chọn), cách nhau 12 dp. Hàng dùng chung trong `SettingsRows.kt`: `ChoiceRow` (radio; hàng đang chọn tô `secondaryContainer`), `SubScreenRow` (icon + chevron, mở màn con hoặc hướng dẫn), `SwitchRow` (cả hàng bật/tắt). Lựa chọn ít mục như Giao diện cũng dùng radio, không dùng segmented button vì cắt chữ ở cỡ chữ lớn. Nội dung cuộn được.
- VieNeu: `NoticeCard` về quyền riêng tư, nhóm "Máy chủ và kết nối" (địa chỉ dạng `InfoTable`, token ẩn, nút Primary rộng hết hàng, nhãn "Đã kết nối" có tick `tertiary`), nhóm "Giọng VieNeu" gồm `ChoiceRow` kèm nút nghe thử, rồi nút Secondary "Thêm giọng từ YouTube" và nút Text "Làm mới danh sách".
- Tốc độ/cao độ: slider có nhãn giá trị, lưu khi nhả tay, khóa tương tác trong lúc ghi DataStore. Lỗi lưu báo bằng snackbar.
- Chỉ hiện phần chọn giọng Edge khi đã chọn Edge. Thông tin về việc gửi câu đọc tới Microsoft đặt ngay trong nhóm đó.
- Thông báo dự phòng: snackbar khi Activity STARTED, Toast khi app ở nền. Không lặp thông báo cho từng câu.
- Trình duyệt: thanh địa chỉ ở cạnh dưới, ẩn cùng thanh tab khi cuộn xuống. Nút "Đọc" là `AppButton` Tonal ở giữa, ngay trên thanh địa chỉ; khi chọn vùng nội dung thì thanh chọn thay chỗ nút. Ô địa chỉ bám trên bàn phím (`imePadding`); bàn phím đóng thì bỏ focus để hiện lại URL.
- Reader: highlight theo câu, tự cuộn theo giọng đọc, có nút trở lại câu đang đọc; cấu hình tốc độ theo nguồn giọng đang chọn.
- Thư viện: lưới 3 cột (vẫn có chế độ danh sách). Bìa 3:4 bo `small`; nhãn tiến độ `476/1200` (hoặc `Ch. 476`) ở góc dưới trái trên nền `surface` mờ nhẹ, shape `extraSmall`; dấu tick `tertiary` góc trên trái khi có chương đã tải offline; menu góc trên phải; tên truyện 2 dòng `titleSmall` bên dưới. Tổng số chương = số người dùng nhập, nếu không có thì số tự tìm.
- Tải xuống: màn con của tab Thư viện (nút tải ở hàng tiêu đề, hoặc chạm thanh tiến độ), `TopAppBar` có nút quay lại và `PrimaryTabRow` "Đang tải" / "Đã tải". Đang tải: `AppCard` tóm tắt (`InfoTable` trạng thái, chương, giọng audio; nút Secondary "Dừng"), rồi hàng từng chương mới nhất trước, icon tick `tertiary` / lỗi `error` / spinner. Đã tải: hàng mỗi truyện (bấm để mở danh sách chương, nút xóa có hỏi lại), chương có audio đánh dấu `tertiary`.
- Reader: thanh TTS nổi (`ReaderTtsBar`) ở đáy, shape `large`, nền `surfaceContainerHigh` của chính nền đọc, viền hairline, lề 16 dp. Hàng trên: nguồn giọng, "Câu x/y", nút tốc độ `AppButton` Secondary (mở sheet Hiển thị). Hàng dưới: câu trước, chương trước, Phát/Tạm dừng, chương sau, câu sau. Thanh ẩn cùng thanh trên khi cuộn; chữ truyện chừa chỗ bằng chiều cao thanh.

## Hướng bố cục (các đợt sau)

Đã làm xong: Trình duyệt (0.11.0), Trình đọc (0.12.0), Thư viện (0.13.0), Cài đặt và VieNeu (0.14.0). Chi tiết nằm ở "Hành vi đã thống nhất".

## Kiểm tra giao diện

Trên Xiaomi 13: TalkBack, cỡ chữ hệ thống lớn, xoay ngang, sáng/tối, vị trí snackbar, thao tác khi đang phát. Build hoặc unit test pass không có nghĩa là đã kiểm tra giao diện.

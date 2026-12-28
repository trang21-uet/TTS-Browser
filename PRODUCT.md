# PRODUCT.md — TTS Browser

Mô tả nghiệp vụ đầy đủ của app để thiết kế lại giao diện. File này nói app **làm gì** và **người dùng cần gì ở mỗi màn**; hệ thiết kế hiện tại (màu, chữ, component) nằm ở [DESIGN.md](DESIGN.md). Khi thiết kế lại, được phép đổi bố cục, điều hướng và cách trình bày, nhưng phải giữ đủ mọi khả năng, trạng thái và thông điệp liệt kê dưới đây.

Phiên bản app tại thời điểm viết: 0.15.1 (2026-12-11).

---

## 1. Sản phẩm là gì

**TTS Browser** là app Android dạng trình duyệt dùng để **nghe truyện chữ tiếng Việt trên web**. Người dùng lướt tới một trang chương truyện bất kỳ, bấm **Đọc**: app trích phần nội dung chương, hiển thị thành văn bản sạch và đọc to bằng giọng tổng hợp (TTS), tô sáng câu đang đọc. Nghe tiếp được khi tắt màn hình, điều khiển từ thông báo, màn hình khóa và tai nghe; hết chương tự sang chương sau.

### Người dùng

- Một người dùng cá nhân (chủ dự án), đọc truyện convert/dịch tiếng Việt trên web (akaytruyen.com, truyenfull.vn…).
- Bối cảnh: nghe khi đi đường, làm việc, nấu ăn, **trước khi ngủ**. Thường thao tác **một tay**, nhiều khi trong bóng tối, mắt mỏi, hoặc không nhìn màn hình.
- Thiết bị chính: Xiaomi 13 (HyperOS, Android 14+), màn hình dọc. App cài bằng APK (không qua Play Store).

### Giá trị cốt lõi (theo thứ tự ưu tiên)

1. **Nghe liền mạch**: bấm một lần là nghe, không bị ngắt khi tắt màn hình, tự sang chương.
2. **Tiếp tục đúng chỗ**: mở app là quay lại đúng câu đã dừng.
3. **Dùng được với mọi trang truyện**: trích tự động, sai thì cho chọn vùng tay.
4. **Giọng hay**: từ giọng có sẵn trên máy đến giọng neural (Edge) và giọng clone riêng (VieNeu).
5. **Đọc dễ chịu**: chữ như sách giấy, tùy chỉnh phông, cỡ, màu nền.

### Nguyên tắc

- Riêng tư: không tài khoản, không analytics. Văn bản chỉ rời máy khi người dùng chọn giọng Edge (gửi tới Microsoft) hoặc VieNeu (gửi tới máy chủ riêng của họ). App phải nói rõ điều này ngay chỗ chọn.
- Ngôn ngữ giao diện: **tiếng Việt**, viết hoa kiểu câu, động từ đứng đầu ("Lưu truyện", "Đọc tiếp"), không "vui lòng", không dấu "!".

---

## 2. Khái niệm nghiệp vụ

| Khái niệm | Ý nghĩa |
|---|---|
| **Trang** | Một trang web đang mở trong trình duyệt. |
| **Chương** | Nội dung đã trích từ một trang: tiêu đề, danh sách đoạn văn, URL, link **chương trước** / **chương sau** (nếu tìm thấy), nguồn trích (tự động hay vùng đã chọn). |
| **Câu** | Đơn vị đọc và tô sáng. Chương được tách thành câu; tiêu đề chương là câu đầu tiên và cũng được đọc. Vị trí hiển thị dạng "Câu 12/340". |
| **Vùng đã chọn (site rule)** | Khối nội dung người dùng chạm chọn tay trên một trang; app nhớ theo **tên miền** và tự dùng cho mọi chương sau của trang đó. |
| **Truyện (book)** | Một truyện đã lưu vào Thư viện; định danh theo (tên miền, tên truyện). Có ảnh bìa, tổng số chương (tự lấy từ web). |
| **Tiến độ** | Với mỗi truyện: chương đang đọc (URL + tiêu đề) và câu đang dừng. Lưu tự động khi chuyển câu, tạm dừng, dừng, đóng app. |
| **Chương đã tải (offline)** | Chữ của chương lưu trong máy, mở không cần mạng. Có thể kèm **audio tạo sẵn** cho từng câu. |
| **Nguồn giọng (engine)** | TTS hệ thống, Microsoft Edge TTS, hoặc VieNeu (máy chủ riêng). Tốc độ và cao độ lưu riêng cho từng nguồn. |
| **Đang phát** | Chương được nạp vào trình phát. Chỉ có **một** chương đang phát tại một thời điểm; nó tiếp tục khi người dùng rời màn đọc (hiện ở mini player). |

---

## 3. Cấu trúc điều hướng hiện tại

Ba tab ở thanh điều hướng dưới: **Trình duyệt** (mặc định khi mở app) · **Thư viện** · **Cài đặt**.

- Trên thanh tab, khi có chương đang phát: **mini player** (và khi có cập nhật đang tải: **banner cập nhật**).
- **Màn đọc** là màn toàn màn hình, mở đè lên tab bất kỳ; không có thanh tab, không mini player.
- Màn con trong tab: **Tải xuống** (trong Thư viện), **Cài đặt VieNeu** (trong Cài đặt).
- Đổi tab giữ nguyên trạng thái từng tab; trang web trong trình duyệt sống suốt phiên.
- Thông báo thoáng qua dùng snackbar (khi app đang mở) hoặc Toast (khi app ở nền).

Thiết kế lại có thể đổi cấu trúc này, miễn mọi điểm vào trong tài liệu vẫn tới được.

---

## 4. Các luồng chính

1. **Nghe lần đầu**: mở app → nhập địa chỉ hoặc từ khóa → tới trang chương → bấm **Đọc** → màn đọc hiện chữ → bấm **Phát** → nghe; tắt màn hình vẫn đọc.
2. **Lưu truyện**: trong màn đọc, menu → **Lưu truyện** → app gợi ý tên (từ breadcrumb / `og:title` / tiêu đề trang), người dùng sửa → **Lưu**. Ảnh bìa lấy tự động từ ảnh đại diện của trang.
3. **Tiếp tục**: Thư viện → chạm truyện → app mở đúng chương (bản offline nếu có, không thì tải trang ngầm), cuộn tới câu đã dừng → bấm Phát.
4. **Sang chương**: hết chương thì tự đọc tiếp chương sau. Hoặc bấm **Chương trước/Chương sau** ở màn đọc, thông báo, màn hình khóa, tai nghe.
5. **Đi ngủ**: hẹn giờ 15/30/45/60 phút hoặc "Hết chương" → hết giờ giảm dần âm lượng rồi dừng, lưu vị trí.
6. **Trang trích sai**: Đọc thất bại → **Chọn vùng thủ công** → chạm khối nội dung → **Mở rộng** nếu cần → **Xác nhận** → app nhớ cho cả trang.
7. **Tải để nghe offline**: Thư viện → menu truyện → **Tải chương để đọc offline** → chọn số chương và giọng tạo audio → theo dõi ở màn **Tải xuống**.
8. **Giọng riêng**: Cài đặt → nguồn VieNeu → **Cài đặt VieNeu** → trên PC bấm **Ghép nối thiết bị**, trong app bấm **Kết nối với máy tính**, so mã 6 số rồi bấm **Đồng ý** trên PC → chọn giọng hoặc **Thêm giọng từ YouTube**.

---

## 5. Chi tiết từng màn

### 5.1 Trình duyệt

Mục đích: tìm tới trang chương truyện và kích hoạt đọc.

**Thành phần**
- Vùng trang web (WebView một tab). Khi chưa mở trang nào: **màn khởi đầu** liệt kê các bookmark (chạm để mở, nút xóa); nếu trống: "Nhập địa chỉ trang truyện ở thanh trên để bắt đầu. Trang đã bookmark sẽ hiện ở đây."
- **Thanh địa chỉ** (hiện ở cạnh dưới, trong tầm ngón cái):
  - Ô nhập "Tìm hoặc nhập địa chỉ". Nhập URL → mở; nhập chữ → tìm kiếm. Chạm vào ô thì chọn cả URL để gõ đè; đóng bàn phím thì hiện lại URL trang.
  - Nút **Tải lại** / **Dừng tải** (đổi theo trạng thái).
  - Vạch tiến độ tải trang.
  - Menu **Tùy chọn**: Lùi, Tiến (mờ khi không có), Thêm/Bỏ bookmark, Lịch sử, Bookmark.
- Nút **Đọc** nổi ngay trên thanh địa chỉ, hiện khi trang đã có thể trích.
- Nút Back của hệ thống: lùi trang nếu có lịch sử.
- **Tự ẩn thanh** khi cuộn trang xuống (thanh địa chỉ, mini player, thanh tab), cuộn lên hoặc về đầu trang thì hiện lại. Tắt được trong Cài đặt.

**Lịch sử / Bookmark** (bảng trượt): danh sách tiêu đề + URL, chạm để mở, nút xóa từng mục; Lịch sử có **Xóa hết**. Trạng thái trống: "Chưa có lịch sử" / "Chưa có bookmark".

**Trích nội dung khi bấm Đọc**
- Thành công → mở màn đọc. Nếu trang có vùng đã chọn, dùng vùng đó; nếu vùng không còn khớp thì trích tự động và báo "Vùng đã chọn không còn khớp, đã dùng trích tự động".
- Thất bại → hộp thoại "Không trích được nội dung" với lý do:
  - Không tìm thấy nội dung chính trên trang này.
  - Nội dung trích được quá ngắn (dưới 200 ký tự).
  - Không tải được trang. Kiểm tra mạng rồi thử lại, hoặc mở trang trong trình duyệt trước.
  - Lỗi khi chạy trích nội dung. Hãy thử lại khi trang đã tải xong.

  kèm gợi ý "Bạn có thể chạm chọn khối nội dung trên trang." và hai nút **Chọn vùng thủ công** / **Đóng**.

**Chế độ chọn vùng thủ công** (thanh chọn thay chỗ nút Đọc)
- Hướng dẫn "Chạm vào khối nội dung chương". Khối đang chọn có viền sáng trên trang; thanh hiện "*tên khối* · *N* ký tự".
- Nút **Hủy**, **Mở rộng** (chọn khối cha), **Xác nhận** (hai nút sau mờ khi chưa chọn).
- Lỗi: "Không tạo được selector cho khối này, hãy chọn khối khác"; "Không lưu được vùng chọn cho trang này (không phải trang http/https)".

**Chặn quảng cáo**: bật mặc định, bỏ qua yêu cầu tới máy chủ quảng cáo/theo dõi. Cookie đăng nhập của trang truyện được giữ.

### 5.2 Màn đọc (Reader)

Mục đích: đọc và nghe một chương. Đây là màn quan trọng nhất, nơi người dùng ở lâu nhất.

**Thanh trên**: nút quay lại · tiêu đề chương (1 dòng) · nút **Hẹn giờ tắt** (icon đổi khi đang hẹn) · nút **Hiển thị** · menu:
- **Lưu truyện** (hoặc "Đã lưu trong thư viện" mờ nếu đã lưu)
- **Mở trang gốc** (quay về trình duyệt, mở trang của chương)
- **Chọn vùng khác** (khi chương lấy từ trang đang mở trong trình duyệt)
- **Bỏ vùng đã chọn** (khi chương được trích bằng vùng đã chọn)

**Vùng chữ**
- Văn bản sạch, từng đoạn; tiêu đề chương ở đầu. Giãn dòng rộng, cột chữ tối đa ~680dp, căn giữa trên màn rộng.
- **Câu đang đọc được tô nền**; màn **tự cuộn theo giọng đọc**. Nếu người dùng tự cuộn đi chỗ khác: hiện nút **Về câu đang đọc**.
- **Chạm vào một câu** → đọc từ câu đó.
- Ghi chú nhỏ khi cần: "Đang dùng vùng đã chọn cho trang này".
- **Thanh cuộn dọc** luôn hiện, kéo để lướt nhanh cả chương; nhấn giữ để phóng to thanh; chạm vào rãnh để cuộn một trang.

**Thanh điều khiển TTS** (nổi ở đáy, ẩn/hiện cùng thanh trên khi cuộn):
- Hàng thông tin: nguồn giọng đang dùng (TTS hệ thống / Edge TTS / VieNeu PC) · "Câu x/y" (hoặc lỗi phát) · nút tốc độ "1,2x" (mở Hiển thị).
- Hàng nút: **Câu trước** · **Chương trước** · **Phát/Tạm dừng** · **Chương sau** · **Câu sau**.
- Nút chương mờ khi đang mở chương hoặc trang không có link tương ứng; đang mở chương thì có chỉ báo tải. Lỗi: "Chương này không có chương sau/trước", lỗi tải chương (chương hiện tại được giữ để thử lại). Đang nghe mà chuyển chương thì tiếp tục đọc từ đầu chương mới.

**Bảng Hiển thị** (bottom sheet):
- Phông chữ: Mặc định (Literata), Be Vietnam Pro, Lora, Serif, Monospace.
- Cỡ chữ: 14–30 (thanh trượt, có nhãn "Cỡ chữ: 18").
- Nền: Hệ thống, Sáng, Tối, Sepia, Bạc hà, Đen (ô màu).
- Màu chữ: Tự động, Đen, Than, Nâu, Xám, Kem, Trắng.
- Tốc độ đọc: 0,5×–3,0×, bước 0,1 (lưu cho nguồn giọng đang dùng).
- Màu nền/chữ chỉ áp dụng cho vùng chữ và thanh TTS; thanh trên và các bảng giữ màu của app.

**Bảng Hẹn giờ tắt**: 15 / 30 / 45 / 60 phút · Hết chương · Tắt hẹn giờ. Trạng thái: "Còn khoảng N phút" hoặc "Sẽ dừng khi hết chương". Hết giờ: giảm dần âm lượng rồi dừng.

**Hộp thoại Lưu vào thư viện**: ô "Tên truyện" điền sẵn gợi ý, nút **Lưu**.

### 5.3 Mini player

Hiện trên thanh tab khi có chương đang phát và người dùng không ở màn đọc.
- Vạch tiến độ (câu hiện tại / tổng câu) · tiêu đề chương · "Câu x/y" hoặc lỗi (màu lỗi) · nút Phát/Tạm dừng.
- Chạm thanh → mở lại màn đọc của chương đang phát.

### 5.4 Phát nền, thông báo, màn hình khóa

- Phát tiếp khi tắt màn hình, khi rời app. Thông báo media và màn hình khóa có Phát/Tạm dừng, **Trước/Sau = chuyển chương**. Nút tai nghe Bluetooth tương tự.
- Có cuộc gọi hoặc app khác phát âm thanh → tạm dừng, lấy lại thì tiếp. Rút tai nghe → tạm dừng.
- Lỗi TTS hệ thống: "Không khởi động được TTS hệ thống. Hãy cài Google TTS…", "Engine TTS chưa có giọng tiếng Việt…", "TTS hệ thống báo lỗi khi đọc (mã N)", "Không kết nối được dịch vụ phát".
- **Dự phòng giọng**: Edge lỗi → "Edge TTS không khả dụng. Đang chuyển sang giọng hệ thống."; VieNeu không phản hồi → "Máy chủ VieNeu không phản hồi (PC tắt, đang ngủ hoặc chưa bật gateway/cloudflared). Đang chuyển sang giọng hệ thống." Báo một lần, không lặp theo câu. VieNeu không bao giờ chuyển sang Edge.

### 5.5 Thư viện

Mục đích: quay lại truyện đang nghe dở.

**Đầu màn**: tiêu đề "Thư viện" · nút **Tải xuống** (mở màn Tải xuống) · nút đổi **lưới/danh sách** (được nhớ).
- Khi đang tải chương: thanh tiến độ "Đang tải *truyện*: 12/50 chương" hoặc "Đang tải và tạo audio *truyện*: …", nút **Dừng**; chạm thanh để mở màn Tải xuống.

**Mỗi truyện**
- Lưới (3 cột): bìa tỉ lệ 3:4; nhãn tiến độ góc dưới trái `476/1200` (biết tổng) hoặc `Ch. 476`; góc trên trái là dấu hai tick khi truyện đã hoàn thành, badge số chương mới, hoặc dấu tick khi đã đọc/tải tới chương mới nhất; nút menu góc trên phải; tên truyện 2 dòng bên dưới.
- Danh sách: bìa nhỏ, tên, "Đang ở: *tên chương*" (hoặc tên miền), "Đã tải N chương".
- Chạm → mở tiếp (đang mở thì có chỉ báo trên thẻ đó). Lỗi mở hiện snackbar.
- Truyện chưa có bìa: cần ô bìa thay thế đẹp (chữ cái/tên truyện).

**Menu truyện**: Tải chương để đọc offline · Xóa chương đã tải (khi có) · Đánh dấu / Bỏ đánh dấu hoàn thành · Chọn ảnh bìa từ máy · Xóa ảnh bìa (khi có) · Xóa.
- **Xóa** hỏi lại: "Xóa khỏi thư viện?" + "Chỉ xóa truyện và vị trí đã lưu trong app, không ảnh hưởng trang web." Xóa truyện xóa luôn chương và audio đã tải.
- **Đã hoàn thành**: người dùng tự đánh dấu; app không quét chương mới cho truyện này. Bỏ đánh dấu thì quét lại.
- **Tổng số chương**: không nhập tay. App lấy từ ô chọn/danh sách chương trên trang, hoặc từ số của chương mới nhất khi quét chương mới (chỉ tăng).

**Trống**: "Thư viện trống. Mở một chương truyện, bấm Đọc rồi chọn Lưu truyện ở menu."

### 5.6 Hộp thoại Tải chương đọc offline

- "Bắt đầu từ chương đang đọc: *tên chương*".
- Số chương: chọn nhanh 10 / 20 / 50 / 100 hoặc tự nhập (1–500), đi lần lượt theo link "Chương sau".
- "Đã tải N chương của truyện này; chương đã có sẽ không tải lại."
- **Tạo sẵn audio bằng giọng**: Chỉ tải chữ · Hoài My · Nam Minh · các giọng VieNeu (chỉ khi máy chủ trả danh sách). Mặc định là giọng đang dùng.
  - Edge: chỉnh tốc độ và cao độ của audio ngay trong hộp thoại.
  - Gợi ý: "Audio được lưu vào máy; nghe chương đã tải không cần mạng." / "Không tạo audio; khi nghe, từng câu được đọc như bình thường."
  - Khi khác giọng trong Cài đặt: "Khác giọng đang dùng: audio này chỉ được phát khi Cài đặt chọn đúng giọng, tốc độ và cao độ này."
- Nút **Tải xuống**. Chỉ một lượt tải cùng lúc ("Đang tải một truyện khác, hãy đợi hoặc dừng trước.").
- Kết quả (snackbar): "Đã tải 12 chương của *truyện*." / "(hết chương)" / "Đã dừng sau N chương." / "Dừng sau N chương: *lý do*" / "Dừng sau N chương: không tạo được audio. Hãy kiểm tra kết nối hoặc máy chủ giọng đọc rồi tải tiếp."

### 5.7 Tải xuống

Màn con của Thư viện, có nút quay lại và hai tab.

**Đang tải**
- Thẻ tóm tắt: Trạng thái · Chương `12/50` · Audio (vd "Hoài My · 1,2x · cao độ 1,0x" hoặc "VieNeu: *giọng*") · nút **Dừng**.
- Danh sách từng chương, mới nhất trên cùng: "Chương thứ N" + bước: Đang tải trang… · Đang tạo audio: 34/120 câu · Đã tải chữ · Đã tải chữ và audio 120 câu · Không xong · "(chữ đã có sẵn)". Icon: đang chạy / xong / lỗi.
- Trống: "Chưa có lượt tải nào. Mở menu một truyện trong Thư viện và chọn “Tải chương để đọc offline”."

**Đã tải**
- Mỗi truyện: "50 chương · 30 có audio · 12,4 MB"; chạm để xem từng chương ("Audio 120 câu · 0,5 MB" hoặc "Chỉ có chữ"); nút xóa có hỏi lại: "Xóa N chương đã tải của *truyện* cùng audio của chúng? Truyện vẫn ở trong Thư viện."
- Trống: "Chưa có chương nào được tải. Chương đã tải đọc được khi không có mạng."

### 5.8 Cài đặt

Các nhóm, theo thứ tự:

1. **Nguồn giọng đọc** (chọn một):
   - TTS hệ thống — "Dùng giọng tiếng Việt đã cài trên thiết bị"
   - Microsoft Edge TTS — "Giọng tự nhiên · Cần kết nối mạng"
   - VieNeu (máy chủ riêng) — "Giọng clone chạy trên PC của bạn · Cần PC bật, gateway và cloudflared đang chạy"
2. Phần riêng theo nguồn đang chọn:
   - Hệ thống: nút **Chọn engine và giọng hệ thống** (mở cài đặt Android; quay lại thì app nạp lại engine).
   - Edge: **Giọng tiếng Việt**: Hoài My (giọng nữ), Nam Minh (giọng nam), kèm ghi chú gửi câu tới Microsoft.
   - VieNeu: hàng **Cài đặt VieNeu** → màn con; phụ đề "Giọng đang dùng: *tên*" hoặc "Chưa chọn giọng · kết nối và giọng clone".
3. **Điều chỉnh giọng đọc**: Tốc độ (0,5–3,0×), Cao độ (0,5–2,0×), lưu riêng cho từng nguồn; hàng **Nghe khi tắt màn hình** (mở hướng dẫn).
4. **Giao diện**: Theo cài đặt của máy / Sáng / Tối.
5. **Đọc truyện**: Tự ẩn thanh công cụ khi cuộn xuống (bật/tắt).
6. **Trình duyệt**: Chặn quảng cáo (bật/tắt, "Tắt nếu một trang hiển thị sai").
7. **Cập nhật**: "Phiên bản đang dùng: 0.15.1" · Tự động kiểm tra khi mở app (bật/tắt) · nút theo trạng thái: Kiểm tra cập nhật / Đang kiểm tra… / Có bản mới X · Xem / Đang tải bản X… / Cài đặt bản X.

Lỗi lưu: "Không lưu được cài đặt. Hãy thử lại."

### 5.9 Cài đặt VieNeu

- Khung thông tin quyền riêng tư: câu chỉ gửi tới máy chủ của người dùng qua Cloudflare; khóa kết nối lưu riêng, không nằm trong bản sao lưu; máy chủ lỗi thì chuyển sang TTS hệ thống, không sang Edge.
- **Máy chủ và kết nối**: địa chỉ máy chủ (cố định, chỉ xem) · nút **Kết nối với máy tính** (đã ghép nối thì **Ghép nối lại**) · khi đang chờ: "Mã xác nhận **123 456**. Trên máy tính, bấm Đồng ý nếu thấy cùng mã." kèm nút **Hủy** · trạng thái "Đã kết nối · VieNeu chạy *thiết bị*" hoặc lỗi: Máy tính chưa mở ghép nối. Trên trình quản lý gateway, bấm Ghép nối thiết bị rồi thử lại. / Máy tính đã từ chối thiết bị này. / Yêu cầu đã hết hạn. Hãy thử lại. / Gateway trên máy tính cần cập nhật để ghép nối. / Máy tính không còn nhận điện thoại này. Bấm Ghép nối lại. / Không kết nối được máy chủ. Kiểm tra PC đã bật, gateway và cloudflared đang chạy. / Máy chủ phản hồi quá lâu / Máy chủ báo lỗi / Lỗi chứng chỉ https / Địa chỉ không hợp lệ.
- **Giọng VieNeu**: danh sách giọng chọn một (giọng clone có nhãn "Giọng clone"), mỗi giọng có nút **Nghe thử**; chưa kết nối: "Kết nối với máy tính để xem danh sách giọng." Nút **Thêm giọng từ YouTube**, **Làm mới danh sách**.

**Hộp thoại Thêm giọng từ YouTube**
- Giải thích: máy chủ cắt 3–8 giây tiếng nói rõ; video có nhạc nền thì nhập mốc bắt đầu.
- Link YouTube · Tên giọng · Mốc bắt đầu (tùy chọn, `90` hoặc `1:30`) · ô xác nhận "Đây là giọng của tôi, hoặc tôi được người nói cho phép dùng. Tôi chỉ dùng để nghe riêng." (bắt buộc) · nút **Clone**.
- Đang chạy: "Đang tải và clone, có thể mất 1–2 phút…".
- Xong: "Đã tạo giọng "X" từ đoạn 12,0–18,5 giây." với **Nghe thử**, **Thử mốc khác**, **Dùng giọng này**, **Đóng**.

### 5.10 Hướng dẫn Nghe khi tắt màn hình

Hiện ở lần mở đầu và từ Cài đặt. Nội dung:
- Trạng thái tối ưu pin của Android (đã/chưa cho phép bỏ qua) + nút **Cho phép bỏ qua tối ưu pin**.
- Các bước riêng cho Xiaomi/HyperOS: Tiết kiệm pin → Không hạn chế; bật Tự khởi chạy; khóa app trong đa nhiệm. Nút **Mở thông tin ứng dụng**.
- Ghi chú: tên menu có thể khác theo máy, có thể tốn pin hơn, app không tự bật quyền. Nút **Đã hiểu**.

### 5.11 Cập nhật app

- Khi mở app (nếu bật) hoặc bấm kiểm tra: tìm bản mới trên GitHub Releases.
- Có bản mới → hộp thoại "Đã có phiên bản mới" · "Phiên bản X · 3,1 MB" · ghi chú phát hành · **Để sau** / **Tải xuống** (hoặc **Mở trang tải**).
- Đang tải → banner trên thanh tab: "Đang tải bản X… 42%" + **Huỷ**; xong: "Đã tải xong bản X" + **Cài đặt** / **Ẩn**.
- Thông báo: Bạn đang dùng phiên bản mới nhất · Không kiểm tra được cập nhật · Tải xuống thất bại · Hãy cho phép TTS Browser cài ứng dụng, quay lại rồi bấm Cài đặt · Không mở được trình cài đặt.

---

## 6. Quy tắc nghiệp vụ cần biết khi thiết kế

- **Một chương đang phát** toàn app. Mở chương khác trong màn đọc chỉ hiển thị; bấm Phát mới thay chương đang phát. Highlight và "Câu x/y" chỉ có khi màn đọc hiện đúng chương đang phát.
- **Tự sang chương** khi hết chương, trừ khi hẹn giờ "Hết chương".
- **Chương đã tải ưu tiên**: mở truyện, chuyển chương, tự đọc tiếp đều dùng bản offline nếu có, không cần mạng.
- **Audio tạo sẵn** chỉ được dùng khi Cài đặt đang chọn đúng giọng (và với Edge: đúng tốc độ/cao độ); nếu không, câu được tổng hợp trực tiếp như thường. VieNeu dùng lại audio ở mọi tốc độ.
- **Tiếp tục đúng câu**: vị trí lưu cả số câu và vị trí ký tự để khôi phục được khi cách tách câu thay đổi.
- **Edge và VieNeu cần mạng**; tiền tải vài câu tới trước để không có khoảng lặng. Mất kết nối → tự chuyển giọng hệ thống từ câu hiện tại.
- **Vùng đã chọn** gắn với tên miền, áp dụng cho mọi trang của miền đó cho tới khi bỏ.
- **Tổng số chương** = số app tự lấy từ web.

## 7. Trạng thái cần thiết kế cho mỗi màn

Mỗi màn cần có: đang tải (cả vùng và trong hàng/nút) · trống (lời mời kèm bước đầu tiên) · lỗi (nói chuyện gì xảy ra và cách sửa, có "Thử lại" khi hợp lý) · lỗi thoáng qua (snackbar) · trạng thái tắt/mờ của nút.

Kiểm tra với: chế độ sáng và tối, cỡ chữ hệ thống lớn, TalkBack, xoay ngang, đang phát nhạc khi thao tác.

## 8. Ràng buộc kỹ thuật ảnh hưởng thiết kế

- Android 8.0+, Jetpack Compose + Material 3. Font đóng gói sẵn (Literata, Be Vietnam Pro, Lora), không tải qua mạng.
- Trang web là WebView thật: không vẽ đè được bên trong trang ngoài viền chọn vùng.
- Nút trên thông báo/màn hình khóa do Android vẽ (chỉ quyết định được nút nào, không quyết định giao diện).
- Vùng chạm ≥ 48dp; hành động hay dùng ở nửa dưới màn.

## 9. Ngoài phạm vi hiện tại

Nhiều tab, đồng bộ đám mây, tài khoản, nhập TXT/EPUB, iOS, adapter riêng cho từng trang. Thiết kế không cần chỗ cho các phần này.

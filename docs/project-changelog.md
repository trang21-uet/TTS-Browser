# Changelog

Mỗi phiên bản có một mục `## [x.y.z]`. Workflow `release-apk.yml` lấy nội dung mục khớp với `versionName` làm ghi chú của GitHub release.

## [0.27.0] - 2026-12-29

### Added

- Lượt tải dừng vì giọng đã chọn bị lỗi (hoặc bạn bấm Dừng lúc đang tạo audio) có nút **Đổi giọng** trong màn **Tải xuống**: chọn giọng khác rồi **Tải tiếp** từ chương bị dừng. Chương đã xong giữ audio giọng cũ.

### Fixed

- Chương tải kèm audio mà chưa tạo xong audio không còn được tính là đã tải trong Thư viện, và vẫn nằm trong số chương mới để tải tiếp. Tab **Đã tải** ghi rõ "Chưa tải xong: có chữ, thiếu audio". Chữ của chương vẫn đọc được. Chương bị thiếu audio từ các bản trước không được nhận ra; muốn tạo lại thì xóa chương đã tải của truyện rồi tải lại.
- Chọn giọng VieNeu mà app không có địa chỉ máy chủ dùng được thì lượt tải báo lỗi, không còn âm thầm chỉ tải chữ.

## [0.26.0] - 2026-12-29

### Added

- Menu của truyện trong Thư viện có mục **Đánh dấu đã hoàn thành**. App không quét chương mới cho truyện đã đánh dấu, cả khi mở app lẫn khi bấm nút quét. Bìa truyện có dấu hai tick, dạng danh sách có dòng "Đã hoàn thành". **Bỏ đánh dấu hoàn thành** thì app kiểm tra lại truyện đó.

## [0.25.1] - 2026-12-28

Gồm cả các thay đổi của 0.24.0 và 0.25.0, hai bản không phát hành riêng.

### Added

- Truyện có nhiều phiên bản (dịch tay, dịch AI, convert): chương trước và chương sau giữ đúng phiên bản đang đọc, kể cả khi trang web trỏ sang phiên bản mặc định. Áp dụng cho nút trên màn đọc, thông báo và khi tự sang chương.
- Menu màn đọc có mục **Phiên bản** để đổi ngay sang bản khác của chương đang mở. App nhớ lựa chọn theo từng truyện.
- Bảng **Tải chương** có ô chọn phiên bản, mặc định là bản đang đọc. Chương đã tải của các phiên bản được giữ song song.
- App tự ẩn phần thừa ở đầu và cuối chương: tên chương lặp lại, ngày đăng, tên tác giả hoặc người dịch, lời chúc và cảm ơn độc giả, lời kêu gọi donate hoặc đăng ký kênh, dòng chỉ có link. Tắt được theo từng truyện.
- Giữ vào một đoạn trong màn đọc để ẩn đoạn đó, hoặc ẩn mọi đoạn có cùng cụm từ. Có nút **Hoàn tác**. Áp dụng ngay cho cả chương đã tải, audio của các câu còn lại vẫn dùng được.
- Menu màn đọc có mục **Lọc nội dung**: xem những đoạn đang bị ẩn và lý do; thêm, sửa, xóa quy tắc theo cụm từ, regex hoặc bộ chọn CSS, có xem thử trước khi lưu.
- Khi chạm chọn trên trang web, ngoài lấy một khối còn có thể **Bỏ khối** thừa, chọn được nhiều khối liền nhau.
- Mỗi quy tắc dùng cho riêng truyện đang đọc hoặc cho cả trang web.
- Đổi quy tắc theo khối thì app hỏi có tải lại các chương đã tải không. Câu không đổi vẫn dùng audio đã có.

### Changed

- Chương chưa có phiên bản đã chọn thì app dùng bản trang web đưa ra, báo một lần, rồi thử lại phiên bản đã chọn ở chương kế tiếp.
- **Chọn lại vùng nội dung** và **Bỏ vùng đã chọn** trong menu màn đọc được gộp vào **Lọc nội dung**. Vùng đã chọn trước đây được giữ nguyên, dùng cho cả trang web như cũ.
- Khi chạm chọn khối trên trang, thanh địa chỉ, mini player và thanh tab ẩn đi để thấy được trang, nhất là khi xoay ngang.

### Fixed

- Trang xác minh người dùng không còn bị coi là nội dung chương. Lượt tải dừng lại, có nút **Mở trang** để tự xác minh rồi **Thử lại** từ chương bị dừng; màn đọc và thư viện cũng có nút này.
- Trang báo không tồn tại (404) không còn bị lưu thành chương.
- Màn toàn màn hình có ô nhập (như thêm giọng từ YouTube) khi xoay ngang và mở bàn phím không còn bị nút che mất ô nhập.

## [0.23.1] - 2026-12-28

### Fixed

- Mở hoặc chuyển sang chương đã tải luôn hiện ngay, kể cả chương mới nhất. Trước đây chương đã tải mà chưa có link chương sau vẫn phải chờ tải trang web. Nay app tìm link chương sau ở chế độ nền; tìm được thì nút **Chương sau** tự bật.

## [0.23.0] - 2026-12-28

### Added

- Hàng đợi tải: đang tải một truyện vẫn chọn tải tiếp truyện khác được. Nút trong bảng tải đổi thành **Thêm N chương vào hàng đợi**, các truyện được tải lần lượt theo thứ tự thêm, mỗi truyện giữ số chương và giọng đã chọn. Thêm lại một truyện đang chờ thì lựa chọn mới thay lựa chọn cũ.
- Màn **Tải xuống**, tab Đang tải: danh sách truyện đang chờ, bỏ từng truyện hoặc bỏ hết. Truyện tải lỗi không chặn các truyện sau mà nằm ở mục **Chưa tải xong**, có nút Thử lại để tải tiếp từ chương lỗi.

### Changed

- **Dừng** chỉ dừng truyện đang tải; truyện kế tiếp trong hàng đợi bắt đầu ngay.

## [0.22.2] - 2026-12-24

### Fixed

- Chương mới nhất đã tải kèm audio không còn bị đổi sang giọng hệ thống giữa chừng khi tắt máy chủ VieNeu. Trước đây app lấy lại chữ của chương này từ web mỗi lần mở, nên chỉ cần trang đổi một câu là câu đó không còn khớp audio đã tải. Nay chương đã tải giữ nguyên chữ lúc tải; app chỉ lấy thêm link chương sau.

## [0.22.1] - 2026-12-23

### Changed

- **Thư viện** dạng lưới: truyện có chương mới hiện badge số chương mới ở góc trên trái bìa, thay cho dấu tick; bỏ nhãn "+N" ở góc dưới. Đọc tới hoặc tải xong chương mới nhất thì badge mất và dấu tick hiện lại; đọc hay tải một phần thì số trên badge giảm theo.
- Truyện có hơn 30 chương mới được quét tiếp sau khi tải xong, thay vì dừng ở 30 chương đầu.
- Tổng số chương lấy hoàn toàn từ web: khi quét chương mới, app cập nhật tổng theo danh sách chương trên trang hoặc số của chương mới nhất. Bỏ mục **Đặt tổng số chương** trong menu truyện; số đã nhập tay trước đây không còn được dùng.

## [0.22.0] - 2026-12-16

### Added

- **Thư viện** tự quét các truyện đã lưu khi mở app và báo chương mới: dưới tên truyện ở dạng danh sách hiện "N chương mới" (quá 30 chương thì "30+"), ở dạng lưới là nhãn "+N" ở góc bìa. Nút làm mới ở đầu màn hình để quét lại.
- Mục **Tải chương mới** trong menu truyện: mở bảng tải với số chương mới đã điền sẵn, vẫn chọn được giọng tạo audio.

### Changed

- Tải chương từ Thư viện bắt đầu từ chương mới đầu tiên, từ màn đọc bắt đầu từ chương sau chương đang mở, thay vì chương đang đọc (thường đã có sẵn).

## [0.21.1] - 2026-12-14

### Changed

- Menu **Tùy chọn** của màn đọc làm lại theo bản thiết kế: chỉ còn tiêu đề và các mục có icon với tên một dòng (dài quá thì cắt "…"), không còn dòng mô tả và đường kẻ; mọi mục cách đều nhau. Bỏ mục **Nghe khi tắt màn hình** (vẫn mở được trong Cài đặt).
- Menu của từng truyện trong **Thư viện** (nút ⋮ hoặc nhấn giữ) thành bảng trượt từ dưới lên giống menu màn đọc, tiêu đề là tên truyện.

### Fixed

- Các bảng trượt **Tùy chọn**, **Hiển thị** của màn đọc, menu truyện trong Thư viện và **Lịch sử** của Trình duyệt mở ra đủ cao để thấy hết nội dung, thay vì dừng ở nửa màn hình. Chỉ khi nội dung dài hơn màn hình mới phải cuộn.

## [0.21.0] - 2026-12-13

### Added

- Menu **Tùy chọn** của màn đọc thành bảng trượt từ dưới lên, có tên truyện · chương và dòng mô tả cho từng mục. Thêm ba mục mới ngay trong màn đọc: **Tải chương đọc offline** (bắt đầu từ chương đang mở, cần lưu truyện trước), **Giọng đọc** (hiện nguồn · giọng đang dùng, mở màn chọn giọng của nguồn đó) và **Nghe khi tắt màn hình**.

### Changed

- **Thêm giọng từ YouTube** chiếm toàn màn hình: ô Tên giọng và Mốc bắt đầu nằm cạnh nhau, nút Clone ghim ở đáy; xong thì có trang kết quả với nút Nghe thử, **Dùng giọng này**, **Thử mốc khác** (giữ nguyên link và tên đã nhập).
- **Nghe khi tắt màn hình** chiếm toàn màn hình, chia hai bước: tối ưu pin của Android (trạng thái hiện tại và nút cho phép) và các bước a/b/c riêng cho Xiaomi/HyperOS.
- "Chọn vùng khác" trong màn đọc đổi tên thành **Chọn lại vùng nội dung**.
- Chữ và màu theo bản thiết kế: chữ trên nút, nhãn ô nhập và tiêu đề nhóm Cài đặt in đậm; icon đầu hàng Cài đặt màu nâu; nút viền dùng chữ màu mực.

### Fixed

- Tiêu đề Literata ("Thư viện", "Cài đặt", tên chương, tiêu đề sheet) hiện đúng độ đậm. Trước đây mọi weight của font variable đều hiện ở mức thường (thấy trên Android 16).

## [0.20.0] - 2026-12-13

### Added

- **Nhấn giữ** một truyện trong Thư viện (lưới hoặc danh sách) để mở menu của truyện đó, không cần nhắm đúng nút ⋮.

### Fixed

- Nút menu (⋮) của từng truyện trong lưới Thư viện lại nhìn thấy được: biểu tượng tối vẽ thẳng lên bìa tối nên bị chìm; nay nằm trên nền tròn màu giấy như nhãn chương.

## [0.19.0] - 2026-12-12

### Added

- **Ghép nối với máy tính** thay cho việc chép token: trong **Cài đặt VieNeu**, bấm **Kết nối với máy tính**. App hiện mã 6 số; trên PC, trình quản lý gateway hiện yêu cầu kèm cùng mã, bấm **Đồng ý** là xong. Từ chối, hết hạn (2 phút), máy tính chưa mở ghép nối hay không tới được gateway đều có câu báo riêng.
- Gateway: endpoint `POST /pair` và `GET /pair/{id}` (không cần token, chỉ nhận khi trình quản lý đang mở ghép nối; tối đa 3 yêu cầu chờ, 5 lần mỗi IP mỗi phút). Trình quản lý có nút **Ghép nối thiết bị** (mở 2 phút) và hộp duyệt yêu cầu, tự nổi lên khi có yêu cầu mới.
- Nút **Ghép nối lại** khi máy tính đã xóa thiết bị (lỗi 401 nay nói rõ cần ghép nối lại).

### Changed

- **Cần cập nhật gateway trên PC** trước khi dùng bản này để ghép nối; gateway cũ làm app báo "Gateway trên máy tính cần cập nhật để ghép nối". Điện thoại đã có token từ bản cũ vẫn dùng tiếp, không phải ghép lại.
- App bỏ ô nhập token. Trình quản lý gateway bỏ nút "Thêm thiết bị" (token thủ công) và "Đổi token"; muốn cấp lại thì xóa thiết bị rồi ghép nối lại.

## [0.18.4] - 2026-12-12

### Fixed

- Tiêu đề **Cài đặt** không còn thấp hơn các tab khác: khoảng trống thanh trạng thái bị cộng hai lần.
- Ở cỡ chữ hệ thống lớn nhất, nhãn thanh tab ("Trình duyệt") không còn xuống dòng bị cắt, nhãn chương trên bìa không còn chỉ hiện "Ch.".
- Thông báo ở màn đọc (chuyển sang giọng hệ thống, lỗi lưu truyện) hiện ngay trên thanh đọc thay vì đè lên nó.
- TalkBack đọc nút tốc độ là "Tốc độ đọc 1,0x" thay vì chỉ "1,0x".
- Menu từng truyện trong Thư viện: "Xóa chương đã tải" và "Xóa ảnh bìa" có icon, chữ thẳng hàng với các mục khác.

### Changed

- Lưới Thư viện thêm cột khi xoay ngang thay vì giữ 3 bìa rất to; cầm dọc vẫn 3 cột.

## [0.18.3] - 2026-12-12

### Changed

- **Cài đặt › Nguồn giọng đọc** chỉ còn chọn máy chủ (TTS hệ thống, Microsoft Edge TTS, VieNeu) với mô tả ngắn, và một hàng "Giọng đọc" ghi giọng đang dùng. Chạm vào mở chỗ chọn giọng của nguồn đó: cài đặt TTS của Android, màn giọng Edge mới, hoặc màn VieNeu.
- Chọn giọng Edge (Hoài My, Nam Minh) chuyển sang màn con "Giọng đọc · Microsoft Edge TTS", kèm ghi chú câu đọc được gửi tới Microsoft. Cài đặt chính không còn danh sách giọng trải ra.
- Nhóm điều chỉnh ghi rõ nguồn đang chỉnh: "Điều chỉnh giọng đọc · Edge TTS".

## [0.18.2] - 2026-12-12

### Changed

- **Màn đọc** lấy màu của nền đọc cho cả thanh trên, không chỉ phần chữ; icon thanh trạng thái đổi sáng/tối theo nền (Sepia, Bạc hà, Đen).
- Thanh trên có tiêu đề hai dòng: tên chương, dưới là "tên truyện · 476/1200" (truyện chưa lưu thì là tên trang web).
- Đang hẹn giờ tắt thì nút hẹn giờ thành viên thuốc ghi thời gian còn lại ("23 phút", cập nhật mỗi phút) hoặc "Hết chương".
- Thanh đọc có vạch tiến độ chương mảnh ở trên cùng, theo câu đang đọc.
- Bảng Hẹn giờ tắt: dòng trạng thái nói còn bao lâu và việc giọng đọc nhỏ dần rồi dừng, lưới 15/30/45/60 phút đánh dấu ô đang chạy, "Hết chương" có mô tả, "Tắt hẹn giờ" chỉ hiện khi đang hẹn.

## [0.18.1] - 2026-12-12

### Changed

- **Tải chương đọc offline** giờ là bảng trượt từ dưới lên thay cho hộp thoại. Dòng đầu ghi tên truyện và chương bắt đầu ("· bắt đầu từ Ch. 476"); số chương gõ thẳng vào ô số, bỏ các nút 10/20/50/100; nút ghi rõ "Tải 12 chương". Nhập 0, quá 500 hoặc để trống thì ô báo đỏ và nút tắt. Bàn phím mở không che nút.
- Giọng tạo audio chọn trong một menu chia nhóm Không tạo audio / Edge TTS / VieNeu; giọng clone có nhãn "Giọng clone", nhóm VieNeu chỉ hiện khi máy chủ VieNeu trả được danh sách giọng. Menu cao tối đa khoảng 5 mục, nhiều giọng hơn thì cuộn, và mở ra đã cuộn tới giọng đang chọn.

## [0.18.0] - 2026-12-12

### Added

- **Thẻ Nghe tiếp** ở đầu Thư viện: truyện đọc gần nhất với bìa, tên chương, câu đang dừng và tiến độ "476/1200 chương", nút "Đọc tiếp" mở đúng chương và câu đã lưu. Chạm cả thẻ cũng được.
- Thư viện trống giờ hướng dẫn ba bước để lưu truyện đầu tiên và có nút "Mở trình duyệt" chuyển thẳng sang tab Trình duyệt.

### Changed

- Đang tải chương thì card tiến độ nằm ngay dưới tiêu đề Thư viện (vòng xoay, "Đang tải … 12/50 chương", thanh tiến độ mảnh, nút "Dừng"); chạm card mở màn Tải xuống.
- Tiêu đề "Thư viện" lớn hơn, kiểu chữ có chân; danh sách truyện có tiêu đề nhóm "Tất cả truyện · N" và cuộn cùng thẻ Nghe tiếp.
- Hộp thoại xóa truyện nêu tên truyện, và nếu có chương đã tải thì ghi rõ số chương cùng dung lượng audio sẽ bị xóa.
- Hộp thoại tổng số chương ghi tên truyện, cho biết app tự tìm được bao nhiêu chương và nút "Lưu" nổi bật.
- Trạng thái trống ở các màn (Thư viện, Tải xuống) có icon trong vòng tròn màu giấy.

## [0.17.1] - 2026-12-12

### Changed

- **App mở vào Thư viện**, và thanh tab giờ theo thứ tự **Thư viện · Trình duyệt · Cài đặt**. Vì Thư viện là tab gốc, bấm Back ở Trình duyệt hoặc Cài đặt sẽ về Thư viện; Back ở Thư viện thoát app.
- Thanh tab phẳng hơn: nền giấy nhạt với đường kẻ mảnh ở trên, tab đang chọn có viên thuốc màu kem sau icon và nhãn đậm.
- Mini player cao hơn và dễ đọc hơn: tên chương đậm, dòng phụ ghi cả nguồn giọng ("Câu 12/340 · Edge TTS"), nút Phát/Tạm dừng tròn màu nâu đất, vạch tiến độ chương mảnh ở mép trên.
- Banner cập nhật dùng nút "Ẩn" và "Cài đặt" thay cho dấu ×. Hộp thoại "Đã có phiên bản mới" ghi cả bản đang dùng, ghi chú phát hành có tiêu đề tiếng Việt (Thêm, Thay đổi, Sửa lỗi) trong một khối riêng, nút "Tải xuống" nổi bật.

### Fixed

- Vòng xoay chờ trên nút Phát/Tạm dừng màn đọc không còn lẫn vào nền nút.

## [0.17.0] - 2026-12-12

### Added

- **Nhập số chính xác cho mọi thanh trượt**: cỡ chữ và tốc độ đọc trong bảng Hiển thị của màn đọc, tốc độ và cao độ trong Cài đặt và trong hộp thoại tải chương giờ có ô số bên cạnh, kèm khoảng cho phép ("0,5–3,0"). Kéo thanh thì ô số đổi theo; gõ số rồi bấm Xong hoặc đóng bàn phím thì lưu. Số ngoài khoảng được đưa về biên gần nhất, ví dụ gõ "3,5" cho tốc độ thì lưu 3,0. Số thập phân hiển thị bằng dấu phẩy, gõ dấu chấm cũng được.

### Changed

- Hộp thoại xóa truyện và xóa chương đã tải có nút xác nhận màu đỏ ("Xóa truyện", "Xóa chương đã tải") và nút "Giữ lại" thay cho "Hủy".
- Thanh trượt gọn hơn: nút kéo tròn nhỏ trên thanh mảnh, thay cho nút kéo dạng thanh đứng to.

### Fixed

- **Thanh địa chỉ và thanh tab không còn nhấp nháy** ở tab Trình duyệt khi trang chỉ dài hơn màn hình một chút. Trước đây kéo xuống làm hai thanh ẩn đi, trang không còn gì để cuộn nên nhảy về đầu, hai thanh hiện lại rồi lặp lại. Giờ hai thanh chỉ tự ẩn khi trang vẫn cuộn được sau khi ẩn; trang dài vẫn ẩn khi kéo xuống và hiện lại khi kéo lên như cũ.

## [0.16.1] - 2026-12-12

### Fixed

- **Giọng VieNeu đọc đúng các câu rất ngắn** như "Ầm! Ầm! Ầm!": trước đây mỗi chữ "Ầm!" được gửi riêng thành một câu, và mô hình đọc sai hoặc chèn âm lạ. Giờ câu dưới 3 từ được gộp với câu kế tiếp trong cùng đoạn (hoặc câu trước, nếu là câu cuối đoạn). Riêng với VieNeu, dấu kết thúc của các đoạn ngắn này được đổi thành "..." khi gửi đi, nên câu được đọc thành "Ầm... Ầm... Ầm... Cánh cửa rung lên.". Chữ hiển thị trên màn hình không đổi; câu đã gộp được tô sáng cùng lúc, với mọi giọng đọc.
- Với chương đã tải trước bản này, những câu bị gộp lại sẽ không còn khớp với audio đã lưu, nên chúng được tạo lại khi nghe (cần mạng). Các câu còn lại vẫn phát từ audio đã tải.

## [0.16.0] - 2026-12-12

### Added

- **Thử lại chương tải lỗi**: trong tab **Đang tải** của màn Tải xuống, chương bị lỗi (hoặc dừng giữa chừng) có nút **Thử lại**. Việc tải tiếp tục từ chính chương đó với cùng giọng tạo audio, giữ nguyên các chương đã xong và tải cho đủ số chương đã chọn lúc đầu.

## [0.15.1] - 2026-12-11

### Changed

- **Tải chương bằng giọng VieNeu nhanh hơn**: app gửi tối đa 16 câu cùng lúc (trước là 6) và gửi câu mới ngay khi một câu xong, thay vì chờ cả nhóm 6 câu. GPU của máy chủ VieNeu (xử lý tối đa 16 luồng cùng lúc) được dùng gần hết. Lúc đọc trực tiếp vẫn tiền tải 6 câu như cũ.
- **Audio VieNeu đã tải nhỏ hơn khoảng 10 lần**: mỗi câu được nén từ WAV sang Opus 32 kbps trước khi lưu (khoảng 0,25 MB mỗi phút thay vì 2,9 MB). Cần Android 10 trở lên; máy cũ hơn hoặc khi nén lỗi thì vẫn lưu WAV như trước. Audio đã tải trước bản này vẫn là WAV và vẫn phát bình thường. Audio Edge vốn là MP3 nên không đổi.

## [0.15.0] - 2026-12-11

### Added

- **Tải chương** giờ tạo sẵn audio kèm theo bằng giọng Edge hoặc VieNeu: sau khi lưu chữ của mỗi chương, app tạo audio từng câu bằng giọng đã chọn rồi lưu vào máy. Nghe chương đã tải không cần mạng và không phải chờ tải câu. Giọng hệ thống vẫn chỉ tải chữ (giọng này đọc ngay trên máy).
- Hộp thoại tải có phần chọn giọng tạo audio: Chỉ tải chữ, Hoài My, Nam Minh, hoặc các giọng trên máy chủ VieNeu (chỉ hiện khi máy chủ trả về danh sách). Mặc định là giọng đang dùng để nghe. Với Edge, chỉnh được tốc độ và cao độ của audio ngay trong hộp thoại; VieNeu không có hai thanh này vì tốc độ và cao độ được áp lúc phát. Khi chọn khác Cài đặt, hộp thoại nhắc rằng audio chỉ được phát khi Cài đặt chọn đúng giọng đó.
- Màn **Tải xuống** (nút tải ở đầu Thư viện, hoặc chạm thanh tiến độ) có hai tab. **Đang tải**: truyện, giọng tạo audio, số chương xong, nút Dừng, và từng chương với bước đang làm (tải trang, tạo audio x/y câu, xong, lỗi). **Đã tải**: mỗi truyện có số chương, số chương có audio và dung lượng audio; chạm để xem từng chương, nút thùng rác để xóa chương đã tải của truyện.
- Thanh tiến độ ghi "Đang tải và tạo audio"; nếu không tạo được audio (mất mạng, máy chủ VieNeu tắt), việc tải dừng lại, chữ của chương đã lưu vẫn còn và lần tải sau chỉ tạo phần audio còn thiếu.

### Changed

- **Xóa chương đã tải** và **xóa truyện** xóa luôn audio đã tạo; audio dùng chung với truyện khác được giữ. Thư mục audio không nằm trong bản sao lưu.
- Đổi giọng, hoặc đổi tốc độ/cao độ của giọng Edge, sau khi tải thì câu đó lại được tải qua mạng như trước (VieNeu dùng lại audio ở mọi tốc độ).

## [0.14.0] - 2026-12-11

### Added

- **Cài đặt → Giao diện**: chọn Sáng, Tối hoặc Theo cài đặt của máy. Áp dụng ngay cho cả app, kể cả màu icon trên thanh trạng thái; nền đọc "Hệ thống" của trình đọc cũng theo lựa chọn này.

### Changed

- **Cài đặt** chia thành các thẻ: Nguồn giọng đọc, giọng hoặc màn VieNeu của nguồn đang chọn, Điều chỉnh giọng đọc, Giao diện, Đọc truyện, Trình duyệt, Cập nhật. Nguồn đang chọn được tô nền; "Cài đặt VieNeu", "Nghe khi tắt màn hình" và "Cài đặt giọng hệ thống" là hàng có mũi tên.
- **VieNeu**: ghi chú quyền riêng tư thành khung thông tin ở đầu màn; thẻ "Máy chủ và kết nối" gồm địa chỉ, token, nút "Lưu và kiểm tra kết nối" rộng hết hàng và nhãn "Đã kết nối"; thẻ "Giọng VieNeu" chứa danh sách giọng cùng nút "Thêm giọng từ YouTube" và "Làm mới danh sách".

## [0.13.0] - 2026-12-11

### Added

- **Thư viện** hiện tiến độ ngay trên bìa: `476/1200` khi biết tổng số chương, `Ch. 476` khi chưa biết. Số chương đang đọc lấy từ tên chương hoặc địa chỉ trang.
- Tổng số chương được tự tìm khi trang chương có ô chọn hoặc danh sách chương, và chỉ tăng lên. Menu của mỗi truyện có thêm **Đặt tổng số chương** để tự nhập (để trống thì quay lại số tự tìm).
- Dấu tick xanh trên bìa cho truyện có chương đã tải để đọc offline.

### Changed

- Thư viện dạng lưới hiện 3 cột thay vì 2.
- Ô nhập dùng nền giấy đậm hơn một bậc để vẫn nổi rõ trên hộp thoại.
- Cơ sở dữ liệu: bảng `book` thêm hai cột `detectedTotalChapters` và `userTotalChapters` (Room 5 → 6, tự migration, giữ nguyên truyện đã lưu).

## [0.12.0] - 2026-12-11

### Changed

- **Trình đọc**: thanh điều khiển dưới đáy thay bằng thanh TTS nổi bo tròn, cùng màu giấy với nền đọc đang chọn. Thanh ghi nguồn giọng đang dùng (TTS hệ thống, Edge TTS hoặc VieNeu PC), vị trí câu và tốc độ (ví dụ `1,2x`, chạm để chỉnh trong **Hiển thị**), cùng các nút câu trước, chương trước, phát/tạm dừng, chương sau, câu sau. Chữ truyện cuộn được lên trên thanh, nút "về câu đang đọc" nằm ngay trên thanh.

## [0.11.0] - 2026-12-11

### Changed

- **Trình duyệt**: thanh địa chỉ chuyển xuống cạnh dưới màn hình, trong tầm ngón cái; vạch tiến độ tải trang chạy dọc mép trên của thanh. Nút **Đọc** là viên thuốc nổi ngay trên thanh địa chỉ. Khi gõ, thanh nằm sát trên bàn phím; đóng bàn phím bằng nút Back thì thanh hiện lại địa chỉ trang.

### Fixed

- Chữ gợi ý trong ô địa chỉ không còn xuống dòng làm ô cao gấp đôi (rút gọn thành "Tìm hoặc nhập địa chỉ"; ô nhập một dòng luôn cắt gợi ý dài bằng "…").

## [0.10.1] - 2026-12-11

### Changed

- Giao diện mới **Zen Paper**: nền giấy kem ấm, chữ nâu than, điểm nhấn nâu đất; chế độ tối là cùng tông giấy dưới đèn đọc. App dùng bảng màu cố định, không còn đổi màu theo hình nền (dynamic color).
- Tiêu đề và chữ truyện mặc định dùng font serif Literata (đóng gói sẵn trong app); nút, nhãn và danh sách dùng Be Vietnam Pro. Câu đang đọc được tô vàng kem dịu mắt.
- Màn trống và màn đang tải (Thư viện, Lịch sử, Bookmark, Cài đặt) dùng chung một kiểu trình bày.

## [0.10.0] - 2026-12-11

### Added

- **Nghe thử từng giọng VieNeu**: mỗi giọng trong danh sách có nút phát một câu mẫu. Gateway tạo sẵn file mẫu cho mọi giọng khi khởi động và cho giọng mới ngay sau khi clone, nên thường nghe được ngay.

### Changed

- Cài đặt VieNeu (token, chọn giọng, thêm giọng từ YouTube) chuyển vào màn hình con **Cài đặt VieNeu**, mở từ **Cài đặt** khi đang chọn nguồn giọng VieNeu. Dòng này hiện giọng đang dùng.

## [0.9.2] - 2026-12-11

### Added

- Nguồn giọng mới **VieNeu (máy chủ riêng)** trong **Cài đặt**: đọc truyện bằng giọng clone chạy trên PC của bạn (VieNeu-TTS qua `server/voice-gateway`), kết nối qua địa chỉ cố định `tts-server.crysp.online` (cloudflared tunnel). Chỉ cần nhập token, bấm **Lưu và kiểm tra kết nối**, rồi chọn giọng trong danh sách của máy chủ. Tốc độ và cao độ chỉnh riêng cho VieNeu.
- **Thêm giọng từ YouTube**: dán link, đặt tên, nhập mốc bắt đầu nếu cần, xác nhận có quyền dùng giọng này; máy chủ cắt một đoạn 3–8 giây để clone. Có **Nghe thử** đoạn mẫu và **Thử mốc khác**.
- Khi máy chủ VieNeu không phản hồi (PC tắt, đang ngủ, gateway hoặc cloudflared chưa chạy), app chuyển sang giọng hệ thống và báo một lần. Văn bản không bao giờ được chuyển sang Edge.

### Changed

- Token VieNeu được lưu riêng và không nằm trong bản sao lưu Android. App chỉ kết nối máy chủ qua https.
- Nội bộ: vòng tiền tải và playlist ExoPlayer của Edge được tách thành engine phát theo câu dùng chung cho Edge và VieNeu. Hành vi Edge không đổi.

## [0.8.0] - 2026-11-22

### Added

- Thanh scroll dọc trong chế độ đọc: cho phép cuộn nhanh qua toàn bộ chương truyện bằng cách kéo thumb; nhấn giữ vào thumb để mở rộng thanh cuộn và tăng độ mờ lên 1 (rõ nét); bấm vào khoảng track phía trên hoặc dưới thumb để cuộn lên/xuống một trang màn hình. Thanh cuộn luôn hiển thị và tự thích ứng màu sắc theo màu nền/màu chữ của màn hình đọc.

## [0.7.0] - 2026-11-16

### Added

- Tải trước chương truyện để đọc offline: trong **Thư viện**, menu ⋮ của một truyện → **Tải chương để đọc offline**, chọn số chương (10/20/50/100 hoặc tự nhập, tối đa 500) bắt đầu từ chương đang đọc. App lần lượt theo nút "Chương sau", có thanh tiến độ và nút **Dừng**; chương đã tải không tải lại.
- Chương đã tải mở ngay không cần mạng: khi mở truyện từ Thư viện, chuyển chương trước/sau và tự đọc sang chương tiếp. Thẻ truyện hiện số chương đã tải; menu có **Xóa chương đã tải**. Xóa truyện cũng xóa các chương đã tải.

## [0.6.2] - 2026-11-13

### Changed

- Tên chương giờ được đọc thành tiếng ở đầu chương (và tô sáng như một câu), thay vì chỉ hiển thị.

### Fixed

- Bỏ các dòng chỉ gồm hashtag (ví dụ `#CTCL #akay` ở đầu chương trên akaytruyen.com) khỏi nội dung truyện.

## [0.6.1] - 2026-11-13

### Fixed

- Màu nền và màu chữ chọn trong **Hiển thị** chỉ áp dụng cho nội dung truyện; thanh tiêu đề, thanh điều khiển và các bảng/hộp thoại của màn hình đọc giữ theme của app.
- Câu trong nội dung truyện không còn bị tô xanh và gạch dưới.

## [0.6.0] - 2026-11-13

### Added

- Chặn quảng cáo trong trình duyệt: bỏ qua các yêu cầu tới máy chủ quảng cáo và theo dõi (danh sách `ad-hosts.txt` đóng gói trong app) để trang tải nhanh và ít popup hơn; không chặn trang đang mở. Cũng áp dụng khi app tải chương nền. Bật mặc định, tắt ở **Cài đặt → Trình duyệt**.

## [0.5.0] - 2026-11-13

### Added

- Tùy chọn hiển thị cho màn hình đọc (nút **Hiển thị**): chọn phông chữ (mặc định, Be Vietnam Pro, Lora, Serif, Monospace), cỡ chữ, màu nền (thêm Bạc hà và Đen) và màu chữ riêng (Tự động, Đen, Than, Nâu, Xám, Kem, Trắng). Be Vietnam Pro và Lora được đóng gói theo giấy phép SIL OFL.
- Tự ẩn thanh công cụ khi cuộn xuống, cuộn lên để hiện lại: thanh địa chỉ, mini player và thanh tab của trình duyệt; thanh tiêu đề và thanh điều khiển của màn hình đọc. Bật mặc định, tắt ở **Cài đặt → Đọc truyện**.

### Changed

- Màn hình đọc dễ nhìn hơn: giãn dòng 1.7, đoạn cách nhau rộng hơn, lề 24dp và cột chữ tối đa 680dp, căn giữa trên màn hình rộng.

## [0.4.0] - 2026-11-12

### Added

- Ảnh bìa cho từng truyện: khi lưu truyện, app lấy ảnh đại diện (`og:image`) của trang truyện làm bìa; có thể đổi sang ảnh trong máy hoặc xóa bằng menu ⋮ của truyện.
- Thư viện có hai cách xem, đổi bằng nút ở đầu màn hình (được nhớ lại): lưới 2 truyện mỗi dòng với ảnh bìa lớn, hoặc danh sách; cả hai đều hiện tên truyện và chương đang đọc.

### Changed

- Cơ sở dữ liệu thêm cột ảnh bìa (tự migrate, giữ nguyên truyện đã lưu); truyện đã lưu trước đây chưa có bìa cho đến khi chọn ảnh hoặc lưu lại từ trang truyện.

## [0.3.1] - 2026-11-12

### Fixed

- Giữ đăng nhập của trang truyện: bật cookie bên thứ ba cho trình duyệt và trang tải ngầm, và ghi cookie xuống đĩa ngay sau mỗi trang, khi app tạm dừng và sau khi tải chương.

## [0.3.0] - 2026-11-12

### Added

- Kiểm tra cập nhật: app tự tìm bản mới trên GitHub khi mở (tắt được), hoặc bấm **Cài đặt → Cập nhật → Kiểm tra cập nhật**.
- Tải APK bản mới ngay trong app, có thanh tiến độ chạy nền và nút Huỷ; tải xong bấm **Cài đặt** để mở trình cài đặt của Android.

## [0.2.0] - 2026-11-12

### Added

- Tự động đọc tiếp chương sau khi đọc hết chương hiện tại (hẹn giờ "hết chương" vẫn dừng lại).
- Nút trước/sau của thông báo, màn hình khóa và tai nghe chuyển chương trước/sau.

### Changed

- Thanh điều khiển của chế độ đọc: chuyển chương trước/sau là nút chính cạnh nút phát, tua câu trước/sau nằm ở hai bên ngoài.

## [0.1.0] - 2026-11-12

Bản phát hành đầu tiên.

### Added

- Trình duyệt trong app với thanh địa chỉ, lịch sử và dấu trang.
- Trích nội dung chương bằng Readability, có chọn vùng nội dung thủ công.
- Đọc bằng TTS hệ thống hoặc Microsoft Edge TTS, nghe nền khi tắt màn hình.
- Chế độ đọc có highlight câu, mini player, chuyển chương trước/sau.
- Thư viện, lưu tiến độ đọc, hẹn giờ tắt.

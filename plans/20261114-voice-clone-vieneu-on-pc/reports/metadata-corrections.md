# Lỗi trong metadata.csv của dataset fine-tune

File cần sửa: `D:\vieneu-server\finetune\dataset\metadata.csv` (150 dòng, dạng `clip_xxxx.wav|văn bản`). Audio tương ứng nằm trong `D:\vieneu-server\finetune\dataset\raw_audio\`.

Nguồn phát hiện: đối chiếu Whisper với phụ đề YouTube, cộng với đọc lại toàn bộ 150 dòng. Dấu phẩy đặt sai giữa cụm từ là lỗi của script cắt clip, tôi đã sửa, bạn không cần quan tâm.

Quy tắc chung: **viết đúng những gì bạn đã đọc trong audio.** Cách nói lóng hay nói tránh có chủ ý (hấp diêm, đá trứng cút, cầu cơ, kẻ…) thì giữ nguyên.

## A. Lỗi chắc chắn

Nếu bạn đồng ý, tôi sẽ sửa tự động phần này.

| Clip | Đang ghi | Sửa thành |
|---|---|---|
| 0002, 0175 | trôn | chôn |
| 0006 | hay nhìn và máy quay | hay nhìn vào máy quay |
| 0010 | vác theo sát | vác theo xác |
| 0012 | cái mắc là dark comedy | cái mác là dark comedy |
| 0014 | như thế, Cả thế giới | như thể cả thế giới |
| 0016 | bận biệu · cầu lọc bộ · Cứ mà | bận bịu · câu lạc bộ · Cơ mà |
| 0017 | túi sách | túi xách |
| 0019 | không ngại la vào | không ngại lao vào |
| 0021 | rán nhãn | dán nhãn |
| 0023 | Bắt đầu Fiona còn tưởng | Ban đầu Fiona còn tưởng |
| 0029 | Đã thấy còn hơi mama boy | Đã thế còn hơi mama boy |
| 0034 | trình phục | chinh phục |
| 0037 | lạng quyền | lạm quyền |
| 0039 | đảo hơn ảo nước lã | đào hơn ao nước lã |
| 0042 | khỉ ho có gái | khỉ ho cò gáy |
| 0043 | trăng trả | trang trải |
| 0044 | giỏi da ngốc Á | giỏi giang gốc Á |
| 0046 | dây dép | giày dép |
| 0049 | kiểm chế | kiềm chế |
| 0053 | mắt mẻ | mát mẻ |
| 0057 | đá trưng cút | đá trứng cút |
| 0058 | lão giả Frank | lão già Frank |
| 0061 | thằng ớt ơ · dâu ria | thằng ất ơ · râu ria |
| 0063 | đùa dỡn · ngựa ngùng | đùa giỡn · ngượng ngùng |
| 0065 | tay chống của bản nhạc | tay trống của ban nhạc |
| 0069 | sỏ khuyên mũi | xỏ khuyên mũi |
| 0070 | God Girl · việc tây đình | Goth Girl · việc tày đình |
| 0081 | Và lại cô là | Vả lại cô là |
| 0086 | đứa em mút | đứa em út |
| 0090 | nghịch ngợ · của em gái Debbie | nghịch ngợm · cô em gái Debbie |
| 0092 | say khớt | say khướt |
| 0093 | Và một buổi sáng đẹp rời · đi dạ | Vào một buổi sáng đẹp trời · đi dạo |
| 0094 | cứ thế bé về nhà | cứ thế bế về nhà |
| 0096, 0112, 0116 | nghịch ngầm | nghịch ngợm |
| 0098 | vận chuyển và cháo hàng | vận chuyển và trao hàng |
| 0099, 0105 | xuân sẻ | suôn sẻ |
| 0102, 0126, 0183 | cứu mang | cưu mang |
| 0105 | viện dẫn lão · ăn trộn · con đàn trao đống | viện dưỡng lão · ăn trộm · con đàn cháu đống |
| 0107 | đáng trí | đãng trí |
| 0109 | giả soát | rà soát |
| 0115 | bàn nhạc · tan giã | ban nhạc · tan rã |
| 0116 | Với bất ngờ thay | Và bất ngờ thay |
| 0118 | chẳng vào đầu | choảng vào đầu |
| 0119 | bạn ta bảo | bạn tao bảo |
| 0120 | thao mà đập phá | tha hồ mà đập phá |
| 0128 | mảnh kép | mảnh ghép |
| 0132 | người gì quá cố · Frank thả nghĩ | người dì quá cố · Frank thà nghĩ |
| 0133 | xin vóng mặt | xin vắng mặt |
| 0134 | tiệc tùm · sương máu | tiệc tùng · xương máu |
| 0139 | sinh đẹp | xinh đẹp |
| 0140 | thự hưởng · run dẩy | thừa hưởng · run rẩy |
| 0141 | đi làn · dung trung | đi làm · dùng chung |
| 0142 | quây dối (2 chỗ) · Giám cá | quấy rối · Dám cá |
| 0143 | nước đáy | nước đái |
| 0145 | nhân vật vụ · tinh tiết | nhân vật phụ · tình tiết |
| 0148 | ngay xưa | ngày xưa |
| 0149 | tán dốc | tán dóc |
| 0150 | cá cửa | cá cược |
| 0153 | Con rẽ và ngõ nhỏ | Còn rẽ vào ngõ nhỏ |
| 0155 | mận bịu | bận bịu |
| 0160 | buồn hàng | buôn hàng |
| 0163 | mấy kiểu bóng bánh | mấy kèo bóng banh |
| 0165 | Cứ cầu cơm tới gần | Cứ có cớm tới gần |
| 0170 | vác chai lạ | vác trai lạ |
| 0174 | Đến tàu tán | Để tẩu tán |
| 0176 | bấy bán | bày bán |
| 0181 | rắt bên hông | dắt bên hông |
| 0183 | đeo nghĩa đen · Các lòng thương người | Theo nghĩa đen · Cái lòng thương người |
| 0184 | cô lọc bộ | câu lạc bộ |

## B. Cần bạn nghe lại để quyết định

| Clip | Đang ghi | Tôi đoán | Ghi chú |
|---|---|---|---|
| 0004, 0146 | content thịnh tu · tôi còn quại | ? | Tên người hoặc tên kênh, chỉ bạn biết |
| 0009 | nghịch ngu nhất nhà | nghịch ngợm nhất nhà | |
| 0016 | không tạ tốn lắm | không tốn kém lắm? | |
| 0017 | anh chàng bành dai · xông phi | bảnh trai · xông pha? | |
| 0020 | sẵn sàng đánh cửa | đánh cược? | |
| 0025 | sim lỏ cô đã lâu | simp lỏ? | |
| 0026 | bad boy and good good boy and fun | ? | Câu bị nhận dạng lộn xộn. Nếu khó sửa thì xóa clip |
| 0029 | Vừa nớt | Vừa non nớt? | |
| 0050 | một thằng danh | thằng ranh? | |
| 0055 | nốn lừng toàn thời gian | ? | |
| 0063 | khoe thân mình trong chú | khoe thân mình cho ông chú? | |
| 0065 | Trước khi thầy nói đến | Trước khi nói đến? | |
| 0066 | ông mời Bình Diệu Mơ | ? | |
| 0068 | học kẻ năng khiếu | học kèn năng khiếu? | |
| 0083 | cash lom lom | Cash lóng ngóng? | |
| 0106 | làm vài bồ với cụ | làm vài pô với cụ? | |
| 0110 | Cầm ở ngoài Debbie ra | Trừ Debbie ra? | |
| 0118 | khắp lóc · vô cao | ? · vu cáo | Cuối 0118 và đầu 0119 ("trong nó") là một câu bị cắt đôi |
| 0130 | cầm lên hoang đả | ? | |
| 0133 | Chứ có chai bia bạn gọi pha tồi | Chỉ có chai bia bạn gọi phát tới? | |
| 0139 | bắt em vì tội vơ | ? | |
| 0140 | nghĩ tử an toàn · con ca rủ | ? | |
| 0141 | của lung tung dùng tạ | ? | |
| 0177 | đút với đít Frank | đút vô đít Frank? | |

## C. Thiếu chữ, bắt buộc sửa hoặc xóa clip

| Clip | Vấn đề |
|---|---|
| 0144 | Audio có đoạn "…hay dành cho bất cứ một gia đình nào, mọi người chỉ đơn giản là một tập thể, quan tâm chăm sóc…" nhưng văn bản thiếu. Thêm vào giữa "dành cho nhau." và "Và giúp đỡ", hoặc xóa dòng này. |

## D. Tên riêng: mỗi tên chỉ một cách viết

Cùng một tên mà viết nhiều kiểu thì model học lẫn lộn cách đọc. Chọn một cách viết gần với cách bạn đọc nhất rồi thay ở mọi nơi:

| Nhân vật | Đang có các kiểu |
|---|---|
| Gallagher | Galaffer, Galapher, Gallagher, gala phờ |
| Lip | Lip, Leaf (0041), Liv (0057), Liz (0095), lít (0049) |
| Carl | Carl (0096, 0098), Cao (0009, 0110, 0112, 0116, 0119), khao (0120) |
| Liam | Liam (0125–0128), liềm (0009, 0086, 0121) |
| Sheila | Sheila, Scheller (0140), Schaller (0047) |
| Ginger | Ginger (0102), Gingger (0103, 0104) |

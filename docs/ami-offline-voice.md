# Giọng Ami (offline)

Asa đọc bằng giọng hệ thống (Android `vi-VN`) cho đến khi người dùng tải gói
Ami trong Cài đặt. Gói hỏng, tải lỗi, hoặc máy không chạy được model thì câu
đó vẫn đọc bằng giọng hệ thống. Không chặn lời thoại.

## Gói

- Phiên bản nhúng trong app: `app_offline_pack_v1` (~497 MB).
- Manifest nằm trong APK (`androidApp/src/main/assets/ami/pack_manifest.json`), không tải manifest ẩn danh.
- URL mặc định: `https://drive.usercontent.google.com/download?id={file_id}&export=download&confirm=t`.
- Thư mục Drive đã chia sẻ “bất kỳ ai có liên kết”. Bản gỡ lỗi có ô “Nguồn gói” để trỏ tới máy chủ khác (`{file_id}` hoặc URL kết thúc bằng id).
- Tải có `Range`, tạm dừng / tiếp tục, hủy, xóa. File ghép `vieneu_backbone_shared.data` từ 5 phần rồi kiểm sha256 cả file `c7c07219…`.
- Cài đặt nguyên tử: thư mục tạm → xác minh → đổi tên. Gói cũ còn nếu bản mới lỗi.
- Chỉ Wi-Fi mặc định bật, và được giữ suốt lượt tải, không chỉ lúc bấm Tải. Mỗi kết nối, kể cả từng bước chuyển hướng, kiểm tra lại chính sách trước khi mở. Mất Wi-Fi, hoặc bật tùy chọn khi đang dùng mạng di động, thì tạm dừng ngay, đóng kết nối của gói, giữ phần đã tải và hiện lý do Wi-Fi. Tiếp tục khi có Wi-Fi hoặc khi tắt tùy chọn. Không khóa mạng của phần còn lại của app.
- Trước lúc tải và lúc tiếp tục, app tính phần dung lượng còn phải ghi: file đã đúng kích thước và đúng checksum, phần ghép đúng mốc và đúng checksum từng lát, và file anh em hard-link đúng checksum được trừ; file quá cỡ, file lệch mốc, file đủ byte nhưng sai checksum, file anh em sai checksum, và part tạm trùng không được trừ. File anh em sai checksum không được nhân bản. Phần ghép đang giữ mà sai checksum bị cắt tới lát đúng cuối rồi tải tiếp từ đó. Nếu file đó đang hard-link với gói anh em, app tách bản riêng trước khi cắt để gói đã cài giữ nguyên byte và độ dài. Bản copy (không hard-link) vẫn cần chỗ mới. Gói cũ nằm yên cho đến khi gói mới xuất bản. Luôn chừa thêm khoảng 96 MB để một part kịp nằm cạnh file đang ghép.
- Ami chỉ chọn được sau khi mọi file đúng kích thước và đúng phiên bản.

Chạy kiểm tra Drive thật (không chạy trên CI):

```bash
AMI_PACK_LIVE=1 ./gradlew :androidApp:testDebugUnitTest --tests io.github.tavantuan24.asalife.tts.ami.AmiPackTest.liveDrive_tokenizerMatchesManifest_andPartRangeReturnsOctetStream
```

## Động cơ ONNX

Khi người dùng chọn Ami và gói đã xác minh, câu được tách theo dấu câu tiếng Việt. Câu dài hơn 96 ký tự được cắt thêm ở dấu phẩy, chấm phẩy hoặc khoảng trắng. Câu 1 được tổng hợp và phát ngay; câu sau được tổng hợp trong lúc câu trước đang phát (hàng đợi một câu). Mỗi câu đi qua C4 final (mức −16 LUFS cố định), rồi fade 8 ms và 30 ms im lặng để khỏi tách tiếng. Dừng hoặc câu mới thì hủy phần còn lại. Lỗi model, gói hỏng, hoặc máy không tải được ONNX Runtime thì câu còn lại đọc bằng giọng hệ thống.

Chuỗi giống VieNeu 3.8.3 `OnnxV3LiteEngine` (commit SDK `6cdb62e`): chuẩn hóa số + tra từ điển sea-g2p 0.9.1, BPE `tokenizer.json`, prefill, vòng `decode_step` với acoustic cache, mẫu `temperature 0.8 / top_k 25 / top_p 0.95 / repetition_penalty 1.2` cửa sổ 64, giải mã MOSS, rồi C4 final (không Perth). Embedding Ami (192 float32, sha256 `bce180f2…`) nằm trong APK.

ORT fp32, tối ưu đồ thị `ALL`, `inter_op` = 1, không spin. `intra_op` bằng số lõi lớn (cụm nhanh hơn cụm chậm khoảng 20%). Trên SD870 / Snapdragon 7+ Gen 2 đó là 4. Nếu không đọc được tần số, dùng min(4, số lõi / 2). Mặc định thử XNNPACK; tạo session lỗi thì quay lại CPU. NNAPI tắt trừ khi preference gỡ lỗi `ami_voice` / `ort_provider` = `nnapi` (hoặc `cpu` để buộc CPU). Session được nạp khi chọn Ami hoặc khi Cài đặt thấy gói sẵn, và được giữ khi app còn ở foreground. Nút “Đo tốc độ” (chỉ bản gỡ lỗi, khi gói sẵn) hiện thời gian tới tiếng đầu và RTF từng câu, đồng thời ghi log `AmiVoice`. RTF trên điện thoại chưa đo lại sau pipeline; máy hộp trước đây khoảng 0.8–1.25.

## Int8 (chưa đưa vào gói)

Lượng tử hóa động int8 của backbone (~415 MB fp32) và codec (~44 MB fp32) có thể giảm trọng số xuống khoảng một phần tư và giúp nhân ma trận trên XNNPACK, nhưng vòng tự hồi quy vẫn copy KV cache fp32 mỗi bước nên RTF cả câu thường tăng ít hơn tốc độ riêng của matmul. Codec conv dễ méo tiếng hơn backbone. Cần nghe lại các câu mẫu trước khi thay gói. Việc đó là một gói `app_offline_pack_v2` trên Drive (sha256 mới, tách backbone nếu phần còn > 100 MB, manifest nhúng mới). Bản này giữ nguyên gói v1.

## Việc cần thử trên máy

1. Cài đặt → Giọng Ami (offline): thấy khoảng 497 MB, chỉ Wi-Fi đang bật, Ami bị mờ.
2. Tắt Wi-Fi, bấm Tải xuống: có câu nhắc bật Wi-Fi hoặc tắt tùy chọn. Giọng hệ thống vẫn đọc chat.
3. Bật Wi-Fi, tải, thấy tiến độ. Tắt Wi-Fi giữa chừng: tải dừng, không xin file mới. Bật lại Wi-Fi: câu nhắc Wi-Fi mất, nút Tiếp tục vẫn còn và tải không tự chạy. Bấm Tiếp tục thì tải nốt. Tạm dừng, thoát app, mở lại, Tiếp tục cũng tải nốt.
4. Hủy khi đang tải: phần dở bị xóa, giọng hệ thống vẫn dùng được.
5. Khi gói “Đã tải và xác minh”, chọn Ami offline. Một câu ngắn trong chat phát giọng Ami. Logcat `AmiSpeech` có `rtf=`.
6. Rút gói (xóa file trong bộ nhớ app hoặc làm hỏng) rồi đọc lại: câu đó về giọng hệ thống, app không đứng.
7. Xóa gói: dung lượng trả lại, lựa chọn về Hệ thống.
8. Máy gần đầy: Tải xuống báo thiếu chỗ, không ghi nửa gói lên chỗ đã cài.
9. Bản gỡ lỗi: bấm “Đo tốc độ”. Dòng dưới nút có thời gian tới tiếng đầu và RTF từng câu.

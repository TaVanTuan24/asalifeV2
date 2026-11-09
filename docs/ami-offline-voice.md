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
- Chỉ Wi-Fi mặc định bật. Kiểm tra dung lượng trống trước khi tải (gói + khoảng 96 MB).
- Ami chỉ chọn được sau khi mọi file đúng kích thước và đúng phiên bản.

Chạy kiểm tra Drive thật (không chạy trên CI):

```bash
AMI_PACK_LIVE=1 ./gradlew :androidApp:testDebugUnitTest --tests io.github.tavantuan24.asalife.tts.ami.AmiPackTest.liveDrive_tokenizerMatchesManifest_andPartRangeReturnsOctetStream
```

## Việc cần thử trên máy

1. Cài đặt → Giọng Ami (offline): thấy khoảng 497 MB, chỉ Wi-Fi đang bật, Ami bị mờ.
2. Tắt Wi-Fi, bấm Tải xuống: có câu nhắc bật Wi-Fi hoặc tắt tùy chọn. Giọng hệ thống vẫn đọc chat.
3. Bật Wi-Fi, tải, thấy tiến độ. Tạm dừng, thoát app, mở lại, Tiếp tục, tải nốt.
4. Hủy khi đang tải: phần dở bị xóa, giọng hệ thống vẫn dùng được.
5. Khi gói “Đã tải và xác minh”, chọn Ami offline. (Động cơ ONNX đọc câu đó ở PR engine; trước PR đó lựa chọn được lưu và giọng hệ thống vẫn đọc.)
6. Xóa gói: dung lượng trả lại, lựa chọn về Hệ thống.
7. Máy gần đầy: Tải xuống báo thiếu chỗ, không ghi nửa gói lên chỗ đã cài.

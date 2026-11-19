# Thử thách tắt chuông — thiết kế

Ngày: 19/11/2026 · Trạng thái: đã duyệt

## Ý định

Người dùng hay tắt báo thức lúc còn ngái ngủ rồi ngủ tiếp. Thử thách nhỏ buộc họ tỉnh thêm vài giây trước khi tắt. Thử thách bật cho từng báo thức, nên báo thức nhắc nhanh (ví dụ uống thuốc) vẫn tắt bằng một chạm.

## Mục tiêu

- Màn sửa báo thức có thêm công tắc **"Thử thách tắt chuông"**, mặc định tắt.
- Khi báo thức đó reo:
  - Nút "Tắt" được thay bằng **"Chạm vào Asa 3 lần để tắt"**, kèm số lần còn lại.
  - Chạm đủ 3 lần thì tắt, đi qua đúng đường tắt hiện có (vẫn được thưởng xu như cũ).
- Thông báo lúc reo của báo thức có thử thách **không có nút "Tắt báo thức"**. Chạm vào thông báo thì mở màn reo. "Báo lại 5 phút" vẫn giữ.
- Báo lại vẫn một chạm, như cũ.

## Không làm

- Không có các loại thử thách khác (giải toán, lắc máy, quét mã).
- Không chỉnh được số lần chạm (cố định 3).
- Không có công tắc chung trong Cài đặt.

## Phản mục tiêu

- Không tắt được chuông:
  - Chuông vẫn tự dừng sau 10 phút như hiện nay.
  - Máy khoá trước lần mở đầu (direct boot) vẫn phải hiện thử thách và tắt được.
- TalkBack không làm được thử thách: vùng chạm là một nút có nhãn đọc được ("Chạm vào Asa, còn 2 lần"), chạm đúp là tính một lần.
- Báo thức cũ tự nhiên có thử thách: cột mới mặc định 0.

## Đã quyết

- **Room 19:** `alarms.dismissChallenge INTEGER NOT NULL DEFAULT 0`. `Alarm`, `AlarmDraft` và `RingStart` có thêm cờ này (đường reo đọc từ repository, nên `AlarmRule` không cần). Bản lưu cho direct boot (`DirectBootSchedule`) cũng mang cờ, khi đọc bản cũ thì mặc định false.
- **Màn reo** (`AlarmRingingScreen`):
  - `RingingUiState` có thêm `challengeTaps: Int` (0 nghĩa là không có thử thách).
  - Khi > 0, chỗ nút Tắt là một nút lớn có ảnh Asa và chữ "Chạm vào Asa · còn N lần". Mỗi lần chạm giảm 1, về 0 thì gọi `onDismiss`.
  - Số đếm nằm trong state của màn hình (`rememberSaveable`), nên xoay màn hình vẫn giữ.
- **Thông báo:** `AlarmNotifier` bỏ action "Tắt báo thức" khi báo thức có cờ.
- **Báo thức thử** (#51) không bật thử thách.

## Để người làm quyết

- Bố cục chính xác của nút Asa, và chỗ đặt công tắc trong màn sửa.
- Testtag và chuỗi tiếng Việt.

## Giới hạn đã chấp nhận

- Thử thách 3 chạm là rào chắn nhẹ, không chống được người cố tình tắt. Mục đích là đánh thức, không phải ép buộc.

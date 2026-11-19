# Nhắc lịch — thiết kế

Ngày: 19/11/2026 · Trạng thái: đã duyệt

## Ý định

Người dùng nhập lịch xong nhưng lịch không tự nhắc gì. Một cài đặt chung "Nhắc trước khi tới giờ lịch" giúp lịch có ích hằng ngày mà không phải sửa từng khối.

## Mục tiêu

- Cài đặt có thêm nhóm **"Lịch"** với lựa chọn **"Nhắc trước: Tắt · 5 phút · 10 phút · 15 phút"**. Mặc định Tắt.
- Khi bật, trước mỗi khối lịch đúng N phút có một thông báo: tiêu đề là tên khối, nội dung "Bắt đầu lúc 08:00". Chạm vào thì mở app.
- Nhắc vẫn đến đúng giờ khi máy đang ngủ (Doze), sau khi khởi động lại máy, và sau khi đổi giờ hoặc múi giờ.

## Không làm

- Không chọn giờ nhắc riêng cho từng khối, và không đổi màn sửa lịch.
- Không làm nút "Báo lại" hay "Đã xong" trên thông báo.
- Không nhắc lúc khối kết thúc.

## Phản mục tiêu

- **Lộ tên khối trên màn khoá:** bản công khai của thông báo chỉ ghi "Sắp tới giờ lịch".
- **Nhắc trùng hoặc nhắc dồn:** mỗi lần chỉ hẹn một nhắc cho khối kế tiếp. Nhắc trễ quá 5 phút (máy tắt lâu) thì bỏ qua, không bắn bù.
- **Không có quyền thông báo:** không lỗi, chỉ không có nhắc. Khi chọn khác "Tắt" thì xin quyền giống phần lời nhắn.

## Đã quyết

- **Room 20:** `app_settings.scheduleReminderMinutes INTEGER NOT NULL DEFAULT 0` (0 nghĩa là tắt).
- **Tính lần nhắc kế tiếp:** hàm thuần `nextScheduleReminder(rules, now, zone, leadMinutes)`.
  - Duyệt hôm nay và 7 ngày tới qua `segmentsOn`, bỏ đoạn đuôi qua đêm.
  - Lấy khối có giờ bắt đầu trừ N phút ≥ bây giờ, sớm nhất.
  - Hai khối cùng giờ thì gộp tên vào một thông báo.
- **Hẹn:** `ScheduleReminderScheduler` dùng AlarmManager `setExactAndAllowWhileIdle`, hoặc `setAndAllowWhileIdle` nếu không có quyền báo thức chính xác. Receiver đăng thông báo rồi hẹn lần kế tiếp.
- **Hẹn lại khi:**
  - đổi cài đặt;
  - lịch thay đổi (app quan sát `ScheduleRepository.observe` trong tiến trình);
  - `publishReschedule` chạy (khởi động máy, đổi giờ, mở app);
  - sau mỗi lần nhắc.
- **Kênh thông báo** "Nhắc lịch", mức mặc định.

## Để người làm quyết

- Bố cục nhóm trong Cài đặt (dùng chip như "Bao lâu một lần"), testtag và chuỗi.

## Giới hạn đã chấp nhận

- Lịch sửa trên một máy khác không có đồng bộ (app chỉ lưu trên máy), nên không cần xử lý.

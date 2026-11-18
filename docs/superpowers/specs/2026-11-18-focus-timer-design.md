# Hẹn giờ tập trung 25 phút — thiết kế

Ngày: 18/11/2026 · Trạng thái: đã duyệt

## Ý định

PRD F2 có nhiệm vụ "hoàn thành 25 phút tập trung", nhưng code chưa có. Mục tiêu là thêm một lý do mỗi ngày để mở app và nhận xu, đồng thời thưởng việc tập trung thật chứ không chỉ việc mở rồi thoát.

## Mục tiêu

- Có nhiệm vụ thứ 4 trong Việc nhỏ: **"Tập trung 25 phút" (+40 xu, 1 lần/ngày)**.
- Có thẻ hẹn giờ trong Việc nhỏ với các nút Bắt đầu, Tạm dừng, Tiếp tục và Huỷ, cùng thời gian còn lại dạng mm:ss.
- Thời gian tính theo đồng hồ thật. Tắt màn hình, sang app khác hay app bị đóng vẫn tính. Lúc tạm dừng thì không tính.
- Đủ 25 phút thì có một thông báo "Xong 25 phút tập trung rồi!". Lần mở app kế tiếp tự nhận thưởng.

## Không làm

- Không có foreground service hay thông báo đếm ngược cố định (hướng B).
- Không làm hoạt ảnh Asa mới hay màn hình tập trung riêng.
- Không cho chọn độ dài phiên (cố định 25 phút). Không có giờ nghỉ 5 phút hay chuỗi pomodoro.
- Phiên thứ hai trong ngày vẫn chạy được, nhưng không có thêm xu.

## Phản mục tiêu

- Nhận xu trùng: bấm liên tục, khởi động lại hoặc qua ngày đều không được tạo giao dịch thứ hai. Dùng `rewardKey` hiện có.
- Mất phiên đang chạy khi app bị đóng hoặc máy khởi động lại.
- Đang chạy thì được thưởng sớm, hoặc chưa đủ 25 phút đã thưởng.
- Không có quyền thông báo mà hẹn giờ ngừng chạy. Thông báo chỉ là phần thêm.

## Các hướng đã cân nhắc

- **A (chọn): lưu mốc thời gian + một thông báo hẹn trước.** Đơn giản, chạy cả khi app tắt, và không cần quyền mới.
- **B: foreground service + thông báo đếm ngược.** Người dùng luôn thấy giờ còn lại, nhưng phải xin thêm quyền, tốn pin và làm nhiều hơn. Owner chọn A.
- **C: chỉ tính khi app mở.** Loại vì ép người dùng để màn hình sáng.

## Đã quyết

- **Room 18** gồm hai phần:
  - Thêm định nghĩa nhiệm vụ `focus` (kind `FOCUS`, 40 xu, `dailyLimit` 1).
  - Thêm trạng thái phiên vào `app_settings`: `focusStartedAt`, `focusElapsedMs` (đã tính trước lần tạm dừng gần nhất), `focusRunning`.
- **Thời gian đã chạy** = `focusElapsedMs + (now − focusStartedAt nếu đang chạy)`. Nếu đồng hồ lùi thì giá trị bị kẹp ≥ 0.
- **Nhận thưởng:** khi app mở, hoặc mỗi giây lúc thẻ đang hiện, nếu thời gian ≥ 25 phút thì nhận nhiệm vụ `focus` qua đường nhận thưởng hiện có, theo ngày địa phương lúc nhận, rồi xoá phiên.
- **Thông báo:** hẹn một lần (WorkManager, giống nudge) sau thời gian còn lại. Tạm dừng hoặc huỷ thì gỡ lịch, tiếp tục thì hẹn lại. Kênh thông báo riêng: "Tập trung".
- **Ngân sách:** `DAILY_REWARD_BUDGET` 100 → 140. "7 ngày qua" tự thành "x trên 4".

## Để người làm quyết

- Bố cục thẻ và testtag, và nhiệm vụ `focus` nằm trong danh sách hay là thẻ riêng ngay dưới.
- Chuỗi tiếng Việt và golden cần cập nhật.
- Test: tính thời gian (tạm dừng, đồng hồ lùi), nhận thưởng đúng một lần, migration 17→18, và trạng thái phiên còn nguyên sau khi tạo lại ViewModel.

## Giới hạn đã chấp nhận

- Đổi giờ hệ thống tới tương lai có thể làm phiên xong sớm. Phần thưởng chỉ 40 xu/ngày nên chấp nhận được.

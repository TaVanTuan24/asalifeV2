# Lịch trình dạng lưới tuần + AI điền cả tuần — thiết kế

Ngày: 17/11/2026 · Trạng thái: đã duyệt

## Ý định

Hiện tại người dùng phải nhập từng khung giờ một, nên dựng lịch tốn nhiều thời gian, nhất là khi lịch lặp lại nhiều. Mục tiêu là **điền xong cả tuần trong vài thao tác, rồi chỉnh vài chỗ ngay trên lưới**. Người dùng kể lịch cả tuần bằng một đoạn văn, AI tạo toàn bộ các khối, người dùng xem trên lưới rồi xác nhận.

## Mục tiêu

- Trang Lịch trình hiện **lưới tuần**: 5 cột Thứ 2 → Thứ 6, trục dọc 07:00 → 22:00.
- Chạm vào khối thì mở trình sửa (`ScheduleEditorScreen` hiện có). Chạm vào ô trống thì mở trình thêm với ngày và giờ điền sẵn.
- Nút **"AI điền lịch"** mở luồng nhập câu hiện có. Ô nhập có nhiều dòng và giới hạn 1000 ký tự, đủ để kể cả tuần.
- Bản nháp AI hiện **trên lưới** (khối nháp viền nét đứt, khối đang có làm mờ). Chạm khối nháp để sửa, rồi Lưu hoặc Thay thế khối trùng.

## Không làm

- Không làm AI tự đề xuất lịch từ hồ sơ. Không làm AI sửa lịch có sẵn bằng lời (phương án 2 và 3 đã loại).
- Không làm kéo-thả hay kéo giãn khối trên lưới.
- Không đổi mô hình dữ liệu (`ScheduleInterval`, Room, migration) hay luồng báo thức.
- Không hiện Thứ 7, Chủ nhật trên lưới.

## Phản mục tiêu

- Mất dữ liệu: các khối Thứ 7/Chủ nhật, khối có ngày cụ thể, hoặc khối ngoài 07:00–22:00 (kể cả khối 06:00–07:00 đã lưu) **không được xoá hay sửa ngầm**.
- Mất màn đồng ý gửi câu lên máy chủ, hoặc AI lưu lịch khi người dùng chưa xác nhận.
- Lưới không đọc được bằng TalkBack.

## Các hướng đã cân nhắc

1. **Lưới tuần + nút AI, xem trước bản nháp trên lưới (chọn).** Dùng lại luồng đồng ý, `SchedulePhraseSheet`, `HttpScheduleInterpreter`, xử lý trùng và màn thay thế. Việc mới chủ yếu là composable lưới.
2. **Lưới + ô chat AI cố định ở đáy.** Liền mạch hơn, nhưng phải làm lại màn đồng ý, màn trùng và màn sửa nháp, trong khi vẫn giải cùng một vấn đề. Owner chọn hướng 1.
3. **Giữ danh sách, chỉ nâng cấp AI.** Loại vì owner muốn có lưới.

## Đã quyết

### Khung giờ
- `TEMPLATE_START_MINUTE` đổi `6 * 60` → `7 * 60` (`domain/schedule/ScheduleModels.kt`). `TEMPLATE_END_MINUTE` giữ 22:00.
- `templateBlockReason` tự áp khung mới, nên khối mới ngoài 07:00–22:00 bị chặn với lý do `window` như hiện nay.
- Chuỗi `wp4_window` đổi thành "Hiện lịch hỗ trợ từ 07:00 đến 22:00."
- Khối nào không vào được lưới (Thứ 7/CN, có ngày cụ thể, ngoài khung) vẫn hiện ở `LegacyScheduleSection` bên dưới lưới và vẫn sửa được. Khối có nhiều ngày gồm cả T2–T6 lẫn T7/CN: phần T2–T6 hiện trên lưới, còn khối đó **cũng** liệt kê trong mục dưới với nhãn ngày đầy đủ, để người dùng thấy phần cuối tuần.

### Màn lưới (`ScheduleScreen` → `ScheduleBody`)
- Bỏ chip Ngày/Tuần và danh sách ngày/tuần (`ScheduleDayList`, `ScheduleWeekList`). Lưới là chế độ xem duy nhất. `ScheduleView` và tuỳ chọn đã nhớ trong `PlannerPreferences` bỏ khỏi UI. Giá trị đã lưu có thể để nguyên, không cần migration.
- Bố cục: hàng tiêu đề cố định (T2…T6, cột hôm nay tô nhấn), cột giờ bên trái khoảng 40dp, 5 cột ngày chia đều phần còn lại. Mỗi giờ cao 56dp, tức 15 giờ ≈ 840dp, cuộn dọc. Lần mở đầu cuộn tới giờ hiện tại nếu đang trong khung.
- Khối: nền theo `ScheduleCategoryColors`. Hiện tiêu đề, và thêm dòng giờ khi khối đủ cao (≥ 45 phút). Văn bản quá dài thì cắt "…".
- Khối chồng giờ trong cùng một ngày thì chia đôi hoặc ba bề rộng cột, xếp cạnh nhau.
- Chạm ô trống: mở trình thêm với `weekdaysMask` = đúng ngày đó, `start` = giờ tròn tại chỗ chạm, `end` = start + 60 phút (kẹp ở 22:00).
- Nút dưới cùng (`TimeScreenScaffold.actions`): **"AI điền lịch"** là nút chính, **"Thêm thủ công"** là nút phụ. Hai nút thay cho bảng chọn cách thêm (`ScheduleAddMethodSheet`). Khi máy chủ không khả dụng (`interpretationAvailable == false`) thì nút AI bị vô hiệu kèm dòng `wp4_phrase_unavailable`.
- Trạng thái tải, lỗi tải, cảnh báo, lỗi lưu: giữ như hiện nay, đặt trên lưới.

### AI điền lịch
- Giới hạn câu 500 → **1000** ký tự ở cả ba nơi: `ScheduleViewModel` (`take(500)`), `HttpScheduleInterpreter.interpret`, và `server/.../ScheduleInterpret.kt` (`text.length > 500`). Kiểm tra lại `MAX_INTERPRET_BODY` và giới hạn token phía LLM có đủ cho bản nháp 32 khối không.
- `SchedulePhraseSheet`: ô nhập nhiều dòng (khoảng 4–8 dòng). Ví dụ gợi ý đổi thành một câu cả tuần, ví dụ: "T2–T6 học 8:00–11:30, ăn trưa 11:30–12:30; chiều T3, T5 làm thêm 14:00–18:00; tối T2, T4, T6 tập gym 19:00–20:00."
- `SCHEDULE_PROMPT` thêm chỉ dẫn: gộp các khối cùng tiêu đề và cùng giờ trên nhiều ngày thành **một** sự kiện có nhiều `weekdays`. Cách này giữ bản nháp dưới `SCHEDULE_DRAFT_MAX = 32`.
- Màn đồng ý (`SchedulePhraseConsent`) giữ nguyên.

### Xem trước trên lưới (`SchedulePreviewScreen`)
- Phần thân thay bằng chính composable lưới. Khối đang có vẽ mờ, khối nháp có viền nét đứt và nền màu loại. Khối nháp trùng với khối đang có thì viền màu cảnh báo.
- Chạm khối nháp: mở sửa khối nháp đó (dùng lại luồng `onEditPreview` hiện có).
- Khối nháp `ambiguous` có dấu "?", và vẫn phải xác nhận (`onConfirmAmbiguity`) trước khi lưu như hiện nay.
- Khối nháp không vào được lưới (ngoài khung, T7/CN, có ngày cụ thể) liệt kê dưới lưới kèm lý do từ `templateBlockReason`, như hiện nay.
- Nút: "Lưu (giữ khối cũ)" và "Thay thế khối trùng", giữ nguyên logic và màn `ScheduleReplaceConfirmation`.

### Trợ năng
- Mỗi khối có `contentDescription` dạng "Thứ Hai, 08:00 đến 11:30, Học". Khối nháp thêm "bản nháp".
- Ô trống không cần là mục TalkBack riêng, vì nút "Thêm thủ công" luôn có.
- Vùng chạm của khối tối thiểu 48dp chiều cao. Khối ngắn hơn 48dp vẫn vẽ theo tỷ lệ, nhưng vùng chạm được nới ra.

## Để lại cho người thực hiện

- Tách composable lưới thế nào (ví dụ `ScheduleWeekGrid(segments, draft, onBlock, onEmpty)`), và cách tính bố cục chồng khối.
- Testtag mới. Cập nhật `Wp4ScheduleUiTest`, `ScheduleNavigationTest`, các golden (`ScheduleGoldenTest`, `Wp4ScheduleGoldenTest`) và `Wp4Fixtures` theo lưới.
- Test đơn vị cho: hàm chia cột khi chồng giờ, ánh xạ toạ độ chạm sang giờ, giới hạn 1000 ký tự phía máy chủ (`ScheduleInterpretTest`), và khối 06:00–07:00 đã lưu rơi vào mục dưới lưới chứ không mất.
- Chuỗi mới cho `values/strings.xml` (và bản ngôn ngữ khác nếu có).

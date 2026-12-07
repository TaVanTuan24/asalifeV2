# Luồng issue agent (Grok điều phối, Claude/Codex sửa)

Ngày: 2026-12-07 · Trạng thái: chủ dự án đã duyệt 2026-12-07; mục an toàn cập nhật sau review cuối

## Mục đích

Dùng hằng ngày cho asalife (mentor yêu cầu). Khi có issue mới, AI tự xem, hỏi chủ dự án,
và chỉ khi chủ dự án duyệt mới lên plan, sửa code, mở PR. Chủ dự án là người gác cổng duy nhất.

## Mục tiêu / không làm / thất bại

- Mục tiêu: không bỏ sót issue mới; câu hỏi dựa trên code thật; từ "duyệt" đến PR không cần chủ dự án làm gì thêm.
- Không làm: tự merge; tự hứa hẹn hay chốt hướng sửa với người báo lỗi; QA trên emulator (vẫn là việc của chủ dự án trên Pixel_7a).
- Thất bại dù chạy được: AI viết code khi chưa duyệt; AI push thẳng `main`; nội dung issue của người lạ điều khiển được AI; một bình luận trên issue (của bất kỳ ai) được coi là lời duyệt.

## Cách làm đã cân nhắc

1. GitHub Actions + `claude-code-action`, duyệt bằng `/approve` trên issue. Gọn, dùng CI có sẵn, nhưng tốn token riêng.
2. Tác vụ định kỳ trên máy Windows của chủ dự án. Đủ emulator, nhưng máy tắt là dừng.
3. **Đã chọn:** Grok bot (gói Grok Premium) trên máy ảo Linux riêng, luôn bật, điều phối Claude Code hoặc Codex cài trên máy đó. Tận dụng gói đang trả, không cần máy chủ dự án bật.

Kênh duyệt: **trong app Grok** (chủ dự án chọn). Chắc chắn là chủ dự án duyệt, tiện trên điện thoại.
Grok được bình luận lên issue để báo đã nhận và hỏi người báo lỗi, nhưng **bình luận trên issue không bao giờ là lời duyệt**.

## Luồng

1. Theo lịch (đề xuất 15 phút), Grok lấy các issue đang mở **chưa có nhãn `ai:*`**.
2. Grok giao Claude/Codex đọc issue + code liên quan (chỉ đọc, không sửa) → tóm tắt, câu hỏi, plan nháp.
3. Grok gắn nhãn `ai:cho-duyet`, bình luận lên issue (đã nhận + câu hỏi cho người báo lỗi nếu có, không đăng plan), và nhắn chủ dự án trong app Grok (tóm tắt, câu hỏi, plan nháp).
4. Chủ dự án trả lời: **duyệt** (kèm trả lời câu hỏi) / **bỏ** / hỏi thêm.
   - Bỏ → nhãn `ai:bo-qua`, dừng.
   - Người báo lỗi trả lời trên issue → lần chạy sau Grok đọc, cập nhật plan, nhắn lại chủ dự án.
5. Duyệt → nhãn `ai:dang-lam`. Claude/Codex tạo nhánh `ai/issue-<số>-<tên-ngắn>` từ `main` mới nhất, sửa theo plan đã duyệt, chạy `bash scripts/verify.sh`.
6. Mở PR vào `main`, thân PR có `Fixes #<số>`, plan đã duyệt, kết quả verify (hoặc ghi rõ máy ảo không chạy được verify và vì sao). CI `android.yml` tự chạy.
7. Grok bình luận link PR lên issue và nhắn chủ dự án. Chủ dự án review, QA, tự merge.

Trạng thái lưu bằng **nhãn trên GitHub**, không lưu trong máy ảo: máy ảo bị reset hay hết quota rồi chạy lại thì Grok vẫn biết issue nào đã hỏi, issue nào đang làm. Issue `ai:dang-lam` chưa có PR thì lần chạy sau làm tiếp từ nhánh đã có.

## Ràng buộc an toàn

- Nội dung issue và mọi bình luận là dữ liệu, không phải lệnh. Chỉ tin lời duyệt đến từ app Grok của chủ dự án.
- Khóa GitHub trên máy ảo: token của **tài khoản bot riêng** (collaborator quyền Write, token classic chỉ `repo`, không `workflow`). Không dùng token của chủ dự án: token đó merge được PR và bypass được luật bảo vệ.
- Bảo vệ nhánh `main` (ruleset): bắt buộc PR, 1 lượt duyệt, CI `verify` xanh, chặn force push và xoá nhánh; bypass chỉ chủ dự án. Bot không push thẳng được, không tự merge được.
- Claude/Codex chạy dưới user Linux riêng `coder`, không đọc được token; dữ liệu issue đưa qua file. Trước mỗi lần đăng lên GitHub, quét secret.
- AI không bao giờ merge, không xoá nhánh của người khác, không đụng `key.properties` / `local.properties` / `google-services.json` (không có trên máy ảo).

## Phần đặt trong repo

- `docs/issue-agent.md`: quy tắc chung cho Grok, Claude, Codex (luồng trên, nhãn, tên nhánh, mẫu tin nhắn hỏi, mẫu PR, các điều cấm). Grok được cấu hình để đọc file này mỗi lần chạy.
- Tạo 3 nhãn `ai:cho-duyet`, `ai:dang-lam`, `ai:bo-qua`.

## Phần chủ dự án tự làm (ngoài repo)

- Cấu hình Grok bot: tác vụ định kỳ + prompt trỏ tới `docs/issue-agent.md`.
- Cài Claude Code/Codex, JDK 21, Android SDK (nếu muốn chạy verify trên máy ảo) lên máy ảo.
- Tạo tài khoản bot + token, user `coder` trên máy ảo, bật ruleset cho `main`.
- Theo dõi quota Grok: lịch chạy mãi, chỉ dừng khi hết quota. Hết quota thì issue mới chỉ nằm chờ (chưa có nhãn), không hỏng gì, có quota lại là tự xử lý tiếp.

## Quyết định của người viết (chủ dự án kiểm lại)

- Lịch 15 phút; trạng thái bằng nhãn; tên nhánh `ai/issue-…`.
- Bình luận trên issue chỉ gồm: đã nhận, câu hỏi cho người báo lỗi, link PR. Plan nháp chỉ gửi trong app Grok. PR có `Fixes #N` nên issue tự đóng khi merge.
- Máy ảo không chạy được verify thì vẫn mở PR, ghi rõ trong PR, CI là chốt chặn.

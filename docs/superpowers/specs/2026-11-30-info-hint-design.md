# Nút (!) ẩn chữ giải thích — thiết kế ngắn

Ngày: 2026-11-30 · Đã duyệt bởi chủ dự án.

## Mục đích
UI đang nhiều chữ. Chuyển các dòng chữ giải thích phụ thành một nút (!) nhỏ; chạm mới hiện chữ, cho màn hình gọn hơn.

## Phạm vi
- **Có:** Cài đặt (gồm phần giọng Ami), Việc nhỏ (gợi ý dưới mỗi việc).
- **Không:** form hồ sơ / Chào mừng, các màn xin quyền và quyền riêng tư (Google Play yêu cầu lời giải thích hiện rõ trước khi đồng ý).
- **Anti-goal:** giấu thông báo trạng thái hoặc lỗi; mất nội dung với TalkBack.

## Cách làm
- **A (đã chọn):** bong bóng có sẵn của Material3 (`TooltipBox` + `RichTooltip`, `isPersistent = true`). Thư viện tự đặt vị trí và tự tắt khi chạm ra ngoài; code tự viết ít.
- **B (bỏ):** tự vẽ bằng `Popup`. Nhiều code hơn, phải tự xử lý tràn mép màn hình và trình đọc màn hình.

## Thiết kế
1. Thêm `AsaInfoHint(text: String, modifier)` trong `app/components/`:
   - Nút (!) vùng chạm 48dp; chạm thì hiện bong bóng, chạm ra ngoài thì tắt.
   - `contentDescription` = chính đoạn chữ, để TalkBack đọc luôn mà không cần chạm.
2. Cài đặt (`SettingsScreen.kt`):
   - `ToggleRow` và `Group` có thêm tham số `info: String? = null` (đặt cuối, sau `onChange`); nút (!) nằm ngay sau tên công tắc hoặc tên nhóm.
   - **Đưa vào nút (!):** `wp6_profile_local`, `wp6_live2d_body`, `schedule_reminder_help`, `wp6_nudges_intro/example/timing` (ghép thành 1 bong bóng), `wp6_chat_mode_body`.
   - **Vẫn hiện:** `wp6_share_profile_body` (nói rõ dữ liệu nào được gửi — đổi sau review), `wp6_live2d_unavailable`, `wp6_chat_prefs_loading`, `wp6_delete_scope_unknown`, `wp6_consent_scope`, `wp6_chat_offline_only`, `wp6_floating_label`, bản quyền Live2D và font.
3. Giọng Ami (`AmiVoiceSettingsSection.kt`):
   - **Đưa vào nút (!):** `ami_section_body`; `ami_quality_natural_body` / `ami_quality_fast_body`.
   - **Vẫn hiện:** dung lượng gói, dung lượng trống, bản quyền, lỗi.
4. Việc nhỏ (`QuestRow.kt`): gợi ý thành (!) cạnh tên việc; dòng lỗi của từng việc vẫn hiện.
5. Test:
   - Chụp lại ảnh mẫu Cài đặt, Ami, Việc nhỏ; sửa `AmiSettingsGoldenTest` và test nào tìm đúng đoạn chữ đã ẩn.
   - Thêm 1 test: chạm (!) thì bong bóng hiện chữ.

## Để người làm tự quyết
- Hình nút (!): dùng glyph sẵn có của dự án (`HomeGlyphs`) nếu có; không thì dùng icon Material Info.
- Màu và kích cỡ bong bóng lấy theo theme Cozy Clay.
- Nếu `TooltipBox` ở bản alpha 1.12.0-alpha03 lỗi, mới chuyển sang cách B.

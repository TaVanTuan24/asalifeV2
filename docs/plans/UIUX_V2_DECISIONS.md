# AsaLife v2 — Quyết định duyệt plan UI/UX

- **Ngày duyệt:** 2026-11-09 (UTC+7)
- **Người duyệt:** chủ dự án (TaVanTuan24)
- **Plan:** [`UIUX_V2_PLAN.md`](UIUX_V2_PLAN.md)

## Quyết định

Chủ dự án **duyệt plan** và **chọn toàn bộ phương án khuyến nghị** ở mục 9.2 (câu 1–20) và phiếu duyệt mục 9.3 của `UIUX_V2_PLAN.md`. Không có phương án nào bị thay đổi so với khuyến nghị.

| Quyết định | Phương án đã chốt |
|---|---|
| Hướng thẩm mỹ | Dịu, hiện đại, anime vừa phải |
| IA | Hôm nay · Việc nhỏ · Lịch · Góc Asa |
| Onboarding | Màn chào, tên tùy chọn |
| House | Gộp vào Góc Asa, bỏ placeholder |
| Overlay | Giữ tùy chọn, mặc định tắt |
| Tone Asa | Mình–bạn, ngắn và ấm |
| Kinh tế xu | Giữ hiện tại |
| Trang phục và Live2D | Hiển thị đúng đồ bằng sprite khi cần |
| Chat | Ngoại tuyến hoàn chỉnh, trực tuyến có gate |
| Lịch | Ngày mặc định, Tuần tùy chọn |
| Khung giờ | Giữ 06:00–22:00 trong P0 |
| Font | Be Vietnam Pro (400/500/600, font hệ thống dự phòng) |
| Lời nhắn | Tự nguyện, không xin ngay lần đầu |
| Nghiệm thu | Verify, Roborazzi, thiết bị và thử người dùng |

## Cách thực hiện

- Làm tuần tự WP1 → WP8 theo mục 7 của plan.
- Mỗi WP có plan chi tiết riêng `docs/plans/UIUX_WPn_PLAN.md`, branch `uiux/wpN`, PR vào `main`.
- Mỗi WP phải giữ `bash scripts/verify.sh` xanh (không hạ ngưỡng test) và có ảnh Roborazzi cho màn thay đổi, sau đó qua gate review GO/NO-GO trước khi merge.

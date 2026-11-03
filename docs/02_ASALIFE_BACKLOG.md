# AsaLife — MVP Implementation Backlog v0.1

**Phân loại:** P0 = bắt buộc; P1 = có nếu còn thời gian; P2 = sau MVP.  
**Ước lượng:** 7–8 tuần cho nhóm 3–4 người có kinh nghiệm cơ bản, còn phụ thuộc thiết kế asset, thiết bị Android thực và mức độ quen Kotlin Multiplatform. Đây là ước lượng kế hoạch, không phải cam kết tiến độ.

## Sprint 0 — Nền tảng dự án (3–5 ngày)

| ID | Priority | Task | Chấp nhận |
|---|---|---|---|
| S0-01 | P0 | Tạo project AsaLife từ Kotlin Multiplatform Wizard với Android+iOS targets, Compose shared UI | Gradle sync và Android run thành công |
| S0-02 | P0 | Thiết lập app entry `androidApp` + `shared` KMP, package app | Không Android `Context` trong commonMain |
| S0-03 | P0 | Material theme + navigation + 4 màn rỗng Home/Quests/Shop/Chat | Điều hướng hoạt động, quay lại đúng |
| S0-04 | P0 | Chọn Android minSdk và compatibility matrix + version catalog | Android build không warning incompatibility chặn build |
| S0-05 | P0 | Room KMP / seed dữ liệu người dùng | Đóng app mở lại dữ liệu còn |
| S0-06 | P0 | CI chạy lint/test/build Android; README | Build Android debug từ lệnh Gradle |
| S0-07 | P0 | Asset gốc tạm thời/placeholder 1 Asa + 5 biểu cảm | Art có license/sở hữu rõ ràng |

**Gate 0:** Repo KMP build được trên Android, iOS target đã đăng ký, chưa cần build iOS.

## Sprint 1 — Vertical Slice có ích ngay (5–7 ngày)

| ID | Priority | Task | Chấp nhận |
|---|---|---|---|
| S1-01 | P0 | Mô hình quests + `QuestRepository` + seed 3 nhiệm vụ | Hiển thị trạng thái đúng |
| S1-02 | P0 | WalletTransaction DAO + use cases | Số dư tính từ lịch sử giao dịch |
| S1-03 | P0 | `CompleteQuestUseCase` với idempotency và daily cap | 10 lần click không nhân 10 tiền |
| S1-04 | P0 | ShopItem + inventory + purchase atomic | Không âm số dư, không duplicate cấp item |
| S1-05 | P0 | Trang bị outfit và phản hồi sprite Asa | Home đổi outfit ngay, restart vẫn giữ |
| S1-06 | P0 | Unit tests domain / repository | Test reward, budget, boundary, restart |

**Gate 1:** Cài app → hoàn thành quest → nhận xu → mua món đồ → trang bị → dữ liệu vẫn giữ sau restart.

## Sprint 2 — Asa character & Room (5–7 ngày)

| ID | Priority | Task | Chấp nhận |
|---|---|---|---|
| S2-01 | P0 | Asset pipeline / animation state machine | 5 trạng thái cơ bản hoạt động |
| S2-02 | P0 | Chạm Asa / bubble text / idle motion | Touch phản hồi không lag |
| S2-03 | P0 | Shop 10 items + inventory UI | Mỗi item đúng ảnh, giá, trạng thái |
| S2-04 | P1 | Ăn đồ dùng một lần → animation + lời thoại | Quantity giảm đúng |

**Gate 2:** Demo nhân vật đủ hấp dẫn mà không cần AI.

## Sprint 3 — Báo thức thật (6–8 ngày)

| ID | Priority | Task | Chấp nhận |
|---|---|---|---|
| S3-01 | P0 | AlarmRule + UI đặt báo thức, lịch lặp | Lưu/đổi/xóa báo thức |
| S3-02 | P0 | AlarmManager Android + quyền chính xác phù hợp | Chuông kêu offline/locked theo thiết bị test |
| S3-03 | P0 | Alarm Activity/Notification + snooze/dismiss | Không mắc kẹt hoặc không tắt được |
| S3-04 | P0 | Bundled audio + voice phrase (không mạng) | Báo thức vẫn có âm dù TTS lỗi |
| S3-05 | P0 | BootReceiver/re-schedule, time zone/clock change | Kiểm thử phục hồi và trạng thái quyền |
| S3-06 | P0 | Alarm quest payout | Thưởng 1 lần/ngày, snooze không tạo xu vô hạn |

**Gate 3:** Android phone locked → alarm → dismiss → nhận thưởng theo quy tắc.

## Sprint 4 — Floating Asa (5–7 ngày)

| ID | Priority | Task | Chấp nhận |
|---|---|---|---|
| S4-01 | P0 | Permission onboarding overlay | Không có quyền vẫn dùng app bình thường |
| S4-02 | P0 | Chibi overlay service + WindowManager | Hiện ngoài app, kéo được |
| S4-03 | P0 | Tap quick action/open app và nút close | Có thể tắt ngay, không che màn hình |
| S4-04 | P0 | Lifecycle/foreground service/notification policy | Không crash khi background hoặc permission revoked |
| S4-05 | P1 | Size/position preference | Vị trí lưu lại hợp lý |

**Gate 4:** Floating Asa bật/tắt tin cậy trên máy thật; không yêu cầu truy cập Accessibility.

## Sprint 5 — Chat, Voice (5–7 ngày)

| ID | Priority | Task | Chấp nhận |
|---|---|---|---|
| S5-01 | P0 | Chat screen UI + local history | Có loading/error/retry |
| S5-02 | P0 | Scripted offline reply + companion context | Ngữ cảnh quest/coins/outfit chính xác |
| S5-03 | P0 | Android TTS adapter + play/stop | Phát tiếng thành công hoặc báo không có voice |
| S5-04 | P0 | Ktor ChatGateway + AI adapter | Không commit token; có giới hạn context |
| S5-05 | P0 | AI persona rules + moderation/fallback | Không tự nhận đã làm việc hay xác minh hành động |

**Gate 5:** Chat/TTS có trải nghiệm nhất quán; offline không phá app.

## Sprint 6 — Đóng gói và demo (5–7 ngày)

| ID | Priority | Task | Chấp nhận |
|---|---|---|---|
| S6-01 | P0 | Kiểm thử thiết bị thật + Android permission matrix | Không crash trong 6 kịch bản lõi |
| S6-02 | P0 | Onboarding và empty/error states | Lần mở đầu biết dùng app |
| S6-03 | P0 | Build signed debug/release APK phù hợp môi trường thử | File cài đặt được, launch không lỗi |
| S6-04 | P0 | README setup, diagram kiến trúc, demo script | Người khác có thể build và demo |
| S6-05 | P1 | Tối ưu battery/overlay/animation | Không có hành vi nền quá mức |
| S6-06 | P1 | Chỉnh art / polish | Giao diện thống nhất |

## Kiểm thử yêu cầu trước khi demo

1. Chạy offline: nhiệm vụ, tiền, mua đồ, trang bị, alarm vẫn chạy.
2. Double-tap nhận thưởng và tap mua liên tiếp → không cấp nhiều lần, không âm xu.
3. Kill process/restart → dữ liệu không mất; alarm vẫn xử lý theo giới hạn hệ thống.
4. Từ chối hoặc thu hồi overlay permission → app không crash, chibi ẩn.
5. Alarm permission bị từ chối → hướng dẫn rõ; không thông báo nhầm là đã đặt báo thức chính xác.
6. Notification permission bị tắt → có đường dẫn cài đặt và UI giải thích.
7. Mất API hoặc hết quota → chat kịch bản/tin nhắn lỗi, không ảnh hưởng hoạt động khác.
8. Đổi ngày, timezone, giờ máy → không nhận reward trùng ngoài chính sách.
9. TTS engine thiếu voice → fallback audio/visual, không crash.
10. Tối thiểu 2 thiết bị hoặc 1 thiết bị thật + 2 Android emulator API khác nhau.

## Những việc tuyệt đối không nên làm sớm

- Bắt đầu bằng AI backend phức tạp, nhận diện cảm xúc, đăng nhập cloud hoặc hệ thống nhiều nhân vật.
- Dùng custom Live2D engine trước khi có core loop hoạt động.
- Xây nhân vật để overlay "luôn bật" bất chấp quyền hoặc hành vi hệ thống.
- Hardcode key sản xuất trong ứng dụng Android.

## Demo nhanh 5 phút

00:00 Chào Asa → 00:30 bấm quest → 01:15 nhận xu → 01:45 mua phụ kiện → 02:15 Asa đổi diện mạo → 02:45 đặt báo thức thử → 03:40 kích hoạt báo thức/nhận thưởng → 04:20 bật Floating Asa và ra màn hình chính → 04:50 chat câu ngắn hoặc phát TTS.

**Bản MVP được xem là hoàn tất khi tất cả P0 đã qua kiểm thử và build APK được.**

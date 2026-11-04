# Sprint 3 — Báo thức thật (S3-01..S3-06)

Ngày lập kế hoạch: 2026-11-04. Tài liệu bàn giao cho cloud coding agent. **Đây là kế hoạch; chưa có build, test hay thử thiết bị nào được chạy khi lập.**

## 1. Điểm xuất phát

- Điều kiện tiên quyết: Gate 2.5 (`SPRINT_2_5_ASSET_INTEGRATION_PLAN.md`) đạt, đặc biệt `alarm_chime_loop_16s.ogg` và `voice_wakeup_greeting.ogg` đã vào resources và có `SoundPlayer`.
- Đã có sẵn (stub Sprint 0): `platform/AlarmScheduler.kt` (`schedule/cancel/capability`), `platform/PlatformModels.kt` (`AlarmRule(id, hour, minute, weekdays:Int, enabled, speechAssetKey)`, `ScheduleResult{Unsupported, MissingConsent, Success, Failure}`, `AlarmCapability{Unavailable, Exact, Inexact}`), `UnsupportedPlatformAdapters.kt`, `feature/alarm/AlarmsScreen.kt` (màn rỗng), route trong `AppNavGraph.kt`.
- Quest seed `wake` (“Thức dậy”, 30 xu, cap 1/ngày) và `CompleteQuestUseCase` + `DailyQuestPolicy` có idempotency; `domain/time/TimeEnvironment`, `LocalDayObserver` đã có.
- Room v3 (hoặc v4 nếu Sprint 2.5 migrate catalog). Sprint 3 thêm version tiếp theo.
- `AndroidManifest.xml` hiện chỉ có 1 activity, chưa có quyền/receiver nào.

## 2. Mục tiêu

Người dùng đặt báo thức lặp; điện thoại khóa vẫn kêu bằng âm bundled (không mạng); dismiss/snooze rõ ràng; khởi động lại/đổi giờ vẫn phục hồi; dismiss báo thức nhận thưởng quest `wake` đúng 1 lần/ngày, snooze không tạo xu.

## 3. Phạm vi

**In:** S3-01..S3-06 dưới đây, màn consent exact alarm + notification, fallback inexact, bảng trạng thái quyền.
**Out:** TTS thật (Sprint 5; S3-04 chỉ dùng voice placeholder OGG), overlay (Sprint 4), báo thức dùng mạng, Accessibility Service (cấm), mini-game tắt báo thức.

## 3b. Quyết định đã chốt (2026-11-04)

> Ghi chú: D8 được truyền qua coordinator, người dùng có thể xem lại.

| # | Quyết định |
|---|---|
| D1 | Chỉ dùng `SCHEDULE_EXACT_ALARM` (không `USE_EXACT_ALARM`), luôn có màn consent; bị từ chối → fallback inexact `setWindow` và UI nói rõ có thể lệch. |
| D2 | Tối đa **10** báo thức. |
| D3 | Snooze **5 phút**, tối đa **3 lần**; chuông tự dừng sau **10 phút** kêu liên tục (mỗi lần kêu). |
| D4 | **Snooze quá 3 lần → mất thưởng.** Vì D3 giới hạn tối đa 3 snooze (lần thứ 4 bị chặn ở UI và state machine), quy tắc này là kiểm tra phòng thủ trong use case. Dismiss sau ≤ 3 snooze vẫn được thưởng; phiên TIMED_OUT (không dismiss) → không thưởng. |
| D5 | Báo thức tạo/sửa giờ **< 5 phút** trước giờ kêu → không thưởng. |
| D6 | Báo thức lỡ do máy tắt → notification “Báo thức bị lỡ”, không kêu bù, không thưởng. |
| D8 | Giữ nguyên quy tắc snooze/thưởng: dismiss sau ≤ 3 snooze **vẫn được thưởng**; tự tắt sau 10 phút **không thưởng**; kiểm tra “snooze > 3 → mất thưởng” giữ làm guard phòng thủ trong `ClaimAlarmRewardUseCase`. |
| D7 | Kiến trúc phát chuông (theo thực hành chuẩn Android): `AlarmReceiver` → khởi động **foreground service** `AlarmRingService` loại `mediaPlayback` (`FOREGROUND_SERVICE_MEDIA_PLAYBACK`; được phép start từ nền vì exact alarm/`setAlarmClock` miễn trừ hạn chế BFSL) → service phát âm `USAGE_ALARM`, giữ wake lock, đăng notification category `ALARM` với **full-screen intent** mở `AlarmRingingActivity` (`showWhenLocked`, `turnScreenOn`). Activity chỉ là UI; âm thanh sống trong service để không phụ thuộc vòng đời activity. Android 14+: kiểm `NotificationManager.canUseFullScreenIntent()`; nếu bị thu hồi → màn consent mở `ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT`; từ chối → fallback notification heads-up ưu tiên cao + chuông vẫn kêu từ service, UI cảnh báo “có thể không hiện trên màn khóa”. Không dùng `systemExempted`. |

### Bổ sung vòng 3 (2026-11-04)

| # | Quyết định |
|---|---|
| (a) | Dismiss trong lúc snooze đang chờ, sau khi báo thức đã kêu và số lần snooze là 3 hoặc ít hơn, trả thưởng thức dậy **một lần** cho ngày địa phương đó. Đây là làm rõ quy tắc 1 của S3-06. |
| (b) | Ngày thưởng là **ngày địa phương tại thời điểm dismiss**. Ví dụ báo thức 23:55 tắt lúc 00:02 được ghi cho ngày mới. |
| (c) | Loại foreground service là `mediaPlayback`, theo D7. `setAlarmClock` đã được miễn hạn chế khởi động FGS từ nền, nên không khai báo `systemExempted`. |

## 4. Quyết định quyền (bắt buộc)

- Khai báo: `SCHEDULE_EXACT_ALARM` (D1; **không** `USE_EXACT_ALARM`), `POST_NOTIFICATIONS` (API 33+), `RECEIVE_BOOT_COMPLETED`, `USE_FULL_SCREEN_INTENT` (consent/fallback API 34+, D7), `WAKE_LOCK`, `VIBRATE`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK` (D7). Service khai báo `android:foregroundServiceType="mediaPlayback"`.
- **Consent exact alarm:** màn giải thích tiếng Việt trước khi mở `Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM`; kiểm tra `AlarmManager.canScheduleExactAlarms()` khi quay lại (`onResume`) và khi nhận `ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`.
- **Fallback khi từ chối:** `setWindow(RTC_WAKEUP, t, 10 phút)` (hoặc `setAndAllowWhileIdle`) → `AlarmCapability.Inexact`; UI ghi rõ “Báo thức có thể lệch tới ~10 phút” và **không bao giờ** hiển thị “đã đặt chính xác”. Exact dùng `setAlarmClock()` (hiện icon đồng hồ, được ưu tiên Doze).
- Notification bị tắt / full-screen intent bị thu hồi: hiện banner trong app + nút mở cài đặt; báo thức vẫn được lên lịch nhưng cảnh báo có thể không hiển thị trên màn khóa.

## 5. Task

| ID | Task | Phụ thuộc | Host/CI | Cần máy thật |
|---|---|---|---|---|
| S3-01 | AlarmRule persistence + UI đặt/sửa/xóa, lịch lặp | Gate 2.5 | ✔ hầu hết | — |
| S3-02 | `AndroidAlarmScheduler` + consent exact + fallback | S3-01 | ✔ logic (Robolectric ShadowAlarmManager) | ✔ chuông lúc khóa/Doze |
| S3-03 | AlarmActivity + notification + snooze/dismiss | S3-02 | ✔ state machine | ✔ màn khóa, full-screen |
| S3-04 | Âm bundled + voice placeholder, không mạng | S3-03, A2-09 | ✔ fallback logic | ✔ âm lượng/kênh ALARM |
| S3-05 | Boot/time/timezone re-schedule + trạng thái quyền | S3-02 | ✔ | ✔ reboot thật |
| S3-06 | Payout quest báo thức, chống farm snooze | S3-03, S1-03 | ✔ toàn bộ | — |

### S3-01 — AlarmRule + UI
- File: `domain/model/Alarm.kt`, `domain/repository/AlarmRepository.kt`, `data/local/AlarmEntity.kt` + DAO, migration Room +1 (thủ công) + schema JSON mới, `feature/alarm/AlarmsScreen.kt`, `AlarmEditScreen.kt`, `AlarmsViewModel.kt`, strings tiếng Việt.
- `weekdays` là bitmask (bit0=Thứ 2…bit6=CN); `0` = một lần. Hàm thuần `nextTrigger(rule, now, zone): Instant?` trong `domain/alarm/NextTriggerCalculator.kt` dùng kotlinx-datetime, xử lý DST (giờ không tồn tại → dời tới giờ hợp lệ kế tiếp; giờ lặp → lần đầu).
- Giới hạn: tối đa 10 báo thức (D2); nút thêm bị vô hiệu kèm thông báo khi đủ 10; repository từ chối bản ghi thứ 11 (không chỉ chặn ở UI). Lưu `createdOrEditedAt` để áp D5.
- **Chấp nhận:** tạo/sửa/xóa/bật-tắt lưu qua restart; UI hiển thị “lần kêu kế tiếp” theo giờ địa phương.
- **Test:** `AlarmLimitTest` (thêm cái thứ 11 bị từ chối), `NextTriggerCalculatorTest` (một lần, lặp, qua nửa đêm, qua tuần, DST America/Los_Angeles, Asia/Saigon không DST), `AlarmRepositoryTest`, migration test, Compose UI test tạo/xóa.

### S3-02 — AlarmManager + consent
- File: `androidApp/.../alarm/AndroidAlarmScheduler.kt` (hoặc `shared/src/androidMain`), `AlarmReceiver.kt`, `feature/alarm/ExactAlarmConsentScreen.kt`, `AndroidManifest.xml`, `di/AndroidPlatformAdapters.kt`.
- PendingIntent `FLAG_IMMUTABLE`, requestCode ổn định theo alarm id; cancel/sửa thay thế đúng PendingIntent cũ.
- `schedule()` trả `Success` chỉ khi đã gọi API thành công; trả kèm capability thực tế (Exact/Inexact) để UI hiển thị trung thực. Bắt `SecurityException` → hạ xuống Inexact.
- **Chấp nhận:** khi từ chối exact, app vẫn đặt được báo thức inexact và hiển thị cảnh báo; không crash; capability cập nhật khi quyền đổi.
- **Test (host):** Robolectric `ShadowAlarmManager` kiểm tra loại API (setAlarmClock vs setWindow), thời điểm, hủy; fake `canScheduleExactAlarms` true/false; UI test màn consent (đồng ý/từ chối/quay lại).
- **Máy thật:** API 31–33 và 34+; màn khóa; Doze (`adb shell dumpsys deviceidle force-idle`).

### S3-03 — Alarm Activity / Notification, snooze/dismiss
- File: `AlarmRingService.kt` (foreground, `mediaPlayback`, D7), `AlarmRingingActivity.kt` (`showWhenLocked`, `turnScreenOn`), `AlarmNotifier.kt` (channel `alarm` importance HIGH, category ALARM, full-screen intent, action Snooze/Dismiss), `feature/alarm/FullScreenIntentConsentScreen.kt` (API 34+), `domain/alarm/AlarmSessionStateMachine.kt`.
- Trạng thái: `RINGING → SNOOZED → RINGING … → DISMISSED`, `RINGING → TIMED_OUT` (tự dừng sau 10 phút, D3; service dừng, notification đổi thành “Báo thức đã tự tắt”). Snooze 5 phút, tối đa 3 lần (D3); sau lần 3 nút/action snooze ẩn và state machine từ chối snooze thứ 4.
- Luôn có nút Dismiss to, rõ; nút back/home không làm kẹt chuông vô hạn (notification có action Dismiss).
- **Chấp nhận:** không thể rơi vào trạng thái kêu mà không tắt được; tắt từ notification hoặc activity đều dừng âm và hủy snooze còn chờ.
- **Test (host):** state machine đầy đủ chuyển trạng thái + snooze thứ 4 bị từ chối + timeout 10 phút với clock giả; Robolectric kiểm tra service start foreground với type đúng, notification có full-screen intent (khi `canUseFullScreenIntent=true`) và heads-up fallback (khi false), action Dismiss dừng service.
- **Chỉ máy thật:** chuông kêu và activity hiện trên màn khóa (API 31, 33, 34+); thu hồi full-screen intent trên Android 14 → fallback heads-up; Doze; OEM kill.

### S3-04 — Âm bundled, không mạng
- Phát `alarm_chime_loop_16s.ogg` loop bằng `MediaPlayer` với `AudioAttributes.USAGE_ALARM` (đi theo âm lượng báo thức, không phụ thuộc chế độ im lặng media); sau đó `voice_wakeup_greeting.ogg` (placeholder “bíp”, không phải giọng người).
- Fallback: nếu không load được file → `RingtoneManager.TYPE_ALARM` mặc định → nếu vẫn lỗi → rung + hiển thị. Không bao giờ gọi mạng/TTS bắt buộc.
- Không có quyền INTERNET bị dùng trong luồng báo thức (test tĩnh).
- **Chấp nhận:** chế độ máy bay vẫn kêu; lỗi âm thanh không làm báo thức im hoàn toàn.
- **Test (host):** fake `SoundPlayer` lỗi → chọn fallback đúng thứ tự; test asset tồn tại trong resources.

### S3-05 — Boot / time / timezone
- `BootReceiver` (`BOOT_COMPLETED`, `LOCKED_BOOT_COMPLETED` chỉ nếu dùng direct-boot storage — mặc định không), `TIME_SET`, `TIMEZONE_CHANGED`, `MY_PACKAGE_REPLACED`, `SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` → `RescheduleAllAlarmsUseCase`. Có thể tái sử dụng `di/AndroidTimeChanges.kt`.
- Báo thức lỡ khi máy tắt (D6): khi boot, mọi lần kêu đã qua mà chưa có phiên → đăng notification “Báo thức bị lỡ lúc HH:mm”, không kêu bù, không thưởng, rồi đặt lần kế tiếp.
- Màn “Trạng thái báo thức”: exact/inexact, notification, full-screen intent, tối ưu pin.
- **Test (host):** `MissedAlarmDetectorTest` (máy tắt qua giờ kêu → missed, không tạo phiên thưởng); use case reschedule với fake scheduler sau đổi giờ/timezone; idempotent khi gọi 2 lần.
- **Máy thật:** reboot, đổi timezone, đổi giờ tay.

### S3-06 — Payout quest báo thức, chống farm snooze
**Quy tắc (đã chốt D4–D6):**
1. Chỉ **Dismiss** của phiên đang kêu mới có thể trả thưởng; Snooze không bao giờ trả.
2. Thưởng qua `CompleteQuestUseCase` cho quest `wake`, idempotency key `alarm:<localDate>` (ngày địa phương theo `TimeEnvironment`) → tối đa 1 lần/ngày dù nhiều báo thức/dismiss.
3. Mỗi phiên (`sessionId` = alarmId + scheduledInstant) tối đa 1 yêu cầu thưởng. `snoozeCount > 3` → mất thưởng (về lý thuyết bị UI/state machine chặn; kiểm tra phòng thủ ở use case). Phiên TIMED_OUT → không thưởng.
4. Báo thức có `createdOrEditedAt` < 5 phút trước `scheduledInstant` → không thưởng (D5). Phiên phải sinh từ trigger hệ thống (receiver), không mở activity bằng tay.
5. Báo thức lỡ (D6) → không tạo phiên, không thưởng.
6. Đổi giờ/timezone không tạo ngày thưởng mới ngoài `DailyQuestPolicy`.
- File: `domain/usecase/ClaimAlarmRewardUseCase.kt`, `AlarmSessionEntity` (lưu phiên, số snooze, đã claim).
- **Test (host, bắt buộc):** dismiss 10 lần → 1 giao dịch; snooze 50 lần → 0 xu; 3 báo thức cùng ngày → 1 lần; qua nửa đêm → ngày mới được 1 lần; đổi timezone lùi → không trùng; báo thức tạo 1 phút trước → 0; tạo đúng 5 phút trước → được (biên); sửa giờ còn 4 phút → 0; TIMED_OUT → 0; missed → 0; snoozeCount=4 giả lập → 0; process kill giữa dismiss và ghi ví → không mất/không nhân đôi (transaction).

## 6. Rủi ro

| Rủi ro | Giảm thiểu |
|---|---|
| OEM (Xiaomi, Samsung…) giết báo thức/tối ưu pin | Màn trạng thái + hướng dẫn tắt tối ưu pin; ghi nhận ma trận thiết bị ở Sprint 6. |
| Full-screen intent bị thu hồi (API 34+) | Màn consent + fallback heads-up, chuông vẫn kêu từ service (D7). |
| Foreground service bị chặn start từ nền | Chỉ start từ `AlarmReceiver` của exact/`setAlarmClock` (được miễn trừ); với inexact fallback, nếu `ForegroundServiceStartNotAllowedException` → chỉ đăng notification heads-up có âm kênh alarm; ghi log, test thật trên thiết bị. |
| Chính sách Play với exact alarm | Chỉ `SCHEDULE_EXACT_ALARM` + consent (D1). |
| Kẹt chuông | State machine có timeout + action Dismiss trong notification. |
| Farm xu | Quy tắc S3-06 + test. |
| Robolectric không mô phỏng Doze/khóa màn hình | Ghi rõ là “cần thiết bị”, không tuyên bố đạt. |

## 7. Gate 3

1. Host/CI: mọi test mới + cũ pass ở 3 timezone (UTC, Asia/Saigon, America/Los_Angeles); lint pass.
2. Thiết bị thật (≥1 máy thật + 1 emulator API khác, có Android 14+): máy khóa → báo thức kêu (exact) qua service + full-screen activity → dismiss → nhận 30 xu đúng 1 lần; offline/chế độ máy bay vẫn kêu; snooze 3 lần rồi dismiss → vẫn thưởng 1 lần; để tự tắt sau 10 phút → không thưởng.
3. Từ chối exact → báo thức inexact vẫn kêu trong cửa sổ, UI không nói “chính xác”.
4. Reboot/đổi timezone → báo thức được đặt lại; tắt máy qua giờ kêu → notification “bị lỡ”, không thưởng.
4b. Android 14+ thu hồi full-screen intent → fallback heads-up, chuông vẫn kêu.
5. Gate 1, 2, 2.5 vẫn đạt.
Nếu (2)–(4b) chưa chạy trên thiết bị, Gate 3 = **“đạt phần host, chờ thiết bị”**, không ghi là đạt.

## 8. Hướng dẫn cho cloud coding agent

- Đọc tài liệu này, `docs/01_ASALIFE_PRD_MVP.md`, backlog, `SPRINT_2_PLAN.md`, `SPRINT_2_5_ASSET_INTEGRATION_PLAN.md`.
- Thứ tự: S3-01 → S3-06 (logic, host test) → S3-02 → S3-03 → S3-04 → S3-05. Viết state machine và quy tắc thưởng thuần Kotlin trong commonMain trước, Android adapter sau.
- Không lưu API key/secret thật (sprint này không cần mạng; mọi key tương lai qua `local.properties`/CI secrets, placeholder trong repo).
- Không dùng Accessibility Service. Không thêm quyền overlay (Sprint 4). Exact alarm **luôn** qua màn consent + fallback.
- Không tuyên bố đã build/test/chạy trên máy nếu thiếu Android SDK/emulator/thiết bị. Báo cáo cuối có bảng lệnh + kết quả thật và mục “Chưa verify được” (đặc biệt Gate 3 mục 2–4).
- Commit nhỏ theo task ID, không force-push, cập nhật `scripts/required-tests.txt`, `scripts/verify.sh`, README.

## 9. Câu hỏi mở

Không còn câu hỏi mở (đã chốt ở mục 3b).

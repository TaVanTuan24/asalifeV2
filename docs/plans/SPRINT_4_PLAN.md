# Sprint 4 — Floating Asa (S4-01..S4-05)

Ngày lập kế hoạch: 2026-11-05. Tài liệu bàn giao cho cloud coding agent. **Đây là kế hoạch; người lập chỉ đọc code ở `origin/main` = `0ed6b84` (Merge PR #2, Sprint 3), không chạy Gradle, build, test hay thiết bị nào.**

## 1. Điểm xuất phát

- `main` = `0ed6b84`. Theo Code Bot, Sprint 3 đã verify trên máy thật; polish UI hoãn lại (xem mục 12).
- Module `:androidApp`, `:shared`; Room `AsaLifeDatabase` **version 5** (`Migration1To2..Migration4To5`).
- Overlay hiện là stub: `platform/OverlayController.kt` (`isAvailable()`, `suspend enable(): OverlayResult`, `suspend disable()`), `platform/PlatformModels.kt` (`OverlayResult{Unsupported, MissingConsent, Success, Failure}`), `UnsupportedOverlayController`, `di/AndroidPlatformAdapters.kt::AndroidSprint0OverlayController`, gắn ở `di/AndroidAppContainer.kt` (`overlayController`) và `app/AppContainer.kt`.
- Mẫu để dùng lại từ Sprint 3:
  - Consent: `feature/alarm/ExactAlarmConsentScreen.kt`, `FullScreenIntentConsentScreen.kt`; snapshot quyền `platform/AlarmPermissionMonitor.kt` (`AlarmPermissionSnapshot`, `open*Settings()`), triển khai `androidApp/.../alarm/AndroidAlarmPermissions.kt`.
  - Foreground service: `alarm/AlarmRingService.kt`, `AlarmForegroundTypes.kt`, `AlarmNotifier.kt`, test `AlarmManifestTest`, `AlarmNotificationTest`.
  - Nhân vật: `art/AsaCharacter.kt` (`spriteScale`, `spriteFilter`), `art/AsaSpritePlayback.kt`, `art/AsaSpriteRegistry.kt`, `feature/home/AsaCharacterStage.kt`, `LocalAsaDialogue.kt`, `DialogueBubble.kt`.
  - Cài đặt: `data/local/entity/AppSettingsEntity.kt` (`onboardingComplete`, `soundEnabled`, `themeChoice`), `feature/settings/SettingsScreen.kt`, route `Settings` trong `app/Routes.kt`.
- Manifest hiện có: `SCHEDULE_EXACT_ALARM`, `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `USE_FULL_SCREEN_INTENT`, `WAKE_LOCK`, `VIBRATE`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`. Chưa có `SYSTEM_ALERT_WINDOW`.

## 2. Mục tiêu

Người dùng tự bật “Asa nổi” (mặc định tắt) sau khi thấy màn giải thích và cấp quyền overlay. Chibi Asa hiện trên các app khác, kéo thả được, chạm mở quick actions/app, có nút tắt ngay. Từ chối hoặc thu hồi quyền vào bất kỳ lúc nào, kể cả khi bubble đang hiện, đều không làm crash app và app vẫn dùng đủ chức năng.

## 3. Phạm vi

**In:** S4-01 consent + fallback; S4-02 service + `WindowManager` `TYPE_APPLICATION_OVERLAY` + kéo thả; S4-03 tap → quick actions (D3), nút đóng; S4-04 vòng đời, FGS `specialUse` + notification thường trực (D1), xử lý thu hồi, ẩn khi app foreground (D5); **S4-05 (P0, D6)** lưu kích thước/vị trí; follow-up FU-1..5 nếu rẻ.

**Out:** hiện trên màn khóa (**không hứa**, PRD F5); Accessibility Service (**cấm**); đọc nội dung app khác; tự bật khi boot/cập nhật (D2); sửa scale Home (D7); chat/TTS trong bubble (Sprint 5); độ trong suốt (PRD ghi “nếu còn thời gian”, đưa backlog).

## 4. Quyết định đã chốt (2026-11-05)

> Người dùng quyết định, chuyển qua Code Bot/coordinator; người dùng có thể xem lại.

| # | Quyết định |
|---|---|
| D1 (Q1) | Foreground service loại **`specialUse`** + **notification thường trực**. Manifest: `FOREGROUND_SERVICE_SPECIAL_USE`, `android:foregroundServiceType="specialUse"`, `<property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" android:value="Floating companion character (Asa) drawn over other apps only while the user has turned it on; user can hide or stop it from the bubble or this notification."/>`. Khi phát hành Play phải khai báo specialUse trong Play Console (mô tả + video), ghi vào README/`docs/` — ngoài phạm vi code. `POST_NOTIFICATIONS` (13+): xin theo ngữ cảnh khi bật bubble; nếu từ chối, bubble **vẫn chạy** (FGS hợp lệ khi notification bị chặn), nút Ẩn/Tắt trên bubble và toggle Settings là đường tắt chính; hiện banner giải thích. |
| D2 (Q2) | **Không tự bật** sau reboot/cập nhật app. Không thêm receiver `BOOT_COMPLETED`/`MY_PACKAGE_REPLACED` cho bubble (receiver alarm hiện có không được start `FloatingAsaService`). Chỉ khởi động khi người dùng mở app và `floatingAsaEnabled=true` + có quyền. |
| D3 (Q3) | Quick actions: **Mở app / Nhiệm vụ / Báo thức / Ẩn / Tắt**. |
| D4 (Q4) | Chạm bubble **không** cho xu; chỉ lời chào offline từ `LocalAsaDialogue`. |
| D5 (Q5) | Ẩn bubble khi app ở foreground (`ProcessLifecycleOwner` observer: `ON_START` → ẩn, `ON_STOP` → hiện lại nếu đang bật và có quyền). |
| D6 (Q6) | **S4-05 vào Sprint 4 (P0)**, thuộc Gate 4. Vị trí khôi phục được kẹp theo màn hình/xoay/insets hiện tại. |
| D7 (FU-6) | Giữ scale Home hiện tại; FU-6 chuyển **backlog Sprint 6**, không sửa trong Sprint 4. |

## 5. Kiến trúc

```
Settings toggle ──► FloatingAsaViewModel ──► OverlayController (common)
                                           │
                     AndroidOverlayController (androidApp/overlay)
                         │ canDrawOverlays()? ── không ──► OverlayResult.MissingConsent → OverlayConsentScreen
                         │ có
                         ▼
                 FloatingAsaService (FGS specialUse, D1)  ──► WindowManager.addView(ComposeView, TYPE_APPLICATION_OVERLAY)
                         │                           └─ FloatingAsaBubble (AsaCharacter thu nhỏ + DialogueBubble)
                         │  mỗi tick/AppOps callback: Settings.canDrawOverlays() == false → gỡ view an toàn → stopSelf → trạng thái DISABLED_REVOKED
                         └─ Notification “Asa đang nổi” [Tắt]
```

- Trạng thái thuần trong commonMain: `domain/overlay/FloatingAsaStateMachine.kt`: `OFF → NEEDS_CONSENT → STARTING → SHOWN ⇄ HIDDEN(app foreground/user ẩn) → OFF`; `REVOKED`, `FAILED` là trạng thái kết thúc an toàn, quay về `OFF`. Mọi chuyển trạng thái đều test được ngoài Android.
- Mở rộng `OverlayController` (giữ tương thích): thêm `fun state(): Flow<FloatingAsaState>` hoặc tạo `OverlayPermissionMonitor` theo mẫu `AlarmPermissionMonitor` (`current(): OverlayPermissionSnapshot(canDrawOverlays, notificationsEnabled)`, `openOverlaySettings()`). Đổi tên `AndroidSprint0OverlayController` → `AndroidOverlayController`.
- Chống crash khi thu hồi: mọi `addView/updateViewLayout/removeView` bọc `runCatching` (bắt `WindowManager.BadTokenException`, `IllegalArgumentException`, `SecurityException`); kiểm tra `Settings.canDrawOverlays()` trước mỗi lần thêm/cập nhật view, khi `onConfigurationChanged`, và qua `AppOpsManager.startWatchingMode(OPSTR_SYSTEM_ALERT_WINDOW)`. Thường thì Android **giết process** khi thu hồi SAW, nên lần mở app kế tiếp phải đọc lại quyền và đặt trạng thái về `OFF` + banner “Quyền đã bị thu hồi”, không tự xin lại.
- `ComposeView` trong service cần `LifecycleOwner`, `SavedStateRegistryOwner`, `ViewModelStoreOwner` tự cài: `overlay/OverlayLifecycleOwner.kt`.
- Cờ window: `FLAG_NOT_FOCUSABLE | FLAG_LAYOUT_NO_LIMITS` (không chặn bàn phím hay touch ngoài bubble), `WRAP_CONTENT`, không full screen. Kích thước mặc định 96dp, kẹp vào trong vùng an toàn (`WindowInsets` system bars/cutout), không che thanh trạng thái hay nút điều hướng.
- Không hiện trên màn khóa: không dùng `FLAG_SHOW_WHEN_LOCKED`; nhận `ACTION_SCREEN_OFF` thì ẩn bubble, `ACTION_USER_PRESENT` thì hiện lại.

## 6. File map dự kiến

| Khu vực | File (mới trừ khi ghi “sửa”) |
|---|---|
| Domain common | `shared/.../domain/overlay/FloatingAsaState.kt`, `FloatingAsaStateMachine.kt`, `BubblePosition.kt` (kẹp vị trí, snap cạnh, hàm thuần), `domain/repository/OverlayPreferencesRepository.kt` |
| Platform common | sửa `platform/OverlayController.kt`, `PlatformModels.kt`; mới `platform/OverlayPermissionMonitor.kt` (+ `UnavailableOverlayPermissionMonitor`) |
| Data | `data/local/entity/OverlayPreferencesEntity.kt` (hoặc thêm cột vào `AppSettingsEntity`: `floatingAsaEnabled`, `bubbleSize`, `bubbleEdge`, `bubbleYFraction`), `Migration5To6.kt`, `shared/schemas/.../6.json`, `RoomOverlayPreferencesRepository.kt` |
| UI common | `feature/overlay/OverlayConsentScreen.kt`, `FloatingAsaSettingsSection.kt` (gắn vào `feature/settings/SettingsScreen.kt`), `FloatingAsaBubble.kt`, `QuickActionsPanel.kt`, `FloatingAsaViewModel.kt`, strings tiếng Việt trong `composeResources/values/strings.xml` |
| Android | `androidApp/.../overlay/AndroidOverlayController.kt`, `AndroidOverlayPermissions.kt`, `FloatingAsaService.kt`, `OverlayWindowHost.kt` (WindowManager + touch/drag), `OverlayLifecycleOwner.kt`, `OverlayNotifier.kt`, `OverlayForegroundTypes.kt`; sửa `AndroidManifest.xml`, `di/AndroidAppContainer.kt`, `di/AndroidPlatformAdapters.kt`, `MainActivity.kt` (xử lý deep link route từ quick actions) |
| Test | xem mục 9 |

## 7. Task (thứ tự = thứ tự thực hiện)

| ID | Task | Phụ thuộc | Host/CI | Cần máy thật |
|---|---|---|---|---|
| S4-00 | State machine + `BubblePosition` + preferences (Room v6) | — | ✔ | — |
| S4-01 | Consent overlay + fallback + toggle Settings | S4-00 | ✔ UI/Robolectric | ✔ màn cài đặt OEM |
| S4-02 | `FloatingAsaService` + WindowManager + kéo thả | S4-01 | ✔ một phần (Robolectric WindowManager shadow) | ✔ hiện trên app khác, kéo |
| S4-03 | Tap → quick actions / mở app, nút đóng | S4-02 | ✔ UI panel + intent | ✔ |
| S4-04 | Vòng đời, FGS specialUse, notification, thu hồi quyền, ẩn khi foreground | S4-02 | ✔ logic + manifest | ✔ thu hồi khi đang hiện, Doze, kill |
| S4-05 (P0, D6) | Kích thước/vị trí lưu lại + kẹp khi khôi phục | S4-02 | ✔ | ✔ xoay màn |
| FU | Follow-up FU-1..5 mục 12 (nếu rẻ) | độc lập | ✔ | một phần |

### S4-00 — Nền tảng thuần
- `FloatingAsaStateMachine`: các sự kiện `UserEnable`, `ConsentGranted`, `ConsentDenied`, `ServiceStarted`, `AppForeground`, `AppBackground`, `UserHide`, `UserClose`, `PermissionRevoked`, `ScreenOff`, `UserPresent`, `ServiceKilled`, `StartFailed(reason)`.
- `BubblePosition.clamp(x, y, bubblePx, screen, insets)` và `snapToEdge()`.
- Room v6: `Migration5To6` thủ công, mặc định `floatingAsaEnabled=false`, không destructive.
- **Chấp nhận:** mọi chuyển trạng thái hợp lệ có test; sự kiện sai thứ tự không crash mà bị bỏ qua có log; migration giữ dữ liệu v5.
- **Test:** `FloatingAsaStateMachineTest`, `BubblePositionTest` (góc, cutout, xoay, màn hình nhỏ), `Migration5To6Test`, `OverlayPreferencesRepositoryTest`.

### S4-01 — Consent + fallback
- Toggle “Bật Asa nổi” trong `SettingsScreen` (mặc định tắt). Bật lên mà `canDrawOverlays()=false` thì mở `OverlayConsentScreen`: giải thích bằng tiếng Việt Asa sẽ làm gì và không làm gì (không đọc màn hình, không hiện trên màn khóa, tắt được bất kỳ lúc nào). Nút “Mở cài đặt” gọi `Settings.ACTION_MANAGE_OVERLAY_PERMISSION` với `package:` URI. Nút “Để sau” giữ toggle tắt.
- Quay lại app (`onResume`) thì đọc lại quyền. Có quyền → `ConsentGranted`. Không có → toggle tắt + banner “Chưa có quyền hiển thị trên ứng dụng khác — mọi tính năng khác vẫn dùng bình thường”.
- Fallback khi từ chối: Asa vẫn ở Home và vẫn có notification nhắc. Không hỏi lại liên tục (tối đa 1 lần mỗi lần người dùng bấm toggle).
- `POST_NOTIFICATIONS` (13+, D1): sau khi có quyền overlay, xin notification theo ngữ cảnh (dùng lại `requestNotifications()` pattern). Từ chối → bubble vẫn chạy; banner “Không có thông báo thường trực — dùng nút Tắt trên Asa hoặc trong Cài đặt”. Không xin lại liên tục.
- **Chấp nhận:** từ chối thì không crash, không có bubble, toggle đúng trạng thái; cấp quyền thì bubble hiện ≤ 1s sau khi quay về app (đo trên máy thật).
- **Test (host):** Compose UI test cho màn consent (đồng ý/để sau/quay lại không có quyền; notification từ chối → banner, bubble vẫn bật), ViewModel với fake `OverlayPermissionMonitor`, golden Roborazzi `s4_overlay_consent_{light,dark,large_light,large_dark}` (mẫu giống `s3_exact_consent_*`).

### S4-02 — Service + WindowManager + kéo thả
- `FloatingAsaService.onStartCommand`: kiểm `canDrawOverlays()` trước; không có quyền thì `stopSelf` + `PermissionRevoked`. Có quyền thì `startForeground` (specialUse, D1), rồi `OverlayWindowHost.show()`.
- Bubble dùng `AsaCharacter` với idle/blink (`AsaSpritePlayback`) ở kích thước nhỏ. Dừng animation khi bubble ẩn (giữ nguyên tắc “visible-only motion” của Sprint 2).
- Kéo thả: `pointerInput` / `detectDragGestures` cập nhật `LayoutParams.x/y` qua `updateViewLayout`, giới hạn tối đa 1 lần/frame; thả tay thì snap cạnh rồi lưu (S4-05).
- **Chấp nhận:** hiện trên launcher và app khác, kéo mượt, không vượt khỏi màn hình, không chặn chạm ngoài bubble, bàn phím app khác vẫn gõ được.
- **Test (host):** Robolectric `ShadowWindowManagerImpl` kiểm tra `addView` với type `TYPE_APPLICATION_OVERLAY` và flags đúng; `removeView` được gọi khi stop; không addView khi thiếu quyền.

### S4-03 — Quick actions + đóng
- Chạm (không phải kéo) mở `QuickActionsPanel` cạnh bubble với đúng 5 nút D3: Mở app, Nhiệm vụ, Báo thức, Ẩn, Tắt. Mở app hoặc route bằng `PendingIntent`/`Intent` tới `MainActivity` với extra route (`Home`/`Quests`/`Alarms`), `FLAG_ACTIVITY_NEW_TASK`. Lời chào ngắn lấy từ `LocalAsaDialogue` qua `DialogueBubble`, tự ẩn sau 3s.
- Nút **Ẩn** (ẩn tới khi bấm notification hoặc mở app) và **Tắt** (`UserClose`: dừng service, toggle = false). Cả hai luôn hiện rõ, touch target ≥ 48dp.
- **Chấp nhận:** từ bubble mở đúng màn; tắt xong bubble biến mất ngay và không tự bật lại; không có hành động kinh tế nào (D4).
- **Test (host):** `BubbleTapNoRewardTest` (chạm/mở panel/lời chào N lần → số giao dịch `wallet_transactions` và số dư **không đổi**); UI test panel có đúng 5 action theo thứ tự D3; test `MainActivity` nhận extra route đúng (mở rộng `NavigationTest`), test state `UserClose` → OFF và preference false.

### S4-04 — Vòng đời, FGS, notification, thu hồi
- Manifest (D1): `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE_SPECIAL_USE`, `<service android:name=".overlay.FloatingAsaService" android:exported="false" android:foregroundServiceType="specialUse">` + property `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` với văn bản giải trình ở D1. `startForeground(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)` trên API 34+ (API < 34 dùng overload không type). **Không** thêm receiver boot/package-replaced cho bubble (D2). **Không** khai báo `BIND_ACCESSIBILITY_SERVICE` hay bất kỳ accessibility service nào.
- Start service chỉ từ foreground: người dùng bấm toggle, hoặc `MainActivity` mở và `floatingAsaEnabled=true` + có quyền (D2). Bắt `ForegroundServiceStartNotAllowedException` → trạng thái `FAILED` + thông báo trong app, không crash.
- Notification thường trực kênh `floating_asa` (importance LOW, `setOngoing(true)`) có action “Tắt Asa nổi” và “Hiện lại” (sau Ẩn).
- Thu hồi quyền khi bubble đang hiện: AppOps callback/kiểm tra định kỳ → `removeView` trong `runCatching` → `stopForeground` + `stopSelf` → preference `floatingAsaEnabled=false` → lần mở app sau có banner. Nếu process bị giết, `AsaLifeApplication`/`MainActivity` đọc lại quyền khi khởi động và đồng bộ trạng thái.
- `onTaskRemoved`/`onDestroy`: gỡ view an toàn. Màn hình tắt thì ẩn; mở khóa (`USER_PRESENT`) thì hiện lại. Không hiện trên lock screen.
- D5: `ProcessLifecycleOwner` observer — `ON_START` → ẩn view (không dừng service), `ON_STOP` → hiện lại nếu bật + có quyền + người dùng không bấm Ẩn. Cần dependency `androidx.lifecycle:lifecycle-process` trong `libs.versions.toml` (chưa có — kiểm tra trước).
- **Chấp nhận:** thu hồi ở bất kỳ trạng thái nào (đang hiện, đang kéo, đang mở panel, app nền) đều không crash; app mở lại dùng đủ Home/Quests/Shop/Alarms; báo thức Sprint 3 không bị ảnh hưởng.
- **Test (host):** `FloatingAsaManifestTest` (theo mẫu `AlarmManifestTest`: có SAW, `FOREGROUND_SERVICE_SPECIAL_USE`, service type `specialUse` + property subtype không rỗng, `exported=false`, **không** có accessibility service/permission); `NoBubbleAutoStartTest` (gửi `BOOT_COMPLETED`, `LOCKED_BOOT_COMPLETED`, `MY_PACKAGE_REPLACED` vào `AlarmEventReceiver` với `floatingAsaEnabled=true` → không có start `FloatingAsaService` trong `ShadowApplication.nextStartedService`; manifest không có receiver nào khác nghe các action này); `ForegroundVisibilityTest` (ON_START → ẩn, ON_STOP → hiện, đã Ẩn thủ công → vẫn ẩn), test service với shadow: thiếu quyền giữa chừng → removeView + stopSelf, `BadTokenException` giả lập bị nuốt; notification test (kênh, action).

### S4-05 (P0, D6) — Kích thước/vị trí
- Size S/M/L (72/96/128dp), lưu cạnh (trái/phải) + `yFraction` để không phụ thuộc độ phân giải hay xoay màn.
- Khi khôi phục (mở app, xoay, đổi kích thước màn hình/chia đôi, đổi insets/cutout) luôn qua `BubblePosition.clamp(...)` với kích thước màn hình + insets **hiện tại**.
- **Chấp nhận:** restart app/service vẫn về đúng cạnh + vị trí tương đối; vị trí lưu từ màn lớn/ngang khi khôi phục trên màn nhỏ/dọc vẫn nằm trọn trong vùng an toàn; đổi size giữ cạnh.
- **Test:** `BubblePositionTest` mở rộng (lưu ngang → khôi phục dọc, yFraction 0/1, cutout, size L trên màn nhỏ), repository test round-trip, golden `s4_bubble_sizes_*` (S/M/L).

## 8. Rủi ro và giảm thiểu

| Rủi ro | Giảm thiểu |
|---|---|
| Thu hồi SAW → process bị giết hoặc `BadTokenException` | `runCatching` quanh mọi thao tác window, kiểm quyền trước mỗi thao tác, đồng bộ trạng thái khi khởi động lại. |
| Chính sách Play cho `specialUse` FGS / SAW | D1: subtype giải trình rõ, chỉ chạy khi người dùng bật; khai báo Play Console khi phát hành (ghi trong README). Nếu Play từ chối → xem lại D1 với người dùng. |
| Notification bị từ chối → người dùng không thấy đường tắt | Nút Tắt/Ẩn trên bubble + toggle Settings; banner. |
| Vị trí khôi phục ra ngoài màn hình | Kẹp bắt buộc khi khôi phục (D6) + test. |
| Android 15 siết start FGS từ nền với app SAW | Chỉ start từ foreground; không auto-start (D2). |
| OEM (MIUI, ColorOS…) có quyền “hiện popup” riêng | Màn trạng thái hướng dẫn; ghi vào ma trận thiết bị Sprint 6; không hứa. |
| Pin/hiệu năng do animation liên tục | Chỉ idle/blink, dừng khi ẩn hoặc màn tắt, giới hạn fps 8 (theo manifest asset). |
| Che UI hệ thống | Kẹp theo insets, `WRAP_CONTENT`, `FLAG_NOT_FOCUSABLE`, có nút tắt. |
| Rò rỉ `ComposeView`/lifecycle trong service | `OverlayLifecycleOwner` chuyển `DESTROYED` khi gỡ; test gỡ view. |
| Robolectric không mô phỏng được overlay trên app khác | Đánh dấu “cần thiết bị”; không tuyên bố đạt. |

## 9. Kiểm thử

**Host/CI (Robolectric + commonTest, chạy ở 3 timezone như các sprint trước):** `FloatingAsaStateMachineTest`, `BubblePositionTest`, `Migration5To6Test`, `OverlayPreferencesRepositoryTest`, `OverlayConsentUiTest`, `FloatingAsaViewModelTest`, `FloatingAsaServiceTest` (shadow WindowManager), `FloatingAsaManifestTest`, `OverlayNotificationTest`, `QuickActionsUiTest`, `BubbleTapNoRewardTest`, `NoBubbleAutoStartTest`, `ForegroundVisibilityTest`, mở rộng `NavigationTest`; golden `s4_overlay_consent_*`, `s4_settings_floating_*`, `s4_bubble_panel_*`, `s4_bubble_sizes_*`. Cập nhật `scripts/required-tests.txt`, `scripts/verify.sh`.

**Chỉ thiết bị:** xem mục 11.

## 10. Gate 4

1. Host/CI: test cũ + mới pass ở 3 timezone; lint pass; golden mới được ghi và chạy verify pass.
2. Thiết bị thật (≥ 1 máy thật, Android 14+; thêm 1 emulator API 26–33 nếu có): bật → consent → bubble hiện trên launcher và app khác → kéo → chạm mở quick actions/app → tắt ngay.
3. Từ chối quyền: app dùng đủ chức năng, không bubble, không crash.
4. Thu hồi quyền **khi bubble đang hiện**: không crash; mở lại app thì trạng thái tắt + banner.
5. Khóa màn hình: không có bubble trên lock screen; mở khóa hiện lại (nếu đang bật).
6. Báo thức Sprint 3 vẫn kêu/dismiss/thưởng đúng khi bubble đang bật.
7. Không có Accessibility Service (manifest test); FGS `specialUse` + subtype đúng (manifest test).
8. Không tự bật sau reboot/cập nhật (host test + thiết bị); chạm bubble không đổi ledger (host test).
9. Mở app → bubble ẩn; về nền → hiện lại (thiết bị).
10. S4-05: kích thước/vị trí giữ qua restart, kẹp đúng khi xoay (host + thiết bị).
11. Notification bị từ chối: bubble vẫn tắt được từ bubble/Settings.
Nếu (2)–(6), (9)–(11) phần thiết bị chưa chạy trên thiết bị, Gate 4 = **“đạt phần host, chờ thiết bị”**.

## 11. Checklist thiết bị (khung)

- [ ] Android 14/15 máy thật: bật/tắt 10 lần liên tiếp, không rò bubble.
- [ ] Từ chối ở màn cài đặt → quay lại app.
- [ ] Thu hồi trong Settings khi bubble hiện / đang kéo / đang mở panel.
- [ ] `adb shell appops set <pkg> SYSTEM_ALERT_WINDOW deny` khi đang chạy.
- [ ] Xoay màn hình, chia đôi màn hình, bàn phím app khác hiện lên.
- [ ] Khóa/mở khóa; Doze (`adb shell dumpsys deviceidle force-idle`); kill process (`adb shell am kill`).
- [ ] Từ chối `POST_NOTIFICATIONS` → bubble vẫn chạy, tắt được từ bubble/Settings.
- [ ] Notification thường trực hiện (khi cho phép), action Tắt/Hiện lại hoạt động.
- [ ] Reboot và cài bản cập nhật (`adb install -r`) khi đang bật → bubble **không** tự hiện cho tới khi mở app.
- [ ] Mở AsaLife → bubble ẩn; Home/Recents ra ngoài → hiện lại.
- [ ] Đổi size S/M/L, kéo sang cạnh, kill app, mở lại → đúng vị trí; xoay ngang/dọc → không ra ngoài.
- [ ] Chạm bubble nhiều lần → số xu không đổi.
- [ ] Báo thức kêu khi bubble bật.
- [ ] Đo pin 30 phút bubble bật (ghi số liệu thô, không kết luận nếu không đo).
- [ ] OEM có quyền popup riêng (nếu có máy).

## 12. Follow-up / carry-over (không block Gate 4)

FU-1..FU-5: **làm trong PR nếu rẻ, không thì backlog Sprint 6.** FU-6: backlog Sprint 6 (D7).

| # | Vấn đề (đã đối chiếu code ở `0ed6b84`) | Gợi ý sửa |
|---|---|---|
| FU-1 | Đồng hồ màn báo thức quá nhỏ ở fontScale 2.0: `shared/.../feature/alarm/AlarmChrome.kt` `CLOCK_FONT_SCALE_CAP = 1.6f`, `clockTextStyle()` nhân `fontSize` với `1.6/fontScale` nên ở fontScale 2.0 cỡ chữ đồng hồ bị giữ ở mức của 1.6× (hệ số 0.8), không lớn thêm theo cài đặt người dùng, và trông nhỏ so với phần chữ còn lại vẫn ở 2.0×. | Dùng kích thước theo `dp` cố định hoặc `BoxWithConstraints` + auto-size theo chiều rộng thay vì chia cho fontScale; thêm golden fontScale 2.0. |
| FU-2 | `androidApp/.../alarm/AlarmRinger.kt` `cache(name)`: `if (file.isFile && file.length() > 0L) return file`, nên khi cập nhật app mà chuông đổi thì file cũ trong device-protected storage vẫn được dùng. | Lưu kèm hash (SHA-256 của bytes đóng gói) hoặc `versionCode` vào file `.meta`, chép lại khi khác; test với 2 nội dung. |
| FU-3 | `androidApp/.../alarm/DirectBootStore.kt` `reconcileHoldingLock()` không bọc `runCatching`; gọi từ `AlarmActions.kt` (~dòng 150) trước `block(container)`, nên lỗi apply journal sẽ chặn luôn hành động chính. | Bọc `runCatching`, log lỗi, trả `false`, vẫn chạy `block`; journal giữ trên đĩa (đúng như KDoc). Test với use case ném lỗi. |
| FU-4 | `DirectBootStore.kt` `mirrorDirectBoot()`: `store.read().events` rồi `store.write(...)` tách rời, nên có thể mất event ghi xen giữa. | Dùng `store.update { current -> fresh.copy(events = if (keepEvents) current.events else emptyList()) }` (đã có `update` dùng trong `reconcileHoldingLock`). Test ghi đồng thời. |
| FU-5 | `androidApp/.../alarm/AlarmForegroundTypes.kt` `attempts(exactGranted: Boolean)` có `@Suppress("UNUSED_PARAMETER")`, tham số không dùng. | Bỏ tham số (cập nhật caller + test) hoặc đổi thành hằng `ATTEMPTS`. |
| FU-6 (**backlog Sprint 6**, D7 — không làm trong Sprint 4) | Nhân vật gần ×1 trong stage 880: `shared/.../art/AsaCharacter.kt` `spriteScale()`, KDoc ghi “An integer scale below 2 leaves a 1080×880 stage near 1×…”, nên dùng fit lẻ + `FilterQuality.High` (`spriteFilter`). **Mismatch:** yêu cầu gọi đây là “Sprint 2.5 M5”, nhưng trong `SPRINT_2_5_ASSET_INTEGRATION_PLAN.md` M5 là mâu thuẫn kính walk/`rot_deg`; vấn đề scale 880 không có ID trong kế hoạch 2.5. | Tăng chiều cao stage (≥ 896dp-px cho 2× beret 448) hoặc chấp nhận fit lẻ nhưng căn theo chân; thêm golden. Cần quyết định thiết kế bố cục Home. |

## 13. Ghi chú bảo mật

- Không API key/secret thật trong source hay APK (sprint này không cần mạng). Key tương lai đi qua `local.properties`/CI secrets, repo chỉ có placeholder.
- Không Accessibility Service, không đọc nội dung app khác, không chụp màn hình, không `FLAG_SECURE` bypass.
- Service `exported=false`; PendingIntent `FLAG_IMMUTABLE`; intent route từ bubble chỉ nhận route trong whitelist (`Home`, `Quests`, `Alarms`).
- Bubble không thực hiện giao dịch xu hay mua đồ (chống farm, tránh tap nhầm).
- Không hiển thị dữ liệu nhạy cảm trên bubble (chỉ lời chào chung), vì app khác có thể đang chia sẻ màn hình.

## 14. Mismatch backlog/PRD ↔ code

1. PRD (phần cấu trúc) đặt `overlay/` (FloatingAsaService) trong `shared`, nhưng code Sprint 3 đặt toàn bộ Android service ở `androidApp/.../alarm/`. Kế hoạch theo code: `androidApp/.../overlay/`.
2. PRD F5 có “độ trong suốt cơ bản”, backlog không có task tương ứng → Out (backlog).
3. Backlog S4-04 nói “foreground service” nhưng không nói loại; Android 14+ bắt buộc khai loại → đã chốt D1.
6. Backlog ghi S4-05 là P1; đã nâng lên P0 theo D6.
4. `OverlayController` hiện không có cách báo trạng thái/thu hồi → mở rộng interface (mục 5).
5. FU-6 ghi sai ID tham chiếu (xem trên).

## 15. Hướng dẫn cho cloud coding agent

- Làm trên nhánh mới từ `main` `0ed6b84`. Đọc tài liệu này, PRD F5, backlog Sprint 4, `SPRINT_3_PLAN.md`, `docs/alarms.md`.
- Các quyết định D1–D7 (mục 4) là chốt; không cần chờ thêm. Mâu thuẫn mới → ghi vào báo cáo.
- Thứ tự: S4-00 → S4-01 → S4-02 → S4-03 → S4-04 → S4-05 → FU-1..5 (nếu rẻ; không làm FU-6). Logic thuần trước, Android adapter sau.
- Không dùng Accessibility Service. Overlay luôn qua màn consent, có fallback, và chịu được thu hồi bất kỳ lúc nào. Không hứa hiện trên màn khóa.
- Không đưa API key thật vào repo hay APK.
- Không tuyên bố đã build/test/chạy thiết bị nếu thiếu Android SDK, emulator hoặc máy thật. Báo cáo cuối phải có bảng lệnh đã chạy + kết quả thật và mục “Chưa verify được” (phần thiết bị của Gate 4).
- Commit nhỏ theo task ID (`feat(S4-02): ...`), không force-push; cập nhật `scripts/required-tests.txt`, `scripts/verify.sh`, README.
- Không sửa `art/asalife_assets_v3/`.

# Bàn giao dự án asalifeV2: Đại tu UI/UX V2

> Lập ngày 2026-11-12, giờ trong tài liệu là UTC+7 (Asia/Bangkok). Người nhận là một agent lập trình mới (Claude Code) chưa có ngữ cảnh gì.
> Chủ dự án: Asa (GitHub `TaVanTuan24`). Chủ dự án viết và đọc tiếng Việt, nên báo cáo gửi chủ dự án cũng viết tiếng Việt.
> Trạng thái lúc bàn giao: **WP1 đến WP4 đã merge vào `main`. WP5 mới có kế hoạch, chưa code. WP6 đến WP8 chưa bắt đầu.** Pipeline tự động cũ đã dừng hẳn.

---

## 0. TL;DR: việc cần làm tiếp

1. `git fetch && git checkout uiux/wp5`. Nhánh này đã push, gồm `main` (`0b98ef2`) cộng commit kế hoạch `38908ac` (`docs/plans/UIUX_WP5_PLAN.md`) và commit tài liệu bàn giao này.
2. Implement WP5 đúng theo `docs/plans/UIUX_WP5_PLAN.md`, theo thứ tự commit ở §13 của kế hoạch đó. Chạy `bash scripts/verify.sh` cho tới khi xanh. Tự review theo gate ở §11 của kế hoạch. Mở PR `uiux/wp5` → `main`, merge, rồi build APK release đã ký.
3. Làm tiếp WP6 (Chat, Cài đặt, quyền dữ liệu), rồi WP7 (Asa nổi, renderer), rồi WP8 (nghiệm thu, gồm checklist thiết bị thật bị dồn lại ở §8).
4. Luôn giữ các ràng buộc ở §10: repo private, không Release, không secret, không Accessibility Service, v.v.

---

## 1. Tổng quan dự án và mục tiêu

- **AsaLife** là app Android, viết bằng Kotlin Multiplatform và Compose Multiplatform, ưu tiên Android. Đây là app bạn đồng hành Gen Z Việt Nam tên "Asa" (nhân vật Live2D hoặc sprite), gồm: việc nhỏ hằng ngày có thưởng xu, lịch tuần, báo thức thật (exact alarm có consent), cửa hàng, kho đồ, trang trí phòng, chat với Asa qua backend VPS (Ktor `:server`), TTS cục bộ, và bong bóng Asa nổi (overlay `SYSTEM_ALERT_WINDOW`).
- Package: `io.github.tavantuan24.asalife`. Toàn bộ UI bằng tiếng Việt, xưng hô "mình–bạn".
- **Mục tiêu của đợt UI/UX V2** (theo `docs/plans/UIUX_V2_PLAN.md`, khoảng 2.600 dòng, tiếng Việt):
  - Đại tu toàn bộ trải nghiệm theo hướng "soft modern, anime vừa phải", giữ nhận diện tím/hồng.
  - Font Be Vietnam Pro 400/500/600 đóng gói kèm OFL.
  - IA mới gồm 4 tab: Hôm nay, Việc nhỏ, Lịch, Góc Asa.
  - Người mới vào app trong dưới 60 giây, không bắt buộc hồ sơ.
  - Quyền chỉ xin khi có ý định dùng.
  - Khả năng tiếp cận: TalkBack, chữ 200%, vùng chạm 48dp, trạng thái chọn không chỉ dựa vào màu.
  - Không làm mất dữ liệu cũ, không tạo giao dịch lặp.
- Các quyết định của chủ dự án nằm trong `docs/plans/UIUX_V2_DECISIONS.md`. Chủ dự án đã **duyệt tất cả phương án được khuyến nghị** ở §9.2/§9.3 của master plan.
- Quy tắc sản phẩm không được đổi nằm ở master plan §8.5: giá, thưởng, quà 50 xu, thưởng ngày 30/20/50, ngân sách 100 xu mỗi ngày, ID vật phẩm, ledger, idempotency.

## 2. Tech stack và bản đồ repo

**Stack:**
- Kotlin Multiplatform và Compose Multiplatform. Gradle 9.6.1 qua wrapper, JDK 21.
- Room (schema hiện là **14**), Ktor server, Live2D Cubism SDK for Java 5-r.5.
- Test: Robolectric, Roborazzi (golden screenshots), JUnit.

**Module (`settings.gradle.kts`):**

| Module | Vai trò |
|---|---|
| `:shared` | Toàn bộ UI Compose, ViewModel, domain, data (Room), tài nguyên tiếng Việt. Source sets: `commonMain`, `commonTest`, `androidMain`, `androidHostTest`, `iosMain`, `composeResources`. |
| `:androidApp` | `MainActivity.kt`, `AsaLifeApplication.kt`, các adapter Android (`alarm/`, `overlay/`, `tts/`, `live2d/`, `nudge/`, `di/`), assets Live2D (`src/main/assets/live2d/{asa,hiyori}`). Toàn bộ UI test và Roborazzi nằm ở `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/` (51 mục). Golden nằm ở `androidApp/src/test/screenshots/` (493 file). |
| `:server` | Backend chat và diễn giải lịch bằng Ktor (`server/src/main/kotlin/.../`: `ChatRoutes.kt`, `LlmProvider.kt`, `ScheduleInterpret.kt`, `RateLimiter.kt`, `ServerConfig.kt`…). **Không deploy public.** |
| `:live2d-framework` | Cubism Java Framework (`third_party/live2d/`). Build **bắt buộc** có `third_party/live2d/CubismSdkForJava-5-r.5/Core/android/Live2DCubismCore.aar`. File này đã được commit trong repo. |
| `iosApp` | Khung iOS, không nằm trong phạm vi. |

**Gói chính.** Tất cả nằm dưới `shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/`:

| Tính năng | File và gói |
|---|---|
| Design system (WP1) | `app/theme/` (`AsaTheme.kt` gồm `AsaV2Theme` và theme gốc, `LegacyTheme.kt`, `Color.kt`, `Typography.kt`, `Shapes.kt`, `Dimensions.kt`, `Motion.kt`, `Wp3Layout.kt`, `Wp4Layout.kt`). Component ở `app/components/` (`AsaButtons.kt`, `AsaCard.kt`, `AsaChoiceChip.kt`, `AsaState.kt`, `AsaStatusMessage.kt`, `AsaWeekdayPicker.kt`, `TimeScreenScaffold.kt`). Font ở `third_party/fonts/be-vietnam-pro/` (OFL, SOURCE.md), notice ở `docs/THIRD_PARTY_NOTICES.md`. |
| Điều hướng (WP3) | `app/AppNavGraph.kt`, `app/Routes.kt`, `app/TabNavigation.kt`, `app/AsaBottomBar.kt`, `app/PlannerHost.kt`, `app/PlannerPreferences.kt`, `app/AsaCornerHost.kt`, `app/App.kt`, `app/AppContainer.kt`, `app/ChatOpenRequest.kt` |
| Onboarding và startup (WP2) | `feature/onboarding/` (`WelcomeScreen.kt`, `WelcomeViewModel.kt`, `WelcomeUiState.kt`, `StartupScreen.kt`, `StartupViewModel.kt`, `ProfileForm.kt`, `ProfileFormViewModel.kt`, `ProfileFields.kt`, `ReducedMotion.kt`) |
| Hôm nay (Home) | `feature/home/` (`HomeScreen.kt`, `HomeViewModel.kt`, `HomeSummary*.kt`, `AsaCharacterStage.kt`, `CharacterSlot.kt`, `ChatSheet.kt`, `ChatSheetInsets.kt`, `ChatFab.kt`, `DialogueBubble.kt`, `HomeOverflowMenu.kt`, `VietnameseDate.kt`…) |
| Việc nhỏ | `feature/quest/` (`QuestsScreen.kt`, `QuestRow.kt`, `QuestPresentation.kt`, `QuestProgressRing.kt`, `QuestsViewModel.kt`) |
| Lịch (WP4) | `feature/schedule/` (`ScheduleScreen.kt`, `ScheduleEditorScreen.kt`, `ScheduleLists.kt`, `SchedulePhraseSheet.kt`, `SchedulePreviewScreen.kt`, `ScheduleViewModel.kt`, `TalkBack.kt`…) và `domain/schedule/` |
| Báo thức (WP4) | `feature/alarm/` (`AlarmsScreen.kt`, `AlarmsViewModel.kt`, `AlarmEditScreen.kt`, `AlarmTimePicker.kt`, `AlarmRingingScreen.kt`, `AlarmCapabilityCard.kt`, `ExactAlarmConsentScreen.kt`, `FullScreenIntentConsentScreen.kt`, `AlarmsRoute.kt`). Phần Android ở `androidApp/.../alarm/`. Port ở `platform/AlarmScheduler.kt` và `platform/AlarmPermissionMonitor.kt`. |
| Góc Asa (WP5) | `app/AsaCornerHost.kt`, `feature/shop/` (`ShopScreen.kt`, `ShopViewModel.kt`, `ShopUiState.kt`), `feature/inventory/` (`InventoryScreen.kt`, `InventoryViewModel.kt`, `InventoryUiState.kt`), `feature/house/HouseScreen.kt`, `platform/CharacterRenderer.kt` (`resolveHomeCharacter`), `data/local/ShopSeeds.kt` |
| Chat (WP6) | `feature/chat/` (`ChatScreen.kt`, `ChatViewModel.kt`, `ChatPanelState.kt`), `feature/home/ChatSheet.kt`, `data/remote/` (`BackendChatGateway.kt`, `ChatHttp.kt`, `ChatWire.kt`, `RepositoryChatContextLoader.kt`, `ScheduleInterpreter.kt`), `platform/CompanionChatGateway.kt`, `platform/SpeechEngine.kt`, `data/repository/RoomChatHistoryStore.kt`. TTS Android ở `androidApp/.../tts/`. |
| Cài đặt (WP6) | `feature/settings/SettingsScreen.kt`, `feature/nudge/NudgeSettingsController.kt`, `data/repository/RoomSettingsRepository.kt`, `RoomNudgeRepository.kt` |
| Overlay (WP7) | `feature/overlay/` (`FloatingAsaBubble.kt`, `FloatingAsaSettingsSection.kt`, `FloatingAsaViewModel.kt`, `OverlayConsentScreen.kt`, `QuickActionsPanel.kt`), `platform/OverlayController.kt`, `platform/OverlayPermissionMonitor.kt`. Phần Android ở `androidApp/.../overlay/`. |
| Live2D (WP7) | `platform/Live2DModelRegistry.kt`, `platform/Live2DFrameClock.kt`, `platform/CharacterRenderer.kt`, `androidApp/src/main/kotlin/.../live2d/` và `androidApp/src/main/java/.../live2d/` |
| Dữ liệu | `data/local/` (`AsaLifeDatabase.kt`, `migration/`, `dao/`, `entity/`, `SeedData.kt`, `ShopSeeds.kt`, `QuestSeeds.kt`…), `data/repository/Room*Repository.kt`, `domain/` (`model`, `usecase`, `repository`, `time`…) |
| Còn placeholder | `feature/placeholder/PlaceholderScreen.kt` và `feature/detail/DetailScreen.kt`. WP8 yêu cầu luồng chính không còn dẫn tới placeholder. |

**Script (`scripts/`):** `verify.sh`, `required-tests.txt` (704 dòng `Class|method` bắt buộc), `check-apk-contents.py`, `asset-whitelist.txt`, `apk-ignore-assets.txt`, `sync-assets.{sh,py}`.
**CI:** `.github/workflows/android.yml` (job `verify`).

## 3. Build, test, golden, APK

### 3.1 Môi trường (box cũ)

- JDK 21 ở `~/.local/opt/jdk21`, Android SDK ở `~/android-sdk` (`local.properties` có `sdk.dir`). `verify.sh` tự dò hai đường dẫn này khi `JAVA_HOME`/`ANDROID_HOME` sai hoặc trống.
- **Không có emulator, không có KVM.** Vì vậy mọi gate thiết bị thật đều đang treo (xem §8).
- Thời gian chạy: `verify.sh` mất khoảng 10–60 phút. Một bản build release mất vài phút.

### 3.2 Kiểm chứng

```bash
bash scripts/verify.sh
```

- Bước 1 chạy `./gradlew --no-daemon build :server:test :androidApp:assembleDebug :androidApp:assembleRelease :androidApp:checkApkContents :androidApp:checkApkContentsRelease`.
- Sau đó chạy riêng test host của `shared` (`:shared:testAndroidHostTest`) và `androidApp` (`:androidApp:testDebugUnitTest`) cho **3 múi giờ**: `UTC`, `Asia/Saigon`, `America/Los_Angeles`, qua `-PtestTz=<zone>`.
- Kiểm tra số test và danh sách test bắt buộc (`scripts/required-tests.txt`, cùng `REQUIRED_SHARED`, `REQUIRED_APP`, `COMMON_CLASSES` trong `verify.sh`).
- Bằng chứng nằm ở `build/verification/{UTC,Asia_Saigon,America_Los_Angeles}/` và `build/verification/build/`.
- **Ngưỡng test hiện tại** (`scripts/verify.sh` dòng 308–311): **shared ≥ 437, androidApp ≥ 289** cho mỗi múi giờ, với 0 failure, 0 error, 0 skip. Lần verify cuối của WP4 (`verify_r3.log`) ra đúng 437/289 ở cả 3 múi. **Không được hạ ngưỡng.** Mỗi WP phải nâng ngưỡng theo số test thật. Theo kế hoạch WP5 §9.4, mục tiêu là ≥ 459/318.

Lịch sử số test (mỗi múi giờ):

| WP | shared | app |
|---|---|---|
| WP1 | 332 | 191 |
| WP2 | 363 | 216 |
| WP3 | 391 | 261 |
| WP4 | 437 | 289 |

### 3.3 Golden Roborazzi

```bash
# Ghi lại golden (chỉ chạy khi chủ động cập nhật, KHÔNG bao giờ dùng trong verify hay CI)
./gradlew --no-daemon :androidApp:testDebugUnitTest -PtestTz=UTC -Proborazzi.test.record=true --rerun-tasks
# So sánh lại
./gradlew --no-daemon :shared:testAndroidHostTest :androidApp:testDebugUnitTest -PtestTz=UTC --rerun-tasks
```

- Lệnh record chạy **toàn bộ** test của app. Sau khi chạy, xem `git status` và **revert mọi PNG thay đổi ngoài phạm vi**.
- Mở từng PNG mới hoặc đã đổi để kiểm tra bằng mắt: dấu tiếng Việt, 360/411dp, sáng/tối, chữ 200%, CTA không bị cắt.
- Không nới tolerance để che sai lệch.
- Viewport chuẩn: 360×640, 393×851, 411×891dp. Fixture cao kiểu cũ vẫn giữ, nhưng không được là bằng chứng duy nhất.

### 3.4 APK release đã ký

- `androidApp/build.gradle.kts` (dòng 110–132) chỉ cấu hình ký release khi có `key.properties` ở thư mục gốc repo. File này cần các khóa `storeFile`, `storePassword`, `keyAlias`, `keyPassword`.
- Keystore và file thuộc tính gốc nằm **ngoài repo**, ở `/workspace/backups/asalife-v1/keys/` (`asalife-release.jks`, `key.properties`) trên box cũ. **Không in, không commit nội dung hai file này.**
- Quy trình mà `run/orchestrate.sh` đã dùng, viết lại ở dạng mô tả:

```bash
mkdir -p keys-tmp && cp /workspace/backups/asalife-v1/keys/asalife-release.jks keys-tmp/
sed 's#^storeFile=.*#storeFile=keys-tmp/asalife-release.jks#' /workspace/backups/asalife-v1/keys/key.properties > key.properties
./gradlew --no-daemon :androidApp:assembleRelease
rm -f key.properties; rm -rf keys-tmp            # BẮT BUỘC xóa sau khi build
$ANDROID_HOME/build-tools/37.0.0/apksigner verify --print-certs androidApp/build/outputs/apk/release/*.apk
```

- `key.properties` đã được gitignore. Dù vậy vẫn phải xóa nó và `keys-tmp/` sau mỗi lần build.
- Chứng chỉ ký mong đợi: `CN=AsaLife, O=TaVanTuan24, C=VN`, SHA-256 cert `5c39d0393a9068a0204a888092b793e7e91c92cd894f4b103f5995e1cbf09ae8`.
- APK khoảng 26MB. Nếu cần gửi cho chủ dự án, tải lên Google Drive rồi gửi link (file trên 25MB không gửi kèm được).

## 4. Bảng trạng thái theo WP

| WP | Phạm vi | Nhánh | PR | Merge commit (UTC+7) | Gate: các vòng và kết luận | Test (shared/app) | APK |
|---|---|---|---|---|---|---|---|
| WP1 | Hệ thống thiết kế: token, typography Be Vietnam Pro, component, contrast test | `uiux/wp1` (plan `1d80473`, head `d2f6ddf`) | [#20](https://github.com/TaVanTuan24/asalifeV2/pull/20) | `d26009d4f087e8c15ce4bef955ce9069e1510027` (2026-11-09 17:08) | `gate_r0env` NO-GO: verify đỏ do JAVA_HOME, lỗi môi trường, không tính là vòng. `gate_r0` **GO-WITH-NOTES** | 332/191 | `dist/wp1/asalife-uiux-wp1-release.apk`, SHA-256 `fd5291fe97340dc9b5e52edc2b8fa7bb15c904a0c956a5d50522fc95e1158151`, Drive: không có ghi chép |
| WP2 | Onboarding, startup, bỏ cổng hồ sơ, dữ liệu cũ Room 12 | `uiux/wp2` (plan `ff64cd1`, head `3b1048f`) | [#23](https://github.com/TaVanTuan24/asalifeV2/pull/23) | `4b2b122aaabbc8069e0b8a52a158ac7c15236861` (2026-11-10 17:50) | r0 NO-GO (verify đỏ), r1 NO-GO (verify đỏ), r2 NO-GO, r3 NO-GO (verify đỏ, thiếu tag `home_menu`), r4 NO-GO (P1 mất dữ liệu hồ sơ và P1 thiết bị), r5 **GO-WITH-NOTES**. Có 5 vòng sửa, được chủ dự án cho thêm vòng 4 và 5. | 363/216 | `dist/wp2/asalife-uiux-wp2-release.apk`, SHA-256 `ddfc04d5774a8a5353885ea06c23abdd84988038c261c76bc1fcaf026ac8ef6f`, [Drive](https://drive.google.com/file/d/1ysQ3v9Pt5r4T663kINOOu3O8lcFSPpbQ/view?usp=drivesdk) |
| WP3 | Điều hướng 4 tab, Hôm nay, Việc nhỏ, ánh xạ route cũ | `uiux/wp3` (plan `28de0e0`, head `a3b8802`) | [#24](https://github.com/TaVanTuan24/asalifeV2/pull/24) | `432c94bf5f810a74f2d542822f44efc0475cbb48` (2026-11-11 19:02) | r0 NO-GO, r1 NO-GO, r2 NO-GO (P1 sheet lịch vô hình, Back bỏ qua sheet), r3 **GO-WITH-NOTES** | 391/261 | `dist/wp3/asalife-uiux-wp3-release.apk`, SHA-256 `cce130fb4bc0483f06c3eb4101307981ca9dfb0477fd59040d39739b68106a25`, [Drive](https://drive.google.com/file/d/1ALlhEfLZZFH0lLWTeZIngfh9zw_N58Ow/view?usp=drivesdk) |
| WP4 | Lịch (ngày/tuần, trình sửa, nhập bằng câu, xem trước), báo thức (bộ chọn giờ, consent exact và full-screen, màn reo) | `uiux/wp4` (plan `4ddb673`, head `081c39c`) | [#26](https://github.com/TaVanTuan24/asalifeV2/pull/26) | `0b98ef21e50c7805bb0743510e42d66acd604ea0` (2026-11-12 11:19) | r0 NO-GO, r1 NO-GO (P1 lưu muộn ghi đè bản nháp, P1 golden chấp nhận nút bị cắt), r2 NO-GO (verify đỏ: `Wp4AlarmUiTest.rowSwitch_doesNotOpenEditor_andStateIsNotColorOnly`), r3 **GO-WITH-NOTES** | 437/289 | `dist/wp4/asalife-uiux-wp4-release.apk`, SHA-256 `8bf176d317ef9bf9d7b3cc0e7be803a1530b6ad0f47d22394989e833f1bd0c3d`, [Drive](https://drive.google.com/file/d/1qUIdq9nEFp2Wi156gkZTQ3zkRbExPddf/view?usp=drivesdk) |
| WP5 | Góc Asa: mua và dùng đồ | `uiux/wp5` (đã push, plan `38908ac`) | chưa có | — | chưa gate | — | — |
| WP6 | Chat, Cài đặt, quyền dữ liệu | chưa tạo | — | — | — | — | — |
| WP7 | Asa nổi và renderer | chưa tạo | — | — | — | — | — |
| WP8 | Tích hợp và nghiệm thu | chưa tạo | — | — | — | — | — |

Ghi chú cho bảng trên:
- Các đường dẫn `dist/` và log nằm trong `/workspace/asalifeV2-notes/` trên box cũ, **không nằm trong repo**.
- Cả 4 APK đều là bản release, ký bằng cùng một chứng chỉ (§3.4).
- CI trên các PR #23, #24 và #26 đỏ chỉ vì GitHub billing: job không chạy được. Chủ dự án cho phép bỏ qua (§9).
- Trên GitHub còn các PR mở **không thuộc đợt UI/UX**: #21 và #22 (giọng Ami offline/ONNX), #25 (`asa/v10-hair-drape`). Đừng merge hay đóng chúng nếu chủ dự án không yêu cầu.

## 5. Các mục P2/P3 còn treo theo từng WP

Nguồn là output gate cuối của mỗi WP (`/workspace/asalifeV2-notes/run/wpN/gate_rN.out`). Trạng thái được kiểm nhanh trên `main` tại `0b98ef2`.
- "**MỞ**": đã kiểm và lỗi vẫn còn.
- "**MỞ (chưa xác minh)**": chưa có commit nào nhắm vào mục đó, nhưng chưa kiểm sâu.

### WP1 (gate `wp1/gate_r0.out`)
1. **P2, MỞ.** `scripts/verify.sh:10`: fallback JDK bị bỏ qua khi `JAVA_HOME` trống mà `/bin/java` tồn tại. Cách sửa: kiểm riêng trường hợp JAVA_HOME trống hoặc chưa đặt.
2. **P2, MỞ.** `shared/src/commonTest/kotlin/io/github/tavantuan24/asalife/app/theme/AsaColorContrastTest.kt` (khoảng dòng 232–234): dùng reflection JVM (`::class.java.getMethod`) trong `commonTest`, sẽ chặn compile native test.
3. **P2, MỞ (chưa xác minh).** `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/AsaComponentsUiTest.kt:325,359`: assertion "giữ bản nháp" so với một hằng số. Test thứ tự đọc chỉ kiểm sự có mặt.
4. **P2, MỞ.** Thiếu bằng chứng kích thước APK trước/sau (`docs/plans/UIUX_WP1_PLAN.md:480`). Xem gợi ý đo ở §8.
5. **P2, dồn sang WP8.** Kiểm TalkBack và chữ 200% trên máy thật cho bộ lọc kho đồ (`UIUX_WP1_PLAN.md:717`).
6. **P3, MỞ.** `docs/THIRD_PARTY_NOTICES.md:22`: link OFL đang trỏ `third_party/fonts/be-vietnam-pro/OFL.txt`, trong khi gate đề nghị `../third_party/fonts/be-vietnam-pro/OFL.txt`.

### WP2 (gate `wp2/gate_r5.out`)
1. **P2, MỞ (chưa xác minh).** `shared/.../feature/onboarding/ProfileFormViewModel.kt:86`: nếu tải lần đầu và observe dự phòng đều lỗi, `baselineReady` giữ false và mọi control bị khóa. Cần thêm trạng thái lỗi và nút thử lại.
2. **P2, MỞ (chưa xác minh).** `androidApp/src/test/.../OnboardingNavigationTest.kt:142`: thiếu test cho trường hợp yêu cầu chat đến sớm, trong lúc còn ở màn chào.
3. **P2, MỞ (chưa xác minh).** `androidApp/src/test/.../Wp2WelcomeGoldenTest.kt:143`: kiểm tra hình học IME dùng toàn viewport. Cần assert các nút nằm trên ranh giới IME.
4. **P2, dồn sang WP8.** Bằng chứng thiết bị, xem `docs/KNOWN_ISSUES.md:5` và §8.
5. **P3, MỞ.** `androidApp/src/test/kotlin/io/github/tavantuan24/asalife/fixtures/WelcomePrivacyProbes.kt`: thừa dòng trống ở cuối file (`git diff --check`).

### WP3 (gate `wp3/gate_r3.out`)
1. **P2, MỞ (chưa xác minh).** `shared/.../feature/home/HomeScreen.kt:478`: hoàn thành việc gợi ý bị thông báo hai lần (vùng kết quả và bong bóng thoại của Asa).
2. **P2, MỞ.** `shared/.../feature/quest/QuestRow.kt:68`: dòng đã xong dùng màu primary hoặc chữ thường, trong khi kế hoạch và test contrast dùng bảng màu success. Trong file không có tham chiếu `success` nào.
3. **P2, MỞ (chưa xác minh).** `androidApp/src/test/.../Wp3NavigationUiTest.kt:181`: test khôi phục chỉ phủ Shop qua activity recreation. Cần test saved-state với owner và ViewModel mới, cùng assert cuộn thật.
4. **P2, dồn sang WP8.** Kiểm thiết bị theo `docs/KNOWN_ISSUES.md:20`.

### WP4 (gate `wp4/gate_r3.out`)
1. **P2, MỞ.** `shared/.../app/AppNavGraph.kt:781`: rời Planner có thể hủy lần ghi lựa chọn mục (section preference) đang chờ, làm lựa chọn cũ quay lại. Cách sửa: chuyển phần lưu vào ViewModel theo entry, kèm test điều hướng trong lúc ghi bị giữ.
2. **P2, MỞ.** `shared/.../feature/alarm/AlarmsViewModel.kt:218`:
   - Khi process bị khôi phục, cờ "vừa quay về từ Cài đặt" bị mất.
   - `declineFullScreen()` không lưu chuyển trạng thái sang LIST, nên consent đã từ chối có thể hiện lại.
   - Cách sửa: lưu cả hai chuyển trạng thái, test dựng lại từ saved state.
3. **P2, MỞ.** `shared/.../feature/schedule/SchedulePreviewScreen.kt:58`: giờ nhập dở được giữ khi đổi mục hoặc recreate, nhưng trạng thái invalid thì không. Nút Lưu có thể bật và gửi giờ hợp lệ cũ. Tính lại validation từ dữ liệu thô. Hiện mức phơi nhiễm thấp vì nhập bằng câu đang tắt ở production.
4. **P2, MỞ.**
   - `androidApp/src/test/.../fixtures/Wp4Fixtures.kt:76`: screenshot thiếu thanh chọn mục của Planner.
   - `androidApp/src/test/.../Wp4HostSupport.kt:129` chưa chứng minh phần tử hiển thị trong vùng nội dung.
   - Cần render host thật, so bound bị cắt với bound không cắt, kiểm chữ tràn, và thêm biến thể IME cho trình sửa lịch ở 411dp.
5. **P2, dồn sang WP8.** Kiểm thiết bị theo `docs/KNOWN_ISSUES.md:37`. Gate thiết bị báo thức đang ở **PENDING / NO-GO**.

> Gợi ý: gom các P2 "MỞ" này vào WP8 (mục "Ma trận ảnh / nâng cấp dữ liệu") hoặc sửa kèm khi WP liên quan chạm cùng file. Ví dụ: WP6 chạm Settings và chat, WP7 chạm overlay. Không cần mở PR riêng.

## 6. WP5: Góc Asa, mua và dùng đồ (bước tiếp theo)

- **Kế hoạch:** `docs/plans/UIUX_WP5_PLAN.md` (770 dòng). gpt-6.1-sol viết lúc 11:19–11:34 ngày 2026-11-12 trên nền `0b98ef2`. Commit `38908ac` trên `uiux/wp5`, đã push.
- **Trạng thái code:** chưa có thay đổi nào. Phiên impl khởi động lúc khoảng 11:34 và bị dừng lúc 11:45, trước khi kịp sửa gì. Worktree sạch.
- **Tóm tắt kế hoạch:**
  - Thay thân `app/AsaCornerHost.kt` bằng một host WP5 thống nhất, opt-in `AsaV2Theme` **chỉ ở đích Corner**. Không đổi theme gốc.
  - Thứ tự trên màn: tiêu đề "Góc Asa", số dư `Số dư: 80 xu`, preview phòng thu gọn được, chọn mục **Đồ của mình / Cửa hàng**, danh mục **Tất cả · Trang phục · Đồ ăn · Trang trí** (Trang phục gồm cả mũ và kính), thông báo thao tác, danh sách.
  - Toàn bộ là **một `LazyColumn`**. Bỏ `height(340.dp * rows)` trong `ShopScreen.kt`.
  - Xem chi tiết món bằng **modal sheet** trước khi mua: `Mua · 80 xu`, số dư hiện có, số dư sau khi mua, số xu còn thiếu kèm link "Xem việc nhỏ". Không mua thẳng bằng nút cộng.
  - Ma trận trạng thái giao dịch (§3.2 của kế hoạch): đang mua, chưa xác nhận kèm nút "Thử lại" giữ nguyên operation ID, đã mua, đã có, bị từ chối. Khóa thao tác chéo giữa hai mục khi còn giao dịch chưa rõ. Đồ ăn chỉ giảm số lượng một lần.
  - Nút hành động: `Mặc`, `Đeo`, `Mời Asa ăn`, `Đặt trong phòng`. Nhãn slot phòng giữ đúng 5 slot `LAMP`/`VASE`/`NOTEBOOK`/`PILLOW`/`TEDDY`.
  - Live2D chỉ hỗ trợ trang phục gốc không phụ kiện. Đồ mặc khác hiển thị bằng sprite, với lời giải thích hiện *trước* khi áp dụng. Thêm predicate năng lực vào `resolveHomeCharacter` trong `platform/CharacterRenderer.kt`. Home chọn nhánh theo trang bị. **Không ghi đè `characterRenderMode` đã lưu.**
  - Room giữ schema 14, không migration. Giá, ID và phần thưởng giữ nguyên.
  - Test: thêm 22 test shared và 29 test app. Ngưỡng mới ≥ **459/318**. Bổ sung `scripts/required-tests.txt`. Có 8 golden mới `wp5_*`. **Đúng 17 golden cũ** được ghi lại (danh sách ở §9.2 của kế hoạch). Mọi PNG khác thay đổi đều phải revert.
- **Các bước cụ thể** (§13 của kế hoạch):
  1. Chạy verify baseline và đo APK.
  2. Thêm projection thuần và chính sách trang bị.
  3. Thêm state giao dịch có kiểu.
  4. Tạo component và tích hợp Corner trong cùng một bước.
  5. Nối renderer của Home và các vòng item loop.
  6. Thêm golden.
  7. Nâng ngưỡng test và cập nhật tài liệu (README, `KNOWN_ISSUES.md` thêm mục "Pending device checks (WP5)").
  8. Tự review theo §10–11 rồi mở PR.
- **Gate:** chạy "kiếm xu → mua → dùng → về Home" cho trang phục/phụ kiện, đồ ăn và trang trí. Gate thiết bị được miễn và dồn sang WP8 (xem §9).

## 7. Phạm vi WP6–WP8 (từ `UIUX_V2_PLAN.md` §7.10–7.12)

Đặc tả màn chi tiết nằm ở master plan §6.22–6.30. Nên đọc kỹ trước khi viết kế hoạch cho từng WP. Ma trận screenshot ở §7.13 và ma trận thiết bị ở §7.14.

### WP6: Chat, Cài đặt và quyền dữ liệu (phụ thuộc WP3, phối hợp với WP4)
- **Phạm vi:**
  - Header trạng thái chat, gợi ý câu bắt đầu, composer và hành vi soạn tiếp.
  - Consent trực tuyến, phạm vi ngữ cảnh gửi đi, xóa lịch sử với phản hồi đúng phạm vi.
  - Nhóm lại Cài đặt, hồ sơ tùy chọn, lời nhắn Asa.
- **Acceptance:**
  - Mở chat không tự gửi dữ liệu. Ngoại tuyến không đòi đồng ý gửi máy chủ. Consent chỉ hiện khi chọn khả năng trực tuyến.
  - Câu gợi ý không tự gửi. Retry không nhân đôi tin nhắn. Cho soạn tiếp trong lúc chờ, nhưng không tạo lần gửi đồng thời.
  - Đóng sheet thì dừng giọng đọc. TTS tự đọc mặc định tắt với người mới.
  - Xóa remote thất bại thì không báo đã xóa hết.
  - Hồ sơ thiếu không tạo cổng chặn. Không còn placeholder trong Cài đặt. Lời nhắn mặc định tắt với người mới.
  - **Không có ô nhập API key.** Consent lịch và chat có phạm vi đúng.
  - Có test bàn phím và sheet ngắn/đầy.
  - Roborazzi gồm sáng/tối, chữ lớn, empty, waiting, offline, lỗi. `verify.sh` xanh.
- **Gate vận hành:** chat và nhập lịch trực tuyến chỉ bật khi auth/TLS và cấu hình máy chủ đạt yêu cầu. **Không tự triển khai public server.** Bản ngoại tuyến phải hoàn chỉnh.

### WP7: Asa nổi và renderer (phụ thuộc WP4–WP6)
- **P0:**
  - Consent overlay rõ ràng, trạng thái quyền đúng.
  - Panel nhóm 5 hành động, giữ khả năng tắt ngay.
  - Kiểm tra render của Home, fallback và chế độ giảm chuyển động.
- **P1:** preview kích thước bubble, cảm giác kéo và neo trong vùng an toàn, làm dịu phòng tối, tinh chỉnh kích thước nhân vật sau device QA.
- **Acceptance:**
  - **Không dùng Accessibility Service.** Overlay chỉ qua `SYSTEM_ALERT_WINDOW` và consent.
  - Chưa cấp quyền thì không hiện công tắc bật giả. Thu hồi quyền thì UI về đúng trạng thái.
  - Đủ 5 chức năng hiện có. "Ẩn" và "Tắt" được giải thích đúng state machine.
  - Vùng ngoài bubble không chặn thao tác của app khác. Bubble không ra khỏi vùng an toàn khi xoay máy.
  - Không tự chạy lại sau reboot trái với chính sách hiện tại. Không đưa Live2D vào bubble.
  - Renderer dừng việc thừa khi rời Home. Lỗi GL thì về sprite. Giảm chuyển động vẫn giữ phản hồi.
  - Roborazzi phủ consent, panel, kích thước và trạng thái. `verify.sh` xanh.
- **Gate:** ít nhất một máy Android gần chuẩn và một máy OEM hạn chế chạy nền mạnh. Đang được miễn và dồn sang WP8.

### WP8: Kiểm tra tích hợp và nghiệm thu (phụ thuộc WP1–WP7)
- **Phạm vi:** ma trận ảnh, nâng cấp dữ liệu, kiểm tra thiết bị, thử với người dùng mục tiêu (đề xuất 8 người, §7.15), cập nhật tài liệu IA và hành vi mới.
- **Acceptance:**
  - First-run dưới 60 giây. Các quyết định ở master plan §9 được ghi rõ.
  - Luồng chính không còn placeholder. Không còn copy sai về offline/online.
  - Nâng cấp giữ nguyên xu, đồ, báo thức và lịch. Cài mới không nhận quà lặp. Không nhắc onboarding lại chỉ vì thiếu hồ sơ.
  - Từ chối quyền thì app vẫn dùng được. Chữ 200% không mất thao tác chính. TalkBack hoàn thành được các tác vụ chính.
  - Device QA có kết quả và hạn chế cụ thể.
  - Roborazzi được duyệt bằng mắt, không cập nhật hàng loạt mù.
  - README và tài liệu điều hướng không còn mô tả cũ quan trọng. `verify.sh` xanh. **Không tạo GitHub Release.**
- **Gate cuối:** chấp nhận giao diện và hành vi theo bằng chứng. Phần trực tuyến chưa đạt điều kiện vẫn giữ tắt.

## 8. Checklist thiết bị thật bị dồn sang WP8

Chủ dự án đã miễn yêu cầu bằng chứng thiết bị thật cho gate WP2–WP7, vì box không có emulator hay thiết bị, và **dồn toàn bộ sang WP8**. Mỗi mục cần ghi model, API level, ngày, kết quả và hạn chế vào `docs/KNOWN_ISSUES.md`. Không bịa kết quả.

**WP1:**
- [ ] Bộ lọc kho đồ với TalkBack và chữ 200%.
- [ ] Đo kích thước APK debug/release so với `main` trước WP1 và giải thích nếu tăng quá 0,5 MiB.

**WP2** (`KNOWN_ISSUES.md` §WP2):
- [ ] Cài mới đi qua màn chào rồi tới Home, nhận đúng 1 quà, không tự chèn giới tính, tuổi hay nghề.
- [ ] Nâng cấp từ DB Room 12 vào thẳng Home, kể cả bản cài chưa xong wizard cũ.
- [ ] IME tiếng Việt và nút Back hệ thống ở màn chào và trình sửa hồ sơ tùy chọn.
- [ ] Cỡ chữ hệ thống 200%.
- [ ] TalkBack: thứ tự đọc và các hành động.
- [ ] Animator duration scale 0.
- [ ] Khôi phục process khi task vẫn được giữ.
- [ ] Vào thẳng màn báo thức đang reo khi màn chào chưa xong.

**WP3** (`KNOWN_ISSUES.md` §WP3):
- [ ] Bài thử không hướng dẫn: mở app, tìm báo thức, quay lại, hoàn thành một việc. Ghi số lần chạm và chỗ lưỡng lự.
- [ ] Back hệ thống, kể cả khi sheet lịch đang mở.
- [ ] Khôi phục tab và vị trí cuộn, kể cả sau khi khôi phục process.
- [ ] Vào từ bubble báo thức và nhiệm vụ. Nháp chat mở từ thông báo.
- [ ] Xoay máy, mở/đóng sheet lịch, chữ 200%.
- [ ] TalkBack.
- [ ] Animator scale 0.
- [ ] Sprite và Live2D thật: chân, tỉ lệ, vòng đời.

**WP4** (`KNOWN_ISSUES.md` §WP4, hiện **PENDING / NO-GO**):
- [ ] Màn khóa trong 4 tổ hợp: exact alarm được cho phép/bị từ chối, full-screen intent được cho phép/bị thu hồi. Chuông, thông báo, âm thanh và nút dừng phải thật. Nhãn riêng tư hiển thị chung chung khi máy đang khóa.
- [ ] Doze và trường hợp tắt thông báo. Dismiss và snooze vẫn hoạt động.
- [ ] Reboot, kể cả trước lần mở khóa đầu: Direct Boot đặt lại báo thức, UI chung chung khi khóa, dữ liệu và thưởng sau khi mở khóa đúng.
- [ ] Thu hồi quyền exact rồi quay lại từ Cài đặt: cảnh báo cập nhật theo trạng thái mới, các dòng báo thức vẫn còn.
- [ ] 3 lần báo lại, dismiss, timeout (quy tắc 5 phút / 3 lần snooze / 10 phút), không thưởng lặp.
- [ ] TalkBack, 200%, IME, dọc và ngang thấp: sửa lịch tay, từ chối consent báo thức, dừng chuông.

**WP5** (theo kế hoạch §11):
- [ ] Ba vòng item loop (đồ mặc, đồ ăn, trang trí) trên máy thật.
- [ ] Chạm nhanh liên tục.
- [ ] Recreate process.
- [ ] Chế độ máy bay.
- [ ] Chữ 200%.
- [ ] TalkBack: focus, đọc, đóng sheet.
- [ ] Giảm chuyển động.
- [ ] Home chuyển sang sprite khi bật Live2D mà đang mặc đồ không hỗ trợ.
- [ ] Khởi động và fallback của renderer native.

**WP6 và WP7** (master plan §7.14):
- [ ] Chat: mất mạng, TTS thiếu giọng, đóng sheet khi đang đọc, bàn phím.
- [ ] Overlay: cấp quyền, kéo, ẩn, tắt, OEM chặn pin.
- [ ] Live2D: khởi tạo, chạm, rời Home, mở chat, xoay máy.

**WP8:**
- [ ] Bài thử với 8 người dùng (§7.15).
- [ ] Ma trận thiết bị đầy đủ (§7.14).

## 9. Vấn đề đã biết và rủi ro

- **CI GitHub Actions luôn đỏ vì billing.**
  - Job `verify` không khởi động được vì tài khoản hết spending limit. Ví dụ: run `42801452619` trên PR #23.
  - Chủ dự án cần tự xử lý billing. Trong lúc đó chủ dự án cho phép **bỏ qua CI đỏ chỉ do billing** và merge dựa trên `verify.sh` chạy cục bộ.
  - Nếu CI chạy được mà đỏ thật, đó là lỗi cần sửa.
- **Không có thiết bị hay emulator.** Một emulator `pixel_api36` từng thử chạy nhưng adb báo offline. Mọi kết luận về thiết bị phải để "PENDING".
- **Lỗi môi trường JDK.** tmux hoặc shell kế thừa `JAVA_HOME` sai làm `verify.sh` đỏ (WP1). Cần đặt `JAVA_HOME=~/.local/opt/jdk21` trước khi chạy (xem thêm P2 WP1 #1).
- **Golden có điểm cần chú ý:**
  - Lệnh record chạy toàn bộ suite nên dễ ghi đè PNG ngoài phạm vi. Luôn kiểm `git status` sau khi record.
  - Fixture cao kiểu cũ có thể che mất CTA bị cắt. WP4 phải thêm kiểm tra phần tử nằm trọn trong viewport nội dung.
  - Đổi theme cục bộ (`AsaV2Theme`) làm đổi font trên golden cũ. WP5 dự kiến đúng 17 file đổi.
- **Test UI dễ hỏng do thời điểm.** Ví dụ thiếu tag `home_menu` ở `WelcomeUiTest` (WP2 r3, sửa ở r4), hay test bấm khi nút chưa enabled (WP4: commit `836b370` thêm chờ nút "thêm báo thức" enabled). Hãy dùng `waitUntil` hoặc `waitForTag` theo trạng thái, không dùng sleep.
- **Đua dữ liệu khi lưu bất đồng bộ.** Đây là nguồn P1 thường gặp nhất (WP2: mất hồ sơ; WP4: lưu muộn ghi đè bản nháp). Mỗi thao tác lưu phải gắn với ID bản nháp hoặc operation, và phải có test "held writer".
- **Lỗi 429 của model (khi chạy qua proxy).** Pipeline cũ tự retry sau 5 phút. Không áp dụng nếu Claude chạy trực tiếp.
- `verify.sh` khá chậm (10–60 phút). Khi sửa nên chạy test có mục tiêu trước, cuối cùng mới chạy verify đầy đủ.

## 10. Quyết định và ràng buộc của chủ dự án (bắt buộc giữ)

1. Repo `TaVanTuan24/asalifeV2` phải luôn **private**. Không public deploy, kể cả `:server`.
2. **Không tạo GitHub Release** khi chưa có chủ dự án duyệt.
3. **Không đưa secret, keystore hay `key.properties` vào git.** Keystore nằm ngoài repo, và sau mỗi lần build phải xóa `key.properties` cùng `keys-tmp/`. Không in mật khẩu hay token ra log.
4. **Không có API key trong APK hay repo.** Không có ô nhập API key trong app.
5. **Không dùng Accessibility Service.**
6. Overlay (`SYSTEM_ALERT_WINDOW`) và exact alarm (`SCHEDULE_EXACT_ALARM`, không dùng `USE_EXACT_ALARM`) bắt buộc có **consent và đường fallback**.
7. UI tiếng Việt. Giữ package `io.github.tavantuan24.asalife`.
8. Không force-push, không rewrite lịch sử đã push. Không mua bán, không đăng ký tài khoản, không xóa dữ liệu người dùng.
9. **Bằng chứng thiết bị thật** được miễn cho gate WP2–WP7 và **bắt buộc làm ở WP8** (§8). Các tiêu chí khác (contrast, test, P1 an toàn dữ liệu) vẫn áp dụng đầy đủ. Nếu chỉ còn P2/P3 hoặc mục được miễn thì kết luận gate là GO-WITH-NOTES.
10. CI đỏ **chỉ vì billing** thì bỏ qua và vẫn merge. Không cần chờ CI xanh.
11. Mỗi gate tối đa **3 vòng sửa**. Muốn thêm vòng phải hỏi chủ dự án (WP2 được tới 5 vòng).
12. Không hạ ngưỡng test. Không ghi golden hàng loạt mà không xem.
13. Không đổi quy tắc sản phẩm ở master plan §8.5 (giá, thưởng, ID, ledger, idempotency).
14. Mỗi WP có một nhánh `uiux/wpN`, một PR vào `main` và merge kiểu merge commit (`gh pr merge --merge`). Sau merge, build APK release đã ký và gửi chủ dự án link tải (Drive), SHA-256 và danh sách P2.
15. Báo cáo cho chủ dự án viết bằng tiếng Việt, nêu điểm chưa rõ ngay từ đầu. Giờ ghi theo UTC+7.

## 11. Quy trình đã dùng (đề xuất giữ nguyên cho Claude)

Pipeline cũ nằm ở `/workspace/asalifeV2-notes/run/`: `orchestrate.sh`, `wp.sh`, mẫu prompt trong `prompts/{plan,impl,fix,gate}.md`, log sự kiện trong `STATE.md`. Lập kế hoạch và gate dùng gpt-6.1-sol mức xhigh, code dùng grok-4.7 mức high, mỗi phiên chạy trong một tmux riêng. Các bước của mỗi WP:

1. **Plan.** Tạo nhánh `uiux/wpN` từ `main` mới nhất. Viết `docs/plans/UIUX_WPN_PLAN.md` gồm:
   - Phạm vi trong và ngoài.
   - File và API cụ thể, token sáng/tối.
   - Tài nguyên và chênh lệch kích thước.
   - Cách migrate golden và danh sách golden dự kiến đổi.
   - Test (tên, fixture 360/411, sáng/tối, 200%).
   - Checklist acceptance ánh xạ với master plan.
   - Gate cho reviewer, rủi ro, các bước commit nhỏ.

   Commit `docs: UI/UX WPN detailed plan`.
2. **Impl.** Làm đúng kế hoạch bằng các commit nhỏ, đặt message theo conventional commits. Ghi golden và xem từng file. Nâng ngưỡng test và cập nhật `required-tests.txt`. Cập nhật `docs/KNOWN_ISSUES.md` với mục "Pending device checks (WPN)".
3. **Verify.** `bash scripts/verify.sh` phải xanh ở cả 3 múi giờ.
4. **Gate.** Một reviewer độc lập (có thể là subagent hoặc phiên review riêng) xem `git diff main...HEAD` và đối chiếu với kế hoạch WP, master plan và DECISIONS.
   - Mở các PNG để kiểm tra: dấu tiếng Việt, 360/411dp, chế độ tối, chữ 200%, CTA không bị cắt.
   - Kiểm tra: vùng chạm 48dp, contrast, trạng thái chọn không chỉ dựa vào màu, font license, không thêm thư viện UI hay animation, không có secret, không lấn phạm vi WP sau.
   - Mức độ: P0 là hỏng hoặc không an toàn, P1 phải sửa trước khi merge, P2 được dồn lại, P3 là chi tiết nhỏ.
   - Dòng đầu tiên phải là `VERDICT: GO`, `VERDICT: GO-WITH-NOTES` hoặc `VERDICT: NO-GO`. Có P0 hoặc P1 thì là NO-GO. Cuối bản review có danh sách "Carry-forward P2s".
   - Nhớ áp dụng miễn trừ thiết bị ở §10 mục 9.
5. **Fix.** Nếu NO-GO thì sửa mọi P0/P1 (và các P2 rẻ, ít rủi ro), thêm test chứng minh, rồi quay lại bước 3. Tối đa 3 vòng, quá số đó thì dừng và hỏi chủ dự án.
6. **PR và merge.** Push bằng thao tác thường (không force), mở PR với body gồm tóm tắt, số test, P2 và trạng thái thiết bị, rồi `gh pr merge --merge`. CI chỉ đỏ vì billing thì bỏ qua.
7. **APK.** Checkout `main` mới nhất, build release đã ký (§3.4), tính `sha256sum`, chạy `apksigner verify`. Gửi chủ dự án link, SHA-256 và P2.

Lưu ý riêng cho box cũ: push bằng `env -u GH_TOKEN -u GITHUB_TOKEN git -c credential.helper= -c credential.helper='!gh auth git-credential' push` và gọi gh bằng `env -u GH_TOKEN -u GITHUB_TOKEN gh ...`. Ở môi trường khác thì dùng credential bình thường của bạn.

## 12. Prompt khởi động cho Claude Code (copy nguyên văn)

```text
Bạn tiếp quản dự án asalifeV2 (repo private GitHub TaVanTuan24/asalifeV2, KMP + Compose Multiplatform, Android-first, package io.github.tavantuan24.asalife, UI tiếng Việt). Đọc KỸ trước khi làm:
1. docs/HANDOFF_UIUX_V2.md (bàn giao đầy đủ: trạng thái WP1–WP4 đã merge, P2 còn mở, ràng buộc, quy trình).
2. docs/plans/UIUX_V2_PLAN.md (master plan, nhất là §3, §6.18–6.30, §7.9–7.15, §8.5) và docs/plans/UIUX_V2_DECISIONS.md.
3. docs/plans/UIUX_WP5_PLAN.md (kế hoạch WP5 đã duyệt để implement).

Nhiệm vụ: hoàn thành WP5 → WP6 → WP7 → WP8 theo quy trình ở §11 của file bàn giao.
- Bắt đầu: git fetch; git checkout uiux/wp5 (đã có commit kế hoạch 38908ac). Chạy `bash scripts/verify.sh` để có baseline (hiện phải ra 437 shared / 289 androidApp ở UTC, Asia/Saigon, America/Los_Angeles).
- Implement WP5 đúng theo §13 của UIUX_WP5_PLAN.md bằng các commit nhỏ. Nâng ngưỡng test lên tối thiểu 459/318 (theo số thật) và cập nhật scripts/required-tests.txt. Chỉ ghi lại đúng 17 golden cũ đã liệt kê cùng các golden wp5_* mới, xem từng PNG, revert mọi PNG ngoài phạm vi.
- Tự gate theo §11 của kế hoạch WP. Có P0/P1 thì sửa, tối đa 3 vòng. Quá 3 vòng thì dừng và hỏi chủ dự án.
- Xanh thì push nhánh (không force), mở PR vào main, merge bằng merge commit. CI đỏ CHỈ vì GitHub billing thì bỏ qua. Build APK release đã ký theo §3.4 (keystore ở ngoài repo, xóa key.properties và keys-tmp/ sau khi build), báo SHA-256.
- Với WP6, WP7, WP8: viết docs/plans/UIUX_WPN_PLAN.md trước (theo khuôn của các plan WP trước), rồi implement, verify, gate, PR, merge, APK.
- Gate thiết bị thật của WP5–WP7 được MIỄN và dồn sang WP8: ghi vào docs/KNOWN_ISSUES.md, không bịa kết quả. WP8 phải có checklist ở §8 của file bàn giao.
Ràng buộc cứng: repo private; không tạo GitHub Release; không commit secret, keystore hay key.properties; không có API key trong APK hay repo; không dùng Accessibility Service; overlay và exact alarm phải có consent và fallback; không public deploy :server; không hạ ngưỡng test; không đổi quy tắc sản phẩm ở §8.5; không force-push. Báo cáo tiến độ cho chủ dự án bằng tiếng Việt, giờ UTC+7.
```

## 13. Phụ lục: vị trí tài liệu và log (box cũ)

- Log sự kiện đầy đủ: `/workspace/asalifeV2-notes/run/STATE.md`.
- Từng WP: `/workspace/asalifeV2-notes/run/wpN/`, gồm:
  - `plan.out`, `impl.out`
  - `gate_rN.out` (kết luận và các phát hiện), `fix_rN.out`, `verify_rN.log`
  - `gate_note` (miễn trừ thiết bị), `pr`, `merged`, `result`, `apk`, `pr_body.md`
- APK: `/workspace/asalifeV2-notes/dist/wpN/`.
- Bản sao tài liệu này: `/workspace/asalifeV2-notes/HANDOFF_UIUX_V2.md`.
- Ghi chú định hướng ban đầu: `/workspace/asalifeV2-notes/ORIENTATION.md` và `/workspace/asalifeV2-notes/uiux-plan/`.

## 14. Những điểm chưa xác minh

- Không tìm thấy ghi chép link Drive cho APK WP1. File chỉ có cục bộ ở `dist/wp1/`.
- Các P2 đánh dấu "MỞ (chưa xác minh)" ở §5 chưa được kiểm sâu trong code. Có thể một vòng sửa sau đã vô tình xử lý.
- Số test và golden lấy từ log verify và output gate. Lúc bàn giao không chạy lại `verify.sh`.

# Sprint 6 — Live2D trên Home (Cubism SDK chính thức)

Ngày lập kế hoạch: 2026-11-05. Tài liệu bàn giao cho cloud coding agent. **Đây là kế hoạch. Người lập chỉ đọc code ở `v2/main` = `2078774` (Merge PR #4, Sprint 5 UI), thư mục art `/workspace/AsaLife/art/live2d/` và tài liệu công khai của Live2D. Chưa tải Cubism SDK, chưa chạy Gradle, build, test hay thiết bị nào.**

## 1. Điểm xuất phát

- `main` = `2078774`. Room `AsaLifeDatabase` **version 7**.
- Nhân vật hiện là sprite 2D:
  - `art/AsaCharacter.kt` (`AsaCharacter`, `spriteScale`, `spriteFilter`), `AsaSpritePlayback.kt`, `AsaSpriteRegistry.kt`.
  - `feature/home/AsaCharacterStage.kt` (`AsaCharacterStage(presentation, outfitAssetKey, accessoryAssetKey, eyewearAssetKey, decorations, onTap, motionAllowed, immersive, …)`).
  - `feature/home/HomeScreen.kt` gọi `AsaCharacterStage` (~dòng 125) và có nhánh dự phòng `AsaRoom` + `AsaCharacter` (testTag `asa_character`).
  - Nơi khác cũng dùng `AsaCharacter`: `feature/overlay/FloatingAsaBubble.kt`, `feature/alarm/AlarmRingingScreen.kt`, `feature/inventory/InventoryScreen.kt` (`AsaCharacterStage`).
- Chat: `feature/home/ChatFab.kt`, `ChatComingSoonSheet.kt` (stub). `platform/CompanionChatGateway.kt` và `SpeechEngine.kt` là interface có bản Unsupported.
- Đóng gói: `androidApp/build.gradle.kts` dùng `androidResources.ignoreAssetsPattern` + `scripts/apk-ignore-assets.txt`. `scripts/check-apk-contents.py` **fail khi có `.png` ngoài `res/mipmap-*`** (dòng ~70).
- Art Live2D (`/workspace/AsaLife/art/live2d/`, **ngoài repo**):
  - `Asa_Live2D_Cubism.psd` (≈ 30 MB): mới có các lớp tóc sau, mặt, tóc trước và guide; body/quần áo vẫn ở dạng kit sheet.
  - Kèm `layers_png/`, `README_CUBISM.md`, `asa_reference_sheet.png`.
  - Theo README: lớp **chưa căn pixel-perfect**, **chưa có mesh/parameter/physics**. Không có `.moc3` hay `.model3.json` nào của Asa.
- Cubism SDK (tra cứu công khai 2026-11):
  - Android có **Cubism SDK for Java**: `CubismJavaFramework` mã nguồn trên GitHub, bản ổn định mới nhất **5-r.5** (04/06/2026).
  - **Cubism Core** là `Live2DCubismCore.aar`, **không có trên GitHub/Maven**, phải tải gói từ trang Live2D sau khi đồng ý license. ABI: **arm64-v8a, x86, x86_64** (không có armeabi-v7a).
  - Ngoài ra có Cubism SDK for Native (C++, cần NDK/JNI).

## 2. Mục tiêu

Người dùng mở Home và thấy một nhân vật Live2D chuyển động (idle + chớp mắt + thở) được render bằng Cubism SDK chính thức, trên máy thật hoặc emulator. Có cờ để chuyển từ model mẫu sang Asa khi có `Asa.model3.json`. Không làm hỏng kinh tế, báo thức, overlay.

## 3. Phạm vi

**In:**
- P0 (theo D1–D7): tích hợp Cubism SDK vào `androidApp`; `Live2DStage` trên Home; model tạm (mẫu chính thức); fallback sprite; cờ chọn model; test host; checklist thiết bị.
- P1: checklist pipeline Asa (PSD → Cubism → export); tài liệu license; bubble giữ sprite (mặc định) hoặc Live2D thu nhỏ nếu khả thi.

**Out:**
- Tự viết engine Live2D (cấm).
- Rig Asa trong Cubism Editor (việc của artist, ngoài code).
- iOS Live2D.
- Chat AI thật và TTS (D3: chỉ stub; TTS → Follow-up).
- Live2D trong màn báo thức và trong Kho (giữ sprite).
- Đóng gói/demo (backlog Sprint 6 cũ, chuyển sang Follow-up).
- Outfit/phụ kiện trên model Live2D (model mẫu không có, xem M4).

## 4. Quyết định đã chốt (2026-11-05)

> Người dùng chốt Q1–Q7, chuyển qua coordinator. Người dùng có thể xem lại.

| # | Quyết định |
|---|---|
| D1 (Q1) | **Người dùng (con người, không phải agent)** đã đọc và đồng ý điều khoản Cubism SDK: [Live2D Proprietary Software License Agreement](https://www.live2d.com/eula/live2d-proprietary-software-license-agreement_en.html), [Live2D Open Software License Agreement](https://www.live2d.com/eula/live2d-open-software-license-agreement_en.html). Theo hiểu biết của người dùng, dự án thuộc diện **cá nhân/doanh nghiệp nhỏ**, nên được miễn [SDK Release License (Publication License)](https://www.live2d.com/en/sdk/license/) (ngoại lệ: “Expandable Application”, không áp dụng cho AsaLife). Repo **bắt buộc** có `third_party/live2d/LICENSE.md` (bản gốc các license), `third_party/live2d/NOTICE.md` (ai đồng ý, ngày, phiên bản SDK, diện miễn) và `docs/THIRD_PARTY_NOTICES.md`. Agent **không** tự đồng ý license và không tự tải SDK. |
| D2 (Q2) | **Commit Cubism Core AAR vào repo private** tại `third_party/live2d/CubismSdkForJava-5-r.5/Core/android/Live2DCubismCore.aar` (đặt theo đúng cấu trúc gói SDK; ghi version vào `NOTICE.md`). Người dùng tự tải từ trang Live2D và đưa file vào (commit do người dùng làm, hoặc agent chỉ commit khi file đã có sẵn trong workspace do người dùng cung cấp; agent không tự tải hay lấy từ nguồn khác). `.gitattributes`: `*.aar binary` (Git LFS là tùy chọn, file ~1–2 MB không bắt buộc). Gradle, CI và `check-apk-contents.py` **yêu cầu có file này**; thiếu thì build Live2D fail rõ ràng với thông báo hướng dẫn. Bản stub chỉ còn dành cho iOS/host test. **Rủi ro:** nếu repo chuyển sang public thì việc phân phối lại Core vi phạm license; phải xóa khỏi lịch sử git trước khi public (ghi trong `NOTICE.md` và README). |
| D3 (Q3) | Chat/Voice **chỉ giữ stub** trong sprint này. S6-09 (TTS) chuyển sang Follow-up. |
| D4 (Q4) | Dùng **Hiyori** theo Free Material License; **được commit** vào `androidApp/src/main/assets/live2d/hiyori/`, kèm `androidApp/src/main/assets/live2d/hiyori/LICENSE_NOTICE.md` (tên model, nguồn, link [Free Material License](https://www.live2d.com/eula/live2d-free-material-license-agreement_en.html), ghi chú chỉ dùng theo điều kiện license). |
| D5 (Q5) | Phát hành với model mẫu ngay; chuyển sang Asa khi có `Asa.model3.json` + `.moc3` (qua `Live2DModelRegistry`). |
| D6 (Q6) | Chấp nhận model mẫu không có outfit/beret/kính Asa. **Bắt buộc** có công tắc Settings quay về sprite (S6-01). |
| D7 (Q7) | **Cubism SDK for Java** (CubismJavaFramework + Core AAR). **Không** dùng Native/JNI/NDK/CMake. |

## 5. Mismatch (đã đối chiếu, không tự bịa)

| # | Mismatch | Xử lý |
|---|---|---|
| M1 | Backlog Sprint 6 = **Đóng gói & demo** (S6-01..S6-06). Sprint này lại là Live2D. | ID `S6-xx` ở đây là ticket Live2D. Đóng gói/demo chuyển sang Follow-up (Sprint 7). |
| M2 | Plan Sprint 5 (D8) hứa **Chat + Voice → Sprint 6**. | Đã chốt D3: chỉ stub; Chat/Voice **hoãn lần 2** (Follow-up). |
| M3 | Chưa có Asa `.moc3`/`.model3.json`; PSD chưa rig, lớp chưa căn. | P0 dùng model mẫu; S6-07 là checklist cho artist. |
| M4 | Gate 1 yêu cầu “Home đổi outfit ngay”, nhưng model Live2D mẫu không có outfit AsaLife. | D6: có công tắc sprite; test Gate 1 chạy với sprite (mặc định trong test); Live2D không ảnh hưởng dữ liệu trang bị. |
| M5 | Brief ghi “Cubism SDK (Native/Android) + JNI”. Live2D có SDK for Java dành riêng cho Android, dùng cùng Core (`.aar` chứa `.so`). | Đã chốt D7: Java, không JNI. |
| M6 | `check-apk-contents.py` fail với `.png` ngoài mipmap, mà texture Live2D thường là `.png`. | S6-02 thêm ngoại lệ có giới hạn cho `assets/live2d/**/*.png` (hoặc chuyển texture sang WebP nếu SDK đọc được qua `BitmapFactory`; phải kiểm chứng). |
| M7 | Core không có **armeabi-v7a**. | `abiFilters` chỉ arm64-v8a và x86_64. Không thêm armeabi-v7a, không đóng gói x86. Máy 32-bit không cài được APK. Thiếu `.so` trên ABI đã đóng gói thì Home về sprite. |
| M8 | Brief nói “expectSDKLayout”; repo chưa có khái niệm này. | Hiểu là quy ước thư mục SDK mong đợi; định nghĩa ở mục 6 (`Live2DLayout`). |

## 6. Kiến trúc

**Ranh giới module:** `shared/commonMain` chỉ biết interface. SDK và GL nằm hết trong `androidApp`. iOS và test dùng bản stub.

```
shared/commonMain
  platform/CharacterRenderer.kt     interface CharacterRendererFactory { fun isAvailable(): Boolean; fun modelInfo(): Live2DModelInfo? }
                                    enum CharacterRenderMode { SPRITE, LIVE2D }
  feature/home/CharacterSlot.kt     expect-free: nhận @Composable slot `live2dContent` từ AppContainer; mặc định = AsaCharacterStage (sprite)
androidApp
  live2d/Live2DCore.kt              nạp Core (System.loadLibrary qua CubismFramework.startUp), bắt UnsatisfiedLinkError → unavailable
  live2d/Live2DModelLoader.kt       đọc model3.json + moc3 + textures + motions từ assets/live2d/<id>/
  live2d/AsaLive2DRenderer.kt       CubismFramework.initialize, CubismUserModel subclass, update (CubismEyeBlink/CubismBreath hoặc motion idle), draw
  live2d/Live2DTextureView.kt       TextureView + EGL thread (RGBA8888, không SurfaceView). 30 fps, dừng khi motion tắt
  live2d/Live2DStage.kt             @Composable AndroidView(factory = Live2DTextureView) + lifecycle (onResume/onPause), tap trong slop → motion
  live2d/Live2DModelRegistry.kt     chọn model: Asa nếu assets/live2d/asa/Asa.model3.json tồn tại && flag, ngược lại sample
```

- **Interop Compose:** `AndroidView` bọc `TextureView` (`Live2DTextureView`) với EGL RGBA8888 + depth 16 trên thread riêng. `SurfaceView` + `setZOrderMediaOverlay(true)` bị loại: stage `fillMaxSize` là một layer cửa sổ riêng và che menu, scrim, FAB, và tab bar trong suốt. Texture nằm trong cây view nên Compose vẽ phía trên. Vòng đời gắn với `LocalLifecycleOwner`: ON_PAUSE → dừng khung hình, ON_RESUME → vẽ lại; rời màn thì `glDeleteTextures` chạy trên GL thread và UI chờ latch trước khi detach.
- **Chạm:** `onTap` của Home vẫn đi qua `AsaInteractionController`. Live2D phát motion “tap” nếu model có, không có thì chỉ hiện `DialogueBubble`. Logic kinh tế không đổi.
- **Fallback (bắt buộc):** Trên máy đã cài (arm64-v8a hoặc x86_64), Core không nạp được, GL lỗi (kể cả `OutOfMemoryError`), model thiếu file, hoặc người dùng tắt công tắc → render `AsaCharacterStage` sprite như Sprint 5. Không bao giờ crash. Máy 32-bit không cài được APK, nên không có fallback lúc chạy cho những máy đó.
- **Nơi đặt SDK:**
  - Framework (D7): mã nguồn `CubismJavaFramework` tag **5-r.5** vendored vào `third_party/live2d/CubismJavaFramework/` (giữ nguyên LICENSE của repo đó), include làm module Gradle `:live2d-framework` (`settings.gradle.kts`: `project(":live2d-framework").projectDir = file("third_party/live2d/CubismJavaFramework/framework")`). Chỉnh AGP/SDK của module cho khớp repo (compileSdk 37, minSdk 26) và ghi rõ diff.
  - Core (D2): `third_party/live2d/CubismSdkForJava-5-r.5/Core/android/Live2DCubismCore.aar` được commit; `androidApp` và `:live2d-framework` dùng `implementation(files(rootProject.file("third_party/live2d/.../Live2DCubismCore.aar")))`. Task `verifyLive2DCore` chạy trước `preBuild`: thiếu file thì fail với thông báo hướng dẫn. Cờ `asalife.live2d` mặc định **true**; false chỉ dùng debug cục bộ.
  - **Không** có `src/main/cpp`, `externalNativeBuild`, CMake hay JNI tự viết (D7). Core `.so` đến từ AAR.
- **`Live2DLayout` (quy ước thư mục model, “expectSDKLayout”):** `androidApp/src/main/assets/live2d/<modelId>/` gồm `<Name>.model3.json`, `<Name>.moc3`, `<Name>.<size>/texture_00.png`, `motions/*.motion3.json`, `<Name>.physics3.json`, `<Name>.pose3.json` (nếu có). Đúng theo đường dẫn tương đối ghi trong model3.json. Model đặt trong **`androidApp/src/main/assets`**, không đặt trong `composeResources`: SDK đọc bằng `AssetManager` và model không cần cho iOS/test. Brief gợi ý `composeResources/assets` → **ghi nhận lệch có chủ ý**.
- **Cờ model (D5):** `Live2DModelRegistry` ưu tiên `live2d/asa/Asa.model3.json` nếu có **và** `BuildConfig.LIVE2D_PREFER_ASA` (mặc định true), không thì `live2d/hiyori/Hiyori.model3.json`. Settings hiện tên model đang dùng.
- **Persist công tắc:** cột `characterRenderMode TEXT NOT NULL DEFAULT 'LIVE2D'` trong `app_settings` → `Migration7To8`.
- **Bubble (P1):** mặc định giữ sprite trong `FloatingAsaBubble` (overlay window cộng GLSurfaceView là rủi ro cao). Chỉ thử Live2D thu nhỏ ở nhánh riêng, sau khi Gate P0 đạt.

## 7. File map dự kiến

| Khu vực | File |
|---|---|
| Gradle | `settings.gradle.kts` (+`:live2d-framework`), `androidApp/build.gradle.kts` (cờ `asalife.live2d` mặc định true, dependency file AAR, task `verifyLive2DCore`, `abiFilters`, `BuildConfig.LIVE2D_*`), `gradle/libs.versions.toml` (ghi chú version 5-r.5), `.gitattributes` (`*.aar binary`) |
| SDK (D2, D7) | `third_party/live2d/CubismJavaFramework/` (nguồn 5-r.5 + LICENSE), `third_party/live2d/CubismSdkForJava-5-r.5/Core/android/Live2DCubismCore.aar` (commit, người dùng cung cấp), `third_party/live2d/LICENSE.md`, `third_party/live2d/NOTICE.md` |
| Android | mới `androidApp/.../live2d/Live2DCore.kt`, `Live2DModelLoader.kt`, `AsaLive2DRenderer.kt`, `Live2DTextureView.kt`, `Live2DStage.kt`, `Live2DModelRegistry.kt`, `AndroidCharacterRendererFactory.kt`; sửa `di/AndroidAppContainer.kt` |
| Shared | mới `platform/CharacterRenderer.kt` (+ `UnavailableCharacterRendererFactory` trong `UnsupportedPlatformAdapters.kt`), `feature/home/CharacterSlot.kt`; sửa `feature/home/HomeScreen.kt` (chèn slot), `app/AppContainer.kt`, `feature/settings/SettingsScreen.kt` (công tắc + tên model + mục “Giấy phép Live2D”), `data/local/entity/AppSettingsEntity.kt`, `dao/SettingsDao.kt`, `migration/Migration7To8.kt`, `shared/schemas/.../8.json` |
| Assets (D4) | `androidApp/src/main/assets/live2d/hiyori/**` + `LICENSE_NOTICE.md` (commit) |
| Kiểm tra gói | `scripts/check-apk-contents.py` (ngoại lệ `assets/live2d/**.png`), `scripts/apk-ignore-assets.txt` (không bỏ moc3/json) |
| Docs | `docs/live2d.md` (cài Core, license, pipeline Asa), `docs/THIRD_PARTY_NOTICES.md` |
| Test | xem mục 10 |

## 8. Task (thứ tự = thứ tự thực hiện)

| ID | P | Task | Phụ thuộc | Host/CI | Thiết bị |
|---|---|---|---|---|---|
| S6-01 | P0 | Interface renderer + công tắc + `Migration7To8` + fallback sprite | — | ✔ | — |
| S6-02 | P0 | Gradle: vendored framework + Core AAR đã commit, LICENSE/NOTICE, ABI, ngoại lệ APK check | D1, D2, D7; Core do người dùng cung cấp | ✔ | — |
| S6-03 | P0 | Commit Hiyori + `Live2DModelRegistry` + cờ Asa | S6-02, D4, D5 | ✔ logic chọn model | ✔ |
| S6-04 | P0 | `Live2DTextureView` + renderer: idle + blink + breath | S6-03 | — (GL) | ✔ **thấy chuyển động** |
| S6-05 | P0 | `Live2DStage` vào Home (z-order với menu/FAB/sheet, lifecycle, tap) | S6-01, S6-04 | ✔ UI với stub | ✔ |
| S6-06 | P0 | Không hồi quy + test + golden (GL mock) + verify | S6-05 | ✔ | — |
| S6-07 | P1 | Pipeline Asa: checklist PSD → Cubism → export + tài liệu license | — (song song) | — | — |
| S6-08 | P1 | Bubble: giữ sprite; thử Live2D thu nhỏ (nếu khả thi) | Gate P0 | ✔ | ✔ |

### S6-01 — Renderer interface, công tắc, fallback
- `CharacterRenderMode`, `CharacterRendererFactory`, `UnavailableCharacterRendererFactory` (iOS/test). Home chọn: `mode == LIVE2D && factory.isAvailable()` → `live2dContent`, ngược lại sprite.
- `Migration7To8`: thêm `characterRenderMode`, mặc định `LIVE2D`; dữ liệu v7 giữ nguyên.
- **Chấp nhận:** factory unavailable thì Home trông như Sprint 5; tắt công tắc thì về sprite ngay và giữ sau restart.
- **Test:** `CharacterModeSelectionTest`, `Migration7To8Test`, `SettingsCharacterToggleUiTest`.

### S6-02 — Gradle, SDK vendored, license
- Vendor `CubismJavaFramework` 5-r.5 thành `:live2d-framework` (D7). Dùng Core AAR đã commit ở `third_party/live2d/CubismSdkForJava-5-r.5/Core/android/` (D2). **Nếu AAR chưa có trong workspace: dừng S6-02, báo người dùng đặt file; không tự tải.**
- `third_party/live2d/LICENSE.md`, `NOTICE.md` (D1: người dùng đồng ý, ngày, version, diện miễn Publication License theo hiểu biết của người dùng, cảnh báo không public repo), `docs/THIRD_PARTY_NOTICES.md`, `.gitattributes`.
- `abiFilters` arm64-v8a, x86_64 (M7); kiểm tra 16 KB page size.
- `check-apk-contents.py`: cho phép `.png` chỉ dưới `assets/live2d/`; **yêu cầu** APK có `lib/arm64-v8a/libLive2DCubismCore.so` (tên kiểm theo AAR thực tế) và `assets/live2d/hiyori/*.model3.json`; vẫn cấm WAV/master/preview.
- **Chấp nhận:** `verifyLive2DCore` fail rõ khi xóa AAR (thử cục bộ rồi khôi phục); APK check pass với cấu hình thật; có LICENSE/NOTICE; không có CMake/JNI.
- **Test:** test script APK (PNG trong `assets/live2d` pass, PNG chỗ khác fail, thiếu `.so` Core fail); `verify.sh` kiểm tồn tại `LICENSE.md`/`NOTICE.md`/`LICENSE_NOTICE.md`.

### S6-03 — Model mẫu + registry
- Hiyori (D4) lấy từ gói SDK do người dùng cung cấp (thư mục sample resources), commit vào `androidApp/src/main/assets/live2d/hiyori/` kèm `LICENSE_NOTICE.md`. Agent không tải từ nguồn khác.
- `Live2DModelRegistry.select(assetsList, preferAsa)` là hàm thuần.
- **Chấp nhận:** có Asa + cờ → Asa; không có → Hiyori; không có gì → unavailable → sprite.
- **Test:** `Live2DModelRegistryTest` (host, AssetManager giả), `Live2DModelLoaderTest` (đọc model3.json mẫu nhỏ trong test resources, kiểm đường dẫn tương đối; JSON giả, không phải file Live2D).

### S6-04 — Renderer GL
- `CubismFramework.startUp(option)` + `initialize()` đúng 1 lần cho mỗi process. `CubismUserModel` con: `loadModel(moc3)`, `setupRenderer`, textures qua `GLUtils.texImage2D`, `CubismEyeBlink`, `CubismBreath` (hoặc `CubismUpdateScheduler` + `CubismEyeBlinkUpdater`/`CubismBreathUpdater` từ 5-r.5), motion idle group `Idle` nếu có, physics nếu có.
- Delta time từ `System.nanoTime` trên GL thread. Giới hạn 30 fps khi pin yếu là tùy chọn. Dừng render khi ON_PAUSE.
- **Chấp nhận (thiết bị):** nhân vật mẫu hiện, thở và chớp mắt liên tục ≥ 60s, nền trong suốt thấy phòng phía sau; xoay màn và quay lại app không crash, không màn đen.
- **Test:** host không chạy GL. Có test cho lớp tính thời gian/scheduler thuần nếu tách được.

### S6-05 — Home
- `HomeScreen`: thay chỗ `AsaCharacterStage` bằng `CharacterSlot`; giữ `AsaRoom` vẽ phòng phía sau; testTag `asa_character` gắn trên container cả hai chế độ. Menu ⋯, FAB, sheet và `DialogueBubble` vẫn nằm **trên** Live2D (z-order kiểm trên thiết bị).
- `motionAllowed=false` (giảm chuyển động) → tạm dừng animation Live2D (đứng yên frame hiện tại).
- **Chấp nhận:** mở menu/sheet đè lên nhân vật đúng; chạm Asa hiện lời thoại; chuyển tab qua lại 20 lần không rò bộ nhớ hay crash.
- **Test:** UI test Home với factory giả (Composable thay thế có testTag `live2d_stage`) để kiểm nhánh chọn và overlay UI; `NavigationTest` vẫn pass.

### S6-06 — Không hồi quy
- Test và golden đều chạy với **sprite** (factory unavailable trong `TestAsaLifeApplication`). Roborazzi **không** chụp GL: thêm golden `s6_home_live2d_placeholder` dùng Composable giả.
- Toàn bộ test kinh tế, alarm, overlay Sprint 1–5 pass ở 3 timezone.
- **Chấp nhận:** không đổi golden cũ, trừ khi có lý do ghi rõ.

### S6-07 (P1) — Pipeline Asa + license
- `docs/live2d.md`:
  1. Căn lớp PSD theo `00_guide_front`, tách kit thành layer riêng, gộp line + fill.
  2. Vẽ bù vùng bị che.
  3. Import vào Cubism Editor.
  4. Tạo ArtMesh, deformer, parameter chuẩn (`ParamAngleX/Y/Z`, `ParamEyeLOpen/ROpen`, `ParamMouthOpenY`, `ParamBreath`, `ParamBodyAngleX`).
  5. Physics cho tóc/nơ/váy; motion `Idle`, `Tap`.
  6. Export moc3 (đúng phiên bản SDK 5.x hỗ trợ), model3.json, textures 2048.
  7. Đặt vào `assets/live2d/asa/` và bật cờ.
  8. Checklist QA: hit area `HitAreaBody`/`HitAreaHead`, kích thước texture, tên group motion.
- License:
  - Proprietary Software License (Core) + Open Software License (Framework).
  - Điều kiện miễn Publication License cho cá nhân/doanh nghiệp nhỏ; Publication License phải ký ≥ 1 tháng trước phát hành nếu không đủ điều kiện.
  - Free Material License cho model mẫu.
  - Hiển thị “Powered by Live2D” / thông báo bản quyền trong Settings → Giấy phép (theo yêu cầu thực tế trong license; agent phải đọc bản gốc, không suy diễn).
- **Chấp nhận:** tài liệu đủ để artist làm mà không cần đọc code; mọi tuyên bố license đều trích link nguồn.

### S6-08 (P1) — Bubble
- Mặc định **giữ sprite** (`FloatingAsaBubble` không đổi). Thử Live2D thu nhỏ chỉ khi Gate P0 đạt, sau cờ riêng tắt mặc định; overlay consent/fallback/thu hồi của Sprint 4 không đổi.
- **Chấp nhận:** test overlay cũ pass; nếu thử thì thu hồi quyền khi bubble Live2D đang hiện không crash (thiết bị).

## 9. Rủi ro và giảm thiểu

| Rủi ro | Giảm thiểu |
|---|---|
| License: Core commit trong repo private (D2) | Repo phải private; NOTICE + README cảnh báo; trước khi public phải xóa Core khỏi lịch sử (git filter-repo) và chuyển Core ra ngoài. |
| Diện miễn Publication License dựa trên hiểu biết của người dùng (D1) | Ghi rõ trong NOTICE; trước khi phát hành thương mại, người dùng xác nhận lại với Live2D. |
| Core AAR chưa được người dùng đặt vào | `verifyLive2DCore` fail rõ; agent dừng và báo, không tự tải. |
| AAR nhị phân làm phình repo | ~1–2 MB, `*.aar binary`; LFS tùy chọn. |
| SurfaceView che UI Compose / sheet | Đã chuyển sang `TextureView`. Không dùng `setZOrderMediaOverlay`. |
| GL context mất khi pause/xoay → màn đen hoặc crash | Xóa texture trên GL thread trong `onSurfaceTextureDestroyed` / `onDetachedFromWindow` và chờ latch trước khi detach. |
| Pin/nhiệt | Dừng khi ON_PAUSE, trần ~30 fps, không vẽ tiếp khi `motionAllowed=false`. |
| ABI 32-bit (armeabi-v7a, x86) | Không cài được. `abiFilters` chỉ arm64-v8a và x86_64. Không thêm armeabi-v7a. Không có fallback sprite vì package không được cài. |
| Hồi quy Gate 1 (outfit) | D6 + test chạy sprite. |
| APK lớn hơn (texture 2048 + .so) | Không có giới hạn (D4 Sprint 2.5); in kích thước. |
| Agent tự đồng ý license hoặc tự tải SDK | Cấm trong hướng dẫn; người dùng làm bước này. |

## 10. Kiểm thử

**Host/CI (3 timezone, không GL, không Core):** `CharacterModeSelectionTest`, `Migration7To8Test`, `SettingsCharacterToggleUiTest`, `Live2DModelRegistryTest`, `Live2DModelLoaderTest`, `HomeLive2DSlotUiTest` (factory giả), test script APK (PNG live2d), check có LICENSE/NOTICE + Core AAR đúng path; toàn bộ test cũ; golden `s6_home_live2d_placeholder`, `s6_settings_character_toggle`.

**Chỉ thiết bị / emulator (cần Core + model):** S6-04, S6-05, mục 12.

## 11. Gate 6

1. Host/CI: test cũ + mới pass ở 3 timezone; build Live2D (Core AAR đã commit) pass; APK check xác nhận `.so` Core + model Hiyori có trong APK; golden mới verify pass.
2. Thiết bị/emulator (arm64 hoặc x86_64, có Core): Home hiển thị model Live2D **chuyển động** (idle + blink + breath) ≥ 60s, có ảnh chụp/video làm bằng chứng.
3. Menu ⋯, FAB Chat, sheet, lời thoại nằm trên nhân vật; chạm Asa có phản hồi.
4. Pause/resume, xoay màn, chuyển tab 20 lần: không crash, không màn đen.
5. Tắt công tắc hoặc thiếu Core thì về sprite, app dùng đủ chức năng.
6. Không hồi quy: quest → xu → mua → trang bị (sprite); báo thức kêu; bubble bật/tắt/thu hồi không crash.
7. Core AAR ở đúng path, `LICENSE.md`/`NOTICE.md`/`LICENSE_NOTICE.md`/`THIRD_PARTY_NOTICES.md` có mặt; không có JNI/CMake tự viết; repo vẫn private.
Nếu (2)–(6) chưa chạy trên thiết bị/emulator: Gate 6 = **“đạt phần host, chờ thiết bị”**.

## 12. Checklist thiết bị (ngắn)

- [ ] Emulator x86_64 API 34+ và/hoặc máy thật arm64: Live2D hiện, thở và chớp mắt.
- [ ] Mở menu ⋯ / sheet Chat đè lên nhân vật.
- [ ] Home → Shop → Home ×20; Home → nền → quay lại; xoay màn.
- [ ] Settings tắt Live2D thì sprite hiện; bật lại thì Live2D hiện.
- [ ] Bật “giảm chuyển động” của hệ thống thì animation dừng.
- [ ] Smoke test: báo thức, bubble, mua/trang bị.
- [ ] Ghi FPS/nhiệt sơ bộ 5 phút (số liệu thô).

## 13. Bảo mật và license

- Chỉ dùng **Cubism SDK chính thức**; không tự viết engine Live2D.
- Người dùng (con người) đã đồng ý license Live2D (D1); agent **không** tự đồng ý và **không** tự tải SDK hay Core.
- Core AAR được commit **chỉ vì repo private** (D2); public repo thì phải gỡ khỏi lịch sử trước. Hiyori commit kèm notice (D4).
- Bắt buộc có `third_party/live2d/LICENSE.md`, `NOTICE.md`, `assets/live2d/hiyori/LICENSE_NOTICE.md`, `docs/THIRD_PARTY_NOTICES.md`; Settings → Giấy phép hiển thị thông báo Live2D.
- Không Accessibility Service. Overlay giữ consent + fallback + chịu thu hồi như Sprint 4.
- Không API key thật trong source hay APK. Chat vẫn là stub, không gọi mạng.
- Không tuyên bố build/test/thiết bị nếu thiếu SDK/emulator/Core.

## 14. Follow-up (không thuộc Sprint 6)

- **Chat + Voice** (hoãn lần 2, D3; gồm TTS từng là S6-09): chat UI + local history, scripted reply, TTS, Ktor `ChatGateway` (key ngoài repo), persona/moderation. Đề xuất Sprint 7 hoặc 8.
- **Đóng gói & demo** (backlog Sprint 6 cũ, S6-01..S6-06 cũ): kiểm thử thiết bị + permission matrix, onboarding, signed APK, README/diagram/demo script, tối ưu pin, polish art. Đề xuất Sprint 7/8, sau khi có Asa rig.
- Live2D Asa thật (sau khi artist export), outfit/phụ kiện trên rig.
- Live2D ở bubble, màn báo thức, Kho.
- FU còn treo từ Sprint 4/5 (FU-1..4, FU-6; asset polish D10).

## 15. Hướng dẫn cho cloud coding agent

- Tạo nhánh từ `main` `2078774`. Đọc tài liệu này, `SPRINT_5_UI_HOME_SHOP_PLAN.md`, `SPRINT_4_PLAN.md`, PRD, backlog, `https://docs.live2d.com/en/cubism-sdk-manual/cubism-sdk-for-java/`, README của `CubismJavaSamples`.
- Quyết định D1–D7 (mục 4) là chốt. Dùng SDK for Java, không JNI.
- Không tự tải Cubism Core/SDK hay tự đồng ý license. Nếu `third_party/live2d/.../Live2DCubismCore.aar` hoặc gói sample chưa có trong workspace: làm S6-01, S6-07, phần stub/test host, rồi **dừng và báo người dùng đặt file**; ghi “chưa verify Live2D”.
- Thứ tự: S6-01 → S6-02 → S6-03 → S6-04 → S6-05 → S6-06 → (S6-07 song song) → S6-08. Không làm TTS (D3).
- Không đổi logic kinh tế, alarm, overlay. Không Accessibility Service, không API key. Không đổi repo sang public.
- Commit nhỏ theo ticket (`feat(S6-04): ...`), không force-push. Cập nhật `scripts/required-tests.txt`, `scripts/verify.sh`, README.
- Báo cáo cuối: bảng lệnh + kết quả thật; mục “Chưa verify được”. Không tuyên bố build/test/thiết bị khi thiếu SDK, emulator hoặc Core.

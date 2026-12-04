# AsaLife history (old README)

This is the README as it stood on 2026-12-03 (main `afb13842`), before it was rewritten to describe the current app. It is kept for the WP1–WP8 and Sprint 0–7 notes. Test counts, schema numbers, server notes and "no device" lines here describe that moment, not today.

## Original README

Vietnamese life-companion app (Kotlin Multiplatform, Android first). The current product is the UI/UX V2 overhaul (WP1–WP8):
- **Tabs:** Hôm nay · Việc nhỏ · Lịch · Góc Asa.
- **Onboarding:** an optional-name welcome.
- **Daily tasks:** self-confirmed, with a ledger-derived xu wallet.
- **Góc Asa:** atomic purchases, equipment and room decoration.
- **Alarms and a weekly schedule.**
- **Offline-first chat:** online only in builds with a backend and after a versioned consent.
- **Asa nổi:** an optional overlay through `SYSTEM_ALERT_WINDOW` only.
- **Live2D:** on Home, with a sprite fallback.

The WP8 acceptance section comes first, then WP1–WP7 in order. The Sprint sections further down are history: their test counts and schema numbers describe that moment, not today. Acceptance status lives in [`docs/ACCEPTANCE_UIUX_V2.md`](docs/ACCEPTANCE_UIUX_V2.md), and device evidence lives in [`docs/KNOWN_ISSUES.md`](docs/KNOWN_ISSUES.md).

## Nghiệm thu tích hợp (WP8)

WP8 closes the open P2/P3 items from earlier gates and records what can be proven on this machine.

**App fixes:**
- A profile that fails to load now offers Thử lại instead of locking the form.
- Leaving Lịch no longer drops the pending section choice.
- Alarm consent survives process death.
- A half-typed time in the schedule preview keeps Lưu blocked after recreation.
- Finished tasks use the success colours and are announced once.
- Góc Asa returns to the same list position after a real process death. This was verified on the emulator with `am kill`.
- Chat replies say xu.
- Asa nổi stays on her edge when the greeting is wide.

**Tooling fixes:**
- `verify.sh` falls back to the local JDK when `JAVA_HOME` is empty.
- The contrast test no longer uses JVM reflection.

**Evidence:**
- **Upgrade:** a Room 12 build from `dce2952` (before WP1) was upgraded on the emulator to the current build. Xu, items, the alarm, the schedule and the profile were kept, with one gift and no welcome.
- **APK size:** measured against `dce2952`.
- **Emulator runs:** first-run time, permission combinations, reboot, 200% text, airplane mode and rotation.

Phone-only checks and the 8-person study stay **PENDING**. See [`docs/ACCEPTANCE_UIUX_V2.md`](docs/ACCEPTANCE_UIUX_V2.md).

`bash scripts/verify.sh` reported 475 shared tests and 352 androidApp tests in UTC, Asia/Saigon, and America/Los_Angeles, with zero failures, errors, or skips. Floors are 475 and 352.

## Design system (WP1)

The app root still uses legacy `AsaTheme` (the pre-WP1 palette, system type, and Material shapes). New screens opt in with `AsaV2Theme`. Be Vietnam Pro 400/500/600 is bundled for that theme; `useSystemFont = true` keeps the same metrics on the system font. Provenance is in [`third_party/fonts/be-vietnam-pro/SOURCE.md`](third_party/fonts/be-vietnam-pro/SOURCE.md).

WP1 sample goldens are `wp1_typography_*`, `wp1_controls_*`, `wp1_status_*`, `wp1_empty_*`, `wp1_error_*`, and `wp1_fallback_360x640_*_fs200`. Record them with:

```bash
./gradlew --no-daemon :androidApp:testDebugUnitTest -PtestTz=UTC -Proborazzi.test.record=true --rerun-tasks
```

## Welcome (WP2)

A new install shows one welcome. The name is optional; gender, age, and occupation are not asked. Continuing without a name keeps the fallback Bạn with nameProvided false and does not mint a second gift. A Room 12 database migrates to schema 13 and opens Home, including an install that never finished the old wizard. A fresh v13 install still sees the welcome until it is completed. New screenshots use the wp2_ prefix (welcome, name, save error, saving, name IME, loading, startup error, profile, and fallback). Record or verify them with the same Roborazzi commands as WP1.

## Today (WP3)

The labelled tabs are Hôm nay, Việc nhỏ, Lịch, and Góc Asa. Hôm nay shows a greeting, a bounded character, one suggested task, and shortcuts to the next alarm and today's schedule. Việc nhỏ uses compact self-confirmed rows. Lịch hosts the existing schedule and alarms. Góc Asa hosts owned items and the shop; the old House route opens owned decorations. Back from any tab returns to Hôm nay, then exits. New screenshots use the wp3_ prefix. Record or verify them with the same Roborazzi commands as WP1.

Host verification before these changes is the WP2 acceptance run on `4b2b122` (the same tree as `3b1048f`): 363 shared tests and 216 androidApp tests in UTC, Asia/Saigon, and America/Los_Angeles, with zero failures, errors, or skips. Floors then were 362 and 213. A second pre-change `verify.sh` log was not saved when WP3 started.

After WP3, `bash scripts/verify.sh` reported 391 shared tests and 261 androidApp tests in each of those zones, with zero failures, errors, or skips. Floors are 391 and 261.

The unsigned release APK grew from the saved WP2 artifact at 26,801,728 bytes to 26,835,200 bytes (+33,472). Both archives contain 348 entries. The debug APK on this tree is 32,703,780 bytes; no pre-change debug APK was kept. Font files are unchanged: Be Vietnam Pro regular 132,948 bytes, medium 135,980, semibold 136,736, and the OFL at 4,397 bytes, packaged once under composeResources.

The device checks in [`docs/KNOWN_ISSUES.md`](docs/KNOWN_ISSUES.md) are still pending hardware and are carried to WP8. No device model or API was observed.

## Calendar and alarms (WP4)

Lịch opens on Ngày, a vertical list for the selected weekday. Tuần is the same rules grouped under each day, not a grid. The last choice of Ngày or Tuần, and of Lịch or Báo thức, is stored on the settings row and restored on the next visit. Room 14 adds `plannerSection` and `scheduleView` with defaults Schedule and Day. Existing alarms, rules, rewards, and privacy flags stay in place.

There is one Thêm lịch action. Tự thêm lịch opens the manual editor. Viết một câu stays unavailable in production, explains that the server is required, and still leaves manual entry. When a test build turns interpretation on, the phrase is not sent until the consent sheet is accepted, and nothing is saved until the preview is confirmed. A conflict replaces the whole listed rule only after a second confirmation.

Báo thức shows the next ring, a numeric or dial time entry, and a capability card instead of a startup permission tour. Deleting an alarm asks in the editor. Exact-alarm consent returns to the editor; opening Settings does not save by itself. The ringing screen keeps the clock and Tắt báo thức / Báo lại on screen at 200% text, including a short landscape phone, and drops the artwork when the screen is short or the font is large. The overlay alarm scaffold is unchanged. Phrase interpretation stays off.

New screenshots use the wp4_ prefix. Record or verify them with the same Roborazzi commands as WP1.

`bash scripts/verify.sh` reported 437 shared tests and 289 androidApp tests in UTC, Asia/Saigon, and America/Los_Angeles, with zero failures, errors, or skips. Floors are 437 and 289.

The unsigned release APK grew from the WP3 artifact at 26,835,200 bytes to 26,902,744 bytes (+67,544). The debug APK grew from 32,703,780 bytes to 32,862,146 bytes (+158,366). Font files are unchanged.

The WP4 device checks in [`docs/KNOWN_ISSUES.md`](docs/KNOWN_ISSUES.md) are **PENDING / NO-GO**. No model or API was observed. A host pass does not close that gate.

## Góc Asa (WP5)

Góc Asa is one scrolling list: heading and balance, a collapsible preview of the saved look, Đồ của mình / Cửa hàng, then one shared category filter (Tất cả · Trang phục · Đồ ăn · Trang trí; Trang phục includes headwear and eyewear). The preview starts collapsed at large text or on a short screen, and the choice is kept. Each section and category keeps its own scroll position across tab switches and recreation.

Nothing is bought from a card. Xem món opens the item details with the price, the current balance, the balance after buying or the exact shortfall, and Mua · N xu. A shortfall disables Mua and offers Xem việc nhỏ. A purchase shows Đang mua… until the repository answers; an unconfirmed one keeps its original operation ID behind an explicit Thử lại, and while either a purchase or a food use is unresolved, the other section cannot buy, equip, or eat. Đã thêm vào đồ của mình links to the owned row only once the inventory shows it. Nothing is used automatically.

Owned rows use Mặc, Đeo, Mời Asa ăn, and Đặt trong phòng, and show Đang mặc, Đang đeo, the quantity, or the room spot (bàn, giường, kệ). Live2D can only draw the base outfit with no accessories, so every shop outfit and accessory explains, before it is applied, that it is shown in 2D. Home then picks the sprite for that equipment without changing the saved renderer choice; base equipment returns to Live2D. Prices, rewards, item IDs, the ledger, and Room 14 are unchanged.

New screenshots use the wp5_ prefix. Seventeen older shop, inventory, and Corner goldens were re-recorded for the V2 theme and the single list.

`bash scripts/verify.sh` reported 459 shared tests and 318 androidApp tests in UTC, Asia/Saigon, and America/Los_Angeles, with zero failures, errors, or skips. Floors are 459 and 318.

Measured on the same Windows host against the pre-WP5 tree (`78581ea`): the unsigned release APK grew from 27,256,856 to 27,306,892 bytes (+50,036), and the debug APK from 32,737,531 to 32,801,203 bytes (+63,672). The release APK still holds exactly three Be Vietnam Pro TTFs and one OFL; no art or font bytes were added.

The WP5 device checks in [`docs/KNOWN_ISSUES.md`](docs/KNOWN_ISSUES.md) are carried to WP8. Emulator results are recorded there; they do not replace a phone.

## Chat, Cài đặt và dữ liệu (WP6)

Chat opens offline: the header says Ngoại tuyến · câu trả lời có sẵn trên máy, replies come from the on-device script, and nothing is sent or asked. A first visit shows a greeting and three starters beside the composer; a starter only fills the field. The field stays editable while Asa answers, Gửi waits for the current turn, retry never adds a second copy of the message, and closing the sheet keeps the draft and stops speech. On large text or a short screen the sheet opens tall so the composer is always visible.

Online chat exists only in a build with `CHAT_BACKEND_URL`; release builds have none and show no online controls. Turning it on (chat header or Cài đặt) shows a consent that lists exactly what each request carries: the message, the name Asa uses, coins, the worn outfit, today's task summary, device time and the install ID. Gender, age, occupation and the profile work note are added only with “Kèm thông tin thêm từ hồ sơ”. Room 15 stores the online choice, a consent version and the share flag; the old `chatPrivacyAccepted` flag is not treated as consent, so existing users start offline. Deleting history reports exactly what happened: on the phone, on the phone and the server, or on the phone only when the server delete failed.

Cài đặt is grouped as Về bạn · Giao diện · Asa · Âm thanh · Lời nhắn · Asa nổi · Dữ liệu và trò chuyện · Giới thiệu, with no placeholder line and no free-text field. Giao diện offers Theo máy / Sáng / Tối through the existing `themeChoice` column and applies it app-wide. Lời nhắn stays off for new installs. A failed save puts a switch back and says so.

New screenshots use the wp6_ prefix. Four older images changed on purpose: the two Asa nổi settings images, the character toggle image and the Home chat sheet.

`bash scripts/verify.sh` reported 470 shared tests and 332 androidApp tests in UTC, Asia/Saigon, and America/Los_Angeles, with zero failures, errors, or skips. Floors are 470 and 332.

## Asa nổi và renderer (WP7)

Asa nổi still needs only `SYSTEM_ALERT_WINDOW`. There is no Accessibility Service.
- **Consent.** The screen asks “Cho Asa xuất hiện trên ứng dụng khác?”. It shows a preview at the chosen size, says AsaLife does not read other apps' screens, and explains how to hide or turn it off. It offers one primary choice, Mở cài đặt quyền, and one outlined choice, Để sau.
- **Settings.** Cài đặt shows the same preview with the Nhỏ / Vừa / Lớn sizes, which work before any permission is granted. The switch reads on only after the session has really started. A single line says whether Asa nổi is waiting for permission, on, revoked or failed, and a help line explains tap, Ẩn and Tắt.

The bubble panel is grouped:
- Header: Lối tắt and a close button.
- Navigation: Mở AsaLife, Việc nhỏ, Báo thức.
- Display controls: Ẩn Asa (“Hiện lại khi bạn mở rồi rời AsaLife, hoặc chạm “Hiện lại” trong thông báo.”) and Tắt Asa nổi (“Tắt hẳn. Bật lại trong Cài đặt của AsaLife.”). Both lines match the existing state machine.

Panel behaviour:
- A plain tap on Asa now opens the panel. Before, only a drag-and-release reached the tap handler.
- Tapping Asa again closes the panel.
- The greeting stays while the panel is open, so the rows never move under the finger.
- On a narrow screen the panel narrows; Asa keeps her size.

In dark themes the room is dimmed behind Asa. Asa herself is not dimmed.

Kept unchanged and still covered by the existing tests:
- window flags (outside touches pass through);
- safe-area clamping on rotation and cutouts;
- no start from any boot receiver;
- Live2D pausing when leaving Home;
- the sprite fallback on GL failure;
- reduced motion.

New screenshots use the wp7_ prefix. Older images that changed on purpose:
- Ten s4 overlay images: consent, panel, sizes and floating settings.
- 47 dark-theme images that show the room. A script checked that no pixel in them got brighter.

`bash scripts/verify.sh` reported 470 shared tests and 346 androidApp tests in UTC, Asia/Saigon, and America/Los_Angeles, with zero failures, errors, or skips. Floors are 470 and 346.

## Open and build

Requirements on this machine:

- JDK 21. The verifier uses JAVA_HOME when that JDK's `java` binary exists, otherwise `$HOME/.local/opt/jdk21`.
- Android SDK with `platforms;android-37.0` and `build-tools;36.0.0`. The verifier uses ANDROID_HOME when that directory exists, otherwise `$HOME/android-sdk`.
- `local.properties` at the repo root with `sdk.dir` set to the SDK path. That file is gitignored.

```bash
./gradlew --no-daemon build :androidApp:assembleDebug
bash scripts/verify.sh
```

`./gradlew build` runs both modules, `:androidApp:lint`, and the host unit tests. `scripts/verify.sh` repeats the host tests under UTC, Asia/Saigon, and America/Los_Angeles.

Debug APK: `androidApp/build/outputs/apk/debug/androidApp-debug.apk`.

There is no emulator or device in this environment. Installation, launcher appearance, system Back, and screen-reader checks are pending hardware.

WP2, WP3, and WP4 device lists are in [`docs/KNOWN_ISSUES.md`](docs/KNOWN_ISSUES.md) and are carried to WP8. No model or API was observed.

## Modules

- `androidApp` — Android application (`com.android.application`), id `io.github.tavantuan24.asalife`. Activity, manual DI, adaptive icon.
- `shared` — Kotlin Multiplatform library. Android target uses `com.android.kotlin.multiplatform.library` inside `kotlin { android { } }`. Namespace `io.github.tavantuan24.asalife.shared`.
- `iosApp` — README and a Swift placeholder. Not an Xcode project and not built here.

Source sets in `shared`: `commonMain`, `androidMain`, `iosMain`, `commonTest`, `androidHostTest`. Host tests (`:shared:testAndroidHostTest`) run `commonTest` and `androidHostTest` on the JVM. iOS targets `iosArm64` and `iosSimulatorArm64` are registered on every OS. `iosX64` is omitted because Compose Multiplatform 1.12.2 UI and Navigation 2.10.0 publish no Intel iOS variant.

On Linux, `kotlin.native.enableKlibsCrossCompilation=false` and Apple compile/link/cinterop/test/KSP tasks are disabled. They must not run here. A Mac with Xcode is required before any iOS binary exists. `createIosDatabase()` returns `DatabaseOpenResult.Unsupported`.

## Version matrix

| Piece | Version | Why |
| --- | --- | --- |
| Kotlin | 2.4.21 | [Kotlin/Gradle/AGP compatibility](https://kotlinlang.org/docs/gradle-configure-project.html): Gradle through 9.7.0, AGP through 9.3.1 |
| Compose Multiplatform | 1.12.2 | [CMP compatibility](https://kotlinlang.org/docs/multiplatform/compose-compatibility-and-versioning.html) maps this to Jetpack Compose 1.12.1 |
| Jetpack Compose (tests) | 1.12.1 | CMP 1.12.2's Android Compose version, not 1.12.2 |
| Material3 | 1.12.0-alpha03 | CMP's published Material3 pairing |
| AGP | 9.3.1 | [AGP 9.3 notes](https://developer.android.com/build/releases/agp-9-3-0-release-notes): API 37, Gradle >= 9.5.0, build-tools 36.0.0 |
| Gradle | 9.6.1 | Wrapper binary, checksum `9c0f7faeeb306cb14e4279a3e084ca6b596894089a0638e68a07c945a32c9e14` |
| compileSdk / targetSdk / minSdk | 37 / 36 / 26 | compileSdk 37 required by Compose 1.12; targetSdk stays 36 |
| JDK / bytecode | 21 / 17 | Toolchain 21; Java and Kotlin bytecode target 17 |
| KSP | 2.3.13 | [KSP 2.3.13](https://github.com/google/ksp/releases/tag/2.3.13) |
| Room | 2.8.5 | Room 2.x KMP (`androidx.room`), not Room 3 |
| SQLite bundled | 2.6.2 | `sqlite-bundled` plus the JVM jar's Linux JNI for host tests |
| Navigation | 2.10.0 | Navigation 2 typed routes |
| Lifecycle | 2.11.0 | Required by Navigation 2.10.0 |
| Coroutines | 1.11.0 | Matches the Ktor 3.6.1 POM |
| Serialization | 1.12.0 | [kotlinx.serialization 1.12.0](https://github.com/Kotlin/kotlinx.serialization/releases/tag/v1.12.0) |
| kotlinx-datetime | 0.8.0 | Clock and Instant come from kotlin.time |
| Ktor | 3.6.1 | Catalog aliases only. Not on any source-set classpath in Sprint 0 |
| Activity / core-ktx | 1.13.0 / 1.18.0 | Android entry |
| Robolectric | 4.17 | Host UI tests at SDK 36 |
| Roborazzi | 1.77.0 | Golden checks on `testDebugUnitTest` |

## Data

Room database `AsaLifeDatabase`, schema version 15 (migrations 1→15 are exported under `shared/schemas/`; WP2 added 13, WP4 14, WP6 15). The paragraphs below describe the original v1–v4 design, which still holds. Version 1 remains at `shared/schemas/io.github.tavantuan24.asalife.data.local.AsaLifeDatabase/1.json` and is migrated by `Migration1To2` without rewriting profile or gift rows. Versions 2 and 3 stay exported beside it. `Migration3To4` adds `equippedEyewearId`, `shop_items.roomSlot`, and `decoration_slots`. Its timestamp comes from the injected `TimeEnvironment`. A retired consumable refunds `min(remaining quantity, max(0, purchasedCount - consumedCount))` of the oldest purchases, so a gifted unit is never refunded (buy 1, eat it, receive 1 as a gift → 0). A durable refunds the first purchase once, and only when that purchase exists. The refund id is a new UUID; the idempotency key stays `refund:catalog_v4:<userId>:<itemId>`.

Tables: `user_profiles`, `wallet_transactions`, `app_settings`, `companion_states`, `quest_definitions`, `quest_progress`, `shop_items`, `inventory_entries`, `item_consumptions`, `decoration_slots`. There is no balance column. The coin total is `SUM(amountSigned)`.

`Migration1To2` keeps the Sprint 0 profile and gift. `Migration2To3` only creates `item_consumptions` (`userId`, `operationId`, `itemId`, `createdAt`, primary key user+operation) and `index_item_consumptions_itemId`. It does not rewrite profile, gift, quest, wallet, equipment, or inventory rows. v1 and v2 schema JSON stay exported. The database does not fall back to a destructive migration.

The first launch inserts one profile named Bạn, one +50 gift with key `gift:<profileId>:new-user-v1`, settings, an idle companion, three quest definitions, and twelve enabled shop rows. Prices are 150, 250, 80, 120, 30, 45, 60, 150, 100, 80, 120, and 200. The default look `outfit.default.v1` is not a shop row: an empty outfit slot draws it, because a price of 0 is rejected by the purchase contract. Food use inserts one receipt and decrements quantity by one in the same writer transaction. A caller cancelled while it waits for that writer, or before the transaction returns, rolls the debit or the decrement back. Repeated launches do not mint another gift or reset equipment, settings, claims, or inventory.

Daily quests use the user's local calendar date from an injectable `TimeEnvironment` (`kotlin.time.Clock` plus `kotlinx.datetime.TimeZone`). The reward key is `reward:<userId>:<questId>:<yyyy-MM-dd>:1` and does not include the zone. The three seeded quests pay 30, 20, and 50, so the daily reward budget is 100, separate from the gift. Purchases use `purchase:<userId>:<operationId>` and grant inventory in the same writer transaction.

## Signing

Release signing is attached only when `key.properties` exists at the repo root, with `storeFile`, `storePassword`, `keyAlias`, and `keyPassword`. A relative `storeFile` is resolved from the repo root. If the file is absent, release stays unsigned. Do not commit `key.properties`, `keys/`, or `*.jks`.

## Firebase for the Android release

The team's Firebase project registers Android package `io.github.tavantuan24.asalife`. `androidApp/google-services.json` is the Android client config. It is git-ignored: download it from Firebase Project settings and place it locally. Without it the build skips the Firebase Gradle plugins, so CI and fresh checkouts still build, but the release has no working Analytics or Crashlytics.

Crashlytics and Analytics collect data automatically in `release`. Advertising ID collection is disabled. `debug` excludes both SDKs.

On a test device, check automatic Analytics events in [DebugView](https://firebase.google.com/docs/analytics/debugview) and confirm a [test crash](https://firebase.google.com/docs/crashlytics/android/get-started) appears in Crashlytics after reopening the app. After publishing the signed AAB to Internal testing, link the app under Firebase **Project settings → Integrations → Google Play**. See the [required roles and steps](https://support.google.com/firebase/answer/6392038?hl=en).

Before the Play submission, update the privacy policy and Data safety disclosure. Analytics records automatic app interaction events, app-instance and device information, and approximate location derived from IP addresses. Crashlytics sends crash reports with stack traces, app state, device metadata, installation identifiers and Analytics breadcrumbs. Include the rest of the release's data flows in the disclosure. [Analytics data disclosure](https://support.google.com/analytics/answer/11582702) · [Crashlytics data disclosure](https://firebase.google.com/docs/android/play-data-disclosure#crashlytics)

## Tests

Every Test task reads `-PtestTz=<zone>` (default UTC), sets `user.timezone` and `asalife.expectedTestTz`, and records the zone as a task input.

Host persistence tests use a real file database and the Linux `libsqliteJni.so` extracted from `androidx.sqlite:sqlite-bundled-jvm`. They are not in-memory.

Goldens live in `androidApp/src/test/screenshots/` and are verified by default. Record only on purpose, then look at the PNGs before committing them:

```bash
./gradlew --no-daemon :androidApp:testDebugUnitTest -PtestTz=UTC -Proborazzi.test.record=true --rerun-tasks
```

`scripts/verify.sh` and CI never pass the record flag.

Per-zone copies of JUnit XML, HTML reports, and render output are written under `build/verification/`.

## Sprint 2

Offline character, the full shop, and food use. Asa has five states (idle, happy, sleepy, talking, celebrating) driven by a pure state machine and an injectable clock. Tap shows a short Vietnamese line immediately. Lines rotate and do not repeat the previous one. Animator duration scale 0 holds a still pose; a larger positive scale slows breathing and blinking. Inventory keeps the compact reaction above the scrolling list, including while eating.

Shop and inventory show each item's original artwork, price, and state: chưa mua, đã sở hữu, đang mặc, or a quantity for food. An unresolved purchase or food use disables the other actions. Only Retry restarts observation and reconciles that same operation. A normal tap never retries a different item.

Sprint 2 host verification was 139 shared tests and 40 androidApp tests. Current floors are in the Sprint 3 section.

## Assets

`scripts/sync-assets.sh` copies the runtime WebP and OGG files, plus the launcher mipmaps, from `art/asalife_assets_v3/`. `scripts/sync-assets.sh --check` fails when those copies drift. `./gradlew :androidApp:checkApkContents` and `:androidApp:checkApkContentsRelease` fail if the debug or unsigned release APK contains a WAV, a `master/` or `previews/` path, a `*_1024*` file, or a PNG outside `res/mipmap-*`. AndroidX notification 9-patches under `res/drawable*` (`notification_*` and `notify_panel_*`) are the one exception, because the app does not author them. `packaging.resources.excludes` does not filter `assets/`. `androidResources.ignoreAssetsPattern` keeps the AGP defaults (including `<dir>_*`) and appends the tokens in `scripts/apk-ignore-assets.txt`. Gradle and `scripts/check-apk-contents.py` both read that file. The tokens are `!*.wav`, `!*README.md` (so `assets/live2d/asa/README.md` stays out of the APK), and suffix matches such as `!*_1024.png`, `!*_1024.webp`, and `!*_1024.bin`. A token with both a leading and a trailing `*` is not a contains-match, so `!*_1024*` is rejected and is not part of the rule. Two composeResources probes (`asalife_probe_drop.wav`, `asalife_probe_1024.bin`) must stay out of the APK. `android.enableResourceOptimizations` and `android.r8.optimizedResourceShrinking` stay off so release packaging keeps drawable paths and the same PNG check still sees AndroidX notification 9-patches. The tasks print the APK size and do not fail on size. See `docs/ART_LICENSE.md` and `art/asalife_assets_v3/LICENSE_NOTES.md`.

## Sprint 1 checklist

- Schema v2 and a tested migration from the Sprint 0 profile and gift
- Quests tab: Thức dậy, Bắt đầu ngày, Mục tiêu cá nhân, with local-day state
- Wallet balance derived from the transaction log
- Shop: buy Nơ hồng or Váy hoa anh đào, equip from Kho đồ, Home sprite updates and survives reopen
- Host tests for rewards, caps, midnight, DST, concurrent purchase, and file reopen
- Gate 1 Compose flow and Roborazzi goldens for Quests, Shop, and Home with the sakura outfit

Record Sprint 1 goldens only on purpose, then inspect the PNGs:

```bash
./gradlew --no-daemon :androidApp:testDebugUnitTest \
  --tests io.github.tavantuan24.asalife.Sprint1RenderTest \
  -PtestTz=UTC -Proborazzi.test.record=true --rerun-tasks
```

Goldens: `androidApp/src/test/screenshots/quests_light.png`, `quests_dark.png`, `shop_light.png`, `shop_dark_large_font.png`, `home_outfit_light.png`, `home_outfit_dark.png`.

Those Sprint 1 checks were 64 shared tests and 19 androidApp tests. Current counts are in the Sprint 2 section. `scripts/verify.sh` deletes the current zone archive before copying fresh reports.

Not in this sprint: focus timer, daily review, full catalog UI, alarms, overlay, chat, network, or API keys. Onboarding remains later. Device installation is still pending.

## Sprint 0 checklist

- Gradle wrapper 9.6.1, `androidApp`, `shared`, `iosApp` skeleton
- Vietnamese Material3 shell: Trang chủ, Nhiệm vụ, Cửa hàng, Trò chuyện, plus Báo thức and Cài đặt
- Profile plus one idempotent newbie gift, shown on Home
- Original Asa with five expressions and a separate outfit layer
- `scripts/verify.sh` and `.github/workflows/android.yml`

Not in this sprint: onboarding, quests, wallet commands, shop, inventory, alarms, overlay, chat, network, or API keys.

## Sprint 3

Real alarms, as specified in `docs/plans/SPRINT_3_PLAN.md`. Room schema is version 5 (alarms, sessions, misses, and reward claims), with a tested migration from version 4. The repository accepts at most 10 alarms and rejects the 11th.

Exact alarms use `SCHEDULE_EXACT_ALARM` only after a consent screen, then `AlarmManager.setAlarmClock`. Denial, or a `SecurityException`, falls back to `setAndAllowWhileIdle`. That alarm can be late, and on API 31+ it may only be allowed to post a notification. The list and the consent screen say so. “Đã đặt chính xác” appears only when exact scheduling is actually granted. `USE_EXACT_ALARM` and an accessibility service are not used. Sprint 3 did not request overlay permission. See `docs/alarms.md`.

Snooze is 5 minutes, at most 3 times. A ring stops after 10 minutes, both in the process and with an AlarmManager timeout. Dismiss from a ring, or while a snooze is still pending after the alarm has rung, pays the daily wake reward once when there were at most 3 snoozes. A fourth snooze, a timeout, a missed alarm, or an alarm created or edited less than 5 minutes before it rings pays nothing. Exactly 5 minutes is eligible. A manual clock change onto a new local day still pays that new day once. A powered-off miss posts “Báo thức bị lỡ”, does not catch up the ring, and arms the next occurrence. After a fire, the next occurrence is armed even if the process stays alive.

The ring is a foreground service of type `mediaPlayback` only. `setAlarmClock` is already exempt from the background foreground-service start limit, so `systemExempted` is not used. It plays the bundled chime and greeting with alarm-usage audio from a copy in device-protected storage, holds a partial wake lock, and opens a full-screen activity when that is allowed. If the foreground start is refused, an alarm-usage notification with `FLAG_INSISTENT` keeps ringing until dismiss, snooze, or the 10-minute timeout. If full-screen intent is revoked, the screen warns that the alarm may not appear on the lock screen, and the service still plays sound. If the process dies, the AlarmManager timeout still ends the session and no reward is written. That timeout uses `setExactAndAllowWhileIdle` when exact alarms are allowed, and does not call `setAlarmClock`. The activity cannot claim a reward by itself. Direct Boot stores the next trigger in device-protected storage, re-arms on `LOCKED_BOOT_COMPLETED` and `QUICKBOOT_POWERON`, and defers the reward until the user unlocks. Before unlock the notification and ringing screen show the time and “Báo thức”, not the alarm label. Dismissing a pending snooze pays once, on the local date of the dismiss. See `docs/alarms.md`.

Nearest-neighbor filtering is used for every integer sprite scale. Smoothing is only for a fractional scale under 2. On Home, the three action buttons share one height, including when a large font wraps “Mở kho đồ” onto two lines.

A catalog refund that would overflow `Long` clamps to `Long.MAX_VALUE`, so the migrated database can still open. Eaten units count as the oldest purchased units first.

Sprint 3 host verification required 176 shared tests and 67 androidApp tests in each of UTC, Asia/Saigon, and America/Los_Angeles.

Gate 3 on a locked screen, Doze, reboot, a full-screen-intent revoke, and airplane mode has not been run here. There is no device in this environment. That part of Gate 3 is pending hardware.

## Sprint 4

Floating Asa, as specified in `docs/plans/SPRINT_4_PLAN.md`. Room schema is version 6. `Migration5To6` adds `floatingAsaEnabled` (default off), `bubbleSize`, `bubbleEdge`, and `bubbleYFraction` to `app_settings`. Existing rows stay.

The bubble is off until the user turns it on in Settings, reads the Vietnamese explanation, and grants “Display over other apps” (`SYSTEM_ALERT_WINDOW` via `Settings.ACTION_MANAGE_OVERLAY_PERMISSION`). Declining or revoking that permission does not crash the app, and Home, quests, shop, and alarms keep working. There is no Accessibility Service and no screen reading. The bubble is not shown on the lock screen: screen off hides it, and it returns on unlock, or when the screen turns on with the keyguard already unlocked, only while it is still enabled and permitted.

The drawing window is a foreground service of type `specialUse`, with a persistent low-importance notification. `POST_NOTIFICATIONS` is requested when the bubble is turned on. If that permission is denied, the bubble still runs and can be hidden or stopped from the bubble or from Settings. Before a Play release, the special-use foreground service must be declared in Play Console with the same subtype text as the manifest property `android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE`, plus a demo video. That console step is not part of this code change.

The bubble does not start after reboot or an app update. It starts only when the user opens AsaLife and the saved toggle is on and the overlay permission is still granted. It hides while AsaLife is in the foreground and comes back when the app is in the background, unless the user chose Hide. Tap opens Open app, Quests, Alarms, Hide, and Stop. A tap does not change the coin ledger. Size (72/96/128 dp) and the saved edge plus vertical fraction are restored and clamped to the current screen, rotation, and insets.

Host verification expected 199 shared tests and 86 androidApp tests in each of UTC, Asia/Saigon, and America/Los_Angeles. It covers the state machine, position clamp, migration, consent UI, service window flags, manifest (including the absence of an accessibility service), notification actions, quick actions, ledger unchanged, no boot auto-start, and foreground hide. Gate 4 items that need a real phone are still pending. There is no device in this environment.

## Sprint 6

Live2D on Home, as specified in `docs/plans/SPRINT_6_LIVE2D_PLAN.md`. Room schema is version 8. `Migration7To8` adds `characterRenderMode` (`LIVE2D` by default) to `app_settings`. Settings can switch back to the sprite. Host tests and goldens keep the sprite path. The Live2D golden is a fake composable, not a GL capture.

Cubism SDK for Java 5-r.5 is vendored as `:live2d-framework`. Cubism Core is the committed AAR `third_party/live2d/CubismSdkForJava-5-r.5/Core/android/Live2DCubismCore.aar` (`libLive2DCubismCoreJNI.so`). `abiFilters` are `arm64-v8a` and `x86_64` only. 32-bit devices do not install the APK. Home prefers the natural-v5 Asa export at `assets/live2d/asa/Asa.model3.json` when `asalife.live2d.preferAsa` is true (the default). Hiyori stays packaged as the fallback when that file is missing or the flag is false. See `docs/live2d.md`, `third_party/live2d/NOTICE.md`, and `docs/THIRD_PARTY_NOTICES.md`.

The floating bubble stays a sprite. No device or emulator was used for the Live2D animation. Host verification expected 228 shared tests and 127 androidApp tests in each of UTC, Asia/Saigon, and America/Los_Angeles.

## Sprint 6.5

Hardening for leftover Sprint 5 and Sprint 6 issues, as specified in `docs/plans/SPRINT_6_5_HARDENING_PLAN.md`. The expanded bubble window stays on screen. Tab changes no longer resize the NavHost. Tab labels stay on one line at a large font. Live2D shutdown waits at most 500ms, does not release a SurfaceTexture while GL may still use it, and a second shutdown does not wait. A stage that fails to build falls back to the sprite. No device was used for this pass.

## Sprint 7

Text chat on Home, as locked in the Sprint 7 decisions. Room schema is version 9. `Migration8To9` adds `installId`, `chatPrivacyAccepted`, and `ttsAutoRead` to `app_settings`, plus a local `chat_messages` table. The project server is the `:server` Ktor module. It stores turns by `installId` in SQLite and calls an OpenAI-compatible model. There is no auth, no streaming, and no `GET` history. `DELETE /v1/chat/history` clears the server copy. The contract is `docs/api/chat-v1.yaml`. Run notes are in `server/README.md`.

The app sends chat only after a one-time privacy sheet. If the server or the provider fails, Asa answers from a local script. Android TTS speaks Vietnamese (`vi-VN`) on the device. There is no microphone and no server TTS. Debug cleartext is limited to `10.0.2.2` and `13.237.70.220`. Release builds block cleartext and call `https://13-237-70-220.sslip.io` (Caddy in front of the server, see `server/README.md`), sending the app key from `asalife.chat.appKey` in `local.properties`. Debug `BuildConfig.CHAT_BACKEND_URL` defaults to `http://13.237.70.220:8080`. `local.properties` can set `asalife.chat.backendUrl=http://10.0.2.2:8080` for the emulator.

The server has no auth. It binds `127.0.0.1` unless `BIND_HOST` is set. Do not publish port 8080 to the internet with a real provider key. That is a deploy blocker until the listener is locked down or a later sprint adds auth and TLS. Details are in `server/README.md`.

No device or emulator was used for this pass. Gate 7 on a phone (real reply, offline fallback, privacy once, delete, TTS, cleartext) is still pending. Host verification expects 238 shared tests and 128 androidApp tests in each of UTC, Asia/Saigon, and America/Los_Angeles.

## Next

Do not use `USE_EXACT_ALARM` or an accessibility service. Overlay is only the consented `SYSTEM_ALERT_WINDOW` path above. Outfit on the Live2D rig is still later. Streaming chat, auth, and certificate pinning are later.

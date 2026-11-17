# AsaHome QA Plan

Status: Wave 0 plan only. This document describes how AsaHome will be tested. It is not a test report.

Branch: `agent/08-qa`  
Base: `main` at `6fec447` (`6fec447e26dd7a09e8275d1d938ff3c8b86eca60`, PR #27 merge)  
Worktree: `/workspace/asahome-08` (separate from Agent 01 at `/workspace/asahome-01`)  
Authoring date: 2026-11-16 (Asia/Bangkok)

This plan was written from a repository inspection of `6fec447`. Agent 08 did **not** run Gradle, `scripts/verify.sh`, lint, or APK assembly in Wave 0, so that work would not contend with Agent 01's baseline build and Godot embedding PoC. Counts below are from source annotations and script text, not from a fresh JUnit run. Do not treat them as executed results.

Godot is not present on `6fec447`. Architecture contracts (`ASAHOME_API_CONTRACT.md`, data schema, engine choice) are not frozen yet. Test names and package paths for new AsaHome code should be aligned to the approved contracts when Agent 01 lands them. Until then, treat the placement rules in this plan as binding and the exact class names as provisional.

---

## 1. Existing test infrastructure (as of 6fec447)

### 1.1 Modules and source sets

| Source set | Role | Frameworks (from Gradle + imports) | Kotlin files | `@Test` annotations counted |
|---|---|---|---:|---:|
| `shared/src/commonTest` | KMP unit / ViewModel / domain tests | `kotlin.test`, `kotlinx-coroutines-test`, `ktor-client-mock` | 61 | 364 |
| `shared/src/androidHostTest` | Host-side Room, migrations, wallet, Android resource tests | `kotlin-test-junit`, JUnit 4.13.2, Robolectric 4.17, `androidx.test.core` 1.7.0, `androidx.room:room-testing` 2.8.5 | 44 (includes fixtures with 0 tests) | 133 |
| `androidApp/src/test` | JVM unit + Compose UI + Roborazzi goldens | JUnit 4, Robolectric, `androidx.test.core`, `ui-test-junit4`, Roborazzi 1.77.0, WorkManager testing, `kotlin.test` | 98 | 436 |
| `server/src/test` | Chat/schedule backend | `kotlin-test-junit`, Ktor test host | 4 | 18 |
| `scripts/test_check_apk_contents.py` | APK pack policy unit tests | Python 3 | 1 | (Python tests, not JUnit) |
| **Total Kotlin test files / `@Test`** |  |  | **207** | **951** |

There is **no** `androidApp/src/androidTest`, **no** `shared` instrumented source set, **no** `iosTest`, and **no** Macrobenchmark / JankStats module. Compose UI tests run as Robolectric host tests (`testOptions.unitTests.isIncludeAndroidResources = true`), not on a device.

`shared` enables host tests with:

```kotlin
withHostTestBuilder {
    sourceSetTreeName = "test"
}
```

That trees `commonTest` under `:shared:testAndroidHostTest`. The official shared suite is therefore common + host in one Gradle task. On Linux, iOS compile/link/test tasks are disabled in `shared/build.gradle.kts`.

Room schemas (`shared/schemas/.../AsaLifeDatabase/1.json`–`15.json`) are on the `androidHostTest` resource path so `MigrationTestHelper` can validate them. Current database version is **15** (`AsaLifeDatabase`).

No `@ParameterizedTest` / `@RepeatedTest` / `@Theory` usage was found. Annotation counts should match leaf JUnit methods one-for-one, aside from any runtime filtering.

### 1.2 Official verification: `scripts/verify.sh`

This is the CI and local quality gate. It requires JDK 21 and `ANDROID_HOME`, then:

1. `bash scripts/sync-assets.sh --check` — runtime assets vs `scripts/asset-whitelist.txt`.
2. `python3 scripts/test_check_apk_contents.py`.
3. Presence checks for Live2D license/notice files and `Live2DCubismCore.aar`. Fails if CMake/JNI sources appear under `androidApp` or `third_party/live2d`.
4. One Gradle invocation:

   `./gradlew --no-daemon build :server:test :androidApp:assembleDebug :androidApp:assembleRelease :androidApp:checkApkContents :androidApp:checkApkContentsRelease`

   The root `build` task already depends on `:androidApp:lint` (`abortOnError = true`), `:shared:testAndroidHostTest`, and `:androidApp:testDebugUnitTest` (default timezone only, then overwritten by the matrix below).
5. Timezone matrix (see §1.3).
6. JUnit XML parsed against `scripts/required-tests.txt`. Evidence is copied to `build/verification/`.

### 1.3 Timezone matrix

Root `build.gradle.kts` applies to every `Test` task:

- `-PtestTz=<id>` (default `UTC`) must be a valid `ZoneId`.
- `user.timezone` and `asalife.expectedTestTz` are set to that id.
- Robolectric needs a fixed set of `--add-opens` / `--add-exports` JVM args (already configured).

`scripts/verify.sh` clears previous results and reruns, with `--rerun-tasks`, for:

- `UTC`
- `Asia/Saigon`
- `America/Los_Angeles`

Each zone must report zero failures, zero errors, and zero skipped tests. Contract tests live in:

- `shared/src/androidHostTest/.../TestTimezoneContractTest.kt`
- `androidApp/src/test/.../TestTimezoneContractTest.kt`

AsaHome tests that touch calendars, “today”, quest reset, or purchase timestamps must be written against `TimeEnvironment` / the existing clock providers so they stay green in all three zones.

### 1.4 `scripts/required-tests.txt` and floors

Format: one line per test, `shared` or `app`, then `fully.qualified.ClassName|methodName`.

At `6fec447` the file has **910** entries: **477** `shared` and **433** `app`.

`verify.sh` also enforces:

- `shared` leaf test count **≥ 478**
- `androidApp` leaf test count **≥ 436**
- A hardcoded set of required method names (`REQUIRED_SHARED`, `REQUIRED_APP`) and `COMMON_CLASSES` that must appear in the shared JUnit XML.
- Every pair listed in `required-tests.txt` must be present.

The annotation count (497 shared / 436 app) is higher than the named required list (477 / 433). That gap is expected when tests land without a matching `required-tests.txt` line; the floors still rise over time. When AsaHome tests are added:

1. Add every new host-visible method to `scripts/required-tests.txt`.
2. Raise the floors in `scripts/verify.sh` to the new actual counts after a real matrix run.
3. Add any new always-on contract tests to the hardcoded sets only when they must never disappear.

A prior merge note for `6fec447` reported 497 shared + 436 androidApp with 0 failures. That run was **not** repeated in this Wave 0 pass.

### 1.5 Lint and APK content checks

- **Lint:** `:androidApp:lint` with `abortOnError = true`. No lint baseline file is in the tree. New Android / Compose / Godot host code must be lint-clean.
- **`checkApkContents` / `checkApkContentsRelease`:** `scripts/check-apk-contents.py` on the universal debug and unsigned universal release APKs.
  - Forbids `master/`, `previews/`, WAV, `*_1024.*`, and README tokens listed in `scripts/apk-ignore-assets.txt`.
  - **PNG files are forbidden outside `res/mipmap-*`**, with exceptions only for AndroidX notification drawables and `assets/live2d/*.png`.
  - Requires Cubism Core `libLive2DCubismCoreJNI.so` for `arm64-v8a` and `x86_64`, uncompressed, 16 KB ELF-aligned and 16 KB zip-aligned.
  - **Prints APK size but does not fail on size** (existing decision D4). Size is still recorded as a quality-gate metric for AsaHome.
- ABI splits: `arm64-v8a`, `x86_64`, plus a universal APK. `minSdk 26`, `compileSdk 37`, `targetSdk 36`. Device APK for the POCO F5 should be the `arm64-v8a` split; the checker inspects the universal APK.

**Implication for AsaHome art:** isometric furniture exported as PNG under a new `assets/asahome/` path will fail `checkApkContents` unless the checker (and any ignore-assets rules) is explicitly extended under Main Orchestrator approval, or assets ship as WebP (the current Compose/art convention). Godot native libraries will need the same 16 KB alignment policy as Cubism if they are packaged in the APK.

### 1.6 CI

`.github/workflows/android.yml` runs on every push and pull request: JDK 21 Temurin, Android SDK `platforms;android-37.0` and `build-tools;37.0.0`, then `bash scripts/verify.sh`, and uploads `build/verification` plus APK / Roborazzi / test reports.

GitHub Actions on this repository is often **billing-blocked**. Do not rerun CI to “make it green.” Local `scripts/verify.sh` is the official evidence until billing is restored.

### 1.7 Reusable product hooks AsaHome must not break

- **Single currency:** `RoomWalletRepository` / `WalletDao.observeBalance` (ledger sum of `wallet_transactions`). `PurchaseItemUseCase` and `ShopRepository.purchase(userId, itemId, operationId)` return `PurchaseResult` (`Purchased`, `AlreadyPurchased`, `AlreadyOwned`, `InsufficientFunds`, `InvalidItem`, `InvalidOperation`). Host coverage already includes `PurchaseAtomicityTest` (exact balance, insufficient funds, idempotent retry, concurrency, rollback) and `WalletLedgerTest`. AsaHome must reuse this wallet. A second currency is out of scope and would be a QA reject.
- **Existing shop item types:** `ItemType.KNOWN` is `OUTFIT`, `ACCESSORY`, `FOOD`, `DECORATION`. House and furniture catalog types are not in that set yet. Adding them is an Agent 06/07 contract change and needs tests that existing outfit/decor purchases still work.
- **Existing 2D room decor (not AsaHome):** `DecorationSlotEntity` (`decoration_slots`: `userId`, `slot`, `itemId`), `RoomLayout`, and `RoomDecorUiTest`. This is slot-based decoration in Góc Asa, not an isometric grid. AsaHome furniture positions must not overwrite or be confused with these slots. Both systems stay in the regression pack.
- **Floating Asa:** `FloatingAsaScheduleAppearanceTest`, `FloatingAsaScheduleSpriteTest`, `FloatingAsaStateMachineTest`, `FloatingAsaViewModelTest`, plus androidApp overlay / golden / “taps do not change wallet” tests. PR #27 motions are on this main tip.
- **Ami offline voice:** `AmiPackTest` (22), `AmiTextTest` (17), `AmiPipelineThreadTest` (7), `SelectingSpeechEngineTest` (9), `ExclusiveEngineTest` (6), `C4FinalProcessorTest` (1), settings goldens / theme tests. Ami data must not be link-shared; only the ONNX pack `app_offline_pack_v1` is public.
- **Navigation:** four tabs — **Hôm nay**, **Việc nhỏ**, **Lịch**, **Góc Asa**. `NavigationTest` covers tab switch, back-to-home, and bubble routes. AsaHome entry must be covered here without breaking those cases.

---

## 2. Test strategy by area

Legend: **C** = `shared` `commonTest` (pure Kotlin, runs inside `:shared:testAndroidHostTest`). **H** = `shared` `androidHostTest` (Room / file DB / Robolectric). **A** = `androidApp` `src/test` (Compose + Roborazzi). **S** = `server` tests (only if chat/schedule contracts change). **M** = manual on the POCO F5 (HyperOS), using the script in §5. **I** = instrumented `androidTest` — **not in the tree today**; add only with Main Orchestrator approval of new source sets / dependencies.

Until contracts are frozen, implement tests against the approved KMM APIs, not against Godot internals. Kotlin is the source of truth for currency, inventory, and persistence. Godot (or a Compose Canvas fallback) must not write wallet or authoritative inventory rows on its own.

### 2.1 Economy — atomic purchase and insufficient balance

| Case | Layer | Notes |
|---|---|---|
| House or furniture purchase debits the **existing** ledger once and records ownership in the same transaction | H (extend the `PurchaseAtomicityTest` / use-case style) | Exact balance commits; overspend is impossible |
| `InsufficientFunds` leaves balance, inventory, and ownership unchanged | C + H | Mirror `insufficientFunds_unknownDisabledAndInvalidPrice_leaveStateUnchanged` |
| Idempotent `operationId` retry after process reopen does not double-charge | H | Existing purchase idempotency pattern |
| Concurrent taps / two items competing never overspend | H | |
| Invalid or unknown catalog id → `InvalidItem`, no debit | C + H | |
| Starter Room is free and granted once; paid houses use placeholder prices (1500 / 6000 / 20000 / 60000) only as catalog data | H | Prices are balancing placeholders, not hardcoded assertions forever — assert against the catalog |
| Buying a house does not grant furniture the user did not pay for | H | |
| Existing outfit / food / decoration purchases still pass | H + A | Regression of `PurchaseAtomicityTest`, `ShopViewModelTest`, `ShopInventoryUiTest` |
| No second wallet table, balance column, or currency type | H + review | QA reject if introduced |

### 2.2 Ownership

| Case | Layer |
|---|---|
| User can own multiple houses; only one is active | C + H |
| Switch active house; locked houses cannot be selected | C + H + A |
| Cannot place furniture in a house the user does not own | C + H |
| Cannot start a paid renovation on an unowned or ineligible house | C + H |
| Active house and ownership set survive process death (see §2.7) | H |

### 2.3 Inventory

| Case | Layer |
|---|---|
| Purchased furniture appears in AsaHome inventory, not necessarily as 2D `DECORATION` slots | C + H |
| Placing an item moves or flags it as in-room without duplicating the owned row | C + H |
| Removing furniture returns it to inventory and clears the cell | C + H |
| Consumable / wearable shop inventory is unchanged by AsaHome placement | H + A |
| 2D `decoration_slots` rows are untouched by isometric place/remove | H |

### 2.4 Placement — grid, rotation, collision

| Case | Layer |
|---|---|
| Snap to isometric grid; reject off-grid or out-of-room coordinates | C |
| 90° rotation only where the catalog marks the object as rotatable; non-rotatable objects ignore or reject rotate | C |
| Occupied cells and wall/door footprints cannot overlap | C |
| Preview vs commit: invalid preview never writes persistence | C + H |
| Move existing object: old cells free, new cells validated atomically | C + H |
| Room-size differences (Starter / Studio / Apartment / Townhouse / Villa) use the catalog layout, not a single hardcoded grid | C |
| Depth / draw order is a renderer concern; the model still exposes a stable cell + height/layer so tests can assert occupancy independently of pixels | C |

Prefer pure Kotlin grid/collision tests in `commonTest` so they do not depend on Godot or Compose.

### 2.5 Pathfinding and Asa movement

| Case | Layer |
|---|---|
| Four directions; tap-to-move path stays on walkable cells | C |
| Blocked cells (furniture, walls) are avoided; no path returns a clear failure, Asa stays put | C |
| Interaction points for bed / sofa / desk-or-bookshelf are reachable only when the matching furniture is placed | C |
| At least three interactions: sleep on bed, sit on sofa, read at desk or bookshelf | C + M |
| Idle / walk animation keys exist for all four directions (asset manifest test) | C or H (asset resources) |
| Visual depth sorting of Asa vs furniture | M (and A only if the Compose fallback is chosen) |

Godot-specific steering is validated on device. The grid path API stays unit-tested in KMM.

### 2.6 Engine bridge contract (serialization and versioning)

Add tests only after Agent 01 freezes the versioned Kotlin ↔ Godot (or Compose fallback) contract. Suggested `commonTest` (JSON / kotlinx.serialization, no engine):

- Current schema version encodes and decodes a representative snapshot (active house, placed furniture, Asa cell, camera if in contract).
- Older supported versions migrate or are rejected with a typed error; newer / unknown versions are rejected and do not mutate Kotlin state.
- Malformed payloads never debit the wallet or change inventory.
- Commands that would change currency or authoritative inventory from the engine side are rejected; only Kotlin use-cases may do that.
- Bidirectional fixture: Kotlin → engine message → Kotlin parse round-trip is lossless for declared fields.

Lifecycle (process background / resume, navigate away from AsaHome, return) is **M**, plus any host test the PoC makes practical. Wave 0 cannot yet assert that Godot embeds cleanly — that is Agent 01's PoC evidence.

### 2.7 Persistence — save / load / restart, Room 15 → 16

Assumption to confirm with Agent 07: AsaHome tables ship as **Room version 16** (current is 15). If the approved schema uses a different bump, keep the same test pattern and rename accordingly.

Required host tests, following `Migration14To15Test` / `SeedPersistenceTest`:

- `Migration15To16Test` uses `MigrationTestHelper` + `BundledSQLiteDriver` + exported `16.json`.
  - v15 fixture with profile, ledger gift/balance, shop inventory, `decoration_slots`, alarms, chat settings, and schedule rows **survives**.
  - New house / furniture / placement / upgrade tables exist with expected defaults.
  - Foreign keys and existing balances are intact.
  - Failed migration does not leave a half-upgraded file (follow existing retry/rollback tests).
- Update every `addMigrations(...)` list (Android factory, iOS factory if applicable, `FileDatabaseFixture`, older migration tests) so a v1 or v15 file still opens at the new version.
- Save/load: place furniture, rotate, switch house, complete one upgrade, kill the database connection, reopen, assert positions, rotations, inventory, active house, and room appearance are byte-for-byte / field-for-field equal. No coordinate drift.
- Navigation away and back (A + M) does not reset placement.
- Background / foreground (M) does not corrupt or duplicate rows.

### 2.8 House catalog, projects, and renderer (functional)

| MVP rule (spec §5 / §8) | Layer |
|---|---|
| At least three purchasable house types with distinct layouts or sizes (catalog has five names: Starter Room, Cozy Studio, Modern Apartment, Townhouse, Dream Villa; Starter may be free) | C + H + M |
| At least 30 usable furniture / decoration assets in the AsaHome catalog, licensed and in the asset manifest | H or asset-pipeline test + review of license doc |
| Zoom and pan; no free camera rotation in MVP | M (A if Compose fallback) |
| Renovation projects: expand room, change floor, change wallpaper, unlock balcony, unlock additional room, upgrade furniture — cost + unlock rules | C + H |
| Project costs debit the same wallet; unlock conditions integrate with existing quests/goals where the contract says so | H |

### 2.9 Regression of existing features

Every AsaHome merge into the integration branch must still pass the full `scripts/verify.sh` matrix. In addition, explicitly watch:

| Area | Representative existing tests |
|---|---|
| Floating Asa schedule / drag motions, overlay lifecycle, wallet-neutral taps | `FloatingAsaScheduleAppearanceTest`, `FloatingAsaScheduleSpriteTest`, `FloatingAsaStateMachineTest`, `FloatingAsaGoldenTest`, `BubbleTapNoRewardTest`, `FloatingAsaServiceTest`, `ForegroundVisibilityTest` |
| Ami offline voice pack, pipeline threading, exclusive engine, settings UI | `AmiPackTest`, `AmiPipelineThreadTest`, `AmiTextTest`, `ExclusiveEngineTest`, `SelectingSpeechEngineTest`, `C4FinalProcessorTest`, `AmiSettingsGoldenTest`, `AmiVoiceSettingsThemeTest` |
| Shop, inventory, 2D room decor, corner navigation | `ShopViewModelTest`, `InventoryViewModelTest`, `ShopInventoryUiTest`, `RoomDecorUiTest`, `WearAndRoomRenderTest`, `NavigationTest.ownedAndShop_shareCornerRoot_andBackReturnsHome` |
| Wallet / quests / alarms / schedule / timezone | `WalletLedgerTest`, `RewardIdempotencyTest`, `DailyQuestPolicyTest`, alarm session tests, `TimeEnvironmentTest` |
| Live2D home character | existing Live2D loader / slot UI / goldens |
| Onboarding, settings, chat | existing WP / sprint tests; server tests only if the chat API changes (it should not for MVP) |

Do not remove or skip goldens to land AsaHome. New AsaHome screens should add Roborazzi goldens (light/dark, default and large font, 360×640 and 411×891 where other WP shots already do) once UI is stable.

### 2.10 What stays manual / on-device only

The host suite cannot certify GL/Godot rendering, HyperOS overlay + Godot lifecycle together, TalkBack on a phone, or real-frame pacing. Those stay on the POCO F5 script in §5. Historical `docs/KNOWN_ISSUES.md` already records that this development environment has no reliable emulator/KVM; do not invent emulator results.

---

## 3. Quality-gate checklist (spec section 8)

Do **not** mark the AsaHome MVP complete unless every row is `PASS` with the evidence named here. “Not run” and “blocked” are valid intermediate states. Fabricated FPS, memory, or device notes are a process failure.

| Gate (spec §8) | Evidence required | Default layer |
|---|---|---|
| **Architecture — KMM remains intact** | `shared` still has `commonMain` / `commonTest` / `androidHostTest` / iOS targets; no Android-only business rules for economy or persistence; `scripts/verify.sh` PASS on the integration commit | Review + verify.sh |
| **Architecture — Godot integration works reliably** *or* approved Compose Canvas fallback with a recorded decision | Agent 01 PoC report: embed in the existing app, bidirectional bridge, lifecycle, Gradle integration, navigate in and out, background without crash. If Godot is rejected, the decision log plus an equivalent Compose PoC | PoC + M |
| **Architecture — engine bridge works both ways** | Contract tests in §2.6 PASS; on-device log of Kotlin→engine and engine→Kotlin messages for place, move, and one interaction | C + M |
| **House — ≥ 3 house types** | Catalog test lists at least three distinct layouts/sizes; device walkthrough of each owned type | C/H + M |
| **House — ≥ 30 furniture assets** | Manifest count ≥ 30, each with license metadata; APK or pack actually contains them | Asset test + `checkApkContents` log |
| **House — placement works** | §2.4 unit tests PASS; device: drag, snap, move, remove | C + M |
| **House — rotation works for supported objects** | Unit tests for supported vs unsupported; device rotate 0/90/180/270 where allowed | C + M |
| **House — collision validation works** | Overlap rejected in unit tests and on device | C + M |
| **Asa — four-direction movement** | Path/unit tests + device recording or checklist | C + M |
| **Asa — obstacle avoidance** | Pathfinding tests with blocked cells; device confirmation | C + M |
| **Asa — ≥ 3 furniture interactions** | Sleep / sit / read covered automatically where possible and executed on device | C + M |
| **Asa — correct visual depth sorting** | On-device observation (screenshots) against a known overlapping layout; host pixel tests only if Compose fallback | M (A if Compose) |
| **Economy — existing currency reused** | Code review + tests using `ShopRepository` / wallet ledger; no new balance store | H + review |
| **Economy — purchase validation works** | Atomic / insufficient / invalid cases PASS | C + H |
| **Economy — inventory updates correctly** | Purchase and place/remove tests PASS | C + H |
| **Economy — house ownership persists** | Reopen-database and process-restart tests + device force-stop | H + M |
| **Persistence — save/load after restart** | Host reopen tests + device force-stop / cold start | H + M |
| **Persistence — no furniture position corruption** | Exact cell/rotation equality after restart and after migration | H + M |
| **Persistence — migration strategy exists** | `Migration15To16Test` (or the approved bump) PASS; schema JSON exported | H |
| **Quality — Android release build succeeds** | `:androidApp:assembleRelease` and `checkApkContentsRelease` PASS; command, SHA, and log path recorded | verify.sh / local log |
| **Quality — no unresolved critical bugs** | Open-bug list empty of crashers / data-loss / economy exploits | Tracker in `ASAHOME_STATUS.md` |
| **Quality — no known critical memory leaks** | §4 memory session on POCO F5: no unbounded growth over the standard scene; leaks filed or PASS | M |
| **Quality — performance benchmarked on representative devices** | §4 report from the POCO F5 (only real device available). Mid-range 60 FPS target is measured there. The “no sustained < 30 FPS on supported lower-end devices” clause is **blocked** until a lower-end device is provided — do not mark that sub-gate PASS on POCO F5 data alone | M |
| **Quality — all criteria have actual test evidence** | This checklist filled with commit hashes, Gradle commands, JUnit counts, APK paths, and device notes — never placeholders | Report |

CI green is desirable but **not** required while Actions is billing-blocked. Local `scripts/verify.sh` plus the device script substitute, and the report must say so.

---

## 4. Performance plan

### 4.1 Targets

- Mid-range: **60 FPS** as the design target (not a brief spike — a sustained average in the scenes below, with no long jank trains).
- Lower-end: **no sustained stretch below 30 FPS**. *No lower-end handset is in the project inventory today.* Record this as a residual risk until a device is named and tested.
- Combined with existing Live2D, Ami ONNX, and floating Asa, memory must stay within a budget agreed after the first instrumented session (historical floating-Asa peak was about 42 MB for motions alone; the combined number is unknown and must be measured, not guessed).
- APK: record universal and `arm64-v8a` debug/release sizes. `check-apk-contents.py` already prints `bytes=`. Fail a *budget* only if the orchestrator sets one; the script itself will not fail on size.

### 4.2 Only real device

**POCO F5, HyperOS**, the owner's phone. Snapdragon 7+ Gen 2 is upper mid-range; treat it as the mid-range 60 FPS witness, not as a low-end witness.

The development box historically has no reliable emulator (see `docs/KNOWN_ISSUES.md`). Do not substitute unverified emulator numbers.

### 4.3 How to measure FPS

Record the exact command, app build SHA, scene, duration, and whether the overlay / Ami / Live2D were on.

**Android (both Godot and Compose fallback):**

1. Install the `arm64-v8a` debug (or release, if that is the candidate) APK.
2. `adb shell dumpsys gfxinfo io.github.tavantuan24.asalife reset` then play the scene, then `adb shell dumpsys gfxinfo io.github.tavantuan24.asalife` and keep `Total frames`, `Janky frames`, and frame histogram / `50th/90th/95th` if present.
3. Optional: `adb shell dumpsys SurfaceFlinger --latency <window>` during a walk + pan scene.
4. Optional: system trace (`perfetto` / Android Studio Profiler) for a 10–20 s walk.

**Godot path (if embedded):**

- Sample `Engine.get_frames_per_second()` or `Performance.get_monitor(Performance.TIME_FPS)` every second for at least 30 s per scene, write a CSV through the bridge or logcat with a stable tag (for example `AsaHomePerf`).
- Report average, 1% low, minimum, and seconds spent below 30 FPS and below 55 FPS.

**Compose Canvas fallback:**

- Prefer `jankStats` (if added, orchestrator-approved dependency) or the same `dumpsys gfxinfo` path.
- A Macrobenchmark module is not in the tree; do not add it in Wave 0. Revisit in Wave 4 only if host + `dumpsys` evidence is not enough.

### 4.4 Memory and leaks

On the same build and scenes:

- `adb shell dumpsys meminfo io.github.tavantuan24.asalife` after a cold start, after 3 minutes of walking/placing, after 10 AsaHome open/close cycles, and after a background/resume.
- Record PSS / Java heap / native / graphics.
- Android Studio heap dump if PSS grows more than a small noise band across open/close cycles, or if Godot/ONNX native rises without returning.
- Watch the combination: AsaHome + Home Live2D + Ami utterance + floating Asa visible.

### 4.5 Standard scenes (all must be timed)

1. Empty Starter Room, idle Asa, no zoom changes (baseline).
2. A room with at least 30 placed objects, pan and zoom for 30 s.
3. Tap-to-move across the room with obstacles, four directions, 30 s.
4. The three interactions in sequence (bed, sofa, read).
5. Editor: drag, rotate, invalid overlap, remove, 30 s.
6. Leave AsaHome, open Hôm nay (Live2D), start a short Ami line if the pack is present, show floating Asa, return to AsaHome.
7. Background the app for 15 s, resume, confirm no freeze and no missing textures.

### 4.6 APK size and packaging

After each candidate release/debug assemble, attach the `checkApkContents*` log line `APK ... bytes=...` and the split APK sizes. Confirm Godot `.so` alignment (if any) and that furniture assets do not violate the PNG/WAV rules in §1.5.

---

## 5. Manual on-device test script (POCO F5, HyperOS)

For the owner. Use a build whose commit SHA is written on the APK or in the delivery note. Record pass / fail / blocked and a short note for every step. Do not skip the restart steps.

**Prep**

1. Note phone model (POCO F5), HyperOS / Android version, and remaining storage.
2. If this is an install-over, confirm the debug certificate matches the already-installed AsaLife build so wallet and Ami pack are preserved. If it is a clean install, write that down (the 50-coin gift will seed again only on a fresh profile).
3. Install the delivered `arm64-v8a` (or agreed) APK. Open AsaLife once, dismiss any onboarding already completed.

**A. Regression before AsaHome**

4. Tabs still read **Hôm nay**, **Việc nhỏ**, **Lịch**, **Góc Asa**. Switch all four; back from another tab returns to Hôm nay.
5. Hôm nay still shows Asa (Live2D or the approved fallback). Toggle character / settings if you normally would.
6. Góc Asa: owned 2D decorations and shop outfits still list; buy nothing yet, or buy a cheap known item if balance allows and confirm the old inventory still works.
7. Floating Asa: enable the bubble, confirm the approved schedule motion, drag (collar lift + landing), release, and a tap still opens the shortcut (does not start a drag by itself). Balance must not change from bubble taps.
8. Ami: if the offline pack is already on the phone, speak or auto-read one short line. Do not re-share Ami data.

**B. Entry, lifecycle, and houses**

9. Open AsaHome from the entry the build documents (Home overflow, Góc Asa, or a new button). The room renders; the app does not crash.
10. Press Home (app background) for 10 seconds, resume. Room and Asa are intact.
11. Leave AsaHome to Hôm nay, then return. Placement is unchanged.
12. Confirm at least three house types are visible (locked/unlocked as expected). Starter Room is available without payment if that is still the catalog rule.
13. If balance is enough, buy one paid house; if not, confirm the insufficient-funds UI and that the coin balance is unchanged. If you buy, confirm the debit matches the catalog price and the house becomes ownable/switchable.
14. Switch between two owned houses (or skip if only one is owned) and confirm the active house label is correct.

**C. Furniture editor**

15. Open the AsaHome furniture shop / inventory. Buy one item if needed; balance and inventory update together.
16. Drag it onto the floor: it snaps to the grid. Place it.
17. Try to stack it on an occupied cell: the app refuses and does not drop a second copy.
18. Rotate a rotatable object through supported angles; a non-rotatable object does not silently corrupt its footprint.
19. Move the object, then remove it: it returns to inventory and the cell is free.
20. Place a bed, a sofa, and a desk or bookshelf (buy if needed).

**D. Asa**

21. Tap a far walkable cell: Asa walks there in the correct facing, around furniture, and stops on the cell.
22. Tap a blocked cell or the middle of a sofa footprint: Asa does not walk through solid furniture.
23. Trigger sleep on the bed, sit on the sofa, and read at the desk/bookshelf. Animations and facing look like Asa (same hair, face, colors, proportions — not a redesigned character).
24. Walk behind a tall object and confirm Asa is drawn in front or behind as the isometric order requires.

**E. Projects and persistence**

25. If a renovation (floor, wallpaper, or a cheap upgrade) is available, start it, pay, and confirm the room appearance changes and the wallet debit is correct.
26. Force-stop AsaLife from Android settings, reopen, and re-check: active house, furniture cells and rotations, inventory, balance, and the renovation result.
27. Repeat once after a full power-button lock/unlock cycle.

**F. Performance notes (informal, same session as §4 if possible)**

28. In a busy room, pan/zoom and walk for about 30 seconds. Note whether motion feels like a steady 60 FPS, occasional hitch, or a long stutter. This informal note does not replace the `dumpsys` capture, but it should match it.
29. After the session, confirm the floating bubble and Ami still work, and that Góc Asa's 2D decorations were not reset.

**G. Stop conditions**

Stop and report immediately on: crash, unrecoverable black room, missing textures after resume, balance changing without a purchase, furniture teleported or duplicated after restart, or Ami/floating Asa broken.

---

## 6. Wave plan for Agent 08

| Wave | Agent 08 work | Depends on |
|---|---|---|
| 0 (this document) | Inspect infra, publish this plan, push `agent/08-qa` | main `6fec447` |
| 1 | Test fixtures and naming aligned to frozen contracts; `Migration15To16` tests as soon as schema 16 exists; economy tests as soon as house/furniture SKUs exist | Agents 01, 06, 07 |
| 2 | `commonTest` suites for grid, rotation, collision, pathfinding, interactions, as APIs land | Agents 03–05 contracts |
| 3 | Integration review support, required-tests / floor updates, Roborazzi for new screens | Orchestrator integration branch |
| 4 | Full `scripts/verify.sh` on the integration commit (Agent 08 may run it in this worktree, not in `asahome-01` while Agent 01 is building), performance capture, owner device script | Working APK |
| 5 | Final QA report: implemented / tested / partial / not tested, with commands, hashes, and honest gaps | Wave 4 evidence |

File ownership for Agent 08: `docs/asahome/ASAHOME_QA_PLAN.md`, later AsaHome test sources, updates to `scripts/required-tests.txt` and verify floors when new tests land. Root Gradle / shared dependency versions need Main Orchestrator approval. No merges to `main`. Do not touch PR #21 / #22 or `cursor/ami-onnx-engine-0144`.

---

## 7. Risks and gaps (Wave 0)

1. **No instrumented tests and no on-box emulator.** Rendering, lifecycle with Godot, HyperOS quirks, and FPS cannot be automated in the current suite. The POCO F5 script is mandatory, not optional.
2. **Only one real device, and it is not low-end.** The §8 “no sustained < 30 FPS on supported lower-end devices” gate cannot be closed on POCO F5 data. Need an explicit owner decision (provide a low-end phone, waive, or redefine “supported lower-end”).
3. **Godot (or Compose fallback) is not in `6fec447`.** Bridge, FPS, and lifecycle tests are specified but not implementable until the PoC and contracts are approved.
4. **Room is at version 15.** AsaHome persistence almost certainly needs a version 16 schema, a `Migration15To16` test, and updates to every migration registration list. If Agent 07 chooses a different bump, tests must follow the real version.
5. **APK PNG policy vs furniture art.** `check-apk-contents.py` rejects PNGs outside mipmap and `assets/live2d/`. Godot `.so` files must also meet 16 KB alignment if packaged. This can block release packaging late; Agent 02 / orchestrator should decide WebP vs an approved checker exception early.
6. **Catalog type collision.** Existing `ItemType` and `decoration_slots` are a different, 2D system. A naive reuse could break Góc Asa or double-count inventory. Tests in §2.3 and §2.9 are there to catch that.
7. **Economy reuse is mandatory.** Any new wallet is a reject. House prices are placeholders; tests should read the catalog.
8. **CI is often billing-blocked.** Do not rerun Actions. Local `verify.sh` is the gate; reports must say when CI was not run.
9. **verify.sh floors and `required-tests.txt` will drift** if AsaHome tests are added without updating both. That would fail the matrix even when tests pass.
10. **Timezone matrix** can fail new tests that use `java.time` defaults or “today” incorrectly. Use the existing `TimeEnvironment`.
11. **Combined memory is unmeasured.** Live2D + Ami ONNX + floating Asa motions + Godot rooms may exceed a comfortable heap on a long session. Measure before calling leaks “none.”
12. **This Wave 0 pass did not run the baseline suite.** Agent 01 owns the baseline build/test run. If that run differs from the annotation counts or the earlier 497/436 report, prefer the actual JUnit XML.

---

## 8. Integration instructions

- Reviewers: read this file on `agent/08-qa`. It should be merged only by the Main Orchestrator into the integration branch, not into `main` without explicit user approval.
- Downstream agents should add production code so the cases in §2 are testable (pure Kotlin grid/path/purchase APIs, exported Room schema, versioned bridge DTOs).
- When the first AsaHome tests land, run (in the `asahome-08` worktree, not while a heavy Gradle build is running in `asahome-01`):

  `bash scripts/verify.sh`

  and attach `build/verification/` plus the three-zone counts. Then raise floors and update `scripts/required-tests.txt`.

---

## 9. Wave 0 deliverable record

- Inspected: `scripts/verify.sh`, `scripts/required-tests.txt`, `scripts/check-apk-contents.py`, `.github/workflows/android.yml`, `build.gradle.kts`, `shared/build.gradle.kts`, `androidApp/build.gradle.kts`, `server/build.gradle.kts`, `AsaLifeDatabase` (v15), existing migration and economy tests.
- Tests executed by Agent 08 in Wave 0: **none** (by design).
- Known issues: none introduced; gaps listed in §7.
- Remaining work: implement tests in later waves; run verify.sh and the device script when there is AsaHome code and an APK.

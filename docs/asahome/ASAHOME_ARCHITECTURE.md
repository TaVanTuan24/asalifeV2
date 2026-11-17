# AsaHome architecture

Status: **APPROVED (Orchestrator 2026-11-16); renderer = Godot 4.7.2 per user decision t257.** Owner: Agent 01. Base: `main` @ `6fec447`.

## 1. Repository audit (main @ 6fec447)

| Area | Finding |
|---|---|
| Modules | `:shared` (KMP: `commonMain`, `androidMain`, `iosMain`, `commonTest`, `androidHostTest`; targets android, iosArm64, iosSimulatorArm64), `:androidApp` (Android app, Compose), `:server` (Ktor chat backend, JVM), `:live2d-framework` (vendored Cubism Java framework; Core AAR is a required local file). |
| Toolchain | Gradle wrapper + AGP **9.3.1** (built-in Kotlin, no `kotlin-android` plugin), Kotlin **2.4.21**, Compose Multiplatform **1.12.2**, Material3 1.12.0-alpha03, KSP 2.3.13, Room **2.8.5** (KMP, bundled SQLite 2.6.2), Navigation Compose 2.10.0 (type-safe routes), kotlinx.serialization 1.12.0, Coroutines 1.11.0, ONNX Runtime 1.31.1, JDK 21 toolchain, bytecode 17. |
| SDK levels | compileSdk 37, targetSdk 36, **minSdk 26**. |
| ABIs | `abiFilters = arm64-v8a, x86_64`; ABI splits + universal APK. No 32-bit. JNI stored uncompressed (`useLegacyPackaging = false`). |
| Entry & navigation | `MainActivity` (single activity) → `App(container, navController)` in shared `commonMain`; `AppNavGraph` with `@Serializable` routes (`Home, Quests, Planner, AsaCorner, Settings, ...`). Bottom tabs: Today, SmallTasks, Planner, Corner. Legacy routes (`Shop, Inventory, Schedule, House, Chat, Alarms`) are aliases. **`House` exists only as a legacy alias** to the Corner "house" section — the name is free for AsaHome but a new route `AsaHome` avoids alias confusion. |
| UI architecture | Compose Multiplatform screens in `shared/commonMain/feature/*`, ViewModels (`androidx.lifecycle` KMP), manual DI through `AppContainer` (constructor params with defaults; Android fills them in `AndroidAppContainer`). Platform-only UI is injected as composable lambdas (precedent: `live2dHome: @Composable (Live2DHomeRequest) -> Unit`). |
| Currency | Ledger `wallet_transactions`, balance = SUM; `RoomShopRepository.purchase` = `inImmediate` transaction with idempotency key, `PurchaseResult` sealed results. Income: quests (budget 100/day), alarm rewards, 50 coin gift. |
| Persistence | Room v15, 14 migrations (`Migration1To2` … `Migration14To15`), schemas exported to `shared/schemas`. Registered in `shared/androidMain/.../AndroidDatabaseFactory.kt`. Migration tests in `shared/androidHostTest`. |
| Existing room feature | Asa Corner: static bedroom background `room_bedroom_empty.webp` + 5 fixed decoration slots (`RoomSlot` LAMP, VASE, NOTEBOOK, PILLOW, TEDDY) bought from `shop_items`. AsaHome is a separate, richer system; the Corner keeps working unchanged. |
| Asa assets | Live2D models in `androidApp/src/main/assets/live2d/{asa,hiyori}` (7.7 MB); sprite drawables (87 files, 8.4 MB) incl. `overlay_glasses_{default,office,pajama}_{idle,blink,talking,wave,walk,celebrate}`; floating-Asa motion sheets `chibi_<outfit>_<state>_<N>f_384.webp` built by `scripts/build_float_motions.py` (PR #27: sleepy, typing, eating, evening, nap, sleeping, drag+land per outfit). Source art in `art/` (126 MB, not packaged). **No 4-direction walk cycle exists yet** — overlay `walk` is a single front-facing loop. |
| Verification | `scripts/verify.sh`: `./gradlew build :server:test :androidApp:assembleDebug :androidApp:assembleRelease :androidApp:checkApkContents :androidApp:checkApkContentsRelease`, then host tests in 3 time zones (UTC, Asia/Saigon, America/Los_Angeles) with minimum test counts (shared ≥ 478, androidApp ≥ 436) and required test lists. GitHub Actions currently billing-blocked. |
| Device testing | Box has `/dev/kvm` but no permission for the build user → no emulator. Device checks are manual on the user's POCO F5 (HyperOS). |

## 2. Target architecture

```
┌──────────────────────────── main process (io.github.tavantuan24.asalife) ───────────────────────────┐
│ androidApp                                                                                           │
│  MainActivity ─ App() ─ AppNavGraph ── route AsaHome ──► AsaHomeScreen (Compose: shop, inventory,   │
│                                                         edit toolbar, overlay HUD)                    │
│                                                             │ HomeEngine port (typed bridge msgs)     │
│                                                             ▼                                         │
│                                     ┌────── Renderer (ACCEPTED, ADR-003): Godot 4.7.2, ":asahome" process via     │
│                                     └────── Fallback only if the POCO F5 test fails: Compose Canvas,        │
│                                             in-process (same typed messages)                   │
│ shared (KMP commonMain) — authoritative                                                               │
│  asahome/domain: HomeGrid (collision, rotation, bounds), Pathfinder (A* 4-dir), HomeRules            │
│  asahome/data:   Room entities/DAOs (v16), RoomHomeRepository, AsaHomeCatalogSeeder                  │
│  asahome/economy: PurchaseHomeItemUseCase → wallet_transactions (existing ledger)                     │
│  asahome/bridge: BridgeMessage sealed classes + JSON codec (contract v1)                              │
│  asahome/presentation: AsaHomeViewModel (state = HomeSnapshot + revision)                            │
└──────────────────────────────────────────────────────────────────────────────────────────────────────┘
```

Module boundaries (new code):

| Path | Contents | Owner |
|---|---|---|
| `shared/src/commonMain/kotlin/.../asahome/data` + `data/local/entity/asahome/*`, `dao/asahome/*`, `migration/Migration15To16.kt` | Room v16, repositories, seeder, `HomeGrid` (authoritative footprint/rotation/bounds/collision), `applyLayoutRequest` | Agent 07 |
| `shared/src/commonMain/kotlin/.../asahome/economy` | house/furniture purchases, projects, prices, ledger integration | Agent 06 |
| `shared/src/commonMain/kotlin/.../feature/asahome` | Compose shell around the engine: shop, inventory, house list, purchase confirmations | Agent 06 (screens) + Agent 01 (navigation/host glue) |
| `shared/src/commonMain/kotlin/.../asahome/bridge` | typed messages + codec (contract v1, frozen) | Agent 01 |
| `asahome-godot/` (Android library) + `androidApp/src/asahomeGodot` | `AsaHomeEngineActivity`, `AsaHomeBridgePlugin`, `AsaHomeHostService` IPC, launcher | Agent 01 |
| `asahome/engine/bridge/**` | GDScript protocol/client (frozen with contract v1) | Agent 01 |
| `asahome/engine/room/**` | room scenes, isometric grid, floor/walls, doors/windows, camera, depth sorting, appearance | Agent 03 |
| `asahome/engine/editor/**` | furniture selection, drag/drop, snap, rotation, preview/validation mirror, move/remove | Agent 04 |
| `asahome/engine/asa/**` | Asa scene, 4-dir animations, tap-to-move, A*, avoidance, interactions | Agent 05 |
| `asahome/assets/` (source + `manifest.json`), `scripts/asahome-*.py` | asset pipeline, atlases (exported into the Godot project), licenses | Agent 02 |
| `asahome/contract/fixtures/`, test plans, perf harness | QA | Agent 08 |
| `docs/asahome/*` | contracts, status, decisions | Agent 01 / Orchestrator |

Root Gradle files (`settings.gradle.kts`, `gradle/libs.versions.toml`, `build.gradle.kts`) and `AsaLifeDatabase` version changes require Main Orchestrator approval.

## 3. Process model and lifecycle

- **Canvas renderer (fallback only)**: would live in the AsaLife process inside the Compose tree. Lifecycle = Compose lifecycle; animation frames come from `withFrameNanos`, paused automatically when the screen is not composed or the activity is stopped. Process death is handled by Room (state is always persisted) and `SavedStateHandle` (camera/edit mode).
- **Godot renderer** (ACCEPTED; currently built only with `-Pasahome.godot=true`, the flag becomes default when Wave 3 integrates): Godot's engine is a process-wide singleton (`Godot.getInstance`) that cannot be de-initialised and re-initialised in one process — upstream `GodotActivity` force-quits/rebirths the process for quit and restart. AsaLife therefore hosts it in a dedicated `:asahome` process (`AsaHomeEngineActivity`, same task, `android:process=":asahome"`). Leaving AsaHome finishes the activity and kills only that process. The main process (Room, wallet, alarms, floating Asa service) is never affected. `AsaLifeApplication.onCreate` must skip all main-process work in secondary processes (`:asahome`, Godot's `:phoenix`).

## 4. Data flow (purchase and placement)

1. User buys a sofa in the AsaHome shop (Compose) → `PurchaseHomeItemUseCase(operationId)` → one Room transaction: ledger debit + `asahome_purchases` + inventory upsert → `PurchaseResult`.
2. User enters edit mode → renderer shows ghost → user drops it → renderer emits `request.place` (typed message; JSON only for Godot).
3. `RoomHomeRepository.applyLayoutRequest` validates (contract §6) in one transaction, bumps `layoutRevision`.
4. Renderer receives `request.result` + `scene.patch`; Asa re-plans paths around the new obstacle.

## 5. iOS compatibility

All rules, data, economy, bridge types and (with Canvas) the renderer live in `commonMain`; `iosMain` needs only the existing Room/SQLite driver. With Godot, iOS would need a separate Godot iOS embedding (LibGodot / xcframework) and Swift host — not planned for MVP.

## 6. Asset manifest (owned by Agent 02, consumed by 03/04/05/06/07)

`asahome/assets/manifest.json` (generated, versioned):

```json
{
  "catalogVersion": 1,
  "bridgeProtocol": 1,
  "tile": {"width": 128, "height": 64},
  "atlases": [{"key": "furniture_painted_a", "file": "atlases/asahome_furniture_painted_a.webp", "size": [2048, 2048]}],
  "sprites": {"bed_single_pink": {"atlas": "furniture_painted_a", "frames": {"0": [x, y, w, h], "1": [...], "2": [...], "3": [...]}, "anchor": [64, 120]}},
  "furniture": [{"id": "bed_single_pink", "category": "BED", "price": 300, "footprint": [2, 1], "rotations": 15, "layer": "FLOOR", "interaction": "SLEEP", "spots": [{"dx": 0, "dy": 1, "facing": "N"}], "sprite": "bed_single_pink", "license": "CC0-1.0", "source": "<url>"}],
  "houses": [...], "rooms": [...], "styles": [...]
}
```

Lossless/near-lossless WebP atlases, ≤ 2048², packaged through the existing `sync-assets.py` / `apk-ignore-assets.txt` rules (no `_1024`, no masters, no WAV, no previews in the APK — enforced by `checkApkContents`).

## 7. Performance budget (to be benchmarked by Agent 08)

- 60 FPS on mid-range (POCO F5 class) in a 12×12 room with 30 placements + Asa; ≥ 30 FPS sustained on the lowest supported device.
- Per frame: one depth-sorted pass (≤ 100 sprites), no allocation in the draw loop, atlases decoded once (`ImageBitmap` cache), path planning off the main thread for > 1 ms grids.
- Memory: ≤ 40 MB extra for AsaHome atlases.

# AsaHome decisions (ADR log)

Format: context → decision → evidence → consequences. Status: PROPOSED (needs Orchestrator/user approval), ACCEPTED, SUPERSEDED.

## ADR-001 Kotlin is the single source of truth — ACCEPTED (from user spec)
- Context: the spec requires Kotlin authority over currency/inventory; Godot must not change balances.
- Decision: all persistent AsaHome state lives in Room v16 via `shared` repositories. Renderers keep a disposable view model, send `request.*`, receive `request.result` + `scene.patch`/`scene.load`.
- Consequences: renderer crashes or kills (Godot `:asahome` process) never lose data; every rule (collision, ownership, quantity) is implemented once in `commonMain` and unit-tested on the JVM.

## ADR-002 Reuse the existing coin ledger — ACCEPTED (from user spec)
- Decision: AsaHome purchases are `wallet_transactions` rows (`type=PURCHASE`, `sourceType=ASAHOME_*`, idempotency key `asahome:purchase:<userId>:<operationId>`), written in the same `inImmediate` transaction as the grant. No second balance or currency table. `asahome_purchases` is an audit/detail table keyed by `operationId`, not a balance.
- Evidence: `RoomShopRepository.purchase` already implements this pattern with `PurchaseResult`.

## ADR-003 Renderer: Compose Canvas for the MVP, Godot kept as a gated PoC — PROPOSED
- Context: the spec prefers Godot if a PoC proves it works inside AsaLife (bidirectional bridge, lifecycle, navigation, background/foreground, existing Gradle), otherwise Compose Canvas.
- Evidence gathered (details and commands in `ASAHOME_POC_GODOT.md`):
  - Godot 4.7.2 (latest stable, MIT) is published on Maven Central as `org.godotengine:godot:4.7.2.stable` (SHA-256 verified). It is a `template_release` build, ABIs arm64-v8a/armeabi-v7a/x86/x86_64.
  - Native size: `libgodot_android.so` = 71.1 MB (arm64) / 74.1 MB (x86_64) uncompressed; ≈ 24.0 MB gzip for arm64. Measured on the PoC debug build: arm64 APK 70.5 MB → 143.5 MB (**+73.0 MB**), universal +148.4 MB, because AsaLife stores JNI uncompressed.
  - The engine is a process-wide singleton that upstream cannot re-initialise in one process (`GodotActivity` kills/rebirths the process on quit/restart). Embedding therefore needs a separate `:asahome` process and an IPC bridge to the main process (implemented in the PoC).
  - Bridge verified off-device: GDScript side (headless Godot 4.7.2 test, 8/8 PASS) and Kotlin side (JVM unit tests) speak the same v1 JSON; the exported PCK loads with `--main-pack`; the gated module builds with the existing Gradle/AGP 9.3.1 config (`:androidApp:assembleDebug -Pasahome.godot=true` OK after adding `androidx.fragment` at compile scope), module unit tests 5/5 and lint pass.
  - **Not verified:** Godot actually rendering inside AsaLife on Android, back navigation, background/foreground, HyperOS behaviour, FPS. There is no usable emulator on the build box. These are exactly the gates the spec requires before committing to Godot.
  - Compose Canvas: zero new native code, same process, `commonMain` (iOS-ready via Compose Multiplatform), testable with existing Robolectric/Roborazzi, reuses the WebP sprite-sheet pipeline already used for the floating Asa. MVP needs (grid ≤ 16×16, ≤ 100 sprites, 4-dir A*, y-sort) are small enough to implement and test directly.
- Decision (proposed): build the MVP renderer with **Compose Canvas** behind the renderer-agnostic bridge contract; keep the Godot module gated behind `-Pasahome.godot=true` (off by default; no effect on normal builds/APKs). Re-open in favour of Godot only if (a) the PoC passes the manual POCO F5 test (`ASAHOME_POC_GODOT.md §5`) and (b) the user accepts the APK growth (or approves the extra work of a size-reduced custom Godot build).
- Consequences: Agent 05 starts on Canvas; contracts stay identical for both; Godot work can resume without contract changes.

## ADR-004 Godot (if used) runs in a dedicated `:asahome` process — PROPOSED
- Evidence: `org/godotengine/godot/GodotActivity.kt` `terminateGodotInstance` → `ProcessPhoenix.forceQuit`; `onGodotRestartRequested` → `triggerRebirth` with the upstream comment that de-initialising Godot in-process is not supported; `Godot.getInstance` is a process singleton.
- Decision: `AsaHomeEngineActivity` in `:asahome`, same task; `AsaHomeHostService` (main process) over `Messenger`; `AsaLifeApplication.onCreate` returns early in non-main processes.

## ADR-005 Separate AsaHome catalog/inventory tables, shared ledger — PROPOSED
- Context: `shop_items` drives the Asa Corner shop (`ItemType.KNOWN` = OUTFIT/ACCESSORY/FOOD/DECORATION, 5 fixed `RoomSlot`s). 30–50 furniture items with footprints, rotations and layers do not fit that model, and adding them would flood the Corner shop.
- Decision: new `asahome_*` tables (schema doc), money still in `wallet_transactions`. Corner decorations remain independent in MVP.
- Consequence: no change to existing shop behaviour or tests.

## ADR-006 Additive Room migration 15 → 16 — PROPOSED
- Decision: CREATE TABLE/INDEX only; seeding after open; tests for populated v15 upgrade, fresh v16, full chain. No destructive fallback.

## ADR-007 Grid rules in shared Kotlin; reachability is a warning in MVP — PROPOSED
- Decision: footprint/rotation/bounds/overlap are hard errors; "blocks the only path" is reported to UI as a warning so users are not stuck, and Asa simply skips unreachable interactions.

## ADR-008 Gradle property gate instead of a product flavor for the Godot PoC — ACCEPTED (Wave 0)
- Context: flavors would rename every task (`assembleDebug` → `assembleXxxDebug`) and break `scripts/verify.sh` and existing tooling.
- Decision: `-Pasahome.godot=true` includes `:asahome-godot`, adds the dependency and switches one source dir (`src/asahomeGodot` vs `src/asahomeOff`). Default builds compile a no-op `AsaHomePocEntry`.

## Open questions for the user (via Orchestrator)

- Q1 Renderer/APK size: accept ADR-003 (Canvas MVP)? If Godot is preferred, accept ≈ +73 MB per arm64 install (≈ +24 MB compressed download), or approve a custom size-reduced Godot build?
- Q2 Will you run the Godot PoC test APK on the POCO F5 (≈ 5 minutes, steps in `ASAHOME_POC_GODOT.md §5`)?
- Q3 House prices vs income: quests give ≤ 100 coins/day ⇒ Cozy Studio 15 days, Modern Apartment 60, Townhouse 200, Dream Villa 600. Keep, or rebalance (e.g. 500/2000/6000/15000) or add AsaHome-specific rewards?
- Q4 Entry point: AsaHome from the Corner tab (replacing the static bedroom), a Today-screen card, or a new 5th tab?
- Q5 Assets: are CC-BY assets (attribution in licenses screen) acceptable, or CC0/own art only? Is AI-generated furniture art acceptable if Asa's own art stays hand-made?

# AsaHome decisions (ADR log)

Format: context → decision → evidence → consequences. Status: PROPOSED (needs Orchestrator/user approval), ACCEPTED, SUPERSEDED.

## ADR-001 Kotlin is the single source of truth — ACCEPTED (from user spec)
- Context: the spec requires Kotlin authority over currency/inventory; Godot must not change balances.
- Decision: all persistent AsaHome state lives in Room v16 via `shared` repositories. Renderers keep a disposable view model, send `request.*`, receive `request.result` + `scene.patch`/`scene.load`.
- Consequences: renderer crashes or kills (Godot `:asahome` process) never lose data; every rule (collision, ownership, quantity) is implemented once in `commonMain` and unit-tested on the JVM.

## ADR-002 Reuse the existing coin ledger — ACCEPTED (from user spec)
- Decision: AsaHome purchases are `wallet_transactions` rows (`type=PURCHASE`, `sourceType=ASAHOME_*`, idempotency key `asahome:purchase:<userId>:<operationId>`), written in the same `inImmediate` transaction as the grant. No second balance or currency table. `asahome_purchases` is an audit/detail table keyed by `operationId`, not a balance.
- Evidence: `RoomShopRepository.purchase` already implements this pattern with `PurchaseResult`.

## ADR-003 Renderer: Godot 4.7.2 — ACCEPTED (user decision t257, 2026-11-16 18:53 UTC+7)
- Context: the spec prefers Godot if a PoC proves it works inside AsaLife; Compose Canvas is the fallback.
- Evidence (details and commands in `ASAHOME_POC_GODOT.md`):
  - `org.godotengine:godot:4.7.2.stable` (MIT, Maven Central, SHA-256 verified, `template_release`) builds into AsaLife with the existing Gradle/AGP 9.3.1/Kotlin 2.4.21 config (`-Pasahome.godot=true :androidApp:assembleDebug` OK; needed `androidx.fragment` at compile scope). Module unit tests 5/5, lint pass. Flag-off build unchanged (no libgodot, size = baseline + 48 B).
  - Bridge halves verified separately: GDScript headless test 8/8 PASS, Kotlin codec/handler 5/5 PASS, both on the same v1 JSON; exported PCK loads via `--main-pack` on desktop.
  - APK growth measured: arm64 debug 70.5 MB → 143.5 MB (**+73.0 MB**), universal +148.4 MB (JNI stored uncompressed). **Accepted by the user.**
  - Engine is a process singleton that cannot be re-initialised in-process ⇒ dedicated `:asahome` process (ADR-004).
  - Not yet verified on a device: rendering on POCO F5/HyperOS, cross-process round trip, navigation/back, background/foreground, FPS.
- Decision: **Godot 4.7.2 is the MVP renderer.** Agents 03/04/05 implement in `asahome/engine` (GDScript) against the frozen bridge contract v1; Kotlin stays authoritative (ADR-001).
- Fallback: Compose Canvas only if the POCO F5 manual test (`ASAHOME_POC_GODOT.md §5`) fails and cannot be fixed. The contract is renderer-agnostic, so a switch would not change data, economy or persistence work.
- Consequences: Godot editor 4.7.2 (headless) becomes part of the build toolchain for exporting `asahome.pck` (`scripts/asahome-export-engine.sh`); the `asahome.godot` flag becomes default when Wave 3 integrates; ~+73 MB install size per arm64 device.

## ADR-004 Godot runs in a dedicated `:asahome` process — ACCEPTED (follows ADR-003)
- Evidence: `org/godotengine/godot/GodotActivity.kt` `terminateGodotInstance` → `ProcessPhoenix.forceQuit`; `onGodotRestartRequested` → `triggerRebirth` with the upstream comment that de-initialising Godot in-process is not supported; `Godot.getInstance` is a process singleton.
- Decision: `AsaHomeEngineActivity` in `:asahome`, same task; `AsaHomeHostService` (main process) over `Messenger`; `AsaLifeApplication.onCreate` returns early in non-main processes.

## ADR-005 Separate AsaHome catalog/inventory tables, shared ledger — ACCEPTED (Orchestrator 2026-11-16)
- Context: `shop_items` drives the Asa Corner shop (`ItemType.KNOWN` = OUTFIT/ACCESSORY/FOOD/DECORATION, 5 fixed `RoomSlot`s). 30–50 furniture items with footprints, rotations and layers do not fit that model, and adding them would flood the Corner shop.
- Decision: new `asahome_*` tables (schema doc), money still in `wallet_transactions`. Corner decorations remain independent in MVP.
- Consequence: no change to existing shop behaviour or tests.

## ADR-006 Additive Room migration 15 → 16 — ACCEPTED (Orchestrator 2026-11-16)
- Decision: CREATE TABLE/INDEX only; seeding after open; tests for populated v15 upgrade, fresh v16, full chain. No destructive fallback.

## ADR-007 Grid rules in shared Kotlin; reachability is a warning in MVP — ACCEPTED (Orchestrator 2026-11-16)
- Decision: footprint/rotation/bounds/overlap are hard errors; "blocks the only path" is reported to UI as a warning so users are not stuck, and Asa simply skips unreachable interactions.

## ADR-008 Gradle property gate instead of a product flavor for the Godot PoC — ACCEPTED (Wave 0)
- Context: flavors would rename every task (`assembleDebug` → `assembleXxxDebug`) and break `scripts/verify.sh` and existing tooling.
- Decision: `-Pasahome.godot=true` includes `:asahome-godot`, adds the dependency and switches one source dir (`src/asahomeGodot` vs `src/asahomeOff`). Default builds compile a no-op `AsaHomePocEntry`.

## ADR-014 Asset manifest sprite anchors, draw rule and facing letters — ACCEPTED (Orchestrator 2026-11-16; amends ARCHITECTURE §6, binds Agents 02/04/05)
- Projection (tile 128×64, origin = top vertex of tile (0,0)): `P(x, y) = ((x − y)·64, (x + y)·32)`.
- Draw rule: a placement at `pos` with rotation `r` draws atlas rect `sprites[key].frames[r]` with its top-left at `P(pos) − sprites[key].anchors[r]`, where `pos` is the top tile (min corner) of the rotated footprint. Frames are trimmed, so **`anchors` is per rotation**; the singular `anchor` (= rotation 0) stays for back-compat. Symmetric items alias several rotations to one frame.
- Facing letters: `E = +x, S = +y, W = −x, N = −y` (screen SE, SW, NW, NE); consistent with ADR-011 (clockwise N → E → S → W) and with rotation 0 = front faces +x.
- WALL sprites follow ADR-010: rotation 0 = cells on `y == 0` (screen NE wall), rotation 1 = cells on `x == 0` (screen NW wall); footprint at rotation 0 is `[w, 1]`; `rotations = 0b0011`. Wall-style sprites use frames `L` (x == 0 wall) / `R` (y == 0 wall) anchored at the tile's top vertex.
- Enforced by `tools/asahome-pipeline/validate_manifest.py`; conventions in `tools/asahome-pipeline/README.md`.

## Open questions for the user (via Orchestrator)

- Q1 Renderer/APK size: **answered t257 — Godot, +73 MB accepted.**
- Q2 Run the Godot PoC APK on the POCO F5 (Drive file `asalife-asahome-godot-poc-05f731c-arm64-debug.zip`, id `1Mk6w5FzEJ4BXPbCsIJ50vK6b1z0k5ICl`; steps in `ASAHOME_POC_GODOT.md §5`).
- Q3 House prices vs income: quests give ≤ 100 coins/day ⇒ Cozy Studio 15 days, Modern Apartment 60, Townhouse 200, Dream Villa 600. Keep, or rebalance (e.g. 500/2000/6000/15000) or add AsaHome-specific rewards?
- Q4 Entry point: AsaHome from the Corner tab (replacing the static bedroom), a Today-screen card, or a new 5th tab?
- Q5 Assets: are CC-BY assets (attribution in licenses screen) acceptable, or CC0/own art only? Is AI-generated furniture art acceptable if Asa's own art stays hand-made?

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
- Decision: `-Pasahome.godot=true` includes `:asahome-godot`, adds the dependency and switches one source dir (`src/asahomeGodot` vs `src/asahomeOff`). Default builds compile a no-op `AsaHomeEngineEntry` (renamed from `AsaHomePocEntry` in Wave 3; the AsaHome hub/shop still work without the engine, only the room button is hidden).

## ADR-009 FLOOR layering: walkable items may sit under furniture — ACCEPTED (Orchestrator 2026-11-16; amends ASAHOME_DATA_SCHEMA I3 and API_CONTRACT §6.6)
- Context: I3 read literally ("no two placements on the same layer overlap") forbids a rug under a bed.
- Decision: on the FLOOR layer, a `walkable = true` item (rugs, floor mats) may overlap a non-walkable FLOOR item. Two walkable FLOOR items still may not overlap; non-walkable vs non-walkable is unchanged. WALL and SURFACE layers: any same-layer overlap is still a collision. Reachability treats walkable cells as free.
- Implementation: `HomeGrid.collides(layer, a, b)`; the integrity checker re-validates with `HomeGrid` by default. Tests: `HomeGridTest.sameLayerOverlap_followsAdr009_*`, `AsaHomeLayoutPersistenceTest.geometryRejectionFromHomeGrid_*`.

## ADR-010 WALL items sit on a back-wall edge — ACCEPTED (Orchestrator 2026-11-16; amends API_CONTRACT §4 reasons and §6.6)
- Decision: with the contract origin (top corner of the room diamond), a WALL item at rotation 0 runs along the +x back wall and every rotated-footprint cell must have `y == 0`; at rotation 1 it runs along the +y back wall and every cell must have `x == 0`. Rotations 2/3 would face away from the room and are invalid for WALL items. Otherwise the request is rejected with the new reason `invalid_placement`, `detail = "not_on_wall"`. Blocked/door tiles and same-layer overlap still apply to WALL items.
- Contract impact: `invalid_placement` is added to the `request.result.reason` set (additive; an engine that does not know it must treat it as a generic rejection and keep its scene unchanged). Wall content (Agent 02/06) should allow rotations 0 and 1 (`allowedRotationsMask = 0b0011`) so items can go on either wall; the GDScript mirror (Agent 04) must implement the same rule.
- Implementation: `HomeGrid.isOnBackWall`, `LayoutRejectReason.INVALID_PLACEMENT`. Tests: `HomeGridTest.wallItems_mustSitOnABackWallEdge_*`.

## ADR-011 Interaction-spot rotation convention — ACCEPTED, NORMATIVE (Orchestrator 2026-11-16)
- Decision: `interactionSpots` offsets `{dx, dy}` are relative to the placement `pos` (top tile of the rotated footprint) at rotation 0. Each clockwise quarter turn maps an offset inside a `w×h` footprint to `(h - 1 - dy, dx)` and swaps `w`/`h`; four turns are the identity. `facing` rotates N → E → S → W per quarter turn. Example: bed 2×1, spot `(0,1,"N")` → rot 1 `(-1,0,"E")`, rot 2 `(1,-1,"S")`.
- Binding for: Kotlin `HomeGrid.rotateOffset/rotateFacing/interactionCells` (reference), Godot Asa movement (Agent 05) and editor (Agent 04), contract fixtures (Agent 08).
- Amendment (vc21 read-stand fix): after that rotation, a **READ** approach tile whose `x+y` is strictly less than the minimum `x+y` of the rotated footprint is remapped to the opposite side and `facing` is reversed, so Asa stands on the screen-near side looking at the shelf. `rotateOffset` itself is unchanged; only `interactionCells` / `AsaSpots.world_spots` apply the remap (`preferFrontRead`). SLEEP and SIT are not remapped. Example: `bookshelf_wide` 1×2 at `(2,2)` r3 would stand at `(2,1)` facing S (behind the cabinet); it now stands at `(2,3)` facing N.

## ADR-012 Persistence MVP rules — ACCEPTED (Orchestrator 2026-11-16)
- Room ids are globally unique across all houses (catalog content rule, Agent 02/06), because projects are unique per `(userId, projectDefId)` and room unlocks use `projectDefId = "unlock_room:<roomId>"`.
- Layout-request replay (contract §6.1) is cached in memory per process (bounded, 256 entries). After a restart, a replay of an already accepted operation gets `stale_revision`, the engine resyncs, and nothing is written twice. A persistent operation log would need a schema change and is out of MVP.
- A placement that has SURFACE items on it cannot be moved (`invalid_operation`, `detail = "has_surface_items"`); clear it first. Removing it returns its SURFACE items to inventory in the same transaction.

## ADR-013 Economy-only catalog fields and progression gates; effective room geometry — ACCEPTED (Orchestrator 2026-11-16; requested as "ADR-011", renumbered because 009–012 were already recorded)
- Economy-only fields (`requiresProjectId`, `maxOwned`, styles, project definitions) live in the bundled Kotlin catalog (Agent 06, commonMain) in the MVP, not in Room v16; the Room catalog keeps only the frozen schema columns.
- Progression gates (required project completed, quest/reward thresholds) are checked by the economy use case *before* the purchase transaction. This is safe because rewards and completed projects are append-only: a gate that passed cannot become false before the write.
- The purchase transaction (`HomePurchaseRepository.purchase`, ADR-002) still re-checks everything that can change concurrently: balance, ownership/duplicates (house, project, appearance), furniture stack cap, house tier, item enabled/price.
- Expansion projects take effect through `RoomGeometryProvider` (persistence data layer, pure, renderer-agnostic): `effectiveRoom(base, completedProjectDefIds)` is applied by `applyLayout`/`applyLayoutRequest`, `loadScene` and the integrity checker. Default `RoomGeometryProvider.Base` = catalog size; Agent 06 injects the expanded geometry. Output that breaks the contract (other ids, grid outside 1..16, tiles outside the grid) falls back to the base room. Test: `AsaHomeLayoutPersistenceTest.expansionGeometryProvider_*`.

## ADR-014 Asset manifest sprite anchors, draw rule and facing letters — ACCEPTED (Orchestrator 2026-11-16; amends ARCHITECTURE §6, binds Agents 02/04/05)
- Projection (tile 128×64, origin = top vertex of tile (0,0)): `P(x, y) = ((x − y)·64, (x + y)·32)`.
- Draw rule: a placement at `pos` with rotation `r` draws atlas rect `sprites[key].frames[r]` with its top-left at `P(pos) − sprites[key].anchors[r]`, where `pos` is the top tile (min corner) of the rotated footprint. Frames are trimmed, so **`anchors` is per rotation**; the singular `anchor` (= rotation 0) stays for back-compat. Symmetric items alias several rotations to one frame.
- Facing letters: `E = +x, S = +y, W = −x, N = −y` (screen SE, SW, NW, NE); consistent with ADR-011 (clockwise N → E → S → W) and with rotation 0 = front faces +x.
- WALL sprites follow ADR-010: rotation 0 = cells on `y == 0` (screen NE wall), rotation 1 = cells on `x == 0` (screen NW wall); footprint at rotation 0 is `[w, 1]`; `rotations = 0b0011`. Wall-style sprites use frames `L` (x == 0 wall) / `R` (y == 0 wall) anchored at the tile's top vertex.
- Enforced by `tools/asahome-pipeline/validate_manifest.py`; conventions in `tools/asahome-pipeline/README.md`.

## ADR-015 Optional v1 contract fields used by the integrated engine and host — ACCEPTED (Orchestrator 2026-11-16, Wave 3 integration; additive per API_CONTRACT §7, no protocol bump)
- Context: Agents 04/05 send or read fields that the frozen v1 tables do not list. All are optional; a receiver that does not know them ignores them (§2 "unknown fields are ignored").
- Accepted optional fields:
  - `request.place.parentId?` (SURFACE parent placement). The host decoder **MUST** map it to `LayoutChange.Place.parentPlacementId`; absent/empty = `null`.
  - `request.result.detail?` (string, e.g. `not_on_wall`, `has_surface_items`, `blocks_path`) next to `reason`; also `request.result.warnings?` (array of strings, ADR-007).
  - `edit.mode.inventory?` = `[{furnitureId, available}]` (stored copies). The engine shows its inventory tray only when present. The host sends it in reply to `event.ui {action:"OPEN_INVENTORY"}` and refreshes it after an accepted place/remove while the tray is in use.
  - `FurnitureDef.hasSurface?` (bool) in `scene.load.catalog`. The engine still falls back to the manifest when absent.
  - `event.asa_state.reachable? / target? / goal?` (informational; Kotlin persists only `roomId`, `pos`, `facing` through `HomeRepository.saveAsaPosition`, which the contract already allows as non-critical).
  - `event.interaction.reason?` (e.g. `not_interactive`, `unreachable` on `CANCELLED`). Informational; never awards coins.
- Not added: `RoomDef.windows`. Windows are WALL-layer furniture (ADR-010/014), not room geometry.
- Implementation: host `AsaHomeHostSession` (shared/commonMain `asahome.bridge`), engine `editor_session.gd` / `asa_controller.gd`. Tests: `AsaHomeHostSessionTest` (shared androidHostTest).

## ADR-016 Starter furniture grant + read-only balance in the room — ACCEPTED (Orchestrator 2026-11-16, device feedback t258)
- Context: on the POCO F5 the Starter Room opened empty ("Mình test thử chỉ thấy hình này"). No catalog item is free or flagged as starter (all prices are placeholders, Q3), and the engine had no balance or navigation of its own.
- Decision (starter items): `StarterFurnishing` grants once, free, through `FurnitureRepository.grantFree(userId, "asahome_starter_furniture_v1", …)`: `bed_single_pink`, `rug_round_pink`, `table_coffee_wood`, `sofa_pink`, `bookshelf_open`, `lamp_round_floor`, `plant_potted` (1 each). There is **no wallet row and no `asahome_purchases` row**; idempotency is the grant's `asahome_meta` key `grant:<userId>:asahome_starter_furniture_v1`. If the Starter Room is active and empty at grant time, the items are placed through `applyLayoutRequest` with `ExpansionRoomGeometry` (same validation, revision bump and persistence as a player edit; layout checked to give no `blocks_path` warning). Otherwise they stay in inventory. Runs from `AsaHomeFeature.ensureReady()` after the seeder, for new users and for existing users (seeded before this ADR) on the next open. A failure never blocks AsaHome.
- Limitation: if the process dies between the grant and the placements, the items stay in inventory (the grant is not repeated).
- Decision (balance): `host.hello.coins?` and `scene.load.coins?` (optional, read-only display value, API_CONTRACT §4 already allowed it in `host.hello`). The engine shows it in the in-room HUD; it still cannot spend or grant anything (ADR-001/002 unchanged). The engine sends `request.resync {reason:"resumed"}` after returning from a pause (e.g. the AsaLife shop) to refresh balance, inventory and layout.
- In-room HUD navigation uses the existing `event.ui` actions: `EXIT` ("‹ Về", the engine then quits its activity/process), `OPEN_SHOP` ("Cửa hàng"), `OPEN_INVENTORY` ("Kho đồ").
- Economy: the user may still change the starter set or turn it into a purchase (Q3); changing it needs a new grant id.
- Tests: `StarterFurnishingTest` (shared androidHostTest), `AsaHomeHostSessionTest`, engine `test_room_hud.gd`.

## Open questions for the user (via Orchestrator)

- Q1 Renderer/APK size: **answered t257 — Godot, +73 MB accepted.**
- Q2 Run the Godot PoC APK on the POCO F5 (Drive file `asalife-asahome-godot-poc-05f731c-arm64-debug.zip`, id `1Mk6w5FzEJ4BXPbCsIJ50vK6b1z0k5ICl`; steps in `ASAHOME_POC_GODOT.md §5`).
- Q3 House prices vs income: quests give ≤ 100 coins/day ⇒ Cozy Studio 15 days, Modern Apartment 60, Townhouse 200, Dream Villa 600. Keep, or rebalance (e.g. 500/2000/6000/15000) or add AsaHome-specific rewards?
- Q4 Entry point: AsaHome from the Corner tab (replacing the static bedroom), a Today-screen card, or a new 5th tab?
- Q5 Assets: are CC-BY assets (attribution in licenses screen) acceptable, or CC0/own art only? Is AI-generated furniture art acceptable if Asa's own art stays hand-made?

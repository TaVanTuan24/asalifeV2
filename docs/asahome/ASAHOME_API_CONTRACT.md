# AsaHome engine bridge contract — v1

Status: **FROZEN v1 — approved by Main Orchestrator 2026-11-16.** Frozen: changes need an ADR in `ASAHOME_DECISIONS.md` and a protocol version bump for anything not backward compatible.

Owner: Agent 01 (Architecture & Integration). Consumers: Agent 03 (home renderer, Godot), Agent 04 (furniture editor, Godot), Agent 05 (Asa character & movement, Godot), Agent 06 (economy/shop/projects, commonMain), Agent 07 (persistence, Room v16 + `applyLayoutRequest`), Agent 08 (QA). Renderer: Godot 4.7.2 (ADR-003 ACCEPTED); a Compose Canvas renderer is a fallback only.

## 1. Principles

1. **Kotlin is authoritative.** Room (via the shared KMP repositories) is the only store of persistent AsaHome data. The engine keeps a *view model* of the scene that Kotlin can replace at any time.
2. **The engine never changes money or ownership.** No engine message can spend coins, grant items, or create placements on its own. The engine sends *requests*; Kotlin validates, writes in one Room transaction, and answers with a *result* plus the new authoritative state.
3. **Renderer-agnostic.** The message set is defined once as typed Kotlin messages in `shared/commonMain` (`io.github.tavantuan24.asalife.asahome.bridge`). A Compose Canvas renderer consumes them in-process; the Godot renderer receives the canonical JSON wire form below. Both must behave identically for the same message stream.
4. **Idempotent and ordered.** Every request carries an `operationId` (canonical UUID) and, when it mutates layout, the `baseRevision` it was computed against. Kotlin rejects stale revisions instead of merging.
5. **Small and bounded.** Max wire size 256 KiB per message. Catalog/sprite data is referenced by id; image bytes never cross the bridge.

## 2. Wire form (Godot transport)

One JSON object per message, UTF-8:

```json
{"v":1,"id":"<unique per sender>","type":"<namespace.name>","replyTo":"<id, optional>","payload":{}}
```

| Field | Type | Rules |
|---|---|---|
| `v` | int | Protocol version. Receiver rejects anything but `1` with `*.error {code:"unsupported_version"}`. |
| `id` | string | Unique per sender per session. Host uses UUIDs; engine uses `e-<seq>`. |
| `type` | string | `host.*`, `scene.*`, `asa.*`, `edit.*`, `app.*` go host→engine; `engine.*`, `request.*`, `event.*` go engine→host. |
| `replyTo` | string? | Set on replies; equals the `id` being answered. |
| `payload` | object | Always an object (may be empty). Unknown fields are ignored (forward compatible). |

Transport (Godot, Android): plugin singleton `AsaHomeBridge`
- engine→host: `AsaHomeBridge.sendToHost(json: String)` (GDScript call)
- host→engine: signal `host_message(json: String)`
- Across processes (engine runs in `:asahome`): Android `Messenger` to `AsaHomeHostService` in the main process; same JSON payloads, `Message.what = 1`, `data["json"]`.

Reference implementations (Wave 0 PoC): `asahome/engine/bridge/bridge_protocol.gd`, `asahome/engine/bridge/bridge_client.gd`, `asahome-godot/.../BridgeEnvelope.kt`.

## 3. Common types

```text
GridPos      {x:int, y:int}                     // tile coords, origin top corner of the room diamond
Rotation     int 0..3                           // quarter turns clockwise (0 = facing +x / south-east)
Footprint    {w:int, h:int}                     // tiles at rotation 0; rotation 1/3 swaps w/h
PlacementDto {placementId, furnitureId, roomId, pos:GridPos, rotation, layer:"FLOOR"|"WALL"|"SURFACE", parentId?}
FurnitureDef {furnitureId, footprint, rotations:[0..3 allowed], layer, spriteKey, anchor:{x,y}, walkable:bool,
              interaction?: "SLEEP"|"SIT"|"READ"|..., interactionSpots:[{dx,dy,facing}]}
RoomDef      {roomId, size:{w,h}, wallStyleId, floorStyleId, doors:[GridPos], blocked:[GridPos]}
Revision     long                               // layout revision of the active house; +1 per accepted change
```

`spriteKey` resolves through the asset manifest owned by Agent 02 (`asahome/assets/manifest.json`, format in `ASAHOME_ARCHITECTURE.md §6`).

## 4. Host → engine

| type | payload | notes |
|---|---|---|
| `host.hello` | `{protocol:1, locale, reducedMotion:bool, authoritative:"kotlin", coins?:int, appDebug?:bool, soundEnabled?:bool}` | First message after `engine.ready`. `coins` is a read-only display value (ADR-016). `soundEnabled` (vc22, optional, default true) mirrors the app sound-effect toggle so the engine stays quiet when the user muted SFX. `appDebug` (vc21, optional, default false) is the app's `BuildConfig.DEBUG`: the engine uses it to show the debug HUD (FPS, outfit cycle, +coins cheat), because `OS.is_debug_build()` is false in the release Godot pack even inside an app debug APK. |
| `host.ping` | `{nonce}` | Engine must answer `engine.pong` echoing payload, `replyTo` = ping id. |
| `host.presence` | `{date, gift, tasks, affection, achievements, projects, coinsGranted}` | vc22 additive. Kotlin-authored daily snapshot after enter/talk/place. Engine shows toasts and HUD; may ignore if unknown. |
| `scene.load` | `{houseId, revision, rooms:[RoomDef], activeRoomId, catalog:[FurnitureDef], placements:[PlacementDto], asa:{outfit:"DEFAULT"\|"PAJAMA"\|"OFFICE", roomId, pos, facing}, styles?:[StyleDto], coins?:int}` | Full authoritative snapshot. Replaces engine state. Answered by `engine.scene_loaded`. `RoomDef` includes `name` (vc21). `styles` lists wall/floor options for the active house (`id`, `name`, `surface`, `unlocked`, `applied`). `presence` (vc22, optional) is the daily gift/tasks/affection/achievements/projects snapshot; unknown fields are ignored (ADR-015). |
| `scene.patch` | `{revision, upserts:[PlacementDto], removals:[placementId]}` | Incremental authoritative change (after an accepted request or a change made in Compose UI). Engine must apply only if `revision == local+1`, else request `request.resync`. |
| `request.result` | `{operationId, accepted:bool, reason?, revision}` | Answer to any `request.*`. `reason` ∈ `stale_revision, collision, out_of_bounds, not_owned, quantity_exceeded, rotation_unsupported, invalid_operation, unknown_furniture, unknown_room`. |
| `edit.mode` | `{enabled:bool, pendingFurnitureId?}` | Enter/exit placement mode; when `pendingFurnitureId` is set the engine shows a ghost for an inventory item. |
| `asa.command` | `{command:"WALK_TO"\|"INTERACT"\|"IDLE"\|"SET_OUTFIT", target?:GridPos, placementId?, outfit?}` | Requests from UI/schedule; the engine plans the path. |
| `app.lifecycle` | `{state:"PAUSED"\|"RESUMED"\|"LOW_MEMORY"}` | Engine pauses simulation/animation when paused. |
| `camera.set` | `{zoom:float, focus?:GridPos}` | Optional. |

## 5. Engine → host

| type | payload | notes |
|---|---|---|
| `engine.ready` | `{engine:"godot"\|"canvas", engineVersion, platformBridge:bool}` | Sent once the bridge is attached. |
| `engine.pong` | echo of `host.ping` payload | `replyTo` required. |
| `engine.error` | `{code, detail?}` | Protocol/decoding errors. Never fatal for Kotlin. |
| `engine.scene_loaded` | `{houseId, revision}` | After applying `scene.load`. |
| `request.place` | `{operationId, baseRevision, furnitureId, roomId, pos, rotation}` | Place from inventory. |
| `request.move` | `{operationId, baseRevision, placementId, pos, rotation}` | Move/rotate an existing placement. |
| `request.remove` | `{operationId, baseRevision, placementId}` | Back to inventory. |
| `request.resync` | `{reason}` | Host answers with a fresh `scene.load`. |
| `event.interaction` | `{placementId, kind, phase:"STARTED"\|"FINISHED"\|"CANCELLED"}` | Informational (analytics/quests later). Never awards coins in MVP. |
| `event.asa_state` | `{roomId, pos, facing:"N"\|"E"\|"S"\|"W", anim}` | Throttled ≤ 2 Hz; Kotlin may persist Asa's last position (non-critical). |
| `event.ui` | `{action:"OPEN_SHOP"\|"OPEN_INVENTORY"\|"EXIT"\|"DEBUG_GRANT_COINS"\|"SWITCH_ROOM"\|"APPLY_STYLE", category?, roomId?, styleId?}` | `OPEN_*` / `EXIT` ask the Android UI to navigate. Purchases happen only in Kotlin UI. `DEBUG_GRANT_COINS` (vc21, app-debug only) asks Kotlin to credit `AsaHomePrices.DEBUG_GRANT` and reply with `scene.load` so the HUD balance refreshes; ignored when `appDebug` is false. `SWITCH_ROOM` / `APPLY_STYLE` (vc21) stay in the room: Kotlin updates the active room or wall/floor and replies with `scene.load`. |
| `event.perf` | `{fps, frameMsP95, memMb?}` | Every 5 s in debug builds; used by the performance report. |

## 6. Validation owned by Kotlin (not the engine)

For every `request.place|move|remove`, inside one `inImmediate` Room transaction:
1. `operationId` canonical UUID; replay of a known `operationId` returns the original result (idempotent).
2. `baseRevision == asahome_state.layoutRevision`, else `stale_revision`.
3. Furniture is in the catalog, the house/room is owned and unlocked.
4. `place`: placed count for `furnitureId` < inventory quantity, else `quantity_exceeded`.
5. Rotation allowed by `FurnitureDef.rotations`.
6. Footprint (rotated) fully inside room bounds and not on `blocked`/door tiles; no overlap with other placements on the same layer (`SURFACE` items need a parent with a surface). The authoritative collision code lives in `shared/commonMain` (`HomeGrid`, Agent 07); the Godot editor (Agent 04) mirrors it in GDScript for live previews, and both must pass the shared fixtures in `asahome/contract/fixtures/`.
7. A path from the door to every interaction spot still exists (reachability), else `collision` with `detail:"blocks_path"` (MVP: warning only, see ADR-007).
8. On success: write placement, `layoutRevision += 1`, reply `request.result{accepted:true}` then `scene.patch`.

## 7. Versioning rules

- Adding optional payload fields or new message types: allowed in v1 (receivers ignore unknown types with `engine.error{code:"unknown_type"}` / host log).
- Renaming/removing fields, changing semantics or units: requires v2 and a negotiation step (`host.hello.protocol` lists supported versions).
- Engine packs carry `bridgeProtocol` in their manifest; the host refuses to start a pack whose protocol it does not support.

## 8. Test obligations

- Shared: codec round-trip and rejection tests (exists for PoC: `BridgeEnvelopeTest`).
- Godot: `asahome/engine/tests/test_bridge.gd` headless (exists).
- Golden message fixtures in `asahome/contract/fixtures/*.json` (Agent 08) decoded by both the Kotlin and GDScript tests so the two sides cannot drift.

# AsaHome engine-internal scene API (Godot side) — v1

Owner: Agent 03 (Home Renderer). Consumers: Agent 04 (editor, `asahome/engine/editor/**`), Agent 05 (Asa, `asahome/engine/asa/**`), Agent 08 (QA).
Status: **v1, stable for Wave 2.** Additive changes are allowed; renames/removals need Agent 03 + Orchestrator sign-off and a note in `ASAHOME_DECISIONS.md`.
This is *engine-internal* (GDScript ↔ GDScript). The Kotlin ↔ engine wire contract stays `ASAHOME_API_CONTRACT.md` (FROZEN v1); nothing here changes it.

## 1. Node tree (`res://main.tscn`, root script `res://main.gd`, `class_name AsaHomeMain`)

```text
AsaHomeMain (Node2D)              main.gd — bridge routing, owns HomeSceneState, debug HUD
├─ Background (CanvasLayer layer=-10) / ColorRect   stock pastel fallback (hidden once the sky is up)
├─ RoomSky (CanvasLayer layer=-10)  room/room_sky.gd — gradient sky, hills, clouds, moon/stars (screen space, behind the room, never over the HUD)
├─ Room (Node2D)                  room/room.gd, class_name AsaRoom — origin = P(0,0)
│  ├─ Garden    (Node2D, z=-400)  room/room_garden.gd — grass island, path, trees/bushes around the room
│  ├─ Floor     (Node2D, z=-300)  room/room_floor.gd — all floor tiles in ONE _draw (atlas region or flat diamonds)
│  ├─ Walls     (Node2D, z=-250)  room/room_walls.gd — back walls x==0 (left/NW) and y==0 (right/NE), doors, optional windows
│  ├─ WallItems (Node2D, z=-200)  WALL-layer placements (paintings, windows, clocks…)
│  ├─ FloorDecals (Node2D, z=-150) walkable FLOOR placements (rugs, doormats) — always under furniture and Asa
│  ├─ Entities  (Node2D, z=0)     non-walkable FLOOR placements + Asa. Children get z_index = depth rank (see §4)
│  │                              SURFACE placements are children of their parent furniture node
│  ├─ EditorOverlay (Node2D, z=1000)  reserved for Agent 04 (ghost, footprint highlight, handles)
│  └─ AsaLayer  (Node2D, z=0)     reserved for Agent 05 helpers that are NOT depth-sorted (path debug, bubbles use z=1100)
├─ Camera (Camera2D)              room/iso_camera.gd, class_name IsoCamera — fixed iso, pinch-zoom + pan with bounds, no rotation
└─ HUD (CanvasLayer layer=10)     debug FPS label (debug builds), screen space
```

Agent 04 adds its nodes under `Room/EditorOverlay`; Agent 05 adds the Asa node under `Room/Entities` via `room.add_entity()` (§4). Nobody else re-parents or frees nodes owned by `AsaRoom`.

Access: `var main := get_tree().current_scene as AsaHomeMain`, then `main.room`, `main.camera`, `main.state`.

## 2. Coordinates (`res://room/iso.gd`, `class_name Iso`, static)

Matches Agent 02's manifest (`asahome/assets/manifest.json` → `tile`, `projection`).

| const / func | meaning |
|---|---|
| `Iso.TILE_W = 128`, `Iso.TILE_H = 64`, `Iso.WALL_H = 176` | px at zoom 1 |
| `Iso.grid_to_local(g: Vector2) -> Vector2` | `((g.x−g.y)·64, (g.x+g.y)·32)`. Integer `g` = **top corner** of tile `g`. Room-local px. |
| `Iso.tile_center(t: Vector2i) -> Vector2` | `grid_to_local(t + (0.5,0.5))` — where Asa's feet go |
| `Iso.local_to_grid(p: Vector2) -> Vector2` | exact inverse (float grid) |
| `Iso.local_to_tile(p: Vector2) -> Vector2i` | `floor(local_to_grid(p))` |
| `Iso.rotated_footprint(fp: Vector2i, rotation: int) -> Vector2i` | rotation 1/3 swaps w/h |
| `Iso.footprint_rect(pos: Vector2i, fp: Vector2i, rotation) -> Rect2i` | tiles covered; `pos` = min corner (origin tile) |
| `Iso.facing_vector("E"/"S"/"W"/"N") -> Vector2i` | E=+x, S=+y, W=−x, N=−y |

Room-level helpers (`AsaRoom`), which account for the room node and camera:

- `room.viewport_to_tile(viewport_pos: Vector2) -> Vector2i` (touch/mouse event positions)
- `room.viewport_to_grid(viewport_pos) -> Vector2` (float)
- `room.tile_to_viewport(t: Vector2i) -> Vector2` (tile center in viewport px)
- `room.in_bounds(t) -> bool`, `room.size -> Vector2i`, `room.room_def -> Dictionary`

## 3. Scene data (`res://room/scene_state.gd`, `class_name HomeSceneState`)

Engine-side *view model* of `scene.load` / `scene.patch` (contract §4). Never persisted by the engine.

- `state.house_id`, `state.revision:int`, `state.active_room_id`, `state.rooms:{roomId: RoomDef}`, `state.catalog:{furnitureId: FurnitureDef}`, `state.placements:{placementId: PlacementDto}`, `state.asa:Dictionary`.
- `state.apply_load(payload) -> String` → `"ok"` or an error code (`invalid_payload`).
- `state.apply_patch(payload) -> String` → `"ok"`, `"stale"` (revision ≠ local+1 → main sends `request.resync{reason:"revision_gap"}`), or `"invalid_payload"`.
- `state.placements_in_room(roomId) -> Array[Dictionary]`.

**Only `AsaHomeMain` mutates `HomeSceneState`**, and only from host messages. Editor/Asa code reads it.

## 4. Depth sorting (`res://room/depth_sort.gd`, `class_name DepthSort`)

Every node in `Room/Entities` is registered with a **tile-space rect** (float `Rect2`, `[x0,x1)×[y0,y1)`):
- furniture: its rotated footprint rect, e.g. a 2×1 sofa at (3,4) rot 0 → `Rect2(3,4,2,1)`;
- Asa: a small box around the feet, e.g. `Rect2(gx−0.3, gy−0.3, 0.6, 0.6)` where `(gx,gy)` is her float grid position (tile center = `t+0.5`).

Rule (isometric painter's order, works for multi-tile footprints): **A is drawn before B if `A.x1 ≤ B.x0` or `A.y1 ≤ B.y0`** (A is fully behind B along an axis). Rects that do not separate on either axis (overlap, e.g. Asa sitting on a chair) fall back to the key `(cx+cy, sort_bias, id)` where `cx,cy` is the rect center. Implemented as a topological sort (Kahn) with that key as tie-break; cycles (only possible with overlapping rects) are broken by the smallest key. Result → `z_index = rank` (relative to `Entities`).

API on `AsaRoom`:
- `room.add_entity(node: Node2D, rect: Rect2, sort_bias := 0)` — re-parents into `Entities`.
- `room.update_entity_rect(node, rect, sort_bias := 0)` — call when Asa moves (cheap; resort is lazy, once per frame, only when dirty).
- `room.remove_entity(node)`.
- `sort_bias`: higher draws later among overlapping rects (Asa sitting facing E/S: +1; sitting facing W/N: −1 so the backrest covers her, from the sit clip's `sortBias`; asleep on a bed: +1 from the sleep clip; a furniture `frontOverlay` (bunk bed front rails) +2).

Static layers (`Floor`, `Walls`, `WallItems`, `FloorDecals`) are not sorted.

## 5. Furniture nodes (`res://room/furniture_node.gd`, `class_name FurnitureNode`)

Spawned by `AsaRoom` from each `PlacementDto` of the active room + its `FurnitureDef`:
- `node.name = "P_<placementId>"`, `node.placement_id`, `node.furniture_id`, `node.placement`, `node.def`, `node.tile_rect: Rect2i`.
- `node.position = Iso.grid_to_local(pos)` (top corner of the origin tile). The sprite is drawn at `−anchors[rotation]` (manifest `sprites[spriteKey].frames[r]` region of the atlas, per-rotation `anchors`, singular `anchor` = rotation 0 fallback; FurnitureDef.anchor is the last fallback).
- Missing manifest / spriteKey / frame → **placeholder pastel iso box** sized to the footprint (deterministic colour per category/id). Same node API either way.
- `tile_rect` for `WALL` items (ADR-010/014): footprint is `[width, 1]`; rotation 0 covers `width` cells along +x on `y==0`, rotation 1 along +y on `x==0`.
- Layer routing: `WALL` → `WallItems` (rotation 0 = on the y==0 wall / screen NE, rotation 1 = on the x==0 wall / screen NW); `FLOOR` + `walkable:true` → `FloorDecals`; `FLOOR` → `Entities` (sorted); `SURFACE` → child of parent node (`parentId`), lifted by the parent's `surfaceHeightPx` (manifest furniture entry; default 40), drawn after the parent. Missing parent → treated as FLOOR.
- Seats (vc19): SIT items carry manifest `seatHeightPx` (seat-top above the seat-cell centre) and optionally `seatNudgePx` (4 × `[dx, dy]`, per rotation). Engine-only; Kotlin `FurnitureDef` may send `seatHeightPx` to override (optional, ADR-015 style), the manifest is the default. Used only to draw Asa's sit sprite (sprite spec §1.4).
- Beds (vc19): SLEEP items carry manifest `sleepFacing` (4 facings, per rotation; which sleep clip to use) and may name a `frontOverlay` sprite drawn after Asa (`FrontOverlay`, bias +2, same rect/anchor; `bed_bunk_sky`). Engine-only, not part of the contract.
- `node.set_highlight(mode)` (`""`, `"selected"`, `"invalid"`) and `node.modulate` are free for Agent 04 to use; `AsaRoom` resets highlight only on rebuild.

Lookup: `room.placement_node(placementId) -> FurnitureNode` (or null), `room.placement_at(tile: Vector2i) -> String` (topmost non-wall placement on that tile, "" if none), `room.placement_nodes() -> Array`.

## 6. Walkability (for Agent 05 pathfinding and Agent 04 previews)

- `room.is_walkable(t: Vector2i) -> bool`: in bounds, not in `RoomDef.blocked`, not covered by a non-walkable FLOOR placement. Door tiles are walkable (doors only block *placement*, contract §6).
- `room.blocked_tiles() -> Dictionary` (Vector2i → placementId or `"#blocked"`), rebuilt on every load/patch.
- `room.door_tiles() -> Array[Vector2i]`.
- Collision *authority* stays in Kotlin (`HomeGrid`). The engine never decides acceptance.

## 7. Signals (on `AsaRoom` unless noted)

| signal | when |
|---|---|
| `scene_loaded(house_id: String, revision: int)` | after a `scene.load` was applied and nodes rebuilt |
| `scene_patched(revision: int, upserts: Array, removals: Array)` | after a `scene.patch` was applied |
| `layout_changed()` | after load or patch (Asa should re-plan) |
| `active_room_changed(room_id: String)` | active room switched / resized |
| `tile_tapped(tile: Vector2i, viewport_pos: Vector2)` | short tap that was not a pan/pinch |
| `placement_tapped(placement_id: String, tile: Vector2i)` | tap landed on a placement (emitted before `tile_tapped`) |
| `pointer_pressed(tile, viewport_pos)` / `pointer_dragged(tile, viewport_pos)` / `pointer_released(tile, viewport_pos)` | single-finger gesture stream for the editor |

Gesture ownership: in a `pointer_pressed` handler, call `main.camera.claim_gesture()` to stop the camera panning for the rest of that gesture (editor drag). Two fingers always mean pinch-zoom and cancel the claim.

`AsaHomeMain` signals (host messages routed to the owning layer): `edit_mode_changed(payload)` (Agent 04), `request_result(payload)` (04), `asa_command(payload)` (05), `lifecycle_changed(state)` (all), `host_hello(payload)`.

## 8. Sending to Kotlin

`main.send_request(type: String, payload: Dictionary) -> String` — for `request.place|move|remove`: fills `operationId` (UUID v4) and `baseRevision = state.revision` if missing, returns the operationId. `main.send_event(type, payload)` for `event.*`. Never mutate `HomeSceneState` optimistically; wait for `request.result` + `scene.patch`.

## 9. Assets

The engine reads `res://assets/manifest.json` and atlases next to it (`res://assets/atlases/*.webp`), copied from `asahome/assets/` (Agent 02) by `scripts/asahome-export-engine.sh` before import; `asahome/engine/assets/` is git-ignored. Textures import as Lossless (no VRAM compression). If the manifest is absent, everything renders as placeholders. `AssetCatalog` (`res://room/asset_catalog.gd`): `catalog.has_sprite(key)`, `catalog.frame(key, frameKey) -> {texture: Texture2D(atlas), region: Rect2, anchor: Vector2}`, `catalog.furniture_meta(furnitureId)`.

## 10. Room drawing details

- Floor: one floor-style frame per tile (`floorStyleId` → manifest sprite frame `"0"`, anchor (64,0)); `RoomDef.blocked` tiles get a hatched lavender marker; doors on front (cut-away) edges get a floor marker.
- Walls: `wallStyleId` frames `"L"` (x==0 wall, per tile (0,y)) and `"R"` (y==0 wall, per tile (x,0)). Doors on `x==0` use the door fixture's frame `"1"`, on `y==0` frame `"0"`.
- `RoomDef.windows` is **not** in contract v1; windows are WALL placements (`window_*` catalog items). The renderer draws placeholder windows for an optional `windows:[GridPos]` field only if a host ever sends one (unknown fields are otherwise ignored).

## 11. Tests and previews

- `godot --headless --path asahome/engine --script res://tests/test_runner.gd` (suites `iso`, `depth_sort`, `scene_state`, `scene_apply`; `-- --suite=<name>` to run one). Agents 04/05 add `tests/test_<name>.gd` with `func run(t)` and append the name to `SUITES`.
- Real-GPU previews: `xvfb-run -a -s "-screen 0 720x1280x24" godot --rendering-driver opengl3 --path asahome/engine --resolution 720x1280 --script res://tests/capture_preview.gd -- --out=<dir>`.
- Demo payloads (contract v1 shape, catalog room ids): `DemoScene.starter()` (starter_main 6×6), `DemoScene.expanded()` (8×8 after `expand_room:starter_main`), `DemoScene.villa()` (villa_living 16×12 + villa_bedroom).

## 12. Palette and performance

Pastel palette constants in `res://room/palette.gd` (`Palette.FLOOR_A`, …). Budget: floor and walls are one `_draw` each (atlas region draws batch); furniture are `Sprite2D`s sharing the furniture atlas (batched by the GL Compatibility 2D batcher); no per-frame allocations; depth re-sort only when dirty.

## Asa outfit (vc20–vc21)

- Kotlin decides the outfit and sends it in `scene.load.asa.outfit` on every load (entry and every resync): `AsaHomeHostSession(outfit = …)`, wired in `AsaHomeEngineEntry` to `FloatingAsaScheduleMonitor.current(userId)` — the same rule as the floating bubble (`FloatingAsaScheduleAppearance.resolveAppearance`: NIGHT / REST_NIGHT / WAKE (incl. the wake-alarm window) → PAJAMA, WORK / MEAL → OFFICE, otherwise DEFAULT). Unknown values and provider failures → DEFAULT.
- The engine applies it in `AsaController._on_scene_loaded` (`asa.set_outfit`, upper-cased) and on `asa.command {command:"SET_OUTFIT", outfit}`.
- Live mid-session (vc21): `AsaHomeEngineEntry` also runs `FloatingAsaScheduleMonitor.run` for the life of `AsaHomeHostService` and, when the schedule outfit actually changes, pushes an unsolicited `asa.command SET_OUTFIT`. The first tick only records the outfit already applied by `scene.load`, so a debug preview is not overwritten until the block changes. Not persisted by the engine.
- Debug HUD: the button "Đổi đồ (debug)" / "Outfit (debug)" (`RoomHud.btn_outfit`, `AsaHomeMain.debug_cycle_outfit`) cycles DEFAULT → PAJAMA → OFFICE → DEFAULT locally to preview the art. It is not persisted and not sent to Kotlin; the next `scene.load` (or a later live SET_OUTFIT) restores Kotlin's outfit. Visibility is `host.hello.appDebug` (Kotlin `BuildConfig.DEBUG`) OR `OS.is_debug_build()` (editor / engine tests). A release Godot pack inside an app debug APK has `OS.is_debug_build() == false` — that is why the vc20 button was missing on the POCO F5. The button sits in the left landscape column under the FPS label, inset by the safe area (not under the camera cutout).

# AsaHome furniture editor (Agent 04) — `res://editor/**`

Engine-side edit mode for AsaHome. Kotlin stays authoritative (contract §1, ADR-001/007): the editor only
**previews** with a GDScript mirror of `HomeGrid`, sends `request.place|move|remove`, and changes the room only
when the host answers with `request.result` + `scene.patch` (or a fresh `scene.load`).

## Files

| file | class | role |
|---|---|---|
| `grid_rules.gd` | `HomeGridRules` (static) | Mirror of Kotlin `HomeGrid` @ agent/07-persistence `cbd81ef`: rotation mask, bounds, blocked/door tiles, same-layer overlap with the ADR-009 walkable exception, ADR-010 back-wall rule, SURFACE-inside-parent, ADR-011 spot/facing rotation, ADR-007 `blocks_path` warning. Same check order and the same `reason`/`detail` strings. |
| `editor_session.gd` | `FurnitureEditorSession` | Node-free state machine: ghost (place/move), validation, request building, pending / reject / accept / timeout handling. Headless-testable. |
| `furniture_editor.gd` | `FurnitureEditor` | Node under `Room/EditorOverlay` (created by `AsaHomeMain._ready`). Touch input, gesture claim, snapping, ghost drawing, dimming the original while moving. |
| `editor_hud.gd` | `FurnitureEditorHud` | Screen-space buttons (CanvasLayer 11): Sắp xếp/Xong toggle, + Thêm đồ, Xoay, Cất đi, Hủy, Đặt/Chuyển, status line, optional inventory tray. |
| `editor_strings.gd` | `EditorStrings` | vi (default) / en (`host.hello.locale` starting with `en`) strings, reject reasons. |

## Touch UX

- **Enter edit mode**: host `edit.mode{enabled:true}` or the in-engine **Sắp xếp** button (engine-local, no data change). **Xong** / `edit.mode{enabled:false}` exits and drops the ghost. The buttons re-emit `AsaHomeMain.edit_mode_changed({enabled, source:"engine"})`, the same signal the host message uses, so AsaController (Agent 05) idles and ignores taps in edit mode; outside edit mode the editor ignores taps/long-presses entirely (Asa interactions own them).
- **From inventory**: host `edit.mode{enabled:true, pendingFurnitureId}` → ghost auto-placed at the valid tile nearest the room centre (WALL items: nearest back-wall slot). Optional `edit.mode.inventory:[{furnitureId, available}]` fills an in-engine tray; `+ Thêm đồ` sends `event.ui{action:"OPEN_INVENTORY", category:"FURNITURE"}` so the Android inventory can open.
- **Pick up**: long-press (0.45 s, finger still within 14 px) on a placed item → ghost + drag with the same finger (`camera.claim_gesture()`), light haptic on mobile. Moving the finger before 0.45 s pans the camera instead; a second finger cancels (pinch always wins, scene API §7).
- **Select**: tap a placed item (topmost: a laptop on a desk wins over the desk). Tapping another item while the selection is unchanged switches selection; tapping a free tile moves the ghost there.
- **Drag**: press on/near the ghost (±0.6 tile) claims the gesture; the ghost keeps the grab offset and snaps with `round(finger_grid + offset)`; clamped inside the room. WALL items: the finger side picks the wall (`g.x ≥ g.y` → rotation 0 on `y==0`, else rotation 1 on `x==0`) and the position along the wall uses `g.x−g.y` / `g.y−g.x`, which works for touches on the floor or on the wall face.
- **Rotate**: next allowed rotation clockwise (skips disallowed ones; disabled for single-rotation items). WALL items switch walls `(k,0) r0 ↔ (0,k) r1`.
- **Colours**: green = preview ok, red = preview rejected (status line says why), grey pulsing = waiting for Kotlin. Moving item's real node is only dimmed (alpha 0.35).
- **Confirm (Đặt / Chuyển)** enabled only when the preview is green and the move actually changes something. **Cất đi** = `request.remove` (label shows `+N` when SURFACE items will go back to inventory with it, ADR-012).

## Wire messages (contract v1)

| out | payload |
|---|---|
| `request.place` | `{operationId, baseRevision, furnitureId, roomId, pos:{x,y}, rotation}` + `parentId` for SURFACE items (see below) |
| `request.move` | `{operationId, baseRevision, placementId, pos:{x,y}, rotation}` |
| `request.remove` | `{operationId, baseRevision, placementId}` |
| `request.resync` | `{reason:"stale_revision"}` after a `stale_revision` reject, `{reason:"request_timeout"}` after no answer |
| `event.ui` | `{action:"OPEN_INVENTORY", category:"FURNITURE"}` |

`operationId` = UUID v4 from `main.send_request`, `baseRevision` = `state.revision` at confirm time.
Pending rules: one request at a time; no edits while pending; a `request.result` for another `operationId` is ignored;
`accepted:true` waits until `state.revision >= result.revision` (patch may arrive before or after the result);
rejected → ghost stays, reason shown; no answer in 6 s → **one** resend with the same `operationId` and `baseRevision`
(idempotent replay, contract §6.1), then `no_response` + resync.

### Additive fields used (contract §7 allows optional fields; need Orchestrator sign-off / host support)

1. `request.place.parentId` — the v1 table has no parent for SURFACE items, but Kotlin `LayoutChange.Place.parentPlacementId` needs it (without it Kotlin answers `collision/needs_surface`). The editor detects the parent (a FLOOR placement with `hasSurface` whose cells contain the ghost). **Host decoder must map it.**
2. `request.result.detail` — shown when present (Kotlin `LayoutRejection.detail`: `overlap`, `door_tile`, `not_on_wall`, `has_surface_items`, …). Without it the generic reason text is shown.
3. `edit.mode.inventory:[{furnitureId, available}]` — optional; when present, items not listed or with `available ≤ 0` preview as `quantity_exceeded`.
4. `FurnitureDef.hasSurface` — not in v1 `FurnitureDef`; the editor reads it from the def if present, else from the Agent 02 manifest entry (`hasSurface`). Same fallback for `walkable`/`footprint`/`rotations`.

## Tests

```
G=/path/Godot_v4.7.2-stable_linux.x86_64
$G --headless --path asahome/engine --import
$G --headless --path asahome/engine --script res://tests/test_runner.gd            # all suites
$G --headless --path asahome/engine --script res://tests/test_runner.gd -- --suite=grid_parity
```

Suites: `grid_rules` (HomeGridTest ported assert by assert + wire normalisation), `grid_parity` (shared fixture),
`editor_session` (state machine, request shapes, reject/accept/timeout, no optimistic mutation), `editor_flow`
(main.tscn + fake transport end-to-end: gesture claim, snapping, HUD buttons, long-press, wire messages).

Parity fixture: `asahome/contract/fixtures/home_grid_parity_v1.json` (55 checks + cells/rotateOffset/rotateFacing/interactionCells).
Kotlin twin: `asahome/contract/kotlin/HomeGridParityTest.kt` → copy to `shared/src/androidHostTest/kotlin/io/github/tavantuan24/asalife/asahome/data/`
once `HomeGrid` (agent/07) is on the integration branch, then `./gradlew :shared:testAndroidHostTest --tests '*HomeGridParityTest*'`.

PCK: not committed by Agent 04 (binary; re-exported once at integration with `scripts/asahome-export-engine.sh`).

Previews (real GL via xvfb): `res://tests/capture_editor_preview.gd -- --out=<dir>`.

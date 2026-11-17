# AsaHome — Asa character: sprite-sheet spec, movement and behaviour (Godot side) — v1

Owner: Agent 05 (Asa Character & Movement). Code: `asahome/engine/asa/**`. Consumers: Asa Asset / Asa Reviewer (art), Agent 02 (asset pipeline), Agent 03 (renderer), Agent 04 (editor), Agent 08 (QA).
Status: **v1 for Wave 2.** Binding conventions: ADR-011 (spot rotation), ADR-014 (projection, facing letters), ADR-009 (rugs walkable), ADR-007 (unreachable interactions are skipped).

> **Art status.** No Asa art is committed. The engine draws a neutral pastel capsule placeholder until an approved sheet set is installed. Agent 02's `PREVIEW_ONLY` sheets (`/workspace/asahome-02/preview/asa/sheets`) were only loaded locally for screenshots via `--asa-sheets=`; they are not in git and not in the PCK. Final art goes through Asa Asset → Asa Reviewer → user approval and must not redesign Asa.

## 1. Sprite sheets

### 1.1 Files

```text
asahome/assets/asa/asa_sheets.json                      descriptor (below)
asahome/assets/asa/asa_<outfit>_<state>_<F>_<N>f_<cell>.webp   one clip = one horizontal strip
```

`scripts/asahome-export-engine.sh` copies `asahome/assets/asa/` to `res://assets/asa/` (git-ignored) only when `asa_sheets.json` exists. `AsaSpriteSet.load_descriptor()` reads `res://assets/asa/asa_sheets.json`; if it is missing or invalid the placeholder is used (same node API).

- `outfit` ∈ `default | pajama | office` (contract `asa.outfit` `DEFAULT | PAJAMA | OFFICE`, lower-cased).
- `state` ∈ `idle | walk | sleep | sit | read`.
- `F` ∈ `E | S | W | N` — **the direction Asa's body faces**, ADR-014 letters: `E = +x` (screen **SE**, towards the viewer, right), `S = +y` (screen **SW**, towards the viewer, left), `W = −x` (screen **NW**, back to the viewer, left), `N = −y` (screen **NE**, back to the viewer, right). Agent 02's preview names `SE/SW/NW/NE` map to `E/S/W/N`.
- **Every facing is drawn.** The engine never mirrors a facing (mirroring moves Asa's hair clip to the wrong side, as found in the Wave 1 preview).
- `N` frames, left to right, each `cell` px (default 144×144), lossless WebP RGBA, transparent background, no padding between cells.

### 1.2 Descriptor `asa_sheets.json`

```json
{
  "spec": "asahome-asa-sheets/1",
  "cell": [144, 144],
  "footAnchor": [72, 128],
  "displayScale": 1.0,
  "outfits": {
    "default": {
      "idle_E": {"file": "asa_default_idle_E_6f_144.webp", "frames": 6, "fps": 6, "loop": true},
      "walk_E": {"file": "asa_default_walk_E_8f_144.webp", "frames": 8, "fps": 10},
      "sit_E":  {"file": "asa_default_sit_E_4f_144.webp",  "frames": 4, "fps": 4, "footAnchor": [72, 128]}
    },
    "pajama": {}, "office": {}
  }
}
```

| field | meaning |
|---|---|
| `spec` | must be `asahome-asa-sheets/1`, otherwise the set is rejected (`unsupported_spec`) |
| `cell` | frame size px (per clip override `cell`) |
| `footAnchor` | px inside a cell that sits on the ground point (per clip override). Standing/walking: between the feet. Poses: see §1.4 |
| `displayScale` | multiplier at camera zoom 1. Asa's standing height should be ≈ 124 px at zoom 1 (0.97 tile heights, the renderer's probe size) |
| `frames`, `fps`, `loop` | strip length, playback rate, looping (non-looping clips hold the last frame) |

Default fps when omitted: idle 6, walk 10, sleep 2, sit 4, read 4. Walk speed is 1.2 tiles/s (user decision 2026-11-16, was 2.2); an 8-frame walk at 10 fps covers 0.96 tiles per cycle — draw the stride for that.

### 1.3 Required clips (per outfit)

| state | facings | notes |
|---|---|---|
| `idle` | E, S, W, N | loop, subtle (breathing/blink). Also the fallback for any missing clip of the same facing |
| `walk` | E, S, W, N | loop |
| `sit` | E, S, W, N | Asa seated, body facing `F` (the furniture front). The art draws the seat surface 30 px above the seat-cell centre (hip contact at sprite (72,98)); per-seat differences are an engine offset (§1.4). Shipped vc19: `asa_default_sit_{E,S}_4f_144.webp`, `asa_default_sit_{W,N}_4f_144_v2.webp`, 4 f @ 4 fps (approved t264) |
| `sleep` | E, S, W, N | lying on a bed; `F` = the side she got in from turned around (see §2.3), or the bed's manifest `sleepFacing[rotation]` when present. Draw lying along the bed's long axis. Shipped vc19: `asa_default_sleep_{E,S,W}_4f_144_v2.webp`, `asa_default_sleep_N_4f_144.webp`, 4 f @ 2 fps, sortBias +1 (approved 2026-11-17) |
| `read` | E, S, W, N | standing, facing the shelf/desk, holding a book. Shipped vc19: `asa_default_read_{E,S,W,N}_8f_144.webp`, 8 f @ 4 fps, normal foot anchor + feet box (approved 2026-11-17) |

Shipped vc20 (`pajama`, approved 2026-11-17 13:57 +07): `asa_pajama_idle_E_6f_144_v2.webp`, `asa_pajama_idle_{S,W,N}_6f_144.webp` (6 f @ 6 fps, loop) and `asa_pajama_walk_{E,S,W,N}_8f_144.webp` (8 f @ 10 fps, loop). Shipped vc21 (`office`, approved 2026-11-17 15:22 +07): `asa_office_idle_{E,S,W,N}_6f_144.webp` (6 f @ 6 fps, loop) and `asa_office_walk_{E,S,W,N}_8f_144.webp` (8 f @ 10 fps, loop); no glasses and no beret on idle/walk (glasses are reserved for a future desk-work pose). Shipped vc21 pajama poses (approved 2026-11-17 16:38 +07): `asa_pajama_sit_{E,S,W,N}_4f_144.webp` (4 f @ 4 fps, sortBias E/S +1, W/N −1), `asa_pajama_read_{E,S,W,N}_8f_144.webp` (8 f @ 4 fps, order [0,0,0,1,2,3,0,0] baked into the strip), `asa_pajama_sleep_{E,S,W,N}_4f_144.webp` (4 f @ 2 fps, sortBias +1). Shipped vc21 office poses (approved 2026-11-17 17:48 +07, t270u): `asa_office_sit_{E,S,W,N}_4f_144.webp` and `asa_office_read_{E,S,W,N}_8f_144.webp` (same cell, footAnchor, fps, sortBias and baked read order as the pajama/default clips). Office sleep still draws the `default` sleep clip. Desk-work still falls back to the office sit clip until approved `work_*` art lands (`test_asa_outfit.gd`, `test_asa_work.gd`).

Minimum to ship: `default` idle + walk × 4 facings. Lookup fallback per frame: `outfit state_F → default state_F → outfit idle_F → default idle_F → placeholder`. A missing file is skipped (logged as absent clip).

### 1.4 Anchors and depth

- The node origin is Asa's feet ground point in room-local px: `Iso.grid_to_local(pos)` (ADR-014 `P(x,y)`), with `pos` the float grid position (tile centre = `t + 0.5`). The frame is drawn with its `footAnchor` at the origin, scaled by `displayScale`.
- `sit`: origin = centre of the seat cell (the furniture cell next to the approach spot). `sleep`: origin = centre of the bed's footprint. Art includes the lift onto the seat/mattress.
- Seat height (vc19): the sit art assumes a seat surface `ART_SEAT_PX = 30` px above the seat-cell centre. Each SIT item carries manifest `seatHeightPx` (measured from the painted art: centre of the seat-top surface above the seat-cell centre); the sprite is drawn at `y − (seatHeightPx − 30)`. Narrow seats may carry `seatNudgePx`: four `[dx, dy]` screen-px offsets, one per placement rotation, that centre her hips on the painted cushion. Neither changes the depth rect. Without a sit clip the placeholder capsule is lifted by `seatHeightPx` (the old fixed `PLACEHOLDER_LIFT` for SIT is gone; SLEEP keeps 30 px for the placeholder only — the real sleep clip draws the mattress lift itself).
- Sleep facing (vc19): the painted beds keep the pillow at the back in all four rotations (r2 looks like r0, r3 like r1), so each SLEEP item carries manifest `sleepFacing` = `["S","W","S","W"]` and the engine picks the clip by it instead of the approach side; N/E sleep clips are used only by beds without it.
- Front overlay (vc19): a bed can name a `frontOverlay` sprite — a cut of its own front pixels (same frames/anchors) the engine draws after Asa with sort bias +2. `bed_bunk_sky` uses it so the upper bunk's front bars, front posts, ladder and foot end cover her (`tools/asahome-pipeline/pack_bunk_front_overlay.py`).
- Depth (renderer API §4): walking/idle/read register a feet box `Rect2(pos − 0.3, 0.6×0.6)`; `sit` and `sleep` register the furniture's footprint rect plus a `sort_bias` tie-break. `sleep`: the clip's `sortBias` (+1, drawn right after the bed; the bunk overlay +2 after her). `sit`: the clip's `sortBias` from `asa_sheets.json`, default E/S +1 (drawn after the seat, legs over the front edge) and W/N −1 (drawn before the seat, so the backrest covers her lower back; sit v2 art draws full legs for that). Keep pose art inside the furniture's screen silhouette plus Asa's height, or it may overlap objects in front.

### 1.5 Placeholder (committed)

`AsaCharacter._draw_placeholder()`: pastel capsule (outfit colour: default pink, pajama lavender, office sky), skin-tone head, a dot towards the facing (small dark "face" for E/S, hair patch for W/N), soft shadow, a 4 px walk bob, a shorter capsule for `sit`, a lying capsule for `sleep`, a mint book for `read`. It is deliberately not Asa.

## 2. Movement and behaviour

### 2.1 Pathfinding (`AsaPathfinder`)

- **4-neighbour A\*** (E, S, W, N). Chosen because Asa has 4-direction art: each path segment is one facing, and corner cutting cannot happen (every step crosses a shared tile edge, so Asa never squeezes diagonally between two blocked tiles).
- Cost 1 per step + 0.001 per turn (search state = tile + arrival direction): always shortest in steps, fewest turns among equals (less zig-zag). Heuristic Manhattan. Deterministic.
- Walkable = `AsaRoom.is_walkable(t)`: in bounds, not `RoomDef.blocked`, not under a non-walkable FLOOR placement. Rugs/doormats are walkable (ADR-009); door tiles are walkable.
- Blocked or unreachable target → walk to the reachable tile closest to it (squared distance, then fewer steps, then y, x) and report it (§3). Start tile blocked (furniture placed on Asa) → nearest walkable tile.
- Measured (headless, this box, Godot 4.7.2 desktop): villa 16×12 avg 0.05 ms / worst 0.41 ms over 201 paths; unreachable plan incl. BFS fallback 0.45 ms. Target was < 2 ms.

### 2.2 Movement (`AsaCharacter`)

- Constant 1.2 tiles/s (user decision 2026-11-16, was 2.2) along tile centres; leftover distance carries across waypoints (no slow-down at corners). Facing = dominant axis of the current segment.
- Re-plan on every `layout_changed` (after `scene.load`/`scene.patch`): from the tile under her feet (or the last reached tile if that one became blocked), towards the same target. A re-plan that continues along her current segment does not make her step back.
- Depth rect is re-registered only when its floor/ceil edges change (relation to integer furniture rects) or the pose changes; `AsaRoom` re-sorts lazily once per frame. The controller runs with `process_priority = −10`, before `AsaRoom._process`, so there is no one-frame depth lag.
- Measured: villa corner-to-corner walk 0.007 ms/frame (tick + resorts).

### 2.3 Interactions (state machine)

`IDLE → WALK → IDLE`, or `IDLE/WALK → WALK(approach) → POSE → IDLE`.

1. Tap a placement (or `asa.command INTERACT`): kind = `FurnitureDef.interaction` → manifest `interaction` → id heuristic (`bed_*` SLEEP; `sofa_/armchair_/chair_/stool_/bench_*` SIT; `bookshelf_*` READ; only for catalogs without interaction data). Explicit `null` = not interactive (the tap then walks to the nearest reachable tile).
2. Spots: `FurnitureDef.interactionSpots` → manifest `spots` → defaults (`SLEEP {dx:0, dy:h, N}`, `SIT/READ {dx:w, dy:(h−1)/2, W}`), rotated per ADR-011 (`(dx,dy) → (h−1−dy, dx)`, swap w/h, facing N→E→S→W), world tile = `pos + offset`. A READ tile that lands strictly behind the footprint (`x+y` < min footprint `x+y`) is then flipped to the opposite, screen-near side (facing reversed) so Asa stands in front of the shelf at every rotation. The reachable spot with the shortest path wins. None reachable → `CANCELLED/unreachable`, Asa stays (ADR-007).
3. On arrival: `SIT` and `SLEEP` move onto the furniture (seat cell / bed centre), body turns to the opposite of the approach facing (sofa rot 0, approach W → sits facing E = the sofa front); `READ` (and unknown kinds, anim `USE`) stays on the spot facing the furniture. `event.interaction STARTED`.
4. Pose ends (`FINISHED` + reason) on: tapping the same furniture again (`toggled`), any other walk/interaction (`interrupted`), `asa.command IDLE` (`stopped`), timeout (SIT/READ 45 s; SLEEP none) (`timeout`), the furniture moving/being removed (`layout_changed`), a new `scene.load` (`relocated`). Asa returns to the spot tile.
5. Approach aborted before the pose → `CANCELLED` (`interrupted`, `stopped`, `removed`, `unreachable`). If the furniture moves during the approach, Asa re-targets its new spot without an event.

### 2.4 Idle, lifecycle, reduced motion, edit mode

- After 6–14 s idle: 60 % wander to a reachable tile 2–4 steps away, 40 % turn left/right. Seeded RNG.
- `app.lifecycle PAUSED`: the tree is paused (Asa nodes are PAUSABLE) and the controller also stops its clock: no movement, no timers, no events. `RESUMED` continues the walk.
- `host.hello reducedMotion:true`: no autonomous wander/turns; every clip shows frame 0 (same rule as floating Asa). User-requested walks and interaction approaches do **not** animate (vc18 decision): Asa appears at the goal tile on the next tick, facing along the last path segment, then arrives normally (poses still start). Reason: a held walk frame sliding over the floor reads as gliding, and continuous travel is exactly the motion the setting asks to remove; a teleport keeps the result (where Asa is) without the movement. `event.asa_state` is still sent for the new tile.
- `edit.mode enabled:true`: taps are left to the editor (Agent 04); no wandering.
- `scene.load`: Asa goes to `asa.pos/facing/outfit` if `asa.roomId` is the active room, else to the active room's first door tile. A placement covering her tile snaps her to the nearest walkable tile.

## 3. Bridge usage (contract v1, FROZEN)

Asa only *sends* `event.*`; it never sends `request.*` and never mutates `HomeSceneState`. Kotlin may persist her last position from `event.asa_state` (non-critical).

| message | when | payload |
|---|---|---|
| `asa.command` (host→engine) | handled | `WALK_TO {target}`, `INTERACT {placementId}`, `IDLE`, `SET_OUTFIT {outfit}`; unknown → `engine.error {code:"invalid_command"}`; `INTERACT` on a non-interactive/unknown placement → `event.interaction {phase:"CANCELLED", reason:"not_interactive"}` |
| `event.asa_state` | on tile/facing/anim change, coalesced, **≥ 0.5 s apart (≤ 2 Hz)**, deduplicated | `{roomId, pos:{x,y}, facing, anim}`; anim ∈ `IDLE, WALK, SLEEP, SIT, READ, USE` |
| `event.interaction` | STARTED / FINISHED / CANCELLED (§2.3) | `{placementId, kind, phase}` |

**Additive optional fields (need Orchestrator ADR to be recorded; contract §2 says unknown fields are ignored, so no version bump):**
- `event.asa_state.reachable: false`, `target: GridPos` (requested), `goal: GridPos` (where she goes instead) — only on the first state after an unreachable walk.
- `event.interaction.reason: String` on FINISHED/CANCELLED (`toggled, interrupted, stopped, timeout, layout_changed, relocated, removed, unreachable, not_interactive`).

## 4. Hooks outside `asahome/engine/asa/**`

- `asahome/engine/main.gd`: one line in `_ready`: `AsaController.install(self)`.
- `scripts/asahome-export-engine.sh`: copy `asahome/assets/asa/` when `asa_sheets.json` exists.
- `asahome/engine/tests/`: `test_asa_{spots,path,sprites,character}.gd`, `asa_fixtures.gd`, `capture_asa_preview.gd`; suites appended to `test_runner.gd` `SUITES`.

## 5. Tests and previews

```bash
G=/path/to/Godot_v4.7.2-stable_linux.x86_64
$G --headless --path asahome/engine --import
$G --headless --path asahome/engine --script res://tests/test_runner.gd                      # all suites
$G --headless --path asahome/engine --script res://tests/test_runner.gd -- --suite=asa_path  # one suite
xvfb-run -a -s "-screen 0 720x1280x24" $G --rendering-driver opengl3 --path asahome/engine --resolution 720x1280 \
  --script res://tests/capture_asa_preview.gd -- --out=/abs/dir [--gif-frames=1] [--asa-sheets=/abs/local/asa_sheets.json]
```

## 6. Known limits (v1)

- Single active room: Asa does not walk between rooms (doors are only her entry point on load).
- No pose art yet: with preview sheets, poses fall back to `idle_F` at the pose anchor (she "stands" on the bed). Placeholder poses are shapes only.
- No transition clips (sit-down/stand-up); pose starts/ends instantly.
- Asa is not an obstacle for the editor; Kotlin's `HomeGrid` does not know her position (furniture may be placed on her; she then snaps aside).
- 4-direction movement only (no diagonals) by design.

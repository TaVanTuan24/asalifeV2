# AsaHome status

Maintained by the Main Orchestrator (Agent 00). States: NOT_STARTED, IN_PROGRESS, BLOCKED, IN_REVIEW, DONE.
Base: `main` @ `6fec447`. Agent branches `agent/0N-*`; Wave 1 agents branch from `agent/01-architecture`. Nothing goes to `main` without explicit user approval.

Last update: 2026-11-16 19:00 (UTC+7) by Agent 01. Renderer: **Godot 4.7.2** (ADR-003, user decision t257). Contract v1 and schema v16: **FROZEN** (Orchestrator 2026-11-16).

## Wave 0 — foundations

| ID | Task | Agent | State | Depends on | Evidence |
|---|---|---|---|---|---|
| W0-01 | Repo audit | 01 | DONE | — | `ASAHOME_ARCHITECTURE.md §1` |
| W0-02 | Baseline `scripts/verify.sh` on 6fec447 | 01 | IN_REVIEW (build+lint+assemble PASS, UTC 497/436 PASS; Saigon/LA see PoC doc §1.1) | — | `ASAHOME_POC_GODOT.md §1` |
| W0-03 | Godot 4.7.2 embedding PoC (`:asahome-godot`, gated) | 01 | IN_REVIEW — box checks DONE; device run BLOCKED on POCO F5 manual test | W0-02 | `ASAHOME_POC_GODOT.md` |
| W0-04 | Renderer decision | 01 → user | DONE (Godot, t257) | W0-03 | ADR-003 |
| W0-05 | Bridge contract v1 | 01 | DONE (FROZEN) | W0-04 | `ASAHOME_API_CONTRACT.md` |
| W0-06 | Data schema v16 + migration plan | 01 | DONE (FROZEN) | W0-01 | `ASAHOME_DATA_SCHEMA.md` |
| W0-07 | Initial QA plan | 08 | NOT_STARTED | W0-01 | — |
| W0-08 | POCO F5 PoC test (`ASAHOME_POC_GODOT.md §5`) | user / 08 | BLOCKED (waiting for user) | W0-03 | Drive id `1Mk6w5FzEJ4BXPbCsIJ50vK6b1z0k5ICl` |

## Wave 1 — foundation (02, 06, 07, 08)

| ID | Task | Agent | State | Depends on |
|---|---|---|---|---|
| W1-01 | Asset sourcing (Kenney/Quaternius/KayKit/Poly Haven/itch.io), license ledger | 02 | NOT_STARTED | W0-06 |
| W1-02 | Blender → isometric 4-rotation sprites → atlases → `manifest.json` (+ import into Godot project) | 02 | NOT_STARTED | W1-01 |
| W1-03 | Asa 4-direction idle/walk + sit/sleep/read sheets (identity preserved) | 02 | NOT_STARTED | — |
| W1-04 | Room v16 entities, DAOs, `Migration15To16`, 16.json, migration tests | 07 | NOT_STARTED | W0-06 |
| W1-05 | `HomeGrid` (footprint/rotation/bounds/collision) + tests + contract fixtures | 07 (+08 fixtures) | NOT_STARTED | W0-05 |
| W1-06 | Catalog seeder from manifest; Starter Room grant | 07 | NOT_STARTED | W1-04 (stub manifest OK) |
| W1-07 | `PurchaseHomeItemUseCase` on existing ledger, idempotency, I1/I7 | 06 | NOT_STARTED | W1-04 |
| W1-08 | House catalog, furniture shop, projects rules (expand, floor, wallpaper, balcony, extra room, upgrade) | 06 | NOT_STARTED | W1-07 |
| W1-09 | Typed bridge messages + codec in `shared/commonMain/asahome/bridge`; move `BridgeEnvelope` there | 01 | NOT_STARTED | W0-05 |
| W1-10 | QA plan, contract fixtures, migration test plan, perf harness design | 08 | NOT_STARTED | W0-05, W0-06 |

## Wave 2 — engine (03, 04, 05) in `asahome/engine` (GDScript)

| ID | Task | Agent | State | Depends on |
|---|---|---|---|---|
| W2-01 | Room scenes, iso grid, floor/walls/doors/windows, camera pan/zoom, y-sort depth | 03 | NOT_STARTED | W1-02, W0-08 |
| W2-02 | `scene.load`/`scene.patch` application, room appearance | 03 | NOT_STARTED | W2-01, W1-09 |
| W2-03 | Furniture editor: select, drag/drop, snap, rotate, preview, GDScript validation mirror, `request.*` | 04 | NOT_STARTED | W2-01, W1-05 fixtures |
| W2-04 | Asa: 4-dir idle/walk, tap-to-move, A* (AStarGrid2D), avoidance, re-plan | 05 | NOT_STARTED | W2-01, W1-03 |
| W2-05 | Interactions: bed SLEEP, sofa SIT, desk READ (`event.interaction`) | 05 | NOT_STARTED | W2-04 |
| W2-06 | `applyLayoutRequest` (revision, contract §6) | 07 | NOT_STARTED | W1-04, W1-05, W1-09 |

## Wave 3 — integration (00 + 01)

| ID | Task | Agent | State | Depends on |
|---|---|---|---|---|
| W3-01 | `AsaHome` route/entry (replace Settings PoC button), back navigation, make `asahome.godot` default | 00/01 | NOT_STARTED | W2-* |
| W3-02 | Shop/inventory/house list Compose screens wired to economy | 06 | NOT_STARTED | W1-08 |
| W3-03 | House switching, projects, restart/corruption tests | 06/07/08 | NOT_STARTED | W3-02 |

## Wave 4/5 — QA and release

| ID | Task | Agent | State | Depends on |
|---|---|---|---|---|
| W4-01 | POCO F5 performance (60 FPS target) + low-end check | 08 | NOT_STARTED | W3-* |
| W4-02 | Leak check (main and `:asahome` processes) | 08 | NOT_STARTED | W3-* |
| W4-03 | verify.sh extended (Godot headless tests, PCK export), release build, APK size report | 08/00 | NOT_STARTED | W3-* |
| W4-04 | Licenses, docs, final report | 01/02/00 | NOT_STARTED | all |

## Blockers / risks

| ID | Blocker | Impact | Owner | Next step |
|---|---|---|---|---|
| B-01 | No emulator on the box | All device gates need the POCO F5 | 00 | User runs `ASAHOME_POC_GODOT.md §5` |
| B-02 | APK +73 MB per arm64 install | Accepted by user (t257) | — | — |
| B-03 | GitHub Actions billing-blocked | Local verification only | 00 | `scripts/verify.sh` |
| B-04 | House prices vs income (100 coins/day ⇒ Dream Villa ≈ 600 days) | Balance | 06 → user | Q3 |

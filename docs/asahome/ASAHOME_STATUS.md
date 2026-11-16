# AsaHome status

Maintained by the Main Orchestrator (Agent 00). States: NOT_STARTED, IN_PROGRESS, BLOCKED, IN_REVIEW, DONE.
Base: `main` @ `6fec447`. Integration branch: `asahome/integration` (to be created by the Orchestrator from `main`). Agent branches: `agent/0N-<name>`.

Last update: 2026-11-16 (UTC+7) by Agent 01 (Wave 0).

## Wave 0 — foundations

| ID | Task | Agent | State | Depends on | Evidence |
|---|---|---|---|---|---|
| W0-01 | Repo audit (modules, nav, UI, currency, Room v15, assets, toolchain, ABIs) | 01 | IN_REVIEW | — | `ASAHOME_ARCHITECTURE.md §1` |
| W0-02 | Baseline `scripts/verify.sh` on 6fec447 | 01 | IN_REVIEW | — | `ASAHOME_POC_GODOT.md §1` |
| W0-03 | Godot 4.7.2 embedding PoC (gated module `:asahome-godot`) | 01 | IN_REVIEW (device run BLOCKED: no emulator; needs POCO F5 manual test) | W0-02 | `ASAHOME_POC_GODOT.md` |
| W0-04 | Renderer decision Godot vs Compose Canvas | 01 → 00 | IN_REVIEW (needs Orchestrator + user approval) | W0-03 | `ASAHOME_DECISIONS.md` ADR-003 |
| W0-05 | Bridge contract v1 | 01 | IN_REVIEW (DRAFT) | W0-04 | `ASAHOME_API_CONTRACT.md` |
| W0-06 | Data schema v16 + migration plan | 01 | IN_REVIEW (DRAFT) | W0-01 | `ASAHOME_DATA_SCHEMA.md` |
| W0-07 | Initial QA plan | 08 | NOT_STARTED (Orchestrator spawns) | W0-01 | — |

## Wave 1 — independent foundations (start after contracts approved)

| ID | Task | Agent | State | Depends on |
|---|---|---|---|---|
| W1-01 | Asset sourcing with verified licenses (CC0/CC-BY/MIT), license ledger | 02 | NOT_STARTED | W0-06 (catalog fields) |
| W1-02 | Isometric render pipeline (Blender → 4-rotation sprites → WebP atlases → `manifest.json`) | 02 | NOT_STARTED | W1-01 |
| W1-03 | Asa 4-direction walk + sit/sleep/read sprite sheets (from existing Asa art, identity preserved) | 02 + 06 | NOT_STARTED | — |
| W1-04 | Room v16 entities, DAOs, `Migration15To16`, schema 16.json, migration tests | 03 | NOT_STARTED | W0-06 approved |
| W1-05 | `HomeGrid` (footprint/rotation/bounds/collision) + unit tests | 03 | NOT_STARTED | W0-05 approved |
| W1-06 | Catalog seeder from manifest; Starter Room grant | 03 | NOT_STARTED | W1-04, W1-02 (stub manifest OK) |
| W1-07 | Economy: `PurchaseHomeItemUseCase` on existing ledger, idempotency, invariants I1/I7 | 07 | NOT_STARTED | W1-04 |
| W1-08 | Typed bridge messages + JSON codec in `shared/commonMain/asahome/bridge` | 01 | NOT_STARTED | W0-05 approved |
| W1-09 | QA: contract fixtures, migration test plan, perf harness design | 08 | NOT_STARTED | W0-05, W0-06 |

## Wave 2 — engine and simulation

| ID | Task | Agent | State | Depends on |
|---|---|---|---|---|
| W2-01 | Renderer (per ADR-003): iso projection, depth sort, atlas drawing, camera pan/zoom | 05 | NOT_STARTED | W0-04, W1-02 |
| W2-02 | Placement edit mode (ghost, snap, rotate, invalid tint) using `HomeGrid` | 05 | NOT_STARTED | W1-05, W2-01 |
| W2-03 | A* 4-direction pathfinding, obstacle avoidance, re-plan on layout change | 06 | NOT_STARTED | W1-05 |
| W2-04 | Asa behaviour: idle/wander, 3 interactions (bed SLEEP, sofa SIT, desk READ) | 06 | NOT_STARTED | W2-03, W1-03 |
| W2-05 | Layout request handling (`applyLayoutRequest`, revision, contract §6) | 03 | NOT_STARTED | W1-04, W1-05, W1-08 |

## Wave 3 — product integration

| ID | Task | Agent | State | Depends on |
|---|---|---|---|---|
| W3-01 | `AsaHome` route + entry point from Today/Corner, back navigation | 04 | NOT_STARTED | W2-01 |
| W3-02 | House shop (5 houses), furniture shop, inventory, purchase confirmations | 04 + 07 | NOT_STARTED | W1-07 |
| W3-03 | House switching, room appearance, projects (unlock room) | 03 + 04 | NOT_STARTED | W3-02 |
| W3-04 | Persistence restart tests, corruption guard on load | 03 + 08 | NOT_STARTED | W2-05 |

## Wave 4 — hardening and delivery

| ID | Task | Agent | State | Depends on |
|---|---|---|---|---|
| W4-01 | Performance benchmark on POCO F5 (+ a low-end device if available), report | 08 | NOT_STARTED | W3-* |
| W4-02 | Memory leak check (LeakCanary debug run / heap dumps) | 08 | NOT_STARTED | W3-* |
| W4-03 | `verify.sh` extended with AsaHome tests, release build, APK size report | 08 + 00 | NOT_STARTED | W3-* |
| W4-04 | Third-party license docs, architecture docs, final report | 01 + 02 + 00 | NOT_STARTED | all |

## Blockers / risks

| ID | Blocker | Impact | Owner | Next step |
|---|---|---|---|---|
| B-01 | No emulator on the box (KVM not accessible) | Godot PoC cannot be run on Android here; all device gates need the POCO F5 | 00 | User installs the PoC APK and runs `ASAHOME_POC_GODOT.md §5` |
| B-02 | Godot native library size (+~71–74 MB uncompressed per ABI) | APK growth needs user approval | 00 | Decide in ADR-003 |
| B-03 | GitHub Actions billing-blocked | Only local verification | 00 | Keep using `scripts/verify.sh` |
| B-04 | House prices vs income (100 coins/day ⇒ Dream Villa ≈ 600 days) | Product balance | 07 → user | Open question Q3 |

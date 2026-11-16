# AsaHome master plan

Status: **DRAFT — pending Main Orchestrator approval.** Source: user master spec (conversation turn t257u). Author: Agent 01.

## 1. Goal

Ship AsaHome — a cute pastel 2.5D isometric home/life-sim inside AsaLife — as an integrated, tested Android feature on the existing KMP/Compose app, reusing the existing coin ledger, Room persistence and Asa identity. Kotlin owns all persistent data; the renderer only draws and simulates.

## 2. MVP scope (what "done" means)

| Area | MVP requirement | Gate evidence |
|---|---|---|
| Houses | 5 house types, ≥ 3 playable: Starter Room (free), Cozy Studio 1500, Modern Apartment 6000, Townhouse 20000, Dream Villa 60000 (prices placeholder) | purchase + switch tests, screenshots |
| Furniture | 30–50 items, ≥ 30 with verified licenses, 4-rotation sprites where supported | manifest + license ledger |
| Placement | grid snap, rotate, collision/bounds validation in Kotlin, persists | unit + restart tests |
| Asa | 4-direction walk, A* obstacle avoidance, 3 interactions (bed sleep, sofa sit, desk read), correct depth sorting | unit tests for paths, recorded device video |
| Economy | existing coins only, atomic idempotent purchases, inventory updates | invariant tests I1–I7 |
| Persistence | Room v16 additive migration, save/load after restart, no position corruption | migration + restart tests |
| Quality | release build, no critical bugs/leaks, 60 FPS target mid-range, ≥ 30 FPS low-end | perf report with device numbers |

Out of MVP: multiplayer/visiting, real-money purchases, Godot iOS, cloud sync, furniture crafting, Asa needs simulation beyond the 3 interactions.

## 3. Agents and ownership

| Agent | Role | Owns (write access) |
|---|---|---|
| 00 | Main Orchestrator | root Gradle, `AsaLifeDatabase` version bump approval, integration branch, `ASAHOME_STATUS.md` |
| 01 | Architecture & Integration | `docs/asahome/*` contracts, `asahome/bridge` types, `:asahome-godot` PoC |
| 02 | Asset Pipeline & Art | `asahome/assets/**`, `scripts/asahome-assets*`, `docs/asahome/ASAHOME_ASSET_LICENSES.md` |
| 03 | Home domain & persistence | `asahome/domain`, `asahome/data`, entities/DAOs/migration 15→16 |
| 04 | Android/Compose UI | `feature/asahome/**`, nav route `AsaHome`, strings |
| 05 | Engine/Renderer | `asahome/render/**` (Canvas) or `asahome/engine/**` (Godot) |
| 06 | Asa simulation | pathfinding, behaviour/animation state machine |
| 07 | Economy | `asahome/economy/**`, prices, ledger integration |
| 08 | QA | test plans, fixtures, perf harness, verify.sh extensions (via 00) |

Each agent works on `agent/0N-*` from the integration branch, reports: summary, files, commit, tests run, results, known issues, remaining work, integration steps. The Orchestrator reviews diffs, merges into the integration branch, runs `scripts/verify.sh` after each meaningful merge. Nothing is merged to `main` or deployed without explicit user approval.

## 4. Execution waves

See `ASAHOME_STATUS.md` for task-level tracking.

- **Wave 0 (now):** audit, baseline, Godot PoC, renderer decision, contracts (this branch).
- **Wave 1:** assets + licenses, Room v16, grid rules, economy, typed bridge, QA plan — parallel, contract-driven.
- **Wave 2:** renderer, edit mode, pathfinding, Asa interactions, layout requests.
- **Wave 3:** navigation entry, shops, inventory, house switching, projects, restart tests.
- **Wave 4:** performance on POCO F5, leak checks, release build, docs, final report.

## 5. Contract freeze points

1. `ASAHOME_API_CONTRACT.md` v1 and `ASAHOME_DATA_SCHEMA.md` frozen at end of Wave 0 (after approval).
2. Asset `manifest.json` schema frozen after W1-02 first drop.
3. Any change → ADR + Orchestrator approval + notify affected agents; dependent tasks pause.

## 6. Decisions needing the user

Listed in `ASAHOME_DECISIONS.md` (open questions section): renderer choice / APK growth, house prices vs income, entry point placement, asset licensing (CC-BY attribution acceptable?), AI-generated art acceptability.

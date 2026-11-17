# AsaHome gap analysis (vc21)

Date: 2026-11-17 (Asia/Bangkok). Branch: `feature/asahome` (draft PR #40). No APK this round.

This is an audit of the **approved MVP** in `ASAHOME_MASTER_PLAN.md` against the current code and `docs/asahome/*` (status, architecture, decisions, data schema, API / scene contracts, sprite spec, QA plan — the copy on `agent/08-qa` is the same Wave 0 plan already in this branch). It is written because the room still feels basic, and the user asked to finish everything before the next APK.

Honest summary: a large part of the MVP **already exists in Kotlin + Godot + the Compose hub**, with good box tests. What the user sees in the 2.5D room is still a 6×6 starter with seven free items, three interactions, and schedule outfits. The 50-item shop, five houses, 20 renovation projects and 12 wall/floor styles live mainly in the Compose AsaHome hub, are untested on the POCO F5, and are hard to reach at current prices. “Finish everything before the next APK” is not one build: the list below is split into a **room-feel slice** (recommended before the next device APK), the rest of the MVP, quality/device gates, and items that are **explicitly out of MVP**.

Legend: **DONE** (box-tested), **UNTESTED** (coded, not proven on the POCO F5), **PARTIAL**, **NOT DONE**. Effort is one engineer, calendar days, assuming art goes through Asa Asset → Reviewer → user when needed.

## 1. Why the room feels basic

| Cause | What is actually true |
|---|---|
| Only the starter room is lived in | The engine can render any catalog room (up to 16×16). The user starts in `starter_main` 6×6 with the ADR-016 starter set (bed, lamp, bookshelf, rug, sofa, coffee table, plant). |
| The 50-item set is not “in the room” | All 50 painted items are in the catalog, shop, and manifest. Buying happens on the Compose **Shop** tab (the in-room “Cửa hàng” button *leaves* the room and opens that hub). Without coins, the room stays at seven items. |
| Other houses feel unreachable or empty | Five houses exist (0 / 1 500 / 6 000 / 20 000 / 60 000). Quests give ≤ 100 coins/day (open question Q3), so Studio is ~15 days and Villa ~600 days. Bought houses are **unfurnished**. Multi-room houses have no room picker and no door-to-door travel: `HomeRepository.setActive(..., roomId)` exists, but the hub UI only has `selectHouse`. |
| Little “life” in the room | Asa already wanders after 6–14 s idle (engine-tested) and will sit / read / sleep if those spots exist. There is no hunger/energy sim (out of MVP), no day/night lighting, no extra interactions (cook, TV, laptop). Pajama has its own sit/read/sleep clips (V21-18); office has its own sit/read clips (V21-22); office sleep still uses the default sleep clip. |
| Hub features are easy to miss | Entry is still a temporary “AsaHome” button in the Home header (Q4 undecided). The hub tabs are Houses, Shop, Inventory, Projects, Styles — only 2 ViewModel tests, no Compose goldens, never device-tested. |

`ASAHOME_STATUS.md` is stale in a few rows: **D-02** (Asa sprites) and **D-07** (starter furniture) are done; **D-05** is done as of vc21 (office art + live mid-session outfit).

## 2. Recommended order before the next APK (room-feel slice)

Do these first. They change what the user sees in the room, or unblock seeing what is already built. Then ship one APK and ask for a POCO F5 pass of the whole loop (shop, place, interact, houses, projects, styles, outfits, debug button).

| # | Item | State now | Effort | Notes |
|---|---|---|---|---|
| 1 | **Price / grant rebalance (Q3)** | NOT DONE — waiting on the user | 0.5 d once numbers are decided; 0 d if we only expose a debug coin grant | Without this, the 50-item shop and four paid houses stay theoretical. Propose e.g. 500 / 2 000 / 6 000 / 15 000 or a one-time AsaHome coin grant for testing, then keep the real economy decision with the user. |
| 2 | **In-hub (and/or in-room) room switcher** | PARTIAL — `setActive(houseId, roomId)` is implemented, no UI, no door travel | 1–2 d | Let the user pick any unlocked room of the active house, then `scene.load`. Door-to-door walking can wait. |
| 3 | **Furnish paid houses** | NOT DONE (only the Starter Room is auto-furnished) | 1 d | A small default set per house so Studio / Apartment / Townhouse / Villa are not empty boxes. |
| 4 | **Live wall/floor style while the room is open** | PARTIAL — apply works, shown on next `scene.load` only (D-06) | 0.5–1 d | Bump revision or send a `scene.patch` / reload when `applyStyle` succeeds. |
| 5 | **Make the shop/inventory loop obvious** | PARTIAL / UNTESTED | 1–2 d | Keep purchases in Kotlin. Options: return automatically to the room after a buy; or an in-room inventory tray that already exists via “Kho đồ”. Short Vietnamese copy on the hub (“mua ở đây, đặt trong phòng”). No new economy. |
| 6 | **Office/pajama sit, read, sleep art** | PARTIAL — pajama sit/read/sleep integrated (V21-18); office sit/read integrated (V21-22); office sleep still default; desk-work engine ready (V21-21), waiting on approved work art | office work art, after user approval | Engine shifts the chair and Asa, hides the desk laptop, and applies per-facing depth. Placeholder-tested; no unapproved art shipped. |
| 7 | **L-sofa / seat overflow art fixes** (V19-08) | OPEN | 1–2 d art | `sofa_long_lavender` and `sofa_corner_peach` at r2/r3; hair/skirt overflow on 1-tile seats. |
| 8 | **vc21+ APK device pass** (shop, place, rotate, sit/read/sleep, outfits, debug “Đổi đồ”, cutout, FPS) | UNTESTED | 0.5 d box + user time | This is the Wave 4 gate, not more features. **No APK in this commit.** |

After that APK: only then is it honest to say the *existing* MVP loop has been seen on the POCO F5.

## 3. Full inventory (by area)

### 3.1 Already built (box-tested). Device still pending unless noted.

| Area | What exists | Device |
|---|---|---|
| Renderer | Godot 4.7.2 in `:asahome`, landscape + safe-area/cutout, no splash, entry cover, lazy atlases | vc18 rotation/cutout/splash OK; entry ~2 s on POCO F5. Debug button missing in vc20 (fixed in vc21, not on a device APK yet). |
| Asa movement | 4-dir idle/walk (approved art), 1.2 tiles/s, A*, wander, reduced-motion teleport | Interactions and wander not confirmed on device. |
| Asa poses | Default sit / read / sleep (approved), seat heights, sleepFacing, bunk front overlay | Not confirmed on device. |
| Outfits (vc20–21) | Pajama + office idle/walk; Kotlin schedule mapping; live SET_OUTFIT when the block changes; debug cycle DEFAULT → PAJAMA → OFFICE | Office + debug button + live switch not on a device APK yet. Pajama seen in vc20 if the clock was in a night/wake block. |
| Grid / editor | Snap, rotate, collision, inventory tray, “Sắp xếp”, place/move/remove persisted in Room | Not confirmed on device. |
| Persistence | Schema v16, migration, save/load, layout revision, Asa last tile | Restart-on-device not confirmed. |
| Economy (Kotlin) | Existing coin ledger, idempotent purchases (houses, furniture, projects), inventory, integrity checker | Not confirmed on device. |
| Catalog | 5 houses, 16 rooms, 50 furniture, 12 styles, 20 projects, painted atlases, license ledger (119 rows) | — |
| Hub | Compose tabs: Houses, Shop, Inventory, Projects, Styles; “Mở phòng”; temporary Home-header entry | ViewModel 2 tests only; no golden; no device UI test. |
| HUD | ‹ Về, Cửa hàng, Kho đồ, Số dư, debug FPS + Đổi đồ | Nav buttons seen on device; debug HUD was hidden in vc20. |

### 3.2 Partial

| ID | Item | What’s missing | Effort |
|---|---|---|---|
| G-01 | Houses “≥ 3 playable” | Catalog + buy/select, default furniture for paid houses, in-room room switcher, and rebalanced prices are in (V21-08/09, box only). Still untested on a POCO 5-house save. | — |
| G-02 | Furniture 30–50 | 50 items licensed and shoppable. In-room shop (buy → place ghost) is in (V21-10, box only). Starter still ships with 7; the rest are bought or granted with a paid house. | — |
| G-03 | Wall/floor styles | 12 styles, some locked by projects. In-room “Trang trí” + `APPLY_STYLE` → live `scene.load` (V21-09). Device pending next APK. | — |
| G-04 | Renovation projects | 20 defs (expand, wallpaper, floor, furniture unlock, extra room, balcony). Hub can start/complete. Requirements (`ActiveDays`, quest counts, durations) may stall users. Expansion geometry is tested. Effect not seen on device. | 1 d UX/copy + device |
| G-05 | Multi-room houses | In-room room chips switch `activeRoomId` (V21-09). Walking through doors is still later. | 2–4 d door travel (later) |
| G-06 | Outfit poses | Pajama idle/walk/sit/read/sleep done (V21-18). Office idle/walk/sit/read done (V21-22); office sleep still default. Desk-work engine path is in (V21-21) and falls back to the office sit clip until approved `work_*` art lands. No glasses variant. | office work art (pending approval) |
| G-07 | Entry / discoverability (Q4) | Temporary Home header button. Corner / Today / 5th tab not decided. | 0.5–1 d after the user picks |
| G-08 | Seat art (V19-08) | L-sofa r2/r3 sitBias + seat nudge, bunk hair tuck, bed footboard overlays done (V21-12, box). Narrow seats rechecked for `chair_cushion_pink`, `bench_cushion_butter`, and `stool_bar_mint` (V21-17); backless stool now uses `sitBias [1,1,1,1]`. Other chairs not exhaustively rechecked. | residual QA |
| G-09 | Style/outfit mid-session | Outfit live-switch and live styles both done in vc21 (box only). Device pending next APK. | — |

### 3.3 Implemented but untested on device (Wave 4 / QA plan)

The QA plan (`ASAHOME_QA_PLAN.md`, still a Wave 0 plan) calls for a POCO F5 script covering shop, place, interact, restart, and perf. Almost none of that script has been run on a device.

| ID | Item | Effort once an APK exists |
|---|---|---|
| G-10 | Full loop on POCO F5: lifecycle, FPS, buy, place, rotate, persist across kill, sit/read/sleep, outfits, projects, styles, house switch | User session + 0.5 d triage |
| G-11 | 60 FPS mid-range / ≥ 30 FPS low-end report | 1 d on device; no low-end device on the box |
| G-12 | Leak check, main + `:asahome` | 1–2 d |
| G-13 | Entry-time logcat (`ASAHOME_ENTRY` / `AsaHomeEntry`) on device | 0.25 d |
| G-14 | Compose golden / UI tests for the hub (D-09) | 2–3 d |
| G-15 | `scripts/verify.sh` timezone matrix (Saigon / Los_Angeles) not re-run for recent AsaHome work; official CI billing-blocked | 1–2 h locally; do not rerun Actions |

### 3.4 Not done (MVP or open decisions)

| ID | Item | Effort | Blocker |
|---|---|---|---|
| G-16 | House price vs income (Q3) | 0.5 d | User decision |
| G-17 | Entry placement (Q4) | 0.5–1 d | User decision |
| G-18 | Asset policy Q5 (CC-BY vs own; AI furniture) | docs only | Mostly moot: shipped furniture is project-owned painted art |
| G-19 | Godot ON by default (D-10) | 0.5 d + APK size accept | User decision (+73 MB) |
| G-20 | Pre-warm `:asahome` (V19-06) | 1–2 d | User decision; RAM 80–150 MB estimate, unmeasured |
| G-21 | Desk-work pose with glasses | 3–5 d art + integrate | Art approval; locked product rule (glasses only at work/study) |
| G-22 | More than the 3 MVP interactions (eat, cook, watch TV, use laptop) | 2–4 d per interaction + art | Scope: master plan only requires sleep / sit / read |
| G-23 | Day/night or schedule lighting in the room | 1–2 d | Not in the MVP table |
| G-24 | In-room furniture shop (browse/buy without leaving Godot) | 2–3 d | Not required; purchases must stay in Kotlin |

### 3.5 Explicitly out of MVP (do not put on the “before next APK” list unless the user expands scope)

- Asa needs simulation beyond the three interactions (hunger, energy, mood meters).
- Multiplayer / visiting other homes.
- Real-money purchases.
- Godot on iOS.
- Cloud sync.
- Furniture crafting.
- Persistent layout-operation log (ADR-012: in-memory replay only).

## 4. Suggested roadmap

1. **Now (vc21, this change):** office idle/walk in the engine, office on WORK/MEAL, debug button gated by `BuildConfig.DEBUG`, live outfit when the schedule block changes, box tests, this gap list. **No APK.**
2. **Next coding slice (before the next APK), ~4–7 engineer-days plus user decisions:** G-16/Q3 numbers, room switcher, furnish paid houses, live styles, hub/shop copy or return-to-room, then one arm64 debug APK.
3. **Device gate:** G-10–G-13 on the POCO F5. Fix only what the device run finds.
4. **Art follow-ups (parallel, approval-gated):** G-06 outfit poses, G-08 L-sofas, G-21 desk-work + glasses.
5. **Polish / close MVP:** goldens, entry point (Q4), Godot-default / pre-warm only if the user wants them, then a release-oriented build.

If the goal is “the room no longer feels empty,” steps 2 and 3 matter more than more Asa clips. If the goal is “Asa’s day looks complete,” step 4 is the bottleneck (art + approval).

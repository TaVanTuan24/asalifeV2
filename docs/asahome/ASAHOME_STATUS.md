# AsaHome status

Maintained by the Main Orchestrator (Agent 00). States: NOT_STARTED, IN_PROGRESS, BLOCKED, IN_REVIEW, DONE.
Integration branch: `feature/asahome` (from `main` @ `7d56827`). Draft PR only; nothing goes to `main` without explicit user approval.

Last update: 2026-11-17 21:08 (UTC+7), vc22 audit + P0-01..05 (comfort HUD, tips, SFX, greet, toasts). No APK this round. Renderer: **Godot 4.7.2** (ADR-003, user decision t257; +73 MB accepted). Contract v1 + ADR-015 optional fields; schema v16 FROZEN.

## Integration (Wave 3)

Merged in order with normal merges: 01 `cfdfa67`, 07 `cbd81ef`, 06 `77d2d39`, 02 `b8822ea` (conflict: `ASAHOME_DECISIONS.md`, kept ADR-009..013 and ADR-014), 03 `f54cd31`, 05 `b299c03`, 04 `c342698` (conflict: `tests/test_runner.gd` SUITES, union of Asa + editor suites), 08 `39de9e5`. `main.gd` auto-merged (Asa controller + editor both installed; input is arbitrated by `edit_mode_changed`). Branch PCKs dropped; one PCK re-exported from the integrated engine (sha256 `b017996d…`).

| ID | Task | State | Evidence |
|---|---|---|---|
| W3-01 | Merge 01/07/06/02/03/05/04/08 | DONE | merge commits on `feature/asahome` |
| W3-02 | HomeGridParityTest → shared androidHostTest; manifest parity reads real `asahome/assets/manifest.json` (pinned copy removed) | DONE | 2 + 6 tests PASS |
| W3-03 | ADR-015 optional contract fields | DONE | `ASAHOME_DECISIONS.md` |
| W3-04 | Real bridge host `AsaHomeHostSession` (shared/commonMain `asahome.bridge`); PoC handler removed; host service serializes engine messages; `app.lifecycle` from the engine activity | DONE (host tests) / device NOT TESTED | `AsaHomeHostSessionTest` 8/8 |
| W3-05 | DI `AsaHomeFeature` in AppContainer (repos, loader, use cases, `ExpansionRoomGeometry` for loadScene/applyLayoutRequest/integrity); seeding on app open | DONE | `AsaHomeFeature.kt`, `AsaLifeApplication.startUnlockedWork` |
| W3-06 | Compose hub: houses (buy/select), shop (buy, insufficient), inventory (place in room), projects (start/complete), styles (apply) | DONE (VM tests) / UI not device-tested, no golden | `AsaHomeViewModelTest` 2/2 |
| W3-07 | Entry: temporary "AsaHome" button in the Home header (Home has no live 3-dot menu; `HomeOverflowMenu` is unused) ; Settings PoC button removed | DONE — placement pending user decision (Q4) | `HomeScreen.kt`, `AsaHomeHost.kt` |
| W3-08 | PCK re-export with Agent 02 assets (atlases Lossless, `compress/mode=0`) | DONE | headless 373/373, bridge PASS |
| W3-09 | Godot-on build + tests + lint + release | DONE | see Verification |
| W3-10 | Default (flag off) build | DONE | build+lint PASS; androidApp 435/436 first run (AlarmFlowUiTest `save_alarm` timing flake), rerun of AlarmFlowUiTest 2/2 PASS; shared 581/0 (up-to-date); assembleRelease + checkApkContentsRelease PASS (arm64 release unsigned 65.5 MB) |
| W3-11 | Godot ON by default | NOT DONE — proposal only (affects every build: +73 MB, Godot AAR) | report |

## Verification (box, local; GitHub Actions billing-blocked)

- Engine: `godot --headless --path asahome/engine --script res://tests/test_runner.gd` → `ENGINE_TEST passed=373 failures=0`; `test_bridge.gd` → `BRIDGE_TEST failures=0`.
- `./gradlew -Pasahome.godot=true build :androidApp:assembleDebug :androidApp:assembleRelease :androidApp:checkApkContents :androidApp:checkApkContentsRelease --continue` → BUILD SUCCESSFUL (33m 35s). JUnit: shared 581/0 fail, androidApp 436/0, asahome-godot 3/0, server 18/0. Box TZ only; the Saigon/Los_Angeles reruns of `scripts/verify.sh` were not run.
- Release: `assembleRelease` succeeded (unsigned arm64 140.5 MB).
- `scripts/required-tests.txt`: +18 AsaHome tests; shared floor 478 → 581.

## Device feedback round 1 (vc15 on POCO F5, t258: empty room at ~40% width)

| ID | Item | State | Evidence |
|---|---|---|---|
| F1-01 | Camera: fit room with 8% margin, centred, slightly low in portrait; re-fit on viewport resize until the player pans/zooms; pinch/pan clamped (+margin) | DONE (engine tests) / device NOT TESTED | `test_camera_fit.gd`; box capture `room_default.png` at 1080x2400 shows the room at 84% width. Root cause on device not confirmed (box rendering already filled the width); debug builds log `ASAHOME camera fit view=… zoom=…` to logcat |
| F1-02 | Starter furniture (ADR-016): 7 free items, placed through `applyLayoutRequest`, idempotent, no wallet row | DONE | `StarterFurnishingTest` 4/4 |
| F1-03 | In-room HUD: "‹ Về", "Cửa hàng", "Kho đồ", "Số dư: N xu", FPS label (debug) ; resync after resume | DONE (engine tests) / device NOT TESTED | `test_room_hud.gd` |
| F1-04 | Asa walk speed 2.2 → 1.2 tiles/s (user decision) | DONE | `asa_character.gd`, sprite spec §1.2/§2.2 |
| F1-05 | Asa preview sprites behind a debug toggle | NOT DONE (skipped; art direction changing, separate pilot) | |

## vc17 (2026-11-17, user approval t262: painted art + anime Asa)

| ID | Item | State | Evidence |
|---|---|---|---|
| V17-01 | Merge `agent/02c-painted` @843d9d4 (50 painted furniture, 12 styles, 5 house thumbs, manifest/licenses) | DONE, no conflicts (branched from 07059ad) | `cd235b6`; `validate_manifest.py` PASS; parity/catalog tests PASS |
| V17-02 | Approved Asa sprites: idle 6f (v3) + walk v2 8f, E/S/W/N, own strip per facing (no mirroring), 10 fps = 0.12 tile/frame at 1.2 tiles/s | DONE | `asahome/assets/asa/`, `test_asa_art.gd` |
| V17-03 | sit / sleep / read have no art yet: Asa shows the idle strip of her facing at the interaction spot | KNOWN GAP (art pack 2 pending) | `AsaSpriteSet.clip` fallback |
| V17-04 | pajama / office outfits: no art, fall back to default | pajama DONE vc20; office idle/walk DONE vc21; sit/read/sleep still default clips | |
| V17-05 | Asa licenses recorded as project-owned (`licenses.json` source `asalife-own-asa-art`, now generated by `build_licenses.py` from the ledger, vc18) | DONE | |
| V17-06 | Device test of vc17 on POCO F5 | BLOCKED on user | |

## vc18 (2026-11-17, user request t263: landscape, no Godot splash, keep finishing)

| ID | Item | State | Evidence |
|---|---|---|---|
| V18-01 | AsaHome engine activity locked to `sensorLandscape` (manifest + `window/handheld/orientation=4`); the app/Compose hub keeps its own orientation (the lock is per-activity, so leaving AsaHome returns to the app's normal orientation) | DONE (device check pending) | `22e5ba5` |
| V18-02 | Landscape layout: nav column left (‹ Về, Cửa hàng, Kho đồ, Số dư, FPS in debug), edit controls in a right column; camera fits the room to the free area between the columns with the 8 % margin, re-fit on `size_changed`; display safe-area / cutout insets added to the columns | DONE | `ScreenLayout`, `test_screen_layout.gd` (14 checks), `vc18_room_landscape_2400x1080.png`, `vc18_edit_landscape_2400x1080.png` |
| V18-03 | No Godot splash: `boot_splash/show_image=false`, boot + clear colour = room colour `#FFF0F5`, `minimum_display_time=0`; Android theme `windowBackground` = room colour, API 31 splash with blank icon + same colour, short fade window animation; `EntryCover` (room colour, "Đang mở nhà của Asa…" after 0.6 s, error hint after 10 s) fades out over 0.3 s on the first `scene.load` | DONE (box); device check pending | `vc18_entry_boot_strip.png`, `vc18_entry_boot_2400x1080.mp4` (real desktop boot, x11grab): black X root → first Godot frame already room colour, no logo, no gray |
| V18-04 | Entry time: desktop xvfb/llvmpipe, project from source, process start → `engine.ready` 0.53–0.58 s (3 runs). Android cold entry on POCO F5 NOT measured (no emulator/device on box) | PARTIAL | |
| V18-05 | Pre-warming the `:asahome` process | NOT DONE (proposal: start `AsaHomeHostService` + a hidden engine when the hub opens; costs RAM, needs a device measurement first) | |
| V18-06 | Door fixture `door_pastel_wood` repainted in style B (GenerateImage, r0 and r1 prompted separately, no flip, defringed), packed to `asahome_fixtures_painted_a.webp` (156×188); anchors keep the Kenney-era world geometry | DONE | `pack_painted_door.py`, `contact_sheet_door.png` |
| V18-07 | Kenney atlas `asahome_furniture_a.webp` (1.35 MB) removed after verifying no sprite references `furniture_a` (the script asserts it) | DONE | `validate_manifest.py` PASS, `AsaHomeManifestParityTest` PASS |
| V18-08 | `build_licenses.py` rewritten: ledger (`licenses.json`) is the source of truth, cross-checked against manifest sprites + Asa sheets, `used` recomputed (Kenney / procedural / Blender now historical), LICENSES.md fully generated incl. the Asa section; deterministic | DONE | 76 rows = 68 sprites + 8 Asa sheets |
| V18-09 | Reduced motion: Asa never glides without stepping — with `reducedMotion` she jumps to the goal (facing the last segment) instead of walking | DONE | sprite spec §2.4, `test_asa_character.gd` |
| V18-10 | Device test of vc18 on POCO F5 (rotation in/out, cutout, splash, FPS) | BLOCKED on user | |

## vc19 (2026-11-17, user t264: rotation/cutout/splash OK on device, entry ~2 s; sit pose approved; keep finishing)

| ID | Item | State | Evidence |
|---|---|---|---|
| V19-01 | Asa sit clips (default outfit) E/S (p2) + W/N (v2), 4 frames @ 4 fps, footAnchor [72,128], merged into `asa_sheets.json`; ledger + LICENSES.md 80 rows | DONE | `41e14d0`, `test_asa_art.gd` |
| V19-02 | Depth while sitting: `depth_bias()` from the clip's `sortBias` (E/S +1, W/N −1), defaults when a sheet has none; 0 when not posing | DONE | `test_asa_sit.gd`, `vc19_sit_*.png` |
| V19-03 | `seatHeightPx` for the 10 SEATING items measured from the painted art (seat-top above the seat-cell centre); sprite offset −(seatHeightPx − 30); `seatNudgePx` per rotation for the two narrow seats that are off-centre (bench_cushion_butter, chair_cushion_pink); stool_bar_mint is centred (78 px, legs dangle) | DONE | manifest, `validate_manifest.py`, `AsaHomeManifestParityTest`, sprite spec §1.4, scene API |
| V19-04 | Placeholder lift removed for SIT when a real clip exists; read and sleep now have real clips too (no idle fallback; the 30 px SLEEP lift is placeholder-only) | DONE | `test_asa_art.gd` (20 strips) |
| V19-05 | Entry: atlases decoded lazily on first use (was: all 8 atlases, 23.4 MB RGBA, decoded in `_ready` before `engine.ready`); starter room touches 6 of 8 (18.3 MB). `ASAHOME_ENTRY` marks in the engine, `AsaHomeEntry` logcat tag on the Kotlin side (tap → process start → activity create → Godot created → host connected → engine.ready / host.hello / scene.load / scene_loaded, host build time); host service now bound before Godot's `onCreate` | DONE (box); device timing needs a logcat from the POCO F5 | `0429c9b`, `test_asset_lazy.gd` |
| V19-06 | Pre-warming `:asahome` | NOT ENABLED (needs user decision). Estimate, not measured: keeping the process alive with Godot initialised costs roughly 80–150 MB PSS (71 MB `libgodot_android.so` file-mapped, GL context, engine heap), plus ~24 MB of textures once a room is loaded (18.3 MB starter atlases + 6 MB Asa sheets); Android may kill it under memory pressure, so the win is not guaranteed | |
| V19-07 | Door r1 repainted so its panels match r0 (upper panel + porthole, middle rail, lower panel) | DONE | `0429c9b` |
| V19-09 | Read `read_{E,S,W,N}` 8 f @ 4 fps (standing on the spot facing the shelf, feet box, bias 0) and sleep `sleep_{E,S,W}` v2 + `sleep_N` v1, 4 f @ 2 fps, footAnchor = bed centre, sortBias +1, from `asa_sheets_p2_v5.json` (user approved P2 2026-11-17); ledger 89 rows | DONE | `03b3cf3`, `test_asa_sleep_read.gd`, `vc19_sleep_*.png`, `vc19_read_*.png`, `vc19_sleep_read.gif` |
| V19-10 | Painted beds keep the pillow at the back in all rotations (r2 ≈ r0, r3 ≈ r1), so the approach-side rule put her head on the foot end at r2/r3: manifest `sleepFacing` `[S,W,S,W]` on the 4 beds picks the clip (N/E sleep clips only used by beds without it) | DONE | parity test `sleepItems_carrySleepFacing…` |
| V19-11 | Bunk bed: `bed_bunk_sky__front` overlay = the bunk's own wood pixels for the front posts, upper-bunk front bars, lower front rail, ladder and foot end (hand-measured bands per rotation), drawn after Asa (`FrontOverlay`, bias +2). Her hair can still show a few px above the upper bunk's front bar (overlaying the whole upper bunk hid her face, so not done) | DONE | `pack_bunk_front_overlay.py`, new atlas `asahome_furniture_overlays_a.webp` (702×216) |
| V19-12 | vc19 arm64 debug from `3779e23` (versionCode 19 temporary, reverted): zip sha256 `2d963079bbb622859eefb3d92d9d877148c27c6db795cdec3e4969aeec254ae3`, APK sha256 `76362c617dcb081e61a8643d93a82ace936d62bce5de7e2cf28e81c7cf65cd82`, Drive id `1GaszPCAOnqfGIRz-4tRK63BioNQXyMK3` (owner + jl2442468 only, no link). The earlier `1b70015` vc19 upload lacks read/sleep — do not install | DONE | |
| V19-08 | Known: 2×2 L-sofas (sofa_long_lavender, sofa_corner_peach) at r2/r3 — painted sprite does not line up with the footprint, Asa looks off/behind; hair/skirt overflow sideways on 1-tile seats | OPEN (art/anchor fix in the painted pipeline) | `capture_vc19_seats.gd` |

## vc20 (2026-11-17, user pt266u: pajama outfit approved 13:57 +07)

| ID | Item | State | Evidence |
|---|---|---|---|
| V20-01 | Pajama `idle_{E (v2),S,W,N}` 6 f @ 6 fps and `walk_{E,S,W,N}` 8 f @ 10 fps from `asa_sheets_p3_pajama_v3.json` merged into `asa_sheets.json` (`outfits.pajama`); ledger + LICENSES.md 97 rows (69 sprites + 28 Asa sheets); MD5SUMS regenerated | DONE | `12ce3e2`, `test_asa_outfit.gd` |
| V20-02 | Pajama sit/read/sleep: no art, `AsaSpriteSet.clip` already resolves `outfit state → default state → outfit idle`, so she uses the default sit/read/sleep clips (verified, no code change; tested for all 4 facings × 3 states) | DONE | `test_asa_outfit.gd`, `vc20_pajama_{sit,sleep,read}_*_default_clip.png` |
| V20-03 | Outfit chosen by Kotlin: `AsaHomeHostSession(outfit=…)` → `scene.load.asa.outfit` on every load; `AsaHomeEngineEntry` reads `FloatingAsaScheduleMonitor.current(userId)` (same schedule rule as the floating bubble: night / rest-night / wake → PAJAMA; work / meal → OFFICE → sent as DEFAULT until office art; else DEFAULT) | DONE (box); not live mid-session — next scene.load | `c6dd687`, `AsaHomeHostSessionTest` (10) |
| V20-04 | Debug-only HUD button "Đổi đồ (debug)" flips DEFAULT ↔ PAJAMA locally (not persisted, not sent to Kotlin) | DONE | `test_asa_outfit.gd`, `vc20_pajama_idle_S.png` |
| V20-05 | Engine tests 542 passed; 7 AsaHome Kotlin classes 34 tests 0 failures; lintDebug + checkApkContents OK (packageDebug OOM'd once when run in parallel with lint; re-run sequentially) | DONE | `/workspace/asahome-int-vc20-*.log` |
| V20-06 | vc20 arm64 debug from `fca7c38` (versionCode 20 temporary, reverted): zip sha256 `a06563b94e8d7ee4dabd4e98faeddaaa567614fbb302f3a0f50a04b4247be393`, APK sha256 `58dd18b13c8e57b5b12171236c307eeaed961ecf47b17baa9b9874af571164a7`, Drive id `1YqtkE4CWPco_3Be8v41i2M_Txisteya0` (owner + jl2442468 only, no link) | DONE | |

## vc21 (2026-11-17, user pt267u: office outfit approved; vc20 debug button missing on device). No APK this round.

| ID | Item | State | Evidence |
|---|---|---|---|
| V21-01 | Office `idle_{E,S,W,N}` 6 f @ 6 fps and `walk_{E,S,W,N}` 8 f @ 10 fps from `asa_sheets_p3_office_v2.json` merged into `asa_sheets.json` (pajama left unchanged, including idle E `_v2`); ledger + LICENSES.md 105 rows (69 sprites + 36 Asa sheets) | DONE | `test_asa_outfit.gd`, `vc21_office_idle_{E,S,W,N}.png`, `vc21_office_walk.gif` |
| V21-02 | Office sit/read/sleep: no art, same fallback as pajama (default pose clips, never the office idle) | DONE (fallback verified) | `test_asa_outfit.gd`, `vc21_office_sit_sofa_pink_default_clip.png` |
| V21-03 | Kotlin `AsaHomeOutfit.fromSchedule`: WORK / MEAL now send `OFFICE` (`OFFICE_ART` flag removed) | DONE | `AsaHomeHostSessionTest` |
| V21-04 | Debug HUD missing on POCO F5 (vc20): root cause = `OS.is_debug_build()` is false because the embedded pack is a release Godot export even inside an app debug APK. Fix: `host.hello.appDebug` from Kotlin `BuildConfig.DEBUG`; button + FPS use that flag OR editor `OS.is_debug_build()`. Cycle is now DEFAULT → PAJAMA → OFFICE → DEFAULT. Left column under FPS, safe-area inset. | DONE (box); device pending next APK | `test_asa_outfit.gd`, `vc21_debug_button_landscape.png` |
| V21-05 | Live mid-session outfit: `FloatingAsaScheduleMonitor.run` on the host service pushes `asa.command SET_OUTFIT` when the schedule block changes; first tick only records the `scene.load` outfit so a debug preview is not overwritten immediately | DONE (box); not device-tested | `AsaHomeEngineEntry` |
| V21-06 | Engine tests 586 passed / 0 failures; 14 AsaHome Kotlin classes 89 tests / 0 failures (incl. new `hello_carriesAppDebug`). No versionCode bump, no APK, no Drive upload this round | DONE | `/workspace/asahome-int-vc21-engine.log`, `/workspace/asahome-int-vc21-ktests.log` |
| V21-07 | Gap analysis of the MVP vs current code | DONE | `docs/asahome/GAP_vc21.md` |
| V21-08 | Price rebalance into one table (`AsaHomePrices`, catalog v2). Assumption: 100 coins/day. Houses 0/400/800/1 500/2 100 (free → 3 weeks). Furniture 30–1 000; projects/gates scaled to the same bands. Debug-only “+500 xu” HUD button, gated on `host.hello.appDebug`, writes `GRANT`/`ASAHOME_DEBUG` (not via read-only WalletRepository). | DONE (box) | `docs/asahome/ASAHOME_PRICES.md`, `AsaHomePricesTest`, `AsaHomeHostSessionTest`, `test_room_hud.gd` |
| V21-09 | Room switcher (hub chips + in-room bar), default furniture for every paid house, live wall/floor apply (`setRoomAppearance` bumps revision; in-room “Trang trí” panel + `APPLY_STYLE` → `scene.load`) | DONE (box) | `DefaultHouseFurnishingTest`, `AsaHomeHostSessionTest`, `test_room_hud.gd` |
| V21-10 | In-room shop: “Cửa hàng” opens a panel in the Godot room (no hub leave). Buy → `event.ui BUY_FURNITURE` → `BuyFurnitureUseCase` → `shop.result` + `scene.load` + `edit.mode` with a valid/invalid ghost. Edit mode still moves, rotates, and stores to inventory. | DONE (box) | `test_room_shop.gd` 22, `AsaHomeHostSessionTest`, previews `vc21_shop_open.png`, `vc21_shop_buy_to_place_ghost.png`, `vc21_edit_ghost_invalid.png` |
| V21-11 | Room feels alive: Asa follows the app schedule (sleep at night, read/sit in evening/rest, desk chair in work, wander/idle otherwise); tap furniture to walk over and use it (20 s user override); tap Asa for a short Vietnamese bubble; day/dusk/night tint from the device clock with lamp glow at night; reduced-motion teleports and skips the glow pulse. | DONE (box) | `test_asa_routine.gd` 21, `test_room_ambient.gd` 11, previews `vc21_asa_night_sleep.png`, `vc21_asa_evening_read.png`, `vc21_tap_*.png`, `vc21_lighting_day_night.gif` |
| V21-12 | Art nits: L-sofa r2/r3 `sitBias +1` + `seatNudgePx` (cap 80); bunk `sleepNudgePx (0,8)` tucks hair under the rail; single/double beds get a near-footboard `frontOverlay` at r2/r3 (`furniture_overlays_b`, empty at r0/r1). Pajama sit art is **not** integrated (pending user approval). | DONE (box) | `test_asa_art_nits.gd` 10, `vc21_sit_sofa_*_r2/r3.png`, `vc21_sleep_bed_*_r2/r3.png` |
| V21-13 | Headless `room_hud` “3 ObjectDB instances / fake_transport.gd” leak: `FakeTransport` was a bare `Object` that tests had to `free()`, plus a signal cycle with `BridgeClient`. Fixed with `RefCounted` + `BridgeClient.detach()` on `AsaHomeMain._exit_tree`. Not a production HUD leak. Device leak check still open (D-04). | DONE (box) | `--verbose` room_hud / full suite: no ObjectDB warning |
| V21-14 | Wave 4 box QA: engine suite **663 / 0**; `test_bridge.gd` failures=0; 16 AsaHome Kotlin classes **102 / 0** (`:shared:testAndroidHostTest`). Previews in `/workspace/asahome-int-preview/vc21_*`. Manifest validation PASS (10 atlases). No PCK re-export, no APK, no Drive, no merge. | DONE | `/tmp/vc21_engine_suite6.log`, `/tmp/vc21_ktests.log` |
| V21-15 | Evening read was hidden behind `bookshelf_wide` at rot 2: the adjacent feet box is geometrically behind the shelf, so bias was ignored. READ now shares the shelf depth rect with bias +1. Visible at every rotation on `bookshelf_wide` and `bookshelf_open`. | DONE (box) | `test_asa_art_nits.gd`, `test_asa_sleep_read.gd`, `vc21_read_bookshelf_*_r{0-3}.png` |
| V21-16 | Style panel last chip clipped at 2400×1080: `apply_layout` ran before chips existed (height 0), so the VBox grew downward off screen. Re-place after rebuild, fully above “Trang trí”. HUD with a left cutout inset (nav / style / coins all shift right). | DONE (box) | `test_room_hud.gd`, `vc21_styles_panel_4chips.png`, `vc21_hud_cutout_inset.png` |
| V21-17 | Narrow-seat QA: `chair_cushion_pink` and `bench_cushion_butter` look seated at r0–r3 (backrest covers her at W/N). Backless `stool_bar_mint` was drawn behind the seat at r2/r3; `sitBias [1,1,1,1]` puts her on the cushion. | DONE (box) | `vc21_sit_{chair_cushion_pink,bench_cushion_butter,stool_bar_mint}_r{0-3}.png` |
| V21-18 | P4 pajama sit/read/sleep art (approved 2026-11-17 16:38 +07) integrated from `asa_sheets_p4_v3.json`. Pajama uses its own pose clips; office still falls back to default. Art nits (L-sofa, bunk, footboards) checked in pajama. Ledger 119 rows (71 sprites + 48 Asa sheets). | DONE (box) | `test_asa_outfit.gd`, `vc21_pajama_{sit,read,sleep}_*.png` |
| V21-22 | P4 office sit/read art (approved 2026-11-17 17:48 +07, t270u) integrated from `asa_sheets_p4_v5.json`. Office uses its own sit/read clips; office sleep still falls back to default. Desk-work still falls back to the office sit clip (no work art). Ledger 127 rows (71 sprites + 56 Asa sheets). | DONE (box) | `test_asa_outfit.gd`, `vc21_office_p4_*` |
| V21-23 | Bottom-bar tab **Nhà** (`AppTab.AsaHome`) opens the AsaHome hub. Existing Home `open_asahome` button and overlay shop route are unchanged. No pre-warm of the `:asahome` process. | DONE (box) | `NavigationTest.asaHomeTab_opensTheHub_withoutDuplicating_andHomeButtonStillWorks`, `vc21_bottomnav_*` |
| V21-24 | Reading at `bookshelf_wide` r3 looked like Asa was standing on top of the cabinet (all outfits): the ADR-011 lateral spot maps to the far (smaller `x+y`) side, and V21-15's shared depth rect + bias +1 then draws her in front. READ spots that land strictly behind the footprint now flip to the near side (`preferFrontRead` / `prefer_front_read`); r0–r2 and SIT/SLEEP unchanged. | DONE (box) | `test_asa_spots.gd`, `test_asa_art_nits.gd`, `HomeGridTest.readSpots_flipToTheNearSideWhenBehindTheFootprint`, `vc21_read_fix_*` |
| V21-25 | Outdoor surround around the isometric room so it no longer floats in a flat void: a soft gradient sky with faint hills, drifting clouds, and a moon/stars at night; an iso-aligned grass plate with a soil lip, stepping stones from the door, corner trees/bushes, and a continuous low fence, per-house theme (cottage / villa / town). Tinted by the existing day/dusk/night overlay. Motion respects reduced-motion. Does not cover the HUD or the cutout inset. Window panes stay as the approved painted art (not punched through). Polish pass vs. furniture art is in `vc21_bg2_*`. Leftover pass in `vc21_bg3_*`. Follow-up: tall surround props only sit beside/behind the back walls, never overlapping the floor+wall silhouette (any house, any footprint rotation); front-side props are low (flowers, fence, stones) and stay at or below the floor edge; HUD clearance kept. | DONE (box) | `test_room_surround.gd`, `vc21_bg4_*` |
| V21-19 | PCK re-exported (5,334,716 bytes, sha256 `cd835edb…23986628`). Pack contains `furniture_overlays_b`, pajama sit/read/sleep strips, `room_shop.gd`, `asa_speech.gd`, `room_ambient.gd`, updated `asa_character.gd` / `room_hud.gd`. Tests are not packed. Engine 693/0 and BRIDGE 0 at export. | DONE | `asahome-godot/src/main/assets/asahome/asahome.pck` |
| V21-20 | `:androidApp:testDebugUnitTest` in 7 batches, skipping 12 Alarm* classes (known OOM). **73 classes, 380 / 0** (0 errors, 0 skipped methods). All batches BUILD SUCCESSFUL. Kotlin AsaHome host tests remain **102 / 0**. Door-to-door walking was evaluated and skipped (no door graph; SWITCH_ROOM already works from HUD chips). | DONE | `/tmp/vc21_android_logs/`, `/tmp/vc21_android_xml/` |
| V21-21 | Engine-only office desk-work pose (`work`): chair + Asa shift `workOffsetTiles` toward an adjacent desk (visual only), explicit E/S and W/N depth vs that chair/desk, hide laptop on the faced desk, WORK-block routine with sit fallback. No art shipped; work clips fall back to office/default sit. Testable via a test-only placeholder strip. PCK re-exported (5,343,412 bytes, sha256 `9a9bbb4c…63a57754`). Engine **756 / 0**, bridge 0. | DONE (box) | `test_asa_work.gd`, `asa_work.gd`, `asahome.pck` |

## vc22 (2026-11-17, user pt273u: full creative freedom for a more complete AsaHome). No APK this round.

| ID | Task | State | Evidence |
|---|---|---|---|
| V22-00 | Honest audit of `feature/asahome` @ `de7fe52` and a prioritized P0/P1/P2 roadmap (effort, Asa art handoff list) | DONE | `docs/asahome/ROADMAP_vc22.md` |
| V22-01 | HUD presence: Asa status line (live clip preferred over schedule slot) + comfort score 0–100 + collection `Đồ owned/catalog`. Starter lands ~80 · Rất ấm cúng, not a perfect 100 | DONE (box) | `room_comfort.gd`, `test_room_comfort.gd`, `vc22_hud_comfort_status.png` |
| V22-02 | Auto-greet once per session with a welcome line (not a walk/read line); deferred until onboarding tips are dismissed | DONE (box) | `asa_controller.gd`, `vc22_hud_comfort_status.png` |
| V22-03 | First-visit 3-step tips (`user://asahome_vc22.cfg`), readable “Đã hiểu” chip | DONE (box) | `room_hud.gd`, `vc22_tip_onboarding.png` |
| V22-04 | Procedural SFX + short haptic (click/open/buy/place/error/speech/tip); `host.hello.soundEnabled` (optional, default true). App Settings toggle “Hiệu ứng âm thanh” (`soundEnabled`) is now wired at `AsaHomeEngineEntry` (V22-09) | DONE (box) | `home_sfx.gd`, `AsaHomeHostSession`, `AsaHomeEngineEntry` |
| V22-05 | Global HUD toasts for buy / style / room switch; editor place/rotate SFX | DONE (box) | `main.gd`, `furniture_editor.gd` |
| V22-06 | PCK re-exported (5,775,116 bytes, sha256 `0df4bc03…8cbb5b8`). Pack contains `home_sfx.gd`, `room_comfort.gd`, HUD/tips/greet. Tests are not packed. Engine **929 / 0**, Kotlin AsaHome host **16 classes, 104 / 0**. Previews `/workspace/asahome-int-preview/vc22_*`. No new Asa character art. P0-06 daily gift and P0-07 daily tasks not started | DONE (box) | `asahome-godot/src/main/assets/asahome/asahome.pck` |

| V22-07 | P0-06 daily gift: 20 xu once per local day via wallet `insertIgnore` + idempotency key `asahome:daily_gift:{userId}:{yyyy-MM-dd}`. Type `GRANT` / source `ASAHOME_DAILY` so it does not inflate `ProgressionCalculator.lifetimeEarned` (sums `REWARD` only) or trip I7 purchase integrity. `onEnter` runs on `engine.ready` before `hello`, so the first HUD balance is already current. Toast “Quà hôm nay: +20 xu”, deferred until first-visit tips finish | DONE (box) | `AsaHomeDailyRewards`, `AsaHomeDailyRewardsTest`, `AsaHomeHostSessionTest` |
| V22-08 | P0-07 light daily tasks: visit / talk / place (10 / 10 / 15 xu), same ledger keys `asahome:daily_task:{userId}:{visit\|talk\|place}:{date}`. Mid-session `host.presence` only when `hasNews()`. HUD “Nhiệm vụ d/3”. Home daily total 55 xu on top of AsaLife’s 100-coin quest budget | DONE (box) | `AsaHomePrices`, `host.presence`, `ASAHOME_API_CONTRACT.md` |
| V22-09 | `soundEnabled` read from `settingsRepository.observeSound(userId).first() ?: true` at `AsaHomeEngineEntry` (rethrows `CancellationException`). Settings already had the Vietnamese toggle “Hiệu ứng âm thanh” (`wp6_sound_effects`); no new Settings row | DONE (box) | `AsaHomeEngineEntry.kt` |
| V22-10 | HUD layout: “Trang trí” moved into the left nav stack (hidden in edit mode); style panel opens to the right of `LEFT_W`, not over the comfort line or the front fence; left labels stack by measured height and wrap inside the column; FPS stays hidden until the first numeric sample (no “FPS –”) | DONE (box) | `room_hud.gd`, `test_room_hud.gd`, `vc22_styles_panel.png`, `vc22_edit_mode.png` |
| V22-11 | P1 no-new-Asa-art: derived affection meter (base 20 + visit 15 + talk 25 + place 20 + min(unlocked×5, 20), cap 100; labels Mới quen / Quen dần / Thân thiện / Rất thân); one-time achievements (`second_home`, `stylist`, `decorator`, `collector`, `streak3`) via `asahome:achievement:{userId}:{id}`; in-room project badge. P1-05 L-sofa r2 later fixed in V22-15 | DONE (box) | `AsaHomeDailyRewards.snapshot`, `vc22_hud_comfort_status.png` |
| V22-12 | Engine ready for upcoming Asa clips: `wave` / `react` one-shots on greet / tap (`play_oneshot`, non-POSE only, last-frame hold, speech-only fallback when the strip is absent). `has_clip` is outfit-only (no silent default fallback); `exact_clip` / office sleep still fall back to default sleep when the office strip is missing | DONE (box) | `asa_sprite_set.gd`, `asa_character.gd`, `asa_controller.gd`, `test_asa_oneshot.gd` |
| V22-13 | PCK re-exported (5,780,444 bytes, sha256 `3622fd9c…09a3c9`). Pack includes daily-presence HUD, oneshot clip hooks, layout fixes. Tests are not packed. Engine **954 / 0**, Kotlin AsaHome host **17 classes, 107 / 0**. Previews `/workspace/asahome-int-preview/vc22_*`. No new Asa character art, no APK | DONE (box) | `asahome-godot/src/main/assets/asahome/asahome.pck` |

| V22-14 | Night routine leftover: `SLEEP` is now a sleep slot (with `NIGHT` / `REST_NIGHT`). After a day read pose or a clock jump to night, Asa leaves the desk and goes to bed. Status text always follows the live clip — idle/walk + a sleep slot no longer claims “Asa đang ngủ” | DONE (box) | `asa_controller.gd`, `room_comfort.gd`, `test_asa_routine.gd`, `vc22_night_status.png` |
| V22-15 | P1-05 L-sofa: `sofa_long_lavender` r2 `seatNudgePx` 24,30 → 44,34 (sit offset 44, 28). Preview loop showed her sitting on the chaise cushion instead of the left edge. r0/r1/r3 and `sofa_corner_peach` unchanged | DONE (box) | `manifest.json`, `test_asa_art_nits.gd`, `vc22_sit_sofa_long_lavender_r2.png` |
| V22-16 | Gift / HUD toasts moved to the upper sky band, to the right of the left column, never over the front fence | DONE (box) | `room_hud.gd`, `test_room_hud.gd`, `vc22_hud_comfort_status.png` |
| V22-17 | Room life (no new Asa art): procedural clock hands on `clock_round`, window light shafts, curtain sway (frozen under reduced motion), richer lamp flicker, November amber season wash, tap-toasts on clock / lamp / plant / window | DONE (box) | `room_life.gd`, `room_ambient.gd`, `test_room_life.gd` |
| V22-18 | PCK re-exported (5,787,672 bytes, sha256 `4dcf874e…7d4387`). Pack includes room_life, night-routine fix, L-sofa r2 nudge, sky toasts. Tests are not packed. Engine **982 / 0**, Kotlin AsaHome host **17 classes, 107 / 0**. Previews `/workspace/asahome-int-preview/vc22_*`. No new Asa character art, no APK | DONE (box) | `asahome-godot/src/main/assets/asahome/asahome.pck` |

| V22-19 | Window light shafts: day / dawn / dusk only (no night moonlight). Beams parented to `floor_decals` with a visible floor pool; warm gold (day), peach (dawn), orange (dusk). Tasteful but readable in stills, clearest in the villa | DONE (box) | `room_life.gd`, `test_room_life.gd`, `vc22_shafts_day.png`, `vc22_shafts_dusk.png` |
| V22-20 | Room-switch fade: `RoomFade` (CanvasLayer 8, peak 0.55, 0.28s, warm tint). First `scene.load` is skipped; later room / house changes play the fade. Instant under reduced motion | DONE (box) | `room_fade.gd`, `main.gd`, `test_room_life.gd`, `vc22_room_fade.png` |
| V22-21 | Shop + in-engine inventory polish: category chips, filters “Mua được” / “Đã có”, sort “Giá ↑” / “Giá ↓” (catalog order stays the default), owned / affordable / locked row states, atlas thumbnails, Vietnamese empty copy, buy / place confirm toasts. “Kho đồ” opens the in-engine panel (no `OPEN_INVENTORY`). “Đặt” sends `PLACE_FURNITURE` (Kotlin `edit.mode` + pending ghost). Editor “+ Thêm đồ” still sends `OPEN_INVENTORY` | DONE (box) | `room_shop.gd`, `AsaHomeHostSession.kt`, `test_room_shop.gd`, `test_room_hud.gd`, `vc22_shop_filters.png`, `vc22_inventory_open.png` |
| V22-22 | Light outdoor rain (~32% of days via date+theme hash, forceable with `set_weather`). Clipped off the room silhouette. Hidden under reduced motion. Motion GIFs with reducedMotion off: curtain sway, lamp flicker, rain | DONE (box) | `room_garden.gd`, `room_surround.gd`, `vc22_rain.png`, `vc22_motion_sway.gif`, `vc22_motion_flicker.gif`, `vc22_motion_rain.gif` |
| V22-23 | Self-review at 1280×720 and 20:9 (1600×720 = 2400×1080 scaled, plus tight 1280×576). Debug “+500 xu” was clipping off the bottom at 720p when Trang trí + presence filled the left column — footer is now reserved, nav tightens, optional debug FPS may hide so project badge and debug buttons stay on-canvas. Overlap tests cover all three aspect sizes | DONE (box) | `room_hud.gd`, `test_screen_layout.gd`, `vc22_*` and `vc22_20x9_*` previews |

| V22-24 | PCK re-exported (5,799,188 bytes, sha256 `191bca6a…d47f7d`). Pack includes shafts, RoomFade, shop/inventory, rain, HUD footer fix. Tests are not packed. Engine **1060 / 0**, Kotlin AsaHome host **17 classes, 108 / 0**. Previews `/workspace/asahome-int-preview/vc22_*`. No new Asa character art, no APK | DONE (box) | `asahome-godot/src/main/assets/asahome/asahome.pck` |


## Not done / open

| ID | Item | State |
|---|---|---|
| D-01 | POCO F5 run of the integrated build (lifecycle, FPS, interactions, persistence on device) | BLOCKED on user |
| D-02 | Asa 4-direction sprites (idle/walk, sleep/sit/read) | DONE default (vc17–19); pajama idle/walk/sit/read/sleep DONE (V21-18); office idle+walk DONE, office pose clips still default (see GAP G-06) |
| D-03 | Performance benchmark (60 FPS mid-range, ≥30 FPS low-end) | NOT_STARTED (no device/emulator on box; no low-end device) |
| D-04 | Leak check (main + `:asahome`) | PARTIAL — headless engine ObjectDB leak found and fixed (V21-13). Device / process leak still NOT_STARTED |
| D-05 | Asa outfit in `scene.load.asa.outfit` | DONE vc21 (schedule-driven, office art, live SET_OUTFIT). Device pending next APK |
| D-06 | Live wall/floor while the room is open | DONE vc21 (V21-09: `APPLY_STYLE` → revision bump → `scene.load`). Device pending next APK |
| D-07 | Starter furniture grant | DONE (ADR-016, F1-02, seven items). Paid houses get default furniture (V21-09, `DefaultHouseFurnishing`) |
| D-08 | House prices (Q3), entry placement (Q4), asset policy (Q5) | waiting for user |
| D-09 | Compose golden/UI tests for the hub | NOT DONE |
| D-10 | Godot ON by default | proposal |

Remaining feature work, effort and order: `docs/asahome/ROADMAP_vc22.md` (current) and `docs/asahome/GAP_vc21.md`.

# AsaHome status

Maintained by the Main Orchestrator (Agent 00). States: NOT_STARTED, IN_PROGRESS, BLOCKED, IN_REVIEW, DONE.
Integration branch: `feature/asahome` (from `main` @ `7d56827`). Draft PR only; nothing goes to `main` without explicit user approval.

Last update: 2026-11-16 (UTC+7), Wave 3 integration. Renderer: **Godot 4.7.2** (ADR-003, user decision t257; +73 MB accepted). Contract v1 + ADR-015 optional fields; schema v16 FROZEN.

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
| V17-04 | pajama / office outfits: no art, fall back to default | KNOWN GAP | |
| V17-05 | Asa licenses recorded as project-owned (`licenses.json` source `asalife-own-asa-art`, hand-written section in LICENSES.md; `build_licenses.py` does not generate it yet) | DONE | |
| V17-06 | Device test of vc17 on POCO F5 | BLOCKED on user | |

## Not done / open

| ID | Item | State |
|---|---|---|
| D-01 | POCO F5 run of the integrated build (lifecycle, FPS, interactions, persistence on device) | BLOCKED on user |
| D-02 | Asa 4-direction sprites (idle/walk/back view, sleep/sit/read) | NOT_STARTED (art must go through Asa Asset → Reviewer → user); engine shows a placeholder capsule |
| D-03 | Performance benchmark (60 FPS mid-range, ≥30 FPS low-end) | NOT_STARTED (no device/emulator on box; no low-end device) |
| D-04 | Leak check (main + `:asahome`) | NOT_STARTED |
| D-05 | Asa outfit from the app's equipped outfit in `scene.load.asa.outfit` | NOT DONE (always `DEFAULT`) |
| D-06 | Style change while the room is open is shown on next `scene.load` only (`setRoomAppearance` does not bump the revision) | KNOWN LIMITATION |
| D-07 | Starter furniture grant (Starter Room starts empty) | NOT DONE — economy decision for the user |
| D-08 | House prices (Q3), entry placement (Q4), asset policy (Q5) | waiting for user |
| D-09 | Compose golden/UI tests for the hub | NOT DONE |
| D-10 | Godot ON by default | proposal |

# P1-01 office work — integration ready, not approved

> **Applied 2026-11-18 (Asia/Bangkok):** art approved by the user (t274u) and integrated on `feature/asahome` (STATUS V22-30…32). The notes below are historical.

Local branch: `wip/p1-01-office-work` (unpushed). Do not merge or pack until the user approves the art.

Source (not in this repo):
- `/workspace/asa-iso/asa_office_work_{E,S,W,N}_4f_144_v2.webp`
- `/workspace/asa-iso/asa_sheets_p4_v7.json` (`work_*` only)

What the patch does:
- Copies the four v2 webps into `asahome/assets/asa/`
- Adds `work_E/S/W/N` to office in `asa_sheets.json` (8fps loop, footAnchor 72,128, workOffsetTiles 0.4, depth E/S after[chair,desk], W/N after[desk] before[chair], hide laptop, restore chair when standing — already implemented in the engine)
- Updates `MD5SUMS.txt`, `licenses.json` / `LICENSES.md` via `tools/asahome-pipeline/build_licenses.py`
- Updates `test_asa_outfit.gd` and `test_asa_work.gd` so shipped work clips are expected; sit-fallback is still tested on an in-memory copy with `work_*` removed
- Adds `capture_vc22_office_work.gd` for in-room previews

Apply after approval (from `feature/asahome`):
```
git checkout wip/p1-01-office-work
# or: git am /workspace/asahome-int-preview/0001-AsaHome-P1-01-office-work-art-integration-unapproved.patch
```
Then re-run engine tests, re-export the PCK, and push only when asked.

In-room previews (not packed): `/workspace/asahome-int-preview/vc22_office_work_{E,S,W,N}.png`, `_room.png`, `_E_standing.png`, and 8fps GIFs `vc22_office_work_{E,S,W,N}.gif`.

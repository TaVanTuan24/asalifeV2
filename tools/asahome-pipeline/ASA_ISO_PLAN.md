# Asa in AsaHome — iso sprite plan (PREVIEW ONLY, needs Asa Asset → Asa Reviewer → user approval)

Nothing here is wired into the app or `asahome/assets/manifest.json` (`asaCharacter.status = PREVIEW_ONLY_PENDING_APPROVAL`).

## Source art inspected (no redesign)
- `art/asalife_assets_v3/master/anim/chibi_<outfit>_{idle_6f,walk_8f}_384.png` — idle is front-facing, walk is a
  right-facing side walk (8 frames) for default / pajama / office.
- `master/character/default/chibi_default_side.png` — the only static side view (no side view for pajama/office).
- No back view and no 3/4 view exists for any outfit.

## First attempt (this commit, `asa_iso_preview.py`)
- Scale: standing height 124 px at iso 1x (≈ 0.95 tile-units; fridge 120 px, bed 49 px). Walk art is drawn ~7 % larger
  than idle in the source sheets, so both are normalised to the same height. Cell 144×144, feet anchor (72, 128).
- 2 directions mirrored to 4: walk SE/NE = original right-facing walk, SW/NW = mirror. Idle SE/SW = front idle (6f).
  Idle NE/NW = static side view + 1–1.6 % breathing squash about the feet (default); pajama/office fall back to walk frame 0.
- Only scaling, mirroring and the squash — no pixel of Asa is redrawn.

## Known identity issues for the reviewers
1. Mirroring swaps the side of the sakura hair clip and the pink bow (her hair accessories are asymmetric) — left-facing
   frames show them on the wrong side. Needs a drawn left-facing walk or reviewer acceptance.
2. No back view: NE/NW (walking away) show her profile, not her back. Proper fix: draw back-3/4 walk + idle (8f + 6f per outfit).
3. pajama/office have no static side view → their NE/NW idle is a single walk frame.
4. Beret / shop glasses overlays are not composited here (same caveat as floating Asa).

## Proposed next art (for Asa Asset to draw, in this order)
1. 3/4-front walk SE (8f) + idle SE (6f) for default → mirror for SW after reviewer check of accessories.
2. 3/4-back walk NE (8f) + idle NE (6f) → mirror for NW.
3. Interaction poses at iso scale: SIT (sofa/chair, facing E), SLEEP (on bed, reuse `sleeping_28f` look), READ (facing bookshelf W).
4. Repeat for pajama and office.
Delivery format once approved: `asa_iso_<outfit>_<state>_<dir>_<N>f_144.webp` grid sheets + manifest `asaCharacter` block.

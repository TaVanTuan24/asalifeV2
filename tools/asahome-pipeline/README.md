# AsaHome asset pipeline (Agent 02)

Reproducible: Kenney Furniture Kit (CC0) 3D models + own procedural pieces → Blender 4.5.16 LTS headless
(one fixed iso camera, one light rig, one toon material, pastel palette) → trimmed sprites → lossless WebP atlases
→ `asahome/assets/manifest.json` (+ `licenses.json`, `LICENSES.md`) → validation → previews.

```bash
tools/asahome-pipeline/run.sh                 # full: download (sha256-checked) + render (~12 min, 3 jobs) + build + validate + previews
STAGE=post tools/asahome-pipeline/run.sh      # rebuild from cached renders (~1 min)
python3 tools/asahome-pipeline/validate_manifest.py [--renders /workspace/asahome-cache/render]
python3 tools/asahome-pipeline/test_pipeline.py
```
`CACHE` (default `/workspace/asahome-cache`) holds Blender, the Kenney zip, raw 2x renders and work sprites — never committed.
`preview/` (repo root) holds contact sheets/GIFs — never committed, never packaged.

## Files
| file | role |
|---|---|
| `gen_catalog.py` → `catalog.json` | hand-authored item list (id, Vietnamese name, model, palette variant, category, price placeholder, layer, interaction, symmetry) |
| `palette.json` | pastel colors per Kenney material slot (`wood`, `carpet`, `metal`…) + fabric variants (pink, mint, lavender, sky, peach, butter, cream) |
| `blender_common.py` | camera / light / toon material / Freestyle outline — the single source of the look |
| `procedural_models.py`, `make_textures.py` | own-work windows, door, painting, clock |
| `render_furniture.py` | Blender script: per item, 4 (or 2/1 when symmetric; walls 2) rotations, 2x supersampled |
| `build_styles.py` | own-work floors (6) and wallpapers (6) as exact 128×64 diamonds / wall segments |
| `build_assets.py` | downscale, contact shadow, trim, anchors, shelf-pack atlases (≤ 2048²), house cards, manifest |
| `build_licenses.py` + `sources.json` | license ledger (machine + human) |
| `validate_manifest.py` | schema, atlas bounds, non-empty frames, rotations ↔ frames, licenses, counts, APK-checker rules, camera 2:1 exactness |
| `compose_room.py`, `room_preview.py`, `contact_sheet.py`, `asa_iso_preview.py`, `asa_contact.py` | preview-only tools |

## Projection & manifest conventions (for Agents 03/05)
- Tile 128×64. Grid `(x, y)`: screen `X = (x − y)·64`, `Y = (x + y)·32`, origin = top vertex of tile (0,0).
  1 tile = 0.6 Blender units; 1 unit of height = 130.64 px. Wall height 176 px.
- Placement draw: `topLeft = P(pos) − sprites[key].anchors[rotation]` where `P(pos)` = top vertex of the footprint
  origin tile (`pos` = min corner of the rotated footprint, as in ASAHOME_API_CONTRACT §3).
- `frames[r]` = `[x, y, w, h]` in the atlas; **`anchors[r]` is per rotation (ADR-014)** (frames are trimmed, so the anchor differs
  per rotation). `anchor` (singular, §6 example) = rotation 0 for backwards compatibility. Symmetric items alias frames
  (e.g. a round plant: frames 0..3 all point to the same rect).
- Rotation r = quarter turns clockwise; at r = 0 the front faces +x (screen SE). Footprint is given at r = 0, swap for odd r.
- WALL layer (ADR-010): rotations mask `0b0011`. r = 0 → every footprint cell on `y == 0` (wall along +x, screen NE);
  r = 1 → every cell on `x == 0` (wall along +y, screen NW). Footprint at r = 0 is `[width, 1]`. The sprite already
  includes the mounting height. (Internally the Blender r1 render is the y==0 wall; `build_assets.rotation_alias` swaps.)
- `facing` letters (ADR-014, approved): `E = +x, S = +y, W = −x, N = −y` (screen SE, SW, NW, NE). Spots are rot-0 relative approach tiles, rotated per ADR-011.
- SURFACE items sit on a `hasSurface` parent; parent's `surfaceHeightPx` is the vertical lift (rot 0 top height).
- Wall style sprites: frames `L` (x = 0 wall, anchor = top vertex of tile (0, y)) and `R` (y = 0 wall, anchor = top vertex of tile (x, 0)).
  Floor style: one 128×64 diamond with hard edges (exact tiling, verified in `test_pipeline.py`).
- Rugs (`walkable: true`) have no baked shadow; other FLOOR items have a soft footprint shadow baked in.
- `houses[].assetKey` → `house_<id>` thumbnail sprite (atlas `houses_a`), anchor bottom-centre.
- `rooms[]` is copied verbatim from the catalog (Agent 06, ADR-012: globally unique ids, doors on x == 0); see `build_assets.ROOMS`. Prices: catalog wins (ADR-013).

## APK
Atlases are `.webp` (no PNG anywhere under `asahome/assets`, enforced by the validator), names avoid `_1024`, `master/`,
`previews/`, `.wav`, so `scripts/check-apk-contents.py` rules hold whether they ship inside the Godot `.pck` or as Android assets.

## Pixel-art pilot (Agent 02b, branch `agent/02b-pixel-art`)

The starter room can use a detailed isometric pixel look (user-chosen style C)
instead of the Kenney/procedural flat render. See `PIXEL_ART.md`.

```bash
# rebuild floor + wall tiles, then convert the 6 starter items, pack, validate
python3 tools/asahome-pipeline/build_pixel_styles.py --out /workspace/asahome-pixel/styles
python3 tools/asahome-pipeline/pack_pixel_pilot.py
python3 tools/asahome-pipeline/validate_manifest.py --assets asahome/assets
```

Logical pixel is 2×2 engine px (tile 64×32 logical, atlas 128×64). Asa sprites
are not touched. Do not merge this branch without the user's art approval.


# AsaHome pixel-art pipeline (Agent 02b, pilot)

The user rejected the Kenney/procedural flat room and chose **style C**: detailed
isometric pixel art (Eastward / high-detail Habbo), warm sunlight, pastel cream
walls with a pink wainscot, honey wood-plank floor.

This is a **pilot** for six starter-catalogue items plus the starter-room floor
and walls, so the user can approve the look before the remaining ~44 furniture
items are converted.

## Scale (locked for this pilot)

| | logical | atlas / engine (ADR-014) |
|---|---|---|
| One pixel | 1 | 2×2 screen px (nearest-neighbour ×2) |
| Floor tile | 64×32 | 128×64 |
| Wall segment | 32×104 | 64×208 |
| Wall height | 88 | 176 |

Chosen so the art reads as pixel art on a 1080×2400 POCO F5 (the room is
camera-fitted with an 8% margin, so a 6×6 room is ~900 px wide: one logical
pixel ≈ 2.3 screen px). The engine contract is unchanged: tiles stay 128×64,
anchors are stored in atlas pixels, `P(x,y)=((x−y)·64,(x+y)·32)`.

## Palette

`palette_pixel.json` — 53 curated colours sampled from the approved style-C
mockup (warm oak, cream plaster, dusty pinks, leaf greens, terracotta, a few
book-spine accents and pot greys). The packed furniture atlas actually uses
**47 unique opaque colours**. No dithering.

## Method

1. `GenerateImage` — one object per image, exact 2:1 dimetric, flat magenta
   background, warm light always from the **right** (world space, not rotated
   with the object). Style reference: the user-approved mockup.
2. `pixelize.py key` — chroma-key every magenta/rose pixel (not just those
   reachable from the border, so holes under chair seats go too), drop dark
   purple baked-shadow islands, keep the largest connected component, de-fringe
   JPEG halos.
3. `pixelize.py convert` — area-average downscale so the sprite width matches
   the footprint diamond, quantise to the shared palette, harden alpha, 1 px
   dark outline (skipped on the rug).
4. `pixelize.py place` — sit the lowest opaque band on the bottom vertex of
   the ADR-014 footprint diamond, trim, compute `anchors[r]`.
5. Integer-scale ×2, shelf-pack into `asahome_furniture_pixel_a.webp`.
6. Floor and wall tiles are **procedural** (`build_pixel_styles.py`), not AI,
   so they tile exactly under the same diamond / wall masks as Agent 02.

`pack_pixel_pilot.py` runs the lot, patches `floor_wood_cream` and
`wall_dots_pink` in `asahome_styles_a.webp` in place (ids unchanged, no
catalogue migration), updates `manifest.json` + `licenses.json`.

Asa sprites are **not** touched (another team is redrawing her as pixel art).

## What was drawn

| id | footprint | rotations drawn | notes |
|---|---|---|---|
| `bed_single_pink` | 2×1 | 0, 1, 2, 3 | All four unique and usable. |
| `rug_round_pink` | 2×2 | 0, aliased to 1–3 | Concentric, lighting is even enough to alias. |
| `desk_wood` | 1×2 | 1 and 3 good; **0 and 2 are stand-ins** | The generator would not produce a 90° (narrow-end) view. r0 also has a harsh yellow smear. |
| `chair_desk_lavender` | 1×1 | 0 and 1 good; **2 and 3 are stand-ins** | The generator would not put the back of the chair in the foreground. r2/r3 still show the r0 angle. |
| `bookshelf_open` | 1×1 | 0, 1, 2, 3 | 0/1 (open front) are strong; 2/3 (solid back) are very similar to each other. |
| `plant_potted` | 1×1 | 0, 1, 2, 3 | Four leaf arrangements, light held on the right. |
| `floor_wood_cream` | 128×64 diamond | — | Procedural warm oak, 3 planks/tile, staggered joints. |
| `wall_dots_pink` | 64×208 L/R | — | Procedural cream + pink wainscot. The id is unchanged; `nameVi` is now “Tường kem ốp hồng”. L is slightly dimmer, R slightly brighter. |

Preview layout (6×6 `starter_main`, door tile 0,4, no Asa):
rug (2,3) r0, bed (1,0) r1, bookshelf (3,0) r1, desk (4,0) r1, chair (4,1) r3, plant (5,5) r0.

## Time (for a 50-item estimate)

- Convert + place: **~2.3 s per rotation** on this box (21 sprites in 48 s).
  50 items × 4 rotations ≈ **8 minutes** of convert-only work, fully scripted.
- `GenerateImage` is the bottleneck, and **bad rotations are expensive**.
  The six-item pilot needed many retries; desk 90° views and chair back views
  never came out right. Budget roughly **5 generation attempts per item**
  (4 rots + a retry), ~30–40 minutes of generation wall-clock if 6 prompts
  run in parallel, **plus a human/agent pass to reject wrong angles**.
  A 50-item set is a few hours of generation + review, not a few minutes.
- Floor and wall tiles are cheap (seconds, procedural).

## Honest quality notes

The starter-room hero view is a large step up from the flat Kenney room and
is clearly in the same family as the approved mockup. It is still
**AI-converted pixel art**, not hand-placed pixels: fabric and grain are a
bit noisy once you zoom, edges are not as tight as a professional pixel
artist, and the floor has no sun shafts (a tiling tile cannot carry a
global light map).

If the look is approved but the quality is not enough for shipping all 50:

1. **Best next step:** keep this pipeline as the underdrawing, then hand-clean
   each sprite in Aseprite (especially the weak desk/chair rotations). One
   artist-pass per item is much faster than drawing from scratch.
2. **Alternative:** a 3D-to-pixel path (custom or Kenney models, pixel-art
   shader, one camera, one light). Rotations would be consistent; the
   Eastward “painted” charm would be weaker.
3. Do **not** just 2D-rotate a sprite for a missing 90°/180° view — that
   either flips the light or shows the wrong faces in isometric projection.

## Licence

AI-generated furniture: **AI-generated, owned by project**, released CC0-1.0.
Tool `GenerateImage`, date 2026-11-16, prompt per item in
`licenses.json` / `prompts_pixel_pilot.json`.
Floor and walls: procedural, own work, CC0-1.0.
Source illustrations live in `/workspace/asahome-pixel/gen/` (not committed).

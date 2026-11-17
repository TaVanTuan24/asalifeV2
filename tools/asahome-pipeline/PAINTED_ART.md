# AsaHome hand-painted art pipeline (Agent 02c, pilot)

The user switched from pixel art (style C, branch `agent/02b-pixel-art`, left
untouched) to **style B: warm hand-painted** (“vẽ tay ấm áp”). Reference:
the approved style-B mockup (pink plaster walls, honey wood floor, soft brush
texture, warm sunlight from the right).

This is a **pilot** of the same six starter-catalogue items plus starter-room
floor and walls, for the user to approve before the remaining set.

## Scale and contract

Engine / ADR-014 is unchanged: tile 128×64, wall height 176, per-rotation
`anchors[r]`, draw at `P(pos) − anchors[r]`,
`P(x,y)=((x−y)·64,(x+y)·32)`. Painted sprites are authored at engine
resolution (1 logical pixel = 1 atlas pixel). Soft anti-aliased edges are
allowed; they must be **premultiplied and de-spilled** (no chroma fringe).

Chair scale is capped so the chair stays shorter than the desk+a bit, and
does not hide the bookshelf (a lesson from the pixel pilot).

## Method

1. `GenerateImage` — one object, 2:1 dimetric, flat chroma background, warm
   light always from the right, style locked to mockup B. Each rotation is
   prompted explicitly. If a rotation cannot be made correctly, it is
   reported as missing rather than replaced with a stand-in.
2. `paint_key.py` — chroma-key + despill + premultiplied alpha, largest
   component, no hard pixel outline.
3. `paint_place.py` — sit the sprite on the ADR-014 footprint diamond,
   compute anchors, optional gentle colour grade toward the mockup palette.
4. Floor and walls are painted seamless textures projected with the same
   masks as `build_styles.py`. A soft sun-shaft can be added in the room
   *preview* (a tiling wall cannot carry a unique light map).

Asa’s approved anime 4-direction package (1) is composited into the preview
only, at the 144×144 / foot-anchor (72, 128) scale, so the user can judge
whether she fits this style. She is **not** wired into the app here.
Walk speed stays 1.2 tiles/s (already in vc16).

Licence: AI-generated furniture is owned by the project (CC0-1.0); floor and
walls are own painted/procedural work (CC0-1.0). Recorded in `licenses.json`
and `LICENSES.md`.

## Pilot result

Previews (not in the APK tree): `/workspace/asahome-painted/preview/starter_room_1080x2400.png`, `starter_room_native.png`, `contact_sheet.png`.

Atlas: `asahome/assets/atlases/asahome_furniture_painted_a.webp`. Starter floor/wall pixels were patched in place in `asahome_styles_a.webp` (ids unchanged).

### Rotations

| item | rotations shipped | notes |
|---|---|---|
| bed_single_pink | 0–3 (15) | r3 foot was cropped by the generator; the far foot was extended. Slightly abrupt. |
| rug_round_pink | 0–3 (15, aliased) | Round, one drawing is correct for every yaw. |
| desk_wood | 1 and 3 only (mask **10**) | r0 and r2 (true 1×2 narrow-end views) could not be drawn; GenerateImage kept producing a wide 2×1 slab, including when given a geometry guide. **No stand-in.** `demo_scene.gd` still places the starter desk at rot 0 — a follow-up is needed if this mask ships. |
| chair_desk_lavender | 0–3 (15) | All four yaws are real drawings, including both back views. Scale capped so the chair does not hide the bookshelf. |
| bookshelf_open | 0–3 (15) | r2/r3 (back/side) are geometrically correct but the shelves are empty and slimmer than r0/r1. |
| plant_potted | 0–3 (15) | Four yawed views of the same terracotta plant. |

### Honest weak spots

- Desk 90° views are missing; do not invent them.
- Bed r3 far foot is a short extension, not a fully generated footboard.
- Bookshelf back/side views lack the books, teddy and cabinet language of the front views, and r3 is very thin.
- Headboard design drifts a little between bed rotations (slat vs solid back).
- Floorboards are painted long planks and now tile as boards, but the 3-plank rhythm still repeats every tile, so a faint diamond tiling can be seen.
- The painted look is a clean digital illustration more than a loose gouache; it matches mockup B’s palette and lighting more than its brushy grain.
- `surfaceHeightPx` for the desk is 52.0 (same order as the previous contract), estimated from the front apron.

### Asa in the preview

The approved anime 4-direction Asa (package 1, idle S frame 0, 144×144, foot anchor 72,128, scale 1.0) stands on the rug. She is **preview-only** and is not wired into the app. Walk speed stays 1.2 tiles/s.

She fits reasonably: the shared dusty-pink / cream / honey palette ties her to the room, and her height sits naturally between the chair and the bookshelf. The remaining gap is medium — she is a clean chibi/anime character in a hand-painted room, not a mismatch, but not the same line quality either.

## Fix pass (t262u, 2026-11-17)

User approved the style-B pilot and the anime Asa. This pass fixes the
pilot flaws; the remaining 44 catalogue items are still Kenney and are
not in this commit.

| item | change |
|---|---|
| desk_wood | Mask restored to **15**. r0 and r2 are painted onto a true ADR-014 1×2 iso box from the r1 wood palette (`paint_iso_desk.py`). They are constructed views (flatter than the generated r1/r3), not 2D-rotated stand-ins and not a footprint change. `demo_scene.gd` rot 0 is now legal; the file was not changed. |
| bookshelf_open r2/r3 | Regenerated with dressed shelves (books, lower cabinet, plant on top). Geometry-only refs were used so the angle would not lock to r1. r3 is still a slimmer silhouette than the fronts because of the yaw, but it is no longer empty or paper-thin. |
| bed_single_pink r0 | Slat headboard painted over to a solid panel, matching r1/r2/r3. Slight residual vertical grain on the panel. |
| bed_single_pink r3 | New generated drawing of the same angle with a complete open foot (two short posts + rail). A faint contact-shadow fringe may remain against dark backgrounds; the foot is no longer a cropped extension. |
| floor_wood_cream | Six similar-tone narrow planks, irregular widths, staggered end-joints. The 3-band flag is gone. A single repeating diamond still cannot vary per world tile, so a faint tile grid can remain. Catalog `nameVi` kept: “Sàn gỗ kem”. |
| wall_dots_pink | Pixels unchanged in structure; catalog `nameVi` restored to “Giấy dán chấm bi hồng”. |
| gouache | A light dry-brush / warm-paper overlay is applied to placed furniture and the floor, nudged toward mockup B without restyling. |

Validator + `test_pipeline.py` pass. Python catalog↔manifest check: 50 ids, nameVi, desk rotations 15, all four desk frames present, starter style names match the catalog. The Kotlin `AsaHomeManifestParityTest` was not run in this pass (no host-test invocation here); it should be run before the full 50-item set is declared done.

### Remaining weak spots (honest, no stand-ins)

- Desk r0/r2 are geometrically correct 1×2 views but flatter / more constructed than the painted r1/r3.
- Bed r0 panel is a paint-over of slats (slight banding). Bed r3 is a new drawing (complete foot, slightly cleaner/flatter, no peeking pillow).
- Bookshelf r3 is still slimmer than r0/r1 because of the side yaw.
- Floor: faint diamond-tile repetition is inherent to one 128×64 sprite.
- Gouache is subtle; the look is still closer to clean digital painting than loose gouache.
- 44 catalogue items, the other floor/wall styles, and house thumbnails are still Kenney / procedural. Not started in this pass.

## Batch 1 (t262u continuation, 2026-11-17)

Ten more catalogue items (all four yaws, mask 15) packed to
`asahome_furniture_painted_b.webp` (2048×740). Catalog `nameVi`, footprints,
rotations, layers, spots, and walkable flags were not changed. A new
`chroma_key_connected` path keys only backdrop-connected (and enclosed)
cyan, so sky-blue upholstery is not despilled to magenta.

| id | notes |
|---|---|
| bed_single_mint / bed_double_lavender | r0/r1 show the head and pillows; r2/r3 show the back of the headboard (180°). Mint r0 has a more open foot than r2's solid footboard. |
| bed_bunk_sky | r0/r1 have a near-side ladder (r0 also has an arched top rail). r2 is a long-side 180° with the back of the headboard on the right (not a short-end stand-in). r3 has slatted rails and no ladder; pillows still read on the right, so it is a weaker 180° than the single/double beds. |
| sofa_pink / sofa_mint | Clean front (r0/r1) and back (r2/r3) pair. |
| sofa_long_lavender | Chaise kept on all four yaws. r3 is a back/chaise view (an earlier equal-arm corner drawing was rejected). |
| sofa_corner_peach | r1 is the most distinct L / chaise angle. r0, r2 and r3 are similar “looking into the L” views from slightly different yaws. |
| armchair_peach | Front r0/r1, back r2/r3. |
| armchair_relax_sky | Re-keyed with the connected keyer (the default excess-cyan key turned r0/r2/r3 magenta). r0 is a slightly deeper/more saturated blue than r1–r3. |
| chair_cushion_pink | r2 is more of a front three-quarter than a true back view. |

Validator + `test_pipeline.py` pass. Contact sheet:
`/workspace/asahome-painted/preview/contact_sheet_batch1.png`.
34 furniture items, 10 styles and 5 house thumbnails remain.

## Batch 1 fixes + batch 2 (t262u continuation, 2026-11-17)

Batch 1 rebuild on `asahome_furniture_painted_b.webp`:
- `chair_cushion_pink` r2 is now a true isometric back (back of the backrest, seat mostly hidden).
- `bed_bunk_sky` r2 and r3 now have honey-oak ladders. r2 keeps the 180° yaw (headboard back on the right) with the ladder on the near-left; r0's arched rail vs later straight/slatted rails is unchanged.

Batch 2 (10 items) packed to `asahome_furniture_painted_c.webp` (2048×416). Honest aliases: stool, round table and glass coffee table (all four yaws); `table_cloth_pink` and `table_coffee_wood` (180°, r0=r2 / r1=r3). Other items have four distinct yaws.

| id | notes |
|---|---|
| bench_cushion_butter | Front r0/r1, back r2/r3, vertical slats consistent. |
| side_table_drawers | Fronts show two drawers; r2/r3 are plain backs. |
| bookshelf_wide | r0 is a narrow isometric end with a sliver of books; r1/r3 dressed fronts (r3 has a plant on top; r1 does not); r2 is a solid back. |
| bookshelf_low | Cabinet construction (solid sides, no corner posts). r3 is close to r1's yaw; r2 is a more empty side-front. |
| cabinet_tv | r1 has a door; r0 is all open cubbies. r2/r3 are solid backs. |

Validator + `test_pipeline.py` pass. Contact sheets under `/workspace/asahome-painted/preview/`. 24 furniture items, 10 styles and 5 house thumbs remain.

## Batch 3 (t262u continuation, 2026-11-17)

Eleven items packed to `asahome_furniture_painted_d.webp` (2048×396). `place_on_wall` added for WALL mask-3 items (r0 = y==0 back wall, mount on the left, P just left of the sprite; r1 = x==0 wall, mount on the right). Floor/table lamps and both small plants honestly alias all four yaws (Kenney pixels were identical). Catalog nameVi / footprints / surfaceHeightPx / layers / spots untouched. Validator + `test_pipeline.py` pass.

| id | notes |
|---|---|
| kitchen_fridge | r0/r1 doors with freezer seam and handle; r2/r3 are plain backs with a warm-gray service panel. |
| kitchen_stove | r0/r1 oven door + gas grate; r3 is a matching back with the backsplash on the near-right. r2 is a valid back but the grate is a simpler 4-cross and has no knobs. |
| kitchen_cabinet | Drawer+door fronts; solid backs. Surface height left at the Kenney 58.8. |
| kitchen_sink | r1 has a bar handle while r0 uses a round knob. |
| coffee_machine | Four yaws. r2 tray is wood-slatted rather than the gray grate of r0/r1; r3 is a slightly more front-like 270°. |
| lamp_wall | Folded cream paper sconce, r0/r1 only. |

## Batch 4 (t262u continuation, 2026-11-17)

Thirteen remaining catalogue furniture items packed to
`asahome_furniture_painted_e.webp` (2048×364). `place_on_wall` now also
supports `kind=hung` for windows and wall art: `inset` is the origin-side
edge offset and `below` is how many world pixels P sits below the sprite
bottom (negative = P is inside the sprite, near a sill), matching Kenney
sill / mid-wall heights. Rugs and the doormat honestly alias 180°
(r0=r2, r1=r3). All five WALL items are r0/r1 only (mask 3). Catalog
nameVi / footprints / rotations / layers / spots / walkable / surfaceHeightPx
were not changed. Validator + `test_pipeline.py` pass. Painted furniture
is now 50 / 50.

| id | notes |
|---|---|
| rug_rect_mint / rug_rounded_lavender | 2×3 diamonds: r0 skewed left, r1 skewed right. 180° alias. |
| rug_doormat | Small 1×1 mat with a long axis (r0 down-right, r1 down-left). 180° alias only. |
| teddy_bear | Four unique sit poses (front, 3/4, back, other 3/4). The r2 contact shadow keyed cleanly. |
| books_stack | Four unique flat stacks (not upright rows). |
| radio_retro | Four yaws. r0 has a slatted grill and top knobs; r1 has a dotted grill and a large front volume knob. |
| tv_modern | Front r0/r1, back r2/r3. |
| laptop | Open clamshell, four yaws. r1's keyboard is simplified to three pad rectangles vs r0's key grid; r3 is a wide side profile. |
| window_curtain_pink | r0/r1 only. r0 has a pink valance and warm gold glass; r1 has a wood valance and cooler blue glass. |
| window_small_mint | r0/r1 only. r0's planter is terracotta; r1's is mint. |
| painting_sakura | Matching sakura scene. r1's sun has simple rays; r0's is a plain disk. |
| clock_round | Matching dusty-pink rim. Hands are ~10:10 on r0 and ~12:10 on r1. |
| mirror_wall | Arched frame with a bottom shelf, clean r0/r1 pair. |

Contact sheet: `/workspace/asahome-painted/preview/contact_sheet_batch4.png`.
10 floor/wall styles and 5 house thumbnails remain (still Kenney / procedural).

## Styles + house thumbnails (t262u continuation, 2026-11-17)

The remaining 10 floor/wall styles were painted from GenerateImage style-B
textures and projected with the existing ADR-014 masks in `build_styles.py`,
then patched in place in `asahome_styles_a.webp` (1024×512). Frame boxes and
anchors are unchanged. Catalog `nameVi` is unchanged. `licenseSourceId` moved
from `asalife-own-procedural` to `asalife-own-painted-ai`.

Honey wood uses the same irregular-plank projector as `floor_wood_cream`
(photo planks are not sampled 1:1, so tiling does not turn into a parquet
grid), tinted from the honey texture. Mint is a seamless 2×2 checker rebuilt
from the painted tile faces. Carpet is the painted pile, nudged slightly
toward dusty pink and wrap-blended. Marble is wrap-blended with a very faint
2×2 slab seam. Tatami keeps the two-mat cloth-bound layout.

Walls: R is lit from the right (1.00) and L is slightly darker (0.93), same
as `wall_dots_pink`. Plain / stripe / star walls share the honey-oak
baseboard; brick has a thin cream cap; wainscot uses the painted chair rail
and two large panels per tile. A single 128×64 floor sprite still repeats,
so a faint tile grid can remain (same limitation as the cream floor).

Five house shop thumbnails were recomposed with the same 4×4 card layouts as
`build_assets.py`, using the painted styles and furniture, and patched in
place in `asahome_houses_a.webp` (256×216, anchor [128, 216]).

Validator + `test_pipeline.py` pass. Contact sheets:
`/workspace/asahome-painted/preview/contact_sheet_styles.png` and
`contact_sheet_houses.png`.

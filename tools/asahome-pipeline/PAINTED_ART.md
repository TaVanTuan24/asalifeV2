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

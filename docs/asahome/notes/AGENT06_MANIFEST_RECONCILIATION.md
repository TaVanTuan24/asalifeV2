# Agent 06 ↔ Agent 02: catalog v1 / asset manifest v1 reconciliation

Manifest checked: `origin/agent/02-assets` @ `fb3a62c` (wall rotations per ADR-010 and 11 corrected non-square footprints), `asahome/assets/manifest.json`. A pinned copy is in
(removed in feature/asahome; the test now reads `asahome/assets/manifest.json` only). `AsaHomeManifestParityTest` prefers
`asahome/assets/manifest.json` once that branch is merged.

## Ownership

| Data | Source of truth |
|---|---|
| Furniture ids, names, category, footprint, rotation mask, layer, hasSurface, walkable, interaction, spots, sprite | Manifest (Agent 02). The catalog copies these exactly, enforced by the test. |
| Furniture price, house tier, `requiresProjectId`, `maxOwned` | Catalog (Agent 06, ADR-013). Prices are placeholders pending a user decision. The manifest `price` and `minHouseTier` are ignored. |
| Style ids, kinds and sprites (6 floors, 6 walls) | Manifest. The catalog adopted them, so no new styles are needed. |
| House ids, prices, tiers, assetKeys and default floor/wall | Both agree today; the test checks this. |
| Rooms (ids, sizes, doors, blocked tiles, locked/unlocked, expansions) | **Catalog**. Manifest rooms reuse ids (`main`, `kitchen` …), which ADR-012 forbids. |
| `door_pastel_wood` | A free WALL fixture (price 0) owned by the manifest. It is not a purchasable catalog item; the test checks this. |

## Agent 02 must fix

Furniture geometry: no remaining mismatches at `fb3a62c`. Approach spots follow the rot0 rule: SLEEP is `{0,h,N}`, SIT/READ is `{w,(h-1)/2,W}`; the test checks this.


1. Replace `rooms[]` with the catalog rooms below. Doors are all on the back wall `x == 0`, and expansion grows toward +x/+y.

| houseId | roomId | size | doors | blocked | unlocked by default | unlock / expand project |
|---|---|---|---|---|---|---|
| starter_room | starter_main | 6×6 | (0,4) | – | yes | `expand_room:starter_main` (+2/+2 → 8×8) |
| cozy_studio | studio_main | 8×7 | (0,5) | – | yes | `expand_room:studio_main` |
| cozy_studio | studio_balcony | 4×3 | (0,1) | – | no | `unlock_room:studio_balcony` |
| modern_apartment | apt_living | 10×8 | (0,6) | – | yes | |
| modern_apartment | apt_bedroom | 7×6 | (0,1) | – | yes | |
| modern_apartment | apt_study | 6×5 | (0,2) | – | no | `unlock_room:apt_study` |
| modern_apartment | apt_balcony | 6×3 | (0,1) | – | no | `unlock_room:apt_balcony` |
| townhouse | town_living | 12×10 | (0,8) | (6,5) | yes | `expand_room:town_living` |
| townhouse | town_bedroom | 9×8 | (0,2) | – | yes | |
| townhouse | town_kitchen | 8×7 | (0,3) | – | yes | |
| townhouse | town_garden | 10×6 | (0,2) | – | no | `unlock_room:town_garden` |
| dream_villa | villa_living | 16×12 | (0,9),(0,10) | (8,4),(8,8) | yes | |
| dream_villa | villa_bedroom | 12×10 | (0,2) | – | yes | |
| dream_villa | villa_study | 9×8 | (0,3) | – | yes | |
| dream_villa | villa_balcony | 10×4 | (0,1) | – | yes | |
| dream_villa | villa_pool | 14×10 | (0,4) | – | no | `unlock_room:villa_pool` |

All rooms in a house use that house's default floor and wall (same as manifest `houses[]`). The exact
project list is in `AsaHomeCatalog.projects`.

## Economy mapping notes

- Upgrade-gated items:
  - `bed_bunk_sky` needs `upgrade:starter_room:cozy_bed`.
  - `sofa_corner_peach` and `armchair_relax_sky` need `upgrade:modern_apartment:lounge`.
  - `tv_modern` needs `upgrade:dream_villa:media`.
- Styles available in a house:
  - global basics: `floor_wood_cream`, `wall_plain_cream`;
  - the house's defaults;
  - styles unlocked by that house's WALLPAPER/FLOOR projects.

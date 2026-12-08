"""Split the v13 front hair: the outer screen-left hair (over the right arm) below the cut row goes to a layer behind
the body (draw order 499). The small chest lock stays in the front layer: pixels right of BOUNDARY stay in front; the
boundary runs along the strand direction where the two touch (y 190-226) and through the gap below.

  python split_left_hair.py   (run in rig/; needs numpy, pillow)
Writes assets/18_hair_front_split.png, assets/18_hair_left_back.png, assets/split.tsv and ../qa/split_preview.png.
The behind layer overlaps the front one by OVERLAP rows above the cut, so no seam shows where both are visible.
"""
from PIL import Image
import numpy as np

CUT_Y, OVERLAP = 190, 3
BOUNDARY = ([190, 226, 240, 250, 1152], [379, 367, 354, 350, 350])   # (y, x) of the front/back split
GRID = "271 9 323 375 23 27"           # crop and grid of the current 18_hair_front (hair-result.txt)
R = '../qa/editor_renders/'

hair = np.array(Image.open('assets/18_hair_front_v13.png').convert('RGBA'))
yy, xx = np.mgrid[:hair.shape[0], :hair.shape[1]]
xb = np.interp(yy, *BOUNDARY)
back_zone = (xx < xb + OVERLAP) & (yy >= CUT_Y - OVERLAP)
front_zone = ~((xx < xb) & (yy >= CUT_Y))
back, front = hair.copy(), hair.copy()
back[~back_zone] = 0
front[~front_zone] = 0
# soften the front layer's edge along the boundary (the behind layer under it is hidden by the body there)
soft = np.where(yy >= CUT_Y, np.clip((xx - xb) / 2.0 + 0.5, 0, 1), 1.0)
front[..., 3] = (front[..., 3] * soft).astype(np.uint8)
Image.fromarray(front).save('assets/18_hair_front_split.png')
Image.fromarray(back).save('assets/18_hair_left_back.png')
open('assets/split.tsv', 'w', newline='\n').write(
    f"{GRID}\n18_hair_front\t18_hair_front_split.png\t503\n18_hair_left_back\t18_hair_left_back.png\t499\n")

# offline preview from the per-mesh renders: within a draw-order level a lower index is in front (eyes over face)
probe = [l.split('\t') for l in open('../qa/editor_logs/drawprobe-result.txt', encoding='utf-8') if l.startswith('DRAW')]
meshes = sorted(((int(o), -int(i), n) for _, o, i, n, _, vis, *_ in probe if vis == 'vis=true'))
def layer(img): return Image.fromarray(img) if isinstance(img, np.ndarray) else img
def stack(extra):
    out = Image.new('RGBA', (864, 1152), (255, 255, 255, 255))
    items = [(o, k, Image.open(R + f'mask_{n}.png').convert('RGBA')) for o, k, n in meshes if o <= 502]
    items += extra
    for o, k, im in sorted(items, key=lambda t: (t[0], t[1])):
        out.alpha_composite(layer(im))
    return out
clip = Image.open(R + 'v13_neutral.png').convert('RGBA')   # 504 accessories stay on top; take them from a hair-only crop is overkill
before = stack([(503, 0, hair)])
after = stack([(503, 0, front), (499, 99, back)])
ref = Image.new('RGBA', clip.size, (255, 255, 255, 255)); ref.alpha_composite(clip)
err = np.abs(np.asarray(before.convert('RGB'), int) - np.asarray(ref.convert('RGB'), int))
print('offline stack vs editor render: mean abs diff', round(err.mean(), 2), '(accessories at 504 not stacked)')
box = (200, 0, 660, 600)
sheet = Image.new('RGB', (2 * (box[2] - box[0]) + 10, box[3] - box[1]), 'white')
sheet.paste(before.convert('RGB').crop(box), (0, 0))
sheet.paste(after.convert('RGB').crop(box), (box[2] - box[0] + 10, 0))
sheet.save('../qa/split_preview.png')
print('front px', int((front[..., 3] > 40).sum()), 'back px', int((back[..., 3] > 40).sum()))

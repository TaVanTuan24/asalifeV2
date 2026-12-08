"""Hair texture for the rig from the approved Codex painting hair_D, on the v10 model canvas (864x1152).

  uv run --no-project --with numpy --with opencv-python-headless --with pillow python build_hair_layer.py

D_mask.png is a Codex hair mask of D_in.png (approximate edges). Alpha = soft mask x (1 - green-screen key),
colours are de-spilled against the local background, and the layer is moved onto v10 with the face transform
(D's face sits ~2 px higher than the model's).
Writes assets/18_hair_front_v13.png and preview_v10_body.png (layer over the v10 body with the old back hair).
"""
import numpy as np, cv2
from PIL import Image

D = np.array(Image.open('D_canvas.png').convert('RGB')).astype(np.float32)
mask = np.array(Image.open('D_mask.png').convert('L').resize((864, 1296), Image.LANCZOS).crop((0, 72, 864, 1224))) > 127
k = lambda r: cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (2 * r + 1, 2 * r + 1))

# green-screen key: background is ~#B0DEB4..#B4E6B4, hair and skin have G <= max(R, B)
R, G, B = D[..., 0], D[..., 1], D[..., 2]
spill = G - np.maximum(R, B)
bg_alpha = np.clip(1.0 - (spill - 4.0) / 34.0, 0, 1)            # spill >= 38 -> background
hsv = cv2.cvtColor(D.astype(np.uint8), cv2.COLOR_RGB2HSV)
V, S = hsv[..., 2].astype(int), hsv[..., 1].astype(int)

core = cv2.erode(mask.astype(np.uint8), k(2)) > 0
band = (cv2.dilate(mask.astype(np.uint8), k(5)) > 0) & ~core
# in the band keep hair-coloured pixels only: light knit (V~244), skin (S<45) and cream placket fall out
sel = core | (band & (V < 230) & (S > 45))
sel = cv2.morphologyEx(sel.astype(np.uint8), cv2.MORPH_OPEN, k(1)) > 0
n, lab, st, _ = cv2.connectedComponentsWithStats(sel.astype(np.uint8), 8)
sel = np.isin(lab, [i for i in range(1, n) if st[i, cv2.CC_STAT_AREA] >= 80])
alpha = cv2.GaussianBlur(sel.astype(np.float32), (0, 0), 0.7) * bg_alpha

# de-spill: remove the green background mixed into semi-transparent edge pixels
bgc = np.array([178, 224, 182], np.float32)
a3 = np.clip(alpha, 1e-3, 1)[..., None]
rgb = np.clip((D - (1 - a3) * bgc) / a3, 0, 255)
layer = np.dstack([rgb, alpha * 255])

M = np.load('M_face.npy')
layer = cv2.warpAffine(layer, M, (864, 1152), flags=cv2.INTER_LINEAR, borderValue=(0, 0, 0, 0))
out = Image.fromarray(layer.clip(0, 255).astype(np.uint8), 'RGBA')
out.save('assets/18_hair_front_v13.png')

base = Image.open('../../asa_hair_v10/source/v10_assets/ref_render_without_front_hair.png').convert('RGBA')
full = np.array(Image.open('../../asa_hair_v10/qa/v10/editor_renders/v10_neutral.png').convert('RGBA'))
b = np.array(base); b[400:] = full[400:]          # v10 high-waist skirt below the hair (rows 360-424 match)
prev = Image.fromarray(b); prev.alpha_composite(out)
bg = Image.new('RGBA', prev.size, (180, 230, 180, 255)); bg.alpha_composite(prev)
bg.convert('RGB').save('preview_v10_body.png')
a = layer[..., 3]
assert a.max() > 250 and (a > 128).sum() > 20000, 'hair layer looks empty'
ys, xs = np.where(a > 8); print('hair bbox', xs.min(), ys.min(), xs.max(), ys.max(), 'px', int((a > 128).sum()))

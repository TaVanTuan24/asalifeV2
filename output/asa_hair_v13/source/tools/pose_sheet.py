"""Contact sheet of the v13 verify poses (crop to the upper body), for review."""
from PIL import Image, ImageDraw
import sys
names = sys.argv[2:]
cw, ch = 360, 440
cols = 6
rows = (len(names) + cols - 1) // cols
s = Image.new('RGB', (cols * (cw + 6) + 6, rows * (ch + 22) + 6), 'white'); d = ImageDraw.Draw(s)
for k, n in enumerate(names):
    im = Image.open(f'editor_renders/v13_{n}.png').convert('RGBA')
    bg = Image.new('RGBA', im.size, (180, 230, 180, 255)); bg.alpha_composite(im)
    c = bg.convert('RGB').crop((162, 0, 702, 660)).resize((cw, ch), Image.LANCZOS)
    x, y = 6 + (k % cols) * (cw + 6), 6 + (k // cols) * (ch + 22)
    d.text((x, y), n, fill='black'); s.paste(c, (x, y + 16))
s.save(sys.argv[1]); print(s.size)

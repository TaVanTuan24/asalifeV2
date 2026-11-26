"""Neutral pose of every outfit side by side with labels: py _tools/overview.py -> _qa/outfits_overview.png"""
import os
from PIL import Image, ImageDraw, ImageFont
IDS = ["office", "pajama", "beret_glasses", "hoodie", "school", "tet", "christmas", "sport"]
crop = (190, 0, 674, 1152)  # character column of the 864x1152 render
s = 0.6
tiles = []
for i in IDS:
    im = Image.open("%s/qa/pose_neutral.png" % i).convert("RGBA").crop(crop)
    tiles.append(im.resize((int(im.width * s), int(im.height * s))))
w, h = tiles[0].size
font = ImageFont.truetype("C:/Windows/Fonts/bahnschrift.ttf", 22)
sheet = Image.new("RGB", (w * 4, (h + 34) * 2), (238, 238, 243))
d = ImageDraw.Draw(sheet)
for n, (name, t) in enumerate(zip(IDS, tiles)):
    x, y = (n % 4) * w, (n // 4) * (h + 34)
    sheet.paste(t, (x, y + 34), t)
    d.text((x + w // 2, y + 17), name, fill=(40, 40, 50), font=font, anchor="mm")
os.makedirs("_qa", exist_ok=True)
sheet.save("_qa/outfits_overview.png")
print(sheet.size)

#!/usr/bin/env python3
"""Contact sheet + GIF for the Asa iso preview sheets (preview only)."""
import argparse, json
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
FB = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"; FR = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
DIRS = ("SE", "SW", "NW", "NE")
VI = {"SE": "SE (+x, xuống-phải)", "SW": "SW (+y, xuống-trái)", "NW": "NW (−x, lên-trái)", "NE": "NE (−y, lên-phải)"}

def main():
    ap = argparse.ArgumentParser(); ap.add_argument("--asa", required=True); ap.add_argument("--out", required=True)
    a = ap.parse_args(); S = Path(a.asa) / "sheets"; meta = json.load(open(Path(a.asa) / "asa_iso_preview.json"))
    cw, ch = meta["cell"]; fb = ImageFont.truetype(FB, 16); fr = ImageFont.truetype(FR, 13); ft = ImageFont.truetype(FB, 24)
    def load(outfit, name):
        p = next(S.glob(f"asa_iso_{outfit}_{name}_*f_144.webp")); im = Image.open(p).convert("RGBA")
        return [im.crop((i * cw, 0, (i + 1) * cw, ch)) for i in range(im.width // cw)]
    outfits = list(meta["sets"])
    rows = [(o, kind, d) for o in outfits for kind in ("idle", "walk") for d in DIRS]
    W = 250 + 8 * cw; H = 60 + len(rows) * (ch + 6)
    sh = Image.new("RGBA", (W, H), (255, 250, 246, 255)); d = ImageDraw.Draw(sh)
    d.text((16, 14), "Asa iso 4 hướng — BẢN THỬ, CHƯA DUYỆT (chỉ scale/lật art đã có, không vẽ lại)", font=ft, fill=(110, 90, 107))
    y = 60
    for o, kind, dr in rows:
        fs = load(o, f"{kind}_{dr}")
        d.text((12, y + ch // 2 - 18), f"{o} · {kind}", font=fb, fill=(90, 70, 88)); d.text((12, y + ch // 2 + 2), VI[dr], font=fr, fill=(130, 110, 128))
        for i, f in enumerate(fs):
            d.rectangle([250 + i * cw, y, 250 + (i + 1) * cw - 2, y + ch], fill=(244, 238, 246))
            sh.alpha_composite(f, (250 + i * cw, y))
            fx, fy = meta["footAnchor"]; d.line([(250 + i * cw + fx - 4, y + fy), (250 + i * cw + fx + 4, y + fy)], fill=(231, 155, 176))
        y += ch + 6
    sh.convert("RGB").save(a.out, optimize=True)
    # GIF: 3 outfits x 4 directions walking in place
    frames = []
    for t in range(16):
        im = Image.new("RGB", (4 * cw, len(outfits) * ch), (255, 250, 246))
        for r, o in enumerate(outfits):
            for c, dr in enumerate(DIRS):
                fs = load(o, f"walk_{dr}"); im.paste(fs[t % len(fs)], (c * cw, r * ch), fs[t % len(fs)])
        frames.append(im.quantize(colors=255, method=Image.MEDIANCUT, dither=Image.NONE))
    frames[0].save(a.out.replace(".png", "_walk.gif"), save_all=True, append_images=frames[1:], duration=100, loop=0)
    print("asa contact ->", a.out)

if __name__ == "__main__":
    main()

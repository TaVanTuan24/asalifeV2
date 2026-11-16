#!/usr/bin/env python3
"""Furniture + styles contact sheet (preview only, never packaged). Reads the built manifest + atlases.
python3 contact_sheet.py --assets asahome/assets --styles CACHE/styles --out preview/asahome_furniture_contact.png"""
import argparse, json, sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
sys.path.insert(0, str(Path(__file__).resolve().parent))
import compose_room as cr

FONT = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
FONTB = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"

def frame(m, atl, key, fk):
    s = m["sprites"][key]; x, y, w, h = s["frames"][fk]
    return atl[s["atlas"]].crop((x, y, x + w, y + h)), s["anchors"][fk]

def main():
    ap = argparse.ArgumentParser(); ap.add_argument("--assets", required=True); ap.add_argument("--styles", required=True); ap.add_argument("--out", required=True)
    a = ap.parse_args(); A = Path(a.assets)
    m = json.load(open(A / "manifest.json"))
    atl = {x["key"]: Image.open(A / x["file"]).convert("RGBA") for x in m["atlases"]}
    f12 = ImageFont.truetype(FONT, 13); fb = ImageFont.truetype(FONTB, 15); ft = ImageFont.truetype(FONTB, 30)
    CW, CH, COLS = 620, 300, 4
    items = m["furniture"] + m["fixtures"]
    rows = (len(items) + COLS - 1) // COLS
    styles_h = 560
    sheet = Image.new("RGBA", (CW * COLS, 70 + rows * CH + styles_h), (255, 250, 246, 255))
    d = ImageDraw.Draw(sheet)
    d.text((20, 18), f"AsaHome — {len(m['furniture'])} nội thất + {len(m['fixtures'])} cửa ra vào · 4 hướng xoay · tile 128×64 (bản xem trước)", font=ft, fill=(110, 90, 107))
    for i, f in enumerate(items):
        cx, cy = (i % COLS) * CW, 70 + (i // COLS) * CH
        d.rounded_rectangle([cx + 6, cy + 6, cx + CW - 6, cy + CH - 6], 14, fill=(244, 238, 246), outline=(225, 214, 230))
        rots = [r for r in range(4) if f["rotations"] >> r & 1]
        seen, uniq = set(), []
        for r in rots:
            fr = tuple(m["sprites"][f["sprite"]]["frames"][str(r)])
            if fr not in seen: seen.add(fr); uniq.append(r)
        slot = (CW - 20) // 4
        for k, r in enumerate(uniq[:4]):
            im, anc = frame(m, atl, f["sprite"], str(r))
            sc = min(1.0, (slot - 6) / im.width, 200 / im.height)
            if sc < 1: im = im.resize((round(im.width * sc), round(im.height * sc)), Image.LANCZOS)
            sheet.alpha_composite(im, (cx + 10 + k * slot + (slot - im.width) // 2, cy + 225 - im.height))
            d.text((cx + 10 + k * slot + slot // 2 - 8, cy + 230), f"r{r}", font=f12, fill=(150, 130, 150))
        d.text((cx + 16, cy + 250), f"{f['nameVi']}", font=fb, fill=(90, 70, 88))
        meta = f"{f['id']} · {f['category']} · {f['footprint'][0]}×{f['footprint'][1]} · {f['price']} xu"
        extra = " · ".join(x for x in [f['interaction'] or "", f['layer'] if f['layer'] != "FLOOR" else "", "đi qua được" if f['walkable'] else ""] if x)
        d.text((cx + 16, cy + 272), meta + (f" · {extra}" if extra else ""), font=f12, fill=(130, 110, 128))
    # styles: one mini room per house
    y0 = 70 + rows * CH + 10
    d.text((20, y0), "Sàn + giấy dán tường mặc định cho 5 loại nhà", font=ft, fill=(110, 90, 107))
    x = 20
    for h in m["houses"]:
        im, _ = cr.room(a.styles, h["defaultFloorStyleId"], h["defaultWallStyleId"], 4, 4)
        sheet.alpha_composite(im, (x, y0 + 60)); d.text((x + 20, y0 + 60 + im.height + 6), f"{h['nameVi']} ({h['id']})", font=fb, fill=(90, 70, 88))
        x += im.width + 20
    sheet.convert("RGB").save(a.out, optimize=True)
    print("contact sheet ->", a.out, sheet.size)

if __name__ == "__main__":
    main()

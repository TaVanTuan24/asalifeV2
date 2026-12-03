#!/usr/bin/env python3
"""Pack the approved floating-Asa motions into transparent sprite grids.

The six schedule motions and the drag set (held loop + landing per outfit) were
drawn and approved as GIF previews on an opaque black background. This keeps every pixel of that art and only removes the black:

* background = pure-black pixels (max channel <= 8) connected to the image
  border, plus enclosed pure-black pockets of at least 20 px (gaps between
  hair strands). Smaller pure-black specks are outline ink and stay opaque.
* the matte is hard at source size, except near-black edge pixels within
  2 px of the background, which get alpha from brightness (no grey rim); then each frame is scaled once with
  premultiplied Lanczos into a cell no larger than 384x448 (bottom-centred).
* the standing motions (morning, evening) and every drag clip share one scale,
  the largest that fits the tallest drag frame, so picking Asa up and setting
  her down does not change her size. The drag GIFs share one crop that only
  removes background rows/columns, so the collar lift point stays put and the
  landed feet sit on the same baseline as the standing schedule motions.
* pixels that never change during a motion use frame 0's matte in every
  frame, so the matte cannot flicker on still parts;
* identical GIF frames share one cell; the play order and each frame's own
  duration go into the manifest timeline. Typing keeps every third approved
  cell and groups the three 40 ms holds into one 120 ms hold. The landings
  hold their final pose for 300 ms. Nothing is blended between frames.

Usage: scripts/build_float_motions.py --source /path/to/approved/gifs
"""

from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path

import cv2
import numpy as np
from PIL import Image, ImageSequence

ROOT = Path(__file__).resolve().parents[1]
PACK = ROOT / "art" / "asalife_assets_v3"
MANIFEST = PACK / "manifest.json"

CELL_W = 384
CELL_H = 448
COLUMNS = 8
BLACK_MAX = 8
POCKET_MIN_PX = 20
EDGE_MAX = 40

# animation id -> (approved GIF, loops, schedule use)
MOTIONS = {
    "chibi_pajama_sleepy": ("sleepy_v10.gif", True, "Sáng: đồ ngủ, ngáp rồi che miệng bằng tay phải."),
    "chibi_office_typing": ("typing_v8.gif", True, "Làm việc/học/họp: vest đen, kính, gõ phím."),
    "chibi_office_eating": ("eating_v8.gif", True, "Trưa: ăn hộp cơm."),
    "chibi_office_nap": ("nap_v4.gif", True, "Trưa: gục bàn ngủ."),
    "chibi_default_drinking": ("evening_v7.gif", True, "Tối: nâng cốc uống."),
    "chibi_pajama_sleeping": ("sleeping_v2.gif", True, "Đêm: ôm gối ngủ."),
    "chibi_pajama_drag": ("drag_pajama_v4.gif", True, "Đang bị kéo: xách cổ áo, đồ ngủ."),
    "chibi_pajama_land": ("drag_pajama_land_v5.gif", False, "Thả ra: đáp xuống một lần, đồ ngủ."),
    "chibi_office_drag": ("drag_office_v3.gif", True, "Đang bị kéo: xách cổ áo, đồ công sở, kính."),
    "chibi_office_land": ("drag_office_land_v3.gif", False, "Thả ra: đáp xuống một lần, đồ công sở."),
    "chibi_default_drag": ("drag_evening_v4.gif", True, "Đang bị kéo: xách cổ áo, đồ thường."),
    "chibi_default_land": ("drag_evening_land_v4.gif", False, "Thả ra: đáp xuống một lần, đồ thường."),
}

DRAG = {name for name in MOTIONS if name.endswith(("_drag", "_land"))}
# One scale for everything that stands, so holding and landing keep Asa's size.
SHARED_SCALE = {"chibi_pajama_sleepy", "chibi_default_drinking", *DRAG}
# (right, bottom) kept from the 362x742 drag canvas; the cut is background only.
DRAG_CROP = (349, 732)
GLASSES_BAKED = {"chibi_office_typing", "chibi_office_drag", "chibi_office_land"}


def background_mask(rgb: np.ndarray) -> np.ndarray:
    black = (rgb.max(axis=2) <= BLACK_MAX).astype(np.uint8)
    count, labels, stats, _ = cv2.connectedComponentsWithStats(black, connectivity=4)
    edge = np.concatenate([labels[0], labels[-1], labels[:, 0], labels[:, -1]])
    keep = np.zeros(count, dtype=bool)
    keep[np.unique(edge)] = True
    keep |= stats[:, cv2.CC_STAT_AREA] >= POCKET_MIN_PX
    keep[0] = False
    return keep[labels]


def read_gif(path: Path) -> tuple[list[np.ndarray], list[int]]:
    image = Image.open(path)
    frames, durations = [], []
    for frame in ImageSequence.Iterator(image):
        frames.append(np.array(frame.convert("RGB")))
        durations.append(int(frame.info["duration"]))
    return frames, durations


def edge_alpha(rgb: np.ndarray, background: np.ndarray) -> np.ndarray:
    """Hard matte, except near-black anti-aliasing within 2 px of the background.

    Those pixels were the art's edge blended onto black, so they get alpha from
    their brightness (dark ink, partly transparent) instead of a dotted grey rim.
    """
    alpha = np.where(background, 0.0, 1.0)
    ring = cv2.dilate(background.astype(np.uint8), np.ones((5, 5), np.uint8)).astype(bool) & ~background
    peak = rgb.max(axis=2).astype(np.float32)
    soft = ring & (peak <= EDGE_MAX)
    alpha[soft] = np.clip((peak[soft] - BLACK_MAX) / (EDGE_MAX - BLACK_MAX), 0.0, 1.0)
    return alpha


def to_cell(rgb: np.ndarray, size: tuple[int, int], static: np.ndarray, base_background: np.ndarray) -> np.ndarray:
    background = background_mask(rgb)
    # Pixels that never change in the motion keep one matte, so no pocket flickers.
    background = np.where(static, base_background, background)
    alpha = edge_alpha(rgb, background)
    colour = rgb.astype(np.float32)
    # Un-premultiply from black so soft edge pixels keep their ink colour.
    colour = np.where(alpha[..., None] > 0, colour / np.maximum(alpha[..., None], 1e-3), 0.0)
    colour = np.clip(colour, 0, 255)
    rgba = np.dstack([colour, alpha * 255.0]).round().astype(np.uint8)
    rgba[rgba[:, :, 3] == 0, :3] = 0
    scaled = Image.fromarray(rgba, "RGBA").convert("RGBa").resize(size, Image.Resampling.LANCZOS).convert("RGBA")
    out = np.array(scaled)
    out[out[:, :, 3] < 4] = 0
    return out


def load(name: str, gif: Path) -> tuple[list[np.ndarray], list[int]]:
    frames, durations = read_gif(gif)
    if name in DRAG:
        right, bottom = DRAG_CROP
        for frame in frames:
            cut = np.ones(frame.shape[:2], dtype=bool)
            cut[:bottom, :right] = False
            if not background_mask(frame)[cut].all():
                raise SystemExit(f"{gif.name}: drag crop would cut art")
        frames = [frame[:bottom, :right].copy() for frame in frames]
    expected_cells = 72 if name == "chibi_office_typing" else 4 if name.endswith("_land") else None
    if expected_cells is not None:
        unique_frames = {hashlib.sha256(frame.tobytes()).digest() for frame in frames}
        if len(frames) != expected_cells or len(unique_frames) != expected_cells:
            raise SystemExit(f"{gif.name}: expected {expected_cells} distinct frames")
        if name == "chibi_office_typing" and durations != [40] * expected_cells:
            raise SystemExit(f"{gif.name}: expected 40 ms typing frames")
    return frames, durations


def fit(frames: list[np.ndarray]) -> float:
    height, width = frames[0].shape[:2]
    return min(CELL_W / width, CELL_H / height)


def build(name: str, gif: Path, frames: list[np.ndarray], durations: list[int], scale: float, loop: bool) -> dict:
    stack = np.stack(frames)
    static = (stack == stack[0]).all(axis=(0, 3))
    base_background = background_mask(frames[0])
    height, width = frames[0].shape[:2]
    size = (min(CELL_W, round(width * scale)), min(CELL_H, round(height * scale)))
    cells: list[np.ndarray] = []
    sources: list[np.ndarray] = []
    timeline = []
    for frame, duration in zip(frames, durations):
        for index, seen in enumerate(sources):
            if np.array_equal(seen, frame):
                break
        else:
            sources.append(frame)
            cells.append(to_cell(frame, size, static, base_background))
            index = len(cells) - 1
        timeline.append([index, duration])
    if name == "chibi_office_typing":
        cells = cells[::3]
        timeline = [[i, 120] for i in range(len(cells))]
    elif name.endswith("_land"):
        timeline = [[0, 140], [1, 100], [2, 200], [3, 300]]
    total_ms = sum(ms for _, ms in timeline)
    columns = min(COLUMNS, len(cells))
    rows = (len(cells) + columns - 1) // columns
    sheet = np.zeros((rows * size[1], columns * size[0], 4), dtype=np.uint8)
    for index, cell in enumerate(cells):
        row, col = divmod(index, columns)
        sheet[row * size[1] : (row + 1) * size[1], col * size[0] : (col + 1) * size[0]] = cell
    stem = f"{name}_{len(cells)}f_384"
    master = PACK / "master" / "anim" / f"{stem}.png"
    webp = PACK / "webp" / "anim" / f"{stem}.webp"
    master.parent.mkdir(parents=True, exist_ok=True)
    webp.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(sheet).save(master, optimize=True)
    Image.fromarray(sheet).save(webp, "WEBP", lossless=True, quality=100, method=6, exact=False)
    print(f"{name}: {len(frames)} gif frames -> {len(cells)} cells {size[0]}x{size[1]}, "
          f"grid {columns}x{rows}, {'loop' if loop else 'once'} {total_ms} ms, scale {scale:.4f}, "
          f"webp {webp.stat().st_size} B")
    return {
        "file": f"master/anim/{stem}.png",
        "webp": f"webp/anim/{stem}.webp",
        "frames": len(cells),
        "frame_size": [size[0], size[1]],
        "grid_columns": columns,
        "fps_suggest": 10,
        "loop": loop,
        "feet_baseline_y": size[1],
        "scale_from_source": round(scale, 6),
        "timeline_ms": timeline,
        "loop_ms": total_ms,
        "floating_bubble_only": True,
        "baked_accessories": {"glasses": name in GLASSES_BAKED, "beret": False},
        "accessory_anchors_per_frame": [{"glasses_visible": False} for _ in cells],
        "source": f"Approved preview {gif.name} (sha256 {hashlib.sha256(gif.read_bytes()).hexdigest()}), "
                  "black background keyed to alpha, one Lanczos scale into a 384x448 cell.",
        "note": MOTIONS[name][2],
    }


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--source", type=Path, required=True)
    args = parser.parse_args()
    manifest = json.loads(MANIFEST.read_text(encoding="utf-8"))
    animations = manifest["animations"]
    loaded = {name: load(name, args.source / gif) for name, (gif, _loop, _note) in MOTIONS.items()}
    shared = min(fit(loaded[name][0]) for name in SHARED_SCALE)
    old_typing = animations.get("chibi_office_typing", {})
    indexed_typing = {old_typing.get("file"), old_typing.get("webp")}
    for stale in [k for k in animations if k.removesuffix("_beret") in MOTIONS]:
        old = animations.pop(stale)
        for key in ("file", "webp"):
            path = PACK / old[key]
            if path.exists():
                path.unlink()
        overlay = old.get("accessory_overlays", {}).get("glasses")
        if overlay:
            for path in (PACK / overlay, PACK / "webp" / "accessories" / (Path(overlay).stem + ".webp")):
                if path.exists():
                    path.unlink()
    for name, (gif, loop, _note) in MOTIONS.items():
        frames, durations = loaded[name]
        scale = shared if name in SHARED_SCALE else fit(frames)
        animations[name] = build(name, args.source / gif, frames, durations, scale, loop)
    typing = animations["chibi_office_typing"]
    files = [entry for entry in manifest["files"] if entry["path"] not in indexed_typing]
    width, height = typing["frame_size"]
    columns = typing["grid_columns"]
    rows = (typing["frames"] + columns - 1) // columns
    for key in ("file", "webp"):
        path = typing[key]
        entry = {
            "path": path,
            "bytes": (PACK / path).stat().st_size,
            "size": [columns * width, rows * height],
            "origin": "Repacked from the approved 72-frame typing motion",
        }
        insert_at = next((i for i, item in enumerate(files) if item["path"] > path), len(files))
        files.insert(insert_at, entry)
    manifest["files"] = files
    MANIFEST.write_text(json.dumps(manifest, indent=1, ensure_ascii=False), encoding="utf-8")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

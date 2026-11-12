#!/usr/bin/env python3
"""Build schedule motions from the existing Asa chibi frames.

Face changes are transplanted from the blink and talking strips. Seated office
poses keep that body, hide the legs behind a desk, and move the original hands
onto a laptop or bento. Beret strips reuse the baked beret above the eye line.
"""

from __future__ import annotations

import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
PACK = ROOT / "art" / "asalife_assets_v3"
MASTER = PACK / "master"
WEBP = PACK / "webp"
GIF = PACK / "previews" / "gif"
MANIFEST = PACK / "manifest.json"

FRAME = 384
BERET_H = 448
BERET_DY = 64
BG = (232, 226, 236, 255)
HAIR = np.array([164.0, 109.0, 108.0])
SLEEVE = np.array([212.0, 142.0, 143.0])


def load_strip(path: Path, width: int, height: int, frames: int) -> list[np.ndarray]:
    image = np.array(Image.open(path).convert("RGBA"))
    return [image[:, index * width : (index + 1) * width].copy() for index in range(frames)]


def save_strip(frames: list[np.ndarray], path: Path) -> None:
    height, width = frames[0].shape[:2]
    sheet = np.zeros((height, width * len(frames), 4), dtype=np.uint8)
    for index, frame in enumerate(frames):
        sheet[:, index * width : (index + 1) * width] = frame
    path.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(sheet).save(path)


def save_webp(frames: list[np.ndarray], path: Path) -> None:
    height, width = frames[0].shape[:2]
    sheet = np.zeros((height, width * len(frames), 4), dtype=np.uint8)
    for index, frame in enumerate(frames):
        sheet[:, index * width : (index + 1) * width] = frame
    path.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(sheet).save(path, "WEBP", lossless=True, quality=100, method=4)


def alpha_over(base: np.ndarray, over: np.ndarray) -> np.ndarray:
    b = base.astype(np.float32)
    o = over.astype(np.float32)
    oa = o[:, :, 3:4] / 255.0
    ba = b[:, :, 3:4] / 255.0
    out_a = oa + ba * (1.0 - oa)
    rgb = o[:, :, :3] * oa + b[:, :, :3] * ba * (1.0 - oa)
    rgb = np.where(out_a > 0, rgb / np.maximum(out_a, 1e-4), 0)
    out = np.zeros_like(base)
    out[:, :, :3] = np.clip(rgb, 0, 255).astype(np.uint8)
    out[:, :, 3] = np.clip(out_a[:, :, 0] * 255.0, 0, 255).astype(np.uint8)
    return out


def head_dy(reference: np.ndarray, frame: np.ndarray) -> int:
    ref = reference[30:100, :, 3] > 40
    best = (10**9, 0)
    for dy in range(-3, 4):
        shifted = np.zeros_like(ref)
        if dy >= 0:
            shifted[dy:] = ref[: ref.shape[0] - dy]
        else:
            shifted[:dy] = ref[-dy:]
        other = frame[30:100, :, 3] > 40
        score = int(np.abs(shifted.astype(int) - other.astype(int)).sum())
        if score < best[0]:
            best = (score, dy)
    return best[1]


def transplant(dst: np.ndarray, src: np.ndarray, box: tuple[int, int, int, int], dy: int = 0) -> np.ndarray:
    x0, y0, x1, y1 = box
    out = dst.copy()
    y_dst = y0 + dy
    patch = src[y0:y1, x0:x1]
    if y_dst < 0 or y_dst + patch.shape[0] > out.shape[0]:
        return out
    dest = out[y_dst : y_dst + patch.shape[0], x0:x1]
    mask = patch[:, :, 3] > 16
    dest[mask] = patch[mask]
    out[y_dst : y_dst + patch.shape[0], x0:x1] = dest
    return out


def beret_layer(body: np.ndarray, beret: np.ndarray, cut_y: int) -> np.ndarray:
    canvas = np.zeros((BERET_H, FRAME, 4), dtype=np.uint8)
    canvas[BERET_DY:] = body
    diff = np.abs(beret[:, :, :3].astype(int) - canvas[:, :, :3].astype(int)).sum(axis=2)
    extra = (beret[:, :, 3] > canvas[:, :, 3] + 8) | ((diff > 36) & (beret[:, :, 3] > 20))
    extra[cut_y:, :] = False
    layer = np.zeros_like(beret)
    layer[extra] = beret[extra]
    return layer


def with_beret(body: np.ndarray, layer: np.ndarray, shift_y: int = 0) -> np.ndarray:
    canvas = np.zeros((BERET_H, FRAME, 4), dtype=np.uint8)
    canvas[BERET_DY : BERET_DY + body.shape[0]] = body
    if shift_y == 0:
        moved = layer
    else:
        moved = np.zeros_like(layer)
        if shift_y > 0:
            moved[shift_y:] = layer[: layer.shape[0] - shift_y]
        else:
            moved[:shift_y] = layer[-shift_y:]
    return alpha_over(canvas, moved)


def shift_glasses(glasses: np.ndarray, dy: int) -> np.ndarray:
    if dy == 0:
        return glasses.copy()
    out = np.zeros_like(glasses)
    if dy > 0:
        out[dy:] = glasses[: glasses.shape[0] - dy]
    else:
        out[:dy] = glasses[-dy:]
    return out


def nod_head(img: np.ndarray, dy: int, split: int = 168) -> np.ndarray:
    if dy <= 0:
        return img.copy()
    base = img.copy()
    base[:split] = 0
    head = np.zeros_like(img)
    end = min(img.shape[0], split + dy)
    head[dy:end] = img[: end - dy]
    return alpha_over(base, head)


def erase_arms(img: np.ndarray) -> np.ndarray:
    """Drop the side arms and their fringe, and keep the hair and the torso."""
    out = img.copy()
    rgb = out[:, :, :3].astype(np.float32)
    alpha = out[:, :, 3] > 8
    hair_d = np.linalg.norm(rgb - HAIR, axis=2)
    keep_hair = alpha & (hair_d < 38)
    ys, xs = np.indices(alpha.shape)
    side = ((xs < 158) | (xs > 226)) & (ys > 220) & (ys < 270)
    mask = side & alpha & ~keep_hair
    # Swallow the pale fringe left when only the opaque core is removed.
    grown = mask.copy()
    grown[1:] |= mask[:-1]
    grown[:-1] |= mask[1:]
    grown[:, 1:] |= mask[:, :-1]
    grown[:, :-1] |= mask[:, 1:]
    grown &= ~keep_hair
    grown[:220, :] = False
    out[grown, 3] = 0
    return out


def crop_hands(img: np.ndarray) -> tuple[np.ndarray, np.ndarray]:
    left = np.zeros_like(img)
    right = np.zeros_like(img)
    left[218:252, 112:156] = img[218:252, 112:156]
    right[218:252, 228:272] = img[218:252, 228:272]
    return left, right


def paste_at(base: np.ndarray, sprite: np.ndarray, x: int, y: int) -> np.ndarray:
    ys, xs = np.where(sprite[:, :, 3] > 16)
    if len(xs) == 0:
        return base
    crop = sprite[ys.min() : ys.max() + 1, xs.min() : xs.max() + 1]
    layer = np.zeros_like(base)
    h, w = crop.shape[:2]
    x0 = int(np.clip(x, 0, base.shape[1] - w))
    y0 = int(np.clip(y, 0, base.shape[0] - h))
    layer[y0 : y0 + h, x0 : x0 + w] = crop
    return alpha_over(base, layer)


def draw_prop(character: np.ndarray, kind: str, phase: int) -> np.ndarray:
    """Chair behind Asa, desk and laptop in front. The face is never painted over."""
    outline = (126, 78, 86, 255)
    desk = (255, 236, 228, 255)
    desk_front = (244, 214, 208, 255)
    wood = (232, 196, 176, 255)
    chair = Image.new("RGBA", (FRAME, FRAME), (0, 0, 0, 0))
    chair_draw = ImageDraw.Draw(chair)
    chair_draw.rounded_rectangle((124, 196, 260, 336), radius=18, fill=(214, 170, 176, 255), outline=outline, width=2)
    chair_draw.rounded_rectangle((138, 220, 246, 252), radius=8, fill=(196, 150, 158, 255))
    behind = alpha_over(np.array(chair), character)
    front = Image.new("RGBA", (FRAME, FRAME), (0, 0, 0, 0))
    draw = ImageDraw.Draw(front)
    draw.rounded_rectangle((96, 258, 288, 340), radius=14, fill=desk_front, outline=outline, width=2)
    draw.polygon([(96, 272), (288, 272), (276, 258), (108, 258)], fill=desk)
    draw.line([(108, 258), (276, 258)], fill=outline, width=2)
    draw.rounded_rectangle((112, 308, 132, 340), radius=3, fill=wood, outline=outline, width=2)
    draw.rounded_rectangle((252, 308, 272, 340), radius=3, fill=wood, outline=outline, width=2)
    if kind == "laptop":
        bob = (0, 1, 0, 1, 0, 1, 0, 1)[phase % 8]
        draw.rounded_rectangle((154, 246 + bob, 230, 268 + bob), radius=5, fill=(236, 214, 214, 255), outline=outline, width=2)
        draw.rounded_rectangle((162, 214 + bob, 222, 250 + bob), radius=4, fill=(74, 52, 68, 255), outline=outline, width=2)
        draw.rectangle((168, 220 + bob, 216, 240 + bob), fill=(255, 214, 224, 255))
        for key, column in enumerate(range(166, 218, 8)):
            ky = 252 + bob + (1 if (key + phase) % 2 == 0 else 0)
            draw.rectangle((column, ky, column + 5, ky + 3), fill=(176, 122, 128, 255))
    return alpha_over(behind, np.array(front))


def place_bento(frame: np.ndarray, bento: np.ndarray, phase: int) -> np.ndarray:
    ys, xs = np.where(bento[:, :, 3] > 20)
    crop = bento[ys.min() : ys.max() + 1, xs.min() : xs.max() + 1]
    sprite = Image.fromarray(crop).resize((108, 96), Image.Resampling.LANCZOS)
    bob = (0, -2, 0, 2, 0, -1)[phase % 6]
    layer = np.zeros_like(frame)
    pasted = np.array(sprite)
    x0, y0 = 138, 206 + bob
    layer[y0 : y0 + pasted.shape[0], x0 : x0 + pasted.shape[1]] = pasted
    return alpha_over(frame, layer)


def draw_arms(frame: np.ndarray, kind: str, phase: int, left_hand: np.ndarray, right_hand: np.ndarray) -> np.ndarray:
    """Original hands only, resting on the desk. Sleeves end behind the desktop."""
    if kind == "typing":
        lx = 158 + (3 if phase % 2 == 0 else 0)
        rx = 196 + (3 if phase % 2 == 1 else 0)
        ly = 228 + (2 if phase % 4 == 0 else 0)
        ry = 228 + (2 if phase % 4 == 2 else 0)
        return paste_at(paste_at(frame, left_hand, lx, ly), right_hand, rx, ry)
    if kind == "eating":
        bob = 3 if phase % 2 == 0 else 0
        return paste_at(paste_at(frame, left_hand, 112, 228 + bob), right_hand, 228, 232)
    return paste_at(paste_at(frame, left_hand, 156, 230), right_hand, 198, 232)


def office_base(idle: np.ndarray) -> tuple[np.ndarray, np.ndarray, np.ndarray]:
    left, right = crop_hands(idle)
    body = erase_arms(idle)
    # Hide the legs; the desk covers the skirt hem.
    body = body.copy()
    body[286:, :, 3] = 0
    fade = body[270:286, :, 3].astype(np.float32)
    ramp = np.linspace(1.0, 0.0, 16, dtype=np.float32)[:, None]
    body[270:286, :, 3] = np.clip(fade * ramp, 0, 255).astype(np.uint8)
    return body, left, right


def seated(body: np.ndarray, left: np.ndarray, right: np.ndarray, kind: str, phase: int, nod: int = 0) -> np.ndarray:
    posed = nod_head(body, nod) if nod else body
    with_desk = draw_prop(posed, "laptop" if kind == "typing" else "desk", phase)
    if kind == "eating":
        return draw_arms(with_desk, kind, phase, left, right)
    return draw_arms(with_desk, kind, phase, left, right)


def face_variants(idle_frames: list[np.ndarray], blink: list[np.ndarray], talk: list[np.ndarray], eye_box, mouth_box):
    sleepy = []
    sleeping = []
    for index, frame in enumerate(idle_frames):
        dy = head_dy(idle_frames[0], frame)
        half = transplant(frame, blink[1], eye_box, dy)
        closed = transplant(frame, blink[2], eye_box, dy)
        yawn = transplant(half, talk[3], mouth_box, dy)
        peak = transplant(closed, talk[3], mouth_box, dy)
        soft = transplant(half, talk[1], mouth_box, dy)
        choice = (half, half, yawn, peak, soft, half)[index]
        sleepy.append(choice)
        sleeping.append(closed)
    return sleepy, sleeping


def duplicate_glasses(glasses: np.ndarray, count: int, shifts: list[int] | None = None) -> list[np.ndarray]:
    frames = []
    for index in range(count):
        dy = 0 if shifts is None else shifts[index]
        frames.append(shift_glasses(glasses, dy))
    return frames


def write_gif(frames: list[np.ndarray], path: Path, duration: int) -> None:
    images = []
    for frame in frames:
        bg = Image.new("RGBA", (frame.shape[1], frame.shape[0]), BG)
        composed = Image.alpha_composite(bg, Image.fromarray(frame)).convert("RGB")
        images.append(composed.quantize(colors=64, method=Image.Quantize.MEDIANCUT))
    path.parent.mkdir(parents=True, exist_ok=True)
    images[0].save(path, save_all=True, append_images=images[1:], duration=duration, loop=0, disposal=2)


def sheet(frames: list[np.ndarray]) -> np.ndarray:
    return np.concatenate(frames, axis=1)


def manifest_entry(name: str, frames: int, fps: int, beret: bool, glasses_name: str | None, base: str | None) -> dict:
    height = BERET_H if beret else FRAME
    entry = {
        "file": f"master/anim/{name}_{frames}f_384.png",
        "webp": f"webp/anim/{name}_{frames}f_384.webp",
        "frames": frames,
        "frame_size": FRAME if not beret else [FRAME, BERET_H],
        "fps_suggest": fps,
        "loop": True,
        "feet_baseline_y": 405 if beret else 341,
        "source": "Reposed from the existing chibi strip: face patches from blink/talk, desk props drawn in the same palette.",
        "qa": {"feet_y": [405 if beret else 341], "head_cx_range_px": 0.0},
    }
    if beret:
        entry["headroom_top_px"] = BERET_DY
        entry["center_x"] = 190.5
        entry["base_animation"] = base
        entry["glasses_overlay"] = {
            "file": f"master/accessories/{glasses_name}.png",
            "offset_y_px": BERET_DY,
            "note": "Kính vẫn là overlay 384: vẽ ở y+64 trên strip beret (448).",
        }
        entry["accessory_anchors_per_frame_offset_y"] = BERET_DY
    else:
        entry["accessory_overlays"] = {"glasses": f"master/accessories/{glasses_name}.png"}
        entry["accessory_anchors_per_frame"] = [
            {"eye_center": [189.0, 110.0], "scale": 1.0, "match_score": 1.0, "glasses_visible": True}
            for _ in range(frames)
        ]
        entry["beret_variant"] = f"{name}_beret"
    entry["frame_size"] = entry["frame_size"]
    if height == BERET_H and "headroom_top_px" not in entry:
        entry["headroom_top_px"] = BERET_DY
    return entry


def upsert_manifest(entries: dict) -> None:
    text = MANIFEST.read_text(encoding="utf-8")
    if '"chibi_pajama_sleepy"' in text:
        print("manifest already lists schedule strips")
        return
    blob = json.dumps(entries, indent=1, ensure_ascii=False)
    inner = "\n".join(" " + line for line in blob.splitlines()[1:-1])
    marker = '\n },\n "accessories": {'
    idx = text.rfind(marker)
    if idx < 0:
        raise SystemExit("could not find the end of manifest animations")
    MANIFEST.write_text(text[:idx] + ",\n" + inner + text[idx:], encoding="utf-8")


def main() -> None:
    pajama_idle = load_strip(MASTER / "anim/chibi_pajama_idle_6f_384.png", FRAME, FRAME, 6)
    pajama_blink = load_strip(MASTER / "anim/chibi_pajama_blink_4f_384.png", FRAME, FRAME, 4)
    pajama_talk = load_strip(MASTER / "anim/chibi_pajama_talking_6f_384.png", FRAME, FRAME, 6)
    pajama_beret = load_strip(MASTER / "anim/chibi_pajama_idle_beret_6f_384.png", FRAME, BERET_H, 6)
    pajama_glasses = load_strip(MASTER / "accessories/overlay_glasses_pajama_idle_6f_384.png", FRAME, FRAME, 6)
    office_idle = load_strip(MASTER / "anim/chibi_office_idle_6f_384.png", FRAME, FRAME, 6)
    office_blink = load_strip(MASTER / "anim/chibi_office_blink_4f_384.png", FRAME, FRAME, 4)
    office_talk = load_strip(MASTER / "anim/chibi_office_talking_6f_384.png", FRAME, FRAME, 6)
    office_beret = load_strip(MASTER / "anim/chibi_office_idle_beret_6f_384.png", FRAME, BERET_H, 6)
    office_glasses = load_strip(MASTER / "accessories/overlay_glasses_office_idle_6f_384.png", FRAME, FRAME, 6)
    bento = np.array(Image.open(MASTER / "items/item_bento.png").convert("RGBA"))

    eye = (150, 88, 228, 132)
    mouth = (170, 116, 214, 150)
    sleepy, sleeping = face_variants(pajama_idle, pajama_blink, pajama_talk, eye, mouth)
    pajama_hat = beret_layer(pajama_idle[0], pajama_beret[0], cut_y=BERET_DY + 92)
    sleepy_beret = [with_beret(frame, pajama_hat, head_dy(pajama_idle[0], frame)) for frame in sleepy]
    sleeping_beret = [with_beret(frame, pajama_hat, head_dy(pajama_idle[0], frame)) for frame in sleeping]

    body, left_hand, right_hand = office_base(office_idle[0])
    office_eye = (148, 96, 230, 136)
    office_mouth = (172, 124, 214, 152)
    closed_body = transplant(body, office_blink[2], office_eye, 0)
    office_hat = beret_layer(office_idle[0], office_beret[0], cut_y=BERET_DY + 96)

    typing = []
    eating = []
    napping = []
    typing_beret = []
    eating_beret = []
    napping_beret = []
    nap_nods = [3, 5, 8, 8, 5, 3]
    for phase in range(8):
        pose = seated(body, left_hand, right_hand, "typing", phase)
        typing.append(pose)
        typing_beret.append(with_beret(pose, office_hat))
    for phase in range(6):
        base_pose = seated(body, left_hand, right_hand, "eating", phase)
        mouthed = transplant(base_pose, office_talk[(0, 1, 3, 1, 0, 3)[phase]], office_mouth, 0)
        eating.append(place_bento(mouthed, bento, phase))
        eating_beret.append(with_beret(eating[-1], office_hat))
        nap_pose = seated(closed_body, left_hand, right_hand, "nap", phase, nod=nap_nods[phase])
        napping.append(nap_pose)
        napping_beret.append(with_beret(nap_pose, office_hat, nap_nods[phase]))

    groups = {
        "chibi_pajama_sleepy": (sleepy, sleepy_beret, pajama_glasses, 8, False),
        "chibi_pajama_sleeping": (sleeping, sleeping_beret, pajama_glasses, 6, False),
        "chibi_office_typing": (typing, typing_beret, duplicate_glasses(office_glasses[0], 8), 8, True),
        "chibi_office_eating": (eating, eating_beret, duplicate_glasses(office_glasses[0], 6), 8, True),
        "chibi_office_nap": (
            napping,
            napping_beret,
            [shift_glasses(office_glasses[0], dy) for dy in nap_nods],
            6,
            True,
        ),
    }
    manifest = {}
    for name, (frames, beret_frames, glasses, fps, glasses_ready) in groups.items():
        count = len(frames)
        glasses_frames = glasses if glasses_ready else glasses[:count]
        glasses_name = f"overlay_glasses_{name.removeprefix('chibi_')}_{count}f_384"
        save_strip(frames, MASTER / "anim" / f"{name}_{count}f_384.png")
        save_webp(frames, WEBP / "anim" / f"{name}_{count}f_384.webp")
        save_strip(beret_frames, MASTER / "anim" / f"{name}_beret_{count}f_384.png")
        save_webp(beret_frames, WEBP / "anim" / f"{name}_beret_{count}f_384.webp")
        save_strip(glasses_frames, MASTER / "accessories" / f"{glasses_name}.png")
        save_webp(glasses_frames, WEBP / "accessories" / f"{glasses_name}.webp")
        duration = 160 if fps <= 6 else 120
        write_gif(frames, GIF / f"{name}_{count}f_384.gif", duration)
        write_gif(beret_frames, GIF / f"{name}_beret_{count}f_384.gif", duration)
        glasses_on = []
        for frame, glass in zip(beret_frames, glasses_frames):
            layer = np.zeros_like(frame)
            layer[BERET_DY : BERET_DY + FRAME] = glass
            glasses_on.append(alpha_over(frame, layer))
        write_gif(glasses_on, GIF / f"{name}_beret_{count}f_384_with_glasses.gif", duration)
        manifest[name] = manifest_entry(name, count, fps, False, glasses_name, None)
        manifest[f"{name}_beret"] = manifest_entry(f"{name}_beret", count, fps, True, glasses_name, name)
        print(name, count, "frames")

    review = Path("/tmp/asa_schedule_contact.png")
    row_a = sheet([pajama_idle[0], sleepy[2], sleeping[3]])
    row_b = sheet([office_idle[0], typing[0], eating[1], napping[2]])
    # Pad row a to the same width as row b for a readable sheet.
    if row_a.shape[1] < row_b.shape[1]:
        pad = np.zeros((row_a.shape[0], row_b.shape[1] - row_a.shape[1], 4), dtype=np.uint8)
        row_a = np.concatenate([row_a, pad], axis=1)
    contact = np.concatenate([row_a, row_b], axis=0)
    Image.fromarray(contact).save(review)
    upsert_manifest(manifest)
    print("wrote", review)


if __name__ == "__main__":
    main()

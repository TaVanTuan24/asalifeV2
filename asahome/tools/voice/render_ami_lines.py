#!/usr/bin/env python3
"""Render AsaHome dialogue lines (asa_lines.gd ids) with the offline Ami voice (C4 final, ONNX CPU).

Box / device only. This script holds no voice data: the ONNX pack, the C4 centroid and the
C4 final post-process are read from local paths given on the command line (defaults = the box
layout). Output clips are for listening review; they are NOT bundled into the app or the PCK
until the user approves the audio. Never link-share the centroid or the clips.

  python render_ami_lines.py --ids new_item_1,gift_box_1 --out /workspace/asahome-int-preview/voice_p1

Output per id: <id>_a.wav / <id>_b.wav (48 kHz PCM16, two takes), <id>_a.ogg / <id>_b.ogg
(Vorbis, the format AsaLines.voice_path expects once approved), plus manifest.json.
"""
from __future__ import annotations

import argparse
import hashlib
import importlib.util
import json
import random
import re
import subprocess
import time
from datetime import datetime, timedelta, timezone
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve()
LINES_GD = HERE.parents[2] / "engine" / "asa" / "asa_lines.gd"   # asahome/tools/voice -> asahome/engine
BKK = timezone(timedelta(hours=7))
SR = 48000
DEFAULT_IDS = [
    "new_item_1", "new_item_2", "new_plant_1", "new_light_1", "morning_1", "evening_1", "lamp_on_1",
    "tea_1", "teddy_1", "welcome_back_1", "welcome_back_2", "gift_box_1", "gift_open_1", "gift_open_2",
    "wish_new_1", "wish_done_1", "bond_up_1", "block_done_1", "block_done_2", "streak_1",
]
EXPECT_CENTROID_SHA = "bce180f2524f3d25eef4a1a1bb1b1a6dca48d3677bc92613b442c9c45e0a340e"


def parse_lines(path: Path) -> dict[str, str]:
    rows = re.findall(r'\["([A-Za-z0-9_]+)", "([^"]*)", "([^"]*)"\]', path.read_text(encoding="utf-8"))
    return {rid: vi for rid, vi, _en in rows}


def speakable(text: str) -> str:
    """Prewritten line -> TTS input: drop the playful tilde, ellipsis to a full stop, no %d lines."""
    t = text.replace("~", "").replace("…", ".").strip()
    return re.sub(r"\s+", " ", t)


def sha256(b: bytes) -> str:
    return hashlib.sha256(b).hexdigest()


def load_module(path: Path):
    spec = importlib.util.spec_from_file_location("c4_final_process", path)
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--onnx-dir", default="/workspace/app_offline_pack_v1/raw/v3/onnx_update")
    ap.add_argument("--codec-dir", default="/workspace/app_offline_pack_v1/raw/codec")
    ap.add_argument("--centroid", default="/workspace/c4_cpu/c4_centroid.npy")
    ap.add_argument("--process", default="/cursor/stores/store-8aeb5af5-c9b4-4869-8b29-42f71e6bee87/ami_tts/c4_final_v1/FINAL/c4_final_process.py")
    ap.add_argument("--lines", default=str(LINES_GD))
    ap.add_argument("--ids", default=",".join(DEFAULT_IDS))
    ap.add_argument("--takes", type=int, default=2)
    ap.add_argument("--out", default="/workspace/asahome-int-preview/voice_p1")
    args = ap.parse_args()

    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    lines = parse_lines(Path(args.lines))
    ids = [i.strip() for i in args.ids.split(",") if i.strip()]
    missing = [i for i in ids if i not in lines]
    if missing:
        raise SystemExit(f"unknown line ids: {missing}")
    if any("%" in lines[i] for i in ids):
        raise SystemExit("lines with a %d count need per-number clips; pick fixed lines")

    emb = np.asarray(np.load(args.centroid), dtype=np.float32).reshape(-1)
    centroid_ok = sha256(emb.tobytes()) == EXPECT_CENTROID_SHA
    if emb.shape != (192,) or not centroid_ok:
        raise SystemExit("centroid is not the approved C4 final voice")
    proc = load_module(Path(args.process))

    from vieneu import Vieneu
    from vieneu._v3_turbo_engine.onnx_runtime_lite import OnnxV3LiteEngine

    orig = OnnxV3LiteEngine.__init__

    def patched(self, *a, **kw):
        kw["codec_dir"] = args.codec_dir
        return orig(self, *a, **kw)

    OnnxV3LiteEngine.__init__ = patched
    t0 = time.perf_counter()
    tts = Vieneu(mode="v3turbo", backend="onnx", device="cpu", dtype="float32", backbone_repo=args.onnx_dir,
                 onnx_dir=args.onnx_dir, precision="fp32", threads=4)
    load_s = time.perf_counter() - t0
    voice = {"speaker_emb": emb, "codes": None}
    items = []
    for rid in ids:
        text = speakable(lines[rid])
        for k in range(args.takes):
            take = "abcdefgh"[k] if k < 8 else str(k)
            seed = int(sha256(f"{rid}:{take}".encode())[:8], 16)
            random.seed(seed)
            np.random.seed(seed % (2**32))
            t1 = time.perf_counter()
            wav = tts.infer(text, voice=voice, apply_watermark=False, temperature=0.8, top_k=25, top_p=0.95,
                            max_new_frames=300, repetition_penalty=1.2, repetition_window=64, max_chars=256)
            infer_s = time.perf_counter() - t1
            y, info = proc.process(np.asarray(wav, dtype=np.float32).reshape(-1), SR)
            y = np.asarray(y, dtype=np.float32).reshape(-1)
            wav_path = out / f"{rid}_{take}.wav"
            proc.write_pcm16(wav_path, y, SR)
            ogg_path = out / f"{rid}_{take}.ogg"
            subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", str(wav_path), "-c:a", "libvorbis", "-q:a", "5", str(ogg_path)], check=True)
            items.append({
                "id": rid, "take": take, "text": lines[rid], "tts_text": text, "seed": seed,
                "dur_s": round(len(y) / SR, 3), "infer_s": round(infer_s, 3),
                "peak_dbfs": round(20 * np.log10(max(1e-9, float(np.max(np.abs(y))))), 2),
                "wav": wav_path.name, "ogg": ogg_path.name,
                "wav_sha256": sha256(wav_path.read_bytes()), "ogg_sha256": sha256(ogg_path.read_bytes()),
            })
            print(f"{rid}_{take}: {items[-1]['dur_s']}s ({infer_s:.1f}s) {text}", flush=True)
    manifest = {
        "created_at": datetime.now(BKK).isoformat(timespec="seconds"), "timezone": "Asia/Bangkok",
        "voice": "Ami C4 final (centroid sha matches the approved C4 final), ONNX CPU, watermark off",
        "process": "c4_final_process", "load_s": round(load_s, 2), "status": "REVIEW_ONLY_NOT_BUNDLED",
        "note": "Pick take a or b per line; approved clips get copied to asahome/engine/voice/<id>.ogg in a later commit.",
        "items": items,
    }
    (out / "manifest.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=2), encoding="utf-8")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

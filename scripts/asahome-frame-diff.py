#!/usr/bin/env python3
"""Review round N UX P2 8: the movie frame-diff rule. Every frame's mean absolute luma change
(0-255, on a 240x108 downscale) vs the frame before; a jump > LIMIT (5) must sit next to a scene
change the capture itself made (a "CUT <frame>" line in its log, +-WINDOW frames). Prints the
jumps outside those windows and exits 1 when there are any.
Usage: asahome-frame-diff.py <movie.mp4> <capture log> [--limit=5] [--window=12] [--json=out.json]"""
import json, subprocess, sys
import numpy as np

def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    opts = dict(a[2:].split("=", 1) for a in sys.argv[1:] if a.startswith("--") and "=" in a)
    mp4, log = args[0], args[1]
    limit, window = float(opts.get("limit", 5)), int(opts.get("window", 12))
    w, h = 240, 108
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", mp4, "-vf", f"scale={w}:{h},format=gray", "-f", "rawvideo", "-"],
                         check=True, capture_output=True).stdout
    n = len(raw) // (w * h)
    cuts = []
    first = None
    for line in open(log, errors="replace"):
        if line.startswith("CUT "):
            cuts.append(int(line.split()[1]))
    # the movie's frame 0 is the first drawn frame of the run: CUT frames are frames_drawn
    base = 0
    fr = np.frombuffer(raw[:n * w * h], dtype=np.uint8).reshape(n, h, w).astype(np.int16)
    d = np.abs(fr[1:] - fr[:-1]).mean(axis=(1, 2))
    diffs = [(i + 1, float(v)) for i, v in enumerate(d)]
    jumps = [(i, d) for i, d in diffs if d > limit]
    outside = [(i, round(d, 2)) for i, d in jumps if not any(abs(i - (c - base)) <= window for c in cuts)]
    res = {"frames": n, "limit": limit, "window": window, "cuts": len(cuts), "jumps": len(jumps),
           "outside_cuts": outside[:200], "outside_count": len(outside),
           "max": round(max((d for _, d in diffs), default=0.0), 2)}
    print("FRAME_DIFF frames=%d jumps>%.0f=%d outside_cuts=%d max=%.2f" % (n, limit, len(jumps), len(outside), res["max"]))
    for i, d in outside[:40]:
        print("  JUMP frame %d diff %.2f" % (i, d))
    if "json" in opts:
        json.dump(res, open(opts["json"], "w"), indent=1)
    sys.exit(1 if outside else 0)

main()

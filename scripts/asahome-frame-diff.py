#!/usr/bin/env python3
"""Review round N UX P2 8: the movie frame-diff rule. Every frame's mean absolute luma change
(0-255, on a 240x108 downscale) vs the frame before; a jump > LIMIT (5) must sit next to a scene
change the capture itself made (a "CUT <frame>" line in its log, +-WINDOW frames). Prints the
jumps outside those windows and exits 1 when there are more than --max-outside (default 0).
Round O: PANEL / TRANSITION lines are exempt too (logged, counted apart); with --trimmed the movie
starts at the log's READY frame (the blank boot frames were cut by the encoder).
Usage: asahome-frame-diff.py <movie.mp4> <capture log> [--limit=5] [--window=12] [--max-outside=0] [--json=out.json] [--trimmed]"""
import json, statistics, subprocess, sys
import numpy as np

MARK_GAP = 9   # camera_motion marks are logged every 8 frames: a run is marks no more than this far apart

def motion_runs(marks, gap=MARK_GAP, min_marks=2):
    """Review round S tech 4: runs of consecutive camera_motion marks. A run needs >= [min_marks] marks (a lone mark is a
    camera nudge, not sustained motion), and covers its first..last mark. Returns [(first, last), ...] (frame indexes)."""
    runs, cur = [], []
    for m in sorted(marks):
        if cur and m - cur[-1] > gap:
            if len(cur) >= min_marks:
                runs.append((cur[0], cur[-1]))
            cur = []
        cur.append(m)
    if len(cur) >= min_marks:
        runs.append((cur[0], cur[-1]))
    return runs

def motion_explains(i, diffs, runs, base=0, mwin=5, neigh=3, ratio=1.5, slack=1.0, cap=25.0):
    """A jump at frame [i] is explained by camera motion only when (a) it lies inside a run of >= 2 consecutive marks
    (+- [mwin] frames) and (b) it is continuous with its neighbours: not above [cap], and no more than [ratio] x the median
    of the [neigh] frames either side (+ [slack]). A cut or a card pop inside a pan is a spike, so it stays unexplained."""
    if not any(a - base - mwin <= i <= b - base + mwin for a, b in runs):
        return False
    d = diffs.get(i)
    if d is None or d > cap:
        return False
    around = [diffs[j] for j in range(i - neigh, i + neigh + 1) if j != i and j in diffs]
    if not around:
        return False
    return d <= ratio * statistics.median(around) + slack

def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    opts = dict(a[2:].split("=", 1) for a in sys.argv[1:] if a.startswith("--") and "=" in a)
    mp4, log = args[0], args[1]
    limit, window = float(opts.get("limit", 5)), int(opts.get("window", 12))
    w, h = 240, 108
    # review round P UX P1 4: -fps_mode passthrough: one decoded frame per coded frame. The default
    # (cfr for rawvideo) duplicated 156 frames where the timestamps had gaps (8943 analysed vs 8787 in
    # the mp4), so every index after the first gap pointed past its CUT / PANEL line.
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", mp4, "-fps_mode", "passthrough", "-vf", f"scale={w}:{h},format=gray", "-f", "rawvideo", "-"],
                         check=True, capture_output=True).stdout
    n = len(raw) // (w * h)
    coded = subprocess.run(["ffprobe", "-v", "error", "-select_streams", "v:0", "-show_entries", "stream=nb_frames", "-of", "csv=p=0", mp4],
                           capture_output=True, text=True).stdout.strip()
    if coded.isdigit() and int(coded) != n:
        print("FRAME_DIFF_MISMATCH decoded=%d coded=%s" % (n, coded))
    cuts = []
    first = None
    panels, transitions = [], []
    motion = []   # review round R tech 2: "camera_motion" marks (logged every 8 frames while the view moves smoothly)
    base = 0
    for line in open(log, errors="replace"):
        parts = line.split()
        if len(parts) < 2 or not parts[1].lstrip("-").isdigit():
            continue
        if parts[0] == "CUT":
            cuts.append(int(parts[1]))
        elif parts[0] == "PANEL":       # round O: a card / panel opening or closing (UiFade)
            panels.append(int(parts[1]))
        elif parts[0] == "TRANSITION" and len(parts) > 2 and parts[2] == "camera_motion":
            motion.append(int(parts[1]))   # sustained motion: a narrow window (MOTION_WINDOW), never the wide one
        elif parts[0] == "TRANSITION":  # round O: a camera move the capture made
            transitions.append(int(parts[1]))
        elif parts[0] == "READY" and "--trimmed" in sys.argv:
            base = int(parts[1])        # the encoder dropped the frames before the first room frame
    exempt = cuts + panels + transitions
    mwin = int(opts.get("motion-window", 5))   # half the 8-frame mark spacing + 1: motion marks cover only the motion itself
    fr = np.frombuffer(raw[:n * w * h], dtype=np.uint8).reshape(n, h, w).astype(np.int16)
    d = np.abs(fr[1:] - fr[:-1]).mean(axis=(1, 2))
    diffs = [(i + 1, float(v)) for i, v in enumerate(d)]
    jumps = [(i, d) for i, d in diffs if d > limit]
    runs = motion_runs(motion)
    dmap = dict(diffs)
    in_motion = lambda i: motion_explains(i, dmap, runs, base, mwin, cap=float(opts.get("motion-max", 25)))
    outside = [(i, round(d, 2)) for i, d in jumps if not any(abs(i - (c - base)) <= window for c in exempt) and not in_motion(i)]
    motion_jumps = [i for i, d in jumps if in_motion(i) and not any(abs(i - (c - base)) <= window for c in exempt)]
    by = lambda xs: sum(1 for i, _ in jumps if any(abs(i - (c - base)) <= window for c in xs))
    res = {"frames": n, "coded_frames": int(coded) if coded.isdigit() else -1, "limit": limit, "window": window, "cuts": len(cuts), "panels": len(panels), "transitions": len(transitions),
           "jumps_at_cuts": by(cuts), "jumps_at_panels": by(panels), "jumps_at_transitions": by(transitions), "base": base,
           "first_frame_luma": round(float(fr[0].mean()), 1) if n else 0.0, "jumps": len(jumps), "motion_marks": len(motion), "jumps_in_motion_only": len(motion_jumps),
           "outside_cuts": outside[:200], "outside_count": len(outside),
           "max": round(max((d for _, d in diffs), default=0.0), 2)}
    print("FRAME_DIFF frames=%d jumps>%.0f=%d outside_cuts=%d max=%.2f (sustained camera motion only: %d frames, %d marks)" % (n, limit, len(jumps), len(outside), res["max"], len(motion_jumps), len(motion)))
    for i, d in outside[:40]:
        print("  JUMP frame %d diff %.2f" % (i, d))
    if "json" in opts:
        json.dump(res, open(opts["json"], "w"), indent=1)
    cap = int(opts.get("max-outside", 0))
    sys.exit(1 if len(outside) > cap else 0)

if __name__ == "__main__":
    main()

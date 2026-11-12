"""Numeric QA for the Asa v10 motions.

Checks: valid JSON and Meta counts, strictly increasing times, no NaN/inf, every curve inside the
parameter range and the v10 motion limits, reactions start and end exactly at defaults, idle loops
close (value and slope), tip-after-root lag of the back hair, all 11x11 clip transitions leave no
stale parameter (every clip drives the same parameter set, reactions end at defaults).

Usage: python validate-motion-v10.py <motions_dir> [report.txt]
Exit code 1 on any failure.
"""
import glob
import importlib.util
import json
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location("build", os.path.join(HERE, "build-motion-v10.py"))
build = importlib.util.module_from_spec(spec)
spec.loader.exec_module(build)


def frames(seg):
    pts = [(seg[0], seg[1])]
    i = 2
    while i < len(seg):
        assert seg[i] == 0, "v10 motions are linear-only"
        pts.append((seg[i + 1], seg[i + 2]))
        i += 3
    return pts


def lag_seconds(a, b, fps, max_lag=0.6):
    """Lag (s) of b behind a that maximises correlation."""
    best, best_k = -1e18, 0
    n = len(a)
    for k in range(0, int(max_lag * fps) + 1):
        s = sum(a[i] * b[i + k] for i in range(n - k))
        if s > best:
            best, best_k = s, k
    return best_k / fps


def main(motion_dir, report=None):
    lines, errors = [], []
    clips = {}
    for path in sorted(glob.glob(os.path.join(motion_dir, "*.motion3.json"))):
        name = os.path.basename(path).replace(".motion3.json", "")
        with open(path, encoding="utf-8") as f:
            d = json.load(f)
        m = d["Meta"]
        curves = {c["Id"]: frames(c["Segments"]) for c in d["Curves"]}
        clips[name] = (m, curves)
        segs = sum(len(p) - 1 for p in curves.values())
        pts = sum(len(p) for p in curves.values())
        if m["CurveCount"] != len(curves) or m["TotalSegmentCount"] != segs or m["TotalPointCount"] != pts:
            errors.append("%s: Meta counts wrong" % name)
        for pid, p in curves.items():
            lo, dflt, hi = build.PARAMS[pid]
            llo, lhi = build.LIMITS.get(pid, (lo, hi))
            if pid in ("ParamArmL", "ParamArmR") and name not in ("wave", "greeting"):
                llo, lhi = -build.ARM_SWAY, build.ARM_SWAY
            ts = [t for t, _ in p]
            vs = [v for _, v in p]
            if any(b <= a for a, b in zip(ts, ts[1:])):
                errors.append("%s %s: times not increasing" % (name, pid))
            if abs(ts[0]) > 1e-9 or abs(ts[-1] - m["Duration"]) > 1e-6:
                errors.append("%s %s: curve does not span 0..Duration" % (name, pid))
            if any(math.isnan(v) or math.isinf(v) for v in vs):
                errors.append("%s %s: NaN/inf" % (name, pid))
            if min(vs) < max(lo, llo) - 1e-6 or max(vs) > min(hi, lhi) + 1e-6:
                errors.append("%s %s: out of range [%g,%g]: %g..%g" % (name, pid, max(lo, llo), min(hi, lhi), min(vs), max(vs)))
            if not m["Loop"]:
                if abs(vs[0] - dflt) > 1e-6 or abs(vs[-1] - dflt) > 1e-6:
                    errors.append("%s %s: endpoints not neutral (%g, %g)" % (name, pid, vs[0], vs[-1]))
            else:
                if abs(vs[0] - vs[-1]) > 1e-6:
                    errors.append("%s %s: loop seam value %g vs %g" % (name, pid, vs[0], vs[-1]))
                if len(vs) > 3:
                    s0 = vs[1] - vs[0]
                    s1 = vs[-1] - vs[-2]
                    span = (max(vs) - min(vs)) or 1
                    if abs(s0 - s1) / span > 0.08:
                        errors.append("%s %s: loop seam slope jump %.4f vs %.4f" % (name, pid, s0, s1))
        def amp(pid):
            vs = [v for _, v in curves[pid]]
            return max(abs(v - build.PARAMS[pid][1]) for v in vs)
        hb = [v for _, v in curves["ParamHairBackL"]]
        ht = [v for _, v in curves["ParamHairBackTipL"]]
        lag = lag_seconds(hb, ht, m["Fps"])
        lines.append("%-9s %5.2fs loop=%-5s yaw=%5.2f nod=%5.2f tilt=%5.2f bodyX=%4.2f bodyZ=%4.2f ws=%4.2f knee=%4.2f "
                     "wristL=%4.2f hairBackL=%4.2f tipL=%4.2f tipLag=%.2fs" % (
                         name, m["Duration"], m["Loop"], amp("ParamAngleX"), amp("ParamAngleY"), amp("ParamAngleZ"),
                         amp("ParamBodyAngleX"), amp("ParamBodyAngleZ"), amp("ParamWeightShift"), amp("ParamFreeKnee"),
                         amp("ParamWristL"), amp("ParamHairBackL"), amp("ParamHairBackTipL"), lag))
        if name != "blink" and amp("ParamHairBackL") > 0.05 and not (0.15 <= lag <= 0.4):
            errors.append("%s: hair tip lag %.2fs outside 0.2-0.35 s (+-0.05)" % (name, lag))

    # Transitions: identical parameter sets, reactions end at defaults.
    ids = None
    pairs = 0
    for a, (ma, ca) in clips.items():
        for b, (mb, cb) in clips.items():
            pairs += 1
            if set(ca) != set(cb):
                errors.append("transition %s->%s: parameter sets differ" % (a, b))
        ids = ids or set(ca)
    lines.append("transitions checked: %d ordered pairs, %d parameters each" % (pairs, len(ids or [])))
    if len(clips) != 11:
        errors.append("expected 11 clips, found %d" % len(clips))
    lines.append("RESULT: %s (%d errors)" % ("PASS" if not errors else "FAIL", len(errors)))
    out = "\n".join(lines + errors)
    print(out)
    if report:
        with open(report, "w", encoding="utf-8") as f:
            f.write(out + "\n")
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main(*sys.argv[1:]))

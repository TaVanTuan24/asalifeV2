"""Asa v10 physics: v8's five groups unchanged + two 3-vertex chains for the back hair.

Each chain reads ParamAngleX (X), ParamAngleZ (Angle) and lightly ParamBodyAngleX (X), using the same
normalisation as the existing hair groups, and writes ParamHairBack{L,R} (vertex 1) and
ParamHairBackTip{L,R} (vertex 2). L and R differ slightly so they do not swing in lockstep.

A Python port of the Cubism Native Framework physics update (CubismPhysics::Evaluate) checks the
result: 10 s of each idle with physics applied must stay within +-0.8, settle after a step input,
and add no jitter during the blink clip.

Usage: python build-physics-v10.py <v8_physics.json> <out_physics.json> <motions_dir> [report.txt]
"""
import copy
import importlib.util
import json
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
_spec = importlib.util.spec_from_file_location("motion3_eval", os.path.join(HERE, "motion3_eval.py"))
m3 = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(m3)

RANGES = {"ParamAngleX": (-30, 0, 30), "ParamAngleY": (-30, 0, 30), "ParamAngleZ": (-30, 0, 30),
          "ParamBodyAngleX": (-10, 0, 10), "ParamBodyAngleY": (-10, 0, 10)}
OUT_RANGE = (-1.0, 1.0)
NORM = {"Position": {"Minimum": -10, "Default": 0, "Maximum": 10},
        "Angle": {"Minimum": -10, "Default": 0, "Maximum": 10}}

# Tuned with the simulator below. The plan's starting scale (0.06-0.11) produced < 0.01 of output
# (Angle outputs are radians), so scale was raised until the physics-only swing reaches ~0.3-0.5 on a
# head turn. Weight 30 keeps the authored motion curves dominant and adds physics on top.
CHAINS = {
    "L": {"root_scale": 4.6, "tip_scale": 5.4, "weight": 30,
          "v1": (0.86, 0.72, 1.15, 8.0), "v2": (0.9, 0.78, 1.45, 8.0)},
    "R": {"root_scale": 4.3, "tip_scale": 5.1, "weight": 30,
          "v1": (0.83, 0.76, 1.1, 8.6), "v2": (0.88, 0.82, 1.4, 8.6)},
}


def chain(side, cfg, setting_id):
    def vertex(y, mob_delay_acc_radius):
        mobility, delay, acceleration, radius = mob_delay_acc_radius
        return {"Position": {"X": 0, "Y": y}, "Mobility": mobility, "Delay": delay,
                "Acceleration": acceleration, "Radius": radius}
    r1 = cfg["v1"][3]
    return {
        "Id": setting_id,
        "Input": [
            {"Source": {"Target": "Parameter", "Id": "ParamAngleX"}, "Weight": 50, "Type": "X", "Reflect": False},
            {"Source": {"Target": "Parameter", "Id": "ParamAngleZ"}, "Weight": 25, "Type": "Angle", "Reflect": False},
            {"Source": {"Target": "Parameter", "Id": "ParamBodyAngleX"}, "Weight": 25, "Type": "X", "Reflect": False},
        ],
        "Output": [
            {"Destination": {"Target": "Parameter", "Id": "ParamHairBack" + side}, "VertexIndex": 1,
             "Scale": cfg["root_scale"], "Weight": cfg["weight"], "Type": "Angle", "Reflect": False},
            {"Destination": {"Target": "Parameter", "Id": "ParamHairBackTip" + side}, "VertexIndex": 2,
             "Scale": cfg["tip_scale"], "Weight": cfg["weight"], "Type": "Angle", "Reflect": False},
        ],
        "Vertices": [
            {"Position": {"X": 0, "Y": 0}, "Mobility": 1, "Delay": 1, "Acceleration": 1, "Radius": 0},
            vertex(r1, cfg["v1"]),
            vertex(r1 + cfg["v2"][3], cfg["v2"]),
        ],
        "Normalization": copy.deepcopy(NORM),
    }


def build(v8):
    d = copy.deepcopy(v8)
    settings = [s for s in d["PhysicsSettings"] if s["Id"] not in ("PhysicsSettingHairBackL", "PhysicsSettingHairBackR")]
    dictionary = [e for e in d["Meta"]["PhysicsDictionary"] if e["Id"] not in ("PhysicsSettingHairBackL", "PhysicsSettingHairBackR")]
    for side in ("L", "R"):
        sid = "PhysicsSettingHairBack" + side
        settings.append(chain(side, CHAINS[side], sid))
        dictionary.append({"Id": sid, "Name": "Hair back " + side})
    d["PhysicsSettings"] = settings
    meta = d["Meta"]
    meta["PhysicsDictionary"] = dictionary
    meta["PhysicsSettingCount"] = len(settings)
    meta["TotalInputCount"] = sum(len(s["Input"]) for s in settings)
    meta["TotalOutputCount"] = sum(len(s["Output"]) for s in settings)
    meta["VertexCount"] = sum(len(s["Vertices"]) for s in settings)
    return d


# ---------------------------------------------------------------- Cubism physics port

def normalize(value, pmin, pmax, pdef, nmin, nmax, ndef, inverted):
    mx, mn = max(pmax, pmin), min(pmax, pmin)
    value = min(max(value, mn), mx)
    nmn, nmx = min(nmin, nmax), max(nmin, nmax)
    middle = mn + (mx - mn) / 2
    pv = value - middle
    if pv > 0:
        result = pv * ((nmx - ndef) / (mx - middle)) + ndef
    elif pv < 0:
        result = pv * ((nmn - ndef) / (mn - middle)) + ndef
    else:
        result = ndef
    return result if inverted else -result


def dir_to_rad(frm, to):
    r = math.atan2(to[1], to[0]) - math.atan2(frm[1], frm[0])
    while r < -math.pi:
        r += 2 * math.pi
    while r > math.pi:
        r -= 2 * math.pi
    return r


class Sim:
    def __init__(self, physics):
        self.settings = physics["PhysicsSettings"]
        self.gravity = (physics["Meta"]["EffectiveForces"]["Gravity"]["X"], physics["Meta"]["EffectiveForces"]["Gravity"]["Y"])
        self.state = []
        for s in self.settings:
            parts = []
            pos = (0.0, 0.0)
            for i, v in enumerate(s["Vertices"]):
                if i > 0:
                    pos = (pos[0], pos[1] + v["Radius"])
                parts.append({"p": pos, "last": pos, "v": (0.0, 0.0), "g": (0.0, 1.0), **v})
            self.state.append(parts)

    def step(self, params, dt):
        out = dict(params)
        for s, parts in zip(self.settings, self.state):
            tx = ty = ang = 0.0
            npos, nang = s["Normalization"]["Position"], s["Normalization"]["Angle"]
            for inp in s["Input"]:
                pid = inp["Source"]["Id"]
                pmin, pdef, pmax = RANGES.get(pid, (-1, 0, 1))
                w = inp["Weight"] / 100.0
                val = params.get(pid, pdef)
                if inp["Type"] == "X":
                    tx += normalize(val, pmin, pmax, pdef, npos["Minimum"], npos["Maximum"], npos["Default"], inp["Reflect"]) * w
                elif inp["Type"] == "Y":
                    ty += normalize(val, pmin, pmax, pdef, npos["Minimum"], npos["Maximum"], npos["Default"], inp["Reflect"]) * w
                else:
                    ang += normalize(val, pmin, pmax, pdef, nang["Minimum"], nang["Maximum"], nang["Default"], inp["Reflect"]) * w
            rad = math.radians(-ang)
            tx = tx * math.cos(rad) - ty * math.sin(rad)
            ty = tx * math.sin(rad) + ty * math.cos(rad)  # matches the SDK (uses the updated X)
            threshold = 0.001 * npos["Maximum"]
            parts[0]["p"] = (tx, ty)
            g = (math.sin(math.radians(ang)), math.cos(math.radians(ang)))
            gl = math.hypot(*g)
            g = (g[0] / gl, g[1] / gl)
            for i in range(1, len(parts)):
                p, q = parts[i], parts[i - 1]
                force = (g[0] * p["Acceleration"], g[1] * p["Acceleration"])
                p["last"] = p["p"]
                delay = p["Delay"] * dt * 30.0
                dx, dy = p["p"][0] - q["p"][0], p["p"][1] - q["p"][1]
                r = dir_to_rad(p["g"], g) / 5.0
                dx = math.cos(r) * dx - dy * math.sin(r)
                dy = math.sin(r) * dx + dy * math.cos(r)
                pos = (q["p"][0] + dx + p["v"][0] * delay + force[0] * delay * delay,
                       q["p"][1] + dy + p["v"][1] * delay + force[1] * delay * delay)
                nx, ny = pos[0] - q["p"][0], pos[1] - q["p"][1]
                ln = math.hypot(nx, ny) or 1.0
                pos = (q["p"][0] + nx / ln * p["Radius"], q["p"][1] + ny / ln * p["Radius"])
                if abs(pos[0]) < threshold:
                    pos = (0.0, pos[1])
                if delay != 0:
                    p["v"] = ((pos[0] - p["last"][0]) / delay * p["Mobility"], (pos[1] - p["last"][1]) / delay * p["Mobility"])
                p["p"] = pos
                p["g"] = g
            for o in s["Output"]:
                i = o["VertexIndex"]
                if i < 1 or i >= len(parts):
                    continue
                tr = (parts[i]["p"][0] - parts[i - 1]["p"][0], parts[i]["p"][1] - parts[i - 1]["p"][1])
                if i >= 2:
                    pg = (parts[i - 1]["p"][0] - parts[i - 2]["p"][0], parts[i - 1]["p"][1] - parts[i - 2]["p"][1])
                else:
                    pg = (-self.gravity[0], -self.gravity[1])
                value = dir_to_rad(pg, tr) * (-1 if o["Reflect"] else 1) * o["Scale"]
                value = min(max(value, OUT_RANGE[0]), OUT_RANGE[1])
                w = o["Weight"] / 100.0
                pid = o["Destination"]["Id"]
                out[pid] = value if w >= 1 else out.get(pid, 0.0) * (1 - w) + value * w
                out["_phys_" + pid] = value
        return out


def run_clip(physics, motion, seconds, ids):
    sim = Sim(physics)
    curves = m3.curves(motion)
    T = motion["Meta"]["Duration"]
    loop = motion["Meta"]["Loop"]
    dt = 1 / 30.0
    rows = []
    for f in range(int(seconds * 30) + 1):
        t = f * dt
        tt = t % T if loop else min(t, T)
        params = {pid: m3.evaluate(seg, tt) for pid, seg in curves.items()}
        out = sim.step(params, dt)
        rows.append({k: out[k] for k in ids if k in out})
    return rows


def main(v8_path, out_path, motion_dir, report=None):
    with open(v8_path, encoding="utf-8") as f:
        v8 = json.load(f)
    physics = build(v8)
    with open(out_path, "w", encoding="utf-8") as f:
        json.dump(physics, f, indent=2)
        f.write("\n")
    lines, errors = [], []
    ids = ["ParamHairBackL", "ParamHairBackR", "ParamHairBackTipL", "ParamHairBackTipR",
           "_phys_ParamHairBackL", "_phys_ParamHairBackR", "_phys_ParamHairBackTipL", "_phys_ParamHairBackTipR"]
    for clip, secs in (("idle_01", 10), ("idle_02", 10), ("look_L", 4.5), ("look_R", 4.5), ("wave", 5.8), ("blink", 0.42)):
        with open(os.path.join(motion_dir, clip + ".motion3.json"), encoding="utf-8") as f:
            motion = json.load(f)
        rows = run_clip(physics, motion, secs, ids)
        peak = {k: max(abs(r[k]) for r in rows) for k in ids}
        jitter = max(abs(rows[i + 1][k] - 2 * rows[i][k] + rows[i - 1][k]) for k in ids[4:] for i in range(1, len(rows) - 1))
        lines.append("%-8s %4.1fs final peak L=%.2f R=%.2f tipL=%.2f tipR=%.2f | physics-only peak L=%.2f tipL=%.2f | max 2nd diff %.3f" % (
            clip, secs, peak["ParamHairBackL"], peak["ParamHairBackR"], peak["ParamHairBackTipL"], peak["ParamHairBackTipR"],
            peak["_phys_ParamHairBackL"], peak["_phys_ParamHairBackTipL"], jitter))
        if max(peak[k] for k in ids[:4]) > 0.8 + 1e-9:
            errors.append("%s: output above 0.8" % clip)
        if clip == "blink" and jitter > 0.02:
            errors.append("blink: physics jitter %.3f" % jitter)
    # Step response: AngleX 0 -> 12 at t=0.5 s, hold; must settle (|v| < 0.01 change per frame in the last second).
    sim = Sim(physics)
    rows = []
    for f in range(30 * 6):
        params = {"ParamAngleX": 12.0 if f >= 15 else 0.0}
        rows.append(sim.step(params, 1 / 30.0)["_phys_ParamHairBackTipL"])
    tail = rows[-30:]
    settle = max(tail) - min(tail)
    peak = max(abs(v) for v in rows)
    lines.append("step AngleX 0->12: tipL physics peak %.3f, last-second swing %.4f, final %.3f" % (peak, settle, rows[-1]))
    if settle > 0.01:
        errors.append("step response does not settle (%.4f)" % settle)
    lines.append("RESULT: %s (%d errors)" % ("PASS" if not errors else "FAIL", len(errors)))
    text = "\n".join(lines + errors)
    print(text)
    if report:
        with open(report, "w", encoding="utf-8") as f:
            f.write(text + "\n")
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main(*sys.argv[1:]))

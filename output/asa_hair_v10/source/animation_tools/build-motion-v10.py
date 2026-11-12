"""Build Asa v10 motions: 11 clips sampled densely at 30 fps.

Layers per clip:
  1. Primary pose keys (head, body, weight, arms, face) interpolated with monotone cubic splines
     (no unwanted overshoot; overshoot and moving holds are written as explicit keys).
  2. Micro motion: 0.18-0.5 Hz sines under an envelope (idle: whole-cycle frequencies so loops close).
  3. Offsets down the chain: eyes lead the head, body/shoulders/elbows/wrists follow with 0.08-0.35 s lag.
  4. Secondary motion from damped springs driven by head/body velocity: hair roots, hair tips
     (tips lag the roots by 0.2-0.35 s), the four new back-hair parameters, ribbon, blossom, skirt.
  5. Reactions are blended back to neutral at both ends; idles are simulated for three cycles and the
     last cycle is kept, so first and last frames match (closed loop).

Rig limits (Asa, not Hiyori): head yaw +-12, nod -12..+10, tilt +-10; body yaw +-7, roll +-4;
weight shift +-0.75; free knee +-0.5; arm sway +-0.12 (wave/greeting raise the left arm as v8 did);
wrist +-0.4. Feet stay planted (no root translation parameters are used).

Usage: python build-motion-v10.py <motions_out_dir>
"""
import json
import math
import os
import sys

FPS = 30

# id: (min, default, max)
PARAMS = {
    "ParamAngleX": (-30, 0, 30), "ParamAngleY": (-30, 0, 30), "ParamAngleZ": (-30, 0, 30),
    "ParamBodyAngleX": (-10, 0, 10), "ParamBodyAngleY": (-10, 0, 10), "ParamBodyAngleZ": (-10, 0, 10),
    "ParamBreath": (0, 0, 1), "ParamWeightShift": (-1, 0, 1), "ParamFreeKnee": (-1, 0, 1),
    "ParamPosture": (0, 1, 1), "ParamAsaBalance": (0, 1, 1), "ParamPalmL": (0, 0, 1),
    "ParamArmL": (-1, 0, 1), "ParamArmR": (-1, 0, 1), "ParamElbowL": (0, 0, 1), "ParamElbowR": (0, 0, 1),
    "ParamWristL": (-1, 0, 1), "ParamWristR": (-1, 0, 1),
    "ParamEyeLOpen": (0, 1, 1.25), "ParamEyeROpen": (0, 1, 1.25), "ParamEyeLSmile": (0, 0, 1), "ParamEyeRSmile": (0, 0, 1),
    "ParamEyeBallX": (-1, 0, 1), "ParamEyeBallY": (-1, 0, 1),
    "ParamBrowLY": (-1, 0, 1), "ParamBrowRY": (-1, 0, 1), "ParamBrowLAngle": (-1, 0, 1), "ParamBrowRAngle": (-1, 0, 1),
    "ParamMouthForm": (-1, 0, 1), "ParamMouthOpenY": (0, 0, 1), "ParamCheek": (0, 0, 1),
    "ParamHairFront": (-1, 0, 1), "ParamHairSide": (-1, 0, 1), "ParamHairBack": (-1, 0, 1), "ParamHairTip": (-1, 0, 1),
    "ParamHairBackL": (-1, 0, 1), "ParamHairBackR": (-1, 0, 1), "ParamHairBackTipL": (-1, 0, 1), "ParamHairBackTipR": (-1, 0, 1),
    "ParamRibbon": (-1, 0, 1), "ParamSkirt": (-1, 0, 1), "ParamFlower": (-1, 0, 1),
}
LIMITS = {  # tighter motion limits inside the parameter range
    "ParamAngleX": (-12, 12), "ParamAngleY": (-12, 10), "ParamAngleZ": (-10, 10),
    "ParamBodyAngleX": (-7, 7), "ParamBodyAngleY": (-3, 3), "ParamBodyAngleZ": (-4, 4),
    "ParamWeightShift": (-0.75, 0.75), "ParamFreeKnee": (-0.5, 0.5),
    "ParamWristL": (-0.4, 0.4), "ParamWristR": (-0.4, 0.4),
    "ParamHairBackL": (-0.9, 0.9), "ParamHairBackR": (-0.9, 0.9),
    "ParamHairBackTipL": (-0.9, 0.9), "ParamHairBackTipR": (-0.9, 0.9),
}
ARM_SWAY = 0.12


# ---------------------------------------------------------------- interpolation helpers

def monotone(keys, n, period=None):
    """Monotone cubic (Fritsch-Carlson) through (t, v) keys, sampled on n frames. period -> periodic slopes."""
    keys = sorted(keys)
    ts = [k[0] for k in keys]
    vs = [k[1] for k in keys]
    m = len(keys)
    if m == 1:
        return [vs[0]] * n
    d = [(vs[i + 1] - vs[i]) / (ts[i + 1] - ts[i]) for i in range(m - 1)]
    tan = [0.0] * m
    for i in range(1, m - 1):
        # Harmonic mean of neighbouring slopes (Fritsch-Butland): monotone, flat at extrema.
        tan[i] = 0.0 if d[i - 1] * d[i] <= 0 else 2 / (1 / d[i - 1] + 1 / d[i])
    if period is not None and abs(vs[0] - vs[-1]) < 1e-9:
        a, b = d[-1], d[0]
        tan[0] = tan[-1] = 0.0 if a * b <= 0 else 2 / (1 / a + 1 / b)
    out = []
    j = 0
    for f in range(n):
        t = f / FPS
        if t <= ts[0]:
            out.append(vs[0]); continue
        if t >= ts[-1]:
            out.append(vs[-1]); continue
        while ts[j + 1] < t:
            j += 1
        h = ts[j + 1] - ts[j]
        s = (t - ts[j]) / h
        h00 = 2 * s ** 3 - 3 * s ** 2 + 1
        h10 = s ** 3 - 2 * s ** 2 + s
        h01 = -2 * s ** 3 + 3 * s ** 2
        h11 = s ** 3 - s ** 2
        out.append(h00 * vs[j] + h10 * h * tan[j] + h01 * vs[j + 1] + h11 * h * tan[j + 1])
    return out


def shift(track, seconds, loop):
    """Delay (positive) or lead (negative) a track by seconds, with linear interpolation."""
    n = len(track)
    out = []
    for f in range(n):
        x = f - seconds * FPS
        if loop:
            period = n - 1
            x %= period
        else:
            x = min(max(x, 0), n - 1)
        i = int(math.floor(x))
        a = track[i]
        b = track[min(i + 1, n - 1)]
        out.append(a + (b - a) * (x - i))
    return out


def smoothstep(x):
    x = min(max(x, 0.0), 1.0)
    return x * x * (3 - 2 * x)


def add(*tracks):
    return [sum(v) for v in zip(*tracks)]


def scale(track, k):
    return [v * k for v in track]


def sines(n, parts, loop, duration):
    """Sum of sines; parts = [(amplitude, hz, phase)]. For loops hz snaps to whole cycles."""
    out = [0.0] * n
    for amp, hz, ph in parts:
        if loop:
            cycles = max(1, round(hz * duration))
            hz = cycles / duration
        for f in range(n):
            out[f] += amp * math.sin(2 * math.pi * (hz * f / FPS) + ph)
    return out


def envelope(n, duration, ramp=0.45):
    """0 at both ends, 1 in the middle (reaction clips)."""
    return [smoothstep(min(f / FPS, duration - f / FPS) / ramp) for f in range(n)]


def spring(drive, hz, zeta, gain, loop, cycles=3):
    """Damped spring x'' = w^2 (g*drive - x) - 2 zeta w x'. Loops are run several cycles, last kept."""
    w = 2 * math.pi * hz
    n = len(drive)
    reps = cycles if loop else 1
    x = v = 0.0
    out = []
    dt = 1.0 / FPS / 4
    for _ in range(reps):
        cur = []
        for f in range(n if not loop else n - 1):
            target = gain * drive[f]
            for _ in range(4):
                a = w * w * (target - x) - 2 * zeta * w * v
                v += a * dt
                x += v * dt
            cur.append(x)
        out = cur
    if loop:
        out.append(out[0])
    return out


def velocity(track, loop):
    n = len(track)
    out = []
    for f in range(n):
        if loop:
            a = track[(f - 1) % (n - 1)]
            b = track[(f + 1) % (n - 1)]
        else:
            a = track[max(0, f - 1)]
            b = track[min(n - 1, f + 1)]
        out.append((b - a) * FPS / 2)
    return out


def blink_track(n, times, close=0.075, hold=0.04, open_=0.13, depth=1.0):
    out = [1.0] * n
    for t0 in times:
        for f in range(n):
            t = f / FPS - t0
            if 0 <= t < close:
                v = 1 - depth * smoothstep(t / close)
            elif close <= t < close + hold:
                v = 1 - depth
            elif close + hold <= t < close + hold + open_:
                v = 1 - depth * (1 - smoothstep((t - close - hold) / open_))
            else:
                continue
            out[f] = min(out[f], v)
    return out


def soft(v, limit):
    return limit * math.tanh(v / limit)


# ---------------------------------------------------------------- clip assembly

class Clip:
    def __init__(self, name, duration, loop):
        self.name, self.duration, self.loop = name, duration, loop
        self.n = int(round(duration * FPS)) + 1
        self.tracks = {}

    def keys(self, pid, keys):
        self.tracks[pid] = monotone(keys, self.n, self.duration if self.loop else None)
        return self.tracks[pid]

    def get(self, pid):
        return self.tracks.get(pid, [PARAMS[pid][1]] * self.n)

    def put(self, pid, track):
        self.tracks[pid] = track

    def addto(self, pid, track):
        self.tracks[pid] = add(self.get(pid), track)

    def micro(self, pid, parts):
        layer = sines(self.n, parts, self.loop, self.duration)
        if not self.loop:
            env = envelope(self.n, self.duration)
            layer = [a * b for a, b in zip(layer, env)]
        self.addto(pid, layer)


def secondary(clip, hair_gain=1.0):
    """Chain offsets and spring-driven secondary motion, shared by all clips."""
    loop = clip.loop
    ax, ay, az = clip.get("ParamAngleX"), clip.get("ParamAngleY"), clip.get("ParamAngleZ")
    # Body follows the head (0.12-0.18 s), shoulders/arms follow the body roll.
    clip.addto("ParamBodyAngleX", scale(shift(ax, 0.15, loop), 0.32))
    clip.addto("ParamBodyAngleZ", scale(shift(az, 0.18, loop), -0.18))
    clip.addto("ParamBodyAngleY", scale(shift(ay, 0.16, loop), 0.12))
    bz = clip.get("ParamBodyAngleZ")
    ws = clip.get("ParamWeightShift")
    clip.addto("ParamFreeKnee", scale(shift(ws, 0.2, loop), -0.35))
    clip.addto("ParamArmL", scale(shift(bz, 0.22, loop), 0.012))
    clip.addto("ParamArmR", scale(shift(bz, 0.22, loop), -0.012))
    arm_l, arm_r = clip.get("ParamArmL"), clip.get("ParamArmR")
    clip.addto("ParamElbowL", [max(0.0, v) for v in scale(shift(velocity(arm_l, loop), 0.1, loop), 0.06)])
    clip.addto("ParamElbowR", [max(0.0, v) for v in scale(shift(velocity(arm_r, loop), 0.1, loop), 0.06)])
    clip.addto("ParamWristL", scale(shift(velocity(arm_l, loop), 0.3, loop), -0.25))
    clip.addto("ParamWristR", scale(shift(velocity(arm_r, loop), 0.3, loop), -0.25))
    # Eyes lead the head by 0.1 s.
    clip.addto("ParamEyeBallX", scale(shift(ax, -0.1, loop), 0.03))
    clip.addto("ParamEyeBallY", scale(shift(ay, -0.1, loop), 0.02))

    # Spring drives (deg/s -> unitless), sign: hair trails the motion.
    bx = clip.get("ParamBodyAngleX")
    yaw = add(ax, scale(bx, 1.2), scale(az, -0.5))
    vy = scale(velocity(yaw, loop), -1 / 60.0)
    vp = scale(velocity(add(ay, scale(clip.get("ParamBodyAngleY"), 1.0)), loop), -1 / 60.0)
    vb = scale(velocity(add(bx, scale(ws, 6.0), scale(clip.get("ParamFreeKnee"), 3.0)), loop), -1 / 45.0)

    g = hair_gain
    root_l = spring(vy, 1.35, 0.42, 1.9 * g, loop)
    root_r = spring(vy, 1.5, 0.38, 1.75 * g, loop)
    tip_l = spring(shift(root_l, 0.12, loop), 1.15, 0.36, 1.25, loop)
    tip_r = spring(shift(root_r, 0.15, loop), 1.25, 0.34, 1.2, loop)
    front = spring(add(scale(vy, 0.6), vp), 1.7, 0.45, 1.3 * g, loop)
    side = spring(vy, 1.55, 0.4, 1.4 * g, loop)
    tipf = spring(shift(side, 0.1, loop), 1.3, 0.38, 1.15, loop)
    back = [(a + b) / 2 for a, b in zip(root_l, root_r)]
    clip.put("ParamHairBackL", [soft(v, 0.88) for v in root_l])
    clip.put("ParamHairBackR", [soft(v, 0.88) for v in root_r])
    clip.put("ParamHairBackTipL", [soft(v, 0.88) for v in tip_l])
    clip.put("ParamHairBackTipR", [soft(v, 0.88) for v in tip_r])
    clip.put("ParamHairBack", [soft(v, 0.85) for v in back])
    clip.put("ParamHairFront", [soft(v, 0.7) for v in front])
    clip.put("ParamHairSide", [soft(v, 0.75) for v in side])
    clip.put("ParamHairTip", [soft(v, 0.75) for v in tipf])
    clip.put("ParamRibbon", [soft(v, 0.8) for v in spring(shift(vy, 0.05, loop), 1.6, 0.32, 1.6 * g, loop)])
    clip.put("ParamFlower", [soft(v, 0.5) for v in spring(vy, 2.2, 0.4, 0.7 * g, loop)])
    clip.put("ParamSkirt", [soft(v, 0.8) for v in spring(vb, 1.4, 0.36, 1.5, loop)])


def finish(clip):
    """Clamp to limits, return reactions to neutral at both ends, close loops exactly."""
    for pid in PARAMS:
        lo, d, hi = PARAMS[pid]
        if pid in LIMITS:
            lo, hi = max(lo, LIMITS[pid][0]), min(hi, LIMITS[pid][1])
        tr = clip.get(pid)
        if pid in ("ParamArmL", "ParamArmR") and clip.name not in ("wave", "greeting"):
            lo, hi = -ARM_SWAY, ARM_SWAY
        tr = [min(max(v, lo), hi) for v in tr]
        if not clip.loop and pid not in ("ParamPosture", "ParamAsaBalance"):
            ramp = 0.3
            out = []
            for f, v in enumerate(tr):
                t = f / FPS
                w = smoothstep(min(t, clip.duration - t) / ramp) if pid.startswith(("ParamHair", "ParamRibbon", "ParamSkirt", "ParamFlower")) else 1.0
                out.append(d + (v - d) * w)
            out[0] = out[-1] = d
            tr = out
        if clip.loop:
            tr[-1] = tr[0]
        clip.put(pid, [round(v, 4) for v in tr])


def encode(clip, fade_in, fade_out):
    curves = []
    seg_total = pts_total = 0
    for pid in PARAMS:
        tr = clip.get(pid)
        if max(tr) - min(tr) < 1e-4:
            seg = [0.0, tr[0], 0, round(clip.duration, 4), tr[0]]
            nseg = 1
        else:
            seg = [0.0, tr[0]]
            for f in range(1, clip.n):
                seg += [0, round(f / FPS if f < clip.n - 1 else clip.duration, 4), tr[f]]
            nseg = clip.n - 1
        seg_total += nseg
        pts_total += nseg + 1
        curves.append({"Target": "Parameter", "Id": pid, "Segments": seg})
    return {
        "Version": 3,
        "Meta": {
            "Duration": clip.duration, "Fps": FPS, "Loop": clip.loop, "AreBeziersRestricted": False,
            "CurveCount": len(curves), "TotalSegmentCount": seg_total, "TotalPointCount": pts_total,
            "UserDataCount": 0, "TotalUserDataSize": 0, "FadeInTime": fade_in, "FadeOutTime": fade_out,
        },
        "Curves": curves,
        "UserData": [],
    }


def constants(clip):
    clip.put("ParamPosture", [1.0] * clip.n)
    clip.put("ParamAsaBalance", [1.0] * clip.n)


# ---------------------------------------------------------------- clips

def idle_01():
    c = Clip("idle_01", 9.0, True)
    T = c.duration
    c.keys("ParamAngleX", [(0, 0), (1.6, 3.5), (3.0, 7.2), (4.4, 8.0), (5.6, 2.0), (7.0, -3.2), (8.0, -2.0), (T, 0)])
    c.keys("ParamAngleY", [(0, 0), (2.2, 2.2), (4.5, 0.6), (6.4, -2.4), (T, 0)])
    c.keys("ParamAngleZ", [(0, 0), (2.4, 2.6), (4.8, -0.6), (6.6, -3.0), (T, 0)])
    c.keys("ParamBodyAngleZ", [(0, 0), (2.8, 1.8), (6.4, -1.6), (T, 0)])
    c.keys("ParamWeightShift", [(0, 0), (2.6, 0.42), (4.4, 0.36), (6.6, -0.38), (8.0, -0.3), (T, 0)])
    c.put("ParamBreath", [0.38 * (1 - math.cos(2 * math.pi * f / FPS / 3.0)) for f in range(c.n)])
    c.keys("ParamMouthForm", [(0, 0.16), (4.5, 0.22), (T, 0.16)])
    c.keys("ParamEyeLSmile", [(0, 0.05), (4.4, 0.12), (T, 0.05)])
    c.put("ParamEyeRSmile", c.get("ParamEyeLSmile"))
    c.keys("ParamEyeBallX", [(0, 0), (1.4, 0.15), (3.0, 0.28), (5.2, 0.05), (6.6, -0.2), (T, 0)])
    c.keys("ParamEyeBallY", [(0, 0), (3.0, 0.05), (6.4, -0.1), (T, 0)])
    for pid, parts in {
        "ParamAngleX": [(0.6, 0.33, 0.4), (0.3, 0.44, 1.9)],
        "ParamAngleY": [(0.5, 0.22, 1.1), (0.25, 0.44, 0.2)],
        "ParamAngleZ": [(0.45, 0.22, 2.0)],
        "ParamBodyAngleX": [(0.35, 0.22, 0.9)],
        "ParamArmL": [(0.025, 0.33, 0.3)], "ParamArmR": [(0.025, 0.33, 2.5)],
        "ParamBrowLY": [(0.04, 0.22, 0.0)], "ParamBrowRY": [(0.04, 0.22, 0.2)],
    }.items():
        c.micro(pid, parts)
    constants(c)
    secondary(c, hair_gain=0.9)
    c.put("ParamEyeLOpen", blink_track(c.n, [2.1, 6.1, 6.42]))
    c.put("ParamEyeROpen", shift(c.get("ParamEyeLOpen"), 0.02, True))
    finish(c)
    return c


def idle_02():
    c = Clip("idle_02", 10.5, True)
    T = c.duration
    c.keys("ParamAngleX", [(0, 0), (1.2, -4.5), (2.4, -9.5), (3.4, -8.0), (4.6, 2.0), (5.8, 11.0), (6.6, 12.0), (7.6, 9.0), (8.8, 1.5), (T, 0)])
    c.keys("ParamAngleY", [(0, 0), (1.6, 3.0), (3.2, -1.0), (5.2, 2.5), (6.8, -3.0), (8.6, 1.2), (T, 0)])
    c.keys("ParamAngleZ", [(0, 0), (1.8, -5.0), (3.2, -6.5), (4.4, -1.0), (6.2, 7.5), (7.4, 8.0), (8.8, 2.0), (T, 0)])
    c.keys("ParamBodyAngleZ", [(0, 0), (2.2, -2.2), (4.6, 0.4), (6.8, 2.6), (8.8, 0.8), (T, 0)])
    c.keys("ParamWeightShift", [(0, 0), (2.0, -0.55), (3.6, -0.5), (5.2, 0.1), (6.8, 0.6), (8.4, 0.5), (T, 0)])
    c.put("ParamBreath", [0.4 * (1 - math.cos(2 * math.pi * f / FPS / 3.5)) for f in range(c.n)])
    # Little shrug at 5.4 s: both shoulders up, then a sigh.
    shrug = monotone([(0, 0), (4.9, 0), (5.4, 0.1), (5.75, 0.11), (6.4, 0), (T, 0)], c.n, T)
    c.addto("ParamArmL", shrug)
    c.addto("ParamArmR", shrug)
    c.addto("ParamBreath", scale(shrug, 2.0))
    c.keys("ParamMouthForm", [(0, 0.25), (2.6, 0.4), (5.6, 0.18), (7.0, 0.5), (T, 0.25)])
    c.keys("ParamEyeLSmile", [(0, 0.1), (2.6, 0.25), (5.6, 0.05), (7.0, 0.35), (T, 0.1)])
    c.put("ParamEyeRSmile", c.get("ParamEyeLSmile"))
    c.keys("ParamCheek", [(0, 0.05), (7.0, 0.2), (T, 0.05)])
    c.keys("ParamEyeBallX", [(0, 0), (0.9, -0.45), (2.6, -0.5), (3.9, 0.1), (5.4, 0.6), (7.4, 0.45), (8.6, -0.1), (T, 0)])
    c.keys("ParamEyeBallY", [(0, 0), (1.0, 0.2), (3.0, 0.1), (5.4, 0.15), (7.8, -0.05), (T, 0)])
    c.keys("ParamBrowLY", [(0, 0), (2.4, 0.15), (5.6, -0.05), (7.0, 0.25), (T, 0)])
    c.put("ParamBrowRY", shift(c.get("ParamBrowLY"), 0.05, True))
    for pid, parts in {
        "ParamAngleX": [(0.5, 0.29, 0.1), (0.3, 0.48, 2.4)],
        "ParamAngleY": [(0.45, 0.19, 0.7)],
        "ParamAngleZ": [(0.4, 0.29, 1.4)],
        "ParamArmL": [(0.03, 0.38, 0.6)], "ParamArmR": [(0.03, 0.38, 2.0)],
    }.items():
        c.micro(pid, parts)
    constants(c)
    secondary(c, hair_gain=1.05)
    c.put("ParamEyeLOpen", blink_track(c.n, [1.0, 4.6, 8.3]))
    c.put("ParamEyeROpen", shift(c.get("ParamEyeLOpen"), 0.02, True))
    finish(c)
    return c


def wave_like(name, duration, bow):
    c = Clip(name, duration, False)
    T = c.duration
    if name == "wave":
        up, beats0, beats1, down = 0.55, 1.3, 4.2, 4.3
    else:
        up, beats0, beats1, down = 1.15, 1.85, 3.05, 3.15
    # Anticipation dip, raise with overshoot, hold while waving, lower with overshoot.
    c.keys("ParamArmL", [(0, 0), (up - 0.25, -0.05), (up + 0.45, 0.74), (up + 0.7, 0.69), (down, 0.7), (down + 0.6, 0.02), (down + 0.85, -0.04), (T - 0.15, 0), (T, 0)])
    c.keys("ParamElbowL", [(0, 0), (up, 0.05), (up + 0.55, 0.97), (up + 0.8, 0.93), (down, 0.94), (down + 0.55, 0.08), (T - 0.2, 0), (T, 0)])
    palm = [1.0 if up + 0.25 <= f / FPS <= down + 0.5 else 0.0 for f in range(c.n)]
    c.put("ParamPalmL", palm)
    beats = []
    t = beats0
    k = 0
    while t < beats1:
        amp = 0.4 * (0.96 ** k) if k < 2 else 0.4 * (0.9 ** k)
        beats.append((t, amp if k % 2 == 0 else -amp))
        t += 0.23
        k += 1
    wrist = [(0, 0), (beats0 - 0.15, 0)] + beats + [(beats1 + 0.12, 0), (T, 0)]
    c.keys("ParamWristL", wrist)
    # Body counterweight: lean away from the raised arm, head tilts into the wave.
    c.keys("ParamAngleZ", [(0, 0), (up, 1.0), (up + 0.6, -6.0), (down, -5.2), (down + 0.7, 0.8), (T - 0.2, 0), (T, 0)])
    c.keys("ParamAngleX", [(0, 0), (up, -2.0), (up + 0.6, -4.2), ((beats0 + beats1) / 2, -2.8), (down, 2.8), (down + 0.7, 1.0), (T, 0)])
    c.keys("ParamBodyAngleZ", [(0, 0), (up - 0.2, -0.4), (up + 0.6, 2.4), (down, 2.0), (down + 0.7, -0.3), (T - 0.15, 0), (T, 0)])
    c.keys("ParamWeightShift", [(0, 0), (up - 0.2, 0.08), (up + 0.6, -0.56), (down, -0.5), (down + 0.8, 0.04), (T, 0)])
    c.keys("ParamArmR", [(0, 0), (up + 0.6, -0.06), (down, -0.05), (down + 0.8, 0.0), (T, 0)])
    if bow:
        c.keys("ParamAngleY", [(0, 0), (0.15, 1.5), (0.55, -10.5), (0.75, -9.8), (1.05, 1.8), (1.35, 0.3), (T, 0)])
        c.addto("ParamBodyAngleY", monotone([(0, 0), (0.6, -2.4), (1.1, 0.4), (T, 0)], c.n))
    else:
        c.keys("ParamAngleY", [(0, 0), (up, -1.2), (up + 0.6, 1.6), (down, 1.0), (down + 0.8, -0.4), (T, 0)])
    smile = [(0, 0), (up, 0.45), (up + 0.6, 0.78), (down, 0.72), (down + 0.9, 0.2), (T, 0)]
    c.keys("ParamMouthForm", smile)
    c.keys("ParamEyeLSmile", [(0, 0), (up + 0.5, 0.32), (down, 0.28), (down + 0.9, 0.04), (T, 0)])
    c.put("ParamEyeRSmile", c.get("ParamEyeLSmile"))
    c.keys("ParamCheek", [(0, 0), (up + 0.6, 0.16), (down, 0.16), (down + 0.8, 0.0), (T, 0)])
    hi = [(0, 0), (beats0 - 0.1, 0), (beats0 + 0.05, 0.28), (beats0 + 0.25, 0.08), (beats0 + 0.45, 0.22), (beats0 + 0.75, 0.0), (T, 0)]
    c.keys("ParamMouthOpenY", hi)
    c.keys("ParamBrowLY", [(0, 0), (up + 0.4, 0.3), (down, 0.22), (down + 0.8, 0), (T, 0)])
    c.put("ParamBrowRY", c.get("ParamBrowLY"))
    c.keys("ParamBreath", [(0, 0), (up + 0.4, 0.62), (down, 0.4), (T, 0)])
    c.micro("ParamAngleX", [(0.5, 0.4, 0.3)])
    c.micro("ParamAngleY", [(0.35, 0.33, 1.2)])
    constants(c)
    secondary(c, hair_gain=1.15)
    blinks = [0.25 if bow else up - 0.1, down + 0.3]
    c.put("ParamEyeLOpen", blink_track(c.n, blinks))
    c.put("ParamEyeROpen", shift(c.get("ParamEyeLOpen"), 0.02, False))
    finish(c)
    return c


def tap():
    c = Clip("tap", 2.4, False)
    T = c.duration
    c.keys("ParamAngleZ", [(0, 0), (0.12, 2.6), (0.42, -1.5), (0.7, -6.2), (0.95, -5.4), (1.6, -3.2), (2.15, 0.3), (T, 0)])
    c.keys("ParamAngleY", [(0, 0), (0.1, 1.8), (0.35, -2.8), (0.65, -1.4), (1.2, 0.6), (T, 0)])
    c.keys("ParamAngleX", [(0, 0), (0.15, 1.5), (0.6, -3.0), (1.4, 1.2), (T, 0)])
    c.keys("ParamBodyAngleZ", [(0, 0), (0.15, -0.8), (0.7, -1.1), (1.6, -0.5), (T, 0)])
    c.keys("ParamWeightShift", [(0, 0), (0.12, 0.16), (0.6, -0.28), (1.6, -0.15), (T, 0)])
    lift = [(0, 0), (0.1, 0.0), (0.3, 0.11), (0.9, 0.08), (1.6, 0.02), (T, 0)]
    c.keys("ParamArmL", lift)
    c.keys("ParamArmR", [(t + 0.05, v * 0.9) if 0 < t < T else (t, v) for t, v in lift])
    c.keys("ParamEyeLSmile", [(0, 0), (0.3, 0.55), (0.6, 0.78), (1.3, 0.75), (2.0, 0.08), (T, 0)])
    c.put("ParamEyeRSmile", c.get("ParamEyeLSmile"))
    c.keys("ParamMouthForm", [(0, 0), (0.25, 0.65), (0.55, 0.95), (1.4, 0.88), (2.1, 0.12), (T, 0)])
    c.keys("ParamMouthOpenY", [(0, 0), (0.15, 0.2), (0.4, 0.08), (0.6, 0.18), (0.9, 0.06), (1.3, 0.0), (T, 0)])
    c.keys("ParamCheek", [(0, 0), (0.4, 0.28), (1.4, 0.3), (2.1, 0.04), (T, 0)])
    c.keys("ParamBrowLY", [(0, 0), (0.1, 0.45), (0.5, 0.2), (1.5, 0.1), (T, 0)])
    c.put("ParamBrowRY", c.get("ParamBrowLY"))
    c.keys("ParamBreath", [(0, 0), (0.15, 0.55), (0.9, 0.35), (T, 0)])
    constants(c)
    secondary(c, hair_gain=1.1)
    c.put("ParamEyeLOpen", blink_track(c.n, [0.04], close=0.05, hold=0.03, open_=0.1))
    c.put("ParamEyeROpen", c.get("ParamEyeLOpen"))
    finish(c)
    return c


def blink():
    c = Clip("blink", 0.42, False)
    c.put("ParamEyeLOpen", blink_track(c.n, [0.03], close=0.08, hold=0.05, open_=0.2))
    c.put("ParamEyeROpen", shift(c.get("ParamEyeLOpen"), 0.015, False))
    c.keys("ParamBrowLY", [(0, 0), (0.12, -0.08), (0.42, 0)])
    c.put("ParamBrowRY", c.get("ParamBrowLY"))
    c.keys("ParamAngleY", [(0, 0), (0.12, -0.4), (0.42, 0)])
    constants(c)
    secondary(c, hair_gain=0.25)
    finish(c)
    return c


def nod():
    c = Clip("nod", 1.8, False)
    c.keys("ParamAngleY", [(0, 0), (0.18, 2.4), (0.52, -12.0), (0.64, -11.2), (0.95, 3.2), (1.22, -1.4), (1.5, 0.3), (1.8, 0)])
    c.keys("ParamAngleZ", [(0, 0), (0.5, -1.2), (1.0, 0.3), (1.8, 0)])
    c.keys("ParamMouthForm", [(0, 0), (0.4, 0.32), (1.2, 0.3), (1.8, 0)])
    c.keys("ParamEyeLSmile", [(0, 0), (0.5, 0.2), (1.2, 0.18), (1.8, 0)])
    c.put("ParamEyeRSmile", c.get("ParamEyeLSmile"))
    c.keys("ParamBrowLY", [(0, 0), (0.2, 0.15), (0.6, -0.1), (1.8, 0)])
    c.put("ParamBrowRY", c.get("ParamBrowLY"))
    constants(c)
    secondary(c, hair_gain=1.0)
    c.put("ParamEyeLOpen", blink_track(c.n, [0.42], close=0.08, hold=0.1, open_=0.16, depth=0.85))
    c.put("ParamEyeROpen", c.get("ParamEyeLOpen"))
    finish(c)
    return c


def look(side):
    c = Clip("look_" + side, 4.5, False)
    s = -1 if side == "L" else 1
    T = c.duration
    c.keys("ParamEyeBallX", [(0, 0), (0.12, 0), (0.32, 0.8 * s), (0.9, 0.45 * s), (2.6, 0.5 * s), (3.0, -0.1 * s), (3.4, 0), (T, 0)])
    c.keys("ParamAngleX", [(0, 0), (0.25, 0.6 * -s), (0.95, 12.0 * s), (1.15, 11.2 * s), (2.0, 11.6 * s), (2.9, 10.8 * s), (3.7, -0.8 * s), (4.1, 0.2 * s), (T, 0)])
    c.keys("ParamAngleZ", [(0, 0), (0.95, -1.2 * s), (2.9, -1.0 * s), (3.7, 0.3 * s), (T, 0)])
    c.keys("ParamAngleY", [(0, 0), (0.6, 1.0), (1.4, 0.4), (2.6, 1.2), (3.5, -0.6), (T, 0)])
    c.keys("ParamBodyAngleX", [(0, 0), (0.35, 0), (1.15, 2.4 * s), (2.9, 2.2 * s), (3.9, 0), (T, 0)])
    c.keys("ParamWeightShift", [(0, 0), (0.4, 0), (1.2, 0.22 * s), (3.0, 0.2 * s), (3.9, 0), (T, 0)])
    c.keys("ParamMouthForm", [(0, 0), (1.0, 0.2), (2.6, 0.25), (3.8, 0.05), (T, 0)])
    c.keys("ParamBrowLY", [(0, 0), (0.4, 0.2), (1.4, 0.05), (T, 0)])
    c.put("ParamBrowRY", c.get("ParamBrowLY"))
    c.micro("ParamAngleY", [(0.35, 0.4, 0.5)])
    constants(c)
    secondary(c, hair_gain=1.1)
    c.put("ParamEyeLOpen", blink_track(c.n, [0.38, 3.1]))
    c.put("ParamEyeROpen", shift(c.get("ParamEyeLOpen"), 0.02, False))
    finish(c)
    return c


def happy():
    c = Clip("happy", 3.4, False)
    T = c.duration
    c.keys("ParamFreeKnee", [(0, 0), (0.2, 0.3), (0.45, -0.25), (0.7, 0.42), (0.95, -0.2), (1.2, 0.3), (1.5, -0.08), (1.9, 0.05), (T, 0)])
    c.keys("ParamBodyAngleY", [(0, 0), (0.2, -1.2), (0.45, 1.4), (0.7, -1.4), (0.95, 1.2), (1.2, -0.8), (1.6, 0.2), (T, 0)])
    c.keys("ParamBodyAngleZ", [(0, 0), (0.5, 1.6), (1.2, -1.4), (1.9, 0.8), (2.6, -0.2), (T, 0)])
    c.keys("ParamWeightShift", [(0, 0), (0.5, -0.36), (1.2, 0.3), (1.9, -0.1), (T, 0)])
    c.keys("ParamAngleZ", [(0, 0), (0.25, 2.2), (0.75, -6.8), (1.4, -5.6), (2.1, -2.2), (2.8, 0.5), (T, 0)])
    c.keys("ParamAngleY", [(0, 0), (0.2, -1.5), (0.45, 2.5), (0.7, -1.5), (0.95, 2.0), (1.4, 0.6), (T, 0)])
    c.keys("ParamAngleX", [(0, 0), (0.6, -2.5), (1.6, 2.4), (2.6, 0.6), (T, 0)])
    lift = [(0, 0), (0.25, 0.12), (1.2, 0.1), (1.9, 0.05), (2.6, 0), (T, 0)]
    c.keys("ParamArmL", lift)
    c.keys("ParamArmR", [(0, 0), (0.3, 0.12), (1.3, 0.11), (2.0, 0.04), (2.6, 0), (T, 0)])
    c.keys("ParamEyeLSmile", [(0, 0), (0.25, 0.65), (0.5, 0.9), (2.0, 0.78), (2.8, 0.1), (T, 0)])
    c.put("ParamEyeRSmile", c.get("ParamEyeLSmile"))
    c.keys("ParamMouthForm", [(0, 0), (0.2, 0.9), (0.5, 1.0), (2.2, 0.9), (2.9, 0.15), (T, 0)])
    c.keys("ParamMouthOpenY", [(0, 0), (0.2, 0.3), (0.38, 0.1), (0.55, 0.38), (0.75, 0.12), (0.95, 0.32), (1.2, 0.1), (1.6, 0.18), (2.2, 0.02), (T, 0)])
    c.keys("ParamCheek", [(0, 0), (0.4, 0.36), (2.0, 0.4), (2.8, 0.06), (T, 0)])
    c.keys("ParamBrowLY", [(0, 0), (0.3, 0.35), (2.0, 0.25), (2.8, 0), (T, 0)])
    c.put("ParamBrowRY", c.get("ParamBrowLY"))
    c.keys("ParamBreath", [(0, 0), (0.3, 0.7), (1.4, 0.5), (T, 0)])
    constants(c)
    secondary(c, hair_gain=1.2)
    c.put("ParamEyeLOpen", blink_track(c.n, [2.55]))
    c.put("ParamEyeROpen", c.get("ParamEyeLOpen"))
    finish(c)
    return c


def shy():
    c = Clip("shy", 4.1, False)
    T = c.duration
    c.keys("ParamAngleY", [(0, 0), (0.25, 1.5), (0.9, -10.5), (1.2, -9.6), (2.1, -10.0), (2.4, -6.0), (2.75, -9.5), (3.3, -8.6), (3.85, 0.4), (T, 0)])
    c.keys("ParamAngleZ", [(0, 0), (0.9, -7.0), (2.2, -6.5), (2.5, -4.0), (2.9, -6.6), (3.4, -5.4), (3.95, 0.3), (T, 0)])
    c.keys("ParamAngleX", [(0, 0), (0.9, -4.0), (2.3, -2.5), (2.6, 1.0), (3.0, -3.2), (3.8, 0.2), (T, 0)])
    c.keys("ParamEyeBallX", [(0, 0), (0.6, -0.35), (2.2, -0.3), (2.4, 0.25), (2.8, -0.3), (3.6, 0), (T, 0)])
    c.keys("ParamEyeBallY", [(0, 0), (0.7, -0.25), (2.25, -0.2), (2.45, 0.35), (2.85, -0.2), (3.6, 0), (T, 0)])
    c.keys("ParamBodyAngleZ", [(0, 0), (0.9, 1.3), (3.3, 1.1), (3.95, 0), (T, 0)])
    c.keys("ParamWeightShift", [(0, 0), (0.8, -0.5), (3.2, -0.44), (3.95, 0), (T, 0)])
    c.keys("ParamArmL", [(0, 0), (0.7, -0.12), (3.2, -0.11), (3.9, 0), (T, 0)])
    c.keys("ParamArmR", [(0, 0), (0.8, -0.1), (3.2, -0.09), (3.9, 0), (T, 0)])
    c.keys("ParamCheek", [(0, 0), (0.5, 0.35), (1.1, 0.75), (3.2, 0.7), (3.9, 0.06), (T, 0)])
    c.keys("ParamMouthForm", [(0, 0), (0.6, 0.35), (1.2, 0.5), (2.5, 0.6), (3.2, 0.42), (3.9, 0.02), (T, 0)])
    c.keys("ParamBrowLY", [(0, 0), (0.6, -0.25), (2.4, 0.1), (2.9, -0.2), (3.9, 0), (T, 0)])
    c.put("ParamBrowRY", c.get("ParamBrowLY"))
    c.keys("ParamBrowLAngle", [(0, 0), (0.7, 0.3), (3.4, 0.25), (3.9, 0), (T, 0)])
    c.put("ParamBrowRAngle", c.get("ParamBrowLAngle"))
    c.keys("ParamBreath", [(0, 0), (1.0, 0.45), (2.4, 0.7), (3.0, 0.3), (T, 0)])
    c.micro("ParamAngleZ", [(0.3, 0.45, 0.4)])
    constants(c)
    secondary(c, hair_gain=1.0)
    c.put("ParamEyeLOpen", blink_track(c.n, [0.55, 2.95], depth=0.95))
    c.put("ParamEyeROpen", shift(c.get("ParamEyeLOpen"), 0.02, False))
    # Downcast eyes: lids a little lower while looking down.
    lids = monotone([(0, 0), (0.9, 0.18), (2.25, 0.16), (2.45, 0.0), (2.8, 0.15), (3.6, 0), (T, 0)], c.n)
    c.put("ParamEyeLOpen", [min(a, 1 - b) for a, b in zip(c.get("ParamEyeLOpen"), lids)])
    c.put("ParamEyeROpen", [min(a, 1 - b) for a, b in zip(c.get("ParamEyeROpen"), lids)])
    finish(c)
    return c


CLIPS = [
    (idle_01, 0.5, 0.5), (idle_02, 0.5, 0.5),
    (lambda: wave_like("wave", 5.8, False), 0.22, 0.22),
    (lambda: wave_like("greeting", 4.8, True), 0.22, 0.22),
    (tap, 0.18, 0.2), (blink, 0.025, 0.025), (nod, 0.2, 0.2),
    (lambda: look("L"), 0.22, 0.24), (lambda: look("R"), 0.22, 0.24),
    (happy, 0.2, 0.22), (shy, 0.22, 0.24),
]


def main(out_dir):
    os.makedirs(out_dir, exist_ok=True)
    fades = {}
    for make, fin, fout in CLIPS:
        clip = make()
        data = encode(clip, fin, fout)
        with open(os.path.join(out_dir, clip.name + ".motion3.json"), "w", encoding="utf-8") as f:
            json.dump(data, f, separators=(",", ":"))
        fades[clip.name] = (fin, fout)
        print("%-10s %5.2fs loop=%-5s curves=%d points=%d" % (clip.name, clip.duration, clip.loop,
              data["Meta"]["CurveCount"], data["Meta"]["TotalPointCount"]))
    # Keep Asa.model3.json fades in step with the clips (groups and files are unchanged).
    model_path = os.path.join(out_dir, "..", "Asa.model3.json")
    with open(model_path, encoding="utf-8") as f:
        model = json.load(f)
    for group in model["FileReferences"]["Motions"].values():
        for entry in group:
            name = os.path.basename(entry["File"]).replace(".motion3.json", "")
            entry["FadeInTime"], entry["FadeOutTime"] = fades[name]
    with open(model_path, "w", encoding="utf-8") as f:
        json.dump(model, f, indent=2, ensure_ascii=False)
        f.write("\n")


if __name__ == "__main__":
    main(sys.argv[1])

"""Yukata motions for output/asa_outfits/yukata: same 11 files and group names as v10 (the app keeps working), new
choreography built on the v10 motion builder (monotone splines, chain lag, spring hair):

  idle_01   graceful stance: soft head tilt and gaze, the fan swinging gently from the hanging hand
  idle_02   raises the uchiwa and fans herself (hair stirs in the breeze), then looks up at fireworks, delighted
  greeting  ojigi (a real bow, eyes closed), rises smiling, waves the fan twice
  wave      demure wave with the open hand, the fan lifted a little in the other
  tap       startled giggle, the fan flicks
  nod       soft nod, eyes closing
  look_L/R  turns to look, the fan swings with the body
  happy     fans herself quickly, laughing, little bounces
  shy       hides behind the fan, blushing, then peeks out
  blink     as v10
talk.motion3.json and wake_up.motion3.json (face only, from asa_v11) are left as they are.

Rig notes (yukata model): the fan follows the screen-left hand (ParamElbowR/WristR); from ElbowR 0.6 it is drawn in front
of the hair and turned upright, ElbowR ~0.9 + ArmR -0.15..-0.3 holds it beside the face; mid ElbowR (0.3-0.6) points
it far out sideways, so raises pass through quickly. ParamSkirt (physics) swings the robe hem.

Usage: py _tools/build_motion_yukata.py
"""
import importlib.util
import json
import math
import os

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "yukata", "export", "motions")
V10 = os.path.join(HERE, "..", "..", "asa_hair_v10", "source", "animation_tools", "build-motion-v10.py")
_spec = importlib.util.spec_from_file_location("motion_v10", V10)
mv = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(mv)

FPS = mv.FPS
Clip, monotone, shift, smoothstep, add, scale, spring, velocity, blink_track, soft = (
    mv.Clip, mv.monotone, mv.shift, mv.smoothstep, mv.add, mv.scale, mv.spring, mv.velocity, mv.blink_track, mv.soft)
PARAMS = mv.PARAMS
LIMITS = dict(mv.LIMITS)
LIMITS["ParamBodyAngleY"] = (-9, 3)       # the ojigi bends the body further than v10 ever did (checked in Editor)
LIMITS["ParamWeightShift"] = (-0.45, 0.45)  # small steps in a narrow robe
ARM_FREE = {"wave", "greeting", "idle_02", "happy", "shy"}  # clips that hold the fan up (ArmR beyond the sway limit)


def finish(clip):
    """v10 finish with yukata limits and a per-clip arm allowance."""
    for pid in PARAMS:
        lo, d, hi = PARAMS[pid]
        if pid in LIMITS:
            lo, hi = max(lo, LIMITS[pid][0]), min(hi, LIMITS[pid][1])
        tr = clip.get(pid)
        if pid in ("ParamArmL", "ParamArmR") and clip.name not in ARM_FREE:
            lo, hi = -mv.ARM_SWAY, mv.ARM_SWAY
        tr = [min(max(v, lo), hi) for v in tr]
        if not clip.loop and pid not in ("ParamPosture", "ParamAsaBalance"):
            out = []
            for f, v in enumerate(tr):
                t = f / FPS
                w = smoothstep(min(t, clip.duration - t) / 0.3) if pid.startswith(("ParamHair", "ParamRibbon", "ParamSkirt", "ParamFlower")) else 1.0
                out.append(d + (v - d) * w)
            out[0] = out[-1] = d
            tr = out
        if clip.loop:
            tr[-1] = tr[0]
        clip.put(pid, [round(v, 4) for v in tr])


def beats(t0, t1, hz, amp, decay=0.97):
    """Alternating wrist keys for fanning between t0 and t1."""
    keys, t, k = [], t0, 0
    while t < t1:
        keys.append((t, (amp if k % 2 == 0 else -amp) * decay ** k))
        t += 0.5 / hz
        k += 1
    return keys


FAN_E, FAN_A, FAN_W = 0.96, -0.26, 0.3  # fan held upright beside the face: hand in line with the forearm (Editor probe)


def strokes(t0, t1, period, lo, hi):
    """Alternating keys for a fanning stroke from the elbow (the forearm swings, not just the hand)."""
    keys, t, k = [], t0, 0
    while t < t1:
        keys.append((t, lo if k % 2 == 0 else hi))
        t += period / 2.0
        k += 1
    return keys


def fan_wrist(c, keys, lag=0.07):
    """Wrist follows the elbow strokes ~70 ms late, small (+-0.09 around the aligned grip): fanning, not a snap."""
    e = monotone(keys, c.n, c.duration if c.loop else None)
    up = [smoothstep((v - 0.7) / 0.2) for v in e]
    stroke = shift([(v - FAN_E) * 1.6 for v in e], lag, c.loop)
    return [u * (FAN_W + s_) for u, s_ in zip(up, stroke)]


def breeze(c, gain=0.22):
    """The fan's air stirs the front and side hair, a beat behind each stroke."""
    el = c.get("ParamElbowR")
    e = [smoothstep((v - 0.6) / 0.25) for v in el]  # only while the fan is up by the face
    stir = [a * b for a, b in zip(shift([(v - FAN_E) * 6 for v in el], 0.12, c.loop), e)]
    c.addto("ParamHairFront", scale(stir, gain))
    c.addto("ParamHairSide", scale(shift(stir, 0.06, c.loop), gain * 0.8))
    c.addto("ParamHairTip", scale(shift(stir, 0.14, c.loop), gain * 0.7))


def dangle(c, gain=0.06):
    """The fan hanging from the relaxed hand swings like a pendulum when the body moves."""
    drive = velocity(add(c.get("ParamBodyAngleZ"), scale(c.get("ParamWeightShift"), 5.0), scale(c.get("ParamBodyAngleX"), 0.5)), c.loop)
    low = [1.0 - smoothstep((v - 0.1) / 0.3) for v in c.get("ParamElbowR")]
    swing = spring(scale(drive, -1 / 20.0), 1.05, 0.22, 1.0, c.loop)
    c.addto("ParamWristR", [soft(a * gain * 6, 0.3) * b for a, b in zip(swing, low)])


def stance(c, k=1.0):
    """Yukata resting pose: head a little tilted, body turned a touch, the fan hand held in."""
    c.addto("ParamAngleZ", [2.5 * k] * c.n)
    c.addto("ParamAngleX", [-2.0 * k] * c.n)
    c.addto("ParamBodyAngleX", [-1.2 * k] * c.n)
    c.addto("ParamArmR", [-0.04 * k] * c.n)


def eyes(c, times, **kw):
    c.put("ParamEyeLOpen", blink_track(c.n, times, **kw))
    c.put("ParamEyeROpen", shift(c.get("ParamEyeLOpen"), 0.02, c.loop))


def lids(c, keys):
    """Lower the lids (0 open .. 1 closed) on top of the blinks."""
    lt = monotone(keys, c.n, c.duration if c.loop else None)
    for pid in ("ParamEyeLOpen", "ParamEyeROpen"):
        c.put(pid, [min(a, 1 - b) for a, b in zip(c.get(pid), lt)])


# ---------------------------------------------------------------- clips

def idle_01():
    c = Clip("idle_01", 9.0, True)
    T = c.duration
    c.keys("ParamAngleX", [(0, 0), (1.8, 3.6), (3.6, 6.6), (5.2, 2.0), (6.8, -4.2), (8.0, -2.4), (T, 0)])
    c.keys("ParamAngleY", [(0, 0), (2.4, 1.6), (4.8, -0.4), (6.6, -2.0), (T, 0)])
    c.keys("ParamAngleZ", [(0, 0), (2.2, 2.8), (4.6, 0.6), (6.8, -1.6), (T, 0)])
    c.keys("ParamBodyAngleZ", [(0, 0), (2.8, 1.4), (6.2, -1.2), (T, 0)])
    c.keys("ParamWeightShift", [(0, 0), (2.6, 0.36), (4.4, 0.32), (6.6, -0.34), (8.0, -0.26), (T, 0)])
    c.put("ParamBreath", [0.36 * (1 - math.cos(2 * math.pi * f / FPS / 3.0)) for f in range(c.n)])
    c.keys("ParamMouthForm", [(0, 0.22), (4.5, 0.32), (T, 0.22)])
    c.keys("ParamEyeLSmile", [(0, 0.12), (4.4, 0.22), (T, 0.12)])
    c.put("ParamEyeRSmile", c.get("ParamEyeLSmile"))
    c.keys("ParamCheek", [(0, 0.08), (4.5, 0.14), (T, 0.08)])
    c.keys("ParamEyeBallX", [(0, 0), (1.6, 0.18), (3.4, 0.3), (5.4, 0.04), (6.8, -0.22), (T, 0)])
    c.keys("ParamEyeBallY", [(0, -0.05), (3.0, 0.02), (6.4, -0.14), (T, -0.05)])
    for pid, parts in {
        # v10's small head drift (two rates) keeps the hair moving enough for its tips to trail the roots visibly.
        "ParamAngleX": [(0.6, 0.33, 0.4), (0.3, 0.44, 1.9)], "ParamAngleY": [(0.5, 0.22, 1.1), (0.25, 0.44, 0.2)],
        "ParamAngleZ": [(0.45, 0.22, 2.0)], "ParamBodyAngleX": [(0.35, 0.22, 0.9)],
        "ParamArmR": [(0.02, 0.33, 2.5)], "ParamArmL": [(0.02, 0.33, 0.3)],
        "ParamWristR": [(0.1, 0.44, 0.7)],  # the fan sways from the fingers
    }.items():
        c.micro(pid, parts)
    stance(c)
    mv.constants(c)
    mv.secondary(c, hair_gain=0.85)
    dangle(c)
    eyes(c, [2.0, 6.2, 6.5])
    lids(c, [(0, 0.08), (4.4, 0.14), (T, 0.08)])  # soft, slightly lowered gaze
    finish(c)
    return c


def idle_02():
    c = Clip("idle_02", 10.5, True)
    T = c.duration
    up, fan0, fan1, look, boom, boom2, back, down = 0.9, 1.8, 4.0, 4.45, 5.1, 6.7, 7.8, 8.6
    ek = ([(0, 0.03), (up, 0.03), (up + 0.6, FAN_E), (fan0 - 0.1, FAN_E)] + strokes(fan0, fan1, 0.6, 0.9, 1.0)
          + [(fan1 + 0.2, FAN_E), (back, FAN_E), (down, 0.03), (T, 0.03)])
    c.keys("ParamElbowR", ek)
    c.keys("ParamArmR", [(0, 0), (up, 0.0), (up + 0.6, FAN_A), (fan1, FAN_A), (look + 0.4, FAN_A + 0.06), (back, FAN_A + 0.06), (down, 0), (T, 0)])
    c.put("ParamWristR", fan_wrist(c, ek))
    # Fanning: head tilts into the breeze, eyes half closed; then the fireworks up and to the right.
    c.keys("ParamAngleZ", [(0, 0), (up + 0.5, -4.5), (fan1, -5.0), (look + 0.4, 2.0), (back, 2.5), (down + 0.6, 0.5), (T, 0)])
    c.keys("ParamAngleX", [(0, 0), (up + 0.5, -4.0), (fan1, -3.0), (look + 0.5, 6.5), (boom2, 7.5), (back, 5.0), (down + 0.6, 0.5), (T, 0)])
    c.keys("ParamAngleY", [(0, 0), (up + 0.5, -1.5), (fan1, -1.0), (look + 0.5, 9.0), (boom, 9.6), (boom + 0.25, 8.4), (boom2, 9.2), (back, 7.0),
                           (down + 0.6, 0.5), (T, 0)])
    c.keys("ParamBodyAngleZ", [(0, 0), (up + 0.6, -1.4), (fan1, -1.2), (look + 0.6, 1.0), (back, 0.8), (T, 0)])
    c.keys("ParamBodyAngleY", [(0, 0), (look + 0.6, 1.6), (boom, 2.2), (back, 1.2), (down + 0.4, 0), (T, 0)])
    c.keys("ParamWeightShift", [(0, 0), (up + 0.6, -0.25), (fan1, -0.2), (look + 0.6, 0.2), (back, 0.18), (T, 0)])
    c.keys("ParamEyeBallY", [(0, 0), (fan0, -0.2), (fan1, -0.15), (look + 0.35, 0.75), (back, 0.6), (back + 0.4, 0.05), (T, 0)])
    c.keys("ParamEyeBallX", [(0, 0), (fan0, -0.15), (look + 0.35, 0.35), (boom2 - 0.3, 0.2), (boom2, 0.4), (back, 0.3), (back + 0.4, 0), (T, 0)])
    c.keys("ParamEyeLSmile", [(0, 0.1), (fan0, 0.45), (fan1, 0.4), (look, 0.05), (boom, 0.0), (boom + 0.5, 0.6), (boom2 + 0.5, 0.65),
                              (back + 0.3, 0.4), (T, 0.1)])
    c.put("ParamEyeRSmile", c.get("ParamEyeLSmile"))
    c.keys("ParamMouthForm", [(0, 0.25), (fan0, 0.5), (fan1, 0.45), (boom, 0.1), (boom + 0.5, 0.85), (boom2 + 0.5, 0.9), (back + 0.4, 0.5), (T, 0.25)])
    c.keys("ParamMouthOpenY", [(0, 0), (boom - 0.1, 0), (boom + 0.05, 0.3), (boom + 0.4, 0.18), (boom + 0.7, 0.05), (boom2, 0.02), (boom2 + 0.15, 0.22),
                               (boom2 + 0.5, 0.04), (T, 0)])
    c.keys("ParamCheek", [(0, 0.05), (fan0, 0.15), (boom + 0.5, 0.35), (back + 0.4, 0.25), (T, 0.05)])
    c.keys("ParamBrowLY", [(0, 0), (fan0, -0.05), (boom, 0.45), (boom + 0.5, 0.3), (boom2, 0.4), (back + 0.4, 0.1), (T, 0)])
    c.put("ParamBrowRY", c.get("ParamBrowLY"))
    c.put("ParamBreath", [0.38 * (1 - math.cos(2 * math.pi * f / FPS / 3.5)) for f in range(c.n)])
    c.addto("ParamBreath", monotone([(0, 0), (boom - 0.2, 0), (boom, 0.35), (boom + 0.8, 0.1), (T, 0)], c.n, T))
    for pid, parts in {"ParamAngleX": [(0.4, 0.29, 0.1)], "ParamAngleY": [(0.35, 0.19, 0.7)], "ParamArmL": [(0.02, 0.38, 0.6)]}.items():
        c.micro(pid, parts)
    mv.constants(c)
    mv.secondary(c, hair_gain=1.0)
    breeze(c)
    dangle(c)
    eyes(c, [0.5, 4.3, 9.4])
    open_wide = monotone([(0, 0), (boom - 0.1, 0), (boom + 0.05, 0.15), (boom + 0.4, 0.0), (T, 0)], c.n, T)
    c.put("ParamEyeLOpen", [a + b if a > 0.95 else a for a, b in zip(c.get("ParamEyeLOpen"), open_wide)])
    c.put("ParamEyeROpen", [a + b if a > 0.95 else a for a, b in zip(c.get("ParamEyeROpen"), open_wide)])
    lids(c, [(0, 0), (fan0, 0.35), (fan1, 0.3), (look, 0.0), (T, 0)])  # enjoying the breeze
    finish(c)
    return c


def greeting():
    c = Clip("greeting", 4.8, False)
    T = c.duration
    b0, b1, hold, rise, up, f0, f1, down = 0.3, 1.1, 1.7, 2.4, 2.45, 3.0, 3.8, 3.95
    # Ojigi: the body bends, the head follows, eyes close; arms come in close to the body.
    c.keys("ParamBodyAngleY", [(0, 0), (b0, 0.6), (b1, -8.5), (hold, -8.0), (rise, 0.8), (rise + 0.3, 0), (T, 0)])
    c.keys("ParamAngleY", [(0, 0), (b0, 1.2), (b1 + 0.1, -11.0), (hold, -10.4), (rise, 2.2), (rise + 0.35, 0.4), (T, 0)])
    c.keys("ParamArmL", [(0, 0), (b1, -0.09), (hold, -0.08), (rise, 0), (T, 0)])
    c.keys("ParamArmR", [(0, 0), (b1, -0.09), (hold, -0.08), (rise, 0), (up + 0.5, FAN_A), (down, FAN_A), (down + 0.6, 0), (T, 0)])
    # Then the fan comes up for a little wave.
    ek = [(0, 0), (up, 0.02), (up + 0.5, FAN_E)] + strokes(f0, f1, 0.5, 0.9, 1.0) + [(f1 + 0.1, FAN_E), (down, FAN_E), (down + 0.55, 0.03), (T, 0)]
    c.keys("ParamElbowR", ek)
    c.put("ParamWristR", fan_wrist(c, ek))
    c.keys("ParamAngleZ", [(0, 0), (rise, 0.5), (up + 0.5, -5.5), (down, -5.0), (down + 0.6, 0.5), (T, 0)])
    c.keys("ParamAngleX", [(0, 0), (rise, 0), (up + 0.5, -3.0), (down, -2.5), (down + 0.6, 0), (T, 0)])
    c.keys("ParamBodyAngleZ", [(0, 0), (up + 0.5, -1.2), (down, -1.0), (T, 0)])
    c.keys("ParamMouthForm", [(0, 0), (b1, 0.25), (hold, 0.3), (rise, 0.8), (down, 0.75), (T - 0.3, 0.2), (T, 0)])
    c.keys("ParamEyeLSmile", [(0, 0), (rise, 0.45), (down, 0.4), (T - 0.3, 0.05), (T, 0)])
    c.put("ParamEyeRSmile", c.get("ParamEyeLSmile"))
    c.keys("ParamCheek", [(0, 0), (rise, 0.22), (down, 0.2), (T, 0)])
    c.keys("ParamMouthOpenY", [(0, 0), (rise + 0.1, 0), (rise + 0.25, 0.25), (rise + 0.45, 0.08), (rise + 0.65, 0.2), (rise + 0.9, 0.0), (T, 0)])
    c.keys("ParamBrowLY", [(0, 0), (b1, -0.1), (rise, 0.3), (down, 0.2), (T, 0)])
    c.put("ParamBrowRY", c.get("ParamBrowLY"))
    c.keys("ParamBreath", [(0, 0), (b0, 0.4), (b1, 0.1), (rise, 0.6), (T, 0)])
    mv.constants(c)
    mv.secondary(c, hair_gain=1.15)
    breeze(c, 0.18)
    eyes(c, [])
    lids(c, [(0, 0), (b0 + 0.2, 0), (b1 - 0.1, 0.92), (hold, 0.9), (rise - 0.2, 0.0), (T, 0)])
    finish(c)
    return c


def wave():
    c = Clip("wave", 5.8, False)
    T = c.duration
    up, beats0, beats1, down = 0.6, 1.35, 4.1, 4.25
    c.keys("ParamArmL", [(0, 0), (up - 0.25, -0.04), (up + 0.5, 0.64), (up + 0.75, 0.6), (down, 0.61), (down + 0.6, 0.02), (down + 0.85, -0.03), (T - 0.15, 0), (T, 0)])
    # The wrist waves at the v10 limit (+-0.4); the forearm rocks with it 80 ms behind, so the open hand changes angle
    # visibly on every beat instead of reading as a held greeting.
    wave_beats = beats(beats0, beats1, 2.0, 0.4, 0.96)
    c.keys("ParamElbowL", [(0, 0), (up, 0.05), (up + 0.6, 0.95), (up + 0.85, 0.91)]
           + [(t + 0.08, 0.92 + 0.1 * v) for t, v in wave_beats] + [(down, 0.92), (down + 0.55, 0.08), (T - 0.2, 0), (T, 0)])
    c.put("ParamPalmL", [1.0 if up + 0.25 <= f / FPS <= down + 0.5 else 0.0 for f in range(c.n)])
    c.keys("ParamWristL", [(0, 0), (beats0 - 0.15, 0)] + wave_beats + [(beats1 + 0.12, 0), (T, 0)])
    # The fan hand comes in to the waist a little (a demure counter-gesture).
    c.keys("ParamArmR", [(0, 0), (up + 0.6, -0.1), (down, -0.09), (down + 0.8, 0), (T, 0)])
    c.keys("ParamElbowR", [(0, 0), (up + 0.6, 0.14), (down, 0.13), (down + 0.8, 0), (T, 0)])
    c.keys("ParamAngleZ", [(0, 0), (up, 0.8), (up + 0.6, -5.5), (down, -4.8), (down + 0.7, 0.6), (T - 0.2, 0), (T, 0)])
    c.keys("ParamAngleX", [(0, 0), (up, -1.6), (up + 0.6, -3.6), ((beats0 + beats1) / 2, -2.4), (down, 2.2), (down + 0.7, 0.8), (T, 0)])
    c.keys("ParamAngleY", [(0, 0), (up, -1.0), (up + 0.6, 1.4), (down, 0.8), (down + 0.8, -0.3), (T, 0)])
    c.keys("ParamBodyAngleZ", [(0, 0), (up - 0.2, -0.3), (up + 0.6, 2.0), (down, 1.7), (down + 0.7, -0.2), (T - 0.15, 0), (T, 0)])
    c.keys("ParamWeightShift", [(0, 0), (up - 0.2, 0.06), (up + 0.6, -0.36), (down, -0.32), (down + 0.8, 0.03), (T, 0)])
    c.keys("ParamMouthForm", [(0, 0), (up, 0.45), (up + 0.6, 0.8), (down, 0.72), (down + 0.9, 0.2), (T, 0)])
    c.keys("ParamEyeLSmile", [(0, 0), (up + 0.5, 0.38), (down, 0.32), (down + 0.9, 0.05), (T, 0)])
    c.put("ParamEyeRSmile", c.get("ParamEyeLSmile"))
    c.keys("ParamCheek", [(0, 0), (up + 0.6, 0.2), (down, 0.2), (down + 0.8, 0.0), (T, 0)])
    c.keys("ParamMouthOpenY", [(0, 0), (beats0 - 0.1, 0), (beats0 + 0.05, 0.25), (beats0 + 0.25, 0.07), (beats0 + 0.45, 0.2), (beats0 + 0.75, 0.0), (T, 0)])
    c.keys("ParamBrowLY", [(0, 0), (up + 0.4, 0.28), (down, 0.2), (down + 0.8, 0), (T, 0)])
    c.put("ParamBrowRY", c.get("ParamBrowLY"))
    c.keys("ParamBreath", [(0, 0), (up + 0.4, 0.55), (down, 0.35), (T, 0)])
    c.micro("ParamAngleX", [(0.45, 0.4, 0.3)])
    c.micro("ParamAngleY", [(0.3, 0.33, 1.2)])
    mv.constants(c)
    mv.secondary(c, hair_gain=1.1)
    dangle(c, 0.08)
    eyes(c, [up - 0.1, down + 0.3])
    finish(c)
    return c


def tap():
    c = Clip("tap", 2.4, False)
    T = c.duration
    c.keys("ParamAngleZ", [(0, 0), (0.12, 2.4), (0.42, -1.2), (0.7, -5.4), (0.95, -4.8), (1.6, -2.8), (2.15, 0.3), (T, 0)])
    c.keys("ParamAngleY", [(0, 0), (0.1, 2.0), (0.35, -2.4), (0.65, -1.2), (1.2, 0.6), (T, 0)])
    c.keys("ParamAngleX", [(0, 0), (0.15, 1.4), (0.6, -2.6), (1.4, 1.0), (T, 0)])
    c.keys("ParamBodyAngleY", [(0, 0), (0.1, 1.6), (0.35, -0.8), (0.6, 0.4), (1.0, 0), (T, 0)])
    c.keys("ParamWeightShift", [(0, 0), (0.12, 0.1), (0.6, -0.2), (1.6, -0.1), (T, 0)])
    lift = [(0, 0), (0.1, 0.0), (0.28, 0.1), (0.9, 0.07), (1.6, 0.02), (T, 0)]
    c.keys("ParamArmL", lift)
    c.keys("ParamArmR", [(t + 0.05, v * 0.9) if 0 < t < T else (t, v) for t, v in lift])
    c.keys("ParamElbowR", [(0, 0), (0.15, 0.0), (0.35, 0.18), (0.9, 0.12), (1.5, 0.02), (T, 0)])
    c.keys("ParamWristR", [(0, 0), (0.12, -0.35), (0.3, 0.32), (0.5, -0.2), (0.75, 0.12), (1.1, 0), (T, 0)])  # the fan flicks
    c.keys("ParamEyeLSmile", [(0, 0), (0.3, 0.55), (0.6, 0.8), (1.3, 0.75), (2.0, 0.08), (T, 0)])
    c.put("ParamEyeRSmile", c.get("ParamEyeLSmile"))
    c.keys("ParamMouthForm", [(0, 0), (0.25, 0.65), (0.55, 0.95), (1.4, 0.88), (2.1, 0.12), (T, 0)])
    c.keys("ParamMouthOpenY", [(0, 0), (0.15, 0.22), (0.4, 0.08), (0.6, 0.18), (0.9, 0.06), (1.3, 0.0), (T, 0)])
    c.keys("ParamCheek", [(0, 0), (0.4, 0.3), (1.4, 0.32), (2.1, 0.04), (T, 0)])
    c.keys("ParamBrowLY", [(0, 0), (0.1, 0.45), (0.5, 0.2), (1.5, 0.1), (T, 0)])
    c.put("ParamBrowRY", c.get("ParamBrowLY"))
    c.keys("ParamBreath", [(0, 0), (0.15, 0.55), (0.9, 0.35), (T, 0)])
    mv.constants(c)
    mv.secondary(c, hair_gain=1.1)
    eyes(c, [0.04], close=0.05, hold=0.03, open_=0.1)
    finish(c)
    return c


def nod():
    c = Clip("nod", 1.8, False)
    c.keys("ParamAngleY", [(0, 0), (0.18, 2.0), (0.55, -11.0), (0.68, -10.4), (1.0, 2.6), (1.26, -1.0), (1.55, 0.3), (1.8, 0)])
    c.keys("ParamAngleZ", [(0, 0), (0.5, 1.8), (1.0, 0.6), (1.8, 0)])
    c.keys("ParamBodyAngleY", [(0, 0), (0.6, -1.6), (1.0, 0.4), (1.8, 0)])
    c.keys("ParamMouthForm", [(0, 0), (0.4, 0.38), (1.2, 0.36), (1.8, 0)])
    c.keys("ParamEyeLSmile", [(0, 0), (0.5, 0.3), (1.2, 0.26), (1.8, 0)])
    c.put("ParamEyeRSmile", c.get("ParamEyeLSmile"))
    c.keys("ParamBrowLY", [(0, 0), (0.2, 0.15), (0.6, -0.1), (1.8, 0)])
    c.put("ParamBrowRY", c.get("ParamBrowLY"))
    mv.constants(c)
    mv.secondary(c, hair_gain=1.0)
    dangle(c)
    eyes(c, [0.42], close=0.08, hold=0.14, open_=0.18, depth=0.9)
    finish(c)
    return c


def look(side):
    c = Clip("look_" + side, 4.5, False)
    s = -1 if side == "L" else 1
    T = c.duration
    c.keys("ParamEyeBallX", [(0, 0), (0.12, 0), (0.32, 0.8 * s), (0.9, 0.45 * s), (2.6, 0.5 * s), (3.0, -0.1 * s), (3.4, 0), (T, 0)])
    c.keys("ParamAngleX", [(0, 0), (0.25, 0.5 * -s), (1.0, 11.0 * s), (1.2, 10.4 * s), (2.0, 10.8 * s), (2.9, 10.0 * s), (3.7, -0.7 * s), (4.1, 0.2 * s), (T, 0)])
    c.keys("ParamAngleZ", [(0, 0), (1.0, 2.0 * s), (2.9, 1.6 * s), (3.7, 0.2 * s), (T, 0)])  # a curious tilt toward the side
    c.keys("ParamAngleY", [(0, 0), (0.6, 1.4), (1.4, 0.6), (2.6, 1.4), (3.5, -0.5), (T, 0)])
    c.keys("ParamBodyAngleX", [(0, 0), (0.35, 0), (1.2, 2.2 * s), (2.9, 2.0 * s), (3.9, 0), (T, 0)])
    c.keys("ParamWeightShift", [(0, 0), (0.4, 0), (1.2, 0.14 * s), (3.0, 0.12 * s), (3.9, 0), (T, 0)])
    c.keys("ParamMouthForm", [(0, 0), (1.0, 0.3), (2.6, 0.32), (3.8, 0.06), (T, 0)])
    c.keys("ParamBrowLY", [(0, 0), (0.4, 0.22), (1.4, 0.06), (T, 0)])
    c.put("ParamBrowRY", c.get("ParamBrowLY"))
    c.micro("ParamAngleY", [(0.3, 0.4, 0.5)])
    mv.constants(c)
    mv.secondary(c, hair_gain=1.1)
    dangle(c, 0.08)
    eyes(c, [0.38, 3.1])
    finish(c)
    return c


def happy():
    c = Clip("happy", 3.4, False)
    T = c.duration
    up, f0, f1, down = 0.1, 0.5, 2.3, 2.45
    ek = [(0, 0), (up, 0.02), (up + 0.38, FAN_E)] + strokes(f0, f1, 0.4, 0.9, 1.0) + [(f1 + 0.1, FAN_E), (down, FAN_E), (down + 0.5, 0.03), (T, 0)]
    c.keys("ParamElbowR", ek)
    c.keys("ParamArmR", [(0, 0), (up + 0.38, FAN_A), (down, FAN_A), (down + 0.55, 0), (T, 0)])
    c.put("ParamWristR", fan_wrist(c, ek, lag=0.05))
    c.keys("ParamBodyAngleY", [(0, 0), (0.2, -1.0), (0.45, 1.2), (0.7, -1.2), (0.95, 1.0), (1.2, -0.8), (1.5, 0.6), (1.8, -0.4), (2.2, 0.2), (T, 0)])
    c.keys("ParamBodyAngleZ", [(0, 0), (0.5, -1.4), (1.2, -1.0), (1.9, -0.6), (2.6, 0), (T, 0)])
    c.keys("ParamAngleZ", [(0, 0), (0.25, -2.0), (0.75, -7.0), (1.4, -6.2), (2.1, -4.0), (2.8, 0.4), (T, 0)])
    c.keys("ParamAngleY", [(0, 0), (0.2, -1.4), (0.45, 2.4), (0.7, -1.2), (0.95, 2.0), (1.4, 0.8), (T, 0)])
    c.keys("ParamAngleX", [(0, 0), (0.6, -3.0), (1.6, -1.6), (2.6, 0.4), (T, 0)])
    c.keys("ParamArmL", [(0, 0), (0.3, 0.08), (1.3, 0.07), (2.0, 0.03), (2.6, 0), (T, 0)])
    c.keys("ParamEyeLSmile", [(0, 0), (0.25, 0.7), (0.5, 0.95), (2.1, 0.85), (2.8, 0.1), (T, 0)])
    c.put("ParamEyeRSmile", c.get("ParamEyeLSmile"))
    c.keys("ParamMouthForm", [(0, 0), (0.2, 0.9), (0.5, 1.0), (2.2, 0.92), (2.9, 0.15), (T, 0)])
    c.keys("ParamMouthOpenY", [(0, 0), (0.2, 0.3), (0.38, 0.1), (0.55, 0.36), (0.75, 0.12), (0.95, 0.3), (1.2, 0.1), (1.6, 0.2), (2.2, 0.02), (T, 0)])
    c.keys("ParamCheek", [(0, 0), (0.4, 0.4), (2.0, 0.42), (2.8, 0.06), (T, 0)])
    c.keys("ParamBrowLY", [(0, 0), (0.3, 0.35), (2.0, 0.26), (2.8, 0), (T, 0)])
    c.put("ParamBrowRY", c.get("ParamBrowLY"))
    c.keys("ParamBreath", [(0, 0), (0.3, 0.7), (1.4, 0.5), (T, 0)])
    mv.constants(c)
    mv.secondary(c, hair_gain=1.2)
    breeze(c, 0.28)
    eyes(c, [2.55])
    lids(c, [(0, 0), (0.4, 0.55), (2.1, 0.5), (2.6, 0), (T, 0)])  # laughing eyes
    finish(c)
    return c


def shy():
    c = Clip("shy", 4.1, False)
    T = c.duration
    up, peek, hide, down = 0.15, 2.3, 2.85, 3.35
    # The fan comes up close beside the face; she turns into it, then peeks out once.
    c.keys("ParamElbowR", [(0, 0), (up, 0.02), (up + 0.4, 0.98), (up + 0.55, 0.95), (down, 0.95), (down + 0.5, 0.03), (T, 0)])
    c.keys("ParamArmR", [(0, 0), (up + 0.4, -0.3), (peek, -0.28), (peek + 0.2, -0.22), (hide, -0.3), (down, -0.29), (down + 0.55, 0), (T, 0)])
    c.keys("ParamWristR", [(0, 0), (up + 0.45, 0.4), (peek, 0.38), (peek + 0.2, 0.24), (hide, 0.4), (down, 0.36), (down + 0.4, 0), (T, 0)])
    c.keys("ParamAngleX", [(0, 0), (up + 0.5, -9.0), (peek, -8.0), (peek + 0.25, -3.0), (hide, -8.6), (down, -8.0), (T - 0.3, 0.2), (T, 0)])
    c.keys("ParamAngleY", [(0, 0), (0.25, 1.4), (0.9, -9.0), (peek, -8.4), (peek + 0.25, -3.0), (hide, -8.8), (down, -8.0), (T - 0.25, 0.3), (T, 0)])
    c.keys("ParamAngleZ", [(0, 0), (0.9, -6.5), (peek, -6.0), (peek + 0.25, -3.0), (hide, -6.2), (down, -5.4), (T - 0.2, 0.3), (T, 0)])
    c.keys("ParamEyeBallX", [(0, 0), (0.6, -0.4), (peek, -0.35), (peek + 0.15, 0.3), (hide, -0.35), (down + 0.3, 0), (T, 0)])
    c.keys("ParamEyeBallY", [(0, 0), (0.7, -0.3), (peek, -0.25), (peek + 0.15, 0.3), (hide, -0.25), (down + 0.3, 0), (T, 0)])
    c.keys("ParamBodyAngleZ", [(0, 0), (0.9, -1.2), (down, -1.0), (T - 0.2, 0), (T, 0)])
    c.keys("ParamBodyAngleX", [(0, 0), (0.9, -2.0), (down, -1.8), (T - 0.2, 0), (T, 0)])
    c.keys("ParamWeightShift", [(0, 0), (0.8, -0.3), (down, -0.26), (T - 0.15, 0), (T, 0)])
    c.keys("ParamArmL", [(0, 0), (0.7, -0.1), (down, -0.09), (T - 0.2, 0), (T, 0)])
    c.keys("ParamCheek", [(0, 0), (0.5, 0.45), (1.1, 0.85), (down, 0.8), (T - 0.2, 0.06), (T, 0)])
    c.keys("ParamMouthForm", [(0, 0), (0.6, 0.3), (1.2, 0.45), (peek + 0.2, 0.7), (down, 0.45), (T - 0.2, 0.02), (T, 0)])
    c.keys("ParamBrowLY", [(0, 0), (0.6, -0.25), (peek + 0.2, 0.15), (hide, -0.2), (T - 0.2, 0), (T, 0)])
    c.put("ParamBrowRY", c.get("ParamBrowLY"))
    c.keys("ParamBrowLAngle", [(0, 0), (0.7, 0.32), (down, 0.26), (T - 0.2, 0), (T, 0)])
    c.put("ParamBrowRAngle", c.get("ParamBrowLAngle"))
    c.keys("ParamBreath", [(0, 0), (1.0, 0.45), (peek, 0.7), (hide, 0.3), (T, 0)])
    c.micro("ParamAngleZ", [(0.3, 0.45, 0.4)])
    mv.constants(c)
    mv.secondary(c, hair_gain=1.0)
    eyes(c, [0.55, hide + 0.1], depth=0.95)
    lids(c, [(0, 0), (0.9, 0.2), (peek, 0.18), (peek + 0.15, 0.0), (hide, 0.18), (down + 0.3, 0), (T, 0)])
    finish(c)
    return c


def blink():
    c = Clip("blink", 0.42, False)
    c.put("ParamEyeLOpen", blink_track(c.n, [0.03], close=0.08, hold=0.05, open_=0.2))
    c.put("ParamEyeROpen", shift(c.get("ParamEyeLOpen"), 0.015, False))
    c.keys("ParamBrowLY", [(0, 0), (0.12, -0.08), (0.42, 0)])
    c.put("ParamBrowRY", c.get("ParamBrowLY"))
    c.keys("ParamAngleY", [(0, 0), (0.12, -0.4), (0.42, 0)])
    mv.constants(c)
    mv.secondary(c, hair_gain=0.25)
    finish(c)
    return c


CLIPS = [(idle_01, 0.5, 0.5), (idle_02, 0.5, 0.5), (wave, 0.22, 0.22), (greeting, 0.22, 0.22), (tap, 0.18, 0.2),
         (blink, 0.025, 0.025), (nod, 0.2, 0.2), (lambda: look("L"), 0.22, 0.24), (lambda: look("R"), 0.22, 0.24),
         (happy, 0.2, 0.22), (shy, 0.22, 0.24)]


def main():
    fades = {}
    for make, fin, fout in CLIPS:
        clip = make()
        data = mv.encode(clip, fin, fout)
        with open(os.path.join(OUT, clip.name + ".motion3.json"), "w", encoding="utf-8") as f:
            json.dump(data, f, separators=(",", ":"))
        fades[clip.name] = (fin, fout)
        # Self-check: loops close, reactions start and end at the defaults, every value inside its range.
        for c in data["Curves"]:
            seg = c["Segments"]
            lo, d, hi = PARAMS[c["Id"]]
            vals = [seg[1]] + seg[4::3] if len(seg) > 5 else [seg[1], seg[4]]
            assert all(lo - 1e-3 <= v <= hi + 1e-3 for v in vals), (clip.name, c["Id"])
            if clip.loop:
                assert abs(vals[0] - vals[-1]) < 1e-3, (clip.name, c["Id"])
            elif c["Id"] not in ("ParamPosture", "ParamAsaBalance"):
                assert abs(vals[0] - d) < 1e-3 and abs(vals[-1] - d) < 1e-3, (clip.name, c["Id"])
        print("%-9s %5.2fs loop=%-5s curves=%d" % (clip.name, clip.duration, clip.loop, data["Meta"]["CurveCount"]))
    model_path = os.path.join(OUT, "..", "Asa.model3.json")
    with open(model_path, encoding="utf-8") as f:
        model = json.load(f)
    for group in model["FileReferences"]["Motions"].values():
        for entry in group:
            name = os.path.basename(entry["File"]).replace(".motion3.json", "")
            if name in fades:
                entry["FadeInTime"], entry["FadeOutTime"] = fades[name]
    with open(model_path, "w", encoding="utf-8") as f:
        json.dump(model, f, indent=2, ensure_ascii=False)
        f.write("\n")


if __name__ == "__main__":
    main()

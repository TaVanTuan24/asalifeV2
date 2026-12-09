"""Build Asa's chat emotions: 15 tags, each a full-body motion plus a face expression.

The body acts, the face follows: every emotion moves the whole figure (lean, turn, slump, knees, both arms),
not just the head. The motions leave the face (eye smile, brows, mouth, cheek) at its default, so the
expression picked for the reply owns the face and the voice owns the mouth. Two motions key the mouth
themselves, laugh's breath pulses and sleepy's yawn, since an expression cannot pulse. Motions still key blinks
(Cubism's blink updater is off while a motion plays) and gaze leads (eyes lead the head).

Ranges come from a pose sweep of the rig on device (output/asa_emotions/qa/rig_sweep_*.png), far wider than
the v10 idle limits: head yaw +-25, pitch -25..15, roll +-15; body +-10 on all three axes; weight shift and
both arms over their full range. What the rig cannot do: bring a hand across the body (to the chest, face,
hips or into folded arms). Bending the elbow folds the forearm up at a broken-looking angle and an arm swung
past ~0.45 reads as a stiff T-pose, so the emotions never key the elbow and keep the arms between tucked (-1)
and slightly out (0.4): the body, head, knees and wrists carry the gesture. main() asserts both limits.

Reuses the v10 builder (output/asa_hair_v10/source/animation_tools/build-motion-v10.py), which reproduces
the shipped motions byte for byte: same splines, chain offsets, hair/ribbon/skirt springs.

Usage: python build_emotions.py <out_dir>    -> <out_dir>/expressions, <out_dir>/motions, emotions.json, files.json
(files.json, the sha256 of every staged expression and motion, is written last: install_emotions.py refuses staging
without it or when those files differ; emotions.json itself is not hashed)
"""
import hashlib
import importlib.util
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
V10 = os.path.join(HERE, "..", "asa_hair_v10", "source", "animation_tools", "build-motion-v10.py")
spec = importlib.util.spec_from_file_location("v10", V10)
bm = importlib.util.module_from_spec(spec)  # type: ignore[arg-type]
spec.loader.exec_module(bm)  # type: ignore[union-attr]

# Swept on device: clean deformation over these ranges.
bm.LIMITS.update({
    "ParamAngleX": (-25, 25), "ParamAngleY": (-25, 15), "ParamAngleZ": (-15, 15),
    "ParamBodyAngleX": (-10, 10), "ParamBodyAngleY": (-10, 10), "ParamBodyAngleZ": (-10, 10),
    "ParamWeightShift": (-1, 1), "ParamFreeKnee": (-0.8, 0.8),
    "ParamWristL": (-1, 1), "ParamWristR": (-1, 1),
})
bm.ARM_SWAY = 1.0  # arms use their full range in every emotion

ELBOW_MAX, ARM_MAX = 0.12, 0.4

FACE = ("ParamEyeLSmile", "ParamEyeRSmile", "ParamBrowLY", "ParamBrowRY", "ParamBrowLAngle", "ParamBrowRAngle",
        "ParamMouthForm", "ParamMouthOpenY", "ParamCheek")


# ---------------------------------------------------------------- expressions

EXP_ORDER = ("MouthForm", "MouthOpenY", "EyeLSmile", "EyeRSmile", "EyeBallX", "EyeBallY", "BrowLY", "BrowRY",
             "BrowLAngle", "BrowRAngle", "Cheek")

# New faces, plus the shipped happy, surprised and think retuned (smaller mouth, softer gaze) so a reinstall
# reproduces them; neutral, smile, shy and sad ship untouched.
# name: (added values, eye-open multiplier). Unlisted params add 0, as in the shipped exp3 files.
EXPRESSIONS = {
    # Laugh's mouth pulses with her breath in the motion, so the face adds no opening of its own.
    "happy": ({"MouthForm": 1, "MouthOpenY": 0.22, "EyeLSmile": 1, "EyeRSmile": 1, "BrowLY": 0.35, "BrowRY": 0.35,
               "Cheek": 0.35}, 0.75),
    "surprised": ({"MouthOpenY": 0.3, "BrowLY": 0.9, "BrowRY": 0.9}, 1.25),
    "think": ({"MouthForm": -0.45, "EyeBallX": 0.25, "EyeBallY": 0.2, "BrowLY": 0.6, "BrowRY": -0.15,
               "BrowLAngle": 0.3}, 1),
    "laugh": ({"MouthForm": 1, "EyeLSmile": 1, "EyeRSmile": 1, "BrowLY": 0.3, "BrowRY": 0.3,
               "Cheek": 0.5}, 0.55),
    "love": ({"MouthForm": 0.8, "MouthOpenY": 0.1, "EyeLSmile": 0.7, "EyeRSmile": 0.7, "BrowLY": 0.15,
              "BrowRY": 0.15, "BrowLAngle": -0.2, "BrowRAngle": -0.2, "Cheek": 0.9}, 0.85),
    # The fringe hides most of the brows, so sorry leans on the eyes and mouth.
    "sorry": ({"MouthForm": -0.5, "EyeBallY": -0.45, "BrowLY": -0.1, "BrowRY": -0.1, "BrowLAngle": -0.75,
               "BrowRAngle": -0.75, "Cheek": 0.2}, 0.65),
    "pout": ({"MouthForm": -0.8, "EyeBallX": 0.4, "BrowLY": -0.35, "BrowRY": -0.35, "BrowLAngle": 0.55,
              "BrowRAngle": 0.55, "Cheek": 0.45}, 0.85),
    # A lopsided, knowing smile: the uneven eye smile sets it apart from happy.
    "proud": ({"MouthForm": 0.85, "EyeLSmile": 0.35, "EyeRSmile": 0.05, "BrowLY": 0.35, "BrowRY": 0.35,
               "BrowLAngle": 0.3, "BrowRAngle": 0.3}, 0.7),
    "disagree": ({"MouthForm": -0.25}, 1.0),  # lips pressed, no opening: "no, no"
    "sleepy": ({"EyeBallY": -0.2, "BrowLY": -0.3, "BrowRY": -0.3, "BrowLAngle": -0.3, "BrowRAngle": -0.3}, 0.4),
}


def expression(values, eye):
    params = [{"Id": "Param" + k, "Value": values.get(k, 0), "Blend": "Add"} for k in EXP_ORDER]
    params += [{"Id": "ParamEyeLOpen", "Value": eye, "Blend": "Multiply"},
               {"Id": "ParamEyeROpen", "Value": eye, "Blend": "Multiply"}]
    return {"Type": "Live2D Expression", "FadeInTime": 0.3, "FadeOutTime": 0.3, "Parameters": params}


# ---------------------------------------------------------------- motions

def body_only(clip, keep=()):
    for pid in FACE:
        if pid not in keep:
            clip.put(pid, [bm.PARAMS[pid][1]] * clip.n)


def reaction(name, duration, keys, blinks, hair_gain=1.0, micro=None, lids=None, keep=()):
    """keys: {param: [(t, v)]}. lids: [(t, amount)] lowers both eyelids by amount (on top of blinks)."""
    c = bm.Clip(name, duration, False)
    for pid, k in keys.items():
        c.keys(pid, k)
    for pid, parts in (micro or {}).items():
        c.micro(pid, parts)
    bm.constants(c)
    bm.secondary(c, hair_gain=hair_gain)
    for side in "LR":  # the spring's elbow follow-through stays a soft lag, never a fold
        c.put("ParamElbow" + side, [min(v, ELBOW_MAX) for v in c.get("ParamElbow" + side)])
        # the shoulder follow-through adds to the authored arm, so the ceiling is applied after it
        c.put("ParamArm" + side, [min(max(v, -1.0), ARM_MAX) for v in c.get("ParamArm" + side)])
    eyes = bm.blink_track(c.n, blinks)
    if lids:
        low = bm.monotone(lids, c.n)
        eyes = [min(a, 1 - b) for a, b in zip(eyes, low)]
    c.put("ParamEyeLOpen", eyes)
    c.put("ParamEyeROpen", bm.shift(eyes, 0.02, False))
    body_only(c, keep)
    bm.finish(c)
    return c


def osc(t0, period, amps, center=0.0):
    """Alternating swings about center from t0: center+a0, center-a1, center+a2 ... then back to center."""
    out = [(t0 + i * period, center + (a if i % 2 == 0 else -a)) for i, a in enumerate(amps)]
    return out + [(t0 + len(amps) * period, center)]


def later(keys, dt):
    """The same keys dt seconds later (both ends stay put): the second arm trails the first."""
    first, last = keys[0][0], keys[-1][0]
    return [(t if t in (first, last) else t + dt, v) for t, v in keys]


def happy():
    T = 3.4
    arm = [(0, 0), (0.2, -0.1), (0.45, 0.35), (1.6, 0.3), (2.2, 0.02), (T, 0)]
    return reaction("happy_body", T, {
        "ParamFreeKnee": [(0, 0)] + osc(0.15, 0.25, [0.5, 0.5, 0.55, 0.4, 0.3, 0.15]) + [(T, 0)],
        "ParamArmL": arm, "ParamArmR": later(arm, 0.05),
        "ParamWristL": [(0, 0)] + osc(0.6, 0.2, [0.5, 0.5, 0.4, 0.3]) + [(T, 0)],
        "ParamWristR": [(0, 0)] + osc(0.65, 0.2, [-0.5, -0.5, -0.4, -0.3]) + [(T, 0)],
        "ParamBodyAngleZ": [(0, 0), (0.5, 6), (1.1, -6), (1.7, 5), (2.3, -2), (2.9, 0), (T, 0)],
        "ParamAngleZ": [(0, 0), (0.55, 9), (1.15, -9), (1.75, 7), (2.35, -2), (2.95, 0), (T, 0)],
        "ParamAngleY": [(0, 0), (0.2, -3), (0.5, 10), (1.6, 8), (2.4, 1), (T, 0)],
        "ParamBodyAngleY": [(0, 0), (0.2, -3), (0.5, 6), (1.6, 5), (2.4, 0), (T, 0)],
        "ParamWeightShift": [(0, 0), (0.5, 0.6), (1.1, -0.6), (1.7, 0.4), (2.4, 0), (T, 0)],
        "ParamBreath": [(0, 0), (0.4, 0.9), (1.8, 0.6), (T, 0)],
    }, [2.6], hair_gain=1.25)


def laugh():
    T = 3.6
    return reaction("laugh", T, {
        # Throws her head back, then doubles over, shoulders shaking all the while.
        "ParamBodyAngleY": [(0, 0), (0.25, -2), (0.6, 9), (1.4, 7), (1.8, -6), (2.3, -4), (2.9, 1), (T, 0)],
        "ParamAngleY": [(0, 0), (0.25, -3), (0.6, 14), (1.4, 10), (1.8, -15), (2.3, -10), (2.9, 2), (T, 0)],
        "ParamAngleZ": [(0, 0), (0.6, 8), (1.4, 6), (1.9, -6), (2.5, -4), (3.1, 0), (T, 0)],
        "ParamBodyAngleZ": [(0, 0)] + osc(0.6, 0.11, [2.5, 2.5, 2.4, 2.2, 2.0, 1.8, 1.6, 1.4, 1.2, 1.0, 0.8, 0.6, 0.4])
        + [(T, 0)],
        "ParamArmR": [(0, 0), (0.5, -0.7), (2.6, -0.65), (3.2, 0), (T, 0)],
        "ParamArmL": [(0, 0), (0.4, -0.4)] + osc(0.6, 0.11, [0.12, 0.12, 0.11, 0.1, 0.09, 0.08, 0.06, 0.04], -0.4)
        + [(2.8, -0.35), (3.3, 0), (T, 0)],
        "ParamBreath": [(0, 0)] + osc(0.5, 0.22, [0.4, 0.4, 0.35, 0.3, 0.25, 0.2, 0.1], 0.5) + [(T, 0)],
        "ParamWeightShift": [(0, 0), (0.6, 0.5), (1.8, -0.4), (2.9, 0), (T, 0)],
        # "Ha-ha-ha" on the breath beats, 0.22..0.35 open; the voice takes the mouth over while speaking.
        "ParamMouthOpenY": [(0, 0), (0.4, 0.22)] + osc(0.5, 0.22, [0.065] * 7, 0.285) + [(2.9, 0.15), (3.3, 0), (T, 0)],
    }, [3.05], hair_gain=1.2, keep=("ParamMouthOpenY",))


def shy():
    T = 4.0
    tuck = [(0, 0), (0.6, -0.9), (3.3, -0.85), (3.9, 0), (T, 0)]
    return reaction("shy_body", T, {
        # Turns away with arms tucked in, twisting from side to side.
        "ParamArmL": tuck, "ParamArmR": later(tuck, 0.06),
        "ParamBodyAngleX": [(0, 0), (0.7, -7), (1.5, -4), (2.3, -8), (3.1, -5), (3.7, 0), (T, 0)],
        "ParamAngleX": [(0, 0), (0.7, -15), (1.5, -10), (2.3, -16), (3.1, -12), (3.7, 0), (T, 0)],
        "ParamAngleY": [(0, 0), (0.7, -12), (3.1, -10), (3.7, 0), (T, 0)],
        "ParamAngleZ": [(0, 0), (0.7, -12), (1.5, -8), (2.3, -13), (3.1, -9), (3.7, 0), (T, 0)],
        "ParamBodyAngleZ": [(0, 0), (0.8, -4), (3.2, -3), (3.8, 0), (T, 0)],
        "ParamWeightShift": [(0, 0), (0.7, -0.7), (1.5, -0.3), (2.3, -0.8), (3.1, -0.4), (3.8, 0), (T, 0)],
        "ParamFreeKnee": [(0, 0), (0.8, 0.5), (3.2, 0.4), (3.8, 0), (T, 0)],
    }, [1.2, 2.9], lids=[(0, 0), (0.8, 0.15), (3.2, 0.12), (3.8, 0), (T, 0)])


def love():
    T = 4.2
    # The head tilt carries it, not the arms: the follow-through lifts these 0.09 to about 0.15.
    wide = [(0, 0), (0.9, 0.09), (3.2, 0.08), (3.9, 0), (T, 0)]
    return reaction("love", T, {
        # Arms ease out a touch and she sways, leaning in.
        "ParamArmL": wide, "ParamArmR": later(wide, 0.08),
        "ParamBodyAngleZ": [(0, 0), (0.9, 7), (1.9, -5), (2.9, 6), (3.7, 0), (T, 0)],
        "ParamAngleZ": [(0, 0), (0.9, 14), (1.9, -8), (2.9, 12), (3.7, 0), (T, 0)],
        "ParamBodyAngleY": [(0, 0), (1.0, -5), (3.2, -4), (3.9, 0), (T, 0)],
        "ParamAngleY": [(0, 0), (1.0, -4), (3.2, -3), (3.9, 0), (T, 0)],
        "ParamWeightShift": [(0, 0), (0.9, 0.7), (1.9, -0.5), (2.9, 0.6), (3.7, 0), (T, 0)],
        "ParamBreath": [(0, 0), (1.2, 0.9), (2.6, 0.5), (T, 0)],
    }, [1.4, 3.3], hair_gain=0.9, lids=[(0, 0), (1.0, 0.1), (3.2, 0.08), (3.9, 0), (T, 0)])


def think():
    T = 4.2
    return reaction("think", T, {
        # Arms drawn in, head tilted, looking up and away, weight on one leg.
        "ParamArmR": [(0, 0), (0.7, -0.55), (3.4, -0.5), (4.0, 0), (T, 0)],
        "ParamArmL": [(0, 0), (0.8, -0.3), (3.4, -0.25), (4.0, 0), (T, 0)],
        "ParamWristR": [(0, 0), (0.9, -0.6), (1.5, -0.4), (1.8, -0.65), (2.1, -0.4), (3.3, -0.5), (4.0, 0), (T, 0)],
        "ParamAngleX": [(0, 0), (0.8, 15), (2.2, 12), (2.6, 18), (3.4, 15), (4.0, 0), (T, 0)],
        "ParamAngleY": [(0, 0), (0.8, 10), (3.4, 8), (4.0, 0), (T, 0)],
        "ParamAngleZ": [(0, 0), (0.9, 12), (2.2, 9), (2.7, 14), (3.4, 12), (4.0, 0), (T, 0)],
        "ParamBodyAngleX": [(0, 0), (0.9, 5), (3.4, 4), (4.0, 0), (T, 0)],
        "ParamBodyAngleZ": [(0, 0), (0.9, -3), (3.4, -2.5), (4.0, 0), (T, 0)],
        "ParamWeightShift": [(0, 0), (0.9, -0.6), (3.4, -0.5), (4.0, 0), (T, 0)],
    }, [2.4], micro={"ParamAngleX": [(0.6, 0.35, 0.3)]})


def surprised():
    T = 3.2
    arm = [(0, 0), (0.12, 0.4), (0.4, 0.35), (1.4, 0.3), (2.3, 0.05), (2.8, 0), (T, 0)]
    return reaction("surprised", T, {
        # Jolts back, arms flaring out from her sides.
        "ParamArmL": arm, "ParamArmR": later(arm, 0.03),
        "ParamBodyAngleY": [(0, 0), (0.12, 10), (0.35, 8), (1.6, 7), (2.6, 0), (T, 0)],
        "ParamAngleY": [(0, 0), (0.12, 15), (0.35, 12), (1.6, 10), (2.6, 0), (T, 0)],
        "ParamFreeKnee": [(0, 0), (0.1, -0.6), (0.4, 0.3), (0.8, -0.1), (1.2, 0), (T, 0)],
        "ParamAngleZ": [(0, 0), (0.3, -3), (1.6, -2), (2.6, 0), (T, 0)],
        "ParamBreath": [(0, 0), (0.12, 1.0), (1.4, 0.8), (2.5, 0.2), (T, 0)],
    }, [1.9], hair_gain=1.3)


def sad():
    T = 4.4
    limp = [(0, 0), (1.3, -0.7), (3.6, -0.65), (4.2, 0), (T, 0)]
    return reaction("sad", T, {
        # Slumps forward, head hanging, arms limp.
        "ParamArmL": limp, "ParamArmR": later(limp, 0.1),
        "ParamBodyAngleY": [(0, 0), (1.3, -8), (3.6, -7), (4.2, 0), (T, 0)],
        "ParamAngleY": [(0, 0), (1.3, -25), (3.6, -22), (4.2, 0), (T, 0)],
        "ParamAngleZ": [(0, 0), (1.4, -8), (3.6, -6), (4.2, 0), (T, 0)],
        "ParamAngleX": [(0, 0), (1.4, -6), (3.6, -5), (4.2, 0), (T, 0)],
        "ParamBodyAngleZ": [(0, 0), (1.4, -5), (3.6, -4), (4.2, 0), (T, 0)],
        "ParamWeightShift": [(0, 0), (1.4, -0.5), (3.6, -0.4), (4.2, 0), (T, 0)],
        "ParamBreath": [(0, 0), (0.9, 1.0), (2.1, 0.0), (T, 0)],
    }, [2.6], hair_gain=0.75, lids=[(0, 0), (1.3, 0.2), (3.6, 0.18), (4.2, 0), (T, 0)])


def sorry():
    T = 3.8
    arm = [(0, 0), (0.8, -0.9), (1.3, -0.85), (2.1, -0.45), (3.0, -0.4), (3.5, 0), (T, 0)]
    return reaction("sorry", T, {
        # A short deep bow with arms tucked, then she looks up at you with an apologetic head tilt.
        "ParamBodyAngleY": [(0, 0), (0.2, 2), (0.8, -10), (1.3, -9.5), (1.9, 0), (T, 0)],
        "ParamAngleY": [(0, 0), (0.2, 3), (0.8, -25), (1.3, -24), (1.9, 2), (2.2, 0), (T, 0)],
        "ParamArmL": arm, "ParamArmR": later(arm, 0.05),
        "ParamAngleZ": [(0, 0), (1.7, 0), (2.3, 10), (3.0, 8), (3.5, 0), (T, 0)],
        "ParamBodyAngleZ": [(0, 0), (1.7, 0), (2.3, 3), (3.0, 2.5), (3.5, 0), (T, 0)],
        # Lifts her eyes against the sorry face's downcast gaze (-0.45) to meet yours.
        "ParamEyeBallY": [(0, 0), (1.6, 0), (2.0, 0.4), (3.0, 0.35), (3.5, 0), (T, 0)],
    }, [2.7], lids=[(0, 0), (0.8, 0.3), (1.3, 0.3), (1.9, 0), (T, 0)])


def pout():
    T = 4.0
    stiff = [(0, 0), (0.5, -1.0), (3.3, -0.95), (3.9, 0), (T, 0)]
    return reaction("pout", T, {
        # Turns her back half away with a stamp, chin up, glances back once, turns away again.
        "ParamBodyAngleX": [(0, 0), (0.15, 2), (0.5, -10), (2.0, -9), (2.3, -3), (2.6, -10), (3.3, -8), (3.9, 0),
                            (T, 0)],
        "ParamAngleX": [(0, 0), (0.15, 3), (0.5, -25), (2.0, -23), (2.3, -6), (2.6, -25), (3.3, -22), (3.9, 0),
                        (T, 0)],
        "ParamAngleY": [(0, 0), (0.5, 10), (2.0, 8), (2.3, 4), (2.6, 10), (3.3, 8), (3.9, 0), (T, 0)],
        "ParamAngleZ": [(0, 0), (0.5, 6), (3.3, 5), (3.9, 0), (T, 0)],
        "ParamArmL": stiff, "ParamArmR": later(stiff, 0.04),
        "ParamWeightShift": [(0, 0), (0.5, -1.0), (3.3, -0.9), (3.9, 0), (T, 0)],
        "ParamFreeKnee": [(0, 0), (0.45, 0), (0.55, 0.7), (0.75, -0.2), (0.95, 0), (T, 0)],
    }, [2.8], hair_gain=1.15)  # the blink comes after the glance back, never over it


def proud():
    T = 3.8
    arm = [(0, 0), (0.7, 0.25), (3.0, 0.22), (3.6, 0), (T, 0)]
    return reaction("proud", T, {
        # Chest out, chin up, weight on one hip, a satisfied nod.
        "ParamBodyAngleY": [(0, 0), (0.2, -2), (0.7, 10), (3.0, 9), (3.6, 0), (T, 0)],
        "ParamAngleY": [(0, 0), (0.2, -3), (0.7, 15), (1.4, 12), (1.7, 15), (3.0, 12), (3.6, 0), (T, 0)],
        "ParamAngleZ": [(0, 0), (0.7, 6), (3.0, 5), (3.6, 0), (T, 0)],
        "ParamAngleX": [(0, 0), (0.7, -6), (3.0, -5), (3.6, 0), (T, 0)],
        "ParamArmL": arm,  # one arm only: a symmetric lift reads as happy
        "ParamWeightShift": [(0, 0), (0.7, 1.0), (3.0, 0.9), (3.6, 0), (T, 0)],
        "ParamBreath": [(0, 0), (0.7, 1.0), (3.0, 0.9), (T, 0)],
    }, [2.3])


def cheer():
    T = 3.8
    arm = [(0, 0), (0.3, -0.2)] + osc(0.6, 0.25, [0.3, 0.3, 0.3, 0.3, 0.3, 0.2], 0.05) + [(T, 0)]
    return reaction("cheer", T, {
        # Hops on bouncing knees, arms swinging out and in with each hop.
        "ParamArmL": arm, "ParamArmR": later(arm, 0.04),
        "ParamWristL": [(0, 0)] + osc(0.6, 0.25, [0.5, 0.5, 0.5, 0.4, 0.3]) + [(T, 0)],
        "ParamWristR": [(0, 0)] + osc(0.65, 0.25, [-0.5, -0.5, -0.5, -0.4, -0.3]) + [(T, 0)],
        "ParamFreeKnee": [(0, 0)] + osc(0.6, 0.25, [0.5, 0.5, 0.5, 0.4, 0.3]) + [(T, 0)],
        "ParamBodyAngleY": [(0, 0)] + osc(0.6, 0.25, [3, 3, 3, 2]) + [(T, 0)],
        "ParamAngleY": [(0, 0), (0.3, -3), (0.6, 10), (2.8, 8), (3.4, 0), (T, 0)],
        "ParamAngleZ": [(0, 0), (0.6, 6), (1.3, -6), (2.0, 5), (2.8, -2), (3.4, 0), (T, 0)],
        "ParamBodyAngleZ": [(0, 0), (0.6, 4), (1.3, -4), (2.0, 3), (2.8, -1), (3.4, 0), (T, 0)],
        "ParamBreath": [(0, 0), (0.6, 1.0), (2.8, 0.7), (T, 0)],
    }, [3.0], hair_gain=1.25)


def sleepy():
    T = 4.8
    arm = [(0, 0), (1.0, 0.4), (2.0, 0.4), (2.6, 0.1), (3.2, -0.5), (4.2, -0.45), (4.7, 0), (T, 0)]
    return reaction("sleepy", T, {
        # Leans back in a stretch with a yawn, then she droops.
        "ParamArmL": arm, "ParamArmR": later(arm, 0.06),
        "ParamBodyAngleY": [(0, 0), (1.2, 8), (2.1, 9), (2.8, -3), (3.4, -6), (4.2, -5), (4.7, 0), (T, 0)],
        "ParamAngleY": [(0, 0), (1.2, 14), (2.1, 15), (2.8, -5), (3.4, -18), (4.2, -15), (4.7, 0), (T, 0)],
        "ParamAngleZ": [(0, 0), (1.2, 6), (2.1, 7), (3.4, -10), (4.2, -8), (4.7, 0), (T, 0)],
        "ParamBodyAngleZ": [(0, 0), (2.1, 1), (3.4, -4), (4.2, -3), (4.7, 0), (T, 0)],
        "ParamBreath": [(0, 0), (1.3, 1.0), (2.2, 0.9), (3.0, 0), (T, 0)],
        # The yawn is the one face key a body motion keeps; the voice still overrides it while speaking.
        "ParamMouthOpenY": [(0, 0), (0.7, 0.1), (1.3, 0.3), (2.1, 0.27), (2.6, 0.03), (T, 0)],
    }, [3.0], hair_gain=0.85, keep=("ParamMouthOpenY",),
        lids=[(0, 0), (1.0, 0.6), (2.2, 0.65), (2.8, 0.2), (3.4, 0.5), (4.3, 0.45), (4.7, 0), (T, 0)])


def agree():
    T = 2.1  # ends with the last nod, so it never idles on a near-neutral pose
    return reaction("agree", T, {
        # Two nods with the body, one arm lifting a little: "OK!"
        "ParamAngleY": [(0, 0), (0.15, 3), (0.45, -20), (0.6, -18), (0.9, 4), (1.15, -14), (1.4, 2), (1.7, 0), (T, 0)],
        "ParamBodyAngleY": [(0, 0), (0.5, -5), (0.95, 1), (1.2, -3.5), (1.5, 0), (T, 0)],
        "ParamArmL": [(0, 0), (0.5, 0.3), (1.2, 0.25), (1.75, 0), (T, 0)],
        "ParamAngleZ": [(0, 0), (0.6, 6), (1.3, 5), (1.8, 0), (T, 0)],
        "ParamWeightShift": [(0, 0), (0.6, 0.4), (1.3, 0.35), (1.8, 0), (T, 0)],
    }, [1.85])


def disagree():
    T = 2.3
    return reaction("disagree", T, {
        # Shakes her head and waves one low hand: "no, no". The hand settles with the last shake.
        "ParamAngleX": [(0, 0), (0.25, -22), (0.55, 22), (0.85, -18), (1.15, 14), (1.45, -6), (1.8, 0), (T, 0)],
        "ParamBodyAngleX": [(0, 0), (0.3, 4), (0.6, -4), (0.9, 3), (1.2, -2), (1.6, 0), (T, 0)],
        "ParamArmR": [(0, 0), (0.3, 0.35), (1.4, 0.3), (1.9, 0), (T, 0)],
        "ParamWristR": [(0, 0)] + osc(0.5, 0.18, [1, 1, 1, 0.9, 0.7, 0.5]) + [(T, 0)],
        "ParamBodyAngleY": [(0, 0), (0.3, 4), (1.4, 3), (1.9, 0), (T, 0)],
        "ParamAngleZ": [(0, 0), (1.2, -4), (1.6, -3), (2.0, 0), (T, 0)],
    }, [1.95], hair_gain=1.2)


# tag: (expression, motion clip, motion group). The neutral reply keeps the idle motion.
EMOTIONS = [
    ("neutral", "neutral", None, "Idle"),
    ("happy", "happy", happy, "HappyBody"),
    ("laugh", "laugh", laugh, "Laugh"),
    ("shy", "shy", shy, "ShyBody"),
    ("love", "love", love, "Love"),
    ("think", "think", think, "Think"),
    ("surprised", "surprised", surprised, "Surprised"),
    ("sad", "sad", sad, "Sad"),
    ("sorry", "sorry", sorry, "Sorry"),
    ("pout", "pout", pout, "Pout"),
    ("proud", "proud", proud, "Proud"),
    ("cheer", "happy", cheer, "Cheer"),
    ("sleepy", "sleepy", sleepy, "Sleepy"),
    ("agree", "smile", agree, "Agree"),
    ("disagree", "disagree", disagree, "Disagree"),
]
FADE_IN, FADE_OUT = 0.25, 0.3
FADE_INS = {"surprised": 0.07}
ARM_CAPS = {"love": 0.15}  # tighter than ARM_MAX where a wide arm would turn the beat into a hug  # a jolt peaks at 0.13 s; the default fade would swallow it


def curve_values(data, pid):
    """Every value in a serialized curve, control points included (a Bezier stays inside its hull)."""
    seg = next(c["Segments"] for c in data["Curves"] if c["Id"] == pid)
    values, i = [seg[1]], 2
    while i < len(seg):
        n = 3 if seg[i] == 1 else 1
        values += seg[i + 2:i + 1 + 2 * n:2]
        i += 1 + 2 * n
    return values


def main(out_dir):
    exp_dir = os.path.join(out_dir, "expressions")
    mot_dir = os.path.join(out_dir, "motions")
    os.makedirs(exp_dir, exist_ok=True)
    os.makedirs(mot_dir, exist_ok=True)
    inventory = os.path.join(out_dir, "files.json")
    if os.path.exists(inventory):  # an interrupted rebuild must not pass for a complete one
        os.remove(inventory)
    for folder in (exp_dir, mot_dir):  # a rebuild leaves no file from an earlier emotion list behind
        for old in os.listdir(folder):
            os.remove(os.path.join(folder, old))
    for name, (values, eye) in EXPRESSIONS.items():
        with open(os.path.join(exp_dir, "exp_%s.exp3.json" % name), "w", encoding="utf-8") as f:
            json.dump(expression(values, eye), f, indent=2)
            f.write("\n")
    manifest = []
    for tag, exp, make, group in EMOTIONS:
        entry = {"tag": tag, "expression": exp, "motionGroup": group}
        if make is not None:
            clip = make()
            fade_in = FADE_INS.get(tag, FADE_IN)
            data = bm.encode(clip, fade_in, FADE_OUT)
            for side in "LR":  # see the docstring: elbow bends and wide arms look broken on this rig
                elbow, arm = curve_values(data, "ParamElbow" + side), curve_values(data, "ParamArm" + side)
                if max(elbow) > ELBOW_MAX + 1e-3 or max(arm) > ARM_CAPS.get(tag, ARM_MAX) + 1e-3 or min(arm) < -1 - 1e-3:
                    raise ValueError("%s: Param%s out of range (elbow max %.3f, arm %.3f..%.3f)"
                                     % (clip.name, side, max(elbow), min(arm), max(arm)))
            entry["fadeIn"] = fade_in
            entry["motionFile"] = "motions/%s.motion3.json" % clip.name
            with open(os.path.join(out_dir, entry["motionFile"]), "w", encoding="utf-8") as f:
                json.dump(data, f, separators=(",", ":"))
            print("%-10s %-11s %4.1fs points=%d" % (tag, clip.name, clip.duration, data["Meta"]["TotalPointCount"]))
        manifest.append(entry)
    with open(os.path.join(out_dir, "emotions.json"), "w", encoding="utf-8") as f:
        json.dump(manifest, f, indent=2)
        f.write("\n")
    # Everything this build generated, written last and swapped in whole: the installer refuses staging whose
    # files are missing, extra or changed.
    generated = {sub: {name: hashlib.sha256(open(os.path.join(out_dir, sub, name), "rb").read()).hexdigest()
                       for name in sorted(os.listdir(os.path.join(out_dir, sub)))} for sub in ("expressions", "motions")}
    with open(inventory + ".tmp", "w", encoding="utf-8") as f:
        json.dump(generated, f, indent=2)
        f.write("\n")
    os.replace(inventory + ".tmp", inventory)


if __name__ == "__main__":
    main(sys.argv[1])

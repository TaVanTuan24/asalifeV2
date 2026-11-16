"""Write qa/v10/frames/request.tsv for the Turboism action "4 Render QA frames".

Every clip is sampled at 10 fps with physics applied by the Cubism physics port in
build-physics-v10.py, plus a set of static review poses (neutral, head-yaw extremes, 3/4, nod/tilt).
Usage: python make_qa_frames.py <export_dir> <frames_dir>
"""
import importlib.util
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
TOOLS = os.path.join(HERE, "..", "animation_tools")


def load(name, file):
    spec = importlib.util.spec_from_file_location(name, os.path.join(TOOLS, file))
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


phys = load("phys", "build-physics-v10.py")
m3 = load("m3", "motion3_eval.py")

CLIPS = ["idle_01", "idle_02", "wave", "greeting", "tap", "blink", "nod", "look_L", "look_R", "happy", "shy"]
GIF_CLIPS = {"idle_01", "idle_02", "wave", "greeting", "look_L", "look_R"}  # every 0.1 s; others: 6 frames
POSES = {
    "neutral": {},
    "yaw_left": {"ParamAngleX": -12, "ParamBodyAngleX": -4},
    "yaw_right": {"ParamAngleX": 12, "ParamBodyAngleX": 4},
    "three_quarter": {"ParamAngleX": 12, "ParamBodyAngleX": 7, "ParamAngleZ": -3},
    "nod_down": {"ParamAngleY": -12},
    "look_up": {"ParamAngleY": 10},
    "tilt_left": {"ParamAngleZ": -10, "ParamBodyAngleZ": -4},
    "tilt_right": {"ParamAngleZ": 10, "ParamBodyAngleZ": 4},
    "hair_swing_max": {"ParamHairBack": 1, "ParamHairBackL": 0.9, "ParamHairBackR": 0.9, "ParamHairBackTipL": 0.9, "ParamHairBackTipR": 0.9, "ParamHairTip": 1},
}


def main(export_dir, frames_dir, fps=10):
    os.makedirs(frames_dir, exist_ok=True)
    with open(os.path.join(export_dir, "asa.physics3.json"), encoding="utf-8") as f:
        physics = json.load(f)
    rows = ["432\t576"]
    for clip in CLIPS:
        with open(os.path.join(export_dir, "motions", clip + ".motion3.json"), encoding="utf-8") as f:
            motion = json.load(f)
        curves = m3.curves(motion)
        T = motion["Meta"]["Duration"]
        sim = phys.Sim(physics)
        frame = 0
        step = 0
        per = round(30 / fps)
        total = int(round(T * 30))
        keep = None if clip in GIF_CLIPS else {round(i * total / 5) for i in range(6)}
        while step <= total:
            t = min(step / 30.0, T)
            params = {pid: m3.evaluate(seg, t) for pid, seg in curves.items()}
            out = sim.step(params, 1 / 30.0)
            if (keep is None and (step % per == 0 or step == total)) or (keep is not None and step in keep):
                cells = ["%s=%.4f" % (k, v) for k, v in out.items() if not k.startswith("_")]
                rows.append("\t".join([clip, str(frame)] + cells))
                frame += 1
            step += 1
    for i, (name, params) in enumerate(POSES.items()):
        rows.append("\t".join(["poses", str(i)] + ["%s=%.4f" % kv for kv in params.items()]))
    with open(os.path.join(frames_dir, "request.tsv"), "w", encoding="utf-8") as f:
        f.write("\n".join(rows) + "\n")
    with open(os.path.join(frames_dir, "poses.json"), "w", encoding="utf-8") as f:
        json.dump(list(POSES), f)
    print("frames requested:", len(rows) - 1)


if __name__ == "__main__":
    main(*sys.argv[1:])

"""Author Asa-specific cubic motion curves. No sample model assets or curves are read."""
from pathlib import Path
import json
import math
import shutil

PROJECT = Path(__file__).resolve().parents[3]
ROOT = PROJECT / "output/asa_performance_v6"
OUT = ROOT / "export"
NEUTRAL = json.loads((PROJECT / "output/asa/qa/natural_v5/animation_manifest.json").read_text())["neutral"]


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def curve(id, knots, stepped=False):
    """Monotone Hermite cubic converted to native cubic Bézier; zero end velocity."""
    t, v = zip(*knots)
    assert t[0] == 0 and all(b > a for a, b in zip(t, t[1:])), id
    h = [b - a for a, b in zip(t, t[1:])]
    sec = [(b - a) / dt for a, b, dt in zip(v, v[1:], h)]
    slopes = [0.0] * len(t)
    for i in range(1, len(t) - 1):
        if sec[i-1] * sec[i] > 0:
            w1, w2 = 2*h[i] + h[i-1], h[i] + 2*h[i-1]
            slopes[i] = (w1+w2) / (w1/sec[i-1] + w2/sec[i])
    data = [0, v[0]]
    for i, dt in enumerate(h):
        if stepped:
            data += [2, t[i+1], v[i+1]]
        else:
            data += [1, round(t[i]+dt/3, 8), round(v[i]+slopes[i]*dt/3, 8),
                     round(t[i+1]-dt/3, 8), round(v[i+1]-slopes[i+1]*dt/3, 8), t[i+1], v[i+1]]
    return {"Target": "Parameter", "Id": id, "Segments": data}


def motion(name, duration, tracks, loop=False, blink_times=()):
    tracks = dict(tracks)
    for eye in ("ParamEyeLOpen", "ParamEyeROpen"):
        if blink_times and eye not in tracks:
            knots = [(0, 1)]
            for t in blink_times:
                knots += [(t, 1), (t+.09, 0), (t+.13, 0), (t+.29, 1)]
            tracks[eye] = knots + [(duration, 1)]
    curves = []
    for id, default in NEUTRAL.items():
        knots = tracks.get(id, [(0, default), (duration, default)])
        if knots[0][0] != 0:
            knots = [(0, default)] + knots
        if knots[-1][0] != duration:
            knots = knots + [(duration, default)]
        assert knots[0][1] == knots[-1][1] == default, (name, id, "end pose")
        curves.append(curve(id, knots, stepped=id == "ParamPalmL"))
    total_segments = total_points = 0
    for c in curves:
        i, data = 2, c["Segments"]
        total_points += 1
        while i < len(data):
            cubic = data[i] == 1
            total_segments += 1
            total_points += 3 if cubic else 1
            i += 7 if cubic else 3
    fade = .5 if loop else (.025 if name == "blink" else .24)
    result = {"Version": 3, "Meta": {"Duration": duration, "Fps": 30, "Loop": loop,
              "AreBeziersRestricted": False, "CurveCount": len(curves),
              "TotalSegmentCount": total_segments, "TotalPointCount": total_points,
              "UserDataCount": 0, "TotalUserDataSize": 0, "FadeInTime": fade, "FadeOutTime": fade},
              "Curves": curves, "UserData": []}
    write(OUT / f"motions/{name}.motion3.json", result)
    return {"name": name, "duration": duration, "loop": loop, "fade": fade,
            "channels": list(NEUTRAL), "interpolation": "monotone cubic; native stepped palm drawing selector"}


def make():
    setting = json.loads((OUT / "Asa.model3.json").read_text())
    manifest = []
    for index, duration in enumerate((12.0, 14.0), 1):
        s = duration / 12
        def k(*items):
            return [(round(t*s, 6), v) for t, v in items]
        mirror = 1 if index == 1 else -.85
        manifest.append(motion(f"idle_{index:02d}", duration, {
            "ParamWeightShift": k((0,0),(2.0,-.6*mirror),(3.5,-.6*mirror),(7.2,.52*mirror),(8.8,.52*mirror),(12,0)),
            "ParamFreeKnee": k((0,0),(2.35,-.36*mirror),(4,-.36*mirror),(7.65,.34*mirror),(9.3,.34*mirror),(12,0)),
            "ParamBodyAngleX": k((0,0),(2.3,-2.7*mirror),(4,-2.7*mirror),(7.7,2.2*mirror),(9.4,2.2*mirror),(12,0)),
            "ParamBodyAngleZ": k((0,0),(2.55,1.6*mirror),(4,1.6*mirror),(7.95,-1.3*mirror),(9.6,-1.3*mirror),(12,0)),
            "ParamBodyAngleY": k((0,0),(1.5,.4),(3,.1),(5.1,-.4),(6.7,.2),(9,.45),(10.7,-.2),(12,0)),
            "ParamAngleX": k((0,0),(1.6,-6.5*mirror),(3.2,-6.5*mirror),(7.0,5.4*mirror),(8.7,5.4*mirror),(12,0)),
            "ParamAngleY": k((0,0),(2,-1.8),(4.2,.8),(7.4,1.6),(9.2,.3),(12,0)),
            "ParamAngleZ": k((0,0),(2.85,-5.5*mirror),(4.6,-5.5*mirror),(8.25,4.7*mirror),(9.8,4.7*mirror),(12,0)),
            "ParamEyeBallX": k((0,0),(1.05,-.2*mirror),(3.5,-.2*mirror),(6.2,.17*mirror),(8.8,.17*mirror),(12,0)),
            "ParamEyeBallY": k((0,0),(2.7,-.07),(5.3,.06),(8,.02),(12,0)),
            "ParamArmL": k((0,0),(2.75,.035),(4.2,.02),(8.2,-.035),(10,-.025),(12,0)),
            "ParamArmR": k((0,0),(3.1,-.04),(4.5,-.03),(7.85,.045),(9.8,.025),(12,0)),
            "ParamElbowL": k((0,0),(3.3,.045),(6.1,.018),(8.7,.025),(12,0)),
            "ParamElbowR": k((0,0),(3.65,.025),(6,.04),(9.1,.018),(12,0)),
            "ParamBreath": k((0,0),(1.5,.65),(3.2,0),(4.7,.6),(6.3,0),(7.9,.66),(9.6,0),(10.7,.52),(12,0)),
            "ParamMouthForm": k((0,0),(2.1,.12),(4.3,.12),(7.3,.22),(10,.15),(12,0))
        }, loop=True, blink_times=(1.35*s, 6.5*s, 10.35*s)))
    manifest.append(motion("wave", 5.8, {
        "ParamWeightShift": [(.38,-.3),(.85,-.47),(3.65,-.4),(4.6,-.18),(5.35,.025)],
        "ParamFreeKnee": [(.65,-.21),(3.9,-.21),(5.2,.02)],
        "ParamBodyAngleX": [(.5,-1.4),(1.25,-2.3),(3.4,-1.8),(4.6,-.8),(5.4,.08)],
        "ParamBodyAngleZ": [(.6,.7),(1.45,1.5),(3.7,1.2),(4.8,.5),(5.4,-.08)],
        "ParamAngleZ": [(.4,-.5),(1.55,-4),(3.55,-3.5),(4.9,.3),(5.5,-.08)],
        "ParamAngleY": [(.5,-1.5),(1.65,1.7),(3.7,1),(5.15,-.4)],
        "ParamArmL": [(.2,0),(.65,.28),(1.10,.73),(1.4,.69),(1.9,.715),(2.6,.68),(3.2,.71),(3.7,.68),(4.25,.5),(4.9,.12),(5.35,0)],
        "ParamElbowL": [(.32,0),(.8,.43),(1.28,.965),(1.58,.925),(2.15,.95),(2.75,.925),(3.3,.95),(3.7,.93),(4.2,.78),(4.85,.15),(5.35,0)],
        "ParamWristL": [(.55,0),(1.3,.15),(1.65,.45),(2.0,-.38),(2.4,.43),(2.8,-.32),(3.2,.31),(3.6,-.12),(3.95,.08),(4.7,0)],
        "ParamPalmL": [(0,0),(.72,1),(4.98,0),(5.8,0)],
        "ParamArmR": [(.8,-.035),(2,-.065),(3.8,-.045),(5.1,.01)],
        "ParamElbowR": [(1,.025),(3.3,.045),(5.1,0)],
        "ParamMouthForm": [(.4,.2),(1.1,.78),(3.75,.7),(5.15,.2)],
        "ParamEyeLSmile": [(.8,.12),(1.5,.3),(3.8,.25),(5,.05)],
        "ParamEyeRSmile": [(.8,.12),(1.5,.3),(3.8,.25),(5,.05)],
        "ParamCheek": [(1,.14),(3.8,.16),(5.2,0)],
    }, blink_times=(.32, 4.65)))
    manifest.append(motion("greeting", 4.8, {
        "ParamWeightShift": [(.4,-.32),(1.4,-.4),(3.1,-.34),(4.25,.03)],
        "ParamFreeKnee": [(.7,-.18),(3,-.18),(4.3,0)],
        "ParamBodyAngleX": [(.55,-1.8),(2,-1.6),(3.4,-.8),(4.35,0)],
        "ParamBodyAngleZ": [(.8,1.4),(2.4,1.2),(4,.15)],
        "ParamAngleY": [(.18,1),(.62,-9.5),(1.08,-8),(1.55,1.6),(2.3,.4),(4.3,0)],
        "ParamAngleZ": [(.9,-3),(2.6,-3.5),(3.8,.3),(4.4,0)],
        "ParamArmL": [(.45,0),(.95,.33),(1.4,.7),(2.2,.69),(2.75,.64),(3.5,.29),(4.05,.025),(4.4,0)],
        "ParamElbowL": [(.58,0),(1.1,.49),(1.58,.94),(2.2,.92),(2.8,.88),(3.5,.38),(4.08,0)],
        "ParamWristL": [(1.3,0),(1.8,.3),(2.22,-.22),(2.6,.2),(3.25,0)],
        "ParamPalmL": [(0,0),(1,1),(3.85,0),(4.8,0)],
        "ParamArmR": [(.8,-.035),(2,-.04),(3.9,0)],
        "ParamMouthForm": [(.35,.3),(1.2,.7),(2.7,.65),(4.15,.15)],
        "ParamEyeLSmile": [(.55,.22),(2.6,.25),(4,0)],
        "ParamEyeRSmile": [(.55,.22),(2.6,.25),(4,0)],
        "ParamCheek": [(.8,.12),(2.8,.15),(4.1,0)],
    }, blink_times=(.45, 3.7)))
    manifest.append(motion("tap", 2.4, {
        "ParamWeightShift": [(.25,.12),(.7,-.22),(1.4,-.18),(2.05,.025)],
        "ParamBodyAngleY": [(.2,-.3),(.55,1.4),(1.05,.9),(1.7,-.15)],
        "ParamBodyAngleZ": [(.55,-.65),(1.3,-.5),(2,0)],
        "ParamAngleZ": [(.3,1.5),(.85,-4),(1.3,-3.4),(2.05,.2)],
        "ParamAngleY": [(.22,1.5),(.7,-3),(1.2,.6),(2,0)],
        "ParamArmL": [(.55,.11),(1.05,.08),(1.8,0)],
        "ParamArmR": [(.65,.07),(1.2,.09),(1.9,0)],
        "ParamElbowL": [(.65,.12),(1.1,.09),(1.9,0)],
        "ParamElbowR": [(.75,.09),(1.25,.08),(2,0)],
        "ParamMouthForm": [(.2,.45),(.65,.95),(1.4,.85),(2.1,.15)],
        "ParamMouthOpenY": [(.45,.12),(.8,.2),(1.4,.08),(1.9,0)],
        "ParamEyeLSmile": [(.45,.7),(1.2,.8),(1.95,0)],
        "ParamEyeRSmile": [(.45,.7),(1.2,.8),(1.95,0)],
        "ParamCheek": [(.5,.3),(1.3,.32),(2,0)],
    }, blink_times=(.27,)))
    manifest.append(motion("nod", 1.8, {
        "ParamAngleY": [(.18,1.2),(.55,-14),(.98,2.2),(1.28,-1.2),(1.6,0)],
        "ParamBodyAngleY": [(.35,0),(.7,-.65),(1.2,.15),(1.65,0)],
        "ParamAngleZ": [(.7,-.7),(1.4,.1)],
        "ParamMouthForm": [(.4,.3),(1.2,.3),(1.65,0)]}, blink_times=(.28,)))
    for name, sign in (("look_L", -1), ("look_R", 1)):
        manifest.append(motion(name, 3.5, {
            "ParamEyeBallX": [(.18,0),(.4,.55*sign),(1.95,.55*sign),(2.45,0)],
            "ParamAngleX": [(.3,0),(.95,15*sign),(1.85,15*sign),(2.8,-.8*sign),(3.25,0)],
            "ParamAngleZ": [(.5,0),(1.2,-2*sign),(2.05,-2*sign),(3.1,0)],
            "ParamBodyAngleX": [(.52,0),(1.3,2.6*sign),(2.05,2.6*sign),(3.2,0)],
            "ParamWeightShift": [(.5,0),(1.4,.32*sign),(2.1,.32*sign),(3.25,0)],
            "ParamFreeKnee": [(.8,0),(1.6,.15*sign),(2.1,.15*sign),(3.3,0)],
        }, blink_times=(.32, 2.5)))
    manifest.append(motion("happy", 3.4, {
        "ParamWeightShift": [(.4,-.28),(1.5,-.2),(2.6,.06)],
        "ParamBodyAngleY": [(.25,-.25),(.6,1.6),(1,.6),(1.45,1.15),(2.2,-.12),(2.9,0)],
        "ParamBodyAngleZ": [(.7,1.1),(1.7,-.7),(2.6,.15)],
        "ParamAngleZ": [(.4,1.4),(1,-5),(1.9,-3),(2.8,.4)],
        "ParamArmL": [(.5,.14),(1.1,.1),(1.75,.12),(2.65,0)],
        "ParamArmR": [(.65,.12),(1.3,.16),(2,.1),(2.8,0)],
        "ParamElbowL": [(.7,.2),(1.3,.15),(2.1,.12),(2.9,0)],
        "ParamElbowR": [(.8,.17),(1.45,.21),(2.2,.13),(3,0)],
        "ParamMouthForm": [(.2,.65),(.6,1),(2.15,.9),(2.95,.2)],
        "ParamMouthOpenY": [(.4,.1),(.85,.35),(1.3,.13),(1.75,.25),(2.35,.05),(2.8,0)],
        "ParamEyeLSmile": [(.45,.6),(.95,.9),(2.15,.7),(3,0)],
        "ParamEyeRSmile": [(.45,.6),(.95,.9),(2.15,.7),(3,0)],
        "ParamCheek": [(.5,.35),(1.6,.4),(2.9,0)],
    }, blink_times=(.4,)))
    manifest.append(motion("shy", 4.1, {
        "ParamEyeBallY": [(.25,-.3),(2.6,-.3),(3.45,0)],
        "ParamEyeBallX": [(.4,-.12),(2.4,-.12),(3.4,0)],
        "ParamAngleY": [(.35,0),(1,-10),(2.5,-10),(3.6,.3)],
        "ParamAngleZ": [(.6,0),(1.35,-4.8),(2.7,-4.2),(3.75,0)],
        "ParamWeightShift": [(.65,0),(1.4,-.42),(2.75,-.35),(3.85,0)],
        "ParamFreeKnee": [(1,-.12),(2.7,-.18),(3.85,0)],
        "ParamBodyAngleZ": [(1,.8),(2.6,.8),(3.7,0)],
        "ParamArmL": [(.95,-.14),(2.7,-.12),(3.7,0)],
        "ParamArmR": [(1.1,-.09),(2.8,-.08),(3.8,0)],
        "ParamMouthForm": [(.55,.3),(1.3,.5),(2.7,.4),(3.75,0)],
        "ParamCheek": [(.4,.15),(1.5,.75),(2.65,.7),(3.8,0)],
        "ParamBrowLAngle": [(1,-.2),(2.7,-.2),(3.8,0)],
        "ParamBrowRAngle": [(1,-.2),(2.7,-.2),(3.8,0)]
    }, blink_times=(.65, 3.25)))
    manifest.append(motion("blink", .42, {
        "ParamEyeLOpen": [(0,1),(.09,0),(.13,0),(.32,1),(.42,1)],
        "ParamEyeROpen": [(0,1),(.09,0),(.13,0),(.32,1),(.42,1)],
    }))
    by_name = {m["name"]: m for m in manifest}
    for entries in setting["FileReferences"]["Motions"].values():
        for entry in entries:
            name = Path(entry["File"]).name.removesuffix(".motion3.json")
            entry["FadeInTime"] = entry["FadeOutTime"] = by_name[name]["fade"]
    native = ROOT / "export_native"
    if (native / "asa.moc3").is_file():
        native_setting = json.loads((native / "asa.model3.json").read_text(encoding="utf-8-sig"))
        setting["FileReferences"]["Textures"] = native_setting["FileReferences"]["Textures"]
        for file in native.rglob("*"):
            if file.is_file() and (file.suffix in (".moc3", ".png") or file.name.endswith(".cdi3.json")):
                dst = OUT / file.relative_to(native); dst.parent.mkdir(parents=True, exist_ok=True); shutil.copy2(file, dst)
    write(OUT / "Asa.model3.json", setting)
    write(ROOT / "qa/animation_manifest.json", {"version":6,"neutral":NEUTRAL,"motions":manifest,
        "provenance":"All curves authored for Asa; references inform timing principles only. No vendor assets/curves imported."})
    print(f"Authored {len(manifest)} Asa motions with native cubic interpolation")


if __name__ == "__main__":
    make()

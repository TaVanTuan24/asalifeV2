"""Copy the staged emotions into every Asa model folder and register them in its model3.json.

Usage: python install_emotions.py <staging_dir> <assets/live2d dir>

Registers every staged expression and motion group, replacing the entries this manifest owns so a rebuild
never leaves a stale path or fade behind; other entries are left as they are. The main `asa` model also
gets the Talk motion the outfit models already ship (identical in all ten).
All or nothing: every model is planned and checked in memory first, then all files are swapped in together.
"""
import hashlib
import json
import os
import sys

from publish import publish

FADE_IN, FADE_OUT = 0.25, 0.3
MODELS = ["asa", "asa_beret_glasses", "asa_christmas", "asa_hoodie", "asa_office", "asa_pajama", "asa_school",
          "asa_sport", "asa_tet", "asa_xanhsm", "asa_yukata"]


def main(staging, live2d):
    manifest = json.load(open(os.path.join(staging, "emotions.json"), encoding="utf-8"))
    models = sorted(d for d in os.listdir(live2d) if d == "asa" or d.startswith("asa_"))
    if models != MODELS:
        raise SystemExit("expected the eleven Asa models %s, found %s; nothing was written" % (MODELS, models))
    talk = os.path.join(live2d, "asa_hoodie", "motions", "talk.motion3.json")
    inventory = os.path.join(staging, "files.json")  # written last by build_emotions.py
    if not os.path.isfile(inventory):
        raise SystemExit("staging has no files.json: the build did not finish; nothing was written")
    generated = json.load(open(inventory, encoding="utf-8"))
    actual = {sub: {name: hashlib.sha256(open(os.path.join(staging, sub, name), "rb").read()).hexdigest()
                    for name in sorted(os.listdir(os.path.join(staging, sub)))} for sub in ("expressions", "motions")}
    if actual != generated:  # missing, extra or changed: a missing file would silently keep the live copy
        raise SystemExit("staging does not hold exactly what build_emotions.py generated; nothing was written")
    staged = {sub: sorted(files) for sub, files in generated.items()}
    pending = {}  # path -> bytes for every model; nothing touches the live package until all eleven check out
    for name in models:
        folder = os.path.join(live2d, name)
        model_path = os.path.join(folder, "Asa.model3.json")  # exact case: Android assets are case-sensitive
        text = open(model_path, encoding="utf-8").read()
        model = json.loads(text)
        # Keep each file's own layout (tabs in asa, two spaces in the outfits) so the diff shows only additions.
        second = text.splitlines()[1]
        indent = second[:len(second) - len(second.lstrip())]
        trailing = "\n" if text.endswith("\n") else ""
        refs = model["FileReferences"]
        for sub, files in staged.items():
            for file in files:
                pending[os.path.join(folder, sub, file)] = open(os.path.join(staging, sub, file), "rb").read()
        owned = {file[len("exp_"):-len(".exp3.json")]: "expressions/" + file for file in staged["expressions"]}
        for e in refs["Expressions"]:  # retuned shipped faces keep their place in the list
            e["File"] = owned.pop(e["Name"], e["File"])
        refs["Expressions"] += [{"Name": n, "File": f} for n, f in owned.items()]
        motions = refs["Motions"]
        for entry in manifest:
            if "motionFile" in entry:
                motions[entry["motionGroup"]] = [
                    {"File": entry["motionFile"], "FadeInTime": entry.get("fadeIn", FADE_IN), "FadeOutTime": FADE_OUT}]
        if "Talk" not in motions:
            pending[os.path.join(folder, "motions", "talk.motion3.json")] = open(talk, "rb").read()
            motions["Talk"] = [{"File": "motions/talk.motion3.json", "FadeInTime": 0.3, "FadeOutTime": 0.3}]
        pending[model_path] = (json.dumps(model, indent=indent, ensure_ascii=False) + trailing).encode("utf-8")
        names = {e["Name"]: e["File"] for e in refs["Expressions"]}
        for e in manifest:  # resolve against the files as they will be after the install
            group = motions.get(e["motionGroup"]) or []
            files = [m["File"] for m in group] + [names.get(e["expression"], "<missing>")]
            path = [os.path.join(folder, f) for f in files]
            if not group or not all(p in pending or os.path.isfile(p) for p in path):
                raise SystemExit("%s: emotion %s does not resolve (%s); nothing was written" % (name, e["tag"], files))
        print("%-22s expressions=%d groups=%d" % (name, len(refs["Expressions"]), len(motions)))
    publish(pending)
    print("installed into", len(models), "models")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])

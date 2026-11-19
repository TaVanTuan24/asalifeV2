"""v12 QA media from the Editor renders: the v10 assembler (GIFs, contact sheet, pose sheet next to the reference
sheet) with the Talk and WakeUp clips added. The first pose-sheet tile is v10 before the outfit change.

Usage: python make_qa_media.py <qa_v12_dir> <plugin_state_dir> <reference_sheet.png>
"""
import importlib.util
import os
import shutil
import sys
import tempfile

V10 = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "..", "asa_hair_v10", "source", "v10_tools", "make_qa_media.py")
spec = importlib.util.spec_from_file_location("qa_media_v10", V10)
qa = importlib.util.module_from_spec(spec)
spec.loader.exec_module(qa)
qa.GIFS += ["talk"]
qa.CLIPS += ["talk", "wake_up"]
_label = qa.label
qa.label = lambda im, text: _label(im, "v10 (truoc)" if text == "v8 neutral" else text)
qa.chest_coverage = lambda path: 0.0  # the hair did not change in v12; no coverage report


def main(qa_dir, state, reference):
    with tempfile.TemporaryDirectory() as tmp:
        shutil.copy(os.path.join(state, "v12_before_neutral.png"), os.path.join(tmp, "v10_before_neutral.png"))
        qa.main(qa_dir, tmp, reference)
    os.remove(os.path.join(qa_dir, "chest_coverage.txt"))
    for name in ("v10_contact_sheet.png", "v10_pose_sheet.png") + tuple("v10_%s.gif" % c for c in qa.GIFS):
        os.replace(os.path.join(qa_dir, name), os.path.join(qa_dir, name.replace("v10_", "v12_", 1)))


if __name__ == "__main__":
    main(*sys.argv[1:])

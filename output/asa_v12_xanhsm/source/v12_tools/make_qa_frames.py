"""Write qa/v12/frames/request.tsv: the v10 generator (clips at 10 fps with physics, review poses) plus the Talk and
WakeUp clips taken from asa_v11.

Usage: python make_qa_frames.py <export_dir> <frames_dir>
"""
import importlib.util
import os
import sys

V10 = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "..", "asa_hair_v10", "source", "v10_tools", "make_qa_frames.py")
spec = importlib.util.spec_from_file_location("qa_frames_v10", V10)
qa = importlib.util.module_from_spec(spec)
spec.loader.exec_module(qa)
qa.CLIPS += ["talk", "wake_up"]
qa.GIF_CLIPS |= {"talk"}

if __name__ == "__main__":
    qa.main(*sys.argv[1:])

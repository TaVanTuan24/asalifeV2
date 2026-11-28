#!/usr/bin/env python3
"""Tests for the frame-diff motion rule (review round S tech 4): python3 scripts/test_asahome_frame_diff.py"""
import importlib.util, os, sys
here = os.path.dirname(os.path.abspath(__file__))
spec = importlib.util.spec_from_file_location("fd", os.path.join(here, "asahome-frame-diff.py"))
fd = importlib.util.module_from_spec(spec)
spec.loader.exec_module(fd)

def mk(vals, start=1):
    return {start + i: v for i, v in enumerate(vals)}

def main():
    # runs: marks 8 apart join; a lone mark is no run
    assert fd.motion_runs([100, 108, 116]) == [(100, 116)]
    assert fd.motion_runs([100]) == []
    assert fd.motion_runs([100, 108, 300, 308, 500]) == [(100, 108), (300, 308)]
    # a smooth pan: diffs 6-7 every frame, in a run of >= 2 marks: explained
    pan = mk([6.0, 6.5, 6.2, 6.8, 6.4, 6.6, 6.3, 6.7, 6.5, 6.4, 6.6, 6.2])
    runs = fd.motion_runs([2, 10])
    assert fd.motion_explains(6, pan, runs), "a smooth pan jump is motion"
    # the same frames with ONE mark: not sustained motion: unexplained
    assert not fd.motion_explains(6, pan, fd.motion_runs([6])), "a lone mark does not explain a jump"
    # a cut inside the pan (a spike 4x its neighbours): unexplained
    spike = dict(pan); spike[6] = 28.0
    assert not fd.motion_explains(6, spike, runs), "a spike inside a pan is not motion"
    spike2 = dict(pan); spike2[6] = 14.0   # under the cap but 2x its neighbours
    assert not fd.motion_explains(6, spike2, runs), "a jump far above its neighbours is not continuous"
    # outside every run: unexplained even when smooth
    assert not fd.motion_explains(80, mk([6.0] * 100), runs)
    # the trimmed base shifts the marks
    assert fd.motion_explains(106, mk([6.0] * 120), fd.motion_runs([102, 110]), base=0) is True
    print("frame-diff motion rule tests passed")

main()

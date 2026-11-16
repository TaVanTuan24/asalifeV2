#!/usr/bin/env python3
"""Self-tests for the pipeline math (no Blender needed). python3 tools/asahome-pipeline/test_pipeline.py"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_styles as bs
import build_assets as ba

def test_floor_diamonds_tile_exactly():
    m = bs.diamond_mask(); px = m.load()
    cover = {}
    for ox, oy in ((0, 0), (64, 32), (-64, 32), (0, 64)):     # tile (0,0),(1,0),(0,1),(1,1)
        for y in range(64):
            for x in range(128):
                if px[x, y]: cover[(x + ox, y + oy)] = cover.get((x + ox, y + oy), 0) + 1
    assert max(cover.values()) == 1, "floor diamonds overlap"
    # the centre region between the 4 tiles must be fully covered
    for y in range(40, 88):
        for x in range(40, 88):
            assert cover.get((x, y)) == 1, f"gap at {(x, y)}"

def test_rotation_alias():
    assert ba.rotation_alias({"layer": "FLOOR", "category": "BED", "symmetry": 4}) == {0: 0, 1: 1, 2: 2, 3: 3}
    assert ba.rotation_alias({"layer": "FLOOR", "category": "RUG", "symmetry": 2}) == {0: 0, 1: 1, 2: 0, 3: 1}
    assert ba.rotation_alias({"layer": "FLOOR", "category": "PLANT", "symmetry": 1}) == {0: 0, 1: 0, 2: 0, 3: 0}
    assert ba.rotation_alias({"layer": "WALL", "category": "WALL", "symmetry": 4}) == {0: 1, 1: 0}  # ADR-010

def test_spots():
    assert ba.spots_for({"interaction": "SLEEP"}, [2, 1]) == [{"dx": 0, "dy": 1, "facing": "N", "pose": "SLEEP"}]
    assert ba.spots_for({"interaction": "SIT"}, [1, 2])[0]["dx"] == 1
    assert ba.spots_for({"interaction": None}, [1, 1]) == []

if __name__ == "__main__":
    for n, f in list(globals().items()):
        if n.startswith("test_"): f(); print("PASS", n)

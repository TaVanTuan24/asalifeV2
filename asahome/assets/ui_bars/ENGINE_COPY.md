Integrated copy of /workspace/asa-iso/ui_bars v2 (approved 2026-11-27 21:34 UTC+7), 1x / 2x / 3x.
The engine loads <base>_<k>x.png, so each <base>_v2_<k>x.png is copied here under <base>_<k>x.png
(byte-identical to the source; md5s in ui_bars_v2.json). v1 (ui_bars.json) is replaced.
v2 already carries the gauge tray edge fix: every column / row of every 9-slice border band is
uniform in alpha (tray body edge alpha 255, outer 1 px padding alpha 0), so the local v1 patch
is dropped. Source files are untouched.
Variant (engine UiBars.pick_k): the smallest k whose texture px >= the real on-screen px
(canvas px * screen_per_canvas), else the largest.

#!/usr/bin/env bash
# Review round R: a short targeted movie of just some segments of the r17 capture (not the full run), with
# the per-frame change trace, the mp4 frame-count check and the frame-diff gate.
# Usage: GODOT=<godot 4.7.2> asahome-capture-moments.sh <out dir> <segments>
#   segments: comma list of early, xmas, rain, night, toast, story, more (e.g. xmas  or  rain,night)
# Writes <out>/cap_movie.log (CUT / PANEL / TRANSITION / CHG lines), r17_moments_2400x1080_native.mp4 and
# r17_frame_diff.json. ASAHOME_MAX_OUTSIDE (default 10) is the gate.
set -euo pipefail
OUT=${1:?out dir}
SEGS=${2:?segments}
export ASAHOME_ONLY="$SEGS" ASAHOME_TRACE=1
exec "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/asahome-capture-r17.sh" "$OUT" movie

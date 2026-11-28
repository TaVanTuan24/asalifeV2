#!/usr/bin/env bash
# Review round N: the r14 previews. Stills at three densities (cpd 1.65 and 1.83 stretched, native
# 2400x1080) and the moments movie (a true 2400x1080 viewport, 30 fps). Every run gets its own temp
# user data (XDG_DATA_HOME: the tour writes the hints file, the album its photos) removed on
# EXIT / INT / TERM; inputs come from the repo (asahome/engine/tests/capture_inputs/); the guest RNG
# is seeded (ASAHOME_SEED, default 1414).
# Usage: GODOT=<godot 4.7.2> asahome-capture-r14.sh <out dir> [stills|movie|all]
set -euo pipefail
G=${GODOT:?set GODOT to the Godot 4.7.2 binary}
GODOT="$G"; . "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/asahome-godot-check.sh"; asahome_godot_check
OUT=${1:?out dir}
WHAT=${2:-all}
PROJ="$(cd "$(dirname "$0")/.." && pwd)/asahome/engine"
RUN="$(mktemp -d /tmp/asahome-capture-r14.XXXX)"
cleanup() { rm -rf "$RUN" "$PROJ/override.cfg"; }   # round O tech P3 4: the whole run dir (movie frames too)
trap cleanup EXIT
trap 'cleanup; exit 130' INT
trap 'cleanup; exit 143' TERM
export ASAHOME_SEED=${ASAHOME_SEED:-1414}
mkdir -p "$OUT"
cap() {   # <log name> [capture args...]
  local name=$1; shift
  rm -rf "$RUN/userdata"; mkdir -p "$RUN/userdata"
  XDG_DATA_HOME="$RUN/userdata" xvfb-run -a -s "-screen 0 2400x1080x24" "$G" --rendering-driver opengl3 --resolution 2400x1080 \
    --path "$PROJ" --script res://tests/capture_r14.gd -- --out="$OUT" "$@" > "$OUT/$name.log" 2>&1
  grep -E "R14_SUMMARY|R14_CAPTURE" "$OUT/$name.log" || { echo "capture $name: no summary"; return 1; }
}
if [ "$WHAT" = "stills" ] || [ "$WHAT" = "all" ]; then
  rm -f "$OUT/r14_life.json"
  cap cap_165
  cap cap_183 --cpd=1.83
  cap cap_native --nostretch --tag=native_
fi
if [ "$WHAT" = "movie" ] || [ "$WHAT" = "all" ]; then
  AVI="$RUN/r14_moments.avi"
  printf '[display]\n\nwindow/size/viewport_width=2400\nwindow/size/viewport_height=1080\n' > "$PROJ/override.cfg"
  rm -rf "$RUN/userdata"; mkdir -p "$RUN/userdata"
  XDG_DATA_HOME="$RUN/userdata" xvfb-run -a -s "-screen 0 2400x1080x24" "$G" --rendering-driver opengl3 --resolution 2400x1080 \
    --write-movie "$AVI" --fixed-fps 30 --path "$PROJ" --script res://tests/capture_r14.gd -- \
    --out="$RUN/movie" --nostretch --movie > "$OUT/cap_movie.log" 2>&1
  rm -f "$PROJ/override.cfg"
  ffmpeg -y -loglevel error -i "$AVI" -fps_mode passthrough -c:v libx264 -pix_fmt yuv420p -crf 23 -an "$OUT/r14_moments_2400x1080_native.mp4"
  ffprobe -v error -show_entries stream=width,height,nb_frames -of csv=p=0 "$OUT/r14_moments_2400x1080_native.mp4"
  python3 "$(dirname "$0")/asahome-frame-diff.py" "$OUT/r14_moments_2400x1080_native.mp4" "$OUT/cap_movie.log" \
    --json="$OUT/r14_frame_diff.json" || echo "frame-diff: jumps outside the cuts (see r14_frame_diff.json)"
fi

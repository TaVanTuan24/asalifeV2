#!/usr/bin/env bash
# Review round P: the r16 previews. Stills at three densities (cpd 1.65 and 1.83 stretched, native
# 2400x1080) and the moments movie (a true 2400x1080 viewport, 30 fps). Every run gets its own temp
# user data (XDG_DATA_HOME: the tour writes the hints file, the album its photos) removed on
# EXIT / INT / TERM; inputs come from the repo (asahome/engine/tests/capture_inputs/); the guest RNG
# is seeded (ASAHOME_SEED, default 1414).
# Usage: GODOT=<godot 4.7.2> asahome-capture-r16.sh <out dir> [stills|movie|all]
set -euo pipefail
G=${GODOT:?set GODOT to the Godot 4.7.2 binary}
GODOT="$G"; . "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/asahome-godot-check.sh"; asahome_godot_check
OUT=${1:?out dir}
WHAT=${2:-all}
SRC="$(cd "$(dirname "$0")/.." && pwd)/asahome/engine"
RUN="$(mktemp -d /tmp/asahome-capture-r16.XXXX)"
# review round Q TECH P3: never write override.cfg into the shared tree; run from a temp copy.
PROJ="$RUN/engine"
cleanup() { rm -rf "$RUN"; }
trap cleanup EXIT
trap 'cleanup; exit 130' INT
trap 'cleanup; exit 143' TERM
export ASAHOME_SEED=${ASAHOME_SEED:-1414}
mkdir -p "$OUT"
# a plain copy (cp -a, not hardlinks: a run must never write through to the source tree) so the source stays untouched
mkdir -p "$PROJ"
cp -a "$SRC/." "$PROJ/"
# drop a copied override if the source ever had one
rm -f "$PROJ/override.cfg"
cap() {   # <log name> [capture args...]
  local name=$1; shift
  rm -rf "$RUN/userdata"; mkdir -p "$RUN/userdata"
  XDG_DATA_HOME="$RUN/userdata" xvfb-run -a -s "-screen 0 2400x1080x24" "$G" --rendering-driver opengl3 --resolution 2400x1080 \
    --path "$PROJ" --script res://tests/capture_r16.gd -- --out="$OUT" "$@" > "$OUT/$name.log" 2>&1
  grep -E "R16_SUMMARY|R14_CAPTURE" "$OUT/$name.log" || { echo "capture $name: no summary"; return 1; }
}
if [ "$WHAT" = "stills" ] || [ "$WHAT" = "all" ]; then
  rm -f "$OUT/r16_life.json"
  cap cap_165
  cap cap_183 --cpd=1.83
  cap cap_native --nostretch --tag=native_
fi
if [ "$WHAT" = "movie" ] || [ "$WHAT" = "all" ]; then
  AVI="$RUN/r16_moments.avi"
  printf '[display]\n\nwindow/size/viewport_width=2400\nwindow/size/viewport_height=1080\n' > "$PROJ/override.cfg"
  rm -rf "$RUN/userdata"; mkdir -p "$RUN/userdata"
  XDG_DATA_HOME="$RUN/userdata" xvfb-run -a -s "-screen 0 2400x1080x24" "$G" --rendering-driver opengl3 --resolution 2400x1080 \
    --write-movie "$AVI" --fixed-fps 30 --path "$PROJ" --script res://tests/capture_r16.gd -- \
    --out="$RUN/movie" --nostretch --movie > "$OUT/cap_movie.log" 2>&1
  rm -f "$PROJ/override.cfg"
  # round O UX P3: no blank first frame: start at the first drawn room frame (READY in the log)
  READY=$(grep -m1 -E '^READY [0-9]+' "$OUT/cap_movie.log" | awk '{print $2}'); READY=${READY:-0}
  ffmpeg -y -loglevel error -i "$AVI" -fps_mode passthrough -vf "select=gte(n\\,$READY),setpts=N/30/TB" -c:v libx264 -pix_fmt yuv420p -crf 23 -an "$OUT/r16_moments_2400x1080_native.mp4"
  ffprobe -v error -show_entries stream=width,height,nb_frames -of csv=p=0 "$OUT/r16_moments_2400x1080_native.mp4"
  python3 "$(dirname "$0")/asahome-frame-diff.py" "$OUT/r16_moments_2400x1080_native.mp4" "$OUT/cap_movie.log" \
    --json="$OUT/r16_frame_diff.json" --trimmed
fi

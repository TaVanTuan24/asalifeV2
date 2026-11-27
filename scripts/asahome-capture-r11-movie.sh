#!/usr/bin/env bash
# Records the round K moments movie at a true 2400x1080 viewport (cpd 1.65, no stretch).
# Movie Maker sizes its frames from the project viewport at start-up and ignores
# --resolution, so a temporary override.cfg sets the viewport to 2400x1080 for the run.
set -euo pipefail
G=${GODOT:?set GODOT to the Godot 4.7.2 binary}
GODOT="$G"; . "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/asahome-godot-check.sh"; asahome_godot_check
OUT=${1:-/tmp/r11_moments_2400x1080_native.mp4}
PROJ="$(cd "$(dirname "$0")/.." && pwd)/asahome/engine"
AVI=$(mktemp -u /tmp/r11_moments.XXXX.avi)
trap 'rm -f "$PROJ/override.cfg" "$AVI"' EXIT
printf '[display]\n\nwindow/size/viewport_width=2400\nwindow/size/viewport_height=1080\n' > "$PROJ/override.cfg"
xvfb-run -a -s "-screen 0 2400x1080x24" "$G" --rendering-driver opengl3 --resolution 2400x1080 \
  --write-movie "$AVI" --fixed-fps 30 --path "$PROJ" --script res://tests/capture_r11.gd -- \
  --out=/tmp/r11mov --nostretch --movie ${ASAHOME_R10_LIFE:+--life=$ASAHOME_R10_LIFE}
ffmpeg -y -loglevel error -i "$AVI" -c:v libx264 -pix_fmt yuv420p -crf 23 -an "$OUT"
ffprobe -v error -show_entries stream=width,height -of csv=p=0 "$OUT"

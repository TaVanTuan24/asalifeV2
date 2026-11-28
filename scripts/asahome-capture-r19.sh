#!/usr/bin/env bash
# Round S verify: the r19 previews (the r18 set under the prefix r19_*). Stills at three densities (cpd 1.65 and 1.83 stretched, native
# 2400x1080) and the moments movie (a true 2400x1080 viewport, 30 fps). Every run gets its own temp
# user data (XDG_DATA_HOME: the tour writes the hints file, the album its photos) removed on
# EXIT / INT / TERM; inputs come from the repo (asahome/engine/tests/capture_inputs/); the guest RNG
# is seeded (ASAHOME_SEED, default 1414).
# Usage: GODOT=<godot 4.7.2> asahome-capture-r19.sh <out dir> [stills|movie|all]
set -euo pipefail
G=${GODOT:?set GODOT to the Godot 4.7.2 binary}
GODOT="$G"; . "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/asahome-godot-check.sh"; asahome_godot_check
OUT=${1:?out dir}
WHAT=${2:-all}
SRC="$(cd "$(dirname "$0")/.." && pwd)/asahome/engine"
RUN="$(mktemp -d /tmp/asahome-capture-r19.XXXX)"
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
    --path "$PROJ" --script res://tests/capture_r19.gd -- --out="$OUT" "$@" > "$OUT/$name.log" 2>&1
  grep -E "R14_SUMMARY|R15_SUMMARY|R16_SUMMARY|R19_SUMMARY|R19_CAPTURE" "$OUT/$name.log" || { echo "capture $name: no summary"; return 1; }
  # review round R tech 5: a summary line is not a pass. Any failed check / pixel check fails the run (and lists them).
  local bad
  bad=$(grep -E "_(SUMMARY|CAPTURE) " "$OUT/$name.log" | grep -oE "(checks_fail|pixel_fail)=[0-9]+" | grep -vE "=0$" || true)
  if [ -n "$bad" ]; then
    echo "capture $name: FAILED ($(echo $bad | tr '\n' ' '))"; grep -E "^R1[0-9]_CHECK [^ ]+ FAIL|^R1[0-9]_PIXEL [^ ]+ FAIL" "$OUT/$name.log" | head -20 || true
    return 1
  fi
}
STILLS_RC=0
if [ "$WHAT" = "stills" ] || [ "$WHAT" = "all" ]; then
  rm -f "$OUT/r19_life.json"
  cap cap_165 || STILLS_RC=1
  cap cap_183 --cpd=1.83 || STILLS_RC=1
  cap cap_native --nostretch --tag=native_ || STILLS_RC=1
fi
if [ "$WHAT" = "movie" ] || [ "$WHAT" = "all" ]; then
  # review round R UX P1-d: the mp4 used to hold 9018 frames while Godot wrote 9176 (the open state was missing and every
  # log frame after the first dropped frame pointed at the wrong video frame: the "13-35 frames after the mark" jumps).
  # Root cause: ffmpeg's default frame-rate sync DROPPED frames (the AVI itself holds every frame: see avi_packets); the
  # encode now passes every frame through, and the run FAILS when the mp4 does not hold (within 4 trailing frames)
  # every frame Godot wrote, so a log frame is a video frame.
  # ASAHOME_ONLY=xmas,rain... records just those segments; ASAHOME_TRACE=1 logs what changes per frame; ASAHOME_KEEP_AVI=1 keeps the AVI.
  AVI="$RUN/r19_moments.avi"
  printf '[display]\n\nwindow/size/viewport_width=2400\nwindow/size/viewport_height=1080\n\n[editor]\n\nmovie_writer/mjpeg_quality=%s\n' "${ASAHOME_MJPEG_Q:-0.4}" > "$PROJ/override.cfg"
  rm -rf "$RUN/userdata"; mkdir -p "$RUN/userdata"
  MARGS=(--out="$RUN/movie" --nostretch --movie)
  [ -n "${ASAHOME_ONLY:-}" ] && MARGS+=(--only="$ASAHOME_ONLY")
  [ -n "${ASAHOME_TRACE:-}" ] && MARGS+=(--trace)
  XDG_DATA_HOME="$RUN/userdata" xvfb-run -a -s "-screen 0 2400x1080x24" "$G" --rendering-driver opengl3 --resolution 2400x1080 \
    --write-movie "$AVI" --fixed-fps 30 --path "$PROJ" --script res://tests/capture_r19.gd -- "${MARGS[@]}" > "$OUT/cap_movie.log" 2>&1 || true
  rm -f "$PROJ/override.cfg"
  AVI_BYTES=$(stat -c %s "$AVI" 2>/dev/null || echo 0)
  WROTE=$(grep -oE '^[0-9]+ frames at 30 FPS' "$OUT/cap_movie.log" | awk '{print $1}' | tail -1); WROTE=${WROTE:-0}
  # round O UX P3: no blank first frame: start at the first drawn room frame (READY in the log)
  READY=$(grep -m1 -E '^READY [0-9]+' "$OUT/cap_movie.log" | awk '{print $2}'); READY=${READY:-0}
  # packets the AVI itself holds (vs what Godot counted): tells a writer / container cut from an encoder one
  AVI_PKTS=$(ffprobe -v error -count_packets -select_streams v:0 -show_entries stream=nb_read_packets -of csv=p=0 "$AVI" 2>/dev/null || echo -1)
  echo "MOVIE avi_packets=$AVI_PKTS"
  ffmpeg -y -loglevel error -i "$AVI" -fps_mode passthrough -vf "select=gte(n\\,$READY),setpts=N/30/TB" -c:v libx264 -pix_fmt yuv420p -crf 23 -an "$OUT/r19_moments_2400x1080_native.mp4"
  ffprobe -v error -show_entries stream=width,height,nb_frames -of csv=p=0 "$OUT/r19_moments_2400x1080_native.mp4"
  CODED=$(ffprobe -v error -select_streams v:0 -count_frames -show_entries stream=nb_read_frames -of csv=p=0 "$OUT/r19_moments_2400x1080_native.mp4")
  echo "MOVIE avi_bytes=$AVI_BYTES godot_frames=$WROTE ready=$READY mp4_frames=$CODED"
  # (the encoder may drop the last 1-3 frames Godot counted after the script quit; a frame-rate-sync drop loses dozens)
  if [ -n "${ASAHOME_KEEP_AVI:-}" ]; then cp "$AVI" "$OUT/r19_moments.avi"; fi
  if [ "$WROTE" -le 0 ] || [ $((WROTE - READY - CODED)) -gt 4 ] || [ $((WROTE - READY - CODED)) -lt 0 ]; then
    echo "MOVIE FAIL: the mp4 holds $CODED frames, Godot wrote $WROTE (READY $READY): the log frames no longer match the video"; exit 1
  fi
  python3 "$(dirname "$0")/asahome-frame-diff.py" "$OUT/r19_moments_2400x1080_native.mp4" "$OUT/cap_movie.log" \
    --json="$OUT/r19_frame_diff.json" --trimmed --max-outside="${ASAHOME_MAX_OUTSIDE:-0}"
fi
[ "$STILLS_RC" -eq 0 ] || { echo "STILLS FAILED: see the capture lines above"; exit 1; }
